package com.xyp.gtneverreset.common.wireless;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.wireless.WirelessChannelManager.Address;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridBlock;
import appeng.api.networking.IGridNode;

public final class WirelessTopologyContracts {

    private static final class Node {
        final List<Node> neighbours = new ArrayList<>();
        String saved;
        boolean loaded = true;

        void connect(Node other) {
            neighbours.add(other);
            other.neighbours.add(this);
        }

        void disconnect(Node other) {
            neighbours.remove(other);
            other.neighbours.remove(this);
        }
    }

    private static class Network implements PhysicalClusterTracker.Topology<Node> {
        int visits;

        @Override
        public boolean isLive(Node node) {
            return node.loaded;
        }

        @Override
        public Iterable<Node> neighbours(Node node) {
            visits++;
            return node.neighbours;
        }

        @Override
        public boolean blocksWireless(Node node) {
            return false;
        }
    }

    public static void main(String[] args) {
        verifyDeferredNodeResolution();
        verifyPhysicalEdges();

        var schedule = new WirelessClusterManager.ScanSchedule();
        require(schedule.tick(), "initial scan");
        schedule.beginScan();
        for (int i = 1; i < 10; i++) {
            schedule.invalidate();
            require(!schedule.tick() && schedule.pending(), "pending event must respect cooldown");
        }
        require(schedule.tick(), "pending event must run on tenth tick");

        var network = new Network();
        var local = new PhysicalClusterTracker<Node, String>(32768);
        var full = new PhysicalClusterTracker<Node, String>(32768);
        List<Node> nodes = new ArrayList<>();
        for (int i = 0; i < 4000; i++) {
            Node first = new Node();
            first.saved = "frequency" + i;
            Node previous = first;
            nodes.add(first);
            for (int j = 1; j < 4; j++) {
                Node next = new Node();
                previous.connect(next);
                nodes.add(next);
                previous = next;
            }
        }
        Function<Node, Set<String>> claims = node -> node.saved == null ? Set.of() : Set.of(node.saved);
        local.refresh(network, nodes, claims, value -> value);
        full.refresh(network, nodes, claims, value -> value);
        var untouched = local.clusterOf(nodes.get(8));
        network.visits = 0;
        local.refreshAround(network, List.of(nodes.get(0)), claims, value -> value);
        require(network.visits == 4, "local scan traversed another subnet");
        require(untouched == local.clusterOf(nodes.get(8)), "unrelated cluster replaced");

        Node end = nodes.get(3), start = nodes.get(4);
        end.connect(start);
        local.refreshAround(network, List.of(start), claims, value -> value);
        full.refresh(network, nodes, claims, value -> value);
        compare(nodes, local, full);
        require(local.clusterOf(start).conflicted(), "merged claims lost");
        end.disconnect(start);
        end.loaded = false;
        local.refreshAround(network, List.of(start), claims, value -> value);
        full.refresh(network, nodes, claims, value -> value);
        compare(nodes, local, full);
        var cluster = local.clusterOf(start);
        local.unlink(cluster, start.saved, value -> value);
        local.commitClaims(cluster, value -> value);
        require(local.claimsOf(start).isEmpty(), "unlinked claim restored");
        require(untouched == local.clusterOf(nodes.get(8)), "claim commit replaced unrelated cluster");
        local.link(local.clusterOf(start), "replacement", value -> value);
        local.commitClaims(local.clusterOf(start), value -> value);
        require(local.claimsOf(nodes.get(7)).equals(Set.of("replacement")), "new claim failed to propagate");

        var limited = new PhysicalClusterTracker<Node, String>(2);
        limited.refreshAround(network, List.of(start), claims, value -> value);
        require(limited.clusterOf(start).limited(), "local scan lost the per-subnet limit");
        System.out.println("PASS: 4000 subnets, 16000 nodes, four visits for one subnet; merge, split, unload, unlink, scan cooldown, deferred grid attachment and physical edges");
    }

    private static void verifyDeferredNodeResolution() {
        var currentGrid = new AtomicReference<IGrid>();
        var worldLookups = new AtomicInteger();
        IGridBlock block = proxy(IGridBlock.class, (proxy, method, args) -> {
            require(method.getName().equals("getLocation"), "unexpected grid block call: " + method.getName());
            return null;
        });
        IGridNode node = proxy(IGridNode.class, (proxy, method, args) -> switch (method.getName()) {
            case "getGrid" -> currentGrid.get();
            case "getWorld" -> {
                worldLookups.incrementAndGet();
                yield null;
            }
            case "getGridBlock" -> block;
            default -> throw new AssertionError("unexpected node call: " + method.getName());
        });
        var topology = new PhysicalMeTopology();
        require(!topology.isLive(node), "a node without a grid must be unready");
        require(worldLookups.get() == 0, "a node without a grid must skip world resolution");

        currentGrid.set(proxy(IGrid.class, (proxy, method, args) -> {
            throw new AssertionError("unexpected grid call: " + method.getName());
        }));
        require(!topology.isLive(node), "an attached node outside a world must still be unready");
        require(worldLookups.get() == 1, "joining a grid must allow resolution in the same scan");
    }

    private static void verifyPhysicalEdges() {
        var inside = new Address(0, 0, 64, 0, ForgeDirection.EAST);
        var outside = new Address(0, 0, 64, 0, ForgeDirection.EAST);
        var host = new Address(0, 0, 64, 0, ForgeDirection.UNKNOWN);
        var adjacent = new Address(0, 1, 64, 0, ForgeDirection.UNKNOWN);
        var distant = new Address(0, 2, 64, 0, ForgeDirection.UNKNOWN);
        var otherDimension = new Address(1, 0, 64, 0, ForgeDirection.UNKNOWN);

        require(!PhysicalMeTopology.isPhysical(inside, false, outside, true, false),
            "a part's inner node must not join its outer node");
        require(!PhysicalMeTopology.isPhysical(outside, true, inside, false, false),
            "a part's outer node must not join its inner node");
        require(PhysicalMeTopology.isPhysical(host, false, inside, false, false),
            "a cable and its attached part must remain physically connected");
        require(PhysicalMeTopology.isPhysical(outside, true, adjacent, false, true),
            "an outer node and its directly attached neighbouring block must remain physically connected");
        require(!PhysicalMeTopology.isPhysical(outside, true, adjacent, false, false),
            "an undirected connection between different hosts must remain a bridge");
        require(!PhysicalMeTopology.isPhysical(outside, true, distant, false, true),
            "a connection beyond adjacent blocks must remain a bridge");
        require(!PhysicalMeTopology.isPhysical(host, false, otherDimension, false, true),
            "a connection between dimensions must remain a bridge");
    }

    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, handler));
    }

    private static void compare(List<Node> nodes, PhysicalClusterTracker<Node, String> local,
        PhysicalClusterTracker<Node, String> full) {
        for (Node node : nodes) {
            require(Objects.equals(local.clusterOf(node), full.clusterOf(node)), "cluster mismatch");
            require(local.claimsOf(node).equals(full.claimsOf(node)), "claim mismatch");
        }
    }

    private static void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }
}
