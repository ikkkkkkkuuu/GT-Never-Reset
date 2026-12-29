package com.xyp.gtneverreset.mixins.late.thaumcraft;

import java.util.List;

import net.minecraft.item.Item;
import net.minecraft.item.crafting.IRecipe;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.xyp.gtneverreset.compat.thaumicenergistics.VaultMicroscopeScan;

import thaumcraft.common.lib.crafting.ThaumcraftCraftingManager;

@Mixin(value = ThaumcraftCraftingManager.class, remap = false)
public abstract class VaultScanRecipesMixin {

    @ModifyExpressionValue(
        method = "generateTagsFromCraftingRecipes",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/item/crafting/CraftingManager;getRecipeList()Ljava/util/List;",
            remap = true),
        require = 0)
    private static List<IRecipe> gtnr$vaultScanRecipes(List<IRecipe> recipes, Item item) {
        return VaultMicroscopeScan.craftingRecipes(recipes, item);
    }
}
