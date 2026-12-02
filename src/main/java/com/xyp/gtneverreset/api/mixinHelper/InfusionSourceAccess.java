package com.xyp.gtneverreset.api.mixinHelper;

import net.minecraft.nbt.NBTTagCompound;

/** Persistent server-side state for a packaged job on the TC4 matrix. */
public interface InfusionSourceAccess {

    NBTTagCompound gtnr$getEssentiaSource();

    void gtnr$setEssentiaSource(NBTTagCompound source);

    NBTTagCompound gtnr$getPedestalReturns();

    void gtnr$setPedestalReturns(NBTTagCompound returns);
}
