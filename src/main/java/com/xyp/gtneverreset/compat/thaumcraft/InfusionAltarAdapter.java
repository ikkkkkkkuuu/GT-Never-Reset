package com.xyp.gtneverreset.compat.thaumcraft;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.EmptyChunk;
import net.minecraft.world.chunk.IChunkProvider;

import thaumcraft.common.config.ConfigBlocks;
import thaumcraft.common.items.wands.WandManager;
import thaumcraft.common.tiles.TileInfusionMatrix;
import thaumcraft.common.tiles.TileInfusionPillar;
import thaumcraft.common.tiles.TilePedestal;

public final class InfusionAltarAdapter {

    public static final int MAX_PEDESTALS = 32;
    public static final List<Integer> CANDLE_COUNTS = List.of(0, 16, 32, 64);
    static final int PEDESTAL = 1, MATRIX = 2, LOWER_PILLAR = 3, UPPER_PILLAR = 4;
    private static final int ARCANE_STONE = 6, ARCANE_BRICKS = 7;
    private static final int PEDESTAL_RADIUS = 8, PEDESTAL_DEPTH = 10;
    private static final List<Point> CORNERS = List
        .of(new Point(-1, -1), new Point(1, -1), new Point(1, 1), new Point(-1, 1));
    private static final List<Point> CANDLES = candlePositions();

    private InfusionAltarAdapter() {}

    public static ItemStack matrix() {
        return new ItemStack(ConfigBlocks.blockStoneDevice, 1, MATRIX);
    }

    public static Class<? extends TileEntity> matrixType() {
        return TileInfusionMatrix.class;
    }

    public static List<Cell> layout(int pedestals, int candles) {
        if (pedestals < 0 || pedestals > MAX_PEDESTALS || pedestals % 2 != 0 || !CANDLE_COUNTS.contains(candles))
            throw new IllegalArgumentException("Unsupported infusion altar layout");
        List<Cell> cells = new ArrayList<>(10 + pedestals + 2 * candles);
        cells.add(new Cell(0, 0, 0, ConfigBlocks.blockStoneDevice, MATRIX));
        cells.add(new Cell(0, -2, 0, ConfigBlocks.blockStoneDevice, PEDESTAL));
        for (Point p : CORNERS) {
            cells.add(new Cell(p.x, -2, p.z, ConfigBlocks.blockCosmeticSolid, ARCANE_BRICKS));
            cells.add(new Cell(p.x, -1, p.z, ConfigBlocks.blockCosmeticSolid, ARCANE_STONE));
        }
        for (Point p : pedestalPositions(pedestals)) {
            cells.add(new Cell(p.x, -2, p.z, ConfigBlocks.blockStoneDevice, PEDESTAL));
        }
        for (int i = 0; i < candles; i++) {
            Point p = CANDLES.get(i);
            cells.add(new Cell(p.x, -2, p.z, ConfigBlocks.blockCosmeticSolid, ARCANE_BRICKS));
            cells.add(new Cell(p.x, -1, p.z, ConfigBlocks.blockCandle, 0));
        }
        return List.copyOf(cells);
    }

    private static List<Point> pedestalPositions(int count) {
        List<Point> points = new ArrayList<>(count);
        addRing(points, Math.min(count, 16), 3);
        if (count > 16) addRing(points, count - 16, 5);
        return points;
    }

    private static void addRing(List<Point> points, int count, int radius) {
        for (int i = 0; i < count / 2; i++) {
            double angle = 2 * StrictMath.PI * i / count;
            // Round half-block ties outwards, then reflect the actual grid point for exact symmetry.
            int x = (int) StrictMath.round((radius + 1e-7) * StrictMath.sin(angle));
            int z = (int) StrictMath.round(-(radius + 1e-7) * StrictMath.cos(angle));
            points.add(new Point(x, z));
            points.add(new Point(-x, -z));
        }
    }

    private static List<Point> candlePositions() {
        List<Point> points = new ArrayList<>(64);
        for (int radius = 6; radius <= 7; radius++) {
            for (int offset : new int[] { 2, 4, 1, 5 }) {
                for (Point signs : CORNERS) {
                    points.add(new Point(signs.x * radius, signs.z * offset));
                    points.add(new Point(signs.x * offset, signs.z * radius));
                }
            }
        }
        return List.copyOf(points);
    }

    public static boolean preActivation(World world, int x, int y, int z) {
        if (y < 2 || y >= 256) return false;
        for (Point corner : CORNERS) {
            if (!world.blockExists(x + corner.x, y, z + corner.z)) return false;
        }
        return tileAt(world, x, y - 2, z) instanceof TilePedestal
            && WandManager.fitInfusionAltar(world, x - 1, y - 2, z - 1);
    }

    public static boolean converted(World world, int x, int y, int z, Block expected, int expectedMeta) {
        if (expected != ConfigBlocks.blockCosmeticSolid
            || expectedMeta != ARCANE_STONE && expectedMeta != ARCANE_BRICKS) return false;
        int bottom = expectedMeta == ARCANE_STONE ? y - 1 : y;
        return matches(world, x, bottom, z, ConfigBlocks.blockStoneDevice, LOWER_PILLAR)
            && matches(world, x, bottom + 1, z, ConfigBlocks.blockStoneDevice, UPPER_PILLAR)
            && tileAt(world, x, bottom, z) instanceof TileInfusionPillar;
    }

    public static Match identify(TileEntity tile) {
        if (!(tile instanceof TileInfusionMatrix matrix) || matrix.isInvalid()) return null;
        World world = matrix.getWorldObj();
        int x = matrix.xCoord, y = matrix.yCoord, z = matrix.zCoord;
        if (world == null || !matches(world, x, y, z, ConfigBlocks.blockStoneDevice, MATRIX)
            || tileAt(world, x, y, z) != matrix
            || !matches(world, x, y - 2, z, ConfigBlocks.blockStoneDevice, PEDESTAL)
            || !(tileAt(world, x, y - 2, z) instanceof TilePedestal)) return null;
        boolean formed = !preActivation(world, x, y, z);
        if (formed) {
            for (Point p : CORNERS) {
                if (!converted(world, x + p.x, y - 2, z + p.z, ConfigBlocks.blockCosmeticSolid, ARCANE_BRICKS))
                    return null;
            }
            if (!matrix.validLocation()) return null;
        }
        Set<Point> pedestals = readPedestals(world, x, y, z);
        if (pedestals == null || pedestals.size() > MAX_PEDESTALS || pedestals.size() % 2 != 0) return null;
        List<Point> north = pedestalPositions(pedestals.size());
        // Every pair is invariant under 180 degrees. Prefer north when both quarter turns are equivalent.
        int direction = 0;
        if (!pedestals.containsAll(north)) {
            for (Point p : north) {
                if (!pedestals.contains(new Point(-p.z, p.x))) return null;
            }
            direction = 1;
        }
        int candles = 0;
        for (int i = 0; i < CANDLES.size(); i++) {
            Point p = CANDLES.get(i);
            int cx = x + p.x, cz = z + p.z;
            if (!world.blockExists(cx, y - 1, cz)) return null;
            if (world.getBlock(cx, y - 1, cz) != ConfigBlocks.blockCandle) continue;
            if (i != candles || world.getBlockMetadata(cx, y - 1, cz) != 0
                || !matches(world, cx, y - 2, cz, ConfigBlocks.blockCosmeticSolid, ARCANE_BRICKS)) return null;
            candles++;
        }
        return CANDLE_COUNTS.contains(candles) ? new Match(pedestals.size(), candles, formed, direction) : null;
    }

    private static Set<Point> readPedestals(World world, int x, int y, int z) {
        IChunkProvider chunks = world.getChunkProvider();
        Map<Point, Integer> highest = new HashMap<>();
        for (int cx = (x - PEDESTAL_RADIUS) >> 4; cx <= (x + PEDESTAL_RADIUS) >> 4; cx++) {
            for (int cz = (z - PEDESTAL_RADIUS) >> 4; cz <= (z + PEDESTAL_RADIUS) >> 4; cz++) {
                if (!chunks.chunkExists(cx, cz)) return null;
                Chunk chunk = chunks.provideChunk(cx, cz);
                if (chunk == null || chunk instanceof EmptyChunk || !chunk.isChunkLoaded) return null;
                for (Object entry : chunk.chunkTileEntityMap.values()) {
                    if (!(entry instanceof TilePedestal pedestal) || pedestal.isInvalid()) continue;
                    int dx = pedestal.xCoord - x, dy = pedestal.yCoord - y, dz = pedestal.zCoord - z;
                    if (dx == 0 && dz == 0 || dy >= 0
                        || dy < -PEDESTAL_DEPTH
                        || Math.abs(dx) > PEDESTAL_RADIUS
                        || Math.abs(dz) > PEDESTAL_RADIUS) continue;
                    highest.merge(new Point(dx, dz), dy, Math::max);
                }
            }
        }
        for (Map.Entry<Point, Integer> entry : highest.entrySet()) {
            Point p = entry.getKey();
            if (entry.getValue() != -2
                || !matches(world, x + p.x, y - 2, z + p.z, ConfigBlocks.blockStoneDevice, PEDESTAL)) return null;
        }
        return highest.keySet();
    }

    private static boolean matches(World world, int x, int y, int z, Block block, int meta) {
        return world.blockExists(x, y, z) && world.getBlock(x, y, z) == block
            && world.getBlockMetadata(x, y, z) == meta;
    }

    private static TileEntity tileAt(World world, int x, int y, int z) {
        if (!world.blockExists(x, y, z)) return null;
        Chunk chunk = world.getChunkFromChunkCoords(x >> 4, z >> 4);
        if (chunk == null || chunk instanceof EmptyChunk || !chunk.isChunkLoaded) return null;
        Object found = chunk.chunkTileEntityMap.get(new ChunkPosition(x & 15, y, z & 15));
        return found instanceof TileEntity tile && !tile.isInvalid() ? tile : null;
    }

    public record Cell(int x, int y, int z, Block block, int meta) {}

    public record Match(int pedestals, int candles, boolean formed, int direction) {}

    private record Point(int x, int z) {}
}
