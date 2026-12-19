package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.recipes;

import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.ChronicSingularity;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.EternalSingularity;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.EternityDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.EternityMolten;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.MagMatterRound;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PhononCrystalSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PhononMedium;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PhononicSeedCrystal;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.AlloyBlastSmelter;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.ArcFurnace;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Autoclave;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.BlastFurnace;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.QuantumForceTransformer;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.scriptedStep;

import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog;

import goodgenerator.items.GGMaterial;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.Mods;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTRecipeConstants;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;

/** Native advanced-material chains; all balancing and QFT expectation calculations happen during cache loading. */
public final class OrbitalAdvancedMaterialRecipes {

    public static void registerRecipeChains(OrbitalRecipeCatalog catalog) {
        // Main trunk: grow seeds and close the solution return before producing the transfer medium.
        var crystalSolution = catalog.markRecipeSequence(
            Autoclave,
            MagMatterRound,
            PhononCrystalSolution,
            catalog.markRecipe(Autoclave, MagMatterRound, PhononicSeedCrystal, -1),
            catalog.markRecipe(
                BlastFurnace,
                new Object[] { PhononicSeedCrystal, EternityDust },
                PhononCrystalSolution,
                2));
        catalog.registerChain(
            "phonon_medium",
            MagMatterRound,
            new Object[] { PhononMedium },
            crystalSolution,
            catalog.markRecipe(AlloyBlastSmelter, PhononCrystalSolution, PhononMedium, 5));
        catalog.setExistingEntriesKeyOutputs("phonon_medium", new Object[] { PhononMedium });

        // Main trunk: arc-furnace preparation followed by the expected QFT coproducts.
        if (!Mods.EternalSingularity.isModLoaded() || EternalSingularity == null || ChronicSingularity == null) return;
        catalog.registerChain(
            "eternity",
            EternalSingularity,
            new Object[] { EternityMolten },
            scriptedStep(
                catalog,
                ArcFurnace,
                EternalSingularity,
                ChronicSingularity,
                GTValues.RA.stdBuilder()
                    .itemInputs(EternalSingularity.getItemStack(1))
                    .itemOutputs(ChronicSingularity.getItemStack(1))
                    .fluidInputs(Materials.Eternity.getMolten(144))
                    .fluidOutputs(Materials.Infinity.getMolten(576))
                    .duration(10 * GTRecipeBuilder.SECONDS)
                    .eut(TierEU.RECIPE_UMV)),
            scriptedStep(
                catalog,
                QuantumForceTransformer,
                ChronicSingularity,
                EternityMolten,
                GTValues.RA.stdBuilder()
                    .itemInputs(ChronicSingularity.getItemStack(1), ItemList.EnergisedTesseract.get(1))
                    .itemOutputs(GGMaterial.shirabon.get(OrePrefixes.dust, 64), ItemList.Timepiece.get(1))
                    .fluidInputs(Materials.PrimordialMatter.getFluid(1152))
                    .fluidOutputs(Materials.Eternity.getMolten(9216), Materials.Time.getMolten(18432))
                    .metadata(GTRecipeConstants.QFT_CATALYST, GregtechItemList.TemporalHarmonyCatalyst.get(0))
                    .metadata(GTRecipeConstants.QFT_FOCUS_TIER, 4)
                    .duration(20 * GTRecipeBuilder.SECONDS)
                    .eut(TierEU.RECIPE_UMV)));
        catalog.setExistingEntriesKeyOutputs("eternity", new Object[] { EternityMolten });
    }
}
