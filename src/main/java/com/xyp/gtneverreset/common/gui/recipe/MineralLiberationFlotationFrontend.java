package com.xyp.gtneverreset.common.gui.recipe;

import static gregtech.common.gui.modularui.UIHelper.getGridPositions;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.gtnewhorizons.modularui.api.math.Pos2d;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.recipe.BasicUIPropertiesBuilder;
import gregtech.api.recipe.NEIRecipePropertiesBuilder;
import gregtech.api.recipe.RecipeMapFrontend;
import gregtech.nei.RecipeDisplayInfo;

public final class MineralLiberationFlotationFrontend extends RecipeMapFrontend {

    public MineralLiberationFlotationFrontend(BasicUIPropertiesBuilder ui, NEIRecipePropertiesBuilder nei) {
        super(ui, nei);
    }

    @Override
    public List<Pos2d> getItemInputPositions(int count) {
        return getGridPositions(count, 16, 24, 2);
    }

    @Override
    public List<Pos2d> getFluidInputPositions(int count) {
        return getGridPositions(count, 52, 24, 1);
    }

    @Override
    public List<Pos2d> getFluidOutputPositions(int count) {
        return getGridPositions(count, 106, 24, 1);
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected void drawRecipeOwnerInfo(RecipeDisplayInfo info) {
        var owners = info.recipe.owners;
        if (owners == null || owners.size() != 1) {
            super.drawRecipeOwnerInfo(info);
            return;
        }
        // Leave the right edge clear for NEI's bookmark and transfer buttons.
        String credit = EnumChatFormatting.ITALIC + StatCollector.translateToLocalFormatted(
            "GT5U.recipes.recipe_by",
            owners.get(0)
                .getName());
        info.drawTextMultipleLines(Minecraft.getMinecraft().fontRenderer.listFormattedStringToWidth(credit, 144));
    }
}
