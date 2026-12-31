package com.xyp.gtneverreset.api.mixinHelper;

import net.minecraft.nbt.NBTTagCompound;

/** Identifies the provider and the actual container returns of a single chemistry set craft. */
public interface BloodAlchemyAccess {

    NBTTagCompound gtnr$getAlchemyJob();

    void gtnr$setAlchemyJob(NBTTagCompound job);
}
