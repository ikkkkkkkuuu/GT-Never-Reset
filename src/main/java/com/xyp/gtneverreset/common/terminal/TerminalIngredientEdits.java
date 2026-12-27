package com.xyp.gtneverreset.common.terminal;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.routing.RoutingItems;

import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;

/** Checks edits to the item types of a processing pattern. Quantities remain editable independently. */
public final class TerminalIngredientEdits {

    private TerminalIngredientEdits() {}

    /** Both items must satisfy the same GT ingredient, including its ore dictionary and NBT rules. */
    public static boolean interchangeable(GTRecipe recipe, ItemStack original, ItemStack replacement) {
        var before = GTOreDictUnificator.getAssociation(original);
        var after = GTOreDictUnificator.getAssociation(replacement);
        for (var input : recipe.getCachedCombinedItemInputs()) {
            if (input.matchesRecipe(before, original) && input.matchesRecipe(after, replacement)) return true;
        }
        return false;
    }

    // AE phantom-slot edits arrive as deltas. Recheck the whole draft against one recipe at encoding time.
    static boolean matches(String name, NBTTagList original, NBTTagList current, NBTTagList outputs,
        boolean keepNonConsumables) {
        if (original.tagCount() != current.tagCount()) return false;
        var map = PatternRecipeMap.resolve(name);
        if (map == null || map.getBackend()
            .doesOverwriteFindRecipe()) return false;
        List<ItemStack> before = new ArrayList<>();
        List<ItemStack> after = new ArrayList<>();
        List<FluidStack> fluids = new ArrayList<>();
        for (int i = 0; i < original.tagCount(); i++) {
            var old = IAEStack.fromNBTGeneric(original.getCompoundTagAt(i));
            if (old instanceof IAEItemStack item) {
                if (!(IAEStack.fromNBTGeneric(current.getCompoundTagAt(i)) instanceof IAEItemStack edited))
                    return false;
                before.add(item.getItemStack());
                after.add(edited.getItemStack());
            } else if (old instanceof IAEFluidStack fluid && original.getCompoundTagAt(i)
                .equals(current.getCompoundTagAt(i))) {
                    fluids.add(fluid.getFluidStack());
                } else return false;
        }
        List<ItemStack> outputItems = new ArrayList<>();
        List<FluidStack> outputFluids = new ArrayList<>();
        for (int i = 0; i < outputs.tagCount(); i++) {
            var output = IAEStack.fromNBTGeneric(outputs.getCompoundTagAt(i));
            if (output instanceof IAEItemStack item) outputItems.add(item.getItemStack());
            else if (output instanceof IAEFluidStack fluid) outputFluids.add(fluid.getFluidStack());
            else return false;
        }
        ItemStack[] edited = after.toArray(ItemStack[]::new);
        FluidStack[] liquids = fluids.toArray(FluidStack[]::new);
        if (map.findRecipeQuery()
            .items(before.toArray(ItemStack[]::new))
            .fluids(liquids)
            .dontCheckStackSizes(true)
            .findAll()
            .anyMatch(
                recipe -> produces(recipe, outputItems, outputFluids) && acceptsEdits(recipe, before, edited, liquids)))
            return true;

        // With the selector disabled, GT still requires the omitted circuit or mold for a lookup. Supply it
        // only to the type check, never to the actual pattern or the machine.
        if (keepNonConsumables || map.getBackend()
            .getProperties().specialSlotSensitive) return false;
        for (var category : map.getBackend()
            .getRecipeCategoryMap()
            .values()) {
            for (GTRecipe recipe : category) {
                if (!recipe.mEnabled || recipe.mFakeRecipe || !produces(recipe, outputItems, outputFluids)) continue;
                var tools = Arrays.stream(recipe.mInputs)
                    .filter(item -> item != null && item.stackSize == 0)
                    .toList();
                if (tools.isEmpty()) continue;
                var supplied = new ArrayList<>(before);
                supplied.addAll(tools);
                if (!recipe.isRecipeInputEqual(false, true, liquids, supplied.toArray(ItemStack[]::new))) continue;
                var changed = new ArrayList<>(after);
                changed.addAll(tools);
                if (acceptsEdits(recipe, before, changed.toArray(ItemStack[]::new), liquids)) return true;
            }
        }
        return false;
    }

    private static boolean acceptsEdits(GTRecipe recipe, List<ItemStack> before, ItemStack[] after,
        FluidStack[] fluids) {
        for (int i = 0; i < before.size(); i++) {
            if (!interchangeable(recipe, before.get(i), after[i])) return false;
        }
        return recipe.isRecipeInputEqual(false, true, fluids, after);
    }

    private static boolean produces(GTRecipe recipe, List<ItemStack> items, List<FluidStack> fluids) {
        for (ItemStack item : items) {
            boolean found = false;
            if (recipe.mOutputs != null) for (ItemStack candidate : recipe.mOutputs) {
                if (RoutingItems.sameItem(candidate, item)) {
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        for (FluidStack fluid : fluids) {
            boolean found = false;
            if (recipe.mFluidOutputs != null) for (FluidStack candidate : recipe.mFluidOutputs) {
                if (fluid.isFluidEqual(candidate)) {
                    found = true;
                    break;
                }
            }
            if (!found) return false;
        }
        return true;
    }
}
