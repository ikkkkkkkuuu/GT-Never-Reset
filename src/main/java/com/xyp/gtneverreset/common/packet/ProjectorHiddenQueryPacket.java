package com.xyp.gtneverreset.common.packet;

import net.minecraft.entity.player.EntityPlayerMP;

import com.xyp.gtneverreset.common.projector.ProjectorStructureCapture;
import com.xyp.gtnrlib.network.ServerboundPacket;

import io.netty.buffer.ByteBuf;

public final class ProjectorHiddenQueryPacket extends ServerboundPacket {

    private int slot;
    private int token;
    private long origin;

    public ProjectorHiddenQueryPacket() {}

    public ProjectorHiddenQueryPacket(int slot, int token, long origin) {
        this.slot = slot;
        this.token = token;
        this.origin = origin;
    }

    @Override
    protected void read(ByteBuf buffer) {
        slot = buffer.readInt();
        token = buffer.readInt();
        origin = buffer.readLong();
    }

    @Override
    protected void write(ByteBuf buffer) {
        buffer.writeInt(slot);
        buffer.writeInt(token);
        buffer.writeLong(origin);
    }

    @Override
    public void handleServer(EntityPlayerMP player) {
        ProjectorStructureCapture.query(player, slot, token, origin);
    }
}
