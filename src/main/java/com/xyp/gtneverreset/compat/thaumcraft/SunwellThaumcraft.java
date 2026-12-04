package com.xyp.gtneverreset.compat.thaumcraft;

import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import thaumcraft.api.aspects.Aspect;
import thaumcraft.common.Thaumcraft;
import thaumcraft.common.items.wands.ItemWandCasting;
import thaumcraft.common.lib.network.PacketHandler;
import thaumcraft.common.lib.network.playerdata.PacketSyncWarp;
import thaumcraft.common.lib.research.PlayerKnowledge;

public final class SunwellThaumcraft {

    public static final int CHARGED = 1;
    public static final int NORMAL_CLEANSED = 2;
    public static final int PERMANENT_CLEANSED = 4;

    private static final int TICKS_PER_SECOND = 20;
    private static final int RAW_VIS_PER_TICK = 4 * 100 / TICKS_PER_SECOND;
    private static final int NORMAL_WARP_TICKS = 90 * TICKS_PER_SECOND;
    private static final int PERMANENT_WARP_TICKS = 270 * TICKS_PER_SECOND;
    private static final byte PERMANENT_WARP_PACKET = 0;
    private static final byte STICKY_WARP_PACKET = 1;
    private static final String SUNWELL_PROGRESS = "gtnrSunwell";
    private static final String VIS_PROGRESS = "vis";
    private static final String NORMAL_WARP_PROGRESS = "normalWarp";
    private static final String PERMANENT_WARP_PROGRESS = "permanentWarp";
    private static final List<Aspect> PRIMAL_ASPECTS = Aspect.getPrimalAspects();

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

    private static boolean chargeWands(InventoryPlayer inventory, int amount) {
        if (amount <= 0) return false;

        boolean charged = false;
        for (int slot = 0; slot < InventoryPlayer.getHotbarSize(); slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (stack == null || !(stack.getItem() instanceof ItemWandCasting wand)) continue;

            int capacity = wand.getMaxVis(stack);
            for (Aspect aspect : PRIMAL_ASPECTS) {
                int stored = wand.getVis(stack, aspect);
                if (stored >= capacity) continue;

                wand.addRealVis(stack, aspect, Math.min(amount, capacity - stored), true);
                charged = true;
            }
        }
        if (charged) inventory.markDirty();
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
