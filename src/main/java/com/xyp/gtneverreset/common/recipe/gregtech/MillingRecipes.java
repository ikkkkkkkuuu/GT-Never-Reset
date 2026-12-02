package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.millingRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsPropellant;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;

public final class MillingRecipes {

    private MillingRecipes() {}

    public static void registerNuclearFuelRecipes() {
        BTSRecipeGuard.recipe(
            "F-01",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.req(OrePrefixes.dust, Materials.Uraninite, 16L), millingBall())
                .circuit(1)
                .itemOutputs(new ItemStack(BTSItemsFuel.milledUraninite, 16))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_HV)
                .addTo(millingRecipes));

        BTSRecipeGuard.recipe(
            "milledUraninite",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.req(OrePrefixes.dust, Materials.Pitchblende, 12L), millingBall())
                .circuit(2)
                .itemOutputs(new ItemStack(BTSItemsFuel.milledUraninite, 16))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_HV)
                .addTo(millingRecipes));

        BTSRecipeGuard.recipe(
            "F-19",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    new ItemStack(BTSItemsFuel.plutoniumDioxide, 2),
                    new ItemStack(BTSItemsFuel.depletedUO2Powder, 30),
                    millingBall())
                .itemOutputs(new ItemStack(BTSItemsFuel.moxPowder, 32))
                .duration(30 * SECONDS)
                .eut(TierEU.RECIPE_LuV)
                .addTo(millingRecipes));

        BTSRecipeGuard.recipe(
            "F-21b",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    new ItemStack(BTSItemsFuel.thoriumDioxidePowder, 30),
                    new ItemStack(BTSItemsFuel.ceramicUO2Powder, 2),
                    millingBall())
                .itemOutputs(new ItemStack(BTSItemsFuel.thoriumUraniumOxidePowder, 32))
                .duration(30 * SECONDS)
                .eut(TierEU.RECIPE_LuV)
                .addTo(millingRecipes));

        mill(Materials.Aluminium, BTSItemsPropellant.ultrafineAluminium, TierEU.RECIPE_EV);
        mill(Materials.Adamantium, BTSItemsPropellant.ultrafineAdamantium, TierEU.RECIPE_LuV);

        mill(Materials.Infinity, BTSItemsPropellant.ultrafineInfinity, TierEU.RECIPE_UHV);
    }

    // The recipe selects the medium at stack size zero. The milling-ball hatch supplies its durability.
    private static ItemStack millingBall() {
        return BTSRecipeGuard.nn(GregtechItemList.Milling_Ball_Alumina.get(0), "GregtechItemList.Milling_Ball_Alumina");
    }

    private static void mill(Materials metal, Item powder, long tier) {
        BTSRecipeGuard.recipe(
            "P-01 " + Item.itemRegistry.getNameForObject(powder),
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.req(OrePrefixes.dust, metal, 8L), millingBall())
                .itemOutputs(new ItemStack(powder, 1))
                .duration(30 * SECONDS)
                .eut(tier)
                .addTo(millingRecipes));
    }
}
