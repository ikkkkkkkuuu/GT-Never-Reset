package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;
import static com.xyp.gtneverreset.common.machine.multiblock.MegaGasTurbineController.MAX_OUTPUT_LIMIT_PERCENT;
import static com.xyp.gtneverreset.common.machine.multiblock.MegaGasTurbineController.MAX_ROTOR_SPEED;
import static com.xyp.gtneverreset.common.machine.multiblock.MegaGasTurbineController.MIN_OUTPUT_LIMIT_PERCENT;
import static com.xyp.gtneverreset.common.machine.multiblock.MegaGasTurbineController.ROTOR_COUNT;

import java.util.function.IntSupplier;
import java.util.function.Supplier;

import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.RichTooltip;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.screen.viewport.GuiContext;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.LongSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widget.sizer.Unit;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.cleanroommc.modularui.widgets.ToggleButton;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.xyp.gtneverreset.common.gui.modularui.MachineGuiTextures;
import com.xyp.gtneverreset.common.machine.multiblock.MegaGasTurbineController;

import gregtech.api.modularui2.GTGuiTextures;
import gregtech.api.modularui2.GTWidgetThemes;

public final class MegaGasTurbineGui extends GTNRMultiBlockBaseGui<MegaGasTurbineController> {

    private static final int EXTRA_HEIGHT = 29;
    private static final int HEADER_HEIGHT = 20;
    private static final int ROW_HEIGHT = 10;
    private static final int LIMIT_STEP = 10;
    private static final int WHITE = 0xFFFFFFFF;
    private static final int LABEL = 0xFFAAAAAA;
    private static final int AQUA = 0xFF52E8FF;
    private static final int GREEN = 0xFF70EB85;
    private static final int AMBER = 0xFFFFBD55;
    private static final int PURPLE = 0xFFD488FF;
    private static final int RED = 0xFFFF5555;
    private static final int YELLOW = 0xFFFFFF55;
    private static final int TRACK = 0xFF1E2026;
    private static final int BORDER = 0xFF4A4D55;
    private static final int BAR_LEFT = 52, BAR_WIDTH = 80, BAR_HEIGHT = 7;
    private static final int HIGH_LOAD_MARK = 90;
    private static final int[] BAND_WIDTHS = { 10, 15, 15, 15, 10, 15, 15, 15, 10 };
    private static final int GAUGE_WIDTH = java.util.Arrays.stream(BAND_WIDTHS)
        .sum();
    private static final int[] BAND_COLORS = { 0xFF4A1414, 0xFF7A3A14, 0xFF6B6020, 0xFF2E5A6B, 0xFF1F6B3A };
    private static final int[] DEVIATION_COLORS = { RED, 0xFFFFAA00, YELLOW, 0xFF55FFFF, 0xFF55FF55 };

    private final BooleanSyncValue upgraded, wireless;
    private final IntSyncValue rotors, speed, efficiency, durability, coil, gasRate, limit;
    private final LongSyncValue current, rated, capacity;
    private final StringSyncValue fuel;
    private String cachedFuelKey = "";
    private String cachedFuelLabel = "";

    public MegaGasTurbineGui(MegaGasTurbineController machine) {
        super(machine);
        withMachineModeIcons(GTGuiTextures.OVERLAY_SLOT_TURBINE, GTGuiTextures.OVERLAY_BUTTON_MACHINEMODE_ACCELERATOR);
        upgraded = new BooleanSyncValue(machine::isUpgraded);
        wireless = new BooleanSyncValue(machine::isWirelessOutput, machine::setWirelessOutput).allowC2S();
        rotors = new IntSyncValue(machine::getLoadedRotors);
        speed = new IntSyncValue(() -> 100 * machine.getRotorSpeed() / MAX_ROTOR_SPEED);
        current = new LongSyncValue(machine::getCurrentOutput);
        rated = new LongSyncValue(machine::getRatedOutput);
        efficiency = new IntSyncValue(machine::getFuelEfficiencyPercent);
        durability = new IntSyncValue(machine::getWeakestRotorPercent);
        coil = new IntSyncValue(machine::getCoilTier);
        gasRate = new IntSyncValue(machine::getGasLitresPerSecond);
        capacity = new LongSyncValue(machine::getDynamoCapacity);
        fuel = new StringSyncValue(machine::getFuelName);
        limit = new IntSyncValue(machine::getOutputLimitPercent, machine::setOutputLimitPercent).allowC2S();
    }

    @Override
    protected void registerSyncValues(PanelSyncManager sync) {
        super.registerSyncValues(sync);
        sync.syncValue("turbineUpgraded", upgraded);
        sync.syncValue("turbineWireless", wireless);
        sync.syncValue("turbineRotors", rotors);
        sync.syncValue("turbineSpeed", speed);
        sync.syncValue("turbineOutput", current);
        sync.syncValue("turbineRating", rated);
        sync.syncValue("turbineEfficiency", efficiency);
        sync.syncValue("turbineDurability", durability);
        sync.syncValue("turbineCoil", coil);
        sync.syncValue("turbineGasRate", gasRate);
        sync.syncValue("turbineFuel", fuel);
        sync.syncValue("turbineCapacity", capacity);
        sync.syncValue("turbineLimit", limit);
        sync.syncValue("startupCheck", new IntSyncValue(multiblock::getmStartUpCheck));
    }

    @Override
    protected int getBasePanelHeight() {
        return super.getBasePanelHeight() + EXTRA_HEIGHT;
    }

    @Override
    protected int getTerminalRowHeight() {
        return super.getTerminalRowHeight() + EXTRA_HEIGHT;
    }

    @Override
    protected ModularPanel getBasePanel(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        var panel = super.getBasePanel(data, sync, settings);
        return panel.topRel(0.5f, 7, 0.5f)
            .height(() -> getBasePanelHeight() - heightReduction(panel), Unit.Measure.PIXEL);
    }

    private int heightReduction(ModularPanel panel) {
        // Keep the title and player inventory visible when NEI takes both screen edges.
        return Math.max(0, getBasePanelHeight() + 14 + 2 * 22 - panel.getParentArea().height);
    }

    @Override
    protected Flow createTerminalRow(ModularPanel panel, PanelSyncManager sync) {
        return super.createTerminalRow(panel, sync)
            .height(() -> getTerminalRowHeight() - heightReduction(panel), Unit.Measure.PIXEL);
    }

    @Override
    protected ParentWidget<?> createTerminalParentWidget(ModularPanel panel, PanelSyncManager sync) {
        var startup = sync.findSyncHandler("startupCheck", IntSyncValue.class);
        var enabled = sync.findSyncHandler("powerSwitch", BooleanSyncValue.class);
        return new ParentWidget<>().width(getTerminalWidgetWidth())
            .fullHeight()
            .widgetTheme(GTWidgetThemes.BACKGROUND_TERMINAL)
            .child(
                new Widget<>().full()
                    .overlay((ctx, x, y, w, h, theme) -> GuiDraw.drawRect(x + 2, y + 2, w - 4, h - 4, 0xFF000000)))
            .child(
                new Widget<>().pos(4, 4)
                    .size(182, 14)
                    .overlay((ctx, x, y, w, h, theme) -> {
                        boolean running = baseMetaTileEntity.isActive() && multiblock.mMachine;
                        int color = running ? GREEN : !multiblock.mMachine ? RED : AMBER;
                        GuiDraw.drawRect(x, y, 49, 11, color);
                        String state = status(startup.getIntValue(), enabled.getBoolValue());
                        int stateWidth = Math.min(
                            43,
                            ctx.getFontRenderer()
                                .getStringWidth(state));
                        text(ctx, state, x + (49 - stateWidth) / 2, y + 2, 43, 0xFF091427, false);
                        if (multiblock.mMachine) {
                            // #tr gtnr.gui.mega_gas_turbine.tier
                            // # Tier %s
                            // # zh_CN 结构 %s 级
                            text(
                                ctx,
                                StatCollector.translateToLocalFormatted(
                                    "gtnr.gui.mega_gas_turbine.tier",
                                    upgraded.getBoolValue() ? 2 : 1),
                                x + 55,
                                y + 2,
                                49,
                                WHITE,
                                false);
                            // #tr gtnr.gui.mega_gas_turbine.coil
                            // # Coil T%s
                            // # zh_CN 线圈 T%s
                            text(
                                ctx,
                                StatCollector
                                    .translateToLocalFormatted("gtnr.gui.mega_gas_turbine.coil", coil.getIntValue()),
                                x + 105,
                                y + 2,
                                55,
                                LABEL,
                                true);
                        }
                        GuiDraw.drawRect(x, y + 13, w, 1, 0xFF2A2D35);
                    }))
            .child(
                MachineGuiTextures.LOGO.asWidget()
                    .pos(170, 2)
                    .size(14))
            .child(
                createTerminalTextWidget(sync, panel).pos(4, HEADER_HEIGHT)
                    .width(getTerminalWidgetWidth() - 4)
                    .height(
                        () -> getTerminalRowHeight() - heightReduction(panel) - HEADER_HEIGHT - 3,
                        Unit.Measure.PIXEL)
                    .collapseDisabledChild());
    }

    private String status(int startup, boolean enabled) {
        // #tr gtnr.gui.mega_gas_turbine.starting
        // # CHECK
        // # zh_CN 自检中
        if (startup > 0) return StatCollector.translateToLocal("gtnr.gui.mega_gas_turbine.starting");
        // #tr gtnr.gui.mega_gas_turbine.unformed
        // # UNFORMED
        // # zh_CN 未成型
        if (!multiblock.mMachine) return StatCollector.translateToLocal("gtnr.gui.mega_gas_turbine.unformed");
        // #tr gtnr.gui.mega_gas_turbine.online
        // # ONLINE
        // # zh_CN 发电中
        if (baseMetaTileEntity.isActive()) return StatCollector.translateToLocal("gtnr.gui.mega_gas_turbine.online");
        // #tr gtnr.gui.mega_gas_turbine.idle
        // # IDLE
        // # zh_CN 待机
        if (enabled) return StatCollector.translateToLocal("gtnr.gui.mega_gas_turbine.idle");
        // #tr gtnr.gui.mega_gas_turbine.off
        // # OFF
        // # zh_CN 已停机
        return StatCollector.translateToLocal("gtnr.gui.mega_gas_turbine.off");
    }

    @Override
    protected ListWidget<IWidget, ?> createTerminalTextWidget(PanelSyncManager sync, ModularPanel parent) {
        return new ListWidget<>().crossAxisAlignment(Alignment.CrossAxis.START)
            .child(createShutdownDurationWidget(sync))
            .child(createShutdownReasonWidget(sync))
            .child(createStructureErrorWidget(sync))
            .child(
                IKey.dynamic(
                    () -> multiblock.getCheckRecipeResult()
                        .getDisplayString())
                    .asWidget()
                    .color(AMBER)
                    .fullWidth()
                    .marginBottom(2)
                    .setEnabledIf(
                        w -> multiblock.mMachine && !baseMetaTileEntity.isActive()
                            && !multiblock.getCheckRecipeResult()
                                .wasSuccessful()
                            && !multiblock.getCheckRecipeResult()
                                .getDisplayString()
                                .isEmpty()))
            .child(deviationGauge())
            // #tr gtnr.gui.mega_gas_turbine.load
            // # Load
            // # zh_CN 负载
            .child(
                meter("gtnr.gui.mega_gas_turbine.load", this::loadPercent, Meter.LOAD)
                    // #tr gtnr.gui.mega_gas_turbine.load_marks
                    // # Yellow: power cap. Red: %s%% of rated output
                    // # zh_CN 黄线：设定的功率上限；红线：额定功率的 %s%%
                    .tooltipBuilder(t -> t.addLine(IKey.lang("gtnr.gui.mega_gas_turbine.load_marks", HIGH_LOAD_MARK))))
            // #tr gtnr.gui.mega_gas_turbine.speed
            // # Speed
            // # zh_CN 转速
            .child(meter("gtnr.gui.mega_gas_turbine.speed", speed::getIntValue, Meter.SPEED))
            // #tr gtnr.gui.mega_gas_turbine.durability
            // # Min. life
            // # zh_CN 最低耐久
            .child(meter("gtnr.gui.mega_gas_turbine.durability", durability::getIntValue, Meter.LIFE))
            // #tr gtnr.gui.mega_gas_turbine.rotors
            // # Rotors
            // # zh_CN 转子
            .child(readout("gtnr.gui.mega_gas_turbine.rotors", () -> rotors.getIntValue() + "/" + ROTOR_COUNT, WHITE))
            // #tr gtnr.gui.mega_gas_turbine.output
            // # Output
            // # zh_CN 当前输出
            .child(readout("gtnr.gui.mega_gas_turbine.output", () -> power(current), AQUA))
            // #tr gtnr.gui.mega_gas_turbine.rated
            // # Rated
            // # zh_CN 额定功率
            .child(readout("gtnr.gui.mega_gas_turbine.rated", () -> power(rated), WHITE))
            // #tr gtnr.gui.mega_gas_turbine.capacity
            // # Dynamos
            // # zh_CN 动力仓上限
            // #tr gtnr.gui.mega_gas_turbine.output_target
            // # Output
            // # zh_CN 供电方式
            // #tr gtnr.gui.mega_gas_turbine.wireless_grid
            // # Wireless Grid
            // # zh_CN 无线电网
            .child(
                readout(
                    () -> StatCollector.translateToLocal(
                        wireless.getBoolValue() ? "gtnr.gui.mega_gas_turbine.output_target"
                            : "gtnr.gui.mega_gas_turbine.capacity"),
                    () -> wireless.getBoolValue()
                        ? StatCollector.translateToLocal("gtnr.gui.mega_gas_turbine.wireless_grid")
                        : power(capacity),
                    () -> wireless.getBoolValue() ? PURPLE : WHITE))
            // #tr gtnr.gui.mega_gas_turbine.gas
            // # Gas
            // # zh_CN 燃气消耗
            .child(readout("gtnr.gui.mega_gas_turbine.gas", this::gasConsumption, AMBER))
            // #tr gtnr.gui.mega_gas_turbine.efficiency
            // # Fuel efficiency
            // # zh_CN 燃料效率
            .child(readout("gtnr.gui.mega_gas_turbine.efficiency", () -> efficiency.getIntValue() + "%", GREEN));
    }

    private int loadPercent() {
        return rated.getLongValue() <= 0 ? 0
            : (int) Math.clamp(100 * current.getLongValue() / rated.getLongValue(), 0, 100);
    }

    private static String power(LongSyncValue value) {
        return formatNumber(value.getLongValue()) + " EU/t";
    }

    private String gasConsumption() {
        String name = fuel.getStringValue();
        if (name == null || name.isEmpty()) return "0 L/s";
        if (!name.equals(cachedFuelKey)) {
            FluidStack gas = FluidRegistry.getFluidStack(name, 1);
            cachedFuelKey = name;
            cachedFuelLabel = gas == null ? name : gas.getLocalizedName();
        }
        return cachedFuelLabel + "  " + formatNumber(gasRate.getIntValue()) + " L/s";
    }

    private Widget<?> readout(String key, Supplier<String> value, int color) {
        return readout(() -> StatCollector.translateToLocal(key), value, () -> color);
    }

    private Widget<?> readout(Supplier<String> label, Supplier<String> value, IntSupplier color) {
        return row().overlay((ctx, x, y, w, h, theme) -> {
            text(ctx, label.get(), x, y + 1, 59, LABEL, false);
            text(ctx, value.get(), x + 62, y + 1, w - 62, color.getAsInt(), true);
        });
    }

    private Widget<?> deviationGauge() {
        return row().overlay((ctx, x, y, w, h, theme) -> {
            int delta = Math.clamp(loadPercent() - limit.getIntValue(), -100, 100);
            int left = x + 13;
            int marker = left + Math.round((delta + 100) * GAUGE_WIDTH / 200f);
            text(ctx, "Δ", x, y + 1, 10, WHITE, false);
            GuiDraw.drawRect(left - 1, y + 1, GAUGE_WIDTH + 2, BAR_HEIGHT, BORDER);
            int color = RED;
            for (int i = 0; i < BAND_WIDTHS.length; i++) {
                int band = Math.min(i, BAND_WIDTHS.length - 1 - i);
                GuiDraw.drawRect(left, y + 2, BAND_WIDTHS[i], BAR_HEIGHT - 2, BAND_COLORS[band]);
                if (left <= marker) color = DEVIATION_COLORS[band];
                left += BAND_WIDTHS[i];
            }
            GuiDraw.drawRect(marker - 2, y, 4, BAR_HEIGHT + 2, 0xFF000000);
            GuiDraw.drawRect(marker - 1, y, 2, BAR_HEIGHT + 2, WHITE);
            text(ctx, (delta > 0 ? "+" : "") + delta + "%", x + 138, y + 1, w - 138, color, true);
        })
            // #tr gtnr.gui.mega_gas_turbine.deviation
            // # Load minus power cap; centered white bar means on target
            // # zh_CN 当前负载与上限的差值，白条居中说明已跑满目标功率
            .tooltipBuilder(t -> t.addLine(IKey.lang("gtnr.gui.mega_gas_turbine.deviation")));
    }

    private Widget<?> meter(String key, IntSupplier amount, Meter meter) {
        return row().overlay((ctx, x, y, w, h, theme) -> {
            int value = Math.clamp(amount.getAsInt(), 0, 100);
            int left = x + BAR_LEFT + 1;
            int width = BAR_WIDTH - 2;
            Meter palette = meter.palette(value);
            text(ctx, StatCollector.translateToLocal(key), x, y + 1, BAR_LEFT - 2, LABEL, false);
            GuiDraw.drawRect(left - 1, y + 1, BAR_WIDTH, BAR_HEIGHT, BORDER);
            GuiDraw.drawRect(left, y + 2, width, BAR_HEIGHT - 2, TRACK);
            if (value > 0) GuiDraw.drawHorizontalGradientRect(
                left,
                y + 2,
                width * value / 100f,
                BAR_HEIGHT - 2,
                palette.start,
                palette.end);
            if (meter == Meter.LOAD) {
                drawTick(left, y, HIGH_LOAD_MARK, RED);
                drawTick(left, y, limit.getIntValue(), YELLOW);
            }
            text(ctx, value + "%", x + 136, y + 1, w - 136, palette.text, true);
        });
    }

    private static void drawTick(int left, int y, int percent, int color) {
        GuiDraw.drawRect(left + Math.round((BAR_WIDTH - 2) * percent / 100f), y, 1, BAR_HEIGHT + 2, color);
    }

    private Widget<?> row() {
        return new Widget<>().size(getTerminalWidgetWidth() - 10, ROW_HEIGHT)
            .setEnabledIf(w -> multiblock.mMachine);
    }

    private static void text(GuiContext context, String value, int x, int y, int width, int color, boolean alignRight) {
        int pixels = context.getFontRenderer()
            .getStringWidth(value);
        float scale = pixels <= width ? 1 : (float) width / pixels;
        GuiDraw.drawText(value, alignRight ? x + width - pixels * scale : x, y + (1 - scale) * 4, scale, color, false);
    }

    @Override
    protected Flow createLeftPanelGapRow(ModularPanel parent, PanelSyncManager sync) {
        return Flow.row()
            .leftRel(0)
            .mainAxisAlignment(Alignment.MainAxis.START)
            .coverChildrenWidth()
            .fullHeight()
            .crossAxisAlignment(Alignment.CrossAxis.CENTER)
            // #tr gtnr.gui.mega_gas_turbine.limit
            // # Limit
            // # zh_CN 功率上限
            .child(
                IKey.lang("gtnr.gui.mega_gas_turbine.limit")
                    .asWidget()
                    .color(0xFF262C40)
                    .marginRight(3))
            .child(limitButton(-LIMIT_STEP))
            .child(
                new Widget<>().size(33, 16)
                    .overlay((ctx, x, y, w, h, theme) -> {
                        GuiDraw.drawRect(x, y, w, h, BORDER);
                        GuiDraw.drawRect(x + 1, y + 1, w - 2, h - 2, 0xFF060B20);
                        String value = limit.getIntValue() + "%";
                        GuiDraw.drawText(
                            value,
                            x + (w - ctx.getFontRenderer()
                                .getStringWidth(value)) / 2,
                            y + 4,
                            1,
                            WHITE,
                            false);
                    }))
            .child(limitButton(LIMIT_STEP));
    }

    private ButtonWidget<?> limitButton(int step) {
        return new ButtonWidget<>().name(step < 0 ? "turbineLimitDown" : "turbineLimitUp")
            .size(15, 16)
            .overlay((ctx, x, y, w, h, theme) -> {
                int cx = x + w / 2;
                int cy = y + h / 2;
                GuiDraw.drawRect(cx - 3, cy - 1, 7, 3, 0xCC060B20);
                if (step > 0) GuiDraw.drawRect(cx - 1, cy - 3, 3, 7, 0xCC060B20);
                GuiDraw.drawRect(cx - 2, cy, 5, 1, WHITE);
                if (step > 0) GuiDraw.drawRect(cx, cy - 2, 1, 5, WHITE);
            })
            .onMousePressed(button -> {
                if (button != 0) return false;
                int next = Math.clamp(limit.getIntValue() + step, MIN_OUTPUT_LIMIT_PERCENT, MAX_OUTPUT_LIMIT_PERCENT);
                limit.setIntValue(next, true, true);
                return true;
            })
            .tooltipBuilder(t -> {
                // #tr gtnr.gui.mega_gas_turbine.limit_hint
                // # Power cap: %s%% to %s%% (step %s%%)
                // # zh_CN 调节功率上限（%s%%~%s%%，每次 ±%s%%）
                t.addLine(
                    IKey.lang(
                        "gtnr.gui.mega_gas_turbine.limit_hint",
                        MIN_OUTPUT_LIMIT_PERCENT,
                        MAX_OUTPUT_LIMIT_PERCENT,
                        LIMIT_STEP));
                // #tr gtnr.gui.mega_gas_turbine.limit_cycle
                // # Applies next second without losing speed
                // # zh_CN 下秒生效并按需耗气，不会掉转速
                t.addLine(IKey.lang("gtnr.gui.mega_gas_turbine.limit_cycle"));
            });
    }

    @Override
    protected Flow createRightPanelGapRow(ModularPanel parent, PanelSyncManager sync) {
        return Flow.row()
            .rightRel(0)
            .coverChildrenWidth()
            .fullHeight()
            .crossAxisAlignment(Alignment.CrossAxis.CENTER)
            .child(
                new Widget<>().size(44, 14)
                    .marginRight(3)
                    .overlay(
                        (ctx, x, y, w, h,
                            theme) -> text(ctx, multiblock.getMachineModeName(), x, y + 3, w, 0xFF202840, true)))
            .child(createModeSwitchButton(sync))
            .child(createMaintIssueHoverableTerminal(sync));
    }

    @Override
    protected Flow createButtonColumn(ModularPanel panel, PanelSyncManager sync) {
        return super.createButtonColumn(panel, sync).child(createWirelessOutputButton());
    }

    private ToggleButton createWirelessOutputButton() {
        return new ToggleButton().name("turbineWirelessOutput")
            .value(wireless)
            .overlay(false, GTGuiTextures.OVERLAY_BUTTON_WIRELESS_OFF)
            .overlay(true, GTGuiTextures.OVERLAY_BUTTON_WIRELESS_ON)
            .tooltipBuilder(t -> {
                // #tr gtnr.gui.mega_gas_turbine.wireless_on
                // # Direct wireless grid: ON
                // # zh_CN 直连无线电网：已开启
                // #tr gtnr.gui.mega_gas_turbine.wireless_off
                // # Direct wireless grid: OFF
                // # zh_CN 直连无线电网：已关闭
                t.addLine(
                    IKey.dynamic(
                        () -> StatCollector.translateToLocal(
                            wireless.getBoolValue() ? "gtnr.gui.mega_gas_turbine.wireless_on"
                                : "gtnr.gui.mega_gas_turbine.wireless_off")));
                // #tr gtnr.gui.mega_gas_turbine.wireless_hint
                // # Feeds EU straight into the owner's wireless grid, no dynamos needed
                // # zh_CN 发电直接进机主的无线电网，不用接动力仓也不受上限限制
                t.addLine(IKey.lang("gtnr.gui.mega_gas_turbine.wireless_hint"));
                // #tr gtnr.gui.mega_gas_turbine.wireless_speed
                // # Toggle anytime without losing speed
                // # zh_CN 随时可切，不会掉转速
                t.addLine(IKey.lang("gtnr.gui.mega_gas_turbine.wireless_speed"));
            });
    }

    @Override
    protected void createModeSwitchTooltip(RichTooltip tooltip) {
        // #tr gtnr.gui.mega_gas_turbine.mode_switch
        // # Switch mode (current: %s)
        // # zh_CN 切换档位（当前：%s）
        tooltip.addLine(
            IKey.dynamic(
                () -> StatCollector.translateToLocalFormatted(
                    "gtnr.gui.mega_gas_turbine.mode_switch",
                    multiblock.getMachineModeName())));
        // #tr gtnr.gui.mega_gas_turbine.mode_effect
        // # High speed: %sx power, %sx rotor wear
        // # zh_CN 高速档：%s 倍发电，%s 倍转子磨损
        tooltip.addLine(
            IKey.lang(
                "gtnr.gui.mega_gas_turbine.mode_effect",
                MegaGasTurbineController.HIGH_SPEED_OUTPUT,
                MegaGasTurbineController.HIGH_SPEED_WEAR));
        // #tr gtnr.gui.mega_gas_turbine.mode_reset
        // # Warning: switching resets rotor speed
        // # zh_CN 注意：切换档位会重置转速
        tooltip.addLine(
            IKey.lang("gtnr.gui.mega_gas_turbine.mode_reset")
                .color(AMBER));
    }

    private enum Meter {

        LOAD(0xFF1F4A7A, 0xFF7FE0FF, WHITE),
        SPEED(0xFF7A3A10, 0xFFFFA040, WHITE),
        LIFE(0xFF1F6B3A, 0xFF55DD55, 0xFF55FF55),
        WORN(0xFF6B6020, 0xFFE8DA50, YELLOW),
        CRITICAL(0xFF6E1A1A, RED, RED);

        private final int start, end, text;

        Meter(int start, int end, int text) {
            this.start = start;
            this.end = end;
            this.text = text;
        }

        private Meter palette(int percent) {
            if (this != LIFE || percent >= 75) return this;
            return percent >= 40 ? WORN : CRITICAL;
        }
    }
}
