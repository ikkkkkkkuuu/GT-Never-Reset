package com.xyp.gtneverreset.mixins.late.neoecoae;

import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.xyp.gtneverreset.compat.neoecoae.NeoEcoCircuitUpload;

import cn.dancingsnow.neoecoae.crafting.upload.PatternContext;
import cn.dancingsnow.neoecoae.crafting.upload.PatternSlotAccess;
import cn.dancingsnow.neoecoae.crafting.upload.PatternTargetSelector.Evaluation;
import cn.dancingsnow.neoecoae.crafting.upload.PatternTransfer;
import cn.dancingsnow.neoecoae.crafting.upload.PatternUploadSession;
import cn.dancingsnow.neoecoae.crafting.upload.UploadReceipt;

@Mixin(value = PatternUploadSession.class, remap = false)
public abstract class NeoEcoUploadSessionMixin {

    @Unique
    private static final String GTNR_MOVE = "Lcn/dancingsnow/neoecoae/crafting/upload/PatternTransfer;move(Lcn/dancingsnow/neoecoae/crafting/upload/PatternSlotAccess;ILcn/dancingsnow/neoecoae/crafting/upload/PatternSlotAccess;ILnet/minecraft/item/ItemStack;)Lcn/dancingsnow/neoecoae/crafting/upload/PatternTransfer$Result;";

    @WrapOperation(method = "upload", at = @At(value = "INVOKE", target = GTNR_MOVE))
    private PatternTransfer.Result gtnr$uploadCircuit(PatternSlotAccess from, int fromSlot, PatternSlotAccess to,
        int toSlot, ItemStack expected, Operation<PatternTransfer.Result> original, @Local PatternContext context,
        @Local Evaluation evaluation, @Local PatternSlotAccess.SlotRef physical) {
        return NeoEcoCircuitUpload.move(from, fromSlot, to, toSlot, expected, original, context, evaluation, physical);
    }

    @WrapOperation(method = "undo", at = @At(value = "INVOKE", target = GTNR_MOVE))
    private PatternTransfer.Result gtnr$restoreCircuit(PatternSlotAccess from, int fromSlot, PatternSlotAccess to,
        int toSlot, ItemStack expected, Operation<PatternTransfer.Result> original, @Local UploadReceipt receipt) {
        return NeoEcoCircuitUpload.undo(from, fromSlot, to, toSlot, expected, original, receipt.target);
    }
}
