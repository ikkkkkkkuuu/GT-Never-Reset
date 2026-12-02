package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import static gregtech.api.metatileentity.BaseTileEntity.TOOLTIP_DELAY;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.InteractionSyncHandler;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.xyp.gtneverreset.common.gui.modularui.BTSChecklist;
import com.xyp.gtneverreset.common.gui.modularui.BTSFormat;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit;
import com.xyp.gtneverreset.common.gui.modularui.BTSGuiKit.Badge;
import com.xyp.gtneverreset.common.gui.modularui.BTSRows;
import com.xyp.gtneverreset.common.gui.modularui.BTSText;
import com.xyp.gtneverreset.common.machine.multiblock.HomogenyController;

import gregtech.api.modularui2.GTGuiTextures;

public final class HomogenyGui extends BTSControllerGui<HomogenyController> {

    private static final String H = "gtneverreset.beyond_the_stars.gui.homogeny.";
    // #tr gtneverreset.beyond_the_stars.gui.homogeny.install
    // # Install
    // # zh_CN 安装
    private static final String INSTALL = H + "install";
    // #tr gtneverreset.beyond_the_stars.gui.homogeny.lamp.core
    // # Core
    // # zh_CN 核心
    // #tr gtneverreset.beyond_the_stars.gui.homogeny.lamp.stir
    // # Stir
    // # zh_CN 搅拌环
    // #tr gtneverreset.beyond_the_stars.gui.homogeny.lamp.outer
    // # Outer
    // # zh_CN 外环
    private static final String[] LAMP_KEYS = { "lamp.core", "lamp.stir", "lamp.outer" };
    // #tr gtneverreset.beyond_the_stars.gui.homogeny.ring.core
    // # Column + volute
    // # zh_CN 混合柱与涡壳
    // #tr gtneverreset.beyond_the_stars.gui.homogeny.ring.stir
    // # Stirring ring
    // # zh_CN 搅拌环
    // #tr gtneverreset.beyond_the_stars.gui.homogeny.ring.outer
    // # Outer ring
    // # zh_CN 外环
    private static final String[] RING_KEYS = { "ring.core", "ring.stir", "ring.outer" };

    public HomogenyGui(HomogenyController multiblock) {
        super(multiblock, true, null);
    }

    @Override
    protected Badge badgeCode() {
        if (!multiblock.mMachine) return Badge.NOT_FORMED;
        if (multiblock.isInstalling()) return Badge.INSTALLING;
        return recipeBadge();
    }

    @Override
    protected String subject() {
        if (multiblock.isInstalling()) {
            return BTSText.lit("T" + multiblock.installedTier() + " > T" + (multiblock.installedTier() + 1));
        }
        // #tr gtneverreset.beyond_the_stars.gui.homogeny.mixing
        // # Mixing
        // # zh_CN 混合中
        return multiblock.mMachine ? BTSText.lang(H + "mixing") : "";
    }

    @Override
    protected String rightChip() {
        if (!multiblock.mMachine) return BTSText.lit("T" + multiblock.installedTier());
        // #tr gtneverreset.beyond_the_stars.gui.homogeny.right
        // # T%s %s par
        // # zh_CN T%s %s 并行
        return BTSText.lang(H + "right", multiblock.tier(), multiblock.maxParallel());
    }

    @Override
    protected List<String> rightChipTooltip() {
        return List.of(
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.homogeny.right.tip
                // # Homogeny T%s: installed T%s, structure T%s, %s parallels
                // # zh_CN 恒星均质 T%s：已安装 T%s，结构 T%s，%s 并行
                H + "right.tip",
                multiblock.tier(),
                multiblock.installedTier(),
                multiblock.structureTier(),
                multiblock.maxParallel()),
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.right.tip2
            // # The lower of the installed and the structure tier sets the tier.
            // # zh_CN 实际等级取已安装等级与结构等级中较低的一项。
            BTSText.lang(H + "right.tip2"));
    }

    @Override
    protected int statusPoolSize() {
        return 10;
    }

    @Override
    protected void addStatusRows(BTSRows.Builder rows) {
        rings(rows);
        final String burst = multiblock.burstLine();
        if (!burst.isEmpty()) {
            rows.note(
                BTSRows.ICON_NONE,
                BTSGuiKit.AQUA,
                burst,
                burst,
                // #tr gtneverreset.beyond_the_stars.gui.kit.quasarlink.tip
                // # The quasar link through the GRB Receptor Ports (σ = bursts received / demand)
                // # zh_CN 通过伽马射线暴接收仓连接类星体（σ = 接收量 / 需求量）
                BTSText.lang("gtneverreset.beyond_the_stars.gui.kit.quasarlink.tip"));
        }
        if (multiblock.isInstalling()) {
            installRows(rows);
        } else if (multiblock.installedTier() < HomogenyController.MAX_TIER) {
            final BTSChecklist c = multiblock.upgradeChecklist();
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.sec
            // # Upgrade to T%s
            // # zh_CN 升级至 T%s
            rows.section(BTSText.lang(H + "sec", multiblock.installedTier() + 1), c.countText());
            rows.checks(c);
        }
        final String note = multiblock.lastNote();
        if (!note.isEmpty()) {
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.last
            // # Last:
            // # zh_CN 上次：
            rows.note(BTSRows.ICON_NONE, BTSGuiKit.DIM, BTSText.cat(BTSText.lang(H + "last"), BTSText.lit(" "), note));
        }
    }

    /**
     * Row 1: Core / Stir / Outer. Green while the piece stands; red while the installed tier needs it and it does not
     * stand (the tooltip carries its first structure error); grey while this tier does not need it yet (the upgrade
     * checklist says what the next tier needs).
     */
    private void rings(BTSRows.Builder rows) {
        final List<String[]> lamps = new ArrayList<>();
        for (int i = 0; i < HomogenyController.MAX_TIER; i++) {
            final boolean stands = i == 0 ? multiblock.mMachine : multiblock.pieceStands(i);
            final boolean needed = i + 1 <= multiblock.installedTier();
            final int state = stands ? 1 : needed ? 2 : 0;
            final List<String> tip = new ArrayList<>();
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.lamp.formed
            // # formed
            // # zh_CN 已成型
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.lamp.missing
            // # missing, and this tier needs it
            // # zh_CN 缺失，当前等级需要
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.lamp.notneeded
            // # not needed at this tier yet
            // # zh_CN 当前等级暂无需此结构
            final String stateKey = H + (stands ? "lamp.formed" : needed ? "lamp.missing" : "lamp.notneeded");
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.lamp.tip
            // # %s (T%s): %s
            // # zh_CN %s（T%s）：%s
            tip.add(BTSText.lang(H + "lamp.tip", BTSText.key(H + RING_KEYS[i]), i + 1, BTSText.key(stateKey)));
            final String fault = multiblock.pieceFault(i);
            if (!stands && !fault.isEmpty()) tip.add(BTSText.lit("§7" + fault));
            lamps.add(
                new String[] { String.valueOf(state), BTSText.lang(H + LAMP_KEYS[i]), BTSRows.Builder.tooltip(tip) });
        }
        // #tr gtneverreset.beyond_the_stars.gui.homogeny.rings
        // # Rings
        // # zh_CN 环状结构
        rows.lamps(BTSText.lang(H + "rings"), lamps);
    }

    /** While a core installs: the bar, the time left, why it is paused, how to cancel. */
    private void installRows(BTSRows.Builder rows) {
        final double f = Math.max(0, multiblock.installFraction());
        rows.bar(
            BTSText.lang(INSTALL),
            f,
            BTSText.lit(String.format(Locale.ROOT, "%.1f%%", f * 100)),
            BTSGuiKit.Grad.MAGENTA,
            "",
            BTSText.lang(
                // #tr gtneverreset.beyond_the_stars.gui.homogeny.install.bar.tip
                // # Installing T%s: %s s offline at %s EU/t
                // # zh_CN 安装 T%s：停机 %s 秒，消耗 %s EU/t
                H + "install.bar.tip",
                multiblock.installedTier() + 1,
                BTSFormat.exact(HomogenyController.INSTALL_TICKS / 20),
                BTSFormat.exact(
                    HomogenyController.INSTALL_EUT[Math
                        .min(HomogenyController.MAX_TIER, multiblock.installedTier() + 1)])));
        rows.stat(
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.timeleft
            // # Time left
            // # zh_CN 剩余时间
            BTSText.lang(H + "timeleft"),
            BTSText.lit(BTSFormat.exact(multiblock.installTicksLeft() / 20) + " s"));
        final String stall = multiblock.installStall();
        if (!stall.isEmpty()) {
            // #tr gtneverreset.beyond_the_stars.gui.homogeny.paused
            // # Paused:
            // # zh_CN 已暂停：
            rows.note(
                BTSRows.ICON_WARN,
                BTSGuiKit.WARN,
                BTSText.cat(BTSText.lang(H + "paused"), BTSText.lit(" "), stall));
        }
        // #tr gtneverreset.beyond_the_stars.gui.homogeny.cancel
        // # Sneak-punch cancels the install
        // # zh_CN 潜行左击可取消安装
        rows.note(BTSRows.ICON_NONE, BTSGuiKit.DIM, BTSText.lang(H + "cancel"));
    }

    @Override
    protected void addInfoRows(BTSRows.Builder rows) {
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.gui.homogeny.info.mix
        // # {\\YELLOW}MIX {\\GRAY}A mega mixer: Raw Star Matter 100 : 1 into Excited Stellar Plasma Mixture at T1, Degenerate Stellar Mixture at T2, Entanglement Medium (for Reality Diffraction) at T3. No overclock: each parallel draws the recipe's EU/t. No ignition, no maintenance.
        // # zh_CN {\\YELLOW}混合 {\\GRAY}巨型混合机，以 100 : 1 的比例将原始恒星物质混合为 T1 的激发态恒星等离子体混合物、T2 的简并恒星混合物或 T3 的纠缠介质（用于现实衍射）。不超频，每个并行按配方消耗 EU/t。无需点火和维护。
        // @formatter:on
        rows.para(BTSText.lang(H + "info.mix"), BTSGuiKit.VALUE);
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.gui.homogeny.info.tiers
        // # {\\YELLOW}TIERS {\\GRAY}T1 (UMV) 1 parallel, T2 (UXV) 4, T3 (MAX) 16. The tier is the lower of the installed tier and the rings standing (the hologram's stack size builds rings 1..3).
        // # zh_CN {\\YELLOW}等级 {\\GRAY}T1（UMV）有 1 个并行，T2（UXV）有 4 个，T3（MAX）有 16 个。实际等级取已安装等级与已建成的结构等级中较低的一项。全息投影仪的堆叠数量决定搭建第 1 至第 3 环。
        // @formatter:on
        rows.para(BTSText.lang(H + "info.tiers"), BTSGuiKit.VALUE);
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.gui.homogeny.info.upgrade
        // # {\\YELLOW}UPGRADE {\\GRAY}Permanent. Build the next ring, mix %s L of this tier's product (ESPM, then Degenerate), right-click the next Homogeny Core onto the controller (sneak-punch returns it), then press Install.
        // # zh_CN {\\YELLOW}升级 {\\GRAY}升级永久生效。建成下一环，混合 %s L 当前等级产物（先激发态恒星等离子体混合物，后简并恒星混合物），手持下一等级的恒星均质核心右键控制器，再点击安装。潜行左击可取回核心。
        // @formatter:on
        rows.para(
            BTSText.lang(H + "info.upgrade", BTSFormat.exact(HomogenyController.MILESTONE_LITRES)),
            BTSGuiKit.VALUE);
        rows.para(BTSText.lang(
        // @formatter:off
                // #tr gtneverreset.beyond_the_stars.gui.homogeny.info.install
                // # {\\YELLOW}INSTALL {\\GRAY}%s min offline at %s (T2) / %s (T3) EU/t. A running mix finishes first; no new mix starts while installing. The screwdriver also starts it; a wrench keeps the progress.
                // # zh_CN {\\YELLOW}安装 {\\GRAY}停机 %s 分钟，消耗 %s（T2）或 %s（T3）EU/t。进行中的混合先完成，安装期间不会开始新的混合。也可用螺丝刀启动安装，用扳手拆下控制器会保留进度。
                // @formatter:on
            H + "info.install",
            HomogenyController.INSTALL_TICKS / 20 / 60,
            BTSFormat.euT(HomogenyController.INSTALL_EUT[2]),
            BTSFormat.euT(HomogenyController.INSTALL_EUT[3])), BTSGuiKit.VALUE);
        // #tr gtneverreset.beyond_the_stars.gui.homogeny.info.auto
        // # {\\YELLOW}AUTOMATE {\\GRAY}Feed hatches take ME input hatches; outputs go to ME output hatches.
        // # zh_CN {\\YELLOW}自动化 {\\GRAY}供料位置可安装 ME 输入仓，产物可送入 ME 输出仓。
        rows.para(BTSText.lang(H + "info.auto"), BTSGuiKit.VALUE);
    }

    @Override
    protected void registerSyncValues(PanelSyncManager syncManager) {
        super.registerSyncValues(syncManager);
        // Install is a server-side action (GT's InteractionSyncHandler pattern); this flag only greys the button.
        syncManager.syncValue(
            "homInstallReady",
            new BooleanSyncValue(
                () -> multiblock.isInstalling() || multiblock.installBlocker()
                    .isEmpty()));
    }

    /** GT's left buttons, then Install: greyed (BUTTON_STANDARD_DISABLED) until every condition holds. */
    @Override
    protected Flow createLeftPanelGapRow(ModularPanel parent, PanelSyncManager syncManager) {
        final BooleanSyncValue ready = syncManager.findSyncHandler("homInstallReady", BooleanSyncValue.class);
        final InteractionSyncHandler install = new InteractionSyncHandler().setOnMousePressed(
            mouse -> { if (!mouse.isClient() && mouse.mouseButton == 0) multiblock.beginInstall(); });
        final IDrawable face = (context, x, y, width, height,
            theme) -> (ready != null && ready.getBoolValue() ? GTGuiTextures.BUTTON_STANDARD
                : GTGuiTextures.BUTTON_STANDARD_DISABLED).draw(context, x, y, width, height, theme);
        return super.createLeftPanelGapRow(parent, syncManager).childPadding(2)
            .child(
                new ButtonWidget<>().size(40, 16)
                    .syncHandler(install)
                    .background(face)
                    .hoverBackground(face)
                    .overlay(
                        IKey.dynamic(
                            () -> (ready != null && ready.getBoolValue() ? "" : EnumChatFormatting.DARK_GRAY.toString())
                                + StatCollector.translateToLocal(INSTALL)))
                    .tooltip(t -> {
                        // #tr gtneverreset.beyond_the_stars.gui.homogeny.install.tip
                        // # Install the next tier's core
                        // # zh_CN 安装下一等级的核心
                        t.addLine(IKey.lang(H + "install.tip"));
                        // #tr gtneverreset.beyond_the_stars.gui.homogeny.install.tip1
                        // # Needs: the next ring built, the milestone mixed,
                        // # zh_CN 需要建成下一环，混合量达到里程碑，
                        t.addLine(EnumChatFormatting.GRAY + StatCollector.translateToLocal(H + "install.tip1"));
                        // #tr gtneverreset.beyond_the_stars.gui.homogeny.install.tip2
                        // # and the core in escrow (right-click it on).
                        // # zh_CN 并存入核心（手持核心右键控制器）。
                        t.addLine(EnumChatFormatting.GRAY + StatCollector.translateToLocal(H + "install.tip2"));
                        // #tr gtneverreset.beyond_the_stars.gui.homogeny.install.tip3
                        // # 10 min offline; sneak-punch cancels and returns the core.
                        // # zh_CN 停机 10 分钟，潜行左击可取消安装并取回核心。
                        t.addLine(EnumChatFormatting.GRAY + StatCollector.translateToLocal(H + "install.tip3"));
                    })
                    .tooltipShowUpTimer(TOOLTIP_DELAY));
    }

    @Override
    protected boolean shouldDisplayInputSeparation() {
        return false;
    }
}
