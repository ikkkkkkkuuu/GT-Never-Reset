package com.xyp.gtneverreset.common.machine.hatch;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;

import com.cleanroommc.modularui.utils.item.ItemStackHandler;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.util.GTUtility;

final class MEInputCatalystInventory extends ItemStackHandler {

    static final int SLOT_COUNT = 9;

    private final Runnable contentsChanged;

    MEInputCatalystInventory(Runnable contentsChanged) {
        super(SLOT_COUNT);
        this.contentsChanged = contentsChanged;
    }

    @Override
    protected void onContentsChanged(int slot) {
        contentsChanged.run();
    }

    ItemStack recipeStack(int slot) {
        ItemStack stack = getStackInSlot(slot);
        // A zero-size copy satisfies GT catalyst matching without exposing the physical stack.
        return stack == null || stack.stackSize <= 0 ? null : GTUtility.copyAmount(0, stack);
    }

    void load(NBTTagCompound tag) {
        tag.setInteger("Size", SLOT_COUNT);
        deserializeNBT(tag);
    }

    void drop(IGregTechTileEntity tile) {
        if (!tile.isServerSide()) return;
        World world = tile.getWorld();
        for (int slot = 0; slot < SLOT_COUNT; slot++) {
            ItemStack stack = getStackInSlot(slot);
            if (stack == null) continue;
            setStackInSlot(slot, null);
            world.spawnEntityInWorld(
                new EntityItem(world, tile.getXCoord() + 0.5, tile.getYCoord() + 0.5, tile.getZCoord() + 0.5, stack));
        }
    }
}
