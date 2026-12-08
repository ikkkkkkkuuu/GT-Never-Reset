package com.xyp.gtneverreset.mixins.late.appliedenergistics2.compact;

import java.util.NavigableSet;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import appeng.api.storage.data.IAEItemStack;
import appeng.util.item.ItemList;
import it.unimi.dsi.fastutil.objects.ObjectOpenHashSet;

@Mixin(value = ItemList.class, remap = false)
public interface AccessorCraftingItemList {

    @Accessor("setRecords")
    ObjectOpenHashSet<IAEItemStack> gtnr$getExactRecords();

    @Accessor("records")
    NavigableSet<IAEItemStack> gtnr$getOrderedRecords();
}
