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
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER_ACTIVE;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofHatchAdder;

import java.util.List;
import java.util.Map;

import javax.annotation.Nonnull;

import net.minecraft.item.ItemStack;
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

import gregtech.api.casing.Casings;
import gregtech.api.enums.HeatingCoilLevel;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.OverclockCalculator;

@IMetaTileEntity.SkipGenerateDescription
public final class MegaDistillery extends CrossRecipeMultiblockBase<MegaDistillery>
    implements ICasingTextureProvider, ISurvivalConstructable {

    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 43, VERTICAL_OFFSET = 124, DEPTH_OFFSET = 4;
    private static final Casings CASING = Casings.CleanStainlessSteelMachineCasing;
    private static final HeatingCoilLevel MIN_COIL = HeatingCoilLevel.ZPM;
    private static final HeatingCoilLevel MAX_BONUS_COIL = HeatingCoilLevel.UXV;
    private static final int TIERS_PER_DOUBLING = 2;
    private static final List<RecipeMap<?>> RECIPE_MAPS = List
        .of(RecipeMaps.distilleryRecipes, RecipeMaps.distillationTowerRecipes);

    private static IStructureDefinition<MegaDistillery> createStructure() {
        int texture = CASING.getTextureId();
        return StructureDefinition.<MegaDistillery>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load("mega_distillery")))
            .addChannel(heatingCoilChannel(MIN_COIL))
            .addElement(
                '#',
                ofChain(
                    StructureTooltipHooks.describeAsHatch(
                        ofHatchAdder(MegaDistillery::addParameterModuleToMachineList, texture, 1),
                        ParameterModuleHatch.NAME_KEY),
                    buildHatchAdder(MegaDistillery.class)
                        .atLeast(InputBus, InputHatch, OutputBus, OutputHatch, Energy.or(ExoticEnergy), Maintenance)
                        .casingIndex(texture)
                        .hint(1)
                        .buildAndChain(CASING.asElement())))
            .addElement('A', CASING.asElement())
            .addElement('B', heatingCoilsFrom(MIN_COIL))
            .addElement('C', Casings.AquaticCasing.asElement())
            .addElement('D', CASING.asElement())
            .build();
    }

    public MegaDistillery(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private MegaDistillery(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MegaDistillery(mName);
    }

    @Override
    public IStructureDefinition<MegaDistillery> getStructureDefinition() {
        return StructureHolder.DEFINITION;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        buildPiece(STRUCTURE_PIECE, stack, hintsOnly, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET);
    }

    @Override
    public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment environment) {
        if (mMachine) return -1;
        return survivalBuildPiece(
            STRUCTURE_PIECE,
            stack,
            HORIZONTAL_OFFSET,
            VERTICAL_OFFSET,
            DEPTH_OFFSET,
            budget,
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
        return new CrossRecipeProcessingLogic(this) {

            @Override
            @Nonnull
            protected OverclockCalculator createOverclockCalculator(@Nonnull GTRecipe recipe) {
                // Stop at one tick without trading extra voltage for more parallels.
                double duration = Math.max(1D, recipe.mDuration * speedBoost);
                int usefulOverclocks = 0;
                for (double ticks = duration; ticks >= 2; ticks /= overClockTimeReduction) usefulOverclocks++;
                return super.createOverclockCalculator(recipe).setMaxOverclocks(usefulOverclocks)
                    .setDurationUnderOneTickSupplier(() -> duration);
            }
        };
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        ITexture casing = getCasingTexture();
        if (side != facing) return new ITexture[] { casing };
        return new ITexture[] { casing, TextureFactory.builder()
            .addIcon(active ? OVERLAY_FRONT_DISTILLATION_TOWER_ACTIVE : OVERLAY_FRONT_DISTILLATION_TOWER)
            .extFacing()
            .build() };
    }

    @Override
    public ITexture getCasingTexture() {
        return CASING.getCasingTexture();
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.mega_distillery.name";
    }

    @Override
    public String getTooltipPath() {
        return "mega-distillery";
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.mega_distillery.recipe_type
        // # Distillery / Distillation Tower
        // # zh_CN 蒸馏室 / 蒸馏塔
        return StatCollector.translateToLocal("gtnr.machine.mega_distillery.recipe_type");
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
        return Map
            .of("minCoil", MIN_COIL.getName(), "doubling", TIERS_PER_DOUBLING, "maxCoil", MAX_BONUS_COIL.getName());
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction != ForgeDirection.UNKNOWN && direction.offsetY == 0
            && rotation == Rotation.NORMAL
            && flip == Flip.NONE;
    }

    @Override
    protected boolean hasPerfectOverclock() {
        return true;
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
    public int getMaxRecipeThreads() {
        return 64;
    }

    @Override
    protected int getBaseParallelRecipes() {
        return 8_192 << (coilUpgrades() / TIERS_PER_DOUBLING);
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        return 4 + 0.5 * coilUpgrades();
    }

    @Override
    protected double getBaseEUtMultiplier() {
        return (50 - 5 * coilUpgrades()) / 100D;
    }

    private int coilUpgrades() {
        return Math.max(0, Math.min(MAX_BONUS_COIL.getTier(), mCoilLevel.getTier()) - MIN_COIL.getTier());
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<MegaDistillery> DEFINITION = createStructure();
    }
}
