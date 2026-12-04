package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.alloyBlastSmelterRecipes;

import com.xyp.gtneverreset.loader.MaterialLoader;

public final class AlloyBlastSmelterRecipes {

    private AlloyBlastSmelterRecipes() {}

    public static void register() {
        MixerRecipes.nitrobenzeneNitrogenBatch()
            .fluidOutputs(
                MaterialLoader.nitrobenzeneNitrogen()
                    .getMolten(576))
            .addTo(alloyBlastSmelterRecipes);
    }
}
