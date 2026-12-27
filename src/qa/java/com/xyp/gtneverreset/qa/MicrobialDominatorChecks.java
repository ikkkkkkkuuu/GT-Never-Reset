package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.machine.multiblock.MicrobialDominator;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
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
import gregtech.api.enums.TierEU;
import gregtech.api.enums.VoidingMode;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gtPlusPlus.core.material.MaterialMisc;
import tectech.thing.CustomItemList;

// Run :runServer25 with -I src/qa/resources/run-machine-stress.init.gradle -PbenchOutput=build/microbial-qa
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/MicrobialDominatorChecks.java --no-configuration-cache
@Mod(
    modid = "microbialqa",
    name = "Microbial Dominator QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class MicrobialDominatorChecks {

    private static final int Y = 128;
    private BaseMetaTileEntity controller, energy, input;
    private MicrobialDominator machine;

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
        var result = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            construct(server.worldServerForDimension(0));
            int count = verifyRecipes();
            verifyCapacity(server.worldServerForDimension(0));
            Files.writeString(
                result,
                "PASS\nUIV assembly line, 59 x 68 x 59, formation and repair, laser power, 64 threads x 4096 parallels\n"
                    + count
                    + " direct recipes, missing input rejection, retained circuits and exact item/fluid deliveries\n");
        } catch (Throwable failure) {
            Files.writeString(result, "FAIL " + failure + "\n");
            failure.printStackTrace();
        } finally {
            FMLCommonHandler.instance()
                .bus()
                .unregister(this);
            server.initiateShutdown();
        }
    }

    private void construct(World world) {
        var item = GTNRItemList.MicrobialDominator.get(1);
        var assembly = AssemblyLineUtils.findALRecipeByOutput(item);
        require(
            assembly.size() == 1 && assembly.iterator()
                .next().mEUt == TierEU.RECIPE_UIV,
            "missing UIV assembly recipe");
        var shape = MultiblockStructureLoader.load("microbial_dominator");
        require(
            shape.length == 68 && shape[0].length == 59 && shape[0][0].length() == 59 && shape[65][0].charAt(10) == '~',
            "shape dimensions or controller position");
        for (int x = -4; x <= 1; x++) for (int z = -1; z <= 4; z++) world.getChunkFromChunkCoords(x, z);
        controller = place(world, 0, 0, item);
        controller.disableWorking();
        machine = (MicrobialDominator) controller.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        energy = place(world, -4, 1, ItemList.Hatch_Energy_UIV.get(1));
        place(world, -3, 1, ItemList.Hatch_Maintenance.get(1));
        input = place(world, -2, 1, ItemList.Hatch_Input_Bus_UV.get(1));
        place(world, -1, 1, ItemList.Hatch_Output_Bus_UV.get(1));
        for (int x = 0; x < 3; x++) place(world, x, 1, ItemList.Hatch_Input_UV.get(1));
        place(world, 3, 1, ItemList.Hatch_Output_UV.get(1));
        require(machine.checkStructure(true, controller), "formation failed");
        require(world.setBlockToAir(3, Y + 1, 0) && !machine.checkStructure(true, controller), "missing hatch");
        place(world, 3, 1, ItemList.Hatch_Output_UV.get(1));
        require(machine.checkStructure(true, controller), "repair failed");
        machine.fixAllIssues();
        machine.mStartUpCheck = -1;
        machine.mUpdate = 1000;
        machine.setBatchMode(false);
        controller.enableWorking();
        require(
            machine.getTotalRecipeThreads() == 64 && machine.getMaxParallelRecipes() == 4096
                && machine.getSpeedMultiplier() == 16
                && machine.getEUtMultiplier() == 0.5
                && machine.getOverclockTimeReduction() == 4
                && machine.getOverclockPowerIncrease() == 4,
            "base parameters");
    }

    private int verifyRecipes() {
        var map = GTNRRecipeMaps.microbialDominatorRecipes;
        var recipes = map.getAllRecipes();
        var fluids = new HashMap<Integer, FluidStack>();
        fluids.put(1, FluidRegistry.getFluidStack("bacterialsludge", 32_000));
        if (FluidRegistry.isFluidRegistered("mutagen")) fluids.put(2, FluidRegistry.getFluidStack("mutagen", 16_000));
        fluids.put(3, Materials.GrowthMediumSterilized.getFluid(64_000));
        fluids.put(4, Materials.BioMediumSterilized.getFluid(32_000));
        fluids.put(7, MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(9_216));
        fluids.put(8, Materials.Xenoxene.getFluid(16_000));
        fluids.put(9, Materials.RadoxPolymer.getMolten(9_216));
        var items = Map.of(5, ItemList.Circuit_Chip_Stemcell.get(64), 6, ItemList.Circuit_Chip_Biocell.get(32));
        require(
            machine.getRecipeMap() == map && recipes.size() == fluids.size() + items.size(),
            "exclusive recipe pool");
        for (int id = 1; id <= 9; id++) {
            if (!fluids.containsKey(id) && !items.containsKey(id)) continue;
            ItemStack circuit = GTUtility.getIntegratedCircuit(id);
            var recipe = recipes.stream()
                .filter(
                    r -> Arrays.stream(r.mInputs)
                        .anyMatch(s -> ItemStack.areItemStacksEqual(circuit, s)))
                .findFirst()
                .orElseThrow();
            require(
                recipe.mSpecialItems == null && !recipe.mFakeRecipe
                    && !recipe.mHidden
                    && recipe.mOutputs.length + recipe.mFluidOutputs.length == 1,
                "hidden input or extra output on circuit " + id);
            for (var stack : recipe.mInputs) {
                require(
                    items.values()
                        .stream()
                        .noneMatch(stack::isItemEqual),
                    "chained cell input " + id);
            }
            for (var stack : recipe.mFluidInputs) {
                require(
                    fluids.values()
                        .stream()
                        .noneMatch(stack::isFluidEqual),
                    "chained fluid input " + id);
            }
            process(recipe, id, items.get(id), fluids.get(id));
        }
        return recipes.size();
    }

    private void process(GTRecipe recipe, int id, ItemStack expectedItem, FluidStack expectedFluid) {
        energy.setStoredEU(energy.getEUCapacity());
        supply(recipe, 1);
        var waterOrOil = machine.mInputHatches.get(0).mFluid;
        waterOrOil.amount--;
        require(
            !machine.checkProcessing()
                .wasSuccessful() && machine.getRecipeThreadTasks()
                    .isEmpty()
                && waterOrOil.amount == recipe.mFluidInputs[0].amount - 1
                && ItemStack.areItemStacksEqual(input.getStackInSlot(0), recipe.mInputs[0]),
            "incomplete lot consumed on circuit " + id);
        waterOrOil.amount++;
        var result = machine.checkProcessing();
        require(result.wasSuccessful(), "circuit " + id + " " + result.getDisplayString());
        require(
            machine.getRecipeThreadTasks()
                .size() == 1,
            "job count " + id);
        for (int i = 0; i < 80 && !machine.getRecipeThreadTasks()
            .isEmpty(); i++) {
            energy.setStoredEU(energy.getEUCapacity());
            controller.updateEntity();
        }
        require(
            machine.getRecipeThreadTasks()
                .isEmpty(),
            "unfinished job " + id);
        require(
            machine.mInputHatches.stream()
                .allMatch(h -> h.getFluidAmount() == 0),
            "unused fluid " + id);
        var left = Arrays.stream(machine.mInputBusses.get(0).mInventory)
            .filter(s -> s != null)
            .toList();
        require(
            left.size() == 1 && left.get(0).stackSize == 1
                && GTUtility.areStacksEqual(left.get(0), GTUtility.getIntegratedCircuit(id)),
            "expected only selector " + id + ", found " + left);
        var output = machine.mOutputBusses.get(0).mInventory;
        var products = Arrays.stream(output)
            .filter(s -> s != null)
            .toList();
        require(
            expectedItem == null ? products.isEmpty()
                : products.size() == 1 && ItemStack.areItemStacksEqual(products.get(0), expectedItem),
            "item output " + id + " " + products);
        var tank = machine.mOutputHatches.get(0);
        require(
            expectedFluid == null ? tank.mFluid == null : expectedFluid.isFluidStackIdentical(tank.mFluid),
            "fluid output " + id + " " + tank.mFluid);
        Arrays.fill(output, null);
        Arrays.fill(machine.mInputBusses.get(0).mInventory, null);
        tank.setFillableStack(null);
    }

    private void verifyCapacity(World world) {
        var laser = place(world, -4, 1, CustomItemList.eM_energyTunnel7_UIV.get(1));
        require(machine.checkStructure(true, controller), "formation with laser");
        laser.setStoredEU(laser.getEUCapacity());
        // Isolate the scheduler from the physical capacity of the test inventories.
        machine.setVoidingMode(VoidingMode.VOID_ALL);
        var recipes = machine.getRecipeMap()
            .getAllRecipes()
            .stream()
            .filter(r -> r.mEUt == TierEU.RECIPE_UIV)
            .toList();
        for (int slot = 0; slot < 64; slot++) {
            supply(recipes.get(slot % recipes.size()), 4096);
            var start = machine.checkProcessing();
            require(start.wasSuccessful(), "laser slot " + slot + " " + start.getDisplayString());
        }
        var jobs = machine.getRecipeThreadTasks();
        require(
            jobs.size() == 64 && jobs.stream()
                .allMatch(job -> job.getParallels() == 4096),
            "parallel capacity");
        var extra = recipes.get(0);
        supply(extra, 1);
        require(
            !machine.checkProcessing()
                .wasSuccessful() && ItemStack.areItemStacksEqual(extra.mInputs[0], input.getStackInSlot(0))
                && extra.mFluidInputs[0].isFluidStackIdentical(machine.mInputHatches.get(0).mFluid),
            "65th job consumed inputs");
    }

    private void supply(GTRecipe recipe, int batches) {
        var slots = machine.mInputBusses.get(0).mInventory;
        Arrays.fill(slots, null);
        for (int i = 0; i < recipe.mInputs.length; i++) {
            var stack = recipe.mInputs[i].copy();
            stack.stackSize = Math.max(1, stack.stackSize * batches);
            if (batches == 1) input.setInventorySlotContents(i, stack);
            else slots[i] = stack;
        }
        for (int i = 0; i < recipe.mFluidInputs.length; i++) {
            var fluid = recipe.mFluidInputs[i].copy();
            fluid.amount *= batches;
            machine.mInputHatches.get(i)
                .setFillableStack(fluid);
        }
    }

    private static BaseMetaTileEntity place(World world, int x, int dy, ItemStack stack) {
        world.setBlockToAir(x, Y + dy, 0);
        world.setBlock(x, Y + dy, 0, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, Y + dy, 0);
        tile.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        tile.setOwnerName("MicrobialQA");
        tile.setOwnerUuid(new UUID(0, 29454));
        tile.setFrontFacing(ForgeDirection.NORTH);
        tile.updateEntity();
        return tile;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
