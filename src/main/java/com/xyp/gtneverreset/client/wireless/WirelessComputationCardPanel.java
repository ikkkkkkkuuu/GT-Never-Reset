package com.xyp.gtneverreset.client.wireless;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.SkinManager;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;

import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.ItemDrawable;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.Platform;
import com.cleanroommc.modularui.value.IntValue;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.client.wireless.WirelessCardGui.Layout;
import com.xyp.gtneverreset.common.gui.WirelessComputationCardGui;
import com.xyp.gtneverreset.common.gui.WirelessComputationCardGui.EndpointRole;
import com.xyp.gtneverreset.common.gui.WirelessComputationCardGui.EndpointState;
import com.xyp.gtneverreset.common.gui.WirelessComputationCardGui.Session;
import com.xyp.gtneverreset.common.wireless.WirelessPowerSavedData;
import com.xyp.gtneverreset.config.ScreenThemeConfig;
import com.xyp.gtnrlib.client.render.icon.PlayerHeadCache;
import com.xyp.gtnrlib.gui.theme.AE2Theme;
import com.xyp.gtnrlib.gui.theme.AE2Theme.Icon;
import com.xyp.gtnrlib.gui.theme.ae2.AE2Look;
import com.xyp.gtnrlib.gui.widget.AE2Button;
import com.xyp.gtnrlib.gui.widget.CycleDropdown;
import com.xyp.gtnrlib.gui.widget.IconButton;
import com.xyp.gtnrlib.gui.widget.Scrollbar;
import com.xyp.gtnrlib.gui.widget.ThemedButton;
import com.xyp.gtnrlib.utils.Colors;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.GregTechAPI;
import gtneioreplugin.util.DimensionHelper;
import tectech.thing.CustomItemList;

@SideOnly(Side.CLIENT)
public final class WirelessComputationCardPanel extends ModularPanel {

    private static final String NAME = "wireless_computation_card";
    private static final int ROW_TOP = 91, ROW_HEIGHT = 24, EDGE = 10, ACTION_SIZE = 16;
    private static final EndpointState[] STATES = EndpointState.values();
    private static final EndpointRole[] ROLES = { EndpointRole.SEND, EndpointRole.RECEIVE };
    private final Session session;
    private final String themeId = ScreenThemeConfig.wirelessComputationCard.themeId;
    private final AE2Theme.Variant variant = AE2Theme.variant(themeId);
    private final int scrollWidth = AE2Theme.scrollbarWidth(variant);
    private final FontRenderer font = Minecraft.getMinecraft().fontRenderer;
    private final ItemDrawable transmitter = new ItemDrawable(CustomItemList.dataOut_Hatch.get(1));
    private final ItemDrawable receiver = new ItemDrawable(CustomItemList.dataIn_Hatch.get(1));
    private final Map<Integer, ItemStack> controllerIcons = new HashMap<>();
    private final List<ButtonWidget<?>> chips = new ArrayList<>();
    private final ButtonWidget<?>[] rows = new ButtonWidget<?>[Layout.MAX_ROWS];
    private final IconButton[] edit = new IconButton[Layout.MAX_ROWS], copy = new IconButton[Layout.MAX_ROWS],
        highlight = new IconButton[Layout.MAX_ROWS], remove = new IconButton[Layout.MAX_ROWS];
    private final TextFieldWidget search, priorityField, limitField;
    private final IconButton apply, unlink, refresh;
    private final AE2Button resetPriority;
    private final ThemedButton<?> usageOverview;
    private final SourcePage sourcePage;
    private final CycleDropdown<String> dimension;
    private final Scrollbar scrollbar;
    private final IntValue priority = new IntValue(0), limit = new IntValue(Integer.MAX_VALUE);
    private Layout layout = Layout.forScreen(332, 240);
    private UUID selected;
    private String filterText = "", sentFilter = "";
    private int requestedRows;
    private int footerLeft = EDGE;
    private int footerPriorityLeft;
    private boolean receiverView;
    private long appliedReceiverReset;
    private int[] lastDimensions = new int[0], lastCounts = new int[0], lastRoleCounts = new int[0];

    public WirelessComputationCardPanel(Session session) {
        super(NAME);
        this.session = session;
        sourcePage = new SourcePage();
        usageOverview = new ThemedButton<>().name("usage_overview")
            .background(IDrawable.EMPTY)
            .hoverBackground(IDrawable.EMPTY)
            .setEnabledIf(widget -> !sources())
            .tooltipBuilder(tip -> {
                var snapshot = view();
                tip.addLine(recipeUsageLabel() + " " + exactUsage(snapshot));
                // #tr gtnr.computation.card.usage_hint
                // # Running recipe demand on identified receiving machines.
                // # zh_CN 已识别接收设备的运行配方所需算力。
                tip.addLine(tr("gtnr.computation.card.usage_hint"));
                // #tr gtnr.computation.card.usage_sources
                // # Computation from other sources can contribute to this use.
                // # zh_CN 此消耗也包含设备从其他来源获得的算力。
                tip.addLine(tr("gtnr.computation.card.usage_sources"));
                // #tr gtnr.computation.card.usage_deduplicated
                // # Each controller or elevator module is counted once.
                // # zh_CN 同一控制器或太空电梯模块只计算一次。
                tip.addLine(tr("gtnr.computation.card.usage_deduplicated"));
                if (snapshot.getBoolean("usagePartial")) {
                    // #tr gtnr.computation.card.usage_partial
                    // # Only the measurable portion is shown.
                    // # zh_CN 部分消耗无法归属，合计仅显示可测得的部分。
                    tip.addLine(tr("gtnr.computation.card.usage_partial"));
                }
            })
            .tooltipAutoUpdate(true);
        child(usageOverview);
        for (EndpointState state : STATES) {
            ButtonWidget<?> chip = WirelessCardFilters.chip(
                () -> stateLabel(state),
                () -> stateCount(state),
                () -> stateColor(state, AE2Look.of(this)),
                () -> state == EndpointState.ALL || activeState() == state || stateCount(state) > 0,
                () -> activeState() == state,
                () -> {
                    session.state(state);
                    return true;
                });
            child(
                chip.name(
                    "state_" + state.name()
                        .toLowerCase(Locale.ROOT))
                    .setEnabledIf(widget -> !sources()));
            chips.add(chip);
        }
        for (EndpointRole role : ROLES) {
            ButtonWidget<?> chip = WirelessCardFilters.chip(
                () -> roleLabel(role),
                () -> roleCount(role),
                () -> AE2Look.of(this)
                    .listDetail(),
                () -> activeRole() == role || roleCount(role) > 0,
                () -> activeRole() == role,
                () -> {
                    session.role(activeRole() == role ? EndpointRole.ALL : role);
                    return true;
                });
            child(
                chip.name(
                    "role_" + role.name()
                        .toLowerCase(Locale.ROOT))
                    .setEnabledIf(widget -> !sources()));
            chips.add(chip);
        }
        // #tr gtnr.computation.card.filter_placeholder
        // # Search optical connectors or coordinates...
        // # zh_CN 搜索光学接口或坐标…
        search = new TextFieldWidget().name("filter")
            .setMaxLength(WirelessComputationCardGui.FILTER_LENGTH)
            .padding(2, 0)
            .hintText(tr("gtnr.computation.card.filter_placeholder"))
            .autoUpdateOnChange(true)
            .value(new StringValue.Dynamic(() -> filterText, text -> filterText = text))
            .setEnabledIf(widget -> !sources());
        child(search);
        dimension = WirelessCardFilters
            .choice(
                NAME + "_dimension",
                String.class,
                () -> dimensionLabel(selectedDimension()),
                WirelessComputationCardPanel::dimensionLabel,
                variant)
            .name("dimension")
            .maxVerticalMenuSize(120)
            .setEnabledIf(widget -> !sources());
        dimension.choices(List.of(""));
        dimension.value(
            new StringValue.Dynamic(
                this::selectedDimension,
                id -> session.dimension(id.isEmpty() ? null : Integer.valueOf(id))));
        child(dimension);
        scrollbar = new Scrollbar(
            () -> view().getInteger("scroll"),
            () -> scrollReady() ? view().getInteger("maxScroll") : 0,
            session::scrollTo).name("scrollbar");
        child(scrollbar);
        addRows();

        priorityField = new TextFieldWidget().name("priority")
            .numbersInt(Integer.MIN_VALUE, Integer.MAX_VALUE)
            .autoUpdateOnChange(true)
            .value(priority)
            .setEnabledIf(widget -> editable());
        limitField = new TextFieldWidget().name("limit")
            .numbersInt(0, Integer.MAX_VALUE)
            .autoUpdateOnChange(true)
            .value(limit)
            .setEnabledIf(widget -> editable());
        child(priorityField);
        child(limitField);
        // #tr gtnr.computation.card.apply
        // # Apply
        // # zh_CN 应用
        apply = addAction(
            "apply",
            Icon.CHECKMARK,
            "gtnr.computation.card.apply",
            () -> session.configure(selected, priority.getIntValue(), limit.getIntValue()));
        apply.setEnabledIf(widget -> editable());
        unlink = addAction("unlink", Icon.REMOVE, "gtnr.power.gui.remove", () -> session.disconnect(selected));
        unlink.setEnabledIf(widget -> selectedRow() != null);
        refresh = addAction("refresh", Icon.REFRESH, "gtnr.power.gui.refresh", session::refresh);
        resetPriority = new AE2Button(WirelessComputationCardPanel::resetPriorityLabel, session::resetReceivers)
            .name("reset_priority")
            .available(() -> view().getInteger("receiverCount") > 0)
            .setEnabledIf(widget -> !sources() && activeRole() == EndpointRole.RECEIVE)
            // #tr gtnr.computation.card.reset_hint
            // # Reset priority and computation limit for every receiver on this network, including unloaded ones.
            // # zh_CN 恢复本网络所有接收端的默认优先级和算力上限，包括未加载的接口。
            .tooltip(tip -> tip.addLine(IKey.lang("gtnr.computation.card.reset_hint")));
        child(resetPriority);
        resizeLayout(332, 240);
    }

    private void addRows() {
        for (int i = 0; i < rows.length; i++) {
            int index = i;
            rows[i] = new ThemedButton<>().name("receiver_" + i)
                .background(IDrawable.EMPTY)
                .hoverBackground(IDrawable.EMPTY)
                .action(() -> select(index))
                .setEnabledIf(widget -> hasRow(index))
                .tooltipBuilder(tip -> {
                    NBTTagCompound row = session.row(index);
                    tip.addLine(rowName(row));
                    tip.addLine(position(row, true));
                    if (row.getBoolean("group")) {
                        tip.addLine(
                            roleLabel(EndpointRole.SEND) + "  " + formatNumber(row.getLong("senderRate")) + " CW/t");
                        tip.addLine(
                            roleLabel(EndpointRole.RECEIVE) + "  "
                                + formatNumber(row.getLong("receiverRate"))
                                + " CW/t");
                        if (showsUsage(row)) {
                            tip.addLine(recipeUsageLabel() + " " + exactUsage(row));
                            tip.addLine(tr("gtnr.computation.card.usage_sources"));
                        }
                    } else {
                        tip.addLine(formatNumber(row.getLong("rate")) + " CW/t");
                        String name = row.getString("sourceName");
                        if (!name.isEmpty()) tip.addLine(sourcePage.sourceLabel() + " " + name);
                    }
                    if (!row.getBoolean("group") && !row.getBoolean("sender")) {
                        // #tr gtnr.computation.card.row_settings
                        // # Priority %s · limit %s CW/t
                        // # zh_CN 优先级 %s · 上限 %s CW/t
                        tip.addLine(
                            tr(
                                "gtnr.computation.card.row_settings",
                                row.getInteger("priority"),
                                formatNumber(row.getInteger("limit"))));
                    }
                })
                .tooltipAutoUpdate(true);
            child(rows[i]);
            copy[i] = addAction(
                "copy_" + i,
                Icon.COPY,
                "gtnr.power.gui.copy",
                () -> GuiScreen.setClipboardString(position(session.row(index), false)));
            copy[i].setEnabledIf(widget -> hasRow(index));
            highlight[i] = addAction(
                "highlight_" + i,
                Icon.VISIBLE,
                "gtnr.power.gui.highlight",
                () -> session.highlight(
                    session.row(index)
                        .getString("id")));
            highlight[i].setEnabledIf(
                widget -> hasRow(index) && session.row(index)
                    .getBoolean("online"));
            // #tr gtnr.computation.card.settings
            // # Receiver settings
            // # zh_CN 接收接口设置
            edit[i] = addAction("edit_" + i, Icon.GEAR, "gtnr.computation.card.settings", () -> select(index));
            edit[i].setEnabledIf(
                widget -> isEndpointRow(index) && !session.row(index)
                    .getBoolean("sender"));
            remove[i] = addAction("unlink_" + i, Icon.REMOVE, "gtnr.power.gui.remove", () -> {
                UUID id = rowId(session.row(index));
                if (id != null) session.disconnect(id);
            });
            remove[i].setEnabledIf(widget -> isEndpointRow(index));
        }
    }

    public ModularScreen screen() {
        return new ModularScreen(GTNeverReset.MODID, this) {

            @Override
            public void onResize(int width, int height) {
                resizeLayout(width, height);
                super.onResize(width, height);
            }

            @Override
            public boolean onMousePressed(int button) {
                if (button == 1 && sources()) {
                    session.sources(false);
                    return true;
                }
                return super.onMousePressed(button);
            }
        }.useTheme(themeId);
    }

    @Override
    public void onOpen(ModularScreen screen) {
        resizeLayout(screen.getScreenArea().width, screen.getScreenArea().height);
        super.onOpen(screen);
    }

    @Override
    public void onClose() {
        sourcePage.releaseHeads();
        super.onClose();
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!session.isValid()) return;
        boolean resized = requestedRows != layout.rows();
        if (resized) {
            requestedRows = layout.rows();
            session.resize(requestedRows);
        }
        if (sources()) {
            if (dimension.isOpen()) dimension.closeMenu(false);
            sourcePage.updateHeads();
            return;
        }
        boolean showingReceivers = activeRole() == EndpointRole.RECEIVE;
        if (receiverView != showingReceivers) {
            receiverView = showingReceivers;
            layoutFooter();
            scheduleResize();
        }
        long receiverReset = view().getLong("receiverReset");
        if (appliedReceiverReset != receiverReset) {
            appliedReceiverReset = receiverReset;
            var row = selectedRow();
            if (row != null) showReceiverSettings(row);
        }
        int[] counts = view().getIntArray("counts"), roleCounts = view().getIntArray("roleCounts");
        if (!Arrays.equals(lastCounts, counts) || !Arrays.equals(lastRoleCounts, roleCounts)) {
            lastCounts = counts;
            lastRoleCounts = roleCounts;
            layoutChips();
            scheduleResize();
        }
        int[] dimensions = view().getIntArray("dimensions");
        if (!Arrays.equals(lastDimensions, dimensions)) {
            lastDimensions = dimensions;
            List<String> choices = new ArrayList<>(dimensions.length + 1);
            choices.add("");
            for (int id : dimensions) choices.add(Integer.toString(id));
            dimension.choices(choices);
        }
        if (!resized && !sentFilter.equals(filterText)) {
            sentFilter = filterText;
            session.filter(filterText);
        }
    }

    @Override
    public boolean onKeyPressed(char character, int key) {
        if (key == Keyboard.KEY_ESCAPE && dimension.isOpen()) {
            dimension.closeMenu(false);
            return true;
        }
        return super.onKeyPressed(character, key);
    }

    @Override
    public boolean onMouseScroll(UpOrDown direction, int amount) {
        if (super.onMouseScroll(direction, amount)) return true;
        int x = getContext().getAbsMouseX() - getArea().x;
        int y = getContext().getAbsMouseY() - getArea().y;
        if (!scrollReady() || x < EDGE || x >= layout.width() - EDGE || y < ROW_TOP || y >= rowBottom()) return false;
        int steps = Math.max(1, Math.abs(amount) / 120);
        session.scrollTo(view().getInteger("scroll") + (direction.isUp() ? -steps : steps));
        return true;
    }

    private void resizeLayout(int width, int height) {
        layout = Layout.forScreen(width, height);
        int panelWidth = layout.width(), footer = layout.height();
        size(panelWidth, footer);
        int column = (panelWidth - 20) / 3;
        int usageX = 14 + 2 * column;
        usageOverview.pos(usageX, 33)
            .size(panelWidth - usageX - EDGE, 10);
        // Leave room for the NEI shortcuts at large GUI scales.
        footerLeft = height - footer < 40 ? Math.max(EDGE, 46 - (width - panelWidth) / 2) : EDGE;
        scrollbar.pos(panelWidth - EDGE - scrollWidth, ROW_TOP - 3)
            .size(scrollWidth, layout.rows() * ROW_HEIGHT + 4);
        search.pos(EDGE, 74)
            .size(panelWidth - 124, 12);
        dimension.pos(panelWidth - 110, 73)
            .size(100, 14);
        layoutChips();
        sourcePage.layout(column);
        for (int i = 0; i < rows.length; i++) {
            int y = ROW_TOP + i * ROW_HEIGHT;
            rows[i].pos(EDGE, y)
                .size(rowRight() - EDGE - 76, ROW_HEIGHT);
            copy[i].pos(rowRight() - 73, y + 4)
                .size(ACTION_SIZE, ACTION_SIZE);
            highlight[i].pos(rowRight() - 55, y + 4)
                .size(ACTION_SIZE, ACTION_SIZE);
            edit[i].pos(rowRight() - 37, y + 4)
                .size(ACTION_SIZE, ACTION_SIZE);
            remove[i].pos(rowRight() - 19, y + 4)
                .size(ACTION_SIZE, ACTION_SIZE);
        }
        layoutFooter();
    }

    private void layoutFooter() {
        int panelWidth = layout.width(), footer = layout.height();
        int limitLeft = panelWidth - 163;
        footerPriorityLeft = panelWidth - 229;
        if (receiverView) {
            int resetWidth = Math.min(font.getStringWidth(resetPriorityLabel()) + 12, limitLeft - footerLeft - 48);
            resetPriority.pos(footerLeft, footer - 17)
                .size(resetWidth, 14);
            footerPriorityLeft = Math.max(footerPriorityLeft, footerLeft + resetWidth + 6);
        }
        priorityField.pos(footerPriorityLeft, footer - 15)
            .size(limitLeft - footerPriorityLeft - 8, 12);
        limitField.pos(limitLeft, footer - 15)
            .size(74, 12);
        apply.pos(panelWidth - 81, footer - 24)
            .size(20, 20);
        unlink.pos(panelWidth - 56, footer - 24)
            .size(20, 20);
        refresh.pos(panelWidth - 30, footer - 24)
            .size(20, 20);
    }

    private void layoutChips() {
        WirelessCardFilters.layoutChips(
            chips,
            layout.width(),
            56,
            index -> index < STATES.length ? stateLabel(STATES[index]) : roleLabel(ROLES[index - STATES.length]),
            index -> index < STATES.length ? stateCount(STATES[index]) : roleCount(ROLES[index - STATES.length]));
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> theme) {
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            Platform.setupDrawFont();
            AE2Look look = AE2Look.of(this);
            int text = variant == null ? look.listMuted() : variant.colors.text();
            int detail = variant == null ? text : variant.colors.secondary();
            int line = variant == null ? look.hover() : variant.colors.line();
            boolean pickingSource = sources();
            if (pickingSource) sourcePage.drawHeading(text, detail);
            else drawOverview(look, text, detail, line);
            look.drawWell(8, ROW_TOP - 3, rowRight() - 7, layout.rows() * ROW_HEIGHT + 4);
            int mouseX = context.getAbsMouseX() - getArea().x;
            int mouseY = context.getAbsMouseY() - getArea().y - ROW_TOP;
            int hovered = isBelowMouse() && mouseX >= 9 && mouseX < rowRight() && mouseY >= 0 ? mouseY / ROW_HEIGHT
                : -1;
            for (int i = 0; hasVisibleRow(i); i++) {
                if (pickingSource) sourcePage.drawRow(look, line, i, hovered == i);
                else drawRow(context, theme, look, line, i, hovered == i);
            }
            if (!hasVisibleRow(0)) {
                // #tr gtnr.computation.card.empty
                // # No matching optical connectors.
                // # zh_CN 没有匹配的光学接口。
                text(
                    pickingSource ? sourcePage.emptyLabel() : tr("gtnr.computation.card.empty"),
                    14,
                    ROW_TOP + 10,
                    rowRight() - 28,
                    detail);
            }
            if (!pickingSource) drawFooter(text);
        } finally {
            GL11.glPopAttrib();
        }
    }

    private void drawOverview(AE2Look look, int text, int detail, int line) {
        int width = layout.width(), column = (width - 20) / 3;
        int total = view().getInteger("total"), loaded = view().getInteger("loaded");
        long supply = view().getLong("senderRate"), delivered = view().getLong("receiverRate");
        text(tr("item.gtneverreset.wireless_computation_card.name"), 10, 6, width - 20, text);
        sourcePage.drawSourceSummary(look, text, detail, column, supply);
        int x = 14 + column;
        GuiDraw.drawRect(x - 7, 22, 1, 28, line);
        // #tr gtnr.computation.card.interfaces
        // # Optical connectors
        // # zh_CN 光学接口
        drawStat(
            x,
            column - 12,
            tr("gtnr.computation.card.interfaces"),
            loaded + "/" + total,
            total == 0 ? 0 : (double) loaded / total,
            look.good(),
            text,
            line);
        // #tr gtnr.computation.card.receivers
        // # Receivers %s
        // # zh_CN 接收接口 %s
        text(tr("gtnr.computation.card.receivers", view().getInteger("receiverCount")), x, 44, column - 12, detail);
        x += column;
        GuiDraw.drawRect(x - 7, 22, 1, 28, line);
        // #tr gtnr.computation.card.delivered
        // # Delivered
        // # zh_CN 已分配
        String deliveredLabel = tr("gtnr.computation.card.delivered");
        int metricWidth = width - x - EDGE;
        drawRateMetric(
            deliveredLabel,
            delivered,
            "",
            x,
            23,
            metricWidth,
            text,
            delivered > 0 ? rateColor(look, false, RateKind.RECEIVE) : detail);
        var snapshot = view();
        boolean partial = snapshot.getBoolean("usagePartial");
        long usage = usageRate(snapshot);
        drawRateMetric(
            recipeUsageLabel(),
            usage,
            partial ? "≥" : "",
            x,
            34,
            metricWidth,
            text,
            usage > 0 ? rateColor(look, false, RateKind.USAGE) : detail);
        // #tr gtnr.computation.card.unallocated
        // # Unused
        // # zh_CN 未分配
        drawRateMetric(
            tr("gtnr.computation.card.unallocated"),
            Math.max(0, supply - delivered),
            "",
            x,
            45,
            metricWidth,
            detail,
            detail);
    }

    private void drawStat(int x, int width, String label, String value, double fill, int color, int text, int line) {
        int valueWidth = Math.min(width, font.getStringWidth(value));
        text(label, x, 23, width - valueWidth - 4, text);
        text(value, x + width - valueWidth, 23, valueWidth, color);
        GuiDraw.drawRect(x, 35, width, 4, line);
        int filled = (int) Math.round(width * Math.min(1, fill));
        if (filled > 0) GuiDraw.drawRect(x, 35, filled, 4, color | 0xff000000);
    }

    private void drawRow(ModularGuiContext context, WidgetThemeEntry<?> theme, AE2Look look, int line, int index,
        boolean hovered) {
        NBTTagCompound row = session.row(index);
        if (!row.hasKey("id")) return;
        int y = ROW_TOP + index * ROW_HEIGHT;
        boolean group = row.getBoolean("group"), expanded = row.getBoolean("expanded"),
            child = row.getBoolean("indented");
        boolean chosen = group ? expanded : selected != null && selected.equals(rowId(row));
        if (chosen) look.drawSelectedRow(9, y, rowRight() - 9, ROW_HEIGHT - 1);
        else if (hovered) GuiDraw.drawRect(9, y, rowRight() - 9, ROW_HEIGHT - 1, look.hover());
        GuiDraw.drawRect(9, y + ROW_HEIGHT - 1, rowRight() - 9, 1, line);
        int iconX = group ? 24 : child ? 25 : 12;
        if (group) {
            WirelessCardPanel.drawArrow(variant, expanded, 12, y + 4);
            ItemStack icon = controllerIcon(row);
            if (icon != null) GuiDraw.drawItem(icon, iconX, y + 4, 16, 16, context.getCurrentDrawingZ());
        } else {
            if (child) {
                GuiDraw.drawRect(15, y, 1, row.getBoolean("lastChild") ? 13 : ROW_HEIGHT, line);
                GuiDraw.drawRect(15, y + 12, 8, 1, line);
            }
            (row.getBoolean("sender") ? transmitter : receiver).draw(context, iconX, y + 4, 16, 16, theme.getTheme());
        }
        Platform.setupDrawFont();
        int text = chosen ? look.selectedText() : look.listText();
        int detail = chosen ? text : look.listDetail();
        int textX = iconX + 20, stateX = rowRight() - 151;
        int labelWidth = stateX - textX - 4;
        String name = rowName(row);
        if (group) {
            String count = " [" + row.getInteger("memberCount") + "]";
            name = font.trimStringToWidth(name, Math.max(0, labelWidth - font.getStringWidth(count))) + count;
        }
        text(name, textX, y + 2, labelWidth, text);
        text(position(row, true), textX, y + 13, labelWidth, detail);
        drawRowRate(row, y, stateX, chosen, look, text, detail);
    }

    private void drawRowRate(NBTTagCompound row, int y, int x, boolean selected, AE2Look look, int text, int detail) {
        long rate = row.getLong("rate");
        if (!row.getBoolean("online")) {
            text(
                stateLabel(EndpointState.OFFLINE),
                x,
                y + 2,
                74,
                selected ? text : stateColor(EndpointState.OFFLINE, look));
            return;
        }
        boolean group = row.getBoolean("group");
        boolean sender = group ? row.getInteger("senderCount") > 0 : row.getBoolean("sender");
        boolean receiver = group ? row.getInteger("receiverCount") > 0 : !sender;
        int sendColor = rateColor(look, selected, RateKind.SEND);
        int receiveColor = rateColor(look, selected, RateKind.RECEIVE);
        if (sender && receiver) {
            drawDirectionalRate(EndpointRole.SEND, row.getLong("senderRate"), x, y + 2, sendColor, detail);
            drawDirectionalRate(EndpointRole.RECEIVE, row.getLong("receiverRate"), x, y + 13, receiveColor, detail);
        } else if (receiver && showsUsage(row)) {
            drawDirectionalRate(EndpointRole.RECEIVE, row.getLong("receiverRate"), x, y + 2, receiveColor, detail);
            long usage = usageRate(row);
            drawRateMetric(
                usageLabel(),
                usage,
                "",
                x,
                y + 13,
                74,
                detail,
                usage > 0 ? rateColor(look, selected, RateKind.USAGE) : detail);
        } else {
            int color = rate > 0 ? sender ? sendColor : receiveColor : detail;
            String status = rate > 0 ? directionLabel(sender ? EndpointRole.SEND : EndpointRole.RECEIVE)
                : stateLabel(EndpointState.IDLE);
            text(status, x, y + 2, 74, color);
            text(rate(rate), x, y + 13, 74, color);
        }
    }

    private void drawDirectionalRate(EndpointRole role, long amount, int x, int y, int active, int idle) {
        int color = amount > 0 ? active : idle;
        drawRateMetric(amount > 0 ? directionLabel(role) : roleLabel(role), amount, "", x, y, 74, color, color);
    }

    private void drawRateMetric(String label, long amount, String prefix, int x, int y, int width, int labelColor,
        int valueColor) {
        int labelWidth = font.getStringWidth(label);
        int available = Math.max(0, width - labelWidth - 3);
        String value = "—";
        if (amount >= 0) {
            value = prefix + rate(amount);
            if (font.getStringWidth(value) > available) {
                value = prefix + rateNumber(amount);
                if (font.getStringWidth(value) > available) {
                    String digits = Long.toString(amount);
                    if (digits.length() > 3) value = prefix + digits.charAt(0) + "e" + (digits.length() - 1);
                }
            }
        }
        value = font.trimStringToWidth(value, available);
        text(label, x, y, width, labelColor);
        font.drawString(value, x + width - font.getStringWidth(value), y, valueColor);
    }

    private void drawFooter(int foreground) {
        int width = layout.width(), bottom = layout.height();
        // #tr gtnr.computation.card.matches
        // # Connectors: %s
        // # zh_CN 接口数：%s
        text(
            tr("gtnr.computation.card.matches", view().getInteger("matched")),
            footerLeft,
            bottom - (receiverView ? 26 : 17),
            (editable() ? footerPriorityLeft - 4 : width - 64) - footerLeft,
            foreground);
        if (!editable()) return;
        // #tr gtnr.computation.card.priority
        // # Priority
        // # zh_CN 优先级
        text(
            tr("gtnr.computation.card.priority"),
            footerPriorityLeft,
            bottom - 26,
            width - 171 - footerPriorityLeft,
            foreground);
        // #tr gtnr.computation.card.limit
        // # Limit (CW/t)
        // # zh_CN 上限（CW/t）
        text(tr("gtnr.computation.card.limit"), width - 163, bottom - 26, 74, foreground);
    }

    private IconButton addAction(String name, Icon icon, String label, Runnable action) {
        IconButton button = new IconButton(() -> icon, action).name(name)
            .tooltip(tip -> tip.addLine(IKey.lang(label)));
        child(button);
        return button;
    }

    private void select(int index) {
        NBTTagCompound row = session.row(index);
        if (row.getBoolean("group")) {
            session.toggleGroup(row.getString("id"));
            return;
        }
        selected = rowId(row);
        if (selected == null) return;
        showReceiverSettings(row);
    }

    private void showReceiverSettings(NBTTagCompound row) {
        priority.setIntValue(row.getInteger("priority"));
        limit.setIntValue(row.getInteger("limit"));
        priorityField.setText(priority.getStringValue());
        limitField.setText(limit.getStringValue());
    }

    private boolean editable() {
        NBTTagCompound row = selectedRow();
        return row != null && !row.getBoolean("sender");
    }

    private NBTTagCompound selectedRow() {
        if (selected == null) return null;
        for (int i = 0; hasRow(i); i++) {
            NBTTagCompound row = session.row(i);
            if (selected.equals(rowId(row))) return row;
        }
        return null;
    }

    private static UUID rowId(NBTTagCompound row) {
        return row.getBoolean("group") ? null : WirelessPowerSavedData.uuid(row, "id");
    }

    private NBTTagCompound view() {
        return session.display();
    }

    private boolean hasRow(int index) {
        return !sources() && hasVisibleRow(index);
    }

    private boolean hasVisibleRow(int index) {
        return index < layout.rows() && session.row(index)
            .hasKey("id");
    }

    private boolean sources() {
        return view().getBoolean("sources");
    }

    private boolean isEndpointRow(int index) {
        return hasRow(index) && !session.row(index)
            .getBoolean("group");
    }

    private int rowRight() {
        return layout.width() - scrollWidth - 16;
    }

    private int rowBottom() {
        return ROW_TOP + layout.rows() * ROW_HEIGHT;
    }

    private boolean scrollReady() {
        return session.isValid() && view().getInteger("visibleRows") == layout.rows();
    }

    private String selectedDimension() {
        return view().hasKey("dimension") ? Integer.toString(view().getInteger("dimension")) : "";
    }

    private static String dimensionLabel(String id) {
        return id.isEmpty() ? tr("gtnr.wireless.gui.dimension_all") : "D" + id;
    }

    private EndpointState activeState() {
        int index = view().getInteger("state");
        return index >= 0 && index < STATES.length ? STATES[index] : EndpointState.ALL;
    }

    private int stateCount(EndpointState state) {
        int[] counts = view().getIntArray("counts");
        return counts.length == STATES.length ? counts[state.ordinal()] : 0;
    }

    private EndpointRole activeRole() {
        int ordinal = view().getInteger("role");
        if (ordinal == EndpointRole.SEND.ordinal()) return EndpointRole.SEND;
        if (ordinal == EndpointRole.RECEIVE.ordinal()) return EndpointRole.RECEIVE;
        return EndpointRole.ALL;
    }

    private int roleCount(EndpointRole role) {
        int[] counts = view().getIntArray("roleCounts");
        return role.ordinal() < counts.length ? counts[role.ordinal()] : 0;
    }

    private static String roleLabel(EndpointRole role) {
        if (role == EndpointRole.SEND) {
            // #tr gtnr.computation.card.role.send
            // # Send
            // # zh_CN 发送
            return tr("gtnr.computation.card.role.send");
        }
        // #tr gtnr.computation.card.role.receive
        // # Receive
        // # zh_CN 接收
        return tr("gtnr.computation.card.role.receive");
    }

    private static String resetPriorityLabel() {
        // #tr gtnr.computation.card.reset_priority
        // # Reset priority
        // # zh_CN 重置优先级
        return tr("gtnr.computation.card.reset_priority");
    }

    private static String stateLabel(EndpointState state) {
        return switch (state) {
            case ALL -> tr("gtnr.wireless.gui.filter.0");
            // #tr gtnr.computation.card.active
            // # Transferring
            // # zh_CN 传输中
            case ACTIVE -> tr("gtnr.computation.card.active");
            // #tr gtnr.computation.card.idle
            // # Idle
            // # zh_CN 空闲
            case IDLE -> tr("gtnr.computation.card.idle");
            // #tr gtnr.computation.card.unloaded
            // # Unloaded
            // # zh_CN 未加载
            case OFFLINE -> tr("gtnr.computation.card.unloaded");
        };
    }

    private static int stateColor(EndpointState state, AE2Look look) {
        return switch (state) {
            case ACTIVE -> look.good();
            case OFFLINE -> look.variant() == null ? look.bad() : look.variant().colors.warning();
            case ALL, IDLE -> look.listDetail();
        };
    }

    private static String directionLabel(EndpointRole role) {
        if (role == EndpointRole.SEND) {
            // #tr gtnr.computation.card.sending
            // # Sending
            // # zh_CN 发送中
            return tr("gtnr.computation.card.sending");
        }
        // #tr gtnr.computation.card.receiving
        // # Receiving
        // # zh_CN 接收中
        return tr("gtnr.computation.card.receiving");
    }

    private static int rateColor(AE2Look look, boolean selected, RateKind kind) {
        var skin = look.variant();
        var palette = skin == null ? AE2Theme.Variant.LIGHT.colors : skin.rowColors(selected);
        int color = switch (kind) {
            case SEND -> palette.info();
            case RECEIVE -> palette.good();
            case USAGE -> palette.warning();
        };
        if (selected && skin == AE2Theme.Variant.DARK_PURPLE) {
            return Colors.blendRgb(color, look.selectedText(), 0.5F);
        }
        return palette == AE2Theme.Variant.LIGHT.colors ? Colors.blendRgb(color, 0, 0.4F) : color;
    }

    private ItemStack controllerIcon(NBTTagCompound row) {
        return controllerIcons.computeIfAbsent(
            row.getInteger("metaId"),
            id -> id >= 0 && id < GregTechAPI.METATILEENTITIES.length && GregTechAPI.METATILEENTITIES[id] != null
                ? GregTechAPI.METATILEENTITIES[id].getStackForm(1)
                : null);
    }

    private String rowName(NBTTagCompound row) {
        if (row.getBoolean("group")) {
            ItemStack icon = controllerIcon(row);
            if (icon != null) return icon.getDisplayName();
            // #tr gtnr.computation.card.controller
            // # Multiblock controller
            // # zh_CN 多方块控制器
            return tr("gtnr.computation.card.controller");
        }
        // #tr gtnr.computation.card.sender
        // # Optical Transmission Connector
        // # zh_CN 光学发送接口
        // #tr gtnr.computation.card.receiver
        // # Optical Reception Connector
        // # zh_CN 光学接收接口
        return tr(row.getBoolean("sender") ? "gtnr.computation.card.sender" : "gtnr.computation.card.receiver");
    }

    private static String position(NBTTagCompound row, boolean localized) {
        String coords = "D" + row.getInteger(
            "dimension") + "  " + row.getInteger("x") + ", " + row.getInteger("y") + ", " + row.getInteger("z");
        String name = row.getString("dimensionName");
        if (!localized || name.isEmpty()) return coords;
        if (name.equals("Personal World " + row.getInteger("dimension")) || name.equals("personalworld"))
            return tr("gtnr.wireless.gui.personal_world") + " " + coords;
        return DimensionHelper.getDimLocalizedName(name) + " " + coords;
    }

    private static boolean showsUsage(NBTTagCompound row) {
        return row.getBoolean("group") && (row.hasKey("usageRate") || row.getInteger("receiverCount") > 0);
    }

    private static String usageLabel() {
        // #tr gtnr.computation.card.usage
        // # Consumed
        // # zh_CN 消耗
        return tr("gtnr.computation.card.usage");
    }

    private static String recipeUsageLabel() {
        // #tr gtnr.computation.card.recipe_usage
        // # Recipe usage
        // # zh_CN 配方消耗
        return tr("gtnr.computation.card.recipe_usage");
    }

    private static long usageRate(NBTTagCompound tag) {
        return tag.hasKey("usageRate") ? tag.getLong("usageRate") : -1;
    }

    private static String exactUsage(NBTTagCompound tag) {
        long amount = usageRate(tag);
        if (amount < 0) {
            // #tr gtnr.computation.card.usage_unknown
            // # Unknown
            // # zh_CN 未知
            return tr("gtnr.computation.card.usage_unknown");
        }
        return (tag.getBoolean("usagePartial") ? "≥" : "") + formatNumber(amount) + " CW/t";
    }

    private static String rate(long amount) {
        return rateNumber(amount) + " CW/t";
    }

    private static String rateNumber(long amount) {
        String digits = Long.toString(amount);
        return digits.length() <= 8 ? formatNumber(amount)
            : digits.charAt(0) + "." + digits.substring(1, 4) + "e" + (digits.length() - 1);
    }

    private void text(String value, int x, int y, int width, int color) {
        font.drawString(font.trimStringToWidth(value, Math.max(0, width)), x, y, color);
    }

    private static String tr(String key, Object... arguments) {
        return StatCollector.translateToLocalFormatted(key, arguments);
    }

    private final class SourcePage {

        private final ThemedButton<?> open;
        private final AE2Button back;
        private final ButtonWidget<?>[] entries = new ButtonWidget<?>[Layout.MAX_ROWS];
        private final AE2Button[] choose = new AE2Button[Layout.MAX_ROWS], approve = new AE2Button[Layout.MAX_ROWS],
            reject = new AE2Button[Layout.MAX_ROWS], revoke = new AE2Button[Layout.MAX_ROWS];
        private final PlayerHeadCache heads = new PlayerHeadCache(
            () -> new File(Minecraft.getMinecraft().mcDataDir, "config/GTNeverReset/computation-source-heads"),
            "gtnr_computation_source",
            GTNeverReset.LOG);
        private final Map<String, ResourceLocation> visibleHeads = new HashMap<>();
        private NBTTagCompound lastHeadSnapshot;
        private int headTicks;
        private int defaultSkinHeight;

        private SourcePage() {
            open = new ThemedButton<>().name("sources")
                .background(IDrawable.EMPTY)
                .hoverBackground(IDrawable.EMPTY)
                .action(() -> session.sources(true))
                .setEnabledIf(widget -> !sources())
                .tooltipBuilder(tip -> {
                    tip.addLine(sourceLabel() + " " + sourceName());
                    if (view().hasKey("sourceId") && !view().getBoolean("sourceAuthorized"))
                        tip.addLine(tr("gtnr.computation.card.source.unavailable"));
                    // #tr gtnr.computation.card.transmitters
                    // # Transmitters %s
                    // # zh_CN 发送接口 %s
                    tip.addLine(tr("gtnr.computation.card.transmitters", view().getInteger("senderCount")));
                    int requests = view().getInteger("sourceRequests");
                    if (requests > 0) tip.addLine(requestsLabel(requests));
                })
                .tooltipAutoUpdate(true);
            child(open);
            back = new AE2Button(() -> tr("gtnr.power.gui.back"), () -> session.sources(false)).name("source_back")
                .setEnabledIf(widget -> sources());
            child(back);
            for (int i = 0; i < entries.length; i++) {
                int index = i;
                entries[i] = new ThemedButton<>().name("source_row_" + i)
                    .background(IDrawable.EMPTY)
                    .hoverBackground(IDrawable.EMPTY)
                    .action(() -> select(index))
                    .setEnabledIf(widget -> visible(index))
                    .tooltipBuilder(tip -> {
                        var row = session.row(index);
                        tip.addLine(row.getString("name"));
                        if (isType(index, "source")) {
                            tip.addLine(formatNumber(row.getLong("senderRate")) + " CW/t");
                            tip.addLine(accessLabel(row));
                        } else {
                            tip.addLine(entryDescription(row));
                        }
                    })
                    .tooltipAutoUpdate(true);
                child(entries[i]);
                choose[i] = new AE2Button(() -> accessLabel(session.row(index)), () -> select(index))
                    .name("source_" + i)
                    .available(() -> canSelect(index))
                    .setEnabledIf(widget -> isType(index, "source"));
                child(choose[i]);
                // #tr gtnr.computation.card.source.approve
                // # Approve
                // # zh_CN 同意
                approve[i] = sourceAction(
                    "source_approve_" + i,
                    "gtnr.computation.card.source.approve",
                    "request",
                    index,
                    () -> session.answerRequest(
                        session.row(index)
                            .getString("id"),
                        true));
                // #tr gtnr.computation.card.source.reject
                // # Deny
                // # zh_CN 拒绝
                reject[i] = sourceAction(
                    "source_reject_" + i,
                    "gtnr.computation.card.source.reject",
                    "request",
                    index,
                    () -> session.answerRequest(
                        session.row(index)
                            .getString("id"),
                        false));
                // #tr gtnr.computation.card.source.revoke
                // # Revoke
                // # zh_CN 撤销授权
                revoke[i] = sourceAction(
                    "source_revoke_" + i,
                    "gtnr.computation.card.source.revoke",
                    "grant",
                    index,
                    () -> session.revokeSourceAccess(
                        session.row(index)
                            .getString("id")));
            }
        }

        private AE2Button sourceAction(String name, String label, String type, int index, Runnable action) {
            AE2Button button = new AE2Button(() -> tr(label), action).name(name)
                .setEnabledIf(widget -> isType(index, type));
            child(button);
            return button;
        }

        private void layout(int column) {
            open.pos(10, 19)
                .size(column - 4, 34);
            back.pos(footerLeft, layout.height() - 27)
                .size(42, 20);
            int right = rowRight();
            for (int i = 0; i < entries.length; i++) {
                int y = ROW_TOP + i * ROW_HEIGHT;
                entries[i].pos(10, y)
                    .size(right - 120, ROW_HEIGHT);
                choose[i].pos(right - 72, y + 2)
                    .size(68, 20);
                approve[i].pos(right - 108, y + 2)
                    .size(50, 20);
                reject[i].pos(right - 54, y + 2)
                    .size(50, 20);
                revoke[i].pos(right - 72, y + 2)
                    .size(68, 20);
            }
        }

        private void drawSourceSummary(AE2Look look, int text, int detail, int column, long supply) {
            if (open.isHovering()) GuiDraw.drawRect(10, 19, column - 4, 34, look.hover());
            int requests = view().getInteger("sourceRequests");
            String label = requests == 0 ? sourceLabel() : sourceLabel() + " (" + requests + ")";
            text(label, 14, 23, column - 12, text);
            text(sourceName(), 14, 34, column - 12, detail);
            text(rate(supply), 14, 44, column - 12, supply > 0 ? rateColor(look, false, RateKind.SEND) : detail);
        }

        private void drawHeading(int foreground, int detail) {
            int available = layout.width() - 2 * EDGE;
            text(
                tr("item.gtneverreset.wireless_computation_card.name") + " · " + sourceLabel(),
                EDGE,
                6,
                available,
                foreground);
            // #tr gtnr.computation.card.source.description
            // # Choose a source. Another team must approve your request before you can receive its computation.
            // # zh_CN 选择算力源。使用其他队伍的算力前，需要对方同意申请。
            int y = 25;
            for (String line : font
                .listFormattedStringToWidth(tr("gtnr.computation.card.source.description"), available)) {
                text(line, EDGE, y, available, detail);
                y += 11;
            }
            int requests = view().getInteger("sourceRequests");
            if (requests > 0) text(requestsLabel(requests), EDGE, y + 4, available, foreground);
        }

        private void drawRow(AE2Look look, int line, int index, boolean hovered) {
            NBTTagCompound row = session.row(index);
            if (!row.hasKey("id")) return;
            boolean selected = isSelectedSource(row);
            int y = ROW_TOP + index * ROW_HEIGHT, right = rowRight();
            if (selected) look.drawSelectedRow(9, y, right - 9, ROW_HEIGHT - 1);
            else if (hovered) GuiDraw.drawRect(9, y, right - 9, ROW_HEIGHT - 1, look.hover());
            GuiDraw.drawRect(9, y + ROW_HEIGHT - 1, right - 9, 1, line);
            String name = row.getString("name");
            drawHead(name, 12, y + 4);
            Platform.setupDrawFont();
            int text = selected ? look.selectedText() : look.listText();
            int detail = selected ? text : look.listDetail();
            boolean source = "source".equals(row.getString("type"));
            int width = right - 33 - (source ? 76 : 112);
            text(name, 33, y + 2, width, text);
            if (source) {
                long supply = row.getLong("senderRate");
                text(rate(supply), 33, y + 13, width, supply > 0 ? rateColor(look, selected, RateKind.SEND) : detail);
            } else {
                text(entryDescription(row), 33, y + 13, width, detail);
            }
        }

        private void drawHead(String name, int x, int y) {
            ResourceLocation cached = visibleHeads.get(name);
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(cached == null ? SkinManager.field_152793_a : cached);
            GL11.glColor4f(1, 1, 1, 1);
            GL11.glEnable(GL11.GL_BLEND);
            if (cached != null) {
                Gui.func_152125_a(x, y, 0, 0, 1, 1, 16, 16, 1, 1);
                return;
            }
            if (defaultSkinHeight == 0) {
                int height = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
                int width = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
                defaultSkinHeight = width == 0 ? 32 : Math.max(32, height * 64 / width);
            }
            Gui.func_152125_a(x, y, 8, 8, 8, 8, 16, 16, 64, defaultSkinHeight);
        }

        private void updateHeads() {
            NBTTagCompound snapshot = view();
            if (lastHeadSnapshot == snapshot && ++headTicks < 20) return;
            headTicks = 0;
            lastHeadSnapshot = snapshot;
            visibleHeads.clear();
            for (int i = 0; visible(i); i++) {
                String name = session.row(i)
                    .getString("name");
                if (!visibleHeads.containsKey(name)) visibleHeads.put(name, heads.texture(name));
            }
        }

        private void releaseHeads() {
            visibleHeads.clear();
            heads.refresh();
        }

        private void select(int index) {
            if (canSelect(index)) session.selectSource(
                session.row(index)
                    .getString("id"));
        }

        private boolean canSelect(int index) {
            if (!isType(index, "source")) return false;
            var row = session.row(index);
            if (isSelectedSource(row)) return false;
            String access = row.getString("access");
            return "AUTHORIZED".equals(access) || "AVAILABLE".equals(access);
        }

        private boolean isType(int index, String type) {
            return visible(index) && type.equals(
                session.row(index)
                    .getString("type"));
        }

        private boolean visible(int index) {
            return sources() && hasVisibleRow(index);
        }

        private boolean isSelectedSource(NBTTagCompound row) {
            return row.getBoolean("selected") && "source".equals(row.getString("type"))
                && "AUTHORIZED".equals(row.getString("access"));
        }

        private String sourceName() {
            String name = view().getString("sourceName");
            // #tr gtnr.computation.card.source.own
            // # My team
            // # zh_CN 我的队伍
            return name.isEmpty() ? tr("gtnr.computation.card.source.own") : name;
        }

        private String emptyLabel() {
            // #tr gtnr.computation.card.source.empty
            // # No computation sources or requests to show.
            // # zh_CN 暂无可显示的算力源或申请。
            return tr("gtnr.computation.card.source.empty");
        }

        private String entryDescription(NBTTagCompound row) {
            if ("request".equals(row.getString("type"))) {
                // #tr gtnr.computation.card.source.request_row
                // # Requested access to your computation
                // # zh_CN 申请使用你的算力
                return tr("gtnr.computation.card.source.request_row");
            }
            // #tr gtnr.computation.card.source.grant_row
            // # Has access to your computation
            // # zh_CN 已获准使用你的算力
            return tr("gtnr.computation.card.source.grant_row");
        }

        private String accessLabel(NBTTagCompound row) {
            if (isSelectedSource(row)) {
                // #tr gtnr.computation.card.source.selected
                // # Selected
                // # zh_CN 当前使用
                return tr("gtnr.computation.card.source.selected");
            }
            return switch (row.getString("access")) {
                case "AUTHORIZED" -> tr("gtnr.power.gui.select");
                // #tr gtnr.computation.card.source.pending
                // # Pending
                // # zh_CN 等待同意
                case "PENDING" -> tr("gtnr.computation.card.source.pending");
                // #tr gtnr.computation.card.source.request
                // # Request
                // # zh_CN 申请
                case "AVAILABLE" -> tr("gtnr.computation.card.source.request");
                // #tr gtnr.computation.card.source.unavailable
                // # Unavailable
                // # zh_CN 不可用
                default -> tr("gtnr.computation.card.source.unavailable");
            };
        }

        private String requestsLabel(int amount) {
            // #tr gtnr.computation.card.source.requests
            // # Pending requests %s
            // # zh_CN 待处理申请 %s
            return tr("gtnr.computation.card.source.requests", amount);
        }

        private String sourceLabel() {
            // #tr gtnr.computation.card.source
            // # Computation source
            // # zh_CN 算力源
            return tr("gtnr.computation.card.source");
        }
    }

    private enum RateKind {
        SEND,
        RECEIVE,
        USAGE
    }
}
