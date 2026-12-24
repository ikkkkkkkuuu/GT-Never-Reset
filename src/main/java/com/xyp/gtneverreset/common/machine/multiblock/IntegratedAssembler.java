package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlocksTiered;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.withDescription;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.ExoticEnergy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE_GLOW;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofFrame;
import static gregtech.api.util.GTUtility.validMTEList;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import org.apache.commons.lang3.tuple.Pair;

import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.CrossRecipeMultiblockGui;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.IntegratedAssemblerGui;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeMultiblockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import goodgenerator.api.recipe.GoodGeneratorRecipeMaps;
import goodgenerator.loader.Loaders;
import gregtech.api.casing.Casings;
import gregtech.api.enums.Materials;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchDataAccess;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gregtech.api.util.GTUtility;
import gregtech.common.misc.GTStructureChannels;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;

@IMetaTileEntity.SkipGenerateDescription
public final class IntegratedAssembler extends CrossRecipeMultiblockBase<IntegratedAssembler>
    implements ISurvivalConstructable, ICasingTextureProvider {

    private static final String PRECISION_TIER_TAG = "gtnrPrecisionTier";
    private static final Casings CASING = Casings.AdvancedIridiumPlatedMachineCasing;
    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 8, VERTICAL_OFFSET = 10, DEPTH_OFFSET = 0;
    private static final List<RecipeMap<?>> RECIPE_MAPS = List
        .of(RecipeMaps.assemblylineVisualRecipes, GoodGeneratorRecipeMaps.preciseAssemblerRecipes);

    private static IStructureDefinition<IntegratedAssembler> createStructure() {
        int texture = CASING.getTextureId();
        // Channel values start at one. The imprecise casing unlocks tier zero.
        List<Pair<Block, Integer>> units = List.of(
            Pair.of(Loaders.impreciseUnitCasing, 0),
            Pair.of(Loaders.preciseUnitCasing, 0),
            Pair.of(Loaders.preciseUnitCasing, 1),
            Pair.of(Loaders.preciseUnitCasing, 2),
            Pair.of(Loaders.preciseUnitCasing, 3));
        return StructureDefinition.<IntegratedAssembler>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load("integrated_assembler")))
            .addElement('A', Casings.RadiantNaquadahAlloyCasing.asElement())
            .addElement(
                'B',
                buildHatchAdder(IntegratedAssembler.class)
                    .atLeast(InputBus, InputHatch, OutputBus, OutputHatch, Energy.or(ExoticEnergy), Maintenance)
                    .casingIndex(texture)
                    .hint(1)
                    .buildAndChain(
                        StructureTooltipHooks.describeAsHatch(
                            buildHatchAdder(IntegratedAssembler.class).hatchClass(MTEHatchDataAccess.class)
                                .adder(IntegratedAssembler::addDataAccess)
                                .casingIndex(texture)
                                .hint(1)
                                .shouldReject(machine -> true),
                            "GT5U.MBTT.DataAccessHatch"),
                        StructureTooltipHooks.describeAsHatch(
                            buildHatchAdder(IntegratedAssembler.class).hatchClass(ParameterModuleHatch.class)
                                .adder(IntegratedAssembler::addParameterModuleToMachineList)
                                .casingIndex(texture)
                                .hint(1)
                                .shouldReject(machine -> true),
                            ParameterModuleHatch.NAME_KEY),
                        CASING.asElement()))
            .addElement('C', CASING.asElement())
            .addElement('D', Casings.HastelloyNReactorCasing.asElement())
            .addElement('E', ofFrame(Materials.TungstenSteel))
            .addElement('F', Casings.IsaMillGearboxCasing.asElement())
            .addElement('G', Casings.ThermallyInsulatedCasing.asElement())
            .addElement('H', LightHunterStructure.element(Variant.SPACETIME_ASSEMBLY_LINE_UNIT.stack(1)))
            .addElement('I', ofFrame(Materials.StainlessSteel))
            .addElement('J', Casings.FilterMachineCasing.asElement())
            .addElement('K', ofBlock(Blocks.glowstone, 0))
            .addElement('L', Casings.AssemblerMachineCasing.asElement())
            .addElement('M', Casings.ProcessorMachineCasing.asElement())
            .addElement('O', Casings.AssemblyLineCasing.asElement())
            .addElement('P', Casings.ChemicalGradeGlass.asElement())
            // #tr gtnr.structure.integrated_assembler.electronic_unit_casing
            // # Electronic Unit Casing
            // # zh_CN 电子单元机械方块
            .addElement(
                'Q',
                withDescription(
                    List.of("gtnr.structure.integrated_assembler.electronic_unit_casing"),
                    GTStructureChannels.PRASS_UNIT_CASING.use(ofBlocksTiered((block, meta) -> {
                        int tier = units.indexOf(Pair.of(block, meta));
                        return tier < 0 ? null : tier;
                    },
                        units,
                        -1,
                        (machine, tier) -> machine.mCasingTier = tier,
                        IntegratedAssembler::getPrecisionTier))))
            .addElement('R', ofBlock(Blocks.iron_bars, 0))
            .addElement('S', Casings.TungstensteelPipeCasing.asElement())
            .addElement('T', Casings.HermeticCasing9.asElement())
            .build();
    }

    private final List<MTEHatchDataAccess> dataHatches = new ArrayList<>();

    public IntegratedAssembler(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    public IntegratedAssembler(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new IntegratedAssembler(mName);
    }

    @Override
    public boolean onRunningTick(ItemStack stack) {
        for (var hatch : validMTEList(dataHatches)) hatch.setActive(true);
        return super.onRunningTick(stack);
    }

    @Override
    public IStructureDefinition<IntegratedAssembler> getStructureDefinition() {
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
        if (!checkPiece(STRUCTURE_PIECE, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET, errors)) {
            mCasingTier = -1;
        }
    }

    @Override
    protected void checkMachineHatches(List<StructureError> errors) {
        checkHatchMin(errors, InputBus, 1);
        checkHatchMin(errors, OutputBus, 1);
        checkHatchMin(errors, Energy.or(ExoticEnergy), 1);
        checkHatchRange(errors, Maintenance, 1, 1);
    }

    @Override
    public List<RecipeMap<?>> getAvailableRecipeMaps() {
        return RECIPE_MAPS;
    }

    @Override
    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return new IntegratedAssemblerProcessingLogic(this);
    }

    public CheckRecipeResult checkPrecisionTier(RecipeMap<?> map, GTRecipe recipe) {
        if (map == GoodGeneratorRecipeMaps.preciseAssemblerRecipes && recipe.mSpecialValue > getPrecisionTier()) {
            return CheckRecipeResultRegistry.insufficientMachineTier(recipe.mSpecialValue);
        }
        return CheckRecipeResultRegistry.SUCCESSFUL;
    }

    public Stream<RecipeAssemblyLine> researchedRecipes() {
        ItemStack stick = getControllerSlot();
        Stream<RecipeAssemblyLine> local = AssemblyLineUtils.isItemDataStick(stick)
            ? AssemblyLineUtils.findALRecipeFromDataStick(stick)
                .stream()
            : Stream.empty();
        return Stream.concat(
            local,
            dataHatches.stream()
                .filter(MTEHatchDataAccess::isValid)
                .flatMap(
                    hatch -> hatch.getAssemblyLineRecipes()
                        .stream()));
    }

    @Override
    protected boolean canUseControllerSlotForRecipe() {
        return false;
    }

    @Override
    public void clearHatches() {
        super.clearHatches();
        mCasingTier = -1;
        dataHatches.clear();
    }

    private boolean addDataAccess(IGregTechTileEntity tile, int texture) {
        if (tile == null || !(tile.getMetaTileEntity() instanceof MTEHatchDataAccess hatch)) return false;
        hatch.updateTexture(texture);
        hatch.updateCraftingIcon(getMachineCraftingIcon(), getBaseMetaTileEntity());
        addIfSmartInput(hatch);
        return dataHatches.add(hatch);
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        return Textures.BlockIcons.createTextureWithCasing(
            this,
            side,
            facing,
            active,
            OVERLAY_FRONT_ASSEMBLY_LINE,
            OVERLAY_FRONT_ASSEMBLY_LINE_GLOW,
            OVERLAY_FRONT_ASSEMBLY_LINE_ACTIVE,
            OVERLAY_FRONT_ASSEMBLY_LINE_ACTIVE_GLOW);
    }

    @Override
    public ITexture getCasingTexture() {
        return CASING.getCasingTexture();
    }

    @Override
    public String[] getInfoData() {
        List<String> lines = new ArrayList<>(List.of(super.getInfoData()));
        if (mMachine) lines.add(precisionTierText(getPrecisionTier()));
        return lines.toArray(new String[0]);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getWailaBody(ItemStack stack, List<String> lines, IWailaDataAccessor accessor,
        IWailaConfigHandler config) {
        super.getWailaBody(stack, lines, accessor, config);
        NBTTagCompound tag = accessor.getNBTData();
        if (tag.hasKey(PRECISION_TIER_TAG)) lines.add(precisionTierText(tag.getInteger(PRECISION_TIER_TAG)));
    }

    public static String precisionTierText(int tier) {
        // #tr gtnr.machine.integrated_assembler.precision_tier
        // # Precision tier: {\\AQUA}%s{\\RESET}
        // # zh_CN 精密组装等级：{\\AQUA}%s{\\RESET}
        return StatCollector.translateToLocalFormatted(
            "gtnr.machine.integrated_assembler.precision_tier",
            GTUtility.getRomanNumeral(tier));
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.integrated_assembler.name";
    }

    @Override
    public String getTooltipPath() {
        return "integrated-assembler";
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.integrated_assembler.recipe_type
        // # Unordered Assembly Line / Precise Assembler
        // # zh_CN 无序装配线 / 精密组装机
        return StatCollector.translateToLocal("gtnr.machine.integrated_assembler.recipe_type");
    }

    @Override
    public String getMachineModeKey() {
        // #tr gtnr.machine.integrated_assembler.unordered
        // # Unordered Assembly Line
        // # zh_CN 无序装配线
        return getRecipeMap() == RecipeMaps.assemblylineVisualRecipes ? "gtnr.machine.integrated_assembler.unordered"
            : super.getMachineModeKey();
    }

    @Override
    protected CrossRecipeMultiblockGui<?> getGui() {
        return new IntegratedAssemblerGui(this);
    }

    @Override
    public void getWailaNBTData(EntityPlayerMP player, TileEntity tile, NBTTagCompound tag, World world, int x, int y,
        int z) {
        super.getWailaNBTData(player, tile, tag, world, x, y, z);
        if (mMachine) tag.setInteger(PRECISION_TIER_TAG, getPrecisionTier());
    }

    public int getPrecisionTier() {
        return mCasingTier;
    }

    @Override
    public boolean getDefaultInputSeparationMode() {
        return false;
    }

    @Override
    public boolean supportsSingleRecipeLocking() {
        // A saved GT recipe lock would bypass the data stick lookup on subsequent starts.
        return false;
    }

    @Override
    protected boolean supportsRunningThreadOverclock() {
        return true;
    }

    @Override
    public int getMaxRecipeThreads() {
        return 32;
    }

    @Override
    protected int getBaseParallelRecipes() {
        return 4096;
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        return 0.60;
    }

    @Override
    protected double getBaseEUtMultiplier() {
        return 0.50;
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<IntegratedAssembler> DEFINITION = createStructure();
    }
}
