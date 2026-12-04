package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.enums.TierEU.RECIPE_IV;
import static gregtech.api.recipe.RecipeMaps.mixerNonCellRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.loader.MaterialLoader;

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
    }

    static GTRecipeBuilder nitrobenzeneNitrogenBatch() {
        return GTRecipeBuilder.builder()
            .itemInputs(Materials.Carbon.getDust(4))
            .fluidInputs(new FluidStack(GTPPFluids.Nitrobenzene, 500), Materials.Nitrogen.getGas(1_000))
            .duration(20 * SECONDS)
            .eut(RECIPE_IV);
    }
}
