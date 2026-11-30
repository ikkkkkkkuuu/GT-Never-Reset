package com.xyp.gtneverreset.common.wireless;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraftforge.common.DimensionManager;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.util.GTUtility;
import tectech.mechanics.dataTransport.QuantumDataPacket;
import tectech.thing.metaTileEntity.hatch.MTEHatchDataInput;
import tectech.thing.metaTileEntity.hatch.MTEHatchDataOutput;

public final class WirelessComputationNetwork extends WorldSavedData {

    private static final String DATA_NAME = "GTNR_WirelessComputation";
    private static final Overview EMPTY_OVERVIEW = new Overview(0, 0, 0, 0, 0, 0, 0);
    private static WirelessComputationNetwork instance;

    private final Map<UUID, OwnerLinks> linksByOwner = new HashMap<>();
    private final Map<UUID, Link> linksById = new HashMap<>();
    private final Map<Position, Link> linksByPosition = new HashMap<>();
    private final Map<UUID, Cycle> active = new HashMap<>();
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
        for (var entry : network.active.entrySet()) {
            OwnerLinks owner = network.linksByOwner.get(entry.getKey());
            if (owner == null) continue;
            Cycle current = entry.getValue();
            List<Receiver> receivers = new ArrayList<>(current.receivers.size());
            List<WirelessComputationAllocator.Receiver> settings = new ArrayList<>(current.receivers.size());
            for (Receiver receiver : current.receivers.values()) {
                if (!receiver.tile.isDead() && boundLink(receiver.tile) == receiver.link) {
                    receivers.add(receiver);
                    settings.add(receiver.link.settings);
                }
            }
            int loaded = receivers.size();
            int transferring = 0;
            long supplied = 0;
            Deque<Source> sources = new ArrayDeque<>(current.sources.size());
            for (Source source : current.sources.values()) {
                if (source.tile.isDead() || boundLink(source.tile) != source.link) continue;
                loaded++;
                source.link.updateRate(network.cycle, source.remaining);
                if (source.remaining == 0) continue;
                transferring++;
                supplied = GTUtility.addSafe(supplied, source.remaining);
                sources.addLast(source);
            }
            long delivered = 0;
            int[] shares = WirelessComputationAllocator.allocate(supplied, settings, network.cycle);
            for (int i = 0; i < receivers.size(); i++) {
                Receiver receiver = receivers.get(i);
                QuantumDataPacket packet = takeWithTrace(sources, shares[i]);
                long received = packet == null ? 0 : packet.getContent();
                if (received > 0) transferring++;
                delivered += received;
                receiver.link.updateRate(network.cycle, received);
                ((WirelessComputationEndpoint) receiver.tile.getMetaTileEntity()).gtnr$receiveComputation(packet);
            }
            owner.updateCycle(network.cycle, loaded, transferring, supplied, delivered);
        }
        network.active.clear();
    }

    public boolean toggle(BaseMetaTileEntity tile, UUID owner) {
        if (tile.isClientSide() || tile.isDead() || !supports(tile) || !owner.equals(tile.getOwnerUuid())) return false;
        Link previous = boundLink(tile);
        if (previous != null) {
            if (!previous.owner.equals(owner)) return false;
            remove(owner, previous.id);
            return false;
        }
        Position position = new Position(tile);
        Link stale = linksByPosition.get(position);
        if (stale != null) removeIndex(stale);
        var hatch = tile.getMetaTileEntity();
        Link link = new Link(UUID.randomUUID(), owner, position, hatch.getClass() == MTEHatchDataOutput.class);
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

    public long completedCycle() {
        return cycle;
    }

    public boolean configure(UUID owner, UUID id, int priority, int limit) {
        Link link = linksById.get(id);
        if (link == null || link.sender || !link.owner.equals(owner) || limit < 0) return false;
        if (link.priority() != priority || link.limit() != limit) {
            link.settings = new WirelessComputationAllocator.Receiver(priority, limit);
            markDirty();
        }
        return true;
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
            var position = new Position(
                nbt.getInteger("dimension"),
                nbt.getInteger("x"),
                nbt.getInteger("y"),
                nbt.getInteger("z"));
            if (id == null || owner == null || linksById.containsKey(id) || linksByPosition.containsKey(position))
                continue;
            Link link = new Link(id, owner, position, nbt.getBoolean("sender"));
            link.settings = new WirelessComputationAllocator.Receiver(
                nbt.getInteger("priority"),
                nbt.hasKey("limit") ? Math.max(0, nbt.getInteger("limit")) : Integer.MAX_VALUE);
            addIndex(link);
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
                nbt.setInteger("dimension", link.position.dimension);
                nbt.setInteger("x", link.position.x);
                nbt.setInteger("y", link.position.y);
                nbt.setInteger("z", link.position.z);
                nbt.setBoolean("sender", link.sender);
                nbt.setInteger("priority", link.priority());
                nbt.setInteger("limit", link.limit());
                list.appendTag(nbt);
            }
        }
        tag.setTag("links", list);
    }

    private static Link boundLink(IGregTechTileEntity tile) {
        Link link = registeredLink(tile);
        return link != null && link.owner.equals(tile.getOwnerUuid()) ? link : null;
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
    }

    private void removeIndex(Link link) {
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
        private final Position position;
        private final boolean sender;
        private WirelessComputationAllocator.Receiver settings = new WirelessComputationAllocator.Receiver(
            0,
            Integer.MAX_VALUE);
        private long lastCycle = -1;
        private long rate;

        private Link(UUID id, UUID owner, Position position, boolean sender) {
            this.id = id;
            this.owner = owner;
            this.position = position;
            this.sender = sender;
        }

        public UUID id() {
            return id;
        }

        public Position position() {
            return position;
        }

        public boolean sender() {
            return sender;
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

        private void updateCycle(long cycle, int loaded, int active, long supplied, long delivered) {
            lastCycle = cycle;
            this.loaded = loaded;
            this.active = active;
            this.supplied = supplied;
            this.delivered = delivered;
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
