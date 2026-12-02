package com.xyp.gtneverreset.common.recipe.gtneverreset;

import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.SLBlocks;
import com.xyp.gtneverreset.common.fluid.beyondthestars.HomogenyFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLQuasarFluids;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLP5Items;
import com.xyp.gtneverreset.common.recipe.KerrRecipeMaps;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;

public final class KerrDensificationRecipes {

    private KerrDensificationRecipes() {}

    public static void register() {
        // SL-K05 Hyperdense Stellar Mixture: Eye T3's raw plasma, finished in a 128+ SM hole.
        BTSRecipeGuard.recipe(
            "SL-K05",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.req(OrePrefixes.bolt, Materials.Neutronium, 64L))
                .fluidInputs(
                    BTSRecipeGuard.fluid(SLFluids.rawHyperdensePlasma, 10_000),
                    molten(Materials.SpaceTime, 288))
                .fluidOutputs(BTSRecipeGuard.fluid(SLFluids.hyperdenseStellarMixture, 1_000))
                .duration(400)
                .eut(TierEU.RECIPE_UMV)
                .addTo(KerrRecipeMaps.DENSITY));
    }

    private static FluidStack molten(Materials material, int litres) {
        return BTSRecipeGuard.nn(material.getMolten(litres), "molten " + material);
    }

    private static final int PELLETS_PER_CRAFT = 16;

    public static void registerAttractorPellets() {
        BTSRecipeGuard.recipe(
            "SL-F01",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(SLBlocks.casing(BlockSLCasing.CASIMIR, 2))
                .fluidInputs(
                    BTSRecipeGuard.fluid(SLFluids.magnetarMatter, 72),
                    BTSRecipeGuard.fluid(HomogenyFluids.degenerateStellarMixture, 1_000))
                .itemOutputs(SLP5Items.pellet(1, PELLETS_PER_CRAFT))
                .duration(30 * SECONDS)
                .eut(TierEU.RECIPE_UXV)
                .addTo(KerrRecipeMaps.DENSITY));
        BTSRecipeGuard.recipe(
            "SL-F02",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(SLP5Items.pellet(1, 4))
                .fluidInputs(BTSRecipeGuard.fluid(SLQuasarFluids.ergomatter, 1_000))
                .itemOutputs(SLP5Items.pellet(2, PELLETS_PER_CRAFT))
                .duration(30 * SECONDS)
                .eut(TierEU.RECIPE_UXV)
                .addTo(KerrRecipeMaps.DENSITY));
        BTSRecipeGuard.recipe(
            "SL-F03",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(SLP5Items.pellet(2, 4))
                .fluidInputs(BTSRecipeGuard.fluid(SLQuasarFluids.superdenseErgomatter, 144))
                .itemOutputs(SLP5Items.pellet(3, PELLETS_PER_CRAFT))
                .duration(30 * SECONDS)
                .eut(TierEU.RECIPE_UXV)
                .addTo(KerrRecipeMaps.DENSITY));
    }
}
