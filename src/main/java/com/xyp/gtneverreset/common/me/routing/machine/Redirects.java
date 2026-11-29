package com.xyp.gtneverreset.common.me.routing.machine;

import java.lang.reflect.Method;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtnrlib.mod.ModList;

/** Optional inventory and fluid relays between a pattern provider and its actual destination. */
final class Redirects {

    private static final int MAX_HOPS = 8;
    private static final Method TRANSVECTOR_TARGET = ModList.ThaumicTinkerer.isModLoaded()
        ? method("thaumic.tinkerer.common.block.tile.transvector.TileTransvectorInterface", "getTile")
        : null;
    private static final Method RELAY_FACING = ModList.StevesFactoryManager.isModLoaded()
        ? method("vswe.stevesfactory.blocks.TileEntityRelay", "getFacing")
        : null;

    private Redirects() {}

    static TileEntity follow(TileEntity tile) {
        if (!isRelay(tile)) return tile;
        Set<TileEntity> visited = Collections.newSetFromMap(new IdentityHashMap<>());
        while (isRelay(tile)) {
            if (visited.size() == MAX_HOPS || !visited.add(tile)) return null;
            tile = target(tile);
            if (!Worlds.isLoaded(tile)) return null;
        }
        return tile;
    }

    private static boolean isRelay(TileEntity tile) {
        return isInstance(TRANSVECTOR_TARGET, tile) || isInstance(RELAY_FACING, tile);
    }

    private static TileEntity target(TileEntity tile) {
        try {
            // The GTNH Transvector API guards its target with World.blockExists before getting the tile.
            if (isInstance(TRANSVECTOR_TARGET, tile)) return (TileEntity) TRANSVECTOR_TARGET.invoke(tile);
            Object facing = RELAY_FACING.invoke(tile);
            ForgeDirection side = facing instanceof ForgeDirection direction ? direction
                : ForgeDirection.getOrientation(((Number) facing).intValue());
            return Worlds.neighbour(tile, side);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError ignored) {
            return null;
        }
    }

    private static boolean isInstance(Method method, TileEntity tile) {
        return method != null && method.getDeclaringClass()
            .isInstance(tile);
    }

    private static Method method(String className, String name) {
        try {
            return Class.forName(className, false, Redirects.class.getClassLoader())
                .getMethod(name);
        } catch (ReflectiveOperationException | LinkageError ignored) {
            return null;
        }
    }
}
