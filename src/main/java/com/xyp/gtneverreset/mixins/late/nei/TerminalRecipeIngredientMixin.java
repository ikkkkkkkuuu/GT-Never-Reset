package com.xyp.gtneverreset.mixins.late.nei;

import net.minecraft.client.Minecraft;

import org.lwjgl.opengl.GL11;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyp.gtneverreset.compat.nei.TerminalNeiCrafting;

import appeng.api.storage.data.IAEStack;
import appeng.client.gui.implementations.GuiMEMonitorable;
import codechicken.nei.PositionedStack;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.widget.RecipeWidget;

@Mixin(value = RecipeWidget.class, remap = false)
public abstract class TerminalRecipeIngredientMixin {

    @Inject(method = "drawItem", at = @At("RETURN"))
    private void gtnr$drawPatternBadge(PositionedStack slot, int mouseX, int mouseY, int yShift, boolean ingredient,
        CallbackInfo callback) {
        Minecraft mc = Minecraft.getMinecraft();
        if (!ingredient || !(mc.currentScreen instanceof GuiRecipe<?>recipe)
            || !(recipe.getFirstScreen() instanceof GuiMEMonitorable terminal)) return;

        IAEStack<?> badge = TerminalNeiCrafting.createPatternBadgeStack(slot.item);
        if (!TerminalNeiCrafting.isCraftable(terminal, badge)) return;

        // NEI centers each 16-pixel item within its ingredient slot.
        int x = slot.relx + (slot.width - 16) / 2;
        int y = slot.rely + (slot.height - 16) / 2;
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT
                | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_TEXTURE_BIT);
        GL11.glPushMatrix();
        try {
            badge.drawOverlayInGui(mc, x, y, false, false, true, true);
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }
}
