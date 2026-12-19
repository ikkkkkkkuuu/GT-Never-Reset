package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.recipes;

import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AcidicIridiumSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AcidicOsmiumSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AmmoniaGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AmmoniumChlorideFluid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AquaRegia;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CalciumChlorideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CalciumChlorideFluid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.CrudeRhodiumMetalDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.EthyleneGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.FormicAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.HotRutheniumTetroxideSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.HydrofluoricAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IndiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IridiumChlorideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IridiumDioxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IridiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.IridiumMetalResidueDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.LeachResidueDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.MetallicSludgeResidueDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NickelDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NitrogenDioxideGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NitrogenMonoxideGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.OsmiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.OsmiumSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PalladiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PalladiumEnrichedAmmoniaFluid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PalladiumMetallicPowder;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PalladiumSaltDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PhthalicAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PlatinumConcentrateFluid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PlatinumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PlatinumMetallicPowder;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PlatinumResidueDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PlatinumSaltDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PotassiumDisulfateMolten;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.PotassiumMolten;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RarestMetalResidueDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.BlastFurnace;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.CentrifugeNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.DistillationTower;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.FluidHeater;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.FluidSolidifier;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.ForgeHammer;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.LargeChemicalReactor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.MixerNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Sifter;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RefinedPlatinumSaltDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.ReprecipitatedPalladiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.ReprecipitatedPlatinumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.ReprecipitatedRhodiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RhodiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RhodiumFilterCakeDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RhodiumFilterCakeSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RhodiumNitrateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RhodiumSaltDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RhodiumSaltSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RhodiumSulfateGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RhodiumSulfateSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RutheniumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RutheniumTetroxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RutheniumTetroxideFluid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RutheniumTetroxideSolution;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SaltWater;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SiliconDioxideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SludgeResidueDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SodiumChlorideDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SodiumNitrateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SodiumRuthenateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.SodiumSulfateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.ZincSulfateDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.platinumInputAlternatives;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.resolveCropsLeafAlias;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.resolvePlatinumLeafAlias;
import static gregtech.api.enums.Mods.Forestry;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.util.GTUtility;
import gregtech.api.util.GTUtility.ItemId;
import gregtech.common.items.CombType;
import gregtech.loaders.misc.GTBees;

/** Platinum-group recipe chains and shared reagent branches; all processing belongs to the recipe processor. */
public final class OrbitalPlatinumRecipes {

    public static void registerRecipeChains(OrbitalRecipeCatalog catalog) {
        // Route 0 main trunk: platinum metallic powder to finished platinum dust and recycled metallic powder.
        catalog.registerChain(
            "platinum_metallic_powder",
            PlatinumMetallicPowder,
            new Object[] { PlatinumDust },
            catalog.markRecipe(LargeChemicalReactor, PlatinumMetallicPowder, PlatinumResidueDust, 9),
            catalog.markRecipe(LargeChemicalReactor, PlatinumConcentrateFluid, PlatinumSaltDust, 3),
            // Reprecipitated platinum output branch.
            catalog.markRecipe(LargeChemicalReactor, ReprecipitatedPlatinumDust, PlatinumDust, -1),
            // Platinum salt return branch.
            catalog.markRecipe(Sifter, PlatinumSaltDust, RefinedPlatinumSaltDust, -1),
            catalog.markRecipe(BlastFurnace, RefinedPlatinumSaltDust, PlatinumMetallicPowder, 1),
            // Enriched palladium ammonia output branch.
            catalog.markRecipe(LargeChemicalReactor, PalladiumEnrichedAmmoniaFluid, PalladiumSaltDust, 2),
            catalog.markRecipe(Sifter, PalladiumSaltDust, PalladiumMetallicPowder, -1));

        // Route 1 main trunk: palladium metallic powder to finished palladium dust.
        catalog.registerChain(
            "palladium_metallic_powder",
            PalladiumMetallicPowder,
            new Object[] { PalladiumDust },
            catalog.markRecipe(LargeChemicalReactor, PalladiumMetallicPowder, PalladiumEnrichedAmmoniaFluid, 1),
            catalog.markRecipe(LargeChemicalReactor, PalladiumMetallicPowder, PalladiumSaltDust, 9),
            catalog.markRecipe(LargeChemicalReactor, ReprecipitatedPalladiumDust, PalladiumDust, -1),
            // Palladium salt return branch.
            catalog.markRecipe(Sifter, PalladiumSaltDust, PalladiumMetallicPowder, -1));

        // Route 2 main trunk: platinum residue to crude rhodium metal and leach residue.
        catalog.registerChain(
            "platinum_residue",
            PlatinumResidueDust,
            new Object[] { CrudeRhodiumMetalDust, LeachResidueDust },
            catalog.markRecipe(BlastFurnace, PlatinumResidueDust, LeachResidueDust, 11),
            catalog.markRecipe(LargeChemicalReactor, RhodiumSulfateGas, RhodiumSulfateSolution, 3),
            catalog.markRecipe(LargeChemicalReactor, RhodiumSulfateSolution, CrudeRhodiumMetalDust, -1));

        // Route 3 main trunk: crude rhodium metal to finished rhodium dust.
        catalog.registerChain(
            "crude_rhodium_metal",
            CrudeRhodiumMetalDust,
            new Object[] { RhodiumDust },
            catalog.markRecipe(BlastFurnace, CrudeRhodiumMetalDust, RhodiumSaltDust, -1),
            catalog.markRecipe(MixerNonCell, RhodiumSaltDust, RhodiumSaltSolution, -1),
            catalog.markRecipe(LargeChemicalReactor, RhodiumSaltSolution, RhodiumNitrateDust, 1),
            catalog.markRecipe(Sifter, RhodiumNitrateDust, RhodiumFilterCakeDust, -1),
            catalog.markRecipe(MixerNonCell, RhodiumFilterCakeDust, RhodiumFilterCakeSolution, -1),
            catalog.markRecipe(LargeChemicalReactor, RhodiumFilterCakeSolution, ReprecipitatedRhodiumDust, -1),
            catalog.markRecipe(LargeChemicalReactor, ReprecipitatedRhodiumDust, RhodiumDust, -1));

        // Route 4 main trunk: leach residue to finished ruthenium dust.
        catalog.registerChain(
            "leach_residue",
            LeachResidueDust,
            new Object[] { RutheniumDust },
            catalog.markRecipe(BlastFurnace, LeachResidueDust, SodiumRuthenateDust, -1),
            catalog.markRecipe(LargeChemicalReactor, SodiumRuthenateDust, RutheniumTetroxideSolution, -1),
            catalog.markRecipe(FluidHeater, RutheniumTetroxideSolution, HotRutheniumTetroxideSolution, -1),
            catalog.markRecipe(DistillationTower, HotRutheniumTetroxideSolution, RutheniumTetroxideFluid, -1),
            catalog.markRecipe(FluidSolidifier, RutheniumTetroxideFluid, RutheniumTetroxideDust, 1),
            catalog.markRecipe(LargeChemicalReactor, RutheniumTetroxideDust, RutheniumDust, -1));

        // Route 5 main trunk: rarest metal residue to finished osmium dust and iridium metal residue.
        catalog.registerChain(
            "rarest_metal_residue",
            RarestMetalResidueDust,
            new Object[] { OsmiumDust },
            catalog.markRecipe(BlastFurnace, RarestMetalResidueDust, IridiumMetalResidueDust, 11),
            catalog.markRecipe(DistillationTower, AcidicOsmiumSolution, OsmiumSolution, -1),
            catalog.markRecipe(LargeChemicalReactor, OsmiumSolution, OsmiumDust, -1));

        // Route 6 main trunk: iridium metal residue to finished iridium dust.
        catalog.registerChain(
            "iridium_metal_residue",
            IridiumMetalResidueDust,
            new Object[] { IridiumDust },
            catalog.markRecipe(BlastFurnace, IridiumMetalResidueDust, IridiumDioxideDust, 1),
            catalog.markRecipe(LargeChemicalReactor, IridiumDioxideDust, AcidicIridiumSolution, -1),
            catalog.markRecipe(LargeChemicalReactor, AcidicIridiumSolution, IridiumChlorideDust, -1),
            catalog.markRecipe(LargeChemicalReactor, IridiumChlorideDust, IridiumDust, -1));

        // Shared input branches: synthesize route reagents before the marked main trunks.
        catalog.includeSynthesisPath(
            AquaRegia,
            AmmoniumChlorideFluid,
            SodiumNitrateDust,
            FormicAcid,
            PotassiumDisulfateMolten);
        catalog.includeSynthesisStep(SaltWater);

        // Shared output branches: recover route byproducts after the marked main trunks.
        catalog.includeDecompositionPath(SodiumSulfateDust);

        // Potassium return branch.
        catalog.includeDecompositionPath(PotassiumMolten);

        // Direct compound and gas decomposition branches.
        catalog.includeDecompositionPath(
            CalciumChlorideDust,
            CalciumChlorideFluid,
            ZincSulfateDust,
            EthyleneGas,
            SodiumChlorideDust,
            NitrogenDioxideGas,
            NitrogenMonoxideGas,
            AmmoniaGas);

        // Sludge residue terminal branches.
        catalog.includeDecompositionStep(CentrifugeNonCell, SludgeResidueDust, SiliconDioxideDust, -1);
        catalog.includeDecompositionStep(CentrifugeNonCell, MetallicSludgeResidueDust, NickelDust, -1);

        registerCropHammerChains(catalog);
        // Platinum leaves share the complete powder route and its forward links, at four leaves per powder.
        ItemStack[] platinumCandidates = platinumInputAlternatives(resolvePlatinumLeafAlias());
        if (platinumCandidates != null) catalog.registerInputAlternative(
            "platinum_metallic_powder",
            ItemId.create(platinumCandidates[1]),
            platinumCandidates[1].stackSize / platinumCandidates[0].stackSize);

        catalog.setExistingEntriesKeyOutputs(
            "platinum_metallic_powder",
            new Object[] { PlatinumDust, PlatinumResidueDust, PalladiumMetallicPowder });
        catalog.setExistingEntriesKeyOutputs("leach_residue", new Object[] { RutheniumDust, RarestMetalResidueDust });
        catalog
            .setExistingEntriesKeyOutputs("rarest_metal_residue", new Object[] { OsmiumDust, IridiumMetalResidueDust });
    }

    private static void registerCropHammerChains(OrbitalRecipeCatalog catalog) {
        ItemId osmianthRoot = resolveCropsLeafAlias(11);
        if (osmianthRoot != null) catalog.registerAlternativeChain(
            "rarest_metal_residue",
            osmianthRoot,
            new Object[] { OsmiumDust },
            catalog.markRecipe(ForgeHammer, osmianthRoot, AcidicOsmiumSolution, -1),
            catalog.markRecipe(DistillationTower, AcidicOsmiumSolution, OsmiumSolution, -1),
            catalog.markRecipe(LargeChemicalReactor, OsmiumSolution, OsmiumDust, -1));

        ItemId iridineRoot = resolveCropsLeafAlias(5);
        if (iridineRoot != null) catalog.registerAlternativeChain(
            "iridium_metal_residue",
            iridineRoot,
            new Object[] { IridiumDust },
            catalog.markRecipe(ForgeHammer, iridineRoot, AcidicIridiumSolution, -1),
            catalog.markRecipe(LargeChemicalReactor, AcidicIridiumSolution, IridiumChlorideDust, -1),
            catalog.markRecipe(LargeChemicalReactor, IridiumChlorideDust, IridiumDust, -1));
    }

    public static void registerCombRecipeChains(OrbitalRecipeCatalog catalog) {
        if (!Forestry.isModLoaded() || GTBees.combs == null) return;
        ItemStack platinumComb = GTBees.combs.getStackForType(CombType.PLATINUM, 1);
        ItemStack palladiumComb = GTBees.combs.getStackForType(CombType.PALLADIUM, 1);
        ItemStack osmiumComb = GTBees.combs.getStackForType(CombType.OSMIUM, 1);
        ItemStack iridiumComb = GTBees.combs.getStackForType(CombType.IRIDIUM, 1);
        if (!GTUtility.isStackValid(platinumComb) || !GTUtility.isStackValid(palladiumComb)
            || !GTUtility.isStackValid(osmiumComb)
            || !GTUtility.isStackValid(iridiumComb)) return;

        ItemId platinumRoot = ItemId.create(platinumComb);
        ItemId palladiumRoot = ItemId.create(palladiumComb);
        ItemId osmiumRoot = ItemId.create(osmiumComb);
        ItemId iridiumRoot = ItemId.create(iridiumComb);

        catalog.registerAlternativeChain(
            "honeycomb",
            platinumRoot,
            new Object[] { PlatinumDust },
            new Object[] { PlatinumMetallicPowder, PalladiumMetallicPowder },
            catalog.markFixedRecipe(
                LargeChemicalReactor,
                platinumRoot,
                PlatinumConcentrateFluid,
                GTValues.RA.stdBuilder()
                    .itemInputs(platinumRoot.getItemStack(36))
                    .itemOutputs(Materials.Platinum.getDust(1))
                    .fluidInputs(new FluidStack(HydrofluoricAcid, 10_368))
                    .fluidOutputs(new FluidStack(PlatinumConcentrateFluid, 18_000))
                    .duration(14_400)
                    .eut(384)
                    .build()
                    .orElseThrow(() -> new IllegalStateException("invalid fixed platinum comb recipe"))),
            catalog.markRecipe(LargeChemicalReactor, PlatinumConcentrateFluid, PlatinumSaltDust, 3),
            catalog.markRecipe(LargeChemicalReactor, ReprecipitatedPlatinumDust, PlatinumDust, -1),
            catalog.markRecipe(Sifter, PlatinumSaltDust, RefinedPlatinumSaltDust, -1),
            catalog.markRecipe(BlastFurnace, RefinedPlatinumSaltDust, PlatinumMetallicPowder, 1),
            catalog.markRecipe(LargeChemicalReactor, PalladiumEnrichedAmmoniaFluid, PalladiumSaltDust, 2),
            catalog.markRecipe(Sifter, PalladiumSaltDust, PalladiumMetallicPowder, -1));

        catalog.registerRootSubstitution(
            "honeycomb",
            "palladium_metallic_powder",
            palladiumRoot,
            PalladiumMetallicPowder,
            new Object[] { PalladiumDust },
            catalog.markFixedRecipe(
                LargeChemicalReactor,
                palladiumRoot,
                PalladiumMetallicPowder,
                GTValues.RA.stdBuilder()
                    .itemInputs(palladiumRoot.getItemStack(40))
                    .itemOutputs(PalladiumMetallicPowder.getItemStack(44))
                    .fluidInputs(new FluidStack(PhthalicAcid, 19_200))
                    .duration(2_240)
                    .eut(6_144)
                    .build()
                    .orElseThrow(() -> new IllegalStateException("invalid fixed palladium comb recipe"))));

        catalog.registerAlternativeChain(
            "honeycomb",
            osmiumRoot,
            new Object[] { OsmiumDust },
            new Object[] {},
            catalog.markFixedRecipe(
                LargeChemicalReactor,
                osmiumRoot,
                AcidicOsmiumSolution,
                GTValues.RA.stdBuilder()
                    .itemInputs(osmiumRoot.getItemStack(36))
                    .itemOutputs(Materials.Osmium.getDust(1))
                    .fluidInputs(new FluidStack(PhthalicAcid, 17_280))
                    .fluidOutputs(new FluidStack(AcidicOsmiumSolution, 9_000))
                    .duration(34_272)
                    .eut(6_144)
                    .build()
                    .orElseThrow(() -> new IllegalStateException("invalid fixed osmium comb recipe"))),
            catalog.markRecipe(DistillationTower, AcidicOsmiumSolution, OsmiumSolution, -1),
            catalog.markRecipe(LargeChemicalReactor, OsmiumSolution, OsmiumDust, -1));

        catalog.registerAlternativeChain(
            "honeycomb",
            iridiumRoot,
            new Object[] { IridiumDust },
            new Object[] {},
            catalog.markFixedRecipe(
                LargeChemicalReactor,
                iridiumRoot,
                AcidicIridiumSolution,
                GTValues.RA.stdBuilder()
                    .itemInputs(iridiumRoot.getItemStack(36))
                    .itemOutputs(Materials.Iridium.getDust(1))
                    .fluidInputs(new FluidStack(PhthalicAcid, 17_280))
                    .fluidOutputs(new FluidStack(AcidicIridiumSolution, 9_000))
                    .duration(28_224)
                    .eut(6_144)
                    .build()
                    .orElseThrow(() -> new IllegalStateException("invalid fixed iridium comb recipe"))),
            catalog.markRecipe(LargeChemicalReactor, AcidicIridiumSolution, IridiumChlorideDust, -1),
            catalog.markRecipe(LargeChemicalReactor, IridiumChlorideDust, IridiumDust, -1));

        catalog.setExistingEntriesKeyOutputs(
            "honeycomb",
            new Object[] { IndiumDust, PlatinumDust, PlatinumMetallicPowder, PalladiumMetallicPowder, PalladiumDust,
                OsmiumDust, IridiumDust });
    }
}
