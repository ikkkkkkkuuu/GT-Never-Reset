package com.xyp.gtneverreset.common.me;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

import com.xyp.gtneverreset.compat.ae2thing.AE2ThingCompat;
import com.xyp.gtnrlib.utils.LongMath;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.helpers.PatternHelper;
import appeng.util.Platform;
import appeng.util.item.AEItemStack;
import appeng.util.item.ItemList;
import gregtech.api.items.MetaGeneratedTool;
import lombok.Getter;

public class DireCraftingPatternDetails implements ICraftingPatternDetails {

    public static final String SERIALIZED_MULTIPLIER = "gtngMatrixMultiplier";

    private final ItemStack pattern;
    private final ICraftingPatternDetails reusableToolRecipe;
    private final IAEItemStack[] inputs;
    private IAEItemStack[] condensedInputs;
    private final long[] baseInputSizes;
    private final IAEItemStack[] outputs;
    private final long[] baseOutputSizes;
    @Getter
    private int multiply = 1;

    public DireCraftingPatternDetails(ItemStack is) {
        pattern = is;
        reusableToolRecipe = null;

        if (is.hasTagCompound()) {
            inputs = new IAEItemStack[81];
            baseInputSizes = new long[inputs.length];
            outputs = new IAEItemStack[1];
            baseOutputSizes = new long[outputs.length];
            var list = new ItemList();
            var tag = is.getTagCompound();
            var in = tag.getTagList("in", Constants.NBT.TAG_COMPOUND);
            for (var i = 0; i < in.tagCount(); i++) {
                var item = fromTagCreateAEItem(in.getCompoundTagAt(i));
                inputs[i] = item;
                if (item != null) {
                    baseInputSizes[i] = item.getStackSize();
                    list.addStorage(item);
                }
            }
            outputs[0] = fromTagCreateAEItem(tag.getCompoundTag("out"));
            if (outputs[0] != null) {
                baseOutputSizes[0] = outputs[0].getStackSize();
            }

            this.condensedInputs = list.toArray(new IAEItemStack[0]);
        } else {
            throw new IllegalArgumentException("No pattern here!");
        }
    }

    public DireCraftingPatternDetails(ICraftingPatternDetails is) {
        pattern = is.getPattern()
            .copy();
        if (pattern.hasTagCompound()) pattern.getTagCompound()
            .removeTag(SERIALIZED_MULTIPLIER);
        inputs = copyStacks(is.getInputs());
        reusableToolRecipe = is.isCraftable() && canReuseTools(inputs) ? is : null;
        baseInputSizes = captureStackSizes(inputs);
        var list = new ItemList();
        for (IAEItemStack ii : inputs) {
            if (ii == null) continue;
            list.addStorage(ii);
        }
        condensedInputs = list.toArray(new IAEItemStack[0]);
        outputs = copyStacks(is.getCondensedOutputs());
        baseOutputSizes = captureStackSizes(outputs);
    }

    public static DireCraftingPatternDetails wrap(ICraftingPatternDetails source) {
        if (!AE2ThingCompat.ownsFluidSubstitution() && FluidSubstitution.hasFluids(source)) {
            return new FluidPattern(source);
        }
        return new DireCraftingPatternDetails(source);
    }

    public void setMultiply(int multiply) {
        this.multiply = Math.max(1, multiply);
        scaleStacks(inputs, baseInputSizes, this.multiply);
        var list = new ItemList();
        for (var i = 0; i < inputs.length; i++) {
            var ii = inputs[i];
            if (ii == null) continue;
            inputs[i] = ii.copy();
            list.addStorage(ii);
        }
        condensedInputs = list.toArray(new IAEItemStack[0]);
        scaleStacks(outputs, baseOutputSizes, this.multiply);
    }

    public static boolean isReusableTool(ItemStack stack) {
        if (stack == null || stack.getItem() == null) return false;
        Item item = stack.getItem();
        return (item instanceof MetaGeneratedTool || stack.isItemStackDamageable())
            && item.hasContainerItem(stack.copy());
    }

    private static boolean canReuseTools(IAEItemStack[] inputs) {
        // AE simulates the crafting remainders in a 3x3 grid, using one item per occupied slot.
        if (inputs.length > 9) return false;
        boolean hasReusableTool = false;
        for (IAEItemStack input : inputs) {
            if (input == null) continue;
            if (input.getStackSize() != 1) return false;
            if (!hasReusableTool) hasReusableTool = isReusableTool(input.getItemStack());
        }
        return hasReusableTool;
    }

    private static IAEItemStack[] copyStacks(IAEItemStack[] stacks) {
        IAEItemStack[] copy = stacks.clone();
        for (var i = 0; i < copy.length; i++) {
            if (copy[i] != null) {
                copy[i] = copy[i].copy();
            }
        }
        return copy;
    }

    private static long[] captureStackSizes(IAEStack<?>[] stacks) {
        long[] sizes = new long[stacks.length];
        for (var i = 0; i < stacks.length; i++) {
            if (stacks[i] != null) {
                sizes[i] = stacks[i].getStackSize();
            }
        }
        return sizes;
    }

    private static void scaleStacks(IAEStack<?>[] stacks, long[] baseSizes, int multiplier) {
        for (int i = 0; i < stacks.length; i++) {
            if (stacks[i] == null) continue;
            long size = baseSizes[i];
            stacks[i].setStackSize(size > 0 ? LongMath.saturatedMultiply(size, multiplier) : size);
        }
    }

    private static AEItemStack fromTagCreateAEItem(final NBTTagCompound i) {
        if (i.hasNoTags()) return null;
        return AEItemStack.create(Platform.loadItemStackFromNBT(i));
    }

    @Override
    public ItemStack getPattern() {
        ItemStack serialized = pattern.copy();
        if (!serialized.hasTagCompound()) serialized.setTagCompound(new NBTTagCompound());
        serialized.getTagCompound()
            .setInteger(SERIALIZED_MULTIPLIER, multiply);
        return serialized;
    }

    /** Stable value equality lets saved CPU tasks find a newly loaded matrix's equivalent pattern. */
    @Override
    public boolean equals(Object other) {
        return other instanceof DireCraftingPatternDetails details && multiply == details.multiply
            && pattern.isItemEqual(details.pattern)
            && ItemStack.areItemStackTagsEqual(pattern, details.pattern);
    }

    /**
     * Uses the same item, metadata and NBT values as {@link #equals(Object)}. AEItemStack hashes include the identity
     * of a weakly cached shared NBT object; recreating that temporary wrapper here changes the hash after collection
     * and strands otherwise valid entries in AE's crafting-provider and CPU-task maps.
     *
     * @return content-based hash independent of AE's shared NBT cache lifetime
     */
    @Override
    public int hashCode() {
        int hash = 31 * Item.getIdFromItem(pattern.getItem()) + pattern.getItemDamage();
        hash = 31 * hash + (pattern.hasTagCompound() ? pattern.getTagCompound()
            .hashCode() : 0);
        return 31 * hash + multiply;
    }

    @Override
    public boolean isValidItemForSlot(int slotIndex, ItemStack itemStack, World world) {
        return isCraftable() && reusableToolRecipe.isValidItemForSlot(slotIndex, itemStack, world);
    }

    @Override
    public boolean isCraftable() {
        return reusableToolRecipe != null && multiply == 1;
    }

    @Override
    public IAEItemStack[] getInputs() {
        return inputs;
    }

    @Override
    public IAEItemStack[] getCondensedInputs() {
        return condensedInputs;
    }

    @Override
    public IAEItemStack[] getCondensedOutputs() {
        return outputs;
    }

    @Override
    public IAEItemStack[] getOutputs() {
        return outputs;
    }

    @Override
    public boolean canSubstitute() {
        return isCraftable() && reusableToolRecipe.canSubstitute();
    }

    @Override
    public boolean canBeSubstitute() {
        return false;
    }

    @Override
    public ItemStack getOutput(InventoryCrafting craftingInv, World world) {
        return isCraftable() ? reusableToolRecipe.getOutput(craftingInv, world) : null;
    }

    @Override
    public int getPriority() {
        return 0;
    }

    @Override
    public void setPriority(int priority) {

    }

    /** Keep the original item grid for recipe checks while the ME network requests the liquid itself. */
    private static final class FluidPattern extends DireCraftingPatternDetails {

        private final IAEStack<?>[] networkInputs;
        private final long[] baseAmounts;
        private final IAEStack<?>[] condensed;
        private final long[] baseCondensedAmounts;

        private FluidPattern(ICraftingPatternDetails source) {
            super(source);
            networkInputs = source.getAEInputs()
                .clone();
            for (int slot = 0; slot < networkInputs.length; slot++) {
                if (networkInputs[slot] != null) networkInputs[slot] = networkInputs[slot].copy();
            }
            baseAmounts = captureStackSizes(networkInputs);
            condensed = PatternHelper.convertToCondensedAEList(networkInputs);
            baseCondensedAmounts = captureStackSizes(condensed);
        }

        @Override
        public void setMultiply(int multiply) {
            super.setMultiply(multiply);
            scaleStacks(networkInputs, baseAmounts, getMultiply());
            scaleStacks(condensed, baseCondensedAmounts, getMultiply());
        }

        @Override
        public IAEStack<?>[] getAEInputs() {
            return networkInputs;
        }

        @Override
        public IAEStack<?>[] getCondensedAEInputs() {
            return condensed;
        }

        @Override
        public boolean isValidItemForSlot(int slot, IAEStack<?> stack, World world) {
            if (slot < 0 || slot >= networkInputs.length) return false;
            if (networkInputs[slot] instanceof IAEFluidStack required) {
                return FluidSubstitution.matches(required, stack);
            }
            return super.isValidItemForSlot(slot, stack, world);
        }
    }
}
