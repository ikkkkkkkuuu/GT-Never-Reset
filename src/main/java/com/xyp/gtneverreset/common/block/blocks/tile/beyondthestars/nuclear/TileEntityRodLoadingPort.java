package com.xyp.gtneverreset.common.block.blocks.tile.beyondthestars.nuclear;

import java.util.Arrays;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItems;

public class TileEntityRodLoadingPort extends TileEntity implements IInventory {

    public static final int SLOTS = 4;

    private final ItemStack[] slots = new ItemStack[SLOTS];

    @Override
    public boolean canUpdate() {
        return false;
    }

    @Override
    public boolean shouldRefresh(Block oldBlock, Block newBlock, int oldMeta, int newMeta, World world, int x, int y,
        int z) {
        return oldBlock != newBlock;
    }

    public static boolean isFuelRod(ItemStack stack) {
        if (stack == null) return false;
        final Item item = stack.getItem();
        return item == BTSItems.fuelRodUranium || item == BTSItems.fuelRodMox
            || item == BTSItems.fuelRodThoriumBonded
            || item == BTSItems.fuelRodNaqBonded;
    }

    /** Consumes as many rods from the supplied stack as the buffer can hold. */
    public void insertRods(ItemStack stack) {
        if (!isFuelRod(stack)) return;

        final int maxPerSlot = Math.min(getInventoryStackLimit(), stack.getMaxStackSize());
        for (int slot = 0; slot < SLOTS && stack.stackSize > 0; slot++) {
            final ItemStack existing = getStackInSlot(slot);
            if (existing == null) {
                setInventorySlotContents(slot, stack.splitStack(Math.min(stack.stackSize, maxPerSlot)));
            } else if (existing.isItemEqual(stack) && ItemStack.areItemStackTagsEqual(existing, stack)
                && existing.stackSize < maxPerSlot) {
                    final int move = Math.min(stack.stackSize, maxPerSlot - existing.stackSize);
                    existing.stackSize += move;
                    stack.stackSize -= move;
                    markDirty();
                }
        }
    }

    /** Non-rod stacks stay in the buffer until removed via automation or broken out. */
    public ItemStack takeOneRod() {
        for (int i = 0; i < SLOTS; i++) {
            if (isFuelRod(slots[i]) && slots[i].stackSize > 0) {
                return decrStackSize(i, 1);
            }
        }
        return null;
    }

    @Override
    public int getSizeInventory() {
        return SLOTS;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return slots[slot];
    }

    @Override
    public ItemStack decrStackSize(int slot, int amount) {
        final ItemStack stack = slots[slot];
        if (stack == null) return null;
        if (stack.stackSize <= amount) return getStackInSlotOnClosing(slot);

        final ItemStack split = stack.splitStack(amount);
        markDirty();
        return split;
    }

    @Override
    public ItemStack getStackInSlotOnClosing(int slot) {
        final ItemStack stack = slots[slot];
        if (stack != null) setInventorySlotContents(slot, null);
        return stack;
    }

    @Override
    public void setInventorySlotContents(int slot, ItemStack stack) {
        slots[slot] = stack;
        markDirty();
    }

    @Override
    public String getInventoryName() {
        return "tile.gtneverreset.beyond_the_stars.rodLoadingPort.name";
    }

    @Override
    public boolean hasCustomInventoryName() {
        return false;
    }

    @Override
    public int getInventoryStackLimit() {
        return 64;
    }

    @Override
    public boolean isUseableByPlayer(EntityPlayer player) {
        return worldObj.getTileEntity(xCoord, yCoord, zCoord) == this
            && player.getDistanceSq(xCoord + 0.5, yCoord + 0.5, zCoord + 0.5) <= 64;
    }

    @Override
    public void openInventory() {}

    @Override
    public void closeInventory() {}

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return isFuelRod(stack);
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        final NBTTagList list = new NBTTagList();
        for (int i = 0; i < SLOTS; i++) {
            if (slots[i] == null) continue;
            final NBTTagCompound entry = new NBTTagCompound();
            entry.setByte("Slot", (byte) i);
            slots[i].writeToNBT(entry);
            list.appendTag(entry);
        }
        tag.setTag("Items", list);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        final NBTTagList list = tag.getTagList("Items", 10);
        Arrays.fill(slots, null);
        for (int i = 0; i < list.tagCount(); i++) {
            final NBTTagCompound entry = list.getCompoundTagAt(i);
            final int slot = entry.getByte("Slot");
            if (slot >= 0 && slot < SLOTS) {
                slots[slot] = ItemStack.loadItemStackFromNBT(entry);
            }
        }
    }
}
