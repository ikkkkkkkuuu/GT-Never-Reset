package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.fluidSolidifierRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;

import com.xyp.gtneverreset.common.fluid.beyondthestars.SLRealityFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluids;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLP5Items;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsPropellant;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.TierEU;
import gregtech.api.recipe.RecipeMaps;

public final class FluidSolidifierRecipes {

    private FluidSolidifierRecipes() {}

    public static void registerNuclearFuelRecipes() {
        cartridge(BTSFluids.naqPropellantT1, BTSItemsPropellant.propellantCartridge1);
        cartridge(BTSFluids.naqPropellantT2, BTSItemsPropellant.propellantCartridge2);

        cartridge(BTSFluids.naqPropellantT3, BTSItemsPropellant.propellantCartridge3);
        cartridge(BTSFluids.naqPropellantT4, BTSItemsPropellant.propellantCartridge4);

        cartridge(BTSFluids.naqPropellantT5, BTSItemsPropellant.propellantCartridge5);
        cartridge(BTSFluids.naqPropellantT6, BTSItemsPropellant.propellantCartridge6);
    }

    private static void cartridge(Fluid propellant, Item cartridge) {
        BTSRecipeGuard.recipe(
            "P-04 " + Item.itemRegistry.getNameForObject(cartridge),
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.nn(ItemList.Shape_Mold_Ball.get(0), "ItemList.Shape_Mold_Ball"))
                .fluidInputs(BTSRecipeGuard.fluid(propellant, 1_000))
                .itemOutputs(new ItemStack(cartridge, 1))
                .duration(10 * SECONDS)
                .eut(TierEU.RECIPE_LuV)
                .addTo(fluidSolidifierRecipes));
    }

    public static void registerAttractorDarkMatter() {
        BTSRecipeGuard.recipe(
            "SL-M01",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(ItemList.Shape_Mold_Plate.get(0))
                .fluidInputs(BTSRecipeGuard.fluid(SLRealityFluids.darkMatter, 144))
                .itemOutputs(BTSRecipeGuard.stack(SLP5Items.attractorDarkMatterPlate, 1))
                .duration(10 * SECONDS)
                .eut(TierEU.RECIPE_UXV)
                .addTo(RecipeMaps.fluidSolidifierRecipes));
    }
}
