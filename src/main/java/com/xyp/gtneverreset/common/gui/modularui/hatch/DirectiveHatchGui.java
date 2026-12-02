package com.xyp.gtneverreset.common.gui.modularui.hatch;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.cleanroommc.modularui.screen.RichTooltip;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit;
import com.xyp.gtneverreset.common.machine.directive.DirectiveSet;
import com.xyp.gtneverreset.common.machine.hatch.BeyondDirectiveHatch;

import gregtech.api.modularui2.GTGuiTextures;

/**
 * Controller GUI cleanup (controller-gui-spec.md §5.10): the Directive Hatch's GUI on the hatch layout. The readout
 * box (66 high) says which set the hatch reports and for which machine, the four bits as lamps (lit while on) with
 * their names, and the code with the redstone it drives; on a control set, the input it reads and the setpoint that
 * drives. Under it the Set and Output cycles, Invert and the window field. The panel is 234 high so nothing overlaps
 * the inventory.
 * <p>
 * Every word is a lang key ({@code beyondthestars.gui.directive.*}); the bit names and the control line come from
 * the host (runtime text it shares with the scanner and OpenComputers, spec Q6).
 */
public class DirectiveHatchGui extends BTSHatchGui<BeyondDirectiveHatch> {

    private static final String K = "gtneverreset.beyond_the_stars.gui.directive.";
    /**
     * Readout lines (box-relative y): the set, the four bits one per row, the code. One bit per row (it was two per
     * row): the Status and Transition names ("Buffers short", "Ready: load the next core") were cut to 70 px stubs
     * in the dev client, round 1.
     */
    private static final int Y_SET = 5, Y_BITS1 = 16, Y_BITS2 = 26, Y_CODE = 56;

    private IntSyncValue set, output, code, out, host, controlIn;
    private BooleanSyncValue invert;
    private IntSyncValue window;
    private StringSyncValue controlLine;
    private final StringSyncValue[] labels = new StringSyncValue[4];

    public DirectiveHatchGui(BeyondDirectiveHatch hatch) {
        super(hatch);
    }

    @Override
    protected int readoutHeight() {
        return 66;
    }

    /** 20 more than the hatch layout's 214: the box grew by two lamp rows and the controls still clear the slots. */
    @Override
    protected int panelHeight() {
        return PANEL_H + 20;
    }

    // ================================================================================ text (client and bench)

    /** The set's short name for the readout ("Trims", "Setpoint (control)"): the host is on the right. */
    public static String setShort(DirectiveSet s) {
        return tr(
            // #tr gtneverreset.beyond_the_stars.gui.directive.short.eye_trims
            // # Trims
            // # zh_CN 调节
            // #tr gtneverreset.beyond_the_stars.gui.directive.short.eye_status
            // # Status
            // # zh_CN 状态
            // #tr gtneverreset.beyond_the_stars.gui.directive.short.eye_transition
            // # Transition
            // # zh_CN 跃迁
            // #tr gtneverreset.beyond_the_stars.gui.directive.short.eye_dial
            // # Dial (control)
            // # zh_CN 时间倍率（控制）
            // #tr gtneverreset.beyond_the_stars.gui.directive.short.eye_feed
            // # Feed (control)
            // # zh_CN 进料（控制）
            // #tr gtneverreset.beyond_the_stars.gui.directive.short.kerr_hole
            // # Hole
            // # zh_CN 黑洞
            // #tr gtneverreset.beyond_the_stars.gui.directive.short.kerr_status
            // # Status
            // # zh_CN 状态
            // #tr gtneverreset.beyond_the_stars.gui.directive.short.kerr_setpoint
            // # Setpoint (control)
            // # zh_CN 设定值（控制）
            // #tr gtneverreset.beyond_the_stars.gui.directive.short.quasar_disc
            // # Disc
            // # zh_CN 吸积盘
            // #tr gtneverreset.beyond_the_stars.gui.directive.short.quasar_horizon
            // # Horizon
            // # zh_CN 视界
            // #tr gtneverreset.beyond_the_stars.gui.directive.short.eye_field
            // # Field (T7+)
            // # zh_CN 场（T7 以上）
            // #tr gtneverreset.beyond_the_stars.gui.directive.short.eye_events
            // # Events (T7+)
            // # zh_CN 事件（T7 以上）
            // #tr gtneverreset.beyond_the_stars.gui.directive.short.eye_galaxy_transition
            // # Galaxy Transition
            // # zh_CN 星系跃迁
            // #tr gtneverreset.beyond_the_stars.gui.directive.short.eye_slots
            // # Slots
            // # zh_CN 槽位
            // #tr gtneverreset.beyond_the_stars.gui.directive.short.eye_flow
            // # Flow (T9)
            // # zh_CN 星系流（T9）
            K + "short."
                + s.name()
                    .toLowerCase(Locale.ROOT));
    }

    /** The set's full name ("Eye: Trims"), as the Set row and the tooltip give it. */
    public static String setName(DirectiveSet s) {
        return tr(
            // #tr gtneverreset.beyond_the_stars.gui.directive.set.eye_trims
            // # Eye: Trims
            // # zh_CN 和谐之眼：调节
            // #tr gtneverreset.beyond_the_stars.gui.directive.set.eye_status
            // # Eye: Status
            // # zh_CN 和谐之眼：状态
            // #tr gtneverreset.beyond_the_stars.gui.directive.set.eye_transition
            // # Eye: Transition
            // # zh_CN 和谐之眼：跃迁
            // #tr gtneverreset.beyond_the_stars.gui.directive.set.eye_dial
            // # Eye: control the time dial
            // # zh_CN 和谐之眼：控制时间刻度
            // #tr gtneverreset.beyond_the_stars.gui.directive.set.eye_feed
            // # Eye: control the HSM feed
            // # zh_CN 和谐之眼：控制超致密恒星混合物供给
            // #tr gtneverreset.beyond_the_stars.gui.directive.set.kerr_hole
            // # Kerr: Hole
            // # zh_CN 克尔：黑洞
            // #tr gtneverreset.beyond_the_stars.gui.directive.set.kerr_status
            // # Kerr: Status
            // # zh_CN 克尔：状态
            // #tr gtneverreset.beyond_the_stars.gui.directive.set.kerr_setpoint
            // # Kerr: control the mass setpoint
            // # zh_CN 克尔：控制质量设定值
            // #tr gtneverreset.beyond_the_stars.gui.directive.set.tip
            // # Click: next set for this machine; right-click: previous
            // # zh_CN 左击切换到该机器的下一组，右击切换到上一组
            // #tr gtneverreset.beyond_the_stars.gui.directive.set.quasar_disc
            // # Quasar: Disc
            // # zh_CN 类星体：吸积盘
            // #tr gtneverreset.beyond_the_stars.gui.directive.set.quasar_horizon
            // # Quasar: Horizon
            // # zh_CN 类星体：事件视界
            // #tr gtneverreset.beyond_the_stars.gui.directive.set.eye_field
            // # Eye: Field (T7+)
            // # zh_CN 和谐之眼：稳定场（T7+）
            // #tr gtneverreset.beyond_the_stars.gui.directive.set.eye_events
            // # Eye: Events (T7+)
            // # zh_CN 和谐之眼：事件（T7+）
            // #tr gtneverreset.beyond_the_stars.gui.directive.set.eye_galaxy_transition
            // # Eye: Galaxy Transition
            // # zh_CN 和谐之眼：星系跃迁
            // #tr gtneverreset.beyond_the_stars.gui.directive.set.eye_slots
            // # Eye: Slots
            // # zh_CN 和谐之眼：槽位
            // #tr gtneverreset.beyond_the_stars.gui.directive.set.eye_flow
            // # Eye: Galactic Flow (T9)
            // # zh_CN 和谐之眼：星系流（T9）
            K + "set."
                + s.name()
                    .toLowerCase(Locale.ROOT));
    }

    public static String outputName(DirectiveSet.Output o) {
        return tr(
            // #tr gtneverreset.beyond_the_stars.gui.directive.mode.code
            // # Code (strength = code)
            // # zh_CN 编码（信号强度等于编码）
            // #tr gtneverreset.beyond_the_stars.gui.directive.mode.bit1
            // # Bit 1 only (15 / 0)
            // # zh_CN 仅第 1 位（15 / 0）
            // #tr gtneverreset.beyond_the_stars.gui.directive.mode.bit2
            // # Bit 2 only (15 / 0)
            // # zh_CN 仅第 2 位（15 / 0）
            // #tr gtneverreset.beyond_the_stars.gui.directive.mode.bit3
            // # Bit 3 only (15 / 0)
            // # zh_CN 仅第 3 位（15 / 0）
            // #tr gtneverreset.beyond_the_stars.gui.directive.mode.bit4
            // # Bit 4 only (15 / 0)
            // # zh_CN 仅第 4 位（15 / 0）
            // #tr gtneverreset.beyond_the_stars.gui.directive.mode.any
            // # Any bit (15 / 0)
            // # zh_CN 任意一位（15 / 0）
            K + "mode."
                + o.name()
                    .toLowerCase(Locale.ROOT));
    }

    /** The machine the hatch reports for, or "§6no machine" when none is pushing. */
    public static String hostName(DirectiveSet.Host h) {
        return (h == DirectiveSet.Host.NONE ? "§6" : "") + tr(
            // #tr gtneverreset.beyond_the_stars.gui.directive.host.none
            // # no machine
            // # zh_CN 无主机
            // #tr gtneverreset.beyond_the_stars.gui.directive.host.eye
            // # Eye of Harmony
            // # zh_CN 和谐之眼
            // #tr gtneverreset.beyond_the_stars.gui.directive.host.kerr
            // # Kerr Engine
            // # zh_CN 克尔能层引擎
            // #tr gtneverreset.beyond_the_stars.gui.directive.host.quasar
            // # Quasar Engine
            // # zh_CN 类星体引擎
            K + "host."
                + h.name()
                    .toLowerCase(Locale.ROOT));
    }

    /** A bit lamp's text: its value (1, 2, 4, 8) and its name. */
    public static String bitText(int bit, String label) {
        return (1 << bit) + " " + label;
    }

    /** The code line's left text. */
    public static String codeLeft(boolean reporting, int code) {
        // #tr gtneverreset.beyond_the_stars.gui.directive.code
        // # Code %s
        // # zh_CN 编码 %s
        // #tr gtneverreset.beyond_the_stars.gui.directive.nomachine
        // # No machine reporting
        // # zh_CN 尚未连接主机
        return reporting ? tr(K + "code", code) : "§6" + tr(K + "nomachine");
    }

    /** The code line's right text: green while it drives a signal, dark grey at 0. */
    public static String codeRight(int redstone) {
        // #tr gtneverreset.beyond_the_stars.gui.directive.redstone
        // # redstone %s
        // # zh_CN 红石信号 %s
        return (redstone > 0 ? "§a" : "§8") + tr(K + "redstone", redstone);
    }

    public static String inputLeft(int in) {
        // #tr gtneverreset.beyond_the_stars.gui.directive.input
        // # Input %s
        // # zh_CN 输入 %s
        return tr(K + "input", in);
    }

    public static String windowLabel(DirectiveSet s) {
        return tr(
            // #tr gtneverreset.beyond_the_stars.gui.directive.window
            // # Window w: %s
            // # zh_CN 窗口 w：%s
            K + "window",
            tr(
            // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.directive.window.kerr
                // # bolt reserve, minutes
                // # zh_CN 螺栓储备，可用分钟数
                // #tr gtneverreset.beyond_the_stars.gui.directive.window.eye
                // # gauge band, ±w
                // # zh_CN 仪表范围 ±w
                // #tr gtneverreset.beyond_the_stars.gui.directive.window.tip
                // # 1-60, default 10: the Eye's gauge band ±w, the Kerr's bolt reserve in minutes, the quasar's E band ±w
                // # zh_CN 范围 1–60，默认 10。对和谐之眼为仪表范围 ±w，对克尔为螺栓储备分钟数，对类星体为 E 值范围 ±w。
                // #tr gtneverreset.beyond_the_stars.gui.directive.window.quasar
                // # the disc's E band, ±w
                // # zh_CN 吸积盘 E 值范围 ±w
                // @formatter:on
                K + (s.host == DirectiveSet.Host.KERR ? "window.kerr"
                    : s.host == DirectiveSet.Host.QUASAR ? "window.quasar" : "window.eye")));
    }

    public static String outputLabel(DirectiveSet s, DirectiveSet.Output o) {
        // #tr gtneverreset.beyond_the_stars.gui.directive.output.none
        // # Output: none (a control input reads redstone 1-15)
        // # zh_CN 无输出（控制输入读取 1–15 强度的红石信号）
        // #tr gtneverreset.beyond_the_stars.gui.directive.output
        // # Output: %s
        // # zh_CN 输出：%s
        return s.control ? tr(K + "output.none") : tr(K + "output", outputName(o));
    }

    public static String invertLabel(boolean inv) {
        // #tr gtneverreset.beyond_the_stars.gui.directive.inverted
        // # Inverted (15 - output)
        // # zh_CN 反相（15 − 输出）
        // #tr gtneverreset.beyond_the_stars.gui.directive.notinverted
        // # Not inverted
        // # zh_CN 正相
        return tr(K + (inv ? "inverted" : "notinverted"));
    }

    /** The readout and the control labels as text, from the hatch itself (server bench; same words as the GUI). */
    public static List<String> benchLines(BeyondDirectiveHatch h) {
        final List<String> out = new ArrayList<>();
        final DirectiveSet s = h.getSet();
        final DirectiveSet.Host host = h.getHost();
        out.add("[" + setShort(s) + "]  " + hostName(host));
        if (s.control) {
            out.add(inputLeft(h.getControlIn()) + "  |  " + h.getControlLine());
            // #tr gtneverreset.beyond_the_stars.gui.directive.control.hint1
            // # Redstone 1-15 sets it
            // # zh_CN 信号强度 1–15 会更新设置
            out.add(tr(K + "control.hint1"));
            // #tr gtneverreset.beyond_the_stars.gui.directive.control.hint2
            // # 0 leaves the GUI's value
            // # zh_CN 信号强度为 0 时沿用界面设置
            out.add(tr(K + "control.hint2"));
        } else {
            final int c = h.currentCode();
            final StringBuilder b = new StringBuilder();
            for (int i = 0; i < 4; i++) {
                b.append((c & (1 << i)) != 0 ? "(on) " : "(  ) ")
                    .append(bitText(i, h.label(i)))
                    .append(i == 1 ? "\n" : "   ");
            }
            for (String l : b.toString()
                .split("\n")) out.add(l.trim());
            out.add(codeLeft(host != DirectiveSet.Host.NONE, c) + "  |  " + codeRight(h.currentOutput()));
        }
        // #tr gtneverreset.beyond_the_stars.gui.directive.setrow
        // # Set: %s
        // # zh_CN 指令集：%s
        out.add(tr(K + "setrow", setName(s)));
        out.add(outputLabel(s, h.getOutput()));
        out.add(invertLabel(h.isInvert()));
        out.add("[" + h.getWindow() + "] " + windowLabel(s));
        return out;
    }

    // ================================================================================ readout

    @Override
    protected void addReadout(ParentWidget<?> box, PanelSyncManager syncManager) {
        // the server setter skips on to the host's next set in the direction the button moved (left click +1, right
        // click -1, B-72), so a cycle never lands on a foreign set and a backward cycle wraps to the host's last one
        set = new IntSyncValue(machine::getSetOrdinal, v -> {
            final DirectiveSet.Host h = machine.getHost();
            final int n = DirectiveSet.VALUES.length;
            final int step = Math.floorMod(v - machine.getSetOrdinal(), n) == n - 1 ? -1 : 1;
            int o = v;
            for (int i = 0; i < n; i++) {
                final DirectiveSet s = DirectiveSet.VALUES[Math.floorMod(o, n)];
                if (h == DirectiveSet.Host.NONE || s.host == h) break;
                o += step;
            }
            machine.setSetOrdinal(o);
        }).allowC2S();
        output = new IntSyncValue(machine::getOutputOrdinal, machine::setOutputOrdinal).allowC2S();
        invert = new BooleanSyncValue(machine::isInvert, machine::setInvert).allowC2S();
        window = new IntSyncValue(machine::getWindow, machine::setWindow).allowC2S();
        code = new IntSyncValue(machine::currentCode);
        out = new IntSyncValue(machine::currentOutput);
        host = new IntSyncValue(
            () -> machine.getHost()
                .ordinal());
        controlIn = new IntSyncValue(machine::getControlIn);
        controlLine = new StringSyncValue(machine::getControlLine);
        for (int i = 0; i < 4; i++) {
            final int bit = i;
            labels[i] = new StringSyncValue(() -> machine.label(bit));
            syncManager.syncValue("btsDirLabel" + i, labels[i]);
        }
        syncManager.syncValue("btsDirSet", set);
        syncManager.syncValue("btsDirOutput", output);
        syncManager.syncValue("btsDirInvert", invert);
        syncManager.syncValue("btsDirWindow", window);
        syncManager.syncValue("btsDirCode", code);
        syncManager.syncValue("btsDirOut", out);
        syncManager.syncValue("btsDirHostId", host);
        syncManager.syncValue("btsDirControlIn", controlIn);
        syncManager.syncValue("btsDirControlLine", controlLine);

        box.child(
            line(Y_SET, () -> setShort(set()), BTSGuiKit.VALUE, () -> hostName(host()), BTSGuiKit.LABEL)
                .tooltipDynamic(this::setTooltip)
                .tooltipAutoUpdate(true));
        // an output set: the four bits as lamps, then the code and the redstone it drives
        for (int i = 0; i < 4; i++) {
            final int bit = i;
            box.child(
                lamp(
                    TEXT_X,
                    Y_BITS1 + 10 * i,
                    TEXT_W,
                    () -> (code.getIntValue() & (1 << bit)) != 0,
                    () -> bitText(bit, set() == DirectiveSet.EYE_FLOW ? flowBit(bit) : labels[bit].getStringValue()))
                        .setEnabledIf(w -> !set().control));
        }
        box.child(
            line(
                Y_CODE,
                () -> codeLeft(host() != DirectiveSet.Host.NONE, code.getIntValue()),
                BTSGuiKit.LABEL,
                () -> codeRight(out.getIntValue()),
                BTSGuiKit.VALUE).setEnabledIf(w -> !set().control));
        // a control set: the input it reads and the setpoint that drives, then how
        box.child(
            line(
                Y_BITS1,
                () -> inputLeft(controlIn.getIntValue()),
                BTSGuiKit.VALUE,
                () -> "§b" + controlLine.getStringValue(),
                BTSGuiKit.VALUE).setEnabledIf(w -> set().control));
        box.child(
            line(Y_BITS2, () -> tr(K + "control.hint1"), BTSGuiKit.DIM, null, 0).setEnabledIf(w -> set().control));
        box.child(
            line(Y_BITS2 + 10, () -> tr(K + "control.hint2"), BTSGuiKit.DIM, null, 0).setEnabledIf(w -> set().control));
    }

    private static String flowBit(int bit) {
        // #tr gtneverreset.beyond_the_stars.gui.directive.flow.0
        // # V high: fire faster
        // # zh_CN V 偏高：加快发射
        // #tr gtneverreset.beyond_the_stars.gui.directive.flow.1
        // # V low: fire slower
        // # zh_CN V 偏低：减慢发射
        // #tr gtneverreset.beyond_the_stars.gui.directive.flow.2
        // # Galactic Flow approaching and accepted
        // # zh_CN 已接纳即将到来的星系流
        // #tr gtneverreset.beyond_the_stars.gui.directive.flow.3
        // # Beam starved: pellets low or idle
        // # zh_CN 束流缺乏供给：弹丸库存低或未发射
        return tr(K + "flow." + bit);
    }

    private void setTooltip(RichTooltip t) {
        t.addLine(setName(set()));
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.gui.directive.nomachine.tip
        // # Place it in an Eye Sensor (n) or plinth (d) socket, a Kerr utility socket (u) or a Quasar control-box socket (d).
        // # zh_CN 安装于和谐之眼的传感器位（n）或基座仓位（d）、克尔的通用仓位（u），或类星体的控制箱仓位（d）。
        // @formatter:on
        if (host() == DirectiveSet.Host.NONE) t.addLine("§7" + tr(K + "nomachine.tip"));
    }

    // ================================================================================ controls

    @Override
    protected void addControls(Flow column, PanelSyncManager syncManager) {
        column.child(
            cycleRow(
                set,
                DirectiveSet.VALUES.length,
                () -> tr(K + "setrow", setName(set())),
                t -> t.addLine(tr(K + "set.tip"))));
        column.child(
            cycleRow(
                output,
                DirectiveSet.Output.VALUES.length,
                () -> outputLabel(set(), DirectiveSet.Output.of(output.getIntValue())),
                t -> {
                    // #tr gtneverreset.beyond_the_stars.gui.directive.output.tip
                    // # What the hatch puts out on every side:
                    // # zh_CN 仓室各面输出的信号如下：
                    t.addLine(tr(K + "output.tip"));
                    for (DirectiveSet.Output o : DirectiveSet.Output.VALUES) t.addLine("§7" + outputName(o));
                    // #tr gtneverreset.beyond_the_stars.gui.directive.output.tip2
                    // # A comparator against the hatch always reads the code.
                    // # zh_CN 对准此仓室的比较器始终读取编码值。
                    t.addLine("§7" + tr(K + "output.tip2"));
                }));
        column.child(
            toggleRow(
                invert,
                GTGuiTextures.OVERLAY_BUTTON_REDSTONE_ON,
                GTGuiTextures.OVERLAY_BUTTON_REDSTONE_OFF,
                () -> invertLabel(invert.getBoolValue()),
                // #tr gtneverreset.beyond_the_stars.gui.directive.invert.tip
                // # Inverted: the hatch puts out 15 - output
                // # zh_CN 反相后，仓室输出 15 − 原信号强度
                t -> t.addLine(tr(K + "invert.tip"))));
        column.child(
            fieldRow(
                new TextFieldWidget().numbersInt(BeyondDirectiveHatch.WINDOW_MIN, BeyondDirectiveHatch.WINDOW_MAX)
                    .value(window),
                26,
                () -> windowLabel(set()),
                t -> t.addLine(tr(K + "window.tip"))));
    }

    private DirectiveSet set() {
        return DirectiveSet.VALUES[Math.floorMod(set.getIntValue(), DirectiveSet.VALUES.length)];
    }

    private DirectiveSet.Host host() {
        final DirectiveSet.Host[] all = DirectiveSet.Host.values();
        return all[Math.floorMod(host.getIntValue(), all.length)];
    }
}
