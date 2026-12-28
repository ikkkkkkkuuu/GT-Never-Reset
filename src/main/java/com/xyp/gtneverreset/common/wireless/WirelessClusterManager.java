package com.xyp.gtneverreset.common.wireless;

import static com.xyp.gtneverreset.common.wireless.WirelessFrequencies.canonical;
import static com.xyp.gtneverreset.common.wireless.WirelessFrequencies.controllerNode;
import static com.xyp.gtneverreset.common.wireless.WirelessFrequencies.same;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import com.github.bsideup.jabel.Desugar;
import com.xyp.gtneverreset.common.wireless.IWirelessLinkView.ClusterView;
import com.xyp.gtneverreset.common.wireless.IWirelessLinkView.EntranceView;
import com.xyp.gtneverreset.common.wireless.PhysicalClusterTracker.Change;
import com.xyp.gtneverreset.common.wireless.PhysicalClusterTracker.Cluster;
import com.xyp.gtneverreset.common.wireless.VerifiedEntranceRecovery.Candidate;
import com.xyp.gtneverreset.common.wireless.VerifiedEntranceRecovery.Result;
import com.xyp.gtneverreset.common.wireless.WirelessChannelManager.Address;
import com.xyp.gtneverreset.common.wireless.WirelessChannelManager.Entrance;
import com.xyp.gtneverreset.mixins.late.appliedenergistics2.wireless.AccessorTileController;
import com.xyp.gtnrlib.utils.ImmutableCollections;

import appeng.api.exceptions.FailedConnection;
import appeng.api.networking.GridFlags;
import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.api.networking.pathing.ControllerState;
import appeng.api.networking.pathing.IPathingGrid;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import it.unimi.dsi.fastutil.objects.Reference2LongOpenHashMap;
import it.unimi.dsi.fastutil.objects.Reference2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.objects.ReferenceOpenHashSet;

public class WirelessClusterManager {

    private static final int MAX_SCANNED_NODES = 32768;
    private static final PhysicalClusterTracker<IGridNode, WirelessFrequency> TRACKER = new PhysicalClusterTracker<>(
        MAX_SCANNED_NODES);
    private static final PhysicalMeTopology TOPOLOGY = new PhysicalMeTopology();
    private static final Map<Cluster<IGridNode, WirelessFrequency>, State> STATES = new Reference2ObjectOpenHashMap<>();
    private static final Reference2LongOpenHashMap<IGridNode> RETRY_AFTER = new Reference2LongOpenHashMap<>();
    private static final Map<Cluster<IGridNode, WirelessFrequency>, Set<WirelessFrequency>> PAUSES = new Reference2ObjectOpenHashMap<>();
    private static final Map<Cluster<IGridNode, WirelessFrequency>, Set<IGridNode>> SAVED_ENTRANCES = new Reference2ObjectOpenHashMap<>();
    private static final VerifiedEntranceRecovery<IGridNode, WirelessFrequency> RECOVERY = new VerifiedEntranceRecovery<>();
    private static final ScanSchedule SCANS = new ScanSchedule();
    private static final WirelessTopologyWatch WATCH = new WirelessTopologyWatch();
    private static final Map<Cluster<IGridNode, WirelessFrequency>, WirelessNetworkStatistics> STATISTICS = new Reference2ObjectOpenHashMap<>();
    private static final Map<Cluster<IGridNode, WirelessFrequency>, Optional<IGridNode>> ANCHORS = new Reference2ObjectOpenHashMap<>();
    private static WirelessEntranceIndex entranceIndex = new WirelessEntranceIndex(TRACKER);

    private enum State {
        ACTIVE,
        CONFLICT,
        WAITING,
        PAUSED
    }

    @Desugar
    public record Summary(int clusters, int active, int conflicted, int waiting, boolean scanLimited) {}

    public static class ScanSchedule {

        private static final int IDLE_INTERVAL = 600;
        private static final int RETRY_INTERVAL = 20;
        private static final int MIN_INTERVAL = 10;
        private boolean dirty = true;
        private int remaining;
        private int cooldown;

        void invalidate() {
            dirty = true;
        }

        boolean pending() {
            return dirty;
        }

        boolean tick() {
            if (remaining > 0) remaining--;
            if (cooldown > 0) cooldown--;
            return dirty && cooldown == 0 || remaining == 0;
        }

        void beginScan() {
            dirty = false;
            remaining = IDLE_INTERVAL;
            cooldown = MIN_INTERVAL;
        }

        void retrySoon() {
            remaining = Math.min(remaining, RETRY_INTERVAL);
        }

        void clear() {
            dirty = true;
            remaining = 0;
            cooldown = 0;
        }
    }

    public static void invalidateTopology() {
        WirelessChannelManager.invalidateFrequencies();
        SCANS.invalidate();
    }

    public static void nodeChanged(IGridNode node) {
        if (node.getMachine() instanceof AccessorTileController && node.getGrid() != null
            && WirelessChannelManager.manages(node.getGrid())) {
            invalidateTopology();
            return;
        }
        WATCH.nodeChanged(node);
    }

    static void connectionChanged(IGridNode node) {
        WATCH.nodeChanged(node);
    }

    public static void refreshIfStale() {
        if (SCANS.pending()) refresh();
    }

    public static void tick() {
        STATISTICS.clear();
        RECOVERY.nextTick();
        WirelessConstructionSites.tick();
        if (SCANS.tick()) refresh();
        else {
            TOPOLOGY.beginScan();
            reconcile();
        }
    }

    public static void refresh() {
        refresh(List.of());
    }

    public static void refreshTarget(IGridNode target) {
        WirelessChannelManager.forgetUnloadedChunks();
        if (SCANS.pending()) refresh(List.of(target));
        else refreshAround(target);
        var cluster = TRACKER.clusterOf(target);
        if (cluster != null && cluster.limited()) throw new PhysicalClusterTracker.ScanLimitException();
    }

    // A local scan must preserve pending full scans and persistence seeds.
    private static void refreshAround(IGridNode target) {
        try (var ignored = WirelessLinkData.readBatch()) {
            TOPOLOGY.beginScan();
            var change = TRACKER.refreshAround(
                TOPOLOGY,
                List.of(target),
                node -> WirelessLinkPersistence.restore(node, TOPOLOGY),
                WirelessFrequencies::canonical);
            if (!reproduced(change)) SCANS.invalidate();
            publish(change);
        }
    }

    private static boolean reproduced(Change<IGridNode, WirelessFrequency> change) {
        return change.removed()
            .isEmpty()
            || change.removed()
                .size() == 1
                && change.added()
                    .size() == 1
                && change.removed()
                    .get(0)
                    .nodes()
                    .equals(
                        change.added()
                            .get(0)
                            .nodes());
    }

    private static void refresh(List<IGridNode> extraSeeds) {
        WirelessChannelManager.forgetUnloadedChunks();
        try (var ignored = WirelessLinkData.readBatch()) {
            SCANS.beginScan();
            TOPOLOGY.beginScan();
            List<IGridNode> seeds = new ObjectArrayList<>(WirelessLinkPersistence.seeds());
            if (WirelessLinkPersistence.hasPendingSeeds()) SCANS.retrySoon();
            seeds.addAll(extraSeeds);
            TRACKER.refresh(
                TOPOLOGY,
                seeds,
                node -> WirelessLinkPersistence.restore(node, TOPOLOGY),
                WirelessFrequencies::canonical);
            publishClusters();
        }
    }

    private static void publishClusters() {
        ANCHORS.clear();
        WirelessLinkPersistence.synchronize(TRACKER, TOPOLOGY);
        PAUSES.clear();
        SAVED_ENTRANCES.clear();
        for (var cluster : TRACKER.clusters()) updateSavedState(cluster);
        WATCH.update(TRACKER.clusters(), TOPOLOGY);
        reconcile();
        Set<IGridNode> retained = TRACKER.nodes();
        TOPOLOGY.retain(retained);
        RETRY_AFTER.keySet()
            .retainAll(retained);
    }

    private static void publish(Change<IGridNode, WirelessFrequency> change) {
        for (var cluster : change.removed()) {
            ANCHORS.remove(cluster);
            STATISTICS.remove(cluster);
            PAUSES.remove(cluster);
            SAVED_ENTRANCES.remove(cluster);
        }
        WirelessLinkPersistence.synchronize(change.added(), TRACKER, TOPOLOGY);
        for (var cluster : change.added()) {
            updateSavedState(cluster);
            WATCH.add(cluster, TOPOLOGY);
        }
        reconcile();
    }

    private static void updateSavedState(Cluster<IGridNode, WirelessFrequency> cluster) {
        PAUSES.put(cluster, WirelessLinkPersistence.pausedSources(cluster.nodes(), TOPOLOGY));
        SAVED_ENTRANCES.remove(cluster);
        if (cluster.frequencies()
            .size() == 1) {
            SAVED_ENTRANCES.put(
                cluster,
                WirelessLinkPersistence.savedEntrances(
                    cluster.nodes(),
                    cluster.frequencies()
                        .iterator()
                        .next(),
                    TOPOLOGY));
        }
    }

    private static void reconcile() {
        STATES.clear();
        boolean verified = WirelessChannelManager.entrancesVerified();
        // Tear down every conflicting entrance before trying to reconnect any source.
        for (Entrance entrance : WirelessChannelManager.entrances()) {
            Cluster<IGridNode, WirelessFrequency> cluster = TRACKER.clusterOf(entrance.targetNode());
            if (cluster == null || cluster.limited()
                || cluster.blocked()
                || cluster.conflicted()
                || paused(cluster, entrance.frequency())
                || !cluster.frequencies()
                    .contains(canonical(entrance.frequency()))
                || !verified && !entrance.isValid()) {
                WirelessChannelManager.disconnect(entrance.id());
            }
        }
        WirelessEntranceIndex entrances = entranceIndex;
        Set<Cluster<IGridNode, WirelessFrequency>> building = underConstruction();
        Set<WirelessFrequency> pendingRecovery = restoreSavedEntrances(entrances, building);
        for (Cluster<IGridNode, WirelessFrequency> cluster : TRACKER.clusters()) {
            if (cluster.frequencies()
                .isEmpty()) continue;
            if (cluster.limited()) {
                STATES.put(cluster, State.WAITING);
            } else if (cluster.conflicted()) {
                STATES.put(cluster, State.CONFLICT);
            } else if (cluster.blocked()) {
                STATES.put(cluster, State.WAITING);
            } else if (paused(
                cluster,
                cluster.frequencies()
                    .iterator()
                    .next())) {
                        STATES.put(cluster, State.PAUSED);
                    } else {
                        restoreEntrance(cluster, pendingRecovery, entrances, building);
                    }
        }
        var targets = new ObjectArrayList<Cluster<IGridNode, WirelessFrequency>>();
        for (var cluster : TRACKER.clusters()) {
            if (!cluster.limited() && STATES.get(cluster) != State.PAUSED
                && Collections.disjoint(cluster.frequencies(), pendingRecovery)
                && !building.contains(cluster)) {
                targets.add(cluster);
            }
        }
        AutomaticWirelessEntrances.refresh(targets, TOPOLOGY, entrances);
        TOPOLOGY.beginScan();
    }

    private static Set<Cluster<IGridNode, WirelessFrequency>> underConstruction() {
        if (!WirelessConstructionSites.any()) return Set.of();
        Set<Cluster<IGridNode, WirelessFrequency>> result = new ReferenceOpenHashSet<>();
        for (var cluster : TRACKER.clusters()) {
            if (cluster.frequencies()
                .isEmpty()) continue;
            for (IGridNode node : cluster.nodes()) {
                if (WirelessConstructionSites.contains(TOPOLOGY.nodeAddress(node))) {
                    result.add(cluster);
                    break;
                }
            }
        }
        return result;
    }

    private static Set<WirelessFrequency> restoreSavedEntrances(WirelessEntranceIndex entrances,
        Set<Cluster<IGridNode, WirelessFrequency>> building) {
        List<Candidate<IGridNode, WirelessFrequency>> candidates = new ObjectArrayList<>();
        for (var cluster : TRACKER.clusters()) {
            if (cluster.limited() || cluster.blocked()
                || building.contains(cluster)
                || cluster.frequencies()
                    .size() != 1)
                continue;
            WirelessFrequency source = cluster.frequencies()
                .iterator()
                .next();
            if (paused(cluster, source)) continue;
            for (IGridNode node : SAVED_ENTRANCES.getOrDefault(cluster, Set.of())) {
                if (hasEntrance(node, source, entrances)) continue;
                candidates.add(new Candidate<>(node, source));
            }
        }
        if (candidates.size() > 1) candidates.sort(
            Comparator.comparing(
                candidate -> TOPOLOGY.nodeAddress(candidate.node()),
                Comparator.nullsLast(
                    Comparator.comparingInt(Address::dimension)
                        .thenComparing(Address.POSITION_ORDER))));
        return RECOVERY.restore(
            candidates,
            candidate -> TOPOLOGY.isLive(candidate.node()) && TOPOLOGY.entranceAddress(candidate.node()) != null
                && !candidate.node()
                    .hasFlag(GridFlags.CANNOT_CARRY),
            candidate -> hasEntrance(candidate.node(), candidate.source(), entrances),
            WirelessClusterManager::sourceReady,
            candidate -> {
                Address target = TOPOLOGY.entranceAddress(candidate.node());
                if (target == null || target.node() != candidate.node()) return Result.REJECTED;
                IGridNode sourceNode = controllerNode(candidate.source());
                IGrid grid = sourceNode == null ? null : sourceNode.getGrid();
                if (grid == null) return Result.WAITING;
                IPathingGrid path = grid.getCache(IPathingGrid.class);
                if (path.isNetworkBooting() || path.getControllerState() != ControllerState.CONTROLLER_ONLINE)
                    return Result.WAITING;
                try {
                    WirelessChannelManager.connect(candidate.source(), target);
                    return Result.CONNECTED;
                } catch (IllegalArgumentException | FailedConnection unavailable) {
                    // Keep saved hints through temporary source/security failures; other entries can still recover.
                    return Result.REJECTED;
                }
            });
    }

    private static boolean hasEntrance(IGridNode node, WirelessFrequency source, WirelessEntranceIndex entrances) {
        for (Entrance entrance : entrances.atNode(node)) {
            if (same(entrance.frequency(), source) && entrance.isLive()) return true;
        }
        return false;
    }

    private static boolean sourceReady(WirelessFrequency source) {
        IGridNode node = controllerNode(source);
        IGrid grid = node == null ? null : node.getGrid();
        return grid != null && !AutomaticWirelessEntrances.hasPendingTrial(grid)
            && AutomaticWirelessEntrances.isSettled(grid.getCache(IPathingGrid.class));
    }

    private static void restoreEntrance(Cluster<IGridNode, WirelessFrequency> cluster,
        Set<WirelessFrequency> pendingRecovery, WirelessEntranceIndex entrances,
        Set<Cluster<IGridNode, WirelessFrequency>> building) {
        WirelessFrequency source = cluster.frequencies()
            .iterator()
            .next();
        for (Entrance entrance : entrances.forCluster(cluster)) {
            if (same(entrance.frequency(), source) && entrance.isLive()) {
                STATES.put(cluster, State.ACTIVE);
                return;
            }
        }
        STATES.put(cluster, State.WAITING);
        if (pendingRecovery.contains(source) || building.contains(cluster)) return;
        IGridNode sourceNode = controllerNode(source);
        if (sourceNode == null) return;
        IGrid grid = sourceNode.getGrid();
        if (grid == null) return;
        IPathingGrid path = grid.getCache(IPathingGrid.class);
        if (!AutomaticWirelessEntrances.isSettled(path)) return;
        // Legacy saves or surviving children without a valid hint still need an initial entrance.
        IGridNode anchor = cluster.nodes()
            .stream()
            .filter(
                node -> !node.hasFlag(GridFlags.CANNOT_CARRY) && TOPOLOGY.isLive(node)
                    && TOPOLOGY.entranceAddress(node) != null)
            .min(
                Comparator.comparingInt(PhysicalMeTopology::entranceRank)
                    .thenComparing(TOPOLOGY::entranceAddress, Address.POSITION_ORDER))
            .orElse(null);
        if (anchor == null) return;
        long now = sourceNode.getWorld()
            .getTotalWorldTime();
        if (now < RETRY_AFTER.getOrDefault(anchor, Long.MIN_VALUE)) return;
        try {
            WirelessChannelManager.connect(source, TOPOLOGY.entranceAddress(anchor));
            RETRY_AFTER.removeLong(anchor);
            STATES.put(cluster, State.ACTIVE);
        } catch (IllegalArgumentException | FailedConnection unavailable) {
            // AE2 may still be repathing after a conflict or reject a security/foreign bridge connection.
            // Retain the claim and retry in one second; do not throw security exceptions on every server tick.
            RETRY_AFTER.put(anchor, now + 20);
        }
    }

    private static boolean paused(Cluster<IGridNode, WirelessFrequency> cluster, WirelessFrequency source) {
        return PAUSES.getOrDefault(cluster, Set.of())
            .contains(canonical(source));
    }

    public static List<ClusterView> links(WirelessFrequency source) {
        try (var ignored = WirelessLinkData.readBatch()) {
            source = canonical(source);
            List<ClusterView> result = new ObjectArrayList<>();
            for (var cluster : TRACKER.clusters()) {
                if (!cluster.frequencies()
                    .contains(source)) continue;
                IGridNode anchor = ANCHORS.computeIfAbsent(cluster, WirelessClusterManager::findAnchor)
                    .orElse(null);
                if (anchor == null) continue;
                result.add(
                    new ClusterView(
                        TOPOLOGY.entranceAddress(anchor),
                        anchor,
                        WirelessLinkPersistence.names(cluster.nodes()),
                        cluster.conflicted(),
                        paused(cluster, source),
                        viewState(cluster, source),
                        entranceCount(cluster, source),
                        statistics(cluster),
                        cluster.nodes()));
            }
            result.sort(
                Comparator.comparing(ClusterView::statistics, WirelessNetworkStatistics.DISPLAY_ORDER)
                    .thenComparing(
                        view -> view.target()
                            .toString()));
            return result;
        }
    }

    @Desugar
    public record LinkState(Cluster<IGridNode, WirelessFrequency> cluster, String state, int entrances,
        WirelessNetworkStatistics statistics) {}

    public static List<LinkState> viewStates(WirelessFrequency source) {
        source = canonical(source);
        List<LinkState> result = new ObjectArrayList<>();
        for (var cluster : TRACKER.clusters()) {
            if (!cluster.frequencies()
                .contains(source)) continue;
            result.add(
                new LinkState(
                    cluster,
                    viewState(cluster, source),
                    entranceCount(cluster, source),
                    statistics(cluster)));
        }
        return List.copyOf(result);
    }

    private static int entranceCount(Cluster<IGridNode, WirelessFrequency> cluster, WirelessFrequency source) {
        int count = 0;
        for (Entrance entrance : entranceIndex.forCluster(cluster)) {
            if (same(entrance.frequency(), source) && entrance.isLive()) count++;
        }
        return count;
    }

    private static String viewState(Cluster<IGridNode, WirelessFrequency> cluster, WirelessFrequency source) {
        if (cluster.limited()) return "limited";
        if (paused(cluster, source)) return "paused";
        return switch (STATES.getOrDefault(cluster, State.WAITING)) {
            case ACTIVE -> "active";
            case CONFLICT -> "conflict";
            case WAITING -> "waiting";
            case PAUSED -> "paused";
        };
    }

    private static WirelessNetworkStatistics statistics(Cluster<IGridNode, WirelessFrequency> cluster) {
        return STATISTICS.computeIfAbsent(
            cluster,
            measured -> WirelessNetworkStatistics.measure(measured.nodes(), WirelessChannelManager.channelsEnabled()));
    }

    private static Optional<IGridNode> findAnchor(Cluster<IGridNode, WirelessFrequency> cluster) {
        IGridNode anchor = null;
        String anchorKey = null;
        for (IGridNode node : cluster.nodes()) {
            Address address = TOPOLOGY.entranceAddress(node);
            if (address == null) continue;
            String key = address.toString();
            if (anchorKey == null || key.compareTo(anchorKey) < 0) {
                anchor = node;
                anchorKey = key;
            }
        }
        return Optional.ofNullable(anchor);
    }

    public static boolean setPaused(WirelessFrequency source, IWirelessLinkView view, boolean paused) {
        try (var ignored = WirelessLinkData.readBatch()) {
            var cluster = linkedCluster(source, view);
            if (cluster == null) return false;
            if (!cluster.nodes()
                .equals(view.members()) || paused(cluster, source) != view.paused())
                throw new IllegalStateException("The displayed cluster changed; refresh before editing.");
            WirelessLinkPersistence.setPaused(cluster.nodes(), source, paused, TOPOLOGY);
            // Pause flags and virtual edges do not change the validated physical membership.
            updateSavedState(cluster);
            TOPOLOGY.beginScan();
            reconcile();
            return true;
        }
    }

    public static List<IWirelessLinkView> entranceLinks(WirelessFrequency source, ClusterView cluster) {
        List<IWirelessLinkView> result = new ArrayList<>();
        for (Entrance entrance : WirelessChannelManager.entrances()) {
            if (same(entrance.frequency(), source) && entrance.isLive()
                && cluster.members()
                    .contains(entrance.targetNode())) {
                boolean stable = WirelessNetworkStatistics.channelsStable(entrance.sourceNode())
                    && WirelessNetworkStatistics.channelsStable(entrance.targetNode());
                result.add(
                    new EntranceView(
                        cluster,
                        entrance.target(),
                        entrance.targetNode(),
                        stable ? OptionalInt.of(
                            entrance.connection()
                                .getUsedChannels())
                            : OptionalInt.empty()));
            }
        }
        result.sort(
            Comparator.comparing(
                view -> view.target()
                    .toString()));
        // Keep the physical cluster actionable when pausing removes all runtime entrances.
        return result.isEmpty() ? ImmutableCollections.listOf(cluster) : result;
    }

    public static boolean isLinked(WirelessFrequency source, IGridNode target) {
        Cluster<IGridNode, WirelessFrequency> cluster = TRACKER.clusterOf(target);
        return cluster != null && cluster.frequencies()
            .contains(canonical(source));
    }

    public static boolean isCurrentLink(WirelessFrequency source, IWirelessLinkView view) {
        if (view.target()
            .node() != view.node()) return false;
        var cluster = linkedCluster(source, view);
        return cluster != null && cluster.nodes()
            .equals(view.members());
    }

    public static boolean rename(WirelessFrequency source, IWirelessLinkView view, String name,
        Predicate<IGridNode> canRename) {
        try (var ignored = WirelessLinkData.readBatch()) {
            if (!isCurrentLink(source, view) || !WirelessLinkPersistence.names(view.members())
                .equals(view.deviceNames())) throw new IllegalStateException("The displayed cluster changed");
            return WirelessLinkPersistence.rename(view.deviceNames(), name, TOPOLOGY, canRename);
        }
    }

    private static Cluster<IGridNode, WirelessFrequency> linkedCluster(WirelessFrequency source,
        IWirelessLinkView view) {
        refreshTarget(view.node());
        var cluster = TRACKER.clusterOf(view.node());
        return cluster != null && cluster.frequencies()
            .contains(canonical(source)) ? cluster : null;
    }

    public static Address deviceAddress(IGridNode node) {
        return TOPOLOGY.nodeAddress(node);
    }

    public static List<Address> highlight(IWirelessLinkView view) {
        return (view instanceof EntranceView ? Stream.of(view.target())
            : view.members()
                .stream()
                .map(TOPOLOGY::nodeAddress)).filter(Objects::nonNull)
                    .map(Address::withoutSide)
                    .distinct()
                    .collect(Collectors.toList());
    }

    static PreparedLink prepareLink(WirelessFrequency source, Address target) {
        IGridNode node = target.node();
        if (node == null) throw new IllegalArgumentException("Target ME node is unavailable.");
        refreshTarget(node);
        return new PreparedLink(WirelessFrequencies.upgrade(source), target, node, TRACKER.clusterOf(node));
    }

    public static class PreparedLink {

        private final WirelessFrequency source;
        private final Address target;
        private final IGridNode node;
        private final Cluster<IGridNode, WirelessFrequency> cluster;
        private boolean consumed;

        private PreparedLink(WirelessFrequency source, Address target, IGridNode node,
            Cluster<IGridNode, WirelessFrequency> cluster) {
            this.source = source;
            this.target = target;
            this.node = node;
            this.cluster = cluster;
        }

        boolean linked() {
            return cluster != null && cluster.frequencies()
                .contains(canonical(source));
        }

        List<Address> internalAddresses() {
            if (cluster == null) return List.of();
            List<Address> addresses = new ObjectArrayList<>(
                cluster.nodes()
                    .size());
            for (IGridNode member : cluster.nodes()) {
                Address address = TOPOLOGY.entranceAddress(member);
                if (address != null) addresses.add(address);
            }
            return addresses;
        }

        private void consume() {
            if (consumed || target.node() != node || TRACKER.clusterOf(node) != cluster)
                throw new IllegalStateException("The prepared physical cluster changed.");
            consumed = true;
        }

        private void requireLinkable() {
            if (cluster == null || cluster.blocked())
                throw new IllegalArgumentException("A physical cluster containing a controller cannot be linked.");
            if (cluster.conflicted() || !cluster.frequencies()
                .isEmpty() && !linked())
                throw new IllegalArgumentException(
                    "This cluster belongs to another frequency. Disconnect that frequency first.");
            if (paused(cluster, source))
                throw new IllegalStateException("This cluster is paused in the frequency card GUI.");
        }

        int connect() throws FailedConnection {
            consume();
            requireLinkable();
            // Commit provenance only after AE accepts the connection. Virtual edges cannot change physical membership.
            int id = WirelessChannelManager.connect(source, target);
            TRACKER.link(cluster, source, WirelessFrequencies::canonical);
            commit();
            return id;
        }

        boolean claim() {
            consume();
            if (linked()) return false;
            requireLinkable();
            TRACKER.link(cluster, source, WirelessFrequencies::canonical);
            commit();
            return true;
        }

        boolean disconnect() {
            consume();
            if (!linked()) return false;
            TRACKER.unlink(cluster, source, WirelessFrequencies::canonical);
            for (Entrance entrance : WirelessChannelManager.entrances()) {
                if (same(entrance.frequency(), source) && cluster.nodes()
                    .contains(entrance.targetNode())) WirelessChannelManager.disconnect(entrance.id());
            }
            commit();
            return true;
        }

        private void commit() {
            publish(TRACKER.commitClaims(cluster, WirelessFrequencies::canonical));
        }
    }

    public static Summary summary(WirelessFrequency source) {
        source = canonical(source);
        boolean scanLimited = false;
        int clusters = 0, active = 0, conflicted = 0, waiting = 0;
        for (Cluster<IGridNode, WirelessFrequency> cluster : TRACKER.clusters()) {
            if (!cluster.frequencies()
                .contains(source)) continue;
            clusters++;
            scanLimited |= cluster.limited();
            State state = STATES.getOrDefault(cluster, State.WAITING);
            switch (state) {
                case ACTIVE -> active++;
                case CONFLICT -> conflicted++;
                case WAITING, PAUSED -> waiting++;
            }
        }
        return new Summary(clusters, active, conflicted, waiting, scanLimited);
    }

    public static boolean forgetTargets(Predicate<Address> removed) {
        boolean tracked = false;
        for (IGridNode node : TRACKER.nodes()) {
            if (TOPOLOGY.matches(node, removed)) {
                tracked = true;
                break;
            }
        }
        boolean forgotten = TRACKER.forget(node -> TOPOLOGY.matches(node, removed));
        forgotten |= WirelessLinkPersistence.forget(removed);
        return tracked || forgotten;
    }

    public static void clear() {
        entranceIndex = new WirelessEntranceIndex(TRACKER);
        STATISTICS.clear();
        WATCH.clear();
        SCANS.clear();
        TRACKER.clear();
        TOPOLOGY.clear();
        STATES.clear();
        RETRY_AFTER.clear();
        ANCHORS.clear();
        PAUSES.clear();
        SAVED_ENTRANCES.clear();
        RECOVERY.clear();
        AutomaticWirelessEntrances.clear();
        WirelessLinkPersistence.clear();
        WirelessConstructionSites.clear();
    }
}
