package com.xyp.gtneverreset.compat.nei;

import java.util.Comparator;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.block.blocks.BlockEddingtonCasing;
import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;
import com.xyp.gtneverreset.common.block.blocks.BlockMaterialCasings;
import com.xyp.gtneverreset.common.gui.recipe.OrbitalPackingFrontend;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.loader.ItemLoader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import codechicken.nei.NEIClientConfig;
import codechicken.nei.api.API;
import codechicken.nei.api.IConfigureNEI;
import codechicken.nei.event.NEIConfigsLoadedEvent;
import codechicken.nei.event.NEIRegisterHandlerInfosEvent;
import codechicken.nei.recipe.FurnaceRecipeHandler;
import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.GuiUsageRecipe;
import codechicken.nei.recipe.IRecipeHandler;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.recipe.RecipeMaps;
import gregtech.nei.GTNEIDefaultHandler;

public final class NEIMachineConfig implements IConfigureNEI {

    @SubscribeEvent
    public void orderProductionLines(NEIConfigsLoadedEvent event) {
        orderLineTabs(GuiCraftingRecipe.craftinghandlers);
        orderLineTabs(GuiUsageRecipe.usagehandlers);
    }

    // GT registers from a hash map. Reorder only our own slots before NEI applies the player's priorities.
    private static <T extends IRecipeHandler> void orderLineTabs(List<T> handlers) {
        var ordered = handlers.stream()
            .filter(NEIMachineConfig::isLineTab)
            .sorted(
                Comparator.comparingInt(
                    handler -> GTNRRecipeMaps.ORBITAL_LINE_CATEGORIES.orderOf(handler.getOverlayIdentifier())))
            .toList()
            .iterator();
        var slots = handlers.listIterator();
        while (slots.hasNext()) if (isLineTab(slots.next())) slots.set(ordered.next());
    }

    private static boolean isLineTab(IRecipeHandler handler) {
        return handler instanceof GTNEIDefaultHandler gt && gt.getRecipeMap() == GTNRRecipeMaps.ORBITAL_LINES;
    }

    @SubscribeEvent
    public void registerHandlerInfo(NEIRegisterHandlerInfosEvent event) {
        // Third-party construction hints may not be safe on NEI's parallel recipe lookup workers.
        NEIClientConfig.serialHandlers.add(OrbitalPackingHandler.ID);
        OrbitalPackingHandler.invalidateCatalogue();
        event.registerHandlerInfo(
            OrbitalPackingHandler.ID,
            GTNeverReset.NAME,
            GTNeverReset.MODID,
            builder -> builder.setDisplayStack(new ItemStack(ItemLoader.sealedMachine))
                .setWidth(OrbitalPackingFrontend.WIDTH)
                .setHeight(OrbitalPackingFrontend.MIN_HEIGHT)
                .setMultipleWidgetsAllowed(false)
                .setShowOverlayButton(false)
                .setShowFavoritesButton(false));
    }

    @Override
    public void loadConfig() {
        var packing = new OrbitalPackingHandler();
        API.registerRecipeHandler(packing);
        API.registerUsageHandler(packing);
        API.addRecipeCatalyst(GTNRItemList.OrbitalRing.get(1), packing);
        API.addRecipeCatalyst(GTNRItemList.LargeFurnace.get(1), new FurnaceRecipeHandler());
        API.addRecipeCatalyst(GTNRItemList.UniversalJointFactory.get(1), RecipeMaps.cutterFakeRecipes.unlocalizedName);
        if (GTNRItemList.BloodMeteorHarvester.hasBeenSet()) {
            API.addRecipeCatalyst(GTNRItemList.BloodMeteorHarvester.get(1), "alchemicalwizardry.meteor");
        }
        hideLegacyCasing(BlockEddingtonCasing.REGISTRY_NAME);
        hideLegacyCasing(BlockMaterialCasings.LEGACY_REGISTRY_NAME);
        for (Variant variant : Variant.values()) {
            if (variant != Variant.FUSION_GLASS) hideLegacyCasing(variant.registryName());
        }
    }

    private static void hideLegacyCasing(String registryName) {
        Block block = GameRegistry.findBlock(GTNeverReset.MODID, registryName);
        API.hideItem(new ItemStack(block, 1, OreDictionary.WILDCARD_VALUE));
    }

    @Override
    public String getName() {
        return GTNeverReset.NAME;
    }

    @Override
    public String getVersion() {
        return "1";
    }
}
