package com.xyp.gtneverreset.common.recipe.gtneverreset;

import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalLineCompiler;

import gregtech.api.enums.GTValues;
import gregtech.api.util.GTRecipeConstants;

public final class OrbitalLineRecipes {

    private OrbitalLineRecipes() {}

    public static void register() {
        // Only resolved multi-step batches have a full list of native machine requirements.
        for (var batch : GTNRRecipeMaps.PLATINUM_PROCESSING.getAllRecipes()) {
            var stages = batch.getMetadata(PlatinumProcessingRecipes.STAGES);
            if (stages == null) continue;
            // GTRecipe.copy() discards the source metadata, including the machines required to run the line.
            var line = GTValues.RA.stdBuilder()
                .itemInputsUnified(batch.mInputs)
                .itemOutputs(batch.mOutputs)
                .fluidInputs(batch.mFluidInputs)
                .fluidOutputs(batch.mFluidOutputs)
                .duration(batch.mDuration)
                .eut(batch.mEUt)
                .recipeCategory(GTNRRecipeMaps.ORBITAL_LINE_CATEGORIES.forLine(stages.title()))
                .metadata(PlatinumProcessingRecipes.STAGES, stages);
            int heat = batch.getMetadataOrDefault(GTRecipeConstants.COIL_HEAT, 0);
            if (heat > 0) line.metadata(GTRecipeConstants.COIL_HEAT, heat)
                .specialValue(heat);
            line.addTo(GTNRRecipeMaps.ORBITAL_LINES);
        }
        OrbitalLineCompiler.register();
    }
}
