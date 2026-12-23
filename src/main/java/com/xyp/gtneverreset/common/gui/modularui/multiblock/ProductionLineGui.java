package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.IPanelHandler;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.ItemDrawable;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.value.ObjectValue;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.SyncHandler;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.Dialog;
import com.cleanroommc.modularui.widgets.ItemDisplayWidget;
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
import gregtech.api.util.GTUtility;

public final class ProductionLineGui extends RightTabbedMachineGui<ProductionLineController> {

    private static final int HEIGHT = 206, ROWS = 6;
    private static final int SELECT = 0, IMPORT = 1, EDIT = 2, BALANCE = 3, DOUBLE = 4, HALVE = 5, LOCK = 6, ENCODE = 7,
        RESET = 8, DETECT = 9, PASTE = 10;
    private static final int TEXT = 0xff202530, WHITE = 0xffeeeeee, AQUA = 0xff55ffff, GOLD = 0xffffbb55,
        GREEN = 0xff88ee88;
    private final Session session = new Session();
    private final StringValue count = new StringValue("1");
    private final List<Row> ingredients = new ArrayList<>(), inputs = new ArrayList<>(), outputs = new ArrayList<>();
    private final List<ItemStack> products = new ArrayList<>();
    private LinePlan plan = LinePlan.EMPTY;
    private LineHardware hardware = LineHardware.OFFLINE;
    private int slot, revision, selected, stepPage, detailPage, summaryPage, module = ProductionLineController.CORE,
        feedback;
    private boolean locked, invalid;
    private long voltage;

    public ProductionLineGui(ProductionLineController machine) {
        super(machine, HEIGHT, "line", 1, false);
    }

    @Override
    protected void registerSyncValues(PanelSyncManager sync) {
        super.registerSyncValues(sync);
        sync.syncValue("lineEditor", session);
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

    private ParentWidget<?> operation(ModularPanel panel, PanelSyncManager sync) {
        var page = page("line_operation");
        // #tr gtnr.line.plan
        // # Line %s
        // # zh_CN 方案 %s
        page.child(label(() -> tr("gtnr.line.plan", slot + 1), 0, 4, 44, TEXT));
        for (int i = 0; i < ProductionLineController.SLOTS; i++) {
            int index = i;
            page.child(
                button(
                    () -> (slot == index ? "§e" : "") + (index + 1),
                    46 + i * 22,
                    0,
                    21,
                    () -> session.send(SELECT, index)).name("line_select_" + index));
        }
        page.child(button(() -> tr("gtnr.line.steps"), 138, 0, 94, () -> pages.setPage(1)));
        page.child(label(this::status, 0, 23, BODY_WIDTH, TEXT));
        page.child(label(this::limits, 0, 38, BODY_WIDTH, TEXT));
        page.child(label(this::rate, 0, 53, BODY_WIDTH, TEXT));
        page.child(createTerminalRow(panel, sync).pos(0, 70));
        return page;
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
        return 54;
    }

    @Override
    protected int getTerminalWidgetHeight() {
        return 54;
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

    private ParentWidget<?> steps(ModularPanel parent, PanelSyncManager sync) {
        var page = page("line_steps");
        var detail = sync.syncedPanel("line_details", false, (manager, handler) -> detailPanel(parent, handler));
        var clear = sync.syncedPanel("line_clear", false, (manager, handler) -> confirmClear(parent, handler));
        page.child(label(() -> tr("gtnr.line.plan", slot + 1) + "   " + limits(), 0, 1, BODY_WIDTH, TEXT));
        page.child(well(0, 16, 119, 157));
        for (int i = 0; i < 8; i++) {
            int row = i;
            int y = 19 + i * 19;
            var line = new ParentWidget<>().pos(3, y)
                .size(113, 18)
                .setEnabledIf(w -> stepPage * 8 + row < plan.steps.size());
            line.child(
                new Widget<>().size(113, 18)
                    .background((ctx, x, top, w, h, theme) -> {
                        int index = stepPage * 8 + row;
                        GuiDraw.drawRect(x, top, w, h, selected == index ? 0xff344a62 : 0xff172239);
                    }));
            line.child(
                icon(() -> stepPage * 8 + row < products.size() ? products.get(stepPage * 8 + row) : null, 1, 1));
            // #tr gtnr.line.step
            // # Step %s
            // # zh_CN 工序 %s
            line.child(label(() -> tr("gtnr.line.step", stepPage * 8 + row + 1), 20, 3, 31, WHITE));
            line.child(label(() -> {
                int index = stepPage * 8 + row;
                return index >= plan.steps.size() ? ""
                    : "×" + plan.steps.get(index)
                        .runs();
            }, 51, 3, 25, AQUA));
            line.child(
                new ButtonWidget<>().pos(0, 0)
                    .size(77, 18)
                    .name("line_step_" + i)
                    .background(IDrawable.EMPTY)
                    .disableHoverBackground()
                    .tooltipAutoUpdate(true)
                    .tooltipBuilder(t -> {
                        int index = stepPage * 8 + row;
                        if (index < plan.steps.size()) t.addLine(
                            products.get(index)
                                .getDisplayName())
                            .addLine(
                                StatCollector.translateToLocal(
                                    plan.steps.get(index)
                                        .recipe()
                                        .map()));
                    })
                    .onMousePressed(mouse -> {
                        if (mouse == 0) openStep(stepPage * 8 + row, detail);
                        return true;
                    }));
            // #tr gtnr.line.details
            // # Step details
            // # zh_CN 工序细节
            line.child(
                action(
                    GTGuiTextures.OVERLAY_BUTTON_ALLOW_INPUT,
                    77,
                    0,
                    18,
                    "gtnr.line.details",
                    () -> openStep(stepPage * 8 + row, detail)).name("line_view_" + i));
            // #tr gtnr.line.remove
            // # Shift-click to remove
            // # zh_CN Shift + 单击删除工序
            line.child(action(GTGuiTextures.OVERLAY_BUTTON_BLOCK_INPUT, 96, 0, 17, "gtnr.line.remove", () -> {
                if (Interactable.hasShiftDown()) {
                    select(stepPage * 8 + row);
                    session.send(EDIT, 0);
                }
            }).setEnabledIf(w -> !locked));
            page.child(line);
        }
        pager(page, 0, 178, 119, () -> stepPage, () -> plan.steps.size(), 8, value -> stepPage = value);
        page.child(
            action(
                GTGuiTextures.OVERLAY_BUTTON_POWER_SWITCH_ON,
                128,
                20,
                34,
                "gtnr.line.result",
                () -> pages.setPage(2)));
        page.child(button(() -> "×2", 165, 20, 26, () -> session.send(DOUBLE, 0)).setEnabledIf(w -> editable()));
        page.child(button(() -> "÷2", 165, 39, 26, () -> session.send(HALVE, 0)).setEnabledIf(w -> editable()));
        // #tr gtnr.line.paste
        // # Import a copied line into an empty draft
        // # zh_CN 从剪贴板导入空白方案
        page.child(
            action(GTGuiTextures.OVERLAY_BUTTON_IMPORT, 206, 20, 19, "gtnr.line.paste", session::paste)
                .setEnabledIf(w -> plan.steps.isEmpty() && !locked && !invalid));
        // #tr gtnr.line.copy
        // # Copy line code to clipboard
        // # zh_CN 复制工序代码
        page.child(
            action(GTGuiTextures.OVERLAY_BUTTON_EXPORT, 206, 20, 19, "gtnr.line.copy", this::copy)
                .setEnabledIf(w -> !plan.steps.isEmpty()));
        // #tr gtnr.line.clear
        // # Clear line
        // # zh_CN 清空方案
        page.child(
            action(GTGuiTextures.OVERLAY_BUTTON_CROSS, 206, 40, 19, "gtnr.line.clear", clear::openPanel)
                .setEnabledIf(w -> editable()));
        // #tr gtnr.line.detect
        // # Detect step
        // # zh_CN 检测工序
        page.child(
            button(() -> tr("gtnr.line.detect"), 128, 65, 97, () -> session.send(DETECT, 0))
                .setEnabledIf(w -> !locked && !invalid)
                .tooltipBuilder(
                    t -> t.addLine(
                        // #tr gtnr.line.detect_help
                        // # Put a GT machine and example inputs into the input buses and hatches. No material is used.
                        // # zh_CN 将 GT 主机和配方原料放入输入总线及输入仓，检测不消耗材料。
                        IKey.lang("gtnr.line.detect_help"))));
        // #tr gtnr.line.balance
        // # Auto-balance
        // # zh_CN 自动配平
        page.child(
            button(() -> tr("gtnr.line.balance"), 128, 86, 97, () -> session.send(BALANCE, 0)).name("line_balance")
                .setEnabledIf(w -> editable()));
        page.child(button(() -> tr("gtnr.line.result"), 128, 107, 97, () -> pages.setPage(2)));
        page.child(
            button(() -> tr("gtnr.line.encode"), 128, 65, 97, () -> session.send(ENCODE, 0)).setEnabledIf(w -> locked));
        page.child(
            button(() -> tr("gtnr.line.unlock"), 128, 86, 97, () -> session.send(LOCK, 0)).setEnabledIf(w -> locked));
        page.child(
            new Widget<>().pos(128, 134)
                .size(16)
                .overlay(
                    (ctx, x, y, w, h, theme) -> (hardware.accepts(plan) ? GTGuiTextures.OVERLAY_BUTTON_CHECKMARK
                        : GTGuiTextures.OVERLAY_BUTTON_CROSS).draw(ctx, x, y, w, h, theme)));
        // #tr gtnr.line.ready
        // # Valid line
        // # zh_CN 工序有效
        // #tr gtnr.line.check
        // # Check line
        // # zh_CN 待检查
        page.child(label(() -> tr(hardware.accepts(plan) ? "gtnr.line.ready" : "gtnr.line.check"), 148, 137, 80, TEXT));
        page.child(well(124, 155, 108, 45));
        page.child(
            new Widget<>().pos(129, 159)
                .size(98, 36)
                .overlay((ctx, x, y, w, h, theme) -> {
                    int row = 0;
                    for (Object line : ctx.getFontRenderer()
                        .listFormattedStringToWidth(message(), 122)) {
                        if (row >= 4) break;
                        GuiDraw.drawText(line.toString(), x, y + row++ * 9, .8f, AQUA, false);
                    }
                })
                .tooltipAutoUpdate(true)
                .tooltipBuilder(t -> t.addLine(message())));
        return page;
    }

    private void openStep(int index, IPanelHandler panel) {
        if (index < 0 || index >= plan.steps.size()) return;
        select(index);
        panel.openPanel();
    }

    private ModularPanel detailPanel(ModularPanel parent, IPanelHandler handler) {
        var dialog = dialog("line_details", parent, 220, 200);
        dialog.child(label(() -> tr("gtnr.line.details") + "  " + (selected + 1), 8, 7, 192, TEXT));
        dialog.child(button(() -> "×", 196, 4, 18, handler::closePanel).name("line_close_details"));
        dialog.child(well(8, 24, 182, 112));
        for (int i = 0; i < ROWS; i++) {
            int row = i;
            material(dialog, ingredients, () -> detailPage * ROWS + row, 12, 26 + i * 18, 174);
        }
        dialog.child(button(() -> "▲", 193, 25, 18, () -> detailPage = Math.max(0, detailPage - 1)));
        dialog.child(label(() -> Integer.toString(detailPage + 1), 195, 72, 17, TEXT));
        dialog.child(
            button(
                () -> "▼",
                193,
                116,
                18,
                () -> detailPage = Math.min(Math.max(0, (ingredients.size() - 1) / ROWS), detailPage + 1)));
        dialog.child(
            icon(
                () -> plan.steps.isEmpty() ? null
                    : moduleIcon(
                        plan.steps.get(selected)
                            .recipe()
                            .module()),
                10,
                144));
        dialog.child(
            label(
                () -> plan.steps.isEmpty() ? ""
                    : StatCollector.translateToLocal(
                        plan.steps.get(selected)
                            .recipe()
                            .map()),
                32,
                139,
                178,
                TEXT));
        dialog.child(label(() -> {
            if (plan.steps.isEmpty()) return "";
            var recipe = plan.steps.get(selected)
                .recipe()
                .source();
            return recipe.mEUt + " EU/t    " + recipe.mDuration + " t    (" + recipe.mDuration / 20.0 + " s)";
        }, 32, 153, 180, TEXT));
        // #tr gtnr.line.multiplier
        // # Multiplier
        // # zh_CN 工序倍率
        dialog.child(label(() -> tr("gtnr.line.multiplier"), 9, 175, 56, TEXT));
        dialog.child(
            new TextFieldWidget().value(count)
                .setMaxLength(7)
                .autoUpdateOnChange(true)
                .pos(68, 172)
                .size(76, 16)
                .setEnabledIf(w -> editable()));
        dialog.child(label(() -> count.getStringValue(), 68, 175, 76, TEXT).setEnabledIf(w -> locked));
        // #tr gtnr.line.apply
        // # Apply
        // # zh_CN 应用
        dialog.child(button(() -> tr("gtnr.line.apply"), 148, 171, 62, () -> {
            try {
                int value = Integer.parseInt(count.getStringValue());
                if (value > 0) session.send(EDIT, value);
                else feedback = 1;
            } catch (NumberFormatException error) {
                feedback = 1;
            }
            handler.closePanel();
        }).name("line_apply")
            .setEnabledIf(w -> editable()));
        return dialog;
    }

    private ModularPanel confirmClear(ModularPanel parent, IPanelHandler handler) {
        var dialog = dialog("line_clear", parent, 190, 70);
        // #tr gtnr.line.confirm_clear
        // # Remove all steps from line %s?
        // # zh_CN 确定要清除方案 %s 中的全部工序吗？
        dialog.child(label(() -> tr("gtnr.line.confirm_clear", slot + 1), 10, 13, 170, TEXT));
        dialog.child(button(() -> tr("gtnr.line.clear"), 10, 39, 80, () -> {
            session.send(RESET, 0);
            handler.closePanel();
        }));
        // #tr gtnr.line.cancel
        // # Cancel
        // # zh_CN 取消
        dialog.child(button(() -> tr("gtnr.line.cancel"), 100, 39, 80, handler::closePanel));
        return dialog;
    }

    private static ModularPanel dialog(String name, ModularPanel parent, int w, int h) {
        var panel = new Dialog<>(name);
        panel.relative(parent)
            .center()
            .size(w, h)
            .excludeAreaInRecipeViewer();
        panel.setDisablePanelsBelow(true)
            .setCloseOnOutOfBoundsClick(false);
        return panel;
    }

    private static ButtonWidget<?> action(IDrawable icon, int x, int y, int size, String hint, Runnable run) {
        return new ButtonWidget<>().pos(x, y)
            .size(size)
            .background(GTGuiTextures.BUTTON_STANDARD)
            .overlay(icon)
            .tooltipBuilder(t -> t.addLine(IKey.lang(hint)))
            .onMousePressed(mouse -> {
                if (mouse == 0) run.run();
                return true;
            });
    }

    private void copy() {
        net.minecraft.client.gui.GuiScreen.setClipboardString(plan.exportCode());
        feedback = 6;
    }

    private boolean editable() {
        return !locked && !plan.steps.isEmpty();
    }

    private void select(int index) {
        if (index < 0 || index >= plan.steps.size()) return;
        selected = index;
        ingredients.clear();
        detailPage = 0;
        var step = plan.steps.get(index);
        count.setStringValue(Integer.toString(step.runs()));
        step.visit(
            (key, amount, chance) -> ingredients.add(
                new Row(
                    key,
                    Math.abs(amount) * step.runs(),
                    amount == 0 ? "◇" : amount < 0 ? "−" : "+",
                    amount == 0 ? GOLD : amount < 0 ? WHITE : GREEN,
                    chance)));
    }

    private ParentWidget<?> summary() {
        var page = page("line_summary");
        // #tr gtnr.line.input
        // # Net inputs / ◇ retained
        // # zh_CN 净输入 / ◇ 常驻
        page.child(label(() -> tr("gtnr.line.input"), 0, 1, 114, TEXT));
        // #tr gtnr.line.output
        // # Net outputs / ? chance
        // # zh_CN 净输出 / ? 概率
        page.child(label(() -> tr("gtnr.line.output"), 118, 1, 114, TEXT));
        page.child(well(0, 15, 114, 113))
            .child(well(118, 15, 114, 113));
        for (int i = 0; i < ROWS; i++) {
            int row = i;
            material(page, inputs, () -> summaryPage * ROWS + row, 3, 18 + i * 18, 108);
            material(page, outputs, () -> summaryPage * ROWS + row, 121, 18 + i * 18, 108);
        }
        pager(
            page,
            0,
            130,
            92,
            () -> summaryPage,
            () -> Math.max(inputs.size(), outputs.size()),
            ROWS,
            value -> summaryPage = value);
        page.child(label(() -> plan.energy + " EU  /  " + plan.workTicks + " t", 96, 133, 136, TEXT));
        page.child(label(this::rate, 0, 151, BODY_WIDTH, TEXT));
        page.child(label(this::message, 0, 169, BODY_WIDTH, TEXT));
        page.child(button(() -> tr("gtnr.line.steps"), 0, 188, 68, () -> pages.setPage(1)));
        // #tr gtnr.line.encode
        // # Encode pattern
        // # zh_CN 写入样板
        page.child(
            button(() -> tr("gtnr.line.encode"), 71, 188, 78, () -> session.send(ENCODE, 0)).name("line_encode")
                .setEnabledIf(w -> locked && !plan.outputs.isEmpty()));
        // #tr gtnr.line.lock
        // # Lock
        // # zh_CN 锁定配方
        // #tr gtnr.line.unlock
        // # Unlock
        // # zh_CN 解锁编辑
        page.child(
            button(() -> tr(locked ? "gtnr.line.unlock" : "gtnr.line.lock"), 152, 188, 80, () -> session.send(LOCK, 0))
                .name("line_lock")
                .setEnabledIf(w -> !invalid && (locked || hardware.accepts(plan))));
        // #tr gtnr.line.reset
        // # Clear invalid line
        // # zh_CN 清除失效方案
        page.child(
            button(() -> tr("gtnr.line.reset"), 152, 188, 80, () -> session.send(RESET, 0))
                .setEnabledIf(w -> invalid && !locked));
        return page;
    }

    @Override
    protected boolean showInventoryOnPage(int page) {
        return page == 3;
    }

    private ParentWidget<?> modules() {
        var page = page("line_modules");
        var rings = com.cleanroommc.modularui.drawable.UITexture.fullImage("gtneverreset", "gui/line/rings");
        page.background((ctx, x, y, w, h, theme) -> rings.draw(ctx, x, y + 1, 122, 122, theme));
        page.child(well(125, 1, 107, 122));
        page.child(socket(ProductionLineController.CORE, 52, 53, 0xffffdc82));
        for (int i = 0; i < LineHardware.EFFICIENCY; i++) {
            int radius = switch (i / 4) {
                case 0 -> 23;
                case 1 -> 39;
                default -> 50;
            };
            double angle = (i == 10 ? Math.PI : (i % 4 - 1) * Math.PI / 2) + (i / 4 == 1 ? Math.PI / 4 : 0);
            int x = 52 + (int) Math.round(radius * Math.cos(angle));
            int y = 53 + (int) Math.round(radius * Math.sin(angle));
            page.child(socket(i, x, y, switch (i / 4) {
                case 0 -> 0xff51ddea;
                case 1 -> 0xff6fa2fe;
                default -> 0xfff6ca6c;
            }));
        }
        page.child(label(() -> tr("gtnr.line.modules"), 130, 5, 98, AQUA));
        page.child(label(() -> moduleIcon(module).getDisplayName(), 130, 19, 98, GOLD));
        page.child(label(this::moduleStatus, 130, 32, 98, WHITE));
        for (int i = 0; i < 4; i++) {
            int row = i;
            page.child(label(() -> moduleDescription(row), 130, 46 + i * 11, 98, 0xffbbd7f0));
        }
        page.child(
            new Widget<>().pos(130, 92)
                .size(97, 1)
                .background((ctx, x, y, w, h, theme) -> GuiDraw.drawRect(x, y, w, h, 0xff465474)));
        page.child(socket(LineHardware.EFFICIENCY, 131, 98, 0xffffdd66));
        page.child(socket(LineHardware.CAPACITY, 181, 98, 0xffe98ffd));
        // #tr gtnr.line.efficiency
        // # EU
        // # zh_CN 能效
        page.child(label(() -> tr("gtnr.line.efficiency"), 152, 101, 26, GOLD));
        // #tr gtnr.line.capacity
        // # Cap
        // # zh_CN 扩容
        page.child(label(() -> tr("gtnr.line.capacity"), 202, 101, 26, 0xffefafff));
        return page;
    }

    private ItemSlot socket(int index, int x, int y, int accent) {
        var inventory = multiblock.sockets();
        var slot = new ModularSlot(inventory, index) {

            @Override
            public int getItemStackLimit(ItemStack stack) {
                return 1;
            }

            @Override
            public boolean canTakeStack(EntityPlayer player) {
                return multiblock.canChangeModules() && super.canTakeStack(player);
            }
        }.singletonSlotGroup()
            .canDragInto(false)
            .filter(stack -> inventory.isItemValid(index, stack) && multiblock.canChangeModules());
        return new ItemSlot().slot(slot)
            .name("line_socket_" + index)
            .pos(x, y)
            .size(18)
            .onUpdateListener(widget -> { if (widget.isHovering()) module = index; })
            .background((ctx, l, t, w, h, theme) -> {
                boolean center = index == ProductionLineController.CORE;
                boolean needed = center ? hardware.core() == 0 : hardware.level(index) < plan.required(index);
                boolean installed = inventory.getStackInSlot(index) != null;
                boolean enabled = center || hardware.level(index) > 0;
                int color = needed ? 0xffff695d : installed && enabled ? accent : 0xff697792;
                GuiDraw.drawRect(l - 1, t - 1, 20, 20, 0xff080f20);
                GuiDraw.drawRect(l, t, 18, 18, color);
                GuiDraw.drawRect(l + 1, t + 1, 16, 16, 0xff101929);
                if (!installed) {
                    new ItemDrawable(moduleIcon(index)).draw(ctx, l + 2, t + 2, 14, 14, theme);
                    GuiDraw.drawRect(l + 1, t + 1, 16, 16, 0xb00a1526);
                }
                if (installed && enabled) GuiDraw.drawRect(l + 6, t + 17, 6, 1, 0xff77ffaa);
            })
            .tooltipAutoUpdate(true)
            .tooltipBuilder(t -> {
                t.addLine(moduleIcon(index).getDisplayName());
                // #tr gtnr.line.socket
                // # Insert the matching block. Finish all batches before changing modules.
                // # zh_CN 放入对应方块。所有批次结束后才可更换模块。
                t.addLine(IKey.lang("gtnr.line.socket"));
                if (index < LineHardware.EFFICIENCY)
                    for (var pool : LineRecipe.GROUPS.get(index)) t.addLine(IKey.lang(pool.unlocalizedName));
            });
    }

    private ItemStack moduleIcon(int index) {
        ItemStack stack = multiblock.sockets()
            .getStackInSlot(index);
        if (stack != null) return stack;
        int meta = index == ProductionLineController.CORE ? 0
            : BlockLineModule.CORE_COUNT + index + (plan.required(index) == 2 ? BlockLineModule.MODULE_COUNT : 0);
        return new ItemStack(BlockLoader.lineModule, 1, meta);
    }

    private String moduleStatus() {
        // #tr gtnr.line.level
        // # Active %s / Need %s
        // # zh_CN 生效 %s / 需要 %s
        // #tr gtnr.line.core
        // # Required core: %s
        // # zh_CN 需要核心 %s
        if (module == ProductionLineController.CORE) return "§bI §7/ §9II §7/ §6III";
        int tier = LineHardware.minimumCore(module);
        if (hardware.core() < tier) return tr("gtnr.line.core", tier);
        return tr("gtnr.line.level", hardware.level(module), plan.required(module));
    }

    private String moduleDescription(int row) {
        if (module == ProductionLineController.CORE) {
            // #tr gtnr.line.core_stat
            // # %s steps · %s threads
            // # zh_CN %s 工序 · %s 线程
            // #tr gtnr.line.core_runs
            // # Total ×%s
            // # zh_CN 总倍率 ×%s
            // #tr gtnr.line.core_insert
            // # Insert a core in the center
            // # zh_CN 在中心放入核心
            return switch (row) {
                case 0 -> hardware.core() == 0 ? tr("gtnr.line.core_insert")
                    : tr("gtnr.line.core_stat", hardware.stepLimit(), hardware.threads());
                case 1 -> tr("gtnr.line.core_runs", hardware.runLimit());
                // #tr gtnr.line.base_oc
                // # IV · No overclock
                // # zh_CN IV · 不超频
                // #tr gtnr.line.standard_oc
                // # ZPM · Normal OC
                // # zh_CN ZPM · 普通超频
                // #tr gtnr.line.perfect_oc
                // # MAX · Perfect OC
                // # zh_CN MAX · 无损超频
                case 2 -> switch (hardware.core()) {
                        case 1 -> tr("gtnr.line.base_oc");
                        case 2 -> tr("gtnr.line.standard_oc");
                        case 3 -> tr("gtnr.line.perfect_oc");
                        default -> "";
                    };
                default -> "";
            };
        }
        if (module >= LineHardware.EFFICIENCY) {
            if (row > 1) return "";
            return (row == 0 ? "I  " : "II  ")
                + (module == LineHardware.EFFICIENCY ? (row == 0 ? "−10% EU" : "−20% EU") : (row == 0 ? "×4" : "×10"));
        }
        var pools = LineRecipe.GROUPS.get(module);
        return row < pools.size() ? StatCollector.translateToLocal(pools.get(row).unlocalizedName) : "";
    }

    private String limits() {
        // #tr gtnr.line.limits
        // # Steps %s/%s Total ×%s/%s Threads %s
        // # zh_CN 工序 %s/%s 总倍率 %s/%s 线程 %s
        return tr(
            "gtnr.line.limits",
            plan.steps.size(),
            hardware.stepLimit(),
            plan.runs,
            hardware.runLimit(),
            hardware.threads());
    }

    private String rate() {
        if (plan.steps.isEmpty()) return "";
        var result = hardware.rate(plan, voltage);
        // #tr gtnr.line.power
        // # Minimum %s EU/t · Available voltage %s
        // # zh_CN 至少 %s EU/t · 可用电压 %s
        if (result == null) return tr("gtnr.line.power", plan.peak, voltage);
        // #tr gtnr.line.time
        // # Per batch at full power: %s EU/t · %s ticks
        // # zh_CN 满功率单批 %s EU/t · %s tick
        return tr("gtnr.line.time", result.eut(), result.ticks());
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
            new ItemStack(
                BlockLoader.lineModule,
                1,
                3 + missing + (plan.required(missing) - 1) * BlockLineModule.MODULE_COUNT).getDisplayName());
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
            default -> status();
        };
    }

    private void refresh(NBTTagCompound state) {
        int oldSlot = slot;
        slot = state.getInteger("slot");
        revision = state.getInteger("revision");
        hardware = new LineHardware(state.getInteger("core"), state.getInteger("modules"));
        voltage = state.getLong("voltage");
        locked = state.getBoolean("locked");
        feedback = state.getInteger("feedback");
        LinePlan updated = state.getBoolean("invalid") ? null : LinePlan.load(state.getTagList("steps", 10));
        invalid = updated == null;
        int previousSize = plan.steps.size();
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
        plan.inputs.forEach((key, n) -> inputs.add(new Row(key, n, "", WHITE, 10000)));
        plan.reserves.forEach((key, n) -> inputs.add(new Row(key, n, "◇", GOLD, 10000)));
        plan.outputs.forEach((key, n) -> outputs.add(new Row(key, n, "", GREEN, 10000)));
        for (var chance : plan.chances)
            outputs.add(new Row(chance.material(), chance.amount() * chance.runs(), "?", GOLD, chance.probability()));
        summaryPage = 0;
        ingredients.clear();
        selected = oldSlot != slot ? 0 : Math.max(0, Math.min(selected, plan.steps.size() - 1));
        if (oldSlot == slot && plan.steps.size() > previousSize) selected = plan.steps.size() - 1;
        stepPage = selected / 8;
        detailPage = 0;
        select(selected);
    }

    private static String tr(String key, Object... args) {
        return StatCollector.translateToLocalFormatted(key, args);
    }

    private static ParentWidget<?> page(String name) {
        return new ParentWidget<>().size(BODY_WIDTH, HEIGHT)
            .name(name);
    }

    private static Widget<?> well(int x, int y, int width, int height) {
        return new Widget<>().pos(x, y)
            .size(width, height)
            .background((ctx, l, t, w, h, theme) -> {
                GuiDraw.drawRect(l, t, w, h, 0xff586077);
                GuiDraw.drawRect(l + 1, t + 1, w - 2, h - 2, 0xff05051b);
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

    private static Widget<?> label(Supplier<String> text, int x, int y, int width, int color) {
        return new Widget<>().pos(x, y)
            .size(width, 12)
            .overlay((ctx, l, t, w, h, theme) -> {
                String value = text.get();
                int max = (int) (w / 0.8f);
                if (ctx.getFontRenderer()
                    .getStringWidth(value) > max)
                    value = ctx.getFontRenderer()
                        .trimStringToWidth(value, max - 8) + "…";
                GuiDraw.drawText(value, l, t + 2, 0.8f, color, false);
            })
            .tooltipAutoUpdate(true)
            .tooltipBuilder(t -> t.addLine(text.get()));
    }

    private static ItemDisplayWidget icon(Supplier<ItemStack> item, int x, int y) {
        return new ItemDisplayWidget().item(new ObjectValue.Dynamic<>(ItemStack.class, item, v -> {}))
            .pos(x, y)
            .size(16)
            .displayAmount(false)
            .disableThemeBackground(true)
            .disableHoverThemeBackground(true);
    }

    private static void material(ParentWidget<?> page, List<Row> entries, java.util.function.IntSupplier index, int x,
        int y, int width) {
        Supplier<Row> entry = () -> index.getAsInt() < entries.size() ? entries.get(index.getAsInt()) : null;
        page.child(
            icon(() -> entry.get() == null ? null : entry.get().stack, x, y).tooltipAutoUpdate(true)
                .tooltipBuilder(t -> { if (entry.get() != null) t.addFromItem(entry.get().stack); }));
        page.child(
            new Widget<>().pos(x + 18, y)
                .size(width - 18, 16)
                .overlay((ctx, l, t, w, h, theme) -> {
                    Row row = entry.get();
                    if (row == null) return;
                    int max = (int) (w / 0.75f);
                    int space = ctx.getFontRenderer()
                        .getStringWidth(row.amount);
                    GuiDraw.drawText(
                        ctx.getFontRenderer()
                            .trimStringToWidth(row.name, Math.max(0, max - space - 4)),
                        l,
                        t + 4,
                        0.75f,
                        row.color,
                        false);
                    GuiDraw.drawText(
                        ctx.getFontRenderer()
                            .trimStringToWidth(row.amount, max),
                        l + Math.max(0, (max - space) * .75f),
                        t + 4,
                        .75f,
                        row.color,
                        false);
                })
                .tooltipAutoUpdate(true)
                .tooltipBuilder(t -> { if (entry.get() != null) t.addLine(entry.get().full); }));
    }

    private static void pager(ParentWidget<?> page, int x, int y, int width, java.util.function.IntSupplier current,
        java.util.function.IntSupplier size, int rows, java.util.function.IntConsumer set) {
        java.util.function.IntSupplier last = () -> Math.max(0, (size.getAsInt() - 1) / rows);
        page.child(button(() -> "<", x, y, 18, () -> set.accept(Math.max(0, current.getAsInt() - 1))));
        page.child(
            label(
                () -> (current.getAsInt() + 1) + " / " + (last.getAsInt() + 1),
                x + width / 2 - 14,
                y + 3,
                width - 40,
                TEXT));
        page.child(
            button(
                () -> ">",
                x + width - 18,
                y,
                18,
                () -> set.accept(Math.min(last.getAsInt(), current.getAsInt() + 1))));
    }

    private static final class Row {

        final ItemStack stack;
        final String name, amount, full;
        final int color;

        Row(LineMaterial key, long quantity, String prefix, int color, int chance) {
            stack = key.fluid() ? GTUtility.getFluidDisplayStack(key.fluidStack(), false, true) : key.itemStack();
            name = prefix + (key.fluid() ? key.fluidStack()
                .getLocalizedName() : stack.getDisplayName());
            this.color = color;
            amount = quantity == 0 ? "◇" : quantity + (key.fluid() ? " L" : "");
            full = name + " " + amount + (chance == 10000 ? "" : " (" + chance / 100.0 + "%)");
        }
    }

    public final class Session extends SyncHandler<Session> {

        private int lastRevision = -1;
        private LineHardware lastHardware;
        private long lastVoltage = -1;

        private Session() {
            allowC2S();
        }

        public boolean editing() {
            return isValid() && pages.isInitialised() && pages.getActivePageIndex() == 1 && !locked && !invalid;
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
            String code = net.minecraft.client.gui.GuiScreen.getClipboardString()
                .trim();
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
                || lastVoltage != multiblock.getMaxInputVoltage()) snapshot(0);
        }

        private void snapshot(int code) {
            NBTTagCompound tag = new NBTTagCompound();
            lastRevision = multiblock.revision();
            lastHardware = multiblock.hardware();
            lastVoltage = multiblock.getMaxInputVoltage();
            tag.setInteger("revision", lastRevision);
            tag.setInteger("slot", slot);
            tag.setInteger("core", lastHardware.core());
            tag.setInteger("modules", lastHardware.modules());
            tag.setLong("voltage", lastVoltage);
            tag.setBoolean("locked", multiblock.locked(slot));
            tag.setInteger("feedback", code);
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
            if (action < SELECT || action > PASTE) return;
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
