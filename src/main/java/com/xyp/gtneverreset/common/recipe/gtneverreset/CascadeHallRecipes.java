package com.xyp.gtneverreset.common.recipe.gtneverreset;

import static gregtech.api.util.GTRecipeBuilder.MINUTES;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluidsProcess;
import com.xyp.gtneverreset.common.recipe.NuclearFuelRecipeMaps;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.TierEU;
import gtPlusPlus.core.material.nuclear.MaterialsFluorides;

public final class CascadeHallRecipes {

    private CascadeHallRecipes() {}

    public static void registerNuclearFuelRecipes() {
        BTSRecipeGuard.recipe(
            "F-11",
            () -> GTValues.RA.stdBuilder()
                .circuit(1)
                .fluidInputs(MaterialsFluorides.URANIUM_HEXAFLUORIDE.getFluidStack(6_000))
                .fluidOutputs(
                    BTSRecipeGuard.fluid(BTSFluidsProcess.enrichedUF6, 1_000),
                    BTSRecipeGuard.fluid(BTSFluidsProcess.depletedUF6, 5_000))
                .duration(1 * MINUTES)
                .eut(TierEU.RECIPE_IV)
                .addTo(NuclearFuelRecipeMaps.CASCADE));

        BTSRecipeGuard.recipe(
            "F-11b",
            () -> GTValues.RA.stdBuilder()
                .circuit(2)
                .fluidInputs(BTSRecipeGuard.fluid(BTSFluidsProcess.enrichedUF6, 1_000))
                .fluidOutputs(
                    BTSRecipeGuard.fluid(BTSFluidsProcess.highlyEnrichedUF6, 200),
                    BTSRecipeGuard.fluid(BTSFluidsProcess.depletedUF6, 800))
                .duration(90 * SECONDS)
                .eut(TierEU.RECIPE_LuV)
                .addTo(NuclearFuelRecipeMaps.CASCADE));
    }
}
