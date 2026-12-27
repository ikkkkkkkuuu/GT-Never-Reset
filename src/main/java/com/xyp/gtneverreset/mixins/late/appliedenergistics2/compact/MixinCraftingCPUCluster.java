package com.xyp.gtneverreset.mixins.late.appliedenergistics2.compact;

import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.api.mixinHelper.LargeInventoryCrafting;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityOverloadedProvider;
import com.xyp.gtneverreset.common.crafting.batch.BatchDispatchState;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.BatchPlan;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.CommitResult;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.MediumStrategy;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.SessionAllocation;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.SessionSegment;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlannerImpl;
import com.xyp.gtneverreset.common.crafting.quantum.ae2.QuantumCraftingCpuCluster;
import com.xyp.gtneverreset.common.machine.hatch.CircuitMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import com.xyp.gtneverreset.common.machine.multiblock.AssemblerMatrix;
import com.xyp.gtneverreset.common.me.CraftingDispatchDiagnostics;
import com.xyp.gtneverreset.common.me.CraftingDispatchDiagnostics.Attempt;
import com.xyp.gtneverreset.common.me.CraftingDispatchDiagnostics.Reason;
import com.xyp.gtneverreset.common.me.CraftingMachineMonitor;
import com.xyp.gtneverreset.common.me.CraftingMachineMonitor.Dispatch;
import com.xyp.gtneverreset.common.me.DireCraftingPatternDetails;

import appeng.api.config.Actionable;
import appeng.api.config.PowerMultiplier;
import appeng.api.networking.crafting.ICraftingMedium;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.MachineSource;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.crafting.MECraftingInventory;
import appeng.me.cache.CraftingGridCache;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.me.diagnostics.CraftingDiagnosticSessionId;
import appeng.util.item.AEItemStack;

@Mixin(value = CraftingCPUCluster.class, remap = false)
public abstract class MixinCraftingCPUCluster {

    @Unique
    private static final CraftingBatchPlanner GTNR$BATCH_PLANNER = new CraftingBatchPlannerImpl();

    @Unique
    private static final int GTNR$MAX_BUSY_REASONS = 128;

    @Shadow
    private int remainingOperations;

    @Shadow
    private MECraftingInventory inventory;

    @Shadow
    protected CraftingCPUCluster.finalOutput finalOutput;

    @Shadow
    protected MachineSource machineSrc;

    @Shadow
    protected abstract void postChange(IAEStack<?> change, BaseActionSource source);

    /**
     * Starts one dispatch context after AE resolves every medium registered for the pattern.
     */
    @WrapOperation(
        method = "executeCrafting",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/me/cache/CraftingGridCache;getMediums(Lappeng/api/networking/crafting/ICraftingPatternDetails;)Ljava/util/List;"),
        require = 1)
    private List<ICraftingMedium> gtnr$beginDispatch(CraftingGridCache cache, ICraftingPatternDetails details,
        Operation<List<ICraftingMedium>> original,
        @Local(name = "craftingEntry") Map.Entry<ICraftingPatternDetails, ?> craftingEntry,
        @Share("gtnr$batchDispatch") LocalRef<BatchDispatchState> contextRef) {
        List<ICraftingMedium> media = original.call(cache, details);
        List<Boolean> compatibility = new ArrayList<>(media.size());
        boolean quantumCpu = (Object) this instanceof QuantumCraftingCpuCluster;
        boolean onlyPatternBuffers = quantumCpu && !media.isEmpty();
        boolean onlyCircuitBuffers = onlyPatternBuffers;
        for (ICraftingMedium medium : media) {
            compatibility.add(gtnr$isCompatiblePair(details, medium, quantumCpu));
            onlyPatternBuffers &= medium instanceof SuperMTEHatchCraftingInputME;
            onlyCircuitBuffers &= medium instanceof CircuitMEPatternBuffer;
        }

        Object progress = craftingEntry.getValue();
        if (!(progress instanceof AccessorTaskProgress taskProgress)) {
            GTNeverReset.LOG.error("AE crafting task progress is missing the GTNL accessor for pattern {}", details);
            contextRef.set(new BatchDispatchState(details, null, null, MediumStrategy.Native));
            return media;
        }

        MediumStrategy strategy = GTNR$BATCH_PLANNER.resolveMediumStrategy(compatibility);
        if (strategy == MediumStrategy.Batch && onlyPatternBuffers) {
            strategy = onlyCircuitBuffers ? MediumStrategy.CircuitBuffer : MediumStrategy.PatternBuffer;
            if (finalOutput.isFakeCrafting() && finalOutput.isFinalPattern(details)) strategy = MediumStrategy.Native;
        }
        contextRef.set(new BatchDispatchState(details, taskProgress::getValue, taskProgress::setValue, strategy));
        return media;
    }

    @WrapOperation(
        method = "executeCrafting",
        at = @At(value = "INVOKE", target = "Ljava/util/HashSet;contains(Ljava/lang/Object;)Z"),
        require = 1)
    private boolean gtnr$observeCachedBusyProvider(HashSet<?> knownBusy, Object medium, Operation<Boolean> original,
        @Local(name = "details") ICraftingPatternDetails details,
        @Share("gtnr$busyReasons") LocalRef<Map<ICraftingMedium, Reason>> busyReasons) {
        boolean busy = original.call(knownBusy, medium);
        Map<ICraftingMedium, Reason> reasons = busyReasons.get();
        if (busy && reasons != null) {
            Reason reason = reasons.get(medium);
            if (reason != null)
                CraftingDispatchDiagnostics.recordRejection((CraftingCPUCluster) (Object) this, details, reason);
        }
        return busy;
    }

    @WrapOperation(
        method = "executeCrafting",
        at = @At(value = "INVOKE", target = "Lappeng/api/networking/crafting/ICraftingMedium;isBusy()Z"),
        require = 1)
    private boolean gtnr$observeBusyProvider(ICraftingMedium medium, Operation<Boolean> original,
        @Local(name = "details") ICraftingPatternDetails details,
        @Share("gtnr$busyReasons") LocalRef<Map<ICraftingMedium, Reason>> busyReasons) {
        try (Attempt attempt = CraftingDispatchDiagnostics.begin(medium)) {
            boolean busy = original.call(medium);
            Reason reason = attempt == null ? null : attempt.reason();
            if (busy && reason != null) {
                Map<ICraftingMedium, Reason> reasons = busyReasons.get();
                if (reasons == null) {
                    reasons = new HashMap<>();
                    busyReasons.set(reasons);
                }
                if (reasons.size() < GTNR$MAX_BUSY_REASONS) reasons.put(medium, reason);
                CraftingDispatchDiagnostics.recordRejection((CraftingCPUCluster) (Object) this, details, reason);
            }
            return busy;
        }
    }

    /**
     * Plans from AE's expanded one-craft inputs and returns independent stacks scaled to the exact batch.
     */
    @WrapOperation(
        method = "executeCrafting",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/me/cluster/implementations/CraftingCPUCluster;getExpandedInputs(Lappeng/api/networking/crafting/ICraftingPatternDetails;Lappeng/me/cache/CraftingGridCache;)Ljava/util/List;"),
        require = 1)
    private List<IAEStack<?>> gtnr$planExpandedInputs(CraftingCPUCluster cluster, ICraftingPatternDetails details,
        CraftingGridCache cache, Operation<List<IAEStack<?>>> original, IEnergyGrid eg,
        @Share("gtnr$batchDispatch") LocalRef<BatchDispatchState> contextRef) {
        List<IAEStack<?>> expandedInputs = original.call(cluster, details, cache);
        BatchDispatchState context = contextRef.get();
        if (expandedInputs == null || context == null || !context.hasTask()) return expandedInputs;

        MediumStrategy strategy = context.mediumStrategy();
        if (strategy == MediumStrategy.Native) return expandedInputs;

        boolean physicalHatch = !(details instanceof DireCraftingPatternDetails);
        boolean physicalSlots = physicalHatch && strategy != MediumStrategy.CircuitBuffer;
        long physicalLimit = physicalSlots
            ? CraftingBatchPlannerImpl.limitPhysicalInputs(context.taskValue(), expandedInputs)
            : context.taskValue();
        long requestedCrafts = physicalSlots && !(cluster instanceof QuantumCraftingCpuCluster)
            ? Math.min(physicalLimit, this.remainingOperations)
            : physicalLimit;
        boolean freeDispatch = cluster instanceof QuantumCraftingCpuCluster || !physicalHatch;
        BatchPlan plan = cluster instanceof QuantumCraftingCpuCluster quantum && quantum.hasInputLimits(details)
            ? GTNR$BATCH_PLANNER.plan(
                requestedCrafts,
                context.mediumStrategy(),
                expandedInputs,
                details.getCondensedAEOutputs(),
                input -> quantum.getBudgetedAvailable(details, input),
                requested -> requested)
            : GTNR$BATCH_PLANNER.plan(
                requestedCrafts,
                context.mediumStrategy(),
                expandedInputs,
                details.getCondensedAEOutputs(),
                this.inventory,
                requested -> freeDispatch ? requested
                    : eg.extractAEPower(requested, Actionable.SIMULATE, PowerMultiplier.CONFIG));
        context.resetForPlan(plan, physicalLimit, requestedCrafts);
        if (!plan.isBatched()) return expandedInputs;

        try {
            return GTNR$BATCH_PLANNER.scaleInputs(expandedInputs, plan.getCrafts());
        } catch (ArithmeticException exception) {
            GTNeverReset.LOG.error(
                "AE batch input scaling violated its checked plan for pattern {} and {} crafts",
                details,
                plan.getCrafts(),
                exception);
            context.reject();
            return expandedInputs;
        }
    }

    /**
     * Rejects a planned dispatch if the actual extraction no longer matches the expanded request.
     */
    @WrapOperation(
        method = "executeCrafting",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/crafting/MECraftingInventory;extractItems(Lappeng/api/storage/data/IAEStack;Lappeng/api/config/Actionable;)Lappeng/api/storage/data/IAEStack;"),
        require = 1)
    private IAEStack<?> gtnr$validateActualExtraction(MECraftingInventory craftingInventory, IAEStack<?> request,
        Actionable mode, Operation<IAEStack<?>> original,
        @Share("gtnr$batchDispatch") LocalRef<BatchDispatchState> contextRef) {
        IAEStack<?> extracted = original.call(craftingInventory, request, mode);
        BatchDispatchState context = contextRef.get();
        if (context == null || !context.isPlannedBatch() || mode != Actionable.MODULATE) return extracted;
        if (extracted != null && extracted.getStackSize() == request.getStackSize()) return extracted;

        GTNeverReset.LOG.error(
            "AE batch extraction contract changed after planning for pattern {}: requested {}, extracted {}",
            context.details(),
            request.getStackSize(),
            extracted == null ? 0 : extracted.getStackSize());
        context.reject();
        if (extracted != null) craftingInventory.injectItems(extracted, Actionable.MODULATE);
        return null;
    }

    /**
     * Treats pushPattern as the transaction boundary for task, operation-budget, and diagnostics state.
     */
    @WrapOperation(
        method = "executeCrafting",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/api/networking/crafting/ICraftingMedium;pushPattern(Lappeng/api/networking/crafting/ICraftingPatternDetails;Lnet/minecraft/inventory/InventoryCrafting;)Z"),
        require = 1)
    private boolean gtnr$commitAcceptedBatch(ICraftingMedium medium, ICraftingPatternDetails details,
        InventoryCrafting craftingInventory, Operation<Boolean> original,
        @Share("gtnr$batchDispatch") LocalRef<BatchDispatchState> contextRef,
        @Share("gtnr$monitorDispatch") LocalRef<Dispatch> dispatchRef) {
        dispatchRef.set(null);
        BatchDispatchState context = contextRef.get();
        if (context == null || !context.isPlannedBatch()) {
            if (!(craftingInventory instanceof LargeInventoryCrafting largeInventory)) {
                return gtnr$pushAndObserve(medium, details, craftingInventory, original, dispatchRef);
            }
            largeInventory.gtnr$setAssemblerSize(1);
            boolean handleRemainders = medium instanceof AssemblerMatrix
                && details instanceof DireCraftingPatternDetails
                && details.isCraftable()
                && !(finalOutput.isFakeCrafting() && finalOutput.isFinalPattern(details));
            largeInventory.gtnr$setMatrixRemaindersHandledByCpu(handleRemainders);
            try {
                return gtnr$pushAndObserve(medium, details, craftingInventory, original, dispatchRef);
            } finally {
                largeInventory.gtnr$setMatrixRemaindersHandledByCpu(false);
            }
        }
        if (context.isRejected()) return false;
        if (!(craftingInventory instanceof LargeInventoryCrafting largeInventory)) {
            GTNeverReset.LOG
                .error("AE supplied a crafting inventory without long batch support for pattern {}", details);
            context.reject();
            return false;
        }

        CommitResult commit;
        try {
            commit = GTNR$BATCH_PLANNER.commit(context.plan(), true, context.taskValue(), this.remainingOperations);
        } catch (RuntimeException exception) {
            GTNeverReset.LOG.error("AE batch commit precondition failed for pattern {}", details, exception);
            context.reject();
            return false;
        }

        largeInventory.gtnr$setAssemblerSize(
            context.plan()
                .getCrafts());
        boolean accepted;
        try {
            accepted = gtnr$pushAndObserve(medium, details, craftingInventory, original, dispatchRef);
        } finally {
            largeInventory.gtnr$setAssemblerSize(1);
        }
        if (!accepted) return false;

        int remaining = context.complete(commit);
        // AE charges one operation for this handoff immediately after pushPattern returns.
        if (!context.mediumStrategy()
            .isPatternBuffer()) this.remainingOperations = remaining;
        return true;
    }

    /** Keeps a surviving tool available for the next matrix handoff in the same CPU tick. */
    @WrapOperation(
        method = "executeCrafting",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/util/Platform;getContainerItem(Lnet/minecraft/item/ItemStack;)Lnet/minecraft/item/ItemStack;"),
        require = 1)
    private ItemStack gtnr$returnMatrixTool(ItemStack input, Operation<ItemStack> original,
        @Local(name = "medium") ICraftingMedium medium, @Local(name = "details") ICraftingPatternDetails details) {
        if (!(medium instanceof AssemblerMatrix matrix) || !(details instanceof DireCraftingPatternDetails)
            || !details.isCraftable()) return original.call(input);

        boolean reuseTool = DireCraftingPatternDetails.isReusableTool(input);
        ItemStack remainder = original.call(input);
        if (remainder == null || remainder.stackSize <= 0) return null;

        IAEItemStack remainingItem = AEItemStack.create(remainder);
        if (reuseTool && input.getItem() == remainder.getItem() && !finalOutput.isFinalOutput(remainingItem)) {
            inventory.injectItems(remainingItem, Actionable.MODULATE);
            postChange(remainingItem, machineSrc);
            return null;
        }
        matrix.queueCraftingReturn(remainingItem);
        return remainder;
    }

    /**
     * Consumes diagnostics counts by session segments instead of invoking AE's one-craft session method repeatedly.
     */
    @WrapOperation(
        method = "executeCrafting",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/me/cluster/implementations/CraftingCPUCluster$TaskProgress;consumeCraftSession()Lappeng/me/diagnostics/CraftingDiagnosticSessionId;"),
        require = 1)
    private CraftingDiagnosticSessionId gtnr$consumeBatchSessions(CraftingCPUCluster.TaskProgress taskProgress,
        Operation<CraftingDiagnosticSessionId> original,
        @Share("gtnr$batchDispatch") LocalRef<BatchDispatchState> contextRef) {
        BatchDispatchState context = contextRef.get();
        if (context == null || !context.isCommitted()) return original.call(taskProgress);

        AccessorTaskProgress accessor = (AccessorTaskProgress) taskProgress;
        context.recordSessions(
            GTNR$BATCH_PLANNER.consumeSessions(
                gtnr$sessionSegments(accessor.getDiagnosticSessionCrafts()),
                context.plan()
                    .getCrafts()));
        long consumedCrafts = context.sessions()
            .getConsumedCrafts();
        if (consumedCrafts > 0 && consumedCrafts < context.plan()
            .getCrafts()) {
            GTNeverReset.LOG.error(
                "AE batch diagnostics session counts ended early for pattern {}: planned {}, consumed {}",
                context.details(),
                context.plan()
                    .getCrafts(),
                consumedCrafts);
        }
        return context.sessions()
            .getFirstSessionId();
    }

    /**
     * Returns checked output copies so diagnostics, postChange, waitingFor, and status observe one batch quantity.
     */
    @WrapOperation(
        method = "executeCrafting",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/api/networking/crafting/ICraftingPatternDetails;getCondensedAEOutputs()[Lappeng/api/storage/data/IAEStack;"),
        require = 1)
    private IAEStack<?>[] gtnr$scaleCommittedOutputs(ICraftingPatternDetails details, Operation<IAEStack<?>[]> original,
        @Local(name = "expandedInputs") LocalRef<List<IAEStack<?>>> expandedInputs,
        @Share("gtnr$batchDispatch") LocalRef<BatchDispatchState> contextRef,
        @Share("gtnr$monitorDispatch") LocalRef<Dispatch> dispatchRef) {
        IAEStack<?>[] outputs = original.call(details);
        BatchDispatchState context = contextRef.get();
        if (context != null && context.isCommitted()) {
            // A second delivery in this loop must plan again from one craft and the remaining stock.
            if (context.mediumStrategy()
                .isPatternBuffer()) expandedInputs.set(null);
            outputs = GTNR$BATCH_PLANNER.scaleOutputs(
                outputs,
                context.plan()
                    .getCrafts());
        }
        Dispatch dispatch = dispatchRef.get();
        CraftingCPUCluster cpu = (CraftingCPUCluster) (Object) this;
        if (dispatch != null) CraftingMachineMonitor.record(cpu, dispatch, outputs);
        CraftingDispatchDiagnostics.recordAcceptance(cpu, outputs, context == null ? null : context.acceptedLimit());
        return outputs;
    }

    /**
     * Splits a scaled expected output across the session segments consumed by this committed batch.
     */
    @WrapOperation(
        method = "executeCrafting",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/me/cluster/implementations/CraftingCpuDiagnostics;recordExpectedOutput(Lappeng/api/storage/data/IAEStack;JLappeng/me/diagnostics/CraftingDiagnosticSessionId;)V"),
        require = 1)
    private void gtnr$recordBatchExpectedOutput(@Coerce Object diagnostics, IAEStack<?> scaledOutput,
        long outputObservedAtTick, CraftingDiagnosticSessionId nativeSession, Operation<Void> original,
        @Share("gtnr$batchDispatch") LocalRef<BatchDispatchState> contextRef) {
        BatchDispatchState context = contextRef.get();
        if (context == null || !context.isCommitted() || context.sessions() == null) {
            original.call(diagnostics, scaledOutput, outputObservedAtTick, nativeSession);
            return;
        }

        long crafts = context.plan()
            .getCrafts();
        if (scaledOutput.getStackSize() % crafts != 0) {
            GTNeverReset.LOG.error(
                "AE batch diagnostics received a non-divisible output for pattern {}: amount {}, crafts {}",
                context.details(),
                scaledOutput.getStackSize(),
                crafts);
            return;
        }

        long baseOutput = scaledOutput.getStackSize() / crafts;
        for (SessionAllocation<CraftingDiagnosticSessionId> allocation : context.sessions()
            .getAllocations()) {
            IAEStack<?> sessionOutput = scaledOutput.copy();
            sessionOutput.setStackSize(GTNR$BATCH_PLANNER.checkedMultiply(baseOutput, allocation.getCrafts()));
            original.call(diagnostics, sessionOutput, outputObservedAtTick, allocation.getSessionId());
        }
    }

    @Inject(method = "recordReturnedOutputs", at = @At("RETURN"), require = 1)
    private void gtnr$forgetReturnedOutput(IAEStack<?> stack, CallbackInfo ci) {
        CraftingCPUCluster cpu = (CraftingCPUCluster) (Object) this;
        CraftingMachineMonitor.returned(cpu, stack);
        CraftingDispatchDiagnostics.returned(cpu, stack);
    }

    @Inject(method = { "cancel", "destroy" }, at = @At("RETURN"), require = 1)
    private void gtnr$forgetCraftingMachines(CallbackInfo ci) {
        CraftingCPUCluster cpu = (CraftingCPUCluster) (Object) this;
        CraftingMachineMonitor.clear(cpu);
        CraftingDispatchDiagnostics.clear(cpu);
    }

    @Inject(method = "completeJob", at = @At("RETURN"), require = 1)
    private void gtnr$forgetCompletedCraftingMachines(CallbackInfo ci) {
        CraftingCPUCluster cpu = (CraftingCPUCluster) (Object) this;
        if (cpu.getLastCraftingLink() == null) {
            CraftingMachineMonitor.clear(cpu);
            CraftingDispatchDiagnostics.clear(cpu);
        }
    }

    @Unique
    private boolean gtnr$pushAndObserve(ICraftingMedium medium, ICraftingPatternDetails details,
        InventoryCrafting craftingInventory, Operation<Boolean> original, LocalRef<Dispatch> dispatchRef) {
        Dispatch dispatch = CraftingMachineMonitor.begin(medium);
        try (Attempt attempt = CraftingDispatchDiagnostics.begin(medium)) {
            boolean accepted = original.call(medium, details, craftingInventory);
            if (accepted) {
                dispatchRef.set(dispatch);
            } else {
                Reason reason = attempt == null ? null : attempt.reason();
                if (reason != null)
                    CraftingDispatchDiagnostics.recordRejection((CraftingCPUCluster) (Object) this, details, reason);
            }
            return accepted;
        } finally {
            CraftingMachineMonitor.end(dispatch);
        }
    }

    @Unique
    private static boolean gtnr$isCompatiblePair(ICraftingPatternDetails details, ICraftingMedium medium,
        boolean quantumCpu) {
        return (details instanceof DireCraftingPatternDetails && !details.isCraftable()
            && medium instanceof AssemblerMatrix)
            || (medium instanceof TileEntityOverloadedProvider provider && provider.supportsBatchCrafting(details))
            || (quantumCpu && medium instanceof SuperMTEHatchCraftingInputME
                && !details.isCraftable()
                && !details.isInputOnly()
                && !details.canSubstitute());
    }

    @Unique
    @SuppressWarnings({ "rawtypes", "unchecked" })
    private static Deque<SessionSegment<CraftingDiagnosticSessionId>> gtnr$sessionSegments(LinkedList<?> segments) {
        return (Deque) segments;
    }

}
