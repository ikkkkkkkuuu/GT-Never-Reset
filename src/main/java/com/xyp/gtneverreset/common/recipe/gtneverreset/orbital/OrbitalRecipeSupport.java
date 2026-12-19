package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital;

import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.recipeItemId;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import gregtech.api.enums.OrePrefixes;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeConstants;
import gregtech.api.util.GTUtility;
import gregtech.api.util.GTUtility.ItemId;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.processing.MTEIsaMill;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.MTEQuantumForceTransformer;

/** Orbital Ring recipe preprocessing and source-machine duration calculations. */
public final class OrbitalRecipeSupport {

    private OrbitalRecipeSupport() {}

    public static long getGCD(long a, long b) {
        while (b != 0) {
            long next = a % b;
            a = b;
            b = next;
        }
        return Math.abs(a);
    }

    private static long getLCM(long a, long b) {
        return Math.multiplyExact(a / getGCD(a, b), b);
    }

    /**
     * Converts one live recipe into exact whole-batch data. Item and fluid chances use one shared LCM batch;
     * programming circuits are selectors, and zero-sized item inputs remain unscaled catalysts.
     */
    public static RecipeData prepareSourceRecipe(RecipeMap<?> map, GTRecipe recipe) {
        return prepareSourceRecipe(map, recipe, 0);
    }

    static RecipeData prepareSourceRecipe(RecipeMap<?> map, GTRecipe recipe, int roundedOutputChanceBatch) {
        Objects.requireNonNull(map, "recipe map");
        Objects.requireNonNull(recipe, "recipe");

        // The neutron activator spends energy in the attached accelerators, not in the recipe itself.
        GTRecipe source = recipe;
        if (map == OrbitalRecipeResources.RecipePools.NeutronActivator && recipe.mEUt == 0) {
            source = recipe.copy();
            source.mEUt = (int) gregtech.api.enums.TierEU.RECIPE_IV;
        }
        if (source.mDuration <= 0 || source.mEUt <= 0) throw new IllegalArgumentException("invalid work");
        Map<Object, Long> catalysts = new LinkedHashMap<>();
        if (map == OrbitalRecipeResources.RecipePools.BacterialVat && recipe.mSpecialItems instanceof ItemStack dish) {
            catalysts.put(recipeItemId(dish.copy()), 1L);
        }

        // Use 1000x fluid efficiency for half-full bacterial vats.
        if (map == OrbitalRecipeResources.RecipePools.BacterialVat) {
            recipe = recipe.copy();
            recipe.mFluidInputs[0].amount = Math.multiplyExact(recipe.mFluidInputs[0].amount, 1000);
            recipe.mFluidOutputs[0].amount = Math.multiplyExact(recipe.mFluidOutputs[0].amount, 1000);
        }
        // Native QFT assigns the same base chance to every item and fluid output, without focusing or plasma.
        if (map == OrbitalRecipeResources.RecipePools.QuantumForceTransformer) {
            catalysts.merge(
                Objects
                    .requireNonNull(recipeItemId(recipe.getMetadata(GTRecipeConstants.QFT_CATALYST)), "QFT catalyst"),
                1L,
                Math::max);
            recipe = recipe.copy();
            int chance = MTEQuantumForceTransformer.getBaseOutputChance(recipe);
            recipe.mOutputChances = new int[recipe.mOutputs.length];
            recipe.mFluidOutputChances = new int[recipe.mFluidOutputs.length];
            Arrays.fill(recipe.mOutputChances, chance);
            Arrays.fill(recipe.mFluidOutputChances, chance);
        }
        if (map == OrbitalRecipeResources.RecipePools.Milling) {
            recipe = recipe.copy();
            for (ItemStack input : recipe.mInputs) {
                if (MTEIsaMill.isMillingBall(input)) {
                    input.stackSize = 0;
                    input.setTagCompound(null);
                }
            }
        }
        long probabilityBatch = probabilityBatch(recipe, roundedOutputChanceBatch);
        Map<Object, Long> inputs = new LinkedHashMap<>();
        Map<Object, Long> outputs = new LinkedHashMap<>();

        addItems(inputs, catalysts, recipe.mInputs, recipe.mInputChances, probabilityBatch, 0);
        addItems(outputs, null, recipe.mOutputs, recipe.mOutputChances, probabilityBatch, roundedOutputChanceBatch);
        addFluids(inputs, recipe.mFluidInputs, recipe.mFluidInputChances, probabilityBatch);
        addFluids(outputs, recipe.mFluidOutputs, recipe.mFluidOutputChances, probabilityBatch);
        if (inputs.isEmpty() || outputs.isEmpty() || inputs.equals(outputs))
            throw new IllegalStateException("invalid operation in " + map.unlocalizedName);
        return new RecipeData(
            inputs,
            outputs,
            catalysts,
            Collections
                .singletonMap(new TimeKey(map, source), Math.multiplyExact((long) source.mDuration, probabilityBatch)));
    }

    private static long probabilityBatch(GTRecipe recipe, int roundedOutputChanceBatch) {
        long result = Math.max(1, roundedOutputChanceBatch);
        result = includeChances(result, recipe.mInputChances);
        if (roundedOutputChanceBatch == 0) result = includeChances(result, recipe.mOutputChances);
        result = includeChances(result, recipe.mFluidInputChances);
        return includeChances(result, recipe.mFluidOutputChances);
    }

    private static long includeChances(long current, int[] chances) {
        if (chances == null) return current;
        for (int chance : chances) {
            if (chance <= 0 || chance >= 10_000) continue;
            current = getLCM(current, 10_000L / getGCD(10_000L, chance));
        }
        return current;
    }

    private static void addItems(Map<Object, Long> target, Map<Object, Long> catalysts, ItemStack[] stacks,
        int[] chances, long probabilityBatch, int roundedOutputChanceBatch) {
        if (stacks == null) return;
        for (int i = 0; i < stacks.length; i++) {
            ItemStack stack = stacks[i];
            if (stack == null || GTUtility.isAnyIntegratedCircuit(stack)) continue;
            ItemId key = Objects.requireNonNull(recipeItemId(stack.copy()), "item identity");
            if (catalysts != null && stack.stackSize == 0) catalysts.put(key, 1L);
            else if (stack.stackSize > 0) {
                long amount = applyChance(stack.stackSize, chances, i, probabilityBatch, roundedOutputChanceBatch);
                if (amount > 0) target.merge(key, amount, Math::addExact);
            }
        }
    }

    private static long applyChance(long amount, int[] chances, int index, long probabilityBatch,
        int roundedOutputChanceBatch) {
        int chance = chances == null || index >= chances.length || chances[index] < 0 ? 10_000 : chances[index];
        if (roundedOutputChanceBatch > 0) {
            long perBatch = Math.round(amount * (double) chance * roundedOutputChanceBatch / 10_000);
            return Math.multiplyExact(perBatch, probabilityBatch / roundedOutputChanceBatch);
        }
        return Math.multiplyExact(Math.multiplyExact(amount, probabilityBatch), chance) / 10_000;
    }

    private static void addFluids(Map<Object, Long> target, FluidStack[] stacks, int[] chances, long probabilityBatch) {
        if (stacks == null) return;
        for (int i = 0; i < stacks.length; i++) {
            FluidStack stack = stacks[i];
            if (stack == null || stack.amount <= 0) continue;
            long amount = applyChance(stack.amount, chances, i, probabilityBatch, 0);
            if (amount > 0) target.merge(GTUtility.FluidId.create(stack), amount, Math::addExact);
        }
    }

    // Route composition and its shared amount helpers.
    /** Immutable prepared recipe data; composition always returns a new independent value. */
    public static final class RecipeData {

        public final Map<Object, Long> inputs;
        public final Map<Object, Long> outputs;
        public final Map<Object, Long> catalysts;
        public final Map<TimeKey, Long> times;

        /** Consolidate native small/tiny coproducts into exact full-dust batches without changing source work. */
        public RecipeData withFullDustOutputs() {
            Map<Object, Integer> divisors = new LinkedHashMap<>();
            Map<Object, Object> fullDusts = new LinkedHashMap<>();
            long scale = 1;
            for (var output : outputs.entrySet()) {
                if (!(output.getKey() instanceof ItemId item)) continue;
                var association = GTOreDictUnificator.getAssociation(item.getItemStack(1));
                if (association == null) continue;
                int divisor = association.mPrefix == OrePrefixes.dustSmall ? 4
                    : association.mPrefix == OrePrefixes.dustTiny ? 9 : 1;
                if (divisor == 1) continue;
                divisors.put(item, divisor);
                fullDusts.put(item, recipeItemId(OrbitalMaterials.nativeDust(association.mMaterial.mMaterial)));
                scale = getLCM(scale, divisor / getGCD(output.getValue(), divisor));
            }
            Map<Object, Long> fullOutputs = new LinkedHashMap<>();
            for (var output : outputs.entrySet()) fullOutputs.merge(
                fullDusts.getOrDefault(output.getKey(), output.getKey()),
                Math.multiplyExact(output.getValue(), scale) / divisors.getOrDefault(output.getKey(), 1),
                Math::addExact);
            return new RecipeData(
                multiplyAmounts(inputs, scale),
                fullOutputs,
                catalysts,
                multiplyAmounts(times, scale));
        }

        /** Combine independent routes at fixed batch counts, preserving their native input rules and work. */
        public RecipeData combineRecipe(RecipeData other, long ownBatches, long otherBatches) {
            Map<Object, Long> combinedInputs = multiplyAmounts(inputs, ownBatches);
            mergeAmounts(combinedInputs, other.inputs, otherBatches);
            Map<Object, Long> combinedOutputs = multiplyAmounts(outputs, ownBatches);
            mergeAmounts(combinedOutputs, other.outputs, otherBatches);
            Map<Object, Long> combinedCatalysts = new LinkedHashMap<>(catalysts);
            other.catalysts.forEach((key, value) -> combinedCatalysts.merge(key, value, Math::max));
            Map<TimeKey, Long> combinedTimes = multiplyAmounts(times, ownBatches);
            mergeAmounts(combinedTimes, other.times, otherBatches);
            return new RecipeData(combinedInputs, combinedOutputs, combinedCatalysts, combinedTimes);
        }

        public RecipeData appendBalancedRecipe(RecipeData downstream, Object intermediate) {
            Objects.requireNonNull(downstream, "downstream route");
            Objects.requireNonNull(intermediate, "route intermediate");

            // Scale both sides to the smallest whole batches that exactly balance the connection.
            long produced = requiredAmount(outputs, intermediate, "upstream output");
            long consumed = requiredAmount(downstream.inputs, intermediate, "downstream input");
            long gcd = getGCD(produced, consumed);
            long upstreamScale = consumed / gcd;
            long downstreamScale = produced / gcd;

            Map<Object, Long> combinedInputs = multiplyAmounts(inputs, upstreamScale);
            mergeAmountsExcept(combinedInputs, downstream.inputs, downstreamScale, intermediate);
            Map<Object, Long> combinedOutputs = new LinkedHashMap<>();
            mergeAmountsExcept(combinedOutputs, outputs, upstreamScale, intermediate);
            mergeAmounts(combinedOutputs, downstream.outputs, downstreamScale);

            // Catalysts remain templates; source work follows the exact material batch scaling.
            Map<Object, Long> combinedCatalysts = new LinkedHashMap<>(catalysts);
            for (Map.Entry<Object, Long> entry : downstream.catalysts.entrySet()) {
                combinedCatalysts.merge(entry.getKey(), entry.getValue(), Math::max);
            }
            Map<TimeKey, Long> combinedTimes = multiplyAmounts(times, upstreamScale);
            mergeAmounts(combinedTimes, downstream.times, downstreamScale);
            return new RecipeData(combinedInputs, combinedOutputs, combinedCatalysts, combinedTimes);
        }

        /** Cancel matching materials before deferred reagents reveal the final entry input. */
        RecipeData netInputsAndOutputs() {
            Map<Object, Long> netInputs = new LinkedHashMap<>(inputs);
            Map<Object, Long> netOutputs = new LinkedHashMap<>(outputs);
            cancelMatchingInputsAndOutputs(netInputs, netOutputs);
            return new RecipeData(netInputs, netOutputs, this);
        }

        public RecipeData netInputsAndOutputs(Object root) {
            RecipeData result = netInputsAndOutputs();
            if (!result.inputs.containsKey(root)) {
                throw new IllegalStateException("processing root must have positive net consumption: " + root);
            }
            return result;
        }

        long batchDivisor() {
            long divisor = 0;
            for (long amount : inputs.values()) divisor = getGCD(divisor, amount);
            for (long amount : outputs.values()) divisor = getGCD(divisor, amount);
            return Math.max(1, divisor);
        }

        /** Reduce after recognizing source chains; ordinary work retains its existing tick rounding. */
        RecipeData reduceBatch(long divisor) {
            if (divisor <= 1) return this;
            Map<TimeKey, Long> reducedTimes = new LinkedHashMap<>();
            for (var entry : times.entrySet())
                reducedTimes.put(entry.getKey(), Math.max(1, entry.getValue() / divisor));
            return new RecipeData(
                divideAmounts(inputs, divisor),
                divideAmounts(outputs, divisor),
                catalysts,
                reducedTimes);
        }

        /** Reuse an already available coproduct before expanding its remaining demand or surplus. */
        public RecipeData cancelReturnedResource(Object key) {
            Long input = inputs.get(key);
            Long output = outputs.get(key);
            if (input == null || output == null) return this;
            Map<Object, Long> netInputs = new LinkedHashMap<>(inputs);
            Map<Object, Long> netOutputs = new LinkedHashMap<>(outputs);
            long cancelled = Math.min(input, output);
            if (input == cancelled) netInputs.remove(key);
            else netInputs.put(key, input - cancelled);
            if (output == cancelled) netOutputs.remove(key);
            else netOutputs.put(key, output - cancelled);
            return new RecipeData(netInputs, netOutputs, this);
        }

        /** Convert a returned reagent only up to the other reagent's net demand, in exact whole batches. */
        RecipeData recycleReagent(RecipeData conversion, Object returned, Object needed) {
            RecipeData net = cancelReturnedResource(returned).cancelReturnedResource(needed);
            long supply = net.outputs.getOrDefault(returned, 0L);
            long demand = net.inputs.getOrDefault(needed, 0L);
            if (supply == 0 || demand == 0) return net;
            long consumed = requiredAmount(conversion.inputs, returned, "recycling input");
            long produced = requiredAmount(conversion.outputs, needed, "recycling output");
            boolean useSupply = Math.multiplyExact(supply, produced) <= Math.multiplyExact(demand, consumed);
            long amount = useSupply ? supply : demand;
            long perBatch = useSupply ? consumed : produced;
            long gcd = getGCD(amount, perBatch);
            long routeScale = perBatch / gcd;
            long conversionScale = amount / gcd;
            Map<Object, Long> combinedInputs = multiplyAmounts(net.inputs, routeScale);
            Map<Object, Long> combinedOutputs = multiplyAmounts(net.outputs, routeScale);
            mergeAmounts(combinedInputs, conversion.inputs, conversionScale);
            mergeAmounts(combinedOutputs, conversion.outputs, conversionScale);
            cancelMatchingInputsAndOutputs(combinedInputs, combinedOutputs);
            Map<Object, Long> combinedCatalysts = new LinkedHashMap<>(net.catalysts);
            conversion.catalysts.forEach((key, value) -> combinedCatalysts.merge(key, value, Math::max));
            Map<TimeKey, Long> combinedTimes = multiplyAmounts(net.times, routeScale);
            mergeAmounts(combinedTimes, conversion.times, conversionScale);

            return new RecipeData(combinedInputs, combinedOutputs, combinedCatalysts, combinedTimes);
        }

        RecipeData withAlternativeInput(Object original, Object alternative, long multiplier) {
            Long amount = inputs.get(original);
            if (amount == null) return null;
            if (amount > Long.MAX_VALUE / multiplier) return null;
            Map<Object, Long> alternativeInputs = new LinkedHashMap<>(inputs);
            alternativeInputs.remove(original);
            alternativeInputs.merge(alternative, Math.multiplyExact(amount, multiplier), Math::addExact);

            return new RecipeData(alternativeInputs, outputs, catalysts, times);
        }

        public RecipeData(Map<Object, Long> inputs, Map<Object, Long> outputs, Map<Object, Long> catalysts,
            Map<TimeKey, Long> times) {
            this.inputs = immutableMap(inputs);
            this.outputs = immutableMap(outputs);
            this.catalysts = immutableMap(catalysts);
            this.times = immutableMap(times);
        }

        private RecipeData(Map<Object, Long> inputs, Map<Object, Long> outputs, RecipeData source) {
            this(inputs, outputs, source.catalysts, source.times);
        }

        RecipeData reduced() {
            var net = netInputsAndOutputs();
            return net.reduceBatch(net.batchDivisor());
        }
    }

    private static long requiredAmount(Map<Object, Long> amounts, Object key, String role) {
        Long amount = amounts.get(key);
        if (amount == null || amount <= 0) throw new IllegalArgumentException("missing " + role + ' ' + key);
        return amount;
    }

    private static <K> Map<K, Long> multiplyAmounts(Map<K, Long> amounts, long factor) {
        Map<K, Long> result = new LinkedHashMap<>();
        for (Map.Entry<K, Long> entry : amounts.entrySet()) {
            result.put(entry.getKey(), Math.multiplyExact(entry.getValue(), factor));
        }
        return result;
    }

    private static <K> Map<K, Long> divideAmounts(Map<K, Long> amounts, long divisor) {
        Map<K, Long> result = new LinkedHashMap<>();
        amounts.forEach((key, amount) -> result.put(key, amount / divisor));
        return result;
    }

    private static void mergeAmountsExcept(Map<Object, Long> target, Map<Object, Long> source, long factor,
        Object excluded) {
        for (Map.Entry<Object, Long> entry : source.entrySet()) {
            if (!entry.getKey()
                .equals(excluded)) {
                target.merge(entry.getKey(), Math.multiplyExact(entry.getValue(), factor), Math::addExact);
            }
        }
    }

    private static <K> void mergeAmounts(Map<K, Long> target, Map<K, Long> source, long factor) {
        for (Map.Entry<K, Long> entry : source.entrySet()) {
            target.merge(entry.getKey(), Math.multiplyExact(entry.getValue(), factor), Math::addExact);
        }
    }

    /** Cancels matching identities in place, retaining only the positive remainder on either side. */
    static void cancelMatchingInputsAndOutputs(Map<Object, Long> inputs, Map<Object, Long> outputs) {
        for (var iterator = inputs.entrySet()
            .iterator(); iterator.hasNext();) {
            Map.Entry<Object, Long> input = iterator.next();
            Long output = outputs.get(input.getKey());
            if (output == null) continue;
            long cancelled = Math.min(input.getValue(), output);
            long remainingInput = input.getValue() - cancelled;
            long remainingOutput = output - cancelled;
            if (remainingOutput == 0) outputs.remove(input.getKey());
            else outputs.put(input.getKey(), remainingOutput);
            if (remainingInput == 0) iterator.remove();
            else input.setValue(remainingInput);
        }
    }

    private static <K> Map<K, Long> immutableMap(Map<K, Long> map) {
        Objects.requireNonNull(map, "recipe amounts");
        return map.isEmpty() ? Collections.emptyMap() : Collections.unmodifiableMap(map);
    }

    public record TimeKey(RecipeMap<?> map, GTRecipe recipe) {}
}
