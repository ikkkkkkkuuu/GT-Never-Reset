package com.xyp.gtneverreset.common.block.blocks.item;

import net.minecraft.block.Block;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.block.blocks.BlockMaterialCasings;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public final class ItemBlockMaterialCasings extends ItemBlock {

    private final BlockMaterialCasings casings;

    public ItemBlockMaterialCasings(Block block) {
        super(block);
        casings = (BlockMaterialCasings) block;
        setHasSubtypes(casings.hasMultipleVariants());
    }

    @Override
    public int getMetadata(int damage) {
        return casings.damageDropped(damage);
    }

    @Override
    public String getUnlocalizedName(ItemStack stack) {
        return casings.getUnlocalizedName(stack.getItemDamage());
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getColorFromItemStack(ItemStack stack, int renderPass) {
        return casings.getRenderColor(stack.getItemDamage());
    }
}
