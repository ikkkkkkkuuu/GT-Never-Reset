package com.xyp.gtneverreset.qa;

import static com.xyp.gtneverreset.qa.WildcardFilterChecks.displayStack;
import static com.xyp.gtneverreset.qa.WildcardFilterChecks.open;
import static com.xyp.gtneverreset.qa.WildcardFilterChecks.require;
import static com.xyp.gtneverreset.qa.WildcardFilterChecks.shot;

import java.lang.reflect.Method;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.screen.ModularContainer;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.widget.WidgetTree;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.xyp.gtneverreset.common.gui.WildcardPatternGui.RecipeImportSyncHandler;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardMaterials;
import com.xyp.gtneverreset.common.me.wildcard.model.WildcardModelState;
import com.xyp.gtneverreset.common.me.wildcard.model.io.PrefixIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.SimpleIOComponent;
import com.xyp.gtneverreset.config.ScreenThemeConfig;
import com.xyp.gtneverreset.config.WildcardPatternConfig;
import com.xyp.gtnrlib.gui.theme.ScreenTheme;
import com.xyp.gtnrlib.gui.widget.ItemStackSlot;
import com.xyp.gtnrlib.mod.ModList;

import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.recipe.RecipeMaps;

/** Continues the filter fixture in the reopened editor, with the tagged rod die still on the server. */
final class WildcardPatternGuiChecks {

    private int stage, frames;
    private String copperQuery;
    private ModularScreen previous;
    private volatile boolean checkDraft, draftChecked, checkSaved, reopened, reopenInEnglish;

    int stage() {
        return stage;
    }

    void serverTick(EntityPlayerMP player) {
        if (checkDraft && !draftChecked) {
            var stack = player.getHeldItem();
            var inputs = WildcardModelState.getInputs(stack);
            require(
                ((PrefixIOComponent) inputs.get(0)).getAmount() == 64 && ((SimpleIOComponent) inputs.get(1)).getStack()
                    .hasDisplayName() && PatternRecipeMap.name(stack) == null,
                "editor, import, batch and settings leave the server stack untouched until save");
            draftChecked = true;
        }
        if (checkSaved && !reopened) {
            var stack = player.getHeldItem();
            var inputs = WildcardModelState.getInputs(stack);
            if (!(inputs.get(0) instanceof PrefixIOComponent ingots) || ingots.getAmount() != 128) return;
            var outputs = WildcardModelState.getOutputs(stack);
            require(
                inputs.size() == 2 && ingots.getPrefix() == OrePrefixes.ingot
                    && inputs.get(1) instanceof SimpleIOComponent die
                    && ItemStack.areItemStacksEqual(ItemList.Shape_Extruder_Rod.get(1), die.getStack())
                    && outputs.size() == 1
                    && outputs.get(0) instanceof PrefixIOComponent rods
                    && rods.getPrefix() == OrePrefixes.stick
                    && rods.getAmount() == 256
                    && RecipeMaps.extruderRecipes.unlocalizedName.equals(PatternRecipeMap.name(stack))
                    && WildcardModelState.getExpandedCount(stack) > 0,
                "server retains the scaled extruder recipe, one die and a non-empty expansion");
            open(player);
            reopened = true;
        }
        if (reopenInEnglish) {
            open(player);
            reopenInEnglish = false;
        }
    }

    boolean clientTick(ModularScreen screen) throws ReflectiveOperationException {
        if (screen == previous || ++frames < 10) return false;
        var panel = screen.getMainPanel();
        switch (stage) {
            case 0 -> {
                checkPreview(panel, 64, 1, 128);
                click(panel, "edit_in_0");
            }
            case 1 -> {
                shot("editor-edit.png");
                var edit = dialog(screen, "edit_dialog");
                click(edit, "edit_inc");
                click(edit, "edit_cancel");
            }
            case 2 -> {
                checkPreview(panel, 64, 1, 128);
                click(panel, "edit_in_0");
            }
            case 3 -> {
                var edit = dialog(screen, "edit_dialog");
                click(edit, "edit_inc");
                click(edit, "edit_apply");
            }
            case 4 -> {
                checkPreview(panel, 65, 1, 128);
                importRodRecipe();
            }
            case 5 -> {
                checkPreview(panel, 64, 1, 128);
                boolean nech = ModList.NeverEnoughCharactersRework.isModLoaded();
                require(!Boolean.getBoolean("gtnr.wildcard.requireNech") || nech, "NECH loaded=" + nech);
                if (nech) require(
                    Materials.Copper.getLocalizedName()
                        .contains("铜"),
                    "Chinese GT material names loaded from GregTech_zh_CN.lang");
                copperQuery = nech ? "tong" : "Copper";
                search(panel, "search", "zz_no_material_zz");
            }
            case 6 -> {
                require(preview(panel, "in_0") == null, "no matching material clears the ingredient preview");
                search(panel, "search", copperQuery);
            }
            case 7 -> {
                require(preview(panel, "in_0") != null, "main search finds materials for " + copperQuery);
                shot("editor-search.png");
                click(panel, "materials");
            }
            case 8 -> search(dialog(screen, "materials_dialog"), "materials_search", "zz_no_material_zz");
            case 9 -> {
                var materials = dialog(screen, "materials_dialog");
                require(
                    WidgetTree.findFirstWithNameNullable(materials, "wildcard_material_Copper") == null,
                    "selector excludes copper for a non-match");
                search(materials, "materials_search", copperQuery);
            }
            case 10 -> {
                shot("editor-materials.png");
                click(dialog(screen, "materials_dialog"), "material_Copper");
            }
            case 11 -> {
                require(
                    ItemStack.areItemStacksEqual(
                        WildcardMaterials.makePrefixStack(OrePrefixes.ingot, Materials.Copper, 64),
                        preview(panel, "in_0")),
                    "selecting copper from " + copperQuery + " results updates the preview");
                shot("editor-copper.png");
                search(panel, "search", "");
            }
            case 12 -> {
                checkLayout(panel, false);
                shot("editor-default.png");
                click(panel, "add_out");
            }
            case 13 -> {
                shot("editor-add-output.png");
                click(dialog(screen, "edit_dialog"), "edit_cancel");
            }
            case 14 -> {
                require(
                    WidgetTree.findFirstWithNameNullable(panel, "wildcard_edit_out_1") == null,
                    "cancelling Add output leaves just the existing output");
                checkPreview(panel, 64, 1, 128);
                click(panel, "batch");
            }
            case 15 -> {
                shot("editor-batch.png");
                click(panel, "batch_x2");
            }
            case 16 -> {
                checkPreview(panel, 128, 1, 256);
                shot("editor-x2.png");
                click(panel, "batch_x4");
            }
            case 17 -> {
                checkPreview(panel, 512, 1, 1024);
                click(panel, "batch_undo");
            }
            case 18 -> {
                checkPreview(panel, 128, 1, 256);
                click(panel, "batch_undo");
            }
            case 19 -> {
                checkPreview(panel, 64, 1, 128);
                click(panel, "batch_all");
            }
            case 20 -> {
                // A single die makes division invalid for every linked row.
                if (WidgetTree.findFirstWithName(panel, "wildcard_batch_d2")
                    .isEnabled()) click(panel, "batch_d2");
            }
            case 21 -> {
                checkPreview(panel, 64, 1, 128);
                scaleWithFocusedAmount(panel);
            }
            case 22 -> {
                checkPreview(panel, 128, 6, 256);
                click(panel, "batch_undo");
            }
            case 23 -> {
                checkPreview(panel, 64, 3, 128);
                WidgetTree.findFirstWithName(panel, "wildcard_count_in_1", TextFieldWidget.class)
                    .getStringValue()
                    .setStringValue("1");
                click(panel, "link_in_1");
                click(panel, "batch_x2");
            }
            case 24 -> {
                checkPreview(panel, 128, 1, 256);
                click(panel, "batch");
            }
            case 25 -> click(panel, "settings");
            case 26 -> {
                shot("editor-settings.png");
                var settings = dialog(screen, "display_settings");
                click(settings, "setting_flip");
                click(settings, "setting_cancel");
            }
            case 27 -> {
                require(!WildcardPatternConfig.swapColumns, "cancel discards temporary settings");
                checkLayout(panel, false);
                click(panel, "settings");
            }
            case 28 -> {
                var settings = dialog(screen, "display_settings");
                click(settings, "setting_flip");
                click(settings, "setting_dense");
                click(settings, "setting_inventory");
                click(settings, "setting_internal");
                click(settings, "setting_interval_2");
                click(settings, "setting_theme_AE2_DARK_PURPLE");
                click(settings, "setting_save");
            }
            case 29 -> {
                require(
                    WildcardPatternConfig.swapColumns && WildcardPatternConfig.compactRows
                        && !WildcardPatternConfig.showInventory
                        && !WildcardPatternConfig.showInternalName
                        && WildcardPatternConfig.previewInterval.ticks == 40
                        && ScreenThemeConfig.wildcardPattern == ScreenTheme.AE2_DARK_PURPLE,
                    "display settings update independently of the pattern");
                checkLayout(panel, true);
                checkPreview(panel, 128, 1, 256);
                shot("editor-flipped.png");
                checkDraft = true;
            }
            case 30 -> {
                if (!draftChecked) return false;
                previous = screen;
                click(panel, "save");
                checkSaved = true;
            }
            case 31 -> {
                if (!reopened) return false;
                checkPreview(panel, 128, 1, 256);
                checkLayout(panel, true);
                shot("editor-reopened.png");
                setScale(1);
            }
            case 32 -> {
                checkLayout(panel, true);
                shot("editor-scale-1.png");
                setScale(4);
            }
            case 33 -> {
                checkLayout(panel, true);
                checkPreview(panel, 128, 1, 256);
                shot("editor-scale-4.png");
                click(panel, "batch");
            }
            case 34 -> {
                shot("editor-scale-4-batch.png");
                previous = screen;
                setScale(3);
                reopenInEnglish = true;
            }
            case 35 -> {
                checkLayout(panel, true);
                checkPreview(panel, 128, 1, 256);
                shot("editor-scale-3.png");
                return true;
            }
            default -> throw new AssertionError("Unexpected editor stage " + stage);
        }
        frames = 0;
        stage++;
        return false;
    }

    private static void scaleWithFocusedAmount(ModularPanel panel) throws ReflectiveOperationException {
        var field = WidgetTree.findFirstWithName(panel, "wildcard_count_in_1", TextFieldWidget.class);
        var area = WidgetTree.findFirstWithName(panel, "wildcard_batch_x2")
            .getArea();
        var context = panel.getContext();
        context.focus(field);
        field.setText("3");
        require(field.isFocused(), "die count remains focused without pressing Enter");
        // Recompute MUI's hit list at the button center, then dispatch to the panel so its blur handler runs.
        Method hover = ModularPanel.class.getDeclaredMethod("findHoveredWidgets");
        hover.setAccessible(true);
        int x = context.getAbsMouseX(), y = context.getAbsMouseY();
        try {
            context.updateState(area.x + area.width / 2, area.y + area.height / 2, 0);
            hover.invoke(panel);
            require(panel.onMousePressed(0), "the batch multiplier received the panel click");
            panel.onMouseRelease(0);
            require(!field.isFocused(), "the multiplier click committed the focused amount");
        } finally {
            context.updateState(x, y, 0);
            hover.invoke(panel);
        }
    }

    private static void importRodRecipe() {
        var container = (ModularContainer) Minecraft.getMinecraft().thePlayer.openContainer;
        var target = container.getSyncManager()
            .getMainPSM()
            .findSyncHandlerNullable("wildcardImport", RecipeImportSyncHandler.class);
        require(
            target != null && target.importRecipe(
                List.of(
                    WildcardMaterials.makePrefixStack(OrePrefixes.ingot, Materials.Copper, 64),
                    ItemList.Shape_Extruder_Rod.get(0)),
                List.of(WildcardMaterials.makePrefixStack(OrePrefixes.stick, Materials.Copper, 128)),
                RecipeMaps.extruderRecipes.unlocalizedName),
            "NEI import handler accepts ingots, a non-consumable die and rods");
    }

    private static void checkLayout(IWidget panel, boolean swapped) {
        var search = WidgetTree.findFirstWithName(panel, "wildcard_search")
            .getArea();
        var row = WidgetTree.findFirstWithName(panel, "wildcard_edit_in_0")
            .getArea();
        var filters = WidgetTree.findFirstWithName(panel, "wildcard_filters")
            .getArea();
        require(
            row.width >= 60 && filters.x - row.x >= 90,
            "editor label width " + row.width + ", filter button at " + filters.x + ", first row label at " + row.x);
        require(
            swapped ? search.x + search.width <= row.x : row.x + row.width <= search.x,
            "preview and editor are separate columns, swapped=" + swapped);
    }

    private static void checkPreview(IWidget panel, int ingots, int dies, int rods)
        throws ReflectiveOperationException {
        var feed = preview(panel, "in_0");
        var die = preview(panel, "in_1");
        var product = preview(panel, "out_0");
        require(
            feed != null && feed.stackSize == ingots
                && die != null
                && die.stackSize == dies
                && product != null
                && product.stackSize == rods,
            "preview: " + ingots + " ingots, " + dies + " dies, " + rods + " rods");
    }

    static ItemStack preview(IWidget panel, String name) throws ReflectiveOperationException {
        return displayStack(WidgetTree.findFirstWithName(panel, "wildcard_preview_" + name, ItemStackSlot.class));
    }

    static ModularPanel dialog(ModularScreen screen, String name) {
        return screen.getPanelManager()
            .getOpenPanels()
            .stream()
            .filter(panel -> ("wildcard_" + name).equals(panel.getName()))
            .findFirst()
            .orElseThrow(
                () -> new AssertionError(
                    "Missing dialog " + name
                        + " in "
                        + screen.getPanelManager()
                            .getOpenPanels()
                            .stream()
                            .map(ModularPanel::getName)
                            .toList()));
    }

    static void click(IWidget panel, String name) {
        var widget = WidgetTree.findFirstWithName(panel, "wildcard_" + name);
        if (!(widget instanceof Interactable control) || !widget.isValid()
            || !widget.isEnabled()
            || !widget.areAncestorsEnabled()
            || widget.getArea()
                .isEmpty())
            throw new AssertionError("Inactive control " + name);
        control.onMousePressed(0);
    }

    private static void search(IWidget panel, String name, String query) {
        WidgetTree.findFirstWithName(panel, "wildcard_" + name, TextFieldWidget.class)
            .getStringValue()
            .setStringValue(query);
    }

    private static void setScale(int scale) {
        var mc = Minecraft.getMinecraft();
        mc.gameSettings.guiScale = scale;
        // Unicode locales can round scale three down to two.
        if (scale == 3) {
            var languages = mc.getLanguageManager();
            mc.gameSettings.language = "en_US";
            languages.setCurrentLanguage(
                languages.getLanguages()
                    .stream()
                    .filter(
                        locale -> locale.getLanguageCode()
                            .equals("en_US"))
                    .findFirst()
                    .orElseThrow());
            languages.onResourceManagerReload(mc.getResourceManager());
            mc.fontRenderer.setUnicodeFlag(mc.func_152349_b());
        }
        var size = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        require(size.getScaleFactor() == scale, "actual GUI scale " + scale);
        mc.currentScreen.setWorldAndResolution(mc, size.getScaledWidth(), size.getScaledHeight());
    }
}
