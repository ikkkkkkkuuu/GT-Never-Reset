package com.xyp.gtneverreset.mixins.late.gregtech;

import java.util.ArrayList;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import com.xyp.gtneverreset.common.me.PatternRecipeRouting;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.RecipeMap;
import gregtech.common.tileentities.machines.IDualInputHatch;

/** Only persistent mode changes should notify pattern assemblies and request another recipe check. */
@Mixin(value = MTEMultiBlockBase.class, remap = false)
public abstract class PatternAssemblyControllerNameMixin {

    @Shadow
    public ArrayList<IDualInputHatch> mDualInputHatches;

    @Shadow
    public abstract RecipeMap<?> getRecipeMap();

    @Inject(
        method = { "addToMachineList", "addInputBusToMachineList", "addInputHatchToMachineList" },
        at = @At("RETURN"))
    private void gtneverreset$captureRecipeMap(IGregTechTileEntity tile, int casingIndex,
        CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || tile == null) return;
        if (tile.getMetaTileEntity() instanceof SuperMTEHatchCraftingInputME hatch) {
            gtneverreset$updateRecipeMap(hatch);
        }
    }

    @WrapOperation(
        method = "setMachineMode",
        at = @At(
            value = "INVOKE",
            target = "Lgregtech/api/metatileentity/implementations/MTEMultiBlockBase;scheduleRecipeCheckImmediate()V"),
        require = 0)
    private void gtnr$scheduleModeChange(MTEMultiBlockBase controller, Operation<Void> original) {
        if (!PatternRecipeRouting.isSwitchingMode(controller)) original.call(controller);
    }

    @Inject(method = "setMachineMode", at = @At("TAIL"))
    private void gtneverreset$refreshRecipeMap(int index, CallbackInfo ci) {
        if (PatternRecipeRouting.isSwitchingMode((MTEMultiBlockBase) (Object) this)) return;
        for (IDualInputHatch hatch : mDualInputHatches) {
            if (hatch instanceof SuperMTEHatchCraftingInputME assembly) {
                gtneverreset$updateRecipeMap(assembly);
            }
        }
    }

    @Unique
    private void gtneverreset$updateRecipeMap(SuperMTEHatchCraftingInputME hatch) {
        hatch.setControllerRecipeMap(getRecipeMap());
    }
}
