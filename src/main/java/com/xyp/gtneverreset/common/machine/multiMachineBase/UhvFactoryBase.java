package com.xyp.gtneverreset.common.machine.multiMachineBase;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofChain;
import static gregtech.api.enums.HatchElement.Energy;
import static gregtech.api.enums.HatchElement.ExoticEnergy;
import static gregtech.api.enums.HatchElement.InputBus;
import static gregtech.api.enums.HatchElement.InputHatch;
import static gregtech.api.enums.HatchElement.Maintenance;
import static gregtech.api.enums.HatchElement.OutputBus;
import static gregtech.api.enums.HatchElement.OutputHatch;
import static gregtech.api.util.GTStructureUtility.buildHatchAdder;
import static gregtech.api.util.GTStructureUtility.ofHatchAdder;

import java.util.List;

import javax.annotation.Nonnull;

import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.alignment.IAlignmentLimits;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.alignment.enumerable.Flip;
import com.gtnewhorizon.structurelib.alignment.enumerable.Rotation;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.xyp.gtneverreset.common.machine.hatch.ParameterModuleHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipHooks;

import gregtech.api.casing.Casings;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.interfaces.ITexture;
import gregtech.api.interfaces.tileentity.ICasingTextureProvider;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.api.util.OverclockCalculator;

public abstract class UhvFactoryBase<T extends UhvFactoryBase<T>> extends CrossRecipeMultiblockBase<T>
    implements ISurvivalConstructable, ICasingTextureProvider {

    protected static final Casings CASING = Casings.AdvancedIridiumPlatedMachineCasing;
    private static final int BASE_THREADS = 256;
    private static final int THREADS_PER_TIER = 32;
    private static final double BASE_SPEED = 8.0;
    private static final double SPEED_PER_TIER = 2.0;
    private static final double BASE_EUT = 0.25;
    private static final double EUT_PER_TIER = 0.9;

    protected static <M extends UhvFactoryBase<M>> IStructureElement<M> factoryPort(Class<M> type) {
        return factoryPort(type, CASING.getTextureId(), CASING.asElement());
    }

    protected static <M extends UhvFactoryBase<M>> IStructureElement<M> factoryPort(Class<M> type, int texture,
        IStructureElement<M> casing) {
        return ofChain(
            StructureTooltipHooks.describeAsHatch(
                ofHatchAdder(M::addParameterModuleToMachineList, texture, 1),
                ParameterModuleHatch.NAME_KEY),
            buildHatchAdder(type)
                .atLeast(InputBus, InputHatch, OutputBus, OutputHatch, Energy.or(ExoticEnergy), Maintenance)
                .casingIndex(texture)
                .hint(1)
                .buildAndChain(casing));
    }

    protected UhvFactoryBase(int id, String name, String regionalName) {
        super(id, name, regionalName);
    }

    protected UhvFactoryBase(String name) {
        super(name);
    }

    @Override
    protected void checkMachineHatches(List<StructureError> errors) {
        checkHatchMin(errors, InputBus.or(InputHatch), 1);
        checkHatchMin(errors, OutputBus.or(OutputHatch), 1);
        checkHatchMin(errors, Energy.or(ExoticEnergy), 1);
        checkHatchRange(errors, Maintenance, shouldCheckMaintenance() ? 1 : 0, 1);
    }

    @Override
    protected RecipeThreadProcessingLogic createRecipeThreadProcessingLogic() {
        return new FactoryProcessingLogic(this);
    }

    @Override
    public ITexture getCasingTexture() {
        return CASING.getCasingTexture();
    }

    @Override
    public List<TieredPart> getTooltipTieredParts() {
        return List.of(TieredPart.VOLTAGE);
    }

    @Override
    public TierRange getTooltipTierRange(TieredPart part) {
        return part == TieredPart.VOLTAGE ? new TierRange(VoltageIndex.UHV, VoltageIndex.MAX)
            : super.getTooltipTierRange(part);
    }

    @Override
    protected IAlignmentLimits getInitialAlignmentLimits() {
        return (direction, rotation, flip) -> direction != ForgeDirection.UNKNOWN && direction.offsetY == 0
            && rotation == Rotation.NORMAL
            && flip == Flip.NONE;
    }

    @Override
    protected boolean hasPerfectOverclock() {
        return true;
    }

    @Override
    public int getMaxRecipeThreads() {
        return BASE_THREADS + THREADS_PER_TIER * voltageUpgrades();
    }

    @Override
    protected double getBaseSpeedMultiplier() {
        return BASE_SPEED + SPEED_PER_TIER * voltageUpgrades();
    }

    @Override
    protected double getBaseEUtMultiplier() {
        return BASE_EUT * Math.pow(EUT_PER_TIER, voltageUpgrades());
    }

    protected final int voltageUpgrades() {
        return Math.max(0, Math.min(VoltageIndex.MAX, GTUtility.getTier(getMaxInputVoltage())) - VoltageIndex.UHV);
    }

    protected static class FactoryProcessingLogic extends CrossRecipeProcessingLogic {

        protected FactoryProcessingLogic(UhvFactoryBase<?> controller) {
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
