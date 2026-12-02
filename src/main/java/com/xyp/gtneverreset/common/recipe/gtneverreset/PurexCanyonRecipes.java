package com.xyp.gtneverreset.common.recipe.gtneverreset;

import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import java.util.function.Supplier;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluidsProcess;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.common.recipe.NuclearFuelRecipeMaps;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;

public final class PurexCanyonRecipes {

    private static final int PUREX_COOLED = 1;
    private static final int PUREX_PARTITION = 3;
    private static final int PUREX_RUSH = 2;

    private PurexCanyonRecipes() {}

    public static void registerNuclearFuelRecipes() {
        chopLeach(BTSItemsFuel.cooledAssemblyUranium, 6_000, 4_000, 2, () -> null);
        chopLeach(
            BTSItemsFuel.cooledAssemblyMox,
            6_000,
            4_000,
            2,
            () -> new ItemStack(BTSItemsFuel.plutoniumDioxide, 1));

        chopLeach(
            BTSItemsFuel.cooledAssemblyThoriumBonded,
            6_000,
            4_000,
            2,
            () -> BTSRecipeGuard.req(OrePrefixes.dust, Materials.Thorium, 2L));
        chopLeach(
            BTSItemsFuel.cooledAssemblyNaqBonded,
            6_000,
            4_000,
            2,
            () -> BTSRecipeGuard.req(OrePrefixes.dust, Materials.Naquadah, 2L));

        chopLeach(BTSItemsFuel.cooledRodUranium, 2_000, 1_400, 1, () -> null);
        chopLeach(
            BTSItemsFuel.cooledRodMox,
            2_000,
            1_400,
            1,
            () -> BTSRecipeGuard.req(OrePrefixes.dustSmall, Materials.Plutonium, 1L));

        chopLeach(
            BTSItemsFuel.cooledRodThoriumBonded,
            2_000,
            1_400,
            1,
            () -> BTSRecipeGuard.req(OrePrefixes.dust, Materials.Thorium, 1L));
        chopLeach(
            BTSItemsFuel.cooledRodNaqBonded,
            2_000,
            1_400,
            1,
            () -> BTSRecipeGuard.req(OrePrefixes.dust, Materials.Naquadah, 1L));

        rushLeach(BTSItems.depletedFuelAssemblyUranium, 4, 1, 2, 6_000, 2_000);
        rushLeach(BTSItems.depletedFuelAssemblyMox, 4, 1, 2, 6_000, 2_000);

        rushLeach(BTSItems.depletedFuelAssemblyThoriumBonded, 4, 1, 2, 6_000, 2_000);
        rushLeach(BTSItems.depletedFuelAssemblyNaqBonded, 4, 1, 2, 6_000, 2_000);

        rushLeach(BTSItems.depletedFuelRodUranium, 1, 1, 1, 2_000, 700);
        rushLeach(BTSItems.depletedFuelRodMox, 1, 1, 1, 2_000, 700);

        rushLeach(BTSItems.depletedFuelRodThoriumBonded, 1, 1, 1, 2_000, 700);
        rushLeach(BTSItems.depletedFuelRodNaqBonded, 1, 1, 1, 2_000, 700);

        BTSRecipeGuard.recipe(
            "R-03",
            () -> GTValues.RA.stdBuilder()
                .circuit(PUREX_PARTITION)
                .fluidInputs(
                    BTSRecipeGuard.fluid(BTSFluidsProcess.dissolverLiquor, 6_000),
                    BTSRecipeGuard.fluid(BTSFluidsProcess.tbpSolvent, 2_000))
                .itemOutputs(
                    new ItemStack(BTSItemsFuel.ceramicUO2Powder, 4),
                    new ItemStack(BTSItemsFuel.plutoniumDioxide, 1),
                    BTSRecipeGuard.req(OrePrefixes.dust, Materials.Lead, 1L))
                .fluidOutputs(BTSRecipeGuard.fluid(BTSFluids.nuclearWasteWater, 2_000))
                .duration(40 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(NuclearFuelRecipeMaps.PUREX));
    }

    private static void chopLeach(Item cooled, int liquor, int nitric, int hulls, Supplier<ItemStack> gradeReturn) {
        BTSRecipeGuard.recipe("R-02 " + Item.itemRegistry.getNameForObject(cooled), () -> {
            ItemStack returnedMaterial = gradeReturn.get();
            ItemStack cladding = new ItemStack(BTSItemsFuel.claddingHull, hulls);
            ItemStack[] outputs = returnedMaterial == null ? new ItemStack[] { cladding }
                : new ItemStack[] { cladding, returnedMaterial };
            GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(cooled, 1))
                .circuit(PUREX_COOLED)
                .fluidInputs(Materials.NitricAcid.getFluid(nitric))
                .itemOutputs(outputs)
                .fluidOutputs(BTSRecipeGuard.fluid(BTSFluidsProcess.dissolverLiquor, liquor))
                .duration(40 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(NuclearFuelRecipeMaps.PUREX);
        });
    }

    private static void rushLeach(Item depleted, int powder, int lead, int hulls, int nitric, int wasteWater) {
        BTSRecipeGuard.recipe(
            "R-02h " + Item.itemRegistry.getNameForObject(depleted),
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(depleted, 1))
                .circuit(PUREX_RUSH)
                .fluidInputs(Materials.NitricAcid.getFluid(nitric))
                .itemOutputs(
                    new ItemStack(BTSItemsFuel.ceramicUO2Powder, powder),
                    BTSRecipeGuard.req(OrePrefixes.dust, Materials.Lead, lead),
                    new ItemStack(BTSItemsFuel.claddingHull, hulls))
                .fluidOutputs(BTSRecipeGuard.fluid(BTSFluids.nuclearWasteWater, wasteWater))
                .duration(30 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(NuclearFuelRecipeMaps.PUREX));
    }
}
