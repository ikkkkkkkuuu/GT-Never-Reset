package com.xyp.gtneverreset.compat.thaumicenergistics;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.MovingObjectPosition;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;

import com.xyp.gtneverreset.common.machine.hatch.VaultPortHatch;
import com.xyp.gtneverreset.common.machine.multiblock.SingularityDataHub;

import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IItemList;
import cpw.mods.fml.common.eventhandler.Event;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import thaumcraft.api.research.ScanResult;
import thaumcraft.common.lib.research.ScanManager;

public final class VaultMicroscopeScan {

    private static final String SCAN_PREFIX = "@";
    private static final ThreadLocal<String> SCANNING_PLAYER = new ThreadLocal<>();

    private VaultMicroscopeScan() {}

    public static boolean isVaultTarget(Object tile) {
        if (!(tile instanceof BaseMetaTileEntity host)) return false;
        IMetaTileEntity machine = host.getMetaTileEntity();
        return machine instanceof SingularityDataHub || machine instanceof VaultPortHatch;
    }

    public static void scan(EntityPlayerMP player, TileEntity tile, MovingObjectPosition hit) {
        if (!(tile instanceof BaseMetaTileEntity host) || hit == null
            || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK
            || hit.blockX != host.xCoord
            || hit.blockY != host.yCoord
            || hit.blockZ != host.zCoord
            || !host.isUseableByPlayer(player)) return;

        IMetaTileEntity machine = host.getMetaTileEntity();
        SingularityDataHub vault;
        if (machine instanceof SingularityDataHub controller) {
            vault = controller;
        } else if (machine instanceof VaultPortHatch port) {
            if (!(port.controller instanceof SingularityDataHub controller) || controller.portHatch != port) return;
            vault = controller;
        } else {
            return;
        }
        if (!vault.isValid() || !(vault.getBaseMetaTileEntity() instanceof BaseMetaTileEntity controllerHost)
            || !vault.isAccessAllowed(player)
            || controllerHost.privateAccess() && !player.getUniqueID()
                .equals(controllerHost.getOwnerUuid())
            || !player.worldObj.canMineBlock(player, hit.blockX, hit.blockY, hit.blockZ)) return;

        PlayerInteractEvent interaction = ForgeEventFactory.onPlayerInteract(
            player,
            PlayerInteractEvent.Action.RIGHT_CLICK_BLOCK,
            hit.blockX,
            hit.blockY,
            hit.blockZ,
            hit.sideHit,
            player.worldObj);
        if (interaction.isCanceled() || interaction.useBlock == Event.Result.DENY
            || interaction.useItem == Event.Result.DENY) return;

        IItemList<IAEItemStack> items = vault.getStoreItems();
        String previous = SCANNING_PLAYER.get();
        SCANNING_PLAYER.set(player.getCommandSenderName());
        try {
            for (IAEItemStack item : items) {
                ScanResult result = new ScanResult(
                    (byte) 1,
                    Item.getIdFromItem(item.getItem()),
                    item.getItemDamage(),
                    null,
                    "");
                if (ScanManager.isValidScanTarget(player, result, SCAN_PREFIX)) {
                    ScanManager.completeScan(player, result, SCAN_PREFIX);
                }
            }
        } finally {
            if (previous == null) SCANNING_PLAYER.remove();
            else SCANNING_PLAYER.set(previous);
        }
    }

    public static boolean ignoresAspectPrerequisites(String playerName) {
        return playerName.equals(SCANNING_PLAYER.get());
    }
}
