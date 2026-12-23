package com.xyp.gtneverreset.common.crafting.line;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;

/** Exact material identity. Stack amounts are always carried separately. */
public record LineMaterial(Object type, int damage, NBTTagCompound tag) {

    public static LineMaterial of(ItemStack stack) {
        return new LineMaterial(stack.getItem(), stack.getItemDamage(), stack.getTagCompound());
    }

    public static LineMaterial of(FluidStack stack) {
        return new LineMaterial(stack.getFluid(), 0, stack.tag);
    }

    public boolean fluid() {
        return type instanceof net.minecraftforge.fluids.Fluid;
    }

    public ItemStack itemStack() {
        ItemStack item = new ItemStack((net.minecraft.item.Item) type, 1, damage);
        if (tag != null) item.setTagCompound((NBTTagCompound) tag.copy());
        return item;
    }

    public FluidStack fluidStack() {
        return new FluidStack(
            (net.minecraftforge.fluids.Fluid) type,
            1,
            tag == null ? null : (NBTTagCompound) tag.copy());
    }
}
