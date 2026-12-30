package com.xyp.gtneverreset.mixins.late.appliedenergistics2.fluid;

import net.minecraft.nbt.NBTTagCompound;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyp.gtneverreset.api.mixinHelper.FluidSubstitutionToggle;
import com.xyp.gtneverreset.common.me.FluidSubstitution;

import appeng.items.contents.WirelessPatternTerminalGuiObject;
import appeng.util.Platform;

@Mixin(value = WirelessPatternTerminalGuiObject.class, remap = false)
public abstract class WirelessFluidSettingsMixin implements FluidSubstitutionToggle {

    @Shadow
    @Final
    private String nbtPrefix;
    @Unique
    private boolean gtnr$useFluids = true;

    @Override
    public boolean gtnr$substitutesFluids() {
        return gtnr$useFluids;
    }

    @Override
    public void gtnr$setSubstituteFluids(boolean enabled) {
        gtnr$useFluids = enabled;
    }

    @Inject(method = "readInventory", at = @At("RETURN"))
    private void gtnr$readFluidSetting(CallbackInfo ci) {
        var terminal = (WirelessPatternTerminalGuiObject) (Object) this;
        NBTTagCompound data = Platform.openNbtData(terminal.getItemStack())
            .getCompoundTag(nbtPrefix);
        gtnr$useFluids = FluidSubstitution.enabledByDefault(data);
    }

    @Inject(method = "writeInventory", at = @At("RETURN"))
    private void gtnr$writeFluidSetting(CallbackInfo ci) {
        var terminal = (WirelessPatternTerminalGuiObject) (Object) this;
        Platform.openNbtData(terminal.getItemStack())
            .getCompoundTag(nbtPrefix)
            .setBoolean(FluidSubstitution.KEY, gtnr$useFluids);
    }
}
