package com.xyp.gtneverreset.utils.recipes;

import gregtech.api.recipe.RecipeMetadataKey;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeBuilder;

public final class RecipeConversion {

    private RecipeConversion() {}

    /** GTRecipe.copy() drops metadata. Keep the source's requirements when changing inputs or outputs. */
    public static GTRecipeBuilder copyProperties(GTRecipe original) {
        GTRecipeBuilder builder = GTRecipeBuilder.builder()
            .special(original.mSpecialItems)
            .specialValue(original.mSpecialValue)
            .duration(original.mDuration)
            .eut(original.mEUt)
            .setNEIDesc(original.getNeiDesc());
        if (original.mHidden) builder.hidden();
        if (!original.mCanBeBuffered) builder.noBuffer();
        if (original.mNeedsEmptyOutput) builder.needsEmptyOutput();
        if (original.isNBTSensitive) builder.nbtSensitive();
        for (var entry : original.getMetadataStorage()
            .getEntries()) {
            copyMetadata(builder, entry.getKey(), entry.getValue());
        }
        return builder;
    }

    private static <T> void copyMetadata(GTRecipeBuilder builder, RecipeMetadataKey<T> key, Object value) {
        builder.metadata(key, key.cast(value));
    }
}
