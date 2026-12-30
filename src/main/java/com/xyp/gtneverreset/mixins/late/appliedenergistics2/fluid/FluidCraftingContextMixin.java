package com.xyp.gtneverreset.mixins.late.appliedenergistics2.fluid;

import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import com.xyp.gtneverreset.common.me.FluidSubstitution;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEStack;
import appeng.crafting.v2.CraftingContext;

@Mixin(value = CraftingContext.class, remap = false)
public abstract class FluidCraftingContextMixin {

    // AE casts the input array to IAEItemStack[] before simulating the crafting event.
    @ModifyExpressionValue(
        method = "isPatternComplex",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/api/networking/crafting/ICraftingPatternDetails;getAEInputs()[Lappeng/api/storage/data/IAEStack;"),
        require = 1)
    private IAEStack<?>[] gtnr$simulateItemGrid(IAEStack<?>[] inputs,
        @Local(argsOnly = true) ICraftingPatternDetails pattern) {
        return FluidSubstitution.hasFluids(pattern) ? pattern.getInputs() : inputs;
    }

    @WrapOperation(
        method = "simulateComplexCrafting",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/util/Platform;getContainerItem(Lnet/minecraft/item/ItemStack;)Lnet/minecraft/item/ItemStack;"),
        require = 1)
    private ItemStack gtnr$skipVirtualRemainder(ItemStack input, Operation<ItemStack> original,
        @Local(argsOnly = true) ICraftingPatternDetails pattern, @Local(name = "i") int slot) {
        if (ItemStack.areItemStacksEqual(input, FluidSubstitution.originalContainer(pattern, slot))) return null;
        return original.call(input);
    }
}
