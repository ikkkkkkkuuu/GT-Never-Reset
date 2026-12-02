package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.vacuumFurnaceRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;
import static gregtech.api.util.GTRecipeConstants.COIL_HEAT;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;

public final class VacuumFurnaceRecipes {

    private static final int GRADE_MOX = 2;
    private static final int GRADE_THORIUM = 3;
    private static final int GRADE_URANIUM = 1;

    private VacuumFurnaceRecipes() {}

    public static void registerNuclearFuelRecipes() {
        sinter(BTSItemsFuel.greenPellet, BTSItemsFuel.sinteredPellet, GRADE_URANIUM);
        sinter(BTSItemsFuel.greenPelletMox, BTSItemsFuel.sinteredPelletMox, GRADE_MOX);

        sinter(BTSItemsFuel.greenPelletThorium, BTSItemsFuel.sinteredPelletThorium, GRADE_THORIUM);
    }

    private static void sinter(Item green, Item sintered, int gradeCircuit) {
        BTSRecipeGuard.recipe(
            "F-14 " + Item.itemRegistry.getNameForObject(sintered),
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(green, 4))
                .circuit(gradeCircuit)
                .fluidInputs(Materials.Hydrogen.getGas(1_000))
                .itemOutputs(new ItemStack(sintered, 4))
                .metadata(COIL_HEAT, 1_800)
                .duration(30 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(vacuumFurnaceRecipes));
    }
}
