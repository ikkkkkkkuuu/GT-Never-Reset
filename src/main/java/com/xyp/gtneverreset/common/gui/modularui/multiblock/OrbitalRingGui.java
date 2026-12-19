package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.DynamicDrawable;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.drawable.ItemDrawable;
import com.cleanroommc.modularui.drawable.Rectangle;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.network.NetworkUtils;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.utils.item.IItemHandlerModifiable;
import com.cleanroommc.modularui.utils.item.ItemStackHandler;
import com.cleanroommc.modularui.value.DoubleValue;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.GenericListSyncHandler;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.InteractionSyncHandler;
import com.cleanroommc.modularui.value.sync.LongSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.PageButton;
import com.cleanroommc.modularui.widgets.PagedWidget;
import com.cleanroommc.modularui.widgets.SliderWidget;
import com.cleanroommc.modularui.widgets.SlotGroupWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.cleanroommc.modularui.widgets.ToggleButton;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.cleanroommc.modularui.widgets.slot.ModularSlot;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.gui.recipe.OrbitalPackingFrontend;
import com.xyp.gtneverreset.common.machine.multiblock.OrbitalRingController;
import com.xyp.gtneverreset.common.machine.multiblock.OrbitalRingController.Operation;
import com.xyp.gtneverreset.common.machine.orbital.MachinePackage;
import com.xyp.gtneverreset.common.machine.orbital.OrbitalMachineRack.ModulePerformance;
import com.xyp.gtneverreset.common.machine.orbital.OrbitalPackingInventory;
import com.xyp.gtneverreset.common.machine.orbital.OrbitalPackingInventory.Result;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PlatinumProcessingRecipes;
import com.xyp.gtneverreset.loader.ItemLoader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.modularui2.GTGuiTextures;
import gregtech.api.modularui2.GTWidgetThemes;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipe;
import gregtech.common.modularui2.factory.GTBaseGuiBuilder;

public final class OrbitalRingGui extends CrossRecipeMultiblockGui<OrbitalRingController> {

    private static final int WIDTH = 472, HEIGHT = 300, ROWS = 5;
    private static final int TEXT = 0xffe5f4ff, MUTED = 0xff95aec9, GOLD = 0xffffc979, CYAN = 0xff6ce8ee,
        ERROR = 0xffff9480;
    private static final int INK = 0xff303030, SELECTED = 0xff113c68, WARNING = 0xff9d1616;
    private static final UITexture SLOT = GTGuiTextures.SLOT_ITEM_STANDARD;
    private static final UITexture BUTTON = GTGuiTextures.BUTTON_STANDARD;
    private static final UITexture PRESSED = GTGuiTextures.BUTTON_STANDARD_PRESSED;
    private static final UITexture PLANET = UITexture.fullImage(GTNeverReset.MODID, "gui/orbital/planet");
    private static final int MODULE_TAB = 1, MODULE_COLUMNS = 6, PAGE_SIZE = MODULE_COLUMNS * 3;
    private static final int BILL_TAB = 4;
    private static final String MODULES = "orbitalModuleSlots";
    private static final String MATERIALS = "orbitalMaterials";
    private final PagedWidget.Controller tabs = new PagedWidget.Controller();
    private final int[] offsets = new int[5];
    private final ChannelEditor channels = new ChannelEditor();
    private int setting = 1;
    private boolean viewingModules;
    private int modulePage;
    private BooleanSyncValue moduleTab, locked;
    private GenericListSyncHandler<ModulePerformance> performance;
    private IntSyncValue pageNumber, pageCount, installedCount;
    private IntSyncValue prepared;
    private Result feedback = Result.OK;
    private GenericListSyncHandler<ItemStack> materials;
    private GenericListSyncHandler<String> maps;
    private IntSyncValue settingValue, settingLimit, result, running, stations, count;
    private LongSyncValue power, wirelessVoltage;
    private List<RecipeMap<?>> lastMaps;
    private List<String> poolNames = List.of();

    public OrbitalRingGui(OrbitalRingController machine) {
        super(machine);
    }

    @Override
    protected int getBasePanelWidth() {
        return WIDTH;
    }

    @Override
    protected int getBasePanelHeight() {
        return HEIGHT;
    }

    @Override
    protected ModularPanel getBasePanel(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        return new GTBaseGuiBuilder(multiblock, data, sync, settings).setWidth(WIDTH)
            .setHeight(HEIGHT)
            .doesAddTitle(false)
            .doesAddGregTechLogo(false)
            .doesBindPlayerInventory(false)
            .build()
            .background(
                GTGuiTextures.BACKGROUND_STANDARD.asIcon()
                    .size(418, HEIGHT)
                    .alignment(Alignment.CenterLeft))
            .disableHoverBackground();
    }

    @Override
    protected void registerSyncValues(PanelSyncManager sync) {
        super.registerSyncValues(sync);
        sync.registerSlotGroup(MATERIALS, 6);
        sync.syncValue("orbitalSettingLimit", settingLimit = new IntSyncValue(() -> {
            var plan = multiblock.preview(setting, channels.selection());
            return plan == null ? 1 : plan.settingLimit();
        }));
        sync.syncValue(
            "orbitalSetting",
            settingValue = new IntSyncValue(
                () -> MachinePackage.sealed(preparedModule()) ? MachinePackage.size(preparedModule()) : setting));
        channels.register(sync);
        sync.registerSlotGroup(MODULES, MODULE_COLUMNS);
        sync.syncValue(
            "orbitalModuleTab",
            moduleTab = new BooleanSyncValue(() -> viewingModules, v -> viewingModules = v).allowC2S());
        sync.syncValue("orbitalModulePage", pageNumber = new IntSyncValue(() -> modulePage));
        sync.syncValue(
            "orbitalModulePages",
            pageCount = new IntSyncValue(() -> Math.max(lastModulePage(), modulePage) + 1));
        performance = new GenericListSyncHandler<>(
            this::visiblePerformance,
            ignored -> {},
            buf -> new ModulePerformance(
                buf.readInt(),
                buf.readInt(),
                buf.readDouble(),
                buf.readDouble(),
                buf.readBoolean(),
                buf.readInt(),
                buf.readInt(),
                buf.readBoolean()),
            (buf, value) -> {
                buf.writeInt(value.minParallel())
                    .writeInt(value.maxParallel())
                    .writeDouble(value.speed())
                    .writeDouble(value.energy())
                    .writeBoolean(value.perfect())
                    .writeInt(value.minHeat())
                    .writeInt(value.maxHeat())
                    .writeBoolean(value.furnace());
            },
            ModulePerformance::equals,
            value -> value);
        sync.syncValue("orbitalPerformance", performance);
        sync.syncValue("orbitalLocked", locked = new BooleanSyncValue(multiblock::modulesLocked));
        sync.syncValue("orbitalResult", result = new IntSyncValue(() -> feedback.ordinal()));
        sync.syncValue("orbitalVoltage", wirelessVoltage = new LongSyncValue(multiblock::getMaxInputVoltage));
        sync.syncValue("orbitalPower", power = new LongSyncValue(multiblock::currentConsumption));
        sync.syncValue("orbitalRunning", running = new IntSyncValue(multiblock::getRunningRecipeThreads));
        sync.syncValue("orbitalStations", stations = new IntSyncValue(multiblock::getMaxRecipeThreads));
        sync.syncValue("orbitalPrepared", prepared = new IntSyncValue(() -> {
            var output = multiblock.bench()
                .getStackInSlot(OrbitalPackingInventory.OUTPUT);
            if (MachinePackage.sealed(output)) return MachinePackage.quantity(output);
            var carrier = multiblock.getControllerSlot();
            return MachinePackage.sealed(carrier) ? -MachinePackage.quantity(carrier) : 0;
        }));
        sync.syncValue("orbitalBatch", count = new IntSyncValue(() -> {
            var stack = multiblock.bench()
                .getStackInSlot(OrbitalPackingInventory.MACHINE);
            if (MachinePackage.sealed(preparedModule())) return MachinePackage.quantity(preparedModule());
            if (stack == null) return 0;
            return multiblock.preview(setting, channels.selection()) == null ? -1 : stack.stackSize;
        }));
        sync.syncValue("orbitalModules", installedCount = new IntSyncValue(multiblock::installedCount));
        sync.syncValue(
            "orbitalBill",
            materials = stacks(() -> multiblock.requiredMaterials(setting, channels.selection())));
        sync.syncValue(
            "orbitalTypes",
            maps = GenericListSyncHandler.<String>builder()
                .getter(this::poolNames)
                .serializer(NetworkUtils::writeStringSafe)
                .deserializer(NetworkUtils::readStringSafe)
                .build());
    }

    private ItemStack preparedModule() {
        var output = multiblock.bench()
            .getStackInSlot(OrbitalPackingInventory.OUTPUT);
        return MachinePackage.sealed(output) ? output : multiblock.getControllerSlot();
    }

    private List<String> poolNames() {
        var available = multiblock.getAvailableRecipeMaps();
        if (lastMaps != available) {
            lastMaps = available;
            poolNames = available.stream()
                .filter(map -> map != GTNRRecipeMaps.ORBITAL_LINES)
                .map(map -> map.unlocalizedName)
                .toList();
        }
        return poolNames;
    }

    private static GenericListSyncHandler<ItemStack> stacks(Supplier<List<ItemStack>> getter) {
        return new GenericListSyncHandler<>(
            getter,
            ignored -> {},
            GTNRMultiBlockBaseGui::readRecipeOutputItem,
            GTNRMultiBlockBaseGui::writeRecipeOutputItem,
            ItemStack::areItemStacksEqual,
            ItemStack::copy);
    }

    @Override
    public Flow createMainColumn(ModularPanel panel, PanelSyncManager sync) {
        ParentWidget<?> main = new ParentWidget<>().size(WIDTH, HEIGHT);
        main.child(
            GTGuiTextures.PICTURE_GT_LOGO_STANDARD.asWidget()
                .pos(11, 8)
                .size(18));
        main.child(label(() -> tr("gtnr.machine.orbital_ring.name"), 34, 10, 102, INK).scale(1f));
        // #tr gtnr.orbital.wireless
        // # Wireless %s
        // # zh_CN 无线 %s
        // #tr gtnr.orbital.wireless_hint
        // # Powered by the owner's wireless grid; new jobs pick the highest affordable voltage tier
        // # zh_CN 由主机所有者的无线电网供电，新任务自动按当前余额选用最高可用电压档
        main.child(label(() -> {
            long v = wirelessVoltage.getLongValue();
            return tr(
                "gtnr.orbital.wireless",
                v > 0 ? gregtech.api.enums.GTValues.VN[gregtech.api.util.GTUtility.getTier(v)] : "—");
        }, 138, 10, 56, SELECTED).scale(.88f)
            .tooltip(t -> t.addLine(IKey.lang("gtnr.orbital.wireless_hint"))));
        main.child(
            label(() -> currentPower(power.getLongValue()), 194, 10, 82, INK).scale(.88f)
                .textAlign(Alignment.CenterRight));
        main.child(
            createVoidExcessButton(sync).size(18)
                .pos(280, 8));
        main.child(
            createInputSeparationButton(sync).size(18)
                .pos(300, 8));
        main.child(
            createBatchModeButton(sync).size(18)
                .pos(320, 8));
        if (multiblock.canBeMuffled()) main.child(
            createMuffleButton().size(18)
                .right(WIDTH - 358)
                .top(8));
        main.child(
            ((ToggleButton) createStructureUpdateButton(sync)).size(18)
                .pos(366, 8));
        main.child(
            createPowerSwitchButton().name("orbitalPowerButton")
                .size(18)
                .pos(388, 8));
        main.child(
            new ParentWidget<>().pos(7, 31)
                .size(404, 151)
                .widgetTheme(GTWidgetThemes.BACKGROUND_TERMINAL));
        var pages = new PagedWidget<>().controller(tabs)
            .name("orbitalPages")
            .pos(12, 37)
            .size(394, 140);
        pages.addPage(overview(panel, sync));
        pages.onPageChange(index -> { if (sync.isClient()) moduleTab.setBoolValue(index == MODULE_TAB, true, true); });
        pages.addPage(modulePage(baseMetaTileEntity.isClientSide()));
        pages.addPage(poolPage());
        pages.addPage(linePage(baseMetaTileEntity.isClientSide()));
        pages.addPage(billPage());
        main.child(pages);
        // #tr gtnr.orbital.overview
        // # Status
        // # zh_CN 运行信息
        main.child(tab(0, "gtnr.orbital.overview"));
        // #tr gtnr.orbital.modules
        // # Modules
        // # zh_CN 结构模组
        main.child(tab(MODULE_TAB, "gtnr.orbital.modules"));
        // #tr gtnr.orbital.pools
        // # Recipes
        // # zh_CN 配方池
        main.child(tab(2, "gtnr.orbital.pools"));
        // #tr gtnr.orbital.lines
        // # Lines
        // # zh_CN 预设产线
        main.child(tab(3, "gtnr.orbital.lines"));
        // #tr gtnr.orbital.bill
        // # Materials
        // # zh_CN 装料清单
        main.child(tab(BILL_TAB, "gtnr.orbital.bill"));
        main.child(
            new ParentWidget<>().pos(8, 184)
                .size(178, 108)
                .background(GTGuiTextures.BACKGROUND_STANDARD));
        main.child(
            new ParentWidget<>().pos(189, 184)
                .size(221, 108)
                .background(GTGuiTextures.BACKGROUND_STANDARD));
        // #tr gtnr.orbital.inventory
        // # Inventory
        // # zh_CN 玩家背包
        main.child(label(() -> tr("gtnr.orbital.inventory"), 16, 189, 145, INK));
        main.child(
            SlotGroupWidget.playerInventory((i, slot) -> slot.background(SLOT))
                .pos(16, 209));
        workspace(main);
        return Flow.column()
            .size(WIDTH, HEIGHT)
            .child(main);
    }

    private PageButton tab(int index, String key) {
        IDrawable icon = switch (index) {
            case 0 -> new ItemDrawable(GTNRItemList.OrbitalRing.get(1));
            case 1 -> new ItemDrawable(ItemLoader.sealedMachine);
            case 2 -> new ItemDrawable(ItemList.Tool_DataStick.get(1));
            case 3 -> new ItemDrawable(ItemList.Machine_Multi_Assemblyline.get(1));
            default -> new ItemDrawable(Items.book);
        };
        IDrawable title = IKey.lang(key)
            .color(() -> tabs.isInitialised() && tabs.getActivePageIndex() == index ? SELECTED : INK)
            .scale(0.9f)
            .alignment(Alignment.Center);
        return new PageButton(index, tabs).name("orbitalTab" + index)
            .pos(414, 31 + 46 * index)
            .size(55, 43)
            .background(true, panelTab(true))
            .background(false, panelTab(false))
            .disableHoverBackground()
            .overlay((context, x, y, w, h, theme) -> {
                icon.draw(context, x + 19, y + 5, 18, 18, theme);
                title.draw(context, x + 2, y + 25, w - 4, 12, theme);
            })
            .disableHoverOverlay();
    }

    private ParentWidget<?> overview(ModularPanel panel, PanelSyncManager sync) {
        var body = page();
        body.child(
            PLANET.asWidget()
                .pos(3, 2)
                .size(153, 107));
        body.child(
            new Rectangle().color(0xff555565)
                .asWidget()
                .size(1, 128)
                .pos(161, 5));
        // #tr gtnr.orbital.stations
        // # Machines
        // # zh_CN 已装机器
        body.child(label(() -> tr("gtnr.orbital.stations"), 6, 110, 69, MUTED).textAlign(Alignment.Center));
        body.child(label(() -> String.valueOf(stations.getIntValue()), 6, 123, 69, CYAN).textAlign(Alignment.Center));
        body.child(label(() -> tr("gtnr.orbital.pools"), 81, 110, 69, MUTED).textAlign(Alignment.Center));
        body.child(
            label(
                () -> String.valueOf(
                    maps.getValue()
                        .size()),
                81,
                123,
                69,
                GOLD).textAlign(Alignment.Center));
        // #tr gtnr.orbital.running
        // # Active jobs %s
        // # zh_CN 运行任务 %s
        body.child(label(() -> tr("gtnr.orbital.running", running.getIntValue()), 171, 3, 116, CYAN));
        body.child(
            label(() -> tr("gtnr.orbital.modules") + "  " + installedCount.getIntValue(), 285, 3, 100, GOLD)
                .textAlign(Alignment.CenterRight));
        body.child(
            super.createTerminalTextWidget(sync, panel).pos(171, 21)
                .size(217, 114)
                .showScrollShadows(false));
        return body;
    }

    private ParentWidget<?> modulePage(boolean client) {
        var body = page();
        // #tr gtnr.orbital.module_hint
        // # One sealed module per slot. Click to remove when idle.
        // # zh_CN 每格放 1 个已封装模组，空闲时点击即可取出
        // #tr gtnr.orbital.busy
        // # Jobs running: you can add modules; remove after all outputs finish.
        // # zh_CN 任务运行中，可继续安装，全部完成并输出完毕后可取出
        body.child(
            label(() -> tr(locked.getBoolValue() ? "gtnr.orbital.busy" : "gtnr.orbital.module_hint"), 5, 0, 384, MUTED)
                .color(() -> locked.getBoolValue() ? GOLD : MUTED)
                .textAlign(Alignment.Center));
        IItemHandlerModifiable inventory = client ? new ItemStackHandler(PAGE_SIZE) : new ModuleWindow();
        for (int i = 0; i < PAGE_SIZE; i++) {
            int x = 2 + i % MODULE_COLUMNS * 65, y = 16 + i / MODULE_COLUMNS * 34;
            ModuleSlot slot = new ModuleSlot(inventory, i, client);
            body.child(
                new ItemSlot().name("orbitalModule" + i)
                    .slot(slot)
                    .pos(x + 23, y)
                    .size(18)
                    .background(SLOT));
            body.child(label(slot::quantityLabel, x + 42, y + 2, 22, GOLD).scale(.75f));
            body.child(
                new Widget<>().pos(x + 1, y + 19)
                    .size(62, 13)
                    .background(BUTTON)
                    .overlay((context, left, top, width, height, theme) -> {
                        String name = slot.machineName();
                        var font = context.getFontRenderer();
                        int limit = (int) ((width - 4) / .8f);
                        if (font.getStringWidth(name) > limit)
                            name = font.trimStringToWidth(name, limit - font.getStringWidth("…")) + "…";
                        IKey.str(name)
                            .alignment(Alignment.Center)
                            .color(INK)
                            .scale(.8f)
                            .draw(context, left, top, width, height, theme);
                    })
                    .tooltipDynamic(slot::details)
                    .tooltipAutoUpdate(true));
        }
        body.child(
            serverButton("<", 5, 119, 21, () -> modulePage = Math.max(0, modulePage - 1)).name("orbitalModulePrev"));
        body.child(
            serverButton(">", 368, 119, 21, () -> modulePage = Math.min(lastModulePage(), modulePage + 1))
                .name("orbitalModuleNext"));
        body.child(
            label(() -> (pageNumber.getIntValue() + 1) + " / " + pageCount.getIntValue(), 126, 121, 142, CYAN)
                .textAlign(Alignment.Center));
        return body;
    }

    private List<ModulePerformance> visiblePerformance() {
        if (!viewingModules) return List.of();
        List<ModulePerformance> page = new ArrayList<>(PAGE_SIZE);
        long supply = multiblock.getMaxInputVoltage();
        for (int slot = modulePage * PAGE_SIZE; slot < (modulePage + 1) * PAGE_SIZE
            && slot < multiblock.moduleSlotExtent(); slot++) {
            page.add(multiblock.modulePerformance(slot, supply));
        }
        return page;
    }

    private int lastModulePage() {
        return multiblock.moduleSlotExtent() / PAGE_SIZE;
    }

    private ParentWidget<?> poolPage() {
        var body = page();
        // #tr gtnr.orbital.pool_hint
        // # Cross-recipe ME patterns use the recipe type recorded from NEI
        // # zh_CN 从 NEI 直接编码的跨配方样板会自动按对应配方池下单
        body.child(label(() -> tr("gtnr.orbital.pool_hint"), 6, 3, 382, CYAN));
        for (int row = 0; row < 12; row++) {
            int i = row;
            int left = 5 + 193 * (row / 6), top = 20 + 16 * (row % 6);
            body.child(label(() -> {
                int index = offsets[2] + i;
                if (index >= maps.getValue()
                    .size()) return "";
                return poolLabel(
                    maps.getValue()
                        .get(index));
            }, left, top, 190, row % 2 == 0 ? TEXT : MUTED).scale(0.86f));
        }
        // #tr gtnr.orbital.empty
        // # No modules installed
        // # zh_CN 尚未安装结构模组
        body.child(
            label(() -> tr("gtnr.orbital.empty"), 5, 60, 384, MUTED).textAlign(Alignment.Center)
                .setEnabledIf(
                    widget -> maps.getValue()
                        .isEmpty()));
        pager(
            body,
            2,
            12,
            () -> maps.getValue()
                .size());
        return body;
    }

    private ParentWidget<?> linePage(boolean client) {
        var body = page();
        var lines = new LineBrowser(client);
        // #tr gtnr.orbital.line_search
        // # Search lines, inputs or outputs
        // # zh_CN 搜索产线、原料或产物
        body.child(
            new TextFieldWidget().name("orbitalLineSearch")
                .value(lines.search)
                .setMaxLength(96)
                .autoUpdateOnChange(true)
                .hintText(tr("gtnr.orbital.line_search"))
                .pos(5, 0)
                .size(164, 17));
        // #tr gtnr.orbital.line_hint
        // # Ready / required maps on the right · hover a line for details
        // # zh_CN 右侧为 已就绪 / 所需配方池 · 悬停产线查看详情
        body.child(
            label(() -> tr("gtnr.orbital.line_hint"), 173, 2, 213, MUTED).scale(.76f)
                .textAlign(Alignment.CenterRight));
        for (int row = 0; row < 6; row++) {
            int i = row;
            int y = 21 + row * 16;
            body.child(
                new Widget<>().pos(7, y)
                    .size(229, 14)
                    .overlay((context, x, top, width, height, theme) -> {
                        var line = lines.row(i);
                        if (line == null) return;
                        var font = context.getFontRenderer();
                        int limit = (int) (width / .9f);
                        String name = line.name();
                        if (font.getStringWidth(name) > limit)
                            name = font.trimStringToWidth(name, limit - font.getStringWidth("…")) + "…";
                        IKey.str(name)
                            .color(TEXT)
                            .scale(.9f)
                            .alignment(Alignment.CenterLeft)
                            .draw(context, x, top, width, height, theme);
                    })
                    .tooltipDynamic(tooltip -> {
                        var line = lines.row(i);
                        if (line == null) return;
                        tooltip.addLine(line.name());
                        tooltip.addLine(String.format("%,d EU/t", line.eut()));
                        for (String type : line.pools()) tooltip.addLine(
                            IKey.str(poolLabel(type))
                                .color(
                                    maps.getValue()
                                        .contains(type) ? CYAN : ERROR));
                    })
                    .tooltipAutoUpdate(true));
            body.child(label(() -> {
                var line = lines.row(i);
                return line == null ? "" : currentPower(line.eut());
            }, 237, y, 85, MUTED).scale(.85f)
                .textAlign(Alignment.CenterRight));
            body.child(label(() -> {
                var line = lines.row(i);
                if (line == null) return "";
                long present = line.pools()
                    .stream()
                    .filter(maps.getValue()::contains)
                    .count();
                return present + " / "
                    + line.pools()
                        .size();
            }, 324, y, 62, GOLD).textAlign(Alignment.CenterRight));
        }
        // #tr gtnr.orbital.no_lines
        // # No matching production lines
        // # zh_CN 没有匹配的预设产线
        body.child(
            label(() -> tr("gtnr.orbital.no_lines"), 5, 60, 384, MUTED).textAlign(Alignment.Center)
                .setEnabledIf(
                    widget -> lines.filtered()
                        .isEmpty()));
        pager(
            body,
            3,
            6,
            () -> lines.filtered()
                .size());
        return body;
    }

    /** Both sides register the recipes locally. Only installed map names need to cross the network. */
    private final class LineBrowser {

        private final boolean client;
        private final StringValue search = new StringValue("");
        private List<LineEntry> all;
        private List<LineEntry> filtered;
        private String lastSearch;

        private LineBrowser(boolean client) {
            this.client = client;
        }

        private List<LineEntry> filtered() {
            if (!client) return List.of();
            if (all == null) {
                all = GTNRRecipeMaps.ORBITAL_LINES.getAllRecipes()
                    .stream()
                    .filter(recipe -> recipe.getMetadata(PlatinumProcessingRecipes.STAGES) != null)
                    .sorted(
                        Comparator.comparingInt(
                            recipe -> GTNRRecipeMaps.ORBITAL_LINE_CATEGORIES
                                .orderOf(recipe.getRecipeCategory().unlocalizedName)))
                    .map(LineEntry::of)
                    .toList();
            }
            String query = search.getStringValue();
            if (!query.equals(lastSearch)) {
                lastSearch = query;
                String match = query.trim()
                    .toLowerCase(Locale.ROOT);
                filtered = match.isEmpty() ? all
                    : all.stream()
                        .filter(
                            line -> line.lookup()
                                .contains(match))
                        .toList();
                offsets[3] = 0;
            }
            return filtered;
        }

        private LineEntry row(int i) {
            var lines = filtered();
            int index = offsets[3] + i;
            return index < lines.size() ? lines.get(index) : null;
        }
    }

    private record LineEntry(String name, String lookup, int eut, List<String> pools) {

        private static LineEntry of(GTRecipe recipe) {
            var stages = recipe.getMetadata(PlatinumProcessingRecipes.STAGES);
            String title = tr(stages.title());
            List<String> inputs = new ArrayList<>(), outputs = new ArrayList<>();
            for (var item : recipe.mInputs) if (item != null && item.stackSize > 0) inputs.add(item.getDisplayName());
            for (var fluid : recipe.mFluidInputs) if (fluid != null) inputs.add(fluid.getLocalizedName());
            for (var item : recipe.mOutputs) if (item != null) outputs.add(item.getDisplayName());
            for (var fluid : recipe.mFluidOutputs) if (fluid != null) outputs.add(fluid.getLocalizedName());
            // #tr gtnr.orbital.line_products
            // # %s products
            // # zh_CN %s 种产物
            String product = outputs.size() == 1 ? outputs.get(0) : tr("gtnr.orbital.line_products", outputs.size());
            String name = inputs.isEmpty() ? title : title + "   ·   " + inputs.get(0) + " → " + product;
            String lookup = title + " " + String.join(" ", inputs) + " " + String.join(" ", outputs);
            var pools = stages.entries()
                .stream()
                .map(stage -> stage.map().unlocalizedName)
                .distinct()
                .toList();
            return new LineEntry(name, lookup.toLowerCase(Locale.ROOT), recipe.mEUt, pools);
        }
    }

    private static String poolLabel(String id) {
        var map = PatternRecipeMap.resolve(id);
        return tr(map == null ? id : map.getDefaultRecipeCategory().unlocalizedName);
    }

    private ParentWidget<?> billPage() {
        var body = page();
        body.child(materialList(394).setEnabledIf(widget -> !channels.present()));
        body.child(
            channels.controls()
                .setEnabledIf(widget -> channels.present()));
        body.child(
            materialList(208).pos(186, 0)
                .setEnabledIf(widget -> channels.present()));
        return body;
    }

    private ParentWidget<?> materialList(int width) {
        var body = new ParentWidget<>().size(width, 140);
        boolean compact = width < 394;
        // #tr gtnr.orbital.channel_materials
        // # Materials for %s machine(s)
        // # zh_CN 装料清单 · 共 %s 台主机
        // #tr gtnr.orbital.bill_hint
        // # Blocks for %s machine(s) · exact match, no extra items
        // # zh_CN 当前 %s 台主机所需方块 · 不多不少，不可多放其他物品
        body.child(
            label(
                () -> compact ? tr("gtnr.orbital.channel_materials", count.getIntValue())
                    : prepared.getIntValue() > 0 ? tr("gtnr.orbital.pack_result", prepared.getIntValue())
                        : prepared.getIntValue() < 0 ? tr("gtnr.orbital.unpack_ready", -prepared.getIntValue())
                            : count.getIntValue() <= 0 ? tr("gtnr.orbital.controller")
                                : tr("gtnr.orbital.bill_hint", count.getIntValue()),
                6,
                3,
                width - 12,
                CYAN));
        // #tr gtnr.orbital.no_blocks
        // # This machine requires no additional blocks.
        // # zh_CN 此机器无需额外结构材料
        body.child(
            label(() -> tr("gtnr.orbital.no_blocks"), 6, 60, width - 12, MUTED).textAlign(Alignment.Center)
                .setEnabledIf(
                    widget -> count.getIntValue() > 0 && materials.getValue()
                        .isEmpty()));
        for (int row = 0; row < ROWS; row++) {
            int i = row;
            int y = 20 + row * 19;
            body.child(new DynamicDrawable(() -> {
                int index = offsets[4] + i;
                return index < materials.getValue()
                    .size() ? new ItemDrawable(
                        materials.getValue()
                            .get(index))
                        : IDrawable.EMPTY;
            }).asWidget()
                .pos(7, y)
                .size(16));
            Supplier<String> material = () -> {
                int index = offsets[4] + i;
                return index < materials.getValue()
                    .size() ? materials.getValue()
                        .get(index)
                        .getDisplayName() : "";
            };
            body.child(
                label(material, 28, y + 1, width - 98, TEXT).scale(compact ? .82f : 1f)
                    .tooltipDynamic(tip -> tip.addLine(material.get()))
                    .tooltipAutoUpdate(true));
            body.child(label(() -> {
                int index = offsets[4] + i;
                return index < materials.getValue()
                    .size() ? "× "
                        + String.format(
                            "%,d",
                            (long) materials.getValue()
                                .get(index).stackSize * count.getIntValue())
                        : "";
            }, width - 69, y + 1, 62, GOLD).textAlign(Alignment.CenterRight)
                .scale(.86f));
        }
        pager(
            body,
            BILL_TAB,
            ROWS,
            () -> materials.getValue()
                .size(),
            width);
        return body;
    }

    private void pager(ParentWidget<?> body, int page, int rows, IntSupplier total) {
        pager(body, page, rows, total, 394);
    }

    private void pager(ParentWidget<?> body, int page, int rows, IntSupplier total, int width) {
        body.child(navButton("<", 5, () -> offsets[page] = Math.max(0, offsets[page] - rows)));
        body.child(
            navButton(">", width - 26, () -> { if (offsets[page] + rows < total.getAsInt()) offsets[page] += rows; }));
        body.child(label(() -> {
            if (offsets[page] >= total.getAsInt()) offsets[page] = 0;
            return number(offsets[page], total.getAsInt(), rows);
        }, (width - 134) / 2, 121, 134, CYAN).textAlign(Alignment.Center));
    }

    private static String number(int offset, int count, int rows) {
        return (offset / rows + 1) + " / " + Math.max(1, (count + rows - 1) / rows);
    }

    private static ButtonWidget<?> navButton(String label, int x, Runnable action) {
        return localButton(() -> label, x, 119, 21, 18, action);
    }

    private static ButtonWidget<?> localButton(Supplier<String> label, int x, int y, int width, int height,
        Runnable action) {
        return new ButtonWidget<>().pos(x, y)
            .size(width, height)
            .background(BUTTON)
            .hoverBackground(PRESSED)
            .overlay(
                IKey.dynamic(label)
                    .color(INK))
            .onMousePressed(button -> {
                if (button != 0) return false;
                action.run();
                return true;
            });
    }

    private record Channel(int machine, String name, int minimum, int maximum, int value, String rating) {

        // Position zero means the projector decides. The first explicit setting can be greater than one.
        private int position() {
            return value == 0 ? 0 : value - minimum + 1;
        }

        private int steps() {
            return maximum - minimum + 1;
        }

        private int at(int position) {
            return position <= 0 ? 0 : minimum + Math.min(position, steps()) - 1;
        }
    }

    private final class ChannelEditor {

        private static final int VISIBLE = 3;
        private static final String EDIT = "orbitalChannelEdit";
        private static final int PLUS = -1, MINUS = -2;
        private PanelSyncManager sync;
        private GenericListSyncHandler<Channel> entries;
        private int machine = -1, offset;
        private Map<String, Integer> selected = Map.of();
        private MachinePackage lastPlan;
        private List<Channel> options = List.of();
        private Channel lastDrag;
        private int dragValue;

        private void register(PanelSyncManager manager) {
            sync = manager;
            entries = new GenericListSyncHandler<>(
                this::snapshot,
                ignored -> {},
                buf -> new Channel(
                    buf.readInt(),
                    NetworkUtils.readStringSafe(buf),
                    buf.readInt(),
                    buf.readInt(),
                    buf.readInt(),
                    NetworkUtils.readStringSafe(buf)),
                (buf, channel) -> {
                    buf.writeInt(channel.machine());
                    NetworkUtils.writeStringSafe(buf, channel.name());
                    buf.writeInt(channel.minimum())
                        .writeInt(channel.maximum())
                        .writeInt(channel.value());
                    NetworkUtils.writeStringSafe(buf, channel.rating());
                },
                Channel::equals,
                value -> value);
            manager.syncValue("orbitalChannels", entries);
            manager.registerSyncedAction(EDIT, false, true, buf -> edit(buf.readInt(), buf.readInt(), buf.readInt()));
        }

        private Map<String, Integer> selection() {
            var input = multiblock.bench()
                .getStackInSlot(OrbitalPackingInventory.MACHINE);
            int id = input == null ? -1 : input.getItemDamage();
            if (id != machine) {
                machine = id;
                selected = Map.of();
                setting = 1;
            }
            return selected;
        }

        private List<Channel> snapshot() {
            var plan = multiblock.preview(setting, selection());
            if (plan != lastPlan) {
                lastPlan = plan;
                options = plan == null ? List.of()
                    : plan.channelNames()
                        .stream()
                        .map(
                            key -> new Channel(
                                plan.machineId(),
                                key,
                                plan.channelMinimum(key),
                                plan.channelLimit(key),
                                plan.channelValues()
                                    .getOrDefault(key, 0),
                                plan.channelRating(key)))
                        .toList();
            }
            return options;
        }

        private void edit(int id, int index, int request) {
            if (MachinePackage.sealed(preparedModule())) return;
            var list = snapshot();
            if (list.isEmpty() || id != machine) return;
            if (index == -1 && request == 0) {
                selected = Map.of();
                feedback = Result.OK;
                return;
            }
            if (index < 0 || index >= list.size()) return;
            Channel channel = list.get(index);
            int value = switch (request) {
                case PLUS -> channel.at(channel.position() + 1);
                case MINUS -> channel.at(channel.position() - 1);
                default -> request;
            };
            if (value == channel.value() || value != 0 && (value < channel.minimum() || value > channel.maximum()))
                return;
            var next = new HashMap<>(selected);
            if (value == 0) next.remove(channel.name());
            else next.put(channel.name(), value);
            var plan = multiblock.preview(setting, next);
            if (plan == null) {
                feedback = Result.CONTROLLER;
                return;
            }
            selected = plan.channelValues();
            feedback = Result.OK;
        }

        private boolean present() {
            return !entries.getValue()
                .isEmpty();
        }

        private Channel row(int i) {
            var list = entries.getValue();
            if (offset >= list.size()) offset = 0;
            return offset + i < list.size() ? list.get(offset + i) : null;
        }

        private void send(int i, int request) {
            Channel channel = row(Math.max(0, i));
            if (channel == null || prepared.getIntValue() != 0) return;
            lastDrag = null;
            sync.callSyncedAction(
                EDIT,
                buf -> buf.writeInt(channel.machine())
                    .writeInt(i == -1 ? -1 : offset + i)
                    .writeInt(request));
        }

        private void slide(int i, double position) {
            var channel = row(i);
            if (channel == null) return;
            int value = channel.at((int) Math.round(position));
            // While the server's reply is in flight, compare against the last request for this snapshot.
            if (value == (lastDrag == channel ? dragValue : channel.value())) return;
            send(i, value);
            lastDrag = channel;
            dragValue = value;
        }

        private ParentWidget<?> controls() {
            var body = new ParentWidget<>().size(184, 140);
            body.child(
                new Rectangle().color(0xff555565)
                    .asWidget()
                    .pos(182, 2)
                    .size(1, 135));
            // #tr gtnr.orbital.channel_locked
            // # Sealed · read only
            // # zh_CN 已封装 · 仅供查看
            body.child(
                label(
                    () -> prepared.getIntValue() == 0 ? tr("gtnr.orbital.channels") : tr("gtnr.orbital.channel_locked"),
                    6,
                    3,
                    165,
                    CYAN));
            for (int i = 0; i < VISIBLE; i++) body.child(control(i));
            body.child(
                navButton("<", 6, () -> offset = Math.max(0, offset - VISIBLE)).setEnabledIf(
                    widget -> entries.getValue()
                        .size() > VISIBLE));
            body.child(
                navButton(
                    ">",
                    153,
                    () -> {
                        if (offset + VISIBLE < entries.getValue()
                            .size()) offset += VISIBLE;
                    }).setEnabledIf(
                        widget -> entries.getValue()
                            .size() > VISIBLE));
            body.child(
                label(
                    () -> number(
                        offset,
                        entries.getValue()
                            .size(),
                        VISIBLE),
                    112,
                    3,
                    61,
                    MUTED).textAlign(Alignment.CenterRight)
                        .setEnabledIf(
                            widget -> entries.getValue()
                                .size() > VISIBLE));
            // #tr gtnr.orbital.channel_reset
            // # Reset all
            // # zh_CN 全部还原
            body.child(
                localButton(() -> tr("gtnr.orbital.channel_reset"), 48, 119, 84, 18, () -> send(-1, 0))
                    .name("orbitalChannelReset")
                    .setEnabledIf(widget -> prepared.getIntValue() == 0));
            return body;
        }

        private ParentWidget<?> control(int i) {
            var body = new ParentWidget<>().pos(6, 17 + 33 * i)
                .size(168, 32)
                .setEnabledIf(widget -> row(i) != null);
            body.child(
                label(
                    () -> row(i) == null ? ""
                        : OrbitalPackingFrontend.channelLabel(row(i).name(), row(i).machine(), row(i).rating()),
                    0,
                    0,
                    118,
                    TEXT).scale(.86f)
                        .tooltipDynamic(tip -> {
                            var channel = row(i);
                            if (channel == null) return;
                            tip.addLine(
                                OrbitalPackingFrontend.channelLabel(channel.name()) + " (" + channel.name() + ")");
                            tip.addLine(channel.minimum() + " – " + channel.maximum());
                        })
                        .tooltipAutoUpdate(true));
            // #tr gtnr.orbital.channel_unset
            // # Default
            // # zh_CN 未设置
            body.child(label(() -> {
                var channel = row(i);
                return channel == null || channel.value() == 0 ? tr("gtnr.orbital.channel_unset")
                    : channel.value() + " / " + channel.maximum();
            }, 118, 0, 49, GOLD).scale(.86f)
                .textAlign(Alignment.CenterRight));
            body.child(
                localButton(() -> "-", 0, 14, 16, 16, () -> send(i, MINUS)).name("orbitalChannelMinus" + i)
                    .setEnabledIf(widget -> prepared.getIntValue() == 0));
            body.child(
                localButton(() -> "+", 152, 14, 16, 16, () -> send(i, PLUS)).name("orbitalChannelPlus" + i)
                    .setEnabledIf(widget -> prepared.getIntValue() == 0));
            body.child(
                new SliderWidget().name("orbitalChannelSlider" + i)
                    .pos(19, 15)
                    .size(130, 14)
                    .background(PRESSED)
                    .sliderSize(12, 14)
                    .sliderTexture(BUTTON)
                    .bounds(0, 1)
                    .usingScrollStep()
                    .scrollValues(1, 1, 4, 8)
                    .value(
                        new DoubleValue.Dynamic(() -> row(i) == null ? 0 : row(i).position(), value -> slide(i, value)))
                    .onUpdateListener(widget -> {
                        var channel = row(i);
                        if (channel != null && widget.getMax() != channel.steps()) widget.bounds(0, channel.steps());
                    })
                    .setEnabledIf(widget -> prepared.getIntValue() == 0));
            return body;
        }
    }

    private void changeSetting(int delta) {
        if (MachinePackage.sealed(preparedModule())) return;
        var overrides = channels.selection();
        var plan = multiblock.preview(setting, overrides);
        if (plan == null) return;
        int next = Math.max(1, Math.min(plan.settingLimit(), setting + delta));
        if (!overrides.isEmpty() && multiblock.preview(next, overrides) == null) {
            feedback = Result.CONTROLLER;
            return;
        }
        setting = next;
    }

    private void workspace(ParentWidget<?> main) {
        // #tr gtnr.orbital.setting
        // # Packing · Tier %s
        // # zh_CN 结构封装 · 档位 %s
        // #tr gtnr.orbital.setting_hint
        // # Default projector tier. Set individual parts under Parameters.
        // # zh_CN 档位对应投影仪堆叠数。可在结构参数中单独指定部件档位。
        main.child(
            label(
                () -> tr(
                    "gtnr.orbital.setting",
                    prepared.getIntValue() != 0 || settingLimit.getIntValue() <= 1
                        ? Integer.toString(settingValue.getIntValue())
                        : settingValue.getIntValue() + "/" + settingLimit.getIntValue()),
                197,
                189,
                95,
                INK).scale(.89f)
                    .tooltip(t -> t.addLine(IKey.lang("gtnr.orbital.setting_hint"))));
        // #tr gtnr.orbital.channels
        // # Parameters
        // # zh_CN 结构参数
        // #tr gtnr.orbital.channels_hint
        // # View the material list and configure each supported part independently.
        // # zh_CN 查看装料清单，独立调整这台机器支持的各项参数。
        main.child(
            localButton(() -> tr("gtnr.orbital.channels"), 295, 187, 62, 18, () -> tabs.setPage(BILL_TAB))
                .name("orbitalChannels")
                .tooltip(t -> t.addLine(IKey.lang("gtnr.orbital.channels_hint")))
                .setEnabledIf(widget -> channels.present()));
        main.child(
            serverButton("-", 360, 187, 19, () -> changeSetting(-1)).name("orbitalSettingMinus")
                .setEnabledIf(widget -> prepared.getIntValue() == 0 && settingValue.getIntValue() > 1)
                .tooltip(t -> t.addLine(IKey.lang("gtnr.orbital.setting_hint"))));
        main.child(
            serverButton("+", 382, 187, 19, () -> changeSetting(1)).name("orbitalSettingPlus")
                .setEnabledIf(
                    widget -> prepared.getIntValue() == 0 && settingValue.getIntValue() < settingLimit.getIntValue())
                .tooltip(t -> t.addLine(IKey.lang("gtnr.orbital.setting_hint"))));
        // #tr gtnr.orbital.inventory_hint
        // # Hover slots for usage
        // # zh_CN 悬停下方槽位查看用法
        main.child(
            IKey.dynamic(() -> tr("gtnr.orbital.inventory_hint"))
                .asWidget()
                .pos(245, 202)
                .size(108, 10)
                .color(INK)
                .shadow(false)
                .textAlign(Alignment.Center)
                .scale(.72f));
        var bench = multiblock.bench();
        // #tr gtnr.orbital.carrier
        // # Module slot · blank module to pack, sealed module to unpack or install
        // # zh_CN 模组槽 · 封装放空白模组，拆封或安装放已封装模组
        main.child(
            slot(
                "orbitalCarrier",
                new ModularSlot(multiblock.inventoryHandler, multiblock.getControllerSlotIndex()).singletonSlotGroup()
                    .filter(MachinePackage::module),
                197,
                219,
                GTGuiTextures.SLOT_ITEM_PURPLE,
                "gtnr.orbital.carrier"));
        // #tr gtnr.orbital.controller
        // # Machine slot · insert identical processing controllers; stack size sets machine count
        // # zh_CN 主机槽 · 放入同种加工机器控制器，数量即封装台数
        main.child(
            slot(
                "orbitalMachine",
                new ModularSlot(bench, OrbitalPackingInventory.MACHINE).singletonSlotGroup()
                    .filter(
                        stack -> stack != null && stack.getItem() == Item.getItemFromBlock(GregTechAPI.sBlockMachines)),
                222,
                219,
                SLOT,
                "gtnr.orbital.controller"));
        // #tr gtnr.orbital.disk
        // # ME item storage cell · exact blocks to pack, free space to unpack (no creative/void/overflow)
        // # zh_CN ME 物品存储元件 · 封装按清单装料，拆封预留空位（不支持创造/销毁/溢出盘）
        main.child(
            slot(
                "orbitalCell",
                new ModularSlot(bench, OrbitalPackingInventory.DISK).singletonSlotGroup()
                    .filter(OrbitalPackingInventory::itemCell),
                357,
                219,
                GTGuiTextures.SLOT_ITEM_GOLD,
                "gtnr.orbital.disk"));
        // #tr gtnr.orbital.output
        // # Result slot · take the module or click Auto install
        // # zh_CN 结果槽 · 取走模组，或直接点“自动安装”
        main.child(
            slot(
                "orbitalOutput",
                new ModularSlot(bench, OrbitalPackingInventory.OUTPUT).singletonSlotGroup()
                    .canPut(false),
                383,
                219,
                GTGuiTextures.SLOT_ITEM_GREEN,
                "gtnr.orbital.output"));
        for (int i = 0; i < 12; i++) {
            // #tr gtnr.orbital.material
            // # Material slots · place structure blocks matching the Materials tab
            // # zh_CN 材料槽 · 对照“装料清单”放入对应种类和数量的结构方块
            main.child(
                slot(
                    "orbitalMaterial" + i,
                    new ModularSlot(bench, OrbitalPackingInventory.MATERIAL + i).slotGroup(MATERIALS)
                        .filter(stack -> !MachinePackage.module(stack) && !OrbitalPackingInventory.itemCell(stack)),
                    245 + (i % 6) * 18,
                    212 + (i / 6) * 18,
                    SLOT,
                    "gtnr.orbital.material"));
        }
        // #tr gtnr.orbital.carrier_short
        // # Mod
        // # zh_CN 模组
        main.child(caption("gtnr.orbital.carrier_short", 194, 206));
        // #tr gtnr.orbital.machine_short
        // # Unit
        // # zh_CN 主机
        main.child(caption("gtnr.orbital.machine_short", 219, 206));
        // #tr gtnr.orbital.cell_short
        // # Cell
        // # zh_CN 元件
        main.child(caption("gtnr.orbital.cell_short", 354, 206));
        // #tr gtnr.orbital.result_short
        // # Out
        // # zh_CN 结果
        main.child(caption("gtnr.orbital.result_short", 380, 206));
        main.child(
            label(this::message, 196, 250, 206, INK).scale(.82f)
                .textAlign(Alignment.Center)
                .color(() -> result.getIntValue() == 0 ? SELECTED : WARNING));
        // #tr gtnr.orbital.pack
        // # Pack
        // # zh_CN 封装
        main.child(action(Operation.PACK, "gtnr.orbital.pack", 197));
        // #tr gtnr.orbital.unpack
        // # Unpack
        // # zh_CN 拆封
        main.child(action(Operation.UNPACK, "gtnr.orbital.unpack", 266));
        // #tr gtnr.orbital.install
        // # Auto install
        // # zh_CN 自动安装
        main.child(action(Operation.INSTALL, "gtnr.orbital.install", 335));
    }

    private static IWidget caption(String key, int x, int y) {
        return label(() -> tr(key), x, y, 24, INK).scale(.75f)
            .textAlign(Alignment.Center);
    }

    private ItemSlot slot(String name, ModularSlot slot, int x, int y, UITexture background, String key) {
        return new ItemSlot().name(name)
            .slot(slot.changeListener((stack, onlyAmount, client, init) -> { if (!client) feedback = Result.OK; }))
            .pos(x, y)
            .size(18)
            .background(background)
            .tooltip(t -> t.addLine(IKey.lang(key)));
    }

    private ButtonWidget<?> action(Operation op, String key, int x) {
        return serverButton(
            "",
            x,
            267,
            66,
            () -> { feedback = multiblock.manageMachine(op, setting, channels.selection()); }).name(key)
                .overlay(
                    IKey.lang(key)
                        .color(INK));
    }

    private ButtonWidget<?> serverButton(String text, int x, int y, int width, Runnable action) {
        return new ButtonWidget<>().pos(x, y)
            .size(width, 18)
            .background(BUTTON)
            .hoverBackground(PRESSED)
            .overlay(
                IKey.str(text)
                    .color(INK))
            .syncHandler(new InteractionSyncHandler().setOnMousePressed(mouse -> {
                if (mouse.isClient() || mouse.mouseButton != 0) return;
                feedback = Result.OK;
                action.run();
            }));
    }

    private String message() {
        return switch (Result.values()[result.getIntValue()]) {
            // #tr gtnr.orbital.form
            // # Form the Orbital Ring first
            // # zh_CN 请先完成星环阵列成型
            case FORM -> tr("gtnr.orbital.form");
            // #tr gtnr.orbital.clear
            // # Clear the result slot first
            // # zh_CN 请先清空结果槽
            case OUTPUT -> tr("gtnr.orbital.clear");
            // #tr gtnr.orbital.need_blank
            // # Put 1 blank module in the module slot
            // # zh_CN 请在模组槽放入 1 个空白结构模组
            case NEED_BLANK -> tr("gtnr.orbital.need_blank");
            // #tr gtnr.orbital.need_sealed
            // # Put a sealed module in the module slot
            // # zh_CN 请在模组槽放入已封装的结构模组
            case NEED_SEALED -> tr("gtnr.orbital.need_sealed");
            // #tr gtnr.orbital.check_unit
            // # Insert a supported machine or change tier
            // # zh_CN 请放入支持封装的机器或调整结构档位
            case CONTROLLER -> tr("gtnr.orbital.check_unit");
            // #tr gtnr.orbital.clear_machine
            // # Clear the machine slot before unpacking
            // # zh_CN 拆封前请先清空主机槽
            case CLEAR_MACHINE -> tr("gtnr.orbital.clear_machine");
            // #tr gtnr.orbital.clear_materials
            // # Clear material slots before unpacking
            // # zh_CN 拆封前请先清空材料槽
            case CLEAR_MATERIALS -> tr("gtnr.orbital.clear_materials");
            // #tr gtnr.orbital.mismatch
            // # Materials must match bill with no extras
            // # zh_CN 材料不足或有多余物品（含存储元件内）
            case MATERIALS -> tr("gtnr.orbital.mismatch");
            // #tr gtnr.orbital.invalid_cell
            // # Use a regular ME item storage cell
            // # zh_CN 请放入常规 ME 物品存储元件
            case DISK -> tr("gtnr.orbital.invalid_cell");
            // #tr gtnr.orbital.space
            // # Not enough space; use a larger ME cell
            // # zh_CN 返还空间不足，请放入容量更大的 ME 元件
            case SPACE -> tr("gtnr.orbital.space");
            // #tr gtnr.orbital.install_failed
            // # Module is invalid and cannot be installed
            // # zh_CN 该结构模组无效或不完整，无法安装
            case INSTALL_FAILED -> tr("gtnr.orbital.install_failed");
            case OK -> {
                // #tr gtnr.orbital.pack_result
                // # Ready · %s machine(s) · install or take
                // # zh_CN 封装完成 · 内含 %s 台主机，可安装或取走
                if (prepared.getIntValue() > 0) yield tr("gtnr.orbital.pack_result", prepared.getIntValue());
                // #tr gtnr.orbital.unpack_ready
                // # Loaded · %s machine(s) · unpack or install
                // # zh_CN 已放入模组 · 内含 %s 台主机，可拆封或安装
                if (prepared.getIntValue() < 0) yield tr("gtnr.orbital.unpack_ready", -prepared.getIntValue());
                // #tr gtnr.orbital.input
                // # Insert blank module and machine controller
                // # zh_CN 放入空白模组与主机，在装料清单看用料
                // #tr gtnr.orbital.plan
                // # %s machine(s) · %s block type(s) needed
                // # zh_CN 当前 %s 台主机 · 需 %s 种结构方块
                yield count.getIntValue() < 0 ? tr("gtnr.orbital.check_unit")
                    : count.getIntValue() == 0 ? tr("gtnr.orbital.input")
                        : tr(
                            "gtnr.orbital.plan",
                            count.getIntValue(),
                            materials.getValue()
                                .size());
            }
        };
    }

    private static ParentWidget<?> page() {
        return new ParentWidget<>().size(394, 140);
    }

    private static TextWidget<?> label(Supplier<String> value, int x, int y, int width, int color) {
        return IKey.dynamic(value)
            .asWidget()
            .pos(x, y)
            .size(width, 14)
            .color(color)
            .shadow(false)
            .textAlign(Alignment.CenterLeft);
    }

    private static String currentPower(long value) {
        String text = value < 1000000 ? String.format("%,d", value)
            : gregtech.api.util.GTUtility.formatShortenedLong(value);
        return text + " EU/t";
    }

    private static String tr(String key, Object... args) {
        return StatCollector.translateToLocalFormatted(key, args);
    }

    private static IDrawable panelTab(boolean selected) {
        UITexture texture = GuiTextures.TAB_RIGHT.getStart(selected);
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

    /** Each open container has its own window. ItemSlotSH mirrors only these slots to the client. */
    private final class ModuleWindow implements IItemHandlerModifiable {

        private int absolute(int slot) {
            return modulePage * PAGE_SIZE + slot;
        }

        @Override
        public int getSlots() {
            return PAGE_SIZE;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return multiblock.installed(absolute(slot));
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return viewingModules && multiblock.canInsertModule(absolute(slot), stack);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            if (!isItemValid(slot, stack)) return stack;
            return simulate || multiblock.insertModule(absolute(slot), stack) ? null : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            if (!viewingModules || amount <= 0 || multiblock.modulesLocked()) return null;
            return simulate ? getStackInSlot(slot) : multiblock.extractModule(absolute(slot));
        }

        @Override
        public void setStackInSlot(int slot, ItemStack stack) {
            if (stack == null || stack.stackSize <= 0) extractItem(slot, 1, false);
            else insertItem(slot, stack, false);
        }
    }

    private final class ModuleSlot extends ModularSlot {

        private final int position;
        private final boolean client;
        private ItemStack controller;
        private int quantity;

        private ModuleSlot(IItemHandlerModifiable inventory, int slot, boolean client) {
            super(inventory, slot);
            this.position = slot;
            this.client = client;
            slotGroup(MODULES);
            changeListener((stack, amountOnly, onClient, init) -> {
                if (onClient) {
                    controller = MachinePackage.controller(stack);
                    quantity = MachinePackage.quantity(stack);
                }
            });
        }

        private boolean visible() {
            return client ? tabs.isInitialised() && tabs.getActivePageIndex() == MODULE_TAB : viewingModules;
        }

        @Override
        public boolean func_111238_b() {
            return visible() && super.func_111238_b();
        }

        @Override
        public boolean canDragIntoSlot() {
            return visible() && super.canDragIntoSlot();
        }

        @Override
        public boolean canTakeStack(EntityPlayer player) {
            return visible() && (!client || !locked.getBoolValue()) && super.canTakeStack(player);
        }

        @Override
        public boolean isItemValid(ItemStack stack) {
            // SlotItemHandler normally clears a slot temporarily to probe a replacement. Never detach live stations.
            return visible() && !getHasStack()
                && MachinePackage.sealed(stack)
                && stack.stackSize == 1
                && (client || getItemHandler().isItemValid(position, stack));
        }

        @Override
        public int getItemStackLimit(ItemStack stack) {
            return 1;
        }

        @Override
        public int getSlotStackLimit() {
            return 1;
        }

        private String machineName() {
            return controller == null ? "—" : controller.getDisplayName();
        }

        private void details(com.cleanroommc.modularui.screen.RichTooltip tip) {
            if (!getHasStack()) return;
            tip.addLine(machineName() + " ×" + quantity);
            if (position >= performance.getValue()
                .size()) return;
            var value = performance.getValue()
                .get(position);
            if (value.minParallel() == 0) return;
            // #tr gtnr.orbital.capacity
            // # Parallels per machine: %s
            // # zh_CN 单台并行上限：%s
            tip.addLine(tr("gtnr.orbital.capacity", range(value.minParallel(), value.maxParallel())));
            if (value.minHeat() > 0) {
                // #tr gtnr.orbital.heat
                // # Heat: %s K
                // # zh_CN 炉温：%s K
                tip.addLine(tr("gtnr.orbital.heat", range(value.minHeat(), value.maxHeat())));
            }
            if (value.furnace()) {
                // #tr gtnr.orbital.thermal
                // # Energy discount and heat overclocks depend on furnace and recipe heat
                // # zh_CN 节能与热超频按单台炉温和配方温度计算
                tip.addLine(tr("gtnr.orbital.thermal"));
            } else {
                // #tr gtnr.orbital.rates
                // # Speed ×%s · EU/t ×%s
                // # zh_CN 速度 ×%s · 耗电 ×%s
                tip.addLine(tr("gtnr.orbital.rates", formatFactor(value.speed()), formatFactor(value.energy())));
                if (value.perfect()) {
                    // #tr gtnr.orbital.perfect
                    // # Perfect overclocking
                    // # zh_CN 无损超频
                    tip.addLine(tr("gtnr.orbital.perfect"));
                }
            }
        }

        private static String formatFactor(double value) {
            if (Math.abs(value - Math.rint(value)) < 1e-4) return String.format(Locale.ROOT, "%,.0f", value);
            if (value >= 100) return String.format(Locale.ROOT, "%,.1f", value);
            return String.format(Locale.ROOT, "%.2f", value)
                .replaceAll("0+$", "")
                .replaceAll("\\.$", "");
        }

        private String range(int low, int high) {
            return low == high ? String.valueOf(low) : low + "–" + high;
        }

        private String quantityLabel() {
            return quantity == 0 ? "" : "×" + quantity;
        }
    }

}
