package com.xyp.gtneverreset.compat.thaumcraft;

import static com.xyp.gtneverreset.compat.thaumcraft.InfusionAltarAdapter.LOWER_PILLAR;
import static com.xyp.gtneverreset.compat.thaumcraft.InfusionAltarAdapter.MATRIX;
import static com.xyp.gtneverreset.compat.thaumcraft.InfusionAltarAdapter.PEDESTAL;
import static com.xyp.gtneverreset.compat.thaumcraft.InfusionAltarAdapter.UPPER_PILLAR;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.World;

import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import thaumcraft.common.config.ConfigBlocks;
import thaumcraft.common.tiles.TileInfusionMatrix;
import thaumcraft.common.tiles.TilePedestal;

public final class InfusionAltarSafety {

    private final LongOpenHashSet matrices = new LongOpenHashSet();

    public void watch(int x, int y, int z) {
        matrices.add(CoordinatePacker.pack(x, y, z));
    }

    public void watchRecorded(long position, Block block, int meta) {
        if (block == ConfigBlocks.blockStoneDevice && meta == MATRIX) matrices.add(position);
    }

    public boolean canWork(EntityPlayerMP player) {
        World world = player.worldObj;
        for (var iterator = matrices.iterator(); iterator.hasNext();) {
            long position = iterator.nextLong();
            int x = CoordinatePacker.unpackX(position), y = CoordinatePacker.unpackY(position),
                z = CoordinatePacker.unpackZ(position);
            if (world.blockExists(x, y, z) && world.getTileEntity(x, y, z) instanceof TileInfusionMatrix matrix
                && matrix.crafting) {
                // #tr gtneverreset.projector.build.infusion_busy
                // # Wait for infusion at %s, %s, %s to finish before modifying the altar.
                // # zh_CN 请等 %s, %s, %s 的注魔完成后再改动祭坛。
                player.addChatMessage(
                    new ChatComponentTranslation("gtneverreset.projector.build.infusion_busy", x, y, z));
                return false;
            }
        }
        return true;
    }

    public static boolean protectsRemoval(World world, int x, int y, int z, Block block) {
        // A candle breaks automatically with its support, even if its own removal was denied.
        return world.getBlock(x, y + 1, z) == ConfigBlocks.blockCandle || protectedDevice(world, x, y, z, block);
    }

    public static boolean protectedDevice(World world, int x, int y, int z, Block block) {
        if (block != ConfigBlocks.blockStoneDevice) return false;
        return switch (world.getBlockMetadata(x, y, z)) {
            case PEDESTAL -> occupiedPedestal(world, x, y, z);
            // Breaking a crafting matrix causes an explosion. Either half of a pillar breaks its partner.
            case MATRIX -> world.getTileEntity(x, y, z) instanceof TileInfusionMatrix matrix && matrix.crafting;
            case LOWER_PILLAR, UPPER_PILLAR -> true;
            default -> false;
        };
    }

    public static boolean displacesOffering(World world, int x, int y, int z) {
        // A pedestal ejects its item on a neighbor update if the space above it is no longer air.
        return world.getBlock(x, y - 1, z) == ConfigBlocks.blockStoneDevice && occupiedPedestal(world, x, y - 1, z);
    }

    private static boolean occupiedPedestal(World world, int x, int y, int z) {
        return world.getTileEntity(x, y, z) instanceof TilePedestal pedestal && pedestal.getStackInSlot(0) != null;
    }
}
