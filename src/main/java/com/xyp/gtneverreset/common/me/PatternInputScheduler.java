package com.xyp.gtneverreset.common.me;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.item.ItemStack;

import org.apache.commons.lang3.ArrayUtils;

import com.xyp.gtneverreset.common.machine.hatch.CircuitMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.hatch.CircuitMEPatternMirror;
import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternBuffer;
import com.xyp.gtneverreset.common.machine.hatch.CrossRecipeMEPatternMirror;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME.PatternSlot;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputSlave;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;

import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.ResultInsufficientPower;
import gregtech.api.recipe.check.SingleRecipeCheck;
import gregtech.common.tileentities.machines.IDualInputHatch;
import gregtech.common.tileentities.machines.IDualInputInventory;
import gregtech.common.tileentities.machines.IDualInputInventoryWithPattern;
import it.unimi.dsi.fastutil.ints.IntArrayFIFOQueue;

/** Keeps pattern inventories separate while sharing the machine's transaction and scheduling budget. */
public final class PatternInputScheduler {

    private int cursor;
    private SlotPriority priority;
    private PassEntries passEntries;
    private final IntArrayFIFOQueue repeatCandidates = new IntArrayFIFOQueue();
    private int nextIndex;
    private int untried;
    private int remainingOnResume = -1;
    private int selectedIndex = -1;
    private Entry selected;
    private boolean startedInPass;
    private int firstPowerWait = -1;
    private final Map<IDualInputHatch, CheckedHatch> checkedHatches = new IdentityHashMap<>();
    private CheckedHatch[] scan;
    private RecipeMap<?> scanMap;
    private SingleRecipeCheck scanLock;
    private long scanPower;
    private CheckRecipeResult skippedFailure = CheckRecipeResultRegistry.NO_RECIPE;

    /** A resumed scan may skip native fallback only when its slot order and inputs are unchanged. */
    private static final class CheckedHatch {

        private final WeakReference<IDualInputHatch> hatch;
        private final WeakReference<SuperMTEHatchCraftingInputME> master;
        private final long revision;
        private final boolean reversed;
        private final BitSet active;
        private ResultInsufficientPower powerFailure;
        private boolean needsRetry;

        private CheckedHatch(IDualInputHatch hatch, SuperMTEHatchCraftingInputME master, BitSet active) {
            this.hatch = new WeakReference<>(hatch);
            this.master = new WeakReference<>(master);
            revision = master.getPatternInputRevision();
            reversed = isReversed(hatch);
            this.active = active;
        }

        private boolean matches(IDualInputHatch hatch, SuperMTEHatchCraftingInputME master) {
            return master != null && this.hatch.get() == hatch
                && this.master.get() == master
                && revision == master.getPatternInputRevision()
                && reversed == isReversed(hatch);
        }
    }

    private record Entry(IDualInputHatch hatch, IDualInputInventory inventory, ItemStack[] shared) {

        private RecipeThreadProcessingLogic.RecipeInputs inputs() {
            if (shared != null && shared.length == 0
                && inventory instanceof CircuitMEPatternBuffer.CircuitSlot circuit
                && hasActiveIndex(hatch)) return circuit.recipeInputs();
            return new RecipeThreadProcessingLogic.RecipeInputs(
                ArrayUtils.addAll(shared, inventory.getItemInputs()),
                inventory.getFluidInputs());
        }
    }

    /** The mask is fixed for this pass. Materials and empty slots are examined only when a slot gets its turn. */
    private static final class IndexedHatch {

        private final IDualInputHatch hatch;
        private final SuperMTEHatchCraftingInputME master;
        private final BitSet active;
        private final boolean reversed;
        private ItemStack[] shared;

        private IndexedHatch(IDualInputHatch hatch, SuperMTEHatchCraftingInputME master) {
            this.hatch = hatch;
            this.master = master;
            active = master.snapshotActivePatternSlots();
            reversed = isReversed(hatch);
        }

        private int next(int from) {
            if (!reversed) return active.nextSetBit(from);
            int last = master.getPatternCount() - 1;
            if (from > last) return -1;
            int index = active.previousSetBit(last - from);
            return index < 0 ? -1 : last - index;
        }

        private PatternSlot<?> activeSlot(int index) {
            return master.activePatternSlot(reversed ? master.getPatternCount() - 1 - index : index);
        }

        private Entry get(int index) {
            var slot = activeSlot(index);
            if (slot == null) return null;
            if (shared == null) shared = master.getSharedItems();
            return new Entry(hatch, slot, shared);
        }
    }

    /** Built-in hatches use physical positions, so a slot disappearing before the cursor never shifts it. */
    private static final class PassEntries {

        private static final PassEntries EMPTY = new PassEntries(0, true);

        private final IndexedHatch[] indexed;
        private final List<Entry> external;
        private int width;
        private int size;

        private PassEntries(int count, boolean allIndexed) {
            indexed = allIndexed ? new IndexedHatch[count] : null;
            external = allIndexed ? null : new ArrayList<>();
        }

        private void add(int owner, IDualInputHatch hatch, SuperMTEHatchCraftingInputME master) {
            var group = new IndexedHatch(hatch, master);
            indexed[owner] = group;
            width = Math.max(width, master.getPatternCount());
            size += group.active.cardinality();
        }

        private int next(int from) {
            if (indexed == null) return from % size;
            int owner = from / width;
            int start = from % width;
            // Wrap once, including the prefix of the first hatch.
            for (int i = 0; i <= indexed.length; i++) {
                if (owner >= indexed.length) {
                    owner = 0;
                    start = 0;
                }
                if (indexed[owner] != null) {
                    int slot = indexed[owner].next(start);
                    if (slot >= 0) return owner * width + slot;
                }
                owner++;
                start = 0;
            }
            throw new IllegalStateException("Nonempty pattern pass has no active slot");
        }

        private Entry get(int index) {
            return indexed == null ? external.get(index) : indexed[index / width].get(index % width);
        }

        private boolean canRepeat(int index, IDualInputInventory inventory) {
            // Retire an exhausted slot immediately instead of revisiting a full lap of stale bits.
            if (indexed == null) return !inventory.isEmpty();
            return indexed[index / width].activeSlot(index % width) == inventory;
        }
    }

    /** Hints affect order only. Each selection still uses the same live recipe check and transaction. */
    private static final class SlotPriority {

        private static final int MIN_ACTIVE_SLOTS = 64;
        private static final int PRIORITY_PASSES = 3;
        private final WeakReference<SuperMTEHatchCraftingInputME> owner;
        private final BitSet misses = new BitSet();
        private final BitSet pending = new BitSet();
        private final BitSet preferred = new BitSet();
        private long revision;
        private int priorityCursor;
        private int ordinaryCursor;
        private int probeCursor;
        private int passesUntilProbe;
        private boolean first;
        private boolean active;

        private SlotPriority(SuperMTEHatchCraftingInputME master, int cursor) {
            owner = new WeakReference<>(master);
            revision = master.getPatternInputRevision();
            priorityCursor = ordinaryCursor = probeCursor = cursor;
        }

        private void begin(IndexedHatch source, boolean resume, int firstPowerWait) {
            if (!resume) {
                pending.clear();
                pending.or(source.active);
                // The periodic full-ring probe keeps its turn. Resume preferred work at the skipped order.
                if (firstPowerWait >= 0) priorityCursor = firstPowerWait;
            }
            preferred.clear();
            revision = source.master.collectPatternDeliveries(revision, preferred);
            misses.and(source.active);
            misses.andNot(preferred);
            if (!resume) active = misses.cardinality() * 2 >= source.active.cardinality();
            if (!active) return;
            preferred.clear();
            preferred.or(pending);
            preferred.andNot(misses);
            first = true;
        }

        private int next() {
            int slot;
            // Reserve every fourth first attempt for the full ring, before other jobs spend the available power.
            if (first && passesUntilProbe == 0) {
                slot = nextSlot(pending, probeCursor);
                probeCursor = slot + 1;
                passesUntilProbe = PRIORITY_PASSES;
            } else {
                if (first) passesUntilProbe--;
                if (!preferred.isEmpty()) {
                    slot = nextSlot(preferred, priorityCursor);
                    priorityCursor = slot + 1;
                } else {
                    slot = nextSlot(pending, ordinaryCursor);
                    ordinaryCursor = slot + 1;
                }
            }
            first = false;
            pending.clear(slot);
            preferred.clear(slot);
            return slot;
        }

        private static int nextSlot(BitSet slots, int cursor) {
            int index = slots.nextSetBit(cursor);
            return index < 0 ? slots.nextSetBit(0) : index;
        }
    }

    private void preparePriority(boolean trackFallback) {
        var groups = passEntries.indexed;
        if (!trackFallback || passEntries.size < SlotPriority.MIN_ACTIVE_SLOTS
            || groups == null
            || groups.length != 1
            || !(groups[0].hatch instanceof CrossRecipeMEPatternBuffer)) {
            priority = null;
            return;
        }
        var source = groups[0];
        boolean resume = remainingOnResume >= 0 && scan != null;
        if (priority == null || priority.owner.get() != source.master) {
            priority = new SlotPriority(source.master, cursor);
            if (resume) invalidateScan();
        }
        // Only an unchanged failed scan may skip native fallback. Keep its exact unvisited slot set.
        priority.begin(source, resume && scan != null, firstPowerWait);
    }

    private PassEntries entries(List<IDualInputHatch> hatches, boolean trackFallback) {
        if (hatches.isEmpty()) {
            scan = null;
            return PassEntries.EMPTY;
        }
        var masters = new SuperMTEHatchCraftingInputME[hatches.size()];
        boolean allIndexed = true;
        for (int i = 0; i < masters.length; i++) {
            masters[i] = indexedMaster(hatches.get(i));
            if (masters[i] == null) allIndexed = false;
        }
        PassEntries entries = new PassEntries(masters.length, allIndexed);
        Set<IDualInputInventory> seen = allIndexed ? null : Collections.newSetFromMap(new IdentityHashMap<>());
        Set<SuperMTEHatchCraftingInputME> seenMasters = masters.length < 2 ? null
            : Collections.newSetFromMap(new IdentityHashMap<>());
        boolean resuming = remainingOnResume >= 0;
        if (!trackFallback) scan = null;
        else if (!resuming) scan = new CheckedHatch[masters.length];
        else if (scan != null && (!allIndexed || scan.length != masters.length)) scan = null;
        for (int i = 0; i < masters.length; i++) {
            IDualInputHatch hatch = hatches.get(i);
            var master = masters[i];
            boolean firstOccurrence = master != null && (seenMasters == null || seenMasters.add(master));
            if (!firstOccurrence && scan != null && scan[i] != null) invalidateScan();
            boolean complete = firstOccurrence;
            if (allIndexed) {
                if (!firstOccurrence) continue;
                entries.add(i, hatch, master);
            } else {
                ItemStack[] shared = hatch.getSharedItems();
                for (var it = master == null ? hatch.inventories() : activeInventories(hatch, master); it.hasNext();) {
                    IDualInputInventory inventory = it.next();
                    if (!seen.add(inventory)) {
                        complete = false;
                    } else if (master != null || !inventory.isEmpty()) {
                        entries.external.add(new Entry(hatch, inventory, shared));
                        entries.size++;
                    }
                }
            }
            if (scan == null || !complete) continue;
            BitSet active = allIndexed ? entries.indexed[i].active : null;
            if (!resuming) scan[i] = new CheckedHatch(hatch, master, active);
            CheckedHatch checked = scan[i];
            if (resuming && (checked == null || active == null
                || !active.equals(checked.active)
                || checked.hatch.get() != hatch
                || checked.master.get() != master
                || checked.reversed != isReversed(hatch))) {
                invalidateScan();
            } else if (!resuming || checked.matches(hatch, master)) {
                checkedHatches.put(hatch, checked);
            } else {
                // Identical slot positions preserve the other hatches' completed intervals.
                checked.needsRetry = true;
            }
        }
        return entries;
    }

    /** A changed prefix can consume the remaining attempts before another hatch gets a turn. */
    private void invalidateScan() {
        scan = null;
        checkedHatches.clear();
    }

    /** Returns the indexed view for a built-in hatch or its mirror, or null for an unrecognized implementation. */
    public static Iterator<? extends IDualInputInventory> activeInventories(IDualInputHatch hatch) {
        var master = indexedMaster(hatch);
        return master == null ? null : activeInventories(hatch, master);
    }

    private static Iterator<? extends IDualInputInventory> activeInventories(IDualInputHatch hatch,
        SuperMTEHatchCraftingInputME master) {
        return master.activeInventories(isReversed(hatch));
    }

    private static boolean isReversed(IDualInputHatch hatch) {
        return hatch instanceof SuperMTEHatchCraftingInputSlave mirror && mirror.reversesPatternOrder();
    }

    private static SuperMTEHatchCraftingInputME indexedMaster(IDualInputHatch hatch) {
        if (hasActiveIndex(hatch)) return (SuperMTEHatchCraftingInputME) hatch;
        Class<?> type = hatch.getClass();
        if (type == SuperMTEHatchCraftingInputSlave.class || type == CircuitMEPatternMirror.class
            || type == CrossRecipeMEPatternMirror.class) {
            var master = ((SuperMTEHatchCraftingInputSlave) hatch).getMaster();
            if (master != null && hasActiveIndex(master)) return master;
        }
        return null;
    }

    private static boolean hasActiveIndex(IDualInputHatch hatch) {
        Class<?> type = hatch.getClass();
        return type == SuperMTEHatchCraftingInputME.class || type == CircuitMEPatternBuffer.class
            || type == CrossRecipeMEPatternBuffer.class;
    }

    /** Builds the snapshot reused by every start in one fill pass. */
    public void beginPass(List<IDualInputHatch> hatches, boolean trackFallback) {
        beginPass(hatches, trackFallback, null, null, 0);
    }

    public void beginPass(List<IDualInputHatch> hatches, boolean trackFallback, RecipeMap<?> map,
        SingleRecipeCheck lock, long remainingPower) {
        if (map != scanMap || lock != scanLock || remainingPower != scanPower) scan = null;
        passEntries = entries(hatches, trackFallback);
        int size = passEntries.size;
        scanMap = map;
        scanLock = lock;
        scanPower = remainingPower;
        untried = remainingOnResume < 0 ? size : Math.min(size, remainingOnResume);
        preparePriority(trackFallback);
        nextIndex = cursor;
        remainingOnResume = -1;
        startedInPass = false;
        firstPowerWait = -1;
    }

    public void endPass() {
        remainingOnResume = -1;
        releasePass();
    }

    /** Release all live inventory references while retaining the progress of a failed scan. */
    public void yieldPass() {
        releasePass();
    }

    private void releasePass() {
        if (remainingOnResume < 0) {
            scan = null;
            scanMap = null;
            scanLock = null;
        }
        selected = null;
        passEntries = null;
        selectedIndex = -1;
        untried = 0;
        repeatCandidates.clear();
        checkedHatches.clear();
        skippedFailure = CheckRecipeResultRegistry.NO_RECIPE;
    }

    public boolean inPass() {
        return passEntries != null;
    }

    public boolean selectNext() {
        while (untried > 0 || !repeatCandidates.isEmpty()) {
            if (untried > 0) {
                selectedIndex = priority == null || !priority.active ? passEntries.next(nextIndex) : priority.next();
                nextIndex = selectedIndex + 1;
                untried--;
            } else {
                selectedIndex = repeatCandidates.dequeueInt();
            }
            selected = passEntries.get(selectedIndex);
            if (selected != null) return true;
        }
        remainingOnResume = -1;
        selectedIndex = -1;
        selected = null;
        return false;
    }

    public void finishSelection(boolean started, CheckRecipeResult result) {
        if (!started) recordFailure(selected.hatch(), result);
        if (priority != null) {
            priority.misses.set(selectedIndex, !started && result == CheckRecipeResultRegistry.NO_RECIPE);
            // A delivery can invalidate a split scan, leaving fewer attempts than slots in the new mask.
            // After a start keep the remaining slots under the budget instead of rescanning the hatch in GT.
            if (started && !startedInPass && priority.active) untried = priority.pending.cardinality();
        }
        // A cheaper order may fit after a skipped high-power order. Give the skipped order the next first try.
        if (!started && startedInPass
            && firstPowerWait < 0
            && result instanceof ResultInsufficientPower
            && passEntries.indexed != null) firstPowerWait = selectedIndex;
        if (firstPowerWait >= 0) cursor = firstPowerWait;
        else if (started || !startedInPass) cursor = selectedIndex + 1;
        if (started) {
            startedInPass = true;
            if (passEntries.canRepeat(selectedIndex, selected.inventory())) repeatCandidates.enqueue(selectedIndex);
        }
        remainingOnResume = startedInPass ? -1 : untried;
        selected = null;
        selectedIndex = -1;
    }

    public boolean alreadyChecked(IDualInputHatch hatch) {
        if (hasSelection() || untried > 0 || !repeatCandidates.isEmpty()) return false;
        CheckedHatch checked = checkedHatches.get(hatch);
        if (checked == null || checked.needsRetry || !checked.matches(hatch, indexedMaster(hatch))) return false;
        if (checked.powerFailure != null) skippedFailure = checked.powerFailure;
        return true;
    }

    private void recordFailure(IDualInputHatch hatch, CheckRecipeResult result) {
        if (result == CheckRecipeResultRegistry.NO_RECIPE) return;
        CheckedHatch checked = checkedHatches.get(hatch);
        if (checked == null) return;
        if (result instanceof ResultInsufficientPower power) checked.powerFailure = power;
        // Output space and machine-specific checks may change independently of the inputs and power.
        else checked.needsRetry = true;
    }

    public CheckRecipeResult nativeInputResult(CheckRecipeResult result) {
        var failure = skippedFailure;
        skippedFailure = CheckRecipeResultRegistry.NO_RECIPE;
        return result == CheckRecipeResultRegistry.NO_RECIPE ? failure : result;
    }

    public boolean hasSelection() {
        return selected != null;
    }

    public CheckRecipeResult processSelected(RecipeThreadProcessingLogic logic) {
        if (!hasSelection()) return CheckRecipeResultRegistry.NO_RECIPE;
        if (selected.inventory() == null || selected.inventory()
            .isEmpty()) return CheckRecipeResultRegistry.NO_RECIPE;
        return processEntry(selected, logic);
    }

    public CheckRecipeResult checkNext(List<IDualInputHatch> hatches, RecipeThreadProcessingLogic logic,
        boolean trackFallback) {
        PassEntries entries = entries(hatches, trackFallback);
        CheckRecipeResult result = CheckRecipeResultRegistry.NO_RECIPE;
        int next = cursor;
        for (int i = 0; i < entries.size; i++) {
            int index = entries.next(next);
            next = index + 1;
            Entry entry = entries.get(index);
            if (entry == null || entry.inventory()
                .isEmpty()) continue;
            CheckRecipeResult found = processEntry(entry, logic);
            if (found.wasSuccessful()) {
                cursor = next;
                return found;
            }
            if (found != CheckRecipeResultRegistry.NO_RECIPE) {
                if (trackFallback) recordFailure(entry.hatch(), found);
                result = found;
            }
        }
        logic.resetPatternInventory();
        return result;
    }

    private CheckRecipeResult processEntry(Entry entry, RecipeThreadProcessingLogic logic) {
        logic.resetPatternInventory();
        if (entry.inventory() instanceof IDualInputInventoryWithPattern pattern
            && !logic.tryCachePossibleRecipesFromPattern(pattern)) return CheckRecipeResultRegistry.NO_RECIPE;
        var inputs = entry.inputs();
        logic.setInputItems(inputs.items())
            .setInputFluids(inputs.fluids());
        return logic.process();
    }
}
