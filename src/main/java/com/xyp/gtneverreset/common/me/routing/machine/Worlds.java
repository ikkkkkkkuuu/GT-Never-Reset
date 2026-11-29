package com.xyp.gtneverreset.common.me.routing.machine;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

/** Tile entity lookups that leave unloaded chunks alone. */
public final class Worlds {

    private Worlds() {}

    public static boolean isLoaded(TileEntity tile) {
        return tile != null && !tile.isInvalid()
            && loadedTile(tile.getWorldObj(), tile.xCoord, tile.yCoord, tile.zCoord) == tile;
    }

    public static boolean isLoaded(World world, ChunkCoordinates at) {
        return world != null && at != null && world.blockExists(at.posX, at.posY, at.posZ);
    }

    public static TileEntity loadedTile(World world, int x, int y, int z) {
        if (world == null || !world.blockExists(x, y, z)) return null;
        TileEntity tile = world.getTileEntity(x, y, z);
        return tile == null || tile.isInvalid() ? null : tile;
    }

    public static TileEntity loadedTile(World world, ChunkCoordinates at) {
        return at == null ? null : loadedTile(world, at.posX, at.posY, at.posZ);
    }

    public static TileEntity neighbour(TileEntity from, ForgeDirection side) {
        if (from == null || side == null || side == ForgeDirection.UNKNOWN) return null;
        return loadedTile(
            from.getWorldObj(),
            from.xCoord + side.offsetX,
            from.yCoord + side.offsetY,
            from.zCoord + side.offsetZ);
    }
}
