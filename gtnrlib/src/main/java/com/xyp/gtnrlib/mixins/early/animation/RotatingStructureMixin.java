package com.xyp.gtnrlib.mixins.early.animation;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.world.IBlockAccess;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.xyp.gtnrlib.client.fx.world.FxRotatingStructure;

@Mixin(RenderBlocks.class)
public abstract class RotatingStructureMixin {

    @Shadow
    public IBlockAccess blockAccess;

    @Inject(method = "renderBlockByRenderType", at = @At("HEAD"), cancellable = true)
    private void gtnrlib$skipMovingBlocks(Block block, int x, int y, int z, CallbackInfoReturnable<Boolean> callback) {
        if (FxRotatingStructure.hidden(blockAccess, block, x, y, z)) callback.setReturnValue(false);
    }
}
