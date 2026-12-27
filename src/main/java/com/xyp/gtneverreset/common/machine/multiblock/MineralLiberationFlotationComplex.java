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
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofHatchAdder;

import java.util.List;

import javax.annotation.Nonnull;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.alignment.enumerable.Flip;
import com.gtnewhorizon.structurelib.alignment.enumerable.Rotation;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;
import com.xyp.gtneverreset.common.block.blocks.BlockMaterialCasings;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.casing.Casings;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.OverclockCalculator;
import gtPlusPlus.xmod.gregtech.common.blocks.textures.TexturesGtBlock;

@IMetaTileEntity.SkipGenerateDescription
public final class MineralLiberationFlotationComplex extends GTNRMultiBlockBase<MineralLiberationFlotationComplex>
    implements ISurvivalConstructable, ICasingTextureProvider {

    public static final int CASING_TEXTURE_ID = (126 << 7) | 125;
    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 32, VERTICAL_OFFSET = 18, DEPTH_OFFSET = 7;

    private static IStructureDefinition<MineralLiberationFlotationComplex> createStructure() {
        Block casing = GTNRItemList.PikyoniumCasing.getBlock();
        Block lamp = ModList.ExtraUtilities.isModLoaded()
            ? GameRegistry.findBlock(ModList.ExtraUtilities.ID, "greenscreen")
            : null;
        return StructureDefinition.<MineralLiberationFlotationComplex>builder()
            .addShape(
                STRUCTURE_PIECE,
                transpose(MultiblockStructureLoader.load("mineral_liberation_flotation_complex")))
            .addElement(
                'X',
                ofChain(
                    StructureTooltipHooks.describeAsHatch(
                        ofHatchAdder(
                            MineralLiberationFlotationComplex::addParameterModuleToMachineList,
                            CASING_TEXTURE_ID,
                            1),
                        ParameterModuleHatch.NAME_KEY),
                    buildHatchAdder(MineralLiberationFlotationComplex.class)
                        .atLeast(InputBus, InputHatch, OutputBus, OutputHatch, Energy.or(ExoticEnergy), Maintenance)
                        .casingIndex(CASING_TEXTURE_ID)
                        .hint(1)
                        .buildAndChain(ofBlock(casing, BlockMaterialCasings.PIKYONIUM_META))))
            .addElement('A', lamp == null ? ofBlock(Blocks.stained_glass, 9) : ofBlock(lamp, 9))
            .addElement('B', Casings.ChemicallyInertMachineCasing.asElement())
            .addElement('D', Casings.ChemicalGradeGlass.asElement())
            .addElement('E', lamp == null ? ofBlock(Blocks.glowstone, 0) : ofBlock(lamp, 0))
            .addElement('F', Casings.FrostProofMachineCasing.asElement())
            .addElement('G', LightHunterStructure.element(Variant.HYPER_MECHANICAL.stack(1)))
            .addElement('I', Casings.AdvancedIridiumPlatedMachineCasing.asElement())
            .addElement('J', ofBlock(casing, BlockMaterialCasings.PIKYONIUM_META))
            .addElement('K', Casings.FlotationCellCasings.asElement())
            .build();
    }

    public MineralLiberationFlotationComplex(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private MineralLiberationFlotationComplex(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MineralLiberationFlotationComplex(mName);
    }

    @Override
    public IStructureDefinition<MineralLiberationFlotationComplex> getStructureDefinition() {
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
        checkHatchMin(errors, OutputHatch, 1);
        checkHatchMin(errors, Energy.or(ExoticEnergy), 1);
        checkHatchRange(errors, Energy, 0, 2);
        checkHatchRange(errors, ExoticEnergy, 0, 1);
        checkHatchRange(errors, Maintenance, shouldCheckMaintenance() ? 1 : 0, 1);
    }

    @Override
    public RecipeMap<?> getRecipeMap() {
        return GTNRRecipeMaps.mineralLiberationFlotationRecipes;
    }

    @Override
    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return new RecipeThreadProcessingLogic() {

            @Override
            @Nonnull
            protected OverclockCalculator createOverclockCalculator(@Nonnull GTRecipe recipe) {
                // Keep the configured per-thread limit when a perfect overclock reaches one tick.
                return super.createOverclockCalculator(recipe)
                    .setDurationUnderOneTickSupplier(() -> Math.max(1D, recipe.mDuration * speedBoost));
            }
        };
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        return Textures.BlockIcons.createTextureWithCasing(
            this,
            side,
            facing,
            active,
            TexturesGtBlock.oMCDFrothFlotationCell,
            TexturesGtBlock.oMCDFrothFlotationCellGlow,
            TexturesGtBlock.oMCDFrothFlotationCellActive,
            TexturesGtBlock.oMCDFrothFlotationCellActiveGlow);
    }

    @Override
    public ITexture getCasingTexture() {
        return Textures.BlockIcons.getCasingTextureForId(CASING_TEXTURE_ID);
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.mineral_liberation_flotation_complex.name";
    }

    @Override
    public String getTooltipPath() {
        return "mineral-liberation-flotation-complex";
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction != ForgeDirection.UNKNOWN && direction.offsetY == 0
            && rotation == Rotation.NORMAL
            && flip == Flip.NONE;
    }

    @Override
    public boolean getDefaultInputSeparationMode() {
        return false;
    }

    @Override
    public boolean getDefaultBatchMode() {
        return false;
    }

    @Override
    protected boolean usesInstantThreadFill() {
        return true;
    }

    @Override
    protected boolean hasPerfectOverclock() {
        return true;
    }

    @Override
    public int getMaxRecipeThreads() {
        return 32;
    }

    @Override
    protected int getBaseParallelRecipes() {
        return 2_048;
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        return 5.0;
    }

    @Override
    protected double getBaseEUtMultiplier() {
        return 0.50;
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<MineralLiberationFlotationComplex> DEFINITION = createStructure();
    }
}
