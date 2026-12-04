package com.xyp.gtneverreset.mixins.late.gregtech;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.xyp.gtneverreset.config.RecipeSpeedConfig;
import com.xyp.gtneverreset.loader.ConfigLoader;
import com.xyp.gtneverreset.utils.recipes.RecipeSpeed;

import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBackend;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeConstants;

@Mixin(value = RecipeMapBackend.class, remap = false)
public class RecipeSpeedMixin {

    @Shadow
    private RecipeMap<?> recipeMap;

    @Inject(method = "compileRecipe", at = @At("HEAD"))
    private void gtneverreset$modifyRecipeDuration(GTRecipe recipe, CallbackInfoReturnable<GTRecipe> cir) {
        ConfigLoader.ensureLoaded();
        if (RecipeSpeedConfig.mode == 0 || recipe == null) return;

        int duration = RecipeSpeed.getModifiedRecipeDuration(recipe.mDuration);
        if (recipeMap != null) {
            switch (recipeMap.unlocalizedName) {
                case "gt.recipe.assemble-condensate" -> {
                    // Each nanite stage must have at least one tick of progress.
                    var tiers = recipe.getMetadata(GTRecipeConstants.NANITE_TIERS);
                    if (tiers != null) duration = Math.max(duration, tiers.length);
                }
                case "gtnhlanth.recipe.sc" -> {
                    // The output hatch sends its single pending beam packet only once every 20 ticks.
                    duration = Math.max(duration, 20);
                }
            }
        }
        recipe.mDuration = duration;
    }
}
