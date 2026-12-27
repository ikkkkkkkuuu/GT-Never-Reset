package com.xyp.gtneverreset.client.projector;

import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.CONTROL;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.MENU_WIDTH;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.ROW;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.SMALL;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.column;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.overlay;
import static com.xyp.gtneverreset.client.projector.ProjectorWidgets.trim;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.ItemDrawable;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.xyp.gtneverreset.common.projector.ProjectorMachines;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.config.ClientConfig;
import com.xyp.gtnrlib.gui.theme.AE2Theme;
import com.xyp.gtnrlib.gui.widget.AE2Button;
import com.xyp.gtnrlib.gui.widget.CycleDropdown;
import com.xyp.gtnrlib.gui.widget.IconRowList;
import com.xyp.gtnrlib.gui.widget.IconRowList.Row;
import com.xyp.gtnrlib.gui.widget.ListRow;
import com.xyp.gtnrlib.gui.widget.ValueStepper;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public class ProjectorHatchTab {

    private static final String LANG = ProjectorGui.LANG;
    private static final int HEADER_HEIGHT = 26, CARD_HEIGHT = HEADER_HEIGHT + 5 * ROW + 2, NAME_Y = 9, TEXT_INSET = 17,
        ICON_WIDTH = 19;

    private final ProjectorGui gui;
    private final ProjectorHatchPage hatches;
    private final IconRowList hatchList = new IconRowList(this::hatchRows);

    public ProjectorHatchTab(ProjectorGui gui) {
        this.gui = gui;
        this.hatches = gui.hatches;
    }

    public Flow build() {
        int wellWidth = gui.wellWidth;
        BooleanSupplier editable = hatches::editable, block = hatches::blockCell,
            casing = () -> editable.getAsBoolean() && ProjectorHatchPage.CASING.equals(hatches.kind()),
            model = () -> editable.getAsBoolean() && !casing.getAsBoolean(),
            casings = () -> !hatches.multiple() && casing.getAsBoolean()
                && hatches.casings()
                    .size() > 1;
        Flow card = column().size(wellWidth, CARD_HEIGHT)
            .padding(0, 0, 1, 1)
            .background(gui.well())
            .child(new SpotHeader())
            .child(
                new ListRow(
                    // #tr gtneverreset.projector.gui.hatch_kind
                    // # Kind
                    // # zh_CN 种类
                    () -> StatCollector.translateToLocal(LANG + (block.getAsBoolean() ? "block" : "hatch_kind")))
                        .width(wellWidth)
                        .control(
                            overlay(
                                kindDropdown().setEnabledIf(w -> editable.getAsBoolean()),
                                blockDropdown().setEnabledIf(w -> block.getAsBoolean()))
                                    .setEnabledIf(w -> editable.getAsBoolean() || block.getAsBoolean()),
                            CONTROL,
                            SMALL))
            .child(
                gui.controlRow(
                    // #tr gtneverreset.projector.gui.hatch_variant
                    // # Model
                    // # zh_CN 型号
                    LANG + "hatch_variant",
                    overlay(
                        variantDropdown().setEnabledIf(w -> model.getAsBoolean()),
                        casingDropdown().setEnabledIf(w -> casings.getAsBoolean()))
                            .setEnabledIf(w -> model.getAsBoolean() || casings.getAsBoolean())))
            .child(
                gui.controlRow(
                    // #tr gtneverreset.projector.gui.hatch_level
                    // # Tier
                    // # zh_CN 等级
                    LANG + "hatch_level",
                    new ValueStepper(hatches::tierLabel, hatches::stepTier).wheel(true)
                        .size(CONTROL, SMALL)
                        .setEnabledIf(w -> model.getAsBoolean() && hatches.hasTiers())))
            .child(
                gui.controlRow(
                    // #tr gtneverreset.projector.gui.hatch_amperes
                    // # Amperage
                    // # zh_CN 电流
                    LANG + "hatch_amperes",
                    new ValueStepper(hatches::amperesLabel, hatches::stepAmperes).wheel(true)
                        .size(CONTROL, SMALL)
                        .setEnabledIf(w -> model.getAsBoolean() && hatches.hasAmperes())))
            .child(
                new ParentWidget<>().size(wellWidth, ROW)
                    .child(
                        // #tr gtneverreset.projector.gui.same_kind
                        // # Change spots of the same kind together
                        // # zh_CN 同类仓位一起改
                        // #tr gtneverreset.projector.gui.same_casing
                        // # Change the whole casing group
                        // # zh_CN 同组外壳一起换
                        ProjectorWidgets.groupedEdit(hatches, LANG)
                            .width(wellWidth)
                            .setEnabledIf(
                                w -> !hatches.multiple() && !block.getAsBoolean() && !hatches.channelCasing()))
                    .child(
                        new ListRow(
                            () -> block.getAsBoolean()
                                // #tr gtneverreset.projector.gui.group_cells
                                // # All %s spots of this group change together
                                // # zh_CN 同一组 %s 格一起换
                                ? StatCollector.translateToLocalFormatted(LANG + "group_cells", hatches.groupSize())
                                // #tr gtneverreset.projector.spot.channel_casing
                                // # Casing grade changes for the whole machine
                                // # zh_CN 外壳等级整台机器一起换
                                : StatCollector.translateToLocal(ProjectorSpotScreen.LANG + "channel_casing"))
                                    .width(wellWidth)
                                    .setEnabledIf(
                                        w -> !hatches.multiple()
                                            && (block.getAsBoolean() || hatches.channelCasing()))));
        int width = ProjectorGui.RIGHT_WIDTH, height = ProjectorGui.PAGE_HEIGHT;
        return column().size(width, height)
            .childPadding(4)
            .child(card)
            .child(hatchList.size(width, height - CARD_HEIGHT - 4));
    }

    Flow alveary() {
        int width = ProjectorGui.RIGHT_WIDTH, height = ProjectorGui.PAGE_HEIGHT;
        return column().size(width, height)
            .childPadding(4)
            .child(
                column().size(gui.wellWidth, HEADER_HEIGHT + ROW)
                    .background(gui.well())
                    .child(new SpotHeader())
                    .child(new ListRow(hatches::placeLine).width(gui.wellWidth)))
            .child(
                new IconRowList(this::alvearyRows).revealSelected()
                    .size(width, height - HEADER_HEIGHT - ROW - 4));
    }

    private List<Row> alvearyRows() {
        if (!ProjectorMachines.isAlveary(gui.working.machine)) return List.of();
        var choice = hatches.choice();
        if (choice == null) return List.of();
        String current = hatches.blockKey();
        List<Row> rows = new ArrayList<>();
        rows.add(Row.header(StatCollector.translateToLocal(ProjectorSpotScreen.LANG + "alveary_hint")));
        for (ItemStack stack : choice.blocks()) {
            String key = ProjectorPlan.blockKey(stack);
            rows.add(Row.item(stack, stack.getDisplayName(), "", key.equals(current), () -> hatches.chooseBlock(key)));
        }
        return rows;
    }

    private static <T> CycleDropdown<T> updateOptions(CycleDropdown<T> menu, Supplier<List<T>> options) {
        menu.menuWidth(MENU_WIDTH)
            .onUpdateListener(widget -> widget.choices(options.get()), true);
        return menu;
    }

    private CycleDropdown<String> casingDropdown() {
        return updateOptions(
            ProjectorWidgets
                .optionMenu("casing", String.class, hatches::casingKey, hatches::chooseCasing, this::blockOption),
            hatches::casingKeys);
    }

    private CycleDropdown<String> blockDropdown() {
        return updateOptions(
            ProjectorWidgets
                .optionMenu("block", String.class, hatches::blockKey, hatches::chooseBlock, this::blockOption),
            hatches::blockKeys);
    }

    private IWidget blockOption(String key) {
        if (key == null) return CycleDropdown.iconOption(null, "");
        if (ProjectorPlan.AIR.equals(key))
            return CycleDropdown.iconOption(null, StatCollector.translateToLocal(ProjectorSpotScreen.LANG + "empty"));
        ItemStack stack = hatches.stackOf(key);
        return CycleDropdown.iconOption(stack, stack == null ? key : ProjectorChannels.name(stack));
    }

    private CycleDropdown<Object> kindDropdown() {
        return updateOptions(
            ProjectorWidgets.optionMenu(
                "kind",
                Object.class,
                hatches::kind,
                hatches::chooseKind,
                kind -> CycleDropdown.iconOption(hatches.kindIcon(kind), hatches.kindName(kind))),
            hatches::kinds);
    }

    private CycleDropdown<Integer> variantDropdown() {
        return updateOptions(
            ProjectorWidgets.optionMenu(
                "variant",
                Integer.class,
                hatches::variant,
                hatches::chooseVariant,
                first -> CycleDropdown.iconOption(
                    first == null ? null : hatches.variantIcon(first),
                    first == null ? "" : hatches.variantLabel(first))),
            hatches::variants);
    }

    private List<Row> hatchRows() {
        List<Row> rows = new ArrayList<>();
        // #tr gtneverreset.projector.gui.outline
        // # Hatch spot outlines
        // # zh_CN 仓位描边
        rows.add(Row.header(StatCollector.translateToLocal(LANG + "outline")));
        rows.add(
            Row.checkbox(
                // #tr gtneverreset.projector.gui.hatch_outlines
                // # Hatch outlines
                // # zh_CN 仓室描边
                StatCollector.translateToLocal(LANG + "hatch_outlines"),
                ClientConfig.projectorHatchOutlines,
                () -> {
                    ClientConfig.projectorHatchOutlines = !ClientConfig.projectorHatchOutlines;
                    gui.configChanged = true;
                }));
        rows.add(
            Row.checkbox(
                // #tr gtneverreset.projector.gui.outline_merge
                // # Merge adjacent outlines
                // # zh_CN 合并相邻描边
                StatCollector.translateToLocal(LANG + "outline_merge"),
                ClientConfig.projectorMergeOutlines,
                () -> {
                    ClientConfig.projectorMergeOutlines = !ClientConfig.projectorMergeOutlines;
                    gui.configChanged = true;
                }));
        rows.addAll(hatches.spotRows());
        rows.addAll(hatches.choiceRows());
        return rows;
    }

    private class SpotHeader extends ParentWidget<SpotHeader> {

        private SpotHeader() {
            size(gui.wellWidth, HEADER_HEIGHT);
            // #tr gtneverreset.projector.gui.multiselect_hint
            // # Ctrl-click to add or remove hatch positions. Click normally to select one block.
            // # zh_CN Ctrl＋点击可添加或取消仓位，普通点击任意方块回到单选。
            tooltipBuilder(
                tooltip -> tooltip.addLine(
                    StatCollector.translateToLocal(
                        ProjectorMachines.isAlveary(gui.working.machine) ? ProjectorSpotScreen.LANG + "alveary_hint"
                            : LANG + "multiselect_hint")));
            child(
                new AE2Button(() -> "<", () -> hatches.step(-1)).size(ValueStepper.ARROW_WIDTH, ProjectorWidgets.BUTTON)
                    .left(2)
                    .top(3));
            child(
                new AE2Button(() -> ">", () -> hatches.step(1)).size(ValueStepper.ARROW_WIDTH, ProjectorWidgets.BUTTON)
                    .right(2)
                    .top(3));
        }

        @Override
        public boolean canHover() {
            return true;
        }

        @Override
        public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
            FontRenderer font = Minecraft.getMinecraft().fontRenderer;
            int left = TEXT_INSET, right = getArea().width - TEXT_INSET;
            String name = hatches.nameLine();
            if (name.isEmpty()) {
                String hint = trim(hatches.placeLine(), right - left);
                AE2Theme.text(hint, left + (right - left - font.getStringWidth(hint)) / 2, NAME_Y, gui.muted, false);
                return;
            }
            ItemStack icon = hatches.icon();
            String count = hatches.countLine();
            int countWidth = count.isEmpty() ? 0 : font.getStringWidth(count) + 3;
            int iconWidth = icon == null ? 0 : ICON_WIDTH;
            String shown = trim(name, right - left - countWidth - iconWidth);
            int group = iconWidth + font.getStringWidth(shown);
            int start = Math.max(left, Math.min(left + (right - left - group) / 2, right - countWidth - group));
            if (icon != null) new ItemDrawable(icon).draw(context, start, 5, 16, 16, widgetTheme.getTheme());
            int text = gui.variant == null ? IconRowList.TEXT : gui.variant.colors.text();
            AE2Theme.text(shown, start + iconWidth, NAME_Y, text, false);
            if (!count.isEmpty()) AE2Theme.text(count, right - countWidth + 3, NAME_Y, gui.muted, false);
        }
    }
}
