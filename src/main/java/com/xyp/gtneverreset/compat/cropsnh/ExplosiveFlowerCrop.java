package com.xyp.gtneverreset.compat.cropsnh;

import net.minecraft.item.ItemStack;
import net.minecraftforge.common.BiomeDictionary;

import com.xyp.gtneverreset.GTNeverReset;

import gregtech.api.enums.VoltageIndex;

public final class ExplosiveFlowerCrop extends ResourceFlowerCrop {

    public static final String ID = GTNeverReset.MODID + ":explosive_flower";

    public ExplosiveFlowerCrop(ItemStack industrialTnt) {
        super(
            "explosive_flower",
            0xA42E28,
            0xF3C977,
            // #tr cropsnh_growthReq.subSoil.gtneverreset.industrial_tnt
            // # Industrial TNT
            // # zh_CN 工业 TNT
            "gtneverreset.industrial_tnt",
            industrialTnt);
        addDrop(industrialTnt.copy(), 10_000);
        addLikedBiomes(BiomeDictionary.Type.HOT, BiomeDictionary.Type.DRY);
    }

    @Override
    public String getUnlocalizedName() {
        // #tr gtnr.crop.explosive_flower
        // # Explosive Flower
        // # zh_CN 炸药花
        return "gtnr.crop.explosive_flower";
    }

    @Override
    public int getTier() {
        return 8;
    }

    @Override
    public int getMachineBreedingRecipeTier() {
        return VoltageIndex.MV;
    }

    @Override
    public int getGrowthDuration() {
        return 4_800;
    }
}
