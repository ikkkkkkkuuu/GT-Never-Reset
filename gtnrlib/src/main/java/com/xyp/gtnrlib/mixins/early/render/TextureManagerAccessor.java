package com.xyp.gtnrlib.mixins.early.render;

import java.util.Map;

import net.minecraft.client.renderer.texture.TextureManager;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(TextureManager.class)
public interface TextureManagerAccessor {

    @Accessor("mapTextureObjects")
    Map<?, ?> gtnrlib$textures();
}
