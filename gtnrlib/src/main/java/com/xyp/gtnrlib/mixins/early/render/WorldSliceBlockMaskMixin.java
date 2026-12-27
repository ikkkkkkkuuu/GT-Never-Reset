package com.xyp.gtnrlib.mixins.early.render;

import net.minecraft.block.Block;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.xyp.gtnrlib.client.fx.world.FxBlockMask;

@Pseudo
@Mixin(targets = "com.gtnewhorizons.angelica.rendering.celeritas.world.WorldSlice", remap = false)
public abstract class WorldSliceBlockMaskMixin {

    @Shadow
    public abstract World getWorld();

    @ModifyReturnValue(method = { "getBlock", "func_147439_a" }, at = @At("RETURN"), remap = false, require = 1)
    private Block gtnrlib$maskTerrainBlock(Block block, int x, int y, int z) {
        return FxBlockMask.terrainBlock(getWorld(), x, y, z, block);
    }
}
