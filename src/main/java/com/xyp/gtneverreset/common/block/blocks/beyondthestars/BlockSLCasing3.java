package com.xyp.gtneverreset.common.block.blocks.beyondthestars;

import net.minecraft.block.material.Material;
import net.minecraft.world.IBlockAccess;

public final class BlockSLCasing3 extends BlockSLMeta {

    public static final int STIRRING_BAND = 0;
    public static final int SHEAR_HELIX = 1;
    public static final int FEED_VESSEL = 2;
    public static final int VORTEX_INLET = 3;
    public static final int REGION_CRYSTAL = 5;
    public static final int ETERNITY_SHELL = 10;
    private static final int CRYSTAL_LIGHT = 9;

    public BlockSLCasing3() {
        super(Material.iron, "slCasing3", textures());
    }

    @Override
    public int getLightValue(IBlockAccess world, int x, int y, int z) {
        return world.getBlock(x, y, z) == this && world.getBlockMetadata(x, y, z) == REGION_CRYSTAL ? CRYSTAL_LIGHT
            : super.getLightValue(world, x, y, z);
    }

    private static String[] textures() {
        final String[] textures = new String[ETERNITY_SHELL + 1];
        // @formatter:off
        // #tr tile.gtneverreset.beyond_the_stars.slCasing3.0.name
        // # Stirring Band Casing
        // # zh_CN 搅拌带外壳
        // #tr tile.gtneverreset.beyond_the_stars.slCasing3.0.tooltip
        // # §fHomogeny§7 T1: the volute and its discharge throat.\n§8Condensate Assembler.
        // # zh_CN §f恒星均质机§7 T1：涡壳及其排料口。\n§8由凝聚态组装机制造。
        textures[STIRRING_BAND] = "sl_stir";
        // #tr tile.gtneverreset.beyond_the_stars.slCasing3.1.name
        // # Shear Helix Coil
        // # zh_CN 剪切螺旋线圈
        // #tr tile.gtneverreset.beyond_the_stars.slCasing3.1.tooltip
        // # §fHomogeny§7 T1: the helix round the mixing column.\n§8Condensate Assembler.
        // # zh_CN §f恒星均质机§7 T1：环绕混合柱的螺旋线圈。\n§8由凝聚态组装机制造。
        textures[SHEAR_HELIX] = "sl_helix";
        // #tr tile.gtneverreset.beyond_the_stars.slCasing3.2.name
        // # Feed Vessel Casing
        // # zh_CN 供料罐外壳
        // #tr tile.gtneverreset.beyond_the_stars.slCasing3.2.tooltip
        // # §fHomogeny§7 T1/T2: the six feed vessels.\nEach vessel's top takes one §fInput Hatch§7.\n§8Condensate Assembler.
        // # zh_CN §f恒星均质机§7 T1/T2：六个供料罐。\n每个罐顶可装一个§f液体输入仓§7。\n§8由凝聚态组装机制造。
        textures[FEED_VESSEL] = "sl_vessel";
        // #tr tile.gtneverreset.beyond_the_stars.slCasing3.3.name
        // # Vortex Inlet
        // # zh_CN 涡流入口
        // #tr tile.gtneverreset.beyond_the_stars.slCasing3.3.tooltip
        // # §fHomogeny§7 T1/T2: the pipes from each feed vessel\ninto the volute.\n§8Condensate Assembler.
        // # zh_CN §f恒星均质机§7 T1/T2：从各供料罐通向涡壳的管道。\n§8由凝聚态组装机制造。
        textures[VORTEX_INLET] = "sl_inlet";
        // #tr tile.gtneverreset.beyond_the_stars.slCasing3.5.name
        // # Region Crystal
        // # zh_CN 域晶体
        // #tr tile.gtneverreset.beyond_the_stars.slCasing3.5.tooltip
        // # A glowing crystal: §fReality Diffraction§7's six blades,\n§fReality Refab§7's receivers and focus, the Homogeny T3 tail tip.\n§8Condensate Assembler.
        // # zh_CN 发光晶体：用于§f现实衍射机§7的六片叶片、\n§f现实重构机§7的接收器与焦点，以及恒星均质机 T3 的尾端。\n§8由凝聚态组装机制造。
        textures[REGION_CRYSTAL] = "sl_region";
        // #tr tile.gtneverreset.beyond_the_stars.slCasing3.10.name
        // # Eternity Shell Casing
        // # zh_CN 永恒外壳
        // #tr tile.gtneverreset.beyond_the_stars.slCasing3.10.tooltip
        // # §fHomogeny§7 T3: the tilted outer ring and its tail.\n§8Condensate Assembler.
        // # zh_CN §f恒星均质机§7 T3：倾斜外环及其尾部。\n§8由凝聚态组装机制造。
        textures[ETERNITY_SHELL] = "sl_eternity";
        // @formatter:on
        return textures;
    }
}
