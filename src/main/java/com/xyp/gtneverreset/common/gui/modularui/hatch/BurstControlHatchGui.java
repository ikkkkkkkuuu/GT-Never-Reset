package com.xyp.gtneverreset.common.gui.modularui.hatch;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.screen.RichTooltip;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit;
import com.xyp.gtneverreset.common.machine.hatch.MTEHatchBurstControl;

/**
 * P4: the Burst Control Hatch's GUI on the hatch layout (controller-gui-spec.md §5.10, B-116). The readout box says the
 * mode and the machine reading the hatch, the live redstone level as a 0-15 bar, and what the host does with it ("b =
 * 1.83", "purge armed"). Under it the Mode cycle (its tooltip now lists the four modes and what each does), the mode's
 * help and the rising-edge count.
 */
public class BurstControlHatchGui extends BTSHatchGui<MTEHatchBurstControl> {

    private static final String K = "gtneverreset.beyond_the_stars.gui.burst.";
    private static final int Y_MODE = 5, Y_BAR = 16, Y_STATUS = 27;

    private IntSyncValue mode, level, edges;
    private StringSyncValue host, hostLine;

    public BurstControlHatchGui(MTEHatchBurstControl hatch) {
        super(hatch);
    }

    @Override
    protected int readoutHeight() {
        return 38;
    }

    @Override
    protected int panelHeight() {
        return 196;
    }

    private MTEHatchBurstControl.Mode mode() {
        return MTEHatchBurstControl.Mode.of(mode.getIntValue());
    }

    /** The mode's short name for the readout and the Mode row. */
    static String modeName(MTEHatchBurstControl.Mode m) {
        return tr(
            // #tr gtneverreset.beyond_the_stars.gui.burst.mode.purge
            // # Purge
            // # zh_CN 泄放
            // #tr gtneverreset.beyond_the_stars.gui.burst.mode.field
            // # Field b
            // # zh_CN 场强 b
            // #tr gtneverreset.beyond_the_stars.gui.burst.mode.split
            // # Junction split
            // # zh_CN 交汇分流
            // #tr gtneverreset.beyond_the_stars.gui.burst.mode.begin
            // # Begin
            // # zh_CN 启动
            // #tr gtneverreset.beyond_the_stars.gui.burst.mode.hold
            // # Hold
            // # zh_CN 维持
            // #tr gtneverreset.beyond_the_stars.gui.burst.mode.overdrive
            // # Overdrive
            // # zh_CN 超驱
            // #tr gtneverreset.beyond_the_stars.gui.burst.mode.shed
            // # Shed
            // # zh_CN 减质
            K + "mode."
                + m.name()
                    .toLowerCase(java.util.Locale.ROOT));
    }

    static String modeHelp(MTEHatchBurstControl.Mode m) {
        return tr(
        // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.burst.help.purge
            // # A rising edge purges the disc's flux (Quasar Engine, from flux 20)
            // # zh_CN 红石信号上升沿触发吸积盘磁通泄放（类星体发动机，磁通至少为 20）
            // #tr gtneverreset.beyond_the_stars.gui.burst.help.field
            // # b = 0.5 + (tier - 0.5) x s / 15 (Quasar Engine)
            // # zh_CN b = 0.5 + (线圈等级 − 0.5) × s / 15（类星体发动机）
            // #tr gtneverreset.beyond_the_stars.gui.burst.help.split
            // # Share 1 = c + k (s/15 - 0.5) (Conduit Junction)
            // # zh_CN 份额 1 = c + k × (s/15 − 0.5)（导管交汇器）
            // #tr gtneverreset.beyond_the_stars.gui.burst.help.begin
            // # A rising edge begins the galaxy transition when ready (Eye of Harmony)
            // # zh_CN 就绪时，红石信号上升沿启动星系阶段跃迁（和谐之眼）
            // #tr gtneverreset.beyond_the_stars.gui.burst.help.hold
            // # The mass setpoint, safe limit (1) .. band top (15), log scale; 0 leaves the GUI's setpoint (Quasar Engine with a lattice)
            // # zh_CN 按对数刻度调整目标质量，1 对应安全上限，15 对应区间上限。0 保留 GUI 中的设定（已装晶格的类星体发动机）
            // #tr gtneverreset.beyond_the_stars.gui.burst.help.overdrive
            // # Overdrive o = s / 15 in 5% steps (Quasar Engine, L3 lattice)
            // # zh_CN 超驱 o = s / 15，以 5% 为步长（L3 晶格的类星体发动机）
            // #tr gtneverreset.beyond_the_stars.gui.burst.help.shed
            // # A rising edge sets the mass setpoint to the safe limit (Quasar Engine with a lattice)
            // # zh_CN 红石信号上升沿将目标质量设为安全上限（已装晶格的类星体发动机）
            // @formatter:on
            K + "help."
                + m.name()
                    .toLowerCase(java.util.Locale.ROOT));
    }

    @Override
    protected void addReadout(ParentWidget<?> box, PanelSyncManager syncManager) {
        mode = new IntSyncValue(machine::getModeOrdinal, machine::setModeOrdinal).allowC2S();
        level = new IntSyncValue(machine::level);
        edges = new IntSyncValue(machine::getEdges);
        host = new StringSyncValue(machine::getHost);
        hostLine = new StringSyncValue(machine::getHostLine);
        syncManager.syncValue("btsBurstMode", mode);
        syncManager.syncValue("btsBurstLevel", level);
        syncManager.syncValue("btsBurstEdges", edges);
        syncManager.syncValue("btsBurstHost", host);
        syncManager.syncValue("btsBurstHostLine", hostLine);

        box.child(line(Y_MODE, () -> modeName(mode()), BTSGuiKit.VALUE, () -> {
            final String h = host.getStringValue();
            // #tr gtneverreset.beyond_the_stars.gui.burst.nohost
            // # no machine
            // # zh_CN 无主机
            return h.isEmpty() ? "§6" + tr(K + "nohost") : h;
        }, BTSGuiKit.LABEL).tooltipDynamic(this::hostTooltip)
            .tooltipAutoUpdate(true));
        box.child(
            barLine(
                Y_BAR,
                () -> level.getIntValue() / 15.0,
                () -> Double.NaN,
                () -> BTSGuiKit.Grad.CYAN,
                () -> (level.getIntValue() > 0 ? "§a" : "§8") + level.getIntValue()));
        box.child(line(Y_STATUS, () -> {
            final String h = hostLine.getStringValue();
            if (host.getStringValue()
                // #tr gtneverreset.beyond_the_stars.gui.burst.status.none
                // # Waiting for a machine to read it
                // # zh_CN 正在等待主机读取
                .isEmpty()) return "§8" + tr(K + "status.none");
            // #tr gtneverreset.beyond_the_stars.gui.burst.status
            // # Redstone %s
            // # zh_CN 红石 %s
            if (h.isEmpty()) return tr(K + "status", level.getIntValue());
            // "Redstone 12 > b = 1.80" as the mockup when it fits; a long host line alone (the bar shows the level)
            final String full = tr(K + "status", level.getIntValue()) + " > §b" + h;
            return com.cleanroommc.modularui.drawable.text.TextRenderer.getFontRenderer()
                .getStringWidth(full) <= TEXT_W ? full : "§b" + h;
        }, BTSGuiKit.LABEL, null, 0).tooltipDynamic(t -> {
            final String h = hostLine.getStringValue();
            t.addLine(h.isEmpty() ? tr(K + "status.none") : tr(K + "status", level.getIntValue()) + " > " + h);
        })
            .tooltipAutoUpdate(true));
    }

    private void hostTooltip(RichTooltip t) {
        if (host.getStringValue()
            .isEmpty()) {
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.burst.nohost.tip
            // # No machine reads this hatch: place it in a burst machine's socket (the quasar's cap rim, a Junction, the Eye)
            // # zh_CN 没有机器读取此仓室。请将其装入暴流机器的对应接口，例如类星体端盖边缘、交汇器或和谐之眼
            // @formatter:on
            t.addLine(tr(K + "nohost.tip"));
        } else {
            // #tr gtneverreset.beyond_the_stars.gui.burst.host.tip
            // # Read by the %s once a second
            // # zh_CN %s 每秒读取一次
            t.addLine(tr(K + "host.tip", host.getStringValue()));
        }
    }

    @Override
    protected void addControls(Flow column, PanelSyncManager syncManager) {
        column.child(
            // #tr gtneverreset.beyond_the_stars.gui.burst.moderow
            // # Mode: %s
            // # zh_CN 模式：%s
            cycleRow(mode, MTEHatchBurstControl.Mode.VALUES.length, () -> tr(K + "moderow", modeName(mode())), t -> {
            // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.burst.mode.tip
                // # Mode (click: next, right-click: previous). A machine that does not use the mode switches it to its own.
                // # zh_CN 左击切换到下一模式，右击返回上一模式。主机会将不支持的模式改成自身支持的模式。
                // @formatter:on
                t.addLine(tr(K + "mode.tip"));
                for (MTEHatchBurstControl.Mode m : MTEHatchBurstControl.Mode.VALUES) {
                    t.addLine((m == mode() ? "§f> " : "§7  ") + modeName(m) + ": " + modeHelp(m));
                }
                // #tr gtneverreset.beyond_the_stars.gui.burst.mode.tip2
                // # Redstone on any face is read, 0-15.
                // # zh_CN 读取任意一面的红石信号，范围 0～15。
                t.addLine("§7" + tr(K + "mode.tip2"));
            }));
        column.child(
            IKey.dynamic(() -> modeHelp(mode()))
                .color(0xFF555555)
                .asWidget()
                .textAlign(Alignment.TopLeft)
                .size(176 - CONTROL_X - 7, 27));
        column.child(
            // #tr gtneverreset.beyond_the_stars.gui.burst.edges
            // # Rising edges: %s
            // # zh_CN 上升沿：%s
            IKey.dynamic(() -> tr(K + "edges", edges.getIntValue()))
                .color(BTSGuiKit.PANEL_TEXT)
                .asWidget()
                .height(9)
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.burst.edges.tip
                // # Redstone going from 0 to above 0 since the hatch was placed (Purge and Begin act on these)
                // # zh_CN 自安装以来，信号从 0 变为大于 0 的次数。泄放和启动模式由此触发
                // @formatter:on
                .tooltip(t -> t.addLine(tr(K + "edges.tip"))));
    }
}
