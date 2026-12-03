package com.xyp.gtneverreset.mixins.late.gregtech;

import java.util.ArrayList;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.xyp.gtneverreset.common.machine.hatch.SuperRequestableMEInputAssembly;
import com.xyp.gtneverreset.common.machine.hatch.SuperRequestableMEInputHatch;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;

@Mixin(value = MTEMultiBlockBase.class, remap = false)
public abstract class MEInputAssemblyMultiblockMixin {

    @Shadow
    public ArrayList<MTEHatchInput> mInputHatches;

    @Shadow
    public ArrayList<MTEHatchInputBus> mInputBusses;

    @Shadow
    public abstract boolean addInputBusToMachineList(IGregTechTileEntity tile, int casing);

    @Shadow
    protected abstract void setHatchRecipeMap(MTEHatchInput hatch);

    @Inject(method = "addInputHatchToMachineList", at = @At("HEAD"), cancellable = true)
    private void gtneverreset$acceptAssemblyInFluidPosition(IGregTechTileEntity tile, int casing,
        CallbackInfoReturnable<Boolean> cir) {
        if (tile != null && tile.getMetaTileEntity() instanceof SuperRequestableMEInputAssembly assembly) {
            cir.setReturnValue(
                mInputHatches.contains(assembly.getFluidInput()) || addInputBusToMachineList(tile, casing));
        }
    }

    @Inject(method = { "addToMachineList", "addInputBusToMachineList" }, at = @At("HEAD"), cancellable = true)
    private void gtneverreset$keepOneAssemblyEntry(IGregTechTileEntity tile, int casing,
        CallbackInfoReturnable<Boolean> cir) {
        if (tile != null && tile.getMetaTileEntity() instanceof SuperRequestableMEInputAssembly assembly
            && mInputBusses.contains(assembly)) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = { "addToMachineList", "addInputBusToMachineList" }, at = @At("RETURN"))
    private void gtneverreset$registerAssemblyFluidInput(IGregTechTileEntity tile, int casing,
        CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || tile == null
            || !(tile.getMetaTileEntity() instanceof SuperRequestableMEInputAssembly assembly)) return;
        SuperRequestableMEInputHatch fluidInput = assembly.getFluidInput();
        if (mInputHatches.contains(fluidInput)) return;

        MTEMultiBlockBase controller = (MTEMultiBlockBase) (Object) this;
        fluidInput.updateTexture(casing);
        fluidInput.updateCraftingIcon(controller.getMachineCraftingIcon(), controller.getBaseMetaTileEntity());
        setHatchRecipeMap(fluidInput);
        controller.addIfSmartInput(fluidInput);
        mInputHatches.add(fluidInput);
    }

}
