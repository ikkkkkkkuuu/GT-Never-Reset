package com.xyp.gtneverreset.common.recipe.gtneverreset;

import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import javax.annotation.Nullable;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.RecipeMetadataKey;
import gregtech.api.recipe.metadata.SimpleRecipeMetadataKey;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;
import gtPlusPlus.core.fluids.GTPPFluids;

public final class PetrochemicalPlantRecipes {

    public static final RecipeMetadataKey<Step> STEP = SimpleRecipeMetadataKey
        .create(Step.class, "gtnr_petrochemical_step");
    public static final int DIESEL_CIRCUIT = 7;
    public static final int NITRO_FUEL_CIRCUIT = 8;

    private static final RecipeMetadataKey<Selection> SELECTION = SimpleRecipeMetadataKey
        .create(Selection.class, "gtnr_petrochemical_selection");
    private static final List<Materials> CRACKING_FEEDS = List.of(
        Materials.Gas,
        Materials.Naphtha,
        Materials.LightFuel,
        Materials.HeavyFuel,
        Materials.Ethylene,
        Materials.Ethane,
        Materials.Propene,
        Materials.Propane,
        Materials.Butadiene,
        Materials.Butene,
        Materials.Butane);

    private PetrochemicalPlantRecipes() {}

    public static void register() {
        coalTarCracking(1).metadata(STEP, Step.COAL_TAR_CRACKING)
            .addTo(GTNRRecipeMaps.PETROCHEMICAL_PLANT);
        for (Materials oil : List.of(Materials.Oil, Materials.OilLight, Materials.OilMedium, Materials.OilHeavy)) {
            registerStage(
                sourceStage(
                    Step.SEPARATION,
                    RecipeMaps.distillationTowerRecipes,
                    9,
                    Materials.NaphthenicAcid.getFluid(1),
                    oil.getFluid(1)));
        }
        FluidStack gas = Materials.Gas.getGas(1);
        desulfurization(Materials.NaturalGas.getGas(1), gas);
        desulfurization(Materials.SulfuricGas.getGas(1), gas);
        desulfurization(Materials.SulfuricNaphtha.getFluid(1), Materials.Naphtha.getFluid(1));
        desulfurization(Materials.SulfuricLightFuel.getFluid(1), Materials.LightFuel.getFluid(1));
        desulfurization(Materials.SulfuricHeavyFuel.getFluid(1), Materials.HeavyFuel.getFluid(1));

        for (Materials material : CRACKING_FEEDS) {
            FluidStack feed = material.getFluid(1);
            if (feed == null) feed = material.getGas(1);
            for (int severity = 1; severity <= 3; severity++) {
                registerCracking(material, feed, severity, false);
                registerCracking(material, feed, severity, true);
            }
        }

        registerFuel(
            DIESEL_CIRCUIT,
            Materials.Diesel.getFluid(1),
            Materials.LightFuel.getFluid(1),
            Materials.HeavyFuel.getFluid(1));
        registerFuel(
            NITRO_FUEL_CIRCUIT,
            Materials.NitroFuel.getFluid(1),
            Materials.Diesel.getFluid(1),
            Materials.Tetranitromethane.getFluid(1));

        if (ItemList.sOilExtraHeavy != null) {
            registerStage(
                sourceStage(
                    Step.PRETREATMENT,
                    RecipeMaps.distillationTowerRecipes,
                    0,
                    Materials.OilHeavy.getFluid(1),
                    new FluidStack(ItemList.sOilExtraHeavy, 1)));
        }
    }

    public static GTRecipeBuilder coalTarCracking(int batches) {
        return GTValues.RA.stdBuilder()
            .fluidInputs(new FluidStack(GTPPFluids.CoalTar, 200 * batches), Materials.Steam.getGas(200 * batches))
            .fluidOutputs(
                new FluidStack(GTPPFluids.CoalTarOil, 30 * batches),
                Materials.Naphtha.getFluid(15 * batches),
                new FluidStack(GTPPFluids.Ethylbenzene, 20 * batches),
                new FluidStack(GTPPFluids.Anthracene, 5 * batches),
                new FluidStack(GTPPFluids.Kerosene, 60 * batches),
                new FluidStack(GTPPFluids.Naphthalene, 36 * batches))
            .duration(40 * batches)
            .eut(TierEU.RECIPE_EV);
    }

    public static boolean matchesCircuit(GTRecipe recipe, int circuit) {
        Selection selection = recipe.getMetadataOrDefault(SELECTION, null);
        return selection == null || circuit == selection.circuit()
            || selection.automatic() && (circuit == 0 || circuit == DIESEL_CIRCUIT || circuit == NITRO_FUEL_CIRCUIT);
    }

    public static boolean isIntermediate(FluidStack fluid) {
        return Intermediates.FLUIDS.contains(fluid.getFluid());
    }

    private static void desulfurization(FluidStack input, FluidStack output) {
        registerStage(
            sourceStage(
                Step.DESULFURIZATION,
                RecipeMaps.multiblockChemicalReactorRecipes,
                4,
                output,
                input,
                Materials.Hydrogen.getGas(1)));
    }

    private static void registerCracking(Materials material, FluidStack feed, int severity, boolean hydrogen) {
        FluidStack cracked = crackedFluid(material, severity, hydrogen);
        FluidStack reagent = hydrogen ? Materials.Hydrogen.getGas(1) : Materials.Steam.getGas(1);
        GTRecipeBuilder cracking = sourceStage(
            Step.CRACKING,
            RecipeMaps.crackingRecipes,
            severity,
            cracked,
            feed,
            reagent);
        GTRecipeBuilder distillation = sourceStage(
            Step.REDISTILLATION,
            RecipeMaps.distillationTowerRecipes,
            0,
            null,
            cracked);
        if (distillation == null) return;
        registerStage(distillation);
        if (cracking == null) return;

        int circuit = hydrogen ? severity + 3 : severity;
        boolean automatic = !hydrogen
            && (material == Materials.Naphtha && severity == 1 || material == Materials.Gas && severity == 3);
        cracking.metadata(SELECTION, new Selection(circuit, automatic));
        if (!automatic) {
            cracking.circuit(circuit);
            // The fluid-only automatic recipes intentionally overlap the selected steam variants.
            if (!hydrogen && (material == Materials.Naphtha || material == Materials.Gas)) cracking.ignoreCollision();
        }
        registerStage(cracking);
    }

    private static void registerFuel(int circuit, FluidStack output, FluidStack... inputs) {
        GTRecipeBuilder fuel = sourceStage(Step.FUEL, RecipeMaps.multiblockChemicalReactorRecipes, 24, output, inputs);
        if (fuel != null) registerStage(
            fuel.circuit(circuit)
                .metadata(SELECTION, new Selection(circuit, false)));
    }

    private static void registerStage(@Nullable GTRecipeBuilder recipe) {
        if (recipe != null) recipe.addTo(GTNRRecipeMaps.PETROCHEMICAL_PLANT);
    }

    @Nullable
    private static GTRecipeBuilder sourceStage(Step step, RecipeMap<?> pool, int circuit, @Nullable FluidStack output,
        FluidStack... inputs) {
        if (Arrays.stream(inputs)
            .anyMatch(stack -> stack == null)) {
            GTNeverReset.LOG
                .warn("cannot register petrochemical {} from {} with missing fluid inputs", step, pool.unlocalizedName);
            return null;
        }
        ItemStack[] items = circuit == 0 ? GTValues.emptyItemStackArray
            : new ItemStack[] { GTUtility.getIntegratedCircuit(circuit) };
        List<GTRecipe> matches = pool.findRecipeQuery()
            .items(items)
            .fluids(inputs)
            .dontCheckStackSizes(true)
            .filter(
                recipe -> recipe.mEnabled && !recipe.mFakeRecipe
                    && recipe.mInputs.length == items.length
                    && (circuit == 0 || GTUtility.isAnyIntegratedCircuit(recipe.mInputs[0])
                        && recipe.mInputs[0].getItemDamage() == circuit)
                    && recipe.mFluidInputs.length == inputs.length
                    && Arrays.stream(inputs)
                        .allMatch(
                            input -> Arrays.stream(recipe.mFluidInputs)
                                .anyMatch(input::isFluidEqual))
                    && (output == null || Arrays.stream(recipe.mFluidOutputs)
                        .anyMatch(output::isFluidEqual)))
            .findAll()
            .limit(2)
            .toList();
        if (matches.size() != 1) {
            GTNeverReset.LOG.warn(
                "cannot register petrochemical {}: expected one source in {} for {} with circuit {}, found {}",
                step,
                pool.unlocalizedName,
                Arrays.toString(inputs),
                circuit,
                matches.isEmpty() ? "none" : "multiple");
            return null;
        }
        GTRecipe nativeRecipe = matches.get(0)
            .copy();
        return GTValues.RA.stdBuilder()
            .fluidInputs(nativeRecipe.mFluidInputs)
            .fluidOutputs(nativeRecipe.mFluidOutputs)
            .itemOutputs(nativeRecipe.mOutputs)
            .fluidInputChances(
                IntStream.range(0, nativeRecipe.mFluidInputs.length)
                    .map(nativeRecipe::getFluidInputChance)
                    .toArray())
            .fluidOutputChances(
                IntStream.range(0, nativeRecipe.mFluidOutputs.length)
                    .map(nativeRecipe::getFluidOutputChance)
                    .toArray())
            .outputChances(
                IntStream.range(0, nativeRecipe.mOutputs.length)
                    .map(nativeRecipe::getOutputChance)
                    .toArray())
            .specialValue(nativeRecipe.mSpecialValue)
            .duration(nativeRecipe.mDuration)
            .eut(nativeRecipe.mEUt)
            .metadata(STEP, step);
    }

    private static FluidStack crackedFluid(Materials material, int severity, boolean hydrogen) {
        return switch (severity) {
            case 1 -> hydrogen ? material.getLightlyHydroCracked(1) : material.getLightlySteamCracked(1);
            case 2 -> hydrogen ? material.getModeratelyHydroCracked(1) : material.getModeratelySteamCracked(1);
            case 3 -> hydrogen ? material.getSeverelyHydroCracked(1) : material.getSeverelySteamCracked(1);
            default -> throw new IllegalArgumentException("invalid cracking severity: " + severity);
        };
    }

    public enum Step {
        FUEL,
        REDISTILLATION,
        CRACKING,
        COAL_TAR_CRACKING,
        DESULFURIZATION,
        SEPARATION,
        PRETREATMENT
    }

    private record Selection(int circuit, boolean automatic) {}

    private static final class Intermediates {

        private static final Set<Fluid> FLUIDS = createFluids();

        private static Set<Fluid> createFluids() {
            Set<Fluid> fluids = new HashSet<>();
            for (FluidStack stack : List.of(
                Materials.OilHeavy.getFluid(1),
                Materials.SulfuricHeavyFuel.getFluid(1),
                Materials.SulfuricLightFuel.getFluid(1),
                Materials.SulfuricNaphtha.getFluid(1),
                Materials.SulfuricGas.getGas(1),
                Materials.Gas.getGas(1),
                Materials.Naphtha.getFluid(1))) {
                fluids.add(stack.getFluid());
            }
            for (Materials material : CRACKING_FEEDS) {
                for (int severity = 1; severity <= 3; severity++) {
                    FluidStack steamCracked = crackedFluid(material, severity, false);
                    if (steamCracked != null) fluids.add(steamCracked.getFluid());
                    FluidStack hydroCracked = crackedFluid(material, severity, true);
                    if (hydroCracked != null) fluids.add(hydroCracked.getFluid());
                }
            }
            return Set.copyOf(fluids);
        }
    }
}
