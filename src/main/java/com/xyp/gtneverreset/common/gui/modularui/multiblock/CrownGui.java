package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.StringJoiner;

import com.xyp.gtneverreset.common.gui.modularui.BTSChecklist;
import com.xyp.gtneverreset.common.gui.modularui.BTSFormat;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit.Badge;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit.Grad;
import com.xyp.gtneverreset.common.gui.modularui.BTSRows;
import com.xyp.gtneverreset.common.gui.modularui.BTSText;
import com.xyp.gtneverreset.common.machine.multiblock.MTEBurstThermaliserCrown;
import com.xyp.gtneverreset.common.machine.multiblock.MTEQuasarEngine;
import com.xyp.gtneverreset.common.quasar.burst.BurstReading;
import com.xyp.gtneverreset.common.quasar.burst.BurstSource;
import com.xyp.gtneverreset.common.quasar.engine.BurstRouting;

/**
 * P4: the Burst Thermaliser Crown's console on the controller GUI kit (controller-gui-spec.md §5.5, B-116). The header
 * says RUNNING (a stream is turned into EU), IDLE or NOT FORMED, the Mk and its cap. The rows: the stream against the
 * cap (its parts in the tooltip), the EU/t onto the owner's wireless network, overflow handed up the stack and what the
 * cap clipped, the stack, the jet port it is docked on, the receptor's reading and the lifetime EU. Nothing to set;
 * <b>i</b> has the questbook's "Bursts into power" and "Docking a crown".
 */
public class CrownGui extends BTSControllerGui<MTEBurstThermaliserCrown> {

    private static final String K = "gtneverreset.beyond_the_stars.gui.crown.";

    public CrownGui(MTEBurstThermaliserCrown multiblock) {
        super(multiblock, false, null);
    }

    private static String bu(double v) {
        return MTEQuasarEngine.bu(v);
    }

    @Override
    protected Badge badgeCode() {
        if (!multiblock.mMachine) return Badge.NOT_FORMED;
        return multiblock.getUsed() > 1e-9 ? Badge.RUNNING : Badge.IDLE;
    }

    @Override
    protected String subject() {
        final int mk = multiblock.getMk();
        // #tr gtneverreset.beyond_the_stars.gui.crown.mk
        // # Mk %s
        // # zh_CN Mk %s
        return mk == 0 ? "" : BTSText.lang(K + "mk", MTEBurstThermaliserCrown.roman(mk));
    }

    @Override
    protected String rightChip() {
        final int mk = multiblock.getMk();
        if (mk == 0) return "";
        final double cap = BurstRouting.crownCap(mk);
        // #tr gtneverreset.beyond_the_stars.gui.crown.cap
        // # cap %s Bu/t (%s EU/t)
        // # zh_CN 上限 %s Bu/t（%s EU/t）
        return BTSText.lang(K + "cap", BTSFormat.buCompact(cap), BTSFormat.euSci(cap * BTSFormat.EU_PER_BU));
    }

    @Override
    protected List<String> rightChipTooltip() {
        final List<String> out = new ArrayList<>();
        final int mk = multiblock.getMk();
        // #tr gtneverreset.beyond_the_stars.gui.crown.cap.this
        // # This crown takes up to %s
        // # zh_CN 此热化冠最多接收 %s
        if (mk > 0) out.add(BTSText.lang(K + "cap.this", BTSFormat.buEu(BurstRouting.crownCap(mk))));
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.gui.crown.cap.tip
        // # The cap of the crown you built around the controller: Mk I 32 Bu/t (3.2e14 EU/t) / Mk II 512 (5.1e15) / Mk III 8,192 (8.2e16) / Mk IV 524,288 Bu/t (5.2e18 EU/t). 1 Bu/t = 10^13 EU/t. Build the bigger crown around the same controller to upgrade.
        // # zh_CN 热化冠结构决定上限。Mk I 为 32 Bu/t（3.2e14 EU/t），Mk II 为 512（5.1e15），Mk III 为 8,192（8.2e16），Mk IV 为 524,288 Bu/t（5.2e18 EU/t）。1 Bu/t = 10^13 EU/t。保留同一个控制器，扩大结构即可升级。
        // @formatter:on
        out.add(BTSText.lang(K + "cap.tip"));
        return out;
    }

    @Override
    protected void addStatusRows(BTSRows.Builder rows) {
        final MTEBurstThermaliserCrown c = multiblock;
        if (badgeCode() == Badge.NOT_FORMED) {
            // #tr gtneverreset.beyond_the_stars.gui.crown.notformed
            // # Not formed: the hologram projector shows the Mk I crown
            // # zh_CN 结构未成型。使用全息投影仪查看 Mk I 热化冠
            rows.note(BTSRows.ICON_BAD, BTSGuiKit.BAD, BTSText.lang(K + "notformed"));
            // #tr gtneverreset.beyond_the_stars.gui.crown.lifetime
            // # Lifetime
            // # zh_CN 累计
            rows.stat(BTSText.lang(K + "lifetime"), BTSText.lit(BTSFormat.eu(c.getLifetimeEU()) + " EU"));
            return;
        }
        final double cap = Math.max(1e-9, BurstRouting.crownCap(c.getMk()));
        rows.bar(
            // #tr gtneverreset.beyond_the_stars.gui.crown.stream
            // # Stream
            // # zh_CN 暴流
            BTSText.lang(K + "stream"),
            c.getUsed() / cap,
            BTSText.lit(BTSFormat.buCompact(c.getUsed()) + " Bu/t = " + BTSFormat.euOfBu(c.getUsed())),
            Grad.MAGENTA,
            null,
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.crown.stream.tip
                // # Stream %s: jets %s, receptor %s, from the crown below %s
                // # zh_CN 暴流共 %s：喷流 %s，接收端口 %s，下方热化冠 %s
                K + "stream.tip",
                BTSFormat.buEuShort(c.getStream()),
                BTSFormat.buEuShort(c.getJets()),
                BTSFormat.buEuShort(c.getRemote()),
                BTSFormat.buEuShort(c.getOverIn())),
            BTSText.cat(
                BTSText.lit("§7"),
                // #tr gtneverreset.beyond_the_stars.gui.crown.stream.tip2
                // # Used %s of the cap %s
                // # zh_CN 利用 %s，上限为 %s
                BTSText.lang(K + "stream.tip2", BTSFormat.buEuShort(c.getUsed()), BTSFormat.buEuShort(cap))));
        final boolean owner = c.getOwner() != null;
        rows.stat(
            // #tr gtneverreset.beyond_the_stars.gui.crown.power
            // # Power
            // # zh_CN 产能
            BTSText.lang(K + "power"),
            BTSText.cat(
                BTSText.lit((c.getEUt() > 0 ? "§a" : "") + BTSFormat.euSci(c.getEUt()) + " EU/t §7("),
                BTSFormat.euWordsText(c.getEUt()),
                ")"),
            // #tr gtneverreset.beyond_the_stars.gui.crown.power.tip
            // # 1 Bu/t = 10^13 EU/t, sent to the owner's wireless network (no dynamo)
            // # zh_CN 1 Bu/t = 10^13 EU/t，直接送入所有者的无线电网，无需动力仓
            BTSText.lang(K + "power.tip"));
        final String shed = c.getShedSource();
        if (!shed.isEmpty()) {
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.crown.shed
            // # Source shedding: makes nothing
            // # zh_CN 源头正在减质，当前无产能
            // #tr gtneverreset.beyond_the_stars.gui.crown.shed.tip
            // # The quasar at %s is shedding its hole down to a lower mass. Its jets carry nothing (0 EU/t) until the shed ends; its GUI shows the target and why.
            // # zh_CN 位于 %s 的类星体正在降低黑洞质量。减质结束前喷流不输出（0 EU/t），目标质量和原因可在类星体界面查看。
            // @formatter:on
            rows.note(BTSRows.ICON_WARN, BTSGuiKit.WARN, BTSText.lang(K + "shed"), BTSText.lang(K + "shed.tip", shed));
        }
        if (!owner) {
            rows.check(
                BTSChecklist.State.BAD,
                // #tr gtneverreset.beyond_the_stars.gui.crown.owner
                // # Owner
                // # zh_CN 所有者
                BTSText.lang(K + "owner"),
                // #tr gtneverreset.beyond_the_stars.gui.crown.owner.none
                // # none
                // # zh_CN 无
                BTSText.lang(K + "owner.none"),
                -1,
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.crown.owner.tip
                // # The crown has no owner: break it and place it yourself, so the EU has a network to go to
                // # zh_CN 热化冠没有所有者。请拆下并亲自放置，以便将 EU 送入你的无线电网
                // @formatter:on
                BTSText.lang(K + "owner.tip"));
        }
        if (c.getOver() > 1e-9) {
            rows.note(
                BTSRows.ICON_WARN,
                BTSGuiKit.WARN,
                // #tr gtneverreset.beyond_the_stars.gui.crown.overflow
                // # Overflow %s to the crown above
                // # zh_CN 溢出的 %s 流向上方热化冠
                BTSText.lang(K + "overflow", BTSFormat.buEuShort(c.getOver())));
        }
        if (c.getClipped() > 0.005) {
            rows.note(
                BTSRows.ICON_WARN,
                BTSGuiKit.WARN,
                // #tr gtneverreset.beyond_the_stars.gui.crown.clipped
                // # Clipped %s (over the cap)
                // # zh_CN 截去 %s（超过上限）
                BTSText.lang(K + "clipped", BTSFormat.buEuShort(c.getClipped())),
                // #tr gtneverreset.beyond_the_stars.gui.crown.clipped.tip
                // # Stack a second crown on top to take the overflow, or build a bigger Mk
                // # zh_CN 可在上方叠放另一座热化冠接收溢出暴流，或扩大结构提升等级
                BTSText.lang(K + "clipped.tip"));
        }
        final String stack = c.getStackLine();
        // #tr gtneverreset.beyond_the_stars.gui.crown.stack
        // # Stack
        // # zh_CN 叠放
        if (!stack.isEmpty()) rows.stat(BTSText.lang(K + "stack"), stack);
        final String dock = c.getDockNote();
        rows.stat(
            // #tr gtneverreset.beyond_the_stars.gui.crown.port
            // # Jet port
            // # zh_CN 喷口
            BTSText.lang(K + "port"),
            // #tr gtneverreset.beyond_the_stars.gui.crown.port.none
            // # none docked
            // # zh_CN 未对接
            dock.isEmpty() ? BTSText.cat(BTSText.lit("§8"), BTSText.lang(K + "port.none")) : c.getDockCaption(),
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.crown.port.none.tip
            // # The base centre must sit on a quasar's port cell: the cell just past the jet's cap, on the jet axis
            // # zh_CN 热化冠底座中心必须对准类星体的喷口格，即沿喷流轴线越过端盖后的第一格
            // @formatter:on
            dock.isEmpty() ? BTSText.lang(K + "port.none.tip") : dock);
        if (c.receptorCount() > 0) {
            final String line = receptorLine(
                c.remoteHost()
                    .last());
            // #tr gtneverreset.beyond_the_stars.gui.crown.receptor
            // # Receptor
            // # zh_CN 接收端口
            rows.stat(BTSText.lang(K + "receptor"), line, line);
        }
        rows.stat(
            BTSText.lang(K + "lifetime"),
            BTSText.lit(BTSFormat.eu(c.getLifetimeEU()) + " EU"),
            BTSText.lit(String.format(Locale.ROOT, "%,d EU", c.getLifetimeEU())));
    }

    private static String receptorLine(BurstReading reading) {
        // #tr gtneverreset.beyond_the_stars.gui.crown.receptor.paused
        // # PAUSED: its quasar at %s is not running
        // # zh_CN 已暂停：位于 %s 的类星体未运行
        if (reading.paused)
            return BTSText.lang(K + "receptor.paused", reading.pausedBy == null ? "?" : reading.pausedBy.label());
        // #tr gtneverreset.beyond_the_stars.gui.crown.receptor.idle
        // # nothing received
        // # zh_CN 未收到暴流
        if (reading.bySource.isEmpty()) return BTSText.lang(K + "receptor.idle");
        final StringJoiner sources = new StringJoiner(BTSText.SEG + "; " + BTSText.SEG);
        for (Map.Entry<BurstSource, Double> entry : reading.bySource.entrySet()) {
            final BurstSource source = entry.getKey();
            // #tr gtneverreset.beyond_the_stars.gui.crown.receptor.linked
            // # %s from %s (linked)
            // # zh_CN 来自 %2$s 的 %1$s（已连接）
            // #tr gtneverreset.beyond_the_stars.gui.crown.receptor.from
            // # %s from %s
            // # zh_CN 来自 %2$s 的 %1$s
            sources.add(
                BTSText.lang(
                    K + (reading.linkedSources.contains(source) ? "receptor.linked" : "receptor.from"),
                    BTSFormat.buEuShort(entry.getValue()),
                    source.label()));
        }
        return sources.toString();
    }

    @Override
    protected void addInfoRows(BTSRows.Builder rows) {
        for (String k : new String[] { "power", "dock", "stack", "receptor", "auto" }) {
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.crown.info.power
            // # §ePOWER §7A crown turns 1 Bu/t into 10^13 EU/t, straight onto the owner's wireless network. Caps: Mk I 32 Bu/t (3.2e14 EU/t), Mk II 512 (5.1e15), Mk III 8,192 (8.2e16, 82 quadrillion), Mk IV 524,288 Bu/t (5.2e18 EU/t, 5.2 quintillion).
            // # zh_CN §e产能 §7热化冠把 1 Bu/t 转换为 10^13 EU/t，直接送入所有者的无线电网。上限：Mk I 为 32 Bu/t（3.2e14 EU/t），Mk II 为 512（5.1e15），Mk III 为 8,192（8.2e16），Mk IV 为 524,288 Bu/t（5.2e18 EU/t）。
            // #tr gtneverreset.beyond_the_stars.gui.crown.info.dock
            // # §eDOCKING §7A crown takes a jet when its base centre sits on the quasar's port cell, the cell just past each cap on the jet axis: stand it on the top cap, hang it upside down under the bottom cap (wrench the controller's front to rotate it).
            // # zh_CN §e对接 §7热化冠底座中心对准喷口格即可接收喷流。喷口格位于端盖外侧的喷流轴线上。上喷口正放，下喷口倒挂。用扳手操作控制器正面可旋转结构朝向。
            // #tr gtneverreset.beyond_the_stars.gui.crown.info.stack
            // # §eSTACKING §7A second crown stacked on the first takes the overflow over the lower crown's cap.
            // # zh_CN §e叠放 §7在第一座热化冠上叠放第二座，可接收超过下方热化冠上限的暴流。
            // #tr gtneverreset.beyond_the_stars.gui.crown.info.receptor
            // # §eRECEPTOR §7A GRB Receptor Port in the base takes a stream from the Conduit as well.
            // # zh_CN §e接收端口 §7在底座安装伽马射线暴接收端口，也可从导管接收暴流。
            // #tr gtneverreset.beyond_the_stars.gui.crown.info.auto
            // # §eAUTOMATE §7OpenComputers: bts_crown. Nothing to set: the crown takes what arrives.
            // # zh_CN §e自动化 §7OpenComputers 组件为 bts_crown。热化冠自动接收暴流，无需设置。
            // @formatter:on
            rows.para(BTSText.lang(K + "info." + k), BTSGuiKit.VALUE);
        }
    }

    @Override
    protected boolean isPowerSwitchDisabled() {
        return true;
    }

    @Override
    protected String powerSwitchDisabledKey() {
        // #tr gtneverreset.beyond_the_stars.gui.crown.switch
        // # The power switch does nothing here: a crown turns every stream it takes into EU
        // # zh_CN 电源开关在此无效。热化冠会将接收到的暴流转换成 EU
        return K + "switch";
    }

    @Override
    protected boolean shouldDisplayVoidExcess() {
        return false;
    }

    @Override
    protected boolean shouldDisplayInputSeparation() {
        return false;
    }

    @Override
    protected boolean shouldDisplayBatchMode() {
        return false;
    }

    @Override
    protected boolean shouldDisplayRecipeLock() {
        return false;
    }
}
