package com.xyp.gtneverreset.common.gui.modularui.hatch;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.drawable.ItemDrawable;
import com.cleanroommc.modularui.drawable.TabTexture;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.PageButton;
import com.cleanroommc.modularui.widgets.PagedWidget;
import com.xyp.gtneverreset.common.machine.hatch.SuperRequestableMEInputAssembly;
import com.xyp.gtneverreset.common.machine.hatch.SuperRequestableMEInputHatch;

import gregtech.api.enums.ItemList;

public final class SuperRequestableMEInputAssemblyGui extends SuperAdvancedMEInputBusGui {

    private static final TabTexture RIGHT_TAB = GuiTextures.TAB_RIGHT;
    private static final IDrawable ACTIVE_TAB = panelTinted(RIGHT_TAB.getStart(true));
    private static final IDrawable INACTIVE_TAB = panelTinted(RIGHT_TAB.getStart(false));

    private final SuperAdvancedMEInputHatchGui fluidGui;

    public SuperRequestableMEInputAssemblyGui(SuperRequestableMEInputAssembly assembly) {
        super(assembly, assembly.getStorageSlots());
        SuperRequestableMEInputHatch fluidInput = assembly.getFluidInput();
        fluidGui = new SuperAdvancedMEInputHatchGui(fluidInput, fluidInput.getStorageSlots());
    }

    @Override
    public void registerSyncValues(PanelSyncManager syncManager) {
        super.registerSyncValues(syncManager);
        fluidGui.registerSlotPreviews(syncManager);
    }

    @Override
    IWidget createStorageControls(ModularPanel panel, PanelSyncManager syncManager) {
        PagedWidget.Controller controller = new PagedWidget.Controller();
        panel.child(
            new ParentWidget<>().pos(getBasePanelWidth() - 3, 0)
                .size(RIGHT_TAB.getWidth(), 2 * RIGHT_TAB.getHeight())
                .excludeAreaInRecipeViewer()
                // #tr gtnr.gui.requestable_input_assembly.items
                // # Items
                // # zh_CN 物品
                .child(
                    tab(
                        controller,
                        0,
                        "requestableInputItemsTab",
                        ItemList.Hatch_Input_Bus_ME,
                        "gtnr.gui.requestable_input_assembly.items"))
                // #tr gtnr.gui.requestable_input_assembly.fluids
                // # Fluids
                // # zh_CN 流体
                .child(
                    tab(
                        controller,
                        1,
                        "requestableInputFluidsTab",
                        ItemList.Hatch_Input_ME,
                        "gtnr.gui.requestable_input_assembly.fluids")));
        return new PagedWidget<>().name("requestableInputPages")
            .controller(controller)
            .full()
            .addPage(super.createStorageControls(panel, syncManager))
            .addPage(fluidGui.createStorageControls(panel, syncManager));
    }

    @Override
    String catalystGuiName() {
        return "requestableInput";
    }

    private static PageButton tab(PagedWidget.Controller controller, int index, String name, ItemList icon,
        String tooltip) {
        return new PageButton(index, controller).name(name)
            .pos(0, index * RIGHT_TAB.getHeight())
            .size(RIGHT_TAB.getWidth(), RIGHT_TAB.getHeight())
            .background(true, ACTIVE_TAB)
            .background(false, INACTIVE_TAB)
            .overlay(
                new ItemDrawable(icon.get(1)).asIcon()
                    .size(16, 16)
                    .center())
            .addTooltipLine(IKey.lang(tooltip));
    }

    private static IDrawable panelTinted(UITexture texture) {
        return (context, x, y, width, height, theme) -> texture.draw(
            context,
            x,
            y,
            width,
            height,
            context.getMuiContext()
                .getTheme()
                .getPanelTheme()
                .getTheme());
    }
}
