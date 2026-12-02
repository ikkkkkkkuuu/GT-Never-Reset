package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.mixerRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluids;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import goodgenerator.items.GGMaterial;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gtPlusPlus.core.fluids.GTPPFluids;

public final class MixerRecipes {

    private MixerRecipes() {}

    public static void registerNuclearFuelRecipes() {
        BTSRecipeGuard.recipe(
            "F-02a",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.req(OrePrefixes.dust, Materials.SodaAsh, 2L))
                .circuit(4)
                .fluidInputs(BTSRecipeGuard.fluid(GTPPFluids.PineOil, 1_000))
                .itemOutputs(new ItemStack(BTSItemsFuel.frothCell, 1))
                .duration(10 * SECONDS)
                .eut(TierEU.RECIPE_MV)
                .addTo(mixerRecipes));

        BTSRecipeGuard.recipe(
            "SD-3",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.req(OrePrefixes.dust, Materials.Adamantium, 8L))
                .circuit(5)
                .fluidInputs(GGMaterial.naquadahBasedFuelMkIV.getFluidOrGas(1_000))
                .fluidOutputs(BTSRecipeGuard.fluid(BTSFluids.naqPropellantT4, 250))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_UHV)
                .addTo(mixerRecipes));

        BTSRecipeGuard.recipe(
            "naqPropellantT5",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.req(OrePrefixes.dust, Materials.Infinity, 2L))
                .circuit(5)
                .fluidInputs(GGMaterial.naquadahBasedFuelMkV.getFluidOrGas(1_000))
                .fluidOutputs(BTSRecipeGuard.fluid(BTSFluids.naqPropellantT5, 250))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_UEV)
                .addTo(mixerRecipes));

        BTSRecipeGuard.recipe(
            "naqPropellantT6",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.req(OrePrefixes.dust, Materials.Infinity, 4L))
                .circuit(5)
                .fluidInputs(GGMaterial.naquadahBasedFuelMkVI.getFluidOrGas(1_000))
                .fluidOutputs(BTSRecipeGuard.fluid(BTSFluids.naqPropellantT6, 250))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_UIV)
                .addTo(mixerRecipes));

        BTSRecipeGuard.recipe(
            "naqPropellantT1",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.req(OrePrefixes.dust, Materials.NaquadahEnriched, 2L))
                .circuit(5)
                .fluidInputs(GGMaterial.lightNaquadahFuel.getFluidOrGas(1_000))
                .fluidOutputs(BTSRecipeGuard.fluid(BTSFluids.naqPropellantT1, 250))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_LuV)
                .addTo(mixerRecipes));

        BTSRecipeGuard.recipe(
            "naqPropellantT2",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.req(OrePrefixes.dust, Materials.NaquadahEnriched, 8L))
                .circuit(5)
                .fluidInputs(GGMaterial.naquadahBasedFuelMkI.getFluidOrGas(1_000))
                .fluidOutputs(BTSRecipeGuard.fluid(BTSFluids.naqPropellantT2, 250))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_ZPM)
                .addTo(mixerRecipes));

        BTSRecipeGuard.recipe(
            "naqPropellantT3",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.req(OrePrefixes.dust, Materials.Adamantium, 4L))
                .circuit(5)
                .fluidInputs(GGMaterial.naquadahBasedFuelMkIII.getFluidOrGas(1_000))
                .fluidOutputs(BTSRecipeGuard.fluid(BTSFluids.naqPropellantT3, 250))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_UV)
                .addTo(mixerRecipes));
    }
}
