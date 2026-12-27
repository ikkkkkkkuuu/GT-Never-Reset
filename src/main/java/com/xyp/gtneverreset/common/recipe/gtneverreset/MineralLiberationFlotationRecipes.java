package com.xyp.gtneverreset.common.recipe.gtneverreset;

import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;

import gregtech.api.enums.GTValues;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.GTRecipe_WithAlt;
import gregtech.api.util.GTUtility;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;

public final class MineralLiberationFlotationRecipes {

    private MineralLiberationFlotationRecipes() {}

    public static void register() {
        ItemStack aluminaBall = GregtechItemList.Milling_Ball_Alumina.get(0);
        var flotationRecipes = RecipeMaps.flotationCellRecipes.getAllRecipes()
            .stream()
            .filter(
                recipe -> canCombine(recipe) && recipe.mOutputs.length == 0
                    && recipe.mFluidInputs.length == 1
                    && recipe.mFluidOutputs.length == 1)
            .toList();
        for (GTRecipe mill : RecipeMaps.millingRecipes.getAllRecipes()) {
            if (!canCombine(mill) || mill.mInputs.length != 3
                || mill.mOutputs.length != 1
                || mill.mFluidInputs.length != 0
                || mill.mFluidOutputs.length != 0
                || !GTUtility.isStackValid(mill.mInputs[0])
                || mill.mInputs[0].stackSize == 0
                || !GTUtility.isStackValid(mill.mOutputs[0])
                || !GTUtility.areStacksEqual(mill.mInputs[1], aluminaBall)
                || !GTUtility.isAnyIntegratedCircuit(mill.mInputs[2])) continue;
            for (GTRecipe flotation : flotationRecipes) combine(mill, flotation);
        }
    }

    private static boolean canCombine(GTRecipe recipe) {
        return recipe.mEnabled && !recipe.mFakeRecipe
            && !recipe.mHidden
            && recipe.mSpecialItems == null
            && recipe.mSpecialValue == 0
            && recipe.mDuration > 0
            && recipe.mEUt > 0
            && recipe.mInputChances == null
            && recipe.mOutputChances == null
            && recipe.mFluidInputChances == null
            && recipe.mFluidOutputChances == null;
    }

    private static void combine(GTRecipe mill, GTRecipe flotation) {
        ItemStack milled = mill.mOutputs[0];
        // One flotation batch may use several stacks of the same milled ore. Netherrack needs no solid reagent.
        int required = 0;
        ItemStack reagent = null;
        for (ItemStack input : flotation.mInputs) {
            if (!GTUtility.isStackValid(input)) return;
            if (GTUtility.areStacksEqual(input, milled)) required += input.stackSize;
            else if (reagent == null) reagent = input;
            else return;
        }
        if (required <= 0 || milled.stackSize <= 0 || required % milled.stackSize != 0) return;
        int batches = required / milled.stackSize;
        ItemStack[] feeds = scaledFeeds(mill, batches);
        for (int i = 0; i < feeds.length; i++) {
            var builder = GTValues.RA.stdBuilder();
            // GT displays the whole array in NEI, but only matches its first stack without an ore dictionary ID.
            // Register the remaining rocks separately, keeping each yield group on a single NEI page.
            if (i == 0 && feeds.length > 1) {
                builder.itemInputs(reagent == null ? new Object[] { feeds } : new Object[] { feeds, reagent.copy() });
            } else {
                if (i > 0) builder.hidden();
                if (reagent == null) builder.itemInputsUnified(feeds[i]);
                else builder.itemInputsUnified(feeds[i], reagent.copy());
            }
            builder.fluidInputs(flotation.mFluidInputs[0].copy())
                .fluidOutputs(flotation.mFluidOutputs[0].copy())
                .duration(mill.mDuration * batches + flotation.mDuration)
                .eut(Math.max(mill.mEUt, flotation.mEUt))
                .addTo(GTNRRecipeMaps.mineralLiberationFlotationRecipes);
        }
    }

    private static ItemStack[] scaledFeeds(GTRecipe mill, int batches) {
        if (mill instanceof GTRecipe_WithAlt alt && alt.getAltRepresentativeInput(0) instanceof ItemStack[]choices) {
            for (ItemStack choice : choices) choice.stackSize *= batches;
            return choices;
        }
        return new ItemStack[] { GTUtility.copyAmountUnsafe(mill.mInputs[0].stackSize * batches, mill.mInputs[0]) };
    }
}
