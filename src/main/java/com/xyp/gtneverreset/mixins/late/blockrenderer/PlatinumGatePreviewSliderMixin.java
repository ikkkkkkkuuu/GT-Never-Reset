package com.xyp.gtneverreset.mixins.late.blockrenderer;

import net.minecraft.client.resources.I18n;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.xyp.gtneverreset.common.machine.multiblock.PlatinumProcessingPlantController;

import blockrenderer6343.integration.nei.GuiMultiblockHandler;

@Mixin(value = GuiMultiblockHandler.class, remap = false)
public abstract class PlatinumGatePreviewSliderMixin {

    @ModifyArg(
        method = "loadChannels",
        at = @At(
            value = "INVOKE",
            target = "Lorg/apache/commons/lang3/StringUtils;capitalize(Ljava/lang/String;)Ljava/lang/String;"),
        index = 0,
        require = 1)
    private String gtneverreset$localizeRingSlider(String channel) {
        if (PlatinumProcessingPlantController.RING_COUNT_CHANNEL.equals(channel)) {
            // #tr gtnr.nei.platinum_gate.ring_count
            // # Rings
            // # zh_CN 圈数
            return I18n.format("gtnr.nei.platinum_gate.ring_count");
        }
        return channel;
    }
}
