package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;

import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.IPanelHandler;
import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.DynamicDrawable;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.drawable.Icon;
import com.cleanroommc.modularui.drawable.Rectangle;
import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.ObjectValue;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.LongSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widget.ScrollWidget;
import com.cleanroommc.modularui.widget.scroll.ScrollArea;
import com.cleanroommc.modularui.widget.scroll.VerticalScrollData;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.ItemDisplayWidget;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.xyp.gtneverreset.common.machine.multiblock.UniversalSteamMachineController;

import gregtech.api.GregTechAPI;
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.modularui2.GTGuiTextures;
import gregtech.api.modularui2.GTGuiThemes;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.common.gui.modularui.widget.SteamGaugeWidget;
import gregtech.common.modularui2.panel.GTPopUpPanel;

public final class UniversalSteamMachineGui extends CrossRecipeMultiblockGui<UniversalSteamMachineController> {

    private static final String MODE_PANEL = "steamModes";
    private static final int ROW_WIDTH = 142, ROW_HEIGHT = 22;
    private static final int VISIBLE_ROWS = 4, ROW_STEP = ROW_HEIGHT + 2;
    private static final IDrawable PRESS_SHADE = new Rectangle().color(0x38000000);
    private static final IDrawable PRESSED = IDrawable.of(GuiTextures.MC_BUTTON_PRESSED, PRESS_SHADE);
    private static final IDrawable HOVERED_PRESSED = IDrawable.of(GuiTextures.MC_BUTTON_HOVERED_PRESSED, PRESS_SHADE);
    private static final Map<RecipeMap<?>, MetaTileEntityIDs> CONTROLLERS = Map.ofEntries(
        Map.entry(RecipeMaps.hammerRecipes, MetaTileEntityIDs.IndustrialForgeHammer),
        Map.entry(RecipeMaps.compressorRecipes, MetaTileEntityIDs.INDUSTRIAL_COMPRESSOR_CONTROLLER),
        Map.entry(RecipeMaps.alloySmelterRecipes, MetaTileEntityIDs.Industrial_AlloySmelter),
        Map.entry(RecipeMaps.maceratorRecipes, MetaTileEntityIDs.MacerationStack),
        Map.entry(RecipeMaps.circuitAssemblerRecipes, MetaTileEntityIDs.CircuitAssemblyLine),
        Map.entry(RecipeMaps.mixerNonCellRecipes, MetaTileEntityIDs.IndustrialMixer),
        Map.entry(RecipeMaps.centrifugeNonCellRecipes, MetaTileEntityIDs.IndustrialCentrifuge),
        Map.entry(RecipeMaps.thermalCentrifugeRecipes, MetaTileEntityIDs.LargeThermalRefinery),
        Map.entry(RecipeMaps.chemicalBathRecipes, MetaTileEntityIDs.IndustrialChemicalBath),
        Map.entry(RecipeMaps.oreWasherRecipes, MetaTileEntityIDs.OreWashingPlant),
        Map.entry(RecipeMaps.furnaceRecipes, MetaTileEntityIDs.MULTI_SMELTER_CONTROLLER),
        Map.entry(RecipeMaps.extractorRecipes, MetaTileEntityIDs.INDUSTRIAL_EXTRACTOR_CONTROLLER),
        Map.entry(RecipeMaps.fluidExtractionRecipes, MetaTileEntityIDs.LARGE_FLUID_EXTRACTOR));

    private final List<ItemStack> icons;
    private final IntSyncValue stored, usage, running, capacity, limit;
    private final LongSyncValue required;

    public UniversalSteamMachineGui(UniversalSteamMachineController machine) {
        super(machine);
        icons = machine.getAvailableRecipeMaps()
            .stream()
            .map(map -> new ItemStack(GregTechAPI.sBlockMachines, 1, CONTROLLERS.get(map).ID))
            .toList();
        stored = new IntSyncValue(machine::getStoredSteam);
        usage = new IntSyncValue(machine::getSteamUsage);
        required = new LongSyncValue(machine::getRequiredSteam);
        running = new IntSyncValue(machine::getRunningParallels);
        capacity = new IntSyncValue(machine::getMaxParallelRecipes);
        limit = new IntSyncValue(
            machine::getParallelLimit,
            value -> { if (baseMetaTileEntity.isServerSide() && value >= 0) machine.setParallelLimit(value); })
                .allowC2S();
    }

    @Override
    protected boolean useNativeGTTheme() {
        return true;
    }

    @Override
    public ModularPanel build(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        var maxSteam = new IntSyncValue(multiblock::getSteamCapacity);
        sync.syncValue("maxSteam", maxSteam);
        return super.build(data, sync, settings).child(
            new SteamGaugeWidget(stored, maxSteam).name("steamGauge")
                .rightRel(1)
                .top(8)
                .setEnabledIf(widget -> maxSteam.getIntValue() > 0));
    }

    @Override
    protected void registerSyncValues(PanelSyncManager sync) {
        super.registerSyncValues(sync);
        sync.syncValue("steamStored", stored);
        sync.syncValue("steamUsage", usage);
        sync.syncValue("steamRequired", required);
        sync.syncValue("steamRunningParallels", running);
        sync.syncValue("steamParallelCapacity", capacity);
        sync.syncValue("steamParallelLimit", limit);
    }

    @Override
    protected ListWidget<IWidget, ?> createTerminalTextWidget(PanelSyncManager sync, ModularPanel parent) {
        var enabled = sync.findSyncHandler("powerSwitch", BooleanSyncValue.class);
        var steam = IKey.dynamic(
            () -> StatCollector.translateToLocalFormatted(
                // #tr gtnr.gui.universal_steam_machine.steam
                // # Steam %s L Usage %s L/t
                // # zh_CN 蒸汽 %s L 消耗 %s L/t
                "gtnr.gui.universal_steam_machine.steam",
                formatNumber(stored.getIntValue()),
                formatNumber(usage.getIntValue())));
        var parallels = IKey.dynamic(
            () -> StatCollector.translateToLocalFormatted(
                // #tr gtnr.gui.universal_steam_machine.parallels
                // # Parallels %s / %s
                // # zh_CN 运行并行 %s / %s
                "gtnr.gui.universal_steam_machine.parallels",
                formatNumber(running.getIntValue()),
                formatNumber(capacity.getIntValue())));
        var shortage = IKey.dynamic(
            () -> StatCollector.translateToLocalFormatted(
                // #tr gtnr.gui.universal_steam_machine.shortage
                // # Low steam, needs %s L/t
                // # zh_CN 蒸汽不足，需要 %s L/t
                "gtnr.gui.universal_steam_machine.shortage",
                formatNumber(required.getLongValue())));
        // Keep steam and parallels next to the mode, ahead of any scrollable output list.
        return super.createTerminalTextWidget(sync, parent).child(
            1,
            steam.asWidget()
                .name("steamStatus")
                .fullWidth()
                .color(0xFF55FFFF)
                .marginBottom(2))
            .child(
                2,
                parallels.asWidget()
                    .name("steamParallels")
                    .fullWidth()
                    .color(0xFFFFFFFF)
                    .marginBottom(2))
            .child(
                3,
                shortage.asWidget()
                    .name("steamShortage")
                    .fullWidth()
                    .color(0xFFFFBB55)
                    .marginBottom(2)
                    .setEnabledIf(
                        widget -> multiblock.mMachine && enabled.getBoolValue()
                            && usage.getIntValue() == 0
                            && required.getLongValue() > stored.getIntValue()));
    }

    @Override
    protected boolean shouldDisplayBatchMode() {
        return false;
    }

    @Override
    protected IWidget createModeSwitchButton(PanelSyncManager sync) {
        var mode = sync.findSyncHandler("machineMode", IntSyncValue.class);
        var popup = sync.syncedPanel(MODE_PANEL, true, (manager, handler) -> modePanel(mode, handler));
        var icon = new ObjectValue.Dynamic<>(
            ItemStack.class,
            () -> icons.get(Math.floorMod(mode.getIntValue(), icons.size())),
            value -> {});
        return new ButtonWidget<>().name("steamMode")
            .size(18)
            .child(
                controllerIcon().name("steamModeIcon")
                    .item(icon)
                    .disableThemeBackground(true)
                    .disableHoverBackground())
            .onMousePressed(button -> {
                if (button == 0) popup.openPanel();
                else if (button == 1) cycle(mode, -1);
                else return false;
                return true;
            })
            .onMouseScrolled((direction, amount) -> cycle(mode, -direction.modifier))
            .tooltipAutoUpdate(true)
            .tooltipBuilder(t -> {
                createModeSwitchTooltip(t);
                // #tr gtnr.gui.universal_steam_machine.select_hint
                // # Left-click to choose a recipe map, scroll to switch, or right-click for the previous mode.
                // # zh_CN 左键选择配方池，滚轮切换模式，右键切换至上一项。
                t.addLine(IKey.lang("gtnr.gui.universal_steam_machine.select_hint"));
            });
    }

    private boolean cycle(IntSyncValue mode, int step) {
        mode.setIntValue(Math.floorMod(mode.getIntValue() + step, icons.size()));
        return true;
    }

    private ModularPanel modePanel(IntSyncValue mode, IPanelHandler handler) {
        int rows = (icons.size() + 1) / 2;
        var scroll = new VerticalScrollData(false, 6) {

            @Override
            public boolean scrollTo(ScrollArea area, int offset) {
                // Keep whole rows visible when the scrollbar is dragged.
                return super.scrollTo(area, Math.round((float) offset / ROW_STEP) * ROW_STEP);
            }
        };
        scroll.setScrollSize(rows * ROW_STEP - 2);
        var grid = new ScrollWidget<>(scroll).name("steamModeGrid")
            .pos(6, 20)
            .size(2 * ROW_WIDTH + 14, VISIBLE_ROWS * ROW_STEP - 2)
            .showScrollShadows(false);
        var panel = new GTPopUpPanel(MODE_PANEL, true, true) {

            @Override
            public void onOpen(ModularScreen screen) {
                super.onOpen(screen);
                int firstRow = Math.min(rows - VISIBLE_ROWS, Math.max(0, mode.getIntValue() / 2 - 1));
                scroll.scrollTo(grid.getScrollArea(), firstRow * ROW_STEP);
            }

            @Override
            public boolean onMouseScroll(UpOrDown direction, int amount) {
                scroll.scrollBy(grid.getScrollArea(), -direction.modifier * ROW_STEP);
                return true;
            }
        }.themeOverride(GTGuiThemes.STANDARD.getId())
            .background(GTGuiTextures.BACKGROUND_POPUP_STANDARD)
            .size(2 * ROW_WIDTH + 26, 24 + VISIBLE_ROWS * ROW_STEP);
        panel.child(
            // #tr gtnr.gui.universal_steam_machine.choose
            // # Choose a recipe map
            // # zh_CN 选择配方池
            IKey.lang("gtnr.gui.universal_steam_machine.choose")
                .asWidget()
                .pos(7, 6)
                .color(0xFF404040));
        for (int index = 0; index < icons.size(); index++) {
            grid.child(modeButton(index, mode, handler).pos((index % 2) * (ROW_WIDTH + 4), (index / 2) * ROW_STEP));
        }
        return panel.child(grid);
    }

    private ButtonWidget<?> modeButton(int index, IntSyncValue mode, IPanelHandler handler) {
        var icon = icons.get(index);
        BooleanSupplier selected = () -> mode.getIntValue() == index;
        var label = IKey.lang(
            multiblock.getAvailableRecipeMaps()
                .get(index).unlocalizedName)
            .alignment(Alignment.CenterLeft)
            .color(() -> selected.getAsBoolean() ? 0xFF55FF55 : 0xFFFFFFFF)
            .shadow(true)
            .scale(0.9F);
        return new ButtonWidget<>().name("steamMode_" + index)
            .size(ROW_WIDTH, ROW_HEIGHT)
            .background(new DynamicDrawable(() -> selected.getAsBoolean() ? PRESSED : GuiTextures.MC_BUTTON))
            .hoverBackground(
                new DynamicDrawable(() -> selected.getAsBoolean() ? HOVERED_PRESSED : GuiTextures.MC_BUTTON_HOVERED))
            .overlay(
                new Icon(label).margin(25, 15, 1, 1),
                new Icon(
                    new DynamicDrawable(
                        () -> selected.getAsBoolean() ? GTGuiTextures.GREEN_CHECKMARK_11x9 : IDrawable.EMPTY))
                            .alignment(Alignment.CenterRight)
                            .size(11)
                            .marginRight(3))
            .child(
                controllerIcon().name("steamIcon_" + index)
                    .item(icon)
                    .pos(3, 2)
                    .background(GTGuiTextures.SLOT_ITEM_STANDARD)
                    .disableHoverBackground())
            .onMousePressed(button -> {
                if (button != 0) return false;
                if (!selected.getAsBoolean()) mode.setIntValue(index);
                handler.closePanel();
                return true;
            })
            .tooltipBuilder(t -> t.addLine(IKey.str(icon.getDisplayName())));
    }

    private static ItemDisplayWidget controllerIcon() {
        return new ItemDisplayWidget() {

            @Override
            public boolean canHover() {
                return false;
            }
        };
    }

    @Override
    protected Flow createRightPanelGapRow(ModularPanel parent, PanelSyncManager sync) {
        return Flow.row()
            .coverChildrenWidth()
            .fullHeight()
            .crossAxisAlignment(Alignment.CrossAxis.CENTER)
            .childPadding(4)
            .child(
                // #tr gtnr.gui.universal_steam_machine.limit
                // # Limit
                // # zh_CN 并行上限
                IKey.lang("gtnr.gui.universal_steam_machine.limit")
                    .asWidget()
                    .color(0xFF202020))
            .child(
                new TextFieldWidget().name("steamParallelLimit")
                    .value(limit)
                    .numbersInt(0, Integer.MAX_VALUE)
                    .setTextAlignment(Alignment.Center)
                    .size(68, 16)
                    // #tr gtnr.gui.universal_steam_machine.limit_hint
                    // # Parallel limit for the next cycle. Enter 0 for automatic control.
                    // # zh_CN 限制下一轮的并行数。输入 0 自动分配并行。
                    .tooltipBuilder(t -> t.addLine(IKey.lang("gtnr.gui.universal_steam_machine.limit_hint"))));
    }
}
