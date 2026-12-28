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
import appeng.api.storage.data.IAEStack;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;

/** A grid cache that merges restock rules by precise AE stack identity. */
public abstract class CraftingRequests<S extends IAEStack<S>> implements IGridCache, IMEMonitorHandlerReceiver<S> {

    public static final Dispatcher DISPATCHER = new Dispatcher();
    private static final long TICK_BUDGET_NANOS = 2_000_000L;
    private static final int CHECKS_PER_CHANNEL_TICK = 256;
    private static final int PLANS_PER_GRID = 4;
    private static final int PLANS_PER_SERVER = 8;
    private static final int STOCK_RECHECK = 10;
    private static final int SATISFIED_RECHECK = 100;
    private static final int CPU_RECHECK = 4;
    private static final int CPU_MISSING_RECHECK = 40;
    private static final int PATTERN_RETRY = 40;
    private static final int PLAN_TIMEOUT = 200;

    private final IGrid grid;
    private final long maxOrderAmount;
    private final Map<IActionHost, Map<S, RefillRule>> targetsByHost = new IdentityHashMap<>();
    private final Map<S, Demand<S>> demands = new HashMap<>();
    private final NavigableMap<Long, LinkedHashSet<Demand<S>>> checks = new TreeMap<>();
    private final Map<Demand<S>, Plan> plans = new LinkedHashMap<>();
    private final CachedDemands<S> satisfied = new CachedDemands<>();
    private final CachedDemands<S> missing = new CachedDemands<>();
    private long cacheSequence;
    private long nextErrorLog;
    private IMEMonitor<S> stockMonitor;
    private long nextCpuCheck;
    private long scheduledCheck = Long.MAX_VALUE;

    protected CraftingRequests(IGrid grid, long maxOrderAmount) {
        this.grid = grid;
        this.maxOrderAmount = maxOrderAmount;
    }

    protected abstract IMEMonitor<S> getInventory(IStorageGrid storage);

    public boolean hasHost(IActionHost host) {
        return targetsByHost.containsKey(host);
    }

    public void setTarget(IActionHost host, S identity, long target, long requestAmount) {
        if (target <= 0) {
            Map<S, RefillRule> targets = targetsByHost.get(host);
            if (targets == null) return;
            RefillRule previous = targets.remove(identity);
            if (previous == null) return;
            if (targets.isEmpty()) targetsByHost.remove(host);
            updateDemand(host, identity, previous, null);
        } else {
            Map<S, RefillRule> targets = targetsByHost.computeIfAbsent(host, ignored -> new HashMap<>());
            RefillRule rule = new RefillRule(target, Math.max(0, requestAmount));
            RefillRule previous = targets.put(identity, rule);
            if (rule.equals(previous)) return;
            updateDemand(host, identity, previous, rule);
        }
    }

    public void removeHost(IActionHost host) {
        Map<S, RefillRule> targets = targetsByHost.remove(host);
        if (targets != null) targets.forEach((identity, rule) -> updateDemand(host, identity, rule, null));
    }

    @Override
    public void removeNode(IGridNode node, IGridHost machine) {
        if (machine instanceof IActionHost host) {
            removeHost(host);
        } else
            if (machine instanceof IMetaTileEntity meta && meta.getBaseMetaTileEntity() instanceof IActionHost host) {
                // GT stocking buses own the grid node, while the base tile supplies their action source.
                removeHost(host);
            }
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
    public void postChange(IBaseMonitor<S> monitor, Iterable<S> changes, BaseActionSource source) {
        if (monitor != stockMonitor) return;
        long tick = DISPATCHER.tick;
        boolean woke = false;
        for (S identity : changes) {
            Demand<S> demand = demands.get(identity);
            if (demand != null && demand.stockSatisfied && demand.due > tick) {
                schedule(demand, tick);
                woke = true;
            }
        }
        if (woke) DISPATCHER.queueCheck(this, tick);
    }

    @Override
    public void onListUpdate() {
        if (satisfied.invalidate(cacheSequence)) DISPATCHER.queueCheck(this, DISPATCHER.tick);
    }

    @MENetworkEventSubscribe
    public void onPatternChanged(MENetworkCraftingPatternChange event) {
        if (missing.invalidate(cacheSequence)) DISPATCHER.queueCheck(this, DISPATCHER.tick);
    }

    @MENetworkEventSubscribe
    public void onCpuChanged(MENetworkCraftingCpuChange event) {
        if (nextCpuCheck == 0) return;
        nextCpuCheck = DISPATCHER.tick;
        DISPATCHER.queueCheck(this, DISPATCHER.tick);
    }

    private Demand<S> nextInvalidated() {
        var stock = satisfied.firstInvalidated();
        var pattern = missing.firstInvalidated();
        if (stock == null) return pattern;
        return pattern == null || stock.sequence < pattern.sequence ? stock : pattern;
    }

    private void startMonitoring() {
        IStorageGrid storage = grid.getCache(IStorageGrid.class);
        stockMonitor = storage == null ? null : getInventory(storage);
        if (stockMonitor != null) stockMonitor.addListener(this, stockMonitor);
    }

    private void stopMonitoring() {
        IMEMonitor<S> previous = stockMonitor;
        stockMonitor = null;
        if (previous != null) previous.removeListener(this);
    }

    private void updateDemand(IActionHost host, S identity, RefillRule previous, RefillRule target) {
        Demand<S> demand = demands.computeIfAbsent(identity, key -> new Demand<>(key));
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
            DISPATCHER.cancel(grid, plan);
            if (plans.isEmpty()) DISPATCHER.planningNetworks.remove(this);
        }
        if (winner == null) {
            demands.remove(identity);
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
        return Math.max(nextCpuCheck, nextInvalidated() == null ? checks.firstKey() : DISPATCHER.tick);
    }

    private boolean hasReadyPlans(long tick) {
        for (Plan plan : plans.values()) {
            if (tick - plan.started >= PLAN_TIMEOUT || (tick >= nextCpuCheck && plan.future.isDone())) return true;
        }
        return false;
    }

    private void waitForCpu(CraftingRequestNetwork<S> network, long tick) {
        nextCpuCheck = tick + (network.hasCpus() ? CPU_RECHECK : CPU_MISSING_RECHECK);
    }

    private CraftingRequestNetwork<S> networkSnapshot() {
        IStorageGrid storage = grid.getCache(IStorageGrid.class);
        return new CraftingRequestNetwork<>(grid, storage == null ? null : getInventory(storage));
    }

    private void finishPlans(long tick, long deadline) {
        CraftingRequestNetwork<S> network = networkSnapshot();
        for (var iterator = plans.entrySet()
            .iterator(); iterator.hasNext() && System.nanoTime() < deadline;) {
            var entry = iterator.next();
            Plan plan = entry.getValue();
            boolean expired = tick - plan.started >= PLAN_TIMEOUT;
            if (!expired && (tick < nextCpuCheck || !plan.future.isDone())) continue;
            Demand<S> demand = entry.getKey();
            boolean alreadyCrafting = !expired && network.hasActiveOutput(demand.identity);
            if (!expired && !alreadyCrafting && network.availableCpuCount() == 0) {
                waitForCpu(network, tick);
                continue;
            }
            iterator.remove();
            if (expired || alreadyCrafting) {
                DISPATCHER.cancel(grid, plan);
                schedule(demand, tick + STOCK_RECHECK);
            } else {
                DISPATCHER.releasePlan(grid);
                finish(network, demand, plan, tick);
            }
        }
    }

    private void startPlans(long tick, long deadline) {
        if (!DISPATCHER.hasGridCapacity(grid)) return;
        CraftingRequestNetwork<S> network = networkSnapshot();
        if (nextCpuCheck != 0) {
            if (network.availableCpuCount() == 0) {
                waitForCpu(network, tick);
                return;
            }
            nextCpuCheck = 0;
        }
        for (int checked = 0; checked < CHECKS_PER_CHANNEL_TICK && tick >= nextCpuCheck
            && DISPATCHER.hasGridCapacity(grid)
            && DISPATCHER.hasCapacity()
            && System.nanoTime() < deadline; checked++) {
            var first = checks.firstEntry();
            if (first == null) break;
            Demand<S> demand = first.getKey() <= tick ? first.getValue()
                .iterator()
                .next() : nextInvalidated();
            if (demand == null) break;
            unschedule(demand);
            if (!tryStart(network, demand, tick)) break;
        }
    }

    private boolean tryStart(CraftingRequestNetwork<S> network, Demand<S> demand, long tick) {
        var selected = demand.hostsByTarget.lastEntry();
        RefillRule rule = selected.getKey();
        IActionHost host = selected.getValue()
            .iterator()
            .next();
        int delay = STOCK_RECHECK;
        demand.stockSatisfied = false;
        demand.patternMissing = false;
        try {
            if (!isActive(host)) {
                removeHost(host);
                delay = 0;
                return true;
            }
            if (!network.hasInventory()) return true;
            if (!network.isCraftable(demand.identity)) {
                demand.patternMissing = true;
                delay = PATTERN_RETRY;
                return true;
            }
            long amount = orderAmount(network, demand, rule, host);
            if (amount == 0) {
                delay = cacheStock(demand);
                return true;
            }
            if (network.hasActiveOutput(demand.identity)) return true;
            int freeCpus = network.availableCpuCount();
            if (freeCpus <= DISPATCHER.plansOnGrid(grid)) {
                if (freeCpus == 0) waitForCpu(network, tick);
                delay = 0;
                return false;
            }
            Future<ICraftingJob> future = network.plan(demand.identity, amount, host);
            if (future == null) return true;
            plans.put(demand, new Plan(host, future, amount, rule.requestAmount(), tick));
            DISPATCHER.reservePlan(grid);
            DISPATCHER.planningNetworks.add(this);
        } catch (RuntimeException e) {
            logFailure(tick, e);
            delay = PATTERN_RETRY;
        } finally {
            if (!plans.containsKey(demand) && demands.get(demand.identity) == demand) schedule(demand, tick + delay);
        }
        return true;
    }

    private int cacheStock(Demand<S> demand) {
        demand.stockSatisfied = stockMonitor != null;
        return demand.stockSatisfied ? SATISFIED_RECHECK : STOCK_RECHECK;
    }

    private void finish(CraftingRequestNetwork<S> network, Demand<S> demand, Plan plan, long tick) {
        int delay = STOCK_RECHECK;
        try {
            Map<S, RefillRule> hostTargets = targetsByHost.get(plan.host);
            if (plan.future.isCancelled() || hostTargets == null
                || !hostTargets.containsKey(demand.identity)
                || !network.hasInventory()
                || !isActive(plan.host)
                || network.hasActiveOutput(demand.identity)) return;
            RefillRule rule = demand.rule();
            if (rule == null) return;
            long amount = orderAmount(network, demand, rule, plan.host);
            if (amount != plan.amount || rule.requestAmount() != plan.requestAmount) {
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
            if (demands.get(demand.identity) == demand) schedule(demand, tick + delay);
        }
    }

    private long orderAmount(CraftingRequestNetwork<S> network, Demand<S> demand, RefillRule rule, IActionHost host) {
        long target = rule.stockTarget();
        long stock = network.available(demand.identity, host, target);
        if (stock >= target) return 0;
        return Math.min(maxOrderAmount, rule.requestAmount() > 0 ? rule.requestAmount() : target - stock);
    }

    private boolean isActive(IActionHost host) {
        IGridNode node = host.getActionableNode();
        return node != null && node.getGrid() == grid && node.isActive();
    }

    private void schedule(Demand<S> demand, long due) {
        if (demand.due == due) return;
        unschedule(demand);
        demand.due = due;
        checks.computeIfAbsent(due, ignored -> new LinkedHashSet<>())
            .add(demand);
        if (due > DISPATCHER.tick && (demand.stockSatisfied || demand.patternMissing)) {
            demand.sequence = ++cacheSequence;
            (demand.stockSatisfied ? satisfied : missing).waiting.add(demand);
        }
    }

    private void unschedule(Demand<S> demand) {
        if (demand.due == Long.MAX_VALUE) return;
        if (demand.stockSatisfied) satisfied.waiting.remove(demand);
        if (demand.patternMissing) missing.waiting.remove(demand);
        LinkedHashSet<Demand<S>> bucket = checks.get(demand.due);
        bucket.remove(demand);
        if (bucket.isEmpty()) checks.remove(demand.due);
        demand.due = Long.MAX_VALUE;
    }

    private void logFailure(long tick, Exception error) {
        if (tick < nextErrorLog) return;
        nextErrorLog = tick + PLAN_TIMEOUT;
        GTNeverReset.LOG.warn("ME restock crafting failed on grid {}", grid.getId(), error);
    }

    /**
     * An AE list rebuild may emit many notifications before the next tick. Advance a watermark in O(1) per
     * notification. The normal dispatcher drains the affected prefix under its existing tick and plan budgets.
     * Entries rechecked after the notification are appended beyond the watermark, even within the same tick.
     */
    private static final class CachedDemands<S extends IAEStack<S>> {

        private final LinkedHashSet<Demand<S>> waiting = new LinkedHashSet<>();
        private long invalidThrough;

        private boolean invalidate(long sequence) {
            if (waiting.isEmpty() || invalidThrough == sequence) return false;
            invalidThrough = sequence;
            return true;
        }

        private Demand<S> firstInvalidated() {
            if (invalidThrough == 0 || waiting.isEmpty()) return null;
            var first = waiting.iterator()
                .next();
            if (first.sequence <= invalidThrough) return first;
            invalidThrough = 0;
            return null;
        }
    }

    private static final class Demand<S extends IAEStack<S>> {

        private final S identity;
        private final NavigableMap<RefillRule, LinkedHashSet<IActionHost>> hostsByTarget = new TreeMap<>();
        private long due = Long.MAX_VALUE;
        private long sequence;
        private boolean stockSatisfied;
        private boolean patternMissing;

        private Demand(S identity) {
            this.identity = identity;
        }

        private RefillRule rule() {
            return hostsByTarget.isEmpty() ? null : hostsByTarget.lastKey();
        }
    }

    @Desugar
    private record RefillRule(long stockTarget, long requestAmount) implements Comparable<RefillRule> {

        @Override
        public int compareTo(RefillRule other) {
            int targetComparison = Long.compare(stockTarget, other.stockTarget);
            return targetComparison == 0 ? Long.compare(requestAmount, other.requestAmount) : targetComparison;
        }
    }

    private static final class Plan {

        private final IActionHost host;
        private final Future<ICraftingJob> future;
        private final long amount;
        private final long requestAmount;
        private final long started;

        private Plan(IActionHost host, Future<ICraftingJob> future, long amount, long requestAmount, long started) {
            this.host = host;
            this.future = future;
            this.amount = amount;
            this.requestAmount = requestAmount;
            this.started = started;
        }
    }

    public static final class Dispatcher {

        private final LinkedHashSet<CraftingRequests<?>> networks = new LinkedHashSet<>();
        private final LinkedHashSet<CraftingRequests<?>> planningNetworks = new LinkedHashSet<>();
        private final NavigableMap<Long, LinkedHashSet<CraftingRequests<?>>> checkQueue = new TreeMap<>();
        private final Map<IGrid, Integer> plansByGrid = new IdentityHashMap<>();
        private long tick;
        private int planCount;

        @SubscribeEvent
        public void onServerTick(TickEvent.ServerTickEvent event) {
            if (event.phase != TickEvent.Phase.END) return;
            tick++;
            if (planningNetworks.isEmpty() && (checkQueue.isEmpty() || checkQueue.firstKey() > tick)) return;
            long deadline = System.nanoTime() + TICK_BUDGET_NANOS;
            // Finish before starting another round, so a busy grid cannot keep every freed planning slot.
            int planningThisTick = planningNetworks.size();
            while (planningThisTick-- > 0 && System.nanoTime() < deadline) {
                CraftingRequests<?> requests = poll(planningNetworks);
                if (requests == null) break;
                try {
                    if (requests.hasReadyPlans(tick)) {
                        requests.finishPlans(tick, deadline);
                        queueCheck(requests, tick);
                    }
                } finally {
                    if (!requests.plans.isEmpty()) planningNetworks.add(requests);
                }
            }

            while (hasCapacity() && System.nanoTime() < deadline) {
                var entry = checkQueue.firstEntry();
                if (entry == null || entry.getKey() > tick) break;
                CraftingRequests<?> requests = entry.getValue()
                    .iterator()
                    .next();
                removeCheck(requests);
                try {
                    requests.startPlans(tick, deadline);
                } finally {
                    queueCheck(requests, tick + 1);
                }
            }
        }

        private void queueCheck(CraftingRequests<?> requests, long earliest) {
            long due = Math.max(earliest, requests.nextCheck());
            if (requests.scheduledCheck == due) return;
            removeCheck(requests);
            if (due == Long.MAX_VALUE) return;
            requests.scheduledCheck = due;
            checkQueue.computeIfAbsent(due, ignored -> new LinkedHashSet<>())
                .add(requests);
        }

        private void removeCheck(CraftingRequests<?> requests) {
            long due = requests.scheduledCheck;
            if (due == Long.MAX_VALUE) return;
            LinkedHashSet<CraftingRequests<?>> bucket = checkQueue.get(due);
            bucket.remove(requests);
            if (bucket.isEmpty()) checkQueue.remove(due);
            requests.scheduledCheck = Long.MAX_VALUE;
        }

        private static CraftingRequests<?> poll(LinkedHashSet<CraftingRequests<?>> queue) {
            var iterator = queue.iterator();
            if (!iterator.hasNext()) return null;
            CraftingRequests<?> first = iterator.next();
            iterator.remove();
            return first;
        }

        public void clear() {
            for (CraftingRequests<?> network : networks) {
                network.stopMonitoring();
                network.scheduledCheck = Long.MAX_VALUE;
                network.nextCpuCheck = 0;
                network.nextErrorLog = 0;
                network.plans.values()
                    .forEach(plan -> plan.future.cancel(false));
                network.plans.clear();
                network.targetsByHost.clear();
                network.demands.clear();
                network.checks.clear();
                network.satisfied.waiting.clear();
                network.missing.waiting.clear();
            }
            networks.clear();
            planningNetworks.clear();
            checkQueue.clear();
            plansByGrid.clear();
            planCount = 0;
            tick = 0;
        }

        private boolean hasCapacity() {
            return planCount < PLANS_PER_SERVER;
        }

        private boolean hasGridCapacity(IGrid grid) {
            return plansOnGrid(grid) < PLANS_PER_GRID;
        }

        private int plansOnGrid(IGrid grid) {
            return plansByGrid.getOrDefault(grid, 0);
        }

        private void reservePlan(IGrid grid) {
            plansByGrid.merge(grid, 1, Integer::sum);
            planCount++;
        }

        private void releasePlan(IGrid grid) {
            int remaining = plansOnGrid(grid) - 1;
            if (remaining == 0) plansByGrid.remove(grid);
            else plansByGrid.put(grid, remaining);
            planCount--;
        }

        private void cancel(IGrid grid, Plan plan) {
            plan.future.cancel(false);
            releasePlan(grid);
        }
    }
}
