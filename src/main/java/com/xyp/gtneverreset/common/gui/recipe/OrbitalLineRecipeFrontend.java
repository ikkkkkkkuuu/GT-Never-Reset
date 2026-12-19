package com.xyp.gtneverreset.common.gui.recipe;

import static gregtech.api.util.GTRecipeConstants.COIL_HEAT;
import static gregtech.common.gui.modularui.UIHelper.getGridPositions;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.gtnewhorizons.modularui.api.math.Pos2d;
import com.gtnewhorizons.modularui.api.math.Size;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PlatinumProcessingRecipes;

import codechicken.nei.PositionedStack;
import gregtech.api.recipe.BasicUIPropertiesBuilder;
import gregtech.api.recipe.NEIRecipePropertiesBuilder;
import gregtech.api.recipe.RecipeMapFrontend;
import gregtech.nei.GTNEIDefaultHandler.CachedDefaultRecipe;
import gregtech.nei.GTNEIDefaultHandler.FixedPositionedStack;
import gregtech.nei.NEIScrollArea;
import gregtech.nei.RecipeDisplayInfo;
import gregtech.nei.formatter.HeatingCoilSpecialValueFormatter;

public final class OrbitalLineRecipeFrontend extends RecipeMapFrontend {

    private static final int COLUMNS = 3, ROWS = 3;
    private static final int INPUT_X = 12, OUTPUT_X = 102, ITEM_Y = 12, FLUID_Y = ITEM_Y + ROWS * 18 + 2;

    public OrbitalLineRecipeFrontend(BasicUIPropertiesBuilder ui, NEIRecipePropertiesBuilder nei) {
        super(ui, nei.recipeBackgroundSize(new Size(170, FLUID_Y + ROWS * 18 + 2)));
    }

    @Override
    public List<Pos2d> getItemInputPositions(int count) {
        return getGridPositions(count, INPUT_X, ITEM_Y, COLUMNS);
    }

    @Override
    public List<Pos2d> getItemOutputPositions(int count) {
        return getGridPositions(count, OUTPUT_X, ITEM_Y, COLUMNS);
    }

    @Override
    public List<Pos2d> getFluidInputPositions(int count) {
        return getGridPositions(count, INPUT_X, FLUID_Y, COLUMNS);
    }

    @Override
    public List<Pos2d> getFluidOutputPositions(int count) {
        return getGridPositions(count, OUTPUT_X, FLUID_Y, COLUMNS);
    }

    @Override
    public void prepareRecipe(CachedDefaultRecipe recipe) {
        // GT keeps all stacks in the cached recipe, including those beyond the template.
        // Its native scroll areas only change visibility, so a single NEI transfer includes the entire batch.
        scroll(recipe, recipe.mInputs, INPUT_X);
        scroll(recipe, recipe.mOutputs, OUTPUT_X);
    }

    private static void scroll(CachedDefaultRecipe recipe, List<PositionedStack> stacks, int x) {
        if (stacks.size() <= COLUMNS * ROWS) return;
        List<PositionedStack> items = new ArrayList<>(), fluids = new ArrayList<>();
        for (var stack : stacks) {
            if (stack instanceof FixedPositionedStack fixed && fixed.isFluid()) fluids.add(stack);
            else items.add(stack);
        }
        if (items.size() > COLUMNS * ROWS)
            recipe.addScrollArea(new NEIScrollArea(x, ITEM_Y, COLUMNS, ROWS).setStacks(items));
        if (fluids.size() > COLUMNS * ROWS)
            recipe.addScrollArea(new NEIScrollArea(x, FLUID_Y, COLUMNS, ROWS).setStacks(fluids));
    }

    public static List<String> formatRequirements(RecipeDisplayInfo info) {
        List<String> lines = new ArrayList<>();
        var stages = info.recipe.getMetadata(PlatinumProcessingRecipes.STAGES);
        if (stages != null) {
            lines.add(StatCollector.translateToLocal(stages.title()));
            // #tr gtnr.orbital.line_nei_hint
            // # Hover an output for required machines
            // # zh_CN 悬停产物查看所需机器配方池
            lines.add(StatCollector.translateToLocal("gtnr.orbital.line_nei_hint"));
        }
        if (info.recipe.getMetadataOrDefault(COIL_HEAT, 0) > 0) {
            lines.addAll(HeatingCoilSpecialValueFormatter.INSTANCE.format(info));
        }
        return lines;
    }

    @Override
    protected List<String> handleNEIItemOutputTooltip(List<String> tooltip, FixedPositionedStack stack) {
        var stages = stack.recipe.mRecipe.getMetadata(PlatinumProcessingRecipes.STAGES);
        if (stages != null) {
            // #tr gtnr.orbital.required_maps
            // # Required recipe maps
            // # zh_CN 所需机器配方池
            tooltip.add(EnumChatFormatting.AQUA + StatCollector.translateToLocal("gtnr.orbital.required_maps"));
            stages.entries()
                .stream()
                .map(
                    stage -> stage.map()
                        .getDefaultRecipeCategory().unlocalizedName)
                .distinct()
                .map(StatCollector::translateToLocal)
                .forEach(tooltip::add);
        }
        return tooltip;
    }
}
