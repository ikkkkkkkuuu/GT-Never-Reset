package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import java.util.function.Supplier;

import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.fluid.beyondthestars.HomogenyFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLCondensates;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLQuasarFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLRealityFluids;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;
import gregtech.api.util.GTRecipe;
import tectech.recipe.TecTechRecipeMaps;

public final class CondensateGeneratorRecipes {

    private CondensateGeneratorRecipes() {}

    public static void registerQuasarRecipes() {
        generator(
            "SL-B10",
            SLCondensates.entangledStarMatter,
            () -> Materials.RawStarMatter.getFluid(1_000L),
            30,
            TierEU.RECIPE_UIV);
        generator(
            "SL-B11",
            SLCondensates.entangledExcitedPlasma,
            () -> BTSRecipeGuard.fluid(SLFluids.excitedStellarPlasma, 1_000),
            60,
            TierEU.RECIPE_UMV);
        generator(
            "SL-B12",
            SLCondensates.entangledHyperdense,
            () -> BTSRecipeGuard.fluid(SLFluids.hyperdenseStellarMixture, 1_000),
            90,
            TierEU.RECIPE_UMV);
        generator(
            "SL-B13",
            SLCondensates.entangledWhiteDwarf,
            () -> Materials.WhiteDwarfMatter.getMolten(144L),
            120,
            TierEU.RECIPE_UXV);
        generator(
            "SL-B14",
            SLCondensates.entangledBlackDwarf,
            () -> Materials.BlackDwarfMatter.getMolten(144L),
            150,
            TierEU.RECIPE_UXV);
        generator(
            "SL-B15",
            SLCondensates.entangledAgent,
            () -> BTSRecipeGuard.fluid(SLFluids.antipolarizationAgent, 1_000),
            60,
            TierEU.RECIPE_UMV);
        generator(
            "SL-B16",
            SLRealityFluids.entangledMagnetar,
            () -> BTSRecipeGuard.fluid(SLFluids.magnetarMatter, 144),
            180,
            2 * TierEU.RECIPE_UXV);
        generator(
            "SL-C02",
            SLRealityFluids.entangledErgomatter,
            () -> BTSRecipeGuard.fluid(SLQuasarFluids.ergomatter, 1_000),
            120,
            TierEU.RECIPE_UXV);
        generator(
            "SL-C03",
            SLRealityFluids.entangledSuperdense,
            () -> BTSRecipeGuard.fluid(SLQuasarFluids.superdenseErgomatter, 1_000),
            150,
            4 * TierEU.RECIPE_UXV);
    }

    private static void generator(String id, Fluid entangled, Supplier<FluidStack> source, int seconds, long eut) {
        BTSRecipeGuard.recipe(id, () -> {
            FluidStack input = BTSRecipeGuard.nn(source.get(), id + " source fluid");
            Fluid existing = condensateOf(input.getFluid());
            if (existing != null) {
                GTNeverReset.LOG.info(
                    "condensate generator already makes {} from {}",
                    existing.getName(),
                    input.getFluid()
                        .getName());
                return;
            }
            if (GTValues.RA.stdBuilder()
                .fluidInputs(input)
                .fluidOutputs(BTSRecipeGuard.fluid(entangled, input.amount))
                .duration(seconds * SECONDS)
                .eut(eut)
                .addTo(TecTechRecipeMaps.condensateGeneratorRecipes)
                .isEmpty()) {
                throw new IllegalStateException("GT rejected the condensate generator recipe");
            }
        });
    }

    /** The output of the Condensate Generator recipe whose input is {@code source}, or null. */
    static Fluid condensateOf(Fluid source) {
        if (source == null) return null;
        for (GTRecipe recipe : TecTechRecipeMaps.condensateGeneratorRecipes.getAllRecipes()) {
            if (recipe == null || recipe.mFluidInputs == null
                || recipe.mFluidInputs.length == 0
                || recipe.mFluidOutputs == null
                || recipe.mFluidOutputs.length == 0
                || recipe.mFluidInputs[0] == null
                || recipe.mFluidOutputs[0] == null) continue;
            if (recipe.mFluidInputs[0].getFluid() == source) return recipe.mFluidOutputs[0].getFluid();
        }
        return null;
    }

    public static void registerAttractorDarkMatter() {
        generator(
            "SL-C04",
            SLRealityFluids.entangledDarkMatter,
            () -> BTSRecipeGuard.fluid(SLRealityFluids.darkMatter, 144),
            180,
            TierEU.RECIPE_MAX);
    }

    public static void registerHomogenyRecipes() {
        generator(
            "SL-C01",
            HomogenyFluids.entangledDegenerate,
            () -> BTSRecipeGuard.fluid(HomogenyFluids.degenerateStellarMixture, 1_000),
            120,
            TierEU.RECIPE_UXV);
    }
}
