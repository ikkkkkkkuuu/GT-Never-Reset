package com.xyp.gtneverreset.common.recipe.gtneverreset;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;
import gregtech.api.objects.OreDictItemStack;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;
import gtPlusPlus.core.fluids.GTPPFluids;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;

public final class WoodChemicalPlantRecipes {

    private static final int DIRECT_LOG_CIRCUIT = 1;
    private static final int COAL_TAR_CIRCUIT = 8;
    private static final int REPROCESS_CHARCOAL_CIRCUIT_OFFSET = 10;

    private WoodChemicalPlantRecipes() {}

    public static void register() {
        registerDirectLogs();

        FluidStack coalTar = new FluidStack(GTPPFluids.CoalTar, 1);
        GTRecipe coalTarDistillation = findDistillation(coalTar, 0);
        GTRecipe charcoalPyrolysis = findSource(RecipeMaps.pyrolyseRecipes, 8, Materials.Charcoal.getGems(1), coalTar);
        if (coalTarDistillation != null) {
            registerIntermediate(coalTarDistillation);
        }
        if (charcoalPyrolysis != null && coalTarDistillation != null) {
            registerCoalTar(charcoalPyrolysis, coalTarDistillation);
        }

        registerLogRoute(2, 3, Materials.CharcoalByproducts.getGas(1), charcoalPyrolysis, coalTarDistillation);
        registerLogRoute(3, 9, Materials.WoodTar.getFluid(1), charcoalPyrolysis, coalTarDistillation);
        registerLogRoute(4, 7, Materials.WoodVinegar.getFluid(1), charcoalPyrolysis, coalTarDistillation);
        registerLogRoute(5, 5, Materials.WoodGas.getGas(1), charcoalPyrolysis, coalTarDistillation);
        registerLogRoute(
            6,
            20,
            new FluidStack(GTPPFluids.CoalGas, 1),
            charcoalPyrolysis,
            coalTarDistillation,
            Materials.Steam.getGas(1));
        registerLogRoute(7, 11, Materials.OilHeavy.getFluid(1), null, null);
        registerCoalGas();
    }

    private static void registerDirectLogs() {
        GTValues.RA.stdBuilder()
            .itemInputs(new OreDictItemStack("logWood", 16), GTUtility.getIntegratedCircuit(DIRECT_LOG_CIRCUIT))
            .itemOutputs(Materials.AshDark.getDust(4))
            .fluidOutputs(
                Materials.Water.getFluid(400),
                Materials.Methanol.getFluid(240),
                Materials.Benzene.getFluid(175),
                Materials.CarbonMonoxide.getGas(170),
                Materials.Creosote.getFluid(150),
                Materials.Dimethylbenzene.getFluid(120),
                Materials.AceticAcid.getFluid(80),
                Materials.Methane.getGas(60),
                Materials.Acetone.getFluid(40),
                Materials.Phenol.getFluid(35),
                Materials.Toluene.getFluid(35),
                Materials.Ethylene.getGas(10),
                Materials.Hydrogen.getGas(10),
                Materials.MethylAcetate.getFluid(8),
                new FluidStack(GTPPFluids.CoalGas, 8),
                Materials.Ethanol.getFluid(8))
            .duration(200)
            .eut(TierEU.RECIPE_MV)
            .addTo(GTNRRecipeMaps.WOOD_CHEMICAL_PLANT_RECIPES);
    }

    private static void registerLogRoute(int circuit, int nativeCircuit, FluidStack intermediate,
        GTRecipe charcoalPyrolysis, GTRecipe coalTarDistillation, FluidStack... fluids) {
        GTRecipe pyrolysis = findSource(
            RecipeMaps.pyrolyseRecipes,
            nativeCircuit,
            new ItemStack(Blocks.log),
            intermediate,
            fluids);
        boolean producesCoalGas = intermediate.getFluid() == GTPPFluids.CoalGas;
        GTRecipe distillation = producesCoalGas ? null : findDistillation(intermediate, 1);
        if (distillation != null) {
            registerIntermediate(distillation);
        }
        if (pyrolysis == null || (!producesCoalGas && distillation == null)) return;

        Products products = new Products();
        products.process(pyrolysis, 1, 1);
        if (distillation == null) {
            products.addFluids(pyrolysis.mFluidOutputs, 1, 1);
        } else {
            products.distill(distillation, pyrolysis.mFluidOutputs[0].amount);
        }
        int charcoal = charcoalCount(pyrolysis);
        Products reprocessed = charcoal == 0 || charcoalPyrolysis == null || coalTarDistillation == null ? null
            : new Products(products);
        products.addItems(pyrolysis.mOutputs, 1, 1);
        products.register(logRecipe(pyrolysis, circuit));

        if (reprocessed != null) {
            ItemStack[] otherItems = Arrays.stream(pyrolysis.mOutputs)
                .filter(stack -> !GTUtility.areStacksEqual(stack, Materials.Charcoal.getGems(1)))
                .toArray(ItemStack[]::new);
            reprocessed.addItems(otherItems, 1, 1);
            reprocessed.distillCharcoal(charcoalPyrolysis, coalTarDistillation, charcoal);
            reprocessed.register(logRecipe(pyrolysis, circuit + REPROCESS_CHARCOAL_CIRCUIT_OFFSET));
        }
    }

    private static void registerCoalTar(GTRecipe charcoalPyrolysis, GTRecipe coalTarDistillation) {
        GTRecipe logPyrolysis = findSource(
            RecipeMaps.pyrolyseRecipes,
            1,
            new ItemStack(Blocks.log),
            Materials.Creosote.getFluid(1));
        int charcoalCount = logPyrolysis == null ? 0 : charcoalCount(logPyrolysis);
        if (charcoalCount > 0) {
            Products fromLogs = new Products();
            fromLogs.process(logPyrolysis, 1, 1);
            fromLogs.addFluids(logPyrolysis.mFluidOutputs, 1, 1);
            fromLogs.distillCharcoal(charcoalPyrolysis, coalTarDistillation, charcoalCount);
            fromLogs.register(logRecipe(logPyrolysis, COAL_TAR_CIRCUIT));
        }

        ItemStack charcoal = consumedItem(charcoalPyrolysis);
        Products fromCharcoal = new Products();
        fromCharcoal.distillCharcoal(charcoalPyrolysis, coalTarDistillation, charcoal.stackSize);
        fromCharcoal.register(
            GTValues.RA.stdBuilder()
                .itemInputs(charcoal.copy())
                .circuit(COAL_TAR_CIRCUIT));
    }

    private static void registerCoalGas() {
        GTValues.RA.stdBuilder()
            .itemInputs(Materials.Sulfur.getDust(4), GregtechItemList.BrownMetalCatalyst.get(0))
            .fluidInputs(new FluidStack(GTPPFluids.CoalGas, 1_000))
            .fluidOutputs(new FluidStack(GTPPFluids.CarbonDisulfide, 2_000))
            .duration(5 * GTRecipeBuilder.MINUTES)
            .eut(TierEU.RECIPE_LV)
            .addTo(GTNRRecipeMaps.WOOD_CHEMICAL_PLANT_RECIPES);
    }

    private static void registerIntermediate(GTRecipe source) {
        Products products = new Products();
        products.distill(source, source.mFluidInputs[0].amount);
        products.register(
            GTValues.RA.stdBuilder()
                .fluidInputs(source.mFluidInputs[0].copy()));
    }

    private static GTRecipeBuilder logRecipe(GTRecipe source, int circuit) {
        return GTValues.RA.stdBuilder()
            .itemInputs(
                new OreDictItemStack("logWood", consumedItem(source).stackSize),
                GTUtility.getIntegratedCircuit(circuit))
            .fluidInputs(
                Arrays.stream(source.mFluidInputs)
                    .map(FluidStack::copy)
                    .toArray(FluidStack[]::new));
    }

    private static int charcoalCount(GTRecipe source) {
        ItemStack charcoal = Materials.Charcoal.getGems(1);
        return Arrays.stream(source.mOutputs)
            .filter(stack -> GTUtility.areStacksEqual(stack, charcoal))
            .mapToInt(stack -> stack.stackSize)
            .sum();
    }

    private static ItemStack consumedItem(GTRecipe source) {
        return Arrays.stream(source.mInputs)
            .filter(stack -> stack != null && stack.stackSize > 0)
            .findFirst()
            .orElseThrow();
    }

    private static GTRecipe findDistillation(FluidStack fluid, int circuit) {
        return findSource(RecipeMaps.distillationTowerRecipes, circuit, null, null, fluid);
    }

    private static GTRecipe findSource(RecipeMap<?> map, int circuit, ItemStack item, FluidStack output,
        FluidStack... fluids) {
        ItemStack circuitStack = circuit == 0 ? null : GTUtility.getIntegratedCircuit(circuit);
        ItemStack[] inputs = item != null ? new ItemStack[] { item, circuitStack }
            : circuit == 0 ? GTValues.emptyItemStackArray : new ItemStack[] { circuitStack };
        List<GTRecipe> recipes = map.findRecipeQuery()
            .items(inputs)
            .fluids(fluids)
            .dontCheckStackSizes(true)
            .filter(
                recipe -> recipe.mInputs.length == inputs.length && recipe.mFluidInputs.length == fluids.length
                    && (circuitStack == null || Arrays.stream(recipe.mInputs)
                        .anyMatch(stack -> GTUtility.areStacksEqual(stack, circuitStack)))
                    && (item == null || Arrays.stream(recipe.mInputs)
                        .anyMatch(stack -> stack != null && stack.stackSize > 0))
                    && (output == null
                        || (recipe.mFluidOutputs.length == 1 && output.isFluidEqual(recipe.mFluidOutputs[0]))))
            .findAll()
            .limit(2)
            .toList();
        if (recipes.size() == 1) return recipes.get(0);
        GTNeverReset.LOG.warn(
            "expected one wood chemical source in {} for {} with circuit {}, found {}",
            map.unlocalizedName,
            output == null ? Arrays.toString(fluids) : output.getLocalizedName(),
            circuit,
            recipes.size());
        return null;
    }

    private static final class Products {

        private final List<ItemStack> items = new ArrayList<>();
        private final List<FluidStack> fluids = new ArrayList<>();
        private int duration;
        private int eut;

        private Products() {}

        private Products(Products original) {
            addItems(original.items.toArray(ItemStack[]::new), 1, 1);
            addFluids(original.fluids.toArray(FluidStack[]::new), 1, 1);
            duration = original.duration;
            eut = original.eut;
        }

        private void distill(GTRecipe recipe, int amount) {
            int batchSize = recipe.mFluidInputs[0].amount;
            process(recipe, amount, batchSize);
            addItems(recipe.mOutputs, amount, batchSize);
            addFluids(recipe.mFluidOutputs, amount, batchSize);
        }

        private void distillCharcoal(GTRecipe pyrolysis, GTRecipe distillation, int charcoal) {
            int batchSize = consumedItem(pyrolysis).stackSize;
            process(pyrolysis, charcoal, batchSize);
            distill(distillation, pyrolysis.mFluidOutputs[0].amount * charcoal / batchSize);
        }

        private void process(GTRecipe recipe, int amount, int batchSize) {
            duration += (int) ((recipe.mDuration * (long) amount + batchSize - 1) / batchSize);
            eut = Math.max(eut, recipe.mEUt);
        }

        private void addItems(ItemStack[] outputs, int amount, int batchSize) {
            for (ItemStack item : outputs) {
                if (item == null) continue;
                int count = item.stackSize * amount / batchSize;
                if (count > 0) items.add(GTUtility.copyAmount(count, item));
            }
        }

        private void addFluids(FluidStack[] outputs, int amount, int batchSize) {
            for (FluidStack fluid : outputs) {
                if (fluid == null) continue;
                int volume = fluid.amount * amount / batchSize;
                if (volume <= 0) continue;
                FluidStack existing = fluids.stream()
                    .filter(fluid::isFluidEqual)
                    .findFirst()
                    .orElse(null);
                if (existing == null) {
                    fluids.add(new FluidStack(fluid, volume));
                } else {
                    existing.amount += volume;
                }
            }
        }

        private void register(GTRecipeBuilder recipe) {
            recipe.itemOutputs(items.toArray(ItemStack[]::new))
                .fluidOutputs(fluids.toArray(FluidStack[]::new))
                .duration(duration)
                .eut(eut)
                .addTo(GTNRRecipeMaps.WOOD_CHEMICAL_PLANT_RECIPES);
        }
    }
}
