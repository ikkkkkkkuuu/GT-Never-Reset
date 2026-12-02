package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.isotopeDecay;
import static gregtech.api.util.GTRecipeConstants.DECAY_TYPE;
import static gregtech.api.util.GTRecipeConstants.HALF_LIFE;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.util.GTRecipeConstants;

public final class IsotopeDecayRecipes {

    private IsotopeDecayRecipes() {}

    public static void registerNuclearFuelRecipes() {
        coolInPond(BTSItems.depletedFuelAssemblyUranium, BTSItemsFuel.cooledAssemblyUranium, 120.0);
        coolInPond(BTSItems.depletedFuelAssemblyMox, BTSItemsFuel.cooledAssemblyMox, 120.0);

        coolInPond(BTSItems.depletedFuelAssemblyThoriumBonded, BTSItemsFuel.cooledAssemblyThoriumBonded, 120.0);
        coolInPond(BTSItems.depletedFuelAssemblyNaqBonded, BTSItemsFuel.cooledAssemblyNaqBonded, 120.0);

        coolInPond(BTSItems.depletedFuelRodUranium, BTSItemsFuel.cooledRodUranium, 40.0);
        coolInPond(BTSItems.depletedFuelRodMox, BTSItemsFuel.cooledRodMox, 40.0);

        coolInPond(BTSItems.depletedFuelRodThoriumBonded, BTSItemsFuel.cooledRodThoriumBonded, 40.0);
        coolInPond(BTSItems.depletedFuelRodNaqBonded, BTSItemsFuel.cooledRodNaqBonded, 40.0);
    }

    private static void coolInPond(Item depleted, Item cooled, double halfLifeSeconds) {
        BTSRecipeGuard.recipe(
            "R-01 " + Item.itemRegistry.getNameForObject(cooled),
            () -> GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(depleted, 1))
                .itemOutputs(new ItemStack(cooled, 1))
                .metadata(HALF_LIFE, halfLifeSeconds)
                .metadata(DECAY_TYPE, GTRecipeConstants.DecayType.Alpha)
                .duration(1)
                .eut(1)
                .addTo(isotopeDecay));
    }
}
