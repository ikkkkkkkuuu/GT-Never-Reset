package com.xyp.gtneverreset.common.crafting.batch;

import java.util.function.LongConsumer;
import java.util.function.LongSupplier;

import javax.annotation.Nullable;

import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.BatchLimit;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.BatchPlan;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.CommitResult;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.LimitingFactor;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.MediumStrategy;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.SessionConsumption;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.me.diagnostics.CraftingDiagnosticSessionId;

public final class BatchDispatchState {

    private final ICraftingPatternDetails details;
    private final LongSupplier taskValue;
    private final LongConsumer updateTask;
    private final MediumStrategy mediumStrategy;
    private BatchPlan plan;
    private long plannedTaskValue;
    private LimitingFactor factor = LimitingFactor.Medium;
    private boolean rejected;
    private boolean committed;
    private SessionConsumption<CraftingDiagnosticSessionId> sessionConsumption;

    public BatchDispatchState(ICraftingPatternDetails details, LongSupplier taskValue, LongConsumer updateTask,
        MediumStrategy mediumStrategy) {
        this.details = details;
        this.taskValue = taskValue;
        this.updateTask = updateTask;
        this.mediumStrategy = mediumStrategy;
    }

    public boolean hasTask() {
        return taskValue != null;
    }

    public long taskValue() {
        return taskValue.getAsLong();
    }

    public ICraftingPatternDetails details() {
        return details;
    }

    public MediumStrategy mediumStrategy() {
        return mediumStrategy;
    }

    public BatchPlan plan() {
        return plan;
    }

    public void resetForPlan(BatchPlan plan, long physicalLimit, long requestedCrafts) {
        this.plan = plan;
        plannedTaskValue = taskValue();
        factor = plan.getLimitingFactor();
        if (requestedCrafts < plannedTaskValue
            && (factor == LimitingFactor.Task || factor == LimitingFactor.Requested)) {
            factor = requestedCrafts < physicalLimit ? LimitingFactor.Operations : LimitingFactor.PhysicalInput;
        }
        rejected = false;
        committed = false;
        sessionConsumption = null;
    }

    public boolean isPlannedBatch() {
        return plan != null && plan.isBatched();
    }

    public void reject() {
        rejected = true;
    }

    public boolean isRejected() {
        return rejected;
    }

    public int complete(CommitResult result) {
        updateTask.accept(result.getTaskValueBeforeNativeDecrement());
        committed = true;
        return result.getRemainingOperationsBeforeNativeDecrement();
    }

    public boolean isCommitted() {
        return committed;
    }

    /** Called after a successful handoff, before AE decrements its single native operation. */
    @Nullable
    public BatchLimit acceptedLimit() {
        if (!hasTask() || rejected
            || isPlannedBatch() && !committed
            || factor == LimitingFactor.Requested
            || factor == LimitingFactor.Task) return null;
        // AE can reuse a single-craft input expansion for several consecutive native handoffs.
        long requested = committed ? plannedTaskValue : taskValue();
        long crafts = committed ? plan.getCrafts() : 1;
        return requested > crafts ? new BatchLimit(crafts, requested, factor) : null;
    }

    public void recordSessions(SessionConsumption<CraftingDiagnosticSessionId> sessions) {
        sessionConsumption = sessions;
    }

    public SessionConsumption<CraftingDiagnosticSessionId> sessions() {
        return sessionConsumption;
    }
}
