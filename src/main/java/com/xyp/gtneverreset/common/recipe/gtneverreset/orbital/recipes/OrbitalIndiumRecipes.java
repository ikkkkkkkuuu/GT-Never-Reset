package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.recipes;

import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.GalenaDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IndiumConcentrate;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IndiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.LeadDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.LeadZincSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PurifiedGalena;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PurifiedSphalerite;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.ElectrolyzerNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.LargeChemicalReactor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SphaleriteDust;

import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog;
import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog.StepRef;

import gregtech.api.enums.Mods;
import gregtech.api.util.GTUtility.ItemId;
import gregtech.common.items.CombType;
import gregtech.loaders.misc.GTBees;

/** Native indium extraction from mineral dusts, including optional honeycomb processing. */
public final class OrbitalIndiumRecipes {

    public static void registerRecipeChains(OrbitalRecipeCatalog catalog) {
        // 1. Leach the native purified ores; replace both ore forms with full mineral dusts in the startup cache.
        StepRef leaching = catalog.markRecipeWithSubstitutedInputs(
            LargeChemicalReactor,
            new ItemId[] { PurifiedGalena, PurifiedSphalerite },
            new ItemId[] { GalenaDust, SphaleriteDust },
            IndiumConcentrate,
            8);
        StepRef recovery = catalog.markRecipe(ElectrolyzerNonCell, LeadZincSolution, LeadDust, -1);

        // 2. Baseline: use the full-dust reduction, then recover every lead-zinc solution coproduct.
        var sphalerite = catalog.registerChain(
            "indium",
            SphaleriteDust,
            new Object[] { IndiumDust, LeadDust },
            new Object[] {},
            leaching,
            catalog.markRecipe(LargeChemicalReactor, IndiumConcentrate, IndiumDust, 9),
            recovery);

        if (Mods.Forestry.isModLoaded() && GTBees.combs != null) sphalerite.requireCircuit(1);
        catalog.setExistingEntriesKeyOutputs("indium", new Object[] { IndiumDust });
    }

    public static void registerCombRecipeChains(OrbitalRecipeCatalog catalog) {
        if (!Mods.Forestry.isModLoaded() || GTBees.combs == null) return;
        ItemId indiumComb = ItemId.create(GTBees.combs.getStackForType(CombType.INDIUM, 1));
        catalog.registerChain(
            "honeycomb",
            SphaleriteDust,
            new Object[] { IndiumDust, LeadDust },
            new Object[] {},
            catalog.markRecipeWithSubstitutedInputs(
                LargeChemicalReactor,
                new ItemId[] { PurifiedGalena, PurifiedSphalerite },
                new ItemId[] { GalenaDust, SphaleriteDust },
                IndiumConcentrate,
                8),
            catalog.markRecipe(LargeChemicalReactor, new Object[] { IndiumConcentrate, indiumComb }, IndiumDust, 3),
            catalog.markRecipe(ElectrolyzerNonCell, LeadZincSolution, LeadDust, -1));
        catalog.setExistingEntriesKeyOutputs("honeycomb", new Object[] { IndiumDust });
    }
}
