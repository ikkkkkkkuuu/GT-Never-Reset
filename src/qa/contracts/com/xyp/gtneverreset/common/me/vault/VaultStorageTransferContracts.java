package com.xyp.gtneverreset.common.me.vault;

import static com.xyp.gtneverreset.common.me.storage.MachineStorageTransfer.QUANTUM_CPU;
import static com.xyp.gtneverreset.common.me.storage.MachineStorageTransfer.VAULT;

import java.io.DataOutputStream;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.UUID;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.chunk.storage.RegionFileCache;

import com.xyp.gtneverreset.common.me.storage.MachineStorageTransfer;
import com.xyp.gtneverreset.common.me.storage.MachineStorageTransfer.Claim;

public final class VaultStorageTransferContracts {

    public static void main(String[] args) throws Exception {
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
