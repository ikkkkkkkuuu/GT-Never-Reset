package com.xyp.gtneverreset.common.crafting.line;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

/** Resolves each crafting slot against its registered alternatives, including mixed ore dictionary choices. */
record LineCraftingIngredients(ItemStack[] items, String selection) {

    private static final BigInteger DAMAGE_COUNT = BigInteger.valueOf(OreDictionary.WILDCARD_VALUE);

    static LineCraftingIngredients select(Object[] slots, ItemStack[] samples, BigInteger saved) {
        List<List<?>> options = new ArrayList<>();
        for (Object slot : slots) {
            if (slot == null) continue;
            List<?> choices = slot instanceof List<?>list ? list : List.of(slot);
            if (choices.isEmpty()) return null;
            options.add(choices);
        }
        if (options.isEmpty()) return null;
        ItemStack[] items = new ItemStack[options.size()];
        int[] picks = new int[items.length];
        if (samples != null && !match(options, samples, items, picks)) return null;

        // Mixed radix keeps the 81 choices of an extreme recipe in the existing GTNR1 map field.
        // The server only decodes indexes into registered ingredients, never item ids or quantities.
        BigInteger code = BigInteger.ZERO;
        BigInteger place = BigInteger.ONE;
        for (int i = 0; i < items.length; i++) {
            var variants = options.get(i);
            BigInteger count = BigInteger.valueOf(variants.size());
            int index = samples == null ? saved.mod(count)
                .intValueExact() : picks[i];
            saved = saved.divide(count);
            if (!(variants.get(index) instanceof ItemStack registered) || registered.getItem() == null) return null;
            code = code.add(place.multiply(BigInteger.valueOf(index)));
            place = place.multiply(count);
            ItemStack selected = registered.copy();
            selected.stackSize = 1;
            if (selected.getItemDamage() == OreDictionary.WILDCARD_VALUE) {
                int damage = samples == null ? saved.mod(DAMAGE_COUNT)
                    .intValueExact() : items[i].getItemDamage();
                if (damage < 0 || damage >= OreDictionary.WILDCARD_VALUE) return null;
                saved = saved.divide(DAMAGE_COUNT);
                code = code.add(place.multiply(BigInteger.valueOf(damage)));
                place = place.multiply(DAMAGE_COUNT);
                selected.setItemDamage(damage);
            }
            items[i] = selected;
        }
        if (saved.signum() != 0) return null;
        return new LineCraftingIngredients(items, code.signum() == 0 ? "" : "@" + code.toString(36));
    }

    private static boolean match(List<List<?>> options, ItemStack[] samples, ItemStack[] items, int[] picks) {
        List<ItemStack> supplied = new ArrayList<>(items.length);
        for (ItemStack sample : samples) {
            if (sample == null) continue;
            if (sample.getItem() == null || sample.stackSize <= 0 || sample.stackSize > items.length - supplied.size())
                return false;
            for (int count = 0; count < sample.stackSize; count++) supplied.add(sample);
        }
        if (supplied.size() != items.length) return false;
        int[][] allowed = new int[items.length][items.length];
        for (int slot = 0; slot < items.length; slot++) {
            Arrays.fill(allowed[slot], -1);
            var variants = options.get(slot);
            for (int i = 0; i < variants.size(); i++) {
                if (!(variants.get(i) instanceof ItemStack registered) || registered.getItem() == null) continue;
                for (int j = 0; j < items.length; j++) {
                    if (allowed[slot][j] < 0 && OreDictionary.itemMatches(registered, supplied.get(j), false))
                        allowed[slot][j] = i;
                }
            }
        }
        // Reassign a previous ore slot when its first choice is the only match for a later slot.
        int[] owners = new int[items.length];
        Arrays.fill(owners, -1);
        for (int slot = 0; slot < items.length; slot++) {
            if (!assign(slot, allowed, owners, new boolean[owners.length])) return false;
        }
        for (int i = 0; i < owners.length; i++) {
            items[owners[i]] = supplied.get(i);
            picks[owners[i]] = allowed[owners[i]][i];
        }
        return true;
    }

    private static boolean assign(int slot, int[][] allowed, int[] owners, boolean[] used) {
        for (int pass = 0; pass < 2; pass++) for (int i = 0; i < owners.length; i++) {
            if (used[i] || allowed[slot][i] < 0 || pass == 0 && owners[i] >= 0) continue;
            used[i] = true;
            if (owners[i] < 0 || assign(owners[i], allowed, owners, used)) {
                owners[i] = slot;
                return true;
            }
        }
        return false;
    }
}
