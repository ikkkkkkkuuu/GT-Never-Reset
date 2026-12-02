package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.multiblockChemicalReactorRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.fluid.beyondthestars.SLFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluidsPropellant;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;
import gtPlusPlus.core.fluids.GTPPFluids;

public final class LargeChemicalReactorRecipes {

    private LargeChemicalReactorRecipes() {}

    public static void register() {
        registerZsm5Recipes();
        GTRecipeBuilder.builder()
            .itemInputs(GTUtility.copyAmount(0, Materials.Platinum.getDust(1)))
            .circuit(24)
            .fluidInputs(Materials.Hydrogen.getGas(2000), Materials.Oxygen.getGas(2000))
            .fluidOutputs(new FluidStack(GTPPFluids.HydrogenPeroxide, 1000))
            .duration(20 * GTRecipeBuilder.SECONDS)
            .eut(TierEU.RECIPE_EV)
            .addTo(multiblockChemicalReactorRecipes);
    }

    private static void registerZsm5Recipes() {
        GTRecipeBuilder.builder()
            .itemInputs(Materials.Aluminium.getDust(2))
            .circuit(1)
            .itemOutputs(GTNRItemList.AluminiumSulfateDust.get(17))
            .fluidInputs(Materials.SulfuricAcid.getFluid(3_000))
            .fluidOutputs(Materials.Hydrogen.getGas(6_000))
            .duration(5 * GTRecipeBuilder.SECONDS)
            .eut(TierEU.RECIPE_MV)
            .addTo(multiblockChemicalReactorRecipes);

        GTRecipeBuilder.builder()
            .itemInputs(
                ItemList.Shape_Mold_Plate.get(0),
                Materials.SodiumHydroxide.getDust(2),
                GTNRItemList.AluminiumSulfateDust.get(17),
                Materials.SiliconDioxide.getDust(6))
            .itemOutputs(GTNRItemList.Zsm5Plate.get(1))
            .fluidInputs(Materials.Water.getFluid(1_000), Materials.Ethanol.getFluid(1))
            .duration(30 * GTRecipeBuilder.SECONDS)
            .eut(TierEU.RECIPE_IV)
            .addTo(multiblockChemicalReactorRecipes);
    }

    public static void registerBeyondTheStarsRecipes() {
        BTSRecipeGuard.recipe(
            "SL-S01",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.req(OrePrefixes.dust, Materials.TengamAttuned, 16L))
                .fluidInputs(
                    nn(Materials.Antimatter.getFluid(100L), "Materials.Antimatter fluid"),
                    nn(Materials.SpaceTime.getMolten(144L), "molten SpaceTime"))
                .fluidOutputs(BTSRecipeGuard.fluid(SLFluids.positronicTengamSlurry, 1_000))
                .duration(400)
                .eut(TierEU.RECIPE_UXV)
                .addTo(multiblockChemicalReactorRecipes));
    }

    private static <T> T nn(T value, String what) {
        return BTSRecipeGuard.nn(value, what);
    }

    public static void registerNuclearFuelRecipes() {
        BTSRecipeGuard.recipe(
            "C-04",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.req(OrePrefixes.dust, Materials.Lithium, 2L))
                .circuit(1)
                .fluidInputs(BTSRecipeGuard.fluid(GTPPFluids.BoricAcid, 2_000), Materials.Water.getFluid(1_000))
                .fluidOutputs(BTSRecipeGuard.fluid(BTSFluidsPropellant.chemicalShim, 2_000))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_HV)
                .addTo(multiblockChemicalReactorRecipes));
    }
}
