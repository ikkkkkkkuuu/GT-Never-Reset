package com.xyp.gtnrlib.mixins.late.ysmu;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.xyp.gtnrlib.compat.ysmu.YsmuArmRenderer;

@Pseudo
@Mixin(targets = "com.fox.ysmu.client.renderer.FirstPersonHandRenderer", remap = false)
public abstract class FirstPersonHandRendererMixin {

    @ModifyReturnValue(method = "shouldRenderCustomHand", at = @At("RETURN"), require = 0)
    private static boolean gtnrlib$useAnimatedHand(boolean eligible, Minecraft mc, EntityPlayer player,
        ItemRenderer renderer) {
        return eligible && (YsmuArmRenderer.requestingContext() || !YsmuArmRenderer.ownsEmptyHand(mc, renderer));
    }

    @ModifyExpressionValue(
        method = "shouldRenderCustomHand",
        at = @At(
            value = "FIELD",
            target = "Lnet/minecraft/client/renderer/ItemRenderer;itemToRender:Lnet/minecraft/item/ItemStack;",
            remap = true),
        require = 0)
    private static ItemStack gtnrlib$armGeometryForHeldItems(ItemStack equipped) {
        return YsmuArmRenderer.requestingContext() ? null : equipped;
    }

    @ModifyExpressionValue(
        method = "shouldRenderCustomHand",
        at = @At(
            value = "INVOKE",
            target = "Lcom/fox/ysmu/compat/BackhandCompat;isRenderingOffhand(Lnet/minecraft/entity/player/EntityPlayer;)Z"),
        require = 0)
    private static boolean gtnrlib$armGeometryForOffhand(boolean offhand) {
        return offhand && !YsmuArmRenderer.requestingContext();
    }
}
