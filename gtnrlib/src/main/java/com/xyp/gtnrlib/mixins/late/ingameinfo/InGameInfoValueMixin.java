package com.xyp.gtnrlib.mixins.late.ingameinfo;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtnrlib.client.text.TextEffectRegistry;
import com.xyp.gtnrlib.text.TextEffectFormat;

@Pseudo
@Mixin(targets = "com.github.lunatrius.ingameinfo.value.Value", remap = false)
public abstract class InGameInfoValueMixin {

    @WrapOperation(
        method = "replaceVariables",
        at = @At(value = "INVOKE", target = "Ljava/lang/StringBuilder;indexOf(Ljava/lang/String;I)I", ordinal = 0),
        require = 0)
    private int gtnrlib$findVariableStart(StringBuilder text, String openingBrace, int from,
        Operation<Integer> original) {
        int start = original.call(text, openingBrace, from);
        while (start > 0) {
            char prefix = text.charAt(start - 1);
            if (prefix != '&' && prefix != '\u00a7') break;

            int end = text.indexOf("}", start + 1);
            if (end < 0 || end - start - 1 > TextEffectFormat.MAX_HEADER_LENGTH
                || !gtnrlib$isEffectHeader(text.substring(start + 1, end))) break;

            // A variable can expand to an effect, so check every search on the updated text.
            start = original.call(text, openingBrace, end + 1);
        }
        return start;
    }

    @Unique
    private static boolean gtnrlib$isEffectHeader(String header) {
        if (TextEffectFormat.readPause(header) >= 0) return true;
        var style = TextEffectFormat.readInline(header);
        if (style == null) return false;
        String id = style.rendererId();
        return TextEffectFormat.isPlainRenderer(id) || TextEffectRegistry.get(id) != null;
    }
}
