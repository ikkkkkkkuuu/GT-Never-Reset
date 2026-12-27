package com.xyp.gtneverreset.common.projector;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Deque;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.WorldServer;

import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.packet.ProjectorBuildActionPacket.Action;
import com.xyp.gtneverreset.common.projector.ProjectorBuildLedger.BlockState;
import com.xyp.gtneverreset.compat.forestry.AlvearySafety;
import com.xyp.gtneverreset.compat.thaumcraft.InfusionAltarSafety;
import com.xyp.gtneverreset.config.ProjectorConfig;
import com.xyp.gtneverreset.config.ToolsConfig;
import com.xyp.gtnrlib.animation.StructureDeploymentStyle;
import com.xyp.gtnrlib.mod.ModList;

import appeng.api.config.SecurityPermissions;
import gregtech.GTMod;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongBidirectionalIterator;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

public final class ProjectorBuildActions {

    static final ProjectorBuildActions INSTANCE = new ProjectorBuildActions();
    private static final int REQUEST_COOLDOWN_TICKS = 40;
    private static final int SIMULATION_ROUND_CELLS = 256;
    private final Deque<Removal> queue = new ArrayDeque<>();
    private final Map<UUID, Removal> jobs = new HashMap<>();
    private final Map<UUID, Integer> lastRequests = new HashMap<>();
    private final Map<MTEMultiBlockBase, Integer> formationHolds = new IdentityHashMap<>();

    private ProjectorBuildActions() {}

    public static void request(EntityPlayerMP player, int location, Action action, boolean batch) {
        if (!ToolsConfig.enableMultiblockProjector) return;
        if (action == Action.CANCEL) {
            INSTANCE.cancel(player);
            return;
        }
        if (!ProjectorConfig.buildEnabled || !player.capabilities.allowEdit) return;
        if (INSTANCE.busy(player) || ProjectorBuilder.isBuilding(player)
            || ProjectorMaterialCrafting.awaitingBuild(player)) {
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
        if (action == Action.SUPPLY) {
            if (plan.state == ProjectorPlan.State.LOCKED && plan.batchProjection == batch
                && !player.capabilities.isCreativeMode) ProjectorMaterialCrafting.request(player, plan, location);
            return;
        }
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

    public static boolean isFormationHeld(MTEMultiBlockBase machine) {
        return INSTANCE.formationHolds.containsKey(machine);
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
            if (ProjectorBuilder.cancel(player) || ProjectorMaterialCrafting.cancel(player)) return;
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
        private final LongArrayList targets = new LongArrayList();
        private final ProjectorPlacementUpdates.MachineChanges changed = new ProjectorPlacementUpdates.MachineChanges();
        private final Long2ObjectOpenHashMap<LongSet> hidden = new Long2ObjectOpenHashMap<>();
        private final LongOpenHashSet virtual = new LongOpenHashSet();
        private final LongArrayList restored = new LongArrayList();
        private LongBidirectionalIterator historyControllers;
        private boolean unsafeLiquid;
        private final Set<MTEMultiBlockBase> controllers = Collections.newSetFromMap(new IdentityHashMap<>());
        private final List<MTEMultiBlockBase> heldControllers = new ArrayList<>();
        private final LongBidirectionalIterator history;
        private final InfusionAltarSafety altar;
        private final AlvearySafety alveary;
        private ProjectorSimulation simulation;
        private ProjectorBuildSite site;
        private ProjectorSiteChunks chunks;
        private ProjectorRemovalAnimation animation;
        private boolean[] formedCopies;
        private LongIterator captured;
        private int copy, scanning, layer, remainingInLayer = -1, targetIndex, removed, skipped;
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
            altar = ProjectorMachines.isInfusion(plan.machine) ? new InfusionAltarSafety() : null;
            alveary = ProjectorMachines.isAlveary(plan.machine) ? new AlvearySafety() : null;
            layers = new LongArrayList[ProjectorPlacementOrder.values().length * world.getHeight()];
            layer = layers.length - 1;
            if (build == null) {
                simulation = new ProjectorSimulation(
                    batch ? plan.batchSettings() : plan.settings(),
                    SIMULATION_ROUND_CELLS);
                projectedTargets = new Long2ObjectOpenHashMap<>();
                targetStates = new ObjectOpenHashSet<>();
                siteHistory = ProjectorBuildLedger.recent(player, plan);
                history = null;
            } else {
                history = build.newestFirst();
                historyControllers = build.newestFirst();
                if (altar != null) altar.watch(plan.x, plan.y, plan.z);
                if (alveary != null) alveary.watch(plan.x, plan.y, plan.z);
                siteHistory = List.of();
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

            boolean preparing = !ready;
            if (preparing) {
                if (build == null) {
                    if (!prepareSite(deadline)) return false;
                    if (!ready) return true;
                } else {
                    if (!prepareUndo(deadline)) return false;
                    ready = true;
                }
            }
            if (altar != null && !altar.canWork(player)) return report();
            if (alveary != null && !alveary.canWork(player)) return report();
            if (preparing) beginAnimation();
            if (unsafeLiquid) return preserveWalls();
            int allowed = animation == null ? targets.size() : animation.allowedTargetCount(targetIndex);
            Collection<ProjectorWirelessAccess.Link> networks = null;
            int initial = removed;
            var updateManager = GTMod.proxy.getRunnableUpdateManager();
            boolean machineUpdates = updateManager.isCurrentThreadEnabled();
            updateManager.setCurrentThreadEnabled(false);
            ProjectorLighting.begin(world);
            try {
                while (System.nanoTime() < deadline) {
                    if (ProjectorRemovedItems.pending(player)) {
                        if (networks == null) networks = ProjectorWirelessAccess
                            .find(player, ProjectorWirelessAccess.binding(projector), SecurityPermissions.INJECT)
                            .values();
                        if (ProjectorRemovedItems.deliver(player, networks)) return pause();
                    }
                    pauseReported = false;
                    if (targetIndex >= targets.size() && restored.isEmpty()) {
                        if (!changed.dispatch(world, deadline)) return false;
                        completed = true;
                        return report();
                    }
                    if (ProjectorConfig.removalLimit > 0 && removed - initial >= ProjectorConfig.removalLimit) break;
                    if (targetIndex >= allowed && restored.isEmpty()) break;
                    long position = restored.isEmpty() ? targets.getLong(targetIndex++)
                        : restored.removeLong(restored.size() - 1);
                    BlockState expected = build == null ? projectedTargets.get(position) : build.stateAt(position);
                    int before = removed;
                    if (build == null) dismantle(position);
                    else undo(position);
                    if (removed == before && ProjectorFluids.fluidOf(expected.block()) != null) return preserveWalls();
                }
                return false;
            } finally {
                updateManager.setCurrentThreadEnabled(machineUpdates);
                ProjectorLighting.end();
                if (animation != null) animation.progress(targetIndex);
            }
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
                chunks = new ProjectorSiteChunks(world, site);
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
                    addProjectedTarget(CoordinatePacker.pack(cell.x, cell.y, cell.z), false);
            }
            if (overflow) return report();
            ready = scanning >= site.size() && prepareOrder(deadline);
            return ready;
        }

        private boolean collectFormed(long deadline) {
            while (System.nanoTime() < deadline && !overflow) {
                if (captured != null && captured.hasNext()) {
                    long position = captured.nextLong();
                    addProjectedTarget(position, true);
                    continue;
                }
                if (copy == formedCopies.length) return true;
                captured = null;
                var placement = site.placement(copy);
                int x = plan.x + placement.x(), y = plan.y + placement.y(), z = plan.z + placement.z();
                if (altar != null) altar.watch(x, y, z);
                if (alveary != null) alveary.watch(x, y, z);
                var dormant = new LongOpenHashSet();
                var blocks = ProjectorStructureCapture.formedBlocks(world, x, y, z, plan.machine, dormant);
                if (blocks != null) {
                    if (!dormant.isEmpty()) {
                        var facing = ProjectorMachines.directionOf(world.getTileEntity(x, y, z));
                        dormant.removeIf((long position) -> !site.projectedSolid(facing, x, y, z, position));
                        if (!dormant.isEmpty()) hidden.put(CoordinatePacker.pack(x, y, z), dormant);
                    }
                    formedCopies[copy] = true;
                    captured = blocks.iterator();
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

        private void addProjectedTarget(long position, boolean formed) {
            if (projectedTargets.containsKey(position)) return;
            int x = CoordinatePacker.unpackX(position), y = CoordinatePacker.unpackY(position),
                z = CoordinatePacker.unpackZ(position);
            if (!ProjectorBuildSite.loaded(world, x, y, z)
                || formed && outsideProjection(x, y, z) && !withinRange(x, y, z)) {
                skipped++;
                return;
            }
            BlockState state = BlockState.capture(world, x, y, z, null);
            if (!canRemove(state, x, y, z)) {
                if (ProjectorFluids.fluidOf(state.block()) != null) unsafeLiquid = true;
                skipped++;
                return;
            }
            if (projectedTargets.size() >= ProjectorConfig.maxBuildCells) {
                overflow = true;
                return;
            }
            projectedTargets.put(position, targetStates.addOrGet(state));
            addTarget(position, state, x, y, z);
        }

        private void addTarget(long position, BlockState state, int x, int y, int z) {
            // A rendering controller can put its shell back. Take it before the casing, after draining.
            int category = ProjectorPlacementOrder.of(state.block(), hidden.containsKey(position))
                .ordinal();
            int targetLayer = category * world.getHeight() + y;
            if (layers[targetLayer] == null) layers[targetLayer] = new LongArrayList();
            layers[targetLayer].add(position);
            if (state.machine() > 0 && world.getTileEntity(x, y, z) instanceof IGregTechTileEntity tile
                && tile.getMetaTileEntity() instanceof MTEMultiBlockBase machine) controllers.add(machine);
        }

        private boolean prepareOrder(long deadline) {
            while (layer >= 0 && System.nanoTime() < deadline) {
                LongArrayList cells = layers[layer];
                if (cells == null || remainingInLayer == 0) {
                    layers[layer--] = null;
                    remainingInLayer = -1;
                    continue;
                }
                if (remainingInLayer < 0) {
                    cells.sort(Removal::comparePlacement);
                    remainingInLayer = cells.size();
                }
                targets.add(cells.getLong(--remainingInLayer));
            }
            return layer < 0;
        }

        private static int comparePlacement(long first, long second) {
            int height = Integer.compare(CoordinatePacker.unpackY(first), CoordinatePacker.unpackY(second));
            if (height != 0) return height;
            int depth = Integer.compare(CoordinatePacker.unpackZ(first), CoordinatePacker.unpackZ(second));
            return depth != 0 ? depth
                : Integer.compare(CoordinatePacker.unpackX(first), CoordinatePacker.unpackX(second));
        }

        private boolean prepareUndo(long deadline) {
            while (historyControllers.hasPrevious()) {
                if (System.nanoTime() >= deadline) return false;
                long origin = historyControllers.previousLong();
                BlockState state = build.stateAt(origin);
                if (altar != null) altar.watchRecorded(origin, state.block(), state.meta());
                if (alveary != null) alveary.watchRecorded(origin, state.block());
                if (state.machine() != plan.machine) continue;
                int x = CoordinatePacker.unpackX(origin), y = CoordinatePacker.unpackY(origin),
                    z = CoordinatePacker.unpackZ(origin);
                if (!reachableForUndo(x, y, z)) continue;
                LongSet dormant = ProjectorStructureCapture.inactive(world, x, y, z, plan.machine);
                if (!dormant.isEmpty()) {
                    dormant.removeIf((long position) -> build.stateAt(position) == null);
                    if (dormant.isEmpty()) continue;
                    hidden.put(origin, dormant);
                    virtual.addAll(dormant);
                }
            }
            while (history.hasPrevious() && System.nanoTime() < deadline) {
                long position = history.previousLong();
                if (virtual.contains(position)) continue;
                int x = CoordinatePacker.unpackX(position), y = CoordinatePacker.unpackY(position),
                    z = CoordinatePacker.unpackZ(position);
                if (!reachableForUndo(x, y, z)) {
                    if (ProjectorFluids.fluidOf(
                        build.stateAt(position)
                            .block())
                        != null) unsafeLiquid = true;
                    skipped++;
                    continue;
                }
                BlockState state = build.stateAt(position);
                if (!state.matches(world, x, y, z)) {
                    if (ProjectorFluids.fluidOf(world.getBlock(x, y, z)) != null) unsafeLiquid = true;
                    skipped++;
                    history.remove();
                    build.changed();
                } else if (canRemove(state, x, y, z)) {
                    addTarget(position, state, x, y, z);
                } else {
                    if (ProjectorFluids.fluidOf(state.block()) != null) unsafeLiquid = true;
                    skipped++;
                }
            }
            return !history.hasPrevious() && prepareOrder(deadline);
        }

        private void beginAnimation() {
            if (plan.buildStyle == StructureDeploymentStyle.NONE || targets.isEmpty()
                || targets.size() > ProjectorRemovalAnimation.MAX_POSITIONS) return;
            animation = ProjectorRemovalAnimation.start(player, targets.toLongArray());
            if (animation == null) return;
            for (MTEMultiBlockBase machine : controllers) {
                if (!liveController(machine)) continue;
                INSTANCE.formationHolds.merge(machine, 1, Integer::sum);
                heldControllers.add(machine);
                machine.mMachine = false;
                machine.setStructureUpdateTime(Integer.MAX_VALUE);
            }
        }

        private boolean pause() {
            endAnimation(true);
            if (!pauseReported) {
                // #tr gtneverreset.projector.removal.paused
                // # Removal is paused until there is room for the recovered blocks.
                // # zh_CN 回收空间不足，腾出空间后将继续拆除。
                player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.removal.paused"));
                pauseReported = true;
            }
            return false;
        }

        private void endAnimation(boolean cancelled) {
            try {
                if (animation != null) animation.finish(cancelled);
            } finally {
                animation = null;
                for (MTEMultiBlockBase machine : heldControllers) {
                    int holds = INSTANCE.formationHolds.get(machine);
                    if (holds > 1) {
                        INSTANCE.formationHolds.put(machine, holds - 1);
                    } else {
                        INSTANCE.formationHolds.remove(machine);
                        if (liveController(machine)) machine.setStructureUpdateTime(1);
                    }
                }
                heldControllers.clear();
            }
        }

        private boolean liveController(MTEMultiBlockBase machine) {
            return machine.getBaseMetaTileEntity() instanceof TileEntity tile && !tile.isInvalid()
                && tile.getWorldObj() == world
                && ProjectorBuildSite.loaded(world, tile.xCoord, tile.yCoord, tile.zCoord)
                && world.getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) == tile;
        }

        private void dismantle(long position) {
            int x = CoordinatePacker.unpackX(position), y = CoordinatePacker.unpackY(position),
                z = CoordinatePacker.unpackZ(position);
            BlockState state = projectedTargets.get(position);
            if (!ProjectorBuildSite.loaded(world, x, y, z) || outsideProjection(x, y, z) && !withinRange(x, y, z)
                || !state.matches(world, x, y, z)) {
                skipped++;
                return;
            }
            Block block = state.block();
            Item item = ProjectorFluids.fluidOf(block) == null ? Item.getItemFromBlock(block) : null;
            ItemStack drop = item == null ? null
                : new ItemStack(item, 1, ProjectorStructure.damageOf(world, block, state.meta(), x, y, z));
            if (remove(x, y, z, drop)) {
                for (var record : siteHistory) record.remove(position);
            }
        }

        private void undo(long position) {
            int x = CoordinatePacker.unpackX(position), y = CoordinatePacker.unpackY(position),
                z = CoordinatePacker.unpackZ(position);
            if (!reachableForUndo(x, y, z)) {
                skipped++;
                return;
            }
            BlockState state = build.stateAt(position);
            if (!state.matches(world, x, y, z)) {
                skipped++;
                build.remove(position);
                return;
            }
            if (remove(x, y, z, state.expectedDrop())) build.remove(position);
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
            // Candle supports are checked at removal time, after the layer above has been processed.
            if (ModList.Thaumcraft.isModLoaded() && InfusionAltarSafety.protectedDevice(world, x, y, z, state.block()))
                return false;
            return ProjectorBlockRemoval.breakable(world, state.block(), x, y, z)
                && ProjectorBlockRemoval.canEdit(player, x, y, z, player.getCurrentEquippedItem());
        }

        private boolean remove(int x, int y, int z, ItemStack drop) {
            LongSet released = hidden.remove(CoordinatePacker.pack(x, y, z));
            if (released != null) released.removeIf((long position) -> !dormantAt(position));
            if (ProjectorBlockRemoval
                .remove(player, x, y, z, false, drop, stack -> ProjectorRemovedItems.save(player, stack))
                != ProjectorBlockRemoval.Result.REMOVED) {
                skipped++;
                return false;
            }
            removed++;
            changed.touch(x, y, z);
            if (released != null) collectReleased(released);
            return true;
        }

        private boolean dormantAt(long position) {
            int x = CoordinatePacker.unpackX(position), y = CoordinatePacker.unpackY(position),
                z = CoordinatePacker.unpackZ(position);
            if (!ProjectorBuildSite.loaded(world, x, y, z)) return false;
            return world.isAirBlock(x, y, z)
                || !ProjectorBlockRemoval.breakable(world, world.getBlock(x, y, z), x, y, z);
        }

        // Only positions that changed during this controller's own removal are eligible. Respect the normal removal
        // checks again when processing each queued block, even if recovery has been paused for inventory space.
        private void collectReleased(LongSet released) {
            for (LongIterator positions = released.iterator(); positions.hasNext();) {
                long position = positions.nextLong();
                int x = CoordinatePacker.unpackX(position), y = CoordinatePacker.unpackY(position),
                    z = CoordinatePacker.unpackZ(position);
                if (!ProjectorBuildSite.loaded(world, x, y, z) || !ProjectorBlockRemoval.canClear(world, x, y, z)
                    || world.isAirBlock(x, y, z)) continue;
                if (build == null) {
                    if (projectedTargets.containsKey(position)
                        || projectedTargets.size() >= ProjectorConfig.maxBuildCells) continue;
                    projectedTargets.put(position, targetStates.addOrGet(BlockState.capture(world, x, y, z, null)));
                } else if (!virtual.remove(position) || build.stateAt(position) == null
                    || !build.stateAt(position)
                        .matches(world, x, y, z))
                    continue;
                restored.add(position);
            }
        }

        private boolean preserveWalls() {
            // #tr gtneverreset.projector.removal.fluid_guard
            // # A liquid could not be removed safely. The surrounding blocks have been kept.
            // # zh_CN 无法安全移除流体，已保留周围的方块。
            player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.removal.fluid_guard"));
            return report();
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
            try {
                endAnimation(!completed || removed == 0);
            } finally {
                try {
                    changed.dispatch(world, Long.MAX_VALUE);
                } finally {
                    if (chunks != null) chunks.close();
                }
                if (build != null) build.finishUndo();
                for (var record : siteHistory) record.finishUndo();
            }
        }
    }
}
