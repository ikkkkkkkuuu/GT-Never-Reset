package com.xyp.gtneverreset.common.projector;

import java.util.Map;
import java.util.TreeMap;

import net.minecraft.item.ItemStack;

import com.gtnewhorizon.structurelib.ChannelDescription;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.Choice;

public final class ProjectorIndicators {

    private ProjectorIndicators() {}

    public static TreeMap<Integer, ItemStack> tiers(String channel) {
        TreeMap<Integer, ItemStack> tiers = new TreeMap<>();
        if (!ChannelDescription.has(channel)) return tiers;
        for (Map.Entry<ItemStack, Integer> entry : ChannelDescription.get(channel)
            .getItems()
            .entrySet()) tiers.putIfAbsent(entry.getValue(), entry.getKey());
        return tiers;
    }

    public static Integer tierOf(ItemStack stack, String channel) {
        for (Map.Entry<String, Integer> entry : ChannelDescription.iterate(stack)) {
            if (entry.getKey()
                .equals(channel)) return entry.getValue();
        }
        return null;
    }

    public static TreeMap<Integer, ItemStack> tiers(Choice choice) {
        TreeMap<Integer, ItemStack> tiers = new TreeMap<>();
        for (int i = 0; i < choice.blocks()
            .size() && i < choice.tiers().length; i++) {
            tiers.putIfAbsent(
                choice.tiers()[i],
                choice.blocks()
                    .get(i));
        }
        return tiers.isEmpty() ? tiers(choice.channel()) : tiers;
    }

}
