package com.xyp.gtnrlib.mixins.early.animation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Slice;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtnrlib.client.animation.FirstPersonAnimations;
import com.xyp.gtnrlib.client.render.animation.FirstPersonArmRenderer;
import com.xyp.gtnrlib.client.render.animation.FirstPersonPoseRenderer;
import com.xyp.gtnrlib.client.render.animation.HmiPoseRenderer;
import com.xyp.gtnrlib.compat.backhand.BackhandAnimationCompat;

import cpw.mods.fml.common.Loader;

// Apply after Backhand's RETURN hook so our cancellation always bypasses it; call it explicitly below.
@Mixin(value = ItemRenderer.class, priority = 900)
public abstract class ItemRendererMixin implements FirstPersonAnimations.EquippedStack {

    @ModifyExpressionValue(
        method = "renderItem(Lnet/minecraft/entity/EntityLivingBase;Lnet/minecraft/item/ItemStack;ILnet/minecraftforge/client/IItemRenderer$ItemRenderType;)V",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/entity/EntityLivingBase;getItemIcon(Lnet/minecraft/item/ItemStack;I)Lnet/minecraft/util/IIcon;",
            remap = true),
        remap = false,
        require = 0)
    private IIcon gtnrlib$bowStage(IIcon icon) {
        return HmiPoseRenderer.bowIcon(icon);
    }

    @Shadow
    private ItemStack itemToRender;

    @Shadow
    private float prevEquippedProgress;
    @Shadow
    private float equippedProgress;

    @Override
    public float gtnrlib$equipDip(float partial) {
        if (FirstPersonAnimations.INSTANCE.replacesPlacementDip(itemToRender)) return 0;
        return 1 - (prevEquippedProgress + (equippedProgress - prevEquippedProgress) * partial);
    }

    @Override
    public ItemStack gtnrlib$equippedStack() {
        return itemToRender;
    }

    @ModifyExpressionValue(
        method = "renderItemInFirstPerson",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/client/entity/EntityClientPlayerMP;getSwingProgress(F)F"),
        require = 0)
    private float gtnrlib$visualSwing(float vanilla) {
        if (!gtnrlib$mainHand()) return vanilla;
        return FirstPersonAnimations.INSTANCE.replacesSwing(itemToRender) ? 0 : vanilla;
    }

    @Inject(
        method = "renderItemInFirstPerson",
        at = @At(
            value = "INVOKE",
            target = "Lorg/lwjgl/opengl/GL11;glColor4f(FFFF)V",
            ordinal = 0,
            shift = At.Shift.AFTER,
            remap = false),
        cancellable = true,
        require = 0)
    private void gtnrlib$hmi(float partial, CallbackInfo ci) {
        float dip = 1 - (prevEquippedProgress + (equippedProgress - prevEquippedProgress) * partial);
        var renderer = (ItemRenderer) (Object) this;
        if (!gtnrlib$mainHand()) {
            if (Loader.isModLoaded("backhand") && BackhandAnimationCompat.canAnimate(renderer, itemToRender)
                && HmiPoseRenderer.renderOffhand(renderer, itemToRender, partial, dip)) ci.cancel();
            return;
        }
        if (HmiPoseRenderer.render(renderer, itemToRender, partial, dip)) {
            if (Loader.isModLoaded("backhand")) BackhandAnimationCompat.render(partial);
            ci.cancel();
        }
    }

    // Successful block placement resets the equipped height. Sample both interpolation endpoints at rest for that clip.
    @ModifyExpressionValue(
        method = "renderItemInFirstPerson",
        at = { @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/ItemRenderer;prevEquippedProgress:F"),
            @At(value = "FIELD", target = "Lnet/minecraft/client/renderer/ItemRenderer;equippedProgress:F") },
        require = 0)
    private float gtnrlib$placementHeight(float vanilla) {
        if (!gtnrlib$mainHand()) return vanilla;
        return FirstPersonAnimations.INSTANCE.replacesPlacementDip(itemToRender) ? 1 : vanilla;
    }

    @Inject(
        method = "renderItemInFirstPerson",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/item/Item;shouldRotateAroundWhenRendering()Z"),
        require = 0)
    private void gtnrlib$held(float partial, CallbackInfo ci) {
        if (!gtnrlib$mainHand()) return;
        FirstPersonPoseRenderer.held(itemToRender, partial);
    }

    @Inject(
        method = "renderItemInFirstPerson",
        slice = @Slice(
            from = @At(value = "INVOKE", target = "Lnet/minecraft/item/Item;shouldRotateAroundWhenRendering()Z")),
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/texture/TextureManager;bindTexture(Lnet/minecraft/util/ResourceLocation;)V",
            ordinal = 0,
            shift = At.Shift.AFTER),
        require = 0)
    private void gtnrlib$empty(float partial, CallbackInfo ci) {
        if (!gtnrlib$mainHand()) return;
        FirstPersonPoseRenderer.empty(partial);
    }

    @WrapOperation(
        method = "renderItemInFirstPerson",
        slice = @Slice(
            from = @At(value = "INVOKE", target = "Lnet/minecraft/item/Item;shouldRotateAroundWhenRendering()Z")),
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/entity/RenderPlayer;renderFirstPersonArm(Lnet/minecraft/entity/player/EntityPlayer;)V"),
        require = 0)
    private void gtnrlib$emptyArmArmor(RenderPlayer renderer, EntityPlayer player, Operation<Void> original) {
        boolean main = gtnrlib$mainHand();
        boolean posed = main && FirstPersonAnimations.INSTANCE.applies(null);
        if (posed && FirstPersonArmRenderer.renderCustomArm(player, false, 0, 0)) return;
        original.call(renderer, player);
        if (main) FirstPersonArmRenderer.renderOverVanillaArm(player, renderer, posed);
    }

    @Unique
    private boolean gtnrlib$mainHand() {
        return (Object) this == Minecraft.getMinecraft().entityRenderer.itemRenderer;
    }
}
