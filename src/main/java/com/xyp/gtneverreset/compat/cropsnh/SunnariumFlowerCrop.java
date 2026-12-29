package com.xyp.gtneverreset.compat.cropsnh;

import net.minecraftforge.common.BiomeDictionary;

import com.xyp.gtneverreset.GTNeverReset;

import gregtech.api.enums.Materials;
import gregtech.api.enums.VoltageIndex;

public final class SunnariumFlowerCrop extends ResourceFlowerCrop {

    public static final String ID = GTNeverReset.MODID + ":sunnarium_flower";

    public SunnariumFlowerCrop() {
        super(
            "sunnarium_flower",
            0xD99419,
            0xFFF273,
            // #tr cropsnh_growthReq.subSoil.gtneverreset.sunnarium
            // # Sunnarium Block
            // # zh_CN 阳光化合物块
            "gtneverreset.sunnarium",
            Materials.Sunnarium.getBlocks(1));
        addDrop(Materials.Sunnarium.getDust(1), 10_000);
        addDuplicationCatalyst(Materials.Sunnarium.getDust(1));
        addLikedBiomes(BiomeDictionary.Type.HOT, BiomeDictionary.Type.PLAINS);
    }

    @Override
    public String getUnlocalizedName() {
        // #tr gtnr.crop.sunnarium_flower
        // # Sunnarium Flower
        // # zh_CN 阳光花
        return "gtnr.crop.sunnarium_flower";
    }

    @Override
    public int getTier() {
        return 16;
    }

    @Override
    public int getMachineBreedingRecipeTier() {
        return VoltageIndex.IV;
    }

    @Override
    public int getGrowthDuration() {
        return 9_600;
    }
}
