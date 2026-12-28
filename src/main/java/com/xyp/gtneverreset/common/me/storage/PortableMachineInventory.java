package com.xyp.gtneverreset.common.me.storage;

import java.io.File;
import java.io.IOException;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.storage.AnvilChunkLoader;
import net.minecraft.world.gen.ChunkProviderServer;
import net.minecraftforge.common.DimensionManager;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.me.storage.MachineStorageTransfer.Claim;
import com.xyp.gtneverreset.common.me.storage.MachineStorageTransfer.Format;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;

/** Holds a pickup receipt until the receiving tile's contents have reached its world save. */
public final class PortableMachineInventory {

    private static final int SAVE_RETRY_TICKS = 200;

    private final Format format;
    private String pendingToken = "";
    private String claimId = "";
    private NBTTagCompound checkpoint;
    private long lastSaveRequest = Long.MIN_VALUE;
    private boolean recoveryErrorLogged;
    private long lastRecoveryFailure;
    private int recoveryRetryDelay;
    private PickupPosition pickup;
    private String outgoingToken = "";

    public PortableMachineInventory(Format format) {
        this.format = format;
    }

    public boolean isPending() {
        return !pendingToken.isEmpty();
    }

    public void load(NBTTagCompound tag) {
        pendingToken = tag.getString(format.tokenKey());
        claimId = tag.getString(format.claimKey());
        checkpoint = null;
        if (isPending() && !claimId.isEmpty() && format.hasContents(tag)) {
            checkpoint = new NBTTagCompound();
            format.copyContents(tag, checkpoint);
        }
        lastSaveRequest = Long.MIN_VALUE;
        recoveryErrorLogged = false;
        recoveryRetryDelay = 0;
        pickup = null;
        outgoingToken = "";
    }

    public void save(NBTTagCompound tag) {
        if (isPending()) tag.setString(format.tokenKey(), pendingToken);
        else tag.removeTag(format.tokenKey());
        if (checkpoint != null) tag.setString(format.claimKey(), claimId);
        else tag.removeTag(format.claimKey());
        format.copyContents(checkpoint, tag);
    }

    /** The caller has entered a real harvest or completed block removal. */
    public void preparePickup(IGregTechTileEntity tile) {
        World world = tile.getWorld();
        if (pickup == null && !world.isRemote && !world.captureBlockSnapshots && !world.restoringBlockSnapshots) {
            pickup = new PickupPosition(
                DimensionManager.getCurrentSaveRootDirectory(),
                world.provider.dimensionId,
                tile.getXCoord(),
                tile.getYCoord(),
                tile.getZCoord());
        }
    }

    public void writePickup(NBTTagCompound tag, Supplier<NBTTagCompound> liveContents) {
        if (pickup == null) return;
        if (!outgoingToken.isEmpty()) {
            writeReceipt(tag, outgoingToken);
            return;
        }

        NBTTagCompound contents;
        if (isPending()) {
            // A second pickup during an unfinished restore preserves the incoming receipt.
            try {
                Claim current = pickup.directory() == null ? null
                    : new MachineStorageTransfer(pickup.directory(), pendingToken, format).readClaim();
                if (current == null || !current.committed()) {
                    writeReceipt(tag, pendingToken);
                    return;
                }
                if (!owns(current, pickup.dimension(), pickup.x(), pickup.y(), pickup.z())) return;
                contents = checkpoint;
            } catch (IOException | IllegalArgumentException failure) {
                GTNeverReset.LOG
                    .error("failed to inspect a picked up machine's storage receipt {}", pendingToken, failure);
                writeReceipt(tag, pendingToken);
                return;
            }
        } else {
            contents = liveContents.get();
        }
        if (contents == null) return;

        String token = UUID.randomUUID()
            .toString();
        try {
            if (pickup.directory() == null) throw new IOException("machine pickup is missing its world save directory");
            new MachineStorageTransfer(pickup.directory(), token, format).writePayload(contents);
            outgoingToken = token;
            writeReceipt(tag, token);
        } catch (IOException failure) {
            GTNeverReset.LOG.error("failed to save dropped machine storage {}", token, failure);
            writeBoundedInlineContents(tag, contents);
        }
    }

    public boolean restore(IGregTechTileEntity tile, Consumer<NBTTagCompound> activate) {
        if (!isPending() || !(tile.getWorld() instanceof WorldServer world)
            || world.captureBlockSnapshots
            || world.restoringBlockSnapshots
            || world.getTileEntity(tile.getXCoord(), tile.getYCoord(), tile.getZCoord()) != tile
            || !(world.getChunkProvider() instanceof ChunkProviderServer chunks)
            || !(chunks.currentChunkLoader instanceof AnvilChunkLoader loader)) return false;

        // Back off only repeated exceptions. An ordinary pending save or competing claim keeps the
        // original polling interval, and every retry still needs a fresh claim and disk checkpoint.
        long now = world.getTotalWorldTime();
        if (recoveryRetryDelay > 0 && now >= lastRecoveryFailure && now - lastRecoveryFailure < recoveryRetryDelay)
            return false;
        int previousDelay = recoveryRetryDelay;
        recoveryRetryDelay = 0;
        try {
            File worldDir = DimensionManager.getCurrentSaveRootDirectory();
            if (worldDir == null) return false;
            MachineStorageTransfer transfer = new MachineStorageTransfer(worldDir, pendingToken, format);
            Claim current = transfer.readClaim();
            boolean ownsClaim = owns(
                current,
                world.provider.dimensionId,
                tile.getXCoord(),
                tile.getYCoord(),
                tile.getZCoord());
            if (current != null && current.committed()) {
                if (ownsClaim) return publishCheckpoint(tile, transfer, activate);
                clearPending(tile);
                return true;
            }

            if (current == null || !ownsClaim) {
                if (current != null && (hasLiveClaim(current) || transfer.hasSavedContents(current))) return false;
                NBTTagCompound contents = transfer.readPayload();
                if (contents == null) {
                    GTNeverReset.LOG.warn("dropped machine storage file is missing for {}", pendingToken);
                    clearPending(tile);
                    return true;
                }
                if (!format.hasContents(contents)) throw new IOException("invalid machine storage payload");
                current = transfer.createClaim(world, loader, tile.getXCoord(), tile.getYCoord(), tile.getZCoord());
                transfer.writeClaim(current);
                checkpoint = contents;
                claimId = current.id();
                lastSaveRequest = Long.MIN_VALUE;
                tile.markDirty();
            }
            if (transfer.forceSavedContents(current, loader.chunkSaveLocation)) {
                transfer.writeClaim(current.commit());
                return publishCheckpoint(tile, transfer, activate);
            }
            if (lastSaveRequest == Long.MIN_VALUE || now - lastSaveRequest >= SAVE_RETRY_TICKS) {
                loader.saveChunk(world, world.getChunkFromBlockCoords(tile.getXCoord(), tile.getZCoord()));
                lastSaveRequest = now;
            }
        } catch (Exception failure) {
            lastRecoveryFailure = now;
            recoveryRetryDelay = Math.min(SAVE_RETRY_TICKS, Math.max(20, previousDelay * 2));
            if (!recoveryErrorLogged) {
                GTNeverReset.LOG.error("failed to restore dropped machine storage {}", pendingToken, failure);
                recoveryErrorLogged = true;
            }
        }
        return false;
    }

    private boolean publishCheckpoint(IGregTechTileEntity tile, MachineStorageTransfer transfer,
        Consumer<NBTTagCompound> activate) throws IOException {
        if (checkpoint == null) throw new IOException("machine storage checkpoint is missing");
        activate.accept(checkpoint);
        try {
            transfer.deletePayload();
        } catch (IOException failure) {
            // The durable claim already owns the contents. A housekeeping failure must not block access.
            GTNeverReset.LOG.warn("failed to remove a restored machine storage file {}", pendingToken, failure);
        }
        clearPending(tile);
        return true;
    }

    private void clearPending(IGregTechTileEntity tile) {
        pendingToken = "";
        claimId = "";
        checkpoint = null;
        lastSaveRequest = Long.MIN_VALUE;
        tile.markDirty();
    }

    private boolean owns(Claim claim, int dimension, int x, int y, int z) {
        return claim != null && claim.id()
            .equals(claimId) && claim.dimension() == dimension && claim.x() == x && claim.y() == y && claim.z() == z;
    }

    private boolean hasLiveClaim(Claim claim) {
        WorldServer world = DimensionManager.getWorld(claim.dimension());
        if (world == null || !world.getChunkProvider()
            .chunkExists(claim.x() >> 4, claim.z() >> 4)) return false;
        if (!(world.getTileEntity(claim.x(), claim.y(), claim.z()) instanceof IGregTechTileEntity tile)
            || !(tile.getMetaTileEntity() instanceof Owner owner)) return false;
        PortableMachineInventory inventory = owner.getPortableMachineInventory();
        return format.equals(inventory.format) && pendingToken.equals(inventory.pendingToken)
            && claim.id()
                .equals(inventory.claimId);
    }

    private void writeReceipt(NBTTagCompound tag, String token) {
        tag.setString(format.tokenKey(), token);
        tag.removeTag(format.claimKey());
        format.copyContents(null, tag);
    }

    private void writeBoundedInlineContents(NBTTagCompound tag, NBTTagCompound contents) {
        // Legacy inline storage is usable only if the complete item tag can still cross the vanilla packet.
        NBTTagCompound candidate = (NBTTagCompound) tag.copy();
        format.copyContents(contents, candidate);
        try {
            if (CompressedStreamTools.compress(candidate).length <= Short.MAX_VALUE) {
                format.copyContents(contents, tag);
            } else {
                GTNeverReset.LOG.error("could not attach machine storage to its drop because the payload is too large");
            }
        } catch (IOException failure) {
            GTNeverReset.LOG.error("failed to encode the dropped machine storage fallback", failure);
        }
    }

    public interface Owner {

        PortableMachineInventory getPortableMachineInventory();
    }

    private record PickupPosition(File directory, int dimension, int x, int y, int z) {}
}
