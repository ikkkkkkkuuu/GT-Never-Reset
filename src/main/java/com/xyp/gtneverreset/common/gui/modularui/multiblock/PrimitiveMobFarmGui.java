package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.sizer.Unit;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.cleanroommc.modularui.widgets.ToggleButton;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.cleanroommc.modularui.widgets.slot.ModularSlot;
import com.xyp.gtneverreset.common.machine.multiblock.PrimitiveMobFarmController;

import gregtech.api.modularui2.GTGuiTextures;
import gregtech.common.gui.modularui.multiblock.base.MTEMultiBlockBaseGui;

public final class PrimitiveMobFarmGui extends MTEMultiBlockBaseGui<PrimitiveMobFarmController> {

    private static final int TITLE_HEIGHT = 14;
    private static final int NEI_MARGIN = 22;

    public PrimitiveMobFarmGui(PrimitiveMobFarmController machine) {
        super(machine);
    }

    @Override
    protected ModularPanel getBasePanel(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        ModularPanel panel = super.getBasePanel(data, sync, settings);
        return panel.topRel(0.5f, TITLE_HEIGHT / 2, 0.5f)
            .height(() -> getBasePanelHeight() - heightReduction(panel), Unit.Measure.PIXEL);
    }

    private int heightReduction(ModularPanel panel) {
        return Math.max(0, getBasePanelHeight() + TITLE_HEIGHT + 2 * NEI_MARGIN - panel.getParentArea().height);
    }

    @Override
    protected Flow createTerminalRow(ModularPanel panel, PanelSyncManager sync) {
        return super.createTerminalRow(panel, sync)
            .height(() -> getTerminalRowHeight() - heightReduction(panel), Unit.Measure.PIXEL);
    }

    @Override
    protected ParentWidget<?> createTerminalParentWidget(ModularPanel panel, PanelSyncManager sync) {
        var terminal = super.createTerminalParentWidget(panel, sync);
        for (var child : terminal.getChildren()) {
            if (child instanceof ListWidget<?, ?>list) list.fullHeight();
        }
        return terminal.fullHeight();
    }

    @Override
    protected Flow createButtonColumn(ModularPanel panel, PanelSyncManager sync) {
        return Flow.column()
            .width(18)
            .leftRel(1, -2, 1)
            .mainAxisAlignment(Alignment.MainAxis.CENTER)
            .childPadding(6)
            .reverseLayout(true)
            .child(
                new ItemSlot()
                    .slot(
                        new ModularSlot(multiblock.inventoryHandler, multiblock.getControllerSlotIndex())
                            .singletonSlotGroup())
                    .background(GTGuiTextures.SLOT_ITEM_DARK, GTGuiTextures.OVERLAY_SLOT_BLOCK_STANDARD)
                    // #tr gtnr.gui.mob_farm.upgrade
                    // # Insert Cursed Earth to shorten cycles to %s s starting next cycle
                    // # zh_CN 放入诅咒之土，从下一轮起周期缩短至 %s 秒
                    .tooltipBuilder(
                        t -> t.addLine(
                            IKey.lang("gtnr.gui.mob_farm.upgrade", PrimitiveMobFarmController.CURSED_SECONDS))))
            .child(
                new ItemSlot()
                    .slot(
                        new ModularSlot(multiblock.inventoryHandler, PrimitiveMobFarmController.WEAPON_SLOT)
                            .singletonSlotGroup())
                    .background(GTGuiTextures.SLOT_ITEM_DARK, GTGuiTextures.SLOT_EEC_SWORD)
                    // #tr gtnr.gui.mob_farm.weapon
                    // # Looting weapon (no durability loss)
                    // # zh_CN 抢夺武器（不消耗耐久）
                    .tooltipBuilder(t -> t.addLine(IKey.lang("gtnr.gui.mob_farm.weapon"))));
    }

    @Override
    protected Flow createRightPanelGapRow(ModularPanel parent, PanelSyncManager sync) {
        return super.createRightPanelGapRow(parent, sync).childPadding(5)
            .child(createPowerSwitchButton())
            .child(createStructureUpdateButton(sync));
    }

    @Override
    protected Flow createLeftPanelGapRow(ModularPanel parent, PanelSyncManager sync) {
        BooleanSyncValue filter = new BooleanSyncValue(multiblock::discardsEquipment, multiblock::setDiscardEquipment)
            .allowC2S();
        sync.syncValue("discardEquipment", filter);
        return Flow.row()
            .coverChildrenWidth()
            .fullHeight()
            .crossAxisAlignment(Alignment.CrossAxis.CENTER)
            .child(
                new ToggleButton().value(filter)
                    .overlay(false, GTGuiTextures.OVERLAY_EEC_VOID_DAMAGED_OFF)
                    .overlay(true, GTGuiTextures.TT_OVERLAY_BUTTON_TRASH_CAN)
                    // #tr gtnr.gui.mob_farm.filter
                    // # Next cycle: discard gear, tools, armor, enchanted books & items (even full durability)
                    // # zh_CN 从下一轮起销毁武器、工具、护甲及附魔物品（含附魔书与满耐久）
                    .tooltipBuilder(t -> t.addLine(IKey.lang("gtnr.gui.mob_farm.filter"))))
            .child(
                IKey.dynamic(
                    () -> filter.getBoolValue()
                        // #tr gtnr.gui.mob_farm.discard
                        // # Discard gear & enchants
                        // # zh_CN 销毁装备和附魔物品
                        ? StatCollector.translateToLocal("gtnr.gui.mob_farm.discard")
                        // #tr gtnr.gui.mob_farm.keep
                        // # Keep gear & enchants
                        // # zh_CN 保留装备和附魔物品
                        : StatCollector.translateToLocal("gtnr.gui.mob_farm.keep"))
                    .asWidget()
                    .color(0xFF202020)
                    .marginLeft(4));
    }
}
