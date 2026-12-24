package com.xyp.gtneverreset.qa;

import java.util.Arrays;

import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;

import com.xyp.gtneverreset.common.item.items.ItemLineResearch.Part;
import com.xyp.gtneverreset.loader.BlockLoader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import ggfab.GGItemList;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.TierEU;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gregtech.api.util.OverclockCalculator;
import tectech.recipe.TecTechRecipeMaps;

public final class ProductionLineResearchChecks {

    private ProductionLineResearchChecks() {}

    public static void verify() {
        ItemStack controller = GTNRItemList.ProductionLine.get(1);
        var host = scanned(controller, GGItemList.AdvAssLine.get(1), 64_000, TierEU.RECIPE_LuV, 8000);
        require(
            Arrays.stream(host.mInputs)
                .filter(stack -> matches(Part.EXTENSION.get(1), stack))
                .mapToInt(stack -> stack.stackSize)
                .sum() == 256,
            controller,
            "extension cost");
        noAssembler(controller);
        for (int i = 0; i < 9; i++) {
            long voltage = i == 0 ? TierEU.RECIPE_LuV
                : i < 4 ? TierEU.RECIPE_UV : i < 8 ? TierEU.RECIPE_UEV : TierEU.RECIPE_UIV;
            production(RecipeMaps.assemblerRecipes, Part.values()[i].get(1), voltage, 1200);
        }
        production(RecipeMaps.assemblerRecipes, Part.EXTENSION.get(32), TierEU.RECIPE_LuV, 400);
        scanned(Part.COMPRESSION.get(16), Part.EXTENSION.get(1), 24_000, TierEU.RECIPE_LuV, 1600);
        scanned(Part.CONFINEMENT.get(2), Part.COMPRESSION.get(1), 48_000, TierEU.RECIPE_UV, 6400);
        researched(Part.BARRIER.get(1), Part.CONFINEMENT.get(1), TierEU.RECIPE_UEV, 12_800);
        production(RecipeMaps.assemblerRecipes, module(0), TierEU.RECIPE_LuV, 1200);
        scanned(module(1), module(0), 48_000, TierEU.RECIPE_UV, 2000);
        researched(module(2), module(1), TierEU.RECIPE_UEV, 800);
        production(RecipeMaps.multiblockChemicalReactorRecipes, module(3), TierEU.RECIPE_LuV, 1200);
        production(RecipeMaps.assemblerRecipes, module(4), TierEU.RECIPE_LuV, 1200);
        var plant = production(RecipeMaps.chemicalPlantRecipes, module(5), TierEU.RECIPE_LuV, 2400);
        require(plant.mSpecialValue == 5, module(5), "chemical plant tier");
        production(RecipeMaps.assemblerRecipes, module(6), TierEU.RECIPE_LuV, 2400);
        for (int i = 0; i < 4; i++) {
            scanned(module(7 + i), Part.values()[i].get(1), 12_000, TierEU.RECIPE_UV, 1200);
            scanned(module(16 + i), module(3 + i), 12_000, i == 1 ? TierEU.RECIPE_UHV : TierEU.RECIPE_UV, 1200);
        }
        for (int i = 0; i < 3; i++) researched(module(11 + i), Part.values()[i + 4].get(1), TierEU.RECIPE_UEV, 2000);
        researched(module(14), Part.BARRIER.get(1), TierEU.RECIPE_UEV, 2000);
        researched(module(15), Part.CAPACITY.get(1), TierEU.RECIPE_UIV, 2000);
        researched(module(29), Part.POWER.get(1), TierEU.RECIPE_UEV, 2000);
        long[] tiers = { TierEU.RECIPE_UIV, TierEU.RECIPE_UEV, TierEU.RECIPE_UEV, TierEU.RECIPE_UHV, TierEU.RECIPE_UXV,
            TierEU.RECIPE_UIV, TierEU.RECIPE_UXV, TierEU.RECIPE_UIV };
        for (int i = 0; i < tiers.length; i++) researched(module(20 + i), module(7 + i), tiers[i], 2000);
        var capacity = researched(module(28), module(15), Integer.MAX_VALUE - 1, Integer.MAX_VALUE - 1);
        require(
            capacity.mFluidInputs.length == 4 && Arrays.stream(capacity.mFluidInputs)
                .allMatch(fluid -> fluid.amount == 20_000_000),
            module(28),
            "final expansion costs");
        long voltage = GTValues.V[VoltageIndex.UXV];
        var rate = new OverclockCalculator().setRecipeEUt(capacity.mEUt)
            .setDuration(capacity.mDuration)
            .setEUt(voltage)
            .setAmperage(4)
            .setAmperageOC(true)
            .setParallel(1)
            .setCurrentParallel(1)
            .calculate();
        require(
            capacity.mEUt <= 4 * voltage && rate.getConsumption() == capacity.mEUt
                && rate.getDuration() == capacity.mDuration,
            module(28),
            "UXV 4A expansion operating point");
        boolean wireless = false;
        for (Object recipe : CraftingManager.getInstance()
            .getRecipeList()) {
            if (recipe instanceof IRecipe crafting && matches(module(30), crafting.getRecipeOutput())) wireless = true;
        }
        require(wireless, module(30), "wireless workbench recipe");
        for (int meta = 1; meta <= 30; meta++) if (meta != 4 && meta != 6) noAssembler(module(meta));
    }

    private static ItemStack module(int meta) {
        return new ItemStack(BlockLoader.lineModule, 1, meta);
    }

    private static GTRecipe production(RecipeMap<?> pool, ItemStack output, long eut, int duration) {
        var recipes = pool.getAllRecipes()
            .stream()
            .filter(
                recipe -> !recipe.mFakeRecipe && recipe.mEnabled
                    && recipe.mOutputs != null
                    && Arrays.stream(recipe.mOutputs)
                        .anyMatch(stack -> matches(output, stack)))
            .toList();
        require(
            recipes.size() == 1,
            output,
            "expected one recipe in " + pool.unlocalizedName + ", found " + recipes.size());
        GTRecipe recipe = recipes.get(0);
        require(
            recipe.mDuration == duration && recipe.mEUt == eut
                && Arrays.stream(recipe.mOutputs)
                    .anyMatch(stack -> matches(output, stack) && stack.stackSize == output.stackSize),
            output,
            "machine recipe cost");
        for (ItemStack input : recipe.mInputs) checkItem(input, output);
        return recipe;
    }

    private static void noAssembler(ItemStack output) {
        require(
            RecipeMaps.assemblerRecipes.getAllRecipes()
                .stream()
                .noneMatch(
                    recipe -> recipe.mOutputs != null && Arrays.stream(recipe.mOutputs)
                        .anyMatch(stack -> matches(output, stack))),
            output,
            "assembler shortcut");
    }

    private static RecipeAssemblyLine scanned(ItemStack output, ItemStack sample, int ticks, long eut, int duration) {
        var recipe = assembly(output, eut, duration);
        require(
            matches(sample, recipe.mResearchItem) && recipe.mResearchTime == ticks
                && recipe.mResearchVoltage == TierEU.RECIPE_LV,
            output,
            "scanner");
        return recipe;
    }

    private static RecipeAssemblyLine researched(ItemStack output, ItemStack sample, long eut, int duration) {
        var recipe = assembly(output, eut, duration);
        require(
            TecTechRecipeMaps.researchableALRecipeList.stream()
                .anyMatch(
                    r -> matches(output, r.mOutput) && matches(sample, r.mResearchItem)
                        && r.mComputation > 0
                        && r.mComputationRequiredPerSec > 0
                        && r.mAmperage > 0),
            output,
            "research station");
        return recipe;
    }

    private static RecipeAssemblyLine assembly(ItemStack output, long eut, int duration) {
        var recipes = RecipeAssemblyLine.sAssemblylineRecipes.stream()
            .filter(r -> matches(output, r.mOutput))
            .toList();
        require(recipes.size() == 1, output, "assembly line count " + recipes.size());
        var recipe = recipes.get(0);
        require(
            recipe.mDuration == duration && recipe.mEUt == eut && recipe.mOutput.stackSize == output.stackSize,
            output,
            "assembly line duration, voltage or amount");
        for (var input : recipe.mInputs) checkItem(input, output);
        for (var fluid : recipe.mFluidInputs)
            require(fluid != null && fluid.getFluid() != null && fluid.amount > 0, output, "invalid fluid");
        return recipe;
    }

    private static boolean matches(ItemStack expected, ItemStack actual) {
        return actual != null && expected.isItemEqual(actual);
    }

    private static void checkItem(ItemStack input, ItemStack output) {
        require(input != null && input.getItem() != null && input.stackSize > 0, output, "invalid ingredient");
        if (input.getItem() == net.minecraft.item.Item.getItemFromBlock(GregTechAPI.sBlockMachines)) {
            require(
                GregTechAPI.METATILEENTITIES[input.getItemDamage()] != null,
                output,
                "unregistered machine " + input.getItemDamage());
        }
    }

    private static void require(boolean condition, ItemStack output, String message) {
        if (!condition) throw new AssertionError(output + " " + message);
    }
}
