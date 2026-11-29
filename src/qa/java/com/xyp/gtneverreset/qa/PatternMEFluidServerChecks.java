package com.xyp.gtneverreset.qa;

import java.lang.management.ManagementFactory;
import java.lang.management.MemoryType;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import com.xyp.gtneverreset.common.machine.multiblock.LargeOreProcessor;
import com.xyp.gtneverreset.common.me.PatternMEOutput;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import gregtech.api.enums.VoidingMode;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.util.FluidEjectionHelper;
import gregtech.api.util.VoidProtectionHelper;

@Mod(
    modid = "patternmefluidserverqa",
    name = "Pattern ME fluid dedicated-server QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class PatternMEFluidServerChecks {

    private static final int EJECTION_PARALLELS = 12_500_000;
    private static final int FLUID_PER_PARALLEL = Integer.MAX_VALUE;
    private static final String OUTPUT_CACHE = "patternMEFluidOutput";

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) throws Throwable {
        MinecraftServer server = MinecraftServer.getServer();
        Path result = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            Files.writeString(result, "PASS\n" + run(server.worldServerForDimension(0)));
        } catch (Throwable failure) {
            Files.writeString(result, "FAIL " + failure + "\n");
            throw failure;
        } finally {
            server.initiateShutdown();
        }
    }

    private static String run(World world) {
        var controller = (LargeOreProcessor) tile(world, GTNRMachineID.LargeOreProcessor.id).getMetaTileEntity();
        var hatchTile = tile(world, GTNRMachineID.SuperCraftingInputME.id);
        var hatch = (SuperMTEHatchCraftingInputME) hatchTile.getMetaTileEntity();
        var output = hatch.getMEOutput();
        controller.setVoidingMode(VoidingMode.VOID_NONE);
        check(controller.protectsExcessFluid(), "fluid void protection is disabled");
        check(controller.addInputBusToMachineList(hatchTile, 0), "controller rejected Pattern ME hatch");

        var water = new FluidStack(FluidRegistry.WATER, FLUID_PER_PARALLEL);
        var lava = new FluidStack(FluidRegistry.LAVA, FLUID_PER_PARALLEL);
        var fluids = new FluidStack[] { water, lava };
        check(
            controller.getOutputHatches(fluids)
                .equals(List.of(output.fluidOutput)),
            "Pattern ME output mixin routing");
        long heapBefore = ManagementFactory.getMemoryMXBean()
            .getHeapMemoryUsage()
            .getUsed();
        var heapPools = ManagementFactory.getMemoryPoolMXBeans()
            .stream()
            .filter(pool -> pool.getType() == MemoryType.HEAP)
            .toList();
        heapPools.forEach(pool -> pool.resetPeakUsage());

        long start = System.nanoTime();
        assertParallels(controller, fluids, Integer.MAX_VALUE, Integer.MAX_VALUE);
        long precheckMillis = (System.nanoTime() - start) / 1_000_000;
        check(
            snapshot(output).getTagList(OUTPUT_CACHE, 10)
                .tagCount() == 0,
            "precheck committed output");

        start = System.nanoTime();
        var ejection = new FluidEjectionHelper(controller.getOutputHatches(fluids), controller.protectsExcessFluid());
        check(
            ejection.ejectFluids(List.of(fluids), EJECTION_PARALLELS) == EJECTION_PARALLELS,
            "output lost fluid before commit");
        ejection.commit();
        var cached = snapshot(output).getTagList(OUTPUT_CACHE, 10);
        check(cached.tagCount() == 2, "different fluids did not remain separate");
        long perFluid = Math.multiplyExact((long) FLUID_PER_PARALLEL, EJECTION_PARALLELS);
        for (int i = 0; i < cached.tagCount(); i++) {
            check(
                cached.getCompoundTagAt(i)
                    .getLong("amount") == perFluid,
                "wrong committed long amount");
        }
        long ejectionMillis = (System.nanoTime() - start) / 1_000_000;

        var oneLiter = new FluidStack(FluidRegistry.WATER, 1);
        var cachedWater = new NBTTagCompound();
        var entry = new NBTTagCompound();
        entry.setTag("stack", oneLiter.writeToNBT(new NBTTagCompound()));
        entry.setLong("amount", Long.MAX_VALUE - 3);
        var entries = new NBTTagList();
        entries.appendTag(entry);
        cachedWater.setTag(OUTPUT_CACHE, entries);
        output.load(cachedWater);
        assertParallels(controller, new FluidStack[] { oneLiter }, 10, 3);
        check(
            snapshot(output).getTagList(OUTPUT_CACHE, 10)
                .getCompoundTagAt(0)
                .getLong("amount") == Long.MAX_VALUE - 3,
            "capacity precheck changed the committed cache");

        long heapPoolPeakTotal = heapPools.stream()
            .mapToLong(
                pool -> pool.getPeakUsage()
                    .getUsed())
            .sum();
        return "fluidVoidProtection=" + controller.protectsExcessFluid()
            + "\nprecheckedParallels="
            + Integer.MAX_VALUE
            + "\nprecheckedLiters="
            + 2L * FLUID_PER_PARALLEL * Integer.MAX_VALUE
            + "\nprecheckMillis="
            + precheckMillis
            + "\nejectedFragments="
            + 2L * EJECTION_PARALLELS
            + "\nperFluidLitersCommitted="
            + perFluid
            + "\nejectionMillis="
            + ejectionMillis
            + "\nnearCapacityAcceptedParallels=3"
            + "\nheapBeforeBytes="
            + heapBefore
            + "\nheapPoolPeakTotalBytes="
            + heapPoolPeakTotal
            + "\nheapMaxBytes="
            + Runtime.getRuntime()
                .maxMemory()
            + "\n";
    }

    private static NBTTagCompound snapshot(PatternMEOutput output) {
        var nbt = new NBTTagCompound();
        output.save(nbt);
        return nbt;
    }

    private static void assertParallels(LargeOreProcessor machine, FluidStack[] fluids, int maximum, int expected) {
        var check = new VoidProtectionHelper().setMachine(machine)
            .setFluidOutputs(fluids)
            .setMaxParallel(maximum)
            .build();
        if (check.isFluidFull() || check.getMaxParallel() != expected) {
            throw new AssertionError("fluid precheck accepted " + check.getMaxParallel() + ", expected " + expected);
        }
    }

    private static void check(boolean condition, String detail) {
        if (!condition) throw new AssertionError(detail);
    }

    private static BaseMetaTileEntity tile(World world, int id) {
        var tile = new BaseMetaTileEntity();
        tile.setWorldObj(world);
        tile.setInitialValuesAsNBT(null, (short) id);
        return tile;
    }
}
