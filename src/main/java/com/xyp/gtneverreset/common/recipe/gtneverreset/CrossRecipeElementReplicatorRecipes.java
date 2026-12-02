package com.xyp.gtneverreset.common.recipe.gtneverreset;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.me.MERecipeFluidStack;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.recipe.RecipeMapBackend;
import gregtech.api.recipe.RecipeMapBackendPropertiesBuilder;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTRecipeConstants;
import gregtech.api.util.GTUtility;

public final class CrossRecipeElementReplicatorRecipes {

    private CrossRecipeElementReplicatorRecipes() {}

    public static void register() {
        FluidStack uuMatter = Materials.UUMatter.getFluid(1);
        if (uuMatter == null) return;

        for (GTRecipe source : RecipeMaps.replicatorRecipes.getAllRecipes()) {
            if (!source.mEnabled || source.mFakeRecipe || source.mInputs.length != 0 || source.mFluidInputs.length != 1)
                continue;
            FluidStack cost = source.mFluidInputs[0];
            if (cost == null || cost.amount <= 0 || !cost.isFluidEqual(uuMatter)) continue;

            GTRecipeBuilder builder = GTValues.RA.stdBuilder()
                .duration(source.mDuration)
                .eut(source.mEUt);
            if (source.mOutputs.length == 1 && source.mFluidOutputs.length == 0) {
                Materials material = source.getMetadata(GTRecipeConstants.MATERIAL);
                if (material == null || source.mOutputs[0] == null) continue;
                ItemStack dust = GTOreDictUnificator.get(OrePrefixes.dust, material, 1);
                if (dust == null) continue;
                builder.itemInputs(GTUtility.copyAmountUnsafe(0, dust))
                    .itemOutputs(source.mOutputs[0].copy())
                    .fluidInputs(cost.copy());
            } else if (source.mOutputs.length == 0 && source.mFluidOutputs.length == 1) {
                FluidStack product = source.mFluidOutputs[0];
                if (product == null || product.amount <= 0 || product.getFluid() == uuMatter.getFluid()) continue;
                FluidStack sample = product.copy();
                sample.amount = 0;
                builder.fluidInputs(cost.copy(), sample)
                    .fluidOutputs(product.copy());
            } else {
                continue;
            }
            builder.addTo(GTNRRecipeMaps.CROSS_RECIPE_ELEMENT_REPLICATOR_RECIPES);
        }
        GTNeverReset.LOG.info(
            "registered {} cross-recipe element replication recipes",
            GTNRRecipeMaps.CROSS_RECIPE_ELEMENT_REPLICATOR_RECIPES.getAllRecipes()
                .size());
    }

    public static boolean hasSample(GTRecipe recipe, ItemStack[] items, FluidStack[] fluids) {
        if (!hasFluidSamples(recipe, fluids, 1)) return false;
        for (GTRecipe.RecipeItemInput needed : recipe.getCachedCombinedItemInputs()) {
            if (needed.inputAmount != 0) continue;
            boolean present = false;
            if (items != null) {
                for (ItemStack item : items) {
                    if (item != null && item.stackSize > 0
                        && needed.matchesRecipe(GTOreDictUnificator.getAssociation(item), item)) {
                        present = true;
                        break;
                    }
                }
            }
            if (!present) return false;
        }
        return true;
    }

    private static boolean hasFluidSamples(GTRecipe recipe, FluidStack[] fluids, long minimumAmount) {
        for (FluidStack needed : recipe.mFluidInputs) {
            if (needed == null || needed.amount != 0) continue;
            boolean present = false;
            if (fluids != null) {
                for (FluidStack fluid : fluids) {
                    if (fluid != null && needed.isFluidEqual(fluid)
                        && MERecipeFluidStack.getAmount(fluid) >= minimumAmount) {
                        present = true;
                        break;
                    }
                }
            }
            if (!present) return false;
        }
        return true;
    }

    public static final class Backend extends RecipeMapBackend {

        public Backend(RecipeMapBackendPropertiesBuilder properties) {
            super(properties);
        }

        @Override
        protected boolean filterFindRecipe(GTRecipe recipe, ItemStack[] items, FluidStack[] fluids,
            ItemStack specialSlot, boolean dontCheckStackSizes) {
            // GT skips zero-amount fluid costs entirely. Require the fluid type even for a cached query, while
            // allowing the zero-amount stack used to restore the recipe identity from a saved recipe lock.
            return hasFluidSamples(recipe, fluids, 0)
                && super.filterFindRecipe(recipe, items, fluids, specialSlot, dontCheckStackSizes);
        }
    }
}
