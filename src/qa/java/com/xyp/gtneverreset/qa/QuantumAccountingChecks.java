package com.xyp.gtneverreset.qa;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;

import net.minecraft.block.Block;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.crafting.quantum.ae2.QuantumCraftingJob;
import com.xyp.gtneverreset.common.crafting.quantum.ae2.QuantumNetworkSnapshot;
import com.xyp.gtneverreset.common.crafting.quantum.api.crafting.IPatternDetails;
import com.xyp.gtneverreset.common.crafting.quantum.api.stacks.GenericStack;
import com.xyp.gtneverreset.common.crafting.quantum.api.stacks.KeyCounter;
import com.xyp.gtneverreset.common.crafting.quantum.crafting.CraftingCalculation;
import com.xyp.gtneverreset.common.crafting.quantum.crafting.CraftingPlan;

import appeng.api.AEApi;
import appeng.api.config.CraftingMode;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridHost;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.storage.data.IAEItemStack;
import appeng.me.cache.CraftingGridCache;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;

/** Replays the solver-to-accounting handoff with an identical, already-solved plan in both builds. */
@Mod(
    modid = "gtnraccountingqa",
    name = "Quantum accounting benchmark",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class QuantumAccountingChecks {

    private static final int PATTERNS = 32_768, WARMUP = 16, SAMPLES = 60;
    private int ticks;
    private boolean finished;

    @Mod.EventHandler
    public void initialize(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (finished || event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        World world = server.worldServerForDimension(0);
        if (world == null || ++ticks < 20) return;
        try {
            if (ticks == 20) {
                var drive = AEApi.instance()
                    .definitions()
                    .blocks()
                    .drive()
                    .maybeStack(1)
                    .get();
                world.setBlock(8, 80, 8, Block.getBlockFromItem(drive.getItem()), drive.getItemDamage(), 3);
                return;
            }
            var host = (IGridHost) world.getTileEntity(8, 80, 8);
            var node = host.getGridNode(ForgeDirection.UNKNOWN);
            if (node == null && ticks < 160) return;
            String report = run(world, node.getGrid());
            Files.writeString(Path.of(System.getProperty("gtnr.bench.output"), "result.txt"), "PASS\n" + report);
        } catch (Throwable failure) {
            Files.writeString(Path.of(System.getProperty("gtnr.bench.output"), "result.txt"), "FAIL\n" + failure);
            failure.printStackTrace();
        }
        finished = true;
        server.initiateShutdown();
    }

    private static String run(World world, IGrid grid) throws Exception {
        var output = AEItemStack.create(new ItemStack(Items.redstone));
        var reference = new QuantumCraftingJob<>(world, grid, null, output, CraftingMode.STANDARD, null);
        var snapshot = (QuantumNetworkSnapshot) field("snapshot").get(reference);
        var key = snapshot.getKeyFactory()
            .of(output)
            .toGeneric(1);
        var patterns = new Object2LongOpenHashMap<IPatternDetails>();
        List<GenericStack> slots = List.of(key, key, key, key);
        for (int i = 0; i < PATTERNS; i++) {
            patterns.put(new IPatternDetails() {

                public IInput[] getInputs() {
                    return new IInput[0];
                }

                public List<GenericStack> getOutputs() {
                    return slots;
                }
            }, 64L);
        }
        var plan = new CraftingPlan(
            key,
            0,
            false,
            new KeyCounter(),
            new KeyCounter(),
            new KeyCounter(),
            patterns,
            null);
        Method worker = QuantumCraftingJob.class.getDeclaredMethod("runCalculation");
        worker.setAccessible(true);
        Field calculation = field("calculation");
        long[] slices = new long[SAMPLES], endToEnd = new long[SAMPLES];
        int deferred = 0;
        for (int sample = -WARMUP; sample < SAMPLES; sample++) {
            var callbacks = new AtomicInteger();
            var job = new QuantumCraftingJob<>(
                world,
                grid,
                null,
                output,
                CraftingMode.STANDARD,
                result -> callbacks.incrementAndGet());
            var ready = new CountDownLatch(1);
            var release = new CountDownLatch(1);
            calculation.set(job, new CraftingCalculation(world, snapshot, snapshot, "benchmark", key) {

                @Override
                public CraftingPlan run() throws InterruptedException {
                    ready.countDown();
                    release.await();
                    return plan;
                }

                @Override
                public boolean simulateFor(int micros) {
                    return false;
                }
            });
            var work = CraftingGridCache.getCraftingPool()
                .submit(() -> {
                    worker.invoke(job);
                    return null;
                });
            if (!ready.await(5, TimeUnit.SECONDS)) throw new AssertionError("worker failed to start");
            long start = System.nanoTime();
            release.countDown();
            boolean pending = job.simulateFor(1);
            long slice = System.nanoTime() - start;
            work.get(5, TimeUnit.SECONDS);
            long elapsed = System.nanoTime() - start;
            if (job.simulateFor(1) || job.get(5, TimeUnit.SECONDS) != job
                || job.getPlan() != plan
                || job.getByteTotal()
                    != PATTERNS * 4L * appeng.crafting.v2.CraftingCalculations.adjustByteCost(output, 64L)
                || callbacks.get() != 1)
                throw new AssertionError("incorrect published plan, byte total or callback count");
            if (sample >= 0) {
                slices[sample] = slice;
                endToEnd[sample] = elapsed;
                if (pending) deferred++;
            }
        }
        String futureChecks = checkFutureHandoff(world, grid, output, snapshot, key);
        return "patterns=" + PATTERNS
            + ", outputSlots=4, warmup="
            + WARMUP
            + ", samples="
            + SAMPLES
            + ", deferred="
            + deferred
            + "\nsimulateFor "
            + summary(slices)
            + "\nworker complete "
            + summary(endToEnd)
            + "\n"
            + futureChecks;
    }

    private static String checkFutureHandoff(World world, IGrid grid, IAEItemStack output,
        QuantumNetworkSnapshot snapshot, GenericStack key) throws Exception {
        // The original implementation waits indefinitely in simulateFor while this fixture holds its latch closed.
        try {
            QuantumCraftingJob.class.getDeclaredMethod("needsCalculationSlice", int.class);
        } catch (NoSuchMethodException baseline) {
            return "";
        }
        var callbacks = new AtomicInteger();
        var job = QuantumCraftingJob
            .forMatrix(world, grid, null, output, CraftingMode.STANDARD, false, result -> callbacks.incrementAndGet());
        field("started").setBoolean(job, true);
        field("calculation").set(job, new CraftingCalculation(world, snapshot, snapshot, "future timeout", key) {

            @Override
            public boolean simulateFor(int micros) {
                return false;
            }
        });
        CountDownLatch accounting = (CountDownLatch) field("completion").get(job);
        var calls = new AtomicInteger();
        var grantedMillis = new AtomicInteger();
        var nativeJob = nativeJob(calls, grantedMillis, new AtomicInteger());
        // Include time consumed by creation of the native job in the caller's deadline.
        field("nativeJobFactory").set(job, (Supplier<ICraftingJob<?>>) () -> {
            try {
                Thread.sleep(24);
            } catch (InterruptedException e) {
                throw new AssertionError(e);
            }
            return nativeJob;
        });
        try {
            job.get(5, TimeUnit.MILLISECONDS);
            throw new AssertionError("timed get published a plan before accounting completed");
        } catch (TimeoutException expected) {
            if (callbacks.get() != 0 || job.isDone()) throw new AssertionError("timeout published a result");
        } finally {
            accounting.countDown();
        }
        try {
            job.get(8, TimeUnit.MILLISECONDS);
            throw new AssertionError("timed get ran fallback after its budget elapsed");
        } catch (TimeoutException expected) {
            if (calls.get() != 0 || callbacks.get() != 0)
                throw new AssertionError("native slice exceeded the deadline");
        }
        if (!job.simulateFor(3) || grantedMillis.get() != 3
            || callbacks.get() != 0
            || job.get(2, TimeUnit.SECONDS) != nativeJob
            || job.get() != nativeJob
            || !job.isDone()
            || job.simulateFor(1)
            || callbacks.get() != 1
            || calls.get() != 2) {
            throw new AssertionError("incorrect native fallback or callback lifecycle");
        }

        var cancelled = QuantumCraftingJob
            .forMatrix(world, grid, null, output, CraftingMode.STANDARD, false, result -> callbacks.incrementAndGet());
        var cancellations = new AtomicInteger();
        var nativeCancelled = nativeJob(new AtomicInteger(), new AtomicInteger(), cancellations);
        field("nativeJobFactory").set(cancelled, (Supplier<ICraftingJob<?>>) () -> nativeCancelled);
        ((CountDownLatch) field("completion").get(cancelled)).countDown();
        if (!cancelled.simulateFor(1) || !cancelled.cancel(true)
            || cancelled.simulateFor(1)
            || !cancelled.isCancelled()
            || !cancelled.isDone()
            || cancellations.get() != 1
            || callbacks.get() != 1) {
            throw new AssertionError("cancelled fallback ran or published");
        }
        try {
            cancelled.get(1, TimeUnit.SECONDS);
            throw new AssertionError("cancelled fallback produced a result");
        } catch (CancellationException expected) {}
        return "future checks PASS accounting timeout, remaining fallback budget, native callback once and cancellation\n";
    }

    private static ICraftingJob<?> nativeJob(AtomicInteger calls, AtomicInteger grantedMillis,
        AtomicInteger cancellations) {
        return (ICraftingJob<?>) Proxy.newProxyInstance(
            ICraftingJob.class.getClassLoader(),
            new Class<?>[] { ICraftingJob.class, Future.class },
            (self, method, args) -> switch (method.getName()) {
            case "simulateFor" -> {
            grantedMillis.set((int) args[0]);
            yield calls.incrementAndGet() == 1;
            }
            case "cancel" -> {
            cancellations.incrementAndGet();
            yield true;
            }
            default -> throw new AssertionError("unexpected fallback call " + method.getName());
            });
    }

    private static Field field(String name) throws Exception {
        Field f = QuantumCraftingJob.class.getDeclaredField(name);
        f.setAccessible(true);
        return f;
    }

    private static String summary(long[] samples) {
        Arrays.sort(samples);
        return "p50_ns=" + samples[(samples.length - 1) / 2]
            + ", p95_ns="
            + samples[(samples.length * 95 + 99) / 100 - 1]
            + ", max_ns="
            + samples[samples.length - 1];
    }
}
