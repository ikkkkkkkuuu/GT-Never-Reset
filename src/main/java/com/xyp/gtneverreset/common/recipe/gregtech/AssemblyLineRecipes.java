package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.util.GTRecipeConstants.RESEARCH_ITEM;
import static gregtech.api.util.GTRecipeConstants.SCANNING;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import goodgenerator.items.GGMaterial;
import goodgenerator.util.ItemRefer;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe.GTRecipe_WithAlt;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gregtech.api.util.GTRecipeConstants;
import gregtech.api.util.recipe.Scanning;
import gtPlusPlus.core.fluids.GTPPFluids;
import gtPlusPlus.core.material.MaterialMisc;
import gtPlusPlus.core.material.MaterialsAlloy;
import gtPlusPlus.core.material.MaterialsElements;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;
import tectech.recipe.TTRecipeAdder;
import tectech.thing.CustomItemList;

public final class AssemblyLineRecipes {

    private AssemblyLineRecipes() {}

    public static void register() {
        spacetimeAssemblyLineUnit();
        registerLightHunterStation();
        registerSatelliteFactories();
        registerSatelliteUpgrades();
        registerArcaneStarChart();
        registerMegaElectricBlastFurnace();
        registerGtlQuantumComputer();
        registerCrossRecipeElementReplicator();
    }

    private static void registerArcaneStarChart() {
        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, ItemList.Field_Generator_UHV.get(1))
            .metadata(SCANNING, new Scanning(20 * 60, TierEU.RECIPE_UHV))
            .itemInputs(
                CustomItemList.Machine_Multi_EyeOfHarmony.get(64),
                ItemList.Hull_UEV.get(4),
                ItemList.Field_Generator_UEV.get(8),
                ItemList.Sensor_UEV.get(16),
                ItemList.Emitter_UEV.get(16),
                new Object[] { OrePrefixes.circuit.get(Materials.UEV), 16 },
                GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.Infinity, 8),
                ItemList.Casing_Advanced_Iridium.get(32),
                ItemList.Casing_Fusion_Coil.get(16),
                GTOreDictUnificator.get(OrePrefixes.wireGt08, Materials.SuperconductorUEV, 16))
            .fluidInputs(MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(18_432))
            .itemOutputs(GTNRItemList.ArcaneStarChart.get(1))
            .duration(20 * 60 * 4)
            .eut(TierEU.RECIPE_UMV)
            .addTo(GTRecipeConstants.AssemblyLine);
    }

    private static void registerMegaElectricBlastFurnace() {
        TTRecipeAdder.addResearchableAssemblylineRecipe(
            ItemList.LargeNaquadahReactor.get(1),
            256_000,
            64,
            (int) TierEU.RECIPE_UEV,
            4,
            new Object[] { GregtechItemList.Machine_Adv_BlastFurnace.get(64),
                GregtechItemList.Machine_Adv_BlastFurnace.get(64),
                GregtechItemList.Industrial_AlloyBlastSmelter.get(64),
                GregtechItemList.Industrial_AlloyBlastSmelter.get(64),
                GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.BlackPlutonium, 4),
                GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.Infinity, 4),
                MaterialsAlloy.ABYSSAL.getPlateDense(4), MaterialsAlloy.CINOBITE.getPlateDense(4),
                ItemList.Electric_Pump_UIV.get(16), ItemList.Electric_Piston_UIV.get(16),
                ItemList.Hatch_Energy_UIV.get(8), ItemList.Transformer_UIV_UEV.get(8),
                new Object[] { OrePrefixes.circuit.get(Materials.UIV), 16 },
                GTOreDictUnificator.get(OrePrefixes.block, Materials.Neutronium, 64),
                GTOreDictUnificator.get(OrePrefixes.wireGt16, Materials.SuperconductorUEV, 16),
                GTOreDictUnificator.get(OrePrefixes.wireGt16, Materials.SuperconductorUIV, 16) },
            new FluidStack[] { MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(144 * 100),
                Materials.CosmicNeutronium.getMolten(144 * 400), Materials.TranscendentMetal.getMolten(144 * 80),
                GGMaterial.tairitsu.getMolten(144 * 40) },
            GTNRItemList.MegaElectricBlastFurnace.get(1),
            20 * 60 * 5,
            (int) TierEU.RECIPE_UIV);
    }

    private static void registerGtlQuantumComputer() {
        TTRecipeAdder.addResearchableAssemblylineRecipe(
            CustomItemList.rack_Hatch.get(1),
            128_000,
            128,
            (int) TierEU.RECIPE_UV,
            2,
            new Object[] { CustomItemList.Machine_Multi_Computer.get(1), CustomItemList.eM_Computer_Bus.get(16),
                ItemList.Field_Generator_UHV.get(4), ItemList.Sensor_UHV.get(8), ItemList.Emitter_UHV.get(8),
                new Object[] { OrePrefixes.circuit.get(Materials.UHV), 8 },
                GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.Infinity, 4),
                GTOreDictUnificator.get(OrePrefixes.wireGt04, Materials.SuperconductorUHV, 16) },
            new FluidStack[] { MaterialsAlloy.INDALLOY_140.getFluidStack(9_216),
                new FluidStack(GTPPFluids.Cryotheum, 16_000) },
            GTNRItemList.GtlQuantumComputer.get(1),
            20 * 60 * 2,
            (int) TierEU.RECIPE_UHV);
    }

    private static void registerCrossRecipeElementReplicator() {
        ItemStack researchItem = ItemList.ReplicatorZPM.get(1);
        ItemStack output = GTNRItemList.CrossRecipeElementReplicator.get(1);
        int scanDuration = 20 * 60 * 2;
        int voltage = (int) TierEU.RECIPE_ZPM;
        // The standard Assembly Line adder requires a fluid input.
        GTRecipe_WithAlt ingredients = GTValues.RA.stdBuilder()
            .itemInputs(
                ItemList.ReplicatorZPM.get(16),
                ItemList.Hull_ZPM.get(8),
                ItemList.ScannerZPM.get(1),
                ItemList.Field_Generator_ZPM.get(16),
                ItemList.Electric_Pump_ZPM.get(24),
                new Object[] { OrePrefixes.circuit.get(Materials.ZPM), 32 },
                GTOreDictUnificator.get(OrePrefixes.pipeMedium, Materials.Naquadah, 16),
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.NaquadahAlloy, 32),
                GTOreDictUnificator.get(OrePrefixes.stickLong, Materials.NaquadahAlloy, 16),
                GTOreDictUnificator.get(OrePrefixes.wireGt04, Materials.SuperconductorZPM, 16))
            .itemOutputs(output)
            .duration(20 * 60)
            .eut(voltage)
            .buildWithAlt()
            .orElseThrow(() -> new IllegalStateException("invalid cross-recipe element replicator ingredients"));
        RecipeAssemblyLine recipe = new RecipeAssemblyLine(
            researchItem,
            scanDuration,
            voltage,
            ingredients.mInputs,
            GTValues.emptyFluidStackArray,
            output,
            ingredients.mDuration,
            ingredients.mEUt);
        recipe.mOreDictAlt = ingredients.mOreDictAlt;
        RecipeAssemblyLine.sAssemblylineRecipes.add(recipe);

        GTValues.RA.stdBuilder()
            .itemInputs(researchItem)
            .itemOutputs(output)
            .special(recipe.newDataStickForNEI("Writes Research result", 1))
            .duration(scanDuration)
            .eut(voltage)
            .specialValue(-201)
            .ignoreCollision()
            .fake()
            .addTo(RecipeMaps.scannerFakeRecipes);
        RecipeMaps.assemblylineVisualRecipes.addFakeRecipe(
            false,
            recipe.mInputs,
            new ItemStack[] { output },
            new ItemStack[] { recipe.newDataStickForNEI("Reads Research result", 0) },
            recipe.mFluidInputs,
            null,
            recipe.mDuration,
            recipe.mEUt,
            0,
            recipe.mOreDictAlt,
            null,
            false);
    }

    private static void registerLightHunterStation() {
        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, ItemList.SpaceElevatorController.get(1))
            .metadata(SCANNING, new Scanning(2400, TierEU.RECIPE_UXV))
            .itemInputs(
                CustomItemList.Machine_Multi_Research.get(16),
                ItemList.MiningDroneUHV.get(64),
                ItemList.MiningDroneUEV.get(64),
                ItemList.MiningDroneUIV.get(64),
                ItemList.MiningDroneUMV.get(64),
                ItemList.MiningDroneUXV.get(64),
                ItemList.SpaceElevatorModuleMinerT3.get(64),
                GTOreDictUnificator.get(OrePrefixes.circuit, Materials.UXV, 32),
                ItemList.Energy_Cluster.get(64),
                GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.Infinity, 16),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Tritanium, 16),
                ItemList.Gravistar.get(16))
            .fluidInputs(
                MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(1600000),
                Materials.UUMatter.getFluid(1600000),
                Materials.TranscendentMetal.getMolten(1600000))
            .itemOutputs(GTNRItemList.LightHunterSpaceStation.get(1))
            .duration(2400)
            .eut(TierEU.RECIPE_UXV)
            .addTo(GTRecipeConstants.AssemblyLine);
    }

    private static void registerSatelliteFactories() {
        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, GregtechItemList.Industrial_Mixer.get(1))
            .metadata(SCANNING, new Scanning(1200, TierEU.RECIPE_UXV))
            .itemInputs(
                GregtechItemList.Industrial_PlatePress.get(16),
                GregtechItemList.Industrial_WireFactory.get(16),
                ItemList.Machine_Multi_IndustrialElectromagneticSeparator.get(16),
                GregtechItemList.Industrial_Extruder.get(16),
                GregtechItemList.Industrial_Mixer.get(4),
                GTOreDictUnificator.get(OrePrefixes.circuit, Materials.UXV, 32),
                ItemList.Energy_Cluster.get(1),
                ItemList.Emitter_UXV.get(16),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.CosmicNeutronium, 16),
                MaterialsAlloy.BLACK_TITANIUM.getPlate(32),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Infinity, 16),
                MaterialsAlloy.CINOBITE.getPlate(32))
            .fluidInputs(
                MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(16000),
                Materials.UUMatter.getFluid(16000),
                Materials.Cerium.getMolten(16000))
            .itemOutputs(GTNRItemList.MetalFormingSatelliteMkI.get(1))
            .duration(1200)
            .eut(TierEU.RECIPE_UXV)
            .addTo(GTRecipeConstants.AssemblyLine);

        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, GregtechItemList.Industrial_Centrifuge.get(1))
            .metadata(SCANNING, new Scanning(1200, TierEU.RECIPE_UXV))
            .itemInputs(
                ItemList.ChemicalBathUMV.get(64),
                GregtechItemList.Industrial_Sifter.get(64),
                GregtechItemList.Industrial_Centrifuge.get(64),
                ItemList.Machine_Multi_IndustrialElectromagneticSeparator.get(16),
                GregtechItemList.Controller_Vacuum_Furnace.get(16),
                GregtechItemList.Industrial_Electrolyzer.get(16),
                GTOreDictUnificator.get(OrePrefixes.circuit, Materials.UXV, 32),
                ItemList.Energy_Cluster.get(1),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Enderium, 16),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Osmiridium, 16),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Trinium, 16),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Quantium, 16))
            .fluidInputs(
                MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(16000),
                Materials.UUMatter.getFluid(16000),
                Materials.Neutronium.getMolten(16000))
            .itemOutputs(GTNRItemList.MineralProcessingSatelliteMkI.get(1))
            .duration(1200)
            .eut(TierEU.RECIPE_UXV)
            .addTo(GTRecipeConstants.AssemblyLine);

        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, ItemList.SpaceElevatorModulePumpT3.get(1))
            .metadata(SCANNING, new Scanning(1200, TierEU.RECIPE_UXV))
            .itemInputs(
                ItemList.AutoclaveUMV.get(16),
                ItemList.Machine_Multi_IndustrialExtractor.get(16),
                GregtechItemList.Machine_Adv_DistillationTower.get(16),
                ItemList.FluidHeaterUMV.get(16),
                ItemList.Machine_Multi_IndustrialBrewery.get(64),
                ItemList.Distillation_Tower.get(64),
                GTOreDictUnificator.get(OrePrefixes.circuit, Materials.UXV, 32),
                ItemList.Energy_Cluster.get(1),
                MaterialsElements.STANDALONE.CELESTIAL_TUNGSTEN.getPlate(32),
                MaterialsElements.STANDALONE.ASTRAL_TITANIUM.getPlate(32),
                MaterialsElements.getInstance().RHENIUM.getPlate(32),
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Neutronium, 32))
            .fluidInputs(
                MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(16000),
                Materials.UUMatter.getFluid(16000),
                MaterialsElements.STANDALONE.HYPOGEN.getFluidStack(16000))
            .itemOutputs(GTNRItemList.FluidProcessingSatelliteMkI.get(1))
            .duration(1200)
            .eut(TierEU.RECIPE_UXV)
            .addTo(GTRecipeConstants.AssemblyLine);

        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, ItemRefer.Precise_Assembler.get(1))
            .metadata(SCANNING, new Scanning(1200, TierEU.RECIPE_UXV))
            .itemInputs(
                ItemList.Machine_Multi_Canner.get(16),
                ItemList.Machine_Multi_IndustrialElectromagneticSeparator.get(16),
                ItemList.AssemblingMachineUMV.get(16),
                ItemRefer.Precise_Assembler.get(64),
                GregtechItemList.Industrial_Arc_Furnace.get(64),
                GTOreDictUnificator.get(OrePrefixes.circuit, Materials.UXV, 32),
                ItemList.Energy_Cluster.get(1),
                ItemList.Field_Generator_UXV.get(16),
                MaterialsAlloy.HASTELLOY_C276.getPlate(32),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.DraconiumAwakened, 16),
                MaterialsAlloy.HASTELLOY_X.getPlate(32),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Infinity, 16))
            .fluidInputs(
                MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(16000),
                Materials.UUMatter.getFluid(16000),
                Materials.TranscendentMetal.getMolten(16000))
            .itemOutputs(GTNRItemList.AssemblySatelliteMkI.get(1))
            .duration(1200)
            .eut(TierEU.RECIPE_UXV)
            .addTo(GTRecipeConstants.AssemblyLine);
    }

    private static void registerSatelliteUpgrades() {
        GTNRItemList[][] families = {
            { GTNRItemList.MetalFormingSatelliteMkI, GTNRItemList.MetalFormingSatelliteMkII,
                GTNRItemList.MetalFormingSatelliteMkIII, GTNRItemList.MetalFormingSatelliteMkIV },
            { GTNRItemList.MineralProcessingSatelliteMkI, GTNRItemList.MineralProcessingSatelliteMkII,
                GTNRItemList.MineralProcessingSatelliteMkIII, GTNRItemList.MineralProcessingSatelliteMkIV },
            { GTNRItemList.FluidProcessingSatelliteMkI, GTNRItemList.FluidProcessingSatelliteMkII,
                GTNRItemList.FluidProcessingSatelliteMkIII, GTNRItemList.FluidProcessingSatelliteMkIV },
            { GTNRItemList.AssemblySatelliteMkI, GTNRItemList.AssemblySatelliteMkII,
                GTNRItemList.AssemblySatelliteMkIII, GTNRItemList.AssemblySatelliteMkIV } };
        for (GTNRItemList[] family : families) {
            for (int grade = 1; grade < family.length; grade++) {
                int count = 1 << grade;
                GTValues.RA.stdBuilder()
                    .metadata(RESEARCH_ITEM, family[grade - 1].get(1))
                    .metadata(SCANNING, new Scanning(1200 * count, TierEU.RECIPE_UXV))
                    .itemInputs(
                        family[grade - 1].get(1),
                        ItemList.Field_Generator_UXV.get(count),
                        ItemList.Emitter_UXV.get(count),
                        new Object[] { OrePrefixes.circuit.get(Materials.UXV), 8 * count })
                    .fluidInputs(
                        Materials.SpaceTime.getMolten(2304 * count),
                        Materials.UUMatter.getFluid(16000 * count))
                    .itemOutputs(family[grade].get(1))
                    .eut(TierEU.RECIPE_UXV)
                    .duration(1200 * count)
                    .addTo(GTRecipeConstants.AssemblyLine);
            }
        }
    }

    private static void spacetimeAssemblyLineUnit() {
        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, ItemList.Casing_Assembler.get(1))
            .metadata(SCANNING, new Scanning(2400, TierEU.RECIPE_UHV))
            .itemInputs(
                GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.Adamantium, 1),
                ItemList.Casing_Assembler.get(1),
                ItemRefer.Precise_Electronic_Unit_T4.get(1),
                ItemList.Robot_Arm_UHV.get(1),
                Materials.Neutronium.getNanite(1),
                ItemList.Circuit_Chip_Optical.get(6),
                new Object[] { OrePrefixes.circuit.get(Materials.UEV), 2 },
                GTOreDictUnificator.get(OrePrefixes.gearGt, Materials.BlueSteel, 4),
                GTOreDictUnificator.get(OrePrefixes.gearGt, Materials.RedSteel, 4),
                ItemList.Robot_Arm_ZPM.get(4),
                MaterialsAlloy.PIKYONIUM.getPlateDouble(6))
            .fluidInputs(
                Materials.LiquidCrystalKevlar.getFluid(5760),
                MaterialsAlloy.ABYSSAL.getFluidStack(1296),
                MaterialsAlloy.INCOLOY_MA956.getFluidStack(1296),
                MaterialsAlloy.PIKYONIUM.getFluidStack(1296))
            .itemOutputs(Variant.SPACETIME_ASSEMBLY_LINE_UNIT.stack(1))
            .duration(400)
            .eut(TierEU.RECIPE_UHV)
            .addTo(GTRecipeConstants.AssemblyLine);
    }

}
