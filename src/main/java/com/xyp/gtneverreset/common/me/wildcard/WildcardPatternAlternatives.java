package com.xyp.gtneverreset.common.me.wildcard;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import appeng.api.networking.crafting.ICraftingPatternDetails;

/** Tracks only overlapping expansions, keeping the normal single-slot lookup for unique recipes. */
public final class WildcardPatternAlternatives<T> {

    private final Map<ICraftingPatternDetails, List<T>> duplicates = new HashMap<>();

    public void register(Map<ICraftingPatternDetails, T> primary, ICraftingPatternDetails details, T slot) {
        T previous = primary.put(details, slot);
        if (previous == null || previous == slot) return;
        List<T> slots = duplicates.computeIfAbsent(details, ignored -> new ArrayList<>(2));
        if (slots.isEmpty()) slots.add(previous);
        slots.add(slot);
    }

    /** Refill the same active recipe before taking a free slot, even after the grid rebuilds its index. */
    public T select(ICraftingPatternDetails details, T primary, Predicate<T> empty, Predicate<T> canAccept) {
        List<T> slots = duplicates.get(details);
        if (slots == null) return canAccept.test(primary) ? primary : null;
        T free = null;
        for (T slot : slots) {
            if (empty.test(slot)) {
                if (free == null || slot == primary) free = slot;
            } else if (canAccept.test(slot)) return slot;
        }
        return free;
    }

    /** Promote a remaining slot when the previous primary disappears between AE registration passes. */
    public void removeIf(Map<ICraftingPatternDetails, T> primary, Predicate<T> detached) {
        duplicates.entrySet()
            .removeIf(entry -> {
                List<T> slots = entry.getValue();
                if (slots.removeIf(detached) && !slots.isEmpty()) {
                    primary.put(entry.getKey(), slots.get(slots.size() - 1));
                }
                return slots.size() < 2;
            });
    }

    public void clear() {
        duplicates.clear();
    }
}
