package com.xyp.gtneverreset.common.me.vault;

import static com.xyp.gtneverreset.common.me.storage.MachineStorageTransfer.QUANTUM_CPU;
import static com.xyp.gtneverreset.common.me.storage.MachineStorageTransfer.VAULT;

import java.io.DataOutputStream;
import java.io.File;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Random;
import java.util.UUID;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.chunk.storage.RegionFileCache;

import com.xyp.gtneverreset.common.me.storage.MachineStorageTransfer;
import com.xyp.gtneverreset.common.me.storage.MachineStorageTransfer.Claim;

public final class VaultStorageTransferContracts {

    public static void main(String[] args) throws Exception {
        checkUsage();
        Path world = Files.createTempDirectory("gtnr-vault-transfer");
        try {
            String token = UUID.randomUUID().toString();
            MachineStorageTransfer transfer = new MachineStorageTransfer(world.toFile(), token, VAULT);
            Claim receiver = new Claim(UUID.randomUUID().toString(), 0, 15, 70, -1, "", false);
            NBTTagCompound stock = new NBTTagCompound();
            NBTTagCompound item = new NBTTagCompound();
            item.setLong("Count", 120_000_000_000L);
            NBTTagList items = new NBTTagList();
            items.appendTag(item);
            stock.setTag("STORE_ITEM", items);
            stock.setTag("STORE_FLUID", new NBTTagList());

            transfer.writePayload(stock);
            require(transfer.readClaim() == null, "merely serializing the packed vault does not claim it");
            transfer.writeClaim(receiver);

            MachineStorageTransfer restarted = new MachineStorageTransfer(world.toFile(), token, VAULT);
            require(receiver.equals(restarted.readClaim()), "an unfinished claim survives restart");
            require(stock.equals(restarted.readPayload()), "payload stays available while placement is being saved");
            require(!restarted.hasSavedContents(receiver), "claim creation is not a durable chunk checkpoint");
            int chunkX = receiver.x() >> 4;
            int chunkZ = receiver.z() >> 4;
            RegionFileCache.createOrLoadRegionFile(world.toFile(), chunkX, chunkZ);
            File writerDirectory = world.resolve(".").toFile();
            require(!world.toFile().equals(writerDirectory), "fixture needs distinct region cache keys");
            writeChunk(writerDirectory, token, receiver, stock);
            try (var stale = RegionFileCache.getChunkInputStream(world.toFile(), chunkX, chunkZ)) {
                require(stale == null, "fixture reproduces the stale alternate region cache");
            }
            require(restarted.hasSavedContents(receiver), "an offline checkpoint reads the fresh region header");
            require(restarted.forceSavedContents(receiver, writerDirectory),
                "the active checkpoint shares the exact writer cache key");
            MachineStorageTransfer cpuTransfer = new MachineStorageTransfer(world.toFile(), token, QUANTUM_CPU);
            require(cpuTransfer.readPayload() == null && cpuTransfer.readClaim() == null,
                "quantum CPU receipts cannot alias original vault files");
            require(!cpuTransfer.hasSavedContents(receiver), "quantum CPU receipts cannot claim a vault checkpoint");
            Claim differentReceiver = new Claim(UUID.randomUUID().toString(), 0, 15, 70, -1, "", false);
            require(!restarted.hasSavedContents(differentReceiver), "a replacement at the same coordinates cannot claim");
            restarted.writeClaim(receiver.commit());
            require(receiver.commit().equals(transfer.readClaim()), "the committed claim is atomically replaced");
            require(stock.equals(transfer.readPayload()), "a crash between committing and cleanup retains the payload");
            restarted.deletePayload();
            require(transfer.readPayload() == null, "cleanup retires the original stock after the checkpoint");
            require(receiver.commit().equals(transfer.readClaim()), "the consumed token remains bound to its owner");
            System.out.println("Vault storage transfer contracts passed");
        } finally {
            RegionFileCache.clearRegionFileReferences();
            try (var paths = Files.walk(world)) {
                for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
            }
        }
    }

    private static void checkUsage() {
        VaultStorageUsage usage = new VaultStorageUsage(Long.MAX_VALUE, 8);
        usage.update(0, Long.MAX_VALUE, 1);
        usage.update(0, Long.MAX_VALUE, 8);
        usage.update(Long.MAX_VALUE, 0, 8);
        require(usage.usedBytes() == Long.MAX_VALUE, "overflow debt survives a whole type withdrawal");
        usage.update(Long.MAX_VALUE, Long.MAX_VALUE - 10, 1);
        require(usage.usedBytes() == Long.MAX_VALUE - 2, "recover exact remaining capacity after overflow");
        usage.update(0, Long.MAX_VALUE, 1);
        usage.clear();
        require(usage.usedBytes() == 0, "clear also resets overflow");

        Random random = new Random(0x4700900);
        for (long capacity : new long[] { 12345, Long.MAX_VALUE }) {
            usage = new VaultStorageUsage(capacity, 8);
            BigInteger total = BigInteger.ZERO;
            long[] quantities = new long[32];
            for (int i = 0; i < 20_000; i++) {
                int slot = random.nextInt(quantities.length);
                int unit = slot % 2 == 0 ? 8 : 2048;
                long before = quantities[slot];
                long after = switch (random.nextInt(6)) {
                    case 0 -> 0;
                    case 1 -> Long.MAX_VALUE - random.nextInt(10);
                    case 2 -> 1 + random.nextInt(unit);
                    default -> random.nextInt(100_000);
                };
                total = total.subtract(cost(before, unit)).add(cost(after, unit));
                usage.update(before, after, unit);
                quantities[slot] = after;
                long used = total.min(BigInteger.valueOf(capacity)).longValueExact();
                require(usage.usedBytes() == used, "unclamped charge mismatch");
                long requested = random.nextBoolean() ? Long.MAX_VALUE : random.nextInt(100_000);
                long freeBytes = capacity - used - (after == 0 ? 8 : 0);
                BigInteger available = BigInteger.valueOf(Math.max(0, freeBytes))
                    .multiply(BigInteger.valueOf(unit))
                    .add(BigInteger.valueOf((unit - after % unit) % unit));
                long accepted = available.min(BigInteger.valueOf(Math.min(requested, Long.MAX_VALUE - after)))
                    .longValueExact();
                require(usage.insertableAmount(after, requested, unit) == accepted, "insertion simulation mismatch");
            }
            for (int slot = 0; slot < quantities.length; slot++)
                usage.update(quantities[slot], 0, slot % 2 == 0 ? 8 : 2048);
            require(usage.usedBytes() == 0, "full withdrawal restores the empty ledger");
        }
    }

    private static BigInteger cost(long amount, int unit) {
        return amount == 0 ? BigInteger.ZERO : BigInteger.valueOf((amount - 1) / unit + 1).add(BigInteger.valueOf(8));
    }

    private static void writeChunk(File world, String token, Claim receiver, NBTTagCompound stock) throws Exception {
        NBTTagCompound controller = (NBTTagCompound) stock.copy();
        controller.setInteger("x", receiver.x());
        controller.setInteger("y", receiver.y());
        controller.setInteger("z", receiver.z());
        controller.setString(VAULT.tokenKey(), token);
        controller.setString(VAULT.claimKey(), receiver.id());
        NBTTagList tiles = new NBTTagList();
        tiles.appendTag(controller);
        NBTTagCompound level = new NBTTagCompound();
        level.setTag("TileEntities", tiles);
        NBTTagCompound chunk = new NBTTagCompound();
        chunk.setTag("Level", level);
        try (DataOutputStream stream = RegionFileCache
            .getChunkOutputStream(world, receiver.x() >> 4, receiver.z() >> 4)) {
            CompressedStreamTools.write(chunk, stream);
        }
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
