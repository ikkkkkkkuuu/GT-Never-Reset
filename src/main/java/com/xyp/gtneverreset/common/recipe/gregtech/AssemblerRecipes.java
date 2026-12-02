package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.enums.GTValues.VP;
import static gregtech.api.enums.TierEU.RECIPE_LV;
import static gregtech.api.recipe.RecipeMaps.assemblerRecipes;
import static gregtech.api.util.GTRecipeBuilder.INGOTS;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.gtnewhorizon.cropsnh.api.CropsNHItemList;
import com.gtnewhorizon.cropsnh.init.CropsNHFluids;
import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing2;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.BlockSLCasing4;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.SLBlocks;
import com.xyp.gtneverreset.common.block.blocks.beyondthestars.nuclear.BTSBlocks;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLQuasarFluids;
import com.xyp.gtneverreset.common.item.items.beyondthestars.ItemFieldRetrofitKit;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLP5Items;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLUpgradeItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.compat.botania.LifeGeneratorFlowers;
import com.xyp.gtneverreset.loader.QuasarContentLoader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.ModsItemlist;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;
import com.xyp.gtnrlib.mod.ModList;

import bartworks.system.material.WerkstoffLoader;
import cpw.mods.fml.common.Optional;
import goodgenerator.items.GGMaterial;
import gregtech.api.casing.Casings;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;
import gtPlusPlus.core.material.MaterialsAlloy;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;
import tectech.thing.CustomItemList;

public final class AssemblerRecipes {

    private static final int UPGRADE_CIRCUIT = 24;
    private static final int MODULE_CIRCUIT = 19;

    public static void register() {
        registerLightHunterCasings();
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
        registerLifeGeneratorRecipe();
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

    private static void registerLifeGeneratorRecipe() {
        ItemStack flower = LifeGeneratorFlowers.seed();
        ItemStack cell = LifeGeneratorFlowers.cell();
        if (flower == null || cell == null) return;
        GTRecipeBuilder.builder()
            .itemInputs(
                GTUtility.copyAmount(8, flower),
                ItemList.Hull_HV.get(1),
                ItemList.Sensor_HV.get(2),
                ItemList.Emitter_HV.get(2),
                ItemList.Robot_Arm_HV.get(1),
                new Object[] { OrePrefixes.circuit.get(Materials.HV), 4 },
                Materials.StainlessSteel.getPlates(8),
                GTOreDictUnificator.get(OrePrefixes.cableGt02, Materials.Gold, 4),
                GTUtility.copyAmount(16, cell))
            .fluidInputs(Materials.SolderingAlloy.getMolten(576))
            .itemOutputs(GTNRItemList.LifeGenerator.get(1))
            .nbtSensitive()
            .duration(60 * SECONDS)
            .eut(TierEU.RECIPE_HV)
            .addTo(assemblerRecipes);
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
                Casings.HollowCasing.toStack(1),
                ItemList.Field_Generator_LuV.get(4),
                GTOreDictUnificator.get(OrePrefixes.wireGt04, Materials.SuperconductorLuV, 6),
                new Object[] { OrePrefixes.circuit.get(Materials.UV), 4 },
                ItemList.WetTransformer_UHV_UV.get(1),
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.VanadiumGallium, 12),
                GTOreDictUnificator.get(OrePrefixes.plate, Materials.NaquadahEnriched, 8))
            .itemOutputs(Casings.ContainmentFieldGenerator.toStack(1))
            .duration(2 * SECONDS + SECONDS / 2)
            .eut(TierEU.RECIPE_UV)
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

    public static void registerQuasarRecipes() {
        // SL-Q19 GRB Receptor Port (28125). Card: Hull UXV + Sensor UXV x2 (UXV hulls need MHDCSM and MagMatter
        // plates in RC-2): Hull UMV + Sensor UMV x4, at UMV.
        machine("SL-Q19", "GRB Receptor Port (MTE 28125)", () -> QuasarContentLoader.grbReceptorPort, out -> {
            GTValues.RA.stdBuilder()
                .itemInputs(
                    item(ItemList.Hull_UMV, 1),
                    item(ItemList.Sensor_UMV, 4),
                    SLBlocks.casing(BlockSLCasing.CASIMIR, 8),
                    c2(BlockSLCasing2.EDDINGTON_WALL, 2))
                .itemOutputs(out)
                .duration(600 * SECONDS)
                .eut(TierEU.RECIPE_UMV)
                .addTo(assemblerRecipes);
        });

        // SL-Q20 Burst Control Hatch (28126): Hull UMV, Sensor UMV x2, Emitter UMV x2, UXV circuit x2.
        machine("SL-Q20", "Burst Control Hatch (MTE 28126)", () -> QuasarContentLoader.burstControlHatch, out -> {
            GTValues.RA.stdBuilder()
                .itemInputs(
                    item(ItemList.Hull_UMV, 1),
                    item(ItemList.Sensor_UMV, 2),
                    item(ItemList.Emitter_UMV, 2),
                    circuit(Materials.UXV, 2))
                .itemOutputs(out)
                .duration(600 * SECONDS)
                .eut(TierEU.RECIPE_UMV)
                .addTo(assemblerRecipes);
        });

        // SL-Q29 Lattice Frame Casing x4 (8,436 a lattice: 2,109 crafts). Assembler, UXV.
        BTSRecipeGuard.recipe(
            "SL-Q29",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    req(OrePrefixes.frameGt, Materials.MagMatter, 1),
                    req(OrePrefixes.plate, Materials.BlackDwarfMatter, 4),
                    req(OrePrefixes.foil, Materials.SpaceTime, 2))
                .fluidInputs(BTSRecipeGuard.fluid(SLQuasarFluids.superdenseErgomatter, 36))
                .itemOutputs(c4(BlockSLCasing4.LATTICE_FRAME, 4))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_UXV)
                .addTo(assemblerRecipes));

        // SL-Q34 Event Horizon Thermaliser Casing x4 (852 a Mk IV crown). Assembler, UXV.
        BTSRecipeGuard.recipe(
            "SL-Q34",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    req(OrePrefixes.plate, Materials.MagMatter, 4),
                    req(OrePrefixes.frameGt, Materials.Neutronium, 1))
                .fluidInputs(BTSRecipeGuard.fluid(SLQuasarFluids.superdenseErgomatter, 144))
                .itemOutputs(c4(BlockSLCasing4.HORIZON_THERMALISER, 4))
                .duration(30 * SECONDS)
                .eut(TierEU.RECIPE_UXV)
                .addTo(assemblerRecipes));
    }

    private static void machine(String id, String name, Supplier<ItemStack> output, Consumer<ItemStack> recipe) {
        BTSRecipeGuard.recipe(
            id,
            () -> recipe.accept(
                BTSRecipeGuard.nn(output.get(), name)
                    .copy()));
    }

    private static ItemStack c2(int meta, int count) {
        return SLBlocks.casing2(meta, count);
    }

    private static ItemStack c4(int meta, int count) {
        return SLBlocks.casing4(meta, count);
    }

    private static ItemStack item(ItemList entry, int count) {
        return BTSRecipeGuard.nn(entry.get(count), "ItemList." + entry.name());
    }

    private static ItemStack circuit(Materials tier, int count) {
        return req(OrePrefixes.circuit, tier, count);
    }

    private static ItemStack req(OrePrefixes prefix, Materials material, int count) {
        return BTSRecipeGuard.req(prefix, material, count);
    }

    public static void registerEyeAndKerrParts() {
        kerrParts();
        eyeParts();
        starCharts();
        ignitionCharge();
        registerBeyondDirectiveHatch();
    }

    private static void kerrParts() {
        // SL-P02 Mirror Backing Casing x2
        BTSRecipeGuard.recipe(
            "SL-P02",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.Infinity, 6L),
                    BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.SpaceTime, 1L))
                .fluidInputs(molten(Materials.Infinity, 1_152))
                .itemOutputs(SLBlocks.casing(BlockSLCasing.MIRROR_BACKING, 2))
                .duration(600)
                .eut(TierEU.RECIPE_UIV)
                .addTo(assemblerRecipes));

        // SL-P03 Superradiant Mirror Casing x2 (SpaceTime as foil: one fluid slot)
        BTSRecipeGuard.recipe(
            "SL-P03",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.Neutronium, 4L),
                    BTSRecipeGuard.req(OrePrefixes.foil, Materials.Infinity, 8L),
                    BTSRecipeGuard.req(OrePrefixes.foil, Materials.SpaceTime, 2L),
                    SLBlocks.casing(BlockSLCasing.MIRROR_BACKING, 1))
                .fluidInputs(molten(Materials.Infinity, 576))
                .itemOutputs(SLBlocks.casing(BlockSLCasing.MIRROR, 2))
                .duration(600)
                .eut(TierEU.RECIPE_UIV)
                .addTo(assemblerRecipes));

        // SL-P04 Superradiant Mirror Segment (component, x8 per Kerr controller). Research: a Superradiant
        // Mirror casing - addon-only, because the scanner writes only the FIRST recipe sharing a research
        // item and the Black Hole Seed is SL-K01's (BTSRecipeGuard.checkResearchCollisions).

        // SL-P05 Bolt Injector Rail Mk I
        BTSRecipeGuard.recipe(
            "SL-P05",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.nn(ItemList.Robot_Arm_UIV.get(1L), "ItemList.Robot_Arm_UIV"),
                    BTSRecipeGuard.nn(ItemList.Electric_Piston_UIV.get(1L), "ItemList.Electric_Piston_UIV"),
                    BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.SpaceTime, 1L),
                    BTSRecipeGuard.req(OrePrefixes.gearGt, Materials.SpaceTime, 2L))
                .fluidInputs(BTSRecipeGuard.nn(Materials.Lubricant.getFluid(1_000L), "Materials.Lubricant fluid"))
                .itemOutputs(SLBlocks.casing(BlockSLCasing.INJECTOR_MK1, 1))
                .duration(300)
                .eut(TierEU.RECIPE_UIV)
                .addTo(assemblerRecipes));

        // SL-P06 Bolt Injector Rail Mk II
        BTSRecipeGuard.recipe(
            "SL-P06",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    SLBlocks.casing(BlockSLCasing.INJECTOR_MK1, 1),
                    BTSRecipeGuard.nn(ItemList.Conveyor_Module_UIV.get(2L), "ItemList.Conveyor_Module_UIV"),
                    BTSRecipeGuard.nn(ItemList.Robot_Arm_UIV.get(1L), "ItemList.Robot_Arm_UIV"))
                .fluidInputs(BTSRecipeGuard.nn(Materials.Lubricant.getFluid(2_000L), "Materials.Lubricant fluid"))
                .itemOutputs(SLBlocks.casing(BlockSLCasing.INJECTOR_MK2, 1))
                .duration(400)
                .eut(TierEU.RECIPE_UIV * 4)
                .addTo(assemblerRecipes));

        // SL-P07 Bolt Injector Rail Mk III (Lubricant dropped: one fluid slot)
        BTSRecipeGuard.recipe(
            "SL-P07",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    SLBlocks.casing(BlockSLCasing.INJECTOR_MK2, 1),
                    BTSRecipeGuard.nn(ItemList.Robot_Arm_UMV.get(1L), "ItemList.Robot_Arm_UMV"),
                    BTSRecipeGuard.nn(ItemList.Electric_Piston_UMV.get(1L), "ItemList.Electric_Piston_UMV"),
                    BTSRecipeGuard.nn(ItemList.Conveyor_Module_UMV.get(1L), "ItemList.Conveyor_Module_UMV"))
                .fluidInputs(molten(Materials.SpaceTime, 576))
                .itemOutputs(SLBlocks.casing(BlockSLCasing.INJECTOR_MK3, 1))
                .duration(600)
                .eut(TierEU.RECIPE_UMV)
                .addTo(assemblerRecipes));

        // SL-P08 Ergosphere Field Coil. A Kerr T1 holds 1,258 coils (842 placed, 416 inside quadrupoles),
        // so 16 wires and 8,000 L, not the card's 64 and 32,000 L (cost audit #6).
        BTSRecipeGuard.recipe(
            "SL-P08",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.wireGt01, Materials.SuperconductorUIV, 16L),
                    BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.TranscendentMetal, 1L),
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.CosmicNeutronium, 8L))
                .fluidInputs(superCoolant(8_000))
                .itemOutputs(SLBlocks.casing(BlockSLCasing.FIELD_COIL, 1))
                .duration(1_200)
                .eut(TierEU.RECIPE_UIV)
                .addTo(assemblerRecipes));

        // SL-P09 Beam Focusing Quadrupole x4 (the card made 1; 208 per Kerr T1, cost audit #7)
        BTSRecipeGuard.recipe(
            "SL-P09",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    SLBlocks.casing(BlockSLCasing.FIELD_COIL, 2),
                    BTSRecipeGuard.nn(ItemList.Sensor_UIV.get(1L), "ItemList.Sensor_UIV"),
                    casingStack(Casings.ParticleBeamGuidancePipeCasing, 2),
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.Neutronium, 8L))
                .fluidInputs(superCoolant(16_000))
                .itemOutputs(SLBlocks.casing(BlockSLCasing.QUADRUPOLE, 4))
                .duration(1_200)
                .eut(TierEU.RECIPE_UIV)
                .addTo(assemblerRecipes));

        // SL-P10 Beam Dump
        BTSRecipeGuard.recipe(
            "SL-P10",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    items(
                        AssemblyLineRecipes.denseQuasarPlates(Materials.Neutronium, 8),
                        BTSRecipeGuard.req(OrePrefixes.ingot, Materials.CosmicNeutronium, 16L),
                        BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.NaquadahAlloy, 1L)))
                .fluidInputs(superCoolant(16_000))
                .itemOutputs(SLBlocks.casing(BlockSLCasing.BEAM_DUMP, 1))
                .duration(600)
                .eut(TierEU.RECIPE_UIV)
                .addTo(assemblerRecipes));

        // SL-P12 Harmonic Lining x4: the Kerr's white inner face (my ruling, round 4: one new Kerr
        // lining block). Hundreds to thousands per Kerr (521 at T1 with both modules, 4,552 at T2), so a batch
        // Assembler recipe of plain UIV-tier metals; it replaces the BHC's Radiation Absorbent Casing in
        // that role, which costs 64,000 L of UU-Matter per block.
        BTSRecipeGuard.recipe(
            "SL-P12",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.Neutronium, 6L),
                    BTSRecipeGuard.req(OrePrefixes.foil, Materials.Infinity, 8L),
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.TranscendentMetal, 1L))
                .fluidInputs(molten(Materials.Infinity, 576))
                .itemOutputs(SLBlocks.casing2(BlockSLCasing2.LINING, 4))
                .duration(600)
                .eut(TierEU.RECIPE_UIV)
                .addTo(assemblerRecipes));

        // SL-P14 Ergosphere Extraction Casing x2
        BTSRecipeGuard.recipe(
            "SL-P14",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    items(
                        AssemblyLineRecipes.denseQuasarPlates(Materials.Neutronium, 2),
                        BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.SpaceTime, 1L),
                        // a Piston, not a Pump: the module runs item recipes (cost audit #14, B-17)
                        BTSRecipeGuard.nn(ItemList.Electric_Piston_UIV.get(1L), "ItemList.Electric_Piston_UIV")))
                .fluidInputs(molten(Materials.SpaceTime, 288))
                .itemOutputs(SLBlocks.casing(BlockSLCasing.EXTRACTION, 2))
                .duration(800)
                .eut(TierEU.RECIPE_UIV)
                .addTo(assemblerRecipes));
    }

    private static void eyeParts() {
        // SL-P15 (Beam Band x16) and SL-P16 (Jet Crescent x16) moved to the Condensate Assembler as SL-B40 / SL-B51
        // (BTSRecipesBEC; their old bodies are its fallbacks). SL-P17 stays: HSM is the T4 gate (Q-B2).

        // SL-P17 Galactic Shell Plating x16 (Eye T4). HSM is the fluid (the T4 gate); the card's
        // 1,152 L of Transcendent Metal arrives as ingots. x16 on 250 L, not x2 on 1,000 L: the arms are
        // 5,325 blocks, which was 2.66M L HSM = 532 Arcturus runs; now about 83k L (cost audit #10).
        // A crafting recipe only: D-49 keeps HSM as the T4 gate and leaves this recipe alone.
        BTSRecipeGuard.recipe(
            "SL-P17",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    items(
                        AssemblyLineRecipes.denseQuasarPlates(Materials.Infinity, 8),
                        BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.TranscendentMetal, 2L),
                        BTSRecipeGuard.req(OrePrefixes.plate, Materials.CosmicNeutronium, 8L),
                        BTSRecipeGuard.req(OrePrefixes.ingot, Materials.TranscendentMetal, 16L)))
                .fluidInputs(BTSRecipeGuard.fluid(SLFluids.hyperdenseStellarMixture, 250))
                .itemOutputs(SLBlocks.casing(BlockSLCasing.GALACTIC_SHELL, 16))
                .duration(800)
                .eut(TierEU.RECIPE_UMV)
                .addTo(assemblerRecipes));

        // SL-P21 (Stabiliser Pylon) moved to the Condensate Assembler as SL-B20 (BTSRecipesBEC).
    }

    private static void starCharts() {
        // Each chart's fluid is the previous tier's product, so a chart cannot be crafted before
        // its tier is reachable (§2.2).

        // SL-P22..P25, SL-P35 and SL-P37 (the six charts) moved to the Condensate Assembler as SL-B21, B41, B52,
        // B61, B71 and B81 (BTSRecipesBEC; the old bodies are its fallbacks). SL-P26 is retired with D-49.

        // SL-P36 Reclaim: an obsolete Star Chart: Sirius B, Cooled back into Star Chart: Sirius B
        // (programmed circuit 3, not consumed). No fluid: the old chart already paid for its data.
        BTSRecipeGuard.recipe(
            "SL-P36",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.stack(SLItems.starChartSiriusBCooled, 1), GTUtility.getIntegratedCircuit(3))
                .itemOutputs(BTSRecipeGuard.stack(SLItems.starChartSiriusB, 1))
                .duration(100)
                .eut(TierEU.RECIPE_UMV)
                .addTo(assemblerRecipes));
    }

    private static void ignitionCharge() {
        BTSRecipeGuard.recipe(
            "SL-P38",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.Infinity, 4L),
                    BTSRecipeGuard.nn(ItemList.Emitter_UMV.get(1L), "ItemList.Emitter_UMV"),
                    BTSRecipeGuard.req(OrePrefixes.circuit, Materials.UMV, 1L))
                .fluidInputs(BTSRecipeGuard.nn(Materials.Helium.getPlasma(1_000L), "Materials.Helium plasma"))
                .itemOutputs(BTSRecipeGuard.stack(SLItems.stellarIgnitionCharge, 4))
                .duration(200)
                .eut(TierEU.RECIPE_UMV)
                .addTo(assemblerRecipes));
    }

    private static FluidStack molten(Materials material, int litres) {
        return BTSRecipeGuard.nn(material.getMolten(litres), "molten " + material);
    }

    private static FluidStack superCoolant(int litres) {
        return BTSRecipeGuard.nn(Materials.SuperCoolant.getFluid(litres), "Materials.SuperCoolant fluid");
    }

    private static ItemStack tectech(CustomItemList entry, int count, String what) {
        if (!entry.hasBeenSet()) {
            return BTSRecipeGuard.nn(null, "CustomItemList." + what);
        }
        return BTSRecipeGuard.nn(entry.get(count), "CustomItemList." + what);
    }

    private static ItemStack casingStack(Casings casing, int count) {
        final Block block = BTSRecipeGuard.nn(casing.getBlock(), "Casings." + casing.name());
        return new ItemStack(block, count, casing.getBlockMeta());
    }

    private static ItemStack[] items(Object... parts) {
        final List<ItemStack> out = new ArrayList<>();
        for (Object part : parts) {
            if (part instanceof ItemStack) {
                out.add((ItemStack) part);
            } else if (part instanceof ItemStack[]) {
                for (ItemStack stack : (ItemStack[]) part) {
                    out.add(stack);
                }
            } else {
                throw new IllegalArgumentException("not an item input: " + part);
            }
        }
        return out.toArray(new ItemStack[0]);
    }

    /** SL-U00: Field Generator Retrofit Frame x2 (Assembler). Pre-Eye materials only. */
    public static void registerFieldGeneratorRetrofitFrame() {
        GTValues.RA.stdBuilder()
            .itemInputs(
                BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.Hexanite, 1L),
                BTSRecipeGuard.req(OrePrefixes.plate, Materials.SpaceTime, 4L),
                BTSRecipeGuard.req(OrePrefixes.circuit, Materials.UMV, 1L))
            .fluidInputs(BTSRecipeGuard.nn(Materials.Infinity.getMolten(144L), "molten Infinity"))
            .itemOutputs(new ItemStack(SLUpgradeItems.fieldRetrofitKit, 2, ItemFieldRetrofitKit.FRAME))
            .duration(20 * SECONDS)
            .eut(TierEU.RECIPE_UIV)
            .addTo(assemblerRecipes);
    }

    private static void registerBeyondDirectiveHatch() {
        BTSRecipeGuard.recipe(
            "SL-A01",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    item(ItemList.Hull_UIV, 1),
                    item(ItemList.Sensor_UIV, 2),
                    item(ItemList.Emitter_UIV, 1),
                    BTSRecipeGuard.req(OrePrefixes.circuit, Materials.UIV, 2L),
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.RedstoneAlloy, 16L))
                .fluidInputs(molten(Materials.Infinity, 288))
                .itemOutputs(GTNRItemList.BeyondDirective.get(1))
                .duration(30 * SECONDS)
                .eut(TierEU.RECIPE_UIV)
                .addTo(assemblerRecipes));
    }

    public static void registerAttractorParts() {
        BTSRecipeGuard.recipe(
            "SL-F09",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    item(ItemList.Hull_UMV, 1),
                    item(ItemList.Robot_Arm_UMV, 4),
                    item(ItemList.Field_Generator_UMV, 2),
                    SLBlocks.casing2(BlockSLCasing2.JET_COLLIMATOR, 4),
                    circuit(Materials.UXV, 2))
                .itemOutputs(GTNRItemList.BeyondPelletInjector.get(1))
                .duration(600 * SECONDS)
                .eut(TierEU.RECIPE_UMV)
                .addTo(assemblerRecipes));
        BTSRecipeGuard.recipe(
            "SL-M03",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.stack(SLP5Items.attractorDarkMatterPlate, 2),
                    GTUtility.getIntegratedCircuit(4))
                .itemOutputs(SLBlocks.casing4(BlockSLCasing4.DARK_MATTER_FRAME, 1))
                .duration(10 * SECONDS)
                .eut(TierEU.RECIPE_UXV)
                .addTo(assemblerRecipes));
    }

    public static void registerNuclearFuelRecipes() {
        BTSRecipeGuard.recipe(
            "F-16",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(BTSRecipeGuard.nn(GGMaterial.zircaloy4.get(OrePrefixes.plate, 2), "GGMaterial.zircaloy4"))
                .circuit(7)
                .fluidInputs(Materials.Lubricant.getFluid(100))
                .itemOutputs(new ItemStack(BTSItemsFuel.claddingTube, 1))
                .duration(12 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(assemblerRecipes));

        BTSRecipeGuard.recipe(
            "F-16b",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.stick, Materials.StainlessSteel, 1L),
                    BTSRecipeGuard.req(OrePrefixes.spring, Materials.StainlessSteel, 1L),
                    BTSRecipeGuard.req(OrePrefixes.plate, WerkstoffLoader.RhodiumPlatedPalladium.getGTMaterial(), 1L))
                .circuit(5)
                .itemOutputs(new ItemStack(BTSItemsFuel.rodHardwareSet, 1))
                .duration(10 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(assemblerRecipes));

        BTSRecipeGuard.recipe(
            "gridSpacer",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.nn(GGMaterial.zircaloy4.get(OrePrefixes.plate, 2), "GGMaterial.zircaloy4"),
                    BTSRecipeGuard.req(OrePrefixes.ring, Materials.StainlessSteel, 4L))
                .circuit(6)
                .itemOutputs(new ItemStack(BTSItemsFuel.gridSpacer, 2))
                .duration(12 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(assemblerRecipes));

        BTSRecipeGuard.recipe(
            "extractionPlatform",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.StainlessSteel, 8L),
                    BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.Steel, 4L),
                    BTSRecipeGuard.req(OrePrefixes.circuit, Materials.EV, 2L))
                .circuit(4)
                .itemOutputs(GTNRItemList.BeyondExtractionPlatform.get(1))
                .duration(30 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(assemblerRecipes));

        BTSRecipeGuard.recipe(
            "enrichmentTrain",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.StainlessSteel, 8L),
                    BTSRecipeGuard.req(OrePrefixes.pipeMedium, Materials.StainlessSteel, 2L),
                    BTSRecipeGuard.req(OrePrefixes.circuit, Materials.EV, 2L))
                .circuit(5)
                .itemOutputs(GTNRItemList.BeyondYellowcakeMill.get(1))
                .duration(30 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(assemblerRecipes));

        BTSRecipeGuard.recipe(
            "M-01",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    Casings.SolidSteelMachineCasing.toStack(8),
                    BTSRecipeGuard.req(OrePrefixes.frameGt, Materials.Steel, 4L),
                    Casings.SteelPipeCasing.toStack(2),
                    BTSRecipeGuard.nn(ItemList.Conveyor_Module_EV.get(2L), "ItemList.Conveyor_Module_EV"),
                    BTSRecipeGuard.req(OrePrefixes.circuit, Materials.EV, 2L))
                .circuit(14)
                .itemOutputs(GTNRItemList.BeyondSiteBatchingPlant.get(1))
                .duration(30 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(assemblerRecipes));

        BTSRecipeGuard.recipe(
            "F-11",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    Casings.TungstensteelTurbineCasing.toStack(8),
                    Casings.TungstensteelPipeCasing.toStack(4),
                    BTSRecipeGuard.nn(ItemList.Electric_Motor_IV.get(4L), "ItemList.Electric_Motor_IV"),
                    BTSRecipeGuard.req(OrePrefixes.stickLong, Materials.TungstenSteel, 8L),
                    BTSRecipeGuard.req(OrePrefixes.plate, WerkstoffLoader.RhodiumPlatedPalladium.getGTMaterial(), 2L),
                    BTSRecipeGuard.req(OrePrefixes.circuit, Materials.IV, 4L))
                .circuit(15)
                .fluidInputs(Materials.Platinum.getMolten(1 * INGOTS))
                .itemOutputs(GTNRItemList.BeyondCascadeHall.get(1))
                .duration(45 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(assemblerRecipes));

        BTSRecipeGuard.recipe(
            "F-17",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    Casings.CleanStainlessSteelMachineCasing.toStack(8),
                    Casings.TungstensteelTurbineCasing.toStack(4),
                    BTSRecipeGuard.nn(ItemList.Robot_Arm_IV.get(4L), "ItemList.Robot_Arm_IV"),
                    BTSRecipeGuard.nn(ItemList.Conveyor_Module_IV.get(4L), "ItemList.Conveyor_Module_IV"),
                    BTSRecipeGuard.req(OrePrefixes.plate, WerkstoffLoader.RhodiumPlatedPalladium.getGTMaterial(), 2L),
                    BTSRecipeGuard.req(OrePrefixes.circuit, Materials.IV, 4L))
                .circuit(16)
                .fluidInputs(Materials.Platinum.getMolten(1 * INGOTS))
                .itemOutputs(GTNRItemList.BeyondFuelFabricationHall.get(1))
                .duration(45 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(assemblerRecipes));

        BTSRecipeGuard.recipe(
            "R-02",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.nn(ItemList.Casing_RadiationProof.get(8L), "ItemList.Casing_RadiationProof"),
                    BTSRecipeGuard.req(OrePrefixes.plateDense, Materials.Lead, 4L),
                    BTSRecipeGuard.nn(ItemList.Electric_Pump_IV.get(4L), "ItemList.Electric_Pump_IV"),
                    BTSRecipeGuard.req(OrePrefixes.pipeMedium, Materials.StainlessSteel, 4L),
                    BTSRecipeGuard.req(OrePrefixes.plate, WerkstoffLoader.RhodiumPlatedPalladium.getGTMaterial(), 2L),
                    BTSRecipeGuard.req(OrePrefixes.circuit, Materials.IV, 4L))
                .circuit(17)
                .fluidInputs(Materials.Platinum.getMolten(1 * INGOTS))
                .itemOutputs(GTNRItemList.BeyondPurexCanyon.get(1))
                .duration(45 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(assemblerRecipes));
    }

    public static void registerNuclearPlantRecipes() {
        final Materials rhPdPalladium = WerkstoffLoader.RhodiumPlatedPalladium.getGTMaterial();

        // Stainless structure with platinum lining -> reactor fuel column segments
        BTSRecipeGuard.recipe(
            "reactorFuelColumn",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.StainlessSteel, 4L),
                    BTSRecipeGuard.req(OrePrefixes.pipeMedium, Materials.StainlessSteel, 1L),
                    BTSRecipeGuard.req(OrePrefixes.foil, Materials.Platinum, 2L))
                .circuit(3)
                .itemOutputs(new ItemStack(BTSBlocks.reactorFuelColumn, 2))
                .duration(10 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(assemblerRecipes));

        // SD-2: Turbine Housing - the Spine's rotor socket (right-click sets spin direction)
        BTSRecipeGuard.recipe(
            "SD-2",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.TungstenSteel, 4L),
                    BTSRecipeGuard.req(OrePrefixes.stickLong, Materials.TungstenSteel, 2L),
                    BTSRecipeGuard.req(OrePrefixes.plate, rhPdPalladium, 1L))
                .circuit(9)
                .fluidInputs(Materials.Platinum.getMolten(1 * INGOTS))
                .itemOutputs(new ItemStack(BTSBlocks.turbineHousing, 2))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(assemblerRecipes));

        // SD-1: Rod Loading Port - the pillar's automation input
        BTSRecipeGuard.recipe(
            "SD-1",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    new ItemStack(BTSBlocks.reactorFuelColumn, 1),
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.StainlessSteel, 2L),
                    BTSRecipeGuard.nn(ItemList.Robot_Arm_EV.get(1L), "ItemList.Robot_Arm_EV"))
                .circuit(8)
                .itemOutputs(new ItemStack(BTSBlocks.rodLoadingPort, 1))
                .duration(10 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(assemblerRecipes));

        // SD-3: Spiral chamber hatches
        BTSRecipeGuard.recipe(
            "SD-3",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.nn(ItemList.Electric_Pump_IV.get(1L), "ItemList.Electric_Pump_IV"),
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.TungstenSteel, 2L),
                    BTSRecipeGuard.req(OrePrefixes.plate, rhPdPalladium, 1L),
                    BTSRecipeGuard.req(OrePrefixes.circuit, Materials.IV, 1L))
                .circuit(10)
                .fluidInputs(Materials.Platinum.getMolten(1 * INGOTS))
                .itemOutputs(GTNRItemList.BeyondPrecisionInjector.get(1))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(assemblerRecipes));

        BTSRecipeGuard.recipe(
            "spineSensor",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.nn(ItemList.Cover_ActivityDetector.get(1L), "ItemList.Cover_ActivityDetector"),
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.TungstenSteel, 2L),
                    BTSRecipeGuard.req(OrePrefixes.circuit, Materials.EV, 2L))
                .circuit(10)
                .itemOutputs(GTNRItemList.BeyondSpineSensor.get(1))
                .duration(15 * SECONDS)
                .eut(TierEU.RECIPE_EV)
                .addTo(assemblerRecipes));

        // TC-2: the plant's control-block panels (dedicated sockets on silo face / gallery)
        BTSRecipeGuard.recipe(
            "TC-2",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.nn(ItemList.Cover_Screen.get(1L), "ItemList.Cover_Screen"),
                    BTSRecipeGuard.req(OrePrefixes.plate, rhPdPalladium, 2L),
                    BTSRecipeGuard.req(OrePrefixes.circuit, Materials.IV, 2L))
                .circuit(11)
                .fluidInputs(Materials.Platinum.getMolten(1 * INGOTS))
                .itemOutputs(GTNRItemList.BeyondSiloControl.get(1))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(assemblerRecipes));

        BTSRecipeGuard.recipe(
            "turbineControlBlock",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.nn(ItemList.Cover_Screen.get(1L), "ItemList.Cover_Screen"),
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.TungstenSteel, 2L),
                    BTSRecipeGuard.req(OrePrefixes.plate, rhPdPalladium, 2L),
                    BTSRecipeGuard.req(OrePrefixes.circuit, Materials.IV, 2L))
                .circuit(12)
                .fluidInputs(Materials.Platinum.getMolten(1 * INGOTS))
                .itemOutputs(GTNRItemList.BeyondTurbineControl.get(1))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(assemblerRecipes));

        // TC-4: the Turbine Rotor - the gallery stages' consumable heart
        BTSRecipeGuard.recipe(
            "TC-4",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.TungstenSteel, 6L),
                    BTSRecipeGuard.req(OrePrefixes.stickLong, Materials.TungstenSteel, 2L),
                    BTSRecipeGuard.req(OrePrefixes.plate, rhPdPalladium, 1L))
                .circuit(13)
                .fluidInputs(Materials.Platinum.getMolten(1 * INGOTS))
                .itemOutputs(new ItemStack(BTSItems.turbineRotor, 1))
                .duration(20 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(assemblerRecipes));

        // Radiation proof casing + IV circuits + rare metals -> Reactor Silo controller
        BTSRecipeGuard.recipe(
            "reactorCoreMk1",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.nn(ItemList.Casing_RadiationProof.get(1L), "ItemList.Casing_RadiationProof"),
                    BTSRecipeGuard.req(OrePrefixes.circuit, Materials.IV, 4L),
                    BTSRecipeGuard.req(OrePrefixes.plateDense, Materials.Lead, 2L),
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.TungstenSteel, 8L),
                    BTSRecipeGuard.req(OrePrefixes.stick, Materials.Tungsten, 8L),
                    BTSRecipeGuard.req(OrePrefixes.plate, Materials.Iridium, 2L),
                    BTSRecipeGuard.req(OrePrefixes.plate, rhPdPalladium, 2L))
                .circuit(4)
                .fluidInputs(Materials.Platinum.getMolten(4 * INGOTS))
                .itemOutputs(GTNRItemList.BeyondNuclearPlant.get(1))
                .duration(60 * SECONDS)
                .eut(TierEU.RECIPE_IV)
                .addTo(assemblerRecipes));
    }
}
