package com.xyp.gtneverreset.common.me.routing;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.me.routing.ae2.GridAccess;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.PlayerSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.util.IInterfaceViewable;
import appeng.helpers.IInterfaceHost;
import appeng.util.item.AEItemStack;

/** Installs a Pattern Capacity Card into an eligible ME interface using a player's inventory before ME storage. */
public final class CapacityCards {

    private CapacityCards() {}

    public static boolean canInstall(IInterfaceViewable provider) {
        ItemStack card = capacityCard();
        IInventory upgrades = upgrades(provider);
        return upgrades != null && card != null && freeSlot(upgrades, card) >= 0;
    }

    public static boolean canSource(IGrid grid, IActionHost terminal, EntityPlayerMP player) {
        ItemStack card = capacityCard();
        return card != null && (playerSlot(player, card) >= 0
            || extractFromNetwork(grid, terminal, player, card, Actionable.SIMULATE) != null);
    }

    public static Result install(IInterfaceViewable provider, IGrid grid, IActionHost terminal, EntityPlayerMP player) {
        if (!GridAccess.isReachableProvider(provider, grid, player)) {
            return Result.FAILED;
        }
        IInventory upgrades = upgrades(provider);
        ItemStack card = capacityCard();
        if (upgrades == null || card == null) return Result.UNSUPPORTED;
        int destination = freeSlot(upgrades, card);
        if (destination < 0) return Result.NO_SPACE;

        int playerSlot = playerSlot(player, card);
        ItemStack taken = playerSlot >= 0 ? player.inventory.decrStackSize(playerSlot, 1)
            : extractFromNetwork(grid, terminal, player, card, Actionable.MODULATE);
        if (taken == null) return Result.NO_CARD;
        try {
            upgrades.setInventorySlotContents(destination, taken.copy());
            upgrades.markDirty();
        } catch (RuntimeException failure) {
            GTNeverReset.LOG.debug("pattern capacity card installation reported a failure", failure);
        }
        // A provider callback can fail after mutating its inventory. Return the card only if it never landed.
        if (!ItemStack.areItemStacksEqual(taken, upgrades.getStackInSlot(destination))) {
            returnToPlayer(player, taken);
            return Result.FAILED;
        }
        syncPlayerInventory(player);
        return Result.INSTALLED;
    }

    private static IInventory upgrades(IInterfaceViewable provider) {
        return provider instanceof IInterfaceHost host ? host.getInterfaceDuality()
            .getInventoryByName("upgrades") : null;
    }

    private static ItemStack capacityCard() {
        return AEApi.instance()
            .definitions()
            .materials()
            .cardPatternCapacity()
            .maybeStack(1)
            .orNull();
    }

    private static int freeSlot(IInventory upgrades, ItemStack card) {
        for (int slot = 0; slot < upgrades.getSizeInventory(); slot++) {
            if (upgrades.getStackInSlot(slot) == null && upgrades.isItemValidForSlot(slot, card)) return slot;
        }
        return -1;
    }

    private static int playerSlot(EntityPlayerMP player, ItemStack card) {
        ItemStack[] inventory = player.inventory.mainInventory;
        for (int slot = 0; slot < inventory.length; slot++) {
            ItemStack stack = inventory[slot];
            if (stack != null && stack.stackSize > 0
                && stack.isItemEqual(card)
                && ItemStack.areItemStackTagsEqual(stack, card)) return slot;
        }
        return -1;
    }

    private static ItemStack extractFromNetwork(IGrid grid, IActionHost terminal, EntityPlayerMP player, ItemStack card,
        Actionable mode) {
        if (!GridAccess.canExtract(grid, player)) return null;
        IStorageGrid storage = grid.getCache(IStorageGrid.class);
        if (storage == null) return null;
        IMEMonitor<IAEItemStack> inventory = storage.getItemInventory();
        if (inventory == null) return null;
        IAEItemStack extracted = inventory
            .extractItems(AEItemStack.create(card), mode, new PlayerSource(player, terminal));
        return extracted == null || extracted.getStackSize() <= 0 ? null : extracted.getItemStack();
    }

    private static void returnToPlayer(EntityPlayerMP player, ItemStack stack) {
        player.inventory.addItemStackToInventory(stack);
        if (stack.stackSize > 0) player.dropPlayerItemWithRandomChoice(stack, false);
        syncPlayerInventory(player);
    }

    private static void syncPlayerInventory(EntityPlayerMP player) {
        player.inventory.markDirty();
        player.inventoryContainer.detectAndSendChanges();
    }

    public enum Result {
        INSTALLED,
        NO_CARD,
        NO_SPACE,
        UNSUPPORTED,
        FAILED
    }
}
