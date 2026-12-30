package com.xyp.gtneverreset.mixins.late.thaumcraft;

import net.minecraft.item.ItemStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.xyp.gtneverreset.common.item.items.PrismaticFruitItem;

import thaumcraft.api.aspects.AspectList;
import thaumcraft.common.lib.crafting.ThaumcraftCraftingManager;

@Mixin(value = ThaumcraftCraftingManager.class, remap = false)
public abstract class PrismaticFruitAspectsMixin {

    // TC4 trims the combined list to six aspects even for items with explicitly registered tags.
    @WrapOperation(
        method = "getBonusTags",
        at = @At(
            value = "INVOKE",
            target = "Lthaumcraft/api/ThaumcraftApiHelper;cullTags(Lthaumcraft/api/aspects/AspectList;)Lthaumcraft/api/aspects/AspectList;"),
        require = 1)
    private static AspectList gtnr$keepFruitAspects(AspectList combined, Operation<AspectList> original,
        ItemStack stack) {
        return stack.getItem() instanceof PrismaticFruitItem ? combined : original.call(combined);
    }
}
