package com.xyp.gtneverreset.common.recipe.gtneverreset;

import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;

import com.xyp.gtneverreset.common.fluid.beyondthestars.SLFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLQuasarFluids;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLQuasarItems;
import com.xyp.gtneverreset.common.recipe.KerrRecipeMaps;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeBuilder;

public final class QuasarDensityRecipes {

    /** Quasar Seed / Superdense refinery: the linked KEE's minimum mass (quasar-p4.md §6.3). */
    public static final double DENSITY_P4_MIN_MASS = 256.0;
    /** Superdense refinery: the KEE's quasar link sigma it needs (R.3). */
    public static final double SUPERDENSE_MIN_SIGMA = 1.0;

    /** DENSITY recipes that need M >= 256 SM (SL-Q09, SL-Q23): the Hosts unit's validateRecipe reads these. */
    private static final Set<GTRecipe> DENSITY_256 = Collections.newSetFromMap(new IdentityHashMap<>());
    /** DENSITY recipes that also need the KEE's quasar link at sigma >= 1 (SL-Q23). */
    private static final Set<GTRecipe> DENSITY_LINK = Collections.newSetFromMap(new IdentityHashMap<>());

    private QuasarDensityRecipes() {}

    public static void register() {
        DENSITY_256.clear();
        DENSITY_LINK.clear();
        // SL-Q09 Quasar Seed: KEE T2 at M >= 256 SM (Hosts unit, validateRecipe); costs the KEE's hole nothing (Q-5).
        BTSRecipeGuard.recipe("SL-Q09", () -> {
            final Collection<GTRecipe> made = added(
                GTValues.RA.stdBuilder()
                    .itemInputs(BTSRecipeGuard.nn(ItemList.Black_Hole_Opener.get(4), "Black Hole Seed"))
                    .fluidInputs(
                        BTSRecipeGuard.fluid(SLFluids.hyperdenseStellarMixture, 64_000),
                        BTSRecipeGuard.fluid(SLFluids.magnetarMatter, 1_440))
                    .itemOutputs(BTSRecipeGuard.stack(SLQuasarItems.quasarSeed, 1))
                    .duration(1_200 * SECONDS)
                    .eut(TierEU.RECIPE_UXV),
                KerrRecipeMaps.DENSITY);
            DENSITY_256.addAll(made);
        });

        // SL-Q23 Superdense Ergomatter, refined 8 : 1 ("compacted and refined", R.3, Q-14): KEE T2, M >= 256 SM and
        // the KEE's quasar link at sigma >= 1. No item in the card; the DENSITY map needs one item input, so a
        // programmed circuit 8 (not consumed) carries it.
        BTSRecipeGuard.recipe("SL-Q23", () -> {
            final Collection<GTRecipe> made = added(
                GTValues.RA.stdBuilder()
                    .circuit(8)
                    .fluidInputs(
                        BTSRecipeGuard.fluid(SLQuasarFluids.ergomatter, 4_000),
                        BTSRecipeGuard.nn(Materials.SpaceTime.getMolten(1_440), "molten SpaceTime"))
                    .fluidOutputs(BTSRecipeGuard.fluid(SLQuasarFluids.superdenseErgomatter, 500))
                    .duration(600 * SECONDS)
                    .eut(TierEU.RECIPE_UXV),
                KerrRecipeMaps.DENSITY);
            DENSITY_256.addAll(made);
            DENSITY_LINK.addAll(made);
        });
    }

    /**
     * The linked KEE's minimum mass for a DENSITY recipe (256 SM for SL-Q09 / SL-Q23), or 0 for one with no P4 gate
     * (SL-K05 keeps the module's own 128 SM rule). For the Hosts unit's {@code validateRecipe}.
     */
    public static double densityMinMass(GTRecipe recipe) {
        return recipe != null && DENSITY_256.contains(recipe) ? DENSITY_P4_MIN_MASS : 0.0;
    }

    /** True if a DENSITY recipe also needs the KEE's quasar link at sigma >= {@link #SUPERDENSE_MIN_SIGMA} (SL-Q23). */
    public static boolean densityNeedsLink(GTRecipe recipe) {
        return recipe != null && DENSITY_LINK.contains(recipe);
    }

    /** {@code builder.addTo(map)}, throwing if GT kept nothing (so the guard counts a skip). */
    private static Collection<GTRecipe> added(GTRecipeBuilder builder, RecipeMap<?> map) {
        final Collection<GTRecipe> recipes = builder.addTo(map);
        if (recipes == null || recipes.isEmpty()) {
            throw new IllegalStateException("GT rejected the recipe for " + map.unlocalizedName);
        }
        return recipes;
    }
}
