package com.xyp.gtneverreset.mixins.late.gregtech.wireless;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyp.gtneverreset.common.wireless.WirelessComputationEndpoint;
import com.xyp.gtneverreset.common.wireless.WirelessComputationNetwork;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;

@Mixin(value = MetaTileEntity.class, remap = false)
public abstract class WirelessComputationRemovalMixin {

    @Inject(method = "onBlockDestroyed", at = @At("HEAD"))
    private void gtnr$removeWirelessComputation(CallbackInfo ci) {
        if (!(this instanceof WirelessComputationEndpoint endpoint) || endpoint.gtnr$computationLink() == null) return;
        IGregTechTileEntity tile = ((MetaTileEntity) (Object) this).getBaseMetaTileEntity();
        if (tile != null && tile.isServerSide()) WirelessComputationNetwork.onRemoved(tile);
    }
}
