package com.xyp.gtneverreset.common.recipe.gtneverreset;

import static gregtech.api.util.GTRecipeBuilder.INGOTS;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.common.recipe.NuclearFuelRecipeMaps;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;

public final class FuelFabricationHallRecipes {

    private static final int GRADE_MOX = 2;
    private static final int GRADE_THORIUM = 3;
    private static final int GRADE_URANIUM = 1;

    private FuelFabricationHallRecipes() {}

    public static void registerNuclearFuelRecipes() {
        loadRod(BTSItems.uraniumFuelPellet, BTSItems.fuelRodUranium, GRADE_URANIUM);
        loadRod(BTSItems.moxFuelPellet, BTSItems.fuelRodMox, GRADE_MOX);

        loadRod(BTSItemsFuel.thoriumBondedPellet, BTSItems.fuelRodThoriumBonded, GRADE_THORIUM);

        bundle(BTSItems.fuelRodUranium, BTSItems.fuelAssemblyUranium, GRADE_URANIUM);
        bundle(BTSItems.fuelRodMox, BTSItems.fuelAssemblyMox, GRADE_MOX);

        bundle(BTSItems.fuelRodThoriumBonded, BTSItems.fuelAssemblyThoriumBonded, GRADE_THORIUM);
    }

    private static void loadRod(Item pellet, Item rod, int gradeCircuit) {
        BTSRecipeGuard.recipe(
            "F-17 " + Item.itemRegistry.getNameForObject(rod),
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    new ItemStack(pellet, 4),
                    new ItemStack(BTSItemsFuel.claddingTube, 1),
                    new ItemStack(BTSItemsFuel.rodHardwareSet, 1))
                .circuit(gradeCircuit)
                .fluidInputs(Materials.Helium.getGas(100))
                .itemOutputs(new ItemStack(rod, 1))
                .duration(12 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(NuclearFuelRecipeMaps.FABRICATION));
    }

    private static void bundle(Item rod, Item assembly, int gradeCircuit) {
        BTSRecipeGuard.recipe(
            "F-18 " + Item.itemRegistry.getNameForObject(assembly),
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    new ItemStack(rod, 3),
                    new ItemStack(BTSItemsFuel.gridSpacer, 2),
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.Iridium, 1L))
                .circuit(gradeCircuit)
                .fluidInputs(Materials.Platinum.getMolten(2 * INGOTS))
                .itemOutputs(new ItemStack(assembly, 1))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(NuclearFuelRecipeMaps.FABRICATION));
    }
}
