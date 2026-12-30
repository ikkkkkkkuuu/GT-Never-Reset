package com.xyp.gtneverreset.mixins.late.appliedenergistics2.fluid;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraftforge.common.util.ForgeDirection;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.common.me.FluidSubstitution;

import appeng.api.implementations.tiles.ICraftingMachine;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.helpers.DualityInterface;
import appeng.tile.crafting.TileMolecularAssembler;

@Mixin(value = DualityInterface.class, remap = false)
public abstract class FluidInterfaceDispatchMixin {

    @Shadow
    private boolean isFluidInterface;

    @WrapOperation(
        method = "pushPattern",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/api/implementations/tiles/ICraftingMachine;pushPattern(Lappeng/api/networking/crafting/ICraftingPatternDetails;Lnet/minecraft/inventory/InventoryCrafting;Lnet/minecraftforge/common/util/ForgeDirection;)Z"),
        require = 1)
    private boolean gtnr$dispatchFluidPattern(ICraftingMachine target, ICraftingPatternDetails pattern,
        InventoryCrafting table, ForgeDirection side, Operation<Boolean> original) {
        if (!isFluidInterface && target instanceof TileMolecularAssembler && FluidSubstitution.hasFluids(pattern)) {
            return false;
        }
        return original.call(target, pattern, table, side);
    }
}
