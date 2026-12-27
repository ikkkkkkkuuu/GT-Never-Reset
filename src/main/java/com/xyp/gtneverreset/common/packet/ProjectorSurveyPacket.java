package com.xyp.gtneverreset.common.packet;

import net.minecraft.entity.player.EntityPlayerMP;

import com.xyp.gtneverreset.common.projector.ProjectorControllerSurvey;
import com.xyp.gtnrlib.network.ServerboundPacket;

import io.netty.buffer.ByteBuf;

public final class ProjectorSurveyPacket extends ServerboundPacket {

    private int x, y, z;

    public ProjectorSurveyPacket() {}

    public ProjectorSurveyPacket(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    protected void read(ByteBuf data) {
        x = data.readInt();
        y = data.readUnsignedByte();
        z = data.readInt();
    }

    @Override
    protected void write(ByteBuf data) {
        data.writeInt(x)
            .writeByte(y)
            .writeInt(z);
    }

    @Override
    public void handleServer(EntityPlayerMP player) {
        ProjectorControllerSurvey.INSTANCE.start(player, x, y, z);
    }
}
