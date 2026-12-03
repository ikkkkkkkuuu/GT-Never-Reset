package com.xyp.gtneverreset.common.projector;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.WorldServer;

import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.packet.ProjectorBuildActionPacket.Action;
import com.xyp.gtneverreset.common.projector.ProjectorBuildLedger.BlockState;
import com.xyp.gtneverreset.config.ProjectorConfig;
import com.xyp.gtneverreset.config.ToolsConfig;
import com.xyp.gtnrlib.animation.StructureDeploymentStyle;

import appeng.api.config.SecurityPermissions;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongBidirectionalIterator;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

public final class ProjectorBuildActions {

    static final ProjectorBuildActions INSTANCE = new ProjectorBuildActions();
    private static final int REQUEST_COOLDOWN_TICKS = 40;
    private static final int SIMULATION_ROUND_CELLS = 256;
    private final Deque<Removal> queue = new ArrayDeque<>();
    private final Map<UUID, Removal> jobs = new HashMap<>();
    private final Map<UUID, Integer> lastRequests = new HashMap<>();

    private ProjectorBuildActions() {}

    public static void request(EntityPlayerMP player, int location, Action action, boolean batch) {
        if (!ToolsConfig.enableMultiblockProjector) return;
        if (action == Action.CANCEL) {
            INSTANCE.cancel(player);
            return;
        }
        if (!ProjectorConfig.buildEnabled || !player.capabilities.allowEdit) return;
        if (INSTANCE.busy(player) || ProjectorBuilder.isBuilding(player)) {
            player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.build.busy"));
            return;
        }
        ItemStack stack = ProjectorServer.projectorAt(player, location);
        if (stack == null) return;
        ProjectorPlan plan = ProjectorPlan.read(stack);
        if (!plan.isPlaced() || plan.dimension != player.dimension
            || !ProjectorMachines.isSupported(plan.machine)
            || !ProjectorMachines.validFacings(plan.machine)
                .test(plan.facing))
            return;
        UUID owner = player.getUniqueID();
        int tick = player.mcServer.getTickCounter();
        INSTANCE.lastRequests.values()
            .removeIf(previous -> tick - previous >= REQUEST_COOLDOWN_TICKS);
        if (INSTANCE.lastRequests.putIfAbsent(owner, tick) != null) return;
        ProjectorBuildLedger.Build build = action == Action.UNDO ? ProjectorBuildLedger.latest(player, plan) : null;
        if (action == Action.UNDO && build == null) {
            // #tr gtneverreset.projector.removal.no_undo
            // # There is no recent build to undo at this projection.
            // # zh_CN 此投影位置没有可撤销的搭建记录。
            player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.removal.no_undo"));
            return;
        }
        Removal job = new Removal(player, location, stack, plan, batch, build);
        INSTANCE.jobs.put(owner, job);
        INSTANCE.queue.addLast(job);
    }

    boolean busy(EntityPlayerMP player) {
        return jobs.containsKey(player.getUniqueID());
    }

    boolean hasJobs() {
        return !queue.isEmpty();
    }

    void tick(long deadline) {
        for (int remaining = queue.size(); remaining > 0 && System.nanoTime() < deadline; remaining--) {
            Removal job = queue.removeFirst();
            long now = System.nanoTime();
            long share = Math.max(1, (deadline - now) / remaining);
            boolean done = true;
            try {
                done = job.step(now + share);
            } catch (RuntimeException error) {
                GTNeverReset.LOG.warn("projector removal failed for {}", job.player.getUniqueID(), error);
                job.report();
            }
            if (done) {
                jobs.remove(job.player.getUniqueID());
                job.finish();
            } else queue.addLast(job);
        }
    }

    void clear() {
        for (Removal job : jobs.values()) job.finish();
        jobs.clear();
        queue.clear();
        lastRequests.clear();
    }

    private void cancel(EntityPlayerMP player) {
        Removal job = jobs.remove(player.getUniqueID());
        if (job == null) {
            if (ProjectorBuilder.cancel(player)) return;
            // #tr gtneverreset.projector.removal.no_task
            // # No projector construction task is running.
            // # zh_CN 当前没有进行中的投影施工任务。
            player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.removal.no_task"));
            return;
        }
        queue.remove(job);
        job.finish();
        // #tr gtneverreset.projector.removal.cancelled
        // # Projector construction task cancelled.
        // # zh_CN 投影施工任务已取消。
        player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.removal.cancelled"));
    }

    private static final class Removal {

        private final EntityPlayerMP player;
        private final WorldServer world;
        private final ProjectorPlan plan;
        private final ItemStack projector;
        private final int location;
        private final boolean creative, batch;
        private final ProjectorBuildLedger.Build build;
        private final List<ProjectorBuildLedger.Build> siteHistory;
        private final ProjectorBuildSite.Cell cell = new ProjectorBuildSite.Cell();
        private final LongArrayList[] layers;
        private final Long2ObjectOpenHashMap<BlockState> projectedTargets;
        private final ObjectOpenHashSet<BlockState> targetStates;
        private final LongArrayList fluidTargets = new LongArrayList();
        private final LongArrayList targets = new LongArrayList();
        private LongBidirectionalIterator history;
        private LongOpenHashSet ordered;
        private ProjectorSimulation simulation;
        private ProjectorBuildSite site;
        private ProjectorSiteChunks chunks;
        private ProjectorRemovalAnimation animation;
        private boolean[] formedCopies;
        private LongIterator captured;
        private long capturedController;
        private int copy, scanning, historyIndex, layer, remainingInLayer = -1, targetIndex, removed, skipped;
        private boolean chunksLoaded, ready, pauseReported, overflow, completed, reportedUnreadable;

        private Removal(EntityPlayerMP player, int location, ItemStack projector, ProjectorPlan plan, boolean batch,
            ProjectorBuildLedger.Build build) {
            this.player = player;
            this.location = location;
            this.projector = projector;
            this.plan = plan;
            this.batch = batch;
            this.build = build;
            this.world = (WorldServer) player.worldObj;
            this.creative = player.capabilities.isCreativeMode;
            if (build == null) {
                simulation = new ProjectorSimulation(
                    batch ? plan.batchSettings() : plan.settings(),
                    SIMULATION_ROUND_CELLS);
                layers = new LongArrayList[world.getHeight() + 2];
                projectedTargets = new Long2ObjectOpenHashMap<>();
                targetStates = new ObjectOpenHashSet<>();
                layer = layers.length - 1;
                siteHistory = ProjectorBuildLedger.recent(player, plan);
                if (!siteHistory.isEmpty()) ordered = new LongOpenHashSet();
            } else {
                history = build.newestFirst();
                siteHistory = List.of();
                layers = null;
                projectedTargets = null;
                targetStates = null;
            }
        }

        private boolean step(long deadline) {
            if (player.isDead || player.worldObj != world || !player.playerNetServerHandler.netManager.isChannelOpen())
                return true;
            if (!ProjectorConfig.buildEnabled || !player.capabilities.allowEdit
                || player.capabilities.isCreativeMode != creative
                || ProjectorServer.projectorAt(player, location) != projector) return report();

            if (!ready) {
                if (build == null) {
                    if (!prepareSite(deadline)) return false;
                    if (!ready) return true;
                } else {
                    if (!prepareUndo(deadline)) return false;
                    ready = true;
                }
                beginAnimation();
            }
            if (animation != null && !animation.ready()) return false;

            Collection<ProjectorWirelessAccess.Link> networks = null;
            while (System.nanoTime() < deadline) {
                if (ProjectorRemovedItems.pending(player)) {
                    if (networks == null) networks = ProjectorWirelessAccess.find(player, SecurityPermissions.INJECT)
                        .values();
                    if (ProjectorRemovedItems.deliver(player, networks)) {
                        if (animation != null) {
                            animation.finish(true);
                            animation = null;
                        }
                        if (!pauseReported) {
                            // #tr gtneverreset.projector.removal.paused
                            // # Removal is paused until there is room for the recovered blocks.
                            // # zh_CN 回收空间不足，腾出空间后将继续拆除。
                            player
                                .addChatMessage(new ChatComponentTranslation("gtneverreset.projector.removal.paused"));
                            pauseReported = true;
                        }
                        return false;
                    }
                }
                pauseReported = false;
                if (build == null ? !nextProjected() : !nextRecorded()) {
                    completed = true;
                    return report();
                }
            }
            return false;
        }

        private boolean prepareSite(long deadline) {
            if (simulation != null) {
                if (!simulation.step(Math.max(1, deadline - System.nanoTime()))) return false;
                ProjectorStructure shape = simulation.result();
                simulation = null;
                if (shape == null || shape.isEmpty() || !shape.failure.isEmpty() || !shape.limit.isEmpty())
                    return report();
                site = new ProjectorBuildSite(plan, shape, batch);
            }
            if (!site.advance(deadline)) return false;
            int range = ProjectorConfig.buildRange;
            if (!site.valid() || range > 0 && site.distanceSq(player) > (double) range * range) return report();
            if (chunks == null) {
                chunks = new ProjectorSiteChunks(world, site.bounds());
                formedCopies = new boolean[site.copies()];
            }
            if (!chunksLoaded) {
                chunksLoaded = chunks.step(deadline);
                if (!chunksLoaded) return false;
            }
            if (!collectFormed(deadline)) return false;
            while (scanning < site.size() && System.nanoTime() < deadline && !overflow) {
                int index = scanning++;
                if (!formedCopies[site.copyOf(index)] && site.select(index, cell) && site.holdsStructure(world, cell))
                    addProjectedTarget(CoordinatePacker.pack(cell.x, cell.y, cell.z), false, cell.controller);
            }
            if (overflow) return report();
            ready = scanning >= site.size() && prepareProjectedOrder(deadline);
            return ready;
        }

        private boolean collectFormed(long deadline) {
            while (System.nanoTime() < deadline && !overflow) {
                if (captured != null && captured.hasNext()) {
                    long position = captured.nextLong();
                    addProjectedTarget(position, true, position == capturedController);
                    continue;
                }
                if (copy == formedCopies.length) return true;
                captured = null;
                var placement = site.placement(copy);
                int x = plan.x + placement.x(), y = plan.y + placement.y(), z = plan.z + placement.z();
                var blocks = ProjectorStructureCapture.formedBlocks(world, x, y, z, plan.machine);
                if (blocks != null) {
                    formedCopies[copy] = true;
                    captured = blocks.iterator();
                    capturedController = CoordinatePacker.pack(x, y, z);
                    if (blocks.isEmpty() && !reportedUnreadable) {
                        reportedUnreadable = true;
                        // #tr gtneverreset.projector.removal.unreadable
                        // # A machine's structure could not be read and was left intact.
                        // # zh_CN 无法读取一台机器的实际结构，已保留该机器。
                        player
                            .addChatMessage(new ChatComponentTranslation("gtneverreset.projector.removal.unreadable"));
                    }
                }
                copy++;
            }
            return overflow || copy == formedCopies.length && (captured == null || !captured.hasNext());
        }

        private void addProjectedTarget(long position, boolean formed, boolean controller) {
            if (projectedTargets.containsKey(position)) return;
            int x = CoordinatePacker.unpackX(position), y = CoordinatePacker.unpackY(position),
                z = CoordinatePacker.unpackZ(position);
            if (!ProjectorBuildSite.loaded(world, x, y, z)
                || formed && outsideProjection(x, y, z) && !withinRange(x, y, z)) {
                skipped++;
                return;
            }
            BlockState state = BlockState.capture(world, x, y, z, null, false);
            if (!canRemove(state, x, y, z)) {
                skipped++;
                return;
            }
            if (projectedTargets.size() >= ProjectorBuildSite.MAX_CELLS) {
                overflow = true;
                return;
            }
            projectedTargets.put(position, targetStates.addOrGet(state));
            int targetLayer = ProjectorFluids.fluidOf(state.block()) != null ? layers.length - 1
                : controller ? layers.length - 2 : y;
            if (layers[targetLayer] == null) layers[targetLayer] = new LongArrayList();
            layers[targetLayer].add(position);
        }

        private boolean prepareProjectedOrder(long deadline) {
            int targetCount = projectedTargets.size();
            while (fluidTargets.size() + targets.size() < targetCount && historyIndex < siteHistory.size()
                && System.nanoTime() < deadline) {
                var record = siteHistory.get(historyIndex);
                if (history == null) history = record.newestFirst();
                if (!history.hasPrevious()) {
                    history = null;
                    historyIndex++;
                    continue;
                }
                long position = history.previousLong();
                BlockState target = projectedTargets.get(position);
                if (target != null && target.sameBlock(record.stateAt(position)) && ordered.add(position)) {
                    if (ProjectorFluids.fluidOf(target.block()) != null) fluidTargets.add(position);
                    else targets.add(position);
                }
            }
            if (fluidTargets.size() + targets.size() == targetCount) {
                Arrays.fill(layers, null);
                ordered = null;
                history = null;
                return true;
            }
            if (historyIndex < siteHistory.size()) return false;

            while (layer >= 0 && System.nanoTime() < deadline) {
                LongArrayList cells = layers[layer];
                if (cells == null || remainingInLayer == 0) {
                    layers[layer--] = null;
                    remainingInLayer = -1;
                    continue;
                }
                if (remainingInLayer < 0) {
                    // Liquids follow controllers during placement. Each group uses world Y/Z/X order.
                    cells.sort(Removal::comparePlacement);
                    remainingInLayer = cells.size();
                }
                long position = cells.getLong(--remainingInLayer);
                if (ordered == null || !ordered.contains(position)) {
                    if (layer == layers.length - 1) fluidTargets.add(position);
                    else targets.add(position);
                }
            }
            if (layer >= 0) return false;
            ordered = null;
            return true;
        }

        private static int comparePlacement(long first, long second) {
            int height = Integer.compare(CoordinatePacker.unpackY(first), CoordinatePacker.unpackY(second));
            if (height != 0) return height;
            int depth = Integer.compare(CoordinatePacker.unpackZ(first), CoordinatePacker.unpackZ(second));
            return depth != 0 ? depth
                : Integer.compare(CoordinatePacker.unpackX(first), CoordinatePacker.unpackX(second));
        }

        private boolean prepareUndo(long deadline) {
            while (history.hasPrevious() && System.nanoTime() < deadline) {
                long position = history.previousLong();
                int x = CoordinatePacker.unpackX(position), y = CoordinatePacker.unpackY(position),
                    z = CoordinatePacker.unpackZ(position);
                if (!reachableForUndo(x, y, z)) {
                    skipped++;
                    continue;
                }
                BlockState state = build.stateAt(position);
                if (!state.matches(world, x, y, z)) {
                    skipped++;
                    history.remove();
                    build.changed();
                } else if (canRemove(state, x, y, z)) {
                    targets.add(position);
                } else {
                    skipped++;
                }
            }
            return !history.hasPrevious();
        }

        private void beginAnimation() {
            int fluidCount = fluidTargets.size();
            int count = fluidCount + targets.size();
            if (plan.buildStyle == StructureDeploymentStyle.NONE || count == 0
                || count > ProjectorRemovalAnimation.MAX_POSITIONS) return;
            long[] positions = new long[count];
            fluidTargets.getElements(0, positions, 0, fluidCount);
            targets.getElements(0, positions, fluidCount, targets.size());
            animation = ProjectorRemovalAnimation.start(player, positions);
        }

        private boolean nextProjected() {
            int fluidCount = fluidTargets.size();
            if (targetIndex >= fluidCount + targets.size()) return false;
            int index = targetIndex++;
            long position = index < fluidCount ? fluidTargets.getLong(index) : targets.getLong(index - fluidCount);
            int x = CoordinatePacker.unpackX(position), y = CoordinatePacker.unpackY(position),
                z = CoordinatePacker.unpackZ(position);
            BlockState state = projectedTargets.get(position);
            if (!ProjectorBuildSite.loaded(world, x, y, z) || outsideProjection(x, y, z) && !withinRange(x, y, z)
                || !state.matches(world, x, y, z)) {
                skipped++;
                return true;
            }
            Block block = state.block();
            boolean fluid = ProjectorFluids.fluidOf(block) != null;
            Item item = fluid ? null : Item.getItemFromBlock(block);
            ItemStack drop = item == null ? null
                : new ItemStack(item, 1, ProjectorStructure.damageOf(world, block, state.meta(), x, y, z));
            if (remove(x, y, z, drop, fluid && wasPaid(position, state))) {
                for (var record : siteHistory) record.remove(position);
            }
            return true;
        }

        private boolean nextRecorded() {
            if (targetIndex >= targets.size()) return false;
            long position = targets.getLong(targetIndex++);
            int x = CoordinatePacker.unpackX(position), y = CoordinatePacker.unpackY(position),
                z = CoordinatePacker.unpackZ(position);
            if (!reachableForUndo(x, y, z)) {
                skipped++;
                return true;
            }
            ProjectorBuildLedger.BlockState state = build.stateAt(position);
            if (!state.matches(world, x, y, z)) {
                skipped++;
                build.remove(position);
                return true;
            }
            if (remove(x, y, z, state.expectedDrop(), state.paidFluid())) build.remove(position);
            return true;
        }

        private boolean wasPaid(long position, BlockState target) {
            for (var record : siteHistory) {
                BlockState recorded = record.stateAt(position);
                if (recorded != null) return recorded.paidFluid() && target.sameBlock(recorded);
            }
            return false;
        }

        private boolean reachableForUndo(int x, int y, int z) {
            return ProjectorBuildSite.loaded(world, x, y, z) && withinRange(x, y, z);
        }

        private boolean outsideProjection(int x, int y, int z) {
            int[] bounds = site.bounds();
            return x < bounds[0] || y < bounds[1] || z < bounds[2] || x > bounds[3] || y > bounds[4] || z > bounds[5];
        }

        private boolean withinRange(int x, int y, int z) {
            int range = ProjectorConfig.buildRange;
            return range == 0 || player.getDistanceSq(x + .5, y + .5, z + .5) <= (double) range * range;
        }

        private boolean canRemove(BlockState state, int x, int y, int z) {
            return ProjectorBlockRemoval.canRemoveProjected(world, state.block(), x, y, z)
                && ProjectorBlockRemoval.canEdit(player, x, y, z, player.getCurrentEquippedItem());
        }

        private boolean remove(int x, int y, int z, ItemStack drop, boolean paidFluid) {
            var fluid = paidFluid && !creative ? ProjectorBlockRemoval.sourceFluid(world, x, y, z) : null;
            if (ProjectorBlockRemoval
                .removeProjected(player, x, y, z, drop, stack -> ProjectorRemovedItems.save(player, stack))
                != ProjectorBlockRemoval.Result.REMOVED) {
                skipped++;
                return false;
            }
            if (fluid != null) ProjectorRemovedItems.save(player, fluid);
            removed++;
            return true;
        }

        private boolean report() {
            // #tr gtneverreset.projector.removal.done
            // # Projector removal finished. Removed %s blocks and skipped %s.
            // # zh_CN 投影拆除结束，已拆除 %s 个方块，跳过 %s 个。
            player
                .addChatMessage(new ChatComponentTranslation("gtneverreset.projector.removal.done", removed, skipped));
            return true;
        }

        private void finish() {
            if (animation != null) animation.finish(!completed || removed == 0);
            if (chunks != null) chunks.close();
            if (build != null) build.finishUndo();
            for (var record : siteHistory) record.finishUndo();
        }
    }
}
