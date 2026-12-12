package com.xyp.gtneverreset.common.gui.modularui.hatch;

import static gregtech.api.modularui2.GTGuis.createPopUpPanel;

import java.text.MessageFormat;
import java.util.function.LongConsumer;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;

import net.minecraft.item.ItemStack;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.EnumChatFormatting;

import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import com.cleanroommc.modularui.api.IPanelHandler;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.utils.item.IItemHandlerModifiable;
import com.cleanroommc.modularui.utils.serialization.ByteBufAdapters;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.GenericListSyncHandler;
import com.cleanroommc.modularui.value.sync.GenericSyncValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.LongSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widget.scroll.VerticalScrollData;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.cleanroommc.modularui.widgets.ToggleButton;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.layout.Grid;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.cleanroommc.modularui.widgets.slot.ModularSlot;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.xyp.gtneverreset.common.gui.modularui.MachineGuiTextures;
import com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputBus;
import com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputBus.ItemPolicy;
import com.xyp.gtneverreset.common.machine.hatch.SuperRequestableMEInputBus;

import appeng.core.localization.WailaText;
import appeng.me.GridAccessException;
import appeng.util.item.AEItemStack;
import gregtech.api.modularui2.GTGuiTextures;
import gregtech.api.modularui2.GTWidgetThemes;
import gregtech.api.util.GTDataUtils;
import gregtech.api.util.GTUtility;
import gregtech.common.gui.modularui.adapter.MTEHatchInputBusMESlotAdapter;
import gregtech.common.gui.modularui.hatch.base.MTEHatchBaseGui;
import gregtech.common.gui.modularui.util.StockingSlot;
import gregtech.common.tileentities.machines.MTEHatchInputBusME.Slot;

public class SuperAdvancedMEInputBusGui extends MTEHatchBaseGui<SuperAdvancedMEInputBus> {

    private static final String FILTER_INV_NAME = "filter_inv";
    private static final String STOCK_INV_NAME = "stock_inv";
    private static final int VISIBLE_SLOT_ROWS = 4;
    private static final Pattern STOCK_AMOUNT_INPUT = Pattern.compile("[0-9]*");
    private static final int REQUEST_FIELD_WIDTH = 120;
    private final Slot[] slots;
    private final int slotCount;
    private final int slotColumns;
    private final int slotRows;
    private final int gridWidth;
    private final int filterWidth;
    private final VerticalScrollData itemScroll = new VerticalScrollData();
    private ItemStack selectedItem;
    private AEItemStack selectedItemIdentity;
    private int selectedSlot = -1;
    private IPanelHandler policyPanel;

    public SuperAdvancedMEInputBusGui(SuperAdvancedMEInputBus hatch, Slot[] slots) {
        super(hatch);
        this.slots = slots;
        slotCount = hatch.getStorageSlotCount();
        slotColumns = hatch instanceof SuperRequestableMEInputBus ? 8 : 9;
        slotRows = slotCount / slotColumns;
        gridWidth = slotColumns * SLOT_SIZE + 4;
        filterWidth = 2 * gridWidth + SLOT_SIZE;
    }

    @Override
    public void registerSyncValues(PanelSyncManager syncManager) {
        super.registerSyncValues(syncManager);

        GenericListSyncHandler<Slot> slotSyncHandler = GenericListSyncHandler.<Slot>builder()
            .getter(() -> GTDataUtils.mapToList(slots, slot -> {
                if (slot == null) return null;
                Slot copy = new Slot(slot.config.copy());
                copy.extracted = slot.extracted == null ? null : slot.extracted.copy();
                copy.extractedAmount = slot.extractedAmount;
                return copy;
            }))
            .setter(slots2 -> System.arraycopy(slots2.toArray(new Slot[0]), 0, slots, 0, slotCount))
            .adapter(new MTEHatchInputBusMESlotAdapter())
            .build();
        syncManager.syncValue("slots", slotSyncHandler);
    }

    @Override
    protected int getBasePanelHeight() {
        return 238;
    }

    @Override
    protected boolean supportsBottomRowOverlap() {
        return false;
    }

    @Override
    protected int getBasePanelWidth() {
        return filterWidth + 16;
    }

    @Override
    protected ParentWidget<?> createContentSection(ModularPanel panel, PanelSyncManager syncManager) {
        return super.createContentSection(panel, syncManager).child(createStorageControls(panel, syncManager));
    }

    IWidget createStorageControls(ModularPanel panel, PanelSyncManager syncManager) {
        syncManager.syncValue("selectedItem", selection);
        BooleanSyncValue isAutoPullSyncer = new BooleanSyncValue(
            machine::isAutoPullItemList,
            machine::setAutoPullItemList).allowC2S();
        policyPanel = syncManager
            .syncedPanel("itemPolicy", true, (manager, handler) -> createPolicyPanel(panel, isAutoPullSyncer));

        IItemHandlerModifiable configItemHandler = new IItemHandlerModifiable() {

            @Override
            public int getSlots() {
                return slotCount * 2;
            }

            @Override
            public ItemStack getStackInSlot(int slotIndex) {
                boolean forConfig = slotIndex < slotCount;
                slotIndex %= slotCount;

                Slot slot = GTDataUtils.getIndexSafe(slots, slotIndex);

                if (slot == null) return null;

                return forConfig ? slot.config : GTUtility.copyAmountUnsafe(slot.extractedAmount, slot.extracted);
            }

            @Override
            public @Nullable ItemStack insertItem(int slot, @Nullable ItemStack stack, boolean simulate) {
                // Phantom slots validate their click and recipe-viewer drag through this simulation.
                return null;
            }

            @Override
            public @Nullable ItemStack extractItem(int slot, int amount, boolean simulate) {
                return null;
            }

            @Override
            public int getSlotLimit(int slot) {
                return Integer.MAX_VALUE;
            }

            @Override
            public void setStackInSlot(int slotIndex, ItemStack stack) {
                if (slotIndex < 0 || slotIndex >= slotCount
                    || !baseMetaTileEntity.isServerSide()
                    || machine.isAutoPullItemList()) return;

                machine.setSlotConfig(slotIndex, GTUtility.copyAmount(1, stack));

                if (baseMetaTileEntity.isServerSide()) {
                    try {
                        machine.updateInformationSlot(slotIndex);
                    } catch (GridAccessException ignored) {}
                }
            }
        };

        Flow mainRow = Flow.row()
            .coverChildren()
            .crossAxisAlignment(Alignment.CrossAxis.START);

        Flow left = Flow.col()
            .coverChildren()
            .childPadding(3);
        // #tr gtnr.super_storage_bus.marks
        // # Item marks
        // # zh_CN 物品标记
        left.child(
            IKey.lang("gtnr.super_storage_bus.marks")
                .asWidget());
        left.child(createFilterSlots(syncManager, configItemHandler, isAutoPullSyncer));
        mainRow.child(left);
        mainRow.child(createMiddleColumn(syncManager, panel, isAutoPullSyncer));
        Flow right = Flow.col()
            .coverChildren()
            .childPadding(3);
        // #tr gtnr.super_storage_bus.available
        // # Available to recipes
        // # zh_CN 配方可用数量
        right.child(
            IKey.lang("gtnr.super_storage_bus.available")
                .asWidget());
        right.child(createStockSlots(syncManager, configItemHandler));
        mainRow.child(right);

        Flow content = Flow.col()
            .coverChildren()
            .childPadding(4);
        content.child(mainRow);
        content.child(createOreFilter(syncManager, isAutoPullSyncer));
        return content;
    }

    private Flow createOreFilter(PanelSyncManager sync, BooleanSyncValue autoPull) {
        StringSyncValue expression = new StringSyncValue(machine::getOreFilter, machine::setOreFilter).allowC2S();
        BooleanSyncValue valid = new BooleanSyncValue(machine::isOreFilterValid);
        sync.syncValue("oreFilterValid", valid);
        Flow content = Flow.col()
            .width(filterWidth)
            .coverChildrenHeight()
            .childPadding(3);
        content.child(IKey.dynamic(() -> {
            if (!valid.getBoolValue()) {
                // #tr gtnr.super_storage_bus.filter_invalid
                // # Invalid regex: auto-pull paused
                // # zh_CN 正则表达式有误，已暂停自动拉取
                return EnumChatFormatting.RED + IKey.lang("gtnr.super_storage_bus.filter_invalid")
                    .get();
            }
            if (!autoPull.getBoolValue()) {
                // #tr gtnr.super_storage_bus.filter_manual
                // # Ore filter (regex, inactive in manual mode)
                // # zh_CN 矿词过滤（正则表达式，手动模式不生效）
                return IKey.lang("gtnr.super_storage_bus.filter_manual")
                    .get();
            }
            if (expression.getStringValue()
                .isEmpty()) {
                // #tr gtnr.super_storage_bus.filter_all
                // # Ore filter (regex, empty: all items)
                // # zh_CN 矿词过滤（正则表达式，留空表示全部）
                return IKey.lang("gtnr.super_storage_bus.filter_all")
                    .get();
            }
            // #tr gtnr.super_storage_bus.filter_active
            // # Ore filter (regex active)
            // # zh_CN 矿词过滤（正则表达式已启用）
            return EnumChatFormatting.DARK_GREEN + IKey.lang("gtnr.super_storage_bus.filter_active")
                .get();
        })
            .asWidget()
            .maxWidth(filterWidth));
        // #tr gtnr.super_storage_bus.filter_help
        // # Matches any ore name; case sensitive. Empty: all items. Example: ^dust(Impure|Pure).*
        // # zh_CN 匹配任一矿词，区分大小写；留空不限。例如：^dust(Impure|Pure).*
        content.child(
            new TextFieldWidget().value(expression)
                .setMaxLength(SuperAdvancedMEInputBus.MAX_FILTER_LENGTH)
                .width(filterWidth)
                .height(16)
                .addTooltipLine(IKey.lang("gtnr.super_storage_bus.filter_help")));
        return content;
    }

    private Grid createFilterSlots(PanelSyncManager syncManager, IItemHandlerModifiable handler,
        BooleanSyncValue autoPull) {
        syncManager.registerSlotGroup(FILTER_INV_NAME, slotColumns);
        return new Grid().gridOfWidthHeight(slotColumns, slotRows, (x, y, index) -> {
            StockingSlot widget = new StockingSlot(autoPull) {

                @Override
                public @NotNull Result onMousePressed(int button) {
                    if (button == 1 && slots[index] != null) {
                        selection.setValue(slots[index].config);
                        policyPanel.openPanel();
                        return Result.SUCCESS;
                    }
                    return super.onMousePressed(button);
                }
            };
            // #tr gtnr.super_storage_bus.configure_slot
            // # Right-click: configure amounts. Empty-hand left-click: clear manual mark
            // # zh_CN 右键设置数量；空手左键清除手动标记
            widget.itemTooltip()
                .tooltipBuilder(t -> t.addLine(IKey.lang("gtnr.super_storage_bus.configure_slot")));
            return widget.slot(
                new ModularSlot(handler, index).slotGroup(FILTER_INV_NAME)
                    .filter(stack -> !autoPull.getBoolValue()));
        })
            .size(gridWidth, VISIBLE_SLOT_ROWS * SLOT_SIZE)
            .scrollable(itemScroll);
    }

    private Flow createMiddleColumn(PanelSyncManager syncManager, ModularPanel panel,
        BooleanSyncValue isAutoPullSyncer) {
        Flow mainColumn = Flow.col()
            .width(SLOT_SIZE)
            .marginTop(12)
            .mainAxisAlignment(Alignment.MainAxis.START)
            .coverChildrenHeight();

        // toggle button for config panel
        IPanelHandler settingsPanel = syncManager
            .syncedPanel("configPanel", true, (manager, handler) -> createStackSizeConfigurationPanel(panel));
        mainColumn.child(new ToggleButton() {

            @Override
            public @NotNull Result onMousePressed(int mouseButton) {
                switch (mouseButton) {
                    case 0:
                        next();
                        playClickSound();
                        return Result.SUCCESS;
                    case 1:
                        if (!settingsPanel.isPanelOpen()) settingsPanel.openPanel();
                        else settingsPanel.closePanel();
                        playClickSound();
                        return Result.SUCCESS;
                }
                return Result.IGNORE;
            }
        }.value(isAutoPullSyncer)
            .size(16)
            .margin(1)
            .setEnabledIf(b -> machine.autoPullAvailable)
            .overlay(true, GTGuiTextures.OVERLAY_BUTTON_AUTOPULL_ME)
            .overlay(false, GTGuiTextures.OVERLAY_BUTTON_AUTOPULL_ME_DISABLED)
            .tooltip(t -> {
                t.addLine(IKey.lang("GT5U.machines.stocking_bus.auto_pull.tooltip.1"));
                t.addLine(IKey.lang("GT5U.machines.stocking_bus.auto_pull.tooltip.2"));
            }));

        // #tr gtnr.super_storage_bus.pull_settings
        // # Configure minimum stock and refresh interval
        // # zh_CN 设置最低库存与刷新间隔
        mainColumn.child(
            new ButtonWidget<>().size(16)
                .margin(1)
                .overlay(IKey.str("..."))
                .addTooltipLine(IKey.lang("gtnr.super_storage_bus.pull_settings"))
                .onMousePressed(button -> {
                    settingsPanel.openPanel();
                    return true;
                }));
        return mainColumn;
    }

    private ModularPanel createStackSizeConfigurationPanel(ModularPanel parent) {
        IntSyncValue minAutoPullStackSizeSyncer = new IntSyncValue(
            machine::getMinAutoPullStackSize,
            machine::setMinAutoPullStackSize).allowC2S();
        IntSyncValue autoPullRefreshTimeSyncer = new IntSyncValue(
            machine::getAutoPullRefreshTime,
            machine::setAutoPullRefreshTime).allowC2S();

        Flow mainColumn = Flow.col()
            .width(144)
            .coverChildrenHeight()
            .marginTop(15)
            .childPadding(3);

        // #tr gtnr.super_storage_bus.minimum_stock
        // # Minimum stock (items)
        // # zh_CN 最低库存（个）
        mainColumn.child(
            IKey.lang("gtnr.super_storage_bus.minimum_stock")
                .asWidget());

        mainColumn.child(
            new TextFieldWidget().value(minAutoPullStackSizeSyncer)
                .numbersInt(1, Integer.MAX_VALUE)
                .formatAsInteger(true)
                .setMaxLength(10)
                .setTextAlignment(Alignment.CENTER)
                .width(144));

        // #tr gtnr.super_storage_bus.refresh_ticks
        // # Refresh interval (ticks)
        // # zh_CN 刷新间隔（tick）
        mainColumn.child(
            IKey.lang("gtnr.super_storage_bus.refresh_ticks")
                .asWidget()
                .maxWidth(144)
                .textAlign(Alignment.Center));

        mainColumn.child(
            new TextFieldWidget().value(autoPullRefreshTimeSyncer)
                .numbersInt(1, Integer.MAX_VALUE)
                .formatAsInteger(true)
                .setMaxLength(10)
                .setTextAlignment(Alignment.CENTER)
                .width(144));

        return createPopUpPanel("configPanel").size(160, 112)
            .relative(parent)
            .center()
            .padding(8)
            .child(mainColumn);
    }

    private Grid createStockSlots(PanelSyncManager syncManager, IItemHandlerModifiable handler) {
        syncManager.registerSlotGroup(STOCK_INV_NAME, slotColumns);
        return new Grid()
            .gridOfWidthHeight(
                slotColumns,
                slotRows,
                (x, y, index) -> new ItemSlot()
                    .slot(
                        new ModularSlot(handler, slotCount + index).slotGroup(STOCK_INV_NAME)
                            .accessibility(false, false))
                    .backgroundOverlay(GTGuiTextures.SLOT_ITEM_DARK))
            .size(gridWidth, VISIBLE_SLOT_ROWS * SLOT_SIZE)
            .scrollable(itemScroll);
    }

    @Override
    protected Widget<?> makeLogoWidget() {
        return MachineGuiTextures.LOGO.asWidget()
            .size(SLOT_SIZE);
    }

    @Override
    protected Flow createBottomRightCornerFlow(ModularPanel panel, PanelSyncManager syncManager) {
        return Flow.row()
            .coverChildren()
            .childPadding(2)
            .verticalCenter()
            .rightRel(0)
            .child(createCircuitSlot(syncManager))
            .child(MEInputCatalystGui.createButton(syncManager, machine.getCatalystInventory(), catalystGuiName()))
            .child(makeLogoWidget());
    }

    String catalystGuiName() {
        return "itemInput";
    }

    @Override
    protected Flow createBottomLeftCornerFlow(ModularPanel panel, PanelSyncManager syncManager) {
        BooleanSyncValue isActiveSyncer = new BooleanSyncValue(machine::isActive);
        BooleanSyncValue isPoweredSyncer = new BooleanSyncValue(machine::isPowered);
        BooleanSyncValue isBootingSyncer = new BooleanSyncValue(machine::isBooting);
        BooleanSyncValue isAllowedToWorkSyncer = new BooleanSyncValue(machine::isAllowedToWork);

        syncManager.syncValue("isActive", isActiveSyncer);
        syncManager.syncValue("isPowered", isPoweredSyncer);
        syncManager.syncValue("isBooting", isBootingSyncer);
        syncManager.syncValue("isAllowedToWork", isAllowedToWorkSyncer);

        // status label
        TextWidget<?> status = IKey.dynamic(() -> {
            boolean isActive = isActiveSyncer.getBoolValue();
            boolean isPowered = isPoweredSyncer.getBoolValue();
            boolean isBooting = isBootingSyncer.getBoolValue();

            String state = WailaText.getPowerState(isActive, isPowered, isBooting);

            if (isActive && isPowered) {
                return MessageFormat.format(
                    "{0} ({1})",
                    EnumChatFormatting.GREEN + state + EnumChatFormatting.RESET,
                    IKey.lang(
                        isAllowedToWorkSyncer.getBoolValue() ? "GT5U.gui.text.enabled" : "GT5U.gui.text.disabled"));
            } else {
                return EnumChatFormatting.DARK_RED + state + EnumChatFormatting.RESET;
            }
        })
            .asWidget()
            .widgetTheme(GTWidgetThemes.DISPLAY_TEXT_WHITE);

        return super.createBottomLeftCornerFlow(panel, syncManager).child(status);
    }

    private ModularPanel createPolicyPanel(ModularPanel parent, BooleanSyncValue autoPull) {
        boolean hasRestocking = machine instanceof SuperRequestableMEInputBus;
        LongSyncValue reserve = new LongSyncValue(() -> {
            ItemPolicy policy = getSelectedPolicy();
            return policy == null ? 0 : policy.reserve;
        }, value -> {
            ItemPolicy policy = getSelectedPolicy();
            if (baseMetaTileEntity.isServerSide() && policy != null) {
                machine.setItemReserve(getSelectedSlot(), value);
            }
        }).allowC2S();
        IntSyncValue batch = new IntSyncValue(() -> {
            ItemPolicy policy = getSelectedPolicy();
            return policy == null ? 0 : policy.batch;
        }, value -> {
            ItemPolicy policy = getSelectedPolicy();
            if (baseMetaTileEntity.isServerSide() && policy != null) {
                machine.setItemBatch(getSelectedSlot(), value);
            }
        }).allowC2S();
        Flow content = Flow.col()
            .coverChildren()
            .childPadding(4)
            .marginTop(16);
        content.child(
            IKey.dynamic(() -> selectedItem == null ? "" : selectedItem.getDisplayName())
                .asWidget()
                .maxWidth(200));
        // #tr gtnr.super_storage_bus.reserve_amount
        // # Keep in ME (items, 0 disables)
        // # zh_CN ME 网络保留量（个，填 0 关闭）
        content.child(
            IKey.lang("gtnr.super_storage_bus.reserve_amount")
                .asWidget());
        content.child(stockAmountField("reserveAmount", reserve, 180).setEnabledIf(widget -> getSelectedSlot() >= 0));
        // #tr gtnr.super_storage_bus.batch_amount
        // # Fixed amount per check (items, 0 disables)
        // # zh_CN 每次配方检查固定可用量（个，填 0 关闭）
        content.child(
            IKey.lang("gtnr.super_storage_bus.batch_amount")
                .asWidget());
        content.child(
            new TextFieldWidget().name("fixedAmount")
                .value(batch)
                .numbersInt(0, Integer.MAX_VALUE)
                .formatAsInteger(true)
                .setMaxLength(10)
                .width(180)
                .setEnabledIf(widget -> getSelectedSlot() >= 0));
        // #tr gtnr.super_storage_bus.batch_help
        // # With a fixed amount, waits for enough stock and consumes only what the recipe needs
        // # zh_CN 设置固定量后，库存足够时才运行，实际只扣除配方消耗
        content.child(
            IKey.lang("gtnr.super_storage_bus.batch_help")
                .asWidget()
                .maxWidth(hasRestocking ? 248 : 200));
        if (machine instanceof SuperRequestableMEInputBus requestable) {
            addRequestSettings(content, requestable, autoPull);
        }
        return createPopUpPanel("itemPolicy").size(hasRestocking ? 272 : 224, hasRestocking ? 196 : 160)
            .relative(parent)
            .center()
            .padding(8)
            .child(content);
    }

    private void addRequestSettings(Flow content, SuperRequestableMEInputBus requestable, BooleanSyncValue autoPull) {
        LongSyncValue target = restockSyncValue(() -> {
            int index = getSelectedSlot();
            return baseMetaTileEntity.isServerSide() && index >= 0 ? requestable.getRestockTarget(index) : 0;
        }, value -> {
            if (!baseMetaTileEntity.isServerSide() || machine.isAutoPullItemList()) return;
            int index = getSelectedSlot();
            if (index >= 0) requestable.setRestockTarget(index, value);
        });
        LongSyncValue amount = restockSyncValue(() -> {
            int index = getSelectedSlot();
            return baseMetaTileEntity.isServerSide() && index >= 0 ? requestable.getRequestAmount(index) : 0;
        }, value -> {
            if (!baseMetaTileEntity.isServerSide() || machine.isAutoPullItemList()) return;
            int index = getSelectedSlot();
            if (index >= 0) requestable.setRequestAmount(index, value);
        });

        // #tr gtnr.super_storage_bus.request_target
        // # Restock target
        // # zh_CN 补货目标
        Flow targetColumn = requestColumn(
            IKey.lang("gtnr.super_storage_bus.request_target"),
            "requestTarget",
            target,
            autoPull);
        // #tr gtnr.super_storage_bus.request_amount
        // # Request amount
        // # zh_CN 请求量
        Flow amountColumn = requestColumn(
            IKey.lang("gtnr.super_storage_bus.request_amount"),
            "requestAmount",
            amount,
            autoPull);
        content.child(
            Flow.row()
                .coverChildren()
                .childPadding(8)
                .child(targetColumn)
                .child(amountColumn));
        // #tr gtnr.super_storage_bus.request_manual
        // # Switch to manual marks to configure automatic restocking.
        // # zh_CN 切换到手动标记后可设置自动补货。
        // #tr gtnr.super_storage_bus.request_help
        // # Target 0 disables restocking. Amount 0 fills the deficit. A positive amount can stock above the target.
        // # zh_CN 目标填 0 关闭补货。请求量填 0 补足差额，填正数按指定数量下单，可超过目标。
        content.child(
            IKey.dynamic(
                () -> IKey
                    .lang(
                        autoPull.getBoolValue() ? "gtnr.super_storage_bus.request_manual"
                            : "gtnr.super_storage_bus.request_help")
                    .get())
                .asWidget()
                .maxWidth(248));
    }

    private static LongSyncValue restockSyncValue(LongSupplier getter, LongConsumer setter) {
        return new LongSyncValue(getter, setter) {

            @Override
            public void read(PacketBuffer buffer) {
                super.read(buffer);
                // An initial server snapshot can arrive after the client starts editing the popup.
                if (!getSyncManager().isClient()) notifyUpdate();
            }
        }.allowC2S();
    }

    private Flow requestColumn(IKey label, String name, LongSyncValue amount, BooleanSyncValue autoPull) {
        return Flow.col()
            .coverChildren()
            .childPadding(2)
            .child(label.asWidget())
            .child(
                stockAmountField(name, amount, REQUEST_FIELD_WIDTH)
                    .setEnabledIf(widget -> !autoPull.getBoolValue() && getSelectedSlot() >= 0));
    }

    private TextFieldWidget stockAmountField(String name, LongSyncValue amount, int width) {
        return new TextFieldWidget().name(name)
            .value(amount)
            .setPattern(STOCK_AMOUNT_INPUT)
            .setValidator(value -> {
                try {
                    return value.isEmpty() ? "0" : Long.toString(Math.max(0, Long.parseLong(value)));
                } catch (NumberFormatException ignored) {
                    return Long.toString(Long.MAX_VALUE);
                }
            })
            .setMaxLength(19)
            .width(width);
    }

    private ItemPolicy getSelectedPolicy() {
        if (!baseMetaTileEntity.isServerSide()) return null;
        int index = getSelectedSlot();
        return index < 0 ? null : machine.getPolicy(index);
    }

    private int getSelectedSlot() {
        if (selectedItem == null) return -1;
        if (selectedSlot >= 0 && matchesSelection(slots[selectedSlot])) return selectedSlot;
        for (int i = 0; i < slotCount; i++) {
            if (matchesSelection(slots[i])) return selectedSlot = i;
        }
        return selectedSlot = -1;
    }

    private boolean matchesSelection(Slot slot) {
        if (slot == null) return false;
        return selectedItemIdentity == null ? GTUtility.areStacksEqual(slot.config, selectedItem)
            : selectedItemIdentity.isSameType(AEItemStack.create(slot.config));
    }

    private final GenericSyncValue<ItemStack, ?> selection = GenericSyncValue.builder(ItemStack.class)
        .getter(() -> selectedItem)
        .setter(value -> {
            selectedItem = GTUtility.copyAmount(1, value);
            selectedItemIdentity = machine instanceof SuperRequestableMEInputBus ? AEItemStack.create(selectedItem)
                : null;
            selectedSlot = -1;
        })
        .adapter(ByteBufAdapters.ITEM_STACK)
        .nullable()
        .build()
        .allowC2S();

}
