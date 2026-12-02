package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.centrifugeRecipes;
import static gregtech.api.util.GTRecipeBuilder.MINUTES;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import java.util.function.Supplier;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;

public final class CentrifugeRecipes {

    private CentrifugeRecipes() {}

    public static void registerNuclearFuelRecipes() {
        crudeCentrifuge(
            BTSItems.depletedFuelAssemblyUranium,
            1 * MINUTES,
            TierEU.RECIPE_EV,
            () -> new ItemStack[] { BTSRecipeGuard.req(OrePrefixes.dust, Materials.Uranium, 4L),
                BTSRecipeGuard.req(OrePrefixes.dustSmall, Materials.Plutonium, 2L),
                BTSRecipeGuard.req(OrePrefixes.dust, Materials.Lead, 1L),
                BTSRecipeGuard.req(OrePrefixes.foil, Materials.Platinum, 2L) },
            new int[] { 10_000, 10_000, 10_000, 5_000 });
        crudeCentrifuge(
            BTSItems.depletedFuelAssemblyMox,
            1 * MINUTES,
            TierEU.RECIPE_EV,
            () -> new ItemStack[] { BTSRecipeGuard.req(OrePrefixes.dust, Materials.Uranium, 3L),
                BTSRecipeGuard.req(OrePrefixes.dustSmall, Materials.Plutonium, 3L),
                BTSRecipeGuard.req(OrePrefixes.dust, Materials.Lead, 2L),
                BTSRecipeGuard.req(OrePrefixes.foil, Materials.Platinum, 2L) },
            new int[] { 10_000, 10_000, 10_000, 5_000 });

        crudeCentrifuge(
            BTSItems.depletedFuelAssemblyThoriumBonded,
            1 * MINUTES,
            TierEU.RECIPE_IV,
            () -> new ItemStack[] { BTSRecipeGuard.req(OrePrefixes.dust, Materials.Uranium, 4L),
                BTSRecipeGuard.req(OrePrefixes.dust, Materials.Thorium, 4L),
                BTSRecipeGuard.req(OrePrefixes.dustSmall, Materials.Plutonium, 2L),
                BTSRecipeGuard.req(OrePrefixes.dust, Materials.Lead, 2L) },
            new int[] { 10_000, 10_000, 10_000, 10_000 });
        crudeCentrifuge(
            BTSItems.depletedFuelAssemblyNaqBonded,
            1 * MINUTES,
            TierEU.RECIPE_LuV,
            () -> new ItemStack[] { BTSRecipeGuard.req(OrePrefixes.dust, Materials.Uranium, 4L),
                BTSRecipeGuard.req(OrePrefixes.dust, Materials.Naquadah, 4L),
                BTSRecipeGuard.req(OrePrefixes.dustSmall, Materials.Plutonium, 3L),
                BTSRecipeGuard.req(OrePrefixes.dust, Materials.Lead, 2L) },
            new int[] { 10_000, 10_000, 10_000, 10_000 });

        crudeCentrifuge(
            BTSItems.depletedFuelRodUranium,
            20 * SECONDS,
            TierEU.RECIPE_EV,
            () -> new ItemStack[] { BTSRecipeGuard.req(OrePrefixes.dust, Materials.Uranium, 1L),
                BTSRecipeGuard.req(OrePrefixes.dustSmall, Materials.Plutonium, 1L),
                BTSRecipeGuard.req(OrePrefixes.dustSmall, Materials.Lead, 1L),
                BTSRecipeGuard.req(OrePrefixes.foil, Materials.Platinum, 1L) },
            new int[] { 10_000, 6_700, 10_000, 5_000 });
        crudeCentrifuge(
            BTSItems.depletedFuelRodMox,
            20 * SECONDS,
            TierEU.RECIPE_EV,
            () -> new ItemStack[] { BTSRecipeGuard.req(OrePrefixes.dust, Materials.Uranium, 1L),
                BTSRecipeGuard.req(OrePrefixes.dustSmall, Materials.Plutonium, 1L),
                BTSRecipeGuard.req(OrePrefixes.dustSmall, Materials.Lead, 2L),
                BTSRecipeGuard.req(OrePrefixes.foil, Materials.Platinum, 1L) },
            new int[] { 10_000, 10_000, 10_000, 5_000 });

        crudeCentrifuge(
            BTSItems.depletedFuelRodThoriumBonded,
            20 * SECONDS,
            TierEU.RECIPE_IV,
            () -> new ItemStack[] { BTSRecipeGuard.req(OrePrefixes.dust, Materials.Uranium, 1L),
                BTSRecipeGuard.req(OrePrefixes.dust, Materials.Thorium, 1L),
                BTSRecipeGuard.req(OrePrefixes.dustSmall, Materials.Plutonium, 1L),
                BTSRecipeGuard.req(OrePrefixes.dustSmall, Materials.Lead, 2L) },
            new int[] { 10_000, 10_000, 6_700, 10_000 });
        crudeCentrifuge(
            BTSItems.depletedFuelRodNaqBonded,
            20 * SECONDS,
            TierEU.RECIPE_LuV,
            () -> new ItemStack[] { BTSRecipeGuard.req(OrePrefixes.dust, Materials.Uranium, 1L),
                BTSRecipeGuard.req(OrePrefixes.dust, Materials.Naquadah, 1L),
                BTSRecipeGuard.req(OrePrefixes.dustSmall, Materials.Plutonium, 1L),
                BTSRecipeGuard.req(OrePrefixes.dustSmall, Materials.Lead, 2L) },
            new int[] { 10_000, 10_000, 10_000, 10_000 });

        BTSRecipeGuard.recipe(
            "dust-Stone",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(BTSItemsFuel.gangueDust, 8))
                .circuit(1)
                .itemOutputs(
                    BTSRecipeGuard.req(OrePrefixes.dust, Materials.Stone, 4L),
                    BTSRecipeGuard.req(OrePrefixes.dust, Materials.Calcite, 1L))
                .duration(15 * SECONDS)
                .eut(TierEU.RECIPE_MV)
                .addTo(centrifugeRecipes));

        BTSRecipeGuard.recipe(
            "dust-Stone (2)",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(BTSItemsFuel.flotationTailings, 8))
                .circuit(1)
                .itemOutputs(
                    BTSRecipeGuard.req(OrePrefixes.dust, Materials.Stone, 4L),
                    BTSRecipeGuard.req(OrePrefixes.dust, Materials.Uraninite, 2L))
                .outputChances(10_000, 3_300)
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_HV)
                .addTo(centrifugeRecipes));

        BTSRecipeGuard.recipe(
            "dust-Gypsum",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(BTSItemsFuel.leachResidue, 4))
                .circuit(1)
                .itemOutputs(
                    BTSRecipeGuard.req(OrePrefixes.dust, Materials.Gypsum, 2L),
                    BTSRecipeGuard.req(OrePrefixes.dust, Materials.Silicon, 1L))
                .duration(15 * SECONDS)
                .eut(TierEU.RECIPE_MV)
                .addTo(centrifugeRecipes));
    }

    private static void crudeCentrifuge(Item depleted, int duration, long eut, Supplier<ItemStack[]> outputs,
        int[] chances) {
        BTSRecipeGuard.recipe(
            "crude centrifuge " + Item.itemRegistry.getNameForObject(depleted),
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(depleted, 1))
                .itemOutputs(outputs.get())
                .outputChances(chances)
                .duration(duration)
                .eut(eut)
                .addTo(centrifugeRecipes));
    }
}
