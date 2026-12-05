package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofChain;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.ExoticEnergy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofHatchAdder;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.machine.hatch.FragmentDimensionHatch;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeMultiblockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadOutputs;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.tooltip.AutoMultiblockTooltipBuilder;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.common.me.MERecipeFluidStack;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectionBackend;
import com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectorRecipes;
import com.xyp.gtneverreset.utils.enums.MachineModuleType;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import bwcrossmod.galacticgreg.VoidMinerUtility;
import gregtech.api.casing.Casings;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IHatchElement;
import gregtech.api.interfaces.IIconContainer;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.render.TextureFactory;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.api.util.OverclockCalculator;
import gregtech.api.util.ParallelHelper;
import gregtech.common.tileentities.machines.IDualInputHatch;

@IMetaTileEntity.SkipGenerateDescription
public final class LargeFragmentWorldCollector extends CrossRecipeMultiblockBase<LargeFragmentWorldCollector>
    implements ISurvivalConstructable, ICasingTextureProvider {

    private static final String PIECE = "main";
    private static final int OFFSET_X = 1, OFFSET_Y = 3, OFFSET_Z = 0;
    private static final Casings CASING = Casings.StableTitaniumMachineCasing;
    private static final int RECIPE_THREADS = 64;
    private static final double SPEED_MULTIPLIER = 1.5;
    private static final int ENERGY_MULTIPLIER = 64;
    private static final int GAS_LITERS_PER_SECOND = 2;
    private static final int TICKS_PER_SECOND = 20;
    private static final IHatchElement<MTEMultiBlockBase> ENERGY_INPUT = Energy.or(ExoticEnergy);
    private static final String FRONT_PATH = "large_fragment_world_collector/overlay_front";
    private static final IIconContainer FRONT = Textures.BlockIcons.custom(GTNeverReset.MODID, FRONT_PATH);
    private static final IIconContainer FRONT_EMISSIVE = Textures.BlockIcons
        .custom(GTNeverReset.MODID, FRONT_PATH + "_emissive");
    private static final IIconContainer FRONT_ACTIVE = Textures.BlockIcons
        .custom(GTNeverReset.MODID, FRONT_PATH + "_active");
    private static final IIconContainer FRONT_ACTIVE_EMISSIVE = Textures.BlockIcons
        .custom(GTNeverReset.MODID, FRONT_PATH + "_active_emissive");
    private static final IIconContainer FRONT_PAUSED = Textures.BlockIcons
        .custom(GTNeverReset.MODID, FRONT_PATH + "_paused");
    private static final IIconContainer FRONT_PAUSED_EMISSIVE = Textures.BlockIcons
        .custom(GTNeverReset.MODID, FRONT_PATH + "_paused_emissive");

    private static IStructureDefinition<LargeFragmentWorldCollector> createStructure() {
        int texture = CASING.getTextureId();
        Map<IHatchElement<? super LargeFragmentWorldCollector>, Integer> casingHatches = new LinkedHashMap<>();
        casingHatches.put(ENERGY_INPUT, 1);
        casingHatches.put(InputBus, 0);
        casingHatches.put(InputHatch, 0);
        casingHatches.put(OutputHatch, 0);
        var ports = ofChain(
            StructureTooltipHooks.describeAsHatch(
                ofHatchAdder(LargeFragmentWorldCollector::addDimensionHatch, texture, 1),
                FragmentDimensionHatch.NAME_KEY),
            StructureTooltipHooks.describeAsHatch(
                ofHatchAdder(LargeFragmentWorldCollector::addParameterModuleToMachineList, texture, 1),
                ParameterModuleHatch.NAME_KEY),
            buildHatchAdder(LargeFragmentWorldCollector.class).atLeast(casingHatches)
                .casingIndex(texture)
                .hint(1)
                .buildAndChain(CASING.asElement()));
        return StructureDefinition.<LargeFragmentWorldCollector>builder()
            .addShape(PIECE, transpose(MultiblockStructureLoader.load("large_fragment_world_collector")))
            .addElement('X', ports)
            .addElement(
                'I',
                ofChain(
                    StructureTooltipHooks.describeAsHatch(
                        ofHatchAdder(LargeFragmentWorldCollector::addDimensionHatch, texture, 2),
                        FragmentDimensionHatch.NAME_KEY),
                    buildHatchAdder(LargeFragmentWorldCollector.class).anyOf(InputBus)
                        .exclusive()
                        .casingIndex(texture)
                        .hint(2)
                        .build()))
            .addElement(
                'O',
                buildHatchAdder(LargeFragmentWorldCollector.class).anyOf(OutputBus)
                    .exclusive()
                    .casingIndex(texture)
                    .hint(3)
                    .build())
            .build();
    }

    private final List<FragmentDimensionHatch> dimensionHatches = new ArrayList<>();
    private final Map<FragmentDimensionHatch, DimensionRecipeCycle> dimensionRecipeCycles = new IdentityHashMap<>();
    private int nextDimensionHatch;

    public LargeFragmentWorldCollector(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private LargeFragmentWorldCollector(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new LargeFragmentWorldCollector(mName);
    }

    @Override
    public IStructureDefinition<LargeFragmentWorldCollector> getStructureDefinition() {
        return StructureHolder.DEFINITION;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        buildPiece(PIECE, stack, hintsOnly, OFFSET_X, OFFSET_Y, OFFSET_Z);
    }

    @Override
    public int survivalConstruct(ItemStack stack, int elementBudget, ISurvivalBuildEnvironment environment) {
        if (mMachine) return -1;
        return survivalBuildPiece(PIECE, stack, OFFSET_X, OFFSET_Y, OFFSET_Z, elementBudget, environment, false, true);
    }

    @Override
    protected void checkMachineStructure(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        checkPiece(PIECE, OFFSET_X, OFFSET_Y, OFFSET_Z, errors);
    }

    @Override
    protected void checkMachineHatches(List<StructureError> errors) {
        checkHatchRange(errors, ENERGY_INPUT, 1, 1);
    }

    @Override
    public void clearHatches() {
        super.clearHatches();
        dimensionHatches.clear();
    }

    @Override
    protected void onStructureCheckFinished(IGregTechTileEntity tile) {
        super.onStructureCheckFinished(tile);
        dimensionRecipeCycles.keySet()
            .retainAll(dimensionHatches);
    }

    private boolean addDimensionHatch(IGregTechTileEntity tile, int texture) {
        if (!(tile.getMetaTileEntity() instanceof FragmentDimensionHatch hatch)) return false;
        hatch.updateTexture(texture);
        if (!dimensionHatches.contains(hatch)) {
            addIfSmartInput(hatch);
            dimensionHatches.add(hatch);
        }
        return true;
    }

    @Override
    public List<RecipeMap<?>> getAvailableRecipeMaps() {
        return List.of(GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES);
    }

    @Override
    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return new CollectionProcessingLogic();
    }

    @Override
    protected CheckRecipeResult doCheckRecipe() {
        if (!dimensionHatches.isEmpty()) return checkDimensionRecipes((CollectionProcessingLogic) processingLogic);
        CheckRecipeResult result = super.doCheckRecipe();
        // Reusable selectors leave buses stocked after a start. Rotate them to give each bus a turn.
        if (result.wasSuccessful() && mInputBusses.size() > 1) Collections.rotate(mInputBusses, -1);
        return result;
    }

    @Override
    protected List<IDualInputHatch> getRecipePatternInputs() {
        return dimensionHatches.isEmpty() ? super.getRecipePatternInputs() : List.of();
    }

    private CheckRecipeResult checkDimensionRecipes(CollectionProcessingLogic logic) {
        FragmentWorldCollectionBackend backend = GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES.getBackend();
        List<ItemStack> available = null;
        Set<Integer> programmedCircuits = new HashSet<>();
        ItemStack drill = null;
        CheckRecipeResult result = CheckRecipeResultRegistry.NO_RECIPE;
        int hatchCount = dimensionHatches.size();
        nextDimensionHatch %= hatchCount;
        for (int attempt = 0; attempt < hatchCount; attempt++) {
            FragmentDimensionHatch hatch = dimensionHatches.get(nextDimensionHatch);
            nextDimensionHatch = (nextDimensionHatch + 1) % hatchCount;
            if (!hatch.isValid()) continue;
            ItemStack marker = hatch.getDimensionMarker();
            List<GTRecipe> recipes = backend.getDimensionRecipes(marker);
            if (recipes.isEmpty()) {
                dimensionRecipeCycles.remove(hatch);
                continue;
            }
            if (available == null) {
                available = mInputBusses.isEmpty() ? List.of() : getStoredInputs();
                drill = selectDrill(backend, available);
                for (ItemStack input : available) {
                    if (GTUtility.isAnyIntegratedCircuit(input)) {
                        programmedCircuits.add(input.getItemDamage());
                    }
                }
            }
            DimensionRecipeCycle cycle = dimensionRecipeCycles
                .computeIfAbsent(hatch, ignored -> new DimensionRecipeCycle());
            CheckRecipeResult attemptResult = checkDimensionRecipes(
                logic,
                marker,
                recipes,
                cycle,
                available,
                drill,
                programmedCircuits);
            if (attemptResult.wasSuccessful()) return attemptResult;
            if (attemptResult != CheckRecipeResultRegistry.NO_RECIPE) result = attemptResult;
        }
        return result;
    }

    @Nullable
    private static ItemStack selectDrill(FragmentWorldCollectionBackend backend, List<ItemStack> available) {
        ItemStack drill = null;
        int wear = Integer.MAX_VALUE;
        for (ItemStack input : available) {
            if (input.stackSize <= 0) continue;
            int candidateWear = backend.getDrillWear(input);
            if (candidateWear > 0 && candidateWear < wear) {
                drill = input;
                wear = candidateWear;
            }
        }
        return drill;
    }

    private CheckRecipeResult checkDimensionRecipes(CollectionProcessingLogic logic, ItemStack marker,
        List<GTRecipe> recipes, DimensionRecipeCycle cycle, List<ItemStack> available, @Nullable ItemStack drill,
        Set<Integer> programmedCircuits) {
        if (recipes != cycle.recipes) {
            cycle.recipes = recipes;
            cycle.nextRecipe = 0;
        }
        CheckRecipeResult result = CheckRecipeResultRegistry.NO_RECIPE;
        for (int attempt = 0; attempt < recipes.size(); attempt++) {
            GTRecipe recipe = recipes.get(cycle.nextRecipe);
            cycle.nextRecipe = (cycle.nextRecipe + 1) % recipes.size();
            boolean fluidCollection = FragmentWorldCollectionBackend.isFluidCollection(recipe);
            if (!programmedCircuits.isEmpty() && !matchesProgrammedCircuit(recipe, programmedCircuits)) continue;
            if (fluidCollection) {
                if (!GTUtility.areStacksEqual(drill, recipe.mInputs[FragmentWorldCollectorRecipes.DRILL_INPUT_INDEX]))
                    continue;
            } else if (drill != null && programmedCircuits.isEmpty()) continue;

            List<ItemStack> inputs = FragmentWorldCollectionBackend.getDimensionRecipeInputs(recipe, marker, available);
            FluidStack[] fluids = recipe.mFluidInputs.length == 0 ? null : getStoredFluids().toArray(new FluidStack[0]);
            CheckRecipeResult attemptResult = logic.processDimensionRecipe(recipe, inputs, fluids);
            if (attemptResult.wasSuccessful()) return attemptResult;
            if (attemptResult != CheckRecipeResultRegistry.NO_RECIPE) result = attemptResult;
        }
        return result;
    }

    private static boolean matchesProgrammedCircuit(GTRecipe recipe, Set<Integer> programmedCircuits) {
        for (ItemStack input : recipe.mInputs) {
            if (input != null && GTUtility.isAnyIntegratedCircuit(input)
                && programmedCircuits.contains(input.getItemDamage())) {
                return true;
            }
        }
        return false;
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        if (side != facing) return new ITexture[] { getCasingTexture() };
        IIconContainer overlay = active ? FRONT_ACTIVE : FRONT;
        IIconContainer emissive = active ? FRONT_ACTIVE_EMISSIVE : FRONT_EMISSIVE;
        if (tile != null && !tile.isAllowedToWork()) {
            overlay = FRONT_PAUSED;
            emissive = FRONT_PAUSED_EMISSIVE;
        }
        return new ITexture[] { getCasingTexture(), TextureFactory.builder()
            .addIcon(overlay)
            .extFacing()
            .build(),
            TextureFactory.builder()
                .addIcon(emissive)
                .extFacing()
                .glow()
                .build() };
    }

    @Override
    public ITexture getCasingTexture() {
        return CASING.getCasingTexture();
    }

    @Override
    protected MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltip(this)
            .toolTipFinisher();
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.large_fragment_world_collector.name";
    }

    @Override
    public String getLocalName() {
        return StatCollector.translateToLocal(getLocalNameKey());
    }

    @Override
    public String getTooltipPath() {
        return "large-fragment-world-collector";
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        int[] multipliers = VoidMinerUtility.NOBLE_GASSES_MULTIPLIER;
        return Map.of(
            "gasLitersPerSecond",
            GAS_LITERS_PER_SECOND,
            "neonMultiplier",
            multipliers[0],
            "kryptonMultiplier",
            multipliers[1],
            "xenonMultiplier",
            multipliers[2],
            "oganessonMultiplier",
            multipliers[3],
            "firstFluidCircuit",
            FragmentWorldCollectorRecipes.FIRST_FLUID_CIRCUIT,
            "lastOreCircuit",
            FragmentWorldCollectorRecipes.FIRST_FLUID_CIRCUIT - 1);
    }

    @Override
    public int getMaxRecipeThreads() {
        return RECIPE_THREADS;
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        return SPEED_MULTIPLIER;
    }

    @Override
    protected double getBaseEUtMultiplier() {
        return ENERGY_MULTIPLIER;
    }

    @Override
    public int getParameterModuleLimit(MachineModuleType type) {
        return type == MachineModuleType.Overclock ? 0 : super.getParameterModuleLimit(type);
    }

    @Override
    public boolean getDefaultHasMaintenanceChecks() {
        return false;
    }

    @Override
    public boolean supportsMachineModeSwitch() {
        return false;
    }

    @Override
    protected boolean canUseControllerSlotForRecipe() {
        return false;
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<LargeFragmentWorldCollector> DEFINITION = createStructure();
    }

    private static final class DimensionRecipeCycle {

        private List<GTRecipe> recipes = List.of();
        private int nextRecipe;
    }

    private final class CollectionProcessingLogic extends CrossRecipeProcessingLogic {

        private GTRecipe dimensionRecipe;
        private int outputMultiplier = 1;
        private ItemStack dimensionMarker;

        private CollectionProcessingLogic() {
            super(LargeFragmentWorldCollector.this);
        }

        private CheckRecipeResult processDimensionRecipe(GTRecipe recipe, List<ItemStack> inputs, FluidStack[] fluids) {
            // The native lock bypasses candidate lookup, so the hatch must offer the locked recipe.
            var lock = getSingleRecipeCheck();
            if (isRecipeLocked && lock != null && lock.getRecipe() != recipe)
                return CheckRecipeResultRegistry.NO_RECIPE;

            dimensionRecipe = recipe;
            try {
                setInputItems(inputs);
                setInputFluids(fluids);
                return process();
            } finally {
                dimensionRecipe = null;
            }
        }

        @Override
        @Nonnull
        protected Stream<GTRecipe> findRecipeMatches(@Nullable RecipeMap<?> map) {
            return dimensionRecipe == null ? super.findRecipeMatches(map) : Stream.of(dimensionRecipe);
        }

        @Override
        @Nonnull
        protected OverclockCalculator createOverclockCalculator(@Nonnull GTRecipe recipe) {
            return super.createOverclockCalculator(recipe).setNoOverclock(true);
        }

        @Override
        @Nonnull
        protected CheckRecipeResult validateRecipe(@Nonnull GTRecipe recipe) {
            if (!GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES.getBackend()
                .matchesCollectorInputs(recipe, inputItems, inputFluids)) return CheckRecipeResultRegistry.NO_RECIPE;
            return super.validateRecipe(recipe);
        }

        @Override
        @Nonnull
        protected ParallelHelper createParallelHelper(@Nonnull GTRecipe recipe) {
            ParallelHelper helper = super.createParallelHelper(recipe);
            // A recipe lock's consumption ledger excludes reusable markers, circuits and drills.
            if (isRecipeLocked && getSingleRecipeCheck() != null) helper.setRecipeLocked(null, false);
            return helper;
        }

        @Override
        @Nonnull
        protected CheckRecipeResult onRecipeStart(@Nonnull GTRecipe recipe) {
            FragmentWorldCollectionBackend
                .consumeDrillHeads(recipe, inputItems, getCurrentParallels(), getBaseMetaTileEntity()::getRandomNumber);
            outputMultiplier = 1;
            dimensionMarker = null;
            if (recipe.mInputs.length > 1 && recipe.mInputs[0] != null
                && recipe.mInputs[0].stackSize == 0
                && recipe.mFluidInputs.length == 0) {
                dimensionMarker = recipe.mInputs[0];
                outputMultiplier = consumeBoostGas();
            }
            return CheckRecipeResultRegistry.SUCCESSFUL;
        }

        @Override
        protected RecipeThreadOutputs createThreadOutputs() {
            if (outputMultiplier == 1) return super.createThreadOutputs();
            return new RecipeThreadOutputs(getOutputItems(), getOutputFluids(), outputMultiplier, dimensionMarker);
        }

        private int consumeBoostGas() {
            if (mInputHatches.isEmpty()) return 1;
            long cost = Math.ceilDiv((long) Math.max(1, getDuration()) * GAS_LITERS_PER_SECOND, TICKS_PER_SECOND);
            List<FluidStack> supplied = getStoredFluids();
            FluidStack[] gases = VoidMinerUtility.NOBLE_GASSES;
            for (int i = gases.length - 1; i >= 0; i--) {
                FluidStack gas = gases[i];
                if (gas == null) continue;
                long needed = cost;
                List<FluidStack> matching = new ArrayList<>();
                for (FluidStack suppliedStack : supplied) {
                    if (suppliedStack == null || !gas.isFluidEqual(suppliedStack)) continue;
                    FluidStack staged = stageFluidInput(suppliedStack);
                    if (matching.stream()
                        .anyMatch(existing -> existing == staged)) continue;
                    matching.add(staged);
                    needed -= Math.min(needed, Math.max(0, MERecipeFluidStack.getAmount(staged)));
                    if (needed == 0) break;
                }
                if (needed > 0) continue;
                for (FluidStack staged : matching) {
                    long stored = MERecipeFluidStack.getAmount(staged);
                    long consumed = Math.min(cost, Math.max(0, stored));
                    MERecipeFluidStack.setAmount(staged, stored - consumed);
                    cost -= consumed;
                }
                return VoidMinerUtility.NOBLE_GASSES_MULTIPLIER[i];
            }
            return 1;
        }
    }
}
