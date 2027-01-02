package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.recipe.RecipeMaps.fluidExtractionRecipes;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.StoneType;
import gregtech.api.enums.SubTag;
import gregtech.api.enums.TierEU;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.common.ores.OreInfo;
import gregtech.common.ores.OreManager;
import gtPlusPlus.core.fluids.GTPPFluids;

public final class FluidExtractionRecipes {

    private FluidExtractionRecipes() {}

    public static void register() {
        if (!GTNRItemList.RocketFuelLeaf.hasBeenSet()) return;
        GTRecipeBuilder.builder()
            .itemInputs(GTNRItemList.RocketFuelLeaf.get(1))
            .fluidOutputs(new FluidStack(GTPPFluids.RP1RocketFuel, 100))
            .duration(2 * SECONDS)
            .eut(TierEU.RECIPE_HV / 2)
            .addTo(fluidExtractionRecipes);
    }

    public static void registerIceOres() {
        for (Materials material : Materials.values()) {
            if (!material.contains(SubTag.ICE_ORE)) continue;
            ItemStack raw = material.getPart(OrePrefixes.rawOre, 1);
            if (raw == null) continue;
            GTRecipe extraction = fluidExtractionRecipes.findRecipeQuery()
                .items(raw)
                .find();
            if (extraction == null || extraction.mInputs.length != 1
                || extraction.mInputs[0].stackSize != 1
                || extraction.mFluidInputs.length != 0
                || extraction.mOutputs.length != 0
                || extraction.mFluidOutputs.length != 1
                || extraction.getFluidOutputChance(0) != 10_000) continue;

            // Include the asteroid-rock ice blocks produced by older collectors.
            try (OreInfo<Materials> info = OreInfo.getNewInfo()) {
                info.material = material;
                for (var host : List.of(StoneType.PackedIce, StoneType.BlueIce, StoneType.Asteroid)) {
                    if (!host.isEnabled()) continue;
                    info.stoneType = host;
                    ItemStack block = OreManager.getStack(info, 1);
                    if (block == null || fluidExtractionRecipes.findRecipeQuery()
                        .items(block)
                        .find() != null) continue;
                    GTRecipeBuilder.builder()
                        .itemInputs(block)
                        .fluidOutputs(extraction.getFluidOutput(0))
                        .duration(extraction.mDuration)
                        .eut(extraction.mEUt)
                        .addTo(fluidExtractionRecipes);
                }
            }
        }
    }
}
