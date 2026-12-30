package com.xyp.gtneverreset.common.me.wildcard.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

import com.glodblock.github.common.item.ItemFluidDrop;
import com.xyp.gtneverreset.common.me.wildcard.model.io.FluidIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.PrefixIOComponent;
import com.xyp.gtneverreset.common.me.wildcard.model.io.SimpleIOComponent;

import gregtech.api.enums.FluidState;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.common.items.ItemIntegratedCircuit;

public final class WildcardRecipeTemplate {

    private static final int MAX_COMPONENTS = 6;
    private static final FluidState[] FLUID_STATES = { FluidState.MOLTEN, FluidState.LIQUID, FluidState.GAS,
        FluidState.PLASMA };

    private final List<IWildcardIOComponent> inputs;
    private final List<IWildcardIOComponent> outputs;

    private WildcardRecipeTemplate(List<Ingredient> inputs, List<Ingredient> outputs, String material) {
        this.inputs = inputs.stream()
            .map(ingredient -> ingredient.resolve(material))
            .toList();
        this.outputs = outputs.stream()
            .map(ingredient -> ingredient.resolve(material))
            .toList();
    }

    public static WildcardRecipeTemplate create(List<ItemStack> inputs, List<ItemStack> outputs) {
        Map<NBTTagCompound, List<Ingredient>> fluids = new HashMap<>();
        List<Ingredient> in = readIngredients(inputs, true, fluids);
        List<Ingredient> out = readIngredients(outputs, false, fluids);
        matchFluids(fluids);

        // All variables in a pattern share one material. Keep auxiliary ingredients such as cable insulation fixed.
        Set<String> candidates = materials(in);
        Set<String> products = materials(out);
        if (candidates.isEmpty()) candidates.addAll(products);
        else if (!products.isEmpty()) candidates.retainAll(products);
        String material = candidates.size() == 1 ? candidates.iterator()
            .next() : null;
        return new WildcardRecipeTemplate(in, out, material);
    }

    public List<IWildcardIOComponent> getInputs() {
        return inputs;
    }

    public List<IWildcardIOComponent> getOutputs() {
        return outputs;
    }

    private static Set<String> materials(List<Ingredient> ingredients) {
        Set<String> names = new HashSet<>();
        for (Ingredient ingredient : ingredients) {
            if (ingredient.variable != null) names.addAll(ingredient.materials);
        }
        return names;
    }

    private static List<Ingredient> readIngredients(List<ItemStack> stacks, boolean input,
        Map<NBTTagCompound, List<Ingredient>> fluids) {
        if (stacks == null || stacks.isEmpty() || stacks.size() > MAX_COMPONENTS) {
            throw new IllegalArgumentException("A recipe side must contain between one and six components");
        }
        List<Ingredient> ingredients = new ArrayList<>();
        for (ItemStack stack : stacks) {
            if (stack == null || stack.getItem() == null || stack.stackSize < 0 || !input && stack.stackSize == 0) {
                throw new IllegalArgumentException(
                    "Recipe components must have a valid identity and positive quantity");
            }
            Ingredient ingredient = new Ingredient(stack);
            ingredients.add(ingredient);
            if (stack.stackSize == 0 || stack.getItem() instanceof ItemIntegratedCircuit) continue;
            if (stack.getItem() instanceof ItemFluidDrop) {
                FluidStack fluid = ItemFluidDrop.getFluidStack(stack);
                if (fluid != null && sameIdentity(stack, ItemFluidDrop.newStack(fluid))) {
                    fluids.computeIfAbsent(stack.getTagCompound(), key -> new ArrayList<>())
                        .add(ingredient);
                }
            } else ingredient.matchItem();
        }
        return ingredients;
    }

    // AE2FC stores the amount in stackSize. Match all canonical fluid drops in a single registry pass.
    private static void matchFluids(Map<NBTTagCompound, List<Ingredient>> fluids) {
        if (fluids.isEmpty()) return;
        for (String materialName : WildcardMaterials.expandableMaterialNames()) {
            for (FluidState state : FLUID_STATES) {
                ItemStack sample = WildcardMaterials.makeFluidStack(state, materialName, 1);
                if (sample == null) continue;
                List<Ingredient> matches = fluids.get(sample.getTagCompound());
                if (matches == null) continue;
                for (Ingredient ingredient : matches) ingredient.matchFluid(materialName, state);
            }
        }
    }

    private static boolean sameIdentity(ItemStack original, ItemStack recreated) {
        return original != null && recreated != null
            && original.isItemEqual(recreated)
            && ItemStack.areItemStackTagsEqual(original, recreated);
    }

    private static final class Ingredient {

        private final ItemStack stack;
        private final Set<String> materials = new HashSet<>();
        private IWildcardIOComponent variable;

        private Ingredient(ItemStack stack) {
            this.stack = stack.copy();
            this.stack.stackSize = Math.max(1, stack.stackSize);
        }

        private void matchItem() {
            var data = GTOreDictUnificator.getAssociation(stack);
            if (data != null && data.hasValidPrefixMaterialData()
                && WildcardMaterials.isExpandableMaterial(data.mMaterial.mMaterial)
                && matchPrefix(data.mPrefix, data.mMaterial.mMaterial.mName)) return;
            for (int id : OreDictionary.getOreIDs(stack)) {
                String ore = OreDictionary.getOreName(id);
                OrePrefixes prefix = OrePrefixes.getOrePrefix(ore);
                if (prefix != null && matchPrefix(
                    prefix,
                    ore.substring(
                        prefix.name()
                            .length())))
                    return;
            }
        }

        private boolean matchPrefix(OrePrefixes prefix, String name) {
            if (!prefix.isMaterialBased() || name == null || name.isEmpty()) return false;
            Materials gt = WildcardMaterials.findByName(name);
            if (WildcardMaterials.isRealMaterial(gt)) {
                if (!WildcardMaterials.isExpandableMaterial(gt)) return false;
                name = gt.mName;
            }
            PrefixIOComponent candidate = new PrefixIOComponent(prefix, stack.stackSize);
            ItemStack part = candidate.apply(name);
            // Distinct cells can share an ore name while containing different, non-unifiable fluids.
            if (part == null || (!sameIdentity(stack, part)
                && !sameIdentity(GTOreDictUnificator.get(stack), GTOreDictUnificator.get(part)))) return false;
            materials.add(name);
            variable = candidate;
            return true;
        }

        private void matchFluid(String name, FluidState state) {
            if (materials.isEmpty()) variable = new FluidIOComponent(state, stack.stackSize);
            else if (variable instanceof FluidIOComponent fluid && fluid.getState() != state) variable = null;
            materials.add(name);
        }

        private IWildcardIOComponent resolve(String material) {
            return variable != null && materials.contains(material) ? variable
                : new SimpleIOComponent(stack, stack.stackSize);
        }
    }
}
