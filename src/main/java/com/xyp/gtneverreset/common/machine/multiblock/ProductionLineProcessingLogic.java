package com.xyp.gtneverreset.common.machine.multiblock;

import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nonnull;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.crafting.line.LineMaterial;
import com.xyp.gtneverreset.common.crafting.line.LinePlan;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadOutputs;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.me.MERecipeFluidStack;
import com.xyp.gtneverreset.common.me.ProductionLinePattern;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.common.tileentities.machines.IDualInputInventoryWithPattern;
import gregtech.common.tileentities.machines.MTEHatchCraftingInputME;

final class ProductionLineProcessingLogic extends RecipeThreadProcessingLogic {

    private final ProductionLineController controller;
    private ICraftingPatternDetails requested;
    private LinePlan selected;
    private int selectedSlot;

    ProductionLineProcessingLogic(ProductionLineController controller) {
        this.controller = controller;
    }

    @Override
    public void prepareRecipe(long power) {
        super.prepareRecipe(power);
        requested = null;
        selected = null;
    }

    @Override
    public boolean tryCachePossibleRecipesFromPattern(IDualInputInventoryWithPattern inventory) {
        requested = inventory instanceof SuperMTEHatchCraftingInputME.PatternSlot<?>slot ? slot.getPatternDetails()
            : inventory instanceof MTEHatchCraftingInputME.PatternSlot<?>slot ? slot.getPatternDetails() : null;
        return true;
    }

    @Nonnull
    @Override
    protected CheckRecipeResult processRecipe() {
        ICraftingPatternDetails pattern = requested;
        requested = null;
        var hardware = controller.hardware();
        Map<LineMaterial, Long> stock = null;
        CheckRecipeResult failure = CheckRecipeResultRegistry.NO_RECIPE;
        for (int i = 0; i < ProductionLineController.SLOTS; i++) {
            int slot = (controller.nextSlot() + i) % ProductionLineController.SLOTS;
            if (!controller.locked(slot)) continue;
            LinePlan plan = controller.plan(slot);
            if (!hardware.accepts(plan) || !ProductionLinePattern.matches(pattern, plan)) continue;
            if (stock == null) stock = stock();
            if (!supplied(plan, stock)) continue;
            if (plan.steps.stream()
                .anyMatch(
                    step -> !step.recipe()
                        .current()))
                continue;
            if (availableVoltage < plan.peak) {
                failure = CheckRecipeResultRegistry.insufficientPower(plan.peak);
                continue;
            }
            var rate = hardware.rate(plan, availableVoltage);
            if (rate == null) {
                failure = CheckRecipeResultRegistry.DURATION_OVERFLOW;
                continue;
            }
            calculatedEut = rate.eut();
            duration = rate.ticks();
            calculatedParallels = 1;
            selected = plan;
            selectedSlot = slot;
            consume(plan);
            return CheckRecipeResultRegistry.SUCCESSFUL;
        }
        return failure;
    }

    private Map<LineMaterial, Long> stock() {
        Map<LineMaterial, Long> result = new HashMap<>();
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (ItemStack item : inputItems) if (item != null && item.stackSize > 0 && seen.add(item))
            result.merge(LineMaterial.of(item), (long) item.stackSize, ProductionLineProcessingLogic::sum);
        for (FluidStack fluid : inputFluids)
            if (fluid != null && MERecipeFluidStack.getAmount(fluid) > 0 && seen.add(fluid)) result
                .merge(LineMaterial.of(fluid), MERecipeFluidStack.getAmount(fluid), ProductionLineProcessingLogic::sum);
        return result;
    }

    private static long sum(long a, long b) {
        return a + Math.min(Long.MAX_VALUE - a, b);
    }

    private static boolean supplied(LinePlan plan, Map<LineMaterial, Long> stock) {
        for (var entry : plan.inputs.entrySet())
            if (stock.getOrDefault(entry.getKey(), 0L) < entry.getValue()) return false;
        for (var entry : plan.reserves.entrySet())
            if (stock.getOrDefault(entry.getKey(), 0L) - plan.inputs.getOrDefault(entry.getKey(), 0L)
                < entry.getValue()) return false;
        return true;
    }

    private void consume(LinePlan plan) {
        Map<LineMaterial, Long> needed = new HashMap<>(plan.inputs);
        for (ItemStack item : inputItems) if (item != null && item.stackSize > 0) {
            LineMaterial key = LineMaterial.of(item);
            long left = needed.getOrDefault(key, 0L);
            if (left <= 0) continue;
            int count = (int) Math.min(left, item.stackSize);
            item.stackSize -= count;
            needed.put(key, left - count);
        }
        for (FluidStack fluid : inputFluids) if (fluid != null) {
            LineMaterial key = LineMaterial.of(fluid);
            long left = needed.getOrDefault(key, 0L);
            if (left <= 0) continue;
            long amount = MERecipeFluidStack.getAmount(fluid);
            long count = Math.min(left, Math.max(0, amount));
            MERecipeFluidStack.setAmount(fluid, amount - count);
            needed.put(key, left - count);
        }
    }

    @Override
    protected int getThreadStation() {
        return selectedSlot;
    }

    @Override
    protected RecipeThreadOutputs createThreadOutputs() {
        controller.started(selectedSlot);
        Map<LineMaterial, Long> result = selected.roll();
        int liquids = (int) result.keySet()
            .stream()
            .filter(LineMaterial::fluid)
            .count();
        ItemStack[] items = new ItemStack[result.size() - liquids];
        FluidStack[] fluids = new FluidStack[liquids];
        long[] itemAmounts = new long[items.length], fluidAmounts = new long[liquids];
        int i = 0, f = 0;
        for (var entry : result.entrySet()) {
            if (entry.getKey()
                .fluid()) {
                fluids[f] = entry.getKey()
                    .fluidStack();
                fluidAmounts[f++] = entry.getValue();
            } else {
                items[i] = entry.getKey()
                    .itemStack();
                itemAmounts[i++] = entry.getValue();
            }
        }
        return RecipeThreadOutputs.scaled(items, itemAmounts, fluids, fluidAmounts, 1);
    }
}
