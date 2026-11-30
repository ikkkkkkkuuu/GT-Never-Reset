package com.xyp.gtneverreset.mixins.late.gregtech;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import gregtech.api.recipe.RecipeMapBackend;
import gregtech.api.recipe.lookup.GTRecipeLookup;

@Mixin(value = RecipeMapBackend.class, remap = false)
public interface RecipeMapLookupAccessor {

    @Accessor("recipeLookup")
    GTRecipeLookup gtnr$getRecipeLookup();
}
