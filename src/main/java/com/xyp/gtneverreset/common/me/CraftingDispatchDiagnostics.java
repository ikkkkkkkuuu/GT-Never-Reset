package com.xyp.gtneverreset.common.me;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import net.minecraft.server.MinecraftServer;

import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityOverloadedProvider;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider;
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
        String id = jobId(cpu);
        if (server == null || id == null) return;
        Job job = JOBS.get(cpu);
        if (job == null || !id.equals(job.id)) {
            job = new Job(id, new LinkedHashMap<>());
            JOBS.put(cpu, job);
        }
        IAEStack<?>[] outputs = details.getCondensedAEOutputs();
        if (outputs == null) return;
        Observation observation = new Observation(reason, server.getTickCounter());
        for (IAEStack<?> output : outputs) {
            if (output == null || output.getStackSize() <= 0) continue;
            job.outputs.remove(output);
            if (job.outputs.size() >= MAX_OUTPUTS) job.outputs.remove(
                job.outputs.keySet()
                    .iterator()
                    .next());
            job.outputs.put(
                output.copy()
                    .setStackSize(1),
                observation);
        }
    }

    public static void recordAcceptance(CraftingCPUCluster cpu, IAEStack<?>[] outputs) {
        Job job = JOBS.get(cpu);
        if (job == null) return;
        for (IAEStack<?> output : outputs) job.outputs.remove(output);
        if (job.outputs.isEmpty()) clear(cpu);
    }

    public static void clear(CraftingCPUCluster cpu) {
        JOBS.remove(cpu);
    }

    @Nullable
    public static Reason find(CraftingCPUCluster cpu, IAEStack<?> stack) {
        Job job = JOBS.get(cpu);
        MinecraftServer server = MinecraftServer.getServer();
        if (job == null || server == null || !Objects.equals(job.id, jobId(cpu))) return null;
        Observation observation = job.outputs.get(stack);
        if (observation == null) return null;
        int age = server.getTickCounter() - observation.tick;
        if (age >= 0 && age <= MAX_AGE_TICKS && cpu.getStackAmount(stack, CraftingItemList.PENDING) > 0)
            return observation.reason;
        job.outputs.remove(stack);
        if (job.outputs.isEmpty()) clear(cpu);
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

    private record Job(String id, LinkedHashMap<IAEStack<?>, Observation> outputs) {}

    private record Observation(Reason reason, int tick) {}
}
