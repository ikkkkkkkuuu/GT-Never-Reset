package com.xyp.gtneverreset.common.me.request;

import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

import com.github.bsideup.jabel.Desugar;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.machine.hatch.SuperRequestableMEInputHatch;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridCache;
import appeng.api.networking.IGridHost;
import appeng.api.networking.IGridNode;
import appeng.api.networking.IGridStorage;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.events.MENetworkCraftingCpuChange;
import appeng.api.networking.events.MENetworkCraftingPatternChange;
import appeng.api.networking.events.MENetworkEventSubscribe;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.storage.IBaseMonitor;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.IMEMonitorHandlerReceiver;
import appeng.api.storage.data.IAEFluidStack;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

public final class FluidCraftingRequests implements IGridCache, IMEMonitorHandlerReceiver<IAEFluidStack> {

    public static final Dispatcher DISPATCHER = new Dispatcher();
    private static final long TICK_BUDGET_NANOS = 2_000_000L;
    private static final int CHECKS_PER_GRID_TICK = 256;
    private static final int PLANS_PER_GRID = 4;
    private static final int PLANS_PER_SERVER = 8;
    private static final int STOCK_RECHECK = 10;
    private static final int SATISFIED_RECHECK = 100;
    private static final int CPU_RECHECK = 4;
    private static final int CPU_MISSING_RECHECK = 40;
    private static final int PATTERN_RETRY = 40;
    private static final int PLAN_TIMEOUT = 200;
    // Keep each job representable by Forge 1.7.10 fluid handlers.
    private static final long MAX_ORDER_AMOUNT = Integer.MAX_VALUE;

    private final IGrid grid;
    private final Map<IActionHost, Map<IAEFluidStack, RefillRule>> targetsByHost = new IdentityHashMap<>();
    private final Map<IAEFluidStack, Demand> demands = new HashMap<>();
    private final NavigableMap<Long, LinkedHashSet<Demand>> checks = new TreeMap<>();
    private final Map<Demand, Plan> plans = new LinkedHashMap<>();
    private long nextErrorLog;
    private IMEMonitor<IAEFluidStack> stockMonitor;
    private long nextCpuCheck;
    private long scheduledCheck = Long.MAX_VALUE;

    public FluidCraftingRequests(IGrid grid) {
        this.grid = grid;
    }

    public boolean hasHost(IActionHost host) {
        return targetsByHost.containsKey(host);
    }

    public void setTarget(IActionHost host, IAEFluidStack fluid, long target) {
        setTarget(host, fluid, target, 0);
    }

    public void setTarget(IActionHost host, IAEFluidStack fluid, long target, int requestAmount) {
        if (target <= 0) {
            Map<IAEFluidStack, RefillRule> targets = targetsByHost.get(host);
            if (targets == null) return;
            RefillRule previous = targets.remove(fluid);
            if (previous == null) return;
            if (targets.isEmpty()) targetsByHost.remove(host);
            updateDemand(host, fluid, previous, null);
        } else {
            Map<IAEFluidStack, RefillRule> targets = targetsByHost.computeIfAbsent(host, ignored -> new HashMap<>());
            RefillRule rule = new RefillRule(target, Math.max(0, requestAmount));
            RefillRule previous = targets.put(fluid, rule);
            if (rule.equals(previous)) return;
            updateDemand(host, fluid, previous, rule);
        }
    }

    public void removeHost(IActionHost host) {
        Map<IAEFluidStack, RefillRule> targets = targetsByHost.remove(host);
        if (targets != null) targets.forEach((fluid, rule) -> updateDemand(host, fluid, rule, null));
    }

    @Override
    public void removeNode(IGridNode node, IGridHost machine) {
        if (machine instanceof SuperRequestableMEInputHatch hatch) hatch.removeFromRequestGrid(this);
        else if (machine instanceof IActionHost host) removeHost(host);
    }

    @Override
    public void addNode(IGridNode node, IGridHost machine) {}

    @Override
    public void onUpdateTick() {
        // The dispatcher shares a budget across all active grids.
    }

    @Override
    public void onSplit(IGridStorage destinationStorage) {}

    @Override
    public void onJoin(IGridStorage sourceStorage) {}

    @Override
    public void populateGridStorage(IGridStorage destinationStorage) {}

    @Override
    public boolean isValid(Object handle) {
        return stockMonitor != null && stockMonitor == handle;
    }

    @Override
    public void postChange(IBaseMonitor<IAEFluidStack> monitor, Iterable<IAEFluidStack> changes,
        BaseActionSource source) {
        if (monitor != stockMonitor) return;
        long tick = DISPATCHER.tick;
        boolean woke = false;
        for (IAEFluidStack fluid : changes) {
            Demand demand = demands.get(fluid);
            if (demand != null && demand.stockSatisfied && demand.due > tick) {
                schedule(demand, tick);
                woke = true;
            }
        }
        if (woke) DISPATCHER.queueCheck(this, tick);
    }

    @Override
    public void onListUpdate() {
        wakeCachedDemands(true);
    }

    @MENetworkEventSubscribe
    public void onPatternChanged(MENetworkCraftingPatternChange event) {
        wakeCachedDemands(false);
    }

    @MENetworkEventSubscribe
    public void onCpuChanged(MENetworkCraftingCpuChange event) {
        if (nextCpuCheck == 0) return;
        nextCpuCheck = DISPATCHER.tick;
        DISPATCHER.queueCheck(this, DISPATCHER.tick);
    }

    private void wakeCachedDemands(boolean stock) {
        long tick = DISPATCHER.tick;
        boolean woke = false;
        for (Demand demand : demands.values()) {
            if ((stock ? demand.stockSatisfied : demand.patternMissing) && demand.due > tick) {
                schedule(demand, tick);
                woke = true;
            }
        }
        if (woke) DISPATCHER.queueCheck(this, tick);
    }

    private void startMonitoring() {
        IStorageGrid storage = grid.getCache(IStorageGrid.class);
        stockMonitor = storage == null ? null : storage.getFluidInventory();
        if (stockMonitor != null) stockMonitor.addListener(this, stockMonitor);
    }

    private void stopMonitoring() {
        IMEMonitor<IAEFluidStack> previous = stockMonitor;
        stockMonitor = null;
        if (previous != null) previous.removeListener(this);
    }

    private void updateDemand(IActionHost host, IAEFluidStack fluid, RefillRule previous, RefillRule target) {
        Demand demand = demands.computeIfAbsent(fluid, Demand::new);
        RefillRule previousWinner = demand.rule();
        if (previous != null) {
            LinkedHashSet<IActionHost> hosts = demand.hostsByTarget.get(previous);
            hosts.remove(host);
            if (hosts.isEmpty()) demand.hostsByTarget.remove(previous);
        }
        if (target != null) demand.hostsByTarget.computeIfAbsent(target, ignored -> new LinkedHashSet<>())
            .add(host);
        RefillRule winner = demand.rule();
        Plan plan = plans.get(demand);
        boolean canceled = plan != null && (winner == null || plan.requestAmount != winner.requestAmount()
            || (target == null && plan.host == host));
        if (canceled) {
            plans.remove(demand);
            DISPATCHER.cancel(plan);
            if (plans.isEmpty()) DISPATCHER.planningNetworks.remove(this);
        }
        if (winner == null) {
            demands.remove(fluid);
            unschedule(demand);
            if (demands.isEmpty()) {
                stopMonitoring();
                DISPATCHER.networks.remove(this);
                nextCpuCheck = 0;
            }
            DISPATCHER.queueCheck(this, DISPATCHER.tick);
        } else if (canceled || (plan == null && !Objects.equals(previousWinner, winner))) {
            if (DISPATCHER.networks.add(this)) startMonitoring();
            schedule(demand, DISPATCHER.tick);
            DISPATCHER.queueCheck(this, DISPATCHER.tick);
        }
    }

    private long nextCheck() {
        if (checks.isEmpty() || plans.size() >= PLANS_PER_GRID) return Long.MAX_VALUE;
        return Math.max(nextCpuCheck, checks.firstKey());
    }

    private boolean hasReadyPlans(long tick) {
        for (Plan plan : plans.values()) {
            if (tick - plan.started >= PLAN_TIMEOUT || (tick >= nextCpuCheck && plan.future.isDone())) return true;
        }
        return false;
    }

    private void waitForCpu(FluidCraftingNetwork network, long tick) {
        nextCpuCheck = tick + (network.hasCpus() ? CPU_RECHECK : CPU_MISSING_RECHECK);
    }

    private void finishPlans(FluidCraftingNetwork network, long tick, long deadline) {
        for (var iterator = plans.entrySet()
            .iterator(); iterator.hasNext() && System.nanoTime() < deadline;) {
            var entry = iterator.next();
            Plan plan = entry.getValue();
            boolean expired = tick - plan.started >= PLAN_TIMEOUT;
            if (!expired && (tick < nextCpuCheck || !plan.future.isDone())) continue;
            if (!expired && network.availableCpuCount() == 0) {
                waitForCpu(network, tick);
                continue;
            }
            Demand demand = entry.getKey();
            iterator.remove();
            if (expired) {
                DISPATCHER.cancel(plan);
                schedule(demand, tick + STOCK_RECHECK);
            } else {
                DISPATCHER.planCount--;
                finish(network, demand, plan, tick);
            }
        }
    }

    private void startPlans(FluidCraftingNetwork network, long tick, long deadline) {
        if (nextCpuCheck != 0) {
            if (network.availableCpuCount() == 0) {
                waitForCpu(network, tick);
                return;
            }
            nextCpuCheck = 0;
        }
        for (int checked = 0; checked < CHECKS_PER_GRID_TICK && tick >= nextCpuCheck
            && plans.size() < PLANS_PER_GRID
            && DISPATCHER.hasCapacity()
            && System.nanoTime() < deadline; checked++) {
            var first = checks.firstEntry();
            if (first == null || first.getKey() > tick) break;
            Demand demand = first.getValue()
                .iterator()
                .next();
            unschedule(demand);
            if (!tryStart(network, demand, tick)) break;
        }
    }

    private boolean tryStart(FluidCraftingNetwork network, Demand demand, long tick) {
        var selected = demand.hostsByTarget.lastEntry();
        RefillRule rule = selected.getKey();
        IActionHost host = selected.getValue()
            .iterator()
            .next();
        int delay = STOCK_RECHECK;
        demand.stockSatisfied = false;
        demand.patternMissing = false;
        try {
            if (!isActive(host)) return true;
            if (!network.isCraftable(demand.fluid)) {
                demand.patternMissing = true;
                delay = PATTERN_RETRY;
                return true;
            }
            long amount = orderAmount(network, demand, rule, host);
            if (amount == 0) {
                delay = cacheStock(demand);
                return true;
            }
            if (network.hasActiveOutput(demand.fluid)) return true;
            int freeCpus = network.availableCpuCount();
            if (freeCpus <= plans.size()) {
                if (freeCpus == 0) waitForCpu(network, tick);
                delay = 0;
                return false;
            }
            Future<ICraftingJob> future = network.plan(demand.fluid, amount, host);
            if (future == null) return true;
            plans.put(demand, new Plan(host, future, amount, rule.requestAmount(), tick));
            DISPATCHER.planCount++;
            DISPATCHER.planningNetworks.add(this);
        } catch (RuntimeException e) {
            logFailure(tick, e);
            delay = PATTERN_RETRY;
        } finally {
            if (!plans.containsKey(demand) && demands.get(demand.fluid) == demand) schedule(demand, tick + delay);
        }
        return true;
    }

    private int cacheStock(Demand demand) {
        demand.stockSatisfied = stockMonitor != null;
        return demand.stockSatisfied ? SATISFIED_RECHECK : STOCK_RECHECK;
    }

    private void finish(FluidCraftingNetwork network, Demand demand, Plan plan, long tick) {
        int delay = STOCK_RECHECK;
        try {
            Map<IAEFluidStack, RefillRule> hostTargets = targetsByHost.get(plan.host);
            if (plan.future.isCancelled() || hostTargets == null
                || !hostTargets.containsKey(demand.fluid)
                || !isActive(plan.host)
                || network.hasActiveOutput(demand.fluid)) return;
            RefillRule rule = demand.rule();
            if (rule == null) return;
            long amount = orderAmount(network, demand, rule, plan.host);
            if (amount < plan.amount || rule.requestAmount() != plan.requestAmount) {
                delay = amount > 0 ? 0 : cacheStock(demand);
                return;
            }
            ICraftingJob<?> job = plan.future.get();
            if (job == null || job.isSimulation()) {
                delay = PATTERN_RETRY;
                return;
            }
            network.submit(job, plan.host);
        } catch (InterruptedException e) {
            Thread.currentThread()
                .interrupt();
            return;
        } catch (ExecutionException | RuntimeException e) {
            logFailure(tick, e);
            delay = PATTERN_RETRY;
            return;
        } finally {
            if (demands.get(demand.fluid) == demand) schedule(demand, tick + delay);
        }
    }

    private long orderAmount(FluidCraftingNetwork network, Demand demand, RefillRule rule, IActionHost host) {
        long target = rule.stockTarget();
        long stock = network.available(demand.fluid, host, target);
        if (stock >= target) return 0;
        return rule.requestAmount() > 0 ? rule.requestAmount() : Math.min(MAX_ORDER_AMOUNT, target - stock);
    }

    private boolean isActive(IActionHost host) {
        IGridNode node = host.getActionableNode();
        return node != null && node.getGrid() == grid && node.isActive();
    }

    private void schedule(Demand demand, long due) {
        if (demand.due == due) return;
        unschedule(demand);
        demand.due = due;
        checks.computeIfAbsent(due, ignored -> new LinkedHashSet<>())
            .add(demand);
    }

    private void unschedule(Demand demand) {
        if (demand.due == Long.MAX_VALUE) return;
        LinkedHashSet<Demand> bucket = checks.get(demand.due);
        bucket.remove(demand);
        if (bucket.isEmpty()) checks.remove(demand.due);
        demand.due = Long.MAX_VALUE;
    }

    private void logFailure(long tick, Exception error) {
        if (tick < nextErrorLog) return;
        nextErrorLog = tick + PLAN_TIMEOUT;
        GTNeverReset.LOG.warn("ME fluid refill crafting failed on grid {}", grid.getId(), error);
    }

    private static final class Demand {

        private final IAEFluidStack fluid;
        private final NavigableMap<RefillRule, LinkedHashSet<IActionHost>> hostsByTarget = new TreeMap<>();
        private long due = Long.MAX_VALUE;
        private boolean stockSatisfied;
        private boolean patternMissing;

        private Demand(IAEFluidStack fluid) {
            this.fluid = fluid;
        }

        private RefillRule rule() {
            return hostsByTarget.isEmpty() ? null : hostsByTarget.lastKey();
        }
    }

    @Desugar
    private record RefillRule(long stockTarget, int requestAmount) implements Comparable<RefillRule> {

        @Override
        public int compareTo(RefillRule other) {
            int targetComparison = Long.compare(stockTarget, other.stockTarget);
            return targetComparison == 0 ? Integer.compare(requestAmount, other.requestAmount) : targetComparison;
        }
    }

    private static final class Plan {

        private final IActionHost host;
        private final Future<ICraftingJob> future;
        private final long amount;
        private final int requestAmount;
        private final long started;

        private Plan(IActionHost host, Future<ICraftingJob> future, long amount, int requestAmount, long started) {
            this.host = host;
            this.future = future;
            this.amount = amount;
            this.requestAmount = requestAmount;
            this.started = started;
        }
    }

    public static final class Dispatcher {

        private final LinkedHashSet<FluidCraftingRequests> networks = new LinkedHashSet<>();
        private final LinkedHashSet<FluidCraftingRequests> planningNetworks = new LinkedHashSet<>();
        private final NavigableMap<Long, LinkedHashSet<FluidCraftingRequests>> checkQueue = new TreeMap<>();
        private long tick;
        private int planCount;

        @SubscribeEvent
        public void onServerTick(TickEvent.ServerTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            tick++;
            if (planningNetworks.isEmpty() && (checkQueue.isEmpty() || checkQueue.firstKey() > tick)) return;
            long deadline = System.nanoTime() + TICK_BUDGET_NANOS;
            // Finish before starting another round, so a busy grid cannot keep every freed planning slot.
            Map<FluidCraftingRequests, FluidCraftingNetwork> snapshots = null;
            int planningThisTick = planningNetworks.size();
            while (planningThisTick-- > 0 && System.nanoTime() < deadline) {
                FluidCraftingRequests requests = poll(planningNetworks);
                if (requests == null) break;
                try {
                    if (requests.hasReadyPlans(tick)) {
                        FluidCraftingNetwork snapshot = new FluidCraftingNetwork(requests.grid);
                        if (snapshots == null) snapshots = new IdentityHashMap<>();
                        snapshots.put(requests, snapshot);
                        requests.finishPlans(snapshot, tick, deadline);
                        queueCheck(requests, tick);
                    }
                } finally {
                    if (!requests.plans.isEmpty()) planningNetworks.add(requests);
                }
            }

            while (hasCapacity() && System.nanoTime() < deadline) {
                var entry = checkQueue.firstEntry();
                if (entry == null || entry.getKey() > tick) break;
                FluidCraftingRequests requests = entry.getValue()
                    .iterator()
                    .next();
                removeCheck(requests);
                try {
                    FluidCraftingNetwork snapshot = snapshots == null ? null : snapshots.get(requests);
                    if (snapshot == null) snapshot = new FluidCraftingNetwork(requests.grid);
                    requests.startPlans(snapshot, tick, deadline);
                } finally {
                    queueCheck(requests, tick + 1);
                }
            }
        }

        private void queueCheck(FluidCraftingRequests requests, long earliest) {
            long due = Math.max(earliest, requests.nextCheck());
            if (requests.scheduledCheck == due) return;
            removeCheck(requests);
            if (due == Long.MAX_VALUE) return;
            requests.scheduledCheck = due;
            checkQueue.computeIfAbsent(due, ignored -> new LinkedHashSet<>())
                .add(requests);
        }

        private void removeCheck(FluidCraftingRequests requests) {
            long due = requests.scheduledCheck;
            if (due == Long.MAX_VALUE) return;
            LinkedHashSet<FluidCraftingRequests> bucket = checkQueue.get(due);
            bucket.remove(requests);
            if (bucket.isEmpty()) checkQueue.remove(due);
            requests.scheduledCheck = Long.MAX_VALUE;
        }

        private static FluidCraftingRequests poll(LinkedHashSet<FluidCraftingRequests> queue) {
            var iterator = queue.iterator();
            if (!iterator.hasNext()) return null;
            FluidCraftingRequests first = iterator.next();
            iterator.remove();
            return first;
        }

        public void clear() {
            for (FluidCraftingRequests network : networks) {
                network.stopMonitoring();
                network.scheduledCheck = Long.MAX_VALUE;
                network.nextCpuCheck = 0;
                network.plans.values()
                    .forEach(plan -> plan.future.cancel(false));
                network.plans.clear();
                network.targetsByHost.clear();
                network.demands.clear();
                network.checks.clear();
            }
            networks.clear();
            planningNetworks.clear();
            checkQueue.clear();
            planCount = 0;
            tick = 0;
        }

        private boolean hasCapacity() {
            return planCount < PLANS_PER_SERVER;
        }

        private void cancel(Plan plan) {
            plan.future.cancel(false);
            planCount--;
        }
    }
}
