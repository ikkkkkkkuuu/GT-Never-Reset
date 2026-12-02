package com.xyp.gtneverreset.common.block.blocks.beyondthestars.nuclear;

import net.minecraft.block.Block;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.util.IIcon;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.client.GTNRCreativeTabs;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** One segment of a fuel pillar. The controller records fuel and changes the metadata for display. */
public class BlockReactorFuelColumn extends Block {

    public static final int META_EMPTY = 0;
    public static final int META_FUELED = 1;

    private static final String TEXTURE = GTNeverReset.MODID + ":beyond_the_stars/reactorFuelColumn";

    @SideOnly(Side.CLIENT)
    private IIcon sideIcon;
    @SideOnly(Side.CLIENT)
    private IIcon sideFueledIcon;
    @SideOnly(Side.CLIENT)
    private IIcon topIcon;

    public BlockReactorFuelColumn() {
        super(Material.iron);
        setHardness(5.0F);
        setResistance(10.0F);
        setStepSound(soundTypeMetal);
        // @formatter:off
        // #tr tile.gtneverreset.beyond_the_stars.reactorFuelColumn.name
        // # Reactor Fuel Pillar Frame
        // # zh_CN 反应堆燃料柱框架
        // #tr tile.gtneverreset.beyond_the_stars.reactorFuelColumn.tooltip
        // # Holds fuel rods inside the §fReactor Silo§7.\nStack §f8§7 high; the §fRod Input Bus§7 feeds it.\n§cBreaking a fuelled frame ejects its rods.§7
        // # zh_CN 容纳§f反应堆竖井§7内的燃料棒。\n堆叠 §f8§7 格高，由§f燃料棒输入总线§7供料。\n§c破坏装有燃料的框架会弹出燃料棒。§7
        // @formatter:on
        setBlockName(GTNeverReset.MODID + ".beyond_the_stars.reactorFuelColumn");
        setBlockTextureName(TEXTURE + "Side");
        setCreativeTab(GTNRCreativeTabs.BLOCKS);
    }

    @Override
    public int damageDropped(int meta) {
        return META_EMPTY;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void registerBlockIcons(IIconRegister register) {
        sideIcon = register.registerIcon(TEXTURE + "Side");
        sideFueledIcon = register.registerIcon(TEXTURE + "SideFueled");
        topIcon = register.registerIcon(TEXTURE + "Top");
    }

    @Override
    @SideOnly(Side.CLIENT)
    public IIcon getIcon(int side, int meta) {
        if (side == 0 || side == 1) return topIcon;
        return meta == META_FUELED ? sideFueledIcon : sideIcon;
    }
}
