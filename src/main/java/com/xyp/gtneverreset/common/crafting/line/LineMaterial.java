package com.xyp.gtneverreset.common.crafting.line;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;

import gregtech.api.enums.OrePrefixes;
import gregtech.api.util.GTOreDictUnificator;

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

    /** Compare the process inputs without NBT. Deliver the original stack, including its tag. */
    public Object inputKey() {
        if (fluid()) return fluidStack().getUnlocalizedName();
        var association = GTOreDictUnificator.getAssociation(new ItemStack((net.minecraft.item.Item) type, 1, damage));
        if (association != null && association.mPrefix == OrePrefixes.circuit && association.mMaterial != null)
            return association.mMaterial.mMaterial;
        return tag == null ? this : new LineMaterial(type, damage, null);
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
