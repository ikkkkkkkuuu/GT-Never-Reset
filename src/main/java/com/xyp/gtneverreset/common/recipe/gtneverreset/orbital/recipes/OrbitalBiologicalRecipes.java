package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.recipes;

import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Agar;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.BacterialSludge;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.BioCells;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.BioMediumRaw;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.BioMediumSterilized;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CosmicNeutroniumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.DilutedSulfuricAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.DistilledWater;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.EnergiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.EnrichedBacterialSludge;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.FermentedBacterialSludge;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.GrowthMediumRaw;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.GrowthMediumSterilized;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.HydrogenGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.HydrogenSulfideGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.InfinityCatalystDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IridiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.MeatExtract;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Mutagen;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.MysteriousCrystalDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.MytrylDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.OsmiridiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.OsmiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PamSeaweed;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PhosphoricAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RawMeatDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Autoclave;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.BacterialVat;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Brewery;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.CentrifugeNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Distillery;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Extractor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Fermenter;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.FluidExtractor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.FluidHeater;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.LargeChemicalReactor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.MixerNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RedstoneDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RubyDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SeaweedBroth;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SodiumChlorideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.StemCells;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SulfurDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.TauCetiESeaweed;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.TauCetiESeaweedExtract;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.UnknownCrystal;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.UnknownNutrientAgar;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.UraniumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Water;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.scriptedStep;

import java.util.ArrayList;
import java.util.List;

import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog;
import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog.StepRef;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.TierEU;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility.ItemId;

/** Six biological production stages; stem-cell coproducts include their sludge-recovery steps. */
public final class OrbitalBiologicalRecipes {

    public static void registerRecipeChains(OrbitalRecipeCatalog catalog) {
        if (Agar == null || BacterialSludge == null) return;
        registerGrowthMedium(catalog);
        if (UnknownCrystal == null) return;
        // Stem-cell finishing entry; preparation entries execute before this primary entry.
        var coproduct = Mutagen == null ? FermentedBacterialSludge : Mutagen;
        List<StepRef> steps = new ArrayList<>();
        steps.add(
            catalog.markRecipe(
                LargeChemicalReactor,
                new Object[] { UnknownCrystal, OsmiridiumDust },
                new Object[] { StemCells, BacterialSludge },
                -1));
        steps.add(
            scriptedStep(
                catalog,
                Brewery,
                BacterialSludge,
                EnrichedBacterialSludge,
                GTValues.RA.stdBuilder()
                    .itemInputs(UraniumDust.getItemStack(1))
                    .fluidInputs(new FluidStack(BacterialSludge, 750))
                    .fluidOutputs(new FluidStack(EnrichedBacterialSludge, 750))
                    .duration(128)
                    .eut(4)));
        steps.add(
            scriptedStep(
                catalog,
                Fermenter,
                EnrichedBacterialSludge,
                FermentedBacterialSludge,
                GTValues.RA.stdBuilder()
                    .fluidInputs(new FluidStack(EnrichedBacterialSludge, 750))
                    .fluidOutputs(new FluidStack(FermentedBacterialSludge, 75))
                    .duration(2 * GTRecipeBuilder.MINUTES)
                    .eut(2)));
        if (Mutagen != null) {
            steps.add(
                scriptedStep(
                    catalog,
                    Distillery,
                    FermentedBacterialSludge,
                    Mutagen,
                    GTValues.RA.stdBuilder()
                        .circuit(3)
                        .fluidInputs(new FluidStack(FermentedBacterialSludge, 10))
                        .fluidOutputs(new FluidStack(Mutagen, 1))
                        .duration(3 * GTRecipeBuilder.SECONDS)
                        .eut(TierEU.RECIPE_EV)));
        }
        var stemCells = catalog.registerChain(
            "stem_cells",
            GrowthMediumSterilized,
            new Object[] { StemCells },
            new Object[] { StemCells, coproduct },
            steps.toArray(StepRef[]::new));
        stemCells.setDisplayOutputs(StemCells);
        stemCells.includeSynthesisStep(
            UnknownCrystal,
            scriptedStep(
                catalog,
                Autoclave,
                MysteriousCrystalDust,
                UnknownCrystal,
                GTValues.RA.stdBuilder()
                    .itemInputs(MysteriousCrystalDust.getItemStack(1))
                    .fluidInputs(new FluidStack(DistilledWater, 1000))
                    .itemOutputs(UnknownCrystal.getItemStack(1))
                    .duration(2 * GTRecipeBuilder.MINUTES)
                    .eut(TierEU.RECIPE_HV)));
        catalog.includeSynthesisStep(MixerNonCell, OsmiridiumDust, new Object[] { OsmiumDust, IridiumDust }, 1);

        catalog.setExistingEntriesKeyOutputs("stem_cells", new Object[] { StemCells, coproduct });

        if (Mutagen == null || TauCetiESeaweed == null
            || TauCetiESeaweedExtract == null
            || SeaweedBroth == null
            || MeatExtract == null
            || UnknownNutrientAgar == null
            || PamSeaweed == null) return;
        // Resolve the native centrifuge selector for the registered Tau Ceti E crop variant.
        int seaweedCircuit = 0;
        var variants = OreDictionary.getOres("cropTcetiESeaweed");
        for (int index = 0; index < variants.size(); index++) {
            if (TauCetiESeaweed.equals(ItemId.create(variants.get(index)))) {
                seaweedCircuit = index + 1;
                break;
            }
        }
        if (seaweedCircuit == 0) return;

        // Biological-cell finishing entry; preparation entries execute before this primary entry.
        catalog
            .registerChain(
                "bio_cells",
                BioMediumSterilized,
                new Object[] { BioCells },
                new Object[] { Mutagen },
                catalog.markRecipe(
                    LargeChemicalReactor,
                    new Object[] { StemCells, CosmicNeutroniumDust },
                    new Object[] { BioCells, Mutagen },
                    -1))
            .setDisplayOutputs(BioCells);

        // Stage 3: stem cells and raw materials -> nutrient agar -> seaweed broth.
        catalog.registerChain(
            "seaweed_broth",
            StemCells,
            new Object[] { SeaweedBroth },
            new Object[] { SeaweedBroth },
            catalog.markRecipe(
                LargeChemicalReactor,
                new Object[] { Agar, StemCells, MeatExtract },
                UnknownNutrientAgar,
                -1),
            catalog.markRecipe(BacterialVat, new Object[] { EnergiumDust, MytrylDust, PamSeaweed }, SeaweedBroth, -1));

        // Stage 4: seaweed broth -> seaweed -> seaweed extract.
        catalog.registerChain(
            "tau_ceti_e_seaweed_extract",
            SeaweedBroth,
            new Object[] { TauCetiESeaweedExtract },
            new Object[] { TauCetiESeaweedExtract },
            catalog.markRecipe(CentrifugeNonCell, SeaweedBroth, TauCetiESeaweed, seaweedCircuit),
            scriptedStep(
                catalog,
                Extractor,
                TauCetiESeaweed,
                TauCetiESeaweedExtract,
                GTValues.RA.stdBuilder()
                    .itemInputs(TauCetiESeaweed.getItemStack(64))
                    .itemOutputs(TauCetiESeaweedExtract.getItemStack(1))
                    .duration(3 * GTRecipeBuilder.MINUTES)
                    .eut(262_144)));

        // Stage 5: produce the biological-cell seed from stem cells, then cancel its medium and mutagen return.
        catalog.registerChain(
            "bio_medium_sterilized",
            TauCetiESeaweedExtract,
            new Object[] { BioMediumSterilized },
            new Object[] { BioMediumSterilized },
            catalog.markRecipe(LargeChemicalReactor, new Object[] { StemCells, CosmicNeutroniumDust }, BioCells, -1),
            catalog.markRecipe(
                BacterialVat,
                new Object[] { BioCells, TauCetiESeaweedExtract, InfinityCatalystDust },
                BioMediumRaw,
                -1),
            catalog.markRecipe(FluidHeater, BioMediumRaw, BioMediumSterilized, -1));

        // Seaweed preparation inputs; intermediate stage outputs have no automatic input synthesis.
        catalog.includeSynthesisStep(FluidExtractor, MeatExtract, RawMeatDust, -1);
        catalog.includeSynthesisStep(MixerNonCell, EnergiumDust, new Object[] { RedstoneDust, RubyDust }, -1);
        catalog.includeSynthesisPath(SodiumChlorideDust, PhosphoricAcid, DistilledWater);
        // Avoid an input/output acid cycle; supply this dilute input through its native hydrogen-sulfide source.
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            DilutedSulfuricAcid,
            new Object[] { HydrogenSulfideGas, Water },
            -1);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            HydrogenSulfideGas,
            new Object[] { SulfurDust, HydrogenGas },
            1);

        catalog.setExistingEntriesKeyOutputs("bio_cells", new Object[] { BioCells, Mutagen });
    }

    private static void registerGrowthMedium(OrbitalRecipeCatalog catalog) {
        // Without Gendustry use the native LuV sludge-based vat recipe, including its own yield and work.
        var feed = Mutagen == null ? BacterialSludge : Mutagen;
        catalog.registerChain(
            "growth_medium_sterilized",
            RawMeatDust,
            new Object[] { GrowthMediumSterilized },
            new Object[] { GrowthMediumSterilized },
            catalog.markRecipe(BacterialVat, new Object[] { RawMeatDust, Agar, feed }, GrowthMediumRaw, -1),
            catalog.markRecipe(FluidHeater, GrowthMediumRaw, GrowthMediumSterilized, -1));

        // Shared input branches: fresh raw growth medium uses externally supplied agar.
        catalog.includeSynthesisStep(BacterialVat, GrowthMediumRaw, new Object[] { Agar, feed }, -1);
    }
}
