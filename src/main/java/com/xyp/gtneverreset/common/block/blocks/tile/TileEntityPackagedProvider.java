package com.xyp.gtneverreset.common.block.blocks.tile;

import static appeng.util.item.AEFluidStackType.FLUID_STACK_TYPE;
import static appeng.util.item.AEItemStackType.ITEM_STACK_TYPE;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.InventoryBasic;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.ForgeDirection;

import com.cleanroommc.modularui.api.IGuiHolder;
import com.cleanroommc.modularui.factory.PosGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.mojang.authlib.GameProfile;
import com.xyp.gtneverreset.api.packaged.PackagedCoreRegistry;
import com.xyp.gtneverreset.api.packaged.PackagedTarget;
import com.xyp.gtneverreset.common.gui.PackagedProviderGui;
import com.xyp.gtneverreset.common.item.items.ItemPackagedCore;
import com.xyp.gtneverreset.common.me.CraftingDispatchDiagnostics;
import com.xyp.gtneverreset.common.me.CraftingDispatchDiagnostics.Reason;
import com.xyp.gtneverreset.common.me.CraftingMachineMonitor;
import com.xyp.gtneverreset.utils.enums.AltarStatus;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.PackagedCraftingLock;
import com.xyp.gtnrlib.mod.ModList;

import appeng.api.implementations.ICraftingPatternItem;
import appeng.api.networking.GridFlags;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.crafting.ICraftingProvider;
import appeng.api.networking.crafting.ICraftingProviderHelper;
import appeng.api.networking.events.MENetworkCraftingPatternChange;
import appeng.api.networking.security.MachineSource;
import appeng.api.storage.data.IAEStackType;
import appeng.api.util.IInterfaceViewable;
import appeng.helpers.ICustomNameObject;
import appeng.me.GridAccessException;
import appeng.me.helpers.AENetworkProxy;
import appeng.util.Platform;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Ingredients reside in the target after acceptance; only actual completed outputs are ever imported.
 * A missing chunk pauses a lane rather than deleting its binding or loading the chunk.
 */
public final class TileEntityPackagedProvider extends TileEntityAENetworkBase
    implements ICraftingProvider, IGuiHolder<PosGuiData>, IInterfaceViewable, ICustomNameObject {

    public static final int PATTERN_ROWS = 80;
    public static final int PATTERN_COLUMNS = 9;
    public static final int PATTERNS = PATTERN_ROWS * PATTERN_COLUMNS;
    public static final int CORE = PATTERNS + 9;
    public static final int MAX_TARGETS = 1024;
    private final ItemStack[] inventory = new ItemStack[CORE + 1];
    private final List<PackagedTarget> targets = new ArrayList<>();
    private final List<PackagedTarget> visibleTargets = Collections.unmodifiableList(targets);
    private final List<Job> jobs = new ArrayList<>();
    private final Map<TargetBlock, List<Job>> jobsByTarget = new HashMap<>();
    private final List<ICraftingPatternDetails> patterns = new ArrayList<>();
    private FakePlayer offlinePlayer;
    private boolean patternsDirty = true;
    private int terminalRows = -1;
    private String customName = "";
    private boolean autoReturn = true;
    private boolean networkEssentia;
    private int essentiaSpeed = 8;
    private String essentiaIdentity = UUID.randomUUID()
        .toString();
    private AltarStatus altarStatus = AltarStatus.Idle;
    private String arcaneMissingAspect = "";
    private int arcaneMissingUnits;
    private int priority;
    private boolean terminalVisible = true;
    private boolean patternOptimization;
    private PackagedCraftingLock craftingLock = PackagedCraftingLock.None;
    private boolean pulseLocked;
    private boolean previousRedstone;
    private ItemStack unlockResult;
    private int cursor;
    private int collectionCursor;
    private long nextDispatch;
    private int failures;
    /** Fractional converted Vis and extraction reservations survive retries and world saves. Units are 0.01 Vis. */
    private final Map<String, Long> arcaneVisCredit = new HashMap<>();
    /** Actual AE essentia reserved for crucible crafts; retained if a storage handler under-delivers. */
    private final Map<String, Long> crucibleEssentiaCredit = new HashMap<>();
    /** Successful synchronous dispatches, bounded to one per target per server tick. */
    private final Map<PackagedTarget, Long> arcaneDispatchTicks = new HashMap<>();
    private static final int[] RETRY = { 1, 2, 3, 4, 5, 8, 10, 20, 40 };

    public boolean getAutoReturn() {
        return autoReturn;
    }

    public boolean getNetworkEssentia() {
        return networkEssentia;
    }

    public int getEssentiaSpeed() {
        return essentiaSpeed;
    }

    public AltarStatus getAltarStatus() {
        return altarStatus;
    }

    public void setAltarStatus(AltarStatus value) {
        altarStatus = value;
    }

    public String getArcaneMissingAspect() {
        return arcaneMissingAspect;
    }

    public void setArcaneMissingAspect(String value) {
        arcaneMissingAspect = value;
    }

    public int getArcaneMissingUnits() {
        return arcaneMissingUnits;
    }

    public void setArcaneMissingUnits(int value) {
        arcaneMissingUnits = value;
    }

    public PackagedCraftingLock getCraftingLock() {
        return craftingLock;
    }

    public Map<String, Long> getArcaneVisCredit() {
        return arcaneVisCredit;
    }

    public Map<String, Long> getCrucibleEssentiaCredit() {
        return crucibleEssentiaCredit;
    }

    public void setAutoReturn(boolean value) {
        if (!isServerSide() || autoReturn == value || !value && !jobs.isEmpty()) return;
        autoReturn = value;
        markDirty();
    }

    public void setTerminalVisible(boolean value) {
        if (!isServerSide()) return;
        terminalVisible = value;
        markDirty();
    }

    @Override
    protected ItemStack getVisualRepresentation() {
        return GTNRItemList.WirelessPackagedPatternProvider.get(1);
    }

    @Override
    public AENetworkProxy getProxy() {
        boolean creating = gridProxy == null;
        AENetworkProxy proxy = super.getProxy();
        if (creating) {
            proxy.setFlags(GridFlags.REQUIRE_CHANNEL);
            proxy.setIdlePowerUsage(10);
        }
        return proxy;
    }

    /** Forge's global fake player cache keys only on profile, so another dimension can own its world. */
    public EntityPlayer getCraftingPlayer() {
        if (!(worldObj instanceof WorldServer world) || ownerName.isEmpty()) return null;
        EntityPlayer owner = getOwnerPlayer();
        if (owner != null) return owner;
        if (offlinePlayer == null || offlinePlayer.worldObj != world
            || !ownerName.equals(offlinePlayer.getCommandSenderName())) {
            UUID id = UUID.nameUUIDFromBytes(("OfflinePlayer:" + ownerName).getBytes(StandardCharsets.UTF_8));
            offlinePlayer = new FakePlayer(world, new GameProfile(id, ownerName));
            offlinePlayer.dimension = world.provider.dimensionId;
        }
        return offlinePlayer;
    }

    public boolean bind(PackagedTarget target) {
        if (!isServerSide() || target == null
            || target.dimension != worldObj.provider.dimensionId
            || target.resolve(worldObj) == null
            || target.resolve(worldObj) == this
            || targets.size() >= MAX_TARGETS) return false;
        for (PackagedTarget existing : targets) if (existing.sameBlock(target)) return false;
        targets.add(target);
        worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
        nextDispatch = 0;
        getProxy().setIdlePowerUsage(10 + targets.size());
        markDirty();
        return true;
    }

    public boolean removeTarget(int index) {
        if (!isServerSide() || index < 0 || index >= targets.size()) return false;
        PackagedTarget target = targets.get(index);
        if (busy(target)) return false;
        targets.remove(index);
        arcaneDispatchTicks.remove(target);
        worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
        getProxy().setIdlePowerUsage(10 + targets.size());
        markDirty();
        return true;
    }

    public int queuedJobs() {
        return jobs.size();
    }

    /** Read-only live binding view for the connector overlay; never resolves or loads target chunks. */
    public List<PackagedTarget> connections() {
        return visibleTargets;
    }

    /** Sends only overlay coordinates to chunk watchers, never inventories, jobs or AE proxy state. */
    @Override
    public Packet getDescriptionPacket() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("CustomName", customName);
        NBTTagList connections = new NBTTagList();
        for (PackagedTarget target : targets) connections.appendTag(target.write());
        tag.setTag("WirelessConnections", connections);
        return new S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 0, tag);
    }

    /** Applies the bounded server snapshot without invoking persistent/server-side NBT restoration. */
    @Override
    public void onDataPacket(NetworkManager network, S35PacketUpdateTileEntity packet) {
        if (worldObj == null || !worldObj.isRemote) return;
        customName = packet.func_148857_g()
            .getString("CustomName");
        NBTTagList connections = packet.func_148857_g()
            .getTagList("WirelessConnections", 10);
        targets.clear();
        for (int i = 0; i < Math.min(connections.tagCount(), MAX_TARGETS); i++) {
            PackagedTarget target = PackagedTarget.read(connections.getCompoundTagAt(i));
            if (target != null && target.dimension == worldObj.provider.dimensionId) targets.add(target);
        }
    }

    /** Stable identity prevents a replacement block at the same coordinates from paying for an old altar job. */
    public String essentiaIdentity() {
        return essentiaIdentity;
    }

    /** Whether the installed core supports the infusion-only source and speed controls. */
    public boolean hasInfusionCore() {
        return inventory[CORE] != null && inventory[CORE].getItem() instanceof ItemPackagedCore core
            && "thaumcraft_infusion".equals(core.adapterId);
    }

    /** Changes the source only with an idle infusion core; retains the stored setting when swapping cores. */
    public boolean setNetworkEssentia(boolean enabled) {
        if (!isServerSide() || !hasInfusionCore() || !jobs.isEmpty()) return false;
        if (enabled && !ModList.ThaumicEnergistics.isModLoaded()) return false;
        networkEssentia = enabled;
        markDirty();
        return true;
    }

    /** Bounded per-cycle source throughput; changing an active transaction's rate is intentionally disallowed. */
    public boolean cycleEssentiaSpeed() {
        if (!isServerSide() || !hasInfusionCore() || !jobs.isEmpty()) return false;
        essentiaSpeed = essentiaSpeed >= 32 ? 1 : essentiaSpeed * 2;
        markDirty();
        return true;
    }

    public boolean busy(PackagedTarget target) {
        return target != null && jobsByTarget.containsKey(new TargetBlock(target));
    }

    private Job recordJob(PackagedTarget target, String core, ItemStack expected, ItemStack pattern) {
        List<Job> lane = jobsByTarget.computeIfAbsent(new TargetBlock(target), ignored -> new ArrayList<>());
        // Jobs own their snapshots. Consecutive prefetches on a lane normally use the same encoded pattern.
        Job previous = lane.isEmpty() ? null : lane.get(lane.size() - 1);
        ItemStack snapshot = null;
        if (pattern != null) {
            snapshot = previous != null && previous.core.equals(core)
                && ItemStack.areItemStacksEqual(previous.pattern, pattern) ? previous.pattern : pattern.copy();
        }
        Job job = new Job(target, core, expected, snapshot);
        jobs.add(job);
        lane.add(job);
        return job;
    }

    private void removeJob(int index) {
        Job job = jobs.remove(index);
        TargetBlock key = new TargetBlock(job.target);
        List<Job> lane = jobsByTarget.get(key);
        lane.remove(job);
        if (lane.isEmpty()) jobsByTarget.remove(key);
    }

    /**
     * Allows bounded prefetch only for the exact same encoded recipe and core. Legacy receipts lack a pattern
     * snapshot and must finish before prefetch resumes. The adapter still checks every real inventory atomically.
     */
    public boolean canQueue(PackagedTarget target, PackagedCoreRegistry.Adapter adapter, ItemStack pattern) {
        if (target == null) return false;
        List<Job> lane = jobsByTarget.get(new TargetBlock(target));
        if (lane == null) return adapter.maxInFlight() > 0;
        if (lane.size() >= adapter.maxInFlight()) return false;
        ItemStack verified = null;
        for (Job job : lane) {
            if (PackagedCoreRegistry.entries()
                .get(job.core) != adapter || job.pattern == null) return false;
            if (job.pattern != verified && !sameItem(job.pattern, pattern)) return false;
            verified = job.pattern;
        }
        return true;
    }

    /**
     * Explicitly interrupts a loaded lane through its adapter, then releases all of its prefetched receipts.
     * Does not fabricate refunds or remove buffered materials. Non-machine adapters retain stopped-job recovery.
     * The user must cancel the corresponding unfinished AE CPU request separately.
     * 
     * @param index current target row on the server
     * @return whether an interrupted receipt was removed
     */
    public boolean releaseInterrupted(int index) {
        if (!isServerSide() || index < 0 || index >= targets.size()) return false;
        PackagedTarget target = targets.get(index);
        if (!worldObj.getChunkProvider()
            .chunkExists(target.x >> 4, target.z >> 4)) return false;
        TargetBlock key = new TargetBlock(target);
        List<Job> lane = jobsByTarget.get(key);
        if (lane == null) return false;
        Job job = lane.get(0);
        var adapter = PackagedCoreRegistry.entries()
            .get(job.core);
        if (adapter == null || lane.stream()
            .anyMatch(other -> !other.core.equals(job.core))) return false;
        if (!adapter.interrupt(this, target.resolve(worldObj), job.expected)) return false;
        jobs.removeIf(other -> other.target.sameBlock(target));
        jobsByTarget.remove(key);
        nextDispatch = 0;
        failures = 0;
        resetCraftingLock();
        if (jobs.isEmpty()) altarStatus = AltarStatus.Idle;
        markDirty();
        return true;
    }

    /**
     * Changes the user setting and drops the previous waiting condition, while keeping every accepted altar job.
     * 
     * @param mode one of the five upstream lock modes
     */
    public void setCraftingLock(PackagedCraftingLock mode) {
        craftingLock = mode;
        resetCraftingLock();
    }

    /** Resets the waiting condition, as the upstream lock-reason button does; never cancels altar jobs. */
    public void resetCraftingLock() {
        pulseLocked = false;
        unlockResult = null;
        markDirty();
    }

    public boolean craftingLocked() {
        boolean powered = worldObj != null && worldObj.isBlockIndirectlyGettingPowered(xCoord, yCoord, zCoord);
        return switch (craftingLock) {
            case None -> false;
            case High -> powered;
            case Low -> !powered;
            case Pulse -> pulseLocked;
            case Result -> unlockResult != null;
        };
    }

    /** Samples an edge, not a sustained signal; keeping this state in NBT prevents reloads from inventing pulses. */
    void updateCraftingLockPower() {
        if (craftingLock != PackagedCraftingLock.Pulse) return;
        boolean powered = worldObj.isBlockIndirectlyGettingPowered(xCoord, yCoord, zCoord);
        if (powered && !previousRedstone && pulseLocked) resetCraftingLock();
        if (powered != previousRedstone && pulseLocked) markDirty();
        previousRedstone = powered;
    }

    @Override
    public void updateEntity() {
        super.updateEntity();
        if (!isServerSide()) return;
        updateCraftingLockPower();
        if (patternsDirty) {
            try {
                getProxy().getGrid()
                    .postEvent(new MENetworkCraftingPatternChange(this, getProxy().getNode()));
                patternsDirty = false;
            } catch (GridAccessException ignored) {}
        }
        var adapter = PackagedCoreRegistry.get(inventory[CORE]);
        boolean fast = adapter != null
            && (adapter.returnsImmediately() || adapter.maxInFlight() > 1 && !jobs.isEmpty());
        if ((fast || worldObj.getTotalWorldTime() % 20 == 0) && getProxy().isActive()) {
            int blocked = flushReturns(0);
            if (autoReturn && !jobs.isEmpty()) collectCompleted();
            // The second pass also lets rate-limited storage accept more of a partial return.
            if (blocked != -1) flushReturns(blocked);
        }
    }

    @Override
    public void provideCrafting(ICraftingProviderHelper helper) {
        patterns.clear();
        if (PackagedCoreRegistry.get(inventory[CORE]) == null) return;
        for (int slot = 0; slot < PATTERNS; slot++) {
            ItemStack stack = inventory[slot];
            if (stack == null || !(stack.getItem() instanceof ICraftingPatternItem item)) continue;
            ICraftingPatternDetails details = item.getPatternForItem(stack, worldObj);
            if (details == null || details.isCraftable()) continue;
            details.setPriority(priority);
            patterns.add(details);
            helper.addCraftingOption(this, details);
        }
    }

    @Override
    public boolean isBusy() {
        Reason reason = dispatchBlockReason();
        CraftingDispatchDiagnostics.report(this, reason);
        return reason != null;
    }

    private Reason dispatchBlockReason() {
        if (!isServerSide() || !getProxy().isActive()) return Reason.PROVIDER_OFFLINE;
        if (craftingLocked()) return Reason.CRAFTING_LOCKED;
        if (targets.isEmpty()) return Reason.NO_TARGETS;
        var adapter = PackagedCoreRegistry.get(inventory[CORE]);
        if (adapter == null) return Reason.NO_CORE;
        if (!autoReturn && !adapter.returnsImmediately()) {
            // Keep old receipts intact until collection is re-enabled or the owner interrupts the job.
            if (!jobs.isEmpty()) return Reason.WORK_QUEUE_FULL;
            if (!adapter.supportsExternalOutput()) return Reason.PROVIDER_DISABLED;
            if (craftingLock == PackagedCraftingLock.Result) return Reason.CRAFTING_LOCKED;
        }
        if (jobs.size() >= targets.size() * adapter.maxInFlight()) return Reason.WORK_QUEUE_FULL;
        return worldObj.getTotalWorldTime() < nextDispatch ? Reason.RETRY_COOLDOWN : null;
    }

    @Override
    public boolean pushPattern(ICraftingPatternDetails details, InventoryCrafting table) {
        if (isBusy()) return false;
        if (!patterns.contains(details)) return CraftingDispatchDiagnostics.reject(this, Reason.PATTERN_UNAVAILABLE);
        PackagedCoreRegistry.Adapter adapter = PackagedCoreRegistry.get(inventory[CORE]);
        int count = targets.size();
        boolean throttled = false;
        // Bound work even with 1024 remote targets; successive retries continue from the next lane.
        for (int i = 0; i < Math.min(count, 16); i++) {
            PackagedTarget target = targets.get(Math.floorMod(cursor++, count));
            if (adapter.returnsImmediately()
                && arcaneDispatchTicks.getOrDefault(target, Long.MIN_VALUE) == worldObj.getTotalWorldTime()) {
                throttled = true;
                continue;
            }
            if (!canQueue(target, adapter, details.getPattern())) continue;
            TileEntity targetTile = target.resolve(worldObj);
            if (!adapter.accepts(targetTile)) continue;
            ItemStack expected = adapter.dispatch(this, target, details, table);
            if (expected == null) continue;
            if (adapter.returnsImmediately()) arcaneDispatchTicks.put(target, worldObj.getTotalWorldTime());
            else if (autoReturn) {
                recordJob(
                    target,
                    ((ItemPackagedCore) inventory[CORE].getItem()).adapterId,
                    expected.copy(),
                    details.getPattern());
                altarStatus = AltarStatus.Running;
            }
            if (craftingLock == PackagedCraftingLock.Pulse) {
                pulseLocked = true;
                previousRedstone = worldObj.isBlockIndirectlyGettingPowered(xCoord, yCoord, zCoord);
            }
            if (craftingLock == PackagedCraftingLock.Result) unlockResult = expected.copy();
            failures = 0;
            nextDispatch = 0;
            markDirty();
            CraftingMachineMonitor
                .capture(this, this, ForgeDirection.UNKNOWN, targetTile, ForgeDirection.getOrientation(target.face));
            return true;
        }
        nextDispatch = worldObj.getTotalWorldTime()
            + (throttled || adapter.maxInFlight() > 1 && !jobs.isEmpty() ? 1 : RETRY[failures]);
        failures = throttled ? 0 : Math.min(failures + 1, RETRY.length - 1);
        return CraftingDispatchDiagnostics.reject(this, Reason.TARGET_REJECTED);
    }

    /** Plans all synchronous results, including container items, without mutating the return buffer. */
    public ItemStack[] planArcaneReturns(List<ItemStack> results) {
        ItemStack[] planned = new ItemStack[CORE - PATTERNS];
        for (int i = 0; i < planned.length; i++) {
            planned[i] = inventory[PATTERNS + i] == null ? null : inventory[PATTERNS + i].copy();
        }
        for (ItemStack result : results) {
            int remaining = result.stackSize;
            for (int pass = 0; pass < 2 && remaining > 0; pass++) {
                for (int i = 0; i < planned.length && remaining > 0; i++) {
                    if (pass == 0 && sameItem(planned[i], result)) {
                        int moved = Math
                            .min(remaining, Math.max(0, Math.min(64, result.getMaxStackSize()) - planned[i].stackSize));
                        planned[i].stackSize += moved;
                        remaining -= moved;
                    } else if (pass == 1 && planned[i] == null) {
                        planned[i] = result.copy();
                        planned[i].stackSize = Math.min(remaining, Math.min(64, result.getMaxStackSize()));
                        remaining -= planned[i].stackSize;
                    }
                }
            }
            if (remaining > 0) return null;
        }
        return planned;
    }

    /** Commits a server-thread plan after the synchronous adapter has paid its native recipe resources. */
    public void commitArcaneReturns(ItemStack[] planned) {
        System.arraycopy(planned, 0, inventory, PATTERNS, planned.length);
        markDirty();
    }

    /** Imports only the expected result of a lane accepted by this provider, never arbitrary altar contents. */
    private void collectCompleted() {
        // Keep fast polling bounded even with hundreds of connected lines; rotate to avoid starvation.
        int checks = Math.min(jobs.size(), 64);
        for (int check = 0; check < checks && !jobs.isEmpty(); check++) {
            int index = Math.floorMod(collectionCursor--, jobs.size());
            Job job = jobs.get(index);
            PackagedCoreRegistry.Adapter adapter = PackagedCoreRegistry.entries()
                .get(job.core);
            if (adapter == null) continue;
            var targetTile = job.target.resolve(worldObj);
            IInventory source = adapter.output(targetTile);
            if (source == null) continue;
            int sourceSlot = -1;
            for (int slot = 0; slot < source.getSizeInventory(); slot++) {
                ItemStack actual = source.getStackInSlot(slot);
                if (sameItem(actual, job.expected) && actual.stackSize >= job.expected.stackSize) {
                    sourceSlot = slot;
                    break;
                }
            }
            if (sourceSlot < 0) {
                if (adapter.canRelease(targetTile, job.expected)) altarStatus = AltarStatus.Interrupted;
                continue;
            }
            if (!adapter.collectAdditionalReturns(this, targetTile)) {
                if (altarStatus == AltarStatus.ReturnsFull) return;
                continue;
            }
            ItemStack actual = source.getStackInSlot(sourceSlot);
            if (!sameItem(actual, job.expected) || actual.stackSize < job.expected.stackSize) continue;
            if (!bufferReturn(source, sourceSlot, job.expected.stackSize)) {
                if (altarStatus == AltarStatus.ReturnsFull) return;
                continue;
            }
            adapter.collected(targetTile);
            removeJob(index);
            nextDispatch = 0;
            failures = 0;
            if (jobs.isEmpty()) altarStatus = AltarStatus.Idle;
            markDirty();
        }
    }

    /** Moves a real output into an empty return slot before attempting any ME insertion. */
    public boolean bufferReturn(IInventory source, int sourceSlot, int count) {
        for (int slot = PATTERNS; slot < CORE; slot++) {
            if (inventory[slot] != null) continue;
            ItemStack extracted = source.decrStackSize(sourceSlot, count);
            if (extracted == null) return false;
            inventory[slot] = extracted;
            source.markDirty();
            if (source instanceof TileEntity tile) {
                worldObj.markBlockForUpdate(tile.xCoord, tile.yCoord, tile.zCoord);
            }
            markDirty();
            return true;
        }
        altarStatus = AltarStatus.ReturnsFull;
        return false;
    }

    private int flushReturns(int blocked) {
        try {
            for (int slot = PATTERNS; slot < CORE; slot++) {
                int bit = 1 << (slot - PATTERNS);
                if (inventory[slot] == null || (blocked & bit) != 0) continue;
                var left = Platform.poweredInsert(
                    getProxy().getEnergy(),
                    getProxy().getStorage()
                        .getItemInventory(),
                    AEItemStack.create(inventory[slot]),
                    new MachineSource(this));
                ItemStack remainder = left == null ? null : left.getItemStack();
                if (remainder != null && remainder.stackSize == inventory[slot].stackSize) blocked |= bit;
                else {
                    if (unlockResult != null && sameItem(unlockResult, inventory[slot])) {
                        unlockResult.stackSize -= inventory[slot].stackSize
                            - (remainder == null ? 0 : remainder.stackSize);
                        if (unlockResult.stackSize <= 0) unlockResult = null;
                    }
                    inventory[slot] = remainder;
                    markDirty();
                }
            }
        } catch (GridAccessException ignored) {
            return -1;
        }
        return blocked;
    }

    public static boolean sameItem(ItemStack a, ItemStack b) {
        return a != null && b != null && a.isItemEqual(b) && ItemStack.areItemStackTagsEqual(a, b);
    }

    public void setPriority(int value) {
        priority = value;
        patternsDirty = true;
        markDirty();
    }

    @Override
    public boolean allowsPatternOptimization() {
        return patternOptimization;
    }

    public void setPatternOptimization(boolean enabled) {
        if (!isServerSide() || patternOptimization == enabled) return;
        patternOptimization = enabled;
        markDirty();
    }

    @Override
    public ModularPanel buildUI(PosGuiData data, PanelSyncManager sync, UISettings settings) {
        settings.canInteractWith(this::isUseableByPlayer);
        return PackagedProviderGui.build(this, sync);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public ModularScreen createScreen(PosGuiData data, ModularPanel panel) {
        return new ModularScreen(ModList.ModIds.GT_NEVER_RESET, panel);
    }

    @Override
    public void securityBreak() {
        if (isServerSide()) worldObj.func_147480_a(xCoord, yCoord, zCoord, true);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        customName = tag.getString("CustomName");
        arcaneDispatchTicks.clear();
        arcaneVisCredit.clear();
        crucibleEssentiaCredit.clear();
        NBTTagCompound crucibleCredits = tag.getCompoundTag("CrucibleEssentiaCredit");
        for (Object entry : crucibleCredits.func_150296_c()) {
            String aspect = (String) entry;
            long credit = crucibleCredits.getLong(aspect);
            if (credit > 0) crucibleEssentiaCredit.put(aspect, credit);
        }
        NBTTagCompound credits = tag.getCompoundTag("ArcaneVisCredit");
        for (String aspect : new String[] { "aer", "terra", "ignis", "aqua", "ordo", "perditio" }) {
            long credit = credits.getLong(aspect);
            if (credit > 0) arcaneVisCredit.put(aspect, credit);
        }
        Arrays.fill(inventory, null);
        NBTTagList items = tag.getTagList("Inventory", 10);
        int savedPatterns = tag.hasKey("PatternSlots") ? tag.getInteger("PatternSlots") : 36;
        for (int i = 0; i < items.tagCount(); i++) {
            NBTTagCompound item = items.getCompoundTagAt(i);
            int slot = item.getInteger("Slot");
            if (slot >= savedPatterns && slot <= savedPatterns + 9) slot += PATTERNS - savedPatterns;
            if (slot >= 0 && slot < inventory.length) inventory[slot] = ItemStack.loadItemStackFromNBT(item);
        }
        targets.clear();
        NBTTagList connections = tag.getTagList("WirelessConnections", 10);
        var seenTargets = new HashSet<TargetBlock>();
        for (int i = 0; i < Math.min(MAX_TARGETS, connections.tagCount()); i++) {
            PackagedTarget target = PackagedTarget.read(connections.getCompoundTagAt(i));
            if (target != null && seenTargets.add(new TargetBlock(target))) targets.add(target);
        }
        jobs.clear();
        jobsByTarget.clear();
        NBTTagList savedJobs = tag.getTagList("GTNGJobs", 10);
        Job[] sources = new Job[Math.min(MAX_TARGETS * 17, savedJobs.tagCount())];
        for (int i = 0; i < sources.length; i++) {
            NBTTagCompound entry = savedJobs.getCompoundTagAt(i);
            PackagedTarget target = PackagedTarget.read(entry);
            ItemStack expected = ItemStack.loadItemStackFromNBT(entry.getCompoundTag("Expected"));
            if (target != null && expected != null && expected.stackSize > 0) {
                String core = entry.getString("Core");
                ItemStack pattern = null;
                if (entry.hasKey("Pattern", 10)) {
                    pattern = ItemStack.loadItemStackFromNBT(entry.getCompoundTag("Pattern"));
                } else if (entry.hasKey("GTNRPatternRef", 3)) {
                    int ref = entry.getInteger("GTNRPatternRef");
                    Job source = ref >= 0 && ref < i ? sources[ref] : null;
                    if (source != null && source.target.sameBlock(target) && source.core.equals(core)) {
                        pattern = source.pattern;
                    }
                }
                sources[i] = recordJob(target, core, expected, pattern);
            }
        }
        autoReturn = !tag.hasKey("AutoReturn") || tag.getBoolean("AutoReturn");
        networkEssentia = tag.getBoolean("NetworkEssentia");
        essentiaSpeed = tag.hasKey("EssentiaSpeed")
            ? Integer.highestOneBit(Math.max(1, Math.min(32, tag.getInteger("EssentiaSpeed"))))
            : 8;
        if (tag.hasKey("EssentiaIdentity")) essentiaIdentity = tag.getString("EssentiaIdentity");
        priority = tag.getInteger("Priority");
        terminalVisible = !tag.hasKey("TerminalVisible") || tag.getBoolean("TerminalVisible");
        patternOptimization = tag.getBoolean("PatternOptimization");
        craftingLock = PackagedCraftingLock.read(tag.getInteger("CraftingLock"));
        pulseLocked = tag.getBoolean("PulseLocked");
        previousRedstone = tag.getBoolean("PreviousRedstone");
        unlockResult = ItemStack.loadItemStackFromNBT(tag.getCompoundTag("UnlockResult"));
        altarStatus = jobs.isEmpty() ? AltarStatus.Idle : AltarStatus.Running;
        cursor = 0;
        nextDispatch = 0;
        failures = 0;
        patternsDirty = true;
        terminalRows = -1;
        getProxy().setIdlePowerUsage(10 + targets.size());
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        if (hasCustomName()) tag.setString("CustomName", customName);
        else tag.removeTag("CustomName");
        NBTTagCompound credits = new NBTTagCompound();
        arcaneVisCredit.forEach(credits::setLong);
        tag.setTag("ArcaneVisCredit", credits);
        NBTTagCompound crucibleCredits = new NBTTagCompound();
        crucibleEssentiaCredit.forEach(crucibleCredits::setLong);
        tag.setTag("CrucibleEssentiaCredit", crucibleCredits);
        NBTTagList items = new NBTTagList();
        for (int slot = 0; slot < inventory.length; slot++) {
            if (inventory[slot] == null) continue;
            NBTTagCompound item = inventory[slot].writeToNBT(new NBTTagCompound());
            item.setInteger("Slot", slot);
            items.appendTag(item);
        }
        tag.setTag("Inventory", items);
        tag.setInteger("PatternSlots", PATTERNS);
        NBTTagList connections = new NBTTagList();
        for (PackagedTarget target : targets) connections.appendTag(target.write());
        tag.setTag("WirelessConnections", connections);
        NBTTagList savedJobs = new NBTTagList();
        // Keep the first receipt self-contained. A missing reference reads as a non-prefetchable legacy job.
        Map<ItemStack, Integer> snapshots = new IdentityHashMap<>();
        for (Job job : jobs) {
            NBTTagCompound entry = job.target.write();
            entry.setString("Core", job.core);
            entry.setTag("Expected", job.expected.writeToNBT(new NBTTagCompound()));
            if (job.pattern != null) {
                Integer first = snapshots.putIfAbsent(job.pattern, savedJobs.tagCount());
                if (first == null) entry.setTag(
                    "Pattern",
                    job.pattern.copy()
                        .writeToNBT(new NBTTagCompound()));
                else entry.setInteger("GTNRPatternRef", first);
            }
            savedJobs.appendTag(entry);
        }
        tag.setTag("GTNGJobs", savedJobs);
        tag.setBoolean("AutoReturn", autoReturn);
        tag.setBoolean("NetworkEssentia", networkEssentia);
        tag.setInteger("EssentiaSpeed", essentiaSpeed);
        tag.setString("EssentiaIdentity", essentiaIdentity);
        tag.setInteger("Priority", priority);
        tag.setBoolean("TerminalVisible", terminalVisible);
        tag.setBoolean("PatternOptimization", patternOptimization);
        tag.setInteger("CraftingLock", craftingLock.ordinal());
        tag.setBoolean("PulseLocked", pulseLocked);
        tag.setBoolean("PreviousRedstone", previousRedstone);
        if (unlockResult != null) tag.setTag("UnlockResult", unlockResult.writeToNBT(new NBTTagCompound()));
        else tag.removeTag("UnlockResult");
    }

    @Override
    public int getSizeInventory() {
        return inventory.length;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return inventory[slot];
    }

    @Override
    public ItemStack decrStackSize(int slot, int count) {
        if (slot == CORE && !jobs.isEmpty()) return null;
        if (inventory[slot] == null || count <= 0) return null;
        ItemStack taken = inventory[slot].splitStack(Math.min(count, inventory[slot].stackSize));
        if (inventory[slot].stackSize <= 0) inventory[slot] = null;
        if (slot < PATTERNS) terminalRows = -1;
        if (slot < PATTERNS || slot == CORE) patternsDirty = true;
        markDirty();
        return taken;
    }

    @Override
    public ItemStack getStackInSlotOnClosing(int slot) {
        ItemStack taken = inventory[slot];
        inventory[slot] = null;
        if (slot < PATTERNS) terminalRows = -1;
        if (slot < PATTERNS || slot == CORE) patternsDirty = true;
        markDirty();
        return taken;
    }

    @Override
    public void setInventorySlotContents(int slot, ItemStack stack) {
        inventory[slot] = stack;
        if (slot < PATTERNS) terminalRows = -1;
        if (slot < PATTERNS || slot == CORE) patternsDirty = true;
        markDirty();
    }

    @Override
    public String getInventoryName() {
        return hasCustomName() ? customName : "tile.wireless_packaged_pattern_provider.name";
    }

    @Override
    public boolean hasCustomInventoryName() {
        return hasCustomName();
    }

    @Override
    public String getCustomName() {
        return customName;
    }

    @Override
    public boolean hasCustomName() {
        return !customName.isEmpty();
    }

    /** AE interface terminals use this contract to rename remote providers; the name survives chunk reloads. */
    @Override
    public void setCustomName(String name) {
        if (worldObj != null && worldObj.isRemote) return;
        customName = name == null ? "" : name;
        markDirty();
        if (worldObj != null) worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
    }

    @Override
    public int getInventoryStackLimit() {
        return 64;
    }

    @Override
    public void openInventory() {}

    @Override
    public void closeInventory() {}

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        if (stack == null) return false;
        return slot < PATTERNS ? stack.getItem() instanceof ICraftingPatternItem
            : slot == CORE && stack.getItem() instanceof ItemPackagedCore && jobs.isEmpty();
    }

    @Override
    public int rows() {
        if (terminalRows < 0) {
            int lastPattern = PATTERNS - 1;
            while (lastPattern >= 0 && inventory[lastPattern] == null) lastPattern--;
            // Match the super pattern assembly: two rows initially, expand at each filled row boundary.
            terminalRows = Math.min(PATTERN_ROWS, (lastPattern + 1) / PATTERN_COLUMNS + 2);
        }
        return terminalRows;
    }

    @Override
    public int rowSize() {
        return PATTERN_COLUMNS;
    }

    @Override
    public int getPriority() {
        return priority;
    }

    @Override
    public String getName() {
        return getInventoryName();
    }

    @Override
    public TileEntity getTileEntity() {
        return this;
    }

    @Override
    public boolean shouldDisplay() {
        return terminalVisible;
    }

    @Override
    public ItemStack getSelfRep() {
        return getVisualRepresentation();
    }

    @Override
    public IAEStackType<?>[] getSupportedStackTypes() {
        var adapter = PackagedCoreRegistry.get(inventory[CORE]);
        return adapter != null && adapter.supportsFluidInputs()
            ? new IAEStackType<?>[] { ITEM_STACK_TYPE, FLUID_STACK_TYPE }
            : IInterfaceViewable.super.getSupportedStackTypes();
    }

    /** Remote terminals cannot reach the return inventory or core. */
    @Override
    public IInventory getPatterns() {
        return new InventoryBasic(getInventoryName(), hasCustomName(), PATTERNS) {

            @Override
            public ItemStack getStackInSlot(int slot) {
                return slot >= 0 && slot < PATTERNS ? inventory[slot] : null;
            }

            @Override
            public ItemStack decrStackSize(int slot, int count) {
                return slot >= 0 && slot < PATTERNS ? TileEntityPackagedProvider.this.decrStackSize(slot, count) : null;
            }

            @Override
            public void setInventorySlotContents(int slot, ItemStack stack) {
                if (slot >= 0 && slot < PATTERNS && (stack == null || isItemValidForSlot(slot, stack))) {
                    TileEntityPackagedProvider.this.setInventorySlotContents(slot, stack);
                }
            }

            @Override
            public int getInventoryStackLimit() {
                return 1;
            }

            @Override
            public boolean isItemValidForSlot(int slot, ItemStack stack) {
                return slot >= 0 && slot < PATTERNS
                    && stack != null
                    && stack.stackSize == 1
                    && stack.getItem() instanceof ICraftingPatternItem;
            }

            @Override
            public void markDirty() {
                patternsDirty = true;
                terminalRows = -1;
                TileEntityPackagedProvider.this.markDirty();
            }
        };
    }

    private record TargetBlock(int dimension, int x, int y, int z) {

        TargetBlock(PackagedTarget target) {
            this(target.dimension, target.x, target.y, target.z);
        }
    }

    /** Durable receipt for ingredients already accepted by a real altar. */
    private static final class Job {

        final PackagedTarget target;
        final String core;
        final ItemStack expected;
        final ItemStack pattern;

        Job(PackagedTarget target, String core, ItemStack expected, ItemStack pattern) {
            this.target = target;
            this.core = core;
            this.expected = expected;
            this.pattern = pattern;
        }
    }
}
