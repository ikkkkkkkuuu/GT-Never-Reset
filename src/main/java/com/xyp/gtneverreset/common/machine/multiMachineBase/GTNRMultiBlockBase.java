package com.xyp.gtneverreset.common.machine.multiMachineBase;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlocksTiered;
import static gregtech.api.util.GTStructureUtility.activeCoils;
import static gregtech.api.util.GTUtility.validMTEList;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.TreeMap;
import java.util.function.IntPredicate;
import java.util.function.Supplier;
import java.util.stream.IntStream;

import javax.annotation.Nonnull;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;

import org.apache.commons.lang3.tuple.Pair;

import com.gtnewhorizon.structurelib.structure.IChannelDefinition;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.GTNRMultiBlockBaseGui;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeCandidateCache;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadFillBudget;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadInputPreflight;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.tooltip.AutoMultiblockTooltipBuilder;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;
import com.xyp.gtneverreset.common.me.PatternInputScheduler;
import com.xyp.gtneverreset.mixins.late.gregtech.OverclockCalculatorAccessorMixin;
import com.xyp.gtneverreset.utils.enums.MachineModuleType;

import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.HeatingCoilLevel;
import gregtech.api.enums.VoidingMode;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.interfaces.IHatchElement;
import gregtech.api.interfaces.IHeatingCoil;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.logic.ProcessingLogic;
import gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase;
import gregtech.api.metatileentity.implementations.MTEHatch;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.ResultInsufficientPower;
import gregtech.api.recipe.check.SingleRecipeCheck;
import gregtech.api.structure.error.ErrorType;
import gregtech.api.structure.error.StructureError;
import gregtech.api.structure.error.StructureErrorRegistry;
import gregtech.api.structure.error.StructureErrors;
import gregtech.api.structure.error.TranslatableText;
import gregtech.api.util.ExoticEnergyInputHelper;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.api.util.MultiblockTooltipBuilder;
import gregtech.api.util.OverclockCalculator;
import gregtech.api.util.shutdown.ShutDownReason;
import gregtech.api.util.tooltip.TooltipHelper;
import gregtech.common.blocks.BlockCasings5;
import gregtech.common.misc.GTStructureChannels;
import gregtech.common.tileentities.machines.IDualInputHatch;
import mcp.mobius.waila.api.IWailaConfigHandler;
import mcp.mobius.waila.api.IWailaDataAccessor;

public abstract class GTNRMultiBlockBase<T extends GTNRMultiBlockBase<T>> extends MTEExtendedPowerMultiBlockBase<T>
    implements MultiblockTooltipSource {

    private static final int RECIPE_CHECK_INTERVAL = 5;
    private static final RecipeThreadFillBudget FILL_BUDGET = RecipeThreadFillBudget.INSTANCE;
    private static final int HEAT_PROBE_DURATION = 400;
    private static final int HEAT_PROBE_EUT = 8;
    private static final int FIRST_HEAT_PROBE = 127;
    private static final int SECOND_HEAT_PROBE = 997;
    private static final int NO_CASING_UNLOCK = -1;

    protected static IChannelDefinition heatingCoilChannel(HeatingCoilLevel minimum) {
        // The repeated minimum in the placement list prevents previews from inferring the full one-based range.
        return IChannelDefinition
            .bounded(GTStructureChannels.HEATING_COIL.get(), minimum.getTier() + 1, HeatingCoilLevel.getMaxTier() + 1);
    }

    protected static <M extends GTNRMultiBlockBase<M>> IStructureElement<M> heatingCoilsFrom(HeatingCoilLevel minimum) {
        // Keep the standard GT coil channel indices, with an unconfigured trigger placing the minimum tier.
        List<Pair<Block, Integer>> coils = IntStream.rangeClosed(0, HeatingCoilLevel.getMaxTier())
            .mapToObj(tier -> HeatingCoilLevel.getFromTier((byte) Math.max(minimum.getTier(), tier)))
            .map(level -> Pair.<Block, Integer>of(GregTechAPI.sBlockCasings5, BlockCasings5.getMetaFromCoilHeat(level)))
            .toList();
        return GTStructureChannels.HEATING_COIL.use(activeCoils(ofBlocksTiered((block, meta) -> {
            if (!(block instanceof IHeatingCoil coil)) return null;
            HeatingCoilLevel level = coil.getCoilHeat(meta);
            return level != null && level.getTier() >= minimum.getTier() ? level : null;
        },
            coils,
            HeatingCoilLevel.None,
            (machine, level) -> machine.mCoilLevel = level,
            machine -> machine.mCoilLevel)));
    }

    private static String threadCountText(int running, int total) {
        // #tr gtnr.multiblock.threads
        // # Running threads: {\\AQUA}%s{\\RESET} / {\\AQUA}%s{\\RESET}
        // # zh_CN 运行线程：{\\AQUA}%s{\\RESET} / {\\AQUA}%s{\\RESET}
        return StatCollector.translateToLocalFormatted("gtnr.multiblock.threads", running, total);
    }

    private final Map<Integer, RecipeThreadTask> threadTasks = new TreeMap<>();
    private List<RecipeThreadTask> taskSnapshot;
    private boolean stableThreadOrder;

    private final List<ParameterModuleHatch> parameterModules = new ArrayList<>();
    protected HeatingCoilLevel mCoilLevel = HeatingCoilLevel.None;
    protected int mGlassTier = -1;
    protected int mCasingTier = -1;
    private final PatternInputScheduler patternScheduler = new PatternInputScheduler();
    private final RecipeThreadFillBudget.Ticket fillTicket = new RecipeThreadFillBudget.Ticket();
    private int fillSlotLimit = -1;
    private int occupiedFillSlots;
    private long usedFillPower;
    private boolean checkingNativeInputs;
    private int preparingThread = -1;
    private boolean configuringRecipeThread;
    private int firstFreeThreadHint;
    private boolean useRemainingPower;
    private boolean paused = true;
    private int progressPerTick;
    private boolean pendingThreadFill;
    private boolean pendingThreadAcceleration;
    private RecipeThreadTask pendingTask;
    private TooltipProbeState tooltipProbeState;

    protected GTNRMultiBlockBase(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    protected GTNRMultiBlockBase(String name) {
        super(name);
    }

    @Override
    public final void checkMachine(IGregTechTileEntity tile, ItemStack stack, List<StructureError> errors) {
        mCoilLevel = HeatingCoilLevel.None;
        mGlassTier = -1;
        mCasingTier = -1;
        checkMachineStructure(tile, stack, errors);
        collectTooltipStructureRequirements(errors);
        checkGlassEnergyHatchRequirement(errors);
    }

    protected void checkGlassEnergyHatchRequirement(List<StructureError> errors) {
        int unlockTier = getGlassEnergyTierLimit();
        if (unlockTier < 0 || mGlassTier >= unlockTier) return;
        for (MTEHatch hatch : validMTEList(getExoticAndNormalEnergyHatchList())) {
            if (hatch.getConnectionType() == MTEHatch.ConnectionType.LASER) {
                errors.add(StructureErrors.glassTierNotEnough(unlockTier));
                return;
            }
            if (hatch.mTier > mGlassTier) {
                errors.add(StructureErrorRegistry.ENERGY_TIER_EXCEED_GLASS);
                return;
            }
        }
    }

    protected abstract void checkMachineStructure(IGregTechTileEntity tile, ItemStack stack,
        List<StructureError> errors);

    /** Pure hatch/casing counts, shared by formation checks and automatic structure tooltips. */
    protected void checkMachineHatches(List<StructureError> errors) {}

    protected final void checkHatchMin(List<StructureError> errors,
        IHatchElement<? super GTNRMultiBlockBase<T>> element, int min) {
        checkHatchRange(errors, element, min, StructureTooltipHooks.UNLIMITED);
    }

    protected final void checkHatchRange(List<StructureError> errors,
        IHatchElement<? super GTNRMultiBlockBase<T>> element, int min, int max) {
        if (StructureTooltipHooks.onCheckHatches(this, min, max, element)) return;
        int count = Math.toIntExact(element.count(this));
        if (count >= min && count <= max) return;
        List<String> keys = element.getDescriptionLangKeys();
        TranslatableText name = TranslatableText.lang(keys.get(0));
        for (int i = 1; i < keys.size(); i++) {
            // #tr gtnr.structure.hatch.alternative
            // # %s or %s
            // # zh_CN %s或%s
            name = TranslatableText.lang("gtnr.structure.hatch.alternative", name, TranslatableText.lang(keys.get(i)));
        }
        errors.add(
            StructureErrors.hatchCount(
                count < min ? ErrorType.TOO_FEW : ErrorType.TOO_MANY,
                name,
                count,
                count < min ? min : max));
    }

    @Override
    public final void collectTooltipStructureRequirements(List<StructureError> errors) {
        checkMachineHatches(errors);
        Map<MachineModuleType, Integer> counts = new EnumMap<>(MachineModuleType.class);
        for (ParameterModuleHatch hatch : parameterModules) counts.merge(hatch.getModuleType(), 1, Integer::sum);
        for (var entry : counts.entrySet()) {
            int limit = getParameterModuleLimit(entry.getKey());
            if (entry.getValue() > limit) {
                errors.add(
                    StructureErrors.hatchCount(
                        ErrorType.TOO_MANY,
                        TranslatableText.lang(
                            entry.getKey()
                                .getTranslationKey()),
                        entry.getValue(),
                        limit));
            }
        }
    }

    @Override
    protected final ProcessingLogic createProcessingLogic() {
        return createRecipeThreadProcessingLogic();
    }

    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return new RecipeThreadProcessingLogic();
    }

    /** Controllers using the original instant-fill policy can spend the remaining power on one new recipe. */
    protected boolean usesInstantThreadFill() {
        return false;
    }

    protected boolean supportsRunningThreadOverclock() {
        return false;
    }

    @Override
    protected void setupProcessingLogic(ProcessingLogic logic) {
        configuringRecipeThread = true;
        try {
            super.setupProcessingLogic(logic);
        } finally {
            configuringRecipeThread = false;
        }
        RecipeThreadProcessingLogic threadedLogic = (RecipeThreadProcessingLogic) logic;
        long power = availableThreadPower();
        long voltage = Math.min(power, processingVoltageLimit());
        logic.setAvailableVoltage(voltage)
            .setAvailableAmperage(voltage == 0 ? 0 : Math.max(1, power / voltage))
            .setAmperageOC(false)
            .setMaxParallelSupplier(this::getTrueParallel)
            .setSpeedBonus(1D / getSpeedMultiplier())
            .setEuModifier(getEUtMultiplier())
            .setOverclock(getOverclockTimeReduction(), getOverclockPowerIncrease());
        if (preparingThread >= 0) threadedLogic.prepareRecipe(power);
    }

    @Override
    protected void setProcessingLogicPower(ProcessingLogic logic) {
        // GT's setup invokes this hook just before we replace all three power settings.
        // Explicit calls after setup (e.g. the petrochemical plant) still require the native calculation.
        if (!configuringRecipeThread) super.setProcessingLogicPower(logic);
    }

    private long processingVoltageLimit() {
        return Math.max(0, Math.min(getMaxInputVoltage(), getMachineVoltageLimit()));
    }

    @Override
    protected CheckRecipeResult doCheckRecipe() {
        RecipeThreadProcessingLogic logic = (RecipeThreadProcessingLogic) processingLogic;
        if (patternScheduler.inPass()) {
            return patternScheduler.hasSelection() ? patternScheduler.processSelected(logic) : checkNativeInputs();
        }
        try {
            CheckRecipeResult result = patternScheduler
                .checkNext(getRecipePatternInputs(), logic, this instanceof CrossRecipeMultiblockBase<?>);
            return result.wasSuccessful() ? result : checkNativeInputs();
        } finally {
            patternScheduler.endPass();
        }
    }

    protected List<IDualInputHatch> getRecipePatternInputs() {
        return mDualInputHatches;
    }

    private CheckRecipeResult checkNativeInputs() {
        checkingNativeInputs = true;
        try {
            return patternScheduler.nativeInputResult(super.doCheckRecipe());
        } finally {
            checkingNativeInputs = false;
        }
    }

    public final boolean alreadyCheckedPatternHatch(IDualInputHatch hatch) {
        return checkingNativeInputs && patternScheduler.alreadyChecked(hatch);
    }

    @Override
    @Nonnull
    public final CheckRecipeResult checkProcessing() {
        if (!(processingLogic instanceof RecipeThreadProcessingLogic logic)) {
            return CheckRecipeResultRegistry.INTERNAL_ERROR;
        }
        int slot = preparingThread < 0 ? firstFreeThread() : preparingThread;
        if (slot < 0 || preparingThread >= 0 && (slot >= getTotalRecipeThreads() || threadTasks.containsKey(slot))) {
            return CheckRecipeResultRegistry.NO_RECIPE;
        }
        preparingThread = slot;
        SingleRecipeCheck previousRecipeCheck = getSingleRecipeCheck();
        boolean committed = false;
        try (var scope = RecipeCandidateCache.enter()) {
            setupProcessingLogic(logic);
            CheckRecipeResult result = postCheckRecipe(doCheckRecipe(), logic);
            if (!result.wasSuccessful() && !usesInstantThreadFill()
                && logic.shouldRetryWithMorePower(result)
                && availableThreadPower() < remainingPower()) {
                logic.finishRecipe();
                useRemainingPower = true;
                setupProcessingLogic(logic);
                result = postCheckRecipe(doCheckRecipe(), logic);
            }
            if (!result.wasSuccessful()) return result;
            long eut = logic.getCalculatedEut();
            if (eut < 0 || !logic.canCommitInputs()) return CheckRecipeResultRegistry.INTERNAL_ERROR;
            boolean nativeInputs = usesRecipeInputTransactions();
            if (nativeInputs) {
                CheckRecipeResult inputResult = RecipeThreadInputPreflight.check(this, logic);
                if (!inputResult.wasSuccessful()) return inputResult;
            }
            long eutLimit = availableThreadPower();
            if (eut > eutLimit) return CheckRecipeResultRegistry.insufficientPower(eut);
            RecipeThreadTask task = logic.createThreadTask(slot);
            CheckRecipeResult committedInputs = commitThreadInputs(logic, task);
            if (!committedInputs.wasSuccessful()) return committedInputs;
            if (!nativeInputs) {
                CheckRecipeResult startResult = logic.commitInternalInputs(task);
                if (!startResult.wasSuccessful()) return startResult;
            }
            committed = true;
            threadTasks.put(slot, task);
            invalidateThreadSnapshot();
            if (slot < fillSlotLimit) {
                occupiedFillSlots++;
                usedFillPower += Math.min(Long.MAX_VALUE - usedFillPower, task.getEUt());
            }
            pendingTask = task;
            mEfficiency = Math.max(1000, 10000 - (getIdealStatus() - getRepairStatus()) * 1000);
            mEfficiencyIncrease = 10000;
            updateSlots();
            markDirty();
            return CheckRecipeResultRegistry.SUCCESSFUL;
        } finally {
            if (!committed) setSingleRecipeCheck(previousRecipeCheck);
            logic.finishRecipe();
            useRemainingPower = false;
            preparingThread = -1;
        }
    }

    /** All input and power checks have passed. Controllers can reserve a startup cost before consuming inputs. */
    protected CheckRecipeResult commitThreadInputs(RecipeThreadProcessingLogic logic, RecipeThreadTask task) {
        return logic.commitInputs() ? CheckRecipeResultRegistry.SUCCESSFUL : CheckRecipeResultRegistry.INTERNAL_ERROR;
    }

    @Override
    protected final void runMachine(IGregTechTileEntity tile, long tick) {
        progressPerTick = 0;
        paused = !tile.isAllowedToWork();
        if (paused) {
            if (pendingThreadFill) cancelThreadFill();
            updateThreadDisplay();
            return;
        }
        long workStarted = threadTasks.isEmpty() ? 0L : System.nanoTime();
        int total = getTotalRecipeThreads();
        long inputPower = Math.max(0, getMaxInputEu());
        // Retain a dense traversal order only for stable jobs. A machine that replaces its jobs every tick
        // keeps using the map without building a fresh array for each batch.
        if (stableThreadOrder && taskSnapshot == null && !threadTasks.isEmpty()) getRecipeThreadTasks();
        stableThreadOrder = true;
        long power = 0;
        boolean hasRunning = false;
        boolean hasFinished = false;
        for (RecipeThreadTask task : tasksInOrder()) {
            if (task.isFinished()) {
                hasFinished = true;
            } else if (task.getThread() < total) {
                task.setWaitingForPower(false);
                hasRunning = true;
                power += Math.min(Long.MAX_VALUE - power, task.getEUt());
            }
        }
        if (power > inputPower && supportsRunningThreadOverclock() && restoreRecipeThreadRates(total)) {
            power = usedThreadPower(total);
        }
        boolean waitingForShare = false;
        long minimumRequiredPower = 0;
        if (power > inputPower) {
            // A restored thread may have lost its former power share. Run the jobs that fit in slot order.
            power = 0;
            hasRunning = false;
            for (RecipeThreadTask task : tasksInOrder()) {
                if (task.getThread() >= total) break;
                if (task.isFinished()) continue;
                long cost = task.getEUt();
                if (cost <= inputPower - power) {
                    power += cost;
                    hasRunning = true;
                    continue;
                }
                task.setWaitingForPower(true);
                // Give existing work priority, unless even the full supply cannot run it.
                if (cost <= inputPower) waitingForShare = true;
                else if (minimumRequiredPower == 0 || cost < minimumRequiredPower) minimumRequiredPower = cost;
            }
            if (waitingForShare && pendingThreadFill) cancelThreadFill();
        }
        boolean releasedPower = false;
        if (hasRunning) {
            mEfficiency = Math.max(1000, 10000 - (getIdealStatus() - getRepairStatus()) * 1000);
            lEUt = -power;
            paused = !doRandomMaintenanceDamage() || !onRunningTick(getControllerSlot())
                || !polluteEnvironment(getPollutionPerTick(getControllerSlot()));
            if (!paused) {
                int progress = getRecipeThreadProgressPerTick();
                progressPerTick = progress;
                for (RecipeThreadTask task : tasksInOrder()) {
                    if (!task.canRun(total)) continue;
                    task.advance(progress);
                    if (task.isFinished()) {
                        hasFinished = true;
                        onRecipeThreadFinished(task);
                        releasedPower |= task.getEUt() > 0;
                    }
                }
                markDirty();
            }
        }
        boolean completed = false;
        if (hasFinished) {
            boolean attemptedDelivery = false;
            for (Iterator<RecipeThreadTask> iterator = threadTasks.values()
                .iterator(); iterator.hasNext();) {
                RecipeThreadTask task = iterator.next();
                if (!task.isFinished() || !task.getOutputs()
                    .isDeliveryDue(tick, task.getThread())) continue;
                attemptedDelivery = true;
                if (!flushRecipeThreadOutputs(task)) continue;
                iterator.remove();
                invalidateThreadSnapshot();
                firstFreeThreadHint = Math.min(firstFreeThreadHint, task.getThread());
                recipesDone += task.getParallels();
                outputAfterRecipe();
                completed = true;
                markDirty();
            }
            // Only charge ticks with real output attempts. Include the work to advance and finish those tasks.
            if (attemptedDelivery) FILL_BUDGET.recordDelivery(System.nanoTime() - workStarted);
        }
        if (completed) {
            setLastWorkingTick(getTotalRuntimeInTicks());
            onRecipeSlotsFreed();
        }
        if (!waitingForShare && !paused
            && tile.isAllowedToWork()
            && (completed || tick % RECIPE_CHECK_INTERVAL == 0
                || tile.hasInventoryBeenModified()
                || tile.hasWorkJustBeenEnabled()
                || shouldCheckRecipeThisTick(tick)
                || pendingThreadFill)) {
            pendingThreadFill = fillRecipeThreads();
        }
        if (releasedPower && supportsRunningThreadOverclock()) pendingThreadAcceleration = true;
        boolean powerUnchanged = !releasedPower;
        if (pendingThreadAcceleration && !waitingForShare && !pendingThreadFill && !paused && tile.isAllowedToWork()) {
            pendingThreadAcceleration = false;
            if (getIdealStatus() <= getRepairStatus()) {
                accelerateRecipeThreads(total, inputPower);
                powerUnchanged = false;
            }
        }
        if (stableThreadOrder && powerUnchanged) updateThreadDisplay(total, power);
        else updateThreadDisplay();
        if (minimumRequiredPower > 0 && !waitingForShare
            && !paused
            && mMaxProgresstime == 0
            && tile.isAllowedToWork()) {
            setCheckRecipeResult(CheckRecipeResultRegistry.insufficientPower(minimumRequiredPower));
        }
    }

    /** Skip waiting ticks across all runnable slots and return the budget left after a real completion tick. */
    public final int advanceRecipeThreads(int ticks, Runnable completionTick) {
        if (paused || !mMachine || ticks <= 0) return 0;
        int total = getTotalRecipeThreads();
        RecipeThreadTask next = null;
        int untilComplete = Integer.MAX_VALUE;
        for (RecipeThreadTask task : tasksInOrder()) {
            if (!task.canRun(total)) continue;
            int remaining = task.getDuration() - task.getProgress();
            if (next == null || remaining < untilComplete) {
                next = task;
                untilComplete = remaining;
                if (remaining == 1) break;
            }
        }
        if (next == null) return 0;
        int skipped = Math.min(ticks, untilComplete - 1);
        if (skipped > 0) {
            for (RecipeThreadTask task : tasksInOrder()) {
                if (task.canRun(total)) task.advance(skipped);
            }
            markDirty();
            updateThreadDisplay();
        }
        if (skipped == ticks) return 0;
        completionTick.run();
        return next.isFinished() ? ticks - untilComplete : 0;
    }

    /** Called once per active machine tick after power and pollution checks. */
    protected int getRecipeThreadProgressPerTick() {
        return 1;
    }

    /** Called once when processing reaches its final tick, even if outputs are still waiting for space. */
    protected void onRecipeThreadFinished(RecipeThreadTask task) {
        onRecipeThreadFinished();
    }

    protected void onRecipeThreadFinished() {}

    /** Called after delivery, before new inputs can claim the released slots. */
    protected void onRecipeSlotsFreed() {}

    protected boolean flushRecipeThreadOutputs(RecipeThreadTask task) {
        return task.getOutputs()
            .flush(this);
    }

    private void accelerateRecipeThreads(int total, long inputPower) {
        long sparePower = -1;
        long voltage = 0;
        for (RecipeThreadTask task : tasksInOrder()) {
            if (task.getThread() >= total) break;
            if (!task.canRun(total) || task.getDuration() - task.getProgress() <= 1) continue;
            // One-tick jobs already run at the fastest possible rate.
            if (sparePower < 0) {
                long usedPower = usedThreadPower();
                if (usedPower >= inputPower) return;
                sparePower = Math.min(inputPower, getBufferedThreadPower(inputPower)) - usedPower;
                if (sparePower <= 0) return;
                voltage = processingVoltageLimit();
            }
            long previousEUt = task.getEUt();
            if (task.accelerate(voltage, sparePower)) {
                sparePower -= task.getEUt() - previousEUt;
                if (sparePower == 0) break;
            }
        }
    }

    private long getBufferedThreadPower(long limit) {
        long buffered = 0;
        for (var hatch : validMTEList(getExoticAndNormalEnergyHatchList())) {
            buffered += Math.min(
                limit - buffered,
                Math.max(
                    0,
                    hatch.getBaseMetaTileEntity()
                        .getStoredEU()));
            if (buffered == limit) break;
        }
        return buffered;
    }

    private boolean restoreRecipeThreadRates(int total) {
        boolean restored = false;
        for (RecipeThreadTask task : tasksInOrder()) {
            if (task.getThread() >= total) break;
            restored |= task.restoreLaunchRate();
        }
        if (restored) markDirty();
        return restored;
    }

    /** Round-robin chooses the input inventory. Every start uses the controller's normal processing parameters. */
    private boolean fillRecipeThreads() {
        if (firstFreeThread() < 0) {
            FILL_BUDGET.cancel(fillTicket);
            return false;
        }
        if (!FILL_BUDGET.acquire(fillTicket)) return true;
        fillSlotLimit = -1;
        boolean resume = false;
        var fillLogic = processingLogic instanceof RecipeThreadProcessingLogic logic ? logic : null;
        try {
            if (fillLogic != null) fillLogic.setRecipeFillPassActive(true);
            var patternInputs = getRecipePatternInputs();
            boolean trackFallback = this instanceof CrossRecipeMultiblockBase<?> && !patternInputs.isEmpty();
            patternScheduler.beginPass(
                patternInputs,
                trackFallback,
                trackFallback ? getRecipeMap() : null,
                getSingleRecipeCheck(),
                trackFallback ? remainingPower() : 0);
            do {
                boolean selected = patternScheduler.selectNext();
                boolean started = checkRecipe();
                // An input hatch can stop the machine and close its pass during extraction.
                if (!patternScheduler.inPass()) return false;
                if (selected) patternScheduler.finishSelection(started, getCheckRecipeResult());
                else if (!started) return false;

                if (firstFreeThread() < 0) return false;
            } while (FILL_BUDGET.hasTimeLeft());
            resume = true;
            return true;
        } finally {
            try {
                if (resume) patternScheduler.yieldPass();
                else patternScheduler.endPass();
                if (fillLogic != null) fillLogic.setRecipeFillPassActive(false);
            } finally {
                fillSlotLimit = -1;
                FILL_BUDGET.release();
            }
        }
    }

    private void cancelThreadFill() {
        FILL_BUDGET.cancel(fillTicket);
        pendingThreadFill = false;
        patternScheduler.endPass();
    }

    @Override
    public void startRecipeProcessing() {
        if (usesRecipeInputTransactions()) super.startRecipeProcessing();
        pendingTask = null;
    }

    @Override
    public void endRecipeProcessing() {
        try {
            if (usesRecipeInputTransactions()) super.endRecipeProcessing();
            if (pendingTask != null && !getCheckRecipeResult().wasSuccessful()) {
                threadTasks.remove(pendingTask.getThread());
                invalidateThreadSnapshot();
                fillSlotLimit = -1;
                firstFreeThreadHint = Math.min(firstFreeThreadHint, pendingTask.getThread());
                markDirty();
            }
        } finally {
            pendingTask = null;
        }
    }

    @Override
    public void stopMachine(@Nonnull ShutDownReason reason) {
        super.stopMachine(reason);
        // A hard stop aborts recipes just like GT's native output buffer. Finished outputs remain deliverable.
        threadTasks.values()
            .removeIf(task -> !task.isFinished());
        invalidateThreadSnapshot();
        firstFreeThreadHint = 0;
        pendingTask = null;
        preparingThread = -1;
        useRemainingPower = false;
        cancelThreadFill();
        pendingThreadAcceleration = false;
        paused = true;
        updateThreadDisplay();
        markDirty();
    }

    private int firstFreeThread() {
        int total = getTotalRecipeThreads();
        while (firstFreeThreadHint < total && threadTasks.containsKey(firstFreeThreadHint)) firstFreeThreadHint++;
        return firstFreeThreadHint < total ? firstFreeThreadHint : -1;
    }

    /** Park jobs from unavailable stations past the active slots, keeping their paid inputs and progress. */
    protected final boolean arrangeRecipeThreads(IntPredicate stationAvailable) {
        if (threadTasks.isEmpty()) return false;
        int capacity = getTotalRecipeThreads();
        List<RecipeThreadTask> tasks = getRecipeThreadTasks();
        threadTasks.clear();
        invalidateThreadSnapshot();
        int active = 0;
        int parked = Math.max(capacity, tasks.size());
        boolean moved = false;
        for (RecipeThreadTask task : tasks) {
            int slot = task.isFinished() || stationAvailable.test(task.getStation()) ? active++ : parked++;
            if (slot != task.getThread()) {
                task = task.atSlot(slot);
                moved = true;
            }
            threadTasks.put(slot, task);
        }
        firstFreeThreadHint = 0;
        if (moved) {
            cancelThreadFill();
            markDirty();
        }
        return active > capacity;
    }

    protected final long usedThreadPower() {
        return usedThreadPower(getTotalRecipeThreads());
    }

    private long usedThreadPower(int total) {
        // Within a fill pass, accepted launches only add tasks. A rollback or capacity change forces a recount.
        if (patternScheduler.inPass() && fillSlotLimit == total) return usedFillPower;
        int occupied = 0;
        long used = 0;
        for (RecipeThreadTask task : tasksInOrder()) {
            if (task.getThread() >= total) break;
            occupied++;
            if (task.canRun(total)) used += Math.min(Long.MAX_VALUE - used, task.getEUt());
        }
        if (patternScheduler.inPass()) {
            fillSlotLimit = total;
            occupiedFillSlots = occupied;
            usedFillPower = used;
        }
        return used;
    }

    protected long remainingPower() {
        return Math.max(0, getMaxInputEu() - usedThreadPower());
    }

    protected long availableThreadPower() {
        long remaining = remainingPower();
        if (usesInstantThreadFill() || useRemainingPower || preparingThread < 0) return remaining;
        int total = getTotalRecipeThreads();
        if (patternScheduler.inPass()) {
            usedThreadPower(total);
            return remaining / Math.max(1, total - occupiedFillSlots);
        }
        long occupied = threadTasks.keySet()
            .stream()
            .filter(thread -> thread < total)
            .count();
        return remaining / Math.max(1, total - occupied);
    }

    @Override
    public void clearHatches() {
        super.clearHatches();
        for (ParameterModuleHatch hatch : parameterModules) hatch.setWorking(false);
        clearCraftingIcons(parameterModules);
        parameterModules.clear();
        cancelThreadFill();
        pendingThreadAcceleration = false;
    }

    @Override
    public boolean addToMachineList(IGregTechTileEntity tile, int casingIndex) {
        return addParameterModuleToMachineList(tile, casingIndex) || super.addToMachineList(tile, casingIndex);
    }

    public final boolean addParameterModuleToMachineList(IGregTechTileEntity tile, int casingIndex) {
        if (tile == null || !(tile.getMetaTileEntity() instanceof ParameterModuleHatch hatch)) return false;
        if (getParameterModuleLimit(hatch.getModuleType()) <= 0) return false;
        if (!parameterModules.contains(hatch)) {
            hatch.updateTexture(casingIndex);
            hatch.updateCraftingIcon(getMachineCraftingIcon(), getBaseMetaTileEntity());
            parameterModules.add(hatch);
        }
        return true;
    }

    public final List<ParameterModuleHatch> getParameterModules() {
        return Collections.unmodifiableList(parameterModules);
    }

    @Override
    public long getMaxInputVoltage() {
        if (tooltipProbeState != null) return tooltipInputVoltage();
        return Math.max(maximumHatchVoltage(mExoticEnergyHatches), maximumHatchVoltage(mEnergyHatches));
    }

    private static long maximumHatchVoltage(List<? extends MTEHatch> hatches) {
        if (hatches.isEmpty()) return 0;
        long voltage = 0;
        for (int index = 0; index < hatches.size();) {
            var hatch = hatches.get(index);
            if (hatch == null || !hatch.isValid()) {
                hatches.remove(index);
                continue;
            }
            index++;
            voltage = Math.max(
                voltage,
                hatch.getBaseMetaTileEntity()
                    .getInputVoltage());
        }
        return voltage;
    }

    @Override
    public long getMaxInputEu() {
        if (tooltipProbeState != null) return tooltipInputVoltage();
        // Recheck live voltage, amperage and hatch validity at commit. Avoid GT's temporary merged list
        // when all hatches are already in one list.
        if (mExoticEnergyHatches.isEmpty()) return ExoticEnergyInputHelper.getTotalEuMulti(mEnergyHatches);
        if (mEnergyHatches.isEmpty()) return ExoticEnergyInputHelper.getTotalEuMulti(mExoticEnergyHatches);
        return super.getMaxInputEu();
    }

    protected ParameterModuleHatch parameterModule(MachineModuleType type) {
        if (parameterModules.isEmpty()) return null;
        for (ParameterModuleHatch module : parameterModules) {
            if (module.getModuleType() == type) return module;
        }
        return null;
    }

    @Override
    public void getWailaBody(ItemStack stack, List<String> lines, IWailaDataAccessor accessor,
        IWailaConfigHandler config) {
        super.getWailaBody(stack, lines, accessor, config);
        NBTTagCompound tag = accessor.getNBTData();
        if (tag.hasKey("gtnrTotalThreads")) {
            lines.add(threadCountText(tag.getInteger("gtnrRunningThreads"), tag.getInteger("gtnrTotalThreads")));
        }
    }

    @Override
    public String[] getInfoData() {
        List<String> lines = new ArrayList<>(List.of(super.getInfoData()));
        lines.add(threadCountText(getRunningRecipeThreads(), getTotalRecipeThreads()));
        return lines.toArray(String[]::new);
    }

    @Override
    protected MultiblockTooltipBuilder createTooltip() {
        return new AutoMultiblockTooltipBuilder().addAutoTooltip(this)
            .toolTipFinisher();
    }

    @Override
    public String getTooltipMachineType() {
        return getRecipeMap() == null ? null : StatCollector.translateToLocal(getRecipeMap().unlocalizedName);
    }

    @Override
    public TooltipStats getTooltipStats() {
        return getBaseMetaTileEntity() == null ? withBaseTooltipProbe(this::readTooltipStats) : readTooltipStats();
    }

    /** Base formulas shared with real processing; subclasses may retain their existing getTooltipStats override. */
    protected TooltipStats readTooltipStats() {
        return new TooltipStats(
            getBaseParallelRecipes(),
            getBaseSpeedMultiplier(),
            getBaseEUtMultiplier(),
            hasPerfectOverclock(),
            getTotalRecipeThreads());
    }

    @Override
    public TooltipStats getTooltipStatsAtTier(TieredPart part, int tier) {
        if (part == null) throw new IllegalArgumentException("A tooltip probe needs a tiered part");
        new TierRange(tier, tier);
        if (part == TieredPart.VOLTAGE && tier >= GTValues.V.length) {
            throw new IllegalArgumentException("Unsupported voltage probe tier: " + tier);
        }
        return withTooltipProbe(new TooltipProbeState(part, tier), this::getTooltipStats);
    }

    /** Uses live structure state normally and the isolated formula input while a tooltip is being sampled. */
    protected final int getTooltipTier(TieredPart part, int runtimeTier) {
        if (tooltipProbeState == null) return runtimeTier;
        return tooltipProbeState.part() == part ? tooltipProbeState.tier() : 0;
    }

    /** Special energy getters should delegate to super while the detached tooltip inputs are active. */
    protected final boolean isTooltipProbeActive() {
        return tooltipProbeState != null;
    }

    @Override
    public HeatRules getTooltipHeatRules() {
        return withBaseTooltipProbe(() -> {
            OverclockCalculatorAccessorMixin first = tooltipCalculator(FIRST_HEAT_PROBE);
            OverclockCalculatorAccessorMixin second = tooltipCalculator(SECOND_HEAT_PROBE);
            if (first == null || second == null) return null;
            boolean heatOC = first.gtneverreset$heatOverclock();
            boolean discount = first.gtneverreset$heatDiscount();
            int voltageHeat = getVoltageHeatPerTier();
            if (!heatOC && !discount && voltageHeat == 0) return null;
            boolean usesRecipeHeat = first.gtneverreset$recipeHeat() != second.gtneverreset$recipeHeat();
            int freeOverclocks = heatOC && !usesRecipeHeat
                ? (int) Math
                    .max(
                        0L,
                        ((long) first.gtneverreset$machineHeat() - first.gtneverreset$recipeHeat())
                            / HEAT_OVERCLOCK_THRESHOLD)
                : 0;
            return new HeatRules(
                heatOC,
                discount,
                first.gtneverreset$heatDiscountFactor(),
                usesRecipeHeat,
                voltageHeat,
                getVoltageHeatFromTier(),
                freeOverclocks);
        });
    }

    @Override
    public OptionalInt getTooltipTierSkips() {
        return withBaseTooltipProbe(() -> {
            OverclockCalculatorAccessorMixin calculator = tooltipCalculator(FIRST_HEAT_PROBE);
            if (calculator == null || calculator.gtneverreset$maxTierSkip() == 1) return OptionalInt.empty();
            int skips = calculator.gtneverreset$maxTierSkip();
            if (skips < 0) throw new IllegalArgumentException("A recipe tier skip count cannot be negative");
            return OptionalInt.of(skips);
        });
    }

    private long tooltipInputVoltage() {
        return tooltipProbeState.part() == TieredPart.VOLTAGE ? GTValues.V[tooltipProbeState.tier()] : 0;
    }

    private <R> R withBaseTooltipProbe(Supplier<R> read) {
        return withTooltipProbe(tooltipProbeState == null ? new TooltipProbeState(null, 0) : tooltipProbeState, read);
    }

    private <R> R withTooltipProbe(TooltipProbeState state, Supplier<R> read) {
        if (getBaseMetaTileEntity() != null) {
            throw new IllegalStateException("Performance probes require a detached tooltip controller");
        }
        TooltipProbeState previous = tooltipProbeState;
        HeatingCoilLevel coil = mCoilLevel;
        int glass = mGlassTier;
        int casing = mCasingTier;
        tooltipProbeState = state;
        try {
            mCoilLevel = HeatingCoilLevel.getFromTier((byte) getTooltipTier(TieredPart.COIL, coil.getTier()));
            mGlassTier = getTooltipTier(TieredPart.GLASS, glass);
            mCasingTier = getTooltipTier(TieredPart.CASING, casing);
            return read.get();
        } finally {
            mCoilLevel = coil;
            mGlassTier = glass;
            mCasingTier = casing;
            tooltipProbeState = previous;
        }
    }

    private OverclockCalculatorAccessorMixin tooltipCalculator(int recipeHeat) {
        if (!(createProcessingLogic() instanceof RecipeThreadProcessingLogic logic)) return null;
        GTRecipe recipe = new GTRecipe(
            false,
            new ItemStack[0],
            new ItemStack[0],
            null,
            null,
            null,
            null,
            null,
            new FluidStack[0],
            new FluidStack[0],
            HEAT_PROBE_DURATION,
            HEAT_PROBE_EUT,
            recipeHeat);
        OverclockCalculator calculator = logic.createTooltipOverclockCalculator(recipe);
        if (!(calculator instanceof OverclockCalculatorAccessorMixin accessor)) {
            throw new IllegalStateException("The configured overclock calculator is missing its tooltip accessor");
        }
        return accessor;
    }

    @Override
    public int getTooltipRecipeThreads() {
        return getTotalRecipeThreads();
    }

    @Override
    public List<String> getTooltipFeatureLines() {
        List<String> lines = new ArrayList<>();
        int unlockTier = getGlassEnergyTierLimit();
        if (unlockTier >= 0) {
            // #tr gtnr.tooltip.glass.energy_limit
            // # Below %s glass: energy hatch tier <= glass tier; no laser energy hatches
            // # zh_CN 玻璃低于%s级时，能源仓等级不能超过玻璃等级，且不能使用激光能源仓
            lines.add(
                StatCollector.translateToLocalFormatted(
                    "gtnr.tooltip.glass.energy_limit",
                    TooltipHelper.voltageTierText(unlockTier, false)));
        }
        CasingVoltageLimit limit = casingVoltageLimit();
        if (limit != null) {
            // #tr gtnr.tooltip.casing.voltage_limit
            // # Maximum processing voltage tier: casing voltage tier + %s
            // # zh_CN 最高处理电压等级：外壳对应电压等级 + %s
            lines.add(StatCollector.translateToLocalFormatted("gtnr.tooltip.casing.voltage_limit", limit.tiersAbove()));
            if (limit.unlockTier() != NO_CASING_UNLOCK) {
                // #tr gtnr.tooltip.casing.voltage_unlock
                // # The processing voltage limit is removed at %s casings
                // # zh_CN 外壳达到%s级时解除处理电压限制
                lines.add(
                    StatCollector.translateToLocalFormatted(
                        "gtnr.tooltip.casing.voltage_unlock",
                        TooltipHelper.voltageTierText(limit.unlockTier(), false)));
            }
        }
        return lines;
    }

    private CasingVoltageLimit casingVoltageLimit() {
        Integer offset = null;
        TierRange range = getTooltipTierRange(TieredPart.CASING);
        for (int tier = range.first(); tier <= range.last(); tier++) {
            long voltage = withTooltipProbe(
                new TooltipProbeState(TieredPart.CASING, tier),
                this::getMachineVoltageLimit);
            if (voltage <= 0) return null;
            int voltageTier = GTUtility.getTier(voltage);
            if (voltageTier >= VoltageIndex.MAX) {
                return offset == null ? null : new CasingVoltageLimit(offset, casingVoltageTier(tier));
            }
            int difference = voltageTier - casingVoltageTier(tier);
            if (offset != null && offset != difference) return null;
            offset = difference;
        }
        return offset == null ? null : new CasingVoltageLimit(offset, NO_CASING_UNLOCK);
    }

    private void updateThreadDisplay() {
        updateThreadDisplay(-1, 0);
    }

    private void updateThreadDisplay(int countedSlots, long countedPower) {
        mOutputItems = null;
        mOutputFluids = null;
        mEUt = 0;
        int total = paused ? 0 : getTotalRecipeThreads();
        lEUt = paused ? 0 : -(countedSlots == total ? countedPower : usedThreadPower(total));
        mProgresstime = 0;
        mMaxProgresstime = 0;
        RecipeThreadTask displayed = paused ? null : getDisplayedRecipeThread(total);
        if (displayed != null) {
            mProgresstime = displayed.getProgress();
            mMaxProgresstime = displayed.getDuration();
        }
        for (ParameterModuleHatch module : parameterModules) {
            module.setWorking(mMaxProgresstime > 0);
        }
    }

    protected final RecipeThreadTask getDisplayedRecipeThread() {
        return paused ? null : getDisplayedRecipeThread(getTotalRecipeThreads());
    }

    private RecipeThreadTask getDisplayedRecipeThread(int total) {
        for (RecipeThreadTask task : tasksInOrder()) {
            if (task.canRun(total)) return task;
        }
        return null;
    }

    @Override
    public boolean shouldDisplayCheckRecipeResult() {
        // A failed start can reflect power already used by a running thread. The GUI syncs its displayed duration.
        return super.shouldDisplayCheckRecipeResult()
            && (mMaxProgresstime <= 0 || (!(getCheckRecipeResult() instanceof ResultInsufficientPower)
                && !CheckRecipeResultRegistry.NO_RECIPE.equals(getCheckRecipeResult())));
    }

    @Override
    protected GTNRMultiBlockBaseGui<?> getGui() {
        return new GTNRMultiBlockBaseGui<>(this);
    }

    @Override
    public void saveNBTData(NBTTagCompound tag) {
        super.saveNBTData(tag);
        NBTTagList tasks = new NBTTagList();
        for (RecipeThreadTask task : tasksInOrder()) tasks.appendTag(task.save());
        tag.setTag("gtnrRecipeThreads", tasks);
    }

    @Override
    public void loadNBTData(NBTTagCompound tag) {
        super.loadNBTData(tag);
        if (!tag.hasKey(INPUT_SEPARATION_NBT_KEY)) inputSeparation = getDefaultInputSeparationMode();
        threadTasks.clear();
        invalidateThreadSnapshot();
        firstFreeThreadHint = 0;
        NBTTagList tasks = tag.getTagList("gtnrRecipeThreads", 10);
        for (int index = 0; index < tasks.tagCount(); index++) {
            RecipeThreadTask task = RecipeThreadTask.load(tasks.getCompoundTagAt(index));
            if (threadTasks.put(task.getThread(), task) != null) {
                throw new IllegalStateException("Duplicate saved recipe thread");
            }
        }
        if (!tag.hasKey("gtnrRecipeThreads")) {
            RecipeThreadTask legacyThread = createLegacyRecipeThread();
            if (legacyThread != null) threadTasks.put(legacyThread.getThread(), legacyThread);
        }
        cancelThreadFill();
        pendingThreadAcceleration = false;
        paused = true;
        updateThreadDisplay();
    }

    /** Converts a saved GT recipe after native NBT decoding and before the thread display clears its fields. */
    protected RecipeThreadTask createLegacyRecipeThread() {
        return null;
    }

    @Override
    public void getWailaNBTData(EntityPlayerMP player, TileEntity tile, NBTTagCompound tag, World world, int x, int y,
        int z) {
        super.getWailaNBTData(player, tile, tag, world, x, y, z);
        tag.setInteger("gtnrRunningThreads", getRunningRecipeThreads());
        tag.setInteger("gtnrTotalThreads", getTotalRecipeThreads());
    }

    /** Read live; subclasses may derive this from items, modules or structure state. */
    public int getMaxRecipeThreads() {
        return 1;
    }

    /** Disable when the controller itself owns and commits all recipe inputs. */
    protected boolean usesRecipeInputTransactions() {
        return true;
    }

    /** Machines with unlockable processing may start without a thread or parallel capacity. */
    protected int getMinimumRecipeCapacity() {
        return 1;
    }

    public final int getTotalRecipeThreads() {
        return (int) Math.min(
            Integer.MAX_VALUE,
            Math.max(getMinimumRecipeCapacity(), getMaxRecipeThreads()) + Math.max(0L, getThreadModuleBonus()));
    }

    /** Machines may override aggregation independently of their installation limit. */
    protected int getThreadModuleBonus() {
        if (parameterModules.isEmpty() || getParameterModuleLimit(MachineModuleType.Thread) <= 0) return 0;
        long bonus = 0;
        for (ParameterModuleHatch module : parameterModules) {
            if (module.getModuleType() == MachineModuleType.Thread) bonus += module.getParameter();
        }
        return (int) Math.min(Integer.MAX_VALUE, bonus);
    }

    public final int getRunningRecipeThreads() {
        IGregTechTileEntity tile = getBaseMetaTileEntity();
        if (paused || !mMachine || tile == null || !tile.isAllowedToWork()) return 0;
        int total = getTotalRecipeThreads();
        int running = 0;
        for (RecipeThreadTask task : tasksInOrder()) {
            if (task.canRun(total)) running++;
        }
        return running;
    }

    /** Read the last applied rate. Querying the actual progress hook can consume machine resources. */
    public final int lastRecipeProgressPerTick() {
        return paused || !mMachine ? 0 : progressPerTick;
    }

    private void invalidateThreadSnapshot() {
        taskSnapshot = null;
        stableThreadOrder = false;
    }

    private Collection<RecipeThreadTask> tasksInOrder() {
        return taskSnapshot == null ? threadTasks.values() : taskSnapshot;
    }

    /** Immutable slot order, with live task progress and delivery state. Safe to retain across slot changes. */
    public final List<RecipeThreadTask> getRecipeThreadTasks() {
        if (taskSnapshot == null) taskSnapshot = List.copyOf(threadTasks.values());
        return taskSnapshot;
    }

    protected int getBaseParallelRecipes() {
        return 1;
    }

    protected double getBaseSpeedMultiplier() {
        return 1;
    }

    protected double getBaseEUtMultiplier() {
        return 1;
    }

    protected boolean hasPerfectOverclock() {
        return false;
    }

    @Override
    public final int getMaxParallelRecipes() {
        ParameterModuleHatch module = parameterModule(MachineModuleType.Parallel);
        long multiplier = module == null ? 1 : 1L + module.getParameter();
        return (int) Math
            .min(Integer.MAX_VALUE, Math.max(getMinimumRecipeCapacity(), getBaseParallelRecipes()) * multiplier);
    }

    public final double getSpeedMultiplier() {
        ParameterModuleHatch module = parameterModule(MachineModuleType.Speed);
        return getBaseSpeedMultiplier() * (module == null ? 1 : module.getParameter());
    }

    public final double getEUtMultiplier() {
        ParameterModuleHatch module = parameterModule(MachineModuleType.PowerConsumption);
        return getBaseEUtMultiplier() * (module == null ? 1 : module.getPowerMultiplier());
    }

    public final int getOverclockTimeReduction() {
        ParameterModuleHatch module = parameterModule(MachineModuleType.Overclock);
        return module == null ? (hasPerfectOverclock() ? 4 : 2) : module.getTimeReduction();
    }

    public final int getOverclockPowerIncrease() {
        ParameterModuleHatch module = parameterModule(MachineModuleType.Overclock);
        return module == null ? 4 : module.getPowerIncrease();
    }

    @Override
    public boolean supportsVoidProtection() {
        return true;
    }

    @Override
    public VoidingMode getDefaultVoidingMode() {
        return VoidingMode.VOID_NONE;
    }

    @Override
    public boolean supportsInputSeparation() {
        return true;
    }

    @Override
    public boolean getDefaultInputSeparationMode() {
        return true;
    }

    @Override
    public boolean supportsSingleRecipeLocking() {
        return true;
    }

    @Override
    public boolean getDefaultRecipeLockingMode() {
        return false;
    }

    @Override
    public boolean supportsBatchMode() {
        return true;
    }

    @Override
    public boolean getDefaultBatchMode() {
        return true;
    }

    /** Override only when the same heat-per-tier value is used by the machine's real heat formula. */
    protected int getVoltageHeatPerTier() {
        return 0;
    }

    protected int getVoltageHeatFromTier() {
        return VoltageIndex.MV;
    }

    /** Glass tier that removes energy hatch restrictions; negative disables this rule. */
    protected int getGlassEnergyTierLimit() {
        return -1;
    }

    /** Shared processing voltage cap and tooltip source; independent of installed energy hatches. */
    public long getMachineVoltageLimit() {
        return GTValues.V[VoltageIndex.MAX];
    }

    /** Casing index zero represents LV unless a machine uses a different mapping. */
    protected int casingVoltageTier(int casingTier) {
        return casingTier + 1;
    }

    /** Shared by real machine heat and its tooltip; selecting a coil tier never changes the installed coil. */
    protected final int coilAndVoltageHeat(HeatingCoilLevel runtimeCoil) {
        HeatingCoilLevel coil = tooltipProbeState == null ? runtimeCoil
            : HeatingCoilLevel.getFromTier((byte) getTooltipTier(TieredPart.COIL, runtimeCoil.getTier()));
        long heat = coil.getHeat()
            + (long) getVoltageHeatPerTier() * (GTUtility.getTier(getMaxInputEu()) - getVoltageHeatFromTier());
        return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, heat));
    }

    @Override
    public int getParameterModuleLimit(MachineModuleType type) {
        return 1;
    }

    private record TooltipProbeState(TieredPart part, int tier) {}

    private record CasingVoltageLimit(int tiersAbove, int unlockTier) {}

}
