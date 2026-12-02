package com.xyp.gtneverreset.common.recipe.gtneverreset;

import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import com.xyp.gtneverreset.common.fluid.beyondthestars.HomogenyFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLQuasarFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLRealityFluids;
import com.xyp.gtneverreset.common.recipe.HomogenyRecipeMaps;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;

public final class HomogenyRecipes {

    private HomogenyRecipes() {}

    public static void register() {
        BTSRecipeGuard.recipe(
            "SL-H06",
            () -> GTValues.RA.stdBuilder()
                .fluidInputs(BTSRecipeGuard.nn(Materials.RawStarMatter.getFluid(100_000L), "Raw Star Matter"))
                .fluidOutputs(BTSRecipeGuard.fluid(SLFluids.excitedStellarPlasma, 1_000))
                .specialValue(1)
                .duration(240 * SECONDS)
                .eut(TierEU.RECIPE_UMV)
                .addTo(HomogenyRecipeMaps.HOMOGENY));
        BTSRecipeGuard.recipe(
            "SL-H11",
            () -> GTValues.RA.stdBuilder()
                .fluidInputs(
                    BTSRecipeGuard.nn(Materials.WhiteDwarfMatter.getMolten(72L), "molten White Dwarf Matter"),
                    BTSRecipeGuard.nn(Materials.BlackDwarfMatter.getMolten(72L), "molten Black Dwarf Matter"),
                    BTSRecipeGuard.fluid(SLFluids.excitedStellarPlasma, 1_000))
                .fluidOutputs(BTSRecipeGuard.fluid(HomogenyFluids.degenerateStellarMixture, 1_000))
                .specialValue(2)
                .duration(60 * SECONDS)
                .eut(TierEU.RECIPE_UMV)
                .addTo(HomogenyRecipeMaps.HOMOGENY));
        BTSRecipeGuard.recipe(
            "SL-H21",
            () -> GTValues.RA.stdBuilder()
                .fluidInputs(
                    BTSRecipeGuard.fluid(SLRealityFluids.darkMatter, 144),
                    BTSRecipeGuard.fluid(SLQuasarFluids.superdenseErgomatter, 500),
                    BTSRecipeGuard.fluid(HomogenyFluids.degenerateStellarMixture, 1_000))
                .fluidOutputs(BTSRecipeGuard.fluid(HomogenyFluids.entanglementMedium, 1_000))
                .specialValue(3)
                .duration(120 * SECONDS)
                .eut(TierEU.RECIPE_UMV)
                .addTo(HomogenyRecipeMaps.HOMOGENY));
    }
}
