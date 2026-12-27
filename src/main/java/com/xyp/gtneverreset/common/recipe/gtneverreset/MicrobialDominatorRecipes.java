package com.xyp.gtneverreset.common.recipe.gtneverreset;

import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraftforge.fluids.FluidRegistry;

import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;
import gtPlusPlus.core.material.MaterialMisc;

public final class MicrobialDominatorRecipes {

    private MicrobialDominatorRecipes() {}

    public static void register() {
        GTValues.RA.stdBuilder()
            .circuit(1)
            .itemInputs(Materials.MeatRaw.getDust(16), Materials.Carbon.getDust(8), Materials.Phosphorus.getDust(4))
            .fluidInputs(Materials.Water.getFluid(32_000), Materials.Nitrogen.getGas(8_000))
            .fluidOutputs(FluidRegistry.getFluidStack("bacterialsludge", 32_000))
            .duration(10 * SECONDS)
            .eut(TierEU.RECIPE_UEV)
            .addTo(GTNRRecipeMaps.microbialDominatorRecipes);

        var mutagen = FluidRegistry.getFluidStack("mutagen", 16_000);
        if (mutagen != null) {
            GTValues.RA.stdBuilder()
                .circuit(2)
                .itemInputs(
                    Materials.MeatRaw.getDust(16),
                    Materials.Phosphorus.getDust(8),
                    Materials.Calcium.getDust(8),
                    Materials.Uranium.getDust(2))
                .fluidInputs(
                    Materials.Water.getFluid(16_000),
                    Materials.Nitrogen.getGas(8_000),
                    Materials.Oxygen.getGas(8_000))
                .fluidOutputs(mutagen)
                .duration(12 * SECONDS)
                .eut(TierEU.RECIPE_UEV)
                .addTo(GTNRRecipeMaps.microbialDominatorRecipes);
        }

        GTValues.RA.stdBuilder()
            .circuit(3)
            .itemInputs(
                Materials.MeatRaw.getDust(32),
                Materials.Salt.getDust(16),
                Materials.Calcium.getDust(16),
                Materials.Phosphorus.getDust(8))
            .fluidInputs(
                Materials.Water.getFluid(64_000),
                Materials.Nitrogen.getGas(16_000),
                Materials.Oxygen.getGas(8_000))
            .fluidOutputs(Materials.GrowthMediumSterilized.getFluid(64_000))
            .duration(16 * SECONDS)
            .eut(TierEU.RECIPE_UEV)
            .addTo(GTNRRecipeMaps.microbialDominatorRecipes);

        GTValues.RA.stdBuilder()
            .circuit(4)
            .itemInputs(
                Materials.MeatRaw.getDust(32),
                Materials.Salt.getDust(16),
                Materials.Calcium.getDust(16),
                Materials.Phosphorus.getDust(8),
                Materials.Carbon.getDust(16),
                Materials.Osmium.getDust(4))
            .fluidInputs(
                Materials.Water.getFluid(32_000),
                Materials.Nitrogen.getGas(16_000),
                Materials.Oxygen.getGas(16_000))
            .fluidOutputs(Materials.BioMediumSterilized.getFluid(32_000))
            .duration(20 * SECONDS)
            .eut(TierEU.RECIPE_UEV)
            .addTo(GTNRRecipeMaps.microbialDominatorRecipes);

        GTValues.RA.stdBuilder()
            .circuit(5)
            .itemInputs(
                Materials.MeatRaw.getDust(16),
                Materials.Salt.getDust(8),
                Materials.Calcium.getDust(8),
                Materials.Phosphorus.getDust(4),
                Materials.Osmium.getDust(2),
                Materials.Iridium.getDust(2))
            .fluidInputs(
                Materials.Water.getFluid(8_000),
                Materials.Nitrogen.getGas(4_000),
                Materials.Oxygen.getGas(4_000))
            .itemOutputs(ItemList.Circuit_Chip_Stemcell.get(64))
            .duration(24 * SECONDS)
            .eut(TierEU.RECIPE_UEV)
            .addTo(GTNRRecipeMaps.microbialDominatorRecipes);

        GTValues.RA.stdBuilder()
            .circuit(6)
            .itemInputs(
                Materials.MeatRaw.getDust(32),
                Materials.Salt.getDust(16),
                Materials.Calcium.getDust(16),
                Materials.Phosphorus.getDust(8),
                Materials.Carbon.getDust(16),
                Materials.Osmium.getDust(6),
                Materials.Iridium.getDust(2),
                Materials.CosmicNeutronium.getDust(4))
            .fluidInputs(
                Materials.Water.getFluid(16_000),
                Materials.Nitrogen.getGas(16_000),
                Materials.Oxygen.getGas(8_000))
            .itemOutputs(ItemList.Circuit_Chip_Biocell.get(32))
            .duration(20 * SECONDS)
            .eut(TierEU.RECIPE_UIV)
            .addTo(GTNRRecipeMaps.microbialDominatorRecipes);

        GTValues.RA.stdBuilder()
            .circuit(7)
            .itemInputs(
                Materials.MeatRaw.getDust(32),
                Materials.Calcium.getDust(16),
                Materials.Phosphorus.getDust(8),
                Materials.Tin.getDust(32),
                Materials.Bismuth.getDust(16),
                Materials.Indium.getDust(16),
                Materials.CosmicNeutronium.getDust(4))
            .fluidInputs(
                Materials.Water.getFluid(16_000),
                Materials.Nitrogen.getGas(8_000),
                Materials.Oxygen.getGas(8_000))
            .fluidOutputs(MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(9_216))
            .duration(24 * SECONDS)
            .eut(TierEU.RECIPE_UIV)
            .addTo(GTNRRecipeMaps.microbialDominatorRecipes);

        GTValues.RA.stdBuilder()
            .circuit(8)
            .itemInputs(Materials.Carbon.getDust(32), Materials.Antimony.getDust(16), Materials.Osmium.getDust(8))
            .fluidInputs(
                Materials.Oil.getFluid(16_000),
                Materials.Hydrogen.getGas(8_000),
                Materials.Nitrogen.getGas(8_000))
            .fluidOutputs(Materials.Xenoxene.getFluid(16_000))
            .duration(28 * SECONDS)
            .eut(TierEU.RECIPE_UIV)
            .addTo(GTNRRecipeMaps.microbialDominatorRecipes);

        GTValues.RA.stdBuilder()
            .circuit(9)
            .itemInputs(
                Materials.Carbon.getDust(64),
                Materials.Antimony.getDust(32),
                Materials.Osmium.getDust(16),
                Materials.Silver.getDust(8),
                Materials.Titanium.getDust(8))
            .fluidInputs(
                Materials.Oil.getFluid(32_000),
                Materials.Hydrogen.getGas(16_000),
                Materials.Oxygen.getGas(24_000))
            .fluidOutputs(Materials.RadoxPolymer.getMolten(9_216))
            .duration(32 * SECONDS)
            .eut(TierEU.RECIPE_UIV)
            .addTo(GTNRRecipeMaps.microbialDominatorRecipes);
    }
}
