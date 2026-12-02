package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.util.GTRecipeBuilder.SECONDS;
import static gregtech.api.util.GTRecipeConstants.COIL_HEAT;
import static gtnhlanth.api.recipe.LanthanidesRecipeMaps.digesterRecipes;

import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluidsProcess;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;

public final class DigesterRecipes {

    private DigesterRecipes() {}

    public static void registerNuclearFuelRecipes() {
        BTSRecipeGuard.recipe(
            "F-03",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    new ItemStack(BTSItemsFuel.uraniniteConcentrate, 12),
                    BTSRecipeGuard.req(OrePrefixes.dust, Materials.Pyrolusite, 2L))
                .circuit(1)
                .fluidInputs(Materials.SulfuricAcid.getFluid(6_000))
                .itemOutputs(new ItemStack(BTSItemsFuel.leachResidue, 3))
                .fluidOutputs(BTSRecipeGuard.fluid(BTSFluidsProcess.pregnantLeachSolution, 8_000))
                .metadata(COIL_HEAT, 1_000)
                .duration(40 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(digesterRecipes));
    }
}
