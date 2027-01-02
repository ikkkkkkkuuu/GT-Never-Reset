package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofChain;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.onElementPass;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.ExoticEnergy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ORE_FACTORY;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ORE_FACTORY_ACTIVE;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofHatchAdder;

import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.LargeOreProcessorGui;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import gregtech.api.GregTechAPI;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTUtility;

@IMetaTileEntity.SkipGenerateDescription
public class LargeOreProcessor extends GTNRMultiBlockBase<LargeOreProcessor> implements ISurvivalConstructable {

    private static final int BASE_PARALLELS = 64;
    private static final int RECIPE_THREADS = 64;
    private static final String STRUCTURE_NAME = "large_ore_processor";
    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 1;
    private static final int VERTICAL_OFFSET = 2;
    private static final int DEPTH_OFFSET = 0;
    private static final int CASING_META = 0;
    private static final String PASSTHROUGH_KEY = "orePassthrough";

    private static int getCasingTextureID() {
        return GTUtility.getCasingTextureIndex(GregTechAPI.sBlockCasings2, CASING_META);
    }

    private static int scaleForTier(int base, int tier) {
        return (int) Math.min(Integer.MAX_VALUE, (long) base << Math.min(30, Math.max(0, tier - 1)));
    }

    private boolean passthroughEnabled = true;

    private int casingCount;
    private IStructureDefinition<LargeOreProcessor> structureDefinition;

    public LargeOreProcessor(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    public LargeOreProcessor(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new LargeOreProcessor(mName);
    }

    @Override
    public IStructureDefinition<LargeOreProcessor> getStructureDefinition() {
        if (structureDefinition != null) return structureDefinition;
        structureDefinition = StructureDefinition.<LargeOreProcessor>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load(STRUCTURE_NAME)))
            .addElement(
                'A',
                ofChain(
                    StructureTooltipHooks.describeAsHatch(
                        ofHatchAdder(LargeOreProcessor::addParameterModuleToMachineList, getCasingTextureID(), 1),
                        ParameterModuleHatch.NAME_KEY),
                    buildHatchAdder(LargeOreProcessor.class).casingIndex(getCasingTextureID())
                        .hint(1)
                        .atLeast(InputBus, OutputBus, Energy.or(ExoticEnergy))
                        .build(),
                    onElementPass(machine -> ++machine.casingCount, ofBlock(GregTechAPI.sBlockCasings2, CASING_META))))
            .build();
        return structureDefinition;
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
        checkCasingMin(errors, casingCount, 1);
        checkHatchMin(errors, InputBus, 1);
        checkHatchMin(errors, OutputBus, 1);
        checkHatchMin(errors, Energy.or(ExoticEnergy), 1);
    }

    @Override
    public RecipeMap<?> getRecipeMap() {
        return GTNRRecipeMaps.ORE_PROCESSING_RECIPES;
    }

    @Override
    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return new OreRecipeThreadProcessingLogic();
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        ITexture casing = Textures.BlockIcons.getCasingTextureForId(getCasingTextureID());
        if (side != facing) return new ITexture[] { casing };
        return new ITexture[] { casing, TextureFactory.builder()
            .addIcon(active ? OVERLAY_FRONT_ORE_FACTORY_ACTIVE : OVERLAY_FRONT_ORE_FACTORY)
            .extFacing()
            .build() };
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.large_ore_processor.name";
    }

    @Override
    public String getTooltipPath() {
        return "large-ore-processor";
    }

    @Override
    protected LargeOreProcessorGui getGui() {
        return new LargeOreProcessorGui(this);
    }

    public boolean isPassthroughEnabled() {
        return passthroughEnabled;
    }

    public void setPassthroughEnabled(boolean enabled) {
        if (passthroughEnabled == enabled) return;
        passthroughEnabled = enabled;
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (tile != null && tile.isServerSide()) {
            scheduleRecipeCheckImmediate();
            markDirty();
        }
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        tag.setBoolean(PASSTHROUGH_KEY, passthroughEnabled);
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        passthroughEnabled = !tag.hasKey(PASSTHROUGH_KEY) || tag.getBoolean(PASSTHROUGH_KEY);
    }

    @Override
    public int getMaxRecipeThreads() {
        return scaleForTier(RECIPE_THREADS, GTUtility.getTier(getMaxInputVoltage()));
    }

    @Override
    protected int getBaseParallelRecipes() {
        return scaleForTier(BASE_PARALLELS, GTUtility.getTier(getMaxInputVoltage()));
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        return 16;
    }

    @Override
    protected double getBaseEUtMultiplier() {
        return 0.7;
    }

    @Override
    protected boolean hasPerfectOverclock() {
        return true;
    }

    @Override
    protected boolean canUseControllerSlotForRecipe() {
        return false;
    }

    @Override
    public boolean getDefaultHasMaintenanceChecks() {
        return false;
    }

    @Override
    public boolean shouldCheckMaintenance() {
        return false;
    }

}
