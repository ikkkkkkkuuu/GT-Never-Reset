package com.xyp.gtneverreset.common.machine.orbital;

import java.util.List;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.cleanroommc.modularui.utils.item.ItemStackHandler;
import com.xyp.gtneverreset.loader.ItemLoader;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.implementations.items.IStorageCell;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.storage.ICellInventoryHandler;
import appeng.api.storage.IMEInventoryHandler;
import appeng.api.storage.StorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.items.storage.ItemCreativeStorageCell;
import appeng.items.storage.ItemVoidStorageCell;
import appeng.util.item.AEItemStack;

/** A real, persisted work area. The GT controller slot holds the reusable carrier. */
public final class OrbitalPackingInventory extends ItemStackHandler {

    public static final int MACHINE = 0;
    public static final int DISK = 1;
    public static final int MATERIAL = 2;
    public static final int OUTPUT = MATERIAL + 12;
    private final Runnable changed;

    public OrbitalPackingInventory(Runnable changed) {
        super(OUTPUT + 1);
        this.changed = changed;
    }

    @Override
    protected void onContentsChanged(int slot) {
        changed.run();
    }

    public void save(NBTTagCompound tag) {
        tag.setTag("orbitalBench", serializeNBT());
    }

    public void load(NBTTagCompound tag) {
        if (tag.hasKey("orbitalBench", 10)) deserializeNBT(tag.getCompoundTag("orbitalBench"));
        else setSize(OUTPUT + 1);
    }

    public static boolean itemCell(ItemStack stack) {
        return stack != null && stack.stackSize == 1
            && stack.getItem() instanceof IStorageCell cell
            && !(cell instanceof ItemCreativeStorageCell)
            && !(cell instanceof ItemVoidStorageCell)
            && cell.isStorageCell(stack);
    }

    public Result process(ItemStack carrier, MachinePackage design, boolean unpack) {
        if (getStackInSlot(OUTPUT) != null) return Result.OUTPUT;
        if (!MachinePackage.module(carrier) || MachinePackage.displayOnly(carrier)
            || carrier.stackSize != 1
            || MachinePackage.sealed(carrier) != unpack) return unpack ? Result.NEED_SEALED : Result.NEED_BLANK;
        if (unpack && getStackInSlot(MACHINE) != null) return Result.CLEAR_MACHINE;
        ItemStack machine = unpack ? MachinePackage.controller(carrier) : getStackInSlot(MACHINE);
        if (machine == null || MachinePackage.module(machine) || (!unpack && design == null)) return Result.CONTROLLER;
        int count = unpack ? MachinePackage.quantity(carrier) : machine.stackSize;
        if (count < 1 || count > Math.min(64, machine.getMaxStackSize())) return Result.CONTROLLER;
        List<ItemStack> required = unpack ? MachinePackage.contents(carrier) : design.missing(null);

        // Work only on copies until both the disk and the loose stacks have passed every check.
        var staged = new ItemStackHandler(OUTPUT + 1);
        for (int i = DISK; i < OUTPUT; i++) {
            ItemStack stack = getStackInSlot(i);
            if (stack == null) continue;
            if (i >= MATERIAL && unpack) return Result.CLEAR_MATERIALS;
            staged.setStackInSlot(i, stack.copy());
        }
        ItemStack disk = staged.getStackInSlot(DISK);
        var cell = openCell(disk);
        if (disk != null && cell == null) return Result.DISK;
        var action = new BaseActionSource();
        for (ItemStack block : required) {
            long amount = (long) block.stackSize * count;
            if (!unpack || disk == null) amount = transfer(staged, block, amount, unpack);
            if (amount == 0) continue;
            if (cell == null) return unpack ? Result.SPACE : Result.MATERIALS;
            var request = AEItemStack.create(block)
                .setStackSize(amount);
            if (unpack) {
                var remainder = cell.injectItems(request, Actionable.MODULATE, action);
                if (remainder != null && remainder.getStackSize() > 0) return Result.SPACE;
            } else {
                var extracted = cell.extractItems(request, Actionable.MODULATE, action);
                if (extracted == null || extracted.getStackSize() != amount || !extracted.isSameType(block))
                    return Result.MATERIALS;
            }
        }
        if (!unpack) {
            for (int i = MATERIAL; i < OUTPUT; i++) if (staged.getStackInSlot(i) != null) return Result.MATERIALS;
        }
        if (disk != null) {
            var verified = openCell(disk);
            if (verified == null) return Result.DISK;
            var items = verified.getAvailableItems(
                AEApi.instance()
                    .storage()
                    .createItemList());
            if (!unpack && !items.isEmpty()) return Result.MATERIALS;
            if (unpack) {
                for (ItemStack block : required) {
                    var stored = items.findPrecise(AEItemStack.create(block));
                    if (stored == null || stored.getStackSize() < (long) block.stackSize * count) return Result.SPACE;
                }
            }
        }
        if (unpack) {
            machine.stackSize = count;
            staged.setStackInSlot(MACHINE, machine);
        }
        staged.setStackInSlot(OUTPUT, unpack ? new ItemStack(ItemLoader.sealedMachine) : design.pack(count));
        for (int slot = 0; slot <= OUTPUT; slot++) setStackInSlot(slot, staged.getStackInSlot(slot));
        return Result.OK;
    }

    private static long transfer(ItemStackHandler staged, ItemStack material, long amount, boolean refund) {
        for (int slot = MATERIAL; slot < OUTPUT && amount > 0; slot++) {
            if (refund) {
                if (staged.getStackInSlot(slot) != null) continue;
                ItemStack returned = material.copy();
                returned.stackSize = (int) Math.min(amount, material.getMaxStackSize());
                staged.setStackInSlot(slot, returned);
                amount -= returned.stackSize;
            } else {
                ItemStack stack = staged.getStackInSlot(slot);
                if (stack == null || !MachinePackage.sameType(stack, material)) continue;
                int take = (int) Math.min(amount, stack.stackSize);
                amount -= take;
                stack.stackSize -= take;
                if (stack.stackSize == 0) staged.setStackInSlot(slot, null);
            }
        }
        return amount;
    }

    @SuppressWarnings("unchecked")
    private static IMEInventoryHandler<IAEItemStack> openCell(ItemStack stack) {
        if (!itemCell(stack)) return null;
        IMEInventoryHandler<IAEItemStack> cell = AEApi.instance()
            .registries()
            .cell()
            .getCellInventory(stack, null, StorageChannel.ITEMS);
        if (!(cell instanceof ICellInventoryHandler<?>handler) || handler.isOverflow()) return null;
        return cell;
    }

    public enum Result {
        OK,
        FORM,
        OUTPUT,
        NEED_BLANK,
        NEED_SEALED,
        CONTROLLER,
        CLEAR_MACHINE,
        CLEAR_MATERIALS,
        MATERIALS,
        DISK,
        SPACE,
        INSTALL_FAILED
    }
}
