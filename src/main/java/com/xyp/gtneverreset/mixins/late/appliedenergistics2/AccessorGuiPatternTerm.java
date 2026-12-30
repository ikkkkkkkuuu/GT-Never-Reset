package com.xyp.gtneverreset.mixins.late.appliedenergistics2;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import appeng.client.gui.implementations.GuiPatternTerm;

@Mixin(value = GuiPatternTerm.class, remap = false)
public interface AccessorGuiPatternTerm {

    @Accessor("craftingMode")
    void gtnr$setCraftingMode(boolean crafting);

    @Invoker("updateButtonVisibility")
    void gtnr$updateButtonVisibility();
}
