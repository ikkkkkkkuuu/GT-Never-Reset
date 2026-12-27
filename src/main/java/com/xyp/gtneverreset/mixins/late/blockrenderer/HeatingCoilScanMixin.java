package com.xyp.gtneverreset.mixins.late.blockrenderer;

import java.util.Collection;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase;

import blockrenderer6343.client.utils.ConstructableData;
import blockrenderer6343.integration.nei.StructureHacks;
import gregtech.common.misc.GTStructureChannels;

@Mixin(value = StructureHacks.class, remap = false)
public abstract class HeatingCoilScanMixin {

    // The ingredient index stops at the first repeated stack. The scanner increments tier before the first lookup.
    @ModifyVariable(method = "extractTieredBlocks", at = @At(value = "STORE", ordinal = 0), ordinal = 0, require = 0)
    private static int gtneverreset$startAtMinimumCoil(int tier, Object machine, IStructureElement<?> element,
        ConstructableData data, Collection<String> channels) {
        if (!(machine instanceof GTNRMultiBlockBase<?>) || channels.size() != 1
            || !channels.contains(GTStructureChannels.HEATING_COIL.get())) return tier;
        var definition = data.getChannelDefinitions()
            .get(GTStructureChannels.HEATING_COIL.get());
        return definition == null ? tier : Math.max(tier, definition.getMinimumValue() - 1);
    }
}
