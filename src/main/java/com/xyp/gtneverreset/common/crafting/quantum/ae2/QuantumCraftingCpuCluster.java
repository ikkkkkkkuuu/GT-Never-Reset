package com.xyp.gtneverreset.common.crafting.quantum.ae2;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraftforge.common.util.Constants;

import org.jetbrains.annotations.Nullable;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.crafting.quantum.api.crafting.IPatternDetails;
import com.xyp.gtneverreset.common.crafting.quantum.crafting.CraftingSeedReservations;
import com.xyp.gtneverreset.common.machine.multiblock.QuantumComputer;
import com.xyp.gtneverreset.common.me.DireCraftingPatternDetails;
import com.xyp.gtneverreset.mixins.late.appliedenergistics2.compact.AccessorTaskProgress;
import com.xyp.gtnrlib.utils.LongMath;

import appeng.api.config.Actionable;
import appeng.api.config.FuzzyMode;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.MachineSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.storage.data.IItemList;
import appeng.api.util.WorldCoord;
import appeng.me.cache.CraftingGridCache;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.tile.crafting.TileCraftingTile;
import appeng.util.item.ItemList;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

/**
 * A {@link CraftingCPUCluster} that is driven by a {@link QuantumComputer} instead of physical crafting tiles.
 * While owned, the core-based accessors (core tile, grid, world, ...) are rerouted to the owner machine so the
 * cluster works without any attached {@link TileCraftingTile}.
 */
public class QuantumCraftingCpuCluster extends CraftingCPUCluster {

    // Native processing mediums accept one craft per push, even with effectively unlimited accelerators.
    public static final int MAX_DISPATCHES_PER_TICK = 1024;

    private static final String NBT_VARIANT_BUDGETS = "gtng:variantBudgets";
    private final VariantBudgets variantBudgets = new VariantBudgets();
    private final VariantBudgets stagedVariantBudgets = new VariantBudgets();
    private boolean seedsDirty;
    @Nullable
    private DispatchSeeds dispatchSeeds;
    private int lastToolInventorySize;
    private long lastOperationTick = Long.MIN_VALUE;
    private boolean removing;

    @Nullable
    private QuantumComputer virtualCPUOwner = null;

    public QuantumCraftingCpuCluster(final WorldCoord min, final WorldCoord max) {
        super(min, max);
    }

    public void setAvailableStorage(final long availableStorage) {
        this.availableStorage = availableStorage;
    }

    public void setAccelerators(final int accelerators) {
        this.accelerator = accelerators;
    }

    @Nullable
    public QuantumComputer getVirtualCPUOwner() {
        return this.virtualCPUOwner;
    }

    public void setVirtualCPUOwner(@Nullable final QuantumComputer virtualCPUOwner) {
        this.virtualCPUOwner = virtualCPUOwner;
        this.machineSrc = new MachineSource(virtualCPUOwner);
    }

    public void markDestroyed() {
        this.isDestroyed = true;
        this.isComplete = true;
    }

    public void readRecoveryInventory(NBTTagList inventoryTag) {
        this.inventory.readInventory(inventoryTag);
        this.isComplete = true;
    }

    public void cancelForRemoval() {
        removing = true;
        try {
            cancel();
        } catch (RuntimeException failure) {
            GTNeverReset.LOG.warn("failed to notify AE of a removed quantum CPU", failure);
        }
        IGrid grid = getGrid();
        if (grid == null) return;
        IStorageGrid storage = grid.getCache(IStorageGrid.class);
        if (storage == null) return;
        List<IAEStack<?>> stacks = new ArrayList<>();
        for (var channel : inventory.getInventoryMap()
            .values()) {
            for (IAEStack<?> stack : channel) if (stack.getStackSize() > 0) stacks.add(stack.copy());
        }
        for (IAEStack<?> stack : stacks) {
            try {
                if (stack instanceof IAEItemStack item) returnInventoryStack(storage.getItemInventory(), item);
                else if (stack instanceof IAEFluidStack fluid) returnInventoryStack(storage.getFluidInventory(), fluid);
            } catch (RuntimeException failure) {
                GTNeverReset.LOG.warn("failed to return a removed quantum CPU's stack to AE storage", failure);
                break;
            }
        }
    }

    @Override
    protected void storeItems() {
        if (!removing) super.storeItems();
    }

    private <T extends IAEStack<T>> void returnInventoryStack(IMEMonitor<T> monitor, T stack) {
        if (monitor == null) return;
        T extracted = inventory.extractItems(stack.copy(), Actionable.MODULATE);
        if (extracted == null) return;
        T remainder = extracted;
        try {
            remainder = monitor.injectItems(extracted.copy(), Actionable.MODULATE, machineSrc);
        } finally {
            if (remainder != null) inventory.injectItems(remainder, Actionable.MODULATE);
        }
    }

    public void setName(String name) {
        this.myName = name;
    }

    /**
     * Promotes this virtual CPU to a real tracked CPU once its first job is accepted. Merged jobs on an already
     * promoted CPU must not trigger the handover again, hence the isVirtualCPU guard.
     */
    @Override
    public ICraftingLink submitJob(final IGrid g, final ICraftingJob job, final BaseActionSource src,
        final ICraftingRequester requestingMachine) {
        final boolean idle = this.tasks.isEmpty() && this.waitingFor.isEmpty();
        final ICraftingLink link;
        try {
            link = super.submitJob(g, job, src, requestingMachine);
            if (link != null) {
                if (idle) this.variantBudgets.clear();
                this.variantBudgets.addAll(this.stagedVariantBudgets);
            }
        } finally {
            this.stagedVariantBudgets.clear();
        }
        if (link != null && this.virtualCPUOwner != null && this.virtualCPUOwner.isVirtualCPU(this)) {
            this.virtualCPUOwner.onVirtualCPUSubmitJob(job.getByteTotal());
        }
        return link;
    }

    public void stageVariantBudget(final ICraftingPatternDetails details, final IAEStack<?> input,
        final List<IAEStack<?>> variants) {
        this.stagedVariantBudgets.add(details, input, variants);
    }

    public void consumeVariantBudget(final ICraftingPatternDetails details, final InventoryCrafting table,
        final List<IAEStack<?>> inputs) {
        this.variantBudgets.consume(details, table, inputs);
    }

    @Override
    public void addCrafting(ICraftingPatternDetails details, long crafts) {
        super.addCrafting(details, crafts);
        this.seedsDirty = true;
    }

    // Build once on a new or merged task set. The remaining counts come from the live CPU, including after reload.
    private void refreshSeeds(CraftingGridCache grid) {
        this.seedsDirty = false;
        this.dispatchSeeds = null;
        if (this.tasks.size() < 2) return;
        var revision = QuantumCraftingCache.revisionOf(grid);
        Map<ICraftingPatternDetails, IPatternDetails> patterns = new Reference2ObjectOpenHashMap<>();
        for (var details : this.tasks.keySet()) {
            var shape = revision.shapeOf(details, grid, getWorld());
            if (shape.isUsable()) patterns.put(details, shape.instanceFor(null));
        }
        var seeds = new CraftingSeedReservations(patterns.values(), pattern -> {
            var task = this.tasks.get(((QuantumPattern) pattern).getDetails());
            return task == null ? 0 : ((AccessorTaskProgress) task).getValue();
        });
        if (seeds.hasCycles()) this.dispatchSeeds = new DispatchSeeds(patterns, revision.getKeys(), seeds);
    }

    private long availableFor(ICraftingPatternDetails details, IAEStack<?> input, long stored) {
        if (this.dispatchSeeds == null || stored <= 0) return stored;
        return Math.max(0, stored - this.dispatchSeeds.reserved(details, input));
    }

    // Falls back to AE2's choice once the budget is used up, so an unforeseen inventory never stalls the job
    @Override
    protected ArrayList<IAEStack<?>> getExtractItems(IAEStack ingredient, ICraftingPatternDetails patternDetails) {
        final boolean substituting = patternDetails.canSubstitute() && ingredient instanceof IAEItemStack;
        final IItemList<IAEStack<?>> budget = substituting ? this.variantBudgets.get(patternDetails, ingredient) : null;
        if (budget != null) {
            final ArrayList<IAEStack<?>> planned = getBudgetedExtractItems(
                (IAEItemStack) ingredient,
                patternDetails,
                budget);
            if (!planned.isEmpty()) return planned;
            // The planned variants are still to be crafted: taking another one now could leave a later input short
            if (VariantBudgets.total(budget) >= ingredient.getStackSize()) return planned;
        }
        if (this.dispatchSeeds != null) {
            if (patternDetails.canSubstitute() && ingredient instanceof IAEItemStack item) {
                return getBudgetedExtractItems(item, patternDetails, null);
            }
            if (this.dispatchSeeds.reserved(patternDetails, ingredient) > 0
                && getBudgetedAvailable(patternDetails, ingredient) < ingredient.getStackSize())
                return new ArrayList<>();
        }
        if (substituting && patternDetails.getClass() == DireCraftingPatternDetails.class) {
            pruneSpentTools((IAEItemStack) ingredient);
        }
        return super.getExtractItems(ingredient, patternDetails);
    }

    private void pruneSpentTools(IAEItemStack ingredient) {
        IItemList<?> list = this.inventory.getInventoryMap()
            .get(ingredient.getStackType());
        if (!(list instanceof ItemList items)) return;
        // Each tool wear value can leave an empty NBT variant. AE checks even those variants against the recipe
        // in findFuzzy. Its normal item iterator removes spent entries from both indexes and retains requests.
        int size = items.size();
        if (size < lastToolInventorySize) lastToolInventorySize = size;
        // Require growth between sweeps, also bounding the amortized scan cost for large inventories.
        if (size - lastToolInventorySize < Math.max(8, size / 64)) return;
        items.forEach(ignored -> {});
        lastToolInventorySize = items.size();
    }

    private ArrayList<IAEStack<?>> getBudgetedExtractItems(final IAEItemStack ingredient,
        final ICraftingPatternDetails details, @Nullable final IItemList<IAEStack<?>> budget) {
        final ArrayList<IAEStack<?>> list = new ArrayList<>();
        long needed = ingredient.getStackSize();
        for (IAEItemStack fuzz : this.inventory.findFuzzy(ingredient, FuzzyMode.IGNORE_ALL)) {
            if (fuzz.getStackSize() <= 0) continue;
            final long allowed = Math.min(
                availableFor(details, fuzz, fuzz.getStackSize()),
                budget == null ? Long.MAX_VALUE : VariantBudgets.left(budget, fuzz));
            // The CPU never splits the input of a processing craft between variants
            if (allowed <= 0 || !details.isCraftable() && allowed < needed) continue;
            if (details.isCraftable() && !isValidForSlot(details, ingredient, fuzz)) continue;
            final IAEItemStack request = fuzz.copy();
            request.setStackSize(details.isCraftable() ? Math.min(needed, allowed) : needed);
            final IAEItemStack available = this.inventory.extractItems(request, Actionable.SIMULATE);
            if (available == null || available.getStackSize() <= 0) continue;
            if (!details.isCraftable()) {
                if (available.getStackSize() == needed) {
                    list.add(available);
                    return list;
                }
                continue;
            }
            list.add(available);
            needed -= available.getStackSize();
            if (needed <= 0) return list;
        }
        return new ArrayList<>();
    }

    private boolean isValidForSlot(final ICraftingPatternDetails details, final IAEItemStack ingredient,
        final IAEItemStack candidate) {
        final IAEStack<?>[] slots = details.getAEInputs();
        for (int slot = 0; slot < slots.length; slot++) {
            if (slots[slot] != null && slots[slot].equals(ingredient)) {
                return details.isValidItemForSlot(slot, candidate, this.getWorld());
            }
        }
        return false;
    }

    public boolean hasVariantBudget(final ICraftingPatternDetails details) {
        return details.canSubstitute() && this.variantBudgets.has(details);
    }

    public boolean hasInputLimits(ICraftingPatternDetails details) {
        return this.dispatchSeeds != null || hasVariantBudget(details);
    }

    public long getBudgetedAvailable(final ICraftingPatternDetails details, final IAEStack<?> input) {
        final IItemList<IAEStack<?>> budget = input instanceof IAEItemStack ? this.variantBudgets.get(details, input)
            : null;
        if (budget == null
            && !(this.dispatchSeeds != null && details.canSubstitute() && input instanceof IAEItemStack)) {
            final IAEStack<?> available = this.inventory.getAvailableItem(
                input.copy()
                    .setStackSize(1));
            return available == null ? 0 : availableFor(details, input, available.getStackSize());
        }
        final IAEItemStack item = (IAEItemStack) input;
        long result = 0;
        for (IAEItemStack fuzz : this.inventory.findFuzzy(item, FuzzyMode.IGNORE_ALL)) {
            if (fuzz.getStackSize() <= 0) continue;
            if (details.isCraftable() && !isValidForSlot(details, item, fuzz)) continue;
            final long usable = Math.min(
                availableFor(details, fuzz, fuzz.getStackSize()),
                budget == null ? Long.MAX_VALUE : VariantBudgets.left(budget, fuzz));
            result = details.isCraftable() ? LongMath.saturatedAdd(result, usable) : Math.max(result, usable);
        }
        return result;
    }

    @Override
    protected void completeJob() {
        super.completeJob();
        if (this.isComplete) {
            this.variantBudgets.clear();
            this.dispatchSeeds = null;
        }
    }

    @Override
    public void writeToNBT(final NBTTagCompound data) {
        super.writeToNBT(data);
        if (!this.variantBudgets.isEmpty()) data.setTag(NBT_VARIANT_BUDGETS, this.variantBudgets.writeToNBT());
    }

    @Override
    public void readFromNBT(final NBTTagCompound data) {
        super.readFromNBT(data);
        this.seedsDirty = true;
        this.dispatchSeeds = null;
        this.variantBudgets.readFromNBT(data.getTagList(NBT_VARIANT_BUDGETS, Constants.NBT.TAG_COMPOUND));
    }

    @Override
    public void cancel() {
        super.cancel();
        this.variantBudgets.clear();
        this.dispatchSeeds = null;
        if (this.virtualCPUOwner == null) return;
        if (isInventoryEmpty()) destroy();
    }

    /**
     * Recreated instead of inherited: the owner has no crafting tiles, so the parent's {@code getCore().isActive()}
     * guard cannot run and the activity check goes through the owner's grid proxy instead.
     */
    @Override
    public void updateCraftingLogic(final IGrid grid, final IEnergyGrid eg, final CraftingGridCache cc) {
        this.lastOperationTick = Long.MIN_VALUE;
        if (this.virtualCPUOwner == null) {
            super.updateCraftingLogic(grid, eg, cc);
            return;
        }

        if (this.myLastLink != null) {
            if (this.myLastLink.isCanceled()) {
                this.myLastLink = null;
                this.cancel();
            }
        }

        if (this.isComplete && !this.virtualCPUOwner.isVirtualCPU(this)) {

            if (isInventoryEmpty()) {
                destroy();
                return;
            }
        }

        if (!this.virtualCPUOwner.isActive()) {
            return;
        }

        if (this.isComplete) {
            if (this.inventory.isEmpty()) {
                return;
            }

            this.storeItems();
            return;
        }

        this.waiting = false;
        if (this.waiting || this.tasks.isEmpty()) // nothing to do here...
        {
            return;
        }

        this.remainingOperations = (int) Math.max(
            0L,
            Math.min(
                MAX_DISPATCHES_PER_TICK,
                (long) this.accelerator + 1L - ((long) this.usedOps[0] + this.usedOps[1] + this.usedOps[2])));
        final int started = this.remainingOperations;
        if (this.seedsDirty) refreshSeeds(cc);

        // Shallow copy tasks so we may remove them after visiting
        this.workableTasks.clear();
        this.workableTasks.putAll(this.tasks);
        this.knownBusyMediums.clear();
        if (this.remainingOperations > 0) {
            do {
                this.somethingChanged = false;
                this.executeCrafting(eg, cc);
            } while (this.somethingChanged && this.remainingOperations > 0);
        }
        this.usedOps[2] = this.usedOps[1];
        this.usedOps[1] = this.usedOps[0];
        this.usedOps[0] = started - this.remainingOperations;
        this.lastOperationTick = getServerTick();

        this.knownBusyMediums.clear();

        if (this.remainingOperations > 0 && !this.somethingChanged) {
            this.waiting = true;
        }
    }

    public int getRecentlyUsedOperations(long serverTick) {
        // GUI synchronization can run before AE updates its CPUs for the current tick.
        return !this.isComplete && !this.isDestroyed
            && this.lastOperationTick >= serverTick - 1
            && this.lastOperationTick <= serverTick ? this.usedOps[0] : 0;
    }

    @Override
    public void destroy() {
        if (this.virtualCPUOwner == null) {
            super.destroy();
            return;
        }
        if (this.isDestroyed) {
            return;
        }
        this.virtualCPUOwner.onCPUDestroyed(this);
        super.destroy();
    }

    @Override
    public boolean isActive() {
        if (this.virtualCPUOwner == null) {
            return super.isActive();
        }
        return this.virtualCPUOwner.isActive();
    }

    @Override
    public IGrid getGrid() {
        if (this.virtualCPUOwner == null) {
            return super.getGrid();
        }
        IGridNode node = this.virtualCPUOwner.getProxy()
            .getNode();
        return node == null ? null : node.getGrid();
    }

    @Override
    protected TileCraftingTile getCore() {
        if (this.virtualCPUOwner == null) {
            return super.getCore();
        }
        return null;
    }

    @Override
    protected World getWorld() {
        if (this.virtualCPUOwner == null) {
            return super.getWorld();
        }
        return this.virtualCPUOwner.getBaseMetaTileEntity()
            .getWorld();
    }

    @Override
    public void markDirty() {
        if (this.virtualCPUOwner == null) {
            super.markDirty();
            return;
        }
        this.virtualCPUOwner.markDirty();
    }

    private boolean isInventoryEmpty() {
        return this.inventory.isEmpty();
    }

    private record DispatchSeeds(Map<ICraftingPatternDetails, IPatternDetails> patterns, StackKeyFactory keys,
        CraftingSeedReservations seeds) {

        long reserved(ICraftingPatternDetails details, IAEStack<?> input) {
            return seeds.reserved(patterns.get(details), keys.of(input));
        }
    }
}
