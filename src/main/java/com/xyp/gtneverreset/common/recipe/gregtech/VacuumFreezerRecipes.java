package com.xyp.gtneverreset.common.recipe.gregtech;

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
        registerCooling(MaterialLoader.alkylPalladiumNitrogen());
        registerCooling(MaterialLoader.titaniumLithiumPraseodymium());
        registerCooling(MaterialLoader.magnesiumEuropiumLead());
        registerCooling(MaterialLoader.magnesiumAlkylNitrogen());
    }

    private static void registerCooling(Materials material) {
        GTRecipeBuilder.builder()
            .itemInputs(GTOreDictUnificator.get(OrePrefixes.ingotHot, material, 1))
            .itemOutputs(material.getIngots(1))
            .duration(20 * SECONDS)
            .eut(material.getProcessingMaterialTierEU())
            .addTo(vacuumFreezerRecipes);
    }
}
