package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import static gregtech.api.metatileentity.BaseTileEntity.TOOLTIP_DELAY;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.IPanelHandler;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.RichTooltip;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.DoubleValue;
import com.cleanroommc.modularui.value.LongValue;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.DoubleSyncValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.ScrollingTextWidget;
import com.cleanroommc.modularui.widgets.SliderWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.xyp.gtneverreset.common.gui.modularui.BTSChecklist;
import com.xyp.gtneverreset.common.gui.modularui.BTSFormat;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit.Badge;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit.Grad;
import com.xyp.gtneverreset.common.gui.modularui.BTSRows;
import com.xyp.gtneverreset.common.gui.modularui.BTSText;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLQuasarItems;
import com.xyp.gtneverreset.common.machine.multiMachineBase.OwnerGate;
import com.xyp.gtneverreset.common.machine.multiblock.MTEQuasarEngine;
import com.xyp.gtneverreset.common.quasar.burst.JetPort;
import com.xyp.gtneverreset.common.quasar.engine.QuasarGas;
import com.xyp.gtneverreset.common.quasar.engine.QuasarParams;
import com.xyp.gtneverreset.common.quasar.engine.QuasarResult;
import com.xyp.gtneverreset.common.quasar.engine.QuasarState;
import com.xyp.gtneverreset.config.BeyondTheStarsConfig;

import gregtech.api.enums.ItemList;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.modularui2.GTGuiTextures;
import gregtech.api.util.GTUtility;

/**
 * P4: the Quasar Engine's console on the controller GUI kit (controller-gui-spec.md §5.4, B-116). The header says the
 * hole's state (NOT FORMED, FROZEN, NO HOLE, DORMANT, RE-FORMING, or the zone of E while it is open), its mass and the
 * coil tier. An open hole shows the E gauge (the Eye's zone bands, ±10 / 40 / 70 / 100: the old dial drew ±30 / ±60),
 * the flux bar (the purge setpoint and the 90 warning as ticks), mass against the coil cap, Integrity, spin and the
 * burst stream, each jet's dock, the feed and the coils, the hosts fed and the last event; a hole that is not open
 * shows the checklist of what Open needs; a re-forming disc its 300 s and the feed it needs. Long text moved to the
 * row tooltips and the <b>i</b> page (the questbook's "Opening the quasar", "Reading the disc" and "Burst Control").
 * Nothing a player needs takes a screwdriver:
 * <ul>
 * <li><b>Gap row:</b> the feed f (a number field with − / +) on the left; the Disc control and Jets &amp; links side
 * panels and <b>i</b> on the right. The render toggle is at the top of the button column; the power switch shows the
 * kit's disabled icon (it does not stop the hole: Collapse does).</li>
 * <li><b>Disc control panel:</b> the gas, the feed f, the field b, the Directive purge setpoint, Purge now, Open (the
 * Quasar Seed, or a Black Hole Seed for a dormant hole, in the controller slot) and Collapse (two clicks).</li>
 * <li><b>Jets &amp; links panel:</b> each port and what it feeds, the hosts fed (as the conduit reports them),
 * counters and milestones.</li>
 * <li><b>Supermassive Lattice panel</b> (SMBH, smbh-v1.md §2-§6, §10.2): the lattice in force, the mass setpoint
 * (a log slider from 4,096 SM to the top, and a number field), Overdrive (0-100 % in 5 % steps) with its upkeep, Shed
 * to
 * the safe limit, and Unbind (two clicks; L4 and the config).</li>
 * </ul>
 * With a lattice the terminal adds its section: Saturation or "Reach Saturation first", the band (x, with the setpoint
 * tick), the <b>intake</b> as one stacked bar (Disc white, Hold-up amber with a red gap when short, Growth green; the
 * red tick is the 5x cap) with the line under it (the split, then the mass change per hour, or the leak), the
 * Accretion Buffer's seconds, Overdrive, Unbound and a shed. <b>Every Bu/t shows its EU/t beside it</b> (§10.3, one
 * formatter: {@link BTSFormat#buEu}).
 * <p>
 * The rows are decided on the server ({@link BTSRows}); every setter is clamped on the server.
 */
public class MTEQuasarEngineGui extends BTSControllerGui<MTEQuasarEngine> {

    private static final String K = "gtneverreset.beyond_the_stars.gui.quasar.";

    /** QA-B36: an Unbound L4 shedding with a high flux needs about 26 rows; the default pool of 24 cut the last. */
    @Override
    protected int statusPoolSize() {
        return 28;
    }

    private static final long COLLAPSE_ARM_MS = 4000L;
    private static final int DISC_PANEL_W = 160;
    private static final int DISC_PANEL_H = 244;
    private static final int JETS_PANEL_W = 190;
    private static final int JETS_PANEL_H = 214;
    private static final int HORIZON_PANEL_W = 176;
    private static final int HORIZON_PANEL_H = 214;

    /**
     * The intake bar's segment colours (§2.3): Disc white, Hold-up amber, the hold-up's shortfall red, Growth green.
     */
    static final int SEG_DISC = 0xFFE6E6E6, SEG_HOLD = 0xFFFFAA00, SEG_SHORT = 0xFFB0302A, SEG_GROWTH = 0xFF55DD55;
    /** The intake bar's full scale, x the 5x cap, so the cap's red tick stands inside the bar. */
    static final double INTAKE_SCALE = 1.1;

    public MTEQuasarEngineGui(MTEQuasarEngine multiblock) {
        super(multiblock, false, "qRender");
    }

    @Override
    protected void registerSyncValues(PanelSyncManager syncManager) {
        super.registerSyncValues(syncManager);
        final MTEQuasarEngine m = multiblock;
        syncManager.syncValue("qFormed", new BooleanSyncValue(m::isFormed));
        syncManager.syncValue("qHole", new IntSyncValue(m::holeOrdinal));
        syncManager.syncValue("qCoil", new IntSyncValue(m::getCoilTier));
        syncManager.syncValue("qPhi", new DoubleSyncValue(() -> m.state().Phi));
        for (JetPort port : JetPort.VALUES) {
            syncManager.syncValue("qJet." + port.key, new StringSyncValue(() -> jetLine(m, port)));
        }
        syncManager.syncValue("qLinks", new StringSyncValue(() -> linksText(m)));
        syncManager.syncValue("qCounters", new StringSyncValue(() -> countersLine(m)));
        syncManager.syncValue("qMilestones", new StringSyncValue(() -> milestonesLine(m)));
        syncManager.syncValue("qSlot", new StringSyncValue(() -> slotLine(m)));
        // settable from the client; every setter clamps on the server, and only the owner or the owner's team may
        // change the quasar (QA-B15)
        final java.util.function.BooleanSupplier may = () -> syncManager.isClient()
            || OwnerGate.mayControl(m.getBaseMetaTileEntity(), syncManager.getPlayer());
        syncManager.syncValue(
            "qFeed",
            new DoubleSyncValue(m::getFeed, v -> { if (may.getAsBoolean()) m.setFeed(v); }).allowC2S());
        syncManager.syncValue(
            "qGas",
            new IntSyncValue(m::getGasOrdinal, v -> { if (may.getAsBoolean()) m.setGasOrdinal(v); }).allowC2S());
        syncManager.syncValue(
            "qB",
            new DoubleSyncValue(m::getBSetting, v -> { if (may.getAsBoolean()) m.setBSetting(v); }).allowC2S());
        syncManager.syncValue("qBHatch", new BooleanSyncValue(m::bFromHatch));
        syncManager.syncValue(
            "qPurgeAt",
            new DoubleSyncValue(m::getPurgeAt, v -> { if (may.getAsBoolean()) m.setPurgeAt(v); }).allowC2S());
        syncManager.syncValue("qRender", new BooleanSyncValue(m::isRenderEnabled, m::setRenderEnabled).allowC2S());
        // server-only actions: the server re-checks everything
        final IGregTechTileEntity base = m.getBaseMetaTileEntity();
        syncManager.registerServerSyncedAction("qOpen", packet -> {
            // #tr gtneverreset.beyond_the_stars.gui.quasar.action.open
            // # open the hole
            // # zh_CN 开启黑洞
            if (OwnerGate.check(base, syncManager.getPlayer(), new ChatComponentTranslation(K + "action.open"))) {
                m.openHole();
            }
        });
        syncManager.registerServerSyncedAction("qCollapse", packet -> {
            // #tr gtneverreset.beyond_the_stars.gui.quasar.action.collapse
            // # collapse the hole
            // # zh_CN 坍缩黑洞
            if (OwnerGate.check(base, syncManager.getPlayer(), new ChatComponentTranslation(K + "action.collapse"))) {
                m.collapseHole();
            }
        });
        syncManager.registerServerSyncedAction("qPurge", packet -> {
            // #tr gtneverreset.beyond_the_stars.gui.quasar.action.purge
            // # purge the disc
            // # zh_CN 泄放吸积盘
            if (OwnerGate.check(base, syncManager.getPlayer(), new ChatComponentTranslation(K + "action.purge"))) {
                m.requestPurge();
            }
        });
        // SMBH (smbh-v1.md §2.2, §3.2, §5.1): the Supermassive Lattice panel
        syncManager.syncValue("qLattice", new IntSyncValue(m::getLatticeInForce));
        syncManager.syncValue(
            "qSetpoint",
            new DoubleSyncValue(m::getGuiMassCap, v -> { if (may.getAsBoolean()) m.setMassSetpoint(v); }).allowC2S());
        syncManager.syncValue("qSlideTop", new DoubleSyncValue(() -> sliderTop(m)));
        syncManager.syncValue(
            "qOverdrive",
            new DoubleSyncValue(m::getOverdrive, v -> { if (may.getAsBoolean()) m.setOverdrive(v); }).allowC2S());
        syncManager.syncValue("qUnbound", new BooleanSyncValue(m::isUnbound));
        syncManager.syncValue(
            "qCanUnbind",
            new BooleanSyncValue(
                () -> BeyondTheStarsConfig.smbhAllowUnbound && m.getLatticeInForce() == QuasarParams.LATTICE_MAX));
        syncManager.syncValue("qHoldHatch", new BooleanSyncValue(m::holdFromHatch));
        syncManager.syncValue("qSetpointInForce", new DoubleSyncValue(m::getMassCap));
        syncManager.syncValue("qOdHatch", new BooleanSyncValue(m::overdriveFromHatch));
        syncManager.syncValue("qLatticeLine", new StringSyncValue(() -> latticeLine(m)));
        syncManager.syncValue("qOdLine", new StringSyncValue(() -> overdriveLine(m)));
        syncManager.syncValue("qPanelNote", new StringSyncValue(() -> panelNote(m)));
        syncManager.registerServerSyncedAction("qShed", packet -> {
            // #tr gtneverreset.beyond_the_stars.gui.quasar.action.shed
            // # shed the hole
            // # zh_CN 给黑洞减质
            if (OwnerGate.check(base, syncManager.getPlayer(), new ChatComponentTranslation(K + "action.shed"))) {
                m.shedToSafe();
            }
        });
        syncManager.registerServerSyncedAction("qUnbind", packet -> {
            // #tr gtneverreset.beyond_the_stars.gui.quasar.action.unbind
            // # unbind the hole
            // # zh_CN 解限黑洞
            if (OwnerGate.check(base, syncManager.getPlayer(), new ChatComponentTranslation(K + "action.unbind"))) {
                m.unbind(true);
            }
        });
        syncManager.registerServerSyncedAction("qBind", packet -> {
            // #tr gtneverreset.beyond_the_stars.gui.quasar.action.bind
            // # bind the hole
            // # zh_CN 重新约束黑洞
            if (OwnerGate.check(base, syncManager.getPlayer(), new ChatComponentTranslation(K + "action.bind"))) {
                m.unbind(false);
            }
        });
    }

    /** The setpoint slider's top, SM: the band top; on an Unbound L4, four doublings past the L4 top. */
    static double sliderTop(MTEQuasarEngine m) {
        final int L = m.getLatticeInForce();
        if (L == 0) return QuasarParams.M_REF * 2;
        if (L == QuasarParams.LATTICE_MAX && m.isUnbound()) return QuasarParams.LATTICE_TOP[L] * 16;
        return QuasarParams.LATTICE_TOP[L];
    }

    private static String latticeLabelArgument(int level) {
        // #tr gtneverreset.beyond_the_stars.gui.quasar.lat.level4
        // # L4 Constrained Eternity
        // # zh_CN L4 约束永恒
        return level == QuasarParams.LATTICE_MAX ? BTSText.key(K + "lat.level4") : QuasarParams.latticeLabel(level);
    }

    /** The panel's lattice line: "L3: safe 262,144, top 4,194,304 SM" (or what is missing). */
    static String latticeLine(MTEQuasarEngine m) {
        final int L = m.getLatticeInForce();
        if (L == 0) {
            // #tr gtneverreset.beyond_the_stars.gui.quasar.lat.notyet
            // # An L%s lattice stands: reach Saturation first (4,096 SM Stable for 1 hour)
            // # zh_CN 已搭建 L%s 晶格。请先达到饱和（4,096 SM 连续稳定 1 小时）
            if (m.getLatticeBuilt() > 0 && !m.isSaturated()) return BTSText.lang(K + "lat.notyet", m.getLatticeBuilt());
            // #tr gtneverreset.beyond_the_stars.gui.quasar.lat.none
            // # No Supermassive Lattice in force
            // # zh_CN 超大质量晶格未生效
            return BTSText.lang(K + "lat.none");
        }
        return BTSText.lang(
            // #tr gtneverreset.beyond_the_stars.gui.quasar.lat.line
            // # %s: safe limit %s, top %s SM
            // # zh_CN %s：安全上限 %s，区间上限 %s SM
            K + "lat.line",
            latticeLabelArgument(L),
            MTEQuasarEngine.fmt(QuasarParams.LATTICE_SAFE[L]),
            MTEQuasarEngine.fmt(QuasarParams.LATTICE_TOP[L]));
    }

    /** The panel's Overdrive line: the upkeep each and the output it lifts to, or why it is idle. */
    static String overdriveLine(MTEQuasarEngine m) {
        // #tr gtneverreset.beyond_the_stars.gui.quasar.od.needs
        // # Overdrive needs an L3 or L4 lattice
        // # zh_CN 超驱需要 L3 或 L4 晶格
        if (m.getLatticeInForce() < QuasarParams.LATTICE_OVERDRIVE) return BTSText.lang(K + "od.needs");
        final QuasarResult r = m.lastResult();
        final double o = m.getOverdriveInUse();
        // #tr gtneverreset.beyond_the_stars.gui.quasar.od.off
        // # Overdrive off: the hole runs on gas alone
        // # zh_CN 超驱已关闭。黑洞只消耗进料气体
        if (o <= 0) return BTSText.lang(K + "od.off");
        final double need = QuasarParams.overdriveUpkeep(o, r.n);
        return BTSText.lang(
        // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.od.line
            // # %s L/s each of Excited Stellar Plasma Mixture and Hyperdense Stellar Mixture; output x%s; %s paid
            // # zh_CN 激发态恒星等离子体混合物和超致密恒星混合物各需 %s L/s；输出 ×%s；已供应 %s
            // @formatter:on
            K + "od.line",
            BTSFormat.litres(need),
            String.format(Locale.ROOT, "%.1f", QuasarParams.outputX(m.getMass(), o)),
            BTSFormat.pct(r.overdriveNeed > 0 ? r.overdriveCoverage : 0));
    }

    /** The panel's last line: a hatch in control, a shed, the anchor, or the last Unbind answer. */
    static String panelNote(MTEQuasarEngine m) {
        // #tr gtneverreset.beyond_the_stars.gui.quasar.lat.holdhatch
        // # The mass setpoint is set by a Burst Control Hatch (Hold mode)
        // # zh_CN 质量设定值由射线暴控制仓设置（维持模式）
        if (m.holdFromHatch()) return BTSText.lang(K + "lat.holdhatch");
        // #tr gtneverreset.beyond_the_stars.gui.quasar.od.hatch
        // # Overdrive set by a Burst Control Hatch (Overdrive mode)
        // # zh_CN 超驱由射线暴控制仓设置（超驱模式）
        if (m.overdriveFromHatch()) return BTSText.lang(K + "od.hatch");
        final QuasarResult r = m.lastResult();
        // #tr gtneverreset.beyond_the_stars.gui.quasar.anchor.short
        // # Anchor short: shedding to n %s
        // # zh_CN 锚定供给不足，正在减质至 n %s
        if (r.anchorShort) return BTSText.lang(K + "anchor.short", String.format(Locale.ROOT, "%.2f", r.anchorPaysN));
        // #tr gtneverreset.beyond_the_stars.gui.quasar.shed.v
        // # Shedding to %s SM
        // # zh_CN 正在减质至 %s SM
        if (m.state().shed && r.shedding) return BTSText.lang(K + "shed.v", MTEQuasarEngine.fmt(r.shedTarget));
        return "";
    }

    private static String rateText(double frac) {
        final double pct = 100 * frac;
        if (!Double.isFinite(pct) || Math.abs(pct) < 1e-4) return BTSText.lit("0 %");
        if (Math.abs(pct) >= 100) {
            // #tr gtneverreset.beyond_the_stars.gui.quasar.rate.second
            // # %s %% a second
            // # zh_CN 每秒 %s %%
            return BTSText.lang(K + "rate.second", String.format(Locale.ROOT, "%+.2f", pct / 3600));
        }
        // #tr gtneverreset.beyond_the_stars.gui.quasar.rate.hour
        // # %s %% per hour
        // # zh_CN 每小时 %s %%
        return BTSText.lang(K + "rate.hour", String.format(Locale.ROOT, Math.abs(pct) >= 0.1 ? "%+.1f" : "%+.2g", pct));
    }

    /** One port's line for the Jets &amp; links panel and the jet rows' tooltip (encoded text). */
    static String jetLine(MTEQuasarEngine m, JetPort port) {
        final String dock = m.jetDock(port);
        final double bu = m.jetBu(port);
        // #tr gtneverreset.beyond_the_stars.gui.quasar.jet.top
        // # Top jet
        // # zh_CN 上喷流
        // #tr gtneverreset.beyond_the_stars.gui.quasar.jet.bottom
        // # Bottom jet
        // # zh_CN 下喷流
        final String head = BTSText
            .cat(BTSText.lang(K + "jet." + port.key), BTSText.lit(" " + BTSFormat.buEuShort(bu) + " -> "));
        // #tr gtneverreset.beyond_the_stars.gui.quasar.jet.venting
        // # venting (nothing docked)
        // # zh_CN 正在逸散（未对接）
        // #tr gtneverreset.beyond_the_stars.gui.quasar.jet.nothing
        // # nothing docked
        // # zh_CN 未对接
        if (dock == null) return BTSText.cat(head, BTSText.lang(bu > 0 ? K + "jet.venting" : K + "jet.nothing"));
        // #tr gtneverreset.beyond_the_stars.gui.quasar.jet.misaligned
        // # venting: %s misaligned
        // # zh_CN 正在逸散：%s 未对准
        if (m.jetRefused(port)) return BTSText.cat(head, BTSText.lang(K + "jet.misaligned", dock));
        final double clipped = bu - m.jetTaken(port);
        // #tr gtneverreset.beyond_the_stars.gui.quasar.jet.clipped
        // # (clipped %s)
        // # zh_CN （截去 %s）
        return BTSText.cat(
            head,
            BTSText.lit(dock),
            clipped > 0.005
                ? BTSText.cat(BTSText.lit(" "), BTSText.lang(K + "jet.clipped", MTEQuasarEngine.buEu(clipped)))
                : "");
    }

    static String linksText(MTEQuasarEngine m) {
        final List<MTEQuasarEngine.HostReport> hosts = m.hostReports();
        if (hosts.isEmpty()) return "";
        final StringBuilder sb = new StringBuilder();
        for (MTEQuasarEngine.HostReport h : hosts) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(hostLine(h));
        }
        return sb.toString();
    }

    static String hostLine(MTEQuasarEngine.HostReport h) {
        final String stats = BTSText
            .lit(h.label + ": " + BTSFormat.buEuShort(h.bu) + ", σ " + String.format(Locale.ROOT, "%.2f", h.sigma));
        // #tr gtneverreset.beyond_the_stars.gui.quasar.links.streak
        // # , streak %s%%
        // # zh_CN ，连续稳定 %s%%
        return h.streak > 0
            ? BTSText.cat(stats, BTSText.lang(K + "links.streak", String.format(Locale.ROOT, "%.0f", 100 * h.streak)))
            : stats;
    }

    static String countersLine(MTEQuasarEngine m) {
        // #tr gtneverreset.beyond_the_stars.gui.quasar.counters
        // # Eruptions %s, purges %s, blow-outs %s
        // # zh_CN 喷发 %s 次，泄放 %s 次，吸积盘吹散 %s 次
        return BTSText.lang(K + "counters", m.getEruptions(), m.getPurges(), m.getBlowOuts());
    }

    static String milestonesLine(MTEQuasarEngine m) {
        final QuasarState q = m.state();
        final List<String> parts = new ArrayList<>();
        // #tr gtneverreset.beyond_the_stars.gui.quasar.milestone.first_light
        // # First Light
        // # zh_CN 初次点亮
        parts.add(q.firstLight ? BTSText.lang(K + "milestone.first_light") : "-");
        // #tr gtneverreset.beyond_the_stars.gui.quasar.milestone.first_eruption
        // # First Eruption
        // # zh_CN 首次喷发
        if (q.firstErupt) parts.add(BTSText.lang(K + "milestone.first_eruption"));
        // #tr gtneverreset.beyond_the_stars.gui.quasar.milestone.eddington_hour
        // # Eddington hour
        // # zh_CN 爱丁顿一小时
        if (q.eddDone) parts.add(BTSText.lang(K + "milestone.eddington_hour"));
        for (int i = 0; i < QuasarParams.MASS_MILESTONES.length; i++) {
            if ((q.massMilestones & (1 << i)) != 0) {
                parts.add(BTSText.lit(MTEQuasarEngine.fmt(QuasarParams.MASS_MILESTONES[i]) + " SM"));
            }
        }
        return String.join(String.valueOf(BTSText.SEG) + ", " + BTSText.SEG, parts);
    }

    /** What the controller slot needs now (the Open button's hint), "" when the hole runs. */
    static String slotLine(MTEQuasarEngine m) {
        switch (m.state().hole) {
            case NONE:
                // #tr gtneverreset.beyond_the_stars.gui.quasar.slot.seed
                // # Open: a Quasar Seed in the controller slot
                // # zh_CN 开启需要在控制器槽中放入类星体种子
                return BTSText.lang(K + "slot.seed");
            case DORMANT:
                // #tr gtneverreset.beyond_the_stars.gui.quasar.slot.bhseed
                // # Open: a Black Hole Seed in the controller slot
                // # zh_CN 开启需要在控制器槽中放入黑洞种子
                return BTSText.lang(K + "slot.bhseed");
            default:
                return "";
        }
    }

    private static String tr(String key, Object... args) {
        return args.length == 0 ? StatCollector.translateToLocal(key)
            : StatCollector.translateToLocalFormatted(key, args);
    }

    private static String gasName(QuasarGas gas) {
        return tr(gasNameKey(gas));
    }

    private static String gasNameKey(QuasarGas gas) {
        return switch (gas) {
            // #tr gtneverreset.beyond_the_stars.gui.quasar.gas.hydrogen
            // # Hydrogen
            // # zh_CN 氢
            case H -> K + "gas.hydrogen";
            // #tr gtneverreset.beyond_the_stars.gui.quasar.gas.helium
            // # Helium
            // # zh_CN 氦
            case HE -> K + "gas.helium";
            // #tr gtneverreset.beyond_the_stars.gui.quasar.gas.raw_star_matter
            // # Raw Star Matter
            // # zh_CN 原始恒星物质
            case RSM -> K + "gas.raw_star_matter";
        };
    }

    private QuasarState.Hole hole() {
        return multiblock.state().hole;
    }

    /** §5.4 badge table, first match wins. */
    @Override
    protected Badge badgeCode() {
        if (!multiblock.isFormed()) return Badge.NOT_FORMED;
        if (multiblock.isFrozen()) return Badge.FROZEN;
        switch (hole()) {
            case NONE:
                return Badge.NO_HOLE;
            case DORMANT:
                return Badge.DORMANT;
            case REFORM:
                return Badge.REFORMING;
            default:
                return Badge.ofZone(multiblock.state().zone < 0 ? 1 : multiblock.state().zone);
        }
    }

    @Override
    protected String subject() {
        if (hole() == QuasarState.Hole.NONE) return "";
        // a Supermassive Lattice hole runs to 9+ digits: compact there, so the header keeps the coil / lattice chip
        final double m = multiblock.getMass();
        // #tr gtneverreset.beyond_the_stars.gui.quasar.hole
        // # Hole %s SM
        // # zh_CN 黑洞 %s SM
        return BTSText.lang(K + "hole", m >= 999_999.5 ? BTSFormat.litres(m) : BTSFormat.fmt1(m));
    }

    @Override
    protected String rightChip() {
        final int L = multiblock.getLatticeInForce();
        // #tr gtneverreset.beyond_the_stars.gui.quasar.right.lattice
        // # T%s, L%s
        // # zh_CN T%s，L%s
        if (L > 0) return BTSText.lang(K + "right.lattice", multiblock.getCoilTier(), L);
        // #tr gtneverreset.beyond_the_stars.gui.quasar.right
        // # coils T%s
        // # zh_CN 线圈 T%s
        return BTSText.lang(K + "right", multiblock.getCoilTier());
    }

    @Override
    protected List<String> rightChipTooltip() {
        final List<String> out = new ArrayList<>();
        // #tr gtneverreset.beyond_the_stars.gui.quasar.right.tip
        // # Disc Field Coils T%s: the field b reaches the tier, the hole grows to %s SM
        // # zh_CN T%s 吸积盘场线圈。场强 b 上限为线圈等级，黑洞质量上限为 %s SM
        out.add(BTSText.lang(K + "right.tip", multiblock.getCoilTier(), MTEQuasarEngine.fmt(multiblock.getMassCap())));
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.gui.quasar.right.tip2
        // # Coil tiers 1-4: Infinity, Transcendent Metal, SpaceTime, MagMatter (caps 256 / 1,024 / 2,048 / 4,096 SM)
        // # zh_CN 线圈等级 1～4 对应无尽、超时空金属、时空、磁物质，质量上限依次为 256 / 1,024 / 2,048 / 4,096 SM
        // @formatter:on
        out.add(BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "right.tip2")));
        final int L = multiblock.getLatticeInForce();
        if (L > 0) {
            out.add(
                BTSText.lang(
                    // #tr gtneverreset.beyond_the_stars.gui.quasar.right.tip3
                    // # Supermassive Lattice %s: safe limit %s, band top %s SM
                    // # zh_CN 超大质量晶格 %s：安全上限 %s，区间上限 %s SM
                    K + "right.tip3",
                    latticeLabelArgument(L),
                    MTEQuasarEngine.fmt(QuasarParams.LATTICE_SAFE[L]),
                    MTEQuasarEngine.fmt(QuasarParams.LATTICE_TOP[L])));
        }
        return out;
    }

    @Override
    protected void addStatusRows(BTSRows.Builder rows) {
        switch (badgeCode()) {
            case NOT_FORMED:
                // #tr gtneverreset.beyond_the_stars.gui.quasar.notformed
                // # Not formed: the disc is frozen (the hologram projector shows the quasar)
                // # zh_CN 结构未成型，吸积盘已冻结。使用全息投影仪查看类星体结构
                rows.note(BTSRows.ICON_BAD, BTSGuiKit.BAD, BTSText.lang(K + "notformed"));
                if (hole() != QuasarState.Hole.NONE) massRow(rows);
                break;
            case FROZEN:
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.quasar.frozen
                // # Frozen: a chunk of the structure is unloaded
                // # zh_CN 已冻结：结构有区块未加载
                // #tr gtneverreset.beyond_the_stars.gui.quasar.frozen.tip
                // # Nothing steps or publishes; every machine it feeds pauses and keeps its state. Keep the whole quasar chunk-loaded.
                // # zh_CN 类星体暂停模拟和状态发布，下游机器暂停并保留状态。请保持整个结构的区块加载。
                // @formatter:on
                rows.note(BTSRows.ICON_BAD, BTSGuiKit.BAD, BTSText.lang(K + "frozen"), BTSText.lang(K + "frozen.tip"));
                if (hole() != QuasarState.Hole.NONE) massRow(rows);
                break;
            case NO_HOLE:
            case DORMANT:
                closedRows(rows);
                break;
            case REFORMING:
                reformRows(rows);
                break;
            default:
                openRows(rows);
        }
        notesRows(rows);
    }

    /** §5.4 Open. */
    private void openRows(BTSRows.Builder rows) {
        final MTEQuasarEngine m = multiblock;
        final QuasarState q = m.state();
        final int zone = Math.max(0, Math.min(4, q.zone));
        final double e = Math.round(q.E * 10) / 10.0;
        rows.gauge(
            "E",
            e,
            Double.NaN,
            Double.NaN,
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.quasar.e.tip
                // # E %s (%s), Stability %s: the Eddington balance, target 0
                // # zh_CN E %s（%s），稳定度 %s。爱丁顿平衡的目标值为 0
                K + "e.tip",
                BTSFormat.signed(e),
                BTSText.key("gtneverreset.beyond_the_stars.gui.zone." + zone),
                Math.round(QuasarParams.stability(q.E))),
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.e.tip2
            // # Starved is negative, over-Eddington positive. Raise it with a feed-gas trim or f, lower it with Spatially Enlarged Fluid. Zones as the Eye: Resonant ±10, Stable ±40, Strained ±70, Critical ±100, then Breach (a blow-out).
            // # zh_CN 供气不足时 E 为负，超过爱丁顿极限时为正。用进料气体调节或提高 f 可升高 E，用空间扩容流体可降低 E。区间与和谐之眼相同：共振 ±10、稳定 ±40、紧张 ±70、临界 ±100，再超出则失稳，吹散吸积盘。
            // @formatter:on
            BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "e.tip2")));
        // flux: the purge setpoint (yellow, when set) and the 90 warning (red) as ticks
        final double phi = q.Phi;
        final boolean erupting = phi >= QuasarParams.ERUPT_WARN;
        final double purgeAt = m.getPurgeAt();
        final String ticks = purgeAt > 0
            ? BTSGuiKit.ticks(
                BTSGuiKit.tick(purgeAt / QuasarParams.PHI_MAX, BTSGuiKit.TICK),
                BTSGuiKit.tick(QuasarParams.ERUPT_WARN / QuasarParams.PHI_MAX, BTSGuiKit.TICK_RED))
            : BTSGuiKit.tick(QuasarParams.ERUPT_WARN / QuasarParams.PHI_MAX, BTSGuiKit.TICK_RED);
        rows.bar(
            // #tr gtneverreset.beyond_the_stars.gui.quasar.flux
            // # Flux
            // # zh_CN 磁通
            BTSText.lang(K + "flux"),
            phi / QuasarParams.PHI_MAX,
            BTSText.lit((erupting ? "§c" : "") + Math.round(phi)),
            Grad.CYAN,
            ticks,
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.flux.tip
            // # Flux %s of 100, λ %s: at 100 the disc erupts (3x the stream for 3 s); the red tick is the 90 warning
            // # zh_CN 磁通 %s / 100，λ %s。达到 100 时吸积盘喷发，暴流在 3 秒内增至 3 倍。红色刻度为 90 的预警线
            // @formatter:on
            BTSText.lang(K + "flux.tip", Math.round(phi), String.format(Locale.ROOT, "%.2f", q.lam)),
            // #tr gtneverreset.beyond_the_stars.gui.quasar.flux.purge
            // # Yellow tick: the purge setpoint, flux %s (Directive Disc bit 3)
            // # zh_CN 黄色刻度为泄放设定值 %s（指令仓吸积盘组第 3 位）
            purgeAt > 0 ? BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "flux.purge", Math.round(purgeAt)))
                // #tr gtneverreset.beyond_the_stars.gui.quasar.flux.nopurge
                // # No purge setpoint (Disc control): Directive Disc bit 3 stays off
                // # zh_CN 吸积盘控制中未设泄放阈值，指令仓吸积盘组第 3 位保持关闭
                : BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "flux.nopurge")));
        // #tr gtneverreset.beyond_the_stars.gui.quasar.erupting
        // # Erupting soon: purge now or ride the eruption
        // # zh_CN 即将喷发。可立即泄放，或等待喷发
        if (erupting) rows.note(BTSRows.ICON_BAD, BTSGuiKit.BAD, BTSText.lang(K + "erupting"));
        massRow(rows);
        rows.bar(
            BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.integrity"),
            q.I / 100,
            BTSText.lit(BTSGuiKit.healthText(q.I) + Math.round(q.I)),
            BTSGuiKit.healthGrad(q.I),
            null,
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.quasar.integrity.tip
                // # Yield Y %s, Stability %s. Integrity 0 blows the disc out (the hole is kept).
                // # zh_CN 产率 Y %s，稳定度 %s。完整度归零时吸积盘会被吹散，黑洞仍会保留。
                K + "integrity.tip",
                String.format(Locale.ROOT, "%.2f", q.Yq),
                Math.round(QuasarParams.stability(q.E))));
        final boolean spinUp = m.spinningUp();
        final boolean past = m.getMass() > QuasarParams.M_REF * (1 + 1e-9) || m.getLatticeInForce() > 0 || q.oEff > 0;
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.gui.quasar.spin.tip
        // # λ %s. The stream G0 = λ a² b² (M/64)² up to 4,096 SM (past it: x the output multiplier), half to each jet port
        // # zh_CN λ %s。质量不超过 4,096 SM 时，暴流 G0 = λ a² b² (M/64)²，超出时再乘以输出倍率。每个喷口各占一半
        // @formatter:on
        final String spinTip = BTSText.lang(K + "spin.tip", String.format(Locale.ROOT, "%.2f", q.lam));
        // #tr gtneverreset.beyond_the_stars.gui.quasar.spinup
        // # Spinning up: the jets are faint until the spin reaches its equilibrium (about an hour)
        // # zh_CN 自旋正在增大。达到平衡前喷流较弱，约需一小时
        final String spinUpTip = spinUp ? BTSText.cat(BTSText.lit("§b"), BTSText.lang(K + "spinup")) : "";
        if (past) {
            rows.stat2(
                // #tr gtneverreset.beyond_the_stars.gui.quasar.spin
                // # Spin a
                // # zh_CN 自旋 a
                BTSText.lang(K + "spin"),
                BTSText.lit((spinUp ? "§b" : "") + String.format(Locale.ROOT, "%.3f", q.a)),
                // #tr gtneverreset.beyond_the_stars.gui.quasar.output
                // # Output
                // # zh_CN 输出
                BTSText.lang(K + "output"),
                BTSText.lit(String.format(Locale.ROOT, "x%.1f", m.getOutputX())),
                spinTip,
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.quasar.output.tip
                // # Output multiplier x%s: x1 is a maxed 4,096 SM quasar (9.8e16 EU/t). Square root past 4,096 SM, toward x31; Overdrive toward x100
                // # zh_CN 输出倍率 ×%s。×1 对应满载 4,096 SM 类星体（9.8e16 EU/t）。超过 4,096 SM 后按质量平方根增长，接近 ×31；超驱可接近 ×100
                // @formatter:on
                BTSText.lang(K + "output.tip", String.format(Locale.ROOT, "%.2f", m.getOutputX())),
                spinUpTip);
        } else {
            rows.stat(
                BTSText.lang(K + "spin"),
                BTSText.lit((spinUp ? "§b" : "") + String.format(Locale.ROOT, "%.3f", q.a)),
                spinTip,
                spinUpTip);
        }
        burstsRow(rows, q.G);
        jetRows(rows);
        feedRow(rows);
        coilRow(rows);
        latticeRows(rows);
        linksRow(rows);
    }

    /** The stream, both jets: "9,796 Bu/t = 9.8e16 EU/t", the words in the tooltip (§10.3). */
    private void burstsRow(BTSRows.Builder rows, double g) {
        rows.stat(
            // #tr gtneverreset.beyond_the_stars.gui.quasar.bursts
            // # Bursts
            // # zh_CN 射线暴
            BTSText.lang(K + "bursts"),
            BTSText.lit(BTSFormat.buCompact(g) + " Bu/t §7= §f" + BTSFormat.euOfBu(g)),
            // #tr gtneverreset.beyond_the_stars.gui.quasar.bursts.tip
            // # The stream, both jets: %s
            // # zh_CN 两个喷口的暴流总量：%s
            BTSText.lang(K + "bursts.tip", BTSFormat.buEu(g)),
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.bursts.tip2
            // # 1 Bu/t = 10^13 EU/t once a crown turns it into power (quadrillion = 10^15, quintillion = 10^18).
            // # zh_CN 经热化冠转换后，1 Bu/t = 10^13 EU/t（quadrillion = 10^15，quintillion = 10^18）。
            // @formatter:on
            BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "bursts.tip2")));
    }

    /**
     * SMBH (smbh-v1.md §1.2, §2.3, §3.2, §5): the lattice section. Saturation while it is not held on MagMatter coils;
     * with a lattice in force the band, the intake bar and its line, the buffer, Overdrive, Unbound and a shed.
     */
    private void latticeRows(BTSRows.Builder rows) {
        final MTEQuasarEngine m = multiblock;
        final QuasarResult r = m.lastResult();
        final int L = m.getLatticeInForce();
        final boolean saturationShown = !m.isSaturated() && m.getCoilTier() >= QuasarParams.LATTICE_COIL;
        if (L == 0 && !saturationShown && m.getLatticeBuilt() == 0) {
            shedRow(rows);
            return;
        }
        rows.section(
            // #tr gtneverreset.beyond_the_stars.gui.quasar.sec.lattice
            // # Lattice
            // # zh_CN 晶格
            BTSText.lang(K + "sec.lattice"),
            // #tr gtneverreset.beyond_the_stars.gui.quasar.sec.lattice.v
            // # %s
            // # zh_CN %s
            L > 0 ? BTSText.lang(K + "sec.lattice.v", latticeLabelArgument(L)) : "");
        if (!m.isSaturated()) {
            final int sec = m.getSaturationSeconds();
            final boolean built = m.getLatticeBuilt() > 0;
            rows.check(
                built ? BTSChecklist.State.BAD : BTSChecklist.State.WARN,
                // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.saturation.first
                // # Reach Saturation first
                // # zh_CN 请先达到饱和
                // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.saturation
                // # Saturation
                // # zh_CN 饱和
                BTSText.lang(built ? K + "chk.saturation.first" : K + "chk.saturation"),
                BTSText.lit(BTSFormat.duration(sec) + " / 1h 0m"),
                sec / (double) MTEQuasarEngine.SATURATION_SECONDS,
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.saturation.tip
                // # Saturation: 4,096 SM on MagMatter coils with |E| at most 40 (Stable or better) for 1 hour unbroken. Then the Supermassive Lattice counts.
                // # zh_CN 在磁物质线圈下将质量维持在 4,096 SM 且 |E| 不超过 40（稳定或更好），连续一小时即达到饱和。之后超大质量晶格才会生效。
                // @formatter:on
                BTSText.lang(K + "chk.saturation.tip"),
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.saturation.tip2
                // # Hold E near 0 with trims and purges: at f 0.85 unattended, every eruption kicks E past 40 and the streak starts again.
                // # zh_CN 用调节和泄放将 E 保持在 0 附近。无人控制的 f 0.85 每次喷发都会使 E 超过 40，连续计时重新开始。
                // @formatter:on
                BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "chk.saturation.tip2")));
            shedRow(rows);
            return;
        }
        if (L == 0) {
            // #tr gtneverreset.beyond_the_stars.gui.quasar.lat.coils
            // # The lattice counts only on MagMatter (T4) Disc Field Coils
            // # zh_CN 超大质量晶格只在磁物质（T4）吸积盘场线圈下生效
            if (m.getLatticeBuilt() > 0) rows.note(BTSRows.ICON_WARN, BTSGuiKit.WARN, BTSText.lang(K + "lat.coils"));
            shedRow(rows);
            return;
        }
        // the band: x, the setpoint as a tick
        final double safe = QuasarParams.LATTICE_SAFE[L], top = QuasarParams.LATTICE_TOP[L];
        final double sp = m.getMassCap();
        final double spX = sp <= safe ? 0 : sp >= top ? 1 : Math.log(sp / safe) / Math.log(top / safe);
        rows.bar(
            // #tr gtneverreset.beyond_the_stars.gui.quasar.band
            // # Band
            // # zh_CN 质量区间
            BTSText.lang(K + "band"),
            r.x,
            BTSText.lit(String.format(Locale.ROOT, "x %.2f", r.x)),
            Grad.GOLD,
            BTSGuiKit.tick(spX, BTSGuiKit.AQUA),
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.quasar.band.tip
                // # M %s SM: safe limit %s, top %s; the aqua tick is the mass setpoint, %s SM
                // # zh_CN M %s SM：安全上限 %s，区间上限 %s。青色刻度为目标质量 %s SM
                K + "band.tip",
                MTEQuasarEngine.fmt(m.getMass()),
                MTEQuasarEngine.fmt(safe),
                MTEQuasarEngine.fmt(top),
                MTEQuasarEngine.fmt(sp)),
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.band.tip2
            // # x = log(M / safe) / log(top / safe). Holding the hole at x takes 1 + 3x times the Eddington feed of intake.
            // # zh_CN x = log(M / 安全上限) / log(区间上限 / 安全上限)。将质量保持在 x 位置需要 1 + 3x 倍爱丁顿进料基准的总进气。
            // @formatter:on
            BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "band.tip2")));
        // the intake: Disc, Hold-up (its shortfall red), Growth, on 1.1x the 5x cap
        final double cap = Math.max(1e-9, r.intakeCap);
        final double full = cap * INTAKE_SCALE;
        final double disc = m.getGasDrawn(), hold = r.holdUpLitres, grow = r.growthLitres;
        final double shortL = Math.max(0, r.holdUpNeed - hold);
        final double total = disc + hold + grow;
        rows.stack(
            // #tr gtneverreset.beyond_the_stars.gui.quasar.intake
            // # Intake
            // # zh_CN 进气
            BTSText.lang(K + "intake"),
            new double[][] { { disc / full, SEG_DISC }, { hold / full, SEG_HOLD }, { shortL / full, SEG_SHORT },
                { grow / full, SEG_GROWTH } },
            BTSText.lit(BTSFormat.pct(total / cap)),
            BTSGuiKit.tick(1 / INTAKE_SCALE, BTSGuiKit.TICK_RED),
            // #tr gtneverreset.beyond_the_stars.gui.quasar.intake.tip
            // # Intake %s of %s L/s max (5x the Eddington feed, %s)
            // # zh_CN 进气 %s / %s L/s（上限为爱丁顿进料基准的 5 倍，%s）
            BTSText.lang(K + "intake.tip", BTSFormat.litres(total), BTSFormat.litres(cap), m.getGas().displayName),
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.quasar.intake.tip.t
                // # Per tick: %s of %s L/t (Disc %s, Hold-up %s, Growth %s)
                // # zh_CN 每刻 %s / %s L/t（吸积盘 %s，质量维持 %s，增长 %s）
                K + "intake.tip.t",
                BTSFormat.litres(total / 20),
                BTSFormat.litres(cap / 20),
                BTSFormat.litres(disc / 20),
                BTSFormat.litres(hold / 20),
                BTSFormat.litres(grow / 20)),
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.intake.tip2
            // # White: Disc (your feed f, the only part that moves E). Amber: Hold-up (keeps the mass over the safe limit; red where it is short). Green: Growth (makes the hole bigger).
            // # zh_CN 白色为吸积盘进料（由 f 决定，只有这部分影响 E）；琥珀色为质量维持（保持超出安全上限的质量，供给不足处标红）；绿色用于增长。
            // @formatter:on
            BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "intake.tip2")),
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.intake.tip3
            // # The red tick is the 5x cap. Put more gas in the rim hatches than f draws: the rest holds the hole up, then grows it.
            // # zh_CN 红色刻度为 5 倍上限。供应超过 f 需求的气体，剩余部分先用于维持质量，再用于增长。
            // @formatter:on
            BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "intake.tip3")));
        final boolean shed = m.state().shed;
        // two rows: one line cut the Growth and the mass change per hour off the panel (seen in the dev client)
        // the hold-up's share only when it is short (the bar's red gap and the leak row say so too): at an Unbound
        // hole's G-litre figures "(100%)" no longer fit the row
        final boolean holdShort = r.holdUpNeed > 0 && r.holdUpCoverage < 1 - 1e-9;
        final String split = holdShort ? BTSText.lang(
            // #tr gtneverreset.beyond_the_stars.gui.quasar.intake.line.short
            // # Disc %s · Hold-up §c%s (%s)
            // # zh_CN 吸积盘 %s · 维持 §c%s（%s）
            K + "intake.line.short",
            BTSFormat.litres(disc),
            BTSFormat.litres(hold),
            BTSFormat.pct(r.holdUpCoverage))
            // #tr gtneverreset.beyond_the_stars.gui.quasar.intake.line
            // # Disc %s · Hold-up %s
            // # zh_CN 吸积盘 %s · 维持 %s
            : BTSText.lang(K + "intake.line", BTSFormat.litres(disc), BTSFormat.litres(hold));
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.gui.quasar.intake.line.tip
        // # Last second, L/s. The mass change per hour counts the disc's own growth, the Growth segment, a leak and a shed.
        // # zh_CN 上一秒的用量，单位 L/s。每小时质量变化计入吸积盘本身的增长、进气增长、泄漏和主动减质。
        // @formatter:on
        rows.note(BTSRows.ICON_NONE, BTSGuiKit.VALUE, split, BTSText.lang(K + "intake.line.tip"));
        // B-164 #1: at the setpoint the Growth segment draws nothing (QA-B09), and the row says why
        final boolean atSetpoint = grow <= 0 && m.getMass() >= m.getMassCap() * (1 - 1e-9);
        // #tr gtneverreset.beyond_the_stars.gui.quasar.intake.line2.shed
        // # Growth %s: shedding, 2 %% a second
        // # zh_CN 增长 %s：正在减质，每秒 2 %%
        final String growth = shed ? BTSText.lang(K + "intake.line2.shed", BTSFormat.litres(grow))
            // #tr gtneverreset.beyond_the_stars.gui.quasar.intake.line2.at
            // # Growth 0: at the setpoint
            // # zh_CN 增长 0：已达到目标质量
            : atSetpoint ? BTSText.lang(K + "intake.line2.at")
                // #tr gtneverreset.beyond_the_stars.gui.quasar.intake.line2
                // # Growth %s → %s
                // # zh_CN 增长 %s → %s
                : BTSText.cat(
                    BTSText.lang(K + "intake.line2", BTSFormat.litres(grow), ""),
                    rateText(m.getMassRatePerHour()));
        rows.note(BTSRows.ICON_NONE, BTSGuiKit.VALUE, growth, BTSText.lang(K + "intake.line.tip"));
        if (r.leaking) {
            rows.note(
                BTSRows.ICON_BAD,
                BTSGuiKit.BAD,
                // #tr gtneverreset.beyond_the_stars.gui.quasar.leaking
                // # Leaking: %s
                // # zh_CN 正在泄漏：%s
                BTSText.cat(BTSText.lang(K + "leaking", ""), rateText(m.getLeakRatePerHour())),
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.quasar.leaking.tip
                // # The hold-up is short: the mass over the safe limit halves (on a log scale) every hour, never below the safe limit. Nothing is damaged.
                // # zh_CN 质量维持气体不足。超过安全上限的质量每小时按对数尺度减半，最低回到安全上限，不会损坏设备。
                // @formatter:on
                BTSText.lang(K + "leaking.tip"));
        }
        // the Accretion Buffer
        final double bufS = m.getBufferSeconds();
        final boolean bufShort = bufS < QuasarParams.FEED_SHORT_SECONDS;
        rows.stat(
            // #tr gtneverreset.beyond_the_stars.gui.quasar.buffer
            // # Accretion Buffer
            // # zh_CN 吸积缓冲罐
            BTSText.lang(K + "buffer"),
            BTSText.lit((bufShort ? "§c" : "") + (Double.isInfinite(bufS) ? "-" : BTSFormat.duration((long) bufS))),
            // #tr gtneverreset.beyond_the_stars.gui.quasar.buffer.tip
            // # %s / %s L of the feed gas
            // # zh_CN 进料气体 %s / %s L
            BTSText.lang(K + "buffer.tip", BTSFormat.exact(m.bufferShown()), BTSFormat.exact(m.bufferCap())),
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.buffer.tip2
            // # Holds 60 s of Disc + Hold-up; Growth takes only what is over that. Under 30 s: Directive Horizon bit 2.
            // # zh_CN 储存吸积盘和质量维持 60 秒的用量。增长只消耗超出储量的部分。低于 30 秒时触发指令仓视界组第 2 位。
            // @formatter:on
            BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "buffer.tip2")));
        // Overdrive (L3+)
        final double o = m.getOverdriveInUse();
        if (L >= QuasarParams.LATTICE_OVERDRIVE) {
            final boolean shortOd = !shed && r.overdriveNeed > 0 && r.overdriveCoverage < 1 - 1e-9;
            final double need = QuasarParams.overdriveUpkeep(o, r.n);
            rows.bar(
                // #tr gtneverreset.beyond_the_stars.gui.quasar.overdrive
                // # Overdrive
                // # zh_CN 超驱
                BTSText.lang(K + "overdrive"),
                o,
                BTSText.lit((shortOd ? "§c" : "") + BTSFormat.pct(o)),
                Grad.LAVENDER,
                null,
                BTSText.lang(
                // @formatter:off
                    // #tr gtneverreset.beyond_the_stars.gui.quasar.overdrive.tip
                    // # Overdrive %s: %s L/s each of Excited Stellar Plasma Mixture and Hyperdense Stellar Mixture, %s paid
                    // # zh_CN 超驱 %s：每种流体各需 %s L/s（激发态恒星等离子体混合物及超致密恒星混合物），已供应 %s
                    // @formatter:on
                    K + "overdrive.tip",
                    BTSFormat.pct(o),
                    BTSFormat.litres(need),
                    BTSFormat.pct(r.overdriveNeed > 0 ? r.overdriveCoverage : 0)),
                BTSText.lang(
                    // #tr gtneverreset.beyond_the_stars.gui.quasar.overdrive.tip.x
                    // # Output x%s without it, x%s with it (never past x100, 9.8e18 EU/t)
                    // # zh_CN 未超驱时输出 ×%s，超驱后 ×%s，上限 ×100（9.8e18 EU/t）
                    K + "overdrive.tip.x",
                    String.format(Locale.ROOT, "%.1f", QuasarParams.outputX(m.getMass(), 0)),
                    String.format(Locale.ROOT, "%.1f", QuasarParams.outputX(m.getMass(), o))),
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.quasar.overdrive.tip2
                // # Set it in the Supermassive Lattice panel, OpenComputers, or a Burst Control Hatch in Overdrive mode. Running dry fades it over 1 s; nothing breaks.
                // # zh_CN 可通过超大质量晶格面板、OpenComputers 或超驱模式的射线暴控制仓设置。供给中断时超驱在 1 秒内淡出，不会损坏设备。
                // @formatter:on
                BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "overdrive.tip2")),
                m.overdriveFromHatch() ? BTSText.cat(BTSText.lit("§b"), BTSText.lang(K + "od.hatch")) : "");
            if (o > 0 && shed) {
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.quasar.upkeep
                // # Upkeep
                // # zh_CN 维持消耗
                // #tr gtneverreset.beyond_the_stars.gui.quasar.upkeep.shed
                // # idle while the hole sheds
                // # zh_CN 黑洞减质期间不消耗
                // #tr gtneverreset.beyond_the_stars.gui.quasar.upkeep.tip
                // # Excited Stellar Plasma Mixture and Hyperdense Stellar Mixture from the trim sockets, then the rim gas hatches (ME stocking hatches work there): 100,000 x o² x 2^-n L/s each. In brackets: how much of it was paid last second.
                // # zh_CN 激发态恒星等离子体混合物和超致密恒星混合物各需 100,000 × o² × 2^-n L/s。优先从调节接口抽取，再从环缘输入仓抽取，环缘可用 ME 存量输入仓。括号内为上一秒的供应比例。
                // @formatter:on
                rows.stat(BTSText.lang(K + "upkeep"), BTSText.lang(K + "upkeep.shed"), BTSText.lang(K + "upkeep.tip"));
            } else if (o > 0 && m.state().hole != QuasarState.Hole.OPEN) {
                // a dark disc burns nothing and makes nothing (§3.2): idle, not "0 % paid"
                // #tr gtneverreset.beyond_the_stars.gui.quasar.upkeep.dark
                // # idle while the disc is dark
                // # zh_CN 吸积盘熄灭期间不消耗
                rows.stat(BTSText.lang(K + "upkeep"), BTSText.lang(K + "upkeep.dark"), BTSText.lang(K + "upkeep.tip"));
            } else if (o > 0) {
                rows.stat(
                    BTSText.lang(K + "upkeep"),
                    BTSText.lit(
                        // "100,000 L/s each, 100% paid" was cut to "pai." in the dev client; "paid" is in the tooltip
                        (shortOd ? "§c" : "") + BTSFormat.litres(need)
                            + " L/s §7each (§f"
                            + BTSFormat.pct(r.overdriveNeed > 0 ? r.overdriveCoverage : 0)
                            + "§7)"),
                    BTSText.lang(K + "upkeep.tip"));
            }
        } else if (o > 0) {
            rows.note(BTSRows.ICON_WARN, BTSGuiKit.WARN, BTSText.lang(K + "od.needs"));
        }
        // Unbound (L4)
        if (m.isUnbound() && L == QuasarParams.LATTICE_MAX) {
            rows.stat(
                // #tr gtneverreset.beyond_the_stars.gui.quasar.unbound
                // # Unbound
                // # zh_CN 解限
                BTSText.lang(K + "unbound"),
                BTSText.lit(
                    String.format(Locale.ROOT, "n %.2f §7anchor §f", r.n) + BTSFormat.litres(r.anchorNeed) + " L/s"),
                BTSText.lang(
                    // #tr gtneverreset.beyond_the_stars.gui.quasar.unbound.tip
                    // # Unbound n %s: the anchor needs %s L/s of Primordial Matter (%s paid)
                    // # zh_CN 解限翻倍次数 n 为 %s，锚定需要 %s L/s 原初物质（已供应 %s）
                    K + "unbound.tip",
                    String.format(Locale.ROOT, "%.2f", r.n),
                    BTSFormat.litres(r.anchorNeed),
                    BTSFormat.pct(r.anchorCoverage)),
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.quasar.unbound.tip2
                // # Each doubling past 67,108,864 SM halves the Overdrive upkeep; the anchor is 1,024 x 4^(n²) L/s. Short: a safe shed to the doubling the supply pays for.
                // # zh_CN 超过 67,108,864 SM 后，质量每翻一倍，超驱维持消耗减半，锚定消耗为 1,024 × 4^(n²) L/s。供给不足时安全减质至当前供给可维持的翻倍等级。
                // @formatter:on
                BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "unbound.tip2")));
            if (r.anchorShort) {
                rows.note(
                    BTSRows.ICON_BAD,
                    BTSGuiKit.BAD,
                    BTSText.lang(K + "anchor.short", String.format(Locale.ROOT, "%.2f", r.anchorPaysN)),
                    // #tr gtneverreset.beyond_the_stars.gui.quasar.anchor.short.tip
                    // # No damage: missing upkeep only sheds mass (2% a second).
                    // # zh_CN 维持供给不足只会降低质量，每秒减去 2%，不会损坏设备。
                    BTSText.lang(K + "anchor.short.tip"));
            }
        }
        shedRow(rows);
    }

    /**
     * The shed note: shown with or without a lattice (a coil-downgrade shed has none, QA-B12), and only once a disc
     * second has run since a load, so a saved shed never reads "Shedding to 0 SM" (QA-B36).
     */
    private void shedRow(BTSRows.Builder rows) {
        final MTEQuasarEngine m = multiblock;
        final QuasarResult r = m.lastResult();
        if (!m.state().shed || !r.shedding) return;
        rows.note(
            BTSRows.ICON_WARN,
            BTSGuiKit.WARN,
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.quasar.shedding
                // # Shedding to %s SM, %s left
                // # zh_CN 正在减质至 %s SM，剩余 %s
                K + "shedding",
                r.shedTarget >= 999_999.5 ? BTSFormat.litres(r.shedTarget) : MTEQuasarEngine.fmt(r.shedTarget),
                BTSFormat.duration(Math.round(QuasarParams.shedSeconds(m.getMass(), r.shedTarget)))),
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.shedding.tip
            // # Why: %s. A shed takes 2 %% of the mass a second; the crowns make nothing while it lasts.
            // # zh_CN 原因：%s。减质以每秒 2 %% 的速率进行，期间热化冠不产电。
            // @formatter:on
            BTSText.lang(K + "shedding.tip", MTEQuasarEngine.shedWhy(r.shedReason)));
    }

    private void massRow(BTSRows.Builder rows) {
        final double mass = multiblock.getMass(), cap = Math.max(1, multiblock.getMassCap());
        final int L = multiblock.getLatticeInForce();
        if (L > 0) {
            // with a lattice: a log scale from 4,096 SM to the band top (an Unbound hole: four doublings past it);
            // the yellow tick is the safe limit, the aqua one the mass setpoint
            final double lo = QuasarParams.M_REF, hi = sliderTop(multiblock);
            final double span = Math.log(hi / lo);
            final double f = mass <= lo ? 0 : Math.log(mass / lo) / span;
            rows.bar(
                // #tr gtneverreset.beyond_the_stars.gui.quasar.mass
                // # Mass
                // # zh_CN 质量
                BTSText.lang(K + "mass"),
                f,
                BTSText.lit(BTSFormat.fmt1(mass) + " SM"),
                Grad.GOLD,
                BTSGuiKit.ticks(
                    BTSGuiKit.tick(Math.log(QuasarParams.LATTICE_SAFE[L] / lo) / span, BTSGuiKit.TICK),
                    BTSGuiKit.tick(Math.log(Math.max(lo, cap) / lo) / span, BTSGuiKit.AQUA)),
                BTSText.lang(
                // @formatter:off
                    // #tr gtneverreset.beyond_the_stars.gui.quasar.mass.tip.lattice
                    // # Mass %s SM; setpoint %s (aqua tick), safe limit %s (yellow tick), band top %s
                    // # zh_CN 质量 %s SM，目标 %s（青色刻度），安全上限 %s（黄色刻度），区间上限 %s
                    // @formatter:on
                    K + "mass.tip.lattice",
                    BTSFormat.fmt1(mass),
                    MTEQuasarEngine.fmt(cap),
                    MTEQuasarEngine.fmt(QuasarParams.LATTICE_SAFE[L]),
                    MTEQuasarEngine.fmt(QuasarParams.LATTICE_TOP[L])),
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.quasar.mass.tip.lattice2
                // # Log scale from 4,096 SM. Over the safe limit the mass is held by hold-up gas; growth stops at the setpoint.
                // # zh_CN 从 4,096 SM 起采用对数刻度。超过安全上限的质量需要气体维持，达到目标时停止增长。
                // @formatter:on
                BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "mass.tip.lattice2")));
            return;
        }
        rows.bar(
            BTSText.lang(K + "mass"),
            mass / cap,
            BTSText.lit((mass >= cap - 1e-6 ? "§6" : "") + BTSFormat.fmt1(mass) + " SM"),
            Grad.GOLD,
            null,
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.quasar.mass.tip
                // # Mass %s / %s SM (coil T%s cap), spin a %s. Growth stops at the cap.
                // # zh_CN 质量 %s / %s SM（T%s 线圈上限），自旋 a %s。达到上限后停止增长。
                K + "mass.tip",
                BTSFormat.fmt1(mass),
                MTEQuasarEngine.fmt(cap),
                multiblock.getCoilTier(),
                String.format(Locale.ROOT, "%.3f", multiblock.state().a)));
    }

    private void jetRows(BTSRows.Builder rows) {
        for (JetPort port : JetPort.VALUES) {
            final String dock = multiblock.jetDock(port);
            final double bu = multiblock.jetBu(port);
            final String value;
            if (dock == null || multiblock.jetRefused(port)) {
                // the EU/t (the row is short); the Bu/t and why it vents are in the tooltip
                // #tr gtneverreset.beyond_the_stars.gui.quasar.venting
                // # venting
                // # zh_CN 正在逸散
                // #tr gtneverreset.beyond_the_stars.gui.quasar.nodock
                // # none docked
                // # zh_CN 未对接
                value = bu > 0 ? "§6" + tr(K + "venting") + " §f" + BTSFormat.euOfBu(bu) : "§8" + tr(K + "nodock");
            } else {
                final boolean clipped = bu - multiblock.jetTaken(port) > 0.005;
                // the Bu/t (aqua: the dock takes it all, gold: clipped) and its EU/t (§10.3); the dock's name and the
                // exact Bu/t are in the tooltip and the Jets & links panel
                value = (clipped ? "§6" : "§b") + BTSFormat.buCompact(bu) + " Bu/t §7= §f" + BTSFormat.euOfBu(bu);
            }
            rows.stat(BTSText.lang(K + "jet." + port.key), BTSText.lit(value), jetLine(multiblock, port),
            // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.quasar.jet.tip
                // # Dock a Burst Thermaliser Crown or a Wormhole Mouth on the cap's port cell; an empty port vents
                // # zh_CN 将热化冠或虫洞口对接到端盖外的喷口格。喷口未对接时，暴流会逸散
                // @formatter:on
                BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "jet.tip")),
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.quasar.jet.tip.colour
                // # Aqua: the dock takes it all; gold: the dock's cap clips some (stack a second crown)
                // # zh_CN 青色表示接收装置可接收全部暴流。金色表示超出装置上限，可叠放第二座热化冠
                // @formatter:on
                BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "jet.tip.colour")));
        }
    }

    /** A dock's name without where it leads ("Wormhole Mouth to 1, 2, 3 (dim 0)" reads "Wormhole Mouth"). */
    static String shortDock(String dock) {
        final int to = dock.indexOf(" to ");
        return to > 0 ? dock.substring(0, to) : dock;
    }

    private void feedRow(BTSRows.Builder rows) {
        final MTEQuasarEngine m = multiblock;
        final QuasarGas gas = m.getGas();
        final double medd = QuasarParams.eddingtonFeed(m.state().M, gas);
        final long buffer = m.buffer(MTEQuasarEngine.gasFluid(gas));
        rows.stat(
            BTSText.cat(
                BTSText.lang(gasNameKey(gas)),
                BTSText.lit(" f " + String.format(Locale.ROOT, "%.2f", m.getFeed()))),
            BTSText.lit(BTSFormat.litres(m.getGasDrawn()) + " / " + BTSFormat.litres(medd) + " L/s"),
            // #tr gtneverreset.beyond_the_stars.gui.quasar.feed.tip
            // # Drawn %s of the Eddington feed %s L/s (f x Medd)
            // # zh_CN 抽取 %s，爱丁顿进料基准为 %s L/s（f × Medd）
            BTSText.lang(K + "feed.tip", MTEQuasarEngine.fmt(m.getGasDrawn()), MTEQuasarEngine.fmt(medd)),
            BTSText.lang(
            // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.quasar.feed.buffer
                // # Accretion Buffer %s / %s L: %s of Disc + Hold-up (refilled every tick from the rim hatches)
                // # zh_CN 吸积缓冲罐 %s / %s L，可维持 %s 的吸积盘和质量维持用量（每刻从环缘输入仓补充）
                // @formatter:on
                K + "feed.buffer",
                BTSFormat.exact(buffer),
                BTSFormat.exact(m.bufferCap()),
                Double.isInfinite(m.getBufferSeconds()) ? "-" : BTSFormat.duration((long) m.getBufferSeconds())),
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.quasar.feed.trims
                // # Trims this second: gas +%s, Space -%s units
                // # zh_CN 本秒调节量：气体 +%s，空间 −%s 单位
                K + "feed.trims",
                String.format(Locale.ROOT, "%.0f", m.getTrimGasUnits()),
                String.format(Locale.ROOT, "%.0f", m.getTrimSpaceUnits())));
    }

    private void coilRow(BTSRows.Builder rows) {
        final MTEQuasarEngine m = multiblock;
        if (!m.isPowerOk()) {
            rows.check(
                BTSChecklist.State.BAD,
                // #tr gtneverreset.beyond_the_stars.gui.quasar.coil.short
                // # Coil power SHORT
                // # zh_CN 线圈供电不足
                BTSText.lang(K + "coil.short"),
                BTSText.lit("b = 0"),
                -1,
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.quasar.coil.short.tip
                // # The control box's Energy / Laser Hatches cannot pay 2 A UXV x b²: b = 0, the jets stop and the flux freezes
                // # zh_CN 控制箱的能源仓或激光仓无法提供 2 A UXV × b²。b 降至 0，喷流停止，磁通冻结
                // @formatter:on
                BTSText.lang(K + "coil.short.tip"));
            return;
        }
        rows.stat(
            // #tr gtneverreset.beyond_the_stars.gui.quasar.coils
            // # Coils b %s
            // # zh_CN 线圈 b %s
            BTSText.lang(K + "coils", String.format(Locale.ROOT, "%.2f", m.getBInUse())),
            BTSText.lit(BTSFormat.euT(m.getCoilEUt()) + " EU/t"),
            // #tr gtneverreset.beyond_the_stars.gui.quasar.coils.tip
            // # Coil power 2 A UXV x b² while the hole is open; b is at most the coil tier (T%s)
            // # zh_CN 黑洞开启时线圈功耗为 2 A UXV × b²。b 最高为线圈等级（T%s）
            BTSText.lang(K + "coils.tip", m.getCoilTier()),
            // #tr gtneverreset.beyond_the_stars.gui.quasar.coils.hatch
            // # b set by a Burst Control Hatch (Field b mode)
            // # zh_CN b 由射线暴控制仓设置（场强 b 模式）
            m.bFromHatch() ? BTSText.cat(BTSText.lit("§b"), BTSText.lang(K + "coils.hatch")) : "");
    }

    /** The machines this quasar feeds (as the conduit reports them): a count, each host in the tooltip. */
    private void linksRow(BTSRows.Builder rows) {
        final List<MTEQuasarEngine.HostReport> hosts = multiblock.hostReports();
        if (hosts.isEmpty()) return;
        final List<String> tip = new ArrayList<>();
        for (MTEQuasarEngine.HostReport h : hosts) tip.add(hostLine(h));
        // #tr gtneverreset.beyond_the_stars.gui.quasar.links.tip
        // # As the conduit reports them: σ = bursts received / the host's demand
        // # zh_CN 由导管汇报。σ = 实收暴流 / 主机需求
        tip.add(BTSText.cat(BTSText.lit("§7"), BTSText.lang(K + "links.tip")));
        rows.stat(
            // #tr gtneverreset.beyond_the_stars.gui.quasar.links
            // # Feeds
            // # zh_CN 供给
            BTSText.lang(K + "links"),
            // #tr gtneverreset.beyond_the_stars.gui.quasar.links.n
            // # %s machines
            // # zh_CN %s 台机器
            BTSText.lit("§a" + (hosts.size() == 1 ? hosts.get(0).label : tr(K + "links.n", hosts.size()))),
            tip.toArray(new String[0]));
    }

    /** §5.4 No hole / Dormant: what Open needs, every line met or not. Consumes nothing. */
    private void closedRows(BTSRows.Builder rows) {
        final MTEQuasarEngine m = multiblock;
        final boolean dormant = hole() == QuasarState.Hole.DORMANT;
        // #tr gtneverreset.beyond_the_stars.gui.quasar.sec.reopen
        // # To re-open the hole (mass kept)
        // # zh_CN 重新开启黑洞（保留质量）
        // #tr gtneverreset.beyond_the_stars.gui.quasar.sec.open
        // # To open the hole (64 SM)
        // # zh_CN 开启黑洞（64 SM）
        rows.section(BTSText.lang(dormant ? K + "sec.reopen" : K + "sec.open"), "");
        final BTSChecklist c = new BTSChecklist();
        final ItemStack slot = m.getControllerSlot();
        final boolean seedIn;
        if (dormant) {
            final ItemStack opener = ItemList.Black_Hole_Opener.get(1L);
            seedIn = slot != null && opener != null && GTUtility.areStacksEqual(slot, opener, true);
        } else {
            seedIn = slot != null && SLQuasarItems.quasarSeed != null && slot.getItem() == SLQuasarItems.quasarSeed;
        }
        c.add(
            seedIn,
            // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.bhseed
            // # Black Hole Seed
            // # zh_CN 黑洞种子
            // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.seed
            // # Quasar Seed
            // # zh_CN 类星体种子
            BTSText.lang(dormant ? K + "chk.bhseed" : K + "chk.seed"),
            // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.inslot
            // # in the slot
            // # zh_CN 已放入槽位
            // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.slot
            // # controller slot
            // # zh_CN 控制器槽
            BTSText.lang(seedIn ? K + "chk.inslot" : K + "chk.slot"),
            -1,
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.bhseed.tip
            // # A dormant hole re-opens with one of GT's Black Hole Seeds in the controller slot
            // # zh_CN 将 GregTech 的黑洞种子放入控制器槽，可重新开启休眠黑洞
            // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.seed.tip
            // # Put a Quasar Seed in the controller slot (beside the power button): the hole starts at 64 SM with no spin
            // # zh_CN 将类星体种子放入电源按钮旁的控制器槽。黑洞初始质量为 64 SM，自旋为 0
            // @formatter:on
            BTSText.lang(dormant ? K + "chk.bhseed.tip" : K + "chk.seed.tip"));
        final int gas = m.gasHatchCount();
        c.add(
            gas > 0,
            // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.gas
            // # Rim gas hatches
            // # zh_CN 环缘进气仓
            BTSText.lang(K + "chk.gas"),
            BTSText.lit(String.valueOf(gas)),
            -1,
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.gas.tip
            // # Input Hatches in the 24 Rim Gas Injector sockets (ME stocking hatches are fine): the feed gas
            // # zh_CN 在 24 个环缘气体注入接口安装输入仓以供气，可使用 ME 存量输入仓
            // @formatter:on
            BTSText.lang(K + "chk.gas.tip"));
        final String power = m.coilPowerKinds();
        c.add(
            !power.isEmpty(),
            // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.power
            // # Coil power hatch
            // # zh_CN 线圈能源仓
            BTSText.lang(K + "chk.power"),
            // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.none
            // # none
            // # zh_CN 无
            power.isEmpty() ? BTSText.lang(K + "chk.none") : power,
            -1,
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.power.tip
            // # Energy or Laser Hatches in the control box, any mix: 2 A UXV x b² while the hole is open
            // # zh_CN 在控制箱安装能源仓或激光仓，可混用。黑洞开启时需要 2 A UXV × b²
            // @formatter:on
            BTSText.lang(K + "chk.power.tip"));
        final int coil = m.getCoilTier();
        c.add(
            coil > 0,
            // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.coils
            // # Disc Field Coils
            // # zh_CN 吸积盘场线圈
            BTSText.lang(K + "chk.coils"),
            // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.coils.v
            // # all T%s
            // # zh_CN 全部 T%s
            // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.coils.mixed
            // # mixed
            // # zh_CN 等级混用
            coil > 0 ? BTSText.lang(K + "chk.coils.v", coil) : BTSText.lang(K + "chk.coils.mixed"),
            -1,
            // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.coils.tip
            // # Every Disc Field Coil must be the same tier
            // # zh_CN 全部吸积盘场线圈必须为同一等级
            BTSText.lang(K + "chk.coils.tip"));
        if (dormant) {
            final boolean fits = m.getMass() <= m.getStructureTop() * (1 + 1e-9);
            c.add(
                fits,
                // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.holds
                // # The structure holds
                // # zh_CN 结构足以维持质量
                BTSText.lang(K + "chk.holds"),
                BTSText.lit(MTEQuasarEngine.fmt(m.getStructureTop()) + " SM"),
                -1,
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.holds.tip
                // # The hole is %s SM: the coils (and a lattice in force) must hold it, or it will not open
                // # zh_CN 黑洞质量为 %s SM。线圈及生效的晶格必须能维持该质量，否则无法开启
                // @formatter:on
                BTSText.lang(K + "chk.holds.tip", MTEQuasarEngine.fmt(m.getMass())));
        }
        rows.checks(c);
        if (dormant) massRow(rows);
        // #tr gtneverreset.beyond_the_stars.gui.quasar.open.hint
        // # Then press Open in Disc control.
        // # zh_CN 然后在吸积盘控制中点击开启。
        rows.para(BTSText.lang(K + "open.hint"), BTSGuiKit.DIM);
    }

    /** §5.4 Re-forming: the 300 s, the feed it needs, the mass; the jets stopped; the blow-out. */
    private void reformRows(BTSRows.Builder rows) {
        final MTEQuasarEngine m = multiblock;
        final int r = m.state().reform;
        rows.bar(
            // #tr gtneverreset.beyond_the_stars.gui.quasar.disc
            // # Disc
            // # zh_CN 吸积盘
            BTSText.lang(K + "disc"),
            r / (double) QuasarParams.REFORM_SECONDS,
            BTSText.lit(r + "/" + QuasarParams.REFORM_SECONDS + " s"),
            Grad.GOLD,
            null,
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.disc.tip
            // # The disc re-forms over %s s at a feed f of 0.3 or more; no jets meanwhile. The hole (mass, spin) is kept.
            // # zh_CN 进料 f 至少为 0.3 时，吸积盘需 %s 秒重建。这段时间没有喷流，黑洞质量和自旋会保留。
            // @formatter:on
            BTSText.lang(K + "disc.tip", QuasarParams.REFORM_SECONDS));
        final double f = m.getFeed();
        final boolean fed = f >= QuasarParams.REFORM_MIN_FEED - 1e-9;
        rows.check(
            fed ? BTSChecklist.State.OK : BTSChecklist.State.BAD,
            // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.feed
            // # Feed f 0.3 or more
            // # zh_CN 进料 f 至少为 0.3
            BTSText.lang(K + "chk.feed"),
            BTSText.lit(String.format(Locale.ROOT, "%.2f", f)),
            -1,
            // #tr gtneverreset.beyond_the_stars.gui.quasar.chk.feed.tip
            // # Under 0.3 the re-forming clock stands still
            // # zh_CN 低于 0.3 时，重建计时暂停
            BTSText.lang(K + "chk.feed.tip"));
        massRow(rows);
        // #tr gtneverreset.beyond_the_stars.gui.quasar.jets
        // # Jets
        // # zh_CN 喷流
        // #tr gtneverreset.beyond_the_stars.gui.quasar.stopped
        // # stopped
        // # zh_CN 已停止
        rows.stat(BTSText.lang(K + "jets"), BTSText.cat(BTSText.lit("§8"), BTSText.lang(K + "stopped")));
        // SMBH: a dark disc holds nothing up, so the lattice section (the leak, the buffer, the anchor) stays shown
        latticeRows(rows);
        final String ev = m.getLastEvent();
        // the whole event in the tooltip: the row is cut to the panel's width
        if (ev != null && !ev.isEmpty()) rows.note(BTSRows.ICON_BAD, BTSGuiKit.BAD, ev, ev);
    }

    private void notesRows(BTSRows.Builder rows) {
        final MTEQuasarEngine m = multiblock;
        final String conduit = m.conduitClosedWhere();
        if (!conduit.isEmpty()) {
            rows.note(
                BTSRows.ICON_WARN,
                BTSGuiKit.WARN,
                // #tr gtneverreset.beyond_the_stars.gui.quasar.conduit
                // # Conduit closed: %s
                // # zh_CN 导管已关闭：%s
                BTSText.lang(K + "conduit", conduit),
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.quasar.conduit.tip
                // # A stream met a closed Conduit element (no throat, or its upkeep short): Directive Disc bit 4 is on
                // # zh_CN 暴流遇到关闭的导管组件，原因可能是未安装喉管或燃料不足。指令仓吸积盘组第 4 位开启
                // @formatter:on
                BTSText.lang(K + "conduit.tip"));
        }
        final String ev = m.getLastEvent();
        if (hole() != QuasarState.Hole.REFORM && ev != null && !ev.isEmpty()) {
            rows.note(
                BTSRows.ICON_NONE,
                BTSGuiKit.DIM,
                BTSText.cat(BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.last", ""), ev),
                ev);
        }
        final String render = m.getRenderNote();
        if (render != null && !render.isEmpty()) rows.note(BTSRows.ICON_WARN, BTSGuiKit.WARN, render);
    }

    /** §5.4 Info: the questbook's "Opening the quasar", "Reading the disc" and "Burst Control". */
    @Override
    protected void addInfoRows(BTSRows.Builder rows) {
        for (String k : new String[] { "open", "feed", "disc", "trims", "flux", "coils", "jets", "eu", "burst", "auto",
            "lattice", "intake", "overdrive", "unbound", "horizon" }) {
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.info.open
            // # §eOPEN §7A Quasar Seed in the controller slot, then Open in Disc control: the hole starts at 64 SM with no spin, and the jets are faint for the first hour while it spins up. Collapse makes it dormant (mass kept); a Black Hole Seed re-opens it. Nothing ever destroys the hole or a block.
            // # zh_CN §e开启 §7将类星体种子放入控制器槽，再在吸积盘控制中点击开启。黑洞初始质量为 64 SM，自旋为 0。自旋在第一小时逐渐提高，喷流较弱。坍缩会使其休眠，质量保留，黑洞种子可重新开启。黑洞和结构方块均不会被摧毁。
            // @formatter:on
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.info.feed
            // # §eFEED §7Helium (or Hydrogen, Raw Star Matter) into the 24 rim Input Hatches; the quasar keeps 60 s of Disc (+ Hold-up with a lattice) in its own Accretion Buffer, refilled every tick. f is the share of the Eddington feed drawn: 0.85 sits Stable unattended, 1.0 rides the limit with trims for about 1.5x the output.
            // # zh_CN §e进料 §7通过 24 个环缘输入仓供应氦、氢或原始恒星物质。吸积缓冲罐保存可供吸积盘使用 60 秒的气体，安装晶格后也会计入质量维持用量。储罐每刻补充。f 为抽取的爱丁顿进料比例。0.85 可自动保持稳定，配合调节使用 1.0 时，输出约为前者的 1.5 倍。
            // #tr gtneverreset.beyond_the_stars.gui.quasar.info.disc
            // # §eE §7The Eddington balance, target 0, on the Eye's zones: Resonant ±10 (Y 1.25), Stable ±40, Strained ±70, Critical ±100, then Breach: a blow-out. The disc re-forms over 5 min at f 0.3 or more; the hole is never lost.
            // # zh_CN §eE §7爱丁顿平衡的目标为 0。区间与和谐之眼相同：共振 ±10（Y 为 1.25）、稳定 ±40、紧张 ±70、临界 ±100，再超出则失稳并吹散吸积盘。f 至少为 0.3 时，吸积盘在 5 分钟内重建，黑洞始终保留。
            // #tr gtneverreset.beyond_the_stars.gui.quasar.info.trims
            // # §eTRIMS §7Plain Input Hatches in the 4 wall-tank sockets: the feed gas (1,000 x M/64 L a unit) raises E by 2, Spatially Enlarged Fluid (100 x M/64 L) lowers it by 2; at most 10 units a second each.
            // # zh_CN §e调节 §7在 4 个墙体储罐接口安装普通输入仓。每份进料气体（1,000 × M/64 L）使 E 增加 2，每份空间扩容流体（100 × M/64 L）使 E 降低 2，两种流体每秒各最多消耗 10 份。
            // #tr gtneverreset.beyond_the_stars.gui.quasar.info.flux
            // # §eFLUX §7Charges b λ / 2.4 a second; at 100 the disc erupts (3x the stream for 3 s). A purge (from 20) dumps it early: the button, or a rising edge on a Burst Control Hatch in Purge mode.
            // # zh_CN §e磁通 §7磁通每秒增加 b λ / 2.4。达到 100 时吸积盘喷发，暴流在 3 秒内增至 3 倍。磁通达到 20 即可提前泄放，通过按钮或向泄放模式的射线暴控制仓发送红石上升沿触发。
            // #tr gtneverreset.beyond_the_stars.gui.quasar.info.coils
            // # §eCOILS §7Disc Field Coils T1-T4 cap the field b and the mass (256 / 1,024 / 2,048 / 4,096 SM). Coil power 2 A UXV x b² from the control box; short power: b = 0, the jets stop.
            // # zh_CN §e线圈 §7T1～T4 吸积盘场线圈限制场强 b 和质量（256 / 1,024 / 2,048 / 4,096 SM）。控制箱供给线圈 2 A UXV × b²。供电不足时 b 降到 0，喷流停止。
            // #tr gtneverreset.beyond_the_stars.gui.quasar.info.jets
            // # §eJETS §7G0 = λ a² b² (M/64)² Bu/t, half on each port. A crown docked on a port turns 1 Bu/t into 10^13 EU/t; a Wormhole Mouth carries it into the Conduit. A port with nothing docked vents.
            // # zh_CN §e双喷流 §7G0 = λ a² b² (M/64)² Bu/t，每个喷口各占一半。热化冠可将 1 Bu/t 转为 10^13 EU/t。虫洞口将暴流传入导管。未对接的喷口会逸散暴流。
            // #tr gtneverreset.beyond_the_stars.gui.quasar.info.burst
            // # §eBURST CONTROL §7A Burst Control Hatch on a cap rim reads redstone: Purge mode purges on a rising edge, Field b mode sets b = 0.5 + (tier - 0.5) x s/15. The standard rig: Directive Hatch (Disc set) bit 3 AND NOT the Eye's Transition bit 4 into it.
            // # zh_CN §e射线暴控制 §7端盖边缘的射线暴控制仓读取红石信号。泄放模式由上升沿触发，场强 b 模式设定 b = 0.5 + (等级 − 0.5) × s/15。标准接法为指令仓吸积盘组第 3 位，与和谐之眼跃迁组第 4 位的反相信号做与运算，再接入控制仓。
            // #tr gtneverreset.beyond_the_stars.gui.quasar.info.auto
            // # §eAUTOMATE §7A Stellar Field Sensor Hatch reads E, flux, λ, a, M, Bu/t and more; a Directive Hatch's Disc set gives the trims and the purge as bits. OpenComputers: bts_quasar. Keep the quasar chunk-loaded: an unloaded chunk freezes it and pauses every machine it feeds.
            // # zh_CN §e自动化 §7恒星场传感仓读取 E、磁通、λ、a、M 和 Bu/t 等数据。指令仓吸积盘组以各信号位输出调节和泄放指令。OpenComputers 组件为 bts_quasar。请保持整个结构的区块加载，否则类星体会冻结，下游机器也会暂停。
            // @formatter:on
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.info.eu
            // # §eEU/t §71 Bu/t = 10^13 EU/t once a crown turns it into power. A well-run 4,096 SM quasar's 9,796 Bu/t is 9.8e16 EU/t, 98 quadrillion (quadrillion = 10^15, quintillion = 10^18). Every Bu/t in this GUI shows its EU/t beside it.
            // # zh_CN §eEU/t §7经热化冠转换后，1 Bu/t = 10^13 EU/t。运行良好的 4,096 SM 类星体输出约 9,796 Bu/t，即 9.8e16 EU/t。界面会在 Bu/t 数据旁显示等效 EU/t。
            // #tr gtneverreset.beyond_the_stars.gui.quasar.info.lattice
            // # §eSUPERMASSIVE LATTICE §7An armillary cage round this quasar, its last upgrade (in place: the same hole). It counts after Saturation (4,096 SM Stable for 1 hour on MagMatter coils). Safe limit / top: L1 Superdense Ergomatter 16,384 / 65,536 SM, L2 65,536 / 262,144, L3 262,144 / 4,194,304, L4 Constrained Eternity 4,194,304 / 67,108,864.
            // # zh_CN §e超大质量晶格 §7建在类星体外围的环架，是保留原黑洞的最终升级。使用磁物质线圈并维持 4,096 SM 稳定运行 1 小时达到饱和后生效。安全上限 / 区间上限：L1 超致密能质 16,384 / 65,536 SM，L2 为 65,536 / 262,144，L3 为 262,144 / 4,194,304，L4 约束永恒为 4,194,304 / 67,108,864。
            // #tr gtneverreset.beyond_the_stars.gui.quasar.info.intake
            // # §eINTAKE §7All the gas drawn in a second, up to 5x the Eddington feed: Disc (f, the only part that moves E), then Hold-up (3x x Eddington; holds the mass over the safe limit; short, the extra leaks back, halving each hour), then Growth (the rest). Power past 4,096 SM grows as the square root of mass: x2 (2.0e17 EU/t) at 16,384 SM, up to x31 (3.0e18 EU/t) at the L4 top.
            // # zh_CN §e进气 §7每秒总进气最高为爱丁顿进料基准的 5 倍。气体依次用于吸积盘（f，只有这部分影响 E）、质量维持（3x 倍爱丁顿基准）、增长（剩余）。质量维持供给不足时，超过安全上限的部分会逐渐回落，每小时减半。超过 4,096 SM 后，功率随质量平方根增长，16,384 SM 时 ×2（2.0e17 EU/t），L4 区间上限时可达 ×31（3.0e18 EU/t）。
            // @formatter:on
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.info.overdrive
            // # §eOVERDRIVE §7L3 or better: output toward x100 (9.8e18 EU/t, about 10 quintillion) for 100,000 x o² L/s each of Excited Stellar Plasma Mixture and Hyperdense Stellar Mixture. Half Overdrive gives about 55% of the full gain at 262,144 SM and about 86% at the L4 top. Running dry fades it over 1 s; nothing breaks.
            // # zh_CN §e超驱 §7需要 L3 或更高级别。激发态恒星等离子体混合物和超致密恒星混合物各消耗 100,000 × o² L/s，可使输出接近 ×100（9.8e18 EU/t）。半量超驱在 262,144 SM 时可获得约 55% 的最大增益，在 L4 区间上限时约为 86%。供给断开时超驱在 1 秒内淡出，不会损坏设备。
            // #tr gtneverreset.beyond_the_stars.gui.quasar.info.unbound
            // # §eUNBOUND §7L4 and Unbind: the setpoint may pass 67,108,864 SM. Each doubling n halves the Overdrive upkeep, for a Primordial Matter anchor of 1,024 x 4^(n²) L/s (4,096 L/s at n 1). A short anchor sheds safely to what the supply pays for; nothing is ever destroyed.
            // # zh_CN §e解限 §7L4 解限后目标质量可超过 67,108,864 SM。每次翻倍 n 会让超驱维持消耗减半，原初物质锚定需要 1,024 × 4^(n²) L/s，n 为 1 时需 4,096 L/s。供给不足时会安全减质至当前供给可维持的水平，不会损坏设备。
            // #tr gtneverreset.beyond_the_stars.gui.quasar.info.horizon
            // # §eAUTOMATE THE LATTICE §7Directive Horizon set: [1] hold-up short [2] buffer under 30 s [4] anchor short [8] Overdrive upkeep short. Burst Control Hatch modes: Hold (the setpoint, safe limit 1 .. top 15; 0 leaves the GUI's), Overdrive (o = s/15), Shed (a rising edge). Sensor channels for every number here. OpenComputers bts_quasar: getBand, getIntake, getHoldUp, getBuffer, getOverdrive, getAnchor, getHorizon, setMassSetpoint, setOverdrive, setUnbound, shed.
            // # zh_CN §e晶格自动化 §7指令仓视界组：[1] 质量维持供给不足 [2] 缓冲低于 30 秒 [4] 锚定不足 [8] 超驱维持供给不足。射线暴控制仓模式有维持（目标质量，1 为安全上限，15 为区间上限，0 保留 GUI 设置）、超驱（o = s/15）和减质（上升沿触发）。各数据均可通过传感仓读取。OpenComputers 的 bts_quasar 接口包括 getBand、getIntake、getHoldUp、getBuffer、getOverdrive、getAnchor、getHorizon、setMassSetpoint、setOverdrive、setUnbound、shed。
            // @formatter:on
            rows.para(BTSText.lang(K + "info." + k), BTSGuiKit.VALUE);
        }
    }

    /** The power switch does not stop the hole (Collapse does): the kit's disabled icon, with this tooltip. */
    @Override
    protected boolean isPowerSwitchDisabled() {
        return true;
    }

    @Override
    protected String powerSwitchDisabledKey() {
        // #tr gtneverreset.beyond_the_stars.gui.quasar.switch
        // # The power switch does not stop the hole: Collapse (Disc control) makes it dormant
        // # zh_CN 电源开关无法关闭黑洞。在吸积盘控制中选择坍缩可使黑洞进入休眠
        return K + "switch";
    }

    @Override
    protected void renderTooltip(RichTooltip t) {
        // #tr gtneverreset.beyond_the_stars.gui.quasar.render.tip1
        // # Hole, disc and jet render on / off (this machine)
        // # zh_CN 切换本机黑洞、吸积盘和喷流的渲染
        t.addLine(tr(K + "render.tip1"));
        // #tr gtneverreset.beyond_the_stars.gui.quasar.render.tip2
        // # The config can turn it off everywhere.
        // # zh_CN 配置文件可统一关闭渲染。
        t.addLine(EnumChatFormatting.GRAY + tr(K + "render.tip2"));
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

    private static double clampFeed(double v) {
        return Math.max(QuasarParams.F_MIN, Math.min(QuasarParams.F_MAX, v));
    }

    private static TextFieldWidget feedField(DoubleSyncValue feed) {
        return new TextFieldWidget().numbersDouble(MTEQuasarEngineGui::clampFeed)
            .value(new DoubleValue.Dynamic(feed::getDoubleValue, v -> {
                final double c = clampFeed(v);
                if (c != feed.getDoubleValue()) feed.setDoubleValue(c);
            }))
            .setTextAlignment(Alignment.Center)
            .tooltip(
                // #tr gtneverreset.beyond_the_stars.gui.quasar.feed.field.tip1
                // # Feed setpoint f: the share of the Eddington feed the injectors draw
                // # zh_CN 进料设定值 f 决定注入器抽取爱丁顿进料基准的比例
                t -> t.addLine(tr(K + "feed.field.tip1"))
                    // #tr gtneverreset.beyond_the_stars.gui.quasar.feed.field.tip2
                    // # 0 to 1.5. 0.85 holds the disc Stable on its own;
                    // # zh_CN 范围 0～1.5。f 为 0.85 时，吸积盘可自行维持稳定区间
                    .addLine(EnumChatFormatting.GRAY + tr(K + "feed.field.tip2"))
                    // #tr gtneverreset.beyond_the_stars.gui.quasar.feed.field.tip3
                    // # 1.0 rides the Eddington limit (needs trims); above it E runs away.
                    // # zh_CN f 为 1.0 时运行在爱丁顿极限，需要调节。再高会使 E 快速上升。
                    .addLine(EnumChatFormatting.GRAY + tr(K + "feed.field.tip3")))
            .tooltipShowUpTimer(TOOLTIP_DELAY);
    }

    /** Left: the Feed f stepper (§5.4): − field + ; right-click steps 0.25. */
    @Override
    protected Flow createLeftPanelGapRow(ModularPanel parent, PanelSyncManager syncManager) {
        final DoubleSyncValue feed = syncManager.findSyncHandler("qFeed", DoubleSyncValue.class);
        return super.createLeftPanelGapRow(parent, syncManager).childPadding(1)
            .crossAxisAlignment(Alignment.CrossAxis.CENTER)
            .child(
                // #tr gtneverreset.beyond_the_stars.gui.quasar.feedf
                // # Feed f
                // # zh_CN 进料 f
                IKey.lang(K + "feedf")
                    .color(BTSGuiKit.PANEL_TEXT)
                    .asWidget()
                    .marginRight(2)
                    .heightRel(1f))
            .child(stepButton(feed, -0.05))
            .child(
                feedField(feed).width(32)
                    .height(14))
            .child(stepButton(feed, 0.05));
    }

    private static IWidget stepButton(DoubleSyncValue feed, double step) {
        return new ButtonWidget<>().size(9, 14)
            .overlay(IKey.str(step < 0 ? "-" : "+"))
            .onMousePressed(button -> {
                final double d = button == 1 ? step * 5 : step;
                final double next = clampFeed(Math.round((feed.getDoubleValue() + d) * 100) / 100.0);
                if (next != feed.getDoubleValue()) feed.setDoubleValue(next);
                return true;
            })
            // #tr gtneverreset.beyond_the_stars.gui.quasar.feed.minus
            // # Lower f by 0.05 (right-click: 0.25)
            // # zh_CN 降低 f 0.05（右击降低 0.25）
            // #tr gtneverreset.beyond_the_stars.gui.quasar.feed.plus
            // # Raise f by 0.05 (right-click: 0.25)
            // # zh_CN 提高 f 0.05（右击提高 0.25）
            .tooltip(t -> t.addLine(tr(step < 0 ? K + "feed.minus" : K + "feed.plus")))
            .tooltipShowUpTimer(TOOLTIP_DELAY);
    }

    /** Right, on screen left to right: [Disc control] [Jets &amp; links] [i] (the row is reversed). */
    @Override
    protected void addRightButtons(Flow row, ModularPanel parent, PanelSyncManager syncManager) {
        final IPanelHandler[] panels = new IPanelHandler[3];
        panels[0] = syncManager.syncedPanel("qDiscPanel", true, (sub, handler) -> buildDiscPanel(syncManager, parent));
        panels[1] = syncManager.syncedPanel("qJetsPanel", true, (sub, handler) -> buildJetsPanel(syncManager, parent));
        panels[2] = syncManager
            .syncedPanel("qHorizonPanel", true, (sub, handler) -> buildHorizonPanel(syncManager, parent));
        // #tr gtneverreset.beyond_the_stars.gui.quasar.button.jets
        // # Jets & links: each port's dock, the machines fed, counters, milestones
        // # zh_CN 喷流与链接：各喷口的对接装置、下游机器、计数与里程碑
        row.child(panelButton(panels, 1, GTGuiTextures.TT_OVERLAY_BUTTON_STATISTICS, K + "button.jets"))
            // #tr gtneverreset.beyond_the_stars.gui.quasar.button.disc
            // # Disc control: gas, feed, field b, purge, Open, Collapse
            // # zh_CN 吸积盘控制：气体、进料、场强 b、泄放、开启和坍缩
            .child(panelButton(panels, 0, GTGuiTextures.OVERLAY_BUTTON_EDIT_PARAMETERS_ENABLED, K + "button.disc"))
            // #tr gtneverreset.beyond_the_stars.gui.quasar.button.horizon
            // # Supermassive Lattice: mass setpoint, Overdrive, Shed, Unbind
            // # zh_CN 超大质量晶格：目标质量、超驱、减质和解限
            .child(panelButton(panels, 2, GTGuiTextures.OVERLAY_BUTTON_MACHINEMODE_SINGULARITY, K + "button.horizon"));
    }

    /** Toggles side panel {@code which}; opening it closes the other (they share one spot). */
    private static IWidget panelButton(IPanelHandler[] panels, int which, IDrawable icon, String tooltipKey) {
        return new ButtonWidget<>().size(18, 18)
            .marginLeft(2)
            .overlay(icon)
            .onMousePressed(button -> {
                final IPanelHandler panel = panels[which];
                if (panel.isPanelOpen()) {
                    panel.closePanel();
                } else {
                    for (int i = 0; i < panels.length; i++) {
                        if (i != which && panels[i].isPanelOpen()) panels[i].closePanel();
                    }
                    panel.openPanel();
                }
                return true;
            })
            .tooltip(t -> t.addLine(IKey.lang(tooltipKey)))
            .tooltipShowUpTimer(TOOLTIP_DELAY);
    }

    /** One line of panel text at scale 1.0 that scrolls on hover instead of wrapping. */
    private static ScrollingTextWidget panelLine(Supplier<String> text, int width) {
        return new ScrollingTextWidget(IKey.dynamic(text::get)).width(width)
            .height(9)
            .color(BTSGuiKit.PANEL_TEXT)
            .shadow(false);
    }

    /** Wrapped panel text at scale 1.0, {@code lines} lines high. */
    private static TextWidget<?> panelPara(Supplier<String> text, int width, int lines) {
        return IKey.dynamic(text::get)
            .color(BTSGuiKit.PANEL_TEXT)
            .asWidget()
            .textAlign(Alignment.TopLeft)
            .size(width, 9 * lines);
    }

    private static IWidget title(String key, int width) {
        return IKey.lang(key)
            .color(BTSGuiKit.PANEL_TEXT)
            .asWidget()
            .style(EnumChatFormatting.BOLD)
            .width(width)
            .textAlign(Alignment.Center);
    }

    private static IWidget heading(String key) {
        return IKey.lang(key)
            .color(BTSGuiKit.PANEL_TEXT)
            .asWidget()
            .style(EnumChatFormatting.BOLD);
    }

    /** "label ......... value" across the panel, both at 1.0. */
    private static IWidget keyValue(Supplier<String> label, Supplier<String> value, int width) {
        return Flow.row()
            .width(width)
            .height(9)
            .mainAxisAlignment(Alignment.MainAxis.SPACE_BETWEEN)
            .child(
                IKey.dynamic(label::get)
                    .color(BTSGuiKit.PANEL_TEXT)
                    .asWidget())
            .child(
                IKey.dynamic(value::get)
                    .color(BTSGuiKit.PANEL_TEXT)
                    .asWidget());
    }

    /** GT's theme gives a slider no track (dev client round 1, the Kerr panel): a sunken one. */
    private static final IDrawable SLIDER_TRACK = (context, x, y, width, height, theme) -> {
        GuiDraw.drawRect(x, y, width, height, 0xFF373737);
        GuiDraw.drawRect(x + 1, y + 1, width - 2, height - 2, 0xFF8B8B8B);
    };

    private ModularPanel buildDiscPanel(PanelSyncManager main, ModularPanel parent) {
        final BooleanSyncValue formed = main.findSyncHandler("qFormed", BooleanSyncValue.class);
        final IntSyncValue hole = main.findSyncHandler("qHole", IntSyncValue.class);
        final IntSyncValue coil = main.findSyncHandler("qCoil", IntSyncValue.class);
        final DoubleSyncValue feed = main.findSyncHandler("qFeed", DoubleSyncValue.class);
        final IntSyncValue gas = main.findSyncHandler("qGas", IntSyncValue.class);
        final DoubleSyncValue b = main.findSyncHandler("qB", DoubleSyncValue.class);
        final BooleanSyncValue bHatch = main.findSyncHandler("qBHatch", BooleanSyncValue.class);
        final DoubleSyncValue purgeAt = main.findSyncHandler("qPurgeAt", DoubleSyncValue.class);
        final DoubleSyncValue phi = main.findSyncHandler("qPhi", DoubleSyncValue.class);
        final StringSyncValue slot = main.findSyncHandler("qSlot", StringSyncValue.class);
        final int w = DISC_PANEL_W - 8;
        final int third = (w - 6) / 3;

        final long[] armedAt = { 0L };
        final BooleanSupplier running = () -> hole.getIntValue() == QuasarState.Hole.OPEN.ordinal()
            || hole.getIntValue() == QuasarState.Hole.REFORM.ordinal();
        final BooleanSupplier armed = () -> running.getAsBoolean()
            && System.currentTimeMillis() - armedAt[0] < COLLAPSE_ARM_MS;
        final BooleanSupplier canOpen = () -> formed.getBoolValue() && !running.getAsBoolean();
        final BooleanSupplier canPurge = () -> running.getAsBoolean() && phi.getDoubleValue() >= QuasarParams.PURGE_MIN;

        final Flow column = Flow.column()
            .full()
            .padding(4)
            .childPadding(3)
            .crossAxisAlignment(Alignment.CrossAxis.START)
            // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.disc.title
            // # Disc control
            // # zh_CN 吸积盘控制
            .child(title(K + "panel.disc.title", w))
            .child(
                Flow.row()
                    .width(w)
                    .height(14)
                    .childPadding(3)
                    .crossAxisAlignment(Alignment.CrossAxis.CENTER)
                    .child(
                        new ButtonWidget<>().size(14, 14)
                            .overlay(GTGuiTextures.OVERLAY_BUTTON_CYCLIC)
                            .onMousePressed(btn -> {
                                gas.setIntValue(Math.floorMod(gas.getIntValue() + 1, QuasarGas.values().length));
                                return true;
                            })
                            .tooltip(
                                // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.gas.tip1
                                // # Feed gas (the injectors draw only this one):
                                // # zh_CN 注入器只会抽取当前选定的进料气体：
                                t -> t.addLine(tr(K + "panel.gas.tip1"))
                                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.gas.tip2
                                    // # Hydrogen (κ 0.4), Helium (0.2, twice the feed),
                                    // # zh_CN 氢（κ = 0.4）、氦（κ = 0.2，进料翻倍），
                                    .addLine(EnumChatFormatting.GRAY + tr(K + "panel.gas.tip2"))
                                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.gas.tip3
                                    // # Raw Star Matter (0.1, the hole grows 2x faster).
                                    // # zh_CN 或原始恒星物质（κ = 0.1，黑洞增长速度翻倍）。
                                    .addLine(EnumChatFormatting.GRAY + tr(K + "panel.gas.tip3"))
                                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.gas.tip4
                                    // # The same gas is the +E trim.
                                    // # zh_CN 升高 E 的调节流体也使用同种气体。
                                    .addLine(EnumChatFormatting.GRAY + tr(K + "panel.gas.tip4"))))
                    .child(
                        panelLine(
                            () -> tr(
                                // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.gas
                                // # Gas: %s
                                // # zh_CN 气体：%s
                                K + "panel.gas",
                                gasName(
                                    QuasarGas.values()[Math.floorMod(gas.getIntValue(), QuasarGas.values().length)])),
                            w - 17)))
            .child(keyValue(() -> tr(K + "feedf"), () -> String.format(Locale.ROOT, "%.2f", feed.getDoubleValue()), w))
            .child(
                new SliderWidget().bounds(QuasarParams.F_MIN, QuasarParams.F_MAX)
                    .value(new DoubleValue.Dynamic(feed::getDoubleValue, v -> {
                        final double c = Math.round(v * 100) / 100.0;
                        if (c != feed.getDoubleValue()) feed.setDoubleValue(c);
                    }))
                    .background(SLIDER_TRACK)
                    .size(w, 10))
            .child(
                keyValue(
                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.b
                    // # Field b
                    // # zh_CN 场强 b
                    () -> tr(K + "panel.b"),
                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.b.hatch
                    // # Burst Control Hatch
                    // # zh_CN 射线暴控制仓
                    () -> bHatch.getBoolValue() ? tr(K + "panel.b.hatch")
                        : tr(
                            // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.b.v
                            // # %s (cap %s)
                            // # zh_CN %s（上限 %s）
                            K + "panel.b.v",
                            String.format(Locale.ROOT, "%.2f", b.getDoubleValue()),
                            coil.getIntValue()),
                    w))
            .child(
                new SliderWidget().bounds(QuasarParams.B_MIN, 4)
                    .value(new DoubleValue.Dynamic(b::getDoubleValue, v -> {
                        final double c = Math.round(v * 20) / 20.0;
                        if (c != b.getDoubleValue()) b.setDoubleValue(c);
                    }))
                    .background(SLIDER_TRACK)
                    .size(w, 10)
                    .tooltip(
                        // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.b.tip1
                        // # The coil field b: 0.5 up to the coil tier
                        // # zh_CN 线圈场强 b 介于 0.5 和线圈等级之间
                        t -> t.addLine(tr(K + "panel.b.tip1"))
                        // @formatter:off
                            // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.b.tip2
                            // # The stream grows with b², the coil power is 2 A UXV x b²; flux charges b λ / 2.4 a second.
                            // # zh_CN 暴流随 b² 增长，线圈功耗为 2 A UXV × b²，磁通每秒增加 b λ / 2.4。
                            // @formatter:on
                            .addLine(EnumChatFormatting.GRAY + tr(K + "panel.b.tip2")))
                    .tooltipShowUpTimer(TOOLTIP_DELAY))
            .child(
                keyValue(
                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.purge
                    // # Purge setpoint
                    // # zh_CN 泄放阈值
                    () -> tr(K + "panel.purge"),
                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.purge.off
                    // # off
                    // # zh_CN 关闭
                    () -> purgeAt.getDoubleValue() <= 0 ? tr(K + "panel.purge.off")
                        // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.purge.v
                        // # flux %s
                        // # zh_CN 磁通 %s
                        : tr(K + "panel.purge.v", Math.round(purgeAt.getDoubleValue())),
                    w))
            .child(
                new SliderWidget().bounds(0, 100)
                    .value(new DoubleValue.Dynamic(purgeAt::getDoubleValue, v -> {
                        final double c = Math.round(v);
                        if (c != purgeAt.getDoubleValue()) purgeAt.setDoubleValue(c);
                    }))
                    .background(SLIDER_TRACK)
                    .size(w, 10)
                    .tooltip(
                        // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.purge.tip1
                        // # Directive Disc bit 3 turns on at this flux (0: never).
                        // # zh_CN 达到此磁通时，指令仓吸积盘组第 3 位开启（0 表示从不触发）。
                        t -> t.addLine(tr(K + "panel.purge.tip1"))
                            // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.purge.tip2
                            // # Wire it to a Burst Control Hatch (Purge mode) to purge there.
                            // # zh_CN 可将该信号接到处于泄放模式的射线暴控制仓。
                            .addLine(EnumChatFormatting.GRAY + tr(K + "panel.purge.tip2")))
                    .tooltipShowUpTimer(TOOLTIP_DELAY))
            .child(
                Flow.row()
                    .width(w)
                    .height(16)
                    .mainAxisAlignment(Alignment.MainAxis.SPACE_BETWEEN)
                    .child(
                        new ButtonWidget<>().size(third, 16)
                            .overlay(
                                IKey.dynamic(
                                    () -> (canOpen.getAsBoolean() ? EnumChatFormatting.WHITE
                                        // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.open
                                        // # Open
                                        // # zh_CN 开启
                                        : EnumChatFormatting.DARK_GRAY) + tr(K + "panel.open")))
                            .onMousePressed(btn -> {
                                if (canOpen.getAsBoolean()) main.callSyncedAction("qOpen", packet -> {});
                                return true;
                            })
                            .tooltip(
                                // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.open.tip1
                                // # Opens the hole from the controller slot:
                                // # zh_CN 使用控制器槽中的种子开启黑洞：
                                t -> t.addLine(tr(K + "panel.open.tip1"))
                                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.open.tip2
                                    // # a Quasar Seed (first time: 64 SM, spin 0),
                                    // # zh_CN 类星体种子可首次开启，初始质量 64 SM，自旋为 0。
                                    .addLine(EnumChatFormatting.GRAY + tr(K + "panel.open.tip2"))
                                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.open.tip3
                                    // # or a Black Hole Seed (a dormant hole).
                                    // # zh_CN 黑洞种子可重新开启休眠黑洞。
                                    .addLine(EnumChatFormatting.GRAY + tr(K + "panel.open.tip3")))
                            .tooltipShowUpTimer(TOOLTIP_DELAY))
                    .child(
                        new ButtonWidget<>().size(third, 16)
                            .overlay(IKey.dynamic(() -> (canPurge.getAsBoolean() ? EnumChatFormatting.WHITE
                            // @formatter:off
                                        // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.purgenow
                                        // # Purge
                                        // # zh_CN 泄放
                                        // @formatter:on
                                : EnumChatFormatting.DARK_GRAY) + tr(K + "panel.purgenow")))
                            .onMousePressed(btn -> {
                                if (canPurge.getAsBoolean()) main.callSyncedAction("qPurge", packet -> {});
                                return true;
                            })
                            .tooltip(
                            // @formatter:off
                                // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.purgenow.tip1
                                // # Dumps the flux now (from 20): a smaller burst spike, E -30 x flux/100.
                                // # zh_CN 立即释放磁通，至少需要 20。触发较小的暴流峰值，E 降低 30 × 磁通 / 100。
                                // @formatter:on
                                t -> t.addLine(tr(K + "panel.purgenow.tip1"))
                                // @formatter:off
                                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.purgenow.tip2
                                    // # Purging small and often: a smoother, lower stream.
                                    // # zh_CN 以较低阈值频繁泄放，暴流更平稳，平均输出也更低。
                                    // @formatter:on
                                    .addLine(EnumChatFormatting.GRAY + tr(K + "panel.purgenow.tip2")))
                            .tooltipShowUpTimer(TOOLTIP_DELAY))
                    .child(
                        new ButtonWidget<>().size(third, 16)
                            .overlay(IKey.dynamic(() -> {
                                // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.confirm
                                // # Confirm
                                // # zh_CN 确认
                                if (armed.getAsBoolean()) return EnumChatFormatting.RED + tr(K + "panel.confirm");
                                return (running.getAsBoolean() ? EnumChatFormatting.WHITE
                                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.collapse
                                    // # Collapse
                                    // # zh_CN 坍缩
                                    : EnumChatFormatting.DARK_GRAY) + tr(K + "panel.collapse");
                            }))
                            .onMousePressed(btn -> {
                                if (!running.getAsBoolean()) {
                                    armedAt[0] = 0L;
                                } else if (!armed.getAsBoolean()) {
                                    armedAt[0] = System.currentTimeMillis();
                                } else {
                                    armedAt[0] = 0L;
                                    main.callSyncedAction("qCollapse", packet -> {});
                                }
                                return true;
                            })
                            .tooltip(
                                // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.collapse.tip1
                                // # Makes the hole dormant: the mass and spin are kept,
                                // # zh_CN 让黑洞休眠，并保留质量和自旋。
                                t -> t.addLine(tr(K + "panel.collapse.tip1"))
                                // @formatter:off
                                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.collapse.tip2
                                    // # the jets stop. Re-open with a Black Hole Seed.
                                    // # zh_CN 喷流停止。使用黑洞种子即可重新开启。
                                    // @formatter:on
                                    .addLine(EnumChatFormatting.GRAY + tr(K + "panel.collapse.tip2"))
                                    // @formatter:off
                                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.collapse.tip3
                                    // # Click twice.
                                    // # zh_CN 点击两次确认。
                                    // @formatter:on
                                    .addLine(EnumChatFormatting.GRAY + tr(K + "panel.collapse.tip3")))
                            .tooltipShowUpTimer(TOOLTIP_DELAY)))
            .child(panelPara(() -> {
                // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.hint.armed
                // # Click Collapse again: the jets stop.
                // # zh_CN 再次点击坍缩将停止喷流。
                if (armed.getAsBoolean()) return EnumChatFormatting.DARK_RED + tr(K + "panel.hint.armed");
                final String s = slot.getStringValue();
                if (!s.isEmpty()) return BTSText.resolve(s);
                // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.hint.purge
                // # Purge needs flux 20 or more.
                // # zh_CN 磁通至少为 20 时才能泄放。
                return EnumChatFormatting.DARK_GRAY + tr(K + "panel.hint.purge");
            }, w, 2))
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.hint.trims
            // # Hold E near 0: trims in the tank hatches (+ gas, - Space), or f. Riding f 1.0 with trims gives about 1.5x the output of f 0.85.
            // # zh_CN 用储罐输入仓的调节流体（气体升高，空间降低）或调整 f，使 E 保持在 0 附近。配合调节使 f 维持 1.0 时，输出约为 f 0.85 的 1.5 倍。
            // @formatter:on
            .child(panelPara(() -> EnumChatFormatting.DARK_GRAY + tr(K + "panel.hint.trims"), w, 4));

        return new ModularPanel("qDiscPanel").relative(parent)
            .leftRel(1)
            .topRel(0)
            .size(DISC_PANEL_W, DISC_PANEL_H)
            .child(column);
    }

    /** The setpoint slider's position (0-1, log) for a mass, between 4,096 SM and {@code top}. */
    private static double massToPos(double mass, double top) {
        final double lo = QuasarParams.M_REF;
        if (top <= lo || mass <= lo) return 0;
        return Math.min(1, Math.log(mass / lo) / Math.log(top / lo));
    }

    /**
     * The mass at a slider position, snapped to 3 significant figures in between, but exactly 4,096 SM and exactly
     * {@code top} at the ends (and wherever the rounding would land on an end's rounded value): 4,096 SM is the
     * setpoint a lattice comes down at, and an L1 top of 65,536 SM is the Supermassive Link's mass (B-165).
     */
    static double posToMass(double pos, double top) {
        final double lo = QuasarParams.M_REF;
        final double hi = Math.max(lo, top);
        if (pos <= 0) return lo;
        if (pos >= 1) return hi;
        final double v = BTSFormat.sig3(lo * Math.pow(hi / lo, pos));
        if (v <= BTSFormat.sig3(lo)) return lo;
        if (v >= BTSFormat.sig3(hi)) return hi;
        return v;
    }

    private ModularPanel buildHorizonPanel(PanelSyncManager main, ModularPanel parent) {
        final IntSyncValue lattice = main.findSyncHandler("qLattice", IntSyncValue.class);
        final DoubleSyncValue setpoint = main.findSyncHandler("qSetpoint", DoubleSyncValue.class);
        final DoubleSyncValue setpointInForce = main.findSyncHandler("qSetpointInForce", DoubleSyncValue.class);
        final DoubleSyncValue slideTop = main.findSyncHandler("qSlideTop", DoubleSyncValue.class);
        final DoubleSyncValue od = main.findSyncHandler("qOverdrive", DoubleSyncValue.class);
        final BooleanSyncValue unboundV = main.findSyncHandler("qUnbound", BooleanSyncValue.class);
        final BooleanSyncValue canUnbind = main.findSyncHandler("qCanUnbind", BooleanSyncValue.class);
        final BooleanSyncValue holdHatch = main.findSyncHandler("qHoldHatch", BooleanSyncValue.class);
        final BooleanSyncValue odHatch = main.findSyncHandler("qOdHatch", BooleanSyncValue.class);
        final StringSyncValue latLine = main.findSyncHandler("qLatticeLine", StringSyncValue.class);
        final StringSyncValue odLine = main.findSyncHandler("qOdLine", StringSyncValue.class);
        final StringSyncValue note = main.findSyncHandler("qPanelNote", StringSyncValue.class);
        final int w = HORIZON_PANEL_W - 8;
        final int half = (w - 4) / 2;
        final long[] armedAt = { 0L };
        final BooleanSupplier hasLattice = () -> lattice.getIntValue() > 0;
        final BooleanSupplier odOk = () -> lattice.getIntValue() >= QuasarParams.LATTICE_OVERDRIVE;
        final BooleanSupplier armed = () -> System.currentTimeMillis() - armedAt[0] < COLLAPSE_ARM_MS;
        // QA-B10: Shed and Bind lose mass, so they take two clicks too
        final long[] shedArmedAt = { 0L };
        final BooleanSupplier shedArmed = () -> System.currentTimeMillis() - shedArmedAt[0] < COLLAPSE_ARM_MS;

        final Flow column = Flow.column()
            .full()
            .padding(4)
            .childPadding(3)
            .crossAxisAlignment(Alignment.CrossAxis.START)
            // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.horizon.title
            // # Supermassive Lattice
            // # zh_CN 超大质量晶格
            .child(title(K + "panel.horizon.title", w))
            .child(panelPara(() -> BTSText.resolve(latLine.getStringValue()), w, 2))
            // the mass setpoint: a log slider (4,096 SM .. the top) and a number field
            .child(
                keyValue(
                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.setpoint
                    // # Mass setpoint
                    // # zh_CN 目标质量
                    () -> tr(K + "panel.setpoint"),
                    // QA-B04: the setpoint in force, and who sets it
                    () -> holdHatch.getBoolValue()
                        // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.hatch
                        // # Burst Control Hatch
                        // # zh_CN 射线暴控制仓
                        ? MTEQuasarEngine.fmt(setpointInForce.getDoubleValue()) + " SM (" + tr(K + "panel.hatch") + ")"
                        : MTEQuasarEngine.fmt(setpoint.getDoubleValue()) + " SM",
                    w))
            .child(
                new SliderWidget().bounds(0, 1)
                    .value(
                        new DoubleValue.Dynamic(
                            () -> massToPos(setpoint.getDoubleValue(), slideTop.getDoubleValue()),
                            v -> {
                                if (!hasLattice.getAsBoolean()) return;
                                final double m = posToMass(v, slideTop.getDoubleValue());
                                if (Math.abs(m - setpoint.getDoubleValue()) > 0.5) setpoint.setDoubleValue(m);
                            }))
                    .background(SLIDER_TRACK)
                    .size(w, 10)
                    .tooltip(
                        // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.setpoint.tip1
                        // # Growth stops at the mass setpoint (log scale from 4,096 SM to the top)
                        // # zh_CN 达到目标质量后停止增长。滑块采用从 4,096 SM 到区间上限的对数刻度
                        t -> t.addLine(tr(K + "panel.setpoint.tip1"))
                        // @formatter:off
                            // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.setpoint.tip2
                            // # Default: the safe limit. Set it under the mass to shed (2% a second, no power meanwhile).
                            // # zh_CN 默认设为安全上限。设在当前质量以下可启动减质，每秒减去 2%，期间不产电。
                            // @formatter:on
                            .addLine(EnumChatFormatting.GRAY + tr(K + "panel.setpoint.tip2"))
                            // @formatter:off
                            // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.setpoint.tip3
                            // # On an Unbound L4 the slider reaches four doublings past 67,108,864 SM; the field takes any mass.
                            // # zh_CN L4 解限后，滑块可在 67,108,864 SM 之上再翻倍四次，场可承受任意质量。
                            // @formatter:on
                            .addLine(EnumChatFormatting.GRAY + tr(K + "panel.setpoint.tip3")))
                    .tooltipShowUpTimer(TOOLTIP_DELAY))
            .child(
                Flow.row()
                    .width(w)
                    .height(14)
                    .childPadding(3)
                    .crossAxisAlignment(Alignment.CrossAxis.CENTER)
                    .child(
                        // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.setpoint.exact
                        // # SM
                        // # zh_CN SM
                        IKey.lang(K + "panel.setpoint.exact")
                            .color(BTSGuiKit.PANEL_TEXT)
                            .asWidget()
                            .heightRel(1f))
                    .child(
                        new TextFieldWidget().numbersLong(0, (long) QuasarParams.UNBOUND_MAX)
                            // whole SM, never "1.34E8" (a long value): the server clamps it to 4,096 .. the top
                            .value(new LongValue.Dynamic(() -> Math.round(setpoint.getDoubleValue()), v -> {
                                if (hasLattice.getAsBoolean() && v != Math.round(setpoint.getDoubleValue())) {
                                    setpoint.setDoubleValue(v);
                                }
                            }))
                            .setTextAlignment(Alignment.Center)
                            .size(w - 60, 14)
                            .tooltip(
                            // @formatter:off
                                // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.setpoint.field1
                                // # The mass setpoint, SM (0: the safe limit)
                                // # zh_CN 目标质量，单位 SM（0 代表安全上限）
                                // @formatter:on
                                t -> t.addLine(tr(K + "panel.setpoint.field1"))
                                // @formatter:off
                                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.setpoint.field2
                                    // # Kept between 4,096 SM and the structure's top
                                    // # zh_CN 限定在 4,096 SM 与结构上限之间
                                    // @formatter:on
                                    .addLine(EnumChatFormatting.GRAY + tr(K + "panel.setpoint.field2")))
                            .tooltipShowUpTimer(TOOLTIP_DELAY)))
            // Overdrive: 0-100 % in 5 % steps, and its upkeep
            .child(
                keyValue(
                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.overdrive
                    // # Overdrive
                    // # zh_CN 超驱
                    () -> tr(K + "panel.overdrive"),
                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.od.l3
                    // # needs L3
                    // # zh_CN 需要 L3
                    () -> !odOk.getAsBoolean() ? tr(K + "panel.od.l3")
                        : odHatch.getBoolValue() ? tr(K + "panel.hatch") : Math.round(100 * od.getDoubleValue()) + " %",
                    w))
            .child(
                new SliderWidget().bounds(0, 1)
                    .value(new DoubleValue.Dynamic(od::getDoubleValue, v -> {
                        final double c = Math.round(v / QuasarParams.OVERDRIVE_STEP) * QuasarParams.OVERDRIVE_STEP;
                        if (Math.abs(c - od.getDoubleValue()) > 1e-6) od.setDoubleValue(c);
                    }))
                    .background(SLIDER_TRACK)
                    .size(w, 10)
                    .tooltip(
                        // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.od.tip1
                        // # Overdrive o, 0-100% in 5% steps (an L3 lattice or better)
                        // # zh_CN 超驱 o 的范围为 0～100%，步长 5%，需要 L3 或更高等级的晶格
                        t -> t.addLine(tr(K + "panel.od.tip1"))
                        // @formatter:off
                            // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.od.tip2
                            // # Burns 100,000 x o² L/s each of Excited Stellar Plasma Mixture and Hyperdense Stellar Mixture (halved per Unbound doubling).
                            // # zh_CN 激发态恒星等离子体混合物和超致密恒星混合物各消耗 100,000 × o² L/s。解限后每翻倍一次，消耗减半。
                            // @formatter:on
                            .addLine(EnumChatFormatting.GRAY + tr(K + "panel.od.tip2"))
                            // @formatter:off
                            // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.od.tip3
                            // # Output toward x100 (9.8e18 EU/t): half Overdrive gives about 90% of the gain.
                            // # zh_CN 输出可接近 ×100（9.8e18 EU/t）。半量超驱可取得约 90% 的增益。
                            // @formatter:on
                            .addLine(EnumChatFormatting.GRAY + tr(K + "panel.od.tip3")))
                    .tooltipShowUpTimer(TOOLTIP_DELAY))
            .child(panelPara(() -> BTSText.resolve(odLine.getStringValue()), w, 3))
            // Shed to the safe limit; Unbind / Bind (two clicks to Unbind)
            .child(
                Flow.row()
                    .width(w)
                    .height(16)
                    .mainAxisAlignment(Alignment.MainAxis.SPACE_BETWEEN)
                    .child(
                        new ButtonWidget<>().size(half, 16)
                            .overlay(
                                IKey.dynamic(
                                    () -> shedArmed.getAsBoolean() ? EnumChatFormatting.RED + tr(K + "panel.confirm")
                                        : (hasLattice.getAsBoolean() ? EnumChatFormatting.WHITE
                                        // @formatter:off
                                            // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.shed
                                            // # Shed
                                            // # zh_CN 减质
                                            // @formatter:on
                                            : EnumChatFormatting.DARK_GRAY) + tr(K + "panel.shed")))
                            .onMousePressed(btn -> {
                                if (!hasLattice.getAsBoolean()) {
                                    shedArmedAt[0] = 0L;
                                } else if (!shedArmed.getAsBoolean()) {
                                    shedArmedAt[0] = System.currentTimeMillis();
                                } else {
                                    shedArmedAt[0] = 0L;
                                    main.callSyncedAction("qShed", packet -> {});
                                }
                                return true;
                            })
                            .tooltip(
                            // @formatter:off
                                // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.shed.tip1
                                // # Sets the mass setpoint to the safe limit: the hole sheds there at 2% a second
                                // # zh_CN 将目标设为安全上限，黑洞以每秒 2% 的速率减质至该上限
                                // @formatter:on
                                t -> t.addLine(tr(K + "panel.shed.tip1"))
                                // @formatter:off
                                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.shed.tip2
                                    // # Always safe: the crowns make nothing while it sheds; only mass is lost. Click twice.
                                    // # zh_CN 只会损失质量。减质期间热化冠不产电。点击两次确认。
                                    // @formatter:on
                                    .addLine(EnumChatFormatting.GRAY + tr(K + "panel.shed.tip2")))
                            .tooltipShowUpTimer(TOOLTIP_DELAY))
                    .child(
                        new ButtonWidget<>().size(half, 16)
                            .overlay(IKey.dynamic(() -> {
                                if (armed.getAsBoolean()) return EnumChatFormatting.RED + tr(K + "panel.confirm");
                                // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.bind
                                // # Bind
                                // # zh_CN 恢复限制
                                if (unboundV.getBoolValue()) return EnumChatFormatting.WHITE + tr(K + "panel.bind");
                                return (canUnbind.getBoolValue() ? EnumChatFormatting.WHITE
                                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.unbind
                                    // # Unbind
                                    // # zh_CN 解除限制
                                    : EnumChatFormatting.DARK_GRAY) + tr(K + "panel.unbind");
                            }))
                            .onMousePressed(btn -> {
                                if (unboundV.getBoolValue()) {
                                    if (!armed.getAsBoolean()) armedAt[0] = System.currentTimeMillis();
                                    else {
                                        armedAt[0] = 0L;
                                        main.callSyncedAction("qBind", packet -> {});
                                    }
                                } else if (!canUnbind.getBoolValue()) {
                                    armedAt[0] = 0L;
                                } else if (!armed.getAsBoolean()) {
                                    armedAt[0] = System.currentTimeMillis();
                                } else {
                                    armedAt[0] = 0L;
                                    main.callSyncedAction("qUnbind", packet -> {});
                                }
                                return true;
                            })
                            .tooltip(
                            // @formatter:off
                                // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.unbind.tip1
                                // # Unbind (an L4 lattice): the mass setpoint may pass 67,108,864 SM
                                // # zh_CN L4 晶格可解除限制，使目标质量超过 67,108,864 SM
                                // @formatter:on
                                t -> t.addLine(tr(K + "panel.unbind.tip1"))
                                // @formatter:off
                                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.unbind.tip2
                                    // # Each doubling n halves the Overdrive upkeep; the Primordial Matter anchor costs 1,024 x 4^(n²) L/s.
                                    // # zh_CN 每翻倍一次 n，超驱维持消耗减半。原初物质锚定消耗为 1,024 × 4^(n²) L/s。
                                    // @formatter:on
                                    .addLine(EnumChatFormatting.GRAY + tr(K + "panel.unbind.tip2"))
                                    // @formatter:off
                                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.unbind.tip3
                                    // # A short anchor only sheds mass, it never damages anything. Bind sheds back to 67,108,864 SM.
                                    // # zh_CN 锚定供给不足只会造成质量减少，不会损坏设备。恢复限制后会减质至 67,108,864 SM。
                                    // @formatter:on
                                    .addLine(EnumChatFormatting.GRAY + tr(K + "panel.unbind.tip3"))
                                    // @formatter:off
                                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.unbind.tip4
                                    // # Click twice to Unbind or Bind. The config key smbhAllowUnbound can turn it off.
                                    // # zh_CN 点击两次解除或恢复限制。可在配置项 smbhAllowUnbound 中关闭该功能。
                                    // @formatter:on
                                    .addLine(EnumChatFormatting.GRAY + tr(K + "panel.unbind.tip4")))
                            .tooltipShowUpTimer(TOOLTIP_DELAY)))
            .child(panelPara(() -> {
            // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.hint.shed
                // # Click Shed again: the setpoint goes to the safe limit and the hole sheds there (2% a second).
                // # zh_CN 再次点击减质会将目标设为安全上限，并以每秒 2% 的速率减质。
                // @formatter:on
                if (shedArmed.getAsBoolean()) return EnumChatFormatting.DARK_RED + tr(K + "panel.hint.shed");
                if (armed.getAsBoolean()) {
                    return EnumChatFormatting.DARK_RED
                        // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.hint.bind
                        // # Click Bind again: the hole sheds back to 67,108,864 SM.
                        // # zh_CN 再次点击恢复限制，黑洞将减质至 67,108,864 SM。
                        // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.hint.unbind
                        // # Click Unbind again: the setpoint may pass 67,108,864 SM.
                        // # zh_CN 再次点击解除限制后，目标质量可以超过 67,108,864 SM。
                        + tr(unboundV.getBoolValue() ? K + "panel.hint.bind" : K + "panel.hint.unbind");
                }
                final String n = note.getStringValue();
                if (!n.isEmpty()) return BTSText.resolve(n);
                return EnumChatFormatting.DARK_GRAY
            // @formatter:off
                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.hint.lattice
                    // # Put more gas in than f draws: it holds the mass over the safe limit, then grows the hole (up to 5x the Eddington feed).
                    // # zh_CN 供应超过 f 需求的气体，剩余部分先维持超过安全上限的质量，再用于增长。总量最高为爱丁顿进料基准的 5 倍。
                    // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.hint.nolattice
                    // # Build the Supermassive Lattice round the quasar and reach Saturation (4,096 SM Stable for 1 hour on MagMatter coils).
                    // # zh_CN 围绕类星体建造超大质量晶格，并使其达到饱和。需要在磁物质线圈下保持 4,096 SM 稳定运行 1 小时。
                    // @formatter:on
                    + tr(hasLattice.getAsBoolean() ? K + "panel.hint.lattice" : K + "panel.hint.nolattice");
            }, w, 4));
        return new ModularPanel("qHorizonPanel").relative(parent)
            .leftRel(1)
            .topRel(0)
            .size(HORIZON_PANEL_W, HORIZON_PANEL_H)
            .child(column);
    }

    /** The terminal's colours do not read on GT's grey panels. */
    private static String strip(String s) {
        return EnumChatFormatting.getTextWithoutFormattingCodes(s);
    }

    private ModularPanel buildJetsPanel(PanelSyncManager main, ModularPanel parent) {
        final StringSyncValue top = main.findSyncHandler("qJet.top", StringSyncValue.class);
        final StringSyncValue bottom = main.findSyncHandler("qJet.bottom", StringSyncValue.class);
        final StringSyncValue links = main.findSyncHandler("qLinks", StringSyncValue.class);
        final StringSyncValue counters = main.findSyncHandler("qCounters", StringSyncValue.class);
        final StringSyncValue milestones = main.findSyncHandler("qMilestones", StringSyncValue.class);
        final int w = JETS_PANEL_W - 8;
        final Flow column = Flow.column()
            .full()
            .padding(4)
            .childPadding(3)
            .crossAxisAlignment(Alignment.CrossAxis.START)
            // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.jets.title
            // # Jets & links
            // # zh_CN 喷流与链接
            .child(title(K + "panel.jets.title", w))
            .child(panelLine(() -> strip(BTSText.resolve(top.getStringValue())), w))
            .child(panelLine(() -> strip(BTSText.resolve(bottom.getStringValue())), w))
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.jets.hint
            // # Dock a Burst Thermaliser Crown or a Wormhole Mouth on each cap's port cell. An empty port vents.
            // # zh_CN 在每个端盖外的喷口格对接热化冠或虫洞口。未对接的喷口会逸散暴流。
            // @formatter:on
            .child(panelPara(() -> EnumChatFormatting.DARK_GRAY + tr(K + "panel.jets.hint"), w, 3))
            // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.hosts
            // # Machines fed
            // # zh_CN 下游机器
            .child(heading(K + "panel.hosts"))
            .child(panelPara(() -> {
                final String l = links.getStringValue();
                // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.hosts.none
                // # none reported (the conduit reports hosts)
                // # zh_CN 无汇报，由导管汇报下游机器
                return l.isEmpty() ? EnumChatFormatting.DARK_GRAY + tr(K + "panel.hosts.none")
                    : Arrays.stream(l.split("\n", -1))
                        .map(BTSText::resolve)
                        .collect(Collectors.joining("\n"));
            }, w, 4))
            // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.record
            // # Record
            // # zh_CN 记录
            .child(heading(K + "panel.record"))
            .child(panelLine(() -> BTSText.resolve(counters.getStringValue()), w))
            // #tr gtneverreset.beyond_the_stars.gui.quasar.panel.milestones
            // # Milestones: %s
            // # zh_CN 里程碑：%s
            .child(panelPara(() -> tr(K + "panel.milestones", BTSText.resolve(milestones.getStringValue())), w, 2));
        return new ModularPanel("qJetsPanel").relative(parent)
            .leftRel(1)
            .topRel(0)
            .size(JETS_PANEL_W, JETS_PANEL_H)
            .child(column);
    }
}
