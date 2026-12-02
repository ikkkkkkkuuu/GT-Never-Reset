package com.xyp.gtneverreset.common.item.items.beyondthestars;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

/**
 * P4 items (design repo {@code designs/docs/quasar-p4.md} §6.2, rev 7f91607; D-50). A separate holder, so the
 * {@link SLItems} / {@link SLMaxItems} fields stay as they are; called from {@code CommonProxy.preInit} right after
 * {@link SLMaxItems#register()}.
 * <p>
 * Same rule as SLItems: the field names ARE the registry names (frozen once shipped), the unlocalized name is
 * {@code item.beyondthestars.<name>}, the texture {@code gtneverreset:beyond_the_stars/<name>}
 * (tools/gen-sl-textures.js), and the
 * tooltip is the lang key {@code item.beyondthestars.<name>.tooltip} (ruling 14). Recipes: {@code BTSRecipesQuasar}.
 */
public final class SLQuasarItems {

    /** Opens the Quasar Engine's own hole at 64 SM, once (SL-Q09, Kerr Compressor module, DENSITY map). */
    public static Item quasarSeed;
    /** Conduit throat, 24 Bu/t: sits in a conduit element's controller slot like a turbine rotor (SL-Q13). */
    public static Item conduitThroatMk1;
    /** Conduit throat, 384 Bu/t (SL-Q14). */
    public static Item conduitThroatMk2;
    /** Conduit throat, 6,144 Bu/t; a post-T7 part (Ergomatter, SL-Q15). */
    public static Item conduitThroatMk3;
    /**
     * Conduit throat, 524,288 Bu/t: the SMBH's (smbh-v1.md §3.4, SL-Q35). Upkeep 16 L/s Ergomatter or 2 L/s Superdense
     * Ergomatter. Registered after the P4 items so their ids stay as they were.
     */
    public static Item conduitThroatMk4;
    /** Eye T6 -> T7 core (the Magnetar Collapse), held in escrow (SL-Q21). */
    public static Item intergalacticUpgradeCore;
    /** Eye T7 -> T8 core (the Galactic Merger), held in escrow (SL-Q22). */
    public static Item supermassiveSeedCore;
    /** Eye T7 target: Triangulum (M33), gated on Magnetar Matter (SL-Q24). */
    public static Item starChartTriangulum;
    /** Eye T8 target: the Milky Way, gated on Ergomatter (SL-Q25). */
    public static Item starChartMilkyWay;
    /**
     * NEI display item "Gamma-Ray Burst (Bu/t)": what a jet port, a conduit throat or a GRB Receptor Port carries.
     * Never crafted and never consumed; the stack size on an NEI page is the Bu/t.
     */
    public static Item gammaRayBurst;

    private SLQuasarItems() {}

    public static void register() {
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.quasarSeed.name
        // # Quasar Seed
        // # zh_CN 类星体种子
        // #tr item.gtneverreset.beyond_the_stars.quasarSeed.tooltip
        // # Opens the §fQuasar Engine§7's own black hole at §f64 SM§7, once.\nPut it in the controller.\nA hole is never lost: a collapsed one goes dormant\nand reopens.\n§8Made on a Kerr T2 Compressor Module (Kerr Densification),\n§8the KEE holding at least 256 SM; it costs that hole nothing.
        // # zh_CN 将种子放入控制器，以 §f64 SM§7 的初始质量开启§f类星体发动机§7的黑洞。\n每台发动机首次开启时消耗一枚。\n黑洞坍缩后进入休眠，之后可重新开启。\n§8由 Kerr T2 压缩模块的致密化配方制作。\n§8Kerr 引擎的黑洞需达到 256 SM，配方不会消耗其质量。
        // @formatter:on
        quasarSeed = SLItems.defineWithTooltip("quasarSeed")
            .setMaxStackSize(16);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.conduitThroatMk1.name
        // # Conduit Throat Mk I
        // # zh_CN 导管喉管 Mk I
        // #tr item.gtneverreset.beyond_the_stars.conduitThroatMk1.tooltip
        // # Throat of a §fWormhole Mouth§7, §fConduit Mirror§7 or\n§fConduit Junction§7: seat it like a turbine rotor.\nCarries up to §e24 Bu/t§7 (§e2.4e14 EU/t§7).\nUpkeep per element: §f4 L/s§7 Molten SpaceTime,\nor §f0.25 L/s§7 Ergomatter (after Eye T7).\n§8Condensate Assembler.
        // # zh_CN 装入§f虫洞口§7、§f导管反射镜§7或§f导管分流器§7的控制器槽，安装方式类似涡轮转子。\n传输上限为 §e24 Bu/t§7（§e2.4e14 EU/t§7）。\n每段导管消耗 §f4 L/s§7 熔融时空，\n或 §f0.25 L/s§7 能层物质（和谐之眼 T7 后）。\n§8凝聚态组装机制作。
        // @formatter:on
        conduitThroatMk1 = SLItems.defineWithTooltip("conduitThroatMk1")
            .setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.conduitThroatMk2.name
        // # Conduit Throat Mk II
        // # zh_CN 导管喉管 Mk II
        // #tr item.gtneverreset.beyond_the_stars.conduitThroatMk2.tooltip
        // # Throat Mk II of a conduit element (swap it like a rotor).\nCarries up to §e384 Bu/t§7 (§e3.8e15 EU/t§7).\nUpkeep per element: §f16 L/s§7 Molten SpaceTime,\nor §f1 L/s§7 Ergomatter.\n§8Condensate Assembler, with Entangled Antipolarization Agent.
        // # zh_CN 导管的 Mk II 喉管，可像涡轮转子一样更换。\n传输上限为 §e384 Bu/t§7（§e3.8e15 EU/t§7）。\n每段导管消耗 §f16 L/s§7 熔融时空，\n或 §f1 L/s§7 能层物质。\n§8凝聚态组装机制作，消耗纠缠反极化剂。
        // @formatter:on
        conduitThroatMk2 = SLItems.defineWithTooltip("conduitThroatMk2")
            .setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.conduitThroatMk3.name
        // # Conduit Throat Mk III
        // # zh_CN 导管喉管 Mk III
        // #tr item.gtneverreset.beyond_the_stars.conduitThroatMk3.tooltip
        // # Throat Mk III of a conduit element, for streams above 384.\nCarries up to §e6,144 Bu/t§7 (§e6.1e16 EU/t§7).\nUpkeep per element: §f64 L/s§7 Molten SpaceTime,\nor §f4 L/s§7 Ergomatter.\n§8Assembly Line, with 256,000 L of Ergomatter (Eye T7).
        // # zh_CN 导管的 Mk III 喉管，可传输超过 384 Bu/t 的喷流。\n传输上限为 §e6,144 Bu/t§7（§e6.1e16 EU/t§7）。\n每段导管消耗 §f64 L/s§7 熔融时空，\n或 §f4 L/s§7 能层物质。\n§8装配线制作，消耗 256,000 L 能层物质（和谐之眼 T7）。
        // @formatter:on
        conduitThroatMk3 = SLItems.defineWithTooltip("conduitThroatMk3")
            .setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.intergalacticUpgradeCore.name
        // # Intergalactic Upgrade Core
        // # zh_CN 星系际升级核心
        // #tr item.gtneverreset.beyond_the_stars.intergalacticUpgradeCore.tooltip
        // # §fEye of Harmony§7 T6 to T7 (the Magnetar Collapse).\nRight-click the controller to put it in escrow.\nConsumed only when the collapse succeeds, after the\nStability Link: a linked §fQuasar Engine§7 holds\n§e1.5 Bu/t§7 (§e1.5e13 EU/t§7) on the Eye's rail for §f30§7 minutes unbroken.\n§8Condensate Assembler, with Entangled Magnetar Matter\n§8and Antipolarization Agent; needs White Dwarf nanites.
        // # zh_CN §f和谐之眼§7 T6 升 T7 用的核心（磁星坍缩）。\n右击控制器暂存核心。\n通过稳定链路条件且坍缩成功后才会消耗。\n链接的§f类星体发动机§7需要连续 §f30§7 分钟为轨道\n供给 §e1.5 Bu/t§7（§e1.5e13 EU/t§7）。\n§8凝聚态组装机制作，消耗纠缠磁星物质和反极化剂，\n§8需要白矮星纳米蜂群。
        // @formatter:on
        intergalacticUpgradeCore = SLItems.defineWithTooltip("intergalacticUpgradeCore");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.supermassiveSeedCore.name
        // # Supermassive Seed Core
        // # zh_CN 超大质量种子核心
        // #tr item.gtneverreset.beyond_the_stars.supermassiveSeedCore.tooltip
        // # §fEye of Harmony§7 T7 to T8 (the Galactic Merger).\nRight-click the controller to put it in escrow.\nConsumed only when the merger succeeds, after the\nHeavy Link: §e6 Bu/t§7 (§e6.0e13 EU/t§7) into the Eye,\nat least half on the halo, for §f30§7 minutes.\nSeeds a supermassive black hole (the hole, not a fluid).\n§8Condensate Assembler, with Entangled Ergomatter (Eye T7);\n§8needs Black Dwarf nanites.
        // # zh_CN §f和谐之眼§7 T7 升 T8 用的核心（星系并合）。\n右击控制器暂存核心。\n通过重型链路条件且星系并合成功后才会消耗。\n和谐之眼需连续 §f30§7 分钟接收 §e6 Bu/t§7（§e6.0e13 EU/t§7），\n至少一半送入星系晕。\n生成超大质量黑洞本体。\n§8凝聚态组装机制作，消耗纠缠能层物质（和谐之眼 T7），\n§8需要黑矮星纳米蜂群。
        // @formatter:on
        supermassiveSeedCore = SLItems.defineWithTooltip("supermassiveSeedCore");
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.starChartTriangulum.name
        // # Star Chart: Triangulum (M33)
        // # zh_CN 星图：三角座星系（M33）
        // #tr item.gtneverreset.beyond_the_stars.starChartTriangulum.tooltip
        // # §fEye of Harmony§7 T7 target: Triangulum's first black hole,\nborn as the magnetar collapses.\nUpkeep: none, the bursts alone hold it (since 0.26.0).\nMakes Ergomatter.\nAlso Raw Star Matter: §f350,000 L§7 an Eye-minute (x p x Y x r).\nPut it in the slot while the magnetar burns; once ready,\nBegin (GUI, Burst Control Hatch or OpenComputers).\nPlanets mode: §f3§7 planets from the slot bus instead.\n§8Condensate Assembler, with Entangled Magnetar Matter.
        // # zh_CN §f和谐之眼§7 T7 目标：磁星坍缩后形成的三角座星系首个黑洞。\n自 0.26.0 起，维持黑洞只需要伽马暴。\n产出能层物质。\n每和谐之眼分钟也产出 §f350,000 L§7 原始恒星物质（× p × Y × r）。\n在磁星运行时将星图放入控制器槽，准备就绪后启动。\n可通过界面、伽马暴控制仓或 OpenComputers 启动。\n行星模式可从槽位总线改为选用 §f3§7 个行星。\n§8凝聚态组装机制作，消耗纠缠磁星物质。
        // @formatter:on
        starChartTriangulum = SLItems.defineWithTooltip("starChartTriangulum")
            .setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.starChartMilkyWay.name
        // # Star Chart: Milky Way
        // # zh_CN 星图：银河系
        // #tr item.gtneverreset.beyond_the_stars.starChartMilkyWay.tooltip
        // # §fEye of Harmony§7 T8 target (required): the merged galaxy.\nIts central black hole, Sgr A*, is T9's.\nNo feed, bursts alone (since 0.26.0); makes Superdense Ergomatter\n§f300 L§7 a cycle x Y x r.\nAlso Raw Star Matter: §f400,000 L§7 an Eye-minute (x p x Y x r).\nPut it in the slot while Triangulum burns; once ready,\nBegin runs the Galactic Merger.\nPlanets mode: §f6§7 planets from the slot bus instead.\n§8Condensate Assembler, with Entangled Ergomatter.
        // # zh_CN §f和谐之眼§7 T8 必需目标：并合后的星系。\n中心黑洞人马座 A* 属于 T9。\n自 0.26.0 起，仅靠伽马暴维持，不消耗进料。\n每周期产出 §f300 L§7 超致密能层物质（× Y × r）。\n每和谐之眼分钟也产出 §f400,000 L§7 原始恒星物质（× p × Y × r）。\n在三角座星系运行时将星图放入控制器槽，准备就绪后启动星系并合。\n行星模式可从槽位总线改为选用 §f6§7 个行星。\n§8凝聚态组装机制作，消耗纠缠能层物质。
        // @formatter:on
        starChartMilkyWay = SLItems.defineWithTooltip("starChartMilkyWay")
            .setMaxStackSize(1);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.gammaRayBurst.name
        // # Gamma-Ray Burst (Bu/t)
        // # zh_CN 伽马暴（Bu/t）
        // #tr item.gtneverreset.beyond_the_stars.gammaRayBurst.tooltip
        // # §8Display only (NEI): a burst stream, in Bu/t.\n§8Never crafted or consumed.\nA §fQuasar Engine§7's two jets each carry half its stream.\nConduit elements carry it losslessly; a §fGRB Receptor§7\n§fPort§7 takes it into a machine.\nA crown turns §e1 Bu/t§7 (§e1.0e13 EU/t§7) into power.\nA well-run 4,096 SM quasar: §e9,796 Bu/t§7 (§e9.8e16 EU/t§7).
        // # zh_CN §8NEI 展示用，代表以 Bu/t 计量的伽马暴喷流。\n§8无需制作，运行时也不消耗此物品。\n§f类星体发动机§7的两股喷流各携带一半输出。\n导管可无损传输，§f伽马暴接收仓§7可将喷流送入机器。\n热化冠可将 §e1 Bu/t§7 转化为 §e1.0e13 EU/t§7。\n运行良好的 4,096 SM 类星体可产生 §e9,796 Bu/t§7（§e9.8e16 EU/t§7）。
        // @formatter:on
        gammaRayBurst = SLItems.defineWithTooltip("gammaRayBurst")
            .setCreativeTab(null);
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.conduitThroatMk4.name
        // # Conduit Throat Mk IV
        // # zh_CN 导管喉管 Mk IV
        // #tr item.gtneverreset.beyond_the_stars.conduitThroatMk4.tooltip
        // # Throat Mk IV, the Supermassive Lattice's throat.\nCarries up to §e524,288 Bu/t§7 (§e5.2e18 EU/t§7).\nUpkeep per element: §f2 L/s§7 Superdense Ergomatter\n(preferred), §f16 L/s§7 Ergomatter or §f256 L/s§7 Molten SpaceTime.\n§8Assembly Line, from a Mk III with Superdense Ergomatter.
        // # zh_CN Mk IV 喉管，可接入超大质量格架的喷流。\n传输上限为 §e524,288 Bu/t§7（§e5.2e18 EU/t§7）。\n每段导管消耗 §f2 L/s§7 超致密能层物质（优先），\n也可使用 §f16 L/s§7 能层物质或 §f256 L/s§7 熔融时空。\n§8装配线制作，由 Mk III 加入超致密能层物质升级。
        // @formatter:on
        conduitThroatMk4 = SLItems.defineWithTooltip("conduitThroatMk4")
            .setMaxStackSize(1);
    }

    /**
     * The throat Mk of {@code stack} (1-4), or 0 if it is not a Conduit Throat. The conduit units read their element's
     * throat slot through this, so the cap / upkeep tier comes from one place ({@code BurstRouting}'s tier index is
     * this minus 1).
     */
    public static int throatTier(ItemStack stack) {
        if (stack == null || stack.getItem() == null) return 0;
        final Item item = stack.getItem();
        if (item == conduitThroatMk1) return 1;
        if (item == conduitThroatMk2) return 2;
        if (item == conduitThroatMk3) return 3;
        if (item == conduitThroatMk4) return 4;
        return 0;
    }

    /** One throat of Mk {@code tier} (1-4), or null. */
    public static ItemStack throat(int tier) {
        final Item item = tier == 1 ? conduitThroatMk1
            : tier == 2 ? conduitThroatMk2 : tier == 3 ? conduitThroatMk3 : tier == 4 ? conduitThroatMk4 : null;
        return item == null ? null : new ItemStack(item, 1);
    }
}
