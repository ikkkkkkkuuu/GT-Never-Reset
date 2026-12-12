package com.xyp.gtneverreset.compat.mobsinfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.entity.EntityList;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.world.biome.BiomeGenBase.SpawnListEntry;

import com.kuba6000.mobsinfo.api.MobDrop;
import com.kuba6000.mobsinfo.api.MobRecipe;

public final class MobFarmDrops {

    private MobFarmDrops() {}

    /** Null means no eligible monster. A successful cycle may still produce no items. */
    public static ItemStack[] roll(World world, int x, int z, int looting) {
        Set<String> rolled = new HashSet<>();
        List<ItemStack> drops = new ArrayList<>();
        for (SpawnListEntry entry : world.getBiomeGenForCoords(x, z)
            .getSpawnableList(EnumCreatureType.monster)) {
            String name = EntityList.classToStringMapping.get(entry.entityClass);
            if (name == null || rolled.contains(name)) continue;
            MobRecipe recipe = MobRecipe.getRecipeByEntityName(name);
            if (recipe == null) continue;
            rolled.add(name);
            Collections
                .addAll(drops, farmRecipe(recipe).generateRandomOutputs(world, world.rand, looting, false, false));
        }
        return rolled.isEmpty() ? null : drops.toArray(new ItemStack[0]);
    }

    private static MobRecipe farmRecipe(MobRecipe recipe) {
        // MobsInfo's random roll ignores special kill conditions. Keep its shared recipe intact.
        if (recipe.mOutputs.stream()
            .noneMatch(MobFarmDrops::conditional)) return recipe;
        MobRecipe filtered = recipe.copy();
        filtered.mOutputs.removeIf(MobFarmDrops::conditional);
        filtered.refresh();
        return filtered;
    }

    private static boolean conditional(MobDrop drop) {
        return drop.variableChance || !drop.chanceModifiers.isEmpty();
    }
}
