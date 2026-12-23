package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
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
import com.xyp.gtneverreset.common.block.blocks.BlockLineModule;
import com.xyp.gtneverreset.common.crafting.line.LineHardware;
import com.xyp.gtneverreset.common.crafting.line.LineMaterial;
import com.xyp.gtneverreset.common.crafting.line.LinePlan;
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
        RESET = 8, DETECT = 9, PASTE = 10, MOVE = 11;
    private static final int SLOT_EMPTY = 0, SLOT_DRAFT = 1, SLOT_LOCKED = 2, SLOT_INVALID = 3, SLOT_BLOCKED = 4;

    private static final int TEXT = 0xFF1F232B;
    private static final int MUTED = 0xFF555D6E;
    private static final int COLOR_IN = 0xFF8E2B2B;
    private static final int COLOR_OUT = 0xFF1B6B30;
    private static final int COLOR_RESERVE = 0xFF8A5600;
    private static final int COLOR_CHANCE = 0xFF5E338E;
    private static final int COLOR_ACCENT = 0xFF2B5F9E;
    private static final int COLOR_WARN = 0xFF9A5B00;
    private static final int COLOR_ERR = 0xFFA22424;

    private static final int WELL_FILL = 0xFFCFD5E2;
    private static final int WELL_ZEBRA = 0xFFC5CCD9;
    private static final int WELL_SELECTED = 0xFFB4C6E0;
    private static final int WELL_DARK_BORDER = 0xFF6E768A;
    private static final int WELL_LIGHT_BORDER = 0xFFE6EBF5;
    private static final int DIVIDER = 0xFFA4ADBF;
    private static final int RING_ACTIVE = 0xFF3A73A8;
    private static final int RING_LOCKED = 0xFF959DB0;

    private final Session session = new Session();
    private final StringValue count = new StringValue("1");
    private final List<Row> ingredients = new ArrayList<>(), inputs = new ArrayList<>(), outputs = new ArrayList<>();
    private final List<ItemStack> products = new ArrayList<>();
    private final int[] slotStates = new int[ProductionLineController.SLOTS];
    private final int[] slotSteps = new int[ProductionLineController.SLOTS];
    private final int[] slotRuns = new int[ProductionLineController.SLOTS];

    private LinePlan plan = LinePlan.EMPTY;
    private LineHardware hardware = LineHardware.OFFLINE;
    private int slot, revision, selected, stepPage, module = ProductionLineController.CORE, feedback,
        pendingSelect = -1;
    private boolean locked, invalid, canChangeModules = true;
    private long voltage;
    private String detailError = "";

    private ListWidget<IWidget, ?> inputsList, outputsList, detailList;
    private TextFieldWidget countField;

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
        if (feedback == 6 || feedback == 8) feedback = 0;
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
                "gtnr.line.modules") };
    }

    @Override
    protected void addPages(PagedWidget<?> content, ModularPanel panel, PanelSyncManager sync) {
        content.addPage(operation(panel, sync))
            .addPage(steps(panel, sync))
            .addPage(summary())
            .addPage(modules());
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
        page.child(well(0, 21, BODY_WIDTH, 39));
        page.child(coloredLabel(this::status, this::statusColor, 5, 23, BODY_WIDTH - 10, 0.8f));
        page.child(coloredLabel(this::limits, () -> TEXT, 5, 35, BODY_WIDTH - 10, 0.8f));
        page.child(coloredLabel(this::operationRate, this::rateColor, 5, 47, BODY_WIDTH - 10, 0.8f));
        page.child(createTerminalRow(panel, sync).pos(0, 63));
        return page;
    }

    private ButtonWidget<?> planButton(int index, int x, int y, int width, boolean named) {
        var btn = new ButtonWidget<>().pos(x, y)
            .size(width, 18)
            .background(
                new DynamicDrawable(
                    () -> slot == index ? GTGuiTextures.BUTTON_STANDARD_PRESSED : GTGuiTextures.BUTTON_STANDARD))
            .overlay((ctx, l, t, w, h, theme) -> {
                if (slot == index) GuiDraw.drawBorderInsideXYWH(l, t, w, h, 1, COLOR_ACCENT);
                String num = Integer.toString(index + 1);
                var font = ctx.getFontRenderer();
                float tw = font.getStringWidth(num) * 0.9f;
                GuiDraw.drawText(num, l + (w - tw) / 2f - 1, t + 5, 0.9f, slot == index ? COLOR_ACCENT : TEXT, false);
                drawSlotDot(l + w - 6, t + 3, slotStates[index]);
            })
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

    private static void drawSlotDot(int x, int y, int state) {
        if (state == SLOT_EMPTY) {
            GuiDraw.drawBorderInsideXYWH(x, y, 4, 4, 1, 0xFF7D8699);
            return;
        }
        int color = switch (state) {
            case SLOT_LOCKED -> 0xFF289646;
            case SLOT_INVALID -> 0xFFC93232;
            default -> 0xFFD98A1A;
        };
        GuiDraw.drawRect(x, y, 4, 4, color);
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
        if (slotSteps[index] > 0) {
            // #tr gtnr.line.slot_summary
            // # %s steps · Total ×%s
            // # zh_CN %s 道工序 · 总倍率 ×%s
            tooltip.addLine(tr("gtnr.line.slot_summary", slotSteps[index], formatNumber(slotRuns[index])));
        }
    }

    private ParentWidget<?> steps(ModularPanel parent, PanelSyncManager sync) {
        var page = page("line_steps");
        var detail = sync.syncedPanel("line_details", false, (manager, handler) -> detailPanel(parent, handler));
        var clear = sync.syncedPanel("line_clear", false, (manager, handler) -> confirmClear(parent, handler));

        for (int i = 0; i < ProductionLineController.SLOTS; i++) {
            page.child(planButton(i, i * 19, 0, 18, false));
        }
        page.child(coloredLabel(this::compactLimits, () -> TEXT, 80, 3, BODY_WIDTH - 80, 0.8f));

        page.child(well(0, 21, 137, 162));
        // #tr gtnr.line.steps_empty
        // # Open NEI and click + on a GT recipe, or click Detect step.
        // # zh_CN 在 NEI 配方页点击 + 添加工序，或点击右侧「检测工序」。
        page.child(
            IKey.lang("gtnr.line.steps_empty")
                .asWidget()
                .pos(8, 76)
                .size(121, 52)
                .textAlign(Alignment.Center)
                .scale(0.8f)
                .color(MUTED)
                .shadow(false)
                .setEnabledIf(w -> plan.steps.isEmpty()));

        for (int i = 0; i < STEP_ROWS; i++) {
            int row = i;
            int y = 24 + i * 19;
            var line = new ParentWidget<>().pos(3, y)
                .size(131, 18)
                .setEnabledIf(w -> stepPage * STEP_ROWS + row < plan.steps.size());
            line.child(
                new Widget<>().pos(0, 0)
                    .size(131, 18)
                    .background((ctx, x, top, w, h, theme) -> {
                        int index = stepPage * STEP_ROWS + row;
                        boolean sel = selected == index;
                        int bg = sel ? WELL_SELECTED : (row % 2 == 1 ? WELL_ZEBRA : WELL_FILL);
                        GuiDraw.drawRect(x, top, w, h, bg);
                        if (sel) GuiDraw.drawRect(x, top, 2, h, COLOR_ACCENT);
                    }));
            line.child(
                icon(
                    () -> stepPage * STEP_ROWS + row < products.size() ? products.get(stepPage * STEP_ROWS + row)
                        : null,
                    2,
                    0).background(
                        new DynamicDrawable(
                            () -> selected == stepPage * STEP_ROWS + row ? GTGuiTextures.SLOT_ITEM_DARK
                                : GTGuiTextures.SLOT_ITEM_STANDARD)));
            line.child(
                new Widget<>().pos(22, 1)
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
                            drawEntry(ctx, x, top, w, name, runsText, TEXT, COLOR_ACCENT);
                        }
                    }));
            // #tr gtnr.line.step
            // # Step %s
            // # zh_CN 工序 %s
            // #tr gtnr.line.details
            // # Step details
            // # zh_CN 工序细节
            // #tr gtnr.line.step_click
            // # Click to inspect or edit multiplier
            // # zh_CN 点击查看详情或修改倍率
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
                                    StatCollector.translateToLocal(
                                        plan.steps.get(index)
                                            .recipe()
                                            .map()))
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
                    "▲",
                    102,
                    0,
                    () -> !locked && stepPage * STEP_ROWS + row > 0,
                    "gtnr.line.move_up",
                    () -> moveStep(stepPage * STEP_ROWS + row, -1)));
            // #tr gtnr.line.move_down
            // # Move step later
            // # zh_CN 下移工序
            line.child(
                miniArrow(
                    "▼",
                    102,
                    9,
                    () -> !locked && stepPage * STEP_ROWS + row + 1 < plan.steps.size(),
                    "gtnr.line.move_down",
                    () -> moveStep(stepPage * STEP_ROWS + row, 1)));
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

        pager(page, 0, 186, 137, () -> stepPage, () -> plan.steps.size(), STEP_ROWS, value -> stepPage = value);

        // Right toolbar (x = 142..232, w = 90)
        // #tr gtnr.line.double_tip
        // # Double all step multipliers
        // # zh_CN 全部工序倍率翻倍
        page.child(gatedButton(() -> "×2", 142, 21, 22, this::editable, () -> tr("gtnr.line.double_tip"), () -> {
            feedback = 0;
            session.send(DOUBLE, 0);
        }));
        // #tr gtnr.line.halve_tip
        // # Halve all even step multipliers
        // # zh_CN 全部偶数工序倍率减半
        page.child(gatedButton(() -> "÷2", 166, 21, 22, this::editable, () -> tr("gtnr.line.halve_tip"), () -> {
            feedback = 0;
            session.send(HALVE, 0);
        }));
        // #tr gtnr.line.paste
        // # Import a copied line into an empty draft
        // # zh_CN 从剪贴板导入空白方案
        // #tr gtnr.line.copy
        // # Copy line code to clipboard
        // # zh_CN 复制工序代码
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
                        session.paste();
                    } else {
                        copy();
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
                clear::openPanel));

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
        // # Encode pattern
        // # zh_CN 写入样板
        page.child(
            gatedButton(
                () -> tr("gtnr.line.encode"),
                142,
                43,
                90,
                () -> locked && !plan.outputs.isEmpty(),
                this::encodeTooltip,
                () -> {
                    feedback = 0;
                    session.send(ENCODE, 0);
                }).setEnabledIf(w -> locked));
        // #tr gtnr.line.unlock
        // # Unlock
        // # zh_CN 解锁编辑
        page.child(button(() -> tr("gtnr.line.unlock"), 142, 64, 90, () -> {
            feedback = 0;
            session.send(LOCK, 0);
        }).setEnabledIf(w -> locked));
        page.child(button(() -> tr("gtnr.line.result"), 142, 85, 90, () -> pages.setPage(2)));

        // Recessed status panel (x = 142, y = 108, w = 90, h = 96)
        page.child(well(142, 108, 90, 96));
        page.child(
            new Widget<>().pos(146, 111)
                .size(14)
                .overlay(
                    (ctx, x, y, w, h,
                        theme) -> (locked ? GTGuiTextures.OVERLAY_BUTTON_RECIPE_LOCKED
                            : hardware.accepts(plan) ? GTGuiTextures.OVERLAY_BUTTON_CHECKMARK
                                : GTGuiTextures.OVERLAY_BUTTON_CROSS).draw(ctx, x, y, w, h, theme)));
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
            coloredLabel(
                () -> tr(
                    locked ? "gtnr.line.state_locked" : hardware.accepts(plan) ? "gtnr.line.ready" : "gtnr.line.check"),
                () -> locked ? COLOR_OUT : hardware.accepts(plan) ? COLOR_OUT : COLOR_WARN,
                163,
                113,
                65,
                0.8f));
        page.child(
            new Widget<>().pos(146, 128)
                .size(82, 1)
                .background((ctx, x, y, w, h, theme) -> GuiDraw.drawRect(x, y, w, h, DIVIDER)));
        page.child(
            IKey.dynamic(this::message)
                .asWidget()
                .pos(146, 132)
                .size(82, 68)
                .textAlign(Alignment.TopLeft)
                .scale(0.75f)
                .color(this::messageColor)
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
        dialog.child(coloredLabel(this::detailTitle, () -> TEXT, 46, 7, 154, 0.85f));
        dialog.child(
            ButtonWidget.panelCloseButton()
                .name("line_close_details"));

        dialog.child(well(8, 24, 208, 114));
        detailList = materialList(10, 26, 204, 110);
        dialog.child(detailList);
        rebuildDetailList(true);

        dialog.child(well(8, 141, 208, 28));
        dialog.child(
            icon(
                () -> currentStep() == null ? null
                    : moduleIcon(
                        currentStep().recipe()
                            .module()),
                12,
                146).tooltipAutoUpdate(true)
                    .tooltipBuilder(t -> {
                        var step = currentStep();
                        if (step != null) {
                            int mod = step.recipe()
                                .module();
                            int need = LineRecipe.moduleLevel(
                                step.recipe()
                                    .source());
                            t.addLine(
                                new ItemStack(BlockLoader.lineModule, 1, BlockLineModule.moduleMeta(mod, need))
                                    .getDisplayName());
                        }
                    }));
        dialog.child(
            coloredLabel(
                () -> currentStep() == null ? ""
                    : StatCollector.translateToLocal(
                        currentStep().recipe()
                            .map()),
                () -> TEXT,
                34,
                143,
                178,
                0.8f));
        // #tr gtnr.line.single_run
        // # Per run: %s EU/t · %s tick (%s s)
        // # zh_CN 单次：%s EU/t · %s tick（%s s）
        dialog.child(coloredLabel(() -> {
            var step = currentStep();
            if (step == null) return "";
            var recipe = step.recipe()
                .source();
            return tr(
                "gtnr.line.single_run",
                formatNumber(recipe.mEUt),
                formatNumber(recipe.mDuration),
                formatSeconds(recipe.mDuration));
        }, () -> MUTED, 34, 155, 178, 0.78f));

        // #tr gtnr.line.multiplier
        // # Multiplier
        // # zh_CN 工序倍率
        dialog.child(label(() -> tr("gtnr.line.multiplier"), 8, 177, 52));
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
            .setMaxLength(7)
            .autoUpdateOnChange(true)
            .pos(62, 174)
            .size(86, 18)
            .setEnabledIf(w -> editable());
        dialog.child(countField);
        dialog.child(well(62, 174, 86, 18).setEnabledIf(w -> locked));
        dialog.child(coloredLabel(count::getStringValue, () -> MUTED, 66, 177, 78, 0.85f).setEnabledIf(w -> locked));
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
        dialog.child(coloredLabel(() -> detailError, () -> COLOR_ERR, 8, 196, 208, 0.75f));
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
                // # Enter a multiplier between 1 and %s.
                // # zh_CN 请输入 1 到 %s 之间的倍率。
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
        }));
        // #tr gtnr.line.cancel
        // # Cancel
        // # zh_CN 取消
        dialog.child(button(() -> tr("gtnr.line.cancel"), 102, 42, 82, handler::closePanel));
        return dialog;
    }

    private ParentWidget<?> summary() {
        var page = page("line_summary");
        // #tr gtnr.line.input
        // # Net inputs / ◇ retained
        // # zh_CN 净输入 / ◇ 常驻
        page.child(label(() -> tr("gtnr.line.input"), 0, 1, 114));
        // #tr gtnr.line.output
        // # Net outputs / ? chance
        // # zh_CN 净输出 / ? 概率
        page.child(label(() -> tr("gtnr.line.output"), 118, 1, 114));

        page.child(well(0, 14, 114, 114));
        page.child(well(118, 14, 114, 114));
        inputsList = materialList(2, 16, 110, 110);
        outputsList = materialList(120, 16, 110, 110);
        page.child(inputsList);
        page.child(outputsList);
        rebuildSummaryLists(true);

        page.child(well(0, 132, BODY_WIDTH, 50));
        // #tr gtnr.line.raw_work
        // # Raw total: %s EU · Serial %s tick
        // # zh_CN 原始总耗：%s EU · 串行 %s tick
        // #tr gtnr.line.raw_work_tip
        // # Sum of each step's base EU and serial duration before peak-power conversion and overclocking.
        // # zh_CN 各工序原始耗电与串行工时之和，实际单批耗时按最高工序功率折算并超频。
        page.child(
            coloredLabel(
                () -> plan.steps.isEmpty() ? ""
                    : tr("gtnr.line.raw_work", formatNumber(plan.energy), formatNumber(plan.workTicks)),
                () -> MUTED,
                5,
                135,
                BODY_WIDTH - 10,
                0.78f).tooltipBuilder(
                    t -> { if (!plan.steps.isEmpty()) t.addLine(IKey.lang("gtnr.line.raw_work_tip")); }));
        page.child(coloredLabel(this::rate, this::rateColor, 5, 149, BODY_WIDTH - 10, 0.8f));
        page.child(coloredLabel(this::message, this::messageColor, 5, 164, BODY_WIDTH - 10, 0.8f));

        page.child(button(() -> tr("gtnr.line.steps"), 0, 186, 70, () -> pages.setPage(1)));
        page.child(
            gatedButton(
                () -> tr("gtnr.line.encode"),
                74,
                186,
                76,
                () -> locked && !plan.outputs.isEmpty(),
                this::encodeTooltip,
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
                154,
                186,
                78,
                () -> !invalid && (locked || hardware.accepts(plan)),
                () -> locked || hardware.accepts(plan) ? "" : status(),
                () -> {
                    feedback = 0;
                    session.send(LOCK, 0);
                }).name("line_lock")
                    .setEnabledIf(w -> !(invalid && !locked)));
        // #tr gtnr.line.reset
        // # Clear invalid line
        // # zh_CN 清除失效方案
        page.child(button(() -> tr("gtnr.line.reset"), 154, 186, 78, () -> {
            feedback = 0;
            session.send(RESET, 0);
        }).setEnabledIf(w -> invalid && !locked));
        return page;
    }

    private String encodeTooltip() {
        if (!locked) {
            // #tr gtnr.line.encode_need_lock
            // # Lock this line before encoding an AE2 pattern.
            // # zh_CN 请先锁定方案再写入 AE2 样板。
            return tr("gtnr.line.encode_need_lock");
        }
        if (plan.outputs.isEmpty()) {
            // #tr gtnr.line.encode_no_output
            // # Chance-only lines have no guaranteed outputs for a pattern.
            // # zh_CN 纯概率产物方案没有确定产物，无法写入样板。
            return tr("gtnr.line.encode_no_output");
        }
        return "";
    }

    private ParentWidget<?> modules() {
        var page = page("line_modules");
        // Left diagram well with crisp orthogonal circuit tracks for rings I / II / III
        page.child(well(0, 0, 122, 124));
        page.child(
            new Widget<>().pos(0, 0)
                .size(122, 124)
                .background((ctx, x, y, w, h, theme) -> drawModuleTracks(ctx, x, y)));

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

        // Right module info card (fits all up to 6 recipe pools without truncation)
        page.child(well(126, 0, 106, 92));
        page.child(coloredLabel(this::moduleTitle, this::moduleTitleColor, 130, 4, 98, 0.8f));
        page.child(coloredLabel(this::moduleStatus, this::moduleStatusColor, 130, 16, 98, 0.78f));
        page.child(
            new Widget<>().pos(130, 28)
                .size(98, 1)
                .background((ctx, x, y, w, h, theme) -> GuiDraw.drawRect(x, y, w, h, DIVIDER)));
        for (int i = 0; i < 6; i++) {
            int row = i;
            page.child(
                coloredLabel(
                    () -> moduleDescription(row),
                    () -> moduleDescriptionColor(row),
                    130,
                    31 + i * 9,
                    98,
                    0.72f));
        }

        // Bottom-right performance sockets
        page.child(well(126, 96, 106, 28));
        page.child(socket(LineHardware.EFFICIENCY, 130, 101));
        page.child(socket(LineHardware.CAPACITY, 181, 101));
        // #tr gtnr.line.efficiency
        // # EU
        // # zh_CN 能效
        page.child(coloredLabel(() -> tr("gtnr.line.efficiency"), () -> TEXT, 151, 105, 28, 0.8f));
        // #tr gtnr.line.capacity
        // # Cap
        // # zh_CN 扩容
        page.child(coloredLabel(() -> tr("gtnr.line.capacity"), () -> TEXT, 202, 105, 28, 0.8f));
        return page;
    }

    private void drawModuleTracks(GuiContext ctx, int x, int y) {
        int core = hardware.core();
        int c1 = core >= 1 ? RING_ACTIVE : RING_LOCKED;
        int c2 = core >= 2 ? RING_ACTIVE : RING_LOCKED;
        int c3 = core >= 3 ? RING_ACTIVE : RING_LOCKED;

        // Ring III outer arch (top, left, right) + spokes
        GuiDraw.drawRect(x + 11, y + 12, 100, 1, c3);
        GuiDraw.drawRect(x + 11, y + 12, 1, 50, c3);
        GuiDraw.drawRect(x + 110, y + 12, 1, 50, c3);
        GuiDraw.drawRect(x + 60, y + 12, 2, 22, c3);
        GuiDraw.drawRect(x + 11, y + 61, 22, 2, c3);
        GuiDraw.drawRect(x + 88, y + 61, 23, 2, c3);

        // Ring II diamond/square track through (33,34)-(89,90)
        GuiDraw.drawBorderInsideXYWH(x + 33, y + 34, 56, 56, 1, c2);

        // Ring I inner cross through center (61, 62)
        GuiDraw.drawRect(x + 60, y + 38, 2, 48, c1);
        GuiDraw.drawRect(x + 37, y + 61, 48, 2, c1);

        // Tier legend at bottom-left
        GuiDraw.drawText("I", x + 5, y + 112, 0.75f, core >= 1 ? COLOR_ACCENT : MUTED, false);
        GuiDraw.drawText("II", x + 15, y + 112, 0.75f, core >= 2 ? COLOR_ACCENT : MUTED, false);
        GuiDraw.drawText("III", x + 28, y + 112, 0.75f, core >= 3 ? COLOR_ACCENT : MUTED, false);

        if (!canChangeModules) {
            // #tr gtnr.line.modules_busy
            // # Running
            // # zh_CN 运行中锁定
            String busy = tr("gtnr.line.modules_busy");
            int bw = (int) (ctx.getFontRenderer()
                .getStringWidth(busy) * 0.75f);
            GuiDraw.drawText(busy, x + 117 - bw, y + 112, 0.75f, COLOR_ERR, false);
        }
    }

    private boolean canSwapModulesNow() {
        var tile = multiblock.getBaseMetaTileEntity();
        return tile != null && tile.isServerSide() ? multiblock.canChangeModules() : canChangeModules;
    }

    private ItemSlot socket(int index, int x, int y) {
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
            protected void drawOverlay() {
                boolean core = index == ProductionLineController.CORE;
                boolean lockedByCore = !core && hardware.core() < LineHardware.minimumCore(index);
                boolean needed = !core && hardware.level(index) < plan.required(index);
                if (lockedByCore) {
                    GuiDraw.drawRect(1, 1, 16, 16, 0x881A1E28);
                }
                if (needed) {
                    GuiDraw.drawBorderInsideXYWH(0, 0, 18, 18, 1, 0xFFE09A20);
                }
                if (!canChangeModules) {
                    GuiDraw.drawRect(13, 13, 4, 4, COLOR_ERR);
                }
                super.drawOverlay();
            }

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
                if (hardware.level(index) < plan.required(index)) return GTGuiTextures.SLOT_ITEM_GOLD;
                return hardware.core() < LineHardware.minimumCore(index) ? GTGuiTextures.SLOT_ITEM_DARK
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
                if (index < LineHardware.EFFICIENCY) {
                    for (var pool : LineRecipe.GROUPS.get(index)) t.addLine(IKey.lang(pool.unlocalizedName));
                }
            });
    }

    private void appendSocketStatusTooltip(int index, RichTooltip tooltip) {
        if (index != ProductionLineController.CORE) {
            int tier = LineHardware.minimumCore(index);
            if (hardware.core() < tier) {
                tooltip.addLine("§c" + tr("gtnr.line.core", tier));
            } else if (hardware.level(index) < plan.required(index)) {
                // #tr gtnr.line.socket_need_upgrade
                // # Current line needs tier %s of this module.
                // # zh_CN 当前方案需要此模块的 %s 级版本。
                tooltip.addLine("§6" + tr("gtnr.line.socket_need_upgrade", plan.required(index)));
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
        int meta = index == ProductionLineController.CORE ? 0 : BlockLineModule.moduleMeta(index, plan.required(index));
        return new ItemStack(BlockLoader.lineModule, 1, meta);
    }

    private String moduleTitle() {
        ItemStack installed = multiblock.sockets()
            .getStackInSlot(module);
        if (module == ProductionLineController.CORE) {
            // #tr gtnr.line.core_slot
            // # Production Line Core
            // # zh_CN 产线封装核心
            // #tr gtnr.line.core_empty
            // # Core (empty)
            // # zh_CN 产线核心（未安装）
            return installed == null ? tr("gtnr.line.core_empty") : installed.getDisplayName();
        }
        return installed != null ? installed.getDisplayName() : moduleIcon(module).getDisplayName();
    }

    private int moduleTitleColor() {
        ItemStack installed = multiblock.sockets()
            .getStackInSlot(module);
        if (installed == null) return module == ProductionLineController.CORE ? COLOR_WARN : MUTED;
        return TEXT;
    }

    private String moduleStatus() {
        if (module == ProductionLineController.CORE) {
            // #tr gtnr.line.core_stat
            // # %s steps · %s threads
            // # zh_CN %s 工序 · %s 线程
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
        int tier = LineHardware.minimumCore(module);
        if (hardware.core() < tier) return tr("gtnr.line.core", tier);
        return tr("gtnr.line.level", hardware.level(module), plan.required(module));
    }

    private int moduleStatusColor() {
        if (module == ProductionLineController.CORE) return hardware.core() == 0 ? COLOR_WARN : COLOR_ACCENT;
        if (hardware.core() < LineHardware.minimumCore(module)) return COLOR_ERR;
        int need = plan.required(module);
        if (need == 0) return MUTED;
        return hardware.level(module) >= need ? COLOR_OUT : COLOR_WARN;
    }

    private String moduleDescription(int row) {
        if (module == ProductionLineController.CORE) {
            // #tr gtnr.line.core_runs
            // # Total ×%s
            // # zh_CN 总倍率 ×%s
            // #tr gtnr.line.base_oc
            // # IV · No overclock
            // # zh_CN IV · 不超频
            // #tr gtnr.line.standard_oc
            // # ZPM · Normal OC
            // # zh_CN ZPM · 普通超频
            // #tr gtnr.line.perfect_oc
            // # MAX · Perfect OC
            // # zh_CN MAX · 无损超频
            // #tr gtnr.line.ring_unlock_1
            // # Unlocks inner ring (4)
            // # zh_CN 解锁内圈 4 个模块槽
            // #tr gtnr.line.ring_unlock_2
            // # Unlocks inner + mid (8)
            // # zh_CN 解锁内中两圈 8 个槽
            // #tr gtnr.line.ring_unlock_3
            // # Unlocks all + EU/Cap
            // # zh_CN 解锁全部模块与性能槽
            return switch (row) {
                case 0 -> hardware.core() == 0 ? "" : tr("gtnr.line.core_runs", formatNumber(hardware.runLimit()));
                case 1 -> switch (hardware.core()) {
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
                case 3 -> canChangeModules ? "" : tr("gtnr.line.modules_busy");
                default -> "";
            };
        }
        if (module >= LineHardware.EFFICIENCY) {
            return switch (row) {
                case 0 -> "I   " + (module == LineHardware.EFFICIENCY ? "−10% EU" : "×4");
                case 1 -> "II  " + (module == LineHardware.EFFICIENCY ? "−20% EU" : "×10");
                case 2 -> tr("gtnr.line.core", LineHardware.minimumCore(module));
                default -> "";
            };
        }
        var pools = LineRecipe.GROUPS.get(module);
        return row < pools.size() ? StatCollector.translateToLocal(pools.get(row).unlocalizedName) : "";
    }

    private int moduleDescriptionColor(int row) {
        if (module == ProductionLineController.CORE && row == 3 && !canChangeModules) return COLOR_ERR;
        if (module >= LineHardware.EFFICIENCY && row == 2) return hardware.core() < 3 ? COLOR_ERR : MUTED;
        return TEXT;
    }

    private String limits() {
        // #tr gtnr.line.limits
        // # Steps %s/%s Total ×%s/%s Threads %s
        // # zh_CN 工序 %s/%s 总倍率 %s/%s 线程 %s
        return tr(
            "gtnr.line.limits",
            plan.steps.size(),
            hardware.stepLimit(),
            formatNumber(plan.runs),
            formatNumber(hardware.runLimit()),
            hardware.threads());
    }

    private String compactLimits() {
        // #tr gtnr.line.limits_compact
        // # %s/%s steps · ×%s/%s · %sT
        // # zh_CN 工序 %s/%s · ×%s/%s · %s线程
        return tr(
            "gtnr.line.limits_compact",
            plan.steps.size(),
            hardware.stepLimit(),
            formatNumber(plan.runs),
            formatNumber(hardware.runLimit()),
            hardware.threads());
    }

    private String rate() {
        if (plan.steps.isEmpty()) return "";
        var result = hardware.rate(plan, voltage);
        // #tr gtnr.line.power
        // # Minimum %s EU/t · Available voltage %s
        // # zh_CN 至少 %s EU/t · 可用电压 %s
        if (result == null) return tr("gtnr.line.power", formatNumber(plan.peak), formatNumber(voltage));
        // #tr gtnr.line.time
        // # Per batch at full power: %s EU/t · %s ticks
        // # zh_CN 满功率单批 %s EU/t · %s tick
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

    private int rateColor() {
        if (plan.steps.isEmpty()) return MUTED;
        return hardware.rate(plan, voltage) == null ? COLOR_ERR : COLOR_ACCENT;
    }

    private String status() {
        // #tr gtnr.line.invalid
        // # Missing recipe. Clear this line on the final recipe tab.
        // # zh_CN 配方失效，可在最终配方页清除该方案
        if (invalid) return tr("gtnr.line.invalid");
        // #tr gtnr.line.no_core
        // # Install a core on the modules tab.
        // # zh_CN 请在模块页中心放入产线封装核心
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
        int missing = hardware.missing(plan);
        // #tr gtnr.line.need
        // # Missing %s. Check the core tier.
        // # zh_CN 缺少 %s，请检查核心等级
        if (missing >= 0) return tr(
            "gtnr.line.need",
            new ItemStack(BlockLoader.lineModule, 1, BlockLineModule.moduleMeta(missing, plan.required(missing)))
                .getDisplayName());
        // #tr gtnr.line.empty
        // # A line must consume and produce materials.
        // # zh_CN 方案必须有实际消耗和产物
        if (!plan.executable()) return tr("gtnr.line.empty");
        // #tr gtnr.line.limit
        // # Exceeds core voltage, step or multiplier limit.
        // # zh_CN 超过核心电压、工序或倍率上限
        if (!hardware.accepts(plan)) return tr("gtnr.line.limit");
        // #tr gtnr.line.duration
        // # Batch duration overflows. Reduce the multipliers.
        // # zh_CN 耗时超出上限，请降低倍率
        if (hardware.rate(plan, hardware.voltage()) == null) return tr("gtnr.line.duration");
        // #tr gtnr.line.locked
        // # Locked · check supply and retained materials
        // # zh_CN 已锁定 · 请确保供料和常驻物品齐全
        // #tr gtnr.line.draft
        // # Draft · confirm on the final recipe tab
        // # zh_CN 草稿 · 在最终配方页确认锁定
        return tr(locked ? "gtnr.line.locked" : "gtnr.line.draft");
    }

    private int statusColor() {
        if (invalid || hardware.core() == 0) return COLOR_ERR;
        if (plan.steps.isEmpty()) return MUTED;
        if (hardware.missing(plan) >= 0 || !plan.executable()
            || !hardware.accepts(plan)
            || hardware.rate(plan, hardware.voltage()) == null) return COLOR_ERR;
        return locked ? COLOR_OUT : COLOR_WARN;
    }

    private String message() {
        return switch (feedback) {
            // #tr gtnr.line.rejected
            // # Invalid change. Check the recipe and multiplier limit.
            // # zh_CN 未能应用，请检查配方、倍率和容量
            case 1 -> tr("gtnr.line.rejected");
            // #tr gtnr.line.no_balance
            // # No unique ratio within limits. Adjust manually.
            // # zh_CN 限额内无唯一配比，请手动调整倍率
            case 2 -> tr("gtnr.line.no_balance");
            // #tr gtnr.line.no_pattern
            // # Check blank patterns, free space and guaranteed outputs.
            // # zh_CN 请检查空白样板、背包空间和确定产物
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
            default -> status();
        };
    }

    private int messageColor() {
        return switch (feedback) {
            case 1, 2, 3, 5, 7 -> COLOR_ERR;
            case 4, 6 -> COLOR_OUT;
            case 8 -> COLOR_WARN;
            default -> statusColor();
        };
    }

    private boolean editable() {
        return !locked && !plan.steps.isEmpty();
    }

    private void copy() {
        setClipboard(plan.exportCode());
        feedback = 6;
    }

    private void select(int index) {
        if (index < 0 || index >= plan.steps.size()) {
            ingredients.clear();
            rebuildDetailList(true);
            return;
        }
        boolean stepChanged = selected != index;
        selected = index;
        ingredients.clear();
        var step = plan.steps.get(index);
        if (stepChanged || countField == null || !countField.isFocused()) {
            count.setStringValue(Integer.toString(step.runs()));
        }
        step.visit(
            (key, amount, chance) -> ingredients.add(
                new Row(
                    key,
                    Math.abs(amount),
                    amount == 0 ? "◇" : amount < 0 ? "−" : chance < 10000 ? "?" : "+",
                    chance,
                    amount == 0 ? COLOR_RESERVE : amount < 0 ? COLOR_IN : chance < 10000 ? COLOR_CHANCE : COLOR_OUT)));
        rebuildDetailList(stepChanged);
    }

    private void refresh(NBTTagCompound state) {
        int oldSlot = slot;
        int oldSelected = selected;
        int previousSize = plan.steps.size();
        slot = state.getInteger("slot");
        revision = state.getInteger("revision");
        hardware = new LineHardware(state.getInteger("core"), state.getInteger("modules"));
        voltage = state.getLong("voltage");
        locked = state.getBoolean("locked");
        canChangeModules = !state.hasKey("canChangeModules") || state.getBoolean("canChangeModules");
        int incomingFeedback = state.getInteger("feedback");
        if (incomingFeedback != 0 || oldSlot != slot) feedback = incomingFeedback;
        int[] states = state.getIntArray("slotStates");
        int[] counts = state.getIntArray("slotSteps");
        int[] runs = state.getIntArray("slotRuns");
        for (int i = 0; i < ProductionLineController.SLOTS; i++) {
            slotStates[i] = i < states.length ? states[i] : SLOT_EMPTY;
            slotSteps[i] = i < counts.length ? counts[i] : 0;
            slotRuns[i] = i < runs.length ? runs[i] : 0;
        }

        LinePlan updated = state.getBoolean("invalid") ? null : LinePlan.load(state.getTagList("steps", 10));
        invalid = updated == null;
        plan = invalid ? LinePlan.EMPTY : updated;
        inputs.clear();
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
        plan.inputs.forEach((key, n) -> inputs.add(new Row(key, n, "", 10000, TEXT)));
        plan.reserves.forEach((key, n) -> inputs.add(new Row(key, n, "◇", 10000, COLOR_RESERVE)));
        plan.outputs.forEach((key, n) -> outputs.add(new Row(key, n, "", 10000, COLOR_OUT)));
        for (var chance : plan.chances) {
            outputs.add(
                new Row(chance.material(), chance.amount() * chance.runs(), "?", chance.probability(), COLOR_CHANCE));
        }

        boolean slotChanged = oldSlot != slot;
        boolean moved = !slotChanged && pendingSelect >= 0 && pendingSelect < plan.steps.size();
        boolean appended = !slotChanged && plan.steps.size() > previousSize;
        if (slotChanged) {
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
            rebuildDetailList(true);
        } else {
            boolean keepInput = !slotChanged && selected == oldSelected && countField != null && countField.isFocused();
            String savedInput = keepInput ? count.getStringValue() : null;
            select(selected);
            if (savedInput != null) count.setStringValue(savedInput);
        }
    }

    private void rebuildSummaryLists(boolean resetScroll) {
        rebuildMaterialList(inputsList, inputs, 106, () -> 1, resetScroll);
        rebuildMaterialList(outputsList, outputs, 106, () -> 1, resetScroll);
    }

    private void rebuildDetailList(boolean resetScroll) {
        rebuildMaterialList(detailList, ingredients, 200, this::previewRuns, resetScroll);
    }

    private static ListWidget<IWidget, ?> materialList(int x, int y, int width, int height) {
        return new ListWidget<>().pos(x, y)
            .size(width, height)
            .scrollDirection(new VerticalScrollData(false, 4));
    }

    private static void rebuildMaterialList(ListWidget<IWidget, ?> list, List<Row> rows, int width,
        IntSupplier scaleRuns, boolean resetScroll) {
        if (list == null) return;
        int prevScroll = resetScroll ? 0
            : list.getScrollData()
                .getScroll();
        list.removeAll();
        for (int i = 0; i < rows.size(); i++) {
            list.child(materialRow(rows.get(i), i, width, scaleRuns));
        }
        if (list.isValid()) {
            list.scheduleResize();
            list.getScrollData()
                .scrollTo(list.getScrollArea(), prevScroll);
        }
    }

    private static ParentWidget<?> materialRow(Row row, int index, int width, IntSupplier scaleRuns) {
        var container = new ParentWidget<>().size(width, 20)
            .background((ctx, l, t, w, h, theme) -> {
                GuiDraw.drawRect(l, t, w, h, index % 2 == 1 ? WELL_ZEBRA : WELL_FILL);
                GuiDraw.drawRect(l, t + h - 1, w, 1, 0xFFB8C0D0);
            });
        container.child(icon(() -> row.stack, 0, 1).tooltipBuilder(t -> t.addFromItem(row.stack)));
        container.child(
            new Widget<>().pos(20, 1)
                .size(width - 21, 18)
                .overlay((ctx, l, t, w, h, theme) -> {
                    int mult = Math.max(1, scaleRuns.getAsInt());
                    drawEntry(ctx, l, t, w, row.name, row.amountText(mult), row.color, row.color);
                })
                .tooltipAutoUpdate(true)
                .tooltipBuilder(t -> t.addLine(row.fullText(Math.max(1, scaleRuns.getAsInt())))));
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

    private static Widget<?> well(int x, int y, int width, int height) {
        return new Widget<>().pos(x, y)
            .size(width, height)
            .background((ctx, l, t, w, h, theme) -> {
                GuiDraw.drawRect(l, t, w, h, WELL_FILL);
                GuiDraw.drawRect(l, t, w, 1, WELL_DARK_BORDER);
                GuiDraw.drawRect(l, t, 1, h, WELL_DARK_BORDER);
                GuiDraw.drawRect(l, t + h - 1, w, 1, WELL_LIGHT_BORDER);
                GuiDraw.drawRect(l + w - 1, t, 1, h, WELL_LIGHT_BORDER);
            });
    }

    private static ButtonWidget<?> button(Supplier<String> text, int x, int y, int width, Runnable click) {
        return new ButtonWidget<>().pos(x, y)
            .size(width, 18)
            .background(GTGuiTextures.BUTTON_STANDARD)
            .overlay(IKey.dynamic(text))
            .onMousePressed(mouse -> {
                if (mouse == 0) click.run();
                return true;
            });
    }

    private static ButtonWidget<?> gatedButton(Supplier<String> text, int x, int y, int width, BooleanSupplier active,
        Supplier<String> tooltip, Runnable click) {
        return new ButtonWidget<>().pos(x, y)
            .size(width, 18)
            .background(
                new DynamicDrawable(
                    () -> active.getAsBoolean() ? GTGuiTextures.BUTTON_STANDARD
                        : GTGuiTextures.BUTTON_STANDARD_DISABLED))
            .overlay((ctx, l, t, w, h, theme) -> {
                String value = text.get();
                if (value == null || value.isEmpty()) return;
                float scale = 0.85f;
                String drawn = fit(ctx, value, (int) ((w - 4) / scale));
                float tw = ctx.getFontRenderer()
                    .getStringWidth(drawn) * scale;
                GuiDraw.drawText(
                    drawn,
                    l + (w - tw) / 2f,
                    t + (h - 8 * scale) / 2f + 0.5f,
                    scale,
                    active.getAsBoolean() ? 0xFFFFFFFF : 0xFFA8B0BE,
                    active.getAsBoolean());
            })
            .tooltipAutoUpdate(true)
            .tooltipBuilder(t -> {
                String tip = tooltip.get();
                if (tip != null && !tip.isEmpty()) t.addLine(tip);
            })
            .onMousePressed(mouse -> {
                if (mouse == 0 && active.getAsBoolean()) click.run();
                return true;
            });
    }

    private static ButtonWidget<?> gatedAction(IDrawable icon, int x, int y, int size, BooleanSupplier active,
        Supplier<String> hint, Runnable run) {
        return new ButtonWidget<>().pos(x, y)
            .size(size)
            .background(
                new DynamicDrawable(
                    () -> active.getAsBoolean() ? GTGuiTextures.BUTTON_STANDARD
                        : GTGuiTextures.BUTTON_STANDARD_DISABLED))
            .overlay((ctx, l, t, w, h, theme) -> {
                icon.draw(ctx, l, t, w, h, theme);
                if (!active.getAsBoolean()) GuiDraw.drawRect(l + 1, t + 1, w - 2, h - 2, 0x66404652);
            })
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

    private static ButtonWidget<?> miniArrow(String glyph, int x, int y, BooleanSupplier active, String hintKey,
        Runnable click) {
        return new ButtonWidget<>().pos(x, y)
            .size(10, 9)
            .background(
                new DynamicDrawable(
                    () -> active.getAsBoolean() ? GTGuiTextures.BUTTON_STANDARD
                        : GTGuiTextures.BUTTON_STANDARD_DISABLED))
            .overlay((ctx, l, t, w, h, theme) -> {
                float scale = 0.65f;
                float tw = ctx.getFontRenderer()
                    .getStringWidth(glyph) * scale;
                GuiDraw.drawText(glyph, l + (w - tw) / 2f, t + 2, scale, active.getAsBoolean() ? TEXT : MUTED, false);
            })
            .tooltipBuilder(t -> t.addLine(IKey.lang(hintKey)))
            .onMousePressed(mouse -> {
                if (mouse == 0 && active.getAsBoolean()) click.run();
                return true;
            });
    }

    private static Widget<?> label(Supplier<String> text, int x, int y, int width) {
        return coloredLabel(text, () -> TEXT, x, y, width, 0.8f);
    }

    private static Widget<?> coloredLabel(Supplier<String> text, IntSupplier color, int x, int y, int width,
        float scale) {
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
                GuiDraw.drawText(fit(ctx, value, max), l, t + 2, scale, color.getAsInt(), false);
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

    private static void drawEntry(GuiContext context, float x, float top, float width, String name, String amount,
        int nameColor, int amountColor) {
        final float scale = 0.75f;
        var font = context.getFontRenderer();
        int max = (int) (width / scale);
        int amountWidth = font.getStringWidth(amount);
        boolean split = font.getStringWidth(name) + amountWidth + 5 > max;
        GuiDraw.drawText(fit(context, name, max), x, top + (split ? 1 : 5), scale, nameColor, false);
        GuiDraw.drawText(
            fit(context, amount, max),
            x + Math.max(0, width - amountWidth * scale),
            top + (split ? 9 : 5),
            scale,
            amountColor,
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
        final int color;

        Row(LineMaterial key, long quantity, String prefix, int chance, int color) {
            this.stack = key.fluid() ? GTUtility.getFluidDisplayStack(key.fluidStack(), false, true) : key.itemStack();
            this.fluid = key.fluid();
            this.baseQuantity = quantity;
            this.chance = chance;
            this.color = color;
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

        private int lastRevision = -1;
        private LineHardware lastHardware;
        private long lastVoltage = -1;
        private boolean lastCanChangeModules = true;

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

        private void paste() {
            if (!isValid()) return;
            String code = getClipboard();
            if (code.length() > LinePlan.MAX_CODE || !code.startsWith("GTNR1;")) {
                feedback = 1;
                return;
            }
            syncToServer(PASTE, buf -> {
                buf.writeInt(revision);
                buf.writeInt(slot);
                buf.writeStringToBuffer(code);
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
            if (init || lastRevision != multiblock.revision()
                || !multiblock.hardware()
                    .equals(lastHardware)
                || lastVoltage != multiblock.getMaxInputVoltage()
                || lastCanChangeModules != multiblock.canChangeModules()) snapshot(0);
        }

        private void snapshot(int code) {
            NBTTagCompound tag = new NBTTagCompound();
            lastRevision = multiblock.revision();
            lastHardware = multiblock.hardware();
            lastVoltage = multiblock.getMaxInputVoltage();
            lastCanChangeModules = multiblock.canChangeModules();
            tag.setInteger("revision", lastRevision);
            tag.setInteger("slot", slot);
            tag.setInteger("core", lastHardware.core());
            tag.setInteger("modules", lastHardware.modules());
            tag.setLong("voltage", lastVoltage);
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
            if (current == null) tag.setBoolean("invalid", true);
            else tag.setTag("steps", current.save());
            syncToClient(0, buf -> buf.writeNBTTagCompoundToBuffer(tag));
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void readOnClient(int id, PacketBuffer buf) throws IOException {
            var state = buf.readNBTTagCompoundFromBuffer();
            net.minecraft.client.Minecraft.getMinecraft()
                .func_152344_a(() -> { if (isValid() && state != null) refresh(state); });
        }

        @Override
        public void readOnServer(int action, PacketBuffer buf) throws IOException {
            if (action < SELECT || action > MOVE) return;
            int version = buf.readInt();
            int expectedSlot = buf.readInt();
            String pool = action == IMPORT ? buf.readStringFromBuffer(160)
                : action == PASTE ? buf.readStringFromBuffer(LinePlan.MAX_CODE) : "";
            String id = action == IMPORT ? buf.readStringFromBuffer(64) : "";
            int index = action == IMPORT || action == PASTE ? 0 : buf.readInt();
            int value = action == IMPORT || action == PASTE ? 0 : buf.readInt();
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
            if (action == RESET) return multiblock.replace(slot, LinePlan.EMPTY) ? 0 : 1;
            if (current == null) return 1;
            if (action == LOCK) return multiblock.toggleLock(slot) ? 0 : 1;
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
