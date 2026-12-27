package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.ExoticEnergy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.OutputBus;

import java.util.List;
import java.util.Map;

import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;
import com.xyp.gtneverreset.common.machine.multiMachineBase.UhvFactoryBase;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;
import com.xyp.gtnrlib.client.fx.world.FxRotatingStructure;
import com.xyp.gtnrlib.client.fx.world.FxRotatingStructure.Roller;
import com.xyp.gtnrlib.client.fx.world.FxRotatingStructure.Rotor;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.casing.Casings;
import gregtech.api.enums.HeatingCoilLevel;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.structure.error.StructureError;
import gtPlusPlus.xmod.gregtech.common.blocks.textures.TexturesGtBlock;

@IMetaTileEntity.SkipGenerateDescription
public final class MegaWiremill extends UhvFactoryBase<MegaWiremill> {

    private static final String STRUCTURE_NAME = "mega_wiremill";
    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 35, VERTICAL_OFFSET = 49, DEPTH_OFFSET = 0;
    private static final Casings FRAME = Casings.HastelloyNReactorCasing;
    private static final HeatingCoilLevel MIN_COIL = HeatingCoilLevel.UV;
    private static final HeatingCoilLevel MAX_BONUS_COIL = HeatingCoilLevel.UXV;
    private static final int BASE_PARALLELS = 131_072;
    private static final List<RecipeMap<?>> RECIPE_MAPS = List.of(RecipeMaps.wiremillRecipes);

    private static IStructureDefinition<MegaWiremill> createStructure() {
        return StructureDefinition.<MegaWiremill>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load(STRUCTURE_NAME)))
            .addChannel(heatingCoilChannel(MIN_COIL))
            .addElement('A', heatingCoilsFrom(MIN_COIL))
            .addElement('B', Casings.HeatProofMachineCasing.asElement())
            .addElement('C', LightHunterStructure.element(Variant.HYPER_MECHANICAL.stack(1)))
            .addElement('D', CASING.asElement())
            .addElement('E', FRAME.asElement())
            .addElement('F', Casings.HollowCasing.asElement())
            .addElement('X', factoryPort(MegaWiremill.class, FRAME.getTextureId(), FRAME.asElement()))
            .build();
    }

    public MegaWiremill(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private MegaWiremill(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MegaWiremill(mName);
    }

    @Override
    public boolean needsClientTick() {
        return true;
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long tick) {
        super.onPostTick(tile, tick);
        if (tile.isClientSide()) updateRollers(tile);
    }

    @SideOnly(Side.CLIENT)
    private void updateRollers(IGregTechTileEntity tile) {
        FxRotatingStructure.update((TileEntity) tile, getExtendedFacing(), tile.isActive(), this::createRollers);
    }

    @SideOnly(Side.CLIENT)
    private List<Rotor> createRollers() {
        // The reels wind together. The smaller work rolls turn against one another at the wire feed speed.
        return FxRotatingStructure.depthRollers(
            (TileEntity) getBaseMetaTileEntity(),
            MultiblockStructureLoader.load(STRUCTURE_NAME),
            HORIZONTAL_OFFSET,
            VERTICAL_OFFSET,
            DEPTH_OFFSET,
            getExtendedFacing()::getWorldOffset,
            new Roller(87, 18, 20, 35, 109, 2.25F),
            new Roller(87, 18, 53, 68, 109, 2.25F),
            new Roller(37, 19, 30, 58, 11, 6.75F),
            new Roller(37, 27, 30, 58, 11, -6.75F));
    }

    @Override
    public IStructureDefinition<MegaWiremill> getStructureDefinition() {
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
        checkHatchMin(errors, OutputBus, 1);
        checkHatchMin(errors, Energy.or(ExoticEnergy), 1);
        checkHatchRange(errors, Maintenance, shouldCheckMaintenance() ? 1 : 0, 1);
    }

    @Override
    public List<RecipeMap<?>> getAvailableRecipeMaps() {
        return RECIPE_MAPS;
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        return Textures.BlockIcons.createTextureWithCasing(
            this,
            side,
            facing,
            active,
            TexturesGtBlock.oMCDIndustrialWireMill,
            TexturesGtBlock.oMCDIndustrialWireMillGlow,
            TexturesGtBlock.oMCDIndustrialWireMillActive,
            TexturesGtBlock.oMCDIndustrialWireMillActiveGlow);
    }

    @Override
    public ITexture getCasingTexture() {
        return FRAME.getCasingTexture();
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.mega_wiremill.name";
    }

    @Override
    public String getTooltipPath() {
        return "mega-wiremill";
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.mega_wiremill.recipe_type
        // # Wiremill
        // # zh_CN 线材轧制
        return StatCollector.translateToLocal("gtnr.machine.mega_wiremill.recipe_type");
    }

    @Override
    public List<TieredPart> getTooltipTieredParts() {
        return List.of(TieredPart.COIL);
    }

    @Override
    public TierRange getTooltipTierRange(TieredPart part) {
        return part == TieredPart.COIL ? new TierRange(MIN_COIL.getTier(), MAX_BONUS_COIL.getTier())
            : super.getTooltipTierRange(part);
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of("minCoil", MIN_COIL.getName(), "maxCoil", MAX_BONUS_COIL.getName());
    }

    @Override
    public boolean shouldDisplayCheckRecipeResult() {
        return super.shouldDisplayCheckRecipeResult()
            && (mMaxProgresstime <= 0 || !CheckRecipeResultRegistry.NO_RECIPE.equals(getCheckRecipeResult()));
    }

    @Override
    public boolean supportsMachineModeSwitch() {
        return false;
    }

    @Override
    public int getMaxRecipeThreads() {
        return 128;
    }

    @Override
    protected int getBaseParallelRecipes() {
        return BASE_PARALLELS << coilUpgrades();
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        return 8 + 0.5 * coilUpgrades();
    }

    @Override
    protected double getBaseEUtMultiplier() {
        return (30 - 2 * coilUpgrades()) / 100D;
    }

    private int coilUpgrades() {
        return Math.max(0, Math.min(MAX_BONUS_COIL.getTier(), mCoilLevel.getTier()) - MIN_COIL.getTier());
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<MegaWiremill> DEFINITION = createStructure();
    }
}
