package com.xyp.gtneverreset.common.gui.modularui.hatch;

import static gregtech.api.modularui2.GTGuis.createPopUpPanel;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidTankInfo;
import net.minecraftforge.fluids.IFluidTank;

import org.jetbrains.annotations.NotNull;

import com.cleanroommc.modularui.api.IPanelHandler;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.DynamicDrawable;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.RichTooltip;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.utils.MouseData;
import com.cleanroommc.modularui.utils.fluid.FluidInteractions;
import com.cleanroommc.modularui.utils.serialization.ByteBufAdapters;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.FluidSlotSyncHandler;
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
import com.cleanroommc.modularui.widgets.slot.FluidSlot;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.xyp.gtneverreset.common.gui.modularui.MachineGuiTextures;
import com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputHatch;
import com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputHatch.FluidPolicy;
import com.xyp.gtneverreset.common.machine.hatch.SuperRequestableMEInputHatch;

import appeng.core.localization.WailaText;
import appeng.me.GridAccessException;
import gregtech.api.modularui2.GTGuiTextures;
import gregtech.api.modularui2.GTWidgetThemes;
import gregtech.api.util.GTDataUtils;
import gregtech.api.util.GTUtility;
import gregtech.common.gui.modularui.adapter.MTEHatchInputMESlotAdapter;
import gregtech.common.gui.modularui.hatch.base.MTEHatchBaseGui;
import gregtech.common.tileentities.machines.MTEHatchInputME.Slot;

public class SuperAdvancedMEInputHatchGui extends MTEHatchBaseGui<SuperAdvancedMEInputHatch> {

    private static final String FILTER_INV_NAME = "fluid_filter_inv";
    private static final String STOCK_INV_NAME = "fluid_stock_inv";
    private static final String PULL_SETTINGS_PANEL = "fluidConfigPanel";
    private static final int VISIBLE_SLOT_ROWS = 4;
    private static final Pattern STOCK_AMOUNT_INPUT = Pattern.compile("[0-9]*");
    private static final MTEHatchInputMESlotAdapter SLOT_ADAPTER = new MTEHatchInputMESlotAdapter();
    private final Slot[] slots;
    private final int slotCount;
    private final int slotColumns;
    private final int slotRows;
    private final int gridWidth;
    private final int filterWidth;
    private final long[] availableAmounts;
    private final VerticalScrollData fluidScroll = new VerticalScrollData();
    private FluidStack selectedFluid;
    private IPanelHandler policyPanel;

    public SuperAdvancedMEInputHatchGui(SuperAdvancedMEInputHatch hatch, Slot[] slots) {
        super(hatch);
        this.slots = slots;
        slotCount = hatch.getStorageSlotCount();
        slotColumns = hatch instanceof SuperRequestableMEInputHatch ? 8 : 9;
        slotRows = slotCount / slotColumns;
        gridWidth = slotColumns * SLOT_SIZE + 4;
        filterWidth = 2 * gridWidth + SLOT_SIZE;
        availableAmounts = new long[slotCount];
    }

    @Override
    public void registerSyncValues(PanelSyncManager syncManager) {
        super.registerSyncValues(syncManager);
        registerSlotPreviews(syncManager);
    }

    void registerSlotPreviews(PanelSyncManager syncManager) {
        var slotSyncHandler = GenericListSyncHandler.<SlotPreview>builder()
            .getter(this::collectSlotPreviews)
            .setter(this::applySlotPreviews)
            .adapter(ByteBufAdapters.makeAdapter(buffer -> {
                Slot slot = SLOT_ADAPTER.deserialize(buffer);
                return slot == null ? null : new SlotPreview(slot, buffer.readLong());
            }, (buffer, preview) -> {
                SLOT_ADAPTER.serialize(buffer, preview == null ? null : preview.slot());
                if (preview != null) buffer.writeLong(preview.available());
            }, null))
            .build();
        syncManager.syncValue("fluidSlots", slotSyncHandler);
    }

    private List<SlotPreview> collectSlotPreviews() {
        List<SlotPreview> previews = new ArrayList<>(slotCount);
        for (int index = 0; index < slotCount; index++) {
            Slot slot = slots[index];
            if (slot == null) {
                previews.add(null);
                continue;
            }
            Slot copy = new Slot(slot.config.copy());
            copy.extracted = slot.extracted == null ? null : slot.extracted.copy();
            copy.extractedAmount = slot.extractedAmount;
            previews.add(new SlotPreview(copy, machine.getRecipeAvailableAmount(index)));
        }
        return previews;
    }

    private void applySlotPreviews(List<SlotPreview> previews) {
        for (int index = 0; index < slotCount; index++) {
            SlotPreview preview = previews.get(index);
            machine.setSlotPreview(index, preview == null ? null : preview.slot());
            availableAmounts[index] = preview == null ? 0 : preview.available();
        }
    }

    @Override
    protected int getBasePanelHeight() {
        return 238;
    }

    @Override
    protected int getBasePanelWidth() {
        return filterWidth + 16;
    }

    @Override
    protected ParentWidget<?> createContentSection(ModularPanel panel, PanelSyncManager syncManager) {
        return super.createContentSection(panel, syncManager).child(createStorageControls(panel, syncManager));
    }

    Flow createStorageControls(ModularPanel panel, PanelSyncManager syncManager) {
        syncManager.syncValue("selectedFluid", selection);
        BooleanSyncValue isAutoPullSyncer = new BooleanSyncValue(
            machine::isAutoPullFluidList,
            machine::setAutoPullFluidList).allowC2S();
        policyPanel = syncManager
            .syncedPanel("fluidPolicy", true, (manager, handler) -> createPolicyPanel(panel, isAutoPullSyncer));

        Flow mainRow = Flow.row()
            .coverChildren()
            .crossAxisAlignment(Alignment.CrossAxis.START);

        // #tr gtnr.super_storage.fluid_marks
        // # Fluid marks
        // # zh_CN 流体标记
        mainRow.child(
            Flow.col()
                .coverChildren()
                .childPadding(3)
                .child(
                    IKey.lang("gtnr.super_storage.fluid_marks")
                        .asWidget())
                .child(createFilterSlots(syncManager, isAutoPullSyncer)));
        mainRow.child(createMiddleColumn(syncManager, panel, isAutoPullSyncer));
        mainRow.child(
            Flow.col()
                .coverChildren()
                .childPadding(3)
                .child(
                    IKey.lang("gtnr.super_storage_bus.available")
                        .asWidget())
                .child(createStockSlots(syncManager)));

        return Flow.col()
            .coverChildren()
            .childPadding(4)
            .child(mainRow)
            .child(createFluidFilter(syncManager, isAutoPullSyncer));
    }

    private Flow createFluidFilter(PanelSyncManager sync, BooleanSyncValue autoPull) {
        StringSyncValue expression = new StringSyncValue(machine::getFluidFilter, machine::setFluidFilter).allowC2S();
        BooleanSyncValue valid = new BooleanSyncValue(machine::isFluidFilterValid);
        sync.syncValue("fluidFilterValid", valid);
        Flow content = Flow.col()
            .width(filterWidth)
            .coverChildrenHeight()
            .childPadding(3);
        content.child(IKey.dynamic(() -> {
            if (!valid.getBoolValue()) {
                // #tr gtnr.super_storage.filter_invalid
                // # Invalid regex: auto-pull paused
                // # zh_CN 正则表达式有误，已暂停自动拉取
                return EnumChatFormatting.RED + IKey.lang("gtnr.super_storage.filter_invalid")
                    .get();
            }
            if (!autoPull.getBoolValue()) {
                // #tr gtnr.super_storage.filter_manual
                // # Fluid ID filter (regex, inactive in manual mode)
                // # zh_CN 流体 ID 过滤（正则表达式，手动模式不生效）
                return IKey.lang("gtnr.super_storage.filter_manual")
                    .get();
            }
            if (expression.getStringValue()
                .isEmpty()) {
                // #tr gtnr.super_storage.filter_all
                // # Fluid ID filter (regex, empty: all fluids)
                // # zh_CN 流体 ID 过滤（正则表达式，留空表示全部）
                return IKey.lang("gtnr.super_storage.filter_all")
                    .get();
            }
            // #tr gtnr.super_storage.filter_active
            // # Fluid ID filter (regex active)
            // # zh_CN 流体 ID 过滤（正则表达式已启用）
            return EnumChatFormatting.DARK_GREEN + IKey.lang("gtnr.super_storage.filter_active")
                .get();
        })
            .asWidget()
            .maxWidth(filterWidth));
        // #tr gtnr.super_storage.filter_help
        // # Matches registered fluid names; case sensitive. Empty: all fluids. Example: ^(water|steam)$
        // # zh_CN 匹配流体注册名称，区分大小写；留空不限。例如：^(water|steam)$
        content.child(
            new TextFieldWidget().value(expression)
                .setMaxLength(SuperAdvancedMEInputHatch.MAX_FILTER_LENGTH)
                .width(filterWidth)
                .height(16)
                .addTooltipLine(IKey.lang("gtnr.super_storage.filter_help")));
        return content;
    }

    private boolean containsSuchStack(FluidStack tStack) {
        return Stream.of(slots)
            .filter(Objects::nonNull)
            .anyMatch(slot -> GTUtility.areFluidsEqual(slot.config, tStack));
    }

    private Grid createFilterSlots(PanelSyncManager syncManager, BooleanSyncValue isAutoPullSyncer) {
        syncManager.registerSlotGroup(FILTER_INV_NAME, slotRows);

        return new Grid().gridOfWidthHeight(slotColumns, slotRows, ($x, $y, index) -> new FluidSlot() {

            @Override
            public @NotNull Result onMousePressed(int button) {
                if (button == 1 && getFluidStack() != null) {
                    selection.setValue(getFluidStack());
                    policyPanel.openPanel();
                    return Result.SUCCESS;
                }
                return super.onMousePressed(button);
            }

            @Override
            protected void addToolTip(RichTooltip tooltip) {
                FluidStack fluid = getFluidStack();

                if (fluid != null) {
                    tooltip.addFromFluid(fluid);
                    // #tr gtnr.super_storage.configure_slot
                    // # Right-click: reserve and batch settings
                    // # zh_CN 右键：配置保留量与固定抽取量
                    tooltip.addLine(IKey.lang("gtnr.super_storage.configure_slot"));

                    if (!isAutoPullSyncer.getBoolValue()) {
                        tooltip.addLine(IKey.lang("modularui2.fluid.phantom.clear"));
                    }
                } else {
                    tooltip.addLine(IKey.lang("modularui2.fluid.empty"));
                }

                if (isAutoPullSyncer.getBoolValue()) {
                    tooltip.addLine(IKey.lang("GT5U.machines.stocking_bus.cannot_set_slot"));
                }
            }
        }.syncHandler(new FluidSlotSyncHandler(new ConfigFluidTank(index)) {

            @Override
            public void tryScrollPhantom(MouseData mouseData) {}

            @Override
            protected void tryClickPhantom(MouseData mouseData, ItemStack cursorStack) {
                if (mouseData.mouseButton != 0 || isAutoPullSyncer.getBoolValue()) return;

                FluidStack heldFluid = FluidInteractions.getFluidForItem(cursorStack);

                if (heldFluid != null && containsSuchStack(heldFluid)) return;

                if (!baseMetaTileEntity.isServerSide()) return;
                machine.setSlotConfig(index, GTUtility.copyAmount(1, heldFluid));

                if (baseMetaTileEntity.isServerSide()) {
                    try {
                        machine.updateInformationSlot(index);
                    } catch (GridAccessException e) {
                        // :P
                    }
                }
            }
        }.phantom(true)
            .controlsAmount(false))
            .backgroundOverlay(
                new DynamicDrawable(
                    () -> !isAutoPullSyncer.getBoolValue() ? GTGuiTextures.SLOT_FLUID_DARK : GuiTextures.SLOT_FLUID),
                GTGuiTextures.OVERLAY_SLOT_ARROW_ME))
            .size(gridWidth, VISIBLE_SLOT_ROWS * SLOT_SIZE)
            .scrollable(fluidScroll);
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
            .syncedPanel(PULL_SETTINGS_PANEL, true, (manager, handler) -> createStackSizeConfigurationPanel(panel));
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
                t.addLine(IKey.lang("GT5U.machines.stocking_hatch.auto_pull.tooltip.1"));
                t.addLine(IKey.lang("GT5U.machines.stocking_hatch.auto_pull.tooltip.2"));
            }));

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
        IntSyncValue minAutoPullAmountSyncer = new IntSyncValue(
            machine::getMinAutoPullAmount,
            machine::setMinAutoPullAmount).allowC2S();
        IntSyncValue autoPullRefreshTimeSyncer = new IntSyncValue(
            machine::getAutoPullRefreshTime,
            machine::setAutoPullRefreshTime).allowC2S();

        Flow mainColumn = Flow.col()
            .width(144)
            .coverChildrenHeight()
            .marginTop(15)
            .childPadding(3);

        // #tr gtnr.super_storage.minimum_stock
        // # Minimum stock (L)
        // # zh_CN 最低库存（L）
        mainColumn.child(
            IKey.lang("gtnr.super_storage.minimum_stock")
                .asWidget());

        // stack size text field
        mainColumn.child(
            new TextFieldWidget().value(minAutoPullAmountSyncer)
                .numbersInt(1, Integer.MAX_VALUE)
                .formatAsInteger(true)
                .setMaxLength(10)
                .setTextAlignment(Alignment.CENTER)
                .width(144));

        // refresh time label
        mainColumn.child(
            IKey.lang("gtnr.super_storage_bus.refresh_ticks")
                .asWidget()
                .maxWidth(144)
                .textAlign(Alignment.Center));

        // refresh time text field
        mainColumn.child(
            new TextFieldWidget().value(autoPullRefreshTimeSyncer)
                .numbersInt(1, Integer.MAX_VALUE)
                .formatAsInteger(true)
                .setMaxLength(10)
                .setTextAlignment(Alignment.CENTER)
                .width(144));

        return createPopUpPanel(PULL_SETTINGS_PANEL).size(160, 112)
            .relative(parent)
            .center()
            .padding(8)
            .child(mainColumn);
    }

    private Grid createStockSlots(PanelSyncManager syncManager) {
        syncManager.registerSlotGroup(STOCK_INV_NAME, slotRows);

        return new Grid().gridOfWidthHeight(slotColumns, slotRows, ($x, $y, index) -> new FluidSlot() {

            @Override
            public double getBaseUnitAmount(double amount) {
                return super.getBaseUnitAmount(availableAmounts[index]);
            }

            @Override
            protected void addToolTip(RichTooltip tooltip) {
                FluidStack fluid = getFluidStack();

                if (fluid != null) {
                    tooltip.addFromFluid(fluid);
                    tooltip.addLine(
                        IKey.lang(
                            "modularui2.fluid.phantom.amount",
                            String.format("%,d", availableAmounts[index]),
                            getUnit()));
                    addAdditionalFluidInfo(tooltip, fluid);

                    if (!Interactable.hasShiftDown()) {
                        tooltip.addLine(IKey.lang("modularui2.tooltip.shift"));
                    }
                } else {
                    tooltip.addLine(IKey.lang("modularui2.fluid.empty"));
                }
            }
        }.syncHandler(new FluidSlotSyncHandler(new ExtractedFluidTank(index)) {

            @Override
            protected void tryClickPhantom(MouseData mouseData, ItemStack cursorStack) {}

            @Override
            public void tryScrollPhantom(MouseData mouseData) {}
        }.phantom(true))
            .backgroundOverlay(GTGuiTextures.SLOT_ITEM_DARK))
            .size(gridWidth, VISIBLE_SLOT_ROWS * SLOT_SIZE)
            .scrollable(fluidScroll);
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

    @Override
    protected Widget<?> makeLogoWidget() {
        return MachineGuiTextures.LOGO.asWidget()
            .size(SLOT_SIZE);
    }

    @Override
    protected Flow createBottomRightCornerFlow(ModularPanel panel, PanelSyncManager syncManager) {
        return super.createBottomRightCornerFlow(panel, syncManager)
            .child(MEInputCatalystGui.createButton(syncManager, machine.getCatalystInventory(), "fluidInput"));
    }

    private ModularPanel createPolicyPanel(ModularPanel parent, BooleanSyncValue autoPull) {
        LongSyncValue reserve = new LongSyncValue(() -> {
            FluidPolicy policy = getSelectedPolicy();
            return policy == null ? 0 : policy.reserve;
        }, value -> {
            FluidPolicy policy = getSelectedPolicy();
            if (baseMetaTileEntity.isServerSide() && policy != null) {
                policy.reserve = Math.max(0, value);
                machine.policyChanged();
            }
        }).allowC2S();
        IntSyncValue batch = new IntSyncValue(() -> {
            FluidPolicy policy = getSelectedPolicy();
            return policy == null ? 0 : policy.batch;
        }, value -> {
            FluidPolicy policy = getSelectedPolicy();
            if (baseMetaTileEntity.isServerSide() && policy != null) {
                policy.batch = Math.max(0, value);
                machine.policyChanged();
            }
        }).allowC2S();
        Flow content = Flow.col()
            .coverChildren()
            .childPadding(4)
            .marginTop(16);
        content.child(
            IKey.dynamic(() -> selectedFluid == null ? "" : selectedFluid.getLocalizedName())
                .asWidget()
                .maxWidth(200));
        // #tr gtnr.super_storage.reserve_amount
        // # Keep in ME (mB)
        // # zh_CN ME网络保留量（mB）
        content.child(
            IKey.lang("gtnr.super_storage.reserve_amount")
                .asWidget());
        content.child(
            stockAmountField(reserve).name("reserveAmount")
                .setEnabledIf(widget -> getSelectedSlot() >= 0));
        // #tr gtnr.super_storage.batch_amount
        // # Fixed amount per recipe check (mB)
        // # zh_CN 每次配方检查固定量（mB）
        content.child(
            IKey.lang("gtnr.super_storage.batch_amount")
                .asWidget());
        content.child(
            new TextFieldWidget().name("fixedAmount")
                .value(batch)
                .numbersInt(0, Integer.MAX_VALUE)
                .formatAsInteger(true)
                .setMaxLength(10)
                .width(180)
                .setEnabledIf(widget -> getSelectedSlot() >= 0));
        // #tr gtnr.super_storage.batch_help
        // # 0 disables a limit. The fixed amount must be available before processing.
        // # zh_CN 填 0 关闭对应限制。可用量不足固定量时等待。
        content.child(
            IKey.lang("gtnr.super_storage.batch_help")
                .asWidget()
                .maxWidth(200));
        int width = 224;
        int height = 160;
        if (machine instanceof SuperRequestableMEInputHatch requestable) {
            LongSyncValue target = new LongSyncValue(() -> {
                int index = getSelectedSlot();
                return baseMetaTileEntity.isServerSide() && index >= 0 ? requestable.getRequestTarget(index) : 0;
            }, value -> {
                if (!baseMetaTileEntity.isServerSide() || machine.isAutoPullFluidList()) return;
                int index = getSelectedSlot();
                if (index >= 0) requestable.setRequestTarget(index, Math.max(0, value));
            }).allowC2S();
            IntSyncValue requestAmount = new IntSyncValue(() -> {
                int index = getSelectedSlot();
                return baseMetaTileEntity.isServerSide() && index >= 0 ? requestable.getRequestAmount(index) : 0;
            }, value -> {
                if (!baseMetaTileEntity.isServerSide() || machine.isAutoPullFluidList()) return;
                int index = getSelectedSlot();
                if (index >= 0) requestable.setRequestAmount(index, Math.max(0, value));
            }).allowC2S();
            // #tr gtnr.super_storage.fluid_request_target
            // # Refill target (mB)
            // # zh_CN 补货目标（mB）
            Flow targetColumn = Flow.col()
                .coverChildren()
                .childPadding(2)
                .child(
                    IKey.lang("gtnr.super_storage.fluid_request_target")
                        .asWidget())
                .child(
                    stockAmountField(target).name("requestTarget")
                        .width(120)
                        .setEnabledIf(widget -> !autoPull.getBoolValue() && getSelectedSlot() >= 0));
            // #tr gtnr.super_storage.fluid_request_amount
            // # Request amount (mB)
            // # zh_CN 请求量（mB）
            Flow amountColumn = Flow.col()
                .coverChildren()
                .childPadding(2)
                .child(
                    IKey.lang("gtnr.super_storage.fluid_request_amount")
                        .asWidget())
                .child(
                    new TextFieldWidget().name("requestAmount")
                        .value(requestAmount)
                        .numbersInt(0, Integer.MAX_VALUE)
                        .formatAsInteger(true)
                        .setMaxLength(10)
                        .width(120)
                        .setEnabledIf(widget -> !autoPull.getBoolValue() && getSelectedSlot() >= 0));
            content.child(
                Flow.row()
                    .coverChildren()
                    .childPadding(8)
                    .child(targetColumn)
                    .child(amountColumn));
            // #tr gtnr.super_storage.fluid_request_help
            // # Target 0 disables requests. Amount 0 fills the deficit. A positive amount sets the order size.
            // # zh_CN 补货目标为 0 时关闭请求。请求量为 0 时补差额，填正数时按该数量下单。
            content.child(
                IKey.lang("gtnr.super_storage.fluid_request_help")
                    .asWidget()
                    .maxWidth(248));
            width = 272;
            height = 196;
        }
        return createPopUpPanel("fluidPolicy").size(width, height)
            .relative(parent)
            .center()
            .padding(8)
            .child(content);
    }

    private TextFieldWidget stockAmountField(LongSyncValue amount) {
        return new TextFieldWidget().value(amount)
            .setPattern(STOCK_AMOUNT_INPUT)
            .setValidator(value -> {
                try {
                    return value.isEmpty() ? "0" : Long.toString(Long.parseLong(value));
                } catch (NumberFormatException ignored) {
                    return Long.toString(Long.MAX_VALUE);
                }
            })
            .setMaxLength(19)
            .width(180);
    }

    private FluidPolicy getSelectedPolicy() {
        if (!baseMetaTileEntity.isServerSide()) return null;
        int index = getSelectedSlot();
        return index < 0 ? null : machine.getPolicy(index);
    }

    private int getSelectedSlot() {
        if (selectedFluid == null) return -1;
        for (int i = 0; i < slotCount; i++) {
            if (slots[i] != null && GTUtility.areFluidsEqual(slots[i].config, selectedFluid)) return i;
        }
        return -1;
    }

    private final GenericSyncValue<FluidStack, ?> selection = GenericSyncValue.builder(FluidStack.class)
        .getter(() -> selectedFluid)
        .setter(value -> selectedFluid = GTUtility.copyAmount(1, value))
        .adapter(ByteBufAdapters.FLUID_STACK)
        .nullable()
        .build()
        .allowC2S();

    protected class ConfigFluidTank implements IFluidTank {

        private final int slotIndex;

        public ConfigFluidTank(int slotIndex) {
            this.slotIndex = slotIndex;
        }

        @Override
        public FluidStack getFluid() {
            Slot slot = GTDataUtils.getIndexSafe(slots, slotIndex);

            if (slot == null) return null;

            return slot.config;
        }

        @Override
        public int getFluidAmount() {
            Slot slot = GTDataUtils.getIndexSafe(slots, slotIndex);

            return slot == null ? 0 : 1;
        }

        @Override
        public int getCapacity() {
            return 1;
        }

        @Override
        public FluidTankInfo getInfo() {
            return new FluidTankInfo(this);
        }

        @Override
        public int fill(FluidStack resource, boolean doFill) {
            return 0;
        }

        @Override
        public FluidStack drain(int maxDrain, boolean doDrain) {
            return null;
        }
    }

    protected class ExtractedFluidTank implements IFluidTank {

        private final int slotIndex;

        public ExtractedFluidTank(int slotIndex) {
            this.slotIndex = slotIndex;
        }

        @Override
        public FluidStack getFluid() {
            Slot slot = GTDataUtils.getIndexSafe(slots, slotIndex);

            if (slot == null) return null;

            return slot.getOriginalExtracted();
        }

        @Override
        public int getFluidAmount() {
            Slot slot = GTDataUtils.getIndexSafe(slots, slotIndex);

            if (slot == null) return 0;

            return slot.extractedAmount;
        }

        @Override
        public int getCapacity() {
            return Integer.MAX_VALUE;
        }

        @Override
        public FluidTankInfo getInfo() {
            return new FluidTankInfo(this);
        }

        @Override
        public int fill(FluidStack resource, boolean doFill) {
            return 0;
        }

        @Override
        public FluidStack drain(int maxDrain, boolean doDrain) {
            return null;
        }
    }

    private record SlotPreview(Slot slot, long available) {}
}
