package com.xyp.gtneverreset.qa;

import static gregtech.api.recipe.RecipeMaps.benderRecipes;
import static gregtech.api.recipe.RecipeMaps.formingPressRecipes;
import static gregtech.api.recipe.RecipeMaps.hammerRecipes;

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

import com.xyp.gtneverreset.common.machine.multiblock.MegaPresser;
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
import gregtech.api.enums.TierEU;
import gregtech.api.enums.VoidingMode;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;
import gregtech.common.blocks.BlockCasings5;
import tectech.recipe.TecTechRecipeMaps;
import tectech.thing.CustomItemList;

// Run :runServer25 with -I src/qa/resources/run-machine-stress.init.gradle -PbenchOutput=build/mega-presser-qa
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/MegaPresserChecks.java --no-configuration-cache
@Mod(modid = "megapresserqa", name = "Mega Presser QA", version = "1", dependencies = "required-after:gtneverreset")
public final class MegaPresserChecks {

    private static final int Y = 128;
    private static final UUID OWNER = UUID.fromString("8cf15657-5fa4-4514-8e9d-9c8a527322bd");
    private final List<ChunkCoordinates> ports = new ArrayList<>();
    private final List<ChunkCoordinates> coils = new ArrayList<>();
    private int chunkRow = -2;
    private BaseMetaTileEntity controller, power, input;
    private MegaPresser machine;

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
            if (chunkRow <= 2) {
                for (int x = -1; x <= 4; x++) world.getChunkFromChunkCoords(x, chunkRow);
                chunkRow++;
                return;
            }
            var item = GTNRItemList.MegaPresser.get(1);
            verifyAssemblyLine(item);
            construct(world, item);
            verifyCoils(world);
            verifyProcessing();
            verifyCapacity(world);
            Files.writeString(
                result,
                "PASS\nUHV assembly and research, 79 x 74 x 64, 52232 blocks, 24 ports and 504 coils\n"
                    + "No moving ports or controller, hatch rejection and repair on both press heads\n"
                    + "All eight coil tiers, rejection of missing, mixed and low coils, repair and tooltip\n"
                    + "Three concurrent native recipes, circuit and mold preserved, item and fluid delivery\n"
                    + "128 x 32768 one-tick operations, exact power and input accounting, 129th start refused\n");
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
        require(
            recipe.mEUt == TierEU.RECIPE_UHV && recipe.mDuration == 1_200
                && recipe.mInputs.length == 14
                && Arrays.stream(recipe.mInputs)
                    .allMatch(stack -> stack != null && stack.getItem() != null && stack.stackSize > 0)
                && recipe.mFluidInputs.length == 4
                && Arrays.stream(recipe.mFluidInputs)
                    .allMatch(stack -> stack != null && stack.getFluid() != null && stack.amount > 0),
            "controller ingredients, duration or voltage");
        require(
            TecTechRecipeMaps.researchableALRecipeList.stream()
                .anyMatch(
                    r -> item.isItemEqual(r.mOutput) && ItemList.IndustrialFormingPress.get(1)
                        .isItemEqual(r.mResearchItem)
                        && r.mEUt == TierEU.RECIPE_UHV
                        && r.mComputation == 1_024_000
                        && r.mComputationRequiredPerSec == 256
                        && r.mAmperage == 1),
            "controller research");
    }

    private void construct(World world, ItemStack item) {
        var shape = MultiblockStructureLoader.load("mega_presser");
        require(shape.length == 74 && shape[68][17].charAt(64) == '~', "controller origin");
        int blocks = 0;
        ChunkCoordinates mainHead = null, sideHead = null;
        for (int row = 0; row < shape.length; row++) {
            require(shape[row].length == 64, "depth");
            int y = shape.length - 1 - row;
            for (int z = 0; z < shape[row].length; z++) {
                String line = shape[row][z];
                require(line.length() == 79, "width");
                for (int x = 0; x < line.length(); x++) {
                    char symbol = line.charAt(x);
                    if (symbol == ' ') continue;
                    blocks++;
                    boolean main = x >= 21 && x <= 59 && y >= 23 && y <= 32 && z >= 31 && z <= 50;
                    boolean side = x >= 6 && x <= 14 && y >= 20 && y <= 25 && z >= 14 && z <= 22;
                    if (symbol == 'X' || symbol == '~') {
                        boolean mainRod = x >= 34 && x <= 46 && y >= 33 && y <= 41 && z >= 35 && z <= 47;
                        boolean sideRod = x >= 7 && x <= 13 && y >= 26 && y <= 28 && z >= 16 && z <= 22;
                        require(!main && !side && !mainRod && !sideRod, "port or controller on moving part");
                    }
                    if (main && symbol == 'F' && mainHead == null)
                        mainHead = new ChunkCoordinates(64 - x, Y + 68 - row, z - 17);
                    if (side && symbol == 'E' && sideHead == null)
                        sideHead = new ChunkCoordinates(64 - x, Y + 68 - row, z - 17);
                    if (symbol == 'X') ports.add(new ChunkCoordinates(64 - x, Y + 68 - row, z - 17));
                    if (symbol == 'B') coils.add(new ChunkCoordinates(64 - x, Y + 68 - row, z - 17));
                }
            }
        }
        require(blocks == 52_232 && ports.size() == 24 && coils.size() == 504, "block, port or coil count");
        for (var port : ports) world.setBlockToAir(port.posX, port.posY, port.posZ);
        for (var coil : coils) world.setBlockToAir(coil.posX, coil.posY, coil.posZ);
        world.setBlockToAir(0, Y, 0);
        controller = place(world, new ChunkCoordinates(0, Y, 0), item);
        controller.disableWorking();
        machine = (MegaPresser) controller.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        input = place(world, ports.get(1), ItemList.Hatch_Input_Bus_IV.get(1));
        place(world, ports.get(2), ItemList.Hatch_Output_Bus_IV.get(1));
        place(world, ports.get(3), ItemList.Hatch_Maintenance.get(1));
        require(!machine.checkStructure(true, controller), "formed without energy");
        power = place(world, ports.get(0), ItemList.Hatch_Energy_UHV.get(1));
        form();
        require(machine.getMaxParallelRecipes() == 32_768, "default construction");
        place(world, ports.get(4), ItemList.Hatch_Input_IV.get(1));
        place(world, ports.get(5), ItemList.Hatch_Output_IV.get(1));
        form();
        require(mainHead != null && sideHead != null, "missing press head casings");
        verifyHatchRejection(world, mainHead);
        verifyHatchRejection(world, sideHead);
        var structure = StructureTooltipReader.readStructure(machine);
        var stats = MultiblockPerformanceReader.readPerformance(machine, structure)
            .stats();
        require(
            structure.size()
                .equals(new StructureSummary.Size(79, 74, 64)) && stats.parallels() == 32_768
                && stats.recipeThreads() == 128
                && stats.speed() == 5
                && stats.energyUsage() == 0.4
                && stats.perfectOverclock(),
            "tooltip " + stats);
    }

    private void verifyHatchRejection(World world, ChunkCoordinates pos) {
        int x = pos.posX, y = pos.posY, z = pos.posZ;
        var block = world.getBlock(x, y, z);
        int meta = world.getBlockMetadata(x, y, z);
        place(world, pos, ItemList.Hatch_Input_IV.get(1));
        require(!machine.checkStructure(true, controller), "accepted input hatch on press head at " + pos);
        world.setBlock(x, y, z, block, meta, 3);
        form();
    }

    private static BaseMetaTileEntity place(World world, ChunkCoordinates pos, ItemStack stack) {
        world.setBlock(pos.posX, pos.posY, pos.posZ, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(pos.posX, pos.posY, pos.posZ);
        tile.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        tile.setOwnerName("PresserQA");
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
            "formed with missing coil");
        placeCoil(world, first, HeatingCoilLevel.UV);
        require(!machine.checkStructure(true, controller), "formed with mixed coils");
        for (var pos : coils) placeCoil(world, pos, HeatingCoilLevel.LuV);
        require(!machine.checkStructure(true, controller), "formed with a full set of low coils");
        for (int n = 7; n >= 0; n--) {
            var level = HeatingCoilLevel.getFromTier((byte) (HeatingCoilLevel.ZPM.getTier() + n));
            for (var pos : coils) placeCoil(world, pos, level);
            form();
            require(
                machine.getTotalRecipeThreads() == 128 && machine.getMaxParallelRecipes() == (32_768 << (n / 2))
                    && machine.getSpeedMultiplier() == 5
                    && machine.getEUtMultiplier() == 0.4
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
            machine.searchesAllRecipeMaps() && !machine.supportsMachineModeSwitch()
                && machine.getAvailableRecipeMaps()
                    .equals(List.of(benderRecipes, hammerRecipes, formingPressRecipes)),
            "automatic recipe selection");
        controller.enableWorking();
        power.setStoredEU(power.getEUCapacity());
        // Load the hammer before inserting the circuit that would also let the bender process the iron.
        input.setInventorySlotContents(0, Materials.Iron.getIngots(3));
        startRecipe("iron hammering");
        require(input.getStackInSlot(0) == null, "iron consumption");
        var circuit = GTUtility.copyAmount(1, GTUtility.getIntegratedCircuit(1));
        var mold = ItemList.Shape_Mold_Ingot.get(1);
        input.setInventorySlotContents(0, Materials.Copper.getIngots(1));
        input.setInventorySlotContents(1, circuit.copy());
        input.setInventorySlotContents(2, Materials.Brick.getDust(1));
        input.setInventorySlotContents(3, mold.copy());
        startRecipe("copper bending");
        startRecipe("brick forming");
        var inputs = machine.mInputBusses.get(0).mInventory;
        require(
            machine.getRecipeThreadTasks()
                .size() == 3 && count(inputs, circuit) == 1
                && count(inputs, mold) == 1
                && count(inputs, Materials.Copper.getIngots(1)) == 0
                && count(inputs, Materials.Brick.getDust(1)) == 0,
            "three concurrent tasks or catalyst consumption");

        GTRecipeBuilder.builder()
            .itemInputs(new ItemStack(Items.firework_charge))
            .fluidInputs(Materials.Water.getFluid(144))
            .itemOutputs(new ItemStack(Items.emerald))
            .fluidOutputs(Materials.Gold.getMolten(144))
            .duration(20)
            .eut(30)
            .addTo(hammerRecipes);
        input.setInventorySlotContents(4, new ItemStack(Items.firework_charge));
        var water = machine.mInputHatches.get(0);
        water.setFillableStack(Materials.Water.getFluid(144));
        startRecipe("fluid hammering");
        var task = machine.getRecipeThreadTasks()
            .get(3);
        // At 5x speed, one perfect overclock takes four ticks to one tick.
        require(
            task.getDuration() == 1 && task.getEUt() == 48 && (water.mFluid == null || water.mFluid.amount == 0),
            "fluid recipe " + task.getEUt() + " EU/t for " + task.getDuration() + " ticks");
        long before = power.getStoredEU();
        for (int tick = 0; tick < 20 && !machine.getRecipeThreadTasks()
            .isEmpty(); tick++) controller.updateEntity();
        var outputs = machine.mOutputBusses.get(0).mInventory;
        require(
            machine.getRecipeThreadTasks()
                .isEmpty() && power.getStoredEU() < before
                && count(outputs, Materials.Iron.getPlates(1)) == 2
                && count(outputs, Materials.Copper.getPlates(1)) == 1
                && count(outputs, new ItemStack(Items.brick)) == 1
                && count(outputs, new ItemStack(Items.emerald)) == 1
                && Materials.Gold.getMolten(144)
                    .isFluidStackIdentical(machine.mOutputHatches.get(0).mFluid),
            "three-map powered delivery " + Arrays.toString(outputs));
    }

    private static int count(ItemStack[] inventory, ItemStack expected) {
        return Arrays.stream(inventory)
            .filter(stack -> stack != null && expected.isItemEqual(stack))
            .mapToInt(stack -> stack.stackSize)
            .sum();
    }

    private void verifyCapacity(World world) {
        // Test a sub-tick recipe with enough available power to exceed the intended parallel cap.
        GTRecipeBuilder.builder()
            .itemInputs(new ItemStack(Blocks.command_block))
            .itemOutputs(new ItemStack(Items.stick))
            .duration(1)
            .eut(10)
            .addTo(hammerRecipes);
        place(world, ports.get(6), CustomItemList.eM_energyTunnel5_UHV.get(1));
        form();
        machine.setVoidingMode(VoidingMode.VOID_ALL);
        for (int slot = 0; slot < 128; slot++) {
            input.setInventorySlotContents(0, new ItemStack(Blocks.command_block));
            input.getStackInSlot(0).stackSize = 32_769;
            startRecipe("thread " + slot);
            require(
                input.getStackInSlot(0) != null && input.getStackInSlot(0).stackSize == 1,
                "consumption on thread " + slot);
        }
        var tasks = machine.getRecipeThreadTasks();
        require(
            tasks.size() == 128 && tasks.stream()
                .allMatch(task -> task.getParallels() == 32_768 && task.getDuration() == 1 && task.getEUt() == 131_072)
                && !machine.checkProcessing()
                    .wasSuccessful()
                && input.getStackInSlot(0).stackSize == 1,
            "thread or power limit " + tasks.get(0)
                .getEUt() + " EU/t");
    }

    private void startRecipe(String name) {
        var result = machine.checkProcessing();
        require(result.wasSuccessful(), name + " " + result.getDisplayString());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
