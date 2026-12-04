package com.xyp.gtneverreset.common.packet;

import net.minecraft.entity.player.EntityPlayerMP;

import com.xyp.gtneverreset.common.projector.ProjectorRemovalAnimation;
import com.xyp.gtnrlib.network.ServerboundPacket;

import io.netty.buffer.ByteBuf;

public final class ProjectorRemovalReadyPacket extends ServerboundPacket {

    private long id;

    public ProjectorRemovalReadyPacket() {}

    public ProjectorRemovalReadyPacket(long id) {
        this.id = id;
    }

    @Override
    protected void read(ByteBuf buffer) {
        if (buffer.readableBytes() != Long.BYTES) throw new IllegalArgumentException("Invalid removal ready packet");
        id = buffer.readLong();
    }

    @Override
    protected void write(ByteBuf buffer) {
        buffer.writeLong(id);
    }

    @Override
    public void handleServer(EntityPlayerMP player) {
        ProjectorRemovalAnimation.acknowledge(player, id);
    }
}
