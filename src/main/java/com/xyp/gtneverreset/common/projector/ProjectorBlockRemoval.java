package com.xyp.gtneverreset.common.projector;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.IFluidHandler;

import com.xyp.gtneverreset.common.machine.multiblock.QuantumComputer;
import com.xyp.gtneverreset.common.machine.multiblock.SingularityDataHub;

import gregtech.api.GregTechAPI;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;

public final class ProjectorBlockRemoval {

    private ProjectorBlockRemoval() {}

    static boolean canEdit(EntityPlayerMP player, int x, int y, int z, ItemStack tool) {
        return player.capabilities.allowEdit && player.worldObj.canMineBlock(player, x, y, z)
            && !((WorldServer) player.worldObj).func_73046_m()
                .isBlockProtected(player.worldObj, x, y, z, player)
            && player.canPlayerEdit(x, y, z, ForgeDirection.UP.ordinal(), tool);
    }

    public static boolean canClear(World world, int x, int y, int z) {
        return breakable(world, world.getBlock(x, y, z), x, y, z) && !protectedTile(world.getTileEntity(x, y, z));
    }

    static Result remove(EntityPlayerMP player, int x, int y, int z, boolean protectBlockEntity, ItemStack expectedDrop,
        Consumer<ItemStack> drops) {
        World world = player.worldObj;
        if (y < 0 || y >= world.getHeight()
            || !world.getChunkProvider()
                .chunkExists(x >> 4, z >> 4))
            return Result.FAILED;
        Block block = world.getBlock(x, y, z);
        if (block.isAir(world, x, y, z)) return Result.FAILED;
        if (!breakable(world, block, x, y, z) || protectBlockEntity && protectedTile(world.getTileEntity(x, y, z)))
            return Result.OCCUPIED;
        if (!canEdit(player, x, y, z, player.getCurrentEquippedItem())
            || ForgeHooks.onBlockBreakEvent(world, player.theItemInWorldManager.getGameType(), player, x, y, z)
                .isCanceled())
            return Result.DENIED;
        if (ProjectorFluids.fluidOf(block) != null) {
            // Clear the planned liquid without waking the neighboring liquid or awarding material.
            return world.setBlock(x, y, z, Blocks.air, 0, 2) ? Result.REMOVED : Result.FAILED;
        }

        int meta = world.getBlockMetadata(x, y, z);
        boolean creative = player.capabilities.isCreativeMode;
        var machine = !creative && block == GregTechAPI.sBlockMachines
            && world.getTileEntity(x, y, z) instanceof IGregTechTileEntity tile ? tile : null;
        var controller = machine == null ? null : machine.getMetaTileEntity();
        int machineId = machine == null ? -1 : machine.getMetaTileID();
        List<ItemStack> harvested = creative ? List.of()
            : expectedDrop != null && !block.hasTileEntity(meta) ? List.of(expectedDrop.copy())
                : block.getDrops(world, x, y, z, meta, 0);
        AxisAlignedBB area = AxisAlignedBB.getBoundingBox(x - 0.5, y - 0.5, z - 0.5, x + 1.5, y + 1.5, z + 1.5);
        Set<EntityItem> existing = new HashSet<>();
        for (Object entry : world.getEntitiesWithinAABB(EntityItem.class, area)) existing.add((EntityItem) entry);
        block.onBlockHarvested(world, x, y, z, meta, player);
        if (!block.removedByPlayer(world, player, x, y, z, false)) return Result.FAILED;
        // GT detaches the controller during removal. Add its recovery payload to the captured machine drop.
        if (controller instanceof QuantumComputer || controller instanceof SingularityDataHub) {
            for (ItemStack drop : harvested) {
                if (drop == null || drop.getItem() != Item.getItemFromBlock(block) || drop.getItemDamage() != machineId)
                    continue;
                NBTTagCompound tag = drop.hasTagCompound() ? drop.getTagCompound() : new NBTTagCompound();
                if (controller instanceof QuantumComputer computer) computer.writePickupStorage(tag);
                else if (controller instanceof SingularityDataHub vault) vault.writePickupStorage(tag);
                if (!tag.hasNoTags()) drop.setTagCompound(tag);
                break;
            }
        }
        block.onBlockDestroyedByPlayer(world, x, y, z, meta);
        for (ItemStack stack : harvested) if (stack != null && stack.stackSize > 0) drops.accept(stack);
        for (Object entry : world.getEntitiesWithinAABB(EntityItem.class, area)) {
            EntityItem entity = (EntityItem) entry;
            if (entity.isDead || existing.contains(entity)) continue;
            ItemStack stack = entity.getEntityItem();
            entity.setDead();
            if (stack != null && stack.stackSize > 0) drops.accept(stack);
        }
        return Result.REMOVED;
    }

    static boolean breakable(World world, Block block, int x, int y, int z) {
        return block.getBlockHardness(world, x, y, z) >= 0;
    }

    static boolean protectedTile(TileEntity tile) {
        return tile instanceof IInventory || tile instanceof IFluidHandler || tile instanceof IGregTechTileEntity;
    }

    enum Result {
        REMOVED,
        OCCUPIED,
        DENIED,
        FAILED
    }
}
