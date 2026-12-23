package com.xyp.gtneverreset.common.gui.modularui;

import java.util.function.Supplier;

import net.minecraft.item.ItemStack;

import com.cleanroommc.modularui.screen.RichTooltip;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;

import gregtech.common.modularui2.widget.SlotLikeButtonWidget;

/** Displays the same item tooltip as a ModularUI slot without adding an inventory slot. */
public class MoldSlotButton extends SlotLikeButtonWidget {

    public MoldSlotButton(ItemStack mold) {
        super(mold);
        enableItemTooltip();
    }

    public MoldSlotButton(Supplier<ItemStack> mold) {
        super(mold);
        enableItemTooltip();
    }

    private void enableItemTooltip() {
        tooltip().setAutoUpdate(true)
            .tooltipBuilder(tooltip -> {
                ItemStack mold = getStackForRecipeViewer();
                if (mold != null && mold.getItem() != null) tooltip.addFromItem(mold);
            });
    }

    @Override
    public void drawForeground(ModularGuiContext context) {
        RichTooltip tooltip = getTooltip();
        if (tooltip != null && isHoveringFor(tooltip.getShowUpTimer()) && !context.hasDraggable()) {
            context.queueForegroundRender(() -> tooltip.draw(context, getStackForRecipeViewer()));
        }
    }
}
