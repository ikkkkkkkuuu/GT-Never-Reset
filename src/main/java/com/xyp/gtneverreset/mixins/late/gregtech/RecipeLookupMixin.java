package com.xyp.gtneverreset.mixins.late.gregtech;

import java.util.Iterator;
import java.util.List;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.xyp.gtneverreset.api.mixinHelper.RecipeLookupVersion;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeCandidateCache;

import gregtech.api.recipe.lookup.GTRecipeLookup;
import gregtech.api.recipe.lookup.GTRecipeLookupIngredient;
import gregtech.api.util.GTRecipe;

@Mixin(value = GTRecipeLookup.class, remap = false)
public abstract class RecipeLookupMixin implements RecipeLookupVersion {

    @Unique
    private final Object gtnr$cacheIdentity = new Object();
    @Unique
    private volatile long gtnr$revision;

    @Override
    public Object gtnr$getLookupIdentity() {
        return gtnr$cacheIdentity;
    }

    @Override
    public long gtnr$getLookupRevision() {
        return gtnr$revision;
    }

    @WrapMethod(method = "add")
    private void gtnr$updateLookup(GTRecipe recipe, List<List<GTRecipeLookupIngredient>> ingredients,
        Operation<Void> original) {
        synchronized (this) {
            gtnr$revision++;
            // GT expands the Cartesian product of all ore-dictionary alternatives in its trie.
            // An orbital line can have over 70 items. Index its first selective groups only. GT still
            // checks every item, tool and fluid against the unmodified recipe in filterFindRecipe.
            var category = recipe.getRecipeCategory();
            if (category != null && "gtnr.recipe.orbital_lines".equals(category.recipeMap.unlocalizedName)) {
                int groups = 0, branches = 1;
                for (var alternatives : ingredients) {
                    if (groups > 0 && alternatives.size() > 16 / branches) break;
                    branches *= Math.max(1, alternatives.size());
                    groups++;
                }
                ingredients = ingredients.subList(0, groups);
            }
            original.call(recipe, ingredients);
        }
    }

    @Inject(method = "iterator", at = @At("HEAD"), cancellable = true)
    private void gtnr$cachedCandidates(List<GTRecipeLookupIngredient> ingredients,
        CallbackInfoReturnable<Iterator<GTRecipe>> cir) {
        Iterator<GTRecipe> cached = RecipeCandidateCache
            .candidates((GTRecipeLookup) (Object) this, gtnr$cacheIdentity, gtnr$revision, ingredients);
        if (cached != null) cir.setReturnValue(cached);
    }
}
