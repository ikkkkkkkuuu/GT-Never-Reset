package com.xyp.gtneverreset.common.packet;

import net.minecraft.client.Minecraft;

import com.xyp.gtneverreset.client.projector.ProjectorDeploymentRenderer;
import com.xyp.gtnrlib.animation.StructureRemoval;
import com.xyp.gtnrlib.network.ClientboundPacket;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;

public final class ProjectorRemovalAnimationPacket extends ClientboundPacket {

    public static final int CANCELLED = -2, FINISHED = -1;

    private long id, startTick;
    private int dimension;
    private int completed = CANCELLED;
    private long[] positions;
    private int[] groupEnds;
    private boolean own;

    public ProjectorRemovalAnimationPacket() {}

    public ProjectorRemovalAnimationPacket(long id, int dimension) {
        this.id = id;
        this.dimension = dimension;
    }

    public ProjectorRemovalAnimationPacket(long id, int dimension, int completed) {
        this(id, dimension);
        this.completed = completed;
    }

    public ProjectorRemovalAnimationPacket(long id, int dimension, long startTick, long[] positions, int[] groupEnds,
        boolean own) {
        this(id, dimension);
        if (positions.length == 0 || positions.length > StructureRemoval.MAX_CAPTURE_BLOCKS)
            throw new IllegalArgumentException("Invalid removal animation position count");
        this.startTick = startTick;
        this.positions = positions;
        this.groupEnds = groupEnds;
        this.own = own;
    }

    @Override
    protected void read(ByteBuf buffer) {
        id = buffer.readLong();
        dimension = buffer.readInt();
        positions = null;
        groupEnds = null;
        own = false;
        completed = CANCELLED;
        if (!buffer.isReadable()) return;
        if (buffer.readableBytes() == Integer.BYTES) {
            completed = buffer.readInt();
            if (completed < FINISHED || completed > StructureRemoval.MAX_GROUPS)
                throw new IllegalArgumentException("Invalid removal animation progress");
            return;
        }
        startTick = buffer.readLong();
        int size = buffer.readInt();
        if (size <= 0 || size > StructureRemoval.MAX_CAPTURE_BLOCKS || buffer.readableBytes() < size * Long.BYTES)
            throw new IllegalArgumentException("Invalid removal animation position data");
        positions = new long[size];
        for (int i = 0; i < size; i++) positions[i] = buffer.readLong();
        if (!buffer.isReadable()) {
            groupEnds = new int[] { size };
            return;
        }
        own = buffer.readBoolean();
        int groupCount = buffer.readUnsignedByte();
        if (groupCount == 0 || groupCount > StructureRemoval.MAX_GROUPS
            || buffer.readableBytes() != groupCount * Integer.BYTES)
            throw new IllegalArgumentException("Invalid removal animation groups");
        groupEnds = new int[groupCount];
        int previous = 0;
        for (int i = 0; i < groupCount; i++) {
            int end = buffer.readInt();
            if (end <= previous || end > size) throw new IllegalArgumentException("Invalid removal animation boundary");
            groupEnds[i] = previous = end;
        }
        if (previous != size) throw new IllegalArgumentException("Incomplete removal animation groups");
    }

    @Override
    protected void write(ByteBuf buffer) {
        buffer.writeLong(id);
        buffer.writeInt(dimension);
        if (positions == null) {
            if (completed != CANCELLED) buffer.writeInt(completed);
            return;
        }
        buffer.writeLong(startTick);
        buffer.writeInt(positions.length);
        for (long position : positions) buffer.writeLong(position);
        buffer.writeBoolean(own);
        buffer.writeByte(groupEnds.length);
        for (int end : groupEnds) buffer.writeInt(end);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void handleClient(Minecraft minecraft) {
        ProjectorDeploymentRenderer
            .receiveRemoval(minecraft, id, dimension, startTick, positions, groupEnds, own, completed);
    }
}
