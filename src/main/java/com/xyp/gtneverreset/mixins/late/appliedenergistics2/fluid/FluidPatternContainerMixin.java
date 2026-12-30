package com.xyp.gtneverreset.mixins.late.appliedenergistics2.fluid;

import net.minecraft.entity.player.InventoryPlayer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyp.gtneverreset.api.mixinHelper.FluidSubstitutionToggle;
import com.xyp.gtneverreset.common.me.FluidSubstitution;

import appeng.api.storage.ITerminalHost;
import appeng.container.AEBaseContainer;
import appeng.container.implementations.ContainerPatternTerm;
import appeng.container.sync.handlers.BooleanSyncHandler;
import appeng.util.Platform;

@Mixin(ContainerPatternTerm.class)
public abstract class FluidPatternContainerMixin extends AEBaseContainer implements FluidSubstitutionToggle {

    @Unique
    private BooleanSyncHandler gtnr$useFluids;

    protected FluidPatternContainerMixin(InventoryPlayer inventory, Object anchor) {
        super(inventory, anchor);
    }

    @Inject(
        method = "<init>(Lnet/minecraft/entity/player/InventoryPlayer;Lappeng/api/storage/ITerminalHost;Z)V",
        at = @At("RETURN"),
        remap = false)
    private void gtnr$initFluidSetting(InventoryPlayer player, ITerminalHost host, boolean supportsCrafting,
        CallbackInfo ci) {
        if (!supportsCrafting || !(host instanceof FluidSubstitutionToggle settings)) return;
        ContainerPatternTerm container = (ContainerPatternTerm) (Object) this;
        gtnr$useFluids = syncRegistrar().booleanSync(FluidSubstitution.KEY)
            .onServerChange((oldValue, enabled) -> {
                if (!container.isCraftingMode()) return;
                settings.gtnr$setSubstituteFluids(enabled);
                container.getPatternTerminal()
                    .saveAEStackInv();
            });
        gtnr$useFluids.setLocalValue(settings.gtnr$substitutesFluids());
    }

    @Inject(method = "detectAndSendChanges", at = @At("HEAD"))
    private void gtnr$syncFluidSetting(CallbackInfo ci) {
        if (gtnr$useFluids != null && Platform.isServer()) {
            var host = ((ContainerPatternTerm) (Object) this).getPatternTerminal();
            gtnr$useFluids.set(((FluidSubstitutionToggle) host).gtnr$substitutesFluids());
        }
    }

    @Override
    public boolean gtnr$substitutesFluids() {
        return gtnr$useFluids != null && gtnr$useFluids.get();
    }

    @Override
    public void gtnr$setSubstituteFluids(boolean enabled) {
        if (gtnr$useFluids != null && ((ContainerPatternTerm) (Object) this).isCraftingMode()) {
            gtnr$useFluids.set(enabled);
        }
    }
}
