package com.xyp.gtneverreset.common.recipe.gtneverreset;

import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.common.recipe.NuclearFuelRecipeMaps;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.GregTechAPI;
import gregtech.api.casing.Casings;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gtPlusPlus.core.material.MaterialsAlloy;

public final class SiteBatchingPlantRecipes {

    private static final int CASINGS = 8;
    private static final int POUR = 32;

    private SiteBatchingPlantRecipes() {}

    public static void registerNuclearFuelRecipes() {
        BTSRecipeGuard.recipe(
            "M-01a",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.dust, Materials.Calcite, 6L),
                    BTSRecipeGuard.req(OrePrefixes.dust, Materials.Clay, 2L),
                    BTSRecipeGuard.req(OrePrefixes.dust, Materials.Gypsum, 1L))
                .circuit(1)
                .itemOutputs(BTSRecipeGuard.req(OrePrefixes.dust, Materials.Concrete, 8L))
                .duration(16 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(NuclearFuelRecipeMaps.BATCHING));

        BTSRecipeGuard.recipe(
            "M-01b",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.dust, Materials.Concrete, 2L),
                    new ItemStack(Blocks.sand, 6),
                    new ItemStack(Blocks.gravel, 8))
                .fluidInputs(Materials.Water.getFluid(2_000))
                .itemOutputs(new ItemStack(GregTechAPI.sBlockConcretes, POUR, 8))
                .duration(8 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(NuclearFuelRecipeMaps.BATCHING));

        BTSRecipeGuard.recipe(
            "M-02a",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.Steel, 48L),
                    BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.Steel, 8L))
                .circuit(1)
                .fluidInputs(Materials.Argon.getGas(1_000))
                .itemOutputs(Casings.SolidSteelMachineCasing.toStack(CASINGS))
                .duration(12 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(NuclearFuelRecipeMaps.BATCHING));

        BTSRecipeGuard.recipe(
            "M-02b",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.StainlessSteel, 48L),
                    BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.StainlessSteel, 8L))
                .circuit(1)
                .fluidInputs(Materials.Argon.getGas(1_000))
                .itemOutputs(Casings.CleanStainlessSteelMachineCasing.toStack(CASINGS))
                .duration(12 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(NuclearFuelRecipeMaps.BATCHING));

        BTSRecipeGuard.recipe(
            "M-02c",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.Steel, 32L),
                    BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.Steel, 8L),
                    BTSRecipeGuard.req(OrePrefixes.foil, Materials.Aluminium, 16L))
                .fluidInputs(Materials.Glass.getMolten(2_304))
                .itemOutputs(Casings.FilterMachineCasing.toStack(CASINGS))
                .duration(12 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(NuclearFuelRecipeMaps.BATCHING));

        BTSRecipeGuard.recipe(
            "M-03a",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.plateDense, Materials.Lead, 48L),
                    BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.TungstenSteel, 8L))
                .circuit(1)
                .fluidInputs(Materials.Concrete.getMolten(10_368))
                .itemOutputs(Casings.RadiationProofMachineCasing.toStack(CASINGS))
                .duration(16 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(NuclearFuelRecipeMaps.BATCHING));

        BTSRecipeGuard.recipe(
            "M-03b",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.TungstenSteel, 8L),
                    new ItemStack(BTSItemsFuel.depletedUraniumIngot, 8))
                .circuit(2)
                .fluidInputs(Materials.Concrete.getMolten(1_152))
                .itemOutputs(new ItemStack(GregTechAPI.sBlockReinforced, CASINGS, 3))
                .duration(16 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(NuclearFuelRecipeMaps.BATCHING));

        BTSRecipeGuard.recipe(
            "M-03c",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.Iridium, 8L))
                .circuit(3)
                .fluidInputs(Materials.Iridium.getMolten(1_152))
                .itemOutputs(new ItemStack(GregTechAPI.sBlockReinforced, CASINGS, 1))
                .duration(16 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(NuclearFuelRecipeMaps.BATCHING));

        BTSRecipeGuard.recipe(
            "M-04",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    Casings.RadiationProofMachineCasing.toStack(CASINGS),
                    BTSRecipeGuard.nn(
                        ItemList.Radiation_Proof_Prismatic_Naquadah_Composite_Sheet.get(32L),
                        "ItemList.Radiation_Proof_Prismatic_Naquadah_Composite_Sheet"),
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.Lead, 48L))
                .fluidInputs(Materials.Europium.getMolten(5_184))
                .itemOutputs(Casings.EuropiumReinforcedRadiationProofMachineCasing.toStack(CASINGS))
                .duration(24 * SECONDS)
                .eut(TierEU.RECIPE_LuV)
                .addTo(NuclearFuelRecipeMaps.BATCHING));

        BTSRecipeGuard.recipe(
            "M-05a",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.PrismaticNaquadah, 5L),
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.NaquadahAlloy, 60L),
                    BTSRecipeGuard.req(OrePrefixes.screw, Materials.PrismaticNaquadah, 20L))
                .circuit(1)
                .fluidInputs(MaterialsAlloy.INDALLOY_140.getFluidStack(6_480))
                .itemOutputs(
                    BTSRecipeGuard
                        .nn(ItemList.RadiantNaquadahAlloyCasing.get(20L), "ItemList.RadiantNaquadahAlloyCasing"))
                .duration(4 * SECONDS)
                .eut(TierEU.RECIPE_UV)
                .addTo(NuclearFuelRecipeMaps.BATCHING));

        BTSRecipeGuard.recipe(
            "M-05b",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.PrismaticNaquadah, 8L),
                    BTSRecipeGuard.req(OrePrefixes.screw, Materials.PrismaticNaquadah, 32L))
                .circuit(2)
                .fluidInputs(Materials.NaquadahAlloy.getMolten(13_824))
                .itemOutputs(
                    BTSRecipeGuard
                        .nn(ItemList.RadiantNaquadahAlloyCasing.get(POUR), "ItemList.RadiantNaquadahAlloyCasing"))
                .duration(8 * SECONDS)
                .eut(TierEU.RECIPE_UHV)
                .addTo(NuclearFuelRecipeMaps.BATCHING));

        BTSRecipeGuard.recipe(
            "M-06",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.Magnalium, 48L),
                    BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.BlueSteel, 8L),
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.TungstenSteel, 48L))
                .fluidInputs(Materials.Argon.getGas(1_000))
                .itemOutputs(Casings.TungstensteelTurbineCasing.toStack(CASINGS))
                .duration(12 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(NuclearFuelRecipeMaps.BATCHING));
    }
}
