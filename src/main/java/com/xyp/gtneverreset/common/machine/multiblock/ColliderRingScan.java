package com.xyp.gtneverreset.common.machine.multiblock;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.gen.ChunkProviderServer;

import com.gtnewhorizon.gtnhlib.blockpos.BlockPos;
import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.xyp.gtneverreset.common.machine.multiblock.ThreeRingCollider.RingPiece;
import com.xyp.gtnrlib.world.IBlockStateListener;
import com.xyp.gtnrlib.world.WorldListener;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

/** Only the control room contains hatches. Cache the passive track one occupied chunk at a time. */
final class ColliderRingScan implements IBlockStateListener {

    private static final int CHECKS_PER_TICK = 8;
    private final ThreeRingCollider machine;
    private final WorldServer world;
    private final ExtendedFacing facing;
    private final int x, y, z;
    private final List<Section> sections = new ArrayList<>();
    private final Long2ObjectOpenHashMap<List<Section>> byChunk = new Long2ObjectOpenHashMap<>();
    private final ArrayDeque<Section> changes = new ArrayDeque<>();
    private final int[] ringEnds = new int[4];
    private int confirmed;
    private int audit;
    private int retry;
    private boolean missing;
    private Section loading;

    ColliderRingScan(ThreeRingCollider machine, IGregTechTileEntity tile, WorldServer world) {
        this.machine = machine;
        this.world = world;
        facing = machine.getExtendedFacing();
        x = tile.getXCoord();
        y = tile.getYCoord();
        z = tile.getZCoord();
        for (RingPiece piece : RingPiece.values()) {
            if (piece == RingPiece.ENTRY) continue;
            index(piece);
            ringEnds[piece.ordinal()] = sections.size();
        }
    }

    private void index(RingPiece piece) {
        var parts = new Long2ObjectOpenHashMap<Section>();
        int[] relative = new int[3], offset = new int[3];
        int a = 0, b = 0, c = 0;
        for (var element : machine.getStructureDefinition()
            .getStructureFor(piece.id)) {
            if (element.isNavigating()) {
                a = (element.resetA() ? 0 : a) + element.getStepA();
                b = (element.resetB() ? 0 : b) + element.getStepB();
                c = (element.resetC() ? 0 : c) + element.getStepC();
                continue;
            }
            relative[0] = a++ - piece.horizontal;
            relative[1] = b - piece.vertical;
            relative[2] = c - piece.depth;
            facing.getWorldOffset(relative, offset);
            int px = x + offset[0], py = y + offset[1], pz = z + offset[2];
            long key = CoordinatePacker.pack(px >> 4, 0, pz >> 4);
            Section part = parts.computeIfAbsent(key, Section::new);
            part.positions.add((py << 8) | ((pz & 15) << 4) | (px & 15));
            part.elements.add(element);
        }
        // An unfinished expansion stops at its first missing section, starting near the controller.
        var ordered = new ArrayList<>(parts.values());
        ordered.sort(Comparator.comparingInt(part -> Math.abs(part.x - x) + Math.abs(part.z - z)));
        for (Section part : ordered) {
            part.index = sections.size();
            sections.add(part);
            byChunk.computeIfAbsent(part.key, ignored -> new ArrayList<>(2))
                .add(part);
            WorldListener.INSTANCE.watchChunk(world, this, part.x >> 4, part.z >> 4);
        }
    }

    boolean matches(IGregTechTileEntity tile, ExtendedFacing direction) {
        return world == tile.getWorld() && facing == direction
            && x == tile.getXCoord()
            && y == tile.getYCoord()
            && z == tile.getZCoord();
    }

    void close() {
        WorldListener.INSTANCE.unwatchChunks(world, this);
    }

    @Override
    public void onBlockChanged(BlockPos pos) {
        if (pos.y != 0 && (pos.y < y - 6 || pos.y > y + 4)) return;
        long key = CoordinatePacker.pack(pos.x >> 4, 0, pos.z >> 4);
        if (pos.y == 0 && loading != null && loading.key == key) return;
        List<Section> affected = byChunk.get(key);
        if (affected == null) return;
        for (Section section : affected) {
            section.valid = false;
            section.waitForLoad = false;
            if (section.index == confirmed) retry = 0;
            if (section.index < confirmed && !section.queued) {
                section.queued = true;
                changes.addLast(section);
            }
        }
    }

    int rings() {
        int rings = 0;
        while (rings < 3 && confirmed >= ringEnds[rings + 1]) rings++;
        return rings;
    }

    boolean checkingFirstRing() {
        return !missing && confirmed < ringEnds[1];
    }

    boolean loaded(RingPiece piece) {
        for (int i = ringEnds[piece.ordinal() - 1]; i < ringEnds[piece.ordinal()]; i++) {
            if (!sections.get(i)
                .loaded(world.theChunkProviderServer)) return false;
        }
        return true;
    }

    void tick() {
        ChunkProviderServer provider = world.theChunkProviderServer;
        if (retry > 0) retry--;
        // A rotating loaded-only audit also catches edits that suppressed block notifications.
        if (confirmed > 0) {
            if (audit >= confirmed) audit = 0;
            Section part = sections.get(audit++);
            if (part.loaded(provider) && !part.queued) {
                part.queued = true;
                changes.addLast(part);
            }
        }
        for (int n = 0; n < CHECKS_PER_TICK; n++) {
            Section part = changes.pollFirst();
            if (part != null) {
                part.queued = false;
                if (part.index >= confirmed) continue;
            } else {
                if (confirmed == sections.size() || retry > 0) return;
                part = sections.get(confirmed);
            }
            boolean loaded = part.loaded(provider);
            // A repaired chunk may unload before its delayed retry. Verify the saved chunk once, then
            // wait for a real load/change event instead of repeatedly loading an unfinished expansion.
            if (!loaded && part.waitForLoad) return;
            loading = loaded ? null : part;
            try {
                part.valid = part.check(machine, world, provider, loaded);
            } finally {
                loading = null;
            }
            if (!part.valid) {
                part.waitForLoad = !loaded;
                confirmed = part.index;
                missing = true;
                retry = 40;
            } else if (part.index == confirmed) {
                while (confirmed < sections.size() && sections.get(confirmed).valid) confirmed++;
                missing = false;
            }
            // At most one disk access per tick, and never generate terrain for an unbuilt ring.
            if (!loaded) return;
        }
    }

    private static final class Section {

        final long key;
        final int x, z;
        final IntArrayList positions = new IntArrayList();
        final List<IStructureElement<ThreeRingCollider>> elements = new ArrayList<>();
        int index;
        boolean queued, valid, waitForLoad;

        Section(long key) {
            this.key = key;
            x = CoordinatePacker.unpackX(key) << 4;
            z = CoordinatePacker.unpackZ(key) << 4;
        }

        boolean loaded(ChunkProviderServer provider) {
            return provider.chunkExists(x >> 4, z >> 4);
        }

        boolean check(ThreeRingCollider machine, WorldServer world, ChunkProviderServer provider, boolean loaded) {
            int cx = x >> 4, cz = z >> 4;
            if (!loaded) {
                if (!(provider.currentChunkLoader instanceof AnvilChunkLoader loader)
                    || !loader.chunkExists(world, cx, cz)) return false;
                if (provider.loadChunk(cx, cz) == null) return false;
            }
            try {
                for (int i = 0; i < positions.size(); i++) {
                    int pos = positions.getInt(i);
                    int py = pos >> 8;
                    if (py < 0 || py >= world.getHeight()
                        || !elements.get(i)
                            .check(machine, world, x + (pos & 15), py, z + ((pos >> 4) & 15)))
                        return false;
                }
                return true;
            } finally {
                if (!loaded) provider.unloadChunksIfNotNearSpawn(cx, cz);
            }
        }
    }
}
