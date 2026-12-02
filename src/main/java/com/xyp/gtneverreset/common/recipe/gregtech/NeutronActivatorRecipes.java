package com.xyp.gtneverreset.common.recipe.gregtech;

import static goodgenerator.api.recipe.GoodGeneratorRecipeMaps.neutronActivatorRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;
import static gregtech.api.util.GTRecipeConstants.NKE_RANGE;

import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluidsProcess;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import bartworks.system.material.WerkstoffLoader;
import goodgenerator.util.MyRecipeAdder;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;

public final class NeutronActivatorRecipes {

    private NeutronActivatorRecipes() {}

    public static void registerNuclearFuelRecipes() {
        BTSRecipeGuard.recipe(
            "F-11c",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.req(OrePrefixes.dust, Materials.Calcium, 8L))
                .fluidInputs(BTSRecipeGuard.fluid(BTSFluidsProcess.depletedUF6, 5_000))
                .itemOutputs(
                    new ItemStack(BTSItemsFuel.depletedUraniumIngot, 4),
                    BTSRecipeGuard
                        .nn(WerkstoffLoader.Fluorspar.get(OrePrefixes.dust, 8), "WerkstoffLoader.Fluorspar dust"))
                .metadata(NKE_RANGE, MyRecipeAdder.computeRangeNKE(40, 20))
                .duration(40 * SECONDS)
                .eut(TierEU.RECIPE_LuV)
                .addTo(neutronActivatorRecipes));
    }
}
