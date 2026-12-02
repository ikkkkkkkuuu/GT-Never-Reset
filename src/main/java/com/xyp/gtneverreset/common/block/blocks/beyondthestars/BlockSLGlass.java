package com.xyp.gtneverreset.common.block.blocks.beyondthestars;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.world.IBlockAccess;

import com.xyp.gtneverreset.GTNeverReset;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.util.GlassTier;

/** Magnetar-reinforced borosilicate glass in GT glass tier UXV. */
public class BlockSLGlass extends BlockSLMeta {

    public static final int MAGNETAR_UXV = 0;

    private static final String[] TEXTURES = { "sl_glass_magnetar" };

    public BlockSLGlass() {
        // @formatter:off
        // #tr tile.gtneverreset.beyond_the_stars.slGlass.0.name
        // # Magnetar-Reinforced Borosilicate Glass
        // # zh_CN 磁星强化硼硅玻璃
        // #tr tile.gtneverreset.beyond_the_stars.slGlass.0.tooltip
        // # Glass tier §4§l§nUXV§7 for multiblocks that check their glass.\nMade with Magnetar Matter (§f36 L§7 a block).
        // # zh_CN 用于要求玻璃等级的多方块结构，玻璃等级为 §4§l§nUXV§7。\n使用磁星物质制造（每块 §f36 L§7）。
        // @formatter:on
        super(Material.glass, "slGlass", TEXTURES);
        setStepSound(soundTypeGlass);
        setLightOpacity(0);
    }

    /** Register the glass as an alternative in the UXV tier. */
    public void registerGlassTiers() {
        try {
            GlassTier.addCustomGlass(this, MAGNETAR_UXV, 13, 1);
        } catch (RuntimeException failed) {
            GTNeverReset.LOG.error("[BTS] slGlass: could not register the magnetar glass tier", failed);
        }
    }

    @Override
    public boolean isOpaqueCube() {
        return false;
    }

    @Override
    public boolean renderAsNormalBlock() {
        return false;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public int getRenderBlockPass() {
        return 1;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public boolean shouldSideBeRendered(IBlockAccess world, int x, int y, int z, int side) {
        final Block neighbour = world.getBlock(x, y, z);
        return neighbour != this && super.shouldSideBeRendered(world, x, y, z, side);
    }
}
