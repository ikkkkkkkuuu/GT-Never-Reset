package com.xyp.gtneverreset.common.gui.recipe;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectorRecipes.DRILL_CONSUMPTION_CHANCE;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectorRecipes.DRILL_CONSUMPTION_SCALE;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectorRecipes.DRILL_INPUT_INDEX;
import static gregtech.common.gui.modularui.UIHelper.getGridPositions;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.gtnewhorizon.gtnhlib.util.numberformatting.options.FormatOptions;
import com.gtnewhorizons.modularui.api.math.Pos2d;
import com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectorRecipes.OreWeights;

import codechicken.nei.NEIClientUtils;
import gregtech.api.recipe.BasicUIPropertiesBuilder;
import gregtech.api.recipe.NEIRecipePropertiesBuilder;
import gregtech.api.recipe.RecipeMapFrontend;
import gregtech.api.util.GTUtility;
import gregtech.nei.GTNEIDefaultHandler.CachedDefaultRecipe;
import gregtech.nei.GTNEIDefaultHandler.FixedPositionedStack;
import gregtech.nei.RecipeDisplayInfo;

public final class FragmentWorldCollectionFrontend extends RecipeMapFrontend {

    public FragmentWorldCollectionFrontend(BasicUIPropertiesBuilder ui, NEIRecipePropertiesBuilder nei) {
        super(ui, nei);
    }

    @Override
    public List<Pos2d> getItemInputPositions(int count) {
        return getGridPositions(count, 8, 26, 2);
    }

    @Override
    public List<Pos2d> getItemOutputPositions(int count) {
        return getGridPositions(count, 78, 8, 5);
    }

    @Override
    public List<Pos2d> getFluidInputPositions(int count) {
        return count == 0 ? Collections.emptyList() : Collections.singletonList(new Pos2d(8, 80));
    }

    @Override
    public List<Pos2d> getFluidOutputPositions(int count) {
        return count == 0 ? Collections.emptyList() : Collections.singletonList(new Pos2d(114, 104));
    }

    @Override
    public void prepareRecipe(CachedDefaultRecipe recipe) {
        int chance = recipe.mRecipe.getMetadataOrDefault(DRILL_CONSUMPTION_CHANCE, 0);
        if (chance == 0) return;

        ItemStack drill = recipe.mRecipe.mInputs[DRILL_INPUT_INDEX];
        String percentage = String.format(Locale.ROOT, "%.3f%%", chance * 100.0 / DRILL_CONSUMPTION_SCALE);
        for (var stack : recipe.mInputs) {
            if (stack instanceof FixedPositionedStack fixed && fixed.containsWithNBT(drill)) {
                fixed.setCustomBadge(percentage, NEIClientUtils.translate("recipe.badge.chance.consume", percentage));
                return;
            }
        }
    }

    @Override
    protected void drawSpecialInfo(RecipeDisplayInfo recipeInfo) {
        super.drawSpecialInfo(recipeInfo);
        if (recipeInfo.recipe.mSpecialItems instanceof OreWeights) {
            int baseOutput = 0;
            for (ItemStack output : recipeInfo.recipe.mOutputs) {
                if (output != null) baseOutput += output.stackSize;
            }
            recipeInfo.drawText(
                StatCollector.translateToLocalFormatted(
                    // #tr gtnr.nei.fragment_world_collection.page_base_output
                    // # Base output on this page: %s
                    // # zh_CN 本页基础总产量：%s 个
                    "gtnr.nei.fragment_world_collection.page_base_output",
                    formatNumber(baseOutput)));
        }
    }

    @Override
    protected List<String> handleNEIItemOutputTooltip(List<String> tooltip, FixedPositionedStack stack) {
        if (stack.recipe.mRecipe.mSpecialItems instanceof OreWeights weights) {
            // The original output precedes any ore dictionary alternatives shown in this slot.
            Float weight = weights.weights()
                .get(GTUtility.ItemId.createNoCopy(stack.items[0]));
            if (weight != null) {
                tooltip.add(
                    EnumChatFormatting.GRAY + StatCollector.translateToLocalFormatted(
                        // #tr gtnr.nei.fragment_world_collection.ore_weight
                        // # Ore weight: %s
                        // # zh_CN 矿石权重：%s
                        "gtnr.nei.fragment_world_collection.ore_weight",
                        formatWeight(weight)));
            }
        }
        return tooltip;
    }

    private static String formatWeight(float weight) {
        BigDecimal decimal = new BigDecimal(Float.toString(weight)).stripTrailingZeros();
        return formatNumber(decimal, new FormatOptions().setDecimalPlaces(Math.max(0, decimal.scale())));
    }
}
