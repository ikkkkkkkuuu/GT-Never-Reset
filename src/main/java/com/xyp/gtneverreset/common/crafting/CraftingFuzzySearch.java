package com.xyp.gtneverreset.common.crafting;

import java.util.AbstractCollection;
import java.util.Collection;
import java.util.Iterator;
import java.util.List;
import java.util.function.Function;

import com.google.common.collect.Iterators;

import appeng.api.storage.data.IAEItemStack;

/** Allows native crafting extraction to consume ore alternatives in their original order. */
public final class CraftingFuzzySearch {

    private static final ThreadLocal<Boolean> ACTIVE = new ThreadLocal<>();

    private CraftingFuzzySearch() {}

    public static boolean enter() {
        boolean wasActive = isActive();
        ACTIVE.set(true);
        return wasActive;
    }

    public static void leave(boolean wasActive) {
        if (!wasActive) ACTIVE.remove();
    }

    public static boolean isActive() {
        return Boolean.TRUE.equals(ACTIVE.get());
    }

    public static Collection<IAEItemStack> lazyMatches(List<IAEItemStack> equivalents,
        Function<IAEItemStack, Iterator<IAEItemStack>> findMatches) {
        return new AbstractCollection<>() {

            @Override
            public Iterator<IAEItemStack> iterator() {
                return Iterators.concat(Iterators.transform(equivalents.iterator(), findMatches::apply));
            }

            @Override
            public int size() {
                return Iterators.size(iterator());
            }
        };
    }
}
