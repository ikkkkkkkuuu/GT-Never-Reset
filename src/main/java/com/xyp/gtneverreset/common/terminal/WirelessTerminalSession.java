package com.xyp.gtneverreset.common.terminal;

import java.lang.reflect.Method;
import java.util.function.BiFunction;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.xyp.gtneverreset.common.gui.WirelessTerminalGuiHandler;
import com.xyp.gtneverreset.common.gui.container.QuickEncodingTerminalContainer;
import com.xyp.gtneverreset.common.item.items.ItemWirelessDualInterfaceTerminal;
import com.xyp.gtneverreset.utils.enums.WirelessTerminalGuiType;

import appeng.api.config.SecurityPermissions;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.networking.security.PlayerSource;
import appeng.api.storage.data.IAEItemStack;
import appeng.core.localization.PlayerMessages;
import appeng.helpers.WirelessTerminalGuiObject;
import appeng.util.Platform;
import appeng.util.item.AEItemStack;
import baubles.api.BaublesApi;

public final class WirelessTerminalSession {

    public static final int BAUBLE_SLOT_OFFSET = 1000;
    private static final String LAST_GUI_MODE = "last_gui_mode";

    public static void open(EntityPlayer player, int slot, WirelessTerminalGuiType requested) {
        ItemStack stack = getTerminalInSlot(player, slot);
        if (stack == null || !(stack.getItem() instanceof ItemWirelessDualInterfaceTerminal)) return;
        PlayerMessages problem = unusableReason(player, stack);
        if (problem != null) {
            player.addChatMessage(problem.get());
            return;
        }
        if (player.openContainer instanceof QuickEncodingTerminalContainer container) container.restoreNativePinRows();
        WirelessTerminalGuiType type = requested == null
            ? getLastGuiMode(stack, WirelessTerminalGuiType.WirelessDualInterfaceTerminal)
            : requested;
        if (requested != null) setLastGuiMode(player, slot, type);
        WirelessTerminalGuiHandler.openGui(player, slot, type);
    }

    public static void openLast(EntityPlayerMP player) {
        Integer usable = findTerminal(player, (slot, stack) -> {
            if (unusableReason(player, stack) != null) return null;
            var type = getLastGuiMode(stack, WirelessTerminalGuiType.WirelessDualInterfaceTerminal);
            return WirelessTerminalGuiHandler.canOpen(player, slot, type) ? slot : null;
        });
        // When none can be opened, keep the original feedback for the first terminal the player carries.
        int slot = usable == null ? findTerminalSlot(player, null) : usable;
        if (slot >= 0) open(player, slot, null);
    }

    public static ItemStack getTerminalInSlot(EntityPlayer player, int slot) {
        if (slot == -1) return player.getCurrentEquippedItem();
        if (slot >= BAUBLE_SLOT_OFFSET) {
            IInventory baubles = BaublesApi.getBaubles(player);
            int index = slot - BAUBLE_SLOT_OFFSET;
            return baubles != null && index < baubles.getSizeInventory() ? baubles.getStackInSlot(index) : null;
        }
        return slot >= 0 && slot < player.inventory.getSizeInventory() ? player.inventory.getStackInSlot(slot) : null;
    }

    public static int findDualInterfaceTerminal(EntityPlayer player) {
        if (player == null) return -1;
        Integer slot = findTerminal(player, (index, stack) -> unusableReason(player, stack) == null ? index : null);
        return slot == null ? -1 : slot;
    }

    public static int findTerminalSlot(EntityPlayer player, ItemStack wanted) {
        Integer slot = findTerminal(player, (index, stack) -> wanted == null || stack == wanted ? index : null);
        return slot == null ? -1 : slot;
    }

    private static <T> T findTerminal(EntityPlayer player, BiFunction<Integer, ItemStack, T> select) {
        T result = findTerminal(player.inventory, player.inventory.mainInventory.length, 0, select);
        if (result != null) return result;
        IInventory baubles = BaublesApi.getBaubles(player);
        return baubles == null ? null : findTerminal(baubles, baubles.getSizeInventory(), BAUBLE_SLOT_OFFSET, select);
    }

    private static <T> T findTerminal(IInventory inventory, int size, int offset,
        BiFunction<Integer, ItemStack, T> select) {
        for (int slot = 0; slot < size; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack == null || !(stack.getItem() instanceof ItemWirelessDualInterfaceTerminal)) continue;
            T result = select.apply(offset + slot, stack);
            if (result != null) return result;
        }
        return null;
    }

    private static PlayerMessages unusableReason(EntityPlayer player, ItemStack stack) {
        var item = (ItemWirelessDualInterfaceTerminal) stack.getItem();
        String key = item.getEncryptionKey(stack);
        if (key == null || key.isEmpty()) return PlayerMessages.DeviceNotLinked;
        return item.hasPower(player, 0.5, stack) ? null : PlayerMessages.DeviceNotPowered;
    }

    public static void writeBackTerminal(EntityPlayer player, int slot, ItemStack stack) {
        if (stack == null || getTerminalInSlot(player, slot) != stack) return;
        if (slot >= BAUBLE_SLOT_OFFSET) {
            IInventory baubles = BaublesApi.getBaubles(player);
            int index = slot - BAUBLE_SLOT_OFFSET;
            if (baubles != null && index < baubles.getSizeInventory()) {
                baubles.setInventorySlotContents(index, stack);
                try {
                    Method save = baubles.getClass()
                        .getMethod("saveNBT", NBTTagCompound.class);
                    save.invoke(baubles, player.getEntityData());
                } catch (ReflectiveOperationException ignored) {}
            }
        } else if (slot >= 0 && slot < player.inventory.getSizeInventory()) {
            player.inventory.setInventorySlotContents(slot, stack);
        }
    }

    public static void setLastGuiMode(EntityPlayer player, int slot, WirelessTerminalGuiType type) {
        ItemStack stack = getTerminalInSlot(player, slot);
        if (stack == null || type == null) return;
        Platform.openNbtData(stack)
            .setByte(LAST_GUI_MODE, (byte) type.ordinal());
        writeBackTerminal(player, slot, stack);
    }

    public static WirelessTerminalGuiType getLastGuiMode(ItemStack stack, WirelessTerminalGuiType fallback) {
        if (stack == null || !stack.hasTagCompound()
            || !stack.getTagCompound()
                .hasKey(LAST_GUI_MODE))
            return fallback;
        WirelessTerminalGuiType type = WirelessTerminalGuiType.getByOrdinal(
            stack.getTagCompound()
                .getByte(LAST_GUI_MODE));
        return type == null ? fallback : type;
    }

    public static void storeHeldItem(EntityPlayerMP player, int slot) {
        if (slot < 0 || slot >= player.inventory.mainInventory.length) return;
        ItemStack held = player.inventory.getStackInSlot(slot);
        if (held == null || held.getItem() instanceof ItemWirelessDualInterfaceTerminal) return;
        WirelessTerminalGuiObject host = storageHost(player, SecurityPermissions.INJECT);
        if (host == null || host.getItemInventory() == null) return;
        ItemStack original = held.copy();
        IAEItemStack remainder = Platform.poweredInsert(
            host,
            host.getItemInventory(),
            AEItemStack.create(original.copy()),
            new PlayerSource(player, host));
        int left = remainder == null ? 0 : (int) Math.max(0, Math.min(original.stackSize, remainder.getStackSize()));
        if (left == original.stackSize) return;
        original.stackSize = left;
        player.inventory.setInventorySlotContents(slot, left == 0 ? null : original);
        syncInventory(player, host);
    }

    public static void requestItem(EntityPlayerMP player, ItemStack requested, boolean fullStack) {
        requestItem(player, requested, fullStack, -1);
    }

    public static void requestItem(EntityPlayerMP player, ItemStack requested, boolean fullStack, int targetSlot) {
        if (requested == null || requested.getItem() == null) return;
        if (targetSlot < -1 || targetSlot >= 9) return;
        if (targetSlot >= 0 && player.inventory.getStackInSlot(targetSlot) != null) return;
        WirelessTerminalGuiObject host = storageHost(player, SecurityPermissions.EXTRACT);
        if (host == null || host.getItemInventory() == null) return;
        ItemStack offer = requested.copy();
        offer.stackSize = fullStack ? offer.getMaxStackSize() : 1;
        int free = targetSlot >= 0 ? Math.min(offer.getMaxStackSize(), player.inventory.getInventoryStackLimit())
            : availableSpace(player, offer);
        if (free == 0) return;
        IAEItemStack request = AEItemStack.create(offer);
        request.setStackSize(Math.min(offer.stackSize, free));
        IAEItemStack extracted = Platform
            .poweredExtraction(host, host.getItemInventory(), request, new PlayerSource(player, host));
        if (extracted != null) {
            ItemStack result = extracted.getItemStack();
            if (targetSlot >= 0) {
                player.inventory.setInventorySlotContents(targetSlot, result);
            } else if (!player.inventory.addItemStackToInventory(result)) {
                player.dropPlayerItemWithRandomChoice(result, false);
            }
            syncInventory(player, host);
        }
    }

    private static WirelessTerminalGuiObject storageHost(EntityPlayerMP player, SecurityPermissions permission) {
        return findTerminal(player, (slot, stack) -> {
            if (unusableReason(player, stack) != null) return null;
            WirelessTerminalGuiObject host = WirelessTerminalGuiHandler
                .buildHost(player, player.worldObj, slot, WirelessTerminalGuiType.WirelessCraftingTerminal);
            if (host == null || !host.rangeCheck() || host.getGrid() == null || host.getItemInventory() == null)
                return null;
            ISecurityGrid security = host.getGrid()
                .getCache(ISecurityGrid.class);
            return security.hasPermission(player, permission) ? host : null;
        });
    }

    private static int availableSpace(EntityPlayer player, ItemStack incoming) {
        int space = 0;
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack == null) space += Math.min(incoming.getMaxStackSize(), player.inventory.getInventoryStackLimit());
            else if (stack.isItemEqual(incoming) && ItemStack.areItemStackTagsEqual(stack, incoming)) {
                space += Math.max(
                    0,
                    Math.min(stack.getMaxStackSize(), player.inventory.getInventoryStackLimit()) - stack.stackSize);
            }
        }
        return space;
    }

    private static void syncInventory(EntityPlayerMP player, WirelessTerminalGuiObject host) {
        int nativeSlot = host.getInventorySlot();
        int slot = nativeSlot >= Platform.baublesSlotsOffset
            ? BAUBLE_SLOT_OFFSET + nativeSlot - Platform.baublesSlotsOffset
            : nativeSlot;
        writeBackTerminal(player, slot, host.getItemStack());
        player.inventory.markDirty();
        player.inventoryContainer.detectAndSendChanges();
    }

}
