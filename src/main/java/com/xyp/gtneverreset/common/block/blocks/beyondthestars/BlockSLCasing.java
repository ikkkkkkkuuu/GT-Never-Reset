package com.xyp.gtneverreset.common.block.blocks.beyondthestars;

import net.minecraft.block.material.Material;

/**
 * SINGULARITY LADDER: {@code slCasing}, the Kerr and Eye-band structure casings
 * (singularity-ladder-build.md §1.2, Contract additions FC-1/FC-2).
 * <p>
 * Metas 0 (Containment Deck Plating) and 9 (Eye Shell Casing) are HOLES: I ruled
 * (2026-10-12) that the existing Eye of Harmony and Black Hole Compressor blocks play every role
 * they can, and the deck and the shell are such roles. The numbers stay reserved.
 */
public class BlockSLCasing extends BlockSLMeta {

    /** Retired: the Eye plinth is TecTech's Reinforced Temporal Structure Casing. */
    public static final int DECK_HOLE = 0;
    public static final int MIRROR = 1;
    public static final int MIRROR_BACKING = 2;
    public static final int INJECTOR_MK1 = 3;
    public static final int INJECTOR_MK2 = 4;
    public static final int INJECTOR_MK3 = 5;
    public static final int FIELD_COIL = 6;
    public static final int QUADRUPOLE = 7;
    public static final int BEAM_DUMP = 8;
    /** Retired: the Eye shell is TecTech's Reinforced Spatial Structure Casing. */
    public static final int EYE_SHELL_HOLE = 9;
    public static final int BEAM_BAND = 10;
    public static final int JET_CRESCENT = 11;
    public static final int GALACTIC_SHELL = 12;
    public static final int BASTION = 13;
    public static final int CASIMIR = 14;
    public static final int EXTRACTION = 15;

    static final String[] TEXTURES = { null, // 0 hole (deck)
        "sl_mirror", // 1
        "sl_mirrorback", // 2
        "sl_injector_mk1", // 3
        "sl_injector_mk2", // 4
        "sl_injector_mk3", // 5
        "sl_coil", // 6
        "sl_quad", // 7
        "sl_dump", // 8
        null, // 9 hole (eye shell)
        "sl_ring2", // 10
        "sl_ring3", // 11
        "sl_galactic", // 12
        "sl_bastion", // 13
        "sl_casimir", // 14
        "sl_extraction", // 15
    };

    public BlockSLCasing() {
        // @formatter:off
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.1.name
        // # Superradiant Mirror Casing
        // # zh_CN 超辐射镜面外壳
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.1.tooltip
        // # Mirror wall of the §fKerr Ergosphere Engine§7 (inner and outer)\nand the face of the §fConduit Mirror§7.\n§8Assembler, 2 a craft.
        // # zh_CN §f克尔能层引擎§7内外两侧的镜壁。\n也是§f导管反射镜§7的反射面。\n§8组装机制作，一次产出 2 个。
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.2.name
        // # Mirror Backing Casing
        // # zh_CN 镜面背衬外壳
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.2.tooltip
        // # Backs every mirror wall of the §fKerr Ergosphere Engine§7.\n§8Assembler, 2 a craft. Superradiant Mirrors are made from it.
        // # zh_CN 为§f克尔能层引擎§7的所有镜壁提供背衬。\n§8组装机制作，一次产出 2 个。用于制造超辐射镜面外壳。
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.3.name
        // # Bolt Injector Rail (Mk I)
        // # zh_CN 螺栓注入轨（Mk I）
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.3.tooltip
        // # One of the §fKerr Ergosphere Engine§7's §f8§7 bolt injector rails.\nThe lowest rail in the cage caps the bolt feed:\nMk I §f4§7, Mk II §f8§7, Mk III §f16§7 bolts a tick.\n§8Assembler.
        // # zh_CN §f克尔能层引擎§7的 §f8§7 条螺栓注入轨之一。\n笼体中等级最低的注入轨决定供给上限：\nMk I 每刻 §f4§7 枚，Mk II §f8§7 枚，Mk III §f16§7 枚。\n§8组装机制作。
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.4.name
        // # Bolt Injector Rail (Mk II)
        // # zh_CN 螺栓注入轨（Mk II）
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.4.tooltip
        // # One of the §fKerr Ergosphere Engine§7's §f8§7 bolt injector rails.\nThe lowest rail in the cage caps the bolt feed:\nMk I §f4§7, Mk II §f8§7, Mk III §f16§7 bolts a tick.\n§8Assembler, from a Mk I rail.
        // # zh_CN §f克尔能层引擎§7的 §f8§7 条螺栓注入轨之一。\n笼体中等级最低的注入轨决定供给上限：\nMk I 每刻 §f4§7 枚，Mk II §f8§7 枚，Mk III §f16§7 枚。\n§8由 Mk I 注入轨在组装机中升级。
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.5.name
        // # Bolt Injector Rail (Mk III)
        // # zh_CN 螺栓注入轨（Mk III）
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.5.tooltip
        // # One of the §fKerr Ergosphere Engine§7's §f8§7 bolt injector rails.\nThe lowest rail in the cage caps the bolt feed:\nMk I §f4§7, Mk II §f8§7, Mk III §f16§7 bolts a tick.\n§8Assembler, from a Mk II rail.
        // # zh_CN §f克尔能层引擎§7的 §f8§7 条螺栓注入轨之一。\n笼体中等级最低的注入轨决定供给上限：\nMk I 每刻 §f4§7 枚，Mk II §f8§7 枚，Mk III §f16§7 枚。\n§8由 Mk II 注入轨在组装机中升级。
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.6.name
        // # Ergosphere Field Coil
        // # zh_CN 能层场线圈
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.6.tooltip
        // # Dome coils of the §fKerr Ergosphere Engine§7.\nAlso part of the §fBeam Focusing Quadrupole§7 and\nthe §fJet Crescent Casing§7.\n§8Assembler.
        // # zh_CN §f克尔能层引擎§7的穹顶线圈。\n也用于§f束流聚焦四极组件§7和§f喷流弧带外壳§7。\n§8组装机制作。
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.7.name
        // # Beam Focusing Quadrupole
        // # zh_CN 束流聚焦四极组件
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.7.tooltip
        // # Rings round the §fKerr Ergosphere Engine§7's injector rails\nand its beamline.\n§8Assembler, 4 a craft.
        // # zh_CN 环绕§f克尔能层引擎§7的注入轨与束流通道。\n§8组装机制作，一次产出 4 个。
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.8.name
        // # Beam Dump
        // # zh_CN 束流吸收器
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.8.tooltip
        // # Where the §fKerr Ergosphere Engine§7's spent beam ends\n(the dump arc).\n§8Assembler.
        // # zh_CN 位于§f克尔能层引擎§7的吸收弧，用于接收末端束流。\n§8组装机制作。
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.10.name
        // # Beam Band Casing
        // # zh_CN 束流环带外壳
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.10.tooltip
        // # §fEye of Harmony§7 T2 beam band (projector stack §f2§7).\n§8Condensate Assembler, 32 a craft.
        // # zh_CN §f和谐之眼§7 T2 的束流环带（投影仪堆叠 §f2§7）。\n§8凝聚态组装机制作，一次产出 32 个。
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.11.name
        // # Jet Crescent Casing
        // # zh_CN 喷流弧带外壳
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.11.tooltip
        // # §fEye of Harmony§7 T3 jet crescent (projector stack §f3§7).\n§8Condensate Assembler, 32 a craft.
        // # zh_CN §f和谐之眼§7 T3 的喷流弧带（投影仪堆叠 §f3§7）。\n§8凝聚态组装机制作，一次产出 32 个。
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.12.name
        // # Galactic Shell Plating
        // # zh_CN 星系壳体覆板
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.12.tooltip
        // # §fEye of Harmony§7: T4 spiral arms, T5 second arms, T6 rim.\nAlso the §fHomogeny§7 T2 stirring ring.\n§8Assembler, 16 a craft (with Hyperdense Stellar Mixture),\n§8or Condensate Assembler, 64 a craft, with White Dwarf Matter.
        // # zh_CN §f和谐之眼§7 T4 的旋臂、T5 的第二组旋臂和 T6 的外缘。\n也用于§f恒星均质机§7 T2 的搅拌环。\n§8组装机使用超致密恒星混合物制作，一次产出 16 个。\n§8凝聚态组装机使用白矮星物质制作，一次产出 64 个。
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.13.name
        // # Bastion Plate
        // # zh_CN 堡垒板
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.13.tooltip
        // # §fKerr Ergosphere Engine§7 T2 reinforcement: hoops, band, struts.\nAlso the §fEye of Harmony§7's T7 rail and T8 shard halo,\nand the §fHomogeny§7's body at every tier.\n§8Condensate Assembler, 64 a craft.
        // # zh_CN §f克尔能层引擎§7 T2 的加固材料，用于箍环、环带和支柱。\n也用于§f和谐之眼§7的 T7 轨道和 T8 碎片晕，\n以及各阶§f恒星均质机§7的主体。\n§8凝聚态组装机制作，一次产出 64 个。
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.14.name
        // # Casimir Plate
        // # zh_CN 卡西米尔板
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.14.tooltip
        // # Spacetime-flat plating that lines every burst path.\nKerr T2, the Eye's T7 rail trim, the Homogeny T3 ring,\nQuasar Engine jet ports, every conduit throat lining.\n§8Condensate Assembler, 16 a craft.
        // # zh_CN 用于各条伽马暴通道内壁的时空平整覆板。\n用于克尔能层引擎 T2、和谐之眼 T7 轨道边缘、恒星均质机 T3 外环、\n类星体发动机喷流口和各段导管喉管内壁。\n§8凝聚态组装机制作，一次产出 16 个。
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.15.name
        // # Ergosphere Extraction Casing
        // # zh_CN 能层提取外壳
        // #tr tile.gtneverreset.beyond_the_stars.slCasing.15.tooltip
        // # Shell of the §fKerr Extractor Module§7.\nIts item bus sockets fall back to it.\n§8Assembler, 2 a craft.
        // # zh_CN §f克尔提取模块§7的外壳。\n物品总线仓位可用此外壳填补。\n§8组装机制作，一次产出 2 个。
        // @formatter:on
        super(Material.iron, "slCasing", TEXTURES);
    }
}
