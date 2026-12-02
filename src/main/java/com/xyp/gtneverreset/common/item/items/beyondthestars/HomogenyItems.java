package com.xyp.gtneverreset.common.item.items.beyondthestars;

import net.minecraft.item.Item;

public final class HomogenyItems {

    public static Item homogenyTier2Core;
    public static Item homogenyTier3Core;

    private HomogenyItems() {}

    public static void register() {
        // @formatter:off
        // #tr item.gtneverreset.beyond_the_stars.homogenyTier2Core.name
        // # Homogeny Tier II Core
        // # zh_CN 恒星均质机 II 级核心
        // #tr item.gtneverreset.beyond_the_stars.homogenyTier2Core.tooltip
        // # Upgrades the §fHomogeny§7 from T1 to T2. §4Permanent.§7\nFirst build the middle stirring ring and mix\n§f100,000 L§7 of Excited Stellar Plasma Mixture.\nThen put it in the controller and press Install\n(§f10§7 minutes, offline).\nT2: §64§7 parallels; unlocks Degenerate Stellar Mixture.\n§8Condensate Assembler, with Black Dwarf, White Dwarf\n§8and SpaceTime condensates (after Eye T5).
        // # zh_CN 将§f恒星均质机§7从 T1 升至 T2。§4升级永久生效。§7\n先建成中层搅拌环，并混合 §f100,000 L§7 激发恒星等离子体混合物。\n将核心放入控制器，按下「安装」并停机 §f10§7 分钟。\nT2 支持 §64§7 并行并解锁简并恒星混合物。\n§8由凝聚态组装机制造，需要黑矮星、白矮星和时空凝聚态（鸿蒙之眼 T5 后）。
        homogenyTier2Core = SLItems.defineWithTooltip("homogenyTier2Core");
        // #tr item.gtneverreset.beyond_the_stars.homogenyTier3Core.name
        // # Homogeny Tier III Core
        // # zh_CN 恒星均质机 III 级核心
        // #tr item.gtneverreset.beyond_the_stars.homogenyTier3Core.tooltip
        // # Upgrades the §fHomogeny§7 from T2 to T3. §4Permanent.§7\nFirst build the tilted outer ring and mix\n§f100,000 L§7 of Degenerate Stellar Mixture.\nThen put it in the controller and press Install\n(§f10§7 minutes, offline).\nT3: §616§7 parallels; unlocks Entanglement Medium.\n§8Condensate Assembler, with Entangled Attractor Dark Matter\n§8(Eye T9), Superdense Ergomatter, Degenerate and Eternity\n§8condensates.
        // # zh_CN 将§f恒星均质机§7从 T2 升至 T3。§4升级永久生效。§7\n先建成倾斜外环，并混合 §f100,000 L§7 简并恒星混合物。\n将核心放入控制器，按下「安装」并停机 §f10§7 分钟。\nT3 支持 §616§7 并行并解锁纠缠介质。\n§8由凝聚态组装机制造，需要纠缠巨引源暗物质（鸿蒙之眼 T9）、\n§8超致密能层物质、简并恒星混合物和永恒凝聚态。
        homogenyTier3Core = SLItems.defineWithTooltip("homogenyTier3Core");
        // @formatter:on
    }
}
