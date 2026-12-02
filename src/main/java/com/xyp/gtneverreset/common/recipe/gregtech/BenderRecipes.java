package com.xyp.gtneverreset.common.recipe.gregtech;

import static gregtech.api.util.GTRecipeBuilder.SECONDS;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.common.item.items.beyondthestars.SLP5Items;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TierEU;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;

public final class BenderRecipes {

    private static final int BULK_IMPLOSION_FALLBACK_CIRCUIT = 24;

    public static void register() {
        RecipeMap<?> benderRecipes = RecipeMaps.benderRecipes;

        // 末影珍珠 → 末影珍珠板
        GTRecipeBuilder.builder()
            .itemInputs(new ItemStack(Items.ender_pearl, 1))
            .itemOutputs(GTOreDictUnificator.get(OrePrefixes.plate, Materials.EnderPearl, 1))
            .circuit(1)
            .duration(100)
            .eut(30)
            .addTo(benderRecipes);

        // 末影之眼 → 末影之眼板
        GTRecipeBuilder.builder()
            .itemInputs(new ItemStack(Items.ender_eye, 1))
            .itemOutputs(GTOreDictUnificator.get(OrePrefixes.plate, Materials.EnderEye, 1))
            .circuit(1)
            .duration(100)
            .eut(30)
            .addTo(benderRecipes);

        // 绿宝石 → 绿宝石板
        GTRecipeBuilder.builder()
            .itemInputs(new ItemStack(Items.emerald, 1))
            .itemOutputs(GTOreDictUnificator.get(OrePrefixes.plate, Materials.Emerald, 1))
            .circuit(1)
            .duration(100)
            .eut(30)
            .addTo(benderRecipes);

        // 钻石 → 钻石板
        GTRecipeBuilder.builder()
            .itemInputs(new ItemStack(Items.diamond, 1))
            .itemOutputs(GTOreDictUnificator.get(OrePrefixes.plate, Materials.Diamond, 1))
            .circuit(1)
            .duration(100)
            .eut(30)
            .addTo(benderRecipes);

        // 赛特斯石英 → 赛特斯石英板
        GTRecipeBuilder.builder()
            .itemInputs(GTOreDictUnificator.get(OrePrefixes.gem, Materials.CertusQuartz, 1))
            .itemOutputs(GTOreDictUnificator.get(OrePrefixes.plate, Materials.CertusQuartz, 1))
            .circuit(1)
            .duration(100)
            .eut(30)
            .addTo(benderRecipes);

    }

    public static void registerImplosionRecipes() {
        for (GTRecipe recipe : RecipeMaps.implosionRecipes.getAllRecipes()) {
            if (!recipe.mEnabled || recipe.mFakeRecipe) continue;

            // The second input is the explosive. Bending has one output slot for the main product.
            ItemStack input = recipe.getRepresentativeInput(0);
            ItemStack output = recipe.getOutput(0);
            if (input == null || output == null) continue;

            int circuit = getImplosionCircuit(input.stackSize);
            if (registerOrMatchImplosionRecipe(recipe, input, output, circuit) || circuit == 1) continue;

            // Existing plate recipes can occupy both bulk circuits for the same material.
            if (!registerOrMatchImplosionRecipe(recipe, input, output, circuit == 3 ? 9 : 3)) {
                registerOrMatchImplosionRecipe(recipe, input, output, BULK_IMPLOSION_FALLBACK_CIRCUIT);
            }
        }
    }

    private static boolean registerOrMatchImplosionRecipe(GTRecipe source, ItemStack input, ItemStack output,
        int circuit) {
        RecipeMap<?> benderRecipes = RecipeMaps.benderRecipes;
        GTRecipe existing = benderRecipes.findRecipeQuery()
            .items(input, GTUtility.getIntegratedCircuit(circuit))
            .dontCheckStackSizes(true)
            .find();
        if (existing != null) {
            // Explosive variants and ore dictionary aliases can share the same bending recipe.
            return existing.mInputs.length == 2 && existing.mInputs[0] != null
                && existing.mInputs[0].stackSize == input.stackSize
                && existing.mOutputs.length == 1
                && ItemStack.areItemStacksEqual(existing.mOutputs[0], output)
                && existing.getOutputChance(0) == source.getOutputChance(0)
                && existing.mDuration == source.mDuration
                && existing.mEUt == source.mEUt;
        }

        return !GTRecipeBuilder.builder()
            .itemInputsUnsafe(input)
            .circuit(circuit)
            .itemOutputs(output)
            .outputChances(source.getOutputChance(0))
            .duration(source.mDuration)
            .eut(source.mEUt)
            .addTo(benderRecipes)
            .isEmpty();
    }

    private static int getImplosionCircuit(int inputAmount) {
        if (inputAmount >= 9) return 9;
        return inputAmount > 1 ? 3 : 1;
    }

    public static void registerAttractorDarkMatter() {
        BTSRecipeGuard.recipe(
            "SL-M02",
            () -> GTValues.RA.stdBuilder()
                .itemInputs(
                    BTSRecipeGuard.stack(SLP5Items.attractorDarkMatterPlate, 9),
                    GTUtility.getIntegratedCircuit(9))
                .itemOutputs(BTSRecipeGuard.stack(SLP5Items.attractorDarkMatterDensePlate, 1))
                .duration(30 * SECONDS)
                .eut(TierEU.RECIPE_UXV)
                .addTo(RecipeMaps.benderRecipes));
    }
}
