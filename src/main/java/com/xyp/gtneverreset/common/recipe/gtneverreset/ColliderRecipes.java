package com.xyp.gtneverreset.common.recipe.gtneverreset;

import static gregtech.api.recipe.RecipeMaps.BEAMCRAFTER_METADATA;
import static gregtech.api.util.GTRecipeBuilder.SECONDS;
import static gregtech.api.util.GTRecipeConstants.CONDENSATE_INPUT;
import static gregtech.api.util.GTRecipeConstants.NANITE_TIERS;
import static gtnhlanth.api.recipe.LanthanidesRecipeMaps.TARGET_CHAMBER_METADATA;

import java.util.Arrays;

import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;

import gregtech.api.enums.CondensateType;
import gregtech.api.enums.Materials;
import gregtech.api.enums.NaniteTier;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBackend;
import gregtech.api.recipe.RecipeMapBackendPropertiesBuilder;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.GTRecipe_WithAlt;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.loaders.postload.recipes.beamcrafter.BeamCrafterMetadata;
import gtnhlanth.api.recipe.LanthanidesRecipeMaps;
import gtnhlanth.common.beamline.Particle;
import gtnhlanth.common.tileentity.recipe.beamline.TargetChamberMetadata;
import tectech.recipe.TecTechRecipeMaps;

public final class ColliderRecipes {

    private static final int TARGET_BEAM_RATE = 100;
    private static final double SECONDS_PER_BEAM_WEIGHT = 2.5;
    private static boolean registered;

    private ColliderRecipes() {}

    public static void register() {
        if (registered) return;
        registered = true;

        // DreamCraft finishes registering BEC recipes in loadComplete, before this loader.
        convert(RecipeMaps.cyclotronRecipes, GTNRRecipeMaps.colliderAccelerationRecipes);
        convert(LanthanidesRecipeMaps.sourceChamberRecipes, GTNRRecipeMaps.colliderAccelerationRecipes);
        convert(LanthanidesRecipeMaps.targetChamberRecipes, GTNRRecipeMaps.colliderTargetRecipes);
        convert(RecipeMaps.beamcrafterRecipes, GTNRRecipeMaps.colliderBeamRecipes);
        convert(TecTechRecipeMaps.condensateAssemblingRecipes, GTNRRecipeMaps.colliderCondensateRecipes);
    }

    private static void convert(RecipeMap<?> source, RecipeMap<?> target) {
        int added = 0;
        for (GTRecipe original : source.getAllRecipes()) {
            if (!original.mEnabled || original.mFakeRecipe) continue;
            // The source chamber displays a synthetic beam in NEI. Only copy real byproducts.
            if (original.mOutputs.length == 0 && original.mFluidOutputs.length == 0) continue;

            GTRecipe recipe = original.copy();
            if (!resolveIngredients(recipe)) {
                GTNeverReset.LOG.warn(
                    "skipping incomplete collider recipe from {} with outputs {} and {}",
                    source.unlocalizedName,
                    Arrays.toString(recipe.mOutputs),
                    Arrays.toString(recipe.mFluidOutputs));
                continue;
            }
            boolean timedByBeam = false;
            if (source == LanthanidesRecipeMaps.targetChamberRecipes) {
                TargetChamberMetadata beam = original.getMetadata(TARGET_CHAMBER_METADATA);
                if (beam == null) continue;
                recipe.mDuration = Math.max(1, (int) Math.ceil(5.0 * SECONDS * beam.amount / TARGET_BEAM_RATE));
                timedByBeam = true;
            } else if (source == RecipeMaps.beamcrafterRecipes) {
                BeamCrafterMetadata beam = original.getMetadata(BEAMCRAFTER_METADATA);
                if (beam == null) continue;
                recipe.mDuration = beamDuration(beam);
                // Culture dishes can share an item and damage value but contain different cultures.
                for (ItemStack item : recipe.mInputs) {
                    if (item != null && item.hasTagCompound()) recipe.isNBTSensitive = true;
                }
                timedByBeam = true;
            } else if (source == TecTechRecipeMaps.condensateAssemblingRecipes) {
                recipe = convertCondensates(original, recipe);
                if (recipe == null) continue;
            }

            target.add(recipe);
            // compileRecipe applies global speed. Only the new beam timings need it, the other sources already have it.
            if (!timedByBeam) recipe.mDuration = original.mDuration;
            added++;
        }
        GTNeverReset.LOG
            .info("loaded {} recipes from {} into {}", added, source.unlocalizedName, target.unlocalizedName);
    }

    private static boolean resolveIngredients(GTRecipe recipe) {
        // Optional mods can leave holes in a registered recipe. Never omit a missing ingredient.
        for (int i = 0; i < recipe.mInputs.length; i++) {
            if (available(recipe.mInputs[i])) continue;
            if (!(recipe instanceof GTRecipe_WithAlt alt) || alt.mOreDictAlt == null
                || i >= alt.mOreDictAlt.length
                || alt.mOreDictAlt[i] == null) return false;
            ItemStack[] choices = Arrays.stream(alt.mOreDictAlt[i])
                .filter(ColliderRecipes::available)
                .toArray(ItemStack[]::new);
            if (choices.length == 0) return false;
            alt.mOreDictAlt[i] = choices;
            recipe.mInputs[i] = choices[0].copy();
        }
        for (ItemStack output : recipe.mOutputs) {
            if (!available(output)) return false;
        }
        for (FluidStack input : recipe.mFluidInputs) {
            if (input == null || input.getFluid() == null) return false;
        }
        for (FluidStack output : recipe.mFluidOutputs) {
            if (output == null || output.getFluid() == null) return false;
        }
        return true;
    }

    private static boolean available(ItemStack stack) {
        // DreamCraft uses fire as the placeholder for an unavailable mod item.
        return stack != null && stack.getItem() != null && stack.getItem() != Item.getItemFromBlock(Blocks.fire);
    }

    private static int beamDuration(BeamCrafterMetadata beam) {
        // Two seconds of setup, then charge both beams by demand divided by their LHC production weights.
        double demand = weightedDemand(beam.particleID_A, beam.amount_A)
            + weightedDemand(beam.particleID_B, beam.amount_B);
        long seconds = 2 + Math.max(1L, Math.round(demand * SECONDS_PER_BEAM_WEIGHT));
        return (int) Math.min(Integer.MAX_VALUE, seconds * SECONDS);
    }

    private static double weightedDemand(int particleId, int amount) {
        Particle particle = Particle.getParticleFromId(particleId);
        return (double) amount / Math.max(1, particle.getLHCWeight());
    }

    private static GTRecipe convertCondensates(GTRecipe original, GTRecipe copy) {
        // TecTech removes the fluids from mFluidInputs when compiling its assembly recipes.
        FluidStack[] condensates = original.getMetadata(CONDENSATE_INPUT);
        NaniteTier[] nanites = original.getMetadata(NANITE_TIERS);
        if (condensates == null || nanites == null
            || nanites.length != copy.mInputs.length
            || Arrays.asList(nanites)
                .contains(null)) {
            GTNeverReset.LOG
                .warn("skipping incomplete collider assembly metadata for {}", Arrays.toString(copy.mOutputs));
            return null;
        }
        FluidStack[] fluids = new FluidStack[condensates.length];
        for (int i = 0; i < fluids.length; i++) {
            FluidStack input = condensates[i];
            if (input == null || input.getFluid() == null) {
                GTNeverReset.LOG
                    .warn("skipping collider recipe with missing condensate for {}", Arrays.toString(copy.mOutputs));
                return null;
            }
            CondensateType type = CondensateType.getCondensateType(input.getFluid());
            FluidStack source = type == null ? null : type.getSourceFluid();
            if (source == null) {
                GTNeverReset.LOG.warn(
                    "skipping collider recipe with unmapped condensate {}",
                    input.getFluid()
                        .getName());
                return null;
            }
            fluids[i] = source.copy();
            fluids[i].amount = input.amount;
        }

        // GTRecipe.copy() drops metadata. Restore the required tiers without the network-only condensates.
        GTRecipeBuilder builder = GTRecipeBuilder.builder()
            .itemInputsUnified(copy.mInputs, copy.mInputChances)
            .itemOutputs(copy.mOutputs, copy.mOutputChances)
            .fluidInputs(fluids, copy.mFluidInputChances)
            .fluidOutputs(copy.mFluidOutputs, copy.mFluidOutputChances)
            .metadata(NANITE_TIERS, nanites.clone())
            .special(copy.mSpecialItems)
            .specialValue(copy.mSpecialValue)
            .duration(copy.mDuration)
            .eut(copy.mEUt);
        if (copy.mHidden) builder.hidden();
        if (!copy.mCanBeBuffered) builder.noBuffer();
        if (copy.mNeedsEmptyOutput) builder.needsEmptyOutput();
        if (copy.isNBTSensitive) builder.nbtSensitive();
        GTRecipe result;
        if (copy instanceof GTRecipe_WithAlt alternatives) {
            GTRecipe_WithAlt converted = builder.forceOreDictInput()
                .buildWithAlt()
                .orElseThrow();
            converted.mOreDictAlt = alternatives.mOreDictAlt;
            converted.mOreDictIds = alternatives.mOreDictIds;
            result = converted;
        } else {
            result = builder.build()
                .orElseThrow();
        }
        result.owners = copy.owners;
        return result;
    }

    public static final class AccelerationBackend extends RecipeMapBackend {

        public AccelerationBackend(RecipeMapBackendPropertiesBuilder properties) {
            super(properties);
        }

        @Override
        protected boolean filterFindRecipe(GTRecipe recipe, ItemStack[] items, FluidStack[] fluids,
            ItemStack specialSlot, boolean dontCheckStackSizes) {
            if (!super.filterFindRecipe(recipe, items, fluids, specialSlot, dontCheckStackSizes)) return false;
            // Uranium + deuterium is reserved for neptunium, including when GT restores a saved recipe lock.
            if (recipe.mFluidInputs.length == 0 && recipe.mInputs.length == 1
                && recipe.mInputs[0].isItemEqual(Materials.Uranium.getDust(1))) {
                for (FluidStack fluid : fluids) {
                    if (fluid != null && fluid.amount > 0 && fluid.getFluid() == Materials.Deuterium.mGas) return false;
                }
            }
            return true;
        }
    }
}
