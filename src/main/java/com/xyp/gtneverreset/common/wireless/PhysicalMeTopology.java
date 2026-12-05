package com.xyp.gtneverreset.common.wireless;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.ForgeDirection;

import com.github.bsideup.jabel.Desugar;
import com.xyp.gtneverreset.common.wireless.WirelessChannelManager.Address;
import com.xyp.gtneverreset.mixins.late.appliedenergistics2.wireless.AccessorTileController;

import appeng.api.networking.GridFlags;
import appeng.api.networking.IGridConnection;
import appeng.api.networking.IGridNode;
import appeng.api.util.DimensionalCoord;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;

public class PhysicalMeTopology implements PhysicalClusterTracker.Topology<IGridNode> {

    @Desugar
    private record NodeRef(Address address, boolean external) {

        IGridNode resolve() {
            return WirelessChannelManager.nodeAt(address.tile(), address.side(), external);
        }
    }

    private final Map<IGridNode, NodeRef> references = new Reference2ObjectOpenHashMap<>();
    private final Reference2BooleanOpenHashMap<IGridNode> live = new Reference2BooleanOpenHashMap<>();

    void beginScan() {
        live.clear();
    }

    @Override
    public boolean isLive(IGridNode node) {
        return node.getGrid() != null && live.computeIfAbsent(node, this::resolveLive);
    }

    private boolean resolveLive(IGridNode node) {
        NodeRef reference = references.get(node);
        if (reference != null) return reference.resolve() == node;
        World nodeWorld = node.getWorld();
        DimensionalCoord location = node.getGridBlock()
            .getLocation();
        if (nodeWorld == null || nodeWorld.isRemote || location == null) return false;
        int dimension = nodeWorld.provider.dimensionId;
        World world = DimensionManager.getWorld(dimension);
        if (world != nodeWorld || !world.blockExists(location.x, location.y, location.z)) return false;
        TileEntity tile = world.getTileEntity(location.x, location.y, location.z);
        if (tile == null || tile.isInvalid()) return false;
        for (ForgeDirection side : ForgeDirection.values()) {
            Address address = new Address(dimension, location.x, location.y, location.z, side);
            if (WirelessChannelManager.nodeAt(tile, side, false) == node) reference = new NodeRef(address, false);
            else if (WirelessChannelManager.nodeAt(tile, side, true) == node) reference = new NodeRef(address, true);
            if (reference != null) {
                references.put(node, reference);
                return true;
            }
        }
        return false;
    }

    @Override
    public Iterable<IGridNode> neighbours(IGridNode node) {
        List<IGridNode> result = new ObjectArrayList<>();
        NodeRef here = references.get(node);
        for (IGridConnection connection : node.getConnections()) {
            if (WirelessChannelManager.isOwned(connection)) continue;
            IGridNode other = connection.getOtherSide(node);
            if (!isLive(other)) continue;
            NodeRef there = references.get(other);
            if (isPhysical(
                here.address(),
                here.external(),
                there.address(),
                there.external(),
                connection.hasDirection())) result.add(other);
        }
        return result;
    }

    @Override
    public boolean blocksWireless(IGridNode node) {
        return node.getMachine() instanceof AccessorTileController;
    }

    static boolean isPhysical(Address here, boolean hereExternal, Address there, boolean thereExternal,
        boolean directed) {
        if (here.dimension() != there.dimension()) return false;
        // A toggle bus joins both sides of its own part only while the switch is closed.
        if (here.equals(there)) return hereExternal == thereExternal;
        long distance = Math.abs((long) here.x() - there.x()) + Math.abs((long) here.y() - there.y())
            + Math.abs((long) here.z() - there.z());
        // Cable-to-part edges within a host can be undirected. Neighbouring hosts must connect through a face.
        return distance == 0 || directed && distance == 1;
    }

    static int entranceRank(IGridNode node) {
        if (node.hasFlag(GridFlags.DENSE_CAPACITY)) return 0;
        return node.hasFlag(GridFlags.REQUIRE_CHANNEL) ? 2 : 1;
    }

    static int entranceCapacity(IGridNode node) {
        return node.hasFlag(GridFlags.DENSE_CAPACITY) ? ChannelBudget.CHANNELS_PER_FACE : 8;
    }

    Address entranceAddress(IGridNode node) {
        NodeRef reference = references.get(node);
        return reference == null || reference.external() ? null : reference.address();
    }

    Address nodeAddress(IGridNode node) {
        NodeRef reference = references.get(node);
        return reference == null ? null : reference.address();
    }

    boolean external(IGridNode node) {
        NodeRef reference = references.get(node);
        return reference != null && reference.external();
    }

    boolean matches(IGridNode node, Predicate<Address> predicate) {
        NodeRef reference = references.get(node);
        return reference != null && predicate.test(reference.address());
    }

    void retain(Set<IGridNode> nodes) {
        references.keySet()
            .retainAll(nodes);
        live.clear();
    }

    void clear() {
        references.clear();
        live.clear();
    }
}
