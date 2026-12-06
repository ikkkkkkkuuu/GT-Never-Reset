package com.xyp.gtneverreset.mixins.late.bloodmagic;

import java.util.List;

import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyp.gtneverreset.compat.bloodmagic.BloodMeteorAdapter;

import WayofTime.alchemicalWizardry.api.alchemy.energy.Reagent;
import WayofTime.alchemicalWizardry.common.summoning.meteor.Meteor;
import WayofTime.alchemicalWizardry.common.summoning.meteor.MeteorComponent;
import WayofTime.alchemicalWizardry.common.summoning.meteor.MeteorReagentRegistry;

@Mixin(value = Meteor.class, remap = false)
public abstract class BloodMeteorPlacementMixin {

    @Inject(method = "setMeteorBlock", at = @At("HEAD"), cancellable = true, require = 1)
    private void gtnr$limitMachinePlacement(int x, int y, int z, World world, List<MeteorComponent> components,
        int totalWeight, CallbackInfo callback) {
        if (!BloodMeteorAdapter.mayPlace((Meteor) (Object) this, world, x, y, z)) callback.cancel();
    }

    @Redirect(
        method = "createMeteorImpact",
        at = @At(
            value = "INVOKE",
            target = "LWayofTime/alchemicalWizardry/common/summoning/meteor/MeteorReagentRegistry;doExplosions(Ljava/util/List;)Z"),
        require = 1)
    private boolean gtnr$disableMachineExplosion(List<Reagent> reagents, World world) {
        return !BloodMeteorAdapter.isControlledImpact((Meteor) (Object) this, world)
            && MeteorReagentRegistry.doExplosions(reagents);
    }
}
