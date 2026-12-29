package com.xyp.gtneverreset.mixins.late.appliedenergistics2;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.RandomAccess;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.world.World;
import net.minecraftforge.oredict.ShapedOreRecipe;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.common.item.items.ItemWirelessDualInterfaceTerminal;

import appeng.container.implementations.ContainerCraftingTerm;
import appeng.items.contents.WirelessCraftingTerminalGuiObject;
import gregtech.api.util.GTShapedRecipe;

/** Avoid testing every translation and reflection of impossible shapes on the wireless crafting preview. */
@Mixin(ContainerCraftingTerm.class)
public abstract class WirelessCraftingPreviewMixin {

    // ArchaicFix adds this interface only when its optional recipe cache owns the lookup.
    @Unique
    private static final boolean gtnr$cachedRecipeLookup = Arrays.stream(CraftingManager.class.getInterfaces())
        .anyMatch(
            extension -> extension.getName()
                .equals("org.embeddedt.archaicfix.recipe.IFasterCraftingManager"));

    @WrapOperation(
        method = "onCraftMatrixChanged",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/item/crafting/CraftingManager;findMatchingRecipe(Lnet/minecraft/inventory/InventoryCrafting;Lnet/minecraft/world/World;)Lnet/minecraft/item/ItemStack;"),
        require = 0)
    private ItemStack gtnr$preview(CraftingManager manager, InventoryCrafting matrix, World world,
        Operation<ItemStack> original) {
        if (gtnr$cachedRecipeLookup || world == null
            || world.isRemote
            || matrix.getSizeInventory() != 9
            || manager.getClass() != CraftingManager.class
            || !(((ContainerCraftingTerm) (Object) this).getTarget() instanceof WirelessCraftingTerminalGuiObject host)
            || !(host.getItemStack()
                .getItem() instanceof ItemWirelessDualInterfaceTerminal))
            return original.call(manager, matrix, world);

        // Keep the native matcher, including repair and other mods' hooks, for every populated grid.
        for (int i = 0; i < 9; i++) {
            if (matrix.getStackInSlot(i) != null) return original.call(manager, matrix, world);
        }
        List<IRecipe> recipes = manager.getRecipeList();
        if (!(recipes instanceof RandomAccess)) return original.call(manager, matrix, world);
        for (int i = 0; i < recipes.size(); i++) {
            IRecipe recipe = recipes.get(i);
            Class<?> type = recipe.getClass();
            if ((type == GTShapedRecipe.class || type == ShapedOreRecipe.class)
                && gtnr$requiresInput((ShapedOreRecipe) recipe)) continue;
            if (recipe.matches(matrix, world)) return recipe.getCraftingResult(matrix);
        }
        return null;
    }

    @Unique
    private static boolean gtnr$requiresInput(ShapedOreRecipe recipe) {
        // Use the live input array. Subclasses and unfamiliar ingredient representations keep their own matcher.
        for (Object ingredient : recipe.getInput()) {
            if (ingredient instanceof ItemStack || ingredient instanceof ArrayList<?>) return true;
        }
        return false;
    }
}
