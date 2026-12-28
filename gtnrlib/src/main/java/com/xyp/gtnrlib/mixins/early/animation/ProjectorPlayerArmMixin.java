package com.xyp.gtnrlib.mixins.early.animation;

import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyp.gtnrlib.client.render.animation.ProjectorPlayerRenderer;

@Mixin(ModelBiped.class)
public abstract class ProjectorPlayerArmMixin {

    @Shadow
    public ModelRenderer bipedRightArm;

    @Inject(method = "setRotationAngles", at = @At("RETURN"))
    private void gtnrlib$raiseProjector(float walk, float stride, float age, float yaw, float pitch, float scale,
        Entity entity, CallbackInfo callback) {
        if (!(entity instanceof EntityPlayer player)) return;
        // RendererLivingEntity supplies ticksExisted + partial. The vanilla first-person hand passes zero.
        float partial = age - player.ticksExisted;
        if (partial >= 0 && partial <= 1) ProjectorPlayerRenderer.pose(player, bipedRightArm, partial, yaw, pitch);
    }
}
