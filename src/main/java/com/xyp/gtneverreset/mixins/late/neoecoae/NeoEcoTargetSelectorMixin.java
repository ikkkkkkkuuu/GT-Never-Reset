package com.xyp.gtneverreset.mixins.late.neoecoae;

import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.xyp.gtneverreset.compat.neoecoae.NeoEcoCircuitUpload;

import cn.dancingsnow.neoecoae.crafting.upload.MatchResult;
import cn.dancingsnow.neoecoae.crafting.upload.PatternContext;
import cn.dancingsnow.neoecoae.crafting.upload.PatternTargetSelector;
import cn.dancingsnow.neoecoae.crafting.upload.PatternUploadTarget;

@Mixin(value = PatternTargetSelector.class, remap = false)
public abstract class NeoEcoTargetSelectorMixin {

    @ModifyExpressionValue(
        method = "evaluate",
        at = @At(
            value = "INVOKE",
            target = "Lcn/dancingsnow/neoecoae/crafting/upload/PatternStacks;copy(Lnet/minecraft/item/ItemStack;I)Lnet/minecraft/item/ItemStack;"))
    private static ItemStack gtnr$checkStoredPattern(ItemStack one, PatternUploadTarget target, PatternContext context,
        @Local MatchResult match) {
        return NeoEcoCircuitUpload.forTarget(one, target, context, match);
    }
}
