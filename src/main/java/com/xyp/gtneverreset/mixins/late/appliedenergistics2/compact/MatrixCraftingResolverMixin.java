package com.xyp.gtneverreset.mixins.late.appliedenergistics2.compact;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.xyp.gtneverreset.common.me.DireCraftingPatternDetails;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.crafting.v2.resolvers.CraftableItemResolver;

@Mixin(value = CraftableItemResolver.class, remap = false)
public abstract class MatrixCraftingResolverMixin {

    /**
     * Keep one runnable attempt and one queued attempt for each Matrix recipe. AE uses the queued attempt
     * when deciding whether a parent request can still be fulfilled without simulating missing items.
     */
    @ModifyExpressionValue(
        method = "provideCraftingRequestResolvers",
        at = { @At(value = "FIELD", target = "Lappeng/crafting/v2/CraftingRequest;remainingToProcess:J", ordinal = 1),
            @At(value = "FIELD", target = "Lappeng/crafting/v2/CraftingRequest;remainingToProcess:J", ordinal = 2) },
        require = 2)
    private long gtnr$limitInitialMatrixAttempts(long requestedItems,
        @Local(name = "pattern") ICraftingPatternDetails pattern) {
        return pattern instanceof DireCraftingPatternDetails ? Math.min(requestedItems, 2) : requestedItems;
    }
}
