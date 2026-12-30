package com.xyp.gtneverreset.mixins.late.appliedenergistics2.fluid;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.api.mixinHelper.FluidSubstitutionToggle;
import com.xyp.gtneverreset.common.me.FluidSubstitution;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.parts.IPatternTerminal;
import appeng.api.storage.data.IAEStack;
import appeng.helpers.PatternHelper;

@Mixin(value = IPatternTerminal.class, remap = false)
public interface FluidPatternLoadMixin {

    @WrapOperation(
        method = "loadPatternFromItem",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/api/networking/crafting/ICraftingPatternDetails;getAEInputs()[Lappeng/api/storage/data/IAEStack;"))
    private IAEStack<?>[] gtnr$restoreCraftingItems(ICraftingPatternDetails details,
        Operation<IAEStack<?>[]> original) {
        if (details instanceof PatternHelper && details.isCraftable()) {
            if (this instanceof FluidSubstitutionToggle toggle) {
                toggle.gtnr$setSubstituteFluids(
                    details.getPattern()
                        .getTagCompound()
                        .getBoolean(FluidSubstitution.KEY));
            }
            // Editors need the exact container, including NBT, even when the CPU requests its contents.
            if (FluidSubstitution.hasFluids(details)) return details.getInputs();
        }
        return original.call(details);
    }
}
