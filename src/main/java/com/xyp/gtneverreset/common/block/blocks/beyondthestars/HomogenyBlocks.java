package com.xyp.gtneverreset.common.block.blocks.beyondthestars;

import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.block.blocks.beyondthestars.item.ItemBlockSL;

import cpw.mods.fml.common.registry.GameRegistry;

public final class HomogenyBlocks {

    public static BlockSLCasing3 slCasing3;

    private HomogenyBlocks() {}

    public static void register() {
        slCasing3 = new BlockSLCasing3();
        GameRegistry.registerBlock(slCasing3, ItemBlockSL.class, "bts_slCasing3");
    }

    public static ItemStack casing3(int meta, int count) {
        if (slCasing3 == null || !slCasing3.isValidMeta(meta)) {
            throw new IllegalArgumentException("unknown Homogeny casing metadata " + meta);
        }
        return new ItemStack(slCasing3, count, meta);
    }
}
