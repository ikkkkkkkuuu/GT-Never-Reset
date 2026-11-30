package com.xyp.gtneverreset.common.packet;

import net.minecraft.client.Minecraft;

import com.xyp.gtneverreset.client.projector.ProjectorDeploymentRenderer;
import com.xyp.gtnrlib.animation.StructureRemoval;
import com.xyp.gtnrlib.network.ClientboundPacket;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;

public final class ProjectorRemovalAnimationPacket extends ClientboundPacket {

    private long id, startTick;
    private int dimension;
    private long[] positions;

    public ProjectorRemovalAnimationPacket() {}

    public ProjectorRemovalAnimationPacket(long id, int dimension) {
        this.id = id;
        this.dimension = dimension;
    }

    public ProjectorRemovalAnimationPacket(long id, int dimension, long startTick, long[] positions) {
        this(id, dimension);
        if (positions.length == 0 || positions.length > StructureRemoval.MAX_CAPTURE_BLOCKS)
            throw new IllegalArgumentException("Invalid removal animation position count");
        this.startTick = startTick;
        this.positions = positions;
    }

    @Override
    protected void read(ByteBuf buffer) {
        id = buffer.readLong();
        dimension = buffer.readInt();
        positions = null;
        if (!buffer.isReadable()) return;
        startTick = buffer.readLong();
        int size = buffer.readInt();
        if (size <= 0 || size > StructureRemoval.MAX_CAPTURE_BLOCKS || buffer.readableBytes() != size * Long.BYTES)
            throw new IllegalArgumentException("Invalid removal animation position data");
        positions = new long[size];
        for (int i = 0; i < size; i++) positions[i] = buffer.readLong();
    }

    @Override
    protected void write(ByteBuf buffer) {
        buffer.writeLong(id);
        buffer.writeInt(dimension);
        if (positions == null) return;
        buffer.writeLong(startTick);
        buffer.writeInt(positions.length);
        for (long position : positions) buffer.writeLong(position);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void handleClient(Minecraft minecraft) {
        ProjectorDeploymentRenderer.receiveRemoval(minecraft, id, dimension, startTick, positions);
    }
}
