package com.xyp.gtneverreset.common.projector;

import java.util.ArrayDeque;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.play.server.S21PacketChunkData;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.world.ChunkEvent;
import net.minecraftforge.event.world.WorldEvent;

import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;
import com.xyp.gtneverreset.config.ProjectorConfig;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import it.unimi.dsi.fastutil.longs.Long2ByteLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

public final class ProjectorLighting {

    public static final Lifecycle EVENTS = new Lifecycle();
    private static final int SAMPLE_SIZE = 2048, BACKLOG = 32768;
    private static final byte BLOCK = 1, SKY = 2;
    private static final Map<WorldServer, ProjectorLighting> QUEUED = new IdentityHashMap<>();
    private static final ArrayDeque<ProjectorLighting> TURN = new ArrayDeque<>();
    private static volatile Thread owner;
    private static ProjectorLighting writing;
    private static ProjectorLighting applying;

    private final WorldServer world;
    private final Long2ByteLinkedOpenHashMap requests = new Long2ByteLinkedOpenHashMap();
    private final Long2IntLinkedOpenHashMap sections = new Long2IntLinkedOpenHashMap();
    private final LongOpenHashSet affected = new LongOpenHashSet();
    private Sample sample;
    private CompletableFuture<int[]> ranked;
    private int cursor;

    private ProjectorLighting(WorldServer world) {
        this.world = world;
    }

    static void begin(WorldServer world) {
        if (!ProjectorConfig.asyncLighting) return;
        writing = QUEUED.computeIfAbsent(world, key -> {
            ProjectorLighting queue = new ProjectorLighting(key);
            TURN.addLast(queue);
            return queue;
        });
        owner = Thread.currentThread();
    }

    static void end() {
        owner = null;
        writing = null;
    }

    public static boolean defer(World world, EnumSkyBlock layer, int x, int y, int z) {
        if (owner == null || owner != Thread.currentThread()
            || writing == null
            || writing.world != world
            || y < 0
            || y > 255) return false;
        var pending = writing.requests;
        if (pending.size() >= BACKLOG) return false;
        long position = CoordinatePacker.pack(x, y, z);
        writing.affected.add(ChunkCoordIntPair.chunkXZ2Int(x >> 4, z >> 4));
        pending.put(position, (byte) (pending.get(position) | (layer == EnumSkyBlock.Sky ? SKY : BLOCK)));
        return true;
    }

    static boolean hasWork() {
        return !TURN.isEmpty();
    }

    public static void changed(World world, int x, int y, int z) {
        ProjectorLighting queue = applying;
        if (queue == null || queue.world != world || y < 0 || y > 255 || Thread.currentThread() != owner) return;
        long chunk = ChunkCoordIntPair.chunkXZ2Int(x >> 4, z >> 4);
        queue.sections.put(chunk, queue.sections.get(chunk) | (1 << (y >> 4)));
    }

    static boolean waiting(WorldServer world) {
        ProjectorLighting queue = QUEUED.get(world);
        return queue != null && (queue.sample != null || !queue.requests.isEmpty() || !queue.sections.isEmpty());
    }

    static void tick(long deadline) {
        int left = TURN.size();
        while (left > 0 && System.nanoTime() < deadline) {
            ProjectorLighting queue = TURN.removeFirst();
            long now = System.nanoTime();
            try {
                queue.advance(now + (deadline - now) / left, false);
            } finally {
                if (waiting(queue.world)) TURN.addLast(queue);
                else QUEUED.remove(queue.world);
            }
            left--;
        }
    }

    static void flush() {
        end();
        for (ProjectorLighting queue : TURN) {
            while (waiting(queue.world)) queue.advance(Long.MAX_VALUE, true);
        }
        QUEUED.clear();
        TURN.clear();
    }

    private void advance(long deadline, boolean closing) {
        if (sample == null && !requests.isEmpty()) {
            sample = new Sample(Math.min(SAMPLE_SIZE, requests.size()));
            cursor = 0;
        }
        if (sample != null) {
            while (ranked == null && sample.size < sample.positions.length && !requests.isEmpty()) {
                long key = requests.firstLongKey();
                byte flags = requests.removeFirstByte();
                int x = CoordinatePacker.unpackX(key), y = CoordinatePacker.unpackY(key),
                    z = CoordinatePacker.unpackZ(key);
                if (world.theChunkProviderServer.chunkExists(x >> 4, z >> 4)) {
                    int i = sample.size++;
                    sample.positions[i] = key;
                    sample.flags[i] = flags;
                    if (!closing) read(sample, i, x, y, z);
                }
                if (System.nanoTime() >= deadline) return;
            }
            if (ranked == null) {
                Sample frozen = sample;
                ranked = frozen.size < 128 || closing ? CompletableFuture.completedFuture(frozen.rank())
                    : CompletableFuture.supplyAsync(frozen::rank);
            }
            if (!closing && !ranked.isDone()) return;
            int[] order = ranked.join();
            applying = this;
            owner = Thread.currentThread();
            try {
                while (cursor < order.length) {
                    int i = order[cursor++];
                    replay(sample.positions[i], sample.flags[i]);
                    if (System.nanoTime() >= deadline) return;
                }
            } finally {
                owner = null;
                applying = null;
            }
            sample = null;
            ranked = null;
        }
        while (!sections.isEmpty() && System.nanoTime() < deadline) {
            long chunk = sections.firstLongKey();
            int mask = sections.removeFirstInt();
            int x = (int) chunk, z = (int) (chunk >>> 32);
            if (closing || !world.theChunkProviderServer.chunkExists(x, z)) continue;
            if (ProjectorPlacementUpdates.hasHeldBlocksInChunk(world, x, z)) {
                sections.put(chunk, mask);
                break;
            }
            S21PacketChunkData packet = null;
            for (Object object : world.playerEntities) {
                if (!(object instanceof EntityPlayerMP viewer) || !world.getPlayerManager()
                    .isPlayerWatchingChunk(viewer, x, z)) continue;
                if (packet == null) packet = new S21PacketChunkData(world.getChunkFromChunkCoords(x, z), false, mask);
                viewer.playerNetServerHandler.sendPacket(packet);
            }
        }
    }

    private void read(Sample batch, int i, int x, int y, int z) {
        Block block = world.getBlock(x, y, z);
        int source = block.getLightValue(world, x, y, z);
        int obstruction = block.getLightOpacity(world, x, y, z);
        batch.emission[i] = (byte) Math.min(15, Math.max(0, source));
        batch.opacity[i] = (byte) (source > 0 && obstruction > 14 ? 1 : Math.max(1, Math.min(15, obstruction)));
        batch.sky[i] = (batch.flags[i] & SKY) != 0 && world.canBlockSeeTheSky(x, y, z);
        batch.current[i] = lightAt(x, y, z);
        if (batch.opacity[i] == 15) return;
        for (ForgeDirection face : ForgeDirection.VALID_DIRECTIONS) {
            int bx = x + face.offsetX, by = y + face.offsetY, bz = z + face.offsetZ;
            if (!ProjectorBuildSite.loaded(world, bx, by, bz)) continue;
            batch.edges[i] |= (long) lightAt(bx, by, bz) << (face.ordinal() * 8);
        }
    }

    private int lightAt(int x, int y, int z) {
        return world.getSavedLightValue(EnumSkyBlock.Block, x, y, z)
            | world.getSavedLightValue(EnumSkyBlock.Sky, x, y, z) << 4;
    }

    private void replay(long key, byte flags) {
        int x = CoordinatePacker.unpackX(key), y = CoordinatePacker.unpackY(key), z = CoordinatePacker.unpackZ(key);
        if (!world.theChunkProviderServer.chunkExists(x >> 4, z >> 4)) return;
        // A neighbour (or another player) may have changed since sampling. Only Minecraft commits light values.
        if ((flags & BLOCK) != 0) world.updateLightByType(EnumSkyBlock.Block, x, y, z);
        if ((flags & SKY) != 0) world.updateLightByType(EnumSkyBlock.Sky, x, y, z);
    }

    public static final class Lifecycle {

        @SubscribeEvent
        public void unload(WorldEvent.Unload event) {
            if (event.world instanceof WorldServer world) finish(world);
        }

        @SubscribeEvent
        public void unloading(ChunkEvent.Unload event) {
            if (!(event.world instanceof WorldServer world)) return;
            ProjectorLighting queue = QUEUED.get(world);
            if (queue == null) return;
            int x = event.getChunk().xPosition, z = event.getChunk().zPosition;
            if (queue.affected.contains(ChunkCoordIntPair.chunkXZ2Int(x, z))) finish(world);
        }

        private void finish(WorldServer world) {
            ProjectorLighting queue = QUEUED.get(world);
            if (queue == null || queue == writing || queue == applying) return;
            while (waiting(world)) queue.advance(Long.MAX_VALUE, true);
            TURN.remove(queue);
            QUEUED.remove(world);
        }
    }

    // This is the entire worker input. Never pass the world, block objects, or a live chunk to the executor.
    private static final class Sample {

        private final long[] positions;
        private final byte[] flags, opacity, emission;
        private final boolean[] sky;
        private final int[] current;
        private final long[] edges;
        private int size;

        private Sample(int capacity) {
            positions = new long[capacity];
            flags = new byte[capacity];
            opacity = new byte[capacity];
            emission = new byte[capacity];
            sky = new boolean[capacity];
            current = new int[capacity];
            edges = new long[capacity];
        }

        private int[] rank() {
            // Flood from the largest level changes first. A source often settles many of its neighbours at once.
            int[] levels = propagate();
            int[] counts = new int[16], result = new int[size];
            byte[] scores = new byte[size];
            for (int i = 0; i < size; i++) {
                int block = levels[i] & 15;
                int sunlight = levels[i] >>> 4;
                int score = (flags[i] & BLOCK) == 0 ? 0 : Math.abs(block - (current[i] & 15));
                if ((flags[i] & SKY) != 0) score = Math.max(score, Math.abs(sunlight - (current[i] >>> 4)));
                scores[i] = (byte) Math.min(15, score);
                counts[scores[i]]++;
            }
            for (int n = 14; n >= 0; n--) counts[n] += counts[n + 1];
            for (int i = size - 1; i >= 0; i--) result[--counts[scores[i]]] = i;
            return result;
        }

        private int[] propagate() {
            // Seed with the new emitters, the open sky and the six fixed boundary values. Interior light
            // from the old layout is deliberately discarded so that a removed light source cannot seed itself.
            int[] levels = new int[size], neighbours = new int[size * 6];
            Long2IntOpenHashMap index = new Long2IntOpenHashMap(size);
            index.defaultReturnValue(-1);
            for (int i = 0; i < size; i++) {
                index.put(positions[i], i);
                levels[i] = emission[i] | (sky[i] ? 240 : 0);
            }
            for (int i = 0; i < size; i++) {
                if (opacity[i] == 15) continue;
                int x = CoordinatePacker.unpackX(positions[i]), y = CoordinatePacker.unpackY(positions[i]),
                    z = CoordinatePacker.unpackZ(positions[i]);
                for (ForgeDirection direction : ForgeDirection.VALID_DIRECTIONS) {
                    int by = y + direction.offsetY, face = direction.ordinal();
                    int other = by < 0 || by > 255 ? -1
                        : index.get(CoordinatePacker.pack(x + direction.offsetX, by, z + direction.offsetZ));
                    neighbours[i * 6 + face] = other;
                    if (other < 0) levels[i] = merge(levels[i], (int) (edges[i] >>> (face * 8)) & 255, opacity[i]);
                }
            }
            // Each face attenuates by at least one, so no light can travel more than fourteen faces.
            for (int distance = 1; distance < 15; distance++) {
                boolean moved = false;
                for (int i = 0; i < size; i++) {
                    if (opacity[i] == 15) continue;
                    int previous = levels[i];
                    for (int face = i * 6; face < i * 6 + 6; face++) {
                        int other = neighbours[face];
                        if (other >= 0) levels[i] = merge(levels[i], levels[other], opacity[i]);
                    }
                    moved |= previous != levels[i];
                }
                if (!moved) break;
            }
            return levels;
        }

        private static int merge(int current, int adjacent, int opacity) {
            int block = Math.max(current & 15, (adjacent & 15) - opacity);
            int sky = Math.max(current >>> 4, (adjacent >>> 4) - opacity);
            return block | sky << 4;
        }
    }
}
