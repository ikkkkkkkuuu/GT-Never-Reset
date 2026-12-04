package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.enums.TierEU.RECIPE_IV;
import static gregtech.api.enums.TierEU.RECIPE_LuV;
import static gregtech.api.recipe.RecipeMaps.mixerNonCellRecipes;
import static gregtech.api.recipe.RecipeMaps.mixerRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.loader.MaterialLoader;

import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.util.GTRecipeBuilder;
import gtPlusPlus.core.fluids.GTPPFluids;

public final class MixerRecipes {

    private MixerRecipes() {}

    public static void register() {
        nitrobenzeneNitrogenBatch().itemOutputs(
            MaterialLoader.nitrobenzeneNitrogen()
                .getDust(4))
            .addTo(mixerNonCellRecipes);

        GTRecipeBuilder.builder()
            .itemInputs(Materials.Palladium.getDust(4))
            .fluidInputs(Materials.Methane.getGas(500), Materials.Nitrogen.getGas(1_000))
            .itemOutputs(
                MaterialLoader.alkylPalladiumNitrogen()
                    .getDust(4))
            .duration(20 * SECONDS)
            .eut(RECIPE_LuV)
            .addTo(mixerNonCellRecipes);

        Materials titaniumLithiumPraseodymium = MaterialLoader.titaniumLithiumPraseodymium();
        GTRecipeBuilder.builder()
            .itemInputs(Materials.Titanium.getDust(4), Materials.Lithium.getDust(1), Materials.Praseodymium.getDust(1))
            .itemOutputs(titaniumLithiumPraseodymium.getDust(6))
            .duration(20 * SECONDS)
            .eut(titaniumLithiumPraseodymium.getProcessingMaterialTierEU())
            .addTo(mixerRecipes);

        Materials magnesiumEuropiumLead = MaterialLoader.magnesiumEuropiumLead();
        GTRecipeBuilder.builder()
            .itemInputs(Materials.Magnesium.getDust(2), Materials.Europium.getDust(1), Materials.Lead.getDust(1))
            .itemOutputs(magnesiumEuropiumLead.getDust(4))
            .duration(20 * SECONDS)
            .eut(magnesiumEuropiumLead.getProcessingMaterialTierEU())
            .addTo(mixerRecipes);

        Materials magnesiumAlkylNitrogen = MaterialLoader.magnesiumAlkylNitrogen();
        GTRecipeBuilder.builder()
            .itemInputs(Materials.Magnesium.getDust(4), Materials.Nitrogen.getCells(1))
            .fluidInputs(Materials.Methane.getGas(500))
            .itemOutputs(magnesiumAlkylNitrogen.getDust(4), ItemList.Cell_Empty.get(1))
            .duration(20 * SECONDS)
            .eut(magnesiumAlkylNitrogen.getProcessingMaterialTierEU())
            .addTo(mixerRecipes);
    }

    static GTRecipeBuilder nitrobenzeneNitrogenBatch() {
        return GTRecipeBuilder.builder()
            .itemInputs(Materials.Carbon.getDust(4))
            .fluidInputs(new FluidStack(GTPPFluids.Nitrobenzene, 500), Materials.Nitrogen.getGas(1_000))
            .duration(20 * SECONDS)
            .eut(RECIPE_IV);
    }
}
