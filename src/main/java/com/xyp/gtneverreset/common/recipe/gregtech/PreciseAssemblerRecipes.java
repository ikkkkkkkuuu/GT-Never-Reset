package com.xyp.gtneverreset.common.recipe.gregtech;

import static goodgenerator.api.recipe.GoodGeneratorRecipeMaps.preciseAssemblerRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;
import static gregtech.api.util.GTRecipeConstants.PRECISE_ASSEMBLER_CASING_TIER;

import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;

public final class PreciseAssemblerRecipes {

    private static final int GRADE_NAQ = 4;

    private PreciseAssemblerRecipes() {}

    public static void registerNuclearFuelRecipes() {
        BTSRecipeGuard.recipe(
            "F-23",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    new ItemStack(BTSItemsFuel.naqBondedPellet, 4),
                    new ItemStack(BTSItemsFuel.claddingTube, 1),
                    new ItemStack(BTSItemsFuel.rodHardwareSet, 1))
                .circuit(GRADE_NAQ)
                .fluidInputs(Materials.Helium.getGas(100))
                .itemOutputs(new ItemStack(BTSItems.fuelRodNaqBonded, 1))
                .metadata(PRECISE_ASSEMBLER_CASING_TIER, 2)
                .duration(30 * SECONDS)
                .eut(TierEU.RECIPE_UV)
                .addTo(preciseAssemblerRecipes));
    }
}
