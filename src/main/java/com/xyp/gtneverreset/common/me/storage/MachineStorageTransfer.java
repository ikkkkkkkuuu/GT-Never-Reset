package com.xyp.gtneverreset.common.me.storage;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.chunk.storage.RegionFileCache;
import net.minecraftforge.common.util.Constants.NBT;

/** Persists a dropped machine's storage until a single receiving controller has been saved. */
public final class MachineStorageTransfer {

    private static final int REGION_SECTOR_BYTES = 4096;

    public static final Format VAULT = new Format(
        "ItemVault_",
        "storeUUID",
        "gtnrStoreClaim",
        List.of("STORE_ITEM", "STORE_FLUID"));
    public static final Format QUANTUM_CPU = new Format(
        "QuantumCPU_",
        "cpuRecoveryUUID",
        "gtnrCPURecoveryClaim",
        List.of("cpuRecovery"));

    private final Path root;
    private final Path payload;
    private final Path claim;
    private final String token;
    private final Format format;

    public MachineStorageTransfer(File worldDirectory, String storedUuid, Format format) {
        root = worldDirectory.toPath()
            .toAbsolutePath()
            .normalize();
        token = UUID.fromString(storedUuid)
            .toString();
        this.format = format;
        Path data = root.resolve("data");
        payload = data.resolve(format.filePrefix() + token + ".dat");
        claim = data.resolve(format.filePrefix() + token + ".claim");
    }

    public void writePayload(NBTTagCompound contents) throws IOException {
        writeAtomically(payload, contents);
    }

    public NBTTagCompound readPayload() throws IOException {
        return CompressedStreamTools.read(payload.toFile());
    }

    public Claim readClaim() throws IOException {
        NBTTagCompound tag = CompressedStreamTools.read(claim.toFile());
        if (tag == null) return null;
        return new Claim(
            tag.getString("id"),
            tag.getInteger("dimension"),
            tag.getInteger("x"),
            tag.getInteger("y"),
            tag.getInteger("z"),
            tag.getString("region"),
            tag.getBoolean("committed"));
    }

    public Claim createClaim(WorldServer world, AnvilChunkLoader loader, int x, int y, int z) throws IOException {
        Path directory = loader.chunkSaveLocation.toPath()
            .toAbsolutePath()
            .normalize();
        if (!directory.startsWith(root)) throw new IOException("machine chunk save directory is outside the world");
        return new Claim(
            UUID.randomUUID()
                .toString(),
            world.provider.dimensionId,
            x,
            y,
            z,
            root.relativize(directory)
                .toString()
                .replace(File.separatorChar, '/'),
            false);
    }

    public void writeClaim(Claim current) throws IOException {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("id", current.id());
        tag.setInteger("dimension", current.dimension());
        tag.setInteger("x", current.x());
        tag.setInteger("y", current.y());
        tag.setInteger("z", current.z());
        tag.setString("region", current.region());
        tag.setBoolean("committed", current.committed());
        writeAtomically(claim, tag);
    }

    public boolean hasSavedContents(Claim current) throws IOException {
        return hasSavedContents(current, null);
    }

    public boolean forceSavedContents(Claim current, File writerDirectory) throws IOException {
        return hasSavedContents(current, writerDirectory);
    }

    private boolean hasSavedContents(Claim current, File writerDirectory) throws IOException {
        Path directory = root.resolve(current.region())
            .normalize();
        if (!directory.startsWith(root)) throw new IOException("invalid machine storage claim save directory");
        if (writerDirectory != null && !directory.equals(
            writerDirectory.toPath()
                .toAbsolutePath()
                .normalize())) {
            throw new IOException("machine storage claim does not match its chunk writer directory");
        }
        int chunkX = current.x() >> 4;
        int chunkZ = current.z() >> 4;
        Path region = directory.resolve("region")
            .resolve("r." + (chunkX >> 5) + "." + (chunkZ >> 5) + ".mca");
        if (!Files.isRegularFile(region)) return false;
        // Keep the active writer's exact File key: RegionFile caches its header and does not detect aliases.
        // For offline claims, use a fresh, read-only header without registering another writer in the cache.
        try (DataInputStream input = writerDirectory == null ? readRegionChunk(region, chunkX, chunkZ)
            : RegionFileCache.getChunkInputStream(writerDirectory, chunkX, chunkZ)) {
            if (input == null) return false;
            NBTTagList tiles = CompressedStreamTools.read(input)
                .getCompoundTag("Level")
                .getTagList("TileEntities", NBT.TAG_COMPOUND);
            for (int i = 0; i < tiles.tagCount(); i++) {
                NBTTagCompound tile = tiles.getCompoundTagAt(i);
                if (tile.getInteger("x") == current.x() && tile.getInteger("y") == current.y()
                    && tile.getInteger("z") == current.z()
                    && token.equals(tile.getString(format.tokenKey()))
                    && current.id()
                        .equals(tile.getString(format.claimKey()))
                    && format.hasContents(tile)) {
                    if (writerDirectory != null)
                        try (FileChannel file = FileChannel.open(region, StandardOpenOption.WRITE)) {
                            file.force(true);
                        }
                    return true;
                }
            }
        }
        return false;
    }

    private static DataInputStream readRegionChunk(Path region, int chunkX, int chunkZ) throws IOException {
        try (RandomAccessFile file = new RandomAccessFile(region.toFile(), "r")) {
            file.seek(4L * ((chunkX & 31) + 32 * (chunkZ & 31)));
            int location = file.readInt();
            if (location == 0) return null;
            int sectors = location & 255;
            long offset = (long) (location >>> 8) * REGION_SECTOR_BYTES;
            if (offset < 2L * REGION_SECTOR_BYTES || sectors == 0 || offset + Integer.BYTES >= file.length()) {
                throw new IOException("invalid machine storage region header location");
            }
            file.seek(offset);
            int length = file.readInt();
            if (length < 1 || length > sectors * REGION_SECTOR_BYTES - Integer.BYTES
                || offset + Integer.BYTES + length > file.length()) {
                throw new IOException("invalid machine storage region chunk length");
            }
            int format = file.readUnsignedByte();
            byte[] payload = new byte[length - 1];
            file.readFully(payload);
            ByteArrayInputStream source = new ByteArrayInputStream(payload);
            return switch (format) {
                case 1 -> new DataInputStream(new GZIPInputStream(source));
                case 2 -> new DataInputStream(new InflaterInputStream(source));
                default -> throw new IOException("unsupported machine storage region chunk format " + format);
            };
        }
    }

    public void deletePayload() throws IOException {
        Files.deleteIfExists(payload);
    }

    private static void writeAtomically(Path destination, NBTTagCompound contents) throws IOException {
        Files.createDirectories(destination.getParent());
        Path pending = Files.createTempFile(
            destination.getParent(),
            destination.getFileName()
                .toString(),
            ".tmp");
        try {
            try (FileOutputStream file = new FileOutputStream(pending.toFile());
                DataOutputStream data = new DataOutputStream(file)) {
                CompressedStreamTools.write(contents, data);
                data.flush();
                file.getChannel()
                    .force(true);
            }
            Files.move(pending, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(pending);
        }
    }

    public record Claim(String id, int dimension, int x, int y, int z, String region, boolean committed) {

        public Claim commit() {
            return new Claim(id, dimension, x, y, z, region, true);
        }
    }

    public record Format(String filePrefix, String tokenKey, String claimKey, List<String> inventoryKeys) {

        boolean hasContents(NBTTagCompound source) {
            return inventoryKeys.stream()
                .allMatch(key -> source.hasKey(key, NBT.TAG_LIST));
        }

        void copyContents(NBTTagCompound source, NBTTagCompound target) {
            for (String key : inventoryKeys) {
                if (source != null && source.hasKey(key, NBT.TAG_LIST)) target.setTag(key, source.getTag(key));
                else target.removeTag(key);
            }
        }
    }
}
