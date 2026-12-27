package com.xyp.gtnrlib.mixins.early.render;

import net.minecraft.block.Block;
import net.minecraft.world.ChunkCache;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.xyp.gtnrlib.client.fx.world.FxBlockMask;

@Mixin(ChunkCache.class)
public abstract class ChunkCacheBlockMaskMixin {

    @Unique
    private World gtnrlib$renderWorld;

    @Inject(method = "<init>", at = @At("RETURN"), require = 1)
    private void gtnrlib$identifyRenderCache(World world, int minX, int minY, int minZ, int maxX, int maxY, int maxZ,
        int padding, CallbackInfo ci) {
        // Vanilla and Angelica render a 16-block section with a one-block border. Exclude pathfinding caches.
        int span = 16 + 2 * padding;
        if (world.isRemote && padding == 1 && maxX - minX == span && maxY - minY == span && maxZ - minZ == span) {
            gtnrlib$renderWorld = world;
        }
    }

    @ModifyReturnValue(method = "getBlock", at = @At("RETURN"), require = 1)
    private Block gtnrlib$maskTerrainBlock(Block block, int x, int y, int z) {
        return gtnrlib$renderWorld == null ? block : FxBlockMask.terrainBlock(gtnrlib$renderWorld, x, y, z, block);
    }
}
