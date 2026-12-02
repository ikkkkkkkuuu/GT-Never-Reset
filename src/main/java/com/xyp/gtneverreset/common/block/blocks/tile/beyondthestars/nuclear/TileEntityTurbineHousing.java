package com.xyp.gtneverreset.common.block.blocks.tile.beyondthestars.nuclear;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItems;

/** Holds one rotor. Steam stages wear the item until it shatters at maximum damage. */
public class TileEntityTurbineHousing extends TileEntity {

    private ItemStack rotor;

    @Override
    public boolean canUpdate() {
        return false;
    }

    @Override
    public boolean shouldRefresh(Block oldBlock, Block newBlock, int oldMeta, int newMeta, World world, int x, int y,
        int z) {
        return oldBlock != newBlock;
    }

    public boolean hasRotor() {
        return rotor != null;
    }

    public int getRotorDamage() {
        return rotor == null ? -1 : rotor.getItemDamage();
    }

    /** Seats one rotor, leaving the caller's stack and the rotor's wear intact. */
    public boolean installRotor(ItemStack stack) {
        if (rotor != null || stack == null || stack.getItem() != BTSItems.turbineRotor || stack.stackSize < 1) {
            return false;
        }
        rotor = stack.copy();
        rotor.stackSize = 1;
        markDirty();
        return true;
    }

    public ItemStack extractRotor() {
        final ItemStack out = rotor;
        if (out != null) {
            rotor = null;
            markDirty();
        }
        return out;
    }

    public void damageRotor(int points) {
        if (rotor == null) return;
        rotor.setItemDamage(rotor.getItemDamage() + points);
        if (rotor.getItemDamage() >= rotor.getMaxDamage()) {
            rotor = null;
            if (worldObj != null) {
                worldObj.playSoundEffect(xCoord + 0.5, yCoord + 0.5, zCoord + 0.5, "random.break", 1.0F, 0.6F);
            }
        }
        markDirty();
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        if (rotor != null) {
            final NBTTagCompound rotorTag = new NBTTagCompound();
            rotor.writeToNBT(rotorTag);
            tag.setTag("Rotor", rotorTag);
        }
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        rotor = tag.hasKey("Rotor") ? ItemStack.loadItemStackFromNBT(tag.getCompoundTag("Rotor")) : null;
    }
}
