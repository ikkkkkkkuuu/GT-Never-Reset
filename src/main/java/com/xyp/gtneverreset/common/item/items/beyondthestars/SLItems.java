package com.xyp.gtneverreset.common.item.items.beyondthestars;

import net.minecraft.item.Item;

import com.xyp.gtneverreset.client.GTNRCreativeTabs;

import cpw.mods.fml.common.registry.GameRegistry;

/**
 * SINGULARITY LADDER items (singularity-ladder-build.md §1.3). Owned by the Foundation unit;
 * called from {@code CommonProxy.preInit} right after item registration.
 * <p>
 * Every field is a plain {@link Item} from The item factory: registry name,
 * unlocalized name ({@code item.beyondthestars.<name>}) and texture ({@code gtneverreset:beyond_the_stars/<name>})
 * all derive from the one string, so they cannot drift. The field names ARE the registry names, so
 * they are frozen once shipped. The Eye's D-49 items use {@link #defineWithTooltip(String)}, the same
 * rule plus a lang-file tooltip.
 */
public final class SLItems {

    /** Kerr controller component (x8). */
    public static Item superradiantMirrorSegment;
    /** Eye controller component (x6). */
    public static Item stabiliserPylon;
    /** Consumed by the Kerr controller on install: Kerr T2. */
    public static Item kerrDensityUpgrade;
    /** Consumed by the Eye controller on install: unlocks Eye T4. */
    public static Item galacticUpgradeCore;

    /** Eye T1 star target (not consumed). */
    public static Item starChartSol;
    /** Eye T2 star target. */
    public static Item starChartSiriusA;
    /** Eye T3 star target. */
    public static Item starChartArcturus;
    /** Eye T4 star target. */
    public static Item starChartSiriusB;
    /**
     * Obsolete since D-49 (the interim Eye T4 Black Dwarf Matter target, Q-3). Stays registered so saved
     * worlds keep their charts; SL-P36 crafts it back into Star Chart: Sirius B.
     */
    public static Item starChartSiriusBCooled;

    // ---- D-49 star lifecycle (d49-build-plan.md §9). Field names are registry names: frozen once shipped.
    /** Lights a dark T1-T3 star (one per ignition), taken from a plinth input bus. */
    public static Item stellarIgnitionCharge;
    /** Escrowed core for the T1 -> T2 Mass Infusion. */
    public static Item stellarMassCore;
    /** Escrowed core for the T2 -> T3 Shell Ignition. */
    public static Item shellBurningCore;
    /** Escrowed core for the T4 -> T5 First Cooling. */
    public static Item subspaceCoolingCore;
    /** Escrowed core for the T5 -> T6 Magnetar Merger. */
    public static Item magnetarSeedCore;
    /** Eye T4 target: the neutron star left by Arcturus' Core Collapse. */
    public static Item starChartNeutronStar;
    /** Eye T6 target: SGR 1806-20. */
    public static Item starChartMagnetar;

    private SLItems() {}

    public static void register() {
        // #tr item.gtneverreset.beyond_the_stars.superradiantMirrorSegment.name
        // # Superradiant Mirror Segment
        // # zh_CN 超辐射镜面片
        superradiantMirrorSegment = defineWithTooltip("superradiantMirrorSegment");
        // BEC expansion: these five are Condensate Assembler parts now, so they carry a tooltip saying so (rule 14).
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.stabiliserPylon.name
        // # Stabiliser Pylon
        // # zh_CN 稳定支柱
        // #tr item.gtneverreset.beyond_the_stars.stabiliserPylon.tooltip
        // # Six go into the §fEye of Harmony§7 controller.\n§8Condensate Assembler, from TecTech Eye casings\n§8and tier-I metamaterials.
        // # zh_CN 制造§f和谐之眼§7控制器需要 6 个。\n§8在凝聚态组装机中使用 TecTech 鸿蒙之眼外壳和 I 级超材料制作。
        // @formatter:on
        stabiliserPylon = defineWithTooltip("stabiliserPylon");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.kerrDensityUpgrade.name
        // # Kerr Density Upgrade
        // # zh_CN 克尔密度升级
        // #tr item.gtneverreset.beyond_the_stars.kerrDensityUpgrade.tooltip
        // # Upgrades a §fKerr Ergosphere Engine§7 from T1 to T2.\nRight-click the controller with it. §4Irreversible.§7\n§8Condensate Assembler, with Entangled Raw Star Matter:\n§8the Eye of Harmony must be running T1 first.
        // # zh_CN 将§f克尔能层引擎§7从 T1 升至 T2。\n手持右击控制器。§4升级永久生效。§7\n§8凝聚态组装机制作，消耗纠缠原始恒星物质。\n§8需先让和谐之眼运行 T1。
        // @formatter:on
        kerrDensityUpgrade = defineWithTooltip("kerrDensityUpgrade");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.galacticUpgradeCore.name
        // # Galactic Upgrade Core
        // # zh_CN 星系升级核心
        // #tr item.gtneverreset.beyond_the_stars.galacticUpgradeCore.tooltip
        // # §fEye of Harmony§7 T3 to T4 (Arcturus collapses).\nRight-click the controller to put it in escrow.\nConsumed only when the Core Collapse settles\ninto a neutron star.\n§8Condensate Assembler, with Entangled Hyperdense Stellar Mixture.
        // # zh_CN §f和谐之眼§7 T3 升 T4 用的核心（大角星坍缩）。\n右击控制器暂存核心。\n核心坍缩并稳定为中子星后才会消耗。\n§8凝聚态组装机制作，消耗纠缠超致密恒星混合物。
        // @formatter:on
        galacticUpgradeCore = defineWithTooltip("galacticUpgradeCore");

        // #tr item.gtneverreset.beyond_the_stars.starChartSol.name
        // # Star Chart: Sol
        // # zh_CN 星图：太阳
        // #tr item.gtneverreset.beyond_the_stars.starChartSol.tooltip
        // # §fEye of Harmony§7 T1 target: Sol.\n§8Condensate Assembler.
        // # zh_CN §f和谐之眼§7 T1 目标：太阳。\n§8凝聚态组装机制作。
        starChartSol = defineWithTooltip("starChartSol").setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.starChartSiriusA.name
        // # Star Chart: Sirius A
        // # zh_CN 星图：天狼星 A
        // #tr item.gtneverreset.beyond_the_stars.starChartSiriusA.tooltip
        // # §fEye of Harmony§7 T2 target: Sirius A.\nAlso Raw Star Matter: §f100,000 L§7 an Eye-minute (x p x Y x r).\n§8Condensate Assembler, with Entangled Raw Star Matter.
        // # zh_CN §f和谐之眼§7 T2 目标：天狼星 A。\n每和谐之眼分钟也产出 §f100,000 L§7 原始恒星物质（× p × Y × r）。\n§8凝聚态组装机制作，消耗纠缠原始恒星物质。
        // @formatter:on
        starChartSiriusA = defineWithTooltip("starChartSiriusA").setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.starChartArcturus.name
        // # Star Chart: Arcturus
        // # zh_CN 星图：大角星
        // #tr item.gtneverreset.beyond_the_stars.starChartArcturus.tooltip
        // # §fEye of Harmony§7 T3 target: Arcturus.\nAlso Raw Star Matter: §f150,000 L§7 an Eye-minute (x p x Y x r).\n§8Condensate Assembler, with Entangled Excited Stellar Plasma.
        // # zh_CN §f和谐之眼§7 T3 目标：大角星。\n每和谐之眼分钟也产出 §f150,000 L§7 原始恒星物质（× p × Y × r）。\n§8凝聚态组装机制作，消耗纠缠激发恒星等离子体混合物。
        // @formatter:on
        starChartArcturus = defineWithTooltip("starChartArcturus").setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.starChartSiriusB.name
        // # Star Chart: Sirius B
        // # zh_CN 星图：天狼星 B
        // #tr item.gtneverreset.beyond_the_stars.starChartSiriusB.tooltip
        // # §fEye of Harmony§7 T5 target: Sirius B.\nCooling batches turn White Dwarf into Black Dwarf Matter.\nAlso Raw Star Matter: §f250,000 L§7 every Eye-minute (x p x Y x r).\n§8Condensate Assembler, with Entangled White Dwarf Matter.
        // # zh_CN §f和谐之眼§7 T5 目标：天狼星 B。\n冷却批次将白矮星物质转为黑矮星物质。\n每和谐之眼分钟也产出 §f250,000 L§7 原始恒星物质（× p × Y × r）。\n§8凝聚态组装机制作，消耗纠缠白矮星物质。
        // @formatter:on
        starChartSiriusB = defineWithTooltip("starChartSiriusB").setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.starChartSiriusBCooled.name
        // # Star Chart: Sirius B, Cooled
        // # zh_CN 星图：已冷却的天狼星 B
        // #tr item.gtneverreset.beyond_the_stars.starChartSiriusBCooled.tooltip
        // # §cObsolete:§7 craft it back into §fStar Chart: Sirius B§7\n(Assembler, programmed circuit §f3§7).
        // # zh_CN §c已停用。§7可在组装机中合成回§f星图：天狼星 B§7（编程电路 §f3§7）。
        // @formatter:on
        starChartSiriusBCooled = defineWithTooltip("starChartSiriusBCooled").setMaxStackSize(1);

        // D-49 (d49-build-plan.md §9): appended, never reordered.
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.stellarIgnitionCharge.name
        // # Stellar Ignition Charge
        // # zh_CN 恒星点火剂
        // #tr item.gtneverreset.beyond_the_stars.stellarIgnitionCharge.tooltip
        // # Lights a dark §fEye of Harmony§7 star (T1-T3).\nOne charge per ignition; a failed star needs a new one.\nPut it in an input bus on the plinth's gas sockets.
        // # zh_CN 点燃§f和谐之眼§7中熄灭的恒星（T1–T3）。\n每次点火消耗一份。若恒星失效，须重新投料点火。\n将其放入基座气体接口处的物品输入总线。
        // @formatter:on
        stellarIgnitionCharge = defineWithTooltip("stellarIgnitionCharge").setMaxStackSize(16);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.stellarMassCore.name
        // # Stellar Mass Core
        // # zh_CN 恒星质量核心
        // #tr item.gtneverreset.beyond_the_stars.stellarMassCore.tooltip
        // # §fEye of Harmony§7 T1 to T2 (Sol becomes Sirius A).\nRight-click the controller to put it in escrow.\nConsumed only when the Mass Infusion succeeds.\n§8Condensate Assembler, with Entangled Raw Star Matter.
        // # zh_CN §f和谐之眼§7 T1 升 T2 用的核心（太阳变为天狼星 A）。\n右击控制器暂存核心。\n质量注入成功后才会消耗。\n§8凝聚态组装机制作，消耗纠缠原始恒星物质。
        // @formatter:on
        stellarMassCore = defineWithTooltip("stellarMassCore");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.shellBurningCore.name
        // # Shell-Burning Core
        // # zh_CN 壳层燃烧核心
        // #tr item.gtneverreset.beyond_the_stars.shellBurningCore.tooltip
        // # §fEye of Harmony§7 T2 to T3 (Sirius A becomes Arcturus).\nRight-click the controller to put it in escrow.\nConsumed only when the Shell Ignition succeeds.\n§8Condensate Assembler, with Entangled Excited Stellar Plasma.
        // # zh_CN §f和谐之眼§7 T2 升 T3 用的核心（天狼星 A 变为大角星）。\n右击控制器暂存核心。\n壳层点火成功后才会消耗。\n§8凝聚态组装机制作，消耗纠缠激发恒星等离子体混合物。
        // @formatter:on
        shellBurningCore = defineWithTooltip("shellBurningCore");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.subspaceCoolingCore.name
        // # Subspace Cooling Core
        // # zh_CN 亚空间冷却核心
        // #tr item.gtneverreset.beyond_the_stars.subspaceCoolingCore.tooltip
        // # §fEye of Harmony§7 T4 to T5 (the First Cooling).\nRight-click the controller to put it in escrow.\nConsumed only when the First Cooling batch ends at\nmean yield §f0.9§7 or better.\n§8Condensate Assembler, with Entangled White Dwarf Matter;\n§8needs White Dwarf nanites.
        // # zh_CN §f和谐之眼§7 T4 升 T5 用的核心（首次冷却）。\n右击控制器暂存核心。\n首次冷却批次结束且平均产率达到 §f0.9§7 后才会消耗。\n§8凝聚态组装机制作，消耗纠缠白矮星物质，需要白矮星纳米蜂群。
        // @formatter:on
        subspaceCoolingCore = defineWithTooltip("subspaceCoolingCore");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.magnetarSeedCore.name
        // # Magnetar Seed Core
        // # zh_CN 磁星种子核心
        // #tr item.gtneverreset.beyond_the_stars.magnetarSeedCore.tooltip
        // # §fEye of Harmony§7 T5 to T6 (the Magnetar Merger).\nRight-click the controller to put it in escrow.\nConsumed only when the Magnetar Merger succeeds.\nHold Π at §f+60..+70§7 for §f120 s§7, then bring it inside §f±40§7.\n§cAbove +70 the field is Critical.§7\nDose Antipolarization Agent at §f100 L§7 a second.\n§8Condensate Assembler, with Entangled Black and White Dwarf\n§8Matter and Antipolarization Agent; Black Dwarf nanites.
        // # zh_CN §f和谐之眼§7 T5 升 T6 用的核心（磁星并合）。\n右击控制器暂存核心。\n磁星并合成功后才会消耗。\n将 Π 维持在 §f+60 至 +70§7 达 §f120 s§7，再调回 §f±40§7 内。\n§c高于 +70 时场处于临界状态。§7\n每秒注入 §f100 L§7 反极化剂。\n§8凝聚态组装机制作，消耗纠缠黑矮星物质、白矮星物质和反极化剂，\n§8需要黑矮星纳米蜂群。
        // @formatter:on
        magnetarSeedCore = defineWithTooltip("magnetarSeedCore");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.starChartNeutronStar.name
        // # Star Chart: Neutron Star (Arcturus Remnant)
        // # zh_CN 星图：中子星（大角星遗骸）
        // #tr item.gtneverreset.beyond_the_stars.starChartNeutronStar.tooltip
        // # §fEye of Harmony§7 T4 target: a neutron star.\nInsert it while Arcturus burns to start the Core Collapse.\nFeeds on Hyperdense Stellar Mixture; makes White Dwarf Matter.\nAlso Raw Star Matter: §f200,000 L§7 an Eye-minute (x p x Y x r).\n§8Condensate Assembler, with Entangled Hyperdense Stellar Mixture.
        // # zh_CN §f和谐之眼§7 T4 目标：中子星。\n大角星燃烧时插入此星图可启动核心坍缩。\n消耗超致密恒星混合物，产出白矮星物质。\n每和谐之眼分钟也产出 §f200,000 L§7 原始恒星物质（× p × Y × r）。\n§8凝聚态组装机制作，消耗纠缠超致密恒星混合物。
        // @formatter:on
        starChartNeutronStar = defineWithTooltip("starChartNeutronStar").setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.starChartMagnetar.name
        // # Star Chart: SGR 1806-20 (Magnetar)
        // # zh_CN 星图：SGR 1806-20（磁星）
        // #tr item.gtneverreset.beyond_the_stars.starChartMagnetar.tooltip
        // # §fEye of Harmony§7 T6 target: a magnetar.\nSpawned by a White and Black Dwarf Matter merger.\nAntipolarization Agent is its feed and charges its shield.\nMakes Magnetar Matter.\nAlso Raw Star Matter: §f300,000 L§7 an Eye-minute (x p x Y x r).\n§8Condensate Assembler, with Entangled Black Dwarf Matter\n§8and Entangled Antipolarization Agent.
        // # zh_CN §f和谐之眼§7 T6 目标：磁星。\n由白矮星物质与黑矮星物质并合形成。\n使用反极化剂供料并为护盾充能。\n产出磁星物质。\n每和谐之眼分钟也产出 §f300,000 L§7 原始恒星物质（× p × Y × r）。\n§8凝聚态组装机制作，消耗纠缠黑矮星物质和纠缠反极化剂。
        // @formatter:on
        starChartMagnetar = defineWithTooltip("starChartMagnetar").setMaxStackSize(1);
    }

    /**
     * The item factory with a tooltip: the same registry name, unlocalized name and
     * texture from the one string, plus the lines of {@code item.beyondthestars.<name>.tooltip} (split
     * on a literal backslash-n, shown in grey) when the lang file has that key. The item class is not part of a
     * saved world, so an existing item may switch to this one.
     */
    static Item defineWithTooltip(String name) {
        final Item item = new BTSTooltipItem().setUnlocalizedName("gtneverreset.beyond_the_stars." + name)
            .setTextureName("gtneverreset:beyond_the_stars/" + name)
            .setCreativeTab(GTNRCreativeTabs.ITEMS);
        GameRegistry.registerItem(item, "bts_" + name);
        return item;
    }
}
