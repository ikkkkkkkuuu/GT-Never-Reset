package com.xyp.gtneverreset.common.nuclear;

import java.util.Locale;

import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

/** The four nuclear campaign milestones and their tier thresholds. */
public enum BTSMilestone {

    UPTIME(
        // #tr gtnr.nuclear.milestone.uptime.name
        // # UPTIME
        // # zh_CN 运行时间
        "gtnr.nuclear.milestone.uptime.name",
        // #tr gtnr.nuclear.milestone.uptime.unit
        // # generating ticks
        // # zh_CN 发电刻
        "gtnr.nuclear.milestone.uptime.unit", "btsProgUpTicks",
        new long[] { 72_000L, 144_000L, 288_000L, 576_000L, 1_152_000L, 2_304_000L, 4_608_000L },
        new int[] { 1000, 1020, 1050, 1090, 1150, 1150, 1150, 1150 }, new String[] {
            // #tr gtnr.nuclear.milestone.uptime.grant.1
            // # +2.0% output
            // # zh_CN 发电功率 +2.0%
            "gtnr.nuclear.milestone.uptime.grant.1",
            // #tr gtnr.nuclear.milestone.uptime.grant.2
            // # +5.0% output
            // # zh_CN 发电功率 +5.0%
            "gtnr.nuclear.milestone.uptime.grant.2",
            // #tr gtnr.nuclear.milestone.uptime.grant.3
            // # +9.0% output
            // # zh_CN 发电功率 +9.0%
            "gtnr.nuclear.milestone.uptime.grant.3",
            // #tr gtnr.nuclear.milestone.uptime.grant.4
            // # +15.0% output
            // # zh_CN 发电功率 +15.0%
            "gtnr.nuclear.milestone.uptime.grant.4",
            // #tr gtnr.nuclear.milestone.uptime.grant.5
            // # CONDENSATE RECOVERY I - feedwater draw halved again
            // # zh_CN 冷凝回收 I - 给水消耗再减半
            "gtnr.nuclear.milestone.uptime.grant.5",
            // #tr gtnr.nuclear.milestone.uptime.grant.6
            // # STEAM ACCUMULATOR - the steam buffer holds 1.6x the cycles
            // # zh_CN 储汽罐 - 储汽缓冲量提高到 1.6 倍
            "gtnr.nuclear.milestone.uptime.grant.6",
            // #tr gtnr.nuclear.milestone.uptime.grant.7
            // # CONDENSATE RECOVERY II - feedwater draw quartered again
            // # zh_CN 冷凝回收 II - 给水消耗再降至四分之一
            "gtnr.nuclear.milestone.uptime.grant.7" }),

    BURNUP(
        // #tr gtnr.nuclear.milestone.burnup.name
        // # BURNUP
        // # zh_CN 燃耗
        "gtnr.nuclear.milestone.burnup.name",
        // #tr gtnr.nuclear.milestone.burnup.unit
        // # fuel segments
        // # zh_CN 燃料段
        "gtnr.nuclear.milestone.burnup.unit", "btsProgBurnup",
        new long[] { 2_000L, 5_000L, 13_000L, 34_000L, 88_000L, 230_000L, 600_000L },
        new int[] { 1000, 1030, 1070, 1120, 1200, 1200, 1200, 1200 }, new String[] {
            // #tr gtnr.nuclear.milestone.burnup.grant.1
            // # +3.0% output
            // # zh_CN 发电功率 +3.0%
            "gtnr.nuclear.milestone.burnup.grant.1",
            // #tr gtnr.nuclear.milestone.burnup.grant.2
            // # +7.0% output
            // # zh_CN 发电功率 +7.0%
            "gtnr.nuclear.milestone.burnup.grant.2",
            // #tr gtnr.nuclear.milestone.burnup.grant.3
            // # +12.0% output
            // # zh_CN 发电功率 +12.0%
            "gtnr.nuclear.milestone.burnup.grant.3",
            // #tr gtnr.nuclear.milestone.burnup.grant.4
            // # +20.0% output
            // # zh_CN 发电功率 +20.0%
            "gtnr.nuclear.milestone.burnup.grant.4",
            // #tr gtnr.nuclear.milestone.burnup.grant.5
            // # CONTROL ROD WITHDRAWAL I - rods up to 26/24
            // # zh_CN 控制棒抽出 I - 上限升至 26/24
            "gtnr.nuclear.milestone.burnup.grant.5",
            // #tr gtnr.nuclear.milestone.burnup.grant.6
            // # CONTROL ROD WITHDRAWAL II - rods up to 28/24
            // # zh_CN 控制棒抽出 II - 上限升至 28/24
            "gtnr.nuclear.milestone.burnup.grant.6",
            // #tr gtnr.nuclear.milestone.burnup.grant.7
            // # CONTROL ROD WITHDRAWAL III - rods up to 30/24
            // # zh_CN 控制棒抽出 III - 上限升至 30/24
            "gtnr.nuclear.milestone.burnup.grant.7" }),

    REPROCESSING(
        // #tr gtnr.nuclear.milestone.reprocessing.name
        // # ORE PROCESSING
        // # zh_CN 矿石处理
        "gtnr.nuclear.milestone.reprocessing.name",
        // #tr gtnr.nuclear.milestone.reprocessing.unit
        // # Derrick loads + Annex batches
        // # zh_CN 开采井架与浓缩附楼的处理批次
        "gtnr.nuclear.milestone.reprocessing.unit", "btsProgReproc",
        new long[] { 250L, 700L, 1_900L, 5_200L, 14_000L, 38_000L, 100_000L },
        new int[] { 1000, 1020, 1045, 1070, 1100, 1100, 1100, 1100 }, new String[] {
            // #tr gtnr.nuclear.milestone.reprocessing.grant.1
            // # +2.0% output
            // # zh_CN 发电功率 +2.0%
            "gtnr.nuclear.milestone.reprocessing.grant.1",
            // #tr gtnr.nuclear.milestone.reprocessing.grant.2
            // # +4.5% output
            // # zh_CN 发电功率 +4.5%
            "gtnr.nuclear.milestone.reprocessing.grant.2",
            // #tr gtnr.nuclear.milestone.reprocessing.grant.3
            // # +7.0% output
            // # zh_CN 发电功率 +7.0%
            "gtnr.nuclear.milestone.reprocessing.grant.3",
            // #tr gtnr.nuclear.milestone.reprocessing.grant.4
            // # +10.0% output
            // # zh_CN 发电功率 +10.0%
            "gtnr.nuclear.milestone.reprocessing.grant.4",
            // #tr gtnr.nuclear.milestone.reprocessing.grant.5
            // # DEEP CUT - Derrick tantalum every 3rd load
            // # zh_CN 深层开采 - 开采井架每 3 批产出一次钽
            "gtnr.nuclear.milestone.reprocessing.grant.5",
            // #tr gtnr.nuclear.milestone.reprocessing.grant.6
            // # PROCESS INTENSIFICATION - Derrick and Annex cycles -20%
            // # zh_CN 强化处理 - 开采井架与浓缩附楼的处理周期缩短 20%
            "gtnr.nuclear.milestone.reprocessing.grant.6",
            // #tr gtnr.nuclear.milestone.reprocessing.grant.7
            // # YIELD UPLIFT - Annex batch x1.2 yellowcake
            // # zh_CN 增产 - 浓缩附楼的黄饼批量提高至 1.2 倍
            "gtnr.nuclear.milestone.reprocessing.grant.7" }),

    TURBINE(
        // #tr gtnr.nuclear.milestone.turbine.name
        // # TURBINE
        // # zh_CN 汽轮机
        "gtnr.nuclear.milestone.turbine.name",
        // #tr gtnr.nuclear.milestone.turbine.unit
        // # perfect cycles
        // # zh_CN 完美周期
        "gtnr.nuclear.milestone.turbine.unit", "btsProgPerfect",
        new long[] { 1_800L, 5_000L, 15_000L, 45_000L, 135_000L, 400_000L, 1_200_000L },
        new int[] { 1000, 1025, 1050, 1085, 1120, 1120, 1120, 1120 }, new String[] {
            // #tr gtnr.nuclear.milestone.turbine.grant.1
            // # +2.5% output
            // # zh_CN 发电功率 +2.5%
            "gtnr.nuclear.milestone.turbine.grant.1",
            // #tr gtnr.nuclear.milestone.turbine.grant.2
            // # +5.0% output
            // # zh_CN 发电功率 +5.0%
            "gtnr.nuclear.milestone.turbine.grant.2",
            // #tr gtnr.nuclear.milestone.turbine.grant.3
            // # +8.5% output
            // # zh_CN 发电功率 +8.5%
            "gtnr.nuclear.milestone.turbine.grant.3",
            // #tr gtnr.nuclear.milestone.turbine.grant.4
            // # +12.0% output
            // # zh_CN 发电功率 +12.0%
            "gtnr.nuclear.milestone.turbine.grant.4",
            // #tr gtnr.nuclear.milestone.turbine.grant.5
            // # OVERSPEED TRIM I - redline may be set to 13,500 (RPM Limit field); gain follows it
            // # zh_CN 超速调校 I - 转速上限可设为 13,500 RPM，转速增量随之提高
            "gtnr.nuclear.milestone.turbine.grant.5",
            // #tr gtnr.nuclear.milestone.turbine.grant.6
            // # OVERSPEED TRIM II - redline may be set to 15,000 (RPM Limit field); gain follows it
            // # zh_CN 超速调校 II - 转速上限可设为 15,000 RPM，转速增量随之提高
            "gtnr.nuclear.milestone.turbine.grant.6",
            // #tr gtnr.nuclear.milestone.turbine.grant.7
            // # BLADE METALLURGY - rotor wear rolled half as often
            // # zh_CN 叶片冶金 - 转子磨损判定频率减半
            "gtnr.nuclear.milestone.turbine.grant.7" });

    public static final int MAX_TIER = 7;
    private static final double TICKS_PER_HOUR = 72_000.0;

    private final String displayKey;
    private final String unitKey;
    private final String nbtKey;
    private final long[] thresholds;
    private final int[] multMilli;
    private final String[] grantKeys;

    BTSMilestone(String displayKey, String unitKey, String nbtKey, long[] thresholds, int[] multMilli,
        String[] grantKeys) {
        this.displayKey = displayKey;
        this.unitKey = unitKey;
        this.nbtKey = nbtKey;
        this.thresholds = thresholds;
        this.multMilli = multMilli;
        this.grantKeys = grantKeys;
    }

    public String displayName() {
        return StatCollector.translateToLocal(displayKey);
    }

    public String unit() {
        return StatCollector.translateToLocal(unitKey);
    }

    public String nbtKey() {
        return nbtKey;
    }

    public long threshold(int tier) {
        if (tier <= 0) return 0L;
        return thresholds[Math.min(tier, MAX_TIER) - 1];
    }

    public long nextThreshold(int tier) {
        return tier >= MAX_TIER ? -1L : thresholds[Math.max(0, tier)];
    }

    public int tierOf(long counter) {
        int tier = 0;
        for (final long threshold : thresholds) {
            if (counter >= threshold) tier++;
            else break;
        }
        return Math.min(MAX_TIER, tier);
    }

    public int multiplierMilli(int tier) {
        return multMilli[Math.max(0, Math.min(MAX_TIER, tier))];
    }

    public String grant(int tier) {
        if (tier <= 0 || tier > MAX_TIER) return "";
        return StatCollector.translateToLocal(grantKeys[tier - 1]);
    }

    public String grantName(int tier) {
        final String full = grant(tier);
        final int dash = full.indexOf(" - ");
        return dash < 0 ? full : full.substring(0, dash);
    }

    public static int points(int tier) {
        final int t = Math.max(0, Math.min(MAX_TIER, tier));
        return t * (t + 1) / 2;
    }

    /** Progress from the current tier to the next in permille. A maxed milestone returns 1000. */
    public int progressPermille(long counter) {
        final int tier = tierOf(counter);
        if (tier >= MAX_TIER) return 1000;
        final long floor = threshold(tier);
        final long ceiling = nextThreshold(tier);
        if (ceiling <= floor) return 1000;
        if (counter <= floor) return 0;
        return (int) Math.max(0L, Math.min(1000L, (counter - floor) * 1000L / (ceiling - floor)));
    }

    private String amount(long value, boolean withUnit) {
        if (this == UPTIME) {
            // #tr gtnr.nuclear.milestone.hours
            // # %s h
            // # zh_CN %s 小时
            return StatCollector.translateToLocalFormatted(
                "gtnr.nuclear.milestone.hours",
                String.format(Locale.ROOT, "%.1f", value / TICKS_PER_HOUR));
        }
        return String.format(Locale.ROOT, "%,d", value) + (withUnit ? " " + unit() : "");
    }

    public static String milestoneLine(BTSMilestone line, long counter) {
        final int tier = line.tierOf(counter);
        final long next = line.nextThreshold(tier);
        final EnumChatFormatting color = tier >= MAX_TIER ? EnumChatFormatting.LIGHT_PURPLE
            : tier >= 5 ? EnumChatFormatting.GREEN : tier > 0 ? EnumChatFormatting.AQUA : EnumChatFormatting.GRAY;
        // #tr gtnr.nuclear.milestone.line
        // # %1$s T%2$s/%3$s%4$s · %5$s
        // # zh_CN %1$s %2$s/%3$s 级%4$s · %5$s
        final String heading = color + StatCollector.translateToLocalFormatted(
            "gtnr.nuclear.milestone.line",
            line.displayName(),
            tier,
            MAX_TIER,
            EnumChatFormatting.RESET,
            line.amount(counter, true));
        if (next < 0) {
            // #tr gtnr.nuclear.milestone.maxed
            // # MAXED
            // # zh_CN 已满级
            return heading + " · "
                + EnumChatFormatting.LIGHT_PURPLE
                + StatCollector.translateToLocal("gtnr.nuclear.milestone.maxed")
                + EnumChatFormatting.RESET;
        }
        // #tr gtnr.nuclear.milestone.next
        // # {\\SPACE}-> %1$s (%2$s%%) · %3$snext: %4$s
        // # zh_CN {\\SPACE}→ %1$s（%2$s%%） · %3$s下一级：%4$s
        return heading + StatCollector.translateToLocalFormatted(
            "gtnr.nuclear.milestone.next",
            line.amount(next, false),
            line.progressPermille(counter) / 10,
            EnumChatFormatting.GRAY,
            line.nextGrantText(tier)) + EnumChatFormatting.RESET;
    }

    private String nextGrantText(int tier) {
        final String next = grant(tier + 1);
        final int nowMilli = multiplierMilli(tier);
        if (tier <= 0 || multiplierMilli(tier + 1) <= nowMilli) return next;
        // #tr gtnr.nuclear.milestone.current_grant
        // # %1$s (now +%2$s%%)
        // # zh_CN %1$s（当前 +%2$s%%）
        return StatCollector.translateToLocalFormatted(
            "gtnr.nuclear.milestone.current_grant",
            next,
            String.format(Locale.ROOT, "%.1f", (nowMilli - 1000) / 10.0));
    }

    public static String milestoneSummaryLine(long[] counters) {
        int tiers = 0;
        for (final BTSMilestone line : values()) {
            tiers += line.tierOf(BTSProgression.counterOf(counters, line));
        }
        final EnumChatFormatting color = tiers <= 0 ? EnumChatFormatting.GRAY : EnumChatFormatting.GOLD;
        // #tr gtnr.nuclear.milestone.summary
        // # Milestones %1$s/%2$s%3$s · plant output x%4$s · %5$s/112 progression points earned
        // # zh_CN 里程碑 %1$s/%2$s%3$s · 发电功率 ×%4$s · 已获得 %5$s/112 进度点
        return color + StatCollector.translateToLocalFormatted(
            "gtnr.nuclear.milestone.summary",
            tiers,
            MAX_TIER * values().length,
            EnumChatFormatting.RESET,
            String.format(Locale.ROOT, "%.3f", BTSProgression.outputMilli(counters) / 1000.0),
            BTSProgression.pointsEarned(counters));
    }

    public static String milestoneUnlockLine(long[] counters) {
        final StringBuilder out = new StringBuilder();
        for (final BTSMilestone line : values()) {
            final int tier = line.tierOf(BTSProgression.counterOf(counters, line));
            for (int t = 5; t <= tier; t++) {
                if (out.length() > 0) out.append(" · ");
                out.append(line.grantName(t));
            }
        }
        if (out.length() == 0) {
            // #tr gtnr.nuclear.milestone.unlock.none
            // # Unlocks: none yet - the first arrives at tier 5 on any line
            // # zh_CN 尚无解锁。任一里程碑达到 5 级可获得首个解锁项。
            return EnumChatFormatting.GRAY + StatCollector.translateToLocal("gtnr.nuclear.milestone.unlock.none")
                + EnumChatFormatting.RESET;
        }
        // #tr gtnr.nuclear.milestone.unlock.list
        // # Unlocked: %1$s%2$s
        // # zh_CN 已解锁：%1$s%2$s
        return EnumChatFormatting.GREEN + StatCollector
            .translateToLocalFormatted("gtnr.nuclear.milestone.unlock.list", EnumChatFormatting.RESET, out);
    }
}
