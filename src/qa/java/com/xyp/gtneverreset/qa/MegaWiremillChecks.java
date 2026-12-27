package com.xyp.gtneverreset.qa;

import static gregtech.api.recipe.RecipeMaps.wiremillRecipes;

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

import com.xyp.gtneverreset.common.machine.multiblock.MegaWiremill;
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
import gregtech.api.enums.HeatingCoilLevel;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.enums.VoidingMode;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;
import gregtech.common.blocks.BlockCasings5;
import tectech.recipe.TecTechRecipeMaps;
import tectech.thing.CustomItemList;

// Run :runServer25 with -I src/qa/resources/run-machine-stress.init.gradle -PbenchOutput=build/mega-wiremill-qa
// "-PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/MegaWiremillChecks.java" --no-configuration-cache
@Mod(modid = "megawiremillqa", name = "Mega Wiremill QA", version = "1", dependencies = "required-after:gtneverreset")
public final class MegaWiremillChecks {

    private static final int Y = 128;
    private static final UUID OWNER = UUID.fromString("e9ea0970-0a34-479e-b330-e2269e937be1");
    private final List<ChunkCoordinates> ports = new ArrayList<>();
    private final List<ChunkCoordinates> coils = new ArrayList<>();
    private int chunkRow;
    private BaseMetaTileEntity controller, power, input;
    private MegaWiremill machine;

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
            if (chunkRow <= 4) {
                for (int x = -5; x <= 2; x++) world.getChunkFromChunkCoords(x, chunkRow);
                chunkRow++;
                return;
            }
            var item = GTNRItemList.MegaWiremill.get(1);
            verifyAssemblyLine(item);
            construct(world, item);
            verifyCoils(world);
            verifyProcessing();
            verifyCapacity(world);
            Files.writeString(
                result,
                "PASS\nUHV research and assembly, 102 x 55 x 79, 46100 blocks, 24 ports, 6164 coils\n"
                    + "Required item I/O, hatch rejection and repair on both reels and work rolls\n"
                    + "UV through MAX coils, UXV cap, missing, low and mixed coil rejection and repair, tooltip\n"
                    + "Concurrent copper wire and fine gold wire production, circuit reuse and energy draw\n"
                    + "128 x 131072 one-tick operations, exact EU/t and input accounting, 129th start refused\n");
        } catch (Throwable failure) {
            Files.writeString(result, "FAIL " + failure + "\n");
            failure.printStackTrace();
        }
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        server.initiateShutdown();
    }

    private static void verifyAssemblyLine(ItemStack item) {
        var recipes = AssemblyLineUtils.findALRecipeByOutput(item);
        require(recipes.size() == 1, "expected one controller recipe");
        var recipe = recipes.iterator()
            .next();
        var industrial = ItemList.IndustrialWireFactory.get(16);
        require(
            recipe.mEUt == TierEU.RECIPE_UHV && recipe.mDuration == 1_200
                && recipe.mInputs.length == 10
                && count(recipe.mInputs, industrial) == 16
                && count(recipe.mInputs, ItemList.WiremillUHV.get(1)) == 16
                && Arrays.stream(recipe.mInputs)
                    .allMatch(stack -> stack != null && stack.getItem() != null && stack.stackSize > 0)
                && recipe.mFluidInputs.length == 4
                && Arrays.stream(recipe.mFluidInputs)
                    .allMatch(stack -> stack != null && stack.getFluid() != null && stack.amount > 0),
            "controller ingredients, duration or voltage");
        require(
            TecTechRecipeMaps.researchableALRecipeList.stream()
                .anyMatch(
                    r -> item.isItemEqual(r.mOutput) && industrial.isItemEqual(r.mResearchItem)
                        && r.mEUt == TierEU.RECIPE_UHV
                        && r.mComputation == 1_024_000
                        && r.mComputationRequiredPerSec == 256
                        && r.mAmperage == 1),
            "missing controller research");
    }

    private void construct(World world, ItemStack item) {
        var shape = MultiblockStructureLoader.load("mega_wiremill");
        require(shape.length == 55 && shape[49][0].charAt(35) == '~', "controller origin");
        int blocks = 0;
        for (int row = 0; row < shape.length; row++) {
            require(shape[row].length == 79, "depth");
            for (int z = 0; z < shape[row].length; z++) {
                String line = shape[row][z];
                require(line.length() == 102, "width");
                for (int x = 0; x < line.length(); x++) {
                    char symbol = line.charAt(x);
                    if (symbol == ' ') continue;
                    blocks++;
                    if (symbol == 'A') coils.add(new ChunkCoordinates(35 - x, Y + 49 - row, z));
                    if (symbol == 'X') {
                        require(z == 0 && Math.abs(x - 35) <= 2 && Math.abs(row - 49) <= 2, "misplaced hatch");
                        ports.add(new ChunkCoordinates(35 - x, Y + 49 - row, z));
                    }
                }
            }
        }
        require(blocks == 46_100 && ports.size() == 24 && coils.size() == 6_164, "block, port or coil count");
        for (var port : ports) world.setBlockToAir(port.posX, port.posY, port.posZ);
        for (var coil : coils) world.setBlockToAir(coil.posX, coil.posY, coil.posZ);
        world.setBlockToAir(0, Y, 0);
        controller = place(world, new ChunkCoordinates(0, Y, 0), item);
        controller.disableWorking();
        machine = (MegaWiremill) controller.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        input = place(world, ports.get(1), ItemList.Hatch_Input_Bus_IV.get(1));
        place(world, ports.get(2), ItemList.Hatch_Output_Bus_IV.get(1));
        place(world, ports.get(3), ItemList.Hatch_Maintenance.get(1));
        require(!machine.checkStructure(true, controller), "formed without energy");
        power = place(world, ports.get(0), ItemList.Hatch_Energy_UHV.get(1));
        form();
        checkFixedPorts(world);
        require(machine.getMaxParallelRecipes() == 131_072, "default coil tier");
        var structure = StructureTooltipReader.readStructure(machine);
        var performance = MultiblockPerformanceReader.readPerformance(machine, structure);
        var stats = performance.stats();
        require(
            structure.size()
                .equals(new StructureSummary.Size(102, 55, 79)) && stats.parallels() == 131_072
                && stats.recipeThreads() == 128
                && stats.speed() == 8
                && stats.energyUsage() == 0.3
                && stats.perfectOverclock()
                && performance.tierBonuses()
                    .size() == 3,
            "tooltip " + performance);
    }

    private void checkFixedPorts(World world) {
        place(world, ports.get(1), ItemList.Hatch_Input_IV.get(1));
        require(!machine.checkStructure(true, controller), "fluid hatch replaced the item input");
        input = place(world, ports.get(1), ItemList.Hatch_Input_Bus_IV.get(1));
        place(world, ports.get(2), ItemList.Hatch_Output_IV.get(1));
        require(!machine.checkStructure(true, controller), "fluid hatch replaced the item output");
        place(world, ports.get(2), ItemList.Hatch_Output_Bus_IV.get(1));
        form();
        for (var pos : List.of(
            new ChunkCoordinates(-52, Y + 23, 20),
            new ChunkCoordinates(-52, Y + 23, 53),
            new ChunkCoordinates(-5, Y + 14, 44),
            new ChunkCoordinates(-5, Y + 22, 44))) {
            int x = pos.posX, y = pos.posY, z = pos.posZ;
            var casing = world.getBlock(x, y, z);
            int meta = world.getBlockMetadata(x, y, z);
            place(world, pos, ItemList.Hatch_Input_Bus_IV.get(1));
            require(!machine.checkStructure(true, controller), "accepted bus on rotating shell at " + pos);
            world.setBlock(x, y, z, casing, meta, 3);
            form();
        }
    }

    private static BaseMetaTileEntity place(World world, ChunkCoordinates pos, ItemStack stack) {
        world.setBlockToAir(pos.posX, pos.posY, pos.posZ);
        world.setBlock(pos.posX, pos.posY, pos.posZ, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(pos.posX, pos.posY, pos.posZ);
        tile.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        tile.setOwnerName("WiremillQA");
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

    private void verifyCoils(World world) {
        var first = coils.get(0);
        require(
            world.setBlockToAir(first.posX, first.posY, first.posZ) && !machine.checkStructure(true, controller),
            "formed with a missing coil");
        placeCoil(world, first, HeatingCoilLevel.UHV);
        require(!machine.checkStructure(true, controller), "formed with mixed coils");
        for (var pos : coils) placeCoil(world, pos, HeatingCoilLevel.ZPM);
        require(!machine.checkStructure(true, controller), "formed with a full set of low coils");
        for (int n = 6; n >= 0; n--) {
            var level = HeatingCoilLevel.getFromTier((byte) (HeatingCoilLevel.UV.getTier() + n));
            for (var pos : coils) placeCoil(world, pos, level);
            form();
            int bonus = Math.min(n, 5);
            require(
                machine.getTotalRecipeThreads() == 128 && machine.getMaxParallelRecipes() == (131_072 << bonus)
                    && machine.getSpeedMultiplier() == 8 + 0.5 * bonus
                    && Math.abs(machine.getEUtMultiplier() - (0.3 - 0.02 * bonus)) < 1e-9
                    && machine.getOverclockPowerIncrease() == 4
                    && machine.getOverclockTimeReduction() == 4,
                "parameters at " + level);
        }
    }

    private static void placeCoil(World world, ChunkCoordinates pos, HeatingCoilLevel level) {
        int meta = BlockCasings5.getMetaFromCoilHeat(level);
        world.setBlock(pos.posX, pos.posY, pos.posZ, GregTechAPI.sBlockCasings5, meta, 3);
    }

    private void verifyProcessing() {
        require(
            machine.getAvailableRecipeMaps()
                .equals(List.of(wiremillRecipes)),
            "wrong recipe map");
        controller.enableWorking();
        power.setStoredEU(power.getEUCapacity());
        var circuit = GTUtility.copyAmount(1, GTUtility.getIntegratedCircuit(1));
        var copper = Materials.Copper.getIngots(3);
        var gold = GTOreDictUnificator.get(OrePrefixes.wireGt01, Materials.Gold, 5);
        input.setInventorySlotContents(0, circuit.copy());
        input.setInventorySlotContents(1, copper.copy());
        startRecipe("copper wire");
        input.setInventorySlotContents(2, gold.copy());
        startRecipe("fine gold wire");
        var inputs = machine.mInputBusses.get(0).mInventory;
        var tasks = machine.getRecipeThreadTasks();
        require(
            tasks.size() == 2 && tasks.get(0)
                .getParallels() == 3
                && tasks.get(1)
                    .getParallels() == 5
                && count(inputs, circuit) == 1
                && count(inputs, copper) == 0
                && count(inputs, gold) == 0,
            "concurrent jobs, consumption or circuit reuse");
        long before = power.getStoredEU();
        for (int tick = 0; tick < 20 && !machine.getRecipeThreadTasks()
            .isEmpty(); tick++) controller.updateEntity();
        var outputs = machine.mOutputBusses.get(0).mInventory;
        require(
            machine.getRecipeThreadTasks()
                .isEmpty() && power.getStoredEU() < before
                && count(outputs, GTOreDictUnificator.get(OrePrefixes.wireGt01, Materials.Copper, 1)) == 6
                && count(outputs, GTOreDictUnificator.get(OrePrefixes.wireFine, Materials.Gold, 1)) == 20,
            "powered delivery " + Arrays.toString(outputs));
    }

    private static int count(ItemStack[] inventory, ItemStack expected) {
        return Arrays.stream(inventory)
            .filter(stack -> stack != null && expected.isItemEqual(stack))
            .mapToInt(stack -> stack.stackSize)
            .sum();
    }

    private void verifyCapacity(World world) {
        // Keep spare power available past the one-tick floor to catch extra parallels or unnecessary overclocks.
        GTRecipeBuilder.builder()
            .itemInputs(new ItemStack(Blocks.command_block))
            .itemOutputs(new ItemStack(Items.stick))
            .duration(1)
            .eut(10)
            .addTo(wiremillRecipes);
        place(world, ports.get(4), CustomItemList.eM_energyTunnel5_UHV.get(1));
        form();
        machine.setVoidingMode(VoidingMode.VOID_ALL);
        for (int slot = 0; slot < 128; slot++) {
            input.setInventorySlotContents(0, new ItemStack(Blocks.command_block));
            input.getStackInSlot(0).stackSize = 131_073;
            startRecipe("thread " + slot);
            require(
                input.getStackInSlot(0) != null && input.getStackInSlot(0).stackSize == 1,
                "parallel cap at " + slot);
        }
        var tasks = machine.getRecipeThreadTasks();
        require(
            tasks.size() == 128 && tasks.stream()
                .allMatch(task -> task.getParallels() == 131_072 && task.getDuration() == 1 && task.getEUt() == 393_216)
                && !machine.checkProcessing()
                    .wasSuccessful()
                && input.getStackInSlot(0).stackSize == 1,
            "thread cap or EU/t " + tasks.get(0)
                .getEUt());
    }

    private void startRecipe(String name) {
        var result = machine.checkProcessing();
        require(result.wasSuccessful(), name + " " + result.getDisplayString());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
