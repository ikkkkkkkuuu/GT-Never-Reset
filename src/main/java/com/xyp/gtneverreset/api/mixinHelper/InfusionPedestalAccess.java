package com.xyp.gtneverreset.api.mixinHelper;

/** Identifies the packaged infusion job that owns the pedestal's current input or remainder. */
public interface InfusionPedestalAccess {

    String gtnr$getInfusionJob();

    void gtnr$setInfusionJob(String job);
}
