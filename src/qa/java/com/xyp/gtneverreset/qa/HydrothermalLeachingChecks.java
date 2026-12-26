package com.xyp.gtneverreset.qa;

import static gtnhlanth.api.recipe.LanthanidesRecipeMaps.digesterRecipes;
import static gtnhlanth.api.recipe.LanthanidesRecipeMaps.dissolutionTankRecipes;
import static gtnhlanth.common.register.WerkstoffMaterialPool.DilutedRareEarthMonaziteMud;
import static gtnhlanth.common.register.WerkstoffMaterialPool.MuddyRareEarthMonaziteSolution;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.machine.multiblock.HydrothermalLeachingComplex;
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
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTUtility;
import gtnhlanth.common.register.LanthItemList;
import tectech.thing.CustomItemList;

// Run :runServer25 with -I src/qa/resources/run-machine-stress.init.gradle -PbenchOutput=build/hydrothermal-qa
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/HydrothermalLeachingChecks.java --no-configuration-cache
@Mod(
    modid = "hydrothermalqa",
    name = "Hydrothermal Leaching Complex QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class HydrothermalLeachingChecks {

    private static final int Y = 128;
    private final List<ChunkCoordinates> ports = new ArrayList<>();
    private int chunkRow = -1;
    private BaseMetaTileEntity controller, power, input;
    private HydrothermalLeachingComplex machine;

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
            if (chunkRow <= 8) {
                for (int x = -1; x <= 6; x++) world.getChunkFromChunkCoords(x, chunkRow);
                chunkRow++;
                return;
            }
            var item = GTNRItemList.HydrothermalLeachingComplex.get(1);
            verifyAssemblyLine(item);
            construct(world, item);
            verifyProcessing();
            verifyCapacity(world);
            verifyModules(world);
            Files.writeString(
                result,
                "PASS\nUEV assembly line, 109 x 73 x 145, 114256 blocks, 24 ports, missing coil rejection and repair\n"
                    + "128 x 6400 parallel operations, 129th start refused without consumption, all five modules\n"
                    + "EV supply: digester 1152 EU/t for 80 ticks, dissolution 1152 EU/t for 45 ticks\n"
                    + "Rejected an incorrect fluid ratio, ran both recipe maps concurrently and delivered both fluids\n");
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
        require(recipes.size() == 1, "expected a single controller recipe");
        var recipe = recipes.iterator()
            .next();
        require(
            recipe.mEUt == TierEU.RECIPE_UEV && recipe.mDuration == 7200
                && recipe.mInputs.length == 13
                && Arrays.stream(recipe.mInputs)
                    .allMatch(stack -> stack != null && stack.stackSize > 0)
                && ItemStack.areItemStacksEqual(recipe.mInputs[0], GTUtility.copyAmount(4, LanthItemList.DIGESTER))
                && ItemStack
                    .areItemStacksEqual(recipe.mInputs[1], GTUtility.copyAmount(4, LanthItemList.DISSOLUTION_TANK))
                && recipe.mFluidInputs.length == 2
                && recipe.mFluidInputs[0].amount == 36_864
                && recipe.mFluidInputs[1].amount == 9_216,
            "controller ingredients, duration or voltage");
    }

    private void construct(World world, ItemStack item) {
        var shape = MultiblockStructureLoader.load("hydrothermal_leaching_complex");
        require(shape.length == 73 && shape[60][9].charAt(96) == '~', "controller origin");
        ChunkCoordinates coil = null;
        int blocks = 0;
        for (int row = 0; row < shape.length; row++) {
            require(shape[row].length == 145, "depth");
            for (int z = 0; z < shape[row].length; z++) {
                String line = shape[row][z];
                require(line.length() == 109, "width");
                for (int x = 0; x < line.length(); x++) {
                    char symbol = line.charAt(x);
                    if (symbol == ' ') continue;
                    blocks++;
                    if (symbol == 'X') ports.add(new ChunkCoordinates(96 - x, Y + 60 - row, z - 9));
                    if (symbol == 'L' && coil == null) coil = new ChunkCoordinates(96 - x, Y + 60 - row, z - 9);
                }
            }
        }
        require(blocks == 114_256 && ports.size() == 24 && coil != null, "block and port counts");
        for (var port : ports) world.setBlockToAir(port.posX, port.posY, port.posZ);
        controller = place(world, new ChunkCoordinates(0, Y, 0), item);
        controller.disableWorking();
        machine = (HydrothermalLeachingComplex) controller.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        power = place(world, ports.get(0), ItemList.Hatch_Energy_EV.get(1));
        place(world, ports.get(1), ItemList.Hatch_Maintenance.get(1));
        input = place(world, ports.get(2), ItemList.Hatch_Input_Bus_IV.get(1));
        place(world, ports.get(3), ItemList.Hatch_Output_Bus_IV.get(1));
        for (int i = 4; i < 7; i++) place(world, ports.get(i), ItemList.Hatch_Input_IV.get(1));
        for (int i = 7; i < 9; i++) place(world, ports.get(i), ItemList.Hatch_Output_IV.get(1));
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

    private void verifyProcessing() {
        require(
            machine.getTotalRecipeThreads() == 128 && machine.getMaxParallelRecipes() == 6400
                && machine.getSpeedMultiplier() == 5
                && machine.getEUtMultiplier() == 0.6
                && machine.getOverclockPowerIncrease() == 4
                && machine.getOverclockTimeReduction() == 4,
            "unmodified machine parameters");
        require(
            machine.searchesAllRecipeMaps() && !machine.supportsMachineModeSwitch()
                && machine.getAvailableRecipeMaps()
                    .containsAll(List.of(digesterRecipes, dissolutionTankRecipes)),
            "automatic recipe selection");
        controller.enableWorking();
        power.setStoredEU(power.getEUCapacity());
        MTEHatchInput water = machine.mInputHatches.get(0), mud = machine.mInputHatches.get(1);
        water.setFillableStack(Materials.Water.getFluid(10_001));
        mud.setFillableStack(MuddyRareEarthMonaziteSolution.getFluidOrGas(1000));
        input.setInventorySlotContents(0, Materials.Saltpeter.getDust(1));
        input.setInventorySlotContents(1, GTUtility.copyAmount(1, GTUtility.getIntegratedCircuit(1)));
        require(
            !machine.checkProcessing()
                .wasSuccessful() && machine.getRecipeThreadTasks()
                    .isEmpty()
                && water.mFluid.amount == 10_001
                && mud.mFluid.amount == 1000
                && ItemStack.areItemStacksEqual(input.getStackInSlot(0), Materials.Saltpeter.getDust(1)),
            "wrong 10:1 ratio consumed inputs");
        water.mFluid.amount = 10_000;
        input.setInventorySlotContents(2, GTOreDictUnificator.get(OrePrefixes.crushed, Materials.Monazite, 2));
        machine.mInputHatches.get(2)
            .setFillableStack(Materials.NitricAcid.getFluid(700));
        for (int i = 0; i < 2; i++) {
            var result = machine.checkProcessing();
            require(result.wasSuccessful(), "recipe " + i + " " + result.getDisplayString());
        }
        var tasks = machine.getRecipeThreadTasks();
        require(tasks.size() == 2, "expected two simultaneous recipes");
        // An EV hatch runs digestion at its own tier and overclocks HV dissolution once.
        require(
            tasks.stream()
                .allMatch(task -> task.getEUt() == 1152 && task.getParallels() == 1)
                && tasks.stream()
                    .anyMatch(task -> task.getDuration() == 80)
                && tasks.stream()
                    .anyMatch(task -> task.getDuration() == 45),
            "unexpected EU/t or duration " + tasks.stream()
                .map(task -> task.getEUt() + " EU/t for " + task.getDuration() + " t")
                .toList());
        for (int i = 0; i < 100 && !machine.getRecipeThreadTasks()
            .isEmpty(); i++) {
            power.setStoredEU(power.getEUCapacity());
            controller.updateEntity();
        }
        require(
            machine.getRecipeThreadTasks()
                .isEmpty()
                && machine.mInputHatches.stream()
                    .allMatch(hatch -> hatch.mFluid == null || hatch.mFluid.amount == 0)
                && machine.mOutputHatches.stream()
                    .anyMatch(
                        hatch -> MuddyRareEarthMonaziteSolution.getFluidOrGas(400)
                            .isFluidStackIdentical(hatch.mFluid))
                && machine.mOutputHatches.stream()
                    .anyMatch(
                        hatch -> DilutedRareEarthMonaziteMud.getFluidOrGas(11_000)
                            .isFluidStackIdentical(hatch.mFluid)),
            "digester and dissolution tank delivery");
    }

    private void verifyCapacity(World world) {
        // Remove output capacity as a constraint and inject bulk lots directly into the test inventories.
        machine.setVoidingMode(VoidingMode.VOID_ALL);
        var pos = ports.get(0);
        world.setBlockToAir(pos.posX, pos.posY, pos.posZ);
        place(world, pos, ItemList.Hatch_Energy_UEV.get(1));
        form();
        loadMonazite(6_401);
        var first = machine.checkProcessing();
        require(first.wasSuccessful(), "large batch " + first.getDisplayString());
        var batch = machine.getRecipeThreadTasks()
            .get(0);
        require(
            batch.getParallels() == 6_400 && batch.getEUt() == 7_372_800 && batch.getDuration() == 80,
            "single thread x" + batch.getParallels() + " at " + batch.getEUt() + " EU/t for " + batch.getDuration());
        require(
            input.getStackInSlot(0).stackSize == 2 && machine.mInputHatches.get(0).mFluid.amount == 700,
            "6401st batch was not left in the input hatches");

        // Supply the remaining threads without a voltage or amperage bottleneck.
        place(world, ports.get(14), CustomItemList.eM_energyTunnel7_UIV.get(1));
        form();
        for (int slot = 1; slot < 128; slot++) {
            loadMonazite(6_400);
            var start = machine.checkProcessing();
            require(start.wasSuccessful(), "slot " + slot + " " + start.getDisplayString());
        }
        loadMonazite(1);
        var tasks = machine.getRecipeThreadTasks();
        require(
            tasks.size() == 128 && tasks.stream()
                .allMatch(task -> task.getParallels() == 6_400)
                && !machine.checkProcessing()
                    .wasSuccessful()
                && input.getStackInSlot(0).stackSize == 2
                && machine.mInputHatches.get(0).mFluid.amount == 700,
            "128-thread capacity or input accounting");
    }

    private void loadMonazite(int batches) {
        var ore = GTOreDictUnificator.get(OrePrefixes.crushed, Materials.Monazite, 1);
        input.setInventorySlotContents(0, ore);
        input.getStackInSlot(0).stackSize = 2 * batches;
        machine.mInputHatches.get(0)
            .setFillableStack(Materials.NitricAcid.getFluid(700 * batches));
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
            ports.get(9 + i),
            modules.get(i)
                .get(1));
        form();
        require(
            machine.getParameterModules()
                .size() == modules.size() && machine.getTotalRecipeThreads() == 129
                && machine.getMaxParallelRecipes() == 6400 * 9
                && machine.getSpeedMultiplier() == 10
                && machine.getEUtMultiplier() == 0.6 * 0.95
                && machine.getOverclockTimeReduction() == 8,
            "parameter modules did not apply");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
