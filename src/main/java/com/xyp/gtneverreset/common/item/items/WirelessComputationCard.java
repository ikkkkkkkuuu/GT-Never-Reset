package com.xyp.gtneverreset.common.item.items;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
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
import com.xyp.gtneverreset.client.GTNRCreativeTabs;
import com.xyp.gtneverreset.common.gui.WirelessComputationCardGui;
import com.xyp.gtneverreset.common.wireless.WirelessComputationNetwork;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.metatileentity.BaseMetaTileEntity;

public final class WirelessComputationCard extends Item implements IGuiHolder<PlayerInventoryGuiData> {

    public static final String REGISTRY_NAME = "wireless_computation_card";

    public WirelessComputationCard() {
        // #tr item.gtneverreset.wireless_computation_card.name
        // # Wireless Computation Card
        // # zh_CN 无线算力卡
        setUnlocalizedName("gtneverreset.wireless_computation_card");
        setTextureName("gtneverreset:" + REGISTRY_NAME);
        setMaxStackSize(1);
        setCreativeTab(GTNRCreativeTabs.ITEMS);
    }

    @Override
    public ModularPanel buildUI(PlayerInventoryGuiData data, PanelSyncManager sync, UISettings settings) {
        return WirelessComputationCardGui.build(data, sync, settings);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public ModularScreen createScreen(PlayerInventoryGuiData data, ModularPanel panel) {
        return WirelessComputationCardGui.createScreen(panel);
    }

    @Override
    public boolean onItemUseFirst(ItemStack stack, EntityPlayer player, World world, int x, int y, int z, int side,
        float hitX, float hitY, float hitZ) {
        if (world.isRemote || !(world.getTileEntity(x, y, z) instanceof BaseMetaTileEntity tile)
            || !WirelessComputationNetwork.supports(tile)) return false;
        var owner = player.getUniqueID();
        var network = WirelessComputationNetwork.get();
        if (network == null || !owner.equals(tile.getOwnerUuid())
            || !tile.isUseableByPlayer(player)
            || !player.canPlayerEdit(x, y, z, side, stack)) {
            // #tr gtnr.computation.card.denied
            // # You can only connect optical connectors you own and can access.
            // # zh_CN 只能连接你拥有且有权操作的光学接口。
            player.addChatMessage(new ChatComponentTranslation("gtnr.computation.card.denied"));
        } else if (network.toggle(tile, owner)) {
            // #tr gtnr.computation.card.connected
            // # Optical connector joined your wireless computation network.
            // # zh_CN 光学接口已接入你的无线算力网络。
            player.addChatMessage(new ChatComponentTranslation("gtnr.computation.card.connected"));
        } else {
            // #tr gtnr.computation.card.disconnected
            // # Optical connector disconnected from wireless computation.
            // # zh_CN 光学接口已断开无线算力网络。
            player.addChatMessage(new ChatComponentTranslation("gtnr.computation.card.disconnected"));
        }
        return true;
    }

    @Override
    public ItemStack onItemRightClick(ItemStack stack, World world, EntityPlayer player) {
        if (!world.isRemote) {
            MovingObjectPosition hit = getMovingObjectPositionFromPlayer(world, player, false);
            if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK)
                GuiFactories.playerInventory()
                    .openFromMainHand(player);
        }
        return stack;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void addInformation(ItemStack stack, EntityPlayer player, List<String> lines, boolean advanced) {
        // #tr gtnr.computation.card.use
        // # Right-click an optical connector to connect or disconnect it.
        // # zh_CN 右键普通光学接口进行连接或断开。
        lines.add(StatCollector.translateToLocal("gtnr.computation.card.use"));
        // #tr gtnr.computation.card.manage
        // # Right-click in the air to manage the network.
        // # zh_CN 对空气右键可管理无线算力网络。
        lines.add(StatCollector.translateToLocal("gtnr.computation.card.manage"));
    }
}
