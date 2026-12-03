package com.xyp.gtneverreset.common.me.request;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Future;

import net.minecraft.world.World;

import appeng.api.config.Actionable;
import appeng.api.config.CraftingAllow;
import appeng.api.config.CraftingMode;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.crafting.ICraftingCPU;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.MachineSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEStack;
import appeng.me.cache.CraftingGridCache;
import appeng.me.cluster.implementations.CraftingCPUCluster;

final class FluidCraftingNetwork {

    private final IGrid grid;
    private final ICraftingGrid crafting;
    private final IMEMonitor<IAEFluidStack> inventory;
    private Map<IAEStack<?>, ?> patterns;
    private List<CraftingCPUCluster> availableCpus;
    private Set<IAEFluidStack> activeOutputs;
    private boolean hasCpus;

    FluidCraftingNetwork(IGrid grid) {
        this.grid = grid;
        crafting = grid.getCache(ICraftingGrid.class);
        IStorageGrid storage = grid.getCache(IStorageGrid.class);
        inventory = storage == null ? null : storage.getFluidInventory();
    }

    boolean hasCpus() {
        loadCpuSnapshot();
        return hasCpus;
    }

    int availableCpuCount() {
        loadCpuSnapshot();
        return availableCpus.size();
    }

    long available(IAEFluidStack fluid, IActionHost host, long upTo) {
        if (upTo <= 0 || inventory == null || activeNode(host) == null) return 0;
        IAEFluidStack request = fluid.copy()
            .setStackSize(upTo);
        IAEFluidStack extracted = inventory.extractItems(request, Actionable.SIMULATE, new MachineSource(host));
        return extracted == null ? 0 : Math.max(0, extracted.getStackSize());
    }

    boolean isCraftable(IAEFluidStack fluid) {
        if (crafting == null) return false;
        if (patterns == null) patterns = crafting.getCraftingMultiPatterns();
        return patterns.containsKey(fluid) || crafting.canEmitFor(fluid);
    }

    boolean hasActiveOutput(IAEFluidStack fluid) {
        loadCpuSnapshot();
        return activeOutputs.contains(fluid);
    }

    Future<ICraftingJob> plan(IAEFluidStack fluid, long count, IActionHost host) {
        if (count <= 0 || availableCpuCount() == 0) return null;
        IGridNode node = activeNode(host);
        World world = node == null ? null : node.getWorld();
        if (world == null || world.isRemote) return null;
        MachineSource source = new MachineSource(host);
        IAEFluidStack request = fluid.copy()
            .setStackSize(count);
        if (crafting instanceof CraftingGridCache nativeCrafting) {
            return nativeCrafting.beginCraftingJob(world, grid, source, request, CraftingMode.STANDARD, false, null);
        }
        return crafting.beginCraftingJob(world, grid, source, request, null);
    }

    boolean submit(ICraftingJob<?> job, IActionHost host) {
        if (job.isSimulation() || activeNode(host) == null) return false;
        loadCpuSnapshot();
        MachineSource source = new MachineSource(host);
        for (var candidates = availableCpus.iterator(); candidates.hasNext();) {
            CraftingCPUCluster cpu = candidates.next();
            if (cpu.isDestroyed() || !cpu.isActive()
                || cpu.isBusy()
                || cpu.getCraftingAllowMode() == CraftingAllow.ONLY_PLAYER
                || cpu.getAvailableStorage() < job.getByteTotal()
                || !job.supportsCPUCluster(cpu)) continue;
            if (crafting.submitJob(job, null, cpu, false, source) != null) {
                candidates.remove();
                if (job.getOutput() instanceof IAEFluidStack fluid) activeOutputs.add(fluid);
                return true;
            }
        }
        return false;
    }

    private void loadCpuSnapshot() {
        if (availableCpus != null) return;
        availableCpus = new ArrayList<>();
        activeOutputs = new HashSet<>();
        if (crafting == null) return;

        // AE's CPU snapshot includes both idle and busy active clusters.
        var cpus = crafting.getCpus();
        hasCpus = !cpus.isEmpty();
        for (ICraftingCPU cpu : cpus) {
            if (cpu.isBusy()) {
                if (cpu.isCraftingLinkStandalone() && cpu.getFinalMultiOutput() instanceof IAEFluidStack fluid) {
                    activeOutputs.add(fluid);
                }
            } else if (cpu instanceof CraftingCPUCluster cluster
                && cluster.getCraftingAllowMode() != CraftingAllow.ONLY_PLAYER) {
                    availableCpus.add(cluster);
                }
        }
    }

    private IGridNode activeNode(IActionHost host) {
        IGridNode node = host.getActionableNode();
        return node != null && node.getGrid() == grid && node.isActive() ? node : null;
    }
}
