package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofChain;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.ExoticEnergy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_BIOLOGICAL_COORDINATION;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_BIOLOGICAL_COORDINATION_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_BIOLOGICAL_COORDINATION_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_BIOLOGICAL_COORDINATION_GLOW;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofHatchAdder;

import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.alignment.enumerable.Flip;
import com.gtnewhorizon.structurelib.alignment.enumerable.Rotation;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import bartworks.common.loaders.ItemRegistry;
import gregtech.api.casing.Casings;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.structure.error.StructureError;

@IMetaTileEntity.SkipGenerateDescription
public final class MicrobialDominator extends GTNRMultiBlockBase<MicrobialDominator>
    implements ISurvivalConstructable, ICasingTextureProvider {

    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 10, VERTICAL_OFFSET = 65, DEPTH_OFFSET = 0;
    private static final Casings CASING = Casings.ChemicallyInertMachineCasing;
    private static final int NEUTRONIUM_GLASS_META = 6;

    private static IStructureDefinition<MicrobialDominator> createStructure() {
        int texture = CASING.getTextureId();
        return StructureDefinition.<MicrobialDominator>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load("microbial_dominator")))
            .addElement('A', Casings.AdvancedIridiumPlatedMachineCasing.asElement())
            .addElement('G', ofBlock(ItemRegistry.bw_realglas, NEUTRONIUM_GLASS_META))
            .addElement('V', Casings.RadiationProofMachineCasing.asElement())
            .addElement('F', Casings.AdvancedFilterCasing.asElement())
            .addElement('P', Casings.PTFEPipeCasing.asElement())
            .addElement('T', Casings.TungstensteelTurbineCasing.asElement())
            .addElement(
                'X',
                ofChain(
                    StructureTooltipHooks.describeAsHatch(
                        ofHatchAdder(MicrobialDominator::addParameterModuleToMachineList, texture, 1),
                        ParameterModuleHatch.NAME_KEY),
                    buildHatchAdder(MicrobialDominator.class)
                        .atLeast(InputBus, InputHatch, OutputBus, OutputHatch, Energy.or(ExoticEnergy), Maintenance)
                        .casingIndex(texture)
                        .hint(1)
                        .buildAndChain(CASING.asElement())))
            .build();
    }

    public MicrobialDominator(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private MicrobialDominator(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MicrobialDominator(mName);
    }

    @Override
    public IStructureDefinition<MicrobialDominator> getStructureDefinition() {
        return StructureHolder.DEFINITION;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        buildPiece(STRUCTURE_PIECE, stack, hintsOnly, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET);
    }

    @Override
    public int survivalConstruct(ItemStack stack, int elementBudget, ISurvivalBuildEnvironment environment) {
        if (mMachine) return -1;
        return survivalBuildPiece(
            STRUCTURE_PIECE,
            stack,
            HORIZONTAL_OFFSET,
            VERTICAL_OFFSET,
            DEPTH_OFFSET,
            elementBudget,
            environment,
            false,
            true);
    }

    @Override
    protected void checkMachineStructure(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        checkPiece(STRUCTURE_PIECE, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET, errors);
    }

    @Override
    protected void checkMachineHatches(List<StructureError> errors) {
        checkHatchMin(errors, InputBus, 1);
        checkHatchMin(errors, InputHatch, 1);
        checkHatchMin(errors, OutputBus, 1);
        checkHatchMin(errors, OutputHatch, 1);
        checkHatchMin(errors, Energy.or(ExoticEnergy), 1);
        checkHatchRange(errors, Maintenance, shouldCheckMaintenance() ? 1 : 0, 1);
    }

    @Override
    public RecipeMap<?> getRecipeMap() {
        return GTNRRecipeMaps.microbialDominatorRecipes;
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        return Textures.BlockIcons.createTextureWithCasing(
            this,
            side,
            facing,
            active,
            OVERLAY_FRONT_BIOLOGICAL_COORDINATION,
            OVERLAY_FRONT_BIOLOGICAL_COORDINATION_GLOW,
            OVERLAY_FRONT_BIOLOGICAL_COORDINATION_ACTIVE,
            OVERLAY_FRONT_BIOLOGICAL_COORDINATION_ACTIVE_GLOW);
    }

    @Override
    public ITexture getCasingTexture() {
        return CASING.getCasingTexture();
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.microbial_dominator.name";
    }

    @Override
    public String getTooltipPath() {
        return "microbial-dominator";
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction != ForgeDirection.UNKNOWN && direction.offsetY == 0
            && rotation == Rotation.NORMAL
            && flip == Flip.NONE;
    }

    @Override
    public int getMaxRecipeThreads() {
        return 64;
    }

    @Override
    protected int getBaseParallelRecipes() {
        return 4_096;
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        return 16;
    }

    @Override
    protected double getBaseEUtMultiplier() {
        return 0.5;
    }

    @Override
    protected boolean hasPerfectOverclock() {
        return true;
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<MicrobialDominator> DEFINITION = createStructure();
    }
}
