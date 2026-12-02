package com.xyp.gtneverreset.client.render.beyondthestars;

import com.xyp.gtneverreset.client.render.beyondthestars.eye.EyeStarRenderer;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityBeyondEyeStar;

import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.common.render.RenderInit;

@SideOnly(Side.CLIENT)
public final class BeyondTheStarsRenderers {

    private BeyondTheStarsRenderers() {}

    public static void register() {
        RenderInit.onResourceReload(BTSShaders::markReload);
        RenderFrame.register();
        DeferredDraws.register();
        ClientRegistry.bindTileEntitySpecialRenderer(TileEntityBeyondEyeStar.class, new EyeStarRenderer());
    }
}
