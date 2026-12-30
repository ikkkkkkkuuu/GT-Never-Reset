package com.xyp.gtneverreset.common.me.routing.recipe;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.me.CircuitPatternCodec;
import com.xyp.gtneverreset.common.me.FluidSubstitution;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.PatternRecipeOutputs;
import com.xyp.gtneverreset.common.me.routing.RoutingItems;
import com.xyp.gtneverreset.compat.thaumcraft.ArcaneWorkbenchPatterns;
import com.xyp.gtneverreset.utils.enums.PackagedRecipeType;
import com.xyp.gtnrlib.mod.ModList;

import appeng.api.implementations.ICraftingPatternItem;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;

/** Pattern inputs and main output in a form GT recipe lookup understands. */
public final class PatternContents {

    private final List<ItemStack> items = new ArrayList<>();
    private final List<FluidStack> fluids = new ArrayList<>();
    private final List<ItemStack> virtualSetup = new ArrayList<>();
    private final List<ItemStack> itemOutputs = new ArrayList<>();
    private final List<FluidStack> fluidOutputs = new ArrayList<>();
    private final Map<RecipeMap<?>, Boolean> possibleOutputs = new IdentityHashMap<>();
    private final Map<RecipeMap<?>, GTRecipe> unassistedRecipes = new IdentityHashMap<>();
    private final Map<RecipeMap<?>, Boolean> unassistedConflicts = new IdentityHashMap<>();
    private PatternContents withSetup;
    private RecipeMap<?> explicitMap;
    private ItemStack outItem;
    private FluidStack outFluid;
    private boolean craftingPattern;
    private boolean fluidSubstitution;
    private PackagedRecipeType packagedRecipe;
    private boolean validPackagedPattern;

    private PatternContents() {}

    public static PatternContents of(ItemStack pattern, World world) {
        PatternContents pc = new PatternContents();
        if (pattern == null || !(pattern.getItem() instanceof ICraftingPatternItem patternItem) || world == null)
            return pc;
        try {
            pc.packagedRecipe = PackagedRecipeType.fromPattern(pattern);
            ICraftingPatternDetails d = patternItem.getPatternForItem(pattern, world);
            if (d == null) return pc;
            pc.craftingPattern = d.isCraftable();
            if (!pc.craftingPattern) {
                pc.explicitMap = PatternRecipeMap.resolve(PatternRecipeMap.name(pattern));
                int circuit = CircuitPatternCodec.storedCircuit(pattern);
                ItemStack[] molds = CircuitPatternCodec.storedMolds(pattern);
                if (circuit >= 0) pc.virtualSetup.add(GTUtility.getIntegratedCircuit(circuit));
                if (molds != null) for (ItemStack mold : molds) {
                    ItemStack copy = mold.copy();
                    copy.stackSize = 1;
                    pc.virtualSetup.add(copy);
                }
            }
            IAEStack<?>[] inputs = d.getCondensedAEInputs();
            for (IAEStack<?> st : inputs) {
                if (st instanceof IAEItemStack item) pc.items.add(item.getItemStack());
                else if (st instanceof IAEFluidStack fluid) pc.fluids.add(fluid.getFluidStack());
            }
            pc.fluidSubstitution = pc.hasFluidInputs() && FluidSubstitution.hasFluids(d);
            IAEStack<?>[] outs = d.getCondensedAEOutputs();
            if (outs != null) for (IAEStack<?> output : outs) {
                if (output instanceof IAEItemStack item) {
                    ItemStack stack = item.getItemStack();
                    if (pc.itemOutputs.isEmpty() && pc.fluidOutputs.isEmpty()) pc.outItem = stack;
                    pc.itemOutputs.add(stack);
                } else if (output instanceof IAEFluidStack fluid) {
                    FluidStack stack = fluid.getFluidStack();
                    if (pc.itemOutputs.isEmpty() && pc.fluidOutputs.isEmpty()) pc.outFluid = stack;
                    pc.fluidOutputs.add(stack);
                }
            }
            if (pc.packagedRecipe != null && !pc.craftingPattern
                && !pc.isEmpty()
                && pc.itemOutputs.size() == 1
                && pc.fluidOutputs.isEmpty()) {
                pc.validPackagedPattern = switch (pc.packagedRecipe) {
                    case ARCANE_WORKBENCH -> ModList.Thaumcraft.isModLoaded() && PatternRecipeMap.name(pattern) == null
                        && pc.virtualSetup.isEmpty()
                        && ArcaneWorkbenchPatterns.matchesInputs(
                            pattern.getTagCompound()
                                .getTagList(ArcaneWorkbenchPatterns.GRID, 10),
                            inputs);
                    case ASSEMBLY_LINE, CIRCUIT_ASSEMBLY_LINE -> true;
                    default -> pc.virtualSetup.isEmpty() && !pc.items.isEmpty();
                };
            }
        } catch (Throwable t) {
            GTNeverReset.LOG.debug("Cannot decode pattern: {}", t.toString());
        }
        return pc;
    }

    /** The same inputs with another item output: the step before one the pattern skips. */
    public PatternContents withOutputItem(ItemStack output) {
        PatternContents pc = new PatternContents();
        pc.items.addAll(items);
        pc.fluids.addAll(fluids);
        pc.virtualSetup.addAll(virtualSetup);
        pc.outItem = output;
        if (output != null) pc.itemOutputs.add(output);
        return pc;
    }

    public RecipeMap<?> explicitMap() {
        return explicitMap;
    }

    public List<ItemStack> virtualSetup() {
        return List.copyOf(virtualSetup);
    }

    public PatternContents withVirtualSetup() {
        if (virtualSetup.isEmpty()) return this;
        if (withSetup != null) return withSetup;
        PatternContents pc = withOutputItem(outItem);
        pc.explicitMap = explicitMap;
        pc.outFluid = outFluid;
        pc.itemOutputs.clear();
        pc.itemOutputs.addAll(itemOutputs);
        pc.fluidOutputs.addAll(fluidOutputs);
        for (ItemStack tool : virtualSetup) if (!pc.hasItemInput(tool)) pc.items.add(tool);
        withSetup = pc;
        return pc;
    }

    public ItemStack outputItem() {
        return outItem;
    }

    public boolean hasItemInput(ItemStack stack) {
        for (ItemStack have : items) if (have != null && have.isItemEqual(stack)) return true;
        return false;
    }

    /** Crafting (workbench) pattern, run by molecular assemblers. */
    public boolean isCraftingPattern() {
        return craftingPattern;
    }

    public PackagedRecipeType packagedRecipe() {
        return packagedRecipe;
    }

    public boolean requiresPackagedProvider() {
        return packagedRecipe != null && packagedRecipe.requiresPackagedProvider();
    }

    public boolean isValidPackagedPattern() {
        return validPackagedPattern;
    }

    public boolean hasFluidInputs() {
        return !fluids.isEmpty();
    }

    public boolean usesFluidSubstitution() {
        return fluidSubstitution;
    }

    public boolean matchesVanillaSmelting() {
        if (craftingPattern || items.size() != 1
            || itemOutputs.size() != 1
            || !fluids.isEmpty()
            || !fluidOutputs.isEmpty()
            || !virtualSetup.isEmpty()) return false;
        ItemStack input = items.get(0);
        ItemStack output = itemOutputs.get(0);
        ItemStack smelted = FurnaceRecipes.smelting()
            .getSmeltingResult(input);
        return RoutingItems.sameItem(smelted, output) && input.stackSize > 0
            && (long) input.stackSize * smelted.stackSize == output.stackSize;
    }

    /** Nothing to look a recipe up with: no inputs or no output. */
    public boolean isEmpty() {
        return (items.isEmpty() && fluids.isEmpty()) || (outItem == null && outFluid == null);
    }

    /** The same pattern can be scored against many machines in one routing query. */
    public boolean canMake(RecipeMap<?> map) {
        return possibleOutputs.computeIfAbsent(map, m -> {
            try {
                var recipes = m.getAllRecipes();
                if (recipes.isEmpty()) return true;
                for (GTRecipe recipe : recipes) if (producedBy(recipe)) return true;
            } catch (Throwable ignored) {}
            return false;
        });
    }

    /** A recipe in the map made from these inputs (plus machine contents) with the same output, or null. */
    public GTRecipe recipeIn(RecipeMap<?> map, List<ItemStack> held) {
        if (!held.isEmpty()) return findRecipe(map, held);
        if (!unassistedRecipes.containsKey(map)) unassistedRecipes.put(map, findRecipe(map, held));
        return unassistedRecipes.get(map);
    }

    private GTRecipe findRecipe(RecipeMap<?> map, List<ItemStack> held) {
        try {
            return map.findRecipeQuery()
                .items(queryItems(held))
                .fluids(queryFluids())
                .dontCheckStackSizes(true)
                .findAll()
                .filter(this::producedInProportion)
                .findFirst()
                .orElse(null);
        } catch (Throwable t) {
            return null;
        }
    }

    /** These inputs plus machine contents satisfy the inputs for a full batch of a recipe with another output. */
    public boolean startsOtherRecipe(RecipeMap<?> map, List<ItemStack> held) {
        if (!held.isEmpty()) return findOtherRecipe(map, held);
        return unassistedConflicts.computeIfAbsent(map, m -> findOtherRecipe(m, held));
    }

    private boolean findOtherRecipe(RecipeMap<?> map, List<ItemStack> held) {
        try {
            ItemStack[] availableItems = queryItems(held);
            FluidStack[] availableFluids = queryFluids();
            return map.findRecipeQuery()
                .items(availableItems)
                .fluids(availableFluids)
                .findAll()
                // Dynamic recipe backends can return a fallback without checking quantities.
                .anyMatch(r -> !producedBy(r) && r.isRecipeInputEqual(false, availableFluids, availableItems));
        } catch (Throwable t) {
            return false;
        }
    }

    private ItemStack[] queryItems(List<ItemStack> held) {
        ItemStack[] safe = new ItemStack[items.size() + held.size()];
        int slot = 0;
        for (ItemStack stack : items) safe[slot++] = stack.copy();
        for (ItemStack stack : held) safe[slot++] = stack.copy();
        return safe;
    }

    private FluidStack[] queryFluids() {
        return fluids.stream()
            .map(FluidStack::copy)
            .toArray(FluidStack[]::new);
    }

    public boolean producedBy(GTRecipe recipe) {
        if (itemOutputs.isEmpty() && fluidOutputs.isEmpty()) return false;
        for (ItemStack output : itemOutputs) if (itemAmount(recipe.mOutputs, output) <= 0) return false;
        for (FluidStack output : fluidOutputs) if (fluidAmount(recipe.mFluidOutputs, output) <= 0) return false;
        return true;
    }

    /**
     * Same output and the same proportions: the pattern must be k times the recipe (k = pattern output / recipe
     * output), so "1 ingot -> 2 rods" fits the extruder (1 -> 2) but not the lathe (1 -> 1 rod + dust). Inputs
     * the recipe lists differently (ore dictionary variants) are not compared.
     */
    private boolean producedInProportion(GTRecipe r) {
        if (!producedBy(r)) return false;
        if (!usesAllInputs(r)) return false;
        if (r.mOutputChances != null || r.mFluidOutputChances != null) {
            PatternRecipeOutputs outputs = new PatternRecipeOutputs();
            for (ItemStack item : itemOutputs) outputs.add(item, item.stackSize);
            for (FluidStack fluid : fluidOutputs) outputs.add(fluid, fluid.amount);
            return outputs.matches(r, batches -> inputsInProportion(r, batches));
        }
        long k = multiplier(r);
        if (k <= 0) return k == 0; // 0: nothing to compare against, accept
        for (ItemStack output : itemOutputs) {
            if (!scaledAmount(output.stackSize, itemAmount(r.mOutputs, output), k)) return false;
        }
        for (FluidStack output : fluidOutputs) {
            if (!scaledAmount(output.amount, fluidAmount(r.mFluidOutputs, output), k)) return false;
        }
        return inputsInProportion(r, k);
    }

    private boolean inputsInProportion(GTRecipe r, long k) {
        // AE condenses identical items and fluids even when the GT recipe lists them in separate slots.
        ItemStack[] encodedItems = items.toArray(ItemStack[]::new);
        for (ItemStack have : encodedItems) {
            if (have == null) continue;
            long needed = itemAmount(r.mInputs, have, r.isNBTSensitive);
            if (needed > 0 && !scaledAmount(itemAmount(encodedItems, have, r.isNBTSensitive), needed, k)) return false;
        }
        FluidStack[] encodedFluids = fluids.toArray(FluidStack[]::new);
        for (FluidStack have : encodedFluids) {
            if (have == null) continue;
            long needed = fluidAmount(r.mFluidInputs, have);
            if (needed > 0 && !scaledAmount(fluidAmount(encodedFluids, have), needed, k)) return false;
        }
        return true;
    }

    /**
     * Every pattern input is something the recipe takes. EBF "dust + circuit 1" and "dust + circuit 11 + 100 L
     * oganesson" make the same ingot: a machine set to [1] would run the first one and the oganesson from the
     * pattern would pile up in its hatch.
     */
    private boolean usesAllInputs(GTRecipe r) {
        for (FluidStack have : fluids) {
            if (have == null) continue;
            boolean used = false;
            if (r.mFluidInputs != null) {
                for (FluidStack need : r.mFluidInputs) used |= need != null && need.isFluidEqual(have);
            }
            if (!used) return false;
        }
        for (ItemStack have : items) {
            if (have == null) continue;
            boolean used = false;
            if (r.mInputs != null) {
                for (ItemStack need : r.mInputs) {
                    if (need != null && RoutingItems.matches(need, have)) {
                        used = true;
                        break;
                    }
                }
            }
            if (!used) return false;
        }
        return true;
    }

    private long multiplier(GTRecipe recipe) {
        long amount = outItem == null ? outFluid.amount : outItem.stackSize;
        long baseAmount = outItem == null ? fluidAmount(recipe.mFluidOutputs, outFluid)
            : itemAmount(recipe.mOutputs, outItem);
        return baseAmount <= 0 || amount <= 0 ? 0 : amount % baseAmount == 0 ? amount / baseAmount : -1;
    }

    private static boolean scaledAmount(long amount, long recipeAmount, long factor) {
        return amount % factor == 0 && amount / factor == recipeAmount;
    }

    private static long itemAmount(ItemStack[] stacks, ItemStack target) {
        return itemAmount(stacks, target, false);
    }

    private static long itemAmount(ItemStack[] stacks, ItemStack target, boolean matchTags) {
        long amount = 0;
        if (stacks != null) for (ItemStack stack : stacks) {
            if (stack != null && stack.isItemEqual(target)
                && (!matchTags || ItemStack.areItemStackTagsEqual(stack, target))) amount += stack.stackSize;
        }
        return amount;
    }

    private static long fluidAmount(FluidStack[] stacks, FluidStack target) {
        long amount = 0;
        if (stacks != null) for (FluidStack stack : stacks) {
            if (stack != null && stack.isFluidEqual(target)) amount += stack.amount;
        }
        return amount;
    }
}
