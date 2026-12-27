package com.xyp.gtneverreset.compat.mobsinfo;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;

import com.kuba6000.mobsinfo.api.MobDrop;
import com.kuba6000.mobsinfo.api.MobRecipe;

public final class MobFarmDrops {

    private MobFarmDrops() {}

    /** Null means no eligible monster. A successful cycle may still produce no items. */
    public static ItemStack[] roll(World world, int looting) {
        boolean rolled = false;
        List<ItemStack> drops = new ArrayList<>();
        for (String name : MobFarmSpawns.monsters(world)) {
            MobRecipe recipe = MobRecipe.getRecipeByEntityName(name);
            if (recipe == null) continue;
            rolled = true;
            Collections
                .addAll(drops, farmRecipe(recipe).generateRandomOutputs(world, world.rand, looting, false, false));
        }
        return rolled ? drops.toArray(new ItemStack[0]) : null;
    }

    private static MobRecipe farmRecipe(MobRecipe recipe) {
        // MobsInfo's random roll ignores special kill conditions. Keep its shared recipe intact.
        if (recipe.mOutputs.stream()
            .noneMatch(MobFarmDrops::excluded)) return recipe;
        MobRecipe filtered = recipe.copy();
        filtered.mOutputs.removeIf(MobFarmDrops::excluded);
        filtered.refresh();
        return filtered;
    }

    private static boolean excluded(MobDrop drop) {
        return drop.variableChance || !drop.chanceModifiers.isEmpty() || drop.stack.getItem() == Items.name_tag;
    }
}
