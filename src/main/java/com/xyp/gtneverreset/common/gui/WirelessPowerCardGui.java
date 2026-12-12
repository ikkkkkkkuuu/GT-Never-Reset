package com.xyp.gtneverreset.common.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.PacketBuffer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.ForgeDirection;

import com.cleanroommc.modularui.factory.PlayerInventoryGuiData;
import com.cleanroommc.modularui.factory.inventory.InventoryTypes;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.SyncHandler;
import com.gtnewhorizon.gtnhlib.util.ServerThreadUtil;
import com.xyp.gtneverreset.client.wireless.WirelessPowerCardPanel;
import com.xyp.gtneverreset.common.gui.container.WirelessPowerCardContainer;
import com.xyp.gtneverreset.common.item.items.WirelessPowerCard;
import com.xyp.gtneverreset.common.wireless.WirelessCardTeleport;
import com.xyp.gtneverreset.common.wireless.WirelessChannelManager.Address;
import com.xyp.gtneverreset.common.wireless.WirelessHatchOwner;
import com.xyp.gtneverreset.common.wireless.WirelessPowerSavedData;
import com.xyp.gtneverreset.common.wireless.WirelessPowerSavedData.Connection;
import com.xyp.gtneverreset.common.wireless.WirelessPowerSavedData.ConnectionSnapshot;
import com.xyp.gtneverreset.common.wireless.WirelessPowerSavedData.SourceAccess;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import galacticgreg.api.enums.DimensionDef;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;

public final class WirelessPowerCardGui {

    public static final int MIN_ROWS = 5, MAX_ROWS = 9;
    public static final int SOURCES = 1, DEVICES = 2, PREVIOUS = 3, NEXT = 4, AUTO = 5, SELECT = 6, PAUSE = 7,
        REMOVE = 8, REFRESH = 9, RESIZE = 10, FILTER = 11, TELEPORT = 12, HIGHLIGHT = 13, OPEN = 14, CLOSE = 15,
        STATE = 16, DIMENSION = 17, MERGE_TYPES = 18, EXPAND_TYPE = 19, SCROLL_TO = 20, SCROLL_BY = 21,
        APPROVE_REQUEST = 22, DECLINE_REQUEST = 23, REVOKE_ACCESS = 24;

    public enum PowerState {
        ALL,
        CONNECTED,
        OFFLINE,
        NO_POWER,
        PAUSED,
        UNAUTHORIZED
    }

    private WirelessPowerCardGui() {}

    public static ModularPanel build(PlayerInventoryGuiData data, PanelSyncManager sync, UISettings settings) {
        int index = data.getSlotIndex();
        int location = data.getInventoryType() == InventoryTypes.BAUBLES ? -index - 1
            : index == data.getPlayer().inventory.currentItem ? 0 : index + 1;
        var container = new WirelessPowerCardContainer(data.getPlayer(), location);
        Session session = new Session(data, container).allowC2S();
        sync.syncValue("power", session);
        settings.customContainer(() -> container);
        settings.canInteractWith(container::canInteractWith);
        return sync.isClient() ? clientPanel(session) : new ModularPanel("wireless_power_card").size(320, 232);
    }

    @SideOnly(Side.CLIENT)
    private static ModularPanel clientPanel(Session session) {
        return new WirelessPowerCardPanel(session);
    }

    @SideOnly(Side.CLIENT)
    public static ModularScreen createScreen(ModularPanel panel) {
        return ((WirelessPowerCardPanel) panel).screen();
    }

    public static final class Session extends SyncHandler<Session> {

        private final PlayerInventoryGuiData data;
        private final WirelessPowerCardContainer container;
        private int offset, ticks, visibleRows = MIN_ROWS;
        private boolean sources;
        private Integer dimension;
        private PowerState state = PowerState.ALL;
        private final Set<Integer> expandedTypes = new HashSet<>();
        private String filter = "";
        private String detail = "";
        private int overviewOffset;
        private boolean scrollDirty;
        private long lastAction = Long.MIN_VALUE;
        private NBTTagCompound display = new NBTTagCompound();

        private Session(PlayerInventoryGuiData data, WirelessPowerCardContainer container) {
            this.data = data;
            this.container = container;
        }

        public boolean hasCard() {
            return container.canInteractWith(data.getPlayer());
        }

        public NBTTagCompound display() {
            return display;
        }

        public NBTTagCompound row(int index) {
            return display.getTagList("rows", 10)
                .getCompoundTagAt(index);
        }

        @Override
        public void detectAndSendChanges(boolean init) {
            if (!hasCard()) return;
            if (init || ++ticks % 20 == 0 || scrollDirty) update(init);
        }

        private void update(boolean init) {
            WirelessPowerSavedData saved = WirelessPowerSavedData.get();
            if (saved == null) return;
            scrollDirty = false;
            var player = data.getPlayer();
            ItemStack card = container.card();
            UUID owner = player.getUniqueID();
            saved.remember(owner, player.getCommandSenderName());
            UUID selected = WirelessPowerCard.source(card, player, true);
            boolean authorized = saved.canUseSource(owner, selected);
            var requests = saved.pendingRequests(owner);
            NBTTagCompound next = new NBTTagCompound();
            next.setBoolean("sources", sources);
            next.setBoolean("auto", WirelessPowerCard.automatic(card));
            next.setString("selected", selected.toString());
            next.setString("sourceName", saved.name(selected));
            next.setBoolean("sourceAuthorized", authorized);
            next.setString(
                "balance",
                authorized ? WirelessPowerSavedData.balance(selected)
                    .toString() : "");
            next.setInteger("requestCount", requests.size());
            List<SourceRow> networks = sources ? sourceRows(saved, owner, selected, requests) : List.of();
            List<DeviceRow> devices = sources ? List.of() : deviceRows(saved, owner);
            if (!detail.isEmpty()) {
                DeviceRow group = devices.stream()
                    .filter(
                        row -> row.controller != null && row.key()
                            .equals(detail))
                    .findFirst()
                    .orElse(null);
                if (group == null) {
                    detail = "";
                    offset = overviewOffset;
                } else {
                    next.setTag("controller", group.write(saved));
                    devices = group.members.stream()
                        .map(DeviceRow::new)
                        .toList();
                }
            }
            next.setBoolean("detail", !detail.isEmpty());
            if (!sources && detail.isEmpty()) devices = overview(devices, saved, next);
            int count = visibleRows;
            int total = sources ? networks.size() : devices.size();
            int maxScroll = Math.max(0, total - count);
            offset = Math.max(0, Math.min(offset, maxScroll));
            next.setInteger("scroll", offset);
            next.setInteger("maxScroll", maxScroll);
            next.setInteger("rowCount", total);
            next.setInteger("page", (offset + count - 1) / count);
            next.setInteger("pages", Math.max(1, (total + count - 1) / count));
            next.setInteger("total", total);
            next.setInteger("rowsPerPage", visibleRows);
            next.setString("filter", filter);
            NBTTagList rows = new NBTTagList();
            for (int i = offset; i < Math.min(total, offset + count); i++) {
                rows.appendTag(
                    sources ? networks.get(i)
                        .write(saved, owner, selected)
                        : devices.get(i)
                            .write(saved));
            }
            next.setTag("rows", rows);
            if (!init && next.equals(display)) return;
            display = next;
            syncToClient(0, buffer -> buffer.writeNBTTagCompoundToBuffer(next));
        }

        private List<SourceRow> sourceRows(WirelessPowerSavedData saved, UUID owner, UUID selected,
            List<UUID> requests) {
            List<SourceRow> rows = new ArrayList<>();
            for (UUID requester : requests) rows.add(new SourceRow(requester, "request"));
            UUID team = WirelessPowerSavedData.teamSource(owner);
            rows.add(new SourceRow(team, "source"));
            List<UUID> networks = saved.sources();
            for (UUID source : networks) {
                if (!source.equals(team)) rows.add(new SourceRow(source, "source"));
            }
            if (!selected.equals(team) && !networks.contains(selected)) rows.add(new SourceRow(selected, "source"));
            for (UUID user : saved.approvedUsers(owner)) rows.add(new SourceRow(user, "grant"));
            return rows;
        }

        private List<DeviceRow> overview(List<DeviceRow> devices, WirelessPowerSavedData saved, NBTTagCompound next) {
            Map<Integer, Integer> dimensions = new TreeMap<>();
            for (DeviceRow row : devices) dimensions.merge(row.dimension(), 1, Integer::sum);
            NBTTagList options = new NBTTagList();
            if (dimension != null) dimensions.putIfAbsent(dimension, 0);
            dimensions.forEach((id, count) -> {
                NBTTagCompound option = new NBTTagCompound();
                option.setInteger("dimension", id);
                option.setInteger("count", count);
                option.setString("name", dimensionName(id));
                options.appendTag(option);
            });
            next.setTag("dimensions", options);
            if (dimension != null) next.setInteger("dimension", dimension);
            boolean mergeTypes = WirelessPowerCard.mergeTypes(container.card());
            next.setBoolean("mergeTypes", mergeTypes);
            next.setInteger("state", state.ordinal());
            next.setInteger("deviceCount", devices.size());

            int[] counts = new int[PowerState.values().length];
            int[] overall = new int[counts.length];
            List<DeviceRow> matches = new ArrayList<>();
            String query = filter.toLowerCase(Locale.ROOT);
            Map<UUID, String> sourceNames = new HashMap<>();
            for (DeviceRow row : devices) {
                PowerState status = row.status(saved);
                overall[status.ordinal()]++;
                if (dimension != null && row.dimension() != dimension
                    || !query.isEmpty() && !row.matches(query, saved, sourceNames)) continue;
                counts[PowerState.ALL.ordinal()]++;
                counts[status.ordinal()]++;
                if (state == PowerState.ALL || state == status) matches.add(row);
            }
            next.setIntArray("overall", overall);
            next.setInteger("matched", matches.size());
            next.setIntArray("stateCounts", counts);
            if (!mergeTypes) return matches;

            Map<Integer, List<DeviceRow>> types = new LinkedHashMap<>();
            for (DeviceRow row : matches) types.computeIfAbsent(row.metaId(), ignored -> new ArrayList<>())
                .add(row);
            List<DeviceRow> shown = new ArrayList<>();
            for (List<DeviceRow> type : types.values()) {
                DeviceRow first = type.get(0);
                if (type.size() == 1) {
                    shown.add(first);
                    continue;
                }
                DeviceRow folder = new DeviceRow(first.members.get(0), first.controller);
                folder.typeCount = type.size();
                folder.expanded = expandedTypes.contains(first.metaId());
                shown.add(folder);
                if (folder.expanded) {
                    for (DeviceRow row : type) row.indented = true;
                    type.get(type.size() - 1).lastChild = true;
                    shown.addAll(type);
                }
            }
            return shown;
        }

        private static String dimensionName(int id) {
            var world = DimensionManager.getWorld(id);
            return world == null ? "" : Objects.toString(DimensionDef.getDimensionName(world), "");
        }

        private static List<DeviceRow> deviceRows(WirelessPowerSavedData saved, UUID owner) {
            Map<String, DeviceRow> rows = new LinkedHashMap<>();
            Map<BaseMetaTileEntity, Boolean> controllers = new IdentityHashMap<>();
            for (ConnectionSnapshot snapshot : saved.connectionSnapshots(owner)) {
                BaseMetaTileEntity controller = controller(snapshot.tile(), controllers);
                String key = DeviceRow.key(snapshot.connection(), controller);
                rows.computeIfAbsent(key, ignored -> new DeviceRow(controller)).members.add(snapshot);
            }
            return new ArrayList<>(rows.values());
        }

        private static BaseMetaTileEntity controller(BaseMetaTileEntity tile,
            Map<BaseMetaTileEntity, Boolean> controllers) {
            if (tile == null || !(tile.getMetaTileEntity() instanceof WirelessHatchOwner hatch)) return null;
            var owners = hatch.wirelessFrequency$getControllers();
            // Shared energy hatches must not be assigned to an arbitrary controller.
            if (owners.size() != 1) return null;
            var machine = owners.iterator()
                .next();
            var base = machine.getBaseMetaTileEntity();
            if (!(base instanceof BaseMetaTileEntity controller)) return null;
            return controllers.computeIfAbsent(controller, candidate -> {
                var world = candidate.getWorld();
                return !candidate.isInvalid() && world != null
                    && world.getChunkProvider()
                        .chunkExists(candidate.xCoord >> 4, candidate.zCoord >> 4)
                    && world.getTileEntity(candidate.xCoord, candidate.yCoord, candidate.zCoord) == candidate;
            }) ? controller : null;
        }

        @SideOnly(Side.CLIENT)
        public void request(int action, String target) {
            if (!isValid()) return;
            syncToServer(action, buffer -> buffer.writeStringToBuffer(target));
        }

        @Override
        public void readOnServer(int action, PacketBuffer buffer) throws IOException {
            if (action < SOURCES || action > REVOKE_ACCESS) return;
            String target = buffer.readStringFromBuffer(64);
            ServerThreadUtil.addScheduledTask(() -> {
                if (!isValid() || !hasCard() || data.getPlayer().openContainer != container) return;
                ItemStack card = container.card();
                boolean sourceAction = action == SELECT || action >= APPROVE_REQUEST;
                long now = data.getPlayer().worldObj.getTotalWorldTime();
                if (sourceAction || action < STATE && action != RESIZE && action != FILTER) {
                    if (lastAction == now) return;
                    lastAction = now;
                }
                if (action == SCROLL_TO || action == SCROLL_BY) {
                    try {
                        long value = Integer.parseInt(target);
                        int targetOffset = (int) Math.max(
                            0,
                            Math.min(display.getInteger("maxScroll"), action == SCROLL_BY ? offset + value : value));
                        if (offset != targetOffset) {
                            offset = targetOffset;
                            scrollDirty = true;
                        }
                    } catch (NumberFormatException ignored) {}
                    return;
                }
                WirelessPowerSavedData saved = WirelessPowerSavedData.get();
                if (saved == null) return;
                if (sourceAction) {
                    if (sources) {
                        handleSourceAction(saved, card, action, target);
                        update(false);
                    }
                    return;
                }
                if (action >= STATE && (sources || !detail.isEmpty())) return;
                UUID id = null;
                if (action == PAUSE || action == REMOVE || action == TELEPORT || action == HIGHLIGHT) {
                    try {
                        id = UUID.fromString(target);
                    } catch (IllegalArgumentException invalid) {
                        return;
                    }
                }
                switch (action) {
                    case SOURCES -> {
                        sources = true;
                        detail = "";
                        offset = 0;
                    }
                    case DEVICES -> {
                        sources = false;
                        detail = "";
                        offset = 0;
                    }
                    case PREVIOUS -> offset = Math.max(0, offset - visibleRows);
                    case NEXT -> offset = Math.min(display.getInteger("maxScroll"), offset + visibleRows);
                    case AUTO -> WirelessPowerCard.toggleAutomatic(card, data.getPlayer());
                    case PAUSE -> saved.toggle(
                        id,
                        data.getPlayer()
                            .getUniqueID());
                    case REMOVE -> saved.remove(
                        id,
                        data.getPlayer()
                            .getUniqueID());
                    case OPEN -> {
                        if (sources || !detail.isEmpty() || target.isEmpty()) return;
                        // The refresh below resolves and validates the requested group against this owner's devices.
                        overviewOffset = offset;
                        detail = target;
                        sources = false;
                        offset = 0;
                    }
                    case CLOSE -> {
                        detail = "";
                        offset = overviewOffset;
                    }
                    case TELEPORT, HIGHLIGHT -> {
                        Connection connection = saved.connection(id);
                        if (connection == null || !connection.owner.equals(
                            data.getPlayer()
                                .getUniqueID())
                            || connection.loadedTile() == null) {
                            update(false);
                            return;
                        }
                        var player = data.getPlayer();
                        if (action == TELEPORT && player instanceof EntityPlayerMP serverPlayer) {
                            WirelessCardTeleport.teleport(
                                serverPlayer,
                                new Address(
                                    connection.dimension,
                                    connection.x,
                                    connection.y,
                                    connection.z,
                                    ForgeDirection.UNKNOWN));
                        } else if (action == HIGHLIGHT) {
                            if (player.dimension != connection.dimension) {
                                player.addChatMessage(
                                    new ChatComponentTranslation(
                                        "gtnr.wireless.gui.highlight_dimension",
                                        connection.dimension));
                            } else {
                                NBTTagList positions = new NBTTagList();
                                positions.appendTag(connection.write());
                                NBTTagCompound highlight = new NBTTagCompound();
                                highlight.setTag("positions", positions);
                                syncToClient(1, packet -> packet.writeNBTTagCompoundToBuffer(highlight));
                            }
                        }
                        return;
                    }
                    case STATE -> {
                        try {
                            state = PowerState.valueOf(target);
                        } catch (IllegalArgumentException invalid) {
                            return;
                        }
                        offset = 0;
                    }
                    case DIMENSION -> {
                        try {
                            dimension = target.isEmpty() ? null : Integer.valueOf(target);
                        } catch (NumberFormatException invalid) {
                            return;
                        }
                        offset = 0;
                    }
                    case MERGE_TYPES -> {
                        WirelessPowerCard.toggleGrouping(card, data.getPlayer());
                        expandedTypes.clear();
                        offset = 0;
                    }
                    case EXPAND_TYPE -> {
                        if (!WirelessPowerCard.mergeTypes(card)) return;
                        var rows = display.getTagList("rows", 10);
                        for (int i = 0; i < rows.tagCount(); i++) {
                            var row = rows.getCompoundTagAt(i);
                            if (row.getInteger("typeCount") <= 1 || !row.getString("id")
                                .equals(target)) continue;
                            int type = row.getInteger("metaId");
                            if (!expandedTypes.remove(type)) expandedTypes.add(type);
                            break;
                        }
                    }
                    case REFRESH -> {}
                    case RESIZE -> {
                        try {
                            visibleRows = Math.max(MIN_ROWS, Math.min(MAX_ROWS, Integer.parseInt(target)));
                        } catch (NumberFormatException invalid) {
                            return;
                        }
                    }
                    case FILTER -> {
                        filter = target.trim();
                        offset = 0;
                    }
                    default -> {}
                }
                update(false);
            });
        }

        private void handleSourceAction(WirelessPowerSavedData saved, ItemStack card, int action, String target) {
            String type = switch (action) {
                case SELECT -> "source";
                case APPROVE_REQUEST, DECLINE_REQUEST -> "request";
                case REVOKE_ACCESS -> "grant";
                default -> throw new IllegalArgumentException("Invalid source action");
            };
            UUID id = null;
            NBTTagList rows = display.getTagList("rows", 10);
            for (int i = 0; i < rows.tagCount(); i++) {
                NBTTagCompound row = rows.getCompoundTagAt(i);
                if (type.equals(row.getString("type")) && target.equals(row.getString("id"))) {
                    id = WirelessPowerSavedData.uuid(row, "id");
                    break;
                }
            }
            if (id == null) return;
            var player = data.getPlayer();
            UUID owner = player.getUniqueID();
            String name = player.getCommandSenderName();
            switch (action) {
                case SELECT -> {
                    if (WirelessPowerCard.selectSource(card, player, id)) {
                        sources = false;
                        offset = 0;
                    } else if (saved.requestAccess(owner, id)) {
                        // #tr gtnr.power.card.source_request_received
                        // # %s requested access to your power network. Open the wireless power card to respond.
                        // # zh_CN %s 申请接入你的无线电网。请打开无线电网卡处理。
                        notifyPlayer(id, "gtnr.power.card.source_request_received", name);
                    }
                }
                case APPROVE_REQUEST -> {
                    if (saved.respondToRequest(owner, id, true)) {
                        // #tr gtnr.power.card.source_request_approved
                        // # %s approved your request. You can now select their power source on your card.
                        // # zh_CN %s 已同意你的申请。现在可以在无线电网卡里选择对方的供电源。
                        notifyPlayer(id, "gtnr.power.card.source_request_approved", name);
                    }
                }
                case DECLINE_REQUEST -> {
                    if (saved.respondToRequest(owner, id, false)) {
                        // #tr gtnr.power.card.source_request_declined
                        // # %s declined your request to access their power network.
                        // # zh_CN %s 拒绝了你的无线电网接入申请。
                        notifyPlayer(id, "gtnr.power.card.source_request_declined", name);
                    }
                }
                case REVOKE_ACCESS -> {
                    if (saved.revokeAccess(owner, id)) {
                        // #tr gtnr.power.card.source_access_revoked
                        // # %s revoked your access to their power network.
                        // # zh_CN %s 已撤销你对其无线电网的使用授权。
                        notifyPlayer(id, "gtnr.power.card.source_access_revoked", name);
                    }
                }
                default -> {}
            }
        }

        private static void notifyPlayer(UUID id, String key, String name) {
            var server = MinecraftServer.getServer();
            if (server == null) return;
            for (Object entry : server.getConfigurationManager().playerEntityList) {
                if (entry instanceof EntityPlayerMP player && id.equals(player.getUniqueID())) {
                    player.addChatMessage(new ChatComponentTranslation(key, name));
                    return;
                }
            }
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void readOnClient(int id, PacketBuffer buffer) throws IOException {
            if (id != 0 && id != 1) return;
            NBTTagCompound next = buffer.readNBTTagCompoundFromBuffer();
            net.minecraft.client.Minecraft.getMinecraft()
                .func_152344_a(() -> {
                    if (!isValid() || next == null) return;
                    if (id == 0) display = next;
                    else com.xyp.gtneverreset.client.wireless.WirelessWorldHighlightRender
                        .show(net.minecraft.client.Minecraft.getMinecraft(), next.getTagList("positions", 10));
                });
        }

        private record SourceRow(UUID id, String type) {

            private NBTTagCompound write(WirelessPowerSavedData saved, UUID owner, UUID selected) {
                var row = new NBTTagCompound();
                row.setString("id", id.toString());
                row.setString("name", saved.name(id));
                row.setString("type", type);
                if ("source".equals(type)) {
                    SourceAccess access = saved.sourceAccess(owner, id);
                    row.setString("access", access.name());
                    row.setBoolean("self", id.equals(WirelessPowerSavedData.teamSource(owner)));
                    row.setBoolean("selected", id.equals(selected));
                    row.setString(
                        "balance",
                        access == SourceAccess.UNAVAILABLE ? ""
                            : WirelessPowerSavedData.balance(id)
                                .toString());
                }
                return row;
            }
        }

        private static final class DeviceRow {

            private final BaseMetaTileEntity controller;
            private final List<ConnectionSnapshot> members = new ArrayList<>(1);

            private int typeCount;
            private boolean expanded, indented, lastChild;
            private PowerState status;
            private int online;
            private boolean paused, ready;

            private DeviceRow(ConnectionSnapshot connection) {
                this(connection, null);
            }

            private DeviceRow(BaseMetaTileEntity controller) {
                this.controller = controller;
            }

            private DeviceRow(ConnectionSnapshot connection, BaseMetaTileEntity controller) {
                this(controller);
                members.add(connection);
            }

            private String key() {
                return key(
                    members.get(0)
                        .connection(),
                    controller);
            }

            private static String key(Connection connection, BaseMetaTileEntity controller) {
                return controller == null ? connection.id.toString()
                    : controller.getWorld().provider.dimensionId + ":"
                        + controller.xCoord
                        + ":"
                        + controller.yCoord
                        + ":"
                        + controller.zCoord
                        + ":"
                        + controller.getMetaTileID();
            }

            private int metaId() {
                return controller == null ? members.get(0)
                    .connection().metaId : controller.getMetaTileID();
            }

            private int dimension() {
                return members.get(0)
                    .connection().dimension;
            }

            private PowerState status(WirelessPowerSavedData saved) {
                if (status == null) {
                    online = 0;
                    paused = true;
                    ready = true;
                    boolean authorized = true;
                    for (ConnectionSnapshot snapshot : members) {
                        if (snapshot.tile() != null) online++;
                        Connection member = snapshot.connection();
                        paused &= member.paused();
                        UUID source = member.powerSource();
                        boolean allowed = saved.canUseSource(member.owner, source);
                        authorized &= allowed;
                        ready &= allowed && WirelessPowerSavedData.balance(source)
                            .signum() > 0;
                    }
                    status = paused ? PowerState.PAUSED
                        : !authorized ? PowerState.UNAUTHORIZED
                            : online == 0 ? PowerState.OFFLINE : !ready ? PowerState.NO_POWER : PowerState.CONNECTED;
                }
                return status;
            }

            private boolean matches(String query, WirelessPowerSavedData saved, Map<UUID, String> sourceNames) {
                if (controller != null && (controller.getMetaTileEntity()
                    .getLocalName() + " "
                    + searchPosition(dimension(), controller.xCoord, controller.yCoord, controller.zCoord))
                        .toLowerCase(Locale.ROOT)
                        .contains(query))
                    return true;
                return members.stream()
                    .map(ConnectionSnapshot::connection)
                    .anyMatch(
                        connection -> (connection.name + " "
                            + sourceNames.computeIfAbsent(connection.powerSource(), saved::name)
                            + " "
                            + searchPosition(connection.dimension, connection.x, connection.y, connection.z))
                                .toLowerCase(Locale.ROOT)
                                .contains(query));
            }

            private static String searchPosition(int dimension, int x, int y, int z) {
                return "D" + dimension + " " + x + ", " + y + ", " + z;
            }

            private NBTTagCompound write(WirelessPowerSavedData saved) {
                Connection first = members.get(0)
                    .connection();
                if (typeCount > 1) {
                    NBTTagCompound folder = new NBTTagCompound();
                    folder.setString("id", "type:" + metaId());
                    folder.setInteger("metaId", metaId());
                    folder.setString(
                        "name",
                        controller == null ? first.name
                            : controller.getMetaTileEntity()
                                .getLocalName());
                    folder.setInteger("typeCount", typeCount);
                    folder.setBoolean("expanded", expanded);
                    return folder;
                }
                NBTTagCompound row = first.write();
                row.setBoolean("indented", indented);
                row.setBoolean("lastChild", lastChild);
                row.setString("id", key());
                row.setBoolean("group", controller != null);
                row.setInteger("members", members.size());
                row.setInteger("state", status(saved).ordinal());
                row.setInteger("online", online);
                row.setBoolean("loaded", online > 0);
                row.setBoolean("paused", paused);
                row.setBoolean("ready", ready);
                row.setDouble(
                    "transfer",
                    members.stream()
                        .mapToDouble(ConnectionSnapshot::averageTransfer)
                        .sum());
                BaseMetaTileEntity tile = members.get(0)
                    .tile();
                if (controller == null && tile != null && tile.getMetaTileEntity() instanceof MTEBasicMachine machine)
                    row.setLong("recipeEUt", machine.mMaxProgresstime > 0 ? Math.max(0, machine.mEUt) : 0);
                row.setString("sourceName", saved.name(first.powerSource()));
                if (controller != null) {
                    row.setInteger("metaId", controller.getMetaTileID());
                    row.setString(
                        "name",
                        controller.getMetaTileEntity()
                            .getLocalName());
                    row.setInteger("x", controller.xCoord);
                    row.setInteger("y", controller.yCoord);
                    row.setInteger("z", controller.zCoord);
                }
                row.setString("dimensionName", dimensionName(first.dimension));
                return row;
            }
        }
    }
}
