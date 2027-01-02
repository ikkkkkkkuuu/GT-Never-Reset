package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widgets.ToggleButton;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.xyp.gtneverreset.common.machine.multiblock.LargeOreProcessor;

import gregtech.api.modularui2.GTGuiTextures;

public final class LargeOreProcessorGui extends GTNRMultiBlockBaseGui<LargeOreProcessor> {

    public LargeOreProcessorGui(LargeOreProcessor machine) {
        super(machine);
    }

    @Override
    protected Flow createLeftPanelGapRow(ModularPanel parent, PanelSyncManager sync) {
        BooleanSyncValue passthrough = new BooleanSyncValue(
            multiblock::isPassthroughEnabled,
            multiblock::setPassthroughEnabled).allowC2S();
        sync.syncValue("orePassthrough", passthrough);
        return super.createLeftPanelGapRow(parent, sync).child(
            new ToggleButton().name("orePassthrough")
                .value(passthrough)
                .overlay(false, GTGuiTextures.OVERLAY_BUTTON_BLOCK_OUTPUT)
                .overlay(true, GTGuiTextures.OVERLAY_BUTTON_ALLOW_OUTPUT)
                .tooltipBuilder(t -> {
                    // #tr gtnr.gui.large_ore_processor.passthrough
                    // # Item passthrough
                    // # zh_CN 物品透传
                    t.addLine(IKey.lang("gtnr.gui.large_ore_processor.passthrough"));
                    t.addLine(
                        IKey.dynamic(
                            () -> passthrough.getBoolValue()
                                // #tr gtnr.gui.large_ore_processor.passthrough_on
                                // # ON: Send items without a recipe to the output bus
                                // # zh_CN 已开启：将无配方物品送往输出总线
                                ? StatCollector.translateToLocal("gtnr.gui.large_ore_processor.passthrough_on")
                                // #tr gtnr.gui.large_ore_processor.passthrough_off
                                // # OFF: Leave items without a recipe in the input
                                // # zh_CN 已关闭：无配方物品留在输入端
                                : StatCollector.translateToLocal("gtnr.gui.large_ore_processor.passthrough_off")));
                }));
    }
}
