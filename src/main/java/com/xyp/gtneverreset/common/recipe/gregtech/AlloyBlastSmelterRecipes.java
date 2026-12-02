package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.alloyBlastSmelterRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLGlass;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.SLBlocks;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLFluids;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import bartworks.common.loaders.ItemRegistry;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.TierEU;

public final class AlloyBlastSmelterRecipes {

    private AlloyBlastSmelterRecipes() {}

    public static void registerBeyondTheStarsRecipes() {
        BTSRecipeGuard.recipe(
            "SL-V02",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(BTSRecipeGuard.nn(ItemRegistry.bw_realglas, "BartWorks glass"), 4, 9))
                .fluidInputs(BTSRecipeGuard.fluid(SLFluids.magnetarMatter, 144))
                .itemOutputs(SLBlocks.glass(BlockSLGlass.MAGNETAR_UXV, 4))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_UXV)
                .addTo(alloyBlastSmelterRecipes));
    }
}
