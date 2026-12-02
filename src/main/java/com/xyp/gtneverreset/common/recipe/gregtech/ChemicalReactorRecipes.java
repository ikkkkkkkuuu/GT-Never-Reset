package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.util.GTRecipeBuilder.INGOTS;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;
import static gregtech.api.util.GTRecipeConstants.UniversalChemical;

import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluidsProcess;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import bartworks.system.material.WerkstoffLoader;
import goodgenerator.items.GGMaterial;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;

public final class ChemicalReactorRecipes {

    private ChemicalReactorRecipes() {}

    public static void registerNuclearFuelRecipes() {
        BTSRecipeGuard.recipe(
            "ionExchangeResin",
            () -> GTValues.RA.stdBuilder()
                .circuit(6)
                .fluidInputs(Materials.Polystyrene.getMolten(2 * INGOTS), Materials.Ammonia.getGas(1_000))
                .itemOutputs(new ItemStack(BTSItemsFuel.ionExchangeResin, 4))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_HV)
                .addTo(UniversalChemical));

        BTSRecipeGuard.recipe(
            "F-07",
            () -> GTValues.RA.stdBuilder()
                .circuit(1)
                .fluidInputs(
                    BTSRecipeGuard.fluid(BTSFluidsProcess.uranylStripLiquor, 3_000),
                    Materials.Ammonia.getGas(1_000))
                .itemOutputs(new ItemStack(BTSItemsFuel.ammoniumDiuranate, 6))
                .fluidOutputs(BTSRecipeGuard.fluid(BTSFluidsProcess.ammoniumSulfateLiquor, 1_000))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_HV)
                .addTo(UniversalChemical));

        BTSRecipeGuard.recipe(
            "R-04",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(BTSItemsFuel.claddingHull, 4))
                .circuit(1)
                .fluidInputs(Materials.HydrofluoricAcid.getFluid(1_000))
                .itemOutputs(
                    BTSRecipeGuard.nn(GGMaterial.zircaloy4.get(OrePrefixes.ingot, 1), "GGMaterial.zircaloy4"),
                    WerkstoffLoader.getCorrespondingItemStack(OrePrefixes.dust, WerkstoffLoader.Zirconium, 1))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(UniversalChemical));
    }
}
