package com.xyp.gtnrlib.client.fx.world;

import java.util.BitSet;
import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.World;
import net.minecraft.world.gen.structure.StructureBoundingBox;

import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

/** Hides blocks from terrain meshes while retaining their real state for effects, interaction and collision. */
@SideOnly(Side.CLIENT)
public final class FxBlockMask {

    private static final Map<Object, Mask> OWNERS = new IdentityHashMap<>();
    private static volatile Map<World, Long2ObjectOpenHashMap<BitSet>> active = Map.of();

    private FxBlockMask() {}

    /** Register on the client thread. Reusing the same key and coordinate arrays keeps an existing mask. */
    public static synchronized void show(Object key, World world, int[] xs, int[] ys, int[] zs) {
        if (!world.isRemote) return;
        if (xs.length != ys.length || xs.length != zs.length)
            throw new IllegalArgumentException("Mismatched coordinates");
        if (xs.length == 0) {
            remove(key);
            return;
        }
        Mask previous = OWNERS.get(key);
        if (previous != null && previous.world == world && previous.xs == xs && previous.ys == ys && previous.zs == zs)
            return;
        Mask mask = new Mask(world, xs, ys, zs);
        OWNERS.put(key, mask);
        publish();
        StructureBoundingBox bounds = new StructureBoundingBox(mask.bounds);
        if (previous != null) {
            if (previous.world == world && bounds.intersectsWith(previous.bounds)) bounds.expandTo(previous.bounds);
            else invalidate(previous.world, previous.bounds);
        }
        invalidate(world, bounds);
    }

    /** Release on the client thread when the effect stops or its world unloads. */
    public static synchronized void remove(Object key) {
        Mask previous = OWNERS.remove(key);
        if (previous == null) return;
        publish();
        invalidate(previous.world, previous.bounds);
    }

    /** Called by terrain builders, including worker threads. */
    public static Block terrainBlock(World world, int x, int y, int z, Block block) {
        var snapshot = active;
        if (snapshot.isEmpty() || block == Blocks.air) return block;
        var sections = snapshot.get(world);
        if (sections == null) return block;
        BitSet cells = sections.get(CoordinatePacker.pack(x >> 4, y >> 4, z >> 4));
        return cells != null && cells.get(cellIndex(x, y, z)) ? Blocks.air : block;
    }

    private static int cellIndex(int x, int y, int z) {
        return (y & 15) << 8 | (z & 15) << 4 | (x & 15);
    }

    // Share immutable section masks and copy only the sections covered by multiple owners.
    private static void publish() {
        Map<World, Long2ObjectOpenHashMap<BitSet>> next = new IdentityHashMap<>();
        for (Mask mask : OWNERS.values()) {
            var sections = next.computeIfAbsent(mask.world, ignored -> new Long2ObjectOpenHashMap<>());
            for (var entry : mask.sections.long2ObjectEntrySet()) {
                sections.merge(entry.getLongKey(), entry.getValue(), (a, b) -> {
                    BitSet union = (BitSet) a.clone();
                    union.or(b);
                    return union;
                });
            }
        }
        active = next;
    }

    private static void invalidate(World world, StructureBoundingBox bounds) {
        world.markBlockRangeForRenderUpdate(
            bounds.minX,
            bounds.minY,
            bounds.minZ,
            bounds.maxX,
            bounds.maxY,
            bounds.maxZ);
    }

    private static final class Mask {

        private final World world;
        private final int[] xs, ys, zs;
        private final StructureBoundingBox bounds = StructureBoundingBox.getNewBoundingBox();
        private final Long2ObjectOpenHashMap<BitSet> sections = new Long2ObjectOpenHashMap<>();

        private Mask(World world, int[] xs, int[] ys, int[] zs) {
            this.world = world;
            this.xs = xs;
            this.ys = ys;
            this.zs = zs;
            for (int i = 0; i < xs.length; i++) {
                int x = xs[i], y = ys[i], z = zs[i];
                bounds.minX = Math.min(bounds.minX, x);
                bounds.minY = Math.min(bounds.minY, y);
                bounds.minZ = Math.min(bounds.minZ, z);
                bounds.maxX = Math.max(bounds.maxX, x);
                bounds.maxY = Math.max(bounds.maxY, y);
                bounds.maxZ = Math.max(bounds.maxZ, z);
                sections.computeIfAbsent(CoordinatePacker.pack(x >> 4, y >> 4, z >> 4), ignored -> new BitSet(4096))
                    .set(cellIndex(x, y, z));
            }
        }
    }
}
