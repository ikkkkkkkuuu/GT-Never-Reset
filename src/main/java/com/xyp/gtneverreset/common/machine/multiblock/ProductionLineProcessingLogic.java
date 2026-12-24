package com.xyp.gtneverreset.common.machine.multiblock;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

import javax.annotation.Nonnull;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.crafting.line.LineHardware;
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
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.common.misc.WirelessNetworkManager;
import gregtech.common.tileentities.machines.IDualInputInventoryWithPattern;
import gregtech.common.tileentities.machines.MTEHatchCraftingInputME;

final class ProductionLineProcessingLogic extends RecipeThreadProcessingLogic {

    private final ProductionLineController controller;
    private ICraftingPatternDetails requested;
    private LinePlan selected;
    private int selectedSlot;
    private long availableEUt;
    private final int[] occupied = new int[ProductionLineController.SLOTS];
    private boolean encoding;

    ProductionLineProcessingLogic(ProductionLineController controller) {
        this.controller = controller;
    }

    @Override
    public void prepareRecipe(long power) {
        super.prepareRecipe(power);
        requested = null;
        selected = null;
        availableEUt = power;
        Arrays.fill(occupied, 0);
        encoding = false;
        for (var task : controller.getRecipeThreadTasks()) {
            int slot = task.getStation();
            if (slot < 0) encoding = true;
            else if (slot < occupied.length) occupied[slot]++;
        }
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
        if (encoding) return CheckRecipeResultRegistry.NO_RECIPE;
        if (controller.patternToWrite() != null) return startPattern();
        Map<Object, Long> stock = null;
        BigInteger balance = null;
        CheckRecipeResult failure = CheckRecipeResultRegistry.NO_RECIPE;
        for (int i = 0; i < ProductionLineController.SLOTS; i++) {
            int slot = (controller.nextSlot() + i) % ProductionLineController.SLOTS;
            if (!controller.locked(slot) || occupied[slot] >= hardware.threads()) continue;
            LinePlan plan = controller.plan(slot);
            if (!hardware.accepts(plan) || !ProductionLinePattern.matches(pattern, plan)) continue;
            if (stock == null) stock = stock();
            if (!supplied(plan, stock)) continue;
            if (plan.steps.stream()
                .anyMatch(
                    step -> !step.recipe()
                        .current()))
                continue;
            if (hardware.wireless()) {
                if (balance == null) {
                    var owner = controller.getBaseMetaTileEntity()
                        .getOwnerUuid();
                    if (owner == null) {
                        // #tr GT5U.gui.text.recipe_result.gtnr_line_no_wireless_owner
                        // # Wireless power requires an owner. Place the controller as a player.
                        // # zh_CN 无线供电需要绑定机主，请由玩家放置控制器。
                        return SimpleCheckRecipeResult.ofFailure("gtnr_line_no_wireless_owner");
                    }
                    balance = WirelessNetworkManager.getUserEU(owner);
                }
                BigInteger cost = hardware.wirelessCost(plan);
                if (balance.compareTo(cost) < 0) {
                    failure = CheckRecipeResultRegistry.insufficientStartupPower(cost);
                    continue;
                }
            } else if (availableEUt < plan.peak) {
                failure = CheckRecipeResultRegistry.insufficientPower(plan.peak);
                continue;
            }
            long share = hardware.wireless() ? 0 : wiredShare(slot, hardware, stock, pattern);
            var rate = hardware.rate(plan, share);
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

    private long wiredShare(int slot, LineHardware hardware, Map<Object, Long> stock, ICraftingPatternDetails pattern) {
        // A costly plan gets its base EU/t when its turn arrives, before cheaper plans can take another batch.
        long minimum = controller.plan(slot).peak;
        long spare = availableEUt - minimum;
        int free = hardware.threads() - occupied[slot];
        long baseDemand = minimum * free;
        for (int other = 0; other < occupied.length; other++) {
            if (other == slot || !controller.locked(other) || occupied[other] >= hardware.threads()) continue;
            LinePlan plan = controller.plan(other);
            if (!hardware.accepts(plan)) continue;
            baseDemand += plan.peak * (hardware.threads() - occupied[other]);
            if (!supplied(plan, stock) || !ProductionLinePattern.matches(pattern, plan)) continue;
            free += hardware.threads() - occupied[other];
            if (occupied[other] == 0) spare = Math.max(0, spare - plan.peak);
        }
        // Staggered deliveries should still fill every locked line if the grid can cover their base demand.
        if (availableEUt >= baseDemand) spare = Math.min(spare, availableEUt - baseDemand);
        return Math.max(minimum, Math.min(availableEUt / free, minimum + spare));
    }

    private CheckRecipeResult startPattern() {
        for (ItemStack input : inputItems) {
            if (input == null || input.stackSize < 1 || !ProductionLinePattern.isPattern(input)) continue;
            input.stackSize--;
            calculatedEut = 0;
            duration = 100;
            calculatedParallels = 1;
            selectedSlot = -1;
            return CheckRecipeResultRegistry.SUCCESSFUL;
        }
        return CheckRecipeResultRegistry.NO_RECIPE;
    }

    private Map<Object, Long> stock() {
        Map<Object, Long> result = new HashMap<>();
        Set<Object> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (ItemStack item : inputItems) if (item != null && item.stackSize > 0 && seen.add(item)) result.merge(
            LineMaterial.of(item)
                .inputKey(),
            (long) item.stackSize,
            ProductionLineProcessingLogic::sum);
        for (FluidStack fluid : inputFluids)
            if (fluid != null && MERecipeFluidStack.getAmount(fluid) > 0 && seen.add(fluid)) result.merge(
                LineMaterial.of(fluid)
                    .inputKey(),
                MERecipeFluidStack.getAmount(fluid),
                ProductionLineProcessingLogic::sum);
        return result;
    }

    private static long sum(long a, long b) {
        return a + Math.min(Long.MAX_VALUE - a, b);
    }

    private static boolean supplied(LinePlan plan, Map<Object, Long> stock) {
        for (var entry : plan.requiredInputs.entrySet())
            if (stock.getOrDefault(entry.getKey(), 0L) < entry.getValue()) return false;
        return true;
    }

    private void consume(LinePlan plan) {
        Map<Object, Long> needed = new HashMap<>(plan.requiredInputs);
        for (ItemStack item : inputItems) if (item != null && item.stackSize > 0) {
            Object key = LineMaterial.of(item)
                .inputKey();
            long left = needed.getOrDefault(key, 0L);
            if (left <= 0) continue;
            int count = (int) Math.min(left, item.stackSize);
            item.stackSize -= count;
            needed.put(key, left - count);
        }
        for (FluidStack fluid : inputFluids) if (fluid != null) {
            Object key = LineMaterial.of(fluid)
                .inputKey();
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
        if (selectedSlot < 0)
            return new RecipeThreadOutputs(new ItemStack[] { controller.patternToWrite() }, new FluidStack[0]);
        Map<LineMaterial, Long> result = selected.outputs;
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
