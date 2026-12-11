package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.PetrochemicalPlantRecipes.DIESEL_CIRCUIT;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.PetrochemicalPlantRecipes.NITRO_FUEL_CIRCUIT;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.Muffler;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_DISTILLATION_TOWER_ACTIVE;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants.NBT;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.alignment.enumerable.Flip;
import com.gtnewhorizon.structurelib.alignment.enumerable.Rotation;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.crafting.PetrochemicalFluidBuffer;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadOutputs.FluidOutputRouter;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PetrochemicalPlantRecipes;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PetrochemicalPlantRecipes.Step;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.casing.Casings;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.logic.ProcessingLogic;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SingleRecipeCheck;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.FluidEjectionHelper;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.api.util.OverclockCalculator;
import gregtech.api.util.ParallelHelper;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;

@IMetaTileEntity.SkipGenerateDescription
public final class PetrochemicalPlantController extends GTNRMultiBlockBase<PetrochemicalPlantController>
    implements ISurvivalConstructable, ICasingTextureProvider {

    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 7, VERTICAL_OFFSET = 12, DEPTH_OFFSET = 0;
    private static final int MUFFLER_COUNT = 3;
    private static final int RECIPE_THREADS = 5;
    private static final int BASE_PARALLELS = 512;
    private static final int CUPRONICKEL_CRACKING_DISCOUNT_PERCENT = 10;
    private static final int COAL_TAR_STATION = 0;
    private static final Casings CASING = Casings.CleanStainlessSteelMachineCasing;
    private static final String BUFFER_NBT_KEY = "petrochemicalIntermediates";

    private static IStructureDefinition<PetrochemicalPlantController> createStructure() {
        int texture = CASING.getTextureId();
        return StructureDefinition.<PetrochemicalPlantController>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load("petrochemical_plant")))
            .addElement(
                'A',
                buildHatchAdder(PetrochemicalPlantController.class)
                    .atLeast(InputHatch, OutputHatch, OutputBus, Energy, Maintenance)
                    .casingIndex(texture)
                    .hint(1)
                    .buildAndChain(
                        StructureTooltipHooks.describeAsHatch(
                            buildHatchAdder(PetrochemicalPlantController.class).hatchClass(ParameterModuleHatch.class)
                                .adder(PetrochemicalPlantController::addParameterModuleToMachineList)
                                .casingIndex(texture)
                                .hint(1)
                                .shouldReject(machine -> true),
                            ParameterModuleHatch.NAME_KEY),
                        CASING.asElement()))
            .addElement('B', CASING.asElement())
            .addElement('C', Casings.AirFilterVentCasing.asElement())
            .addElement('D', Casings.CupronickelCoilBlock.asElement())
            .addElement('F', Casings.HermeticCasing3.asElement())
            .addElement('G', Casings.SteelPipeCasing.asElement())
            .addElement(
                'H',
                buildHatchAdder(PetrochemicalPlantController.class)
                    .atLeastList(Collections.nCopies(MUFFLER_COUNT, Muffler))
                    .casingIndex(texture)
                    .hint(2)
                    .exclusive()
                    .build())
            .addElement('I', Casings.PTFEPipeCasing.asElement())
            .addElement('K', Casings.ChemicallyInertMachineCasing.asElement())
            .build();
    }

    private final PetrochemicalFluidBuffer intermediates = new PetrochemicalFluidBuffer(this::getMaxParallelRecipes);

    public PetrochemicalPlantController(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private PetrochemicalPlantController(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new PetrochemicalPlantController(mName);
    }

    @Override
    public IStructureDefinition<PetrochemicalPlantController> getStructureDefinition() {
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
        checkHatchMin(errors, InputHatch, 1);
        checkHatchMin(errors, OutputHatch, 1);
        checkHatchRange(errors, Energy, 1, 2);
        checkHatchRange(errors, Maintenance, shouldCheckMaintenance() ? 1 : 0, 1);
        checkHatchRange(errors, Muffler, MUFFLER_COUNT, MUFFLER_COUNT);
    }

    @Override
    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return new PetrochemicalProcessingLogic();
    }

    @Override
    protected void setupProcessingLogic(ProcessingLogic logic) {
        super.setupProcessingLogic(logic);
        setProcessingLogicPower(logic);
    }

    @Override
    protected boolean usesInstantThreadFill() {
        return true;
    }

    @Override
    protected boolean flushRecipeThreadOutputs(RecipeThreadTask task) {
        return task.getOutputs()
            .flush(this, outputRouter(task.getStation()));
    }

    @Override
    public ArrayList<FluidStack> getStoredFluidsForColor(Optional<Byte> color) {
        ArrayList<FluidStack> inputs = super.getStoredFluidsForColor(color);
        intermediates.prependInputs(inputs);
        return inputs;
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
        return "gtnr.machine.petrochemical_plant.name";
    }

    @Override
    public String getLocalName() {
        return StatCollector.translateToLocal(getLocalNameKey());
    }

    @Override
    public String getTooltipPath() {
        return "petrochemical-plant";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of("cracking_discount", CUPRONICKEL_CRACKING_DISCOUNT_PERCENT);
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        tag.setTag(BUFFER_NBT_KEY, intermediates.save());
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        // Older plants wrote batch mode as false and had no recipe-lock setting.
        if (!tag.hasKey("mLockedToSingleRecipe")) setBatchMode(getDefaultBatchMode());
        intermediates.load(tag.getTagList(BUFFER_NBT_KEY, 10));
    }

    @Override
    public void getWailaNBTData(EntityPlayerMP player, TileEntity tile, NBTTagCompound tag, World world, int x, int y,
        int z) {
        super.getWailaNBTData(player, tile, tag, world, x, y, z);
        tag.setTag(BUFFER_NBT_KEY, intermediates.save());
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getWailaBody(ItemStack stack, List<String> lines, IWailaDataAccessor accessor,
        IWailaConfigHandler config) {
        super.getWailaBody(stack, lines, accessor, config);
        NBTTagCompound tag = accessor.getNBTData();
        if (!tag.hasKey(BUFFER_NBT_KEY, NBT.TAG_LIST)) return;

        NBTTagList contents = tag.getTagList(BUFFER_NBT_KEY, NBT.TAG_COMPOUND);
        if (contents.tagCount() == 0) {
            // #tr gtnr.waila.petrochemical_plant.empty
            // # No buffered intermediates
            // # zh_CN 中间液缓冲为空
            lines.add(StatCollector.translateToLocal("gtnr.waila.petrochemical_plant.empty"));
            return;
        }

        // #tr gtnr.waila.petrochemical_plant.intermediates
        // # Buffered intermediates
        // # zh_CN 中间液储量
        lines.add(StatCollector.translateToLocal("gtnr.waila.petrochemical_plant.intermediates"));
        for (int i = 0; i < contents.tagCount(); i++) {
            FluidStack fluid = FluidStack.loadFluidStackFromNBT(contents.getCompoundTagAt(i));
            if (fluid == null || fluid.amount <= 0) continue;
            // #tr gtnr.waila.petrochemical_plant.fluid_amount
            // # %s %s L
            // # zh_CN %s %s L
            lines.add(
                StatCollector.translateToLocalFormatted(
                    "gtnr.waila.petrochemical_plant.fluid_amount",
                    fluid.getLocalizedName(),
                    formatNumber(fluid.amount)));
        }
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction != ForgeDirection.UNKNOWN && direction.offsetY == 0
            && rotation == Rotation.NORMAL
            && flip == Flip.NONE;
    }

    @Override
    public RecipeMap<?> getRecipeMap() {
        return GTNRRecipeMaps.PETROCHEMICAL_PLANT;
    }

    @Override
    public int getMaxRecipeThreads() {
        return RECIPE_THREADS;
    }

    @Override
    protected int getBaseParallelRecipes() {
        return BASE_PARALLELS;
    }

    private int getSelectedCircuit() {
        ItemStack stack = getControllerSlot();
        int circuit = GTUtility.isAnyIntegratedCircuit(stack) ? stack.getItemDamage() : 0;
        return circuit >= 1 && circuit <= NITRO_FUEL_CIRCUIT ? circuit : 0;
    }

    @Nullable
    private FluidOutputRouter outputRouter(int station) {
        if (station == COAL_TAR_STATION) return null;
        return intermediates.outputsForStation(station);
    }

    private final class PetrochemicalProcessingLogic extends RecipeThreadProcessingLogic {

        private int remainingOutputParallels;
        private int selectedStation;

        @Override
        @Nonnull
        protected Stream<GTRecipe> findRecipeMatches(@Nullable RecipeMap<?> map) {
            // Feed the downstream equipment first so a full upstream buffer can drain.
            return super.findRecipeMatches(map).sorted(Comparator.comparing(this::getStep));
        }

        @Override
        @Nonnull
        protected CheckRecipeResult validateRecipe(@Nonnull GTRecipe recipe) {
            int circuit = getSelectedCircuit();
            if (!PetrochemicalPlantRecipes.matchesCircuit(recipe, circuit)) return CheckRecipeResultRegistry.NO_RECIPE;

            CheckRecipeResult result = super.validateRecipe(recipe);
            if (!result.wasSuccessful()) return result;
            var inFlight = getRecipeThreadTasks();
            var controller = PetrochemicalPlantController.this;
            selectedStation = -1;
            if (getStep(recipe) == Step.COAL_TAR_CRACKING) {
                selectedStation = COAL_TAR_STATION;
            } else if (circuit == DIESEL_CIRCUIT) {
                selectedStation = intermediates
                    .selectFuelStation(recipe.mFluidOutputs, inFlight, controller::outputRouter);
            }
            FluidOutputRouter router = outputRouter(selectedStation);
            int nativeParallelLimit = GTUtility
                .safeInt((long) (maxParallel * createOverclockCalculator(recipe).calculateMultiplierUnderOneTick()), 0);
            remainingOutputParallels = GTUtility.safeInt((long) nativeParallelLimit * batchSize, 0);
            if (router != null) {
                remainingOutputParallels = Math.min(
                    remainingOutputParallels,
                    intermediates.limitParallels(recipe.mFluidOutputs, inFlight, router, controller::outputRouter));
            }
            if (remainingOutputParallels > 0 && protectsExcessFluid()) {
                var externalFluids = Arrays.stream(recipe.mFluidOutputs)
                    .filter(stack -> stack != null && (router == null || !router.routes(stack)))
                    .toList();
                if (!externalFluids.isEmpty()) {
                    remainingOutputParallels = new FluidEjectionHelper(getOutputHatches(), true, true)
                        .ejectFluids(externalFluids, remainingOutputParallels);
                }
            }
            return remainingOutputParallels > 0 ? result : CheckRecipeResultRegistry.FLUID_OUTPUT_FULL;
        }

        @Override
        protected int getThreadStation() {
            return selectedStation;
        }

        @Override
        @Nonnull
        protected ParallelHelper createParallelHelper(@Nonnull GTRecipe recipe) {
            // Calculate at the native rate. The controller checks the shared power budget before committing inputs.
            SingleRecipeCheck locked = isRecipeLocked ? getSingleRecipeCheck() : null;
            ParallelHelper helper = super.createParallelHelper(recipe)
                .setAvailableEUt(availableVoltage * availableAmperage)
                .setMachine(PetrochemicalPlantController.this, protectsExcessItem(), false)
                .setEUtModifier(effectiveEUtMultiplier(recipe))
                .setMaxParallelCalculator((candidate, max, fluids, items) -> {
                    int limit = Math.min(max, remainingOutputParallels);
                    int parallels = locked == null ? (int) candidate.maxParallelCalculatedByInputs(limit, fluids, items)
                        : locked.checkRecipeInputs(false, limit, items, fluids);
                    // Normal parallels and batch extras share the same output reservation.
                    remainingOutputParallels -= parallels;
                    return parallels;
                });
            if (locked != null) {
                // Keep native locked-recipe selection and consumption while applying the fluid output cap.
                helper.setRecipeLocked(null, false)
                    .setInputConsumer(
                        (candidate, parallels, fluids, items) -> locked
                            .checkRecipeInputs(true, parallels, items, fluids));
            }
            return helper;
        }

        @Override
        @Nonnull
        protected OverclockCalculator createOverclockCalculator(@Nonnull GTRecipe recipe) {
            OverclockCalculator calculator = super.createOverclockCalculator(recipe)
                .setEUtDiscount(effectiveEUtMultiplier(recipe));
            Step step = getStep(recipe);
            if (step == Step.DESULFURIZATION || step == Step.FUEL) {
                calculator.setDurationDecreasePerOC(Math.max(getOverclockTimeReduction(), 4));
            }
            return calculator;
        }

        private double effectiveEUtMultiplier(GTRecipe recipe) {
            return euModifier * nativeEUtMultiplier(recipe);
        }

        private double nativeEUtMultiplier(GTRecipe recipe) {
            Step step = getStep(recipe);
            return step == Step.CRACKING || step == Step.COAL_TAR_CRACKING
                ? 1.0 - CUPRONICKEL_CRACKING_DISCOUNT_PERCENT / 100.0
                : 1.0;
        }

        private Step getStep(GTRecipe recipe) {
            return recipe.getMetadataOrDefault(PetrochemicalPlantRecipes.STEP, Step.SEPARATION);
        }
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<PetrochemicalPlantController> DEFINITION = createStructure();
    }
}
