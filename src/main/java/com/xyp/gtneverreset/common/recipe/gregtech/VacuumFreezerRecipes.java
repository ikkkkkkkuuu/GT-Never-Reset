package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.vacuumFreezerRecipes;
import static gregtech.api.util.GTRecipeBuilder.TICKS;

import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.fluid.beyondthestars.SLFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluidsPropellant;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;
import gtnhlanth.common.register.WerkstoffMaterialPool;

public final class VacuumFreezerRecipes {

    private VacuumFreezerRecipes() {}

    public static void registerBeyondTheStarsRecipes() {
        // SL-S02 Antipolarization Agent: field-cooling locks the reversed domains. 10 s at UXV.
        BTSRecipeGuard.recipe(
            "SL-S02",
            () -> GTValues.RA.stdBuilder()
                .fluidInputs(
                    BTSRecipeGuard.fluid(SLFluids.positronicTengamSlurry, 1_000),
                    nn(Materials.SuperCoolant.getFluid(2_000L), "Materials.SuperCoolant fluid"))
                .fluidOutputs(BTSRecipeGuard.fluid(SLFluids.antipolarizationAgent, 1_000))
                .duration(200)
                .eut(TierEU.RECIPE_UXV)
                .addTo(vacuumFreezerRecipes));
    }

    private static <T> T nn(T value, String what) {
        return BTSRecipeGuard.nn(value, what);
    }

    private static final int BULK = 8;
    private static final int BULK_LITRES = 1_000 * BULK;

    public static void registerNuclearFuelRecipes() {
        final FluidStack hot = WerkstoffMaterialPool.HotSuperCoolant.getFluidOrGas(BULK_LITRES);
        if (hot == null) return;

        BTSRecipeGuard.recipe(
            "C-03",
            () -> GTValues.RA.stdBuilder()
                .fluidInputs(hot, BTSRecipeGuard.fluid(BTSFluidsPropellant.chemicalShim, 400))
                .fluidOutputs(Materials.SuperCoolant.getFluid(BULK_LITRES))
                .duration(800 * TICKS)
                .eut(TierEU.RECIPE_IV)
                .addTo(vacuumFreezerRecipes));
    }
}
