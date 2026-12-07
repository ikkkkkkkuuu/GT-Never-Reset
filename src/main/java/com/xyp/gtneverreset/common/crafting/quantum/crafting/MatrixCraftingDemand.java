package com.xyp.gtneverreset.common.crafting.quantum.crafting;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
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

import appeng.api.storage.data.IAEItemStack;
import it.unimi.dsi.fastutil.objects.Object2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

/** Builds a candidate for CPU replay by visiting each material in an exact, single-producer Matrix graph once. */
final class MatrixCraftingDemand {

    private static final int MAX_DEPTH = 128;
    private static final int MAX_MATERIALS = 512;
    private static final long MAX_CRAFTS = 16_384;

    private final CraftingCalculation calculation;
    private final QuantumNetworkSnapshot network;
    private final Set<AEKey> visited = new HashSet<>();
    private final Set<AEKey> visiting = new HashSet<>();
    private final Set<Object> materialGroups = new ReferenceOpenHashSet<>();
    private final Set<Object> toolGroups = new ReferenceOpenHashSet<>();
    private final Map<AEKey, Recipe> recipes = new HashMap<>();
    private final List<AEKey> dependenciesFirst = new ArrayList<>();

    private MatrixCraftingDemand(CraftingCalculation calculation, QuantumNetworkSnapshot network) {
        this.calculation = calculation;
        this.network = network;
    }

    static @Nullable CraftingPlan build(CraftingCalculation calculation, ICraftingService craftingService)
        throws InterruptedException {
        if (!(craftingService instanceof QuantumNetworkSnapshot network)) return null;
        var builder = new MatrixCraftingDemand(calculation, network);
        var output = calculation.getOutput();
        if (!builder.visit(output, 0) || !builder.recipes.containsKey(output)) return null;
        for (var toolGroup : builder.toolGroups) {
            if (builder.materialGroups.contains(toolGroup)) return null;
        }
        return builder.collectDemand(output, calculation.getRequestedAmount());
    }

    private boolean visit(AEKey output, int depth) throws InterruptedException {
        if (depth > MAX_DEPTH || this.visiting.contains(output)) return false;
        if (!this.visited.add(output)) return true;
        if (this.visited.size() > MAX_MATERIALS || this.calculation.canEmitFor(output)) return false;
        this.calculation.handlePausing();
        this.materialGroups.add(output.getPrimaryKey());

        var patterns = this.calculation.getCraftingFor(output);
        if (!this.network.hasAllProducerPatterns(output, patterns.size())) return false;
        if (!patterns.isEmpty()) {
            if (patterns.size() != 1) return false;
            var recipe = readRecipe(output, patterns.get(0));
            if (recipe == null) return false;
            this.recipes.put(output, recipe);
            this.visiting.add(output);
            for (var input : recipe.materialInputs()) {
                if (!visit(input.getKey(), depth + 1)) return false;
            }
            this.visiting.remove(output);
        }
        this.dependenciesFirst.add(output);
        return true;
    }

    private @Nullable Recipe readRecipe(AEKey output, IPatternDetails pattern) {
        if (!(pattern instanceof QuantumPattern quantumPattern)
            || !(quantumPattern.getDetails() instanceof DireCraftingPatternDetails matrixPattern)
            || !matrixPattern.isCraftable()
            || !matrixPattern.canSubstitute()) return null;

        var outputs = pattern.getOutputs();
        if (outputs.size() != 1) return null;
        var product = outputs.get(0);
        if (!product.what()
            .equals(output) || product.amount() <= 0) return null;

        var materialInputs = KeyCounter.checked();
        var toolSeeds = new HashSet<AEKey>();
        for (var input : pattern.getInputs()) {
            var variants = input.possibleInputs();
            if (variants.length == 0 || input.getMultiplier() != 1 || variants[0].amount() != 1) return null;
            var encoded = variants[0].what();
            if (isReusableTool(encoded)) {
                var tool = findStoredTool(input, variants);
                if (tool == null || !toolSeeds.add(tool)) return null;
                this.toolGroups.add(tool.getPrimaryKey());
            } else {
                if (hasMaterialSubstitute(input, variants, encoded) || input.getRemainingKey(encoded) != null) {
                    return null;
                }
                materialInputs.add(encoded, 1);
            }
        }
        return toolSeeds.isEmpty() ? null : new Recipe(pattern, product.amount(), materialInputs, toolSeeds);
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

    static boolean isReusableTool(AEKey key) {
        return key instanceof StackKey stack && stack.getStack() instanceof IAEItemStack itemStack
            && DireCraftingPatternDetails.isReusableTool(itemStack.getItemStack());
    }

    private @Nullable CraftingPlan collectDemand(AEKey output, long quantity) throws InterruptedException {
        if (quantity <= 0) return null;
        var demand = KeyCounter.checked();
        var used = KeyCounter.checked();
        var missing = KeyCounter.checked();
        var crafts = new Object2LongOpenHashMap<IPatternDetails>();
        demand.add(output, quantity);
        long totalCrafts = 0;

        for (int index = this.dependenciesFirst.size() - 1; index >= 0; index--) {
            this.calculation.handlePausing();
            var material = this.dependenciesFirst.get(index);
            long requested = demand.get(material);
            if (requested <= 0) continue;
            long stocked = material.equals(output) ? 0
                : Math.min(requested, this.calculation.getNetworkAmount(material));
            if (stocked > 0) used.add(material, stocked);
            long unfilled = requested - stocked;
            if (unfilled <= 0) continue;
            var recipe = this.recipes.get(material);
            if (recipe == null) {
                missing.add(material, unfilled);
                continue;
            }
            long outputPerCraft = recipe.outputPerCraft();
            long times = unfilled / outputPerCraft + (unfilled % outputPerCraft == 0 ? 0 : 1);
            if (times > MAX_CRAFTS - totalCrafts) return null;
            totalCrafts += times;
            crafts.put(recipe.pattern(), times);
            for (var tool : recipe.toolSeeds()) used.set(tool, 1);
            for (var input : recipe.materialInputs()) {
                var key = input.getKey();
                demand.add(key, KeyAmounts.multiply(key, input.getLongValue(), times));
            }
        }

        return new CraftingPlan(
            new GenericStack(output, quantity),
            totalCrafts + 8L * this.dependenciesFirst.size(),
            false,
            used,
            KeyCounter.checked(),
            missing,
            crafts,
            null);
    }

    private record Recipe(IPatternDetails pattern, long outputPerCraft, KeyCounter materialInputs,
        Set<AEKey> toolSeeds) {}
}
