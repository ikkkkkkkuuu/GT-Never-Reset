package com.xyp.gtneverreset.common.block.blocks.item;

import net.minecraft.block.Block;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.block.blocks.BlockGroupedCasings;
import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;

public final class ItemBlockGroupedCasings extends ItemBlock {

    public ItemBlockGroupedCasings(Block block) {
        super(block);
        setHasSubtypes(true);
    }

    @Override
    public int getMetadata(int damage) {
        return field_150939_a.damageDropped(damage);
    }

    @Override
    public String getUnlocalizedName(ItemStack stack) {
        Variant variant = BlockGroupedCasings.variantForMetadata(stack.getItemDamage());
        return variant == null ? super.getUnlocalizedName(stack)
            : variant.legacyBlock()
                .getUnlocalizedName();
    }
}
