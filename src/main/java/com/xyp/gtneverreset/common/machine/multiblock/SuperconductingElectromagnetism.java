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
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_EMS;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_EMS_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_EMS_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_EMS_GLOW;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofHatchAdder;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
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
import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;
import com.xyp.gtneverreset.common.block.blocks.BlockMaterialCasings;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeMultiblockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;
import com.xyp.gtnrlib.client.fx.world.FxInductionStack;
import com.xyp.gtnrlib.client.fx.world.FxInductionStack.Stage;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.casing.Casings;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Textures;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTUtility;

@IMetaTileEntity.SkipGenerateDescription
public final class SuperconductingElectromagnetism extends CrossRecipeMultiblockBase<SuperconductingElectromagnetism>
    implements ISurvivalConstructable, ICasingTextureProvider {

    public static final int CASING_TEXTURE_ID = (126 << 7) | 123;
    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 91, VERTICAL_OFFSET = 106, DEPTH_OFFSET = 6;
    private static final List<RecipeMap<?>> RECIPE_MAPS = List.of(
        RecipeMaps.electrolyzerNonCellRecipes,
        RecipeMaps.electroMagneticSeparatorRecipes,
        RecipeMaps.polarizerRecipes,
        RecipeMaps.arcFurnaceRecipes);
    private static final int BASE_THREADS = 128;
    private static final int THREADS_PER_TIER = 16;
    private static final int BASE_PARALLELS = 65_536;
    private static final double BASE_SPEED = 6.0;
    private static final double BASE_EUT = 0.40;
    private static final double EUT_PER_TIER = 0.90;

    private static IStructureDefinition<SuperconductingElectromagnetism> createStructure() {
        Block casing = GTNRItemList.LafiumCasing.getBlock();
        Block lamp = ModList.ExtraUtilities.isModLoaded()
            ? GameRegistry.findBlock(ModList.ExtraUtilities.ID, "greenscreen")
            : null;
        return StructureDefinition.<SuperconductingElectromagnetism>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load("superconducting_electromagnetism")))
            .addElement('A', lamp == null ? ofBlock(Blocks.stained_glass, 9) : ofBlock(lamp, 9))
            .addElement('B', Casings.ElectrolyzerCasing.asElement())
            .addElement('C', Casings.FilterMachineCasing.asElement())
            .addElement('D', Casings.ComputerHeatVent.asElement())
            .addElement('E', ofBlock(casing, BlockMaterialCasings.LAFIUM_META))
            .addElement('F', Casings.NaquadahAlloyCoilBlock.asElement())
            .addElement('G', Casings.PTFEPipeCasing.asElement())
            .addElement('H', Casings.ReinforcedGlass.asElement())
            .addElement('I', LightHunterStructure.element(ItemList.Casing_Gearbox_TungstenSteel.get(1)))
            .addElement('J', Casings.UEVMachineCasing.asElement())
            .addElement('L', LightHunterStructure.element(Variant.IMPROVED_SUPERCONDUCTOR.stack(1)))
            .addElement('M', Casings.AdvancedIridiumPlatedMachineCasing.asElement())
            .addElement('N', ofBlock(casing, BlockMaterialCasings.LAFIUM_META))
            .addElement('O', Casings.ShieldedAcceleratorCasing.asElement())
            .addElement(
                'X',
                ofChain(
                    StructureTooltipHooks.describeAsHatch(
                        ofHatchAdder(
                            SuperconductingElectromagnetism::addParameterModuleToMachineList,
                            CASING_TEXTURE_ID,
                            1),
                        ParameterModuleHatch.NAME_KEY),
                    buildHatchAdder(SuperconductingElectromagnetism.class)
                        .atLeast(InputBus, InputHatch, OutputBus, OutputHatch, Energy.or(ExoticEnergy), Maintenance)
                        .casingIndex(CASING_TEXTURE_ID)
                        .hint(1)
                        .buildAndChain(ofBlock(casing, BlockMaterialCasings.LAFIUM_META))))
            .build();
    }

    private byte windingLoad;

    public SuperconductingElectromagnetism(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private SuperconductingElectromagnetism(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new SuperconductingElectromagnetism(mName);
    }

    @Override
    public boolean needsClientTick() {
        return true;
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long tick) {
        super.onPostTick(tile, tick);
        if (tile.isClientSide()) {
            updateWindings(tile);
        } else if (tick % 5 == 0) {
            int running = tile.isActive() ? getRunningRecipeThreads() : 0;
            windingLoad = running == 0 ? 0 : (byte) Math.ceil(15D * running / getTotalRecipeThreads());
        }
    }

    @SideOnly(Side.CLIENT)
    private void updateWindings(IGregTechTileEntity tile) {
        FxInductionStack
            .update((TileEntity) tile, getExtendedFacing(), tile.isActive(), windingLoad / 15F, this::createWindings);
    }

    @SideOnly(Side.CLIENT)
    private FxInductionStack createWindings() {
        return new FxInductionStack(
            (TileEntity) getBaseMetaTileEntity(),
            getExtendedFacing(),
            getExtendedFacing()::getWorldOffset,
            MultiblockStructureLoader.load("superconducting_electromagnetism"),
            HORIZONTAL_OFFSET,
            VERTICAL_OFFSET,
            DEPTH_OFFSET,
            67,
            38,
            'L',
            -9,
            94,
            100,
            new Stage(-1, 16, 24, 10, -2.25),
            new Stage(18, 21, 29, 12, 1.95),
            new Stage(39, 24, 32, 13, -1.75),
            new Stage(60, 19, 27, 11, 2.1),
            new Stage(79, 14, 22, 9, -2.45));
    }

    @Override
    public IStructureDefinition<SuperconductingElectromagnetism> getStructureDefinition() {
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
            OVERLAY_FRONT_EMS,
            OVERLAY_FRONT_EMS_GLOW,
            OVERLAY_FRONT_EMS_ACTIVE,
            OVERLAY_FRONT_EMS_ACTIVE_GLOW);
    }

    @Override
    public ITexture getCasingTexture() {
        return Textures.BlockIcons.getCasingTextureForId(CASING_TEXTURE_ID);
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.superconducting_electromagnetism.name";
    }

    @Override
    public String getTooltipPath() {
        return "superconducting-electromagnetism";
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.superconducting_electromagnetism.recipe_type
        // # Cell-free Electrolysis / Electromagnetic Separation / Polarization / Arc Smelting
        // # zh_CN 无单元电解 / 电磁离析 / 两极磁化 / 电弧炉
        return StatCollector.translateToLocal("gtnr.machine.superconducting_electromagnetism.recipe_type");
    }

    @Override
    public List<TieredPart> getTooltipTieredParts() {
        return List.of(TieredPart.VOLTAGE);
    }

    @Override
    public TierRange getTooltipTierRange(TieredPart part) {
        return part == TieredPart.VOLTAGE ? new TierRange(VoltageIndex.UHV, VoltageIndex.MAX)
            : super.getTooltipTierRange(part);
    }

    @Override
    public byte getUpdateData() {
        return windingLoad;
    }

    @Override
    public void onValueUpdate(byte value) {
        windingLoad = (byte) (value & 15);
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
        return BASE_THREADS + THREADS_PER_TIER * voltageUpgrades();
    }

    @Override
    protected int getBaseParallelRecipes() {
        return BASE_PARALLELS << voltageUpgrades();
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        return BASE_SPEED + voltageUpgrades();
    }

    @Override
    protected double getBaseEUtMultiplier() {
        return BASE_EUT * Math.pow(EUT_PER_TIER, voltageUpgrades());
    }

    private int voltageUpgrades() {
        return Math.max(0, Math.min(VoltageIndex.MAX, GTUtility.getTier(getMaxInputVoltage())) - VoltageIndex.UHV);
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<SuperconductingElectromagnetism> DEFINITION = createStructure();
    }
}
