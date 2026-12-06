package com.xyp.gtneverreset.mixins.late.bloodmagic;

import net.minecraft.entity.Entity;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyp.gtneverreset.compat.bloodmagic.BloodMeteorAdapter;

import WayofTime.alchemicalWizardry.common.entity.projectile.EntityMeteor;

@Mixin(value = EntityMeteor.class, remap = false)
public abstract class BloodMeteorImpactMixin {

    @Inject(
        method = "onImpact(Lnet/minecraft/util/MovingObjectPosition;)V",
        at = @At("HEAD"),
        cancellable = true,
        require = 1)
    private void gtnr$routeMachineMeteor(MovingObjectPosition hit, CallbackInfo callback) {
        EntityMeteor meteor = (EntityMeteor) (Object) this;
        if (!BloodMeteorAdapter.isMachineMeteor(meteor)) return;
        callback.cancel();
        if (meteor.worldObj.isRemote) return;
        if (hit.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY) {
            // The projectile's entity intersection can hide a block hit in this same tick.
            hit = meteor.worldObj.func_147447_a(
                Vec3.createVectorHelper(meteor.posX, meteor.posY, meteor.posZ),
                Vec3.createVectorHelper(
                    meteor.posX + meteor.motionX,
                    meteor.posY + meteor.motionY,
                    meteor.posZ + meteor.motionZ),
                true,
                false,
                false);
        }
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) return;
        meteor.setDead();
        BloodMeteorAdapter.notifyMachineImpact(meteor, hit.blockX, hit.blockY, hit.blockZ);
    }

    @Inject(method = "onImpact(Lnet/minecraft/entity/Entity;)V", at = @At("HEAD"), cancellable = true, require = 1)
    private void gtnr$ignoreEntityImpact(Entity hit, CallbackInfo callback) {
        if (BloodMeteorAdapter.isMachineMeteor((EntityMeteor) (Object) this)) callback.cancel();
    }
}
