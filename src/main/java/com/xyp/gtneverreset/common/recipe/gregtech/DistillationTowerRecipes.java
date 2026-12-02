package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.distillationTowerRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluidsProcess;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.util.GTModHandler;

public final class DistillationTowerRecipes {

    private DistillationTowerRecipes() {}

    public static void registerNuclearFuelRecipes() {
        BTSRecipeGuard.recipe(
            "F-04b",
            () -> GTValues.RA.stdBuilder()
                .circuit(1)
                .fluidInputs(BTSRecipeGuard.fluid(BTSFluidsProcess.raffinate, 2_000))
                .itemOutputs(BTSRecipeGuard.req(OrePrefixes.dust, Materials.Calcite, 1L))
                .fluidOutputs(Materials.DilutedSulfuricAcid.getFluid(1_200))
                .duration(15 * SECONDS)
                .eut(TierEU.RECIPE_HV)
                .addTo(distillationTowerRecipes));

        BTSRecipeGuard.recipe(
            "F-07b",
            () -> GTValues.RA.stdBuilder()
                .circuit(2)
                .fluidInputs(BTSRecipeGuard.fluid(BTSFluidsProcess.ammoniumSulfateLiquor, 1_000))
                .fluidOutputs(Materials.Ammonia.getGas(300), Materials.DilutedSulfuricAcid.getFluid(400))
                .duration(15 * SECONDS)
                .eut(TierEU.RECIPE_HV)
                .addTo(distillationTowerRecipes));

        BTSRecipeGuard.recipe(
            "D-09 nuclear waste water",
            () -> GTValues.RA.stdBuilder()
                .circuit(1)
                .fluidInputs(BTSRecipeGuard.fluid(BTSFluids.nuclearWasteWater, 8_000))
                .itemOutputs(Materials.Tantalum.getDustSmall(1))
                .fluidOutputs(GTModHandler.getDistilledWater(7_200))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(distillationTowerRecipes));
    }
}
