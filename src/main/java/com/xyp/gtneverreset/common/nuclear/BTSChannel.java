package com.xyp.gtneverreset.common.nuclear;

import java.util.Locale;

import net.minecraft.util.StatCollector;

/** The nuclear plant properties affected by upgrade nodes. */
public enum BTSChannel {

    // #tr gtnr.nuclear.upgrade.channel.output
    // # plant output
    // # zh_CN 发电功率
    OUTPUT(1000, "gtnr.nuclear.upgrade.channel.output"),

    // #tr gtnr.nuclear.upgrade.channel.throttle
    // # control-rod cap
    // # zh_CN 控制棒上限
    THROTTLE(0, "gtnr.nuclear.upgrade.channel.throttle"),

    // #tr gtnr.nuclear.upgrade.channel.condensate
    // # feedwater condensate stages
    // # zh_CN 给水冷凝回收级数
    CONDENSATE(0, "gtnr.nuclear.upgrade.channel.condensate"),

    // #tr gtnr.nuclear.upgrade.channel.buffer
    // # steam buffer
    // # zh_CN 储汽缓冲量
    BUFFER(1000, "gtnr.nuclear.upgrade.channel.buffer"),

    // #tr gtnr.nuclear.upgrade.channel.rpm_gain
    // # cycle RPM gain
    // # zh_CN 每周期转速增幅
    RPM_GAIN(1000, "gtnr.nuclear.upgrade.channel.rpm_gain"),

    // #tr gtnr.nuclear.upgrade.channel.redline
    // # turbine redline
    // # zh_CN 汽轮机转速上限
    REDLINE(1000, "gtnr.nuclear.upgrade.channel.redline"),

    // #tr gtnr.nuclear.upgrade.channel.rotor_wear
    // # rotor life
    // # zh_CN 转子寿命
    ROTOR_WEAR(1000, "gtnr.nuclear.upgrade.channel.rotor_wear"),

    // #tr gtnr.nuclear.upgrade.channel.module_speed
    // # Derrick and Annex cycle speed
    // # zh_CN 开采井架和浓缩附楼运行速度
    MODULE_SPEED(1000, "gtnr.nuclear.upgrade.channel.module_speed"),

    // #tr gtnr.nuclear.upgrade.channel.annex_batch
    // # Annex batch
    // # zh_CN 浓缩附楼批量
    ANNEX_BATCH(1000, "gtnr.nuclear.upgrade.channel.annex_batch"),

    // #tr gtnr.nuclear.upgrade.channel.tantalum
    // # Derrick tantalum interval
    // # zh_CN 开采井架产钽间隔
    TANTALUM(0, "gtnr.nuclear.upgrade.channel.tantalum"),

    // #tr gtnr.nuclear.upgrade.channel.heat_sink
    // # heat rejection
    // # zh_CN 散热
    HEAT_SINK(0, "gtnr.nuclear.upgrade.channel.heat_sink"),

    // #tr gtnr.nuclear.upgrade.channel.decay_window
    // # decay-heat window
    // # zh_CN 余热持续时间
    DECAY_WINDOW(1000, "gtnr.nuclear.upgrade.channel.decay_window");

    private final int base;
    private final String subjectKey;

    BTSChannel(int base, String subjectKey) {
        this.base = base;
        this.subjectKey = subjectKey;
    }

    public int base() {
        return base;
    }

    private String subject() {
        return StatCollector.translateToLocal(subjectKey);
    }

    public Effect by(int delta) {
        return new Effect(this, delta);
    }

    public String describe(int delta) {
        if (delta <= 0) return "";
        switch (this) {
            case OUTPUT:
                // #tr gtnr.nuclear.upgrade.effect.output
                // # +%s%% plant output
                // # zh_CN 发电功率 +%s%%
                return StatCollector.translateToLocalFormatted(
                    "gtnr.nuclear.upgrade.effect.output",
                    String.format(Locale.ROOT, "%.1f", delta / 10.0));
            case THROTTLE:
                // #tr gtnr.nuclear.upgrade.effect.throttle
                // # rods +%s (N/24)
                // # zh_CN 控制棒 +%s（N/24）
                return StatCollector.translateToLocalFormatted("gtnr.nuclear.upgrade.effect.throttle", delta);
            case CONDENSATE:
                if (delta == 1) {
                    // #tr gtnr.nuclear.upgrade.effect.condensate_one
                    // # feedwater draw halved again
                    // # zh_CN 给水消耗再减半
                    return StatCollector.translateToLocal("gtnr.nuclear.upgrade.effect.condensate_one");
                }
                // #tr gtnr.nuclear.upgrade.effect.condensate
                // # feedwater draw shifted %s more stages
                // # zh_CN 给水消耗再减半 %s 次
                return StatCollector.translateToLocalFormatted("gtnr.nuclear.upgrade.effect.condensate", delta);
            case TANTALUM:
                if (delta == 1) {
                    // #tr gtnr.nuclear.upgrade.effect.tantalum_one
                    // # Derrick tantalum 1 load sooner
                    // # zh_CN 开采井架提前 1 批产钽
                    return StatCollector.translateToLocal("gtnr.nuclear.upgrade.effect.tantalum_one");
                }
                // #tr gtnr.nuclear.upgrade.effect.tantalum
                // # Derrick tantalum %s loads sooner
                // # zh_CN 开采井架提前 %s 批产钽
                return StatCollector.translateToLocalFormatted("gtnr.nuclear.upgrade.effect.tantalum", delta);
            case HEAT_SINK:
                // #tr gtnr.nuclear.upgrade.effect.heat_sink
                // # +%s heat/t bled off
                // # zh_CN 每刻散热 +%s
                return StatCollector.translateToLocalFormatted("gtnr.nuclear.upgrade.effect.heat_sink", delta);
            case ROTOR_WEAR:
                // #tr gtnr.nuclear.upgrade.effect.rotor_wear
                // # rotor wear rolled %s less often
                // # zh_CN 转子磨损概率降为原来的 1/%s
                return StatCollector.translateToLocalFormatted("gtnr.nuclear.upgrade.effect.rotor_wear", milli(delta));
            case MODULE_SPEED:
                // #tr gtnr.nuclear.upgrade.effect.module_speed
                // # Derrick and Annex cycles %s faster
                // # zh_CN 开采井架和浓缩附楼运行速度提高至原来的 %s
                return StatCollector
                    .translateToLocalFormatted("gtnr.nuclear.upgrade.effect.module_speed", milli(delta));
            case DECAY_WINDOW:
                // #tr gtnr.nuclear.upgrade.effect.decay_window
                // # decay-heat window %s shorter
                // # zh_CN 余热持续时间缩短至原来的 1/%s
                return StatCollector
                    .translateToLocalFormatted("gtnr.nuclear.upgrade.effect.decay_window", milli(delta));
            default:
                return subject() + " " + milli(delta);
        }
    }

    /** Formats a permille delta as an English multiplier, trimming trailing zeroes. */
    private static String milli(int delta) {
        String factor = String.format(Locale.ROOT, "%.2f", (1000 + delta) / 1000.0);
        while (factor.endsWith("0")) factor = factor.substring(0, factor.length() - 1);
        if (factor.endsWith(".")) factor = factor.substring(0, factor.length() - 1);
        return factor + "x";
    }

    public static final class Effect {

        private final BTSChannel channel;
        private final int delta;

        private Effect(BTSChannel channel, int delta) {
            this.channel = channel;
            this.delta = Math.max(0, delta);
        }

        public BTSChannel channel() {
            return channel;
        }

        public int delta() {
            return delta;
        }

        public String describe() {
            return channel.describe(delta);
        }
    }
}
