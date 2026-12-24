package com.xyp.gtneverreset.common.item.items;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.I18n;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.world.World;

import org.lwjgl.input.Keyboard;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.client.GTNRCreativeTabs;
import com.xyp.gtneverreset.client.terminal.WirelessTerminalInputHandler;
import com.xyp.gtneverreset.common.gui.WirelessTerminalMagnetGui;
import com.xyp.gtneverreset.common.terminal.WirelessTerminalMagnet;
import com.xyp.gtneverreset.common.terminal.WirelessTerminalSession;
import com.xyp.gtneverreset.utils.enums.ModsItemlist;
import com.xyp.gtnrlib.mod.ModList;

import appeng.api.implementations.guiobjects.IGuiItem;
import appeng.api.implementations.guiobjects.IGuiItemObject;
import appeng.helpers.ICustomButtonDataObject;
import appeng.helpers.ICustomButtonProvider;
import appeng.helpers.ICustomButtonSource;
import appeng.items.contents.WirelessCraftingTerminalGuiObject;
import appeng.items.tools.powered.ToolWirelessTerminal;
import baubles.api.expanded.BaubleExpandedSlots;
import codechicken.nei.KeyManager;
import codechicken.nei.NEIClientUtils;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public final class ItemWirelessDualInterfaceTerminal extends ToolWirelessTerminal
    implements IGuiItem, ICustomButtonSource {

    public static final String REGISTRY_NAME = "wireless_dual_interface_terminal";

    public ItemWirelessDualInterfaceTerminal() {
        // #tr item.wireless_dual_interface_terminal.name
        // # ME Wireless Dual Interface Terminal
        // # zh_CN ME无线二合一接口终端
        setUnlocalizedName(REGISTRY_NAME);
        setTextureName(GTNeverReset.MODID + ":" + REGISTRY_NAME);
        setCreativeTab(GTNRCreativeTabs.ITEMS);
    }

    @Override
    public boolean canHandle(ItemStack stack) {
        return stack != null && stack.getItem() == this;
    }

    @Override
    public ICustomButtonDataObject getCustomDataObject(ICustomButtonProvider provider) {
        return new WirelessTerminalMagnetGui();
    }

    @Override
    public void onUpdate(ItemStack stack, World world, Entity entity, int slot, boolean selected) {
        if (entity instanceof EntityPlayerMP player) {
            WirelessTerminalMagnet.tick(stack, player);
        }
    }

    @Override
    public void onWornTick(ItemStack stack, EntityLivingBase wearer) {
        if (wearer instanceof EntityPlayerMP player) {
            WirelessTerminalMagnet.tick(stack, player);
        }
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (!world.isRemote) WirelessTerminalSession.open(player, player.inventory.currentItem, null);
        return stack;
    }

    @Override
    public void openGui(ItemStack stack, World world, EntityPlayer player, Object mode) {
        if (world.isRemote) return;
        int slot = WirelessTerminalSession.findTerminalSlot(player, stack);
        if (slot >= 0) WirelessTerminalSession.open(player, slot, null);
    }

    @Override
    public boolean hasInfinityPower(ItemStack stack) {
        return stack.hasTagCompound() && stack.getTagCompound()
            .getBoolean(infinityEnergyCard);
    }

    @Override
    public boolean hasInfinityRange(ItemStack stack) {
        return stack.hasTagCompound() && stack.getTagCompound()
            .getBoolean(infinityBoosterCard);
    }

    @Override
    public boolean hasPower(EntityPlayer player, double amount, ItemStack stack) {
        return hasInfinityPower(stack) || super.hasPower(player, amount, stack);
    }

    @Override
    public boolean usePower(EntityPlayer player, double amount, ItemStack stack) {
        return hasInfinityPower(stack) || super.usePower(player, amount, stack);
    }

    @Override
    public String[] getBaubleTypes(ItemStack stack) {
        List<String> types = new ArrayList<>();
        for (String type : BaubleExpandedSlots.getCurrentlyRegisteredTypes()) {
            if (type != null && !type.equals(BaubleExpandedSlots.unknownType)
                && !type.equals(BaubleExpandedSlots.invalidType)) types.add(type);
        }
        return types.toArray(new String[0]);
    }

    @Override
    public IGuiItemObject getGuiObject(ItemStack stack, World world, EntityPlayer player, int x, int y, int z) {
        return new WirelessCraftingTerminalGuiObject(this, stack, player, world, x, y, z);
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void addCheckedInformation(ItemStack stack, EntityPlayer player, List<String> lines, boolean more) {
        super.addCheckedInformation(stack, player, lines, more);
        if (GuiScreen.isShiftKeyDown()) {
            // #tr gtnr.tooltip.wireless_dual_interface_terminal.desc
            // # Access ME interfaces and encode patterns wirelessly
            // # zh_CN 无线访问 ME 接口并编码样板
            lines.add(I18n.format("gtnr.tooltip.wireless_dual_interface_terminal.desc"));
            // #tr gtnr.tooltip.wireless_dual_interface_terminal.magnet
            // # Built-in magnet: Off/Inventory/ME and filters via side buttons. Sneak to pause.
            // # zh_CN 内置磁力功能，默认吸入背包；侧边按钮切换关闭/背包/ME及过滤设置，潜行暂停。
            lines.add(I18n.format("gtnr.tooltip.wireless_dual_interface_terminal.magnet"));
            // #tr gtnr.tooltip.wireless_dual_interface_terminal.key_open
            // # §7Press §b%s§7 to open the terminal
            // # zh_CN §7按 §b%s§7 打开终端
            lines.add(
                I18n.format(
                    "gtnr.tooltip.wireless_dual_interface_terminal.key_open",
                    keyName(WirelessTerminalInputHandler.OPEN_TERMINAL)));
            // #tr gtnr.tooltip.wireless_dual_interface_terminal.key_send
            // # §7Press §b%s§7 to send the held item to the ME network
            // # zh_CN §7按 §b%s§7 将手持物品存入 ME 网络
            lines.add(
                I18n.format(
                    "gtnr.tooltip.wireless_dual_interface_terminal.key_send",
                    keyName(WirelessTerminalInputHandler.SEND_HELD_ITEM)));
            // #tr gtnr.tooltip.wireless_dual_interface_terminal.nei_to_inv
            // # §7Shift/Ctrl+middle-click an NEI item to request it from the ME network
            // # zh_CN §7Shift/Ctrl+中键点击 NEI 物品，从 ME 网络提取到物品栏
            lines.add(I18n.format("gtnr.tooltip.wireless_dual_interface_terminal.nei_to_inv"));
            if (ModList.NotEnoughItems.isModLoaded()) {
                String pull = KeyManager.getKeyName("bookmark.pull_items");
                if (pull != null) {
                    // #tr gtnr.tooltip.wireless_dual_interface_terminal.bookmarks
                    // # §7On an NEI bookmark group, press §b%s§7 to pull from ME or §b%s§7 to fill only missing amounts
                    // # zh_CN §7在 NEI 书签组上按 §b%s§7 从 ME 取料，按 §b%s§7 仅补齐背包缺少的材料
                    lines.add(
                        I18n.format(
                            "gtnr.tooltip.wireless_dual_interface_terminal.bookmarks",
                            pull,
                            KeyManager.getKeyName("bookmark.pull_items", NEIClientUtils.SHIFT_HASH)));
                }
            }
        } else {
            // #tr gtnr.tooltip.shift_for_more
            // # §7Hold §bShift§7 for controls and functions
            // # zh_CN §7按住 §bShift§7 查看功能和操作
            lines.add(I18n.format("gtnr.tooltip.shift_for_more"));
        }
        if (GuiScreen.isCtrlKeyDown()) {
            // #tr gtnr.tooltip.wireless.installed
            // # Installed cards:
            // # zh_CN 已安装的卡：
            lines.add(I18n.format("gtnr.tooltip.wireless.installed"));
            if (stack.getItem() instanceof ItemWirelessDualInterfaceTerminal terminal) {
                if (terminal.hasInfinityRange(stack)) addCardName(lines, ModsItemlist.InfinityBoosterCard.get(1));
                if (terminal.hasInfinityPower(stack)) addCardName(lines, ModsItemlist.EnergyCard.get(1));
            }
        } else {
            // #tr gtnr.tooltip.ctrl_for_more
            // # §7Hold §bCtrl§7 to view installed cards
            // # zh_CN §7按住 §bCtrl§7 查看已安装的卡
            lines.add(I18n.format("gtnr.tooltip.ctrl_for_more"));
        }
    }

    @SideOnly(Side.CLIENT)
    private static void addCardName(List<String> lines, ItemStack card) {
        if (card != null) lines.add("  " + EnumChatFormatting.GOLD + card.getDisplayName());
    }

    @SideOnly(Side.CLIENT)
    private static String keyName(KeyBinding key) {
        if (key == null || key.getKeyCode() == Keyboard.CHAR_NONE) {
            // #tr gtnr.tooltip.key_unbound
            // # Unbound
            // # zh_CN 未绑定
            return I18n.format("gtnr.tooltip.key_unbound");
        }
        return GameSettings.getKeyDisplayString(key.getKeyCode());
    }
}
