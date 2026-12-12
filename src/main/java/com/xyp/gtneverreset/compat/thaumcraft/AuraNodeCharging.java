package com.xyp.gtneverreset.compat.thaumcraft;

import java.util.Random;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.chunk.IChunkProvider;

import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.api.nodes.INode;
import thaumcraft.common.tiles.TileJarNode;
import thaumcraft.common.tiles.TileNode;

public final class AuraNodeCharging {

    public static final int HORIZONTAL_RADIUS = 7;
    public static final int VERTICAL_RADIUS = 3;
    public static final int SCAN_WIDTH = HORIZONTAL_RADIUS * 2 + 1;
    public static final int SCAN_HEIGHT = VERTICAL_RADIUS * 2 + 1;
    public static final int MIN_GAIN = 550;
    public static final int MAX_GAIN = MIN_GAIN * 2;
    public static final double PRIMAL_CHANCE = 0.685;
    private static final int MAX_ASPECT_AMOUNT = 2_147_483_000;
    private static final int MAX_ATTEMPTS = 20;
    private static final Aspect[] PRIMALS = { Aspect.AIR, Aspect.EARTH, Aspect.FIRE, Aspect.WATER, Aspect.ORDER,
        Aspect.ENTROPY };

    private AuraNodeCharging() {}

    public static int chanceNumerator(int tier) {
        return 120 * tier;
    }

    public static ScanResult chargeRandomNode(World world, int x, int y, int z, int tier) {
        IChunkProvider chunks = world.getChunkProvider();
        TileEntity selected = null;
        int candidates = 0;
        int minX = (x - HORIZONTAL_RADIUS) >> 4;
        int maxX = (x + HORIZONTAL_RADIUS) >> 4;
        int minZ = (z - HORIZONTAL_RADIUS) >> 4;
        int maxZ = (z + HORIZONTAL_RADIUS) >> 4;
        for (int cx = minX; cx <= maxX; cx++) {
            for (int cz = minZ; cz <= maxZ; cz++) {
                if (!chunks.chunkExists(cx, cz)) continue;
                for (Object entry : chunks.provideChunk(cx, cz).chunkTileEntityMap.values()) {
                    if (!(entry instanceof TileNode || entry instanceof TileJarNode)) continue;
                    TileEntity tile = (TileEntity) entry;
                    if (tile.isInvalid() || Math.abs(tile.xCoord - x) > HORIZONTAL_RADIUS
                        || Math.abs(tile.yCoord - y) > VERTICAL_RADIUS
                        || Math.abs(tile.zCoord - z) > HORIZONTAL_RADIUS) continue;
                    // Reservoir sampling gives every node equal odds, even across chunk boundaries.
                    if (world.rand.nextInt(++candidates) == 0) selected = tile;
                }
            }
        }
        if (!(selected instanceof INode node)) return new ScanResult(0, null);
        Charge charge = tryCharge(node.getAspects(), node.getAspectsBase(), tier, world.rand);
        if (charge != null) {
            selected.markDirty();
            world.markBlockForUpdate(selected.xCoord, selected.yCoord, selected.zCoord);
        }
        return new ScanResult(candidates, charge);
    }

    static Charge tryCharge(AspectList current, AspectList base, int tier, Random random) {
        long total = 0;
        for (int amount : current.aspects.values()) total += amount;
        if (random.nextDouble() * total >= chanceNumerator(tier)) return null;

        int gain = MIN_GAIN + random.nextInt(MAX_GAIN - MIN_GAIN + 1);
        Aspect[] allAspects = null;
        for (int attempt = 0; attempt < MAX_ATTEMPTS; attempt++) {
            Aspect[] pool = PRIMALS;
            if (random.nextDouble() >= PRIMAL_CHANCE) {
                if (allAspects == null) allAspects = Aspect.aspects.values()
                    .toArray(new Aspect[0]);
                pool = allAspects;
            }
            Aspect aspect = pool[random.nextInt(pool.length)];
            if (base.getAmount(aspect) > MAX_ASPECT_AMOUNT - gain
                || current.getAmount(aspect) > MAX_ASPECT_AMOUNT - gain) continue;
            // INode.setNodeVisBase takes a short. Both native aspect lists store full integers.
            base.add(aspect, gain);
            current.add(aspect, gain);
            return new Charge(aspect.getTag(), aspect.getName(), gain);
        }
        return null;
    }

    public record ScanResult(int nodeCount, Charge charge) {}

    public record Charge(String aspectTag, String aspect, int gain) {}
}
