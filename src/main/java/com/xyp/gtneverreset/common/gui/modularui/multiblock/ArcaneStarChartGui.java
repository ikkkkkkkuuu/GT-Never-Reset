package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import java.io.IOException;
import java.math.BigInteger;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.IPanelHandler;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.drawable.DrawableStack;
import com.cleanroommc.modularui.drawable.DynamicDrawable;
import com.cleanroommc.modularui.drawable.Rectangle;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.DoubleSyncValue;
import com.cleanroommc.modularui.value.sync.GenericSyncValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.SyncHandler;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.ScrollWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widget.scroll.VerticalScrollData;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.Dialog;
import com.cleanroommc.modularui.widgets.PageButton;
import com.cleanroommc.modularui.widgets.PagedWidget;
import com.cleanroommc.modularui.widgets.ProgressWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartController;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartMilestones;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartMilestones.Ability;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartMilestones.Milestone;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartMilestones.Upgrade;

import gregtech.api.modularui2.GTGuiTextures;
import gregtech.common.gui.modularui.multiblock.godforge.ForgeOfGodsGuiUtil;
import gregtech.common.gui.modularui.multiblock.godforge.data.Milestones;
import gregtech.common.gui.modularui.multiblock.godforge.data.UpgradeColor;
import gregtech.common.gui.modularui.widget.RotatedDrawable;

public final class ArcaneStarChartGui extends GTNRMultiBlockBaseGui<ArcaneStarChartController> {

    private static final String CONSOLE_PANEL = "arcaneStarChart";
    private static final int PAGE_MILESTONES = 0;
    private static final int PAGE_UPGRADES = 1;

    private static final int PANEL_WIDTH = 520;
    private static final int PANEL_HEIGHT = 320;
    private static final int OUTER_PADDING = 8;
    private static final int CONTENT_WIDTH = PANEL_WIDTH - OUTER_PADDING * 2;
    private static final int HEADER_HEIGHT = 22;
    private static final int BODY_TOP = 32;
    private static final int BODY_HEIGHT = PANEL_HEIGHT - BODY_TOP - OUTER_PADDING;

    private static final int MILESTONE_CARD_WIDTH = 160;
    private static final int MILESTONE_CARD_HEIGHT = 136;
    private static final int MILESTONE_CARD_GAP = 8;
    private static final int INSPECTOR_X = 336;
    private static final int INSPECTOR_WIDTH = CONTENT_WIDTH - INSPECTOR_X;

    private static final int TREE_COLUMN_WIDTH = 334;
    private static final int TREE_VIEWPORT_HEIGHT = 232;
    private static final int DIMENSION_STRIP_TOP = 236;
    private static final int DIMENSION_STRIP_HEIGHT = BODY_HEIGHT - DIMENSION_STRIP_TOP;

    private static final int NODE_WIDTH = 36;
    private static final int ABILITY_WIDTH = 48;
    private static final int RECOVERY_WIDTH = 50;
    private static final int NODE_HEIGHT = 19;
    private static final int RANK_SPACING = 34;
    private static final int CONNECTOR_WIDTH = 6;
    private static final int DIMENSION_NODE_WIDTH = 26;
    private static final int DIMENSION_NODE_HEIGHT = 18;
    private static final int DIMENSION_NODE_STEP = 30;

    private static final int COLOR_BG_INSET = 0xBB0C0F1C;
    private static final int COLOR_BG_CARD = 0xAA111629;
    private static final int COLOR_BORDER_IDLE = 0x666E7BA8;
    private static final int COLOR_BORDER_READY = 0xFF55E6A5;
    private static final int COLOR_BORDER_SELECTED = 0xFFFFDF70;
    private static final int COLOR_DIVIDER = 0x558899CC;
    private static final int COLOR_TEXT_UNLOCKED = 0xFFFFCF66;
    private static final int COLOR_TEXT_READY = 0xFFFFFFFF;
    private static final int COLOR_TEXT_LOCKED = 0xFFA49BB5;
    private static final int COLOR_TEXT_MUTED = 0xFFC8D2E8;
    private static final int COLOR_MET = 0xFF7BE88C;
    private static final int COLOR_MISSING = 0xFFFF9E66;

    private static final TreeNodeBounds START_NODE = new TreeNodeBounds(162, 20, 78);
    private static final TreeNodeBounds FOUNDATION_NODE = new TreeNodeBounds(162, 108, 86);

    private static final List<MilestoneEntry> MILESTONE_ENTRIES = List.of(
        MilestoneEntry.PROGRESS_ENERGY,
        MilestoneEntry.PROGRESS_PARALLELS,
        MilestoneEntry.FORMATION,
        MilestoneEntry.PROGRESS_DIMENSIONS);

    private static final List<UpgradeBranch> UPGRADE_BRANCHES = List.of(
        new UpgradeBranch(Upgrade.THREADS, UpgradeColor.BLUE, 76, 68),
        new UpgradeBranch(Upgrade.PARALLEL, UpgradeColor.BLUE, 248, 68),
        new UpgradeBranch(Upgrade.SPEED, UpgradeColor.ORANGE, 120, 164),
        new UpgradeBranch(Upgrade.EFFICIENCY, UpgradeColor.GREEN, 162, 164),
        new UpgradeBranch(Upgrade.OVERCLOCK, UpgradeColor.PURPLE, 204, 164));

    private static final List<AbilityNode> ABILITY_NODES = List.of(
        new AbilityNode(Ability.SURVEY_PRIORITY, UpgradeColor.PURPLE, 28, 148, ABILITY_WIDTH),
        new AbilityNode(Ability.SURVEY_DISTRIBUTION, UpgradeColor.PURPLE, 28, 202, ABILITY_WIDTH),
        new AbilityNode(Ability.ITEM_ENRICHMENT, UpgradeColor.RED, 296, 148, ABILITY_WIDTH),
        new AbilityNode(Ability.FLUID_ENRICHMENT, UpgradeColor.RED, 296, 202, ABILITY_WIDTH),
        new AbilityNode(Ability.HYDROGEN_RECOVERY, UpgradeColor.GREEN, 162, 288, RECOVERY_WIDTH),
        new AbilityNode(Ability.HELIUM_RECOVERY, UpgradeColor.GREEN, 162, 340, RECOVERY_WIDTH));

    private final PagedWidget.Controller pages = new PagedWidget.Controller();
    private int requestedPage = PAGE_MILESTONES;
    private MilestoneEntry selectedMilestone = MilestoneEntry.PROGRESS_ENERGY;
    private NodeSelection selectedNode = NodeSelection.start();

    public ArcaneStarChartGui(ArcaneStarChartController machine) {
        super(machine);
    }

    @Override
    protected Flow createRightPanelGapRow(ModularPanel parent, PanelSyncManager sync) {
        var console = sync.syncedPanel(CONSOLE_PANEL, true, (manager, handler) -> createConsolePanel(parent, manager));
        return super.createRightPanelGapRow(parent, sync)
            .child(
                entryButton(
                    "arcaneMilestonesButton",
                    GTGuiTextures.TT_OVERLAY_BUTTON_FLAG,
                    milestoneTitle(),
                    () -> openConsole(console, PAGE_MILESTONES)))
            .child(
                entryButton(
                    "arcaneUpgradesButton",
                    GTGuiTextures.TT_OVERLAY_BUTTON_ARROW_BLUE_UP,
                    upgradesTitle(),
                    () -> openConsole(console, PAGE_UPGRADES)));
    }

    private void openConsole(IPanelHandler console, int page) {
        requestedPage = page;
        if (!console.isPanelOpen()) {
            console.openPanel();
        }
        if (pages.isInitialised()) {
            pages.setPage(page);
        }
    }

    private ModularPanel createConsolePanel(ModularPanel parent, PanelSyncManager sync) {
        ChartState state = ChartState.register(sync, multiblock, baseMetaTileEntity::getOwnerUuid);

        Dialog<?> panel = new Dialog<>(CONSOLE_PANEL, null);
        panel.relative(parent)
            .center()
            .size(PANEL_WIDTH, PANEL_HEIGHT)
            .background(GTGuiTextures.BACKGROUND_SPACE)
            .disableHoverBackground()
            .excludeAreaInRecipeViewer();
        panel.setDisablePanelsBelow(true)
            .setCloseOnOutOfBoundsClick(false);
        panel.child(
            ForgeOfGodsGuiUtil.panelCloseButton()
                .name("arcaneStarChartClose"));

        panel.child(createHeader(state));
        panel.child(
            new Rectangle().color(COLOR_DIVIDER)
                .asWidget()
                .pos(OUTER_PADDING, BODY_TOP - 4)
                .size(CONTENT_WIDTH, 1));

        PagedWidget<?> body = new PagedWidget<>().name("arcaneStarChartPages")
            .controller(pages)
            .initialPage(requestedPage)
            .pos(OUTER_PADDING, BODY_TOP)
            .size(CONTENT_WIDTH, BODY_HEIGHT)
            .addPage(createMilestonesPage(state))
            .addPage(createUpgradesPage(state));
        panel.child(body);
        return panel;
    }

    private ParentWidget<?> createHeader(ChartState state) {
        ParentWidget<?> header = new ParentWidget<>().pos(OUTER_PADDING, 6)
            .size(CONTENT_WIDTH, HEADER_HEIGHT);

        Flow tabs = Flow.row()
            .pos(0, 1)
            .coverChildrenWidth()
            .height(19)
            .childPadding(4)
            .child(tabButton(PAGE_MILESTONES, "arcaneTabMilestones", 66, IKey.lang(milestoneTitle())))
            .child(tabButton(PAGE_UPGRADES, "arcaneTabUpgrades", 88, IKey.lang(upgradesTitle())));
        header.child(tabs);

        header.child(
            IKey.lang("gtnr.machine.arcane_star_chart.name")
                .style(EnumChatFormatting.GOLD)
                .asWidget()
                .pos(176, 4)
                .size(152, 14)
                .textAlign(Alignment.Center)
                .shadow(true));

        header.child(
            IKey.dynamic(() -> pointsText(state.points()))
                .asWidget()
                .pos(336, 4)
                .size(146, 14)
                .textAlign(Alignment.CenterRight)
                .color(COLOR_TEXT_UNLOCKED)
                .shadow(true));
        return header;
    }

    private PageButton tabButton(int index, String name, int width, IKey label) {
        IDrawable active = new DrawableStack(
            GTGuiTextures.BUTTON_SPACE_PRESSED_32x16,
            new Rectangle().hollow(1)
                .color(COLOR_BORDER_SELECTED));
        IDrawable inactive = new DrawableStack(
            GTGuiTextures.BUTTON_SPACE_32x16,
            new Rectangle().hollow(1)
                .color(COLOR_BORDER_IDLE));
        return new PageButton(index, pages).name(name)
            .size(width, 18)
            .background(true, active)
            .background(false, inactive)
            .disableHoverBackground()
            .overlay(
                label
                    .color(
                        () -> pages.isInitialised() && pages.getActivePageIndex() == index ? COLOR_TEXT_UNLOCKED
                            : COLOR_TEXT_MUTED)
                    .scale(0.85f)
                    .shadow(true))
            .disableHoverOverlay();
    }

    private ParentWidget<?> createMilestonesPage(ChartState state) {
        ParentWidget<?> page = new ParentWidget<>().name("arcaneMilestonesPage")
            .size(CONTENT_WIDTH, BODY_HEIGHT);

        for (int i = 0; i < MILESTONE_ENTRIES.size(); i++) {
            MilestoneEntry entry = MILESTONE_ENTRIES.get(i);
            int col = i % 2;
            int row = i / 2;
            int x = col * (MILESTONE_CARD_WIDTH + MILESTONE_CARD_GAP);
            int y = row * (MILESTONE_CARD_HEIGHT + MILESTONE_CARD_GAP);
            page.child(createMilestoneCard(state, entry, x, y));
        }

        page.child(createMilestoneInspector(state));
        return page;
    }

    private ParentWidget<?> createMilestoneCard(ChartState state, MilestoneEntry entry, int x, int y) {
        Milestones art = entry.art();
        int iconHeight = 44;
        int iconWidth = Math.max(24, Math.round((float) art.getMainWidth() * iconHeight / art.getMainHeight()));

        ParentWidget<?> card = new ParentWidget<>().pos(x, y)
            .size(MILESTONE_CARD_WIDTH, MILESTONE_CARD_HEIGHT);

        card.child(
            new ButtonWidget<>().name("arcaneMilestoneCard_" + entry.key())
                .full()
                .disableThemeBackground(true)
                .disableHoverThemeBackground(true)
                .background(new DynamicDrawable(() -> cardBox(selectedMilestone == entry)))
                .disableHoverBackground()
                .clickSound(ForgeOfGodsGuiUtil.getButtonSound())
                .onMousePressed(button -> {
                    if (button != 0) return false;
                    selectedMilestone = entry;
                    return true;
                })
                .tooltip(tooltip -> tooltip.addLine(IKey.lang(entry.titleKey()))));

        card.child(
            art.getMainBackground()
                .asWidget()
                .pos((MILESTONE_CARD_WIDTH - iconWidth) / 2, 10)
                .size(iconWidth, iconHeight));

        card.child(
            centeredLine(
                IKey.lang(entry.titleKey())
                    .style(EnumChatFormatting.GOLD),
                8,
                59,
                MILESTONE_CARD_WIDTH - 16));

        card.child(
            centeredLine(
                IKey.dynamic(() -> milestoneCardStatus(state, entry))
                    .scale(0.85f),
                8,
                77,
                MILESTONE_CARD_WIDTH - 16).color(COLOR_TEXT_READY));

        card.child(
            centeredLine(
                IKey.dynamic(() -> milestoneSummaryText(state, entry))
                    .scale(0.8f),
                8,
                94,
                MILESTONE_CARD_WIDTH - 16).color(COLOR_TEXT_MUTED));

        card.child(progressBar(art, () -> milestoneFraction(state, entry), MILESTONE_CARD_WIDTH - 24).pos(12, 116));
        return card;
    }

    private ParentWidget<?> createMilestoneInspector(ChartState state) {
        ParentWidget<?> inspector = new ParentWidget<>().name("arcaneMilestoneInspector")
            .pos(INSPECTOR_X, 0)
            .size(INSPECTOR_WIDTH, BODY_HEIGHT)
            .background(insetBox(COLOR_BG_INSET, COLOR_BORDER_IDLE));

        for (MilestoneEntry entry : MILESTONE_ENTRIES) {
            Milestones art = entry.art();
            int symbolSize = 54;
            int symbolWidth = Math
                .max(28, Math.round((float) art.getSymbolWidth() * symbolSize / art.getSymbolHeight()));
            inspector.child(
                art.getSymbolBackground()
                    .asWidget()
                    .pos((INSPECTOR_WIDTH - symbolWidth) / 2, 16)
                    .size(symbolWidth, symbolSize)
                    .setEnabledIf(widget -> selectedMilestone == entry));
        }

        Flow column = Flow.column()
            .pos(12, 80)
            .width(INSPECTOR_WIDTH - 24)
            .coverChildrenHeight()
            .childPadding(7)
            .collapseDisabledChild();

        column.child(
            IKey.dynamic(() -> StatCollector.translateToLocal(selectedMilestone.titleKey()))
                .style(EnumChatFormatting.GOLD)
                .asWidget()
                .widthRel(1f)
                .textAlign(Alignment.Center)
                .shadow(true));

        column.child(
            IKey.dynamic(() -> milestoneCardStatus(state, selectedMilestone))
                .asWidget()
                .widthRel(1f)
                .textAlign(Alignment.Center)
                .color(COLOR_TEXT_READY)
                .shadow(true));

        column.child(
            IKey.dynamic(() -> milestoneSummaryText(state, selectedMilestone))
                .asWidget()
                .widthRel(1f)
                .textAlign(Alignment.Center)
                .color(COLOR_TEXT_MUTED)
                .shadow(true)
                .tooltipDynamic(tooltip -> {
                    String full = milestoneFullSummary(state, selectedMilestone);
                    if (!full.isEmpty()) tooltip.addLine(IKey.str(full));
                })
                .tooltipAutoUpdate(true));

        for (MilestoneEntry entry : MILESTONE_ENTRIES) {
            column.child(
                progressBar(entry.art(), () -> milestoneFraction(state, entry), INSPECTOR_WIDTH - 24)
                    .setEnabledIf(widget -> selectedMilestone == entry));
        }

        column.child(
            IKey.dynamic(() -> milestoneEarnedText(state, selectedMilestone))
                .asWidget()
                .widthRel(1f)
                .textAlign(Alignment.Center)
                .color(COLOR_TEXT_UNLOCKED)
                .shadow(true));

        column.child(
            IKey.dynamic(() -> milestoneFooterText(state, selectedMilestone))
                .scale(0.85f)
                .asWidget()
                .widthRel(1f)
                .textAlign(Alignment.Center)
                .color(COLOR_TEXT_MUTED)
                .shadow(true));

        inspector.child(column);
        return inspector;
    }

    private ParentWidget<?> createUpgradesPage(ChartState state) {
        ParentWidget<?> page = new ParentWidget<>().name("arcaneUpgradesPage")
            .size(CONTENT_WIDTH, BODY_HEIGHT);

        page.child(createUpgradeTreeViewport(state));
        page.child(createDimensionStrip(state));
        page.child(createNodeInspector(state));
        return page;
    }

    private ParentWidget<?> createUpgradeTreeViewport(ChartState state) {
        ParentWidget<?> frame = new ParentWidget<>().pos(0, 0)
            .size(TREE_COLUMN_WIDTH, TREE_VIEWPORT_HEIGHT)
            .background(
                new DrawableStack(
                    GTGuiTextures.BACKGROUND_STAR,
                    new Rectangle().hollow(1)
                        .color(COLOR_BORDER_IDLE)));

        int lastRank = UPGRADE_BRANCHES.stream()
            .mapToInt(UpgradeBranch::lastY)
            .max()
            .orElseThrow();
        int lastAbility = ABILITY_NODES.stream()
            .mapToInt(AbilityNode::y)
            .max()
            .orElseThrow();
        var scrollData = new VerticalScrollData();
        scrollData.setScrollSize(Math.max(lastRank, lastAbility) + 28);

        ScrollWidget<?> tree = new ScrollWidget<>(scrollData).name("arcaneUpgradeScroll")
            .pos(2, 2)
            .size(TREE_COLUMN_WIDTH - 4, TREE_VIEWPORT_HEIGHT - 4);

        addUpgradeConnections(tree, state);
        addAbilityConnections(tree, state);

        tree.child(
            treeButton(
                "arcaneUpgradeStart",
                START_NODE,
                IKey.lang(startTitle())
                    .color(
                        () -> state.treeActivated() ? COLOR_TEXT_UNLOCKED
                            : state.canActivate() ? COLOR_TEXT_READY : COLOR_TEXT_LOCKED),
                state::treeActivated,
                state::canActivate,
                NodeSelection.start()));

        tree.child(foundationNode(state));

        for (UpgradeBranch branch : UPGRADE_BRANCHES) {
            addRankNodes(tree, branch, state);
        }

        for (AbilityNode node : ABILITY_NODES) {
            Ability ability = node.ability();
            NodeSelection selection = NodeSelection.ability(ability);
            tree.child(
                treeButton(
                    "arcaneAbilityNode_" + enumKey(ability),
                    node.bounds(),
                    IKey.lang(abilityLabel(ability))
                        .color(
                            () -> state.hasAbility(ability) ? COLOR_TEXT_UNLOCKED
                                : state.canPurchaseAbility(ability) ? COLOR_TEXT_READY : COLOR_TEXT_LOCKED),
                    () -> state.hasAbility(ability),
                    () -> state.canPurchaseAbility(ability),
                    selection).tooltip(tooltip -> tooltip.addLine(IKey.str(abilityPrerequisiteText(ability)))));
        }

        frame.child(tree);
        return frame;
    }

    private void addRankNodes(ScrollWidget<?> tree, UpgradeBranch branch, ChartState state) {
        Upgrade upgrade = branch.upgrade();
        int labelWidth = 42;
        int labelX = branch.x() - labelWidth / 2;
        int labelY = branch.firstY() - 22;

        tree.child(
            centeredLine(
                IKey.lang(branchLabel(upgrade))
                    .style(EnumChatFormatting.GOLD)
                    .scale(0.75f),
                labelX,
                labelY,
                labelWidth).name("arcaneUpgradeBranch_" + enumKey(upgrade)));

        for (int rank = 1; rank <= upgrade.maxRank(); rank++) {
            int target = rank;
            NodeSelection selection = NodeSelection.upgrade(upgrade, target);
            tree.child(
                treeButton(
                    "arcaneMilestoneUpgrade_" + enumKey(upgrade) + "_" + target,
                    branch.bounds(target),
                    IKey.str(upgradeValue(upgrade, target))
                        .color(() -> {
                            int current = state.rank(upgrade);
                            if (current >= target) return COLOR_TEXT_UNLOCKED;
                            if (state.canPurchaseUpgrade(upgrade, target)) return COLOR_TEXT_READY;
                            return current + 1 == target ? COLOR_TEXT_MUTED : COLOR_TEXT_LOCKED;
                        }),
                    () -> state.rank(upgrade) >= target,
                    () -> state.canPurchaseUpgrade(upgrade, target),
                    selection).tooltip(
                        tooltip -> tooltip.addLine(
                            IKey.str(
                                StatCollector.translateToLocal(upgradeLabel(upgrade)) + " "
                                    + rankText(target, upgrade.maxRank())))));
        }
    }

    private static ParentWidget<?> foundationNode(ChartState state) {
        BooleanSupplier ready = state::foundationReady;
        var title = IKey.dynamic(
            () -> StatCollector.translateToLocal(
                // #tr gtnr.gui.arcane_star_chart.milestones.foundation_ready
                // # Foundation ready
                // # zh_CN 基础就绪
                // #tr gtnr.gui.arcane_star_chart.milestones.foundation_waiting
                // # Foundation locked
                // # zh_CN 基础待解锁
                ready.getAsBoolean() ? "gtnr.gui.arcane_star_chart.milestones.foundation_ready"
                    : "gtnr.gui.arcane_star_chart.milestones.foundation_waiting"));
        return new ParentWidget<>().name("arcaneUpgradeFoundation")
            .pos(FOUNDATION_NODE.left(), FOUNDATION_NODE.top())
            .size(FOUNDATION_NODE.width(), NODE_HEIGHT)
            .child(
                new DynamicDrawable(
                    () -> ready.getAsBoolean() ? GTGuiTextures.BUTTON_SPACE_PRESSED_32x16
                        : GTGuiTextures.BUTTON_SPACE_32x16).asWidget()
                            .size(FOUNDATION_NODE.width(), NODE_HEIGHT))
            .child(
                centeredLine(
                    title.color(() -> ready.getAsBoolean() ? COLOR_TEXT_UNLOCKED : COLOR_TEXT_LOCKED)
                        .scale(0.85f),
                    0,
                    4,
                    FOUNDATION_NODE.width()))
            .tooltip(
                tooltip -> tooltip.addLine(
                    IKey.lang(
                        // #tr gtnr.gui.arcane_star_chart.milestones.foundation_tip
                        // # Unlock the first thread and parallel to open the central branches.
                        // # zh_CN 解锁第一条线程和第一档并行后，开放中间三条分支。
                        "gtnr.gui.arcane_star_chart.milestones.foundation_tip")));
    }

    private ParentWidget<?> createDimensionStrip(ChartState state) {
        ParentWidget<?> strip = new ParentWidget<>().name("arcaneDimensionStrip")
            .pos(0, DIMENSION_STRIP_TOP)
            .size(TREE_COLUMN_WIDTH, DIMENSION_STRIP_HEIGHT)
            .background(insetBox(COLOR_BG_INSET, COLOR_BORDER_IDLE));

        strip.child(
            IKey.lang(recipeDimensionsTitle())
                .style(EnumChatFormatting.GOLD)
                .scale(0.85f)
                .asWidget()
                .pos(6, 4)
                .size(110, 12)
                .textAlign(Alignment.CenterLeft)
                .shadow(true));

        strip.child(
            IKey.dynamic(
                () -> state.treeActivated() ? StatCollector.translateToLocalFormatted(
                    // #tr gtnr.gui.arcane_star_chart.recipe_dimensions.current
                    // # Available through T%s
                    // # zh_CN 已开放至 T%s
                    "gtnr.gui.arcane_star_chart.recipe_dimensions.current",
                    state.recipeDimensionTier())
                    : StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.start_locked"))
                .scale(0.8f)
                .asWidget()
                .pos(120, 4)
                .size(TREE_COLUMN_WIDTH - 126, 12)
                .textAlign(Alignment.CenterRight)
                .color(() -> state.treeActivated() ? COLOR_TEXT_MUTED : COLOR_MISSING)
                .shadow(true));

        int maxTier = ArcaneStarChartMilestones.MAX_RECIPE_DIMENSION_TIER;
        for (int tier = 1; tier <= maxTier; tier++) {
            int target = tier;
            strip.child(
                connector(
                    dimensionNodeBounds(target - 1),
                    dimensionNodeBounds(target),
                    UpgradeColor.PURPLE,
                    () -> state.treeActivated() && state.recipeDimensionTier() >= target));
        }

        for (int tier = 0; tier <= maxTier; tier++) {
            int target = tier;
            NodeSelection selection = NodeSelection.dimension(target);
            strip.child(
                dimensionButton(
                    "arcaneRecipeDimension_" + target,
                    dimensionNodeBounds(target),
                    IKey.str("T" + target)
                        .color(() -> {
                            if (state.isDimensionUnlocked(target)) return COLOR_TEXT_UNLOCKED;
                            if (state.canUnlockDimension(target)) return COLOR_TEXT_READY;
                            return COLOR_TEXT_LOCKED;
                        }),
                    () -> state.isDimensionUnlocked(target),
                    () -> state.canUnlockDimension(target),
                    selection));
        }
        return strip;
    }

    private ParentWidget<?> createNodeInspector(ChartState state) {
        ParentWidget<?> inspector = new ParentWidget<>().name("arcaneNodeInspector")
            .pos(INSPECTOR_X, 0)
            .size(INSPECTOR_WIDTH, BODY_HEIGHT)
            .background(insetBox(COLOR_BG_INSET, COLOR_BORDER_IDLE));

        inspector.child(
            new DynamicDrawable(() -> accentBar(selectedNode)).asWidget()
                .pos(1, 1)
                .size(INSPECTOR_WIDTH - 2, 3));

        Flow details = Flow.column()
            .pos(8, 12)
            .width(INSPECTOR_WIDTH - 16)
            .coverChildrenHeight()
            .childPadding(7)
            .collapseDisabledChild();

        details.child(
            IKey.dynamic(() -> nodeCategoryText(state, selectedNode))
                .scale(0.85f)
                .asWidget()
                .widthRel(1f)
                .textAlign(Alignment.Center)
                .color(COLOR_TEXT_MUTED)
                .shadow(true));

        details.child(
            IKey.dynamic(() -> nodeTitleText(selectedNode))
                .style(EnumChatFormatting.GOLD)
                .asWidget()
                .widthRel(1f)
                .textAlign(Alignment.Center)
                .shadow(true));

        details.child(
            IKey.dynamic(() -> nodeDescriptionText(state, selectedNode))
                .scale(0.85f)
                .asWidget()
                .widthRel(1f)
                .textAlign(Alignment.Center)
                .color(COLOR_TEXT_READY)
                .shadow(true));

        details.child(
            new ProgressWidget().value(new DoubleSyncValue(() -> dimensionProgressFraction(state, selectedNode)))
                .texture(
                    GTGuiTextures.PROGRESSBAR_GODFORGE_MILESTONE_BACKGROUND,
                    Milestones.CONVERSION.getProgressBarMainOverlay(),
                    130)
                .direction(ProgressWidget.Direction.RIGHT)
                .size(INSPECTOR_WIDTH - 20, 7)
                .setEnabledIf(widget -> selectedNode.kind() == NodeKind.DIMENSION && selectedNode.param() > 0));

        details.child(
            IKey.dynamic(() -> nodeRequirementText(state, selectedNode))
                .scale(0.85f)
                .asWidget()
                .widthRel(1f)
                .textAlign(Alignment.Center)
                .color(() -> isRequirementMet(state, selectedNode) ? COLOR_MET : COLOR_MISSING)
                .shadow(true)
                .setEnabledIf(widget -> !nodeRequirementText(state, selectedNode).isEmpty()));

        details.child(
            IKey.dynamic(() -> nodeCostText(selectedNode))
                .scale(0.85f)
                .asWidget()
                .widthRel(1f)
                .textAlign(Alignment.Center)
                .color(COLOR_TEXT_UNLOCKED)
                .shadow(true));

        inspector.child(details);

        inspector.child(
            new ButtonWidget<>().name("arcaneNodeActionButton")
                .pos(10, BODY_HEIGHT - 30)
                .size(INSPECTOR_WIDTH - 20, 22)
                .disableThemeBackground(true)
                .disableHoverThemeBackground(true)
                .background(
                    new DynamicDrawable(
                        () -> state.canExecute(selectedNode)
                            ? new DrawableStack(
                                GTGuiTextures.BUTTON_SPACE_PRESSED_32x16,
                                new Rectangle().hollow(1)
                                    .color(COLOR_BORDER_READY))
                            : new DrawableStack(
                                GTGuiTextures.BUTTON_SPACE_32x16,
                                new Rectangle().hollow(1)
                                    .color(COLOR_BORDER_IDLE))))
                .disableHoverBackground()
                .overlay(
                    IKey.dynamic(() -> actionButtonLabel(state, selectedNode))
                        .color(() -> state.canExecute(selectedNode) ? COLOR_TEXT_UNLOCKED : COLOR_TEXT_MUTED)
                        .scale(0.85f)
                        .shadow(true))
                .disableHoverOverlay()
                .clickSound(ForgeOfGodsGuiUtil.getButtonSound())
                .onMousePressed(button -> {
                    if (button != 0 || !state.canExecute(selectedNode)) return false;
                    state.sendAction(selectedNode);
                    return true;
                }));

        return inspector;
    }

    private ButtonWidget<?> treeButton(String name, TreeNodeBounds bounds, IKey label, BooleanSupplier unlocked,
        BooleanSupplier ready, NodeSelection selection) {
        return nodeButton(
            name,
            bounds.left(),
            bounds.top(),
            bounds.width(),
            NODE_HEIGHT,
            label.shadow(true)
                .scale(0.85f),
            unlocked,
            ready,
            selection);
    }

    private ButtonWidget<?> dimensionButton(String name, TreeNodeBounds bounds, IKey label, BooleanSupplier unlocked,
        BooleanSupplier ready, NodeSelection selection) {
        return nodeButton(
            name,
            bounds.left(),
            bounds.top() - DIMENSION_NODE_HEIGHT / 2 + NODE_HEIGHT / 2,
            bounds.width(),
            DIMENSION_NODE_HEIGHT,
            label.shadow(true)
                .scale(0.8f),
            unlocked,
            ready,
            selection);
    }

    private ButtonWidget<?> nodeButton(String name, int x, int y, int width, int height, IKey label,
        BooleanSupplier unlocked, BooleanSupplier ready, NodeSelection selection) {
        IDrawable base = new DynamicDrawable(
            () -> unlocked.getAsBoolean() ? GTGuiTextures.BUTTON_SPACE_PRESSED_32x16
                : GTGuiTextures.BUTTON_SPACE_32x16);
        IDrawable border = new DynamicDrawable(() -> {
            if (selectedNode.equals(selection)) {
                return new Rectangle().hollow(1.5f)
                    .color(COLOR_BORDER_SELECTED);
            }
            if (ready.getAsBoolean()) {
                return new Rectangle().hollow(1f)
                    .color(COLOR_BORDER_READY);
            }
            return IDrawable.EMPTY;
        });
        return new ButtonWidget<>().name(name)
            .pos(x, y)
            .size(width, height)
            .disableThemeBackground(true)
            .disableHoverThemeBackground(true)
            .overlay(base, border, label)
            .disableHoverOverlay()
            .clickSound(ForgeOfGodsGuiUtil.getButtonSound())
            .onMousePressed(button -> {
                if (button != 0) return false;
                selectedNode = selection;
                return true;
            });
    }

    private static void addUpgradeConnections(ScrollWidget<?> tree, ChartState state) {
        for (UpgradeBranch branch : UPGRADE_BRANCHES) {
            Upgrade upgrade = branch.upgrade();
            var first = branch.bounds(1);
            if (upgrade == Upgrade.THREADS || upgrade == Upgrade.PARALLEL) {
                tree.child(connector(START_NODE, first, branch.color(), () -> state.rank(upgrade) > 0));
                tree.child(connector(first, FOUNDATION_NODE, branch.color(), state::foundationReady));
            } else {
                tree.child(connector(FOUNDATION_NODE, first, branch.color(), () -> state.rank(upgrade) > 0));
            }
            for (int next = 2; next <= upgrade.maxRank(); next++) {
                int target = next;
                tree.child(
                    connector(
                        branch.bounds(target - 1),
                        branch.bounds(target),
                        branch.color(),
                        () -> state.rank(upgrade) >= target));
            }
        }
    }

    private static void addAbilityConnections(ScrollWidget<?> tree, ChartState state) {
        for (AbilityNode node : ABILITY_NODES) {
            Ability ability = node.ability();
            TreeNodeBounds prerequisite;
            if (ability.prerequisiteAbility() != null) {
                prerequisite = ABILITY_NODES.stream()
                    .filter(parent -> parent.ability() == ability.prerequisiteAbility())
                    .findFirst()
                    .orElseThrow()
                    .bounds();
            } else {
                prerequisite = UPGRADE_BRANCHES.stream()
                    .filter(parent -> parent.upgrade() == ability.prerequisiteUpgrade())
                    .findFirst()
                    .orElseThrow()
                    .bounds(ability.prerequisiteRank());
            }
            tree.child(connector(prerequisite, node.bounds(), node.color(), () -> state.hasAbility(ability)));
        }
    }

    private static Widget<?> connector(TreeNodeBounds from, TreeNodeBounds to, UpgradeColor color,
        BooleanSupplier unlocked) {
        double dx = to.centerX() - from.centerX();
        double dy = to.centerY() - from.centerY();
        int length = (int) Math.round(Math.hypot(dx, dy));
        float angle = (float) (Math.atan2(dy, dx) - Math.PI / 2);
        var inactive = new RotatedDrawable(color.getConnector()).rotationRadian(angle);
        var active = new RotatedDrawable(color.getOpaqueConnector()).rotationRadian(angle);
        return new DynamicDrawable(() -> unlocked.getAsBoolean() ? active : inactive).asWidget()
            .pos(
                (int) Math.round((from.centerX() + to.centerX() - CONNECTOR_WIDTH) / 2.0),
                (int) Math.round((from.centerY() + to.centerY() - length) / 2.0))
            .size(CONNECTOR_WIDTH, length);
    }

    private static TreeNodeBounds dimensionNodeBounds(int tier) {
        return new TreeNodeBounds(17 + tier * DIMENSION_NODE_STEP, 29, DIMENSION_NODE_WIDTH);
    }

    private static ProgressWidget progressBar(Milestones art, DoubleSupplier progress, int width) {
        return new ProgressWidget().value(new DoubleSyncValue(progress))
            .texture(GTGuiTextures.PROGRESSBAR_GODFORGE_MILESTONE_BACKGROUND, art.getProgressBarMainOverlay(), 130)
            .direction(ProgressWidget.Direction.RIGHT)
            .size(width, 7);
    }

    private static ButtonWidget<?> entryButton(String name, IDrawable icon, String title, Runnable onPress) {
        return new ButtonWidget<>().name(name)
            .size(16)
            .background(GTGuiTextures.TT_BUTTON_CELESTIAL_32x32)
            .overlay(icon)
            .disableHoverBackground()
            .clickSound(ForgeOfGodsGuiUtil.getButtonSound())
            .onMousePressed(button -> {
                if (button != 0) return false;
                onPress.run();
                return true;
            })
            .tooltip(tooltip -> tooltip.addLine(IKey.lang(title)));
    }

    private static TextWidget<?> centeredLine(IKey label, int x, int y, int width) {
        return label.asWidget()
            .pos(x, y)
            .size(width, 12)
            .textAlign(Alignment.Center)
            .color(COLOR_TEXT_READY)
            .shadow(true);
    }

    private static IDrawable insetBox(int fillColor, int borderColor) {
        return new DrawableStack(
            new Rectangle().solid()
                .color(fillColor),
            new Rectangle().hollow(1)
                .color(borderColor));
    }

    private static IDrawable cardBox(boolean selected) {
        int border = selected ? COLOR_BORDER_SELECTED : COLOR_BORDER_IDLE;
        float thickness = selected ? 1.5f : 1f;
        return new DrawableStack(
            new Rectangle().solid()
                .color(COLOR_BG_CARD),
            new Rectangle().hollow(thickness)
                .color(border));
    }

    private static IDrawable accentBar(NodeSelection selection) {
        int color = switch (selection.kind()) {
            case START -> 0xFF55A8FF;
            case DIMENSION -> 0xFFB86BFF;
            case UPGRADE -> accentColor(
                UPGRADE_BRANCHES.stream()
                    .filter(branch -> branch.upgrade() == selection.upgrade())
                    .findFirst()
                    .orElseThrow()
                    .color());
            case ABILITY -> accentColor(
                ABILITY_NODES.stream()
                    .filter(node -> node.ability() == selection.ability())
                    .findFirst()
                    .orElseThrow()
                    .color());
        };
        return new Rectangle().solid()
            .color(color);
    }

    private static int accentColor(UpgradeColor color) {
        return switch (color) {
            case BLUE -> 0xFF55A8FF;
            case PURPLE -> 0xFFB86BFF;
            case ORANGE -> 0xFFFFA84C;
            case GREEN -> 0xFF55E6A5;
            case RED -> 0xFFFF6B7A;
        };
    }

    private static String milestoneCardStatus(ChartState state, MilestoneEntry entry) {
        if (entry == MilestoneEntry.FORMATION) {
            // #tr gtnr.gui.arcane_star_chart.inspector.formed
            // # Formed
            // # zh_CN 已成型
            // #tr gtnr.gui.arcane_star_chart.inspector.unformed
            // # Unformed
            // # zh_CN 未成型
            return StatCollector.translateToLocal(
                state.formed() ? "gtnr.gui.arcane_star_chart.inspector.formed"
                    : "gtnr.gui.arcane_star_chart.inspector.unformed");
        }
        Milestone milestone = entry.milestone();
        return rankText(state.milestoneLevel(milestone), milestone.maxLevel());
    }

    private static String milestoneSummaryText(ChartState state, MilestoneEntry entry) {
        if (entry == MilestoneEntry.FORMATION) {
            return formationStatus(state.formed());
        }
        return milestoneSummary(entry.milestone(), state.progress(entry.milestone()), true);
    }

    private static String milestoneFullSummary(ChartState state, MilestoneEntry entry) {
        if (entry == MilestoneEntry.FORMATION) return "";
        return milestoneSummary(entry.milestone(), state.progress(entry.milestone()), false);
    }

    private static double milestoneFraction(ChartState state, MilestoneEntry entry) {
        if (entry == MilestoneEntry.FORMATION) {
            return state.formed() ? 1.0 : 0.0;
        }
        Milestone milestone = entry.milestone();
        BigInteger amount = state.progress(milestone);
        int level = milestone.level(amount);
        if (level == milestone.maxLevel()) return 1.0;
        return amount.doubleValue() / milestone.nextThreshold(level)
            .doubleValue();
    }

    private static String milestoneEarnedText(ChartState state, MilestoneEntry entry) {
        int earned;
        if (entry == MilestoneEntry.FORMATION) {
            earned = state.formed() ? ArcaneStarChartMilestones.FORMATION_POINTS : 0;
        } else {
            int level = state.milestoneLevel(entry.milestone());
            earned = level * (level + 1) / 2;
        }
        // #tr gtnr.gui.arcane_star_chart.milestones.earned
        // # Points earned: %s
        // # zh_CN 已获得点数：%s
        return StatCollector.translateToLocalFormatted("gtnr.gui.arcane_star_chart.milestones.earned", earned);
    }

    private static String milestoneFooterText(ChartState state, MilestoneEntry entry) {
        if (entry == MilestoneEntry.FORMATION) {
            // #tr gtnr.gui.arcane_star_chart.milestones.start_requirement
            // # Activate the chart in the upgrade tree first.
            // # zh_CN 先在升级树中启用星图。
            return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.start_requirement");
        }
        Milestone milestone = entry.milestone();
        int level = state.milestoneLevel(milestone);
        if (level == milestone.maxLevel()) {
            // #tr gtnr.gui.arcane_star_chart.milestones.maxed
            // # Max rank
            // # zh_CN 已满级
            return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.maxed");
        }
        // #tr gtnr.gui.arcane_star_chart.milestones.next_award
        // # Next rank: +%s points
        // # zh_CN 下一档奖励：%s 点
        return StatCollector.translateToLocalFormatted("gtnr.gui.arcane_star_chart.milestones.next_award", level + 1);
    }

    private static String milestoneSummary(Milestone milestone, BigInteger amount, boolean compact) {
        String value = number(amount, compact);
        int level = milestone.level(amount);
        if (level < milestone.maxLevel()) value += " / " + number(milestone.nextThreshold(level), compact);
        return milestone == Milestone.ENERGY ? value + " EU" : value;
    }

    private static String nodeCategoryText(ChartState state, NodeSelection selection) {
        return switch (selection.kind()) {
            // #tr gtnr.gui.arcane_star_chart.inspector.category.start
            // # Activation
            // # zh_CN 星图启用
            case START -> StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.inspector.category.start");
            case UPGRADE -> rankText(
                selection.param(),
                selection.upgrade()
                    .maxRank());
            // #tr gtnr.gui.arcane_star_chart.inspector.category.ability
            // # Star Chart Ability
            // # zh_CN 星图特性
            case ABILITY -> StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.inspector.category.ability");
            // #tr gtnr.gui.arcane_star_chart.inspector.category.dimension
            // # Dimension Tier
            // # zh_CN 维度档位
            case DIMENSION -> StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.inspector.category.dimension")
                + " · T"
                + selection.param()
                + (state.isDimensionUnlocked(selection.param())
                    ? " (" + StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.unlocked") + ")"
                    : "");
        };
    }

    private static String nodeTitleText(NodeSelection selection) {
        return switch (selection.kind()) {
            case START -> StatCollector.translateToLocal(startTitle());
            case UPGRADE -> StatCollector.translateToLocal(upgradeLabel(selection.upgrade()));
            case ABILITY -> StatCollector.translateToLocal(abilityLabel(selection.ability()));
            // #tr gtnr.gui.arcane_star_chart.recipe_dimensions.detail
            // # Tier T%s recipes
            // # zh_CN T%s 维度配方
            case DIMENSION -> StatCollector
                .translateToLocalFormatted("gtnr.gui.arcane_star_chart.recipe_dimensions.detail", selection.param());
        };
    }

    private static String nodeDescriptionText(ChartState state, NodeSelection selection) {
        return switch (selection.kind()) {
            // #tr gtnr.gui.arcane_star_chart.milestones.start_description
            // # Opens T0 recipes and upgrades.
            // # zh_CN 开放 T0 配方、线程和并行。
            case START -> StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.start_description");
            case UPGRADE -> upgradeValue(selection.upgrade(), selection.param() - 1) + " → "
                + upgradeValue(selection.upgrade(), selection.param());
            case ABILITY -> abilityEffectText(selection.ability());
            case DIMENSION -> {
                int tier = selection.param();
                if (tier == 0) {
                    // #tr gtnr.gui.arcane_star_chart.recipe_dimensions.base
                    // # Activating the chart opens T0
                    // # zh_CN 启用星图后开放 T0
                    yield StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.recipe_dimensions.base");
                }
                // #tr gtnr.gui.arcane_star_chart.recipe_dimensions.simulations
                // # Completed simulations %s / %s
                // # zh_CN 完成模拟 %s / %s
                yield StatCollector.translateToLocalFormatted(
                    "gtnr.gui.arcane_star_chart.recipe_dimensions.simulations",
                    number(state.progress(Milestone.PARALLELS), true),
                    ArcaneStarChartMilestones.minimumSimulationsForDimensionTier(tier));
            }
        };
    }

    private static double dimensionProgressFraction(ChartState state, NodeSelection selection) {
        if (selection.kind() != NodeKind.DIMENSION || selection.param() <= 0) return 0.0;
        long required = ArcaneStarChartMilestones.minimumSimulationsForDimensionTier(selection.param());
        if (required <= 0) return 1.0;
        return Math.min(
            1.0,
            state.progress(Milestone.PARALLELS)
                .doubleValue() / required);
    }

    private static String nodeRequirementText(ChartState state, NodeSelection selection) {
        return switch (selection.kind()) {
            case ABILITY -> abilityPrerequisiteText(selection.ability());
            case DIMENSION -> selection.param() <= 0 ? ""
                // #tr gtnr.gui.arcane_star_chart.recipe_dimensions.previous
                // # Prerequisite T%s
                // # zh_CN 前置等级 T%s
                : StatCollector.translateToLocalFormatted(
                    "gtnr.gui.arcane_star_chart.recipe_dimensions.previous",
                    selection.param() - 1);
            case UPGRADE -> {
                Upgrade upgrade = selection.upgrade();
                if (upgrade != Upgrade.THREADS && upgrade != Upgrade.PARALLEL && !state.foundationReady()) {
                    yield StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.start_hint");
                }
                yield "";
            }
            case START -> state.formed() ? ""
                : StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.start_unformed");
        };
    }

    private static boolean isRequirementMet(ChartState state, NodeSelection selection) {
        return switch (selection.kind()) {
            case START -> state.formed();
            case UPGRADE -> {
                Upgrade upgrade = selection.upgrade();
                yield (upgrade == Upgrade.THREADS || upgrade == Upgrade.PARALLEL || state.foundationReady())
                    && state.rank(upgrade) + 1 >= selection.param();
            }
            case ABILITY -> {
                Ability ability = selection.ability();
                yield ability.prerequisiteAbility() != null ? state.hasAbility(ability.prerequisiteAbility())
                    : state.rank(ability.prerequisiteUpgrade()) >= ability.prerequisiteRank();
            }
            case DIMENSION -> selection.param() == 0 ? state.treeActivated()
                : state.treeActivated() && state.recipeDimensionTier() >= selection.param() - 1
                    && state.completedParallels()
                        >= ArcaneStarChartMilestones.minimumSimulationsForDimensionTier(selection.param());
        };
    }

    private static String nodeCostText(NodeSelection selection) {
        return switch (selection.kind()) {
            case START, DIMENSION -> StatCollector
                // #tr gtnr.gui.arcane_star_chart.inspector.free
                // # Cost: Free
                // # zh_CN 消耗：免费
                .translateToLocal("gtnr.gui.arcane_star_chart.inspector.free");
            case UPGRADE -> StatCollector.translateToLocalFormatted(
                // #tr gtnr.gui.arcane_star_chart.inspector.cost
                // # Cost: %s points
                // # zh_CN 消耗：%s 点
                "gtnr.gui.arcane_star_chart.inspector.cost",
                selection.upgrade()
                    .cost(selection.param() - 1));
            case ABILITY -> StatCollector.translateToLocalFormatted(
                "gtnr.gui.arcane_star_chart.inspector.cost",
                selection.ability()
                    .cost());
        };
    }

    private static String actionButtonLabel(ChartState state, NodeSelection selection) {
        return switch (selection.kind()) {
            case START -> startButtonLabel(state.treeActivated(), state.owner(), state.canActivate());
            case UPGRADE -> purchaseLabel(
                selection.upgrade(),
                selection.param(),
                state.rank(selection.upgrade()),
                state.points(),
                state.owner(),
                state.treeActivated(),
                state.canPurchaseUpgrade(selection.upgrade(), selection.param()));
            case ABILITY -> abilityPurchaseLabel(
                selection.ability(),
                state.hasAbility(selection.ability()),
                state.points(),
                state.owner(),
                state.canPurchaseAbility(selection.ability()));
            case DIMENSION -> recipeDimensionUnlockLabel(
                selection.param(),
                state.recipeDimensionTier(),
                state.treeActivated(),
                state.owner(),
                state.canUnlockDimension(selection.param()));
        };
    }

    private static String pointsText(int points) {
        // #tr gtnr.gui.arcane_star_chart.milestones.points
        // # Available points: %s
        // # zh_CN 可用点数：%s
        return StatCollector.translateToLocalFormatted("gtnr.gui.arcane_star_chart.milestones.points", points);
    }

    private static String milestoneTitle() {
        // #tr gtnr.gui.arcane_star_chart.milestones.title
        // # Milestones
        // # zh_CN 里程碑
        return "gtnr.gui.arcane_star_chart.milestones.title";
    }

    private static String upgradesTitle() {
        // #tr gtnr.gui.arcane_star_chart.tabs.upgrades
        // # Upgrades & Tiers
        // # zh_CN 升级与维度
        return "gtnr.gui.arcane_star_chart.tabs.upgrades";
    }

    private static String formationTitle() {
        // #tr gtnr.gui.arcane_star_chart.milestones.formation
        // # First formation
        // # zh_CN 首次成型
        return "gtnr.gui.arcane_star_chart.milestones.formation";
    }

    private static String recipeDimensionsTitle() {
        // #tr gtnr.gui.arcane_star_chart.recipe_dimensions.title
        // # Recipe dimensions
        // # zh_CN 配方维度
        return "gtnr.gui.arcane_star_chart.recipe_dimensions.title";
    }

    private static String startTitle() {
        // #tr gtnr.gui.arcane_star_chart.milestones.start
        // # Start the chart
        // # zh_CN 启用星图
        return "gtnr.gui.arcane_star_chart.milestones.start";
    }

    private static String formationStatus(boolean formed) {
        // #tr gtnr.gui.arcane_star_chart.milestones.formation_done
        // # Earned %s points
        // # zh_CN 已获得 %s 点
        // #tr gtnr.gui.arcane_star_chart.milestones.formation_pending
        // # Form once for %s points
        // # zh_CN 成型后获得 %s 点
        return StatCollector.translateToLocalFormatted(
            formed ? "gtnr.gui.arcane_star_chart.milestones.formation_done"
                : "gtnr.gui.arcane_star_chart.milestones.formation_pending",
            ArcaneStarChartMilestones.FORMATION_POINTS);
    }

    private static String rankText(int rank, int maxRank) {
        // #tr gtnr.gui.arcane_star_chart.milestones.rank
        // # Rank %s/%s
        // # zh_CN %s/%s 级
        return StatCollector.translateToLocalFormatted("gtnr.gui.arcane_star_chart.milestones.rank", rank, maxRank);
    }

    private static String milestoneLabel(Milestone milestone) {
        return switch (milestone) {
            // #tr gtnr.gui.arcane_star_chart.milestones.parallels
            // # Completed simulations
            // # zh_CN 完成模拟份数
            case PARALLELS -> "gtnr.gui.arcane_star_chart.milestones.parallels";
            // #tr gtnr.gui.arcane_star_chart.milestones.dimensions
            // # Distinct dimensions
            // # zh_CN 已探索维度数
            case DIMENSIONS -> "gtnr.gui.arcane_star_chart.milestones.dimensions";
            // #tr gtnr.gui.arcane_star_chart.milestones.energy
            // # Wireless EU spent
            // # zh_CN 累计无线耗电
            case ENERGY -> "gtnr.gui.arcane_star_chart.milestones.energy";
        };
    }

    private static String upgradeLabel(Upgrade upgrade) {
        return switch (upgrade) {
            // #tr gtnr.gui.arcane_star_chart.milestones.threads
            // # Recipe threads
            // # zh_CN 配方线程
            case THREADS -> "gtnr.gui.arcane_star_chart.milestones.threads";
            // #tr gtnr.gui.arcane_star_chart.milestones.parallel
            // # Parallels per thread
            // # zh_CN 每线程并行上限
            case PARALLEL -> "gtnr.gui.arcane_star_chart.milestones.parallel";
            // #tr gtnr.gui.arcane_star_chart.milestones.speed
            // # Processing speed
            // # zh_CN 处理速度
            case SPEED -> "gtnr.gui.arcane_star_chart.milestones.speed";
            // #tr gtnr.gui.arcane_star_chart.milestones.efficiency
            // # Startup EU discount
            // # zh_CN 启动能耗减免
            case EFFICIENCY -> "gtnr.gui.arcane_star_chart.milestones.efficiency";
            // #tr gtnr.gui.arcane_star_chart.milestones.overclock
            // # Overclock cap
            // # zh_CN 超频档位上限
            case OVERCLOCK -> "gtnr.gui.arcane_star_chart.milestones.overclock";
        };
    }

    private static String branchLabel(Upgrade upgrade) {
        return switch (upgrade) {
            // #tr gtnr.gui.arcane_star_chart.milestones.branch.threads
            // # Threads
            // # zh_CN 线程
            case THREADS -> "gtnr.gui.arcane_star_chart.milestones.branch.threads";
            // #tr gtnr.gui.arcane_star_chart.milestones.branch.parallel
            // # Parallel
            // # zh_CN 并行
            case PARALLEL -> "gtnr.gui.arcane_star_chart.milestones.branch.parallel";
            // #tr gtnr.gui.arcane_star_chart.milestones.branch.speed
            // # Speed
            // # zh_CN 加速
            case SPEED -> "gtnr.gui.arcane_star_chart.milestones.branch.speed";
            // #tr gtnr.gui.arcane_star_chart.milestones.branch.efficiency
            // # Efficiency
            // # zh_CN 节能
            case EFFICIENCY -> "gtnr.gui.arcane_star_chart.milestones.branch.efficiency";
            // #tr gtnr.gui.arcane_star_chart.milestones.branch.overclock
            // # Overclock
            // # zh_CN 超频
            case OVERCLOCK -> "gtnr.gui.arcane_star_chart.milestones.branch.overclock";
        };
    }

    private static String abilityLabel(Ability ability) {
        return switch (ability) {
            // #tr gtnr.gui.arcane_star_chart.milestones.survey_priority
            // # Explore
            // # zh_CN 新域优先
            case SURVEY_PRIORITY -> "gtnr.gui.arcane_star_chart.milestones.survey_priority";
            // #tr gtnr.gui.arcane_star_chart.milestones.survey_distribution
            // # Diversify
            // # zh_CN 分流排程
            case SURVEY_DISTRIBUTION -> "gtnr.gui.arcane_star_chart.milestones.survey_distribution";
            // #tr gtnr.gui.arcane_star_chart.milestones.hydrogen_recovery
            // # H₂ recycle
            // # zh_CN 氢回收
            case HYDROGEN_RECOVERY -> "gtnr.gui.arcane_star_chart.milestones.hydrogen_recovery";
            // #tr gtnr.gui.arcane_star_chart.milestones.helium_recovery
            // # He recycle
            // # zh_CN 氦回收
            case HELIUM_RECOVERY -> "gtnr.gui.arcane_star_chart.milestones.helium_recovery";
            // #tr gtnr.gui.arcane_star_chart.milestones.item_enrichment
            // # Extra items
            // # zh_CN 物品富集
            case ITEM_ENRICHMENT -> "gtnr.gui.arcane_star_chart.milestones.item_enrichment";
            // #tr gtnr.gui.arcane_star_chart.milestones.fluid_enrichment
            // # Extra fluids
            // # zh_CN 流体富集
            case FLUID_ENRICHMENT -> "gtnr.gui.arcane_star_chart.milestones.fluid_enrichment";
        };
    }

    private static String abilityEffectText(Ability ability) {
        return switch (ability) {
            // #tr gtnr.gui.arcane_star_chart.milestones.survey_priority_effect
            // # Try selected, unsurveyed dimensions first.
            // # zh_CN 优先处理所选维度中尚未完成模拟的维度。
            case SURVEY_PRIORITY -> StatCollector
                .translateToLocal("gtnr.gui.arcane_star_chart.milestones.survey_priority_effect");
            // #tr gtnr.gui.arcane_star_chart.milestones.survey_distribution_effect
            // # Prefer selected dimensions with no active thread.
            // # zh_CN 优先处理所选维度中暂无运行线程的维度。
            case SURVEY_DISTRIBUTION -> StatCollector
                .translateToLocal("gtnr.gui.arcane_star_chart.milestones.survey_distribution_effect");
            // #tr gtnr.gui.arcane_star_chart.milestones.hydrogen_recovery_effect
            // # Reduces startup hydrogen use by %s%%.
            // # zh_CN 启动时氢气用量减少 %s%%。
            case HYDROGEN_RECOVERY -> StatCollector.translateToLocalFormatted(
                "gtnr.gui.arcane_star_chart.milestones.hydrogen_recovery_effect",
                ArcaneStarChartMilestones.FUEL_RECOVERY_PERCENT);
            // #tr gtnr.gui.arcane_star_chart.milestones.helium_recovery_effect
            // # Reduces startup helium use by %s%%.
            // # zh_CN 启动时氦气用量减少 %s%%。
            case HELIUM_RECOVERY -> StatCollector.translateToLocalFormatted(
                "gtnr.gui.arcane_star_chart.milestones.helium_recovery_effect",
                ArcaneStarChartMilestones.FUEL_RECOVERY_PERCENT);
            // #tr gtnr.gui.arcane_star_chart.milestones.item_enrichment_effect
            // # Item outputs gain %s%%, rounded down.
            // # zh_CN 物品产量增加 %s%%，增量向下取整。
            case ITEM_ENRICHMENT -> StatCollector.translateToLocalFormatted(
                "gtnr.gui.arcane_star_chart.milestones.item_enrichment_effect",
                ArcaneStarChartMilestones.ENRICHMENT_PERCENT);
            // #tr gtnr.gui.arcane_star_chart.milestones.fluid_enrichment_effect
            // # Fluid outputs gain %s%%, rounded down.
            // # zh_CN 流体产量增加 %s%%，增量向下取整。
            case FLUID_ENRICHMENT -> StatCollector.translateToLocalFormatted(
                "gtnr.gui.arcane_star_chart.milestones.fluid_enrichment_effect",
                ArcaneStarChartMilestones.ENRICHMENT_PERCENT);
        };
    }

    private static String abilityPrerequisiteText(Ability ability) {
        Ability prerequisite = ability.prerequisiteAbility();
        if (prerequisite != null) {
            // #tr gtnr.gui.arcane_star_chart.milestones.ability_prerequisite
            // # Requires %s
            // # zh_CN 前置：%s
            return StatCollector.translateToLocalFormatted(
                "gtnr.gui.arcane_star_chart.milestones.ability_prerequisite",
                StatCollector.translateToLocal(abilityLabel(prerequisite)));
        }

        Upgrade upgrade = ability.prerequisiteUpgrade();
        int rank = ability.prerequisiteRank();
        // #tr gtnr.gui.arcane_star_chart.milestones.ability_prerequisite_rank
        // # Requires %s rank %s (%s)
        // # zh_CN 前置：%s %s 级（%s）
        return StatCollector.translateToLocalFormatted(
            "gtnr.gui.arcane_star_chart.milestones.ability_prerequisite_rank",
            StatCollector.translateToLocal(branchLabel(upgrade)),
            rank,
            upgradeValue(upgrade, rank));
    }

    private static String upgradeValue(Upgrade upgrade, int rank) {
        int value = upgrade.value(rank);
        return switch (upgrade) {
            case SPEED -> "+" + value + "%";
            case EFFICIENCY -> value + "%";
            default -> Integer.toString(value);
        };
    }

    private static String startButtonLabel(boolean active, boolean owner, boolean available) {
        if (active) {
            // #tr gtnr.gui.arcane_star_chart.milestones.activated
            // # Chart activated
            // # zh_CN 星图已启用
            return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.activated");
        }
        if (!owner) return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.owner_only");
        if (!available) {
            // #tr gtnr.gui.arcane_star_chart.milestones.start_unformed
            // # Form the chart first
            // # zh_CN 请先完成首次成型
            return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.start_unformed");
        }
        // #tr gtnr.gui.arcane_star_chart.milestones.start_free
        // # Activate for free
        // # zh_CN 免费启用
        return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.start_free");
    }

    private static String purchaseLabel(Upgrade upgrade, int target, int rank, int points, boolean owner,
        boolean active, boolean available) {
        if (rank >= target) {
            // #tr gtnr.gui.arcane_star_chart.milestones.unlocked
            // # Unlocked
            // # zh_CN 已解锁
            return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.unlocked");
        }
        if (!owner) {
            // #tr gtnr.gui.arcane_star_chart.milestones.owner_only
            // # Owner only
            // # zh_CN 仅机主可升级
            return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.owner_only");
        }
        if (!active) {
            // #tr gtnr.gui.arcane_star_chart.milestones.start_locked
            // # Activate the chart first
            // # zh_CN 请先启用星图
            return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.start_locked");
        }
        if (rank + 1 < target) {
            // #tr gtnr.gui.arcane_star_chart.milestones.previous_rank
            // # Unlock the previous rank
            // # zh_CN 请先解锁前一级
            return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.previous_rank");
        }
        int cost = upgrade.cost(target - 1);
        if (points < cost) {
            // #tr gtnr.gui.arcane_star_chart.milestones.need_points
            // # Need %s points
            // # zh_CN 需要 %s 点
            return StatCollector.translateToLocalFormatted("gtnr.gui.arcane_star_chart.milestones.need_points", cost);
        }
        if (!available) {
            // #tr gtnr.gui.arcane_star_chart.milestones.start_hint
            // # Unlock thread and parallel first
            // # zh_CN 先解锁线程和并行
            return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.start_hint");
        }
        // #tr gtnr.gui.arcane_star_chart.milestones.buy
        // # Unlock for %s points
        // # zh_CN 花费 %s 点解锁
        return StatCollector.translateToLocalFormatted("gtnr.gui.arcane_star_chart.milestones.buy", cost);
    }

    private static String abilityPurchaseLabel(Ability ability, boolean unlocked, int points, boolean owner,
        boolean available) {
        if (unlocked) return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.unlocked");
        if (!owner) return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.owner_only");
        if (points < ability.cost()) {
            return StatCollector
                .translateToLocalFormatted("gtnr.gui.arcane_star_chart.milestones.need_points", ability.cost());
        }
        if (!available) {
            // #tr gtnr.gui.arcane_star_chart.milestones.ability_locked
            // # Unlock the prerequisite first
            // # zh_CN 请先解锁前置节点
            return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.ability_locked");
        }
        return StatCollector.translateToLocalFormatted("gtnr.gui.arcane_star_chart.milestones.buy", ability.cost());
    }

    private static String recipeDimensionUnlockLabel(int tier, int currentTier, boolean active, boolean owner,
        boolean available) {
        if (!active) return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.start_locked");
        if (currentTier >= tier) {
            return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.unlocked");
        }
        if (!owner) return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.owner_only");
        if (tier > currentTier + 1) {
            return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.previous_rank");
        }
        if (!available) {
            // #tr gtnr.gui.arcane_star_chart.recipe_dimensions.insufficient_simulations
            // # More simulations required
            // # zh_CN 需要完成更多模拟
            return StatCollector
                .translateToLocal("gtnr.gui.arcane_star_chart.recipe_dimensions.insufficient_simulations");
        }
        // #tr gtnr.gui.arcane_star_chart.recipe_dimensions.unlock
        // # Unlock for free
        // # zh_CN 免费解锁
        return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.recipe_dimensions.unlock");
    }

    private static String enumKey(Enum<?> value) {
        return value.name()
            .toLowerCase(Locale.ROOT);
    }

    private static String number(BigInteger amount, boolean compact) {
        String digits = amount.toString();
        if (!compact || digits.length() <= 8) return digits;
        return digits.charAt(0) + "." + digits.substring(1, 3) + "e" + (digits.length() - 1);
    }

    private enum MilestoneEntry {

        PROGRESS_ENERGY(Milestone.ENERGY, Milestones.CHARGE),
        PROGRESS_PARALLELS(Milestone.PARALLELS, Milestones.CONVERSION),
        FORMATION(null, Milestones.CATALYST),
        PROGRESS_DIMENSIONS(Milestone.DIMENSIONS, Milestones.COMPOSITION);

        private final Milestone milestone;
        private final Milestones art;

        MilestoneEntry(Milestone milestone, Milestones art) {
            this.milestone = milestone;
            this.art = art;
        }

        private Milestone milestone() {
            return milestone;
        }

        private Milestones art() {
            return art;
        }

        private String key() {
            return milestone == null ? "formation" : enumKey(milestone);
        }

        private String titleKey() {
            return milestone == null ? formationTitle() : milestoneLabel(milestone);
        }
    }

    private enum NodeKind {
        START,
        UPGRADE,
        ABILITY,
        DIMENSION
    }

    private record NodeSelection(NodeKind kind, Upgrade upgrade, Ability ability, int param) {

        private static NodeSelection start() {
            return new NodeSelection(NodeKind.START, null, null, 0);
        }

        private static NodeSelection upgrade(Upgrade upgrade, int rank) {
            return new NodeSelection(NodeKind.UPGRADE, upgrade, null, rank);
        }

        private static NodeSelection ability(Ability ability) {
            return new NodeSelection(NodeKind.ABILITY, null, ability, 0);
        }

        private static NodeSelection dimension(int tier) {
            return new NodeSelection(NodeKind.DIMENSION, null, null, tier);
        }
    }

    private record TreeNodeBounds(int x, int y, int width) {

        private int left() {
            return x - width / 2;
        }

        private int top() {
            return y - NODE_HEIGHT / 2;
        }

        private double centerX() {
            return left() + width / 2.0;
        }

        private double centerY() {
            return top() + NODE_HEIGHT / 2.0;
        }
    }

    private record UpgradeBranch(Upgrade upgrade, UpgradeColor color, int x, int firstY) {

        private TreeNodeBounds bounds(int rank) {
            return new TreeNodeBounds(x, y(rank), NODE_WIDTH);
        }

        private int y(int rank) {
            return firstY + (rank - 1) * RANK_SPACING;
        }

        private int lastY() {
            return y(upgrade.maxRank());
        }
    }

    private record AbilityNode(Ability ability, UpgradeColor color, int x, int y, int width) {

        private TreeNodeBounds bounds() {
            return new TreeNodeBounds(x, y, width);
        }
    }

    private static final class ChartActionSyncHandler extends SyncHandler<ChartActionSyncHandler> {

        private final ArcaneStarChartController controller;

        private ChartActionSyncHandler(ArcaneStarChartController controller) {
            this.controller = controller;
            allowC2S();
        }

        private void send(NodeSelection selection) {
            syncToServer(0, buffer -> {
                buffer.writeByte(
                    selection.kind()
                        .ordinal());
                switch (selection.kind()) {
                    case UPGRADE -> {
                        buffer.writeByte(
                            selection.upgrade()
                                .ordinal());
                        buffer.writeByte(selection.param());
                    }
                    case ABILITY -> buffer.writeByte(
                        selection.ability()
                            .ordinal());
                    case DIMENSION -> buffer.writeByte(selection.param());
                    case START -> {}
                }
            });
        }

        @Override
        public void readOnClient(int id, PacketBuffer buf) {}

        @Override
        public void readOnServer(int id, PacketBuffer buf) throws IOException {
            if (id != 0) return;
            EntityPlayer player = getSyncManager().getPlayer();
            if (player == null) return;
            int kindOrdinal = buf.readUnsignedByte();
            NodeKind[] kinds = NodeKind.values();
            if (kindOrdinal >= kinds.length) return;
            switch (kinds[kindOrdinal]) {
                case START -> controller.activateMilestoneTree(player);
                case UPGRADE -> {
                    int upgradeOrdinal = buf.readUnsignedByte();
                    int rank = buf.readUnsignedByte();
                    Upgrade[] upgrades = Upgrade.values();
                    if (upgradeOrdinal < upgrades.length) {
                        controller.purchaseMilestoneUpgrade(player, upgrades[upgradeOrdinal], rank);
                    }
                }
                case ABILITY -> {
                    int abilityOrdinal = buf.readUnsignedByte();
                    Ability[] abilities = Ability.values();
                    if (abilityOrdinal < abilities.length) {
                        controller.purchaseMilestoneAbility(player, abilities[abilityOrdinal]);
                    }
                }
                case DIMENSION -> controller.unlockRecipeDimensionTier(player, buf.readUnsignedByte());
            }
        }
    }

    private static final class ChartState {

        private final IntSyncValue points;
        private final BooleanSyncValue owner;
        private final BooleanSyncValue formed;
        private final BooleanSyncValue treeActivated;
        private final IntSyncValue recipeDimensionTier;
        private final EnumMap<Milestone, GenericSyncValue<BigInteger, ?>> progress = new EnumMap<>(Milestone.class);
        private final EnumMap<Upgrade, IntSyncValue> ranks = new EnumMap<>(Upgrade.class);
        private final EnumMap<Ability, BooleanSyncValue> abilities = new EnumMap<>(Ability.class);
        private final ChartActionSyncHandler action;

        private ChartState(IntSyncValue points, BooleanSyncValue owner, BooleanSyncValue formed,
            BooleanSyncValue treeActivated, IntSyncValue recipeDimensionTier, ChartActionSyncHandler action) {
            this.points = points;
            this.owner = owner;
            this.formed = formed;
            this.treeActivated = treeActivated;
            this.recipeDimensionTier = recipeDimensionTier;
            this.action = action;
        }

        private static ChartState register(PanelSyncManager sync, ArcaneStarChartController controller,
            Supplier<java.util.UUID> ownerUuidSupplier) {
            var points = new IntSyncValue(controller::getMilestonePoints);
            var owner = new BooleanSyncValue(() -> {
                if (sync.isClient() || !sync.isInitialised()) return false;
                EntityPlayer player = sync.getPlayer();
                return player != null && player.getUniqueID()
                    .equals(ownerUuidSupplier.get());
            });
            var formed = new BooleanSyncValue(controller::hasMilestoneFormationReward);
            var treeActivated = new BooleanSyncValue(controller::isMilestoneTreeActivated);
            var recipeDimensionTier = new IntSyncValue(controller::getRecipeDimensionTier);
            var action = new ChartActionSyncHandler(controller);

            sync.syncValue("points", points);
            sync.syncValue("owner", owner);
            sync.syncValue("formation", formed);
            sync.syncValue("treeActivated", treeActivated);
            sync.syncValue("recipeDimensionTier", recipeDimensionTier);
            sync.syncValue("arcaneAction", action);

            ChartState state = new ChartState(points, owner, formed, treeActivated, recipeDimensionTier, action);
            for (Milestone milestone : Milestone.values()) {
                var value = GenericSyncValue.builder(BigInteger.class)
                    .getter(() -> controller.getMilestoneProgress(milestone))
                    .copyImmutable()
                    .equals(BigInteger::equals)
                    .serializer((buffer, amount) -> buffer.writeStringToBuffer(amount.toString()))
                    .deserializer(buffer -> new BigInteger(buffer.readStringFromBuffer(32767)))
                    .build();
                value.setValue(BigInteger.ZERO, false, false);
                sync.syncValue("progress_" + enumKey(milestone), value);
                state.progress.put(milestone, value);
            }
            for (Upgrade upgrade : Upgrade.values()) {
                var rank = new IntSyncValue(() -> controller.getMilestoneUpgradeRank(upgrade));
                sync.syncValue("rank_" + enumKey(upgrade), rank);
                state.ranks.put(upgrade, rank);
            }
            for (Ability ability : Ability.values()) {
                var unlocked = new BooleanSyncValue(() -> controller.hasMilestoneAbility(ability));
                sync.syncValue("ability_" + enumKey(ability), unlocked);
                state.abilities.put(ability, unlocked);
            }
            return state;
        }

        private int points() {
            return points.getIntValue();
        }

        private boolean owner() {
            return owner.getBoolValue();
        }

        private boolean formed() {
            return formed.getBoolValue();
        }

        private boolean treeActivated() {
            return treeActivated.getBoolValue();
        }

        private int recipeDimensionTier() {
            return recipeDimensionTier.getIntValue();
        }

        private BigInteger progress(Milestone milestone) {
            return progress.get(milestone)
                .getValue();
        }

        private int milestoneLevel(Milestone milestone) {
            return milestone.level(progress(milestone));
        }

        private long completedParallels() {
            BigInteger value = progress(Milestone.PARALLELS);
            return value.bitLength() < Long.SIZE ? value.longValue() : Long.MAX_VALUE;
        }

        private int rank(Upgrade upgrade) {
            return ranks.get(upgrade)
                .getIntValue();
        }

        private boolean hasAbility(Ability ability) {
            return abilities.get(ability)
                .getBoolValue();
        }

        private boolean foundationReady() {
            return rank(Upgrade.THREADS) > 0 && rank(Upgrade.PARALLEL) > 0;
        }

        private boolean canActivate() {
            return formed() && !treeActivated();
        }

        private boolean canPurchaseUpgrade(Upgrade upgrade, int target) {
            int current = rank(upgrade);
            if (!treeActivated() || target != current + 1 || target > upgrade.maxRank()) return false;
            if (points() < upgrade.cost(current)) return false;
            return foundationReady() || current == 0 && (upgrade == Upgrade.THREADS || upgrade == Upgrade.PARALLEL);
        }

        private boolean canPurchaseAbility(Ability ability) {
            if (!treeActivated() || hasAbility(ability) || points() < ability.cost()) return false;
            return ability.prerequisiteAbility() != null ? hasAbility(ability.prerequisiteAbility())
                : rank(ability.prerequisiteUpgrade()) >= ability.prerequisiteRank();
        }

        private boolean isDimensionUnlocked(int tier) {
            return treeActivated() && recipeDimensionTier() >= tier;
        }

        private boolean canUnlockDimension(int tier) {
            return treeActivated() && tier == recipeDimensionTier() + 1
                && tier <= ArcaneStarChartMilestones.MAX_RECIPE_DIMENSION_TIER
                && completedParallels() >= ArcaneStarChartMilestones.minimumSimulationsForDimensionTier(tier);
        }

        private boolean canExecute(NodeSelection selection) {
            if (!owner()) return false;
            return switch (selection.kind()) {
                case START -> canActivate();
                case UPGRADE -> canPurchaseUpgrade(selection.upgrade(), selection.param());
                case ABILITY -> canPurchaseAbility(selection.ability());
                case DIMENSION -> canUnlockDimension(selection.param());
            };
        }

        private void sendAction(NodeSelection selection) {
            action.send(selection);
        }
    }
}
