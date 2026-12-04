package com.xyp.gtneverreset.mixins.late.thaumicenergistics;

import net.minecraft.tileentity.TileEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(targets = "thaumicenergistics.common.items.ItemCellMicroscope$ScanTarget", remap = false)
public interface CellMicroscopeScanTargetAccessor {

    @Accessor("tile")
    TileEntity gtnr$getTile();
}
