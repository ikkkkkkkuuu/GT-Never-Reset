package com.xyp.gtneverreset.compat.nei;

import java.util.Collections;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.screen.ModularContainer;
import com.xyp.gtneverreset.common.block.blocks.BlockLineModule;
import com.xyp.gtneverreset.common.crafting.line.LineRecipe;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.ProductionLineGui.Session;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.loader.BlockLoader;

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
            if (target != null && button.handlerRef.handler instanceof GTNEIDefaultHandler handler) {
                event.buttonList.set(i, new StepButton(button, handler, target));
            }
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
        private final int module;
        private final int level;

        private StepButton(GuiOverlayButton original, GTNEIDefaultHandler handler, Session editor) {
            super(original.firstGui, original.handlerRef, original.xPosition, original.yPosition);
            this.editor = editor;
            pool = PatternRecipeMap.nameForImport(handler.getRecipeMap());
            module = LineRecipe.group(pool);
            int index = handlerRef.recipeIndex;
            if (module >= 0 && index >= 0
                && index < handler.arecipes.size()
                && handler.arecipes.get(index) instanceof GTNEIDefaultHandler.CachedDefaultRecipe cached
                && LineRecipe.supported(cached.mRecipe)) {
                id = LineRecipe.key(cached.mRecipe);
                level = LineRecipe.moduleLevel(cached.mRecipe);
            } else {
                id = null;
                level = 0;
            }
            refreshEnabled();
        }

        private void refreshEnabled() {
            enabled = canFillCraftingGrid = id != null && editor.editing();
        }

        @Override
        public boolean canFillCraftingGrid() {
            refreshEnabled();
            return enabled;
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
            refreshEnabled();
            if (id == null) {
                // #tr gtnr.line.nei.unsupported
                // # This recipe or its special requirements are not supported.
                // # zh_CN 不支持此配方或其特殊加工条件
                tooltip.add(EnumChatFormatting.RED + StatCollector.translateToLocal("gtnr.line.nei.unsupported"));
                return tooltip;
            }
            if (editor.isInvalid()) {
                // #tr gtnr.line.nei.invalid
                // # Current line is invalid. Clear it on the final recipe tab first.
                // # zh_CN 当前方案已失效，请先在最终配方页清除。
                tooltip.add(EnumChatFormatting.RED + StatCollector.translateToLocal("gtnr.line.nei.invalid"));
            } else if (editor.isLocked()) {
                // #tr gtnr.line.nei.locked
                // # Line %s is locked. Unlock it before importing steps.
                // # zh_CN 方案 %s 已锁定，请先解锁再导入工序。
                tooltip.add(
                    EnumChatFormatting.YELLOW
                        + StatCollector.translateToLocalFormatted("gtnr.line.nei.locked", editor.currentSlot() + 1));
            } else if (editor.atStepLimit()) {
                // #tr gtnr.line.nei.limit
                // # Step limit reached for the installed core.
                // # zh_CN 已达到当前核心的工序上限。
                tooltip.add(EnumChatFormatting.RED + StatCollector.translateToLocal("gtnr.line.nei.limit"));
            } else {
                // #tr gtnr.line.nei.add
                // # Append to line %s (Shift-click to keep NEI open)
                // # zh_CN 追加到方案 %s（Shift + 点击保持 NEI 连续添加）
                tooltip.add(StatCollector.translateToLocalFormatted("gtnr.line.nei.add", editor.currentSlot() + 1));
            }
            String moduleName = new ItemStack(BlockLoader.lineModule, 1, BlockLineModule.moduleMeta(module, level))
                .getDisplayName();
            boolean ready = editor.hasCoreFor(module) && editor.hasModuleFor(module, level);
            // #tr gtnr.line.nei.module
            // # Module: %s
            // # zh_CN 需要模块：%s
            tooltip.add(
                (ready ? EnumChatFormatting.GREEN : EnumChatFormatting.GOLD)
                    + StatCollector.translateToLocalFormatted("gtnr.line.nei.module", moduleName));
            return tooltip;
        }

        @Override
        public void mouseReleased(int x, int y) {
            if (id == null || session(firstGui) != editor || !editor.editing()) return;
            boolean keepOpen = GuiScreen.isShiftKeyDown();
            if (!keepOpen) {
                Minecraft.getMinecraft()
                    .displayGuiScreen(firstGui);
                editor.openStepsTab();
            }
            if (session(firstGui) == editor) editor.add(pool, id);
        }
    }
}
