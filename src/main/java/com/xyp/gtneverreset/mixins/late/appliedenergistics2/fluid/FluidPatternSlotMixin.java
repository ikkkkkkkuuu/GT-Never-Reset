package com.xyp.gtneverreset.mixins.late.appliedenergistics2.fluid;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.client.terminal.FluidPatternDisplay;

import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEStack;
import appeng.client.gui.slots.VirtualMEPatternSlot;
import appeng.client.gui.slots.VirtualMESlot;

@Mixin(value = VirtualMESlot.class, remap = false)
public abstract class FluidPatternSlotMixin {

    @ModifyExpressionValue(
        method = { "drawStackAndOverlay", "drawNEIOverlay" },
        at = @At(
            value = "INVOKE",
            target = "Lappeng/client/gui/slots/VirtualMESlot;getAEStack()Lappeng/api/storage/data/IAEStack;"))
    private IAEStack<?> gtnr$drawFluid(IAEStack<?> actual) {
        return FluidPatternDisplay.ingredient((VirtualMESlot) (Object) this, actual);
    }

    @WrapOperation(
        method = "drawStackAndOverlay",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/api/storage/data/IAEStack;drawOverlayInGui(Lnet/minecraft/client/Minecraft;IIZZZZ)V"))
    private void gtnr$showVolume(IAEStack<?> stack, Minecraft mc, int x, int y, boolean amount, boolean always,
        boolean text, boolean icon, Operation<Void> draw) {
        draw.call(
            stack,
            mc,
            x,
            y,
            amount || (Object) this instanceof VirtualMEPatternSlot && stack instanceof IAEFluidStack,
            always,
            text,
            icon);
    }
}
