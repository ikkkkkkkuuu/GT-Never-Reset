package com.xyp.gtneverreset.api.line;

import com.xyp.gtneverreset.common.crafting.line.LineRecipe;

import gregtech.api.interfaces.tileentity.RecipeMapWorkable;
import gregtech.api.recipe.RecipeMap;

/** Register a controller on both physical sides during post-init, after its recipe map exists. */
public interface LineMachine extends RecipeMapWorkable {

    /** Zero-based processing socket, from 0 (chemistry) through 10 (materials). */
    int lineModule();

    /** The first module level that should expose this map. */
    default int lineModuleLevel() {
        return 1;
    }

    /** Multi-mode machines may expose a specific mode independent of the selected world mode. */
    default RecipeMap<?> lineRecipeMap() {
        return getRecipeMap();
    }

    static void register(LineMachine... controllers) {
        for (LineMachine controller : controllers) {
            LineRecipe.register(
                controller.getStackForm(1),
                controller.lineRecipeMap(),
                controller.lineModule(),
                controller.lineModuleLevel());
        }
    }
}
