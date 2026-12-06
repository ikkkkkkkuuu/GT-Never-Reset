package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import java.math.BigInteger;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.IPanelHandler;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.drawable.DynamicDrawable;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.DoubleSyncValue;
import com.cleanroommc.modularui.value.sync.GenericSyncValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.InteractionSyncHandler;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.ScrollWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widget.scroll.VerticalScrollData;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.Dialog;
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

    private static final String MILESTONE_PANEL = "arcaneMilestones";
    private static final String UPGRADES_PANEL = "arcaneUpgrades";
    private static final String MILESTONE_DETAIL = "arcaneMilestoneDetail_";
    private static final String UPGRADE_DETAIL = "arcaneUpgradeDetail_";
    private static final String RECIPE_DIMENSIONS_PANEL = "arcaneRecipeDimensions";
    private static final String RECIPE_DIMENSION_DETAIL = "arcaneRecipeDimensionDetail_";
    private static final int CARD_WIDTH = 130;
    private static final int CARD_HEIGHT = 100;
    private static final int TREE_WIDTH = 400;
    private static final int TREE_HEIGHT = 304;
    private static final int NODE_WIDTH = 44;
    private static final int ABILITY_WIDTH = 55;
    private static final int NODE_HEIGHT = 19;
    private static final int RANK_SPACING = 35;
    private static final int CONNECTOR_WIDTH = 6;
    private static final TreeNodeBounds START_NODE = new TreeNodeBounds(194, 24, 78);
    private static final TreeNodeBounds FOUNDATION_NODE = new TreeNodeBounds(194, 117, 88);
    private static final TreeNodeBounds RECIPE_DIMENSION_BRANCH = new TreeNodeBounds(318, 24, 112);

    private static final List<MilestoneCard> MILESTONE_CARDS = List.of(
        new MilestoneCard(Milestone.ENERGY, Milestones.CHARGE, 27, 37),
        new MilestoneCard(Milestone.PARALLELS, Milestones.CONVERSION, 203, 37),
        new MilestoneCard(Milestone.DIMENSIONS, Milestones.COMPOSITION, 203, 147));
    private static final List<UpgradeBranch> UPGRADE_BRANCHES = List.of(
        new UpgradeBranch(Upgrade.THREADS, UpgradeColor.BLUE, 82, 76),
        new UpgradeBranch(Upgrade.PARALLEL, UpgradeColor.BLUE, 306, 76),
        new UpgradeBranch(Upgrade.SPEED, UpgradeColor.ORANGE, 137, 172),
        new UpgradeBranch(Upgrade.EFFICIENCY, UpgradeColor.GREEN, 194, 172),
        new UpgradeBranch(Upgrade.OVERCLOCK, UpgradeColor.PURPLE, 251, 172));
    private static final List<AbilityNode> ABILITY_NODES = List.of(
        new AbilityNode(Ability.SURVEY_PRIORITY, UpgradeColor.PURPLE, 29, 153),
        new AbilityNode(Ability.SURVEY_DISTRIBUTION, UpgradeColor.PURPLE, 29, 208),
        new AbilityNode(Ability.ITEM_ENRICHMENT, UpgradeColor.RED, 359, 153),
        new AbilityNode(Ability.FLUID_ENRICHMENT, UpgradeColor.RED, 359, 208),
        new AbilityNode(Ability.HYDROGEN_RECOVERY, UpgradeColor.GREEN, 194, 293),
        new AbilityNode(Ability.HELIUM_RECOVERY, UpgradeColor.GREEN, 194, 346));

    public ArcaneStarChartGui(ArcaneStarChartController machine) {
        super(machine);
    }

    @Override
    protected Flow createRightPanelGapRow(ModularPanel parent, PanelSyncManager sync) {
        var milestones = sync.syncedPanel(MILESTONE_PANEL, true, (manager, handler) -> createOverview(parent, manager));
        var upgrades = sync.syncedPanel(UPGRADES_PANEL, true, (manager, handler) -> createUpgradeTree(parent, manager));
        return super.createRightPanelGapRow(parent, sync).child(
            entryButton(milestones, "arcaneMilestonesButton", GTGuiTextures.TT_OVERLAY_BUTTON_FLAG, milestoneTitle()))
            .child(
                entryButton(
                    upgrades,
                    "arcaneUpgradesButton",
                    GTGuiTextures.TT_OVERLAY_BUTTON_ARROW_BLUE_UP,
                    upgradesTitle()));
    }

    private ModularPanel createOverview(ModularPanel parent, PanelSyncManager sync) {
        var panel = window(
            parent,
            MILESTONE_PANEL,
            360,
            260,
            GTGuiTextures.BACKGROUND_SPACE,
            "arcaneMilestoneOverviewClose");
        panel.child(
            line(
                IKey.lang(milestoneTitle())
                    .style(EnumChatFormatting.GOLD),
                112,
                9,
                136));
        panel.child(pointBalance(registerPoints(sync), 8, 9, 120));

        for (MilestoneCard card : MILESTONE_CARDS) {
            Milestone milestone = card.milestone();
            String key = enumKey(milestone);
            var progress = registerProgress(sync, milestone);
            var detail = sync.syncedPanel(
                MILESTONE_DETAIL + key,
                true,
                (manager, handler) -> createMilestoneDetail(panel, manager, card));
            panel.child(
                milestoneCard(
                    detail,
                    key,
                    milestoneLabel(milestone),
                    card.art(),
                    card.x(),
                    card.y(),
                    progress::fraction));
        }

        var formed = registerFormation(sync);
        var formationDetail = sync.syncedPanel(
            MILESTONE_DETAIL + "formation",
            true,
            (manager, handler) -> createFormationDetail(panel, manager));
        panel.child(
            milestoneCard(
                formationDetail,
                "formation",
                formationTitle(),
                Milestones.CATALYST,
                27,
                147,
                () -> formed.getBoolValue() ? 1.0 : 0.0));
        return panel;
    }

    private ModularPanel createMilestoneDetail(ModularPanel parent, PanelSyncManager sync, MilestoneCard card) {
        Milestone milestone = card.milestone();
        var progress = registerProgress(sync, milestone);
        var panel = window(
            parent,
            MILESTONE_DETAIL + enumKey(milestone),
            174,
            146,
            GTGuiTextures.BACKGROUND_GLOW_WHITE,
            "arcaneMilestoneDetailClose");
        panel.child(symbol(card.art()));
        panel.child(
            line(
                IKey.lang(milestoneLabel(milestone))
                    .style(EnumChatFormatting.GOLD),
                12,
                21,
                150));
        panel.child(line(IKey.dynamic(progress::rankText), 12, 43, 150));
        panel.child(
            line(IKey.dynamic(progress::compactSummary), 6, 61, 162)
                .tooltipDynamic(tooltip -> tooltip.addLine(IKey.str(progress.fullSummary())))
                .tooltipAutoUpdate(true));
        panel.child(progressBar(card.art(), progress::fraction, 130).pos(22, 80));
        panel.child(line(IKey.dynamic(progress::earnedText), 12, 95, 150));
        panel.child(line(IKey.dynamic(progress::nextAwardText), 12, 113, 150));
        return panel;
    }

    private ModularPanel createFormationDetail(ModularPanel parent, PanelSyncManager sync) {
        var formed = registerFormation(sync);
        var panel = window(
            parent,
            MILESTONE_DETAIL + "formation",
            174,
            146,
            GTGuiTextures.BACKGROUND_GLOW_WHITE,
            "arcaneMilestoneDetailClose");
        panel.child(symbol(Milestones.CATALYST));
        panel.child(
            line(
                IKey.lang(formationTitle())
                    .style(EnumChatFormatting.GOLD),
                12,
                23,
                150));
        panel.child(line(IKey.dynamic(() -> formationStatus(formed.getBoolValue())), 12, 51, 150));
        panel.child(progressBar(Milestones.CATALYST, () -> formed.getBoolValue() ? 1.0 : 0.0, 130).pos(22, 72));
        panel.child(
            line(
                // #tr gtnr.gui.arcane_star_chart.milestones.start_requirement
                // # Activate the chart in the upgrade tree first.
                // # zh_CN 先在升级树中启用星图。
                IKey.lang("gtnr.gui.arcane_star_chart.milestones.start_requirement"),
                8,
                97,
                158));
        return panel;
    }

    private static ParentWidget<?> milestoneCard(IPanelHandler detail, String key, String title, Milestones art, int x,
        int y, DoubleSupplier progress) {
        return new ParentWidget<>().pos(x, y)
            .size(CARD_WIDTH, CARD_HEIGHT)
            .child(
                new ButtonWidget<>().name("arcaneMilestoneCard_" + key)
                    .size(art.getMainWidth(), art.getMainHeight())
                    .horizontalCenter()
                    .background(art.getMainBackground())
                    .disableHoverBackground()
                    .clickSound(ForgeOfGodsGuiUtil.getButtonSound())
                    .onMousePressed(button -> open(detail, button))
                    .tooltip(tooltip -> tooltip.addLine(IKey.lang(title))))
            .child(
                line(
                    IKey.lang(title)
                        .style(EnumChatFormatting.GOLD),
                    0,
                    30,
                    CARD_WIDTH))
            .child(progressBar(art, progress, CARD_WIDTH).pos(0, 48));
    }

    private static ProgressWidget progressBar(Milestones art, DoubleSupplier progress, int width) {
        return new ProgressWidget().value(new DoubleSyncValue(progress))
            .texture(GTGuiTextures.PROGRESSBAR_GODFORGE_MILESTONE_BACKGROUND, art.getProgressBarMainOverlay(), 130)
            .direction(ProgressWidget.Direction.RIGHT)
            .size(width, 7);
    }

    private static Widget<?> symbol(Milestones art) {
        return art.getSymbolBackground()
            .asWidget()
            .size(art.getSymbolWidth(), art.getSymbolHeight())
            .center();
    }

    private ModularPanel createUpgradeTree(ModularPanel parent, PanelSyncManager sync) {
        var panel = window(
            parent,
            UPGRADES_PANEL,
            TREE_WIDTH,
            TREE_HEIGHT,
            GTGuiTextures.BACKGROUND_STAR,
            "arcaneUpgradeTreeClose");
        panel.child(
            line(
                IKey.lang(upgradesTitle())
                    .style(EnumChatFormatting.GOLD),
                145,
                10,
                110));
        panel.child(pointBalance(registerPoints(sync), 8, 10, 92));

        var activation = registerActivation(sync);
        var startDetail = sync
            .syncedPanel("arcaneUpgradeStartDetail", true, (manager, handler) -> createStartDetail(panel, manager));
        var recipeTier = registerRecipeDimensionTier(sync);
        var recipeDimensions = sync
            .syncedPanel(RECIPE_DIMENSIONS_PANEL, true, (manager, handler) -> createRecipeDimensions(panel, manager));
        var ranks = new EnumMap<Upgrade, IntSyncValue>(Upgrade.class);
        for (UpgradeBranch branch : UPGRADE_BRANCHES) {
            ranks.put(branch.upgrade(), registerRank(sync, branch.upgrade()));
        }
        var abilities = new EnumMap<Ability, BooleanSyncValue>(Ability.class);
        for (AbilityNode node : ABILITY_NODES) {
            abilities.put(node.ability(), registerAbility(sync, node.ability()));
        }

        int lastRank = UPGRADE_BRANCHES.stream()
            .mapToInt(UpgradeBranch::lastY)
            .max()
            .orElseThrow();
        int lastAbility = ABILITY_NODES.stream()
            .mapToInt(AbilityNode::y)
            .max()
            .orElseThrow();
        var scrollData = new VerticalScrollData();
        scrollData.setScrollSize(Math.max(lastRank, lastAbility) + 22);
        var tree = new ScrollWidget<>(scrollData).name("arcaneUpgradeScroll")
            .pos(6, 29)
            .size(TREE_WIDTH - 12, TREE_HEIGHT - 36);
        addUpgradeConnections(tree, ranks);
        addAbilityConnections(tree, abilities);
        tree.child(connector(START_NODE, RECIPE_DIMENSION_BRANCH, UpgradeColor.PURPLE, activation::getBoolValue));
        tree.child(
            treeButton(
                "arcaneUpgradeStart",
                START_NODE,
                IKey.lang(startTitle())
                    .style(EnumChatFormatting.GOLD),
                activation::getBoolValue,
                startDetail));
        tree.child(
            treeButton(
                "arcaneDimensionBranchButton",
                RECIPE_DIMENSION_BRANCH,
                IKey.dynamic(
                    () -> activation.getBoolValue() ? StatCollector.translateToLocalFormatted(
                        // #tr gtnr.gui.arcane_star_chart.recipe_dimensions.branch
                        // # Recipe dimensions T%s
                        // # zh_CN 配方维度 T%s
                        "gtnr.gui.arcane_star_chart.recipe_dimensions.branch",
                        recipeTier.getIntValue()) : StatCollector.translateToLocal(recipeDimensionsTitle()))
                    .style(EnumChatFormatting.GOLD),
                activation::getBoolValue,
                recipeDimensions));
        tree.child(foundationNode(ranks));

        for (UpgradeBranch branch : UPGRADE_BRANCHES) {
            addRankNodes(tree, panel, sync, branch, ranks.get(branch.upgrade()));
        }
        for (AbilityNode node : ABILITY_NODES) {
            String key = enumKey(node.ability());
            var unlocked = abilities.get(node.ability());
            var detail = sync.syncedPanel(
                "arcaneAbilityDetail_" + key,
                true,
                (manager, handler) -> createAbilityDetail(panel, manager, node));
            tree.child(
                treeButton(
                    "arcaneAbilityNode_" + key,
                    node.bounds(),
                    IKey.lang(abilityLabel(node.ability()))
                        .color(() -> unlocked.getBoolValue() ? 0xFFFFCF66 : 0xFFFFFFFF),
                    unlocked::getBoolValue,
                    detail).tooltip(tooltip -> tooltip.addLine(IKey.str(abilityPrerequisiteText(node.ability())))));
        }
        panel.child(tree);
        return panel;
    }

    private void addRankNodes(ScrollWidget<?> tree, ModularPanel panel, PanelSyncManager sync, UpgradeBranch branch,
        IntSyncValue rank) {
        Upgrade upgrade = branch.upgrade();
        int titleY = branch.firstY() - 23;
        int titleX = branch.x() - 27;
        tree.child(
            line(
                IKey.lang(branchLabel(upgrade))
                    .style(EnumChatFormatting.GOLD)
                    .scale(0.8f),
                titleX,
                titleY,
                54).name("arcaneUpgradeBranch_" + enumKey(upgrade)));
        for (int next = 1; next <= upgrade.maxRank(); next++) {
            int target = next;
            String key = nodeKey(upgrade, target);
            var detail = sync.syncedPanel(
                UPGRADE_DETAIL + key,
                true,
                (manager, handler) -> createUpgradeDetail(panel, manager, branch, target));
            tree.child(
                treeButton(
                    "arcaneMilestoneUpgrade_" + key,
                    branch.bounds(target),
                    IKey.str(upgradeValue(upgrade, target))
                        .color(
                            () -> rank.getIntValue() >= target ? 0xFFFFCF66
                                : rank.getIntValue() + 1 == target ? 0xFFFFFFFF : 0xFFC6B7D0),
                    () -> rank.getIntValue() >= target,
                    detail).tooltip(
                        tooltip -> tooltip.addLine(
                            IKey.str(
                                StatCollector.translateToLocal(upgradeLabel(upgrade)) + " "
                                    + rankText(target, upgrade.maxRank())))));
        }
    }

    private static ParentWidget<?> foundationNode(EnumMap<Upgrade, IntSyncValue> ranks) {
        BooleanSupplier ready = () -> foundationReady(ranks);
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
                line(title.color(() -> ready.getAsBoolean() ? 0xFFFFCF66 : 0xFFC6B7D0), 0, 3, FOUNDATION_NODE.width()))
            .tooltip(
                tooltip -> tooltip.addLine(
                    IKey.lang(
                        // #tr gtnr.gui.arcane_star_chart.milestones.foundation_tip
                        // # Unlock the first thread and parallel to open the central branches.
                        // # zh_CN 解锁第一条线程和第一档并行后，开放中间三条分支。
                        "gtnr.gui.arcane_star_chart.milestones.foundation_tip")));
    }

    private static boolean foundationReady(EnumMap<Upgrade, IntSyncValue> ranks) {
        return ranks.get(Upgrade.THREADS)
            .getIntValue() > 0
            && ranks.get(Upgrade.PARALLEL)
                .getIntValue() > 0;
    }

    private static void addUpgradeConnections(ScrollWidget<?> tree, EnumMap<Upgrade, IntSyncValue> ranks) {
        for (UpgradeBranch branch : UPGRADE_BRANCHES) {
            Upgrade upgrade = branch.upgrade();
            var rank = ranks.get(upgrade);
            var first = branch.bounds(1);
            if (upgrade == Upgrade.THREADS || upgrade == Upgrade.PARALLEL) {
                tree.child(connector(START_NODE, first, branch.color(), () -> rank.getIntValue() > 0));
                tree.child(connector(first, FOUNDATION_NODE, branch.color(), () -> foundationReady(ranks)));
            } else {
                tree.child(connector(FOUNDATION_NODE, first, branch.color(), () -> rank.getIntValue() > 0));
            }
            for (int next = 2; next <= upgrade.maxRank(); next++) {
                int target = next;
                tree.child(
                    connector(
                        branch.bounds(target - 1),
                        branch.bounds(target),
                        branch.color(),
                        () -> rank.getIntValue() >= target));
            }
        }
    }

    private static void addAbilityConnections(ScrollWidget<?> tree, EnumMap<Ability, BooleanSyncValue> abilities) {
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
            tree.child(connector(prerequisite, node.bounds(), node.color(), abilities.get(ability)::getBoolValue));
        }
    }

    private static ButtonWidget<?> treeButton(String name, TreeNodeBounds bounds, IKey label, BooleanSupplier unlocked,
        IPanelHandler detail) {
        return new ButtonWidget<>().name(name)
            .pos(bounds.left(), bounds.top())
            .size(bounds.width(), NODE_HEIGHT)
            .disableThemeBackground(true)
            .disableHoverThemeBackground(true)
            .overlay(
                new DynamicDrawable(
                    () -> unlocked.getAsBoolean() ? GTGuiTextures.BUTTON_SPACE_PRESSED_32x16
                        : GTGuiTextures.BUTTON_SPACE_32x16),
                label.shadow(true)
                    .scale(0.9f))
            .clickSound(ForgeOfGodsGuiUtil.getButtonSound())
            .onMousePressed(button -> open(detail, button));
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

    private ModularPanel createRecipeDimensions(ModularPanel parent, PanelSyncManager sync) {
        int width = 238;
        int height = 256;
        int maxTier = ArcaneStarChartMilestones.MAX_RECIPE_DIMENSION_TIER;
        var panel = window(
            parent,
            RECIPE_DIMENSIONS_PANEL,
            width,
            height,
            GTGuiTextures.BACKGROUND_STAR,
            "arcaneRecipeDimensionsClose");
        var active = registerActivation(sync);
        var currentTier = registerRecipeDimensionTier(sync);
        panel.child(
            line(
                IKey.lang(recipeDimensionsTitle())
                    .style(EnumChatFormatting.GOLD),
                12,
                10,
                width - 24));
        panel.child(
            line(
                IKey.dynamic(
                    () -> active.getBoolValue() ? StatCollector.translateToLocalFormatted(
                        // #tr gtnr.gui.arcane_star_chart.recipe_dimensions.current
                        // # Available through T%s
                        // # zh_CN 已开放至 T%s
                        "gtnr.gui.arcane_star_chart.recipe_dimensions.current",
                        currentTier.getIntValue())
                        : StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.start_locked")),
                8,
                27,
                width - 16));

        var scrollData = new VerticalScrollData();
        scrollData.setScrollSize(recipeDimensionNodeBounds(maxTier).y() + 21);
        var tree = new ScrollWidget<>(scrollData).name("arcaneRecipeDimensionsScroll")
            .pos(6, 45)
            .size(width - 12, height - 52);
        for (int tier = 1; tier <= maxTier; tier++) {
            int target = tier;
            tree.child(
                connector(
                    recipeDimensionNodeBounds(target - 1),
                    recipeDimensionNodeBounds(target),
                    UpgradeColor.PURPLE,
                    () -> active.getBoolValue() && currentTier.getIntValue() >= target));
        }
        for (int tier = 0; tier <= maxTier; tier++) {
            int target = tier;
            var bounds = recipeDimensionNodeBounds(target);
            var detail = sync.syncedPanel(
                RECIPE_DIMENSION_DETAIL + target,
                true,
                (manager, handler) -> createRecipeDimensionDetail(panel, manager, target));
            BooleanSupplier unlocked = () -> active.getBoolValue() && currentTier.getIntValue() >= target;
            tree.child(
                treeButton(
                    "arcaneRecipeDimension_" + target,
                    bounds,
                    IKey.str("T" + target)
                        .color(() -> unlocked.getAsBoolean() ? 0xFFFFCF66 : 0xFFC6B7D0),
                    unlocked,
                    detail));
            tree.child(
                line(
                    IKey.dynamic(
                        () -> StatCollector.translateToLocal(
                            // #tr gtnr.gui.arcane_star_chart.recipe_dimensions.locked
                            // # Locked
                            // # zh_CN 未解锁
                            unlocked.getAsBoolean() ? "gtnr.gui.arcane_star_chart.milestones.unlocked"
                                : "gtnr.gui.arcane_star_chart.recipe_dimensions.locked")),
                    150,
                    bounds.top() + 3,
                    63));
        }
        panel.child(tree);
        return panel;
    }

    private ModularPanel createRecipeDimensionDetail(ModularPanel parent, PanelSyncManager sync, int tier) {
        var active = registerActivation(sync);
        var currentTier = registerRecipeDimensionTier(sync);
        var owner = registerOwner(sync);
        var completed = registerProgress(sync, Milestone.PARALLELS).amount();
        var available = new BooleanSyncValue(() -> multiblock.canUnlockRecipeDimensionTier(tier));
        sync.syncValue("available", available);
        var panel = window(
            parent,
            RECIPE_DIMENSION_DETAIL + tier,
            218,
            133,
            UpgradeColor.PURPLE.getBackground(),
            "arcaneRecipeDimensionDetailClose");
        panel.child(
            line(
                IKey.lang(
                    // #tr gtnr.gui.arcane_star_chart.recipe_dimensions.detail
                    // # Tier T%s recipes
                    // # zh_CN T%s 维度配方
                    "gtnr.gui.arcane_star_chart.recipe_dimensions.detail",
                    tier)
                    .style(EnumChatFormatting.GOLD),
                10,
                14,
                198));
        if (tier == 0) {
            panel.child(
                line(
                    IKey.lang(
                        // #tr gtnr.gui.arcane_star_chart.recipe_dimensions.base
                        // # Activating the chart opens T0
                        // # zh_CN 启用星图后开放 T0
                        "gtnr.gui.arcane_star_chart.recipe_dimensions.base"),
                    10,
                    54,
                    198));
        } else {
            panel.child(
                line(
                    IKey.lang(
                        // #tr gtnr.gui.arcane_star_chart.recipe_dimensions.previous
                        // # Prerequisite T%s
                        // # zh_CN 前置等级 T%s
                        "gtnr.gui.arcane_star_chart.recipe_dimensions.previous",
                        tier - 1),
                    10,
                    41,
                    198));
            panel.child(
                line(
                    IKey.dynamic(
                        () -> StatCollector.translateToLocalFormatted(
                            // #tr gtnr.gui.arcane_star_chart.recipe_dimensions.simulations
                            // # Completed simulations %s / %s
                            // # zh_CN 完成模拟 %s / %s
                            "gtnr.gui.arcane_star_chart.recipe_dimensions.simulations",
                            completed.getValue(),
                            ArcaneStarChartMilestones.minimumSimulationsForDimensionTier(tier)))
                        .scale(0.85f),
                    8,
                    64,
                    202));
        }
        panel.child(
            confirmButton(
                "arcaneRecipeDimensionUnlock_" + tier,
                50,
                95,
                () -> recipeDimensionUnlockLabel(
                    tier,
                    currentTier.getIntValue(),
                    active.getBoolValue(),
                    owner.getBoolValue(),
                    available.getBoolValue()),
                () -> owner.getBoolValue() && available.getBoolValue(),
                () -> multiblock.unlockRecipeDimensionTier(sync.getPlayer(), tier)));
        return panel;
    }

    private static TreeNodeBounds recipeDimensionNodeBounds(int tier) {
        return new TreeNodeBounds(113, 24 + tier * RANK_SPACING, NODE_WIDTH);
    }

    private static String recipeDimensionUnlockLabel(int tier, int currentTier, boolean active, boolean owner,
        boolean available) {
        if (!active) return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.start_locked");
        if (currentTier >= tier)
            return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.unlocked");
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

    private IntSyncValue registerRecipeDimensionTier(PanelSyncManager sync) {
        var tier = new IntSyncValue(multiblock::getRecipeDimensionTier);
        sync.syncValue("recipeDimensionTier", tier);
        return tier;
    }

    private static String recipeDimensionsTitle() {
        // #tr gtnr.gui.arcane_star_chart.recipe_dimensions.title
        // # Recipe dimensions
        // # zh_CN 配方维度
        return "gtnr.gui.arcane_star_chart.recipe_dimensions.title";
    }

    private ModularPanel createStartDetail(ModularPanel parent, PanelSyncManager sync) {
        var active = registerActivation(sync);
        var owner = registerOwner(sync);
        var available = new BooleanSyncValue(multiblock::canActivateMilestoneTree);
        sync.syncValue("available", available);
        var panel = window(
            parent,
            "arcaneUpgradeStartDetail",
            188,
            112,
            UpgradeColor.BLUE.getBackground(),
            "arcaneUpgradeStartClose");
        panel.child(
            line(
                IKey.lang(startTitle())
                    .style(EnumChatFormatting.GOLD),
                15,
                13,
                158));
        panel.child(
            line(
                // #tr gtnr.gui.arcane_star_chart.milestones.start_description
                // # Opens T0 recipes and upgrades.
                // # zh_CN 开放 T0 配方、线程和并行。
                IKey.lang("gtnr.gui.arcane_star_chart.milestones.start_description"),
                10,
                42,
                168));
        panel.child(
            confirmButton(
                "arcaneUpgradeActivate",
                35,
                75,
                () -> startButtonLabel(active.getBoolValue(), owner.getBoolValue(), available.getBoolValue()),
                () -> owner.getBoolValue() && available.getBoolValue(),
                () -> multiblock.activateMilestoneTree(sync.getPlayer())));
        return panel;
    }

    private ModularPanel createUpgradeDetail(ModularPanel parent, PanelSyncManager sync, UpgradeBranch branch,
        int target) {
        Upgrade upgrade = branch.upgrade();
        var rank = registerRank(sync, upgrade);
        var points = registerPoints(sync);
        var owner = registerOwner(sync);
        var active = registerActivation(sync);
        var available = new BooleanSyncValue(() -> multiblock.canPurchaseMilestoneUpgrade(upgrade, target));
        sync.syncValue("available", available);
        String key = nodeKey(upgrade, target);

        var panel = window(
            parent,
            UPGRADE_DETAIL + key,
            176,
            141,
            branch.color()
                .getBackground(),
            "arcaneUpgradeDetailClose");
        panel.child(
            line(
                IKey.lang(upgradeLabel(upgrade))
                    .style(EnumChatFormatting.GOLD),
                13,
                14,
                150));
        panel.child(line(IKey.str(rankText(target, upgrade.maxRank())), 12, 39, 152));
        panel.child(
            line(IKey.str(upgradeValue(upgrade, target - 1) + " → " + upgradeValue(upgrade, target)), 12, 58, 152));
        panel.child(pointBalance(points, 12, 78, 152));
        panel.child(
            confirmButton(
                "arcaneMilestonePurchase_" + key,
                29,
                105,
                () -> purchaseLabel(
                    upgrade,
                    target,
                    rank.getIntValue(),
                    points.getIntValue(),
                    owner.getBoolValue(),
                    active.getBoolValue(),
                    available.getBoolValue()),
                () -> owner.getBoolValue() && available.getBoolValue(),
                () -> multiblock.purchaseMilestoneUpgrade(sync.getPlayer(), upgrade, target)));
        return panel;
    }

    private ModularPanel createAbilityDetail(ModularPanel parent, PanelSyncManager sync, AbilityNode node) {
        Ability ability = node.ability();
        var unlocked = registerAbility(sync, ability);
        var points = registerPoints(sync);
        var owner = registerOwner(sync);
        var available = new BooleanSyncValue(() -> multiblock.canPurchaseMilestoneAbility(ability));
        sync.syncValue("available", available);
        String key = enumKey(ability);

        var panel = window(
            parent,
            "arcaneAbilityDetail_" + key,
            210,
            137,
            node.color()
                .getBackground(),
            "arcaneAbilityDetailClose");
        panel.child(
            line(
                IKey.lang(abilityLabel(ability))
                    .style(EnumChatFormatting.GOLD),
                13,
                14,
                184));
        panel.child(
            line(
                IKey.str(abilityEffectText(ability))
                    .scale(0.85f),
                8,
                40,
                194));

        panel.child(
            line(
                IKey.str(abilityPrerequisiteText(ability))
                    .scale(0.9f),
                8,
                62,
                194));
        panel.child(pointBalance(points, 12, 80, 186));
        panel.child(
            confirmButton(
                "arcaneAbilityPurchase_" + key,
                46,
                103,
                () -> abilityPurchaseLabel(
                    ability,
                    unlocked.getBoolValue(),
                    points.getIntValue(),
                    owner.getBoolValue(),
                    available.getBoolValue()),
                () -> owner.getBoolValue() && available.getBoolValue(),
                () -> multiblock.purchaseMilestoneAbility(sync.getPlayer(), ability)));
        return panel;
    }

    private static ButtonWidget<?> confirmButton(String name, int x, int y, Supplier<String> label,
        BooleanSupplier available, Runnable action) {
        return new ButtonWidget<>().name(name)
            .pos(x, y)
            .size(118, 20)
            .background(GTGuiTextures.BUTTON_SPACE_32x16)
            .disableHoverBackground()
            .overlay(
                IKey.dynamic(label)
                    .style(EnumChatFormatting.GOLD)
                    .scale(0.9f))
            .clickSound(ForgeOfGodsGuiUtil.getButtonSound())
            .onMousePressed(button -> button != 0 || !available.getAsBoolean())
            .syncHandler(
                new InteractionSyncHandler()
                    .setOnMousePressed(mouse -> { if (!mouse.isClient() && mouse.mouseButton == 0) action.run(); }));
    }

    private BooleanSyncValue registerActivation(PanelSyncManager sync) {
        var active = new BooleanSyncValue(multiblock::isMilestoneTreeActivated);
        sync.syncValue("treeActivated", active);
        return active;
    }

    private BooleanSyncValue registerOwner(PanelSyncManager sync) {
        var owner = new BooleanSyncValue(() -> isOwner(sync));
        sync.syncValue("owner", owner);
        return owner;
    }

    private ProgressView registerProgress(PanelSyncManager sync, Milestone milestone) {
        var amount = GenericSyncValue.builder(BigInteger.class)
            .getter(() -> multiblock.getMilestoneProgress(milestone))
            .copyImmutable()
            .equals(BigInteger::equals)
            .serializer((buffer, value) -> buffer.writeStringToBuffer(value.toString()))
            .deserializer(buffer -> new BigInteger(buffer.readStringFromBuffer(32767)))
            .build();
        amount.setValue(BigInteger.ZERO, false, false);
        sync.syncValue("progress_" + enumKey(milestone), amount);
        return new ProgressView(milestone, amount);
    }

    private IntSyncValue registerPoints(PanelSyncManager sync) {
        var points = new IntSyncValue(multiblock::getMilestonePoints);
        sync.syncValue("points", points);
        return points;
    }

    private BooleanSyncValue registerFormation(PanelSyncManager sync) {
        var formed = new BooleanSyncValue(multiblock::hasMilestoneFormationReward);
        sync.syncValue("formation", formed);
        return formed;
    }

    private BooleanSyncValue registerAbility(PanelSyncManager sync, Ability ability) {
        var unlocked = new BooleanSyncValue(() -> multiblock.hasMilestoneAbility(ability));
        sync.syncValue("ability_" + enumKey(ability), unlocked);
        return unlocked;
    }

    private IntSyncValue registerRank(PanelSyncManager sync, Upgrade upgrade) {
        var rank = new IntSyncValue(() -> multiblock.getMilestoneUpgradeRank(upgrade));
        sync.syncValue("rank_" + enumKey(upgrade), rank);
        return rank;
    }

    private boolean isOwner(PanelSyncManager sync) {
        if (sync.isClient() || !sync.isInitialised()) return false;
        EntityPlayer player = sync.getPlayer();
        return player != null && player.getUniqueID()
            .equals(baseMetaTileEntity.getOwnerUuid());
    }

    private static ModularPanel window(ModularPanel parent, String id, int width, int height, IDrawable background,
        String closeName) {
        Dialog<?> panel = new Dialog<>(id, null);
        panel.relative(parent)
            .center()
            .size(width, height)
            .background(background)
            .disableHoverBackground();
        panel.setDisablePanelsBelow(true)
            .setCloseOnOutOfBoundsClick(false);
        panel.child(
            ForgeOfGodsGuiUtil.panelCloseButton()
                .name(closeName));
        return panel;
    }

    private static ButtonWidget<?> entryButton(IPanelHandler handler, String name, IDrawable icon, String title) {
        return new ButtonWidget<>().name(name)
            .size(16)
            .background(GTGuiTextures.TT_BUTTON_CELESTIAL_32x32)
            .overlay(icon)
            .disableHoverBackground()
            .clickSound(ForgeOfGodsGuiUtil.getButtonSound())
            .onMousePressed(button -> open(handler, button))
            .tooltip(tooltip -> tooltip.addLine(IKey.lang(title)));
    }

    private static boolean open(IPanelHandler handler, int button) {
        if (button != 0) return false;
        if (!handler.isPanelOpen()) handler.openPanel();
        return true;
    }

    private static TextWidget<?> line(IKey label, int x, int y, int width) {
        return label.asWidget()
            .pos(x, y)
            .size(width, 12)
            .textAlign(Alignment.Center)
            .color(0xFFFFFFFF)
            .shadow(true);
    }

    private static TextWidget<?> pointBalance(IntSyncValue points, int x, int y, int width) {
        return line(
            IKey.dynamic(
                () -> StatCollector.translateToLocalFormatted(
                    // #tr gtnr.gui.arcane_star_chart.milestones.points
                    // # Available points: %s
                    // # zh_CN 可用点数：%s
                    "gtnr.gui.arcane_star_chart.milestones.points",
                    points.getIntValue())),
            x,
            y,
            width);
    }

    private static String milestoneTitle() {
        // #tr gtnr.gui.arcane_star_chart.milestones.title
        // # Milestones
        // # zh_CN 里程碑
        return "gtnr.gui.arcane_star_chart.milestones.title";
    }

    private static String upgradesTitle() {
        // #tr gtnr.gui.arcane_star_chart.milestones.upgrades
        // # Upgrade tree
        // # zh_CN 升级树
        return "gtnr.gui.arcane_star_chart.milestones.upgrades";
    }

    private static String formationTitle() {
        // #tr gtnr.gui.arcane_star_chart.milestones.formation
        // # First formation
        // # zh_CN 首次成型
        return "gtnr.gui.arcane_star_chart.milestones.formation";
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

    private static String upgradeValue(Upgrade upgrade, int rank) {
        int value = upgrade.value(rank);
        return switch (upgrade) {
            case SPEED -> "+" + value + "%";
            case EFFICIENCY -> value + "%";
            default -> Integer.toString(value);
        };
    }

    private static String startTitle() {
        // #tr gtnr.gui.arcane_star_chart.milestones.start
        // # Start the chart
        // # zh_CN 启用星图
        return "gtnr.gui.arcane_star_chart.milestones.start";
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

    private static String nodeKey(Upgrade upgrade, int rank) {
        return enumKey(upgrade) + "_" + rank;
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

    private record MilestoneCard(Milestone milestone, Milestones art, int x, int y) {}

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

    private record AbilityNode(Ability ability, UpgradeColor color, int x, int y) {

        private TreeNodeBounds bounds() {
            return new TreeNodeBounds(x, y, ABILITY_WIDTH);
        }
    }

    private record ProgressView(Milestone milestone, GenericSyncValue<BigInteger, ?> amount) {

        private int level() {
            return milestone.level(amount.getValue());
        }

        private String rankText() {
            return ArcaneStarChartGui.rankText(level(), milestone.maxLevel());
        }

        private String compactSummary() {
            return summary(true);
        }

        private String fullSummary() {
            return summary(false);
        }

        private String summary(boolean compact) {
            String value = number(amount.getValue(), compact);
            int level = level();
            if (level < milestone.maxLevel()) value += " / " + number(milestone.nextThreshold(level), compact);
            return milestone == Milestone.ENERGY ? value + " EU" : value;
        }

        private double fraction() {
            int level = level();
            if (level == milestone.maxLevel()) return 1.0;
            return amount.getValue()
                .doubleValue()
                / milestone.nextThreshold(level)
                    .doubleValue();
        }

        private String earnedText() {
            int level = level();
            // #tr gtnr.gui.arcane_star_chart.milestones.earned
            // # Points earned: %s
            // # zh_CN 已获得点数：%s
            return StatCollector
                .translateToLocalFormatted("gtnr.gui.arcane_star_chart.milestones.earned", level * (level + 1) / 2);
        }

        private String nextAwardText() {
            int level = level();
            if (level == milestone.maxLevel()) {
                // #tr gtnr.gui.arcane_star_chart.milestones.maxed
                // # Max rank
                // # zh_CN 已满级
                return StatCollector.translateToLocal("gtnr.gui.arcane_star_chart.milestones.maxed");
            }
            // #tr gtnr.gui.arcane_star_chart.milestones.next_award
            // # Next rank: +%s points
            // # zh_CN 下一档奖励：%s 点
            return StatCollector
                .translateToLocalFormatted("gtnr.gui.arcane_star_chart.milestones.next_award", level + 1);
        }
    }
}
