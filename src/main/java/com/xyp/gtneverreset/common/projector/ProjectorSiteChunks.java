package com.xyp.gtneverreset.common.projector;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.List;

import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.ForgeChunkManager.Ticket;
import net.minecraftforge.common.chunkio.ChunkIOExecutor;

import com.xyp.gtneverreset.GTNeverReset;

import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap;

final class ProjectorSiteChunks {

    private static final int LOADS_PER_TICK = 4;
    private static final int MAX_PENDING = 16;
    private static final int TIMEOUT_TICKS = 200;

    private final WorldServer world;
    private final int firstX, firstZ, width;
    private final BitSet needed = new BitSet();
    private final Int2ObjectOpenHashMap<Runnable> loading = new Int2ObjectOpenHashMap<>();
    private final long timeout;
    private final List<Ticket> tickets = new ArrayList<>();
    private int cursor;
    private long loadTick = Long.MIN_VALUE;
    private int started;
    private boolean ticketsUnavailable;

    ProjectorSiteChunks(WorldServer world, ProjectorBuildSite site) {
        this.world = world;
        int[] bounds = site.bounds();
        firstX = bounds[0] >> 4;
        firstZ = bounds[2] >> 4;
        width = (bounds[3] >> 4) - firstX + 1;
        // An array can leave wide lanes of empty terrain between machines. Never generate those chunks.
        int[] copy = new int[6];
        for (int i = 0; i < site.copies(); i++) {
            site.copyBounds(i, copy);
            for (int z = copy[2] >> 4; z <= (copy[5] >> 4); z++) {
                int row = (z - firstZ) * width;
                needed.set(row + (copy[0] >> 4) - firstX, row + (copy[3] >> 4) - firstX + 1);
            }
        }
        timeout = world.getTotalWorldTime() + TIMEOUT_TICKS
            + (needed.cardinality() + LOADS_PER_TICK - 1) / LOADS_PER_TICK;
    }

    boolean step(long deadline) {
        long now = world.getTotalWorldTime();
        if (now >= timeout) {
            cancelPending();
            return true;
        }
        if (loadTick != now) {
            loadTick = now;
            started = 0;
        }
        while (started < LOADS_PER_TICK && loading.size() < MAX_PENDING && System.nanoTime() < deadline) {
            int index = needed.nextSetBit(cursor);
            if (index < 0) return loading.isEmpty();
            cursor = index + 1;
            int chunkX = firstX + index % width;
            int chunkZ = firstZ + index / width;
            if (world.theChunkProviderServer.chunkExists(chunkX, chunkZ)) continue;
            Ticket ticket = ticket();
            if (ticket == null) continue;
            ForgeChunkManager.forceChunk(ticket, new ChunkCoordIntPair(chunkX, chunkZ));
            started++;
            Runnable callback = () -> loading.remove(index);
            loading.put(index, callback);
            world.theChunkProviderServer.loadChunk(chunkX, chunkZ, callback);
        }
        return false;
    }

    private void cancelPending() {
        for (var entry : loading.int2ObjectEntrySet()) {
            int index = entry.getIntKey();
            try {
                ChunkIOExecutor
                    .dropQueuedChunkLoad(world, firstX + index % width, firstZ + index / width, entry.getValue());
            } catch (RuntimeException e) {
                GTNeverReset.LOG.debug("Projector chunk request already completed", e);
            }
        }
        loading.clear();
    }

    void close() {
        cancelPending();
        for (Ticket ticket : tickets) {
            try {
                ForgeChunkManager.releaseTicket(ticket);
            } catch (RuntimeException e) {
                GTNeverReset.LOG
                    .warn("Unable to release projector ticket in dimension {}", world.provider.dimensionId, e);
            }
        }
        tickets.clear();
    }

    private Ticket ticket() {
        if (!tickets.isEmpty()) {
            Ticket current = tickets.get(tickets.size() - 1);
            if (current.getChunkList()
                .size() < current.getChunkListDepth()) return current;
        }
        if (ticketsUnavailable) return null;
        Ticket ticket = ForgeChunkManager.requestTicket(GTNeverReset.INSTANCE, world, ForgeChunkManager.Type.NORMAL);
        if (ticket == null) ticketsUnavailable = true;
        else tickets.add(ticket);
        return ticket;
    }
}
