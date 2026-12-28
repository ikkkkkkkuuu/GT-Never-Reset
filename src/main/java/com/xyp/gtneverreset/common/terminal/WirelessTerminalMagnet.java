package com.xyp.gtneverreset.common.terminal;

import java.util.List;
import java.util.Objects;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityXPOrb;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;

import com.glodblock.github.inventory.item.WirelessMagnetCardFilterInventory;
import com.xyp.gtneverreset.common.gui.WirelessTerminalGuiHandler;
import com.xyp.gtneverreset.common.item.items.ItemWirelessDualInterfaceTerminal;
import com.xyp.gtneverreset.common.world.MagnetPickup;
import com.xyp.gtneverreset.config.ToolsConfig;
import com.xyp.gtneverreset.utils.enums.WirelessTerminalGuiType;

import appeng.api.config.SecurityPermissions;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.networking.security.PlayerSource;
import appeng.entity.EntityFloatingItem;
import appeng.helpers.WirelessTerminalGuiObject;
import appeng.util.Platform;
import appeng.util.item.AEItemStack;

public final class WirelessTerminalMagnet {

    public static final String MODE_KEY = "gtnrMagnetMode";
    private static final int SCAN_INTERVAL = 5;

    private WirelessTerminalMagnet() {}

    public static int getMode(ItemStack stack) {
        if (!stack.hasTagCompound() || !stack.getTagCompound()
            .hasKey(MODE_KEY)) return 1;
        return Math.max(
            0,
            Math.min(
                2,
                stack.getTagCompound()
                    .getInteger(MODE_KEY)));
    }

    public static void tick(ItemStack stack, EntityPlayerMP player) {
        int mode = getMode(stack);
        if (mode == 0) return;
        var scan = MagnetPickup.INSTANCE.begin(player, MagnetPickup.Source.TERMINAL);
        if (scan == null) return;
        int slot = WirelessTerminalSession.findTerminalSlot(player, stack);
        if (slot < 0) return;
        double range = Math.max(1, Math.min(64, ToolsConfig.wirelessTerminalMagnetRange));
        List<EntityItem> items = player.worldObj
            .getEntitiesWithinAABB(EntityItem.class, player.boundingBox.expand(range, range, range));
        var host = mode == 2 && !items.isEmpty() ? WirelessTerminalGuiHandler
            .buildHost(player, player.worldObj, slot, WirelessTerminalGuiType.WirelessCraftingTerminal) : null;
        if (host != null && !canInject(host, player)) host = null;
        String key = host == null ? null
            : ((ItemWirelessDualInterfaceTerminal) stack.getItem()).getEncryptionKey(stack);
        WirelessMagnetCardFilterInventory filter = null;
        for (EntityItem entity; (entity = scan.next(items)) != null;) {
            if (!eligible(entity, player, range)) continue;
            ItemStack dropped = entity.getEntityItem();
            if (dropped == null) continue;
            if (filter == null) {
                Platform.openNbtData(stack);
                filter = new WirelessMagnetCardFilterInventory(stack, slot, null, player);
            }
            if (!filter.isPassFilter(dropped)) continue;
            if (mode == 1 || host == null || host.getItemInventory() == null) {
                scan.collect(player, entity);
                continue;
            }
            if (!scan.tryNetwork(player, entity)) continue;
            if (WirelessTerminalSession.getTerminalInSlot(player, slot) != stack || getMode(stack) != 2
                || !(stack.getItem() instanceof ItemWirelessDualInterfaceTerminal handler)
                || !Objects.equals(key, handler.getEncryptionKey(stack))
                || !canInject(host, player)) break;
            var inventory = host.getItemInventory();
            if (inventory == null) break;
            if (!eligible(entity, player, range)) continue;
            dropped = entity.getEntityItem();
            if (!filter.checkCache(stack)) filter = new WirelessMagnetCardFilterInventory(stack, slot, null, player);
            if (dropped == null || dropped.stackSize <= 0 || !filter.isPassFilter(dropped)) continue;
            int original = dropped.stackSize;
            var remainder = Platform
                .poweredInsert(host, inventory, AEItemStack.create(dropped.copy()), new PlayerSource(player, host));
            int left = remainder == null ? 0 : (int) remainder.getStackSize();
            if (left < original) {
                player.onItemPickup(entity, original - left);
                if (left == 0) entity.setDead();
                else {
                    ItemStack rest = dropped.copy();
                    rest.stackSize = left;
                    entity.setEntityItemStack(rest);
                }
            }
        }
        if (player.ticksExisted % SCAN_INTERVAL == 0) {
            List<EntityXPOrb> orbs = player.worldObj
                .getEntitiesWithinAABB(EntityXPOrb.class, player.boundingBox.expand(range, range, range));
            for (EntityXPOrb orb : orbs) {
                if (!orb.isDead && player.worldObj.getClosestPlayerToEntity(orb, range) == player)
                    orb.onCollideWithPlayer(player);
            }
        }
        if (filter != null && (mode == 2 || !filter.checkCache(stack)))
            WirelessTerminalSession.writeBackTerminal(player, slot, stack);
    }

    private static boolean eligible(EntityItem entity, EntityPlayerMP player, double range) {
        return !entity.isDead && !(entity instanceof EntityFloatingItem)
            && entity.delayBeforeCanPickup <= 0
            && !entity.getEntityData()
                .getBoolean("PreventRemoteMovement")
            && player.worldObj.getClosestPlayerToEntity(entity, range) == player;
    }

    private static boolean canInject(WirelessTerminalGuiObject host, EntityPlayerMP player) {
        if (!host.rangeCheck() || host.getGrid() == null) return false;
        ISecurityGrid security = host.getGrid()
            .getCache(ISecurityGrid.class);
        return security != null && security.hasPermission(player, SecurityPermissions.INJECT);
    }
}
