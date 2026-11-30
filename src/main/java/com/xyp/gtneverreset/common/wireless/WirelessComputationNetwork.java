package com.xyp.gtneverreset.common.wireless;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraftforge.common.DimensionManager;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.util.GTUtility;
import gregtech.common.misc.spaceprojects.SpaceProjectManager;
import tectech.mechanics.dataTransport.QuantumDataPacket;
import tectech.thing.metaTileEntity.hatch.MTEHatchDataInput;
import tectech.thing.metaTileEntity.hatch.MTEHatchDataOutput;

public final class WirelessComputationNetwork extends WorldSavedData {

    private static final String DATA_NAME = "GTNR_WirelessComputation";
    private static final Overview EMPTY_OVERVIEW = new Overview(0, 0, 0, 0, 0, 0, 0);
    private static final PoolOverview EMPTY_POOL = new PoolOverview(0, 0, 0, 0);
    private static final WirelessComputationAllocator.Receiver DEFAULT_RECEIVER_SETTINGS = new WirelessComputationAllocator.Receiver(
        0,
        Integer.MAX_VALUE);
    private static WirelessComputationNetwork instance;

    private final Map<UUID, OwnerLinks> linksByOwner = new HashMap<>();
    private final Map<UUID, Link> linksById = new HashMap<>();
    private final Map<Position, Link> linksByPosition = new HashMap<>();
    private final Map<Position, Set<Link>> linksByController = new HashMap<>();
    private final Map<UUID, Map<UUID, SourceAccess>> accessBySource = new HashMap<>();
    private final Map<UUID, Cycle> active = new HashMap<>();
    private final Map<UUID, PoolOverview> poolOverviews = new HashMap<>();
    private long cycle;

    public WirelessComputationNetwork(String name) {
        super(name);
    }

    public static WirelessComputationNetwork get() {
        if (instance != null) return instance;
        World world = DimensionManager.getWorld(0);
        if (world == null || world.isRemote || world.mapStorage == null) return null;
        instance = (WirelessComputationNetwork) world.mapStorage.loadData(WirelessComputationNetwork.class, DATA_NAME);
        if (instance == null) {
            instance = new WirelessComputationNetwork(DATA_NAME);
            world.mapStorage.setData(DATA_NAME, instance);
        }
        return instance;
    }

    public static void clear() {
        instance = null;
    }

    public static boolean supports(IGregTechTileEntity tile) {
        var hatch = tile.getMetaTileEntity();
        return hatch instanceof WirelessComputationEndpoint
            && (hatch.getClass() == MTEHatchDataInput.class || hatch.getClass() == MTEHatchDataOutput.class);
    }

    public static boolean isBound(IGregTechTileEntity tile) {
        return boundLink(tile) != null;
    }

    public static void onRemoved(IGregTechTileEntity tile) {
        Link link = registeredLink(tile);
        if (link == null) return;
        instance.removeIndex(link);
        instance.markDirty();
    }

    public static void structureChecked(MTEMultiBlockBase controller, IGregTechTileEntity base,
        Set<IGregTechTileEntity> hatches, boolean formed) {
        World world = serverWorld(base);
        if (world == null) return;
        var network = get();
        if (network == null) return;
        Position position = new Position(base);
        Set<Link> previous = network.linksByController.get(position);
        if (previous == null && (hatches.isEmpty() || !formed)) return;
        if (world.getTileEntity(position.x, position.y, position.z) != base) return;

        var affected = new HashMap<Link, IGregTechTileEntity>();
        for (IGregTechTileEntity hatch : hatches) {
            Link link = boundLink(hatch);
            if (link != null) affected.put(link, hatch);
        }
        if (previous != null) {
            for (Link link : previous) {
                Position hatch = link.position;
                // GregTech can skip unloaded chunks when rechecking an already formed structure.
                if (!affected.containsKey(link) && world.blockExists(hatch.x, hatch.y, hatch.z)) {
                    affected.put(link, loadedTile(link));
                }
            }
        }
        var checked = new Controller(position, base.getMetaTileID());
        for (var entry : affected.entrySet()) {
            Link link = entry.getKey();
            IGregTechTileEntity hatch = entry.getValue();
            boolean registered = hatch != null && hatches.contains(hatch)
                && (formed || checked.equals(link.controller));
            network.setController(link, controllerFor(hatch, controller, registered));
        }
    }

    public static void controllerRemoved(IGregTechTileEntity base) {
        if (serverWorld(base) == null) return;
        var network = get();
        if (network == null) return;
        Set<Link> links = network.linksByController.get(new Position(base));
        if (links == null) return;
        for (Link link : List.copyOf(links)) network.setController(link, null);
    }

    public static boolean offer(IGregTechTileEntity tile, QuantumDataPacket packet) {
        Link link = boundLink(tile);
        if (link == null || !link.sender) return false;
        Cycle current = instance.active.computeIfAbsent(link.owner, ignored -> new Cycle());
        if (packet != null && packet.getContent() > 0 && packet.check()) {
            current.sources.put(link.id, new Source(link, tile, packet));
        } else {
            current.sources.putIfAbsent(link.id, new Source(link, tile, null));
        }
        return true;
    }

    public static boolean observe(IGregTechTileEntity tile) {
        Link link = boundLink(tile);
        if (link == null || link.sender) return false;
        instance.active.computeIfAbsent(link.owner, ignored -> new Cycle()).receivers
            .put(link.id, new Receiver(link, tile));
        return true;
    }

    public static void finishCycle() {
        if (instance == null) return;
        var network = instance;
        network.cycle++;
        network.poolOverviews.clear();
        if (network.active.isEmpty()) return;
        var pools = new HashMap<UUID, TransferPool>();
        for (var entry : network.active.entrySet()) {
            UUID owner = entry.getKey();
            if (!network.linksByOwner.containsKey(owner)) continue;
            UUID team = teamSource(owner);
            Cycle current = entry.getValue();
            for (Source source : current.sources.values()) {
                if (source.tile.isDead() || boundLink(source.tile) != source.link) continue;
                UUID pool = network.activeSource(owner, team, source.link.source);
                network.recordRate(source.link, pool == null ? 0 : source.remaining);
                if (pool != null) pools.computeIfAbsent(pool, ignored -> new TransferPool())
                    .addSource(source);
            }
            for (Receiver receiver : current.receivers.values()) {
                if (receiver.tile.isDead() || boundLink(receiver.tile) != receiver.link) continue;
                UUID pool = network.activeSource(owner, team, receiver.link.source);
                if (pool == null) network.deliver(receiver, null);
                else pools.computeIfAbsent(pool, ignored -> new TransferPool())
                    .addReceiver(receiver);
            }
        }
        pools.forEach((source, pool) -> network.poolOverviews.put(source, network.distribute(pool)));
        network.active.clear();
    }

    public boolean toggle(BaseMetaTileEntity tile, UUID owner) {
        return toggle(tile, owner, null);
    }

    public boolean toggle(BaseMetaTileEntity tile, UUID owner, UUID selectedSource) {
        if (owner == null || tile.isClientSide()
            || tile.isDead()
            || !supports(tile)
            || !owner.equals(tile.getOwnerUuid())) return false;
        Link previous = boundLink(tile);
        if (previous != null) {
            if (!previous.owner.equals(owner)) return false;
            remove(owner, previous.id);
            return false;
        }
        if (activeSource(owner, selectedSource) == null) return false;
        Position position = new Position(tile);
        Link stale = linksByPosition.get(position);
        if (stale != null) removeIndex(stale);
        var hatch = tile.getMetaTileEntity();
        Link link = new Link(
            UUID.randomUUID(),
            owner,
            selectedSource,
            position,
            hatch.getClass() == MTEHatchDataOutput.class);
        link.controller = controllerFor(tile, null, false);
        addIndex(link);
        ((WirelessComputationEndpoint) hatch).gtnr$setComputationLink(link.id);
        tile.markDirty();
        markDirty();
        return true;
    }

    public List<Link> links(UUID owner) {
        OwnerLinks links = linksByOwner.get(owner);
        return links == null ? List.of() : links.ordered();
    }

    public Overview overview(UUID owner) {
        OwnerLinks links = linksByOwner.get(owner);
        return links == null ? EMPTY_OVERVIEW : links.overview(cycle);
    }

    public PoolOverview poolOverview(UUID source) {
        return poolOverviews.getOrDefault(source, EMPTY_POOL);
    }

    public static UUID teamSource(UUID owner) {
        return owner == null ? null : SpaceProjectManager.getLeader(owner);
    }

    public UUID activeSource(UUID owner, UUID selectedSource) {
        return activeSource(owner, teamSource(owner), selectedSource);
    }

    public List<UUID> sources(UUID owner) {
        UUID team = teamSource(owner);
        Set<UUID> sources = new HashSet<>();
        linksByOwner.forEach((player, links) -> {
            if (links.senders == 0) return;
            UUID source = teamSource(player);
            if (isCurrentLeader(source)) sources.add(source);
        });
        accessBySource.forEach(
            (source, users) -> { if (users.containsKey(owner) && isCurrentLeader(source)) sources.add(source); });
        sources.remove(team);
        var sorted = new ArrayList<>(sources);
        sorted.sort(UUID::compareTo);
        if (team != null) sorted.add(0, team);
        return sorted;
    }

    public SourceAccess sourceAccess(UUID owner, UUID source) {
        return sourceAccess(owner, teamSource(owner), source);
    }

    public boolean requestAccess(UUID owner, UUID source) {
        if (sourceAccess(owner, source) != SourceAccess.AVAILABLE || !hasRegisteredSender(source)) return false;
        accessBySource.computeIfAbsent(source, ignored -> new LinkedHashMap<>())
            .put(owner, SourceAccess.PENDING);
        markDirty();
        return true;
    }

    public List<UUID> pendingRequests(UUID sourceLeader) {
        return usersWithAccess(sourceLeader, SourceAccess.PENDING);
    }

    public List<UUID> approvedUsers(UUID sourceLeader) {
        return usersWithAccess(sourceLeader, SourceAccess.AUTHORIZED);
    }

    public boolean respondToRequest(UUID sourceLeader, UUID requester, boolean approve) {
        return updateAccess(sourceLeader, requester, SourceAccess.PENDING, approve ? SourceAccess.AUTHORIZED : null);
    }

    public boolean revokeAccess(UUID sourceLeader, UUID requester) {
        return updateAccess(sourceLeader, requester, SourceAccess.AUTHORIZED, null);
    }

    public long completedCycle() {
        return cycle;
    }

    public boolean configure(UUID owner, UUID id, int priority, int limit) {
        Link link = linksById.get(id);
        if (link == null || link.sender || !link.owner.equals(owner) || limit < 0) return false;
        if (link.priority() != priority || link.limit() != limit) {
            link.settings = receiverSettings(priority, limit);
            markDirty();
        }
        return true;
    }

    public int resetReceivers(UUID owner) {
        OwnerLinks links = linksByOwner.get(owner);
        if (links == null) return 0;
        int changed = 0;
        for (Link link : links.byId.values()) {
            if (link.sender || link.settings == DEFAULT_RECEIVER_SETTINGS) continue;
            link.settings = DEFAULT_RECEIVER_SETTINGS;
            changed++;
        }
        if (changed > 0) markDirty();
        return changed;
    }

    public void remove(UUID owner, UUID id) {
        Link link = linksById.get(id);
        if (link == null || !link.owner.equals(owner)) return;
        BaseMetaTileEntity tile = loadedTile(link);
        if (tile != null) {
            ((WirelessComputationEndpoint) tile.getMetaTileEntity()).gtnr$setComputationLink(null);
            tile.markDirty();
        }
        removeIndex(link);
        markDirty();
    }

    public boolean wasLoaded(Link link) {
        return link.lastCycle == cycle;
    }

    public long rate(Link link) {
        return wasLoaded(link) ? link.rate : 0;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        NBTTagList list = tag.getTagList("links", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound nbt = list.getCompoundTagAt(i);
            UUID id = WirelessPowerSavedData.uuid(nbt, "id");
            UUID owner = WirelessPowerSavedData.uuid(nbt, "owner");
            UUID source = WirelessPowerSavedData.uuid(nbt, "source");
            var position = new Position(
                nbt.getInteger("dimension"),
                nbt.getInteger("x"),
                nbt.getInteger("y"),
                nbt.getInteger("z"));
            if (id == null || owner == null
                || (nbt.hasKey("source") && source == null)
                || linksById.containsKey(id)
                || linksByPosition.containsKey(position)) continue;
            Link link = new Link(id, owner, source, position, nbt.getBoolean("sender"));
            link.settings = receiverSettings(
                nbt.getInteger("priority"),
                nbt.hasKey("limit") ? Math.max(0, nbt.getInteger("limit")) : DEFAULT_RECEIVER_SETTINGS.limit());
            var controller = nbt.getCompoundTag("controller");
            if (controller.getInteger("metaId") > 0) {
                link.controller = new Controller(
                    new Position(
                        position.dimension,
                        controller.getInteger("x"),
                        controller.getInteger("y"),
                        controller.getInteger("z")),
                    controller.getInteger("metaId"));
            }
            addIndex(link);
        }
        NBTTagList access = tag.getTagList("sourceAccess", 10);
        for (int i = 0; i < access.tagCount(); i++) {
            NBTTagCompound entry = access.getCompoundTagAt(i);
            UUID source = WirelessPowerSavedData.uuid(entry, "source");
            UUID user = WirelessPowerSavedData.uuid(entry, "user");
            if (source == null || user == null || source.equals(user)) continue;
            accessBySource.computeIfAbsent(source, ignored -> new LinkedHashMap<>())
                .putIfAbsent(user, entry.getBoolean("approved") ? SourceAccess.AUTHORIZED : SourceAccess.PENDING);
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        for (OwnerLinks links : linksByOwner.values()) {
            for (Link link : links.byId.values()) {
                NBTTagCompound nbt = new NBTTagCompound();
                nbt.setString("id", link.id.toString());
                nbt.setString("owner", link.owner.toString());
                if (link.source != null) nbt.setString("source", link.source.toString());
                nbt.setInteger("dimension", link.position.dimension);
                nbt.setInteger("x", link.position.x);
                nbt.setInteger("y", link.position.y);
                nbt.setInteger("z", link.position.z);
                nbt.setBoolean("sender", link.sender);
                nbt.setInteger("priority", link.priority());
                nbt.setInteger("limit", link.limit());
                if (link.controller != null) {
                    var controller = new NBTTagCompound();
                    controller.setInteger("metaId", link.controller.metaId);
                    controller.setInteger("x", link.controller.position.x);
                    controller.setInteger("y", link.controller.position.y);
                    controller.setInteger("z", link.controller.position.z);
                    nbt.setTag("controller", controller);
                }
                list.appendTag(nbt);
            }
        }
        tag.setTag("links", list);
        NBTTagList access = new NBTTagList();
        accessBySource.forEach((source, users) -> users.forEach((user, state) -> {
            var entry = new NBTTagCompound();
            entry.setString("source", source.toString());
            entry.setString("user", user.toString());
            entry.setBoolean("approved", state == SourceAccess.AUTHORIZED);
            access.appendTag(entry);
        }));
        tag.setTag("sourceAccess", access);
    }

    private UUID activeSource(UUID owner, UUID team, UUID selectedSource) {
        if (selectedSource == null) return team;
        return sourceAccess(owner, team, selectedSource) == SourceAccess.AUTHORIZED ? selectedSource : null;
    }

    private SourceAccess sourceAccess(UUID owner, UUID team, UUID source) {
        if (owner == null || source == null) return SourceAccess.UNAVAILABLE;
        if (source.equals(team)) return SourceAccess.AUTHORIZED;
        if (!isCurrentLeader(source)) return SourceAccess.UNAVAILABLE;
        var users = accessBySource.get(source);
        return users == null ? SourceAccess.AVAILABLE : users.getOrDefault(owner, SourceAccess.AVAILABLE);
    }

    private static boolean isCurrentLeader(UUID source) {
        return source != null && SpaceProjectManager.isInTeam(source) && source.equals(teamSource(source));
    }

    private boolean hasRegisteredSender(UUID source) {
        for (var entry : linksByOwner.entrySet()) {
            if (entry.getValue().senders > 0 && source.equals(teamSource(entry.getKey()))) return true;
        }
        return false;
    }

    private List<UUID> usersWithAccess(UUID source, SourceAccess state) {
        if (!isCurrentLeader(source)) return List.of();
        var users = accessBySource.get(source);
        if (users == null) return List.of();
        var result = new ArrayList<UUID>();
        users.forEach((user, access) -> { if (access == state) result.add(user); });
        return result;
    }

    private boolean updateAccess(UUID source, UUID user, SourceAccess expected, SourceAccess updated) {
        if (user == null || !isCurrentLeader(source)) return false;
        var users = accessBySource.get(source);
        if (users == null || users.get(user) != expected) return false;
        if (updated == null) {
            users.remove(user);
            if (users.isEmpty()) accessBySource.remove(source);
        } else {
            users.put(user, updated);
        }
        markDirty();
        return true;
    }

    private PoolOverview distribute(TransferPool pool) {
        int[] shares = WirelessComputationAllocator.allocate(pool.supplied, pool.settings, cycle);
        long delivered = 0;
        for (int i = 0; i < shares.length; i++) {
            delivered += deliver(pool.receivers.get(i), takeWithTrace(pool.sources, shares[i]));
        }
        return new PoolOverview(pool.senders, pool.receivers.size(), pool.supplied, delivered);
    }

    private long deliver(Receiver receiver, QuantumDataPacket packet) {
        long received = packet == null ? 0 : packet.getContent();
        recordRate(receiver.link, received);
        ((WirelessComputationEndpoint) receiver.tile.getMetaTileEntity()).gtnr$receiveComputation(packet);
        return received;
    }

    private void recordRate(Link link, long amount) {
        link.updateRate(cycle, amount);
        linksByOwner.get(link.owner)
            .record(cycle, link.sender, amount);
    }

    private static WirelessComputationAllocator.Receiver receiverSettings(int priority, int limit) {
        return priority == DEFAULT_RECEIVER_SETTINGS.priority() && limit == DEFAULT_RECEIVER_SETTINGS.limit()
            ? DEFAULT_RECEIVER_SETTINGS
            : new WirelessComputationAllocator.Receiver(priority, limit);
    }

    private static Link boundLink(IGregTechTileEntity tile) {
        Link link = registeredLink(tile);
        return link != null && link.owner.equals(tile.getOwnerUuid()) ? link : null;
    }

    private static World serverWorld(IGregTechTileEntity tile) {
        if (tile == null || tile.isClientSide()) return null;
        World world = tile.getWorld();
        return world != null && DimensionManager.getWorld(world.provider.dimensionId) == world ? world : null;
    }

    private static Controller controllerFor(IGregTechTileEntity hatch, MTEMultiBlockBase checked,
        boolean checkedRegistered) {
        if (hatch == null || !(hatch.getMetaTileEntity() instanceof WirelessHatchOwner owner)) return null;
        IGregTechTileEntity selected = null;
        for (MTEMultiBlockBase controller : owner.wirelessFrequency$getControllers()) {
            if (controller == checked ? !checkedRegistered : !controller.mMachine) continue;
            if (selected != null) return null;
            selected = controller.getBaseMetaTileEntity();
        }
        return selected == null ? null : new Controller(new Position(selected), selected.getMetaTileID());
    }

    private static Link registeredLink(IGregTechTileEntity tile) {
        if (tile == null || tile.isClientSide()
            || !(tile.getMetaTileEntity() instanceof WirelessComputationEndpoint endpoint)) return null;
        UUID id = endpoint.gtnr$computationLink();
        if (id == null) return null;
        WirelessComputationNetwork network = get();
        if (network == null) return null;
        Link link = network.linksById.get(id);
        return link != null && link.position.matches(tile) ? link : null;
    }

    private static BaseMetaTileEntity loadedTile(Link link) {
        Position pos = link.position;
        World world = DimensionManager.getWorld(pos.dimension);
        if (world == null || !world.blockExists(pos.x, pos.y, pos.z)) return null;
        return world.getTileEntity(pos.x, pos.y, pos.z) instanceof BaseMetaTileEntity tile && boundLink(tile) == link
            ? tile
            : null;
    }

    private void addIndex(Link link) {
        linksById.put(link.id, link);
        linksByPosition.put(link.position, link);
        linksByOwner.computeIfAbsent(link.owner, ignored -> new OwnerLinks())
            .add(link);
        addControllerIndex(link);
    }

    private void removeIndex(Link link) {
        removeControllerIndex(link);
        linksById.remove(link.id);
        linksByPosition.remove(link.position);
        OwnerLinks links = linksByOwner.get(link.owner);
        links.remove(link, cycle);
        link.lastCycle = -1;
        if (links.byId.isEmpty()) linksByOwner.remove(link.owner);
        Cycle current = active.get(link.owner);
        if (current != null) {
            current.sources.remove(link.id);
            current.receivers.remove(link.id);
        }
    }

    private void setController(Link link, Controller controller) {
        if (Objects.equals(link.controller, controller)) return;
        removeControllerIndex(link);
        link.controller = controller;
        addControllerIndex(link);
        linksByOwner.get(link.owner).ordered = null;
        markDirty();
    }

    private void addControllerIndex(Link link) {
        if (link.controller != null)
            linksByController.computeIfAbsent(link.controller.position, ignored -> new HashSet<>())
                .add(link);
    }

    private void removeControllerIndex(Link link) {
        if (link.controller == null) return;
        Position position = link.controller.position;
        Set<Link> links = linksByController.get(position);
        links.remove(link);
        if (links.isEmpty()) linksByController.remove(position);
    }

    private static QuantumDataPacket takeWithTrace(Deque<Source> sources, int wanted) {
        int delivered = 0;
        QuantumDataPacket result = null;
        // A native packet can carry at most 64 trace entries. Join only the sources used by this receiver.
        while (delivered < wanted && !sources.isEmpty()) {
            Source source = sources.peekFirst();
            int used = (int) Math.min(wanted - delivered, source.remaining);
            var next = new QuantumDataPacket((long) delivered + used).unifyTraceWith(result)
                .unifyTraceWith(source.packet);
            if (next == null) break;
            result = next;
            delivered += used;
            source.remaining -= used;
            if (source.remaining == 0) sources.removeFirst();
        }
        return result;
    }

    public record Overview(int total, int loaded, int active, int senderCount, int receiverCount, long supplied,
        long delivered) {}

    public record PoolOverview(int senderCount, int receiverCount, long supplied, long delivered) {}

    public enum SourceAccess {
        AUTHORIZED,
        PENDING,
        AVAILABLE,
        UNAVAILABLE
    }

    public record Controller(Position position, int metaId) {}

    public record Position(int dimension, int x, int y, int z) {

        private Position(IGregTechTileEntity tile) {
            this(tile.getWorld().provider.dimensionId, tile.getXCoord(), tile.getYCoord(), tile.getZCoord());
        }

        private boolean matches(IGregTechTileEntity tile) {
            return x == tile.getXCoord() && y == tile.getYCoord()
                && z == tile.getZCoord()
                && dimension == tile.getWorld().provider.dimensionId;
        }
    }

    public static final class Link {

        private final UUID id;
        private final UUID owner;
        private final UUID source;
        private final Position position;
        private final boolean sender;
        private Controller controller;
        private WirelessComputationAllocator.Receiver settings = DEFAULT_RECEIVER_SETTINGS;
        private long lastCycle = -1;
        private long rate;

        private Link(UUID id, UUID owner, UUID source, Position position, boolean sender) {
            this.id = id;
            this.owner = owner;
            this.source = source;
            this.position = position;
            this.sender = sender;
        }

        public UUID id() {
            return id;
        }

        public UUID source() {
            return source;
        }

        public Position position() {
            return position;
        }

        public boolean sender() {
            return sender;
        }

        public Controller controller() {
            return controller;
        }

        public int priority() {
            return settings.priority();
        }

        public int limit() {
            return settings.limit();
        }

        private void updateRate(long cycle, long rate) {
            lastCycle = cycle;
            this.rate = rate;
        }
    }

    private static final class OwnerLinks {

        private final Map<UUID, Link> byId = new LinkedHashMap<>();
        private List<Link> ordered;
        private int senders;
        private long lastCycle = -1;
        private int loaded;
        private int active;
        private long supplied;
        private long delivered;

        private void add(Link link) {
            byId.put(link.id, link);
            if (link.sender) senders++;
            ordered = null;
        }

        private void remove(Link link, long cycle) {
            byId.remove(link.id);
            if (link.sender) senders--;
            if (lastCycle == cycle && link.lastCycle == cycle) {
                loaded--;
                if (link.rate > 0) active--;
            }
            ordered = null;
        }

        private List<Link> ordered() {
            if (ordered == null) ordered = List.copyOf(byId.values());
            return ordered;
        }

        private void record(long cycle, boolean sender, long rate) {
            if (lastCycle != cycle) {
                lastCycle = cycle;
                loaded = 0;
                active = 0;
                supplied = 0;
                delivered = 0;
            }
            loaded++;
            if (rate > 0) active++;
            if (sender) supplied = GTUtility.addSafe(supplied, rate);
            else delivered += rate;
        }

        private Overview overview(long cycle) {
            int total = byId.size();
            if (lastCycle != cycle) return new Overview(total, 0, 0, senders, total - senders, 0, 0);
            return new Overview(total, loaded, active, senders, total - senders, supplied, delivered);
        }
    }

    private static final class Cycle {

        private final Map<UUID, Source> sources = new LinkedHashMap<>();
        private final Map<UUID, Receiver> receivers = new LinkedHashMap<>();
    }

    private static final class TransferPool {

        private final Deque<Source> sources = new ArrayDeque<>();
        private final List<Receiver> receivers = new ArrayList<>();
        private final List<WirelessComputationAllocator.Receiver> settings = new ArrayList<>();
        private int senders;
        private long supplied;

        private void addSource(Source source) {
            senders++;
            if (source.remaining <= 0) return;
            supplied = GTUtility.addSafe(supplied, source.remaining);
            sources.addLast(source);
        }

        private void addReceiver(Receiver receiver) {
            receivers.add(receiver);
            settings.add(receiver.link.settings);
        }
    }

    private static final class Source {

        private final Link link;
        private final IGregTechTileEntity tile;
        private final QuantumDataPacket packet;
        private long remaining;

        private Source(Link link, IGregTechTileEntity tile, QuantumDataPacket packet) {
            this.link = link;
            this.tile = tile;
            this.packet = packet;
            remaining = packet == null ? 0 : packet.getContent();
        }
    }

    private record Receiver(Link link, IGregTechTileEntity tile) {}
}
