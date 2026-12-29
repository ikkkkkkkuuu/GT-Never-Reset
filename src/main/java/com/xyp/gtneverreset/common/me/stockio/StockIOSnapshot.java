package com.xyp.gtneverreset.common.me.stockio;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

/**
 * Mutable recipe inputs backed by one ME transaction. The machine changes only the remaining amounts;
 * {@link StockIOLogic#endRecipe(StockIOSnapshot)} commits the consumed difference after recipe acceptance.
 * These arrays contain simulated stock and must never be exposed as a physical inventory.
 */
public final class StockIOSnapshot {

    private static final ItemStack[] NO_ITEMS = new ItemStack[0];
    private static final FluidStack[] NO_FLUIDS = new FluidStack[0];
    public final ItemStack[] items;
    public final FluidStack[] fluids;
    final ItemStack[] originalItems;
    final FluidStack[] originalFluids;
    final StockIOLogic owner;
    private final int[] slots;
    boolean closed;

    StockIOSnapshot(StockIOLogic owner) {
        this(owner, null);
    }

    /** The native bridges only need marked slots. Public snapshots keep their full slot-addressed arrays. */
    StockIOSnapshot(StockIOLogic owner, int[] slots) {
        this.owner = owner;
        this.slots = slots;
        int size = slots == null ? StockIOLogic.SLOT_COUNT : slots.length;
        items = size == 0 ? NO_ITEMS : new ItemStack[size];
        fluids = size == 0 ? NO_FLUIDS : new FluidStack[size];
        originalItems = size == 0 ? NO_ITEMS : new ItemStack[size];
        originalFluids = size == 0 ? NO_FLUIDS : new FluidStack[size];
    }

    int slot(int index) {
        return slots == null ? index : slots[index];
    }
}
