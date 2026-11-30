package com.xyp.gtneverreset.common.recipe.gtneverreset;

import net.minecraftforge.fluids.Fluid;

import gregtech.api.enums.Materials;
import gregtech.api.recipe.RecipeMapBackend;
import gregtech.api.recipe.RecipeMapBackendPropertiesBuilder;

public final class WoodChemicalPlantBackend extends RecipeMapBackend {

    public WoodChemicalPlantBackend(RecipeMapBackendPropertiesBuilder propertiesBuilder) {
        super(propertiesBuilder);
    }

    @Override
    public boolean containsInput(Fluid fluid) {
        return fluid == Materials.Nitrogen.mGas || super.containsInput(fluid);
    }
}
