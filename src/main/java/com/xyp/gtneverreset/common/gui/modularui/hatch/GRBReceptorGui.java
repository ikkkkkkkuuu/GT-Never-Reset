package com.xyp.gtneverreset.common.gui.modularui.hatch;

import java.util.Locale;

import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.DoubleSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.xyp.gtneverreset.common.gui.modularui.BTSFormat;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit;
import com.xyp.gtneverreset.common.machine.hatch.MTEHatchGRBReceptor;
import com.xyp.gtneverreset.common.quasar.burst.BurstReading;

/**
 * P4: the GRB Receptor Port's GUI on the hatch layout (controller-gui-spec.md §5.10, B-116): a readout box with the
 * machine it feeds, a LINKED lamp and last second's Bu/t, and the reading by source (or the Q-8 pause). Nothing to set.
 */
public class GRBReceptorGui extends BTSHatchGui<MTEHatchGRBReceptor> {

    private static final String K = "gtneverreset.beyond_the_stars.gui.receptor.";
    private static final int Y_HOST = 5, Y_LAST = 16, Y_LINE = 27;

    private StringSyncValue host, reading;
    private DoubleSyncValue total, lifetime;
    private BooleanSyncValue linked, paused;

    public GRBReceptorGui(MTEHatchGRBReceptor hatch) {
        super(hatch);
    }

    @Override
    protected int readoutHeight() {
        return 38;
    }

    @Override
    protected int panelHeight() {
        return 140;
    }

    @Override
    protected void addReadout(ParentWidget<?> box, PanelSyncManager syncManager) {
        // one reading a sync for all four values: the port's stored copy of last second (QA-B61: the GUI never runs
        // the host's read, which forgets stale sources and starts the post-load warm-up)
        final BurstReading[] last = { BurstReading.EMPTY };
        host = new StringSyncValue(machine::getHost);
        total = new DoubleSyncValue(() -> {
            last[0] = machine.lastReading();
            return Math.round(last[0].total * 100) / 100.0;
        });
        linked = new BooleanSyncValue(() -> last[0].linked());
        paused = new BooleanSyncValue(() -> last[0].paused);
        reading = new StringSyncValue(() -> last[0].line());
        lifetime = new DoubleSyncValue(machine::getLifetime);
        syncManager.syncValue("btsRcpTotal", total);
        syncManager.syncValue("btsRcpHost", host);
        syncManager.syncValue("btsRcpLinked", linked);
        syncManager.syncValue("btsRcpPaused", paused);
        syncManager.syncValue("btsRcpReading", reading);
        syncManager.syncValue("btsRcpLife", lifetime);

        // the panel's title names the port: the first line names the machine it feeds (B-116: it was cut)
        box.child(line(Y_HOST, () -> {
            final String h = host.getStringValue();
            // #tr gtneverreset.beyond_the_stars.gui.receptor.nohost
            // # in no machine
            // # zh_CN 未安装到机器
            return h.isEmpty() ? "§6" + tr(K + "nohost") : h;
            // #tr gtneverreset.beyond_the_stars.gui.receptor.host.tip
            // # The machine that reads this port once a second; in no machine it only records
            // # zh_CN 主机每秒读取一次此端口。未安装到机器时只记录暴流
        }, BTSGuiKit.VALUE, null, 0).tooltip(t -> t.addLine(tr(K + "host.tip"))));
        box.child(
            lampLine(
                Y_LAST,
                () -> paused.getBoolValue() ? BTSGuiKit.WARN
                    : linked.getBoolValue() ? BTSGuiKit.LAMP_ON : BTSGuiKit.LAMP_OFF,
                // #tr gtneverreset.beyond_the_stars.gui.receptor.paused
                // # PAUSED (source quasar stopped)
                // # zh_CN 已暂停（源类星体停止）
                () -> paused.getBoolValue() ? "§6" + tr(K + "paused")
                    // #tr gtneverreset.beyond_the_stars.gui.receptor.linked
                    // # LINKED
                    // # zh_CN 已链接
                    // #tr gtneverreset.beyond_the_stars.gui.receptor.notlinked
                    // # not linked
                    // # zh_CN 未链接
                    : linked.getBoolValue() ? tr(K + "linked") : "§7" + tr(K + "notlinked"),
                // #tr gtneverreset.beyond_the_stars.gui.receptor.last
                // # %s
                // # zh_CN %s
                () -> tr(K + "last", BTSFormat.buEuShort(total.getDoubleValue()))).tooltipDynamic(
            // @formatter:off
                    // #tr gtneverreset.beyond_the_stars.gui.receptor.linked.tip
                    // # Linked while bursts arrived last second from a formed quasar with its hole open and coils powered, over an open path. Paused: the quasar is frozen or unloaded, so the machine holds instead of failing.
                    // # zh_CN 上一秒收到暴流即处于链接状态，条件为路径畅通、源类星体已成型、黑洞开启且线圈供电。如果源类星体冻结或卸载，机器会暂停并保留状态。
                    // @formatter:on
                    t -> t.addLine(tr(K + "linked.tip"))
                        .addLine(
                            // #tr gtneverreset.beyond_the_stars.gui.receptor.lifetime
                            // # Lifetime: %s Bu·s received
                            // # zh_CN 累计接收 %s Bu·s
                            "§7" + tr(K + "lifetime", String.format(Locale.ROOT, "%,.0f", lifetime.getDoubleValue()))))
                    .tooltipAutoUpdate(true));
        box.child(
            line(Y_LINE, () -> reading.getStringValue(), BTSGuiKit.DIM, null, 0)
                .tooltipDynamic(t -> t.addLine(reading.getStringValue()))
                .tooltipAutoUpdate(true));
    }

    @Override
    protected void addControls(Flow column, PanelSyncManager syncManager) {}
}
