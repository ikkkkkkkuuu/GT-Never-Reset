package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlocksTiered;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofChain;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.ExoticEnergy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ASSEMBLY_LINE_GLOW;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofFrame;
import static gregtech.api.util.GTStructureUtility.ofHatchAdder;
import static gregtech.api.util.GTUtility.validMTEList;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import javax.annotation.Nonnull;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.ForgeDirection;

import org.apache.commons.lang3.tuple.Pair;

import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.alignment.enumerable.Flip;
import com.gtnewhorizon.structurelib.alignment.enumerable.Rotation;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import gregtech.api.casing.Casings;
import gregtech.api.enums.Materials;
import gregtech.api.enums.NaniteTier;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.metatileentity.implementations.MTEHatchNanite;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.api.recipe.metadata.PCBFactoryTierKey;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrors;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeConstants;
import gregtech.common.misc.GTStructureChannels;

@IMetaTileEntity.SkipGenerateDescription
public final class GtlPcbFactoryController extends GTNRMultiBlockBase<GtlPcbFactoryController>
    implements ISurvivalConstructable, ICasingTextureProvider {

    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 69, VERTICAL_OFFSET = 22, DEPTH_OFFSET = 4;
    private static final Casings CASING = Casings.ChemicallyInertMachineCasing;
    private static final Casings STANDARD_CASING = Casings.HermeticCasing9;
    private static final Casings ADVANCED_CASING = Casings.RadiationProofPhotolithographicFrameworkCasing;
    private static final double BASE_SPEED = 5;
    private static final double BASE_POWER = 0.60;
    private static final int MAX_NANITES = 64;
    private static final double GOLD_DURATION_DISCOUNT = 0.005;
    private static final double TRANSCENDENT_DURATION_DISCOUNT = 0.01;
    private static final double TRANSCENDENT_EU_FACTOR = 0.25;

    private static IStructureDefinition<GtlPcbFactoryController> createStructure() {
        int texture = CASING.getTextureId();
        var ports = ofChain(
            StructureTooltipHooks.describeAsHatch(
                ofHatchAdder(GtlPcbFactoryController::addParameterModuleToMachineList, texture, 1),
                ParameterModuleHatch.NAME_KEY),
            StructureTooltipHooks.describeAsHatch(
                ofHatchAdder(GtlPcbFactoryController::addNaniteBus, texture, 1),
                "GT5U.MBTT.NaniteContainmentBus"),
            buildHatchAdder(GtlPcbFactoryController.class)
                .atLeast(InputBus, InputHatch, OutputBus, Energy.or(ExoticEnergy), Maintenance)
                .casingIndex(texture)
                .hint(1)
                .buildAndChain(CASING.asElement()));
        List<Pair<Block, Integer>> frames = List.of(
            Pair.of(STANDARD_CASING.getBlock(), STANDARD_CASING.getBlockMeta()),
            Pair.of(ADVANCED_CASING.getBlock(), ADVANCED_CASING.getBlockMeta()));
        return StructureDefinition.<GtlPcbFactoryController>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load("gtl_pcb_factory")))
            .addElement('#', ports)
            .addElement('A', CASING.asElement())
            .addElement('B', Casings.CleanStainlessSteelMachineCasing.asElement())
            .addElement('D', ofFrame(Materials.BlueSteel))
            .addElement('E', Casings.FrostProofMachineCasing.asElement())
            .addElement('F', Casings.ChemicalGradeGlass.asElement())
            .addElement('G', Casings.PTFEPipeCasing.asElement())
            .addElement('I', ofFrame(Materials.Ultimet))
            .addElement('J', ofFrame(Materials.DamascusSteel))
            .addElement('K', Casings.PressureContainmentCasing.asElement())
            .addElement('L', Casings.StainlessSteelTurbineCasing.asElement())
            .addElement('N', GTStructureChannels.TIER_CASING.use(ofBlocksTiered((block, meta) -> {
                int index = frames.indexOf(Pair.of(block, meta));
                return index < 0 ? null : index + 2;
            }, frames, -1, (machine, tier) -> machine.mCasingTier = tier, machine -> machine.mCasingTier)))
            .addElement('O', Casings.GrateMachineCasing.asElement())
            .build();
    }

    private final List<MTEHatchNanite> naniteBuses = new ArrayList<>();

    public GtlPcbFactoryController(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private GtlPcbFactoryController(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new GtlPcbFactoryController(mName);
    }

    @Override
    public IStructureDefinition<GtlPcbFactoryController> getStructureDefinition() {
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
        checkHatchMin(errors, InputHatch, 1);
        checkHatchMin(errors, OutputBus, 1);
        checkHatchMin(errors, Energy.or(ExoticEnergy), 1);
        checkHatchRange(errors, Maintenance, shouldCheckMaintenance() ? 1 : 0, 1);
        int lasers = 0;
        for (MTEHatch hatch : validMTEList(getExoticEnergyHatches())) {
            if (hatch.getConnectionType() == MTEHatch.ConnectionType.LASER && ++lasers > 1) {
                // #tr gtnr.structure.gtl_pcb_factory.laser
                // # Only one laser energy hatch can be installed.
                // # zh_CN 最多可安装一个激光能源仓。
                errors.add(StructureErrors.of("gtnr.structure.gtl_pcb_factory.laser"));
                break;
            }
        }
    }

    @Override
    public RecipeMap<?> getRecipeMap() {
        return RecipeMaps.pcbFactoryRecipes;
    }

    @Override
    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return new RecipeThreadProcessingLogic() {

            @Override
            @Nonnull
            protected CheckRecipeResult validateRecipe(@Nonnull GTRecipe recipe) {
                int tier = recipe.getMetadataOrDefault(PCBFactoryTierKey.INSTANCE, 1);
                if (tier > mCasingTier) return CheckRecipeResultRegistry.insufficientMachineTier(tier);
                Materials material = recipe.getMetadata(GTRecipeConstants.PCB_NANITE_MATERIAL);
                if (material == null) return CheckRecipeResultRegistry.SUCCESSFUL;
                for (MTEHatchNanite bus : validMTEList(naniteBuses)) {
                    if (bus.getItemCount() > 0 && bus.getStoredNaniteMaterial() == material) {
                        return CheckRecipeResultRegistry.SUCCESSFUL;
                    }
                }
                return SimpleCheckRecipeResult.ofFailure("nanites_missing");
            }
        };
    }

    @Override
    public void clearHatches() {
        super.clearHatches();
        clearCraftingIcons(naniteBuses);
        naniteBuses.clear();
    }

    private boolean addNaniteBus(IGregTechTileEntity tile, int texture) {
        if (tile == null || !(tile.getMetaTileEntity() instanceof MTEHatchNanite bus)) return false;
        bus.updateTexture(texture);
        bus.updateCraftingIcon(getMachineCraftingIcon(), getBaseMetaTileEntity());
        addIfSmartInput(bus);
        return naniteBuses.add(bus);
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
    public String getLocalNameKey() {
        return "gtnr.machine.gtl_pcb_factory.name";
    }

    @Override
    public String getTooltipPath() {
        return "gtl-pcb-factory";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of(
            "standardCasing",
            STANDARD_CASING.getLocalizedName(),
            "advancedCasing",
            ADVANCED_CASING.getLocalizedName(),
            "transcendent",
            Materials.TranscendentMetal.getLocalizedName(),
            "maxNanites",
            MAX_NANITES,
            "goldDiscount",
            GOLD_DURATION_DISCOUNT * 100,
            "transcendentDiscount",
            (int) (TRANSCENDENT_DURATION_DISCOUNT * 100),
            "transcendentPowerDiscount",
            (int) Math.round((1 - TRANSCENDENT_EU_FACTOR) * 100));
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction != ForgeDirection.UNKNOWN && direction.offsetY == 0
            && rotation == Rotation.NORMAL
            && flip == Flip.NONE;
    }

    @Override
    public int getMaxRecipeThreads() {
        return 128;
    }

    @Override
    protected int getBaseParallelRecipes() {
        return 6400;
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        ItemStack stack = getControllerSlot();
        if (stack == null || stack.stackSize < 1) return BASE_SPEED;
        NaniteTier tier = NaniteTier.fromStack(stack);
        double discount = tier == NaniteTier.Gold ? GOLD_DURATION_DISCOUNT
            : tier == NaniteTier.Transcendent ? TRANSCENDENT_DURATION_DISCOUNT : 0;
        return BASE_SPEED / (1 - Math.min(stack.stackSize, MAX_NANITES) * discount);
    }

    @Override
    protected double getBaseEUtMultiplier() {
        ItemStack stack = getControllerSlot();
        return stack != null && stack.stackSize > 0 && NaniteTier.fromStack(stack) == NaniteTier.Transcendent
            ? BASE_POWER * TRANSCENDENT_EU_FACTOR
            : BASE_POWER;
    }

    @Override
    protected boolean hasPerfectOverclock() {
        return true;
    }

    @Override
    protected boolean canUseControllerSlotForRecipe() {
        return false;
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<GtlPcbFactoryController> DEFINITION = createStructure();
    }
}
