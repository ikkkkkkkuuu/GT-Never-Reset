package com.xyp.gtneverreset.mixins.late.cropsnh;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.gtnewhorizon.cropsnh.api.ICropMutation;
import com.gtnewhorizon.cropsnh.farming.registries.MutationRegistry;
import com.xyp.gtneverreset.common.machine.multiblock.crop.CropBreedingPlanner;

@Mixin(value = MutationRegistry.class, remap = false)
public abstract class MixinMutationRegistry {

    @Inject(method = "register(Lcom/gtnewhorizon/cropsnh/api/ICropMutation;)V", at = @At("RETURN"), require = 1)
    private void gtneverreset$invalidateBreedingRoutes(ICropMutation mutation, CallbackInfo ci) {
        CropBreedingPlanner.invalidateMutations();
    }
}
