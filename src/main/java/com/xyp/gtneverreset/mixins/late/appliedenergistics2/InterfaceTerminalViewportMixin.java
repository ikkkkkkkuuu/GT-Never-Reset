package com.xyp.gtneverreset.mixins.late.appliedenergistics2;

import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.client.gui.QuickEncodingTerminalGui.InterfacePatternRows;
import com.xyp.gtneverreset.client.gui.QuickEncodingTerminalGui.InterfaceRowFilter;
import com.xyp.gtneverreset.client.gui.QuickEncodingTerminalGui.InterfaceViewport;

import appeng.client.gui.implementations.GuiInterfaceTerminal;
import appeng.tile.inventory.AppEngInternalInventory;

@Mixin(value = GuiInterfaceTerminal.class, remap = false)
public abstract class InterfaceTerminalViewportMixin {

    @Shadow
    private int viewHeight;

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
