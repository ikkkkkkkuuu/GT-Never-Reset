package com.xyp.gtneverreset.common.block.blocks.item;

import net.minecraft.block.Block;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public final class ItemBlockNitrobenzeneNitrogenCasing extends ItemBlock {

    public ItemBlockNitrobenzeneNitrogenCasing(Block block) {
        super(block);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getColorFromItemStack(ItemStack stack, int renderPass) {
        return field_150939_a.getRenderColor(stack.getItemDamage());
    }
}
