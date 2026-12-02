package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.fluidExtractionRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;

import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluids;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsPropellant;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.TierEU;

public final class FluidExtractionRecipes {

    private FluidExtractionRecipes() {}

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
            "P-04 empty " + (propellant == null ? "null" : propellant.getName()),
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(cartridge, 1))
                .fluidOutputs(BTSRecipeGuard.fluid(propellant, 1_000))
                .duration(10 * SECONDS)
                .eut(TierEU.RECIPE_LuV)
                .addTo(fluidExtractionRecipes));
    }
}
