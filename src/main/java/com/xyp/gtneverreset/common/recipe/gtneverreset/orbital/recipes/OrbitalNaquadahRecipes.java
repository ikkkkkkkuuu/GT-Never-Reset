package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.recipes;

import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AdamantiumOxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.BariumSulfateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.ConcentratedEnrichedNaquadahSludgeDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.DilutedSulfuricAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.EnrichedNaquadahDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.EnrichedNaquadahIngot;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.EnrichedNaquadahOxideMixtureDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.EnrichedNaquadahRichSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.EnrichedNaquadahSulfateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.FluorineRichWasteLiquid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.FluorsparDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.GalliumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.GalliumHydroxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.HotEnrichedNaquadahIngot;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.HotNaquadriaIngot;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.HotTitaniumIngot;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.HydrochloricAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IndiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IndiumPhosphateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.LowQualityNaquadahEmulsion;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.LowQualityNaquadahSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.LowQualityNaquadriaPhosphateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.LowQualityNaquadriaSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.LowQualityNaquadriaSulfateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.MagnesiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.MagnesiumSulfateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NaquadahAdamantiumSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NaquadahDioxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NaquadahDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NaquadahOxideMixtureDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NaquadahRichSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NaquadahWasteLiquid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NaquadriaDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NaquadriaIngot;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NaquadriaOxideMixtureDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NaquadriaRichSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NaquadriaSulfateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Phenol;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.QuicklimeDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Autoclave;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.BlastFurnace;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.CentrifugeNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.DistillationTower;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.ElectrolyzerNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.LargeChemicalReactor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Macerator;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.NeutronActivator;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.VacuumFreezer;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SaltWater;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SodiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SodiumHydroxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SodiumOxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.TitaniumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.TitaniumIngot;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.TitaniumTrifluorideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.TricalciumPhosphateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.TriniumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.TriniumSulfateDust;

import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog;

/** Three naquadah processing tags, using the existing EU-powered neutron activator recipe pool. */
public final class OrbitalNaquadahRecipes {

    public static void registerRecipeChains(OrbitalRecipeCatalog catalog) {
        // 1. Prepare refining paths. Cross-line byproducts require their own processing tags.
        var enrichedSludgeRefining = catalog.markRecipeSequence(
            NeutronActivator,
            ConcentratedEnrichedNaquadahSludgeDust,
            EnrichedNaquadahDust,
            catalog
                .markRecipe(NeutronActivator, ConcentratedEnrichedNaquadahSludgeDust, EnrichedNaquadahSulfateDust, -1),
            catalog.markRecipe(BlastFurnace, EnrichedNaquadahSulfateDust, HotEnrichedNaquadahIngot, -1),
            catalog.markRecipe(VacuumFreezer, HotEnrichedNaquadahIngot, EnrichedNaquadahIngot, -1),
            catalog.markRecipe(Macerator, EnrichedNaquadahIngot, EnrichedNaquadahDust, -1));
        var lowQualitySulfateRecovery = catalog.markRecipeSequence(
            LargeChemicalReactor,
            LowQualityNaquadriaSulfateDust,
            NaquadriaDust,
            catalog.markRecipe(LargeChemicalReactor, LowQualityNaquadriaSulfateDust, LowQualityNaquadriaSolution, -1),
            catalog.markRecipe(DistillationTower, LowQualityNaquadriaSolution, NaquadriaRichSolution, -1),
            catalog.markRecipe(NeutronActivator, NaquadriaRichSolution, NaquadriaSulfateDust, -1),
            catalog.markRecipe(BlastFurnace, NaquadriaSulfateDust, HotNaquadriaIngot, -1),
            catalog.markRecipe(VacuumFreezer, HotNaquadriaIngot, NaquadriaIngot, -1),
            catalog.markRecipe(Macerator, NaquadriaIngot, NaquadriaDust, -1));

        // 2. Ordinary naquadah: stop at enriched sludge; its downstream products belong to other tags.
        catalog.registerChain(
            "naquadah",
            NaquadahOxideMixtureDust,
            new Object[] { NaquadahDust, ConcentratedEnrichedNaquadahSludgeDust },
            new Object[] { ConcentratedEnrichedNaquadahSludgeDust },
            catalog.markRecipe(BlastFurnace, NaquadahOxideMixtureDust, LowQualityNaquadahEmulsion, 1),
            catalog.markRecipe(CentrifugeNonCell, LowQualityNaquadahEmulsion, LowQualityNaquadahSolution, 1),
            catalog.markRecipe(LargeChemicalReactor, LowQualityNaquadahSolution, NaquadahAdamantiumSolution, -1),
            catalog.markRecipe(NeutronActivator, NaquadahAdamantiumSolution, NaquadahRichSolution, -1),
            catalog.markRecipe(Autoclave, NaquadahRichSolution, NaquadahDioxideDust, -1),
            catalog.markRecipe(LargeChemicalReactor, NaquadahDioxideDust, NaquadahDust, -1));

        // 3. Enriched naquadah: refine its sludge, but leave low-quality naquadria sulfate for its own tag.
        catalog.registerChain(
            "enriched_naquadah",
            EnrichedNaquadahOxideMixtureDust,
            new Object[] { EnrichedNaquadahDust, NaquadahOxideMixtureDust, LowQualityNaquadriaSulfateDust },
            new Object[] { NaquadahOxideMixtureDust, LowQualityNaquadriaSulfateDust },
            catalog
                .markRecipe(LargeChemicalReactor, EnrichedNaquadahOxideMixtureDust, EnrichedNaquadahRichSolution, -1),
            catalog.markRecipe(Autoclave, EnrichedNaquadahRichSolution, ConcentratedEnrichedNaquadahSludgeDust, -1),
            enrichedSludgeRefining);

        // 4. Naquadria loop: activate first, recover low-quality sulfate and cancel the returned rich solution.
        catalog.registerChain(
            "naquadria",
            NaquadriaOxideMixtureDust,
            new Object[] { NaquadriaDust, EnrichedNaquadahOxideMixtureDust },
            new Object[] { EnrichedNaquadahOxideMixtureDust },
            catalog.markRecipe(NeutronActivator, NaquadriaRichSolution, NaquadriaSulfateDust, -1),
            catalog.markRecipe(LargeChemicalReactor, LowQualityNaquadriaSulfateDust, LowQualityNaquadriaSolution, -1),
            catalog.markRecipe(DistillationTower, LowQualityNaquadriaSolution, NaquadriaRichSolution, -1),
            catalog.markRecipe(BlastFurnace, NaquadriaSulfateDust, HotNaquadriaIngot, -1),
            catalog.markRecipe(VacuumFreezer, HotNaquadriaIngot, NaquadriaIngot, -1),
            catalog.markRecipe(Macerator, NaquadriaIngot, NaquadriaDust, -1));

        // 5. Recover metals from intermediate materials.
        catalog.registerAlternativeChain(
            "enriched_naquadah",
            ConcentratedEnrichedNaquadahSludgeDust,
            new Object[] { EnrichedNaquadahDust, LowQualityNaquadriaSulfateDust },
            new Object[] { LowQualityNaquadriaSulfateDust },
            enrichedSludgeRefining);
        catalog.registerAlternativeChain(
            "naquadria",
            LowQualityNaquadriaSulfateDust,
            new Object[] { NaquadriaDust, EnrichedNaquadahOxideMixtureDust },
            new Object[] { EnrichedNaquadahOxideMixtureDust },
            lowQualitySulfateRecovery);

        // 6. Input branches. Returned rich solution is canceled before supplementing the phosphate demand.
        catalog.includeSynthesisStep(LargeChemicalReactor, NaquadriaRichSolution, LowQualityNaquadriaPhosphateDust, -1);
        catalog
            .includeSynthesisStep(CentrifugeNonCell, LowQualityNaquadriaPhosphateDust, NaquadriaOxideMixtureDust, -1);
        // Gallium reduction returns NaOH; cancel it against all demand before processing the remainder.
        catalog.registerDeferredReagents(SodiumHydroxideDust);
        catalog.includeSynthesisPath(QuicklimeDust, SodiumHydroxideDust);
        // P507 is fully returned by precipitation/distillation and cancels without an input-synthesis branch.

        // 7. Metallic byproducts, followed by fluoride waste treatment.
        catalog.includeDecompositionStep(BlastFurnace, TitaniumTrifluorideDust, HotTitaniumIngot, 1);
        catalog.includeDecompositionStep(VacuumFreezer, HotTitaniumIngot, TitaniumIngot, -1);
        catalog.includeDecompositionStep(Macerator, TitaniumIngot, TitaniumDust, -1);
        catalog.includeDecompositionStep(LargeChemicalReactor, GalliumHydroxideDust, GalliumDust, -1);
        catalog.includeDecompositionStep(LargeChemicalReactor, IndiumPhosphateDust, IndiumDust, 1);
        catalog.includeDecompositionStep(LargeChemicalReactor, TriniumSulfateDust, TriniumDust, -1);
        catalog.includeDecompositionStep(ElectrolyzerNonCell, MagnesiumSulfateDust, MagnesiumDust, -1);
        catalog.includeDecompositionStep(ElectrolyzerNonCell, SodiumOxideDust, SodiumDust, -1);
        catalog.includeDecompositionStep(LargeChemicalReactor, FluorineRichWasteLiquid, NaquadahWasteLiquid, -1);
        catalog.includeDecompositionStep(
            DistillationTower,
            NaquadahWasteLiquid,
            new Object[] { SaltWater, HydrochloricAcid },
            -1);

        // 8. Recover sulfuric acid and reduce mineral/organic byproducts to their elemental forms.
        catalog.includeDecompositionPath(
            DilutedSulfuricAcid,
            BariumSulfateDust,
            TricalciumPhosphateDust,
            QuicklimeDust,
            Phenol,
            SodiumHydroxideDust,
            AdamantiumOxideDust,
            FluorsparDust);
    }
}
