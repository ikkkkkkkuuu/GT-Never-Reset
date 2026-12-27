package com.xyp.gtneverreset.common.machine.multiMachineBase;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import com.xyp.gtneverreset.common.me.CircuitPatternQuantities;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;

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

    public static CrossRecipeProcessingLogic withOneTickLimit(CrossRecipeMultiblockBase<?> controller) {
        return new CrossRecipeProcessingLogic(controller) {

            @Override
            @Nonnull
            protected OverclockCalculator createOverclockCalculator(@Nonnull GTRecipe recipe) {
                // GT truncates duration to whole ticks. Once it reaches one tick, further OCs only draw power.
                double duration = Math.max(1D, recipe.mDuration * speedBoost);
                int usefulOverclocks = 0;
                for (double ticks = duration; ticks >= 2; ticks /= overClockTimeReduction) usefulOverclocks++;
                return super.createOverclockCalculator(recipe).setMaxOverclocks(usefulOverclocks)
                    .setDurationUnderOneTickSupplier(() -> duration);
            }
        };
    }

    @Override
    public boolean tryCachePossibleRecipesFromPattern(IDualInputInventoryWithPattern inventory) {
        resetPatternInventory();
        pattern = null;
        patternRecipeMap = null;
        if (inventory instanceof RecipeMapPatternInventory mapped && mapped.getRecipeMapName() != null) {
            RecipeMap<?> requested = PatternRecipeMap.resolve(mapped.getRecipeMapName());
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
        Stream<GTRecipe> query = queryRecipes(map, pattern).peek(recipe -> controller.setProcessingRecipeMap(map));
        if (pattern == null) return query;
        // A pattern is an explicit ingredient list, so an output-only match must not run a recipe that ignores some
        // of those ingredients and produce the output while leaving them behind.
        return query.filter(this::matchesPatternQuantities)
            .peek(recipe -> matchedPatternRecipe = recipe);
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
        long batches = patternBatches(recipe);
        if (batches <= 0) return false;
        IAEStack<?>[] inputs = pattern.getCondensedAEInputs();
        if (inputs == null || inputs.length == 0) return true;
        List<PatternInput<ItemStack>> items = new ArrayList<>();
        List<PatternInput<FluidStack>> fluids = new ArrayList<>();
        for (IAEStack<?> stack : inputs) {
            if (stack == null || stack.getStackSize() <= 0) continue;
            if (stack instanceof IAEItemStack item) items.add(new PatternInput<>(item.getItemStack(), stack, batches));
            else if (stack instanceof IAEFluidStack fluid)
                fluids.add(new PatternInput<>(fluid.getFluidStack(), stack, batches));
            else return false;
        }
        return matchesItemAmounts(recipe, items) && matchesFluidAmounts(recipe, fluids);
    }

    private static boolean matchesItemAmounts(GTRecipe recipe, List<PatternInput<ItemStack>> items) {
        if (items.isEmpty()) return true;
        for (GTRecipe.RecipeItemInput required : recipe.getCachedCombinedItemInputs()) {
            long remaining = required.inputAmount;
            boolean declared = false;
            for (PatternInput<ItemStack> item : items) {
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
        return items.stream()
            .allMatch(PatternInput::isSatisfied);
    }

    private static boolean matchesFluidAmounts(GTRecipe recipe, List<PatternInput<FluidStack>> fluids) {
        if (fluids.isEmpty()) return true;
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
                for (PatternInput<FluidStack> fluid : fluids) {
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
        return fluids.stream()
            .allMatch(PatternInput::isSatisfied);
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

    private long patternBatches(GTRecipe recipe) {
        IAEStack<?>[] outputs = pattern.getCondensedAEOutputs();
        if (outputs == null || outputs.length == 0) return 0;
        Map<Object, Long> declared = new HashMap<>();
        for (IAEStack<?> output : outputs) {
            if (output == null || output.getStackSize() <= 0) continue;
            if (output instanceof IAEItemStack item)
                declared.put(ItemId.createNoCopy(item.getItemStack()), output.getStackSize());
            else if (output instanceof IAEFluidStack fluid)
                declared.put(FluidId.create(fluid.getFluidStack()), output.getStackSize());
            else return 0;
        }
        Map<Object, Long> produced = new HashMap<>();
        if (recipe.mOutputs != null) for (ItemStack stack : recipe.mOutputs) {
            if (stack != null && stack.stackSize > 0)
                produced.merge(ItemId.createNoCopy(stack), (long) stack.stackSize, Long::sum);
        }
        if (recipe.mFluidOutputs != null) for (FluidStack stack : recipe.mFluidOutputs) {
            if (stack != null && stack.amount > 0)
                produced.merge(FluidId.create(stack), (long) stack.amount, Long::sum);
        }
        return CircuitPatternQuantities.requestedOutputBatches(produced, declared);
    }

    private static final class PatternInput<T> {

        final T type;
        final boolean fractional;
        long amount;
        boolean catalyst;
        boolean consumed;

        PatternInput(T type, IAEStack<?> stack, long batches) {
            this.type = type;
            amount = stack.getStackSize() / batches;
            fractional = stack.getStackSize() % batches != 0;
        }

        boolean isSatisfied() {
            return consumed ? amount == 0 : catalyst;
        }
    }
}
