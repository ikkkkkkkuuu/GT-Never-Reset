package com.xyp.gtneverreset.client.gui;

import java.awt.Color;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StatCollector;
import net.minecraftforge.client.event.GuiScreenEvent.ActionPerformedEvent;
import net.minecraftforge.common.MinecraftForge;

import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import com.glodblock.github.FluidCraft;
import com.glodblock.github.client.gui.GuiFCImgButton;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.api.mixinHelper.CraftingCompletionRepoAccess;
import com.xyp.gtneverreset.api.mixinHelper.CraftingCompletionTerminalAccess;
import com.xyp.gtneverreset.common.gui.WirelessTerminalMagnetGui;
import com.xyp.gtneverreset.common.gui.container.QuickEncodingTerminalContainer;
import com.xyp.gtneverreset.common.packet.InterfacePatternTarget;
import com.xyp.gtneverreset.common.packet.NetWorkHandler;
import com.xyp.gtneverreset.common.packet.RecipeTransferPayload;
import com.xyp.gtneverreset.common.packet.StorageFluidRequest;
import com.xyp.gtneverreset.common.packet.SwitchGuisPacket;
import com.xyp.gtneverreset.common.packet.TeleportToInterfacePacket;
import com.xyp.gtneverreset.common.packet.ToggleInterfaceVisibilityPacket;
import com.xyp.gtneverreset.common.terminal.DualTerminalGuiObject;
import com.xyp.gtneverreset.compat.ae2conveniencefeatures.AE2ConvenienceCompletion;
import com.xyp.gtneverreset.compat.nei.NeiCraftingFluid;
import com.xyp.gtneverreset.compat.nei.QuickTerminalRecipeTransferHandler;
import com.xyp.gtneverreset.compat.tenkeitech.TenkeiTechTerminalCompat;
import com.xyp.gtneverreset.config.ClientConfig;
import com.xyp.gtneverreset.config.ClientConfig.WirelessTerminal.PanelLayout;
import com.xyp.gtneverreset.loader.ConfigLoader;
import com.xyp.gtneverreset.mixins.early.client.AccessorGuiContainer;
import com.xyp.gtneverreset.mixins.late.appliedenergistics2.AccessorAEBaseGui;
import com.xyp.gtneverreset.mixins.late.appliedenergistics2.AccessorGuiMEMonitorable;
import com.xyp.gtneverreset.mixins.late.appliedenergistics2.AccessorGuiScrollbar;
import com.xyp.gtneverreset.mixins.late.appliedenergistics2.InterfaceEntryViewportAccessor;
import com.xyp.gtneverreset.utils.enums.WirelessTerminalGuiType;
import com.xyp.gtnrlib.mod.ModList;

import appeng.api.config.ActionItems;
import appeng.api.config.ItemSubstitution;
import appeng.api.config.PatternBeSubstitution;
import appeng.api.config.PatternSlotConfig;
import appeng.api.config.PinSectionOrder;
import appeng.api.config.PinsRows;
import appeng.api.config.SearchBoxMode;
import appeng.api.config.Settings;
import appeng.api.config.StringOrder;
import appeng.api.config.TerminalStyle;
import appeng.api.implementations.ICraftingPatternItem;
import appeng.api.storage.ITerminalHost;
import appeng.api.storage.data.AEStackTypeRegistry;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IAEStackType;
import appeng.api.storage.data.IItemList;
import appeng.client.gui.AEBaseGui;
import appeng.client.gui.IInterfaceTerminalPostUpdate;
import appeng.client.gui.ScreenColor;
import appeng.client.gui.implementations.GuiInterfaceTerminal;
import appeng.client.gui.implementations.GuiMEMonitorable;
import appeng.client.gui.implementations.GuiPatternTerm;
import appeng.client.gui.slots.VirtualMEMonitorableSlot;
import appeng.client.gui.slots.VirtualMEPatternSlot;
import appeng.client.gui.slots.VirtualMEPinSlot;
import appeng.client.gui.slots.VirtualMESlot;
import appeng.client.gui.widgets.GuiImgButton;
import appeng.client.gui.widgets.GuiTabButton;
import appeng.client.gui.widgets.ITooltip;
import appeng.client.gui.widgets.MEGuiTextField;
import appeng.client.gui.widgets.TypeToggleButton;
import appeng.client.me.ItemRepo;
import appeng.container.AEBaseContainer;
import appeng.container.slot.AppEngSlot;
import appeng.container.slot.SlotPatternTerm;
import appeng.container.slot.SlotRestrictedInput;
import appeng.container.sync.deltas.AEStackInventoryDelta;
import appeng.core.AEConfig;
import appeng.core.localization.GuiText;
import appeng.core.sync.GuiBridge;
import appeng.core.sync.network.NetworkHandler;
import appeng.core.sync.packets.PacketInterfaceTerminalUpdate;
import appeng.core.sync.packets.PacketInterfaceTerminalUpdate.PacketAdd;
import appeng.core.sync.packets.PacketInterfaceTerminalUpdate.PacketEntry;
import appeng.core.sync.packets.PacketInterfaceTerminalUpdate.PacketRename;
import appeng.core.sync.packets.PacketMonitorableAction;
import appeng.core.sync.packets.PacketSwitchGuis;
import appeng.helpers.ICustomButtonProvider;
import appeng.helpers.MonitorableAction;
import appeng.items.contents.PinList;
import appeng.util.Platform;
import appeng.util.item.AEFluidStack;
import codechicken.nei.PositionedStack;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class QuickEncodingTerminalGui extends GuiPatternTerm
    implements IInterfaceTerminalPostUpdate, CraftingCompletionTerminalAccess {

    private static final int ITEM_COLUMNS = QuickEncodingTerminalContainer.STORAGE_COLUMNS;
    private static final int ITEM_PANEL_WIDTH = 29 + ITEM_COLUMNS * 18;
    private static final int BUTTON_COLUMN_WIDTH = 18;
    private static final int ITEM_PANEL_X = -ITEM_PANEL_WIDTH - BUTTON_COLUMN_WIDTH;
    private static final int BUTTON_COLUMN_X = -BUTTON_COLUMN_WIDTH;
    private static final int PATTERN_PANEL_X = 209;
    private static final int PATTERN_PANEL_TOP = 0;
    private static final int CRAFTING_RECIPE_WIDTH = 122;
    private static final int CRAFTING_RECIPE_HEIGHT = 72;
    private static final int PROCESSING_RECIPE_WIDTH = 202;
    private static final int PROCESSING_RECIPE_HEIGHT = 88;
    private static final int ENCODER_BOX_GAP = 2;
    private static final int ENCODER_BOX_WIDTH = 40;
    private static final int ENCODER_BOX_HEIGHT = 76;
    private static final int ENCODER_BOX_UV_X = 130;
    private static final int MODE_TAB_GAP = 2;
    private static final int MODE_TAB_WIDTH = 22;
    private static final int MODE_TAB_HEIGHT = 22;
    private static final int VIEW_CELL_BOX_X = 186;
    private static final int VIEW_CELL_PANEL_BOTTOM_MARGIN = 51;
    private static final int VIEW_CELL_PANEL_WIDTH = 23;
    private static final int VIEW_CELL_PANEL_HEIGHT = 51;
    private static final int VIEW_CELL_SLOT_OFFSET_X = 1;
    private static final int VIEW_CELL_SLOT_OFFSET_Y = 5;
    private static final int VIEW_CELL_SLOT_PITCH_Y = 22;
    private static final int VIEW_CELL_PAGE_BUTTON_X = 2;
    private static final int VIEW_CELL_PAGE_BUTTON_Y = 44;
    private static final int VIEW_CELL_PAGE_BUTTON_WIDTH = 16;
    private static final int VIEW_CELL_PAGE_BUTTON_HEIGHT = 6;
    private static final int PATTERN_PROCESSING_INPUT_X = 8;
    private static final int PATTERN_PROCESSING_OUTPUT_X = 115;
    private static final int PATTERN_PROCESSING_GRID_Y = 9;
    private static final int PATTERN_VISIBLE_ROWS = 4;
    private static final int PATTERN_SCROLL_MAX = DualTerminalGuiObject.PATTERN_SLOT_COUNT / 4 - PATTERN_VISIBLE_ROWS;
    private static final int PATTERN_INPUT_SCROLL_X = 80;
    private static final int PATTERN_OUTPUT_SCROLL_X = 187;
    private static final int PATTERN_SCROLL_THUMB_UV_X = 206;
    private static final int PATTERN_CRAFTING_GRID_X = 8;
    private static final int PATTERN_CRAFTING_GRID_Y = 10;
    private static final int PATTERN_CRAFTING_OUTPUT_X = 93;
    private static final int PATTERN_CRAFTING_OUTPUT_Y = 28;
    private static final int PATTERN_BLANK_SLOT_X = 12;
    private static final int PATTERN_BLANK_SLOT_Y = 8;
    private static final int PATTERN_ENCODE_BUTTON_X = 12;
    private static final int PATTERN_ENCODE_BUTTON_Y = 30;
    private static final int PATTERN_ENCODED_SLOT_X = 12;
    private static final int PATTERN_ENCODED_SLOT_Y = 52;
    private static final int DEFAULT_ITEM_ROWS = 4;
    private static final int DEFAULT_STORAGE_BUTTONS_PER_COLUMN = 4;
    private static final int ITEM_PANEL_TOP = 0;
    private static final int PANEL_HANDLE_SIZE = 6;
    private static final int PANEL_SCALE_STEP = 5;
    private static final ResourceLocation WIDGETS = new ResourceLocation("textures/gui/widgets.png");

    private static final ResourceLocation ITEM_PANEL = new ResourceLocation(
        GTNeverReset.MODID,
        "textures/gui/quick_terminal/items.png");
    private static final ResourceLocation VIEW_CELL_PANEL = new ResourceLocation(
        GTNeverReset.MODID,
        "textures/gui/quick_terminal/view_cells.png");
    private static final ResourceLocation PATTERN_PANEL = new ResourceLocation(
        GTNeverReset.MODID,
        "textures/gui/quick_terminal/encoding.png");
    private static final ResourceLocation PATTERN_PANEL_4X4 = new ResourceLocation(
        GTNeverReset.MODID,
        "textures/gui/quick_terminal/encoding4.png");
    private static final ResourceLocation KEEP_CIRCUITS_ICONS = ModList.GTNeverReset
        .getResourceLocation("textures/gui/quick_terminal/keep_circuits_toggle.png");

    private static final Field ITEM_REPO = findField(GuiMEMonitorable.class, "repo");
    private static final Field ITEM_REPO_LIST = findField(ItemRepo.class, "list");
    private static final Field ITEM_VIEW_UPDATE_PENDING = findField(GuiMEMonitorable.class, "needsViewUpdate");
    private static final Field TYPE_TOGGLE_BUTTONS = findField(GuiMEMonitorable.class, "typeToggleButtons");
    private static final Field PATTERN_GUI_CRAFTING_MODE = findField(GuiPatternTerm.class, "craftingMode");

    private final QuickEncodingTerminalContainer patternContainer;
    private final EmbeddedInterfaceTerminal interfaceTerminal;
    private final List<GuiButton> interfaceButtons = new ArrayList<>();
    private final List<GuiButton> storageButtons = new ArrayList<>();
    private final List<GuiButton> patternButtons = new ArrayList<>();
    private final List<GuiButton> routingButtons = new ArrayList<>();
    private final List<GuiButton> scaledInterfaceButtons = new ArrayList<>();
    private final InterfacePanel interfacePanel = new InterfacePanel();
    private final FloatingPanel itemPanel = new FloatingPanel(ClientConfig.wirelessTerminal.itemPanel);
    private final FloatingPanel patternPanel = new FloatingPanel(ClientConfig.wirelessTerminal.patternPanel);
    private FloatingPanel frontPanel = patternPanel;
    private FloatingPanel draggingPanel;
    private int panelDragOffsetX;
    private int panelDragOffsetY;
    private boolean drawingContainer;
    private boolean interfaceInput;
    private boolean showingLegacyViewCells;
    private int defaultInterfaceTop;
    private int defaultInterfaceHeight;
    private int configuredInterfaceScale;
    private VirtualMESlot drawnPanelHover;
    private int guiLayoutVersion;

    private ItemRepo itemRepo;
    private int itemRows = DEFAULT_ITEM_ROWS;
    private int pinDisplayRows;
    private int visibleItemSlots = DEFAULT_ITEM_ROWS * ITEM_COLUMNS;
    private int itemPanelHeight = panelHeight(DEFAULT_ITEM_ROWS);
    private int itemPanelY;
    private VirtualMEPinSlot[] visiblePinSlots = new VirtualMEPinSlot[0];
    private TerminalStyle configuredTerminalStyle;
    private GuiFCImgButton combineEnabledButton;
    private GuiFCImgButton combineDisabledButton;
    private GuiFCImgButton prioritizeEnabledButton;
    private GuiFCImgButton prioritizeDisabledButton;
    private KeepNonConsumablesButton keepNonConsumablesButton;
    private GuiImgButton pinStateButton;
    private GuiTabButton craftingModeButton;
    private GuiTabButton processing4ModeButton;
    private InterfaceSearchButton fillSearchButton;
    private InterfaceSuffixButton appendSuffixButton;
    private UploadToggleButton legacyUploadButton;
    private UploadToggleButton routingUploadButton;
    private CompactTerminalSwitchButton switchToCraftingButton;
    private List<GuiButton> interfaceSettingButtons = List.of();
    private GuiTabButton craftingStatusButton;
    private RightEncodingButton encodeButton;
    private boolean initializedOnce;
    private boolean pendingPinRefresh;
    private String pendingInterfaceSearch;
    private List<PositionedStack> recipeInputs = List.of();
    private OutputChance[] outputChances = new OutputChance[0];
    private int pendingTargetSelectionTicks;
    private boolean pendingAutoPlace;
    private int suppressExtensionButton = -1;
    private int consumedInterfaceClickButton = -1;
    private int storageScrollPosition;
    private boolean draggingStorageScrollBar;
    private boolean draggingInterfaceScrollBar;
    private final int[] patternScrollRows = new int[2];
    private int draggingPatternScrollBar = -1;
    private final Set<VirtualMEMonitorableSlot> draggedStorageSlots = Collections
        .newSetFromMap(new IdentityHashMap<>());
    private boolean storageShiftDrag;

    public QuickEncodingTerminalGui(InventoryPlayer inventoryPlayer, ITerminalHost host) {
        this(inventoryPlayer, host, new QuickEncodingTerminalContainer(inventoryPlayer, host));
    }

    private QuickEncodingTerminalGui(InventoryPlayer inventoryPlayer, ITerminalHost host,
        QuickEncodingTerminalContainer container) {
        super(inventoryPlayer, host, container);
        patternContainer = container;
        interfaceTerminal = new EmbeddedInterfaceTerminal(container, interfacePanel);
    }

    @Override
    protected int calculateRowsCount() {
        AccessorGuiMEMonitorable monitorable = (AccessorGuiMEMonitorable) (Object) this;
        PinsRows activeCrafting = monitorable.gtnr$getCraftingPinsRows();
        PinsRows activePlayer = monitorable.gtnr$getPlayerPinsRows();
        // Reserve enough native rows for the independent six-column pin panel so
        // GuiMEMonitorable#adjustPinsSize never shrinks pins or loops reinit on small screens.
        return PinRowPolicy.nativeRowsForPins(
            super.calculateRowsCount(),
            patternContainer.visibleCraftingPinRows(),
            patternContainer.visiblePlayerPinRows(),
            activeCrafting == null ? 0 : activeCrafting.ordinal(),
            activePlayer == null ? 0 : activePlayer.ordinal(),
            AEConfig.instance.maxCraftingPinRows,
            AEConfig.instance.maxPlayerPinRows);
    }

    @Override
    protected void reinitalize() {
        reinitializePreservingUiState(super::reinitalize, false);
    }

    @Override
    public void setPinsRows(PinsRows craftingRows, PinsRows playerRows) {
        int targetCrafting = PinRowPolicy.incomingNativePinGroups(
            craftingRows,
            patternContainer.visibleCraftingPinRows(),
            AEConfig.instance.maxCraftingPinRows);
        int targetPlayer = PinRowPolicy.incomingNativePinGroups(
            playerRows,
            patternContainer.visiblePlayerPinRows(),
            AEConfig.instance.maxPlayerPinRows);
        applyNativePinRows(PinsRows.fromOrdinal(targetCrafting), PinsRows.fromOrdinal(targetPlayer));
    }

    @Override
    public void initGui() {
        guiLayoutVersion++;
        super.initGui();
        QuickTerminalButtonTextures.refresh();

        int oldLeft = guiLeft;
        int oldTop = guiTop;
        List<GuiButton> nativeButtons = new ArrayList<>(buttonList);
        if (ModList.TenkeiTech.isModLoaded()) TenkeiTechTerminalCompat.removeNeeSettingsButton(this, nativeButtons);
        if (patternContainer.getTarget() instanceof ICustomButtonProvider provider
            && provider.getDataObject() instanceof WirelessTerminalMagnetGui magnet) {
            nativeButtons.removeIf(magnet::ownsButton);
        }
        ensureRegisteredTypeButtons(nativeButtons, oldLeft, oldTop);

        layoutInterfacePanel();
        updateItemGeometry();
        layoutFloatingPanels();

        buttonList.clear();
        classifyNativeButtons(nativeButtons, oldLeft, oldTop);
        placeRegisteredTypeButtonsFirst();
        buttonList.addAll(storageButtons);
        buttonList.addAll(patternButtons);

        interfaceButtons.clear();
        for (GuiButton button : interfaceTerminal.buttons()) {
            // The embedded terminal's tab buttons include Crafting Status and
            // "return to original GUI". They do not belong in the compact
            // settings column and were the source of the odd long button.
            if (button instanceof GuiImgButton) interfaceButtons.add(button);
        }
        buttonList.addAll(interfaceButtons);

        // #tr gtnr.terminal.quick.mode.crafting
        // # Crafting Pattern
        // # zh_CN 合成样板
        craftingModeButton = createModeButton(Blocks.crafting_table, "gtnr.terminal.quick.mode.crafting");
        // #tr gtnr.terminal.quick.mode.processing_4x4
        // # 4x4 Processing Pattern
        // # zh_CN 4x4 处理样板
        processing4ModeButton = createModeButton(Blocks.furnace, "gtnr.terminal.quick.mode.processing_4x4");
        encodeButton = new RightEncodingButton();
        patternButtons.add(craftingModeButton);
        patternButtons.add(processing4ModeButton);
        patternButtons.add(encodeButton);
        buttonList.add(craftingModeButton);
        buttonList.add(processing4ModeButton);
        buttonList.add(encodeButton);

        fillSearchButton = new InterfaceSearchButton();
        buttonList.add(fillSearchButton);
        appendSuffixButton = new InterfaceSuffixButton();
        buttonList.add(appendSuffixButton);
        // #tr gtnr.terminal.quick.legacy_auto_upload.detail
        // # Use the interface search and Alt+Encode upload shortcuts
        // # zh_CN 启用按接口搜索和 Alt+编码直接上传的快捷操作
        legacyUploadButton = new UploadToggleButton(
            ActionItems.ENCODE,
            0,
            () -> ClientConfig.wirelessTerminal.legacyAutoUpload,
            "gtnr.terminal.quick.legacy_auto_upload",
            "gtnr.terminal.quick.legacy_auto_upload.detail");
        buttonList.add(legacyUploadButton);
        // #tr gtnr.terminal.quick.auto_open_pattern_routing.detail
        // # Show the destination list when an encoded pattern reaches the output slot
        // # zh_CN 编码样板进入输出槽后自动显示接收端列表
        routingUploadButton = new UploadToggleButton(
            ActionItems.HIGHLIGHT_INTERFACE,
            16,
            () -> ClientConfig.wirelessTerminal.autoOpenPatternRouting,
            "gtnr.terminal.quick.auto_open_pattern_routing",
            "gtnr.terminal.quick.auto_open_pattern_routing.detail");
        buttonList.add(routingUploadButton);
        interfaceSettingButtons = List
            .of(appendSuffixButton, fillSearchButton, legacyUploadButton, routingUploadButton);
        // #tr gtnr.tooltip.switch_to_crafting_terminal
        // # Switch to Wireless Crafting Terminal
        // # zh_CN 切换到无线合成终端
        switchToCraftingButton = new CompactTerminalSwitchButton(
            StatCollector.translateToLocal("gtnr.tooltip.switch_to_crafting_terminal"));
        buttonList.add(switchToCraftingButton);

        craftingStatusButton = new GuiTabButton(0, 0, 2 + 11 * 16, GuiText.CraftingStatus.getLocal(), itemRender);
        craftingStatusButton.setHideEdge(13);
        buttonList.add(craftingStatusButton);

        combineEnabledButton = createFluidCraftingButton("FORCE_COMBINE", "DO_COMBINE", 1);
        combineDisabledButton = createFluidCraftingButton("NOT_COMBINE", "DONT_COMBINE", 0);
        prioritizeEnabledButton = createFluidCraftingButton("FORCE_PRIO", "DO_PRIO", 2);
        prioritizeDisabledButton = createFluidCraftingButton("NOT_PRIO", "DONT_PRIO", 3);
        buttonList.add(combineEnabledButton);
        buttonList.add(combineDisabledButton);
        buttonList.add(prioritizeEnabledButton);
        buttonList.add(prioritizeDisabledButton);
        keepNonConsumablesButton = new KeepNonConsumablesButton();
        buttonList.add(keepNonConsumablesButton);
        patternButtons.addAll(
            List.of(
                combineEnabledButton,
                combineDisabledButton,
                prioritizeEnabledButton,
                prioritizeDisabledButton,
                keepNonConsumablesButton));

        configureItemPanel();
        registerCraftableIngredientOverlays();
        layoutButtons();
        layoutFloatingPanels();
        layoutPatternSlots();
        layoutContainerSlots();
        if (patternContainer.getTarget() instanceof ICustomButtonProvider provider) {
            provider.initCustomButtons(guiLeft, guiTop, xSize, ySize, 0, 0, buttonList);
        }
        pendingPinRefresh = true;

        // AE2 applies the search mode to the item field and focuses the interface name independently.
        // Keep the name focus only on first open in an auto-search mode, never on return from NEI.
        if (initializedOnce || !searchField.isFocused()) {
            interfaceTerminal.clearSearchFocus();
        }
        searchField.setFocused(false);
        initializedOnce = true;
    }

    private void layoutInterfacePanel() {
        configuredInterfaceScale = ClientConfig.wirelessTerminal.interfacePanelScalePercent;
        float scale = Math.min(configuredInterfaceScale / 100.0F, interfaceScaleLimit(interfaceTerminal.guiWidth()));
        int viewHeightLimit = scale > 1
            ? Math.max(
                1,
                (int) ((height - 12) / scale) - GuiInterfaceTerminal.HEADER_HEIGHT - GuiInterfaceTerminal.INV_HEIGHT)
            : Integer.MAX_VALUE;
        interfaceTerminal.initialize(mc, width, height, viewHeightLimit);
        guiLeft = interfaceTerminal.left();
        guiTop = interfaceTerminal.top();
        xSize = interfaceTerminal.guiWidth();
        ySize = interfaceTerminal.guiHeight();
        defaultInterfaceHeight = interfaceTerminal.defaultGuiHeight();
        int remaining = height - defaultInterfaceHeight;
        defaultInterfaceTop = (int) Math.floor(remaining / (remaining < 0 ? 3.8F : 2.0F));
        interfacePanel.layout(scale);
    }

    private float interfaceScaleLimit(int panelWidth) {
        return Math.min(
            (float) width / (panelWidth + 2 * BUTTON_COLUMN_WIDTH),
            (float) (height - 12) / (GuiInterfaceTerminal.HEADER_HEIGHT + GuiInterfaceTerminal.INV_HEIGHT + 18));
    }

    private void classifyNativeButtons(List<GuiButton> buttons, int oldLeft, int oldTop) {
        storageButtons.clear();
        patternButtons.clear();
        pinStateButton = null;

        for (GuiButton button : buttons) {
            if (button.xPosition < oldLeft) {
                storageButtons.add(button);
            } else if (button instanceof GuiTabButton && button.yPosition > oldTop + 20) {
                // Replaced below with three always-visible, directly selectable
                // mode buttons: crafting and the terminal's single 4x4 processing mode.
                continue;
            } else if (button instanceof GuiImgButton image && isPatternButton(image)) {
                // Keep AE2's native Encode Pattern button, but discard its
                // native slot-direction button. The explicit action below is
                // required for this combined container's client/server sync.
                Enum<?> value = image.getCurrentValue();
                if (value != ActionItems.ENCODE && !(value instanceof PatternSlotConfig)) patternButtons.add(button);
            } else if (button instanceof GuiImgButton image) {
                // The pin-state control is placed on the right by AE2, while all
                // other monitor controls start on the left. They still belong
                // to the same ME Storage control group on this combined GUI.
                if (image.getCurrentValue() == ActionItems.PINS) pinStateButton = image;
                storageButtons.add(button);
            }
        }
    }

    /** Keeps third-party AE stack types such as Thaumic Energistics essentia visible in the compact storage column. */
    @SuppressWarnings("unchecked")
    private void ensureRegisteredTypeButtons(List<GuiButton> buttons, int oldLeft, int oldTop) {
        Object value = readField(this, TYPE_TOGGLE_BUTTONS);
        if (!(value instanceof Map<?, ?>rawMap) || typeFilters == null) return;

        Map<TypeToggleButton, IAEStackType<?>> toggleButtons = (Map<TypeToggleButton, IAEStackType<?>>) rawMap;
        int typeIndex = 0;
        for (IAEStackType<?> type : AEStackTypeRegistry.getSortedTypes()) {
            if (toggleButtons.containsValue(type)) {
                typeIndex++;
                continue;
            }
            if (type.getButtonTexture() == null || type.getButtonIcon() == null) continue;

            TypeToggleButton button = new TypeToggleButton(
                oldLeft - 36,
                oldTop + 8 + typeIndex * 20,
                type.getButtonTexture(),
                type.getButtonIcon(),
                type.getDisplayName());
            button.setEnabled(typeFilters.isEnabled(type));
            toggleButtons.put(button, type);
            buttons.add(button);
            typeIndex++;
        }
    }

    /**
     * Keeps every registered type toggle, including essentia, in the visible first positions of the storage controls.
     */
    @SuppressWarnings("unchecked")
    private void placeRegisteredTypeButtonsFirst() {
        Object value = readField(this, TYPE_TOGGLE_BUTTONS);
        if (!(value instanceof Map<?, ?>rawMap)) return;
        Map<TypeToggleButton, IAEStackType<?>> toggleButtons = (Map<TypeToggleButton, IAEStackType<?>>) rawMap;
        List<GuiButton> ordered = new ArrayList<>();
        for (IAEStackType<?> type : AEStackTypeRegistry.getSortedTypes()) {
            for (Map.Entry<TypeToggleButton, IAEStackType<?>> entry : toggleButtons.entrySet()) {
                if (entry.getValue() == type) {
                    ordered.add(entry.getKey());
                    break;
                }
            }
        }
        storageButtons.removeAll(ordered);
        storageButtons.addAll(0, ordered);
    }

    private GuiTabButton createModeButton(Block icon, String translationKey) {
        return new GuiTabButton(0, 0, new ItemStack(icon), StatCollector.translateToLocal(translationKey), itemRender);
    }

    private static GuiFCImgButton createFluidCraftingButton(String setting, String value, int iconIndex) {
        GuiFCImgButton button = new ModernFluidCraftingButton(setting, value, iconIndex);
        button.setHalfSize(true);
        return button;
    }

    private static boolean isPatternButton(GuiImgButton button) {
        Enum<?> value = button.getCurrentValue();
        return value == ActionItems.ENCODE || value == ActionItems.CLOSE
            || value == ActionItems.DOUBLE
            || value instanceof ItemSubstitution
            || value instanceof PatternBeSubstitution
            || value instanceof PatternSlotConfig;
    }

    private void configureItemPanel() {
        itemRepo = readItemRepo();
        if (itemRepo != null && itemRepo.getRowSize() != ITEM_COLUMNS) {
            itemRepo.setRowSize(ITEM_COLUMNS);
            AE2ConvenienceCompletion.reflow(itemRepo);
        }
        ensureItemPanelSlots();
        updateItemScrollBar();
        layoutItemPanelSlots();

        searchField.x = guiLeft + ITEM_PANEL_X + 3;
        searchField.y = guiTop + itemPanelY + 4;
        searchField.w = ITEM_COLUMNS * 18 + 2;
        getScrollBar().setVisible(false);
    }

    @Override
    public void gtnr$refreshCompletionLayout(boolean scrollToTop) {
        if (scrollToTop) storageScrollPosition = 0;
        if (itemRepo == null) return;
        updateItemScrollBar();
        layoutItemPanelSlots();
    }

    // This optional entry point lets AE2 Convenience Features use the compact layout and scroll position.
    public void ae2cf$refreshLayout(boolean scrollToTop) {
        gtnr$refreshCompletionLayout(scrollToTop);
    }

    private void layoutItemPanelSlots() {
        int completionSlots = visibleCompletionSlots();
        layoutPinSlots(completionSlots);
        if (monitorableSlots != null) {
            int visiblePinSlotCount = pinDisplayRows * ITEM_COLUMNS;
            for (int i = 0; i < monitorableSlots.length; i++) {
                VirtualMEMonitorableSlot slot = monitorableSlots[i];
                boolean visible = i < visibleItemSlots;
                slot.setHidden(!visible);
                if (visible) {
                    int panelIndex = i < completionSlots ? i : visiblePinSlotCount + i;
                    slot.setX(ITEM_PANEL_X + 5 + panelIndex % ITEM_COLUMNS * 18);
                    slot.setY(itemPanelY + 18 + panelIndex / ITEM_COLUMNS * 18);
                }
            }
        }

    }

    private int visibleCompletionSlots() {
        int prefix = itemRepo instanceof CraftingCompletionRepoAccess completion ? completion.gtnr$completionSlots()
            : AE2ConvenienceCompletion.prefixSlots(itemRepo);
        int remainingSlots = prefix - storageScrollPosition * ITEM_COLUMNS;
        return Math.min(visibleItemSlots, Math.max(0, remainingSlots));
    }

    private void ensureItemPanelSlots() {
        if (itemRepo == null || monitorableSlots == null) return;
        int requiredSlots = visibleItemSlots;
        if (monitorableSlots.length >= requiredSlots) return;

        int oldLength = monitorableSlots.length;
        monitorableSlots = Arrays.copyOf(monitorableSlots, requiredSlots);
        for (int i = oldLength; i < requiredSlots; i++) {
            VirtualMEMonitorableSlot slot = new VirtualMEMonitorableSlot(
                0,
                0,
                itemRepo,
                i,
                type -> typeFilters == null || typeFilters.isEnabled(type));
            monitorableSlots[i] = slot;
            registerVirtualSlots(slot);
        }
    }

    /**
     * Draws AE2's encoded-pattern badge over recipe ingredients that are already craftable on the connected network.
     * The badge uses a separate render-only slot so transient network craftability never enters the synchronized
     * pattern inventory.
     */
    private void registerCraftableIngredientOverlays() {
        if (craftingSlots == null) return;
        for (VirtualMEPatternSlot slot : craftingSlots) {
            registerVirtualSlots(new CraftableIngredientOverlaySlot(slot));
        }
    }

    private boolean isCraftableOnNetwork(IAEStack<?> ingredient) {
        if (ingredient == null || itemRepo == null || ITEM_REPO_LIST == null) return false;
        try {
            @SuppressWarnings("unchecked")
            IItemList<IAEStack<?>> networkStacks = (IItemList<IAEStack<?>>) ITEM_REPO_LIST.get(itemRepo);
            IAEStack<?> networkStack = networkStacks == null ? null : networkStacks.findPrecise(ingredient);
            return networkStack != null && networkStack.isCraftable();
        } catch (IllegalAccessException ignored) {
            return false;
        }
    }

    /**
     * The server still allocates pins in AE2's native groups of nine, while this
     * terminal exposes independently configured visual rows of six. Only the
     * requested prefix of each crafting/player section is visible; surplus
     * native capacity remains hidden and available to AE2's original backend.
     */
    private void layoutPinSlots(int completionSlots) {
        if (pinSlots == null || pinSlots.length == 0) {
            visiblePinSlots = new VirtualMEPinSlot[0];
            return;
        }

        int craftingLimit = patternContainer.visibleCraftingPinRows() * ITEM_COLUMNS;
        int playerLimit = patternContainer.visiblePlayerPinRows() * ITEM_COLUMNS;
        int craftingIndex = 0;
        int playerIndex = 0;
        List<VirtualMEPinSlot> visible = new ArrayList<>();
        for (VirtualMEPinSlot slot : pinSlots) {
            int sectionIndex = slot.isCraftingSlot() ? craftingIndex++ : playerIndex++;
            int sectionLimit = slot.isCraftingSlot() ? craftingLimit : playerLimit;
            boolean show = sectionIndex < sectionLimit;
            slot.setHidden(!show);
            if (!show) continue;

            int panelIndex = completionSlots + visible.size();
            slot.setX(ITEM_PANEL_X + 5 + panelIndex % ITEM_COLUMNS * 18);
            slot.setY(itemPanelY + 18 + panelIndex / ITEM_COLUMNS * 18);
            visible.add(slot);
        }
        visiblePinSlots = visible.toArray(new VirtualMEPinSlot[visible.size()]);
    }

    private int countPinDisplayRows() {
        return patternContainer.visibleCraftingPinRows() + patternContainer.visiblePlayerPinRows();
    }

    private void updateItemScrollBar() {
        int size = itemRepo == null ? 0 : itemRepo.size();
        getScrollBar().setLeft(ITEM_PANEL_X + ITEM_PANEL_WIDTH - 20)
            // Pin slots stay fixed, but the scrollbar track covers the full
            // storage grid so scroll zero remains the top of the grid.
            .setTop(itemPanelY + 17)
            .setHeight(itemRows * 18)
            .setRange(
                0,
                Math.max(0, (size - visibleItemSlots + ITEM_COLUMNS - 1) / ITEM_COLUMNS),
                Math.max(1, itemRows / 6));
        // GuiMEMonitorable still recalculates this shared scrollbar with its native nine-column geometry whenever
        // the repository view changes. That can clamp the compact panel's valid six-column position before this
        // method restores the correct range. Keep the compact position separately so it does not jump or lose rows.
        getScrollBar().setCurrentScroll(storageScrollPosition);
        rememberItemScrollPosition();
    }

    /**
     * GuiMEMonitorable updates its repository during drawScreen and rebuilds the
     * shared scrollbar for AE2's native nine-column grid. Consume that deferred
     * update before the parent draw so our six-column range cannot be clamped.
     */
    private void applyPendingItemViewUpdate() {
        if (itemRepo == null || ITEM_VIEW_UPDATE_PENDING == null) return;
        try {
            if (!ITEM_VIEW_UPDATE_PENDING.getBoolean(this)) return;
            ITEM_VIEW_UPDATE_PENDING.setBoolean(this, false);
            itemRepo.updateViewIfChanged();
        } catch (IllegalAccessException ignored) {}
    }

    private void rememberItemScrollPosition() {
        storageScrollPosition = getScrollBar().getCurrentScroll();
    }

    private void layoutButtons() {
        // Interface and storage have independent controls. Interface controls
        // keep their original column beside the central terminal.
        int interfaceColumnX = guiLeft + BUTTON_COLUMN_X;
        int y = guiTop;
        for (GuiButton button : interfaceButtons) {
            button.xPosition = interfaceColumnX;
            button.yPosition = y;
            y += 18;
        }
        for (GuiButton button : interfaceSettingButtons) {
            button.xPosition = interfaceColumnX;
            button.yPosition = y;
            y += 18;
        }
        if (switchToCraftingButton != null) {
            switchToCraftingButton.xPosition = interfaceColumnX;
            switchToCraftingButton.yPosition = y;
        }
        if (craftingStatusButton != null) {
            craftingStatusButton.xPosition = guiLeft + PATTERN_PANEL_X - 25;
            craftingStatusButton.yPosition = guiTop - 4;
        }

        // Use extra toolbar columns only while they fit beside ME Storage.
        int storageColumnX = guiLeft + ITEM_PANEL_X - BUTTON_COLUMN_WIDTH;
        int storageTop = guiTop + itemPanelY;
        int storageButtonsPerColumn = configuredTerminalStyle == TerminalStyle.TALL
            ? Math.max(DEFAULT_STORAGE_BUTTONS_PER_COLUMN, itemPanelHeight / 18)
            : DEFAULT_STORAGE_BUTTONS_PER_COLUMN;
        int availableStorageColumns = Math.max(1, (guiLeft + ITEM_PANEL_X) / BUTTON_COLUMN_WIDTH);
        storageButtonsPerColumn = Math.max(
            storageButtonsPerColumn,
            (storageButtons.size() + availableStorageColumns - 1) / availableStorageColumns);
        // Keep the toolbar in panel coordinates, even when its unscaled origin is off-screen.
        // The floating panel fits and moves both the buttons and the six-column grid together.
        for (int i = 0; i < storageButtons.size(); i++) {
            GuiButton button = storageButtons.get(i);
            int column = i / storageButtonsPerColumn;
            int row = i % storageButtonsPerColumn;
            button.xPosition = storageColumnX - column * BUTTON_COLUMN_WIDTH;
            button.yPosition = storageTop + row * 18;
        }

        int right = guiLeft + PATTERN_PANEL_X;
        int panelTop = guiTop + patternPanelY();
        int encoderTop = panelTop + encoderBoxOffsetY();
        boolean centralGrid = isWorkbenchView();
        for (GuiButton button : patternButtons) {
            if (button instanceof GuiTabButton) {
                button.xPosition = right + ENCODER_BOX_WIDTH + MODE_TAB_GAP;
                button.yPosition = encoderTop;
                continue;
            }
            if (!(button instanceof GuiImgButton image)) continue;
            Enum<?> value = image.getCurrentValue();
            if (value == ActionItems.ENCODE) {
                button.xPosition = right + PATTERN_ENCODE_BUTTON_X;
                button.yPosition = encoderTop + PATTERN_ENCODE_BUTTON_Y;
            } else if (centralGrid) {
                if (value == ActionItems.CLOSE) {
                    button.xPosition = right + 66;
                    button.yPosition = panelTop + 11;
                } else if (value instanceof ItemSubstitution) {
                    button.xPosition = right + 76;
                    button.yPosition = panelTop + 11;
                } else if (value instanceof PatternBeSubstitution) {
                    button.xPosition = right + 76;
                    button.yPosition = panelTop + 21;
                }
            } else {
                if (value == ActionItems.CLOSE) {
                    button.xPosition = right + 92;
                    button.yPosition = panelTop + 10;
                } else if (value == ActionItems.DOUBLE) {
                    button.xPosition = right + 102;
                    button.yPosition = panelTop + 10;
                } else if (value instanceof ItemSubstitution) {
                    button.xPosition = right + 92;
                    button.yPosition = panelTop + 20;
                } else if (value instanceof PatternBeSubstitution) {
                    button.xPosition = right + 102;
                    button.yPosition = panelTop + 20;
                }
            }
        }
        if (keepNonConsumablesButton != null) {
            keepNonConsumablesButton.xPosition = right + 97;
            keepNonConsumablesButton.yPosition = panelTop + 68;
        }
        layoutFluidCraftingButtonPair(combineEnabledButton, combineDisabledButton, right + 92, panelTop + 58);
        layoutFluidCraftingButtonPair(prioritizeEnabledButton, prioritizeDisabledButton, right + 102, panelTop + 58);
    }

    private static void layoutFluidCraftingButtonPair(GuiButton enabled, GuiButton disabled, int x, int y) {
        if (enabled != null) {
            enabled.xPosition = x;
            enabled.yPosition = y;
        }
        if (disabled != null) {
            disabled.xPosition = x;
            disabled.yPosition = y;
        }
    }

    private void layoutPatternSlots() {
        boolean crafting = isWorkbenchView();
        synchronizeNativeCraftingMode(patternContainer.isCraftingMode());
        int panelY = patternPanelY();
        if (craftingSlots != null) {
            for (int i = 0; i < craftingSlots.length; i++) {
                VirtualMEPatternSlot slot = craftingSlots[i];
                if (crafting) {
                    slot.setHidden(i >= 9);
                    if (i < 9) {
                        slot.setX(PATTERN_PANEL_X + PATTERN_CRAFTING_GRID_X + i % 3 * 18);
                        slot.setY(panelY + PATTERN_CRAFTING_GRID_Y + i / 3 * 18);
                    }
                } else {
                    int x = i % 4;
                    int y = i / 4 - patternScrollRows[0];
                    slot.setHidden(y < 0 || y >= PATTERN_VISIBLE_ROWS);
                    slot.setX(PATTERN_PANEL_X + PATTERN_PROCESSING_INPUT_X + x * 18);
                    slot.setY(panelY + PATTERN_PROCESSING_GRID_Y + y * 18);
                }
                slot.setShowAmount(!crafting);
            }
        }
        if (outputSlots != null) {
            for (int i = 0; i < outputSlots.length; i++) {
                VirtualMEPatternSlot slot = outputSlots[i];
                int x = i % 4;
                int y = i / 4 - patternScrollRows[1];
                slot.setHidden(crafting || y < 0 || y >= PATTERN_VISIBLE_ROWS);
                slot.setX(PATTERN_PANEL_X + PATTERN_PROCESSING_OUTPUT_X + x * 18);
                slot.setY(panelY + PATTERN_PROCESSING_GRID_Y + y * 18);
                if (isArcaneWorkbenchView()) {
                    slot.setHidden(i != 0);
                    slot.setX(PATTERN_PANEL_X + PATTERN_CRAFTING_OUTPUT_X);
                    slot.setY(panelY + PATTERN_CRAFTING_OUTPUT_Y);
                }
            }
        }

        if (craftingModeButton != null) craftingModeButton.visible = crafting;
        if (processing4ModeButton != null) processing4ModeButton.visible = !crafting;
        for (GuiButton button : patternButtons) {
            if (!(button instanceof GuiImgButton image)) continue;
            Enum<?> value = image.getCurrentValue();
            if (value == ActionItems.DOUBLE) button.visible = !crafting;
            if (value instanceof PatternSlotConfig) button.visible = !crafting;
            if (value == ItemSubstitution.ENABLED) button.visible = patternContainer.substituteSync.get();
            if (value == ItemSubstitution.DISABLED) button.visible = !patternContainer.substituteSync.get();
            if (value == PatternBeSubstitution.ENABLED) button.visible = patternContainer.beSubstituteSync.get();
            if (value == PatternBeSubstitution.DISABLED) button.visible = !patternContainer.beSubstituteSync.get();
            if (patternContainer.arcaneModeSync.get()
                && (value instanceof ItemSubstitution || value instanceof PatternBeSubstitution
                    || value == ActionItems.DOUBLE))
                button.visible = false;
        }
        if (combineEnabledButton != null)
            combineEnabledButton.visible = !crafting && patternContainer.isCombineEnabled();
        if (combineDisabledButton != null)
            combineDisabledButton.visible = !crafting && !patternContainer.isCombineEnabled();
        if (prioritizeEnabledButton != null)
            prioritizeEnabledButton.visible = !crafting && patternContainer.isPrioritizeFluidsEnabled();
        if (prioritizeDisabledButton != null)
            prioritizeDisabledButton.visible = !crafting && !patternContainer.isPrioritizeFluidsEnabled();
        updateNonConsumablesButton();
    }

    private void synchronizeNativeCraftingMode(boolean crafting) {
        if (PATTERN_GUI_CRAFTING_MODE == null) return;
        try {
            PATTERN_GUI_CRAFTING_MODE.setBoolean(this, crafting);
        } catch (IllegalAccessException ignored) {}
    }

    public void transferRecipe(RecipeTransferPayload payload, String interfaceSearch) {
        transferRecipe(payload, interfaceSearch, List.of());
    }

    public void transferRecipe(RecipeTransferPayload payload, String interfaceSearch,
        List<PositionedStack> ingredients) {
        transferRecipe(payload, interfaceSearch, ingredients, null);
    }

    public void transferRecipe(RecipeTransferPayload payload, String interfaceSearch, List<PositionedStack> ingredients,
        int[] chances) {
        recipeInputs = new ArrayList<>(ingredients);
        outputChances = new OutputChance[chances == null ? 0
            : Math.min(chances.length, RecipeTransferPayload.SLOT_COUNT)];
        for (int i = 0; i < outputChances.length; i++) {
            var output = payload.getOutput(i);
            if (output != null) outputChances[i] = new OutputChance(output, chances[i]);
        }
        // NEI invokes the overlay while its recipe screen is current, then
        // reinitializes this terminal when returning. Defer all interface-list
        // work until drawScreen runs on the restored terminal; otherwise AE2's
        // init replaces both the search value and the selected entry.
        interfaceTerminal.clearHighlight();
        pendingInterfaceSearch = interfaceSearch;
        pendingTargetSelectionTicks = 0;
        pendingAutoPlace = ClientConfig.wirelessTerminal.legacyAutoUpload && interfaceSearch != null
            && payload.shouldEncode();
        Arrays.fill(patternScrollRows, 0);
        patternContainer.requestRecipeTransfer(payload);
        layoutPatternExtension();
    }

    private void layoutPatternExtension() {
        layoutButtons();
        layoutPatternPanel();
        layoutPatternSlots();
        layoutContainerSlots();
    }

    private void forgetRecipeTransfer() {
        recipeInputs = List.of();
        outputChances = new OutputChance[0];
    }

    public boolean shouldCombine() {
        return patternContainer.isCombineEnabled();
    }

    public boolean shouldPrioritizeFluids() {
        return patternContainer.isPrioritizeFluidsEnabled();
    }

    public boolean shouldKeepNonConsumables() {
        return patternContainer.isKeepNonConsumablesEnabled();
    }

    public IAEStack<?> getHoveredRecipeInput() {
        VirtualMESlot hovered = getVirtualMESlotUnderMouse();
        if (hovered == null || craftingSlots == null) return null;
        for (VirtualMEPatternSlot input : craftingSlots) {
            if (input == hovered && !input.isHidden()) return input.getAEStack();
        }
        return null;
    }

    public boolean isCraftingEncodingMode() {
        return isWorkbenchView();
    }

    /** Uses the existing workbench panel for arcane recipes while keeping AE's processing encoder underneath. */
    private boolean isWorkbenchView() {
        return patternContainer.isCraftingMode() || isArcaneWorkbenchView();
    }

    private boolean isArcaneWorkbenchView() {
        return patternContainer.arcaneModeSync.get() && patternContainer.arcaneWorkbenchViewSync.get();
    }

    /** Starts a native fluid craft from an NEI synthetic fluid display item. */
    public boolean requestFluidCraft(ItemStack stack) {
        IAEStack<?> fluid = AEFluidStack.create(NeiCraftingFluid.getFluid(stack));
        if (fluid == null || !fluid.isFluid()) return false;
        patternContainer.requestCraftFluid(new StorageFluidRequest(fluid));
        return true;
    }

    public void replaceRecipeIngredient(IAEStack<?> from, IAEStack<?> to) {
        patternContainer.requestRecipeIngredientReplacement(from, to);
    }

    public void showProcessingLimit(boolean inputs) {
        if (mc.thePlayer == null) return;
        if (inputs) {
            // #tr gtnr.terminal.quick.too_many_processing_inputs
            // # Processing pattern has more than 256 inputs
            // # zh_CN 处理样板的输入超过 256 项
            mc.thePlayer.addChatMessage(new ChatComponentTranslation("gtnr.terminal.quick.too_many_processing_inputs"));
        } else {
            // #tr gtnr.terminal.quick.too_many_processing_outputs
            // # Processing pattern has more than 256 outputs
            // # zh_CN 处理样板的输出超过 256 项
            mc.thePlayer
                .addChatMessage(new ChatComponentTranslation("gtnr.terminal.quick.too_many_processing_outputs"));
        }
    }

    private void layoutContainerSlots() {
        int panelY = patternPanelY();
        int encoderY = panelY + encoderBoxOffsetY();
        int nextLegacyRow = 0;
        for (Object value : inventorySlots.inventorySlots) {
            if (value instanceof AppEngSlot slot && slot.isPlayerSide()) {
                // GuiInterfaceTerminal changes height according to GUI scale. Its
                // own container starts the player inventory at x=14 and applies
                // this exact dynamic y transform; mirror that on our shared
                // pattern container so the click boxes stay on the texture.
                slot.xDisplayPosition = 14 + slot.getX();
                slot.yDisplayPosition = ySize + slot.getY() - 82;
            } else if (value instanceof SlotRestrictedInput slot) {
                switch (slot.getItemType()) {
                    case BLANK_PATTERN -> {
                        slot.xDisplayPosition = PATTERN_PANEL_X + PATTERN_BLANK_SLOT_X;
                        slot.yDisplayPosition = encoderY + PATTERN_BLANK_SLOT_Y;
                    }
                    case ENCODED_PATTERN -> {
                        slot.xDisplayPosition = PATTERN_PANEL_X + PATTERN_ENCODED_SLOT_X;
                        slot.yDisplayPosition = encoderY + PATTERN_ENCODED_SLOT_Y;
                    }
                    case VIEW_CELL -> {
                        int viewCellRow = slot.getSlotIndex();
                        if (showingLegacyViewCells) {
                            viewCellRow = QuickEncodingTerminalContainer.isLegacyViewCellSlot(slot)
                                && slot.getHasStack() ? nextLegacyRow++ : -1;
                        }
                        if (viewCellRow >= 0 && viewCellRow < QuickEncodingTerminalContainer.VIEW_CELL_SLOT_COUNT) {
                            slot.xDisplayPosition = VIEW_CELL_BOX_X + VIEW_CELL_SLOT_OFFSET_X;
                            slot.yDisplayPosition = viewCellPanelY() + VIEW_CELL_SLOT_OFFSET_Y
                                + viewCellRow * VIEW_CELL_SLOT_PITCH_Y;
                        } else {
                            slot.xDisplayPosition = -9000;
                            slot.yDisplayPosition = -9000;
                        }
                    }
                    default -> {}
                }
            } else if (value instanceof SlotPatternTerm slot) {
                slot.xDisplayPosition = patternContainer.isCraftingMode() ? PATTERN_PANEL_X + PATTERN_CRAFTING_OUTPUT_X
                    : -9000;
                slot.yDisplayPosition = panelY + PATTERN_CRAFTING_OUTPUT_Y;
            }
        }
    }

    @Override
    public void drawScreen(int mouseX, int mouseY, float partialTicks) {
        if (pendingPinRefresh) {
            pendingPinRefresh = false;
            patternContainer.requestPinRefresh();
        }
        if (configuredTerminalStyle != currentTerminalStyle()
            || configuredInterfaceScale != ClientConfig.wirelessTerminal.interfacePanelScalePercent) {
            reinitializePreservingUiState(() -> setWorldAndResolution(mc, width, height), true);
        }
        synchronizeNativePinRows();
        interfaceTerminal.refreshButtons();
        applyPendingRecipeSearch();
        applyPendingItemViewUpdate();
        updateItemGeometry();
        configureItemPanel();
        layoutButtons();
        layoutFloatingPanels();
        layoutPatternSlots();
        layoutContainerSlots();
        // GuiMEMonitorable may recalculate its own scrollbar immediately before
        // drawing. Suppress that native draw; draw it at our compact panel's
        // coordinates from drawFG instead.
        getScrollBar().setVisible(false);
        List<GuiButton> allButtons = buttonList;
        int layoutVersion = guiLayoutVersion;
        buttonList = centralButtons();
        routingButtons.clear();
        for (GuiButton button : buttonList) {
            if (PatternRoutingPanel.INSTANCE.ownsButton(button)) routingButtons.add(button);
        }
        buttonList.removeAll(routingButtons);
        scaledInterfaceButtons.clear();
        if (interfacePanel.isScaled()) {
            scaledInterfaceButtons.addAll(buttonList);
            buttonList.clear();
        }
        drawingContainer = true;
        try {
            super.drawScreen(mouseX, mouseY, partialTicks);
        } finally {
            drawingContainer = false;
            if (guiLayoutVersion == layoutVersion) buttonList = allButtons;
        }
        // GuiMEMonitorable may update its repository during super.drawScreen and then restore the native nine-column
        // range. The compact storage panel is six columns wide, so its final input state must use our own range.
        updateItemScrollBar();
    }

    private void synchronizeNativePinRows() {
        int targetCrafting = PinRowPolicy.nativePinGroups(patternContainer.visibleCraftingPinRows());
        int targetPlayer = PinRowPolicy.nativePinGroups(patternContainer.visiblePlayerPinRows());
        applyNativePinRows(PinsRows.fromOrdinal(targetCrafting), PinsRows.fromOrdinal(targetPlayer));
    }

    private void applyNativePinRows(PinsRows craftingRows, PinsRows playerRows) {
        AccessorGuiMEMonitorable monitorable = (AccessorGuiMEMonitorable) (Object) this;
        int craftingGroups = craftingRows.ordinal();
        int playerGroups = playerRows.ordinal();
        boolean rowsChanged = monitorable.gtnr$getCraftingPinsRows() != craftingRows
            || monitorable.gtnr$getPlayerPinsRows() != playerRows;
        int expectedSlots = (craftingGroups + playerGroups) * 9;
        boolean slotsMissing = pinSlots == null || pinSlots.length != expectedSlots;
        if (!rowsChanged && !slotsMissing) return;

        monitorable.gtnr$setCraftingPinsRows(craftingRows);
        monitorable.gtnr$setPlayerPinsRows(playerRows);
        if (itemRepo == null) return;

        rebuildPinSlots(itemRepo, craftingGroups, playerGroups);
        itemRepo.setVisiblePinRows(craftingGroups, playerGroups);
        updateItemGeometry();
        configureItemPanel();
        layoutButtons();
        layoutFloatingPanels();
    }

    private void rebuildPinSlots(ItemRepo repo, int craftingGroups, int playerGroups) {
        virtualSlots().removeIf(VirtualMEPinSlot.class::isInstance);
        VirtualMEPinSlot[] updated = new VirtualMEPinSlot[(craftingGroups + playerGroups) * 9];
        boolean playerFirst = AEConfig.instance.pinSectionOrder == PinSectionOrder.PLAYER_FIRST;
        int firstGroups = playerFirst ? playerGroups : craftingGroups;
        int secondGroups = playerFirst ? craftingGroups : playerGroups;
        boolean firstIsCrafting = !playerFirst;
        int index = populatePinSection(updated, 0, repo, firstGroups, firstIsCrafting);
        populatePinSection(updated, index, repo, secondGroups, !firstIsCrafting);
        pinSlots = updated;
    }

    private int populatePinSection(VirtualMEPinSlot[] target, int startIndex, ItemRepo repo, int groups,
        boolean crafting) {
        int baseIndex = crafting ? 0 : PinList.PLAYER_OFFSET;
        int slotCount = groups * 9;
        for (int i = 0; i < slotCount; i++) {
            VirtualMEPinSlot slot = new VirtualMEPinSlot(
                0,
                0,
                repo,
                baseIndex + i,
                type -> typeFilters == null || typeFilters.isEnabled(type),
                crafting);
            target[startIndex++] = slot;
            registerVirtualSlots(slot);
        }
        return startIndex;
    }

    static final class PinRowPolicy {

        private PinRowPolicy() {}

        static int nativePinGroups(int visualRows) {
            return (Math.max(0, visualRows) * ITEM_COLUMNS + 8) / 9;
        }

        static int nativeRowsForPins(int baseRows, int syncedCraftingVisualRows, int syncedPlayerVisualRows,
            int activeCraftingGroups, int activePlayerGroups, int maxCraftingGroups, int maxPlayerGroups) {
            int maxCrafting = Math.max(0, maxCraftingGroups);
            int maxPlayer = Math.max(0, maxPlayerGroups);
            int syncedCrafting = Math.min(nativePinGroups(syncedCraftingVisualRows), maxCrafting);
            int syncedPlayer = Math.min(nativePinGroups(syncedPlayerVisualRows), maxPlayer);
            int activeCrafting = Math.min(Math.max(0, activeCraftingGroups), maxCrafting);
            int activePlayer = Math.min(Math.max(0, activePlayerGroups), maxPlayer);
            int requiredPinRows = Math.max(syncedCrafting + syncedPlayer, activeCrafting + activePlayer);
            return Math.max(baseRows, requiredPinRows + 1);
        }

        static int incomingNativePinGroups(PinsRows incoming, int syncedVisualRows, int maxGroups) {
            int max = Math.max(0, maxGroups);
            int synced = Math.min(nativePinGroups(syncedVisualRows), max);
            int received = Math.min(incoming == null ? 0 : incoming.ordinal(), max);
            return Math.max(received, synced);
        }
    }

    private void reinitializePreservingUiState(Runnable reinit, boolean preserveEmptySearch) {
        String itemSearch = searchField.getText();
        boolean itemFocused = searchField.isFocused();
        MEGuiTextField interfaceSearch = interfaceTerminal.focusedSearch();
        int interfaceScroll = interfaceTerminal.scrollPosition();
        boolean routingFocused = PatternRoutingPanel.INSTANCE.isSearchFocused(this);
        interfaceTerminal.rememberSearchText();
        reinit.run();
        if (preserveEmptySearch || !itemSearch.isEmpty()) {
            if (!itemSearch.equals(searchField.getText())) {
                searchField.setText(itemSearch, true);
                if (itemRepo != null) itemRepo.setSearchString(itemSearch);
            }
            searchField.setCursorPositionEnd();
        }
        searchField.setFocused(itemFocused);
        if (interfaceSearch != null) interfaceSearch.setFocused(true);
        interfaceTerminal.setScrollPosition(interfaceScroll);
        if (routingFocused) PatternRoutingPanel.INSTANCE.focusSearch(this);
    }

    private void applyPendingRecipeSearch() {
        if (pendingInterfaceSearch != null) {
            interfaceTerminal.setNameSearchText(pendingInterfaceSearch);
            pendingInterfaceSearch = null;
            pendingTargetSelectionTicks = 60;
            interfaceTerminal.clearSearchFocus();
            searchField.setFocused(false);
            return;
        }
        if (pendingTargetSelectionTicks <= 0) return;

        InterfacePatternTarget target = interfaceTerminal.highlightFirstEmptyPatternSlot();
        if (target == null) {
            pendingTargetSelectionTicks--;
            if (pendingTargetSelectionTicks == 0) pendingAutoPlace = false;
            return;
        }

        pendingTargetSelectionTicks = 0;
        if (routesImportedPatternAutomatically()) patternContainer.requestPlaceEncodedPattern(target);
        pendingAutoPlace = false;
    }

    @Override
    public void drawBG(int offsetX, int offsetY, int mouseX, int mouseY) {
        // GuiMEMonitorable may have applied its native nine-column range immediately before AEBaseGui calls drawBG.
        // Restore the compact range here, before virtual ME slots query ItemRepo with the current scroll position.
        updateItemScrollBar();
        // The optional mod's native draw hook runs before drawBG and positions its rows for standard terminals.
        if (ModList.AE2ConvenienceFeatures.isModLoaded()) layoutItemPanelSlots();
        boolean hovered = isUncoveredInterface(mouseX, mouseY);
        int logicalX = hovered ? interfacePanel.logicalX(mouseX) : -9000;
        int logicalY = hovered ? interfacePanel.logicalY(mouseY) : -9000;
        GL11.glPushMatrix();
        try {
            interfacePanel.applyTransform(0, 0);
            interfaceTerminal.drawCentralBackground(offsetX, offsetY, logicalX, logicalY);
            drawViewCellPanel(offsetX, offsetY, logicalX, logicalY);
            interfaceTerminal.drawHighlightedPatternSlot(offsetX, offsetY);
            if (!scaledInterfaceButtons.isEmpty()) {
                GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_LIGHTING_BIT | GL11.GL_CURRENT_BIT);
                try {
                    GL11.glDisable(GL11.GL_LIGHTING);
                    GL11.glDisable(GL11.GL_DEPTH_TEST);
                    for (GuiButton button : scaledInterfaceButtons) button.drawButton(mc, logicalX, logicalY);
                } finally {
                    GL11.glPopAttrib();
                }
            }
        } finally {
            GL11.glPopMatrix();
        }
    }

    private void drawStorageBackground() {
        GL11.glColor4f(1, 1, 1, 1);
        mc.getTextureManager()
            .bindTexture(ITEM_PANEL);
        int left = guiLeft + ITEM_PANEL_X;
        int top = guiTop + itemPanelY;
        drawItemPanelStrip(left, top, 0, 17);
        for (int row = 0; row < itemRows; row++) {
            drawItemPanelStrip(left, top + 17 + row * 18, 17, 18);
        }
        drawItemPanelStrip(left, top + 17 + itemRows * 18, 89, 7);
        searchField.drawTextBox();
    }

    private void drawEncoderBackground() {
        GL11.glColor4f(1, 1, 1, 1);
        boolean crafting = isWorkbenchView();
        int right = guiLeft + PATTERN_PANEL_X;
        int patternTop = guiTop + patternPanelY();
        mc.getTextureManager()
            .bindTexture(crafting ? PATTERN_PANEL : PATTERN_PANEL_4X4);
        drawTexturedModalRect(right, patternTop, 0, 0, patternRecipeWidth(), patternRecipeHeight());
        if (!crafting) drawPatternScrollBars(right, patternTop);

        mc.getTextureManager()
            .bindTexture(PATTERN_PANEL);
        drawTexturedModalRect(
            right,
            patternTop + encoderBoxOffsetY(),
            ENCODER_BOX_UV_X,
            0,
            ENCODER_BOX_WIDTH,
            ENCODER_BOX_HEIGHT);
    }

    @Override
    public void drawFG(int offsetX, int offsetY, int mouseX, int mouseY) {
        currentMouseX = mouseX;
        currentMouseY = mouseY;
        updateFluidCraftingButtonVisibility();
        boolean popupHovered = isOverRecipePoolPopup(mouseX, mouseY);
        boolean handleHovered = !popupHovered && interfacePanel.overHandle(mouseX, mouseY);
        FloatingPanel hovered = popupHovered || handleHovered ? null : panelAt(mouseX, mouseY);
        drawInterfaceForeground(offsetX, offsetY, mouseX, mouseY, hovered == null && !popupHovered && !handleHovered);
        drawnPanelHover = null;
        drawFloatingPanel(frontPanel == itemPanel ? patternPanel : itemPanel, hovered, mouseX, mouseY);
        drawFloatingPanel(frontPanel, hovered, mouseX, mouseY);
        drawInterfaceHandle(mouseX, mouseY, handleHovered);
        if (!routingButtons.isEmpty()) {
            GL11.glPushAttrib(
                GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                    | GL11.GL_DEPTH_BUFFER_BIT
                    | GL11.GL_CURRENT_BIT
                    | GL11.GL_LIGHTING_BIT
                    | GL11.GL_TEXTURE_BIT);
            GL11.glPushMatrix();
            try {
                GL11.glDisable(GL11.GL_DEPTH_TEST);
                GL11.glDisable(GL11.GL_LIGHTING);
                GL11.glDepthFunc(GL11.GL_ALWAYS);
                GL11.glTranslatef(-guiLeft, -guiTop, 0);
                for (GuiButton button : routingButtons) button.drawButton(mc, mouseX, mouseY);
            } finally {
                GL11.glPopMatrix();
                GL11.glPopAttrib();
            }
        }
    }

    private void drawInterfaceForeground(int offsetX, int offsetY, int mouseX, int mouseY, boolean hovered) {
        int logicalX = hovered ? interfacePanel.logicalX(mouseX) : -9000;
        int logicalY = hovered ? interfacePanel.logicalY(mouseY) : -9000;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_LIGHTING_BIT);
        GL11.glPushMatrix();
        try {
            interfacePanel.applyTransform(offsetX, offsetY);
            if (interfacePanel.isScaled()) drawPhysicalSlots(false, hovered, logicalX, logicalY);
            interfaceTerminal.drawCentralForeground(offsetX, offsetY, logicalX, logicalY);
            interfaceTerminal.drawCentralScrollBar();
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
        if (hovered) {
            if (viewCellPageButtonVisible() && isOverViewCellPageButton(logicalX, logicalY)) {
                // #tr gtnr.terminal.quick.recover_view_cells
                // # Recover view cells from the old slots
                // # zh_CN 取回原槽位中的视图元件
                // #tr gtnr.terminal.quick.return_to_view_cells
                // # Return to the two view cell slots
                // # zh_CN 返回两个常用视图元件槽
                String key = showingLegacyViewCells ? "gtnr.terminal.quick.return_to_view_cells"
                    : "gtnr.terminal.quick.recover_view_cells";
                drawTooltip(mouseX - guiLeft + 10, mouseY - guiTop + 8, StatCollector.translateToLocal(key));
            }
            for (GuiButton button : scaledInterfaceButtons) {
                if (button instanceof ITooltip tip) drawPanelTooltip(tip, logicalX, logicalY, mouseX, mouseY);
            }
        }
    }

    private void drawInterfaceHandle(int mouseX, int mouseY, boolean hovered) {
        // Keep the center grip accessible when a side panel covers the enlarged interface corner.
        drawPanelHandle(interfacePanel.handleX(), interfacePanel.handleY(), hovered);
        if (!hovered) return;
        // #tr gtnr.terminal.quick.interface_panel_handle
        // # Scroll to zoom the interface terminal (%s%%).
        // # zh_CN 滚轮缩放接口终端（%s%%）。
        drawTooltip(
            mouseX - guiLeft + 10,
            mouseY - guiTop + 8,
            StatCollector.translateToLocalFormatted(
                "gtnr.terminal.quick.interface_panel_handle",
                Math.round(interfacePanel.scale() * 100)));
    }

    private List<GuiButton> centralButtons() {
        List<GuiButton> buttons = new ArrayList<>(buttonList);
        buttons.removeAll(storageButtons);
        buttons.removeAll(patternButtons);
        return buttons;
    }

    private void drawFloatingPanel(FloatingPanel panel, FloatingPanel hovered, int mouseX, int mouseY) {
        boolean storage = panel == itemPanel;
        boolean handleHovered = panel == hovered && panel.overHandle(mouseX, mouseY);
        int localMouseX = panel == hovered && !handleHovered ? panel.logicalX(mouseX) : Integer.MIN_VALUE;
        int localMouseY = panel == hovered && !handleHovered ? panel.logicalY(mouseY) : Integer.MIN_VALUE;
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_CURRENT_BIT
                | GL11.GL_LIGHTING_BIT
                | GL11.GL_TEXTURE_BIT);
        GL11.glPushMatrix();
        try {
            // Both panels draw as complete layers so their backgrounds occlude slots and buttons underneath.
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDepthFunc(GL11.GL_ALWAYS);
            panel.applyTransform();
            if (storage) drawStorageBackground();
            else drawEncoderBackground();
            List<GuiButton> buttons = storage ? storageButtons : patternButtons;
            for (GuiButton button : buttons) {
                GL11.glDisable(GL11.GL_DEPTH_TEST);
                button.drawButton(mc, localMouseX, localMouseY);
            }
            GL11.glTranslatef(guiLeft, guiTop, 0);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            if (storage) {
                if (visiblePinSlots.length > 0) VirtualMEPinSlot.drawSlotsBackground(visiblePinSlots, mc, zLevel);
                getScrollBar().setVisible(true);
                getScrollBar().draw(this);
                getScrollBar().setVisible(false);
            } else {
                drawPhysicalSlots(true, panel == hovered && !handleHovered, localMouseX, localMouseY);
            }
            for (VirtualMESlot slot : virtualSlots()) {
                if (slot.isHidden() || panelForSlot(slot) != panel) continue;
                GL11.glDepthFunc(GL11.GL_ALWAYS);
                int slotMouseX = panel == hovered && !handleHovered ? localMouseX - guiLeft + 1 : -9000;
                int slotMouseY = panel == hovered && !handleHovered ? localMouseY - guiTop + 1 : -9000;
                if (slot.drawStackAndOverlay(mc, slotMouseX, slotMouseY)) drawnPanelHover = slot;
            }
            if (!storage && outputChances.length > 0 && !isWorkbenchView()) drawOutputChances();
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
        drawPanelHandle(panel.handleX(), panel.handleY(), handleHovered);
        if (panel == hovered) {
            if (handleHovered) {
                // #tr gtnr.terminal.quick.panel_handle
                // # Drag to move. Scroll to zoom (%s%%).
                // # zh_CN 左键拖动。滚轮缩放（%s%%）。
                drawTooltip(
                    mouseX - guiLeft + 10,
                    mouseY - guiTop + 8,
                    StatCollector.translateToLocalFormatted(
                        "gtnr.terminal.quick.panel_handle",
                        Math.round(panel.scale() * 100)));
            } else {
                if (storage) drawPanelTooltip(searchField, localMouseX, localMouseY, mouseX, mouseY);
                for (GuiButton button : storage ? storageButtons : patternButtons) {
                    if (button instanceof ITooltip tip) drawPanelTooltip(tip, localMouseX, localMouseY, mouseX, mouseY);
                }
            }
        }
    }

    private void drawOutputChances() {
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glColor4f(1, 1, 1, 1);
        // Keep the digits readable when the floating panel shrinks to fit a narrow screen.
        float textScale = MathHelper.clamp_float(0.5F / patternPanel.scale(), 0.5F, 0.65F);
        for (int i = 0; i < outputChances.length && i < outputSlots.length; i++) {
            VirtualMEPatternSlot slot = outputSlots[i];
            OutputChance chance = validateOutputChance(slot);
            if (chance == null) continue;
            int width = mc.fontRenderer.getStringWidth(chance.label);
            float scale = Math.min(textScale, 16F / (width + 2));
            GL11.glPushMatrix();
            try {
                GL11.glTranslatef(slot.getX(), slot.getY(), 0);
                GL11.glScalef(scale, scale, 1);
                drawRect(0, 0, width + 2, mc.fontRenderer.FONT_HEIGHT + 1, 0xD0101018);
                mc.fontRenderer.drawString(chance.label, 1, 1, chance.guaranteed ? 0x99FF99 : 0xFFDA66);
            } finally {
                GL11.glPopMatrix();
            }
        }
    }

    // A newly placed stack must not inherit the deleted slot's probability, even if it is the same item.
    private OutputChance validateOutputChance(VirtualMESlot slot) {
        if (outputChances.length == 0 || !(slot instanceof VirtualMEPatternSlot)
            || slot.isHidden()
            || outputSlots == null
            || isWorkbenchView()) return null;
        int index = slot.getSlotIndex();
        if (index < 0 || index >= outputChances.length || index >= outputSlots.length || outputSlots[index] != slot)
            return null;
        OutputChance chance = outputChances[index];
        if (chance == null) return null;
        IAEStack<?> current = slot.getAEStack();
        if (current == null || current.getStackType() != chance.output.getStackType()
            || !current.isSameType((Object) chance.output)) {
            outputChances[index] = null;
            return null;
        }
        return chance;
    }

    @Override
    public List<String> handleItemTooltip(ItemStack stack, int mouseX, int mouseY, List<String> lines) {
        lines = super.handleItemTooltip(stack, mouseX, mouseY, lines);
        if (outputChances.length == 0) return lines;
        OutputChance chance = validateOutputChance(getVirtualMESlotUnderMouse());
        if (chance != null) {
            // #tr gtnr.terminal.quick.output_chance
            // # Output chance %s
            // # zh_CN 产出概率 %s
            String text = StatCollector.translateToLocalFormatted("gtnr.terminal.quick.output_chance", chance.label);
            lines.add(
                Math.min(1, lines.size()),
                (chance.guaranteed ? EnumChatFormatting.GREEN : EnumChatFormatting.GOLD) + text);
        }
        return lines;
    }

    private void drawPanelTooltip(ITooltip tip, int logicalX, int logicalY, int mouseX, int mouseY) {
        if (tip.isVisible()
            && intersects(logicalX, logicalY, 1, 1, tip.xPos(), tip.yPos(), tip.getWidth(), tip.getHeight())) {
            drawTooltip(mouseX - guiLeft + 10, mouseY - guiTop + 8, tip.getMessage());
        }
    }

    private void drawPhysicalSlots(boolean encoder, boolean hovered, int mouseX, int mouseY) {
        RenderHelper.enableGUIStandardItemLighting();
        GL11.glEnable(GL12.GL_RESCALE_NORMAL);
        for (Slot slot : getInventorySlots()) {
            if (isEncoderSlot(slot) != encoder || slot.xDisplayPosition < (encoder ? PATTERN_PANEL_X : 0)) continue;
            GL11.glDepthFunc(GL11.GL_ALWAYS);
            super.func_146977_a(slot);
            if (hovered && slot.func_111238_b()
                && super.func_146978_c(slot.xDisplayPosition, slot.yDisplayPosition, 16, 16, mouseX, mouseY)) {
                ((AccessorGuiContainer) (Object) this).gtnr$setHoveredSlot(slot);
                GL11.glDisable(GL11.GL_LIGHTING);
                GL11.glDisable(GL11.GL_DEPTH_TEST);
                GL11.glColorMask(true, true, true, false);
                drawRect(
                    slot.xDisplayPosition,
                    slot.yDisplayPosition,
                    slot.xDisplayPosition + 16,
                    slot.yDisplayPosition + 16,
                    0x80FFFFFF);
                GL11.glColorMask(true, true, true, true);
                GL11.glEnable(GL11.GL_LIGHTING);
            }
        }
        RenderHelper.disableStandardItemLighting();
    }

    private void drawPanelHandle(int screenX, int screenY, boolean hovered) {
        int textureY = hovered ? 86 : 66;
        int x = screenX - guiLeft;
        int y = screenY - guiTop;
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT);
        try {
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glEnable(GL11.GL_BLEND);
            OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(1, 1, 1, 1);
            mc.getTextureManager()
                .bindTexture(WIDGETS);
            int half = PANEL_HANDLE_SIZE / 2;
            drawTexturedModalRect(x, y, 0, textureY, half, half);
            drawTexturedModalRect(x + half, y, 200 - half, textureY, half, half);
            drawTexturedModalRect(x, y + half, 0, textureY + 20 - half, half, half);
            drawTexturedModalRect(x + half, y + half, 200 - half, textureY + 20 - half, half, half);
        } finally {
            GL11.glPopAttrib();
        }
    }

    @Override
    protected void actionPerformed(GuiButton button) {
        if (button == fillSearchButton) {
            var settings = ClientConfig.wirelessTerminal;
            settings.fillSearchFromNeiRecipes = !settings.fillSearchFromNeiRecipes;
            ConfigLoader.saveClient();
            return;
        }
        if (button == appendSuffixButton) {
            var settings = ClientConfig.wirelessTerminal;
            settings.appendNonConsumableItemNumbers = !settings.appendNonConsumableItemNumbers;
            ConfigLoader.saveClient();
            return;
        }
        if (button == legacyUploadButton) {
            var settings = ClientConfig.wirelessTerminal;
            settings.legacyAutoUpload = !settings.legacyAutoUpload;
            if (!settings.legacyAutoUpload) pendingAutoPlace = false;
            ConfigLoader.saveClient();
            return;
        }
        if (button == routingUploadButton) {
            var settings = ClientConfig.wirelessTerminal;
            settings.autoOpenPatternRouting = !settings.autoOpenPatternRouting;
            if (!settings.autoOpenPatternRouting) PatternRoutingPanel.INSTANCE.hide();
            ConfigLoader.saveClient();
            return;
        }
        if (button == pinStateButton) {
            int craftingRows = patternContainer.visibleCraftingPinRows();
            int playerRows = patternContainer.visiblePlayerPinRows();
            int change = Mouse.isButtonDown(1) ? -1 : 1;
            if (isCtrlKeyDown()) {
                craftingRows += change;
            } else {
                playerRows += change;
            }
            patternContainer.requestPinRows(craftingRows, playerRows);
            synchronizeNativePinRows();
            updateItemGeometry();
            configureItemPanel();
            layoutButtons();
            return;
        }
        if (button == craftingModeButton || button == processing4ModeButton) {
            boolean switchToCrafting = !isWorkbenchView();
            if (patternContainer.arcaneModeSync.get()) {
                patternContainer.arcaneWorkbenchViewSync.set(switchToCrafting);
            } else {
                if (!switchToCrafting) patternContainer.requestProcessingGridSize(4);
                patternContainer.craftingModeSync.set(switchToCrafting);
            }
            layoutPatternExtension();
            return;
        }
        if (button == switchToCraftingButton) {
            AEBaseGui.setSwitchingGuis(true);
            NetWorkHandler.sendToServer(new SwitchGuisPacket(WirelessTerminalGuiType.WirelessCraftingTerminal));
            return;
        }
        if (button == craftingStatusButton) {
            // Use AE2's native sub-GUI path so QuickEncodingTerminalContainer#createPrimaryGui is attached to the
            // crafting-status container. The legacy custom packet cannot establish this native parent/return link.
            NetworkHandler.instance.sendToServer(new PacketSwitchGuis(GuiBridge.GUI_CRAFTING_STATUS));
            return;
        }
        if (button == encodeButton) {
            pendingAutoPlace = false;
            InterfacePatternTarget target = interfaceTerminal.highlightedTarget();
            if (ClientConfig.wirelessTerminal.legacyAutoUpload && target != null
                && isAltDown()
                && !isShiftKeyDown()
                && !isCtrlKeyDown()) {
                patternContainer.requestEncodeAndPlacePattern(target);
            } else if (isShiftKeyDown()) {
                patternContainer.quickEncodeAndMoveToInventoryAction.send(isCtrlKeyDown());
            } else {
                patternContainer.quickEncodeAction.send();
            }
            return;
        }
        if (interfaceButtons.contains(button)) {
            boolean changesTerminalStyle = button instanceof GuiImgButton image
                && image.getSetting() == Settings.TERMINAL_STYLE;
            interfaceTerminal.perform(button);
            if (changesTerminalStyle) {
                reinitializePreservingUiState(() -> setWorldAndResolution(mc, width, height), true);
            }
            return;
        }
        if (button == keepNonConsumablesButton) {
            patternContainer.requestKeepNonConsumables(!shouldKeepNonConsumables());
            updateNonConsumablesButton();
            return;
        }
        if (button == combineEnabledButton || button == combineDisabledButton) {
            patternContainer.requestCombine(!patternContainer.isCombineEnabled());
            layoutPatternSlots();
            return;
        }
        if (button == prioritizeEnabledButton || button == prioritizeDisabledButton) {
            boolean sortOnly = isShiftKeyDown();
            patternContainer.requestPrioritizeFluids(
                sortOnly ? patternContainer.isPrioritizeFluidsEnabled() : !patternContainer.isPrioritizeFluidsEnabled(),
                sortOnly);
            layoutPatternSlots();
            return;
        }
        if (button == clearBtn) forgetRecipeTransfer();
        super.actionPerformed(button);
    }

    @Override
    protected void mouseClicked(int mouseX, int mouseY, int button) {
        currentMouseX = mouseX;
        currentMouseY = mouseY;
        if (isOverRecipePoolPopup(mouseX, mouseY)) {
            suppressExtensionVanillaClick(button);
            List<GuiButton> popupButtons = new ArrayList<>(buttonList);
            popupButtons.removeIf(candidate -> !PatternRoutingPanel.INSTANCE.ownsButton(candidate));
            dispatchContainerClick(mouseX, mouseY, button, popupButtons, false);
            return;
        }
        if (ModList.AE2ConvenienceFeatures.isModLoaded()) layoutItemPanelSlots();
        draggedStorageSlots.clear();
        storageShiftDrag = false;
        FloatingPanel panel = panelAt(mouseX, mouseY);
        int interfaceX = interfacePanel.logicalX(mouseX);
        int interfaceY = interfacePanel.logicalY(mouseY);
        if (interfacePanel.overHandle(mouseX, mouseY)) {
            consumedInterfaceClickButton = button;
            return;
        }
        if (panel == null && button == 0
            && viewCellPageButtonVisible()
            && isOverViewCellPageButton(interfaceX, interfaceY)) {
            consumedInterfaceClickButton = button;
            showingLegacyViewCells = !showingLegacyViewCells;
            layoutContainerSlots();
            return;
        }
        if (panel != null) {
            frontPanel = panel;
            interfaceTerminal.clearSearchFocus();
            if (button == 0 && panel.overHandle(mouseX, mouseY)) {
                draggingPanel = panel;
                panelDragOffsetX = mouseX - panel.x;
                panelDragOffsetY = mouseY - panel.y;
                return;
            }
            if (clickFloatingButton(panel, mouseX, mouseY, button)) return;
        }
        if (panel == null && (button == 0 || button == 1)) {
            for (GuiButton settingButton : interfaceSettingButtons) {
                if (!settingButton.mousePressed(mc, interfaceX, interfaceY)) continue;
                settingButton.func_146113_a(mc.getSoundHandler());
                consumedInterfaceClickButton = button;
                actionPerformed(settingButton);
                return;
            }
        }
        int patternSide = patternScrollSide(mouseX, mouseY, true);
        if (button == 0 && patternSide >= 0) {
            draggingPatternScrollBar = patternSide;
            dragPatternScrollBar(mouseY);
            return;
        }
        // This tab is deliberately placed partly above the central GUI. Dispatch
        // it explicitly before the embedded interface viewport and GuiContainer
        // outside-click handling get a chance to consume the click.
        if (panel == null && button == 0
            && craftingStatusButton != null
            && craftingStatusButton.mousePressed(mc, interfaceX, interfaceY)) {
            craftingStatusButton.func_146113_a(mc.getSoundHandler());
            actionPerformed(craftingStatusButton);
            return;
        }
        if (panel == null && button == 0 && interfaceTerminal.clickScrollBar(interfaceX, interfaceY)) {
            ((AccessorGuiScrollbar) getScrollBar()).setIsLatestClickOnScrollbar(false);
            draggingInterfaceScrollBar = true;
            return;
        }
        if (button == 0 && clickStorageScrollBar(mouseX, mouseY)) {
            draggingStorageScrollBar = true;
            return;
        }
        if ((button == 0 || button == 1) && panel != null) {
            // Floating GUI space can be outside the vanilla container rectangle.
            suppressExtensionVanillaClick(button);
        }
        // GuiPatternTerm checks virtual slots before real container slots. In
        // this composite layout the two pattern inventory slots sit outside the
        // native central GUI, so dispatch their real slot click before the
        // virtual-slot handler gets a chance to consume it.
        if (panel == patternPanel && (button == 0 || button == 1)) {
            for (Object value : inventorySlots.inventorySlots) {
                if (!(value instanceof SlotRestrictedInput slot)) continue;
                if (slot.getItemType() != SlotRestrictedInput.PlacableItemType.BLANK_PATTERN
                    && slot.getItemType() != SlotRestrictedInput.PlacableItemType.ENCODED_PATTERN) continue;
                int x = guiLeft + slot.xDisplayPosition;
                int y = guiTop + slot.yDisplayPosition;
                int logicalX = patternPanel.logicalX(mouseX);
                int logicalY = patternPanel.logicalY(mouseY);
                if (logicalX >= x && logicalX < x + 16 && logicalY >= y && logicalY < y + 16) {
                    int action = button | (isShiftKeyDown() ? 2 : 0);
                    if (slot.getItemType() == SlotRestrictedInput.PlacableItemType.ENCODED_PATTERN) {
                        if (mc.thePlayer.inventory.getItemStack() != null && !isShiftKeyDown()) forgetRecipeTransfer();
                        suppressExtensionVanillaClick(button);
                        patternContainer.takeEncodedPatternAction.send(action);
                        return;
                    }
                    suppressExtensionVanillaClick(button);
                    patternContainer.takeBlankPatternAction.send(action);
                    return;
                }
            }
        }
        if (panel == null && isInsideInterfacePanel(mouseX, mouseY)) {
            if (interfaceTerminal.isInsideViewport(interfaceX, interfaceY)
                && !interfaceTerminal.hasCurrentEntryHitBoxes()) {
                // Wheel and pattern updates can be processed before the next frame positions the rows.
                consumedInterfaceClickButton = button;
                return;
            }
            if (interfaceTerminal.clickEntryOption(interfaceX, interfaceY, button)) return;
            InterfacePatternTarget target = interfaceTerminal.patternSlotAt(interfaceX, interfaceY);
            if (target != null && (button == 0 || button == 1) && !isCtrlKeyDown()) {
                interfaceTerminal.freezeSearchResults();
                patternContainer.requestInterfacePatternClick(target, isShiftKeyDown());
                return;
            }
            if (interfaceTerminal.click(interfaceX, interfaceY, button)) return;
        }
        List<GuiButton> candidates = panel == null ? centralButtons() : new ArrayList<>();
        candidates.removeIf(PatternRoutingPanel.INSTANCE::ownsButton);
        dispatchContainerClick(mouseX, mouseY, button, candidates, panel == null);
    }

    private void dispatchContainerClick(int mouseX, int mouseY, int button, List<GuiButton> candidates,
        boolean useInterfaceCoordinates) {
        List<GuiButton> allButtons = buttonList;
        int layoutVersion = guiLayoutVersion;
        buttonList = candidates;
        getScrollBar().setLeft(-9000);
        interfaceInput = useInterfaceCoordinates;
        try {
            super.mouseClicked(containerMouseX(mouseX), containerMouseY(mouseY), button);
        } finally {
            interfaceInput = false;
            if (guiLayoutVersion == layoutVersion) buttonList = allButtons;
            updateItemScrollBar();
        }
    }

    private boolean clickFloatingButton(FloatingPanel panel, int mouseX, int mouseY, int mouseButton) {
        if (mouseButton != 0 && mouseButton != 1) return false;
        if (panel == patternPanel
            && handleFluidCraftingControlClick(panel.logicalX(mouseX), panel.logicalY(mouseY), mouseButton))
            return true;
        for (GuiButton button : panel == itemPanel ? storageButtons : patternButtons) {
            if (!isPanelButtonPressed(button, mouseX, mouseY)) continue;
            ActionPerformedEvent.Pre event = new ActionPerformedEvent.Pre(this, button, buttonList);
            if (!MinecraftForge.EVENT_BUS.post(event)) {
                event.button.func_146113_a(mc.getSoundHandler());
                actionPerformed(event.button);
                if (mc.currentScreen == this)
                    MinecraftForge.EVENT_BUS.post(new ActionPerformedEvent.Post(this, event.button, buttonList));
            }
            return true;
        }
        return false;
    }

    public boolean isPanelButtonPressed(GuiButton button, int mouseX, int mouseY) {
        if (interfaceInput) return false;
        FloatingPanel panel = panelAt(mouseX, mouseY);
        return panel != null && !panel.overHandle(mouseX, mouseY)
            && !isOverRecipePoolPopup(mouseX, mouseY)
            && (panel == itemPanel ? storageButtons : patternButtons).contains(button)
            && button.mousePressed(mc, panel.logicalX(mouseX), panel.logicalY(mouseY));
    }

    public void clickStorageSearch(MEGuiTextField search, int mouseX, int mouseY, int button) {
        if (!interfaceInput && !isOverRecipePoolPopup(mouseX, mouseY)
            && panelAt(mouseX, mouseY) == itemPanel
            && !itemPanel.overHandle(mouseX, mouseY)) {
            search.mouseClicked(itemPanel.logicalX(mouseX), itemPanel.logicalY(mouseY), button);
        } else {
            search.setFocused(false);
        }
    }

    private boolean handleFluidCraftingControlClick(int mouseX, int mouseY, int mouseButton) {
        if (isWorkbenchView() || mouseButton != 0 && mouseButton != 1) return false;
        if (isOverHalfSizeButton(keepNonConsumablesButton, mouseX, mouseY)) {
            actionPerformed(keepNonConsumablesButton);
            return true;
        }
        if (isOverHalfSizeButton(combineEnabledButton, mouseX, mouseY)) {
            patternContainer.requestCombine(!patternContainer.isCombineEnabled());
            layoutPatternSlots();
            return true;
        }
        if (isOverHalfSizeButton(prioritizeEnabledButton, mouseX, mouseY)) {
            boolean sortOnly = isShiftKeyDown();
            patternContainer.requestPrioritizeFluids(
                sortOnly ? patternContainer.isPrioritizeFluidsEnabled() : !patternContainer.isPrioritizeFluidsEnabled(),
                sortOnly);
            layoutPatternSlots();
            return true;
        }
        return false;
    }

    private static boolean isOverHalfSizeButton(GuiButton button, int mouseX, int mouseY) {
        return button != null && mouseX >= button.xPosition
            && mouseX < button.xPosition + 8
            && mouseY >= button.yPosition
            && mouseY < button.yPosition + 8;
    }

    private boolean replaceProcessingInput(VirtualMESlot slot, int mouseButton) {
        if (!(slot instanceof VirtualMEPatternSlot input) || input.isHidden()
            || recipeInputs.isEmpty()
            || mouseButton != 0 && mouseButton != 1
            || isCtrlKeyDown()
            || isWorkbenchView()) return false;
        int index = input.getSlotIndex();
        if (craftingSlots == null || index < 0 || index >= craftingSlots.length || craftingSlots[index] != input)
            return false;
        var replacement = QuickTerminalRecipeTransferHandler
            .manualAlternative(recipeInputs, input.getAEStack(), getStackFromHand());
        if (replacement == null) return false;
        patternContainer.inputsSync.applyAndQueueDelta(new AEStackInventoryDelta(index, replacement));
        return true;
    }

    @Override
    protected void handleDragVirtualSlot(VirtualMESlot slot, int mouseButton) {
        if (!replaceProcessingInput(slot, mouseButton)) super.handleDragVirtualSlot(slot, mouseButton);
        validateOutputChance(slot);
    }

    @Override
    protected boolean handleVirtualSlotClick(VirtualMESlot slot, int mouseButton) {
        if (replaceProcessingInput(slot, mouseButton)) {
            suppressExtensionVanillaClick(mouseButton);
            return true;
        }
        IAEStack<?> monitorTarget = slot instanceof VirtualMEMonitorableSlot ? slot.getAEStack() : null;
        if (monitorTarget instanceof IAEItemStack item) monitorTarget = Platform.convertStack(item);
        if (mouseButton == 0 && !isShiftKeyDown()
            && monitorTarget != null
            && monitorTarget.isFluid()
            && mc.thePlayer.inventory.getItemStack() == null) {
            patternContainer.requestFillOneFluidUnit(new StorageFluidRequest(monitorTarget, isCtrlKeyDown()));
            suppressExtensionVanillaClick(mouseButton);
            return true;
        }
        if (mouseButton == 1 && !isShiftKeyDown()
            && monitorTarget != null
            && monitorTarget.isFluid()
            && mc.thePlayer.inventory.getItemStack() == null) {
            patternContainer.requestStoreOneFluidUnit(new StorageFluidRequest(monitorTarget, isCtrlKeyDown()));
            suppressExtensionVanillaClick(mouseButton);
            return true;
        }
        if (mouseButton == 1000101 && monitorTarget != null && monitorTarget.isFluid()) {
            patternContainer.requestCraftFluid(new StorageFluidRequest(monitorTarget));
            suppressExtensionVanillaClick(mouseButton);
            return true;
        }
        boolean handled = super.handleVirtualSlotClick(slot, mouseButton);
        if (handled && mouseButton == 0
            && isShiftKeyDown()
            && slot instanceof VirtualMEMonitorableSlot monitorable
            && !(slot instanceof VirtualMEPinSlot)
            && monitorable.getAEStack() instanceof IAEItemStack) {
            storageShiftDrag = true;
            draggedStorageSlots.add(monitorable);
        }
        if (slot instanceof VirtualMEPatternSlot) {
            validateOutputChance(slot);
            // AEBaseGui applies phantom pattern-slot clicks but returns false.
            // The encoder sits outside the native container rectangle, so the
            // same click must not continue as an outside-slot (-999) drop.
            suppressExtensionVanillaClick(mouseButton);
            return true;
        }
        if (handled && slot instanceof VirtualMEMonitorableSlot) suppressExtensionVanillaClick(mouseButton);
        return handled;
    }

    @Override
    protected void handleMouseClick(Slot slot, int slotIdx, int clickedButton, int clickType) {
        if (slotIdx == -999 && isEncoderSlot(slot) && !isPatternInventorySlot(slot)) {
            slotIdx = slot.slotNumber;
            if (clickType == 4) clickType = isShiftKeyDown() ? 1 : 0;
        }
        boolean extensionDuplicate = slotIdx == -999 || slot instanceof SlotRestrictedInput restricted
            && (restricted.getItemType() == SlotRestrictedInput.PlacableItemType.BLANK_PATTERN
                || restricted.getItemType() == SlotRestrictedInput.PlacableItemType.ENCODED_PATTERN);
        if (extensionDuplicate && clickedButton == suppressExtensionButton) {
            return;
        }
        if (clickType == 1 && slot instanceof AppEngSlot playerSlot
            && playerSlot.isPlayerSide()
            && playerSlot.getHasStack()
            && playerSlot.getStack()
                .getItem() instanceof ICraftingPatternItem
            && patternContainer.getEncodedPatternOutput() == null) forgetRecipeTransfer();
        if (clickType == 2 && slot instanceof SlotRestrictedInput target
            && target.getItemType() == SlotRestrictedInput.PlacableItemType.ENCODED_PATTERN) forgetRecipeTransfer();
        super.handleMouseClick(slot, slotIdx, clickedButton, clickType);
    }

    @Override
    protected void mouseMovedOrUp(int mouseX, int mouseY, int state) {
        currentMouseX = mouseX;
        currentMouseY = mouseY;
        if (state == 0 && draggingPanel != null) {
            finishPanelDrag();
            return;
        }
        if (state >= 0 && state == consumedInterfaceClickButton) {
            consumedInterfaceClickButton = -1;
            return;
        }
        if (state == 0 && draggingPatternScrollBar >= 0) {
            draggingPatternScrollBar = -1;
            return;
        }
        interfaceInput = isUncoveredInterface(mouseX, mouseY);
        try {
            super.mouseMovedOrUp(containerMouseX(mouseX), containerMouseY(mouseY), state);
        } finally {
            interfaceInput = false;
        }
        if (draggingStorageScrollBar && state == 0) {
            ((AccessorGuiScrollbar) getScrollBar()).setIsLatestClickOnScrollbar(false);
            draggingStorageScrollBar = false;
        }
        if (draggingInterfaceScrollBar && state == 0) {
            interfaceTerminal.stopDraggingScrollBar();
            draggingInterfaceScrollBar = false;
        }
        if (state == 0) {
            storageShiftDrag = false;
            draggedStorageSlots.clear();
        }
        if (state == suppressExtensionButton) {
            suppressExtensionButton = -1;
        }
    }

    @Override
    protected void mouseClickMove(int mouseX, int mouseY, int button, long timeSinceLastClick) {
        currentMouseX = mouseX;
        currentMouseY = mouseY;
        if (button == 0 && draggingPanel != null) {
            draggingPanel.moveWithinAnchorTravel(mouseX - panelDragOffsetX, mouseY - panelDragOffsetY);
            return;
        }
        if (button == consumedInterfaceClickButton) {
            return;
        }
        if (draggingPatternScrollBar >= 0 && button == 0) {
            dragPatternScrollBar(mouseY);
            return;
        }
        if (draggingStorageScrollBar && button == 0) {
            updateItemScrollBar();
            getScrollBar().clickMove(itemPanel.logicalY(mouseY) - guiTop);
            rememberItemScrollPosition();
            return;
        }
        if (draggingInterfaceScrollBar && button == 0) {
            interfaceTerminal.dragScrollBar(interfacePanel.logicalY(mouseY));
            return;
        }
        handleStorageShiftDrag(mouseX, mouseY, button);
        interfaceInput = isUncoveredInterface(mouseX, mouseY);
        try {
            super.mouseClickMove(containerMouseX(mouseX), containerMouseY(mouseY), button, timeSinceLastClick);
        } finally {
            interfaceInput = false;
        }
    }

    private int containerMouseX(int mouseX) {
        return interfaceInput ? interfacePanel.logicalX(mouseX) : mouseX;
    }

    private int containerMouseY(int mouseY) {
        return interfaceInput ? interfacePanel.logicalY(mouseY) : mouseY;
    }

    private void handleStorageShiftDrag(int mouseX, int mouseY, int button) {
        if (!storageShiftDrag || button != 0 || !isShiftKeyDown() || monitorableSlots == null) return;
        for (VirtualMEMonitorableSlot slot : monitorableSlots) {
            if (slot == null || !isPanelVirtualSlotHovered(slot, mouseX - guiLeft + 1, mouseY - guiTop + 1)
                || draggedStorageSlots.contains(slot)) continue;
            if (!(slot.getAEStack() instanceof IAEItemStack stack) || stack.getStackSize() <= 0L) return;
            draggedStorageSlots.add(slot);
            ((AEBaseContainer) inventorySlots).setTargetStack(stack);
            NetworkHandler.instance.sendToServer(new PacketMonitorableAction(MonitorableAction.SHIFT_CLICK, -1));
            return;
        }
    }

    @Override
    public void onGuiClosed() {
        finishPanelDrag();
        interfaceTerminal.rememberSearchText();
        super.onGuiClosed();
    }

    private void suppressExtensionVanillaClick(int button) {
        suppressExtensionButton = button;
    }

    private boolean clickStorageScrollBar(int mouseX, int mouseY) {
        if (panelAt(mouseX, mouseY) != itemPanel) return false;
        updateItemScrollBar();
        int relativeX = itemPanel.logicalX(mouseX) - guiLeft;
        int relativeY = itemPanel.logicalY(mouseY) - guiTop;
        if (!getScrollBar().contains(relativeX, relativeY)) return false;
        getScrollBar().click(this, relativeX, relativeY);
        rememberItemScrollPosition();
        return true;
    }

    @Override
    protected boolean mouseWheelEvent(int mouseX, int mouseY, int wheel) {
        if (PatternRoutingPanel.INSTANCE.onWheel(this, mouseX, mouseY, wheel)) return true;
        currentMouseX = mouseX;
        currentMouseY = mouseY;
        if (isOverRecipePoolPopup(mouseX, mouseY)) return false;
        FloatingPanel panel = panelAt(mouseX, mouseY);
        if (wheel != 0 && (panel == null || interfacePanel.overHandle(mouseX, mouseY))
            && interfacePanel.captureZoomWheel(mouseX, mouseY)) {
            changeInterfaceScale(wheel);
            return true;
        }
        if (panel != null && panel.overHandle(mouseX, mouseY)) {
            if (wheel != 0 && panel.zoom(wheel, mouseX, mouseY)) {
                frontPanel = panel;
                ConfigLoader.saveClient();
            }
            return true;
        }
        if (ModList.AE2ConvenienceFeatures.isModLoaded()) layoutItemPanelSlots();
        if (isShiftKeyDown() && QuickTerminalRecipeTransferHandler.cycleRecipeIngredient(this, recipeInputs, wheel))
            return true;
        int patternSide = patternScrollSide(mouseX, mouseY, false);
        if (patternSide >= 0 && !isCtrlKeyDown() && !isShiftKeyDown()) {
            setPatternScroll(patternSide, patternScrollRows[patternSide] - Integer.signum(wheel));
            return true;
        }
        if (handleStorageTransferWheel(wheel)) return true;
        if (panel == itemPanel) {
            if (super.mouseWheelEvent(mouseX, mouseY, wheel)) return true;
            updateItemScrollBar();
            getScrollBar().wheel(wheel);
            rememberItemScrollPosition();
            return true;
        }
        if (panel == patternPanel) return true;
        int interfaceX = interfacePanel.logicalX(mouseX);
        if (interfaceX >= guiLeft && interfaceX < guiLeft + xSize) {
            // AEBaseGui's fallback only checks the central GUI's broad X range,
            // so an unhandled wheel event here would incorrectly move the ME
            // storage scrollbar. Keep the two embedded panels independent.
            interfaceTerminal.wheel(interfaceX, interfacePanel.logicalY(mouseY), wheel);
            return true;
        }
        if (mouseX >= guiLeft && mouseX < guiLeft + xSize) return true;
        return super.mouseWheelEvent(mouseX, mouseY, wheel);
    }

    private void changeInterfaceScale(int wheel) {
        int upper = MathHelper.clamp_int(
            (int) (interfaceScaleLimit(xSize) * 100),
            PanelLayout.MIN_SCALE_PERCENT,
            PanelLayout.MAX_SCALE_PERCENT);
        int current = Math.min(configuredInterfaceScale, upper);
        int next = MathHelper
            .clamp_int(current + Integer.signum(wheel) * PANEL_SCALE_STEP, PanelLayout.MIN_SCALE_PERCENT, upper);
        if (next == current) return;
        ClientConfig.wirelessTerminal.interfacePanelScalePercent = next;
        if (configuredInterfaceScale > 100 || next > 100) {
            reinitializePreservingUiState(() -> setWorldAndResolution(mc, width, height), true);
        } else {
            configuredInterfaceScale = next;
            interfacePanel.layout(Math.min(next / 100.0F, interfaceScaleLimit(xSize)));
            layoutPatternPanel();
        }
        ConfigLoader.saveClient();
    }

    private void drawPatternScrollBars(int left, int top) {
        for (int side = 0; side < 2; side++) {
            int x = left + patternScrollX(side);
            int y = top + PATTERN_PROCESSING_GRID_Y;
            int thumb = y + Math.round(patternScrollRows[side] * 55.0F / PATTERN_SCROLL_MAX);
            drawTexturedModalRect(x + 1, thumb, PATTERN_SCROLL_THUMB_UV_X, 0, 6, 15);
        }
    }

    private static int patternScrollX(int side) {
        return side == 0 ? PATTERN_INPUT_SCROLL_X : PATTERN_OUTPUT_SCROLL_X;
    }

    /** Resolves each viewport separately so input scrolling never moves outputs or ME storage. */
    private int patternScrollSide(int mouseX, int mouseY, boolean trackOnly) {
        if (isWorkbenchView() || panelAt(mouseX, mouseY) != patternPanel) return -1;
        int x = patternPanel.logicalX(mouseX) - guiLeft - PATTERN_PANEL_X;
        int y = patternPanel.logicalY(mouseY) - guiTop - patternPanelY();
        if (y < PATTERN_PROCESSING_GRID_Y - 1 || y >= PATTERN_PROCESSING_GRID_Y + 71) return -1;
        for (int side = 0; side < 2; side++) {
            int minX = trackOnly ? patternScrollX(side)
                : (side == 0 ? PATTERN_PROCESSING_INPUT_X : PATTERN_PROCESSING_OUTPUT_X);
            int maxX = patternScrollX(side) + 8;
            if (x >= minX && x < maxX) return side;
        }
        return -1;
    }

    private void dragPatternScrollBar(int mouseY) {
        int y = patternPanel.logicalY(mouseY) - guiTop - patternPanelY() - PATTERN_PROCESSING_GRID_Y - 7;
        setPatternScroll(draggingPatternScrollBar, Math.round(y * PATTERN_SCROLL_MAX / 55.0F));
    }

    private void setPatternScroll(int side, int row) {
        patternScrollRows[side] = Math.max(0, Math.min(PATTERN_SCROLL_MAX, row));
        layoutPatternSlots();
    }

    private boolean handleStorageTransferWheel(int wheel) {
        if (wheel == 0 || !isCtrlKeyDown() && !isShiftKeyDown()) return false;
        VirtualMESlot slot = getVirtualMESlotUnderMouse();
        if (!(slot instanceof VirtualMEMonitorableSlot)) return false;

        if (isCtrlKeyDown()) return handleStorageBackpackWheel(slot, wheel);

        // Shift keeps AE2's cursor-stack behavior: one item per wheel step.
        MonitorableAction direction = wheel > 0 ? MonitorableAction.ROLL_DOWN : MonitorableAction.ROLL_UP;
        if (direction == MonitorableAction.ROLL_DOWN && mc.thePlayer.inventory.getItemStack() == null) return false;
        if (direction == MonitorableAction.ROLL_UP && !(slot.getAEStack() instanceof IAEItemStack)) return false;

        ((AEBaseContainer) inventorySlots).setTargetStack(slot.getAEStack());
        for (int step = 0; step < Math.abs(wheel); step++) {
            NetworkHandler.instance.sendToServer(new PacketMonitorableAction(direction, -1));
        }
        return true;
    }

    /**
     * Ctrl-wheel transfers between ME and the player inventory: scrolling out
     * withdraws one full stack, while scrolling in stores one matching item.
     */
    private boolean handleStorageBackpackWheel(VirtualMESlot slot, int wheel) {
        if (!(slot.getAEStack() instanceof IAEItemStack target)) return false;

        if (wheel < 0) {
            ((AEBaseContainer) inventorySlots).setTargetStack(target);
            for (int step = 0; step < Math.abs(wheel); step++) {
                NetworkHandler.instance.sendToServer(new PacketMonitorableAction(MonitorableAction.SHIFT_CLICK, -1));
            }
            return true;
        }

        ItemStack wanted = target.getItemStack();
        if (wanted == null) return false;
        for (Object candidate : inventorySlots.inventorySlots) {
            if (!(candidate instanceof AppEngSlot playerSlot) || !playerSlot.isPlayerSide()) continue;
            ItemStack stored = playerSlot.getStack();
            if (stored == null || !Platform.isSameItemPrecise(wanted, stored)) continue;
            patternContainer.requestStoreOneFromInventory(playerSlot.slotNumber);
            return true;
        }
        return false;
    }

    private void updateFluidCraftingButtonVisibility() {
        boolean processing = !isWorkbenchView();
        if (combineEnabledButton != null)
            combineEnabledButton.visible = processing && patternContainer.isCombineEnabled();
        if (combineDisabledButton != null)
            combineDisabledButton.visible = processing && !patternContainer.isCombineEnabled();
        if (prioritizeEnabledButton != null)
            prioritizeEnabledButton.visible = processing && patternContainer.isPrioritizeFluidsEnabled();
        if (prioritizeDisabledButton != null)
            prioritizeDisabledButton.visible = processing && !patternContainer.isPrioritizeFluidsEnabled();
        updateNonConsumablesButton();
    }

    private void updateNonConsumablesButton() {
        if (keepNonConsumablesButton == null) return;
        keepNonConsumablesButton.visible = !isWorkbenchView();
        keepNonConsumablesButton.set(shouldKeepNonConsumables() ? ItemSubstitution.ENABLED : ItemSubstitution.DISABLED);
    }

    @Override
    protected void keyTyped(char character, int key) {
        if (PatternRoutingPanel.INSTANCE.onKey(this, character, key)) return;
        if (interfaceTerminal.handleSearchKey(character, key)) return;
        super.keyTyped(character, key);
    }

    private boolean isOverRecipePoolPopup(int mouseX, int mouseY) {
        return PatternRoutingPanel.INSTANCE.overlaps(this, mouseX, mouseY, 1, 1);
    }

    int routingRightEdge() {
        return Math.max(interfacePanel.screenX(guiLeft + xSize), Math.max(itemPanel.right(), patternPanel.right())) + 4;
    }

    int routingRightEdgeBelowPattern() {
        return Math.max(interfacePanel.screenX(guiLeft + xSize), itemPanel.right()) + 4;
    }

    int routingPatternBottom() {
        return patternPanel.screenY(guiTop + patternPanelY() + patternPanelTotalHeight()) + 4;
    }

    int routingLeftEdge() {
        int edge = Math.min(interfacePanel.screenX(guiLeft + BUTTON_COLUMN_X), Math.min(itemPanel.x, patternPanel.x));
        for (GuiButton button : storageButtons) {
            if (button.visible) edge = Math.min(edge, itemPanel.screenX(button.xPosition));
        }
        return edge - 4;
    }

    boolean routesImportedPatternAutomatically() {
        return pendingAutoPlace && ClientConfig.wirelessTerminal.legacyAutoUpload;
    }

    @Override
    public boolean isOverTextField(int mouseX, int mouseY) {
        if (isOverRecipePoolPopup(mouseX, mouseY) || interfacePanel.overHandle(mouseX, mouseY)) return false;
        FloatingPanel panel = panelAt(mouseX, mouseY);
        return panel == itemPanel && !itemPanel.overHandle(mouseX, mouseY)
            ? super.isOverTextField(itemPanel.logicalX(mouseX), itemPanel.logicalY(mouseY))
            : panel == null
                && interfaceTerminal.isOverTextField(interfacePanel.logicalX(mouseX), interfacePanel.logicalY(mouseY));
    }

    @Override
    public ItemStack getHoveredStack() {
        if (isOverRecipePoolPopup(currentMouseX, currentMouseY)
            || interfacePanel.overHandle(currentMouseX, currentMouseY)) return null;
        if (panelAt(currentMouseX, currentMouseY) == null && isInsideInterfacePanel(currentMouseX, currentMouseY)) {
            return interfaceTerminal.hasCurrentEntryHitBoxes() && interfaceTerminal
                .isInsideViewport(interfacePanel.logicalX(currentMouseX), interfacePanel.logicalY(currentMouseY))
                    ? interfaceTerminal.getHoveredStack()
                    : null;
        }
        return super.getHoveredStack();
    }

    @Override
    public VirtualMESlot getVirtualMESlotUnderMouse() {
        if (isOverRecipePoolPopup(currentMouseX, currentMouseY)
            || interfacePanel.overHandle(currentMouseX, currentMouseY)) return null;
        FloatingPanel panel = panelAt(currentMouseX, currentMouseY);
        if (panel == null) {
            if (isInsideInterfacePanel(currentMouseX, currentMouseY)) return null;
            VirtualMESlot hovered = super.getVirtualMESlotUnderMouse();
            return panelForSlot(hovered) == null ? hovered : null;
        }
        if (panel.overHandle(currentMouseX, currentMouseY)) return null;
        int x = panel.logicalX(currentMouseX) - guiLeft + 1;
        int y = panel.logicalY(currentMouseY) - guiTop + 1;
        List<VirtualMESlot> slots = virtualSlots();
        for (int i = slots.size() - 1; i >= 0; i--) {
            VirtualMESlot slot = slots.get(i);
            if (panelForSlot(slot) == panel && slot.isHovered(x, y)) return slot;
        }
        return null;
    }

    private List<VirtualMESlot> virtualSlots() {
        return ((AccessorAEBaseGui) (Object) this).gtnr$getVirtualSlots();
    }

    private FloatingPanel panelForSlot(VirtualMESlot slot) {
        if (slot instanceof VirtualMEMonitorableSlot) return itemPanel;
        if (slot instanceof VirtualMEPatternSlot || slot instanceof CraftableIngredientOverlaySlot) return patternPanel;
        return null;
    }

    public boolean drawPanelVirtualSlot(VirtualMESlot slot, Minecraft minecraft, int x, int y) {
        return panelForSlot(slot) == null ? slot.drawStackAndOverlay(minecraft, x, y) : slot == drawnPanelHover;
    }

    public boolean isPanelVirtualSlotHovered(VirtualMESlot slot, int x, int y) {
        if (slot.isHidden()) return false;
        FloatingPanel panel = panelForSlot(slot);
        if (interfaceInput) return panel == null && slot.isHovered(x, y);
        int mouseX = x + guiLeft - 1;
        int mouseY = y + guiTop - 1;
        FloatingPanel hovered = panelAt(mouseX, mouseY);
        if (panel == null) return hovered == null && slot.isHovered(x, y);
        return hovered == panel && !panel.overHandle(mouseX, mouseY)
            && !isOverRecipePoolPopup(mouseX, mouseY)
            && slot.isHovered(panel.logicalX(mouseX) - guiLeft + 1, panel.logicalY(mouseY) - guiTop + 1);
    }

    @Override
    public void func_146977_a(Slot slot) {
        if (!isEncoderSlot(slot) && !interfacePanel.isScaled() && slot.xDisplayPosition >= 0) {
            super.func_146977_a(slot);
        }
    }

    @Override
    protected boolean func_146978_c(int left, int top, int width, int height, int mouseX, int mouseY) {
        if (width == 16 && height == 16) {
            if (interfaceInput) {
                return left < PATTERN_PANEL_X && super.func_146978_c(left, top, width, height, mouseX, mouseY);
            }
            if (isOverRecipePoolPopup(mouseX, mouseY) || interfacePanel.overHandle(mouseX, mouseY)) return false;
            FloatingPanel panel = panelAt(mouseX, mouseY);
            if (left >= PATTERN_PANEL_X) {
                if (drawingContainer || panel != patternPanel || patternPanel.overHandle(mouseX, mouseY)) return false;
                mouseX = patternPanel.logicalX(mouseX);
                mouseY = patternPanel.logicalY(mouseY);
            } else if (panel != null) {
                return false;
            } else {
                if (drawingContainer && interfacePanel.isScaled()) return false;
                mouseX = interfacePanel.logicalX(mouseX);
                mouseY = interfacePanel.logicalY(mouseY);
            }
        }
        return super.func_146978_c(left, top, width, height, mouseX, mouseY);
    }

    private static boolean isEncoderSlot(Slot slot) {
        return slot instanceof SlotPatternTerm || isPatternInventorySlot(slot);
    }

    private static boolean isPatternInventorySlot(Slot slot) {
        if (!(slot instanceof SlotRestrictedInput restricted)) return false;
        return restricted.getItemType() == SlotRestrictedInput.PlacableItemType.BLANK_PATTERN
            || restricted.getItemType() == SlotRestrictedInput.PlacableItemType.ENCODED_PATTERN;
    }

    @Override
    protected void handleTooltip(int mouseX, int mouseY, ITooltip tip) {
        if (panelAt(mouseX, mouseY) == null && !isOverRecipePoolPopup(mouseX, mouseY))
            super.handleTooltip(mouseX, mouseY, tip);
    }

    private boolean isInsideInterfacePanel(int mouseX, int mouseY) {
        mouseX = interfacePanel.logicalX(mouseX);
        mouseY = interfacePanel.logicalY(mouseY);
        return mouseX >= guiLeft && mouseX < guiLeft + xSize && mouseY >= guiTop && mouseY < guiTop + ySize - 98;
    }

    private boolean isUncoveredInterface(int mouseX, int mouseY) {
        return panelAt(mouseX, mouseY) == null && !isOverRecipePoolPopup(mouseX, mouseY);
    }

    @Override
    public void setTextFieldValue(String displayName, int mouseX, int mouseY, ItemStack stack) {
        if (isOverRecipePoolPopup(mouseX, mouseY)) return;
        FloatingPanel panel = panelAt(mouseX, mouseY);
        int interfaceX = interfacePanel.logicalX(mouseX);
        int interfaceY = interfacePanel.logicalY(mouseY);
        if (panel == null && interfaceTerminal.isOverTextField(interfaceX, interfaceY)) {
            interfaceTerminal.setSearchFieldValue(displayName, interfaceX, interfaceY, stack);
        } else if (panel == itemPanel) {
            super.setTextFieldValue(displayName, itemPanel.logicalX(mouseX), itemPanel.logicalY(mouseY), stack);
        }
    }

    @Override
    public void postUpdate(List<PacketEntry> updates, int statusFlags) {
        interfaceTerminal.postUpdate(updates, statusFlags);
    }

    @Override
    public void postUpdate(List<IAEStack<?>> updates) {
        super.postUpdate(updates);
        updateItemScrollBar();
    }

    @Override
    public boolean hideItemPanelSlot(int x, int y, int width, int height) {
        if (PatternRoutingPanel.INSTANCE.overlaps(this, x, y, width, height)) return true;
        int buttonColumnHeight = switchToCraftingButton == null ? ySize
            : Math.max(ySize, switchToCraftingButton.yPosition + switchToCraftingButton.height - guiTop);
        if (interfacePanel.overlaps(x, y, width, height, guiLeft, guiTop, xSize, ySize) || interfacePanel
            .overlaps(x, y, width, height, guiLeft + BUTTON_COLUMN_X, guiTop, BUTTON_COLUMN_WIDTH, buttonColumnHeight)
            || interfacePanel.overlaps(
                x,
                y,
                width,
                height,
                guiLeft + VIEW_CELL_BOX_X,
                guiTop + viewCellPanelY(),
                VIEW_CELL_PANEL_WIDTH,
                VIEW_CELL_PANEL_HEIGHT)
            || itemPanel.overlaps(x, y, width, height)
            || overlapsPatternSubPanels(x, y, width, height)) return true;

        for (GuiButton button : storageButtons) {
            if (button.visible && intersects(
                x,
                y,
                width,
                height,
                itemPanel.screenX(button.xPosition),
                itemPanel.screenY(button.yPosition),
                (int) Math.ceil(button.width * itemPanel.scale()),
                (int) Math.ceil(button.height * itemPanel.scale()))) return true;
        }
        return false;
    }

    /** Repeats the original slot column while preserving both borders and the scrollbar gutter. */
    private void drawItemPanelStrip(int left, int top, int textureY, int height) {
        drawTexturedModalRect(left, top, 0, textureY, 4, height);
        for (int column = 0; column < ITEM_COLUMNS; column++) {
            drawTexturedModalRect(left + 4 + column * 18, top, 4, textureY, 18, height);
        }
        drawTexturedModalRect(left + 4 + ITEM_COLUMNS * 18, top, 76, textureY, 25, height);
    }

    private void updateItemGeometry() {
        configuredTerminalStyle = currentTerminalStyle();
        pinDisplayRows = countPinDisplayRows();
        int availableRows = Math.max(DEFAULT_ITEM_ROWS, (defaultInterfaceHeight - 36) / 18);
        itemRows = configuredTerminalStyle == TerminalStyle.TALL ? Math.max(availableRows, pinDisplayRows + 1)
            : Math.max(DEFAULT_ITEM_ROWS, pinDisplayRows + 1);
        visibleItemSlots = Math.max(ITEM_COLUMNS, (itemRows - pinDisplayRows) * ITEM_COLUMNS);
        itemPanelHeight = panelHeight(itemRows);
        itemPanelY = defaultInterfaceTop - guiTop + defaultInterfaceHeight - itemPanelHeight;
    }

    private void layoutFloatingPanels() {
        int itemX = guiLeft + ITEM_PANEL_X;
        int itemY = guiTop + itemPanelY + ITEM_PANEL_TOP;
        int toolbarLeft = itemX;
        int toolbarBottom = itemY + itemPanelHeight - ITEM_PANEL_TOP;
        for (GuiButton button : storageButtons) {
            toolbarLeft = Math.min(toolbarLeft, button.xPosition);
            toolbarBottom = Math.max(toolbarBottom, button.yPosition + button.height);
        }
        itemPanel.layout(
            itemX,
            itemY,
            ITEM_PANEL_WIDTH,
            itemPanelHeight - ITEM_PANEL_TOP,
            -ITEM_PANEL_TOP,
            itemX - toolbarLeft,
            toolbarBottom - itemY);
        layoutPatternPanel();
    }

    private void layoutPatternPanel() {
        int height = patternPanelTotalHeight();
        patternPanel.layout(
            guiLeft + PATTERN_PANEL_X,
            guiTop + patternPanelY() + PATTERN_PANEL_TOP,
            patternRecipeWidth(),
            height,
            -PATTERN_PANEL_TOP,
            0,
            height,
            CRAFTING_RECIPE_WIDTH,
            craftingPanelTotalHeight());
    }

    private FloatingPanel panelAt(int mouseX, int mouseY) {
        if (isOverFloatingPanel(frontPanel, mouseX, mouseY)) return frontPanel;
        FloatingPanel back = frontPanel == itemPanel ? patternPanel : itemPanel;
        return isOverFloatingPanel(back, mouseX, mouseY) ? back : null;
    }

    private boolean isOverFloatingPanel(FloatingPanel panel, int mouseX, int mouseY) {
        if (panel == patternPanel) {
            return panel.overHandle(mouseX, mouseY) || overlapsPatternSubPanels(mouseX, mouseY, 1, 1);
        }
        if (panel.overlaps(mouseX, mouseY, 1, 1)) return true;
        if (panel == itemPanel) {
            int x = panel.logicalX(mouseX);
            int y = panel.logicalY(mouseY);
            for (GuiButton button : storageButtons) {
                if (button.visible
                    && intersects(x, y, 1, 1, button.xPosition, button.yPosition, button.width, button.height))
                    return true;
            }
        }
        return false;
    }

    private boolean overlapsPatternSubPanels(int rectX, int rectY, int rectWidth, int rectHeight) {
        int baseX = guiLeft + PATTERN_PANEL_X;
        int baseY = guiTop + patternPanelY();
        return overlapsPatternRegion(
            rectX,
            rectY,
            rectWidth,
            rectHeight,
            baseX,
            baseY,
            patternRecipeWidth(),
            patternRecipeHeight())
            || overlapsPatternRegion(
                rectX,
                rectY,
                rectWidth,
                rectHeight,
                baseX,
                baseY + encoderBoxOffsetY(),
                ENCODER_BOX_WIDTH,
                ENCODER_BOX_HEIGHT)
            || overlapsPatternRegion(
                rectX,
                rectY,
                rectWidth,
                rectHeight,
                baseX + ENCODER_BOX_WIDTH + MODE_TAB_GAP,
                baseY + encoderBoxOffsetY(),
                MODE_TAB_WIDTH,
                MODE_TAB_HEIGHT);
    }

    private boolean overlapsPatternRegion(int rectX, int rectY, int rectWidth, int rectHeight, int logicalX,
        int logicalY, int logicalWidth, int logicalHeight) {
        float scale = patternPanel.scale();
        return intersects(
            rectX,
            rectY,
            rectWidth,
            rectHeight,
            patternPanel.screenX(logicalX),
            patternPanel.screenY(logicalY),
            (int) Math.ceil(logicalWidth * scale),
            (int) Math.ceil(logicalHeight * scale));
    }

    private void finishPanelDrag() {
        if (draggingPanel == null) return;
        FloatingPanel panel = draggingPanel;
        draggingPanel = null;
        if (panel.rememberPosition()) ConfigLoader.saveClient();
    }

    private static int panelHeight(int rows) {
        return 24 + rows * 18;
    }

    private int patternPanelY() {
        return configuredTerminalStyle == TerminalStyle.TALL ? itemPanelY : defaultInterfaceTop - guiTop;
    }

    private int patternRecipeWidth() {
        return isWorkbenchView() ? CRAFTING_RECIPE_WIDTH : PROCESSING_RECIPE_WIDTH;
    }

    private int patternRecipeHeight() {
        return isWorkbenchView() ? CRAFTING_RECIPE_HEIGHT : PROCESSING_RECIPE_HEIGHT;
    }

    private int encoderBoxOffsetY() {
        return patternRecipeHeight() + ENCODER_BOX_GAP;
    }

    private int patternPanelTotalHeight() {
        return encoderBoxOffsetY() + ENCODER_BOX_HEIGHT - PATTERN_PANEL_TOP;
    }

    private static int craftingPanelTotalHeight() {
        return CRAFTING_RECIPE_HEIGHT + ENCODER_BOX_GAP + ENCODER_BOX_HEIGHT - PATTERN_PANEL_TOP;
    }

    private int viewCellPanelY() {
        return ySize - VIEW_CELL_PANEL_BOTTOM_MARGIN;
    }

    private void drawViewCellPanel(int offsetX, int offsetY, int mouseX, int mouseY) {
        int left = offsetX + VIEW_CELL_BOX_X;
        int top = offsetY + viewCellPanelY();
        GL11.glColor4f(1, 1, 1, 1);
        mc.getTextureManager()
            .bindTexture(VIEW_CELL_PANEL);
        drawTexturedModalRect(left, top, 0, 0, VIEW_CELL_PANEL_WIDTH, VIEW_CELL_PANEL_HEIGHT);
        if (viewCellPageButtonVisible()) {
            int x = left + VIEW_CELL_PAGE_BUTTON_X;
            int y = top + VIEW_CELL_PAGE_BUTTON_Y;
            int color = isOverViewCellPageButton(mouseX, mouseY) ? 0xFFFFFFFF : 0xFFDDDDDD;
            drawRect(x, y, x + VIEW_CELL_PAGE_BUTTON_WIDTH, y + VIEW_CELL_PAGE_BUTTON_HEIGHT, 0xFF555555);
            int center = x + VIEW_CELL_PAGE_BUTTON_WIDTH / 2;
            for (int row = 0; row < 3; row++) {
                int halfWidth = showingLegacyViewCells ? row : 2 - row;
                drawRect(center - halfWidth, y + row + 2, center + halfWidth + 1, y + row + 3, color);
            }
        }
    }

    private boolean viewCellPageButtonVisible() {
        if (showingLegacyViewCells) return true;
        for (SlotRestrictedInput slot : patternContainer.getCellViewSlots()) {
            if (QuickEncodingTerminalContainer.isLegacyViewCellSlot(slot) && slot.getHasStack()) return true;
        }
        return false;
    }

    private boolean isOverViewCellPageButton(int mouseX, int mouseY) {
        return intersects(
            mouseX,
            mouseY,
            1,
            1,
            guiLeft + VIEW_CELL_BOX_X + VIEW_CELL_PAGE_BUTTON_X,
            guiTop + viewCellPanelY() + VIEW_CELL_PAGE_BUTTON_Y,
            VIEW_CELL_PAGE_BUTTON_WIDTH,
            VIEW_CELL_PAGE_BUTTON_HEIGHT);
    }

    private static TerminalStyle currentTerminalStyle() {
        return (TerminalStyle) AEConfig.instance.settings.getSetting(Settings.TERMINAL_STYLE);
    }

    private static boolean isAltDown() {
        return Keyboard.isKeyDown(Keyboard.KEY_LMENU) || Keyboard.isKeyDown(Keyboard.KEY_RMENU);
    }

    private static boolean intersects(int x, int y, int width, int height, int panelX, int panelY, int panelWidth,
        int panelHeight) {
        return width > 0 && height > 0
            && x < panelX + panelWidth
            && x + width > panelX
            && y < panelY + panelHeight
            && y + height > panelY;
    }

    private ItemRepo readItemRepo() {
        if (ITEM_REPO == null) return null;
        try {
            return (ItemRepo) ITEM_REPO.get(this);
        } catch (IllegalAccessException ignored) {
            return null;
        }
    }

    private static Field findField(Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    private static Object readField(Object owner, Field field) {
        if (owner == null || field == null) return null;
        try {
            return field.get(owner);
        } catch (IllegalAccessException ignored) {
            return null;
        }
    }

    private final class InterfacePanel {

        private static final long ZOOM_CONTINUATION_MS = 350;

        private int x;
        private int y;
        private float scale = 1;
        private int zoomMouseX;
        private int zoomMouseY;
        private long lastWheelTime = -ZOOM_CONTINUATION_MS;

        private void layout(float requested) {
            scale = Math.min(requested, (float) height / ySize);
            x = guiLeft + Math.round(xSize * (1 - scale) / 2);
            int renderedHeight = Math.round(ySize * scale);
            y = defaultInterfaceTop + Math.round((defaultInterfaceHeight - renderedHeight) / 2.0F);
            if (isScaled()) y = MathHelper.clamp_int(y, 0, Math.max(0, height - renderedHeight));
        }

        private float scale() {
            return scale;
        }

        private boolean isScaled() {
            return scale != 1;
        }

        private void applyTransform(int offsetX, int offsetY) {
            if (!isScaled()) return;
            GL11.glTranslatef(x - offsetX, y - offsetY, 0);
            GL11.glScalef(scale, scale, 1);
            GL11.glTranslatef(offsetX - guiLeft, offsetY - guiTop, 0);
        }

        private int logicalX(int screen) {
            return guiLeft + (int) Math.floor((screen - x) / scale);
        }

        private int logicalY(int screen) {
            return guiTop + (int) Math.floor((screen - y) / scale);
        }

        private int screenX(int logical) {
            return Math.round(renderedX(logical));
        }

        private int screenY(int logical) {
            return Math.round(renderedY(logical));
        }

        private float renderedX(int logical) {
            return x + (logical - guiLeft) * scale;
        }

        private float renderedY(int logical) {
            return y + (logical - guiTop) * scale;
        }

        private int handleX() {
            int handle = screenX(guiLeft + xSize) - PANEL_HANDLE_SIZE;
            while (overlapsSideHandle(itemPanel, handle) || overlapsSideHandle(patternPanel, handle)) {
                handle -= PANEL_HANDLE_SIZE;
            }
            return handle;
        }

        private boolean overlapsSideHandle(FloatingPanel panel, int handle) {
            return intersects(
                handle,
                handleY(),
                PANEL_HANDLE_SIZE,
                PANEL_HANDLE_SIZE,
                panel.handleX(),
                panel.handleY(),
                PANEL_HANDLE_SIZE,
                PANEL_HANDLE_SIZE);
        }

        private int handleY() {
            if (craftingStatusButton != null && craftingStatusButton.visible) {
                int buttonRight = screenX(craftingStatusButton.xPosition + craftingStatusButton.width);
                int buttonBottom = screenY(craftingStatusButton.yPosition + craftingStatusButton.height);
                if (buttonRight > screenX(guiLeft + xSize) - PANEL_HANDLE_SIZE && buttonBottom > y) {
                    return buttonBottom + 1;
                }
            }
            return y;
        }

        private boolean overHandle(int mouseX, int mouseY) {
            return intersects(mouseX, mouseY, 1, 1, handleX(), handleY(), PANEL_HANDLE_SIZE, PANEL_HANDLE_SIZE);
        }

        private boolean captureZoomWheel(int mouseX, int mouseY) {
            long now = Minecraft.getSystemTime();
            // The grip moves as the panel scales around its center. Keep a single scroll gesture on that grip.
            if (!overHandle(mouseX, mouseY)
                && (mouseX != zoomMouseX || mouseY != zoomMouseY || now - lastWheelTime > ZOOM_CONTINUATION_MS)) {
                return false;
            }
            zoomMouseX = mouseX;
            zoomMouseY = mouseY;
            lastWheelTime = now;
            return true;
        }

        private boolean overlaps(int rectX, int rectY, int rectWidth, int rectHeight, int logicalX, int logicalY,
            int logicalWidth, int logicalHeight) {
            int left = screenX(logicalX);
            int top = screenY(logicalY);
            return intersects(
                rectX,
                rectY,
                rectWidth,
                rectHeight,
                left,
                top,
                screenX(logicalX + logicalWidth) - left,
                screenY(logicalY + logicalHeight) - top);
        }

        private boolean scissorViewport(int viewLeft, int viewTop, int viewWidth, int viewHeight) {
            if (!isScaled()) return false;
            float guiScaleX = (float) mc.displayWidth / width;
            float guiScaleY = (float) mc.displayHeight / height;
            int left = MathHelper.clamp_int((int) Math.floor(renderedX(viewLeft) * guiScaleX), 0, mc.displayWidth);
            int right = MathHelper
                .clamp_int((int) Math.ceil(renderedX(viewLeft + viewWidth) * guiScaleX), left, mc.displayWidth);
            int bottom = MathHelper.clamp_int(
                (int) Math.floor((height - renderedY(viewTop + viewHeight)) * guiScaleY),
                0,
                mc.displayHeight);
            int top = MathHelper
                .clamp_int((int) Math.ceil((height - renderedY(viewTop)) * guiScaleY), bottom, mc.displayHeight);
            GL11.glScissor(left, bottom, right - left, top - bottom);
            return true;
        }
    }

    private final class FloatingPanel {

        private final PanelLayout preferences;
        private int logicalX;
        private int logicalY;
        private int logicalWidth;
        private int logicalHeight;
        private int titleHeight;
        private int toolbarWidth;
        private int totalHeight;
        private int anchorWidth;
        private int anchorHeight;
        private int x;
        private int y;
        private float scale = 1;

        private FloatingPanel(PanelLayout preferences) {
            this.preferences = preferences;
        }

        private void layout(int left, int top, int panelWidth, int panelHeight, int title, int toolbar,
            int fullHeight) {
            layout(left, top, panelWidth, panelHeight, title, toolbar, fullHeight, panelWidth, fullHeight);
        }

        private void layout(int left, int top, int panelWidth, int panelHeight, int title, int toolbar, int fullHeight,
            int referenceWidth, int referenceHeight) {
            logicalX = left;
            logicalY = top;
            logicalWidth = panelWidth;
            logicalHeight = panelHeight;
            titleHeight = title;
            toolbarWidth = toolbar;
            totalHeight = fullHeight;
            anchorWidth = referenceWidth;
            anchorHeight = referenceHeight;
            if (draggingPanel == this) {
                scale = Math.min(scale, fitScale());
                moveTo(x, y);
                return;
            }
            updateScale();
            if (preferences.positioned) {
                float anchorScale = anchorScale();
                int anchorX = minimumX() + Math.round(fraction(preferences.x) * anchorHorizontalTravel(anchorScale));
                int anchorY = Math.round(fraction(preferences.y) * anchorVerticalTravel(anchorScale));
                if (this == patternPanel) {
                    scale = Math.min(scale, fitScale(width - anchorX, height - anchorY, logicalWidth, totalHeight));
                }
                moveTo(anchorX, anchorY);
            } else {
                moveTo(defaultX(), top);
            }
        }

        private boolean usesDefaultPatternPosition() {
            return this == patternPanel && !preferences.positioned;
        }

        private int defaultX() {
            return usesDefaultPatternPosition()
                ? Math.max(logicalX, (int) Math.ceil(interfacePanel.renderedX(guiLeft + xSize)))
                : logicalX;
        }

        private void updateScale() {
            scale = Math.min(preferredScale(), fitScale());
        }

        private float fitScale() {
            int availableWidth = usesDefaultPatternPosition() ? Math.max(1, width - defaultX()) : width;
            if (this == itemPanel && !preferences.positioned && logicalX < toolbarWidth) {
                // The toolbar and grid round their scaled widths up separately.
                availableWidth = Math.max(1, logicalX + logicalWidth - 1);
            }
            return fitScale(availableWidth, height, logicalWidth + toolbarWidth, totalHeight);
        }

        private float fitScale(int availableWidth, int availableHeight, int fullWidth, int fullHeight) {
            float fit = Math.min((float) availableWidth / fullWidth, (float) availableHeight / fullHeight);
            // Rounding the scaled bounds up must not push an exactly fitted panel away from its anchor.
            return fit * fullWidth > availableWidth || fit * fullHeight > availableHeight ? Math.nextDown(fit) : fit;
        }

        private float preferredScale() {
            return MathHelper
                .clamp_int(preferences.scalePercent, PanelLayout.MIN_SCALE_PERCENT, PanelLayout.MAX_SCALE_PERCENT)
                / 100.0F;
        }

        private float anchorScale() {
            // Store pattern coordinates against the crafting pane at the preferred zoom in either mode.
            return this == patternPanel ? Math.min(preferredScale(), fitScale(width, height, anchorWidth, anchorHeight))
                : scale;
        }

        private float scale() {
            return scale;
        }

        private void applyTransform() {
            GL11.glTranslatef(x - guiLeft, y - guiTop, 0);
            GL11.glScalef(scale, scale, 1);
            GL11.glTranslatef(-logicalX, -logicalY, 0);
        }

        private int screenX(int logical) {
            return x + Math.round((logical - logicalX) * scale);
        }

        private int screenY(int logical) {
            return y + Math.round((logical - logicalY) * scale);
        }

        private int logicalX(int screen) {
            return logicalX + (int) Math.floor((screen - x) / scale);
        }

        private int logicalY(int screen) {
            return logicalY + (int) Math.floor((screen - y) / scale);
        }

        private int scaledWidth() {
            return (int) Math.ceil(logicalWidth * scale);
        }

        private int right() {
            return x + scaledWidth();
        }

        private int handleX() {
            return right() - PANEL_HANDLE_SIZE;
        }

        private int handleY() {
            return screenY(logicalY + titleHeight);
        }

        private boolean overHandle(int mouseX, int mouseY) {
            return intersects(mouseX, mouseY, 1, 1, handleX(), handleY(), PANEL_HANDLE_SIZE, PANEL_HANDLE_SIZE);
        }

        private boolean overlaps(int rectX, int rectY, int rectWidth, int rectHeight) {
            return intersects(
                rectX,
                rectY,
                rectWidth,
                rectHeight,
                x,
                y,
                scaledWidth(),
                (int) Math.ceil(logicalHeight * scale));
        }

        private int minimumX() {
            return (int) Math.ceil(toolbarWidth * scale);
        }

        private int horizontalTravel() {
            return Math.max(0, width - scaledWidth() - minimumX());
        }

        private int verticalTravel() {
            return Math.max(0, height - (int) Math.ceil(totalHeight * scale));
        }

        private int anchorHorizontalTravel(float anchorScale) {
            return Math.max(0, width - (int) Math.ceil(anchorWidth * anchorScale) - minimumX());
        }

        private int anchorVerticalTravel(float anchorScale) {
            return Math.max(0, height - (int) Math.ceil(anchorHeight * anchorScale));
        }

        private void moveTo(int left, int top) {
            int minX = minimumX();
            x = MathHelper.clamp_int(left, minX, minX + horizontalTravel());
            y = MathHelper.clamp_int(top, 0, verticalTravel());
        }

        private void moveWithinAnchorTravel(int left, int top) {
            if (this == patternPanel) {
                float anchorScale = anchorScale();
                left = Math.min(left, anchorHorizontalTravel(anchorScale));
                top = Math.min(top, anchorVerticalTravel(anchorScale));
            }
            moveTo(left, top);
        }

        private boolean zoom(int wheel, int mouseX, int mouseY) {
            int available = (int) Math.floor(fitScale() * 100);
            if (available < PanelLayout.MIN_SCALE_PERCENT) return false;
            int current = Math.min(Math.round(scale * 100), available);
            if (wheel < 0 && current <= PanelLayout.MIN_SCALE_PERCENT) return false;
            int maximum = Math.min(available, PanelLayout.MAX_SCALE_PERCENT);
            int next = MathHelper
                .clamp_int(current + Integer.signum(wheel) * PANEL_SCALE_STEP, PanelLayout.MIN_SCALE_PERCENT, maximum);
            if (next == current) return false;
            int gripOffset = mouseX - handleX();
            int gripOffsetY = mouseY - handleY();
            preferences.scalePercent = next;
            updateScale();
            if (usesDefaultPatternPosition()) {
                moveTo(defaultX(), logicalY);
            } else {
                moveWithinAnchorTravel(
                    mouseX - gripOffset - scaledWidth() + PANEL_HANDLE_SIZE,
                    y + mouseY - gripOffsetY - handleY());
                rememberPosition();
            }
            return true;
        }

        private boolean rememberPosition() {
            boolean positioned = preferences.positioned;
            preferences.positioned = true;
            float anchorScale = anchorScale();
            int travelX = anchorHorizontalTravel(anchorScale);
            int travelY = anchorVerticalTravel(anchorScale);
            float nextX = travelX == 0 ? preferences.x : fraction((float) (x - minimumX()) / travelX);
            float nextY = travelY == 0 ? preferences.y : fraction((float) y / travelY);
            if (positioned && preferences.x == nextX && preferences.y == nextY) return false;
            preferences.x = nextX;
            preferences.y = nextY;
            return true;
        }

        private float fraction(float value) {
            return Float.isFinite(value) ? MathHelper.clamp_float(value, 0, 1) : 0;
        }
    }

    private record OutputChance(IAEStack<?> output, String label, boolean guaranteed) {

        private OutputChance(IAEStack<?> output, int chance) {
            this(
                output,
                BigDecimal.valueOf(chance, 2)
                    .stripTrailingZeros()
                    .toPlainString() + "%",
                chance >= PositionedStack.CHANCE_FULL);
        }
    }

    private final class CraftableIngredientOverlaySlot extends VirtualMESlot {

        private final VirtualMEPatternSlot ingredientSlot;

        private CraftableIngredientOverlaySlot(VirtualMEPatternSlot ingredientSlot) {
            super(0, 0, ingredientSlot.getSlotIndex());
            this.ingredientSlot = ingredientSlot;
        }

        @Override
        public IAEStack<?> getAEStack() {
            return ingredientSlot.getAEStack();
        }

        @Override
        public boolean isHovered(int mouseX, int mouseY) {
            return false;
        }

        @Override
        public boolean drawStackAndOverlay(Minecraft minecraft, int mouseX, int mouseY) {
            IAEStack<?> ingredient = ingredientSlot.getAEStack();
            if (ingredientSlot.isHidden() || !isCraftableOnNetwork(ingredient)) return false;

            IAEStack<?> overlay = ingredient.copy();
            if (overlay.getStackSize() <= 0) overlay.setStackSize(1);
            overlay.setCraftable(true);
            overlay.drawOverlayInGui(minecraft, ingredientSlot.getX(), ingredientSlot.getY(), false, false, true, true);
            return false;
        }
    }

    private static final class ModernFluidCraftingButton extends GuiFCImgButton {

        private static final int ICON_UV_SIZE = Math.round(16F * 16F / 3F);
        private static final float ICON_SCALE = 3F / 32F;

        private final int iconIndex;

        private ModernFluidCraftingButton(String setting, String value, int iconIndex) {
            super(0, 0, setting, value);
            this.iconIndex = iconIndex;
        }

        @Override
        public void drawButton(Minecraft minecraft, int mouseX, int mouseY) {
            if (!visible) return;
            width = getWidth();
            height = getHeight();
            field_146123_n = mouseX >= xPosition && mouseY >= yPosition
                && mouseX < xPosition + width
                && mouseY < yPosition + height;
            GL11.glColor4f(enabled ? 1F : 0.5F, enabled ? 1F : 0.5F, enabled ? 1F : 0.5F, 1F);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);

            GL11.glPushMatrix();
            GL11.glTranslatef(xPosition, yPosition, 0F);
            GL11.glScalef(0.5F, 0.5F, 0.5F);
            minecraft.renderEngine.bindTexture(QuickTerminalButtonTextures.states());
            drawTexturedModalRect(0, 0, 240, 240, 16, 16);
            GL11.glPopMatrix();

            GL11.glPushMatrix();
            GL11.glTranslatef(xPosition, yPosition, 0F);
            GL11.glScalef(ICON_SCALE, ICON_SCALE, ICON_SCALE);
            minecraft.renderEngine.bindTexture(FluidCraft.resource("textures/gui/states0.png"));
            drawTexturedModalRect(
                0,
                0,
                iconIndex % 3 * ICON_UV_SIZE,
                iconIndex / 3 * ICON_UV_SIZE,
                ICON_UV_SIZE,
                ICON_UV_SIZE);
            GL11.glPopMatrix();
            mouseDragged(minecraft, mouseX, mouseY);
            GL11.glColor4f(1F, 1F, 1F, 1F);
        }
    }

    private static final class InterfaceSearchButton extends GuiImgButton {

        private InterfaceSearchButton() {
            super(0, 0, Settings.SEARCH_MODE, SearchBoxMode.MANUAL_SEARCH);
        }

        @Override
        public void drawButton(Minecraft minecraft, int mouseX, int mouseY) {
            set(
                ClientConfig.wirelessTerminal.fillSearchFromNeiRecipes ? SearchBoxMode.AUTOSEARCH
                    : SearchBoxMode.MANUAL_SEARCH);
            super.drawButton(minecraft, mouseX, mouseY);
        }

        @Override
        public String getMessage() {
            // #tr gtnr.terminal.quick.fill_search
            // # Autofill interface search from NEI recipes
            // # zh_CN 用 NEI 配方自动填充接口搜索
            String title = StatCollector.translateToLocal("gtnr.terminal.quick.fill_search");
            // #tr gtnr.terminal.quick.fill_search.on
            // # Enabled
            // # zh_CN 已开启
            String on = StatCollector.translateToLocal("gtnr.terminal.quick.fill_search.on");
            // #tr gtnr.terminal.quick.fill_search.off
            // # Disabled
            // # zh_CN 已关闭
            String off = StatCollector.translateToLocal("gtnr.terminal.quick.fill_search.off");
            // #tr gtnr.terminal.quick.fill_search.detail
            // # Fill the interface name search when importing an NEI recipe
            // # zh_CN 导入 NEI 配方时，自动填入接口名称搜索框
            String detail = StatCollector.translateToLocal("gtnr.terminal.quick.fill_search.detail");
            String status = ClientConfig.wirelessTerminal.fillSearchFromNeiRecipes ? EnumChatFormatting.GREEN + on
                : EnumChatFormatting.RED + off;
            return title + "\n" + status + "\n" + EnumChatFormatting.GRAY + detail;
        }
    }

    private static final class UploadToggleButton extends GuiImgButton {

        private static final ResourceLocation ICONS = ModList.GTNeverReset
            .getResourceLocation("textures/gui/quick_terminal/upload_toggle_icons.png");

        private final int iconX;
        private final BooleanSupplier isOn;
        private final String titleKey;
        private final String detailKey;

        private UploadToggleButton(ActionItems action, int iconX, BooleanSupplier isOn, String titleKey,
            String detailKey) {
            super(0, 0, Settings.ACTIONS, action);
            this.iconX = iconX;
            this.isOn = isOn;
            this.titleKey = titleKey;
            this.detailKey = detailKey;
        }

        @Override
        public void drawButton(Minecraft minecraft, int mouseX, int mouseY) {
            if (!visible) return;
            field_146123_n = mouseX >= xPosition && mouseY >= yPosition
                && mouseX < xPosition + width
                && mouseY < yPosition + height;
            GL11.glPushAttrib(
                GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT);
            try {
                if (enabled) {
                    ScreenColor.setGuiColor();
                } else {
                    ScreenColor.setDimmedGuiColor();
                }
                GL11.glEnable(GL11.GL_BLEND);
                OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
                minecraft.renderEngine.bindTexture(QuickTerminalButtonTextures.states());
                drawTexturedModalRect(xPosition, yPosition, 240, 240, 16, 16);
                if (enabled) ScreenColor.resetGuiColor();

                minecraft.renderEngine.bindTexture(ICONS);
                func_146110_a(
                    xPosition,
                    yPosition,
                    iconX,
                    QuickTerminalButtonTextures.isDark() ? 16 : 0,
                    16,
                    16,
                    32,
                    32);
                mouseDragged(minecraft, mouseX, mouseY);

                drawRect(xPosition + 11, yPosition + 11, xPosition + 15, yPosition + 15, 0xFF30343C);
                drawRect(
                    xPosition + 12,
                    yPosition + 12,
                    xPosition + 14,
                    yPosition + 14,
                    isOn.getAsBoolean() ? 0xFF74DA87 : 0xFFF17575);
            } finally {
                GL11.glPopAttrib();
            }
        }

        @Override
        public String getMessage() {
            boolean on = isOn.getAsBoolean();
            // #tr gtnr.terminal.quick.upload_toggle.on
            // # Enabled
            // # zh_CN 已开启
            String enabled = StatCollector.translateToLocal("gtnr.terminal.quick.upload_toggle.on");
            // #tr gtnr.terminal.quick.upload_toggle.off
            // # Disabled
            // # zh_CN 已关闭
            String disabled = StatCollector.translateToLocal("gtnr.terminal.quick.upload_toggle.off");
            String status = on ? EnumChatFormatting.GREEN + enabled : EnumChatFormatting.RED + disabled;
            return StatCollector.translateToLocal(
                titleKey) + "\n" + status + "\n" + EnumChatFormatting.GRAY + StatCollector.translateToLocal(detailKey);
        }
    }

    private static final class InterfaceSuffixButton extends GuiTabButton {

        private static final ResourceLocation ICONS = ModList.GTNeverReset
            .getResourceLocation("textures/gui/quick_terminal/suffix_toggle.png");

        private InterfaceSuffixButton() {
            super(0, 0, -1, "");
            width = 16;
            height = 16;
        }

        @Override
        public String getMessage() {
            // #tr gtnr.terminal.quick.append_suffix
            // # Append NC item suffixes
            // # zh_CN 追加不消耗物品后缀
            String title = StatCollector.translateToLocal("gtnr.terminal.quick.append_suffix");
            // #tr gtnr.terminal.quick.append_suffix.on
            // # Enabled
            // # zh_CN 已开启
            String on = StatCollector.translateToLocal("gtnr.terminal.quick.append_suffix.on");
            // #tr gtnr.terminal.quick.append_suffix.off
            // # Disabled
            // # zh_CN 已关闭
            String off = StatCollector.translateToLocal("gtnr.terminal.quick.append_suffix.off");
            // #tr gtnr.terminal.quick.append_suffix.detail
            // # Append non-consumed item numbers when autofilling the interface name search
            // # zh_CN 自动填充接口名称搜索框时，追加不消耗物品的编号
            String detail = StatCollector.translateToLocal("gtnr.terminal.quick.append_suffix.detail");
            String status = appendsSuffix() ? EnumChatFormatting.GREEN + on : EnumChatFormatting.RED + off;
            return title + "\n" + status + "\n" + EnumChatFormatting.GRAY + detail;
        }

        @Override
        public void drawButton(Minecraft minecraft, int mouseX, int mouseY) {
            if (!visible) return;
            field_146123_n = mouseX >= xPosition && mouseY >= yPosition
                && mouseX < xPosition + width
                && mouseY < yPosition + height;
            ScreenColor.setGuiColor();
            minecraft.renderEngine.bindTexture(QuickTerminalButtonTextures.states());
            drawTexturedModalRect(xPosition, yPosition, 240, 240, 16, 16);
            ScreenColor.resetGuiColor();

            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            minecraft.renderEngine.bindTexture(ICONS);
            func_146110_a(
                xPosition,
                yPosition,
                appendsSuffix() ? 16 : 0,
                QuickTerminalButtonTextures.isDark() ? 16 : 0,
                16,
                16,
                32,
                32);
            mouseDragged(minecraft, mouseX, mouseY);
        }

        @Override
        public int getWidth() {
            return 16;
        }

        @Override
        public int getHeight() {
            return 16;
        }

        private boolean appendsSuffix() {
            return ClientConfig.wirelessTerminal.appendNonConsumableItemNumbers;
        }
    }

    private final class KeepNonConsumablesButton extends GuiImgButton {

        private KeepNonConsumablesButton() {
            super(0, 0, Settings.ACTIONS, ItemSubstitution.DISABLED);
            setHalfSize(true);
        }

        @Override
        public void drawButton(Minecraft minecraft, int mouseX, int mouseY) {
            if (!visible) return;
            field_146123_n = mouseX >= xPosition && mouseY >= yPosition
                && mouseX < xPosition + width
                && mouseY < yPosition + height;
            if (enabled) ScreenColor.setGuiColor();
            else ScreenColor.setDimmedGuiColor();
            GL11.glEnable(GL11.GL_BLEND);
            OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, 1, 0);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            minecraft.renderEngine.bindTexture(QuickTerminalButtonTextures.states());
            func_152125_a(xPosition, yPosition, 240, 240, 16, 16, width, height, 256, 256);
            if (enabled) ScreenColor.resetGuiColor();
            minecraft.renderEngine.bindTexture(KEEP_CIRCUITS_ICONS);
            func_146110_a(
                xPosition,
                yPosition,
                shouldKeepNonConsumables() ? 8 : 0,
                QuickTerminalButtonTextures.isDark() ? 8 : 0,
                8,
                8,
                16,
                16);
            mouseDragged(minecraft, mouseX, mouseY);
            ScreenColor.resetGuiColor();
        }

        @Override
        public String getMessage() {
            // #tr gtnr.terminal.quick.keep_non_consumables
            // # Write programmed circuit and mold information
            // # zh_CN 写入编程电路和模具信息
            String title = StatCollector.translateToLocal("gtnr.terminal.quick.keep_non_consumables");
            // #tr gtnr.terminal.quick.keep_non_consumables.on
            // # Enabled
            // # zh_CN 已开启
            String enabled = StatCollector.translateToLocal("gtnr.terminal.quick.keep_non_consumables.on");
            // #tr gtnr.terminal.quick.keep_non_consumables.off
            // # Disabled
            // # zh_CN 已关闭
            String disabled = StatCollector.translateToLocal("gtnr.terminal.quick.keep_non_consumables.off");
            // #tr gtnr.terminal.quick.keep_non_consumables.detail
            // # Store circuits and verified reusable molds as editable metadata, separate from ME inputs
            // # zh_CN 保留支持的工具供编辑；编码时将电路和已核实的不消耗模具保存为附加信息，不计入 ME 原料
            String detail = StatCollector.translateToLocal("gtnr.terminal.quick.keep_non_consumables.detail");
            return title + "\n" + (shouldKeepNonConsumables() ? enabled : disabled) + "\n" + detail;
        }
    }

    /** AE2's native Encode Pattern button with the Alt-upload shortcut hint. */
    private static final class RightEncodingButton extends GuiImgButton {

        private RightEncodingButton() {
            super(0, 0, Settings.ACTIONS, ActionItems.ENCODE);
        }

        @Override
        public String getMessage() {
            if (!ClientConfig.wirelessTerminal.legacyAutoUpload) return super.getMessage();
            return super.getMessage() + "\n"
            // #tr gtnr.terminal.quick.encode_alt_upload
            // # Alt-click to encode and upload the pattern
            // # zh_CN Alt+点击编码并上传样板
                + StatCollector.translateToLocal("gtnr.terminal.quick.encode_alt_upload");
        }
    }

    public interface InterfaceRowFilter {
    }

    public interface InterfaceViewport {

        boolean gtnr$applyViewportScissor(int viewHeight);
    }

    public interface InterfacePatternRows {

        int gtneverreset$getVisibleRowCount();

        int gtneverreset$getVisibleHeight();

        int gtneverreset$getActualSlot(int visibleSlot);

        int gtneverreset$getVisibleSlot(int actualSlot);
    }

    private static final class EmbeddedInterfaceTerminal extends GuiInterfaceTerminal
        implements InterfaceRowFilter, InterfaceViewport {

        private static final int VIEWPORT_LEFT = 10;
        private static final int VIEWPORT_TOP = 52;
        private static final int VIEWPORT_WIDTH = 174;

        private static final Field INPUT_SEARCH = findField(GuiInterfaceTerminal.class, "searchFieldInputs");
        private static final Field OUTPUT_SEARCH = findField(GuiInterfaceTerminal.class, "searchFieldOutputs");
        private static final Field NAME_SEARCH = findField(GuiInterfaceTerminal.class, "searchFieldNames");
        private static final Field MASTER_LIST = findField(GuiInterfaceTerminal.class, "masterList");
        private static final Field ENTRIES_BY_ID = findField(
            MASTER_LIST == null ? GuiInterfaceTerminal.class : MASTER_LIST.getType(),
            "list");
        private static final Field ENTRY_SECTIONS = findField(
            MASTER_LIST == null ? GuiInterfaceTerminal.class : MASTER_LIST.getType(),
            "sections");
        private static final Field VIEW_HEIGHT = findField(GuiInterfaceTerminal.class, "viewHeight");
        private static final Field EXTRA_OPTIONS_TEXT = findField(GuiInterfaceTerminal.class, "extraOptionsText");
        /** Fixed native controls used by the per-frame button refresh. Missing fields remain cached as null. */
        private static final Map<String, Field> CONTROL_FIELDS = new HashMap<>();
        static {
            for (String name : new String[] { "guiButtonAssemblersOnly", "guiButtonHideFull", "guiButtonBrokenRecipes",
                "guiButtonUseSubstitute", "guiButtonShowHidden", "guiButtonSectionOrder", "terminalStyleBox",
                "onlyMolecularAssemblers", "onlyBrokenRecipes", "onlySubstitute", "showHidden" }) {
                CONTROL_FIELDS.put(name, findField(GuiInterfaceTerminal.class, name));
            }
        }
        private static Field entryOptionsButton;
        private static Field entryHideButton;
        private static Field entryRenameButton;
        private static Field entrySection;
        private static Field sectionVisible;

        private final InterfacePanel interfacePanel;
        private int viewHeightLimit = Integer.MAX_VALUE;
        private int defaultGuiHeight;
        private Object highlightedEntry;
        private InterfacePatternTarget highlightedTarget;
        private String sectionOrderQuery = "";
        private SearchResultSnapshot frozenSearchResults;
        private String[] frozenSearchTexts;
        private boolean entryHitBoxesDirty = true;
        private int lastEntryScroll = Integer.MIN_VALUE;
        private int lastEntryViewHeight = Integer.MIN_VALUE;
        private String[] lastEntrySearchTexts;

        private EmbeddedInterfaceTerminal(QuickEncodingTerminalContainer container, InterfacePanel interfacePanel) {
            super(container.getInterfaceDelegate());
            this.interfacePanel = interfacePanel;
            // The old combined terminal always used human/numeric ordering (3, 13, 23). AE2's NATURAL option is
            // plain String ordering (13, 23, 3), while ALPHANUM is the equivalent of the old terminal comparator.
            AEConfig.instance.settings.putSetting(Settings.INTERFACE_TERMINAL_SECTION_ORDER, StringOrder.ALPHANUM);
            changeSectionOrder(StringOrder.ALPHANUM);
        }

        @Override
        public void postUpdate(List<PacketEntry> updates, int statusFlags) {
            boolean restore = frozenSearchResults != null && Arrays.equals(frozenSearchTexts, searchTexts())
                && !containsStructuralUpdate(updates, statusFlags);
            if (!restore) clearFrozenSearchResults();
            if ((statusFlags & PacketInterfaceTerminalUpdate.CLEAR_ALL_BIT) != 0) {
                // AE2 clears the id index on a full update; the section index holds the same entries.
                Object sections = objectField(objectField(this, MASTER_LIST), ENTRY_SECTIONS);
                if (sections instanceof Map<?, ?>entrySections) entrySections.clear();
                clearHighlight();
            }
            // Keep the old terminal's suffix presentation. GT sends one or more formatted suffix fragments such as
            // " [2] [32]"; AE2 normally appends them verbatim, while the old combined terminal displayed " 2 32".
            // Normalizing the packet before AE2 builds its entry also makes grouping and name searching use the same
            // bracket-free text instead of changing only what is drawn.
            for (PacketEntry update : updates) {
                if (update instanceof PacketAdd add) {
                    add.suffix = normalizeSuffix(add.suffix);
                } else if (update instanceof PacketRename rename) {
                    rename.suffix = normalizeSuffix(rename.suffix);
                }
            }
            int scroll = getScrollBar().getCurrentScroll();
            super.postUpdate(updates, statusFlags);
            if (restore && frozenSearchResults != null) {
                frozenSearchResults.restore(this);
                // AE2 may have clamped the scroll against the briefly shortened search result.
                getScrollBar().setCurrentScroll(scroll);
            }
            entryHitBoxesDirty = true;
        }

        /**
         * Resolves chat components before removing display brackets so JSON arrays and component arguments stay intact.
         * Legacy plain-text suffixes are accepted as well. The result remains a serialized component for AE2 to
         * consume.
         *
         * @param suffix serialized component or legacy text received from the server
         * @return normalized serialized text, or the original null/empty value
         */
        private static String normalizeSuffix(String suffix) {
            if (suffix == null || suffix.isEmpty()) return suffix;
            String text = suffix;
            try {
                IChatComponent component = IChatComponent.Serializer.func_150699_a(suffix);
                if (component != null) text = component.getUnformattedText();
            } catch (RuntimeException ignored) {
                // Older providers may send plain text rather than a serialized component.
            }
            String cleaned = text.replace("[", "")
                .replace("]", "")
                .trim()
                .replaceAll("\\s+", " ");
            return IChatComponent.Serializer
                .func_150696_a(new ChatComponentText(cleaned.isEmpty() ? "" : " " + cleaned));
        }

        private void changeSectionOrder(StringOrder order) {
            changeSectionOrder(order.comparator);
        }

        private void changeSectionOrder(Comparator<String> comparator) {
            Object masterList = objectField(this, MASTER_LIST);
            if (masterList == null) return;
            try {
                Method changeComparator = masterList.getClass()
                    .getDeclaredMethod("changeSectionComparator", Comparator.class);
                changeComparator.setAccessible(true);
                changeComparator.invoke(masterList, comparator);
                markInterfaceListDirty(masterList);
            } catch (ReflectiveOperationException ignored) {}
        }

        private void markInterfaceListDirty(Object masterList) throws ReflectiveOperationException {
            Method markDirty = masterList.getClass()
                .getDeclaredMethod("markDirty");
            markDirty.setAccessible(true);
            markDirty.invoke(masterList);
        }

        private void updateSearchSectionOrder() {
            MEGuiTextField field = textField(NAME_SEARCH);
            String query = field == null ? ""
                : field.getText()
                    .trim()
                    .toLowerCase(Locale.ROOT);
            if (query.length() >= 2 && query.startsWith("\"") && query.endsWith("\"")) {
                query = query.substring(1, query.length() - 1);
            }
            if (sectionOrderQuery.equals(query)) return;

            sectionOrderQuery = query;
            if (query.isEmpty()) {
                changeSectionOrder(StringOrder.ALPHANUM);
                return;
            }

            final String search = query;
            Comparator<String> natural = StringOrder.ALPHANUM.comparator;
            changeSectionOrder((left, right) -> {
                int relevance = Integer.compare(searchRank(left, search), searchRank(right, search));
                if (relevance != 0) return relevance;
                int ordered = natural.compare(left, right);
                return ordered != 0 ? ordered : left.compareTo(right);
            });
        }

        private static int searchRank(String name, String query) {
            String normalized = name == null ? "" : name;
            int prioritySeparator = normalized.indexOf('\u0000');
            if (prioritySeparator >= 0) normalized = normalized.substring(0, prioritySeparator);
            normalized = normalized.toLowerCase(Locale.ROOT);
            if (normalized.equals(query)) return 0;
            if (normalized.startsWith(query)) return 1;
            if (normalized.contains(query)) return 2;
            return 3;
        }

        private void initialize(Minecraft minecraft, int width, int height, int viewHeightLimit) {
            this.viewHeightLimit = viewHeightLimit;
            // Initializing a GuiContainer binds its inventory to the player. Slot packets use the outer window.
            EntityPlayer player = minecraft.thePlayer;
            Container activeContainer = player.openContainer;
            try {
                setWorldAndResolution(minecraft, width, height);
            } finally {
                if (player.openContainer == inventorySlots) player.openContainer = activeContainer;
            }
            entryHitBoxesDirty = true;
            ensureCtrlTeleportTooltip();
        }

        @Override
        protected int calculateViewHeight() {
            int preferredHeight = Math.max(1, super.calculateViewHeight());
            defaultGuiHeight = HEADER_HEIGHT + INV_HEIGHT + preferredHeight;
            return Math.min(preferredHeight, viewHeightLimit);
        }

        private int defaultGuiHeight() {
            return defaultGuiHeight;
        }

        @Override
        public boolean gtnr$applyViewportScissor(int viewHeight) {
            return interfacePanel.scissorViewport(guiLeft + VIEW_LEFT, guiTop + HEADER_HEIGHT, VIEW_WIDTH, viewHeight);
        }

        @SuppressWarnings("unchecked")
        private void ensureCtrlTeleportTooltip() {
            Object value = objectField(this, EXTRA_OPTIONS_TEXT);
            if (!(value instanceof List<?>rawList)) return;
            List<String> lines = (List<String>) rawList;
            // #tr gtnr.terminal.quick.interface_ctrl_teleport
            // # Ctrl-click to teleport beside this interface
            // # zh_CN Ctrl+点击传送到此接口旁
            String tooltip = StatCollector.translateToLocal("gtnr.terminal.quick.interface_ctrl_teleport");
            if (!lines.contains(tooltip)) lines.add(tooltip);
        }

        private List<GuiButton> buttons() {
            return new ArrayList<>(buttonList);
        }

        private int left() {
            return guiLeft;
        }

        private int top() {
            return guiTop;
        }

        private int guiWidth() {
            return xSize;
        }

        private int guiHeight() {
            return ySize;
        }

        private void drawCentralBackground(int x, int y, int mouseX, int mouseY) {
            updateSearchSectionOrder();
            int scroll = getScrollBar().getCurrentScroll();
            int viewHeight = VIEW_HEIGHT == null ? 0 : intField(this, VIEW_HEIGHT, 0);
            String[] searchTexts = searchTexts();
            if (entryHitBoxesDirty || scroll != lastEntryScroll
                || viewHeight != lastEntryViewHeight
                || !Arrays.equals(searchTexts, lastEntrySearchTexts)) {
                clearStaleEntryHitBoxes();
                entryHitBoxesDirty = false;
                lastEntryScroll = scroll;
                lastEntryViewHeight = viewHeight;
                lastEntrySearchTexts = searchTexts;
            }
            super.drawBG(x, y, mouseX, mouseY);
        }

        /**
         * AE2 only updates hit boxes for sections visited by the current scrolled viewport. Entries that move below
         * the viewport can otherwise retain an old on-screen button position, making a modified click select an
         * arbitrary stale HashMap entry. Invalidate every entry first; drawBG restores only this frame's visible ones.
         */
        private void clearStaleEntryHitBoxes() {
            Object masterList = objectField(this, MASTER_LIST);
            Object value = objectField(masterList, ENTRIES_BY_ID);
            if (!(value instanceof Map<?, ?>entries)) return;
            for (Object entry : entries.values()) {
                cacheEntryFields(entry);
                ((InterfaceEntryViewportAccessor) entry).gtnr$setDisplayY(-9999);
                invalidateButtonY(entry, entryOptionsButton);
                invalidateButtonY(entry, entryHideButton);
                invalidateButtonY(entry, entryRenameButton);
                Object section = objectField(entry, entrySection);
                if (section != null && sectionVisible != null) {
                    try {
                        sectionVisible.setBoolean(section, false);
                    } catch (IllegalAccessException ignored) {}
                }
            }
        }

        private void drawHighlightedPatternSlot(int offsetX, int offsetY) {
            if (highlightedEntry == null || highlightedTarget == null || !isEntryInViewport(highlightedEntry)) return;
            IInventory inventory = entryInventory(highlightedEntry);
            int targetSlot = highlightedTarget.getSlot();
            if (inventory == null || targetSlot < 0 || targetSlot >= inventory.getSizeInventory()) return;

            int rowSize = intField(highlightedEntry, "rowSize", 0);
            int displayY = intField(highlightedEntry, "dispY", -9999);
            int viewHeight = VIEW_HEIGHT == null ? 0 : intField(this, VIEW_HEIGHT, 0);
            if (rowSize <= 0 || displayY <= -9000 || viewHeight <= 0) return;

            int visibleSlot = ((InterfacePatternRows) highlightedEntry).gtneverreset$getVisibleSlot(targetSlot);
            if (visibleSlot < 0) return;
            int row = visibleSlot / rowSize;
            int column = visibleSlot % rowSize;
            int relativeY = displayY + row * 18 + 1;
            if (relativeY < 0 || relativeY + 16 > viewHeight) return;

            int x = offsetX + 10 + 174 - rowSize * 18 + column * 18 + 1;
            int y = offsetY + 52 + relativeY;
            drawRainbowBorder(x, y);
        }

        private void drawCentralForeground(int x, int y, int mouseX, int mouseY) {
            super.drawFG(x, y, mouseX, mouseY);
        }

        private void drawCentralScrollBar() {
            getScrollBar().draw(this);
        }

        private boolean click(int mouseX, int mouseY, int button) {
            // This GUI is a renderer/controller embedded in the real current
            // screen. Calling GuiInterfaceTerminal.mouseClicked would fall
            // through to GuiContainer, which assumes `this` is currentScreen
            // and dereferences a null drag state. Dispatch only the interface
            // terminal's own search fields and entry list here; the outer GUI
            // handles real container slots and buttons.
            for (Field search : new Field[] { INPUT_SEARCH, OUTPUT_SEARCH, NAME_SEARCH }) {
                MEGuiTextField field = textField(search);
                if (field != null) field.mouseClicked(mouseX, mouseY, button);
            }
            if (MASTER_LIST == null) return false;
            try {
                Object masterList = MASTER_LIST.get(this);
                Method click = masterList.getClass()
                    .getMethod("mouseClicked", int.class, int.class, int.class);
                click.setAccessible(true);
                boolean handled = Boolean.TRUE
                    .equals(click.invoke(masterList, mouseX - guiLeft - 10, mouseY - guiTop - 52, button));
                if (handled) entryHitBoxesDirty = true;
                return handled;
            } catch (ReflectiveOperationException ignored) {}
            return false;
        }

        /** Dispatches the per-interface option button before pattern-slot hit testing can consume modified clicks. */
        private boolean clickEntryOption(int mouseX, int mouseY, int button) {
            if (!isInsideViewport(mouseX, mouseY)) return false;
            Object masterList = objectField(this, MASTER_LIST);
            if (masterList == null) return false;
            int relativeX = mouseX - guiLeft - 10;
            int relativeY = mouseY - guiTop - 52;
            Object value = objectField(masterList, ENTRIES_BY_ID);
            if (!(value instanceof Map<?, ?>entries)) return false;
            for (Object entry : entries.values()) {
                if (!isEntryInViewport(entry)) continue;
                Object optionValue = objectField(entry, entryOptionsButton);
                if (!(optionValue instanceof GuiButton option) || option.yPosition < 0) continue;
                if (relativeX < option.xPosition || relativeX >= option.xPosition + option.width
                    || relativeY <= option.yPosition
                    || relativeY > option.yPosition + option.height) continue;

                long entryId = longField(entry, "id", -1);
                boolean ctrlDown = isCtrlKeyDown() || Keyboard.isKeyDown(Keyboard.KEY_LCONTROL)
                    || Keyboard.isKeyDown(Keyboard.KEY_RCONTROL);
                boolean altDown = Keyboard.isKeyDown(Keyboard.KEY_LMENU) || Keyboard.isKeyDown(Keyboard.KEY_RMENU);
                if (ctrlDown && entryId >= 0) {
                    option.func_146113_a(mc.getSoundHandler());
                    NetWorkHandler.sendToServer(new TeleportToInterfacePacket(entryId));
                    return true;
                }
                if (altDown && entryId >= 0) {
                    option.func_146113_a(mc.getSoundHandler());
                    NetWorkHandler.sendToServer(new ToggleInterfaceVisibilityPacket(entryId));
                    return true;
                }

                try {
                    Method click = entry.getClass()
                        .getDeclaredMethod("mouseClicked", int.class, int.class, int.class);
                    click.setAccessible(true);
                    boolean handled = Boolean.TRUE.equals(click.invoke(entry, relativeX, relativeY, button));
                    if (handled) entryHitBoxesDirty = true;
                    return handled;
                } catch (ReflectiveOperationException ignored) {
                    return false;
                }
            }
            return false;
        }

        private void wheel(int mouseX, int mouseY, int wheel) {
            if (!isInsideViewport(mouseX, mouseY) && !isOverScrollBar(mouseX, mouseY)) return;
            if (super.mouseWheelEvent(mouseX, mouseY, wheel)) return;
            getScrollBar().wheel(wheel);
        }

        private boolean clickScrollBar(int mouseX, int mouseY) {
            if (!isOverScrollBar(mouseX, mouseY)) return false;
            getScrollBar().click(this, mouseX - guiLeft, mouseY - guiTop);
            return true;
        }

        private void dragScrollBar(int mouseY) {
            getScrollBar().clickMove(mouseY - guiTop);
        }

        private void stopDraggingScrollBar() {
            ((AccessorGuiScrollbar) getScrollBar()).setIsLatestClickOnScrollbar(false);
        }

        private int scrollPosition() {
            return getScrollBar().getCurrentScroll();
        }

        private void setScrollPosition(int position) {
            getScrollBar().setCurrentScroll(position);
        }

        private boolean isInsideViewport(int mouseX, int mouseY) {
            int viewHeight = VIEW_HEIGHT == null ? 0 : intField(this, VIEW_HEIGHT, 0);
            return mouseX >= guiLeft + VIEWPORT_LEFT && mouseX < guiLeft + VIEWPORT_LEFT + VIEWPORT_WIDTH
                && mouseY >= guiTop + VIEWPORT_TOP
                && mouseY < guiTop + VIEWPORT_TOP + viewHeight;
        }

        private boolean hasCurrentEntryHitBoxes() {
            return !entryHitBoxesDirty && lastEntryScroll == getScrollBar().getCurrentScroll()
                && lastEntryViewHeight == intField(this, VIEW_HEIGHT, 0)
                && Arrays.equals(lastEntrySearchTexts, searchTexts());
        }

        private boolean isOverScrollBar(int mouseX, int mouseY) {
            int relativeX = mouseX - guiLeft;
            int relativeY = mouseY - guiTop;
            return getScrollBar().contains(relativeX, relativeY);
        }

        private void perform(GuiButton button) {
            clearFrozenSearchResults();
            entryHitBoxesDirty = true;
            super.actionPerformed(button);
        }

        private boolean handleSearchKey(char character, int key) {
            // Never invoke GuiInterfaceTerminal.keyTyped here: this embedded renderer is
            // not Minecraft.currentScreen, and its GuiContainer close path is invalid.
            // Only the three native interface search fields receive text input.
            MEGuiTextField[] fields = { textField(INPUT_SEARCH), textField(OUTPUT_SEARCH), textField(NAME_SEARCH) };
            for (int i = 0; i < fields.length; i++) {
                MEGuiTextField field = fields[i];
                if (field == null || !field.isFocused()) continue;
                if (key == 1) return false;
                if (character == '\t') {
                    field.setFocused(false);
                    for (int step = 1; step < fields.length; step++) {
                        MEGuiTextField next = fields[(i + step) % fields.length];
                        if (next != null) {
                            next.setFocused(true);
                            break;
                        }
                    }
                    return true;
                }
                String oldText = field.getText();
                boolean handled = field.textboxKeyTyped(character, key);
                if (!oldText.equals(field.getText())) {
                    clearHighlight();
                    clearFrozenSearchResults();
                    rememberSearchText();
                }
                return handled;
            }
            return false;
        }

        private MEGuiTextField focusedSearch() {
            for (Field search : new Field[] { INPUT_SEARCH, OUTPUT_SEARCH, NAME_SEARCH }) {
                MEGuiTextField field = textField(search);
                if (field != null && field.isFocused()) return field;
            }
            return null;
        }

        private void setSearchFieldValue(String displayName, int mouseX, int mouseY, ItemStack stack) {
            String[] previous = searchTexts();
            MEGuiTextField input = textField(INPUT_SEARCH);
            MEGuiTextField output = textField(OUTPUT_SEARCH);
            MEGuiTextField names = textField(NAME_SEARCH);
            boolean itemSearch = input != null && input.isMouseIn(mouseX, mouseY)
                || output != null && output.isMouseIn(mouseX, mouseY);
            if (itemSearch && names != null
                && !names.getText()
                    .isEmpty()) {
                names.setText("");
            }
            super.setTextFieldValue(displayName, mouseX, mouseY, stack);
            if (!Arrays.equals(previous, searchTexts())) {
                clearHighlight();
                clearFrozenSearchResults();
                rememberSearchText();
            }
        }

        private String[] searchTexts() {
            MEGuiTextField[] fields = { textField(INPUT_SEARCH), textField(OUTPUT_SEARCH), textField(NAME_SEARCH) };
            String[] texts = new String[fields.length];
            for (int i = 0; i < fields.length; i++) texts[i] = fields[i] == null ? "" : fields[i].getText();
            return texts;
        }

        private void clearSearchFocus() {
            for (Field search : new Field[] { INPUT_SEARCH, OUTPUT_SEARCH, NAME_SEARCH }) {
                MEGuiTextField field = textField(search);
                if (field != null) field.setFocused(false);
            }
        }

        private void setNameSearchText(String text) {
            clearFrozenSearchResults();
            for (Field search : new Field[] { INPUT_SEARCH, OUTPUT_SEARCH }) {
                MEGuiTextField filter = textField(search);
                if (filter != null && !filter.getText()
                    .isEmpty()) {
                    filter.setText("");
                }
            }
            MEGuiTextField field = textField(NAME_SEARCH);
            String newText = text == null ? "" : text;
            if (field != null) {
                if (!field.getText()
                    .equals(newText)) clearHighlight();
                field.setText(newText);
            }
            // Programmatic NEI searches run before drawBG. Apply the relevance comparator and rebuild the visible
            // section list now, so auto-placement cannot observe one frame of the old natural ordering.
            updateSearchSectionOrder();
            Object masterList = objectField(this, MASTER_LIST);
            if (masterList != null) {
                try {
                    markInterfaceListDirty(masterList);
                } catch (ReflectiveOperationException ignored) {}
            }
            getScrollBar().setCurrentScroll(0);
            rememberSearchText();
        }

        private void rememberSearchText() {
            MEGuiTextField inputs = textField(INPUT_SEARCH);
            MEGuiTextField outputs = textField(OUTPUT_SEARCH);
            MEGuiTextField names = textField(NAME_SEARCH);
            searchFieldInputsText = inputs == null ? "" : inputs.getText();
            searchFieldOutputsText = outputs == null ? "" : outputs.getText();
            searchFieldNamesText = names == null ? "" : names.getText();
        }

        private void freezeSearchResults() {
            String[] texts = searchTexts();
            boolean empty = true;
            for (String text : texts) {
                if (!text.isEmpty()) {
                    empty = false;
                    break;
                }
            }
            if (empty) {
                clearFrozenSearchResults();
                return;
            }
            SearchResultSnapshot snapshot = SearchResultSnapshot.capture(this);
            if (snapshot == null) return;
            frozenSearchResults = snapshot;
            frozenSearchTexts = texts;
        }

        private void clearFrozenSearchResults() {
            frozenSearchResults = null;
            frozenSearchTexts = null;
        }

        private static boolean containsStructuralUpdate(List<PacketEntry> updates, int statusFlags) {
            if ((statusFlags
                & (PacketInterfaceTerminalUpdate.CLEAR_ALL_BIT | PacketInterfaceTerminalUpdate.DISCONNECT_BIT)) != 0)
                return true;
            for (PacketEntry update : updates) {
                String type = update.getClass()
                    .getSimpleName();
                if (update instanceof PacketAdd || "PacketRemove".equals(type) || "PacketRename".equals(type))
                    return true;
                if ("PacketOverwrite".equals(type)
                    && (booleanField(update, "onlineValid") || booleanField(update, "sizeValid")
                        || booleanField(update, "priorityValid")
                        || booleanField(update, "terminalVisibleValid")
                        || booleanField(update, "isCraftingPatternProviderValid")))
                    return true;
            }
            return false;
        }

        private static boolean booleanField(Object owner, String name) {
            Field field = owner == null ? null : findField(owner.getClass(), name);
            if (field == null) return false;
            try {
                return field.getBoolean(owner);
            } catch (IllegalAccessException ignored) {
                return false;
            }
        }

        private void resetScrollBarRange() {
            try {
                Method method = GuiInterfaceTerminal.class.getDeclaredMethod("setScrollBar");
                method.setAccessible(true);
                method.invoke(this);
            } catch (ReflectiveOperationException ignored) {}
        }

        private static final class SearchResultSnapshot {

            private final Object masterList;
            private final int height;
            private final List<Object> visibleSections;
            private final Map<Object, List<Object>> visibleEntries;

            private SearchResultSnapshot(Object masterList, int height, List<Object> visibleSections,
                Map<Object, List<Object>> visibleEntries) {
                this.masterList = masterList;
                this.height = height;
                this.visibleSections = visibleSections;
                this.visibleEntries = visibleEntries;
            }

            private static SearchResultSnapshot capture(EmbeddedInterfaceTerminal terminal) {
                Object masterList = objectField(terminal, MASTER_LIST);
                if (masterList == null) return null;
                try {
                    Method getVisibleSections = masterList.getClass()
                        .getDeclaredMethod("getVisibleSections");
                    getVisibleSections.setAccessible(true);
                    List<Object> sections = new ArrayList<>((List<?>) getVisibleSections.invoke(masterList));
                    Map<Object, List<Object>> entries = new IdentityHashMap<>();
                    for (Object section : sections) {
                        Object visible = objectField(section, findField(section.getClass(), "visibleEntries"));
                        if (visible instanceof Collection<?>collection) {
                            entries.put(section, new ArrayList<>(collection));
                        }
                    }
                    return new SearchResultSnapshot(masterList, intField(masterList, "height", 0), sections, entries);
                } catch (ReflectiveOperationException ignored) {
                    return null;
                }
            }

            private void restore(EmbeddedInterfaceTerminal terminal) {
                replaceCollection(masterList, "visibleSections", visibleSections);
                setBooleanField(masterList, "isDirty", false);
                for (Map.Entry<Object, List<Object>> entry : visibleEntries.entrySet()) {
                    replaceCollection(entry.getKey(), "visibleEntries", entry.getValue());
                    setBooleanField(entry.getKey(), "isDirty", false);
                }
                int restoredHeight = height;
                if (AEConfig.instance.showOnlyInterfacesWithFreeSlotsInInterfaceTerminal) {
                    restoredHeight = 0;
                    for (Object section : visibleSections) {
                        try {
                            Method getHeight = section.getClass()
                                .getDeclaredMethod("getHeight");
                            getHeight.setAccessible(true);
                            restoredHeight += (int) getHeight.invoke(section);
                        } catch (ReflectiveOperationException ignored) {}
                    }
                }
                setIntField(masterList, "height", restoredHeight);
                terminal.resetScrollBarRange();
            }

            @SuppressWarnings({ "rawtypes", "unchecked" })
            private static void replaceCollection(Object owner, String name, Collection<?> replacement) {
                Object value = objectField(owner, findField(owner.getClass(), name));
                if (!(value instanceof Collection collection)) return;
                collection.clear();
                collection.addAll(replacement);
            }

            private static void setIntField(Object owner, String name, int value) {
                Field field = findField(owner.getClass(), name);
                if (field == null) return;
                try {
                    field.setInt(owner, value);
                } catch (IllegalAccessException ignored) {}
            }

            private static void setBooleanField(Object owner, String name, boolean value) {
                Field field = findField(owner.getClass(), name);
                if (field == null) return;
                try {
                    field.setBoolean(owner, value);
                } catch (IllegalAccessException ignored) {}
            }
        }

        private InterfacePatternTarget highlightFirstEmptyPatternSlot() {
            clearHighlight();
            updateSearchSectionOrder();
            Object masterList = objectField(this, MASTER_LIST);
            if (masterList == null) return null;
            try {
                Method visibleSections = masterList.getClass()
                    .getDeclaredMethod("getVisibleSections");
                visibleSections.setAccessible(true);
                for (Object section : (List<?>) visibleSections.invoke(masterList)) {
                    Method visibleEntries = section.getClass()
                        .getDeclaredMethod("getVisible");
                    visibleEntries.setAccessible(true);
                    Iterator<?> entries = (Iterator<?>) visibleEntries.invoke(section);
                    while (entries.hasNext()) {
                        Object entry = entries.next();
                        IInventory inventory = entryInventory(entry);
                        int numSlots = intField(
                            entry,
                            "numSlots",
                            inventory == null ? 0 : inventory.getSizeInventory());
                        if (inventory == null) continue;
                        for (int slot = 0; slot < Math.min(numSlots, inventory.getSizeInventory()); slot++) {
                            if (inventory.getStackInSlot(slot) != null) continue;
                            highlightedEntry = entry;
                            highlightedTarget = new InterfacePatternTarget(longField(entry, "id", -1), slot);
                            return highlightedTarget.getEntryId() < 0 ? null : highlightedTarget;
                        }
                    }
                }
            } catch (ReflectiveOperationException ignored) {}
            return null;
        }

        private InterfacePatternTarget highlightedTarget() {
            return highlightedTarget;
        }

        private InterfacePatternTarget patternSlotAt(int mouseX, int mouseY) {
            if (!isInsideViewport(mouseX, mouseY) || !hasCurrentEntryHitBoxes()) return null;
            Object masterList = objectField(this, MASTER_LIST);
            if (masterList == null) return null;
            // AE2 can keep the previous coordinates of entries in sections skipped during drawing.
            int relativeX = mouseX - guiLeft - VIEWPORT_LEFT;
            int relativeY = mouseY - guiTop - VIEWPORT_TOP;

            try {
                Method visibleSections = masterList.getClass()
                    .getDeclaredMethod("getVisibleSections");
                visibleSections.setAccessible(true);
                for (Object section : (List<?>) visibleSections.invoke(masterList)) {
                    if (!readBooleanField(section, sectionVisible, false)) continue;
                    Method visibleEntries = section.getClass()
                        .getDeclaredMethod("getVisible");
                    visibleEntries.setAccessible(true);
                    Iterator<?> entries = (Iterator<?>) visibleEntries.invoke(section);
                    while (entries.hasNext()) {
                        Object entry = entries.next();
                        int rowSize = intField(entry, "rowSize", 0);
                        int numSlots = intField(entry, "numSlots", 0);
                        int displayY = intField(entry, "dispY", -9999);
                        if (rowSize <= 0 || numSlots <= 0 || displayY <= -9000) continue;

                        int offsetX = relativeX - (VIEWPORT_WIDTH - rowSize * 18) - 1;
                        int offsetY = relativeY - displayY - 1;
                        if (offsetX < 0 || offsetX >= rowSize * 18 || offsetY < 0) continue;
                        int slot = ((InterfacePatternRows) entry)
                            .gtneverreset$getActualSlot(offsetY / 18 * rowSize + offsetX / 18);
                        if (slot < 0 || slot >= numSlots) continue;
                        long id = longField(entry, "id", -1);
                        return id < 0 ? null : new InterfacePatternTarget(id, slot);
                    }
                }
            } catch (ReflectiveOperationException ignored) {}
            return null;
        }

        private void clearHighlight() {
            highlightedEntry = null;
            highlightedTarget = null;
        }

        private static IInventory entryInventory(Object entry) {
            Field field = entry == null ? null : findField(entry.getClass(), "inv");
            Object value = objectField(entry, field);
            return value instanceof IInventory inventory ? inventory : null;
        }

        private static Object objectField(Object owner, Field field) {
            if (owner == null || field == null) return null;
            try {
                return field.get(owner);
            } catch (IllegalAccessException ignored) {
                return null;
            }
        }

        private static int intField(Object owner, String name, int fallback) {
            return intField(owner, owner == null ? null : findField(owner.getClass(), name), fallback);
        }

        private static int intField(Object owner, Field field, int fallback) {
            if (owner == null || field == null) return fallback;
            try {
                return field.getInt(owner);
            } catch (IllegalAccessException ignored) {
                return fallback;
            }
        }

        private static boolean readBooleanField(Object owner, Field field, boolean fallback) {
            if (field == null) return fallback;
            try {
                return field.getBoolean(owner);
            } catch (IllegalAccessException ignored) {
                return fallback;
            }
        }

        private static boolean isEntryInViewport(Object entry) {
            cacheEntryFields(entry);
            Object section = objectField(entry, entrySection);
            return section != null && readBooleanField(section, sectionVisible, false);
        }

        private static void cacheEntryFields(Object entry) {
            if (entry == null || entrySection != null && sectionVisible != null) return;
            Class<?> entryClass = entry.getClass();
            entryOptionsButton = findField(entryClass, "optionsButton");
            entryHideButton = findField(entryClass, "hideButton");
            entryRenameButton = findField(entryClass, "renameButton");
            entrySection = findField(entryClass, "section");
            Object section = objectField(entry, entrySection);
            if (section != null) sectionVisible = findField(section.getClass(), "visible");
        }

        private static void invalidateButtonY(Object entry, Field buttonField) {
            Object button = objectField(entry, buttonField);
            if (button instanceof GuiButton guiButton) guiButton.yPosition = -9999;
        }

        private static long longField(Object owner, String name, long fallback) {
            Field field = owner == null ? null : findField(owner.getClass(), name);
            if (field == null) return fallback;
            try {
                return field.getLong(owner);
            } catch (IllegalAccessException ignored) {
                return fallback;
            }
        }

        /** AE2Things' animated HSB border for the pending destination slot. */
        private static void drawRainbowBorder(int x, int y) {
            float hue = (System.currentTimeMillis() % 2000L) / 2000.0F;
            int color = 0x80000000 | Color.HSBtoRGB(hue, 1.0F, 1.0F) & 0x00FFFFFF;
            GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
            GL11.glPushMatrix();
            try {
                GL11.glTranslatef(0, 0, 250);
                GL11.glDisable(GL11.GL_LIGHTING);
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                drawRect(x - 1, y - 1, x + 17, y, color);
                drawRect(x - 1, y + 16, x + 17, y + 17, color);
                drawRect(x - 1, y, x, y + 16, color);
                drawRect(x + 16, y, x + 17, y + 16, color);
            } finally {
                GL11.glPopMatrix();
                GL11.glPopAttrib();
                GL11.glColor4f(1, 1, 1, 1);
            }
        }

        private MEGuiTextField textField(Field field) {
            if (field == null) return null;
            try {
                return (MEGuiTextField) field.get(this);
            } catch (IllegalAccessException ignored) {
                return null;
            }
        }

        private void refreshButtons() {
            setActionButton(
                "guiButtonAssemblersOnly",
                bool("onlyMolecularAssemblers") ? ActionItems.MOLECULAR_ASSEMBLEERS_ON
                    : ActionItems.MOLECULAR_ASSEMBLEERS_OFF);
            setActionButton(
                "guiButtonHideFull",
                AEConfig.instance.showOnlyInterfacesWithFreeSlotsInInterfaceTerminal
                    ? ActionItems.TOGGLE_SHOW_FULL_INTERFACES_OFF
                    : ActionItems.TOGGLE_SHOW_FULL_INTERFACES_ON);
            setActionButton(
                "guiButtonBrokenRecipes",
                bool("onlyBrokenRecipes") ? ActionItems.TOGGLE_SHOW_ONLY_INVALID_PATTERN_OFF
                    : ActionItems.TOGGLE_SHOW_ONLY_INVALID_PATTERN_ON);
            setActionButton(
                "guiButtonUseSubstitute",
                bool("onlySubstitute") ? ActionItems.TOGGLE_SHOW_ONLY_SUBSTITUTE_OFF
                    : ActionItems.TOGGLE_SHOW_ONLY_SUBSTITUTE_ON);
            setActionButton(
                "guiButtonShowHidden",
                bool("showHidden") ? ActionItems.TOGGLE_SHOW_HIDDEN_INTERFACES_ON
                    : ActionItems.TOGGLE_SHOW_HIDDEN_INTERFACES_OFF);
            setActionButton(
                "guiButtonSectionOrder",
                (StringOrder) AEConfig.instance.settings.getSetting(Settings.INTERFACE_TERMINAL_SECTION_ORDER));
            setActionButton(
                "terminalStyleBox",
                (TerminalStyle) AEConfig.instance.settings.getSetting(Settings.TERMINAL_STYLE));
        }

        private boolean bool(String fieldName) {
            Field field = CONTROL_FIELDS.get(fieldName);
            if (field == null) return false;
            try {
                return field.getBoolean(this);
            } catch (IllegalAccessException ignored) {
                return false;
            }
        }

        private void setActionButton(String fieldName, Enum<?> value) {
            Field field = CONTROL_FIELDS.get(fieldName);
            if (field == null) return;
            try {
                ((GuiImgButton) field.get(this)).set(value);
            } catch (IllegalAccessException ignored) {}
        }
    }
}
