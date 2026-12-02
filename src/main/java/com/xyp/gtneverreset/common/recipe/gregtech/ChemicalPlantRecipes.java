package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.chemicalPlantRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;
import static gregtech.api.util.GTRecipeBuilder.TICKS;
import static gregtech.api.util.GTRecipeConstants.CHEMPLANT_CASING_TIER;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluidsProcess;
import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluidsPropellant;
import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSWaterGrade;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsPropellant;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import bartworks.system.material.Werkstoff;
import goodgenerator.items.GGMaterial;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.util.GTModHandler;
import gtPlusPlus.core.fluids.GTPPFluids;
import gtPlusPlus.core.material.nuclear.MaterialsFluorides;

public final class ChemicalPlantRecipes {

    private static final int BULK = 8;
    private static final int BULK_LITRES = 1_000 * BULK;
    private static final int NAQ_FUEL_PER_RUNG = 500;
    private static final int OXIDISER_PER_RUNG = 1_000;
    private static final int PROPELLANT_PER_CYCLE = 250;
    private static final int SLURRY_PER_DUST = 250;

    private ChemicalPlantRecipes() {}

    public static void registerNuclearFuelRecipes() {
        BTSRecipeGuard.recipe(
            "F-04",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(BTSItemsFuel.ionExchangeResin, 1))
                .circuit(1)
                .fluidInputs(BTSRecipeGuard.fluid(BTSFluidsProcess.pregnantLeachSolution, 8_000))
                .itemOutputs(new ItemStack(BTSItemsFuel.ionExchangeResin, 1))
                .outputChances(9_000)
                .fluidOutputs(
                    BTSRecipeGuard.fluid(BTSFluidsProcess.clarifiedUranylLiquor, 6_000),
                    BTSRecipeGuard.fluid(BTSFluidsProcess.raffinate, 2_000))
                .metadata(CHEMPLANT_CASING_TIER, 2)
                .duration(30 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(chemicalPlantRecipes));

        BTSRecipeGuard.recipe(
            "F-05a",
            () -> GTValues.RA.stdBuilder()
                .circuit(3)
                .fluidInputs(
                    BTSRecipeGuard.fluid(GTPPFluids.Butanol, 3_000),
                    Materials.PhosphoricAcid.getFluid(1_000),
                    BTSRecipeGuard.fluid(GTPPFluids.Kerosene, 4_000))
                .fluidOutputs(BTSRecipeGuard.fluid(BTSFluidsProcess.tbpSolvent, 8_000), Materials.Water.getFluid(1_000))
                .metadata(CHEMPLANT_CASING_TIER, 2)
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(chemicalPlantRecipes));

        BTSRecipeGuard.recipe(
            "F-05",
            () -> GTValues.RA.stdBuilder()
                .circuit(1)
                .fluidInputs(
                    BTSRecipeGuard.fluid(BTSFluidsProcess.clarifiedUranylLiquor, 6_000),
                    BTSRecipeGuard.fluid(BTSFluidsProcess.tbpSolvent, 2_000))
                .fluidOutputs(
                    BTSRecipeGuard.fluid(BTSFluidsProcess.loadedOrganic, 4_000),
                    BTSRecipeGuard.fluid(BTSFluidsProcess.raffinate, 2_000))
                .metadata(CHEMPLANT_CASING_TIER, 3)
                .duration(25 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(chemicalPlantRecipes));

        BTSRecipeGuard.recipe(
            "F-06",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.req(OrePrefixes.dust, Materials.SodaAsh, 4L))
                .circuit(2)
                .fluidInputs(
                    BTSRecipeGuard.fluid(BTSFluidsProcess.loadedOrganic, 4_000),
                    Materials.Water.getFluid(2_000))
                .fluidOutputs(
                    BTSRecipeGuard.fluid(BTSFluidsProcess.uranylStripLiquor, 3_000),
                    BTSRecipeGuard.fluid(BTSFluidsProcess.tbpSolvent, 1_800))
                .metadata(CHEMPLANT_CASING_TIER, 3)
                .duration(25 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(chemicalPlantRecipes));

        BTSRecipeGuard.recipe(
            "F-09",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(BTSItemsFuel.yellowcake, 4))
                .circuit(1)
                .fluidInputs(Materials.HydrofluoricAcid.getFluid(4_000), Materials.Hydrogen.getGas(1_000))
                .fluidOutputs(
                    MaterialsFluorides.URANIUM_TETRAFLUORIDE.getFluidStack(6_000),
                    Materials.Steam.getGas(2_000))
                .metadata(CHEMPLANT_CASING_TIER, 3)
                .duration(25 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(chemicalPlantRecipes));

        BTSRecipeGuard.recipe(
            "F-10",
            () -> GTValues.RA.stdBuilder()
                .circuit(2)
                .fluidInputs(
                    MaterialsFluorides.URANIUM_TETRAFLUORIDE.getFluidStack(6_000),
                    Materials.Fluorine.getGas(2_000))
                .fluidOutputs(MaterialsFluorides.URANIUM_HEXAFLUORIDE.getFluidStack(6_000))
                .metadata(CHEMPLANT_CASING_TIER, 3)
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(chemicalPlantRecipes));

        for (int grade = BTSWaterGrade.MAX_GRADE; grade >= BTSWaterGrade.DISTILLED; grade--) {
            final int rung = grade;
            final FluidStack water = BTSWaterGrade.fluidFor(grade, 2_000);

            if (water == null) continue;

            BTSRecipeGuard.recipe(
                "F-12 rung " + rung,
                () -> GTValues.RA.stdBuilder()
                    .circuit(1)
                    .fluidInputs(
                        BTSRecipeGuard.fluid(BTSFluidsProcess.enrichedUF6, 1_000),
                        Materials.Hydrogen.getGas(2_000),
                        water)
                    .itemOutputs(new ItemStack(BTSItemsFuel.ceramicUO2Powder, BTSWaterGrade.powderFor(rung)))
                    .fluidOutputs(Materials.HydrofluoricAcid.getFluid(4_000))
                    .metadata(CHEMPLANT_CASING_TIER, 3)
                    .duration(30 * SECONDS)
                    .eut(TierEU.RECIPE_IV)
                    .addTo(chemicalPlantRecipes));
        }

        for (int grade = BTSWaterGrade.MAX_GRADE; grade >= BTSWaterGrade.DISTILLED; grade--) {
            final int rung = grade;
            final FluidStack water = BTSWaterGrade.fluidFor(grade, 4_000);

            if (water == null) continue;

            BTSRecipeGuard.recipe(
                "F-20 rung " + rung,
                () -> GTValues.RA.stdBuilder()
                    .circuit(1)
                    .fluidInputs(
                        BTSRecipeGuard.fluid(BTSFluidsProcess.depletedUF6, 2_000),
                        Materials.Hydrogen.getGas(4_000),
                        water)
                    .itemOutputs(new ItemStack(BTSItemsFuel.depletedUO2Powder, gradedOutput(rung, 8)))
                    .metadata(CHEMPLANT_CASING_TIER, 3)
                    .duration(18 * SECONDS)
                    .eut(TierEU.RECIPE_IV)
                    .addTo(chemicalPlantRecipes));
        }

        BTSRecipeGuard.recipe(
            "oxidiserBlend",
            () -> GTValues.RA.stdBuilder()
                .circuit(1)
                .fluidInputs(Materials.NitricAcid.getFluid(2_000), Materials.DinitrogenTetroxide.getGas(1_000))
                .fluidOutputs(BTSRecipeGuard.fluid(BTSFluidsPropellant.oxidiserBlend, 3_000))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .metadata(CHEMPLANT_CASING_TIER, 2)
                .addTo(chemicalPlantRecipes));

        BTSRecipeGuard.recipe(
            "oxidiserBlend (2)",
            () -> GTValues.RA.stdBuilder()
                .circuit(1)
                .fluidInputs(
                    Materials.NitricAcid.getFluid(2_000),
                    BTSRecipeGuard.fluid(GTPPFluids.NitrogenTetroxide, 1_000))
                .fluidOutputs(BTSRecipeGuard.fluid(BTSFluidsPropellant.oxidiserBlend, 3_000))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .metadata(CHEMPLANT_CASING_TIER, 2)
                .addTo(chemicalPlantRecipes));

        slurry(BTSItemsPropellant.ultrafineAluminium, BTSFluidsPropellant.metalSlurryAluminium, TierEU.RECIPE_EV);
        slurry(BTSItemsPropellant.ultrafineAdamantium, BTSFluidsPropellant.metalSlurryAdamantium, TierEU.RECIPE_LuV);

        slurry(BTSItemsPropellant.ultrafineInfinity, BTSFluidsPropellant.metalSlurryInfinity, TierEU.RECIPE_UHV);

        blendLow(
            GGMaterial.lightNaquadahFuel,
            BTSFluidsPropellant.metalSlurryAluminium,
            2,
            BTSFluids.naqPropellantT1,
            TierEU.RECIPE_LuV);
        blendLow(
            GGMaterial.naquadahBasedFuelMkI,
            BTSFluidsPropellant.metalSlurryAluminium,
            8,
            BTSFluids.naqPropellantT2,
            TierEU.RECIPE_ZPM);

        blendLow(
            GGMaterial.naquadahBasedFuelMkIII,
            BTSFluidsPropellant.metalSlurryAdamantium,
            4,
            BTSFluids.naqPropellantT3,
            TierEU.RECIPE_UV);

        final FluidStack coolant = GTModHandler.getIC2Coolant(BULK_LITRES);
        if (coolant == null) return;

        BTSRecipeGuard.recipe(
            "C-02",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.req(OrePrefixes.dust, Materials.Lapis, BULK))
                .circuit(11)
                .fluidInputs(
                    GTModHandler.getDistilledWater(BULK_LITRES),
                    BTSRecipeGuard.fluid(BTSFluidsPropellant.chemicalShim, 200))
                .fluidOutputs(coolant)
                .duration(1_024 * TICKS)
                .eut(TierEU.RECIPE_EV)
                .metadata(CHEMPLANT_CASING_TIER, 2)
                .addTo(chemicalPlantRecipes));
    }

    private static int gradedOutput(int grade, int baseAtGradeOne) {
        return baseAtGradeOne * BTSWaterGrade.yieldMilli(grade) / 1000;
    }

    private static void slurry(Item powder, Fluid out, long tier) {
        BTSRecipeGuard.recipe(
            "P-02 " + (out == null ? "null" : out.getName()),
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(powder, 1))
                .fluidInputs(BTSRecipeGuard.fluid(GTPPFluids.Kerosene, 1_000))
                .fluidOutputs(BTSRecipeGuard.fluid(out, 2_000))
                .duration(20 * SECONDS)
                .eut(tier)
                .metadata(CHEMPLANT_CASING_TIER, 2)
                .addTo(chemicalPlantRecipes));
    }

    private static void blendLow(Werkstoff fuel, Fluid slurry, int dustEquivalent, Fluid out, long tier) {
        BTSRecipeGuard.recipe(
            "P-03 low " + (out == null ? "null" : out.getName()),
            () -> GTValues.RA.stdBuilder()
                .circuit(5)
                .fluidInputs(
                    fuel.getFluidOrGas(NAQ_FUEL_PER_RUNG),
                    BTSRecipeGuard.fluid(BTSFluidsPropellant.oxidiserBlend, OXIDISER_PER_RUNG),
                    BTSRecipeGuard.fluid(slurry, dustEquivalent * SLURRY_PER_DUST))
                .fluidOutputs(BTSRecipeGuard.fluid(out, PROPELLANT_PER_CYCLE))
                .duration(30 * SECONDS)
                .eut(tier)
                .metadata(CHEMPLANT_CASING_TIER, 3)
                .addTo(chemicalPlantRecipes));
    }
}
