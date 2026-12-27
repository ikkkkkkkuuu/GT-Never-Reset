package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.machine.multiblock.CrystallineInfinity;
import com.xyp.gtneverreset.common.machine.tooltip.MultiblockPerformanceReader;
import com.xyp.gtneverreset.common.machine.tooltip.StructureSummary;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipReader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.enums.VoidingMode;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;
import tectech.recipe.TecTechRecipeMaps;
import tectech.thing.CustomItemList;

// Run :runServer25 with -I src/qa/resources/run-machine-stress.init.gradle -PbenchOutput=build/crystalline-infinity-qa
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/CrystallineInfinityChecks.java --no-configuration-cache
@Mod(
    modid = "crystallineinfinityqa",
    name = "Crystalline Infinity QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class CrystallineInfinityChecks {

    private static final int Y = 128;
    private static final int PARALLELS = 196_608;
    private final List<ChunkCoordinates> ports = new ArrayList<>();
    private int chunkRow = -2;
    private BaseMetaTileEntity controller, power, input;
    private CrystallineInfinity machine;

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        var world = server.worldServerForDimension(0);
        var result = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            if (chunkRow <= 5) {
                for (int x = -2; x <= 4; x++) world.getChunkFromChunkCoords(x, chunkRow);
                chunkRow++;
                return;
            }
            var item = GTNRItemList.CrystallineInfinity.get(1);
            verifyRegistration(item);
            construct(world, item);
            verifyTiers(world);
            verifyProcessing();
            verifyCapacity(world);
            Files.writeString(
                result,
                "PASS\nUHV research and assembly, 105 cubed, 38543 positions, 24 ports, damage and repair\n"
                    + "UHV to MAX, native energy crystal, hydrated coal and purified iron ore with fluid and power checks\n"
                    + "256 x 196608 at UHV, 786432 EU/t per thread, excess items and water preserved\n");
        } catch (Throwable failure) {
            Files.writeString(result, "FAIL " + failure + "\n");
            failure.printStackTrace();
        }
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        server.initiateShutdown();
    }

    private static void verifyRegistration(ItemStack item) {
        var casing = GTNRItemList.ExtremeStrengthTritaniumCasing.get(4);
        var frame = GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.Tritanium, 1);
        require(
            RecipeMaps.assemblerRecipes.findRecipeQuery()
                .items(
                    frame,
                    Materials.Tritanium.getPlates(6),
                    GTUtility.copyAmount(1, GTUtility.getIntegratedCircuit(6)))
                .fluids(Materials.Neutronium.getMolten(144))
                .findAll()
                .anyMatch(
                    r -> r.mDuration == 100 && r.mEUt == TierEU.RECIPE_UV
                        && ItemStack.areItemStacksEqual(r.mOutputs[0], casing)),
            "tritanium casing assembler recipe");
        var recipes = AssemblyLineUtils.findALRecipeByOutput(item);
        require(recipes.size() == 1, "controller recipe count");
        var recipe = recipes.iterator()
            .next();
        require(
            recipe.mEUt == TierEU.RECIPE_UHV && recipe.mDuration == 600
                && recipe.mInputs.length == 11
                && recipe.mFluidInputs.length == 4
                && Arrays.stream(recipe.mInputs)
                    .allMatch(s -> s != null && s.getItem() != null && s.stackSize > 0)
                && Arrays.stream(recipe.mFluidInputs)
                    .allMatch(s -> s != null && s.getFluid() != null && s.amount > 0)
                && ItemStack.areItemStacksEqual(recipe.mInputs[0], ItemList.AutoclaveUHV.get(4))
                && ItemStack.areItemStacksEqual(recipe.mInputs[1], ItemList.ChemicalBathUHV.get(4))
                && ItemStack.areItemStacksEqual(recipe.mInputs[2], ItemList.OreWashingPlantUHV.get(4)),
            "UHV assembly line");
        require(
            TecTechRecipeMaps.researchableALRecipeList.stream()
                .anyMatch(
                    r -> item.isItemEqual(r.mOutput) && r.mEUt == TierEU.RECIPE_UHV
                        && r.mComputation == 1_024_000
                        && r.mComputationRequiredPerSec == 256
                        && r.mAmperage == 1
                        && ItemList.Machine_Multi_Autoclave.get(1)
                            .isItemEqual(r.mResearchItem)),
            "UHV research");
    }

    private void construct(World world, ItemStack item) {
        var shape = MultiblockStructureLoader.load("crystalline_infinity");
        require(shape.length == 105 && shape[75][24].charAt(75) == '~', "controller offset");
        var counts = new HashMap<Character, Integer>();
        ChunkCoordinates coil = null;
        for (int row = 0; row < shape.length; row++) {
            require(shape[row].length == 105, "depth");
            for (int z = 0; z < shape[row].length; z++) {
                String line = shape[row][z];
                require(line.length() == 105, "width");
                for (int x = 0; x < line.length(); x++) {
                    char symbol = line.charAt(x);
                    if (symbol == ' ') continue;
                    counts.merge(symbol, 1, Integer::sum);
                    if (symbol == 'X') ports.add(new ChunkCoordinates(75 - x, Y + 75 - row, z - 24));
                    if (symbol == 'F' && coil == null) coil = new ChunkCoordinates(75 - x, Y + 75 - row, z - 24);
                }
            }
        }
        require(
            counts.equals(Map.of('A', 9_048, 'B', 17_576, 'D', 4_288, 'E', 3_078, 'F', 4_528, 'X', 24, '~', 1)),
            "structure counts " + counts);
        for (var pos : ports) world.setBlockToAir(pos.posX, pos.posY, pos.posZ);
        controller = place(world, new ChunkCoordinates(0, Y, 0), item);
        controller.disableWorking();
        machine = (CrystallineInfinity) controller.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        place(world, ports.get(0), ItemList.Hatch_Energy_UHV.get(1));
        place(world, ports.get(1), ItemList.Hatch_Maintenance.get(1));
        input = place(world, ports.get(2), ItemList.Hatch_Input_Bus_IV.get(1));
        place(world, ports.get(3), ItemList.Hatch_Output_Bus_IV.get(1));
        place(world, ports.get(4), ItemList.Hatch_Input_UV.get(1));
        place(world, ports.get(5), ItemList.Hatch_Input_UV.get(1));
        form();
        int x = coil.posX, y = coil.posY, z = coil.posZ;
        var block = world.getBlock(x, y, z);
        int meta = world.getBlockMetadata(x, y, z);
        require(world.setBlockToAir(x, y, z) && !machine.checkStructure(true, controller), "formed without a coil");
        world.setBlock(x, y, z, block, meta, 3);
        form();
    }

    private static BaseMetaTileEntity place(World world, ChunkCoordinates pos, ItemStack stack) {
        world.setBlockToAir(pos.posX, pos.posY, pos.posZ);
        world.setBlock(pos.posX, pos.posY, pos.posZ, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(pos.posX, pos.posY, pos.posZ);
        tile.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        tile.setFrontFacing(ForgeDirection.NORTH);
        tile.updateEntity();
        return tile;
    }

    private void form() {
        require(machine.checkStructure(true, controller), "formation");
        machine.fixAllIssues();
        machine.setBatchMode(false);
        machine.mStartUpCheck = -1;
        machine.mUpdate = 1000;
    }

    private void verifyTiers(World world) {
        var summary = StructureTooltipReader.readStructure(machine);
        require(
            summary.size()
                .equals(new StructureSummary.Size(105, 105, 105)),
            "tooltip dimensions");
        require(
            MultiblockPerformanceReader.readPerformance(machine, summary)
                .tierBonuses()
                .size() == 4,
            "voltage tier bonuses");
        for (int tier = VoltageIndex.MAX; tier >= VoltageIndex.UHV; tier--) {
            var energy = tier == VoltageIndex.MAX ? ItemList.Wireless_Hatch_Energy_MAX : ItemList.HATCHES_ENERGY[tier];
            power = place(world, ports.get(0), energy.get(1));
            form();
            int upgrades = tier - VoltageIndex.UHV;
            var stats = machine.getTooltipStats();
            require(
                stats.recipeThreads() == 256 + 32 * upgrades && stats.parallels() == (PARALLELS << upgrades)
                    && stats.speed() == 8 + 2 * upgrades
                    && Math.abs(stats.energyUsage() - 0.25 * Math.pow(0.9, upgrades)) < 1e-9
                    && stats.perfectOverclock()
                    && machine.getOverclockTimeReduction() == 4
                    && machine.getOverclockPowerIncrease() == 4,
                "tier " + tier + " " + stats);
        }
    }

    private void verifyProcessing() {
        var maps = machine.getAvailableRecipeMaps();
        require(
            machine.searchesAllRecipeMaps() && !machine.supportsMachineModeSwitch()
                && maps.equals(
                    List.of(RecipeMaps.autoclaveRecipes, RecipeMaps.chemicalBathRecipes, RecipeMaps.oreWasherRecipes)),
            "automatic recipe maps");
        input.setInventorySlotContents(0, ItemList.IC2_Energium_Dust.get(9));
        input.setInventorySlotContents(1, Materials.Coal.getDust(2));
        input.setInventorySlotContents(2, GTOreDictUnificator.get(OrePrefixes.crushed, Materials.Iron, 1));
        controller.enableWorking();
        power.setStoredEU(power.getEUCapacity());
        var tank = machine.mInputHatches.get(0);
        require(
            !machine.checkProcessing()
                .wasSuccessful(),
            "started without fluids");
        // Leave one litre of each fluid after two coal dusts and one crushed ore share the water hatch.
        var alloy = machine.mInputHatches.get(1);
        tank.setFillableStack(Materials.Water.getFluid(1_251));
        alloy.setFillableStack(Materials.EnergeticAlloy.getMolten(289));
        for (int i = 0; i < maps.size(); i++) {
            var start = machine.checkProcessing();
            require(start.wasSuccessful(), "batch " + i + " " + start.getDisplayString());
        }
        var tasks = machine.getRecipeThreadTasks();
        require(
            tasks.size() == 3 && alloy.getFluidAmount() == 1
                && tank.getFluidAmount() == 1
                && input.getStackInSlot(0) == null
                && input.getStackInSlot(1) == null
                && input.getStackInSlot(2) == null,
            "concurrent batches or input accounting");
        long before = power.getStoredEU();
        for (int i = 0; i < 20 && !machine.getRecipeThreadTasks()
            .isEmpty(); i++) controller.updateEntity();
        require(
            machine.getRecipeThreadTasks()
                .isEmpty() && power.getStoredEU() < before,
            "powered completion");
        var output = machine.mOutputBusses.get(0);
        for (var expected : List.of(
            ItemList.IC2_EnergyCrystal.get(1),
            Materials.HydratedCoal.getDust(2),
            GTOreDictUnificator.get(OrePrefixes.crushedPurified, Materials.Iron, 1),
            Materials.Stone.getDust(1))) {
            require(
                Arrays.stream(output.mInventory)
                    .anyMatch(stack -> ItemStack.areItemStacksEqual(stack, expected)),
                "missing product " + expected);
        }
    }

    private void verifyCapacity(World world) {
        // Use a one-tick recipe to verify that excess power cannot bypass the parallel limit.
        GTRecipeBuilder.builder()
            .itemInputs(new ItemStack(Blocks.command_block))
            .fluidInputs(Materials.Water.getFluid(1))
            .itemOutputs(new ItemStack(Items.stick))
            .duration(8)
            .eut(16)
            .addTo(RecipeMaps.autoclaveRecipes);
        place(world, ports.get(6), CustomItemList.eM_energyTunnel5_UHV.get(1));
        form();
        machine.setVoidingMode(VoidingMode.VOID_ALL);
        var tank = machine.mInputHatches.get(0);
        for (int slot = 0; slot < 256; slot++) {
            input.setInventorySlotContents(0, new ItemStack(Blocks.command_block));
            input.getStackInSlot(0).stackSize = PARALLELS + 1;
            tank.setFillableStack(Materials.Water.getFluid(PARALLELS + 1));
            var start = machine.checkProcessing();
            require(start.wasSuccessful(), "slot " + slot + " " + start.getDisplayString());
            require(
                input.getStackInSlot(0) != null && input.getStackInSlot(0).stackSize == 1 && tank.getFluidAmount() == 1,
                "parallel cap at " + slot);
        }
        var tasks = machine.getRecipeThreadTasks();
        require(
            tasks.size() == 256 && tasks.stream()
                .allMatch(t -> t.getParallels() == PARALLELS && t.getDuration() == 1 && t.getEUt() == 786_432)
                && !machine.checkProcessing()
                    .wasSuccessful()
                && input.getStackInSlot(0).stackSize == 1
                && tank.getFluidAmount() == 1,
            "thread limit or EU/t");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
