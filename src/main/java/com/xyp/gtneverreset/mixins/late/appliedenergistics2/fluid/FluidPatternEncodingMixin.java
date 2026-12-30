package com.xyp.gtneverreset.mixins.late.appliedenergistics2.fluid;

import net.minecraft.nbt.NBTTagCompound;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

import com.llamalad7.mixinextras.sugar.Local;
import com.xyp.gtneverreset.api.mixinHelper.FluidSubstitutionToggle;
import com.xyp.gtneverreset.common.me.FluidSubstitution;

import appeng.api.parts.IPatternTerminal;
import appeng.helpers.PatternEncodingHelper;

@Mixin(value = PatternEncodingHelper.class, remap = false)
public abstract class FluidPatternEncodingMixin {

    @ModifyArg(
        method = "encode",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/item/ItemStack;setTagCompound(Lnet/minecraft/nbt/NBTTagCompound;)V",
            remap = true))
    private static NBTTagCompound gtnr$writeFluidSetting(NBTTagCompound data,
        @Local(argsOnly = true) IPatternTerminal terminal) {
        if (terminal.isCraftingRecipe() && terminal instanceof FluidSubstitutionToggle toggle) {
            data.setBoolean(FluidSubstitution.KEY, toggle.gtnr$substitutesFluids());
        }
        return data;
    }
}
