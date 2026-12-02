package com.xyp.gtneverreset.common.block.blocks;

import java.util.List;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityQuasarHole;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.common.blocks.BlockRenderer;

/**
 * Invisible, non-colliding block carrying the Quasar Engine's black hole renderer.
 * Its owner places it and restores it if it is removed.
 */
public class BlockQuasarHole extends BlockRenderer<TileEntityQuasarHole> {

    // #tr gt.gtneverreset.quasarHole.name
    // # Quasar Black Hole
    // # zh_CN 类星体黑洞
    private static final String REGISTRY_NAME = GTNeverReset.MODID + ".quasarHole";

    public static BlockQuasarHole INSTANCE;

    private BlockQuasarHole() {
        super(REGISTRY_NAME, TileEntityQuasarHole::new);
    }

    public static void register() {
        INSTANCE = new BlockQuasarHole();
        GameRegistry.registerTileEntity(TileEntityQuasarHole.class, GTNeverReset.MODID + ":quasar_hole");
    }

    /** No item in NEI or the creative tab. */
    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("rawtypes")
    public void getSubBlocks(Item item, CreativeTabs tab, List list) {}
}
