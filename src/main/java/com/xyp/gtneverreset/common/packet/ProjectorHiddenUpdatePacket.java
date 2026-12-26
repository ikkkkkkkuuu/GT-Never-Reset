package com.xyp.gtneverreset.common.packet;

import net.minecraft.client.Minecraft;

import com.xyp.gtneverreset.client.projector.ProjectorClient;
import com.xyp.gtnrlib.network.ClientboundPacket;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;

public final class ProjectorHiddenUpdatePacket extends ClientboundPacket {

    public static final int PAGE_SIZE = 3072;
    private long origin;
    private int token, size;
    private boolean last;
    private long[] cells;

    public ProjectorHiddenUpdatePacket() {}

    public ProjectorHiddenUpdatePacket(int token, long origin, long[] cells, int size, boolean last) {
        this.token = token;
        this.origin = origin;
        this.cells = cells;
        this.size = size;
        this.last = last;
    }

    @Override
    protected void read(ByteBuf buffer) {
        token = buffer.readInt();
        origin = buffer.readLong();
        last = buffer.readBoolean();
        size = buffer.readUnsignedShort();
        if (size > PAGE_SIZE || buffer.readableBytes() != size * Long.BYTES)
            throw new IllegalArgumentException("Invalid projector cell data");
        cells = new long[size];
        for (int i = 0; i < size; i++) cells[i] = buffer.readLong();
    }

    @Override
    protected void write(ByteBuf buffer) {
        buffer.writeInt(token);
        buffer.writeLong(origin);
        buffer.writeBoolean(last);
        buffer.writeShort(size);
        for (int i = 0; i < size; i++) buffer.writeLong(cells[i]);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void handleClient(Minecraft minecraft) {
        var connection = minecraft.getNetHandler();
        var world = minecraft.theWorld;
        minecraft.func_152344_a(() -> {
            if (connection == null || connection != minecraft.getNetHandler() || world != minecraft.theWorld) return;
            ProjectorClient.CHECK.receiveInactive(world, token, origin, cells, last);
        });
    }
}
