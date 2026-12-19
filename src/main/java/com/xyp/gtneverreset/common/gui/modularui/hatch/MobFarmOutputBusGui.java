package com.xyp.gtneverreset.common.gui.modularui.hatch;

import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.xyp.gtneverreset.common.machine.hatch.MobFarmOutputBus;

import gregtech.common.gui.modularui.hatch.base.MTEHatchBaseGui;
import gregtech.common.modularui2.widget.builder.ItemSlotGridBuilder;

public final class MobFarmOutputBusGui extends MTEHatchBaseGui<MobFarmOutputBus> {

    public MobFarmOutputBusGui(MobFarmOutputBus bus) {
        super(bus);
    }

    @Override
    protected boolean supportsBottomRowOverlap() {
        return true;
    }

    @Override
    protected ParentWidget<?> createContentSection(ModularPanel panel, PanelSyncManager sync) {
        return super.createContentSection(panel, sync).child(
            new ItemSlotGridBuilder(machine.inventoryHandler, sync).size(MobFarmOutputBus.SIDE)
                .canPut(false)
                .build()
                .center());
    }
}
