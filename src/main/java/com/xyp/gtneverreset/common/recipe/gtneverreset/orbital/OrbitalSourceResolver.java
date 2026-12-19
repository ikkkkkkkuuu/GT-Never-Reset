package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital;

import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.recipeItemId;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeSupport.RecipeData;

import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.api.util.GTUtility.ItemId;

/** Startup source lookup. Native queries select one result; selectors retain all matches for ambiguity checks. */
public final class OrbitalSourceResolver {

    private final Map<NativeSelector, List<GTRecipe>> matches;
    private final Map<Preparation, List<RecipeData>> prepared = new LinkedHashMap<>();

    OrbitalSourceResolver(Set<NativeSelector> selectors) {
        matches = scan(selectors);
    }

    private record Preparation(NativeSelector selector, int roundedChanceBatch) {}

    /** Reuse source data only; each StepRef applies its own substitutions after this lookup. */
    List<RecipeData> preparedSources(NativeSelector selector, int roundedChanceBatch) {
        return prepared.computeIfAbsent(new Preparation(selector, roundedChanceBatch), key -> {
            List<RecipeData> result = new ArrayList<>();
            for (GTRecipe recipe : matches.get(selector))
                result.add(OrbitalRecipeSupport.prepareSourceRecipe(selector.pool(), recipe, roundedChanceBatch));
            return result;
        });
    }

    /** Conditions are immutable, content-equal all-of lists, independent of a step's transformation rules. */

    record NativeSelector(RecipeMap<?> pool, List<Object> inputs, List<Object> outputs, int circuit) {

        NativeSelector(RecipeMap<?> pool, Object inputs, Object outputs, int circuit) {
            this(pool, identities(inputs), identities(outputs), circuit);
        }

        private static List<Object> identities(Object value) {
            return value == null ? Collections.emptyList()
                : value instanceof Object[]values ? Collections.unmodifiableList(Arrays.asList(values.clone()))
                    : Collections.singletonList(value);
        }

        @Override
        public String toString() {
            return pool.unlocalizedName + " [inputs="
                + describeResources(inputs)
                + ", outputs="
                + describeResources(outputs)
                + ", circuit="
                + circuit
                + "]";
        }
    }

    private static String describeResources(List<?> resources) {
        return resources.stream()
            .map(OrbitalSourceResolver::describeResource)
            .collect(Collectors.joining(", ", "[", "]"));
    }

    private static String describeResource(Object resource) {
        if (resource instanceof ItemId id) {
            if (id.item() == null) return "<missing item>";
            return Item.itemRegistry.getNameForObject(id.item()) + "@"
                + id.metaData()
                + (id.nbt() == null ? ""
                    : id.nbt()
                        .toString());
        }
        if (resource instanceof Fluid fluid) return fluid.getName();
        return String.valueOf(resource);
    }

    /** Each selected pool is scanned once; only selectors belonging to that pool are examined. */
    private static Map<NativeSelector, List<GTRecipe>> scan(Set<NativeSelector> selectors) {
        Map<RecipeMap<?>, List<NativeSelector>> byPool = new LinkedHashMap<>();
        Map<NativeSelector, List<GTRecipe>> matches = new LinkedHashMap<>();
        for (NativeSelector selector : selectors) {
            byPool.computeIfAbsent(selector.pool(), ignored -> new ArrayList<>())
                .add(selector);
            matches.put(selector, new ArrayList<>());
        }
        for (var entry : byPool.entrySet()) {
            for (GTRecipe recipe : entry.getKey()
                .getAllRecipes()) {
                if (!recipe.mEnabled || recipe.mFakeRecipe
                    || recipe.mEUt <= 0 && entry.getKey() != OrbitalRecipeResources.RecipePools.NeutronActivator
                    || containsFractionalPowder(recipe.mInputs)
                    || containsFractionalPowder(recipe.mOutputs)) continue;
                Set<Integer> circuits = new LinkedHashSet<>();
                Set<Object> inputs = collectIdentities(recipe.mInputs, recipe.mFluidInputs, circuits);
                Set<Object> outputs = collectIdentities(recipe.mOutputs, recipe.mFluidOutputs, null);
                for (NativeSelector selector : entry.getValue()) {
                    if (inputs.containsAll(selector.inputs()) && outputs.containsAll(selector.outputs())
                        && (selector.circuit() < 0 || circuits.contains(selector.circuit())))
                        matches.get(selector)
                            .add(recipe);
                }
            }
        }
        return matches;
    }

    public static GTRecipe query(RecipeMap<?> pool, ItemStack[] items, FluidStack... fluids) {
        return pool.findRecipeQuery()
            .items(items)
            .fluids(fluids)
            .findAll()
            // Some modpacks contribute circuit-only recipes. A supplied feed must actually be used.
            .filter(
                r -> r.mFluidInputs.length > 0 || Arrays.stream(r.mInputs)
                    .anyMatch(
                        stack -> stack != null && stack.stackSize > 0 && !GTUtility.isAnyIntegratedCircuit(stack)))
            .sorted(
                java.util.Comparator.comparingInt((GTRecipe r) -> r.mFluidInputs.length)
                    .reversed())
            .findFirst()
            .orElse(null);
    }

    /** Required GT query, including native fallback recipes that are absent from getAllRecipes(). */
    public static GTRecipe require(RecipeMap<?> pool, ItemStack[] items, FluidStack... fluids) {
        GTRecipe recipe = query(pool, items, fluids);
        if (recipe == null) throw new IllegalStateException(
            "Missing native source: " + pool.unlocalizedName
                + " [items="
                + Arrays.toString(items)
                + ", fluids="
                + Arrays.toString(fluids)
                + "]");
        return recipe;
    }

    private static Set<Object> collectIdentities(ItemStack[] items, FluidStack[] fluids, Set<Integer> circuits) {
        Set<Object> result = new LinkedHashSet<>();
        if (items != null) for (ItemStack stack : items) {
            if (stack == null || stack.getItem() == null) continue;
            if (circuits != null && GTUtility.isAnyIntegratedCircuit(stack)) circuits.add(stack.getItemDamage());
            else result.add(recipeItemId(stack));
        }
        if (fluids != null) for (FluidStack stack : fluids) {
            if (stack != null && stack.getFluid() != null) result.add(stack.getFluid());
        }
        return result;
    }

    private static boolean containsFractionalPowder(ItemStack[] stacks) {
        if (stacks != null) for (ItemStack stack : stacks) {
            if (OrbitalMaterials.isFractionalDust(stack)) return true;
        }
        return false;
    }
}
