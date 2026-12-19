package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.recipes;

import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AluminiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AluminiumHydroxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AluminiumOxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.BauxiteDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.BauxiteSlagDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.BauxiteSlurry;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CalciteDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CarbonDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CrushedBauxite;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CrushedIlmenite;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.HeatedBauxiteSlurry;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.HotTitaniumIngot;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IlmeniteDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IlmeniteSlagDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IronDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IronIISulfateSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.QuicklimeDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.BlastFurnace;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.CentrifugeNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.ChemicalBath;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.ElectrolyzerNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.FluidHeater;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.LargeChemicalReactor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.MixerNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.VacuumFreezer;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RutileDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SluiceJuice;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SodiumCarbonateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SodiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SodiumHydroxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.TitaniumIngot;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.TitaniumTetrachloride;

import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog;

/** IV mineral processing; alternative sources and consecutive stages share one material chain. */
public final class OrbitalTitaniumRecipes {

    public static void registerRecipeChains(OrbitalRecipeCatalog catalog) {
        // 1. Final stage: chlorinate rutile, reduce its chloride, then cool to titanium ingots.
        catalog.registerChain(
            "titanium",
            RutileDust,
            new Object[] { TitaniumIngot },
            new Object[] {},
            catalog.markRecipe(LargeChemicalReactor, RutileDust, TitaniumTetrachloride, -1),
            catalog.markRecipe(BlastFurnace, TitaniumTetrachloride, HotTitaniumIngot, 12),
            catalog.markRecipe(VacuumFreezer, HotTitaniumIngot, TitaniumIngot, -1));

        // 2. Ilmenite preparation: use the native crushed-ore bath, retaining its 60% slag yield.
        // Replace only the ore input with full mineral dust before balancing the cached chain.
        var ilmenite = catalog.registerAlternativeChain(
            "titanium",
            IlmeniteDust,
            new Object[] { RutileDust },
            new Object[] { RutileDust },
            catalog.markRecipeWithSubstitutedInput(ChemicalBath, CrushedIlmenite, IlmeniteDust, RutileDust, -1));
        ilmenite.includeDecompositionStep(CentrifugeNonCell, IlmeniteSlagDust, IronDust, -1);
        ilmenite.includeDecompositionStep(ElectrolyzerNonCell, IronIISulfateSolution, IronDust, -1);

        // 3. Bauxite preparation: slurry mixing, heating, precipitation and slag separation.
        var bauxite = catalog.registerAlternativeChain(
            "titanium",
            BauxiteDust,
            new Object[] { RutileDust },
            new Object[] { RutileDust },
            catalog.markRecipeWithSubstitutedInput(MixerNonCell, CrushedBauxite, BauxiteDust, BauxiteSlurry, 8),
            catalog.markRecipe(FluidHeater, BauxiteSlurry, HeatedBauxiteSlurry, -1),
            catalog.markRecipe(LargeChemicalReactor, HeatedBauxiteSlurry, BauxiteSlagDust, -1),
            catalog.markRecipe(CentrifugeNonCell, BauxiteSlagDust, RutileDust, -1));

        // 4. Bauxite coproducts: recover sluice metals and decompose the remaining mineral compounds.
        bauxite.includeDecompositionStep(CentrifugeNonCell, SluiceJuice, IronDust, -1);
        bauxite.includeDecompositionStep(ElectrolyzerNonCell, AluminiumOxideDust, AluminiumDust, -1);
        bauxite.includeDecompositionStep(ElectrolyzerNonCell, SodiumCarbonateDust, SodiumDust, -1);
        bauxite.includeDecompositionStep(ElectrolyzerNonCell, CalciteDust, CarbonDust, -1);
        catalog.includeDecompositionPath(QuicklimeDust);
        catalog.includeSynthesisPath(AluminiumHydroxideDust, SodiumHydroxideDust, QuicklimeDust);
    }
}
