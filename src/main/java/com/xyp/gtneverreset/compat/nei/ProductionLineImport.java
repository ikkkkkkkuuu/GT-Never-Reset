package com.xyp.gtneverreset.compat.nei;

import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.screen.ModularContainer;
import com.xyp.gtneverreset.common.crafting.line.LineRecipe;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.ProductionLineGui.Session;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;

import codechicken.nei.recipe.GuiOverlayButton;
import codechicken.nei.recipe.GuiRecipeButton;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import gregtech.nei.GTNEIDefaultHandler;

public final class ProductionLineImport {

    @SubscribeEvent
    public void onButtons(GuiRecipeButton.UpdateRecipeButtonsEvent.Post event) {
        for (int i = 0; i < event.buttonList.size(); i++) {
            if (!(event.buttonList.get(i) instanceof GuiOverlayButton button)) continue;
            Session target = session(button.firstGui);
            if (target != null && target.editing() && button.handlerRef.handler instanceof GTNEIDefaultHandler handler)
                event.buttonList.set(i, new StepButton(button, handler, target));
        }
    }

    private static Session session(GuiContainer gui) {
        if (gui == null || !(gui.inventorySlots instanceof ModularContainer container) || container.isClientOnly())
            return null;
        return container.getSyncManager()
            .getMainPSM()
            .findSyncHandlerNullable("lineEditor", Session.class);
    }

    private static final class StepButton extends GuiOverlayButton {

        private final Session editor;
        private final String pool;
        private final String id;

        private StepButton(GuiOverlayButton original, GTNEIDefaultHandler handler, Session editor) {
            super(original.firstGui, original.handlerRef, original.xPosition, original.yPosition);
            this.editor = editor;
            pool = PatternRecipeMap.nameForImport(handler.getRecipeMap());
            int index = handlerRef.recipeIndex;
            id = LineRecipe.group(pool) >= 0 && index >= 0
                && index < handler.arecipes.size()
                && handler.arecipes.get(index) instanceof GTNEIDefaultHandler.CachedDefaultRecipe cached
                && LineRecipe.supported(cached.mRecipe) ? LineRecipe.key(cached.mRecipe) : null;
            enabled = canFillCraftingGrid = id != null;
        }

        @Override
        public boolean canFillCraftingGrid() {
            return id != null;
        }

        @Override
        public boolean hasOverlay() {
            return canFillCraftingGrid();
        }

        @Override
        public void setRequireShiftForOverlayRecipe(boolean require) {
            super.setRequireShiftForOverlayRecipe(false);
        }

        @Override
        protected List<ItemOverlayState> ingredientsOverlay() {
            return Collections.emptyList();
        }

        @Override
        public List<String> handleTooltip(List<String> tooltip) {
            // #tr gtnr.line.nei.add
            // # Append this step to the production line
            // # zh_CN 追加到当前产线
            // #tr gtnr.line.nei.unsupported
            // # This recipe or its special requirements are not supported.
            // # zh_CN 不支持此配方或其特殊加工条件
            tooltip.add(StatCollector.translateToLocal(id == null ? "gtnr.line.nei.unsupported" : "gtnr.line.nei.add"));
            return tooltip;
        }

        @Override
        public void mouseReleased(int x, int y) {
            if (id == null || session(firstGui) != editor || !editor.editing()) return;
            Minecraft.getMinecraft()
                .displayGuiScreen(firstGui);
            if (session(firstGui) == editor) editor.add(pool, id);
        }
    }
}
