package com.xyp.gtneverreset.common.item.items.beyondthestars;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

public final class SLP5Items {

    /** 1.25 EeV (1.25e9 GeV) per pellet: the primer, the core of the Ergomatter pellet. */
    public static Item gatedPelletMagnetar;
    /** 5 EeV per pellet: the core of the Superdense pellet. */
    public static Item gatedPelletErgomatter;
    /** 20 EeV per pellet, 40 % of the GZK limit: T9's working fuel. */
    public static Item gatedPelletSuperdense;

    /** Pellet Injector Hatch barrel, 4 pellets a second. */
    public static Item injectorBarrelMk1;
    /** 8 pellets a second. */
    public static Item injectorBarrelMk2;
    /** 16 pellets a second. */
    public static Item injectorBarrelMk3;

    /** Eye T8 -> T9 core (The Infall), held in escrow. */
    public static Item attractorSeedCore;
    /** Eye T9 target: the Great Attractor. */
    public static Item starChartAttractor;

    /** 144 L of Attractor Dark Matter, solidified. */
    public static Item attractorDarkMatterPlate;
    /** Nine plates, pressed. */
    public static Item attractorDarkMatterDensePlate;

    /** GeV per pellet by grade 1..3 (index 0 unused). The numbers of record: p5-t9-t10.md §3.2. */
    public static final double[] PELLET_GEV = { 0.0, 1.25e9, 5.0e9, 2.0e10 };
    /** Pellets per second by barrel Mk 1..3 (index 0 unused): §3.3. */
    public static final int[] BARREL_RATE = { 0, 4, 8, 16 };
    /** The GZK limit in GeV (5e10): the tooltip compares the top grade with it. */
    public static final double GZK_LIMIT_GEV = 5.0e10;

    private SLP5Items() {}

    public static void register() {
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.gatedPelletMagnetar.name
        // # Gated Pellet (Magnetar)
        // # zh_CN 门控弹丸（磁星）
        // #tr item.gtneverreset.beyond_the_stars.gatedPelletMagnetar.tooltip
        // # §b1.25 EeV§7 a pellet: a primer, too weak to hold a flow alone.\nThe core of the Ergomatter pellet.
        // # zh_CN 每枚 §b1.25 EeV§7。用于起始注入，单独使用无法维持星系流。\n用于制造能层物质弹丸的弹芯。
        // #tr item.gtneverreset.beyond_the_stars.gatedPelletMagnetar.tooltip.shift
        // # Fired by the §fPellet Injector Hatch§7 into §fEye of Harmony§7 T9.\nHolds an Attractor only from a §fMk III§7 barrel, at hold rating §f0§7.\n§8Kerr Compressor Module (Kerr T2), §f16§8 a craft: 72 L Magnetar\n§8Matter, 1,000 L Degenerate Stellar Mixture, 2 Casimir Plates.
        // # zh_CN 由§f弹丸注入仓§7向§f和谐之眼§7 T9 发射。\n只能用 §fMk III§7 炮管维持巨引源，束缚等级为 §f0§7。\n§8克尔压缩模块（克尔 T2）制作，一次产出 §f16§8 枚，\n§8消耗 72 L 磁星物质、1,000 L 简并恒星混合物和 2 块卡西米尔板。
        // @formatter:on
        gatedPelletMagnetar = SLItems.defineWithTooltip("gatedPelletMagnetar");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.gatedPelletErgomatter.name
        // # Gated Pellet (Ergomatter)
        // # zh_CN 门控弹丸（能层物质）
        // #tr item.gtneverreset.beyond_the_stars.gatedPelletErgomatter.tooltip
        // # §b5 EeV§7 a pellet. The core of the Superdense pellet.\nHolds a T9 from a §fMk II§7 or §fMk III§7 barrel.
        // # zh_CN 每枚 §b5 EeV§7，用于制造超致密弹丸的弹芯。\n搭配 §fMk II§7 或 §fMk III§7 炮管可维持 T9。
        // #tr item.gtneverreset.beyond_the_stars.gatedPelletErgomatter.tooltip.shift
        // # Mk I: hold rating §f0§7 (every Galactic Flow is let pass).\nMk II: rating §f8§7. Mk III: rating §f12§7.\n§8Kerr Compressor Module, §f16§8 a craft: 4 Magnetar pellets\n§8and 1,000 L Ergomatter.
        // # zh_CN Mk I：束缚等级 §f0§7（放行所有星系流）。\nMk II：等级 §f8§7。Mk III：等级 §f12§7。\n§8克尔压缩模块制作，一次产出 §f16§8 枚，消耗 4 枚磁星弹丸和 1,000 L 能层物质。
        // @formatter:on
        gatedPelletErgomatter = SLItems.defineWithTooltip("gatedPelletErgomatter");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.gatedPelletSuperdense.name
        // # Gated Pellet (Superdense)
        // # zh_CN 门控弹丸（超致密能层物质）
        // #tr item.gtneverreset.beyond_the_stars.gatedPelletSuperdense.tooltip
        // # §b20 EeV§7 a pellet, §f40 %%§7 of the GZK limit.\nT9's working fuel: a §fMk I§7 barrel holds every flow.
        // # zh_CN 每枚 §b20 EeV§7，为 GZK 极限的 §f40 %%§7。\nT9 的运行燃料，仅用 §fMk I§7 炮管便可束缚所有星系流。
        // #tr item.gtneverreset.beyond_the_stars.gatedPelletSuperdense.tooltip.shift
        // # It carries T6, T7 and T8 matter: 9 L Superdense\nErgomatter, 15.6 L Ergomatter and 0.28 L Magnetar Matter.\nA standard T9 fires about §f2,000§7 an hour.\nThe GZK limit (§f50 EeV§7) is where real cosmic rays start\nlosing energy to the microwave background.\n§8Kerr Compressor Module, §f16§8 a craft: 4 Ergomatter pellets\n§8and 144 L Superdense Ergomatter.
        // # zh_CN 每枚含有 T6、T7 和 T8 的产物：9 L 超致密能层物质、\n15.6 L 能层物质和 0.28 L 磁星物质。\n标准 T9 每小时约发射 §f2,000§7 枚。\n达到 GZK 极限（§f50 EeV§7）后，宇宙射线与微波背景相互作用并损失能量。\n§8克尔压缩模块制作，一次产出 §f16§8 枚，消耗 4 枚能层物质弹丸和 144 L 超致密能层物质。
        // @formatter:on
        gatedPelletSuperdense = SLItems.defineWithTooltip("gatedPelletSuperdense");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.injectorBarrelMk1.name
        // # Injector Barrel Mk I
        // # zh_CN 注入器炮管 Mk I
        // #tr item.gtneverreset.beyond_the_stars.injectorBarrelMk1.tooltip
        // # Sits in the §fPellet Injector Hatch§7: fires up to\n§f4§7 pellets a second.
        // # zh_CN 安装在§f弹丸注入仓§7中，每秒最多发射 §f4§7 枚弹丸。
        // #tr item.gtneverreset.beyond_the_stars.injectorBarrelMk1.tooltip.shift
        // # Hold rating = floor(4 x (rate x GeV / 1e10 - 2)), 0 to 12.\nSuperdense pellets on Mk I: rating §f12§7.\n§8Condensate Assembler (§4§l§nUXV§8).
        // # zh_CN 束缚等级 = 向下取整（4 ×（射速 × GeV / 1e10 − 2）），范围为 0 至 12。\nMk I 发射超致密弹丸时，等级为 §f12§7。\n§8凝聚态组装机（§4§l§nUXV§8）制作。
        // @formatter:on
        injectorBarrelMk1 = SLItems.defineWithTooltip("injectorBarrelMk1")
            .setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.injectorBarrelMk2.name
        // # Injector Barrel Mk II
        // # zh_CN 注入器炮管 Mk II
        // #tr item.gtneverreset.beyond_the_stars.injectorBarrelMk2.tooltip
        // # Sits in the §fPellet Injector Hatch§7: fires up to\n§f8§7 pellets a second.
        // # zh_CN 安装在§f弹丸注入仓§7中，每秒最多发射 §f8§7 枚弹丸。
        // #tr item.gtneverreset.beyond_the_stars.injectorBarrelMk2.tooltip.shift
        // # Ergomatter pellets on Mk II: hold rating §f8§7.\n§8Condensate Assembler (§4§l§nUXV§8), from 4 Mk I barrels and\n§8Entangled Antipolarization Agent.
        // # zh_CN Mk II 发射能层物质弹丸时，束缚等级为 §f8§7。\n§8凝聚态组装机（§4§l§nUXV§8）制作，消耗 4 根 Mk I 炮管及纠缠反极化剂。
        // @formatter:on
        injectorBarrelMk2 = SLItems.defineWithTooltip("injectorBarrelMk2")
            .setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.injectorBarrelMk3.name
        // # Injector Barrel Mk III
        // # zh_CN 注入器炮管 Mk III
        // #tr item.gtneverreset.beyond_the_stars.injectorBarrelMk3.tooltip
        // # Sits in the §fPellet Injector Hatch§7: fires up to\n§f16§7 pellets a second.
        // # zh_CN 安装在§f弹丸注入仓§7中，每秒最多发射 §f16§7 枚弹丸。
        // #tr item.gtneverreset.beyond_the_stars.injectorBarrelMk3.tooltip.shift
        // # The only barrel that lights a T9 on Magnetar pellets.\n§8Assembly Line (§4§l§nUXV§8), from 4 Mk II barrels and\n§8Superdense Ergomatter.
        // # zh_CN 唯一可用磁星弹丸启动 T9 的炮管。\n§8装配线（§4§l§nUXV§8）制作，消耗 4 根 Mk II 炮管及超致密能层物质。
        // @formatter:on
        injectorBarrelMk3 = SLItems.defineWithTooltip("injectorBarrelMk3")
            .setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.attractorSeedCore.name
        // # Attractor Seed Core
        // # zh_CN 巨引源种子核心
        // #tr item.gtneverreset.beyond_the_stars.attractorSeedCore.tooltip
        // # §fEye of Harmony§7 T8 to T9 (The Infall).\nRight-click the controller to put it in escrow.\nConsumed only if The Infall succeeds.
        // # zh_CN §f和谐之眼§7 T8 升 T9 用的核心（坠入跃迁）。\n右击控制器暂存核心。\n坠入跃迁成功后才会消耗。
        // #tr item.gtneverreset.beyond_the_stars.attractorSeedCore.tooltip.shift
        // # First the Deep Link: §e24 Bu/t§7 (§e2.4e14 EU/t§7) into the Eye\nfor §f30§7 minutes, the beam test-fired.\n§8Condensate Assembler (§4§l§nUXV§8): Entangled Superdense\n§8Ergomatter, Ergomatter and Magnetar Matter, 64 Superdense\n§8pellets, Bastion Plates, metamaterials.
        // # zh_CN 先达成深空链路：向和谐之眼持续供给 §e24 Bu/t§7（§e2.4e14 EU/t§7）\n达 §f30§7 分钟，并完成束流试射。\n§8凝聚态组装机（§4§l§nUXV§8）制作，消耗纠缠超致密能层物质、\n§8能层物质与磁星物质、64 枚超致密弹丸、堡垒板及超材料。
        // @formatter:on
        attractorSeedCore = SLItems.defineWithTooltip("attractorSeedCore");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.starChartGreatAttractor.name
        // # Star Chart: Great Attractor
        // # zh_CN 星图：巨引源
        // #tr item.gtneverreset.beyond_the_stars.starChartGreatAttractor.tooltip
        // # §fEye of Harmony§7 T9 target (required): the hidden mass\nat the heart of Laniakea. Not consumed.\nAlso Raw Star Matter: §f450,000 L§7 an Eye-minute (x p x Y x r).
        // # zh_CN §f和谐之眼§7 T9 必需目标：深藏于拉尼亚凯亚超星系团中心的质量汇聚区。\n此星图不会消耗。\n每和谐之眼分钟也产出 §f450,000 L§7 原始恒星物质（× p × Y × r）。
        // #tr item.gtneverreset.beyond_the_stars.starChartGreatAttractor.tooltip.shift
        // # Makes Attractor Dark Matter: §f144 L§7 a cycle, plus §f144 L§7\nfor every galaxy caught in a Galactic Flow.\n§8Condensate Assembler (§4§l§nUXV§8), gated on Superdense Ergomatter.
        // # zh_CN 每周期产出 §f144 L§7 巨引源暗物质，每捕获一个星系流中的星系再产出 §f144 L§7。\n§8凝聚态组装机（§4§l§nUXV§8）制作，需要超致密能层物质。
        // @formatter:on
        starChartAttractor = SLItems.defineWithTooltip("starChartGreatAttractor")
            .setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.attractorDarkMatterPlate.name
        // # Attractor Dark Matter Plate
        // # zh_CN 巨引源暗物质板
        // #tr item.gtneverreset.beyond_the_stars.attractorDarkMatterPlate.tooltip
        // # §f144 L§7 of Attractor Dark Matter, solidified.\nStripped from the halos of galaxies the Great Attractor\ncaptures. Builds every MAX part.
        // # zh_CN 由 §f144 L§7 巨引源暗物质凝固而成。\n暗物质取自巨引源捕获的星系晕。\n用于制造各类 MAX 级部件。
        // @formatter:on
        attractorDarkMatterPlate = SLItems.defineWithTooltip("attractorDarkMatterPlate");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.attractorDarkMatterDensePlate.name
        // # Dense Attractor Dark Matter Plate
        // # zh_CN 致密巨引源暗物质板
        // #tr item.gtneverreset.beyond_the_stars.attractorDarkMatterDensePlate.tooltip
        // # Nine Attractor Dark Matter Plates (§f1,296 L§7), pressed.
        // # zh_CN 由 9 块巨引源暗物质板（§f1,296 L§7）压制而成。
        // @formatter:on
        attractorDarkMatterDensePlate = SLItems.defineWithTooltip("attractorDarkMatterDensePlate");
    }

    /** The pellet grade of {@code stack}: 1 Magnetar, 2 Ergomatter, 3 Superdense, or 0 if it is not a pellet. */
    public static int pelletGrade(ItemStack stack) {
        if (stack == null || stack.getItem() == null) return 0;
        final Item item = stack.getItem();
        if (item == gatedPelletMagnetar) return 1;
        if (item == gatedPelletErgomatter) return 2;
        if (item == gatedPelletSuperdense) return 3;
        return 0;
    }

    /** GeV per pellet of {@code stack}, or 0 if it is not a pellet. */
    public static double pelletGeV(ItemStack stack) {
        return PELLET_GEV[pelletGrade(stack)];
    }

    /** One pellet of grade 1..3, or null. */
    public static ItemStack pellet(int grade, int count) {
        final Item item = grade == 1 ? gatedPelletMagnetar
            : grade == 2 ? gatedPelletErgomatter : grade == 3 ? gatedPelletSuperdense : null;
        return item == null ? null : new ItemStack(item, count);
    }

    /** The barrel Mk of {@code stack} (1-3), or 0 if it is not an Injector Barrel. */
    public static int barrelTier(ItemStack stack) {
        if (stack == null || stack.getItem() == null) return 0;
        final Item item = stack.getItem();
        if (item == injectorBarrelMk1) return 1;
        if (item == injectorBarrelMk2) return 2;
        if (item == injectorBarrelMk3) return 3;
        return 0;
    }

    /** Pellets a second of barrel Mk {@code mk} (1-3), or 0. */
    public static int barrelRate(int mk) {
        return mk >= 1 && mk <= 3 ? BARREL_RATE[mk] : 0;
    }

    /** One barrel of Mk 1..3, or null. */
    public static ItemStack barrel(int mk) {
        final Item item = mk == 1 ? injectorBarrelMk1
            : mk == 2 ? injectorBarrelMk2 : mk == 3 ? injectorBarrelMk3 : null;
        return item == null ? null : new ItemStack(item, 1);
    }
}
