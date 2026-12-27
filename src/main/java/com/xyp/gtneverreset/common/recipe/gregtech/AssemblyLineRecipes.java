package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.util.GTRecipeConstants.RESEARCH_ITEM;
import static gregtech.api.util.GTRecipeConstants.SCANNING;

import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.dreammaster.item.NHItemList;
import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;
import com.xyp.gtneverreset.common.block.blocks.BlockLineModule;
import com.xyp.gtneverreset.common.crafting.line.LineHardware;
import com.xyp.gtneverreset.common.item.items.ItemLineResearch.Part;
import com.xyp.gtneverreset.loader.BlockLoader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import bartworks.system.material.WerkstoffLoader;
import cpw.mods.fml.common.registry.GameRegistry;
import ggfab.GGItemList;
import goodgenerator.items.GGMaterial;
import goodgenerator.util.ItemRefer;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.enums.Mods;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTModHandler;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe.GTRecipe_WithAlt;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gregtech.api.util.GTRecipeConstants;
import gregtech.api.util.GTUtility;
import gregtech.api.util.recipe.Scanning;
import gtPlusPlus.core.fluids.GTPPFluids;
import gtPlusPlus.core.material.MaterialMisc;
import gtPlusPlus.core.material.MaterialsAlloy;
import gtPlusPlus.core.material.MaterialsElements;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;
import gtnhlanth.common.register.LanthItemList;
import tectech.recipe.TTRecipeAdder;
import tectech.thing.CustomItemList;

public final class AssemblyLineRecipes {

    private AssemblyLineRecipes() {}

    public static void register() {
        spacetimeAssemblyLineUnit();
        registerLightHunterStation();
        registerSatelliteFactories();
        registerSatelliteUpgrades();
        if (GTNRItemList.RoadOfHeaven.hasBeenSet()) registerRoadOfHeaven();
        registerArcaneStarChart();
        registerSuperBlastSmelter();
        registerMegaDistillery();
        registerMegaPresser();
        registerMegaWiremill();
        registerMegaElectricBlastFurnace();
        registerGtlQuantumComputer();
        registerIntegratedAssembler();
        registerGtlPcbFactory();
        registerMegaCanner();
        registerHydrothermalLeachingComplex();
        registerMineralLiberationFlotationComplex();
        registerHolySeparator();
        registerMicrobialDominator();
        registerFieldExtruderFactory();
        registerSuperconductingElectromagnetism();
        registerCrystallineInfinity();
        registerCrossRecipeElementReplicator();
        registerLineComponents();
        registerLineModules();
        registerLineUpgrades();
    }

    private static void registerLineComponents() {
        scan(
            core(1, 1),
            48_000,
            core(2, 1),
            TierEU.RECIPE_UV,
            2000,
            new FluidStack[] { Materials.Titanium.getPlasma(16_000), fluid("molten.advancednitinol", 14_400) },
            ore("ringLaurenium", 64),
            ore("ringLaurenium", 64),
            ore("ringLaurenium", 64),
            ore("ringLaurenium", 64),
            ore("blockAdvancedNitinol", 16),
            ore("plateDenseTritanium", 64),
            ore("plateDenseTritanium", 64),
            ItemList.Field_Generator_UV.get(4),
            ItemList.ZPM_Coil.get(48));

        research(
            core(2, 1),
            48_000_000,
            10_240,
            8_000_000,
            32,
            core(3, 1),
            TierEU.RECIPE_UEV,
            800,
            new FluidStack[] { fluid("molten.radoxpoly", 640_000), fluid("molten.chromaticglass", 14_400),
                fluid("molten.metastable oganesson", 32_000), Materials.Titanium.getMolten(144) },
            ore("ringAstralTitanium", 64),
            ore("ringAstralTitanium", 64),
            ore("ringAstralTitanium", 64),
            ore("ringAstralTitanium", 64),
            ore("plateDenseAstralTitanium", 64),
            new Object[] { OrePrefixes.circuit.get(Materials.UIV), 32 },
            ItemList.ZPM3.get(4),
            ItemList.Field_Generator_UEV.get(4),
            singularity(12, 64),
            singularity(12, 64),
            singularity(12, 64),
            singularity(12, 64),
            ore("pipeSmallTitanium", 1),
            ore("pipeMediumTitanium", 1),
            ore("pipeLargeTitanium", 1),
            ore("pipeHugeTitanium", 1));

        scan(
            Part.EXTENSION.get(1),
            24_000,
            Part.COMPRESSION.get(16),
            TierEU.RECIPE_LuV,
            1600,
            new FluidStack[] { fluid("ic2coolant", 10_000), MaterialsAlloy.INDALLOY_140.getFluidStack(1440) },
            ItemList.Casing_StableTitanium.get(64),
            ItemList.Casing_StableTitanium.get(64),
            ItemList.Super_Tank_LV.get(1),
            ItemList.Super_Chest_LV.get(1),
            aeMaterial(33, 4),
            part(Mods.NewHorizonsCoreMod, "TitaniumPlatedReinforcedStone", 0, 64));
        scan(
            Part.COMPRESSION.get(1),
            48_000,
            Part.CONFINEMENT.get(2),
            TierEU.RECIPE_UV,
            6400,
            new FluidStack[] { fluid("supercoolant", 100_000), MaterialsAlloy.INDALLOY_140.getFluidStack(14_400) },
            ItemList.Casing_StableTitanium.get(64),
            ItemList.Casing_StableTitanium.get(64),
            ItemList.Casing_StableTitanium.get(64),
            ItemList.Casing_StableTitanium.get(64),
            ore("plateDoubleAdvancedNitinol", 8),
            aeMaterial(34, 16),
            ItemList.Quantum_Tank_LV.get(1),
            ItemList.Quantum_Chest_LV.get(1));
        research(
            Part.CONFINEMENT.get(1),
            480_000,
            128,
            2_000_000,
            8,
            Part.BARRIER.get(1),
            TierEU.RECIPE_UEV,
            12_800,
            new FluidStack[] { fluid("molten.radoxpoly", 576), fluid("molten.chromaticglass", 1440),
                fluid("molten.metastable oganesson", 1000), Materials.Titanium.getMolten(144) },
            ItemList.SpaceElevatorBaseCasing.get(64),
            ore("blockAstralTitanium", 48),
            aeMaterial(34, 32),
            aeMaterial(60, 1),
            ItemList.Quantum_Tank_IV.get(1),
            ItemList.Quantum_Chest_IV.get(1),
            ore("pipeHugeTitanium", 1));

        scan(
            GGItemList.AdvAssLine.get(1),
            64_000,
            GTNRItemList.ProductionLine.get(1),
            TierEU.RECIPE_LuV,
            8000,
            new FluidStack[] { Materials.Titanium.getMolten(16_416), Materials.Lubricant.getFluid(16_000),
                fluid("ic2uumatter", 4000) },
            core(1, 1),
            aeMaterial(59, 4),
            aeMaterial(58, 8),
            aeMaterial(57, 16),
            aeMaterial(38, 32),
            aeMaterial(37, 64),
            Part.EXTENSION.get(64),
            Part.EXTENSION.get(64),
            Part.EXTENSION.get(64),
            Part.EXTENSION.get(64),
            ItemList.Field_Generator_IV.get(4),
            machine(MetaTileEntityIDs.OpticalFiberCable, 1),
            ItemList.Tool_DataOrb.get(16),
            part(Mods.AppliedEnergistics2, "item.ItemMultiPart", 360, 1),
            ItemList.Casing_Pipe_Titanium.get(64));
    }

    private static void registerLineModules() {
        scan(
            Part.PRECISION.get(1),
            12_000,
            module(4, 1),
            TierEU.RECIPE_UV,
            1200,
            new FluidStack[] { fluid("refinedglue", 8000) },
            core(2, 2),
            machine(MetaTileEntityIDs.INDUSTRIAL_LASER_ENGRAVER_CONTROLLER, 64),
            ItemList.Duct_Tape.get(64),
            optional(Mods.OpenComputers, "item", 103, 9, ItemList.Circuit_Crystalprocessor.get(9)),
            machine(MetaTileEntityIDs.OpticalFiberCable, 9),
            optional(Mods.OpenComputers, "item", 69, 1, ItemList.Circuit_Crystalmainframe.get(1)),
            part(Mods.TecTech, "gt.blockcasingsTT", 3, 9),
            ore("wireGt01SuperconductorUV", 9));
        scan(
            Part.FLUID.get(1),
            12_000,
            module(5, 1),
            TierEU.RECIPE_UV,
            1200,
            new FluidStack[] { fluid("refinedglue", 8000), fluid("ic2pahoehoelava", 128_000),
                fluid("grade4purifiedwater", 128_000) },
            core(2, 2),
            machine(MetaTileEntityIDs.Controller_IndustrialFluidHeater, 64),
            machine(MetaTileEntityIDs.Controller_IndustrialRockBreaker, 64),
            ItemList.Machine_Multi_NeutroniumCompressor.get(4),
            part(Mods.GTPlusPlus, "MU-metaitem.01", 32044, 16),
            optional(Mods.ExtraUtilities, "nodeUpgrade", 2, 64, ItemList.Electric_Pump_IV.get(64)),
            part(Mods.GTPlusPlus, "dummyResearch", 0, 1),
            part(Mods.GregTech, "gt.blockcasings9", 1, 4),
            optional(Mods.Chisel, "netherStarChisel", 0, 1, ItemList.QuantumStar.get(1)));
        scan(
            Part.FORMING.get(1),
            12_000,
            module(6, 1),
            TierEU.RECIPE_UV,
            1200,
            new FluidStack[] { fluid("refinedglue", 8000) },
            GregtechItemList.Industrial_PlatePress.get(64),
            GregtechItemList.Industrial_CuttingFactoryController.get(64),
            GregtechItemList.Industrial_Extruder.get(64),
            GregtechItemList.Industrial_MacerationStack.get(64),
            optional(
                Mods.AE2Stuff,
                "Inscriber",
                0,
                1,
                part(Mods.AppliedEnergistics2, "tile.BlockAdvancedInscriber", 0, 1)),
            ItemList.Component_Sawblade_Diamond.get(1),
            ItemList.Shape_Extruder_Ingot.get(1),
            part(Mods.GTPlusPlus, "MU-metaitem.01", 32152, 1),
            GregtechItemList.Industrial_WireFactory.get(64),
            machine(MetaTileEntityIDs.Controller_IndustrialForgeHammer, 64),
            ore("wireGt01SuperconductorUV", 6),
            optional(Mods.ThaumicBases, "voidAnvil", 0, 16, ore("blockNeutronium", 16)),
            core(2, 2));
        scan(
            Part.SEPARATION.get(1),
            12_000,
            module(7, 1),
            TierEU.RECIPE_UV,
            1200,
            new FluidStack[] { fluid("refinedglue", 8000), fluid("grade4purifiedwater", 128_000) },
            GregtechItemList.Industrial_WashPlant.get(64),
            GregtechItemList.Industrial_Electrolyzer.get(64),
            GregtechItemList.Industrial_Centrifuge.get(64),
            GregtechItemList.Industrial_Sifter.get(64),
            GregtechItemList.SimpleDustWasher_UV.get(1),
            ore("stickLongNeutronium", 2),
            ItemList.Electric_Motor_UV.get(16),
            part(Mods.GTPlusPlus, "gtplusplus.blockcasings.2", 6, 64),
            machine(MetaTileEntityIDs.ELECTROMAGNETIC_SEPARATOR_UV, 64),
            GTUtility.copyAmount(64, LanthItemList.DIGESTER),
            ore("dustCooledMonaziteRareEarthConcentrate", 64),
            core(2, 2));

        research(
            Part.THERMAL.get(1),
            25_600,
            64,
            8_000_000,
            16,
            module(8, 1),
            TierEU.RECIPE_UEV,
            2000,
            new FluidStack[] { superGlue(128_000), new FluidStack(GTPPFluids.Cryotheum, 256_000),
                fluid("pyrotheum", 256_000) },
            GregtechItemList.Industrial_CokeOven.get(64),
            GregtechItemList.Machine_Adv_BlastFurnace.get(64),
            GregtechItemList.Industrial_Cryogenic_Freezer.get(64),
            ItemList.Casing_Coil_Cupronickel.get(64),
            part(Mods.NewHorizonsCoreMod, "QuintupleCompressedCoalCoke", 0, 2),
            ore("dustDarkAsh", 64),
            ItemList.Reactor_Coolant_Sp_6.get(1),
            core(3, 4));
        research(
            Part.ASSEMBLY.get(1),
            102_400,
            256,
            8_000_000,
            64,
            module(9, 1),
            TierEU.RECIPE_UEV,
            2000,
            new FluidStack[] { MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(256_000),
                Materials.Lubricant.getFluid(256_000) },
            machine(MetaTileEntityIDs.LaserVacuumPipe, 64),
            machine(MetaTileEntityIDs.UEV1024AtLaserTargetHatch, 64),
            ItemList.Casing_Grate.get(64),
            ItemList.Casing_Grate.get(64),
            ItemList.Casing_Assembler.get(64),
            ItemList.Casing_Assembler.get(64),
            ItemList.Casing_Assembler.get(64),
            ItemList.Casing_Assembler.get(64),
            ItemList.Machine_Multi_Assemblyline.get(64),
            GGItemList.AdvAssLine.get(64),
            GGItemList.AdvAssLine.get(64),
            core(3, 4),
            ItemList.Hatch_Input_Multi_2x2_UEV.get(4),
            ItemList.Casing_SolidSteel.get(64),
            ItemList.Casing_SolidSteel.get(64),
            ItemList.Hatch_Output_Bus_ME.get(1));
        research(
            Part.PARALLEL.get(1),
            51_200,
            128,
            8_000_000,
            32,
            module(10, 1),
            TierEU.RECIPE_UEV,
            2000,
            new FluidStack[] { MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(256_000),
                Materials.Lubricant.getFluid(256_000) },
            core(3, 4),
            machine(MetaTileEntityIDs.Mega_AlloyBlastSmelter, 64),
            ore("blockGlassUMV", 64),
            machine(MetaTileEntityIDs.AutoTapingMaintenanceHatch, 1),
            ItemList.Casing_Coil_AwakenedDraconium.get(16),
            ItemList.Casing_Coil_Infinity.get(8),
            ItemList.Casing_Coil_Hypogen.get(4),
            ItemList.Casing_Coil_Eternal.get(2),
            ore("wireGt01SuperconductorUIV", 30));

        research(
            Part.POWER.get(1),
            100_000,
            100,
            10_000_000,
            10,
            module(LineHardware.POWER, 1),
            TierEU.RECIPE_UEV,
            2000,
            new FluidStack[] { fluid("supercoolant", 256_000) },
            machine(MetaTileEntityIDs.LaserVacuumPipe, 64),
            machine(MetaTileEntityIDs.LaserVacuumPipe, 64),
            machine(MetaTileEntityIDs.LaserVacuumPipe, 64),
            ItemList.Sensor_UEV.get(32),
            NHItemList.LaserEmitter.get(),
            machine(MetaTileEntityIDs.UEV16384AtLaserTargetHatch, 1),
            ItemList.Emitter_UEV.get(64),
            machine(MetaTileEntityIDs.UEV16384AtLaserSourceHatch, 1),
            machine(MetaTileEntityIDs.LaserVacuumPipe, 64),
            machine(MetaTileEntityIDs.LaserVacuumPipe, 64),
            machine(MetaTileEntityIDs.LaserVacuumPipe, 64),
            ItemList.Sensor_UEV.get(32),
            core(3, 16));
        var storage = part(Mods.AppliedEnergistics2, "tile.BlockAdvancedCraftingUnit", 3, 64);
        research(
            Part.CAPACITY.get(1),
            (int) TierEU.RECIPE_UEV,
            512,
            (int) TierEU.RECIPE_UIV,
            64,
            module(LineHardware.CAPACITY, 1),
            TierEU.RECIPE_UIV,
            2000,
            new FluidStack[] { fluid("grade8purifiedwater", 256_000) },
            storage,
            storage.copy(),
            storage.copy(),
            storage.copy(),
            part(Mods.GregTech, "gt.blockreinforced", 12, 1),
            GTOreDictUnificator.get("compressedDirt4x", new ItemStack(Blocks.dirt), 1),
            part(Mods.GTPlusPlus, "blockCompressedObsidian", 4, 1),
            part(Mods.GTPlusPlus, "blockCompressedObsidian", 10, 1),
            core(3, 32));

        research(
            Part.BARRIER.get(1),
            512_000,
            256,
            8_000_000,
            16,
            module(LineHardware.EFFICIENCY, 1),
            TierEU.RECIPE_UEV,
            2000,
            new FluidStack[] { fluid("supercoolant", 256_000),
                MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(128_000) },
            core(3, 4),
            Part.BARRIER.get(4),
            ItemList.Hatch_Energy_UEV.get(16),
            ItemList.Field_Generator_UEV.get(8),
            ItemList.ZPM3.get(4),
            ore("wireGt16SuperconductorUEV", 32));
    }

    private static void registerLineUpgrades() {
        scan(
            module(0, 1),
            12_000,
            module(0, 2),
            TierEU.RECIPE_UV,
            1200,
            new FluidStack[] { fluid("refinedglue", 8000), fluid("ic2uumatter", 128_000) },
            core(1, 8),
            machine(MetaTileEntityIDs.Controller_MolecularTransformer, 64),
            machine(MetaTileEntityIDs.Controller_ElementalDuplicator, 64),
            machine(MetaTileEntityIDs.Hatch_Input_Elemental_Duplicator, 64),
            part(Mods.GTPlusPlus, "miscutils.blockcasings", 8, 48),
            part(Mods.GTPlusPlus, "gtplusplus.blockspecialcasings.1", 13, 56));
        scan(
            module(1, 1),
            12_000,
            module(1, 2),
            TierEU.RECIPE_UHV,
            1200,
            new FluidStack[] { fluid("refinedglue", 8000),
                fluid("naquadah based liquid fuel mkii (depleted)", 128_000) },
            core(1, 8),
            ItemRefer.Precise_Assembler.get(64),
            part(Mods.GoodGenerator, "preciseUnitCasing", 2, 64),
            part(Mods.Avaritia, "Dire_Crafting", 0, 64),
            part(Mods.GoodGenerator, "huiCircuit", 1, 64),
            part(Mods.GoodGenerator, "huiCircuit", 2, 32),
            part(Mods.GoodGenerator, "huiCircuit", 3, 16),
            part(Mods.GoodGenerator, "huiCircuit", 4, 8));
        scan(
            module(2, 1),
            12_000,
            module(2, 2),
            TierEU.RECIPE_UV,
            1200,
            new FluidStack[] { fluid("refinedglue", 8000), fluid("fluid.rocketfuelmixa", 128_000) },
            core(1, 8),
            machine(MetaTileEntityIDs.ChemicalPlant_Controller, 64),
            part(Mods.GTPlusPlus, "gtplusplus.blockspecialcasings.2", 3, 64),
            part(Mods.GTPlusPlus, "gtplusplus.blocktieredcasings.1", 9, 16),
            part(Mods.GalacticraftCore, "item.buggy", 0, 1));
        scan(
            module(3, 1),
            12_000,
            module(3, 2),
            TierEU.RECIPE_UV,
            1200,
            new FluidStack[] { fluid("refinedglue", 8000), Materials.Hydrogen.getPlasma(12_800) },
            core(1, 8),
            machine(MetaTileEntityIDs.COMET_Cyclotron, 64),
            part(Mods.GTPlusPlus, "gtplusplus.blockcasings.2", 9, 32),
            part(Mods.GTPlusPlus, "MU-metaitem.01", 32105, 4),
            part(Mods.GTPlusPlus, "itemDustRadioactiveMineralMix", 0, 1));

        research(
            module(4, 1),
            256_000,
            512,
            8_000_000,
            16,
            module(4, 2),
            TierEU.RECIPE_UIV,
            2000,
            new FluidStack[] { superGlue(128_000), fluid("supercoolant", 320_000) },
            machine(MetaTileEntityIDs.PCB_FACTORY_CONTROLLER, 64),
            machine(MetaTileEntityIDs.CircuitAssemblyLine, 64),
            part(Mods.BartWorks, "gt.bwMetaGeneratedItem0", 3, 64),
            ore("gemExquisitePrasiolite", 64),
            part(Mods.GregTech, "gt.blockcasings8", 14, 8),
            part(Mods.GregTech, "gt.blockcasings8", 10, 16),
            part(Mods.GregTech, "gt.blockcasings8", 12, 32),
            part(Mods.GregTech, "gt.blockcasings8", 13, 64),
            ItemList.Circuit_Parts_ResistorXSMD.get(64),
            ItemList.Circuit_Parts_CapacitorXSMD.get(64),
            ItemList.Circuit_Parts_DiodeXSMD.get(64),
            ItemList.Circuit_Parts_TransistorXSMD.get(64),
            ItemList.Circuit_Board_Optical.get(64),
            ItemList.Circuit_Board_Bio_Ultra.get(64),
            ItemList.Circuit_Board_Wetware_Extreme.get(64),
            core(2, 16));
        research(
            module(5, 1),
            128_000,
            256,
            8_000_000,
            4,
            module(5, 2),
            TierEU.RECIPE_UEV,
            2000,
            new FluidStack[] { superGlue(128_000), fluid("molten.metastable oganesson", 64_000),
                Materials.Radon.getPlasma(288_000) },
            machine(MetaTileEntityIDs.FusionComputer_UV2, 64),
            machine(MetaTileEntityIDs.FusionComputer_UV3, 64),
            machine(MetaTileEntityIDs.LargeFusionComputer4, 8),
            machine(MetaTileEntityIDs.LargeFusionComputer5, 8),
            part(Mods.GTPlusPlus, "gtplusplus.blockcasings.3", 13, 64),
            part(Mods.GTPlusPlus, "gtplusplus.blockcasings.6", 1, 64),
            part(Mods.GoodGenerator, "compactFusionCoil", 2, 24),
            part(Mods.GoodGenerator, "compactFusionCoil", 4, 24),
            ItemList.ZPM5.get(1),
            core(2, 16));
        research(
            module(6, 1),
            64_000,
            128,
            8_000_000,
            1,
            module(6, 2),
            TierEU.RECIPE_UEV,
            2000,
            new FluidStack[] { Materials.Lubricant.getFluid(128_000), fluid("grade7purifiedwater", 256_000) },
            machine(MetaTileEntityIDs.INTEGRATED_ORE_FACTORY_CONTROLLER, 64),
            ItemList.Electric_Motor_UEV.get(32),
            ItemList.Electric_Piston_UEV.get(8),
            ItemList.Electric_Pump_UEV.get(16),
            ItemList.Conveyor_Module_UEV.get(8),
            ItemList.Robot_Arm_UEV.get(8),
            new Object[] { OrePrefixes.circuit.get(Materials.UIV), 4 },
            part(Mods.AppliedEnergistics2, "item.ItemExtremeStorageCell.Singularity", 0, 1),
            ore("plateDoubleTitanium", 32),
            ore("rotorAstralTitanium", 16),
            core(2, 16));
        research(
            module(7, 1),
            10_240,
            16,
            2_000_000,
            1,
            module(7, 2),
            TierEU.RECIPE_UHV,
            2000,
            new FluidStack[] { superGlue(128_000), fluid("grade6purifiedwater", 256_000), fluid("xenoxene", 128_000),
                fluid("bacterialsludge", 24_000) },
            GTUtility.copyAmount(64, LanthItemList.DISSOLUTION_TANK),
            machine(MetaTileEntityIDs.BioVat, 64),
            ore("blockGlassUEV", 64),
            new ItemStack(Blocks.wooden_slab),
            machine(MetaTileEntityIDs.RadioHatch_HV, 64),
            singularity(26, 4),
            core(2, 16));

        research(
            module(8, 1),
            81_920_000,
            32_768,
            (int) TierEU.RECIPE_UMV,
            16,
            module(8, 2),
            TierEU.RECIPE_UXV,
            2000,
            new FluidStack[] { superGlue(10_240_000), fluid("primordialmatter", 8000), fluid("exciteddtsc", 8000),
                Materials.SpaceTime.getMolten(24_000) },
            machine(MetaTileEntityIDs.NANO_FORGE_CONTROLLER, 64),
            machine(MetaTileEntityIDs.TRANSCENDENT_PLASMA_MIXER_CONTROLLER, 64),
            machine(MetaTileEntityIDs.DTPF_CONTROLLER, 64),
            machine(MetaTileEntityIDs.NetworkSwitchWithQoS, 1),
            ore("naniteWhiteDwarfMatter", 1),
            ItemList.Machine_LV_Mixer.get(64),
            ItemList.Casing_Coil_Eternal.get(64),
            machine(MetaTileEntityIDs.OpticalFiberCable, 3),
            part(Mods.TecTech, "gt.blockcasingsBA0", 10, 32),
            part(Mods.TecTech, "gt.blockcasingsBA0", 11, 32),
            part(Mods.TecTech, "gt.stabilisation_field_generator", 0, 1),
            core(3, 32));
        research(
            module(9, 1),
            10_240_000,
            6144,
            (int) TierEU.RECIPE_UIV,
            16,
            module(9, 2),
            TierEU.RECIPE_UIV,
            2000,
            new FluidStack[] { superGlue(10_240_000), fluid("glyceryl", 128_000),
                MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(256_000), Materials.Lubricant.getFluid(256_000) },
            part(Mods.GoodGenerator, "componentAssemblylineCasing", 10, 16),
            part(Mods.GoodGenerator, "componentAssemblylineCasing", 10, 16),
            ore("blockSpaceTime", 4),
            ore("blockSpaceTime", 8),
            machine(MetaTileEntityIDs.ComponentAssemblyLine, 64),
            machine(MetaTileEntityIDs.ElectricImplosionCompressor, 64),
            ItemList.SpaceElevatorModuleAssemblerT3.get(16),
            ore("blockSpaceTime", 16),
            part(Mods.AppliedEnergistics2, "tile.BlockTinyTNT", 0, 1),
            part(Mods.AppliedEnergistics2, "tile.BlockTinyTNT", 0, 1),
            ore("blockSpaceTime", 4),
            ore("blockSpaceTime", 8),
            core(3, 32));
        research(
            module(10, 1),
            20_480_000,
            10_240,
            (int) TierEU.RECIPE_UMV,
            16,
            module(10, 2),
            TierEU.RECIPE_UXV,
            2000,
            new FluidStack[] { superGlue(10_240_000), fluid("naquadah based liquid fuel mkv (depleted)", 128_000),
                Materials.Eternity.getMolten(256_000), fluid("temporalfluid", 256_000) },
            machine(MetaTileEntityIDs.QuantumForceTransformer, 64),
            machine(MetaTileEntityIDs.FuelRefineFactory, 64),
            GregtechItemList.Industrial_MassFab.get(64),
            part(Mods.GTPlusPlus, "gtplusplus.blockcasings.5", 14, 64),
            part(Mods.GTPlusPlus, "gtplusplus.blockcasings.5", 10, 64),
            part(Mods.GTPlusPlus, "gtplusplus.blockcasings.4", 4, 64),
            part(Mods.GoodGenerator, "FRF_Coil_3", 0, 64),
            ore("lensOrundum", 1),
            ore("rotorExtremelyUnstableNaquadah", 16),
            ItemList.Timepiece.get(1),
            ItemList.NaquadriaSupersolid.get(1),
            ItemList.SuperconductorComposite.get(1),
            ItemList.StableAdhesive.get(1),
            core(3, 32));

        research(
            module(LineHardware.EFFICIENCY, 1),
            10_240_000,
            6144,
            (int) TierEU.RECIPE_UIV,
            16,
            module(LineHardware.EFFICIENCY, 2),
            TierEU.RECIPE_UIV,
            2000,
            new FluidStack[] { superGlue(10_240_000), Materials.SpaceTime.getMolten(24_000),
                fluid("grade8purifiedwater", 256_000) },
            core(3, 32),
            Part.BARRIER.get(32),
            ItemList.Hatch_Energy_UIV.get(32),
            ItemList.Field_Generator_UIV.get(16),
            ItemList.ZPM5.get(4),
            ore("wireGt16SuperconductorUIV", 64));
        research(
            module(LineHardware.CAPACITY, 1),
            (int) TierEU.UXV,
            32_767,
            (int) TierEU.UXV,
            64,
            module(LineHardware.CAPACITY, 2),
            Integer.MAX_VALUE - 1,
            Integer.MAX_VALUE - 1,
            new FluidStack[] { fluid("molten.magnetohydrodynamicallyconstrainedstarmatter", 20_000_000),
                fluid("molten.shirabon", 20_000_000), Materials.Titanium.getMolten(20_000_000),
                Materials.Silver.getMolten(20_000_000) },
            core(3, 64),
            core(3, 64),
            ItemList.Electric_Motor_UXV.get(64),
            ItemList.Electric_Pump_UXV.get(64),
            ItemList.Emitter_UXV.get(64),
            ItemList.Electric_Piston_UXV.get(64),
            ItemList.Sensor_UXV.get(64),
            ItemList.Robot_Arm_UXV.get(64),
            ItemList.GigaChad.get(1),
            part(Mods.TecTech, "gt.stabilisation_field_generator", 8, 48),
            ItemList.ZPM6.get(16),
            Materials.Titanium.getIngots(1),
            Materials.Silver.getIngots(1));
    }

    private static void scan(ItemStack sample, int scanTicks, ItemStack output, long eut, int duration,
        FluidStack[] fluids, ItemStack... inputs) {
        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, sample)
            .metadata(SCANNING, new Scanning(scanTicks, TierEU.RECIPE_LV))
            .itemInputs(inputs)
            .fluidInputs(fluids)
            .itemOutputs(output)
            .duration(duration)
            .eut(eut)
            .addTo(GTRecipeConstants.AssemblyLine);
    }

    private static void research(ItemStack sample, int computation, int perSecond, int voltage, int amps,
        ItemStack output, long eut, int duration, FluidStack[] fluids, Object... inputs) {
        TTRecipeAdder.addResearchableAssemblylineRecipe(
            sample,
            computation,
            perSecond,
            voltage,
            amps,
            inputs,
            fluids,
            output,
            duration,
            Math.toIntExact(eut));
    }

    private static ItemStack module(int index, int level) {
        return new ItemStack(BlockLoader.lineModule, 1, BlockLineModule.moduleMeta(index, level));
    }

    private static ItemStack core(int tier, int count) {
        return new ItemStack(BlockLoader.lineModule, count, tier - 1);
    }

    static ItemStack machine(MetaTileEntityIDs id, int count) {
        return new ItemStack(GregTechAPI.sBlockMachines, count, id.ID);
    }

    private static ItemStack part(Mods mod, String name, int meta, int count) {
        return GTModHandler.getModItem(mod.ID, name, count, meta);
    }

    static ItemStack aeMaterial(int meta, int count) {
        return part(Mods.AppliedEnergistics2, "item.ItemMultiMaterial", meta, count);
    }

    private static ItemStack optional(Mods mod, String name, int meta, int count, ItemStack fallback) {
        if (!mod.isModLoaded() || GameRegistry.findItem(mod.ID, name) == null) return fallback;
        return part(mod, name, meta, count);
    }

    private static ItemStack singularity(int meta, int count) {
        return optional(
            Mods.UniversalSingularities,
            "universal.general.singularity",
            meta,
            count,
            part(Mods.Avaritia, "Singularity", meta == 12 ? 5 : 3, count));
    }

    private static ItemStack ore(String name, int count) {
        return GTOreDictUnificator.get(name, count);
    }

    private static FluidStack fluid(String name, int amount) {
        return FluidRegistry.getFluidStack(name, amount);
    }

    private static FluidStack superGlue(int amount) {
        return fluid("molten.ethylcyanoacrylatesuperglue", amount);
    }

    private static void registerRoadOfHeaven() {
        int computationPerTick = 1_152;
        research(
            ItemList.SpaceElevatorController.get(1),
            computationPerTick * 4_000,
            computationPerTick * 20,
            (int) TierEU.UV,
            1,
            GTNRItemList.RoadOfHeaven.get(1),
            TierEU.RECIPE_UXV,
            1_700,
            new FluidStack[] { Materials.Infinity.getMolten(8_320),
                MaterialsElements.STANDALONE.CHRONOMATIC_GLASS.getFluidStack(4_288),
                MaterialsElements.STANDALONE.ASTRAL_TITANIUM.getFluidStack(8_320),
                Materials.SpaceTime.getMolten(8_320) },
            new Object[] { OrePrefixes.circuit.get(Materials.UXV), 64 },
            ItemList.SpaceElevatorController.get(64),
            ItemList.ZPM4.get(16),
            ItemList.Tool_DataOrb.get(16),
            ItemList.Sensor_UXV.get(8),
            ItemList.Electric_Motor_UXV.get(8),
            ItemList.Field_Generator_UXV.get(8),
            optional(Mods.DraconicEvolution, "draconicCore", 0, 8, ItemList.Gravistar.get(8)),
            GTOreDictUnificator.get(OrePrefixes.stickLong, Materials.Infinity, 64),
            GTOreDictUnificator.get(OrePrefixes.stickLong, Materials.CosmicNeutronium, 64),
            GTOreDictUnificator.get(OrePrefixes.stickLong, Materials.Neutronium, 64),
            WerkstoffLoader.Ruridit.get(OrePrefixes.stickLong, 64),
            GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.DraconiumAwakened, 32),
            GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Tritanium, 32),
            GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.CosmicNeutronium, 32),
            GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Infinity, 32));
    }

    private static void registerArcaneStarChart() {
        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, ItemList.Field_Generator_UHV.get(1))
            .metadata(SCANNING, new Scanning(20 * 60, TierEU.RECIPE_UHV))
            .itemInputs(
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
            .eut(TierEU.RECIPE_UEV)
            .addTo(GTRecipeConstants.AssemblyLine);
    }

    private static void registerSuperBlastSmelter() {
        research(
            ItemList.Machine_Multi_Furnace.get(1),
            1_024_000,
            256,
            (int) TierEU.RECIPE_UHV,
            1,
            GTNRItemList.SuperBlastSmelter.get(1),
            TierEU.RECIPE_UHV,
            1_200,
            new FluidStack[] { Materials.Cobalt.getMolten(5_760), Materials.Niobium.getMolten(5_760),
                MaterialsElements.getInstance().POLONIUM.getFluidStack(5_760),
                MaterialsElements.getInstance().PROTACTINIUM.getFluidStack(5_760) },
            GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.TungstenCarbide, 64),
            GregtechItemList.Machine_Adv_BlastFurnace.get(64),
            GregtechItemList.Industrial_AlloyBlastSmelter.get(64),
            ItemList.Field_Generator_UV.get(64),
            ItemList.FluidRegulator_IV.get(64),
            new Object[] { OrePrefixes.circuit.get(Materials.UEV), 64 },
            Materials.Carbon.getNanite(64),
            GTOreDictUnificator.get(OrePrefixes.wireGt16, Materials.SuperconductorUHV, 64),
            GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.TungstenSteel, 14),
            WerkstoffLoader.RhodiumPlatedPalladium.get(OrePrefixes.plateDense, 14),
            GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.NaquadahAlloy, 14),
            GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.Neutronium, 14),
            GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Gallium, 64),
            GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Chrome, 64),
            GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Cobalt, 64),
            GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.SuperconductorUHVBase, 64));
    }

    private static void registerMegaDistillery() {
        research(
            GregtechItemList.Machine_Adv_DistillationTower.get(1),
            2_400_000,
            600,
            (int) TierEU.RECIPE_UHV,
            1,
            GTNRItemList.MegaDistillery.get(1),
            TierEU.RECIPE_UHV,
            800,
            new FluidStack[] { Materials.SolderingAlloy.getMolten(1_152),
                MaterialsAlloy.INDALLOY_140.getFluidStack(1_152), Materials.StainlessSteel.getMolten(2_304),
                Materials.PolyvinylChloride.getMolten(2_880) },
            ItemList.Distillation_Tower.get(16),
            GregtechItemList.Controller_IndustrialFluidHeater.get(16),
            GTOreDictUnificator.get(OrePrefixes.pipeHuge, Materials.TungstenSteel, 8),
            ItemList.Electric_Pump_UHV.get(16),
            ItemList.Sensor_UHV.get(4),
            new Object[] { OrePrefixes.circuit.get(Materials.UHV), 4 },
            GTOreDictUnificator.get(OrePrefixes.wireGt16, Materials.AnnealedCopper, 32),
            MaterialsAlloy.AQUATIC_STEEL.getPlate(32));
    }

    private static void registerMegaPresser() {
        research(
            ItemList.IndustrialFormingPress.get(1),
            1_024_000,
            256,
            (int) TierEU.RECIPE_UHV,
            1,
            GTNRItemList.MegaPresser.get(1),
            TierEU.RECIPE_UHV,
            1_200,
            new FluidStack[] { MaterialsAlloy.INDALLOY_140.getFluidStack(9_216), Materials.Neutronium.getMolten(5_760),
                Materials.NaquadahAlloy.getMolten(5_760), Materials.Lubricant.getFluid(32_000) },
            GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.Neutronium, 16),
            ItemList.IndustrialFormingPress.get(16),
            ItemList.BendingMachineUHV.get(16),
            ItemList.ForgeHammerUHV.get(16),
            ItemList.FormingPressUHV.get(16),
            ItemList.Robot_Arm_UHV.get(16),
            ItemList.Electric_Piston_UHV.get(64),
            ItemList.Electric_Motor_UHV.get(32),
            new Object[] { OrePrefixes.circuit.get(Materials.UEV), 16 },
            GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.Neutronium, 16),
            GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.NaquadahAlloy, 16),
            GTOreDictUnificator.get(OrePrefixes.stickLong, Materials.TungstenCarbide, 64),
            GTOreDictUnificator.get(OrePrefixes.screw, Materials.NaquadahAlloy, 64),
            GTOreDictUnificator.get(OrePrefixes.wireGt16, Materials.SuperconductorUHV, 16));
    }

    private static void registerMegaWiremill() {
        research(
            ItemList.IndustrialWireFactory.get(1),
            1_024_000,
            256,
            (int) TierEU.RECIPE_UHV,
            1,
            GTNRItemList.MegaWiremill.get(1),
            TierEU.RECIPE_UHV,
            1_200,
            new FluidStack[] { MaterialsAlloy.INDALLOY_140.getFluidStack(9_216), Materials.Neutronium.getMolten(5_760),
                Materials.NaquadahAlloy.getMolten(5_760), Materials.Lubricant.getFluid(32_000) },
            GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.Neutronium, 16),
            ItemList.IndustrialWireFactory.get(16),
            ItemList.WiremillUHV.get(16),
            ItemList.Electric_Motor_UHV.get(32),
            ItemList.Conveyor_Module_UHV.get(16),
            ItemList.Robot_Arm_UHV.get(8),
            new Object[] { OrePrefixes.circuit.get(Materials.UHV), 16 },
            GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.NaquadahAlloy, 16),
            GTOreDictUnificator.get(OrePrefixes.stickLong, Materials.TungstenCarbide, 64),
            GTOreDictUnificator.get(OrePrefixes.wireGt16, Materials.SuperconductorUHV, 16));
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

    private static void registerIntegratedAssembler() {
        research(
            ItemRefer.Precise_Assembler.get(1),
            64_000,
            128,
            (int) TierEU.RECIPE_UHV,
            1,
            GTNRItemList.IntegratedAssembler.get(1),
            TierEU.RECIPE_UHV,
            800,
            new FluidStack[] { MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(5760),
                Materials.Kanthal.getMolten(5760), MaterialsElements.getInstance().CALIFORNIUM.getFluidStack(2880),
                MaterialsElements.getInstance().FERMIUM.getFluidStack(2880) },
            ItemList.AssemblingMachineUHV.get(32),
            ItemRefer.Precise_Electronic_Unit_T4.get(16),
            ItemList.FluidRegulator_UHV.get(32),
            ItemList.Robot_Arm_UHV.get(64),
            new Object[] { OrePrefixes.circuit.get(Materials.UIV), 32 },
            GTOreDictUnificator.get(OrePrefixes.screw, Materials.TungstenCarbide, 64),
            GTOreDictUnificator.get(OrePrefixes.screw, Materials.YttriumBariumCuprate, 64),
            WerkstoffLoader.RhodiumPlatedPalladium.get(OrePrefixes.screw, 64),
            GTOreDictUnificator.get(OrePrefixes.screw, Materials.NaquadahAlloy, 64),
            GTOreDictUnificator.get(OrePrefixes.stickLong, Materials.HSSS, 32),
            GTOreDictUnificator.get(OrePrefixes.stickLong, Materials.TungstenCarbide, 32),
            GTOreDictUnificator.get(OrePrefixes.stickLong, Materials.TungstenSteel, 32),
            GTOreDictUnificator.get(OrePrefixes.stickLong, Materials.Ultimet, 32),
            MaterialsAlloy.LAFIUM.getPlate(16),
            GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Iridium, 8));
    }

    private static void registerGtlPcbFactory() {
        research(
            ItemList.Circuit_Board_Bio.get(1),
            512_000,
            128,
            (int) TierEU.RECIPE_UHV,
            1,
            GTNRItemList.GtlPcbFactory.get(1),
            TierEU.RECIPE_UHV,
            600,
            new FluidStack[] { Materials.SolderingAlloy.getMolten(2592), Materials.BismuthBronze.getMolten(2582),
                MaterialsAlloy.INDALLOY_140.getFluidStack(1440), Materials.NaquadahEnriched.getMolten(1296) },
            ItemList.PCBFactory.get(1),
            ItemList.PCBBioChamber.get(1),
            ItemList.PCBCoolingTower.get(1),
            GTOreDictUnificator.get(OrePrefixes.frameGt, Materials.Neutronium, 4),
            ItemList.Machine_UV_CircuitAssembler.get(4),
            machine(MetaTileEntityIDs.ChemicalPlant_Controller, 4),
            new Object[] { OrePrefixes.circuit.get(Materials.UEV), 4 },
            ItemList.Robot_Arm_UHV.get(4),
            ItemList.Electric_Pump_UHV.get(4),
            ItemList.Sensor_UHV.get(2),
            ItemList.Emitter_UHV.get(2),
            ItemList.Field_Generator_UHV.get(1),
            Materials.Neutronium.getNanite(2),
            Materials.Silver.getNanite(2),
            MaterialsAlloy.LEAGRISIUM.getPlateDouble(16));
    }

    private static void registerMegaCanner() {
        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, ItemList.Machine_Multi_Canner.get(1))
            .metadata(SCANNING, new Scanning(1200, TierEU.RECIPE_UV))
            .itemInputs(
                ItemList.Machine_Multi_Canner.get(16),
                machine(MetaTileEntityIDs.HULL_UHV, 8),
                ItemList.Electric_Pump_UHV.get(32),
                ItemList.Electric_Motor_UHV.get(16),
                ItemList.Robot_Arm_UHV.get(8),
                ItemList.Conveyor_Module_UHV.get(16),
                ItemList.Sensor_UHV.get(8),
                new Object[] { OrePrefixes.circuit.get(Materials.UHV), 16 })
            .fluidInputs(Materials.SolderingAlloy.getMolten(36_864), Materials.Polytetrafluoroethylene.getMolten(9_216))
            .itemOutputs(GTNRItemList.MegaCanner.get(1))
            .duration(3_600)
            .eut(TierEU.RECIPE_UHV)
            .addTo(GTRecipeConstants.AssemblyLine);
    }

    private static void registerHydrothermalLeachingComplex() {
        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, GTUtility.copyAmount(1, LanthItemList.DIGESTER))
            .metadata(SCANNING, new Scanning(1200, TierEU.RECIPE_UHV))
            .itemInputs(
                GTUtility.copyAmount(4, LanthItemList.DIGESTER),
                GTUtility.copyAmount(4, LanthItemList.DISSOLUTION_TANK),
                ItemList.Hull_UEV.get(8),
                ItemList.Electric_Pump_UEV.get(32),
                ItemList.Electric_Motor_UEV.get(16),
                ItemList.Robot_Arm_UEV.get(16),
                ItemList.Sensor_UEV.get(16),
                ItemList.Field_Generator_UEV.get(8),
                ItemList.Casing_Advanced_Iridium.get(64),
                ItemList.Casing_Pipe_Polytetrafluoroethylene.get(64),
                ItemList.Casing_Gearbox_TungstenSteel.get(32),
                Materials.Osmium.getPlates(64),
                new Object[] { OrePrefixes.circuit.get(Materials.UEV), 16 })
            .fluidInputs(Materials.SolderingAlloy.getMolten(36_864), Materials.Polytetrafluoroethylene.getMolten(9_216))
            .itemOutputs(GTNRItemList.HydrothermalLeachingComplex.get(1))
            .duration(7_200)
            .eut(TierEU.RECIPE_UEV)
            .addTo(GTRecipeConstants.AssemblyLine);
    }

    private static void registerMineralLiberationFlotationComplex() {
        GTValues.RA.stdBuilder()
            .metadata(RESEARCH_ITEM, GregtechItemList.Controller_IsaMill.get(1))
            .metadata(SCANNING, new Scanning(1200, TierEU.RECIPE_UV))
            .itemInputs(
                GregtechItemList.Controller_IsaMill.get(4),
                ItemList.FlotationCell.get(4),
                machine(MetaTileEntityIDs.HULL_UHV, 4),
                GTNRItemList.PikyoniumCasing.get(16),
                ItemList.Electric_Motor_UHV.get(8),
                ItemList.Electric_Pump_UHV.get(8),
                ItemList.Robot_Arm_UHV.get(4),
                ItemList.Sensor_UHV.get(4),
                ItemList.Field_Generator_UHV.get(2),
                new Object[] { OrePrefixes.circuit.get(Materials.UHV), 8 },
                Materials.Neutronium.getPlates(32))
            .fluidInputs(
                Materials.SolderingAlloy.getMolten(9_216),
                Materials.Lubricant.getFluid(8_000),
                Materials.Polytetrafluoroethylene.getMolten(4_608))
            .itemOutputs(GTNRItemList.MineralLiberationFlotationComplex.get(1))
            .duration(2_400)
            .eut(TierEU.RECIPE_UHV)
            .addTo(GTRecipeConstants.AssemblyLine);
    }

    private static void registerHolySeparator() {
        research(
            ItemList.IndustrialCuttingMachine.get(1),
            1_024_000,
            256,
            (int) TierEU.RECIPE_UEV,
            1,
            GTNRItemList.HolySeparator.get(1),
            TierEU.RECIPE_UEV,
            1_000,
            new FluidStack[] { MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(1440),
                Materials.Dysprosium.getMolten(2880), WerkstoffLoader.Rhodium.getMolten(2880),
                Materials.Flerovium.getMolten(2880) },
            GTNRItemList.UniversalJointFactory.get(16),
            ItemList.MaceratorUHV.get(4),
            ItemList.CuttingMachineUHV.get(4),
            ItemList.LatheUHV.get(4),
            ItemList.CentrifugeUHV.get(4),
            ItemList.Robot_Arm_UEV.get(16),
            new Object[] { OrePrefixes.circuit.get(Materials.UIV), 8 },
            GTOreDictUnificator.get(OrePrefixes.gearGt, Materials.Neutronium, 8),
            WerkstoffLoader.RhodiumPlatedPalladium.get(OrePrefixes.gearGtSmall, 64),
            GTOreDictUnificator.get(OrePrefixes.stickLong, Materials.Orichalcum, 32),
            GTOreDictUnificator.get(OrePrefixes.pipeRestrictiveHuge, Materials.Osmium, 16),
            GTOreDictUnificator.get(OrePrefixes.plate, Materials.Naquadria, 16));
    }

    private static void registerMicrobialDominator() {
        research(
            machine(MetaTileEntityIDs.BioVat, 1),
            2_048_000,
            512,
            (int) TierEU.RECIPE_UEV,
            4,
            GTNRItemList.MicrobialDominator.get(1),
            TierEU.RECIPE_UIV,
            2_400,
            new FluidStack[] { MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(14_400),
                Materials.CosmicNeutronium.getMolten(28_800), Materials.GrowthMediumSterilized.getFluid(8_000),
                Materials.BioMediumSterilized.getFluid(4_000) },
            machine(MetaTileEntityIDs.BioVat, 16),
            machine(MetaTileEntityIDs.BioLab_UIV, 4),
            machine(MetaTileEntityIDs.RadioHatch_HV, 4),
            ItemList.Hull_UIV.get(4),
            ItemList.Electric_Motor_UIV.get(8),
            ItemList.Electric_Pump_UIV.get(16),
            ItemList.Sensor_UIV.get(8),
            ItemList.Field_Generator_UIV.get(4),
            new Object[] { OrePrefixes.circuit.get(Materials.UIV), 16 },
            ItemList.Circuit_Chip_Biocell.get(64),
            GTOreDictUnificator.get(OrePrefixes.plateDense, Materials.Infinity, 16),
            GTOreDictUnificator.get(OrePrefixes.wireGt16, Materials.SuperconductorUIV, 16));
    }

    private static void registerFieldExtruderFactory() {
        research(
            ItemList.IndustrialExtruder.get(1),
            1_024_000,
            256,
            (int) TierEU.RECIPE_UEV,
            1,
            GTNRItemList.FieldExtruderFactory.get(1),
            TierEU.RECIPE_UEV,
            800,
            new FluidStack[] { MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(2304),
                Materials.Platinum.getMolten(4608), Materials.EpoxidFiberReinforced.getMolten(4608),
                Materials.SuperconductorUVBase.getMolten(4608) },
            GTNRItemList.UniversalJointFactory.get(16),
            ItemList.ExtruderUHV.get(4),
            ItemList.CompressorUHV.get(4),
            ItemList.Field_Generator_UEV.get(8),
            ItemList.Emitter_UEV.get(4),
            new Object[] { OrePrefixes.circuit.get(Materials.UIV), 4 },
            Materials.Neutronium.getNanite(4),
            ItemList.BlockHighPressureResistantCasing.get(64),
            GGMaterial.dalisenite.get(OrePrefixes.plate, 64));
    }

    private static void registerSuperconductingElectromagnetism() {
        research(
            ItemList.Casing_Coil_Superconductor.get(1),
            1_024_000,
            256,
            (int) TierEU.RECIPE_UEV,
            1,
            GTNRItemList.SuperconductingElectromagnetism.get(1),
            TierEU.RECIPE_UEV,
            1_200,
            new FluidStack[] { MaterialsAlloy.INDALLOY_140.getFluidStack(2880),
                MaterialMisc.MUTATED_LIVING_SOLDER.getFluidStack(2880), Materials.SolderingAlloy.getMolten(5760),
                Materials.SuperconductorUVBase.getMolten(5760) },
            ItemList.IndustrialElectrolyzer.get(4),
            ItemList.Machine_Multi_IndustrialElectromagneticSeparator.get(4),
            ItemList.IndustrialArcFurnace.get(4),
            ItemList.Emitter_UV.get(16),
            new Object[] { OrePrefixes.circuit.get(Materials.UEV), 8 },
            GTOreDictUnificator.get(OrePrefixes.wireFine, Materials.SuperconductorZPMBase, 64),
            GTOreDictUnificator.get(OrePrefixes.wireFine, Materials.SuperconductorZPMBase, 64),
            GTOreDictUnificator.get(OrePrefixes.wireFine, Materials.SuperconductorZPMBase, 64),
            GTOreDictUnificator.get(OrePrefixes.wireFine, Materials.SuperconductorZPMBase, 64),
            GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Tantalum, 8),
            GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Silver, 8),
            GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Silicon, 8),
            WerkstoffLoader.Ruthenium.get(OrePrefixes.plate, 16));
    }

    private static void registerCrystallineInfinity() {
        research(
            ItemList.Machine_Multi_Autoclave.get(1),
            1_024_000,
            256,
            (int) TierEU.RECIPE_UHV,
            1,
            GTNRItemList.CrystallineInfinity.get(1),
            TierEU.RECIPE_UHV,
            600,
            new FluidStack[] { Materials.Lanthanum.getMolten(2_304), Materials.CobaltBrass.getMolten(5_760),
                Materials.BatteryAlloy.getMolten(5_760), Materials.Molybdenum.getMolten(1_296) },
            ItemList.AutoclaveUHV.get(4),
            ItemList.ChemicalBathUHV.get(4),
            ItemList.OreWashingPlantUHV.get(4),
            ItemList.Emitter_UHV.get(16),
            ItemList.Electric_Pump_UHV.get(16),
            GTOreDictUnificator.get(OrePrefixes.rotor, Materials.Adamantium, 8),
            Materials.Carbon.getNanite(4),
            new Object[] { OrePrefixes.circuit.get(Materials.UHV), 32 },
            GTOreDictUnificator.get(OrePrefixes.cableGt08, Materials.Bedrockium, 16),
            GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.SuperconductorUHVBase, 16),
            GTOreDictUnificator.get(OrePrefixes.plateDouble, Materials.Tritanium, 32));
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
