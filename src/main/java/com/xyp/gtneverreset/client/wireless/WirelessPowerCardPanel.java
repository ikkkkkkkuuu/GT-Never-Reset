package com.xyp.gtneverreset.client.wireless;

import static com.xyp.gtneverreset.common.gui.WirelessPowerCardGui.*;
import static net.minecraft.client.gui.Gui.drawRect;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.resources.SkinManager;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;

import org.jetbrains.annotations.NotNull;
import org.lwjgl.input.Keyboard;
import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.api.IPanelHandler;
import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.utils.Platform;
import com.cleanroommc.modularui.value.BoolValue;
import com.cleanroommc.modularui.value.IntValue;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.ToggleButton;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.minecraft.MinecraftProfileTexture;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.gui.WirelessPowerCardGui.Session;
import com.xyp.gtneverreset.common.item.items.WirelessPowerCard;
import com.xyp.gtneverreset.loader.ItemLoader;
import com.xyp.gtnrlib.gui.theme.AE2Theme;
import com.xyp.gtnrlib.gui.theme.AE2Theme.Icon;
import com.xyp.gtnrlib.gui.widget.CycleDropdown;
import com.xyp.gtnrlib.gui.widget.RowScrollbar;
import com.xyp.gtnrlib.gui.widget.ThemedButton;

import appeng.core.localization.ColorUtils;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.GregTechAPI;
import gtneioreplugin.util.DimensionHelper;

@SideOnly(Side.CLIENT)
public final class WirelessPowerCardPanel extends ModularPanel {

    private static final String NAME = "wireless_power_card", DIMENSION_MENU = NAME + "_dimension",
        SORT_MENU = NAME + "_sort";
    private static final PowerState[] STATES = PowerState.values();
    private static final int MAX_INPUT_ROWS = 8, SPLITTER = 8, GAP = 4, HEAD = 14;
    private final Session session;
    private final WirelessCardSettings settings;
    private final IPanelHandler settingsPanel, reportPanel, unlinkPanel;
    private final FontRenderer font = Minecraft.getMinecraft().fontRenderer;
    private final Map<String, Portrait> portraits = new HashMap<>();
    private final Map<Integer, ItemStack> icons = new HashMap<>();
    private final ItemStack card = new ItemStack(ItemLoader.wirelessPowerCard);
    private final Flow main = Flow.column(), toolbar = Flow.row(), stats = Flow.row(), queries = Flow.row(),
        chips = Flow.row(), body = Flow.row(), list = Flow.column(), listBody = Flow.row(), rows = Flow.column(),
        footer = Flow.row(), inspect = Flow.column(), inputs = Flow.row(), hatches = Flow.column(), ops = Flow.row(),
        sourcePage = Flow.column(), sourceList = Flow.row(), sourceLines = Flow.column();
    private final ButtonWidget<?>[] deviceRows = new ButtonWidget<?>[MAX_ROWS],
        hatchRows = new ButtonWidget<?>[MAX_INPUT_ROWS], filters = new ButtonWidget<?>[STATES.length];
    private final Flow[] networks = new Flow[MAX_ROWS];
    private final RowScrollbar scrollbar, hatchBar, sourceBar;
    private final ThemedButton<?> startAll, gear, startOne, history, pause, requests, sourceLink, watts, online, faults,
        clear, check, back, header, title, hostLine, source, summary, reason, selected, empty;
    private final Flow hostActions = Flow.row(), description = Flow.row(), inputHeader = Flow.row();
    private final ToggleButton automatic, merge;
    private final TextFieldWidget search;
    private final CycleDropdown<String> dimension;
    private final CycleDropdown<Integer> sorting;
    private final Divider divider = new Divider();
    private AE2Theme.Variant variant;
    private NBTTagCompound lastView, unlinkTarget = new NBTTagCompound();
    private String searchText = "", inputId = "", selectedId = "", lastQuery = "";
    private int xSize, ySize, visibleRows, requestedRows, rowHeight, inputOffset, inputRows, lastSerial, screenWidth,
        screenHeight;
    private int ack;
    private boolean narrow, showDetails, opening, awaitReport;

    public WirelessPowerCardPanel(Session session) {
        super(NAME);
        this.session = session;
        settings = new WirelessCardSettings(this::changed);
        variant = settings.variant();
        settingsPanel = IPanelHandler.simple(this, (parent, player) -> settings.panel(), true);
        reportPanel = IPanelHandler.simple(this, (parent, player) -> new Report(), true);
        unlinkPanel = IPanelHandler.simple(this, (parent, player) -> confirmUnlink(), true);
        title = flat(() -> {}, this::drawTitle);
        // #tr gtnr.power.gui.start
        // # Start
        // # zh_CN 启动
        // #tr gtnr.power.gui.batch
        // # Start all
        // # zh_CN 一键启动
        startAll = key(
            () -> (narrow ? tr("gtnr.power.gui.start") : tr("gtnr.power.gui.batch")) + " "
                + view().getInteger("startable"),
            () -> begin(true),
            this::canStartAll).selected(this::canStartAll)
                .name("start_all");
        startAll.tooltipBuilder(t -> {
            // #tr gtnr.power.gui.scope
            // # Start eligible controllers in the current filter, across all pages.
            // # zh_CN 启动当前筛选范围内所有页中符合条件的主机。
            t.addLine(tr("gtnr.power.gui.scope"));
            // #tr gtnr.power.gui.ready
            // # Ready
            // # zh_CN 可启动
            t.addLine(
                stateLabel(PowerState.POWER_LOSS) + " "
                    + view().getInteger("stopped")
                    + " / "
                    + tr("gtnr.power.gui.ready")
                    + " "
                    + view().getInteger("startable"));
            // #tr gtnr.power.gui.guard
            // # Skips manual stops, faults, missing permissions and unavailable power.
            // # zh_CN 跳过手动停机、故障、权限不足和供电未恢复的主机。
            t.addLine(tr("gtnr.power.gui.guard"));
            t.addLine(progressHint());
        })
            .tooltipAutoUpdate(true);
        // #tr gtnr.power.gui.log
        // # Log
        // # zh_CN 记录
        // #tr gtnr.power.gui.history
        // # Results
        // # zh_CN 启动记录
        history = key(
            () -> narrow ? tr("gtnr.power.gui.log") : tr("gtnr.power.gui.history"),
            () -> reportPanel.openPanel(),
            () -> log().getInteger("total") > 0).name("history");
        // #tr gtnr.power.gui.inbox
        // # Inbox
        // # zh_CN 申请
        // #tr gtnr.power.gui.requests
        // # Requests
        // # zh_CN 待处理申请
        requests = key(
            () -> (narrow ? tr("gtnr.power.gui.inbox") : tr("gtnr.power.gui.requests")) + " "
                + view().getInteger("requestCount"),
            this::showSources,
            () -> true);
        automatic = toggle(() -> view().getBoolean("auto"), AUTO);
        // #tr gtnr.power.gui.settings
        // # Layout and colors
        // # zh_CN 布局与颜色
        gear = iconButton(Icon.GEAR, () -> tr("gtnr.power.gui.settings"), () -> settingsPanel.openPanel(), () -> true)
            .name("settings");
        toolbar.childPadding(GAP)
            .child(title)
            .child(startAll)
            .child(history)
            .child(requests)
            .child(automatic)
            .child(gear)
            .child(refresh());
        sourceLink = flat(this::showSources, this::drawSource).name("sources");
        sourceLink.tooltipBuilder(t -> {
            // #tr gtnr.power.gui.source_hint
            // # Power source for newly linked devices
            // # zh_CN 新接入设备使用的供电源
            t.addLine(tr("gtnr.power.gui.source_hint") + "  " + view().getString("sourceName"));
            t.addLine(balance(view(), true));
            t.addLine(requestsLabel(view().getInteger("requestCount")));
        })
            .tooltipAutoUpdate(true);
        watts = flat(() -> request(SORT, "2"), (x, y, w, h, lit) -> stat(x, y, w, h, lit, -1));
        online = flat(() -> state(PowerState.CONNECTED), (x, y, w, h, lit) -> stat(x, y, w, h, lit, 1));
        faults = flat(() -> state(PowerState.FAULTS), (x, y, w, h, lit) -> stat(x, y, w, h, lit, 6));
        stats.collapseDisabledChild()
            .child(sourceLink)
            .child(watts)
            .child(online)
            .child(faults);
        search = new TextFieldWidget().setMaxLength(64)
            .padding(3, 0)
            // #tr gtnr.power.gui.search
            // # Search devices, sources or coordinates...
            // # zh_CN 搜索设备、电网或坐标…
            .hintText(tr("gtnr.power.gui.search"))
            .autoUpdateOnChange(true)
            .value(new StringValue.Dynamic(() -> searchText, text -> {
                if (searchText.equals(text)) return;
                searchText = text;
                request(FILTER, text);
            }));
        dimension = WirelessCardFilters
            .choice(
                DIMENSION_MENU,
                String.class,
                () -> dimensionLabel(selectedDimension(), false),
                id -> dimensionLabel(id, true),
                settings::variant)
            .maxVerticalMenuSize(120);
        dimension.value(new StringValue.Dynamic(this::selectedDimension, id -> request(DIMENSION, id)));
        sorting = WirelessCardFilters.choice(
            SORT_MENU,
            Integer.class,
            () -> sortName(view().getInteger("sort")),
            WirelessPowerCardPanel::sortName,
            settings::variant);
        sorting.choices(List.of(0, 1, 2, 3));
        sorting.value(new IntValue.Dynamic(() -> view().getInteger("sort"), i -> request(SORT, Integer.toString(i))));
        queries.childPadding(GAP)
            .child(search)
            .child(sorting)
            .child(dimension);
        chips.childPadding(3);
        for (PowerState state : STATES) {
            if (state == PowerState.FAULTS) continue;
            int i = state.ordinal();
            filters[i] = WirelessCardFilters.chip(
                () -> chipLabel(state),
                () -> stateCount(state),
                () -> settings.color(i, activeState() == state),
                () -> i == 0 || activeState() == state || stateCount(state) > 0,
                () -> activeState() == state,
                () -> {
                    state(state);
                    return true;
                });
            filters[i].tooltipBuilder(t -> t.addLine(stateLabel(state) + "  " + stateCount(state)))
                .tooltipAutoUpdate(true);
            chips.child(filters[i]);
        }
        header = flat(() -> request(SORT, view().getInteger("sort") == 1 ? "0" : "1"), this::drawHeader);
        header.tooltipBuilder(t -> t.addLine(sortName(1)));
        scrollbar = mainBar();
        rows.padding(1, 3)
            .background(this::well);
        for (int i = 0; i < MAX_ROWS; i++) {
            int index = i;
            deviceRows[i] = flat(
                () -> open(index),
                (x, y, w, h, lit) -> drawRow(row(index), x, y, w, h, lit, false, index)).name("device_" + i);
            tip(deviceRows[i], () -> row(index));
            rows.child(deviceRows[i]);
        }
        listBody.childPadding(GAP)
            .child(rows)
            .child(scrollbar);
        list.child(header)
            .child(listBody);
        // #tr gtnr.power.gui.back
        // # Back
        // # zh_CN 返回
        back = key(() -> tr("gtnr.power.gui.back"), () -> {
            showDetails = false;
            layout();
        }, () -> true);
        ThemedButton<?> identity = flat(() -> request(STEP, "selected"), this::drawIdentity);
        tip(identity, this::controller);
        description.childPadding(2)
            .collapseDisabledChild()
            .child(back.size(36, 18))
            .child(
                identity.expanded()
                    .height(24))
            // #tr gtnr.power.gui.controller_copy
            // # Copy controller coordinates
            // # zh_CN 复制主机坐标
            .child(
                iconButton(
                    Icon.COPY,
                    () -> tr("gtnr.power.gui.controller_copy"),
                    () -> copyPosition(controller()),
                    this::hasSelection).size(16, 16));
        hostLine = flat(() -> {}, this::drawHost);
        // #tr gtnr.power.gui.start_one
        // # Start
        // # zh_CN 启动主机
        startOne = key(() -> tr("gtnr.power.gui.start_one"), () -> begin(false), this::canStart)
            .selected(this::canStart)
            .name("start_one");
        startOne.tooltipBuilder(t -> {
            t.addLine(blockText(controller().getString("block")));
            // #tr gtnr.power.gui.dedup
            // # Each controller starts once, regardless of input count.
            // # zh_CN 同一主机接入多个能源仓时只启动一次。
            t.addLine(tr("gtnr.power.gui.dedup"));
            t.addLine(progressHint());
        })
            .tooltipAutoUpdate(true);
        hostActions.child(
            hostLine.expanded()
                .height(18))
            .child(startOne.size(64, 18));
        source = flat(this::showSources, this::drawInputSource);
        summary = flat(() -> {}, this::drawSummary);
        inputHeader.collapseDisabledChild()
            .childPadding(2)
            .child(inputPage(true))
            .child(
                summary.expanded()
                    .height(12))
            .child(inputPage(false));
        hatchBar = new RowScrollbar(() -> inputOffset, this::maxInputs, this::scrollHatches);
        hatches.padding(1, 3)
            .background(this::well);
        for (int i = 0; i < MAX_INPUT_ROWS; i++) {
            int index = i;
            hatchRows[i] = flat(
                () -> pickInput(index + inputOffset),
                (x, y, w, h, lit) -> drawRow(input(index + inputOffset), x, y, w, h, lit, true, index + inputOffset))
                    .name("input_" + i);
            tip(hatchRows[i], () -> input(index + inputOffset));
            hatches.child(hatchRows[i]);
        }
        inputs.childPadding(3)
            .child(
                hatches.expanded()
                    .heightRel(1f))
            .child(hatchBar.heightRel(1f));
        selected = flat(() -> copyPosition(target()), this::drawTarget);
        reason = flat(() -> {}, this::drawReason);
        reason.tooltipBuilder(t -> t.addLine(reason()))
            .tooltipAutoUpdate(true);
        // #tr gtnr.power.gui.resume
        // # On
        // # zh_CN 恢复
        // #tr gtnr.power.gui.pause
        // # Off
        // # zh_CN 暂停
        pause = key(
            () -> target().getBoolean("paused") ? tr("gtnr.power.gui.resume") : tr("gtnr.power.gui.pause"),
            () -> act(PAUSE),
            this::hasTarget).name("pause");
        // #tr gtnr.power.gui.pause_hint
        // # Change power for this input only
        // # zh_CN 只切换当前目标的无线供电
        pause.tooltipBuilder(t -> t.addLine(tr("gtnr.power.gui.pause_hint")));
        ops.childPadding(2)
            // #tr gtnr.power.gui.teleport
            // # Jump
            // # zh_CN 传送
            .child(key(() -> tr("gtnr.power.gui.teleport"), () -> act(TELEPORT), this::loaded))
            // #tr gtnr.power.gui.copy
            // # Copy
            // # zh_CN 复制
            .child(key(() -> tr("gtnr.power.gui.copy"), () -> copyPosition(target()), this::hasTarget))
            // #tr gtnr.power.gui.highlight
            // # Mark
            // # zh_CN 高亮
            .child(key(() -> tr("gtnr.power.gui.highlight"), () -> act(HIGHLIGHT), this::loaded))
            .child(pause)
            // #tr gtnr.power.gui.remove
            // # Unlink
            // # zh_CN 解绑
            .child(key(() -> tr("gtnr.power.gui.remove"), () -> {
                unlinkTarget = target();
                unlinkPanel.openPanel();
            }, this::hasTarget));
        for (IWidget op : ops.getChildren()) ((Widget<?>) op).expanded()
            .height(19);
        inspect.childPadding(2)
            .child(description)
            .child(hostActions)
            .child(source)
            .child(inputHeader)
            .child(inputs)
            .child(selected)
            .child(reason)
            .child(ops);
        empty = flat(() -> {}, this::drawEmpty);
        body.reverseLayout(settings.left())
            .collapseDisabledChild()
            .child(list)
            .child(divider)
            .child(inspect)
            .child(empty);
        merge = toggle(() -> view().getBoolean("mergeTypes"), MERGE_TYPES);
        // #tr gtnr.power.gui.clear
        // # Clear
        // # zh_CN 清除筛选
        clear = key(() -> tr("gtnr.power.gui.clear"), this::clear, this::filtered);
        check = flat(() -> request(STEP, "nextFault"), this::drawCheck);
        footer.childPadding(3)
            .collapseDisabledChild()
            .child(
                flat(() -> {}, this::drawCount).expanded()
                    .height(17))
            .child(clear)
            .child(step(true))
            .child(check)
            .child(step(false))
            .child(merge);
        main.childPadding(GAP)
            .child(toolbar)
            .child(stats)
            .child(queries)
            .child(chips)
            .child(body)
            .child(footer);
        child(main);
        sourceBar = mainBar();
        buildSources();
        child(sourcePage);
        resizeLayout(640, 360);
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
                if (button == 1 && goBack()) return true;
                return super.onMousePressed(button);
            }
        }.useTheme(settings.theme().themeId);
    }

    private boolean goBack() {
        if (sorting.isOpen()) {
            sorting.closeMenu(false);
            return true;
        }
        if (dimension.isOpen()) {
            dimension.closeMenu(false);
            return true;
        }
        for (var panel : List.of(unlinkPanel, settingsPanel, reportPanel)) {
            if (panel.isPanelOpen()) {
                panel.closePanel();
                return true;
            }
        }
        if (sources()) {
            request(DEVICES, "");
            return true;
        }
        if (narrow && showDetails) {
            showDetails = false;
            layout();
            return true;
        }
        return false;
    }

    @Override
    public boolean isDraggable() {
        return false;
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
        if (requestedRows != visibleRows) {
            reportPanel.deleteCachedPanel();
            requestedRows = visibleRows;
            request(RESIZE, Integer.toString(visibleRows));
        }
        if (lastView == view()) return;
        boolean relayout = lastView == null || lastView.getTagList("inputs", 10)
            .tagCount() != inputCount()
            || lastView.getBoolean("sources") != sources()
            || lastView.getBoolean("detail") != hasSelection();
        lastView = view();
        if (!sources()) {
            String id = controller().getString("id");
            String q = view().getString("filter");
            if (!q.equals(lastQuery) && q.isEmpty() && !search.isFocused()) {
                searchText = "";
                search.setText("");
            }
            if (!selectedId.equals(id) || !q.equals(lastQuery) || !hasTarget()) chooseInput();
            selectedId = id;
            lastQuery = q;
            if (opening && hasSelection()) {
                opening = false;
                showDetails = narrow;
                relayout = true;
            }
            if (!hasSelection()) showDetails = false;
            List<String> options = new ArrayList<>();
            options.add("");
            NBTTagList dims = view().getTagList("dimensions", 10);
            for (int i = 0; i < dims.tagCount(); i++) options.add(
                Integer.toString(
                    dims.getCompoundTagAt(i)
                        .getInteger("dimension")));
            dimension.choices(options);
        }
        if (relayout) layout();
        if (awaitReport && view().getInteger("ack") != ack) {
            reportPanel.deleteCachedPanel();
            if (log().getInteger("serial") == lastSerial) {
                awaitReport = false;
                // #tr gtnr.power.gui.stale
                // # The selection changed. Check your devices and retry.
                // # zh_CN 设备状态已变化，请核对后重试。
                Minecraft.getMinecraft().thePlayer.addChatMessage(new ChatComponentTranslation("gtnr.power.gui.stale"));
                return;
            }
            awaitReport = false;
            if (log().getBoolean("batch") && !sources() && !settingsPanel.isPanelOpen() && !unlinkPanel.isPanelOpen())
                reportPanel.openPanel();
        }
    }

    @Override
    public boolean onKeyPressed(char character, int key) {
        if (key == Keyboard.KEY_ESCAPE && goBack()) return true;
        if (!sources() && !search.isFocused() && !dimension.isOpen() && !sorting.isOpen()) {
            if (key == Keyboard.KEY_UP || key == Keyboard.KEY_DOWN) {
                request(STEP, (key == Keyboard.KEY_UP ? "prev" : "next") + (GuiScreen.isShiftKeyDown() ? "Fault" : ""));
                return true;
            }
            if (key == Keyboard.KEY_LEFT || key == Keyboard.KEY_RIGHT) {
                pickInput(inputIndex() + (key == Keyboard.KEY_LEFT ? -1 : 1));
                return true;
            }
        }
        return super.onKeyPressed(character, key);
    }

    @Override
    public boolean onMouseScroll(UpOrDown direction, int amount) {
        if (super.onMouseScroll(direction, amount)) return true;
        if (!sources() && inspect.isEnabled() && inputs.isBelowMouse()) {
            hatchBar.scroll(direction);
            return true;
        }
        if (sources() ? sourceList.isBelowMouse() : list.isEnabled() && list.isBelowMouse()) {
            request(SCROLL_BY, direction.isUp() ? "-1" : "1");
            return true;
        }
        return false;
    }

    private void changed() {
        if (variant != settings.variant()) {
            variant = settings.variant();
            dimension.deleteMenu();
            sorting.deleteMenu();
            unlinkPanel.deleteCachedPanel();
            reportPanel.deleteCachedPanel();
            getScreen().useTheme(settings.theme().themeId);
            themeOverride(settings.theme().themeId);
        }
        layout();
    }

    private void resizeLayout(int width, int height) {
        if (screenWidth != width || screenHeight != height) {
            if (reportPanel.isPanelOpen()) reportPanel.closePanel();
            reportPanel.deleteCachedPanel();
        }
        screenWidth = width;
        screenHeight = height;
        layout();
    }

    static boolean narrow(int width, int height) {
        return width < 420 || height < 258;
    }

    private void layout() {
        xSize = Math.max(308, Math.min(626, screenWidth - 12));
        ySize = Math.max(226, Math.min(418, screenHeight - 10));
        int w = xSize - 16;
        narrow = narrow(xSize, ySize);
        if (!narrow || !hasSelection()) showDetails = false;
        boolean details = narrow && showDetails;
        boolean dense = ySize < 280;
        size(xSize, ySize);
        main.pos(8, 5)
            .size(w, ySize - 12)
            .collapseDisabledChild();
        main.setEnabled(!sources());
        sourcePage.pos(8, 6)
            .size(w, ySize - 14);
        sourcePage.setEnabled(sources());
        toolbar.width(w)
            .height(20);
        title.expanded()
            .height(20);
        startAll.size(narrow ? 51 : w >= 480 ? 92 : 73, 20);
        history.size(narrow ? 32 : 50, 18);
        requests.size(narrow ? 44 : 67, 18);
        automatic.size(
            narrow ? 26
                : Math.min(
                    w < 455 ? 75 : 98,
                    Math.max(
                        AE2Theme.switchWidth(tr(WirelessPowerCard.autoOnKey())),
                        AE2Theme.switchWidth(tr(WirelessPowerCard.autoOffKey())))),
            16);
        gear.size(20, 20);
        boolean metrics = !details && (!dense || narrow);
        stats.setEnabled(metrics);
        stats.size(w, 32);
        sourceLink.size(w * 3 / 10, 32);
        watts.setEnabled(!narrow);
        watts.size(w / 4, 32);
        online.size(narrow ? w / 3 : w / 4, 32);
        faults.expanded()
            .height(32);
        queries.setEnabled(!details);
        queries.size(w, 17);
        search.expanded()
            .height(17);
        sorting.size(narrow ? 65 : 88, 17);
        dimension.size(narrow ? 78 : 106, 17);
        chips.setEnabled(!details);
        chips.size(w, 14);
        int available = w - 18;
        int used = 0;
        for (int i = 0; i < filters.length; i++) {
            if (filters[i] == null) continue;
            int end = available * (i == 7 ? 7 : i + 1) / 7;
            filters[i].size(end - used, 14);
            used = end;
        }
        int h = ySize - 12 - 20 - 17 - 8 - (metrics ? 36 : 0) - (details ? 0 : 39);
        body.size(w, h)
            .reverseLayout(settings.left());
        int side = narrow ? w : Math.max(162, Math.min(w - 205, (w - SPLITTER) * settings.ratio() / 100));
        int left = narrow ? w : w - SPLITTER - side;
        rowHeight = Math.min(settings.rowHeight(), (h - HEAD - 6) / MIN_ROWS);
        visibleRows = Math.max(MIN_ROWS, Math.min(MAX_ROWS, (h - HEAD - 6) / rowHeight));
        list.size(left, h)
            .setEnabled(!details);
        header.size(left, HEAD);
        listBody.size(left, h - HEAD);
        scrollbar.height(h - HEAD);
        rows.expanded()
            .height(h - HEAD);
        for (int i = 0; i < MAX_ROWS; i++) {
            deviceRows[i].widthRel(1f)
                .height(rowHeight);
            deviceRows[i].setEnabled(i < visibleRows);
        }
        rows.collapseDisabledChild();
        divider.size(SPLITTER, h)
            .setEnabled(!narrow);
        inspect.size(side, h)
            .setEnabled(hasSelection() && (!narrow || details));
        empty.size(side, h)
            .setEnabled(!narrow && !hasSelection());
        back.setEnabled(details);
        description.size(side, 24);
        hostActions.size(side, 18);
        source.size(side, 12);
        inputHeader.size(side, 12);
        int room = h - 123;
        int rh = room >= 48 ? Math.min(21, (room - 6) / Math.min(3, Math.max(2, inputCount()))) : 15;
        inputRows = Math.max(1, Math.min(MAX_INPUT_ROWS, (room - 6) / rh));
        inputs.size(side, Math.max(21, room));
        hatches.collapseDisabledChild();
        for (int i = 0; i < MAX_INPUT_ROWS; i++) {
            hatchRows[i].widthRel(1f)
                .height(rh);
            hatchRows[i].setEnabled(i < inputRows);
        }
        revealInput();
        selected.size(side, 11);
        reason.size(side, 11);
        ops.size(side, 19);
        footer.size(w, 17);
        footer.paddingLeft(Math.max(0, 42 - (screenWidth - xSize) / 2));
        clear.size(narrow ? 43 : 57, 16);
        check.size(narrow ? 52 : 80, 17);
        merge.size(Math.min(96, AE2Theme.switchWidth(tr("gtnr.wireless.gui.merge_types"))), 16);
        int netHeight = ySize - 14 - 2 * 21 - 8;
        sourceList.size(w, netHeight);
        sourceBar.height(netHeight);
        sourceLines.expanded()
            .height(netHeight);
        for (int i = 0; i < MAX_ROWS; i++) {
            networks[i].widthRel(1f)
                .height(Math.min(32, (netHeight - 6) / visibleRows));
            networks[i].setEnabled(i < visibleRows);
        }
        if (isValid()) scheduleResize();
    }

    private final class Divider extends ThemedButton<Divider> {

        private boolean dragging;

        private Divider() {
            background(IDrawable.EMPTY).hoverBackground(IDrawable.EMPTY)
                .overlay((context, x, y, w, h, theme) -> {
                    int mid = x + w / 2, cy = y + h / 2;
                    drawRect(mid, y, mid + 1, y + h, line());
                    if (variant != null) variant.inset.draw(mid - 3, cy - 8, 7, 16);
                    drawRect(mid - 1, cy - 5, mid + 2, cy + 5, isHovering() || dragging ? good() : muted());
                })
                .onMousePressed(mouse -> dragging = mouse == 0);
            // #tr gtnr.power.gui.split
            // # Drag to adjust the panel widths
            // # zh_CN 拖动调整分栏比例
            tooltipBuilder(t -> t.addLine(tr("gtnr.power.gui.split")));
        }

        @Override
        public void onMouseDrag(int button, long time) {
            if (!dragging) return;
            int x = getContext().getAbsMouseX() - WirelessPowerCardPanel.this.getArea().x;
            int fromEdge = settings.left() ? x : xSize - x;
            settings.setRatio(Math.max(36, Math.min(52, Math.round((fromEdge - 12) * 100f / (xSize - 24)))));
        }

        @Override
        public boolean onMouseRelease(int button) {
            if (dragging) {
                dragging = false;
                settings.save();
                return true;
            }
            return super.onMouseRelease(button);
        }
    }

    private void open(int index) {
        if (!hasRow(index)) return;
        var entry = row(index);
        if (entry.getInteger("typeCount") > 1) request(EXPAND_TYPE, entry.getString("id"));
        else if (narrow && entry.getString("id")
            .equals(controller().getString("id"))) {
                showDetails = true;
                layout();
            } else {
                opening = narrow;
                request(OPEN, entry.getString("id"));
            }
    }

    private void request(int action, String key) {
        if (session.isValid()) session.request(action, key);
    }

    private NBTTagCompound view() {
        return session.display();
    }

    private NBTTagCompound controller() {
        return view().getCompoundTag("controller");
    }

    private boolean hasSelection() {
        return view().getBoolean("detail");
    }

    private NBTTagCompound log() {
        return view().getCompoundTag("restartLog");
    }

    private NBTTagCompound input(int i) {
        return view().getTagList("inputs", 10)
            .getCompoundTagAt(i);
    }

    private IWidget inputPage(boolean previous) {
        return key(
            () -> previous ? "<" : ">",
            () -> request(INPUT_PAGE, previous ? "prev" : "next"),
            () -> previous ? view().getInteger("inputPage") > 0
                : view().getInteger("inputPage") + 1 < view().getInteger("inputPages")).size(16, 12)
                    .setEnabledIf(b -> view().getInteger("inputPages") > 1);
    }

    private int inputCount() {
        return view().getTagList("inputs", 10)
            .tagCount();
    }

    private int inputIndex() {
        for (int i = 0; i < inputCount(); i++) if (input(i).getString("id")
            .equals(inputId)) return i;
        return -1;
    }

    private NBTTagCompound target() {
        if (!controller().getBoolean("group")) return controller();
        int i = inputIndex();
        return i < 0 ? new NBTTagCompound() : input(i);
    }

    private boolean hasTarget() {
        return hasSelection() && !target().getString("id")
            .isEmpty();
    }

    private boolean loaded() {
        return hasTarget() && target().getBoolean("loaded");
    }

    private void act(int action) {
        if (hasTarget()) request(action, target().getString("id"));
    }

    private void chooseInput() {
        inputOffset = 0;
        inputId = view().getString("matchedInput");
        if (inputIndex() < 0) {
            int best = 0;
            if (settings.follow()) for (int i = 0; i < inputCount(); i++) {
                if (input(i).getInteger("state") != 1) {
                    best = i;
                    if (!input(i).getBoolean("paused")) break;
                }
            }
            inputId = input(best).getString("id");
        }
        revealInput();
    }

    private void pickInput(int i) {
        if (i >= 0 && i < inputCount()) {
            inputId = input(i).getString("id");
            revealInput();
        }
    }

    private int maxInputs() {
        return Math.max(0, inputCount() - inputRows);
    }

    private void scrollHatches(int offset) {
        inputOffset = Math.max(0, Math.min(offset, maxInputs()));
    }

    private void revealInput() {
        int index = inputIndex();
        scrollHatches(Math.min(index, Math.max(inputOffset, index - inputRows + 1)));
    }

    private boolean filtered() {
        return activeState() != PowerState.ALL || view().hasKey("dimension") || !searchText.isEmpty();
    }

    private void clear() {
        searchText = "";
        search.setText("");
        request(CLEAR_FILTER, "");
    }

    private void state(PowerState state) {
        request(STATE, (state == activeState() ? PowerState.ALL : state).name());
    }

    private void showSources() {
        request(SOURCES, "");
    }

    private boolean busy() {
        return awaitReport || log().getBoolean("pending");
    }

    private boolean canStartAll() {
        return !busy() && view().getInteger("startable") > 0
            && searchText.trim()
                .equals(view().getString("filter"));
    }

    private boolean canStart() {
        return !busy() && hasSelection()
            && "loss".equals(controller().getString("host"))
            && controller().getString("block")
                .isEmpty();
    }

    private void begin(boolean batch) {
        if (!(batch ? canStartAll() : canStart())) return;
        ack = view().getInteger("ack");
        lastSerial = log().getInteger("serial");
        awaitReport = true;
        request(batch ? START_ALL : START_ONE, batch ? view().getString("scope") : controller().getString("id"));
    }

    private void buildSources() {
        sourcePage.childPadding(4);
        sourcePage.child(
            Flow.row()
                .height(21)
                .childPadding(4)
                .child(key(() -> tr("gtnr.power.gui.back"), () -> request(DEVICES, ""), () -> true).size(46, 19))
                // #tr gtnr.power.gui.sources_title
                // # Wireless Power Card · Sources
                // # zh_CN 无线电网卡 · 电网源
                .child(
                    flat(() -> {}, (x, y, w, h, lit) -> text(tr("gtnr.power.gui.sources_title"), x, y + 6, w, ink()))
                        .expanded()
                        .height(21))
                .child(refresh()));
        sourceLines.collapseDisabledChild()
            .padding(1, 3)
            .background(this::well);
        for (int i = 0; i < MAX_ROWS; i++) {
            int index = i;
            Flow line = Flow.row()
                .childPadding(2)
                .collapseDisabledChild();
            var info = flat(
                () -> { if (canSelectSource(index)) request(SELECT, row(index).getString("id")); },
                (x, y, w, h, lit) -> drawNetwork(index, x, y, w, h, lit));
            info.tooltipBuilder(t -> {
                var r = row(index);
                t.addLine(r.getString("name"));
                t.addLine(sourceRowDescription(r, false));
                if (sourceRow(index, "source")) t.addLine(sourceActionLabel(r));
            })
                .tooltipAutoUpdate(true);
            line.child(
                info.expanded()
                    .heightRel(1f))
                .child(
                    key(
                        () -> sourceActionLabel(row(index)),
                        () -> request(SELECT, row(index).getString("id")),
                        () -> canSelectSource(index)).size(80, 18)
                            .setEnabledIf(b -> sourceRow(index, "source")))
                // #tr gtnr.power.gui.source.approve
                // # Approve
                // # zh_CN 同意
                .child(networkAction(index, APPROVE_REQUEST, "request", tr("gtnr.power.gui.source.approve")))
                // #tr gtnr.power.gui.source.decline
                // # Deny
                // # zh_CN 拒绝
                .child(networkAction(index, DECLINE_REQUEST, "request", tr("gtnr.power.gui.source.decline")))
                // #tr gtnr.power.gui.source.revoke
                // # Revoke
                // # zh_CN 撤销授权
                .child(networkAction(index, REVOKE_ACCESS, "grant", tr("gtnr.power.gui.source.revoke")));
            networks[i] = line;
            sourceLines.child(line);
        }
        sourcePage.child(
            sourceList.childPadding(4)
                .child(sourceLines)
                .child(sourceBar))
            .child(flat(() -> {}, (x, y, w, h, lit) -> text(requestsLabel(view().getInteger("requestCount")) + "   " +
            // #tr gtnr.power.gui.sources_auto_hint
            // # Choose an approved grid for new links.
            // # zh_CN 选择已授权电网供新设备接入。
                tr("gtnr.power.gui.sources_auto_hint"), x, y + 5, w, muted())).widthRel(1f)
                    .height(21));
    }

    private IWidget networkAction(int index, int action, String type, String label) {
        return key(() -> label, () -> request(action, row(index).getString("id")), () -> sourceRow(index, type))
            .size(58, 18)
            .setEnabledIf(b -> sourceRow(index, type));
    }

    private ModularPanel confirmUnlink() {
        var panel = new ModularPanel(NAME + "_unlink") {

            @Override
            public boolean disablePanelsBelow() {
                return true;
            }
        };
        panel.size(260, 86)
            .themeOverride(settings.theme().themeId);
        panel.child(
            Flow.column()
                .pos(9, 8)
                .size(242, 70)
                .childPadding(4)
                .child(flat(() -> {}, (x, y, w, h, lit) -> {
                    // #tr gtnr.power.gui.confirm
                    // # Unlink this input?
                    // # zh_CN 确认解绑该目标？
                    text(tr("gtnr.power.gui.confirm") + "  " + deviceName(unlinkTarget), x, y + 3, w, ink());
                    text(position(unlinkTarget, true), x, y + 20, w, muted());
                }).size(242, 40))
                .child(
                    Flow.row()
                        .height(20)
                        .childPadding(6)
                        // #tr gtnr.power.gui.cancel
                        // # Cancel
                        // # zh_CN 取消
                        .child(
                            key(() -> tr("gtnr.power.gui.cancel"), unlinkPanel::closePanel, () -> true).size(118, 20))
                        .child(key(() -> tr("gtnr.power.gui.remove"), () -> {
                            request(REMOVE, unlinkTarget.getString("id"));
                            unlinkPanel.closePanel();
                        },
                            () -> hasTarget() && target().getString("id")
                                .equals(unlinkTarget.getString("id"))).size(118, 20))));
        return panel;
    }

    private final class Report extends ModularPanel {

        private final RowScrollbar bar;

        private Report() {
            super(NAME + "_report");
            int w = Math.min(384, xSize - 16), n = Math.max(1, Math.min(visibleRows, log().getInteger("total"))),
                rh = Math.min(26, (ySize - 76) / n);
            size(w, n * rh + 70).themeOverride(settings.theme().themeId);
            bar = new RowScrollbar(
                () -> log().getInteger("scroll"),
                () -> log().getInteger("maxScroll"),
                i -> request(REPORT_SCROLL, Integer.toString(i)));
            Flow entries = Flow.column()
                .expanded()
                .heightRel(1f)
                .padding(1, 3)
                .background(WirelessPowerCardPanel.this::well);
            for (int i = 0; i < n; i++) {
                int index = i;
                entries.child(flat(() -> {
                    var entry = result(index);
                    if (entry.hasNoTags()) return;
                    reportPanel.closePanel();
                    searchText = "";
                    search.setText("");
                    opening = narrow;
                    request(LOCATE, entry.getString("id"));
                }, (x, y, width, height, lit) -> drawResult(result(index), x, y, width, height, lit)).widthRel(1f)
                    .height(rh));
            }
            child(
                Flow.column()
                    .pos(8, 7)
                    .size(w - 16, n * rh + 54)
                    .childPadding(4)
                    .child(flat(() -> {}, (x, y, a, b, lit) -> {
                        // #tr gtnr.power.gui.results
                        // # Start results
                        // # zh_CN 启动结果
                        // #tr gtnr.power.gui.multi
                        // # Batch
                        // # zh_CN 批量
                        // #tr gtnr.power.gui.single
                        // # Single
                        // # zh_CN 单台
                        text(
                            tr("gtnr.power.gui.results") + "  ·  "
                                + (log().getBoolean("batch") ? tr("gtnr.power.gui.multi")
                                    : tr("gtnr.power.gui.single")),
                            x,
                            y,
                            a,
                            ink());
                        text(resultSummary(), x, y + 13, a, ink());
                    }).widthRel(1f)
                        .height(22))
                    .child(
                        Flow.row()
                            .height(n * rh + 6)
                            .childPadding(3)
                            .child(entries)
                            .child(bar.heightRel(1f)))
                    .child(
                        Flow.row()
                            .height(18)
                            .child(
                                flat(
                                    () -> {},
                                    (x, y, a, b, lit) -> text(
                                        // #tr gtnr.power.gui.locate
                                        // # Select a result to locate its controller.
                                        // # zh_CN 点击结果定位到对应主机。
                                        tr("gtnr.power.gui.locate"),
                                        x,
                                        y + 4,
                                        a,
                                        muted())).expanded()
                                            .height(18))
                            .child(
                                key(() -> tr("gtnr.power.gui.back"), reportPanel::closePanel, () -> true)
                                    .size(60, 18))));
        }

        private NBTTagCompound result(int i) {
            return log().getTagList("rows", 10)
                .getCompoundTagAt(i);
        }

        @Override
        public boolean disablePanelsBelow() {
            return true;
        }

        @Override
        public boolean onMouseScroll(UpOrDown direction, int amount) {
            bar.scroll(direction);
            return true;
        }
    }

    private String resultSummary() {
        if (log().getBoolean("pending")) return blockText("starting");
        return hostText("run") + " "
            + log().getInteger("running")
            + "    ·    "
            + hostText("idle")
            + " "
            + log().getInteger("idle")
            + "    ·    "
            + skipped()
            + " "
            + log().getInteger("skipped");
    }

    // #tr gtnr.power.gui.skipped
    // # Skipped
    // # zh_CN 跳过
    private String skipped() {
        return tr("gtnr.power.gui.skipped");
    }

    private int ink() {
        return variant == null ? ColorUtils.guiTextColorGray.getColor() : variant.colors.text();
    }

    private int muted() {
        return variant == null ? ink() : variant.colors.secondary();
    }

    private int line() {
        return variant == null ? 0xff666666 : variant.colors.line() | 0xff000000;
    }

    private int good() {
        return settings.color(1, false);
    }

    private int textColor(boolean on) {
        return on && variant != null ? variant.highlightText : ink();
    }

    private int secondary(boolean on) {
        return on ? textColor(true) : muted();
    }

    private void well(com.cleanroommc.modularui.screen.viewport.GuiContext context, int x, int y, int w, int h,
        com.cleanroommc.modularui.theme.WidgetTheme theme) {
        if (variant != null) variant.inset.draw(x, y, w, h);
        else drawRect(x, y, x + w, y + h, 0x28000000);
    }

    private void stripe(int x, int y, int w, int h, boolean on) {
        if (on) {
            drawRect(x, y, x + w, y + h - 1, variant == null ? 0x60ffffff : variant.highlight);
            drawRect(x, y + h - 2, x + w, y + h - 1, variant == null ? 0x40000000 : variant.highlightShadow);
        }
        drawRect(x, y + h - 1, x + w, y + h, line());
    }

    private void right(String value, int end, int y, int w, int color) {
        text(value, Math.max(end - w, end - font.getStringWidth(value)), y, w, color);
    }

    private void item(ItemStack stack, int x, int y, int s) {
        if (stack != null) GuiDraw.drawItem(stack, x, y, s, s, getContext().getCurrentDrawingZ());
        Platform.setupDrawFont();
    }

    private void drawTitle(int x, int y, int w, int h, boolean lit) {
        if (w >= 16) item(card, x, y + 2, 16);
        String title = tr("item.gtneverreset.wireless_power_card.name");
        if (w >= 50) text(title, x + 20, y + 6, w - 21, ink());
    }

    private void face(String id, String name, int x, int y) {
        if (id.isEmpty()) return;
        portraits.computeIfAbsent(id, key -> new Portrait(key, name))
            .draw(x, y, 16, 16);
        Platform.setupDrawFont();
    }

    private String balance(NBTTagCompound data, boolean full) {
        String value = data.getString("balance");
        return value.isEmpty() ? stateLabel(PowerState.UNAUTHORIZED) : (full ? value : compact(value)) + " EU";
    }

    private void drawSource(int x, int y, int w, int h, boolean lit) {
        var data = view();
        if (lit) stripe(x, y, w, h, true);
        face(data.getString("selected"), data.getString("sourceName"), x + 3, y + 7);
        String name = data.getString("sourceName");
        if (!narrow) name = sourceTitle() + "  " + name;
        text(name, x + 23, y + 4, w - 32, textColor(lit));
        text(
            balance(data, false),
            x + 23,
            y + 18,
            w - 25,
            settings.color(data.getBoolean("sourceAuthorized") ? 1 : 5, lit));
        AE2Theme.drawCaret(x + w - 8, y + 12, false, textColor(lit));
    }

    // #tr gtnr.power.gui.source_title
    // # Power source
    // # zh_CN 供电源
    private String sourceTitle() {
        return tr("gtnr.power.gui.source_title");
    }

    private void stat(int x, int y, int w, int h, boolean lit, int i) {
        if (lit) stripe(x, y, w, h, true);
        drawRect(x, y + 1, x + 1, y + h - 1, line());
        if (i < 0) {
            // #tr gtnr.power.gui.average
            // # Input · last 1s
            // # zh_CN 无线供电 · 近 1 秒
            text(tr("gtnr.power.gui.average"), x + 7, y + 4, w - 11, textColor(lit));
            text(rate(view().getDouble("totalTransfer")) + " EU/t", x + 7, y + 18, w - 10, secondary(lit));
            return;
        }
        int[] counts = view().getIntArray("overall");
        int count = i < counts.length ? counts[i] : 0, total = view().getInteger("deviceCount");
        String value = i == 1 ? count + "/" + total : "" + count;
        int color = settings.color(i == 1 ? 1 : 2, lit);
        int size = font.getStringWidth(value);
        text(stateLabel(STATES[i]), x + 6, y + 4, w - size - 14, textColor(lit));
        right(value, x + w - 5, y + 4, w - 8, color);
        drawRect(x + 7, y + 20, x + w - 5, y + 24, line());
        if (total > 0 && count > 0)
            drawRect(x + 7, y + 20, x + 7 + (w - 12) * count / total, y + 24, color | 0xff000000);
    }

    private void drawHeader(int x, int y, int w, int h, boolean lit) {
        int end = x + w - scrollbar.getArea().width - GAP - 1;
        int host = end - hostWidth(), status = host - stateWidth();
        // #tr gtnr.power.gui.device
        // # Device
        // # zh_CN 设备
        // #tr gtnr.power.gui.coords
        // # / XYZ
        // # zh_CN / 坐标
        text(
            tr("gtnr.power.gui.device") + (settings.coords() ? tr("gtnr.power.gui.coords") : ""),
            x + 3,
            y + 2,
            status - x - 5 - (settings.input() ? 43 : 0),
            muted());
        if (settings.input()) right("EU/t", status - 4, y + 2, 40, muted());
        // #tr gtnr.power.gui.power
        // # Power
        // # zh_CN 供电
        text(tr("gtnr.power.gui.power"), status, y + 2, stateWidth() - 2, muted());
        text(hostTitle(), host, y + 2, hostWidth() - 2, muted());
    }

    private int hostWidth() {
        return list.getArea().width < 259 ? 40 : 49;
    }

    private int stateWidth() {
        return list.getArea().width < 259 ? 34 : 47;
    }

    private void drawRow(NBTTagCompound r, int x, int y, int w, int h, boolean lit, boolean hatch, int index) {
        if (r.hasNoTags()) {
            // #tr gtnr.power.gui.empty
            // # No matching devices
            // # zh_CN 暂无匹配设备
            if (!hatch && index == 0 && view().getInteger("total") == 0)
                text(tr("gtnr.power.gui.empty"), x + 6, y + 7, w - 10, muted());
            // #tr gtnr.power.gui.single_input
            // # Direct machine input
            // # zh_CN 单方块直接供电
            if (hatch && index == 0 && !controller().getBoolean("group"))
                text(tr("gtnr.power.gui.single_input"), x + 5, y + 4, w - 8, muted());
            return;
        }
        boolean folder = r.getInteger("typeCount") > 1;
        boolean on = lit || r.getString("id")
            .equals(hatch ? inputId : selectedId);
        stripe(x, y, w, h, on);
        int mid = y + h / 2, ix = x + 4 + (r.getBoolean("indented") || folder ? 9 : 0);
        if (folder) WirelessCardPanel.drawArrow(variant, r.getBoolean("expanded"), x, mid - 8);
        int s = h >= 18 ? 16 : 12;
        item(icon(r), ix, mid - s / 2, s);
        int nx = ix + 19, fg = textColor(on), sub = secondary(on);
        if (folder) {
            text(deviceName(r) + " ×" + r.getInteger("typeCount"), nx, mid - 4, w - 40, fg);
            return;
        }
        int k = r.getInteger("state");
        int stateColor = settings.color(k, on);
        String name = deviceName(r), eu = rate(r.getDouble("transfer"));
        if (hatch) {
            text("#" + (view().getInteger("firstInput") + index + 1) + " " + name, nx, mid - 4, w - 110, fg);
            right(eu, x + w - 42, mid - 4, 45, sub);
            right(shortState(k), x + w - 3, mid - 4, 38, stateColor);
            return;
        }
        int host = x + w - hostWidth(), status = host - stateWidth(),
            space = status - nx - 4 - (settings.input() ? 42 : 0);
        int n = r.getInteger("members");
        boolean partial = k == 1 && r.getInteger("connected") < n && r.getBoolean("group");
        String suffix = r.getBoolean("group") ? " [" + (partial ? r.getInteger("connected") + "/" : "") + n + "]" : "";
        String info = settings.source() ? r.getString("sourceName") + "  " : "";
        if (settings.coords()) {
            String xyz = position(r, false);
            if (font.getStringWidth(info + xyz) > space) info = "";
            info += font.getStringWidth(info + position(r, true)) <= space ? position(r, true) : xyz;
        }
        int sy = info.isEmpty() ? mid - 4 : mid - 9;
        int reserve = font.getStringWidth(suffix);
        text(font.trimStringToWidth(name, Math.max(0, space - reserve)) + suffix, nx, sy, space, fg);
        if (!info.isEmpty()) text(info, nx, mid + 1, space, sub);
        if (settings.input()) right(eu, status - 4, mid - 4, 42, fg);
        // #tr gtnr.power.gui.partial
        // # Partial
        // # zh_CN 部分停供
        int color = partial ? settings.color(2, on) : stateColor;
        String label = partial ? tr("gtnr.power.gui.partial") : shortState(k);
        int dx = 0;
        if (font.getStringWidth(label) + 16 <= stateWidth()) {
            Icon symbol = partial ? Icon.EXCLAMATION : k == 1 ? Icon.CHECKMARK : k == 4 ? Icon.PAUSE : Icon.EXCLAMATION;
            AE2Theme.drawTintedIcon(symbol, status - 2, mid - 8, color);
            dx = 14;
        }
        text(label, status + dx, mid - 4, stateWidth() - dx - 2, color);
        text(hostText(r.getString("host")), host, mid - 4, hostWidth() - 1, hostColor(r, on));
    }

    private void drawIdentity(int x, int y, int w, int h, boolean lit) {
        var r = controller();
        item(icon(r), x + 1, y + 2, 20);
        text(deviceName(r), x + 24, y + 1, w - 26, ink());
        text(position(r, true), x + 24, y + 13, w - 26, muted());
    }

    private void drawHost(int x, int y, int w, int h, boolean lit) {
        var r = controller();
        // #tr gtnr.power.gui.waiting
        // # Ready
        // # zh_CN 待启动
        String label = canStart() ? tr("gtnr.power.gui.waiting") : hostText(r.getString("host"));
        text(hostTitle() + "  " + label, x + 1, y + 5, w - 2, hostColor(r, false));
    }

    private int hostColor(NBTTagCompound r, boolean selected) {
        return switch (r.getString("host")) {
            case "run" -> settings.color(1, selected);
            case "loss", "starting" -> settings.color(2, selected);
            case "service" -> settings.color(3, selected);
            default -> secondary(selected);
        };
    }

    private void drawInputSource(int x, int y, int w, int h, boolean lit) {
        var r = target();
        if (lit) stripe(x, y, w, h, true);
        drawRect(x, y - 1, x + w, y, line());
        String amount = balance(r, false);
        text(
            sourceTitle() + "  " + r.getString("sourceName"),
            x + 2,
            y + 2,
            w - font.getStringWidth(amount) - 12,
            textColor(lit));
        right(amount, x + w - 10, y + 2, w / 2, settings.color(r.getInteger("state"), lit));
        AE2Theme.drawCaret(x + w - 7, y + 4, false, textColor(lit));
    }

    private void drawSummary(int x, int y, int w, int h, boolean lit) {
        var r = controller();
        // #tr gtnr.power.gui.hatches
        // # Inputs %s/%s loaded
        // # zh_CN 能源仓 %s/%s 已加载
        String name = r.getBoolean("group")
            ? tr("gtnr.power.gui.hatches", r.getInteger("online"), r.getInteger("members"))
            :
            // #tr gtnr.power.gui.recipe_usage
            // # Recipe: %s EU/t
            // # zh_CN 配方耗电：%s EU/t
            tr("gtnr.power.gui.recipe_usage", rate(r.getLong("recipeEUt")));
        if (view().getInteger("inputPages") > 1)
            name = (view().getInteger("inputPage") + 1) + " / " + view().getInteger("inputPages") + "  ·  " + name;
        String eu = rate(r.getDouble("transfer")) + " EU/t";
        text(name, x + 2, y + 2, w - font.getStringWidth(eu) - 10, muted());
        right(eu, x + w - 2, y + 2, w / 2, ink());
    }

    private void drawTarget(int x, int y, int w, int h, boolean lit) {
        // #tr gtnr.power.gui.target
        // # Hatch #
        // # zh_CN 目标仓 #
        // #tr gtnr.power.gui.target_machine
        // # Target
        // # zh_CN 操作目标
        String name = controller().getBoolean("group")
            ? tr("gtnr.power.gui.target") + (view().getInteger("firstInput") + inputIndex() + 1)
            : tr("gtnr.power.gui.target_machine");
        text(name, x + 1, y + 1, w / 2, ink());
        right(position(target(), false), x + w - 1, y + 1, w - font.getStringWidth(name) - 5, muted());
    }

    private String reason() {
        int code = target().getInteger("state");
        if (code != 1) return stateLabel(STATES[code]);
        String block = controller().getString("block");
        if (controller().getBoolean("group") && !"run".equals(controller().getString("host"))) return blockText(block);
        return stateLabel(PowerState.CONNECTED) + "  ·  " + rate(target().getDouble("transfer")) + " EU/t";
    }

    private void drawReason(int x, int y, int w, int h, boolean lit) {
        int k = target().getInteger("state");
        text(
            reason(),
            x + 1,
            y + 1,
            w - 2,
            k == 1 && !canStart() ? hostColor(controller(), false) : settings.color(k, false));
    }

    private void drawEmpty(int x, int y, int w, int h, boolean lit) {
        // #tr gtnr.power.gui.choose
        // # Select a device to inspect
        // # zh_CN 选择设备查看详情
        text(tr("gtnr.power.gui.choose"), x + 9, y + h / 2 - 5, w - 16, muted());
    }

    private void drawCheck(int x, int y, int w, int h, boolean lit) {
        // #tr gtnr.power.gui.check
        // # Issues
        // # zh_CN 待检设备
        String label = tr("gtnr.power.gui.check") + " " + view().getInteger("issues");
        text(label, x + Math.max(0, (w - font.getStringWidth(label)) / 2), y + 4, w, ink());
    }

    private void drawCount(int x, int y, int w, int h, boolean lit) {
        String count = "" + view().getInteger("matched");
        if (filtered()) count += " / " + view().getInteger("deviceCount");
        // #tr gtnr.power.gui.devices
        // # Devices: %s
        // # zh_CN 已接入设备：%s
        text(w < 78 ? count : tr("gtnr.power.gui.devices", count), x, y + 4, w, ink());
    }

    private void drawNetwork(int index, int x, int y, int w, int h, boolean lit) {
        if (!hasRow(index)) return;
        var r = row(index);
        boolean on = lit || selectedSource(r);
        stripe(x, y, w, h, on);
        face(r.getString("id"), r.getString("name"), x + 3, y + (h - 16) / 2);
        text(r.getString("name"), x + 24, y + h / 2 - 10, w - 26, textColor(on));
        text(sourceRowDescription(r, true), x + 24, y + h / 2 + 1, w - 26, secondary(on));
    }

    private void drawResult(NBTTagCompound r, int x, int y, int w, int h, boolean lit) {
        if (r.hasNoTags()) return;
        stripe(x, y, w, h, lit);
        item(icon(r), x + 3, y + h / 2 - 8, 16);
        String code = r.getString("code");
        int mid = x + w / 2;
        text(deviceName(r), x + 23, y + 2, w / 2 - 25, textColor(lit));
        text(position(r, false), x + 23, y + 13, w / 2 - 25, secondary(lit));
        String label = switch (code) {
            case "starting", "idle" -> hostText(code);
            case "restarted" -> hostText("run");
            default -> skipped();
        };
        text(label, mid, y + 2, w / 2 - 2, settings.color(label.equals(skipped()) ? 2 : 1, lit));
        text(blockText(code), mid, y + 13, w / 2 - 2, secondary(lit));
    }

    private ThemedButton<?> flat(Runnable action, Paint paint) {
        var button = new ThemedButton<>();
        button.background(IDrawable.EMPTY)
            .hoverBackground(IDrawable.EMPTY)
            .overlay((context, x, y, w, h, style) -> {
                GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
                try {
                    GL11.glDisable(GL11.GL_LIGHTING);
                    GL11.glDisable(GL11.GL_DEPTH_TEST);
                    Platform.setupDrawFont();
                    paint.draw(x, y, w, h, button.isHovering());
                } finally {
                    GL11.glPopAttrib();
                }
            })
            .action(action);
        return button;
    }

    @FunctionalInterface
    private interface Paint {

        void draw(int x, int y, int width, int height, boolean hovered);
    }

    private RowScrollbar mainBar() {
        return new RowScrollbar(
            () -> view().getInteger("scroll"),
            () -> view().getInteger("maxScroll"),
            i -> request(SCROLL_TO, Integer.toString(i)));
    }

    private ThemedButton<?> key(Supplier<String> label, Runnable action, BooleanSupplier enabled) {
        return new ThemedButton<>().label(label, enabled)
            .action(action);
    }

    private ThemedButton<?> step(boolean previous) {
        // #tr gtnr.power.gui.prev_issue
        // # Previous issue
        // # zh_CN 上一台待检设备
        return iconButton(previous ? Icon.ARROW_UP : Icon.ARROW_DOWN, () -> previous ? tr("gtnr.power.gui.prev_issue") :
        // #tr gtnr.power.gui.next_issue
        // # Next issue
        // # zh_CN 下一台待检设备
            tr("gtnr.power.gui.next_issue"),
            () -> request(STEP, previous ? "prevFault" : "nextFault"),
            () -> view().getInteger("issues") > 0).size(16, 16);
    }

    private ThemedButton<?> refresh() {
        // #tr gtnr.power.gui.refresh
        // # Refresh
        // # zh_CN 刷新
        return iconButton(Icon.REFRESH, () -> tr("gtnr.power.gui.refresh"), () -> request(REFRESH, ""), () -> true)
            .size(20, 20);
    }

    private void tip(ButtonWidget<?> button, Supplier<NBTTagCompound> entry) {
        button.tooltipBuilder(t -> {
            var r = entry.get();
            if (r.hasNoTags()) return;
            t.addLine(deviceName(r));
            if (r.getInteger("typeCount") > 1) {
                t.addLine(tr("gtnr.power.gui.devices", r.getInteger("typeCount")));
                return;
            }
            t.addLine(position(r, true));
            t.addLine(r.getString("sourceName") + "  " + stateLabel(STATES[r.getInteger("state")]));
            if (r.getBoolean("group")) {
                t.addLine(hostTitle() + "  " + hostText(r.getString("host")));
                t.addLine(blockText(r.getString("block")));
                t.addLine(tr("gtnr.power.gui.hatches", r.getInteger("online"), r.getInteger("members")));
            }
            if (r.hasKey("recipeEUt")) t.addLine(tr("gtnr.power.gui.recipe_usage", rate(r.getLong("recipeEUt"))));
            // #tr gtnr.power.gui.wireless_input
            // # Wireless input (1s avg): %s EU/t
            // # zh_CN 无线供电（近 1 秒平均）：%s EU/t
            t.addLine(tr("gtnr.power.gui.wireless_input", rate(r.getDouble("transfer"))));
            // #tr gtnr.power.gui.unloaded_hint
            // # The connection is kept while the chunk is unloaded.
            // # zh_CN 区块未加载，保留连接，加载后恢复供电。
            if (!r.getBoolean("loaded")) t.addLine(tr("gtnr.power.gui.unloaded_hint"));
        })
            .tooltipAutoUpdate(true);
    }

    private ToggleButton toggle(BooleanSupplier on, int action) {
        ToggleButton button = new ToggleButton() {

            @Override
            public @NotNull Result onMousePressed(int button) {
                return button == 0 ? super.onMousePressed(button) : Result.ACCEPT;
            }
        };
        Supplier<String> label = () -> action == MERGE_TYPES ? tr("gtnr.wireless.gui.merge_types")
            : tr(on.getAsBoolean() ? WirelessPowerCard.autoOnKey() : WirelessPowerCard.autoOffKey());
        IDrawable look = AE2Theme.toggleSwitch(
            button,
            on,
            () -> AE2Theme.switchWidth(label.get()) <= button.getArea().width ? label.get() : "",
            () -> true);
        button.value(new BoolValue.Dynamic(on, ignored -> request(action, "")))
            .background(false, IDrawable.EMPTY)
            .background(true, IDrawable.EMPTY)
            .hoverBackground(false, IDrawable.EMPTY)
            .hoverBackground(true, IDrawable.EMPTY)
            .overlay(false, look)
            .overlay(true, look)
            .tooltipBuilder(t -> t.addLine(label.get()))
            .tooltipAutoUpdate(true);
        return button;
    }

    private static String sortName(int id) {
        return switch (id) {
            // #tr gtnr.power.gui.issues
            // # Issues first
            // # zh_CN 异常优先
            case 1 -> tr("gtnr.power.gui.issues");
            // #tr gtnr.power.gui.rate
            // # Input ↓
            // # zh_CN 输入降序
            case 2 -> tr("gtnr.power.gui.rate");
            // #tr gtnr.power.gui.name
            // # Name
            // # zh_CN 设备名称
            case 3 -> tr("gtnr.power.gui.name");
            // #tr gtnr.power.gui.order
            // # Link order
            // # zh_CN 接入顺序
            default -> tr("gtnr.power.gui.order");
        };
    }

    private String chipLabel(PowerState s) {
        if (narrow) return switch (s) {
            // #tr gtnr.power.gui.short.connected
            // # On
            // # zh_CN 连接
            case CONNECTED -> tr("gtnr.power.gui.short.connected");
            // #tr gtnr.power.gui.short.offline
            // # Off
            // # zh_CN 离线
            case OFFLINE -> tr("gtnr.power.gui.short.offline");
            // #tr gtnr.power.gui.short.paused
            // # Hold
            // # zh_CN 暂停
            case PAUSED -> tr("gtnr.power.gui.short.paused");
            // #tr gtnr.power.gui.short.denied
            // # Lock
            // # zh_CN 锁定
            case UNAUTHORIZED -> tr("gtnr.power.gui.short.denied");
            default -> shortState(s.ordinal());
        };
        return xSize < 475 ? shortState(s.ordinal()) : stateLabel(s);
    }

    private static String shortState(int k) {
        return switch (k) {
            // #tr gtnr.power.gui.offline_short
            // # Offline
            // # zh_CN 未加载
            case 2 -> tr("gtnr.power.gui.offline_short");
            // #tr gtnr.power.gui.low
            // # Low
            // # zh_CN 缺电
            case 3 -> tr("gtnr.power.gui.low");
            // #tr gtnr.power.gui.loss_short
            // # Loss
            // # zh_CN 断电
            case 7 -> tr("gtnr.power.gui.loss_short");
            default -> stateLabel(STATES[k]);
        };
    }

    // #tr gtnr.power.gui.host
    // # Machine
    // # zh_CN 主机
    private static String hostTitle() {
        return tr("gtnr.power.gui.host");
    }

    private static String hostText(String host) {
        return switch (host) {
            // #tr gtnr.power.gui.run
            // # Running
            // # zh_CN 运行中
            case "run" -> tr("gtnr.power.gui.run");
            case "loss" -> stateLabel(PowerState.POWER_LOSS);
            // #tr gtnr.power.gui.idle
            // # Idle
            // # zh_CN 待机
            case "idle" -> tr("gtnr.power.gui.idle");
            // #tr gtnr.power.gui.starting
            // # Starting
            // # zh_CN 启动中
            case "starting" -> tr("gtnr.power.gui.starting");
            // #tr gtnr.power.gui.manual
            // # Manual
            // # zh_CN 手动停机
            case "manual" -> tr("gtnr.power.gui.manual");
            // #tr gtnr.power.gui.fault
            // # Fault
            // # zh_CN 故障停机
            case "service" -> tr("gtnr.power.gui.fault");
            // #tr gtnr.power.gui.block
            // # Single
            // # zh_CN 单方块
            case "single" -> tr("gtnr.power.gui.block");
            // #tr gtnr.power.gui.unknown
            // # Unknown
            // # zh_CN 未知
            default -> tr("gtnr.power.gui.unknown");
        };
    }

    // #tr gtnr.power.gui.progress
    // # Checks for a new recipe. Interrupted progress is lost.
    // # zh_CN 重新检查配方，断电前中止的进度无法恢复。
    private static String progressHint() {
        return tr("gtnr.power.gui.progress");
    }

    private static String blockText(String code) {
        return switch (code) {
            // #tr gtnr.power.gui.restored
            // # Power restored. Ready to start.
            // # zh_CN 供电已恢复，可启动主机
            case "" -> tr("gtnr.power.gui.restored");
            // #tr gtnr.power.gui.retry
            // # Single machine manages its own retries.
            // # zh_CN 单方块自行重试
            case "single" -> tr("gtnr.power.gui.retry");
            // #tr gtnr.power.gui.not_loaded
            // # Chunk unloaded
            // # zh_CN 目标区块未加载
            case "offline" -> tr("gtnr.power.gui.not_loaded");
            // #tr gtnr.power.gui.manual_hint
            // # Stopped manually
            // # zh_CN 保留手动停机状态
            case "manual" -> tr("gtnr.power.gui.manual_hint");
            // #tr gtnr.power.gui.no_permission
            // # No control permission
            // # zh_CN 没有主机操作权限
            case "denied" -> tr("gtnr.power.gui.no_permission");
            // #tr gtnr.power.gui.no_energy
            // # Insufficient power
            // # zh_CN 电网缺电或输入电量不足
            case "empty" -> tr("gtnr.power.gui.no_energy");
            // #tr gtnr.power.gui.paused_hint
            // # Resume paused inputs first
            // # zh_CN 请先恢复已暂停的能源仓
            case "paused" -> tr("gtnr.power.gui.paused_hint");
            // #tr gtnr.power.gui.incomplete
            // # Structure incomplete
            // # zh_CN 多方块结构不完整
            case "incomplete" -> tr("gtnr.power.gui.incomplete");
            // #tr gtnr.power.gui.access
            // # Grid access required
            // # zh_CN 供电源未授权
            case "access" -> tr("gtnr.power.gui.access");
            // #tr gtnr.power.gui.service
            // # Repair required
            // # zh_CN 请先排除主机故障
            case "service" -> tr("gtnr.power.gui.service");
            // #tr gtnr.power.gui.running
            // # Already running
            // # zh_CN 主机已在运行
            case "run" -> tr("gtnr.power.gui.running");
            // #tr gtnr.power.gui.idle_hint
            // # Enabled, waiting for recipe
            // # zh_CN 已启用，等待配方
            case "idle" -> tr("gtnr.power.gui.idle_hint");
            // #tr gtnr.power.gui.checking
            // # Checking for a recipe
            // # zh_CN 已发送启动请求，正在检查配方
            case "starting" -> tr("gtnr.power.gui.checking");
            // #tr gtnr.power.gui.gone
            // # Connection changed
            // # zh_CN 设备已解绑或连接已改变
            case "removed" -> tr("gtnr.power.gui.gone");
            // #tr gtnr.power.gui.working
            // # New recipe started
            // # zh_CN 已开始新配方
            case "restarted" -> tr("gtnr.power.gui.working");
            // #tr gtnr.power.gui.lost
            // # Power lost again
            // # zh_CN 再次断电，启动中止
            case "lost" -> tr("gtnr.power.gui.lost");
            default -> hostText(code);
        };
    }

    private PowerState activeState() {
        return STATES[view().getInteger("state")];
    }

    private int stateCount(PowerState state) {
        int[] counts = view().getIntArray("stateCounts");
        return counts.length > state.ordinal() ? counts[state.ordinal()] : 0;
    }

    private static String stateLabel(PowerState state) {
        return switch (state) {
            case ALL -> tr("gtnr.wireless.gui.filter.0");
            // #tr gtnr.power.gui.connected
            // # Connected
            // # zh_CN 已连接
            case CONNECTED -> tr("gtnr.power.gui.connected");
            // #tr gtnr.power.gui.offline
            // # Chunk unloaded
            // # zh_CN 区块未加载
            case OFFLINE -> tr("gtnr.power.gui.offline");
            // #tr gtnr.power.gui.no_power
            // # No power
            // # zh_CN 电量不足
            case NO_POWER -> tr("gtnr.power.gui.no_power");
            // #tr gtnr.power.gui.paused
            // # Paused
            // # zh_CN 已暂停
            case PAUSED -> tr("gtnr.power.gui.paused");
            // #tr gtnr.power.gui.unauthorized
            // # No access
            // # zh_CN 未授权
            case UNAUTHORIZED -> tr("gtnr.power.gui.unauthorized");
            // #tr gtnr.power.gui.unavailable
            // # Faults
            // # zh_CN 供电异常
            case FAULTS -> tr("gtnr.power.gui.unavailable");
            // #tr gtnr.power.gui.power_loss
            // # Power loss
            // # zh_CN 断电停机
            case POWER_LOSS -> tr("gtnr.power.gui.power_loss");
        };
    }

    private String selectedDimension() {
        return view().hasKey("dimension") ? Integer.toString(view().getInteger("dimension")) : "";
    }

    private String dimensionLabel(String id, boolean withCount) {
        if (id.isEmpty()) return tr("gtnr.wireless.gui.dimension_all");
        var options = view().getTagList("dimensions", 10);
        for (int i = 0; i < options.tagCount(); i++) {
            var option = options.getCompoundTagAt(i);
            int dim = option.getInteger("dimension");
            if (!id.equals(Integer.toString(dim))) continue;
            String name = localizedDimension(option.getString("name"), dim);
            return withCount ? tr("gtnr.wireless.gui.dimension_option", name, dim, option.getInteger("count"))
                : name.isEmpty() ? "D" + id : name;
        }
        return "D" + id;
    }

    private ItemStack icon(NBTTagCompound row) {
        return icons.computeIfAbsent(
            row.getInteger("metaId"),
            id -> id >= 0 && id < GregTechAPI.METATILEENTITIES.length && GregTechAPI.METATILEENTITIES[id] != null
                ? GregTechAPI.METATILEENTITIES[id].getStackForm(1)
                : null);
    }

    private String deviceName(NBTTagCompound row) {
        ItemStack icon = icon(row);
        return icon == null ? row.getString("name") : icon.getDisplayName();
    }

    private static String position(NBTTagCompound row, boolean localized) {
        String position = "D" + row.getInteger(
            "dimension") + "  " + row.getInteger("x") + ", " + row.getInteger("y") + ", " + row.getInteger("z");
        if (!localized) return position;
        String name = localizedDimension(row.getString("dimensionName"), row.getInteger("dimension"));
        return name.isEmpty() ? position : name + " " + position;
    }

    private static String localizedDimension(String name, int id) {
        if (name.equals("Personal World " + id) || name.equals("personalworld"))
            return tr("gtnr.wireless.gui.personal_world");
        return name.isEmpty() ? "" : DimensionHelper.getDimLocalizedName(name);
    }

    private void copyPosition(NBTTagCompound r) {
        if (r.hasNoTags()) return;
        GuiScreen.setClipboardString(position(r, false));
        // #tr gtnr.power.gui.copied
        // # Copied dimension and coordinates to the clipboard.
        // # zh_CN 已复制目标维度和坐标到剪贴板。
        Minecraft.getMinecraft().thePlayer.addChatMessage(new ChatComponentTranslation("gtnr.power.gui.copied"));
    }

    private void text(String value, int x, int y, int width, int color) {
        font.drawString(font.trimStringToWidth(value, Math.max(0, width)), x, y, color);
    }

    private ThemedButton<?> iconButton(Icon icon, Supplier<String> label, Runnable action, BooleanSupplier available) {
        ThemedButton<?> button = new ThemedButton<>().available(available)
            .action(action);
        button.background(IDrawable.EMPTY)
            .hoverBackground(IDrawable.EMPTY)
            .overlay(
                icon == Icon.REFRESH ? AE2Theme.tabButton(button, () -> icon, available)
                    : AE2Theme.iconButton(button, () -> icon, available))
            .tooltipBuilder(tooltip -> tooltip.addLine(label.get()))
            .tooltipAutoUpdate(true);
        return button;
    }

    private NBTTagCompound row(int index) {
        return view().getTagList("rows", 10)
            .getCompoundTagAt(index);
    }

    private boolean sources() {
        return view().getBoolean("sources");
    }

    private boolean hasRow(int index) {
        return index < visibleRows && !row(index).hasNoTags();
    }

    private boolean sourceRow(int index, String type) {
        return sources() && hasRow(index) && type.equals(row(index).getString("type"));
    }

    private boolean canSelectSource(int index) {
        if (!sourceRow(index, "source")) return false;
        var entry = row(index);
        String access = entry.getString("access");
        return !selectedSource(entry) && ("AVAILABLE".equals(access) || "AUTHORIZED".equals(access));
    }

    private static boolean selectedSource(NBTTagCompound row) {
        return "source".equals(row.getString("type")) && row.getBoolean("selected")
            && "AUTHORIZED".equals(row.getString("access"));
    }

    private static String sourceActionLabel(NBTTagCompound row) {
        // #tr gtnr.power.gui.selected_row
        // # Selected
        // # zh_CN 已选中
        if (selectedSource(row)) return tr("gtnr.power.gui.selected_row");
        return switch (row.getString("access")) {
            // #tr gtnr.power.gui.select
            // # Select
            // # zh_CN 选择
            case "AUTHORIZED" -> tr("gtnr.power.gui.select");
            // #tr gtnr.power.gui.source.request
            // # Request
            // # zh_CN 申请
            case "AVAILABLE" -> tr("gtnr.power.gui.source.request");
            // #tr gtnr.power.gui.source.pending
            // # Pending
            // # zh_CN 等待同意
            case "PENDING" -> tr("gtnr.power.gui.source.pending");
            // #tr gtnr.power.gui.source.unavailable
            // # Unavailable
            // # zh_CN 不可用
            default -> tr("gtnr.power.gui.source.unavailable");
        };
    }

    private static String sourceRowDescription(NBTTagCompound row, boolean compactBalance) {
        return switch (row.getString("type")) {
            // #tr gtnr.power.gui.source.request_row
            // # Requested access to your power network
            // # zh_CN 申请接入你的电网
            case "request" -> tr("gtnr.power.gui.source.request_row");
            // #tr gtnr.power.gui.source.grant_row
            // # Has access to your power network
            // # zh_CN 已获准接入你的电网
            case "grant" -> tr("gtnr.power.gui.source.grant_row");
            default -> {
                String balance = row.getString("balance");
                yield balance.isEmpty() ? "" : (compactBalance ? compact(balance) : balance) + " EU";
            }
        };
    }

    private static String requestsLabel(int requests) {
        // #tr gtnr.power.gui.source.requests
        // # Pending requests: %s
        // # zh_CN 待处理申请：%s
        return tr("gtnr.power.gui.source.requests", requests);
    }

    private static String tr(String key, Object... args) {
        return StatCollector.translateToLocalFormatted(key, args);
    }

    private static String compact(String value) {
        return value.length() <= 6 ? value : rate(new BigDecimal(value).doubleValue());
    }

    private static String rate(double value) {
        if (value < 10000) return BigDecimal.valueOf(value)
            .setScale(1, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString();
        if (value >= 1e21) return String.format(Locale.ROOT, "%.2e", value);
        int unit = (int) (Math.log10(value) / 3);
        return BigDecimal.valueOf(value / Math.pow(1000, unit))
            .setScale(2, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString() + " kMGTPE".charAt(unit);
    }

    private static final class Portrait {

        private final GameProfile profile;
        private AbstractClientPlayer player;
        private ResourceLocation skin = SkinManager.field_152793_a, measuredSkin;
        private float logicalHeight = 64;

        private Portrait(String id, String name) {
            profile = new GameProfile(UUID.fromString(id), name);
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.theWorld != null && mc.theWorld.getPlayerEntityByName(name) instanceof AbstractClientPlayer online
                && online.getUniqueID()
                    .equals(profile.getId())) {
                player = online;
                return;
            }
            CompletableFuture.supplyAsync(
                () -> mc.func_152347_ac()
                    .fillProfileProperties(profile, true))
                .thenAccept(
                    resolved -> mc.func_152344_a(
                        () -> mc.func_152342_ad()
                            .func_152790_a(
                                resolved,
                                (type, texture) -> { if (type == MinecraftProfileTexture.Type.SKIN) skin = texture; },
                                true)))
                .exceptionally(failure -> null);
        }

        private void draw(int x, int y, int width, int height) {
            if (player != null) skin = player.getLocationSkin();
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(skin);
            GL11.glColor4f(1, 1, 1, 1);
            GL11.glEnable(GL11.GL_BLEND);
            if (!skin.equals(measuredSkin)) {
                int textureHeight = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT);
                int textureWidth = GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH);
                logicalHeight = textureWidth > 0 ? 64f * textureHeight / textureWidth : 64;
                measuredSkin = skin;
            }
            Gui.func_152125_a(x, y, 8, 8, 8, 8, width, height, 64, logicalHeight);
            Gui.func_152125_a(x, y, 40, 8, 8, 8, width, height, 64, logicalHeight);
        }
    }
}
