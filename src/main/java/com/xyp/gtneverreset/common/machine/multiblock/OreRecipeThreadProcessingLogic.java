package com.xyp.gtneverreset.common.machine.multiblock;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nonnull;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.OreProcessingRecipes;

import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SingleRecipeCheck;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.api.util.ParallelHelper;

public final class OreRecipeThreadProcessingLogic extends RecipeThreadProcessingLogic {

    private boolean sawCandidate;

    @Override
    public void prepareRecipe(long power) {
        super.prepareRecipe(power);
        sawCandidate = false;
    }

    @Override
    public boolean shouldRetryWithMorePower(CheckRecipeResult result) {
        // Ore lookup and passthrough classification are independent of power. A larger share can only help after
        // a candidate reached validation. Preserve non-lookup failures from the controller and its hatches.
        return sawCandidate || result != CheckRecipeResultRegistry.NO_RECIPE;
    }

    @Override
    @Nonnull
    protected CheckRecipeResult validateRecipe(@Nonnull GTRecipe recipe) {
        sawCandidate = true;
        return super.validateRecipe(recipe);
    }

    @Override
    @Nonnull
    protected ParallelHelper createParallelHelper(@Nonnull GTRecipe recipe) {
        ParallelHelper helper = super.createParallelHelper(recipe);
        if (!(machine instanceof LargeOreProcessor)) return helper;
        ItemStack controllerSlot = ((LargeOreProcessor) machine).getControllerSlot();
        if (controllerSlot == null || controllerSlot.getItem() != Items.ender_pearl) return helper;

        GTRecipe filtered = OreProcessingRecipes.withoutHostRock(recipe);
        if (filtered == recipe) return helper;
        if (isRecipeLocked && recipeLockableMachine != null && recipeLockableMachine.getSingleRecipeCheck() == null) {
            RecipeMap<?> map = recipeLockableMachine.getRecipeMap();
            if (map != null) {
                // Save the registered recipe when the lock is first acquired. The pearl only changes its outputs.
                helper.setRecipeLocked(null, false)
                    .setInputConsumer((ignored, runs, fluids, items) -> {
                        if (runs <= 0) return;
                        if (recipeLockableMachine.getSingleRecipeCheck() == null) {
                            SingleRecipeCheck.Builder lock = SingleRecipeCheck.builder(map)
                                .setBefore(items, fluids);
                            recipe.consumeInput(1, fluids, items);
                            recipeLockableMachine.setSingleRecipeCheck(
                                lock.setAfter(items, fluids)
                                    .setRecipe(recipe)
                                    .build());
                            runs--;
                        }
                        recipe.consumeInput(runs, fluids, items);
                    });
            }
        }
        return helper.setRecipe(filtered);
    }

    @Override
    @Nonnull
    protected CheckRecipeResult processRecipe() {
        RecipeMap<?> map = getCurrentRecipeMap();
        if (map != GTNRRecipeMaps.ORE_PROCESSING_RECIPES || inputItems == null) return super.processRecipe();
        List<ItemStack> outputs = new ArrayList<>();
        for (ItemStack input : inputItems) {
            if (input == null || input.stackSize <= 0 || GTUtility.isAnyIntegratedCircuit(input)) continue;
            // Classification must not depend on available power, parallel limits or the selected recipe lock.
            if (map.findRecipeQuery()
                .items(input)
                .notUnificated(true)
                .dontCheckStackSizes(true)
                .find() != null) continue;
            outputs.add(input.copy());
            input.stackSize = 0;
        }
        if (outputs.isEmpty()) return super.processRecipe();
        // Use the existing input transaction and persistent output ledger for the entire batch.
        outputItems = outputs.toArray(new ItemStack[0]);
        outputFluids = null;
        calculatedEut = 0;
        duration = 1;
        calculatedParallels = 1;
        return CheckRecipeResultRegistry.SUCCESSFUL;
    }
}
