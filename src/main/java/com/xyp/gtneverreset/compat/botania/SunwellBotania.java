package com.xyp.gtneverreset.compat.botania;

import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.ToDoubleFunction;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;

import vazkii.botania.api.BotaniaAPI;
import vazkii.botania.api.mana.TileSignature;
import vazkii.botania.common.block.tile.mana.TilePool;

public final class SunwellBotania {

    private static final double MANA_PER_TICK = 24.0D;
    private static final int PARTICLE_CHANCE = 6;
    private static final Map<TilePool, Double> MANA_REMAINDERS = new WeakHashMap<>();

    private SunwellBotania() {}

    public static void apply(WorldServer world, ToDoubleFunction<TileEntity> strengthAt, int elapsedTicks) {
        // A pool's comparator update can change the network, so iterate over a snapshot.
        List<TileSignature> pools = List.copyOf(
            BotaniaAPI.internalHandler.getManaNetworkInstance()
                .getAllPoolsInWorld(world));
        for (TileSignature signature : pools) {
            if (!(signature.tile instanceof TilePool pool) || pool.isInvalid() || pool.getWorldObj() != world) continue;

            double strength = strengthAt.applyAsDouble(pool);
            if (!(strength > 0.0D) || !world.theChunkProviderServer.chunkExists(pool.xCoord >> 4, pool.zCoord >> 4)) {
                MANA_REMAINDERS.remove(pool);
                continue;
            }
            fillPool(world, pool, strength * MANA_PER_TICK * elapsedTicks);
        }
    }

    private static void fillPool(WorldServer world, TilePool pool, double mana) {
        int space = pool.getAvailableSpaceForMana();
        if (space <= 0) {
            MANA_REMAINDERS.remove(pool);
            return;
        }

        double total = mana + MANA_REMAINDERS.getOrDefault(pool, 0.0D);
        int wholeMana = (int) total;
        int added = Math.min(wholeMana, space);
        double remainder = total - wholeMana;
        if (added == space || remainder == 0.0D) {
            MANA_REMAINDERS.remove(pool);
        } else {
            MANA_REMAINDERS.put(pool, remainder);
        }
        if (added == 0) return;

        pool.recieveMana(added);
        world.markTileEntityChunkModified(pool.xCoord, pool.yCoord, pool.zCoord, pool);
        if (!world.playerEntities.isEmpty() && world.rand.nextInt(PARTICLE_CHANCE) == 0) {
            double x = pool.xCoord + 0.3D + world.rand.nextDouble() * 0.4D;
            double z = pool.zCoord + 0.3D + world.rand.nextDouble() * 0.4D;
            // With a count of zero, the particle packet carries the dust's RGB values.
            world.func_147487_a("reddust", x, pool.yCoord + 0.7D, z, 0, 1.0D, 0.72D, 0.2D, 1.0D);
        }
    }
}
