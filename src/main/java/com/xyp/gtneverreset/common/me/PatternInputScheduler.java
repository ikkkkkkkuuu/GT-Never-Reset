package com.xyp.gtneverreset.common.me;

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
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputSlave;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;

import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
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
    private boolean startedInPass;
    private final Map<IDualInputHatch, CheckedHatch> checkedHatches = new IdentityHashMap<>();

    private record CheckedHatch(SuperMTEHatchCraftingInputME master, long inputRevision) {}

    private record Entry(IDualInputHatch hatch, IDualInputInventory inventory, ItemStack[] shared) {

        private RecipeThreadProcessingLogic.RecipeInputs inputs() {
            return new RecipeThreadProcessingLogic.RecipeInputs(
                ArrayUtils.addAll(shared, inventory.getItemInputs()),
                inventory.getFluidInputs());
        }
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
        for (int i = 0; i < masters.length; i++) {
            IDualInputHatch hatch = hatches.get(i);
            var master = masters[i];
            boolean firstOccurrence = master != null && seenMasters.add(master);
            if (trackFallback && master != null) {
                if (firstOccurrence)
                    checkedHatches.put(hatch, new CheckedHatch(master, master.getPatternInputRevision()));
                else checkedHatches.remove(hatch);
            }
            ItemStack[] shared = hatch.getSharedItems();
            if (allIndexed && !firstOccurrence) continue;
            for (var it = master == null ? hatch.inventories() : activeInventories(hatch, master); it.hasNext();) {
                IDualInputInventory inventory = it.next();
                if (seen != null && !seen.add(inventory)) {
                    // Another hatch supplied this inventory's shared slots during the round-robin pass.
                    if (trackFallback) checkedHatches.remove(hatch);
                } else if (master != null || !inventory.isEmpty()) entries.add(new Entry(hatch, inventory, shared));
            }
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
        return master
            .activeInventories(hatch != master && ((SuperMTEHatchCraftingInputSlave) hatch).reversesPatternOrder());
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
        // A new snapshot may contain different inventories at the same indices. A partial scan
        // therefore cannot certify a whole hatch for exclusion from GT's native fallback.
        passEntries = entries(hatches, trackFallback && remainingOnResume < 0);
        int size = passEntries.size();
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
        passEntries = null;
        selectedIndex = -1;
        untried = 0;
        repeatCandidates.clear();
        checkedHatches.clear();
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
        return selectedIndex >= 0;
    }

    public void finishSelection(boolean started, CheckRecipeResult result) {
        if (!started && result != CheckRecipeResultRegistry.NO_RECIPE) {
            checkedHatches.remove(
                passEntries.get(selectedIndex)
                    .hatch());
        }
        if (started || !startedInPass) cursor = (selectedIndex + 1) % passEntries.size();
        if (started) {
            startedInPass = true;
            if (!passEntries.get(selectedIndex)
                .inventory()
                .isEmpty()) repeatCandidates.enqueue(selectedIndex);
        }
        remainingOnResume = startedInPass ? -1 : untried;
        selectedIndex = -1;
    }

    public boolean alreadyChecked(IDualInputHatch hatch) {
        if (hasSelection() || untried > 0 || !repeatCandidates.isEmpty()) return false;
        CheckedHatch checked = checkedHatches.get(hatch);
        return checked != null && checked.master() == indexedMaster(hatch)
            && checked.inputRevision() == checked.master()
                .getPatternInputRevision();
    }

    public boolean hasSelection() {
        return passEntries != null && selectedIndex >= 0 && selectedIndex < passEntries.size();
    }

    public CheckRecipeResult processSelected(RecipeThreadProcessingLogic logic) {
        if (!hasSelection()) return CheckRecipeResultRegistry.NO_RECIPE;
        Entry entry = passEntries.get(selectedIndex);
        if (entry.inventory()
            .isEmpty()) return CheckRecipeResultRegistry.NO_RECIPE;
        return processEntry(entry, logic);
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
                if (trackFallback) checkedHatches.remove(entry.hatch());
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
