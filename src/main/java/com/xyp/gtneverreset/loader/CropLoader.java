package com.xyp.gtneverreset.loader;

import net.minecraft.item.ItemStack;

import com.gtnewhorizon.cropsnh.api.CropsNHCrops;
import com.gtnewhorizon.cropsnh.api.ICropCard;
import com.gtnewhorizon.cropsnh.farming.mutation.CropMutation;
import com.gtnewhorizon.cropsnh.farming.registries.CropRegistry;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.compat.cropsnh.ExplosiveFlowerCrop;
import com.xyp.gtneverreset.compat.cropsnh.NetherStarFlowerCrop;
import com.xyp.gtneverreset.compat.cropsnh.PrismaticFlowerCrop;
import com.xyp.gtneverreset.compat.cropsnh.RocketFuelFlowerCrop;
import com.xyp.gtneverreset.compat.cropsnh.SunnariumFlowerCrop;
import com.xyp.gtneverreset.compat.thaumcraft.ThaumcraftCompat;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.ModsItemlist;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.common.Optional;
import gregtech.api.enums.Mods;

public final class CropLoader implements IContentLoader {

    @Override
    public void init() {
        if (ModList.CropsNH.isModLoaded()) registerCrops();
    }

    @Override
    public void loadComplete() {
        // Include aspects registered by Thaumcraft addons during post-init.
        if (GTNRItemList.PrismaticFruit.hasBeenSet()) ThaumcraftCompat.registerPrismaticFruitAspects();
    }

    @Optional.Method(modid = ModList.ModIds.CROPSNH)
    private static void registerCrops() {
        CropRegistry.instance.register(new NetherStarFlowerCrop());
        CropRegistry.instance.register(new SunnariumFlowerCrop());
        if (Mods.IndustrialCraft2.isModLoaded()) {
            ItemStack industrialTnt = ModsItemlist.IndustrialTnt.get(1);
            if (industrialTnt == null) {
                GTNeverReset.LOG.warn("skipping explosive flower because industrial TNT is unavailable");
            } else {
                CropRegistry.instance.register(new ExplosiveFlowerCrop(industrialTnt));
            }
        }
        CropRegistry.instance.register(new RocketFuelFlowerCrop());
        if (GTNRItemList.PrismaticFruit.hasBeenSet()) CropRegistry.instance.register(new PrismaticFlowerCrop());
    }

    @Optional.Method(modid = ModList.ModIds.CROPSNH)
    public static void registerMutations() {
        ICropCard crop = CropRegistry.instance.get(ExplosiveFlowerCrop.ID);
        if (crop != null) new CropMutation(crop, CropsNHCrops.Creeperweed, CropsNHCrops.Blazereed).register();
        ICropCard netherStarFlower = CropRegistry.instance.get(NetherStarFlowerCrop.ID);
        if (netherStarFlower != null) {
            new CropMutation(netherStarFlower, CropsNHCrops.Withereed, CropsNHCrops.Blazereed).register();
        }
        ICropCard sunnariumFlower = CropRegistry.instance.get(SunnariumFlowerCrop.ID);
        if (sunnariumFlower != null && netherStarFlower != null) {
            new CropMutation(sunnariumFlower, netherStarFlower, CropsNHCrops.Glowheat).register();
        }
        ICropCard rocketFuelFlower = CropRegistry.instance.get(RocketFuelFlowerCrop.ID);
        if (rocketFuelFlower != null) {
            new CropMutation(rocketFuelFlower, CropsNHCrops.OilBerry, CropsNHCrops.Blazereed).register();
        }
        ICropCard prismaticFlower = CropRegistry.instance.get(PrismaticFlowerCrop.ID);
        if (prismaticFlower != null && CropsNHCrops.ManaBean != null && CropsNHCrops.Shimmerleaf != null) {
            new CropMutation(prismaticFlower, CropsNHCrops.ManaBean, CropsNHCrops.Shimmerleaf).register();
        }
    }
}
