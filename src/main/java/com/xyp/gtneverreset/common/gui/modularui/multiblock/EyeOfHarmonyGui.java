package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import static gregtech.api.metatileentity.BaseTileEntity.TOOLTIP_DELAY;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;

import net.minecraft.item.ItemStack;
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
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.DoubleSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.cleanroommc.modularui.widgets.ScrollingTextWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.xyp.gtneverreset.common.gui.modularui.BTSChecklist;
import com.xyp.gtneverreset.common.gui.modularui.BTSFormat;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit.Badge;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit.Grad;
import com.xyp.gtneverreset.common.gui.modularui.BTSRows;
import com.xyp.gtneverreset.common.gui.modularui.BTSText;
import com.xyp.gtneverreset.common.machine.eye.field.AttractorField;
import com.xyp.gtneverreset.common.machine.eye.field.CollapseOverlay;
import com.xyp.gtneverreset.common.machine.eye.field.FieldReadout;
import com.xyp.gtneverreset.common.machine.eye.field.FieldState;
import com.xyp.gtneverreset.common.machine.eye.field.GalaxyField;
import com.xyp.gtneverreset.common.machine.eye.field.MagnetarCollapseOverlay;
import com.xyp.gtneverreset.common.machine.eye.field.StellarField;
import com.xyp.gtneverreset.common.machine.eye.field.TierParams;
import com.xyp.gtneverreset.common.machine.eye.star.CoreCollapse;
import com.xyp.gtneverreset.common.machine.eye.star.EyeAttractor;
import com.xyp.gtneverreset.common.machine.eye.star.EyeBursts;
import com.xyp.gtneverreset.common.machine.eye.star.EyeGalaxy;
import com.xyp.gtneverreset.common.machine.eye.star.EyeMilestones;
import com.xyp.gtneverreset.common.machine.eye.star.EyeStarRuntime;
import com.xyp.gtneverreset.common.machine.eye.star.EyeTransition;
import com.xyp.gtneverreset.common.machine.eye.star.FirstCooling;
import com.xyp.gtneverreset.common.machine.eye.star.GalacticMerger;
import com.xyp.gtneverreset.common.machine.eye.star.Infall;
import com.xyp.gtneverreset.common.machine.eye.star.MagnetarCollapse;
import com.xyp.gtneverreset.common.machine.eye.star.ShellIgnition;
import com.xyp.gtneverreset.common.machine.eye.star.StarDef;
import com.xyp.gtneverreset.common.machine.hatch.BeyondStellarFieldSensorHatch;
import com.xyp.gtneverreset.common.machine.multiblock.EyeOfHarmonyController;
import com.xyp.gtneverreset.common.quasar.engine.BurstLink;
import com.xyp.gtneverreset.common.quasar.engine.DeepLink;
import com.xyp.gtneverreset.common.recipe.EyeRecipe;
import com.xyp.gtneverreset.config.BeyondTheStarsClientConfig;

import gregtech.api.modularui2.GTGuiTextures;

/**
 * The Eye of Harmony's console on the controller GUI kit (controller-gui-spec.md §5.1). The header says the state
 * (a badge per §5.1.1: NOT FORMED, NO STAR, RUNNING / WAITING for a planet, TRANSITION, IGNITING, COOLING, IDLE,
 * PENDING, the lit zone, DARK), the star and the Eye's tier; the rows under it are the state's (§5.1.3): gauges, the
 * Stability / Integrity / Shield / Lock / Cycle bars, the dial and feed, milestones, warnings and the last event when
 * lit; a checklist of EVERY ignition or transition condition when it waits ({@link EyeStarRuntime#ignitionChecklist},
 * {@link EyeStarRuntime#transitionChecklist}); the phase and the bounce prediction during a transition; the batch on
 * T5. The <b>i</b> page has the questbook's words (§5.1.5). The gap row keeps the Dial and (T4 only) the Feed
 * steppers and the Field panel; the centre render switch is in the button column. Every row is decided on the
 * server and sent as one string ({@link BTSRows}); the two setpoints are written back through the runtime's clamping
 * setters ({@link EyeStarRuntime#setDial}, {@link EyeStarRuntime#setFeed}).
 * <p>
 * P4 (merged from master, B-115): the galaxy tiers' rows on T6-T8 (the bursts on the GRB Receptor Ports and beta
 * against the demand, the Stability / Heavy Link streak, the event countdowns, the planet slots or companions), the T6
 * / T7 milestones and transition conditions, and a Galaxy panel for its mode and transitions.
 * The Field panel shows the amount and capacity of each intake buffer.
 */
public class EyeOfHarmonyGui extends BTSControllerGui<EyeOfHarmonyController> {

    /** QA-A16: the mode toggle's second click must come within this (the quasar's Collapse uses 4 s too). */
    private static final long MODE_ARM_MS = 4000L;
    private static final int FIELD_PANEL_W = 176;
    private static final int FIELD_PANEL_H = 196;
    private static final int SENSOR_ROWS = 8, TRIM_ROWS = 6;
    /** B-115: buffer rows on the Field panel (a T8 Eye in galaxy mode with companions can hold a dozen fluids). */
    private static final int INTAKE_ROWS = 14;
    private static final int GALAXY_PANEL_W = 176, GALAXY_PANEL_H = 196, GALAXY_TEXT_ROWS = 9;
    /**
     * B-119: the width of a row inside the Field / Galaxy panel's list. The list is FIELD_PANEL_W - 8 wide; once its
     * content outgrows it (the Field panel always does since B-115 added the Buffers section) MUI2 draws the scrollbar
     * over the list's right edge, so rows keep 6 px clear of it (as the Silo terminal does) and right-aligned values
     * are
     * no longer cut.
     */
    private static final int ROW_W = FIELD_PANEL_W - 8 - 6;
    private static final String RESULT = EyeStarRuntime.RESULT_KEY;

    public EyeOfHarmonyGui(EyeOfHarmonyController multiblock) {
        super(multiblock, true, "eyeRender");
    }

    private EyeStarRuntime rt() {
        return multiblock.starRuntime();
    }

    // ============================================================================= sync values

    @Override
    protected void registerSyncValues(PanelSyncManager syncManager) {
        super.registerSyncValues(syncManager);
        syncManager
            .syncValue("eyeDial", new DoubleSyncValue(() -> rt().dialSetpoint(), v -> rt().setDial(v)).allowC2S());
        syncManager
            .syncValue("eyeFeed", new DoubleSyncValue(() -> rt().feedSetpoint(), v -> rt().setFeed(v)).allowC2S());
        syncManager.syncValue("eyeDialPaid", new DoubleSyncValue(() -> round2(rt().dialPaid())));
        syncManager.syncValue("eyeDialMax", new DoubleSyncValue(() -> round2(rt().dialMax())));
        syncManager
            .syncValue("eyeFeedActual", new DoubleSyncValue(() -> Math.round(rt().feedActual() * 1000) / 1000.0));
        syncManager.syncValue("eyeFeedOn", new BooleanSyncValue(this::feedShown));
        syncManager.syncValue(
            "eyeRender",
            new BooleanSyncValue(multiblock::isRenderEnabled, multiblock::setRenderEnabled).allowC2S());
        syncManager.syncValue("eyeSockets", new StringSyncValue(this::socketLine));
        // QA-A24: a control-set Directive Hatch holding the dial / the feed ("dial\u0002feed" strengths, 0: none)
        syncManager.syncValue(
            "eyeHeld",
            new StringSyncValue(() -> multiblock.directiveHold(true) + "\u0002" + multiblock.directiveHold(false)));
        syncManager.syncValue("eyeSensors", new StringSyncValue(this::sensorLines));
        syncManager.syncValue("eyeTrims", new StringSyncValue(this::trimLines));
        // B-115: each buffer against its intake cap (B-108), for the Field panel
        syncManager.syncValue("eyeIntake", new StringSyncValue(this::intakeLines));
        // Galaxy and Planet modes share the same transition controls.
        syncManager.syncValue(
            "eyePlanets",
            new BooleanSyncValue(
                () -> rt().mode() == EyeGalaxy.Mode.PLANETS,
                v -> rt().setMode(v ? EyeGalaxy.Mode.PLANETS : EyeGalaxy.Mode.GALAXY)).allowC2S());
        // QA-A16: the mode toggle asks for a second click while switching would put a lit field out
        syncManager.syncValue("eyeModeLive", new BooleanSyncValue(() -> rt().modeSwitchPutsOut()));
        syncManager.syncValue("eyeReady", new BooleanSyncValue(() -> rt().galaxyReady()));
        syncManager.syncValue("eyeBeginMsg", new StringSyncValue(() -> beginMsg));
        syncManager.registerServerSyncedAction("eyeBegin", packet -> beginMsg = rt().requestBegin());
        syncManager.syncValue("eyeGalaxyText", new StringSyncValue(this::galaxyPanelText));
    }

    /** The Bursts bar's full scale, Bu/t (the T8 demand D8 = 6: spec §5.1.3 "frac G/6"). */
    private static final double BURST_SCALE = 6;

    /** The last Begin click's answer (server side; synced to the Galaxy panel). */
    private String beginMsg = "";

    private static double round2(double v) {
        return Math.round(v * 100) / 100.0;
    }

    /** The Feed stepper shows only while the star burning, or the chart selected, is the T4 neutron star (Q9). */
    private boolean feedShown() {
        final EyeStarRuntime rt = rt();
        if (rt.live() && rt.star() != null
            && rt.star()
                .n() == 4)
            return true;
        final StarDef want = StarDef.byChart(multiblock.getControllerSlot());
        return want != null && want.n() == 4;
    }

    // =============================================================================== the header

    private StarDef want() {
        return StarDef.byChart(multiblock.getControllerSlot());
    }

    @Override
    protected Badge badgeCode() {
        if (!multiblock.isFormedForGui()) return Badge.NOT_FORMED;
        final EyeRecipe planet = multiblock.planetTarget();
        final StarDef want = want();
        final EyeStarRuntime rt = rt();
        if (planet != null) {
            return multiblock.getBaseMetaTileEntity()
                .isActive() ? Badge.RUNNING : Badge.WAITING;
        }
        if (want == null && !rt.live()) return Badge.NO_STAR;
        // P4 (spec §5.1.1 rows 5 and 7, B-116): the galaxy's quasar frozen or unloaded; the galaxy transition waiting
        // only for Begin
        if (galaxyPaused()) return Badge.PAUSED_RED;
        if (rt.transition() != null) return Badge.TRANSITION;
        if (rt.galaxyReady()) return Badge.READY;
        switch (rt.state()) {
            case IGNITING:
                return Badge.IGNITING;
            case BATCH:
                return Badge.COOLING;
            case IDLE:
                return Badge.IDLE_T5;
            case PENDING:
                return Badge.PENDING;
            case LIT:
                return rt.lastZone() < 0 ? Badge.STABLE : Badge.ofZone(rt.lastZone());
            default:
                return want == null ? Badge.NO_STAR : Badge.DARK;
        }
    }

    @Override
    protected String subject() {
        final Badge b = badgeCode();
        final EyeStarRuntime rt = rt();
        final StarDef star = rt.star();
        final StarDef want = want();
        switch (b) {
            case NOT_FORMED:
            case NO_STAR:
                return "";
            case RUNNING:
            case WAITING: {
                final EyeRecipe planet = multiblock.planetTarget();
                if (planet == null) return "";
                String key = planet.trigger.getUnlocalizedName() + ".name";
                return StatCollector.canTranslate(key) ? BTSText.lang(key) : BTSText.lit(planet.name);
            }
            case TRANSITION:
                return BTSText.lang(rt.transition().type.localizationKey());
            case PENDING:
                return BTSText.cat(starTitle(star), BTSText.lit(" > "), starTitle(want));
            case DARK:
                return want == null ? "" : starTitle(want);
            default:
                return star != null ? starTitle(star) : want != null ? starTitle(want) : "";
        }
    }

    private static String starTitle(StarDef star) {
        return star == null ? "?" : BTSText.lang(star.localizationKey());
    }

    private static String transitionTitle(int from) {
        EyeTransition.Type type = EyeTransition.Type.leaving(from);
        return type == null ? BTSText.lit(EyeStarRuntime.eventFor(from)) : BTSText.lang(type.localizationKey());
    }

    @Override
    protected String rightChip() {
        final int u = rt().unlockedTier();
        // #tr gtneverreset.beyond_the_stars.gui.eye.right.unlocked
        // # unlocked T%s
        // # zh_CN 已解锁 T%s
        if (!multiblock.isFormedForGui())
            return BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.right.unlocked", u);
        final int inst = multiblock.installedTier();
        // #tr gtneverreset.beyond_the_stars.gui.eye.right
        // # Eye T%s
        // # zh_CN 和谐之眼 T%s
        return BTSText
            .cat(BTSText.lit(inst < u ? "§e" : ""), BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.right", inst));
    }

    @Override
    protected List<String> rightChipTooltip() {
        final List<String> out = new ArrayList<>();
        out.add(
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.eye.right.tip
                // # Eye of Harmony T%s: unlocked T%s, bands T%s, compression T%s
                // # zh_CN 和谐之眼 T%s：已解锁 T%s，结构 T%s，压缩场 T%s
                "gtneverreset.beyond_the_stars.gui.eye.right.tip",
                multiblock.installedTier(),
                rt().unlockedTier(),
                multiblock.structureTier(),
                multiblock.compressionTier()));
        // #tr gtneverreset.beyond_the_stars.gui.eye.right.tip2
        // # The lowest of the three sets the tier.
        // # zh_CN 实际等级由三者中的最低值决定。
        out.add(BTSText.cat(BTSText.lit("§7"), BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.right.tip2")));
        return out;
    }

    /** P4: a burning T6-T8 star whose bursts are paused (Q-8: the quasar feeding its ports is frozen or unloaded). */
    private boolean galaxyPaused() {
        final EyeStarRuntime rt = rt();
        final StarDef star = rt.star();
        return rt.burning() && star != null
            && star.n() >= 6
            && rt.galaxy()
                .bursts().paused;
    }

    // ============================================================================= status rows

    @Override
    protected int statusPoolSize() {
        return 28;
    }

    @Override
    protected void addStatusRows(BTSRows.Builder rows) {
        // QA-A11: frozen while a footprint chunk is unloaded; S-05: switched off, and why
        if (multiblock.isFrozen()) {
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.eye.frozen
            // # FROZEN: a chunk of the Eye's footprint is not loaded. Nothing runs or is lost until it is (chunk-load the whole footprint).
            // # zh_CN 已冻结：和谐之眼的部分结构所在区块未加载。加载完整结构后恢复运行。
            // @formatter:on
            rows.note(BTSRows.ICON_BAD, BTSGuiKit.WARN, BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.frozen"));
        }
        final String off = multiblock.offReasonForGui();
        if (!off.isEmpty()) rows.note(BTSRows.ICON_BAD, BTSGuiKit.WARN, BTSText.lit(off));
        final Badge b = badgeCode();
        switch (b) {
            case NOT_FORMED:
                rows.note(
                    BTSRows.ICON_BAD,
                    BTSGuiKit.BAD,
                    // #tr gtneverreset.beyond_the_stars.gui.eye.notformed
                    // # Not formed: the hologram projector shows the T%s bands
                    // # zh_CN 结构未成型：使用投影仪可查看 T%s 的结构环
                    BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.notformed", rt().unlockedTier()));
                // #tr gtneverreset.beyond_the_stars.gui.eye.unlocked
                // # Unlocked
                // # zh_CN 已解锁
                rows.stat(
                    BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.unlocked"),
                    BTSText.lit("T" + rt().unlockedTier()));
                return;
            case NO_STAR:
                noStarRows(rows);
                return;
            case RUNNING:
            case WAITING:
                planetRows(rows);
                return;
            case TRANSITION:
                transitionRows(rows);
                return;
            case IGNITING:
                ignitingRows(rows);
                return;
            case COOLING:
                batchRows(rows, false);
                lastRow(rows);
                return;
            case IDLE_T5:
                idleRows(rows);
                return;
            case PENDING:
                pendingRows(rows);
                return;
            case READY:
                readyRows(rows);
                return;
            case DARK:
                darkRows(rows);
                return;
            default:
                litRows(rows);
        }
    }

    private void noStarRows(BTSRows.Builder rows) {
        final ItemStack target = multiblock.getControllerSlot();
        // #tr gtneverreset.beyond_the_stars.gui.eye.sec.run
        // # To run the Eye
        // # zh_CN 运行条件
        rows.section(BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.sec.run"), "");
        rows.check(
            BTSChecklist.State.BAD,
            // #tr gtneverreset.beyond_the_stars.gui.eye.chk.chart
            // # Star Chart or planet
            // # zh_CN 星图或行星
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.chk.chart"),
            // #tr gtneverreset.beyond_the_stars.gui.eye.chk.empty
            // # empty
            // # zh_CN 空
            // #tr gtneverreset.beyond_the_stars.gui.eye.chk.notachart
            // # not a target
            // # zh_CN 无效目标
            BTSText.lang(
                target == null ? "gtneverreset.beyond_the_stars.gui.eye.chk.empty"
                    : "gtneverreset.beyond_the_stars.gui.eye.chk.notachart"),
            -1,
            BTSText.lang(RESULT + "notarget"));
        // #tr gtneverreset.beyond_the_stars.gui.eye.nostar.hint
        // # Put a Star Chart (never consumed) or a dimension display block in the controller slot.
        // # zh_CN 在控制器槽中放入星图或维度展示方块。星图会保留。
        rows.para(BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.nostar.hint"), BTSGuiKit.DIM);
    }

    private void planetRows(BTSRows.Builder rows) {
        final long p = multiblock.runningParallelForGui();
        // #tr gtneverreset.beyond_the_stars.gui.kit.parallel
        // # Parallel
        // # zh_CN 并行数
        rows.stat(
            BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.parallel"),
            BTSText.lit(p > 0 ? String.valueOf(p) : "-"));
        rows.checks(multiblock.planetChecklist());
        final String last = multiblock.lastRunForGui();
        if (!last.isEmpty()) {
            // #tr gtneverreset.beyond_the_stars.gui.kit.last
            // # Last: %s
            // # zh_CN 上次：%s
            rows.note(
                BTSRows.ICON_NONE,
                BTSGuiKit.DIM,
                BTSText.cat(BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.last", ""), last));
        }
    }

    // ---------------------------------------------------------------------------- the gauges

    /** The active gauges: one row each, or pairs (index order) with four or more (spec §5.1.3 LIT 1). */
    private void gaugeRows(BTSRows.Builder rows, double tick) {
        final EyeStarRuntime rt = rt();
        final FieldReadout r = rt.lastReadout();
        final int[] active = rt.activeGauges();
        if (r == null || !r.lit || active.length == 0) return;
        final double sp = Double.isNaN(r.sp) ? Double.NaN : round1(r.sp);
        // two columns with four or more gauges, and on a galaxy (T7 / T8: spec §5.1, B-116)
        final StarDef star = rt.star();
        if (active.length >= 4 || active.length >= 2 && star != null && star.n() >= 7) {
            for (int i = 0; i < active.length; i += 2) {
                final int k1 = active[i];
                final int k2 = i + 1 < active.length ? active[i + 1] : -1;
                rows.gaugePair(
                    StellarField.GAUGE_SYM[k1],
                    round1(r.x(k1)),
                    k1 == StellarField.TH ? sp : Double.NaN,
                    k2 < 0 ? "" : StellarField.GAUGE_SYM[k2],
                    k2 < 0 ? 0 : round1(r.x(k2)),
                    k2 == StellarField.TH ? sp : Double.NaN,
                    gaugeTip(k1, r.x(k1), k1 == StellarField.TH ? sp : Double.NaN),
                    k2 < 0 ? "" : gaugeTip(k2, r.x(k2), k2 == StellarField.TH ? sp : Double.NaN));
            }
            return;
        }
        for (int k : active) {
            final double c = k == StellarField.TH ? sp : Double.NaN;
            rows.gauge(StellarField.GAUGE_SYM[k], round1(r.x(k)), c, tick, gaugeTip(k, r.x(k), c));
        }
    }

    private static String gaugeTip(int k, double v, double centre) {
        final double c = Double.isNaN(centre) ? 0 : centre;
        final int zone = BTSGuiKit.zoneOf(v - c);
        final String base = BTSText.lang(
            // #tr gtneverreset.beyond_the_stars.gui.eye.gauge.tip
            // # %s %s: %s
            // # zh_CN %s %s：%s
            "gtneverreset.beyond_the_stars.gui.eye.gauge.tip",
            // #tr gtneverreset.beyond_the_stars.gui.eye.gauge.0
            // # P (pressure)
            // # zh_CN P（压力）
            // #tr gtneverreset.beyond_the_stars.gui.eye.gauge.1
            // # Θ (core heat)
            // # zh_CN Θ（核心温度）
            // #tr gtneverreset.beyond_the_stars.gui.eye.gauge.2
            // # Ω (spin)
            // # zh_CN Ω（自旋）
            // #tr gtneverreset.beyond_the_stars.gui.eye.gauge.3
            // # Π (polarity)
            // # zh_CN Π（极性）
            // #tr gtneverreset.beyond_the_stars.gui.eye.gauge.4
            // # W (rail warp)
            // # zh_CN W（环轨翘曲）
            // #tr gtneverreset.beyond_the_stars.gui.eye.gauge.5
            // # Λ (tidal shear)
            // # zh_CN Λ（潮汐剪切）
            // #tr gtneverreset.beyond_the_stars.gui.eye.gauge.6
            // # V (infall)
            // # zh_CN V（内落）
            BTSText.key("gtneverreset.beyond_the_stars.gui.eye.gauge." + k),
            BTSFormat.signed(v),
            // #tr gtneverreset.beyond_the_stars.gui.zone.0
            // # Resonant
            // # zh_CN 共振
            // #tr gtneverreset.beyond_the_stars.gui.zone.1
            // # Stable
            // # zh_CN 稳定
            // #tr gtneverreset.beyond_the_stars.gui.zone.2
            // # Strained
            // # zh_CN 紧张
            // #tr gtneverreset.beyond_the_stars.gui.zone.3
            // # Critical
            // # zh_CN 临界
            // #tr gtneverreset.beyond_the_stars.gui.zone.4
            // # Breach
            // # zh_CN 破裂
            BTSText.key("gtneverreset.beyond_the_stars.gui.zone." + zone));
        if (Double.isNaN(centre)) return base;
        // #tr gtneverreset.beyond_the_stars.gui.eye.gauge.centre
        // # , about the setpoint %s
        // # zh_CN ，以设定值 %s 为中心
        return BTSText
            .cat(base, BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.gauge.centre", BTSFormat.signed(centre)));
    }

    private static double round1(double v) {
        return Math.round(v * 10) / 10.0;
    }

    // ------------------------------------------------------------------------------ the bars

    private void stabilityRow(BTSRows.Builder rows, FieldReadout r) {
        final int zone = Math.max(0, Math.min(4, r.zone));
        rows.bar(
            // #tr gtneverreset.beyond_the_stars.gui.kit.stability
            // # Stability
            // # zh_CN 稳定性
            BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.stability"),
            r.stability / 100,
            BTSText.lit(BTSGuiKit.ZONE_TEXT[zone] + Math.round(r.stability)),
            BTSGuiKit.zoneGrad(zone),
            null,
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.eye.stability.tip
                // # Stability %s: %s (Resonant ±10, Stable ±40, Strained ±70, Critical ±100)
                // # zh_CN 稳定性 %s：%s（共振 ±10，稳定 ±40，紧张 ±70，临界 ±100）
                "gtneverreset.beyond_the_stars.gui.eye.stability.tip",
                Math.round(r.stability),
                BTSText.key("gtneverreset.beyond_the_stars.gui.zone." + zone)));
    }

    private void integrityRow(BTSRows.Builder rows, double integrity) {
        rows.bar(
            // #tr gtneverreset.beyond_the_stars.gui.kit.integrity
            // # Integrity
            // # zh_CN 完整度
            BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.integrity"),
            integrity / 100,
            BTSText.lit(BTSGuiKit.healthText(integrity) + Math.round(integrity)),
            BTSGuiKit.healthGrad(integrity),
            null,
            // #tr gtneverreset.beyond_the_stars.gui.eye.integrity.tip
            // # Integrity 0 loses the star.
            // # zh_CN 完整度降至 0 时恒星失效。
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.integrity.tip"));
    }

    private void yParallelRow(BTSRows.Builder rows, FieldReadout r) {
        final int zone = Math.max(0, Math.min(4, r.zone));
        rows.stat2(
            BTSText.lit("Y"),
            BTSText.lit(BTSGuiKit.ZONE_TEXT[zone] + BTSFormat.f2(r.Y)),
            BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.parallel"),
            BTSText.lit(String.valueOf(rt().lastParallel())),
            // #tr gtneverreset.beyond_the_stars.gui.eye.y.tip
            // # Y: this second's yield multiplier (the zone, the Harmonic Lock)
            // # zh_CN Y 为当前一秒的产量倍率，由稳定区间和谐波锁定决定
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.y.tip"));
    }

    private void lastRow(BTSRows.Builder rows) {
        final String last = rt().lastEvent();
        if (last != null && !last.isEmpty()) {
            rows.note(
                BTSRows.ICON_NONE,
                BTSGuiKit.DIM,
                BTSText.cat(BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.last", ""), last));
        }
    }

    private String warningText(FieldReadout r) {
        final TierParams t = TierParams.of(Math.max(1, Math.min(8, r.tier)), r.planets);
        final EyeTransition transition = rt().transition();
        // #tr gtneverreset.beyond_the_stars.gui.eye.warn.plateau
        // # crystallisation plateau
        // # zh_CN 结晶平台
        // #tr gtneverreset.beyond_the_stars.gui.eye.warn.forced_flash
        // # forced helium flash
        // # zh_CN 强制氦闪
        // #tr gtneverreset.beyond_the_stars.gui.eye.warn.event
        // # event
        // # zh_CN 事件
        final String name = t.batch ? "gtneverreset.beyond_the_stars.gui.eye.warn.plateau"
            : transition instanceof ShellIgnition ? "gtneverreset.beyond_the_stars.gui.eye.warn.forced_flash"
                : t.event != null ? t.event.localizationKey() : "gtneverreset.beyond_the_stars.gui.eye.warn.event";
        if (t.event != null && t.event.signed && !t.batch) {
            // #tr gtneverreset.beyond_the_stars.gui.eye.warn.signed
            // # Event warning: %s (%s)
            // # zh_CN 事件预警：%s（%s）
            return BTSText
                .lang("gtneverreset.beyond_the_stars.gui.eye.warn.signed", BTSText.key(name), r.warn > 0 ? "+" : "-");
        }
        // #tr gtneverreset.beyond_the_stars.gui.eye.warn
        // # Event warning: %s
        // # zh_CN 事件预警：%s
        return BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.warn", BTSText.key(name));
    }

    private void warnRow(BTSRows.Builder rows, FieldReadout r) {
        if (r.warn == 0) return;
        rows.note(
            BTSRows.ICON_WARN,
            BTSGuiKit.WARN,
            warningText(r),
            // #tr gtneverreset.beyond_the_stars.gui.eye.warn.tip
            // # Trim ahead of it: the event hits in a few seconds.
            // # zh_CN 事件将在数秒内发生，请提前调节。
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.warn.tip"));
    }

    // ------------------------------------------------------------------------------ LIT

    private void litRows(BTSRows.Builder rows) {
        final EyeStarRuntime rt = rt();
        final FieldReadout r = rt.lastReadout();
        final StarDef star = rt.star();
        gaugeRows(rows, Double.NaN);
        if (r == null || !r.lit || star == null) {
            lastRow(rows);
            return;
        }
        rows.gap(2);
        stabilityRow(rows, r);
        integrityRow(rows, r.I);
        if (r.tier == 6) {
            rows.bar(
                // #tr gtneverreset.beyond_the_stars.gui.eye.shield
                // # Shield
                // # zh_CN 护盾
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.shield"),
                r.A / 100,
                BTSText.lit(BTSGuiKit.healthText(r.A) + Math.round(r.A)),
                BTSGuiKit.healthGrad(r.A),
                null,
                // #tr gtneverreset.beyond_the_stars.gui.eye.shield.tip
                // # The magnetar's Agent shield A: the Antipolarization Agent charges it
                // # zh_CN 磁星的护盾 A 由反极化剂充能
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.shield.tip"));
        }
        final boolean held = r.lock >= StellarField.LOCK_SECONDS;
        rows.bar(
            // #tr gtneverreset.beyond_the_stars.gui.eye.lock
            // # Lock
            // # zh_CN 锁定
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.lock"),
            Math.min(1, r.lock / (double) StellarField.LOCK_SECONDS),
            BTSText.lit((held ? "§6" : "") + r.lock + "/" + StellarField.LOCK_SECONDS),
            Grad.LAVENDER,
            null,
            // #tr gtneverreset.beyond_the_stars.gui.eye.lock.held
            // # Harmonic Lock held: yield x1.5
            // # zh_CN 已保持谐波锁定：产量 ×1.5
            held ? BTSText.cat(BTSText.lit("§6"), BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.lock.held")) : "",
            // #tr gtneverreset.beyond_the_stars.gui.eye.lock.tip
            // # Hold Resonant for 600 seconds in a row: yield x1.5 until the streak breaks.
            // # zh_CN 连续共振 600 秒，产量 ×1.5，直至连续共振中断。
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.lock.tip"));
        final double m = Math.max(1e-9, rt.dialPaid());
        final double next = rt.nextCycleSeconds();
        final double upR = rt.upkeepR();
        final double euCycle = (double) star.euPerCycle * Math.max(1, rt.lastParallel());
        rows.bar(
            // #tr gtneverreset.beyond_the_stars.gui.eye.cycle
            // # Cycle
            // # zh_CN 周期
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.cycle"),
            1 - next / (StellarField.CYCLE_SECONDS / m),
            BTSText.lit(upR < 1 ? "§cr " + BTSFormat.f2(upR) : Math.round(next) + " s"),
            upR < 1 ? Grad.RED : Grad.BLUE,
            null,
            BTSText
                // #tr gtneverreset.beyond_the_stars.gui.eye.cycle.tip
                // # Upkeep r %s, next cycle in %s s, %s EU/cycle
                // # zh_CN 维持系数 r 为 %s，下一周期还有 %s 秒，每周期 %s EU
                .lang(
                    "gtneverreset.beyond_the_stars.gui.eye.cycle.tip",
                    BTSFormat.f2(upR),
                    Math.round(next),
                    BTSFormat.eu(euCycle)),
            // #tr gtneverreset.beyond_the_stars.gui.eye.cycle.short
            // # Upkeep SHORT: P sags, output x r
            // # zh_CN 维持不足：P 下降，产量 ×r
            upR < 1 ? BTSText.cat(BTSText.lit("§c"), BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.cycle.short"))
                : "");
        yParallelRow(rows, r);
        // D-55: the Raw Star Matter byproduct (T2-T8; planets mode a quarter)
        final double rspm = com.xyp.gtneverreset.common.machine.eye.star.RawStarMatterYield.perMinute(star.tier);
        if (rspm > 0) {
            rows.stat(
                // #tr gtneverreset.beyond_the_stars.gui.eye.rspm
                // # Raw Star Matter
                // # zh_CN 原始恒星物质
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.rspm"),
                BTSText.lit(BTSFormat.litres(rt.lastRawStarMatter()) + " L"),
                // #tr gtneverreset.beyond_the_stars.gui.eye.rspm.tip1
                // # Byproduct: %s L an Eye-minute x p x mean Y x r (last cycle shown)
                // # zh_CN 副产物：每机器分钟 %s L × 并行数 × 平均 Y × r（显示上一个周期）
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.rspm.tip1", BTSFormat.litres(rspm)),
                // #tr gtneverreset.beyond_the_stars.gui.eye.rspm.tip2
                // # Every tier from T2 makes it (N x 50,000 L); it leaves by the output hatches
                // # zh_CN 从 T2 起每档产量为 N × 50,000 L，经输出仓送出。
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.rspm.tip2"),
                // #tr gtneverreset.beyond_the_stars.gui.eye.rspm.tip3
                // # Planets mode: a quarter of the tier's amount
                // # zh_CN 行星模式的产量为当前等级产量的四分之一。
                star.tier.planets() ? BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.rspm.tip3") : "");
        }
        galaxyRows(rows, star);
        if (star.n() == 4) {
            rows.stat(
                // #tr gtneverreset.beyond_the_stars.gui.eye.hsm
                // # HSM feed
                // # zh_CN 超致密恒星混合物供给
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.hsm"),
                BTSText.lit(String.format(Locale.ROOT, "%.3f / %.3f L/s", rt.feedActual(), rt.feedSetpoint())),
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.eye.hsm.tip
                // # Hyperdense Stellar Mixture fed, actual / setpoint, L/s per parallel. Each litre makes 3.6864 L of White Dwarf Matter x mean Y x r.
                // # zh_CN 超致密恒星混合物的实际供给／设定供给，单位为每并行 L/s。每升生成 3.6864 L 白矮星物质 × 平均 Y × r。
                // @formatter:on
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.hsm.tip"));
        }
        dialRows(rows);
        // a galaxy's countdown row already names the event (B-116: the minor merger showed twice); kept when the
        // countdown rows name other events only (B-120: a merger warned during a satellite crossing)
        if (star.n() < 6 || !warnNamedByEvents()) warnRow(rows, r);
        final int u = rt.unlockedTier();
        final EyeMilestones ms = rt.milestones();
        if (u <= 7 && !ms.met(u)) {
            final ItemStack esc = rt.escrow();
            rows.bar(
                // #tr gtneverreset.beyond_the_stars.gui.eye.milestones
                // # Milestones
                // # zh_CN 里程碑
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.milestones"),
                ms.fraction(u),
                // #tr gtneverreset.beyond_the_stars.gui.kit.of
                // # %s of %s
                // # zh_CN %s／%s
                BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.of", ms.done(u), ms.parts(u)),
                Grad.MAGENTA,
                null,
                BTSText.lit(ms.progressLine(u)),
                BTSText.lang(
                    // #tr gtneverreset.beyond_the_stars.gui.eye.escrow
                    // # Escrow: %s
                    // # zh_CN 托管：%s
                    "gtneverreset.beyond_the_stars.gui.eye.escrow",
                    // #tr gtneverreset.beyond_the_stars.gui.eye.escrow.empty
                    // # empty
                    // # zh_CN 空
                    esc == null ? BTSText.key("gtneverreset.beyond_the_stars.gui.eye.escrow.empty")
                        : esc.getDisplayName()));
        }
        renderAndOwedRows(rows);
        lastRow(rows);
    }

    /**
     * The dial runs short of its setpoint: either the Field sockets could not pay the Tachyon Rich Temporal Fluid
     * (spec §5.1.3 LIT 10), or the Time Dilation generators cap it below the setpoint (B-96: told apart, so a capped
     * dial is not reported as a fluid shortage).
     */
    private void dialRows(BTSRows.Builder rows) {
        final EyeStarRuntime rt = rt();
        if (rt.transition() != null) return;
        final double set = rt.dialSetpoint(), paid = rt.dialPaid(), cap = rt.dialMax();
        final double want = Math.min(set, cap);
        if (paid < want - 0.01) {
            rows.note(
                BTSRows.ICON_WARN,
                BTSGuiKit.WARN,
                // #tr gtneverreset.beyond_the_stars.gui.eye.dialshort
                // # Dial running %s of %s: Tachyon short
                // # zh_CN 时钟以 %s／%s 运行：快子流体不足
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.dialshort", BTSFormat.f2(paid), BTSFormat.f2(set)),
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.eye.dialshort.tip
                // # The Field sockets could not pay the Tachyon Rich Temporal Fluid the dial costs this second.
                // # zh_CN 场接口无法供给本秒时钟消耗的富快子时间流体。
                // @formatter:on
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.dialshort.tip"));
        } else if (set > cap + 0.01) {
            rows.note(
                BTSRows.ICON_WARN,
                BTSGuiKit.WARN,
                // #tr gtneverreset.beyond_the_stars.gui.eye.dialcap
                // # Dial capped at %s (set %s)
                // # zh_CN 时钟上限 %s（设定 %s）
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.dialcap", BTSFormat.f2(cap), BTSFormat.f2(set)),
                // #tr gtneverreset.beyond_the_stars.gui.eye.dialcap.tip
                // # The Time Dilation generators cap the dial at 1 + 0.25 x (tier - N).
                // # zh_CN 时间膨胀发生器将时钟限制在 1 + 0.25 ×（等级 - N）。
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.dialcap.tip"));
        }
    }

    private void renderAndOwedRows(BTSRows.Builder rows) {
        final String note = multiblock.getRenderNote();
        if (note != null && !note.isEmpty()) rows.note(BTSRows.ICON_WARN, BTSGuiKit.WARN, BTSText.lit(note));
        if (rt().hasOwed()) {
            rows.note(
                BTSRows.ICON_WARN,
                BTSGuiKit.WARN,
                // #tr gtneverreset.beyond_the_stars.gui.eye.owed
                // # Owed output: %s
                // # zh_CN 待补发产物：%s
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.owed", rt().owedLine()),
                // #tr gtneverreset.beyond_the_stars.gui.eye.owed.tip
                // # Paid once the Eye is formed with its output hatches.
                // # zh_CN 和谐之眼完成成型并接入输出仓后补发。
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.owed.tip"));
        }
    }

    // ----------------------------------------------------------------------- P4: T6-T8

    /**
     * P4 (T6-T8): the bursts on the GRB Receptor Ports with beta against the demand, the link milestone's streak (T6
     * Stability Link, T7 Heavy Link), the running countdown, and the planet slots or companions. The slot sentences
     * are the runtime's (shared with the scanner, spec Q6).
     */
    private void galaxyRows(BTSRows.Builder rows, StarDef star) {
        final int n = star.n();
        if (n < 6) return;
        final EyeStarRuntime rt = rt();
        final EyeBursts b = rt.galaxy()
            .bursts();
        if (b.paused) {
            rows.note(BTSRows.ICON_BAD, BTSGuiKit.BAD, BTSText.lit(b.line()),
            // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.eye.bursts.paused.tip
                // # The quasar feeding the ports is frozen or unloaded: the field holds, the bursts pause
                // # zh_CN 供给端口的类星体引擎冻结或所在区块未加载。稳定场保持，脉冲暂停。
                // @formatter:on
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.bursts.paused.tip"));
        } else if (b.ports() == 0) {
            if (n == 6) {
                // #tr gtneverreset.beyond_the_stars.gui.eye.bursts.noports6
                // # No GRB Receptor Ports yet (the T7 stability rail takes them)
                // # zh_CN 尚未安装伽马射线暴接收端口，可装在 T7 稳定环轨上。
                rows.note(
                    BTSRows.ICON_NONE,
                    BTSGuiKit.DIM,
                    BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.bursts.noports6"));
            } else {
                // #tr gtneverreset.beyond_the_stars.gui.eye.bursts.noports
                // # No GRB Receptor Ports: the galaxy has no bursts
                // # zh_CN 缺少伽马射线暴接收端口，星系收不到脉冲。
                rows.note(
                    BTSRows.ICON_BAD,
                    BTSGuiKit.BAD,
                    BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.bursts.noports"));
            }
        } else {
            final boolean driven = star.tier.burstDriven() || rt.galaxyTransition();
            final double beta = rt.galaxy()
                .beta();
            final double demand = rt.galaxy()
                .demand();
            // spec §5.1.3 P4 (B-116): a bar over 0-6 Bu/t; the yellow tick is the link milestone's floor while it is to
            // come (T6 Stability Link 1.5, T7 Heavy Link 6), else a burst-driven galaxy's demand; the value's colour is
            // beta (green 1 and up, yellow 0.8 and up, red under)
            final boolean linkToCome = (n == 6 || n == 7) && !star.tier.planets() && !rt.milestones().linkDone[n];
            final double tickAt = linkToCome ? (n == 6 ? GalaxyField.D7 : GalaxyField.demandT(8))
                : driven ? demand : Double.NaN;
            final double scale = n >= 9 ? Math.max(BURST_SCALE, 2 * demand) : BURST_SCALE;
            rows.bar(
                // #tr gtneverreset.beyond_the_stars.gui.eye.bursts
                // # Bursts
                // # zh_CN 脉冲通量
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.bursts"),
                b.total() / scale,
                BTSText.lit(
                    (driven ? beta >= 1 ? "§a" : beta >= 0.8 ? "§e" : "§c" : "") + BTSFormat.f2(b.total()) + " Bu/t"),
                Grad.MAGENTA,
                Double.isNaN(tickAt) ? null : BTSGuiKit.tick(tickAt / scale, BTSGuiKit.TICK),
                // #tr gtneverreset.beyond_the_stars.gui.eye.bursts.beta
                // # β %s: the yield takes min(β, 1.5)
                // # zh_CN β 为 %s，产量倍率为 min(β, 1.5)
                driven ? BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.bursts.beta", BTSFormat.f2(beta)) : "",
                BTSText.lang(
                    // #tr gtneverreset.beyond_the_stars.gui.eye.bursts.tip
                    // # On the receptor ports: rail high %s, rail low %s, halo %s Bu/t
                    // # zh_CN 接收端口通量：高轨 %s，低轨 %s，星晕 %s Bu/t
                    "gtneverreset.beyond_the_stars.gui.eye.bursts.tip",
                    BTSFormat.f2(b.hi),
                    BTSFormat.f2(b.lo),
                    BTSFormat.f2(b.halo)),
                b.collarPorts == 0 ? ""
                    : BTSText.lang(
                        // #tr gtneverreset.beyond_the_stars.gui.eye.bursts.collar
                        // # Collars: %s Bu/t through %s ports
                        // # zh_CN 准直环：%s Bu/t，经 %s 个端口接收
                        "gtneverreset.beyond_the_stars.gui.eye.bursts.collar",
                        BTSFormat.f2(b.collar),
                        b.collarPorts),
                // #tr gtneverreset.beyond_the_stars.gui.eye.bursts.total
                // # Total %s
                // # zh_CN 合计 %s
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.bursts.total", BTSFormat.buEu(b.total())),
                // #tr gtneverreset.beyond_the_stars.gui.eye.bursts.demand
                // # β = bursts / the demand (%s): under 1 the field drifts, the yield falls
                // # zh_CN β = 脉冲通量／需求（%s）。小于 1 时稳定场漂移，产量下降。
                driven
                    ? BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.bursts.demand", BTSFormat.buEuShort(demand))
                    : "",
                linkToCome ? BTSText.cat(
                    BTSText.lit("§e"),
                    BTSText.lang(
                        // #tr gtneverreset.beyond_the_stars.gui.eye.bursts.floor
                        // # Yellow tick: the %s floor, %s (60 s mean)
                        // # zh_CN 黄色刻度为%s下限 %s（60 秒均值）
                        "gtneverreset.beyond_the_stars.gui.eye.bursts.floor",
                        EyeMilestones.LINK_NAME[n],
                        BTSFormat.buEuShort(tickAt)))
                    : "",
                // #tr gtneverreset.beyond_the_stars.gui.eye.bursts.notlinked
                // # No quasar linked: a Quasar Engine's jet through the conduit feeds the ports
                // # zh_CN 未连接类星体。类星体引擎的喷流须经导管送入接收端口。
                b.source.isEmpty() ? BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.bursts.notlinked")
                    // #tr gtneverreset.beyond_the_stars.gui.eye.bursts.linked
                    // # Linked: %s
                    // # zh_CN 已连接：%s
                    : BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.bursts.linked", b.source));
            // §10.3: the bursts' EU/t right under the bar
            rows.stat(
                // #tr gtneverreset.beyond_the_stars.gui.kit.eut
                // # In EU/t
                // # zh_CN 折合 EU/t
                BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.eut"),
                BTSText.lit(BTSFormat.euValue(b.total())),
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.kit.eut.tip
                // # What these bursts are worth once a crown turns them into power: 1 Bu/t = 10^13 EU/t (quadrillion = 10^15, quintillion = 10^18)
                // # zh_CN 通过热化冠将脉冲转换为电力时，1 Bu/t = 10^13 EU/t。
                // @formatter:on
                BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.eut.tip"));
        }
        if ((n == 6 || n == 7) && !star.tier.planets()) {
            final String name = EyeMilestones.LINK_NAME[n];
            if (rt.milestones().linkDone[n]) {
                rows.bar(
                    // #tr gtneverreset.beyond_the_stars.gui.eye.link
                    // # Link
                    // # zh_CN 链路
                    BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.link"),
                    1,
                    BTSText.cat(BTSText.lit("§a"), BTSText.lang("gtneverreset.beyond_the_stars.gui.badge.held")),
                    Grad.LAVENDER,
                    null,
                    // #tr gtneverreset.beyond_the_stars.gui.eye.link.held
                    // # HELD (milestone)
                    // # zh_CN 已保持（里程碑）
                    BTSText.cat(
                        BTSText.lit("§a" + name + " "),
                        BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.link.held")),
                    // @formatter:off
                    // #tr gtneverreset.beyond_the_stars.gui.eye.link.tip
                    // # The link milestone: a linked Quasar Engine holds its stream on the Eye for 30 minutes unbroken (T6 Stability Link 1.5 Bu/t on the rail, 1.5e13 EU/t; T7 Heavy Link 6 Bu/t, 6.0e13 EU/t, half on the halo).
                    // # zh_CN 连接的类星体引擎连续供给 30 分钟。T6 稳定链路需在环轨达到 1.5 Bu/t（1.5e13 EU/t）。T7 重载链路需达到 6 Bu/t（6.0e13 EU/t），且一半送入星晕。
                    // @formatter:on
                    BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.link.tip"));
            } else {
                final BurstLink l = rt.activeLink();
                if (l != null) {
                    rows.bar(
                        BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.link"),
                        l.streak / (double) EyeMilestones.LINK_NEED,
                        BTSText.lit(EyeMilestones.clock(l.streak)),
                        Grad.LAVENDER,
                        null,
                        BTSText.lang(
                            // #tr gtneverreset.beyond_the_stars.gui.eye.link.streak
                            // # %s streak %s of %s unbroken
                            // # zh_CN %s 连续保持 %s／%s
                            "gtneverreset.beyond_the_stars.gui.eye.link.streak",
                            name,
                            EyeMilestones.clock(l.streak),
                            EyeMilestones.clock(EyeMilestones.LINK_NEED)),
                        BTSText.lang(
                            // #tr gtneverreset.beyond_the_stars.gui.eye.link.bar.tip
                            // # %s: best %s, 60 s mean %s, %s share %s
                            // # zh_CN %s：最长 %s，60 秒均值 %s，%s 占比 %s
                            "gtneverreset.beyond_the_stars.gui.eye.link.bar.tip",
                            name,
                            EyeMilestones.clock(Math.max(l.best, rt.milestones().linkBest[n])),
                            BTSFormat.buEuShort(l.mean),
                            BTSText
                                // #tr gtneverreset.beyond_the_stars.gui.eye.link.high
                                // # high bank
                                // # zh_CN 高轨
                                // #tr gtneverreset.beyond_the_stars.gui.eye.link.halo
                                // # halo
                                // # zh_CN 星晕
                                .key(
                                    n == 6 ? "gtneverreset.beyond_the_stars.gui.eye.link.high"
                                        : "gtneverreset.beyond_the_stars.gui.eye.link.halo"),
                            BTSFormat.pct(l.frac)),
                        BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.link.tip"));
                }
            }
        }
        attractorRows(rows, star);
        for (String ev : eventLines()) {
            rows.note(
                BTSRows.ICON_WARN,
                BTSGuiKit.WARN,
                ev,
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.warn.tip"));
        }
        slotRows(rows, star);
    }

    private void attractorRows(BTSRows.Builder rows, StarDef star) {
        final EyeStarRuntime runtime = rt();
        final EyeAttractor attractor = runtime.attractor();
        final FieldState field = runtime.fieldState();
        final int tier = field == null ? star.n() : field.tier.n;
        if (tier == 8 && !star.tier.planets() && !runtime.milestones().linkDone[8]) {
            final DeepLink link = attractor.deepLink();
            rows.bar(
                // #tr gtneverreset.beyond_the_stars.gui.eye.p5.deeplink
                // # Deep Link
                // # zh_CN 深空链路
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.p5.deeplink"),
                link.link.streak / (double) EyeMilestones.LINK_NEED,
                BTSText.lit(EyeMilestones.clock(link.link.streak)),
                Grad.LAVENDER,
                null,
                BTSText.lang(
                    // #tr gtneverreset.beyond_the_stars.gui.eye.p5.deeplink.tip0
                    // # 60 s mean %s on the Eye, %s on the collars, beam ρ %s
                    // # zh_CN 60 秒均值 %s，准直环占比 %s，束流 ρ 为 %s
                    "gtneverreset.beyond_the_stars.gui.eye.p5.deeplink.tip0",
                    BTSFormat.buEuShort(link.link.mean),
                    BTSFormat.pct(link.link.frac),
                    BTSFormat.f2(link.rho)),
                BTSText.lang(
                    // #tr gtneverreset.beyond_the_stars.gui.eye.p5.deeplink.tip1
                    // # Sustain %s, send %s to the collar ports and hold beam ρ at %s or higher for %s.
                    // # zh_CN 持续提供 %s，其中 %s 发往准直环端口，束流 ρ 不低于 %s，并保持 %s。
                    "gtneverreset.beyond_the_stars.gui.eye.p5.deeplink.tip1",
                    BTSFormat.buEuShort(GalaxyField.demandT(9)),
                    BTSFormat.pct(DeepLink.COLLAR_FRAC_MIN),
                    BTSFormat.f2(DeepLink.RHO_MIN),
                    EyeMilestones.clock(EyeMilestones.LINK_NEED)));
        }
        if (field == null || !field.tier.attractor && !(runtime.transition() instanceof Infall)) return;

        final double rho = field.beam == null ? 0 : field.beam.rho;
        final double rhoMax = attractor.rhoMax();
        rows.bar(
            // #tr gtneverreset.beyond_the_stars.gui.eye.p5.beam
            // # Pellet beam
            // # zh_CN 弹丸束流
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.p5.beam"),
            rhoMax > 0 ? rho / rhoMax : 0,
            BTSText.lit(
                (rho >= 0.9 ? "§a" : rho >= 0.5 ? "§e" : "§c") + "ρ "
                    + BTSFormat.f2(rho)
                    + " · "
                    + EyeAttractor.gradeName(attractor.grade())),
            Grad.MAGENTA,
            rhoMax > 0 ? BTSGuiKit.tick(1 / rhoMax, BTSGuiKit.TICK) : null,
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.eye.p5.beam.tip0
                // # %s per pellet, %s pellets/s, maximum ρ %s
                // # zh_CN 每颗弹丸 %s，每秒 %s 颗，ρ 上限 %s
                "gtneverreset.beyond_the_stars.gui.eye.p5.beam.tip0",
                EyeAttractor.gevText(attractor.grade()),
                BTSFormat.f2(attractor.rate()),
                BTSFormat.f2(rhoMax)),
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.eye.p5.beam.tip1
                // # Hold rating %s. Flows larger than %s pass through.
                // # zh_CN 束流维持能力 %s。星系数超过 %s 的流会直接通过。
                "gtneverreset.beyond_the_stars.gui.eye.p5.beam.tip1",
                attractor.holdRating(),
                attractor.acceptLimit()),
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.eye.p5.beam.tip2
                // # Burst Control level s: %s
                // # zh_CN 脉冲控制仓信号强度 s 为 %s
                "gtneverreset.beyond_the_stars.gui.eye.p5.beam.tip2",
                attractor.level() < 0 ? BTSText.key(
                    // #tr gtneverreset.beyond_the_stars.gui.eye.p5.beam.unwiredlevel
                    // # Unwired (center 8)
                    // # zh_CN 未接线（中心值 8）
                    // #tr gtneverreset.beyond_the_stars.gui.eye.p5.beam.nolevel
                    // # None (center 8)
                    // # zh_CN 无信号（中心值 8）
                    attractor.unwired() ? "gtneverreset.beyond_the_stars.gui.eye.p5.beam.unwiredlevel"
                        : "gtneverreset.beyond_the_stars.gui.eye.p5.beam.nolevel")
                    : String.valueOf(attractor.level())),
            // #tr gtneverreset.beyond_the_stars.gui.eye.p5.beam.tip3
            // # Increase beam power when V rises.
            // # zh_CN V 升高时提高束流功率。
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.p5.beam.tip3"));
        if (attractor.beamFault()) {
            rows.note(
                BTSRows.ICON_WARN,
                BTSGuiKit.WARN,
                BTSText.lang(
                    // #tr gtneverreset.beyond_the_stars.gui.eye.p5.beam.fault
                    // # Beam idle while V rises: %s
                    // # zh_CN V 正在升高，束流未发射：%s
                    "gtneverreset.beyond_the_stars.gui.eye.p5.beam.fault",
                    attractor.idleReason()),
                // #tr gtneverreset.beyond_the_stars.gui.eye.p5.beam.fault.tip
                // # An idle beam drives V to Breach in about 50 s. The fourth Flow bit (8) is on.
                // # zh_CN 束流停射约 50 秒会使 V 进入破裂区间，星系流信号的第四位（值 8）已置位。
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.p5.beam.fault.tip"));
        } else if (attractor.unwired()) {
            rows.note(
                BTSRows.ICON_WARN,
                BTSGuiKit.WARN,
                // #tr gtneverreset.beyond_the_stars.gui.eye.p5.beam.unwired
                // # Beam unwired: firing at its center (open loop)
                // # zh_CN 束流控制未接线，按中心值开环发射
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.p5.beam.unwired"),
                // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.eye.p5.beam.unwired.tip
                // # Connect the V sensor (analog, window 30) or Galactic Flow bits 1 and 2 to the injector's Burst Control Hatch.
                // # zh_CN 将 V 传感器（模拟量，窗口 30）或星系流控制位 1、2 接到注入仓的脉冲控制仓。
                // @formatter:on
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.p5.beam.unwired.tip"));
        }
        final double stockSeconds = attractor.stockSeconds();
        rows.stat2(
            // #tr gtneverreset.beyond_the_stars.gui.eye.p5.pellets
            // # Pellets
            // # zh_CN 弹丸存量
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.p5.pellets"),
            BTSText.lit(
                (attractor.pelletsLow() ? "§e" : "") + attractor.stock()
                    + (Double.isFinite(stockSeconds) ? " (" + Math.round(stockSeconds) + " s)" : "")),
            // #tr gtneverreset.beyond_the_stars.gui.eye.p5.galaxies
            // # Galaxies held
            // # zh_CN 已捕获星系
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.p5.galaxies"),
            BTSText.lit(runtime.milestones().galaxies),
            // #tr gtneverreset.beyond_the_stars.gui.eye.p5.pellets.tip
            // # Pellets in stock for the active grade, with seconds of fire at the current rate.
            // # zh_CN 显示当前发射等级的弹丸库存，以及按当前速率可维持的秒数。
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.p5.pellets.tip"),
            // #tr gtneverreset.beyond_the_stars.gui.eye.p5.galaxies.tip
            // # Gains one per cycle at mean yield 1, plus the number captured from each flow.
            // # zh_CN 平均产量倍率为 1 时，每周期增加一个；捕获星系流时再增加对应数量。
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.p5.galaxies.tip"));
        rows.stat(
            // #tr gtneverreset.beyond_the_stars.gui.eye.p5.flow
            // # Galactic Flow
            // # zh_CN 星系流
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.p5.flow"),
            flowStatus(field),
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.eye.p5.flow.tip0
                // # Stay Stable for all %s s to capture every galaxy and gain %s L of Dark Matter per galaxy.
                // # zh_CN 全程保持稳定 %s 秒可捕获全部星系，每个星系产出 %s L 暗物质。
                "gtneverreset.beyond_the_stars.gui.eye.p5.flow.tip0",
                AttractorField.FLOW_DUR,
                (int) AttractorField.DM_CYCLE),
            attractor.lastFlow()
                .isEmpty() ? ""
                    : BTSText.lang(
                        // #tr gtneverreset.beyond_the_stars.gui.eye.p5.flow.last
                        // # Last: %s
                        // # zh_CN 上次：%s
                        "gtneverreset.beyond_the_stars.gui.eye.p5.flow.last",
                        attractor.lastFlow()));
    }

    private static String flowStatus(FieldState field) {
        final FieldState.Flow flow = field.flow;
        // #tr gtneverreset.beyond_the_stars.gui.eye.p5.flow.none
        // # None yet
        // # zh_CN 暂无星系流
        if (flow == null) return BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.p5.flow.none");
        if (flow.left > 0) return BTSText.lang(
            // #tr gtneverreset.beyond_the_stars.gui.eye.p5.flow.surge
            // # §e%s galaxies falling in, %s s left (%s s Stable)
            // # zh_CN §e%s 个星系正在内落，剩余 %s 秒（已稳定 %s 秒）
            "gtneverreset.beyond_the_stars.gui.eye.p5.flow.surge",
            flow.size,
            AttractorField.FLOW_DUR - flow.tau,
            flow.ok);
        final long until = Math.round(flow.next - field.t);
        // #tr gtneverreset.beyond_the_stars.gui.eye.p5.flow.next
        // # Next in about %s s
        // # zh_CN 下次约在 %s 秒后
        if (!flow.warned) return BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.p5.flow.next", until);
        return BTSText.lang(
            // #tr gtneverreset.beyond_the_stars.gui.eye.p5.flow.warned
            // # §e%s galaxies approach from the %s side in %s s
            // # zh_CN §e%s 个星系将在 %s 侧于 %s 秒后到达
            // #tr gtneverreset.beyond_the_stars.gui.eye.p5.flow.declined
            // # %s galaxies pass the %s side in %s s
            // # zh_CN %s 个星系将在 %s 侧于 %s 秒后通过
            flow.accepted ? "gtneverreset.beyond_the_stars.gui.eye.p5.flow.warned"
                : "gtneverreset.beyond_the_stars.gui.eye.p5.flow.declined",
            flow.size,
            BTSText.key(
                // #tr gtneverreset.beyond_the_stars.gui.eye.p5.side.high
                // # high
                // # zh_CN 高
                // #tr gtneverreset.beyond_the_stars.gui.eye.p5.side.low
                // # low
                // # zh_CN 低
                flow.sign > 0 ? "gtneverreset.beyond_the_stars.gui.eye.p5.side.high"
                    : "gtneverreset.beyond_the_stars.gui.eye.p5.side.low"),
            until);
    }

    private List<String> eventLines() {
        final List<String> out = new ArrayList<>();
        final EyeStarRuntime rt = rt();
        if (!rt.burning()) return out;
        final int c = rt.countdownSeconds();
        final EyeTransition tr = rt.transition();
        // #tr gtneverreset.beyond_the_stars.gui.eye.ev.collapse
        // # The magnetar collapses in %s s: time a purge onto it
        // # zh_CN 磁星将在 %s 秒后坍缩，届时可引导喷发抵消冲击
        if (tr instanceof MagnetarCollapse && c >= 0)
            out.add(BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.ev.collapse", c));
        if (tr instanceof GalacticMerger && c >= 0) {
            out.add(
                BTSText
                    // #tr gtneverreset.beyond_the_stars.gui.eye.ev.pass
                    // # Pericentre pass in %s s (%s): W ±12, P +5 for 5 s
                    // # zh_CN 将在 %s 秒后经过近心点（%s）：W ±12，P +5，持续 5 秒
                    .lang(
                        "gtneverreset.beyond_the_stars.gui.eye.ev.pass",
                        c,
                        ((GalacticMerger) tr).nextPassSign() < 0 ? "-" : "+"));
        }
        if (rt.crossingCountdown() >= 0) {
            // #tr gtneverreset.beyond_the_stars.gui.eye.ev.crossing
            // # Satellite crossing in %s s: hold Stable
            // # zh_CN 卫星将在 %s 秒后穿越，请保持稳定
            out.add(BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.ev.crossing", rt.crossingCountdown()));
        } else if (rt.crossingLeft() > 0) {
            // #tr gtneverreset.beyond_the_stars.gui.eye.ev.crossingleft
            // # Satellite crossing: %s s left
            // # zh_CN 卫星穿越剩余 %s 秒
            out.add(BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.ev.crossingleft", rt.crossingLeft()));
        }
        if (rt.mergerWarning() != 0) {
            out.add(
                BTSText.lang(
                    // #tr gtneverreset.beyond_the_stars.gui.eye.ev.merger
                    // # Minor merger in %s s (%s): W pushed, then the precession flips
                    // # zh_CN 将在 %s 秒后发生小规模合并（%s）：W 受冲击，随后进动反转
                    "gtneverreset.beyond_the_stars.gui.eye.ev.merger",
                    rt.mergerCountdown(),
                    rt.mergerWarning() < 0 ? "-" : "+"));
        }
        return out;
    }

    /**
     * True when a countdown row names the event the readout's warning is for: the collapse or pass countdown (the
     * transition's warning wins the readout) or the minor merger. A crossing alone never sets the warning.
     */
    private boolean warnNamedByEvents() {
        final EyeStarRuntime rt = rt();
        if (!rt.burning()) return false;
        final EyeTransition tr = rt.transition();
        if ((tr instanceof MagnetarCollapse || tr instanceof GalacticMerger) && rt.countdownSeconds() >= 0) return true;
        return rt.mergerWarning() != 0;
    }

    /** Planets mode's slots (one row, each slot in the tooltip), or the companions (T7+). */
    private void slotRows(BTSRows.Builder rows, StarDef star) {
        final EyeStarRuntime rt = rt();
        if (star.n() < 7) return;
        if (star.tier.planets()) {
            final List<String> lines = rt.slotLines();
            int running = 0;
            for (String l : lines) if (l.contains("%")) running++;
            final List<String> tip = new ArrayList<>();
            for (String l : lines) tip.add(BTSText.lit(l));
            if (rt.galaxy()
                // #tr gtneverreset.beyond_the_stars.gui.eye.slots.lost
                // # The last planet run lost parallels (the field left Stable)
                // # zh_CN 上次行星作业离开稳定区间，部分并行失效。
                .lastRunLost()) tip.add(BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.slots.lost"));
            rows.stat(
                // #tr gtneverreset.beyond_the_stars.gui.eye.slots
                // # Planets
                // # zh_CN 行星
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.slots"),
                BTSText.lit(running + "/" + lines.size() + "  " + BTSFormat.pct(rt.slotProgress())),
                tip.toArray(new String[0]));
            return;
        }
        rows.note(
            BTSRows.ICON_NONE,
            BTSGuiKit.DIM,
            // #tr gtneverreset.beyond_the_stars.gui.eye.companions
            // # Companions: %s
            // # zh_CN 伴星：%s
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.companions", rt.companionNames()),
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.eye.companions.tip
            // # Star charts in the slot bus burn beside the galaxy (latched at the next relight), each on its own upkeep.
            // # zh_CN 槽位总线中的星图会在下次点燃时成为伴星，并分别消耗维持用量。
            // @formatter:on
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.companions.tip"));
    }

    // --------------------------------------------------------------------------- IGNITING

    private void ignitingRows(BTSRows.Builder rows) {
        final double p = round1(rt().ignitionP());
        rows.gauge(
            "P",
            p,
            Double.NaN,
            StellarField.IGNITION_LIT,
            // #tr gtneverreset.beyond_the_stars.gui.eye.ignition.tip
            // # P %s: the protostar contracts, +1.5 a second; it lights at P -20.0
            // # zh_CN P 为 %s：原恒星收缩，P 每秒增加 1.5，在 P 达到 -20.0 时点燃。
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.ignition.tip", BTSFormat.signed(p)));
        final double frac = (p - StellarField.IGNITION_START)
            / (StellarField.IGNITION_LIT - StellarField.IGNITION_START);
        rows.bar(
            // #tr gtneverreset.beyond_the_stars.gui.eye.ignition
            // # Ignition
            // # zh_CN 点火
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.ignition"),
            frac,
            BTSText.lit(BTSFormat.pct(frac)),
            Grad.GOLD,
            null);
        rows.stat(
            // #tr gtneverreset.beyond_the_stars.gui.eye.lightsat
            // # Lights at P -20.0
            // # zh_CN 在 P = -20.0 时点燃
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.lightsat"),
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.eye.lightsin
                // # in ~%s s
                // # zh_CN 约 %s 秒后
                "gtneverreset.beyond_the_stars.gui.eye.lightsin",
                Math.max(0, Math.round((StellarField.IGNITION_LIT - p) / StellarField.IGNITION_RATE))));
        // #tr gtneverreset.beyond_the_stars.gui.eye.nooutput
        // # No output until it lights
        // # zh_CN 点燃后开始产出
        rows.note(BTSRows.ICON_NONE, BTSGuiKit.DIM, BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.nooutput"));
        lastRow(rows);
    }

    // ---------------------------------------------------------------------------- PENDING

    private void pendingRows(BTSRows.Builder rows) {
        final EyeStarRuntime rt = rt();
        gaugeRows(rows, Double.NaN);
        final int from = rt.star() == null ? rt.unlockedTier()
            : rt.star()
                .n();
        final BTSChecklist c = rt.transitionChecklist(from);
        rows.section(transitionTitle(from), c.countText());
        rows.checks(c);
        lastRow(rows);
    }

    /**
     * READY (P4, B-116): a lit magnetar or Triangulum with every condition of its galaxy transition met; Begin starts
     * it. The gauges, the bursts and the link, the countdown, then the Begin line (the conditions in its tooltip).
     */
    private void readyRows(BTSRows.Builder rows) {
        final EyeStarRuntime rt = rt();
        final StarDef star = rt.star();
        gaugeRows(rows, Double.NaN);
        if (star != null) galaxyRows(rows, star);
        final int from = star == null ? rt.unlockedTier() : star.n();
        final EyeTransition.Type type = EyeTransition.Type.leaving(from);
        final BTSChecklist c = rt.transitionChecklist(from);
        final List<String> tip = new ArrayList<>();
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.gui.eye.begin.tip
        // # Every condition is met: Begin starts it (the Galaxy panel, a Burst Control Hatch in Begin mode, Galaxy Transition bit 1, or OpenComputers beginTransition)
        // # zh_CN 条件已满足。可在星系面板、设为启动模式的脉冲控制仓、星系转变位 1 或 OpenComputers 中启动。
        // @formatter:on
        tip.add(BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.begin.tip"));
        for (BTSChecklist.CheckLine l : c.lines()) {
            tip.add(BTSText.cat(BTSText.lit(l.met() ? "§a+ §7" : "§c- §7"), l.label, BTSText.lit(": "), l.value));
        }
        weakQuasarRow(rows);
        rows.note(
            BTSRows.ICON_OK,
            BTSGuiKit.NOTE_BLUE,
            // #tr gtneverreset.beyond_the_stars.gui.eye.begin
            // # Begin: %s
            // # zh_CN 启动：%s
            BTSText.lang(
                "gtneverreset.beyond_the_stars.gui.eye.begin",
                type == null ? "?" : BTSText.key(type.localizationKey())),
            tip.toArray(new String[0]));
        lastRow(rows);
    }

    /**
     * B-118 "Warn, allow" (2026-10-13): a red row above Begin on a magnetar whose linked quasar cannot cancel the
     * collapse shock even with a purge at full flux (its peak under the countdown line's number). Begin stays enabled.
     */
    private void weakQuasarRow(BTSRows.Builder rows) {
        final EyeStarRuntime rt = rt();
        if (!rt.collapseQuasarWeak()) return;
        final double peak = rt.linkedQuasarPeak(), need = rt.collapseFullCancelBu();
        rows.check(
            BTSChecklist.State.BAD,
            // #tr gtneverreset.beyond_the_stars.gui.eye.chk.weakquasar
            // # Quasar peak
            // # zh_CN 类星体峰值
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.chk.weakquasar"),
            BTSText.lit(
                BTSFormat.euSci(peak * BTSFormat.EU_PER_BU) + " / "
                    + BTSFormat.euSci(need * BTSFormat.EU_PER_BU)
                    + " EU/t"),
            BTSChecklist.frac(peak, need),
            // #tr gtneverreset.beyond_the_stars.gui.eye.chk.weakquasar.tip0
            // # For the collapse: the linked quasar's peak %s, needed %s
            // # zh_CN 坍缩时连接的类星体峰值 %s，需求 %s
            BTSText.lang(
                "gtneverreset.beyond_the_stars.gui.eye.chk.weakquasar.tip0",
                BTSFormat.buEu(peak),
                BTSFormat.buEu(need)),
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.eye.chk.weakquasar.tip1
            // # The linked quasar's best: a purge at full flux, 3.5 x G0 x Y_q, all to the Eye. %s on the collapse second cancels the whole shock
            // # zh_CN 类星体最高供给为满通量喷发时的 3.5 × G0 × Y_q。坍缩瞬间向和谐之眼提供 %s 可完全抵消冲击。
            // @formatter:on
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.chk.weakquasar.tip1", BTSFormat.buEuShort(need)),
            BTSText.lang(
            // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.eye.chk.weakquasar.tip2
                // # At this peak the shock would land at P +%s of +%s (above +100 the collapse fails: the magnetar and its charge are lost, the core stays in escrow)
                // # zh_CN 按当前峰值，冲击会使 P 达到 +%s / +%s。超过 +100 时坍缩失败，磁星和装药消耗，核心留在托管中。
                // @formatter:on
                "gtneverreset.beyond_the_stars.gui.eye.chk.weakquasar.tip2",
                Math.round(rt.collapseShockAtPeak()),
                Math.round(rt.collapseShock() > 0 ? rt.collapseShock() : MagnetarCollapseOverlay.DEFAULT_SHOCK)),
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.eye.chk.weakquasar.tip3
            // # Begin still works. Grow the quasar first: f 1.0, spin it up, more coil tiers, or hold it Resonant (Y_q 1.5)
            // # zh_CN 仍可启动。可先提高类星体通量至 f 1.0、加快自旋、升级线圈或保持共振（Y_q 1.5）。
            // @formatter:on
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.chk.weakquasar.tip3"));
    }

    // ------------------------------------------------------------------------- TRANSITION

    private void transitionRows(BTSRows.Builder rows) {
        final EyeStarRuntime rt = rt();
        final EyeTransition tr = rt.transition();
        final double progress = Math.max(0, rt.transitionProgress());
        rows.bar(
            // #tr gtneverreset.beyond_the_stars.gui.eye.phase
            // # Phase
            // # zh_CN 阶段
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.phase"),
            progress,
            BTSText.lit(tr.phase() + "/" + tr.phases() + "  " + BTSFormat.pct(progress)),
            Grad.MAGENTA,
            null,
            rt.transitionLine(),
            // #tr gtneverreset.beyond_the_stars.gui.eye.phase.tip
            // # A wrench, soft mallet or another chart aborts it
            // # zh_CN 扳手、软锤或换入其他星图会中止当前阶段
            BTSText.cat(BTSText.lit("§7"), BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.phase.tip")));
        if (tr instanceof FirstCooling) {
            batchRows(rows, true);
            lastRow(rows);
            return;
        }
        final FieldReadout r = rt.lastReadout();
        if (tr instanceof CoreCollapse) {
            final CoreCollapse cc = (CoreCollapse) tr;
            rows.stat(
                // #tr gtneverreset.beyond_the_stars.gui.eye.coremass
                // # Core mass
                // # zh_CN 核心质量
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.coremass"),
                BTSText.lit(BTSFormat.f2(cc.co.Mc) + " / " + BTSFormat.f2(CollapseOverlay.MC_BOUNCE)));
        }
        gaugeRows(rows, Double.NaN);
        if (tr instanceof CoreCollapse && ((CoreCollapse) tr).co.phase == 1) bounceRows(rows);
        if (r != null && r.lit) {
            stabilityRow(rows, r);
            integrityRow(rows, r.I);
            yParallelRow(rows, r);
        }
        if (tr instanceof Infall && rt.star() != null) attractorRows(rows, rt.star());
        lastRow(rows);
    }

    /** Core Collapse, fast-forward: the bounce's prediction as checks (today only in the scanner). */
    private void bounceRows(BTSRows.Builder rows) {
        final double[] pred = rt().collapsePrediction();
        if (pred == null) return;
        final double st = pred[0], pAfter = pred[1], thAfter = pred[2];
        final boolean seed = pred[3] > 0;
        final double full = CollapseOverlay.MAX_ABSORB_POINTS * CollapseOverlay.SPACETIME_PER_POINT;
        // #tr gtneverreset.beyond_the_stars.gui.eye.bounce
        // # At the bounce
        // # zh_CN 反弹时
        rows.section(BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.bounce"), "");
        rows.check(
            st >= full ? BTSChecklist.State.OK : BTSChecklist.State.WARN,
            // #tr gtneverreset.beyond_the_stars.gui.eye.chk.stbuf
            // # SpaceTime buffered
            // # zh_CN 时空缓冲
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.chk.stbuf"),
            BTSText.lit(BTSFormat.litres(st) + " L"),
            BTSChecklist.frac(st, full),
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.eye.chk.stbuf.tip
                // # %s / %s L: each 1,000 L absorbs one point of the bounce (at most 90)
                // # zh_CN %s / %s L：每 1,000 L 抵消一次反弹的 1 点影响，最多抵消 90 点
                "gtneverreset.beyond_the_stars.gui.eye.chk.stbuf.tip",
                BTSFormat.exact((long) st),
                BTSFormat.exact((long) full)));
        final boolean safe = pAfter <= 100 && thAfter <= 100;
        rows.check(
            safe ? BTSChecklist.State.OK : BTSChecklist.State.BAD,
            // #tr gtneverreset.beyond_the_stars.gui.eye.chk.after
            // # After it: P / Θ
            // # zh_CN 反弹后的 P / Θ
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.chk.after"),
            safe ? BTSText.lit(BTSFormat.signed(pAfter) + " / " + BTSFormat.signed(thAfter))
                // #tr gtneverreset.beyond_the_stars.gui.eye.supernova
                // # SUPERNOVA
                // # zh_CN 超新星爆发
                : BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.supernova"),
            -1,
            // #tr gtneverreset.beyond_the_stars.gui.eye.chk.after.tip
            // # P and Θ the bounce would leave: %s / %s (above +100 is a supernova)
            // # zh_CN 反弹后的 P 和 Θ：%s / %s（超过 +100 会引发超新星爆发）
            BTSText.lang(
                "gtneverreset.beyond_the_stars.gui.eye.chk.after.tip",
                BTSFormat.signed(pAfter),
                BTSFormat.signed(thAfter)));
        rows.check(
            seed ? BTSChecklist.State.OK : BTSChecklist.State.BAD,
            // #tr gtneverreset.beyond_the_stars.gui.eye.chk.hsmseed
            // # HSM seed
            // # zh_CN 超致密恒星混合物种子
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.chk.hsmseed"),
            BTSText.lit(BTSFormat.exact((long) CollapseOverlay.HSM_SEED) + " L"),
            -1,
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.eye.chk.hsmseed.tip
            // # 5,000 L of Hyperdense Stellar Mixture buffered for the bounce (without it: a supernova)
            // # zh_CN 为反弹预留 5,000 L 超致密恒星混合物，否则会引发超新星爆发
            // @formatter:on
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.chk.hsmseed.tip"));
    }

    // ------------------------------------------------------------------------- COOLING / IDLE

    private void batchRows(BTSRows.Builder rows, boolean firstCooling) {
        final EyeStarRuntime rt = rt();
        final FieldReadout r = rt.lastReadout();
        final double eyeT = rt.batchEyeSeconds();
        final double frac = eyeT / StellarField.BATCH_SECONDS;
        rows.bar(
            // #tr gtneverreset.beyond_the_stars.gui.eye.batch
            // # Batch
            // # zh_CN 批次
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.batch"),
            frac,
            BTSText.lit(BTSFormat.pct(frac)),
            Grad.CYAN,
            null,
            // #tr gtneverreset.beyond_the_stars.gui.eye.batch.tip
            // # Batch %s / 7,200 Eye-s
            // # zh_CN 批次进度 %s / 7,200 机器秒
            BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.batch.tip", BTSFormat.exact(Math.round(eyeT))));
        final double sp = rt.batchSetpoint();
        if (!Double.isNaN(sp)) {
            rows.stat(
                // #tr gtneverreset.beyond_the_stars.gui.eye.setpoint
                // # Setpoint Θ
                // # zh_CN 设定点 Θ
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.setpoint"),
                Math.abs(sp) <= BTSGuiKit.ZONE_EDGE[0] ? BTSText
                    // #tr gtneverreset.beyond_the_stars.gui.eye.plateau
                    // # plateau now
                    // # zh_CN 已进入平台期
                    .cat(
                        BTSText.lit(BTSFormat.signed(sp) + "  §e"),
                        BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.plateau"))
                    : BTSText.lit(BTSFormat.signed(sp)),
                // #tr gtneverreset.beyond_the_stars.gui.eye.setpoint.tip
                // # The cooling setpoint now: hold Θ on it
                // # zh_CN 当前冷却设定点，请让 Θ 保持在该值附近。
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.setpoint.tip"));
        }
        if (r != null && r.lit) {
            final double c = Double.isNaN(sp) ? Double.NaN : round1(sp);
            rows.gauge(
                StellarField.GAUGE_SYM[StellarField.TH],
                round1(r.x(StellarField.TH)),
                c,
                Double.NaN,
                gaugeTip(StellarField.TH, r.x(StellarField.TH), c));
            rows.gauge(
                StellarField.GAUGE_SYM[StellarField.P],
                round1(r.x(StellarField.P)),
                Double.NaN,
                Double.NaN,
                gaugeTip(StellarField.P, r.x(StellarField.P), Double.NaN));
            integrityRow(rows, r.I);
        }
        final double meanY = rt.batchMeanY();
        final String mean = Double.isNaN(meanY) ? "-" : BTSFormat.f2(meanY);
        if (firstCooling) {
            final boolean good = !Double.isNaN(meanY) && meanY >= FirstCooling.MEAN_Y;
            rows.stat2(
                // #tr gtneverreset.beyond_the_stars.gui.eye.meany
                // # Mean Y
                // # zh_CN 平均 Y
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.meany"),
                BTSText.lit((good ? "§a" : "§c") + mean),
                // #tr gtneverreset.beyond_the_stars.gui.eye.need
                // # Need
                // # zh_CN 需求
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.need"),
                BTSText.lit(BTSFormat.f2(FirstCooling.MEAN_Y)),
                // #tr gtneverreset.beyond_the_stars.gui.eye.meany.tip
                // # The First Cooling needs a mean Y of 0.90 or more and no fracture.
                // # zh_CN 首次冷却需平均 Y 至少为 0.90，且全程无破裂。
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.meany.tip"));
        } else {
            rows.stat(BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.meany"), BTSText.lit(mean));
        }
        if (r != null && r.lit) warnRow(rows, r);
    }

    private void idleRows(BTSRows.Builder rows) {
        final EyeStarRuntime rt = rt();
        if (rt.unlockedTier() >= 5) {
            nextBatchRows(rows);
        } else {
            final BTSChecklist c = rt.transitionChecklist(4);
            rows.section(transitionTitle(4), c.countText());
            rows.checks(c);
        }
        lastRow(rows);
    }

    /** The T5 batch conditions, from the runtime's own test ({@link EyeStarRuntime#batchChecklist}). */
    private void nextBatchRows(BTSRows.Builder rows) {
        // #tr gtneverreset.beyond_the_stars.gui.eye.nextbatch
        // # Next batch
        // # zh_CN 下一批次
        rows.section(BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.nextbatch"), "");
        rows.checks(rt().batchChecklist());
    }

    // ------------------------------------------------------------------------------- DARK

    private void darkRows(BTSRows.Builder rows) {
        final EyeStarRuntime rt = rt();
        final String lost = rt.lastFailure();
        if (lost != null && !lost.isEmpty()) {
            // #tr gtneverreset.beyond_the_stars.gui.kit.lost
            // # Lost: %s
            // # zh_CN 已失效：%s
            rows.note(
                BTSRows.ICON_BAD,
                BTSGuiKit.BAD,
                BTSText.cat(BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.lost", ""), lost));
        }
        final StarDef want = want();
        final int n = want == null ? 0 : want.n();
        // D-54: a lost T4, T7 or T8 relights at the base of its band from a new charge
        final StarDef base = rt.baseRelightFor(want);
        if (base != null) {
            // #tr gtneverreset.beyond_the_stars.gui.eye.sec.base
            // # %s relights at T%s, the base of its band
            // # zh_CN %s在所在结构环的最低等级 T%s 重新点燃
            rows.section(BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.sec.base", base.name, base.n()), "");
            rows.checks(rt.baseRelightChecklist(base));
            rows.para(BTSText.lang(
            // @formatter:off
                    // #tr gtneverreset.beyond_the_stars.gui.eye.base.same
                    // # A lost star relights at the base tier of its band from a new charge. Milestones, unlocked tiers and the escrowed core are kept.
                    // # zh_CN 失效的恒星可用新装药在所在结构环的最低等级复燃。保留里程碑、已解锁等级和托管核心。
                    // #tr gtneverreset.beyond_the_stars.gui.eye.base.climb
                    // # Then each transition above it re-runs toward %s on its Begin signal, with no core and no milestones for a tier already unlocked.
                    // # zh_CN 发出启动信号，逐次完成转变直至%s。已解锁的等级无需再次提供核心或达成里程碑。
                    // @formatter:on
                base == want ? "gtneverreset.beyond_the_stars.gui.eye.base.same"
                    : "gtneverreset.beyond_the_stars.gui.eye.base.climb",
                BTSText.key(want.localizationKey())), BTSGuiKit.DIM);
            lastRow(rows);
            return;
        }
        final StarDef lights = n >= 1 && n <= 4 ? rt.ignitableFor(want) : null;
        if (lights == want && n >= 1 && n <= 3) {
            // #tr gtneverreset.beyond_the_stars.gui.eye.sec.light
            // # %s lights when all are met
            // # zh_CN 满足以下条件即可点燃%s
            rows.section(
                BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.sec.light", BTSText.key(want.localizationKey())),
                "");
            rows.checks(rt.ignitionChecklist(want));
        } else if (n >= 1 && n <= 4) {
            // QA-A02: the chart one tier above the unlocked one (and T4's Neutron Star chart) relights the star below
            final StarDef progenitor = lights;
            if (progenitor != null) {
                // #tr gtneverreset.beyond_the_stars.gui.eye.sec.relight
                // # %s relights to run the next transition
                // # zh_CN 重新点燃%s后可启动下一次转变
                rows.section(
                    BTSText.lang(
                        "gtneverreset.beyond_the_stars.gui.eye.sec.relight",
                        BTSText.key(progenitor.localizationKey())),
                    "");
                rows.checks(rt.ignitionChecklist(progenitor));
            } else {
                final StarDef arcturus = StarDef.ofTier(3);
                // #tr gtneverreset.beyond_the_stars.gui.eye.sec.remnant
                // # The neutron star
                // # zh_CN 中子星
                rows.section(BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.sec.remnant"), "");
                rows.check(
                    BTSChecklist.State.BAD,
                    // #tr gtneverreset.beyond_the_stars.gui.eye.chk.progenitor
                    // # %s lit (T3)
                    // # zh_CN %s已点燃（T3）
                    BTSText.lang(
                        "gtneverreset.beyond_the_stars.gui.eye.chk.progenitor",
                        arcturus == null ? "T3" : BTSText.key(arcturus.localizationKey())),
                    BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.dark"),
                    -1);
                rows.para(BTSText.lang(RESULT + "star_remnant"), BTSGuiKit.DIM);
            }
        } else if (n == 5) {
            if (rt.unlockedTier() >= 5) {
                nextBatchRows(rows);
            } else {
                final BTSChecklist c = rt.transitionChecklist(4);
                rows.section(transitionTitle(4), c.countText());
                rows.checks(c);
            }
        } else if (n >= 6) {
            // T6: the Magnetar Merger from Sirius B; T7 / T8 (P4): the Magnetar Collapse / Galactic Merger
            final BTSChecklist c = rt.transitionChecklist(n - 1);
            rows.section(transitionTitle(n - 1), c.countText());
            rows.checks(c);
        }
        lastRow(rows);
    }

    // ================================================================================= Info page

    @Override
    protected void addInfoRows(BTSRows.Builder rows) {
        final int u = rt().unlockedTier();
        rows.para(BTSText.lang(
        // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.eye.info.tier
                // # §eTIER §7T%s: unlocked T%s, bands T%s, compression T%s. Every compression generator must be tier N or higher.
                // # zh_CN §e等级 §7T%s：已解锁 T%s，结构 T%s，压缩场 T%s。所有压缩场发生器均须达到 N 级。
                // @formatter:on
            "gtneverreset.beyond_the_stars.gui.eye.info.tier",
            multiblock.installedTier(),
            u,
            multiblock.structureTier(),
            multiblock.compressionTier()), BTSGuiKit.VALUE);
        for (String k : new String[] { "light", "run", "zones", "lock", "dial", "feed", "rig" }) {
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.gui.eye.info.light
            // # §eLIGHT IT §7A Stellar Ignition Charge in a plinth input bus, 10 cycles of upkeep in the buffers and 10 cycles of EU in the wireless network. The protostar contracts for about 40 seconds, then lights.
            // # zh_CN §e点火 §7将恒星点火装药放入底座输入总线。缓冲流体和无线电网均需备足 10 个维持周期的用量。原恒星收缩约 40 秒后点燃。
            // #tr gtneverreset.beyond_the_stars.gui.eye.info.run
            // # §eRUN §7Every 60 s cycle the star burns its upkeep and EU. Upkeep is paid in full in every zone; a bad zone only cuts the yield.
            // # zh_CN §e运行 §7恒星每 60 秒消耗一次维持流体和电力。各稳定区间的消耗相同，偏离稳定区间会减少产量。
            // #tr gtneverreset.beyond_the_stars.gui.eye.info.zones
            // # §eZONES §7Resonant ±10 x1.25, Stable ±40 x1.00, Strained ±70 x0.50, Critical ±100 no yield, Breach: the star is lost. Integrity 0 also loses it.
            // # zh_CN §e稳定区间 §7共振 ±10 ×1.25，稳定 ±40 ×1.00，紧张 ±70 ×0.50，临界 ±100 无产出。破裂或完整度降到 0 时恒星失效。
            // #tr gtneverreset.beyond_the_stars.gui.eye.info.lock
            // # §eLOCK §7Hold Resonant for 600 seconds in a row: yield x1.5 until the streak breaks.
            // # zh_CN §e谐波锁定 §7连续共振 600 秒，产量 ×1.5，直至连续共振中断。
            // #tr gtneverreset.beyond_the_stars.gui.eye.info.dial
            // # §eDIAL §7Each +0.25 costs 10 x 2^(N-1) L/s of Tachyon Rich Temporal Fluid. Cap 1 + 0.25 x (Time Dilation tier - N). − / + steps it (right-click: four steps); the screwdriver too.
            // # zh_CN §e时钟 §7每提高 0.25 消耗 10 × 2^(N-1) L/s 富快子时间流体。上限为 1 + 0.25 ×（时间膨胀发生器等级 - N）。通过 −／+ 或螺丝刀调节，右键每次调整四档。
            // #tr gtneverreset.beyond_the_stars.gui.eye.info.feed
            // # §eFEED §7(T4) Each litre of HSM fed makes 3.6864 L of White Dwarf Matter x mean Y x r.
            // # zh_CN §e供给 §7T4 每供给 1 L 超致密恒星混合物可产出 3.6864 L 白矮星物质 × 平均 Y × r。
            // #tr gtneverreset.beyond_the_stars.gui.eye.info.rig
            // # §eAUTOMATE §7A sensor past its threshold, then redstone, then a Fluid Regulator cover or an export bus with a redstone card, into a plain input hatch in a Field socket. Two sensors per two-sided gauge.
            // # zh_CN §e自动化 §7传感仓超过阈值时发出红石信号。用流体调节器覆盖板或装红石卡的输出总线，将调节流体送进场接口的普通输入仓。每个双向仪表需要两个传感器。
            // @formatter:on
            rows.para(BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.info." + k), BTSGuiKit.VALUE);
        }
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.gui.eye.info.galaxy
        // # §eGALAXY §7A Quasar Engine feeds the Eye through GRB Receptor Ports from T6. The Galaxy panel starts ready transitions and switches the T7 and T8 operating mode.
        // # zh_CN §e星系 §7从 T6 开始，类星体引擎经伽马射线暴接收端口为和谐之眼提供脉冲。用星系面板启动已就绪的转变，或切换 T7、T8 的运行模式。
        // @formatter:on
        if (u >= 6) rows.para(BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.info.galaxy"), BTSGuiKit.VALUE);
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.gui.eye.info.attractor
        // # §eGREAT ATTRACTOR §7Feed the Pellet Injector Hatch, wire its Burst Control Hatch and use the beam to control infall V. Stay Stable through Galactic Flow to capture galaxies and gain Attractor Dark Matter.
        // # zh_CN §e巨引源 §7向弹丸注入仓供给弹丸，连接脉冲控制仓，用束流控制内落 V。在星系流期间保持稳定可捕获星系并获得巨引源暗物质。
        // @formatter:on
        if (u >= 8) rows.para(BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.info.attractor"), BTSGuiKit.VALUE);
        if (u < EyeOfHarmonyController.MAX_TIER) {
            rows.para(
                BTSText.lang(
                    // #tr gtneverreset.beyond_the_stars.gui.eye.info.next
                    // # §eNEXT §7%s
                    // # zh_CN §e下一步 §7%s
                    "gtneverreset.beyond_the_stars.gui.eye.info.next",
                    // @formatter:off
                    // #tr gtneverreset.beyond_the_stars.gui.eye.info.next.2
                    // # T2: Sol's milestones, the Stellar Mass Core, the Mass Infusion
                    // # zh_CN T2：完成太阳的里程碑，提供恒星质量核心，进行质量注入
                    // #tr gtneverreset.beyond_the_stars.gui.eye.info.next.3
                    // # T3: Sirius A's milestones, the Shell-Burning Core, the Shell Ignition
                    // # zh_CN T3：完成天狼星 A 的里程碑，提供壳层燃烧核心，进行壳层点火
                    // #tr gtneverreset.beyond_the_stars.gui.eye.info.next.4
                    // # T4: Arcturus's milestones, the Galactic Upgrade Core, the Core Collapse
                    // # zh_CN T4：完成大角星的里程碑，提供银河升级核心，进行核心坍缩
                    // #tr gtneverreset.beyond_the_stars.gui.eye.info.next.5
                    // # T5: the neutron star's milestones, the Subspace Cooling Core, the First Cooling
                    // # zh_CN T5：完成中子星的里程碑，提供亚空间冷却核心，进行首次冷却
                    // #tr gtneverreset.beyond_the_stars.gui.eye.info.next.6
                    // # T6: Sirius B's milestones, the Magnetar Seed Core, the Magnetar Merger
                    // # zh_CN T6：完成天狼星 B 的里程碑，提供磁星种子核心，进行磁星合并
                    // #tr gtneverreset.beyond_the_stars.gui.eye.info.next.7
                    // # T7: the magnetar's milestones and the Stability Link, the Intergalactic Upgrade Core, the Magnetar Collapse
                    // # zh_CN T7：完成磁星的里程碑并保持稳定链路，提供星系际升级核心，进行磁星坍缩
                    // #tr gtneverreset.beyond_the_stars.gui.eye.info.next.8
                    // # T8: Triangulum's milestones and the Heavy Link, the Supermassive Seed Core, the Galactic Merger
                    // # zh_CN T8：完成三角座星系的里程碑并保持重载链路，提供超大质量种子核心，进行星系合并
                    // #tr gtneverreset.beyond_the_stars.gui.eye.info.next.9
                    // # T9: the Milky Way's milestones and the Deep Link, the Attractor Seed Core, the Infall
                    // # zh_CN T9：完成银河系的里程碑并保持深空链路，提供巨引源种子核心，启动星系内落
                    // @formatter:on
                    BTSText.key("gtneverreset.beyond_the_stars.gui.eye.info.next." + (u + 1))),
                BTSGuiKit.VALUE);
        }
    }

    // ================================================================================ gap row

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

    /** Dial and (T4 only) Feed: − / + (right-click: four steps), the setpoint in a dark box (spec §5.1.2). */
    @Override
    protected Flow createLeftPanelGapRow(ModularPanel parent, PanelSyncManager syncManager) {
        final DoubleSyncValue dial = syncManager.findSyncHandler("eyeDial", DoubleSyncValue.class);
        final DoubleSyncValue feed = syncManager.findSyncHandler("eyeFeed", DoubleSyncValue.class);
        final DoubleSyncValue paid = syncManager.findSyncHandler("eyeDialPaid", DoubleSyncValue.class);
        final DoubleSyncValue cap = syncManager.findSyncHandler("eyeDialMax", DoubleSyncValue.class);
        final DoubleSyncValue fed = syncManager.findSyncHandler("eyeFeedActual", DoubleSyncValue.class);
        final BooleanSyncValue feedOn = syncManager.findSyncHandler("eyeFeedOn", BooleanSyncValue.class);
        final Flow dialStepper = BTSGuiKit.stepper(
            // #tr gtneverreset.beyond_the_stars.gui.eye.dial
            // # Dial
            // # zh_CN 时钟
            "gtneverreset.beyond_the_stars.gui.eye.dial",
            dial,
            EyeStarRuntime.DIAL_STEP,
            1,
            EyeStarRuntime.DIAL_MAX,
            4,
            "%.2f",
            24,
            t -> {
                // #tr gtneverreset.beyond_the_stars.gui.eye.dial.tip1
                // # Time dial setpoint, 1.00 - 3.00
                // # zh_CN 时间倍率设定范围 1.00–3.00
                // #tr gtneverreset.beyond_the_stars.gui.eye.dial.tip2
                // # §7Each +0.25 runs the star faster and costs
                // # zh_CN §7每提升 0.25 会加快恒星运行，并额外消耗
                // #tr gtneverreset.beyond_the_stars.gui.eye.dial.tip3
                // # §710 x 2^(N-1) L/s of Tachyon Rich Temporal Fluid
                // # zh_CN §710 × 2^(N-1) L/s 富快子时间流体
                // #tr gtneverreset.beyond_the_stars.gui.eye.dial.tip4
                // # §7from the Field sockets. Capped by the Time
                // # zh_CN §7流体由场接口供给。上限由时间膨胀
                // #tr gtneverreset.beyond_the_stars.gui.eye.dial.tip5
                // # §7Dilation generators: 1 + 0.25 x (tier - N).
                // # zh_CN §7发生器决定：1 + 0.25 ×（等级 - N）。
                for (int i = 1; i <= 5; i++) t.addLine(tr("gtneverreset.beyond_the_stars.gui.eye.dial.tip" + i));
                t.addLine(
                    EnumChatFormatting.GRAY + tr(
                        // #tr gtneverreset.beyond_the_stars.gui.eye.dialtip
                        // # Set %s, running %s (cap %s)
                        // # zh_CN 设定 %s，实际 %s（上限 %s）
                        "gtneverreset.beyond_the_stars.gui.eye.dialtip",
                        BTSFormat.f2(dial.getDoubleValue()),
                        BTSFormat.f2(paid.getDoubleValue()),
                        BTSFormat.f2(cap.getDoubleValue())));
            },
            // #tr gtneverreset.beyond_the_stars.gui.eye.dial.minus
            // # Time dial -0.25 (right-click: -1.00)
            // # zh_CN 时间倍率 -0.25（右键 -1.00）
            tr("gtneverreset.beyond_the_stars.gui.eye.dial.minus"),
            // #tr gtneverreset.beyond_the_stars.gui.eye.dial.plus
            // # Time dial +0.25 (right-click: +1.00)
            // # zh_CN 时间倍率 +0.25（右键 +1.00）
            tr("gtneverreset.beyond_the_stars.gui.eye.dial.plus"),
            // #tr gtneverreset.beyond_the_stars.gui.eye.dial.screwdriver
            // # The screwdriver steps it too.
            // # zh_CN 也可用螺丝刀调整。
            tr("gtneverreset.beyond_the_stars.gui.eye.dial.screwdriver"));
        final Flow feedStepper = BTSGuiKit.stepper(
            // #tr gtneverreset.beyond_the_stars.gui.eye.feed
            // # Feed
            // # zh_CN 供给
            "gtneverreset.beyond_the_stars.gui.eye.feed",
            feed,
            EyeStarRuntime.FEED_STEP,
            0,
            EyeStarRuntime.FEED_MAX,
            4,
            "%.2f",
            24,
            t -> {
                // #tr gtneverreset.beyond_the_stars.gui.eye.feed.tip1
                // # T4 neutron star: HSM feed setpoint, L/s per parallel (0 - 1.5)
                // # zh_CN T4 中子星：超致密恒星混合物供给设定，单位为每并行 L/s（0–1.5）
                // #tr gtneverreset.beyond_the_stars.gui.eye.feed.tip2
                // # §7Each litre of Hyperdense Stellar Mixture fed makes
                // # zh_CN §7每供给一升超致密恒星混合物可产出
                // #tr gtneverreset.beyond_the_stars.gui.eye.feed.tip3
                // # §73.6864 L of White Dwarf Matter x mean Y x r.
                // # zh_CN §73.6864 L 白矮星物质 × 平均 Y × r。
                // #tr gtneverreset.beyond_the_stars.gui.eye.feed.tip4
                // # §7Other stars ignore it.
                // # zh_CN §7该供给只对中子星生效。
                for (int i = 1; i <= 4; i++) t.addLine(tr("gtneverreset.beyond_the_stars.gui.eye.feed.tip" + i));
                t.addLine(
                    EnumChatFormatting.GRAY + tr(
                        // #tr gtneverreset.beyond_the_stars.gui.eye.feedtip
                        // # Fed %s / %s L/s
                        // # zh_CN 已供给 %s / %s L/s
                        "gtneverreset.beyond_the_stars.gui.eye.feedtip",
                        String.format(Locale.ROOT, "%.3f", fed.getDoubleValue()),
                        String.format(Locale.ROOT, "%.3f", feed.getDoubleValue())));
            },
            // #tr gtneverreset.beyond_the_stars.gui.eye.feed.minus
            // # HSM feed -0.1 L/s (right-click: -0.4)
            // # zh_CN 超致密恒星混合物供给 -0.1 L/s（右键 -0.4）
            tr("gtneverreset.beyond_the_stars.gui.eye.feed.minus"),
            // #tr gtneverreset.beyond_the_stars.gui.eye.feed.plus
            // # HSM feed +0.1 L/s (right-click: +0.4)
            // # zh_CN 超致密恒星混合物供给 +0.1 L/s（右键 +0.4）
            tr("gtneverreset.beyond_the_stars.gui.eye.feed.plus"),
            // #tr gtneverreset.beyond_the_stars.gui.eye.feed.screwdriver
            // # Sneak-screwdriver steps it too.
            // # zh_CN 也可潜行使用螺丝刀调整。
            tr("gtneverreset.beyond_the_stars.gui.eye.feed.screwdriver"));
        feedStepper.marginLeft(4)
            .setEnabledIf(w -> feedOn.getBoolValue());
        return super.createLeftPanelGapRow(parent, syncManager).collapseDisabledChild()
            .crossAxisAlignment(Alignment.CrossAxis.CENTER)
            .child(dialStepper)
            .child(feedStepper);
    }

    private static String tr(String key, Object... args) {
        return BTSText.resolve(BTSText.lang(key, args));
    }

    /**
     * Right of the gap row, on screen left to right: [Galaxy] [Field] [i] (no power panel on the Eye, Q2). The Galaxy
     * panel (P4) is for T7 / T8; on a lower Eye it says what it is for.
     */
    @Override
    protected void addRightButtons(Flow row, ModularPanel parent, PanelSyncManager syncManager) {
        final IPanelHandler fieldPanel = syncManager
            .syncedPanel("eyeFieldPanel", true, (sub, handler) -> buildFieldPanel(syncManager, parent));
        final IPanelHandler galaxyPanel = syncManager
            .syncedPanel("eyeGalaxyPanel", true, (sub, handler) -> buildGalaxyPanel(syncManager, parent));
        row.child(
            BTSGuiKit.panelButton(
                GTGuiTextures.OVERLAY_BUTTON_MACHINEMODE_SINGULARITY,
                galaxyPanel,
                // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.button
                // # Galaxy (T7–T9): mode, Begin and slots
                // # zh_CN 星系（T7–T9）：模式、启动和槽位
                // # zh_CN 星系（T7／T8）：模式、启动和槽位
                "gtneverreset.beyond_the_stars.gui.eye.galaxy.button"));
        row.child(
            BTSGuiKit.panelButton(
                GTGuiTextures.TT_OVERLAY_BUTTON_STATISTICS,
                fieldPanel,
                // #tr gtneverreset.beyond_the_stars.gui.eye.field.button
                // # Field: zones, sockets, sensors, trims
                // # zh_CN 稳定场：区间、接口、传感器和调节流体
                "gtneverreset.beyond_the_stars.gui.eye.field.button"));
    }

    @Override
    protected void renderTooltip(RichTooltip t) {
        // #tr gtneverreset.beyond_the_stars.gui.eye.render.tip1
        // # Centre render on / off (this Eye)
        // # zh_CN 切换此和谐之眼的中心渲染
        t.addLine(tr("gtneverreset.beyond_the_stars.gui.eye.render.tip1"));
        // #tr gtneverreset.beyond_the_stars.gui.eye.render.tip2
        // # Shows the active star or galaxy at the center of the Eye.
        // # zh_CN 显示和谐之眼中心正在运行的恒星或星系。
        t.addLine(EnumChatFormatting.GRAY + tr("gtneverreset.beyond_the_stars.gui.eye.render.tip2"));
        t.addLine(
            EnumChatFormatting.GRAY + tr(
                // #tr gtneverreset.beyond_the_stars.gui.eye.render.tip3
                // # The config (eyeRenderCentre) can turn it off everywhere.
                // # zh_CN 可通过配置项 eyeRenderCentre 全局关闭渲染。
                BeyondTheStarsClientConfig.eyeRenderCentre ? "gtneverreset.beyond_the_stars.gui.eye.render.tip3"
                // @formatter:off
                    // #tr gtneverreset.beyond_the_stars.gui.eye.render.tip3off
                    // # The config (eyeRenderCentre) turns it off everywhere: it is OFF in your config.
                    // # zh_CN 配置项 eyeRenderCentre 当前关闭，全局禁用中心渲染。
                    // @formatter:on
                    : "gtneverreset.beyond_the_stars.gui.eye.render.tip3off"));
    }

    // ============================================================================== field panel

    /** "live\u0002refused\u0002sensors" (server). */
    private String socketLine() {
        return multiblock.fieldHatchCount() + "\u0002"
            + multiblock.rejectedFieldHatchCount()
            + "\u0002"
            + multiblock.sensorHatchCount();
    }

    /** One line per live sensor: "condition\u0002output" (server). */
    private String sensorLines() {
        final StringBuilder sb = new StringBuilder();
        for (BeyondStellarFieldSensorHatch s : multiblock.sensorHatches()) {
            if (s == null || !s.isValid()) continue;
            String line = s.statusLine();
            final int cut = line.lastIndexOf(", out ");
            if (cut >= 0) line = line.substring(0, cut);
            if (sb.length() > 0) sb.append('\n');
            sb.append(BTSText.lit(line))
                .append('\u0002')
                .append(s.currentOutput());
        }
        return sb.toString();
    }

    /** One line per trim drained this second: "name\u0002litres" (server). */
    private String trimLines() {
        final StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, Long> e : rt().lastTrimsByName()
            .entrySet()) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(BTSText.lit(e.getKey()))
                .append('\u0002')
                .append(e.getValue());
        }
        return sb.toString();
    }

    /** B-115: one line per buffer held or pulled: name, held, cap (-1: not pulled), 0x02-separated (server). */
    private String intakeLines() {
        final StringBuilder sb = new StringBuilder();
        for (EyeOfHarmonyController.IntakeRow r : multiblock.intakeRows()) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(r.text)
                .append((char) 2)
                .append(r.held)
                .append((char) 2)
                .append(r.cap);
        }
        return sb.toString();
    }

    /** Bench: the Galaxy panel's text lines as the client would draw them (server side, colour codes stripped). */
    public List<String> benchGalaxyPanel() {
        final List<String> out = new ArrayList<>();
        for (String l : galaxyPanelText().split("\n")) {
            if (!l.isEmpty()) out.add(
                "  " + BTSText.resolve(l)
                    .replaceAll("§.", ""));
        }
        return out;
    }

    /** The Galaxy panel's body: the slots or companions, the next transition's state, the test fire (server). */
    private String galaxyPanelText() {
        final EyeStarRuntime rt = rt();
        final StringBuilder sb = new StringBuilder();
        for (String l : rt.slotLines()) sb.append(BTSText.lit(l))
            .append('\n');
        if (rt.mode() == EyeGalaxy.Mode.GALAXY) {
            sb.append(BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.companions", rt.companionNames()))
                .append('\n');
        }
        final StarDef star = rt.star();
        if (star != null && star.n() >= 6
            && star.n() < EyeOfHarmonyController.MAX_TIER
            && rt.state() == EyeStarRuntime.StarState.PENDING) {
            final List<String> miss = rt.missing(star.n());
            sb.append(
                miss.isEmpty()
                    // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.ready
                    // # READY: Begin starts the %s
                    // # zh_CN 已就绪，点击启动即可开始%s
                    ? BTSText.lang(
                        "gtneverreset.beyond_the_stars.gui.eye.galaxy.ready",
                        EyeTransition.Type.leaving(star.n()).title)
                    // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.waits
                    // # Waits for: %s
                    // # zh_CN 等待：%s
                    : BTSText.lang("gtneverreset.beyond_the_stars.gui.eye.galaxy.waits", miss.get(0)))
                .append('\n');
            // B-118 "Warn, allow": the linked quasar's peak is under what cancels the collapse shock (red, Begin works)
            if (rt.collapseQuasarWeak()) {
                sb.append(
                    BTSText.cat(
                        BTSText.lit("§c"),
                        BTSText.lang(
                            // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.weakquasar
                            // # Quasar too weak: peak %s of %s for the collapse
                            // # zh_CN 类星体供给不足：坍缩需 %s／%s 峰值通量
                            "gtneverreset.beyond_the_stars.gui.eye.galaxy.weakquasar",
                            BTSFormat.fmt1(rt.linkedQuasarPeak()),
                            BTSFormat.buEuShort(rt.collapseFullCancelBu()))))
                    .append('\n');
            }
        }
        if (rt.testFireWanted()) {
            final int tier = star == null ? 0 : star.n();
            sb.append(BTSText.lang(switch (tier) {
                // @formatter:off
                    // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.testfire8
                    // # Deep Link test fire wanted. Direct J1 to the Eye, route bursts to the collar ports and fire the pellet beam.
                    // # zh_CN 等待深空链路试射：将 J1 发往和谐之眼，向准直环端口分流并发射弹丸束流。
                    // @formatter:on
                case 8 -> "gtneverreset.beyond_the_stars.gui.eye.galaxy.testfire8";
                // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.testfire7
                // # Link test fire wanted: J1 all to the Eye, J3 75 %% to the halo
                // # zh_CN 等待链路试射：J1 全部发往和谐之眼，J3 的 75%% 发往星晕
                case 7 -> "gtneverreset.beyond_the_stars.gui.eye.galaxy.testfire7";
                // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.testfire
                // # Link test fire wanted: J1 all to the Eye
                // # zh_CN 等待链路试射：J1 全部发往和谐之眼
                default -> "gtneverreset.beyond_the_stars.gui.eye.galaxy.testfire";
            }))
                .append('\n');
        } else {
            final String note = rt.heavyTestFireNote();
            if (!note.isEmpty()) sb.append(BTSText.lit(note))
                .append('\n');
        }
        return sb.toString();
    }

    /** B-120: the buffer rows the Field panel has no room for (0: all shown). */
    private static int intakeOverflow(String s) {
        if (s == null || s.isEmpty()) return 0;
        return Math.max(0, s.split("\n", -1).length - INTAKE_ROWS);
    }

    private static String[] part(String s, int line, int field) {
        if (s == null || s.isEmpty()) return null;
        final String[] lines = s.split("\n", -1);
        if (line >= lines.length) return null;
        final String[] f = lines[line].split("\u0002", -1);
        return field < f.length ? f : null;
    }

    private static final int PANEL_DIM = 0xFF555555;

    private static ScrollingTextWidget panelText(java.util.function.Supplier<String> text, int colour) {
        return new ScrollingTextWidget(IKey.dynamic(text::get)).width(ROW_W)
            .height(9)
            .color(colour)
            .shadow(false)
            .marginBottom(1);
    }

    private static IWidget panelStat(String labelKey, java.util.function.Supplier<String> value) {
        return Flow.row()
            .size(ROW_W, 9)
            .marginBottom(1)
            .child(
                IKey.lang(labelKey)
                    .color(BTSGuiKit.PANEL_TEXT)
                    .asWidget()
                    .size(100, 9)
                    .textAlign(Alignment.CenterLeft))
            .child(
                IKey.dynamic(value::get)
                    .color(BTSGuiKit.PANEL_TEXT)
                    .asWidget()
                    .size(ROW_W - 100, 9)
                    .textAlign(Alignment.CenterRight));
    }

    /** A Field panel row: text on the left (scrolls on hover when long), a value right-aligned in panel text. */
    private static Flow panelPair(java.util.function.Supplier<String> left, int leftColour,
        java.util.function.Supplier<String> right) {
        final int w = ROW_W, rw = 44;
        return Flow.row()
            .size(w, 9)
            .marginBottom(1)
            .child(
                new ScrollingTextWidget(IKey.dynamic(left::get)).size(w - rw, 9)
                    .color(leftColour)
                    .shadow(false))
            .child(
                IKey.dynamic(right::get)
                    .color(BTSGuiKit.PANEL_TEXT)
                    .asWidget()
                    .size(rw, 9)
                    .textAlign(Alignment.CenterRight));
    }

    /** One column of a zone legend line ("name range yield", split on double spaces). */
    private static IWidget legendCell(String key, int col, int width, Alignment align) {
        return IKey.dynamic(() -> {
            final String[] cells = StatCollector.translateToLocal(key)
                .split(" {2,}");
            if (cells.length < 3) return col == 0 ? StatCollector.translateToLocal(key) : "";
            return cells[col];
        })
            .color(BTSGuiKit.PANEL_TEXT)
            .asWidget()
            .size(width, 9)
            .textAlign(align);
    }

    private static IWidget divider() {
        return ((IDrawable) (context, x, y, width, height, theme) -> GuiDraw.drawRect(x, y, width, height, 0xFF8B8B8B))
            .asWidget()
            .size(ROW_W, 1)
            .margin(0, 2);
    }

    /**
     * The Field panel (spec §5.1.6, 176 x 196, text at 1.0): the zone legend, the sockets and sensors (each sensor's
     * condition and output), the trims drained this second, and a pointer to the standard rig on the Info page.
     */
    private ModularPanel buildFieldPanel(PanelSyncManager main, ModularPanel parent) {
        final StringSyncValue sockets = main.findSyncHandler("eyeSockets", StringSyncValue.class);
        final StringSyncValue sensors = main.findSyncHandler("eyeSensors", StringSyncValue.class);
        final StringSyncValue trims = main.findSyncHandler("eyeTrims", StringSyncValue.class);
        final StringSyncValue intake = main.findSyncHandler("eyeIntake", StringSyncValue.class);
        final StringSyncValue heldBy = main.findSyncHandler("eyeHeld", StringSyncValue.class);
        final int w = ROW_W;
        final ListWidget<IWidget, ?> list = new ListWidget<>().size(FIELD_PANEL_W - 8, FIELD_PANEL_H - 8)
            .pos(4, 4)
            .crossAxisAlignment(Alignment.CrossAxis.START)
            .collapseDisabledChild();
        list.child(
            // #tr gtneverreset.beyond_the_stars.gui.eye.field.title
            // # Stability field
            // # zh_CN 稳定场
            IKey.lang("gtneverreset.beyond_the_stars.gui.eye.field.title")
                .color(BTSGuiKit.PANEL_TEXT)
                .asWidget()
                .style(EnumChatFormatting.BOLD)
                .size(w, 10)
                .textAlign(Alignment.Center)
                .marginBottom(2));
        for (int z = 0; z < 5; z++) {
            final int colour = BTSGuiKit.ZONE_BAND[z];
            // "Resonant ±10 x1.25": name, range and yield in three columns (the mockup's table); a translation
            // without the double spaces shows whole in the first column
            // #tr gtneverreset.beyond_the_stars.gui.eye.field.zone.0
            // # Resonant ±10 x1.25
            // # zh_CN 共振 ±10 ×1.25
            // #tr gtneverreset.beyond_the_stars.gui.eye.field.zone.1
            // # Stable ±40 x1.00
            // # zh_CN 稳定 ±40 ×1.00
            // #tr gtneverreset.beyond_the_stars.gui.eye.field.zone.2
            // # Strained ±70 x0.50
            // # zh_CN 紧张 ±70 ×0.50
            // #tr gtneverreset.beyond_the_stars.gui.eye.field.zone.3
            // # Critical ±100 no yield
            // # zh_CN 临界 ±100 无产出
            // #tr gtneverreset.beyond_the_stars.gui.eye.field.zone.4
            // # Breach >100 star lost
            // # zh_CN 破裂 >100 恒星失效
            final String key = "gtneverreset.beyond_the_stars.gui.eye.field.zone." + z;
            list.child(
                Flow.row()
                    .size(w, 9)
                    .marginBottom(1)
                    .child(
                        ((IDrawable) (context, x, y, width, height, theme) -> GuiDraw
                            .drawRect(x, y, width, height, colour)).asWidget()
                                .size(12, 8)
                                .marginRight(3))
                    .child(legendCell(key, 0, 58, Alignment.CenterLeft))
                    .child(legendCell(key, 1, 34, Alignment.CenterLeft))
                    .child(legendCell(key, 2, w - 15 - 58 - 34, Alignment.CenterRight)));
        }
        // QA-A24: say when a control-set Directive Hatch holds the dial or the feed (GUI and OC changes are undone
        // each second while it does)
        for (int k = 0; k < 2; k++) {
            final int i = k;
            list.child(IKey.dynamic(() -> {
                final String[] f = part(heldBy.getStringValue(), 0, 1);
                final String n = f == null ? "0" : f[i];
                return "0".equals(n) ? ""
                    // #tr gtneverreset.beyond_the_stars.gui.eye.field.helddial
                    // # §6Time dial held by a Directive Hatch (redstone %s)
                    // # zh_CN §6指令仓正控制时钟，红石强度 %s
                    // #tr gtneverreset.beyond_the_stars.gui.eye.field.heldfeed
                    // # §6HSM feed held by a Directive Hatch (redstone %s)
                    // # zh_CN §6指令仓正控制供给，红石强度 %s
                    : tr(
                        i == 0 ? "gtneverreset.beyond_the_stars.gui.eye.field.helddial"
                            : "gtneverreset.beyond_the_stars.gui.eye.field.heldfeed",
                        n);
            })
                .color(BTSGuiKit.PANEL_TEXT)
                .asWidget()
                .size(w, 9)
                .textAlign(Alignment.CenterLeft)
                .marginBottom(1)
                .setEnabledIf(x -> {
                    final String[] f = part(heldBy.getStringValue(), 0, 1);
                    return f != null && !"0".equals(f[i]);
                })
                .tooltip(
                    // #tr gtneverreset.beyond_the_stars.gui.eye.field.held.tip1
                    // # A control-set Directive Hatch sets this value every second
                    // # zh_CN 设置为控制模式的指令仓每秒写入一次设定值
                    t -> t.addLine(tr("gtneverreset.beyond_the_stars.gui.eye.field.held.tip1"))
                    // @formatter:off
                        // #tr gtneverreset.beyond_the_stars.gui.eye.field.held.tip2
                        // # and undoes GUI and OpenComputers changes. One control hatch per set: with two, the last walked wins.
                        // # zh_CN 会覆盖界面和 OpenComputers 的设置。同一控制项装入多个仓时，最后扫描到的仓生效。
                        // @formatter:on
                        .addLine(EnumChatFormatting.GRAY + tr("gtneverreset.beyond_the_stars.gui.eye.field.held.tip2")))
                .tooltipShowUpTimer(TOOLTIP_DELAY));
        }
        list.child(divider());
        // #tr gtneverreset.beyond_the_stars.gui.eye.field.sockets
        // # Field sockets
        // # zh_CN 场接口
        list.child(panelStat("gtneverreset.beyond_the_stars.gui.eye.field.sockets", () -> {
            final String[] f = part(sockets.getStringValue(), 0, 0);
            // #tr gtneverreset.beyond_the_stars.gui.eye.field.live
            // # %s live
            // # zh_CN %s 个工作中
            return f == null ? "" : tr("gtneverreset.beyond_the_stars.gui.eye.field.live", "§2" + f[0]);
        }));
        // #tr gtneverreset.beyond_the_stars.gui.eye.field.mestock
        // # ME stocking
        // # zh_CN ME 库存式输入
        list.child(panelStat("gtneverreset.beyond_the_stars.gui.eye.field.mestock", () -> {
            final String[] f = part(sockets.getStringValue(), 0, 1);
            final String n = f == null ? "0" : f[1];
            // #tr gtneverreset.beyond_the_stars.gui.eye.field.refused
            // # %s refused
            // # zh_CN %s 个不支持
            return tr("gtneverreset.beyond_the_stars.gui.eye.field.refused", ("0".equals(n) ? "" : "§4") + n);
        }));
        // #tr gtneverreset.beyond_the_stars.gui.eye.field.sensors
        // # Sensors
        // # zh_CN 传感器
        list.child(panelStat("gtneverreset.beyond_the_stars.gui.eye.field.sensors", () -> {
            final String[] f = part(sockets.getStringValue(), 0, 2);
            return f == null ? "0" : f[2];
        }));
        for (int k = 0; k < SENSOR_ROWS; k++) {
            final int i = k;
            list.child(panelPair(() -> {
                final String[] f = part(sensors.getStringValue(), i, 1);
                return f == null ? "" : " " + f[0];
            }, PANEL_DIM, () -> {
                final String[] f = part(sensors.getStringValue(), i, 1);
                if (f == null) return "";
                // #tr gtneverreset.beyond_the_stars.gui.eye.field.out
                // # out %s
                // # zh_CN 输出 %s
                return (!"0".equals(f[1]) ? "§2" : "§8") + tr("gtneverreset.beyond_the_stars.gui.eye.field.out", f[1]);
            }).setEnabledIf(x -> part(sensors.getStringValue(), i, 1) != null));
        }
        list.child(divider());
        list.child(
            // #tr gtneverreset.beyond_the_stars.gui.eye.field.trims
            // # Trims this second
            // # zh_CN 本秒调节用量
            IKey.lang("gtneverreset.beyond_the_stars.gui.eye.field.trims")
                .color(BTSGuiKit.PANEL_TEXT)
                .asWidget()
                .size(w, 9)
                .textAlign(Alignment.CenterLeft)
                .marginBottom(1));
        list.child(
            // #tr gtneverreset.beyond_the_stars.gui.eye.field.notrims
            // # none
            // # zh_CN 无
            IKey.lang("gtneverreset.beyond_the_stars.gui.eye.field.notrims")
                .color(PANEL_DIM)
                .asWidget()
                .size(w, 9)
                .textAlign(Alignment.CenterLeft)
                .marginBottom(1)
                .setEnabledIf(
                    x -> trims.getStringValue() == null || trims.getStringValue()
                        .isEmpty()));
        for (int k = 0; k < TRIM_ROWS; k++) {
            final int i = k;
            list.child(panelPair(() -> {
                final String[] f = part(trims.getStringValue(), i, 1);
                return f == null ? "" : " " + f[0];
            }, PANEL_DIM, () -> {
                final String[] f = part(trims.getStringValue(), i, 1);
                return f == null ? "" : BTSFormat.exact(parseLong(f[1])) + " L";
            }).setEnabledIf(x -> part(trims.getStringValue(), i, 1) != null));
        }
        // B-115 (B-108): each buffer against the intake cap the sockets fill it to
        list.child(divider());
        list.child(
            // #tr gtneverreset.beyond_the_stars.gui.eye.field.buffers
            // # Buffers (held / intake cap)
            // # zh_CN 缓冲（存量／补货上限）
            IKey.lang("gtneverreset.beyond_the_stars.gui.eye.field.buffers")
                .color(BTSGuiKit.PANEL_TEXT)
                .asWidget()
                .size(w, 9)
                .textAlign(Alignment.CenterLeft)
                .marginBottom(1)
                .tooltip(
                    // #tr gtneverreset.beyond_the_stars.gui.eye.field.buffers.tip1
                    // # The sockets fill each buffer only to its intake cap
                    // # zh_CN 场接口为每种流体补货到对应上限。
                    t -> t.addLine(tr("gtneverreset.beyond_the_stars.gui.eye.field.buffers.tip1"))
                    // @formatter:off
                        // #tr gtneverreset.beyond_the_stars.gui.eye.field.buffers.tip2
                        // # Per star in play: max(ignition need, 20 cycles of upkeep) x parallel, plus the feed and charges,
                        // # zh_CN 每颗恒星的上限取点火需求与 20 个周期维持用量的较大值 × 并行数，再计入供给和装药。
                        // @formatter:on
                        .addLine(
                            EnumChatFormatting.GRAY + tr("gtneverreset.beyond_the_stars.gui.eye.field.buffers.tip2"))
                        // @formatter:off
                        // #tr gtneverreset.beyond_the_stars.gui.eye.field.buffers.tip3
                        // # each transition that may begin, and 2 runs for a planet. The rest stays in your network.
                        // # zh_CN 还包含可启动转变的用量，行星则保留 2 次运行用量。其余流体留在网络中。
                        // @formatter:on
                        .addLine(
                            EnumChatFormatting.GRAY + tr("gtneverreset.beyond_the_stars.gui.eye.field.buffers.tip3")))
                .tooltipShowUpTimer(TOOLTIP_DELAY));
        list.child(
            // #tr gtneverreset.beyond_the_stars.gui.eye.field.nobuffers
            // # none (set a target)
            // # zh_CN 无，请选择目标
            IKey.lang("gtneverreset.beyond_the_stars.gui.eye.field.nobuffers")
                .color(PANEL_DIM)
                .asWidget()
                .size(w, 9)
                .textAlign(Alignment.CenterLeft)
                .marginBottom(1)
                .setEnabledIf(
                    x -> intake.getStringValue() == null || intake.getStringValue()
                        .isEmpty()));
        for (int k = 0; k < INTAKE_ROWS; k++) {
            final int i = k;
            list.child(BTSGuiKit.panelBar(w, () -> {
                final String[] f = part(intake.getStringValue(), i, 2);
                return f == null ? "" : BTSText.resolve(f[0]);
            }, () -> {
                final String[] f = part(intake.getStringValue(), i, 2);
                if (f == null) return 0;
                final long held = parseLong(f[1]), cap = parseLong(f[2]);
                return cap <= 0 ? (held > 0 ? 1 : 0) : held / (double) cap;
            }, () -> {
                final String[] f = part(intake.getStringValue(), i, 2);
                if (f == null) return Grad.BLUE;
                final long held = parseLong(f[1]), cap = parseLong(f[2]);
                return cap < 0 || held > cap ? Grad.GOLD : held >= cap ? Grad.GREEN : Grad.BLUE;
            }, () -> {
                final String[] f = part(intake.getStringValue(), i, 2);
                if (f == null) return "";
                final long held = parseLong(f[1]), cap = parseLong(f[2]);
                // #tr gtneverreset.beyond_the_stars.gui.eye.field.notpulled
                // # not pulled
                // # zh_CN 不抽取
                return cap < 0
                    ? BTSFormat.litres(held) + " L / " + tr("gtneverreset.beyond_the_stars.gui.eye.field.notpulled")
                    : BTSFormat.haveNeed(held, cap) + " L";
            })
                .tooltipDynamic(t -> {
                    final String[] f = part(intake.getStringValue(), i, 2);
                    if (f == null) return;
                    final long held = parseLong(f[1]), cap = parseLong(f[2]);
                    t.addLine(BTSText.resolve(f[0]));
                    t.addLine(
                        EnumChatFormatting.GRAY + tr(
                            // #tr gtneverreset.beyond_the_stars.gui.eye.field.buffer.tipnp
                            // # %s L held; the current target does not pull it (not topped up)
                            // # zh_CN 已有 %s L，当前目标无需此流体，暂停补货
                            cap < 0 ? "gtneverreset.beyond_the_stars.gui.eye.field.buffer.tipnp"
                                // #tr gtneverreset.beyond_the_stars.gui.eye.field.buffer.tipover
                                // # %s L held, above its cap of %s L: only drawn down
                                // # zh_CN 已有 %s L，超过 %s L 上限，后续只消耗
                                : held > cap ? "gtneverreset.beyond_the_stars.gui.eye.field.buffer.tipover"
                                    // #tr gtneverreset.beyond_the_stars.gui.eye.field.buffer.tip
                                    // # %s L held, filled to %s L
                                    // # zh_CN 已有 %s L，补货上限 %s L
                                    : "gtneverreset.beyond_the_stars.gui.eye.field.buffer.tip",
                            BTSFormat.exact(held),
                            BTSFormat.exact(Math.max(0, cap))));
                })
                .tooltipAutoUpdate(true)
                .tooltipShowUpTimer(TOOLTIP_DELAY)
                .marginBottom(1)
                .setEnabledIf(x -> part(intake.getStringValue(), i, 2) != null));
        }
        // B-120: the rows past INTAKE_ROWS are counted, not dropped silently (the scanner lists them all)
        list.child(
            // #tr gtneverreset.beyond_the_stars.gui.eye.field.buffers.more
            // # +%s more (see the scanner)
            // # zh_CN 还有 %s 种，详见扫描仪
            IKey.dynamic(
                () -> tr(
                    "gtneverreset.beyond_the_stars.gui.eye.field.buffers.more",
                    intakeOverflow(intake.getStringValue())))
                .color(PANEL_DIM)
                .asWidget()
                .size(w, 9)
                .textAlign(Alignment.CenterLeft)
                .marginBottom(1)
                .setEnabledIf(x -> intakeOverflow(intake.getStringValue()) > 0));
        list.child(
            // #tr gtneverreset.beyond_the_stars.gui.eye.field.footer
            // # The standard rig: see Info
            // # zh_CN 接线示例见说明页
            IKey.lang("gtneverreset.beyond_the_stars.gui.eye.field.footer")
                .color(PANEL_DIM)
                .asWidget()
                .size(w, 9)
                .textAlign(Alignment.CenterLeft)
                .marginTop(2));
        return new ModularPanel("eyeFieldPanel").relative(parent)
            .leftRel(1)
            .topRel(0)
            .size(FIELD_PANEL_W, FIELD_PANEL_H)
            .child(list);
    }

    // ============================================================================= galaxy panel

    /**
     * P4: the Galaxy panel (176 x 196, text at 1.0): the mode (galaxy / planets; switching puts a lit T7 / T8 field
     * out and lights the other), Begin (enabled while Galaxy Transition
     * bit 1 is on, the answer beside it), then the slots or companions with what the next transition waits for, and
     * the standard rig in brief.
     */
    private ModularPanel buildGalaxyPanel(PanelSyncManager main, ModularPanel parent) {
        final BooleanSyncValue planets = main.findSyncHandler("eyePlanets", BooleanSyncValue.class);
        final BooleanSyncValue modeLive = main.findSyncHandler("eyeModeLive", BooleanSyncValue.class);
        // QA-A16: two clicks within MODE_ARM_MS while a lit field would go out (the first arms it, client side only)
        final long[] armedAt = { 0L };
        final BooleanSupplier armed = () -> modeLive.getBoolValue()
            && System.currentTimeMillis() - armedAt[0] < MODE_ARM_MS;
        final BooleanSyncValue ready = main.findSyncHandler("eyeReady", BooleanSyncValue.class);
        final StringSyncValue msg = main.findSyncHandler("eyeBeginMsg", StringSyncValue.class);
        final StringSyncValue text = main.findSyncHandler("eyeGalaxyText", StringSyncValue.class);
        final int w = ROW_W;
        final ListWidget<IWidget, ?> list = new ListWidget<>().size(GALAXY_PANEL_W - 8, GALAXY_PANEL_H - 8)
            .pos(4, 4)
            .crossAxisAlignment(Alignment.CrossAxis.START)
            .collapseDisabledChild();
        list.child(
            // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.title
            // # Galaxy (T7–T9)
            // # zh_CN 星系（T7–T9）
            IKey.lang("gtneverreset.beyond_the_stars.gui.eye.galaxy.title")
                .color(BTSGuiKit.PANEL_TEXT)
                .asWidget()
                .style(EnumChatFormatting.BOLD)
                .size(w, 10)
                .textAlign(Alignment.Center)
                .marginBottom(2));
        list.child(
            Flow.row()
                .size(w, 16)
                .childPadding(4)
                .crossAxisAlignment(Alignment.CrossAxis.CENTER)
                .marginBottom(2)
                .child(
                    new ButtonWidget<>().size(16, 16)
                        .overlay(GTGuiTextures.OVERLAY_BUTTON_CYCLIC)
                        .onMousePressed(btn -> {
                            if (modeLive.getBoolValue() && !armed.getAsBoolean()) {
                                armedAt[0] = System.currentTimeMillis();
                                return true;
                            }
                            armedAt[0] = 0L;
                            planets.setBoolValue(!planets.getBoolValue());
                            return true;
                        })
                        .tooltip(t -> {
                            // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.mode.tip1
                            // # Galaxy or planets mode
                            // # zh_CN 选择星系或行星模式
                            t.addLine(tr("gtneverreset.beyond_the_stars.gui.eye.galaxy.mode.tip1"));
                            for (int i = 2; i <= 6; i++) {
                                // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.mode.tip2
                                // # Planets: 3 (T7) / 6 (T8) planet slots from the slot bus,
                                // # zh_CN 行星模式从槽位总线读取 3（T7）／6（T8）颗行星。
                                // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.mode.tip3
                                // # a calm one-gauge field at a quarter of the demand.
                                // # zh_CN 仅需一个稳定场仪表，消耗四分之一的脉冲通量。
                                // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.mode.tip4
                                // # Switching puts the lit field out (click twice to confirm).
                                // # zh_CN 切换会使当前稳定场熄灭，点击两次确认。
                                // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.mode.tip5
                                // # Back in galaxy mode Triangulum relights from a new Magnetar
                                // # zh_CN 回到星系模式时，三角座星系需用新的磁星坍缩装药复燃。
                                // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.mode.tip6
                                // # Collapse charge; a Milky Way needs the Galactic Merger again.
                                // # zh_CN 银河系则需再次完成星系合并。
                                t.addLine(
                                    EnumChatFormatting.GRAY
                                        + tr("gtneverreset.beyond_the_stars.gui.eye.galaxy.mode.tip" + i));
                            }
                        })
                        .tooltipShowUpTimer(TOOLTIP_DELAY))
                .child(
                    IKey.dynamic(
                        () -> armed.getAsBoolean()
                            // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.confirm
                            // # Click again: the lit field goes out
                            // # zh_CN 再次点击以关闭正在运行的稳定场
                            ? EnumChatFormatting.RED + tr("gtneverreset.beyond_the_stars.gui.eye.galaxy.confirm")
                            : tr(
                                // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.mode
                                // # Mode: %s
                                // # zh_CN 模式：%s
                                "gtneverreset.beyond_the_stars.gui.eye.galaxy.mode",
                                tr(
                                    // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.planets
                                    // # planets (3 / 6 from the slot bus)
                                    // # zh_CN 行星（槽位总线供给 3／6 颗）
                                    planets.getBoolValue() ? "gtneverreset.beyond_the_stars.gui.eye.galaxy.planets"
                                        // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.galaxy
                                        // # galaxy (1 / 2 companions)
                                        // # zh_CN 星系（1／2 个伴星）
                                        : "gtneverreset.beyond_the_stars.gui.eye.galaxy.galaxy")))
                        .color(BTSGuiKit.PANEL_TEXT)
                        .asWidget()
                        .size(w - 20, 9)));
        list.child(
            Flow.row()
                .size(w, 16)
                .childPadding(4)
                .crossAxisAlignment(Alignment.CrossAxis.CENTER)
                .marginBottom(2)
                .child(
                    new ButtonWidget<>().size(16, 16)
                        .overlay(GTGuiTextures.OVERLAY_BUTTON_CHECKMARK)
                        .onMousePressed(btn -> {
                            main.callSyncedAction("eyeBegin", packet -> {});
                            return true;
                        })
                        .tooltip(t -> {
                            // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.begin.tip1
                            // # Begin the galaxy transition
                            // # zh_CN 启动星系转变
                            t.addLine(tr("gtneverreset.beyond_the_stars.gui.eye.galaxy.begin.tip1"));
                            for (int i = 2; i <= 4; i++) {
                        // @formatter:off
                                // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.begin.tip2
                                // # Only while it is READY (Galaxy Transition bit 1).
                                // # zh_CN 仅在就绪（星系转变位 1 已置位）时可启动。
                                // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.begin.tip3
                                // # Magnetar Collapse from the magnetar, Galactic Merger from Triangulum, Infall from the Milky Way.
                                // # zh_CN 磁星可启动磁星坍缩，三角座星系可启动星系合并，银河系可启动星系内落。
                                // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.begin.tip4
                                // # A Burst Control Hatch in Begin mode or OpenComputers does it too.
                                // # zh_CN 设为启动模式的脉冲控制仓或 OpenComputers 也可启动。
                                // @formatter:on
                                t.addLine(
                                    EnumChatFormatting.GRAY
                                        + tr("gtneverreset.beyond_the_stars.gui.eye.galaxy.begin.tip" + i));
                            }
                        })
                        .tooltipShowUpTimer(TOOLTIP_DELAY))
                .child(
                    new ScrollingTextWidget(
                        IKey.dynamic(
                            // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.isready
                            // # READY
                            // # zh_CN 就绪
                            () -> (ready.getBoolValue()
                                ? "§2" + tr("gtneverreset.beyond_the_stars.gui.eye.galaxy.isready")
                                // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.notready
                                // # not ready
                                // # zh_CN 未就绪
                                : tr("gtneverreset.beyond_the_stars.gui.eye.galaxy.notready"))
                                + (msg.getStringValue()
                                    .isEmpty() ? "" : "§8: " + msg.getStringValue()))).size(w - 20, 9)
                                        .color(BTSGuiKit.PANEL_TEXT)
                                        .shadow(false)));
        list.child(divider());
        for (int k = 0; k < GALAXY_TEXT_ROWS; k++) {
            final int i = k;
            list.child(panelText(() -> {
                final String[] lines = text.getStringValue()
                    .split("\n");
                return i < lines.length ? BTSText.resolve(lines[i]) : "";
            }, BTSGuiKit.PANEL_TEXT).setEnabledIf(x -> {
                final String[] lines = text.getStringValue()
                    .split("\n");
                return i < lines.length && !lines[i].isEmpty();
            }));
        }
        list.child(divider());
        for (int i = 1; i <= 3; i++) {
            // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.rig1
            // # Rig: Field [1] -> the Space valve; J1 on Field [2] / [1],
            // # zh_CN 接线：稳定场[1]控制空间流体阀；J1 接稳定场[2]／[1]。
            // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.rig2
            // # J2 on Field [4] / [8], J3 on Events [1] / [2] (15 / 8 / 0);
            // # zh_CN J2 接稳定场[4]／[8]；J3 接事件[1]／[2]（15／8／0）。
            // #tr gtneverreset.beyond_the_stars.gui.eye.galaxy.rig3
            // # Galaxy Transition [1] -> a Begin hatch; Slots [8] -> the test fire.
            // # zh_CN 星系转变[1]接启动仓；槽位[8]触发试射。
            final String key = "gtneverreset.beyond_the_stars.gui.eye.galaxy.rig" + i;
            list.child(panelText(() -> tr(key), PANEL_DIM));
        }
        return new ModularPanel("eyeGalaxyPanel").relative(parent)
            .leftRel(1)
            .topRel(0)
            .size(GALAXY_PANEL_W, GALAXY_PANEL_H)
            .child(list);
    }

    private static long parseLong(String s) {
        try {
            return Long.parseLong(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
