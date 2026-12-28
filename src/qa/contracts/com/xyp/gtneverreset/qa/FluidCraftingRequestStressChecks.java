package com.xyp.gtneverreset.qa;

import java.io.File;
import java.io.IOException;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.net.URL;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import net.minecraft.entity.Entity;
import net.minecraft.init.Bootstrap;
import net.minecraft.launchwrapper.Launch;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraft.profiler.Profiler;
import net.minecraft.world.World;
import net.minecraft.world.WorldProvider;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableMap;
import com.google.common.collect.ImmutableSet;
import com.xyp.gtneverreset.common.me.request.CraftingRequests;
import com.xyp.gtneverreset.common.me.request.FluidCraftingRequests;
import com.xyp.gtneverreset.common.me.request.ItemCraftingRequests;

import appeng.api.config.Actionable;
import appeng.api.config.CraftingAllow;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.IMEMonitorHandlerReceiver;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.gameevent.TickEvent;

public final class FluidCraftingRequestStressChecks {

    private static final int HOSTS = 4_000;
    private static final int GRID_PLAN_LIMIT = 4;
    private static final int SERVER_PLAN_LIMIT = 8;
    private static final int MOCK_CPUS_PER_GRID = 32;

    public static void main(String[] args) throws ReflectiveOperationException, IOException {
        // Forge's fluid registry initializes an FML Loader, which expects LaunchWrapper.
        String[] classpath = System.getProperty("java.class.path")
            .split(File.pathSeparator);
        URL[] urls = new URL[classpath.length];
        for (int i = 0; i < classpath.length; i++) urls[i] = new File(classpath[i]).toURI()
            .toURL();
        try (LaunchClassLoader loader = new LaunchClassLoader(urls)) {
            Launch.classLoader = loader;
            Launch.blackboard = new HashMap<>();
            Thread.currentThread()
                .setContextClassLoader(loader);
            Class<?> checks = Class.forName(FluidCraftingRequestStressChecks.class.getName(), true, loader);
            checks.getMethod("runChecks", boolean.class)
                .invoke(
                    null,
                    List.of(args)
                        .contains("baseline"));
        }
    }

    public static void runChecks(boolean baseline) {
        Loader.injectData("7", "10", "99", "99", "1.7.10", "9.05", new File("."), List.of());
        Bootstrap.func_151354_b();
        World world = new MockWorld();
        IAEFluidStack water = fluid(FluidRegistry.WATER);
        IAEFluidStack lava = fluid(FluidRegistry.LAVA);
        List<IAEFluidStack> fluids = new ArrayList<>(List.of(water, lava));
        for (int i = 2; i < 64; i++) {
            Fluid extra = new Fluid("gtnr_request_stress_" + i);
            require(FluidRegistry.registerFluid(extra), "could not register distinct fixture fluid " + i);
            fluids.add(fluid(extra));
        }

        System.out
            .println("Production ME fluid request dispatcher with mocked AE stacks, grids, storage, CPUs and futures");
        checkSharedDeficit(world, water);
        checkEnoughStock(world, water);
        checkBusyCpusAndDistinctFluids(world, water, lava);
        checkOneCpuCompletion(world, water, lava);
        checkDetachPlanningHost(world, water);
        checkGridFairness(world, fluids);
        checkMostlyIdleGrids(world, water, baseline);
        checkPendingAndFailedPlan(world, water, baseline);
        if (!baseline) {
            checkStockChangeWakeup(world, water, lava);
            checkBulkWakeup(world, fluids);
            checkFixedAmountBurst(world, water);
            checkFixedAmountPriority(world, water, lava);
            checkFixedAmountEditWhilePending(world, water);
            checkFixedAmountBelowShortage(world, water);
            checkFluidOrderLimit(world, water);
            checkMixedGridLimit(world, fluids.subList(0, GRID_PLAN_LIMIT));
            checkMixedCpuReservation(world, water);
        }
        System.out.println("ME fluid request stress contracts passed");
    }

    private static void checkSharedDeficit(World world, IAEFluidStack water) {
        try (Simulation run = new Simulation()) {
            MockGrid grid = run.grid(world, List.of(water), false);
            grid.stock.put(water, 250L);
            List<IActionHost> hosts = grid.hosts(HOSTS);
            long start = System.nanoTime();
            for (int i = 0; i < hosts.size(); i++) grid.request(hosts.get(i), water.copy(), 1_000L + i);
            long intake = System.nanoTime() - start;
            run.awaitSubmissions(1);
            run.tick(40);
            require(grid.plans.size() == 1 && grid.submissions.size() == 1, "shared fluid submitted duplicate work");
            require(grid.submissions.getFirst().amount == 4_749, "shared target must use maximum minus stock");
            grid.deliverAll();
            run.tick(40);
            require(grid.plans.size() == 1, "meeting the shared target should stop planning");
            hosts.forEach(grid.scheduler::removeHost);
            grid.stock.clear();
            run.tick(40);
            require(grid.plans.size() == 1, "removed hatches must not request restock");
            run.report("single grid, same fluid, 4,000 hosts", intake);
        }
    }

    private static void checkEnoughStock(World world, IAEFluidStack water) {
        try (Simulation run = new Simulation()) {
            MockGrid grid = run.grid(world, List.of(water), true);
            grid.stock.put(water, 10_000L);
            List<IActionHost> hosts = grid.hosts(HOSTS);
            long start = System.nanoTime();
            for (IActionHost host : hosts) grid.request(host, water, 10_000);
            long intake = System.nanoTime() - start;
            run.tick(64);
            require(grid.extractions > 0, "stock-sufficient workload never checked the ME inventory");
            require(grid.plans.isEmpty() && grid.submissions.isEmpty(), "stock-sufficient fluid started a job");
            run.report("single grid, sufficient stock, 4,000 hosts", intake);
        }
    }

    private static void checkBusyCpusAndDistinctFluids(World world, IAEFluidStack water, IAEFluidStack lava) {
        try (Simulation run = new Simulation()) {
            MockGrid grid = run.grid(world, List.of(water, lava), true);
            grid.cpusBlocked = true;
            List<IActionHost> hosts = grid.hosts(HOSTS);
            long start = System.nanoTime();
            for (int i = 0; i < hosts.size(); i++) grid.request(hosts.get(i), i % 2 == 0 ? water : lava, 1_000);
            long intake = System.nanoTime() - start;
            run.tick(64);
            require(
                grid.plans.isEmpty() && grid.extractions <= 1,
                "busy CPUs should avoid calculations and repeated stock probes");
            grid.cpusBlocked = false;
            run.awaitSubmissions(2);
            run.tick(40);
            require(grid.plans.size() == 2 && grid.submissions.size() == 2, "water and lava require one job each");
            require(grid.stock.get(water) == 1_000 && grid.stock.get(lava) == 1_000, "wrong distinct fluid result");
            run.report("single grid, water and lava, CPUs blocked for first 64 ticks", intake);
        }
    }

    private static void checkOneCpuCompletion(World world, IAEFluidStack water, IAEFluidStack lava) {
        try (Simulation run = new Simulation()) {
            MockGrid grid = run.grid(world, List.of(water, lava), true, 1);
            List<IActionHost> hosts = grid.hosts(2);
            grid.request(hosts.get(0), water, 1_000);
            grid.request(hosts.get(1), lava, 1_000);
            run.awaitSubmissions(2);
            require(grid.plans.size() == 2, "one CPU must handle both distinct requests exactly once");
            require(
                grid.submissions.getFirst().tick == grid.plans.getFirst().tick + 1,
                "another waiting candidate delayed the first ready plan");
            require(grid.stock.get(water) == 1_000 && grid.stock.get(lava) == 1_000, "one CPU lost a request");
        }
    }

    private static void checkGridFairness(World world, List<IAEFluidStack> fluids) {
        try (Simulation run = new Simulation()) {
            int gridCount = 8;
            List<List<IActionHost>> hostsByGrid = new ArrayList<>();
            for (int i = 0; i < gridCount; i++) {
                hostsByGrid.add(
                    run.grid(world, fluids, true)
                        .hosts(HOSTS / gridCount));
            }
            long start = System.nanoTime();
            for (int i = 0; i < gridCount; i++) {
                MockGrid grid = run.grids.get(i);
                List<IActionHost> hosts = hostsByGrid.get(i);
                for (int j = 0; j < hosts.size(); j++) grid.request(hosts.get(j), fluids.get(j % fluids.size()), 1_000);
            }
            long intake = System.nanoTime() - start;
            run.awaitSubmissions(gridCount * fluids.size());
            run.tick(40);
            int lastGridStart = 0;
            int firstGridFinished = Integer.MAX_VALUE;
            for (MockGrid grid : run.grids) {
                require(grid.plans.size() == fluids.size(), "wrong number of unique plans on isolated grid");
                require(grid.submissions.size() == fluids.size(), "wrong number of unique jobs on isolated grid");
                require(grid.stock.size() == fluids.size(), "isolated grid did not receive every fluid");
                lastGridStart = Math.max(lastGridStart, grid.plans.getFirst().tick);
                firstGridFinished = Math.min(firstGridFinished, grid.submissions.getLast().tick);
            }
            require(
                lastGridStart < firstGridFinished,
                "one busy grid exhausted its whole queue before another started");
            run.report("8 isolated grids, 64 exact fluid keys per grid, 4,000 hosts", intake);
        }
    }

    private static void checkDetachPlanningHost(World world, IAEFluidStack water) {
        try (Simulation run = new Simulation()) {
            MockGrid grid = run.grid(world, List.of(water), true);
            grid.deferPlanning = true;
            List<IActionHost> hosts = grid.hosts(2);
            grid.request(hosts.get(0), water, 10_000);
            grid.request(hosts.get(1), water, 2_000);
            for (int i = 0; i < 8 && grid.plans.isEmpty(); i++) run.tick(1);
            require(grid.plans.size() == 1 && grid.plans.getFirst().amount == 10_000, "wrong initial host target");
            var original = grid.deferred.keySet()
                .iterator()
                .next();
            require(!original.isDone(), "fixture must have an unfinished native future");

            grid.scheduler.removeHost(hosts.get(0));
            require(original.isCancelled(), "detaching the requesting host must cancel its native future");
            for (int i = 0; i < 8 && grid.plans.size() == 1; i++) run.tick(1);
            require(grid.plans.size() == 2 && grid.plans.getLast().amount == 2_000, "replacement plan was delayed");
            grid.deferred.forEach(CompletableFuture::complete);
            run.awaitSubmissions(1);
            run.tick(40);
            require(grid.submissions.size() == 1 && grid.stock.get(water) == 2_000, "canceled plan submitted work");
            require(grid.plans.size() == 2, "duplicate plans followed replacement");
        }
    }

    private static void checkMostlyIdleGrids(World world, IAEFluidStack water, boolean baseline) {
        try (Simulation run = new Simulation()) {
            int gridCount = 1_000;
            int satisfiedCount = 700;
            int craftableCount = 800;
            int cpuGridCount = 900;
            List<List<IActionHost>> hostsByGrid = new ArrayList<>();
            for (int i = 0; i < gridCount; i++) {
                boolean hasCpu = i < cpuGridCount;
                List<IAEFluidStack> patterns = i < craftableCount || !hasCpu ? List.of(water) : List.of();
                MockGrid grid = run.grid(world, patterns, true, hasCpu ? MOCK_CPUS_PER_GRID : 0);
                if (i < satisfiedCount) grid.stock.put(water, 1_000L);
                if (i >= satisfiedCount && i < craftableCount) grid.cpusBlocked = true;
                hostsByGrid.add(grid.hosts(HOSTS / gridCount));
            }
            for (int i = 0; i < 100; i++) run.grid(world, List.of(water), true, 0);
            long start = System.nanoTime();
            for (int i = 0; i < gridCount; i++) {
                MockGrid grid = run.grids.get(i);
                for (IActionHost host : hostsByGrid.get(i)) grid.request(host, water, 1_000);
            }
            long intake = System.nanoTime() - start;

            List<MockGrid> satisfied = run.grids.subList(0, satisfiedCount);
            List<MockGrid> busy = run.grids.subList(satisfiedCount, craftableCount);
            List<MockGrid> uncraftable = run.grids.subList(craftableCount, cpuGridCount);
            List<MockGrid> noCpu = run.grids.subList(cpuGridCount, gridCount);
            List<MockGrid> untracked = run.grids.subList(gridCount, run.grids.size());
            run.tick(256);
            NativeCalls satisfiedWarm = NativeCalls.total(satisfied);
            NativeCalls busyWarm = NativeCalls.total(busy);
            NativeCalls uncraftableWarm = NativeCalls.total(uncraftable);
            NativeCalls noCpuWarm = NativeCalls.total(noCpu);
            run.tick(256);
            require(
                run.grids.stream()
                    .allMatch(grid -> grid.plans.isEmpty()),
                "inactive demand started a plan");
            require(NativeCalls.total(untracked).cpuLists == 0, "grids without requests polled CPUs");
            run.report("1,100 mostly idle grids, 4,000 hosts, 256 warm + 256 observed ticks", intake);
            NativeCalls satisfiedIdle = NativeCalls.total(satisfied)
                .minus(satisfiedWarm);
            NativeCalls busyIdle = NativeCalls.total(busy)
                .minus(busyWarm);
            NativeCalls uncraftableIdle = NativeCalls.total(uncraftable)
                .minus(uncraftableWarm);
            NativeCalls noCpuIdle = NativeCalls.total(noCpu)
                .minus(noCpuWarm);
            satisfiedIdle.report("satisfied (700)");
            busyIdle.report("all CPUs busy (100)");
            uncraftableIdle.report("no matching pattern (100)");
            noCpuIdle.report("no CPUs (100)");
            NativeCalls.total(untracked)
                .report("no requests (100)");
            if (!baseline) {
                require(satisfiedIdle.cpuLists == 0, "satisfied stock polled crafting CPUs");
                require(satisfiedIdle.stock <= 3L * satisfied.size(), "satisfied stock was rechecked too often");
                require(
                    uncraftableIdle.cpuLists == 0 && uncraftableIdle.stock == 0,
                    "missing patterns should not poll CPUs or stock");
                require(busyIdle.stock == 0 && noCpuIdle.stock == 0, "CPU-blocked grids kept probing stock");
                require(noCpuIdle.cpuLists <= 8L * noCpu.size(), "grids without CPUs polled too often");
            }
        }
    }

    private static void checkPendingAndFailedPlan(World world, IAEFluidStack water, boolean baseline) {
        try (Simulation run = new Simulation()) {
            MockGrid grid = run.grid(world, List.of(water), true);
            grid.deferPlanning = true;
            IActionHost host = grid.hosts(1)
                .getFirst();
            long start = System.nanoTime();
            grid.request(host, water, 1_000);
            long intake = System.nanoTime() - start;
            for (int i = 0; i < 32 && grid.plans.isEmpty(); i++) run.tick(1);
            require(grid.plans.size() == 1, "pending fixture could not start a calculation");
            NativeCalls started = NativeCalls.total(run.grids);
            run.tick(128);
            NativeCalls pending = NativeCalls.total(run.grids)
                .minus(started);
            pending.report("unfinished native calculation (128 ticks)");
            if (!baseline) require(
                pending.gridCache == 0 && pending.cpuLists == 0,
                "unfinished calculation repeatedly queried the AE grid");
            require(grid.plans.size() == 1 && run.submissions() == 0, "unfinished calculation submitted work");
            var failed = grid.deferred.keySet()
                .iterator()
                .next();
            require(failed.complete(null), "fixture's native calculation completed unexpectedly");
            grid.failedPlans++;
            grid.deferPlanning = false;
            run.awaitSubmissions(1);
            run.tick(64);
            require(grid.plans.size() == 2 && grid.stock.get(water) == 1_000, "failed plan did not retry exactly once");
            run.report("failed native calculation then successful retry", intake);
        }
    }

    private static void checkStockChangeWakeup(World world, IAEFluidStack water, IAEFluidStack lava) {
        try (Simulation run = new Simulation()) {
            MockGrid grid = run.grid(world, List.of(water), true);
            grid.stock.put(water, 1_000L);
            IActionHost host = grid.hosts(1)
                .getFirst();
            grid.request(host, water, 1_000);
            for (int i = 0; i < 32 && grid.extractions == 0; i++) run.tick(1);
            require(grid.extractions == 1 && grid.plans.isEmpty(), "stock-change fixture did not satisfy its target");
            require(grid.listeners.size() == 1, "storage interest did not register exactly one monitor receiver");

            grid.setStockAndNotify(lava, 100);
            run.tick(2);
            require(grid.extractions == 1, "unrelated fluid woke the satisfied request");
            int changed = run.tick;
            grid.setStockAndNotify(water, 300);
            run.tick(2);
            require(
                grid.submissions.size() == 1 && grid.submissions.getFirst().amount == 700,
                "the interested stock decrease did not submit the exact gap within two ticks");
            require(grid.submissions.getFirst().tick - changed <= 2, "stock notification missed its wakeup bound");
            System.out.printf(
                Locale.ROOT,
                "interested stock decrease | submitted after %d tick(s)%n",
                grid.submissions.getFirst().tick - changed);
            grid.scheduler.removeHost(host);
            run.tick(2);
            require(grid.listeners.isEmpty(), "monitor receiver remained after the last request was removed");
        }
    }

    private static void checkBulkWakeup(World world, List<IAEFluidStack> fluids) {
        try (Simulation run = new Simulation()) {
            int half = fluids.size() / 2;
            MockGrid grid = run.grid(world, fluids.subList(0, half), true);
            var hosts = grid.hosts(fluids.size());
            for (int i = 0; i < fluids.size(); i++) {
                if (i < half) grid.stock.put(fluids.get(i), 1_000L);
                grid.request(hosts.get(i), fluids.get(i), 1_000);
            }
            run.tick(5);
            require(grid.extractions == half && grid.emitLookups == half, "missing initial cached demands");
            long start = System.nanoTime();
            for (int i = 0; i < 4096; i++) grid.scheduler.onPatternChanged(null);
            long patterns = System.nanoTime() - start;
            require(grid.emitLookups == half, "event callback performed synchronous pattern checks");
            grid.scheduler.removeHost(hosts.get(half));
            run.tick(5);
            require(
                grid.extractions == half && grid.emitLookups == half * 2 - 1,
                "pattern invalidation missed, duplicated or woke an unrelated demand");
            start = System.nanoTime();
            for (int i = 0; i < 4096; i++) grid.scheduler.onListUpdate();
            long inventory = System.nanoTime() - start;
            require(grid.extractions == half, "event callback queried stock synchronously");
            grid.scheduler.removeHost(hosts.get(0));
            run.tick(5);
            require(
                grid.extractions == half * 2 - 1 && grid.emitLookups == half * 2 - 1,
                "stock invalidation missed, duplicated or woke an unrelated demand");
            grid.stock.put(fluids.get(1), 300L);
            grid.scheduler.onListUpdate();
            grid.scheduler.onPatternChanged(null);
            run.tick(5);
            require(
                grid.submissions.size() == 1 && grid.submissions.getFirst().amount == 700,
                "second generation failed to observe the current deficit");
            grid.scheduler.onListUpdate();
            grid.scheduler.onPatternChanged(null);
            hosts.forEach(grid.scheduler::removeHost);
            int reads = grid.extractions;
            run.tick(5);
            require(grid.extractions == reads && grid.listeners.isEmpty(), "removed demand survived invalidation");
            System.out.printf(
                Locale.ROOT,
                "4096 bulk invalidations | patterns=%.3f ms inventory=%.3f ms%n",
                patterns / 1e6,
                inventory / 1e6);
        }
    }

    private static void checkFixedAmountBurst(World world, IAEFluidStack water) {
        try (Simulation run = new Simulation()) {
            MockGrid grid = run.grid(world, List.of(water), false);
            grid.stock.put(water, 950L);
            List<IActionHost> hosts = grid.hosts(HOSTS);
            long start = System.nanoTime();
            for (IActionHost host : hosts) grid.request(host, water, 1_000, 500);
            long intake = System.nanoTime() - start;

            run.awaitSubmissions(1);
            require(grid.submissions.getFirst().amount == 500, "fixed amount must replace the 50 mB stock deficit");
            run.tick(40);
            require(
                grid.plans.size() == 1 && grid.submissions.size() == 1,
                "the 4,000 hosts started duplicate work while the fixed request was running");

            grid.deliverAll();
            require(grid.stock.get(water) == 1_450, "the fixed request did not replenish the full configured amount");
            run.tick(20);
            grid.setStockAndNotify(water, 1_200);
            run.tick(120);
            require(
                grid.plans.size() == 1 && grid.submissions.size() == 1,
                "consumption that leaves stock above target must not order another fixed batch");
            run.report("single grid, fixed request exceeds deficit, 4,000 hosts", intake);
        }
    }

    private static void checkFixedAmountPriority(World world, IAEFluidStack water, IAEFluidStack lava) {
        try (Simulation run = new Simulation()) {
            MockGrid grid = run.grid(world, List.of(water, lava), true);
            grid.stock.put(water, 1_980L);
            grid.stock.put(lava, 2_990L);
            List<IActionHost> hosts = grid.hosts(5);
            grid.request(hosts.get(0), water, 1_000, 5_000);
            grid.request(hosts.get(1), water, 2_000, 100);
            grid.request(hosts.get(2), water, 1_900, 6_000);
            grid.request(hosts.get(3), lava, 3_000, 120);
            grid.request(hosts.get(4), lava, 3_000, 250);

            run.awaitSubmissions(2);
            run.tick(40);
            require(
                grid.plans.size() == 2 && grid.submissions.size() == 2,
                "different settings should still produce one request per fluid");
            require(grid.stock.get(water) == 2_080, "highest target must determine the request amount");
            require(grid.stock.get(lava) == 3_240, "equal targets must use the highest request amount");
        }
    }

    private static void checkFixedAmountEditWhilePending(World world, IAEFluidStack water) {
        try (Simulation run = new Simulation()) {
            MockGrid grid = run.grid(world, List.of(water), true);
            grid.stock.put(water, 800L);
            grid.deferPlanning = true;
            IActionHost host = grid.hosts(1)
                .getFirst();
            grid.request(host, water, 1_000, 500);
            for (int i = 0; i < 32 && grid.plans.isEmpty(); i++) run.tick(1);
            require(
                grid.plans.size() == 1 && grid.plans.getFirst().amount == 500,
                "fixture failed to start the original fixed-amount plan");
            var original = grid.deferred.entrySet()
                .iterator()
                .next();
            require(
                !original.getKey()
                    .isDone(),
                "fixture's initial calculation must still be pending");

            grid.request(host, water, 1_000, 700);
            grid.deferPlanning = false;
            original.getKey()
                .complete(original.getValue());
            run.awaitSubmissions(1);
            run.tick(40);
            require(
                grid.plans.size() == 2 && grid.plans.getLast().amount == 700,
                "editing the request amount while calculating must plan the new amount");
            require(
                grid.submissions.size() == 1 && grid.submissions.getFirst().amount == 700
                    && grid.stock.get(water) == 1_500,
                "a stale fixed-amount calculation was submitted");
        }
    }

    private static void checkFixedAmountBelowShortage(World world, IAEFluidStack water) {
        try (Simulation run = new Simulation()) {
            MockGrid grid = run.grid(world, List.of(water), true);
            grid.stock.put(water, 200L);
            IActionHost host = grid.hosts(1)
                .getFirst();
            grid.request(host, water, 1_000, 300);

            run.awaitSubmissions(3);
            run.tick(120);
            require(
                grid.submissions.size() == 3 && grid.submissions.stream()
                    .allMatch(order -> order.amount == 300) && grid.stock.get(water) == 1_100,
                "fixed requests must repeat only until stock reaches the target");
        }
    }

    private static void checkFluidOrderLimit(World world, IAEFluidStack water) {
        try (Simulation run = new Simulation()) {
            MockGrid grid = run.grid(world, List.of(water), false);
            grid.request(
                grid.hosts(1)
                    .getFirst(),
                water,
                (long) Integer.MAX_VALUE + 17);
            run.awaitSubmissions(1);
            require(grid.submissions.getFirst().amount == Integer.MAX_VALUE, "fluid order exceeded the Forge limit");
            grid.deliverAll();
            run.awaitSubmissions(2);
            require(grid.submissions.getLast().amount == 17, "remaining long fluid deficit was not ordered");
        }
    }

    private static void checkMixedGridLimit(World world, List<IAEFluidStack> fluids) {
        List<IAEStack<?>> patterns = new ArrayList<>(fluids);
        List<IAEItemStack> items = new ArrayList<>();
        for (int i = 0; i < GRID_PLAN_LIMIT; i++) items.add(item(i, 1));
        patterns.addAll(items);
        try (Simulation run = new Simulation()) {
            MockGrid grid = run.grid(world, patterns, true);
            grid.deferPlanning = true;
            IActionHost host = grid.hosts(1)
                .getFirst();
            fluids.forEach(fluid -> grid.request(host, fluid, 100));
            items.forEach(item -> grid.itemScheduler.setTarget(host, item, 20, 0));
            run.tick(4);
            require(grid.plans.size() == GRID_PLAN_LIMIT, "both channels did not share the same grid cap");
            grid.deferPlanning = false;
            grid.deferred.forEach(CompletableFuture::complete);
            run.awaitSubmissions(patterns.size());
            require(grid.stock.size() == patterns.size(), "mixed grid lost replenishment work");
        }
    }

    private static void checkMixedCpuReservation(World world, IAEFluidStack water) {
        try (Simulation run = new Simulation()) {
            IAEItemStack item = item(0, 1);
            MockGrid grid = run.grid(world, List.of(water, item), true, 1);
            grid.deferPlanning = true;
            IActionHost host = grid.hosts(1)
                .getFirst();
            grid.request(host, water, 100);
            grid.itemScheduler.setTarget(host, item, 20, 0);
            run.tick(4);
            require(grid.plans.size() == 1, "both channels reserved the only idle CPU");
            grid.deferPlanning = false;
            grid.deferred.forEach(CompletableFuture::complete);
            run.awaitSubmissions(2);
            require(
                Long.valueOf(100)
                    .equals(grid.stock.get(water))
                    && Long.valueOf(20)
                        .equals(grid.stock.get(item)),
                "mixed CPU queue lost an order");
        }
    }

    private static IAEItemStack item(int identity, long initialAmount) {
        InvocationHandler behavior = new InvocationHandler() {

            private long amount = initialAmount;

            @Override
            public Object invoke(Object self, Method method, Object[] args) {
                return switch (method.getName()) {
                    case "equals", "isSameType" -> args[0] instanceof IAEItemStack other
                        && other.getItemDamage() == identity;
                    case "hashCode", "getItemDamage" -> identity;
                    case "getStackSize" -> amount;
                    case "setStackSize" -> {
                        amount = (long) args[0];
                        yield self;
                    }
                    case "copy" -> item(identity, amount);
                    default -> throw new AssertionError("unexpected item operation " + method.getName());
                };
            }
        };
        return (IAEItemStack) Proxy
            .newProxyInstance(IAEItemStack.class.getClassLoader(), new Class<?>[] { IAEItemStack.class }, behavior);
    }

    private static IAEFluidStack fluid(Fluid fluid) {
        return new MockFluidStack(new FluidStack(fluid, 1), 1).asStack();
    }

    private static <T> T mock(Class<T> type, InvocationHandler behavior) {
        return type.cast(
            Proxy.newProxyInstance(
                type.getClassLoader(),
                new Class<?>[] { type },
                (self, method, args) -> switch (method.getName()) {
                case "equals" -> self == args[0];
                case "hashCode" -> System.identityHashCode(self);
                case "toString" -> type.getSimpleName() + " mock";
                default -> behavior.invoke(self, method, args);
                }));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static long percentile(long[] sorted, double percentile) {
        return sorted[(int) Math.ceil(sorted.length * percentile) - 1];
    }

    private record Order(IAEStack<?> stack, long amount, int tick) {}

    private record NativeCalls(long gridCache, long patterns, long emit, long cpuLists, long cpuVisits, long stock) {

        private static NativeCalls total(List<MockGrid> grids) {
            long gridCache = 0, patterns = 0, emit = 0, cpuLists = 0, cpuVisits = 0, stock = 0;
            for (MockGrid grid : grids) {
                gridCache += grid.cacheLookups;
                patterns += grid.patternReads;
                emit += grid.emitLookups;
                cpuLists += grid.cpuLists;
                cpuVisits += grid.cpuVisits;
                stock += grid.extractions;
            }
            return new NativeCalls(gridCache, patterns, emit, cpuLists, cpuVisits, stock);
        }

        private NativeCalls minus(NativeCalls earlier) {
            return new NativeCalls(
                gridCache - earlier.gridCache,
                patterns - earlier.patterns,
                emit - earlier.emit,
                cpuLists - earlier.cpuLists,
                cpuVisits - earlier.cpuVisits,
                stock - earlier.stock);
        }

        private void report(String label) {
            System.out.printf(
                Locale.ROOT,
                "  %s | getCache=%d patterns=%d emit=%d getCpus=%d CPU isBusy=%d extract=%d%n",
                label,
                gridCache,
                patterns,
                emit,
                cpuLists,
                cpuVisits,
                stock);
        }
    }

    private static final class MockFluidStack implements InvocationHandler {

        private final FluidStack fluid;
        private long amount;

        private MockFluidStack(FluidStack fluid, long amount) {
            this.fluid = fluid;
            this.amount = amount;
        }

        private IAEFluidStack asStack() {
            return (IAEFluidStack) Proxy
                .newProxyInstance(IAEFluidStack.class.getClassLoader(), new Class<?>[] { IAEFluidStack.class }, this);
        }

        @Override
        public Object invoke(Object self, Method method, Object[] args) {
            return switch (method.getName()) {
                case "equals", "isSameType" -> args[0] instanceof IAEFluidStack other
                    && Proxy.isProxyClass(other.getClass())
                    && Proxy.getInvocationHandler(other) instanceof MockFluidStack stack
                    && fluid.isFluidEqual(stack.fluid);
                case "hashCode" -> fluid.getFluid()
                    .getName()
                    .hashCode();
                case "toString" -> fluid.getFluid()
                    .getName() + " "
                    + amount;
                case "getStackSize" -> amount;
                case "setStackSize" -> {
                    amount = (long) args[0];
                    yield self;
                }
                case "copy" -> new MockFluidStack(fluid, amount).asStack();
                default -> throw new AssertionError("unexpected fluid operation " + method.getName());
            };
        }
    }

    private static final class Simulation implements AutoCloseable {

        private final List<MockGrid> grids = new ArrayList<>();
        private final List<Long> tickCosts = new ArrayList<>();
        private final TickEvent.ServerTickEvent endTick = new TickEvent.ServerTickEvent(TickEvent.Phase.END);
        private int tick;

        private MockGrid grid(World world, List<? extends IAEStack<?>> patterns, boolean instantDelivery) {
            return grid(world, patterns, instantDelivery, MOCK_CPUS_PER_GRID);
        }

        private MockGrid grid(World world, List<? extends IAEStack<?>> patterns, boolean instantDelivery,
            int cpuCount) {
            MockGrid grid = new MockGrid(this, world, patterns, instantDelivery, cpuCount);
            grids.add(grid);
            return grid;
        }

        private void tick(int count) {
            for (int i = 0; i < count; i++) {
                int before = grids.stream()
                    .mapToInt(grid -> grid.plans.size())
                    .sum();
                tick++;
                long start = System.nanoTime();
                CraftingRequests.DISPATCHER.onServerTick(endTick);
                tickCosts.add(System.nanoTime() - start);
                int after = grids.stream()
                    .mapToInt(grid -> grid.plans.size())
                    .sum();
                require(after - before <= SERVER_PLAN_LIMIT, "server tick exceeded global planning limit");
                int outstanding = grids.stream()
                    .mapToInt(MockGrid::outstandingPlans)
                    .sum();
                require(outstanding <= SERVER_PLAN_LIMIT, "too many outstanding plans across the server");
                for (MockGrid grid : grids) {
                    require(grid.plansThisTick <= GRID_PLAN_LIMIT, "grid tick exceeded planning limit");
                    require(grid.outstandingPlans() <= GRID_PLAN_LIMIT, "too many plans on grid");
                    grid.plansThisTick = 0;
                }
            }
        }

        private void awaitSubmissions(int expected) {
            for (int attempts = 0; attempts < 1_000 && submissions() < expected; attempts++) tick(1);
            require(submissions() == expected, "expected " + expected + " jobs, got " + submissions());
        }

        private int submissions() {
            return grids.stream()
                .mapToInt(grid -> grid.submissions.size())
                .sum();
        }

        private void report(String name, long intake) {
            long[] queue = grids.stream()
                .flatMap(grid -> grid.submissions.stream())
                .mapToLong(Order::tick)
                .sorted()
                .toArray();
            long[] costs = tickCosts.stream()
                .mapToLong(Long::longValue)
                .sorted()
                .toArray();
            int plans = grids.stream()
                .mapToInt(grid -> grid.plans.size())
                .sum();
            int firstPlan = grids.stream()
                .filter(grid -> !grid.plans.isEmpty())
                .mapToInt(grid -> grid.plans.getFirst().tick)
                .min()
                .orElse(0);
            String latency = queue.length == 0 ? "no job"
                : String.format(
                    Locale.ROOT,
                    "first=%d p50=%d p95=%d p99=%d max=%d ticks",
                    queue[0],
                    percentile(queue, .50),
                    percentile(queue, .95),
                    percentile(queue, .99),
                    queue[queue.length - 1]);
            System.out.printf(
                Locale.ROOT,
                "%s | plans=%d submitted=%d intake=%.3f ms first plan=%s | queue: %s | "
                    + "dispatcher tick p50/p95/p99/max=%.3f/%.3f/%.3f/%.3f ms%n",
                name,
                plans,
                queue.length,
                intake / 1e6,
                firstPlan == 0 ? "none" : firstPlan,
                latency,
                percentile(costs, .50) / 1e6,
                percentile(costs, .95) / 1e6,
                percentile(costs, .99) / 1e6,
                costs[costs.length - 1] / 1e6);
        }

        @Override
        public void close() {
            CraftingRequests.DISPATCHER.clear();
        }
    }

    private static final class MockGrid {

        private final Simulation simulation;
        private final boolean instantDelivery;
        private final Map<IAEStack<?>, Long> stock = new HashMap<>();
        private final Map<ICraftingCPU, IAEStack<?>> running = new IdentityHashMap<>();
        private final Map<CompletableFuture<ICraftingJob<?>>, ICraftingJob<?>> deferred = new LinkedHashMap<>();
        private final Map<IMEMonitorHandlerReceiver<IAEFluidStack>, Object> listeners = new LinkedHashMap<>();
        private final List<Order> plans = new ArrayList<>();
        private final List<Order> submissions = new ArrayList<>();
        private final FluidCraftingRequests scheduler;
        private final ItemCraftingRequests itemScheduler;
        private final IGridNode node;
        private final IMEMonitor<IAEFluidStack> inventory;
        private boolean cpusBlocked;
        private boolean deferPlanning;
        private int plansThisTick;
        private int failedPlans;
        private int extractions;
        private int cacheLookups;
        private int patternReads;
        private int emitLookups;
        private int cpuLists;
        private int cpuVisits;

        private MockGrid(Simulation simulation, World world, List<? extends IAEStack<?>> patterns,
            boolean instantDelivery, int cpuCount) {
            this.simulation = simulation;
            this.instantDelivery = instantDelivery;
            ImmutableMap.Builder<IAEStack<?>, ImmutableList<ICraftingPatternDetails>> registeredPatterns = ImmutableMap
                .builder();
            patterns.forEach(stack -> registeredPatterns.put(stack, ImmutableList.of()));
            var craftingPatterns = registeredPatterns.build();
            ImmutableSet.Builder<ICraftingCPU> cpuBuilder = ImmutableSet.builder();
            for (int i = 0; i < cpuCount; i++) cpuBuilder.add(MockCpu.create(this));
            var cpus = cpuBuilder.build();
            ICraftingGrid crafting = mock(ICraftingGrid.class, (self, method, args) -> switch (method.getName()) {
                case "getCraftingMultiPatterns" -> {
                    patternReads++;
                    yield craftingPatterns;
                }
                case "getEmitableItems" -> ImmutableSet.of();
                case "canEmitFor" -> {
                    emitLookups++;
                    yield false;
                }
                case "getCpus" -> {
                    cpuLists++;
                    yield cpus;
                }
                case "beginCraftingJob" -> plan((IAEStack<?>) args[3]);
                case "submitJob" -> submit((ICraftingJob<?>) args[0], (ICraftingCPU) args[2]);
                default -> throw new AssertionError("unexpected crafting operation " + method.getName());
            });
            inventory = createMonitor(listeners);
            IMEMonitor<IAEItemStack> itemInventory = createMonitor(new LinkedHashMap<>());
            IStorageGrid storage = mock(IStorageGrid.class, (self, method, args) -> switch (method.getName()) {
                case "getFluidInventory" -> inventory;
                case "getItemInventory" -> itemInventory;
                default -> throw new AssertionError("unexpected storage query " + method.getName());
            });
            UUID id = UUID.randomUUID();
            IGrid grid = mock(IGrid.class, (self, method, args) -> switch (method.getName()) {
                case "getId" -> id;
                case "getCache" -> {
                    cacheLookups++;
                    yield args[0] == ICraftingGrid.class ? crafting : storage;
                }
                default -> throw new AssertionError("unexpected grid operation " + method.getName());
            });
            node = mock(IGridNode.class, (self, method, args) -> switch (method.getName()) {
                case "isActive" -> true;
                case "getGrid" -> grid;
                case "getWorld" -> world;
                default -> throw new AssertionError("unexpected node operation " + method.getName());
            });
            scheduler = new FluidCraftingRequests(grid);
            itemScheduler = new ItemCraftingRequests(grid);
        }

        @SuppressWarnings("unchecked")
        private <S extends IAEStack<S>> IMEMonitor<S> createMonitor(
            Map<IMEMonitorHandlerReceiver<S>, Object> receivers) {
            return (IMEMonitor<S>) mock(IMEMonitor.class, (self, method, args) -> switch (method.getName()) {
                case "extractItems" -> {
                    require(args[1] == Actionable.SIMULATE, "dispatcher performed an unexpected ME transaction");
                    extractions++;
                    IAEStack<?> requested = (IAEStack<?>) args[0];
                    long amount = Math.min(requested.getStackSize(), stock.getOrDefault(requested, 0L));
                    yield amount == 0 ? null
                        : requested.copy()
                            .setStackSize(amount);
                }
                case "addListener" -> {
                    receivers.put((IMEMonitorHandlerReceiver<S>) args[0], args[1]);
                    yield null;
                }
                case "removeListener" -> {
                    receivers.remove(args[0]);
                    yield null;
                }
                default -> throw new AssertionError("unexpected storage operation " + method.getName());
            });
        }

        private void setStockAndNotify(IAEFluidStack fluid, long amount) {
            long previous = stock.getOrDefault(fluid, 0L);
            stock.put(fluid, amount);
            if (amount == previous) return;
            List<IAEFluidStack> changes = List.of(
                fluid.copy()
                    .setStackSize(amount - previous));
            List.copyOf(listeners.entrySet())
                .forEach(entry -> {
                    var listener = entry.getKey();
                    if (listener.isValid(entry.getValue()))
                        listener.postChange(inventory, changes, new BaseActionSource());
                    else listeners.remove(listener);
                });
        }

        private List<IActionHost> hosts(int count) {
            List<IActionHost> hosts = new ArrayList<>(count);
            for (int i = 0; i < count; i++) hosts.add(mock(IActionHost.class, (self, method, args) -> {
                require(
                    method.getName()
                        .equals("getActionableNode"),
                    "unexpected action-host query");
                return node;
            }));
            return hosts;
        }

        private void request(IActionHost host, IAEFluidStack fluid, long target) {
            scheduler.setTarget(host, fluid, target);
        }

        private void request(IActionHost host, IAEFluidStack fluid, long target, int amount) {
            scheduler.setTarget(host, fluid, target, amount);
        }

        private CompletableFuture<ICraftingJob<?>> plan(IAEStack<?> stack) {
            plansThisTick++;
            plans.add(new Order(stack, stack.getStackSize(), simulation.tick));
            ICraftingJob<?> job = mock(ICraftingJob.class, (self, method, args) -> {
                return switch (method.getName()) {
                    case "getOutput" -> stack;
                    case "isSimulation" -> false;
                    case "supportsCPUCluster" -> true;
                    case "getByteTotal" -> 1L;
                    default -> throw new AssertionError("unexpected job operation " + method.getName());
                };
            });
            if (!deferPlanning) return CompletableFuture.completedFuture(job);
            CompletableFuture<ICraftingJob<?>> future = new CompletableFuture<>();
            deferred.put(future, job);
            return future;
        }

        private int outstandingPlans() {
            int canceled = (int) deferred.keySet()
                .stream()
                .filter(CompletableFuture::isCancelled)
                .count();
            return plans.size() - submissions.size() - canceled - failedPlans;
        }

        private ICraftingLink submit(ICraftingJob<?> job, ICraftingCPU cpu) {
            require(!cpu.isBusy(), "dispatcher submitted to a busy CPU");
            IAEStack<?> stack = job.getOutput();
            submissions.add(new Order(stack, stack.getStackSize(), simulation.tick));
            if (instantDelivery) deliver(stack);
            else running.put(cpu, stack);
            return mock(
                ICraftingLink.class,
                (self, method, args) -> { throw new AssertionError("unexpected link operation " + method.getName()); });
        }

        private void deliverAll() {
            running.values()
                .forEach(this::deliver);
            running.clear();
        }

        private void deliver(IAEStack<?> stack) {
            stock.merge(stack, stack.getStackSize(), Long::sum);
        }
    }

    private static final class MockCpu extends CraftingCPUCluster {

        private MockGrid grid;

        private MockCpu() {
            super(null, null);
        }

        private static MockCpu create(MockGrid grid) {
            try {
                // The native constructor requires the full AE mod lifecycle. Every CPU method used is overridden.
                Class<?> unsafe = Class.forName("sun.misc.Unsafe");
                var instance = unsafe.getDeclaredField("theUnsafe");
                instance.setAccessible(true);
                MockCpu cpu = (MockCpu) unsafe.getMethod("allocateInstance", Class.class)
                    .invoke(instance.get(null), MockCpu.class);
                cpu.grid = grid;
                return cpu;
            } catch (ReflectiveOperationException error) {
                throw new AssertionError("could not create isolated crafting CPU", error);
            }
        }

        @Override
        public boolean isActive() {
            return true;
        }

        @Override
        public boolean isDestroyed() {
            return false;
        }

        @Override
        public boolean isCraftingLinkStandalone() {
            return true;
        }

        @Override
        public boolean isBusy() {
            grid.cpuVisits++;
            return grid.cpusBlocked || grid.running.containsKey(this);
        }

        @Override
        public IAEStack<?> getFinalMultiOutput() {
            return grid.running.get(this);
        }

        @Override
        public CraftingAllow getCraftingAllowMode() {
            return CraftingAllow.ALLOW_ALL;
        }

        @Override
        public long getAvailableStorage() {
            return Long.MAX_VALUE;
        }
    }

    private static final class MockWorld extends World {

        private MockWorld() {
            super(
                null,
                "fluid-crafting-stress",
                (WorldProvider) null,
                new WorldSettings(0, WorldSettings.GameType.SURVIVAL, false, false, WorldType.DEFAULT),
                new Profiler());
        }

        @Override
        protected IChunkProvider createChunkProvider() {
            return null;
        }

        @Override
        protected int func_152379_p() {
            return 0;
        }

        @Override
        public Entity getEntityByID(int id) {
            return null;
        }
    }
}
