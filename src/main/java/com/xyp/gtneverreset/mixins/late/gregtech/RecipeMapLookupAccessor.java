package com.xyp.gtneverreset.mixins.late.gregtech;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

import gregtech.api.recipe.RecipeMapBackend;
import gregtech.api.recipe.lookup.GTRecipeLookup;
import gregtech.api.util.GTRecipe;

@Mixin(value = RecipeMapBackend.class, remap = false)
public interface RecipeMapLookupAccessor {

    @Accessor("recipeLookup")
    GTRecipeLookup gtnr$getRecipeLookup();

    @Invoker("filterFindRecipe")
    boolean gtnr$filterFindRecipe(GTRecipe recipe, ItemStack[] items, FluidStack[] fluids, ItemStack specialSlot,
        boolean dontCheckStackSizes);
}
