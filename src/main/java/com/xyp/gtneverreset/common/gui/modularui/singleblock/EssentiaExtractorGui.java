package com.xyp.gtneverreset.common.gui.modularui.singleblock;

import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.DoubleValue;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.ProgressWidget;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.xyp.gtneverreset.common.machine.basicMachine.EssentiaExtractor;

import gregtech.api.recipe.BasicUIProperties;
import gregtech.common.gui.modularui.singleblock.base.MTEBasicMachineBaseGui;
import gregtech.common.gui.modularui.util.MachineModularSlot;

public final class EssentiaExtractorGui extends MTEBasicMachineBaseGui<EssentiaExtractor> {

    private final BooleanSyncValue online = new BooleanSyncValue(machine::isActive);
    private final BooleanSyncValue blocked = new BooleanSyncValue(machine::isStorageBlocked);
    private final IntSyncValue progress = new IntSyncValue(
        () -> machine.mMaxProgresstime > 0 ? Math.max(0, machine.mProgresstime) : -1);

    public EssentiaExtractorGui(EssentiaExtractor machine, BasicUIProperties properties) {
        super(machine, properties);
        useGregTechLogo(true);
    }

    @Override
    protected void registerSyncValues(PanelSyncManager sync) {
        super.registerSyncValues(sync);
        sync.syncValue("online", online);
        sync.syncValue("storageBlocked", blocked);
        sync.syncValue("progress", progress);
    }

    @Override
    protected ParentWidget<?> createContentSection(ModularPanel panel, PanelSyncManager sync) {
        return super.createContentSection(panel, sync).child(
            IKey.dynamic(this::statusText)
                .asWidget()
                .fullWidth()
                .height(12)
                .alignment(Alignment.CENTER)
                .top(2));
    }

    private String statusText() {
        if (!online.getBoolValue()) {
            // #tr gui.gtnr.essentia_extractor.offline
            // # ME network offline
            // # zh_CN ME 网络离线
            return StatCollector.translateToLocal("gui.gtnr.essentia_extractor.offline");
        }
        if (blocked.getBoolValue()) {
            // #tr gui.gtnr.essentia_extractor.blocked
            // # Waiting for essentia storage
            // # zh_CN 等待 ME 源质存储空间
            return StatCollector.translateToLocal("gui.gtnr.essentia_extractor.blocked");
        }
        if (progress.getIntValue() >= 0) {
            // #tr gui.gtnr.essentia_extractor.running
            // # Extracting · %s s left
            // # zh_CN 分解中 · 剩余 %s 秒
            return StatCollector.translateToLocalFormatted(
                "gui.gtnr.essentia_extractor.running",
                (EssentiaExtractor.TICKS_PER_ITEM - progress.getIntValue() + 19) / 20);
        }
        // #tr gui.gtnr.essentia_extractor.ready
        // # ME network online
        // # zh_CN ME 网络已连接
        return StatCollector.translateToLocal("gui.gtnr.essentia_extractor.ready");
    }

    @Override
    protected ParentWidget<?> createItemInputSlots(ModularPanel panel, PanelSyncManager sync) {
        return new ParentWidget<>().size(3 * SLOT_SIZE)
            .child(
                new ItemSlot()
                    .slot(
                        new MachineModularSlot(machine.inventoryHandler, machine.getInputSlot(), baseMetaTileEntity)
                            .slotGroup("item_inv")
                            .filter(EssentiaExtractor::acceptsItem))
                    .verticalCenter()
                    .rightRel(0));
    }

    @Override
    protected ParentWidget<?> createItemOutputSlots(ModularPanel panel, PanelSyncManager sync) {
        return new ParentWidget<>().size(3 * SLOT_SIZE)
            .child(
                IKey.str("ME")
                    .asWidget()
                    .size(SLOT_SIZE)
                    .alignment(Alignment.CENTER)
                    .verticalCenter());
    }

    @Override
    protected ProgressWidget createProgressBar(ModularPanel panel, PanelSyncManager sync) {
        return new ProgressWidget()
            .value(
                new DoubleValue.Dynamic(
                    () -> (double) Math.max(0, progress.getIntValue()) / EssentiaExtractor.TICKS_PER_ITEM,
                    null))
            .texture(progressBarTexture, properties.progressBarWidthMUI2)
            .size(properties.progressBarWidthMUI2, properties.progressBarHeightMUI2 / 2)
            .direction(properties.progressBarDirectionMUI2);
    }

    @Override
    protected boolean doesAddSpecialSlot() {
        return false;
    }
}
