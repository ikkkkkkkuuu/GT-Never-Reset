package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.machine.multiblock.GtlPcbFactoryController;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.casing.Casings;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.enums.TierEU;
import gregtech.api.enums.VoidingMode;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.metatileentity.implementations.MTEHatchNanite;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gregtech.api.util.GTRecipeConstants;
import gregtech.api.util.GTUtility;

// Run with run-machine-stress.init.gradle and
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/GtlPcbFactoryChecks.java
@Mod(modid = "gtlpcbqa", name = "GTL PCB Factory QA", version = "1", dependencies = "required-after:gtneverreset")
public final class GtlPcbFactoryChecks {

    private static final int Y = 128;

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
            Files.writeString(result, "PASS\n" + verify(server.worldServerForDimension(0)));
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

    private static String verify(World world) {
        ItemStack item = GTNRItemList.GtlPcbFactory.get(1);
        require(item.getItemDamage() == 29445, "controller ID");
        require(
            RecipeAssemblyLine.sAssemblylineRecipes.stream()
                .anyMatch(r -> item.isItemEqual(r.mOutput) && r.mDuration == 600 && r.mEUt == TierEU.RECIPE_UHV),
            "missing UHV assembly line recipe");
        var shape = MultiblockStructureLoader.load("gtl_pcb_factory");
        require(
            shape.length == 34 && shape[0].length == 45 && shape[0][0].length() == 77 && shape[22][4].charAt(69) == '~',
            "shape dimensions or controller offset");
        long ports = Arrays.stream(shape)
            .flatMap(Arrays::stream)
            .flatMapToInt(String::chars)
            .filter(c -> c == '#')
            .count();
        require(ports == 24, "hatch positions " + ports);
        for (int cx = -1; cx <= 4; cx++) for (int cz = -1; cz <= 2; cz++) world.getChunkFromChunkCoords(cx, cz);
        var controller = place(world, 0, 0, item);
        var machine = (GtlPcbFactoryController) controller.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        var input = place(world, -2, 2, ItemList.Hatch_Input_Bus_UV.get(1));
        place(world, -1, 2, ItemList.Hatch_Output_Bus_UV.get(1));
        place(world, -1, 1, ItemList.Hatch_Output_Bus_UV.get(1));
        var energy = place(world, 0, 2, ItemList.Hatch_Energy_UHV.get(1));
        place(world, 1, 2, ItemList.Hatch_Maintenance.get(1));
        var nanites = (MTEHatchNanite) place(world, 2, 2, ItemList.Hatch_Nanite.get(1)).getMetaTileEntity();
        for (int x = 0; x < 2; x++) place(world, x, 1, ItemList.Hatch_Input_UV.get(1));
        require(machine.checkStructure(true, controller), "formation failed");
        int[] pos = new int[3];
        machine.getExtendedFacing()
            .getWorldOffset(new int[] { -69, -11, 8 }, pos);
        int x = pos[0], y = pos[1] + Y, z = pos[2];
        var casing = world.getBlock(x, y, z);
        int meta = world.getBlockMetadata(x, y, z);
        require(
            world.setBlockToAir(x, y, z) && !machine.checkStructure(true, controller),
            "missing far casing accepted");
        world.setBlock(x, y, z, casing, meta, 3);
        require(machine.checkStructure(true, controller), "failed to reform");
        machine.fixAllIssues();
        machine.mStartUpCheck = -1;
        machine.mUpdate = 1000;
        machine.setBatchMode(false);
        require(machine.getTotalRecipeThreads() == 128, "base thread count");
        require(machine.getMaxParallelRecipes() == 6400, "base parallel limit");
        verifyModifiers(machine, Materials.TranscendentMetal.getNanite(64), 5 / 0.36, 0.15);
        verifyModifiers(machine, Materials.Gold.getNanite(64), 5 / 0.68, 0.60);
        verifyModifiers(machine, null, 5, 0.60);
        require(machine.getOverclockTimeReduction() == 4 && machine.getOverclockPowerIncrease() == 4, "perfect OC");
        String produced = verifyRecipe(machine, controller, input, energy, nanites);
        verifyUpgrade(world, machine, controller, input, nanites, shape);
        verifyModules(world, machine, controller);
        return "UHV assembly line, 24 ports, formation, broken and repaired casing, nanite modifiers and gating\n"
            + "128 threads, 6400 parallel limit, 5x speed, 60% EU/t, perfect overclock\n"
            + "Tier III upgrade, 128 x 6400 scheduled on laser power, all five parameter module types\n"
            + produced;
    }

    private static GTRecipe findRecipe(Materials material) {
        return RecipeMaps.pcbFactoryRecipes.getAllRecipes()
            .stream()
            .filter(r -> r.getMetadata(GTRecipeConstants.PCB_NANITE_MATERIAL) == material)
            .filter(r -> r.mFluidInputs.length == 2 && r.mOutputs.length == 1)
            .min(Comparator.comparingInt(r -> r.mEUt))
            .orElseThrow();
    }

    private static void supply(GtlPcbFactoryController machine, BaseMetaTileEntity input, GTRecipe recipe) {
        supply(machine, input, recipe, 1);
    }

    private static void supply(GtlPcbFactoryController machine, BaseMetaTileEntity input, GTRecipe recipe, int count) {
        for (int i = 0; i < recipe.mInputs.length; i++) {
            ItemStack stack = recipe.mInputs[i].copy();
            stack.stackSize = Math.max(1, stack.stackSize * count);
            if (count == 1) input.setInventorySlotContents(i, stack);
            else machine.mInputBusses.get(0).mInventory[i] = stack;
        }
        for (int i = 0; i < recipe.mFluidInputs.length; i++) {
            MTEHatchInput tank = machine.mInputHatches.get(i);
            var fluid = recipe.mFluidInputs[i].copy();
            fluid.amount *= count;
            tank.setFillableStack(fluid);
        }
    }

    private static String verifyRecipe(GtlPcbFactoryController machine, BaseMetaTileEntity controller,
        BaseMetaTileEntity input, BaseMetaTileEntity energy, MTEHatchNanite nanites) {
        var recipe = findRecipe(Materials.Silver);
        supply(machine, input, recipe);
        energy.setStoredEU(energy.getEUCapacity());
        controller.enableWorking();
        require(
            !machine.checkProcessing()
                .wasSuccessful(),
            "started without silver nanites");
        nanites.setItemStack(Materials.Gold.getNanite(1));
        nanites.setItemCount(1);
        require(
            !machine.checkProcessing()
                .wasSuccessful(),
            "gold substituted for silver");
        nanites.setItemStack(Materials.Silver.getNanite(1));
        for (int i = 0; i < 128; i++) {
            if (i != 0) supply(machine, input, recipe);
            var start = machine.checkProcessing();
            require(start.wasSuccessful(), "thread " + i + " failed " + start.getDisplayString());
        }
        var jobs = machine.getRecipeThreadTasks();
        require(jobs.size() == 128, "concurrent jobs " + jobs.size());
        int duration = jobs.stream()
            .mapToInt(job -> job.getDuration())
            .max()
            .orElseThrow();
        long before = energy.getStoredEU();
        for (int i = 0; i < duration + 10 && !machine.getRecipeThreadTasks()
            .isEmpty(); i++) controller.updateEntity();
        require(
            machine.getRecipeThreadTasks()
                .isEmpty() && energy.getStoredEU() < before,
            "powered completion");
        require(nanites.getItemCount() == 1, "consumed nanites");
        require(
            machine.mInputHatches.stream()
                .allMatch(h -> h.getFluidAmount() == 0),
            "unconsumed etchant");
        for (int i = 0; i < input.getSizeInventory(); i++) {
            ItemStack left = input.getStackInSlot(i);
            require(left == null || GTUtility.areStacksEqual(left, GTUtility.getIntegratedCircuit(2)), "left " + left);
        }
        int delivered = machine.mOutputBusses.stream()
            .flatMap(output -> Arrays.stream(output.mInventory))
            .filter(s -> GTUtility.areStacksEqual(recipe.mOutputs[0], s))
            .mapToInt(s -> s.stackSize)
            .sum();
        require(
            delivered == 128 * recipe.mOutputs[0].stackSize,
            "delivered " + delivered + " expected 128 x " + recipe.mOutputs[0]);
        return "128 simultaneous jobs delivered " + delivered
            + " boards using "
            + (before - energy.getStoredEU())
            + " EU\n";
    }

    private static void verifyUpgrade(World world, GtlPcbFactoryController machine, BaseMetaTileEntity controller,
        BaseMetaTileEntity input, MTEHatchNanite nanites, String[][] shape) {
        var recipe = findRecipe(Materials.Gold);
        supply(machine, input, recipe);
        nanites.setItemStack(Materials.Gold.getNanite(1));
        require(
            !machine.checkProcessing()
                .wasSuccessful(),
            "tier III on standard casing");
        var casing = Casings.RadiationProofPhotolithographicFrameworkCasing;
        int upgraded = 0;
        for (int y = 0; y < shape.length; y++) {
            for (int z = 0; z < shape[y].length; z++) {
                String row = shape[y][z];
                for (int x = row.indexOf('N'); x >= 0; x = row.indexOf('N', x + 1)) {
                    world.setBlock(69 - x, Y + 22 - y, z - 4, casing.getBlock(), casing.getBlockMeta(), 3);
                    if (++upgraded == 1) require(!machine.checkStructure(true, controller), "mixed casings");
                }
            }
        }
        var laser = new ItemStack(GregTechAPI.sBlockMachines, 1, MetaTileEntityIDs.UHV256AtLaserTargetHatch.ID);
        var power = place(world, 0, 2, laser);
        require(upgraded == 278 && machine.checkStructure(true, controller), "tier III structure with laser");
        power.setStoredEU(power.getEUCapacity());
        // Bypass physical bus and tank sizes to isolate scheduler capacity from I/O throughput.
        machine.setVoidingMode(VoidingMode.VOID_ALL);
        for (int i = 0; i < 128; i++) {
            supply(machine, input, recipe, 6400);
            var result = machine.checkProcessing();
            require(result.wasSuccessful(), "tier III job " + i + " failed " + result.getDisplayString());
        }
        var jobs = machine.getRecipeThreadTasks();
        require(
            jobs.size() == 128 && jobs.stream()
                .allMatch(job -> job.getParallels() == 6400),
            "expected 819200 parallel operations, got " + jobs.stream()
                .mapToInt(job -> job.getParallels())
                .sum());
        controller.updateEntity();
        require(
            power.getStoredEU() < power.getEUCapacity() && jobs.stream()
                .allMatch(job -> job.getProgress() > 0),
            "laser did not power all 128 jobs");
        place(world, 0, -1, laser);
        require(!machine.checkStructure(true, controller), "duplicate laser hatch");
    }

    private static void verifyModules(World world, GtlPcbFactoryController machine, BaseMetaTileEntity controller) {
        place(world, -2, -1, GTNRItemList.ThreadControllerT1.get(1));
        place(world, -1, -1, GTNRItemList.StaticParallelControllerT1.get(1));
        place(world, 0, -1, GTNRItemList.StaticSpeedControllerT1.get(1));
        place(world, 1, -1, GTNRItemList.PowerConsumptionControllerT1.get(1));
        place(world, 2, -1, GTNRItemList.PerfectOverclockController.get(1));
        require(machine.checkStructure(true, controller), "valid parameter modules");
        require(machine.getTotalRecipeThreads() == 129 && machine.getMaxParallelRecipes() == 57600, "capacity modules");
        require(machine.getOverclockTimeReduction() == 8 && machine.getOverclockPowerIncrease() == 4, "OC module");
        verifyModifiers(machine, Materials.TranscendentMetal.getNanite(64), 10 / 0.36, 0.15 * 0.95);
        place(world, 0, -2, GTNRItemList.ThreadControllerT1.get(1));
        require(!machine.checkStructure(true, controller), "duplicate thread module");
    }

    private static void verifyModifiers(GtlPcbFactoryController machine, ItemStack stack, double speed, double power) {
        machine.setInventorySlotContents(machine.getControllerSlotIndex(), stack);
        require(Math.abs(machine.getSpeedMultiplier() - speed) < 1e-8, "speed for " + stack);
        require(Math.abs(machine.getEUtMultiplier() - power) < 1e-8, "power for " + stack);
    }

    private static BaseMetaTileEntity place(World world, int x, int dy, ItemStack stack) {
        world.setBlockToAir(x, Y + dy, 0);
        world.setBlock(x, Y + dy, 0, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, Y + dy, 0);
        tile.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        tile.setFrontFacing(ForgeDirection.NORTH);
        tile.updateEntity();
        return tile;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
