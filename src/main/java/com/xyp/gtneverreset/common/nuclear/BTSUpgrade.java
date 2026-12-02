package com.xyp.gtneverreset.common.nuclear;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.xyp.gtneverreset.common.nuclear.BTSChannel.Effect;

/** The plant's 25 progression upgrades, their prerequisites, and their effects. */
public enum BTSUpgrade {

    COMMISSIONING(
        // #tr gtnr.nuclear.upgrade.commissioning.label
        // # COMMISSION
        // # zh_CN 投运
        "gtnr.nuclear.upgrade.commissioning.label",
        // #tr gtnr.nuclear.upgrade.commissioning.title
        // # Plant Commissioning
        // # zh_CN 核电园区投运
        "gtnr.nuclear.upgrade.commissioning.title", -1, 0, 0),

    FEEDWATER_PREHEAT(
        // #tr gtnr.nuclear.upgrade.feedwater_preheat.label
        // # Preheat
        // # zh_CN 预热
        "gtnr.nuclear.upgrade.feedwater_preheat.label",
        // #tr gtnr.nuclear.upgrade.feedwater_preheat.title
        // # Feedwater Preheat
        // # zh_CN 给水预热
        "gtnr.nuclear.upgrade.feedwater_preheat.title", 0, 1, 1, BTSChannel.OUTPUT.by(20)),
    MODERATOR_TRIM(
        // #tr gtnr.nuclear.upgrade.moderator_trim.label
        // # Moderator
        // # zh_CN 慢化
        "gtnr.nuclear.upgrade.moderator_trim.label",
        // #tr gtnr.nuclear.upgrade.moderator_trim.title
        // # Moderator Trim
        // # zh_CN 慢化剂调校
        "gtnr.nuclear.upgrade.moderator_trim.title", 1, 1, 1, BTSChannel.OUTPUT.by(30)),
    ORE_SORTING(
        // #tr gtnr.nuclear.upgrade.ore_sorting.label
        // # Sorting
        // # zh_CN 分选
        "gtnr.nuclear.upgrade.ore_sorting.label",
        // #tr gtnr.nuclear.upgrade.ore_sorting.title
        // # Ore Sorting Line
        // # zh_CN 矿石分选线
        "gtnr.nuclear.upgrade.ore_sorting.title", 2, 1, 1, BTSChannel.OUTPUT.by(20)),
    ROTOR_BALANCING(
        // #tr gtnr.nuclear.upgrade.rotor_balancing.label
        // # Balancing
        // # zh_CN 平衡
        "gtnr.nuclear.upgrade.rotor_balancing.label",
        // #tr gtnr.nuclear.upgrade.rotor_balancing.title
        // # Rotor Balancing
        // # zh_CN 转子动平衡
        "gtnr.nuclear.upgrade.rotor_balancing.title", 3, 1, 2, BTSChannel.ROTOR_WEAR.by(250)),

    SURFACE_CONDENSER(
        // #tr gtnr.nuclear.upgrade.surface_condenser.label
        // # Condenser
        // # zh_CN 冷凝
        "gtnr.nuclear.upgrade.surface_condenser.label",
        // #tr gtnr.nuclear.upgrade.surface_condenser.title
        // # Surface Condenser
        // # zh_CN 表面式冷凝器
        "gtnr.nuclear.upgrade.surface_condenser.title", 0, 2, 2, BTSChannel.CONDENSATE.by(1)),
    ROD_SEAL_UPGRADE(
        // #tr gtnr.nuclear.upgrade.rod_seal_upgrade.label
        // # Rod Seals
        // # zh_CN 密封
        "gtnr.nuclear.upgrade.rod_seal_upgrade.label",
        // #tr gtnr.nuclear.upgrade.rod_seal_upgrade.title
        // # Rod Seal Upgrade
        // # zh_CN 控制棒密封升级
        "gtnr.nuclear.upgrade.rod_seal_upgrade.title", 1, 2, 2, BTSChannel.THROTTLE.by(2)),
    SOLVENT_RECOVERY(
        // #tr gtnr.nuclear.upgrade.solvent_recovery.label
        // # Solvent
        // # zh_CN 回收
        "gtnr.nuclear.upgrade.solvent_recovery.label",
        // #tr gtnr.nuclear.upgrade.solvent_recovery.title
        // # Solvent Recovery
        // # zh_CN 溶剂回收
        "gtnr.nuclear.upgrade.solvent_recovery.title", 2, 2, 2, BTSChannel.MODULE_SPEED.by(100)),
    MAGNETIC_BEARINGS(
        // #tr gtnr.nuclear.upgrade.magnetic_bearings.label
        // # Bearings
        // # zh_CN 磁轴承
        "gtnr.nuclear.upgrade.magnetic_bearings.label",
        // #tr gtnr.nuclear.upgrade.magnetic_bearings.title
        // # Magnetic Bearings
        // # zh_CN 磁力轴承
        "gtnr.nuclear.upgrade.magnetic_bearings.title", 3, 2, 3, BTSChannel.RPM_GAIN.by(100)),

    PIPEWORK_LAGGING(
        // #tr gtnr.nuclear.upgrade.pipework_lagging.label
        // # Lagging
        // # zh_CN 保温
        "gtnr.nuclear.upgrade.pipework_lagging.label",
        // #tr gtnr.nuclear.upgrade.pipework_lagging.title
        // # Pipework Lagging
        // # zh_CN 管路保温
        "gtnr.nuclear.upgrade.pipework_lagging.title", 0, 3, 3, BTSChannel.OUTPUT.by(30)),
    RECLADDING_LINE(
        // #tr gtnr.nuclear.upgrade.recladding_line.label
        // # Recladding
        // # zh_CN 包壳
        "gtnr.nuclear.upgrade.recladding_line.label",
        // #tr gtnr.nuclear.upgrade.recladding_line.title
        // # Recladding Line
        // # zh_CN 包壳更换线
        "gtnr.nuclear.upgrade.recladding_line.title", 1, 3, 3, BTSChannel.OUTPUT.by(30)),
    EXTRA_CENTRIFUGE(
        // #tr gtnr.nuclear.upgrade.extra_centrifuge.label
        // # Leach Tank
        // # zh_CN 浸出
        "gtnr.nuclear.upgrade.extra_centrifuge.label",
        // #tr gtnr.nuclear.upgrade.extra_centrifuge.title
        // # Extra Leach Tank
        // # zh_CN 增设浸出槽
        "gtnr.nuclear.upgrade.extra_centrifuge.title", 2, 3, 3, BTSChannel.ANNEX_BATCH.by(250)),
    NOZZLE_REGRIND(
        // #tr gtnr.nuclear.upgrade.nozzle_regrind.label
        // # Nozzles
        // # zh_CN 喷嘴
        "gtnr.nuclear.upgrade.nozzle_regrind.label",
        // #tr gtnr.nuclear.upgrade.nozzle_regrind.title
        // # Nozzle Regrind
        // # zh_CN 喷嘴修磨
        "gtnr.nuclear.upgrade.nozzle_regrind.title", 3, 3, 4, BTSChannel.OUTPUT.by(30)),

    ACCUMULATOR_BANK(
        // #tr gtnr.nuclear.upgrade.accumulator_bank.label
        // # Accumul.
        // # zh_CN 储汽
        "gtnr.nuclear.upgrade.accumulator_bank.label",
        // #tr gtnr.nuclear.upgrade.accumulator_bank.title
        // # Steam Accumulator Bank
        // # zh_CN 蒸汽储罐组
        "gtnr.nuclear.upgrade.accumulator_bank.title", 0, 4, 4, BTSChannel.BUFFER.by(500)),
    CASCADE_SEQUENCER(
        // #tr gtnr.nuclear.upgrade.cascade_sequencer.label
        // # Sequencer
        // # zh_CN 时序
        "gtnr.nuclear.upgrade.cascade_sequencer.label",
        // #tr gtnr.nuclear.upgrade.cascade_sequencer.title
        // # Cascade Sequencer
        // # zh_CN 级联时序控制器
        "gtnr.nuclear.upgrade.cascade_sequencer.title", 1, 4, 5, BTSChannel.OUTPUT.by(40)),
    TAILINGS_RECLAIM(
        // #tr gtnr.nuclear.upgrade.tailings_reclaim.label
        // # Tailings
        // # zh_CN 尾矿
        "gtnr.nuclear.upgrade.tailings_reclaim.label",
        // #tr gtnr.nuclear.upgrade.tailings_reclaim.title
        // # Tailings Reclaim
        // # zh_CN 尾矿回收
        "gtnr.nuclear.upgrade.tailings_reclaim.title", 2, 4, 4, BTSChannel.TANTALUM.by(1)),
    OVERSPEED_CERT(
        // #tr gtnr.nuclear.upgrade.overspeed_cert.label
        // # Overspeed
        // # zh_CN 超速
        "gtnr.nuclear.upgrade.overspeed_cert.label",
        // #tr gtnr.nuclear.upgrade.overspeed_cert.title
        // # Overspeed Certification
        // # zh_CN 超速认证
        "gtnr.nuclear.upgrade.overspeed_cert.title", 3, 4, 5, BTSChannel.REDLINE.by(100), BTSChannel.RPM_GAIN.by(100)),

    RESIDUAL_HEAT_SINK(
        // #tr gtnr.nuclear.upgrade.residual_heat_sink.label
        // # Heat Sink
        // # zh_CN 散热
        "gtnr.nuclear.upgrade.residual_heat_sink.label",
        // #tr gtnr.nuclear.upgrade.residual_heat_sink.title
        // # Residual Heat Sink
        // # zh_CN 余热散热器
        "gtnr.nuclear.upgrade.residual_heat_sink.title", 0, 5, 6, BTSChannel.HEAT_SINK.by(4),
        BTSChannel.DECAY_WINDOW.by(500)),
    DEEP_BURN_PROFILE(
        // #tr gtnr.nuclear.upgrade.deep_burn_profile.label
        // # Deep Burn
        // # zh_CN 深燃耗
        "gtnr.nuclear.upgrade.deep_burn_profile.label",
        // #tr gtnr.nuclear.upgrade.deep_burn_profile.title
        // # Deep Burn Profile
        // # zh_CN 深燃耗方案
        "gtnr.nuclear.upgrade.deep_burn_profile.title", 1, 5, 5, BTSChannel.THROTTLE.by(2), BTSChannel.HEAT_SINK.by(2)),
    MODULE_AUTOMATION(
        // #tr gtnr.nuclear.upgrade.module_automation.label
        // # Automation
        // # zh_CN 自动化
        "gtnr.nuclear.upgrade.module_automation.label",
        // #tr gtnr.nuclear.upgrade.module_automation.title
        // # Module Automation
        // # zh_CN 模块自动化
        "gtnr.nuclear.upgrade.module_automation.title", 2, 5, 8, BTSChannel.MODULE_SPEED.by(400)),
    SUPERALLOY_BLADES(
        // #tr gtnr.nuclear.upgrade.superalloy_blades.label
        // # Superalloy
        // # zh_CN 合金叶片
        "gtnr.nuclear.upgrade.superalloy_blades.label",
        // #tr gtnr.nuclear.upgrade.superalloy_blades.title
        // # Superalloy Blades
        // # zh_CN 超级合金叶片
        "gtnr.nuclear.upgrade.superalloy_blades.title", 3, 5, 6, BTSChannel.ROTOR_WEAR.by(500),
        BTSChannel.OUTPUT.by(30)),

    BASELOAD_LICENCE(
        // #tr gtnr.nuclear.upgrade.baseload_licence.label
        // # Baseload
        // # zh_CN 基荷
        "gtnr.nuclear.upgrade.baseload_licence.label",
        // #tr gtnr.nuclear.upgrade.baseload_licence.title
        // # Baseload Licence
        // # zh_CN 基荷运行许可
        "gtnr.nuclear.upgrade.baseload_licence.title", 0, 6, 12, BTSChannel.OUTPUT.by(90), BTSChannel.CONDENSATE.by(1)),
    OVERPOWER_LICENCE(
        // #tr gtnr.nuclear.upgrade.overpower_licence.label
        // # Overpower
        // # zh_CN 超功率
        "gtnr.nuclear.upgrade.overpower_licence.label",
        // #tr gtnr.nuclear.upgrade.overpower_licence.title
        // # Overpower Licence
        // # zh_CN 超功率运行许可
        "gtnr.nuclear.upgrade.overpower_licence.title", 1, 6, 12, BTSChannel.THROTTLE.by(2), BTSChannel.OUTPUT.by(60)),
    CLOSED_FUEL_CYCLE(
        // #tr gtnr.nuclear.upgrade.closed_fuel_cycle.label
        // # Closed Cyc
        // # zh_CN 闭式循环
        "gtnr.nuclear.upgrade.closed_fuel_cycle.label",
        // #tr gtnr.nuclear.upgrade.closed_fuel_cycle.title
        // # Closed Fuel Cycle
        // # zh_CN 闭式燃料循环
        "gtnr.nuclear.upgrade.closed_fuel_cycle.title", 2, 6, 10, BTSChannel.OUTPUT.by(70),
        BTSChannel.ANNEX_BATCH.by(250)),
    SYNCHRONOUS_CONDENSER(
        // #tr gtnr.nuclear.upgrade.synchronous_condenser.label
        // # Sync Cond
        // # zh_CN 调相
        "gtnr.nuclear.upgrade.synchronous_condenser.label",
        // #tr gtnr.nuclear.upgrade.synchronous_condenser.title
        // # Synchronous Condenser
        // # zh_CN 同步调相机
        "gtnr.nuclear.upgrade.synchronous_condenser.title", 3, 6, 8, BTSChannel.REDLINE.by(200),
        BTSChannel.RPM_GAIN.by(200));

    public static final int ROOT_BRANCH = -1;
    public static final int BRANCHES = 4;
    public static final int MAX_DEPTH = 6;
    public static final int TOTAL_COST = 112;

    public static final int BUTTON_W = 62;
    public static final int BUTTON_H = 16;
    public static final int TREE_WIDTH = 292;
    private static final int[] COLUMN_X = { 4, 76, 148, 220 };
    private static final int[] ROW_Y = { 6, 68, 130, 192, 254, 316, 378 };
    public static final int TREE_HEIGHT = ROW_Y[MAX_DEPTH] + BUTTON_H + 8;

    public static final BTSUpgrade[] VALUES = values();

    private final String labelKey;
    private final String titleKey;
    private final int branch;
    private final int depth;
    private final int cost;
    private final Effect[] effects;

    private BTSUpgrade[] prerequisites = new BTSUpgrade[0];
    private BTSUpgrade[] dependents = new BTSUpgrade[0];

    BTSUpgrade(String labelKey, String titleKey, int branch, int depth, int cost, Effect... effects) {
        this.labelKey = labelKey;
        this.titleKey = titleKey;
        this.branch = branch;
        this.depth = depth;
        this.cost = cost;
        this.effects = effects == null ? new Effect[0] : effects;
    }

    static {
        for (final BTSUpgrade node : VALUES) {
            if (node.depth == 0) continue;
            final List<BTSUpgrade> prereqs = new ArrayList<>(2);
            prereqs.add(node.depth == 1 ? COMMISSIONING : at(node.branch, node.depth - 1));
            // Capstones also require the next branch's depth-4 node.
            if (node.depth == MAX_DEPTH) {
                prereqs.add(at((node.branch + 1) % BRANCHES, 4));
            }
            node.prerequisites = prereqs.toArray(new BTSUpgrade[0]);
        }
        final List<List<BTSUpgrade>> inverted = new ArrayList<>(VALUES.length);
        for (int i = 0; i < VALUES.length; i++) {
            inverted.add(new ArrayList<BTSUpgrade>(2));
        }
        for (final BTSUpgrade node : VALUES) {
            for (final BTSUpgrade prereq : node.prerequisites) {
                inverted.get(prereq.ordinal())
                    .add(node);
            }
        }
        for (final BTSUpgrade node : VALUES) {
            node.dependents = inverted.get(node.ordinal())
                .toArray(new BTSUpgrade[0]);
        }
    }

    public String label() {
        return StatCollector.translateToLocal(labelKey);
    }

    public String title() {
        return StatCollector.translateToLocal(titleKey);
    }

    public int branch() {
        return branch;
    }

    public int depth() {
        return depth;
    }

    public int cost() {
        return cost;
    }

    public Effect[] effects() {
        return effects;
    }

    /** The purchased-node bit used by the server and client. NBT stores enum names instead. */
    public long bit() {
        return 1L << ordinal();
    }

    public BTSUpgrade[] prerequisites() {
        return prerequisites;
    }

    public BTSUpgrade[] dependents() {
        return dependents;
    }

    public BTSMilestone gateLine() {
        return branch < 0 ? null : BTSMilestone.values()[branch];
    }

    public int gateTier() {
        return branch < 0 ? 0 : depth;
    }

    public int treeX() {
        if (branch < 0) return (TREE_WIDTH - BUTTON_W) / 2;
        return COLUMN_X[branch];
    }

    public int treeY() {
        return ROW_Y[Math.max(0, Math.min(MAX_DEPTH, depth))];
    }

    public static BTSUpgrade at(int branch, int depth) {
        if (depth <= 0) return COMMISSIONING;
        for (final BTSUpgrade node : VALUES) {
            if (node.branch == branch && node.depth == depth) return node;
        }
        return COMMISSIONING;
    }

    public static BTSUpgrade byIndex(int index) {
        if (index < 0 || index >= VALUES.length) return null;
        return VALUES[index];
    }

    public static BTSUpgrade byName(String name) {
        if (name == null) return null;
        for (final BTSUpgrade node : VALUES) {
            if (node.name()
                .equals(name)) return node;
        }
        return null;
    }

    public static boolean owns(long mask, BTSUpgrade node) {
        return node != null && (mask & node.bit()) != 0L;
    }

    public static int pointsSpent(long mask) {
        int spent = 0;
        for (final BTSUpgrade node : VALUES) {
            if (owns(mask, node)) spent += node.cost;
        }
        return spent;
    }

    public static boolean prerequisitesMet(long mask, BTSUpgrade node) {
        for (final BTSUpgrade prereq : node.prerequisites) {
            if (!owns(mask, prereq)) return false;
        }
        return true;
    }

    public static boolean gateMet(long[] counters, BTSUpgrade node) {
        final BTSMilestone line = node.gateLine();
        if (line == null) return true;
        return BTSProgression.tier(counters, line) >= node.gateTier();
    }

    /** Removes upgrades whose prerequisites are missing, including any dependent upgrades. */
    public static long prune(long mask) {
        long pruned = mask;
        boolean changed = true;
        while (changed) {
            changed = false;
            for (final BTSUpgrade node : VALUES) {
                if (!owns(pruned, node)) continue;
                if (prerequisitesMet(pruned, node)) continue;
                pruned &= ~node.bit();
                changed = true;
            }
        }
        return pruned;
    }

    public static List<BTSUpgrade> owned(long mask) {
        final List<BTSUpgrade> list = new ArrayList<>();
        for (final BTSUpgrade node : VALUES) {
            if (owns(mask, node)) list.add(node);
        }
        return list;
    }

    public static int channel(long mask, BTSChannel channel) {
        int total = channel.base();
        for (final BTSUpgrade node : VALUES) {
            if (!owns(mask, node)) continue;
            for (final Effect effect : node.effects) {
                if (effect.channel() == channel) total += effect.delta();
            }
        }
        return total;
    }

    public String effectText() {
        if (effects.length == 0) {
            // #tr gtnr.nuclear.upgrade.effect.none
            // # no effect - the certificate that opens the tree
            // # zh_CN 用于开启升级树的证书
            return StatCollector.translateToLocal("gtnr.nuclear.upgrade.effect.none");
        }
        final StringBuilder out = new StringBuilder();
        for (final Effect effect : effects) {
            if (out.length() > 0) out.append(", ");
            out.append(effect.describe());
        }
        return out.toString();
    }

    public String prerequisiteText() {
        if (prerequisites.length == 0) return "";
        final StringBuilder out = new StringBuilder();
        for (final BTSUpgrade prereq : prerequisites) {
            if (out.length() > 0) out.append(" + ");
            out.append(prereq.title());
        }
        return out.toString();
    }

    public String gateText() {
        final BTSMilestone line = gateLine();
        if (line == null) return "";
        // #tr gtnr.nuclear.upgrade.gate
        // # %1$s tier %2$s
        // # zh_CN %1$s %2$s 级
        return StatCollector.translateToLocalFormatted("gtnr.nuclear.upgrade.gate", line.displayName(), gateTier());
    }

    public static String verdict(BTSUpgrade node, long mask, long[] counters) {
        if (owns(mask, node)) {
            for (final BTSUpgrade dependent : node.dependents()) {
                if (!owns(mask, dependent)) continue;
                if (!prerequisitesMet(mask & ~node.bit(), dependent)) {
                    // #tr gtnr.nuclear.upgrade.verdict.refund_dependent
                    // # OWNED: refund %s first, it hangs off this
                    // # zh_CN 已购买：请先退还依赖此项的 %s
                    return EnumChatFormatting.YELLOW + StatCollector
                        .translateToLocalFormatted("gtnr.nuclear.upgrade.verdict.refund_dependent", dependent.title());
                }
            }
            // #tr gtnr.nuclear.upgrade.verdict.refund
            // # OWNED: right-click to refund (free, always)
            // # zh_CN 已购买：右键免费退还
            return EnumChatFormatting.GREEN + StatCollector.translateToLocal("gtnr.nuclear.upgrade.verdict.refund");
        }
        if (!prerequisitesMet(mask, node)) {
            // #tr gtnr.nuclear.upgrade.verdict.prerequisite
            // # LOCKED: buy %s first
            // # zh_CN 未解锁：请先购买 %s
            return EnumChatFormatting.GRAY + StatCollector
                .translateToLocalFormatted("gtnr.nuclear.upgrade.verdict.prerequisite", node.prerequisiteText());
        }
        if (!gateMet(counters, node)) {
            // #tr gtnr.nuclear.upgrade.verdict.milestone
            // # LOCKED: the %s milestone opens this
            // # zh_CN 未解锁：需要达到里程碑 %s
            return EnumChatFormatting.GRAY
                + StatCollector.translateToLocalFormatted("gtnr.nuclear.upgrade.verdict.milestone", node.gateText());
        }
        final int free = BTSProgression.pointsEarned(counters) - pointsSpent(mask);
        if (free < node.cost()) {
            // #tr gtnr.nuclear.upgrade.verdict.points
            // # SHORT: %s more point(s) needed
            // # zh_CN 进度点不足：还需要 %s 点
            return EnumChatFormatting.YELLOW
                + StatCollector.translateToLocalFormatted("gtnr.nuclear.upgrade.verdict.points", node.cost() - free);
        }
        // #tr gtnr.nuclear.upgrade.verdict.buy
        // # AVAILABLE: left-click to buy
        // # zh_CN 可购买：点击左键购买
        return EnumChatFormatting.AQUA + StatCollector.translateToLocal("gtnr.nuclear.upgrade.verdict.buy");
    }

    public static String treeSummaryLine(long mask, long[] counters) {
        final int spent = pointsSpent(mask);
        final int earned = BTSProgression.pointsEarned(counters);
        final int held = owned(mask).size();
        final EnumChatFormatting color = held <= 0 ? EnumChatFormatting.GRAY : EnumChatFormatting.GOLD;
        // #tr gtnr.nuclear.upgrade.summary
        // # Upgrades %1$s/%2$s%3$s · %4$s/%5$s points spent · %6$s%7$s available
        // # zh_CN 升级 %1$s/%2$s%3$s · 已花费 %4$s/%5$s 点 · %6$s剩余 %7$s 点
        return color + StatCollector.translateToLocalFormatted(
            "gtnr.nuclear.upgrade.summary",
            held,
            VALUES.length,
            EnumChatFormatting.RESET,
            spent,
            TOTAL_COST,
            earned - spent >= 0 ? EnumChatFormatting.AQUA : EnumChatFormatting.RED,
            earned - spent) + EnumChatFormatting.RESET;
    }

    public static String treeEffectLine(long mask) {
        final StringBuilder out = new StringBuilder();
        for (final BTSChannel channel : BTSChannel.values()) {
            final int total = channel(mask, channel);
            if (total == channel.base()) continue;
            if (out.length() > 0) out.append(" · ");
            out.append(channel.describe(total - channel.base()));
        }
        if (out.length() == 0) {
            // #tr gtnr.nuclear.upgrade.effects.none
            // # Tree effects: none - nothing purchased, the plant runs stock
            // # zh_CN 升级效果：无。核电园区按基础参数运行。
            return EnumChatFormatting.GRAY + StatCollector.translateToLocal("gtnr.nuclear.upgrade.effects.none")
                + EnumChatFormatting.RESET;
        }
        // #tr gtnr.nuclear.upgrade.effects.list
        // # Tree effects: %1$s%2$s
        // # zh_CN 升级效果：%1$s%2$s
        return EnumChatFormatting.GREEN + StatCollector
            .translateToLocalFormatted("gtnr.nuclear.upgrade.effects.list", EnumChatFormatting.RESET, out);
    }
}
