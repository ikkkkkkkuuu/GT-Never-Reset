package com.xyp.gtneverreset.common.machine.multiblock;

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
import java.util.Map;

import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.alignment.enumerable.Flip;
import com.gtnewhorizon.structurelib.alignment.enumerable.Rotation;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeMultiblockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;
import com.xyp.gtnrlib.client.fx.world.FxPressStructure;
import com.xyp.gtnrlib.client.fx.world.FxPressStructure.Region;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.casing.Casings;
import gregtech.api.enums.HeatingCoilLevel;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.structure.error.StructureError;
import gtPlusPlus.xmod.gregtech.common.blocks.textures.TexturesGtBlock;

@IMetaTileEntity.SkipGenerateDescription
public final class MegaPresser extends CrossRecipeMultiblockBase<MegaPresser>
    implements ISurvivalConstructable, ICasingTextureProvider {

    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 64, VERTICAL_OFFSET = 68, DEPTH_OFFSET = 17;
    private static final Casings CASING = Casings.MolecularCasing;
    private static final HeatingCoilLevel MIN_COIL = HeatingCoilLevel.ZPM;
    private static final int TIERS_PER_DOUBLING = 2;
    private static final int BASE_PARALLELS = 32_768;
    private static final List<RecipeMap<?>> RECIPE_MAPS = List
        .of(RecipeMaps.benderRecipes, RecipeMaps.hammerRecipes, RecipeMaps.formingPressRecipes);

    private static IStructureDefinition<MegaPresser> createStructure() {
        int texture = CASING.getTextureId();
        return StructureDefinition.<MegaPresser>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load("mega_presser")))
            .addElement('A', Casings.AssemblyLineCasing.asElement())
            .addElement('B', heatingCoilsFrom(MIN_COIL))
            .addElement('C', Casings.SuperconductingCoilBlock.asElement())
            .addElement('D', Casings.ReinforcedGlass.asElement())
            .addElement('E', Casings.AdvancedIridiumPlatedMachineCasing.asElement())
            .addElement('F', CASING.asElement())
            .addElement(
                'X',
                ofChain(
                    StructureTooltipHooks.describeAsHatch(
                        ofHatchAdder(MegaPresser::addParameterModuleToMachineList, texture, 1),
                        ParameterModuleHatch.NAME_KEY),
                    buildHatchAdder(MegaPresser.class)
                        .atLeast(InputBus, InputHatch, OutputBus, OutputHatch, Energy.or(ExoticEnergy), Maintenance)
                        .casingIndex(texture)
                        .hint(1)
                        .buildAndChain(CASING.asElement())))
            .build();
    }

    public MegaPresser(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private MegaPresser(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MegaPresser(mName);
    }

    @Override
    public boolean needsClientTick() {
        return true;
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long tick) {
        super.onPostTick(tile, tick);
        if (tile.isClientSide()) updatePresses(tile);
    }

    @SideOnly(Side.CLIENT)
    private void updatePresses(IGregTechTileEntity tile) {
        FxPressStructure.update((TileEntity) tile, getExtendedFacing(), tile.isActive(), this::createPresses);
    }

    @SideOnly(Side.CLIENT)
    private List<FxPressStructure> createPresses() {
        return FxPressStructure.twinPress(
            (TileEntity) getBaseMetaTileEntity(),
            MultiblockStructureLoader.load("mega_presser"),
            HORIZONTAL_OFFSET,
            VERTICAL_OFFSET,
            DEPTH_OFFSET,
            getExtendedFacing()::getWorldOffset,
            new Region(21, 23, 31, 59, 32, 50),
            new Region(34, 33, 35, 46, 41, 47),
            new Region(6, 20, 14, 14, 25, 22),
            new Region(7, 26, 16, 13, 28, 22));
    }

    @Override
    public IStructureDefinition<MegaPresser> getStructureDefinition() {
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
        checkHatchMin(errors, InputBus.or(InputHatch), 1);
        checkHatchMin(errors, OutputBus.or(OutputHatch), 1);
        checkHatchMin(errors, Energy.or(ExoticEnergy), 1);
        checkHatchRange(errors, Maintenance, shouldCheckMaintenance() ? 1 : 0, 1);
    }

    @Override
    public List<RecipeMap<?>> getAvailableRecipeMaps() {
        return RECIPE_MAPS;
    }

    @Override
    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return CrossRecipeProcessingLogic.withOneTickLimit(this);
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        return Textures.BlockIcons.createTextureWithCasing(
            this,
            side,
            facing,
            active,
            TexturesGtBlock.oMCDIndustrialPlatePress,
            TexturesGtBlock.oMCDIndustrialPlatePressGlow,
            TexturesGtBlock.oMCDIndustrialPlatePressActive,
            TexturesGtBlock.oMCDIndustrialPlatePressActiveGlow);
    }

    @Override
    public ITexture getCasingTexture() {
        return CASING.getCasingTexture();
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.mega_presser.name";
    }

    @Override
    public String getTooltipPath() {
        return "mega-presser";
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.mega_presser.recipe_type
        // # Bending / Forge Hammering / Forming Press
        // # zh_CN 卷板 / 锻锤 / 冲压成型
        return StatCollector.translateToLocal("gtnr.machine.mega_presser.recipe_type");
    }

    @Override
    public List<TieredPart> getTooltipTieredParts() {
        return List.of(TieredPart.COIL);
    }

    @Override
    public TierRange getTooltipTierRange(TieredPart part) {
        return part == TieredPart.COIL ? new TierRange(MIN_COIL.getTier(), HeatingCoilLevel.getMaxTier())
            : super.getTooltipTierRange(part);
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of("minCoil", MIN_COIL.getName(), "doubling", TIERS_PER_DOUBLING);
    }

    @Override
    public boolean shouldDisplayCheckRecipeResult() {
        // An idle thread can run out of inputs while another thread is still pressing.
        return super.shouldDisplayCheckRecipeResult()
            && (mMaxProgresstime <= 0 || !CheckRecipeResultRegistry.NO_RECIPE.equals(getCheckRecipeResult()));
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction != ForgeDirection.UNKNOWN && direction.offsetY == 0
            && rotation == Rotation.NORMAL
            && flip == Flip.NONE;
    }

    @Override
    public boolean supportsMachineModeSwitch() {
        return false;
    }

    @Override
    public boolean searchesAllRecipeMaps() {
        return true;
    }

    @Override
    public String getMachineModeKey() {
        return getLocalNameKey();
    }

    @Override
    protected boolean hasPerfectOverclock() {
        return true;
    }

    @Override
    public int getMaxRecipeThreads() {
        return 128;
    }

    @Override
    protected int getBaseParallelRecipes() {
        int upgrades = Math.max(0, mCoilLevel.getTier() - MIN_COIL.getTier());
        return BASE_PARALLELS << (upgrades / TIERS_PER_DOUBLING);
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        return 5.0;
    }

    @Override
    protected double getBaseEUtMultiplier() {
        return 0.40;
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<MegaPresser> DEFINITION = createStructure();
    }
}
