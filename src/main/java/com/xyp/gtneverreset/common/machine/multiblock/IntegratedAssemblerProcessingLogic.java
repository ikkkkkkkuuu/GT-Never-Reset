package com.xyp.gtneverreset.common.machine.multiblock;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Stream;

import javax.annotation.Nonnull;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeProcessingLogic;
import com.xyp.gtneverreset.common.me.MERecipeFluidStack;
import com.xyp.gtnrlib.utils.LongMath;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEItemStack;
import gregtech.api.enums.GTValues;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gregtech.api.util.GTUtility;
import gregtech.api.util.GTUtility.ItemId;

final class IntegratedAssemblerProcessingLogic extends CrossRecipeProcessingLogic {

    private static final int MAX_ALLOCATION_ATTEMPTS = 4096;
    private final IntegratedAssembler assembler;
    private boolean missingResearch;

    IntegratedAssemblerProcessingLogic(IntegratedAssembler assembler) {
        super(assembler);
        this.assembler = assembler;
    }

    @Override
    @Nonnull
    protected CheckRecipeResult processRecipe() {
        missingResearch = false;
        CheckRecipeResult result = super.processRecipe();
        return missingResearch && result == CheckRecipeResultRegistry.NO_RECIPE
            ? CheckRecipeResultRegistry.NO_DATA_STICKS
            : result;
    }

    @Override
    protected Stream<GTRecipe> queryRecipes(RecipeMap<?> map, ICraftingPatternDetails pattern) {
        if (map != RecipeMaps.assemblylineVisualRecipes) return super.queryRecipes(map, pattern);
        // The NEI map is display-only. Read the current research for each new job, even for cached ME patterns.
        Map<ItemId, Stock> stock = new LinkedHashMap<>();
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        inputItems = Arrays.stream(inputItems)
            .filter(item -> item != null && item.stackSize > 0 && seen.add(item))
            .toArray(ItemStack[]::new);
        inputFluids = Arrays.stream(inputFluids)
            .filter(fluid -> fluid != null && seen.add(fluid))
            .toArray(FluidStack[]::new);
        for (ItemStack input : inputItems) {
            stock.computeIfAbsent(ItemId.createNoCopy(input), key -> new Stock(input)).amount += input.stackSize;
        }
        if (stock.isEmpty()) return Stream.empty();
        // Manual slots can precede AE deliveries. Prefer the exact alternatives named in this order.
        List<Stock> items = new ArrayList<>(stock.size());
        if (pattern != null && pattern.getCondensedAEInputs() != null) {
            for (var input : pattern.getCondensedAEInputs()) {
                if (!(input instanceof IAEItemStack item)) continue;
                Stock supplied = stock.remove(ItemId.createNoCopy(item.getItemStack()));
                if (supplied != null) items.add(supplied);
            }
        }
        items.addAll(stock.values());
        missingResearch = true;
        return assembler.researchedRecipes()
            .peek(line -> missingResearch = false)
            .map(line -> match(line, items))
            .filter(Objects::nonNull);
    }

    @Override
    @Nonnull
    protected CheckRecipeResult validateRecipe(@Nonnull GTRecipe recipe) {
        CheckRecipeResult requirements = assembler.checkAssemblyRequirements(assembler.getRecipeMap(), recipe);
        return requirements.wasSuccessful() ? super.validateRecipe(recipe) : requirements;
    }

    private GTRecipe match(RecipeAssemblyLine line, List<Stock> items) {
        if (line.mInputs == null || line.mInputs.length == 0 || line.mOutput == null) return null;
        List<FluidStack> fluids = new ArrayList<>();
        if (line.mFluidInputs != null) for (FluidStack required : line.mFluidInputs) {
            if (required == null || required.amount <= 0) return null;
            FluidStack same = null;
            for (FluidStack fluid : fluids) if (fluid.isFluidEqual(required)) same = fluid;
            if (same == null) fluids.add(required.copy());
            else if (required.amount > Integer.MAX_VALUE - same.amount) return null;
            else same.amount += required.amount;
        }
        if (fluidLimit(1, fluids, inputFluids) == 0) return null;
        if (!select(line, items, 0, new int[] { MAX_ALLOCATION_ATTEMPTS })) return null;
        List<ItemStack> selected = new ArrayList<>();
        for (Stock item : items) {
            if (item.cost < 0) continue;
            ItemStack ingredient = item.stack.copy();
            ingredient.stackSize = item.cost;
            selected.add(ingredient);
            item.cost = -1;
        }
        return new AssemblyRecipe(line, selected, fluids);
    }

    // Reserve each lane's actual alternative amount once, sharing the same stock across duplicate lanes.
    private static boolean select(RecipeAssemblyLine line, List<Stock> items, int lane, int[] budget) {
        if (lane == line.mInputs.length) return true;
        if (--budget[0] < 0) return false;
        ItemStack[] alternatives = line.mOreDictAlt == null || lane >= line.mOreDictAlt.length ? null
            : line.mOreDictAlt[lane];
        for (Stock item : items) {
            int cost = RecipeAssemblyLine.getMatchedIngredientAmount(item.stack, line.mInputs[lane], alternatives);
            int previous = item.cost;
            long total = (long) Math.max(previous, 0) + cost;
            if (cost < 0 || total > Integer.MAX_VALUE || total > item.amount) continue;
            item.cost = (int) total;
            if (select(line, items, lane + 1, budget)) return true;
            item.cost = previous;
            if (budget[0] < 0) return false;
        }
        return false;
    }

    private static int fluidLimit(int limit, List<FluidStack> required, FluidStack[] inputs) {
        for (FluidStack fluid : required) {
            long available = 0;
            for (FluidStack input : inputs) {
                if (input.isFluidEqual(fluid))
                    available = LongMath.saturatedAdd(available, MERecipeFluidStack.getAmount(input));
            }
            limit = (int) Math.min(limit, available / fluid.amount);
            if (limit == 0) break;
        }
        return limit;
    }

    private static final class Stock {

        private final ItemStack stack;
        private long amount;
        private int cost = -1; // zero is a required non-consumable

        Stock(ItemStack stack) {
            this.stack = stack;
        }
    }

    /** Keep GT's parallel, output and overclock handling without unifying the chosen alternatives a second time. */
    private static final class AssemblyRecipe extends GTRecipe {

        AssemblyRecipe(RecipeAssemblyLine line, List<ItemStack> items, List<FluidStack> fluids) {
            super(false, null, null, null, null, null, null, null, null, null, line.mDuration, line.mEUt, 0);
            mInputs = items.toArray(new ItemStack[0]);
            mFluidInputs = fluids.toArray(new FluidStack[0]);
            mOutputs = new ItemStack[] { line.mOutput.copy() };
            mCanBeBuffered = false;
        }

        @Override
        public double maxParallelCalculatedByInputs(int limit, FluidStack[] fluids, ItemStack... items) {
            // GT normally totals fluids by type, but consumption includes NBT.
            limit = fluidLimit(limit, Arrays.asList(mFluidInputs), fluids);
            for (ItemStack required : mInputs) {
                long available = 0;
                for (ItemStack item : items) {
                    if (GTUtility.areStacksEqual(required, item)) available += item.stackSize;
                }
                if (required.stackSize == 0) {
                    if (available == 0) return 0;
                    continue;
                }
                limit = (int) Math.min(limit, available / required.stackSize);
                if (limit == 0) break;
            }
            return limit;
        }

        @Override
        public void consumeInput(int runs, FluidStack[] fluids, ItemStack... items) {
            super.consumeInput(runs, fluids, GTValues.emptyItemStackArray);
            for (ItemStack required : mInputs) {
                long remaining = (long) required.stackSize * runs;
                for (ItemStack item : items) {
                    if (!GTUtility.areStacksEqual(required, item)) continue;
                    int used = (int) Math.min(remaining, item.stackSize);
                    item.stackSize -= used;
                    remaining -= used;
                    if (remaining == 0) break;
                }
            }
        }
    }
}
