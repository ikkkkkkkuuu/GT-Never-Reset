package com.xyp.gtneverreset.common.projector;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.packet.NetWorkHandler;
import com.xyp.gtneverreset.common.packet.ProjectorRemovalAnimationPacket;
import com.xyp.gtnrlib.animation.StructureRemoval;

public final class ProjectorRemovalAnimation {

    static final int MAX_POSITIONS = StructureRemoval.MAX_CAPTURE_BLOCKS;
    private static final int OBSERVER_RANGE_SQ = 128 * 128;
    private static final int PROGRESS_HEARTBEAT_TICKS = 40;
    private static final Map<UUID, ProjectorRemovalAnimation> WAITING = new HashMap<>();
    private static long nextId;

    private final long id, readyDeadline;
    private final EntityPlayerMP owner;
    private final WorldServer world;
    private final List<EntityPlayerMP> observers;
    private final int[] groupEnds;
    private int completedGroups;
    private long nextGroupTick, lastProgressTick;
    private boolean ready;

    private ProjectorRemovalAnimation(long id, long readyDeadline, EntityPlayerMP owner, WorldServer world,
        List<EntityPlayerMP> observers, int[] groupEnds) {
        this.id = id;
        this.readyDeadline = readyDeadline;
        this.owner = owner;
        this.world = world;
        this.observers = observers;
        this.groupEnds = groupEnds;
        ready = !observers.contains(owner);
        lastProgressTick = world.getTotalWorldTime();
    }

    static ProjectorRemovalAnimation start(EntityPlayerMP owner, long[] positions) {
        if (positions.length == 0 || positions.length > MAX_POSITIONS) return null;
        WorldServer world = (WorldServer) owner.worldObj;
        long startTick = world.getTotalWorldTime();
        StructureRemoval removal = StructureRemoval.at(startTick, positions);
        List<EntityPlayerMP> observers = new ArrayList<>();
        for (Object entry : world.playerEntities) {
            if (!(entry instanceof EntityPlayerMP player) || !connected(player)) continue;
            if (player == owner || removal.distanceSq(player.posX, player.posY, player.posZ) <= OBSERVER_RANGE_SQ) {
                observers.add(player);
            }
        }
        if (observers.isEmpty()) return null;
        long id = ++nextId;
        int[] groupEnds = removal.groupEnds(positions);
        var packet = new ProjectorRemovalAnimationPacket(id, owner.dimension, startTick, positions, groupEnds, false);
        var ownPacket = new ProjectorRemovalAnimationPacket(id, owner.dimension, startTick, positions, groupEnds, true);
        observers.removeIf(player -> !send(player == owner ? ownPacket : packet, player));
        if (observers.isEmpty()) return null;
        var animation = new ProjectorRemovalAnimation(
            id,
            startTick + StructureRemoval.READY_TIMEOUT_TICKS,
            owner,
            world,
            observers,
            groupEnds);
        if (!animation.ready) WAITING.put(owner.getUniqueID(), animation);
        return animation;
    }

    public static void acknowledge(EntityPlayerMP player, long id) {
        var animation = WAITING.get(player.getUniqueID());
        if (animation == null || animation.id != id || animation.owner != player || animation.world != player.worldObj)
            return;
        WAITING.remove(player.getUniqueID(), animation);
        animation.ready = true;
    }

    int allowedTargetCount(int processed) {
        if (completedGroups == groupEnds.length) return processed;
        long now = world.getTotalWorldTime();
        if (!ready) {
            if (now < readyDeadline) return processed;
            WAITING.remove(owner.getUniqueID(), this);
            ready = true;
        }
        return now >= nextGroupTick ? groupEnds[completedGroups] : processed;
    }

    void progress(int processed) {
        long now = world.getTotalWorldTime();
        int previous = completedGroups;
        while (completedGroups < groupEnds.length && processed >= groupEnds[completedGroups]) completedGroups++;
        if (completedGroups != previous) nextGroupTick = now + StructureRemoval.GROUP_GAP_TICKS;
        else if (now - lastProgressTick < PROGRESS_HEARTBEAT_TICKS) return;
        lastProgressTick = now;
        broadcast(new ProjectorRemovalAnimationPacket(id, world.provider.dimensionId, completedGroups));
    }

    void finish(boolean cancelled) {
        WAITING.remove(owner.getUniqueID(), this);
        broadcast(
            cancelled ? new ProjectorRemovalAnimationPacket(id, world.provider.dimensionId)
                : new ProjectorRemovalAnimationPacket(
                    id,
                    world.provider.dimensionId,
                    ProjectorRemovalAnimationPacket.FINISHED));
    }

    private void broadcast(ProjectorRemovalAnimationPacket packet) {
        for (EntityPlayerMP player : observers) {
            if (player.worldObj == world && connected(player)) send(packet, player);
        }
    }

    private static boolean send(ProjectorRemovalAnimationPacket packet, EntityPlayerMP player) {
        try {
            NetWorkHandler.sendTo(packet, player);
            return true;
        } catch (RuntimeException error) {
            GTNeverReset.LOG.debug("could not send the projector removal effect to {}", player.getUniqueID(), error);
            return false;
        }
    }

    private static boolean connected(EntityPlayerMP player) {
        return player.playerNetServerHandler != null && player.playerNetServerHandler.netManager.isChannelOpen();
    }
}
