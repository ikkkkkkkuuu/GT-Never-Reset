package com.xyp.gtneverreset.mixins.late.gregtech;

import java.util.List;

import net.minecraftforge.fluids.FluidStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import com.xyp.gtneverreset.common.me.PatternMEOutput;

import gregtech.api.interfaces.IOutputHatch;
import gregtech.api.util.FluidEjectionHelper;
import gregtech.api.util.VoidProtectionHelper;

@Mixin(value = VoidProtectionHelper.class, remap = false)
public abstract class PatternMEFluidVoidProtectionMixin {

    @ModifyExpressionValue(
        method = "calculateMaxFluidParallels",
        at = @At(
            value = "INVOKE",
            target = "Lgregtech/api/interfaces/tileentity/IVoidable;getOutputHatches([Lnet/minecraftforge/fluids/FluidStack;)Ljava/util/List;"))
    private List<IOutputHatch> gtneverreset$captureFluidRoutes(List<IOutputHatch> hatches,
        @Share("gtnr$fluidRoutes") LocalRef<List<IOutputHatch>> routes) {
        routes.set(hatches);
        return hatches;
    }

    @WrapOperation(
        method = "calculateMaxFluidParallels",
        at = @At(value = "INVOKE", target = "Lgregtech/api/util/FluidEjectionHelper;ejectFluids(Ljava/util/List;I)I"))
    private int gtneverreset$checkPatternFluidCapacity(FluidEjectionHelper helper, List<FluidStack> outputs,
        int parallels, Operation<Integer> original, @Share("gtnr$fluidRoutes") LocalRef<List<IOutputHatch>> routes) {
        if (parallels > 0 && !outputs.isEmpty()) {
            long space = 0;
            for (IOutputHatch hatch : routes.get()) {
                space = Math.max(space, PatternMEOutput.getFluidOutputSpace(hatch));
            }
            if (space > 0) {
                // GT has already adjusted these outputs to their worst-case amount per parallel.
                long perParallelBudget = space / parallels;
                for (FluidStack output : outputs) {
                    if (output.amount <= 0) continue;
                    perParallelBudget -= output.amount;
                    if (perParallelBudget < 0) return original.call(helper, outputs, parallels);
                }
                return parallels;
            }
        }
        return original.call(helper, outputs, parallels);
    }
}
