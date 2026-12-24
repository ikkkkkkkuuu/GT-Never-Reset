package com.xyp.gtneverreset.common.crafting.line;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;

import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import bartworks.API.recipe.BartWorksRecipeMaps;
import goodgenerator.api.recipe.GoodGeneratorRecipeMaps;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gtnhintergalactic.recipe.IGRecipeMaps;
import gtnhlanth.api.recipe.LanthanidesRecipeMaps;
import gtnhlanth.common.register.LanthItemList;

/** The module gates a machine family. Voltage remains a separate constraint of the installed core. */
final class LineMachines {

    private static final List<List<RecipeMap<?>>> FAMILIES = new ArrayList<>();
    private static final Map<String, LineMachines> BY_MAP = new HashMap<>();
    static final List<List<RecipeMap<?>>> GROUPS;
    final int module;
    final int level;
    final Supplier<ItemStack> machine;

    static {
        for (int i = 0; i < 11; i++) FAMILIES.add(new CopyOnWriteArrayList<>());
        add(0, 1, MetaTileEntityIDs.LCR_CONTROLLER, RecipeMaps.multiblockChemicalReactorRecipes);
        add(0, 1, MetaTileEntityIDs.CHEMICAL_REACTOR_IV, RecipeMaps.chemicalReactorRecipes);
        add(0, 1, MetaTileEntityIDs.IndustrialMixer, RecipeMaps.mixerRecipes, RecipeMaps.mixerNonCellRecipes);
        add(0, 1, () -> GTNRItemList.ModernMixerIV.get(1), GTNRRecipeMaps.MODERN_MIXER_RECIPES);
        add(0, 2, MetaTileEntityIDs.MolecularTransformer, RecipeMaps.molecularTransformerRecipes);
        add(0, 2, MetaTileEntityIDs.Controller_ElementalDuplicator, RecipeMaps.replicatorRecipes);
        add(1, 1, MetaTileEntityIDs.GT4_Multi_Crafter, RecipeMaps.assemblerRecipes);
        add(1, 1, MetaTileEntityIDs.IndustrialPackager, RecipeMaps.packagerRecipes, RecipeMaps.unpackagerRecipes);
        add(1, 2, MetaTileEntityIDs.PreciseAssembler, GoodGeneratorRecipeMaps.preciseAssemblerRecipes);
        add(2, 1, MetaTileEntityIDs.OIL_CRACKER_CONTROLLER, RecipeMaps.crackingRecipes);
        add(
            2,
            1,
            MetaTileEntityIDs.DISTILLATION_TOWER_CONTROLLER,
            RecipeMaps.distillationTowerRecipes,
            RecipeMaps.distilleryRecipes);
        add(2, 2, MetaTileEntityIDs.ChemicalPlant_Controller, RecipeMaps.chemicalPlantRecipes);
        add(3, 1, MetaTileEntityIDs.MULTI_SMELTER_CONTROLLER, RecipeMaps.furnaceRecipes);
        add(3, 1, MetaTileEntityIDs.Industrial_AlloySmelter, RecipeMaps.alloySmelterRecipes);
        add(3, 1, MetaTileEntityIDs.IndustrialArcFurnace, RecipeMaps.arcFurnaceRecipes);
        add(3, 1, MetaTileEntityIDs.LargeThermalRefinery, RecipeMaps.thermalCentrifugeRecipes);
        add(3, 2, MetaTileEntityIDs.COMET_Cyclotron, RecipeMaps.cyclotronRecipes);
        add(4, 1, MetaTileEntityIDs.MULTI_LATHE_CONTROLLER, RecipeMaps.latheRecipes);
        add(4, 1, MetaTileEntityIDs.INDUSTRIAL_LASER_ENGRAVER_CONTROLLER, RecipeMaps.laserEngraverRecipes);
        add(4, 1, MetaTileEntityIDs.POLARIZER_IV, RecipeMaps.polarizerRecipes);
        add(4, 1, MetaTileEntityIDs.INDUSTRIAL_COMPRESSOR_CONTROLLER, RecipeMaps.compressorRecipes);
        add(4, 1, MetaTileEntityIDs.FERMENTER_IV, RecipeMaps.fermentingRecipes);
        add(4, 1, MetaTileEntityIDs.LARGE_FLUID_EXTRACTOR, RecipeMaps.fluidExtractionRecipes);
        add(4, 1, MetaTileEntityIDs.INDUSTRIAL_EXTRACTOR_CONTROLLER, RecipeMaps.extractorRecipes);
        add(4, 1, MetaTileEntityIDs.MULTI_AUTOCLAVE_CONTROLLER, RecipeMaps.autoclaveRecipes);
        add(4, 1, MetaTileEntityIDs.MULTI_FLUID_SHAPER_CONTROLLER, RecipeMaps.fluidSolidifierRecipes);
        add(4, 2, MetaTileEntityIDs.PCB_FACTORY_CONTROLLER, RecipeMaps.pcbFactoryRecipes);
        add(4, 2, MetaTileEntityIDs.CircuitAssemblyLine, BartWorksRecipeMaps.circuitAssemblyLineRecipes);
        add(5, 1, MetaTileEntityIDs.Controller_IndustrialFluidHeater, RecipeMaps.fluidHeaterRecipes);
        add(5, 1, MetaTileEntityIDs.Controller_IndustrialRockBreaker, RecipeMaps.multiblockRockBreakerRecipes);
        add(5, 1, MetaTileEntityIDs.NEUTRONIUM_COMPRESSOR_CONTROLLER, RecipeMaps.neutroniumCompressorRecipes);
        add(5, 1, MetaTileEntityIDs.MULTI_CANNER_CONTROLLER, RecipeMaps.cannerRecipes);
        add(5, 2, MetaTileEntityIDs.LargeFusionComputer5, RecipeMaps.fusionRecipes);
        add(5, 2, MetaTileEntityIDs.PURIFICATION_UNIT_CLARIFIER, RecipeMaps.purificationClarifierRecipes);
        add(5, 2, MetaTileEntityIDs.PURIFICATION_UNIT_OZONATION, RecipeMaps.purificationOzonationRecipes);
        add(5, 2, MetaTileEntityIDs.PURIFICATION_UNIT_FLOCCULATOR, RecipeMaps.purificationFlocculationRecipes);
        add(5, 2, MetaTileEntityIDs.PURIFICATION_UNIT_PH_ADJUSTMENT, RecipeMaps.purificationPhAdjustmentRecipes);
        add(5, 2, MetaTileEntityIDs.PURIFICATION_UNIT_PLASMA_HEATER, RecipeMaps.purificationPlasmaHeatingRecipes);
        add(5, 2, MetaTileEntityIDs.PURIFICATION_UNIT_UV_TREATMENT, RecipeMaps.purificationUVTreatmentRecipes);
        add(5, 2, MetaTileEntityIDs.PURIFICATION_UNIT_DEGASIFIER, RecipeMaps.purificationDegasifierRecipes);
        add(
            5,
            2,
            MetaTileEntityIDs.PURIFICATION_UNIT_PARTICLE_EXTRACTOR,
            RecipeMaps.purificationParticleExtractionRecipes);
        add(6, 1, MetaTileEntityIDs.IndustrialBendingMachine, RecipeMaps.benderRecipes);
        add(6, 1, MetaTileEntityIDs.IndustrialForgeHammer, RecipeMaps.hammerRecipes);
        add(6, 1, MetaTileEntityIDs.IndustrialWireMill, RecipeMaps.wiremillRecipes);
        add(6, 1, MetaTileEntityIDs.IndustrialCuttingMachine, RecipeMaps.cutterRecipes);
        add(6, 1, MetaTileEntityIDs.IndustrialFormingPress, RecipeMaps.formingPressRecipes);
        add(6, 1, MetaTileEntityIDs.IndustrialExtruder, RecipeMaps.extruderRecipes);
        add(6, 1, MetaTileEntityIDs.MacerationStack, RecipeMaps.maceratorRecipes);
        add(6, 2, MetaTileEntityIDs.Controller_IsaMill, RecipeMaps.millingRecipes);
        add(
            7,
            1,
            MetaTileEntityIDs.IndustrialCentrifuge,
            RecipeMaps.centrifugeRecipes,
            RecipeMaps.centrifugeNonCellRecipes);
        add(
            7,
            1,
            MetaTileEntityIDs.IndustrialElectrolyzer,
            RecipeMaps.electrolyzerRecipes,
            RecipeMaps.electrolyzerNonCellRecipes);
        add(
            7,
            1,
            MetaTileEntityIDs.INDUSTRIAL_ELECTROMAGNETIC_SEPARATOR_CONTROLLER,
            RecipeMaps.electroMagneticSeparatorRecipes);
        add(7, 1, MetaTileEntityIDs.OreWashingPlant, RecipeMaps.oreWasherRecipes);
        add(7, 1, MetaTileEntityIDs.LargeSifter, RecipeMaps.sifterRecipes);
        add(7, 1, MetaTileEntityIDs.IndustrialChemicalBath, RecipeMaps.chemicalBathRecipes);
        add(7, 1, () -> LanthItemList.DIGESTER, LanthanidesRecipeMaps.digesterRecipes);
        add(7, 2, () -> LanthItemList.DISSOLUTION_TANK, LanthanidesRecipeMaps.dissolutionTankRecipes);
        add(7, 2, MetaTileEntityIDs.BioVat, BartWorksRecipeMaps.bacterialVatRecipes);
        add(7, 2, MetaTileEntityIDs.FlotationCell, RecipeMaps.flotationCellRecipes);
        add(8, 1, MetaTileEntityIDs.VACUUM_FREEZER_CONTROLLER, RecipeMaps.vacuumFreezerRecipes);
        add(8, 1, MetaTileEntityIDs.PYROLYSE_OVEN_CONTROLLER, RecipeMaps.pyrolyseRecipes);
        add(
            8,
            1,
            MetaTileEntityIDs.IndustrialCokeOven,
            RecipeMaps.industrialCokeOvenRecipes,
            RecipeMaps.cokeOvenRecipes);
        add(8, 1, MetaTileEntityIDs.GT_Dehydrator_IV, RecipeMaps.chemicalDehydratorNonCellRecipes);
        add(8, 1, MetaTileEntityIDs.Controller_Vacuum_Furnace, RecipeMaps.vacuumFurnaceRecipes);
        add(8, 1, MetaTileEntityIDs.EBF_CONTROLLER, RecipeMaps.blastFurnaceRecipes);
        add(8, 2, MetaTileEntityIDs.NANO_FORGE_CONTROLLER, RecipeMaps.nanoForgeRecipes);
        add(8, 2, MetaTileEntityIDs.DTPF_CONTROLLER, RecipeMaps.plasmaForgeRecipes);
        add(8, 2, MetaTileEntityIDs.TRANSCENDENT_PLASMA_MIXER_CONTROLLER, RecipeMaps.transcendentPlasmaMixerRecipes);
        add(9, 1, MetaTileEntityIDs.ASSEMBLING_LINE_CONTROLLER, RecipeMaps.assemblylineVisualRecipes);
        add(9, 1, MetaTileEntityIDs.CIRCUIT_ASSEMBLER_IV, RecipeMaps.circuitAssemblerRecipes);
        add(
            9,
            2,
            MetaTileEntityIDs.ElectricImplosionCompressor,
            BartWorksRecipeMaps.electricImplosionCompressorRecipes);
        add(9, 2, MetaTileEntityIDs.ComponentAssemblyLine, GoodGeneratorRecipeMaps.componentAssemblyLineRecipes);
        add(9, 2, MetaTileEntityIDs.SpaceElevatorModuleAssemblerT3, IGRecipeMaps.spaceAssemblerRecipes);
        add(10, 1, MetaTileEntityIDs.Industrial_AlloyBlastSmelter, RecipeMaps.alloyBlastSmelterRecipes);
        add(10, 2, MetaTileEntityIDs.NaquadahFuelRefinery, GoodGeneratorRecipeMaps.naquadahFuelRefineFactoryRecipes);
        add(10, 2, MetaTileEntityIDs.NeutronActivator, GoodGeneratorRecipeMaps.neutronActivatorRecipes);
        add(10, 2, MetaTileEntityIDs.QuantumForceTransformer, RecipeMaps.quantumForceTransformerRecipes);
        add(10, 2, MetaTileEntityIDs.Industrial_MassFab, RecipeMaps.multiblockMassFabricatorRecipes);
        GROUPS = FAMILIES.stream()
            .map(Collections::unmodifiableList)
            .toList();
    }

    private LineMachines(int module, int level, Supplier<ItemStack> machine) {
        this.module = module;
        this.level = level;
        this.machine = machine;
    }

    static LineMachines of(String name) {
        return BY_MAP.get(name);
    }

    private static void add(int module, int level, MetaTileEntityIDs id, RecipeMap<?>... maps) {
        add(module, level, () -> new ItemStack(GregTechAPI.sBlockMachines, 1, id.ID), maps);
    }

    static void add(int module, int level, Supplier<ItemStack> machine, RecipeMap<?>... maps) {
        if (module < 0 || module >= FAMILIES.size() || level < 1 || level > 2) {
            throw new IllegalArgumentException("Invalid processing socket or level");
        }
        LineMachines rule = new LineMachines(module, level, machine);
        for (RecipeMap<?> map : maps) {
            if (BY_MAP.putIfAbsent(map.unlocalizedName, rule) != null)
                throw new IllegalArgumentException("Duplicate production line map " + map.unlocalizedName);
            FAMILIES.get(module)
                .add(map);
        }
    }
}
