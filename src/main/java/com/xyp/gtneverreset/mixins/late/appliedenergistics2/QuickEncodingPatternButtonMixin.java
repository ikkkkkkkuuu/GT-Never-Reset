package com.xyp.gtneverreset.mixins.late.appliedenergistics2;

import net.minecraft.client.Minecraft;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.client.gui.QuickEncodingTerminalGui;

import appeng.client.gui.implementations.GuiPatternTerm;
import appeng.client.gui.widgets.GuiImgButton;

@Mixin(value = GuiPatternTerm.class, remap = false)
public abstract class QuickEncodingPatternButtonMixin {

    @WrapOperation(
        method = "mouseClicked",
        remap = true,
        at = @At(
            value = "INVOKE",
            target = "Lappeng/client/gui/widgets/GuiImgButton;mousePressed(Lnet/minecraft/client/Minecraft;II)Z"))
    private boolean pressScaledPatternButton(GuiImgButton button, Minecraft minecraft, int mouseX, int mouseY,
        Operation<Boolean> original) {
        if ((Object) this instanceof QuickEncodingTerminalGui terminal) {
            return terminal.isPanelButtonPressed(button, mouseX, mouseY);
        }
        return original.call(button, minecraft, mouseX, mouseY);
    }
}
