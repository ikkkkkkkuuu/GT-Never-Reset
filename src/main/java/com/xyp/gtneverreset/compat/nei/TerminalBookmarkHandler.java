package com.xyp.gtneverreset.compat.nei;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.client.gui.QuickEncodingTerminalGui;
import com.xyp.gtneverreset.common.packet.TerminalBookmarkPacket;

import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.util.item.AEItemStack;
import codechicken.nei.api.IBookmarkContainerHandler;
import codechicken.nei.recipe.chain.RecipeChainMath;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public record TerminalBookmarkHandler(RecipeChainMath chain) implements IBookmarkContainerHandler {

    @Override
    public List<ItemStack> getStorageStacks(GuiContainer gui) {
        if (!(gui instanceof QuickEncodingTerminalGui terminal)) return List.of();
        var storage = TerminalNeiCrafting.networkStacks(terminal);
        if (storage == null) return List.of();
        var result = new ArrayList<ItemStack>();
        if (chain == null) {
            for (var stored : storage) addStored(result, stored);
        } else {
            // NEI recalculates the entire chain with the supplied stock. Restrict lookups to possible ingredients.
            Set<IAEItemStack> keys = new LinkedHashSet<>();
            for (var entries : List.of(chain.initialItems, chain.recipeIngredients, chain.recipeResults)) {
                for (var entry : entries) {
                    keys.add(AEItemStack.create(entry.itemStack));
                    for (var candidate : entry.permutations.values()) keys.add(AEItemStack.create(candidate));
                }
            }
            for (var item : chain.containerItemsCrafting) keys.add(AEItemStack.create(item));
            for (var item : chain.containerItemsInventory) keys.add(AEItemStack.create(item));
            for (var key : keys) if (key != null) addStored(result, storage.findPrecise(key));
        }
        return result;
    }

    private static void addStored(List<ItemStack> result, IAEStack<?> stored) {
        if (stored instanceof IAEItemStack item && item.getStackSize() > 0) result.add(item.getItemStack());
    }

    @Override
    public void pullBookmarkItemsFromContainer(GuiContainer gui, ArrayList<ItemStack> items) {
        var player = Minecraft.getMinecraft().thePlayer;
        if (!(gui instanceof QuickEncodingTerminalGui terminal) || player == null
            || player.openContainer != gui.inventorySlots) return;
        var storage = TerminalNeiCrafting.networkStacks(terminal);
        if (storage == null) return;
        var requests = new ArrayList<ItemStack>();
        for (var item : items) {
            if (item == null || item.stackSize <= 0) continue;
            var stored = storage.findPrecise(AEItemStack.create(item));
            if (stored == null || stored.getStackSize() <= 0) continue;
            requests.add(item);
        }
        TerminalBookmarkPacket.send(gui.inventorySlots.windowId, requests);
    }
}
