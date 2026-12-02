package com.xyp.gtneverreset.common.recipe;

import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBackend;
import gregtech.api.recipe.RecipeMapBuilder;

public final class NuclearFuelRecipeMaps {

    // #tr gtneverreset.recipe.cascade
    // # Cascade Hall
    // # zh_CN 离心级联厂
    public static final RecipeMap<RecipeMapBackend> CASCADE = RecipeMapBuilder.of("gtneverreset.recipe.cascade")
        .maxIO(2, 1, 2, 3)
        .minInputs(0, 1)
        .build();

    // #tr gtneverreset.recipe.fabrication
    // # Fuel Fabrication Hall
    // # zh_CN 燃料制造厂
    public static final RecipeMap<RecipeMapBackend> FABRICATION = RecipeMapBuilder.of("gtneverreset.recipe.fabrication")
        .maxIO(6, 2, 2, 1)
        .minInputs(1, 0)
        .build();

    // #tr gtneverreset.recipe.purex
    // # PUREX Canyon
    // # zh_CN PUREX 峡谷
    public static final RecipeMap<RecipeMapBackend> PUREX = RecipeMapBuilder.of("gtneverreset.recipe.purex")
        .maxIO(3, 4, 2, 3)
        .minInputs(0, 0)
        .build();

    // #tr gtneverreset.recipe.batching
    // # Site Batching Plant
    // # zh_CN 场地配料厂
    public static final RecipeMap<RecipeMapBackend> BATCHING = RecipeMapBuilder.of("gtneverreset.recipe.batching")
        .maxIO(4, 2, 2, 1)
        .minInputs(1, 0)
        .build();

    private NuclearFuelRecipeMaps() {}
}
