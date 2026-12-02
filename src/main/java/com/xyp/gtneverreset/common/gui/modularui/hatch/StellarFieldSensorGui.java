package com.xyp.gtneverreset.common.gui.modularui.hatch;

import static gregtech.api.metatileentity.BaseTileEntity.TOOLTIP_DELAY;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.DoubleSyncValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.xyp.gtneverreset.common.gui.modularui.BTSFormat;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit;
import com.xyp.gtneverreset.common.machine.eye.field.FieldReadout;
import com.xyp.gtneverreset.common.machine.hatch.BeyondStellarFieldSensorHatch;
import com.xyp.gtneverreset.common.quasar.QuasarSensorChannel;

import gregtech.api.modularui2.GTGuiTextures;

/**
 * Controller GUI cleanup (controller-gui-spec.md §5.10): the Stellar Field Sensor Hatch's GUI on the hatch layout. The
 * readout box (40 high) names the channel and the output it drives, shows the reading (a ±120 zone gauge for the
 * signed channels: P, Θ, Ω, Π, the T5 setpoint error, W, Λ, the quasar's E; a bar for the 0-max channels, the
 * unbounded ones against the window w; a lamp for the zone, warnings and upkeep) with the threshold as a yellow tick,
 * and the rule ("ON above +10.0" or "Analog 0-15, w 120"). Under it the Channel cycle, Above / Below, Digital /
 * Analog, Invert, the threshold and the window w. Every word is a lang key ({@code beyondthestars.gui.sensor.*}).
 * <p>
 * P4 (merged in from master): the channel list is the host's (the Eye's field channels, or the Quasar Engine's disc
 * channels, {@code qchannel.*} keys), so the channel button asks the server for the next channel of whichever machine
 * publishes; the window w and invert are rows of their own.
 */
public class StellarFieldSensorGui extends BTSHatchGui<BeyondStellarFieldSensorHatch> {

    private static final String K = "gtneverreset.beyond_the_stars.gui.sensor.";
    /** The synced "no reading" value (a finite comparison holds for it, unlike NaN). */
    private static final double NO_READING = Double.NEGATIVE_INFINITY;
    /** Readout lines (box-relative y): the channel, the reading, the rule. */
    private static final int Y_CHANNEL = 5, Y_VALUE = 16, Y_RULE = 28;
    /** Zone lamp fills, Resonant .. Breach (the zone text colours). */
    private static final int[] ZONE_FILL = { 0xFF55FF55, 0xFF55FFFF, 0xFFFFFF55, 0xFFFFAA00, 0xFFFF5555 };

    private IntSyncValue channel, count, host, output, window;
    private BooleanSyncValue lessThan, analog, invert;
    private DoubleSyncValue threshold, reading;

    public StellarFieldSensorGui(BeyondStellarFieldSensorHatch sensor) {
        super(sensor);
    }

    @Override
    protected int readoutHeight() {
        return 40;
    }

    /** Two control rows more than the hatch layout's four (Invert, Window): 36 px, rounded to 30 + the slack. */
    @Override
    protected int panelHeight() {
        return PANEL_H + 30;
    }

    // ================================================================================ channels

    /** The kind of readout a channel draws. */
    enum Kind {
        GAUGE,
        BAR,
        LAMP
    }

    /** What a lamp channel means. */
    enum Lamp {
        NONE,
        ZONE,
        UPKEEP,
        WARN
    }

    /** One channel of a host, as the GUI draws it. */
    static final class Ch {

        /** Lang key suffix ({@code channel.p}, {@code qchannel.mass}). */
        final String key;
        final Kind kind;
        final Lamp lamp;
        /** A bar's full scale; 0: the window w is the full scale (unbounded values). */
        final double scale;
        /** A 0-100 health value (the health colour rule). */
        final boolean health;

        Ch(String key, Kind kind, Lamp lamp, double scale, boolean health) {
            this.key = key;
            this.kind = kind;
            this.lamp = lamp;
            this.scale = scale;
            this.health = health;
        }

        /** The window w sets the analog scale (signed channels: ±w; unbounded: 0..w). */
        boolean usesWindow() {
            return kind == Kind.GAUGE || (kind == Kind.BAR && scale <= 0);
        }
    }

    static Ch eyeChannel(FieldReadout.Channel c) {
        final String key = "channel." + c.name()
            .toLowerCase(Locale.ROOT);
        if (c.gauge) return new Ch(key, Kind.GAUGE, Lamp.NONE, 0, false);
        switch (c) {
            case ZONE:
                return new Ch(key, Kind.LAMP, Lamp.ZONE, 4, false);
            case UPKEEP_OK:
                return new Ch(key, Kind.LAMP, Lamp.UPKEEP, 1, false);
            case WARN_PLUS:
            case WARN_MINUS:
            case WARN_ANY:
                return new Ch(key, Kind.LAMP, Lamp.WARN, 1, false);
            case SHIELD:
            case INTEGRITY:
            case STABILITY:
                return new Ch(key, Kind.BAR, Lamp.NONE, 100, true);
            default:
                return new Ch(key, Kind.BAR, Lamp.NONE, c.max, false);
        }
    }

    static Ch quasarChannel(QuasarSensorChannel c) {
        final String key = "qchannel." + c.name()
            .toLowerCase(Locale.ROOT);
        switch (c) {
            case ZONE:
                return new Ch(key, Kind.LAMP, Lamp.ZONE, 4, false);
            case ERUPT_WARN:
                return new Ch(key, Kind.LAMP, Lamp.WARN, 1, false);
            case INTEGRITY:
            case STABILITY:
                return new Ch(key, Kind.BAR, Lamp.NONE, 100, true);
            default:
                switch (c.kind) {
                    case SIGNED:
                        return new Ch(key, Kind.GAUGE, Lamp.NONE, 0, false);
                    case OPEN:
                        return new Ch(key, Kind.BAR, Lamp.NONE, 0, false);
                    default:
                        return new Ch(key, Kind.BAR, Lamp.NONE, c.max, false);
                }
        }
    }

    /** The channel {@code ordinal} of {@code host}. */
    static Ch channelOf(BeyondStellarFieldSensorHatch.Host host, int ordinal) {
        if (host == BeyondStellarFieldSensorHatch.Host.QUASAR) return quasarChannel(QuasarSensorChannel.of(ordinal));
        final FieldReadout.Channel[] all = FieldReadout.Channel.values();
        return eyeChannel(all[Math.floorMod(ordinal, all.length)]);
    }

    // ================================================================================ text (client and bench)

    public static String channelName(Ch c) {
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.p
        // # P (pressure)
        // # zh_CN P（压力）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.theta
        // # Θ (temperature)
        // # zh_CN Θ（温度）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.omega
        // # Ω (spin)
        // # zh_CN Ω（自旋）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.pi
        // # Π (polarity)
        // # zh_CN Π（极性）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.shield
        // # A (agent shield)
        // # zh_CN A（药剂护盾）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.integrity
        // # Integrity
        // # zh_CN 完整度
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.stability
        // # Stability
        // # zh_CN 稳定性
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.zone
        // # Zone (0 Resonant .. 4 Breach)
        // # zh_CN 区间（0 共振至 4 破裂）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.warn_plus
        // # Event warning +
        // # zh_CN 正向事件预警
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.warn_minus
        // # Event warning -
        // # zh_CN 负向事件预警
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.warn_any
        // # Event warning (any)
        // # zh_CN 任意事件预警
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.upkeep_ok
        // # Upkeep OK
        // # zh_CN 维持供给充足
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.setpoint_error
        // # T5 setpoint error
        // # zh_CN T5 设定点误差
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.w
        // # W (rail warp, T7+)
        // # zh_CN W（轨道翘曲，T7+）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.lambda
        // # Λ (tidal shear, T8)
        // # zh_CN Λ（潮汐剪切，T8）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.beta
        // # β (bursts / demand)
        // # zh_CN β（脉冲通量／需求）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.link_streak
        // # Link streak %% (of 30 min)
        // # zh_CN 链路已保持时间（30 分钟的百分比）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.link_mean
        // # Link 60 s mean, Bu/t (x 10^13 = EU/t)
        // # zh_CN 链路 60 秒均值，Bu/t（×10^13 转为 EU/t）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.slot_progress
        // # Planet slots progress %%
        // # zh_CN 行星槽位进度百分比
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.countdown
        // # Countdown, s (-1 none)
        // # zh_CN 倒计时，秒（-1 表示无）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.v
        // # V (infall, T9)
        // # zh_CN V（内落，T9）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.beam_rho
        // # ρ (pellet beam power)
        // # zh_CN ρ（弹丸束流功率）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.beam_gev
        // # Energy per pellet (EeV)
        // # zh_CN 单颗弹丸能量（EeV）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.hold_rating
        // # Beam stability rating (0–12)
        // # zh_CN 束流维持能力（0–12）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.flow_size
        // # Active or warned flow size (0–12)
        // # zh_CN 当前或预警的星系流规模（0–12）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.galaxies
        // # Galaxies captured
        // # zh_CN 已捕获星系数
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.deep_link_streak
        // # Deep Link streak (percent of 30 min)
        // # zh_CN 深空链路持续进度（占 30 分钟的百分比）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.tip2
        // # The channels are the machine's: the Eye's field, or a Quasar Engine's disc. Gauges -120..+120; 0-100 values; the zone 0-4; flags 0 or 1.
        // # zh_CN 通道由主机决定，读取和谐之眼稳定场或类星体吸积盘。仪表 -120 至 +120，数值 0–100，区间 0–4，标志为 0 或 1。
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.e
        // # E (Eddington balance)
        // # zh_CN E（爱丁顿平衡）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.phi
        // # Φ (horizon flux, 0-100)
        // # zh_CN Φ（视界通量，0–100）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.lambda
        // # λ (Eddington ratio)
        // # zh_CN λ（爱丁顿比）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.spin
        // # a (spin)
        // # zh_CN a（自旋）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.mass
        // # M (hole mass, SM)
        // # zh_CN M（黑洞质量，SM）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.mass_cap
        // # M / coil cap (%%)
        // # zh_CN M／线圈上限百分比
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.g_total
        // # Bursts, both jets (Bu/t; x 10^13 = EU/t)
        // # zh_CN 双喷流通量（Bu/t，×10^13 转为 EU/t）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.g_top
        // # Bursts, top jet (Bu/t; x 10^13 = EU/t)
        // # zh_CN 顶部喷流通量（Bu/t，×10^13 转为 EU/t）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.g_bottom
        // # Bursts, bottom jet (Bu/t; x 10^13 = EU/t)
        // # zh_CN 底部喷流通量（Bu/t，×10^13 转为 EU/t）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.zone
        // # Zone (0 Resonant .. 4 Breach)
        // # zh_CN 区间（0 共振至 4 破裂）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.integrity
        // # Disc Integrity
        // # zh_CN 吸积盘完整度
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.stability
        // # Stability (100 - |E|)
        // # zh_CN 稳定性（100 - |E|）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.erupt_warn
        // # Eruption warning (Φ >= 90)
        // # zh_CN 喷发预警（Φ ≥ 90）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.erupt_seconds
        // # Seconds to the next eruption
        // # zh_CN 距离下次喷发的秒数
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.link_sigma
        // # σ of the best-fed host
        // # zh_CN 供给最高主机的 σ
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.link_streak
        // # Link streak (%% of 30 min)
        // # zh_CN 链路已保持时间（30 分钟的百分比）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.mass_safe
        // # M / safe limit (%%)
        // # zh_CN M／安全上限百分比
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.mass_top
        // # M / band top (%%)
        // # zh_CN M／质量段上限百分比
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.band_x
        // # Band position x (0-1)
        // # zh_CN 质量段位置 x（0–1）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.intake_disc
        // # Intake: Disc (L/s)
        // # zh_CN 吸积盘吸入量（L/s）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.intake_hold
        // # Intake: Hold-up (L/s)
        // # zh_CN 维持吸入量（L/s）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.intake_growth
        // # Intake: Growth (L/s)
        // # zh_CN 增长吸入量（L/s）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.intake_cap
        // # Intake (%% of the 5x cap)
        // # zh_CN 吸入量（5 倍上限的百分比）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.hold_cover
        // # Hold-up coverage (%%)
        // # zh_CN 维持供给率
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.mass_rate
        // # Mass change (%% per hour)
        // # zh_CN 质量变化（每小时百分比）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.buffer_seconds
        // # Accretion Buffer (seconds)
        // # zh_CN 吸积缓冲（秒）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.overdrive
        // # Overdrive level (%%)
        // # zh_CN 超驱等级百分比
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.overdrive_cover
        // # Overdrive upkeep paid (%%)
        // # zh_CN 超驱维持供给率
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.overdrive_upkeep
        // # Overdrive upkeep, each fluid (L/s)
        // # zh_CN 超驱维持消耗（每种流体，L/s）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.output_x
        // # Output multiplier X (x1 = 9.8e16 EU/t)
        // # zh_CN 输出倍率 X（×1 = 9.8e16 EU/t）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.unbound_n
        // # Unbound doublings n
        // # zh_CN 无界倍增次数 n
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.anchor_cover
        // # Anchor coverage (%%)
        // # zh_CN 锚定供给率
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.shedding
        // # Shedding (15 / 0)
        // # zh_CN 质量脱落（15／0）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.qchannel.sm_link_ready
        // # Supermassive Link source ready (15 / 0)
        // # zh_CN 超大质量链路源就绪（15／0）
        // @formatter:on
        return tr(K + c.key);
    }

    public static String hostName(BeyondStellarFieldSensorHatch.Host h) {
        return tr(
            // #tr gtneverreset.beyond_the_stars.gui.sensor.host.eye
            // # Eye of Harmony
            // # zh_CN 和谐之眼
            // #tr gtneverreset.beyond_the_stars.gui.sensor.host.quasar
            // # Quasar Engine
            // # zh_CN 类星体引擎
            K + "host."
                + h.name()
                    .toLowerCase(Locale.ROOT));
    }

    /** "out 15" in green, or dark grey at 0. */
    public static String outText(int out) {
        // #tr gtneverreset.beyond_the_stars.gui.sensor.out
        // # out %s
        // # zh_CN 输出 %s
        return (out > 0 ? "§a" : "§8") + tr(K + "out", out);
    }

    /** A threshold or reading as the channel prints it: signed for a gauge, one decimal otherwise. */
    public static String fmt(Ch c, double v) {
        return c.kind == Kind.GAUGE ? BTSFormat.signed(v) : BTSFormat.fmt1(v);
    }

    /** A bar's full scale: its own, or the window for an unbounded value. */
    static double scale(Ch c, int w) {
        return c.scale > 0 ? c.scale : Math.max(1, w);
    }

    /** The reading's value text, coloured: zone colour for a gauge, the health rule for a 0-100 channel. */
    public static String valueText(Ch c, double v) {
        switch (c.kind) {
            case GAUGE:
                return BTSGuiKit.gaugeValue(v, 0);
            case BAR:
                return (c.health ? BTSGuiKit.healthText(v) : "") + BTSFormat.fmt1(v);
            default:
                return "";
        }
    }

    /** A lamp channel's text: the zone's name, or the flag's state. */
    public static String lampText(Ch c, double v) {
        switch (c.lamp) {
            case ZONE:
                return tr("gtneverreset.beyond_the_stars.gui.zone." + Math.max(0, Math.min(4, (int) Math.round(v))));
            case UPKEEP:
                // #tr gtneverreset.beyond_the_stars.gui.sensor.upkeep.met
                // # Upkeep met
                // # zh_CN 维持供给充足
                // #tr gtneverreset.beyond_the_stars.gui.sensor.upkeep.short
                // # Upkeep short
                // # zh_CN 维持供给不足
                return tr(K + (v > 0 ? "upkeep.met" : "upkeep.short"));
            default:
                // #tr gtneverreset.beyond_the_stars.gui.sensor.warn.on
                // # Event warned
                // # zh_CN 事件预警
                // #tr gtneverreset.beyond_the_stars.gui.sensor.warn.off
                // # No warning
                // # zh_CN 无预警
                return tr(K + (v > 0 ? "warn.on" : "warn.off"));
        }
    }

    /** A lamp channel's fill: the zone colour; a warning red; upkeep green when met, red when short. */
    public static int lampFill(Ch c, double v) {
        switch (c.lamp) {
            case ZONE:
                return ZONE_FILL[Math.max(0, Math.min(4, (int) Math.round(v)))];
            case UPKEEP:
                return v > 0 ? BTSGuiKit.LAMP_ON : BTSGuiKit.LAMP_FAULT;
            default:
                return v > 0 ? BTSGuiKit.LAMP_FAULT : BTSGuiKit.LAMP_OFF;
        }
    }

    /** "ON above +10.0", "ON below 40.0", "Analog 0-15" or "Analog 0-15, w 120"; ", inverted" when inverted. */
    public static String ruleText(Ch c, boolean below, boolean isAnalog, double t, int w, boolean inv) {
        final String r;
        // #tr gtneverreset.beyond_the_stars.gui.sensor.rule.analogw
        // # Analog 0-15, w %s
        // # zh_CN 模拟量 0–15，窗口 %s
        // #tr gtneverreset.beyond_the_stars.gui.sensor.rule.analog
        // # Analog 0-15
        // # zh_CN 模拟量 0–15
        if (isAnalog) r = c.usesWindow() ? tr(K + "rule.analogw", w) : tr(K + "rule.analog");
        // #tr gtneverreset.beyond_the_stars.gui.sensor.rule.below
        // # ON below %s
        // # zh_CN 低于 %s 时开启
        // #tr gtneverreset.beyond_the_stars.gui.sensor.rule.above
        // # ON above %s
        // # zh_CN 高于 %s 时开启
        else r = tr(K + (below ? "rule.below" : "rule.above"), fmt(c, t));
        // #tr gtneverreset.beyond_the_stars.gui.sensor.rule.inverted
        // # , inverted
        // # zh_CN ，已反相
        return inv ? r + tr(K + "rule.inverted") : r;
    }

    public static String comparatorLabel(boolean below) {
        // #tr gtneverreset.beyond_the_stars.gui.sensor.below
        // # On BELOW the threshold
        // # zh_CN 低于阈值时开启
        // #tr gtneverreset.beyond_the_stars.gui.sensor.above
        // # On ABOVE the threshold
        // # zh_CN 高于阈值时开启
        return tr(K + (below ? "below" : "above"));
    }

    public static String modeLabel(boolean isAnalog) {
        // #tr gtneverreset.beyond_the_stars.gui.sensor.analog
        // # Analog 0-15
        // # zh_CN 模拟量 0–15
        // #tr gtneverreset.beyond_the_stars.gui.sensor.digital
        // # Digital 15 / 0
        // # zh_CN 数字量 15／0
        return tr(K + (isAnalog ? "analog" : "digital"));
    }

    public static String invertLabel(boolean inv) {
        // #tr gtneverreset.beyond_the_stars.gui.sensor.inverted
        // # Inverted (15 - output)
        // # zh_CN 反相（15 - 输出）
        // #tr gtneverreset.beyond_the_stars.gui.sensor.notinverted
        // # Not inverted
        // # zh_CN 正常输出
        return tr(K + (inv ? "inverted" : "notinverted"));
    }

    /** The readout and the control labels as text, from the hatch itself (server bench; same words as the GUI). */
    public static List<String> benchLines(BeyondStellarFieldSensorHatch h) {
        final List<String> out = new ArrayList<>();
        final Ch c = channelOf(h.getHost(), h.getChannelOrdinal());
        final double v = h.getLastValue();
        out.add("[" + channelName(c) + "]  " + outText(h.currentOutput()) + "  (" + hostName(h.getHost()) + ")");
        // #tr gtneverreset.beyond_the_stars.gui.sensor.noreading
        // # No reading (machine dark or silent)
        // # zh_CN 尚无读数，主机未运行或未发出信号
        if (Double.isNaN(v)) out.add(tr(K + "noreading"));
        else if (c.kind == Kind.LAMP) out.add("(lamp " + Integer.toHexString(lampFill(c, v)) + ") " + lampText(c, v));
        else out.add(
            "(" + c.kind.name()
                .toLowerCase(Locale.ROOT)
                + (c.kind == Kind.BAR ? " of " + BTSFormat.fmt1(scale(c, h.getWindow())) : "")
                + ") "
                + valueText(c, v)
                + (h.isAnalog() ? "" : ", tick " + fmt(c, h.getThreshold())));
        out.add(ruleText(c, h.isLessThan(), h.isAnalog(), h.getThreshold(), h.getWindow(), h.isInvert()));
        // #tr gtneverreset.beyond_the_stars.gui.sensor.channelrow
        // # Channel: %s
        // # zh_CN 通道：%s
        out.add(tr(K + "channelrow", channelName(c)));
        out.add(comparatorLabel(h.isLessThan()));
        out.add(modeLabel(h.isAnalog()));
        out.add(invertLabel(h.isInvert()));
        // #tr gtneverreset.beyond_the_stars.gui.sensor.threshold
        // # Threshold
        // # zh_CN 阈值
        out.add("[" + fmt(c, h.getThreshold()) + "] " + tr(K + "threshold"));
        // #tr gtneverreset.beyond_the_stars.gui.sensor.window
        // # Window w
        // # zh_CN 窗口 w
        out.add("[" + h.getWindow() + "] " + tr(K + "window"));
        return out;
    }

    // ================================================================================ readout

    @Override
    protected void addReadout(ParentWidget<?> box, PanelSyncManager syncManager) {
        channel = new IntSyncValue(machine::getChannelOrdinal, machine::setChannelOrdinal).allowC2S();
        count = new IntSyncValue(machine::channelCount);
        host = new IntSyncValue(
            () -> machine.getHost()
                .ordinal());
        lessThan = new BooleanSyncValue(machine::isLessThan, machine::setLessThan).allowC2S();
        analog = new BooleanSyncValue(machine::isAnalog, machine::setAnalog).allowC2S();
        invert = new BooleanSyncValue(machine::isInvert, machine::setInvert).allowC2S();
        window = new IntSyncValue(machine::getWindow, machine::setWindow).allowC2S();
        threshold = new DoubleSyncValue(machine::getThreshold, machine::setThreshold).allowC2S();
        // NaN (no reading) never equals itself, so MUI2's change check would resend it every tick: sync a sentinel
        // that compares equal instead
        reading = new DoubleSyncValue(() -> {
            final double v = machine.getLastValue();
            return Double.isNaN(v) ? NO_READING : v;
        });
        output = new IntSyncValue(machine::currentOutput);
        syncManager.syncValue("btsSensorChannel", channel);
        syncManager.syncValue("btsSensorCount", count);
        syncManager.syncValue("btsSensorHost", host);
        syncManager.syncValue("btsSensorLessThan", lessThan);
        syncManager.syncValue("btsSensorAnalog", analog);
        syncManager.syncValue("btsSensorInvert", invert);
        syncManager.syncValue("btsSensorWindow", window);
        syncManager.syncValue("btsSensorThreshold", threshold);
        syncManager.syncValue("btsSensorReading", reading);
        syncManager.syncValue("btsSensorOutput", output);

        box.child(
            line(
                Y_CHANNEL,
                () -> channelName(ch()),
                BTSGuiKit.VALUE,
                () -> outText(output.getIntValue()),
                BTSGuiKit.VALUE,
                true).tooltipDynamic(t -> {
                    t.addLine(channelName(ch()));
                    // #tr gtneverreset.beyond_the_stars.gui.sensor.host
                    // # Machine: %s
                    // # zh_CN 主机：%s
                    t.addLine("§7" + tr(K + "host", hostName(host())));
                    // #tr gtneverreset.beyond_the_stars.gui.sensor.out.tip
                    // # The redstone the hatch puts out on all six sides now
                    // # zh_CN 此仓当前向六个面输出的红石强度
                    t.addLine("§7" + tr(K + "out.tip"));
                })
                    .tooltipAutoUpdate(true));
        box.child(line(Y_VALUE, () -> tr(K + "noreading"), BTSGuiKit.DIM, null, 0).setEnabledIf(w -> !hasReading()));
        box.child(
            gaugeLine(Y_VALUE, this::value, this::tickValue, () -> valueText(ch(), value()))
                .setEnabledIf(w -> hasReading() && ch().kind == Kind.GAUGE));
        box.child(
            barLine(
                Y_VALUE,
                () -> value() / scale(ch(), window.getIntValue()),
                () -> Double.isNaN(tickValue()) ? Double.NaN : tickValue() / scale(ch(), window.getIntValue()),
                () -> ch().health ? BTSGuiKit.healthGrad(value()) : BTSGuiKit.Grad.BLUE,
                () -> valueText(ch(), value())).setEnabledIf(w -> hasReading() && ch().kind == Kind.BAR));
        box.child(
            lampLine(Y_VALUE, () -> lampFill(ch(), value()), () -> lampText(ch(), value()), () -> "")
                .setEnabledIf(w -> hasReading() && ch().kind == Kind.LAMP));
        box.child(
            line(
                Y_RULE,
                () -> ruleText(
                    ch(),
                    lessThan.getBoolValue(),
                    analog.getBoolValue(),
                    threshold.getDoubleValue(),
                    window.getIntValue(),
                    invert.getBoolValue()),
                BTSGuiKit.LABEL,
                null,
                0));
    }

    private boolean hasReading() {
        final double v = reading.getDoubleValue();
        return !Double.isNaN(v) && v != NO_READING;
    }

    private double value() {
        return hasReading() ? reading.getDoubleValue() : 0;
    }

    /** The threshold tick, or NaN in analog mode (the threshold is ignored there). */
    private double tickValue() {
        return analog.getBoolValue() ? Double.NaN : threshold.getDoubleValue();
    }

    // ================================================================================ controls

    @Override
    protected void addControls(Flow column, PanelSyncManager syncManager) {
        // the host's channel count changes with the host (Eye 20, quasar 16), so this is a plain button that steps
        // through the synced count rather than a fixed-state cycle button
        final ButtonWidget<?> next = new ButtonWidget<>().size(BUTTON)
            .overlay(GTGuiTextures.OVERLAY_BUTTON_CYCLIC)
            .onMousePressed(b -> {
                final int n = Math.max(1, count.getIntValue());
                final int step = b == 1 ? n - 1 : 1;
                channel.setIntValue(Math.floorMod(channel.getIntValue() + step, n));
                return true;
            });
        next.tooltip(t -> {
            // #tr gtneverreset.beyond_the_stars.gui.sensor.channel.tip
            // # Click: next channel; right-click: previous
            // # zh_CN 左键下一个通道，右键上一个通道
            t.addLine(tr(K + "channel.tip"));
            t.addLine("§7" + tr(K + "channel.tip2"));
        })
            .tooltipShowUpTimer(TOOLTIP_DELAY);
        column.child(controlRow(next, BUTTON, () -> tr(K + "channelrow", channelName(ch()))));
        column.child(
            toggleRow(
                lessThan,
                GTGuiTextures.OVERLAY_BUTTON_REDSTONE_ON,
                GTGuiTextures.OVERLAY_BUTTON_REDSTONE_OFF,
                () -> comparatorLabel(lessThan.getBoolValue()),
                // #tr gtneverreset.beyond_the_stars.gui.sensor.comparator.tip
                // # Digital: 15 while the reading is past the threshold, else 0
                // # zh_CN 数字模式在读数越过阈值时输出 15，否则为 0。
                t -> t.addLine(tr(K + "comparator.tip"))));
        column.child(
            toggleRow(
                analog,
                GTGuiTextures.OVERLAY_BUTTON_REDSTONE_ON,
                GTGuiTextures.OVERLAY_BUTTON_REDSTONE_OFF,
                () -> modeLabel(analog.getBoolValue()),
                t -> {
                    // #tr gtneverreset.beyond_the_stars.gui.sensor.mode.tip
                    // # Analog: 0-15 across the channel's range (the threshold is ignored)
                    // # zh_CN 模拟模式按通道范围映射为 0–15。
                    t.addLine(tr(K + "mode.tip"));
                // @formatter:off
                    // #tr gtneverreset.beyond_the_stars.gui.sensor.mode.tip2
                    // # Gauges map -w..+w, unbounded values 0..w (the window); 0-100 values, zone 0-4 = 0/4/8/11/15; flags give 15 when set.
                    // # zh_CN 仪表映射 -w 至 +w，无界数值映射 0 至 w，百分比映射 0–100。区间 0–4 对应 0／4／8／11／15。标志为真时输出 15。
                    // @formatter:on
                    t.addLine("§7" + tr(K + "mode.tip2"));
                }));
        column.child(
            toggleRow(
                invert,
                GTGuiTextures.OVERLAY_BUTTON_REDSTONE_ON,
                GTGuiTextures.OVERLAY_BUTTON_REDSTONE_OFF,
                () -> invertLabel(invert.getBoolValue()),
                // #tr gtneverreset.beyond_the_stars.gui.sensor.invert.tip
                // # Inverted: the hatch puts out 15 - output (digital or analog)
                // # zh_CN 反相时，数字量或模拟量均按 15 减去读数计算。
                t -> t.addLine(tr(K + "invert.tip"))));
        column.child(
            fieldRow(
                new TextFieldWidget()
                    .numbersDouble(
                        val -> Math.min(
                            BeyondStellarFieldSensorHatch.THRESHOLD_LIMIT,
                            Math.max(-BeyondStellarFieldSensorHatch.THRESHOLD_LIMIT, val)))
                    .value(threshold),
                40,
                () -> tr(K + "threshold"),
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.sensor.threshold.tip
                // # In the channel's own units (a gauge -120..+120, 0-100, the zone 0-4, a flag 0 or 1, SM, Bu/t (x 10^13 = EU/t), L/s, seconds)
                // # zh_CN 使用当前通道的单位：仪表 -120 至 +120，数值 0–100，区间 0–4，标志为 0 或 1，也可使用 SM、Bu/t、L/s 或秒。
                // @formatter:on
                t -> t.addLine(tr(K + "threshold.tip"))));
        column.child(
            fieldRow(
                new TextFieldWidget()
                    .numbersInt(BeyondStellarFieldSensorHatch.WINDOW_MIN, BeyondStellarFieldSensorHatch.WINDOW_MAX)
                    .value(window),
                40,
                () -> tr(K + "window"),
                t -> {
                    // #tr gtneverreset.beyond_the_stars.gui.sensor.window.tip
                    // # 1-2,000,000,000, default 120: the analog scale
                    // # zh_CN 模拟量比例，范围 1–2,000,000,000，默认 120。
                    t.addLine(tr(K + "window.tip"));
                // @formatter:off
                    // #tr gtneverreset.beyond_the_stars.gui.sensor.window.tip2
                    // # A gauge maps -w..+w onto 0-15; an unbounded value (mass, Bu/t, seconds, σ) maps 0..w.
                    // # zh_CN 仪表把 -w 至 +w 映射到 0–15。质量、Bu/t、秒或 σ 等无界值则映射 0 至 w。
                    // @formatter:on
                    t.addLine("§7" + tr(K + "window.tip2"));
                }));
    }

    private BeyondStellarFieldSensorHatch.Host host() {
        final BeyondStellarFieldSensorHatch.Host[] all = BeyondStellarFieldSensorHatch.Host.values();
        return all[Math.floorMod(host.getIntValue(), all.length)];
    }

    private Ch ch() {
        return channelOf(host(), channel.getIntValue());
    }
}
