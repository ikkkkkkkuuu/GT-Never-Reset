package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.recipes;

import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.EnrichedNaquadahDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.NaquadriaDust;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Assembler;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Bender;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.BlastFurnace;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.CentrifugeNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Compressor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Cutter;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.DistillationTower;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.ElectricImplosionCompressor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.ElectrolyzerNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.FluidExtractor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.FluidSolidifier;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.LargeChemicalReactor;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.Macerator;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.MixerNonCell;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.OilCracker;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.RecipePools.VacuumFreezer;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeResources.recipeItemId;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeSupport.getGCD;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeSupport.prepareSourceRecipe;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;

import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeCatalog;
import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalRecipeSupport.RecipeData;
import com.xyp.gtneverreset.common.recipe.gtneverreset.orbital.OrbitalSourceResolver;

import bartworks.system.material.WerkstoffLoader;
import goodgenerator.api.recipe.GoodGeneratorRecipeMaps;
import goodgenerator.items.GGMaterial;
import goodgenerator.util.ItemRefer;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gtPlusPlus.core.material.MaterialsElements;

/** Naquadah fuel precursors, recovery stages and final fuel grades. */
public final class OrbitalNaquadahFuelRecipes {

    private static final String PREPARATION_TAG = "naquadah_fuel_preparation";
    private static final String FUEL_TAG = "naquadah_fuel_4";

    public static void registerRecipeChains(OrbitalRecipeCatalog catalog) {
        registerPreparationChains(catalog);
        registerFuelChains(catalog);
    }

    private static void registerPreparationChains(OrbitalRecipeCatalog catalog) {
        var enriched = OrbitalSourceResolver.require(
            BlastFurnace,
            new ItemStack[] { EnrichedNaquadahDust.getItemStack(16), GTUtility.getIntegratedCircuit(16) },
            Materials.HydrofluoricAcid.getFluid(3_000));
        var naquadria = OrbitalSourceResolver.require(
            BlastFurnace,
            new ItemStack[] { NaquadriaDust.getItemStack(32), GTUtility.getIntegratedCircuit(16) },
            GGMaterial.fluoroantimonicAcid.getFluidOrGas(4_000));
        var neutralization = OrbitalSourceResolver.require(
            LargeChemicalReactor,
            new ItemStack[] { Materials.Quicklime.getDust(8), GTUtility.getIntegratedCircuit(3) },
            GGMaterial.acidNaquadahEmulsion.getFluidOrGas(1_000));
        var centrifugation = OrbitalSourceResolver.require(
            CentrifugeNonCell,
            new ItemStack[] { GTUtility.getIntegratedCircuit(1) },
            GGMaterial.naquadahEmulsion.getFluidOrGas(1_000));
        var distillation = OrbitalSourceResolver
            .require(DistillationTower, new ItemStack[0], GGMaterial.naquadahSolution.getFluidOrGas(20));
        var antimonyDecomposition = OrbitalSourceResolver
            .require(ElectrolyzerNonCell, new ItemStack[] { Materials.AntimonyTrioxide.getDust(5) });
        var sludgeCentrifugation = OrbitalSourceResolver
            .require(CentrifugeNonCell, new ItemStack[] { GGMaterial.radioactiveSludge.get(OrePrefixes.dust, 4) });
        var gasCracking = OrbitalSourceResolver.require(
            OilCracker,
            new ItemStack[] { GTUtility.getIntegratedCircuit(1) },
            GGMaterial.naquadahGas.getFluidOrGas(1_000),
            GGMaterial.atomicSeparationCatalyst.getMolten(4));
        var lightCracking = OrbitalSourceResolver.require(
            OilCracker,
            new ItemStack[] { GTUtility.getIntegratedCircuit(1) },
            GGMaterial.lightNaquadahFuel.getFluidOrGas(1_000),
            GGMaterial.atomicSeparationCatalyst.getMolten(4));
        var asphaltCracking = OrbitalSourceResolver.require(
            OilCracker,
            new ItemStack[] { GTUtility.getIntegratedCircuit(1) },
            GGMaterial.naquadahAsphalt.getFluidOrGas(1_000),
            GGMaterial.atomicSeparationCatalyst.getMolten(12));
        var lightDistillation = OrbitalSourceResolver
            .require(DistillationTower, new ItemStack[0], lightCracking.mFluidOutputs);
        var asphaltDistillation = OrbitalSourceResolver
            .require(DistillationTower, new ItemStack[0], asphaltCracking.mFluidOutputs);
        var gasDistillation = OrbitalSourceResolver
            .require(DistillationTower, new ItemStack[0], gasCracking.mFluidOutputs);
        RecipeData[] fuelPrecursors = { denseFuelPrecursor(
            OrbitalSourceResolver
                .require(MixerNonCell, new ItemStack[] { Materials.Graphite.getDust(3), Materials.Uranium.getDust(1) }),
            Materials.TungstenCarbide,
            GGMaterial.graphiteUraniumMixture.get(OrePrefixes.dust, 4),
            ItemRefer.Wrapped_Uranium_Ingot.get(4),
            ItemRefer.High_Density_Uranium_Nugget.get(5)),
            denseFuelPrecursor(
                OrbitalSourceResolver.require(
                    MixerNonCell,
                    new ItemStack[] { Materials.Plutonium.getDust(10), Materials.Uranium.getDust(2),
                        Materials.Carbon.getDust(8) },
                    Materials.Oxygen.getGas(12_000)),
                Materials.HSSS,
                GGMaterial.plutoniumOxideUraniumMixture.get(OrePrefixes.dust, 8),
                ItemRefer.Wrapped_Plutonium_Ingot.get(2),
                ItemRefer.High_Density_Plutonium_Nugget.get(5)) };

        Fluid acid = GGMaterial.acidNaquadahEmulsion.getFluidOrGas(1)
            .getFluid();
        Fluid emulsion = GGMaterial.naquadahEmulsion.getFluidOrGas(1)
            .getFluid();
        Fluid solution = GGMaterial.naquadahSolution.getFluidOrGas(1)
            .getFluid();
        Fluid heavy = GGMaterial.heavyNaquadahFuel.getFluidOrGas(1)
            .getFluid();
        Fluid light = GGMaterial.lightNaquadahFuel.getFluidOrGas(1)
            .getFluid();
        Fluid asphalt = GGMaterial.naquadahAsphalt.getFluidOrGas(1)
            .getFluid();
        Fluid gas = GGMaterial.naquadahGas.getFluidOrGas(1)
            .getFluid();
        Fluid moltenCatalyst = GGMaterial.atomicSeparationCatalyst.getMolten(1)
            .getFluid();
        var unstable = recipeItemId(GGMaterial.extremelyUnstableNaquadah.get(OrePrefixes.dust, 1));
        var denseUranium = recipeItemId(ItemRefer.High_Density_Uranium.get(1));
        var densePlutonium = recipeItemId(ItemRefer.High_Density_Plutonium.get(1));
        var sludge = recipeItemId(GGMaterial.radioactiveSludge.get(OrePrefixes.dust, 1));
        var naquadah = recipeItemId(Materials.Naquadah.getDust(1));
        RecipeData gasRecovery = prepareSourceRecipe(OilCracker, gasCracking).appendBalancedRecipe(
            prepareSourceRecipe(DistillationTower, gasDistillation),
            GTUtility.FluidId.create(gasCracking.mFluidOutputs[0]));
        RecipeData asphaltRecovery = prepareSourceRecipe(OilCracker, asphaltCracking).appendBalancedRecipe(
            prepareSourceRecipe(DistillationTower, asphaltDistillation),
            GTUtility.FluidId.create(asphaltCracking.mFluidOutputs[0]));
        RecipeData processing = prepareSourceRecipe(LargeChemicalReactor, neutralization)
            .appendBalancedRecipe(
                prepareSourceRecipe(CentrifugeNonCell, centrifugation),
                GTUtility.FluidId.create(emulsion))
            .appendBalancedRecipe(
                prepareSourceRecipe(DistillationTower, distillation),
                GTUtility.FluidId.create(solution))
            .appendBalancedRecipe(asphaltRecovery, GTUtility.FluidId.create(asphalt))
            .appendBalancedRecipe(gasRecovery, GTUtility.FluidId.create(gas))
            .withFullDustOutputs()
            .appendBalancedRecipe(
                prepareSourceRecipe(ElectrolyzerNonCell, antimonyDecomposition),
                recipeItemId(Materials.AntimonyTrioxide.getDust(1)));
        // Main trunks: preserve the exact native balance, including asphalt, gas and antimony recovery.
        catalog.registerChain(
            PREPARATION_TAG,
            NaquadriaDust,
            new Object[] { heavy, light, unstable },
            catalog.markPreparedRecipe(
                BlastFurnace,
                NaquadriaDust,
                heavy,
                prepareSourceRecipe(BlastFurnace, naquadria)
                    .appendBalancedRecipe(processing, GTUtility.FluidId.create(acid))
                    .withFullDustOutputs()));

        // Recover scarce heavy fuel from existing light fuel; asphalt and gas are processed in the same step.
        var heavyFuelRecovery = catalog.registerAlternativeChain(
            PREPARATION_TAG,
            light,
            new Object[] { heavy },
            catalog.markPreparedRecipe(
                OilCracker,
                light,
                heavy,
                prepareSourceRecipe(OilCracker, lightCracking)
                    .appendBalancedRecipe(
                        prepareSourceRecipe(DistillationTower, lightDistillation),
                        GTUtility.FluidId.create(lightCracking.mFluidOutputs[0]))
                    .appendBalancedRecipe(asphaltRecovery, GTUtility.FluidId.create(asphalt))
                    .appendBalancedRecipe(gasRecovery, GTUtility.FluidId.create(gas))
                    .withFullDustOutputs()));
        heavyFuelRecovery.useAvailableInputsOnly();
        catalog.registerAlternativeChain(
            PREPARATION_TAG,
            EnrichedNaquadahDust,
            new Object[] { heavy, light },
            catalog.markPreparedRecipe(
                BlastFurnace,
                EnrichedNaquadahDust,
                heavy,
                prepareSourceRecipe(BlastFurnace, enriched)
                    .appendBalancedRecipe(processing, GTUtility.FluidId.create(acid))
                    .withFullDustOutputs()));
        // Independent sludge recovery; it never pulls additional upstream fuel production.
        var sludgeRecovery = catalog.registerAlternativeChain(
            PREPARATION_TAG,
            sludge,
            new Object[] { naquadah },
            catalog.markPreparedRecipe(
                CentrifugeNonCell,
                sludge,
                naquadah,
                prepareSourceRecipe(CentrifugeNonCell, sludgeCentrifugation)));
        sludgeRecovery.useAvailableInputsOnly();
        sludgeRecovery.setDisplayOutputs();

        registerCatalysts(catalog, moltenCatalyst);
        Object[] precursorInputs = { recipeItemId(Materials.Uranium.getDust(1)),
            recipeItemId(Materials.Plutonium.getDust(1)) };
        long uraniumOutput = fuelPrecursors[0].outputs.get(denseUranium);
        long pairedPlutoniumOutput = Math.multiplyExact(fuelPrecursors[1].outputs.get(densePlutonium), 2);
        long precursorGcd = getGCD(uraniumOutput, pairedPlutoniumOutput);
        RecipeData precursor = fuelPrecursors[0]
            .combineRecipe(fuelPrecursors[1], pairedPlutoniumOutput / precursorGcd, uraniumOutput / precursorGcd);
        // Paired dense fuels retain the exact 2:1 uranium/plutonium output ratio.
        catalog.registerAlternativeChain(
            PREPARATION_TAG,
            precursorInputs[0],
            new Object[] { denseUranium, densePlutonium },
            catalog.markPreparedRecipe(ElectricImplosionCompressor, precursorInputs[0], denseUranium, precursor));
    }

    private static void registerFuelChains(OrbitalRecipeCatalog catalog) {
        RecipeMap<?> refinery = GoodGeneratorRecipeMaps.naquadahFuelRefineFactoryRecipes;
        Fluid fuelIII = GGMaterial.naquadahBasedFuelMkIII.getFluidOrGas(1)
            .getFluid();
        Fluid fuel = GGMaterial.naquadahBasedFuelMkIV.getFluidOrGas(1)
            .getFluid();
        Fluid heavy = GGMaterial.heavyNaquadahFuel.getFluidOrGas(1)
            .getFluid();
        Fluid light = GGMaterial.lightNaquadahFuel.getFluidOrGas(1)
            .getFluid();
        Fluid moltenCatalyst = GGMaterial.atomicSeparationCatalyst.getMolten(1)
            .getFluid();
        var unstable = recipeItemId(GGMaterial.extremelyUnstableNaquadah.get(OrePrefixes.dust, 1));
        var denseUranium = recipeItemId(ItemRefer.High_Density_Uranium.get(1));
        var densePlutonium = recipeItemId(ItemRefer.High_Density_Plutonium.get(1));
        // The refinery's source recipe determines the ingredients, coil requirement and power.
        catalog.registerChain(
            "naquadah_fuel_3",
            unstable,
            new Object[] { fuelIII },
            catalog.markRecipe(
                refinery,
                new Object[] { unstable, recipeItemId(WerkstoffLoader.Tiberium.get(OrePrefixes.dust, 1)) },
                fuelIII,
                -1));
        catalog.registerAlternativeChain(
            "naquadah_fuel_3",
            unstable,
            new Object[] { fuelIII },
            catalog.markRecipe(
                refinery,
                new Object[] { unstable, recipeItemId(MaterialsElements.STANDALONE.CHRONOMATIC_GLASS.getDust(1)) },
                fuelIII,
                -1));

        catalog.registerChain(
            FUEL_TAG,
            fuelIII,
            new Object[] { fuel },
            catalog.markRecipe(
                refinery,
                new Object[] { fuelIII, recipeItemId(Materials.NetherStar.getDust(1)) },
                fuel,
                -1));
        catalog.registerAlternativeChain(
            FUEL_TAG,
            fuelIII,
            new Object[] { fuel },
            catalog.markRecipe(
                refinery,
                new Object[] { fuelIII, recipeItemId(Materials.Bedrockium.getDust(1)) },
                fuel,
                -1));
        catalog.registerAlternativeChain(
            FUEL_TAG,
            unstable,
            new Object[] { fuel },
            catalog
                .markRecipe(refinery, new Object[] { unstable, heavy, light, denseUranium, densePlutonium }, fuel, -1));

        Fluid fuelV = GGMaterial.naquadahBasedFuelMkV.getFluidOrGas(1)
            .getFluid();
        Fluid fuelVI = GGMaterial.naquadahBasedFuelMkVI.getFluidOrGas(1)
            .getFluid();
        var infinityDust = recipeItemId(Materials.Infinity.getDust(1));
        var infinityIngot = recipeItemId(Materials.Infinity.getIngots(1));
        var catalystDust = recipeItemId(GGMaterial.atomicSeparationCatalyst.get(OrePrefixes.dust, 1));
        var catalystIngot = recipeItemId(GGMaterial.atomicSeparationCatalyst.get(OrePrefixes.ingot, 1));

        // Input branches: molten feeds use native solidification and maceration before dust-based refining.
        var infinitySolidification = catalog.markRecipeSequence(
            FluidSolidifier,
            Materials.Infinity.getMolten(1)
                .getFluid(),
            infinityDust,
            catalog.markRecipe(
                FluidSolidifier,
                Materials.Infinity.getMolten(1)
                    .getFluid(),
                infinityIngot,
                -1),
            catalog.markRecipe(Macerator, infinityIngot, infinityDust, -1));
        var catalystSolidification = catalog.markRecipeSequence(
            FluidSolidifier,
            moltenCatalyst,
            catalystDust,
            catalog.markRecipe(FluidSolidifier, moltenCatalyst, catalystIngot, -1),
            catalog.markRecipe(Macerator, catalystIngot, catalystDust, -1));

        var regularFuelV = catalog.registerChain(
            "naquadah_fuel_5",
            fuel,
            new Object[] { fuelV },
            catalog.markRecipe(refinery, new Object[] { fuel, infinityDust }, fuelV, -1));
        regularFuelV.includeSynthesisStep(infinityDust, infinitySolidification);
        regularFuelV.includeSynthesisStep(catalystDust, catalystSolidification);
        var advancedFuelV = catalog.registerAlternativeChain(
            "naquadah_fuel_5",
            fuel,
            new Object[] { fuelV },
            catalog.markRecipe(
                refinery,
                new Object[] { fuel, recipeItemId(Materials.TranscendentMetal.getDust(1)) },
                fuelV,
                -1));
        advancedFuelV.includeSynthesisStep(catalystDust, catalystSolidification);

        catalog.registerChain(
            "naquadah_fuel_6",
            fuelV,
            new Object[] { fuelVI },
            catalog.markRecipe(
                refinery,
                new Object[] { fuelV, recipeItemId(MaterialsElements.STANDALONE.ASTRAL_TITANIUM.getDust(1)) },
                fuelVI,
                -1));
        catalog.registerAlternativeChain(
            "naquadah_fuel_6",
            fuelV,
            new Object[] { fuelVI },
            catalog.markRecipe(
                refinery,
                new Object[] { fuelV, recipeItemId(MaterialsElements.STANDALONE.CELESTIAL_TUNGSTEN.getDust(1)) },
                fuelVI,
                -1));
    }

    private static RecipeData denseFuelPrecursor(GTRecipe mixture, Materials foil, ItemStack mixedDust,
        ItemStack wrapped, ItemStack nuggets) {
        var smelting = OrbitalSourceResolver
            .require(BlastFurnace, new ItemStack[] { foil.getDust(1), GTUtility.getIntegratedCircuit(1) });
        RecipeData foilProduction = prepareSourceRecipe(BlastFurnace, smelting)
            .appendBalancedRecipe(
                prepareSourceRecipe(VacuumFreezer, OrbitalSourceResolver.require(VacuumFreezer, smelting.mOutputs)),
                recipeItemId(smelting.mOutputs[0]))
            .appendBalancedRecipe(
                prepareSourceRecipe(
                    Bender,
                    OrbitalSourceResolver
                        .require(Bender, new ItemStack[] { foil.getIngots(1), GTUtility.getIntegratedCircuit(10) })),
                recipeItemId(foil.getIngots(1)));
        RecipeData data = prepareSourceRecipe(MixerNonCell, mixture)
            .appendBalancedRecipe(
                prepareSourceRecipe(
                    Assembler,
                    OrbitalSourceResolver.require(
                        Assembler,
                        new ItemStack[] { mixedDust, GTOreDictUnificator.get(OrePrefixes.foil, foil, 4),
                            GTUtility.getIntegratedCircuit(1) })),
                recipeItemId(mixedDust))
            .appendBalancedRecipe(
                prepareSourceRecipe(
                    ElectricImplosionCompressor,
                    OrbitalSourceResolver.require(ElectricImplosionCompressor, new ItemStack[] { wrapped })),
                recipeItemId(wrapped))
            .appendBalancedRecipe(
                prepareSourceRecipe(
                    ElectricImplosionCompressor,
                    OrbitalSourceResolver.require(
                        ElectricImplosionCompressor,
                        new ItemStack[] { nuggets },
                        Materials.Neutronium.getMolten(72))),
                recipeItemId(nuggets));
        data = foilProduction
            .appendBalancedRecipe(data, recipeItemId(GTOreDictUnificator.get(OrePrefixes.foil, foil, 1)))
            .withFullDustOutputs()
            .cancelReturnedResource(recipeItemId(foil.getDust(1)));
        if (foil == Materials.TungstenCarbide) {
            return prepareSourceRecipe(
                MixerNonCell,
                OrbitalSourceResolver
                    .require(
                        MixerNonCell,
                        new ItemStack[] { Materials.Tungsten.getDust(1), Materials.Carbon.getDust(1),
                            GTUtility.getIntegratedCircuit(1) }))
                                .appendBalancedRecipe(data, recipeItemId(foil.getDust(1)));
        }
        data = prepareSourceRecipe(
            MixerNonCell,
            OrbitalSourceResolver
                .require(
                    MixerNonCell,
                    new ItemStack[] { Materials.HSSG.getDust(6), Materials.Iridium.getDust(2),
                        Materials.Osmium.getDust(1), GTUtility.getIntegratedCircuit(2) }))
                            .appendBalancedRecipe(data, recipeItemId(foil.getDust(1)));
        data = prepareSourceRecipe(
            MixerNonCell,
            OrbitalSourceResolver.require(
                MixerNonCell,
                new ItemStack[] { Materials.TungstenSteel.getDust(5), Materials.Chrome.getDust(1),
                    Materials.Molybdenum.getDust(2), Materials.Vanadium.getDust(1),
                    GTUtility.getIntegratedCircuit(1) }))
                        .appendBalancedRecipe(data, recipeItemId(Materials.HSSG.getDust(1)));
        return prepareSourceRecipe(
            MixerNonCell,
            OrbitalSourceResolver.require(
                MixerNonCell,
                new ItemStack[] { Materials.Tungsten.getDust(1), Materials.Steel.getDust(1),
                    GTUtility.getIntegratedCircuit(1) }))
                        .appendBalancedRecipe(data, recipeItemId(Materials.TungstenSteel.getDust(1)));
    }

    private static void registerCatalysts(OrbitalRecipeCatalog catalog, Fluid moltenCatalyst) {
        var raw = recipeItemId(ItemRefer.Raw_Atomic_Separation_Catalyst.get(1));
        var orundum = recipeItemId(GGMaterial.orundum.get(OrePrefixes.dust, 1));
        var ingot = GGMaterial.atomicSeparationCatalyst.get(OrePrefixes.ingot, 1);
        RecipeData catalyst = prepareSourceRecipe(
            ElectricImplosionCompressor,
            OrbitalSourceResolver.require(
                ElectricImplosionCompressor,
                new ItemStack[] { GGMaterial.orundum.get(OrePrefixes.dust, 4), GTUtility.getIntegratedCircuit(1) }))
                    .appendBalancedRecipe(
                        prepareSourceRecipe(
                            Compressor,
                            OrbitalSourceResolver
                                .require(Compressor, new ItemStack[] { GGMaterial.orundum.get(OrePrefixes.gem, 9) })),
                        recipeItemId(GGMaterial.orundum.get(OrePrefixes.gem, 1)))
                    .appendBalancedRecipe(
                        prepareSourceRecipe(
                            Cutter,
                            OrbitalSourceResolver.require(
                                Cutter,
                                new ItemStack[] { GGMaterial.orundum.get(OrePrefixes.block, 1) },
                                Materials.Lubricant.getFluid(1_000))),
                        recipeItemId(GGMaterial.orundum.get(OrePrefixes.block, 1)))
                    .appendBalancedRecipe(
                        prepareSourceRecipe(
                            BlastFurnace,
                            OrbitalSourceResolver.require(
                                BlastFurnace,
                                new ItemStack[] { GGMaterial.orundum.get(OrePrefixes.plate, 2),
                                    ItemRefer.Raw_Atomic_Separation_Catalyst.get(4) },
                                Materials.Plutonium.getMolten(144))),
                        recipeItemId(GGMaterial.orundum.get(OrePrefixes.plate, 1)))
                    .appendBalancedRecipe(
                        prepareSourceRecipe(
                            VacuumFreezer,
                            OrbitalSourceResolver.require(
                                VacuumFreezer,
                                new ItemStack[] { GGMaterial.atomicSeparationCatalyst.get(OrePrefixes.ingotHot, 1) })),
                        recipeItemId(GGMaterial.atomicSeparationCatalyst.get(OrePrefixes.ingotHot, 1)))
                    .withFullDustOutputs();
        catalyst = prepareSourceRecipe(
            FluidExtractor,
            OrbitalSourceResolver.require(FluidExtractor, new ItemStack[] { Materials.Plutonium.getDust(1) }))
                .appendBalancedRecipe(catalyst, GTUtility.FluidId.create(Materials.Plutonium.getMolten(1)));
        catalyst = catalyst.appendBalancedRecipe(
            prepareSourceRecipe(
                FluidExtractor,
                OrbitalSourceResolver.require(FluidExtractor, new ItemStack[] { ingot })),
            recipeItemId(ingot));
        var naquadahSmelting = OrbitalSourceResolver.require(
            BlastFurnace,
            new ItemStack[] { Materials.Naquadah.getDust(1), GTUtility.getIntegratedCircuit(11) },
            WerkstoffLoader.Xenon.getFluidOrGas(1_000));
        RecipeData moltenNaquadah = prepareSourceRecipe(BlastFurnace, naquadahSmelting).appendBalancedRecipe(
            prepareSourceRecipe(VacuumFreezer, OrbitalSourceResolver.require(VacuumFreezer, naquadahSmelting.mOutputs)),
            recipeItemId(naquadahSmelting.mOutputs[0]))
            .appendBalancedRecipe(
                prepareSourceRecipe(
                    FluidExtractor,
                    OrbitalSourceResolver.require(FluidExtractor, new ItemStack[] { Materials.Naquadah.getIngots(1) })),
                recipeItemId(Materials.Naquadah.getIngots(1)));
        ItemStack[][] rawInputs = { { Materials.Blaze.getDust(32), Materials.Firestone.getDust(4) },
            { Materials.Draconium.getDust(4), Materials.Quantium.getDust(4) },
            { Materials.Ardite.getDust(4), Materials.Manyullyn.getDust(4) } };
        for (ItemStack first : rawInputs[0]) {
            for (ItemStack second : rawInputs[1]) {
                for (ItemStack third : rawInputs[2]) {
                    RecipeData data = moltenNaquadah
                        .appendBalancedRecipe(
                            prepareSourceRecipe(
                                MixerNonCell,
                                OrbitalSourceResolver.require(
                                    MixerNonCell,
                                    new ItemStack[] { first, second, third, GTUtility.getIntegratedCircuit(4) },
                                    Materials.Naquadah.getMolten(288))),
                            GTUtility.FluidId.create(Materials.Naquadah.getMolten(1)))
                        .appendBalancedRecipe(catalyst, raw);
                    catalog.registerAlternativeChain(
                        PREPARATION_TAG,
                        orundum,
                        new Object[] { moltenCatalyst },
                        catalog.markPreparedRecipe(FluidExtractor, orundum, moltenCatalyst, data));
                }
            }
        }
    }

}
