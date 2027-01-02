package com.xyp.gtneverreset.common.gui.modularui.singleblock;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;
import static forestry.api.apiculture.BeeManager.beeRoot;
import static gregtech.api.metatileentity.BaseTileEntity.TOOLTIP_DELAY;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.inventory.ClickType;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularContainer;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.utils.item.IItemHandler;
import com.cleanroommc.modularui.utils.serialization.ByteBufAdapters;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.DoubleSyncValue;
import com.cleanroommc.modularui.value.sync.EnumSyncValue;
import com.cleanroommc.modularui.value.sync.GenericListSyncHandler;
import com.cleanroommc.modularui.value.sync.GenericSyncValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.InteractionSyncHandler;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.Widget;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.ProgressWidget;
import com.cleanroommc.modularui.widgets.ToggleButton;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.layout.Grid;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.xyp.gtneverreset.common.machine.basicMachine.BasicIndustrialApiary;

import forestry.api.apiculture.EnumBeeType;
import forestry.api.apiculture.IBee;
import forestry.api.apiculture.IBeeGenome;
import forestry.api.apiculture.IBeeModifier;
import forestry.api.core.EnumHumidity;
import forestry.api.core.EnumTemperature;
import forestry.api.core.ForestryAPI;
import forestry.api.core.IErrorState;
import forestry.api.genetics.AlleleManager;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.modularui2.GTGuiTextures;
import gregtech.api.recipe.BasicUIProperties;
import gregtech.api.util.GTTooltipDataCache;
import gregtech.common.gui.modularui.singleblock.base.MTEBasicMachineBaseGui;
import gregtech.common.gui.modularui.util.MachineModularSlot;

public final class BasicIndustrialApiaryGui extends MTEBasicMachineBaseGui<BasicIndustrialApiary> {

    private final IntSyncValue[] outputCounts = new IntSyncValue[BasicIndustrialApiary.OUTPUT_SLOT_COUNT];
    private Widget<?> errorWidget;

    public BasicIndustrialApiaryGui(BasicIndustrialApiary machine, BasicUIProperties properties) {
        super(machine, properties);
        useGregTechLogo(true);
        for (int i = 0; i < outputCounts.length; i++) {
            final int slot = i;
            outputCounts[i] = new IntSyncValue(() -> machine.getOutputSlotCount(slot));
        }
    }

    @Override
    public ModularPanel build(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        settings.customContainer(ApiaryContainer::new);
        return super.build(data, sync, settings);
    }

    @Override
    protected void registerSyncValues(PanelSyncManager syncManager) {
        super.registerSyncValues(syncManager);
        for (int i = 0; i < outputCounts.length; i++) {
            syncManager.syncValue("outputCount" + i, outputCounts[i]);
        }
    }

    @Override
    protected ParentWidget<?> createContentSection(ModularPanel panel, PanelSyncManager syncManager) {
        Flow mainRow = Flow.row()
            .coverChildren()
            .crossAxisAlignment(Alignment.CrossAxis.CENTER)
            .childPadding(SLOT_SIZE / 2);

        errorWidget = createErrorWidget(panel, syncManager).marginRight(SLOT_SIZE / 2);

        mainRow.child(
            Flow.column()
                .coverChildren()
                .child(createAutoCycleToggleButton())
                .child(createCancelButton()));

        mainRow.child(
            Flow.column()
                .coverChildren()
                .child(
                    new ItemSlot()
                        .slot(
                            new MachineModularSlot(
                                machine.inventoryHandler,
                                machine.getQueenSlotIndex(),
                                baseMetaTileEntity).singletonSlotGroup()
                                    .filter(BasicIndustrialApiary::acceptsQueenSlot))
                        .backgroundOverlay(GTGuiTextures.OVERLAY_SLOT_BEE_QUEEN))
                .child(
                    new ItemSlot()
                        .slot(
                            new MachineModularSlot(
                                machine.inventoryHandler,
                                machine.getDroneSlotIndex(),
                                baseMetaTileEntity).singletonSlotGroup()
                                    .filter(BasicIndustrialApiary::acceptsDroneSlot))
                        .backgroundOverlay(GTGuiTextures.OVERLAY_SLOT_BEE_DRONE)));

        mainRow.child(createProgressBar(panel, syncManager));
        mainRow.child(createOutputGrid());

        return getEmptyContent().child(mainRow);
    }

    private Grid createOutputGrid() {
        final int outputStart = machine.getOutputSlot();
        return new Grid().coverChildren()
            .gridOfWidthHeight(3, 3, (x, y, index) -> {
                final IntSyncValue countSync = outputCounts[index];
                final OutputModularSlot slot = new OutputModularSlot(
                    machine.inventoryHandler,
                    outputStart + index,
                    baseMetaTileEntity,
                    countSync);
                return new OutputSlot(slot, countSync);
            });
    }

    private ToggleButton createAutoCycleToggleButton() {
        // #tr gui.gtnr.basic_industrial_apiary.auto_cycle
        // # Auto-cycle queens, princesses, and drones
        // # zh_CN 自动循环回填蜂后、公主蜂与雄蜂
        return new ToggleButton().value(new BooleanSyncValue(machine::isAutoCycle, machine::setAutoCycle).allowC2S())
            .backgroundOverlay(GTGuiTextures.OVERLAY_SLOT_BEE_QUEEN, GuiTextures.REFRESH)
            .addTooltipLine(StatCollector.translateToLocal("gui.gtnr.basic_industrial_apiary.auto_cycle"))
            .tooltipShowUpTimer(TOOLTIP_DELAY);
    }

    private ButtonWidget<?> createCancelButton() {
        // #tr gui.gtnr.basic_industrial_apiary.cancel
        // # Cancel current queen cycle and return the queen
        // # zh_CN 取消当前蜂后周期并返还蜂后
        return new ButtonWidget<>().syncHandler(new InteractionSyncHandler().setOnMousePressed(mouse -> {
            if (!mouse.isClient() && mouse.mouseButton == 0) {
                machine.cancelProcess();
            }
        }))
            .overlay(GTGuiTextures.OVERLAY_BUTTON_CROSS)
            .addTooltipLine(StatCollector.translateToLocal("gui.gtnr.basic_industrial_apiary.cancel"))
            .tooltipShowUpTimer(TOOLTIP_DELAY);
    }

    @Override
    protected ProgressWidget createProgressBar(ModularPanel panel, PanelSyncManager syncManager) {
        return new ProgressWidget()
            .value(
                new DoubleSyncValue(
                    () -> machine.mMaxProgresstime > 0
                        ? (double) Math.max(0, machine.mProgresstime) / machine.mMaxProgresstime
                        : 0.0))
            .texture(properties.progressBarMUI2, properties.progressBarWidthMUI2)
            .size(properties.progressBarWidthMUI2, properties.progressBarHeightMUI2 / 2)
            .direction(properties.progressBarDirectionMUI2)
            .tooltipShowUpTimer(TOOLTIP_DELAY);
    }

    @Override
    protected Flow createTopRightCornerFlow(ModularPanel panel, PanelSyncManager syncManager) {
        GenericSyncValue<ItemStack, ?> usedQueenSyncer = GenericSyncValue.builder(ItemStack.class)
            .getter(machine::getUsedQueen)
            .adapter(ByteBufAdapters.ITEM_STACK)
            .build();
        EnumSyncValue<EnumTemperature, ?> temperatureSyncer = new EnumSyncValue<>(
            EnumTemperature.class,
            () -> machine.getBaseMetaTileEntity() == null ? EnumTemperature.NONE : machine.getTemperature());
        EnumSyncValue<EnumHumidity, ?> humiditySyncer = new EnumSyncValue<>(
            EnumHumidity.class,
            () -> machine.getBaseMetaTileEntity() == null ? EnumHumidity.NORMAL : machine.getHumidity());

        syncManager.syncValue("usedQueen", usedQueenSyncer);
        syncManager.syncValue("temperature", temperatureSyncer);
        syncManager.syncValue("humidity", humiditySyncer);

        return super.createTopRightCornerFlow(panel, syncManager).child(
            GTGuiTextures.INFORMATION_SYMBOL.asWidget()
                .size(7, 18)
                .tooltipAutoUpdate(true)
                .tooltipBuilder(tooltip -> {
                    final String energyReq = formatNumber(BasicIndustrialApiary.BASE_EUT_USAGE);
                    final String temp = AlleleManager.climateHelper.toDisplay(temperatureSyncer.getValue());
                    final String hum = AlleleManager.climateHelper.toDisplay(humiditySyncer.getValue());
                    final ItemStack usedQueen = usedQueenSyncer.getValue();
                    if (usedQueen != null && machine.getBaseMetaTileEntity() != null
                        && machine.getWorld() != null
                        && beeRoot.isMember(usedQueen, EnumBeeType.QUEEN.ordinal())) {
                        final IBee bee = beeRoot.getMember(usedQueen);
                        if (bee != null && bee.isAnalyzed()) {
                            final IBeeGenome genome = bee.getGenome();
                            final IBeeModifier modeMod = beeRoot.getBeekeepingMode(machine.getWorld())
                                .getBeeModifier();
                            final float territoryMod = modeMod.getTerritoryModifier(null, 1f);
                            final int[] territory = Arrays.stream(genome.getTerritory())
                                .map(i -> (int) (i * territoryMod))
                                .toArray();
                            addTooltipDataToRichTooltip(
                                () -> machine.mTooltipCache.getUncachedTooltipData(
                                    "GT5U.machines.industrialapiary.infoextended.tooltip",
                                    energyReq,
                                    temp,
                                    hum,
                                    genome.getSpeed(),
                                    BasicIndustrialApiary.PRODUCTION_MODIFIER + modeMod.getProductionModifier(null, 0f),
                                    Math.round(genome.getFlowering() * modeMod.getFloweringModifier(null, 1f)),
                                    Math.round(genome.getLifespan() * modeMod.getLifespanModifier(null, null, 1f)),
                                    territory[0],
                                    territory[1],
                                    territory[2])).accept(tooltip);
                            tooltip.titleMargin(0);
                            return;
                        }
                    }
                    addTooltipDataToRichTooltip(
                        () -> machine.mTooltipCache.getUncachedTooltipData(
                            "GT5U.machines.industrialapiary.info.tooltip",
                            energyReq,
                            temp,
                            hum)).accept(tooltip);
                    tooltip.titleMargin(0);
                }));
    }

    @Override
    protected Flow createBottomRightCornerFlow(ModularPanel panel, PanelSyncManager syncManager) {
        return super.createBottomRightCornerFlow(panel, syncManager).child(errorWidget);
    }

    @Override
    protected void initErrors(PanelSyncManager syncManager) {
        super.initErrors(syncManager);

        GenericListSyncHandler<IErrorState> errorStateSyncer = new GenericListSyncHandler.Builder<IErrorState>()
            .getter(machine::getCurrentErrors)
            .deserializer(buffer -> ForestryAPI.errorStateRegistry.getErrorState(buffer.readShort()))
            .serializer((buffer, val) -> buffer.writeShort(val.getID()))
            .build()
            .changeListener(() -> { if (errorWidget != null) errorWidget.markTooltipDirty(); });

        syncManager.syncValue("errorStates", errorStateSyncer);
        BooleanSyncValue apiaryErrorSyncer = new BooleanSyncValue(
            () -> !errorStateSyncer.getValue()
                .isEmpty());
        syncManager.syncValue("apiaryError", apiaryErrorSyncer);

        errorMap.put(apiaryErrorSyncer, () -> {
            List<IErrorState> errors = errorStateSyncer.getValue();
            return new GTTooltipDataCache.TooltipData(
                errors.stream()
                    .filter(state -> state != null)
                    .flatMap(
                        errorState -> Stream.of(
                            EnumChatFormatting.RED
                                + StatCollector.translateToLocal("for." + errorState.getDescription()),
                            EnumChatFormatting.GRAY + StatCollector.translateToLocal("for." + errorState.getHelp())))
                    .toList(),
                Collections.emptyList());
        });
    }

    @Override
    protected ParentWidget<?> createBottomSection(ModularPanel panel, PanelSyncManager syncManager) {
        return new ParentWidget<>().fullWidth()
            .coverChildrenHeight()
            .child(createBottomLeftCornerFlow(panel, syncManager))
            .child(createChargerSlot().horizontalCenter())
            .child(createBottomRightCornerFlow(panel, syncManager));
    }

    @Override
    protected boolean doesAddSpecialSlot() {
        return false;
    }

    private static final class ApiaryContainer extends ModularContainer {

        @Override
        public ItemStack slotClick(int slotId, int button, int mode, EntityPlayer player) {
            if (mode == ClickType.SWAP.toNumber() && button >= 0
                && button < 9
                && slotId >= 0
                && slotId < inventorySlots.size()
                && getSlot(slotId) instanceof OutputModularSlot output) {
                final ItemStack stack = output.getStack();
                if (stack != null && stack.stackSize > stack.getMaxStackSize()) {
                    // Vanilla copies the whole stack to the hotbar and then clears the source.
                    final Slot hotbar = findPlayerSlot(player, button);
                    if (hotbar != null && !hotbar.getHasStack()
                        && output.canTakeStack(player)
                        && hotbar.isItemValid(stack)) {
                        final ItemStack taken = output
                            .decrStackSize(Math.min(stack.getMaxStackSize(), hotbar.getSlotStackLimit()));
                        if (taken != null) {
                            hotbar.putStack(taken);
                            output.onPickupFromSlot(player, taken);
                        }
                    }
                    return null;
                }
            }
            return super.slotClick(slotId, button, mode, player);
        }

        @Override
        public void putStackInSlot(int slotId, ItemStack stack) {
            super.putStackInSlot(slotId, stack);
            if (isClient() && getSlot(slotId) instanceof OutputModularSlot output) output.restoreCount();
        }

        @Override
        public void putStacksInSlots(ItemStack[] stacks) {
            super.putStacksInSlots(stacks);
            for (Object slot : inventorySlots) {
                if (slot instanceof OutputModularSlot output) output.restoreCount();
            }
        }
    }

    private static final class OutputModularSlot extends MachineModularSlot {

        private final IntSyncValue countSync;

        private OutputModularSlot(IItemHandler itemHandler, int index, IGregTechTileEntity baseMetaTileEntity,
            IntSyncValue countSync) {
            super(itemHandler, index, baseMetaTileEntity);
            this.countSync = countSync;
            accessibility(false, true);
            ignoreMaxStackSize(true);
            if (baseMetaTileEntity.isClientSide()) countSync.changeListener(this::restoreCount);
            changeListener((stack, onlyAmountChanged, client, init) -> {
                if (!client && !init) {
                    baseMetaTileEntity.markInventoryBeenModified();
                    baseMetaTileEntity.markDirty();
                }
            });
        }

        private void restoreCount() {
            // Vanilla sends a signed byte. Either the slot or the separate integer sync can arrive first.
            final ItemStack stack = getStack();
            final int count = countSync.getIntValue();
            if (stack != null && count > 0) stack.stackSize = count;
        }
    }

    private static final class OutputSlot extends ItemSlot {

        private final IntSyncValue countSync;

        private OutputSlot(OutputModularSlot slot, IntSyncValue countSync) {
            this.countSync = countSync;
            slot(slot);
            itemTooltip().tooltipBuilder(tooltip -> {
                final ItemStack stack = getSlot().getStack();
                final int count = countSync.getIntValue();
                if (stack != null && count > 1) {
                    // #tr gui.gtnr.basic_industrial_apiary.output_amount
                    // # Stored: %s / %s
                    // # zh_CN 存量：%s / %s
                    tooltip.addLine(
                        EnumChatFormatting.GRAY + StatCollector.translateToLocalFormatted(
                            "gui.gtnr.basic_industrial_apiary.output_amount",
                            formatNumber(count),
                            formatNumber(BasicIndustrialApiary.OUTPUT_SLOT_STACK_LIMIT)));
                }
            });
        }

        @Override
        protected void drawSlotAmountText(int amount, String format) {
            final int synced = countSync.getIntValue();
            GuiDraw.drawScaledAmountText(
                synced > 0 ? synced : amount,
                format,
                0,
                0,
                getArea().width - 1,
                getArea().height - 1,
                Alignment.BottomRight,
                1);
        }
    }
}
