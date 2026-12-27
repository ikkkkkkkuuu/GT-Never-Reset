package com.xyp.gtneverreset.common.crafting.quantum.ae2;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.Supplier;

import net.minecraft.world.World;

import org.jetbrains.annotations.Nullable;

import com.gtnewhorizon.gtnhlib.util.ServerThreadUtil;
import com.xyp.gtneverreset.common.crafting.quantum.api.crafting.IPatternDetails;
import com.xyp.gtneverreset.common.crafting.quantum.api.stacks.AEKey;
import com.xyp.gtneverreset.common.crafting.quantum.api.stacks.KeyCounter;
import com.xyp.gtneverreset.common.crafting.quantum.crafting.CraftingCalculation;
import com.xyp.gtneverreset.common.crafting.quantum.crafting.CraftingCalculationFailure;
import com.xyp.gtneverreset.common.crafting.quantum.crafting.CraftingPlan;
import com.xyp.gtneverreset.common.me.DireCraftingPatternDetails;

import appeng.api.config.Actionable;
import appeng.api.config.CraftingMode;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingCallback;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.MachineSource;
import appeng.api.networking.security.PlayerSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import appeng.crafting.CraftBranchFailure;
import appeng.crafting.MECraftingInventory;
import appeng.crafting.fast.CraftingJobFast;
import appeng.crafting.v2.CraftingCalculations;
import appeng.crafting.v2.CraftingJobV2;
import appeng.hooks.TickHandler;
import appeng.me.cache.CraftingGridCache;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import it.unimi.dsi.fastutil.objects.Object2LongMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

public final class QuantumCraftingJob<StackType extends IAEStack<StackType>>
    implements ICraftingJob<StackType>, Future<ICraftingJob<StackType>> {

    private static final int MAX_MATRIX_CANDIDATE_PATTERNS = 512;
    private static final int MAX_STOCK_REPLANS = 2;

    private final World world;
    private final IGrid grid;
    private final BaseActionSource actionSource;
    private final StackType output;
    private final CraftingMode craftingMode;
    @Nullable
    private final ICraftingCallback callback;
    @Nullable
    private final Supplier<ICraftingJob<StackType>> nativeJobFactory;
    private QuantumNetworkSnapshot snapshot;
    private volatile CraftingCalculation calculation;
    private volatile CountDownLatch completion = new CountDownLatch(1);
    private final CountDownLatch published = new CountDownLatch(1);
    private final Map<IAEStack<?>, Long> extractionLimits = new HashMap<>();
    private int stockReplans;
    private Iterator<Object2LongMap.Entry<AEKey>> stockChecks;
    private KeyCounter shortfalls;

    private volatile boolean started;
    private volatile boolean cancelled;
    @Nullable
    private volatile CraftingPlan plan;
    private volatile String errorMessage = "";
    private long byteTotal;
    @Nullable
    private MECraftingInventory storageAtBeginning;
    @Nullable
    private volatile ICraftingJob<StackType> nativeJob;
    @Nullable
    private volatile ICraftingJob<StackType> completedJob;

    public QuantumCraftingJob(World world, IGrid grid, BaseActionSource actionSource, StackType what,
        CraftingMode craftingMode, @Nullable ICraftingCallback callback) {
        this(world, grid, actionSource, what, craftingMode, callback, null);
    }

    private QuantumCraftingJob(World world, IGrid grid, BaseActionSource actionSource, StackType what,
        CraftingMode craftingMode, @Nullable ICraftingCallback callback,
        @Nullable Supplier<ICraftingJob<StackType>> nativeJobFactory) {
        this.world = world;
        this.grid = grid;
        this.actionSource = actionSource;
        this.output = what.copy();
        this.craftingMode = craftingMode;
        this.callback = callback;
        this.nativeJobFactory = nativeJobFactory;
        prepareCalculation();
    }

    private void prepareCalculation() {
        this.snapshot = new QuantumNetworkSnapshot(
            grid.getCache(IStorageGrid.class),
            (CraftingGridCache) grid.<ICraftingGrid>getCache(ICraftingGrid.class),
            world,
            Map.copyOf(this.extractionLimits));

        final StackKey key = this.snapshot.getKeyFactory()
            .of(this.output);
        if (key == null) {
            throw new IllegalArgumentException("Invalid Crafting Job Request");
        }
        this.calculation = new CraftingCalculation(
            world,
            this.snapshot,
            this.snapshot,
            describe(actionSource),
            key.toGeneric(this.output.getStackSize()));
    }

    public static <S extends IAEStack<S>> QuantumCraftingJob<S> forMatrix(World world, IGrid grid,
        BaseActionSource source, S requested, CraftingMode mode, boolean liteMode,
        @Nullable ICraftingCallback callback) {
        S output = requested.copy();
        return new QuantumCraftingJob<>(
            world,
            grid,
            source,
            output,
            mode,
            callback,
            () -> liteMode ? new CraftingJobFast<>(world, grid, source, output, mode, null)
                : new CraftingJobV2<>(world, grid, source, output, mode, null));
    }

    public static boolean isMatrixCandidate(CraftingGridCache grid, IAEStack<?> output) {
        var producers = grid.getCraftingMultiPatterns();
        var roots = producers.get(output);
        if (roots == null || roots.size() != 1 || !(roots.get(0) instanceof DireCraftingPatternDetails root)) {
            return false;
        }
        if (root.isCraftable()) return true;

        // Check only the registered patterns here, before taking an inventory snapshot.
        final var seen = new ReferenceOpenHashSet<ICraftingPatternDetails>();
        final var pending = new ArrayDeque<ICraftingPatternDetails>();
        seen.add(root);
        pending.add(root);
        while (!pending.isEmpty()) {
            final IAEStack<?>[] inputs;
            try {
                inputs = pending.removeFirst()
                    .getCondensedAEInputs();
            } catch (RuntimeException e) {
                return false;
            }
            if (inputs == null) return false;
            for (IAEStack<?> input : inputs) {
                if (input == null || input.getStackSize() <= 0) continue;
                var matches = producers.get(input);
                if (matches == null || matches.size() != 1) continue;
                var producer = matches.get(0);
                if (producer instanceof DireCraftingPatternDetails matrix && matrix.isCraftable()) return true;
                if (!seen.add(producer)) continue;
                if (seen.size() > MAX_MATRIX_CANDIDATE_PATTERNS) return false;
                pending.addLast(producer);
            }
        }
        return false;
    }

    private static String describe(BaseActionSource source) {
        if (source instanceof PlayerSource playerSource && playerSource.player != null) {
            return playerSource.player.getCommandSenderName();
        }
        if (source instanceof MachineSource machineSource && machineSource.via != null) {
            return machineSource.via.getClass()
                .getSimpleName();
        }
        return String.valueOf(source);
    }

    private void runCalculation() {
        this.started = true;
        try {
            final CraftingPlan result = this.nativeJobFactory == null ? this.calculation.run()
                : this.calculation.runMatrixFast();
            if (result != null && (this.nativeJobFactory == null || result.variantBudgets() == null
                || result.variantBudgets()
                    .isEmpty())) {
                this.byteTotal = this.nativeJobFactory == null ? computeByteTotal(result)
                    : computeMatrixByteTotal(result);
                this.plan = result;
            }
        } catch (InterruptedException e) {
            this.cancelled = true;
            this.published.countDown();
        } catch (Throwable t) {
            // Already logged by the calculation
            this.errorMessage = describe(t);
        } finally {
            this.completion.countDown();
        }
    }

    private static String describe(Throwable t) {
        for (Throwable cause = t; cause != null; cause = cause.getCause()) {
            if (cause instanceof CraftingCalculationFailure failure) {
                return failure.getMessageKey()
                    .getTranslationKey();
            }
            if (cause instanceof ArithmeticException) {
                return cause.toString();
            }
        }
        return t.toString();
    }

    private static long computeByteTotal(CraftingPlan plan) {
        long bytes = 0;
        for (Object2LongMap.Entry<IPatternDetails> entry : plan.patternTimes()
            .object2LongEntrySet()) {
            for (var output : entry.getKey()
                .getOutputs()) {
                bytes = Math.addExact(
                    bytes,
                    byteCost(output.what(), Math.multiplyExact(output.amount(), entry.getLongValue())));
            }
        }
        bytes = Math.addExact(bytes, byteCost(plan.usedItems()));
        bytes = Math.addExact(bytes, byteCost(plan.emittedItems()));
        return Math.addExact(bytes, byteCost(plan.missingItems()));
    }

    private static long computeMatrixByteTotal(CraftingPlan plan) {
        // Native AE charges for every slot request, including each use of a tool returned to the same CPU.
        var output = plan.finalOutput();
        long bytes = byteCost(output.what(), output.amount());
        for (var entry : plan.patternTimes()
            .object2LongEntrySet()) {
            for (var input : entry.getKey()
                .getInputs()) {
                var slot = input.possibleInputs()[0];
                long count = Math
                    .multiplyExact(slot.amount(), Math.multiplyExact(input.getMultiplier(), entry.getLongValue()));
                bytes = Math.addExact(bytes, byteCost(slot.what(), count));
            }
        }
        return bytes;
    }

    private static long byteCost(KeyCounter counter) {
        long bytes = 0;
        for (Object2LongMap.Entry<AEKey> entry : counter) {
            bytes = Math.addExact(bytes, byteCost(entry.getKey(), entry.getLongValue()));
        }
        return bytes;
    }

    private static long byteCost(AEKey key, long amount) {
        if (amount <= 0) {
            return 0;
        }
        return CraftingCalculations.adjustByteCost(((StackKey) key).getStack(), amount);
    }

    @Nullable
    public CraftingPlan getPlan() {
        return this.plan;
    }

    @Override
    public boolean isSimulation() {
        final CraftingPlan result = this.plan;
        return result == null || result.simulation()
            || this.craftingMode != CraftingMode.IGNORE_MISSING && !result.missingItems()
                .isEmpty();
    }

    @Override
    public long getByteTotal() {
        return this.byteTotal;
    }

    @Override
    public StackType getOutput() {
        return this.output;
    }

    @Override
    public boolean simulateFor(int milli) {
        if (this.cancelled) return false;
        if (this.completion.getCount() != 0) {
            // Byte accounting can still be running after the solver releases the stepping thread.
            if (needsCalculationSlice(milli) || this.completion.getCount() != 0) return true;
            // Give a native fallback its own tick budget after the last matrix slice.
            if (this.nativeJobFactory != null && this.plan == null && !this.cancelled) return true;
        }
        return publishResult(milli);
    }

    private boolean needsCalculationSlice(int milli) {
        return this.completion.getCount() != 0
            && (!this.started || this.calculation.simulateFor((int) Math.min(Integer.MAX_VALUE, milli * 1000L)));
    }

    private boolean publishResult(int milli) {
        return publishResult(milli, 0L);
    }

    private synchronized boolean publishResult(int milli, long deadline) {
        if (this.completedJob != null || this.cancelled) return false;
        if (this.completion.getCount() != 0) return true;
        if (this.nativeJobFactory == null && this.plan != null && this.actionSource != null) {
            try {
                if (checkStock(milli, deadline)) return true;
            } catch (RuntimeException ex) {
                this.errorMessage = describe(ex);
                this.plan = null;
                this.byteTotal = 0;
            }
        }
        ICraftingJob<StackType> completed = this;
        if (this.nativeJobFactory != null) {
            if (this.cancelled) return false;
            if (this.plan == null) {
                // TickHandler is already iterating its jobs. Drive the original job in this slot
                // instead of scheduling another entry from within the active iteration.
                if (deadline != 0L && deadline - System.nanoTime() <= 0) return true;
                if (this.nativeJob == null) this.nativeJob = this.nativeJobFactory.get();
                if (this.cancelled) return false;
                // A timed get shares one budget between the solver, byte accounting and native fallback.
                if (deadline != 0L) {
                    milli = remainingSlice(deadline);
                    if (milli == 0) return true;
                }
                if (this.nativeJob.simulateFor(milli)) return !this.cancelled;
                if (this.cancelled) return false;
                completed = this.nativeJob;
            }
        }
        this.completedJob = completed;
        this.published.countDown();
        if (this.callback != null) this.callback.calculationComplete(completed);
        return false;
    }

    // A storage listing can include items this source cannot actually extract. Check only the plan's withdrawals.
    private boolean checkStock(int milli, long deadline) {
        if (this.plan.usedItems()
            .isEmpty()) return false;
        if (this.stockChecks == null) {
            this.stockChecks = this.plan.usedItems()
                .iterator();
            this.shortfalls = KeyCounter.checked();
        }
        long end = deadline == 0 ? System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(Math.max(1, milli)) : deadline;
        while (this.stockChecks.hasNext()) {
            var entry = this.stockChecks.next();
            var key = (StackKey) entry.getKey();
            long required = entry.getLongValue();
            long available = this.snapshot.simulateExtraction(key, required, this.actionSource);
            if (available < required) {
                this.extractionLimits.put(key.getStack(), available);
                this.shortfalls.add(key, required - available);
            }
            if (System.nanoTime() - end >= 0) return true;
        }
        this.stockChecks = null;
        if (this.shortfalls.isEmpty()) return false;
        if (this.stockReplans >= MAX_STOCK_REPLANS) {
            var previous = this.plan;
            var used = KeyCounter.checked();
            used.addAll(previous.usedItems());
            used.removeAll(this.shortfalls);
            used.removeZeros();
            this.shortfalls.addAll(previous.missingItems());
            this.plan = new CraftingPlan(
                previous.finalOutput(),
                previous.bytes(),
                true,
                used,
                previous.emittedItems(),
                this.shortfalls,
                previous.patternTimes(),
                previous.variantBudgets());
            return false;
        }
        this.stockReplans++;
        this.storageAtBeginning = null;
        this.plan = null;
        this.byteTotal = 0;
        prepareCalculation();
        this.started = false;
        this.completion = new CountDownLatch(1);
        // Keep the same future and AE tick registration. Only the last attempt may publish or invoke the callback.
        CraftingGridCache.getCraftingPool()
            .execute(this::runCalculation);
        return true;
    }

    @Override
    public Future<ICraftingJob<StackType>> schedule() {
        CraftingGridCache.getCraftingPool()
            .execute(this::runCalculation);
        TickHandler.INSTANCE.registerCraftingSimulation(this.world, this);
        return this;
    }

    @Override
    public boolean supportsCPUCluster(ICraftingCPU cluster) {
        if (requiresQuantumCpu()) return isQuantumCPU(cluster);
        return this.plan != null && cluster instanceof CraftingCPUCluster;
    }

    public boolean requiresQuantumCpu() {
        return this.nativeJobFactory == null;
    }

    public static boolean isQuantumCPU(ICraftingCPU cluster) {
        return cluster instanceof QuantumCraftingCpuCluster quantumCluster
            && quantumCluster.getVirtualCPUOwner() != null;
    }

    @Override
    public CraftingMode getCraftingMode() {
        return this.craftingMode;
    }

    @Override
    public boolean supportsOptimization() {
        return true;
    }

    @Override
    public void startCrafting(MECraftingInventory storage, ICraftingCPU craftingCPUCluster, BaseActionSource src) {
        final CraftingPlan result = this.plan;
        if (result == null) {
            throw new IllegalStateException("Quantum crafting job started before its calculation finished");
        }

        final CraftingCPUCluster cluster = (CraftingCPUCluster) craftingCPUCluster;
        for (Object2LongMap.Entry<IPatternDetails> entry : result.patternTimes()
            .object2LongEntrySet()) {
            cluster.addCrafting(((QuantumPattern) entry.getKey()).getDetails(), entry.getLongValue());
        }
        for (Object2LongMap.Entry<AEKey> entry : result.usedItems()) {
            pullStack(storage, cluster, (StackKey) entry.getKey(), entry.getLongValue());
        }
        for (Object2LongMap.Entry<AEKey> entry : result.missingItems()) {
            pullStack(storage, cluster, (StackKey) entry.getKey(), entry.getLongValue());
        }
        for (Object2LongMap.Entry<AEKey> entry : result.emittedItems()) {
            if (entry.getLongValue() > 0) {
                cluster.addEmitable(((StackKey) entry.getKey()).toStack(entry.getLongValue()));
            }
        }
        if (cluster instanceof QuantumCraftingCpuCluster quantumCluster && result.variantBudgets() != null) {
            for (Map.Entry<IPatternDetails, Map<AEKey, KeyCounter>> pattern : result.variantBudgets()
                .entrySet()) {
                for (Map.Entry<AEKey, KeyCounter> input : pattern.getValue()
                    .entrySet()) {
                    final List<IAEStack<?>> variants = new ArrayList<>();
                    for (Object2LongMap.Entry<AEKey> entry : input.getValue()) {
                        variants.add(((StackKey) entry.getKey()).toStack(entry.getLongValue()));
                    }
                    quantumCluster.stageVariantBudget(
                        ((QuantumPattern) pattern.getKey()).getDetails(),
                        ((StackKey) input.getKey()).getStack(),
                        variants);
                }
            }
        }
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    private static void pullStack(MECraftingInventory storage, CraftingCPUCluster cluster, StackKey key, long count) {
        if (count <= 0) {
            return;
        }
        final IAEStack<?> extracted = storage.extractItems((IAEStack) key.toStack(count), Actionable.MODULATE);
        final long extractedCount = extracted == null ? 0 : extracted.getStackSize();
        if (extractedCount != count) {
            if (!cluster.isMissingMode()) {
                throw new CraftBranchFailure(key.toStack(count), count - extractedCount);
            }
            cluster.addEmitable(key.toStack(count - extractedCount));
        }
        if (extracted != null) {
            cluster.addStorage(extracted);
        }
    }

    @Override
    public MECraftingInventory getStorageAtBeginning() {
        MECraftingInventory result = this.storageAtBeginning;
        if (result == null) {
            final CraftingPlan plan = this.plan;
            final List<AEKey> keys = new ArrayList<>();
            if (plan != null) {
                for (Object2LongMap.Entry<AEKey> entry : plan.usedItems()) keys.add(entry.getKey());
                for (Object2LongMap.Entry<AEKey> entry : plan.missingItems()) keys.add(entry.getKey());
            }
            result = this.snapshot.createStorageView(keys);
            if (plan != null) {
                this.storageAtBeginning = result;
            }
        }
        return result;
    }

    @Override
    public void populatePlan(IItemList<IAEStack<?>> list) {
        final CraftingPlan result = this.plan;
        if (result == null) {
            return;
        }

        for (Object2LongMap.Entry<IPatternDetails> entry : result.patternTimes()
            .object2LongEntrySet()) {
            final long times = entry.getLongValue();
            for (IAEStack<?> output : ((QuantumPattern) entry.getKey()).getDetails()
                .getCondensedAEOutputs()) {
                list.addRequestable(
                    output.copy()
                        .setStackSize(0)
                        .setCountRequestable(Math.multiplyExact(times, output.getStackSize()))
                        .setCountRequestableCrafts(times));
            }
        }
        for (Object2LongMap.Entry<AEKey> entry : result.usedItems()) {
            list.add(((StackKey) entry.getKey()).toStack(entry.getLongValue()));
        }
        for (Object2LongMap.Entry<AEKey> entry : result.emittedItems()) {
            list.addRequestable(
                ((StackKey) entry.getKey()).toStack(0)
                    .setCountRequestable(entry.getLongValue()));
        }
        for (Object2LongMap.Entry<AEKey> entry : result.missingItems()) {
            if (this.craftingMode == CraftingMode.IGNORE_MISSING) {
                list.addRequestable(
                    ((StackKey) entry.getKey()).toStack(0)
                        .setCountRequestable(entry.getLongValue()));
            } else {
                list.add(((StackKey) entry.getKey()).toStack(entry.getLongValue()));
            }
        }
    }

    @Override
    public String getErrorMessage() {
        return this.errorMessage;
    }

    @Override
    public synchronized boolean cancel(boolean mayInterruptIfRunning) {
        if (isDone()) return false;
        this.cancelled = true;
        this.published.countDown();
        this.calculation.cancel();
        if (this.nativeJob instanceof Future<?>nativeFuture) nativeFuture.cancel(mayInterruptIfRunning);
        return true;
    }

    @Override
    public boolean isCancelled() {
        return this.cancelled;
    }

    @Override
    public boolean isDone() {
        return this.cancelled || this.completedJob != null;
    }

    @Override
    public ICraftingJob<StackType> get() throws InterruptedException, ExecutionException {
        if (!ServerThreadUtil.isCallingFromMinecraftThread()) {
            this.published.await();
            return getCompletedResult();
        }
        while (!isDone() && !this.cancelled) {
            if (needsCalculationSlice(Integer.MAX_VALUE / 1000)) continue;
            if (this.cancelled) break;
            this.completion.await();
            if (!publishResult(Integer.MAX_VALUE / 1000)) break;
        }
        return getCompletedResult();
    }

    @Override
    public ICraftingJob<StackType> get(long timeout, TimeUnit unit)
        throws InterruptedException, ExecutionException, TimeoutException {
        if (!ServerThreadUtil.isCallingFromMinecraftThread()) {
            if (!this.published.await(timeout, unit)) throw new TimeoutException();
            return getCompletedResult();
        }
        final long deadline = System.nanoTime() + unit.toNanos(timeout);
        while (!isDone() && !this.cancelled) {
            int slice = remainingSlice(deadline);
            if (slice == 0) throw new TimeoutException();
            if (needsCalculationSlice(slice)) continue;
            if (this.cancelled) break;
            if (!this.completion.await(Math.max(0, deadline - System.nanoTime()), TimeUnit.NANOSECONDS)) {
                throw new TimeoutException();
            }
            if (!publishResult(slice, deadline)) break;
        }
        return getCompletedResult();
    }

    private static int remainingSlice(long deadline) {
        long nanos = deadline - System.nanoTime();
        if (nanos <= 0) return 0;
        return (int) Math.min(Integer.MAX_VALUE / 1000, Math.max(1L, TimeUnit.NANOSECONDS.toMillis(nanos)));
    }

    private ICraftingJob<StackType> getCompletedResult() {
        if (this.cancelled) throw new CancellationException();
        return this.completedJob == null ? this : this.completedJob;
    }
}
