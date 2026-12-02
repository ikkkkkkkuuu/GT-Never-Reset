package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.flotationCellRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluidsProcess;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;

public final class FlotationCellRecipes {

    private FlotationCellRecipes() {}

    public static void registerNuclearFuelRecipes() {
        BTSRecipeGuard.recipe(
            "F-02",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(BTSItemsFuel.milledUraninite, 16), new ItemStack(BTSItemsFuel.frothCell, 1))
                .fluidInputs(Materials.Water.getFluid(8_000))
                .fluidOutputs(BTSRecipeGuard.fluid(BTSFluidsProcess.uraniniteFlotationFroth, 8_000))
                .duration(30 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(flotationCellRecipes));
    }
}
