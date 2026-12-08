package com.xyp.gtneverreset.common.crafting;

import java.util.NavigableSet;

import com.xyp.gtneverreset.mixins.late.appliedenergistics2.compact.AccessorCraftingItemList;

import appeng.api.config.Actionable;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.crafting.MECraftingInventory;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

/** An AE2 V2 job's simulated byproducts, including the new durability variant returned by each craft. */
public final class CraftingByproductInventory extends MECraftingInventory {

    @Override
    public <S extends IAEStack<S>> S extractItems(S request, Actionable mode) {
        S extracted = super.extractItems(request, mode);
        if (mode == Actionable.MODULATE && extracted instanceof IAEItemStack item
            && (item.hasTagCompound() || item.getItem()
                .isDamageable())
            && getInventoryMap().get(item.getStackType()) instanceof AccessorCraftingItemList list) {
            discardDepletedVariant(list, item);
        }
        return extracted;
    }

    private static void discardDepletedVariant(AccessorCraftingItemList list, IAEItemStack extracted) {
        ObjectOpenHashSet<IAEItemStack> exact = list.gtnr$getExactRecords();
        IAEItemStack stored = exact.get(extracted);
        if (stored == null || stored.getStackSize() != 0
            || stored.isMeaningful()
            || stored.getCountRequestableCrafts() != 0) return;

        NavigableSet<IAEItemStack> ordered = list.gtnr$getOrderedRecords();
        if (ordered != null) {
            // Keep any entry whose sorted identity differs from its exact lookup.
            if (ordered.ceiling(stored) != stored) return;
            ordered.remove(stored);
        }
        exact.remove(stored);
    }
}
