package com.xyp.gtneverreset.common.me.routing.machine;

import net.minecraft.util.ChatComponentTranslation;
import net.minecraftforge.common.util.ForgeDirection;

import gregtech.GTMod;
import gregtech.api.interfaces.ICleanroom;
import gregtech.api.interfaces.ICleanroomReceiver;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeConstants;

final class SingleBlockConditions {

    private static final int LOW_GRAVITY = -100, CLEANROOM = -200, BOTH = -300;

    private SingleBlockConditions() {}

    static MachineLimits.Reason check(MTEBasicMachine machine, GTRecipe recipe) {
        if (recipe.getMetadataOrDefault(GTRecipeConstants.COMPRESSION_TIER, 0) > 0) {
            // #tr gtnr.terminal.routing.compression
            // # This recipe requires a multiblock compressor.
            // # zh_CN 此配方需要多方块压缩机。
            return why("gtnr.terminal.routing.compression");
        }
        int special = recipe.mSpecialValue;
        if ((special == LOW_GRAVITY || special == BOTH) && GTMod.proxy.mLowGravProcessing
            && !MTEBasicMachine.isValidForLowGravity(
                recipe,
                machine.getBaseMetaTileEntity()
                    .getWorld().provider.dimensionId)) {
            // #tr gtnr.terminal.routing.lowgravity
            // # This recipe requires a low-gravity dimension.
            // # zh_CN 此配方只能在低重力维度加工。
            return why("gtnr.terminal.routing.lowgravity");
        }
        if (special == CLEANROOM || special == BOTH) {
            ICleanroomReceiver receiver = machine.getCapability(ICleanroomReceiver.class, ForgeDirection.UNKNOWN);
            ICleanroom cleanroom = receiver == null ? null : receiver.getCleanroom();
            if (cleanroom == null) {
                // #tr gtnr.terminal.routing.cleanroom
                // # This recipe requires a cleanroom.
                // # zh_CN 此配方需要洁净室。
                return why("gtnr.terminal.routing.cleanroom");
            }
            if (!cleanroom.isValidCleanroom()) {
                // #tr gtnr.terminal.routing.cleanroom.broken
                // # The machine's cleanroom is unformed.
                // # zh_CN 机器所在的洁净室未成型。
                return why("gtnr.terminal.routing.cleanroom.broken");
            }
            if (cleanroom.getCleanness() == 0) {
                // #tr gtnr.terminal.routing.cleanroom.dirty
                // # The machine's cleanroom has yet to reach operating cleanliness.
                // # zh_CN 机器所在的洁净室尚未净化。
                return why("gtnr.terminal.routing.cleanroom.dirty");
            }
        }
        return null;
    }

    private static MachineLimits.Reason why(String key) {
        return MachineLimits.Reason.ours(new ChatComponentTranslation(key));
    }
}
