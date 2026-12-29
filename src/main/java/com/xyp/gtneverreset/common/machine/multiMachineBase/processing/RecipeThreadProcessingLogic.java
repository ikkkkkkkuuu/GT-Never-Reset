package com.xyp.gtneverreset.common.machine.multiMachineBase.processing;

import java.util.IdentityHashMap;
import java.util.Map;

import javax.annotation.Nonnull;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.me.MERecipeFluidStack;

import gregtech.api.enums.GTValues;
import gregtech.api.logic.ProcessingLogic;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.OverclockCalculator;
import gregtech.api.util.ParallelHelper;

/** Keeps recipe consumption private until the controller has accepted the recipe thread. */
public class RecipeThreadProcessingLogic extends ProcessingLogic {

    // Most starts touch few stacks. These are initial sizes only. Shared references still use identity lookup.
    private static final int INITIAL_ITEM_INPUTS = 4;
    private static final int INITIAL_FLUID_INPUTS = 2;

    private boolean preparing;
    private long availablePower = Long.MAX_VALUE;
    private final Map<ItemStack, ItemStack> itemCopies = new IdentityHashMap<>(INITIAL_ITEM_INPUTS);
    private final Map<FluidStack, FluidStack> fluidCopies = new IdentityHashMap<>(INITIAL_FLUID_INPUTS);
    private final Map<ItemStack, Integer> itemAmounts = new IdentityHashMap<>(INITIAL_ITEM_INPUTS);
    private final Map<FluidStack, Long> fluidAmounts = new IdentityHashMap<>(INITIAL_FLUID_INPUTS);

    public final void resetPatternInventory() {
        activeDualInv = null;
    }

    public boolean shouldRetryWithMorePower(CheckRecipeResult result) {
        return true;
    }

    /** Called around a contiguous series of starts on this controller's server tick. */
    public void setRecipeFillPassActive(boolean active) {}

    public void prepareRecipe(long power) {
        preparing = true;
        availablePower = Math.max(0, power);
        discardInputs();
    }

    @Override
    @Nonnull
    public final CheckRecipeResult process() {
        if (euModSupplier != null) euModifier = euModSupplier.get();
        if (speedBoostSupplier != null) speedBoost = speedBoostSupplier.get();
        if (!preparing) return processRecipe();
        discardInputs();
        ItemStack[] originalItems = inputItems;
        FluidStack[] originalFluids = inputFluids;
        inputItems = copyItems(originalItems);
        inputFluids = copyFluids(originalFluids);
        try {
            return processRecipe();
        } finally {
            inputItems = originalItems;
            inputFluids = originalFluids;
        }
    }

    @Nonnull
    protected CheckRecipeResult processRecipe() {
        // Pattern caches must not bypass the controller's selected recipe lock.
        if (isRecipeLocked) resetPatternInventory();
        return super.process();
    }

    /** Builds the same calculator as real processing, without searching for or consuming a recipe. */
    public final OverclockCalculator createTooltipOverclockCalculator(@Nonnull GTRecipe recipe) {
        return createOverclockCalculator(recipe);
    }

    public final RecipeThreadTask createThreadTask(int slot) {
        return new RecipeThreadTask(
            slot,
            getCalculatedEut(),
            Math.max(1, getDuration()),
            Math.max(1, getCurrentParallels()),
            createThreadOutputs(),
            getThreadOverclockSettings(),
            getThreadStation());
    }

    protected RecipeThreadOutputs createThreadOutputs() {
        return new RecipeThreadOutputs(getOutputItems(), getOutputFluids());
    }

    /** Commits controller-owned inputs for machines whose recipes do not use native input transactions. */
    public CheckRecipeResult commitInternalInputs(RecipeThreadTask task) {
        return CheckRecipeResultRegistry.SUCCESSFUL;
    }

    protected RecipeThreadTask.OverclockSettings getThreadOverclockSettings() {
        return null;
    }

    protected int getThreadStation() {
        return -1;
    }

    @Override
    @Nonnull
    protected ParallelHelper createParallelHelper(@Nonnull GTRecipe recipe) {
        ParallelHelper helper = super.createParallelHelper(recipe);
        return preparing ? helper.setAvailableEUt(availablePower) : helper;
    }

    private ItemStack[] copyItems(ItemStack[] items) {
        if (items == null || items.length == 0) return GTValues.emptyItemStackArray;
        ItemStack[] copies = new ItemStack[items.length];
        for (int i = 0; i < items.length; i++) {
            ItemStack item = items[i];
            if (item == null) continue;
            ItemStack copy = itemCopies.get(item);
            if (copy == null) {
                copy = item.copy();
                itemCopies.put(item, copy);
                itemAmounts.put(item, item.stackSize);
            }
            copies[i] = copy;
        }
        return copies;
    }

    private FluidStack[] copyFluids(FluidStack[] fluids) {
        if (fluids == null || fluids.length == 0) return GTValues.emptyFluidStackArray;
        FluidStack[] copies = new FluidStack[fluids.length];
        for (int i = 0; i < fluids.length; i++) {
            FluidStack fluid = fluids[i];
            if (fluid != null) copies[i] = stageFluidInput(fluid);
        }
        return copies;
    }

    protected final FluidStack stageFluidInput(FluidStack fluid) {
        if (!preparing) return fluid;
        return fluidCopies.computeIfAbsent(fluid, original -> {
            fluidAmounts.put(original, MERecipeFluidStack.getAmount(original));
            return original.copy();
        });
    }

    public final boolean canCommitInputs() {
        if (!itemCopies.isEmpty()) for (Map.Entry<ItemStack, ItemStack> entry : itemCopies.entrySet()) {
            ItemStack original = entry.getKey(), copy = entry.getValue();
            if (original.stackSize != itemAmounts.get(original) || copy.stackSize < 0
                || !original.isItemEqual(copy)
                || !ItemStack.areItemStackTagsEqual(original, copy)) return false;
        }
        if (!fluidCopies.isEmpty()) for (Map.Entry<FluidStack, FluidStack> entry : fluidCopies.entrySet()) {
            if (MERecipeFluidStack.getAmount(entry.getKey()) != fluidAmounts.get(entry.getKey())
                || MERecipeFluidStack.getAmount(entry.getValue()) < 0
                || !entry.getKey()
                    .isFluidEqual(entry.getValue()))
                return false;
        }
        return true;
    }

    public final int getPlannedConsumption(ItemStack original) {
        ItemStack copy = itemCopies.get(original);
        return copy == null ? 0 : Math.max(0, itemAmounts.get(original) - copy.stackSize);
    }

    public final long getPlannedConsumption(FluidStack original) {
        FluidStack copy = fluidCopies.get(original);
        return copy == null ? 0 : Math.max(0, fluidAmounts.get(original) - MERecipeFluidStack.getAmount(copy));
    }

    public final boolean commitInputs() {
        if (!preparing || !canCommitInputs()) return false;
        if (!itemCopies.isEmpty()) itemCopies.forEach((original, copy) -> original.stackSize = copy.stackSize);
        if (!fluidCopies.isEmpty()) fluidCopies
            .forEach((original, copy) -> MERecipeFluidStack.setAmount(original, MERecipeFluidStack.getAmount(copy)));
        finishRecipe();
        return true;
    }

    public final void finishRecipe() {
        preparing = false;
        discardInputs();
    }

    private void discardInputs() {
        if (!itemCopies.isEmpty()) itemCopies.clear();
        if (!fluidCopies.isEmpty()) fluidCopies.clear();
        if (!itemAmounts.isEmpty()) itemAmounts.clear();
        if (!fluidAmounts.isEmpty()) fluidAmounts.clear();
    }

    public record RecipeInputs(ItemStack[] items, FluidStack[] fluids) {}
}
