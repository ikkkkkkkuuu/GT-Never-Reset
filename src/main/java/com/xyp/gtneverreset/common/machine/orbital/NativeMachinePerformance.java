package com.xyp.gtneverreset.common.machine.orbital;

import java.lang.reflect.Field;
import java.util.function.Supplier;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.api.machine.MultiblockTooltipSource.TooltipStats;
import com.xyp.gtneverreset.common.machine.tooltip.StructureTooltipReader;
import com.xyp.gtneverreset.mixins.late.gregtech.MultiblockProcessingAccessor;

import goodgenerator.blocks.tileEntity.MTEFuelRefineFactoryLegacy;
import goodgenerator.blocks.tileEntity.MTENeutronActivator;
import goodgenerator.blocks.tileEntity.MTEPreciseAssembler;
import goodgenerator.blocks.tileEntity.base.MTELargeFusionComputer;
import gregtech.api.GregTechAPI;
import gregtech.api.interfaces.ITexture;
import gregtech.api.logic.ProcessingLogic;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachineWithRecipe;
import gregtech.api.metatileentity.implementations.MTEEnhancedMultiBlockBase;
import gregtech.api.metatileentity.implementations.MTEHatchEnergy;
import gregtech.api.util.GTUtility;
import gregtech.common.misc.GTStructureChannels;
import gregtech.common.tileentities.machines.multi.MTEAbstractMultiFurnace;
import gregtech.common.tileentities.machines.multi.MTENaquadahFuelRefinery;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.chemplant.MTEChemicalPlant;

/** Sample the ordinary GT processing parameters without attaching a controller to the world or executing a recipe. */
final class NativeMachinePerformance {

    private static final TooltipStats DEFAULT = new TooltipStats(1, 1, 1, false);
    private static final Field SINGLE_EUT = field(MTEBasicMachineWithRecipe.class, "mMachineEUtMultiplier");
    private static final Field PARALLELS = field(ProcessingLogic.class, "maxParallel");
    private static final Field PARALLEL_SUPPLIER = field(ProcessingLogic.class, "maxParallelSupplier");
    private static final Field DURATION = field(ProcessingLogic.class, "speedBoost");
    private static final Field DURATION_SUPPLIER = field(ProcessingLogic.class, "speedBoostSupplier");
    private static final Field ENERGY = field(ProcessingLogic.class, "euModifier");
    private static final Field ENERGY_SUPPLIER = field(ProcessingLogic.class, "euModSupplier");
    private static final Field TIME_REDUCTION = field(ProcessingLogic.class, "overClockTimeReduction");
    private static final Field POWER_INCREASE = field(ProcessingLogic.class, "overClockPowerIncrease");

    private NativeMachinePerformance() {}

    static TooltipStats read(MachinePackage machine, long voltage) {
        if (voltage <= 0) return DEFAULT;
        var prototype = GregTechAPI.METATILEENTITIES[machine.machineId()];
        try {
            if (prototype instanceof MTEBasicMachineWithRecipe basic && SINGLE_EUT != null) {
                return new TooltipStats(1, 1, Math.max(1, SINGLE_EUT.getInt(basic)), false);
            }
            // These controllers set their modifiers only after a structure scan or a successful recipe match.
            if (prototype instanceof MTELargeFusionComputer reactor)
                return new TooltipStats(reactor.getMaxPara() * reactor.extraPara(0), 1, 1, false);
            if (prototype instanceof MTEPreciseAssembler)
                return new TooltipStats(1 << (4 + machine.processingTier()), 2, 1, false);
            if (prototype instanceof MTEFuelRefineFactoryLegacy) return new TooltipStats(1, 1, 1, true);
            if (prototype instanceof MTENaquadahFuelRefinery)
                return new TooltipStats(4 * Math.max(1, machine.processingTier()), 1, 1, true);
            if (prototype instanceof MTENeutronActivator) return new TooltipStats(
                1,
                1 / Math.pow(0.9, Math.max(0, machine.channelValue(GTStructureChannels.STRUCTURE_HEIGHT.get()) - 4)),
                1,
                false);
            if (prototype instanceof MTEChemicalPlant) {
                int pipeTier = Math.min(machine.channelValue(GTStructureChannels.PIPE_CASING.get()), 4);
                int coilTier = Math.max(
                    0,
                    machine.coil()
                        .getTier());
                return new TooltipStats(2 * pipeTier, (1 + coilTier) / 2D, 1, false);
            }
            if (!(prototype instanceof MTEEnhancedMultiBlockBase<?>multi)) return DEFAULT;
            var probe = StructureTooltipReader.detachedCopy(multi);
            if (probe.mEnergyHatches == multi.mEnergyHatches || !probe.mEnergyHatches.isEmpty()) return DEFAULT;
            // getTrueParallel suppliers query the controller's hatch list, even for a detached machine.
            var hatch = new MTEHatchEnergy(
                "gtnr.orbital.probe",
                GTUtility.getTier(voltage),
                new String[0],
                new ITexture[0][][]) {

                @Override
                public long maxEUInput() {
                    return voltage;
                }
            };
            hatch.setBaseMetaTileEntity(new BaseMetaTileEntity());
            probe.mEnergyHatches.add(hatch);
            if (probe instanceof MTEAbstractMultiFurnace<?>furnace) furnace.setCoilLevel(machine.coil());
            var logic = ((MultiblockProcessingAccessor) probe).gtnr$getProcessingLogic();
            if (logic == null) return DEFAULT;
            int parallels = parameter(logic, PARALLELS, PARALLEL_SUPPLIER).intValue();
            // ProcessingLogic stores a duration factor, whereas TooltipStats describes throughput.
            double speed = 1D / parameter(logic, DURATION, DURATION_SUPPLIER).doubleValue();
            double energy = parameter(logic, ENERGY, ENERGY_SUPPLIER).doubleValue();
            if (parallels < 1 || !Double.isFinite(speed) || speed <= 0 || !Double.isFinite(energy) || energy <= 0)
                return DEFAULT;
            boolean perfect = TIME_REDUCTION != null && POWER_INCREASE != null
                && TIME_REDUCTION.getDouble(logic) == 4
                && POWER_INCREASE.getDouble(logic) == 4;
            return new TooltipStats(parallels, speed, energy, perfect);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError failure) {
            GTNeverReset.LOG
                .debug("cannot sample native orbital machine {}: {}", machine.machineId(), failure.toString());
            return DEFAULT;
        }
    }

    private static Number parameter(ProcessingLogic logic, Field value, Field supplier) throws IllegalAccessException {
        if (supplier != null && supplier.get(logic) instanceof Supplier<?>dynamic) return (Number) dynamic.get();
        return value == null ? 1 : (Number) value.get(logic);
    }

    private static Field field(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }
}
