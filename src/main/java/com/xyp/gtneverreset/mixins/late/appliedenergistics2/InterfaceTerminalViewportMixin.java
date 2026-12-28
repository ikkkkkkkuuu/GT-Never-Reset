package com.xyp.gtneverreset.mixins.late.appliedenergistics2;

import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.client.gui.QuickEncodingTerminalGui.InterfacePatternRows;
import com.xyp.gtneverreset.client.gui.QuickEncodingTerminalGui.InterfaceRowFilter;
import com.xyp.gtneverreset.client.gui.QuickEncodingTerminalGui.InterfaceViewport;

import appeng.client.gui.implementations.GuiInterfaceTerminal;
import appeng.container.implementations.ContainerInterfaceTerminal;
import appeng.tile.inventory.AppEngInternalInventory;

@Mixin(value = GuiInterfaceTerminal.class, remap = false)
public abstract class InterfaceTerminalViewportMixin {

    @Shadow
    private int viewHeight;

    @Inject(method = "drawEntry", at = @At("HEAD"), require = 1)
    private void trackVisibleEntry(@Coerce Object entry, int viewY, int titleBottom, int mouseX, int mouseY,
        CallbackInfoReturnable<Integer> cir) {
        if ((Object) this instanceof InterfaceViewport viewport) viewport.gtnr$recordVisibleEntry(entry);
    }

    // The embedded panel shares the outer terminal's window and inventory layout.
    @WrapOperation(
        method = { "updateLayout", "drawBG" },
        at = @At(
            value = "INVOKE",
            target = "Lappeng/container/implementations/ContainerInterfaceTerminal;getToolboxSize()I"),
        require = 0)
    private int toolboxSize(ContainerInterfaceTerminal container, Operation<Integer> original) {
        return (Object) this instanceof InterfaceRowFilter ? 0 : original.call(container);
    }

    @ModifyExpressionValue(
        method = "drawEntry",
        at = @At(
            value = "FIELD",
            target = "Lappeng/client/gui/implementations/GuiInterfaceTerminal$InterfaceTerminalEntry;hasUpgrades:Z"),
        require = 0)
    private boolean supportsInlineUpgrades(boolean hasUpgrades) {
        return hasUpgrades && !((Object) this instanceof InterfaceRowFilter);
    }

    @WrapOperation(
        method = "drawViewport",
        at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL11;glScissor(IIII)V"),
        require = 1)
    private void applyViewportScissor(int x, int y, int width, int height, Operation<Void> original) {
        if ((Object) this instanceof InterfaceViewport viewport && viewport.gtnr$applyViewportScissor(viewHeight)) {
            return;
        }
        original.call(x, y, width, height);
    }

    @WrapOperation(
        method = "drawEntry",
        at = @At(
            value = "INVOKE",
            target = "Lappeng/tile/inventory/AppEngInternalInventory;getStackInSlot(I)Lnet/minecraft/item/ItemStack;",
            remap = true),
        require = 1)
    private ItemStack skipOffscreenPattern(AppEngInternalInventory inventory, int slot, Operation<ItemStack> original,
        @Coerce Object entry, int viewY, int titleBottom, int mouseX, int mouseY) {
        if (!((Object) this instanceof InterfaceRowFilter)) return original.call(inventory, slot);
        int rowSize = ((InterfaceEntryViewportAccessor) entry).getRowSize();
        int visibleSlot = ((InterfacePatternRows) entry).gtneverreset$getVisibleSlot(slot);
        if (visibleSlot < 0 || rowSize > 0 && viewY + visibleSlot / rowSize * 18 >= viewHeight) return null;
        return original.call(inventory, slot);
    }
}
