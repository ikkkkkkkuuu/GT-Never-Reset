package com.xyp.gtneverreset.mixins.late.gregtech;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.xyp.gtneverreset.common.machine.hatch.MEOutputAssembly;

import gregtech.api.interfaces.metatileentity.IMetaTileEntity;
import gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.base.GTPPMultiBlockBase;

@Mixin(value = GTPPMultiBlockBase.class, remap = false)
public abstract class MEOutputAssemblyGTPPMixin {

    // GT++ registers the bus without calling the GT base adder. Keep the watcher on the real assembly.
    @Inject(method = "addToMachineList(Lgregtech/api/interfaces/metatileentity/IMetaTileEntity;I)Z", at = @At("RETURN"))
    private void gtneverreset$registerAssemblyFluidOutput(IMetaTileEntity mte, int casing,
        CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || !(mte instanceof MEOutputAssembly assembly)) return;
        GTPPMultiBlockBase<?> controller = (GTPPMultiBlockBase<?>) (Object) this;
        var output = assembly.getFluidOutput();
        if (controller.addToMachineListInternal(controller.mOutputHatches, output, casing)) {
            output.updateCraftingIcon(controller.getMachineCraftingIcon(), controller.getBaseMetaTileEntity());
        }
    }
}
