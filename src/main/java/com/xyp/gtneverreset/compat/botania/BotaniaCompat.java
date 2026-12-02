package com.xyp.gtneverreset.compat.botania;

import net.minecraft.item.ItemStack;
import net.minecraftforge.client.MinecraftForgeClient;

import com.xyp.gtneverreset.api.packaged.PackagedCoreRegistry;
import com.xyp.gtneverreset.client.render.PackagedCoreRenderer;
import com.xyp.gtneverreset.common.item.items.ItemPackagedCore;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import vazkii.botania.common.block.ModBlocks;

public final class BotaniaCompat {

    public static final String PETAL_APOTHECARY_ADAPTER = "petal_apothecary";
    private static final String PETAL_APOTHECARY_CORE = "petal_apothecary_packaged_core";

    private BotaniaCompat() {}

    public static void registerPackagedCore() {
        // #tr item.petal_apothecary_packaged_core.name
        // # Petal Apothecary Packaged Core
        // # zh_CN 花药台封包核心
        ItemPackagedCore core = new ItemPackagedCore(PETAL_APOTHECARY_ADAPTER, PETAL_APOTHECARY_CORE);
        GameRegistry.registerItem(core, PETAL_APOTHECARY_CORE);
        GTNRItemList.PetalApothecaryCore.set(core);
        PackagedCoreRegistry.register(PETAL_APOTHECARY_ADAPTER, new PetalApothecaryAdapter());
    }

    @SideOnly(Side.CLIENT)
    public static void registerPackagedCoreRenderer() {
        MinecraftForgeClient.registerItemRenderer(
            GTNRItemList.PetalApothecaryCore.getItem(),
            new PackagedCoreRenderer(() -> new ItemStack(ModBlocks.altar)));
    }
}
