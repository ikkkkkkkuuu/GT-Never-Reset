package com.xyp.gtneverreset.common.me;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import net.minecraft.server.MinecraftServer;

import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityOverloadedProvider;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.BatchLimit;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;

import appeng.api.networking.crafting.CraftingItemList;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingMedium;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEStack;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import gregtech.common.tileentities.machines.MTEHatchCraftingInputME;

public final class CraftingDispatchDiagnostics {

    private static final int MAX_OUTPUTS = 128;
    private static final int MAX_AGE_TICKS = 20;
    private static final int BATCH_AGE_TICKS = 200;
    private static final Map<CraftingCPUCluster, Job> JOBS = new WeakHashMap<>();
    private static final ThreadLocal<Attempt> ATTEMPT = new ThreadLocal<>();

    private CraftingDispatchDiagnostics() {}

    @Nullable
    public static Attempt begin(ICraftingMedium medium) {
        if (!(medium instanceof TileEntityOverloadedProvider) && !(medium instanceof TileEntityPackagedProvider)
            && !isPatternInputAssembly(medium)) return null;
        Attempt attempt = new Attempt(medium, ATTEMPT.get());
        ATTEMPT.set(attempt);
        return attempt;
    }

    static boolean isPatternInputAssembly(ICraftingMedium medium) {
        return medium instanceof MTEHatchCraftingInputME || medium instanceof SuperMTEHatchCraftingInputME;
    }

    public static void report(ICraftingMedium medium, @Nullable Reason reason) {
        Attempt attempt = ATTEMPT.get();
        if (attempt != null && attempt.medium == medium) attempt.reason = reason;
    }

    public static boolean reject(ICraftingMedium medium, Reason reason) {
        report(medium, reason);
        return false;
    }

    public static void recordRejection(CraftingCPUCluster cpu, ICraftingPatternDetails details, Reason reason) {
        MinecraftServer server = MinecraftServer.getServer();
        Job job = jobFor(cpu);
        if (server == null || job == null) return;
        IAEStack<?>[] outputs = details.getCondensedAEOutputs();
        if (outputs == null) return;
        record(job.rejections, outputs, reason, server.getTickCounter());
    }

    public static void recordAcceptance(CraftingCPUCluster cpu, IAEStack<?>[] outputs, @Nullable BatchLimit limit) {
        Job job = limit == null ? JOBS.get(cpu) : jobFor(cpu);
        if (job == null) return;
        for (IAEStack<?> output : outputs) job.rejections.remove(output);
        if (limit == null) {
            for (IAEStack<?> output : outputs) job.limits.remove(output);
        } else {
            MinecraftServer server = MinecraftServer.getServer();
            if (server != null) record(job.limits, outputs, limit, server.getTickCounter());
        }
        if (job.empty()) clear(cpu);
    }

    @Nullable
    private static Job jobFor(CraftingCPUCluster cpu) {
        String id = jobId(cpu);
        if (id == null) return null;
        Job job = JOBS.get(cpu);
        if (job == null || !id.equals(job.id)) {
            job = new Job(id, new LinkedHashMap<>(16, 0.75f, true), new LinkedHashMap<>(16, 0.75f, true));
            JOBS.put(cpu, job);
        }
        return job;
    }

    private static <T> void record(LinkedHashMap<IAEStack<?>, Observation<T>> observations, IAEStack<?>[] outputs,
        T value, int tick) {
        var observation = new Observation<>(value, tick);
        for (IAEStack<?> output : outputs) {
            if (output == null || output.getStackSize() <= 0) continue;
            // Repeated single-craft handoffs for one output can occur thousands of times in the same tick.
            if (observations.replace(output, observation) != null) continue;
            if (observations.size() >= MAX_OUTPUTS) observations.remove(
                observations.keySet()
                    .iterator()
                    .next());
            observations.put(
                output.copy()
                    .setStackSize(1),
                observation);
        }
    }

    public static void returned(CraftingCPUCluster cpu, IAEStack<?> stack) {
        Job job = JOBS.get(cpu);
        if (job == null || !job.limits.containsKey(stack)) return;
        if (cpu.getStackAmount(stack, CraftingItemList.ACTIVE) <= 0) job.limits.remove(stack);
        if (job.empty()) clear(cpu);
    }

    public static void clear(CraftingCPUCluster cpu) {
        JOBS.remove(cpu);
    }

    @Nullable
    public static Reason find(CraftingCPUCluster cpu, IAEStack<?> stack) {
        Job job = JOBS.get(cpu);
        return job == null ? null : find(cpu, stack, job, job.rejections, CraftingItemList.PENDING, MAX_AGE_TICKS);
    }

    @Nullable
    public static BatchLimit findLimit(CraftingCPUCluster cpu, IAEStack<?> stack) {
        Job job = JOBS.get(cpu);
        return job == null ? null : find(cpu, stack, job, job.limits, CraftingItemList.ACTIVE, BATCH_AGE_TICKS);
    }

    @Nullable
    private static <T> T find(CraftingCPUCluster cpu, IAEStack<?> stack, Job job,
        Map<IAEStack<?>, Observation<T>> observations, CraftingItemList list, int maxAge) {
        Observation<T> observation = observations.get(stack);
        if (observation == null) return null;
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || !Objects.equals(job.id, jobId(cpu))) {
            clear(cpu);
            return null;
        }
        int age = server.getTickCounter() - observation.tick;
        if (age >= 0 && age <= maxAge && cpu.getStackAmount(stack, list) > 0) return observation.value;
        observations.remove(stack);
        if (job.empty()) clear(cpu);
        return null;
    }

    @Nullable
    private static String jobId(CraftingCPUCluster cpu) {
        ICraftingLink link = cpu.getLastCraftingLink();
        return link == null ? null : link.getCraftingID();
    }

    public enum Reason {
        PROVIDER_OFFLINE,
        NO_TARGETS,
        CRAFTING_LOCKED,
        NO_CORE,
        WORK_QUEUE_FULL,
        RETRY_COOLDOWN,
        PATTERN_UNAVAILABLE,
        UNSUPPORTED_BATCH,
        NO_READY_TARGET,
        TARGET_REJECTED,
        PROVIDER_DISABLED,
        UNSUPPORTED_INPUT,
        PATTERN_SLOT_OCCUPIED,
        INPUT_BUFFER_REJECTED
    }

    public static final class Attempt implements AutoCloseable {

        private final ICraftingMedium medium;
        private final Attempt previous;
        private Reason reason;

        private Attempt(ICraftingMedium medium, @Nullable Attempt previous) {
            this.medium = medium;
            this.previous = previous;
        }

        @Nullable
        public Reason reason() {
            return reason;
        }

        @Override
        public void close() {
            if (previous == null) ATTEMPT.remove();
            else ATTEMPT.set(previous);
        }
    }

    private record Job(String id, LinkedHashMap<IAEStack<?>, Observation<Reason>> rejections,
        LinkedHashMap<IAEStack<?>, Observation<BatchLimit>> limits) {

        boolean empty() {
            return rejections.isEmpty() && limits.isEmpty();
        }
    }

    private record Observation<T> (T value, int tick) {}
}
