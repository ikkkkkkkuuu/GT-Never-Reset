package com.xyp.gtneverreset.common.me;

import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidContainerRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.IFluidContainerItem;

import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.container.ContainerNull;
import appeng.util.Platform;
import appeng.util.item.AEFluidStack;

public final class FluidSubstitution {

    public static final String KEY = "substituteFluids";

    private FluidSubstitution() {}

    public static boolean enabledByDefault(NBTTagCompound settings) {
        return !settings.hasKey(KEY) || settings.getBoolean(KEY);
    }

    /** Only replace ingredients that return a container. Charge the difference for partial drains. */
    public static IAEFluidStack consumedFluid(IAEItemStack ingredient) {
        if (ingredient == null || ingredient.getStackSize() <= 0) return null;
        ItemStack unit = ingredient.getItemStack();
        unit.stackSize = 1;
        if (!unit.getItem()
            .hasContainerItem(unit)) return null;
        FluidStack filled = contents(unit);
        if (filled == null) return null;
        ItemStack remainder = unit.getItem()
            .getContainerItem(unit.copy());
        if (remainder == null) return null;
        FluidStack left = contents(remainder);
        if (left != null && !filled.isFluidEqual(left)) return null;
        int used = filled.amount - (left == null ? 0 : left.amount);
        if (used <= 0 || ingredient.getStackSize() > Long.MAX_VALUE / used) return null;
        IAEFluidStack result = AEFluidStack.create(filled.copy());
        result.setStackSize(used * ingredient.getStackSize());
        return result;
    }

    private static FluidStack contents(ItemStack stack) {
        FluidStack fluid = FluidContainerRegistry.getFluidForFilledItem(stack);
        if (fluid == null && stack.getItem() instanceof IFluidContainerItem container) {
            fluid = container.getFluid(stack.copy());
        }
        return fluid == null || fluid.getFluid() == null || fluid.amount <= 0 ? null : fluid;
    }

    public static boolean hasFluids(ICraftingPatternDetails pattern) {
        if (pattern == null || !pattern.isCraftable()) return false;
        IAEStack<?>[] inputs = pattern.getAEInputs();
        if (inputs == null || inputs instanceof IAEItemStack[]) return false;
        ItemStack encoded = pattern.getPattern();
        if (encoded == null || !encoded.hasTagCompound()
            || !encoded.getTagCompound()
                .getBoolean(KEY))
            return false;
        for (IAEStack<?> input : inputs) {
            if (input instanceof IAEFluidStack) return true;
        }
        return false;
    }

    public static ItemStack originalContainer(ICraftingPatternDetails pattern, int slot) {
        if (!hasFluids(pattern)) return null;
        return containerAt(pattern, slot);
    }

    private static ItemStack containerAt(ICraftingPatternDetails pattern, int slot) {
        IAEStack<?>[] inputs = pattern.getAEInputs();
        if (slot < 0 || slot >= inputs.length || !(inputs[slot] instanceof IAEFluidStack)) return null;
        IAEItemStack[] items = pattern.getInputs();
        return items != null && slot < items.length && items[slot] != null ? items[slot].getItemStack() : null;
    }

    public static boolean matches(IAEFluidStack expected, IAEStack<?> candidate) {
        return candidate instanceof IAEFluidStack fluid && expected.isSameType(fluid)
            && fluid.getStackSize() >= expected.getStackSize();
    }

    /** Rebuild the original grid for recipe matching only. The CPU's actual payment stays untouched. */
    public static InventoryCrafting restoreContainers(ICraftingPatternDetails pattern, InventoryCrafting table) {
        if (!hasFluids(pattern)) return table;
        if (table == null || table.getSizeInventory() != 9) return null;
        IAEStack<?>[] required = pattern.getAEInputs();
        if (required.length > table.getSizeInventory()) return null;
        InventoryCrafting grid = new InventoryCrafting(new ContainerNull(), 3, 3);
        for (int slot = 0; slot < grid.getSizeInventory(); slot++) {
            ItemStack supplied = table.getStackInSlot(slot);
            if (slot >= required.length || required[slot] == null) {
                if (supplied != null) return null;
                continue;
            }
            if (supplied == null) return null;
            if (required[slot] instanceof IAEFluidStack expected) {
                // A dispatched stack is consumed in full. A larger packet must not silently lose its excess.
                if (supplied.stackSize != 1 || !(Platform.convertStackPacket(supplied) instanceof IAEFluidStack actual)
                    || actual.getStackSize() != expected.getStackSize()
                    || !expected.isSameType(actual)) return null;
                ItemStack container = containerAt(pattern, slot);
                if (container == null) return null;
                grid.setInventorySlotContents(slot, container);
            } else {
                if (supplied.stackSize != required[slot].getStackSize()) return null;
                grid.setInventorySlotContents(slot, supplied.copy());
            }
        }
        return grid;
    }

    /** Remove only the artificial ingredients before the assembler collects its real crafting remainders. */
    public static void clearVirtualContainers(ICraftingPatternDetails pattern, IInventory grid) {
        if (!hasFluids(pattern)) return;
        for (int slot = 0; slot < grid.getSizeInventory(); slot++) {
            ItemStack container = containerAt(pattern, slot);
            if (container != null && ItemStack.areItemStacksEqual(grid.getStackInSlot(slot), container)) {
                grid.setInventorySlotContents(slot, null);
            }
        }
    }
}
