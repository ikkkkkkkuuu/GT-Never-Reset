package com.xyp.gtneverreset.common.gui;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.glodblock.github.client.gui.container.ContainerMagnetFilter;
import com.glodblock.github.inventory.item.WirelessMagnetCardFilterInventory;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.gui.container.QuickEncodingTerminalContainer;
import com.xyp.gtneverreset.common.item.items.ItemWirelessDualInterfaceTerminal;
import com.xyp.gtneverreset.common.packet.NetWorkHandler;
import com.xyp.gtneverreset.common.packet.SwitchGuisPacket;
import com.xyp.gtneverreset.common.terminal.DualTerminalGuiObject;
import com.xyp.gtneverreset.common.terminal.WirelessTerminalSession;
import com.xyp.gtneverreset.utils.enums.WirelessTerminalGuiType;

import appeng.api.config.SecurityPermissions;
import appeng.api.networking.security.ISecurityGrid;
import appeng.container.AEBaseContainer;
import appeng.container.ContainerOpenContext;
import appeng.container.implementations.ContainerCraftingTerm;
import appeng.core.localization.PlayerMessages;
import appeng.helpers.WirelessTerminalGuiObject;
import appeng.items.contents.WirelessCraftingTerminalGuiObject;
import appeng.items.tools.powered.ToolWirelessTerminal;
import cpw.mods.fml.common.network.IGuiHandler;

public final class WirelessTerminalGuiHandler implements IGuiHandler {

    public static void openGui(EntityPlayer player, int slot, WirelessTerminalGuiType type) {
        if (!player.worldObj.isRemote && type != null) {
            player.openGui(GTNeverReset.INSTANCE, type.ordinal(), player.worldObj, slot, 0, 0);
        }
    }

    public static void switchGui(WirelessTerminalGuiType type) {
        NetWorkHandler.sendToServer(new SwitchGuisPacket(type));
    }

    public static WirelessTerminalGuiObject buildHost(EntityPlayer player, World world, int slot,
        WirelessTerminalGuiType type) {
        ItemStack stack = WirelessTerminalSession.getTerminalInSlot(player, slot);
        if (stack == null || !(stack.getItem() instanceof ItemWirelessDualInterfaceTerminal handler)) return null;
        int nativeSlot = nativeSlot(slot);
        return type == WirelessTerminalGuiType.WirelessDualInterfaceTerminal
            ? new DualTerminalGuiObject(handler, stack, player, world, nativeSlot)
            : new WirelessCraftingTerminalGuiObject(handler, stack, player, world, nativeSlot, 0, 0);
    }

    public static boolean canOpen(EntityPlayer player, int slot, WirelessTerminalGuiType type) {
        ItemStack stack = WirelessTerminalSession.getTerminalInSlot(player, slot);
        if (stack == null || !(stack.getItem() instanceof ItemWirelessDualInterfaceTerminal handler)) return false;
        if (type == WirelessTerminalGuiType.WirelessMagnetFilter) return true;
        // Candidate selection needs only the current link and range. The real open still validates the live stack.
        String key = handler.getEncryptionKey(stack);
        if (key == null || key.isEmpty()) return false;
        ItemStack probe = new ItemStack(handler);
        handler.setEncryptionKey(probe, key, "");
        if (handler.hasInfinityRange(stack)) probe.getTagCompound()
            .setBoolean(ToolWirelessTerminal.infinityBoosterCard, true);
        if (handler.hasInfinityPower(stack)) probe.getTagCompound()
            .setBoolean(ToolWirelessTerminal.infinityEnergyCard, true);
        var host = new WirelessTerminalGuiObject(handler, probe, player, player.worldObj, nativeSlot(slot), 0, 0);
        return host.getActionableNode() != null && hasAccess(player, host, type);
    }

    private static int nativeSlot(int slot) {
        return slot >= WirelessTerminalSession.BAUBLE_SLOT_OFFSET
            ? appeng.util.Platform.baublesSlotsOffset + slot - WirelessTerminalSession.BAUBLE_SLOT_OFFSET
            : slot;
    }

    @Override
    public Object getServerGuiElement(int id, EntityPlayer player, World world, int slot, int y, int z) {
        WirelessTerminalGuiType type = WirelessTerminalGuiType.getByOrdinal(id);
        if (type == null) return null;
        WirelessTerminalGuiObject host = buildHost(player, world, slot, type);
        if (host == null) return null;
        if (type == WirelessTerminalGuiType.WirelessMagnetFilter) {
            return new ContainerMagnetFilter(
                player.inventory,
                new WirelessMagnetCardFilterInventory(host.getItemStack(), host.getInventorySlot(), null, player));
        }
        if (host.getActionableNode() == null) {
            player.addChatMessage(PlayerMessages.OutOfRange.get());
            return null;
        }
        if (!hasAccess(player, host, type)) {
            // #tr gtnr.message.terminal_access_denied
            // # You do not have permission to use this terminal on the ME network.
            // # zh_CN 你没有在该 ME 网络上使用此终端的权限。
            player.addChatMessage(new ChatComponentTranslation("gtnr.message.terminal_access_denied"));
            return null;
        }
        AEBaseContainer container = host instanceof DualTerminalGuiObject dual
            ? new QuickEncodingTerminalContainer(player.inventory, dual)
            : new ContainerCraftingTerm(player.inventory, (WirelessCraftingTerminalGuiObject) host);
        ContainerOpenContext context = new ContainerOpenContext(host);
        context.setWorld(world);
        context.setX(slot);
        context.setSide(ForgeDirection.UNKNOWN);
        container.setOpenContext(context);
        return container;
    }

    private static boolean hasAccess(EntityPlayer player, WirelessTerminalGuiObject host,
        WirelessTerminalGuiType type) {
        ISecurityGrid security = host.getGrid()
            .getCache(ISecurityGrid.class);
        return security.hasPermission(player, SecurityPermissions.CRAFT)
            && (type != WirelessTerminalGuiType.WirelessDualInterfaceTerminal
                || security.hasPermission(player, SecurityPermissions.BUILD));
    }

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int slot, int y, int z) {
        return GTNeverReset.proxy.createTerminalGui(id, player, world, slot);
    }
}
