package com.xyp.gtneverreset.compat.forestry;

import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.inventory.IInventory;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;

import forestry.api.multiblock.IAlvearyComponent;
import forestry.api.multiblock.IAlvearyController;
import forestry.api.multiblock.IMultiblockComponent;
import forestry.apiculture.blocks.BlockAlveary;
import forestry.apiculture.multiblock.TileAlvearyHygroregulator;
import forestry.apiculture.multiblock.TileAlvearySwarmer;
import forestry.core.access.IRestrictedAccess;
import forestry.core.multiblock.MultiblockLogic;
import forestry.core.utils.BlockUtil;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

public final class AlvearySafety {

    private final LongOpenHashSet parts = new LongOpenHashSet();

    public void watch(int x, int y, int z) {
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -1; dy <= 1; dy++) {
                for (int dz = -1; dz <= 1; dz++) parts.add(CoordinatePacker.pack(x + dx, y + dy, z + dz));
            }
        }
    }

    public void watchRecorded(long position, Block block) {
        // A repair may have placed only the roof of another array copy.
        if (block instanceof BlockAlveary) parts.add(position);
        else parts.add(
            CoordinatePacker.pack(
                CoordinatePacker.unpackX(position),
                CoordinatePacker.unpackY(position) - 1,
                CoordinatePacker.unpackZ(position)));
    }

    public boolean canWork(EntityPlayerMP player) {
        World world = player.worldObj;
        Set<IAlvearyController> checked = Collections.newSetFromMap(new IdentityHashMap<>());
        for (var iterator = parts.iterator(); iterator.hasNext();) {
            long position = iterator.nextLong();
            int x = CoordinatePacker.unpackX(position), y = CoordinatePacker.unpackY(position),
                z = CoordinatePacker.unpackZ(position);
            if (!world.blockExists(x, y, z) || !(world.getBlock(x, y, z) instanceof BlockAlveary)) continue;
            if (protectedPart(player, x, y, z, checked)) {
                // #tr gtneverreset.projector.build.alveary_busy
                // # Empty the alveary and its modules at %s, %s, %s and check your access.
                // # zh_CN 请清空 %s, %s, %s 的蜂箱组及其组件中的蜜蜂、物品和流体，并确认有操作权限。
                player
                    .addChatMessage(new ChatComponentTranslation("gtneverreset.projector.build.alveary_busy", x, y, z));
                return false;
            }
        }
        return true;
    }

    public static boolean protectsRemoval(EntityPlayerMP player, Block block, int x, int y, int z) {
        if (block instanceof BlockAlveary) return protectedPart(player, x, y, z, null);
        // Removing a roof slab disassembles the housing before the first component is touched.
        return player.worldObj.getBlock(x, y - 1, z) instanceof BlockAlveary && BlockUtil.isWoodSlabBlock(block)
            && protectedPart(player, x, y - 1, z, null);
    }

    private static boolean protectedPart(EntityPlayerMP player, int x, int y, int z, Set<IAlvearyController> checked) {
        if (!(player.worldObj.getTileEntity(x, y, z) instanceof IAlvearyComponent<?>part)) return true;
        var logic = part.getMultiblockLogic();
        if (logic instanceof MultiblockLogic<?>saved && saved.hasMultiblockSaveData()) return true;
        if (!logic.isConnected()) return occupied(part);
        IAlvearyController controller = logic.getController();
        if (checked != null && !checked.add(controller)) return false;
        if (controller instanceof IRestrictedAccess restricted && !restricted.getAccessHandler()
            .allowsRemoval(player)) return true;
        // getInternalInventory() hides the housing inventory when a roof slab has already come off.
        var bees = controller.getBeeInventory();
        if (bees.getQueen() != null || bees.getDrone() != null
            || bees instanceof IInventory inventory && filled(inventory)) return true;
        for (var component : controller.getComponents()) {
            if (occupied(component)) return true;
        }
        NBTTagCompound data = new NBTTagCompound();
        controller.getBeekeepingLogic()
            .writeToNBT(data);
        return data.getTagList("Offspring", Constants.NBT.TAG_COMPOUND)
            .tagCount() > 0;
    }

    private static boolean occupied(IMultiblockComponent part) {
        if (part instanceof IMultiblockComponent.HasInventory local && filled(local.getInternalInventory()))
            return true;
        if (part instanceof TileAlvearyHygroregulator regulator) {
            for (var tank : regulator.getTankInfo(ForgeDirection.UNKNOWN)) {
                if (tank.fluid != null && tank.fluid.amount > 0) return true;
            }
        }
        if (part instanceof TileAlvearySwarmer swarmer) {
            NBTTagCompound data = new NBTTagCompound();
            swarmer.writeToNBT(data);
            return data.getTagList("PendingSpawns", Constants.NBT.TAG_COMPOUND)
                .tagCount() > 0;
        }
        return false;
    }

    private static boolean filled(IInventory inventory) {
        for (int slot = 0; slot < inventory.getSizeInventory(); slot++) {
            if (inventory.getStackInSlot(slot) != null) return true;
        }
        return false;
    }
}
