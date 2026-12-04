package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.enums.TierEU.RECIPE_LuV;
import static gregtech.api.recipe.RecipeMaps.vacuumFreezerRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import com.xyp.gtneverreset.loader.MaterialLoader;

import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipeBuilder;

public final class VacuumFreezerRecipes {

    private VacuumFreezerRecipes() {}

    public static void register() {
        Materials alkylPalladiumNitrogen = MaterialLoader.alkylPalladiumNitrogen();
        GTRecipeBuilder.builder()
            .itemInputs(GTOreDictUnificator.get(OrePrefixes.ingotHot, alkylPalladiumNitrogen, 1))
            .itemOutputs(alkylPalladiumNitrogen.getIngots(1))
            .duration(20 * SECONDS)
            .eut(RECIPE_LuV)
            .addTo(vacuumFreezerRecipes);
    }
}
