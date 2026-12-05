package com.xyp.gtneverreset.compat.thaumcraft;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.ToDoubleFunction;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;

import thaumcraft.api.aspects.Aspect;
import thaumcraft.common.Thaumcraft;
import thaumcraft.common.items.wands.ItemWandCasting;
import thaumcraft.common.lib.network.PacketHandler;
import thaumcraft.common.lib.network.playerdata.PacketSyncWarp;
import thaumcraft.common.lib.research.PlayerKnowledge;
import thaumcraft.common.tiles.TileArcaneWorkbench;

public final class SunwellThaumcraft {

    public static final int CHARGED = 1;
    public static final int NORMAL_CLEANSED = 2;
    public static final int PERMANENT_CLEANSED = 4;

    private static final int TICKS_PER_SECOND = 20;
    private static final int RAW_VIS_PER_TICK = 4 * 100 / TICKS_PER_SECOND;
    private static final int WAND_SLOT = 10;
    private static final int NORMAL_WARP_TICKS = 90 * TICKS_PER_SECOND;
    private static final int PERMANENT_WARP_TICKS = 270 * TICKS_PER_SECOND;
    private static final byte PERMANENT_WARP_PACKET = 0;
    private static final byte STICKY_WARP_PACKET = 1;
    private static final String SUNWELL_PROGRESS = "gtnrSunwell";
    private static final String VIS_PROGRESS = "vis";
    private static final String NORMAL_WARP_PROGRESS = "normalWarp";
    private static final String PERMANENT_WARP_PROGRESS = "permanentWarp";
    private static final List<Aspect> PRIMAL_ASPECTS = Aspect.getPrimalAspects();
    // Weak keys avoid keeping unloaded worlds or workbenches alive. Values only store fractional raw Vis.
    private static final Map<WorldServer, Map<TileArcaneWorkbench, Double>> WORKBENCHES = new WeakHashMap<>();

    private SunwellThaumcraft() {}

    public static int apply(EntityPlayerMP player, double strength, int elapsedTicks) {
        if (!(strength > 0.0D) || elapsedTicks <= 0) return 0;

        double effectiveTicks = Math.min(1.0D, strength) * elapsedTicks;
        NBTTagCompound entityData = player.getEntityData();
        NBTTagCompound persisted = entityData.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        NBTTagCompound progress = persisted.getCompoundTag(SUNWELL_PROGRESS);
        double vis = progress.getDouble(VIS_PROGRESS) + effectiveTicks * RAW_VIS_PER_TICK;
        double wholeVis = Math.floor(vis);
        storeProgress(progress, VIS_PROGRESS, vis - wholeVis);
        int result = chargeWands(player.inventory, (int) wholeVis) ? CHARGED : 0;
        result |= cleanseWarp(player, progress, effectiveTicks);

        if (progress.hasNoTags()) {
            persisted.removeTag(SUNWELL_PROGRESS);
        } else {
            persisted.setTag(SUNWELL_PROGRESS, progress);
            entityData.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
        }
        return result;
    }

    public static void trackWorkbench(WorldServer world, TileArcaneWorkbench workbench) {
        WORKBENCHES.computeIfAbsent(world, ignored -> new WeakHashMap<>())
            .putIfAbsent(workbench, 0.0D);
    }

    public static void applyWorkbenches(WorldServer world, ToDoubleFunction<TileEntity> strengthAt, int elapsedTicks) {
        Map<TileArcaneWorkbench, Double> workbenches = WORKBENCHES.get(world);
        if (workbenches == null || elapsedTicks <= 0) return;

        for (var entry : workbenches.entrySet()) {
            TileArcaneWorkbench workbench = entry.getKey();
            if (workbench == null || workbench.isInvalid()) continue;
            ItemStack stack = workbench.getStackInSlot(WAND_SLOT);
            if (stack == null || !workbench.isItemValidForSlot(WAND_SLOT, stack)) {
                if (entry.getValue() != 0.0D) entry.setValue(0.0D);
                continue;
            }

            double strength = strengthAt.applyAsDouble(workbench);
            if (!(strength > 0.0D) || !isLoadedWorkbench(world, workbench)) continue;

            double vis = entry.getValue() + Math.min(1.0D, strength) * elapsedTicks * RAW_VIS_PER_TICK;
            double wholeVis = Math.floor(vis);
            boolean charged = wholeVis > 0.0D && chargeWand(stack, (int) wholeVis);
            double remainder = wholeVis == 0.0D || charged ? vis - wholeVis : 0.0D;
            if (entry.getValue() != remainder) entry.setValue(remainder);
            if (charged) workbench.setInventorySlotContents(WAND_SLOT, stack);
        }
    }

    private static boolean isLoadedWorkbench(WorldServer world, TileArcaneWorkbench workbench) {
        int x = workbench.xCoord;
        int z = workbench.zCoord;
        return world.theChunkProviderServer.chunkExists(x >> 4, z >> 4)
            && world.getTileEntity(x, workbench.yCoord, z) == workbench;
    }

    private static boolean chargeWands(InventoryPlayer inventory, int amount) {
        if (amount <= 0) return false;

        boolean charged = false;
        for (int slot = 0; slot < InventoryPlayer.getHotbarSize(); slot++) {
            charged |= chargeWand(inventory.getStackInSlot(slot), amount);
        }
        if (charged) inventory.markDirty();
        return charged;
    }

    private static boolean chargeWand(ItemStack stack, int amount) {
        if (stack == null || !(stack.getItem() instanceof ItemWandCasting wand)) return false;

        boolean charged = false;
        int capacity = wand.getMaxVis(stack);
        for (Aspect aspect : PRIMAL_ASPECTS) {
            int stored = wand.getVis(stack, aspect);
            if (stored >= capacity) continue;

            int offered = Math.min(amount, capacity - stored);
            charged |= wand.addRealVis(stack, aspect, offered, true) < offered;
        }
        return charged;
    }

    private static int cleanseWarp(EntityPlayerMP player, NBTTagCompound progress, double effectiveTicks) {
        PlayerKnowledge knowledge = Thaumcraft.proxy.getPlayerKnowledge();
        String name = player.getCommandSenderName();
        int normalWarp = knowledge.getWarpSticky(name);
        int permanentWarp = knowledge.getWarpPerm(name);
        int normalRemoved = pointsToCleanse(
            progress,
            NORMAL_WARP_PROGRESS,
            effectiveTicks,
            NORMAL_WARP_TICKS,
            normalWarp);
        int permanentRemoved = pointsToCleanse(
            progress,
            PERMANENT_WARP_PROGRESS,
            effectiveTicks,
            PERMANENT_WARP_TICKS,
            permanentWarp);

        int result = 0;
        if (normalRemoved > 0) {
            knowledge.setWarpSticky(name, normalWarp - normalRemoved);
            PacketHandler.INSTANCE.sendTo(new PacketSyncWarp(player, STICKY_WARP_PACKET), player);
            result |= NORMAL_CLEANSED;
        }
        if (permanentRemoved > 0) {
            knowledge.setWarpPerm(name, permanentWarp - permanentRemoved);
            PacketHandler.INSTANCE.sendTo(new PacketSyncWarp(player, PERMANENT_WARP_PACKET), player);
            result |= PERMANENT_CLEANSED;
        }
        if (result != 0) {
            // Cleansing cannot restore Warp event pressure that has already decayed.
            knowledge.setWarpCounter(name, Math.min(knowledge.getWarpCounter(name), knowledge.getWarpTotal(name)));
        }
        return result;
    }

    private static int pointsToCleanse(NBTTagCompound progress, String key, double effectiveTicks, int ticksPerPoint,
        int warp) {
        double elapsed = progress.getDouble(key) + effectiveTicks;
        int removed = Math.min(warp, (int) (elapsed / ticksPerPoint));
        storeProgress(progress, key, removed < warp ? elapsed - (double) removed * ticksPerPoint : 0.0D);
        return removed;
    }

    private static void storeProgress(NBTTagCompound progress, String key, double elapsed) {
        if (elapsed > 0.0D) progress.setDouble(key, elapsed);
        else progress.removeTag(key);
    }
}
