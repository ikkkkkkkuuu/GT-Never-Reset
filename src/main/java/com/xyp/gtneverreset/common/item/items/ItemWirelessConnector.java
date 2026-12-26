package com.xyp.gtneverreset.common.item.items;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.xyp.gtneverreset.api.packaged.PackagedTarget;
import com.xyp.gtneverreset.client.GTNRCreativeTabs;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityOverloadedProvider;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider;
import com.xyp.gtneverreset.common.packet.NetWorkHandler;
import com.xyp.gtneverreset.common.packet.PackagedConnectorPacket;
import com.xyp.gtnrlib.mod.ModList;

/** Upstream animated selection tool, with normal-select / Shift-bind controls that bypass target GUIs. */
public final class ItemWirelessConnector extends Item {

    public ItemWirelessConnector() {
        // #tr item.packaged_wireless_connector.name
        // # Item Wireless Connector
        // # zh_CN 物品无线连接器
        setUnlocalizedName("packaged_wireless_connector");
        setMaxStackSize(1);
        setCreativeTab(GTNRCreativeTabs.ITEMS);
        setTextureName(ModList.GTNeverReset.getResourcePath("packaged/wireless_connector"));
    }

    @Override
    public boolean onItemUseFirst(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side,
        float hitX, float hitY, float hitZ) {
        if (world.isRemote) NetWorkHandler.sendToServer(new PackagedConnectorPacket(x, y, z, side));
        // The custom request is the sole mutation path; vanilla must not perform the action twice.
        return true;
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (!world.isRemote && stack.hasTagCompound()
            && stack.getTagCompound()
                .hasKey("SelectedProvider")) {
            stack.getTagCompound()
                .removeTag("SelectedProvider");
            if (stack.getTagCompound()
                .hasNoTags()) stack.setTagCompound(null);
            // #tr gtnr.chat.packaged.deselected
            // # Provider selection cleared.
            // # zh_CN 已取消选择供应器。
            player.addChatMessage(new ChatComponentTranslation("gtnr.chat.packaged.deselected"));
        }
        return stack;
    }

    public static PackagedTarget selection(ItemStack stack) {
        return stack != null && stack.hasTagCompound() ? PackagedTarget.read(
            stack.getTagCompound()
                .getCompoundTag("SelectedProvider"))
            : null;
    }

    /** Applies the connector action after the server packet handler validates the interaction. */
    public static void use(EntityPlayer player, int x, int y, int z, int face) {
        World world = player.worldObj;
        ItemStack held = player.getHeldItem();
        if (world.getTileEntity(x, y, z) instanceof TileEntityOverloadedProvider provider) {
            if (player.isSneaking() || !provider.canConfigure(player)) return;
            if (!held.hasTagCompound()) held.setTagCompound(new NBTTagCompound());
            NBTTagCompound selected = new PackagedTarget(world.provider.dimensionId, x, y, z, face).write();
            selected.setString("HostType", "overloaded_provider");
            held.getTagCompound()
                .setTag("SelectedProvider", selected);
            player.addChatMessage(new ChatComponentTranslation("gtnr.chat.packaged.selected", x, y, z));
            return;
        }
        if (world.getTileEntity(x, y, z) instanceof TileEntityPackagedProvider provider) {
            if (player.isSneaking() || !provider.canConfigure(player)) return;
            if (!held.hasTagCompound()) held.setTagCompound(new NBTTagCompound());
            NBTTagCompound selected = new PackagedTarget(world.provider.dimensionId, x, y, z, face).write();
            selected.setString("HostType", "provider");
            held.getTagCompound()
                .setTag("SelectedProvider", selected);
            // #tr gtnr.chat.packaged.selected
            // # Selected provider at %s, %s, %s.
            // # zh_CN 已选择供应器：%s，%s，%s。
            player.addChatMessage(new ChatComponentTranslation("gtnr.chat.packaged.selected", x, y, z));
            return;
        }
        if (!player.isSneaking()) return;
        PackagedTarget selected = selection(held);
        if (selected != null && selected.resolve(world) instanceof TileEntityOverloadedProvider provider) {
            if (!provider.canConfigure(player)) return;
            boolean bound = provider.bind(new PackagedTarget(world.provider.dimensionId, x, y, z, face));
            player.addChatMessage(
                new ChatComponentTranslation(
                    bound ? "gtnr.chat.packaged.bound" : "gtnr.chat.packaged.bind_failed",
                    x,
                    y,
                    z));
            return;
        }
        if (selected == null || !(selected.resolve(world) instanceof TileEntityPackagedProvider provider)
            || !provider.canConfigure(player)) {
            // #tr gtnr.chat.packaged.no_selection
            // # Select an available provider in this dimension first.
            // # zh_CN 请先选择本维度已加载的供应器。
            player.addChatMessage(new ChatComponentTranslation("gtnr.chat.packaged.no_selection"));
            return;
        }
        if (provider.bind(new PackagedTarget(world.provider.dimensionId, x, y, z, face))) {
            // #tr gtnr.chat.packaged.bound
            // # Target connected: %s, %s, %s.
            // # zh_CN 已连接目标：%s，%s，%s。
            player.addChatMessage(new ChatComponentTranslation("gtnr.chat.packaged.bound", x, y, z));
        } else {
            // #tr gtnr.chat.packaged.bind_failed
            // # Cannot connect: duplicate, invalid target, or connection limit reached.
            // # zh_CN 无法连接：重复、无效目标或连接数量已达上限。
            player.addChatMessage(new ChatComponentTranslation("gtnr.chat.packaged.bind_failed"));
        }
    }

    @Override
    public void addInformation(ItemStack stack, EntityPlayer player, List lines, boolean advanced) {
        // #tr gtnr.tooltip.packaged.connector_info
        // # {\\GOLD}Wireless Binding Tool{\\RESET}: links Packaged Pattern Providers to machines or altars
        // # zh_CN {\\GOLD}无线绑定工具{\\RESET}：把无线封包样板供应器绑定到目标机器或祭坛
        lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.connector_info"));
        // #tr gtnr.tooltip.overloaded.connector
        // # Also links {\\AQUA}Overloaded Providers{\\RESET} (same dim, 128 blocks, up to 1024 targets)
        // # zh_CN 同样支持绑定{\\AQUA}过载无线样板供应器{\\RESET}（同维度、128 格内，最多 1024 台机器）
        lines.add(StatCollector.translateToLocal("gtnr.tooltip.overloaded.connector"));
        // #tr gtnr.tooltip.packaged.connector_select
        // # {\\YELLOW}Right-click{\\RESET} a provider to select it as the sender
        // # zh_CN {\\YELLOW}右键{\\RESET}供应器选中发料端
        lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.connector_select"));
        // #tr gtnr.tooltip.packaged.connector_bind
        // # {\\YELLOW}Shift + Right-click{\\RESET} a target controller or altar to bind it
        // # zh_CN {\\YELLOW}Shift+右键{\\RESET}目标机器控制器或祭坛完成绑定
        lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.connector_bind"));
        // #tr gtnr.tooltip.packaged.connector_clear
        // # {\\YELLOW}Right-click air{\\RESET} to clear the current selection
        // # zh_CN {\\YELLOW}右键空气{\\RESET}清除当前选中的供应器
        lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.connector_clear"));
        // #tr gtnr.tooltip.packaged.connector_dimension
        // # Provider and targets must stay loaded in the {\\AQUA}same dimension{\\RESET}
        // # zh_CN 供应器与目标须在{\\AQUA}同一维度{\\RESET}并保持区块加载
        lines.add(StatCollector.translateToLocal("gtnr.tooltip.packaged.connector_dimension"));
        // #tr gtnr.tooltip.packaged.connector_limit
        // # Each Packaged Pattern Provider supports up to {\\AQUA}%s{\\RESET} distinct targets
        // # zh_CN 每台无线封包样板供应器最多绑定 {\\AQUA}%s{\\RESET} 个不同目标
        lines.add(
            StatCollector.translateToLocalFormatted(
                "gtnr.tooltip.packaged.connector_limit",
                TileEntityPackagedProvider.MAX_TARGETS));
        PackagedTarget selected = selection(stack);
        if (selected != null) {
            // #tr gtnr.tooltip.packaged.connector_selection
            // # {\\GREEN}Selected Provider{\\RESET}: Dim %s (%s, %s, %s)
            // # zh_CN {\\GREEN}当前已选供应器{\\RESET}：维度 %s（%s, %s, %s）
            lines.add(
                StatCollector.translateToLocalFormatted(
                    "gtnr.tooltip.packaged.connector_selection",
                    selected.dimension,
                    selected.x,
                    selected.y,
                    selected.z));
        }
    }
}
