package com.xyp.gtneverreset.mixins.late.blockrenderer;

import net.minecraft.client.resources.I18n;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MovingObjectPosition;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.gtnewhorizon.structurelib.alignment.constructable.ChannelDataAccessor;
import com.gtnewhorizon.structurelib.alignment.constructable.IConstructable;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.common.machine.multiblock.StarCoreStripper;

import blockrenderer6343.client.renderer.ImmediateWorldSceneRenderer;
import blockrenderer6343.integration.nei.GuiMultiblockHandler;

@Mixin(value = GuiMultiblockHandler.class, remap = false)
public abstract class StarCorePreviewSceneMixin {

    @Shadow
    protected IConstructable renderingController;
    @Shadow
    protected ImmediateWorldSceneRenderer renderer;
    @Shadow
    protected float zoom;
    @Shadow
    protected ItemStack trigger;

    @WrapOperation(
        method = "loadChannels",
        at = @At(
            value = "INVOKE",
            target = "Lorg/apache/commons/lang3/StringUtils;capitalize(Ljava/lang/String;)Ljava/lang/String;"),
        require = 1)
    private String gtneverreset$localizeHidePreviewChannel(String channel, Operation<String> original) {
        if (renderingController instanceof StarCoreStripper && StarCoreStripper.PREVIEW_HIDE_CHANNEL.equals(channel)) {
            // #tr gtnr.nei.star_core_stripper.hide_preview
            // # Hide 3D Preview
            // # zh_CN 隐藏 3D 预览
            return I18n.format("gtnr.nei.star_core_stripper.hide_preview");
        }
        return original.call(channel);
    }

    @WrapWithCondition(
        method = "drawMultiblock",
        at = @At(
            value = "INVOKE",
            target = "Lblockrenderer6343/client/renderer/ImmediateWorldSceneRenderer;render(IIIIII)V"),
        require = 1)
    private boolean gtneverreset$shouldRenderPreview(ImmediateWorldSceneRenderer scene, int x, int y, int width,
        int height, int mouseX, int mouseY) {
        return !gtneverreset$isPreviewHidden();
    }

    @ModifyExpressionValue(
        method = { "drawMultiblock", "mouseClicked" },
        at = @At(
            value = "INVOKE",
            target = "Lblockrenderer6343/client/renderer/ImmediateWorldSceneRenderer;getLastTraceResult()Lnet/minecraft/util/MovingObjectPosition;"),
        require = 2)
    private MovingObjectPosition gtneverreset$ignoreHiddenPreviewHit(MovingObjectPosition hit) {
        return gtneverreset$isPreviewHidden() ? null : hit;
    }

    @Inject(
        method = "initializeSceneRenderer",
        at = @At(value = "INVOKE", target = "Lblockrenderer6343/integration/nei/GuiMultiblockHandler;updateCamera()V"),
        require = 1)
    private void gtneverreset$fitStarCorePreview(boolean resetCamera, CallbackInfo ci) {
        // At the renderer's 60 degree field of view the box diagonal fits its bounding sphere on screen.
        if (resetCamera && renderingController instanceof StarCoreStripper) zoom = renderer.world.getSize()
            .length();
    }

    @ModifyArg(
        method = "*",
        at = @At(
            value = "INVOKE",
            target = "Lblockrenderer6343/client/utils/BRUtil;projectMultiblock(Lnet/minecraft/item/ItemStack;Lnet/minecraft/item/ItemStack;I)V"),
        index = 2,
        require = 1)
    private int gtneverreset$blocksBelowPreviewController(int blocksBelow) {
        return renderingController instanceof StarCoreStripper
            ? blocksBelow + StarCoreStripper.PREVIEW_CONTROLLER_Y - GuiMultiblockHandler.MB_PLACE_POS.y
            : blocksBelow;
    }

    @Unique
    private boolean gtneverreset$isPreviewHidden() {
        return renderingController instanceof StarCoreStripper && trigger != null
            && ChannelDataAccessor.hasSubChannel(trigger, StarCoreStripper.PREVIEW_HIDE_CHANNEL);
    }
}
