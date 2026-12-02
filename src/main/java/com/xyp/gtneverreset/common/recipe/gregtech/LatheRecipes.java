package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.latheRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.TierEU;

public final class LatheRecipes {

    private LatheRecipes() {}

    public static void registerNuclearFuelRecipes() {
        grind(BTSItemsFuel.sinteredPellet, BTSItems.uraniumFuelPellet);
        grind(BTSItemsFuel.sinteredPelletMox, BTSItems.moxFuelPellet);

        grind(BTSItemsFuel.sinteredPelletThorium, BTSItemsFuel.thoriumBondedPellet);
    }

    private static void grind(Item sintered, Item pellet) {
        BTSRecipeGuard.recipe(
            "F-15 " + Item.itemRegistry.getNameForObject(pellet),
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(sintered, 1))
                .itemOutputs(new ItemStack(pellet, 1), new ItemStack(BTSItemsFuel.grinderSludge, 1))
                .outputChances(10_000, 1_000)
                .duration(5 * SECONDS)
                .eut(TierEU.RECIPE_MV)
                .addTo(latheRecipes));
    }
}
