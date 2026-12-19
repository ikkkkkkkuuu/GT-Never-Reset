package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PlatinumProcessingRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PlatinumProcessingRecipes.Stage;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PlatinumProcessingRecipes.Stages;
import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog.Route;
import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeSupport.TimeKey;

import gregtech.api.enums.GTValues;
import gregtech.api.util.GTUtility.FluidId;
import gregtech.api.util.GTUtility.ItemId;

/** Exact net material and machine work for one sample of a finished product. */
final class OrbitalLineBatch {

    private static final BigInteger MAX = BigInteger.valueOf(Integer.MAX_VALUE);
    private final Map<Object, BigInteger> amounts = new LinkedHashMap<>();
    private final Map<TimeKey, BigInteger> ticks = new LinkedHashMap<>();
    private final Set<Object> tools = new LinkedHashSet<>();
    private final Set<Object> products = new LinkedHashSet<>();
    private final Set<Route> included = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
    private Object feed;

    OrbitalLineBatch(Route target) {
        feed = target.root();
        products.addAll(target.targets());
        add(target, BigInteger.ONE);
        if (target.selector() != null) tools.add(target.selector());
    }

    private void add(Route route, BigInteger scale) {
        var data = route.data();
        included.add(route);
        data.inputs.forEach(
            (k, v) -> amounts.merge(
                k,
                scale.multiply(BigInteger.valueOf(v))
                    .negate(),
                BigInteger::add));
        data.outputs.forEach((k, v) -> amounts.merge(k, scale.multiply(BigInteger.valueOf(v)), BigInteger::add));
        data.times.forEach((k, v) -> ticks.merge(k, scale.multiply(BigInteger.valueOf(v)), BigInteger::add));
        tools.addAll(data.catalysts.keySet());
        amounts.values()
            .removeIf(v -> v.signum() == 0);
    }

    private boolean consumes(Object key) {
        return amounts.getOrDefault(key, BigInteger.ZERO)
            .signum() < 0;
    }

    private boolean produces(Object key) {
        return amounts.getOrDefault(key, BigInteger.ZERO)
            .signum() > 0;
    }

    // For coproducts, run a supplier only enough times to cover the largest outstanding deficit.
    boolean supply(Route source, Set<Object> outputs) {
        if (included.contains(source)) return false;
        Object link = null;
        BigInteger demand = BigInteger.ZERO, yield = BigInteger.ONE;
        for (Object key : outputs) {
            if (!consumes(key) || !source.data().outputs.containsKey(key)) continue;
            var need = amounts.get(key)
                .negate();
            var made = BigInteger.valueOf(source.data().outputs.get(key));
            if (need.multiply(yield)
                .compareTo(made.multiply(demand)) > 0) {
                demand = need;
                yield = made;
                link = key;
            }
        }
        if (link == null) return false;
        if (consumes(feed) && source.data().outputs.containsKey(feed)) feed = source.root();
        // A hydrogen-producing cracking route must not consume more hydrogen in its own feed preparation.
        for (var key : products) if (produces(key) && source.data().inputs.containsKey(key)
            && amounts.get(key)
                .multiply(yield)
                .compareTo(
                    BigInteger.valueOf(source.data().inputs.get(key))
                        .multiply(demand))
                <= 0)
            return false;
        balance(source, demand, yield);
        return true;
    }

    boolean process(Route next) {
        if (included.contains(next) || !produces(next.root())) return false;
        balance(next, amounts.get(next.root()), BigInteger.valueOf(next.data().inputs.get(next.root())));
        products.addAll(next.targets());
        return true;
    }

    private void balance(Route route, BigInteger amount, BigInteger perOperation) {
        var gcd = amount.gcd(perOperation);
        var scale = perOperation.divide(gcd);
        if (!scale.equals(BigInteger.ONE)) {
            amounts.replaceAll((k, v) -> v.multiply(scale));
            ticks.replaceAll((k, v) -> v.multiply(scale));
        }
        add(route, amount.divide(gcd));
    }

    Signature signature() {
        return new Signature(Map.copyOf(amounts), Set.copyOf(tools), Map.copyOf(ticks));
    }

    record Signature(Map<Object, BigInteger> amounts, Set<Object> tools, Map<TimeKey, BigInteger> ticks) {}

    void register(String title) {
        int power = 0;
        BigInteger work = BigInteger.ZERO;
        BigInteger divisor = BigInteger.ZERO;
        BigInteger largest = BigInteger.ZERO;
        for (var amount : amounts.values()) {
            divisor = divisor.gcd(amount.abs());
            largest = largest.max(amount.abs());
        }
        for (var e : ticks.entrySet()) {
            int eut = e.getKey()
                .recipe().mEUt;
            power = Math.max(power, eut);
            work = work.add(
                e.getValue()
                    .multiply(BigInteger.valueOf(eut)));
        }
        if (divisor.signum() == 0 || power <= 0 || work.signum() <= 0)
            throw new IllegalStateException("empty production line");
        // A pattern carries int quantities. Preserve exact ratios when possible. For larger batches use
        // the same conservative convention as Platinum Gate: ceil costs and floor yields at the boundary.
        // A few native plasma recipes use the last amps of a tier. Keep the work in the duration.
        for (int i = 1; i < GTValues.V.length; i++) if (power <= GTValues.V[i]) {
            power = (int) Math.min(power, GTValues.VP[i]);
            break;
        }
        BigInteger limit = MAX.multiply(BigInteger.valueOf(power));
        BigInteger scale = divisor.max(ceil(largest, MAX))
            .max(ceil(work, limit));
        int duration = ceil(work, scale.multiply(BigInteger.valueOf(power))).intValueExact();
        List<Stage> stages = new ArrayList<>();
        for (var e : ticks.entrySet()) {
            var source = e.getKey();
            double energy = e.getValue()
                .doubleValue() / scale.doubleValue()
                * source.recipe().mEUt;
            if (!(energy > 0) || !Double.isFinite(energy)) throw new ArithmeticException("invalid stage work");
            stages.add(new Stage(source.map(), source.recipe(), energy));
        }
        List<ItemStack> items = new ArrayList<>(), results = new ArrayList<>();
        List<FluidStack> fluids = new ArrayList<>(), liquids = new ArrayList<>();
        Set<Object> order = new LinkedHashSet<>();
        order.add(feed);
        order.addAll(products);
        order.addAll(amounts.keySet());
        boolean hasProduct = false;
        for (var key : order) {
            var amount = amounts.get(key);
            if (amount == null) continue;
            boolean input = amount.signum() < 0;
            int n = (input ? ceil(amount.negate(), scale) : amount.divide(scale)).intValueExact();
            if (n == 0) continue;
            if (!input && products.contains(key)) hasProduct = true;
            if (key instanceof ItemId id) (input ? items : results).add(id.getItemStack(n));
            else(input ? fluids : liquids).add(((FluidId) key).getFluidStack(n));
        }
        if (items.isEmpty() && fluids.isEmpty() || !hasProduct)
            throw new IllegalStateException("no net input or terminal product");
        for (Object key : tools) {
            if (key instanceof ItemId id && !consumes(key)) items.add(id.getItemStack(0));
        }
        var builder = GTValues.RA.stdBuilder()
            .itemInputsUnified(items.toArray(ItemStack[]::new))
            .fluidInputs(fluids.toArray(FluidStack[]::new))
            .itemOutputs(results.toArray(ItemStack[]::new))
            .fluidOutputs(liquids.toArray(FluidStack[]::new))
            .duration(duration)
            .eut(power)
            .recipeCategory(GTNRRecipeMaps.ORBITAL_LINE_CATEGORIES.forLine(title))
            .metadata(PlatinumProcessingRecipes.STAGES, new Stages(title, List.copyOf(stages)))
            .ignoreCollision();
        // Building the GT input cache strips tags from non-sensitive templates, including culture dishes.
        if (items.stream()
            .anyMatch(ItemStack::hasTagCompound)) builder.nbtSensitive();
        if (builder.addTo(GTNRRecipeMaps.ORBITAL_LINES)
            .isEmpty()) throw new IllegalStateException("line rejected by map");
    }

    private static BigInteger ceil(BigInteger n, BigInteger d) {
        return n.add(d)
            .subtract(BigInteger.ONE)
            .divide(d);
    }
}
