package com.xyp.gtneverreset.common.projector;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.WorldServer;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.packet.NetWorkHandler;
import com.xyp.gtneverreset.common.packet.ProjectorRemovalAnimationPacket;
import com.xyp.gtnrlib.animation.StructureRemoval;

final class ProjectorRemovalAnimation {

    static final int MAX_POSITIONS = StructureRemoval.MAX_CAPTURE_BLOCKS;
    private static final int OBSERVER_RANGE_SQ = 128 * 128;
    private static long nextId;

    private final long id, removalTick;
    private final WorldServer world;
    private final List<EntityPlayerMP> observers;

    private ProjectorRemovalAnimation(long id, long removalTick, WorldServer world, List<EntityPlayerMP> observers) {
        this.id = id;
        this.removalTick = removalTick;
        this.world = world;
        this.observers = observers;
    }

    static ProjectorRemovalAnimation start(EntityPlayerMP owner, long[] positions) {
        if (positions.length == 0 || positions.length > MAX_POSITIONS) return null;
        WorldServer world = (WorldServer) owner.worldObj;
        long startTick = world.getTotalWorldTime() + StructureRemoval.PREPARE_TICKS;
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
        var packet = new ProjectorRemovalAnimationPacket(id, owner.dimension, startTick, positions);
        observers.removeIf(player -> !send(packet, player));
        return observers.isEmpty() ? null : new ProjectorRemovalAnimation(id, removal.removalTick(), world, observers);
    }

    boolean ready() {
        return world.getTotalWorldTime() >= removalTick;
    }

    void finish(boolean cancelled) {
        if (!cancelled) return;
        var packet = new ProjectorRemovalAnimationPacket(id, world.provider.dimensionId);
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
