package com.xyp.gtneverreset.common.crafting.line;

import java.math.BigInteger;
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
import gregtech.api.util.GTUtility;
import gregtech.api.util.ParallelHelper;

/** Immutable compilation of one ordered batch. Only recipe references and coefficients are saved. */
public final class LinePlan {

    public static final int MAX_STEPS = 128;
    public static final int MAX_RUNS = 1280000;
    public static final LinePlan EMPTY = new LinePlan(List.of());

    public final List<Step> steps;
    public final int runs;
    public final long workTicks;
    public final BigInteger energy;
    public final int peak;
    public final Map<LineMaterial, Long> inputs, outputs, reserves;
    public final List<Chance> chances;
    private final int[] moduleLevels = new int[LineRecipe.GROUPS.size()];

    private LinePlan(List<Step> steps) {
        this.steps = List.copyOf(steps);
        int count = 0, voltage = 0;
        long time = 0;
        BigInteger eu = BigInteger.ZERO;
        Map<LineMaterial, Long> balances = new LinkedHashMap<>(), debt = new LinkedHashMap<>(),
            tools = new LinkedHashMap<>();
        List<Chance> random = new ArrayList<>();
        for (Step step : steps) {
            GTRecipe recipe = step.recipe.source();
            int module = step.recipe.module();
            moduleLevels[module] = Math.max(moduleLevels[module], LineRecipe.moduleLevel(recipe));
            count = Math.addExact(count, step.runs);
            voltage = Math.max(voltage, recipe.mEUt);
            long ticks = (long) recipe.mDuration * step.runs;
            time = Math.addExact(time, ticks);
            eu = eu.add(
                BigInteger.valueOf(ticks)
                    .multiply(BigInteger.valueOf(recipe.mEUt)));
            step.visit((key, amount, chance) -> {
                if (amount == 0) {
                    if (!key.fluid() && !GTUtility.isAnyIntegratedCircuit(key.itemStack())) tools.put(key, 1L);
                } else if (chance != 10000) {
                    if (chance > 0) random.add(new Chance(key, amount, step.runs, chance));
                } else {
                    long balance = balances.merge(key, Math.multiplyExact(amount, step.runs), Math::addExact);
                    if (balance < 0) debt.merge(key, -balance, Math::max);
                }
            });
        }
        Map<LineMaterial, Long> in = new LinkedHashMap<>(), out = new LinkedHashMap<>();
        balances.forEach((key, balance) -> {
            if (balance < 0) in.put(key, -balance);
            if (balance > 0) out.put(key, balance);
            // A later step cannot retroactively supply an earlier step. Keep that shortfall in the input bus.
            long seed = debt.getOrDefault(key, 0L) - in.getOrDefault(key, 0L);
            if (seed > 0) tools.merge(key, seed, Math::max);
        });
        runs = count;
        workTicks = time;
        peak = voltage;
        energy = eu;
        inputs = Collections.unmodifiableMap(in);
        outputs = Collections.unmodifiableMap(out);
        reserves = Collections.unmodifiableMap(tools);
        chances = List.copyOf(random);
    }

    public int required(int module) {
        return module < moduleLevels.length ? moduleLevels[module] : 0;
    }

    public boolean executable() {
        return !inputs.isEmpty() && (!outputs.isEmpty() || !chances.isEmpty());
    }

    public LinePlan append(LineRecipe recipe) {
        if (recipe == null || steps.size() >= MAX_STEPS || runs >= MAX_RUNS) return null;
        List<Step> next = new ArrayList<>(steps);
        next.add(new Step(recipe, 1));
        return new LinePlan(next);
    }

    public LinePlan edit(int index, int multiple) {
        if (index < 0 || index >= steps.size() || multiple < 0 || multiple > MAX_RUNS) return null;
        List<Step> next = new ArrayList<>(steps);
        Step previous = next.get(index);
        if (runs - previous.runs + multiple > MAX_RUNS) return null;
        if (multiple == 0) next.remove(index);
        else next.set(index, new Step(previous.recipe, multiple));
        return new LinePlan(next);
    }

    public LinePlan move(int index, int offset) {
        int target = index + offset;
        if (index < 0 || index >= steps.size() || target < 0 || target >= steps.size()) return null;
        List<Step> next = new ArrayList<>(steps);
        Collections.swap(next, index, target);
        return new LinePlan(next);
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
        return new LinePlan(next);
    }

    public Map<LineMaterial, Long> roll() {
        if (chances.isEmpty()) return outputs;
        Map<LineMaterial, Long> result = new LinkedHashMap<>(outputs);
        for (Chance chance : chances) {
            long rolled = chance.amount
                * ParallelHelper.calculateIntegralChancedOutputMultiplier(chance.probability, chance.runs);
            if (rolled > 0) result.merge(chance.material, rolled, Math::addExact);
        }
        return result;
    }

    public static final int MAX_CODE = 24000;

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
        if (code == null || code.length() > MAX_CODE || !code.startsWith("GTNR1;")) return null;
        String[] records = code.substring(6)
            .split(";", -1);
        if (records.length > frame.stepLimit()) return null;
        int capacity = frame.runLimit();
        List<Step> steps = new ArrayList<>();
        for (String record : records) {
            String[] parts = record.split(",", -1);
            if (parts.length != 3 || parts[1].length() != 64 || parts[0].length() > 160) return null;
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
        return new LinePlan(steps);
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
        return new LinePlan(steps);
    }

    public record Step(LineRecipe recipe, int runs) {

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
                if (fluid != null && fluid.amount > 0)
                    visitor.accept(LineMaterial.of(fluid), fluid.amount, r.getFluidOutputChance(i));
            }
        }
    }

    @FunctionalInterface
    public interface IngredientVisitor {

        void accept(LineMaterial key, long signedAmount, int chance);
    }

    public record Chance(LineMaterial material, long amount, int runs, int probability) {}
}
