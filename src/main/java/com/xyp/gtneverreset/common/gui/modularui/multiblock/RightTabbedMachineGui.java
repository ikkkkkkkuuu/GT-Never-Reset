package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.drawable.TabTexture;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.PageButton;
import com.cleanroommc.modularui.widgets.PagedWidget;
import com.cleanroommc.modularui.widgets.SlotGroupWidget;
import com.cleanroommc.modularui.widgets.layout.Flow;

import gregtech.api.metatileentity.implementations.MTEExtendedPowerMultiBlockBase;

abstract class RightTabbedMachineGui<T extends MTEExtendedPowerMultiBlockBase<?>> extends GTNRMultiBlockBaseGui<T> {

    protected static final int BODY_WIDTH = 232;
    protected static final int ROUTE_VIEWPORT_WIDTH = BODY_WIDTH - 20;
    private static final int PANEL_PADDING = 6;
    private static final int INVENTORY_HEIGHT = 76;
    private static final int INVENTORY_WIDTH = 9 * 18;
    private static final TabTexture RIGHT_TAB = GuiTextures.TAB_RIGHT;
    private static final IDrawable ACTIVE_TAB = panelTinted(RIGHT_TAB.getStart(true));
    private static final IDrawable INACTIVE_TAB = panelTinted(RIGHT_TAB.getStart(false));

    protected final PagedWidget.Controller pages = new PagedWidget.Controller();
    private final int bodyWidth;
    private final int bodyHeight;
    private final String prefix;
    private final int inventoryPages;
    private final boolean modeSwitch;

    protected RightTabbedMachineGui(T multiblock, int bodyHeight, String prefix, int inventoryPages,
        boolean modeSwitch) {
        this(multiblock, BODY_WIDTH, bodyHeight, prefix, inventoryPages, modeSwitch);
    }

    protected RightTabbedMachineGui(T multiblock, int bodyWidth, int bodyHeight, String prefix, int inventoryPages,
        boolean modeSwitch) {
        super(multiblock);
        this.bodyWidth = bodyWidth;
        this.bodyHeight = bodyHeight;
        this.prefix = prefix;
        this.inventoryPages = inventoryPages;
        this.modeSwitch = modeSwitch;
    }

    @Override
    protected final int getBasePanelWidth() {
        return bodyWidth + 2 * PANEL_PADDING;
    }

    @Override
    protected final int getBasePanelHeight() {
        return bodyHeight + 2 * PANEL_PADDING;
    }

    @Override
    public final Flow createMainColumn(ModularPanel panel, PanelSyncManager sync) {
        PageButton[] tabs = createPageTabs();
        ParentWidget<?> tabStrip = new ParentWidget<>().name(prefix + "_tabs")
            .pos(getBasePanelWidth() - 3, 0)
            .size(RIGHT_TAB.getWidth(), RIGHT_TAB.getHeight() * tabs.length)
            .excludeAreaInRecipeViewer();
        for (PageButton tab : tabs) tabStrip.child(tab);
        panel.child(tabStrip);

        int inventoryTop = bodyHeight - INVENTORY_HEIGHT;
        ParentWidget<?> inventory = new ParentWidget<>().name(prefix + "_inventory")
            .pos(0, inventoryTop)
            .size(bodyWidth, INVENTORY_HEIGHT)
            .childIf(
                multiblock.doesBindPlayerInventory(),
                () -> SlotGroupWidget.playerInventory(false)
                    .pos((bodyWidth - INVENTORY_WIDTH) / 2, 0));
        Flow controls = createButtonColumn(panel, sync).name(prefix + "_controls")
            .top(inventoryTop)
            .height(INVENTORY_HEIGHT)
            .childIf(modeSwitch, () -> createModeSwitchButton(sync));
        PagedWidget<?> content = new PagedWidget<>().name(prefix + "_pages")
            .controller(pages)
            .size(bodyWidth, bodyHeight);
        addPages(content, panel, sync);
        content.onPageChange(index -> {
            inventory.setEnabled(index < inventoryPages || showInventoryOnPage(index));
            controls.setEnabled(modeSwitch || index < inventoryPages);
            onPageChanged(index);
        });
        return Flow.column()
            .padding(PANEL_PADDING)
            .child(
                new ParentWidget<>().size(bodyWidth, bodyHeight)
                    .child(content)
                    .child(inventory)
                    .child(controls));
    }

    protected boolean showInventoryOnPage(int page) {
        return false;
    }

    protected void onPageChanged(int page) {}

    protected abstract void addPages(PagedWidget<?> content, ModularPanel panel, PanelSyncManager sync);

    protected abstract PageButton[] createPageTabs();

    protected final PageButton tab(int index, IDrawable icon, String tooltipKey) {
        return new PageButton(index, pages).background(true, ACTIVE_TAB)
            .background(false, INACTIVE_TAB)
            .name(prefix + "_tab_" + index)
            .size(RIGHT_TAB.getWidth(), RIGHT_TAB.getHeight())
            .pos(0, index * RIGHT_TAB.getHeight())
            .overlay(
                icon.asIcon()
                    .size(16, 16)
                    .center())
            .tooltipBuilder(t -> t.addLine(IKey.lang(tooltipKey)));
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
