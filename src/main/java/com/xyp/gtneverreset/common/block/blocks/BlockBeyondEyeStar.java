package com.xyp.gtneverreset.common.block.blocks;

import java.util.List;

import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.item.Item;

import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityBeyondEyeStar;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.common.blocks.BlockRenderer;

/**
 * D-49 answer 3: the block that carries the Eye of Harmony's centre render ({@link TileEntityBeyondEyeStar}). GT's own
 * {@link BlockRenderer} (the Black Hole Compressor's render block: no collision, no selection box, unbreakable, no
 * drops, TESR only), registered by its constructor as {@code gtneverreset:gt.bts_eye_star}. Only an Eye
 * places it; it is never in NEI or a creative tab.
 */
public final class BlockBeyondEyeStar extends BlockRenderer<TileEntityBeyondEyeStar> {

    /** The one instance (null before preInit). */
    public static BlockBeyondEyeStar INSTANCE;

    private BlockBeyondEyeStar() {
        super("bts_eye_star", TileEntityBeyondEyeStar::new);
    }

    /** PreInit, from the content loader: the block (registered by GT's constructor) and its tile. */
    public static void register() {
        if (INSTANCE != null) return;
        INSTANCE = new BlockBeyondEyeStar();
        GameRegistry.registerTileEntity(TileEntityBeyondEyeStar.class, "gtneverreset:bts_eye_star");
    }

    /** No item in NEI or the creative tab: a render block is nothing a player should hold. */
    @Override
    @SideOnly(Side.CLIENT)
    @SuppressWarnings("rawtypes")
    public void getSubBlocks(Item item, CreativeTabs tab, List list) {}
}
