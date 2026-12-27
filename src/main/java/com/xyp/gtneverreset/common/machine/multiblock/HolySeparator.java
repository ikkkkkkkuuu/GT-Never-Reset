package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofChain;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.withDescription;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.ExoticEnergy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_CUTTING_CHAMBER;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_CUTTING_CHAMBER_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_CUTTING_CHAMBER_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_CUTTING_CHAMBER_GLOW;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofHatchAdder;

import java.util.List;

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
import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeMultiblockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import gregtech.api.casing.Casings;
import gregtech.api.enums.Textures;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.api.util.OverclockCalculator;

@IMetaTileEntity.SkipGenerateDescription
public final class HolySeparator extends CrossRecipeMultiblockBase<HolySeparator>
    implements ISurvivalConstructable, ICasingTextureProvider {

    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 56, VERTICAL_OFFSET = 82, DEPTH_OFFSET = 13;
    private static final Casings CASING = Casings.AdvancedIridiumPlatedMachineCasing;
    private static final List<RecipeMap<?>> RECIPE_MAPS = List.of(
        RecipeMaps.cutterRecipes,
        RecipeMaps.latheRecipes,
        RecipeMaps.maceratorRecipes,
        RecipeMaps.centrifugeNonCellRecipes);
    private static final int BASE_THREADS = 256;
    private static final int THREADS_PER_TIER = 32;
    private static final int BASE_PARALLELS = 131_072;
    private static final double BASE_SPEED = 8.0;
    private static final double SPEED_PER_TIER = 2.0;
    private static final double BASE_EUT = 0.25;
    private static final double EUT_PER_TIER = 0.9;

    private static IStructureDefinition<HolySeparator> createStructure() {
        int texture = CASING.getTextureId();
        return StructureDefinition.<HolySeparator>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load("holy_separator")))
            .addElement('A', LightHunterStructure.element(Variant.FUSION_GLASS.stack(1)))
            // #tr gtnr.structure.holy_separator.high_power
            // # High Power Casing (TecTech)
            // # zh_CN 超能机械方块（TecTech）
            .addElement(
                'B',
                withDescription(
                    List.of("gtnr.structure.holy_separator.high_power"),
                    Casings.HighPowerCasing.asElement()))
            // #tr gtnr.structure.holy_separator.hyper_mechanical
            // # Hyper Mechanical Casing (GTNR)
            // # zh_CN 超能机械方块（GTNR）
            .addElement(
                'C',
                withDescription(
                    List.of("gtnr.structure.holy_separator.hyper_mechanical"),
                    LightHunterStructure.element(Variant.HYPER_MECHANICAL.stack(1))))
            .addElement('D', CASING.asElement())
            .addElement('E', Casings.MolecularCasing.asElement())
            .addElement('F', Casings.ContainmentFieldGenerator.asElement())
            .addElement('G', Casings.HollowCasing.asElement())
            .addElement(
                'X',
                ofChain(
                    StructureTooltipHooks.describeAsHatch(
                        ofHatchAdder(HolySeparator::addParameterModuleToMachineList, texture, 1),
                        ParameterModuleHatch.NAME_KEY),
                    buildHatchAdder(HolySeparator.class)
                        .atLeast(InputBus, InputHatch, OutputBus, OutputHatch, Energy.or(ExoticEnergy), Maintenance)
                        .casingIndex(texture)
                        .hint(1)
                        .buildAndChain(CASING.asElement())))
            .build();
    }

    public HolySeparator(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private HolySeparator(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new HolySeparator(mName);
    }

    @Override
    public IStructureDefinition<HolySeparator> getStructureDefinition() {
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
        return new CrossRecipeProcessingLogic(this) {

            @Override
            @Nonnull
            protected OverclockCalculator createOverclockCalculator(@Nonnull GTRecipe recipe) {
                // GT truncates duration to whole ticks. Once it reaches one tick, further OCs only draw power.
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
        return Textures.BlockIcons.createTextureWithCasing(
            this,
            side,
            facing,
            active,
            OVERLAY_FRONT_CUTTING_CHAMBER,
            OVERLAY_FRONT_CUTTING_CHAMBER_GLOW,
            OVERLAY_FRONT_CUTTING_CHAMBER_ACTIVE,
            OVERLAY_FRONT_CUTTING_CHAMBER_ACTIVE_GLOW);
    }

    @Override
    public ITexture getCasingTexture() {
        return CASING.getCasingTexture();
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.holy_separator.name";
    }

    @Override
    public String getTooltipPath() {
        return "holy-separator";
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.holy_separator.recipe_type
        // # Cutting / Lathing / Maceration / Cell-free Centrifuging
        // # zh_CN 切割 / 车削 / 研磨 / 无单元离心
        return StatCollector.translateToLocal("gtnr.machine.holy_separator.recipe_type");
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
    public int getMaxRecipeThreads() {
        return BASE_THREADS + THREADS_PER_TIER * voltageUpgrades();
    }

    @Override
    protected int getBaseParallelRecipes() {
        return BASE_PARALLELS << voltageUpgrades();
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        return BASE_SPEED + SPEED_PER_TIER * voltageUpgrades();
    }

    @Override
    protected double getBaseEUtMultiplier() {
        return BASE_EUT * Math.pow(EUT_PER_TIER, voltageUpgrades());
    }

    private int voltageUpgrades() {
        return Math.max(0, Math.min(VoltageIndex.MAX, GTUtility.getTier(getMaxInputVoltage())) - VoltageIndex.UHV);
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<HolySeparator> DEFINITION = createStructure();
    }
}
