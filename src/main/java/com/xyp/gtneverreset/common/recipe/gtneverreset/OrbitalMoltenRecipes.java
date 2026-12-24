package com.xyp.gtneverreset.common.recipe.gtneverreset;

import static gregtech.api.util.GTRecipeBuilder.INGOTS;
import static gregtech.api.util.GTRecipeConstants.COIL_HEAT;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.machine.multiblock.OrbitalRingController;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.utils.recipes.RecipeConversion;

import gregtech.api.enums.OrePrefixes;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.GTRecipe_WithAlt;
import it.unimi.dsi.fastutil.ints.IntArrayList;

public final class OrbitalMoltenRecipes {

    private static final Set<Fluid> METALS = new HashSet<>();
    private static boolean registered;

    private OrbitalMoltenRecipes() {}

    public static void register() {
        if (registered) return;
        registered = true;
        var target = GTNRRecipeMaps.ORBITAL_MOLTEN;
        for (GTRecipe source : RecipeMaps.blastFurnaceRecipes.getAllRecipes()) {
            if (!source.mEnabled || source.mFakeRecipe
                || source.getMetadataOrDefault(COIL_HEAT, source.mSpecialValue) > OrbitalRingController.MAX_HEAT)
                continue;
            GTRecipe recipe = meltIngots(source);
            if (recipe == null) continue;
            recipe.setRecipeCategory(target.getDefaultRecipeCategory());
            target.add(recipe);
        }
        GTNeverReset.LOG.info(
            "Loaded {} orbital melting recipes for {} metals",
            target.getAllRecipes()
                .size(),
            METALS.size());
    }

    public static boolean isMetal(Fluid fluid) {
        return METALS.contains(fluid);
    }

    private static GTRecipe meltIngots(GTRecipe source) {
        List<ItemStack> items = new ArrayList<>();
        List<FluidStack> fluids = new ArrayList<>();
        IntArrayList itemChances = new IntArrayList();
        IntArrayList fluidChances = new IntArrayList();
        for (int i = 0; i < source.mOutputs.length; i++) {
            ItemStack stack = source.getOutput(i);
            if (stack == null) continue;
            FluidStack melt = molten(stack);
            if (melt == null) {
                items.add(stack);
                itemChances.add(source.getOutputChance(i));
            } else {
                if (stack.stackSize > Integer.MAX_VALUE / INGOTS) return null;
                melt.amount = stack.stackSize * INGOTS;
                fluids.add(melt);
                fluidChances.add(source.getOutputChance(i));
            }
        }
        if (fluids.isEmpty()) return null;
        int metals = fluids.size();
        for (int i = 0; i < source.mFluidOutputs.length; i++) {
            FluidStack byproduct = source.getFluidOutput(i);
            if (byproduct == null) continue;
            fluids.add(byproduct);
            fluidChances.add(source.getFluidOutputChance(i));
        }

        // Copy GT's resolved ingredients and alternatives without touching the original blast furnace recipe.
        GTRecipe inputs = source.copy();
        var builder = RecipeConversion.copyProperties(source)
            .itemInputsUnified(inputs.mInputs, inputs.mInputChances)
            .fluidInputs(inputs.mFluidInputs, inputs.mFluidInputChances)
            .itemOutputs(items.toArray(new ItemStack[0]), itemChances.toIntArray())
            .fluidOutputs(fluids.toArray(new FluidStack[0]), fluidChances.toIntArray());
        GTRecipe result;
        if (inputs instanceof GTRecipe_WithAlt alternatives) {
            GTRecipe_WithAlt converted = builder.forceOreDictInput()
                .buildWithAlt()
                .orElseThrow();
            converted.mOreDictAlt = alternatives.mOreDictAlt;
            converted.mOreDictIds = alternatives.mOreDictIds;
            converted.mAltFluidInputs = alternatives.mAltFluidInputs;
            result = converted;
        } else {
            result = builder.build()
                .orElseThrow();
        }
        for (int i = 0; i < metals; i++) METALS.add(
            fluids.get(i)
                .getFluid());
        return result;
    }

    private static FluidStack molten(ItemStack stack) {
        if (stack.stackSize <= 0) return null;
        var data = GTOreDictUnificator.getAssociation(stack);
        if (data != null && isIngot(data.mPrefix) && data.mMaterial != null && data.mMaterial.mMaterial != null) {
            FluidStack fluid = data.mMaterial.mMaterial.getMolten(INGOTS);
            if (fluid != null) return fluid;
        }
        // Some add-ons register only an ore-dictionary name and a molten fluid.
        for (int id : OreDictionary.getOreIDs(stack)) {
            String name = OreDictionary.getOreName(id);
            OrePrefixes prefix = OrePrefixes.getOrePrefix(name);
            if (!isIngot(prefix)) continue;
            String material = name.substring(
                prefix.name()
                    .length())
                .toLowerCase(Locale.ROOT);
            FluidStack fluid = FluidRegistry.getFluidStack("molten." + material, INGOTS);
            if (fluid != null) return fluid;
        }
        return null;
    }

    private static boolean isIngot(OrePrefixes prefix) {
        return prefix == OrePrefixes.ingot || prefix == OrePrefixes.ingotHot;
    }
}
