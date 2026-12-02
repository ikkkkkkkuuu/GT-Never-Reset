package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.formingPressRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;

public final class FormingPressRecipes {

    private static final int GRADE_MOX = 2;
    private static final int GRADE_THORIUM = 3;
    private static final int GRADE_URANIUM = 1;

    private FormingPressRecipes() {}

    public static void registerNuclearFuelRecipes() {
        pressGreenPellet(BTSItemsFuel.ceramicUO2Powder, BTSItemsFuel.greenPellet, GRADE_URANIUM);
        pressGreenPellet(BTSItemsFuel.moxPowder, BTSItemsFuel.greenPelletMox, GRADE_MOX);

        pressGreenPellet(BTSItemsFuel.thoriumUraniumOxidePowder, BTSItemsFuel.greenPelletThorium, GRADE_THORIUM);
    }

    private static void pressGreenPellet(Item powder, Item green, int gradeCircuit) {
        BTSRecipeGuard.recipe(
            "F-13 " + Item.itemRegistry.getNameForObject(green),
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(powder, 4))
                .circuit(gradeCircuit)
                .fluidInputs(Materials.Lubricant.getFluid(250))
                .itemOutputs(new ItemStack(green, 4))
                .duration(8 * SECONDS)
                .eut(TierEU.RECIPE_MV)
                .addTo(formingPressRecipes));
    }
}
