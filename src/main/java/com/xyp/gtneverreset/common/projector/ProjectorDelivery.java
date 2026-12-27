package com.xyp.gtneverreset.common.projector;

import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.WorldSavedData;
import net.minecraftforge.common.util.ForgeDirection;

import com.google.common.collect.ImmutableSet;
import com.xyp.gtneverreset.common.projector.ProjectorMaterialCrafting.Batch;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.Material;
import com.xyp.gtneverreset.common.projector.ProjectorWirelessAccess.Link;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.crafting.ICraftingRequester;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.util.AECableType;
import appeng.crafting.CraftingLink;
import appeng.me.cache.CraftingGridCache;
import appeng.me.cluster.implementations.CraftingCPUCluster;

/** One exact item on an order. AE delivers straight to this requester, including while its owner is away. */
final class ProjectorDelivery implements ICraftingRequester {

    private final WorldSavedData ledger;
    private final Batch order;
    final Material material;
    private int stock;
    private String address;
    private ICraftingLink job;
    private int interruptions;
    boolean skipped;
    private WeakReference<IGrid> attached = new WeakReference<>(null);
    private WeakReference<ICraftingCPU> processor = new WeakReference<>(null);
    final Map<String, Integer> attempts = new HashMap<>();
    private long retryAfter;
    private boolean disconnected;

    ProjectorDelivery(WorldSavedData ledger, Batch order, Material material) {
        this.ledger = ledger;
        this.order = order;
        this.material = material;
    }

    static ProjectorDelivery load(WorldSavedData ledger, Batch order, NBTTagCompound tag) {
        ItemStack item = ItemStack.loadItemStackFromNBT(tag);
        int count = tag.getInteger("Demand");
        if (item == null || count <= 0) return null;
        ProjectorDelivery delivery = new ProjectorDelivery(ledger, order, new Material(item, count));
        delivery.stock = Math.max(0, tag.getInteger("Collected"));
        delivery.address = tag.hasKey("Address") ? tag.getString("Address") : null;
        delivery.interruptions = tag.getInteger("Interruptions");
        delivery.skipped = tag.getBoolean("Unavailable");
        if (tag.getBoolean("Stopped")) delivery.skipped = true;
        else if (tag.hasKey("Job")) delivery.job = AEApi.instance()
            .storage()
            .loadCraftingLink(tag.getCompoundTag("Job"), delivery);
        return delivery;
    }

    NBTTagCompound save() {
        ItemStack unit = material.stack()
            .copy();
        unit.stackSize = 1;
        NBTTagCompound tag = unit.writeToNBT(new NBTTagCompound());
        tag.setInteger("Demand", material.count());
        tag.setInteger("Collected", stock);
        if (address != null) tag.setString("Address", address);
        tag.setInteger("Interruptions", interruptions);
        tag.setBoolean("Unavailable", skipped);
        if (job != null && job.isCanceled() && processorStillPresent()) {
            tag.setBoolean("Stopped", true);
        } else if (job != null) {
            NBTTagCompound link = new NBTTagCompound();
            job.writeToNBT(link);
            tag.setTag("Job", link);
        }
        return tag;
    }

    boolean submit(Link access, ICraftingJob<?> recipe, ICraftingCPU cpu) {
        if (job != null) return false;
        ICraftingGrid crafting = access.grid()
            .getCache(ICraftingGrid.class);
        address = access.key();
        var node = getActionableNode();
        if (node == null || node.getGrid() != access.grid()
            || !order.authorized(
                access.grid()
                    .getCache(ISecurityGrid.class)))
            return false;
        job = crafting.submitJob(recipe, this, cpu, true, access.source());
        if (job == null) return false;
        retryAfter = 0;
        disconnected = false;
        attached = new WeakReference<>(access.grid());
        processor = new WeakReference<>(cpu);
        ledger.markDirty();
        return true;
    }

    // A carried requester has no grid block whose addNode event could publish the saved link.
    void reconnect() {
        if (job == null || job.isDone() || job.isCanceled()) return;
        var node = getActionableNode();
        var grid = node == null ? null : node.getGrid();
        if (grid == null || grid == attached.get() && processor.get() != null) return;
        ICraftingGrid cache = grid.getCache(ICraftingGrid.class);
        if (!(cache instanceof CraftingGridCache network) || !(job instanceof CraftingLink link)) return;
        if (grid != attached.get()) {
            disconnected = true;
            processor.clear();
            network.addLink(link);
            attached = new WeakReference<>(grid);
        }
        for (ICraftingCPU cpu : cache.getCpus()) {
            if (cpu instanceof CraftingCPUCluster cluster && cluster.getLastCraftingLink() != null
                && job.getCraftingID()
                    .equals(
                        cluster.getLastCraftingLink()
                            .getCraftingID())) {
                processor = new WeakReference<>(cpu);
                disconnected = false;
                break;
            }
        }
    }

    boolean processing() {
        if (job == null || job.isCanceled() || job.isDone()) return false;
        var node = getActionableNode();
        return node != null && node.isActive() && node.getGrid() != null && node.getGrid() == attached.get();
    }

    private boolean processorStillPresent() {
        IGrid grid = attached.get();
        ICraftingGrid cache = grid == null ? null : grid.getCache(ICraftingGrid.class);
        ICraftingCPU cpu = processor.get();
        IGridNode node = getActionableNode();
        return !disconnected && cache != null
            && cpu != null
            && cache.getCpus()
                .contains(cpu)
            && !(cpu instanceof CraftingCPUCluster cluster && cluster.isDestroyed())
            && node != null
            && node.getGrid() == grid;
    }

    boolean active(long tick) {
        if (job == null) return tick < retryAfter;
        if (!job.isDone() && !job.isCanceled()) {
            disconnected = false;
            return true;
        }
        if (job.isCanceled()) {
            // Let the grid's CPU list catch up with a just-broken multiblock.
            if (retryAfter == 0) retryAfter = tick + 4;
            if (tick < retryAfter) return true;
            if (processorStillPresent()) {
                // A player stopped a job on a still-present CPU. Do not silently recreate it.
                skipped = true;
            } else if (++interruptions <= 4) {
                retryAfter = tick + 100;
                attempts.clear();
            } else skipped = true;
        }
        job = null;
        ledger.markDirty();
        return tick < retryAfter;
    }

    boolean retrying() {
        return interruptions > 0 && !skipped;
    }

    void cancel() {
        // A restored job can be stopped before the first normal reconnect tick.
        reconnect();
        ICraftingLink previous = job;
        job = null;
        if (previous != null && !previous.isDone()) previous.cancel();
    }

    int stock() {
        return stock;
    }

    int withdraw(int count) {
        int sent = Math.min(count, stock);
        if (sent > 0) {
            stock -= sent;
            ledger.markDirty();
        }
        return sent;
    }

    void refund(EntityPlayerMP player, Map<IGrid, Link> networks) {
        if (stock == 0) return;
        for (Link access : networks.values()) {
            if (!access.key()
                .equals(address)) continue;
            int before = stock;
            int remainder = access.insert(material.stack(), before);
            if (withdraw(before - remainder) != 0) access.sync(player);
            break;
        }
        if (stock > 0) {
            int remainder = ProjectorBuildMaterials.returnToInventory(player, material.stack(), stock);
            if (withdraw(stock - remainder) != 0) {
                player.inventory.markDirty();
                player.inventoryContainer.detectAndSendChanges();
            }
        }
    }

    @Override
    public ImmutableSet<ICraftingLink> getRequestedJobs() {
        return job == null ? ImmutableSet.of() : ImmutableSet.of(job);
    }

    @Override
    public IAEStack<?> injectCraftedItems(ICraftingLink link, IAEStack<?> items, Actionable mode) {
        if (job == null || job != link
            || !(items instanceof IAEItemStack output)
            || !output.isSameType(material.stack())
            || items.getStackSize() <= 0) return items;
        var node = getActionableNode();
        var grid = node == null ? null : node.getGrid();
        if (grid == null || grid != attached.get()
            || !node.isActive()
            || !order.authorized(grid.getCache(ISecurityGrid.class))) return items;
        if (processor.get() instanceof CraftingCPUCluster cluster && cluster.getGrid() != grid) return items;
        int accepted = (int) Math.min(items.getStackSize(), Math.max(0, material.count() - stock));
        if (accepted == 0) return items;
        if (mode == Actionable.MODULATE) {
            stock += accepted;
            ledger.markDirty();
        }
        return accepted == items.getStackSize() ? null
            : items.copy()
                .setStackSize(items.getStackSize() - accepted);
    }

    @Override
    public void jobStateChange(ICraftingLink changed) {
        IGridNode node = getActionableNode();
        if (node == null || node.getGrid() != attached.get()) disconnected = true;
        ledger.markDirty();
    }

    @Override
    public IGridNode getActionableNode() {
        if (order.binding != null && !order.binding.equals(address)) return null;
        var endpoint = order.binding == null ? ProjectorWirelessAccess.resolve(address)
            : ProjectorWirelessAccess.securityTerminal(address);
        return endpoint == null ? null : endpoint.getActionableNode();
    }

    @Override
    public IGridNode getGridNode(ForgeDirection side) {
        return getActionableNode();
    }

    @Override
    public AECableType getCableConnectionType(ForgeDirection side) {
        return AECableType.NONE;
    }

    @Override
    public void securityBreak() {
        cancel();
        skipped = true;
        ledger.markDirty();
    }
}
