package com.xyp.gtneverreset.mixins.late.bloodmagic;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.xyp.gtneverreset.api.mixinHelper.BloodAlchemyAccess;
import com.xyp.gtneverreset.compat.bloodmagic.BloodAlchemyAdapter;

import WayofTime.alchemicalWizardry.common.tileEntity.TEWritingTable;

@Mixin(value = TEWritingTable.class, remap = false)
public abstract class MixinPackagedBloodAlchemy implements BloodAlchemyAccess {

    @Unique
    private NBTTagCompound gtnr$alchemyJob;

    @Override
    public NBTTagCompound gtnr$getAlchemyJob() {
        return gtnr$alchemyJob;
    }

    @Override
    public void gtnr$setAlchemyJob(NBTTagCompound job) {
        gtnr$alchemyJob = job;
        ((TEWritingTable) (Object) this).markDirty();
    }

    @WrapMethod(method = "decrementSlots")
    private void gtnr$recordReturns(ItemStack[] recipe, Operation<Void> original) {
        if (gtnr$alchemyJob == null || gtnr$alchemyJob.getBoolean("Finished")) {
            original.call((Object) recipe);
            return;
        }
        BloodAlchemyAdapter
            .recordReturns((TEWritingTable) (Object) this, gtnr$alchemyJob, () -> original.call((Object) recipe));
    }

    @Inject(method = "readFromNBT", at = @At("TAIL"), remap = true, require = 1)
    private void gtnr$read(NBTTagCompound tag, CallbackInfo callback) {
        gtnr$alchemyJob = tag.hasKey("GTNRAlchemyJob", 10) ? tag.getCompoundTag("GTNRAlchemyJob") : null;
    }

    @Inject(method = "writeToNBT", at = @At("TAIL"), remap = true, require = 1)
    private void gtnr$write(NBTTagCompound tag, CallbackInfo callback) {
        if (gtnr$alchemyJob == null) tag.removeTag("GTNRAlchemyJob");
        else tag.setTag("GTNRAlchemyJob", gtnr$alchemyJob.copy());
    }
}
