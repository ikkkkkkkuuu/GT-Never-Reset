package com.xyp.gtneverreset.mixins.late.gregtech.wireless;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyp.gtneverreset.common.wireless.WirelessComputationEndpoint;
import com.xyp.gtneverreset.common.wireless.WirelessComputationNetwork;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import tectech.mechanics.dataTransport.QuantumDataPacket;
import tectech.thing.metaTileEntity.hatch.MTEHatchDataOutput;

@Mixin(value = MTEHatchDataOutput.class, remap = false)
public abstract class WirelessComputationOutputMixin {

    @Shadow
    private long history;

    @Inject(method = "moveAround", at = @At("HEAD"), cancellable = true)
    private void gtnr$forwardWirelessComputation(IGregTechTileEntity tile, CallbackInfo ci) {
        MTEHatchDataOutput hatch = (MTEHatchDataOutput) (Object) this;
        if (((WirelessComputationEndpoint) hatch).gtnr$computationLink() == null) return;
        QuantumDataPacket packet = hatch.q;
        if (!WirelessComputationNetwork.offer(tile, packet)) return;
        history = packet == null ? 0 : packet.getContent();
        hatch.q = null;
        ci.cancel();
    }
}
