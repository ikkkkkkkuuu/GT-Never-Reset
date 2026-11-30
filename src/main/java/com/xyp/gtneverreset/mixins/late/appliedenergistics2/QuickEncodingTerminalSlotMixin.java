package com.xyp.gtneverreset.mixins.late.appliedenergistics2;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.client.gui.QuickEncodingTerminalGui;

import appeng.client.gui.AEBaseGui;
import appeng.client.gui.slots.VirtualMESlot;

@Mixin(value = AEBaseGui.class, remap = false)
public abstract class QuickEncodingTerminalSlotMixin {

    @Shadow
    private VirtualMESlot hoveredVirtualSlot;

    @WrapOperation(
        method = "drawVirtualSlots",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/client/gui/slots/VirtualMESlot;drawStackAndOverlay(Lnet/minecraft/client/Minecraft;II)Z"))
    private boolean drawScaledVirtualSlot(VirtualMESlot slot, Minecraft minecraft, int mouseX, int mouseY,
        Operation<Boolean> original) {
        if ((Object) this instanceof QuickEncodingTerminalGui terminal) {
            return terminal.drawPanelVirtualSlot(slot, minecraft, mouseX, mouseY);
        }
        return original.call(slot, minecraft, mouseX, mouseY);
    }

    @Inject(method = "mouseClickMove", remap = true, at = @At("HEAD"))
    private void clearPreviousVirtualSlot(int mouseX, int mouseY, int button, long timeSinceLastClick,
        CallbackInfo ci) {
        if ((Object) this instanceof QuickEncodingTerminalGui) this.hoveredVirtualSlot = null;
    }

    @WrapOperation(
        method = "mouseClickMove",
        remap = true,
        at = @At(value = "INVOKE", target = "Lappeng/client/gui/slots/VirtualMESlot;isHovered(II)Z", remap = false))
    private boolean hitsScaledVirtualSlot(VirtualMESlot slot, int mouseX, int mouseY, Operation<Boolean> original) {
        if ((Object) this instanceof QuickEncodingTerminalGui terminal) {
            return terminal.isPanelVirtualSlotHovered(slot, mouseX, mouseY);
        }
        return original.call(slot, mouseX, mouseY);
    }
}
