package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.recipes;

import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CrackedRadox;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.DilutedXenoxene;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.FermentedBacterialSludge;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.HeavyRadox;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.LightRadox;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Mutagen;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RadoxGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RadoxPolymerMolten;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RawRadox;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.CentrifugeNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.DistillationTower;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Distillery;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.IndustrialCokeOven;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.LargeChemicalReactor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.OilCracker;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SuperHeavyRadox;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SuperLightRadox;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Xenoxene;

import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog;

/** Xenoxene fractionation and four independent fraction routes through molten Radox polymer. */
public final class OrbitalRadoxRecipes {

    public static void registerRecipeChains(OrbitalRecipeCatalog catalog) {
        // Close the native return once: superlight -> cracked -> gas + light -> returned superlight.
        var recoveredGas = catalog.markRecipeSequence(
            OilCracker,
            SuperLightRadox,
            RadoxGas,
            catalog.markRecipe(OilCracker, SuperLightRadox, CrackedRadox, 24),
            catalog.markRecipe(DistillationTower, CrackedRadox, RadoxGas, -1),
            catalog.markRecipe(OilCracker, LightRadox, SuperLightRadox, 24));

        var heavyCracking = catalog.markRecipe(OilCracker, HeavyRadox, LightRadox, 24);
        var lightCracking = catalog.markRecipe(OilCracker, LightRadox, SuperLightRadox, 24);
        var polymerization = catalog.markRecipe(LargeChemicalReactor, RadoxGas, RadoxPolymerMolten, 2);

        catalog.registerChain(
            "super_light_radox",
            SuperLightRadox,
            new Object[] { RadoxPolymerMolten },
            new Object[] {},
            recoveredGas,
            polymerization);

        // Main line: xenoxene -> coke -> raw Radox distillation -> xenoxene recovery.
        // Cancel the recovered xenoxene against the input; retain every fraction and native coproduct.
        var coproduct = Mutagen == null ? FermentedBacterialSludge : Mutagen;
        var fractionation = catalog.registerChain(
            "xenoxene",
            Xenoxene,
            new Object[] { SuperHeavyRadox, HeavyRadox, LightRadox, SuperLightRadox },
            new Object[] { SuperHeavyRadox, HeavyRadox, LightRadox, SuperLightRadox, coproduct },
            catalog.markRecipe(IndustrialCokeOven, Xenoxene, RawRadox, 24),
            catalog.markRecipe(DistillationTower, RawRadox, DilutedXenoxene, -1),
            catalog.markRecipe(DistillationTower, DilutedXenoxene, Xenoxene, -1));
        fractionation.setDisplayOutputs(SuperHeavyRadox, HeavyRadox, LightRadox, SuperLightRadox);
        // Without Gendustry the native tower returns sludge, but cannot distill it to mutagen.
        if (Mutagen != null) fractionation.includeDecompositionStep(Distillery, FermentedBacterialSludge, Mutagen, 3);

        // Superheavy fraction: centrifuge -> heavy -> light -> closed return -> polymer.
        catalog.registerChain(
            "super_heavy_radox",
            SuperHeavyRadox,
            new Object[] { RadoxPolymerMolten },
            new Object[] {},
            catalog.markRecipe(CentrifugeNonCell, SuperHeavyRadox, HeavyRadox, -1),
            heavyCracking,
            lightCracking,
            recoveredGas,
            polymerization);

        // Heavy fraction: heavy -> light -> closed return -> polymer.
        catalog.registerChain(
            "heavy_radox",
            HeavyRadox,
            new Object[] { RadoxPolymerMolten },
            new Object[] {},
            heavyCracking,
            lightCracking,
            recoveredGas,
            polymerization);

        // Light fraction: light -> closed return -> polymer.
        catalog.registerChain(
            "light_radox",
            LightRadox,
            new Object[] { RadoxPolymerMolten },
            new Object[] {},
            lightCracking,
            recoveredGas,
            polymerization);

        catalog.setExistingEntriesKeyOutputs(
            "xenoxene",
            new Object[] { SuperHeavyRadox, HeavyRadox, LightRadox, SuperLightRadox, coproduct });
    }
}
