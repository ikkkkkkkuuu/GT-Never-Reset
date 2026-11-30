package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.enums.GTValues.VP;
import static gregtech.api.enums.TierEU.RECIPE_LV;
import static gregtech.api.recipe.RecipeMaps.assemblerRecipes;
import static gregtech.api.util.GTModHandler.getModItem;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.gtnewhorizon.cropsnh.api.CropsNHItemList;
import com.gtnewhorizon.cropsnh.init.CropsNHFluids;
import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;
import com.xyp.gtneverreset.config.ChaosConfig;
import com.xyp.gtneverreset.loader.BlockLoader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.ModsItemlist;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.common.Optional;
import gregtech.api.casing.Casings;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.Mods;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;
import gtPlusPlus.core.material.MaterialsAlloy;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;

public final class AssemblerRecipes {

    private static final int UPGRADE_CIRCUIT = 24;
    private static final int MODULE_CIRCUIT = 19;

    public static void register() {
        registerLightHunterCasings();
        if (ChaosConfig.enableBottleInChaos) {
            registerChaosPhotonUpgrades();
            registerChaosCasings();
            registerBottleInChaosRecipes();
        }
        GTRecipeBuilder.builder()
            .itemInputs(
                GTOreDictUnificator.get(OrePrefixes.wireFine, Materials.Copper, 32),
                ItemList.GalliumArsenideCrystal.get(1))
            .circuit(4)
            .fluidInputs(Materials.Glass.getMolten(2304))
            .itemOutputs(ItemList.Circuit_Parts_Diode.get(16))
            .duration(240 * SECONDS)
            .eut(RECIPE_LV)
            .addTo(assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(
                ItemList.Hatch_DataAccess_EV.get(1),
                ModsItemlist.MEInterface.get(1),
                ItemList.Hull_IV.get(1),
                new Object[] { OrePrefixes.circuit.get(Materials.IV), 2 },
                ItemList.Sensor_IV.get(1),
                ItemList.Emitter_IV.get(1))
            .fluidInputs(Materials.SolderingAlloy.getMolten(576))
            .itemOutputs(GTNRItemList.MEDataAccessHatch.get(1))
            .duration(20 * SECONDS)
            .eut(TierEU.RECIPE_IV)
            .addTo(assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(ItemList.Hatch_Input_MV.get(1), ItemList.FluidRegulator_MV.get(1))
            .itemOutputs(GregtechItemList.Hatch_Air_Intake_Atmospheric.get(1))
            .duration(10 * SECONDS)
            .eut(TierEU.RECIPE_MV)
            .addTo(assemblerRecipes);
        registerPatternInputRecipes();
        registerMaxCapacityMEOutputRecipes();
        registerSuperAdvancedMEInputRecipes();
        registerModuleHatchRecipes();
        registerLargeFurnaceRecipes();
        registerUniversalJointFactoryRecipe();
        registerHadronCatalyticRefineryRecipe();
        registerPetrochemicalPlantRecipe();
        registerWoodChemicalPlantRecipe();
        registerPlatinumProcessingPlantRecipe();
        if (GTNRItemList.LargeBeeBreeder.hasBeenSet()) registerLargeBeeBreederRecipes();
        if (GTNRItemList.LargeCropBreeder.hasBeenSet()) registerLargeCropBreederRecipes();
        registerFluxConnectorRecipes();
        registerEndCrystalResonatorRecipes();
        registerSingularityDataHubRecipes();
        registerOreProcessorRecipe();
        registerModernFluidMachineRecipes();
    }

    private static void registerSuperAdvancedMEInputRecipes() {
        GTRecipeBuilder.builder()
            .itemInputs(
                ItemList.Hatch_Input_ME_Advanced.get(1),
                new Object[] { OrePrefixes.circuit.get(Materials.LV), 2 },
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Aluminium, 2))
            .itemOutputs(GTNRItemList.SuperAdvancedMEInputHatch.get(1))
            .duration(5 * SECONDS)
            .eut(RECIPE_LV)
            .addTo(assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(
                ItemList.Hatch_Input_Bus_ME_Advanced.get(1),
                new Object[] { OrePrefixes.circuit.get(Materials.LV), 2 },
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Aluminium, 2))
            .itemOutputs(GTNRItemList.SuperAdvancedMEInputBus.get(1))
            .duration(5 * SECONDS)
            .eut(RECIPE_LV)
            .addTo(assemblerRecipes);
    }

    private static void registerOreProcessorRecipe() {
        GTRecipeBuilder.builder()
            .itemInputs(
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Copper, 4),
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Aluminium, 4),
                new Object[] { OrePrefixes.circuit.get(Materials.LV), 4 },
                GTUtility.getIntegratedCircuit(24))
            .itemOutputs(GTNRItemList.LargeOreProcessor.get(1))
            .duration(200)
            .eut(32)
            .addTo(RecipeMaps.assemblerRecipes);
    }

    private static void registerModernFluidMachineRecipes() {
        ItemList[] pumps = { ItemList.Electric_Pump_LV, ItemList.Electric_Pump_MV, ItemList.Electric_Pump_HV,
            ItemList.Electric_Pump_EV, ItemList.Electric_Pump_IV, ItemList.Electric_Pump_LuV,
            ItemList.Electric_Pump_ZPM, ItemList.Electric_Pump_UV };
        ItemList[] mixers = { ItemList.Machine_LV_Mixer, ItemList.Machine_MV_Mixer, ItemList.Machine_HV_Mixer,
            ItemList.Machine_EV_Mixer, ItemList.Machine_IV_Mixer, ItemList.MixerLuV, ItemList.MixerZPM,
            ItemList.MixerUV };
        ItemList[] electrolyzers = { ItemList.Machine_LV_Electrolyzer, ItemList.Machine_MV_Electrolyzer,
            ItemList.Machine_HV_Electrolyzer, ItemList.Machine_EV_Electrolyzer, ItemList.Machine_IV_Electrolyzer,
            ItemList.ElectrolyzerLuV, ItemList.ElectrolyzerZPM, ItemList.ElectrolyzerUV };
        ItemList[] chemicalReactors = { ItemList.Machine_LV_ChemicalReactor, ItemList.Machine_MV_ChemicalReactor,
            ItemList.Machine_HV_ChemicalReactor, ItemList.Machine_EV_ChemicalReactor,
            ItemList.Machine_IV_ChemicalReactor, ItemList.ChemicalReactorLuV, ItemList.ChemicalReactorZPM,
            ItemList.ChemicalReactorUV };
        ItemList[] centrifuges = { ItemList.Machine_LV_Centrifuge, ItemList.Machine_MV_Centrifuge,
            ItemList.Machine_HV_Centrifuge, ItemList.Machine_EV_Centrifuge, ItemList.Machine_IV_Centrifuge,
            ItemList.CentrifugeLuV, ItemList.CentrifugeZPM, ItemList.CentrifugeUV };
        for (int tier = VoltageIndex.LV; tier <= VoltageIndex.UV; tier++) {
            int index = tier - VoltageIndex.LV;
            registerUpgrade(mixers[index], pumps[index], GTNRItemList.MODERN_MIXERS[tier].get(1), tier);
            registerUpgrade(electrolyzers[index], pumps[index], GTNRItemList.MODERN_ELECTROLYZERS[tier].get(1), tier);
            registerUpgrade(
                chemicalReactors[index],
                pumps[index],
                GTNRItemList.MODERN_CHEMICAL_REACTORS[tier].get(1),
                tier);
            registerUpgrade(centrifuges[index], pumps[index], GTNRItemList.MODERN_CENTRIFUGES[tier].get(1), tier);
        }
    }

    private static void registerUpgrade(ItemList original, ItemList pump, ItemStack result, int tier) {
        GTValues.RA.stdBuilder()
            .itemInputs(original.get(1), pump.get(2))
            .circuit(UPGRADE_CIRCUIT)
            .fluidInputs(Materials.Tin.getMolten(144))
            .itemOutputs(result.copy())
            .duration(10 * GTRecipeBuilder.SECONDS)
            .eut(GTValues.VP[tier])
            .addTo(RecipeMaps.assemblerRecipes);
    }

    private static void registerPatternInputRecipes() {
        GTRecipeBuilder.builder()
            .itemInputs(
                ItemList.Hatch_Input_Bus_LV.get(1),
                new Object[] { OrePrefixes.circuit.get(Materials.LV), 2 },
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Aluminium, 2))
            .circuit(21)
            .itemOutputs(GTNRItemList.SuperMTEHatchCraftingInputME.get(1))
            .duration(5 * SECONDS)
            .eut(32)
            .addTo(assemblerRecipes);

        GTRecipeBuilder.builder()
            .itemInputs(
                GTNRItemList.SuperMTEHatchCraftingInputME.get(1),
                new Object[] { OrePrefixes.circuit.get(Materials.LV), 2 },
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Aluminium, 2))
            .circuit(23)
            .itemOutputs(GTNRItemList.CircuitMEPatternBuffer.get(1))
            .duration(5 * SECONDS)
            .eut(32)
            .addTo(assemblerRecipes);

        GTRecipeBuilder.builder()
            .itemInputs(
                GTNRItemList.CircuitMEPatternBuffer.get(1),
                new Object[] { OrePrefixes.circuit.get(Materials.LV), 2 },
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Aluminium, 2))
            .circuit(24)
            .itemOutputs(GTNRItemList.CrossRecipeMEPatternBuffer.get(1))
            .duration(5 * SECONDS)
            .eut(32)
            .addTo(assemblerRecipes);

        GTRecipeBuilder.builder()
            .itemInputs(
                ItemList.Hatch_Input_Bus_LV.get(1),
                new Object[] { OrePrefixes.circuit.get(Materials.LV), 2 },
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Aluminium, 2))
            .circuit(23)
            .itemOutputs(GTNRItemList.SuperMTEHatchCraftingInputSlave.get(1))
            .duration(5 * SECONDS)
            .eut(32)
            .addTo(assemblerRecipes);

        GTRecipeBuilder.builder()
            .itemInputs(
                GTNRItemList.SuperMTEHatchCraftingInputSlave.get(1),
                new Object[] { OrePrefixes.circuit.get(Materials.LV), 2 },
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Aluminium, 2))
            .circuit(23)
            .itemOutputs(GTNRItemList.CircuitMEPatternMirror.get(1))
            .duration(5 * SECONDS)
            .eut(32)
            .addTo(assemblerRecipes);

        GTRecipeBuilder.builder()
            .itemInputs(
                GTNRItemList.CircuitMEPatternMirror.get(1),
                new Object[] { OrePrefixes.circuit.get(Materials.LV), 2 },
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Aluminium, 2))
            .circuit(24)
            .itemOutputs(GTNRItemList.CrossRecipeMEPatternMirror.get(1))
            .duration(5 * SECONDS)
            .eut(32)
            .addTo(assemblerRecipes);
    }

    /** Adds upgrades that retain the ordinary ME output bus and hatch as crafting prerequisites. */
    private static void registerMaxCapacityMEOutputRecipes() {
        GTRecipeBuilder.builder()
            .itemInputs(
                ItemList.Hatch_Output_Bus_ME.get(1L),
                new Object[] { OrePrefixes.circuit.get(Materials.LV), 2 },
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Aluminium, 2))
            .itemOutputs(GTNRItemList.MaxCapacityMEOutputBus.get(1))
            .duration(5 * SECONDS)
            .eut(RECIPE_LV)
            .addTo(assemblerRecipes);

        GTRecipeBuilder.builder()
            .itemInputs(
                ItemList.Hatch_Output_ME.get(1L),
                new Object[] { OrePrefixes.circuit.get(Materials.LV), 2 },
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Aluminium, 2))
            .itemOutputs(GTNRItemList.MaxCapacityMEOutputHatch.get(1))
            .duration(5 * SECONDS)
            .eut(RECIPE_LV)
            .addTo(assemblerRecipes);

        GTRecipeBuilder.builder()
            .itemInputs(GTNRItemList.MaxCapacityMEOutputBus.get(1), GTNRItemList.MaxCapacityMEOutputHatch.get(1))
            .itemOutputs(GTNRItemList.MEOutputAssembly.get(1))
            .duration(5 * SECONDS)
            .eut(RECIPE_LV)
            .addTo(assemblerRecipes);
    }

    private static void registerModuleHatchRecipes() {
        Materials[] materials = { Materials.Steel, Materials.Aluminium, Materials.StainlessSteel, Materials.Titanium,
            Materials.TungstenSteel, Materials.Chrome, Materials.Iridium, Materials.Osmium };
        Materials[] circuits = { Materials.LV, Materials.MV, Materials.HV, Materials.EV, Materials.IV, Materials.LuV,
            Materials.ZPM, Materials.SuperconductorUHV };
        ItemList[] hulls = { ItemList.Hull_LV, ItemList.Hull_MV, ItemList.Hull_HV, ItemList.Hull_EV, ItemList.Hull_IV,
            ItemList.Hull_LuV, ItemList.Hull_ZPM, ItemList.Hull_UV };
        ItemList[] robotArms = { ItemList.Robot_Arm_LV, ItemList.Robot_Arm_MV, ItemList.Robot_Arm_HV,
            ItemList.Robot_Arm_EV, ItemList.Robot_Arm_IV, ItemList.Robot_Arm_LuV, ItemList.Robot_Arm_ZPM,
            ItemList.Robot_Arm_UV };
        ItemList[] conveyors = { ItemList.Conveyor_Module_LV, ItemList.Conveyor_Module_MV, ItemList.Conveyor_Module_HV,
            ItemList.Conveyor_Module_EV, ItemList.Conveyor_Module_IV, ItemList.Conveyor_Module_LuV,
            ItemList.Conveyor_Module_ZPM, ItemList.Conveyor_Module_UV };
        ItemList[] motors = { ItemList.Electric_Motor_LV, ItemList.Electric_Motor_MV, ItemList.Electric_Motor_HV,
            ItemList.Electric_Motor_EV, ItemList.Electric_Motor_IV, ItemList.Electric_Motor_LuV,
            ItemList.Electric_Motor_ZPM, ItemList.Electric_Motor_UV };
        ItemList[] pistons = { ItemList.Electric_Piston_LV, ItemList.Electric_Piston_MV, ItemList.Electric_Piston_HV,
            ItemList.Electric_Piston_EV, ItemList.Electric_Piston_IV, ItemList.Electric_Piston_LuV,
            ItemList.Electric_Piston_ZPM, ItemList.Electric_Piston_UV };
        ItemList[] emitters = { ItemList.Emitter_LV, ItemList.Emitter_MV, ItemList.Emitter_HV, ItemList.Emitter_EV,
            ItemList.Emitter_IV, ItemList.Emitter_LuV, ItemList.Emitter_ZPM, ItemList.Emitter_UV };
        ItemList[] sensors = { ItemList.Sensor_LV, ItemList.Sensor_MV, ItemList.Sensor_HV, ItemList.Sensor_EV,
            ItemList.Sensor_IV, ItemList.Sensor_LuV, ItemList.Sensor_ZPM, ItemList.Sensor_UV };

        for (int i = 0; i < GTNRItemList.STATIC_PARALLEL.length; i++) {
            GTValues.RA.stdBuilder()
                .itemInputs(
                    hulls[i].get(1),
                    new Object[] { OrePrefixes.circuit.get(circuits[i]), 2 },
                    robotArms[i].get(1),
                    conveyors[i].get(1),
                    GTOreDictUnificator.get(OrePrefixes.plate, materials[i], 2))
                .circuit(MODULE_CIRCUIT)
                .fluidInputs(Materials.Tin.getMolten(144))
                .itemOutputs(GTNRItemList.STATIC_PARALLEL[i].get(1))
                .eut(VP[i + 1])
                .duration(10 * (i + 1) * SECONDS)
                .addTo(assemblerRecipes);

            GTValues.RA.stdBuilder()
                .itemInputs(
                    hulls[i].get(1),
                    new Object[] { OrePrefixes.circuit.get(circuits[i]), 2 },
                    motors[i].get(2),
                    pistons[i].get(1),
                    GTOreDictUnificator.get(OrePrefixes.plate, materials[i], 2))
                .circuit(MODULE_CIRCUIT)
                .fluidInputs(Materials.Tin.getMolten(144))
                .itemOutputs(GTNRItemList.STATIC_SPEED[i].get(1))
                .eut(VP[i + 1])
                .duration(10 * (i + 1) * SECONDS)
                .addTo(assemblerRecipes);

            GTValues.RA.stdBuilder()
                .itemInputs(
                    hulls[i].get(1),
                    new Object[] { OrePrefixes.circuit.get(circuits[i]), 2 },
                    emitters[i].get(1),
                    sensors[i].get(1),
                    GTOreDictUnificator.get(OrePrefixes.plate, materials[i], 2))
                .circuit(MODULE_CIRCUIT)
                .fluidInputs(Materials.Tin.getMolten(144))
                .itemOutputs(GTNRItemList.POWER[i].get(1))
                .eut(VP[i + 1])
                .duration(10 * (i + 1) * SECONDS)
                .addTo(assemblerRecipes);

            GTValues.RA.stdBuilder()
                .itemInputs(
                    hulls[i].get(1),
                    new Object[] { OrePrefixes.circuit.get(circuits[i]), 4 },
                    robotArms[i].get(1),
                    sensors[i].get(1),
                    GTOreDictUnificator.get(OrePrefixes.plate, materials[i], 2))
                .circuit(MODULE_CIRCUIT)
                .fluidInputs(Materials.Tin.getMolten(144))
                .itemOutputs(GTNRItemList.THREAD[i].get(1))
                .eut(VP[i + 1])
                .duration(10 * (i + 1) * SECONDS)
                .addTo(assemblerRecipes);

            registerDynamicRecipe(
                i,
                GTNRItemList.STATIC_PARALLEL[i],
                GTNRItemList.DYNAMIC_PARALLEL[i],
                circuits[i],
                sensors[i]);
            registerDynamicRecipe(
                i,
                GTNRItemList.STATIC_SPEED[i],
                GTNRItemList.DYNAMIC_SPEED[i],
                circuits[i],
                sensors[i]);
        }
        registerOverclockRecipes(hulls, circuits, emitters, sensors);
    }

    private static void registerDynamicRecipe(int tierIndex, GTNRItemList staticModule, GTNRItemList dynamicModule,
        Materials circuit, ItemList sensor) {
        GTValues.RA.stdBuilder()
            .itemInputs(staticModule.get(1), new Object[] { OrePrefixes.circuit.get(circuit), 2 }, sensor.get(1))
            .circuit(MODULE_CIRCUIT)
            .itemOutputs(dynamicModule.get(1))
            .eut(VP[tierIndex + 1])
            .duration((tierIndex + 1) * SECONDS)
            .addTo(assemblerRecipes);
    }

    private static void registerOverclockRecipes(ItemList[] hulls, Materials[] circuits, ItemList[] emitters,
        ItemList[] sensors) {
        for (int i = 0; i < GTNRItemList.OVERCLOCK.length; i++) {
            ItemStack previousModule = i == 0 ? GTOreDictUnificator.get(OrePrefixes.wireGt02, Materials.Tin, 2)
                : GTNRItemList.OVERCLOCK[i - 1].get(1);
            GTValues.RA.stdBuilder()
                .itemInputs(
                    previousModule,
                    hulls[i].get(1),
                    new Object[] { OrePrefixes.circuit.get(circuits[i]), 4 },
                    emitters[i].get(2),
                    sensors[i].get(2))
                .circuit(MODULE_CIRCUIT)
                .fluidInputs(Materials.Tin.getMolten(144))
                .itemOutputs(GTNRItemList.OVERCLOCK[i].get(1))
                .eut(VP[i + 1])
                .duration(10 * (i + 1) * SECONDS)
                .addTo(assemblerRecipes);
        }
    }

    private static void registerBottleInChaosRecipes() {
        GTValues.RA.stdBuilder()
            .itemInputs(
                ItemList.Hull_IV.get(1),
                GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.TungstenSteel, 8),
                new Object[] { OrePrefixes.circuit.get(Materials.IV), 4 },
                ItemList.Field_Generator_IV.get(1),
                ItemList.Emitter_IV.get(2),
                ItemList.Sensor_IV.get(2))
            .fluidInputs(Materials.SolderingAlloy.getMolten(2304))
            .itemOutputs(GTNRItemList.BottleInChaos.get(1))
            .duration(60 * SECONDS)
            .eut(TierEU.RECIPE_IV)
            .addTo(assemblerRecipes);

        GTValues.RA.stdBuilder()
            .itemInputs(
                GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.Titanium, 1),
                new Object[] { OrePrefixes.circuit.get(Materials.EV), 2 },
                ItemList.Emitter_EV.get(2),
                ItemList.Tool_DataStick.get(1),
                ItemList.Circuit_Chip_Ram.get(16),
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Polytetrafluoroethylene, 8))
            .circuit(11)
            .fluidInputs(Materials.SolderingAlloy.getMolten(1152))
            .itemOutputs(GTNRItemList.ChaosStructureModule.get(1))
            .duration(30 * SECONDS)
            .eut(TierEU.RECIPE_EV)
            .addTo(assemblerRecipes);

        GTValues.RA.stdBuilder()
            .itemInputs(
                ItemList.Tool_DataStick.get(1),
                new Object[] { OrePrefixes.circuit.get(Materials.ZPM), 1 },
                ItemList.Circuit_Chip_Ram.get(4),
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Polybenzimidazole, 2))
            .circuit(1)
            .fluidInputs(MaterialsAlloy.INDALLOY_140.getFluidStack(144))
            .itemOutputs(GTNRItemList.ChaosPrototypeProtocol.get(1))
            .duration(20 * 30)
            .eut(TierEU.RECIPE_ZPM)
            .addTo(RecipeMaps.assemblerRecipes);

        Materials[] circuitTiers = { Materials.EV, Materials.IV, Materials.LuV, Materials.ZPM, Materials.UV };
        Materials[] structuralMaterials = { Materials.Titanium, Materials.TungstenSteel, Materials.HSSG,
            Materials.NaquadahAlloy, Materials.Neutronium };
        ItemList[] fieldGenerators = { ItemList.Field_Generator_EV, ItemList.Field_Generator_IV,
            ItemList.Field_Generator_LuV, ItemList.Field_Generator_ZPM, ItemList.Field_Generator_UV };
        GTNRItemList[] capacityBlocks = { GTNRItemList.ChaosCapacityTier1, GTNRItemList.ChaosCapacityTier2,
            GTNRItemList.ChaosCapacityTier3, GTNRItemList.ChaosCapacityTier4, GTNRItemList.ChaosCapacityTier5 };
        int[] batchSizes = { 16, 8, 4, 4, 4 };
        int[] durations = { 5, 5, 10, 10, 15 };
        for (int tier = 0; tier < capacityBlocks.length; tier++) {
            ItemStack base = tier == 0 ? GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.Titanium, 4)
                : capacityBlocks[tier - 1].get(batchSizes[tier]);
            GTValues.RA.stdBuilder()
                .itemInputs(
                    base,
                    new Object[] { OrePrefixes.circuit.get(circuitTiers[tier]), tier == 0 ? 4 : 8 },
                    fieldGenerators[tier].get(1),
                    ItemList.Circuit_Chip_Ram.get(16),
                    GTOreDictUnificator.get(OrePrefixes.plate, structuralMaterials[tier], 16),
                    GTOreDictUnificator.get(OrePrefixes.foil, Materials.Polytetrafluoroethylene, 16))
                .circuit(10)
                .fluidInputs(Materials.SolderingAlloy.getMolten(1152))
                .itemOutputs(capacityBlocks[tier].get(batchSizes[tier]))
                .duration(durations[tier] * SECONDS)
                .eut(VP[VoltageIndex.EV + tier])
                .addTo(assemblerRecipes);
        }
    }

    private static void registerLargeFurnaceRecipes() {
        GTValues.RA.stdBuilder()
            .itemInputs(
                ItemList.Machine_LV_E_Furnace.get(4),
                ItemList.Casing_SolidSteel.get(4),
                new Object[] { OrePrefixes.circuit.get(Materials.LV), 4 },
                Materials.Steel.getPlates(8))
            .itemOutputs(GTNRItemList.LargeFurnace.get(1))
            .duration(400)
            .eut(30)
            .addTo(RecipeMaps.assemblerRecipes);
    }

    private static void registerUniversalJointFactoryRecipe() {
        GTRecipeBuilder.builder()
            .itemInputs(
                ItemList.Machine_LV_Assembler.get(1),
                ItemList.Machine_LV_Compressor.get(1),
                ItemList.Casing_SolidSteel.get(4),
                ItemList.Electric_Motor_LV.get(4),
                new Object[] { OrePrefixes.circuit.get(Materials.LV), 8 },
                GTUtility.getIntegratedCircuit(23))
            .fluidInputs(Materials.Tin.getMolten(576))
            .itemOutputs(GTNRItemList.UniversalJointFactory.get(1))
            .duration(30 * SECONDS)
            .eut(RECIPE_LV)
            .addTo(assemblerRecipes);
    }

    private static void registerHadronCatalyticRefineryRecipe() {
        GTRecipeBuilder.builder()
            .itemInputs(
                ItemList.Machine_IV_Mixer.get(4),
                ItemList.Machine_IV_Autoclave.get(4),
                ItemList.Machine_IV_Extractor.get(4),
                ItemList.Machine_IV_Distillery.get(4),
                ItemList.Machine_IV_FluidHeater.get(4),
                ItemList.Robot_Arm_IV.get(8),
                ItemList.Field_Generator_IV.get(4),
                new Object[] { OrePrefixes.circuit.get(Materials.IV), 16 },
                GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.TungstenSteel, 8))
            .fluidInputs(Materials.SolderingAlloy.getMolten(2304))
            .itemOutputs(GTNRItemList.HadronCatalyticRefinery.get(1))
            .duration(60 * SECONDS)
            .eut(TierEU.RECIPE_IV)
            .addTo(assemblerRecipes);
    }

    private static void registerPetrochemicalPlantRecipe() {
        GTRecipeBuilder.builder()
            .itemInputs(
                ItemList.Distillation_Tower.get(3),
                ItemList.Machine_Multi_LargeChemicalReactor.get(1),
                ItemList.OilCracker.get(1),
                ItemList.Casing_EV.get(1))
            .fluidInputs(Materials.SolderingAlloy.getMolten(576))
            .itemOutputs(GTNRItemList.PetrochemicalPlant.get(1))
            .duration(30 * SECONDS)
            .eut(TierEU.RECIPE_EV)
            .addTo(assemblerRecipes);
    }

    private static void registerWoodChemicalPlantRecipe() {
        GTRecipeBuilder.builder()
            .itemInputs(
                ItemList.PyrolyseOven.get(2),
                ItemList.Distillation_Tower.get(4),
                new Object[] { OrePrefixes.circuit.get(Materials.LuV), 16 },
                ItemList.Emitter_LuV.get(4),
                GTOreDictUnificator.get(OrePrefixes.pipeHuge, Materials.StainlessSteel, 8),
                ItemList.Electric_Pump_IV.get(8),
                ItemList.Casing_Chemically_Inert.get(16),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.StainlessSteel, 32))
            .fluidInputs(Materials.SolderingAlloy.getMolten(1_296))
            .itemOutputs(GTNRItemList.WoodChemicalPlant.get(1))
            .duration(20 * SECONDS)
            .eut(TierEU.RECIPE_LuV)
            .addTo(assemblerRecipes);
    }

    private static void registerPlatinumProcessingPlantRecipe() {
        GTRecipeBuilder.builder()
            .itemInputs(
                ItemList.Machine_Multi_LargeChemicalReactor.get(23),
                ItemList.Machine_Multi_BlastFurnace.get(6),
                ItemList.Distillation_Tower.get(2),
                ItemList.Machine_IV_Sifter.get(3),
                ItemList.Machine_IV_Mixer.get(2),
                ItemList.Machine_IV_FluidHeater.get(1),
                ItemList.Machine_IV_FluidSolidifier.get(1),
                ItemList.Machine_IV_Boxinator.get(6),
                ItemList.Casing_IV.get(1))
            .fluidInputs(Materials.SolderingAlloy.getMolten(1_152))
            .itemOutputs(GTNRItemList.PlatinumProcessingPlant.get(1))
            .duration(60 * SECONDS)
            .eut(TierEU.RECIPE_IV)
            .addTo(assemblerRecipes);
    }

    private static void registerLargeBeeBreederRecipes() {
        GTRecipeBuilder.builder()
            .itemInputs(
                ItemList.Hull_LV.get(1),
                ItemList.Electric_Motor_LV.get(2),
                ItemList.Electric_Piston_LV.get(2),
                new Object[] { OrePrefixes.circuit.get(Materials.LV), 2 },
                Materials.Steel.getPlates(4),
                GTUtility.getIntegratedCircuit(17))
            .fluidInputs(Materials.Tin.getMolten(144))
            .itemOutputs(GTNRItemList.LargeBeeBreeder.get(1))
            .duration(20 * SECONDS)
            .eut(TierEU.RECIPE_LV)
            .addTo(assemblerRecipes);
    }

    @Optional.Method(modid = ModList.ModIds.CROPSNH)
    private static void registerLargeCropBreederRecipes() {
        GTRecipeBuilder.builder()
            .itemInputs(
                CropsNHItemList.IndustrialFarmController.get(8),
                CropsNHItemList.cropSticks.get(64),
                new ItemStack(Blocks.dirt, 64))
            .fluidInputs(new FluidStack(CropsNHFluids.enrichedFertilizer, 32_000))
            .itemOutputs(GTNRItemList.LargeCropBreeder.get(1))
            .duration(20 * SECONDS)
            .eut(TierEU.RECIPE_MV)
            .addTo(assemblerRecipes);
    }

    private static void registerFluxConnectorRecipes() {
        GTValues.RA.stdBuilder()
            .itemInputs(
                ItemList.Hull_MV.get(1),
                ItemList.Emitter_MV.get(1),
                new Object[] { OrePrefixes.circuit.get(Materials.MV), 2 },
                new ItemStack(Items.ender_pearl, 2))
            .circuit(1)
            .itemOutputs(GTNRItemList.FluxPlug.get(1))
            .duration(200)
            .eut(TierEU.RECIPE_MV)
            .addTo(RecipeMaps.assemblerRecipes);
        GTValues.RA.stdBuilder()
            .itemInputs(
                ItemList.Hull_MV.get(1),
                ItemList.Sensor_MV.get(1),
                new Object[] { OrePrefixes.circuit.get(Materials.MV), 2 },
                new ItemStack(Items.ender_pearl, 2))
            .circuit(2)
            .itemOutputs(GTNRItemList.FluxPoint.get(1))
            .duration(200)
            .eut(TierEU.RECIPE_MV)
            .addTo(RecipeMaps.assemblerRecipes);
    }

    private static void registerEndCrystalResonatorRecipes() {
        Materials[] circuits = { Materials.LV, Materials.MV, Materials.HV, Materials.EV, Materials.IV, Materials.LuV,
            Materials.ZPM, Materials.UV, Materials.UHV, Materials.UEV, Materials.UIV, Materials.UMV, Materials.UXV,
            Materials.MAX };
        for (int tier = 1; tier <= 14; tier++) {
            GTValues.RA.stdBuilder()
                .itemInputs(
                    ItemList.MACHINE_HULLS[tier].get(1),
                    ItemList.valueOf("Emitter_" + GTValues.VN[tier])
                        .get(2),
                    new Object[] { OrePrefixes.circuit.get(circuits[tier - 1]), 2 },
                    new ItemStack(Blocks.obsidian, 4),
                    new ItemStack(Items.ender_eye, 2))
                .itemOutputs(
                    GTNRItemList.valueOf("EndCrystalResonator" + GTValues.VN[tier])
                        .get(1))
                .duration(200)
                .eut(GTValues.VP[tier])
                .addTo(RecipeMaps.assemblerRecipes);
        }
    }

    private static void registerSingularityDataHubRecipes() {
        // 保险库
        GTRecipeBuilder.builder()
            .itemInputs(
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Steel, 4),
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Aluminium, 4),
                new Object[] { OrePrefixes.circuit.get(Materials.LV), 4 })
            .circuit(24)
            .itemOutputs(GTNRItemList.SingularityDataHub.get(1))
            .duration(5 * SECONDS)
            .eut(32)
            .addTo(RecipeMaps.assemblerRecipes);
        // 保险库数据中心
        GTRecipeBuilder.builder()
            .itemInputs(
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Iron, 4),
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Steel, 4),
                new Object[] { OrePrefixes.circuit.get(Materials.LV), 4 })
            .circuit(24)
            .itemOutputs(GTNRItemList.VaultPortHatch.get(1))
            .duration(5 * SECONDS)
            .eut(32)
            .addTo(RecipeMaps.assemblerRecipes);

        GTRecipeBuilder.builder()
            .itemInputs(
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Steel, 6),
                GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.Steel, 1),
                GTOreDictUnificator.get(OrePrefixes.foil, Materials.Copper, 4))
            .circuit(24)
            .fluidInputs(Materials.Tin.getMolten(144))
            .itemOutputs(GTNRItemList.EddingtonWallCasing.get(2))
            .duration(10 * SECONDS)
            .eut(TierEU.RECIPE_MV)
            .addTo(RecipeMaps.assemblerRecipes);
    }

    private static void registerChaosCasings() {
        if (Mods.GraviSuite.isModLoaded()) {
            GTValues.RA.stdBuilder()
                .itemInputs(
                    GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.NaquadahAlloy, 4),
                    getModItem(Mods.GraviSuite.ID, "itemSimpleItem", 16, 2),
                    new Object[] { OrePrefixes.circuit.get(Materials.UV), 4 },
                    ItemList.Circuit_Parts_Crystal_Chip_Master.get(16),
                    ItemList.Circuit_Chip_UHPIC.get(16),
                    GTOreDictUnificator.get(OrePrefixes.wireGt04, Materials.SuperconductorZPM, 8),
                    GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.TungstenSteel, 6))
                .circuit(10)
                .fluidInputs(MaterialsAlloy.INDALLOY_140.getFluidStack(2304))
                .itemOutputs(new ItemStack(BlockLoader.chaosEnergyMatrix, 4, 0))
                .duration(20 * 30)
                .eut(TierEU.RECIPE_ZPM)
                .addTo(RecipeMaps.assemblerRecipes);

            GTValues.RA.stdBuilder()
                .itemInputs(
                    GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.HSSS, 4),
                    getModItem(Mods.GraviSuite.ID, "itemSimpleItem", 16, 3),
                    ItemList.Field_Generator_ZPM.get(2),
                    ItemList.Sensor_ZPM.get(4),
                    new Object[] { OrePrefixes.circuit.get(Materials.UV), 4 },
                    GTOreDictUnificator.get(OrePrefixes.ring, Materials.NiobiumTitanium, 16),
                    GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.Trinium, 6))
                .circuit(10)
                .fluidInputs(Materials.Polybenzimidazole.getMolten(2304))
                .itemOutputs(new ItemStack(BlockLoader.chaosFieldGenerator, 4, 0))
                .duration(20 * 30)
                .eut(TierEU.RECIPE_ZPM)
                .addTo(RecipeMaps.assemblerRecipes);
        }

        GTValues.RA.stdBuilder()
            .itemInputs(
                GTOreDictUnificator.get(OrePrefixes.pipeMedium, Materials.Neutronium, 4),
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Neutronium, 4),
                GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.Neutronium, 1),
                GTUtility.getIntegratedCircuit(12))
            .itemOutputs(new ItemStack(BlockLoader.chaosCasing02, 1, 4))
            .eut(TierEU.RECIPE_LV)
            .duration(20 * 5)
            .addTo(RecipeMaps.assemblerRecipes);

        GTValues.RA.stdBuilder()
            .itemInputs(
                GTUtility.getIntegratedCircuit(10),
                MaterialsAlloy.INCONEL_625.getFrameBox(1),
                GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.PrismaticNaquadah, 1),
                GTOreDictUnificator.get(OrePrefixes.pipeMedium, Materials.NiobiumTitanium, 8),
                GTOreDictUnificator.get(OrePrefixes.rotor, Materials.Osmiridium, 2),
                ItemList.Electric_Pump_ZPM.get(2))
            .fluidInputs(Materials.SuperCoolant.getFluid(16000))
            .itemOutputs(new ItemStack(BlockLoader.chaosCasing02, 4, 7))
            .eut(TierEU.RECIPE_ZPM)
            .duration(20 * 8)
            .addTo(RecipeMaps.assemblerRecipes);
    }

    private static void registerChaosPhotonUpgrades() {
        GTValues.RA.stdBuilder()
            .itemInputs(
                ItemList.Casing_Advanced_Iridium.get(1),
                getModItem("gregtech", "gt.blockmachines", 1, 11100),
                ItemList.Transformer_MV_LV.get(1),
                ItemList.Emitter_LV.get(1),
                GTOreDictUnificator.get(OrePrefixes.lens, Materials.Diamond, 3),
                ItemList.Field_Generator_LV.get(1),
                GTOreDictUnificator.get(OrePrefixes.circuit, Materials.LV, 4),
                GTUtility.getIntegratedCircuit(10))
            .fluidInputs(Materials.SolderingAlloy.getMolten(144 * 2))
            .itemOutputs(new ItemStack(BlockLoader.chaosPhotonUpgrade, 1, 0))
            .eut(TierEU.RECIPE_LV)
            .duration(20 * 10)
            .addTo(RecipeMaps.assemblerRecipes);

        GTValues.RA.stdBuilder()
            .itemInputs(
                ItemList.Casing_Advanced_Iridium.get(1),
                getModItem("gregtech", "gt.blockmachines", 1, 11101),
                ItemList.Transformer_HV_MV.get(1),
                ItemList.Emitter_MV.get(1),
                GTOreDictUnificator.get(OrePrefixes.lens, Materials.Diamond, 6),
                ItemList.Field_Generator_MV.get(1),
                GTOreDictUnificator.get(OrePrefixes.circuit, Materials.MV, 4),
                GTUtility.getIntegratedCircuit(10))
            .fluidInputs(Materials.SolderingAlloy.getMolten(144 * 8))
            .itemOutputs(new ItemStack(BlockLoader.chaosPhotonUpgrade, 1, 1))
            .eut(TierEU.RECIPE_MV)
            .duration(20 * 20)
            .addTo(RecipeMaps.assemblerRecipes);

        GTValues.RA.stdBuilder()
            .itemInputs(
                ItemList.Casing_Advanced_Iridium.get(1),
                getModItem("gregtech", "gt.blockmachines", 1, 11102),
                ItemList.Transformer_EV_HV.get(1),
                ItemList.Emitter_HV.get(1),
                GTOreDictUnificator.get(OrePrefixes.lens, Materials.Diamond, 12),
                ItemList.Field_Generator_HV.get(1),
                GTOreDictUnificator.get(OrePrefixes.circuit, Materials.HV, 4),
                GTUtility.getIntegratedCircuit(10))
            .fluidInputs(Materials.SolderingAlloy.getMolten(144 * 32))
            .itemOutputs(new ItemStack(BlockLoader.chaosPhotonUpgrade, 1, 2))
            .eut(TierEU.RECIPE_HV)
            .duration(20 * 40)
            .addTo(RecipeMaps.assemblerRecipes);

        GTValues.RA.stdBuilder()
            .itemInputs(
                ItemList.Casing_Advanced_Iridium.get(1),
                getModItem("gregtech", "gt.blockmachines", 1, 11103),
                ItemList.Transformer_IV_EV.get(1),
                ItemList.Emitter_EV.get(1),
                GTOreDictUnificator.get(OrePrefixes.lens, Materials.Diamond, 24),
                ItemList.Field_Generator_EV.get(1),
                new Object[] { OrePrefixes.circuit.get(Materials.EV), 4 },
                GTUtility.getIntegratedCircuit(10))
            .fluidInputs(Materials.SolderingAlloy.getMolten(144 * 128))
            .itemOutputs(new ItemStack(BlockLoader.chaosPhotonUpgrade, 1, 3))
            .eut(TierEU.RECIPE_EV)
            .duration(20 * 80)
            .addTo(RecipeMaps.assemblerRecipes);

        GTValues.RA.stdBuilder()
            .itemInputs(
                ItemList.Casing_Advanced_Iridium.get(1),
                getModItem("gregtech", "gt.blockmachines", 1, 11104),
                ItemList.Transformer_LuV_IV.get(1),
                ItemList.Emitter_IV.get(1),
                GTOreDictUnificator.get(OrePrefixes.lens, Materials.Diamond, 48),
                ItemList.Field_Generator_IV.get(1),
                new Object[] { OrePrefixes.circuit.get(Materials.IV), 4 },
                GTUtility.getIntegratedCircuit(10))
            .fluidInputs(Materials.SolderingAlloy.getMolten(144 * 512))
            .itemOutputs(new ItemStack(BlockLoader.chaosPhotonUpgrade, 1, 4))

            .eut(TierEU.RECIPE_IV)
            .duration(20 * 160)
            .addTo(RecipeMaps.assemblerRecipes);
    }

    private static void registerLightHunterCasings() {
        GTRecipeBuilder.builder()
            .itemInputs(ItemList.Energy_Cluster.get(1))
            .circuit(24)
            .itemOutputs(Variant.UHV_ULTIMATE_BATTERY.stack(1))
            .duration(50)
            .eut(16)
            .addTo(assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(Variant.UHV_ULTIMATE_BATTERY.stack(1))
            .circuit(25)
            .itemOutputs(ItemList.Energy_Cluster.get(1))
            .duration(50)
            .eut(16)
            .addTo(assemblerRecipes);

        GTRecipeBuilder.builder()
            .itemInputs(
                Casings.AdvancedComputerCasing.toStack(4),
                ItemList.Circuit_CosmicComputer.get(16),
                ItemList.Field_Generator_UXV.get(4))
            .fluidInputs(Materials.TranscendentMetal.getMolten(576))
            .itemOutputs(Variant.SUPER_COMPUTATION_COMPONENT.stack(4))
            .duration(1200)
            .eut(TierEU.RECIPE_UXV)
            .addTo(RecipeMaps.assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(
                Casings.DimensionalBridgeGenerator.toStack(1),
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Infinity, 4),
                GTOreDictUnificator.get(OrePrefixes.circuit, Materials.UXV, 1))
            .fluidInputs(Materials.SpaceTime.getMolten(144))
            .itemOutputs(Variant.MODULE_CONNECTOR.stack(1))
            .duration(1200)
            .eut(TierEU.RECIPE_UXV)
            .addTo(RecipeMaps.assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(
                GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.Tritanium, 4),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.DraconiumAwakened, 8),
                GTOreDictUnificator.get(OrePrefixes.foil, Materials.Infinity, 16))
            .fluidInputs(Materials.Tritanium.getMolten(576))
            .itemOutputs(Variant.DRAGON_STRENGTH_TRITANIUM_CASING.stack(4))
            .duration(1200)
            .eut(TierEU.RECIPE_UXV)
            .addTo(RecipeMaps.assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(
                GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.Neutronium, 4),
                GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.CosmicNeutronium, 8),
                GTOreDictUnificator.get(OrePrefixes.foil, Materials.SpaceTime, 16))
            .fluidInputs(Materials.Eternity.getMolten(576))
            .itemOutputs(Variant.ECHO_CASING.stack(4))
            .duration(1200)
            .eut(TierEU.RECIPE_UXV)
            .addTo(RecipeMaps.assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(
                ItemList.Transdimensional_Alignment_Matrix.get(1),
                ItemList.Field_Generator_UXV.get(4),
                GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.Infinity, 1))
            .fluidInputs(Materials.SpaceTime.getMolten(144))
            .itemOutputs(Variant.HYPER_CORE.stack(1))
            .duration(1200)
            .eut(TierEU.RECIPE_UXV)
            .addTo(RecipeMaps.assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(
                GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.Neutronium, 1),
                GTOreDictUnificator.get(OrePrefixes.pipeMedium, Materials.Neutronium, 4),
                GTOreDictUnificator.get(OrePrefixes.foil, Materials.CosmicNeutronium, 8))
            .fluidInputs(Materials.Neutronium.getMolten(144))
            .itemOutputs(Variant.NEUTRONIUM_PIPE_CASING.stack(4))
            .duration(1200)
            .eut(TierEU.RECIPE_UHV)
            .addTo(RecipeMaps.assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(
                Casings.FusionMachineCasingMKIV.toStack(4),
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.CosmicNeutronium, 8),
                GTOreDictUnificator.get(OrePrefixes.foil, Materials.Infinity, 16))
            .fluidInputs(Materials.TranscendentMetal.getMolten(576))
            .itemOutputs(Variant.FUSION_CASING_MK_V.stack(4))
            .duration(1200)
            .eut(TierEU.RECIPE_UXV)
            .addTo(RecipeMaps.assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(
                Casings.ContainmentFieldGenerator.toStack(4),
                GTOreDictUnificator.get(OrePrefixes.foil, Materials.SpaceTime, 8),
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.Infinity, 4))
            .fluidInputs(Materials.MHDCSM.getMolten(144))
            .itemOutputs(Variant.RESTRAINT_DEVICE.stack(4))
            .duration(1200)
            .eut(TierEU.RECIPE_UXV)
            .addTo(RecipeMaps.assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(
                Casings.ForceFieldGlass.toStack(4),
                GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.Neutronium, 2),
                ItemList.Emitter_UV.get(1),
                GTUtility.getIntegratedCircuit(6))
            .fluidInputs(Materials.Polybenzimidazole.getMolten(576))
            .itemOutputs(Variant.FUSION_GLASS.stack(4))
            .duration(200)
            .eut(TierEU.RECIPE_UV)
            .requiresCleanRoom()
            .addTo(RecipeMaps.assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(
                Casings.LuVSolenoidSuperconductorCoil.toStack(1),
                Materials.NiobiumTitanium.getPlates(2),
                Materials.BorosilicateGlass.getDust(8),
                new Object[] { OrePrefixes.circuit.get(Materials.LuV), 1 })
            .fluidInputs(Materials.Europium.getMolten(144))
            .itemOutputs(Variant.IMPROVED_SUPERCONDUCTOR.stack(1))
            .duration(200)
            .eut(TierEU.RECIPE_LuV)
            .requiresCleanRoom()
            .addTo(RecipeMaps.assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(
                GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.NaquadahAlloy, 1),
                Materials.Naquadria.getPlates(6),
                GTUtility.getIntegratedCircuit(6))
            .itemOutputs(Variant.HYPER_MECHANICAL.stack(2))
            .duration(50)
            .eut(16)
            .addTo(RecipeMaps.assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(
                GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.Naquadria, 1),
                Materials.NaquadahAlloy.getPlates(4),
                Materials.Naquadah.getPlates(4),
                Materials.NaquadahEnriched.getPlates(4),
                GTUtility.getIntegratedCircuit(6))
            .fluidInputs(Materials.Naquadria.getMolten(576))
            .itemOutputs(Variant.ENHANCED_HYPER_CASING.stack(1))
            .duration(50)
            .eut(16)
            .addTo(assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(
                MaterialsAlloy.TRINIUM_NAQUADAH_CARBON.getFrameBox(1),
                GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.NaquadahAlloy, 1),
                MaterialsAlloy.TRINIUM_NAQUADAH_CARBON.getPlate(6))
            .fluidInputs(Materials.Naquadria.getMolten(576))
            .itemOutputs(Variant.EXTREME_DENSITY_CASING.stack(1))
            .duration(200)
            .eut(120)
            .addTo(assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(
                GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.Neutronium, 1),
                ItemList.Gravistar.get(1),
                ItemList.Neutron_Reflector.get(2),
                MaterialsAlloy.TRINIUM_NAQUADAH_CARBON.getPlate(10))
            .fluidInputs(Materials.Neutronium.getMolten(576))
            .itemOutputs(Variant.GRAVITY_STABILIZATION_CASING.stack(1))
            .duration(400)
            .eut(480)
            .addTo(assemblerRecipes);
        GTRecipeBuilder.builder()
            .itemInputs(
                GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.NaquadahAlloy, 1),
                MaterialsAlloy.ABYSSAL.getPlate(2),
                Materials.NaquadahEnriched.getPlates(4),
                GTUtility.getIntegratedCircuit(6))
            .itemOutputs(Variant.ATOMIC_CASING.stack(1))
            .duration(50)
            .eut(16)
            .addTo(assemblerRecipes);
    }
}
