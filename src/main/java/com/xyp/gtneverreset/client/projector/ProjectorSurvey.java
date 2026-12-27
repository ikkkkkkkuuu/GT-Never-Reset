package com.xyp.gtneverreset.client.projector;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

import com.xyp.gtneverreset.common.packet.NetWorkHandler;
import com.xyp.gtneverreset.common.packet.ProjectorSurveyPacket;
import com.xyp.gtneverreset.common.projector.ProjectorMachines;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorSiteSurvey;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class ProjectorSurvey extends ProjectorSiteSurvey {

    public ProjectorSurvey(World world, int x, int y, int z, ProjectorPlan previous) {
        super(world, x, y, z, previous, ProjectorStructures::get);
    }

    static boolean readTarget(EntityPlayer player) {
        MovingObjectPosition hit = Minecraft.getMinecraft().objectMouseOver;
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return false;
        ProjectorPlan active = ProjectorClient.plan;
        if (active != null && active.isPlaced()
            && active.dimension == player.dimension
            && active.x == hit.blockX
            && active.y == hit.blockY
            && active.z == hit.blockZ) return false;
        if (!player.worldObj.blockExists(hit.blockX, hit.blockY, hit.blockZ)
            || ProjectorMachines.controllerAt(player.worldObj.getTileEntity(hit.blockX, hit.blockY, hit.blockZ)) == 0)
            return false;
        NetWorkHandler.sendToServer(new ProjectorSurveyPacket(hit.blockX, hit.blockY, hit.blockZ));
        return true;
    }
}
