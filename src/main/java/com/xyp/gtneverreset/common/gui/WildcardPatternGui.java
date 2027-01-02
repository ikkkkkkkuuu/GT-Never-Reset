package com.xyp.gtneverreset.common.gui;

import static net.minecraft.client.gui.Gui.drawRect;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;
import java.util.function.Supplier;
import java.util.regex.Pattern;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.fluids.FluidStack;

import org.lwjgl.input.Keyboard;

import com.cleanroommc.modularui.api.IPanelHandler;
import com.cleanroommc.modularui.api.MCHelper;
import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.ItemDrawable;
import com.cleanroommc.modularui.factory.PlayerInventoryGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.screen.viewport.GuiContext;
import com.cleanroommc.modularui.theme.WidgetTheme;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.BoolValue;
import com.cleanroommc.modularui.value.LongValue;
import com.cleanroommc.modularui.value.StringValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.SyncHandler;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widget.scroll.VerticalScrollData;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.Dialog;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.cleanroommc.modularui.widgets.ProgressWidget;
import com.cleanroommc.modularui.widgets.ScrollingTextWidget;
import com.cleanroommc.modularui.widgets.SlotGroupWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.gtnewhorizon.gtnhlib.util.ServerThreadUtil;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.wildcard.WildcardPatternGenerator;
import com.xyp.gtneverreset.common.me.wildcard.model.IWildcardFilterComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.IWildcardIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardBatchScale;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardComponentCodec;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardExpansion;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardMaterials;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardModelState;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardRecipeTemplate;
import com.xyp.gtneverreset.common.me.wildcard.model.filter.PropertyFilterComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.filter.StringFilterComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.filter.SubTagFilterComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.FluidIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.PrefixIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.SimpleIOComponent;
import com.xyp.gtneverreset.compat.ae2fc.FluidDropCompat;
import com.xyp.gtneverreset.compat.nech.ReworkSearch;
import com.xyp.gtneverreset.compat.nei.WildcardRecipeImport;
import com.xyp.gtneverreset.config.ConfigRegistry;
import com.xyp.gtneverreset.config.ScreenThemeConfig;
import com.xyp.gtneverreset.config.WildcardPatternConfig;
import com.xyp.gtneverreset.config.WildcardPatternConfig.MaterialColor;
import com.xyp.gtneverreset.config.WildcardPatternConfig.PreviewInterval;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtnrlib.gui.theme.AE2Theme;
import com.xyp.gtnrlib.gui.theme.AE2Theme.Icon;
import com.xyp.gtnrlib.gui.theme.ScreenTheme;
import com.xyp.gtnrlib.gui.theme.ae2.AE2Look;
import com.xyp.gtnrlib.gui.theme.ae2.AE2Switches;
import com.xyp.gtnrlib.gui.widget.AE2Button;
import com.xyp.gtnrlib.gui.widget.AECheckbox;
import com.xyp.gtnrlib.gui.widget.Divider;
import com.xyp.gtnrlib.gui.widget.IconButton;
import com.xyp.gtnrlib.gui.widget.ItemStackSlot;
import com.xyp.gtnrlib.gui.widget.ScrollingDropdown;
import com.xyp.gtnrlib.gui.widget.ThemedButton;
import com.xyp.gtnrlib.mod.ModList;

import appeng.util.ReadableNumberConverter;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.FluidState;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.SubTag;
import gregtech.api.interfaces.IOreMaterial;
import gregtech.api.modularui2.GTGuiTextures;
import gregtech.api.util.GTUtility;

public class WildcardPatternGui {

    private static final int MAX_IO_COMPONENTS = 6;
    private static final int MAX_FILTER_COMPONENTS = 64;
    private static final int SAVE_CONFIG = 0;

    private static final int PANEL_W = 422;
    private static final int PANEL_H = 273;
    private static final int BATCH_HEIGHT = 25;
    private static final int PREVIEW_WIDTH = 166;
    private final int slotIndex;
    private final List<IWildcardIOComponent> inputs = new ArrayList<>();
    private final List<IWildcardIOComponent> outputs = new ArrayList<>();
    private final List<IWildcardFilterComponent> filters = new ArrayList<>();
    private final WildcardBatchScale batch = new WildcardBatchScale(inputs, outputs);
    private ItemStack backingStack;
    private String recipeMapName;
    private List<Object> sourceInputs;
    private List<Object> sourceOutputs;
    private ConfigSyncHandler configSync;
    private ModularPanel panel;
    private IPanelHandler displaySettings;
    private final Map<String, IPanelHandler> dialogs = new HashMap<>();
    private ModularPanel nextDialog;
    private Flow content, columns, batchBar, editor, inventoryGroup, flowArrow;
    private IWidget inventoryTitle, neiHelp;
    private ListWidget<IWidget, ?> inputCards, outputCards;
    private PreviewPage previewPage;
    private StringFilterComponent excluded;
    private boolean batchMode, dirty, narrow;
    private int screenWidth, screenHeight, rowHeight;

    public WildcardPatternGui(int slotIndex) {
        this.slotIndex = slotIndex;
    }

    public ModularPanel buildUI(PlayerInventoryGuiData data, PanelSyncManager syncManager, UISettings settings) {
        backingStack = data.getUsedItemStack();
        loadFromStack();
        configSync = new ConfigSyncHandler(data).allowC2S();
        syncManager.syncValue("wildcardConfig", configSync);
        syncManager.syncValue("wildcardImport", new RecipeImportSyncHandler(this));

        // This is the only synced widget group. UI preferences must never change slot registration or order.
        SlotGroupWidget inventory = SlotGroupWidget.playerInventory((index, slot) -> {
            if (index == slotIndex) slot.setEnabled(false);
            return slot;
        });
        if (!data.isClient()) return new ModularPanel("wildcard_pattern").child(inventory);
        settings.useTheme(ScreenThemeConfig.wildcardPattern.themeId);
        return buildEditor(inventory);
    }

    @SideOnly(Side.CLIENT)
    private ModularPanel buildEditor(SlotGroupWidget inventory) {
        panel = new EditorPanel("wildcard_pattern") {

            @Override
            public void onInit() {
                super.onInit();
                refreshLayout();
            }

            @Override
            public void onUpdate() {
                super.onUpdate();
                if (screenWidth != getParentArea().width || screenHeight != getParentArea().height) refreshLayout();
            }

            @Override
            public boolean onKeyPressed(char key, int code) {
                if (super.onKeyPressed(key, code)) return true;
                if (code == Keyboard.KEY_Z && Interactable.hasControlDown() && batch.undo()) {
                    draftChanged();
                    return true;
                }
                return false;
            }

            @Override
            public void postResize() {
                super.postResize();
                getScreen().getScreenWrapper()
                    .updateGuiArea(getArea());
            }
        }.size(PANEL_W, PANEL_H)
            .align(Alignment.Center);

        inputCards = list();
        outputCards = list();
        flowArrow = row(24).child(divider().expanded())
            .child(
                new Widget<>().size(18, 16)
                    .background(WildcardPatternGui::drawArrow))
            .child(divider().expanded());
        editor = Flow.column()
            .width(221)
            .heightRel(1f)
            .mainAxisAlignment(Alignment.MainAxis.SPACE_BETWEEN)
            .child(ioHeading(true))
            .child(inputCards)
            .child(flowArrow)
            .child(ioHeading(false))
            .child(outputCards)
            .child(filterSummary());
        previewPage = new PreviewPage();
        previewPage.refresh(expandedPatterns());
        // #tr gtnr.gui.wildcardpattern.inventory
        // # Inventory
        // # zh_CN 物品栏
        inventoryTitle = label(() -> tr("inventory")).widthRel(1f);
        inventoryGroup = Flow.column()
            .width(PREVIEW_WIDTH)
            .coverChildrenHeight()
            .childPadding(4)
            .collapseDisabledChild()
            .crossAxisAlignment(Alignment.CrossAxis.CENTER)
            .child(divider())
            .child(inventoryTitle)
            .child(inventory);
        Flow side = Flow.column()
            .width(PREVIEW_WIDTH)
            .heightRel(1f)
            .collapseDisabledChild()
            .child(previewPage)
            .child(inventoryGroup);
        columns = Flow.row()
            .widthRel(1f)
            .childPadding(8)
            .child(editor)
            .child(
                new Widget<>().width(1)
                    .heightRel(1f)
                    .background(solid(() -> colors().line())))
            .child(side);
        batchBar = batchControls();
        content = Flow.column()
            .pos(9, 7)
            .collapseDisabledChild()
            .childPadding(5)
            .child(header())
            .child(divider())
            .child(batchBar)
            .child(columns);
        panel.child(content);
        return panel;
    }

    @SideOnly(Side.CLIENT)
    private void refreshLayout() {
        screenWidth = panel.getParentArea().width;
        screenHeight = panel.getParentArea().height;
        int width = Math.min(PANEL_W, screenWidth - 6);
        int height = Math.min(PANEL_H + (batchMode ? BATCH_HEIGHT : 0), screenHeight - 6);
        int bodyHeight = height - 49 - (batchMode ? BATCH_HEIGHT : 0);
        narrow = width < 382;
        panel.size(width, height);
        content.size(width - 18, height - 17);
        editor.width(width - 18 - PREVIEW_WIDTH - 1 - (narrow ? 8 : 16));
        columns.height(bodyHeight)
            .childPadding(narrow ? 4 : 8)
            .reverseLayout(WildcardPatternConfig.swapColumns);
        batchBar.setEnabled(batchMode);
        neiHelp.setEnabled(!narrow);
        inventoryGroup.setEnabled(WildcardPatternConfig.showInventory);
        inventoryTitle.setEnabled(bodyHeight >= 211);
        previewPage.head.setEnabled(bodyHeight >= 190 || !inventoryGroup.isEnabled());
        previewPage.compact(bodyHeight < 176 && inventoryGroup.isEnabled());
        flowArrow.height(bodyHeight < 204 ? 16 : 24);
        rowHeight = Math.min(
            WildcardPatternConfig.compactRows ? 22 : 28,
            Math.max(19, (bodyHeight - (bodyHeight < 204 ? 82 : 96)) / 4));
        int listHeight = Math.max(26, Math.min(rowHeight * 2 + 4, (bodyHeight - 80) / 2));
        inputCards.height(listHeight);
        outputCards.height(listHeight);
        rebuildRows();
        AE2Theme.polish(panel, ScreenThemeConfig.wildcardPattern.themeId);
        panel.scheduleResize();
    }

    private Flow header() {
        // #tr gtnr.gui.wildcardpattern.nei_hint
        // # Open recipes for the held item or first output. Press + on an NEI recipe to import it, then save.
        // # zh_CN 查看鼠标所持物品或第一项输出的配方。在 NEI 配方页点击 + 导入，调整后保存。
        neiHelp = new AE2Button(() -> "NEI +", this::browseRecipes).size(46, 20)
            .addTooltipLine(IKey.lang("gtnr.gui.wildcardpattern.nei_hint"));
        // #tr gtnr.gui.wildcardpattern.reference_title
        // # Wildcard Pattern
        // # zh_CN 通配符样板配置
        // #tr gtnr.gui.wildcardpattern.batch
        // # Batch scale
        // # zh_CN 批量配比
        // #tr gtnr.gui.wildcardpattern.done
        // # Done
        // # zh_CN 完成配比
        // #tr gtnr.gui.wildcardpattern.save
        // # Save
        // # zh_CN 保存样板
        // #tr gtnr.gui.wildcardpattern.undo_exclusion
        // # Undo exclusion and save
        // # zh_CN 撤销排除并保存
        return row(20).collapseDisabledChild()
            .child(
                new ItemDrawable(iconStack()).asWidget()
                    .size(16))
            .child(
                label(() -> tr("reference_title") + (dirty ? " *" : "")).expanded()
                    .addTooltipLine(IKey.lang("gtnr.gui.wildcardpattern.nei_hint")))
            .child(
                new IconButton(() -> Icon.SHIFT_BACKWARD, this::undoExclusion).size(18, 20)
                    .setEnabledIf(w -> excluded != null)
                    .addTooltipLine(IKey.lang("gtnr.gui.wildcardpattern.undo_exclusion")))
            .child(neiHelp)
            .child(new AE2Button(() -> tr(batchMode ? "done" : "batch"), () -> {
                batchMode = !batchMode;
                refreshLayout();
            }).size(66, 20)
                .selected(() -> batchMode)
                .name("wildcard_batch"))
            .child(settingsButton().size(20, 20))
            .child(
                new AE2Button(() -> tr("save"), this::pushConfig).size(48, 20)
                    .selected(() -> true)
                    .name("wildcard_save"));
    }

    @SideOnly(Side.CLIENT)
    private void browseRecipes() {
        ItemStack target = MCHelper.getPlayer().inventory.getItemStack();
        if (target == null) target = previewPage.stack(false, 0);
        if (target != null && ModList.NotEnoughItems.isModLoaded()
            && WildcardRecipeImport.openRecipes(WildcardMaterials.toDisplayStack(target))) return;
        openDialog(() -> {
            ModularPanel help = dialog("wildcard_nei", 242, 94);
            return help.child(
                Flow.column()
                    .pos(8, 7)
                    .size(226, 78)
                    .childPadding(6)
                    .child(dialogTitle(help, "NEI +"))
                    .child(
                        IKey.lang("gtnr.gui.wildcardpattern.nei_hint")
                            .asWidget()
                            .size(226, 42)));
        });
    }

    private void undoExclusion() {
        if (excluded != null && filters.remove(excluded)) pushConfig();
        excluded = null;
    }

    private Flow batchControls() {
        // #tr gtnr.gui.wildcardpattern.all
        // # All
        // # zh_CN 全选
        // #tr gtnr.gui.wildcardpattern.none
        // # None
        // # zh_CN 全不选
        Flow bar = row(20)
            .child(
                label(() -> (narrow ? "" : tr("batch") + " ") + batch.linkedCount() + "/" + batch.eligibleCount())
                    .expanded())
            .child(
                new AE2Button(() -> tr(batch.linkedCount() < batch.eligibleCount() ? "all" : "none"), batch::toggleAll)
                    .name("wildcard_batch_all")
                    .size(38, 18)
                    .available(() -> batch.eligibleCount() > 0));
        for (int factor : new int[] { -4, -2, 2, 4, 16 }) {
            bar.child(
                new AE2Button(
                    () -> (factor < 0 ? "÷" : "×") + Math.abs(factor),
                    () -> { if (batch.scale(factor)) draftChanged(); }).size(26, 18)
                        .available(() -> batch.canScale(factor))
                        .name("wildcard_batch_" + (factor < 0 ? "d" : "x") + Math.abs(factor))
                        .tooltipAutoUpdate(true)
                        .tooltipBuilder(t -> t.addLine(scaleHint(factor))));
        }
        // #tr gtnr.gui.wildcardpattern.undo
        // # Undo
        // # zh_CN 撤销配比
        return bar.child(
            new AE2Button(() -> tr("undo"), () -> { if (batch.undo()) draftChanged(); }).size(48, 18)
                .available(batch::canUndo)
                .name("wildcard_batch_undo")
                .tooltipAutoUpdate(true)
                .tooltipBuilder(
                    t -> t.addLine("Ctrl + Z")
                        .addLine(scaleHint(0))));
    }

    private String scaleHint(int factor) {
        // #tr gtnr.gui.wildcardpattern.not_divisible
        // # All amounts must divide exactly.
        // # zh_CN 有数量无法整除，所有数量保持不变。
        // #tr gtnr.gui.wildcardpattern.overflow
        // # Amount would exceed 2147483647.
        // # zh_CN 数量将超过 2147483647。
        // #tr gtnr.gui.wildcardpattern.no_links
        // # Select at least one row.
        // # zh_CN 请至少选择一行。
        List<WildcardBatchScale.Change> changes = factor == 0 ? batch.undoPreview() : batch.preview(factor);
        if (changes.isEmpty()) return factor == 0 ? tr("undo") : tr("no_links");
        List<String> lines = new ArrayList<>();
        for (var change : changes) {
            if (!change.valid()) return rowName(change.row()) + "  " + tr(factor < 0 ? "not_divisible" : "overflow");
            lines.add(rowName(change.row()) + "  " + change.before() + " → " + change.after());
        }
        return String.join("\n", lines);
    }

    private static Flow row(int height) {
        return Flow.row()
            .widthRel(1f)
            .height(height)
            .childPadding(4)
            .crossAxisAlignment(Alignment.CrossAxis.CENTER);
    }

    private static String tr(String suffix) {
        return StatCollector.translateToLocal("gtnr.gui.wildcardpattern." + suffix);
    }

    private AE2Theme.Colors colors() {
        var skin = AE2Theme.variant(ScreenThemeConfig.wildcardPattern.themeId);
        return (skin == null ? AE2Theme.Variant.LIGHT : skin).colors;
    }

    private ScrollingTextWidget label(Supplier<String> text) {
        return new ScrollingTextWidget(IKey.dynamic(text)).alignment(Alignment.CenterLeft)
            .color(() -> colors().text())
            .height(12);
    }

    private static IDrawable solid(IntSupplier color) {
        return (context, x, y, w, h, theme) -> drawRect(x, y, x + w, y + h, 0xff000000 | color.getAsInt());
    }

    private Widget<?> divider() {
        return new Widget<>().widthRel(1f)
            .height(2)
            .background((context, x, y, w, h, theme) -> {
                drawRect(x, y, x + w, y + 1, colors().line() | 0xff000000);
                drawRect(x, y + 1, x + w, y + 2, 0x55ffffff);
            });
    }

    private void openDialog(Supplier<ModularPanel> factory) {
        nextDialog = factory.get()
            .themeOverride(ScreenThemeConfig.wildcardPattern.themeId);
        AE2Theme.polish(nextDialog, ScreenThemeConfig.wildcardPattern.themeId);
        IPanelHandler handler = dialogs.computeIfAbsent(
            nextDialog.getName(),
            name -> IPanelHandler.simple(panel, (parent, player) -> nextDialog, true));
        handler.deleteCachedPanel();
        handler.openPanel();
        nextDialog = null;
    }

    private static class EditorPanel extends ModularPanel {

        private EditorPanel(String name) {
            super(name);
        }

        @Override
        @SideOnly(Side.CLIENT)
        public boolean onMousePressed(int button) {
            // MUI2 normally fires the next action before the number field commits its value on blur.
            if (getContext().getFocusedWidget()
                .getElement() instanceof TextFieldWidget field && !field.isHovering()) getContext().removeFocus();
            return super.onMousePressed(button);
        }
    }

    private static ModularPanel dialog(String name, int w, int h) {
        return new EditorPanel(name) {

            @Override
            public boolean disablePanelsBelow() {
                return true;
            }

            @Override
            public boolean closeOnOutOfBoundsClick() {
                return true;
            }
        }.size(w, h)
            .align(Alignment.Center);
    }

    private Flow dialogTitle(ModularPanel modal, String text) {
        return row(20).child(label(() -> text).expanded())
            .child(
                new IconButton(() -> Icon.CLOSE, modal::closeIfOpen).size(18, 20)
                    .name(modal.getName() + "_close"));
    }

    private ListWidget<IWidget, ?> list() {
        return new ListWidget<>().widthRel(1f)
            .showScrollShadows(false)
            .scrollDirection(new VerticalScrollData(false, AE2Theme.SCROLLBAR_WIDTH))
            .background(
                (ctx, x, y, w, h, theme) -> AE2Look.of(panel)
                    .drawWell(x, y, w, h));
    }

    private List<WildcardExpansion.Expanded> expandedPatterns() {
        return WildcardExpansion.expand(inputs, outputs, filters, currentRecipeMap());
    }

    private String currentRecipeMap() {
        String map = recipeMapName;
        if (map != null && (!retainsIngredients(sourceInputs, inputs) || !retainsIngredients(sourceOutputs, outputs)))
            map = null;
        return map;
    }

    private void draftChanged() {
        dirty = true;
        previewPage.refresh(expandedPatterns());
    }

    private void rowsChanged() {
        rebuildRows();
        draftChanged();
    }

    public boolean importRecipe(List<ItemStack> recipeInputs, List<ItemStack> recipeOutputs) {
        return importRecipe(recipeInputs, recipeOutputs, null);
    }

    public boolean importRecipe(List<ItemStack> recipeInputs, List<ItemStack> recipeOutputs, String recipeMapName) {
        WildcardRecipeTemplate template;
        try {
            template = WildcardRecipeTemplate.create(recipeInputs, recipeOutputs);
        } catch (IllegalArgumentException ignored) {
            return false;
        }
        batch.reset();
        inputs.clear();
        inputs.addAll(template.getInputs());
        outputs.clear();
        outputs.addAll(template.getOutputs());
        rememberRecipeMap(recipeMapName);
        previewPage.search = "";
        rowsChanged();
        return true;
    }

    private ItemStack iconStack() {
        return backingStack != null ? backingStack.copy() : GTNRItemList.WildcardPattern.get(1);
    }

    private void excludePreviewMaterial(String materialName) {
        if (materialName == null || filters.size() >= MAX_FILTER_COMPONENTS) return;
        for (IWildcardFilterComponent filter : filters) {
            if (filter instanceof StringFilterComponent) {
                StringFilterComponent name = (StringFilterComponent) filter;
                if (name.isExact() && !name.isWhitelist() && materialName.equalsIgnoreCase(name.getPattern())) return;
            }
        }
        excluded = StringFilterComponent.exactBlacklist(materialName);
        filters.add(excluded);
        pushConfig();

    }

    private static String safeName(ItemStack stack) {
        try {
            return stack.getDisplayName();
        } catch (RuntimeException ignored) {
            return String.valueOf(stack.getItem());
        }
    }

    private static void drawArrow(GuiContext context, int x, int y, int w, int h, WidgetTheme theme) {
        int mid = x + w / 2;
        drawRect(mid - 2, y, mid + 1, y + 10, 0xff666978);
        drawRect(mid - 1, y, mid + 2, y + 10, 0xffffffff);
        for (int i = 0; i < 6; i++) {
            drawRect(mid - 7 + i, y + 10 + i, mid + 6 - i, y + 11 + i, 0xff666978);
            drawRect(mid - 6 + i, y + 10 + i, mid + 6 - i, y + 11 + i, 0xffffffff);
        }
    }

    private int portColor(boolean input) {
        return input ? colors().info() : colors().good();
    }

    private static String port(boolean input) {
        // #tr gtnr.gui.wildcardpattern.inputs
        // # Inputs
        // # zh_CN 输入
        // #tr gtnr.gui.wildcardpattern.outputs
        // # Outputs
        // # zh_CN 输出
        return tr(input ? "inputs" : "outputs");
    }

    private Flow ioHeading(boolean input) {
        List<IWildcardIOComponent> items = input ? inputs : outputs;
        // #tr gtnr.gui.wildcardpattern.add
        // # Add
        // # zh_CN 添加
        return row(18).child(
            new Widget<>().size(3, 12)
                .background(solid(() -> portColor(input))))
            .child(
                label(() -> port(input) + "  " + items.size() + "/" + MAX_IO_COMPONENTS).color(() -> portColor(input))
                    .widthRelOffset(1f, -53))
            .child(
                new AE2Button(() -> "+ " + tr("add"), () -> openRow(input, items.size())).size(42, 18)
                    .name(input ? "wildcard_add_in" : "wildcard_add_out")
                    .available(() -> items.size() < MAX_IO_COMPONENTS));
    }

    private void rebuildRows() {
        fillRows(inputCards, true);
        fillRows(outputCards, false);
    }

    private void fillRows(ListWidget<IWidget, ?> cards, boolean input) {
        cards.removeAll();
        List<IWildcardIOComponent> items = input ? inputs : outputs;
        cards.background((context, x, y, w, h, theme) -> {
            AE2Look.of(panel)
                .drawWell(x, y, w, h);
            int color = portColor(input);
            drawRect(x + 1, y + 3, x + w - 1, y + h - 1, 0x12000000 | color & 0xffffff);
            drawRect(x + 1, y + 3, x + 3, y + h - 1, 0xff000000 | color);
        });
        if (items.isEmpty()) {
            // #tr gtnr.gui.wildcardpattern.empty
            // # Drop an item or click to add
            // # zh_CN 拖入物品或点击添加
            cards.child(
                row(rowHeight).child(
                    new Widget<>().width(2)
                        .height(1))
                    .child(rowSlot(input, 0, null))
                    .child(
                        flat(() -> tr("empty"), () -> openRow(input, 0)).widthRelOffset(1f, -28)
                            .height(18)));
        }
        for (int i = 0; i < items.size(); i++) cards.child(ioRow(input, i, items.get(i)));
        cards.scheduleResize();
    }

    private Flow ioRow(boolean input, int index, IWildcardIOComponent item) {
        String id = (input ? "in_" : "out_") + index;
        int gap = narrow ? 1 : 4;
        int quantityWidth = narrow ? 41 : 65;
        Flow line = row(rowHeight).childPadding(gap)
            .child(new Widget<>().size(3, 1));
        if (index > 0) line.background((ctx, x, y, w, h, theme) -> drawRect(x + 3, y, x + w - 1, y + 1, 0x38000000));
        if (batchMode) {
            // #tr gtnr.gui.wildcardpattern.link
            // # Include this amount in batch scaling
            // # zh_CN 让这一行参与批量配比
            ButtonWidget<?> link = new ButtonWidget<>().size(22, 15)
                .name("wildcard_link_" + id)
                .background(IDrawable.EMPTY)
                .hoverBackground(IDrawable.EMPTY)
                .addTooltipLine(IKey.lang("gtnr.gui.wildcardpattern.link"))
                .onMousePressed(button -> {
                    batch.setLinked(item, !batch.isLinked(item));
                    return true;
                });
            line.child(
                link.overlay(
                    AE2Switches.toggleSwitch(link, () -> batch.isLinked(item), () -> "", () -> !item.isEmpty())));
        }
        boolean liquid = isFluid(item);
        // #tr gtnr.gui.wildcardpattern.row_hint
        // # Click to edit. Right-click to remove.
        // # zh_CN 左键编辑，右键移除。
        String display = rowName(item);
        String shortName = item instanceof SimpleIOComponent fixed && !fixed.isEmpty()
            ? safeName(WildcardMaterials.toDisplayStack(fixed.getStack()))
            : display;
        // Reserve the two margins, the item slot and the number field even when the list gets a scrollbar.
        int reserved = 3 + 18 + quantityWidth + 2 + 4 * gap;
        if (!narrow) reserved += 8 + gap;
        if (batchMode) reserved += 22 + gap;
        if (liquid) reserved += 7 + gap;
        ThemedButton<?> open = flat(() -> narrow ? shortName : display, () -> openRow(input, index))
            .name("wildcard_edit_" + id)
            .widthRelOffset(1f, -reserved)
            .height(18)
            .addTooltipLine(IKey.str(display))
            .addTooltipLine(IKey.lang("gtnr.gui.wildcardpattern.row_hint"))
            .onMousePressed(mouse -> {
                if (mouse == 1) removeRow(input, index);
                else if (mouse == 0) openRow(input, index);
                return mouse == 0 || mouse == 1;
            });
        line.child(rowSlot(input, index, item))
            .child(open);
        if (!narrow) line.child(
            label(() -> "×").width(8)
                .color(
                    () -> AE2Look.of(panel)
                        .listDetail()));
        TextFieldWidget count = amountField(() -> WildcardBatchScale.amount(item), n -> {
            if (n != WildcardBatchScale.amount(item)) {
                batch.amountEdited(item);
                WildcardBatchScale.setAmount(item, n);
                draftChanged();
            }
        }).name("wildcard_count_" + id)
            .size(quantityWidth, 16);
        count.background(IDrawable.EMPTY)
            .setTextColor(
                AE2Look.of(AE2Theme.variant(ScreenThemeConfig.wildcardPattern.themeId))
                    .listText());
        line.child(count);
        if (liquid) line.child(
            label(() -> "L").width(7)
                .color(
                    () -> AE2Look.of(panel)
                        .listText()));
        return line.child(new Widget<>().size(2, 1));
    }

    private static boolean isFluid(IWildcardIOComponent item) {
        return item instanceof FluidIOComponent || item instanceof SimpleIOComponent fixed && fixed.isFluid();
    }

    private static TextFieldWidget amountField(LongSupplier getter, LongConsumer setter) {
        return new TextFieldWidget() {

            @Override
            public boolean onMouseScroll(UpOrDown direction, int amount) {
                if (isFocused()) return super.onMouseScroll(direction, amount);
                long n = getter.getAsLong() + direction.modifier * (Interactable.hasShiftDown() ? 10L : 1L);
                setter.accept(Math.clamp(n, 1L, Integer.MAX_VALUE));
                return true;
            }
        }.value(new LongValue.Dynamic(getter, setter))
            .numbersLong(1, Integer.MAX_VALUE)
            .usingScrollStep()
            .setTextAlignment(Alignment.Center);
    }

    private static String rowName(IWildcardIOComponent item) {
        if (item instanceof PrefixIOComponent prefix) {
            if (prefix.getPrefix() == null) return "?";
            String label = prefix.getPrefix()
                .getLocalizedNameForItem(Materials.Iron)
                .replace(Materials.Iron.getLocalizedName(), "")
                .trim();
            return label.isEmpty() || label.equalsIgnoreCase(prefix.getRawText()) ? prefix.getRawText()
                : label + "  " + prefix.getRawText();
        }
        if (item instanceof FluidIOComponent fluid) return fluidStateLabel(fluid.getState()) + "  " + tr("fluid");
        ItemStack stack = item.getDisplayStack();
        // #tr gtnr.gui.wildcardpattern.fixed
        // # Fixed
        // # zh_CN 固定
        return stack == null ? tr("fixed") : safeName(WildcardMaterials.toDisplayStack(stack)) + "  " + tr("fixed");
    }

    private DropWidget rowSlot(boolean input, int index, IWildcardIOComponent component) {
        // Legacy drafts may contain empty rows. Expansion omits them from the two preview grids.
        List<IWildcardIOComponent> side = input ? inputs : outputs;
        int slot = (int) side.subList(0, index)
            .stream()
            .filter(row -> !row.isEmpty())
            .count();
        return new DropWidget(() -> {
            if (component == null || component.isEmpty()) return null;
            ItemStack expanded = previewPage.stack(input, slot);
            return expanded != null ? expanded : component.getDisplayStack();
        }, stack -> {
            if (stack == null) return;
            var parsed = WildcardMaterials.parseItem(stack);
            IWildcardIOComponent next;
            if (!(component instanceof SimpleIOComponent) && parsed.prefix != null && parsed.prefix.isMaterialBased()) {
                next = new PrefixIOComponent(parsed.prefix, 1);
            } else {
                SimpleIOComponent fixed = SimpleIOComponent.empty();
                fixed.setStack(normalizeFixedStack(stack));
                next = fixed;
            }
            if (component != null) WildcardBatchScale.setAmount(next, WildcardBatchScale.amount(component));
            replaceRow(input, index, next);
        }, mouse -> {
            if (mouse == 1 && component != null) removeRow(input, index);
            else if (mouse == 0) openRow(input, index);
        });
    }

    private ThemedButton<?> flat(Supplier<String> label, Runnable action) {
        ThemedButton<?> b = new ThemedButton<>().background(IDrawable.EMPTY)
            .hoverBackground((ctx, x, y, w, h, theme) -> drawRect(x, y, x + w, y + h, 0x24ffffff))
            .action(action);
        return b.overlay(
            (context, x, y, w, h, theme) -> drawLabel(
                context,
                theme,
                label.get(),
                x + 1,
                y,
                w - 2,
                h,
                AE2Look.of(panel)
                    .listText()));
    }

    @SideOnly(Side.CLIENT)
    private static void drawLabel(GuiContext context, WidgetTheme theme, String text, int x, int y, int w, int h,
        int color) {
        if (w < 6) return;
        var font = Minecraft.getMinecraft().fontRenderer;
        int width = font.getStringWidth(text);
        if (width <= w) {
            font.drawString(text, x, y + (h - 8) / 2, color);
            return;
        }
        int detail = text.indexOf("  ");
        if (detail > 0) text = text.substring(0, detail);
        float scale = Math.min(1f, Math.max(0.82f, (w - 1f) / Math.max(1, font.getStringWidth(text))));
        int available = (int) ((w - 1) / scale);
        if (font.getStringWidth(text) > available) {
            text = font.trimStringToWidth(text, Math.max(0, available - font.getStringWidth("…"))) + "…";
        }
        IKey.str(text)
            .scale(scale)
            .color(color)
            .shadow(false)
            .alignment(Alignment.CenterLeft)
            .draw(context, x, y, w, h, theme);
    }

    private void openRow(boolean input, int index) {
        ItemStack held = MCHelper.getPlayer().inventory.getItemStack();
        List<IWildcardIOComponent> entries = input ? inputs : outputs;
        if (held != null) {
            rowSlot(input, index, index < entries.size() ? entries.get(index) : null).handleDragAndDrop(held, 0);
            return;
        }
        openDialog(() -> new RowEditor(input, index).build());
    }

    private void replaceRow(boolean input, int index, IWildcardIOComponent next) {
        List<IWildcardIOComponent> entries = input ? inputs : outputs;
        if (index == entries.size()) {
            if (index >= MAX_IO_COMPONENTS) return;
            entries.add(next);
        } else {
            IWildcardIOComponent previous = entries.get(index);
            if (ingredientKeys(List.of(previous)).equals(ingredientKeys(List.of(next)))) {
                if (WildcardBatchScale.amount(previous) == WildcardBatchScale.amount(next)) return;
                batch.amountEdited(previous);
                WildcardBatchScale.setAmount(previous, WildcardBatchScale.amount(next));
            } else {
                batch.forget(entries.set(index, next));
            }
        }
        rowsChanged();
    }

    private void removeRow(boolean input, int index) {
        List<IWildcardIOComponent> entries = input ? inputs : outputs;
        if (index >= entries.size()) return;
        batch.forget(entries.remove(index));
        rowsChanged();
    }

    /**
     * 归一化固定组件放入的物品：若是 GT 流体显示物品，转成 AE2FC 的 ItemFluidDrop（合成 CPU 能识别的流体请求）；
     * 否则原样返回。这让"+固定"既能放固定物品也能放固定流体（如熔融橡胶）。
     */
    private static ItemStack normalizeFixedStack(ItemStack stack) {
        if (stack == null) return null;
        FluidStack fluid = GTUtility.getFluidFromDisplayStack(stack);
        if (fluid != null && fluid.getFluid() != null) {
            if (fluid.amount <= 0) fluid.amount = 1000;
            // [液滴分类] 必须留液滴：把固定流体转成 ItemFluidDrop 存入样板，合成 CPU 才能识别为流体请求
            return FluidDropCompat.newStack(fluid);
        }
        return stack;
    }

    private static String fluidStateLabel(FluidState state) {
        if (state == null) {
            return "?";
        }
        return switch (state) {
            // #tr gtnr.gui.wildcardpattern.fluid_state.molten
            // # Molten
            // # zh_CN 熔融
            case MOLTEN -> StatCollector.translateToLocal("gtnr.gui.wildcardpattern.fluid_state.molten");
            // #tr gtnr.gui.wildcardpattern.fluid_state.liquid
            // # Liquid
            // # zh_CN 液态
            case LIQUID -> StatCollector.translateToLocal("gtnr.gui.wildcardpattern.fluid_state.liquid");
            // #tr gtnr.gui.wildcardpattern.fluid_state.gas
            // # Gas
            // # zh_CN 气态
            case GAS -> StatCollector.translateToLocal("gtnr.gui.wildcardpattern.fluid_state.gas");
            // #tr gtnr.gui.wildcardpattern.fluid_state.plasma
            // # Plasma
            // # zh_CN 等离子体
            case PLASMA -> StatCollector.translateToLocal("gtnr.gui.wildcardpattern.fluid_state.plasma");
            default -> state.name();
        };
    }

    private final class RowEditor {

        private final boolean input;
        private final int index;
        private final boolean adding;
        private final ModularPanel modal;
        private final Flow form = Flow.column()
            .size(220, 144)
            .childPadding(6);
        private IWildcardIOComponent value;

        private RowEditor(boolean input, int index) {
            this.input = input;
            this.index = index;
            List<IWildcardIOComponent> entries = input ? inputs : outputs;
            adding = index == entries.size();
            value = adding ? defaultPrefix()
                : WildcardComponentCodec.readIO(WildcardComponentCodec.writeIO(List.of(entries.get(index))))
                    .getFirst();
            modal = dialog("wildcard_edit_dialog", 236, 232);
        }

        private PrefixIOComponent defaultPrefix() {
            return new PrefixIOComponent(input ? OrePrefixes.ingot : OrePrefixes.plate, 1);
        }

        private ModularPanel build() {
            // #tr gtnr.gui.wildcardpattern.edit
            // # Edit
            // # zh_CN 编辑
            // #tr gtnr.gui.wildcardpattern.prefix
            // # Prefix
            // # zh_CN 标签
            // #tr gtnr.gui.wildcardpattern.fluid
            // # Fluid
            // # zh_CN 流体
            // #tr gtnr.gui.wildcardpattern.remove
            // # Remove
            // # zh_CN 移除
            // #tr gtnr.gui.wildcardpattern.cancel
            // # Cancel
            // # zh_CN 取消
            // #tr gtnr.gui.wildcardpattern.ok
            // # Apply
            // # zh_CN 确定
            Flow footer = row(18);
            if (!adding) footer.child(new AE2Button(() -> tr("remove"), () -> {
                modal.closeIfOpen();
                removeRow(input, index);
            }).size(48, 18));
            footer.child(
                new Widget<>().expanded()
                    .height(1))
                .child(
                    new AE2Button(() -> tr("cancel"), modal::closeIfOpen).size(44, 18)
                        .name("wildcard_edit_cancel"))
                .child(new AE2Button(() -> tr("ok"), () -> {
                    modal.closeIfOpen();
                    replaceRow(input, index, value);
                }).size(44, 18)
                    .name("wildcard_edit_apply")
                    .selected(() -> true)
                    .available(() -> !value.isEmpty()));
            refill();
            return modal.child(
                Flow.column()
                    .pos(8, 6)
                    .size(220, 220)
                    .childPadding(6)
                    .child(dialogTitle(modal, tr(adding ? "add" : "edit") + " " + port(input) + " #" + (index + 1)))
                    .child(
                        row(18).child(tab("prefix", this::defaultPrefix))
                            .child(tab("fixed", SimpleIOComponent::empty))
                            .child(tab("fluid", FluidIOComponent::empty)))
                    .child(form)
                    .child(footer));
        }

        private AE2Button tab(String key, Supplier<IWildcardIOComponent> factory) {
            Class<?> type = factory.get()
                .getClass();
            return new AE2Button(() -> tr(key), () -> {
                IWildcardIOComponent next = factory.get();
                if (next.getClass() == value.getClass()) return;
                if (!isFluid(next) && !isFluid(value))
                    WildcardBatchScale.setAmount(next, WildcardBatchScale.amount(value));
                value = next;
                refill();
            }).expanded()
                .height(18)
                .selected(() -> type == value.getClass());
        }

        private void refill() {
            form.removeAll();
            Flow top = row(18).child(new DropWidget(value::getDisplayStack, this::accept));
            ListWidget<IWidget, ?> options = list().height(120);
            if (value instanceof PrefixIOComponent prefix) {
                top.child(
                    new TextFieldWidget().expanded()
                        .height(16)
                        .value(new StringValue.Dynamic(prefix::getRawText, prefix::setRawText))
                        .setPattern(Pattern.compile("[a-zA-Z0-9]*"))
                        .autoUpdateOnChange(true)
                        .setMaxLength(64));
                for (OrePrefixes ore : new OrePrefixes[] { OrePrefixes.ingot, OrePrefixes.plate, OrePrefixes.stick,
                    OrePrefixes.gearGt, OrePrefixes.ring, OrePrefixes.dust, OrePrefixes.wireFine, OrePrefixes.foil,
                    OrePrefixes.screw, OrePrefixes.bolt, OrePrefixes.plateDouble, OrePrefixes.nugget,
                    OrePrefixes.gem }) {
                    PrefixIOComponent example = new PrefixIOComponent(ore, 1);
                    option(
                        options,
                        example,
                        rowName(example),
                        () -> prefix.getPrefix() == ore,
                        () -> prefix.setPrefix(ore));
                }
            } else if (value instanceof FluidIOComponent fluid) {
                top.child(label(() -> fluidStateLabel(fluid.getState())).expanded());
                for (FluidState state : new FluidState[] { FluidState.MOLTEN, FluidState.LIQUID, FluidState.GAS,
                    FluidState.PLASMA }) {
                    option(
                        options,
                        new FluidIOComponent(state, 144),
                        fluidStateLabel(state),
                        () -> fluid.getState() == state,
                        () -> fluid.setState(state));
                }
            } else if (value instanceof SimpleIOComponent fixed) {
                // #tr gtnr.gui.wildcardpattern.drop
                // # Drop an item from NEI or choose one from your inventory.
                // # zh_CN 从 NEI 拖入物品，或从物品栏选择。
                top.child(
                    label(() -> fixed.isEmpty() ? tr("drop") : safeName(fixed.getDisplayStack())).expanded()
                        .addTooltipLine(IKey.lang("gtnr.gui.wildcardpattern.drop")));
                ItemStack[] inventory = MCHelper.getPlayer().inventory.mainInventory;
                for (int i = 0; i < inventory.length; i++) {
                    if (i == slotIndex || inventory[i] == null) continue;
                    ItemStack stack = inventory[i].copy();
                    stack.stackSize = 1;
                    option(
                        options,
                        new SimpleIOComponent(stack, 1),
                        safeName(stack),
                        () -> GTUtility.areStacksEqual(stack, fixed.getStack()),
                        () -> accept(stack));
                }
                if (options.getChildren()
                    .isEmpty())
                    options.child(
                        IKey.lang("gtnr.gui.wildcardpattern.drop")
                            .asWidget()
                            .size(192, 38));
            }
            top.child(
                IKey.str("×")
                    .asWidget()
                    .size(7, 12))
                .child(
                    new AE2Button(() -> "-", () -> changeAmount(-1)).size(16, 16)
                        .available(() -> WildcardBatchScale.amount(value) > 1))
                .child(
                    amountField(() -> WildcardBatchScale.amount(value), n -> WildcardBatchScale.setAmount(value, n))
                        .size(61, 16)
                        .name("wildcard_edit_count"))
                .child(
                    new AE2Button(() -> "+", () -> changeAmount(1)).size(16, 16)
                        .name("wildcard_edit_inc")
                        .available(() -> WildcardBatchScale.amount(value) < Integer.MAX_VALUE));
            if (isFluid(value)) top.child(label(() -> "L").width(7));
            form.child(top)
                .child(options);
            if (form.isValid()) {
                AE2Theme.polish(form, ScreenThemeConfig.wildcardPattern.themeId);
                form.scheduleResize();
            }
        }

        private void accept(ItemStack stack) {
            if (value instanceof PrefixIOComponent prefix) {
                OrePrefixes ore = WildcardMaterials.parseItem(stack).prefix;
                if (ore != null) prefix.setPrefix(ore);
            } else if (value instanceof SimpleIOComponent fixed && stack != null) {
                boolean preserve = !fixed.isEmpty() || fixed.getAmount() != 1;
                long previous = fixed.getAmount();
                fixed.setStack(normalizeFixedStack(stack));
                if (preserve) fixed.setAmount(previous);
            }
        }

        private void changeAmount(int delta) {
            WildcardBatchScale.setAmount(value, WildcardBatchScale.amount(value) + delta);
        }

        private void option(ListWidget<IWidget, ?> list, IWildcardIOComponent example, String name,
            BooleanSupplier selected, Runnable action) {
            list.child(
                row(23)
                    .child(
                        new ItemStackSlot(
                            () -> WildcardMaterials.toDisplayStack(example.getDisplayStack()),
                            IDrawable.EMPTY).onDrop(stack -> action.run()))
                    .child(
                        new AE2Button(() -> name, action).expanded()
                            .height(21)
                            .selected(selected)));
        }
    }

    private Flow filterSummary() {
        Runnable open = () -> openDialog(() -> new FilterEditor().build());
        // #tr gtnr.gui.wildcardpattern.filters
        // # Filters
        // # zh_CN 材料筛选
        // #tr gtnr.gui.wildcardpattern.filters.edit
        // # Edit
        // # zh_CN 编辑
        return row(20).child(label(() -> tr("filters")).width(44))
            .child(
                flat(this::filterDescription, open).widthRelOffset(1f, -90)
                    .height(18)
                    .tooltipAutoUpdate(true)
                    .tooltipBuilder(t -> {
                        if (filters.isEmpty()) t.addLine(tr("filters.any"));
                        for (int i = 0; i < Math.min(7, filters.size()); i++) t.addLine(
                            filters.get(i)
                                .describe());
                    }))
            .child(
                new AE2Button(() -> tr("filters.edit"), open).size(38, 18)
                    .name("wildcard_filters"));
    }

    private String filterDescription() {
        // #tr gtnr.gui.wildcardpattern.filters.any
        // # All materials
        // # zh_CN 不限材料
        if (filters.isEmpty()) return tr("filters.any");
        String description = filters.get(0)
            .describe();
        if (filters.size() > 1) description += "   " + filters.get(1)
            .describe();
        if (filters.size() > 2) description += "   +" + (filters.size() - 2);
        return description;
    }

    private final class FilterEditor {

        private static final int INNER = 248;
        private final List<IWildcardFilterComponent> rules = WildcardComponentCodec
            .readFilters(WildcardComponentCodec.writeFilters(filters));
        private final int lineHeight = WildcardPatternConfig.compactRows ? 22 : 24;
        private final ListWidget<IWidget, ?> cards = list().height(lineHeight * 4 + 4)
            .padding(2);
        private int matches;
        private boolean scrollToEnd;

        private ModularPanel build() {
            int height = lineHeight * 4 + 100;
            ModularPanel modal = dialog("wildcard_filters_dialog", INNER + 16, height + 16);
            cards.onUpdateListener(list -> {
                if (!scrollToEnd || list.getScrollData()
                    .getScrollSize() < rules.size() * lineHeight) return;
                list.getScrollData()
                    .scrollTo(
                        list.getScrollArea(),
                        list.getScrollData()
                            .getScrollSize());
                scrollToEnd = false;
            });
            rebuild();
            // #tr gtnr.gui.wildcardpattern.filters.hint
            // # All rules must pass. Use * and ? to match internal material names.
            // # zh_CN 材料须满足全部规则。名称使用内部名，支持 * 和 ?。
            // #tr gtnr.gui.wildcardpattern.filters.matches
            // # Patterns
            // # zh_CN 可用样板
            // #tr gtnr.gui.wildcardpattern.filters.apply
            // # Done
            // # zh_CN 完成
            return modal.child(
                Flow.column()
                    .pos(8, 8)
                    .size(INNER, height)
                    .childPadding(4)
                    .child(dialogTitle(modal, tr("filters")))
                    .child(toolbar())
                    .child(cards)
                    .child(
                        IKey.lang("gtnr.gui.wildcardpattern.filters.hint")
                            .asWidget()
                            .textAlign(Alignment.CenterLeft)
                            .size(INNER, 24))
                    .child(
                        row(18).child(
                            label(() -> tr("filters.matches") + "  " + matches).color(() -> colors().good())
                                .expanded())
                            .child(new AE2Button(() -> tr("filters.apply"), () -> {
                                applyRules();
                                modal.closeIfOpen();
                            }).selected(() -> true)
                                .size(50, 18)
                                .name("wildcard_filters_save"))));
        }

        private void applyRules() {
            if (WildcardComponentCodec.writeFilters(filters)
                .equals(WildcardComponentCodec.writeFilters(rules))) return;
            filters.clear();
            filters.addAll(rules);
            excluded = null;
            draftChanged();
        }

        private Flow toolbar() {
            // #tr gtnr.gui.wildcardpattern.filters.count
            // # Rules
            // # zh_CN 筛选
            // #tr gtnr.gui.wildcardpattern.filter_name
            // # Name
            // # zh_CN 名称
            // #tr gtnr.gui.wildcardpattern.filter_property
            // # Property
            // # zh_CN 属性
            // #tr gtnr.gui.wildcardpattern.filter_subtag
            // # Flag
            // # zh_CN 标记
            return row(18)
                .child(label(() -> tr("filters.count") + "  " + rules.size() + "/" + MAX_FILTER_COMPONENTS).expanded())
                .child(add("name", StringFilterComponent::empty).width(48))
                .child(add("property", PropertyFilterComponent::empty).width(64))
                .child(add("subtag", SubTagFilterComponent::empty).width(46));
        }

        private AE2Button add(String kind, Supplier<IWildcardFilterComponent> create) {
            return new AE2Button(() -> "+ " + tr("filter_" + kind), () -> {
                rules.add(create.get());
                scrollToEnd = true;
                rebuild();
            }).height(18)
                .available(() -> rules.size() < MAX_FILTER_COMPONENTS)
                .name("wildcard_filter_add_" + kind);
        }

        private void recount() {
            matches = WildcardExpansion.countExpanded(inputs, outputs, rules, currentRecipeMap());
        }

        private void rebuild() {
            cards.removeAll();
            if (rules.isEmpty()) {
                cards.child(
                    label(() -> tr("filters.any")).alignment(Alignment.Center)
                        .widthRel(1f)
                        .height(lineHeight * 4));
            }
            for (int i = 0; i < rules.size(); i++) cards.child(ruleRow(i));
            cards.scheduleResize();
            recount();
        }

        private Flow ruleRow(int index) {
            IWildcardFilterComponent rule = rules.get(index);
            Flow line = row(lineHeight).childPadding(3);
            if (rule instanceof PropertyFilterComponent property) {
                line.child(label(() -> tr("filter_property")).width(44))
                    .child(propertyEditor(property, index, this::recount));
            } else if (rule instanceof SubTagFilterComponent flag) {
                line.child(label(() -> tr("filter_subtag")).width(44))
                    .child(subTagEditor(flag, index, this::recount));
            } else if (rule instanceof StringFilterComponent name) {
                TextFieldWidget field = nameField(name, index);
                line.child(label(() -> tr("filter_name")).width(44))
                    .child(
                        new IconButton(
                            () -> Icon.SEARCH,
                            () -> field.getContext()
                                .focus(field)).size(18))
                    .child(field);
            } else {
                line.child(label(rule::describe).expanded());
            }
            // #tr gtnr.gui.wildcardpattern.whitelist
            // # Allow
            // # zh_CN 白名单
            // #tr gtnr.gui.wildcardpattern.blacklist
            // # Block
            // # zh_CN 黑名单
            // #tr gtnr.gui.wildcardpattern.filters.toggle
            // # Switch between allow and block
            // # zh_CN 切换黑白名单
            // #tr gtnr.gui.wildcardpattern.filters.remove
            // # Remove rule
            // # zh_CN 移除筛选规则
            return line.child(new AE2Button(() -> tr(rule.isWhitelist() ? "whitelist" : "blacklist"), () -> {
                rule.setWhitelist(!rule.isWhitelist());
                recount();
            }).selected(rule::isWhitelist)
                .size(40, 18)
                .name("wildcard_filter_allow_" + index)
                .addTooltipLine(IKey.lang("gtnr.gui.wildcardpattern.filters.toggle")))
                .child(new IconButton(() -> Icon.CLOSE, () -> {
                    rules.remove(index);
                    rebuild();
                }).size(18)
                    .name("wildcard_filter_delete_" + index)
                    .addTooltipLine(IKey.lang("gtnr.gui.wildcardpattern.filters.remove")));
        }

        private TextFieldWidget nameField(StringFilterComponent name, int index) {
            // #tr gtnr.gui.wildcardpattern.filters.exact
            // # Exact internal name
            // # zh_CN 精确匹配材料内部名
            return new TextFieldWidget().name("wildcard_filter_name_" + index)
                .expanded()
                .height(16)
                .hintText("*Steel*")
                .setMaxLength(64)
                .value(new StringValue.Dynamic(name::getPattern, value -> {
                    if (name.getPattern()
                        .equals(value.trim())) return;
                    name.setPattern(value);
                    recount();
                }))
                .autoUpdateOnChange(true)
                .tooltipAutoUpdate(true)
                .tooltipBuilder(t -> t.addLine(tr(name.isExact() ? "filters.exact" : "filters.hint")));
        }
    }

    private IWidget filterSelector(DropWidget drop, ScrollingDropdown selector) {
        // #tr gtnr.gui.wildcardpattern.filters.example
        // # Drop a sample item to limit choices. Click with an empty cursor to clear it.
        // # zh_CN 拖入示例物品来筛选可选项，空手点击清除示例。
        return Flow.row()
            .expanded()
            .height(20)
            .childPadding(3)
            .crossAxisAlignment(Alignment.CrossAxis.CENTER)
            .child(drop.addTooltipLine(IKey.lang("gtnr.gui.wildcardpattern.filters.example")))
            .child(
                selector.setMaxCount(4)
                    .expanded()
                    .height(16));
    }

    /** Source selector: changing the example replaces candidates and selects the first available property. */
    private IWidget propertyEditor(PropertyFilterComponent component, int index, Runnable changed) {
        ScrollingDropdown selector = new ScrollingDropdown(
            "wildcard_property_" + index,
            propertyNames(component.getExampleName()))
                .setValue(
                    component.getProperty() == null ? ""
                        : component.getProperty()
                            .displayName())
                .setOnChanged(name -> {
                    component.setProperty(WildcardMaterials.findProperty(name));
                    changed.run();
                });
        DropWidget drop = new DropWidget(
            () -> component.getExampleName() == null ? null
                : WildcardMaterials.makePrefixStack(OrePrefixes.dust, component.getExampleName(), 1),
            stack -> {
                WildcardMaterials.PrefixMaterial parsed = WildcardMaterials.parseItem(stack);
                if (stack != null
                    && (parsed.prefix == null || !parsed.prefix.isMaterialBased() || parsed.materialName == null))
                    return;
                String material = parsed.materialName;
                component.setExampleName(material);
                List<String> names = propertyNames(material);
                selector.setCandidates(names);
                selector.setValue(names.get(0));
                component.setProperty(WildcardMaterials.findProperty(names.get(0)));
                changed.run();
            });
        return filterSelector(drop, selector);
    }

    private static List<String> propertyNames(String material) {
        if (material == null || material.isEmpty()) return new ArrayList<>(
            WildcardMaterials.propertyChoices()
                .keySet());
        List<String> names = new ArrayList<>();
        if (material != null && !material.isEmpty()) {
            for (WildcardMaterials.Property property : WildcardMaterials.propertiesOf(material))
                names.add(property.displayName());
        }
        if (names.isEmpty()) {
            // #tr gtnr.gui.wildcardpattern.no_property
            // # no property
            // # zh_CN 无属性
            names.add(StatCollector.translateToLocal("gtnr.gui.wildcardpattern.no_property"));
        }
        String gtPlusPlus = WildcardMaterials.Property.GTPlusPlus.displayName();
        if (!names.contains(gtPlusPlus)) names.add(gtPlusPlus);
        return names;
    }

    private IWidget subTagEditor(SubTagFilterComponent component, int index, Runnable changed) {
        ScrollingDropdown selector = new ScrollingDropdown(
            "wildcard_subtag_" + index,
            subTagNames(component.getExampleName()))
                .setValue(component.getSubTag() == null ? "" : component.getSubTag().mName)
                .setOnChanged(name -> {
                    component.setSubTag(WildcardMaterials.findSubTag(name));
                    changed.run();
                });
        DropWidget drop = new DropWidget(
            () -> component.getExampleName() == null ? null
                : WildcardMaterials.makePrefixStack(OrePrefixes.dust, component.getExampleName(), 1),
            stack -> {
                WildcardMaterials.PrefixMaterial parsed = WildcardMaterials.parseItem(stack);
                if (stack != null
                    && (parsed.prefix == null || !parsed.prefix.isMaterialBased() || parsed.materialName == null))
                    return;
                String material = parsed.materialName;
                component.setExampleName(material);
                List<String> names = subTagNames(material);
                selector.setCandidates(names);
                selector.setValue(names.get(0));
                component.setSubTag(WildcardMaterials.findSubTag(names.get(0)));
                changed.run();
            });
        return filterSelector(drop, selector);
    }

    private static List<String> subTagNames(String material) {
        List<String> names = new ArrayList<>();
        List<SubTag> tags = material == null || material.isEmpty() ? WildcardMaterials.subTagChoices()
            : WildcardMaterials.subTagsOf(material);
        for (SubTag tag : tags) names.add(tag.mName);
        if (names.isEmpty()) {
            // #tr gtnr.gui.wildcardpattern.no_flag
            // # no flag
            // # zh_CN 无标记
            names.add(StatCollector.translateToLocal("gtnr.gui.wildcardpattern.no_flag"));
        }
        return names;
    }

    /** 把当前工作副本推送到服务端（C2S），并同步写回本地物品副本（tooltip/预览即时反映）。 */
    private void pushConfig() {
        if (configSync == null || !configSync.isValid()
            || !configSync.getSyncManager()
                .isClient())
            return;
        recipeMapName = currentRecipeMap();
        configSync.syncToServer(SAVE_CONFIG, buffer -> buffer.writeNBTTagCompoundToBuffer(serializeConfig()));
        List<WildcardExpansion.Expanded> expanded = WildcardExpansion.expand(inputs, outputs, filters, recipeMapName);
        saveToLocalStack(expanded.size());
        if (previewPage != null) previewPage.refresh(expanded);
        dirty = false;
    }

    private void saveToLocalStack(int expandedCount) {
        if (backingStack == null) return;
        WildcardModelState.ensureInitialized(backingStack);
        WildcardModelState.setInputs(backingStack, inputs);
        WildcardModelState.setOutputs(backingStack, outputs);
        WildcardModelState.setFilters(backingStack, filters);
        WildcardModelState.setExpandedCount(backingStack, expandedCount);
        PatternRecipeMap.write(backingStack, recipeMapName);
        rememberRecipeMap(recipeMapName);
    }

    /** Quantity edits, shared inputs and omitted byproducts retain the imported map. A different recipe does not. */
    private void rememberRecipeMap(String name) {
        recipeMapName = name;
        if (name == null) return;
        sourceInputs = ingredientKeys(inputs);
        sourceOutputs = ingredientKeys(outputs);
    }

    private static List<Object> ingredientKeys(List<IWildcardIOComponent> components) {
        List<Object> keys = new ArrayList<>();
        for (IWildcardIOComponent component : components) {
            if (component.isEmpty()) continue;
            if (component instanceof PrefixIOComponent prefix) keys.add(prefix.getPrefix());
            else if (component instanceof FluidIOComponent fluid) keys.add(fluid.getState());
            else if (component instanceof SimpleIOComponent fixed)
                keys.add(GTUtility.ItemId.createNoCopy(fixed.getStack()));
        }
        return keys;
    }

    private static boolean retainsIngredients(List<Object> source, List<IWildcardIOComponent> components) {
        List<Object> current = ingredientKeys(components);
        if (current.isEmpty()) return false;
        List<Object> remaining = new ArrayList<>(source);
        for (Object key : current) if (!remaining.remove(key)) return false;
        return true;
    }

    private NBTTagCompound serializeConfig() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setTag(WildcardModelState.KEY_INPUT, WildcardComponentCodec.writeIO(inputs));
        tag.setTag(WildcardModelState.KEY_OUTPUT, WildcardComponentCodec.writeIO(outputs));
        tag.setTag(WildcardModelState.KEY_FILTER, WildcardComponentCodec.writeFilters(filters));
        if (recipeMapName != null) tag.setString(PatternRecipeMap.KEY, recipeMapName);
        return tag;
    }

    private void applyConfigOnServer(PlayerInventoryGuiData data, NBTTagCompound parsed) {
        if (data.getPlayer().worldObj.isRemote) return;
        ItemStack stack = data.getUsedItemStack();
        // Vanilla copies the held stack after opening the GUI. Only accept an equivalent stack in the original slot.
        if (!WildcardPatternGenerator.isWildcardPattern(stack) || !stack.hasTagCompound()
            || !ItemStack.areItemStacksEqual(backingStack, stack)) return;
        // Older preview exclusions could exceed the editor limit. Keep those lists editable without growing them.
        int oldFilters = stack.getTagCompound()
            .getTagList(WildcardModelState.KEY_FILTER, Constants.NBT.TAG_COMPOUND)
            .tagCount();
        if (!(parsed.getTag(WildcardModelState.KEY_INPUT) instanceof NBTTagList inputTags)
            || !(parsed.getTag(WildcardModelState.KEY_OUTPUT) instanceof NBTTagList outputTags)
            || !(parsed.getTag(WildcardModelState.KEY_FILTER) instanceof NBTTagList filterTags)
            || inputTags.tagCount() > MAX_IO_COMPONENTS
            || outputTags.tagCount() > MAX_IO_COMPONENTS
            || filterTags.tagCount() > Math.max(MAX_FILTER_COMPONENTS, oldFilters)) return;
        List<IWildcardIOComponent> in = WildcardComponentCodec.readIO(inputTags);
        List<IWildcardIOComponent> out = WildcardComponentCodec.readIO(outputTags);
        List<IWildcardFilterComponent> fil = WildcardComponentCodec.readFilters(filterTags);
        if (in.size() != inputTags.tagCount() || out.size() != outputTags.tagCount()
            || fil.size() != filterTags.tagCount()) return;
        WildcardPatternGenerator.markAsWildcard(stack);
        WildcardModelState.setInputs(stack, in);
        WildcardModelState.setOutputs(stack, out);
        WildcardModelState.setFilters(stack, fil);
        String recipeMap = parsed.hasKey(PatternRecipeMap.KEY, 8) ? parsed.getString(PatternRecipeMap.KEY) : null;
        if (recipeMap != null && recipeMap.length() > 256) recipeMap = "";
        WildcardModelState.setExpandedCount(stack, WildcardExpansion.countExpanded(in, out, fil, recipeMap));
        PatternRecipeMap.write(stack, recipeMap);
        backingStack = stack;
        data.getPlayer().inventory.markDirty();
    }

    /** Send only committed edits. Binary NBT preserves nested item tags that do not round-trip as text. */
    private final class ConfigSyncHandler extends SyncHandler<ConfigSyncHandler> {

        private final PlayerInventoryGuiData data;

        private ConfigSyncHandler(PlayerInventoryGuiData data) {
            this.data = data;
        }

        @Override
        public void readOnClient(int id, PacketBuffer buffer) {}

        @Override
        public void readOnServer(int id, PacketBuffer buffer) throws IOException {
            if (id != SAVE_CONFIG) return;
            NBTTagCompound config = buffer.readNBTTagCompoundFromBuffer();
            if (config == null || buffer.isReadable()) return;
            ServerThreadUtil.addScheduledTask(() -> applyConfigOnServer(data, config));
        }
    }

    private void loadFromStack() {
        inputs.clear();
        outputs.clear();
        filters.clear();
        if (backingStack == null) return;
        WildcardPatternGenerator.markAsWildcard(backingStack);
        inputs.addAll(WildcardModelState.getInputs(backingStack));
        outputs.addAll(WildcardModelState.getOutputs(backingStack));
        filters.addAll(WildcardModelState.getFilters(backingStack));
        rememberRecipeMap(PatternRecipeMap.name(backingStack));
    }

    public static final class RecipeImportSyncHandler extends SyncHandler<RecipeImportSyncHandler> {

        private final WildcardPatternGui gui;

        private RecipeImportSyncHandler(WildcardPatternGui gui) {
            this.gui = gui;
        }

        public boolean importRecipe(List<ItemStack> inputs, List<ItemStack> outputs) {
            return isValid() && getSyncManager().isClient() && gui.importRecipe(inputs, outputs);
        }

        public boolean importRecipe(List<ItemStack> inputs, List<ItemStack> outputs, String recipeMapName) {
            return isValid() && getSyncManager().isClient() && gui.importRecipe(inputs, outputs, recipeMapName);
        }

        @Override
        public void readOnClient(int id, PacketBuffer buf) {}

        @Override
        public void readOnServer(int id, PacketBuffer buf) {}
    }

    public static final class DropWidget extends ItemStackSlot {

        private DropWidget(Supplier<ItemStack> getter, Consumer<ItemStack> onDrop) {
            this(getter, onDrop, null);
        }

        private final IntConsumer click;

        private DropWidget(Supplier<ItemStack> getter, Consumer<ItemStack> onDrop, IntConsumer click) {
            super(() -> WildcardMaterials.toDisplayStack(getter == null ? null : getter.get()));
            this.click = click;
            onDrop(onDrop);
        }

        @Override
        public Interactable.Result onMousePressed(int mouseButton) {
            EntityPlayer player = MCHelper.getPlayer();
            if (click == null || player != null && player.inventory.getItemStack() != null)
                return super.onMousePressed(mouseButton);
            click.accept(mouseButton);
            return Interactable.Result.SUCCESS;
        }
    }

    @SideOnly(Side.CLIENT)
    private final class PreviewPage extends ParentWidget<PreviewPage> {

        private final ReworkSearch pinyin = new ReworkSearch();
        private final Flow head;
        private final Flow grids;
        private final Flow inLabel, outLabel;
        private List<WildcardExpansion.Expanded> allPatterns = List.of(), patterns = List.of();
        private String search = "";
        private int index, ticks;
        private boolean playing;

        private PreviewPage() {
            widthRel(1f).expanded();
            // #tr gtnr.gui.wildcardpattern.preview
            // # Preview
            // # zh_CN 样板预览
            head = row(14).child(label(() -> tr("preview")).expanded())
                .child(
                    label(() -> (patterns.isEmpty() ? 0 : index + 1) + " / " + patterns.size())
                        .alignment(Alignment.CenterRight)
                        .width(69));
            // #tr gtnr.gui.wildcardpattern.choose
            // # Choose a material
            // # zh_CN 选择预览材料
            ThemedButton<?> material = new ThemedButton<>().name("wildcard_materials")
                .height(18)
                .expanded()
                .background(IDrawable.EMPTY)
                .hoverBackground(IDrawable.EMPTY)
                .action(() -> {
                    playing = false;
                    openDialog(this::materialsDialog);
                })
                .addTooltipLine(IKey.lang("gtnr.gui.wildcardpattern.choose"))
                .onMouseScrolled((direction, amount) -> {
                    step(-direction.modifier);
                    return true;
                });
            material.overlay((context, x, y, w, h, theme) -> {
                var font = Minecraft.getMinecraft().fontRenderer;
                String title = patterns.isEmpty() ? emptyText() : materialName(patterns.get(index), true);
                int color = WildcardPatternConfig.materialColor.color(AE2Look.of(panel));
                font.drawString(font.trimStringToWidth(title, Math.max(w - 8, 0)), x, y + (h - 8) / 2, color);
                if (!patterns.isEmpty()) font.drawString("▾", x + w - 7, y + (h - 8) / 2, color);
            });
            Flow nav = row(18).childPadding(2)
                .child(new ItemStackSlot(() -> WildcardMaterials.toDisplayStack(stack(true, 0)), IDrawable.EMPTY))
                .child(material)
                .child(
                    new AE2Button(() -> "<", () -> step(-1)).size(18)
                        .available(() -> patterns.size() > 1))
                .child(new IconButton(() -> playing ? Icon.PAUSE : Icon.PLAY, () -> {
                    playing = !playing;
                    ticks = 0;
                }).size(18)
                    .available(() -> patterns.size() > 1)
                    .name("wildcard_play"))
                .child(
                    new AE2Button(() -> ">", () -> step(1)).size(18)
                        .available(() -> patterns.size() > 1));
            inLabel = gridLabel(true);
            outLabel = gridLabel(false);
            grids = row(50).mainAxisAlignment(Alignment.MainAxis.SPACE_AROUND)
                .child(grid(true, inLabel))
                .child(
                    new ProgressWidget()
                        .progress(() -> playing ? (double) ticks / WildcardPatternConfig.previewInterval.ticks : 0.55)
                        .texture(GTGuiTextures.PROGRESSBAR_ARROW_STANDARD, 20)
                        .size(20, 18)
                        .marginTop(10))
                .child(grid(false, outLabel));
            // #tr gtnr.gui.wildcardpattern.exclude
            // # Exclude
            // # zh_CN 排除
            // #tr gtnr.gui.wildcardpattern.exclude_current
            // # Add this material to the blacklist and save
            // # zh_CN 将当前材料加入黑名单并保存
            Flow lookup = row(18).child(searchBox("wildcard_search", this::filterPatterns))
                .child(
                    new AE2Button(() -> tr("exclude"), () -> excludePreviewMaterial(currentMaterialName()))
                        .name("wildcard_exclude")
                        .size(46, 18)
                        .addTooltipLine(IKey.lang("gtnr.gui.wildcardpattern.exclude_current"))
                        .available(() -> filters.size() < MAX_FILTER_COMPONENTS && currentMaterialName() != null));
            child(
                Flow.column()
                    .sizeRel(1f)
                    .collapseDisabledChild()
                    .mainAxisAlignment(Alignment.MainAxis.SPACE_BETWEEN)
                    .child(head)
                    .child(nav)
                    .child(grids)
                    .child(lookup)
                    .child(new Widget<>().size(1, 1)));
        }

        private void compact(boolean small) {
            grids.height(small ? 36 : 50);
            inLabel.setEnabled(!small);
            outLabel.setEnabled(!small);
        }

        private Flow gridLabel(boolean input) {
            return row(12).mainAxisAlignment(Alignment.MainAxis.CENTER)
                .width(54)
                .childPadding(3)
                .child(
                    new Widget<>().size(2, 8)
                        .background(solid(() -> portColor(input))))
                .child(
                    label(() -> port(input)).scale(0.9f)
                        .width(40)
                        .color(() -> portColor(input)));
        }

        private Flow grid(boolean input, Flow title) {
            Flow cells = Flow.column()
                .width(54)
                .coverChildrenHeight()
                .collapseDisabledChild()
                .child(title);
            for (int i = 0; i < 6; i += 3) cells.child(
                row(18).childPadding(0)
                    .child(previewSlot(input, i))
                    .child(previewSlot(input, i + 1))
                    .child(previewSlot(input, i + 2)));
            return cells;
        }

        private TextFieldWidget searchBox(String name, Runnable refresh) {
            // #tr gtnr.gui.wildcardpattern.preview_search
            // # Search materials
            // # zh_CN 搜索材料
            return new TextFieldWidget().expanded()
                .height(17)
                .paddingLeft(18)
                // Overlay x starts at the text inset. Keep the magnifier inside the reserved left padding.
                .overlay(
                    (context, x, y, w, h, theme) -> Icon.SEARCH.textureForLook(AE2Look.of(panel))
                        .draw(context, 2, y + 2, 14, 14, theme))
                .name(name)
                .setMaxLength(64)
                .autoUpdateOnChange(true)
                .hintText(tr("preview_search"))
                .value(new StringValue.Dynamic(() -> search, text -> {
                    if (search.equals(text)) return;
                    search = text == null ? "" : text;
                    playing = false;
                    refresh.run();
                }));
        }

        private String emptyText() {
            // #tr gtnr.gui.wildcardpattern.no_match
            // # No matches
            // # zh_CN 无匹配材料
            // #tr gtnr.gui.wildcardpattern.no_recipe
            // # Add both sides
            // # zh_CN 请添加输入和输出
            return tr(inputs.isEmpty() || outputs.isEmpty() ? "no_recipe" : "no_match");
        }

        private String materialName(WildcardExpansion.Expanded pattern, boolean internal) {
            if (!pattern.materialBased) return tr("fixed");
            String id = pattern.materialName;
            IOreMaterial material = WildcardMaterials.findOreMaterial(id);
            if (material == null) return id;
            String local = material.getLocalizedName();
            return internal && WildcardPatternConfig.showInternalName && !id.equalsIgnoreCase(local) ? local + "  " + id
                : local;
        }

        private ModularPanel materialsDialog() {
            ModularPanel modal = dialog("wildcard_materials_dialog", 262, 200);
            ListWidget<IWidget, ?> choices = list().height(135);
            Runnable fill = () -> {
                choices.removeAll();
                if (patterns.isEmpty()) choices.child(
                    label(this::emptyText).widthRel(1f)
                        .height(22));
                Flow line = null;
                for (int i = 0; i < patterns.size(); i++) {
                    if (i % 3 == 0) {
                        line = row(26).childPadding(2);
                        choices.child(line);
                    }
                    line.child(materialChoice(modal, i));
                }
                choices.scheduleResize();
            };
            fill.run();
            return modal.child(
                Flow.column()
                    .pos(8, 6)
                    .size(246, 186)
                    .childPadding(6)
                    .child(
                        row(20).child(label(() -> tr("choose") + "  " + patterns.size()).expanded())
                            .child(
                                new IconButton(() -> Icon.CLOSE, modal::closeIfOpen).size(18, 20)
                                    .name("wildcard_materials_cancel")))
                    .child(row(18).child(searchBox("wildcard_materials_search", () -> {
                        filterPatterns();
                        fill.run();
                    })))
                    .child(choices));
        }

        private IWidget materialChoice(ModularPanel modal, int position) {
            var entry = patterns.get(position);
            String label = materialName(entry, false);
            ItemStack stack = entry.inputs.isEmpty() ? null : entry.inputs.getFirst();
            ItemDrawable image = stack == null ? null : new ItemDrawable(WildcardMaterials.toDisplayStack(stack));
            ThemedButton<?> button = new ThemedButton<>().name("wildcard_material_" + entry.materialName)
                .size(76, 25)
                .background(IDrawable.EMPTY)
                .hoverBackground(IDrawable.EMPTY)
                .addTooltipLine(IKey.str(materialName(entry, true)))
                .action(() -> {
                    index = position;
                    ticks = 0;
                    modal.closeIfOpen();
                });
            return button.overlay((context, x, y, w, h, theme) -> {
                AE2Look look = AE2Look.of(panel);
                boolean selected = position == index || button.isHovering();
                if (selected) look.drawSelectedRow(x, y, w, h);
                if (image != null) image.draw(context, x + 3, y + 4, 16, 16, theme);
                drawLabel(
                    context,
                    theme,
                    label,
                    x + 22,
                    y,
                    w - 23,
                    h,
                    selected ? look.selectedText() : look.listText());
            });
        }

        private void refresh(List<WildcardExpansion.Expanded> snapshot) {
            String previous = currentMaterialName();
            allPatterns = snapshot;
            filterPatterns();
            if (previous != null) {
                for (int i = 0; i < patterns.size(); i++) if (previous.equals(patterns.get(i).materialName)) {
                    index = i;
                    break;
                }
            }
            if (patterns.size() < 2) playing = false;
        }

        private void step(int delta) {
            playing = false;
            ticks = 0;
            if (!patterns.isEmpty()) index = Math.floorMod(index + delta, patterns.size());
        }

        @Override
        public void onUpdate() {
            super.onUpdate();
            if (playing && patterns.size() > 1 && ++ticks >= WildcardPatternConfig.previewInterval.ticks) {
                ticks = 0;
                index = (index + 1) % patterns.size();
            }
        }

        private void filterPatterns() {
            String query = search.trim()
                .toLowerCase(Locale.ROOT);
            if (query.isEmpty()) patterns = allPatterns;
            else patterns = allPatterns.stream()
                .filter(pattern -> matchesSearch(pattern, query))
                .toList();
            ticks = 0;
            index = 0;
        }

        private boolean matchesSearch(WildcardExpansion.Expanded pattern, String query) {
            if (pattern.materialBased) {
                return pattern.materialName.toLowerCase(Locale.ROOT)
                    .contains(query) || matchesName(materialName(pattern, false), query);
            }
            for (ItemStack item : pattern.inputs) if (matchesName(safeName(item), query)) return true;
            for (ItemStack item : pattern.outputs) if (matchesName(safeName(item), query)) return true;
            return false;
        }

        private boolean matchesName(String name, String query) {
            return name.toLowerCase(Locale.ROOT)
                .contains(query) || pinyin.contains(name, query);
        }

        private ItemStackSlot previewSlot(boolean input, int slot) {
            return new ItemStackSlot(() -> WildcardMaterials.toDisplayStack(stack(input, slot)))
                .name("wildcard_preview_" + (input ? "in_" : "out_") + slot)
                .itemTooltip()
                .overlay((context, x, y, width, height, theme) -> {
                    ItemStack item = stack(input, slot);
                    // GT's fluid display already renders its volume.
                    if (item == null || item.stackSize <= 1 || FluidDropCompat.isFluidDrop(item)) return;
                    String amount = item.stackSize < 10_000 ? Integer.toString(item.stackSize)
                        : ReadableNumberConverter.INSTANCE.toWideReadableForm(item.stackSize);
                    IKey.str(amount)
                        .scale(amount.length() <= 3 ? 0.75f : 0.5f)
                        .alignment(Alignment.BottomRight)
                        .color(0xFFFFFFFF)
                        .shadow(true)
                        .draw(context, x + 1, y + 1, width - 2, height - 2, theme);
                });
        }

        private ItemStack stack(boolean input, int slot) {
            if (patterns.isEmpty()) return null;
            WildcardExpansion.Expanded pattern = patterns.get(index);
            List<ItemStack> stacks = input ? pattern.inputs : pattern.outputs;
            return slot < stacks.size() ? stacks.get(slot) : null;
        }

        private String currentMaterialName() {
            return patterns.isEmpty() || !patterns.get(index).materialBased ? null : patterns.get(index).materialName;
        }

    }

    private IconButton settingsButton() {
        return new IconButton(() -> AE2Theme.Icon.GEAR, () -> {
            if (displaySettings == null) displaySettings = DisplaySettings.handler(panel, this::refreshLayout);
            displaySettings.openPanel();
        }).name("wildcard_settings")
            .size(18, 20)
            .addTooltipLine(IKey.lang(DisplaySettings.TITLE));
    }

    @SideOnly(Side.CLIENT)
    private static final class DisplaySettings extends Dialog<Void> {

        private static final int INNER = 224;
        private static final String CONFIG = "gtneverreset.gui.config.general.wildcard_pattern.";
        // #tr gtnr.gui.wildcardpattern.settings
        // # Display settings
        // # zh_CN 界面设置
        private static final String TITLE = "gtnr.gui.wildcardpattern.settings";

        private final Runnable onApplied;
        private final BoolValue internalNames = new BoolValue(false);
        private final BoolValue inventory = new BoolValue(false);
        private final BoolValue compact = new BoolValue(false);
        private final BoolValue swap = new BoolValue(false);
        private ScreenTheme skin;
        private MaterialColor color;
        private PreviewInterval interval;

        private DisplaySettings(Runnable onApplied) {
            super("wildcard_display_settings");
            this.onApplied = onApplied;
            size(INNER + 16, 200);
            setCloseOnOutOfBoundsClick(true);
            child(
                Flow.column()
                    .pos(8, 8)
                    .size(INNER, 184)
                    .childPadding(4)
                    .child(
                        Flow.row()
                            .size(INNER, 20)
                            .crossAxisAlignment(Alignment.CrossAxis.CENTER)
                            .child(
                                IKey.lang(TITLE)
                                    .asWidget()
                                    .textAlign(Alignment.CenterLeft)
                                    .expanded()
                                    .height(12))
                            .child(
                                new IconButton(() -> AE2Theme.Icon.CLOSE, this::closeIfOpen)
                                    .name("wildcard_setting_cancel")
                                    .addTooltipLine(IKey.lang("gui.cancel"))
                                    .size(18, 20)))
                    .child(themes())
                    .child(colors())
                    .child(intervals())
                    .child(new Divider().size(INNER, Divider.HEIGHT))
                    .child(toggle("internal", "showInternalName", internalNames))
                    .child(toggle("inventory", "showInventory", inventory))
                    .child(toggle("dense", "compactRows", compact))
                    .child(toggle("flip", "swapColumns", swap))
                    .child(new Divider().size(INNER, Divider.HEIGHT))
                    .child(footer()));
        }

        private static IPanelHandler handler(ModularPanel parent, Runnable onApplied) {
            return IPanelHandler.simple(parent, (root, player) -> new DisplaySettings(onApplied), true);
        }

        @Override
        public void onOpen(ModularScreen screen) {
            selectTheme(ScreenThemeConfig.wildcardPattern);
            color = WildcardPatternConfig.materialColor;
            interval = WildcardPatternConfig.previewInterval;
            internalNames.setBoolValue(WildcardPatternConfig.showInternalName);
            inventory.setBoolValue(WildcardPatternConfig.showInventory);
            compact.setBoolValue(WildcardPatternConfig.compactRows);
            swap.setBoolValue(WildcardPatternConfig.swapColumns);
            super.onOpen(screen);
            getContext().removeFocus();
        }

        @Override
        public boolean onKeyPressed(char character, int key) {
            if (key != Keyboard.KEY_ESCAPE) return super.onKeyPressed(character, key);
            closeIfOpen();
            return true;
        }

        private void restoreDefaults() {
            selectTheme(ScreenTheme.AE2_LIGHT);
            color = MaterialColor.INFO;
            interval = PreviewInterval.ONE_SECOND;
            internalNames.setBoolValue(true);
            inventory.setBoolValue(true);
            compact.setBoolValue(false);
            swap.setBoolValue(false);
        }

        private void saveSettings() {
            ScreenThemeConfig.wildcardPattern = skin;
            WildcardPatternConfig.materialColor = color;
            WildcardPatternConfig.previewInterval = interval;
            WildcardPatternConfig.showInternalName = internalNames.getBoolValue();
            WildcardPatternConfig.showInventory = inventory.getBoolValue();
            WildcardPatternConfig.compactRows = compact.getBoolValue();
            WildcardPatternConfig.swapColumns = swap.getBoolValue();
            ConfigRegistry.save(WildcardPatternConfig.class, ScreenThemeConfig.class);
            getScreen().useTheme(skin.themeId);
            getScreen().getMainPanel()
                .themeOverride(skin.themeId);
            closeIfOpen();
            onApplied.run();
        }

        private void selectTheme(ScreenTheme theme) {
            skin = theme;
            themeOverride(theme.themeId);
        }

        private Flow optionRow(String label) {
            return Flow.row()
                .size(INNER, 18)
                .childPadding(3)
                .crossAxisAlignment(Alignment.CrossAxis.CENTER)
                .child(
                    IKey.lang(label)
                        .asWidget()
                        .textAlign(Alignment.CenterLeft)
                        .expanded()
                        .height(12));
        }

        private Flow themes() {
            // #tr gtnr.gui.wildcardpattern.settings.skin
            // # AE2 skin
            // # zh_CN AE2 主题
            return optionRow("gtnr.gui.wildcardpattern.settings.skin")
                // #tr gtnr.gui.wildcardpattern.settings.light
                // # Light
                // # zh_CN 浅色
                .child(themeButton(ScreenTheme.AE2_LIGHT, "gtnr.gui.wildcardpattern.settings.light"))
                // #tr gtnr.gui.wildcardpattern.settings.dark
                // # Dark
                // # zh_CN 深色
                .child(themeButton(ScreenTheme.AE2_DARK, "gtnr.gui.wildcardpattern.settings.dark"))
                // #tr gtnr.gui.wildcardpattern.settings.purple
                // # Purple
                // # zh_CN 暗紫
                .child(themeButton(ScreenTheme.AE2_DARK_PURPLE, "gtnr.gui.wildcardpattern.settings.purple"));
        }

        private AE2Button themeButton(ScreenTheme choice, String label) {
            return new AE2Button(IKey.lang(label)::get, () -> selectTheme(choice))
                .name("wildcard_setting_theme_" + choice.name())
                .selected(() -> skin == choice)
                .size(42, 18);
        }

        private Flow colors() {
            Flow row = optionRow(CONFIG + "materialColor");
            for (MaterialColor choice : MaterialColor.values()) {
                row.child(
                    new AE2Button(() -> "", () -> color = choice).name("wildcard_setting_color_" + choice.name())
                        .selected(() -> color == choice)
                        .size(31, 18)
                        .overlay(
                            (context, x, y, w, h, style) -> GuiDraw
                                .drawRect(x + (w - 9) / 2, y + (h - 9) / 2, 9, 9, choice.color(AE2Look.of(this))))
                        .tooltipBuilder(
                            t -> t.addLine(
                                String.format(Locale.ROOT, "#%06X", choice.color(AE2Look.of(this)) & 0xFFFFFF)))
                        .tooltipAutoUpdate(true));
            }
            return row;
        }

        private Flow intervals() {
            Flow row = optionRow(CONFIG + "previewInterval");
            for (PreviewInterval choice : PreviewInterval.values()) {
                int seconds = choice.ticks / 20;
                row.child(
                    new AE2Button(() -> seconds + " s", () -> interval = choice)
                        .name("wildcard_setting_interval_" + seconds)
                        .selected(() -> interval == choice)
                        .size(42, 18));
            }
            return row;
        }

        private AECheckbox toggle(String id, String key, BoolValue value) {
            return new AECheckbox(IKey.lang(CONFIG + key)::get, value).name("wildcard_setting_" + id)
                .size(INNER, AE2Theme.CHECKBOX_HEIGHT);
        }

        private Flow footer() {
            return Flow.row()
                .size(INNER, 18)
                .mainAxisAlignment(Alignment.MainAxis.SPACE_BETWEEN)
                .child(
                    // #tr gtnr.gui.wildcardpattern.settings.reset
                    // # Reset
                    // # zh_CN 恢复默认
                    new AE2Button(IKey.lang("gtnr.gui.wildcardpattern.settings.reset")::get, this::restoreDefaults)
                        .name("wildcard_setting_reset")
                        .size(68, 18))
                .child(
                    // #tr gtnr.gui.wildcardpattern.settings.apply
                    // # Apply
                    // # zh_CN 保存设置
                    new AE2Button(IKey.lang("gtnr.gui.wildcardpattern.settings.apply")::get, this::saveSettings)
                        .name("wildcard_setting_save")
                        .selected(() -> true)
                        .size(68, 18));
        }
    }

}
