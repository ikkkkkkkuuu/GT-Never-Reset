package com.xyp.gtneverreset.compat.postea;

import net.minecraft.block.Block;

import com.gtnewhorizons.postea.api.BlockReplacementManager;
import com.xyp.gtneverreset.common.block.blocks.BlockEddingtonCasing;
import com.xyp.gtneverreset.common.block.blocks.BlockGroupedCasings;
import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;
import com.xyp.gtneverreset.common.block.blocks.BlockNitrobenzeneNitrogenCasing;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtnrlib.mod.ModList;

public final class CasingMigration {

    private static final int LEGACY_LIGHT_HUNTER_ACTIVE_META = 8;

    private CasingMigration() {}

    public static void register() {
        Block casings = GTNRItemList.EddingtonWallCasing.getBlock();
        registerReplacement(BlockEddingtonCasing.REGISTRY_NAME, 0, casings, BlockEddingtonCasing.EDDINGTON_META);
        for (Variant variant : Variant.values()) {
            if (variant == Variant.FUSION_GLASS) continue;
            int metadata = variant.baseMetadata();
            registerReplacement(variant.registryName(), 0, casings, metadata);
            registerReplacement(
                variant.registryName(),
                LEGACY_LIGHT_HUNTER_ACTIVE_META,
                casings,
                metadata + BlockGroupedCasings.ACTIVE_OFFSET);
        }

        registerReplacement(
            BlockNitrobenzeneNitrogenCasing.LEGACY_REGISTRY_NAME,
            0,
            GTNRItemList.NitrobenzeneNitrogenCasing.getBlock(),
            0);
    }

    private static void registerReplacement(String oldName, int oldMeta, Block block, int newMeta) {
        BlockReplacementManager
            .addSimpleReplacement(ModList.GTNeverReset.getResourcePath(oldName), oldMeta, block, newMeta);
    }
}
