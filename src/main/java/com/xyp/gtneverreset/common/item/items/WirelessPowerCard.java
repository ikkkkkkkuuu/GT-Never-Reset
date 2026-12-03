package com.xyp.gtneverreset.common.item.items;

import java.util.List;
import java.util.UUID;

import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;

import com.cleanroommc.modularui.api.IGuiHolder;
import com.cleanroommc.modularui.factory.GuiFactories;
import com.cleanroommc.modularui.factory.PlayerInventoryGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.gtnewhorizon.gtnhlib.item.ItemStackNBT;
import com.xyp.gtneverreset.client.GTNRCreativeTabs;
import com.xyp.gtneverreset.common.gui.WirelessPowerCardGui;
import com.xyp.gtneverreset.common.wireless.IWirelessPowerReceiver;
import com.xyp.gtneverreset.common.wireless.WirelessCardInventory;
import com.xyp.gtneverreset.common.wireless.WirelessPowerSavedData;
import com.xyp.gtneverreset.common.wireless.WirelessPowerTransfer;

import baubles.api.BaubleType;
import baubles.api.expanded.BaubleExpandedSlots;
import baubles.api.expanded.IBaubleExpanded;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.common.misc.WirelessNetworkManager;

public final class WirelessPowerCard extends Item implements IBaubleExpanded, IGuiHolder<PlayerInventoryGuiData> {

    private static final String MERGE_TYPES_KEY = "powerMergeTypes";

    public WirelessPowerCard() {
        // #tr item.gtneverreset.wireless_power_card.name
        // # Wireless Power Card
        // # zh_CN 无线电网卡
        setUnlocalizedName("gtneverreset.wireless_power_card");
        setTextureName("gtneverreset:wireless_power_card");
        setMaxStackSize(1);
        setCreativeTab(GTNRCreativeTabs.ITEMS);
    }

    @Override
    public ModularPanel buildUI(PlayerInventoryGuiData data, PanelSyncManager sync, UISettings settings) {
        return WirelessPowerCardGui.build(data, sync, settings);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public ModularScreen createScreen(PlayerInventoryGuiData data, ModularPanel panel) {
        return WirelessPowerCardGui.createScreen(panel);
    }

    @Override
    public boolean onItemUseFirst(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side,
        float hitX, float hitY, float hitZ) {
        if (world.isRemote) return false;
        if (!(world.getTileEntity(x, y, z) instanceof BaseMetaTileEntity tile)
            || !WirelessPowerTransfer.supports(tile)) {
            // #tr gtnr.power.card.unsupported
            // # Use on a GT EU machine or energy input hatch. Multiblocks receive power through their energy hatches.
            // # zh_CN 请对 GT EU 机器或能源输入仓使用；多方块通过能源仓接入。
            player.addChatMessage(new ChatComponentTranslation("gtnr.power.card.unsupported"));
            return true;
        }
        UUID source = source(stack, player, true);
        var saved = WirelessPowerSavedData.get();
        var connection = saved == null ? null
            : saved.connection(((IWirelessPowerReceiver) tile).gtnr$powerConnection());
        if (connection != null && connection.owner.equals(player.getUniqueID())
            && connection.powerSource()
                .equals(source)
            && tile.isUseableByPlayer(player)
            && player.canPlayerEdit(x, y, z, side, stack)) {
            saved.remove(connection.id, player.getUniqueID());
            // #tr gtnr.power.card.disconnected
            // # Disconnected from wireless power.
            // # zh_CN 已断开无线供电。
            player.addChatMessage(new ChatComponentTranslation("gtnr.power.card.disconnected"));
        } else if (saved != null && !saved.canUseSource(player.getUniqueID(), source)) {
            // #tr gtnr.power.card.source_denied
            // # The selected power source requires approval. Open the card to request access or choose another source.
            // # zh_CN 所选供电源需要授权。请打开电网卡申请接入或更换供电源。
            player.addChatMessage(new ChatComponentTranslation("gtnr.power.card.source_denied"));
        } else if (WirelessPowerTransfer.connect(tile, player, source)) {
            // #tr gtnr.power.card.connected
            // # Connected to %s's wireless power network.
            // # zh_CN 已接入 %s 的无线电网。
            player.addChatMessage(new ChatComponentTranslation("gtnr.power.card.connected", saved.name(source)));
        } else {
            // #tr gtnr.power.card.denied
            // # Cannot connect: check machine access and the selected power network.
            // # zh_CN 无法接入：请检查机器操作权限和所选电网是否有效。
            player.addChatMessage(new ChatComponentTranslation("gtnr.power.card.denied"));
        }
        return true;
    }

    @Override
    public boolean onItemUse(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side,
        float hitX, float hitY, float hitZ) {
        return true;
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (world.isRemote) return stack;
        MovingObjectPosition hit = getMovingObjectPositionFromPlayer(world, player, false);
        if (hit != null && hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK) return stack;
        if (player.isSneaking()) {
            toggleAutomatic(stack, player);
            player.addChatMessage(new ChatComponentTranslation(automatic(stack) ? autoOnKey() : autoOffKey()));
        } else {
            GuiFactories.playerInventory()
                .openFromMainHand(player);
        }
        return stack;
    }

    public static UUID source(ItemStack card, EntityPlayer player, boolean initialize) {
        UUID owner = player.getUniqueID();
        if (initialize && !player.worldObj.isRemote) WirelessNetworkManager.strongCheckOrAddUser(owner);
        UUID selected = WirelessPowerSavedData.uuid(card.getTagCompound(), "powerSource");
        return selected == null || selected.equals(owner) ? WirelessPowerSavedData.teamSource(owner) : selected;
    }

    public static boolean selectSource(ItemStack card, EntityPlayer player, UUID source) {
        if (player.worldObj.isRemote) return false;
        var saved = WirelessPowerSavedData.get();
        UUID owner = player.getUniqueID();
        if (saved == null || !saved.canUseSource(owner, source)) return false;
        NBTTagCompound tag = ItemStackNBT.get(card);
        if (source.equals(WirelessPowerSavedData.teamSource(owner))) {
            tag.removeTag("powerSource");
            tag.removeTag("powerSourceName");
        } else {
            tag.setString("powerSource", source.toString());
            tag.setString("powerSourceName", saved.name(source));
        }
        WirelessCardInventory.sync(player, card);
        return true;
    }

    public static boolean automatic(ItemStack card) {
        return card != null && card.stackSize > 0
            && card.getItem() instanceof WirelessPowerCard
            && (card.getTagCompound() == null || !card.getTagCompound()
                .getBoolean("disableAutoPower"));
    }

    public static void toggleAutomatic(ItemStack card, EntityPlayer player) {
        ItemStackNBT.get(card)
            .setBoolean("disableAutoPower", automatic(card));
        WirelessCardInventory.sync(player, card);
    }

    public static boolean mergeTypes(ItemStack card) {
        NBTTagCompound tag = card.getTagCompound();
        return tag != null && tag.getBoolean(MERGE_TYPES_KEY);
    }

    public static void toggleGrouping(ItemStack card, EntityPlayer player) {
        ItemStackNBT.invertBoolean(card, MERGE_TYPES_KEY);
        WirelessCardInventory.sync(player, card);
    }

    public static String autoOnKey() {
        // #tr gtnr.power.card.auto_on
        // # Auto-connect: ON
        // # zh_CN 自动连接：开启
        return "gtnr.power.card.auto_on";
    }

    public static String autoOffKey() {
        // #tr gtnr.power.card.auto_off
        // # Auto-connect: OFF
        // # zh_CN 自动连接：关闭
        return "gtnr.power.card.auto_off";
    }

    @Override
    public BaubleType getBaubleType(ItemStack stack) {
        return BaubleType.RING;
    }

    @Override
    public String[] getBaubleTypes(ItemStack stack) {
        return new String[] { BaubleExpandedSlots.universalType };
    }

    @Override
    public void onWornTick(ItemStack stack, EntityLivingBase wearer) {}

    @Override
    public void onEquipped(ItemStack stack, EntityLivingBase wearer) {}

    @Override
    public void onUnequipped(ItemStack stack, EntityLivingBase wearer) {}

    @Override
    public boolean canEquip(ItemStack stack, EntityLivingBase wearer) {
        return wearer instanceof EntityPlayer;
    }

    @Override
    public boolean canUnequip(ItemStack stack, EntityLivingBase wearer) {
        return true;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List<String> lines, boolean advanced) {
        lines.add(StatCollector.translateToLocal(automatic(stack) ? autoOnKey() : autoOffKey()));
        // #tr gtnr.power.card.source
        // # Power source: %s
        // # zh_CN 供电源：%s
        // #tr gtnr.power.card.self
        // # Your wireless power network
        // # zh_CN 使用者自己的无线电网
        String name = stack.getTagCompound() == null ? ""
            : stack.getTagCompound()
                .getString("powerSourceName");
        lines.add(
            StatCollector.translateToLocalFormatted(
                "gtnr.power.card.source",
                name.isEmpty() ? StatCollector.translateToLocal("gtnr.power.card.self") : name));
        // #tr gtnr.power.card.use
        // # Right-click a GT receiver to connect/disconnect; right-click air to manage networks and devices.
        // # zh_CN 右键 GT 用电设备连接／断开；右键空气选择电网、管理设备。
        lines.add(StatCollector.translateToLocal("gtnr.power.card.use"));
        // #tr gtnr.power.card.auto
        // # Carry in your inventory or Baubles to connect newly placed GT receivers. Sneak-right-click air to toggle.
        // # zh_CN 放在背包或饰品栏，自动接入新放置的 GT 用电设备；潜行右键空气切换自动连接。
        lines.add(StatCollector.translateToLocal("gtnr.power.card.auto"));
        // #tr gtnr.power.card.multiple
        // # Multiple enabled cards with different sources suspend automatic connection.
        // # zh_CN 同时携带多张已开启自动连接、但选择不同电网的卡时，自动连接暂停。
        lines.add(StatCollector.translateToLocal("gtnr.power.card.multiple"));
        // #tr gtnr.power.card.limits
        // # Uses real EU, respects voltage and amperage limits, and does not load chunks.
        // # zh_CN 消耗实际 EU，保留电压与安培限制，不加载区块。
        // #tr gtnr.power.card.approval
        // # Power sources outside your GT team require approval from their owner.
        // # zh_CN 使用其他 GT 队伍的供电源需要对方同意。
        lines.add(StatCollector.translateToLocal("gtnr.power.card.limits"));
        lines.add(StatCollector.translateToLocal("gtnr.power.card.approval"));
    }
}
