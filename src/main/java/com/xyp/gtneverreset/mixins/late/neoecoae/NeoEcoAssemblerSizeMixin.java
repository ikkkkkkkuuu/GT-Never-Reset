package com.xyp.gtneverreset.mixins.late.neoecoae;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.xyp.gtneverreset.api.mixinHelper.LargeInventoryCrafting;

import appeng.util.inv.MEInventoryCrafting;

@Pseudo
@Mixin(targets = "cn.dancingsnow.neoecoae.platform.ae2.crafting.ECONativeBatchDispatch", remap = false)
public abstract class NeoEcoAssemblerSizeMixin {

    // ECO prefers GTNL's inherited setter. Mirror only a batch whose size ECO has verified.
    @Inject(method = "applyAssemblerSize(Lappeng/util/inv/MEInventoryCrafting;J)Z", at = @At("RETURN"), require = 0)
    private static void gtnr$copyBatchSize(MEInventoryCrafting table, long copies,
        CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ() && table instanceof LargeInventoryCrafting large) {
            large.gtnr$setAssemblerSize(copies);
        }
    }
}
