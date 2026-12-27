package com.xyp.gtneverreset.common.machine.multiblock;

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
import com.xyp.gtnrlib.client.fx.world.FxRotatingStructure;
import com.xyp.gtnrlib.client.fx.world.FxRotatingStructure.Band;
import com.xyp.gtnrlib.client.fx.world.FxRotatingStructure.Rotor;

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
    private static final Casings CASING = Casings.MolecularCasing;
    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 82, VERTICAL_OFFSET = 23, DEPTH_OFFSET = 0;
    private static final List<RecipeMap<?>> RECIPE_MAPS = List.of(
        RecipeMaps.assemblylineVisualRecipes,
        GoodGeneratorRecipeMaps.preciseAssemblerRecipes,
        RecipeMaps.circuitAssemblerRecipes,
        RecipeMaps.assemblerRecipes);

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
            .addElement(
                'A',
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
            .addElement('B', Casings.AdvancedFusionCoil.asElement())
            .addElement('C', Casings.AdvancedMolecularCasing.asElement())
            .addElement('D', Casings.TriniumCoilBlock.asElement())
            .addElement('E', LightHunterStructure.element(Variant.HYPER_CORE.stack(1)))
            .addElement('F', ofFrame(Materials.StainlessSteel))
            .addElement('G', Casings.AssemblyLineCasing.asElement())
            .addElement('H', LightHunterStructure.element(Variant.EXTREME_DENSITY_CASING.stack(1)))
            .addElement('I', LightHunterStructure.element(Variant.FUSION_GLASS.stack(1)))
            .addElement('J', Casings.LaserContainmentCasing.asElement())
            .addElement('K', Casings.QuantumGlass.asElement())
            .addElement('L', Casings.RadiantNaquadahAlloyCasing.asElement())
            .addElement('M', Casings.AdvancedIridiumPlatedMachineCasing.asElement())
            .addElement('N', LightHunterStructure.element(Variant.SPACETIME_ASSEMBLY_LINE_UNIT.stack(1)))
            .addElement('O', CASING.asElement())
            .addElement('P', Casings.ContainmentFieldGenerator.asElement())
            .addElement('Q', Casings.NaquadahAlloyCoilBlock.asElement())
            .addElement('R', Casings.AdvancedFilterCasing.asElement())
            .addElement('S', Casings.ElectronPermeableNeutroniumCoatedGlass.asElement())
            .addElement('T', Casings.HollowCasing.asElement())
            .addElement('U', Casings.ActiveNeutroniumCasing.asElement())
            .addElement('V', ofFrame(Materials.Mithril))
            .addElement('W', LightHunterStructure.element(Materials.Ruby.getBlocks(1)))
            .addElement('X', Casings.ElectrolyzerCasing.asElement())
            .addElement('Y', ofFrame(Materials.Trinium))
            .addElement('Z', Casings.HighPowerCasing.asElement())
            .addElement('[', Casings.DimensionalBridge.asElement())
            .addElement(']', LightHunterStructure.element(Variant.NEUTRONIUM_PIPE_CASING.stack(1)))
            .addElement('^', Casings.MolecularCoil.asElement())
            .addElement('_', LightHunterStructure.element(Variant.RESTRAINT_DEVICE.stack(1)))
            .addElement('`', Casings.DimensionallyTranscendentCasing.asElement())
            .addElement('b', LightHunterStructure.element(Variant.RESTRAINT_DEVICE.stack(1)))
            // #tr gtnr.structure.integrated_assembler.electronic_unit_casing
            // # Electronic Unit Casing
            // # zh_CN 电子单元机械方块
            .addElement(
                'c',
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
    public boolean needsClientTick() {
        return true;
    }

    @Override
    public void onPostTick(IGregTechTileEntity tile, long tick) {
        super.onPostTick(tile, tick);
        if (tile.isClientSide()) updateRotors(tile);
    }

    @SideOnly(Side.CLIENT)
    private void updateRotors(IGregTechTileEntity tile) {
        FxRotatingStructure.update((TileEntity) tile, getExtendedFacing(), tile.isActive(), this::createRotors);
    }

    @SideOnly(Side.CLIENT)
    private List<Rotor> createRotors() {
        // Each pair uses the same axis through the central hub. Leave the shaft and bearings stationary.
        return FxRotatingStructure.mirroredRotors(
            (TileEntity) getBaseMetaTileEntity(),
            MultiblockStructureLoader.load("integrated_assembler"),
            HORIZONTAL_OFFSET,
            VERTICAL_OFFSET,
            24,
            getExtendedFacing()::getWorldOffset,
            new Band(23, 44, 7, -0.9F),
            new Band(50, 50, 22, 2.7F),
            new Band(56, 82, 0, 1.8F));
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

    public CheckRecipeResult checkAssemblyRequirements(RecipeMap<?> map, GTRecipe recipe) {
        if (map == RecipeMaps.circuitAssemblerRecipes || map == RecipeMaps.assemblerRecipes) {
            return checkAssemblyEnvironment(recipe);
        }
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
        // # Unordered Assembly Line / Precise Assembler / Circuit Assembler / Assembler
        // # zh_CN 无序装配线 / 精密组装机 / 电路组装机 / 组装机
        return StatCollector.translateToLocal("gtnr.machine.integrated_assembler.recipe_type");
    }

    @Override
    public String getMachineModeKey() {
        if (getRecipeMap() == RecipeMaps.circuitAssemblerRecipes) {
            // #tr gtnr.machine.integrated_assembler.circuit
            // # Circuit Assembler
            // # zh_CN 电路组装机
            return "gtnr.machine.integrated_assembler.circuit";
        }
        if (getRecipeMap() == RecipeMaps.assemblerRecipes) {
            // #tr gtnr.machine.integrated_assembler.assembler
            // # Assembler
            // # zh_CN 普通组装机
            return "gtnr.machine.integrated_assembler.assembler";
        }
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
