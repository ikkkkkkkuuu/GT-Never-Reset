package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlocksTiered;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.withDescription;
import static gregtech.api.util.GTStructureUtility.ofFrame;
import static gregtech.api.util.GTStructureUtility.ofHatchAdderOptional;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import com.google.common.collect.ImmutableMap;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource;
import com.xyp.gtneverreset.common.machine.tooltip.AutoMultiblockTooltipBuilder;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import gregtech.api.GregTechAPI;
import gregtech.api.casing.Casings;
import gregtech.api.enums.Materials;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrors;
import gregtech.api.util.HatchElementBuilder;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.common.misc.GTStructureChannels;
import gtnhintergalactic.tile.multi.elevator.ElevatorUtil;
import gtnhintergalactic.tile.multi.elevator.TileEntitySpaceElevator;

@IMetaTileEntity.SkipGenerateDescription
public final class RoadOfHeaven extends TileEntitySpaceElevator implements MultiblockTooltipSource {

    private static final int SLICE_DEPTH = 4;
    private static final int OFFSET_X = 120, OFFSET_Y = 183;
    private static final int MAX_SLOTS = 64;
    private static final int BASE_SLOTS = MAX_SLOTS / 2;
    private static final int MAX_MOTOR = 5;
    public static final String MODULE_KEY = "gt.blockmachines.module.name";

    private static int moduleLimit(int tier, boolean extended) {
        int slots = ElevatorUtil.getModuleSlotsUnlocked(tier) * MAX_SLOTS
            / ElevatorUtil.getModuleSlotsUnlocked(MAX_MOTOR);
        return extended ? slots : Math.min(slots, BASE_SLOTS);
    }

    private static String piece(int depth) {
        return "tower_" + depth;
    }

    private static IStructureDefinition<RoadOfHeaven> createStructure(String[][] shape) {
        var builder = StructureDefinition.<RoadOfHeaven>builder();
        var motor = ElevatorUtil.motorTierConverter();
        for (int z = 0; z < shape.length; z += SLICE_DEPTH) {
            builder.addShape(piece(z), Arrays.copyOfRange(shape, z, Math.min(z + SLICE_DEPTH, shape.length)));
        }
        return builder.addElement('A', Casings.AdvancedIridiumPlatedMachineCasing.asElement())
            .addElement('B', Casings.TungstenSteelReinforcedBlock.asElement())
            .addElement('C', ofBlock(GregTechAPI.sBlockCasingsSE, 1))
            .addElement('D', Casings.RadiantNaquadahAlloyCasing.asElement())
            .addElement('E', Casings.HastelloyNReactorCasing.asElement())
            .addElement('F', Casings.TensionResistantMachineCasing.asElement())
            .addElement('G', ofFrame(Materials.Neutronium))
            .addElement('H', Casings.NeutroniumCasing.asElement())
            .addElement('I', Casings.CableCasing.asElement())
            .addElement('J', Casings.IsaMillGearboxCasing.asElement())
            .addElement('K', ofBlock(GregTechAPI.sBlockCasingsSE, 2))
            .addElement('L', Casings.ContainmentFieldMachineCasing.asElement())
            .addElement('M', ofBlock(Blocks.glowstone, 0))
            .addElement('N', Casings.AdvancedFilterCasing.asElement())
            .addElement('O', Casings.TriniumPlatedCasing.asElement())
            .addElement('P', Casings.GrateMachineCasing.asElement())
            .addElement('Q', Casings.AssemblyLineCasing.asElement())
            .addElement('R', ofBlock(GregTechAPI.sBlockCasingsSE, 0))
            .addElement('S', Casings.StableTitaniumMachineCasing.asElement())
            .addElement('T', ofFrame(Materials.Naquadria))
            .addElement('U', Casings.ContainmentFieldGenerator.asElement())
            .addElement('V', ofFrame(Materials.BlackSteel))
            .addElement('W', Casings.ElectronPermeableNeutroniumCoatedGlass.asElement())
            .addElement('X', Casings.PBIPipeCasing.asElement())
            .addElement('Y', Casings.ThermallyInsulatedCasing.asElement())
            .addElement('Z', ofBlock(GregTechAPI.sBlockCasingsSE, 0))
            .addElement('[', Casings.RobustTungstenSteelMachineCasing.asElement())
            .addElement('*', ofBlock(GregTechAPI.sBlockCasingsDyson, 9))
            .addElement(']', Casings.InconelReinforcedCasing.asElement())
            .addElement('^', Casings.QuantumGlass.asElement())
            .addElement('_', Casings.MolecularCasing.asElement())
            .addElement('`', ofFrame(Materials.Tungsten))
            .addElement('a', Casings.AdvancedComputerCasing.asElement())
            .addElement('b', Casings.HighPowerCasing.asElement())
            .addElement('c', ofFrame(Materials.TungstenSteel))
            .addElement('d', Casings.ActiveNeutroniumCasing.asElement())
            .addElement('e', Casings.ComputerCasing.asElement())
            .addElement('f', Casings.HeatProofMachineCasing.asElement())
            .addElement('g', ofFrame(Materials.StainlessSteel))
            .addElement('h', Casings.FrostProofMachineCasing.asElement())
            .addElement('i', Casings.CompressionPipeCasing.asElement())
            .addElement('j', Casings.ElectrolyzerCasing.asElement())
            .addElement(
                'k',
                HatchElementBuilder.<RoadOfHeaven>builder()
                    .atLeast(ImmutableMap.of(ElevatorUtil.ProjectModuleElement.ProjectModule, 0))
                    .description(() -> MODULE_KEY)
                    .casingIndex(CASING_INDEX_BASE)
                    .hint(2)
                    .buildAndChain(GregTechAPI.sBlockCasingsSE, 0))
            .addElement('l', ofFrame(Materials.Titanium))
            .addElement('m', Casings.NeutroniumStabilizationCasing.asElement())
            .addElement('n', Casings.RadiationProofMachineCasing.asElement())
            .addElement('o', GTStructureChannels.SE_MOTOR.use(ofBlocksTiered((block, meta) -> {
                // StructureLib treats a non-null sentinel such as -1 as a valid uniform tier.
                Integer tier = motor.convert(block, meta);
                return tier != null && tier >= 1 && tier <= MAX_MOTOR ? tier : null;
            }, ElevatorUtil.getMotorTiers(), 0, RoadOfHeaven::setMotorTier, RoadOfHeaven::getMotorTier)))
            .addElement('p', ofFrame(Materials.Naquadah))
            .addElement('q', Casings.TungstensteelPipeCasing.asElement())
            .addElement('r', Casings.PressureContainmentCasing.asElement())
            .addElement('s', Casings.NeutroniumPipeCasing.asElement())
            .addElement('t', Casings.AdvancedMolecularCasing.asElement())
            .addElement('u', classicHatches(CASING_INDEX_BASE, 1, GregTechAPI.sBlockCasingsSE, 0))
            .addElement('w', ofBlock(GregTechAPI.sBlockCasingsSE, 0))
            .addElement(
                'x',
                withDescription(
                    List.of(ElevatorHatchElement.IgnoredHatch.getDescriptionLangKey()),
                    ofHatchAdderOptional(
                        RoadOfHeaven::ignoreAndAcceptHatch,
                        CASING_INDEX_BASE,
                        3,
                        GregTechAPI.sBlockCasingsSE,
                        0)))
            .addElement(
                'y',
                withDescription(
                    List.of("gt.blockcasings.ig.cable.name"),
                    ElevatorUtil.ofBlockAdder(RoadOfHeaven::addCable, GregTechAPI.sSpaceElevatorCable, 0)))
            .build();
    }

    private int buildDepth;

    public RoadOfHeaven(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private RoadOfHeaven(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new RoadOfHeaven(mName);
    }

    @Override
    public void onUnload() {
        for (var module : mProjectModuleHatches) module.disconnect();
        mProjectModuleHatches.clear();
        super.onUnload();
    }

    @Override
    public IStructureDefinition<RoadOfHeaven> getStructure_EM() {
        return StructureHolder.DEFINITION;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        for (int z = 0; z < StructureHolder.DEPTH; z += SLICE_DEPTH) {
            buildPiece(piece(z), stack, hintsOnly, OFFSET_X, OFFSET_Y, -z);
        }
    }

    @Override
    public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment environment) {
        if (mMachine) return -1;
        // StructureLib restarts a piece on each call. Resume at the current slice for small placement budgets.
        for (; buildDepth < StructureHolder.DEPTH; buildDepth += SLICE_DEPTH) {
            int placed = survivalBuildPiece(
                piece(buildDepth),
                stack,
                OFFSET_X,
                OFFSET_Y,
                -buildDepth,
                budget,
                environment,
                false);
            if (placed >= 0) return placed;
        }
        buildDepth = 0;
        return checkStructure(true, getBaseMetaTileEntity()) ? -1 : 0;
    }

    @Override
    public void checkMachine(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        var previousCable = elevatorCable;
        var previousModules = List.copyOf(mProjectModuleHatches);
        elevatorCable = null;
        motorTier = 0;
        mProjectModuleHatches.clear();
        for (int z = 0; z < StructureHolder.DEPTH; z += SLICE_DEPTH) {
            if (!checkPiece(piece(z), OFFSET_X, OFFSET_Y, -z, errors)) break;
        }
        if (errors.isEmpty()) {
            buildDepth = 0;
            // The native extension switch and configuration copy share this persisted flag.
            boolean extended = getCopiedData(null).getBoolean("isExtensionEnabled");
            if (getNumberOfModules() > moduleLimit(motorTier, extended)) {
                errors.add(StructureErrors.of("GT5U.gui.text.structure_error.spelv_module_exceed"));
            }
        }
        if (previousCable != null && previousCable != elevatorCable) previousCable.setShouldRender(false);
        if (elevatorCable != null) elevatorCable.setShouldRender(errors.isEmpty());
        if (!errors.isEmpty()) {
            motorTier = 0;
            mProjectModuleHatches.clear();
            elevatorCable = null;
        }
        for (var module : previousModules) {
            if (module.getNeededMotorTier() > motorTier || !mProjectModuleHatches.contains(module)) module.disconnect();
        }
    }

    @Override
    protected MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltip(this)
            .toolTipFinisher();
    }

    @Override
    public String getTooltipMachineType() {
        return StatCollector.translateToLocal("gt.blockmachines.multimachine.ig.elevator.name");
    }

    @Override
    public String getTooltipPath() {
        return "road-of-heaven";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of(
            "base",
            BASE_SLOTS,
            "mk1",
            moduleLimit(1, false),
            "mk2",
            moduleLimit(2, false),
            "mk3",
            moduleLimit(3, true),
            "mk4",
            moduleLimit(4, true),
            "mk5",
            moduleLimit(MAX_MOTOR, true));
    }

    @Override
    public void collectTooltipStructureRequirements(List<StructureError> errors) {
        StructureTooltipHooks.onCheckHatchKeys(this, 0, MAX_SLOTS, MODULE_KEY);
    }

    private static final class StructureHolder {

        private static final int DEPTH;
        private static final IStructureDefinition<RoadOfHeaven> DEFINITION;

        static {
            String[][] shape = transpose(MultiblockStructureLoader.load("road_of_heaven"));
            DEPTH = shape.length;
            DEFINITION = createStructure(shape);
        }
    }
}
