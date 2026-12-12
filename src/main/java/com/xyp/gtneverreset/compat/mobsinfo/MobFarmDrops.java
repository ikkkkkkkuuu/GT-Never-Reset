package com.xyp.gtneverreset.compat.mobsinfo;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.entity.EntityList;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.item.ItemStack;
import net.minecraft.util.WeightedRandom;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase.SpawnListEntry;

import com.kuba6000.mobsinfo.api.MobDrop;
import com.kuba6000.mobsinfo.api.MobRecipe;

public final class MobFarmDrops {

    private MobFarmDrops() {}

    /** Null means no eligible monster. A successful roll may still produce no items. */
    public static ItemStack[] roll(World world, int x, int z, int looting) {
        List<SpawnListEntry> candidates = new ArrayList<>();
        for (SpawnListEntry entry : world.getBiomeGenForCoords(x, z)
            .getSpawnableList(EnumCreatureType.monster)) {
            if (entry.itemWeight > 0 && recipe(entry) != null) candidates.add(entry);
        }
        if (candidates.isEmpty()) return null;

        MobRecipe selected = recipe(WeightedRandom.getRandomItem(world.rand, candidates));
        if (selected == null) return null;
        // MobsInfo's random roll ignores special kill conditions. Keep its shared recipe intact.
        if (selected.mOutputs.stream()
            .anyMatch(MobFarmDrops::conditional)) {
            selected = selected.copy();
            selected.mOutputs.removeIf(MobFarmDrops::conditional);
            selected.refresh();
        }
        return selected.generateRandomOutputs(world, world.rand, looting, false, false);
    }

    private static boolean conditional(MobDrop drop) {
        return drop.variableChance || !drop.chanceModifiers.isEmpty();
    }

    private static MobRecipe recipe(SpawnListEntry entry) {
        String name = EntityList.classToStringMapping.get(entry.entityClass);
        return name == null ? null : MobRecipe.getRecipeByEntityName(name);
    }
}
