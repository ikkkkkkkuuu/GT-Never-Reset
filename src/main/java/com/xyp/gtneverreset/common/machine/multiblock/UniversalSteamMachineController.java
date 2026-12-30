package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlock;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofChain;
import static com.gtnewhorizon.structurelib.structure.StructureUtility.transpose;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.enums.MetaTileEntityIDs.Hatch_Input_Steam;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofHatchAdder;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.structure.IStructureDefinition;
import com.gtnewhorizon.structurelib.structure.ISurvivalBuildEnvironment;
import com.gtnewhorizon.structurelib.structure.StructureDefinition;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.UniversalSteamMachineGui;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeMultiblockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.loader.BlockLoader;
import com.xyp.gtneverreset.utils.enums.MachineModuleType;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.casing.Casings;
import gregtech.api.enums.Materials;
import gregtech.api.enums.Textures;
import gregtech.api.enums.TieredVariant;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.modularui2.GTGuiTheme;
import gregtech.api.modularui2.GTGuiThemes;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.ResultInsufficientPower;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrors;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.OverclockCalculator;
import gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchSteamBusInput;
import gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.MTEHatchSteamBusOutput;
import gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.base.MTEHatchCustomFluidBase;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;

@IMetaTileEntity.SkipGenerateDescription
public final class UniversalSteamMachineController extends CrossRecipeMultiblockBase<UniversalSteamMachineController>
    implements ISurvivalConstructable, ICasingTextureProvider {

    // #tr gtnr.machine.universal_steam_machine.name
    // # Universal Steam Machine
    // # zh_CN 通用蒸汽机
    public static final String NAME_KEY = "gtnr.machine.universal_steam_machine.name";
    private static final String STEAM_HATCH_KEY = "GTPP.MBTT.SteamHatch";
    private static final String MAIN = "main";
    private static final int X = 2, Y = 4, Z = 0;
    private static final Casings CASING = Casings.BronzePlatedBricks;
    private static final int PARALLELS = 16_384;
    private static final int DURATION = 10;
    private static final int STEAM_PER_EU = 2;
    private static final List<RecipeMap<?>> RECIPE_MAPS = List.of(
        RecipeMaps.hammerRecipes,
        RecipeMaps.compressorRecipes,
        RecipeMaps.alloySmelterRecipes,
        RecipeMaps.maceratorRecipes,
        RecipeMaps.circuitAssemblerRecipes,
        RecipeMaps.mixerNonCellRecipes,
        RecipeMaps.centrifugeNonCellRecipes,
        RecipeMaps.thermalCentrifugeRecipes,
        RecipeMaps.chemicalBathRecipes,
        RecipeMaps.oreWasherRecipes,
        RecipeMaps.furnaceRecipes,
        RecipeMaps.extractorRecipes,
        RecipeMaps.fluidExtractionRecipes);

    private static IStructureDefinition<UniversalSteamMachineController> createStructure() {
        int texture = CASING.getTextureId();
        return StructureDefinition.<UniversalSteamMachineController>builder()
            .addShape(MAIN, transpose(MultiblockStructureLoader.load("universal_steam_machine")))
            .addElement(
                'A',
                ofChain(
                    StructureTooltipHooks.describeAsHatch(
                        buildHatchAdder(UniversalSteamMachineController.class).hatchId(Hatch_Input_Steam.ID)
                            .adder(UniversalSteamMachineController::addSteamHatch)
                            .shouldReject(machine -> machine.steamHatch != null)
                            .casingIndex(texture)
                            .hint(1),
                        STEAM_HATCH_KEY),
                    StructureTooltipHooks.describeAsHatch(
                        ofHatchAdder(UniversalSteamMachineController::addParameterModuleToMachineList, texture, 1),
                        ParameterModuleHatch.NAME_KEY),
                    buildHatchAdder(UniversalSteamMachineController.class)
                        .anyOf(
                            InputBus.withAdder(UniversalSteamMachineController::addItemInput),
                            OutputBus.withAdder(UniversalSteamMachineController::addItemOutput),
                            InputHatch,
                            OutputHatch)
                        .casingIndex(texture)
                        .hint(1)
                        .buildAndChain(CASING.asElement())))
            .addElement('B', ofBlock(BlockLoader.worldCore, 0))
            .build();
    }

    private MTEHatchCustomFluidBase steamHatch;
    private long startSteam;

    public UniversalSteamMachineController(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    private UniversalSteamMachineController(String name) {
        super(name);
    }

    @Override
    public IMetaTileEntity newMetaEntity(IGregTechTileEntity tile) {
        return new UniversalSteamMachineController(mName);
    }

    @Override
    public IStructureDefinition<UniversalSteamMachineController> getStructureDefinition() {
        return StructureHolder.DEFINITION;
    }

    @Override
    public void construct(ItemStack stack, boolean hintsOnly) {
        buildPiece(MAIN, stack, hintsOnly, X, Y, Z);
    }

    @Override
    public int survivalConstruct(ItemStack stack, int budget, ISurvivalBuildEnvironment environment) {
        return mMachine ? -1 : survivalBuildPiece(MAIN, stack, X, Y, Z, budget, environment, false, true);
    }

    @Override
    protected void checkMachineStructure(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        checkPiece(MAIN, X, Y, Z, errors);
    }

    @Override
    protected void checkMachineHatches(List<StructureError> errors) {
        if (!StructureTooltipHooks.onCheckHatchKeys(this, 1, 1, STEAM_HATCH_KEY) && steamHatch == null) {
            errors.add(StructureErrors.of("GT5U.gui.text.structure_error.missing_steam_input"));
        }
        checkHatchMin(errors, InputBus.or(InputHatch), 1);
        checkHatchMin(errors, OutputBus.or(OutputHatch), 1);
    }

    @Override
    public List<RecipeMap<?>> getAvailableRecipeMaps() {
        return RECIPE_MAPS;
    }

    @Override
    public void setMachineMode(int index) {
        if (index < 0 || index >= RECIPE_MAPS.size() || index == getMachineMode()) return;
        super.setMachineMode(index);
        for (var bus : mInputBusses) bus.mRecipeMap = getRecipeMap();
        for (var hatch : mInputHatches) setHatchRecipeMap(hatch);
        startSteam = 0;
        markDirty();
    }

    @Override
    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return new CrossRecipeProcessingLogic(this) {

            @Override
            protected Stream<GTRecipe> queryRecipes(RecipeMap<?> map, @Nullable ICraftingPatternDetails pattern) {
                return map == RecipeMaps.furnaceRecipes
                    ? FurnaceRecipeThreadProcessingLogic.findSmeltingRecipes(inputItems)
                    : super.queryRecipes(map, pattern);
            }

            @Override
            @Nonnull
            protected CheckRecipeResult validateRecipe(@Nonnull GTRecipe recipe) {
                CheckRecipeResult result = super.validateRecipe(recipe);
                if (!result.wasSuccessful()) return result;
                startSteam = (long) recipe.mEUt * STEAM_PER_EU;
                return checkAssemblyEnvironment(recipe);
            }

            @Override
            @Nonnull
            protected OverclockCalculator createOverclockCalculator(@Nonnull GTRecipe recipe) {
                return OverclockCalculator.ofNoOverclock(recipe.mEUt, DURATION)
                    .setUnlimitedTierSkips();
            }
        };
    }

    @Override
    public boolean onRunningTick(ItemStack stack) {
        int amount = getSteamUsage();
        if (amount == 0) return true;
        if (amount > getStoredSteam()) return false;
        var drained = steamHatch.drain(amount, true);
        return drained != null && drained.amount == amount;
    }

    @Override
    public void clearHatches() {
        super.clearHatches();
        steamHatch = null;
    }

    private boolean addSteamHatch(IGregTechTileEntity tile, int texture) {
        if (tile == null || steamHatch != null
            || tile.getMetaTileID() != Hatch_Input_Steam.ID
            || !(tile.getMetaTileEntity() instanceof MTEHatchCustomFluidBase hatch)) return false;
        // Keep fuel out of the ordinary fluid inputs, including recipes that themselves consume steam.
        steamHatch = hatch;
        hatch.updateTexture(texture);
        hatch.updateCraftingIcon(getMachineCraftingIcon(), getBaseMetaTileEntity());
        addIfSmartInput(hatch);
        return true;
    }

    private boolean addItemInput(IGregTechTileEntity tile, int texture) {
        return tile != null && tile.getMetaTileEntity() instanceof MTEHatchSteamBusInput
            ? addToMachineList(tile, texture)
            : addInputBusToMachineList(tile, texture);
    }

    private boolean addItemOutput(IGregTechTileEntity tile, int texture) {
        return tile != null && tile.getMetaTileEntity() instanceof MTEHatchSteamBusOutput
            ? addToMachineList(tile, texture)
            : addOutputBusToMachineList(tile, texture);
    }

    public int getStoredSteam() {
        if (steamHatch == null || !steamHatch.isValid()) return 0;
        var fluid = steamHatch.getFluid();
        return fluid == null || fluid.getFluid() != Materials.Steam.mGas ? 0 : Math.max(0, fluid.amount);
    }

    public int getSteamCapacity() {
        return steamHatch != null && steamHatch.isValid() ? steamHatch.getRealCapacity() : 0;
    }

    @Override
    public long getMaxInputEu() {
        return isTooltipProbeActive() ? super.getMaxInputEu() : getStoredSteam() / STEAM_PER_EU;
    }

    @Override
    public long getMaxInputVoltage() {
        return getMaxInputEu();
    }

    @Override
    protected long getActualEnergyUsage() {
        // The thread's EU/t is used only for steam accounting. The scanner and Waila report no electric draw.
        return 0;
    }

    @Override
    public ITexture[] getTexture(IGregTechTileEntity tile, ForgeDirection side, ForgeDirection facing, int color,
        boolean active, boolean redstone) {
        return Textures.BlockIcons.createTextureWithCasing(
            this,
            side,
            facing,
            active,
            Textures.BlockIcons.OVERLAY_FRONT_STEAM_FURNACE_MULTI,
            Textures.BlockIcons.OVERLAY_FRONT_STEAM_FURNACE_MULTI_GLOW,
            Textures.BlockIcons.OVERLAY_FRONT_STEAM_FURNACE_MULTI_ACTIVE,
            Textures.BlockIcons.OVERLAY_FRONT_STEAM_FURNACE_MULTI_GLOW_ACTIVE);
    }

    @Override
    public ITexture getCasingTexture() {
        return CASING.getCasingTexture();
    }

    @Override
    public String getLocalNameKey() {
        return NAME_KEY;
    }

    @Override
    public String getTooltipPath() {
        return "universal-steam-machine";
    }

    @Override
    public String getTooltipMachineType() {
        // #tr gtnr.machine.universal_steam_machine.type
        // # Steam processing
        // # zh_CN 蒸汽加工
        return StatCollector.translateToLocal("gtnr.machine.universal_steam_machine.type");
    }

    @Override
    public Map<String, Object> getTooltipVars() {
        return Map.of("ticks", DURATION, "rate", STEAM_PER_EU);
    }

    @Override
    protected TooltipStats readTooltipStats() {
        return new TooltipStats(PARALLELS, Double.NaN, Double.NaN, false, getTotalRecipeThreads());
    }

    @Override
    public boolean usesSteamForTooltip() {
        return true;
    }

    @Override
    public List<String> getTooltipFeatureLines() {
        return List.of();
    }

    public int getSteamUsage() {
        return (int) Math.max(0, -lEUt * STEAM_PER_EU);
    }

    public long getRequiredSteam() {
        var tasks = getRecipeThreadTasks();
        if (!tasks.isEmpty()) {
            var task = tasks.get(0);
            return task.isFinished() ? 0 : task.getEUt() * STEAM_PER_EU;
        }
        return getCheckRecipeResult() instanceof ResultInsufficientPower ? startSteam : 0;
    }

    public int getRunningParallels() {
        var task = getDisplayedRecipeThread();
        return task == null ? 0 : task.getParallels();
    }

    @Override
    public boolean shouldDisplayCheckRecipeResult() {
        return !(getCheckRecipeResult() instanceof ResultInsufficientPower) && super.shouldDisplayCheckRecipeResult();
    }

    @Override
    public String[] getInfoData() {
        String[] base = super.getInfoData();
        String[] lines = Arrays.copyOf(base, base.length + 1);
        lines[base.length] = StatCollector.translateToLocalFormatted(
            "gtnr.gui.universal_steam_machine.steam",
            formatNumber(getStoredSteam()),
            formatNumber(getSteamUsage()));
        return lines;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void getWailaBody(ItemStack stack, List<String> lines, IWailaDataAccessor accessor,
        IWailaConfigHandler config) {
        super.getWailaBody(stack, lines, accessor, config);
        int steam = accessor.getNBTData()
            .getInteger("gtnrSteamUsage");
        if (steam > 0)
            lines.add(StatCollector.translateToLocalFormatted("GTPP.waila.steam.use", formatNumber(steam * 20)));
    }

    @Override
    public TieredVariant getTieredVariant() {
        return TieredVariant.BRONZE;
    }

    @Override
    public GTGuiTheme getGuiTheme() {
        return GTGuiThemes.TIERED_VARIANTS.get(getTieredVariant());
    }

    @Override
    protected UniversalSteamMachineGui getGui() {
        return new UniversalSteamMachineGui(this);
    }

    public int getParallelLimit() {
        return alwaysMaxParallel ? 0 : powerPanelMaxParallel;
    }

    public void setParallelLimit(int limit) {
        if (limit < 0 || limit == getParallelLimit()) return;
        alwaysMaxParallel = limit == 0;
        powerPanelMaxParallel = Math.max(1, limit);
        scheduleRecipeCheckImmediate();
        markDirty();
    }

    @Override
    public void getWailaNBTData(EntityPlayerMP player, TileEntity tile, NBTTagCompound tag, World world, int x, int y,
        int z) {
        super.getWailaNBTData(player, tile, tag, world, x, y, z);
        tag.setInteger("gtnrSteamUsage", getSteamUsage());
    }

    @Override
    protected int getBaseParallelRecipes() {
        return PARALLELS;
    }

    @Override
    public int getParameterModuleLimit(MachineModuleType type) {
        return type == MachineModuleType.Parallel ? 1 : 0;
    }

    @Override
    public boolean supportsPowerPanel() {
        return false;
    }

    @Override
    public boolean supportsBatchMode() {
        return false;
    }

    @Override
    public boolean isBatchModeEnabled() {
        return false;
    }

    @Override
    public boolean getDefaultHasMaintenanceChecks() {
        return false;
    }

    private static final class StructureHolder {

        private static final IStructureDefinition<UniversalSteamMachineController> DEFINITION = createStructure();
    }
}
