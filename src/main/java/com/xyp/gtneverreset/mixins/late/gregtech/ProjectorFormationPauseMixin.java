package com.xyp.gtneverreset.mixins.late.gregtech;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.xyp.gtneverreset.common.projector.ProjectorBuildActions;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;

@Mixin(value = MTEMultiBlockBase.class, remap = false)
public abstract class ProjectorFormationPauseMixin {

    @Inject(method = "checkStructure", at = @At("HEAD"), cancellable = true)
    private void gtneverreset$holdFormationDuringRemoval(boolean forceReset, IGregTechTileEntity tile,
        CallbackInfoReturnable<Boolean> callback) {
        if (tile.isServerSide() && ProjectorBuildActions.isFormationHeld((MTEMultiBlockBase) (Object) this))
            callback.setReturnValue(false);
    }
}
