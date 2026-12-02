package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.quantumForceTransformerRecipes;
import static gregtech.api.util.GTRecipeBuilder.INGOTS;
import static gregtech.api.util.GTRecipeBuilder.MINUTES;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;
import static gregtech.api.util.GTRecipeConstants.QFT_CATALYST;
import static gregtech.api.util.GTRecipeConstants.QFT_FOCUS_TIER;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;

import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluidsProcess;
import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluidsPropellant;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import bartworks.system.material.Werkstoff;
import goodgenerator.items.GGMaterial;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;

public final class QuantumForceTransformerRecipes {

    private static final int NAQ_FUEL_PER_RUNG = 500;
    private static final int OXIDISER_PER_RUNG = 1_000;
    private static final int PROPELLANT_PER_CYCLE = 250;
    private static final int QFT_FOCUS_ONLY_OUTPUT = 1;
    private static final int SLURRY_PER_DUST = 250;

    private QuantumForceTransformerRecipes() {}

    public static void registerNuclearFuelRecipes() {
        BTSRecipeGuard.recipe(
            "F-22",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    new ItemStack(BTSItemsFuel.sinteredPellet, 8),
                    BTSRecipeGuard.req(OrePrefixes.dust, Materials.NaquadahEnriched, 4L),
                    BTSRecipeGuard.req(OrePrefixes.dust, Materials.Uranium235, 2L))
                .fluidInputs(
                    BTSRecipeGuard.fluid(BTSFluidsProcess.highlyEnrichedUF6, 200),
                    Materials.Naquadah.getMolten(2 * INGOTS))
                .itemOutputs(new ItemStack(BTSItemsFuel.naqBondedPellet, 8))
                .circuit(QFT_FOCUS_ONLY_OUTPUT)
                .metadata(
                    QFT_CATALYST,
                    BTSRecipeGuard.nn(
                        GregtechItemList.AdvancedNaquadahCatalyst.get(0),
                        "GregtechItemList.AdvancedNaquadahCatalyst"))
                .metadata(QFT_FOCUS_TIER, 2)
                .duration(1 * MINUTES)
                .eut(TierEU.RECIPE_UHV)
                .addTo(quantumForceTransformerRecipes));

        blendHigh(
            GGMaterial.naquadahBasedFuelMkIV,
            BTSFluidsPropellant.metalSlurryAdamantium,
            8,
            BTSFluids.naqPropellantT4,
            TierEU.RECIPE_UHV);
        blendHigh(
            GGMaterial.naquadahBasedFuelMkV,
            BTSFluidsPropellant.metalSlurryInfinity,
            2,
            BTSFluids.naqPropellantT5,
            TierEU.RECIPE_UEV);

        blendHigh(
            GGMaterial.naquadahBasedFuelMkVI,
            BTSFluidsPropellant.metalSlurryInfinity,
            4,
            BTSFluids.naqPropellantT6,
            TierEU.RECIPE_UIV);
    }

    private static void blendHigh(Werkstoff fuel, Fluid slurry, int dustEquivalent, Fluid out, long tier) {
        BTSRecipeGuard.recipe(
            "P-03 high " + (out == null ? "null" : out.getName()),
            () -> GTValues.RA.stdBuilder()
                .circuit(QFT_FOCUS_ONLY_OUTPUT)
                .fluidInputs(
                    fuel.getFluidOrGas(NAQ_FUEL_PER_RUNG),
                    BTSRecipeGuard.fluid(BTSFluidsPropellant.oxidiserBlend, OXIDISER_PER_RUNG),
                    BTSRecipeGuard.fluid(slurry, dustEquivalent * SLURRY_PER_DUST))
                .fluidOutputs(BTSRecipeGuard.fluid(out, PROPELLANT_PER_CYCLE))
                .duration(30 * SECONDS)
                .eut(tier)
                .metadata(
                    QFT_CATALYST,
                    BTSRecipeGuard
                        .nn(GregtechItemList.SimpleNaquadahCatalyst.get(0), "GregtechItemList.SimpleNaquadahCatalyst"))
                .metadata(QFT_FOCUS_TIER, 1)
                .addTo(quantumForceTransformerRecipes));
    }
}
