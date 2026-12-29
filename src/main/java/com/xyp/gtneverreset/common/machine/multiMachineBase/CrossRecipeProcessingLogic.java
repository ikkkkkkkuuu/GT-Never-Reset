package com.xyp.gtneverreset.common.machine.multiMachineBase;

import java.util.Arrays;
import java.util.stream.Stream;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.api.me.RecipeMapPatternInventory;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeCandidateCache;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask.OverclockSettings;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.PatternRecipeOutputs;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility.FluidId;
import gregtech.api.util.GTUtility.ItemId;
import gregtech.api.util.OverclockCalculator;
import gregtech.api.util.ParallelHelper;
import gregtech.common.tileentities.machines.IDualInputInventoryWithPattern;
import gregtech.common.tileentities.machines.MTEHatchCraftingInputME;

public class CrossRecipeProcessingLogic extends RecipeThreadProcessingLogic {

    private final CrossRecipeMultiblockBase<?> controller;
    private ICraftingPatternDetails pattern;
    private RecipeMap<?> patternRecipeMap;
    private GTRecipe matchedPatternRecipe;
    private OverclockSettings overclockSettings;

    public CrossRecipeProcessingLogic(CrossRecipeMultiblockBase<?> controller) {
        this.controller = controller;
    }

    @Override
    public boolean tryCachePossibleRecipesFromPattern(IDualInputInventoryWithPattern inventory) {
        resetPatternInventory();
        pattern = null;
        patternRecipeMap = null;
        String requestedMap = inventory instanceof RecipeMapPatternInventory mapped ? mapped.getRecipeMapName() : null;
        if (requestedMap != null) {
            RecipeMap<?> requested = PatternRecipeMap.resolve(requestedMap);
            if (requested == null || !controller.getAvailableRecipeMaps()
                .contains(requested)) return false;
            patternRecipeMap = requested;
        }
        pattern = inventory instanceof SuperMTEHatchCraftingInputME.PatternSlot<?>slot ? slot.getPatternDetails()
            : inventory instanceof MTEHatchCraftingInputME.PatternSlot<?>slot ? slot.getPatternDetails() : null;
        // Match current accumulated inputs, including virtual tools and fractional AE deliveries.
        // The native input-only cache cannot distinguish recipes with identical inputs in different maps.
        return true;
    }

    @Override
    @Nonnull
    protected CheckRecipeResult processRecipe() {
        overclockSettings = null;
        try (var scope = pattern == null ? null
            : RecipeCandidateCache
                .matchPatternOutput(patternRecipeMap == null ? controller.getRecipeMap() : patternRecipeMap, pattern)) {
            return super.processRecipe();
        } finally {
            pattern = null;
            patternRecipeMap = null;
            matchedPatternRecipe = null;
            resetPatternInventory();
            controller.setProcessingRecipeMap(null);
        }
    }

    @Override
    @Nonnull
    protected CheckRecipeResult applyRecipe(@Nonnull GTRecipe recipe, @Nonnull ParallelHelper helper,
        @Nonnull OverclockCalculator calculator, @Nonnull CheckRecipeResult result) {
        CheckRecipeResult applied = super.applyRecipe(recipe, helper, calculator, result);
        // GT batch mode may queue extra crafts behind a smaller set of simultaneous parallels.
        if (applied.wasSuccessful() && controller.supportsRunningThreadOverclock()
            && recipe.mEUt > 0
            && getDuration() > 1
            && helper.getDurationMultiplierDouble() == 1D
            && euModifier > 0
            && overClockPowerIncrease >= 1
            && overClockTimeReduction > 1) {
            overclockSettings = new OverclockSettings(
                recipe.mEUt,
                recipe.mDuration,
                euModifier,
                speedBoost,
                overClockPowerIncrease,
                overClockTimeReduction);
        }
        return applied;
    }

    @Override
    protected OverclockSettings getThreadOverclockSettings() {
        return overclockSettings;
    }

    @Override
    @Nonnull
    protected ParallelHelper createParallelHelper(@Nonnull GTRecipe recipe) {
        ParallelHelper helper = super.createParallelHelper(recipe);
        if (pattern == null || recipe.mAltFluidInputs == null || inputFluids == null || inputFluids.length == 0)
            return helper;
        // GT otherwise picks the coolant with the largest available batch, even if AE delivered a different one.
        // Filter only this candidate's inputs so a later recipe can still use the full set of shared supplies.
        var declared = pattern.getCondensedAEInputs();
        FluidStack[] filtered = null;
        int kept = 0;
        for (FluidStack offered : inputFluids) {
            if (offered != null && replacesOrderedFluid(offered, recipe.mAltFluidInputs, declared)) {
                if (filtered == null) filtered = inputFluids.clone();
            } else {
                if (filtered != null) filtered[kept] = offered;
                kept++;
            }
        }
        return filtered == null ? helper : helper.setFluidInputs(Arrays.copyOf(filtered, kept));
    }

    private static boolean replacesOrderedFluid(FluidStack offered, FluidStack[][] alternatives,
        IAEStack<?>[] declared) {
        if (declared == null) return false;
        for (var input : declared) {
            if (input instanceof IAEFluidStack fluid && offered.isFluidEqual(fluid.getFluidStack())) return false;
        }
        for (var group : alternatives) {
            if (group == null || group.length < 2) continue;
            boolean includesOffer = false, includesOrder = false;
            for (FluidStack option : group) {
                if (option == null || option.amount <= 0) continue;
                includesOffer |= option.isFluidEqual(offered);
                for (var input : declared) {
                    if (input instanceof IAEFluidStack fluid && option.isFluidEqual(fluid.getFluidStack()))
                        includesOrder = true;
                }
            }
            if (includesOffer && includesOrder) return true;
        }
        return false;
    }

    @Override
    @Nonnull
    protected Stream<GTRecipe> findRecipeMatches(@Nullable RecipeMap<?> selected) {
        if (patternRecipeMap == null && controller.searchesAllRecipeMaps()) {
            Stream<GTRecipe> matches = Stream.empty();
            for (RecipeMap<?> map : controller.getAvailableRecipeMaps()) {
                matches = Stream.concat(matches, matchesInMap(map));
            }
            return matches;
        }
        RecipeMap<?> map = patternRecipeMap == null ? selected : patternRecipeMap;
        return map == null ? Stream.empty() : matchesInMap(map);
    }

    private Stream<GTRecipe> matchesInMap(RecipeMap<?> map) {
        Stream<GTRecipe> query = queryRecipes(map, pattern);
        if (pattern == null) return query.peek(recipe -> controller.setProcessingRecipeMap(map));
        // A pattern is an explicit ingredient list, so an output-only match must not run a recipe that ignores some
        // of those ingredients and produce the output while leaving them behind.
        return query.filter(recipe -> {
            controller.setProcessingRecipeMap(map);
            if (!matchesPatternQuantities(recipe)) return false;
            matchedPatternRecipe = recipe;
            return true;
        });
    }

    protected Stream<GTRecipe> queryRecipes(RecipeMap<?> map, @Nullable ICraftingPatternDetails pattern) {
        return map.findRecipeQuery()
            .items(inputItems)
            .fluids(inputFluids)
            .specialSlot(specialSlotItem)
            .findAll();
    }

    /**
     * The advertised outputs determine the recipe batch size. Validate the quantities of the declared inputs
     * against that same batch size. Other inputs can still come from the machine's shared supplies.
     */
    private boolean matchesPatternQuantities(GTRecipe recipe) {
        IAEStack<?>[] outputs = pattern.getCondensedAEOutputs();
        if (outputs == null || outputs.length == 0) return false;
        // A single slot of the advertised type has only one possible positive yield, even for chance outputs.
        // Multiple slots may condense into one AE stack and still need the full subset check below.
        if (outputs.length == 1 && outputs[0] != null) {
            long amount = outputs[0].getStackSize();
            if (amount <= 0) return false;
            if (outputs[0] instanceof IAEItemStack item && recipe.mOutputs != null && recipe.mOutputs.length == 1) {
                ItemStack product = recipe.mOutputs[0];
                return product != null && product.stackSize > 0
                    && amount % product.stackSize == 0
                    && ItemId.createNoCopy(item.getItemStack())
                        .equals(ItemId.createNoCopy(product))
                    && matchesPatternInputs(recipe, amount / product.stackSize);
            }
            if (outputs[0] instanceof IAEFluidStack fluid && recipe.mFluidOutputs != null
                && recipe.mFluidOutputs.length == 1) {
                FluidStack product = recipe.mFluidOutputs[0];
                return product != null && product.amount > 0
                    && amount % product.amount == 0
                    && FluidId.create(fluid.getFluidStack())
                        .equals(FluidId.create(product))
                    && matchesPatternInputs(recipe, amount / product.amount);
            }
        }
        PatternRecipeOutputs declared = new PatternRecipeOutputs();
        for (IAEStack<?> output : outputs) {
            if (output == null || output.getStackSize() <= 0) continue;
            if (output instanceof IAEItemStack item) declared.add(item.getItemStack(), output.getStackSize());
            else if (output instanceof IAEFluidStack fluid) declared.add(fluid.getFluidStack(), output.getStackSize());
            else return false;
        }
        return declared.matches(recipe, batches -> matchesPatternInputs(recipe, batches));
    }

    private boolean matchesPatternInputs(GTRecipe recipe, long batches) {
        IAEStack<?>[] inputs = pattern.getCondensedAEInputs();
        if (inputs == null || inputs.length == 0) return true;
        PatternInput<ItemStack> items = null;
        PatternInput<FluidStack> fluids = null;
        // Prepend in reverse to keep AE's tie-breaking order without allocating extra lists for each candidate.
        for (int i = inputs.length - 1; i >= 0; i--) {
            IAEStack<?> stack = inputs[i];
            if (stack == null || stack.getStackSize() <= 0) continue;
            if (stack instanceof IAEItemStack item)
                items = new PatternInput<>(item.getItemStack(), stack, batches, items);
            else if (stack instanceof IAEFluidStack fluid)
                fluids = new PatternInput<>(fluid.getFluidStack(), stack, batches, fluids);
            else return false;
        }
        return matchesItemAmounts(recipe, items) && matchesFluidAmounts(recipe, fluids);
    }

    private static boolean matchesItemAmounts(GTRecipe recipe, PatternInput<ItemStack> items) {
        if (items == null) return true;
        for (GTRecipe.RecipeItemInput required : recipe.getCachedCombinedItemInputs()) {
            long remaining = required.inputAmount;
            boolean declared = false;
            for (var item = items; item != null; item = item.next) {
                if (!required.matchesRecipe(GTOreDictUnificator.getAssociation(item.type), item.type)) continue;
                if (required.inputAmount == 0) {
                    item.catalyst = true;
                    continue;
                }
                if (item.fractional) return false;
                item.consumed = true;
                declared = true;
                long consumed = Math.min(item.amount, remaining);
                remaining -= consumed;
                item.amount -= consumed;
            }
            if (declared && remaining != 0) return false;
        }
        return items.allSatisfied();
    }

    private static boolean matchesFluidAmounts(GTRecipe recipe, PatternInput<FluidStack> fluids) {
        if (fluids == null) return true;
        if (recipe.mFluidInputs == null) return false;
        for (int i = 0; i < recipe.mFluidInputs.length; i++) {
            FluidStack[] alternatives = recipe.mAltFluidInputs != null && i < recipe.mAltFluidInputs.length
                && recipe.mAltFluidInputs[i] != null ? recipe.mAltFluidInputs[i]
                    : recipe.mFluidInputs[i] == null ? null : new FluidStack[] { recipe.mFluidInputs[i] };
            if (alternatives == null) continue;
            PatternInput<FluidStack> selected = null;
            int requiredAmount = 0;
            for (FluidStack candidate : alternatives) {
                if (candidate == null) continue;
                for (var fluid = fluids; fluid != null; fluid = fluid.next) {
                    if (!candidate.isFluidEqual(fluid.type)) continue;
                    if (candidate.amount == 0) {
                        fluid.catalyst = true;
                    } else if (selected == null
                        || (double) fluid.amount / candidate.amount > (double) selected.amount / requiredAmount) {
                            selected = fluid;
                            requiredAmount = candidate.amount;
                        }
                }
            }
            if (selected != null) {
                if (selected.fractional || selected.amount < requiredAmount) return false;
                selected.amount -= requiredAmount;
                selected.consumed = true;
            }
        }
        return fluids.allSatisfied();
    }

    @Override
    @Nonnull
    protected CheckRecipeResult validateRecipe(@Nonnull GTRecipe recipe) {
        // Also guard the native single-recipe-lock path, which bypasses findRecipeMatches.
        if (isRecipeLocked && recipeLockableMachine != null && recipeLockableMachine.getSingleRecipeCheck() != null) {
            RecipeMap<?> requested = patternRecipeMap == null ? controller.getRecipeMap() : patternRecipeMap;
            RecipeMap<?> locked = recipeLockableMachine.getSingleRecipeCheck()
                .getRecipeMap();
            if (controller.searchesAllRecipeMaps() && patternRecipeMap == null) {
                if (!controller.getAvailableRecipeMaps()
                    .contains(locked)) return CheckRecipeResultRegistry.NO_RECIPE;
            } else if (requested != locked) return CheckRecipeResultRegistry.NO_RECIPE;
            controller.setProcessingRecipeMap(locked);
        }
        if (pattern == null || recipe == matchedPatternRecipe) return super.validateRecipe(recipe);
        return matchesPatternQuantities(recipe) ? super.validateRecipe(recipe) : CheckRecipeResultRegistry.NO_RECIPE;
    }

    private static final class PatternInput<T> {

        final T type;
        final PatternInput<T> next;
        final boolean fractional;
        long amount;
        boolean catalyst;
        boolean consumed;

        PatternInput(T type, IAEStack<?> stack, long batches, PatternInput<T> next) {
            this.type = type;
            this.next = next;
            amount = stack.getStackSize() / batches;
            fractional = stack.getStackSize() % batches != 0;
        }

        boolean allSatisfied() {
            for (var input = this; input != null; input = input.next) {
                if (input.consumed ? input.amount != 0 : !input.catalyst) return false;
            }
            return true;
        }
    }
}
