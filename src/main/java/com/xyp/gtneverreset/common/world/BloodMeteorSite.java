package com.xyp.gtneverreset.common.world;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.common.util.BlockSnapshot;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.ForgeEventFactory;

import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;

import it.unimi.dsi.fastutil.longs.Long2ObjectLinkedOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

public record BloodMeteorSite(int x, int y, int z, int radius, Block landmark) {

    private static final int WORLD_LIMIT = 30_000_000;
    private static final int NOTIFY_CLIENTS = 2;
    private static final int RAY_SEGMENT_LENGTH = 128;

    public static BloodMeteorSite find(WorldServer world, int x, int ritualY, int z, int radius, Block masterStone) {
        int height = world.getActualHeight();
        if (ritualY < 0 || ritualY >= height
            || !world.getChunkProvider()
                .chunkExists(x >> 4, z >> 4)
            || world.getBlock(x, ritualY, z) != masterStone) return null;

        double centerX = x + 0.5;
        double centerZ = z + 0.5;
        // Use the meteor's ray trace in short segments because vanilla bounds the number of blocks visited per ray.
        for (int top = height + 1; top > ritualY;) {
            int bottom = Math.max(ritualY, top - RAY_SEGMENT_LENGTH);
            MovingObjectPosition hit = world.func_147447_a(
                Vec3.createVectorHelper(centerX, top, centerZ),
                Vec3.createVectorHelper(centerX, bottom, centerZ),
                true,
                false,
                false);
            if (hit != null) {
                if (hit.blockX != x || hit.blockZ != z || hit.blockY < ritualY) return null;
                return new BloodMeteorSite(x, hit.blockY, z, radius, world.getBlock(x, hit.blockY, z));
            }
            top = bottom;
        }
        return null;
    }

    public boolean ready(WorldServer world, EntityPlayerMP owner) {
        int height = world.getActualHeight();
        if (radius < 1 || y < 0
            || y >= height
            || (long) x - radius < -WORLD_LIMIT
            || (long) x + radius >= WORLD_LIMIT
            || (long) z - radius < -WORLD_LIMIT
            || (long) z + radius >= WORLD_LIMIT) return false;
        for (int chunkX = (x - radius) >> 4; chunkX <= (x + radius) >> 4; chunkX++) {
            for (int chunkZ = (z - radius) >> 4; chunkZ <= (z + radius) >> 4; chunkZ++) {
                if (!world.getChunkProvider()
                    .chunkExists(chunkX, chunkZ)) return false;
            }
        }
        return landmark != Blocks.air && world.getBlock(x, y, z) == landmark && canEdit(world, owner, x, y, z);
    }

    public List<MeteorBlock> place(WorldServer world, EntityPlayerMP owner, Consumer<PlacementRule> generate,
        BooleanSupplier pay) {
        if (world.captureBlockSnapshots || world.restoringBlockSnapshots || !ready(world, owner)) return List.of();

        int height = world.getActualHeight();
        int start = world.capturedBlockSnapshots.size();
        List<BlockSnapshot> captured = new ArrayList<>();
        LongOpenHashSet allowed = new LongOpenHashSet();
        boolean accepted = false;
        try {
            world.captureBlockSnapshots = true;
            try {
                generate.accept((blockX, blockY, blockZ) -> {
                    if (!contains(blockX, blockY, blockZ, height)
                        || world.getBlock(blockX, blockY, blockZ) != Blocks.air
                        || !canEdit(world, owner, blockX, blockY, blockZ)) return false;
                    allowed.add(CoordinatePacker.pack(blockX, blockY, blockZ));
                    return true;
                });
            } finally {
                world.captureBlockSnapshots = false;
                List<BlockSnapshot> snapshots = world.capturedBlockSnapshots
                    .subList(start, world.capturedBlockSnapshots.size());
                captured.addAll(snapshots);
                snapshots.clear();
            }

            Long2ObjectLinkedOpenHashMap<List<BlockSnapshot>> placements = new Long2ObjectLinkedOpenHashMap<>();
            List<MeteorBlock> blocks = new ArrayList<>();
            LongOpenHashSet seen = new LongOpenHashSet();
            for (BlockSnapshot snapshot : captured) {
                long position = CoordinatePacker.pack(snapshot.x, snapshot.y, snapshot.z);
                if (!contains(snapshot.x, snapshot.y, snapshot.z, height) || !allowed.contains(position))
                    return List.of();
                if (!seen.add(position)) continue;
                if (snapshot.getReplacedBlock() != Blocks.air) return List.of();
                Block block = world.getBlock(snapshot.x, snapshot.y, snapshot.z);
                if (block == Blocks.air) continue;
                long chunk = ChunkCoordIntPair.chunkXZ2Int(snapshot.x >> 4, snapshot.z >> 4);
                placements.computeIfAbsent(chunk, ignored -> new ArrayList<>())
                    .add(snapshot);
                blocks.add(
                    new MeteorBlock(
                        snapshot.x,
                        snapshot.y,
                        snapshot.z,
                        block,
                        world.getBlockMetadata(snapshot.x, snapshot.y, snapshot.z)));
            }
            if (blocks.isEmpty()) return List.of();
            // ServerUtilities checks the event's first position against the chunk claim.
            for (List<BlockSnapshot> chunk : placements.values()) {
                if (ForgeEventFactory.onPlayerMultiBlockPlace(owner, chunk, ForgeDirection.UP)
                    .isCanceled()) return List.of();
            }
            for (MeteorBlock block : blocks) {
                if (!block.matches(world)) return List.of();
            }
            if (!pay.getAsBoolean()) return List.of();
            accepted = true;
            for (MeteorBlock block : blocks) world.markBlockForUpdate(block.x, block.y, block.z);
            return blocks;
        } finally {
            if (!accepted && !captured.isEmpty()) rollback(world, captured);
        }
    }

    private boolean contains(int blockX, int blockY, int blockZ, int height) {
        return blockX >= x - radius && blockX <= x + radius
            && blockY >= Math.max(0, y - radius)
            && blockY <= y + radius
            && blockY < height
            && blockZ >= z - radius
            && blockZ <= z + radius;
    }

    private static boolean canEdit(WorldServer world, EntityPlayerMP owner, int x, int y, int z) {
        return owner.worldObj == world && owner.capabilities.allowEdit
            && world.canMineBlock(owner, x, y, z)
            && owner.canPlayerEdit(x, y, z, ForgeDirection.UP.ordinal(), null);
    }

    private static void rollback(WorldServer world, List<BlockSnapshot> captured) {
        world.restoringBlockSnapshots = true;
        try {
            for (int index = captured.size() - 1; index >= 0; index--) {
                captured.get(index)
                    .restore(true, false);
            }
        } finally {
            world.restoringBlockSnapshots = false;
            for (BlockSnapshot snapshot : captured) world.markBlockForUpdate(snapshot.x, snapshot.y, snapshot.z);
        }
    }

    @FunctionalInterface
    public interface PlacementRule {

        boolean test(int x, int y, int z);
    }

    public record MeteorBlock(int x, int y, int z, Block block, int meta) {

        public boolean isLoaded(WorldServer world) {
            return world.getChunkProvider()
                .chunkExists(x >> 4, z >> 4);
        }

        public boolean matches(WorldServer world) {
            return isLoaded(world) && world.getBlock(x, y, z) == block && world.getBlockMetadata(x, y, z) == meta;
        }

        /** Returns null when a surviving block could not be removed. */
        public List<ItemStack> mine(WorldServer world, EntityPlayerMP owner) {
            if (!isLoaded(world)) return null;
            if (!matches(world)) return List.of();
            if (block.getBlockHardness(world, x, y, z) < 0 || !canEdit(world, owner, x, y, z)
                || ForgeHooks.onBlockBreakEvent(world, owner.theItemInWorldManager.getGameType(), owner, x, y, z)
                    .isCanceled())
                return null;
            if (!matches(world)) return List.of();

            ArrayList<ItemStack> drops = new ArrayList<>();
            if (world.getGameRules()
                .getGameRuleBooleanValue("doTileDrops")) {
                drops.addAll(block.getDrops(world, x, y, z, meta, 0));
                float chance = ForgeEventFactory
                    .fireBlockHarvesting(drops, world, block, x, y, z, meta, 0, 1F, false, owner);
                drops.removeIf(
                    drop -> drop == null || drop.stackSize <= 0 || chance < 1F && world.rand.nextFloat() >= chance);
            }
            if (!matches(world)) return List.of();
            return world.setBlock(x, y, z, Blocks.air, 0, NOTIFY_CLIENTS) ? drops : null;
        }
    }
}
