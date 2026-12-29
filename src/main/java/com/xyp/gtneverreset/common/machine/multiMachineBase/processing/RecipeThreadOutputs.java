package com.xyp.gtneverreset.common.machine.multiMachineBase.processing;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;

import javax.annotation.Nullable;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.GTNeverReset;

import gregtech.api.interfaces.IOutputBus;
import gregtech.api.interfaces.IOutputBusTransaction;
import gregtech.api.interfaces.IOutputTransaction;
import gregtech.api.metatileentity.implementations.MTEHatchOutput;
import gregtech.api.metatileentity.implementations.MTEHatchOutputBus;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.util.FluidEjectionHelper;
import gregtech.api.util.GTUtility;
import gregtech.api.util.GTUtility.FluidId;
import gregtech.api.util.GTUtility.ItemId;
import gregtech.api.util.ItemEjectionHelper;

/** Compact output ledger: stack objects describe types, while quantities never pass through int or long. */
public final class RecipeThreadOutputs {

    private static final int BLOCKED_RETRY_INTERVAL = 4;
    private static final int BLOCKED_ATTEMPTS_BEFORE_DELAY = 2;
    private static final ItemStack[] NO_ITEMS = new ItemStack[0];
    private static final FluidStack[] NO_FLUIDS = new FluidStack[0];
    private static final BigInteger[] NO_AMOUNTS = new BigInteger[0];
    final ItemStack[] items;
    final FluidStack[] fluids;
    final BigInteger[] itemAmounts;
    final BigInteger[] fluidAmounts;
    private int blockedAttempts;
    private int deliveryRevision;

    public RecipeThreadOutputs(ItemStack[] items, FluidStack[] fluids) {
        this(items, fluids, 1, null);
    }

    public RecipeThreadOutputs(ItemStack[] items, FluidStack[] fluids, int multiplier,
        @Nullable ItemStack unscaledItem) {
        multiplier = Math.max(0, multiplier);
        this.items = items == null || items.length == 0 ? NO_ITEMS : new ItemStack[items.length];
        this.fluids = fluids == null || fluids.length == 0 ? NO_FLUIDS : new FluidStack[fluids.length];
        itemAmounts = this.items.length == 0 ? NO_AMOUNTS : new BigInteger[this.items.length];
        fluidAmounts = this.fluids.length == 0 ? NO_AMOUNTS : new BigInteger[this.fluids.length];
        for (int i = 0; i < this.items.length; i++) {
            this.items[i] = items[i] == null ? null : items[i].copy();
            int scale = unscaledItem != null && items[i] != null && unscaledItem.isItemEqual(items[i]) ? 1 : multiplier;
            itemAmounts[i] = BigInteger.valueOf(items[i] == null ? 0 : (long) Math.max(0, items[i].stackSize) * scale);
            if (this.items[i] != null) this.items[i].stackSize = 1;
        }
        for (int i = 0; i < this.fluids.length; i++) {
            this.fluids[i] = fluids[i] == null ? null : fluids[i].copy();
            fluidAmounts[i] = BigInteger
                .valueOf(fluids[i] == null ? 0 : (long) Math.max(0, fluids[i].amount) * multiplier);
            if (this.fluids[i] != null) this.fluids[i].amount = 1;
        }
    }

    public boolean hasItemOutput(ItemStack stack) {
        for (int i = 0; i < items.length; i++) {
            if (itemAmounts[i].signum() > 0 && matchesItem(items[i], stack)) return true;
        }
        return false;
    }

    public BigInteger getItemAmount(ItemStack stack) {
        BigInteger amount = BigInteger.ZERO;
        for (int i = 0; i < items.length; i++) {
            if (matchesItem(items[i], stack)) amount = amount.add(itemAmounts[i]);
        }
        return amount;
    }

    public static RecipeThreadOutputs scaled(ItemStack[] items, long[] itemAmounts, FluidStack[] fluids,
        long[] fluidAmounts, int multiplier) {
        return scaled(items, itemAmounts, fluids, fluidAmounts, multiplier, 0, 0);
    }

    public static RecipeThreadOutputs scaled(ItemStack[] items, long[] itemAmounts, FluidStack[] fluids,
        long[] fluidAmounts, int multiplier, int itemBonusPercent, int fluidBonusPercent) {
        RecipeThreadOutputs outputs = new RecipeThreadOutputs(items, fluids);
        BigInteger scale = BigInteger.valueOf(multiplier);
        for (int i = 0; i < items.length; i++) {
            if (items[i] != null) outputs.itemAmounts[i] = scaledAmount(itemAmounts[i], scale, itemBonusPercent);
        }
        for (int i = 0; i < fluids.length; i++) {
            if (fluids[i] != null) outputs.fluidAmounts[i] = scaledAmount(fluidAmounts[i], scale, fluidBonusPercent);
        }
        return outputs;
    }

    private static BigInteger scaledAmount(long amount, BigInteger scale, int bonusPercent) {
        if (amount <= 0 || scale.signum() <= 0) return BigInteger.ZERO;
        BigInteger total = BigInteger.valueOf(amount)
            .multiply(scale);
        if (bonusPercent <= 0) return total;
        return total.add(
            total.multiply(BigInteger.valueOf(bonusPercent))
                .divide(BigInteger.valueOf(100)));
    }

    public boolean hasFluidOutput(FluidStack stack) {
        for (int i = 0; i < fluids.length; i++) {
            if (fluids[i] != null && fluidAmounts[i].signum() > 0 && fluids[i].isFluidEqual(stack)) return true;
        }
        return false;
    }

    public BigInteger getFluidAmount(FluidStack stack) {
        BigInteger amount = BigInteger.ZERO;
        for (int i = 0; i < fluids.length; i++) {
            if (fluids[i] != null && fluids[i].isFluidEqual(stack)) amount = amount.add(fluidAmounts[i]);
        }
        return amount;
    }

    private static boolean matchesItem(ItemStack output, ItemStack stack) {
        return output != null && output.isItemEqual(stack) && ItemStack.areItemStackTagsEqual(output, stack);
    }

    private BigInteger largest() {
        BigInteger largest = BigInteger.ZERO;
        for (BigInteger n : itemAmounts) largest = largest.max(n);
        for (BigInteger n : fluidAmounts) largest = largest.max(n);
        return largest;
    }

    /** Enumerate exact amounts without splitting them into int-sized transfer stacks. */
    public void visitOutputs(BiConsumer<ItemId, BigInteger> item, BiConsumer<FluidId, BigInteger> fluid) {
        for (int i = 0; i < items.length; i++)
            if (itemAmounts[i].signum() > 0) item.accept(ItemId.create(items[i]), itemAmounts[i]);
        for (int i = 0; i < fluids.length; i++)
            if (fluidAmounts[i].signum() > 0) fluid.accept(FluidId.create(fluids[i]), fluidAmounts[i]);
    }

    public int deliveryRevision() {
        return deliveryRevision;
    }

    /** Adds detached stacks for callers that require individual int-sized stacks. */
    public void appendDisplayItems(List<ItemStack> itemOutputs) {
        BigInteger stackLimit = BigInteger.valueOf(Integer.MAX_VALUE);
        for (int i = 0; i < items.length; i++) {
            for (BigInteger remaining = itemAmounts[i]; remaining.signum() > 0;) {
                ItemStack stack = items[i].copy();
                stack.stackSize = remaining.min(stackLimit)
                    .intValueExact();
                itemOutputs.add(stack);
                remaining = remaining.subtract(BigInteger.valueOf(stack.stackSize));
            }
        }
    }

    public void appendDisplayFluids(List<FluidStack> fluidOutputs) {
        BigInteger stackLimit = BigInteger.valueOf(Integer.MAX_VALUE);
        for (int i = 0; i < fluids.length; i++) {
            for (BigInteger remaining = fluidAmounts[i]; remaining.signum() > 0;) {
                FluidStack stack = fluids[i].copy();
                stack.amount = remaining.min(stackLimit)
                    .intValueExact();
                fluidOutputs.add(stack);
                remaining = remaining.subtract(BigInteger.valueOf(stack.amount));
            }
        }
    }

    /** Stagger blocked threads. Retry immediately after reload or any progress, including a partial transfer. */
    public boolean isDeliveryDue(long tick, int thread) {
        return blockedAttempts < BLOCKED_ATTEMPTS_BEFORE_DELAY || (tick + thread) % BLOCKED_RETRY_INTERVAL == 0;
    }

    void recordDeliveryAttempt(boolean progressed) {
        blockedAttempts = progressed ? 0 : Math.min(BLOCKED_ATTEMPTS_BEFORE_DELAY, blockedAttempts + 1);
    }

    /**
     * Delivers a bounded slice using native transactions. A blocked fluid output cannot commit only the items.
     * Remaining amounts are reduced only after both output transactions commit, and persist in the task NBT.
     */
    public boolean flush(MTEMultiBlockBase machine) {
        return flush(machine, null);
    }

    public boolean flush(MTEMultiBlockBase machine, @Nullable FluidOutputRouter router) {
        BigInteger largest = largest();
        if (largest.signum() == 0) return true;
        boolean whole = largest.bitLength() <= 31;
        int high = whole ? largest.intValue() : Integer.MAX_VALUE;
        if (router == null && items.length + fluids.length == 1) {
            int delivered = transferSingle(machine, high);
            if (delivered >= 0) {
                recordDeliveryAttempt(delivered > 0);
                if (delivered == 0) return false;
                BigInteger[] amounts = items.length == 1 ? itemAmounts : fluidAmounts;
                boolean complete = whole && delivered == high;
                amounts[0] = complete ? BigInteger.ZERO : largest.subtract(BigInteger.valueOf(delivered));
                deliveryRevision++;
                machine.markDirty();
                return complete;
            }
        } else if (transfer(machine, router, largest, high, true)) {
            recordDeliveryAttempt(true);
            return whole;
        }
        if (high == 1 || !transfer(machine, router, largest, 1, false)) {
            recordDeliveryAttempt(false);
            return false;
        }
        int low = 1;
        high--;
        while (low < high) {
            int middle = (int) (((long) low + high + 1) / 2);
            if (transfer(machine, router, largest, middle, false)) low = middle;
            else high = middle - 1;
        }
        // The largest output necessarily has a remainder because this slice is smaller than the first attempt.
        recordDeliveryAttempt(transfer(machine, router, largest, low, true));
        return false;
    }

    /**
     * Each template represents exactly one item or mB. With one output the GT helper's parallel count is
     * therefore the exact amount staged by its transactions, including GT's configured voiding behavior.
     * A custom bus or hatch may reject a large request but accept a smaller one. In that case discard the
     * failed transaction and return -1 to use the usual search for a fitting slice.
     */
    private int transferSingle(MTEMultiBlockBase machine, int units) {
        if (items.length == 1) {
            var buses = machine.getOutputBusses();
            boolean protect = machine.protectsExcessItem();
            if (items[0].getItem() != null && orderedUnfiltered(buses)) return transferItem(buses, units, protect);
            var helper = new ItemEjectionHelper(buses, protect);
            int delivered = helper.ejectItems(Collections.singletonList(items[0]), units);
            if (delivered != units) {
                for (var bus : buses) if (bus.getClass() != MTEHatchOutputBus.class) return -1;
            }
            if (delivered > 0) helper.commit();
            return delivered;
        }
        var hatches = machine.getOutputHatches();
        var helper = new FluidEjectionHelper(hatches, machine.protectsExcessFluid());
        int delivered = helper.ejectFluids(Collections.singletonList(fluids[0]), units);
        if (delivered != units) {
            for (var hatch : hatches) if (hatch.getClass() != MTEHatchOutput.class) return -1;
        }
        if (delivered > 0) helper.commit();
        return delivered;
    }

    /** A single item needs neither a histogram nor a priority queue when GT's output order already holds. */
    private static boolean orderedUnfiltered(List<IOutputBus> buses) {
        int previous = -1;
        for (int i = 0; i < buses.size(); i++) {
            var type = buses.get(i)
                .getBusType();
            if (type.isFiltered() || type.ordinal() < previous) return false;
            previous = type.ordinal();
        }
        return true;
    }

    private int transferItem(List<IOutputBus> buses, int units, boolean protect) {
        var pending = new IOutputBusTransaction[buses.size()];
        for (int i = 0; i < pending.length; i++) {
            var transaction = buses.get(i)
                .createTransaction();
            if (transaction instanceof IOutputTransaction.IRecipeCheckAware check) check.setRecipeCheck(false);
            if (transaction instanceof IOutputTransaction.IProtectOutputAware aware) aware.setProtectOutput(protect);
            pending[i] = transaction;
        }
        ItemId id = ItemId.create(items[0]);
        ItemStack rest = id.getItemStack(units);
        for (var transaction : pending) {
            while (rest.stackSize > 0) {
                if (!transaction.hasAvailableSpace()) {
                    transaction.complete(id);
                    break;
                }
                int before = rest.stackSize;
                transaction.storePartial(id, rest, 1, 1);
                if (rest.stackSize >= before) break;
            }
            if (rest.stackSize == 0) break;
        }
        if (protect && rest.stackSize > 0) {
            for (var bus : buses) if (bus.getClass() != MTEHatchOutputBus.class) return -1;
            if (rest.stackSize == units) return 0;
        }
        int delivered = protect ? units - rest.stackSize : units;
        for (var transaction : pending) transaction.commit();
        return delivered;
    }

    private static int slice(BigInteger amount, BigInteger largest, int units) {
        if (amount.signum() == 0) return 0;
        if (amount.equals(largest)) return units;
        if (largest.bitLength() <= 31) return (int) Math.max(1L, amount.longValue() * units / largest.longValue());
        return amount.multiply(BigInteger.valueOf(units))
            .divide(largest)
            .max(BigInteger.ONE)
            .intValueExact();
    }

    private boolean transfer(MTEMultiBlockBase machine, @Nullable FluidOutputRouter router, BigInteger largest,
        int units, boolean commit) {
        ItemEjectionHelper itemHelper = items.length == 0 ? null
            : new ItemEjectionHelper(machine.getOutputBusses(), machine.protectsExcessItem());
        FluidEjectionHelper fluidHelper = fluids.length == 0 ? null
            : new FluidEjectionHelper(machine.getOutputHatches(), machine.protectsExcessFluid());
        boolean whole = largest.bitLength() <= 31 && units == largest.intValue();
        int[] itemSlice = commit && !whole && items.length > 0 ? new int[items.length] : null;
        int[] fluidSlice = commit && !whole && fluids.length > 0 ? new int[fluids.length] : null;
        List<FluidStack> routed = router == null ? Collections.emptyList() : new ArrayList<>();
        List<FluidStack> external = router == null ? Collections.emptyList() : new ArrayList<>();
        for (int i = 0; i < items.length; i++) {
            int amount = whole ? itemAmounts[i].intValue() : slice(itemAmounts[i], largest, units);
            if (itemSlice != null) itemSlice[i] = amount;
            if (amount > 0 && itemHelper.ejectItems(Collections.singletonList(items[i]), amount) != amount)
                return false;
        }
        for (int i = 0; i < fluids.length; i++) {
            int amount = whole ? fluidAmounts[i].intValue() : slice(fluidAmounts[i], largest, units);
            if (fluidSlice != null) fluidSlice[i] = amount;
            if (amount == 0) continue;
            if (router != null) {
                FluidStack stack = fluids[i].copy();
                stack.amount = amount;
                (router.routes(stack) ? routed : external).add(stack);
            } else if (fluidHelper.ejectFluids(Collections.singletonList(fluids[i]), amount) != amount) {
                return false;
            }
        }
        if (router != null) {
            if (!routed.isEmpty() && !router.canStore(routed)) return false;
            if (!external.isEmpty() && fluidHelper.ejectFluids(external, 1) != 1) return false;
        }
        if (commit) {
            if (itemHelper != null) itemHelper.commit();
            if (fluidHelper != null) fluidHelper.commit();
            if (router != null && !routed.isEmpty()) router.store(routed);
            if (whole) {
                Arrays.fill(itemAmounts, BigInteger.ZERO);
                Arrays.fill(fluidAmounts, BigInteger.ZERO);
            } else {
                for (int i = 0; i < items.length; i++)
                    itemAmounts[i] = itemAmounts[i].subtract(BigInteger.valueOf(itemSlice[i]));
                for (int i = 0; i < fluids.length; i++)
                    fluidAmounts[i] = fluidAmounts[i].subtract(BigInteger.valueOf(fluidSlice[i]));
            }
            deliveryRevision++;
            machine.markDirty();
        }
        return true;
    }

    public NBTTagCompound save() {
        NBTTagCompound tag = new NBTTagCompound();
        // Legacy readers use getTagList, which returns an empty list for an absent channel.
        NBTTagList itemTags = null;
        for (int i = 0; i < items.length; i++) if (items[i] != null && itemAmounts[i].signum() > 0) {
            if (itemTags == null) itemTags = new NBTTagList();
            NBTTagCompound entry = new NBTTagCompound();
            GTUtility.saveItem(entry, "stack", items[i]);
            entry.setString("amount", amountString(itemAmounts[i]));
            itemTags.appendTag(entry);
        }
        if (itemTags != null) tag.setTag("items", itemTags);
        NBTTagList fluidTags = null;
        for (int i = 0; i < fluids.length; i++) if (fluids[i] != null && fluidAmounts[i].signum() > 0) {
            if (fluidTags == null) fluidTags = new NBTTagList();
            NBTTagCompound entry = fluids[i].writeToNBT(new NBTTagCompound());
            entry.setString("bigAmount", amountString(fluidAmounts[i]));
            fluidTags.appendTag(entry);
        }
        if (fluidTags != null) tag.setTag("fluids", fluidTags);
        return tag;
    }

    private static String amountString(BigInteger amount) {
        return amount.bitLength() <= 63 ? Long.toString(amount.longValue()) : amount.toString();
    }

    public static RecipeThreadOutputs load(NBTTagCompound tag) {
        NBTTagList itemTags = tag.hasKey("items", 9) ? tag.getTagList("items", 10) : null;
        NBTTagList fluidTags = tag.hasKey("fluids", 9) ? tag.getTagList("fluids", 10) : null;
        ItemStack[] items = itemTags == null || itemTags.tagCount() == 0 ? NO_ITEMS
            : new ItemStack[itemTags.tagCount()];
        FluidStack[] fluids = fluidTags == null || fluidTags.tagCount() == 0 ? NO_FLUIDS
            : new FluidStack[fluidTags.tagCount()];
        for (int i = 0; i < items.length; i++) items[i] = GTUtility.loadItem(itemTags.getCompoundTagAt(i), "stack");
        for (int i = 0; i < fluids.length; i++)
            fluids[i] = FluidStack.loadFluidStackFromNBT(fluidTags.getCompoundTagAt(i));
        RecipeThreadOutputs result = new RecipeThreadOutputs(items, fluids);
        for (int i = 0; i < items.length; i++) {
            if (items[i] != null) {
                result.itemAmounts[i] = readAmount(itemTags.getCompoundTagAt(i), "amount", result.itemAmounts[i]);
            }
        }
        for (int i = 0; i < fluids.length; i++) {
            if (fluids[i] != null) {
                result.fluidAmounts[i] = readAmount(fluidTags.getCompoundTagAt(i), "bigAmount", result.fluidAmounts[i]);
            }
        }
        return result;
    }

    private static BigInteger readAmount(NBTTagCompound tag, String key, BigInteger fallback) {
        if (!tag.hasKey(key, 8)) return fallback;
        try {
            String amount = tag.getString(key);
            if (amount.length() < 19) return BigInteger.valueOf(Math.max(0L, Long.parseLong(amount)));
            return new BigInteger(amount).max(BigInteger.ZERO);
        } catch (NumberFormatException invalid) {
            GTNeverReset.LOG.warn("invalid saved recipe thread output amount for {}", key);
            return fallback;
        }
    }

    public interface FluidOutputRouter {

        boolean routes(FluidStack stack);

        boolean canStore(List<FluidStack> stacks);

        void store(List<FluidStack> stacks);
    }
}
