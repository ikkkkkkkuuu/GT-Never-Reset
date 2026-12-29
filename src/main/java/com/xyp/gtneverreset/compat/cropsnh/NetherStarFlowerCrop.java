package com.xyp.gtneverreset.compat.cropsnh;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.BiomeDictionary;

import com.gtnewhorizon.cropsnh.api.BlockWithMeta;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.enums.VoltageIndex;

public final class NetherStarFlowerCrop extends ResourceFlowerCrop {

    public static final String ID = GTNeverReset.MODID + ":nether_star_flower";

    public NetherStarFlowerCrop() {
        super(
            "nether_star_flower",
            0x75618C,
            0xFFF5CA,
            // #tr cropsnh_growthReq.subSoil.gtneverreset.beacon
            // # Beacon
            // # zh_CN 信标
            "gtneverreset.beacon",
            new ItemStack(Blocks.beacon));
        addDrop(new ItemStack(Items.nether_star), 10_000);
        addDuplicationCatalyst(new ItemStack(Items.nether_star));
        addLikedBiomes(BiomeDictionary.Type.NETHER, BiomeDictionary.Type.DEAD);
        if (ModList.EtFuturumRequiem.isModLoaded()) {
            Block beacon = GameRegistry.findBlock(ModList.EtFuturumRequiem.ID, "beacon");
            if (beacon != null) subSoil.addBlock(new BlockWithMeta(beacon, 0));
        }
    }

    @Override
    public String getUnlocalizedName() {
        // #tr gtnr.crop.nether_star_flower
        // # Nether Star Flower
        // # zh_CN 下界星花
        return "gtnr.crop.nether_star_flower";
    }

    @Override
    public int getTier() {
        return 12;
    }

    @Override
    public int getMachineBreedingRecipeTier() {
        return VoltageIndex.EV;
    }

    @Override
    public int getGrowthDuration() {
        return 7_200;
    }
}
