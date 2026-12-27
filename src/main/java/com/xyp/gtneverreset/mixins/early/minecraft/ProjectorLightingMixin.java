package com.xyp.gtneverreset.mixins.early.minecraft;

import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.xyp.gtneverreset.common.projector.ProjectorLighting;

@Mixin(World.class)
public abstract class ProjectorLightingMixin {

    @Inject(method = "updateLightByType", at = @At("HEAD"), cancellable = true, require = 1)
    private void gtnr$queueLight(EnumSkyBlock layer, int x, int y, int z, CallbackInfoReturnable<Boolean> callback) {
        if (ProjectorLighting.defer((World) (Object) this, layer, x, y, z)) callback.setReturnValue(true);
    }

    @Inject(method = "setLightValue", at = @At("RETURN"), require = 1)
    private void gtnr$trackLight(EnumSkyBlock layer, int x, int y, int z, int value, CallbackInfo callback) {
        ProjectorLighting.changed((World) (Object) this, x, y, z);
    }
}
