package com.xyp.gtneverreset.common.gui.modularui.singleblock;

import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.value.DoubleValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widgets.ProgressWidget;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.xyp.gtneverreset.common.machine.basicMachine.ResearchNoteSolver;

import gregtech.api.recipe.BasicUIProperties;
import gregtech.common.gui.modularui.singleblock.base.MTEBasicMachineBaseGui;
import gregtech.common.gui.modularui.util.MachineModularSlot;

public final class ResearchNoteSolverGui extends MTEBasicMachineBaseGui<ResearchNoteSolver> {

    private final IntSyncValue duration = new IntSyncValue(() -> machine.mMaxProgresstime);
    private final IntSyncValue progress = new IntSyncValue(() -> Math.max(0, machine.mProgresstime));

    public ResearchNoteSolverGui(ResearchNoteSolver machine, BasicUIProperties properties) {
        super(machine, properties);
        useGregTechLogo(true);
    }

    @Override
    protected void registerSyncValues(PanelSyncManager sync) {
        super.registerSyncValues(sync);
        sync.syncValue("duration", duration);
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
        int total = duration.getIntValue();
        if (total > 0) {
            int seconds = (Math.max(0, total - progress.getIntValue()) + 19) / 20;
            // #tr gui.gtnr.research_note_solver.progress
            // # Difficulty %s · %s s left
            // # zh_CN 难度 %s · 剩余 %s 秒
            return StatCollector.translateToLocalFormatted(
                "gui.gtnr.research_note_solver.progress",
                total / ResearchNoteSolver.TICKS_PER_LEVEL,
                seconds);
        }
        if (machine.getStackInSlot(machine.getOutputSlot()) != null) {
            // #tr gui.gtnr.research_note_solver.finished
            // # Right-click to learn
            // # zh_CN 取出成品后右键学习
            return StatCollector.translateToLocal("gui.gtnr.research_note_solver.finished");
        }
        if (machine.getStackInSlot(machine.getInputSlot()) != null) {
            // #tr gui.gtnr.research_note_solver.waiting
            // # Waiting to start
            // # zh_CN 等待启动
            return StatCollector.translateToLocal("gui.gtnr.research_note_solver.waiting");
        }
        // #tr gui.gtnr.research_note_solver.idle
        // # Insert research notes
        // # zh_CN 放入未完成的研究笔记
        return StatCollector.translateToLocal("gui.gtnr.research_note_solver.idle");
    }

    @Override
    protected ParentWidget<?> createItemInputSlots(ModularPanel panel, PanelSyncManager sync) {
        return new ParentWidget<>().size(3 * SLOT_SIZE)
            .child(
                new ItemSlot()
                    .slot(
                        new MachineModularSlot(machine.inventoryHandler, machine.getInputSlot(), baseMetaTileEntity)
                            .slotGroup("item_inv")
                            .filter(ResearchNoteSolver::acceptsNote))
                    .verticalCenter()
                    .rightRel(0));
    }

    @Override
    protected ProgressWidget createProgressBar(ModularPanel panel, PanelSyncManager sync) {
        return new ProgressWidget()
            .value(
                new DoubleValue.Dynamic(
                    () -> duration.getIntValue() > 0 ? (double) progress.getIntValue() / duration.getIntValue() : 0,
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
