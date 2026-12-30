package com.xyp.gtneverreset.mixins.late.appliedenergistics2.fluid;

import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.xyp.gtneverreset.common.me.FluidSubstitution;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.helpers.PatternHelper;
import appeng.util.Platform;

@Mixin(value = PatternHelper.class, remap = false)
public abstract class FluidPatternMixin implements ICraftingPatternDetails {

    @Unique
    private IAEStack<?>[] gtnr$payment;
    @Unique
    private IAEStack<?>[] gtnr$condensed;

    @Inject(method = "<init>", at = @At("RETURN"))
    private void gtnr$preparePayment(ItemStack pattern, World world, CallbackInfo ci) {
        if (!isCraftable() || !pattern.getTagCompound()
            .getBoolean(FluidSubstitution.KEY)) return;
        IAEItemStack[] ingredients = getInputs();
        for (int slot = 0; slot < ingredients.length; slot++) {
            IAEFluidStack fluid = FluidSubstitution.consumedFluid(ingredients[slot]);
            if (fluid == null) continue;
            if (gtnr$payment == null) {
                gtnr$payment = new IAEStack<?>[ingredients.length];
                System.arraycopy(ingredients, 0, gtnr$payment, 0, ingredients.length);
            }
            gtnr$payment[slot] = fluid;
        }
        if (gtnr$payment != null) gtnr$condensed = PatternHelper.convertToCondensedAEList(gtnr$payment);
    }

    @Override
    public IAEStack<?>[] getAEInputs() {
        return gtnr$payment == null ? getInputs() : gtnr$payment;
    }

    @Override
    public IAEStack<?>[] getCondensedAEInputs() {
        return gtnr$condensed == null ? getCondensedInputs() : gtnr$condensed;
    }

    @Inject(
        method = "isValidItemForSlot(ILappeng/api/storage/data/IAEStack;Lnet/minecraft/world/World;)Z",
        at = @At("HEAD"),
        cancellable = true)
    private void gtnr$checkPayment(int slot, IAEStack<?> candidate, World world, CallbackInfoReturnable<Boolean> cir) {
        if (gtnr$payment == null) return;
        if (slot >= 0 && slot < gtnr$payment.length && gtnr$payment[slot] instanceof IAEFluidStack expected) {
            cir.setReturnValue(FluidSubstitution.matches(expected, candidate));
        } else if (candidate instanceof IAEFluidStack) {
            cir.setReturnValue(false);
        }
    }

    @Inject(
        method = "isValidItemForSlot(ILnet/minecraft/item/ItemStack;Lnet/minecraft/world/World;)Z",
        at = @At("HEAD"),
        cancellable = true)
    private void gtnr$checkFluidPacket(int slot, ItemStack stack, World world, CallbackInfoReturnable<Boolean> cir) {
        if (gtnr$payment == null || slot < 0
            || slot >= gtnr$payment.length
            || stack == null
            || !(gtnr$payment[slot] instanceof IAEFluidStack expected)) return;
        if (Platform.convertStackPacket(stack) instanceof IAEFluidStack packet) {
            cir.setReturnValue(FluidSubstitution.matches(expected, packet));
        }
    }
}
