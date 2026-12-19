package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.recipes;

import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CalciteDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CalciumChlorideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CalciumTungstateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.HydrochloricAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IronTungstateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.LithiumTungstateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.ManganeseTungstateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Autoclave;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.BlastFurnace;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.LargeChemicalReactor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SodiumTungstate;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.TungstenTrioxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.TungsticAcidDust;

import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog;

/** LuV mineral processing; alternative sources and consecutive stages share one material chain. */
public final class OrbitalTungstenRecipes {

    public static void registerRecipeChains(OrbitalRecipeCatalog catalog) {
        // 1. Final stage: acidify scheelite, then dehydrate tungstic acid to tungsten trioxide.
        catalog.registerChain(
            "tungsten",
            CalciumTungstateDust,
            new Object[] { TungstenTrioxideDust },
            new Object[] {},
            catalog.markRecipe(LargeChemicalReactor, CalciumTungstateDust, TungsticAcidDust, -1),
            catalog.markRecipe(BlastFurnace, TungsticAcidDust, TungstenTrioxideDust, -1));

        // 2. Alternative mineral entries: preprocess each complete line through scheelite to tungsten trioxide.
        var lithiumTungstate = catalog.registerAlternativeChain(
            "tungsten",
            LithiumTungstateDust,
            new Object[] { TungstenTrioxideDust },
            new Object[] {},
            catalog.markRecipe(Autoclave, LithiumTungstateDust, SodiumTungstate, -1),
            catalog.markRecipe(LargeChemicalReactor, SodiumTungstate, CalciumTungstateDust, -1),
            catalog.markRecipe(LargeChemicalReactor, CalciumTungstateDust, TungsticAcidDust, -1),
            catalog.markRecipe(BlastFurnace, TungsticAcidDust, TungstenTrioxideDust, -1));
        lithiumTungstate.includeSynthesisStep(
            LargeChemicalReactor,
            CalciumChlorideDust,
            new Object[] { CalciteDust, HydrochloricAcid },
            -1);
        var manganeseTungstate = catalog.registerAlternativeChain(
            "tungsten",
            ManganeseTungstateDust,
            new Object[] { TungstenTrioxideDust },
            new Object[] {},
            catalog.markRecipe(Autoclave, ManganeseTungstateDust, SodiumTungstate, -1),
            catalog.markRecipe(LargeChemicalReactor, SodiumTungstate, CalciumTungstateDust, -1),
            catalog.markRecipe(LargeChemicalReactor, CalciumTungstateDust, TungsticAcidDust, -1),
            catalog.markRecipe(BlastFurnace, TungsticAcidDust, TungstenTrioxideDust, -1));
        manganeseTungstate.includeSynthesisStep(
            LargeChemicalReactor,
            CalciumChlorideDust,
            new Object[] { CalciteDust, HydrochloricAcid },
            -1);
        var ironTungstate = catalog.registerAlternativeChain(
            "tungsten",
            IronTungstateDust,
            new Object[] { TungstenTrioxideDust },
            new Object[] {},
            catalog.markRecipe(Autoclave, IronTungstateDust, SodiumTungstate, -1),
            catalog.markRecipe(LargeChemicalReactor, SodiumTungstate, CalciumTungstateDust, -1),
            catalog.markRecipe(LargeChemicalReactor, CalciumTungstateDust, TungsticAcidDust, -1),
            catalog.markRecipe(BlastFurnace, TungsticAcidDust, TungstenTrioxideDust, -1));
        ironTungstate.includeSynthesisStep(
            LargeChemicalReactor,
            CalciumChlorideDust,
            new Object[] { CalciteDust, HydrochloricAcid },
            -1);

        // 3. Cancel returned calcium chloride first; any remaining calcite input uses calcium, carbon and oxygen.
        catalog.includeSynthesisPath(CalciteDust);
        catalog.includeDecompositionPath(CalciumChlorideDust);
    }
}
