package com.xyp.gtneverreset.common.machine.multiMachineBase.processing;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.annotation.Nullable;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import gregtech.api.util.GTRecipe;

final class RecipeCandidateOutputs {

    private static final int MAX_OUTPUTS = 512;

    private RecipeCandidateOutputs() {}

    @Nullable
    static Key firstDeclaredOutput(ICraftingPatternDetails pattern) {
        IAEStack<?>[] outputs = pattern.getAEOutputs();
        if (outputs == null) return null;
        for (IAEStack<?> output : outputs) {
            if (output == null || output.getStackSize() <= 0) continue;
            if (output instanceof IAEItemStack item) return key(item.getItemStack());
            if (output instanceof IAEFluidStack fluid) return key(fluid.getFluidStack());
        }
        return null;
    }

    /** Capture identifiers on the server thread. The worker only groups keys and recipe identities. */
    @Nullable
    static List<Output> snapshot(List<GTRecipe> recipes) {
        List<Output> outputs = new ArrayList<>(recipes.size());
        for (GTRecipe recipe : recipes) {
            if (recipe.mOutputs != null) for (ItemStack item : recipe.mOutputs) {
                Key key = key(item);
                if (key != null) outputs.add(new Output(key, recipe));
                if (outputs.size() > MAX_OUTPUTS) return null;
            }
            if (recipe.mFluidOutputs != null) for (FluidStack fluid : recipe.mFluidOutputs) {
                Key key = key(fluid);
                if (key != null) outputs.add(new Output(key, recipe));
                if (outputs.size() > MAX_OUTPUTS) return null;
            }
        }
        return outputs;
    }

    static Map<Key, List<GTRecipe>> group(List<Output> snapshot) {
        Map<Key, List<GTRecipe>> byOutput = new HashMap<>();
        for (Output output : snapshot) {
            List<GTRecipe> recipes = byOutput.computeIfAbsent(output.key, key -> new ArrayList<>());
            if (recipes.isEmpty() || recipes.getLast() != output.recipe) recipes.add(output.recipe);
        }
        byOutput.replaceAll((key, recipes) -> List.copyOf(recipes));
        return byOutput;
    }

    private static Key key(ItemStack item) {
        // ItemStack.isItemEqual compares raw metadata, rather than an item's getDamage override.
        return item == null ? null : new Key(item.getItem(), Items.feather.getDamage(item));
    }

    private static Key key(FluidStack fluid) {
        return fluid == null ? null : new Key(fluid.getFluid(), 0);
    }

    // NBT and all other declared outputs are still checked by CrossRecipeProcessingLogic.
    record Key(Object identity, int metadata) {

        @Override
        public boolean equals(Object other) {
            return other instanceof Key key && identity == key.identity && metadata == key.metadata;
        }

        @Override
        public int hashCode() {
            return 31 * System.identityHashCode(identity) + metadata;
        }
    }

    record Output(Key key, GTRecipe recipe) {}
}
