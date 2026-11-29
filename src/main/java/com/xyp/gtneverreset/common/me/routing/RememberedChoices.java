package com.xyp.gtneverreset.common.me.routing;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants;
import net.minecraftforge.common.util.ForgeDirection;

import appeng.api.util.IInterfaceViewable;
import appeng.parts.AEBasePart;

/** Stores the most recent destinations for each recipe setup in the player's persisted data. */
public final class RememberedChoices {

    private static final String TAG = "gtneverresetPatternDestinations";
    private static final int PROVIDERS_PER_KEY = 3;
    private static final int MAX_KEYS = 1000;
    private static final int MAX_KEY_LENGTH = 4096;
    private static final int POSITION_SIZE = 5;

    private RememberedChoices() {}

    public static String key(String recipePool, List<ItemStack> nonConsumables, ItemStack primaryOutput) {
        String key;
        if (recipePool != null && !recipePool.isEmpty()) {
            List<String> setup = new ArrayList<>();
            for (ItemStack stack : nonConsumables) {
                String item = itemKey(stack);
                if (!item.isEmpty()) setup.add(item);
            }
            setup.sort(String::compareTo);
            key = "pool:" + recipePool + "|" + String.join(",", setup);
        } else {
            String output = itemKey(primaryOutput);
            key = output.isEmpty() ? "" : "output:" + output;
        }
        return key.length() <= MAX_KEY_LENGTH ? key : "";
    }

    public static ProviderKey providerKey(IInterfaceViewable provider) {
        var location = provider.getLocation();
        if (location == null) return null;
        ForgeDirection side = provider instanceof AEBasePart part ? part.getSide() : ForgeDirection.UNKNOWN;
        return new ProviderKey(
            location.getDimension(),
            location.x,
            location.y,
            location.z,
            (side == null ? ForgeDirection.UNKNOWN : side).ordinal());
    }

    /** Returns saved positions in priority order, starting with the most recently used. */
    public static List<ProviderKey> lookup(EntityPlayerMP player, String key) {
        if (key == null || key.isEmpty()) return List.of();
        NBTTagList entries = entries(
            player.getEntityData()
                .getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG));
        int entry = findEntry(entries, key);
        return entry == -1 ? List.of() : List.copyOf(readProviders(entries.getCompoundTagAt(entry)));
    }

    public static void remember(EntityPlayerMP player, String key, IInterfaceViewable provider) {
        if (key == null || key.isEmpty() || key.length() > MAX_KEY_LENGTH) return;
        ProviderKey position = providerKey(provider);
        if (position == null) return;
        NBTTagCompound data = player.getEntityData();
        NBTTagCompound persisted = data.getCompoundTag(EntityPlayer.PERSISTED_NBT_TAG);
        NBTTagList entries = entries(persisted);
        int old = findEntry(entries, key);
        List<ProviderKey> providers = old == -1 ? new ArrayList<>() : readProviders(entries.getCompoundTagAt(old));
        providers.remove(position);
        providers.add(0, position);
        if (providers.size() > PROVIDERS_PER_KEY) providers.remove(providers.size() - 1);

        NBTTagCompound entry = new NBTTagCompound();
        entry.setString("Key", key);
        int[] positions = new int[providers.size() * POSITION_SIZE];
        int offset = 0;
        for (ProviderKey saved : providers) {
            positions[offset++] = saved.dimension();
            positions[offset++] = saved.x();
            positions[offset++] = saved.y();
            positions[offset++] = saved.z();
            positions[offset++] = saved.side();
        }
        entry.setIntArray("Providers", positions);
        if (old != -1) entries.removeTag(old);
        while (entries.tagCount() >= MAX_KEYS) entries.removeTag(0);
        entries.appendTag(entry);
        persisted.setTag(TAG, entries);
        data.setTag(EntityPlayer.PERSISTED_NBT_TAG, persisted);
    }

    private static String itemKey(ItemStack stack) {
        if (stack == null || stack.getItem() == null) return "";
        Object id = Item.itemRegistry.getNameForObject(stack.getItem());
        return id == null ? "" : id + ":" + stack.getItemDamage();
    }

    private static NBTTagList entries(NBTTagCompound persisted) {
        return persisted.getTagList(TAG, Constants.NBT.TAG_COMPOUND);
    }

    private static int findEntry(NBTTagList entries, String key) {
        for (int index = entries.tagCount() - 1; index >= 0; index--) {
            if (key.equals(
                entries.getCompoundTagAt(index)
                    .getString("Key")))
                return index;
        }
        return -1;
    }

    private static List<ProviderKey> readProviders(NBTTagCompound entry) {
        int[] positions = entry.getIntArray("Providers");
        List<ProviderKey> providers = new ArrayList<>(PROVIDERS_PER_KEY);
        for (int offset = 0; offset + POSITION_SIZE <= positions.length
            && providers.size() < PROVIDERS_PER_KEY; offset += POSITION_SIZE) {
            providers.add(
                new ProviderKey(
                    positions[offset],
                    positions[offset + 1],
                    positions[offset + 2],
                    positions[offset + 3],
                    positions[offset + 4]));
        }
        return providers;
    }

    public record ProviderKey(int dimension, int x, int y, int z, int side) {}
}
