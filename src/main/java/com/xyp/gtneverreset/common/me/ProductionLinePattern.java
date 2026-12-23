package com.xyp.gtneverreset.common.me;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.glodblock.github.loader.ItemAndBlockHolder;
import com.glodblock.github.util.FluidPatternDetails;
import com.xyp.gtneverreset.common.crafting.line.LineMaterial;
import com.xyp.gtneverreset.common.crafting.line.LinePlan;
import com.xyp.gtneverreset.compat.ae2fc.FluidDropCompat;

import appeng.api.AEApi;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;

public final class ProductionLinePattern {

    private ProductionLinePattern() {}

    public static boolean write(EntityPlayer player, LinePlan plan) {
        var inventory = player.inventory;
        var blank = AEApi.instance()
            .definitions()
            .materials()
            .blankPattern();
        for (int i = 0; i < inventory.mainInventory.length; i++) {
            ItemStack stack = inventory.mainInventory[i];
            if (stack == null || stack.stackSize <= 0 || !blank.isSameAs(stack)) continue;
            int slot = stack.stackSize == 1 ? i : inventory.getFirstEmptyStack();
            if (slot < 0) return false;
            ItemStack pattern = encode(plan);
            if (pattern == null) return false;
            inventory.decrStackSize(i, 1);
            inventory.setInventorySlotContents(slot, pattern);
            inventory.markDirty();
            return true;
        }
        return false;
    }

    public static ItemStack encode(LinePlan plan) {
        if (plan == null || !plan.executable() || plan.outputs.isEmpty()) return null;
        if (plan.inputs.keySet()
            .stream()
            .anyMatch(LineMaterial::fluid)
            || plan.outputs.keySet()
                .stream()
                .anyMatch(LineMaterial::fluid)) {
            FluidPatternDetails details = new FluidPatternDetails(new ItemStack(ItemAndBlockHolder.PATTERN));
            details.setInputs(stacks(plan.inputs));
            details.setOutputs(stacks(plan.outputs));
            details.setCanBeSubstitute(0);
            return details.writeToStack();
        }
        ItemStack encoded = AEApi.instance()
            .definitions()
            .items()
            .encodedPattern()
            .maybeStack(1)
            .get();
        NBTTagCompound tag = new NBTTagCompound();
        tag.setTag("in", items(plan.inputs));
        tag.setTag("out", items(plan.outputs));
        tag.setBoolean("crafting", false);
        tag.setBoolean("substitute", false);
        encoded.setTagCompound(tag);
        return encoded;
    }

    private static NBTTagList items(Map<LineMaterial, Long> materials) {
        NBTTagList result = new NBTTagList();
        for (var stack : stacks(materials)) {
            NBTTagCompound tag = new NBTTagCompound();
            stack.writeToNBT(tag);
            result.appendTag(tag);
        }
        return result;
    }

    private static IAEStack<?>[] stacks(Map<LineMaterial, Long> materials) {
        IAEStack<?>[] stacks = new IAEStack<?>[materials.size()];
        int i = 0;
        for (var entry : materials.entrySet()) {
            LineMaterial material = entry.getKey();
            IAEStack<?> stack = material.fluid() ? AEFluidStack.create(material.fluidStack())
                : AEItemStack.create(material.itemStack());
            stack.setStackSize(entry.getValue());
            stacks[i++] = stack;
        }
        return stacks;
    }

    public static boolean matches(ICraftingPatternDetails pattern, LinePlan plan) {
        return pattern == null || !pattern.isCraftable() && matches(pattern.getCondensedAEInputs(), plan.inputs)
            && matches(pattern.getCondensedAEOutputs(), plan.outputs);
    }

    private static boolean matches(IAEStack<?>[] stacks, Map<LineMaterial, Long> materials) {
        if (stacks == null || stacks.length != materials.size()) return false;
        Map<LineMaterial, Long> remaining = new HashMap<>(materials);
        for (var stack : stacks) {
            if (stack == null) return false;
            LineMaterial material;
            if (stack instanceof IAEFluidStack fluid) material = LineMaterial.of(fluid.getFluidStack());
            else if (stack instanceof IAEItemStack item) {
                ItemStack stored = item.getItemStack();
                if (FluidDropCompat.isFluidDrop(stored)) {
                    var fluid = FluidDropCompat.getFluidStack(stored);
                    if (fluid == null) return false;
                    material = LineMaterial.of(fluid);
                } else material = LineMaterial.of(stored);
            } else return false;
            if (material == null || !remaining.remove(material, stack.getStackSize())) return false;
        }
        return remaining.isEmpty();
    }
}
