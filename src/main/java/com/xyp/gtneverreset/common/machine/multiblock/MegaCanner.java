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
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_MULTI_CANNER;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_MULTI_CANNER_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_MULTI_CANNER_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_MULTI_CANNER_GLOW;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofHatchAdder;

import java.util.List;
import java.util.stream.Stream;

import javax.annotation.Nonnull;

import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.IFluidContainerItem;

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

import appeng.api.networking.crafting.ICraftingPatternDetails;
import gregtech.api.casing.Casings;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.OverclockCalculator;

@IMetaTileEntity.SkipGenerateDescription
public final class MegaCanner extends CrossRecipeMultiblockBase<MegaCanner>
    implements ISurvivalConstructable, ICasingTextureProvider {

    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 52, VERTICAL_OFFSET = 34, DEPTH_OFFSET = 0;
    private static final Casings CASING = Casings.RobustTungstenSteelMachineCasing;
    private static final List<RecipeMap<?>> RECIPE_MAPS = List.of(RecipeMaps.cannerRecipes);

    private static IStructureDefinition<MegaCanner> createStructure() {
        int texture = CASING.getTextureId();
        return StructureDefinition.<MegaCanner>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load("mega_canner")))
            .addElement('A', Casings.ChemicalGradeGlass.asElement())
            .addElement('B', Casings.PressureContainmentCasing.asElement())
            .addElement('C', Casings.SuperconductingCoilBlock.asElement())
            .addElement('D', Casings.UVMachineCasing.asElement())
            .addElement('E', LightHunterStructure.element(Variant.ENHANCED_HYPER_CASING.stack(1)))
            .addElement('F', CASING.asElement())
            .addElement(
                'X',
                ofChain(
                    StructureTooltipHooks.describeAsHatch(
                        ofHatchAdder(MegaCanner::addParameterModuleToMachineList, texture, 1),
                        ParameterModuleHatch.NAME_KEY),
                    buildHatchAdder(MegaCanner.class)
                        .atLeast(InputBus, InputHatch, OutputBus, OutputHatch, Energy.or(ExoticEnergy), Maintenance)
                        .casingIndex(texture)
                        .hint(1)
                        .buildAndChain(CASING.asElement())))
            .build();
    }

    public MegaCanner(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private MegaCanner(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new MegaCanner(mName);
    }

    @Override
    public IStructureDefinition<MegaCanner> getStructureDefinition() {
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
    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return new CrossRecipeProcessingLogic(this) {

            @Override
            protected Stream<GTRecipe> queryRecipes(RecipeMap<?> map, ICraftingPatternDetails pattern) {
                // Some fluid containers create an empty tag on read. Keep the staged inputs intact for commit.
                ItemStack[] lookup = inputItems;
                for (int i = 0; i < inputItems.length; i++) {
                    ItemStack item = inputItems[i];
                    if (item == null || item.hasTagCompound() || !(item.getItem() instanceof IFluidContainerItem))
                        continue;
                    if (lookup == inputItems) lookup = inputItems.clone();
                    lookup[i] = item.copy();
                }
                return map.findRecipeQuery()
                    .items(lookup)
                    .fluids(inputFluids)
                    .specialSlot(specialSlotItem)
                    .findAll()
                    .map(recipe -> matchContainerTags(recipe, inputItems));
            }

            @Override
            @Nonnull
            protected OverclockCalculator createOverclockCalculator(@Nonnull GTRecipe recipe) {
                // Leave spare power for other threads once the duration rounds down to one tick.
                double duration = Math.max(1D, recipe.mDuration * speedBoost);
                int usefulOverclocks = 0;
                for (double ticks = duration; ticks >= 2; ticks /= overClockTimeReduction) usefulOverclocks++;
                return super.createOverclockCalculator(recipe).setMaxOverclocks(usefulOverclocks)
                    .setDurationUnderOneTickSupplier(() -> duration);
            }
        };
    }

    private static GTRecipe matchContainerTags(GTRecipe recipe, ItemStack[] inputs) {
        if (recipe.mCanBeBuffered || !recipe.isNBTSensitive || recipe.mInputs.length != 1) return recipe;
        ItemStack container = recipe.mInputs[0];
        boolean clearInput = false;
        if (hasEmptyContainerTag(container)) {
            for (ItemStack input : inputs) {
                if (input != null && !input.hasTagCompound() && input.isItemEqual(container)) {
                    clearInput = true;
                    break;
                }
            }
        }
        // AE stores an empty compound as no tag. Preserve all actual contents and custom container data.
        boolean clearOutput = recipe.mOutputs != null && recipe.mOutputs.length == 1
            && hasEmptyContainerTag(recipe.mOutputs[0]);
        if (!clearInput && !clearOutput) return recipe;
        GTRecipe copy = recipe.copy();
        if (clearInput) copy.mInputs[0].setTagCompound(null);
        if (clearOutput) copy.mOutputs[0].setTagCompound(null);
        return copy;
    }

    private static boolean hasEmptyContainerTag(ItemStack stack) {
        return stack != null && stack.getItem() instanceof IFluidContainerItem
            && stack.hasTagCompound()
            && stack.getTagCompound()
                .hasNoTags();
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        return Textures.BlockIcons.createTextureWithCasing(
            this,
            side,
            facing,
            active,
            OVERLAY_FRONT_MULTI_CANNER,
            OVERLAY_FRONT_MULTI_CANNER_GLOW,
            OVERLAY_FRONT_MULTI_CANNER_ACTIVE,
            OVERLAY_FRONT_MULTI_CANNER_ACTIVE_GLOW);
    }

    @Override
    public ITexture getCasingTexture() {
        return CASING.getCasingTexture();
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.mega_canner.name";
    }

    @Override
    public String getTooltipPath() {
        return "mega-canner";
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
    public boolean getDefaultBatchMode() {
        return false;
    }

    @Override
    protected boolean hasPerfectOverclock() {
        return true;
    }

    @Override
    public int getMaxRecipeThreads() {
        return 64;
    }

    @Override
    protected int getBaseParallelRecipes() {
        return 16_384;
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        return 4.0;
    }

    @Override
    protected double getBaseEUtMultiplier() {
        return 0.50;
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<MegaCanner> DEFINITION = createStructure();
    }
}
