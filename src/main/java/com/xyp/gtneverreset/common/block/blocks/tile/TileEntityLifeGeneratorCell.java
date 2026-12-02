package com.xyp.gtneverreset.common.block.blocks.tile;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.Constants;

import com.xyp.gtneverreset.common.block.blocks.BlockLifeGeneratorCell;
import com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorController;
import com.xyp.gtneverreset.loader.BlockLoader;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;

public final class TileEntityLifeGeneratorCell extends TileEntity {

    private static final String ROUND_TAG = "Round";
    private static final int CHUNK_RECHECK_TICKS = 100;

    private boolean bound;
    private long round;
    private int controllerX;
    private int controllerY;
    private int controllerZ;
    private int originalX;
    private int originalY;
    private int originalZ;
    private int dimension;

    @Override
    public boolean canUpdate() {
        return false;
    }

    @Override
    public void validate() {
        super.validate();
        if (worldObj instanceof WorldServer server) {
            // Tile entities from disk can be validated before their chunk appears in the provider.
            server.func_147446_b(xCoord, yCoord, zCoord, BlockLoader.lifeGeneratorCell, 1, 0);
        }
    }

    public void bind(int controllerX, int controllerY, int controllerZ, long round) {
        if (bound || worldObj == null || worldObj.isRemote) return;

        this.controllerX = controllerX;
        this.controllerY = controllerY;
        this.controllerZ = controllerZ;
        this.round = round;
        originalX = xCoord;
        originalY = yCoord;
        originalZ = zCoord;
        dimension = worldObj.provider.dimensionId;
        bound = true;
        markDirty();
    }

    public boolean belongsTo(int controllerX, int controllerY, int controllerZ, long round) {
        return atOriginalPosition() && this.controllerX == controllerX
            && this.controllerY == controllerY
            && this.controllerZ == controllerZ
            && this.round == round;
    }

    public void checkOwnership(BlockLifeGeneratorCell block) {
        if (worldObj == null || worldObj.isRemote) return;
        if (!atOriginalPosition()) {
            worldObj.setBlockToAir(xCoord, yCoord, zCoord);
            return;
        }
        if (!worldObj.getChunkProvider()
            .chunkExists(controllerX >> 4, controllerZ >> 4)) {
            worldObj.scheduleBlockUpdate(xCoord, yCoord, zCoord, block, CHUNK_RECHECK_TICKS);
            return;
        }

        if (!(worldObj.getTileEntity(controllerX, controllerY, controllerZ) instanceof IGregTechTileEntity base)
            || !(base.getMetaTileEntity() instanceof LifeGeneratorController controller)
            || !controller.ownsCell(xCoord, yCoord, zCoord, round)) {
            worldObj.setBlockToAir(xCoord, yCoord, zCoord);
        }
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        bound = tag.hasKey(ROUND_TAG, Constants.NBT.TAG_LONG);
        if (!bound) return;

        round = tag.getLong(ROUND_TAG);
        controllerX = tag.getInteger("ControllerX");
        controllerY = tag.getInteger("ControllerY");
        controllerZ = tag.getInteger("ControllerZ");
        originalX = tag.getInteger("OriginalX");
        originalY = tag.getInteger("OriginalY");
        originalZ = tag.getInteger("OriginalZ");
        dimension = tag.getInteger("Dimension");
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        if (!bound) return;

        tag.setLong(ROUND_TAG, round);
        tag.setInteger("ControllerX", controllerX);
        tag.setInteger("ControllerY", controllerY);
        tag.setInteger("ControllerZ", controllerZ);
        tag.setInteger("OriginalX", originalX);
        tag.setInteger("OriginalY", originalY);
        tag.setInteger("OriginalZ", originalZ);
        tag.setInteger("Dimension", dimension);
    }

    private boolean atOriginalPosition() {
        return bound && !isInvalid()
            && worldObj != null
            && dimension == worldObj.provider.dimensionId
            && xCoord == originalX
            && yCoord == originalY
            && zCoord == originalZ;
    }
}
