package com.xyp.gtneverreset.mixins.late.gregtech;

import java.util.function.Predicate;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import com.xyp.gtneverreset.api.mixinHelper.BufferedRecipeQuery;
import com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectionBackend;

import gregtech.api.recipe.FindRecipeQuery;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBackend;
import gregtech.api.util.GTRecipe;

/** Opt-in for individual machine call sites only. Never changes GT's global find or findAll methods. */
@Mixin(value = FindRecipeQuery.class, remap = false)
public abstract class BufferedRecipeQueryMixin implements BufferedRecipeQuery {

    @Shadow
    @Final
    private static Predicate<GTRecipe> ALWAYS;
    @Shadow
    @Final
    private RecipeMap<?> recipeMap;
    @Shadow
    private GTRecipe cachedRecipe;
    @Shadow
    private ItemStack[] items;
    @Shadow
    private FluidStack[] fluids;
    @Shadow
    private ItemStack specialSlot;
    @Shadow
    private long voltage;
    @Shadow
    private Predicate<GTRecipe> filter;
    @Shadow
    private boolean notUnificated;
    @Shadow
    private boolean dontCheckStackSizes;
    @Shadow
    private boolean forCollisionCheck;
    @Shadow
    private boolean caching;

    @Override
    public GTRecipe gtnr$matchBufferedRecipe() {
        if (cachedRecipe == null || !cachedRecipe.mCanBeBuffered
            || cachedRecipe.getClass() != GTRecipe.class
            || items == null
            || fluids == null
            || notUnificated
            || dontCheckStackSizes
            || forCollisionCheck
            || caching
            || filter != ALWAYS
            || cachedRecipe.mEUt > voltage * recipeMap.getAmperage()) return null;
        RecipeMapBackend backend = recipeMap.getBackend();
        // Custom backends can synthesize a different recipe or replace the lookup entirely. These two
        // only filter candidates. Invoke the real filter, including the collector's extra-input rule.
        if (backend.getClass() != RecipeMapBackend.class && backend.getClass() != FragmentWorldCollectionBackend.class)
            return null;
        if (backend.doesOverwriteFindRecipe() || backend.getRecipeCategoryMap()
            .isEmpty()) return null;
        var properties = backend.getProperties();
        if (!gtnr$enoughInputs(items, properties.minItemInputs)
            || !gtnr$enoughInputs(fluids, properties.minFluidInputs)) return null;
        return ((RecipeMapLookupAccessor) backend)
            .gtnr$filterFindRecipe(cachedRecipe, items, fluids, specialSlot, false) ? cachedRecipe : null;
    }

    @Unique
    private static boolean gtnr$enoughInputs(Object[] inputs, int minimum) {
        if (minimum == 0) return true;
        for (Object input : inputs) if (input != null && --minimum == 0) return true;
        return false;
    }
}
