package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;

import java.io.IOException;
import java.util.ArrayList;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

import net.minecraft.init.Items;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.drawable.ItemDrawable;
import com.cleanroommc.modularui.drawable.TabTexture;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.utils.Color;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.GenericSyncValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.LongSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.CycleButtonWidget;
import com.cleanroommc.modularui.widgets.ItemDisplayWidget;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.cleanroommc.modularui.widgets.PageButton;
import com.cleanroommc.modularui.widgets.PagedWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.cleanroommc.modularui.widgets.ToggleButton;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorController;
import com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorFrame;
import com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorLineage;
import com.xyp.gtneverreset.compat.botania.LifeGeneratorFlowers;

import gregtech.api.enums.GTValues;
import gregtech.api.modularui2.GTGuiTextures;
import gregtech.api.modularui2.GTWidgetThemes;

public final class LifeGeneratorGui extends GTNRMultiBlockBaseGui<LifeGeneratorController> {

    private static final int PANEL_WIDTH = 328;
    private static final int PANEL_HEIGHT = 216;
    private static final int PANEL_PADDING = 4;
    private static final int CONTENT_WIDTH = PANEL_WIDTH - 2 * PANEL_PADDING;
    private static final int BOARD_SIZE = 184;
    private static final int INVENTORY_HEIGHT = 76;
    private static final int LINEAGE_HEADER_HEIGHT = 22;
    private static final int LINEAGE_SCROLL_GUTTER = 6;
    private static final TabTexture RIGHT_TAB = GuiTextures.TAB_RIGHT;
    private static final IDrawable ACTIVE_TAB = panelTinted(RIGHT_TAB.getStart(true));
    private static final IDrawable INACTIVE_TAB = panelTinted(RIGHT_TAB.getStart(false));
    private static final String SEED_COUNT = "lifeSeedCount";
    private static final String PERIMETER_TIER = "lifePerimeterTier";
    private static final String GENERATION = "lifeGeneration";
    private static final String PENDING_ENERGY = "lifePendingEnergy";
    private static final String RATED_POWER = "lifeRatedPower";
    private static final String PENDING_RETURN = "lifePendingReturn";
    private static final String STATUS = "lifeStatus";
    private static final String LAST_SETTLED_ENERGY = "lifeLastSettledEnergy";
    private static final String LAST_SETTLED_GENERATION = "lifeLastSettledGeneration";

    private GenericSyncValue<LifeGeneratorFrame, ?> boardFrame;
    private GenericSyncValue<LifeGeneratorLineage, ?> lineageHistory;

    public LifeGeneratorGui(LifeGeneratorController machine) {
        super(machine);
        withMachineModeIcons(
            GTGuiTextures.OVERLAY_BUTTON_ALLOW_INPUT,
            GTGuiTextures.OVERLAY_BUTTON_CYCLIC,
            GTGuiTextures.OVERLAY_BUTTON_ALLOW_OUTPUT);
    }

    @Override
    protected int getTerminalRowHeight() {
        return super.getTerminalRowHeight() + PANEL_HEIGHT - super.getBasePanelHeight();
    }

    @Override
    protected int getBasePanelHeight() {
        return PANEL_HEIGHT;
    }

    @Override
    protected int getTerminalRowWidth() {
        return CONTENT_WIDTH;
    }

    @Override
    protected int getBasePanelWidth() {
        return PANEL_WIDTH;
    }

    @Override
    protected ModularPanel getBasePanel(PosGuiData guiData, PanelSyncManager sync, UISettings settings) {
        ModularPanel panel = super.getBasePanel(guiData, sync, settings);
        LifeGeneratorPanel.attach(panel, RIGHT_TAB.getWidth() - 3);
        return panel;
    }

    @Override
    protected void registerSyncValues(PanelSyncManager sync) {
        super.registerSyncValues(sync);
        sync.syncValue(SEED_COUNT, new IntSyncValue(multiblock::getSeedCount));
        sync.syncValue(PERIMETER_TIER, new IntSyncValue(multiblock::getPerimeterTier));
        sync.syncValue(GENERATION, new IntSyncValue(multiblock::getGeneration));
        sync.syncValue(PENDING_ENERGY, new LongSyncValue(multiblock::getPendingEnergy));
        sync.syncValue(RATED_POWER, new LongSyncValue(multiblock::getLastRatedPower));
        sync.syncValue(PENDING_RETURN, new IntSyncValue(multiblock::getPendingReturn));
        sync.syncValue(STATUS, new StringSyncValue(multiblock::getStatusKey));
        sync.syncValue(LAST_SETTLED_ENERGY, new LongSyncValue(multiblock::getLastSettledEnergy));
        sync.syncValue(LAST_SETTLED_GENERATION, new IntSyncValue(multiblock::getLastSettledGeneration));
        boardFrame = boardSync(multiblock::getBoardFrame);
        lineageHistory = lineageSync(multiblock::getLineageHistory);
        sync.syncValue("lifeBoardFrame", boardFrame);
        sync.syncValue("lifeLineageHistory", lineageHistory);
        sync.syncValue(
            "powerSwitch",
            new BooleanSyncValue(
                () -> multiblock.isRunningEnabled() && multiblock.isAllowedToWork(),
                enabled -> {
                    if (baseMetaTileEntity.isServerSide()) multiblock.activateMode(sync.getPlayer(), enabled);
                }).allowC2S());
    }

    @Override
    public Flow createMainColumn(ModularPanel panel, PanelSyncManager sync) {
        PagedWidget.Controller pages = new PagedWidget.Controller();
        ParentWidget<?> tabStrip = new ParentWidget<>().name("lifeDetailTabs")
            .pos(getBasePanelWidth() - 3, 0)
            .size(RIGHT_TAB.getWidth(), RIGHT_TAB.getHeight() * 4)
            // #tr gtnr.gui.life_generator.operation
            // # Operation
            // # zh_CN 操作
            .child(
                tab(
                    pages,
                    0,
                    "lifeOperationTab",
                    GTGuiTextures.TT_OVERLAY_BUTTON_POWER_SWITCH_ON,
                    "gtnr.gui.life_generator.operation"))
            // #tr gtnr.gui.life_generator.chessboard
            // # Chessboard
            // # zh_CN 棋盘
            .child(tab(pages, 1, "lifeBoardTab", new ItemDrawable(Items.map), "gtnr.gui.life_generator.chessboard"))
            // #tr gtnr.gui.life_generator.lineage
            // # Lineage
            // # zh_CN 谱系
            .child(
                tab(pages, 2, "lifeLineageTab", new ItemDrawable(Items.comparator), "gtnr.gui.life_generator.lineage"))
            // #tr gtnr.gui.life_generator.settlement
            // # Settlement
            // # zh_CN 结算
            .child(
                tab(
                    pages,
                    3,
                    "lifeSettlementTab",
                    GTGuiTextures.TT_OVERLAY_BUTTON_POWER_PANEL,
                    "gtnr.gui.life_generator.settlement"));
        panel.child(tabStrip);

        int panelHeight = getBasePanelHeight();
        int contentHeight = panelHeight - 2 * PANEL_PADDING;
        PagedWidget<?> content = new PagedWidget<>().name("lifeDetailPages")
            .controller(pages)
            .size(PANEL_WIDTH, panelHeight)
            .addPage(
                super.createMainColumn(panel, sync).name("lifeOperation")
                    .size(PANEL_WIDTH, panelHeight))
            .addPage(boardPage(contentHeight, boardFrame::getValue))
            .addPage(lineagePage(contentHeight, lineageHistory::getValue))
            .addPage(settlementPage(sync, contentHeight));
        return Flow.column()
            .size(PANEL_WIDTH, panelHeight)
            .child(content);
    }

    @Override
    protected ListWidget<IWidget, ?> createTerminalTextWidget(PanelSyncManager sync, ModularPanel parent) {
        var count = sync.findSyncHandler(SEED_COUNT, IntSyncValue.class);
        var tier = sync.findSyncHandler(PERIMETER_TIER, IntSyncValue.class);
        var generation = sync.findSyncHandler(GENERATION, IntSyncValue.class);
        var energy = sync.findSyncHandler(PENDING_ENERGY, LongSyncValue.class);
        var ratedPower = sync.findSyncHandler(RATED_POWER, LongSyncValue.class);
        var refund = sync.findSyncHandler(PENDING_RETURN, IntSyncValue.class);
        var status = sync.findSyncHandler(STATUS, StringSyncValue.class);

        // #tr gtnr.gui.life_generator.current_mode
        // # Mode %s
        // # zh_CN 当前模式 %s
        var modeText = IKey.dynamic(
            () -> StatCollector
                .translateToLocalFormatted("gtnr.gui.life_generator.current_mode", multiblock.getMachineModeName()));
        // #tr gtnr.gui.life_generator.generation
        // # Generation %s
        // # zh_CN 第 %s 代
        var generationText = IKey.dynamic(
            () -> StatCollector.translateToLocalFormatted(
                "gtnr.gui.life_generator.generation",
                formatNumber(generation.getIntValue())));
        // #tr gtnr.gui.life_generator.rated_power
        // # Last round rated output
        // # zh_CN 上轮额定功率
        var ratedLabel = IKey.lang("gtnr.gui.life_generator.rated_power");
        // #tr gtnr.gui.life_generator.energy
        // # Pending wireless credit %s EU
        // # zh_CN 待入账 %s EU
        var pendingEnergy = IKey.dynamic(
            () -> StatCollector
                .translateToLocalFormatted("gtnr.gui.life_generator.energy", formatNumber(energy.getLongValue())));
        // #tr gtnr.gui.life_generator.pending_return
        // # Items to return: %s
        // # zh_CN 待退物品 %s
        var pendingReturn = IKey.dynamic(
            () -> StatCollector.translateToLocalFormatted(
                "gtnr.gui.life_generator.pending_return",
                formatNumber(refund.getIntValue())));

        return new ListWidget<>().fullWidth()
            .crossAxisAlignment(Alignment.CrossAxis.START)
            .child(line(modeText))
            .child(line(IKey.dynamic(() -> StatCollector.translateToLocal(status.getStringValue()))))
            .child(createStructureErrorWidget(sync))
            .child(patternRow(count, tier))
            .child(line(generationText).setEnabledIf(widget -> count.getIntValue() > 0))
            .child(line(ratedLabel))
            .child(
                line(IKey.dynamic(() -> EnumChatFormatting.AQUA + formatNumber(ratedPower.getLongValue()) + " EU/t")))
            .child(line(pendingEnergy).setEnabledIf(widget -> energy.getLongValue() > 0))
            .child(line(pendingReturn).setEnabledIf(widget -> refund.getIntValue() > 0));
    }

    @Override
    protected Flow createLeftPanelGapRow(ModularPanel parent, PanelSyncManager sync) {
        return Flow.row()
            .coverChildrenWidth()
            .fullHeight()
            .crossAxisAlignment(Alignment.CrossAxis.CENTER)
            .child(((CycleButtonWidget) createModeSwitchButton(sync)).name("lifeMode"));
    }

    @Override
    protected IWidget createInventoryRow(ModularPanel panel, PanelSyncManager sync) {
        return Flow.row()
            .fullWidth()
            .height(INVENTORY_HEIGHT)
            .mainAxisAlignment(Alignment.MainAxis.CENTER)
            .child(
                new ParentWidget<>().size(super.getBasePanelWidth() - 2 * PANEL_PADDING, INVENTORY_HEIGHT)
                    .child(super.createInventoryRow(panel, sync)));
    }

    @Override
    protected ToggleButton createPowerSwitchButton() {
        return super.createPowerSwitchButton().name("lifeRun");
    }

    @Override
    protected ToggleButton createMuffleButton() {
        return super.createMuffleButton().top(getTerminalRowHeight() + PANEL_PADDING + 2)
            .right(PANEL_PADDING + 8);
    }

    @Override
    protected IWidget createStructureUpdateButton(PanelSyncManager sync) {
        return ((ToggleButton) super.createStructureUpdateButton(sync)).name("lifeStructureCheck");
    }

    private static ParentWidget<?> boardPage(int height, Supplier<LifeGeneratorFrame> frame) {
        return new ParentWidget<>().pos(PANEL_PADDING, PANEL_PADDING)
            .size(CONTENT_WIDTH, height)
            .disableThemeBackground(true)
            .child(boardCaption(IKey.lang("gtnr.gui.life_generator.chessboard")))
            .child(boardCaption(IKey.dynamic(() -> {
                int generation = frame.get()
                    .generation();
                return generation < 0 ? "" : generationLabel(generation);
            })).textAlign(Alignment.CenterRight))
            .child(
                new LifeGeneratorBoardWidget(frame).name("lifeBoard")
                    .size(BOARD_SIZE)
                    .center());
    }

    private static TextWidget<?> boardCaption(IKey caption) {
        return detailText(caption, 4).color(0xFF282B33)
            .shadow(false);
    }

    private static ParentWidget<?> lineagePage(int height, Supplier<LifeGeneratorLineage> history) {
        var route = new LifeGeneratorLineageWidget(history).name("lifeLineage");
        var viewport = new LifeGeneratorRouteViewport(
            route,
            CONTENT_WIDTH - LINEAGE_SCROLL_GUTTER,
            CONTENT_WIDTH,
            height - LINEAGE_HEADER_HEIGHT).name("lifeLineageViewport")
                .pos(0, LINEAGE_HEADER_HEIGHT);

        // #tr gtnr.gui.life_generator.lineage_empty
        // # No lineage recorded
        // # zh_CN 暂无谱系记录
        var generation = IKey.dynamic(() -> {
            int current = history.get()
                .lastFrame()
                .generation();
            return current < 0 ? StatCollector.translateToLocal("gtnr.gui.life_generator.lineage_empty")
                : generationLabel(current);
        });
        // #tr gtnr.gui.life_generator.lineage_drag
        // # Scroll or drag to inspect the parent route. Ctrl + scroll zooms; middle-click resets.
        // # zh_CN 滚动或拖动查看亲代路线。Ctrl + 滚轮缩放，中键复位。
        var generationText = lineageHeader(generation, 5, 110).name("lifeLineageGeneration")
            .tooltipBuilder(t -> t.addLine(IKey.lang("gtnr.gui.life_generator.lineage_drag")));
        // #tr gtnr.gui.life_generator.lineage_age
        // # Age %s
        // # zh_CN 年龄 %s
        var age = IKey.dynamic(() -> {
            int selected = route.getDisplayedFocusAge();
            if (selected < 0) return "";
            String value = formatNumber(selected) + (route.isDisplayedFocusAgeCapped() ? "+" : "");
            return StatCollector.translateToLocalFormatted("gtnr.gui.life_generator.lineage_age", value);
        });
        return new ParentWidget<>().name("lifeLineagePage")
            .pos(PANEL_PADDING, PANEL_PADDING)
            .size(CONTENT_WIDTH, height)
            .child(generationText)
            .child(lineageHeader(age, 118, 86).name("lifeLineageAge"))
            .child(viewport);
    }

    private static TextWidget<?> lineageHeader(IKey caption, int x, int width) {
        return caption.asWidget()
            .pos(x, 2)
            .size(width, 18)
            .textAlign(Alignment.CenterLeft)
            .color(0xFF202020)
            .shadow(false);
    }

    private static ParentWidget<?> settlementPage(PanelSyncManager sync, int height) {
        var generation = sync.findSyncHandler(LAST_SETTLED_GENERATION, IntSyncValue.class);
        var total = sync.findSyncHandler(LAST_SETTLED_ENERGY, LongSyncValue.class);
        var rated = sync.findSyncHandler(RATED_POWER, LongSyncValue.class);
        var pending = sync.findSyncHandler(PENDING_ENERGY, LongSyncValue.class);
        ParentWidget<?> page = detailPage(height).name("lifeSettlement")
            .child(detailText(IKey.lang("gtnr.gui.life_generator.settlement"), 18));
        // #tr gtnr.gui.life_generator.no_settlement
        // # No rounds settled
        // # zh_CN 尚无结算记录
        page.child(
            detailText(IKey.lang("gtnr.gui.life_generator.no_settlement"), 46)
                .setEnabledIf(widget -> generation.getIntValue() <= 0));
        ParentWidget<?> result = new ParentWidget<>().size(CONTENT_WIDTH, height)
            .setEnabledIf(widget -> generation.getIntValue() > 0)
            .child(detailText(IKey.dynamic(() -> generationLabel(generation.getIntValue())), 44));
        // #tr gtnr.gui.life_generator.settled_total
        // # Total energy
        // # zh_CN 结算总电量
        result.child(detailText(IKey.lang("gtnr.gui.life_generator.settled_total"), 72))
            .child(energyValue(total::getLongValue, " EU", 72).name("lifeSettledTotal"));
        // #tr gtnr.gui.life_generator.settled_rated
        // # Rated output
        // # zh_CN 额定功率
        result.child(detailText(IKey.lang("gtnr.gui.life_generator.settled_rated"), 111))
            .child(energyValue(rated::getLongValue, " EU/t", 111));
        // #tr gtnr.gui.life_generator.settled_pending
        // # Pending credit
        // # zh_CN 待入账电量
        result.child(detailText(IKey.lang("gtnr.gui.life_generator.settled_pending"), 150))
            .child(energyValue(pending::getLongValue, " EU", 150));
        return page.child(result);
    }

    private static TextWidget<?> energyValue(LongSupplier supplier, String unit, int top) {
        IKey value = IKey.dynamic(() -> {
            long energy = supplier.getAsLong();
            return (energy < 1_000_000_000_000L ? formatNumber(energy) : Long.toString(energy)) + unit;
        });
        return detailText(value, top).color(Color.CYAN.main)
            .textAlign(Alignment.CenterRight)
            .tooltipBuilder(t -> t.addLine(IKey.dynamic(() -> supplier.getAsLong() + unit)));
    }

    private static ParentWidget<?> detailPage(int height) {
        return new ParentWidget<>().pos(PANEL_PADDING, PANEL_PADDING)
            .size(CONTENT_WIDTH, height)
            .widgetTheme(GTWidgetThemes.BACKGROUND_TERMINAL);
    }

    private static TextWidget<?> detailText(IKey text, int top) {
        return text.asWidget()
            .textAlign(Alignment.CenterLeft)
            .color(Color.WHITE.main)
            .pos(12, top)
            .size(CONTENT_WIDTH - 24, 10);
    }

    private static String generationLabel(int generation) {
        return StatCollector.translateToLocalFormatted("gtnr.gui.life_generator.generation", formatNumber(generation));
    }

    private static PageButton tab(PagedWidget.Controller pages, int index, String name, IDrawable icon, String label) {
        return new PageButton(index, pages).background(true, ACTIVE_TAB)
            .background(false, INACTIVE_TAB)
            .name(name)
            .size(RIGHT_TAB.getWidth(), RIGHT_TAB.getHeight())
            .pos(0, index * RIGHT_TAB.getHeight())
            .overlay(
                icon.asIcon()
                    .size(16, 16)
                    .center())
            .tooltipBuilder(t -> t.addLine(IKey.lang(label)));
    }

    private static IDrawable panelTinted(UITexture texture) {
        return (context, x, y, width, height, theme) -> texture.draw(
            context,
            x,
            y,
            width,
            height,
            context.getMuiContext()
                .getTheme()
                .getPanelTheme()
                .getTheme());
    }

    private static GenericSyncValue<LifeGeneratorFrame, ?> boardSync(Supplier<LifeGeneratorFrame> getter) {
        var value = GenericSyncValue.builder(LifeGeneratorFrame.class)
            .getter(getter)
            .copyImmutable()
            .equals((previous, current) -> previous == current)
            .serializer((buffer, frame) -> writeFrame(buffer, frame, false))
            .deserializer(buffer -> readFrame(buffer, false))
            .build();
        value.setValue(LifeGeneratorFrame.EMPTY, false, false);
        return value;
    }

    private static GenericSyncValue<LifeGeneratorLineage, ?> lineageSync(Supplier<LifeGeneratorLineage> getter) {
        var value = GenericSyncValue.builder(LifeGeneratorLineage.class)
            .getter(getter)
            .copyImmutable()
            .equals((previous, current) -> previous == current)
            .serializer((buffer, history) -> {
                buffer.writeByte(
                    history.frames()
                        .size());
                for (LifeGeneratorFrame frame : history.frames()) writeFrame(buffer, frame, true);
            })
            .deserializer(buffer -> {
                int count = buffer.readUnsignedByte();
                if (count == 0) return LifeGeneratorLineage.EMPTY;
                if (count > LifeGeneratorLineage.MAX_FRAMES)
                    throw new IOException("Invalid life generator history length");
                var frames = new ArrayList<LifeGeneratorFrame>(count);
                for (int i = 0; i < count; i++) frames.add(readFrame(buffer, true));
                return new LifeGeneratorLineage(frames);
            })
            .build();
        value.setValue(LifeGeneratorLineage.EMPTY, false, false);
        return value;
    }

    private static void writeFrame(PacketBuffer buffer, LifeGeneratorFrame frame, boolean links) {
        buffer.writeInt(frame.generation());
        if (frame.generation() < 0) return;
        buffer.writeBytes(frame.cells());
        if (links) {
            buffer.writeBytes(frame.parents());
            buffer.writeBytes(frame.oldest());
            frame.writeExtendedAges(buffer);
        }
    }

    private static LifeGeneratorFrame readFrame(PacketBuffer buffer, boolean links) throws IOException {
        int generation = buffer.readInt();
        if (generation < 0) return LifeGeneratorFrame.EMPTY;
        byte[] cells = new byte[LifeGeneratorFrame.AREA];
        buffer.readBytes(cells);
        if (!links) return new LifeGeneratorFrame(
            generation,
            cells,
            LifeGeneratorFrame.EMPTY.parents(),
            LifeGeneratorFrame.EMPTY.oldest());

        byte[] parents = new byte[LifeGeneratorFrame.AREA];
        byte[] oldest = new byte[LifeGeneratorFrame.AREA];
        buffer.readBytes(parents);
        buffer.readBytes(oldest);
        return new LifeGeneratorFrame(
            generation,
            cells,
            parents,
            oldest,
            LifeGeneratorFrame.readExtendedAges(buffer, cells));
    }

    private static TextWidget<?> line(IKey text) {
        return text.asWidget()
            .textAlign(Alignment.CenterLeft)
            .color(Color.WHITE.main)
            .fullWidth()
            .marginBottom(1);
    }

    private static Flow patternRow(IntSyncValue count, IntSyncValue tier) {
        var cell = LifeGeneratorFlowers.cell();
        return Flow.row()
            .fullWidth()
            .height(13)
            .crossAxisAlignment(Alignment.CrossAxis.CENTER)
            .childIf(
                cell != null,
                () -> new ItemDisplayWidget().item(cell)
                    .name("lifeSeedIcon")
                    .size(12)
                    .disableThemeBackground(true)
                    .marginRight(4)
                    .tooltipBuilder(tooltip -> tooltip.addLine(IKey.dynamic(cell::getDisplayName))))
            .child(
                IKey.dynamic(() -> patternLabel(count.getIntValue(), tier.getIntValue()))
                    .asWidget()
                    .textAlign(Alignment.CenterLeft)
                    .color(Color.WHITE.main)
                    .expanded());
    }

    private static String patternLabel(int count, int tier) {
        // #tr gtnr.gui.life_generator.pattern
        // # Pattern %s
        // # zh_CN 图案 %s 格
        String pattern = StatCollector
            .translateToLocalFormatted("gtnr.gui.life_generator.pattern", formatNumber(count));
        if (tier < 0 || tier >= GTValues.VN.length) return pattern;
        // #tr gtnr.gui.life_generator.perimeter_tier
        // # Perimeter %s
        // # zh_CN 外圈档位 %s
        return pattern + "   |   "
            + StatCollector.translateToLocalFormatted("gtnr.gui.life_generator.perimeter_tier", GTValues.VN[tier]);
    }

}
