package com.xyp.gtneverreset.api.mixinHelper;

import gregtech.api.util.GTRecipe;

/** Tests only the first buffered candidate of a single-block query against its current inputs. */
public interface BufferedRecipeQuery {

    GTRecipe gtnr$matchBufferedRecipe();
}
