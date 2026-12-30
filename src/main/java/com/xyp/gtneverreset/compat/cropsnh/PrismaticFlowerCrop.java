package com.xyp.gtneverreset.compat.cropsnh;

import net.minecraftforge.common.BiomeDictionary;

import com.gtnewhorizon.cropsnh.api.CropsNHSubSoilTypes;
import com.gtnewhorizon.cropsnh.api.ISeedShape;
import com.gtnewhorizon.cropsnh.api.SeedShape;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import gregtech.api.enums.VoltageIndex;

public final class PrismaticFlowerCrop extends ResourceFlowerCrop {

    private static final String NAME = "prismatic_flower";
    public static final String ID = GTNeverReset.MODID + ":" + NAME;

    public PrismaticFlowerCrop() {
        super(NAME, 0x8144CA, 0x64F1E2, CropsNHSubSoilTypes.thaumium);
        addDrop(GTNRItemList.PrismaticFruit.get(1), 10_000);
        addLikedBiomes(BiomeDictionary.Type.MAGICAL, BiomeDictionary.Type.FOREST);
    }

    @Override
    public String getUnlocalizedName() {
        // #tr gtnr.crop.prismatic_flower
        // # Prismatic Flower
        // # zh_CN 万象花
        return "gtnr.crop.prismatic_flower";
    }

    @Override
    public ISeedShape getSeedShape() {
        return SeedShape.magic;
    }

    @Override
    public int getTier() {
        return 10;
    }

    @Override
    public int getMachineBreedingRecipeTier() {
        return VoltageIndex.HV;
    }

    @Override
    public int getGrowthDuration() {
        return 6_000;
    }
}
