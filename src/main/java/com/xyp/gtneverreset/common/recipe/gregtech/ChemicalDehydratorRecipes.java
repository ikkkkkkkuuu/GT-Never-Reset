package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.chemicalDehydratorRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluidsProcess;
import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSWaterGrade;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import goodgenerator.items.GGMaterial;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;

public final class ChemicalDehydratorRecipes {

    private ChemicalDehydratorRecipes() {}

    public static void registerNuclearFuelRecipes() {
        BTSRecipeGuard.recipe(
            "F-02b",
            () -> GTValues.RA.stdBuilder()
                .circuit(1)
                .fluidInputs(BTSRecipeGuard.fluid(BTSFluidsProcess.uraniniteFlotationFroth, 8_000))
                .itemOutputs(
                    new ItemStack(BTSItemsFuel.uraniniteConcentrate, 12),
                    new ItemStack(BTSItemsFuel.flotationTailings, 4),
                    new ItemStack(BTSItemsFuel.gangueDust, 2))
                .fluidOutputs(Materials.Water.getFluid(3_000))
                .duration(25 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(chemicalDehydratorRecipes));

        BTSRecipeGuard.recipe(
            "F-08",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(BTSItemsFuel.ammoniumDiuranate, 6))
                .circuit(1)
                .itemOutputs(new ItemStack(BTSItemsFuel.yellowcake, 4))
                .fluidOutputs(Materials.Ammonia.getGas(500))
                .duration(30 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(chemicalDehydratorRecipes));

        BTSRecipeGuard.recipe(
            "F-15b",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(BTSItemsFuel.grinderSludge, 8))
                .circuit(1)
                .itemOutputs(new ItemStack(BTSItemsFuel.ceramicUO2Powder, 4))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(chemicalDehydratorRecipes));

        for (int grade = BTSWaterGrade.MAX_GRADE; grade >= BTSWaterGrade.DISTILLED; grade--) {
            final int rung = grade;
            final FluidStack water = BTSWaterGrade.fluidFor(grade, 2_000);
            if (water == null) continue;

            BTSRecipeGuard.recipe(
                "F-21a rung " + rung,
                () -> GTValues.RA.stdBuilder()
                    .itemInputs(
                        BTSRecipeGuard
                            .nn(GGMaterial.thoriumOxalate.get(OrePrefixes.dust, 8), "GGMaterial.thoriumOxalate"))
                    .circuit(1)
                    .fluidInputs(water)
                    .itemOutputs(new ItemStack(BTSItemsFuel.thoriumDioxidePowder, gradedOutput(rung, 6)))
                    .fluidOutputs(Materials.CarbonDioxide.getGas(2_000))
                    .duration(25 * SECONDS)
                    .eut(TierEU.RECIPE_IV)
                    .addTo(chemicalDehydratorRecipes));
        }
    }

    private static int gradedOutput(int grade, int baseAtGradeOne) {
        return baseAtGradeOne * BTSWaterGrade.yieldMilli(grade) / 1000;
    }
}
