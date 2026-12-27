package com.xyp.gtneverreset.common.crafting.line;

import java.math.BigInteger;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.FluidStack;

import gregtech.api.util.GTRecipe;

/** Immutable compilation of one ordered batch. Only recipe references and coefficients are saved. */
public final class LinePlan {

    public static final int MAX_STEPS = 999;
    public static final int MAX_RUNS = 99_900_000;
    private static final int MAX_MAP_LENGTH = 160;
    public static final int MAX_CODE = 512 * 1024;
    public static final LinePlan EMPTY = new LinePlan(List.of());

    public final List<Step> steps;
    public final int runs;
    public final long workTicks;
    public final BigInteger energy;
    public final long peak;
    public final int minimumCore;
    public final Map<LineMaterial, Long> inputs, outputs, retained;
    public final Map<Object, Long> requiredInputs, requiredStock;
    private final int[] moduleLevels = new int[LineRecipe.GROUPS.size()];

    private LinePlan(List<Step> steps) {
        this.steps = List.copyOf(steps);
        int count = 0, core = 1;
        long time = 0, power = 0;
        Map<LineMaterial, Long> in = new LinkedHashMap<>(), out = new LinkedHashMap<>();
        Map<LineMaterial, Long> fixtures = new LinkedHashMap<>();
        Map<LineMaterial, BigInteger> weighted = new LinkedHashMap<>();
        for (Step step : steps) {
            GTRecipe recipe = step.recipe.source();
            int module = step.recipe.module();
            moduleLevels[module] = Math.max(moduleLevels[module], step.recipe.moduleLevel());
            core = Math.max(core, step.recipe.minimumCore());
            count = Math.addExact(count, step.runs);
            power = Math.addExact(power, recipe.mEUt);
            time += step.batchTicks();
            step.recipe.retained()
                .forEach((key, amount) -> fixtures.merge(key, amount, Math::max));
            step.visit((key, amount, chance) -> {
                if (amount < 0) {
                    in.merge(key, -amount * step.runs, Math::addExact);
                } else if (amount > 0 && chance > 0) {
                    BigInteger share = BigInteger.valueOf(amount * step.runs)
                        .multiply(BigInteger.valueOf(chance));
                    weighted.merge(key, share, BigInteger::add);
                }
            });
        }

        // Round after pooling identical outputs, then cancel across the whole line, regardless of step order.
        Map<Object, ArrayDeque<LineMaterial>> consumers = new LinkedHashMap<>();
        in.keySet()
            .forEach(
                key -> consumers.computeIfAbsent(key.inputKey(), k -> new ArrayDeque<>())
                    .add(key));
        weighted.forEach((key, sum) -> {
            long produced = sum.divide(BigInteger.valueOf(10000))
                .longValueExact();
            var matches = consumers.get(key.inputKey());
            while (produced > 0 && matches != null && !matches.isEmpty()) {
                var input = matches.peek();
                long needed = in.get(input);
                if (needed > produced) {
                    in.put(input, needed - produced);
                    return;
                }
                produced -= needed;
                in.remove(matches.remove());
            }
            if (produced > 0) out.put(key, produced);
        });
        Map<Object, Long> needed = new LinkedHashMap<>();
        in.forEach((key, amount) -> needed.merge(key.inputKey(), amount, Math::addExact));
        runs = count;
        workTicks = time;
        peak = power;
        minimumCore = core;
        energy = BigInteger.valueOf(time)
            .multiply(BigInteger.valueOf(power));
        inputs = Collections.unmodifiableMap(in);
        outputs = Collections.unmodifiableMap(out);
        requiredInputs = Collections.unmodifiableMap(needed);
        retained = Collections.unmodifiableMap(fixtures);
        if (fixtures.isEmpty()) requiredStock = requiredInputs;
        else {
            Map<Object, Long> stock = new LinkedHashMap<>(needed);
            fixtures.forEach((key, amount) -> stock.merge(key.inputKey(), amount, Math::addExact));
            requiredStock = Collections.unmodifiableMap(stock);
        }
    }

    /** Compile already resolved recipe steps with the same global limits used for saved lines. */
    public static LinePlan of(List<Step> steps) {
        if (steps.size() > MAX_STEPS) return null;
        int remaining = MAX_RUNS;
        for (var step : steps) {
            if (step == null || step.recipe == null || step.runs < 1 || step.runs > remaining) return null;
            remaining -= step.runs;
        }
        return compile(steps);
    }

    static LinePlan compile(List<Step> steps) {
        try {
            return new LinePlan(steps);
        } catch (ArithmeticException overflow) {
            // A modded stack may exceed long capacity when several very large outputs are combined.
            return null;
        }
    }

    public int required(int module) {
        return module < moduleLevels.length ? moduleLevels[module] : 0;
    }

    public boolean executable() {
        return !outputs.isEmpty() && workTicks > 0 && peak > 0;
    }

    public LinePlan append(LineRecipe recipe) {
        if (recipe == null || steps.size() >= MAX_STEPS || runs >= MAX_RUNS) return null;
        List<Step> next = new ArrayList<>(steps);
        next.add(new Step(recipe, 1));
        return compile(next);
    }

    public LinePlan edit(int index, int multiple) {
        if (index < 0 || index >= steps.size() || multiple < 0 || multiple > MAX_RUNS) return null;
        List<Step> next = new ArrayList<>(steps);
        Step previous = next.get(index);
        if (runs - previous.runs + multiple > MAX_RUNS) return null;
        if (multiple == 0) next.remove(index);
        else next.set(index, new Step(previous.recipe, multiple));
        return compile(next);
    }

    public LinePlan move(int index, int offset) {
        int target = index + offset;
        if (index < 0 || index >= steps.size() || target < 0 || target >= steps.size()) return null;
        List<Step> next = new ArrayList<>(steps);
        Collections.swap(next, index, target);
        return compile(next);
    }

    public LinePlan rescale(int factor, int capacity) {
        if (steps.isEmpty()) return null;
        int[] balanced = factor == 0 ? LineBalancer.balance(steps, capacity) : null;
        if (factor == 0 && balanced == null) return null;
        List<Step> next = new ArrayList<>();
        for (int i = 0; i < steps.size(); i++) {
            Step step = steps.get(i);
            if (factor < 0 && step.runs % 2 != 0) return null;
            int count = factor == 0 ? balanced[i] : factor < 0 ? step.runs / 2 : step.runs * 2;
            if (count > capacity) return null;
            capacity -= count;
            next.add(new Step(step.recipe, count));
        }
        return compile(next);
    }

    public String exportBoxCode() {
        return BoxRoutingCode.encode(steps);
    }

    public String exportCode() {
        StringBuilder result = new StringBuilder("GTNR1");
        for (Step step : steps) result.append(';')
            .append(step.recipe.map())
            .append(',')
            .append(step.recipe.id())
            .append(',')
            .append(step.runs);
        return result.toString();
    }

    public static LinePlan importCode(String code, LineHardware frame) {
        if (code == null || code.length() > MAX_CODE || frame.stepLimit() == 0) return null;
        code = code.trim();
        if (!code.startsWith("GTNR1;")) return BoxRoutingCode.decode(code, frame);
        String[] records = code.substring(6)
            .split(";", frame.stepLimit() + 1);
        if (records.length > frame.stepLimit()) return null;
        int capacity = frame.runLimit();
        List<Step> steps = new ArrayList<>();
        for (String record : records) {
            String[] parts = record.split(",", 4);
            if (parts.length != 3 || parts[1].length() != 64 || parts[0].length() > MAX_MAP_LENGTH) return null;
            int count;
            try {
                count = Integer.parseInt(parts[2]);
            } catch (NumberFormatException ex) {
                return null;
            }
            if (count <= 0 || count > capacity) return null;
            capacity -= count;
            LineRecipe recipe = LineRecipe.resolve(parts[0], parts[1]);
            if (recipe == null) return null;
            steps.add(new Step(recipe, count));
        }
        return compile(steps);
    }

    public NBTTagList save() {
        NBTTagList list = new NBTTagList();
        for (Step step : steps) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setString("pool", step.recipe.map());
            tag.setString("recipe", step.recipe.id());
            tag.setInteger("runs", step.runs);
            list.appendTag(tag);
        }
        return list;
    }

    public static LinePlan load(NBTTagList list) {
        if (list.tagCount() > MAX_STEPS) return null;
        int remaining = MAX_RUNS;
        List<Step> steps = new ArrayList<>();
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            int count = tag.getInteger("runs");
            if (count < 1 || count > remaining) return null;
            LineRecipe recipe = LineRecipe.resolve(tag.getString("pool"), tag.getString("recipe"));
            if (recipe == null) return null;
            steps.add(new Step(recipe, count));
            remaining -= count;
        }
        return compile(steps);
    }

    public record Step(LineRecipe recipe, int runs) {

        public long batchTicks() {
            // Production time follows a logistic curve around 2,000 runs and saturates at 5,000 single runs.
            return (long) (recipe.source().mDuration * 5000D / (1 + Math.exp((2000D - runs) / 320D)));
        }

        public void visit(IngredientVisitor visitor) {
            GTRecipe r = recipe.source();
            for (ItemStack item : r.mInputs)
                if (item != null) visitor.accept(LineMaterial.of(item), -(long) item.stackSize, 10000);
            for (FluidStack fluid : r.mFluidInputs)
                if (fluid != null) visitor.accept(LineMaterial.of(fluid), -(long) fluid.amount, 10000);
            for (int i = 0; i < r.mOutputs.length; i++) {
                ItemStack item = r.mOutputs[i];
                if (item != null && item.stackSize > 0)
                    visitor.accept(LineMaterial.of(item), item.stackSize, r.getOutputChance(i));
            }
            for (int i = 0; i < r.mFluidOutputs.length; i++) {
                FluidStack fluid = r.mFluidOutputs[i];
                if (fluid != null && fluid.amount > 0) visitor.accept(LineMaterial.of(fluid), fluid.amount, 10000);
            }
        }
    }

    @FunctionalInterface
    public interface IngredientVisitor {

        void accept(LineMaterial key, long signedAmount, int chance);
    }

}
