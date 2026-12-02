package com.xyp.gtneverreset.mixins.late.thaumcraft;

import java.util.Objects;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.xyp.gtneverreset.api.mixinHelper.InfusionPedestalAccess;

import thaumcraft.common.tiles.TilePedestal;

@Mixin(value = TilePedestal.class, remap = false)
public abstract class MixinPackagedInfusionPedestal implements InfusionPedestalAccess {

    @Unique
    private static final String GTNR_INFUSION_JOB_TAG = "GTNRInfusionJob";

    @Unique
    private String gtnr$infusionJob;

    @Override
    public String gtnr$getInfusionJob() {
        ItemStack stack = ((TilePedestal) (Object) this).getStackInSlot(0);
        return stack == null || stack.stackSize <= 0 ? null : gtnr$infusionJob;
    }

    @Override
    public void gtnr$setInfusionJob(String job) {
        if (Objects.equals(gtnr$infusionJob, job)) return;
        gtnr$infusionJob = job;
        ((TilePedestal) (Object) this).markDirty();
    }

    @Inject(method = "readFromNBT", at = @At("TAIL"), remap = true, require = 1)
    private void gtnr$readInfusionJob(NBTTagCompound tag, CallbackInfo callback) {
        String job = tag.getString(GTNR_INFUSION_JOB_TAG);
        gtnr$infusionJob = job.isEmpty() ? null : job;
    }

    @Inject(method = "writeToNBT", at = @At("TAIL"), remap = true, require = 1)
    private void gtnr$writeInfusionJob(NBTTagCompound tag, CallbackInfo callback) {
        String job = gtnr$getInfusionJob();
        if (job != null) tag.setString(GTNR_INFUSION_JOB_TAG, job);
        else tag.removeTag(GTNR_INFUSION_JOB_TAG);
    }

    @Inject(method = { "setInventorySlotContents", "func_70299_a" }, at = @At("HEAD"), require = 1)
    private void gtnr$onSetStack(int slot, ItemStack stack, CallbackInfo callback) {
        if (slot == 0) gtnr$setInfusionJob(null);
    }

    @Inject(method = "setInventorySlotContentsFromInfusion", at = @At("HEAD"), require = 1)
    private void gtnr$onSetResult(int slot, ItemStack stack, CallbackInfo callback) {
        if (slot == 0) gtnr$setInfusionJob(null);
    }

    @Inject(method = { "getStackInSlotOnClosing", "func_70304_b" }, at = @At("HEAD"), require = 1)
    private void gtnr$onCloseSlot(int slot, CallbackInfoReturnable<ItemStack> callback) {
        if (slot == 0) gtnr$setInfusionJob(null);
    }

    @Inject(method = { "decrStackSize", "func_70298_a" }, at = @At("HEAD"), require = 1)
    private void gtnr$onExtractStack(int slot, int count, CallbackInfoReturnable<ItemStack> callback) {
        if (slot == 0) gtnr$setInfusionJob(null);
    }
}
