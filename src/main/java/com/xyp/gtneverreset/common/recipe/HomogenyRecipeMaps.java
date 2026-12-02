package com.xyp.gtneverreset.common.recipe;

import static net.minecraft.util.StatCollector.translateToLocal;
import static net.minecraft.util.StatCollector.translateToLocalFormatted;

import java.util.Arrays;

import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBackend;
import gregtech.api.recipe.RecipeMapBuilder;

public final class HomogenyRecipeMaps {

    // #tr gtneverreset.beyond_the_stars.recipe.homogeny
    // # Homogeny
    // # zh_CN 恒星均质机
    public static final RecipeMap<RecipeMapBackend> HOMOGENY = RecipeMapBuilder
        .of("gtneverreset.beyond_the_stars.recipe.homogeny")
        .maxIO(0, 0, 3, 1)
        .minInputs(0, 1)
        .neiSpecialInfoFormatter(
            info -> Arrays.asList(
                // #tr gtneverreset.beyond_the_stars.recipe.homogeny.tier
                // # Homogeny tier %s+
                // # zh_CN 恒星均质机等级 %s+
                translateToLocalFormatted(
                    "gtneverreset.beyond_the_stars.recipe.homogeny.tier",
                    Math.max(1, info.recipe.mSpecialValue)),
                // #tr gtneverreset.beyond_the_stars.recipe.homogeny.power
                // # No overclock: EU/t x parallels
                // # zh_CN 不超频：EU/t × 并行数
                translateToLocal("gtneverreset.beyond_the_stars.recipe.homogeny.power")))
        .neiHandlerInfo(
            builder -> GTNRItemList.BeyondHomogeny.hasBeenSet()
                ? builder.setDisplayStack(GTNRItemList.BeyondHomogeny.get(1))
                : builder)
        .build();

    private HomogenyRecipeMaps() {}
}
