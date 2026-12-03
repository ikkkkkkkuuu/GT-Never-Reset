package com.xyp.gtnrlib.client.render.icon;

import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

import com.xyp.gtnrlib.mixins.early.render.TextureManagerAccessor;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
final class DynamicIconTextures {

    static void release(ResourceLocation location) {
        var manager = Minecraft.getMinecraft()
            .getTextureManager();
        manager.deleteTexture(location);
        // Vanilla frees the GL texture but leaves its DynamicTexture and pixel array in the manager.
        ((TextureManagerAccessor) manager).gtnrlib$textures()
            .remove(location);
    }
}
