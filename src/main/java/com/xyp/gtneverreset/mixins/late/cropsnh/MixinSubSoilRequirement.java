package com.xyp.gtneverreset.mixins.late.cropsnh;

import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.gtnewhorizon.cropsnh.api.ISeedData;
import com.gtnewhorizon.cropsnh.farming.requirements.SubSoilRequirement;
import com.xyp.gtneverreset.common.machine.multiblock.MixedIndustrialFarmController;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;

@Mixin(value = SubSoilRequirement.class, remap = false)
public abstract class MixinSubSoilRequirement {

    // Both CropsNH's private first-crop check and the remaining crops use this machine-only overload.
    @Inject(
        method = "canGrow(Lcom/gtnewhorizon/cropsnh/api/ISeedData;Lgregtech/api/interfaces/tileentity/IGregTechTileEntity;[Lnet/minecraft/item/ItemStack;)Z",
        at = @At("HEAD"),
        cancellable = true,
        require = 1)
    private void gtneverreset$ignoreMixedFarmSubSoil(ISeedData seed, IGregTechTileEntity tile, ItemStack[] catalysts,
        CallbackInfoReturnable<Boolean> cir) {
        if (tile != null && tile.getMetaTileEntity() instanceof MixedIndustrialFarmController) {
            cir.setReturnValue(true);
        }
    }
}
