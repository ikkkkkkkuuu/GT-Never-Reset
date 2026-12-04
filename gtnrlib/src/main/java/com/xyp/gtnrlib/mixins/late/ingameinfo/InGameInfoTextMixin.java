package com.xyp.gtnrlib.mixins.late.ingameinfo;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

@Pseudo
@Mixin(targets = "com.github.lunatrius.ingameinfo.client.gui.InfoText", remap = false)
public abstract class InGameInfoTextMixin {

    @WrapOperation(
        method = "updateChildren",
        at = @At(value = "INVOKE", target = "Ljava/lang/StringBuilder;indexOf(Ljava/lang/String;)I", ordinal = 2),
        require = 0)
    private int gtnrlib$findIconEnd(StringBuilder text, String closingBrace, Operation<Integer> original,
        @Local(ordinal = 0) int iconStart) {
        return text.indexOf(closingBrace, iconStart);
    }
}
