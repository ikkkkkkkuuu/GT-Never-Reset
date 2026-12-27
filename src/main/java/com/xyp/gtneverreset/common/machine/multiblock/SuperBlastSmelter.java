package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlocksTiered;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofChain;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.ExoticEnergy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.Muffler;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE_ACTIVE;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE_ACTIVE_GLOW;
import static gregtech.api.enums.Textures.BlockIcons.OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE_GLOW;
import static gregtech.api.recipe.RecipeMaps.alloyBlastSmelterRecipes;
import static gregtech.api.recipe.RecipeMaps.alloySmelterRecipes;
import static gregtech.api.recipe.RecipeMaps.blastFurnaceRecipes;
import static gregtech.api.util.GTStructureUtility.activeCoils;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofHatchAdder;
import static gregtech.common.tileentities.machines.multi.MTEElectricBlastFurnace.HEAT_PER_VOLTAGE_TIER;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import javax.annotation.Nonnull;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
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
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeMultiblockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.GTMod;
import gregtech.api.GregTechAPI;
import gregtech.api.casing.Casings;
import gregtech.api.enums.HeatingCoilLevel;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Textures;
import gregtech.api.interfaces.IHeatingCoil;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.api.util.OverclockCalculator;
import gregtech.common.blocks.BlockCasings5;
import gregtech.common.misc.GTStructureChannels;

@IMetaTileEntity.SkipGenerateDescription
public final class SuperBlastSmelter extends CrossRecipeMultiblockBase<SuperBlastSmelter>
    implements ICasingTextureProvider, ISurvivalConstructable {

    private static final String STRUCTURE_PIECE = "main";
    private static final int HORIZONTAL_OFFSET = 47, VERTICAL_OFFSET = 73, DEPTH_OFFSET = 3;
    private static final Casings CASING = Casings.HeatProofMachineCasing;
    private static final int MUFFLER_COUNT = 5;
    private static final HeatingCoilLevel MIN_COIL = HeatingCoilLevel.ZPM;
    private static final int ALLOY_HEAT_BASELINE = (int) HeatingCoilLevel.IV.getHeat();
    private static final int TIERS_PER_DOUBLING = 2;
    private static final int MAX_TIER_SKIPS = 1;
    private static final List<RecipeMap<?>> RECIPE_MAPS = List
        .of(blastFurnaceRecipes, alloyBlastSmelterRecipes, alloySmelterRecipes);

    private static IStructureDefinition<SuperBlastSmelter> createStructure() {
        int texture = CASING.getTextureId();
        Block lamp = ModList.ExtraUtilities.isModLoaded()
            ? GameRegistry.findBlock(ModList.ExtraUtilities.ID, "greenscreen")
            : null;
        // Keep the standard GT coil channel indices, with an unconfigured trigger placing the minimum tier.
        List<Pair<Block, Integer>> coils = IntStream.rangeClosed(0, HeatingCoilLevel.getMaxTier())
            .mapToObj(tier -> HeatingCoilLevel.getFromTier((byte) Math.max(MIN_COIL.getTier(), tier)))
            .map(level -> Pair.<Block, Integer>of(GregTechAPI.sBlockCasings5, BlockCasings5.getMetaFromCoilHeat(level)))
            .toList();
        return StructureDefinition.<SuperBlastSmelter>builder()
            .addShape(STRUCTURE_PIECE, transpose(MultiblockStructureLoader.load("super_blast_smelter")))
            .addElement(
                '#',
                ofChain(
                    StructureTooltipHooks.describeAsHatch(
                        ofHatchAdder(SuperBlastSmelter::addParameterModuleToMachineList, texture, 1),
                        ParameterModuleHatch.NAME_KEY),
                    buildHatchAdder(SuperBlastSmelter.class)
                        .atLeast(
                            InputBus,
                            InputHatch,
                            OutputBus,
                            OutputHatch,
                            Energy.or(ExoticEnergy),
                            Maintenance,
                            Muffler)
                        .casingIndex(texture)
                        .hint(1)
                        .buildAndChain(CASING.asElement())))
            .addElement('A', Casings.GrateMachineCasing.asElement())
            .addElement('B', Casings.ExtremeEngineIntakeCasing.asElement())
            .addElement('C', Casings.ComputerHeatVent.asElement())
            .addElement('D', CASING.asElement())
            .addElement('E', Casings.ChemicallyInertMachineCasing.asElement())
            .addElement('F', Casings.ReinforcedGlass.asElement())
            .addElement('G', GTStructureChannels.HEATING_COIL.use(activeCoils(ofBlocksTiered((block, meta) -> {
                if (!(block instanceof IHeatingCoil coil)) return null;
                HeatingCoilLevel level = coil.getCoilHeat(meta);
                return level != null && level.getTier() >= MIN_COIL.getTier() ? level : null;
            },
                coils,
                HeatingCoilLevel.None,
                (machine, level) -> machine.mCoilLevel = level,
                machine -> machine.mCoilLevel))))
            .addElement('H', lamp == null ? ofBlock(Blocks.glowstone, 0) : ofBlock(lamp, 1))
            .addElement('I', Casings.TungstensteelFireboxCasing.asElement())
            .addElement('J', LightHunterStructure.element(ItemList.Casing_Gearbox_TungstenSteel.get(1)))
            .addElement('K', Casings.TungstensteelPipeCasing.asElement())
            .addElement('L', Casings.UVMachineCasing.asElement())
            .addElement('N', Casings.AdvancedIridiumPlatedMachineCasing.asElement())
            .build();
    }

    private int heatingCapacity;

    public SuperBlastSmelter(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private SuperBlastSmelter(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new SuperBlastSmelter(mName);
    }

    @Override
    public IStructureDefinition<SuperBlastSmelter> getStructureDefinition() {
        return StructureHolder.DEFINITION;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        buildPiece(STRUCTURE_PIECE, stack, hintsOnly, HORIZONTAL_OFFSET, VERTICAL_OFFSET, DEPTH_OFFSET);
    }

    @Override
    public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment environment) {
        if (mMachine) return -1;
        return survivalBuildPiece(
            STRUCTURE_PIECE,
            stack,
            HORIZONTAL_OFFSET,
            VERTICAL_OFFSET,
            DEPTH_OFFSET,
            budget,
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
        checkHatchRange(errors, Muffler, MUFFLER_COUNT, MUFFLER_COUNT);
    }

    @Override
    protected void onStructureCheckFinished(IGregTechTileEntity tile) {
        super.onStructureCheckFinished(tile);
        heatingCapacity = mMachine ? (int) mCoilLevel.getHeat()
            + getVoltageHeatPerTier() * Math.max(0, GTUtility.getTier(getMaxInputVoltage()) - getVoltageHeatFromTier())
            : 0;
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
                return checkHeat(SuperBlastSmelter.this.getRecipeMap(), recipe);
            }

            @Override
            @Nonnull
            protected OverclockCalculator createOverclockCalculator(@Nonnull GTRecipe recipe) {
                RecipeMap<?> map = isTooltipProbeActive() ? blastFurnaceRecipes : SuperBlastSmelter.this.getRecipeMap();
                int reference = heatReference(map, recipe);
                double duration = Math.max(1D, recipe.mDuration * speedBoost);
                // A faster overclock module must not be downgraded to a 4x heat overclock.
                return configureCalculator(super.createOverclockCalculator(recipe), reference)
                    .setHeatOC(overClockTimeReduction < 4)
                    .setMaxOverclocks(usefulOverclocks(duration, reference))
                    .setDurationUnderOneTickSupplier(() -> duration);
            }

            private int usefulOverclocks(double ticks, int reference) {
                // GT truncates the duration. Once it is one tick we cannot spend the extra power on more parallels.
                int perfect = (heatingCapacity - reference) / OverclockCalculator.HEAT_OVERCLOCK_THRESHOLD;
                int count = 0;
                while (ticks >= 2) {
                    ticks /= count < perfect ? Math.max(4, overClockTimeReduction) : overClockTimeReduction;
                    count++;
                }
                return count;
            }
        };
    }

    /** Read-only terminal check. Match GT's one-parallel power budget without mutating the active recipe map. */
    public CheckRecipeResult checkSmeltingRequirements(RecipeMap<?> map, GTRecipe recipe) {
        CheckRecipeResult result = checkHeat(map, recipe);
        if (!result.wasSuccessful()) return result;
        long voltage = Math.min(getMaxInputVoltage(), getMachineVoltageLimit());
        OverclockCalculator calculator = configureCalculator(
            new OverclockCalculator().setEUt(voltage),
            heatReference(map, recipe));
        long power = (long) Math.ceil(recipe.mEUt * getEUtMultiplier() * calculator.calculateHeatDiscountMultiplier());
        if (power > getMaxInputEu()) return CheckRecipeResultRegistry.insufficientPower(power);
        if (recipe.mEUt > calculator.getMaxAllowedRecipeEUt())
            return CheckRecipeResultRegistry.insufficientVoltage(recipe.mEUt);
        return CheckRecipeResultRegistry.SUCCESSFUL;
    }

    private CheckRecipeResult checkHeat(RecipeMap<?> map, GTRecipe recipe) {
        if (map == blastFurnaceRecipes && recipe.mSpecialValue > heatingCapacity)
            return CheckRecipeResultRegistry.insufficientHeat(recipe.mSpecialValue);
        return CheckRecipeResultRegistry.SUCCESSFUL;
    }

    private static int heatReference(RecipeMap<?> map, GTRecipe recipe) {
        // The alloy maps do not specify a temperature. Their reference temperature only determines surplus heat.
        return map == blastFurnaceRecipes ? Math.max(0, recipe.mSpecialValue) : ALLOY_HEAT_BASELINE;
    }

    private OverclockCalculator configureCalculator(OverclockCalculator calculator, int reference) {
        return calculator.setMaxTierSkips(MAX_TIER_SKIPS)
            .setMachineHeat(heatingCapacity)
            .setRecipeHeat(reference)
            .setHeatDiscount(true);
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        return Textures.BlockIcons.createTextureWithCasing(
            this,
            side,
            facing,
            active,
            OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE,
            OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE_GLOW,
            OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE_ACTIVE,
            OVERLAY_FRONT_ELECTRIC_BLAST_FURNACE_ACTIVE_GLOW);
    }

    @Override
    public ITexture getCasingTexture() {
        return CASING.getCasingTexture();
    }

    @Override
    public String getLocalNameKey() {
        return "gtnr.machine.super_blast_smelter.name";
    }

    @Override
    public String getTooltipPath() {
        return "super-blast-smelter";
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.super_blast_smelter.recipe_type
        // # Electric Blast Furnace / Alloy Blast Smelter / Alloy Smelter
        // # zh_CN 工业高炉 / 合金冶炼炉 / 合金炉
        return StatCollector.translateToLocal("gtnr.machine.super_blast_smelter.recipe_type");
    }

    @Override
    public List<TieredPart> getTooltipTieredParts() {
        return List.of(TieredPart.COIL);
    }

    @Override
    public TierRange getTooltipTierRange(TieredPart part) {
        return part == TieredPart.COIL ? new TierRange(MIN_COIL.getTier(), HeatingCoilLevel.getMaxTier())
            : super.getTooltipTierRange(part);
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of(
            "minCoil",
            MIN_COIL.getName(),
            "doubling",
            TIERS_PER_DOUBLING,
            "alloyHeat",
            formatNumber(ALLOY_HEAT_BASELINE));
    }

    @Override
    public String[] getInfoData() {
        String[] info = super.getInfoData();
        String[] lines = Arrays.copyOf(info, info.length + 1);
        lines[info.length] = StatCollector
            .translateToLocalFormatted("gtnr.machine.mega_electric_blast_furnace.heat", formatNumber(heatingCapacity));
        return lines;
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction != ForgeDirection.UNKNOWN && direction.offsetY == 0
            && rotation == Rotation.NORMAL
            && flip == Flip.NONE;
    }

    @Override
    public int getPollutionPerSecond(ItemStack stack) {
        return GTMod.proxy.mPollutionEBFPerSecond;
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
    public int getMaxRecipeThreads() {
        return 64;
    }

    @Override
    protected int getBaseParallelRecipes() {
        return 4_096 << (coilUpgrades() / TIERS_PER_DOUBLING);
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        return 3 + 0.5 * coilUpgrades();
    }

    @Override
    protected double getBaseEUtMultiplier() {
        return Math.max(15, 50 - 5 * coilUpgrades()) / 100D;
    }

    @Override
    protected int getVoltageHeatPerTier() {
        return HEAT_PER_VOLTAGE_TIER;
    }

    public int getHeatingCapacity() {
        return heatingCapacity;
    }

    private int coilUpgrades() {
        return Math.max(0, mCoilLevel.getTier() - MIN_COIL.getTier());
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<SuperBlastSmelter> DEFINITION = createStructure();
    }
}
