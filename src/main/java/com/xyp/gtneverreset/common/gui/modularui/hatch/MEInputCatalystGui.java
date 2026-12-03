package com.xyp.gtneverreset.common.gui.modularui.hatch;

import static gregtech.api.modularui2.GTGuis.createPopUpPanel;

import com.cleanroommc.modularui.api.IPanelHandler;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.item.IItemHandler;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widgets.ButtonWidget;

import gregtech.api.modularui2.GTGuiTextures;
import gregtech.common.modularui2.widget.builder.ItemSlotGridBuilder;

final class MEInputCatalystGui {

    private MEInputCatalystGui() {}

    static ButtonWidget<?> createButton(PanelSyncManager syncManager, IItemHandler inventory, String name) {
        String panelName = name + "Catalysts";
        IPanelHandler panel = syncManager
            .syncedPanel(panelName, true, (manager, handler) -> createPanel(manager, inventory, name, panelName));
        return new ButtonWidget<>().name(panelName + "Button")
            .size(18)
            .overlay(GTGuiTextures.OVERLAY_BUTTON_PLUS_LARGE)
            // #tr gtnr.gui.me_input.catalysts
            // # Catalyst slots (items are retained during recipes)
            // # zh_CN 催化剂槽（配方运行时保留物品）
            .addTooltipLine(IKey.lang("gtnr.gui.me_input.catalysts"))
            .onMousePressed(mouseButton -> {
                panel.openPanel();
                return true;
            });
    }

    private static ModularPanel createPanel(PanelSyncManager syncManager, IItemHandler inventory, String name,
        String panelName) {
        return createPopUpPanel(panelName).size(68, 76)
            .bottomRelOffset(0.5f, 52)
            .child(
                new ItemSlotGridBuilder(inventory, syncManager).size(3)
                    .slotGroupKey(name + "CatalystInventory")
                    .build()
                    .name(name + "CatalystSlots")
                    .marginTop(16)
                    .horizontalCenter());
    }
}
