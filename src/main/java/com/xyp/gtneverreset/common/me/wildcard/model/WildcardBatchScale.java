package com.xyp.gtneverreset.common.me.wildcard.model;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.me.wildcard.model.io.FluidIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.PrefixIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.SimpleIOComponent;
import com.xyp.gtneverreset.utils.enums.ModsItemlist;

import gregtech.api.enums.ItemList;
import gregtech.common.items.ItemIntegratedCircuit;

/** Per-editor selection and reversible, whole-number scaling of the current draft. */
public final class WildcardBatchScale {

    private static final int HISTORY_LIMIT = 64;

    private final List<IWildcardIOComponent> inputs;
    private final List<IWildcardIOComponent> outputs;
    private final Map<IWildcardIOComponent, Boolean> linked = new IdentityHashMap<>();
    private final List<List<Change>> history = new ArrayList<>();

    public WildcardBatchScale(List<IWildcardIOComponent> inputs, List<IWildcardIOComponent> outputs) {
        this.inputs = inputs;
        this.outputs = outputs;
    }

    public boolean isLinked(IWildcardIOComponent row) {
        return !row.isEmpty() && linked.computeIfAbsent(row, WildcardBatchScale::defaultLink);
    }

    private static boolean defaultLink(IWildcardIOComponent row) {
        if (!(row instanceof SimpleIOComponent fixed)) return true;
        ItemStack stack = fixed.getStack();
        if (stack.getItem() instanceof ItemIntegratedCircuit) return false;
        for (ItemStack mold : Molds.STACKS) {
            if (stack.isItemEqual(mold)) return false;
        }
        return true;
    }

    public void setLinked(IWildcardIOComponent row, boolean value) {
        if (!row.isEmpty()) linked.put(row, value);
    }

    public int eligibleCount() {
        int count = 0;
        for (int i = 0; i < size(); i++) if (!rowAt(i).isEmpty()) count++;
        return count;
    }

    public int linkedCount() {
        int count = 0;
        for (int i = 0; i < size(); i++) if (isLinked(rowAt(i))) count++;
        return count;
    }

    public void toggleAll() {
        boolean select = linkedCount() < eligibleCount();
        for (int i = 0; i < size(); i++) setLinked(rowAt(i), select);
    }

    private int size() {
        return inputs.size() + outputs.size();
    }

    private IWildcardIOComponent rowAt(int index) {
        return index < inputs.size() ? inputs.get(index) : outputs.get(index - inputs.size());
    }

    /** Positive factors multiply. Negative factors divide exactly by their absolute value. */
    public boolean canScale(int factor) {
        boolean any = false;
        for (int i = 0; i < size(); i++) {
            IWildcardIOComponent row = rowAt(i);
            if (!isLinked(row)) continue;
            if (scaled(amount(row), factor) == 0) return false;
            any = true;
        }
        return any;
    }

    public List<Change> preview(int factor) {
        List<Change> changes = new ArrayList<>();
        for (int i = 0; i < size(); i++) {
            IWildcardIOComponent row = rowAt(i);
            if (!isLinked(row)) continue;
            long before = amount(row);
            changes.add(new Change(row, before, scaled(before, factor)));
        }
        return changes;
    }

    private static long scaled(long before, int factor) {
        if (before < 1 || before > Integer.MAX_VALUE) return 0;
        return switch (factor) {
            case 2, 4, 16 -> before <= Integer.MAX_VALUE / factor ? before * factor : 0;
            case -2, -4 -> before % factor == 0 ? before / -factor : 0;
            default -> 0;
        };
    }

    public boolean scale(int factor) {
        List<Change> changes = preview(factor);
        if (changes.isEmpty()) return false;
        for (Change change : changes) if (!change.valid()) return false;
        for (Change change : changes) setAmount(change.row(), change.after());
        if (history.size() == HISTORY_LIMIT) history.removeFirst();
        history.add(changes);
        return true;
    }

    public boolean canUndo() {
        if (history.isEmpty()) return false;
        List<Change> last = history.getLast();
        for (int i = 0; i < last.size(); i++) {
            Change change = last.get(i);
            IWildcardIOComponent row = change.row();
            if (row.isEmpty() || amount(row) != change.after() || !(inputs.contains(row) || outputs.contains(row)))
                return false;
        }
        return true;
    }

    public List<Change> undoPreview() {
        if (!canUndo()) return List.of();
        List<Change> result = new ArrayList<>();
        for (Change change : history.getLast()) result.add(new Change(change.row(), change.after(), change.before()));
        return result;
    }

    public boolean undo() {
        if (!canUndo()) return false;
        for (Change change : history.removeLast()) setAmount(change.row(), change.before());
        return true;
    }

    /** A manual edit breaks the chain at the most recent operation touching this component. */
    public void amountEdited(IWildcardIOComponent row) {
        for (int i = history.size() - 1; i >= 0; i--) {
            for (Change change : history.get(i)) {
                if (change.row() != row) continue;
                history.subList(0, i + 1)
                    .clear();
                return;
            }
        }
    }

    public void forget(IWildcardIOComponent row) {
        linked.remove(row);
        amountEdited(row);
    }

    public void reset() {
        linked.clear();
        history.clear();
    }

    public static long amount(IWildcardIOComponent row) {
        if (row instanceof PrefixIOComponent prefix) return prefix.getAmount();
        if (row instanceof SimpleIOComponent fixed) return fixed.getAmount();
        if (row instanceof FluidIOComponent fluid) return fluid.getAmount();
        throw new IllegalArgumentException("Unknown wildcard component " + row.typeKey());
    }

    public static void setAmount(IWildcardIOComponent row, long amount) {
        amount = Math.max(1L, Math.min(Integer.MAX_VALUE, amount));
        if (row instanceof PrefixIOComponent prefix) prefix.setAmount((int) amount);
        else if (row instanceof SimpleIOComponent fixed) fixed.setAmount(amount);
        else if (row instanceof FluidIOComponent fluid) fluid.setAmount(amount);
        else throw new IllegalArgumentException("Unknown wildcard component " + row.typeKey());
    }

    /** An invalid operation has no positive result, so that its row can be identified in the tooltip. */
    public record Change(IWildcardIOComponent row, long before, long after) {

        public boolean valid() {
            return after != 0;
        }
    }

    // The general mold catalog also contains lenses and nanites, which can be regular ingredients.
    private static final class Molds {

        private static final List<ItemStack> STACKS = collect();

        private static List<ItemStack> collect() {
            List<ItemStack> stacks = new ArrayList<>();
            for (ItemList item : ItemList.values()) {
                String name = item.name();
                if (!name.startsWith("Shape_Mold_") && !name.startsWith("Shape_Extruder_")) continue;
                ItemStack mold = item.getInternalStack_unsafe();
                if (mold != null) stacks.add(mold);
            }
            for (ModsItemlist item : ModsItemlist.values()) {
                String name = item.name();
                if (!name.startsWith("SingleUse") || !name.endsWith("Mold")) continue;
                ItemStack mold = item.get(1);
                if (mold != null) stacks.add(mold);
            }
            return stacks;
        }
    }
}
