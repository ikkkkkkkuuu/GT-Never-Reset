package com.xyp.gtneverreset.mixins.late.neoecoae;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.xyp.gtneverreset.common.machine.hatch.CircuitMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.hatch.CircuitMEPatternMirror;

import cn.dancingsnow.neoecoae.compat.gtnr.upload.CrossRecipePatternUpload;

@Mixin(value = CrossRecipePatternUpload.class, remap = false)
public abstract class NeoEcoMirrorMixin {

    @Inject(method = "mirrorMaster", at = @At("HEAD"), cancellable = true, require = 0)
    private static void gtnr$resolveCircuitMirror(Object host, CallbackInfoReturnable<Object> callback) {
        if (host instanceof CircuitMEPatternMirror mirror
            && mirror.getMaster() instanceof CircuitMEPatternBuffer master) callback.setReturnValue(master);
    }
}
