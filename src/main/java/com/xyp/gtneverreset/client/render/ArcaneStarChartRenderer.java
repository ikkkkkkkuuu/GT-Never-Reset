package com.xyp.gtneverreset.client.render;

import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.world.World;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import tectech.thing.block.TileEntityEyeOfHarmony;

@SideOnly(Side.CLIENT)
public final class ArcaneStarChartRenderer {

    private TileEntityEyeOfHarmony star;

    public void render(World world, double x, double y, double z, float partialTicks, int rocketTier) {
        if (star == null || star.getTier() != rocketTier || star.getWorldObj() != world) {
            // Use the registered Eye renderer with a local render state that never enters the world.
            star = new TileEntityEyeOfHarmony();
            star.setWorldObj(world);
            star.setTier(rocketTier);
            star.setStarSize(0.4 + Math.min(8, rocketTier) / 8.0);
        }
        TileEntityRendererDispatcher.instance.renderTileEntityAt(star, x, y, z, partialTicks);
    }
}
