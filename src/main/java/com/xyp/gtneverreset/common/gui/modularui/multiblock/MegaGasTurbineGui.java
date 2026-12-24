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

    private final BooleanSyncValue upgraded;
    private final IntSyncValue rotors, speed, efficiency, durability, coil, gasRate, limit;
    private final LongSyncValue current, rated, capacity;
    private final StringSyncValue fuel;

    public MegaGasTurbineGui(MegaGasTurbineController machine) {
        super(machine);
        withMachineModeIcons(GTGuiTextures.OVERLAY_SLOT_TURBINE, GTGuiTextures.OVERLAY_BUTTON_MACHINEMODE_ACCELERATOR);
        upgraded = new BooleanSyncValue(machine::isUpgraded);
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
                                .getDisplayString()
                                .isEmpty()))
            .child(deviationGauge())
            // #tr gtnr.gui.mega_gas_turbine.load
            // # Load
            // # zh_CN 负载
            .child(
                meter("gtnr.gui.mega_gas_turbine.load", this::loadPercent, Meter.LOAD)
                    // #tr gtnr.gui.mega_gas_turbine.load_marks
                    // # Yellow marks the output limit. Red marks %s%% of rated output.
                    // # zh_CN 黄线为设定上限，红线标记额定功率的 %s%%。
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
            .child(readout("gtnr.gui.mega_gas_turbine.capacity", () -> power(capacity), WHITE))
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
        return rated.getLongValue() <= 0 ? 0 : (int) (100 * current.getLongValue() / rated.getLongValue());
    }

    private static String power(LongSyncValue value) {
        return formatNumber(value.getLongValue()) + " EU/t";
    }

    private String gasConsumption() {
        String name = fuel.getStringValue();
        if (name == null || name.isEmpty()) return "0 L/s";
        FluidStack gas = FluidRegistry.getFluidStack(name, 1);
        return (gas == null ? name : gas.getLocalizedName()) + "  " + formatNumber(gasRate.getIntValue()) + " L/s";
    }

    private Widget<?> readout(String key, Supplier<String> value, int color) {
        return row().overlay((ctx, x, y, w, h, theme) -> {
            text(ctx, StatCollector.translateToLocal(key), x, y + 1, 59, LABEL, false);
            text(ctx, value.get(), x + 62, y + 1, w - 62, color, true);
        });
    }

    private Widget<?> deviationGauge() {
        return row().overlay((ctx, x, y, w, h, theme) -> {
            int delta = loadPercent() - limit.getIntValue();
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
            // # Load minus output limit. The white pointer is centered at the target.
            // # zh_CN 当前负载减去设定上限。白色游标居中表示已达目标。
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
            .overlay(
                IKey.str(step < 0 ? "-" : "+")
                    .color(WHITE))
            .onMousePressed(button -> {
                if (button != 0) return false;
                int next = Math.clamp(limit.getIntValue() + step, MIN_OUTPUT_LIMIT_PERCENT, MAX_OUTPUT_LIMIT_PERCENT);
                limit.setIntValue(next, true, true);
                return true;
            })
            .tooltipBuilder(t -> {
                // #tr gtnr.gui.mega_gas_turbine.limit_hint
                // # Output limit %s%% to %s%%, in steps of %s%%
                // # zh_CN 功率上限 %s%% 至 %s%%，每次调整 %s%%
                t.addLine(
                    IKey.lang(
                        "gtnr.gui.mega_gas_turbine.limit_hint",
                        MIN_OUTPUT_LIMIT_PERCENT,
                        MAX_OUTPUT_LIMIT_PERCENT,
                        LIMIT_STEP));
                // #tr gtnr.gui.mega_gas_turbine.limit_cycle
                // # Takes effect next fuel cycle without resetting speed
                // # zh_CN 下一轮燃料结算时生效，转速不归零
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
                new Widget<>().size(37, 14)
                    .marginRight(3)
                    .overlay(
                        (ctx, x, y, w, h,
                            theme) -> text(ctx, multiblock.getMachineModeName(), x, y + 3, w, 0xFF202840, true)))
            .child(createModeSwitchButton(sync))
            .child(createMaintIssueHoverableTerminal(sync));
    }

    @Override
    protected void createModeSwitchTooltip(RichTooltip tooltip) {
        // #tr gtnr.gui.mega_gas_turbine.mode_switch
        // # Switch modes (current: %s)
        // # zh_CN 点击切换模式（当前为%s）
        tooltip.addLine(
            IKey.dynamic(
                () -> StatCollector.translateToLocalFormatted(
                    "gtnr.gui.mega_gas_turbine.mode_switch",
                    multiblock.getMachineModeName())));
        // #tr gtnr.gui.mega_gas_turbine.mode_effect
        // # High speed multiplies output by %s and rotor wear by %s
        // # zh_CN 高速档功率为普通档的 %s 倍，转子磨损为 %s 倍
        tooltip.addLine(
            IKey.lang(
                "gtnr.gui.mega_gas_turbine.mode_effect",
                MegaGasTurbineController.HIGH_SPEED_OUTPUT,
                MegaGasTurbineController.HIGH_SPEED_WEAR));
        // #tr gtnr.gui.mega_gas_turbine.mode_reset
        // # Switching modes resets rotor speed
        // # zh_CN 切换模式会使转速归零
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
