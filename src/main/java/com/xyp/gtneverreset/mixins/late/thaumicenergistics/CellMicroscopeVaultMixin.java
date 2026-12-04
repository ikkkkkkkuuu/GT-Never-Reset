package com.xyp.gtneverreset.mixins.late.thaumicenergistics;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.tileentity.TileEntity;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyp.gtneverreset.compat.thaumicenergistics.VaultMicroscopeScan;

import thaumcraft.common.items.relics.ItemThaumometer;
import thaumicenergistics.common.items.ItemCellMicroscope;

@Mixin(value = ItemCellMicroscope.class, remap = false)
public abstract class CellMicroscopeVaultMixin extends ItemThaumometer {

    @Redirect(
        method = "findScanTarget",
        at = @At(value = "CONSTANT", args = "classValue=appeng/api/storage/ICellContainer"))
    private boolean gtnr$allowsVaultTarget(Object tile, Class<?> cellContainer) {
        return cellContainer.isInstance(tile) || VaultMicroscopeScan.isVaultTarget(tile);
    }

    @Inject(method = "doScan", at = @At("HEAD"), cancellable = true)
    private void gtnr$scanVault(EntityPlayer player, @Coerce Object target, CallbackInfo ci) {
        TileEntity tile = ((CellMicroscopeScanTargetAccessor) target).gtnr$getTile();
        if (!VaultMicroscopeScan.isVaultTarget(tile)) return;
        ci.cancel();
        if (player instanceof EntityPlayerMP serverPlayer) {
            VaultMicroscopeScan
                .scan(serverPlayer, tile, getMovingObjectPositionFromPlayer(player.worldObj, player, true));
        }
    }
}
