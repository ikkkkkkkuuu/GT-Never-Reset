package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofChain;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.onElementPass;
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

import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeMultiblockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.CrossRecipeElementReplicatorRecipes;
import com.xyp.gtneverreset.utils.enums.MachineModuleType;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import gregtech.api.casing.Casings;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTRecipe;

@IMetaTileEntity.SkipGenerateDescription
public final class CrossRecipeElementReplicatorController
    extends CrossRecipeMultiblockBase<CrossRecipeElementReplicatorController> implements ISurvivalConstructable {

    private static final Casings CASING = Casings.MolecularCasing;
    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 7, VERTICAL_OFFSET = 0, DEPTH_OFFSET = 12;
    private static final int MIN_CASINGS = 5;

    private static IStructureDefinition<CrossRecipeElementReplicatorController> createStructure() {
        int texture = CASING.getTextureId();
        var ports = ofChain(
            StructureTooltipHooks.describeAsHatch(
                ofHatchAdder(CrossRecipeElementReplicatorController::addParameterModuleToMachineList, texture, 1),
                ParameterModuleHatch.NAME_KEY),
            buildHatchAdder(CrossRecipeElementReplicatorController.class)
                .atLeast(InputBus, InputHatch, OutputBus, OutputHatch, Energy.or(ExoticEnergy), Maintenance)
                .casingIndex(texture)
                .hint(1)
                .buildAndChain(onElementPass(machine -> ++machine.casingCount, CASING.asElement())));
        return StructureDefinition.<CrossRecipeElementReplicatorController>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load("cross_recipe_element_replicator")))
            .addElement('A', CASING.asElement())
            .addElement('C', ports)
            .addElement('D', Casings.ContainmentFieldGenerator.asElement())
            .addElement('E', Casings.MolecularCoil.asElement())
            .addElement('F', Casings.HollowCasing.asElement())
            .build();
    }

    private int casingCount;

    public CrossRecipeElementReplicatorController(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private CrossRecipeElementReplicatorController(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new CrossRecipeElementReplicatorController(mName);
    }

    @Override
    public IStructureDefinition<CrossRecipeElementReplicatorController> getStructureDefinition() {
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
        casingCount = 0;
        checkPiece(STRUCTURE_PIECE, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET, errors);
    }

    @Override
    protected void checkMachineHatches(List<StructureError> errors) {
        checkCasingMin(errors, casingCount, MIN_CASINGS);
        checkHatchMin(errors, InputHatch, 1);
        checkHatchMin(errors, OutputBus.or(OutputHatch), 1);
        checkHatchRange(errors, Energy.or(ExoticEnergy), 1, 2);
        checkHatchRange(errors, Maintenance, 1, 1);
    }

    @Override
    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return new CrossRecipeProcessingLogic(this) {

            @Override
            @Nonnull
            protected CheckRecipeResult validateRecipe(@Nonnull GTRecipe recipe) {
                if (!CrossRecipeElementReplicatorRecipes.hasSample(recipe, inputItems, inputFluids)) {
                    return CheckRecipeResultRegistry.NO_RECIPE;
                }
                return super.validateRecipe(recipe);
            }
        };
    }

    @Override
    public List<RecipeMap<?>> getAvailableRecipeMaps() {
        return List.of(GTNRRecipeMaps.CROSS_RECIPE_ELEMENT_REPLICATOR_RECIPES);
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        ITexture casing = Textures.BlockIcons.getCasingTextureForId(CASING.getTextureId());
        if (side != facing) return new ITexture[] { casing };
        return new ITexture[] { casing, TextureFactory.builder()
            .addIcon(
                active ? Textures.BlockIcons.OVERLAY_FRONT_MASSFAB_ACTIVE : Textures.BlockIcons.OVERLAY_FRONT_MASSFAB)
            .extFacing()
            .build() };
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.cross_recipe_element_replicator.name";
    }

    @Override
    public String getTooltipPath() {
        return "cross-recipe-element-replicator";
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.cross_recipe_element_replicator.recipe_type
        // # Element replication
        // # zh_CN 元素复制
        return StatCollector.translateToLocal("gtnr.machine.cross_recipe_element_replicator.recipe_type");
    }

    @Override
    public boolean supportsMachineModeSwitch() {
        return false;
    }

    @Override
    public int getMaxRecipeThreads() {
        return 64;
    }

    @Override
    protected int getBaseParallelRecipes() {
        return 1024;
    }

    @Override
    public int getParameterModuleLimit(MachineModuleType type) {
        return type == MachineModuleType.Parallel ? 1 : 0;
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<CrossRecipeElementReplicatorController> DEFINITION = createStructure();
    }
}
