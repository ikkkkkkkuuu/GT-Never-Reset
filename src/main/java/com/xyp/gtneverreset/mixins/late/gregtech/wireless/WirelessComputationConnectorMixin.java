package com.xyp.gtneverreset.mixins.late.gregtech.wireless;

import java.util.Objects;
import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;

import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyp.gtneverreset.common.wireless.WirelessComputationEndpoint;
import com.xyp.gtneverreset.common.wireless.WirelessComputationNetwork;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import tectech.mechanics.dataTransport.DataPacket;
import tectech.thing.metaTileEntity.hatch.MTEHatchDataConnector;
import tectech.thing.metaTileEntity.hatch.MTEHatchDataInput;
import tectech.thing.metaTileEntity.hatch.MTEHatchDataOutput;

@Mixin(value = MTEHatchDataConnector.class, remap = false)
public abstract class WirelessComputationConnectorMixin<T extends DataPacket<?>>
    implements WirelessComputationEndpoint {

    @Unique
    private static final String GTNR_COMPUTATION_LINK = "GTNRWirelessComputation";

    @Shadow
    public T q;

    @Unique
    private UUID gtnr$computationLink;

    @Override
    public UUID gtnr$computationLink() {
        return gtnr$computationLink;
    }

    @Override
    public void gtnr$setComputationLink(UUID id) {
        if (Objects.equals(gtnr$computationLink, id) || !gtnr$isOpticalComputationConnector()) return;
        gtnr$computationLink = id;
        gtnr$receiveComputation(null);
        q = null;
    }

    // The native transfer tick reaches this field check even when a connector has no packet.
    @Inject(
        method = "onPostTick",
        at = @At(
            value = "FIELD",
            target = "Ltectech/thing/metaTileEntity/hatch/MTEHatchDataConnector;q:Ltectech/mechanics/dataTransport/DataPacket;",
            opcode = Opcodes.GETFIELD),
        cancellable = true)
    private void gtnr$observeWirelessConnector(IGregTechTileEntity tile, long tick, CallbackInfo ci) {
        if (gtnr$computationLink == null) return;
        if ((Object) this instanceof MTEHatchDataInput && WirelessComputationNetwork.observe(tile)) ci.cancel();
        else if ((Object) this instanceof MTEHatchDataOutput && q == null) WirelessComputationNetwork.offer(tile, null);
    }

    @Inject(method = "saveNBTData", at = @At("RETURN"))
    private void gtnr$saveComputationLink(NBTTagCompound tag, CallbackInfo ci) {
        if (gtnr$computationLink == null) return;
        var tile = ((MTEHatchDataConnector<?>) (Object) this).getBaseMetaTileEntity();
        if (tile != null && tile.getWorld() != null
            && tile.isServerSide()
            && WirelessComputationNetwork.get() != null
            && !WirelessComputationNetwork.isBound(tile)) {
            tag.removeTag(GTNR_COMPUTATION_LINK);
            return;
        }
        tag.setString(GTNR_COMPUTATION_LINK, gtnr$computationLink.toString());
        // GregTech persists wired packets under eDATA. A wireless allocation only lives in its current round.
        tag.removeTag("eDATA");
    }

    @Inject(method = "loadNBTData", at = @At("RETURN"))
    private void gtnr$loadComputationLink(NBTTagCompound tag, CallbackInfo ci) {
        gtnr$computationLink = null;
        if (!gtnr$isOpticalComputationConnector() || !tag.hasKey(GTNR_COMPUTATION_LINK)) return;
        try {
            gtnr$computationLink = UUID.fromString(tag.getString(GTNR_COMPUTATION_LINK));
            q = null;
        } catch (IllegalArgumentException ignored) {}
    }

    @Unique
    private boolean gtnr$isOpticalComputationConnector() {
        Class<?> type = getClass();
        return type == MTEHatchDataInput.class || type == MTEHatchDataOutput.class;
    }
}
