package com.xyp.gtneverreset.common.machine.multiMachineBase;

import net.minecraft.nbt.NBTTagCompound;

import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;

public final class BTSVoidProtection {

    public static final String NBT_KEY = "btsVoidProtection";

    private BTSVoidProtection() {}

    /** Machines saved before void protection was available start on GT's default voiding mode. */
    public static void migrate(MTEMultiBlockBase machine, NBTTagCompound nbt) {
        if (!nbt.getBoolean(NBT_KEY)) machine.setVoidingMode(machine.getDefaultVoidingMode());
    }
}
