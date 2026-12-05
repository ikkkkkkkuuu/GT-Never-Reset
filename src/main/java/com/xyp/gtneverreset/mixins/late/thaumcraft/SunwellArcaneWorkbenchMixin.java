package com.xyp.gtneverreset.mixins.late.thaumcraft;

import net.minecraft.world.WorldServer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyp.gtneverreset.compat.thaumcraft.SunwellThaumcraft;

import thaumcraft.common.tiles.TileArcaneWorkbench;

@Mixin(value = TileArcaneWorkbench.class, remap = false)
public abstract class SunwellArcaneWorkbenchMixin {

    @Unique
    private boolean gtnr$trackedBySunwell;

    @Inject(method = "updateEntity", at = @At("TAIL"), remap = true)
    private void gtnr$trackForSunwell(CallbackInfo ci) {
        if (gtnr$trackedBySunwell) return;
        TileArcaneWorkbench workbench = (TileArcaneWorkbench) (Object) this;
        if (workbench.getWorldObj() instanceof WorldServer world) {
            SunwellThaumcraft.trackWorkbench(world, workbench);
            gtnr$trackedBySunwell = true;
        }
    }
}
