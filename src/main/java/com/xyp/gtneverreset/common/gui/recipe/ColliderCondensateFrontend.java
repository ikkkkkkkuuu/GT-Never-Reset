package com.xyp.gtneverreset.common.gui.recipe;

import java.util.Collections;
import java.util.EnumSet;

import net.minecraft.client.Minecraft;
import net.minecraft.util.StatCollector;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.enums.NaniteTier;
import gregtech.api.recipe.BasicUIPropertiesBuilder;
import gregtech.api.recipe.NEIRecipePropertiesBuilder;
import gregtech.api.recipe.maps.AssemblyLineFrontend;
import gregtech.api.util.GTRecipeConstants;
import gregtech.nei.RecipeDisplayInfo;

public final class ColliderCondensateFrontend extends AssemblyLineFrontend {

    public ColliderCondensateFrontend(BasicUIPropertiesBuilder uiProperties, NEIRecipePropertiesBuilder neiProperties) {
        super(uiProperties, neiProperties);
    }

    @Override
    @SideOnly(Side.CLIENT)
    protected void drawSpecialInfo(RecipeDisplayInfo info) {
        NaniteTier[] tiers = info.recipe.getMetadata(GTRecipeConstants.NANITE_TIERS);
        if (tiers == null || tiers.length == 0) return;

        // Keep installed nanites out of NEI's ingredient list and exported crafting patterns.
        EnumSet<NaniteTier> required = EnumSet.noneOf(NaniteTier.class);
        Collections.addAll(required, tiers);
        var font = Minecraft.getMinecraft().fontRenderer;
        // #tr gtnr.recipe.collider.nanites
        // # Install one nanite per tier. Same-tier substitutes are accepted.
        // # zh_CN 常驻纳米蜂各级一只，可同级替换
        String title = StatCollector.translateToLocal("gtnr.recipe.collider.nanites");
        info.drawTextMultipleLines(font.listFormattedStringToWidth(title, 160));
        String line = "";
        int shown = 0;
        for (NaniteTier tier : required) {
            int bit = 1 << tier.getTier();
            if ((shown & bit) != 0) continue;
            shown |= bit;
            String material = "T" + tier.getTier()
                + " "
                + tier.getMaterial()
                    .getLocalizedName();
            String next = line.isEmpty() ? material : line + ", " + material;
            if (!line.isEmpty() && font.getStringWidth(next) > 160) {
                info.drawText(line);
                line = material;
            } else {
                line = next;
            }
        }
        info.drawText(line);
    }
}
