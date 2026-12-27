package com.xyp.gtneverreset.common.terminal;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.me.routing.RecipeRoutingSearch;
import com.xyp.gtneverreset.common.me.routing.ae2.GridAccess;
import com.xyp.gtneverreset.common.me.routing.ae2.Patterns;
import com.xyp.gtneverreset.common.terminal.RecipePoolMatches.Status;

import appeng.api.networking.IGrid;
import appeng.api.util.IInterfaceViewable;
import appeng.util.Platform;

/** One server-side receipt for the current terminal session. No pattern is held in escrow. */
public final class TerminalPatternUpload {

    private static final int UNDO_TICKS = 30 * 20;
    private final IGrid grid;
    private final IInterfaceViewable provider;
    private final int slot;
    private final StackCheck installed;
    private final int returnSlot;
    private final StackCheck returned;
    private final long expires;

    private TerminalPatternUpload(EntityPlayerMP player, IGrid grid, IInterfaceViewable provider, int slot,
        ItemStack installed, int returnSlot) {
        this.grid = grid;
        this.provider = provider;
        this.slot = slot;
        this.installed = new StackCheck(installed);
        this.returnSlot = returnSlot;
        this.returned = returnSlot < 0 ? null : new StackCheck(player.inventory.getStackInSlot(returnSlot));
        this.expires = player.worldObj.getTotalWorldTime() + UNDO_TICKS;
    }

    public static TerminalPatternUpload uploaded(EntityPlayerMP player, IGrid grid, IInterfaceViewable provider,
        int slot, ItemStack pattern) {
        if (grid == null || pattern == null || pattern.stackSize != 1) return null;
        return new TerminalPatternUpload(player, grid, provider, slot, pattern, -1);
    }

    public static TerminalPatternUpload replace(EntityPlayerMP player, IGrid grid,
        RecipeRoutingSearch.Conflict conflict, Slot output) {
        IInterfaceViewable provider = conflict.provider();
        IInventory inventory = provider.getPatterns();
        int slot = conflict.slot();
        ItemStack encoded = output.getStack();
        if (encoded == null || encoded.stackSize <= 0
            || !conflict.replaceable()
            || conflict.samePattern()
            || !validSlot(provider, inventory, slot)) return null;
        ItemStack old = inventory.getStackInSlot(slot);
        if (!conflict.unchanged(old) || old.stackSize != 1 || Patterns.hasDuplicatePattern(inventory, encoded))
            return null;
        ItemStack inserted = one(encoded);
        if (!inventory.isItemValidForSlot(slot, inserted)) return null;
        int destination = findRoom(player.inventory, old);
        if (destination < 0) return null;

        ItemStack remaining = encoded.stackSize == 1 ? null : encoded.copy();
        if (remaining != null) remaining.stackSize--;
        output.putStack(remaining);
        if (!write(inventory, slot, old, inserted)) {
            output.putStack(encoded);
            return null;
        }
        giveOne(player.inventory, destination, conflict.pattern());
        return new TerminalPatternUpload(player, grid, provider, slot, inventory.getStackInSlot(slot), destination);
    }

    public boolean expired(EntityPlayerMP player) {
        return player.worldObj.getTotalWorldTime() >= expires;
    }

    public Status undo(EntityPlayerMP player, IGrid currentGrid) {
        if (grid == null || grid != currentGrid
            || expired(player)
            || !GridAccess.isReachableProvider(provider, grid, player)) return Status.TARGET_UNAVAILABLE;
        // Providers may expose a new inventory wrapper on each call. Match the actual stack and all its NBT.
        IInventory inventory = provider.getPatterns();
        if (!validSlot(provider, inventory, slot) || !installed.matches(inventory.getStackInSlot(slot)))
            return Status.TARGET_UNAVAILABLE;
        ItemStack old = null;
        if (returned != null) {
            if (!returned.matches(player.inventory.getStackInSlot(returnSlot))) return Status.TARGET_UNAVAILABLE;
            old = one(returned.snapshot());
            if (!inventory.isItemValidForSlot(slot, old) || Patterns.hasDuplicatePattern(inventory, old))
                return Status.TARGET_UNAVAILABLE;
        }
        boolean swap = returned != null && returned.snapshot().stackSize == 1;
        int destination = swap ? returnSlot : findRoom(player.inventory, installed.snapshot());
        if (destination < 0) return Status.EXTRACT_FAILED;
        if (!write(inventory, slot, installed.snapshot(), old)) return Status.TARGET_UNAVAILABLE;
        if (returned != null) player.inventory.decrStackSize(returnSlot, 1);
        giveOne(player.inventory, destination, installed.snapshot());
        return Status.UNDONE;
    }

    public IInterfaceViewable provider() {
        return provider;
    }

    public int slot() {
        return slot;
    }

    public ItemStack pattern() {
        return installed.snapshot();
    }

    private static boolean validSlot(IInterfaceViewable provider, IInventory inventory, int slot) {
        return inventory != null && slot >= 0 && slot < provider.numSlots() && slot < inventory.getSizeInventory();
    }

    private static boolean write(IInventory inventory, int slot, ItemStack before, ItemStack after) {
        try {
            inventory.setInventorySlotContents(slot, ItemStack.copyItemStack(after));
        } catch (RuntimeException failure) {
            GTNeverReset.LOG.warn("pattern slot {} failed to update, checking its contents", slot, failure);
        }
        ItemStack actual = inventory.getStackInSlot(slot);
        if (ItemStack.areItemStacksEqual(actual, after)) return true;
        if (!ItemStack.areItemStacksEqual(actual, before)) inventory.setInventorySlotContents(slot, before.copy());
        return false;
    }

    private static int findRoom(InventoryPlayer inventory, ItemStack pattern) {
        int empty = -1;
        for (int i = 0; i < inventory.mainInventory.length; i++) {
            ItemStack stack = inventory.mainInventory[i];
            if (stack == null) {
                if (empty < 0) empty = i;
            } else if (stack.isStackable()
                && stack.stackSize < Math.min(stack.getMaxStackSize(), inventory.getInventoryStackLimit())
                && Platform.isSameItemPrecise(stack, pattern)) return i;
        }
        return empty;
    }

    private static void giveOne(InventoryPlayer inventory, int slot, ItemStack stack) {
        ItemStack previous = inventory.getStackInSlot(slot);
        ItemStack copy = one(stack);
        if (previous != null) copy.stackSize += previous.stackSize;
        inventory.setInventorySlotContents(slot, copy);
        inventory.markDirty();
    }

    private static ItemStack one(ItemStack stack) {
        ItemStack copy = stack.copy();
        copy.stackSize = 1;
        return copy;
    }

    private record StackCheck(ItemStack original, ItemStack snapshot) {

        StackCheck(ItemStack stack) {
            this(stack, stack.copy());
        }

        boolean matches(ItemStack current) {
            return current == original && ItemStack.areItemStacksEqual(current, snapshot);
        }
    }
}
