package com.xyp.gtneverreset.common.recipe.gregtech;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidRegistry;

import com.xyp.gtneverreset.common.block.blocks.BlockLineModule;
import com.xyp.gtneverreset.loader.BlockLoader;

import gregtech.api.enums.ItemList;
import gregtech.api.enums.TierEU;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipeBuilder;

public final class ChemicalPlantRecipes {

    private ChemicalPlantRecipes() {}

    public static void register() {
        GTRecipeBuilder.builder()
            .itemInputs(
                new ItemStack(BlockLoader.lineModule),
                ItemList.OilCracker.get(64),
                ItemList.Distillation_Tower.get(64))
            .fluidInputs(
                FluidRegistry.getFluidStack("glue", 32_000),
                FluidRegistry.getFluidStack("highoctanegasoline", 128_000))
            .itemOutputs(new ItemStack(BlockLoader.lineModule, 1, BlockLineModule.moduleMeta(2, 1)))
            .specialValue(5)
            .duration(2400)
            .eut(TierEU.RECIPE_LuV)
            .addTo(RecipeMaps.chemicalPlantRecipes);
    }
}
