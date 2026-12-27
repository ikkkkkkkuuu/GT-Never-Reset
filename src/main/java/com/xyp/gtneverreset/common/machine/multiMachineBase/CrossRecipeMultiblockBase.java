package com.xyp.gtneverreset.common.machine.multiMachineBase;

import static gregtech.api.util.GTRecipeConstants.CLEANROOM;
import static gregtech.api.util.GTRecipeConstants.LOW_GRAVITY;

import java.util.List;

import javax.annotation.Nonnull;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;

import com.xyp.gtneverreset.common.gui.modularui.multiblock.CrossRecipeMultiblockGui;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.tooltip.AutoMultiblockTooltipBuilder;

import gregtech.GTMod;
import gregtech.api.interfaces.ICleanroom;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.api.util.OverclockCalculator;

public abstract class CrossRecipeMultiblockBase<T extends CrossRecipeMultiblockBase<T>> extends GTNRMultiBlockBase<T> {

    private static final String BATCH_MODE_CONFIGURED_NBT = "gtnrCrossRecipeBatchModeConfigured";

    private RecipeMap<?> processingRecipeMap;

    protected CrossRecipeMultiblockBase(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    protected CrossRecipeMultiblockBase(String name) {
        super(name);
    }

    @Override
    public abstract List<RecipeMap<?>> getAvailableRecipeMaps();

    @Override
    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return new CrossRecipeProcessingLogic(this);
    }

    @Override
    protected boolean usesInstantThreadFill() {
        return true;
    }

    @Override
    public RecipeMap<?> getRecipeMap() {
        // A machine with no mode selector must accept inputs from every map in ordinary buses/hatches.
        if (searchesAllRecipeMaps()) return processingRecipeMap;
        return processingRecipeMap == null
            ? getAvailableRecipeMaps().get(Math.floorMod(machineMode, getAvailableRecipeMaps().size()))
            : processingRecipeMap;
    }

    protected final CheckRecipeResult checkAssemblyEnvironment(GTRecipe recipe) {
        if (recipe.mSpecialValue == -200 || recipe.mSpecialValue == -300
            || recipe.getMetadataOrDefault(CLEANROOM, false)) {
            ICleanroom room = cleanroomReference.getCleanroom();
            if (room == null || !room.isValidCleanroom() || room.getCleanness() <= 0)
                return SimpleCheckRecipeResult.ofFailure("cleanroom");
        }
        if (GTMod.proxy.mLowGravProcessing
            && (recipe.mSpecialValue == -100 || recipe.mSpecialValue == -300
                || recipe.getMetadataOrDefault(LOW_GRAVITY, false))
            && !MTEBasicMachine.isValidForLowGravity(recipe, getBaseMetaTileEntity().getWorld().provider.dimensionId)) {
            // #tr GT5U.gui.text.recipe_result.gtnr_light_hunter_low_gravity
            // # Requires a low-gravity environment
            // # zh_CN 需要低重力环境
            return SimpleCheckRecipeResult.ofFailure("gtnr_light_hunter_low_gravity");
        }
        return CheckRecipeResultRegistry.SUCCESSFUL;
    }

    public boolean searchesAllRecipeMaps() {
        return false;
    }

    void setProcessingRecipeMap(RecipeMap<?> map) {
        processingRecipeMap = map;
    }

    @Override
    protected MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltip(this)
            .addRecipeMaps(getAvailableRecipeMaps())
            .toolTipFinisher();
    }

    @Override
    public List<String> getTooltipFeatureLines() {
        List<String> lines = super.getTooltipFeatureLines();
        if (supportsMachineModeSwitch() && getAvailableRecipeMaps().size() > 1) {
            // #tr gtnr.machine.tooltip.cross_recipe_pattern_buffer
            // # Cross-Recipe ME Pattern Buffer
            // # zh_CN 跨配方 ME 样板仓
            String buffer = AutoMultiblockTooltipBuilder
                .mechanicName("gtnr.machine.tooltip.cross_recipe_pattern_buffer");
            // #tr gtnr.machine.tooltip.cross_recipe_pattern_modes
            // # A %s runs patterns across maps at once; other inputs use the selected mode.
            // # zh_CN %s可同时加工不同配方池的样板。普通输入和未标注配方类型的样板按机器界面选定的模式加工。
            lines.add(
                StatCollector.translateToLocalFormatted("gtnr.machine.tooltip.cross_recipe_pattern_modes", buffer));
        }
        return lines;
    }

    @Override
    protected CrossRecipeMultiblockGui<?> getGui() {
        return new CrossRecipeMultiblockGui<>(this);
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        if (needsLegacyBatchModeMigration()) tag.setBoolean(BATCH_MODE_CONFIGURED_NBT, true);
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        // GT saved batch=false even when the switch was unavailable.
        if (needsLegacyBatchModeMigration() && !tag.hasKey(BATCH_MODE_CONFIGURED_NBT)) {
            batchMode = getDefaultBatchMode();
        }
    }

    protected boolean needsLegacyBatchModeMigration() {
        return false;
    }

    @Override
    public boolean supportsMachineModeSwitch() {
        return true;
    }

    @Override
    public int nextMachineMode() {
        if (searchesAllRecipeMaps()) return getMachineMode();
        return (getMachineMode() + 1) % getAvailableRecipeMaps().size();
    }

    @Override
    public void setMachineMode(int index) {
        // A stale mode update must not clear the recipe lock on an automatic controller.
        if (searchesAllRecipeMaps()) return;
        if (index >= 0 && index < getAvailableRecipeMaps().size()) super.setMachineMode(index);
    }

    @Override
    public String getMachineModeKey() {
        return getRecipeMap().unlocalizedName;
    }

    protected static class FactoryProcessingLogic extends CrossRecipeProcessingLogic {

        public FactoryProcessingLogic(CrossRecipeMultiblockBase<?> controller) {
            super(controller);
        }

        @Override
        @Nonnull
        protected OverclockCalculator createOverclockCalculator(@Nonnull GTRecipe recipe) {
            // GT truncates duration to whole ticks. Once it reaches one tick, further OCs only draw power.
            double duration = Math.max(1D, recipe.mDuration * speedBoost);
            int usefulOverclocks = 0;
            for (double ticks = duration; ticks >= 2; ticks /= overClockTimeReduction) usefulOverclocks++;
            return super.createOverclockCalculator(recipe).setMaxOverclocks(usefulOverclocks)
                .setDurationUnderOneTickSupplier(() -> duration);
        }
    }
}
