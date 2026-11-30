package com.xyp.gtneverreset.client.wireless;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.nbt.NBTTagCompound;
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
import com.xyp.gtneverreset.common.gui.WirelessComputationCardGui.EndpointState;
import com.xyp.gtneverreset.common.gui.WirelessComputationCardGui.Session;
import com.xyp.gtneverreset.common.wireless.WirelessPowerSavedData;
import com.xyp.gtneverreset.config.ScreenThemeConfig;
import com.xyp.gtnrlib.gui.theme.AE2Theme;
import com.xyp.gtnrlib.gui.theme.AE2Theme.Icon;
import com.xyp.gtnrlib.gui.theme.ae2.AE2Look;
import com.xyp.gtnrlib.gui.widget.CycleDropdown;
import com.xyp.gtnrlib.gui.widget.IconButton;
import com.xyp.gtnrlib.gui.widget.Scrollbar;
import com.xyp.gtnrlib.gui.widget.ThemedButton;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gtneioreplugin.util.DimensionHelper;
import tectech.thing.CustomItemList;

@SideOnly(Side.CLIENT)
public final class WirelessComputationCardPanel extends ModularPanel {

    private static final String NAME = "wireless_computation_card";
    private static final int ROW_TOP = 91, ROW_HEIGHT = 24, EDGE = 10, ACTION_SIZE = 16;
    private static final EndpointState[] STATES = EndpointState.values();
    private final Session session;
    private final String themeId = ScreenThemeConfig.wirelessComputationCard.themeId;
    private final AE2Theme.Variant variant = AE2Theme.variant(themeId);
    private final int scrollWidth = AE2Theme.scrollbarWidth(variant);
    private final FontRenderer font = Minecraft.getMinecraft().fontRenderer;
    private final ItemDrawable transmitter = new ItemDrawable(CustomItemList.dataOut_Hatch.get(1));
    private final ItemDrawable receiver = new ItemDrawable(CustomItemList.dataIn_Hatch.get(1));
    private final List<ButtonWidget<?>> chips = new ArrayList<>();
    private final ButtonWidget<?>[] rows = new ButtonWidget<?>[Layout.MAX_ROWS];
    private final IconButton[] edit = new IconButton[Layout.MAX_ROWS], copy = new IconButton[Layout.MAX_ROWS],
        remove = new IconButton[Layout.MAX_ROWS];
    private final TextFieldWidget search, priorityField, limitField;
    private final IconButton apply, unlink, refresh;
    private final CycleDropdown<String> dimension;
    private final Scrollbar scrollbar;
    private final IntValue priority = new IntValue(0), limit = new IntValue(Integer.MAX_VALUE);
    private Layout layout = Layout.forScreen(332, 240);
    private UUID selected;
    private String filterText = "", sentFilter = "";
    private int requestedRows;
    private int footerLeft = EDGE;
    private int[] lastDimensions = new int[0], lastCounts = new int[0];

    public WirelessComputationCardPanel(Session session) {
        super(NAME);
        this.session = session;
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
                        .toLowerCase(Locale.ROOT)));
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
            .value(new StringValue.Dynamic(() -> filterText, text -> filterText = text));
        child(search);
        dimension = WirelessCardFilters
            .choice(
                NAME + "_dimension",
                String.class,
                () -> dimensionLabel(selectedDimension()),
                WirelessComputationCardPanel::dimensionLabel,
                variant)
            .name("dimension")
            .maxVerticalMenuSize(120);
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
                    tip.addLine(formatNumber(row.getLong("rate")) + " CW/t");
                    if (!row.getBoolean("sender")) {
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
            // #tr gtnr.computation.card.settings
            // # Receiver settings
            // # zh_CN 接收接口设置
            edit[i] = addAction("edit_" + i, Icon.GEAR, "gtnr.computation.card.settings", () -> select(index));
            edit[i].setEnabledIf(
                widget -> hasRow(index) && !session.row(index)
                    .getBoolean("sender"));
            remove[i] = addAction("unlink_" + i, Icon.REMOVE, "gtnr.power.gui.remove", () -> {
                UUID id = rowId(session.row(index));
                if (id != null) session.disconnect(id);
            });
            remove[i].setEnabledIf(widget -> hasRow(index));
        }
    }

    public ModularScreen screen() {
        return new ModularScreen(GTNeverReset.MODID, this) {

            @Override
            public void onResize(int width, int height) {
                resizeLayout(width, height);
                super.onResize(width, height);
            }
        }.useTheme(themeId);
    }

    @Override
    public void onOpen(ModularScreen screen) {
        resizeLayout(screen.getScreenArea().width, screen.getScreenArea().height);
        super.onOpen(screen);
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        if (!session.isValid()) return;
        if (!Arrays.equals(lastCounts, view().getIntArray("counts"))) {
            lastCounts = view().getIntArray("counts");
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
        if (requestedRows != layout.rows()) {
            requestedRows = layout.rows();
            session.resize(requestedRows);
        } else if (!sentFilter.equals(filterText)) {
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
        // Leave room for the NEI shortcuts at large GUI scales.
        footerLeft = height - footer < 40 ? Math.max(EDGE, 46 - (width - panelWidth) / 2) : EDGE;
        scrollbar.pos(panelWidth - EDGE - scrollWidth, ROW_TOP - 3)
            .size(scrollWidth, layout.rows() * ROW_HEIGHT + 4);
        search.pos(EDGE, 74)
            .size(panelWidth - 124, 12);
        dimension.pos(panelWidth - 110, 73)
            .size(100, 14);
        layoutChips();
        for (int i = 0; i < rows.length; i++) {
            int y = ROW_TOP + i * ROW_HEIGHT;
            rows[i].pos(EDGE, y)
                .size(rowRight() - EDGE - 58, ROW_HEIGHT);
            copy[i].pos(rowRight() - 55, y + 4)
                .size(ACTION_SIZE, ACTION_SIZE);
            edit[i].pos(rowRight() - 37, y + 4)
                .size(ACTION_SIZE, ACTION_SIZE);
            remove[i].pos(rowRight() - 19, y + 4)
                .size(ACTION_SIZE, ACTION_SIZE);
        }
        priorityField.pos(panelWidth - 229, footer - 15)
            .size(58, 12);
        limitField.pos(panelWidth - 163, footer - 15)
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
            index -> stateLabel(STATES[index]),
            index -> stateCount(STATES[index]));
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
            drawOverview(look, text, detail, line);
            look.drawWell(8, ROW_TOP - 3, rowRight() - 7, layout.rows() * ROW_HEIGHT + 4);
            int mouseX = context.getAbsMouseX() - getArea().x;
            int mouseY = context.getAbsMouseY() - getArea().y - ROW_TOP;
            int hovered = isBelowMouse() && mouseX >= 9 && mouseX < rowRight() && mouseY >= 0 ? mouseY / ROW_HEIGHT
                : -1;
            for (int i = 0; hasRow(i); i++) drawRow(context, theme, look, line, i, hovered == i);
            if (!hasRow(0)) {
                // #tr gtnr.computation.card.empty
                // # No matching optical connectors.
                // # zh_CN 没有匹配的光学接口。
                text(tr("gtnr.computation.card.empty"), 14, ROW_TOP + 10, rowRight() - 28, detail);
            }
            drawFooter(text);
        } finally {
            GL11.glPopAttrib();
        }
    }

    private void drawOverview(AE2Look look, int text, int detail, int line) {
        int width = layout.width(), column = (width - 20) / 3;
        int total = view().getInteger("total"), loaded = view().getInteger("loaded");
        long supply = view().getLong("senderRate"), delivered = view().getLong("receiverRate");
        text(tr("item.gtneverreset.wireless_computation_card.name"), 10, 6, width - 20, text);
        // #tr gtnr.computation.card.supply
        // # Computation supplied
        // # zh_CN 算力供给
        text(tr("gtnr.computation.card.supply"), 14, 23, column - 12, text);
        // #tr gtnr.computation.card.transmitters
        // # Transmitters %s
        // # zh_CN 发送接口 %s
        text(tr("gtnr.computation.card.transmitters", view().getInteger("senderCount")), 14, 34, column - 12, detail);
        text(rate(supply), 14, 44, column - 12, look.good());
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
        drawStat(
            x,
            column - 12,
            tr("gtnr.computation.card.delivered"),
            rate(delivered),
            supply == 0 ? 0 : (double) delivered / supply,
            look.good(),
            text,
            line);
        // #tr gtnr.computation.card.unused
        // # Unused %s
        // # zh_CN 未分配 %s
        text(tr("gtnr.computation.card.unused", rate(Math.max(0, supply - delivered))), x, 44, column - 12, detail);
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
        boolean chosen = selected != null && selected.equals(rowId(row));
        if (chosen) look.drawSelectedRow(9, y, rowRight() - 9, ROW_HEIGHT - 1);
        else if (hovered) GuiDraw.drawRect(9, y, rowRight() - 9, ROW_HEIGHT - 1, look.hover());
        GuiDraw.drawRect(9, y + ROW_HEIGHT - 1, rowRight() - 9, 1, line);
        (row.getBoolean("sender") ? transmitter : receiver).draw(context, 12, y + 4, 16, 16, theme.getTheme());
        Platform.setupDrawFont();
        int text = chosen ? look.selectedText() : look.listText();
        int detail = chosen ? text : look.listDetail();
        int stateX = rowRight() - 135;
        text(rowName(row), 32, y + 2, stateX - 36, text);
        text(position(row, true), 32, y + 13, stateX - 36, detail);
        long rate = row.getLong("rate");
        EndpointState state = !row.getBoolean("online") ? EndpointState.OFFLINE
            : rate > 0 ? EndpointState.ACTIVE : EndpointState.IDLE;
        text(stateLabel(state), stateX, y + 2, 73, chosen ? text : stateColor(state, look));
        if (state != EndpointState.OFFLINE) text(rate(rate), stateX, y + 13, 73, detail);
    }

    private void drawFooter(int foreground) {
        int width = layout.width(), bottom = layout.height();
        // #tr gtnr.computation.card.matches
        // # Connectors: %s
        // # zh_CN 接口数：%s
        text(
            tr("gtnr.computation.card.matches", view().getInteger("matched")),
            footerLeft,
            bottom - 17,
            width - (editable() ? 233 : 64) - footerLeft,
            foreground);
        if (!editable()) return;
        // #tr gtnr.computation.card.priority
        // # Priority
        // # zh_CN 优先级
        text(tr("gtnr.computation.card.priority"), width - 229, bottom - 26, 58, foreground);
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
        selected = rowId(row);
        if (selected == null) return;
        priority.setIntValue(row.getInteger("priority"));
        limit.setIntValue(row.getInteger("limit"));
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
        return WirelessPowerSavedData.uuid(row, "id");
    }

    private NBTTagCompound view() {
        return session.display();
    }

    private boolean hasRow(int index) {
        return index < layout.rows() && session.row(index)
            .hasKey("id");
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

    private static String rowName(NBTTagCompound row) {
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

    private static String rate(long amount) {
        String digits = Long.toString(amount);
        return (digits.length() <= 8 ? formatNumber(amount)
            : digits.charAt(0) + "." + digits.substring(1, 4) + "e" + (digits.length() - 1)) + " CW/t";
    }

    private void text(String value, int x, int y, int width, int color) {
        font.drawString(font.trimStringToWidth(value, Math.max(0, width)), x, y, color);
    }

    private static String tr(String key, Object... arguments) {
        return StatCollector.translateToLocalFormatted(key, arguments);
    }
}
