package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.recipes;

import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CrystallineAlloyDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CrystallineAlloyIngot;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CrystallineAlloyMolten;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.DiamondGem;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.HotCrystallineAlloyIngot;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.HydrogenGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.HydrogenPeroxide;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Nitrobenzene;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.OganessonGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.OxygenGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PrismarineContaminatedHydrogenPeroxide;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PrismarineContaminatedNitrobenzeneSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PrismarinePrecipitate;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PrismarineRichNitrobenzeneSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PrismarineShard;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PrismarineSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PrismaticAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PrismaticCrystal;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PrismaticGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PulsatingCrystal;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PulsatingCrystalDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PulsatingIronMolten;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Autoclave;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.BlastFurnace;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.ChemicalBath;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.ChemicalPlant;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.DissolutionTank;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.ElectricImplosionCompressor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.FluidExtractor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.FluidSolidifier;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.LargeChemicalReactor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.LaserEngraver;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Macerator;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.MixerNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.VacuumFreezer;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.VacuumFurnace;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RedAlgaeBiomass;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.StrontiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.StrontiumHydroxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.StrontiumIngot;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.StrontiumMolten;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.XenonGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.scriptedStep;

import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog;
import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog.StepRef;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.Mods;
import gregtech.api.enums.TierEU;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility.ItemId;
import gregtech.common.items.CombType;
import gregtech.loaders.misc.GTBees;

/** Prismarine shard processing through prismatic acid. */
public final class OrbitalPrismaticRecipes {

    public static void registerRecipeChains(OrbitalRecipeCatalog catalog) {
        // Shard stage: precipitation -> recovered solvent -> crystal -> gas -> acid.
        // Starting at precipitation exposes the solvent return before the missing fresh solvent is supplied.
        catalog
            .registerChain(
                "prismatic_acid",
                PrismarineShard,
                new Object[] { PrismaticAcid },
                new Object[] {},
                catalog.markRecipe(
                    ChemicalPlant,
                    new Object[] { StrontiumHydroxideDust, PrismarineRichNitrobenzeneSolution },
                    PrismarinePrecipitate,
                    -1),
                catalog.markRecipe(
                    ChemicalBath,
                    PrismarineContaminatedNitrobenzeneSolution,
                    PrismarineRichNitrobenzeneSolution,
                    1),
                catalog.markRecipe(LaserEngraver, PrismarinePrecipitate, PrismaticCrystal, -1),
                catalog.markRecipe(VacuumFurnace, PrismaticCrystal, PrismaticGas, -1),
                catalog.markRecipe(VacuumFreezer, PrismaticGas, PrismaticAcid, -1))
            .setDisplayOutputs(PrismaticAcid);

        // Three preparations share dim prismarine as their handoff to engraving.
        var dimPrismarine = ItemId.create(ItemList.Dim_Prismarine.get(1));
        catalog.registerAlternativeChain(
            "prismatic_acid",
            RedAlgaeBiomass,
            new Object[] { dimPrismarine },
            catalog.markRecipe(
                Autoclave,
                new Object[] { RedAlgaeBiomass, ItemId.create(Materials.CertusQuartz.getDust(1)) },
                dimPrismarine,
                -1));

        var dust = Materials.Prismarine.getDust(1);
        if (dust != null && dust.getItem() != null) {
            var prismarineCrystals = ItemId.create(dust);
            catalog.registerAlternativeChain(
                "prismatic_acid",
                prismarineCrystals,
                new Object[] { dimPrismarine },
                catalog.markRecipe(Autoclave, new Object[] { RedAlgaeBiomass, prismarineCrystals }, dimPrismarine, -1));
            catalog.registerAlternativeChain(
                "prismatic_acid",
                prismarineCrystals,
                new Object[] { dimPrismarine },
                new Object[] { PrismaticAcid },
                catalog.markRecipe(
                    ElectricImplosionCompressor,
                    new Object[] { prismarineCrystals, PrismaticAcid },
                    dimPrismarine,
                    -1));
        }

        catalog
            .registerAlternativeChain(
                "prismatic_acid",
                dimPrismarine,
                new Object[] { PrismarineShard },
                catalog.markRecipe(LaserEngraver, dimPrismarine, PrismarineShard, 1))
            .requireCircuit(1);
        if (Mods.Forestry.isModLoaded() && GTBees.combs != null) {
            catalog.registerAlternativeChain(
                "prismatic_acid",
                dimPrismarine,
                new Object[] { PrismarineShard },
                new Object[] { PrismarineShard },
                catalog.markRecipe(
                    LaserEngraver,
                    new Object[] { dimPrismarine, ItemId.create(GTBees.combs.getStackForType(CombType.PRISMATIC, 1)) },
                    PrismarineShard,
                    -1));
        }

        // Input branches: supplement extraction, then reuse the contaminated peroxide in looped leaching.
        catalog.includeSynthesisStep(
            ChemicalBath,
            PrismarineRichNitrobenzeneSolution,
            new Object[] { PrismarineSolution, Nitrobenzene },
            1);
        catalog.includeSynthesisStep(
            DissolutionTank,
            PrismarineSolution,
            new Object[] { PrismarineShard, PrismarineContaminatedHydrogenPeroxide },
            -1);
        // Reuse the leaching return, then purify the remainder before synthesizing fresh peroxide.
        catalog.registerReagentRecycling(ChemicalPlant, PrismarineContaminatedHydrogenPeroxide, HydrogenPeroxide, -1);
        // Finish the recovered precipitate through the same native crystal, gas and acid steps.
        catalog.includeDecompositionStep(LaserEngraver, PrismarinePrecipitate, PrismaticCrystal, -1);
        catalog.includeDecompositionStep(VacuumFurnace, PrismaticCrystal, PrismaticGas, -1);
        catalog.includeDecompositionStep(VacuumFreezer, PrismaticGas, PrismaticAcid, -1);

        // Alloy preparation: autoclave crystals -> powder -> alloy -> protected blast -> cooling -> melt.
        // Both protective gases share the acid tag, including its crystalline-alloy preparation.
        if (Mods.EnderIO.isModLoaded() && PulsatingCrystal != null && PulsatingCrystalDust != null) {
            var crystals = scriptedStep(
                catalog,
                Autoclave,
                DiamondGem,
                PulsatingCrystal,
                GTValues.RA.stdBuilder()
                    .itemInputs(DiamondGem.getItemStack(64))
                    .itemOutputs(PulsatingCrystal.getItemStack(64))
                    .fluidInputs(new FluidStack(PulsatingIronMolten, 8192))
                    .duration(2 * GTRecipeBuilder.MINUTES)
                    .eut(TierEU.RECIPE_IV));
            var powder = scriptedStep(
                catalog,
                Macerator,
                PulsatingCrystal,
                PulsatingCrystalDust,
                GTValues.RA.stdBuilder()
                    .itemInputs(PulsatingCrystal.getItemStack(1))
                    .itemOutputs(PulsatingCrystalDust.getItemStack(1))
                    .duration(5 * GTRecipeBuilder.SECONDS)
                    .eut(TierEU.RECIPE_MV));
            for (Fluid gas : new Fluid[] { OganessonGas, XenonGas }) {
                var steps = new StepRef[] { crystals, powder,
                    catalog.markRecipe(MixerNonCell, PulsatingCrystalDust, CrystallineAlloyDust, 2),
                    catalog.markRecipe(
                        BlastFurnace,
                        new Object[] { CrystallineAlloyDust, gas },
                        HotCrystallineAlloyIngot,
                        11),
                    catalog.markRecipe(VacuumFreezer, HotCrystallineAlloyIngot, CrystallineAlloyIngot, -1),
                    catalog.markRecipe(FluidExtractor, CrystallineAlloyIngot, CrystallineAlloyMolten, -1) };
                catalog.registerAlternativeChain(
                    "prismatic_acid",
                    DiamondGem,
                    new Object[] { CrystallineAlloyMolten },
                    new Object[] { CrystallineAlloyMolten },
                    steps);
            }
            catalog.includeSynthesisPath(PulsatingIronMolten);
        }

        // Strontium return: crystallization melt -> ingot -> dust -> hydroxide.
        catalog.includeDecompositionStep(FluidSolidifier, StrontiumMolten, StrontiumIngot, -1);
        catalog.includeDecompositionStep(Macerator, StrontiumIngot, StrontiumDust, -1);
        catalog.includeSynthesisStep(
            LargeChemicalReactor,
            StrontiumHydroxideDust,
            new Object[] { StrontiumDust, HydrogenGas, OxygenGas },
            -1);
        // Keep acid exportable while the compressor consumes acid supplied to the group.
        catalog.setExistingEntriesKeyOutputs("prismatic_acid", dimPrismarine, PrismarineShard, CrystallineAlloyMolten);
    }
}
