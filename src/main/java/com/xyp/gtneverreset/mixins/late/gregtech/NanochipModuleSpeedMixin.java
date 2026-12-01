package com.xyp.gtneverreset.mixins.late.gregtech;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.xyp.gtneverreset.config.RecipeSpeedConfig;
import com.xyp.gtneverreset.loader.ConfigLoader;

import gregtech.common.tileentities.machines.multi.nanochip.MTENanochipAssemblyModuleBase;

@Mixin(value = MTENanochipAssemblyModuleBase.class, remap = false)
public abstract class NanochipModuleSpeedMixin {

    @ModifyArg(
        method = "transformRecipe",
        at = @At(value = "INVOKE", target = "Lgregtech/api/util/GTRecipe;setDuration(I)Lgregtech/api/util/GTRecipe;"),
        index = 0,
        require = 1,
        allow = 1)
    private int gtneverreset$clampAcceleratedDuration(int duration) {
        if (duration > 0) return duration;

        // The module applies immersion and calibration modifiers after the global recipe speed change.
        ConfigLoader.ensureLoaded();
        return RecipeSpeedConfig.mode == 0 ? duration : 1;
    }
}
