package com.xyp.gtneverreset.mixins.late.gregtech.wireless;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import gtnhintergalactic.tile.multi.elevator.TileEntitySpaceElevator;
import gtnhintergalactic.tile.multi.elevatormodules.TileEntityModuleBase;

@Mixin(value = TileEntityModuleBase.class, remap = false)
public interface WirelessComputationModuleAccessor {

    @Accessor("parent")
    TileEntitySpaceElevator gtnr$getParentElevator();
}
