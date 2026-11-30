package com.xyp.gtneverreset.mixins.late.gregtech.wireless;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyp.gtneverreset.common.wireless.WirelessComputationEndpoint;
import com.xyp.gtneverreset.common.wireless.WirelessComputationNetwork;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import tectech.mechanics.dataTransport.QuantumDataPacket;
import tectech.thing.metaTileEntity.hatch.MTEHatchDataInput;

@Mixin(value = MTEHatchDataInput.class, remap = false)
public abstract class WirelessComputationInputMixin implements WirelessComputationEndpoint {

    @Unique
    private boolean gtnr$applyingComputation;

    @Shadow
    public abstract void setContents(QuantumDataPacket packet);

    @Shadow
    protected abstract void updateComputationHistory(long value);

    @Override
    public void gtnr$receiveComputation(QuantumDataPacket packet) {
        gtnr$applyingComputation = true;
        try {
            setContents(packet);
        } finally {
            gtnr$applyingComputation = false;
        }
        if (packet == null) updateComputationHistory(0);
        IGregTechTileEntity tile = ((MTEHatchDataInput) (Object) this).getBaseMetaTileEntity();
        boolean active = packet != null;
        if (tile != null && tile.isServerSide() && tile.isActive() != active) tile.setActive(active);
    }

    @Inject(method = "setContents", at = @At("HEAD"), cancellable = true)
    private void gtnr$rejectWiredComputation(QuantumDataPacket packet, CallbackInfo ci) {
        if (gtnr$applyingComputation || gtnr$computationLink() == null) return;
        IGregTechTileEntity tile = ((MTEHatchDataInput) (Object) this).getBaseMetaTileEntity();
        if (tile != null && WirelessComputationNetwork.isBound(tile)) ci.cancel();
    }
}
