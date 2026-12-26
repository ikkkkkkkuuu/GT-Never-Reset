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
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_OIL_CRACKER;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_OIL_CRACKER_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_OIL_CRACKER_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_OIL_CRACKER_GLOW;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofHatchAdder;
import static gtnhlanth.api.recipe.LanthanidesRecipeMaps.digesterRecipes;
import static gtnhlanth.api.recipe.LanthanidesRecipeMaps.dissolutionTankRecipes;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import javax.annotation.Nonnull;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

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
import com.xyp.gtneverreset.common.me.MERecipeFluidStack;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.casing.Casings;
import gregtech.api.enums.HeatingCoilLevel;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.OverclockCalculator;
import gtPlusPlus.core.material.MaterialsAlloy;

@IMetaTileEntity.SkipGenerateDescription
public final class HydrothermalLeachingComplex extends CrossRecipeMultiblockBase<HydrothermalLeachingComplex>
    implements ISurvivalConstructable, ICasingTextureProvider {

    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 96, VERTICAL_OFFSET = 60, DEPTH_OFFSET = 9;
    private static final Casings CASING = Casings.AdvancedIridiumPlatedMachineCasing;
    private static final List<RecipeMap<?>> RECIPE_MAPS = List.of(digesterRecipes, dissolutionTankRecipes);

    private static IStructureDefinition<HydrothermalLeachingComplex> createStructure() {
        int texture = CASING.getTextureId();
        Block lamp = ModList.ExtraUtilities.isModLoaded()
            ? GameRegistry.findBlock(ModList.ExtraUtilities.ID, "greenscreen")
            : null;
        return StructureDefinition.<HydrothermalLeachingComplex>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load("hydrothermal_leaching_complex")))
            .addElement(
                'X',
                ofChain(
                    StructureTooltipHooks.describeAsHatch(
                        ofHatchAdder(HydrothermalLeachingComplex::addParameterModuleToMachineList, texture, 1),
                        ParameterModuleHatch.NAME_KEY),
                    buildHatchAdder(HydrothermalLeachingComplex.class)
                        .atLeast(InputBus, InputHatch, OutputBus, OutputHatch, Energy.or(ExoticEnergy), Maintenance)
                        .casingIndex(texture)
                        .hint(1)
                        .buildAndChain(CASING.asElement())))
            .addElement('A', LightHunterStructure.element(Variant.HYPER_MECHANICAL.stack(1)))
            .addElement('B', LightHunterStructure.element(MaterialsAlloy.LAFIUM.getBlock(1)))
            .addElement('D', Casings.MolecularCasing.asElement())
            .addElement('E', Casings.ChemicallyInertMachineCasing.asElement())
            .addElement('F', Casings.PTFEPipeCasing.asElement())
            .addElement('G', Casings.TungstensteelPipeCasing.asElement())
            .addElement('I', LightHunterStructure.element(ItemList.Casing_Gearbox_TungstenSteel.get(1)))
            .addElement('J', CASING.asElement())
            .addElement('K', Casings.ChemicalGradeGlass.asElement())
            .addElement('L', LightHunterStructure.element(ItemList.Casing_Coil_ElectrumFlux.get(1)))
            .addElement('N', Casings.AdvancedComputerCasing.asElement())
            .addElement('O', Casings.ComputerHeatVent.asElement())
            .addElement('P', lamp == null ? ofBlock(Blocks.glowstone, 0) : ofBlock(lamp, 0))
            .addElement('Q', lamp == null ? ofBlock(Blocks.stained_glass, 11) : ofBlock(lamp, 11))
            .addElement('R', lamp == null ? ofBlock(Blocks.stained_glass, 1) : ofBlock(lamp, 1))
            .addElement('S', Casings.VibrationSafeCasing.asElement())
            .build();
    }

    public HydrothermalLeachingComplex(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private HydrothermalLeachingComplex(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new HydrothermalLeachingComplex(mName);
    }

    @Override
    public IStructureDefinition<HydrothermalLeachingComplex> getStructureDefinition() {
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
        checkHatchRange(errors, Energy, 0, 2);
        checkHatchRange(errors, ExoticEnergy, 0, 1);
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
            protected CheckRecipeResult validateRecipe(@Nonnull GTRecipe recipe) {
                CheckRecipeResult result = super.validateRecipe(recipe);
                if (!result.wasSuccessful()) return result;
                RecipeMap<?> map = HydrothermalLeachingComplex.this.getRecipeMap();
                if (map == digesterRecipes && recipe.mSpecialValue > HeatingCoilLevel.UEV.getHeat()) {
                    return CheckRecipeResultRegistry.insufficientHeat(recipe.mSpecialValue);
                }
                if (map == dissolutionTankRecipes && !matchesRatio(recipe, inputFluids)) {
                    return SimpleCheckRecipeResult.ofFailure("dissolution_ratio");
                }
                return result;
            }

            @Override
            @Nonnull
            protected OverclockCalculator createOverclockCalculator(@Nonnull GTRecipe recipe) {
                // Keep the configured per-thread limit when a perfect overclock reaches one tick.
                return super.createOverclockCalculator(recipe)
                    .setDurationUnderOneTickSupplier(() -> Math.max(1D, recipe.mDuration * speedBoost));
            }
        };
    }

    // Check the staged inventory before consumption so a bad mix cannot interrupt unrelated threads.
    private static boolean matchesRatio(GTRecipe recipe, FluidStack[] inputs) {
        int ratio = recipe.mSpecialValue;
        if (ratio <= 0 || recipe.mFluidInputs == null || recipe.mFluidInputs.length < 2) return false;
        long major = 0, minor = 0;
        for (FluidStack fluid : inputs) {
            if (fluid == null) continue;
            long amount = MERecipeFluidStack.getAmount(fluid);
            if (fluid.isFluidEqual(recipe.mFluidInputs[0])) {
                if (amount > Long.MAX_VALUE - major) return false;
                major += amount;
            } else if (fluid.isFluidEqual(recipe.mFluidInputs[1])) {
                if (amount > Long.MAX_VALUE - minor) return false;
                minor += amount;
            }
        }
        return minor > 0 && major % ratio == 0 && major / ratio == minor;
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        return Textures.BlockIcons.createTextureWithCasing(
            this,
            side,
            facing,
            active,
            OVERLAY_FRONT_OIL_CRACKER,
            OVERLAY_FRONT_OIL_CRACKER_GLOW,
            OVERLAY_FRONT_OIL_CRACKER_ACTIVE,
            OVERLAY_FRONT_OIL_CRACKER_ACTIVE_GLOW);
    }

    @Override
    public ITexture getCasingTexture() {
        return CASING.getCasingTexture();
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.hydrothermal_leaching_complex.name";
    }

    @Override
    public String getTooltipPath() {
        return "hydrothermal-leaching-complex";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of(
            "coilName",
            HeatingCoilLevel.UEV.getName(),
            "coilHeat",
            String.format(Locale.ROOT, "%,d", HeatingCoilLevel.UEV.getHeat()));
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.hydrothermal_leaching_complex.recipe_type
        // # Digester / Dissolution Tank
        // # zh_CN 煮解池 / 溶解罐
        return StatCollector.translateToLocal("gtnr.machine.hydrothermal_leaching_complex.recipe_type");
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
    protected boolean supportsRunningThreadOverclock() {
        return true;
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
        return 6_400;
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        return 5.0;
    }

    @Override
    protected double getBaseEUtMultiplier() {
        return 0.60;
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<HydrothermalLeachingComplex> DEFINITION = createStructure();
    }
}
