package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;
import static gregtech.api.metatileentity.BaseTileEntity.TOOLTIP_DELAY;

import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.StatCollector;

import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Alignment;
import com.cleanroommc.modularui.utils.Color;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.InteractionSyncHandler;
import com.cleanroommc.modularui.value.sync.LongSyncValue;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.StringSyncValue;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.ListWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.cleanroommc.modularui.widgets.ToggleButton;
import com.cleanroommc.modularui.widgets.layout.Flow;
import com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorController;

import gregtech.api.enums.GTValues;
import gregtech.api.modularui2.GTGuiTextures;

public final class LifeGeneratorGui extends GTNRMultiBlockBaseGui<LifeGeneratorController> {

    private static final int TERMINAL_HEIGHT_REDUCTION = 24;
    private static final String SEED_COUNT = "lifeSeedCount";
    private static final String SEED_TIER = "lifeSeedTier";
    private static final String GENERATION = "lifeGeneration";
    private static final String PENDING_ENERGY = "lifePendingEnergy";
    private static final String RATED_POWER = "lifeRatedPower";
    private static final String PENDING_RETURN = "lifePendingReturn";
    private static final String STATUS = "lifeStatus";
    private static final String CAPTURE = "lifeCapture";
    private static final String ABORT = "lifeAbort";

    public LifeGeneratorGui(LifeGeneratorController machine) {
        super(machine);
    }

    @Override
    protected int getTerminalRowHeight() {
        return super.getTerminalRowHeight() - TERMINAL_HEIGHT_REDUCTION;
    }

    @Override
    protected int getBasePanelHeight() {
        return super.getBasePanelHeight() - TERMINAL_HEIGHT_REDUCTION;
    }

    @Override
    protected void registerSyncValues(PanelSyncManager sync) {
        super.registerSyncValues(sync);
        sync.syncValue(SEED_COUNT, new IntSyncValue(multiblock::getSeedCount));
        sync.syncValue(SEED_TIER, new IntSyncValue(multiblock::getSeedTier));
        sync.syncValue(GENERATION, new IntSyncValue(multiblock::getGeneration));
        sync.syncValue(PENDING_ENERGY, new LongSyncValue(multiblock::getPendingEnergy));
        sync.syncValue(RATED_POWER, new LongSyncValue(multiblock::getLastRatedPower));
        sync.syncValue(PENDING_RETURN, new IntSyncValue(multiblock::getPendingReturn));
        sync.syncValue(STATUS, new StringSyncValue(multiblock::getStatusKey));
        sync.syncValue(CAPTURE, serverButton(() -> multiblock.capturePattern(sync.getPlayer())));
        sync.syncValue(ABORT, serverButton(multiblock::abortRound));
        sync.syncValue(
            "powerSwitch",
            new BooleanSyncValue(
                () -> multiblock.isRunningEnabled() && multiblock.isAllowedToWork(),
                multiblock::setRunningEnabled).allowC2S());
    }

    @Override
    protected ListWidget<IWidget, ?> createTerminalTextWidget(PanelSyncManager sync, ModularPanel parent) {
        var count = sync.findSyncHandler(SEED_COUNT, IntSyncValue.class);
        var tier = sync.findSyncHandler(SEED_TIER, IntSyncValue.class);
        var generation = sync.findSyncHandler(GENERATION, IntSyncValue.class);
        var energy = sync.findSyncHandler(PENDING_ENERGY, LongSyncValue.class);
        var ratedPower = sync.findSyncHandler(RATED_POWER, LongSyncValue.class);
        var refund = sync.findSyncHandler(PENDING_RETURN, IntSyncValue.class);
        var status = sync.findSyncHandler(STATUS, StringSyncValue.class);

        // #tr gtnr.gui.life_generator.generation
        // # Generation %s
        // # zh_CN 第 %s 代
        var generationText = IKey.dynamic(
            () -> StatCollector.translateToLocalFormatted(
                "gtnr.gui.life_generator.generation",
                formatNumber(generation.getIntValue())));
        // #tr gtnr.gui.life_generator.rated_power
        // # Last round rated output
        // # zh_CN 上轮额定功率
        var ratedLabel = IKey.lang("gtnr.gui.life_generator.rated_power");
        // #tr gtnr.gui.life_generator.energy
        // # Pending wireless credit %s EU
        // # zh_CN 待入账 %s EU
        var pendingEnergy = IKey.dynamic(
            () -> StatCollector
                .translateToLocalFormatted("gtnr.gui.life_generator.energy", formatNumber(energy.getLongValue())));
        // #tr gtnr.gui.life_generator.pending_return
        // # Casings to return: %s
        // # zh_CN 待退外壳 %s
        var pendingReturn = IKey.dynamic(
            () -> StatCollector.translateToLocalFormatted(
                "gtnr.gui.life_generator.pending_return",
                formatNumber(refund.getIntValue())));

        return new ListWidget<>().fullWidth()
            .crossAxisAlignment(Alignment.CrossAxis.START)
            .child(line(IKey.dynamic(() -> StatCollector.translateToLocal(status.getStringValue()))))
            .child(createStructureErrorWidget(sync))
            .child(line(IKey.dynamic(() -> patternLabel(count.getIntValue(), tier.getIntValue()))))
            .child(line(generationText).setEnabledIf(widget -> count.getIntValue() > 0))
            .child(line(ratedLabel).marginTop(3))
            .child(
                line(IKey.dynamic(() -> EnumChatFormatting.AQUA + formatNumber(ratedPower.getLongValue()) + " EU/t")))
            .child(line(pendingEnergy).setEnabledIf(widget -> energy.getLongValue() > 0))
            .child(line(pendingReturn).setEnabledIf(widget -> refund.getIntValue() > 0));
    }

    @Override
    protected Flow createLeftPanelGapRow(ModularPanel parent, PanelSyncManager sync) {
        return Flow.row()
            .coverChildrenWidth()
            .fullHeight()
            .crossAxisAlignment(Alignment.CrossAxis.CENTER)
            // #tr gtnr.gui.life_generator.capture
            // # Capture Pattern
            // # zh_CN 记录图案
            .child(actionButton(CAPTURE, GTGuiTextures.OVERLAY_BUTTON_IMPORT, "gtnr.gui.life_generator.capture"))
            // #tr gtnr.gui.life_generator.abort
            // # Stop & Return
            // # zh_CN 中止并返还
            .child(actionButton(ABORT, GTGuiTextures.OVERLAY_BUTTON_EXPORT, "gtnr.gui.life_generator.abort"));
    }

    @Override
    protected ToggleButton createPowerSwitchButton() {
        return super.createPowerSwitchButton().name("lifeRun");
    }

    @Override
    protected IWidget createStructureUpdateButton(PanelSyncManager sync) {
        return ((ToggleButton) super.createStructureUpdateButton(sync)).name("lifeStructureCheck");
    }

    private static InteractionSyncHandler serverButton(Runnable action) {
        return new InteractionSyncHandler()
            .setOnMousePressed(mouse -> { if (!mouse.isClient() && mouse.mouseButton == 0) action.run(); });
    }

    private static ButtonWidget<?> actionButton(String id, IDrawable icon, String label) {
        return new ButtonWidget<>().name(id)
            .size(18)
            .overlay(icon)
            .tooltip(t -> t.addLine(IKey.lang(label)))
            .tooltipShowUpTimer(TOOLTIP_DELAY)
            .syncHandler(id);
    }

    private static TextWidget<?> line(IKey text) {
        return text.asWidget()
            .textAlign(Alignment.CenterLeft)
            .color(Color.WHITE.main)
            .fullWidth()
            .marginBottom(2);
    }

    private static String patternLabel(int count, int tier) {
        if (count <= 0 || tier < 0 || tier >= GTValues.VN.length) {
            // #tr gtnr.gui.life_generator.no_pattern
            // # Pattern empty
            // # zh_CN 尚未记录图案
            return StatCollector.translateToLocal("gtnr.gui.life_generator.no_pattern");
        }
        // #tr gtnr.gui.life_generator.pattern
        // # Pattern %s × %s
        // # zh_CN 图案 %s × %s
        return StatCollector.translateToLocalFormatted("gtnr.gui.life_generator.pattern", GTValues.VN[tier], count);
    }
}
