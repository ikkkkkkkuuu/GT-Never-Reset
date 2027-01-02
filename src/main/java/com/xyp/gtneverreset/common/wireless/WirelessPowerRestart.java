package com.xyp.gtneverreset.common.wireless;

import java.math.BigInteger;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.FakePlayer;

import com.xyp.gtneverreset.common.wireless.WirelessPowerSavedData.ConnectionSnapshot;

import gregtech.GTMod;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.util.shutdown.ShutDownReasonRegistry;

public final class WirelessPowerRestart {

    private WirelessPowerRestart() {}

    public static boolean loaded(BaseMetaTileEntity controller) {
        var world = controller.getWorld();
        return !controller.isInvalid() && world != null
            && DimensionManager.getWorld(world.provider.dimensionId) == world
            && world.getChunkProvider()
                .chunkExists(controller.xCoord >> 4, controller.zCoord >> 4)
            && world.getTileEntity(controller.xCoord, controller.yCoord, controller.zCoord) == controller;
    }

    public static String status(BaseMetaTileEntity controller) {
        if (controller.isAllowedToWork()) return controller.isActive() ? "run" : "idle";
        if (!controller.wasShutdown()) return "manual";
        // GT serializes several shutdown reasons as the same result type. Only the key survives a reload distinctly.
        return ShutDownReasonRegistry.POWER_LOSS.getKey()
            .equals(
                controller.getLastShutDownReason()
                    .getKey()) ? "loss" : "service";
    }

    public static String blocked(EntityPlayer player, WirelessPowerSavedData saved, BaseMetaTileEntity controller,
        List<ConnectionSnapshot> inputs) {
        if (!(controller.getMetaTileEntity() instanceof MTEMultiBlockBase machine)
            || machine.getBaseMetaTileEntity() != controller) return "removed";
        UUID owner = player.getUniqueID();
        if (player instanceof FakePlayer || player.worldObj.isRemote
            || !owner.equals(controller.getOwnerUuid())
            || !controller.canAccessData()
            || !machine.isAccessAllowed(player)
            || !player.canPlayerEdit(
                controller.xCoord,
                controller.yCoord,
                controller.zCoord,
                1,
                player.getCurrentEquippedItem()))
            return "denied";
        if (!machine.mMachine || machine.mStructureChanged) return "incomplete";
        if (machine.shouldCheckMaintenance() && machine.getRepairStatus() <= 0) return "service";
        if (inputs.isEmpty()) return "removed";
        Set<UUID> links = new HashSet<>();
        for (ConnectionSnapshot input : inputs) {
            var connection = input.connection();
            if (!owner.equals(connection.owner) || saved.connection(connection.id) != connection) return "removed";
            links.add(connection.id);
            UUID source = connection.powerSource();
            if (!saved.canUseSource(owner, source)) return "access";
            var tile = input.tile();
            if (tile == null || tile.getWorld() != controller.getWorld()) return "offline";
            if (connection.paused()) return "paused";
            if (!WirelessPowerTransfer.supports(tile)) return "service";
            if (WirelessPowerSavedData.balance(source)
                .compareTo(BigInteger.valueOf(tile.getInputVoltage())) < 0) return "empty";
        }
        // An unloaded or shared hatch can disappear from the GUI group without leaving GT's energy input list.
        String problem = checkHatches(saved, owner, links, machine.mEnergyHatches);
        return problem.isEmpty() ? checkHatches(saved, owner, links, machine.getExoticEnergyHatches()) : problem;
    }

    private static String checkHatches(WirelessPowerSavedData saved, UUID owner, Set<UUID> links,
        List<? extends MTEHatch> hatches) {
        for (MTEHatch hatch : hatches) {
            if (hatch == null || !(hatch.getBaseMetaTileEntity() instanceof BaseMetaTileEntity tile)
                || tile.getMetaTileEntity() != hatch
                || !loaded(tile)) return "offline";
            var connection = saved.connectionAt(tile);
            if (connection == null) continue;
            if (!owner.equals(connection.owner)) return "denied";
            if (!links.contains(connection.id)) return "service";
        }
        return "";
    }

    public static String start(EntityPlayer player, WirelessPowerSavedData saved, BaseMetaTileEntity controller,
        List<ConnectionSnapshot> inputs) {
        if (!loaded(controller)) return "offline";
        String host = status(controller);
        if (!"loss".equals(host)) return "idle".equals(host) ? "run" : host;
        String block = blocked(player, saved, controller, inputs);
        if (!block.isEmpty()) return block;
        for (ConnectionSnapshot input : inputs) {
            var tile = input.connection()
                .loadedTile();
            if (tile == null || tile != input.tile()) return "offline";
            if (!(tile.getMetaTileEntity() instanceof WirelessHatchOwner hatch)) return "removed";
            var owners = hatch.wirelessFrequency$getControllers();
            if (owners.size() != 1 || !owners.contains(controller.getMetaTileEntity())) return "removed";
        }
        // Same as enabling with GT's soft mallet. The interrupted recipe has already been discarded by GT.
        GTMod.proxy.powerfailTracker.removePowerfailEvents(controller);
        controller.enableWorking();
        controller.markDirty();
        return "starting";
    }
}
