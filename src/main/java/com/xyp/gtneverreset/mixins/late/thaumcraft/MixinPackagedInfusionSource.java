package com.xyp.gtneverreset.mixins.late.thaumcraft;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.xyp.gtneverreset.api.mixinHelper.InfusionSourceAccess;
import com.xyp.gtneverreset.compat.thaumcraft.DirectEssentiaSupply;
import com.xyp.gtneverreset.compat.thaumcraft.InfusionPedestalReturns;

import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.common.tiles.TileInfusionMatrix;
import thaumcraft.common.tiles.TilePedestal;

/** Connects native infusion consumption and completion to a packaged job. */
@Mixin(value = TileInfusionMatrix.class, remap = false)
public abstract class MixinPackagedInfusionSource implements InfusionSourceAccess {

    @Unique
    private NBTTagCompound gtnr$essentiaSource;
    @Unique
    private NBTTagCompound gtnr$pedestalReturns;

    @Redirect(
        method = "craftCycle",
        at = @At(
            value = "INVOKE",
            target = "Lthaumcraft/api/aspects/AspectList;reduce(Lthaumcraft/api/aspects/Aspect;I)Z"),
        require = 1)
    private boolean gtnr$batchSource(AspectList remaining, Aspect aspect, int amount) {
        return DirectEssentiaSupply.reduceBatch((TileInfusionMatrix) (Object) this, remaining, aspect, amount);
    }

    @Redirect(
        method = "craftCycle",
        at = @At(
            value = "INVOKE",
            target = "Lthaumcraft/common/tiles/TilePedestal;setInventorySlotContents(ILnet/minecraft/item/ItemStack;)V",
            remap = true),
        require = 1)
    private void gtnr$replaceIngredient(TilePedestal pedestal, int slot, ItemStack remainder) {
        InfusionPedestalReturns.replaceIngredient(gtnr$pedestalReturns, pedestal, slot, remainder);
    }

    @Inject(
        method = "craftingFinish",
        at = @At(
            value = "INVOKE",
            target = "Lthaumcraft/common/tiles/TilePedestal;setInventorySlotContentsFromInfusion(ILnet/minecraft/item/ItemStack;)V",
            shift = At.Shift.AFTER),
        require = 1)
    private void gtnr$finishReturns(Object output, String label, CallbackInfo callback) {
        if (gtnr$pedestalReturns != null) gtnr$pedestalReturns.setBoolean("Finished", true);
    }

    @Override
    public NBTTagCompound gtnr$getEssentiaSource() {
        return gtnr$essentiaSource;
    }

    @Override
    public void gtnr$setEssentiaSource(NBTTagCompound source) {
        gtnr$essentiaSource = source;
    }

    @Override
    public NBTTagCompound gtnr$getPedestalReturns() {
        return gtnr$pedestalReturns;
    }

    @Override
    public void gtnr$setPedestalReturns(NBTTagCompound returns) {
        gtnr$pedestalReturns = returns;
    }

    @Inject(method = "readFromNBT", at = @At("TAIL"), require = 1, remap = true)
    private void gtnr$readSource(NBTTagCompound tag, CallbackInfo callback) {
        gtnr$essentiaSource = tag.hasKey(DirectEssentiaSupply.TAG) ? tag.getCompoundTag(DirectEssentiaSupply.TAG)
            : null;
        gtnr$pedestalReturns = tag.hasKey(InfusionPedestalReturns.TAG) ? tag.getCompoundTag(InfusionPedestalReturns.TAG)
            : null;
    }

    @Inject(method = "writeToNBT", at = @At("TAIL"), require = 1, remap = true)
    private void gtnr$writeSource(NBTTagCompound tag, CallbackInfo callback) {
        if (gtnr$essentiaSource != null) tag.setTag(DirectEssentiaSupply.TAG, gtnr$essentiaSource);
        else tag.removeTag(DirectEssentiaSupply.TAG);
        if (gtnr$pedestalReturns != null) tag.setTag(InfusionPedestalReturns.TAG, gtnr$pedestalReturns);
        else tag.removeTag(InfusionPedestalReturns.TAG);
    }

    @Inject(method = "craftingStart", at = @At("HEAD"), require = 1)
    private void gtnr$resetSource(EntityPlayer player, CallbackInfo callback) {
        TileInfusionMatrix matrix = (TileInfusionMatrix) (Object) this;
        gtnr$essentiaSource = null;
        gtnr$pedestalReturns = null;
        matrix.markDirty();
    }
}
