package com.xyp.gtneverreset.compat.cropsnh;

import net.minecraftforge.common.BiomeDictionary;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import gregtech.api.enums.Materials;
import gregtech.api.enums.VoltageIndex;

public final class RocketFuelFlowerCrop extends ResourceFlowerCrop {

    public static final String ID = GTNeverReset.MODID + ":rocket_fuel_flower";

    public RocketFuelFlowerCrop() {
        super(
            "rocket_fuel_flower",
            0x166A64,
            0xFA493A,
            // #tr cropsnh_growthReq.subSoil.gtneverreset.stainless_steel
            // # Stainless Steel Block
            // # zh_CN 不锈钢块
            "gtneverreset.stainless_steel",
            Materials.StainlessSteel.getBlocks(1));
        addDrop(GTNRItemList.RocketFuelLeaf.get(1), 10_000);
        addDuplicationCatalyst(GTNRItemList.RocketFuelLeaf.get(1));
        addLikedBiomes(BiomeDictionary.Type.HOT, BiomeDictionary.Type.DRY);
    }

    @Override
    public String getUnlocalizedName() {
        // #tr gtnr.crop.rocket_fuel_flower
        // # Rocket Fuel Flower
        // # zh_CN 火箭燃料花
        return "gtnr.crop.rocket_fuel_flower";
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
