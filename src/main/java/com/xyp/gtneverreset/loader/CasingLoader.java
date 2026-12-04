package com.xyp.gtneverreset.loader;

import net.minecraft.item.ItemStack;

import com.falsepattern.endlessids.config.GeneralConfig;
import com.xyp.gtneverreset.common.block.blocks.BlockEddingtonCasing;
import com.xyp.gtneverreset.common.block.blocks.BlockGroupedCasings;
import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing;
import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;
import com.xyp.gtneverreset.common.block.blocks.BlockMaterialCasings;
import com.xyp.gtneverreset.common.block.blocks.item.ItemBlockGroupedCasings;
import com.xyp.gtneverreset.common.block.blocks.item.ItemBlockMaterialCasings;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import cpw.mods.fml.common.registry.GameRegistry;

public final class CasingLoader {

    private CasingLoader() {}

    static void register() {
        if (!GeneralConfig.extendBlockItem) {
            throw new IllegalStateException("GTNR requires the EndlessIDs block/item extension for casing metadata");
        }

        for (Variant variant : Variant.values()) {
            BlockLightHunterCasing legacy = variant.createBlock();
            if (variant != Variant.FUSION_GLASS) legacy.setCreativeTab(null);
            GameRegistry.registerBlock(legacy, variant.registryName());
        }

        BlockEddingtonCasing legacyEddington = new BlockEddingtonCasing();
        legacyEddington.setCreativeTab(null);
        GameRegistry.registerBlock(legacyEddington, BlockEddingtonCasing.REGISTRY_NAME);

        BlockGroupedCasings casings = new BlockGroupedCasings();
        BlockLoader.eddingtonWallCasing = casings;
        GameRegistry.registerBlock(casings, ItemBlockGroupedCasings.class, BlockGroupedCasings.REGISTRY_NAME);
        GTNRItemList.EddingtonWallCasing.set(new ItemStack(casings, 1, BlockEddingtonCasing.EDDINGTON_META));

        BlockMaterialCasings legacyNitrobenzene = new BlockMaterialCasings(true);
        legacyNitrobenzene.setCreativeTab(null);
        GameRegistry.registerBlock(
            legacyNitrobenzene,
            ItemBlockMaterialCasings.class,
            BlockMaterialCasings.LEGACY_REGISTRY_NAME);

        BlockMaterialCasings materialCasings = new BlockMaterialCasings(false);
        GameRegistry.registerBlock(materialCasings, ItemBlockMaterialCasings.class, BlockMaterialCasings.REGISTRY_NAME);
        GTNRItemList.NitrobenzeneNitrogenCasing
            .set(new ItemStack(materialCasings, 1, BlockMaterialCasings.NITROBENZENE_NITROGEN_META));
        GTNRItemList.AlkylPalladiumNitrogenCasing
            .set(new ItemStack(materialCasings, 1, BlockMaterialCasings.ALKYL_PALLADIUM_NITROGEN_META));
    }
}
