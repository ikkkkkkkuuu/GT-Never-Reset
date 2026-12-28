package com.xyp.gtneverreset.common.me.routing.ae2;

import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.common.util.ForgeDirection;

import appeng.api.AEApi;
import appeng.api.config.SecurityPermissions;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridHost;
import appeng.api.networking.IGridNode;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.util.IInterfaceViewable;
import appeng.container.implementations.ContainerPatternTerm;

/** The terminal grid, its pattern repeater networks, and the player's access to pattern providers. */
public final class GridAccess {

    private GridAccess() {}

    public static IGrid gridOf(ContainerPatternTerm term) {
        Object target = term.getTarget();
        IGridNode node = target instanceof IActionHost actionHost ? actionHost.getActionableNode() : null;
        if (node == null && target instanceof IGridHost gridHost) node = gridHost.getGridNode(ForgeDirection.UNKNOWN);
        return node == null ? null : node.getGrid();
    }

    public static List<IGrid> linkedGrids(IGrid grid) {
        return grid == null ? List.of() : PatternRepeaters.reachable(grid);
    }

    public static List<IInterfaceViewable> patternProviders(IGrid grid, EntityPlayerMP player) {
        return patternProviders(linkedGrids(grid), player);
    }

    public static List<IInterfaceViewable> patternProviders(List<IGrid> networks, EntityPlayerMP player) {
        var permitted = permittedNetworks(networks, player);
        var providers = new ArrayList<IInterfaceViewable>();
        Set<IInterfaceViewable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        for (IGridNode listed : providerNodes(permitted)) {
            if (!(listed.getMachine() instanceof IInterfaceViewable view)) continue;
            var provider = ProviderCompat.p2pInputOf(view);
            if (seen.add(provider) && activeOn(provider, permitted)) providers.add(provider);
        }
        return providers;
    }

    /** A stable list of node references. Never keep an AE grid iterator across server ticks. */
    public static List<IGridNode> providerNodes(List<IGrid> networks) {
        return new ProviderNodes(networks).advance(Long.MAX_VALUE);
    }

    public static final class ProviderNodes {

        private final List<IGrid> networks;
        private final List<Class<? extends IInterfaceViewable>> classes;
        private final List<IGridNode> nodes = new ArrayList<>();
        private int networkIndex;
        private int classIndex;

        public ProviderNodes(List<IGrid> networks) {
            this.networks = networks;
            classes = List.copyOf(
                AEApi.instance()
                    .registries()
                    .interfaceTerminal()
                    .getSupportedClasses());
        }

        /** Yield between machine sets, never with a live AE iterator suspended across ticks. */
        public List<IGridNode> advance(long deadline) {
            while (networkIndex < networks.size()) {
                IGrid network = networks.get(networkIndex);
                while (classIndex < classes.size()) {
                    for (IGridNode node : network.getMachines(classes.get(classIndex++))) nodes.add(node);
                    if (System.nanoTime() >= deadline) return null;
                }
                classIndex = 0;
                networkIndex++;
            }
            return nodes;
        }
    }

    public static List<IGrid> permittedNetworks(List<IGrid> linked, EntityPlayerMP player) {
        if (linked.isEmpty()) return List.of();
        IGrid grid = linked.get(0);
        if (!canBuild(grid, player)) return List.of();
        return linked.stream()
            .filter(network -> network == grid || canBuild(network, player))
            .toList();
    }

    public static boolean isReachableProvider(IInterfaceViewable provider, IGrid terminalGrid, EntityPlayerMP player) {
        return activeOn(provider, permittedNetworks(linkedGrids(terminalGrid), player));
    }

    /** The caller has already checked BUILD on every supplied network in this tick. */
    public static boolean activeOn(IInterfaceViewable provider, List<IGrid> networks) {
        try {
            IGridNode node = ProviderCompat.node(provider);
            return node != null && node.isActive()
                && node.getMachine() == provider
                && containsSame(networks, node.getGrid())
                && ProviderCompat.isLoaded(provider)
                && provider.shouldDisplay()
                && !ProviderCompat.isUnlinkedP2P(provider)
                && provider.getPatterns() != null;
        } catch (RuntimeException | LinkageError ignored) {
            return false;
        }
    }

    public static boolean isInTerminalNetworks(IInterfaceViewable view, IGrid terminalGrid) {
        IGridNode node = ProviderCompat.node(view);
        return node != null && containsSame(linkedGrids(terminalGrid), node.getGrid());
    }

    public static boolean canBuildAt(IInterfaceViewable view, EntityPlayerMP player) {
        IGridNode node = ProviderCompat.node(view);
        return node != null && canBuild(node.getGrid(), player);
    }

    public static boolean canBuild(IGrid grid, EntityPlayerMP player) {
        return hasPermission(grid, player, SecurityPermissions.BUILD);
    }

    public static boolean canExtract(IGrid grid, EntityPlayerMP player) {
        return hasPermission(grid, player, SecurityPermissions.EXTRACT);
    }

    private static boolean hasPermission(IGrid grid, EntityPlayerMP player, SecurityPermissions permission) {
        if (grid == null) return false;
        ISecurityGrid security = grid.getCache(ISecurityGrid.class);
        return security == null || security.hasPermission(player, permission);
    }

    public static boolean containsSame(List<IGrid> grids, IGrid grid) {
        for (IGrid known : grids) if (known == grid) return true;
        return false;
    }
}
