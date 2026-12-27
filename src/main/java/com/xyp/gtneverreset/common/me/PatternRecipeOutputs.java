package com.xyp.gtneverreset.common.me;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.LongPredicate;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility.FluidId;
import gregtech.api.util.GTUtility.ItemId;

/** Matches the outputs promised to AE against one common batch count for the pattern and machine. */
public final class PatternRecipeOutputs {

    private static final int FULL_CHANCE = 10_000;
    private static final int MAX_PARTIAL_OUTPUT_SUMS = 256;
    private final Map<Object, Long> declared = new HashMap<>();

    public void add(ItemStack item, long amount) {
        declared.put(ItemId.createNoCopy(item), amount);
    }

    public void add(FluidStack fluid, long amount) {
        declared.put(FluidId.create(fluid), amount);
    }

    public boolean matches(GTRecipe recipe, LongPredicate acceptsInputs) {
        if (declared.isEmpty()) return false;
        Map<Object, Long> produced = new HashMap<>();
        if (recipe.mOutputs != null) for (ItemStack item : recipe.mOutputs) {
            if (item != null && item.stackSize > 0)
                produced.merge(ItemId.createNoCopy(item), (long) item.stackSize, Long::sum);
        }
        if (recipe.mFluidOutputs != null) for (FluidStack fluid : recipe.mFluidOutputs) {
            if (fluid != null && fluid.amount > 0)
                produced.merge(FluidId.create(fluid), (long) fluid.amount, Long::sum);
        }
        long full = CircuitPatternQuantities.requestedOutputBatches(produced, declared);
        if (full > 0 && acceptsInputs.test(full)) return true;
        if (recipe.mOutputChances == null && recipe.mFluidOutputChances == null) return false;

        // AE condenses matching stacks. A retained stack may represent only some of the original chance slots.
        Map<Object, List<Integer>> optional = new HashMap<>();
        if (recipe.mOutputs != null) for (int i = 0; i < recipe.mOutputs.length; i++) {
            ItemStack item = recipe.mOutputs[i];
            if (item != null && item.stackSize > 0 && recipe.getOutputChance(i) < FULL_CHANCE)
                optional.computeIfAbsent(ItemId.createNoCopy(item), key -> new ArrayList<>())
                    .add(item.stackSize);
        }
        if (recipe.mFluidOutputs != null) for (int i = 0; i < recipe.mFluidOutputs.length; i++) {
            FluidStack fluid = recipe.mFluidOutputs[i];
            if (fluid != null && fluid.amount > 0 && recipe.getFluidOutputChance(i) < FULL_CHANCE)
                optional.computeIfAbsent(FluidId.create(fluid), key -> new ArrayList<>())
                    .add(fluid.amount);
        }
        Set<Long> factors = null;
        for (var entry : declared.entrySet()) {
            Long total = produced.get(entry.getKey());
            if (total == null) return false;
            factors = retainOutputFactors(
                factors,
                entry.getValue(),
                total,
                optional.getOrDefault(entry.getKey(), List.of()));
            if (factors.isEmpty()) return false;
        }
        for (long factor : factors) if (factor != full && acceptsInputs.test(factor)) return true;
        return false;
    }

    private static Set<Long> retainOutputFactors(Set<Long> factors, long amount, long total, List<Integer> optional) {
        long guaranteed = total;
        for (int extra : optional) guaranteed -= extra;
        if (amount <= 0 || amount < guaranteed) return Set.of();
        if (optional.isEmpty() || amount == guaranteed) {
            long factor = amount / guaranteed;
            return amount % guaranteed == 0 && (factors == null || factors.contains(factor)) ? Set.of(factor)
                : Set.of();
        }

        // Bound the search for unusual recipes with many different slot sizes. Always allow both endpoints.
        Set<Long> amounts = new HashSet<>();
        amounts.add(guaranteed);
        for (int extra : optional) {
            if (amounts.size() >= MAX_PARTIAL_OUTPUT_SUMS) break;
            for (long base : List.copyOf(amounts)) {
                if (base + extra <= amount) amounts.add(base + extra);
                if (amounts.size() >= MAX_PARTIAL_OUTPUT_SUMS) break;
            }
        }
        amounts.add(total);
        Set<Long> result = new HashSet<>();
        for (long unit : amounts) {
            if (unit > 0 && amount % unit == 0 && (factors == null || factors.contains(amount / unit)))
                result.add(amount / unit);
        }
        return result;
    }
}
