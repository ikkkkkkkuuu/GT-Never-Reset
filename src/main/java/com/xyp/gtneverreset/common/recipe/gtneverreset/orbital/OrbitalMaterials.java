package com.xyp.gtneverreset.common.recipe.gtneverreset.orbital;

import net.minecraft.item.ItemStack;

import bartworks.system.material.WerkstoffLoader;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.items.MetaGeneratedItemX32;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTUtility;
import gregtech.common.items.MetaGeneratedItem01;

public final class OrbitalMaterials {

    private OrbitalMaterials() {}

    static ItemStack nativeDust(Materials material) {
        // A unified dust can point at a different mod's item, such as salt.
        for (ItemStack candidate : GTOreDictUnificator.getOresImmutable(OrePrefixes.dust.get(material))) {
            if (candidate.getItem() != MetaGeneratedItem01.INSTANCE) continue;
            int damage = candidate.getItemDamage();
            if (MetaGeneratedItem01.INSTANCE.getOrePrefix(damage) == OrePrefixes.dust
                && MetaGeneratedItem01.INSTANCE.getMaterial(damage) == material)
                return GTUtility.copyAmountUnsafe(1, candidate);
        }
        return material.getDust(1);
    }

    public static boolean isFractionalDust(ItemStack stack) {
        if (stack == null || stack.getItem() == null) return false;
        OrePrefixes prefix;
        if (stack.getItem() instanceof MetaGeneratedItemX32 generated) {
            prefix = generated.getOrePrefix(stack.getItemDamage());
        } else if (stack.getItem() == WerkstoffLoader.items.get(OrePrefixes.dustSmall)
            || stack.getItem() == WerkstoffLoader.items.get(OrePrefixes.dustTiny)) {
                return true;
            } else {
                var association = GTOreDictUnificator.getAssociation(stack);
                prefix = association == null ? null : association.mPrefix;
            }
        return prefix == OrePrefixes.dustSmall || prefix == OrePrefixes.dustTiny;
    }
}
