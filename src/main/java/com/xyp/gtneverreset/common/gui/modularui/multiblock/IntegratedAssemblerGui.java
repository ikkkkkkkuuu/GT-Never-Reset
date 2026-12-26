package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Color;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.xyp.gtneverreset.common.machine.multiblock.IntegratedAssembler;

import gregtech.api.modularui2.GTGuiTextures;

public class IntegratedAssemblerGui extends CrossRecipeMultiblockGui<IntegratedAssembler> {

    private static final String PRECISION_TIER_SYNC_KEY = "integratedAssemblerPrecisionTier";

    public IntegratedAssemblerGui(IntegratedAssembler multiblock) {
        super(multiblock);
        machineModeIcons.clear();
        withMachineModeIcons(
            GTGuiTextures.OVERLAY_BUTTON_MACHINEMODE_PACKAGER,
            GTGuiTextures.OVERLAY_BUTTON_MACHINEMODE_RESEARCH,
            GTGuiTextures.OVERLAY_SLOT_CIRCUIT,
            GTGuiTextures.OVERLAY_BUTTON_ASSEMBLER_MODE);
    }

    @Override
    protected void registerSyncValues(PanelSyncManager syncManager) {
        super.registerSyncValues(syncManager);
        syncManager.syncValue(PRECISION_TIER_SYNC_KEY, new IntSyncValue(multiblock::getPrecisionTier));
    }

    @Override
    protected ListWidget<IWidget, ?> createTerminalTextWidget(PanelSyncManager syncManager, ModularPanel parent) {
        IntSyncValue tierSync = syncManager.findSyncHandler(PRECISION_TIER_SYNC_KEY, IntSyncValue.class);
        return super.createTerminalTextWidget(syncManager, parent).child(
            IKey.dynamic(() -> IntegratedAssembler.precisionTierText(tierSync.getIntValue()))
                .asWidget()
                .color(Color.WHITE.main)
                .fullWidth()
                .setEnabledIf(widget -> tierSync.getIntValue() >= 0));
    }
}
