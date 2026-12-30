package com.xyp.gtneverreset.compat.nei;

import net.minecraft.block.Block;
import net.minecraft.item.ItemStack;
import net.minecraftforge.oredict.OreDictionary;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.block.blocks.BlockEddingtonCasing;
import com.xyp.gtneverreset.common.block.blocks.BlockLightHunterCasing.Variant;
import com.xyp.gtneverreset.common.block.blocks.BlockMaterialCasings;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import codechicken.nei.api.API;
import codechicken.nei.api.IConfigureNEI;
import codechicken.nei.recipe.FurnaceRecipeHandler;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.recipe.RecipeMaps;

public final class NEIMachineConfig implements IConfigureNEI {

    @Override
    public void loadConfig() {
        API.addRecipeCatalyst(GTNRItemList.LargeFurnace.get(1), new FurnaceRecipeHandler());
        API.addRecipeCatalyst(GTNRItemList.UniversalSteamMachine.get(1), new FurnaceRecipeHandler());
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
