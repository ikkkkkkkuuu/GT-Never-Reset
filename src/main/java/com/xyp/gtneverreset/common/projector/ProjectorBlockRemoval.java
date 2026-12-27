package com.xyp.gtneverreset.common.projector;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;

import net.minecraft.block.Block;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityBeacon;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.ForgeEventFactory;
import net.minecraftforge.event.world.BlockEvent;

import com.xyp.gtneverreset.common.machine.multiblock.QuantumComputer;
import com.xyp.gtneverreset.common.machine.multiblock.SingularityDataHub;
import com.xyp.gtneverreset.compat.forestry.AlvearySafety;
import com.xyp.gtneverreset.compat.thaumcraft.InfusionAltarSafety;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.Mods;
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
        TileEntity tile = world.getTileEntity(x, y, z);
        if (tile != null) return !protectedTile(tile);
        Block block = world.getBlock(x, y, z);
        return breakable(world, block, x, y, z) && !protectedBlock(world, block, x, y, z);
    }

    private static boolean protectedBlock(World world, Block block, int x, int y, int z) {
        return ModList.Thaumcraft.isModLoaded() && InfusionAltarSafety.protectsRemoval(world, x, y, z, block);
    }

    public static boolean converted(World world, int x, int y, int z, int machine, Block expected, Block actual,
        boolean dismantle) {
        if (expected == Blocks.beacon && Mods.EtFuturumRequiem.isModLoaded()
            && actual == GameRegistry.findBlock(Mods.EtFuturumRequiem.ID, "beacon"))
            return world.getTileEntity(x, y, z) instanceof TileEntityBeacon;
        return machine >= ProjectorControllers.EXTERNAL
            && ProjectorControllers.installed(machine, world, x, y, z, expected, actual, dismantle);
    }

    static boolean mayModify(EntityPlayerMP player, int x, int y, int z, ItemStack tool) {
        if (!canEdit(player, x, y, z, tool)) return false;
        World world = player.worldObj;
        Block before = world.getBlock(x, y, z);
        TileEntity entity = world.getTileEntity(x, y, z);
        int meta = world.getBlockMetadata(x, y, z);
        if (!breakable(world, before, x, y, z) || entity != null && !player.capabilities.isCreativeMode
            && before.getPlayerRelativeBlockHardness(player, world, x, y, z) < 0) return false;
        if (player.theItemInWorldManager.getGameType()
            .isAdventure() && !player.isCurrentToolAdventureModeExempt(x, y, z)) return false;
        // Post the event without Forge's speculative air packet. This is also a permission probe for turns.
        if (MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(x, y, z, world, before, meta, player)))
            return false;
        return world.getBlock(x, y, z) == before && world.getBlockMetadata(x, y, z) == meta
            && world.getTileEntity(x, y, z) == entity;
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
        if (!mayModify(player, x, y, z, player.getCurrentEquippedItem())) return Result.DENIED;
        // A break listener can change an inventory or start an infusion without replacing the tile.
        if (protectedBlock(world, block, x, y, z)) return Result.OCCUPIED;
        if (ModList.Forestry.isModLoaded() && AlvearySafety.protectsRemoval(player, block, x, y, z))
            return Result.OCCUPIED;
        if (ProjectorFluids.fluidOf(block) != null) {
            if (world.getBlock(x, y, z) != block) return Result.FAILED;
            if (world.getTileEntity(x, y, z) != null && !ProjectorFluids.vatDisplay(block, world, x, y, z))
                return Result.OCCUPIED;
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
        float chance = 1F;
        if (!creative && protectBlockEntity) {
            ArrayList<ItemStack> dropsForEvent = new ArrayList<>(harvested);
            chance = ForgeEventFactory
                .fireBlockHarvesting(dropsForEvent, world, block, x, y, z, meta, 0, 1F, false, player);
            harvested = dropsForEvent;
        }
        for (ItemStack stack : harvested) {
            if (stack != null && stack.stackSize > 0 && (chance >= 1F || world.rand.nextFloat() < chance))
                drops.accept(stack);
        }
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
        if (tile == null) return false;
        // Railcraft's temporary trail marker is air, but has a tile for its timestamp and colour.
        if (!tile.getClass()
            .getName()
            .equals("mods.railcraft.common.blocks.hidden.TileHidden")) return true;
        World world = tile.getWorldObj();
        if (world == null || tile.isInvalid()) return true;
        Block marker = GameRegistry.findBlock("Railcraft", "residual.heat");
        return marker == null || world.getBlock(tile.xCoord, tile.yCoord, tile.zCoord) != marker
            || !marker.isAir(world, tile.xCoord, tile.yCoord, tile.zCoord);
    }

    enum Result {
        REMOVED,
        OCCUPIED,
        DENIED,
        FAILED
    }
}
