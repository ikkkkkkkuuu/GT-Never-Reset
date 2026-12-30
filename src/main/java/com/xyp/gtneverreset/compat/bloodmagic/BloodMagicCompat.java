package com.xyp.gtneverreset.compat.bloodmagic;

import net.minecraft.item.ItemStack;
import net.minecraftforge.client.MinecraftForgeClient;

import com.xyp.gtneverreset.api.packaged.PackagedCoreRegistry;
import com.xyp.gtneverreset.client.render.PackagedCoreRenderer;
import com.xyp.gtneverreset.common.item.items.ItemPackagedCore;
import com.xyp.gtneverreset.loader.ItemLoader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import WayofTime.alchemicalWizardry.ModBlocks;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public final class BloodMagicCompat {

    public static final String BLOOD_ALCHEMY = "blood_alchemy";
    private static final String ALCHEMY_CORE = "blood_alchemy_packaged_core";

    public static void registerPackagedCores() {

        // #tr item.blood_altar_packaged_core.name
        // # Blood Altar Packaged Core
        // # zh_CN 血魔法祭坛封包核心
        ItemLoader.bloodAltarCore = new ItemPackagedCore("blood_altar", "blood_altar_packaged_core");
        GameRegistry.registerItem(ItemLoader.bloodAltarCore, "blood_altar_packaged_core");
        GTNRItemList.BloodAltarCore.set(ItemLoader.bloodAltarCore);
        PackagedCoreRegistry.register("blood_altar", new BloodAltarAdapter());

        // #tr item.blood_alchemy_packaged_core.name
        // # Alchemic Chemistry Set Packaged Core
        // # zh_CN 血魔法炼金术台封包核心
        var alchemyCore = new ItemPackagedCore(BLOOD_ALCHEMY, ALCHEMY_CORE);
        GameRegistry.registerItem(alchemyCore, ALCHEMY_CORE);
        GTNRItemList.BloodAlchemyCore.set(alchemyCore);
        PackagedCoreRegistry.register(BLOOD_ALCHEMY, new BloodAlchemyAdapter());
    }

    public static ItemStack altarStack() {
        return new ItemStack(ModBlocks.blockAltar);
    }

    public static ItemStack alchemyStack() {
        return new ItemStack(ModBlocks.blockWritingTable);
    }

    @SideOnly(Side.CLIENT)
    public static void registerRenderers() {

        MinecraftForgeClient.registerItemRenderer(
            GTNRItemList.BloodAltarCore.getItem(),
            new PackagedCoreRenderer(BloodMagicCompat::altarStack));
        MinecraftForgeClient.registerItemRenderer(
            GTNRItemList.BloodAlchemyCore.getItem(),
            new PackagedCoreRenderer(BloodMagicCompat::alchemyStack));
    }
}
