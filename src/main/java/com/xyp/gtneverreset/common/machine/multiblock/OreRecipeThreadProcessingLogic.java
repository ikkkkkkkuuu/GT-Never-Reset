package com.xyp.gtneverreset.common.machine.multiblock;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nonnull;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.OreProcessingRecipes;
import com.xyp.gtneverreset.mixins.late.gregtech.RecipeMapLookupAccessor;

import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SingleRecipeCheck;
import gregtech.api.recipe.lookup.GTRecipeLookup;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.api.util.GTUtility.ItemId;
import gregtech.api.util.ParallelHelper;

public final class OreRecipeThreadProcessingLogic extends RecipeThreadProcessingLogic {

    private boolean sawCandidate;
    private Map<ItemId, GTRecipe> processableOres;
    private GTRecipeLookup oreLookup;

    @Override
    public void setRecipeFillPassActive(boolean active) {
        processableOres = active ? new HashMap<>() : null;
        oreLookup = null;
    }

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
        if (processableOres != null) {
            // GT replaces the lookup when recipes are removed, cleared or re-initialized.
            var lookup = ((RecipeMapLookupAccessor) map.getBackend()).gtnr$getRecipeLookup();
            if (oreLookup != lookup) {
                processableOres.clear();
                oreLookup = lookup;
            }
        }
        List<ItemStack> outputs = null;
        for (ItemStack input : inputItems) {
            if (input == null || input.stackSize <= 0 || GTUtility.isAnyIntegratedCircuit(input)) continue;
            if (isProcessableOre(map, input)) continue;
            if (outputs == null) outputs = new ArrayList<>();
            outputs.add(input.copy());
            input.stackSize = 0;
        }
        if (outputs == null) return super.processRecipe();
        // Use the existing input transaction and persistent output ledger for the entire batch.
        outputItems = outputs.toArray(new ItemStack[0]);
        outputFluids = null;
        calculatedEut = 0;
        duration = 1;
        calculatedParallels = 1;
        return CheckRecipeResultRegistry.SUCCESSFUL;
    }

    private boolean isProcessableOre(RecipeMap<?> map, ItemStack input) {
        ItemId key = null;
        if (processableOres != null) {
            key = ItemId.createNoCopy(input);
            GTRecipe known = processableOres.get(key);
            if (known != null && known.mEnabled && !known.mFakeRecipe) return true;
        }
        // Ignore quantities only for passthrough classification. GT validates and consumes the actual recipe.
        GTRecipe found = map.findRecipeQuery()
            .items(input)
            .notUnificated(true)
            .dontCheckStackSizes(true)
            .find();
        // Cache only positive matches so a new or newly enabled recipe is visible in the same pass.
        // Addons can override the input predicate; only the ordinary GT recipe has a stable match here.
        if (key != null && found != null && found.getClass() == GTRecipe.class) {
            processableOres.put(input.hasTagCompound() ? ItemId.create(input) : key, found);
        }
        return found != null;
    }
}
