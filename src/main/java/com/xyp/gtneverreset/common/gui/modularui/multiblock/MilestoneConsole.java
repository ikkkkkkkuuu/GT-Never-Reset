package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import java.math.BigInteger;
import java.util.List;
import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Function;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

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
import com.cleanroommc.modularui.value.sync.DoubleSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.Dialog;
import com.cleanroommc.modularui.widgets.PageButton;
import com.cleanroommc.modularui.widgets.PagedWidget;
import com.cleanroommc.modularui.widgets.ProgressWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;

import gregtech.api.modularui2.GTGuiTextures;
import gregtech.common.gui.modularui.multiblock.godforge.ForgeOfGodsGuiUtil;
import gregtech.common.gui.modularui.multiblock.godforge.data.Milestones;
import gregtech.common.gui.modularui.multiblock.godforge.data.UpgradeColor;
import gregtech.common.gui.modularui.widget.RotatedDrawable;

/** Shared GT machine controls, milestone cards and upgrade tree widgets. */
final class MilestoneConsole {

    static final int PAGE_MILESTONES = 0;
    static final int PAGE_UPGRADES = 1;

    static final int PANEL_WIDTH = 520;
    static final int PANEL_HEIGHT = 320;
    static final int OUTER_PADDING = 8;
    static final int CONTENT_WIDTH = PANEL_WIDTH - OUTER_PADDING * 2;
    static final int HEADER_HEIGHT = 22;
    static final int BODY_TOP = 32;
    static final int BODY_HEIGHT = PANEL_HEIGHT - BODY_TOP - OUTER_PADDING;

    static final int MILESTONE_CARD_WIDTH = 160;
    static final int MILESTONE_CARD_HEIGHT = 136;
    static final int MILESTONE_CARD_GAP = 8;
    static final int INSPECTOR_X = 336;
    static final int INSPECTOR_WIDTH = CONTENT_WIDTH - INSPECTOR_X;

    static final int TREE_COLUMN_WIDTH = 334;
    static final int TREE_VIEWPORT_HEIGHT = 232;

    static final int NODE_WIDTH = 36;
    static final int NODE_HEIGHT = 19;
    static final int RANK_SPACING = 34;
    static final int CONNECTOR_WIDTH = 6;

    static final int COLOR_BG_INSET = 0xBB0C0F1C;
    static final int COLOR_BG_CARD = 0xAA111629;
    static final int COLOR_BORDER_IDLE = 0x666E7BA8;
    static final int COLOR_BORDER_READY = 0xFF55E6A5;
    static final int COLOR_BORDER_SELECTED = 0xFFFFDF70;
    static final int COLOR_DIVIDER = 0x558899CC;
    static final int COLOR_TEXT_UNLOCKED = 0xFFFFCF66;
    static final int COLOR_TEXT_READY = 0xFFFFFFFF;
    static final int COLOR_TEXT_LOCKED = 0xFFA49BB5;
    static final int COLOR_TEXT_MUTED = 0xFFC8D2E8;
    static final int COLOR_MET = 0xFF7BE88C;
    static final int COLOR_MISSING = 0xFFFF9E66;

    private final String prefix;
    private final String panelName;
    private final String machineKey;
    private final String upgradeKey;
    private final int upgradeTabWidth;
    private final PagedWidget.Controller pages = new PagedWidget.Controller();
    private int requestedPage = PAGE_MILESTONES;
    private Card selectedMilestone;

    MilestoneConsole(String prefix, String panelName, String machineKey, String upgradeKey) {
        this(prefix, panelName, machineKey, upgradeKey, 88);
    }

    MilestoneConsole(String prefix, String panelName, String machineKey, String upgradeKey, int upgradeTabWidth) {
        this.prefix = prefix;
        this.panelName = panelName;
        this.machineKey = machineKey;
        this.upgradeKey = upgradeKey;
        this.upgradeTabWidth = upgradeTabWidth;
    }

    Flow addButtons(Flow row, ModularPanel parent, PanelSyncManager sync, Function<PanelSyncManager, Content> factory) {
        var console = sync
            .syncedPanel(panelName, true, (manager, handler) -> createConsolePanel(parent, factory.apply(manager)));
        // The right gap row lays out right-to-left, so adding Upgrades first keeps Milestones on the left.
        return row
            .child(
                entryButton(
                    prefix + "UpgradesButton",
                    GTGuiTextures.TT_OVERLAY_BUTTON_ARROW_BLUE_UP,
                    upgradeKey,
                    () -> openConsole(console, PAGE_UPGRADES)))
            .child(
                entryButton(
                    prefix + "MilestonesButton",
                    GTGuiTextures.TT_OVERLAY_BUTTON_FLAG,
                    milestoneTitle(),
                    () -> openConsole(console, PAGE_MILESTONES)));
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

    private ModularPanel createConsolePanel(ModularPanel parent, Content state) {
        selectedMilestone = state.cards()
            .get(0);
        Dialog<?> panel = new Dialog<>(panelName, null);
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
                .name(panelName + "Close"));

        panel.child(createHeader(state));
        panel.child(
            new Rectangle().color(COLOR_DIVIDER)
                .asWidget()
                .pos(OUTER_PADDING, BODY_TOP - 4)
                .size(CONTENT_WIDTH, 1));

        PagedWidget<?> body = new PagedWidget<>().name(panelName + "Pages")
            .controller(pages)
            .initialPage(requestedPage)
            .pos(OUTER_PADDING, BODY_TOP)
            .size(CONTENT_WIDTH, BODY_HEIGHT)
            .addPage(createMilestonesPage(state))
            .addPage(state.upgrades());
        panel.child(body);
        return panel;
    }

    private ParentWidget<?> createHeader(Content state) {
        ParentWidget<?> header = new ParentWidget<>().pos(OUTER_PADDING, 6)
            .size(CONTENT_WIDTH, HEADER_HEIGHT);

        Flow tabs = Flow.row()
            .pos(0, 1)
            .coverChildrenWidth()
            .height(19)
            .childPadding(4)
            .child(tabButton(PAGE_MILESTONES, prefix + "TabMilestones", 68, IKey.lang(milestoneTitle())))
            .child(tabButton(PAGE_UPGRADES, prefix + "TabUpgrades", upgradeTabWidth, IKey.lang(upgradeKey)));
        header.child(tabs);

        header.child(
            IKey.lang(machineKey)
                .style(EnumChatFormatting.GOLD)
                .asWidget()
                .pos(176, 4)
                .size(152, 14)
                .textAlign(Alignment.Center)
                .shadow(true));

        header.child(
            IKey.dynamic(
                () -> pointsText(
                    state.points()
                        .getAsInt()))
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

    private ParentWidget<?> createMilestonesPage(Content state) {
        ParentWidget<?> page = new ParentWidget<>().name(prefix + "MilestonesPage")
            .size(CONTENT_WIDTH, BODY_HEIGHT);

        for (int i = 0; i < state.cards()
            .size(); i++) {
            Card entry = state.cards()
                .get(i);
            int col = i % 2;
            int row = i / 2;
            int x = col * (MILESTONE_CARD_WIDTH + MILESTONE_CARD_GAP);
            int y = row * (MILESTONE_CARD_HEIGHT + MILESTONE_CARD_GAP);
            page.child(createMilestoneCard(entry, x, y));
        }

        page.child(createMilestoneInspector(state));
        return page;
    }

    private ParentWidget<?> createMilestoneCard(Card entry, int x, int y) {
        Milestones art = entry.art();
        int iconHeight = 44;
        int iconWidth = Math.max(24, Math.round((float) art.getMainWidth() * iconHeight / art.getMainHeight()));

        ParentWidget<?> card = new ParentWidget<>().pos(x, y)
            .size(MILESTONE_CARD_WIDTH, MILESTONE_CARD_HEIGHT);

        card.child(
            new ButtonWidget<>().name(prefix + "MilestoneCard_" + entry.key())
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
                IKey.dynamic(
                    () -> entry.status()
                        .get())
                    .scale(0.85f),
                8,
                77,
                MILESTONE_CARD_WIDTH - 16).color(COLOR_TEXT_READY));

        card.child(
            centeredLine(
                IKey.dynamic(
                    () -> entry.summary()
                        .get())
                    .scale(0.8f),
                8,
                94,
                MILESTONE_CARD_WIDTH - 16).color(COLOR_TEXT_MUTED));

        card.child(
            progressBar(
                art,
                () -> entry.fraction()
                    .getAsDouble(),
                MILESTONE_CARD_WIDTH - 24).pos(12, 116));
        return card;
    }

    private ParentWidget<?> createMilestoneInspector(Content state) {
        ParentWidget<?> inspector = new ParentWidget<>().name(prefix + "MilestoneInspector")
            .pos(INSPECTOR_X, 0)
            .size(INSPECTOR_WIDTH, BODY_HEIGHT)
            .background(insetBox(COLOR_BG_INSET, COLOR_BORDER_IDLE));

        for (Card entry : state.cards()) {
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
            IKey.dynamic(
                () -> selectedMilestone.status()
                    .get())
                .asWidget()
                .widthRel(1f)
                .textAlign(Alignment.Center)
                .color(COLOR_TEXT_READY)
                .shadow(true));

        column.child(
            IKey.dynamic(
                () -> selectedMilestone.summary()
                    .get())
                .asWidget()
                .widthRel(1f)
                .textAlign(Alignment.Center)
                .color(COLOR_TEXT_MUTED)
                .shadow(true)
                .tooltipDynamic(tooltip -> {
                    String full = selectedMilestone.fullSummary()
                        .get();
                    if (!full.isEmpty()) tooltip.addLine(IKey.str(full));
                })
                .tooltipAutoUpdate(true));

        for (Card entry : state.cards()) {
            column.child(
                progressBar(
                    entry.art(),
                    () -> entry.fraction()
                        .getAsDouble(),
                    INSPECTOR_WIDTH - 24).setEnabledIf(widget -> selectedMilestone == entry));
        }

        column.child(
            IKey.dynamic(
                () -> selectedMilestone.earned()
                    .get())
                .asWidget()
                .widthRel(1f)
                .textAlign(Alignment.Center)
                .color(COLOR_TEXT_UNLOCKED)
                .shadow(true));

        column.child(
            IKey.dynamic(
                () -> selectedMilestone.footer()
                    .get())
                .scale(0.85f)
                .asWidget()
                .widthRel(1f)
                .textAlign(Alignment.Center)
                .color(COLOR_TEXT_MUTED)
                .shadow(true));

        inspector.child(column);
        return inspector;
    }

    static ButtonWidget<?> actionButton(String name, Supplier<String> label, BooleanSupplier ready, Runnable execute) {
        return new ButtonWidget<>().name(name)
            .pos(10, BODY_HEIGHT - 30)
            .size(INSPECTOR_WIDTH - 20, 22)
            .disableThemeBackground(true)
            .disableHoverThemeBackground(true)
            .background(
                new DynamicDrawable(
                    () -> ready.getAsBoolean()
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
                IKey.dynamic(label)
                    .color(() -> ready.getAsBoolean() ? COLOR_TEXT_UNLOCKED : COLOR_TEXT_MUTED)
                    .scale(0.85f)
                    .shadow(true))
            .disableHoverOverlay()
            .clickSound(ForgeOfGodsGuiUtil.getButtonSound())
            .onMousePressed(button -> {
                if (button != 0 || !ready.getAsBoolean()) return false;
                execute.run();
                return true;
            });

    }

    static ButtonWidget<?> nodeButton(String name, int x, int y, int width, int height, IKey label,
        BooleanSupplier unlocked, BooleanSupplier ready, BooleanSupplier selected, Runnable onSelect) {
        IDrawable base = new DynamicDrawable(
            () -> unlocked.getAsBoolean() ? GTGuiTextures.BUTTON_SPACE_PRESSED_32x16
                : GTGuiTextures.BUTTON_SPACE_32x16);
        IDrawable border = new DynamicDrawable(() -> {
            if (selected.getAsBoolean()) {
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
                onSelect.run();
                return true;
            });
    }

    static Widget<?> connector(TreeNodeBounds from, TreeNodeBounds to, UpgradeColor color, BooleanSupplier unlocked) {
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

    static ProgressWidget progressBar(Milestones art, DoubleSupplier progress, int width) {
        return new ProgressWidget().value(new DoubleSyncValue(progress))
            .texture(GTGuiTextures.PROGRESSBAR_GODFORGE_MILESTONE_BACKGROUND, art.getProgressBarMainOverlay(), 130)
            .direction(ProgressWidget.Direction.RIGHT)
            .size(width, 7);
    }

    static ButtonWidget<?> entryButton(String name, IDrawable icon, String title, Runnable onPress) {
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

    static TextWidget<?> centeredLine(IKey label, int x, int y, int width) {
        return label.asWidget()
            .pos(x, y)
            .size(width, 12)
            .textAlign(Alignment.Center)
            .color(COLOR_TEXT_READY)
            .shadow(true);
    }

    static IDrawable insetBox(int fillColor, int borderColor) {
        return new DrawableStack(
            new Rectangle().solid()
                .color(fillColor),
            new Rectangle().hollow(1)
                .color(borderColor));
    }

    static IDrawable cardBox(boolean selected) {
        int border = selected ? COLOR_BORDER_SELECTED : COLOR_BORDER_IDLE;
        float thickness = selected ? 1.5f : 1f;
        return new DrawableStack(
            new Rectangle().solid()
                .color(COLOR_BG_CARD),
            new Rectangle().hollow(thickness)
                .color(border));
    }

    static int accentColor(UpgradeColor color) {
        return switch (color) {
            case BLUE -> 0xFF55A8FF;
            case PURPLE -> 0xFFB86BFF;
            case ORANGE -> 0xFFFFA84C;
            case GREEN -> 0xFF55E6A5;
            case RED -> 0xFFFF6B7A;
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

    static String rankText(int rank, int maxRank) {
        // #tr gtnr.gui.arcane_star_chart.milestones.rank
        // # Rank %s/%s
        // # zh_CN %s/%s 级
        return StatCollector.translateToLocalFormatted("gtnr.gui.arcane_star_chart.milestones.rank", rank, maxRank);
    }

    static String enumKey(Enum<?> value) {
        return value.name()
            .toLowerCase(Locale.ROOT);
    }

    static String comma(long value) {
        return String.format(Locale.US, "%,d", value);
    }

    static String number(BigInteger amount, boolean compact) {
        String digits = amount.toString();
        if (!compact || digits.length() <= 8) return String.format(Locale.US, "%,d", amount);
        return digits.charAt(0) + "." + digits.substring(1, 3) + "e" + (digits.length() - 1);
    }

    record TreeNodeBounds(int x, int y, int width) {

        int left() {
            return x - width / 2;
        }

        int top() {
            return y - NODE_HEIGHT / 2;
        }

        double centerX() {
            return left() + width / 2.0;
        }

        double centerY() {
            return top() + NODE_HEIGHT / 2.0;
        }
    }

    record Content(IntSupplier points, List<Card> cards, ParentWidget<?> upgrades) {}

    record Card(String key, String titleKey, Milestones art, Supplier<String> status, Supplier<String> summary,
        Supplier<String> fullSummary, DoubleSupplier fraction, Supplier<String> earned, Supplier<String> footer) {}
}
