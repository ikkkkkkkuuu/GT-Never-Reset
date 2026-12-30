package com.xyp.gtneverreset.mixins.late.appliedenergistics2.fluid;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.client.terminal.FluidPatternDisplay;

import appeng.api.storage.data.IAEStack;
import appeng.client.gui.AEBaseGui;
import appeng.client.gui.slots.VirtualMESlot;

@Mixin(value = AEBaseGui.class, remap = false)
public abstract class FluidPatternTooltipMixin {

    @WrapOperation(
        method = { "handleItemTooltip", "getHoveredStack" },
        at = @At(
            value = "INVOKE",
            target = "Lappeng/client/gui/slots/VirtualMESlot;getAEStack()Lappeng/api/storage/data/IAEStack;"))
    private IAEStack<?> gtnr$hoverFluid(VirtualMESlot slot, Operation<IAEStack<?>> original) {
        return FluidPatternDisplay.ingredient(slot, original.call(slot));
    }
}
