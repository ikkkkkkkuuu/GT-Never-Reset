package com.xyp.gtneverreset.mixins.late.gregtech.wireless;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import tectech.thing.metaTileEntity.multi.base.TTMultiblockBase;

@Mixin(value = TTMultiblockBase.class, remap = false)
public interface WirelessComputationUsageAccessor {

    @Accessor("eRequiredData")
    long gtnr$getRequiredComputation();

    @Accessor("eAvailableData")
    long gtnr$getAvailableComputation();
}
