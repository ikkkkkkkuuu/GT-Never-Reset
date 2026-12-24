package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.StatCollector;

import org.jetbrains.annotations.NotNull;
import org.lwjgl.input.Keyboard;

import com.cleanroommc.modularui.api.IPanelHandler;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.DynamicDrawable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.drawable.ItemDrawable;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.RichTooltip;
import com.cleanroommc.modularui.screen.viewport.GuiContext;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.ObjectValue;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.SyncHandler;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widget.scroll.VerticalScrollData;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.Dialog;
import com.cleanroommc.modularui.widgets.ItemDisplayWidget;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.cleanroommc.modularui.widgets.PageButton;
import com.cleanroommc.modularui.widgets.PagedWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.cleanroommc.modularui.widgets.slot.ModularSlot;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.gtnewhorizon.gtnhlib.util.ServerThreadUtil;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.block.blocks.BlockLineModule;
import com.xyp.gtneverreset.common.crafting.line.LineHardware;
import com.xyp.gtneverreset.common.crafting.line.LineMaterial;
import com.xyp.gtneverreset.common.crafting.line.LinePlan;
import com.xyp.gtneverreset.common.crafting.line.LinePreset;
import com.xyp.gtneverreset.common.crafting.line.LineRecipe;
import com.xyp.gtneverreset.common.machine.multiblock.ProductionLineController;
import com.xyp.gtneverreset.common.me.ProductionLinePattern;
import com.xyp.gtneverreset.loader.BlockLoader;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.modularui2.GTGuiTextures;
import gregtech.api.modularui2.GTWidgetThemes;
import gregtech.api.util.GTUtility;

public final class ProductionLineGui extends RightTabbedMachineGui<ProductionLineController> {

    private static final int HEIGHT = 206, STEP_ROWS = 8;
    private static final int SELECT = 0, IMPORT = 1, EDIT = 2, BALANCE = 3, DOUBLE = 4, HALVE = 5, LOCK = 6, ENCODE = 7,
        RESET = 8, DETECT = 9, PASTE = 10, MOVE = 11, WRITE_PATTERN = 12, LOAD_PRESET = 13;
    private static final int SLOT_EMPTY = 0, SLOT_DRAFT = 1, SLOT_LOCKED = 2, SLOT_INVALID = 3, SLOT_BLOCKED = 4;
    private static final int PRESET_UNAVAILABLE = 12, PRESET_CAPACITY = 13, PRESET_OCCUPIED = 14, PRESET_LOADED = 15;

    private static final int TEXT = 0xFF202020;

    private final Session session = new Session();
    private final StringValue count = new StringValue("1");
    private final List<Row> ingredients = new ArrayList<>(), inputs = new ArrayList<>(), outputs = new ArrayList<>();
    private final List<Row> retained = new ArrayList<>();
    private final List<ItemStack> products = new ArrayList<>();
    private final int[] slotStates = new int[ProductionLineController.SLOTS];
    private final int[] slotSteps = new int[ProductionLineController.SLOTS];
    private final int[] slotRuns = new int[ProductionLineController.SLOTS];
    private final int[] slotUsage = new int[ProductionLineController.SLOTS];

    private LinePlan plan = LinePlan.EMPTY;
    private LineHardware hardware = LineHardware.OFFLINE;
    private int slot, revision, selected, stepPage, module = ProductionLineController.CORE, feedback,
        pendingSelect = -1;
    private boolean locked, invalid, showRetained, canChangeModules = true;
    private long availablePower;
    private String detailError = "";

    private ListWidget<IWidget, ?> inputsList, outputsList, detailList;
    private TextFieldWidget countField;
    private ItemStack selectedMachine;

    public ProductionLineGui(ProductionLineController machine) {
        super(machine, HEIGHT, "line", 1, false);
    }

    @Override
    protected void registerSyncValues(PanelSyncManager sync) {
        super.registerSyncValues(sync);
        sync.syncValue("lineEditor", session);
    }

    @Override
    protected void onPageChanged(int page) {
        if (feedback == 6 || feedback == 8 || feedback == PRESET_LOADED) feedback = 0;
    }

    @Override
    protected PageButton[] createPageTabs() {
        return new PageButton[] { tab(
            0,
            GTGuiTextures.OVERLAY_BUTTON_POWER_SWITCH_ON,
            // #tr gtnr.line.run
            // # Operation
            // # zh_CN 运行
            "gtnr.line.run"),
            tab(
                1,
                new ItemDrawable(Items.book),
                // #tr gtnr.line.steps
                // # Edit steps
                // # zh_CN 工序编排
                "gtnr.line.steps"),
            tab(
                2,
                new ItemDrawable(Items.map),
                // #tr gtnr.line.result
                // # Final recipe
                // # zh_CN 最终配方
                "gtnr.line.result"),
            tab(
                3,
                new ItemDrawable(new ItemStack(BlockLoader.lineModule, 1, 0)),
                // #tr gtnr.line.modules
                // # Core and modules
                // # zh_CN 核心与模块
                "gtnr.line.modules"),
            tab(
                4,
                new ItemDrawable(Items.written_book),
                // #tr gtnr.line.guide
                // # Production Matrix guide
                // # zh_CN 产线矩阵使用手册
                "gtnr.line.guide") };
    }

    @Override
    protected void addPages(PagedWidget<?> content, ModularPanel panel, PanelSyncManager sync) {
        var export = sync.syncedPanel("line_pattern", false, (manager, handler) -> patternPanel(panel, handler));
        content.addPage(operation(panel, sync))
            .addPage(steps(panel, sync, export))
            .addPage(summary(export))
            .addPage(modules())
            .addPage(guide());
    }

    @Override
    protected int getTerminalRowWidth() {
        return BODY_WIDTH;
    }

    @Override
    protected int getTerminalWidgetWidth() {
        return BODY_WIDTH;
    }

    @Override
    protected int getTerminalRowHeight() {
        return 63;
    }

    @Override
    protected int getTerminalWidgetHeight() {
        return 63;
    }

    @Override
    protected Flow createTerminalRightCornerColumn(ModularPanel panel, PanelSyncManager sync) {
        return Flow.row()
            .coverChildren()
            .rightRel(0, 6, 0)
            .bottomRel(0, 6, 0)
            .childIf(multiblock.supportsShutdownReasonHoverable(), () -> createShutdownReasonHoverableTerminal(sync))
            .childIf(multiblock.supportsMaintenanceIssueHoverable(), () -> createMaintIssueHoverableTerminal(sync))
            .childIf(multiblock.supportsLogo(), () -> makeLogoWidget(sync, panel));
    }

    @Override
    protected boolean showInventoryOnPage(int page) {
        return page == 3;
    }

    private ParentWidget<?> operation(ModularPanel panel, PanelSyncManager sync) {
        var page = page("line_operation");
        // #tr gtnr.line.plan
        // # Line %s
        // # zh_CN 方案 %s
        page.child(label(() -> tr("gtnr.line.plan", slot + 1), 0, 3, 38));
        for (int i = 0; i < ProductionLineController.SLOTS; i++) {
            page.child(planButton(i, 40 + i * 24, 0, 22, true));
        }
        page.child(button(() -> tr("gtnr.line.steps"), 138, 0, 94, () -> pages.setPage(1)));
        page.child(label(this::status, 0, 20, BODY_WIDTH).height(10));
        page.child(
            label(this::limits, 0, 30, BODY_WIDTH).height(10)
                .tooltipBuilder(this::parallelTooltip));
        page.child(
            label(this::operationRate, 0, 40, BODY_WIDTH).height(10)
                .tooltipBuilder(this::rateTooltip));
        for (int i = 0; i < ProductionLineController.SLOTS; i++) {
            int index = i;
            // #tr gtnr.line.active_count
            // # L%s %s/%s
            // # zh_CN 方案%s %s/%s
            page.child(
                label(
                    () -> tr("gtnr.line.active_count", index + 1, slotUsage[index], hardware.threads()),
                    58 * index,
                    51,
                    57).height(10)
                        .tooltipBuilder(t -> buildSlotTooltip(index, t)));
        }
        page.child(createTerminalRow(panel, sync).pos(0, 63));
        return page;
    }

    private ButtonWidget<?> planButton(int index, int x, int y, int width, boolean named) {
        var btn = new ButtonWidget<>().pos(x, y)
            .size(width, 18)
            .background(
                new DynamicDrawable(
                    () -> slot == index ? GTGuiTextures.BUTTON_STANDARD_PRESSED : GTGuiTextures.BUTTON_STANDARD))
            .overlay(
                IKey.str(Integer.toString(index + 1)),
                new DynamicDrawable(() -> planStateIcon(slotStates[index])).asIcon()
                    .size(7)
                    .alignment(Alignment.TopRight)
                    .marginRight(1)
                    .marginTop(1))
            .tooltipAutoUpdate(true)
            .tooltipBuilder(t -> buildSlotTooltip(index, t))
            .onMousePressed(mouse -> {
                if (mouse == 0) {
                    feedback = 0;
                    session.send(SELECT, index);
                }
                return true;
            });
        if (named) btn.name("line_select_" + index);
        return btn;
    }

    private static IDrawable planStateIcon(int state) {
        return switch (state) {
            case SLOT_DRAFT -> GTGuiTextures.OVERLAY_BUTTON_EDIT_PARAMETERS_ENABLED;
            case SLOT_LOCKED -> GTGuiTextures.OVERLAY_BUTTON_RECIPE_LOCKED;
            case SLOT_INVALID -> GTGuiTextures.OVERLAY_BUTTON_CROSS;
            case SLOT_BLOCKED -> GTGuiTextures.OVERLAY_BUTTON_FORBIDDEN;
            default -> IDrawable.EMPTY;
        };
    }

    private void buildSlotTooltip(int index, RichTooltip tooltip) {
        String stateText = switch (slotStates[index]) {
            // #tr gtnr.line.slot_state.empty
            // # Empty
            // # zh_CN 空白
            case SLOT_EMPTY -> tr("gtnr.line.slot_state.empty");
            // #tr gtnr.line.slot_state.draft
            // # Draft
            // # zh_CN 草稿
            case SLOT_DRAFT -> tr("gtnr.line.slot_state.draft");
            // #tr gtnr.line.slot_state.locked
            // # Locked
            // # zh_CN 已锁定
            case SLOT_LOCKED -> tr("gtnr.line.slot_state.locked");
            // #tr gtnr.line.slot_state.invalid
            // # Invalid recipe
            // # zh_CN 配方失效
            case SLOT_INVALID -> tr("gtnr.line.slot_state.invalid");
            // #tr gtnr.line.slot_state.blocked
            // # Locked (missing core/module)
            // # zh_CN 已锁定（核心或模块不足）
            case SLOT_BLOCKED -> tr("gtnr.line.slot_state.blocked");
            default -> "";
        };
        tooltip.addLine(tr("gtnr.line.plan", index + 1) + " — " + stateText);
        tooltip.addLine(threadUsage(index));
        if (slotSteps[index] > 0) {
            // #tr gtnr.line.slot_summary
            // # %s steps · Total parallel %s
            // # zh_CN %s 道工序 · 总并行 %s
            tooltip.addLine(tr("gtnr.line.slot_summary", slotSteps[index], formatNumber(slotRuns[index])));
        }
    }

    private ParentWidget<?> steps(ModularPanel parent, PanelSyncManager sync, IPanelHandler export) {
        var page = page("line_steps");
        var detail = sync.syncedPanel("line_details", false, (manager, handler) -> detailPanel(parent, handler));
        var clear = sync.syncedPanel("line_clear", false, (manager, handler) -> confirmClear(parent, handler));
        var presets = sync.syncedPanel(
            "line_presets",
            false,
            (manager, handler) -> new PresetPicker().build(parent, handler, manager.isClient()));

        for (int i = 0; i < ProductionLineController.SLOTS; i++) {
            page.child(planButton(i, i * 21, 0, 20, false));
        }
        // #tr gtnr.line.step_threads
        // # Steps %s/%s · %s threads per line
        // # zh_CN 工序 %s/%s · 每套 %s 线程
        page.child(
            label(
                () -> tr("gtnr.line.step_threads", plan.steps.size(), hardware.stepLimit(), hardware.threads()),
                88,
                0,
                BODY_WIDTH - 88).height(10)
                    .tooltipBuilder(this::parallelTooltip));
        page.child(
            label(this::compactLimits, 88, 10, BODY_WIDTH - 88).height(10)
                .tooltipBuilder(this::parallelTooltip));

        // #tr gtnr.line.steps_empty
        // # Choose a preset below, use NEI + or click Detect step.
        // # zh_CN 从下方选择预设，或用 NEI 的 + 和右侧「检测工序」添加配方。
        page.child(
            IKey.lang("gtnr.line.steps_empty")
                .asWidget()
                .pos(8, 76)
                .size(121, 52)
                .textAlign(Alignment.Center)
                .scale(0.8f)
                .color(TEXT)
                .shadow(false)
                .setEnabledIf(w -> plan.steps.isEmpty()));

        for (int i = 0; i < STEP_ROWS; i++) {
            int row = i;
            int y = 23 + i * 20;
            var line = new ParentWidget<>().pos(0, y)
                .size(131, 18)
                .setEnabledIf(w -> stepPage * STEP_ROWS + row < plan.steps.size());
            line.child(
                icon(
                    () -> stepPage * STEP_ROWS + row < products.size() ? products.get(stepPage * STEP_ROWS + row)
                        : null,
                    0,
                    0).background(
                        new DynamicDrawable(
                            () -> selected == stepPage * STEP_ROWS + row ? GTGuiTextures.SLOT_ITEM_DARK
                                : GTGuiTextures.SLOT_ITEM_STANDARD)));
            line.child(
                new Widget<>().pos(21, 1)
                    .size(78, 16)
                    .overlay((ctx, x, top, w, h, theme) -> {
                        int index = stepPage * STEP_ROWS + row;
                        if (index < plan.steps.size() && index < products.size()) {
                            String name = "#" + (index + 1)
                                + " "
                                + products.get(index)
                                    .getDisplayName();
                            String runsText = "×" + formatNumber(
                                plan.steps.get(index)
                                    .runs());
                            drawEntry(ctx, x, top, w, name, runsText);
                        }
                    }));
            // #tr gtnr.line.step
            // # Step %s
            // # zh_CN 工序 %s
            // #tr gtnr.line.details
            // # Step details
            // # zh_CN 工序细节
            // #tr gtnr.line.step_click
            // # Click to view details or edit step parallel
            // # zh_CN 点击查看详情或修改工序并行
            line.child(
                new ButtonWidget<>().pos(0, 0)
                    .size(102, 18)
                    .name("line_view_" + i)
                    .background(IDrawable.EMPTY)
                    .disableHoverBackground()
                    .tooltipAutoUpdate(true)
                    .tooltipBuilder(t -> {
                        int index = stepPage * STEP_ROWS + row;
                        if (index < plan.steps.size() && index < products.size()) {
                            t.addLine(
                                tr("gtnr.line.step", index + 1) + " · "
                                    + products.get(index)
                                        .getDisplayName()
                                    + " ×"
                                    + formatNumber(
                                        plan.steps.get(index)
                                            .runs()))
                                .addLine(
                                    plan.steps.get(index)
                                        .recipe()
                                        .displayName())
                                .addLine(IKey.lang("gtnr.line.step_click"));
                        }
                    })
                    .onMousePressed(mouse -> {
                        if (mouse == 0) openStep(stepPage * STEP_ROWS + row, detail);
                        return true;
                    }));
            // #tr gtnr.line.move_up
            // # Move step earlier
            // # zh_CN 上移工序
            line.child(
                miniArrow(
                    GuiTextures.ARROW_UP,
                    102,
                    0,
                    () -> !locked && stepPage * STEP_ROWS + row > 0,
                    "gtnr.line.move_up",
                    () -> moveStep(stepPage * STEP_ROWS + row, -1)).name("line_up_" + row));
            // #tr gtnr.line.move_down
            // # Move step later
            // # zh_CN 下移工序
            line.child(
                miniArrow(
                    GuiTextures.ARROW_DOWN,
                    102,
                    9,
                    () -> !locked && stepPage * STEP_ROWS + row + 1 < plan.steps.size(),
                    "gtnr.line.move_down",
                    () -> moveStep(stepPage * STEP_ROWS + row, 1)).name("line_down_" + row));
            // #tr gtnr.line.remove
            // # Shift-click to remove
            // # zh_CN Shift + 单击删除工序
            line.child(
                gatedAction(
                    GTGuiTextures.OVERLAY_BUTTON_CROSS,
                    113,
                    0,
                    18,
                    () -> !locked,
                    () -> tr("gtnr.line.remove"),
                    () -> {
                        if (Interactable.hasShiftDown()) {
                            feedback = 0;
                            select(stepPage * STEP_ROWS + row);
                            session.send(EDIT, 0);
                        } else {
                            feedback = 8;
                        }
                    }));
            page.child(line);
        }

        pager(page, 0, 186, 90, () -> stepPage, () -> plan.steps.size(), STEP_ROWS, value -> stepPage = value);
        // #tr gtnr.line.presets
        // # Presets
        // # zh_CN 产线预设
        // #tr gtnr.line.presets_tip
        // # Preview a production line and load it into an empty slot as an editable draft.
        // # zh_CN 预览工序、所需模块和净产物。选择空白方案可载入为可编辑的草稿。
        page.child(
            button(() -> tr("gtnr.line.presets"), 94, 186, 56, () -> openForCurrentLine(presets))
                .name("line_open_presets")
                .tooltipBuilder(t -> t.addLine(IKey.lang("gtnr.line.presets_tip"))));
        // #tr gtnr.line.box_copy
        // # Copy Box code
        // # zh_CN 复制 Box 码
        // #tr gtnr.line.box_copy_tip
        // # Copy this line in Box format. Import either format into an empty line.
        // # zh_CN 复制为 Box 格式。空白方案可直接粘贴 Box 或 GTNR 工序码。
        page.child(
            gatedButton(
                () -> tr("gtnr.line.box_copy"),
                154,
                186,
                78,
                () -> !plan.steps.isEmpty(),
                () -> tr("gtnr.line.box_copy_tip"),
                () -> copy(true)).name("line_copy_box"));

        // #tr gtnr.line.double_tip
        // # Double the parallel count of every step
        // # zh_CN 各道工序的并行数翻倍
        page.child(gatedButton(() -> "×2", 142, 21, 22, this::editable, () -> tr("gtnr.line.double_tip"), () -> {
            feedback = 0;
            session.send(DOUBLE, 0);
        }));
        // #tr gtnr.line.halve_tip
        // # Halve all parallel counts if every count is even
        // # zh_CN 所有工序并行数均为偶数时，整线减半
        page.child(gatedButton(() -> "÷2", 166, 21, 22, this::editable, () -> tr("gtnr.line.halve_tip"), () -> {
            feedback = 0;
            session.send(HALVE, 0);
        }));
        // #tr gtnr.line.paste
        // # Paste a GTNR or Box code into this empty line
        // # zh_CN 向空白方案粘贴 GTNR 或 Box 工序码
        // #tr gtnr.line.copy
        // # Copy GTNR line code
        // # zh_CN 复制 GTNR 工序码
        page.child(
            gatedAction(
                new DynamicDrawable(
                    () -> plan.steps.isEmpty() ? GTGuiTextures.OVERLAY_BUTTON_IMPORT
                        : GTGuiTextures.OVERLAY_BUTTON_EXPORT),
                192,
                21,
                18,
                () -> !plan.steps.isEmpty() || (!locked && !invalid),
                () -> tr(plan.steps.isEmpty() ? "gtnr.line.paste" : "gtnr.line.copy"),
                () -> {
                    if (plan.steps.isEmpty()) {
                        feedback = 0;
                        session.paste(getClipboard());
                    } else {
                        copy(false);
                    }
                }));
        // #tr gtnr.line.clear
        // # Clear line
        // # zh_CN 清空方案
        page.child(
            gatedAction(
                GTGuiTextures.OVERLAY_BUTTON_CROSS,
                214,
                21,
                18,
                this::editable,
                () -> tr("gtnr.line.clear"),
                clear::openPanel).name("line_clear_current"));

        // #tr gtnr.line.detect
        // # Detect step
        // # zh_CN 检测工序
        // #tr gtnr.line.detect_help
        // # Put a GT machine and example inputs into the input buses and hatches. No material is used.
        // # zh_CN 将 GT 主机和配方原料放入输入总线及输入仓，检测不消耗材料。
        page.child(
            gatedButton(
                () -> tr("gtnr.line.detect"),
                142,
                43,
                90,
                () -> !locked && !invalid,
                () -> tr("gtnr.line.detect_help"),
                () -> {
                    feedback = 0;
                    session.send(DETECT, 0);
                }).setEnabledIf(w -> !locked));
        // #tr gtnr.line.balance
        // # Auto-balance
        // # zh_CN 自动配平
        page.child(gatedButton(() -> tr("gtnr.line.balance"), 142, 64, 90, this::editable, () -> "", () -> {
            feedback = 0;
            session.send(BALANCE, 0);
        }).name("line_balance")
            .setEnabledIf(w -> !locked));
        // #tr gtnr.line.encode
        // # Machine
        // # zh_CN 机器写入
        page.child(
            gatedButton(
                () -> tr("gtnr.line.encode"),
                142,
                43,
                90,
                this::canWritePattern,
                this::encodeTooltip,
                () -> openForCurrentLine(export)).setEnabledIf(w -> locked));
        // #tr gtnr.line.unlock
        // # Unlock
        // # zh_CN 解锁编辑
        page.child(button(() -> tr("gtnr.line.unlock"), 142, 64, 90, () -> {
            feedback = 0;
            session.send(LOCK, 0);
        }).setEnabledIf(w -> locked));
        page.child(button(() -> tr("gtnr.line.result"), 142, 85, 90, () -> pages.setPage(2)));

        page.child(
            new Widget<>().pos(142, 112)
                .size(16)
                .overlay(
                    new DynamicDrawable(
                        () -> locked ? GTGuiTextures.OVERLAY_BUTTON_RECIPE_LOCKED
                            : hardware.accepts(plan) ? GTGuiTextures.OVERLAY_BUTTON_CHECKMARK
                                : GTGuiTextures.OVERLAY_BUTTON_CROSS)));
        // #tr gtnr.line.ready
        // # Valid line
        // # zh_CN 工序有效
        // #tr gtnr.line.check
        // # Check line
        // # zh_CN 待检查
        // #tr gtnr.line.state_locked
        // # Locked
        // # zh_CN 已锁定
        page.child(
            label(
                () -> tr(
                    locked ? "gtnr.line.state_locked" : hardware.accepts(plan) ? "gtnr.line.ready" : "gtnr.line.check"),
                162,
                114,
                70));
        page.child(
            IKey.dynamic(this::message)
                .asWidget()
                .pos(142, 132)
                .size(90, 52)
                .textAlign(Alignment.TopLeft)
                .scale(0.8f)
                .color(TEXT)
                .shadow(false)
                .tooltipAutoUpdate(true)
                .tooltipBuilder(t -> {
                    String msg = message();
                    if (!msg.isEmpty()) t.addLine(msg);
                }));
        return page;
    }

    private void moveStep(int index, int offset) {
        if (locked || index < 0 || index >= plan.steps.size()) return;
        int target = index + offset;
        if (target < 0 || target >= plan.steps.size()) return;
        feedback = 0;
        selected = index;
        pendingSelect = target;
        session.send(MOVE, offset);
    }

    private void openStep(int index, IPanelHandler panel) {
        if (index < 0 || index >= plan.steps.size()) return;
        detailError = "";
        select(index);
        panel.openPanel();
    }

    private ModularPanel detailPanel(ModularPanel parent, IPanelHandler panelHandler) {
        var dialog = dialog("line_details", parent, 224, 212);
        dialog
            .child(gatedButton(() -> "◀", 8, 5, 16, () -> selected > 0, () -> "", () -> navigateStep(-1)).size(16, 15));
        dialog.child(
            gatedButton(() -> "▶", 26, 5, 16, () -> selected + 1 < plan.steps.size(), () -> "", () -> navigateStep(1))
                .size(16, 15));
        dialog.child(label(this::detailTitle, 46, 7, 154));
        dialog.child(
            ButtonWidget.panelCloseButton()
                .name("line_close_details"));

        detailList = materialList(8, 24, 208, 114);
        dialog.child(detailList);
        rebuildDetailList(true);

        dialog.child(
            icon(() -> selectedMachine, 8, 146).tooltipAutoUpdate(true)
                .tooltipBuilder(t -> {
                    var step = currentStep();
                    if (step != null) {
                        var source = step.recipe();
                        int mod = source.module();
                        int need = source.moduleLevel();
                        t.addLine(source.displayName());
                        t.addLine(
                            new ItemStack(BlockLoader.lineModule, 1, BlockLineModule.moduleMeta(mod, need))
                                .getDisplayName());
                    }
                }));
        dialog.child(
            label(
                () -> currentStep() == null ? ""
                    : currentStep().recipe()
                        .displayName(),
                31,
                143,
                184));
        // #tr gtnr.line.single_run
        // # Per run: %s EU/t · %s tick (%s s)
        // # zh_CN 单次：%s EU/t · %s tick（%s s）
        dialog.child(label(() -> {
            var step = currentStep();
            if (step == null) return "";
            var recipe = step.recipe()
                .source();
            return tr(
                "gtnr.line.single_run",
                formatNumber(recipe.mEUt),
                formatNumber(recipe.mDuration),
                formatSeconds(recipe.mDuration));
        }, 31, 155, 184));

        // #tr gtnr.line.multiplier
        // # Parallel
        // # zh_CN 工序并行
        dialog.child(label(() -> tr("gtnr.line.multiplier"), 8, 177, 52).tooltipBuilder(this::parallelTooltip));
        countField = new TextFieldWidget() {

            @Override
            public @NotNull Result onKeyPressed(char character, int keyCode) {
                if (isFocused() && (keyCode == Keyboard.KEY_RETURN || keyCode == Keyboard.KEY_NUMPADENTER)) {
                    super.onKeyPressed(character, keyCode);
                    applyDetailMultiplier(panelHandler);
                    return Result.SUCCESS;
                }
                detailError = "";
                return super.onKeyPressed(character, keyCode);
            }
        }.value(count)
            .numbersLong(() -> 1L, () -> (long) maxStepRuns())
            .usingScrollStep()
            .setMaxLength(formatNumber(LinePlan.MAX_RUNS).length())
            .autoUpdateOnChange(true)
            .pos(62, 174)
            .size(86, 18)
            .setEnabledIf(w -> editable());
        dialog.child(countField);
        dialog.child(label(count::getStringValue, 66, 177, 78).setEnabledIf(w -> locked));
        // #tr gtnr.line.apply
        // # Apply
        // # zh_CN 应用
        dialog.child(
            gatedButton(
                () -> tr("gtnr.line.apply"),
                152,
                174,
                64,
                this::editable,
                () -> "",
                () -> applyDetailMultiplier(panelHandler)).name("line_apply"));
        // #tr gtnr.line.parallel_hint
        // # Each step runs this many times per batch.
        // # zh_CN 工序并行数决定这一批执行该工序几次。
        dialog.child(
            label(() -> detailError.isEmpty() ? tr("gtnr.line.parallel_hint") : detailError, 8, 196, 208)
                .tooltipBuilder(this::parallelTooltip));
        return dialog;
    }

    private void navigateStep(int delta) {
        int next = selected + delta;
        if (next < 0 || next >= plan.steps.size()) return;
        detailError = "";
        select(next);
        stepPage = selected / STEP_ROWS;
    }

    private void applyDetailMultiplier(IPanelHandler panelHandler) {
        if (!editable() || currentStep() == null) return;
        int limit = maxStepRuns();
        String raw = countField != null ? countField.getText()
            .trim()
            .replace(",", "")
            : count.getStringValue()
                .trim();
        String source = raw.isEmpty() ? count.getStringValue()
            .trim() : raw;
        try {
            long parsed = Long.parseLong(source);
            if (parsed < 1 || parsed > limit) {
                // #tr gtnr.line.multiplier_range
                // # Enter a parallel count from 1 to %s.
                // # zh_CN 请输入 1 到 %s 之间的并行数。
                detailError = tr("gtnr.line.multiplier_range", formatNumber(limit));
                return;
            }
            detailError = "";
            feedback = 0;
            session.send(EDIT, (int) parsed);
            panelHandler.closePanel();
        } catch (NumberFormatException error) {
            detailError = tr("gtnr.line.multiplier_range", formatNumber(limit));
        }
    }

    private int maxStepRuns() {
        var step = currentStep();
        int cap = hardware.runLimit() > 0 ? hardware.runLimit() : LinePlan.MAX_RUNS;
        if (step == null) return Math.max(1, cap);
        int other = Math.max(0, plan.runs - step.runs());
        return Math.max(1, Math.min(LinePlan.MAX_RUNS, cap - other));
    }

    private int previewRuns() {
        var step = currentStep();
        if (step == null) return 1;
        try {
            long parsed = Long.parseLong(
                count.getStringValue()
                    .trim());
            if (parsed >= 1 && parsed <= LinePlan.MAX_RUNS) return (int) parsed;
        } catch (NumberFormatException ignored) {}
        return step.runs();
    }

    private LinePlan.Step currentStep() {
        return selected >= 0 && selected < plan.steps.size() ? plan.steps.get(selected) : null;
    }

    private String detailTitle() {
        if (selected < 0 || selected >= plan.steps.size()) return tr("gtnr.line.details");
        String product = selected < products.size() ? products.get(selected)
            .getDisplayName() : "";
        return "#" + (selected + 1) + "/" + plan.steps.size() + " " + product;
    }

    private ModularPanel confirmClear(ModularPanel parent, IPanelHandler handler) {
        var dialog = dialog("line_clear", parent, 194, 72);
        // #tr gtnr.line.confirm_clear
        // # Remove all steps from line %s?
        // # zh_CN 确定要清除方案 %s 中的全部工序吗？
        dialog.child(label(() -> tr("gtnr.line.confirm_clear", slot + 1), 10, 14, 174));
        dialog.child(button(() -> tr("gtnr.line.clear"), 10, 42, 82, () -> {
            feedback = 0;
            session.send(RESET, 0);
            handler.closePanel();
        }).name("line_clear_confirm"));
        // #tr gtnr.line.cancel
        // # Cancel
        // # zh_CN 取消
        dialog.child(button(() -> tr("gtnr.line.cancel"), 102, 42, 82, handler::closePanel));
        return dialog;
    }

    private static void openForCurrentLine(IPanelHandler handler) {
        // These dialogs capture the line and revision at opening. Discard a previous line's view.
        handler.deleteCachedPanel();
        handler.openPanel();
    }

    private static int presetStatus(LinePlan draft, LineHardware frame) {
        if (draft == null || !draft.executable()) return PRESET_UNAVAILABLE;
        if (draft.steps.size() > frame.stepLimit() || draft.runs > frame.runLimit()) return PRESET_CAPACITY;
        return 0;
    }

    private String presetMessage(int code) {
        return switch (code) {
            // #tr gtnr.line.preset_unavailable
            // # The recipes for this preset are unavailable.
            // # zh_CN 当前环境缺少预设所需的配方，无法载入。
            case PRESET_UNAVAILABLE -> tr("gtnr.line.preset_unavailable");
            // #tr gtnr.line.preset_capacity
            // # Capacity exceeded. Current limits are %s steps and %s parallels.
            // # zh_CN 容量不足。当前最多 %s 道工序、%s 总并行。
            case PRESET_CAPACITY -> tr(
                "gtnr.line.preset_capacity",
                hardware.stepLimit(),
                formatNumber(hardware.runLimit()));
            // #tr gtnr.line.preset_occupied
            // # Select an empty line. Presets cannot overwrite a saved line.
            // # zh_CN 当前方案已有内容或已锁定，请先选择空白方案。
            case PRESET_OCCUPIED -> tr("gtnr.line.preset_occupied");
            // #tr gtnr.line.preset_loaded
            // # Loaded as a draft. Check the final recipe before locking.
            // # zh_CN 已载入草稿，请核对最终配方后再锁定。
            case PRESET_LOADED -> tr("gtnr.line.preset_loaded");
            default -> "";
        };
    }

    private final class PresetPicker {

        private final int target = slot, version = revision;
        private final ListWidget<IWidget, ?> preview = materialList(97, 51, 135, 112);
        private LinePreset choice;
        private LinePlan draft;

        private ModularPanel build(ModularPanel parent, IPanelHandler handler, boolean client) {
            var panel = dialog("line_presets", parent, 240, 212);
            panel.child(label(() -> tr("gtnr.line.presets") + "  ·  " + tr("gtnr.line.plan", target + 1), 8, 7, 210));
            panel.child(
                ButtonWidget.panelCloseButton()
                    .name("line_presets_close"));
            for (LinePreset preset : LinePreset.values()) {
                panel.child(
                    new ButtonWidget<>().name("line_preset_" + preset.name())
                        .pos(8, 25 + preset.ordinal() * 20)
                        .size(83, 19)
                        .background(
                            new DynamicDrawable(
                                () -> choice == preset ? GTGuiTextures.BUTTON_STANDARD_PRESSED
                                    : GTGuiTextures.BUTTON_STANDARD))
                        .overlay(
                            IKey.dynamic(preset::displayName)
                                .scale(0.85f))
                        .tooltipBuilder(t -> {
                            t.addLine(preset.displayName());
                            String hint = processHint(preset);
                            if (!hint.isEmpty()) t.addLine(hint);
                        })
                        .onMousePressed(mouse -> {
                            if (mouse == 0 && choice != preset) selectPreset(preset);
                            return true;
                        }));
            }
            panel.child(
                label(
                    () -> draft == null ? ""
                        : tr("gtnr.line.slot_summary", draft.steps.size(), formatNumber(draft.runs)),
                    97,
                    25,
                    135));
            // #tr gtnr.line.preset_parts
            // # Required core and modules
            // # zh_CN 所需核心与模块
            panel.child(label(() -> draft == null ? "" : tr("gtnr.line.preset_parts"), 97, 38, 135));
            panel.child(preview);
            panel.child(paragraph(this::notice, 8, 166, 224, 19));
            panel.child(button(() -> tr("gtnr.line.cancel"), 8, 186, 83, handler::closePanel));
            // #tr gtnr.line.preset_import
            // # Load into line %s
            // # zh_CN 载入方案 %s 草稿
            panel.child(
                gatedButton(
                    () -> tr("gtnr.line.preset_import", target + 1),
                    97,
                    186,
                    135,
                    this::canLoad,
                    this::notice,
                    () -> {
                        feedback = 0;
                        session.send(LOAD_PRESET, choice.ordinal());
                        handler.closePanel();
                    }).name("line_preset_load"));
            if (client) selectPreset(LinePreset.NETHERITE);
            return panel;
        }

        private boolean canLoad() {
            return slot == target && revision == version
                && !invalid
                && !locked
                && plan.steps.isEmpty()
                && presetStatus(draft, hardware) == 0;
        }

        private static String processHint(LinePreset preset) {
            // #tr gtnr.line.preset_water_hint
            // # Fixed batches account for supplies and success rates. Keep the marked items in the inputs.
            // # zh_CN 净化水按固定批次折算耗材和成功率，标注「常驻」的物品须留在输入端。
            if (preset == LinePreset.PURIFIED_WATER) return tr("gtnr.line.preset_water_hint");
            // #tr gtnr.line.preset_naquadah_hint
            // # Keep a Neutron Activator and an IV Neutron Accelerator at the inputs.
            // # zh_CN 硅岩线需要在输入端常驻中子活化器和 IV 中子加速器，各线程共用。
            if (preset == LinePreset.NAQUADAH) return tr("gtnr.line.preset_naquadah_hint");
            return "";
        }

        private String notice() {
            if (target != slot || version != revision) return tr("gtnr.line.stale");
            if (invalid) return tr("gtnr.line.invalid");
            if (locked || !plan.steps.isEmpty()) return presetMessage(PRESET_OCCUPIED);
            int status = presetStatus(draft, hardware);
            if (status != 0) return presetMessage(status);
            String hint = processHint(choice);
            if (!hint.isEmpty()) return hint;
            if (!draft.retained.isEmpty()) return tr("gtnr.line.retained") + " " + tr("gtnr.line.retained_hint");
            // #tr gtnr.line.preset_missing
            // # Load the draft now. Install the missing parts marked in gold before locking it.
            // # zh_CN 可先载入草稿，锁定前请补齐金色标记的核心或模块。
            // #tr gtnr.line.preset_ready
            // # The draft stays editable and will not run until locked.
            // # zh_CN 草稿可自由编辑，锁定后才开始生产。
            return tr(hardware.accepts(draft) ? "gtnr.line.preset_ready" : "gtnr.line.preset_missing");
        }

        private void selectPreset(LinePreset preset) {
            choice = preset;
            draft = preset.plan();
            preview.removeAll();
            if (draft == null || !draft.executable()) {
                preview.child(
                    new ParentWidget<>().size(130, 44)
                        .child(paragraph(() -> presetMessage(PRESET_UNAVAILABLE), 0, 0, 130, 44)));
            } else {
                addRequiredParts();
                preview.child(
                    new ParentWidget<>().size(130, 14)
                        .child(
                            label(
                                () -> tr("gtnr.line.output") + " "
                                    + draft.outputs.size()
                                    + " · "
                                    + tr("gtnr.line.input")
                                    + " "
                                    + draft.inputs.size()
                                    + (draft.retained.isEmpty() ? ""
                                        : " " + tr("gtnr.line.retained") + draft.retained.size()),
                                0,
                                1,
                                130).tooltipBuilder(
                                    t -> {
                                        if (!draft.retained.isEmpty()) t.addLine(IKey.lang("gtnr.line.retained_hint"));
                                    })));
                var product = preset.product();
                preview.child(materialRow(new Row(product, draft.outputs.get(product), "+ ", 10000), 130, () -> 1));
                draft.outputs.forEach(
                    (key, n) -> {
                        if (!product.equals(key))
                            preview.child(materialRow(new Row(key, n, "+ ", 10000), 130, () -> 1));
                    });
                preview.child(
                    new ParentWidget<>().size(130, 14)
                        .child(label(() -> tr("gtnr.line.input"), 0, 1, 130)));
                draft.inputs
                    .forEach((key, n) -> preview.child(materialRow(new Row(key, n, "− ", 10000), 130, () -> 1)));
                draft.retained.forEach((key, n) -> preview.child(materialRow(Row.retained(key, n), 130, () -> 1)));
            }
            if (preview.isValid()) {
                preview.scheduleResize();
                preview.getScrollData()
                    .scrollTo(preview.getScrollArea(), 0);
            }
        }

        private void addRequiredParts() {
            int core = draft.minimumCore, expansion = 0;
            while (core < BlockLineModule.CORE_COUNT
                && presetStatus(draft, new LineHardware(core, 0)) == PRESET_CAPACITY) core++;
            if (core == BlockLineModule.CORE_COUNT) {
                while (expansion < 2 && presetStatus(draft, LineHardware.withCapacity(expansion)) == PRESET_CAPACITY)
                    expansion++;
            }
            List<Integer> parts = new ArrayList<>();
            parts.add(core - 1);
            for (int i = 0; i < LineRecipe.GROUPS.size(); i++) {
                int level = draft.required(i);
                if (level > 0) parts.add(BlockLineModule.moduleMeta(i, level));
            }
            if (expansion > 0) parts.add(BlockLineModule.moduleMeta(LineHardware.CAPACITY, expansion));
            var row = new ParentWidget<>().size(130, 20 * ((parts.size() + 6) / 7));
            for (int i = 0; i < parts.size(); i++) {
                int meta = parts.get(i);
                var stack = new ItemStack(BlockLoader.lineModule, 1, meta);
                boolean installed = i == 0 ? hardware.core() >= core
                    : hardware.level(BlockLineModule.moduleIndex(meta)) >= BlockLineModule.moduleLevel(meta);
                row.child(
                    icon(() -> stack, i % 7 * 18, i / 7 * 20)
                        .background(installed ? GTGuiTextures.SLOT_ITEM_STANDARD : GTGuiTextures.SLOT_ITEM_GOLD)
                        .tooltipBuilder(t -> t.addLine(stack.getDisplayName())));
            }
            preview.child(row);
        }
    }

    private ParentWidget<?> summary(IPanelHandler export) {
        var page = page("line_summary");
        // #tr gtnr.line.input
        // # Net inputs
        // # zh_CN 净输入
        // #tr gtnr.line.retained
        // # {\\DARK_AQUA}[Keep]{\\RESET}
        // # zh_CN {\\DARK_AQUA}【常驻】{\\RESET}
        // #tr gtnr.line.retained_hint
        // # Keep these at the inputs. Threads share them. AE2 patterns exclude them.
        // # zh_CN 必须留在输入端，多个线程共用，不消耗，也不写入 AE2 样板。
        page.child(label(() -> tr("gtnr.line.input"), 0, 1, 114).setEnabledIf(w -> retained.isEmpty()));
        page.child(inputTab(false));
        page.child(inputTab(true));
        // #tr gtnr.line.output
        // # Net outputs
        // # zh_CN 净输出
        page.child(label(() -> tr("gtnr.line.output"), 118, 1, 114));

        inputsList = materialList(0, 15, 113, 114);
        outputsList = materialList(119, 15, 113, 114);
        page.child(inputsList);
        page.child(outputsList);
        rebuildSummaryLists(true);

        // #tr gtnr.line.raw_work
        // # Base batch: %s EU · %s ticks
        // # zh_CN 每批基础耗电 %s EU · 基础耗时 %s tick
        // #tr gtnr.line.raw_work_tip
        // # Add all step power draws and multiply by the adjusted batch time. See Rates in the guide.
        // # zh_CN 各工序功率相加，再乘按工序并行折算的总耗时。详见手册的「能耗」页。
        page.child(
            label(
                () -> plan.steps.isEmpty() ? ""
                    : tr("gtnr.line.raw_work", formatNumber(plan.energy), formatNumber(plan.workTicks)),
                0,
                133,
                BODY_WIDTH).tooltipBuilder(
                    t -> { if (!plan.steps.isEmpty()) t.addLine(IKey.lang("gtnr.line.raw_work_tip")); }));
        page.child(label(this::rate, 0, 149, BODY_WIDTH).tooltipBuilder(this::rateTooltip));
        page.child(label(this::message, 0, 165, BODY_WIDTH));

        // #tr gtnr.line.edit_short
        // # Steps
        // # zh_CN 工序
        page.child(button(() -> tr("gtnr.line.edit_short"), 0, 186, 40, () -> pages.setPage(1)));
        page.child(
            gatedButton(
                () -> tr("gtnr.line.encode"),
                42,
                186,
                64,
                this::canWritePattern,
                this::encodeTooltip,
                () -> openForCurrentLine(export)).name("line_encode_filters"));
        // #tr gtnr.line.encode_quick
        // # Quick
        // # zh_CN 背包快写
        // #tr gtnr.line.encode_quick_tip
        // # Write all outputs to a blank pattern in your inventory immediately.
        // # zh_CN 立即将所有净产物写入背包中的一张空白样板。
        page.child(
            gatedButton(
                () -> tr("gtnr.line.encode_quick"),
                108,
                186,
                59,
                this::canEncode,
                () -> canEncode() ? tr("gtnr.line.encode_quick_tip") : encodeTooltip(),
                () -> {
                    feedback = 0;
                    session.send(ENCODE, 0);
                }).name("line_encode"));
        // #tr gtnr.line.lock
        // # Lock
        // # zh_CN 锁定配方
        page.child(
            gatedButton(
                () -> tr(locked ? "gtnr.line.unlock" : "gtnr.line.lock"),
                169,
                186,
                63,
                () -> !invalid && (locked || hardware.accepts(plan)),
                () -> locked || hardware.accepts(plan) ? "" : status(),
                () -> {
                    feedback = 0;
                    session.send(LOCK, 0);
                }).name("line_lock")
                    .setEnabledIf(w -> !(invalid && !locked)));
        // #tr gtnr.line.reset
        // # Clear line
        // # zh_CN 清除失效方案
        page.child(button(() -> tr("gtnr.line.reset"), 169, 186, 63, () -> {
            feedback = 0;
            session.send(RESET, 0);
        }).setEnabledIf(w -> invalid && !locked));
        return page;
    }

    private ButtonWidget<?> inputTab(boolean keep) {
        return new ButtonWidget<>().pos(keep ? 54 : 0, 0)
            .size(keep ? 59 : 53, 14)
            .name(keep ? "line_retained" : "line_consumed")
            .setEnabledIf(w -> !retained.isEmpty())
            .background(
                new DynamicDrawable(
                    () -> showRetained == keep ? GTGuiTextures.BUTTON_STANDARD_PRESSED : GTGuiTextures.BUTTON_STANDARD))
            .overlay(
                IKey.dynamic(() -> keep ? tr("gtnr.line.retained") + " " + retained.size() : tr("gtnr.line.input"))
                    .scale(0.8f))
            .tooltipBuilder(t -> t.addLine(IKey.lang(keep ? "gtnr.line.retained_hint" : "gtnr.line.input")))
            .onMousePressed(mouse -> {
                if (mouse == 0 && showRetained != keep) {
                    showRetained = keep;
                    rebuildMaterialList(inputsList, keep ? retained : inputs, 109, () -> 1, true);
                }
                return true;
            });
    }

    private boolean canEncode() {
        return locked && hardware.accepts(plan) && !plan.inputs.isEmpty() && !plan.outputs.isEmpty();
    }

    private boolean canWritePattern() {
        return canEncode() && canChangeModules;
    }

    private String encodeTooltip() {
        if (!locked) {
            // #tr gtnr.line.encode_need_lock
            // # Lock this line before encoding an AE2 pattern.
            // # zh_CN 请先锁定方案再写入 AE2 样板。
            return tr("gtnr.line.encode_need_lock");
        }
        if (plan.outputs.isEmpty() || plan.inputs.isEmpty()) {
            // #tr gtnr.line.encode_no_output
            // # An AE2 pattern needs both inputs and outputs.
            // # zh_CN AE2 样板必须同时有净输入和净输出。
            return tr("gtnr.line.encode_no_output");
        }
        // #tr gtnr.line.encode_wait
        // # Wait for all batches to finish before encoding in the machine.
        // # zh_CN 等全部批次完成并交付产物后，才能在机器内写入样板。
        if (!canChangeModules) return tr("gtnr.line.encode_wait");
        // #tr gtnr.line.encode_machine_tip
        // # Choose outputs and encode a pattern from an input bus in 100 ticks.
        // # zh_CN 选择产物，使用输入总线中的样板，100 tick 后从输出总线取回。
        return canEncode() ? tr("gtnr.line.encode_machine_tip") : status();
    }

    private ModularPanel patternPanel(ModularPanel parent, IPanelHandler handler) {
        var panel = dialog("line_pattern", parent, 240, 212);
        int openedSlot = slot, openedRevision = revision;
        // #tr gtnr.line.pattern_title
        // # AE2 outputs for line %s
        // # zh_CN 方案 %s · 选择写入 AE2 样板的产物
        panel.child(label(() -> tr("gtnr.line.pattern_title", openedSlot + 1), 9, 7, 211));
        panel.child(
            ButtonWidget.panelCloseButton()
                .name("line_pattern_close"));

        List<Row> items = new ArrayList<>(), fluids = new ArrayList<>();
        plan.outputs.forEach((key, amount) -> {
            var rows = key.fluid() ? fluids : items;
            rows.add(new Row(key, amount, "#" + (rows.size() + 1) + " ", 10000));
        });
        // #tr gtnr.line.pattern_items
        // # Items (%s)
        // # zh_CN 物品（%s）
        var itemFilter = outputFilter(panel, items, 8, "gtnr.line.pattern_items", "line_item_filter");
        // #tr gtnr.line.pattern_fluids
        // # Fluids (%s)
        // # zh_CN 流体（%s）
        var fluidFilter = outputFilter(panel, fluids, 123, "gtnr.line.pattern_fluids", "line_fluid_filter");
        // #tr gtnr.line.pattern_syntax
        // # Use 1,3-5 for a selection. Leave blank for all or enter 0 for none.
        // # zh_CN 分别填写序号，如 1,3-5。留空全选，填 0 跳过该类。
        // #tr gtnr.line.pattern_hint
        // # Place a blank or encoded pattern in an input bus. The machine overwrites it and outputs it after 100 ticks.
        // # zh_CN 输入总线可放空白或已编码样板。机器将覆盖原内容，100 tick 后送到输出总线。
        // #tr gtnr.line.pattern_error
        // # Select at least one output. Check for invalid or repeated numbers.
        // # zh_CN 请至少选择一项产物，检查序号是否重复或越界。
        StringValue note = new StringValue("");
        panel.child(paragraph(() -> tr("gtnr.line.pattern_syntax"), 9, 121, 222, 21));
        panel.child(
            paragraph(
                () -> note.getStringValue()
                    .isEmpty() ? tr("gtnr.line.pattern_hint") : note.getStringValue(),
                9,
                145,
                222,
                32));
        panel.child(button(() -> tr("gtnr.line.cancel"), 8, 185, 107, handler::closePanel));
        panel.child(button(() -> tr("gtnr.line.encode"), 123, 185, 109, () -> {
            if (revision != openedRevision || slot != openedSlot || !canWritePattern()) {
                note.setStringValue(tr("gtnr.line.stale"));
                return;
            }
            String solids = itemFilter.getText()
                .trim(),
                liquids = fluidFilter.getText()
                    .trim();
            if (ProductionLinePattern.selectedOutputs(plan, solids, liquids)
                .isEmpty()) {
                note.setStringValue(tr("gtnr.line.pattern_error"));
                return;
            }
            feedback = 0;
            session.writePattern(solids, liquids);
            handler.closePanel();
        }).name("line_pattern_write"));
        return panel;
    }

    private static TextFieldWidget outputFilter(ModularPanel panel, List<Row> rows, int x, String title, String name) {
        panel.child(label(() -> tr(title, rows.size()), x, 22, 109));
        var list = materialList(x, 35, 109, 61);
        panel.child(list);
        rebuildMaterialList(list, rows, 105, () -> 1, true);
        var field = new TextFieldWidget().value(new StringValue(""))
            .autoUpdateOnChange(true)
            .setMaxLength(ProductionLinePattern.MAX_FILTER_LENGTH)
            .name(name)
            .pos(x, 99)
            .size(109, 18);
        panel.child(field);
        return field;
    }

    private ParentWidget<?> modules() {
        var page = page("line_modules");
        page.child(socket(ProductionLineController.CORE, 52, 53));
        for (int i = 0; i < LineHardware.EFFICIENCY; i++) {
            int ring = LineHardware.minimumCore(i);
            int radius = switch (ring) {
                case 1 -> 23;
                case 2 -> 39;
                default -> 50;
            };
            double angle = (i == 10 ? Math.PI : (i % 4 - 1) * Math.PI / 2) + (ring == 2 ? Math.PI / 4 : 0);
            page.child(
                socket(
                    i,
                    52 + (int) Math.round(radius * Math.cos(angle)),
                    53 + (int) Math.round(radius * Math.sin(angle))));
        }

        page.child(label(this::moduleTitle, 127, 3, 105));
        page.child(label(this::moduleStatus, 127, 16, 105));
        for (int i = 0; i < 6; i++) {
            int row = i;
            page.child(label(() -> moduleDescription(row), 127, 31 + i * 10, 105));
        }
        page.child(socket(LineHardware.EFFICIENCY, 117, 101));
        page.child(socket(LineHardware.CAPACITY, 156, 101));
        page.child(socket(ProductionLineController.POWER, 195, 101));
        // #tr gtnr.line.efficiency
        // # EU
        // # zh_CN 能效
        page.child(label(() -> tr("gtnr.line.efficiency"), 137, 104, 19));
        // #tr gtnr.line.capacity
        // # Cap
        // # zh_CN 扩容
        page.child(label(() -> tr("gtnr.line.capacity"), 176, 104, 19).tooltipBuilder(this::parallelTooltip));
        // #tr gtnr.line.supply
        // # Pwr
        // # zh_CN 供电
        page.child(label(() -> tr("gtnr.line.supply"), 215, 104, 17).tooltipBuilder(this::powerTooltip));

        for (int i = 0; i < BlockLineModule.CORE_COUNT; i++) {
            int tier = i + 1;
            String numeral = "I".repeat(tier);
            var indicator = new ParentWidget<>().pos(5 + i * 38, 101)
                .size(36, 18)
                .setEnabledIf(w -> canChangeModules);
            indicator.child(
                new Widget<>().size(16)
                    .pos(0, 1)
                    .overlay(
                        new DynamicDrawable(
                            () -> hardware.core() >= tier ? GTGuiTextures.OVERLAY_BUTTON_CHECKMARK
                                : GTGuiTextures.OVERLAY_BUTTON_RECIPE_LOCKED)));
            indicator.child(label(() -> numeral, 17, 3, 19));
            page.child(indicator.tooltipBuilder(t -> t.addLine(IKey.lang("gtnr.line.ring_unlock_" + tier))));
        }
        // #tr gtnr.line.modules_busy
        // # Running
        // # zh_CN 运行中锁定
        page.child(
            new Widget<>().pos(1, 103)
                .size(16)
                .overlay(GTGuiTextures.OVERLAY_BUTTON_RECIPE_LOCKED)
                .setEnabledIf(w -> !canChangeModules));
        page.child(label(() -> tr("gtnr.line.modules_busy"), 19, 105, 99).setEnabledIf(w -> !canChangeModules));
        return page;
    }

    private ParentWidget<?> guide() {
        var page = page("line_guide");
        var chapters = new PagedWidget.Controller();
        // #tr gtnr.line.wiki.start
        // # Start
        // # zh_CN 入门
        // #tr gtnr.line.wiki.build
        // # Build
        // # zh_CN 搭建
        // #tr gtnr.line.wiki.steps
        // # Steps
        // # zh_CN 工序
        // #tr gtnr.line.wiki.rates
        // # Rates
        // # zh_CN 能耗
        // #tr gtnr.line.wiki.parts
        // # Parts
        // # zh_CN 模块
        String[] labels = { "gtnr.line.wiki.start", "gtnr.line.wiki.build", "gtnr.line.wiki.steps",
            "gtnr.line.wiki.rates", "gtnr.line.wiki.parts", "AE2" };
        for (int i = 0; i < labels.length; i++) {
            page.child(
                new PageButton(i, chapters).name("line_chapter_" + i)
                    .pos(i * 39, 0)
                    .size(37, 18)
                    .background(true, GTGuiTextures.BUTTON_STANDARD_PRESSED)
                    .background(false, GTGuiTextures.BUTTON_STANDARD)
                    .overlay(i == 5 ? IKey.str(labels[i]) : IKey.lang(labels[i])));
        }
        var book = new PagedWidget<>().controller(chapters)
            .pos(0, 23)
            .size(BODY_WIDTH, 182);
        // #tr gtnr.line.wiki.start.title
        // # From a recipe to an automated line
        // # zh_CN 从第一道工序到自动生产
        // #tr gtnr.line.wiki.start.plan
        // # Load a preset on an empty line in Edit steps. Use NEI + to add steps. Shift-click to stay in NEI.
        // # zh_CN 选空白方案，在工序编排页点「产线预设」载入草稿。也可在 NEI 配方旁点 + 添加工序，按住 Shift 点 + 可连续添加。
        // #tr gtnr.line.wiki.start.lock
        // # Lock all four lines to run them together. Each gets 1, 4 or 16 threads, for 4, 16 or 64 total.
        // # zh_CN 在最终配方页核对净输入和净输出再锁定。四套方案可同时运行，各自有 1、4 或 16 个线程，整机合计 4、16 或 64 个。编号只决定当前编辑哪套。
        // #tr gtnr.line.wiki.start.share
        // # Paste a GTNR or Box code into an empty line. The server verifies each recipe.
        // # zh_CN 工序页的导出图标可复制 GTNR 工序码，也可选「复制 Box 码」。选中空白方案再点导入图标即可粘贴，服务端会重新核对各道工序。
        book.addPage(
            chapter(
                "gtnr.line.wiki.start.title",
                "gtnr.line.wiki.start.plan",
                "gtnr.line.wiki.start.lock",
                "gtnr.line.wiki.start.share"));

        // #tr gtnr.line.wiki.build.title
        // # Assemble the machine and connect power
        // # zh_CN 搭建机架与接入电源
        // #tr gtnr.line.wiki.build.frame
        // # Center the controller in the second row of the long front wall. Fit hatches along both long walls.
        // # zh_CN 控制器在厂房正面长边中央，离地一格。前后长边同层的坚固钢机械方块可换成仓室。装一个维护仓，接好输入、输出和供电。
        // #tr gtnr.line.wiki.build.core
        // # Center the core on the Modules tab. Install matching parts. Finish all batches before swapping.
        // # zh_CN 在模块页中心放核心。核心等级越高，可用槽越多。按工序细节的提示安装加工模块。等所有批次交付完毕再换模块。
        // #tr gtnr.line.wiki.build.power
        // # With Core III, Power I enables lasers. Power II uses the owner's wireless grid without a hatch.
        // # zh_CN 装好核心 III 后，供电 I 可用激光能源仓。升级为供电 II 后直接接入机主的 GT 无线电网，可将能源仓换回机壳。
        book.addPage(
            chapter(
                "gtnr.line.wiki.build.title",
                "gtnr.line.wiki.build.frame",
                "gtnr.line.wiki.build.core",
                "gtnr.line.wiki.build.power"));

        // #tr gtnr.line.wiki.steps.title
        // # Balance a batch and set parallel counts
        // # zh_CN 配平、并行与批次
        // #tr gtnr.line.wiki.steps.detect
        // # Supply a machine and samples for detection. Include data sticks or imprints where required.
        // # zh_CN 也可把机器主机和原料样品放入输入端，点「检测工序」。有研究数据棒或印刻要求时一并放入。点击工序可改并行数。
        // #tr gtnr.line.wiki.steps.balance
        // # Auto-balance finds integer ratios. Runs of 1, 1 and 3 use 5 parallels per batch on one thread.
        // # zh_CN 自动配平会求出中间产物的整数配比。例如并行 1、1、3 的三道工序，每批共占 5 并行。一个线程执行一批，各批独立计算。
        // #tr gtnr.line.wiki.steps.flow
        // # Pool weighted outputs and round down. Leave marked items such as water treatment lenses at the inputs.
        // # zh_CN 概率产物先按概率折算，同类合计向下取整后再抵消。净化水透镜等标注「常驻」的材料须留在输入端，各线程共用，不消耗。
        book.addPage(
            chapter(
                "gtnr.line.wiki.steps.title",
                "gtnr.line.wiki.steps.detect",
                "gtnr.line.wiki.steps.balance",
                "gtnr.line.wiki.steps.flow"));

        // #tr gtnr.line.wiki.rates.title
        // # Batch power and processing time
        // # zh_CN 每批耗电和加工时间
        // #tr gtnr.line.wiki.rates.power
        // # Add all step EU/t. Each step adds floor(5000t / (1 + exp((2000 - n) / 320))) ticks for n runs.
        // # zh_CN 各工序功率直接相加。单步原耗时为 t、并行为 n，该步折算耗时为 5000t / (1 + exp((2000 - n) / 320))，向下取整后逐步相加。
        // #tr gtnr.line.wiki.rates.wired
        // # Core I has no overclock. Each 4x power increase halves time on Core II and quarters it on III.
        // # zh_CN 有线供电按所有能源仓的合计功率计算。核心 I 不超频。功率每提高到 4 倍，核心 II 耗时减半，核心 III 耗时变为四分之一。
        // #tr gtnr.line.wiki.rates.grid
        // # Wireless prepays each batch. Duration is the fifth root of base ticks, rounded down, minimum 10.
        // # zh_CN 无线供电预付整批电量，能效模块可降低耗电。基础耗时取五次方根，向下取整，至少 10 tick。电量不足时不扣料。
        book.addPage(
            chapter(
                "gtnr.line.wiki.rates.title",
                "gtnr.line.wiki.rates.power",
                "gtnr.line.wiki.rates.wired",
                "gtnr.line.wiki.rates.grid"));
        book.addPage(moduleGuide());

        // #tr gtnr.line.wiki.ae.title
        // # Encode an AE2 processing pattern
        // # zh_CN 写入 AE2 处理样板
        // #tr gtnr.line.wiki.ae.machine
        // # Lock the line. Machine overwrites a blank or encoded input pattern and outputs it after 100 ticks.
        // # zh_CN 锁定方案，把空白或已编码样板放进输入总线，选择「机器写入」。旧样板的内容会被覆盖，100 tick 后从输出总线取回。
        // #tr gtnr.line.wiki.ae.select
        // # Number items and fluids separately. Select e.g. 1,3-5, leave blank for all or use 0 for none.
        // # zh_CN 物品与流体分别从 1 编号。填写 1,3-5 可选第 1、3、4、5 项。留空全选，填 0 跳过该类。筛选只改变样板，机器仍产出全部副产物。
        // #tr gtnr.line.wiki.ae.quick
        // # Quick writes all products to a blank pattern in your inventory. AE2 needs net inputs and outputs.
        // # zh_CN 「背包快写」直接消耗背包内一张空白样板，立即写入全部净产物。AE2 方案必须同时有净输入和净输出，含流体时请用支持流体的接口。
        book.addPage(
            chapter(
                "gtnr.line.wiki.ae.title",
                "gtnr.line.wiki.ae.machine",
                "gtnr.line.wiki.ae.select",
                "gtnr.line.wiki.ae.quick"));
        page.child(book);
        return page;
    }

    private static ParentWidget<?> chapter(String title, String... sections) {
        var page = new ParentWidget<>().size(BODY_WIDTH, 182);
        page.child(
            IKey.lang(title)
                .asWidget()
                .size(BODY_WIDTH, 16)
                .textAlign(Alignment.CenterLeft)
                .color(0xFF243952)
                .shadow(false));
        for (int i = 0; i < sections.length; i++) {
            int top = 22 + i * 53;
            String section = sections[i];
            page.child(
                IKey.str(Integer.toString(i + 1))
                    .asWidget()
                    .pos(0, top)
                    .size(17, 17)
                    .background(GTGuiTextures.SLOT_ITEM_STANDARD)
                    .textAlign(Alignment.Center)
                    .color(TEXT)
                    .shadow(false));
            page.child(paragraph(() -> tr(section), 23, top + 2, BODY_WIDTH - 26, 48));
        }
        return page;
    }

    private ParentWidget<?> moduleGuide() {
        var page = new ParentWidget<>().size(BODY_WIDTH, 182);
        int[] selectedModule = { 0 };
        ItemStack[] icons = new ItemStack[LineHardware.POWER + 1];
        var list = materialList(0, 78, BODY_WIDTH, 104);
        for (int i = 0; i <= LineHardware.POWER; i++) {
            int index = i;
            ItemStack stack = new ItemStack(BlockLoader.lineModule, 1, BlockLineModule.moduleMeta(index, 1));
            icons[index] = stack;
            page.child(
                new ButtonWidget<>().name("line_guide_module_" + i)
                    .pos((i % 7) * 33, (i / 7) * 25)
                    .size(31, 23)
                    .background(
                        new DynamicDrawable(
                            () -> selectedModule[0] == index ? GTGuiTextures.BUTTON_STANDARD_PRESSED
                                : GTGuiTextures.BUTTON_STANDARD))
                    .overlay(
                        new ItemDrawable(stack).asIcon()
                            .size(16)
                            .center())
                    .tooltipBuilder(t -> t.addFromItem(stack))
                    .onMousePressed(mouse -> {
                        if (mouse == 0 && selectedModule[0] != index) {
                            selectedModule[0] = index;
                            showModuleGuide(list, index);
                        }
                        return true;
                    }));
        }
        page.child(
            label(
                () -> icons[selectedModule[0]].getDisplayName() + "  ·  "
                    + tr("gtnr.line.core", LineHardware.minimumCore(selectedModule[0])),
                1,
                53,
                BODY_WIDTH - 2));
        // #tr gtnr.line.wiki.upgrade
        // # Tier II also supports tier I recipes.
        // # zh_CN II 级模块也能执行 I 级工序。
        page.child(
            label(
                () -> selectedModule[0] < LineHardware.EFFICIENCY ? tr("gtnr.line.wiki.upgrade")
                    : tr("gtnr.line.ring_unlock_3"),
                1,
                65,
                BODY_WIDTH - 2));
        page.child(list);
        showModuleGuide(list, 0);
        return page;
    }

    private static void showModuleGuide(ListWidget<IWidget, ?> list, int index) {
        list.removeAll();
        for (int i = 1; i <= 2; i++) {
            int tier = i;
            var stack = new ItemStack(BlockLoader.lineModule, 1, BlockLineModule.moduleMeta(index, tier));
            var heading = new ParentWidget<>().size(BODY_WIDTH - 5, 20);
            heading.child(icon(() -> stack, 0, 0).tooltipBuilder(t -> t.addFromItem(stack)));
            heading.child(label(stack::getDisplayName, 23, 3, BODY_WIDTH - 30));
            list.child(heading);
            if (index == LineHardware.POWER) {
                list.child(
                    new ParentWidget<>().size(BODY_WIDTH - 6, 24)
                        .child(
                            paragraph(
                                () -> tr(tier == 1 ? "gtnr.line.laser" : "gtnr.line.wireless_help"),
                                0,
                                0,
                                BODY_WIDTH - 6,
                                24)));
            } else if (index == LineHardware.CAPACITY) {
                var frame = LineHardware.withCapacity(tier);
                addGuideRow(
                    list,
                    () -> tr("gtnr.line.slot_summary", frame.stepLimit(), formatNumber(frame.runLimit())));
            } else if (index == LineHardware.EFFICIENCY) {
                addGuideRow(list, () -> "−" + (tier * 10) + "% EU");
            } else {
                if (index == 1) addGuideRow(
                    list,
                    () -> tr(tier == 1 ? "gtnr.line.item.crafting" : "gtnr.line.item.extreme_crafting"));
                if (index == 8 && tier == 2) addGuideRow(list, () -> tr("gtnr.line.item.furnace_heat"));
                for (var pool : LineRecipe.GROUPS.get(index)) if (LineRecipe.moduleLevel(pool) == tier)
                    addGuideRow(list, () -> StatCollector.translateToLocal(pool.unlocalizedName));
            }
        }
        if (list.isValid()) {
            list.scheduleResize();
            list.getScrollData()
                .scrollTo(list.getScrollArea(), 0);
        }
    }

    private static void addGuideRow(ListWidget<IWidget, ?> list, Supplier<String> text) {
        list.child(
            new ParentWidget<>().size(BODY_WIDTH - 6, 12)
                .child(label(text, 1, 0, BODY_WIDTH - 8)));
    }

    private boolean canSwapModulesNow() {
        var tile = multiblock.getBaseMetaTileEntity();
        return tile != null && tile.isServerSide() ? multiblock.canChangeModules() : canChangeModules;
    }

    private static int moduleIndex(int socket) {
        return socket == ProductionLineController.POWER ? LineHardware.POWER : socket;
    }

    private ItemSlot socket(int index, int x, int y) {
        int type = moduleIndex(index);
        var inventory = multiblock.sockets();
        var slotObj = new ModularSlot(inventory, index) {

            @Override
            public int getItemStackLimit(ItemStack stack) {
                return 1;
            }

            @Override
            public boolean canTakeStack(EntityPlayer player) {
                return canSwapModulesNow() && super.canTakeStack(player);
            }
        }.singletonSlotGroup()
            .canDragInto(false)
            .filter(stack -> inventory.isItemValid(index, stack) && canSwapModulesNow());

        return new ItemSlot() {

            @Override
            public void buildTooltip(ItemStack stack, RichTooltip tooltip) {
                super.buildTooltip(stack, tooltip);
                appendSocketStatusTooltip(index, tooltip);
            }
        }.slot(slotObj)
            .name("line_socket_" + index)
            .pos(x, y)
            .size(18)
            .onUpdateListener(widget -> { if (widget.isHovering()) module = index; })
            .background(new DynamicDrawable(() -> {
                boolean core = index == ProductionLineController.CORE;
                if (core) return GTGuiTextures.SLOT_ITEM_DARK;
                if (hardware.level(type) < plan.required(type)) return GTGuiTextures.SLOT_ITEM_GOLD;
                return hardware.core() < LineHardware.minimumCore(type) ? GTGuiTextures.SLOT_ITEM_DARK
                    : GTGuiTextures.SLOT_ITEM_STANDARD;
            }), new DynamicDrawable(() -> {
                if (inventory.getStackInSlot(index) != null) return IDrawable.EMPTY;
                return index == ProductionLineController.CORE ? GTGuiTextures.OVERLAY_SLOT_BLOCK_STANDARD
                    : GTGuiTextures.OVERLAY_SLOT_MODULE;
            }))
            .tooltipAutoUpdate(true)
            .tooltipBuilder(t -> {
                t.addLine(
                    index == ProductionLineController.CORE ? tr("gtnr.line.core_slot")
                        : moduleIcon(index).getDisplayName());
                // #tr gtnr.line.socket
                // # Insert the matching block. Finish all batches before changing modules.
                // # zh_CN 放入对应方块。所有批次结束后才可更换模块。
                t.addLine(IKey.lang("gtnr.line.socket"));
                appendSocketStatusTooltip(index, t);
                if (index == ProductionLineController.POWER) powerTooltip(t);
                if (index == LineHardware.CAPACITY) parallelTooltip(t);
                if (index < LineHardware.EFFICIENCY) {
                    for (var pool : LineRecipe.GROUPS.get(index)) t.addLine(IKey.lang(pool.unlocalizedName));
                }
            });
    }

    private void appendSocketStatusTooltip(int index, RichTooltip tooltip) {
        if (index != ProductionLineController.CORE) {
            int type = moduleIndex(index);
            int tier = LineHardware.minimumCore(type);
            if (hardware.core() < tier) {
                tooltip.addLine("§c" + tr("gtnr.line.core", tier));
            } else if (hardware.level(type) < plan.required(type)) {
                // #tr gtnr.line.socket_need_upgrade
                // # Current line needs tier %s of this module.
                // # zh_CN 当前方案需要此模块的 %s 级版本。
                tooltip.addLine("§6" + tr("gtnr.line.socket_need_upgrade", plan.required(type)));
            }
        }
        if (!canChangeModules) {
            // #tr gtnr.line.socket_busy
            // # Active batches running; finish them before swapping modules.
            // # zh_CN 当前有批次正在运行，结束后才可更换模块。
            tooltip.addLine("§c" + tr("gtnr.line.socket_busy"));
        }
    }

    private ItemStack moduleIcon(int index) {
        ItemStack stack = multiblock.sockets()
            .getStackInSlot(index);
        if (stack != null) return stack;
        int type = moduleIndex(index);
        int meta = index == ProductionLineController.CORE ? 0 : BlockLineModule.moduleMeta(type, plan.required(type));
        return new ItemStack(BlockLoader.lineModule, 1, meta);
    }

    private String moduleTitle() {
        ItemStack installed = multiblock.sockets()
            .getStackInSlot(module);
        if (module == ProductionLineController.CORE) {
            // #tr gtnr.line.core_slot
            // # Production Matrix Core
            // # zh_CN 产线矩阵核心
            // #tr gtnr.line.core_empty
            // # Core (empty)
            // # zh_CN 矩阵核心（未安装）
            return installed == null ? tr("gtnr.line.core_empty") : installed.getDisplayName();
        }
        return installed != null ? installed.getDisplayName() : moduleIcon(module).getDisplayName();
    }

    private String moduleStatus() {
        if (module == ProductionLineController.CORE) {
            // #tr gtnr.line.core_stat
            // # %s steps · %s T/line
            // # zh_CN %s 工序 · 每套 %s 线程
            // #tr gtnr.line.core_insert
            // # Insert a core in the center
            // # zh_CN 在中心放入核心
            return hardware.core() == 0 ? tr("gtnr.line.core_insert")
                : tr("gtnr.line.core_stat", hardware.stepLimit(), hardware.threads());
        }
        // #tr gtnr.line.level
        // # Active %s / Need %s
        // # zh_CN 生效 %s / 需要 %s
        // #tr gtnr.line.core
        // # Required core: %s
        // # zh_CN 需要核心 %s
        int type = moduleIndex(module);
        int tier = LineHardware.minimumCore(type);
        if (hardware.core() < tier) return tr("gtnr.line.core", tier);
        if (type >= LineHardware.EFFICIENCY) {
            // #tr gtnr.line.module_empty
            // # Empty socket
            // # zh_CN 未安装
            // #tr gtnr.line.module_active
            // # Tier %s active
            // # zh_CN 已启用 %s 级
            return hardware.level(type) == 0 ? tr("gtnr.line.module_empty")
                : tr("gtnr.line.module_active", hardware.level(type));
        }
        return tr("gtnr.line.level", hardware.level(type), plan.required(type));
    }

    private String moduleDescription(int row) {
        if (module == ProductionLineController.CORE) {
            // #tr gtnr.line.core_runs
            // # Max parallel %s
            // # zh_CN 总并行上限 %s
            // #tr gtnr.line.base_oc
            // # No overclock
            // # zh_CN 不超频
            // #tr gtnr.line.standard_oc
            // # Normal overclock
            // # zh_CN 普通超频
            // #tr gtnr.line.perfect_oc
            // # Perfect overclock
            // # zh_CN 无损超频
            // #tr gtnr.line.wireless_active
            // # GT wireless grid
            // # zh_CN 机主无线电网供电
            // #tr gtnr.line.ring_unlock_1
            // # Unlocks inner ring (4)
            // # zh_CN 解锁内圈 4 个模块槽
            // #tr gtnr.line.ring_unlock_2
            // # Unlocks inner + mid (8)
            // # zh_CN 解锁内中两圈 8 个槽
            // #tr gtnr.line.ring_unlock_3
            // # Unlocks all sockets
            // # zh_CN 解锁全部模块与性能槽
            return switch (row) {
                case 0 -> hardware.core() == 0 ? "" : tr("gtnr.line.core_runs", formatNumber(hardware.runLimit()));
                case 1 -> hardware.wireless() ? tr("gtnr.line.wireless_active") : switch (hardware.core()) {
                        case 1 -> tr("gtnr.line.base_oc");
                        case 2 -> tr("gtnr.line.standard_oc");
                        case 3 -> tr("gtnr.line.perfect_oc");
                        default -> "";
                    };
                case 2 -> switch (hardware.core()) {
                        case 1 -> tr("gtnr.line.ring_unlock_1");
                        case 2 -> tr("gtnr.line.ring_unlock_2");
                        case 3 -> tr("gtnr.line.ring_unlock_3");
                        default -> "";
                    };
                // #tr gtnr.line.total_threads
                // # Up to %s threads total
                // # zh_CN 整机最多 %s 个线程
                case 3 -> hardware.core() == 0 ? ""
                    : tr("gtnr.line.total_threads", hardware.threads() * ProductionLineController.SLOTS);
                default -> "";
            };
        }
        if (module == ProductionLineController.POWER) {
            // #tr gtnr.line.laser
            // # I Laser hatches
            // # zh_CN I 解锁激光能源仓
            // #tr gtnr.line.wireless
            // # II GT wireless grid
            // # zh_CN II 接入机主无线电网
            // #tr gtnr.line.wireless_prepay
            // # Prepay EU per batch
            // # zh_CN 启动时预付整批 EU
            // #tr gtnr.line.no_hatch
            // # No hatch needed
            // # zh_CN 可不装能源仓
            return switch (row) {
                case 0 -> tr("gtnr.line.laser");
                case 1 -> tr("gtnr.line.wireless");
                case 2 -> tr("gtnr.line.wireless_prepay");
                case 3 -> tr("gtnr.line.no_hatch");
                default -> "";
            };
        }
        if (module == LineHardware.CAPACITY) {
            // #tr gtnr.line.capacity_stats
            // # Steps / Max parallel
            // # zh_CN 工序上限 / 总并行上限
            if (row == 0) return tr("gtnr.line.capacity_stats");
            if (row > 2) return "";
            var expanded = LineHardware.withCapacity(row);
            return "I".repeat(row) + "   " + expanded.stepLimit() + " / " + formatNumber(expanded.runLimit());
        }
        if (module == LineHardware.EFFICIENCY) {
            return switch (row) {
                case 0 -> "I   −10% EU";
                case 1 -> "II  −20% EU";
                case 2 -> tr("gtnr.line.core", LineHardware.minimumCore(module));
                default -> "";
            };
        }
        var pools = LineRecipe.GROUPS.get(module);
        return row < pools.size() ? "I".repeat(LineRecipe.moduleLevel(pools.get(row))) + "  "
            + StatCollector.translateToLocal(pools.get(row).unlocalizedName) : "";
    }

    private void parallelTooltip(RichTooltip tooltip) {
        // #tr gtnr.line.parallel_total
        // # Add the step counts to get the total parallel count.
        // # zh_CN 总并行等于各道工序的并行数之和。
        // #tr gtnr.line.parallel_example
        // # Run counts of 1, 1 and 3 use 5 total parallels per batch.
        // # zh_CN 例如三道工序设为 1、1、3，每批共占 5 并行。
        // #tr gtnr.line.parallel_threads
        // # Each line has its own threads. Each thread runs one batch with a separate parallel limit.
        // # zh_CN 四套方案的线程独立分配，每个线程运行一批，各批分别计算并行上限。
        tooltip.addLine(limits())
            .addLine(threadUsage(slot))
            .addLine(IKey.lang("gtnr.line.parallel_hint"))
            .addLine(IKey.lang("gtnr.line.parallel_total"))
            .addLine(IKey.lang("gtnr.line.parallel_example"))
            .addLine(IKey.lang("gtnr.line.parallel_threads"));
    }

    private void powerTooltip(RichTooltip tooltip) {
        // #tr gtnr.line.wireless_help
        // # Tier II prepays each batch from the owner's GT wireless grid. No energy hatch required.
        // # zh_CN II 级从机主的 GT 无线电网预付整批 EU，可不装能源仓。
        tooltip.addLine(IKey.lang("gtnr.line.laser"))
            .addLine(IKey.lang("gtnr.line.wireless_help"))
            .addLine(IKey.lang("gtnr.line.item.wireless_time"));
    }

    private String threadUsage(int line) {
        int total = 0;
        for (int used : slotUsage) total += used;
        // #tr gtnr.line.thread_usage
        // # Occupied threads · Line %s/%s · Machine %s/%s
        // # zh_CN 已占线程 · 本方案 %s/%s · 整机 %s/%s
        return tr(
            "gtnr.line.thread_usage",
            slotUsage[line],
            hardware.threads(),
            total,
            hardware.threads() * ProductionLineController.SLOTS);
    }

    private String limits() {
        // #tr gtnr.line.limits
        // # Steps %s/%s · Parallel %s/%s · %s T/line · %s total
        // # zh_CN 工序 %s/%s · 并行 %s/%s · 每套 %s 线程 · 整机 %s
        return tr(
            "gtnr.line.limits",
            plan.steps.size(),
            hardware.stepLimit(),
            formatNumber(plan.runs),
            formatNumber(hardware.runLimit()),
            hardware.threads(),
            hardware.threads() * ProductionLineController.SLOTS);
    }

    private String compactLimits() {
        // #tr gtnr.line.limits_compact
        // # Parallel %s/%s
        // # zh_CN 总并行 %s/%s
        return tr("gtnr.line.limits_compact", formatNumber(plan.runs), formatNumber(hardware.runLimit()));
    }

    private void rateTooltip(RichTooltip tooltip) {
        if (plan.steps.isEmpty()) return;
        tooltip.addLine(rate());
        if (hardware.wireless()) {
            tooltip.addLine(IKey.lang("gtnr.line.wireless_help"))
                .addLine(IKey.lang("gtnr.line.item.wireless_time"));
        }
    }

    private String rate() {
        if (plan.steps.isEmpty()) return "";
        var result = hardware.rate(plan, availablePower);
        if (hardware.wireless()) {
            // #tr gtnr.line.wireless_cost
            // # Wireless · %s tick · Prepay %s EU
            // # zh_CN 无线供电 · %s tick · 每批预付 %s EU
            return result == null ? tr("gtnr.line.wireless_active")
                : tr(
                    "gtnr.line.wireless_cost",
                    formatNumber(result.ticks()),
                    formatNumber(hardware.wirelessCost(plan)));
        }
        // #tr gtnr.line.power
        // # Need %s EU/t · Supply %s EU/t
        // # zh_CN 需要 %s EU/t · 总供电 %s EU/t
        if (result == null) return tr("gtnr.line.power", formatNumber(plan.peak), formatNumber(availablePower));
        // #tr gtnr.line.time
        // # One batch using all power: %s EU/t · %s ticks
        // # zh_CN 单批独占供电时 %s EU/t · %s tick
        return tr("gtnr.line.time", formatNumber(result.eut()), formatNumber(result.ticks()));
    }

    private String operationRate() {
        String r = rate();
        if (!r.isEmpty()) return r;
        // #tr gtnr.line.idle_hint
        // # Lock one or more lines to schedule batches automatically.
        // # zh_CN 锁定任意方案后将按顺序自动轮询执行。
        return tr("gtnr.line.idle_hint");
    }

    private String status() {
        // #tr gtnr.line.invalid
        // # Missing recipe. Clear this line on the final recipe tab.
        // # zh_CN 配方失效，可在最终配方页清除该方案
        if (invalid) return tr("gtnr.line.invalid");
        // #tr gtnr.line.no_core
        // # Install a core on the modules tab.
        // # zh_CN 请在模块页中心放入产线矩阵核心
        if (hardware.core() == 0) {
            // #tr gtnr.line.incomplete
            // # Incomplete structure. Check the core and hatches.
            // # zh_CN 结构未成型，请检查核心和仓室
            return tr(
                multiblock.sockets()
                    .getStackInSlot(ProductionLineController.CORE) == null ? "gtnr.line.no_core"
                        : "gtnr.line.incomplete");
        }
        // #tr gtnr.line.hint
        // # Open Edit steps and use NEI + to add a GT recipe.
        // # zh_CN 打开工序编排，在 NEI 配方页点击 + 添加工序
        if (plan.steps.isEmpty()) return tr("gtnr.line.hint");
        if (hardware.core() < plan.minimumCore) return tr("gtnr.line.core", plan.minimumCore);
        int missing = hardware.missing(plan);
        // #tr gtnr.line.need
        // # Missing %s. Check the core tier.
        // # zh_CN 缺少 %s，请检查核心等级
        if (missing >= 0) return tr(
            "gtnr.line.need",
            new ItemStack(BlockLoader.lineModule, 1, BlockLineModule.moduleMeta(missing, plan.required(missing)))
                .getDisplayName());
        // #tr gtnr.line.empty
        // # No net products. Check the step ratios.
        // # zh_CN 没有净产物，请检查工序配比。
        if (!plan.executable()) return tr("gtnr.line.empty");
        // #tr gtnr.line.limit
        // # Exceeds the step or parallel limit.
        // # zh_CN 超过工序或总并行上限
        if (!hardware.accepts(plan)) return tr("gtnr.line.limit");
        // #tr gtnr.line.duration
        // # Batch duration overflows. Reduce step parallel counts.
        // # zh_CN 耗时超出上限，请降低工序并行数
        if (hardware.rate(plan, plan.peak) == null) return tr("gtnr.line.duration");
        // #tr gtnr.line.locked
        // # Locked · supply the net inputs to start
        // # zh_CN 已锁定 · 供应净输入即可开始生产
        // #tr gtnr.line.draft
        // # Draft · confirm on the final recipe tab
        // # zh_CN 草稿 · 在最终配方页确认锁定
        if (locked && slotUsage[slot] > 0) return threadUsage(slot);
        if (locked && !plan.retained.isEmpty()) return tr("gtnr.line.retained_hint");
        return tr(locked ? "gtnr.line.locked" : "gtnr.line.draft");
    }

    private String message() {
        return switch (feedback) {
            // #tr gtnr.line.rejected
            // # Invalid change. Check the recipe and parallel limit.
            // # zh_CN 未能应用，请检查配方和总并行上限
            case 1 -> tr("gtnr.line.rejected");
            // #tr gtnr.line.no_balance
            // # No unique ratio within limits. Adjust manually.
            // # zh_CN 限额内无唯一配比，请手动调整工序并行
            case 2 -> tr("gtnr.line.no_balance");
            // #tr gtnr.line.no_pattern
            // # Check blank patterns, free space and net amounts.
            // # zh_CN 请检查空白样板、背包空间和配方净输入输出
            case 3 -> tr("gtnr.line.no_pattern");
            // #tr gtnr.line.encoded
            // # Pattern written to inventory.
            // # zh_CN 已将样板写入背包
            case 4 -> tr("gtnr.line.encoded");
            // #tr gtnr.line.stale
            // # Line changed. Review and try again.
            // # zh_CN 方案已被修改，请核对后重试
            case 5 -> tr("gtnr.line.stale");
            // #tr gtnr.line.copied
            // # Line code copied to clipboard.
            // # zh_CN 已将工序代码复制到剪贴板
            case 6 -> tr("gtnr.line.copied");
            // #tr gtnr.line.detect_failed
            // # Add one GT machine and unambiguous inputs, or use NEI +.
            // # zh_CN 请放入一台主机和能唯一确定配方的原料，或使用 NEI 的 +。
            case 7 -> tr("gtnr.line.detect_failed");
            // #tr gtnr.line.remove_hint
            // # Hold Shift and click × to remove a step.
            // # zh_CN 请按住 Shift + 单击 × 删除工序。
            case 8 -> tr("gtnr.line.remove_hint");
            // #tr gtnr.line.pattern_queued
            // # Pattern queued. Collect it from the output bus after 100 ticks.
            // # zh_CN 已开始写入，100 tick 后请从输出总线取回样板。
            case 9 -> tr("gtnr.line.pattern_queued");
            // #tr gtnr.line.pattern_rejected
            // # Check the input pattern, output selection and machine status.
            // # zh_CN 写入失败，请检查输入总线中的样板、筛选序号及机器状态。
            case 10 -> tr("gtnr.line.pattern_rejected");
            // #tr gtnr.line.box_unavailable
            // # This line has steps that Box cannot represent.
            // # zh_CN 此方案含有无法转换为 Box 码的工序。
            case 11 -> tr("gtnr.line.box_unavailable");
            case PRESET_UNAVAILABLE, PRESET_CAPACITY, PRESET_OCCUPIED, PRESET_LOADED -> presetMessage(feedback);
            default -> status();
        };
    }

    private boolean editable() {
        return !locked && !plan.steps.isEmpty();
    }

    private void copy(boolean box) {
        String code = box ? plan.exportBoxCode() : plan.exportCode();
        if (code.isEmpty()) {
            feedback = 11;
            return;
        }
        setClipboard(code);
        feedback = 6;
    }

    private void select(int index) {
        if (index < 0 || index >= plan.steps.size()) {
            ingredients.clear();
            selectedMachine = null;
            rebuildDetailList(true);
            return;
        }
        boolean stepChanged = selected != index;
        selected = index;
        ingredients.clear();
        var step = plan.steps.get(index);
        selectedMachine = step.recipe()
            .machine();
        if (stepChanged || countField == null || !countField.isFocused()) {
            count.setStringValue(Integer.toString(step.runs()));
        }
        step.visit(
            (key, amount, chance) -> ingredients.add(
                new Row(
                    key,
                    Math.abs(amount),
                    amount == 0 ? "◇" : amount < 0 ? "−" : chance < 10000 ? "?" : "+",
                    chance)));
        rebuildDetailList(stepChanged);
    }

    private void refresh(NBTTagCompound state) {
        if (state.getInteger("revision") < revision) return;
        int oldSlot = slot;
        int oldSelected = selected;
        int previousSize = plan.steps.size();
        slot = state.getInteger("slot");
        revision = state.getInteger("revision");
        hardware = new LineHardware(state.getInteger("core"), state.getInteger("modules"));
        availablePower = state.getLong("power");
        locked = state.getBoolean("locked");
        canChangeModules = !state.hasKey("canChangeModules") || state.getBoolean("canChangeModules");
        int incomingFeedback = state.getInteger("feedback");
        if (incomingFeedback != 0 || oldSlot != slot) feedback = incomingFeedback;
        int[] states = state.getIntArray("slotStates");
        int[] counts = state.getIntArray("slotSteps");
        int[] runs = state.getIntArray("slotRuns");
        int[] usage = state.getIntArray("slotUsage");
        for (int i = 0; i < ProductionLineController.SLOTS; i++) {
            slotStates[i] = i < states.length ? states[i] : SLOT_EMPTY;
            slotSteps[i] = i < counts.length ? counts[i] : 0;
            slotRuns[i] = i < runs.length ? runs[i] : 0;
            slotUsage[i] = i < usage.length ? usage[i] : 0;
        }

        if (state.getBoolean("samePlan")) {
            pendingSelect = -1;
            return;
        }
        LinePlan updated = state.getBoolean("invalid") ? null : LinePlan.load(state.getTagList("steps", 10));
        invalid = updated == null;
        plan = invalid ? LinePlan.EMPTY : updated;
        inputs.clear();
        retained.clear();
        outputs.clear();
        products.clear();
        for (var step : plan.steps) {
            var r = step.recipe()
                .source();
            ItemStack product = null;
            for (var item : r.mOutputs) if (item != null) {
                product = item.copy();
                break;
            }
            if (product == null) for (var fluid : r.mFluidOutputs) if (fluid != null) {
                product = GTUtility.getFluidDisplayStack(fluid, false, true);
                break;
            }
            products.add(product == null ? new ItemStack(Items.book) : product);
        }
        plan.retained.forEach((key, n) -> retained.add(Row.retained(key, n)));
        if (oldSlot != slot || retained.isEmpty()) showRetained = false;
        plan.inputs.forEach((key, n) -> inputs.add(new Row(key, n, "", 10000)));
        plan.outputs.forEach((key, n) -> outputs.add(new Row(key, n, "", 10000)));

        boolean slotChanged = oldSlot != slot;
        boolean moved = !slotChanged && pendingSelect >= 0 && pendingSelect < plan.steps.size();
        boolean appended = !slotChanged && plan.steps.size() > previousSize;
        if (slotChanged || incomingFeedback == PRESET_LOADED) {
            selected = 0;
            detailError = "";
        } else if (moved) {
            selected = pendingSelect;
        } else if (appended) {
            selected = plan.steps.size() - 1;
        } else {
            selected = Math.max(0, Math.min(selected, Math.max(0, plan.steps.size() - 1)));
        }
        pendingSelect = -1;

        int maxStepPage = Math.max(0, (plan.steps.size() - 1) / STEP_ROWS);
        if (slotChanged || moved || appended) {
            stepPage = selected / STEP_ROWS;
        } else {
            stepPage = Math.max(0, Math.min(stepPage, maxStepPage));
        }

        rebuildSummaryLists(slotChanged);
        if (plan.steps.isEmpty()) {
            ingredients.clear();
            selectedMachine = null;
            rebuildDetailList(true);
        } else {
            boolean keepInput = !slotChanged && selected == oldSelected && countField != null && countField.isFocused();
            String savedInput = keepInput ? count.getStringValue() : null;
            select(selected);
            if (savedInput != null) count.setStringValue(savedInput);
        }
    }

    private void rebuildSummaryLists(boolean resetScroll) {
        rebuildMaterialList(inputsList, showRetained ? retained : inputs, 109, () -> 1, resetScroll);
        rebuildMaterialList(outputsList, outputs, 109, () -> 1, resetScroll);
    }

    private void rebuildDetailList(boolean resetScroll) {
        rebuildMaterialList(detailList, ingredients, 204, this::previewRuns, resetScroll);
    }

    private static ListWidget<IWidget, ?> materialList(int x, int y, int width, int height) {
        return new ListWidget<>().pos(x, y)
            .size(width, height)
            .showScrollShadows(false)
            .scrollDirection(new VerticalScrollData(false, 4));
    }

    private static void rebuildMaterialList(ListWidget<IWidget, ?> list, List<Row> rows, int width,
        IntSupplier scaleRuns, boolean resetScroll) {
        if (list == null) return;
        int prevScroll = resetScroll ? 0
            : list.getScrollData()
                .getScroll();
        list.removeAll();
        for (Row row : rows) list.child(materialRow(row, width, scaleRuns));
        if (list.isValid()) {
            list.scheduleResize();
            list.getScrollData()
                .scrollTo(list.getScrollArea(), prevScroll);
        }
    }

    private static ParentWidget<?> materialRow(Row row, int width, IntSupplier scaleRuns) {
        var container = new ParentWidget<>().size(width, 19);
        container.child(icon(() -> row.stack, 0, 0).tooltipBuilder(t -> {
            t.addFromItem(row.stack);
            if (row.retained) t.addLine(IKey.lang("gtnr.line.retained_hint"));
        }));
        container.child(
            new Widget<>().pos(21, 1)
                .size(width - 22, 16)
                .overlay((ctx, l, t, w, h, theme) -> {
                    int mult = Math.max(1, scaleRuns.getAsInt());
                    drawEntry(ctx, l, t, w, row.name, row.amountText(mult));
                })
                .tooltipAutoUpdate(true)
                .tooltipBuilder(t -> {
                    t.addLine(row.fullText(Math.max(1, scaleRuns.getAsInt())));
                    if (row.retained) t.addLine(IKey.lang("gtnr.line.retained_hint"));
                }));
        return container;
    }

    private static ModularPanel dialog(String name, ModularPanel parent, int w, int h) {
        var panel = new Dialog<>(name);
        panel.relative(parent)
            .center()
            .size(w, h)
            .widgetTheme(GTWidgetThemes.BACKGROUND_POPUP)
            .excludeAreaInRecipeViewer();
        panel.setDisablePanelsBelow(true)
            .setCloseOnOutOfBoundsClick(false);
        return panel;
    }

    private static ButtonWidget<?> button(Supplier<String> text, int x, int y, int width, Runnable click) {
        return gatedButton(text, x, y, width, () -> true, () -> "", click);
    }

    private static ButtonWidget<?> gatedButton(Supplier<String> text, int x, int y, int width, BooleanSupplier active,
        Supplier<String> tooltip, Runnable click) {
        return gatedAction(IKey.dynamic(text), x, y, width, active, tooltip, click);
    }

    private static ButtonWidget<?> gatedAction(IDrawable icon, int x, int y, int width, BooleanSupplier active,
        Supplier<String> hint, Runnable run) {
        return new ButtonWidget<>().pos(x, y)
            .size(width, 18)
            .background(
                new DynamicDrawable(
                    () -> active.getAsBoolean() ? GTGuiTextures.BUTTON_STANDARD
                        : GTGuiTextures.BUTTON_STANDARD_DISABLED))
            .overlay(icon)
            .tooltipAutoUpdate(true)
            .tooltipBuilder(t -> {
                String tip = hint.get();
                if (tip != null && !tip.isEmpty()) t.addLine(tip);
            })
            .onMousePressed(mouse -> {
                if (mouse == 0 && active.getAsBoolean()) run.run();
                return true;
            });
    }

    private static ButtonWidget<?> miniArrow(IDrawable glyph, int x, int y, BooleanSupplier active, String hintKey,
        Runnable click) {
        return gatedAction(
            glyph.asIcon()
                .size(7)
                .center(),
            x,
            y,
            10,
            active,
            () -> tr(hintKey),
            click).size(10, 9);
    }

    private static IWidget paragraph(Supplier<String> text, int x, int y, int width, int height) {
        return IKey.dynamic(text)
            .asWidget()
            .pos(x, y)
            .size(width, height)
            .textAlign(Alignment.TopLeft)
            .scale(0.8f)
            .color(TEXT)
            .shadow(false);
    }

    private static Widget<?> label(Supplier<String> text, int x, int y, int width) {
        final float scale = 0.8f;
        boolean[] clipped = { false };
        return new Widget<>().pos(x, y)
            .size(width, 12)
            .overlay((ctx, l, t, w, h, theme) -> {
                String value = text.get();
                if (value == null || value.isEmpty()) {
                    clipped[0] = false;
                    return;
                }
                int max = (int) (w / scale);
                clipped[0] = ctx.getFontRenderer()
                    .getStringWidth(value) > max;
                GuiDraw.drawText(fit(ctx, value, max), l, t + 2, scale, TEXT, false);
            })
            .tooltipAutoUpdate(true)
            .tooltipBuilder(t -> {
                String value = text.get();
                if (clipped[0] && value != null && !value.isEmpty()) t.addLine(value);
            });
    }

    private static String fit(GuiContext context, String text, int width) {
        var font = context.getFontRenderer();
        if (font.getStringWidth(text) <= width) return text;
        return font.trimStringToWidth(text, Math.max(0, width - font.getStringWidth("…"))) + "…";
    }

    private static void drawEntry(GuiContext context, float x, float top, float width, String name, String amount) {
        final float scale = 0.75f;
        var font = context.getFontRenderer();
        int max = (int) (width / scale);
        int amountWidth = font.getStringWidth(amount);
        boolean split = font.getStringWidth(name) + amountWidth + 5 > max;
        GuiDraw.drawText(fit(context, name, max), x, top + (split ? 0 : 4), scale, TEXT, false);
        GuiDraw.drawText(
            fit(context, amount, max),
            x + Math.max(0, width - amountWidth * scale),
            top + (split ? 8 : 4),
            scale,
            TEXT,
            false);
    }

    private static ItemDisplayWidget icon(Supplier<ItemStack> item, int x, int y) {
        return new ItemDisplayWidget().item(new ObjectValue.Dynamic<>(ItemStack.class, item, v -> {}))
            .pos(x, y)
            .size(18)
            .displayAmount(false)
            .background(GTGuiTextures.SLOT_ITEM_STANDARD)
            .disableHoverThemeBackground(true);
    }

    private static void pager(ParentWidget<?> page, int x, int y, int width, IntSupplier current, IntSupplier size,
        int rows, java.util.function.IntConsumer set) {
        IntSupplier last = () -> Math.max(0, (size.getAsInt() - 1) / rows);
        page.child(
            gatedButton(
                () -> "<",
                x,
                y,
                18,
                () -> current.getAsInt() > 0,
                () -> "",
                () -> set.accept(Math.max(0, current.getAsInt() - 1))));
        page.child(
            IKey.dynamic(() -> (current.getAsInt() + 1) + " / " + (last.getAsInt() + 1))
                .asWidget()
                .pos(x + 18, y)
                .size(width - 36, 18)
                .textAlign(Alignment.Center)
                .scale(0.8f)
                .color(TEXT)
                .shadow(false));
        page.child(
            gatedButton(
                () -> ">",
                x + width - 18,
                y,
                18,
                () -> current.getAsInt() < last.getAsInt(),
                () -> "",
                () -> set.accept(Math.min(last.getAsInt(), current.getAsInt() + 1))));
    }

    private static String tr(String key, Object... args) {
        return StatCollector.translateToLocalFormatted(key, args);
    }

    private static ParentWidget<?> page(String name) {
        return new ParentWidget<>().size(BODY_WIDTH, HEIGHT)
            .name(name);
    }

    private static String formatSeconds(int ticks) {
        double seconds = ticks / 20.0;
        return ticks % 20 == 0 ? Long.toString(ticks / 20L) : String.format(java.util.Locale.ROOT, "%.2f", seconds);
    }

    private static String formatChance(int chance) {
        return chance % 100 == 0 ? (chance / 100) + "%"
            : String.format(java.util.Locale.ROOT, "%.2f%%", chance / 100.0);
    }

    @SideOnly(Side.CLIENT)
    private static void setClipboard(String text) {
        net.minecraft.client.gui.GuiScreen.setClipboardString(text);
    }

    @SideOnly(Side.CLIENT)
    private static String getClipboard() {
        String value = net.minecraft.client.gui.GuiScreen.getClipboardString();
        return value == null ? "" : value.trim();
    }

    private static final class Row {

        final ItemStack stack;
        final String name;
        final long baseQuantity;
        final boolean fluid;
        final int chance;
        final boolean retained;

        Row(LineMaterial key, long quantity, String prefix, int chance) {
            this(key, quantity, prefix, chance, false);
        }

        static Row retained(LineMaterial key, long quantity) {
            return new Row(key, quantity, tr("gtnr.line.retained") + " ", 10000, true);
        }

        private Row(LineMaterial key, long quantity, String prefix, int chance, boolean retained) {
            this.retained = retained;
            this.stack = key.fluid() ? GTUtility.getFluidDisplayStack(key.fluidStack(), false, true) : key.itemStack();
            this.fluid = key.fluid();
            this.baseQuantity = quantity;
            this.chance = chance;
            this.name = (quantity == 0 ? "" : prefix) + (fluid ? key.fluidStack()
                .getLocalizedName() : stack.getDisplayName());
        }

        String amountText(int multiplier) {
            if (baseQuantity == 0) return "◇";
            long qty = Math.multiplyExact(baseQuantity, multiplier);
            String base = formatNumber(qty) + (fluid ? " L" : "");
            return chance < 10000 ? base + " (" + formatChance(chance) + ")" : base;
        }

        String fullText(int multiplier) {
            return name + " " + amountText(multiplier);
        }
    }

    public final class Session extends SyncHandler<Session> {

        private static final int CHUNK_BYTES = 24 * 1024;
        private static final int SNAPSHOT_LIMIT = 1024 * 1024;
        private int lastRevision = -1;
        private LineHardware lastHardware;
        private int lastPlanSlot = -1;
        private LinePlan lastPlan;
        private long lastPower = -1;
        private final int[] usage = new int[ProductionLineController.SLOTS];
        private boolean lastCanChangeModules = true;
        private byte[] incoming;
        private int received, incomingRevision, incomingSlot;

        private Session() {
            allowC2S();
        }

        public boolean editing() {
            return isValid() && !locked && !invalid && !atStepLimit();
        }

        public boolean isLocked() {
            return locked;
        }

        public boolean isInvalid() {
            return invalid;
        }

        public boolean atStepLimit() {
            return hardware.stepLimit() > 0 && plan.steps.size() >= hardware.stepLimit();
        }

        public int currentSlot() {
            return slot;
        }

        public boolean hasCoreFor(int mod) {
            return hardware.core() >= LineHardware.minimumCore(mod);
        }

        public boolean hasModuleFor(int mod, int level) {
            return hardware.level(mod) >= level;
        }

        public void openStepsTab() {
            if (pages.isInitialised()) pages.setPage(1);
        }

        public void add(String pool, String id) {
            if (editing()) syncToServer(IMPORT, buf -> {
                buf.writeInt(revision);
                buf.writeInt(slot);
                buf.writeStringToBuffer(pool);
                buf.writeStringToBuffer(id);
            });
        }

        private void paste(String code) {
            if (!isValid()) return;
            if (code.isEmpty() || code.length() > LinePlan.MAX_CODE) {
                feedback = 1;
                return;
            }
            transfer(PASTE, revision, code.getBytes(StandardCharsets.UTF_8));
        }

        // Both vanilla strings and compressed NBT use short-sized payloads in 1.7.10.
        private void transfer(int action, int version, byte[] bytes) {
            for (int offset = 0; offset < bytes.length; offset += CHUNK_BYTES) {
                int start = offset;
                sync(action, buf -> {
                    buf.writeInt(version);
                    buf.writeInt(slot);
                    buf.writeInt(bytes.length);
                    buf.writeInt(start);
                    buf.writeBytes(bytes, start, Math.min(CHUNK_BYTES, bytes.length - start));
                });
            }
        }

        private byte[] receive(PacketBuffer buf, int version, int expectedSlot, int limit) {
            if (buf.readableBytes() < 8) return null;
            int total = buf.readInt();
            int offset = buf.readInt();
            int length = buf.readableBytes();
            if (total <= 0 || total > limit
                || offset < 0
                || offset >= total
                || length != Math.min(CHUNK_BYTES, total - offset)) return null;
            if (offset == 0) {
                incoming = new byte[total];
                received = 0;
                incomingRevision = version;
                incomingSlot = expectedSlot;
            }
            if (incoming == null || total != incoming.length
                || offset != received
                || incomingRevision != version
                || incomingSlot != expectedSlot) return null;
            buf.readBytes(incoming, offset, length);
            received += length;
            if (received < total) return null;
            byte[] completed = incoming;
            incoming = null;
            return completed;
        }

        private void writePattern(String items, String fluids) {
            if (!isValid()) return;
            syncToServer(WRITE_PATTERN, buf -> {
                buf.writeInt(revision);
                buf.writeInt(slot);
                buf.writeStringToBuffer(items);
                buf.writeStringToBuffer(fluids);
            });
        }

        private void send(int action, int value) {
            if (!isValid()) return;
            syncToServer(action, buf -> {
                buf.writeInt(revision);
                buf.writeInt(slot);
                buf.writeInt(selected);
                buf.writeInt(value);
            });
        }

        @Override
        public void detectAndSendChanges(boolean init) {
            if (init) lastPlanSlot = -1;
            if (init || lastRevision != multiblock.revision()
                || !multiblock.hardware()
                    .equals(lastHardware)
                || lastPower != multiblock.getMaxInputEu()
                || lastCanChangeModules != multiblock.canChangeModules()
                || !lastCanChangeModules && !Arrays.equals(slotUsage, occupiedThreads())) snapshot(0);
        }

        private int[] occupiedThreads() {
            Arrays.fill(usage, 0);
            for (var task : multiblock.getRecipeThreadTasks()) {
                int station = task.getStation();
                if (station >= 0 && station < usage.length) usage[station]++;
            }
            return usage;
        }

        private void snapshot(int code) {
            NBTTagCompound tag = new NBTTagCompound();
            lastRevision = multiblock.revision();
            lastHardware = multiblock.hardware();
            lastPower = multiblock.getMaxInputEu();
            lastCanChangeModules = multiblock.canChangeModules();
            tag.setInteger("revision", lastRevision);
            tag.setInteger("slot", slot);
            tag.setInteger("core", lastHardware.core());
            tag.setInteger("modules", lastHardware.modules());
            tag.setLong("power", lastPower);
            System.arraycopy(occupiedThreads(), 0, slotUsage, 0, slotUsage.length);
            tag.setIntArray("slotUsage", slotUsage);
            tag.setBoolean("locked", multiblock.locked(slot));
            tag.setBoolean("canChangeModules", lastCanChangeModules);
            tag.setInteger("feedback", code);

            int[] states = new int[ProductionLineController.SLOTS];
            int[] counts = new int[ProductionLineController.SLOTS];
            int[] runs = new int[ProductionLineController.SLOTS];
            for (int i = 0; i < ProductionLineController.SLOTS; i++) {
                LinePlan p = multiblock.plan(i);
                if (p == null) {
                    states[i] = SLOT_INVALID;
                } else if (p.steps.isEmpty()) {
                    states[i] = SLOT_EMPTY;
                } else {
                    counts[i] = p.steps.size();
                    runs[i] = p.runs;
                    if (multiblock.locked(i)) {
                        states[i] = lastHardware.accepts(p) ? SLOT_LOCKED : SLOT_BLOCKED;
                    } else {
                        states[i] = SLOT_DRAFT;
                    }
                }
            }
            tag.setIntArray("slotStates", states);
            tag.setIntArray("slotSteps", counts);
            tag.setIntArray("slotRuns", runs);

            LinePlan current = multiblock.plan(slot);
            // Busy state and power updates need not resend or rebuild hundreds of unchanged steps.
            if (current == null) tag.setBoolean("invalid", true);
            else if (lastPlanSlot == slot && lastPlan == current && code == 0) tag.setBoolean("samePlan", true);
            else tag.setTag("steps", current.save());
            try {
                transfer(0, lastRevision, CompressedStreamTools.compress(tag));
                lastPlan = current;
                lastPlanSlot = slot;
            } catch (IOException ex) {
                GTNeverReset.LOG.error("cannot encode production line snapshot", ex);
            }
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void readOnClient(int id, PacketBuffer buf) throws IOException {
            if (id != 0 || buf.readableBytes() < 8) return;
            byte[] bytes = receive(buf, buf.readInt(), buf.readInt(), SNAPSHOT_LIMIT);
            if (bytes == null) return;
            var state = CompressedStreamTools.func_152457_a(bytes, new NBTSizeTracker(2L * SNAPSHOT_LIMIT));
            net.minecraft.client.Minecraft.getMinecraft()
                .func_152344_a(() -> { if (isValid() && state != null) refresh(state); });
        }

        @Override
        public void readOnServer(int action, PacketBuffer buf) throws IOException {
            if (action < SELECT || action > LOAD_PRESET || buf.readableBytes() < 8) return;
            int version = buf.readInt();
            int expectedSlot = buf.readInt();
            if (expectedSlot < 0 || expectedSlot >= ProductionLineController.SLOTS) return;
            String pool, id;
            if (action == PASTE) {
                byte[] bytes = receive(buf, version, expectedSlot, 3 * LinePlan.MAX_CODE);
                if (bytes == null) return;
                pool = new String(bytes, StandardCharsets.UTF_8);
                id = "";
            } else if (action == WRITE_PATTERN) {
                pool = buf.readStringFromBuffer(ProductionLinePattern.MAX_FILTER_LENGTH);
                id = buf.readStringFromBuffer(ProductionLinePattern.MAX_FILTER_LENGTH);
            } else {
                pool = action == IMPORT ? buf.readStringFromBuffer(160) : "";
                id = action == IMPORT ? buf.readStringFromBuffer(64) : "";
            }
            boolean numeric = action != IMPORT && action != PASTE && action != WRITE_PATTERN;
            if (numeric && buf.readableBytes() < 8) return;
            int index = numeric ? buf.readInt() : 0;
            int value = numeric ? buf.readInt() : 0;
            ServerThreadUtil.addScheduledTask(() -> {
                if (!isValid()) return;
                var player = getSyncManager().getPlayer();
                var tile = multiblock.getBaseMetaTileEntity();
                if (tile == null || tile.getMetaTileEntity() != multiblock || !tile.isUseableByPlayer(player)) return;
                if (action == SELECT) {
                    if (value >= 0 && value < ProductionLineController.SLOTS) slot = value;
                    snapshot(0);
                } else if (version != multiblock.revision() || expectedSlot != slot) snapshot(5);
                else snapshot(apply(action, pool, id, index, value));
            });
        }

        private int apply(int action, String pool, String id, int index, int value) {
            LinePlan current = multiblock.plan(slot);
            if (action == LOAD_PRESET) {
                if (current == null || multiblock.locked(slot) || !current.steps.isEmpty()) return PRESET_OCCUPIED;
                LinePreset[] presets = LinePreset.values();
                if (value < 0 || value >= presets.length) return PRESET_UNAVAILABLE;
                LinePlan draft = presets[value].plan();
                int status = presetStatus(draft, multiblock.hardware());
                if (status != 0) return status;
                LinePlan verified = LinePlan.load(draft.save());
                if (verified == null || !verified.executable()) return PRESET_UNAVAILABLE;
                return multiblock.replace(slot, verified) ? PRESET_LOADED : PRESET_OCCUPIED;
            }
            if (action == RESET) return multiblock.replace(slot, LinePlan.EMPTY) ? 0 : 1;
            if (current == null) return 1;
            if (action == LOCK) return multiblock.toggleLock(slot) ? 0 : 1;
            if (action == WRITE_PATTERN)
                return multiblock.writePattern(getSyncManager().getPlayer(), slot, pool, id) ? 9 : 10;
            if (action == ENCODE) return multiblock.locked(slot) && multiblock.hardware()
                .accepts(current) && ProductionLinePattern.write(getSyncManager().getPlayer(), current) ? 4 : 3;
            if (multiblock.locked(slot)) return 1;
            LineHardware frame = multiblock.hardware();
            LinePlan next = switch (action) {
                case IMPORT -> current.steps.size() >= frame.stepLimit() ? null
                    : current.append(LineRecipe.resolve(pool, id));
                case DETECT -> current.steps.size() >= frame.stepLimit() ? null : current.append(multiblock.detect());
                case PASTE -> current.steps.isEmpty() ? LinePlan.importCode(pool, frame) : null;
                case EDIT -> current.edit(index, value);
                case MOVE -> current.move(index, value);
                case BALANCE, DOUBLE, HALVE -> current
                    .rescale(action == BALANCE ? 0 : action == DOUBLE ? 1 : -1, frame.runLimit());
                default -> null;
            };
            if (next == null) return action == BALANCE ? 2 : action == DETECT ? 7 : 1;
            if (next.runs > frame.runLimit() && next.runs >= current.runs) return 1;
            return multiblock.replace(slot, next) ? 0 : 1;
        }
    }
}
