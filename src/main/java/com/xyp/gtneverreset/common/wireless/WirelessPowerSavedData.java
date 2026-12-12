package com.xyp.gtneverreset.common.wireless;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraft.world.WorldSavedData;
import net.minecraftforge.common.DimensionManager;

import com.mojang.authlib.GameProfile;
import com.xyp.gtneverreset.common.wireless.WirelessPowerTransfer.TransferRate;

import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.common.misc.GlobalVariableStorage;
import gregtech.common.misc.spaceprojects.SpaceProjectManager;

public final class WirelessPowerSavedData extends WorldSavedData {

    private static final String DATA_NAME = "GTNR_WirelessPower";
    private static WirelessPowerSavedData instance;
    private final Map<UUID, Connection> connections = new LinkedHashMap<>();
    private final Map<UUID, Map<UUID, Connection>> byOwner = new HashMap<>();
    // Two receivers can briefly share a position while the Matter Manipulator swaps them.
    private final Map<Position, List<Connection>> byPosition = new HashMap<>();
    private final Map<UUID, String> names = new LinkedHashMap<>();
    private final Map<UUID, Map<UUID, SourceAccess>> accessBySource = new LinkedHashMap<>();

    public WirelessPowerSavedData() {
        super(DATA_NAME);
    }

    public WirelessPowerSavedData(String name) {
        super(name);
    }

    public static WirelessPowerSavedData get() {
        if (instance != null) return instance;
        World world = DimensionManager.getWorld(0);
        if (world == null || world.mapStorage == null) return null;
        instance = (WirelessPowerSavedData) world.mapStorage.loadData(WirelessPowerSavedData.class, DATA_NAME);
        if (instance == null) {
            instance = new WirelessPowerSavedData();
            world.mapStorage.setData(DATA_NAME, instance);
        }
        return instance;
    }

    public static void clear() {
        instance = null;
    }

    public Connection connection(UUID id) {
        return connections.get(id);
    }

    public Connection connectionAt(TileEntity tile) {
        if (!(tile instanceof BaseMetaTileEntity base) || tile.getWorldObj() == null || tile.getWorldObj().isRemote)
            return null;
        Connection connection = connections.get(((IWirelessPowerReceiver) base).gtnr$powerConnection());
        return connection != null && connection.matches(base) ? connection : null;
    }

    public void relocate(Connection previous, TileEntity target) {
        if (previous == null || connections.get(previous.id) != previous
            || !(target instanceof BaseMetaTileEntity tile)
            || tile.getWorldObj() == null
            || tile.getWorldObj().isRemote
            || tile.isInvalid()
            || tile.getMetaTileID() != previous.metaId
            || !previous.id.equals(((IWirelessPowerReceiver) tile).gtnr$powerConnection())) return;
        Connection relocated = new Connection(previous.id, previous.owner, previous.source, previous.teamSource, tile);
        relocated.paused = previous.paused;
        moveConnection(previous, relocated);
        tile.markDirty();
        markDirty();
    }

    public Connection connect(BaseMetaTileEntity tile, UUID owner, UUID source) {
        if (!canUseSource(owner, source)) return null;
        Connection connection = new Connection(
            UUID.randomUUID(),
            owner,
            source,
            source.equals(teamSource(owner)),
            tile);
        replaceAtPosition(connection);
        ((IWirelessPowerReceiver) tile).gtnr$setPowerConnection(connection.id);
        tile.markDirty();
        markDirty();
        return connection;
    }

    private void index(Connection connection) {
        byOwner.computeIfAbsent(connection.owner, ignored -> new LinkedHashMap<>())
            .put(connection.id, connection);
        byPosition.computeIfAbsent(connection.position(), ignored -> new ArrayList<>(1))
            .add(connection);
    }

    private void unindexPosition(Connection connection) {
        Position position = connection.position();
        var atPosition = byPosition.get(position);
        atPosition.remove(connection);
        if (atPosition.isEmpty()) byPosition.remove(position);
    }

    private void removeFromOwner(Connection connection) {
        var owned = byOwner.get(connection.owner);
        owned.remove(connection.id);
        if (owned.isEmpty()) byOwner.remove(connection.owner);
    }

    private void moveConnection(Connection previous, Connection relocated) {
        unindexPosition(previous);
        connections.put(relocated.id, relocated);
        index(relocated);
    }

    private void replaceAtPosition(Connection connection) {
        var replaced = byPosition.remove(connection.position());
        if (replaced != null) {
            for (Connection old : replaced) {
                connections.remove(old.id);
                removeFromOwner(old);
            }
        }
        connections.put(connection.id, connection);
        index(connection);
    }

    public List<Connection> connections(UUID owner) {
        List<Connection> result = new ArrayList<>();
        for (var snapshot : connectionSnapshots(owner)) result.add(snapshot.connection());
        return result;
    }

    /** The tile references belong to this server-side refresh only. */
    public List<ConnectionSnapshot> connectionSnapshots(UUID owner) {
        var owned = byOwner.get(owner);
        if (owned == null) return List.of();
        List<ConnectionSnapshot> result = new ArrayList<>(owned.size());
        Iterator<Connection> iterator = owned.values()
            .iterator();
        while (iterator.hasNext()) {
            Connection connection = iterator.next();
            ConnectionSnapshot snapshot = connection.resolve();
            if (snapshot == null) {
                iterator.remove();
                connections.remove(connection.id);
                unindexPosition(connection);
                markDirty();
            } else result.add(snapshot);
        }
        if (owned.isEmpty()) byOwner.remove(owner);
        return result;
    }

    public void remove(UUID id, UUID owner) {
        Connection connection = connections.get(id);
        if (connection == null || !owner.equals(connection.owner)) return;
        BaseMetaTileEntity tile = connection.loadedTile();
        if (tile != null) {
            ((IWirelessPowerReceiver) tile).gtnr$setPowerConnection(null);
            tile.markDirty();
        }
        connections.remove(id);
        unindexPosition(connection);
        removeFromOwner(connection);
        markDirty();
    }

    public void toggle(UUID id, UUID owner) {
        Connection connection = connections.get(id);
        if (connection == null || !owner.equals(connection.owner)) return;
        connection.paused = !connection.paused;
        markDirty();
    }

    public void remember(UUID id, String name) {
        if (id != null && name != null && !name.isEmpty() && !name.equals(names.put(id, name))) markDirty();
    }

    public String name(UUID id) {
        if (id == null) return "";
        MinecraftServer server = MinecraftServer.getServer();
        GameProfile profile = server == null ? null
            : server.func_152358_ax()
                .func_152652_a(id);
        if (profile != null) remember(id, profile.getName());
        return names.getOrDefault(
            id,
            id.toString()
                .substring(0, 8));
    }

    public List<UUID> sources() {
        List<UUID> sources = new ArrayList<>();
        Map<UUID, String> sourceNames = new HashMap<>();
        for (UUID source : GlobalVariableStorage.GlobalEnergy.keySet()) {
            if (sourceExists(source)) {
                sources.add(source);
                sourceNames.put(source, name(source));
            }
        }
        sources.sort(
            Comparator.<UUID, String>comparing(sourceNames::get, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(UUID::toString));
        return sources;
    }

    public static UUID teamSource(UUID user) {
        return user == null ? null : SpaceProjectManager.getLeader(user);
    }

    public static BigInteger balance(UUID source) {
        return GlobalVariableStorage.GlobalEnergy.getOrDefault(source, BigInteger.ZERO);
    }

    public static boolean sourceExists(UUID source) {
        return source != null && GlobalVariableStorage.GlobalEnergy.containsKey(source) && isLeader(source);
    }

    public SourceAccess sourceAccess(UUID user, UUID source) {
        if (user == null || source == null) return SourceAccess.UNAVAILABLE;
        if (source.equals(teamSource(user))) return SourceAccess.AUTHORIZED;
        if (!sourceExists(source)) return SourceAccess.UNAVAILABLE;
        var users = accessBySource.get(source);
        return users == null ? SourceAccess.AVAILABLE : users.getOrDefault(user, SourceAccess.AVAILABLE);
    }

    public boolean canUseSource(UUID user, UUID source) {
        return sourceAccess(user, source) == SourceAccess.AUTHORIZED;
    }

    public boolean requestAccess(UUID user, UUID source) {
        if (sourceAccess(user, source) != SourceAccess.AVAILABLE) return false;
        accessBySource.computeIfAbsent(source, ignored -> new LinkedHashMap<>())
            .put(user, SourceAccess.PENDING);
        markDirty();
        return true;
    }

    public List<UUID> pendingRequests(UUID leader) {
        return usersWithAccess(leader, SourceAccess.PENDING);
    }

    public List<UUID> approvedUsers(UUID leader) {
        return usersWithAccess(leader, SourceAccess.AUTHORIZED);
    }

    public boolean respondToRequest(UUID leader, UUID user, boolean approve) {
        return updateAccess(leader, user, SourceAccess.PENDING, approve ? SourceAccess.AUTHORIZED : null);
    }

    public boolean revokeAccess(UUID leader, UUID user) {
        return updateAccess(leader, user, SourceAccess.AUTHORIZED, null);
    }

    private List<UUID> usersWithAccess(UUID leader, SourceAccess state) {
        var users = accessBySource.get(leader);
        if (users == null || !isLeader(leader)) return List.of();
        return users.entrySet()
            .stream()
            .filter(entry -> entry.getValue() == state)
            .map(Map.Entry::getKey)
            .filter(user -> state != SourceAccess.PENDING || !leader.equals(teamSource(user)))
            .toList();
    }

    private boolean updateAccess(UUID leader, UUID user, SourceAccess expected, SourceAccess next) {
        var users = accessBySource.get(leader);
        if (users == null || !isLeader(leader) || users.get(user) != expected) return false;
        if (next == null) {
            users.remove(user);
            if (users.isEmpty()) accessBySource.remove(leader);
        } else {
            if (leader.equals(teamSource(user)) || !sourceExists(leader)) return false;
            users.put(user, next);
        }
        markDirty();
        return true;
    }

    private static boolean isLeader(UUID source) {
        return source != null && source.equals(teamSource(source));
    }

    public static UUID uuid(NBTTagCompound tag, String key) {
        if (tag == null || !tag.hasKey(key, 8)) return null;
        try {
            return UUID.fromString(tag.getString(key));
        } catch (IllegalArgumentException invalid) {
            return null;
        }
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        connections.clear();
        byOwner.clear();
        byPosition.clear();
        names.clear();
        accessBySource.clear();
        NBTTagList list = tag.getTagList("connections", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound saved = list.getCompoundTagAt(i);
            UUID id = uuid(saved, "id"), owner = uuid(saved, "owner"), source = uuid(saved, "source");
            if (id == null || owner == null || source == null) continue;
            Connection connection = new Connection(id, owner, source, saved);
            connections.put(id, connection);
        }
        // Preserve the original last-value, first-position semantics of duplicate IDs.
        connections.values()
            .forEach(this::index);
        NBTTagList players = tag.getTagList("names", 10);
        for (int i = 0; i < players.tagCount(); i++) {
            NBTTagCompound player = players.getCompoundTagAt(i);
            UUID id = uuid(player, "id");
            if (id != null) names.put(id, player.getString("name"));
        }
        NBTTagList access = tag.getTagList("sourceAccess", 10);
        for (int i = 0; i < access.tagCount(); i++) {
            var entry = access.getCompoundTagAt(i);
            UUID source = uuid(entry, "source"), user = uuid(entry, "user");
            if (source == null || user == null || source.equals(user)) continue;
            accessBySource.computeIfAbsent(source, ignored -> new LinkedHashMap<>())
                .putIfAbsent(user, entry.getBoolean("approved") ? SourceAccess.AUTHORIZED : SourceAccess.PENDING);
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        NBTTagList list = new NBTTagList();
        for (Connection connection : connections.values()) list.appendTag(connection.write());
        tag.setTag("connections", list);
        NBTTagList players = new NBTTagList();
        names.forEach((id, name) -> {
            NBTTagCompound player = new NBTTagCompound();
            player.setString("id", id.toString());
            player.setString("name", name);
            players.appendTag(player);
        });
        tag.setTag("names", players);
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

    public enum SourceAccess {
        UNAVAILABLE,
        AVAILABLE,
        PENDING,
        AUTHORIZED
    }

    private record Position(int dimension, int x, int y, int z) {}

    public record ConnectionSnapshot(Connection connection, BaseMetaTileEntity tile) {

        public double averageTransfer() {
            return tile == null ? 0
                : connection.transferRate.average(
                    tile.getWorld()
                        .getTotalWorldTime());
        }
    }

    public static final class Connection {

        public final UUID id, owner, source;
        public final int dimension, x, y, z, metaId;
        public final String name;
        private final boolean teamSource;
        private boolean paused;
        private final TransferRate transferRate = new TransferRate();

        private Connection(UUID id, UUID owner, UUID source, boolean teamSource, BaseMetaTileEntity tile) {
            this.id = id;
            this.owner = owner;
            this.source = source;
            this.teamSource = teamSource;
            dimension = tile.getWorld().provider.dimensionId;
            x = tile.xCoord;
            y = tile.yCoord;
            z = tile.zCoord;
            metaId = tile.getMetaTileID();
            name = tile.getMetaTileEntity()
                .getLocalName();
        }

        private Connection(UUID id, UUID owner, UUID source, NBTTagCompound tag) {
            this.id = id;
            this.owner = owner;
            this.source = source;
            teamSource = tag.hasKey("teamSource", 1) ? tag.getBoolean("teamSource") : owner.equals(source);
            dimension = tag.getInteger("dimension");
            x = tag.getInteger("x");
            y = tag.getInteger("y");
            z = tag.getInteger("z");
            metaId = tag.getInteger("metaId");
            name = tag.getString("name");
            paused = tag.getBoolean("paused");
        }

        public UUID powerSource() {
            return teamSource ? teamSource(owner) : source;
        }

        public boolean paused() {
            return paused;
        }

        public boolean matchesPosition(BaseMetaTileEntity tile) {
            return tile.getWorld().provider.dimensionId == dimension && tile.xCoord == x
                && tile.yCoord == y
                && tile.zCoord == z;
        }

        public boolean matches(BaseMetaTileEntity tile) {
            return matchesPosition(tile) && tile.getMetaTileID() == metaId;
        }

        private Position position() {
            return new Position(dimension, x, y, z);
        }

        void recordTransfer(long tick, long transferred) {
            transferRate.record(tick, transferred);
        }

        public BaseMetaTileEntity loadedTile() {
            ConnectionSnapshot snapshot = resolve();
            return snapshot == null ? null : snapshot.tile();
        }

        private ConnectionSnapshot resolve() {
            World world = DimensionManager.getWorld(dimension);
            // An unloaded position is offline. Only discard a proven mismatch in a loaded chunk.
            if (world == null || !world.getChunkProvider()
                .chunkExists(x >> 4, z >> 4)) return new ConnectionSnapshot(this, null);
            TileEntity current = world.getTileEntity(x, y, z);
            if (!(current instanceof BaseMetaTileEntity tile) || !matches(tile)
                || !id.equals(((IWirelessPowerReceiver) tile).gtnr$powerConnection())) return null;
            return new ConnectionSnapshot(this, tile.isInvalid() ? null : tile);
        }

        public double averageTransfer() {
            ConnectionSnapshot snapshot = resolve();
            return snapshot == null ? 0 : snapshot.averageTransfer();
        }

        public NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setString("id", id.toString());
            tag.setString("owner", owner.toString());
            tag.setString("source", source.toString());
            tag.setBoolean("teamSource", teamSource);
            tag.setInteger("dimension", dimension);
            tag.setInteger("x", x);
            tag.setInteger("y", y);
            tag.setInteger("z", z);
            tag.setInteger("metaId", metaId);
            tag.setString("name", name);
            tag.setBoolean("paused", paused);
            return tag;
        }
    }
}
