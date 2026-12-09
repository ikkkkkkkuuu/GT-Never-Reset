package com.xyp.gtneverreset.common.crafting.quantum.crafting;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.xyp.gtneverreset.common.crafting.quantum.ae2.QuantumNetworkSnapshot;
import com.xyp.gtneverreset.common.crafting.quantum.ae2.QuantumPattern;
import com.xyp.gtneverreset.common.crafting.quantum.ae2.StackKey;
import com.xyp.gtneverreset.common.crafting.quantum.api.crafting.IPatternDetails;
import com.xyp.gtneverreset.common.crafting.quantum.api.networking.crafting.ICraftingService;
import com.xyp.gtneverreset.common.crafting.quantum.api.stacks.AEKey;
import com.xyp.gtneverreset.common.crafting.quantum.api.stacks.GenericStack;
import com.xyp.gtneverreset.common.crafting.quantum.api.stacks.KeyAmounts;
import com.xyp.gtneverreset.common.crafting.quantum.api.stacks.KeyCounter;
import com.xyp.gtneverreset.common.me.DireCraftingPatternDetails;

import appeng.api.config.FuzzyMode;
import appeng.api.storage.data.IAEItemStack;
import appeng.util.item.ItemList;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ObjectLinkedOpenHashSet;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

/** Builds a candidate for CPU replay by expanding the unmet demand in an exact, single-producer graph. */
final class MatrixCraftingDemand {

    private static final int MAX_DEPTH = 128;
    private static final int MAX_MATERIALS = 512;
    private static final long MAX_CRAFTS = 16_384;

    private final CraftingCalculation calculation;
    private final QuantumNetworkSnapshot network;
    private final Map<AEKey, Recipe> recipes = new HashMap<>();
    private final Map<Object, AEKey> toolSeeds = new Reference2ObjectOpenHashMap<>();

    private MatrixCraftingDemand(CraftingCalculation calculation, QuantumNetworkSnapshot network) {
        this.calculation = calculation;
        this.network = network;
    }

    static @Nullable CraftingPlan build(CraftingCalculation calculation, ICraftingService craftingService)
        throws InterruptedException {
        if (!(craftingService instanceof QuantumNetworkSnapshot network)) return null;
        return new MatrixCraftingDemand(calculation, network)
            .collectDemand(calculation.getOutput(), calculation.getRequestedAmount());
    }

    private @Nullable CraftingPlan collectDemand(AEKey output, long quantity) throws InterruptedException {
        if (quantity <= 0) return null;
        var demand = KeyCounter.checked();
        var used = KeyCounter.checked();
        var missing = KeyCounter.checked();
        var crafts = new Object2LongOpenHashMap<IPatternDetails>();
        var pending = new ObjectLinkedOpenHashSet<AEKey>();
        var dependencyDepths = new HashMap<AEKey, Integer>();
        var dependencyPath = new HashSet<AEKey>();
        demand.add(output, quantity);
        pending.add(output);
        long totalCrafts = 0;

        while (!pending.isEmpty()) {
            this.calculation.handlePausing();
            var material = pending.removeFirst();
            long requested = demand.get(material);
            long stocked = material.equals(output) ? 0
                : Math.min(requested, this.calculation.getNetworkAmount(material));
            if (stocked > 0) used.set(material, stocked);
            long unfilled = requested - stocked;
            if (unfilled == 0) continue;
            if (this.calculation.canEmitFor(material)) return null;

            var recipe = this.recipes.get(material);
            if (recipe == null) {
                var patterns = this.calculation.getCraftingFor(material);
                if (!this.network.hasAllProducerPatterns(material, patterns.size())) return null;
                if (patterns.isEmpty()) {
                    missing.set(material, unfilled);
                    continue;
                }
                if (patterns.size() != 1) return null;
                recipe = readRecipe(material, patterns.get(0));
                if (recipe == null) return null;
                this.recipes.put(material, recipe);
                dependencyDepths.clear();
                dependencyPath.clear();
                if (!hasValidDependencies(output, 0, dependencyDepths, dependencyPath)) return null;
                for (var tool : recipe.toolSeeds()) {
                    var previous = this.toolSeeds.putIfAbsent(tool.getPrimaryKey(), tool);
                    if (previous != null && !previous.equals(tool)) return null;
                }
            }

            long outputPerCraft = recipe.outputPerCraft();
            long times = unfilled / outputPerCraft + (unfilled % outputPerCraft == 0 ? 0 : 1);
            // Previous demand for this material already paid for the whole batch, including excess output.
            long additionalCrafts = times - crafts.getLong(recipe.pattern());
            if (additionalCrafts == 0) continue;
            if (additionalCrafts > MAX_CRAFTS - totalCrafts) return null;
            totalCrafts += additionalCrafts;
            crafts.put(recipe.pattern(), times);
            for (var input : recipe.materialInputs()) {
                var key = input.getKey();
                demand.add(key, KeyAmounts.multiply(key, input.getLongValue(), additionalCrafts));
                pending.add(key);
            }
            if (demand.size() > MAX_MATERIALS) return null;
        }

        if (this.toolSeeds.isEmpty() || hasProducedMaterialSubstitute()) return null;
        for (var material : demand) {
            if (this.toolSeeds.containsKey(
                material.getKey()
                    .getPrimaryKey()))
                return null;
        }
        for (var tool : this.toolSeeds.values()) used.set(tool, 1);
        return new CraftingPlan(
            new GenericStack(output, quantity),
            totalCrafts + 8L * demand.size(),
            false,
            used,
            KeyCounter.checked(),
            missing,
            crafts,
            null);
    }

    private boolean hasValidDependencies(AEKey material, int depth, Map<AEKey, Integer> depths, Set<AEKey> path) {
        if (depth > MAX_DEPTH || path.contains(material)) return false;
        Integer previousDepth = depths.get(material);
        if (previousDepth != null && previousDepth >= depth) return true;
        depths.put(material, depth);
        var recipe = this.recipes.get(material);
        if (recipe == null) return true;
        path.add(material);
        for (var input : recipe.materialInputs()) {
            if (!hasValidDependencies(input.getKey(), depth + 1, depths, path)) return false;
        }
        path.remove(material);
        return true;
    }

    private @Nullable Recipe readRecipe(AEKey output, IPatternDetails pattern) {
        if (!(pattern instanceof QuantumPattern quantumPattern) || !isItem(output)) return null;
        boolean matrixPattern = quantumPattern.getDetails() instanceof DireCraftingPatternDetails;
        boolean matrixTools = matrixPattern && quantumPattern.getDetails()
            .isCraftable();
        if (pattern.canSubstitute() != matrixTools) return null;

        var outputs = pattern.getOutputs();
        if (outputs.size() != 1) return null;
        var product = outputs.get(0);
        if (!product.what()
            .equals(output) || product.amount() <= 0) return null;

        var materialInputs = KeyCounter.checked();
        var recipeTools = new HashSet<AEKey>();
        for (var input : pattern.getInputs()) {
            var variants = input.possibleInputs();
            if (variants.length == 0 || input.getMultiplier() <= 0 || variants[0].amount() <= 0) return null;
            var encoded = variants[0].what();
            if (!isItem(encoded)) return null;
            if (isReusableTool(encoded)) {
                if (!matrixTools || input.getMultiplier() != 1 || variants[0].amount() != 1) return null;
                var tool = findStoredTool(input, variants);
                if (tool == null || !recipeTools.add(tool)) return null;
            } else {
                if ((pattern.canSubstitute() && hasMaterialSubstitute(input, variants, encoded))
                    || (matrixPattern && hasContainerItem(encoded))
                    || input.getRemainingKey(encoded) != null) return null;
                materialInputs.add(encoded, KeyAmounts.multiply(encoded, variants[0].amount(), input.getMultiplier()));
            }
        }
        // Slot replay uses the encoded stacks of the other slots when Forge computes a tool return.
        if (matrixTools && recipeTools.size() != 1) return null;
        return new Recipe(pattern, product.amount(), materialInputs, recipeTools);
    }

    private @Nullable AEKey findStoredTool(IPatternDetails.IInput input, GenericStack[] variants) {
        AEKey seed = null;
        for (var variant : variants) {
            var key = variant.what();
            long stocked = this.calculation.getNetworkAmount(key);
            if (stocked <= 0 || !input.isValid(key, this.calculation.getLevel())) continue;
            if (seed != null || !isReusableTool(key)) return null;
            seed = key;
        }
        return seed;
    }

    private boolean hasMaterialSubstitute(IPatternDetails.IInput input, GenericStack[] variants, AEKey encoded) {
        for (int index = 1; index < variants.length; index++) {
            if (input.isValid(variants[index].what(), this.calculation.getLevel())) return true;
        }
        return this.calculation
            .getFuzzyCraftable(encoded, key -> !key.equals(encoded) && input.isValid(key, this.calculation.getLevel()))
            != null;
    }

    private boolean hasProducedMaterialSubstitute() {
        // The ordinary CPU searches its own inventory, including outputs of patterns that AE's
        // network advertised as non-substitutable. Only exact material choices are replayed here.
        var produced = new ItemList();
        var keys = new HashMap<IAEItemStack, AEKey>();
        for (var output : this.recipes.keySet()) {
            var stack = (IAEItemStack) ((StackKey) output).toStack(1);
            produced.addStorage(stack);
            keys.put(stack, output);
        }
        for (var recipe : this.recipes.values()) {
            if (!recipe.pattern()
                .canSubstitute()) continue;
            for (var input : recipe.pattern()
                .getInputs()) {
                var encoded = input.possibleInputs()[0].what();
                if (isReusableTool(encoded)) continue;
                var stack = (IAEItemStack) ((StackKey) encoded).getStack();
                for (var match : produced.findFuzzy(stack, FuzzyMode.IGNORE_ALL)) {
                    if (!stack.equals(match) && input.isValid(keys.get(match), this.calculation.getLevel()))
                        return true;
                }
            }
        }
        return false;
    }

    private static boolean isItem(AEKey key) {
        return key instanceof StackKey stack && stack.getStack() instanceof IAEItemStack;
    }

    private static boolean hasContainerItem(AEKey key) {
        var stack = ((IAEItemStack) ((StackKey) key).getStack()).getItemStack();
        return stack.getItem()
            .hasContainerItem(stack);
    }

    static boolean isReusableTool(AEKey key) {
        return key instanceof StackKey stack && stack.getStack() instanceof IAEItemStack itemStack
            && DireCraftingPatternDetails.isReusableTool(itemStack.getItemStack());
    }

    private record Recipe(IPatternDetails pattern, long outputPerCraft, KeyCounter materialInputs,
        Set<AEKey> toolSeeds) {}
}
