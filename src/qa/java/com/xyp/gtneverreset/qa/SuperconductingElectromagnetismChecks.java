package com.xyp.gtneverreset.qa;

import static gregtech.api.recipe.RecipeMaps.arcFurnaceRecipes;
import static gregtech.api.recipe.RecipeMaps.assemblerRecipes;
import static gregtech.api.recipe.RecipeMaps.electroMagneticSeparatorRecipes;
import static gregtech.api.recipe.RecipeMaps.electrolyzerNonCellRecipes;
import static gregtech.api.recipe.RecipeMaps.polarizerRecipes;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.block.blocks.BlockMaterialCasings;
import com.xyp.gtneverreset.common.machine.multiblock.SuperconductingElectromagnetism;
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
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;
import gtPlusPlus.core.material.MaterialsAlloy;
import tectech.recipe.TecTechRecipeMaps;
import tectech.thing.CustomItemList;

// Run :runServer25 with -I src/qa/resources/run-machine-stress.init.gradle -PbenchOutput=build/superconducting-qa
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/SuperconductingElectromagnetismChecks.java
// --no-configuration-cache
@Mod(
    modid = "superconductingqa",
    name = "Superconducting Electromagnetism QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class SuperconductingElectromagnetismChecks {

    private static final int Y = 128;
    private static final UUID OWNER = UUID.fromString("82bbca5f-8e3e-4427-be52-000000029458");
    private final List<ChunkCoordinates> ports = new ArrayList<>();
    private int chunkRow = -1;
    private BaseMetaTileEntity controller, power, input;
    private SuperconductingElectromagnetism machine;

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
            if (chunkRow <= 6) {
                for (int x = -3; x <= 5; x++) world.getChunkFromChunkCoords(x, chunkRow);
                chunkRow++;
                return;
            }
            var item = GTNRItemList.SuperconductingElectromagnetism.get(1);
            verifyCasing();
            verifyAssemblyLine(item);
            construct(world, item);
            verifyTiers(world);
            verifyNativeRecipes();
            verifyCapacity(world);
            verifyModules(world);
            Files.writeString(
                result,
                "PASS\nLafium casing and UEV controller recipes, 135 x 141 x 107, 79428 positions, 24 ports, damage and repair\n"
                    + "UHV to MAX scaling, four tier bonuses and five modules\n"
                    + "Four concurrent native GT recipes, methane, iron rod, raw Tengam and silicon with oxygen\n"
                    + "128 x 65536 at UHV, no extra power at one tick, excess input preserved\n");
        } catch (Throwable failure) {
            Files.writeString(result, "FAIL " + failure + "\n");
            failure.printStackTrace();
        }
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        server.initiateShutdown();
    }

    private static void verifyCasing() {
        var casing = GTNRItemList.LafiumCasing.get(2);
        var frame = GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.NaquadahEnriched, 1);
        var plates = MaterialsAlloy.LAFIUM.getPlate(6);
        require(
            casing.getItemDamage() == BlockMaterialCasings.LAFIUM_META && frame != null && plates != null,
            "missing Lafium casing, enriched naquadah frame or plates");
        require(
            assemblerRecipes.findRecipeQuery()
                .items(frame, plates, GTUtility.copyAmount(1, GTUtility.getIntegratedCircuit(6)))
                .findAll()
                .anyMatch(
                    r -> r.mDuration == 50 && r.mEUt == 16
                        && r.mInputs.length == 3
                        && Arrays.stream(r.mOutputs)
                            .anyMatch(stack -> ItemStack.areItemStacksEqual(stack, casing))),
            "Lafium casing assembler recipe");
    }

    private static void verifyAssemblyLine(ItemStack item) {
        var recipes = AssemblyLineUtils.findALRecipeByOutput(item);
        require(recipes.size() == 1, "expected a single controller recipe");
        var recipe = recipes.iterator()
            .next();
        require(
            recipe.mEUt == TierEU.RECIPE_UEV && recipe.mDuration == 1_200
                && recipe.mInputs.length == 13
                && Arrays.stream(recipe.mInputs)
                    .allMatch(s -> s != null && s.getItem() != null && s.stackSize > 0)
                && recipe.mFluidInputs.length == 4
                && Arrays.stream(recipe.mFluidInputs)
                    .allMatch(s -> s != null && s.getFluid() != null && s.amount > 0),
            "controller ingredients, duration or voltage");
        var wire = GTOreDictUnificator.get(OrePrefixes.wireFine, Materials.SuperconductorZPMBase, 64);
        require(
            wire != null && Arrays.stream(recipe.mInputs)
                .filter(stack -> ItemStack.areItemStacksEqual(stack, wire))
                .count() == 4,
            "four stacks of fine ZPM superconductor base wire");
        require(
            TecTechRecipeMaps.researchableALRecipeList.stream()
                .anyMatch(
                    r -> item.isItemEqual(r.mOutput) && ItemList.Casing_Coil_Superconductor.get(1)
                        .isItemEqual(r.mResearchItem)
                        && r.mComputation == 1_024_000
                        && r.mComputationRequiredPerSec == 256
                        && r.mEUt == TierEU.RECIPE_UEV
                        && r.mAmperage == 1),
            "missing controller research");
    }

    private void construct(World world, ItemStack item) {
        var shape = MultiblockStructureLoader.load("superconducting_electromagnetism");
        require(shape.length == 141 && shape[106][6].charAt(91) == '~', "controller origin");
        ChunkCoordinates coil = null;
        int blocks = 0;
        for (int row = 0; row < shape.length; row++) {
            require(shape[row].length == 107, "depth");
            for (int z = 0; z < shape[row].length; z++) {
                String line = shape[row][z];
                require(line.length() == 135, "width");
                for (int x = 0; x < line.length(); x++) {
                    char symbol = line.charAt(x);
                    if (symbol == ' ') continue;
                    blocks++;
                    if (symbol == 'X') ports.add(new ChunkCoordinates(91 - x, Y + 106 - row, z - 6));
                    if (symbol == 'L' && coil == null) coil = new ChunkCoordinates(91 - x, Y + 106 - row, z - 6);
                }
            }
        }
        require(blocks == 79_428 && ports.size() == 24 && coil != null, "block and port counts");
        for (var port : ports) world.setBlockToAir(port.posX, port.posY, port.posZ);
        world.setBlockToAir(0, Y, 0);
        controller = place(world, new ChunkCoordinates(0, Y, 0), item);
        controller.disableWorking();
        machine = (SuperconductingElectromagnetism) controller.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        place(world, ports.get(1), ItemList.Hatch_Maintenance.get(1));
        input = place(world, ports.get(2), ItemList.Hatch_Input_Bus_IV.get(1));
        place(world, ports.get(3), ItemList.Hatch_Output_Bus_IV.get(1));
        place(world, ports.get(4), ItemList.Hatch_Input_IV.get(1));
        place(world, ports.get(5), ItemList.Hatch_Output_IV.get(1));
        require(!machine.checkStructure(true, controller), "formed without power");
        power = place(world, ports.get(0), ItemList.Hatch_Energy_UHV.get(1));
        form();
        int x = coil.posX, y = coil.posY, z = coil.posZ;
        var block = world.getBlock(x, y, z);
        int meta = world.getBlockMetadata(x, y, z);
        require(world.setBlockToAir(x, y, z) && !machine.checkStructure(true, controller), "formed with missing coil");
        world.setBlock(x, y, z, block, meta, 3);
        form();
    }

    private static BaseMetaTileEntity place(World world, ChunkCoordinates pos, ItemStack stack) {
        world.setBlock(pos.posX, pos.posY, pos.posZ, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(pos.posX, pos.posY, pos.posZ);
        tile.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        // GregTech looks up the owner's team on power loss and when the test world is reused.
        tile.setOwnerName("EMFactoryQA");
        tile.setOwnerUuid(OWNER);
        tile.setFrontFacing(ForgeDirection.NORTH);
        tile.updateEntity();
        return tile;
    }

    private void form() {
        if (!machine.checkStructure(true, controller)) {
            var errors = new ArrayList<StructureError>();
            machine.clearHatches();
            machine.checkMachine(controller, null, errors);
            throw new AssertionError(
                "formation " + errors.stream()
                    .map(StructureError::getDisplayString)
                    .toList());
        }
        machine.fixAllIssues();
        machine.setBatchMode(false);
        machine.mStartUpCheck = -1;
        machine.mUpdate = 1000;
    }

    private void verifyTiers(World world) {
        var summary = StructureTooltipReader.readStructure(machine);
        require(
            summary.size()
                .equals(new StructureSummary.Size(135, 141, 107)),
            "structure tooltip dimensions");
        var performance = MultiblockPerformanceReader.readPerformance(machine, summary);
        require(
            performance.tierBonuses()
                .size() == 4,
            "tier bonuses " + performance);
        for (int tier = VoltageIndex.MAX; tier >= VoltageIndex.UHV; tier--) {
            var pos = ports.get(0);
            world.setBlockToAir(pos.posX, pos.posY, pos.posZ);
            power = place(
                world,
                pos,
                (tier == VoltageIndex.MAX ? ItemList.Wireless_Hatch_Energy_MAX : ItemList.HATCHES_ENERGY[tier]).get(1));
            form();
            int upgrades = tier - VoltageIndex.UHV;
            var stats = machine.getTooltipStats();
            require(
                stats.recipeThreads() == 128 + 16 * upgrades && stats.parallels() == (65_536 << upgrades)
                    && stats.speed() == 6 + upgrades
                    && Math.abs(stats.energyUsage() - 0.4 * Math.pow(0.9, upgrades)) < 1e-9
                    && stats.perfectOverclock()
                    && machine.getOverclockTimeReduction() == 4
                    && machine.getOverclockPowerIncrease() == 4,
                "tier " + tier + " " + stats);
        }
    }

    private void verifyNativeRecipes() {
        var maps = machine.getAvailableRecipeMaps();
        require(
            machine.searchesAllRecipeMaps() && !machine.supportsMachineModeSwitch()
                && maps.size() == 4
                && maps.containsAll(
                    List.of(
                        electrolyzerNonCellRecipes,
                        polarizerRecipes,
                        electroMagneticSeparatorRecipes,
                        arcFurnaceRecipes)),
            "expected exactly four automatic recipe maps");
        controller.enableWorking();
        power.setStoredEU(power.getEUCapacity());
        // Start all four jobs before advancing the controller by a single tick.
        startJob("electrolysis", null, Materials.Methane.getGas(1_000));
        startJob("polarization", GTOreDictUnificator.get(OrePrefixes.stick, Materials.Iron, 1), null);
        startJob("separation", Materials.TengamRaw.getDust(1), null);
        startJob("arc furnace", Materials.Silicon.getDust(1), Materials.Oxygen.getGas(2_000));
        var tasks = machine.getRecipeThreadTasks();
        require(
            tasks.size() == 4 && tasks.stream()
                .allMatch(task -> task.getParallels() == 1),
            "four concurrent jobs");
        for (int i = 0; i < 100 && !machine.getRecipeThreadTasks()
            .isEmpty(); i++) {
            power.setStoredEU(power.getEUCapacity());
            controller.updateEntity();
            require(power.getStoredEU() < power.getEUCapacity(), "no EU drawn at tick " + i);
        }
        require(
            machine.getRecipeThreadTasks()
                .isEmpty(),
            "powered completion");
        var output = machine.mOutputBusses.get(0);
        for (var expected : List.of(
            Materials.Carbon.getDust(1),
            GTOreDictUnificator.get(OrePrefixes.stick, Materials.IronMagnetic, 1),
            Materials.TengamPurified.getDust(1),
            Materials.SiliconDioxide.getDust(3))) {
            require(
                Arrays.stream(output.mInventory)
                    .anyMatch(stack -> ItemStack.areItemStacksEqual(stack, expected)),
                "missing output " + expected);
        }
        require(
            Materials.Hydrogen.getGas(4_000)
                .isFluidStackIdentical(machine.mOutputHatches.get(0).mFluid),
            "hydrogen delivery");
    }

    private void startJob(String name, ItemStack solid, FluidStack fluid) {
        var tank = machine.mInputHatches.get(0);
        if (solid != null) input.setInventorySlotContents(0, solid);
        if (fluid != null) tank.setFillableStack(fluid);
        var result = machine.checkProcessing();
        require(result.wasSuccessful(), name + " " + result.getDisplayString());
        require(
            input.getStackInSlot(0) == null && (tank.mFluid == null || tank.mFluid.amount == 0),
            name + " leftovers");
    }

    private void verifyCapacity(World world) {
        // Use one deterministic one-tick recipe to exercise all slots without sub-tick overclocking.
        GTRecipeBuilder.builder()
            .itemInputs(new ItemStack(Blocks.command_block))
            .itemOutputs(new ItemStack(Items.stick))
            .duration(6)
            .eut(10)
            .addTo(polarizerRecipes);
        place(world, ports.get(6), CustomItemList.eM_energyTunnel5_UHV.get(1));
        form();
        machine.setVoidingMode(VoidingMode.VOID_ALL);
        for (int slot = 0; slot < 128; slot++) {
            input.setInventorySlotContents(0, new ItemStack(Blocks.command_block));
            input.getStackInSlot(0).stackSize = 65_537;
            var result = machine.checkProcessing();
            require(result.wasSuccessful(), "slot " + slot + " " + result.getDisplayString());
            require(
                input.getStackInSlot(0) != null && input.getStackInSlot(0).stackSize == 1,
                "parallel cap at " + slot);
        }
        var tasks = machine.getRecipeThreadTasks();
        require(
            tasks.size() == 128 && tasks.stream()
                .allMatch(t -> t.getParallels() == 65_536 && t.getDuration() == 1 && t.getEUt() == 262_144)
                && !machine.checkProcessing()
                    .wasSuccessful()
                && input.getStackInSlot(0).stackSize == 1,
            "thread cap or EU/t " + tasks.get(0)
                .getEUt()
                + " for "
                + tasks.get(0)
                    .getDuration()
                + " ticks");
    }

    private void verifyModules(World world) {
        var modules = List.of(
            GTNRItemList.StaticParallelControllerT1,
            GTNRItemList.StaticSpeedControllerT1,
            GTNRItemList.PowerConsumptionControllerT1,
            GTNRItemList.PerfectOverclockController,
            GTNRItemList.ThreadControllerT1);
        for (int i = 0; i < modules.size(); i++) place(
            world,
            ports.get(7 + i),
            modules.get(i)
                .get(1));
        form();
        require(
            machine.getParameterModules()
                .size() == modules.size() && machine.getTotalRecipeThreads() == 129
                && machine.getMaxParallelRecipes() == 65_536 * 9
                && machine.getSpeedMultiplier() == 12
                && machine.getEUtMultiplier() == 0.4 * 0.95
                && machine.getOverclockTimeReduction() == 8,
            "parameter modules did not apply");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
