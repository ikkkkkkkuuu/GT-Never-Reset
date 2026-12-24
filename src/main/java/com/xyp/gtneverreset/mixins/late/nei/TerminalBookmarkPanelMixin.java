package com.xyp.gtneverreset.mixins.late.nei;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.xyp.gtneverreset.compat.nei.TerminalBookmarkHandler;

import codechicken.nei.BookmarkPanel;
import codechicken.nei.api.IBookmarkContainerHandler;
import codechicken.nei.recipe.chain.RecipeChainMath;

@Mixin(value = BookmarkPanel.class, remap = false)
public abstract class TerminalBookmarkPanelMixin {

    // NEI's inventory callback receives only the GUI. Keep the recipe keys local to this one pull.
    @ModifyExpressionValue(
        method = "pullBookmarkItems(Lcodechicken/nei/recipe/chain/RecipeChainMath;Z)Z",
        at = @At(
            value = "INVOKE",
            target = "Lcodechicken/nei/BookmarkContainerInfo;getBookmarkContainerHandler(Lnet/minecraft/client/gui/inventory/GuiContainer;)Lcodechicken/nei/api/IBookmarkContainerHandler;"),
        require = 1)
    private IBookmarkContainerHandler gtnr$scopeBookmarkPull(IBookmarkContainerHandler handler, RecipeChainMath chain,
        boolean shift) {
        return handler instanceof TerminalBookmarkHandler ? new TerminalBookmarkHandler(chain) : handler;
    }
}
