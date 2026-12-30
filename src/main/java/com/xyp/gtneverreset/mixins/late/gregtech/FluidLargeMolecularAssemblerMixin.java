package com.xyp.gtneverreset.mixins.late.gregtech;

import net.minecraft.inventory.InventoryCrafting;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.sugar.Local;
import com.xyp.gtneverreset.common.me.FluidSubstitution;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import gregtech.common.tileentities.machines.multi.MTELargeMolecularAssembler;

@Mixin(value = MTELargeMolecularAssembler.class, remap = false)
public abstract class FluidLargeMolecularAssemblerMixin {

    @WrapMethod(method = "pushPattern")
    private boolean gtnr$matchFluidIngredients(ICraftingPatternDetails pattern, InventoryCrafting table,
        Operation<Boolean> original) {
        InventoryCrafting grid = FluidSubstitution.restoreContainers(pattern, table);
        return grid != null && original.call(pattern, grid);
    }

    // Let GT fire its crafting event and enqueue the job. Only virtual ingredients have no physical remainder.
    @Inject(
        method = "lambda$pushPattern$0",
        at = @At(value = "INVOKE", target = "Ljava/util/stream/IntStream;range(II)Ljava/util/stream/IntStream;"),
        require = 1)
    private void gtnr$excludeVirtualContainers(CallbackInfoReturnable<Boolean> cir,
        @Local(argsOnly = true) ICraftingPatternDetails pattern, @Local(argsOnly = true) InventoryCrafting grid) {
        FluidSubstitution.clearVirtualContainers(pattern, grid);
    }
}
