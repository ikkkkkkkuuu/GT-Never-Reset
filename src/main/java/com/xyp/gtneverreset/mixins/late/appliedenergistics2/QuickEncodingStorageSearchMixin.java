package com.xyp.gtneverreset.mixins.late.appliedenergistics2;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.client.gui.QuickEncodingTerminalGui;

import appeng.client.gui.implementations.GuiMEMonitorable;
import appeng.client.gui.widgets.MEGuiTextField;

@Mixin(value = GuiMEMonitorable.class, remap = false)
public abstract class QuickEncodingStorageSearchMixin {

    @WrapOperation(
        method = "mouseClicked",
        remap = true,
        at = @At(
            value = "INVOKE",
            target = "Lappeng/client/gui/widgets/MEGuiTextField;mouseClicked(III)V",
            remap = false))
    private void clickScaledStorageSearch(MEGuiTextField field, int mouseX, int mouseY, int button,
        Operation<Void> original) {
        if ((Object) this instanceof QuickEncodingTerminalGui terminal) {
            terminal.clickStorageSearch(field, mouseX, mouseY, button);
        } else {
            original.call(field, mouseX, mouseY, button);
        }
    }
}
