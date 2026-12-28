package com.xyp.gtneverreset.common.me;

import java.lang.ref.WeakReference;
import java.util.AbstractList;
import java.util.ArrayList;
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
    private List<Entry> passEntries;
    private final IntArrayFIFOQueue repeatCandidates = new IntArrayFIFOQueue();
    private int nextIndex;
    private int untried;
    private int remainingOnResume = -1;
    private int selectedIndex = -1;
    private Entry selected;
    private int[] suspendedOrder;
    private boolean startedInPass;
    private final Map<IDualInputHatch, CheckedHatch> checkedHatches = new IdentityHashMap<>();
    private CheckedHatch[] scan;
    private int scanSize;
    private RecipeMap<?> scanMap;
    private SingleRecipeCheck scanLock;
    private long scanPower;
    private CheckRecipeResult skippedFailure = CheckRecipeResultRegistry.NO_RECIPE;

    /** A resumed scan must still cover the same interval of live slots in the same order. */
    private static final class CheckedHatch {

        private final WeakReference<IDualInputHatch> hatch;
        private final WeakReference<SuperMTEHatchCraftingInputME> master;
        private final long revision;
        private final boolean reversed;
        private final int first;
        private final int end;
        private ResultInsufficientPower powerFailure;
        private boolean needsRetry;

        private CheckedHatch(IDualInputHatch hatch, SuperMTEHatchCraftingInputME master, int first, int end) {
            this.hatch = new WeakReference<>(hatch);
            this.master = new WeakReference<>(master);
            revision = master.getPatternInputRevision();
            reversed = isReversed(hatch);
            this.first = first;
            this.end = end;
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
            return new RecipeThreadProcessingLogic.RecipeInputs(
                ArrayUtils.addAll(shared, inventory.getItemInputs()),
                inventory.getFluidInputs());
        }
    }

    /** Keep only ordinal pairs while a failed scan is suspended. Never retain a material or shared slot snapshot. */
    private int[] captureOrder() {
        if (scan == null || passEntries.isEmpty()) return null;
        for (CheckedHatch checked : scan) if (checked == null) return null;
        int[] order = new int[passEntries.size() * 2];
        for (int h = 0; h < scan.length; h++) {
            CheckedHatch checked = scan[h];
            for (int i = checked.first; i < checked.end; i++) {
                if (!(passEntries.get(i)
                    .inventory() instanceof PatternSlot<?>slot) || slot.getInventoryIndex() < 0) return null;
                order[i * 2] = h;
                order[i * 2 + 1] = slot.getInventoryIndex();
            }
        }
        return order;
    }

    private List<Entry> resumeIndexed(List<IDualInputHatch> hatches) {
        if (scan == null || scan.length != hatches.size() || suspendedOrder == null) return null;
        IDualInputHatch[] owners = hatches.toArray(new IDualInputHatch[0]);
        var masters = new SuperMTEHatchCraftingInputME[scan.length];
        for (int h = 0; h < scan.length; h++) {
            IDualInputHatch hatch = owners[h];
            masters[h] = indexedMaster(hatch);
            if (!scan[h].matches(hatch, masters[h])) return null;
        }
        var shared = new ItemStack[scan.length][];
        for (int h = 0; h < scan.length; h++) {
            IDualInputHatch hatch = owners[h];
            checkedHatches.put(hatch, scan[h]);
            shared[h] = hatch.getSharedItems();
        }
        int[] order = suspendedOrder;
        return new AbstractList<>() {

            @Override
            public Entry get(int index) {
                int h = order[index * 2];
                return new Entry(owners[h], masters[h].getPatternSlot(order[index * 2 + 1]), shared[h]);
            }

            @Override
            public int size() {
                return order.length / 2;
            }
        };
    }

    private List<Entry> entries(List<IDualInputHatch> hatches, boolean trackFallback) {
        if (hatches.isEmpty()) return Collections.emptyList();
        List<Entry> entries = new ArrayList<>();
        var masters = new SuperMTEHatchCraftingInputME[hatches.size()];
        boolean allIndexed = true;
        for (int i = 0; i < masters.length; i++) {
            masters[i] = indexedMaster(hatches.get(i));
            if (masters[i] == null) allIndexed = false;
        }
        // A built-in slot has one owning hatch. Only external inventories require per-slot identity checks.
        Set<IDualInputInventory> seen = allIndexed ? null : Collections.newSetFromMap(new IdentityHashMap<>());
        Set<SuperMTEHatchCraftingInputME> seenMasters = Collections.newSetFromMap(new IdentityHashMap<>());
        boolean resuming = remainingOnResume >= 0;
        if (!trackFallback) scan = null;
        else if (!resuming) scan = new CheckedHatch[masters.length];
        else if (scan != null && (!allIndexed || scan.length != masters.length)) scan = null;
        for (int i = 0; i < masters.length; i++) {
            IDualInputHatch hatch = hatches.get(i);
            var master = masters[i];
            boolean firstOccurrence = master != null && seenMasters.add(master);
            if (!firstOccurrence && scan != null) scan[i] = null;
            if (allIndexed && !firstOccurrence) continue;
            ItemStack[] shared = hatch.getSharedItems();
            int first = entries.size();
            boolean complete = firstOccurrence;
            for (var it = master == null ? hatch.inventories() : activeInventories(hatch, master); it.hasNext();) {
                IDualInputInventory inventory = it.next();
                if (seen != null && !seen.add(inventory)) {
                    // Another hatch supplied this inventory's shared slots during the round-robin pass.
                    complete = false;
                } else if (master != null || !inventory.isEmpty()) entries.add(new Entry(hatch, inventory, shared));
            }
            if (scan == null || !complete) continue;
            if (!resuming) scan[i] = new CheckedHatch(hatch, master, first, entries.size());
            CheckedHatch checked = scan[i];
            if (checked == null) continue;
            if (resuming
                && (checked.first != first || checked.end != entries.size() || !checked.matches(hatch, master)))
                scan[i] = null;
            else checkedHatches.put(hatch, checked);
        }
        return entries;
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
        passEntries = trackFallback && remainingOnResume >= 0 ? resumeIndexed(hatches) : null;
        if (passEntries == null) {
            suspendedOrder = null;
            passEntries = entries(hatches, trackFallback);
        }
        int size = passEntries.size();
        if (remainingOnResume >= 0 && size != scanSize) {
            scan = null;
            checkedHatches.clear();
        }
        scanSize = size;
        scanMap = map;
        scanLock = lock;
        scanPower = remainingPower;
        untried = remainingOnResume < 0 ? size : Math.min(size, remainingOnResume);
        nextIndex = size == 0 ? 0 : cursor % size;
        remainingOnResume = -1;
        startedInPass = false;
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
            suspendedOrder = null;
            scan = null;
            scanMap = null;
            scanLock = null;
        } else if (passEntries != null && suspendedOrder == null) {
            suspendedOrder = captureOrder();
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
        if (untried > 0) {
            selectedIndex = nextIndex;
            if (++nextIndex == passEntries.size()) nextIndex = 0;
            untried--;
        } else {
            selectedIndex = repeatCandidates.isEmpty() ? -1 : repeatCandidates.dequeueInt();
        }
        if (selectedIndex < 0) remainingOnResume = -1;
        selected = selectedIndex >= 0 ? passEntries.get(selectedIndex) : null;
        return selectedIndex >= 0;
    }

    public void finishSelection(boolean started, CheckRecipeResult result) {
        if (!started) recordFailure(selected.hatch(), result);
        if (started || !startedInPass) cursor = (selectedIndex + 1) % passEntries.size();
        if (started) {
            startedInPass = true;
            if (!selected.inventory()
                .isEmpty()) repeatCandidates.enqueue(selectedIndex);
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
        return passEntries != null && selectedIndex >= 0 && selectedIndex < passEntries.size();
    }

    public CheckRecipeResult processSelected(RecipeThreadProcessingLogic logic) {
        if (!hasSelection()) return CheckRecipeResultRegistry.NO_RECIPE;
        if (selected.inventory() == null || selected.inventory()
            .isEmpty()) return CheckRecipeResultRegistry.NO_RECIPE;
        return processEntry(selected, logic);
    }

    public CheckRecipeResult checkNext(List<IDualInputHatch> hatches, RecipeThreadProcessingLogic logic,
        boolean trackFallback) {
        List<Entry> entries = entries(hatches, trackFallback);
        CheckRecipeResult result = CheckRecipeResultRegistry.NO_RECIPE;
        for (int i = 0; i < entries.size(); i++) {
            int index = (cursor + i) % entries.size();
            Entry entry = entries.get(index);
            if (entry.inventory()
                .isEmpty()) continue;
            CheckRecipeResult found = processEntry(entry, logic);
            if (found.wasSuccessful()) {
                cursor = (index + 1) % entries.size();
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
