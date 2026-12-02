package com.xyp.gtneverreset.common.machine.multiblock;

import static com.gtnewhorizon.structurelib.structure.StructureUtility.ofBlocksTiered;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;

import org.apache.commons.lang3.tuple.Pair;

import com.gtnewhorizon.structurelib.structure.IStructureElement;

import gregtech.api.casing.Casings;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.VoltageIndex;
import gregtech.common.misc.GTStructureChannels;

final class LifeGeneratorCasing {

    private static final Casings[] MACHINE_CASINGS = { Casings.ULVMachineCasing, Casings.LVMachineCasing,
        Casings.MVMachineCasing, Casings.HVMachineCasing, Casings.EVMachineCasing, Casings.IVMachineCasing,
        Casings.LuVMachineCasing, Casings.ZPMMachineCasing, Casings.UVMachineCasing, Casings.UHVMachineCasing,
        Casings.UEVMachineCasing, Casings.UIVMachineCasing, Casings.UMVMachineCasing, Casings.UXVMachineCasing,
        Casings.MAXMachineCasing };

    private LifeGeneratorCasing() {}

    static IStructureElement<LifeGeneratorController> element() {
        List<Pair<Block, Integer>> choices = new ArrayList<>();
        for (int tier = 0; tier < MACHINE_CASINGS.length; tier++) {
            if (!isRegistered(tier)) continue;
            Casings casing = MACHINE_CASINGS[tier];
            choices.add(Pair.of(casing.getBlock(), casing.getBlockMeta()));
        }
        return GTStructureChannels.TIER_MACHINE_CASING.use(
            ofBlocksTiered(
                LifeGeneratorCasing::tierOf,
                choices,
                -1,
                LifeGeneratorController::setPerimeterTier,
                LifeGeneratorController::getPerimeterTier));
    }

    static int textureId(int tier) {
        return MACHINE_CASINGS[isRegistered(tier) ? tier : VoltageIndex.LV].getTextureId();
    }

    private static Integer tierOf(Block block, int meta) {
        return isRegistered(meta) && block == MACHINE_CASINGS[meta].getBlock()
            && meta == MACHINE_CASINGS[meta].getBlockMeta() ? meta : null;
    }

    private static boolean isRegistered(int tier) {
        return tier >= 0 && tier < MACHINE_CASINGS.length
            && tier < ItemList.MACHINE_CASINGS.length
            && ItemList.MACHINE_CASINGS[tier].hasBeenSet();
    }
}
