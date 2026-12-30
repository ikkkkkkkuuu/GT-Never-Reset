package com.xyp.gtneverreset.mixins.late.appliedenergistics2.fluid;

import net.minecraft.nbt.NBTTagCompound;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyp.gtneverreset.api.mixinHelper.FluidSubstitutionToggle;
import com.xyp.gtneverreset.common.me.FluidSubstitution;

import appeng.parts.reporting.PartPatternTerminal;

@Mixin(value = PartPatternTerminal.class, remap = false)
public abstract class PartFluidSettingsMixin implements FluidSubstitutionToggle {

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

    @Inject(method = "readFromNBT", at = @At("RETURN"))
    private void gtnr$readFluidSetting(NBTTagCompound data, CallbackInfo ci) {
        gtnr$useFluids = FluidSubstitution.enabledByDefault(data);
    }

    @Inject(method = "writeToNBT", at = @At("RETURN"))
    private void gtnr$writeFluidSetting(NBTTagCompound data, CallbackInfo ci) {
        data.setBoolean(FluidSubstitution.KEY, gtnr$useFluids);
    }
}
