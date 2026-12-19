package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.recipes;

import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.AluminaMillingBall;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Grade2PurifiedWater;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.AncientDebris;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.BrittleNetheriteScrap;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.HeavyHellishMud;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.HellishMetalBlock;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.HellishMetalMolten;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.HotNetheriteScrap;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.IntenselyBondedNetheriteNanoparticles;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.KamiResource;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.MilledNetherrack;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.NefariousGas;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.NefariousOil;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.NetherAir;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.NetherSemiFluid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.NetheriteNanoparticles;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.NetheriteScrap;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.Netherrack;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.NetherrackFlotationFroth;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.PoorNetherWaste;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.Netherite.RhodiumBlock;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NitricAcid;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.BlastFurnace;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.ChemicalBath;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.DistillationTower;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.ElectrolyzerNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.FlotationCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.FluidExtractor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.FusionCrafting;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Macerator;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Milling;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.OilCracker;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.VacuumFreezer;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.VacuumFurnace;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RhodiumDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.scriptedRecipe;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.scriptedStep;

import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.Mods;
import gregtech.api.enums.TierEU;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTRecipeConstants;
import gregtech.api.util.GTUtility.ItemId;
import gregtech.common.items.CombType;
import gregtech.loaders.misc.GTBees;

/** Netherite trunks and nether-air reagent branches, resolved from live source recipes. */
public final class OrbitalNetheriteRecipes {

    public static void registerRecipeChains(OrbitalRecipeCatalog catalog) {
        if (!Mods.EtFuturumRequiem.isModLoaded() || AncientDebris == null || NetheriteScrap == null) return;

        // Main trunk: UHV chemical bath -> brittle scrap -> ordinary nanoparticles.
        // Nether air remains a consumed execution root after the returned hot scraps cancel.
        catalog
            .registerChain(
                "ancient_debris",
                NetherAir,
                new Object[] { NetheriteNanoparticles, NitricAcid },
                new Object[] {},
                catalog.markRecipe(
                    ChemicalBath,
                    new Object[] { HotNetheriteScrap, HeavyHellishMud, PoorNetherWaste },
                    BrittleNetheriteScrap,
                    -1),
                catalog.markRecipe(Macerator, BrittleNetheriteScrap, NetheriteNanoparticles, -1))
            .setDisplayOutputs(NetheriteNanoparticles);

        if (KamiResource != null) registerHellishMetal(catalog);

        // Keep the two native bonding recipes as independently searchable, chainable finishing stages.
        catalog.registerAlternativeChain(
            "ancient_debris",
            NetheriteNanoparticles,
            new Object[] { IntenselyBondedNetheriteNanoparticles },
            new Object[] {},
            catalog.markRecipe(BlastFurnace, NetheriteNanoparticles, IntenselyBondedNetheriteNanoparticles, 1));
        if (Mods.Forestry.isModLoaded() && GTBees.combs != null) {
            catalog.registerAlternativeChain(
                "ancient_debris",
                NetheriteNanoparticles,
                new Object[] { IntenselyBondedNetheriteNanoparticles },
                new Object[] {},
                catalog.markRecipe(
                    BlastFurnace,
                    new Object[] { NetheriteNanoparticles,
                        ItemId.create(GTBees.combs.getStackForType(CombType.NETHERITE, 1)) },
                    IntenselyBondedNetheriteNanoparticles,
                    2));
        }

        // 1. Reheat returned scraps and cancel them against the UHV bath's hot-scrap input.
        catalog.includeDecompositionStep(ChemicalBath, NetheriteScrap, HotNetheriteScrap, -1);

        // 2. Waste branch: poor waste -> flotation froth -> milled netherrack -> netherrack.
        // Select the alumina-ball milling recipe explicitly.
        catalog.includeSynthesisStep(VacuumFurnace, PoorNetherWaste, NetherrackFlotationFroth, -1);
        catalog.includeSynthesisStep(
            FlotationCell,
            NetherrackFlotationFroth,
            new Object[] { MilledNetherrack, NefariousOil },
            -1);
        catalog.includeSynthesisStep(Milling, MilledNetherrack, new Object[] { Netherrack, AluminaMillingBall }, 10);

        // 3. Oil branch: grade-2 purified water + nefarious gas -> oil for flotation.
        catalog.includeSynthesisStep(OilCracker, NefariousOil, new Object[] { Grade2PurifiedWater, NefariousGas }, 1);

        // 4. Air branch: vacuum freezing -> distillation. Reuse the tower's joint gas/mud outputs first.
        // Resolve gas before mud so its coproduct can satisfy the waste branch and the UHV trunk.
        catalog.includeSynthesisStep(DistillationTower, NefariousGas, NetherSemiFluid, -1);
        catalog.includeSynthesisStep(DistillationTower, HeavyHellishMud, NetherSemiFluid, -1);
        catalog.includeSynthesisStep(VacuumFreezer, NetherSemiFluid, NetherAir, -1);
    }

    private static void registerHellishMetal(OrbitalRecipeCatalog catalog) {
        if (Mods.DraconicEvolution.isModLoaded()) {
            catalog.registerAlternativeChain(
                "ancient_debris",
                RhodiumDust,
                new Object[] { HellishMetalMolten },
                scriptedStep(
                    catalog,
                    FusionCrafting,
                    RhodiumDust,
                    HellishMetalMolten,
                    GTValues.RA.stdBuilder()
                        .itemInputs(
                            RhodiumDust.getItemStack(64),
                            KamiResource.getItemStack(64),
                            Materials.InfusedFire.getDust(64))
                        .fluidInputs(Materials.Thaumium.getMolten(GTRecipeBuilder.STACKS))
                        .fluidOutputs(Materials.HellishMetal.getMolten(4 * GTRecipeBuilder.STACKS))
                        .metadata(GTRecipeConstants.DEFC_CASING_TIER, 1)
                        .duration(10 * GTRecipeBuilder.SECONDS)
                        .eut(TierEU.RECIPE_UV)));
        }
        var source = scriptedRecipe(
            ElectrolyzerNonCell,
            HellishMetalBlock,
            GTValues.RA.stdBuilder()
                .itemInputs(
                    RhodiumBlock.getItemStack(1),
                    KamiResource.getItemStack(8),
                    Materials.InfusedFire.getDust(8))
                .fluidInputs(Materials.Thaumium.getMolten(8 * GTRecipeBuilder.INGOTS))
                .itemOutputs(HellishMetalBlock.getItemStack(1))
                .duration(60 * GTRecipeBuilder.SECONDS)
                .eut(TierEU.RECIPE_ZPM));
        // The dust version uses exactly nine rhodium dusts per block. Never change the source recipe.
        var powder = source.copy();
        for (int i = 0; i < powder.mInputs.length; i++) {
            var component = powder.mInputs[i];
            if (component != null && RhodiumBlock.matches(component)) {
                powder.mInputs[i] = RhodiumDust.getItemStack(Math.multiplyExact(component.stackSize, 9));
            }
        }
        catalog.registerAlternativeChain(
            "ancient_debris",
            RhodiumDust,
            new Object[] { HellishMetalMolten },
            catalog.markFixedRecipe(ElectrolyzerNonCell, RhodiumDust, HellishMetalBlock, powder),
            catalog.markRecipe(FluidExtractor, HellishMetalBlock, HellishMetalMolten, -1));
    }
}
