package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.fluidExtractionRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import gregtech.api.enums.TierEU;
import gregtech.api.util.GTRecipeBuilder;
import gtPlusPlus.core.fluids.GTPPFluids;

public final class FluidExtractionRecipes {

    private FluidExtractionRecipes() {}

    public static void register() {
        if (!GTNRItemList.RocketFuelLeaf.hasBeenSet()) return;
        GTRecipeBuilder.builder()
            .itemInputs(GTNRItemList.RocketFuelLeaf.get(1))
            .fluidOutputs(new FluidStack(GTPPFluids.RP1RocketFuel, 100))
            .duration(2 * SECONDS)
            .eut(TierEU.RECIPE_HV / 2)
            .addTo(fluidExtractionRecipes);
    }
}
