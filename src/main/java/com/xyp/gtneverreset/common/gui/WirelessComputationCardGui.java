package com.xyp.gtneverreset.common.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.PacketBuffer;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.DimensionManager;

import com.cleanroommc.modularui.factory.PlayerInventoryGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.SyncHandler;
import com.github.bsideup.jabel.Desugar;
import com.gtnewhorizon.gtnhlib.util.ServerThreadUtil;
import com.xyp.gtneverreset.client.wireless.WirelessComputationCardPanel;
import com.xyp.gtneverreset.client.wireless.WirelessWorldHighlightRender;
import com.xyp.gtneverreset.common.item.items.WirelessComputationCard;
import com.xyp.gtneverreset.common.wireless.WirelessComputationNetwork;
import com.xyp.gtneverreset.common.wireless.WirelessComputationNetwork.Controller;
import com.xyp.gtneverreset.common.wireless.WirelessComputationNetwork.Link;
import com.xyp.gtneverreset.common.wireless.WirelessComputationNetwork.Overview;
import com.xyp.gtneverreset.common.wireless.WirelessComputationNetwork.Position;
import com.xyp.gtneverreset.common.wireless.WirelessComputationNetwork.SourceAccess;
import com.xyp.gtneverreset.common.wireless.WirelessComputationUsage;
import com.xyp.gtneverreset.common.wireless.WirelessPowerSavedData;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import galacticgreg.api.enums.DimensionDef;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.util.GTUtility;

public final class WirelessComputationCardGui {

    public static final int MIN_ROWS = 5, MAX_ROWS = 9;
    public static final int FILTER_LENGTH = 48;
    private static final int SNAPSHOT = 0, HIGHLIGHT_RESULT = 1;
    private static final int SCROLL = 1, CONFIGURE = 2, DISCONNECT = 3, FILTER = 4, DIMENSION = 5, STATE = 6,
        RESIZE = 7, REFRESH = 8, ROLE = 9, TOGGLE_GROUP = 10, HIGHLIGHT = 11, RESET_RECEIVERS = 12, SOURCES = 13,
        SELECT_SOURCE = 14, APPROVE_REQUEST = 15, DECLINE_REQUEST = 16, REVOKE_ACCESS = 17;
    private static final int SENDER = 1, RECEIVER = 2;

    public enum EndpointState {
        ALL,
        ACTIVE,
        IDLE,
        OFFLINE
    }

    public enum EndpointRole {
        ALL,
        SEND,
        RECEIVE
    }

    private WirelessComputationCardGui() {}

    public static ModularPanel build(PlayerInventoryGuiData data, PanelSyncManager sync, UISettings settings) {
        Session session = new Session(data).allowC2S();
        sync.syncValue("computation", session);
        settings.canInteractWith(player -> session.hasCard());
        return sync.isClient() ? clientPanel(session) : new ModularPanel("wireless_computation_card").size(320, 232);
    }

    @SideOnly(Side.CLIENT)
    private static ModularPanel clientPanel(Session session) {
        return new WirelessComputationCardPanel(session);
    }

    @SideOnly(Side.CLIENT)
    public static ModularScreen createScreen(ModularPanel panel) {
        return ((WirelessComputationCardPanel) panel).screen();
    }

    public static final class Session extends SyncHandler<Session> {

        private final PlayerInventoryGuiData data;
        private NBTTagCompound display = new NBTTagCompound();
        private int offset, sourceOffset, ticks, visibleRows = MIN_ROWS;
        private long lastMutation = Long.MIN_VALUE;
        private long receiverReset;
        private boolean sourcePage;
        private boolean dirty = true;
        private boolean candidatesDirty = true;
        private boolean rowsDirty = true;
        private String query = "";
        private int matchingRoles;
        private Integer dimension;
        private EndpointState state = EndpointState.ALL;
        private EndpointRole role = EndpointRole.ALL;
        private List<Link> knownLinks = List.of();
        private List<Link> candidates = List.of();
        private List<Link> matches = List.of();
        private List<ViewRow> viewRows = List.of();
        private final Set<String> expandedGroups = new HashSet<>();
        private final Map<Controller, Long> usageByController = new HashMap<>();
        private Set<Controller> receivingControllers = Set.of();
        private List<Link> ungroupedReceivers = List.of();
        private int[] dimensions = {};
        private int[] counts = new int[EndpointState.values().length];
        private int[] roleCounts = new int[EndpointRole.values().length];
        private long filteredCycle = Long.MIN_VALUE;
        private long usageCycle = Long.MIN_VALUE;
        private long usageRate;
        private boolean usagePartial;

        private Session(PlayerInventoryGuiData data) {
            this.data = data;
        }

        public NBTTagCompound display() {
            return display;
        }

        public NBTTagCompound row(int row) {
            return display.getTagList("rows", 10)
                .getCompoundTagAt(row);
        }

        @SideOnly(Side.CLIENT)
        public void filter(String query) {
            String normalized = normalize(query);
            int roles = normalized.isEmpty() ? 0
                : (matchesName("gtnr.computation.card.sender", normalized) ? SENDER : 0)
                    | (matchesName("gtnr.computation.card.receiver", normalized) ? RECEIVER : 0);
            syncToServer(FILTER, buffer -> {
                buffer.writeStringToBuffer(query);
                buffer.writeByte(roles);
            });
        }

        @SideOnly(Side.CLIENT)
        public void dimension(Integer dimension) {
            syncToServer(DIMENSION, buffer -> {
                buffer.writeBoolean(dimension != null);
                if (dimension != null) buffer.writeInt(dimension);
            });
        }

        @SideOnly(Side.CLIENT)
        public void state(EndpointState state) {
            syncToServer(STATE, buffer -> buffer.writeByte(state.ordinal()));
        }

        @SideOnly(Side.CLIENT)
        public void role(EndpointRole role) {
            syncToServer(ROLE, buffer -> buffer.writeByte(role.ordinal()));
        }

        @SideOnly(Side.CLIENT)
        public void toggleGroup(String id) {
            syncToServer(TOGGLE_GROUP, buffer -> buffer.writeStringToBuffer(id));
        }

        @SideOnly(Side.CLIENT)
        public void highlight(String id) {
            syncToServer(HIGHLIGHT, buffer -> buffer.writeStringToBuffer(id));
        }

        @SideOnly(Side.CLIENT)
        public void scrollTo(int offset) {
            syncToServer(SCROLL, buffer -> buffer.writeInt(offset));
        }

        @SideOnly(Side.CLIENT)
        public void resize(int visibleRows) {
            syncToServer(RESIZE, buffer -> buffer.writeInt(visibleRows));
        }

        @SideOnly(Side.CLIENT)
        public void refresh() {
            syncToServer(REFRESH);
        }

        @SideOnly(Side.CLIENT)
        public void resetReceivers() {
            syncToServer(RESET_RECEIVERS);
        }

        @SideOnly(Side.CLIENT)
        public void sources(boolean open) {
            syncToServer(SOURCES, buffer -> buffer.writeBoolean(open));
        }

        @SideOnly(Side.CLIENT)
        public void selectSource(String id) {
            requestSourceAction(SELECT_SOURCE, id);
        }

        @SideOnly(Side.CLIENT)
        public void answerRequest(String id, boolean accept) {
            requestSourceAction(accept ? APPROVE_REQUEST : DECLINE_REQUEST, id);
        }

        @SideOnly(Side.CLIENT)
        public void revokeSourceAccess(String id) {
            requestSourceAction(REVOKE_ACCESS, id);
        }

        @SideOnly(Side.CLIENT)
        private void requestSourceAction(int action, String id) {
            syncToServer(action, buffer -> buffer.writeStringToBuffer(id));
        }

        @SideOnly(Side.CLIENT)
        public void configure(UUID id, int priority, int limit) {
            if (id == null) return;
            syncToServer(CONFIGURE, buffer -> {
                writeId(buffer, id);
                buffer.writeInt(priority);
                buffer.writeInt(limit);
            });
        }

        @SideOnly(Side.CLIENT)
        public void disconnect(UUID id) {
            if (id != null) syncToServer(DISCONNECT, buffer -> writeId(buffer, id));
        }

        @Override
        public void detectAndSendChanges(boolean init) {
            if (hasCard() && (init || ++ticks % 20 == 0 || dirty)) update();
        }

        private void update() {
            var network = WirelessComputationNetwork.get();
            if (network == null) return;
            dirty = false;
            UUID owner = data.getPlayer()
                .getUniqueID();
            UUID selected = WirelessComputationCard.selectedSource(data.getUsedItemStack());
            UUID source = selected == null ? network.teamSource(owner) : selected;
            UUID activeSource = network.activeSource(owner, selected);
            var requests = network.pendingRequests(owner);
            var next = new NBTTagCompound();
            next.setBoolean("sources", sourcePage);
            next.setInteger("visibleRows", visibleRows);
            next.setString("sourceId", source.toString());
            next.setString("sourceName", sourceName(owner, source));
            next.setBoolean("sourceAuthorized", activeSource != null);
            next.setInteger("sourceRequests", requests.size());
            var pool = activeSource == null ? null : network.poolOverview(activeSource);
            next.setLong("senderRate", pool == null ? 0 : pool.supplied());
            next.setLong("receiverRate", pool == null ? 0 : pool.delivered());
            if (sourcePage) writeSources(next, network, owner, source, requests);
            else writeDevices(next, network, owner);
            if (!display.equals(next)) {
                display = next;
                syncToClient(SNAPSHOT, buffer -> buffer.writeNBTTagCompoundToBuffer(next));
            }
        }

        private void writeDevices(NBTTagCompound next, WirelessComputationNetwork network, UUID owner) {
            List<Link> links = network.links(owner);
            if (links != knownLinks) {
                knownLinks = links;
                indexUsageTargets();
                rowsDirty = true;
                dimensions = links.stream()
                    .mapToInt(
                        link -> link.position()
                            .dimension())
                    .distinct()
                    .sorted()
                    .toArray();
                candidatesDirty = true;
            }
            if (candidatesDirty) rebuildCandidates();
            Overview overview = network.overview(owner);
            refreshUsage(network);
            refreshMatches(network, overview);
            if (rowsDirty) rebuildRows();
            int maxScroll = Math.max(0, viewRows.size() - visibleRows);
            offset = Math.max(0, Math.min(offset, maxScroll));

            next.setInteger("scroll", offset);
            next.setInteger("maxScroll", maxScroll);
            next.setInteger("matched", matches.size());
            next.setInteger("total", overview.total());
            next.setInteger("loaded", overview.loaded());
            next.setInteger("senderCount", overview.senderCount());
            next.setInteger("receiverCount", overview.receiverCount());
            next.setLong("receiverReset", receiverReset);
            if (!usageByController.isEmpty() || overview.receiverCount() == 0) next.setLong("usageRate", usageRate);
            next.setBoolean("usagePartial", usagePartial);
            next.setIntArray("dimensions", dimensions);
            if (dimension != null) next.setInteger("dimension", dimension);
            next.setInteger("state", state.ordinal());
            next.setIntArray("counts", counts);
            next.setInteger("role", role.ordinal());
            next.setIntArray("roleCounts", roleCounts);
            var rows = new NBTTagList();
            for (int i = offset; i < Math.min(viewRows.size(), offset + visibleRows); i++) {
                rows.appendTag(writeRow(network, viewRows.get(i)));
            }
            next.setTag("rows", rows);
        }

        private void writeSources(NBTTagCompound next, WirelessComputationNetwork network, UUID owner, UUID selected,
            List<UUID> requests) {
            var sources = new ArrayList<>(network.sources(owner));
            if (!sources.contains(selected)) sources.add(selected);
            List<UUID> approved = network.approvedUsers(owner);
            int size = requests.size() + sources.size() + approved.size();
            int maxScroll = Math.max(0, size - visibleRows);
            sourceOffset = Math.max(0, Math.min(sourceOffset, maxScroll));
            next.setInteger("scroll", sourceOffset);
            next.setInteger("maxScroll", maxScroll);
            var rows = new NBTTagList();
            for (int i = sourceOffset; i < Math.min(size, sourceOffset + visibleRows); i++) {
                if (i < requests.size()) {
                    rows.appendTag(writeSourceRow(owner, requests.get(i), "request"));
                } else {
                    int index = i - requests.size();
                    if (index >= sources.size()) {
                        rows.appendTag(writeSourceRow(owner, approved.get(index - sources.size()), "grant"));
                    } else {
                        UUID source = sources.get(index);
                        var row = writeSourceRow(owner, source, "source");
                        SourceAccess access = network.sourceAccess(owner, source);
                        row.setString("access", access.name());
                        row.setLong(
                            "senderRate",
                            access == SourceAccess.UNAVAILABLE ? 0
                                : network.poolOverview(source)
                                    .supplied());
                        row.setBoolean("selected", selected.equals(source));
                        rows.appendTag(row);
                    }
                }
            }
            next.setTag("rows", rows);
        }

        private NBTTagCompound writeSourceRow(UUID owner, UUID id, String type) {
            var row = new NBTTagCompound();
            row.setString("id", id.toString());
            row.setString("type", type);
            row.setString("name", sourceName(owner, id));
            return row;
        }

        private String sourceName(UUID owner, UUID id) {
            if (owner.equals(id)) return data.getPlayer()
                .getCommandSenderName();
            var names = WirelessPowerSavedData.get();
            return names == null ? id.toString()
                .substring(0, 8) : names.name(id);
        }

        private void rebuildCandidates() {
            candidatesDirty = false;
            candidates = dimension == null && query.isEmpty() ? knownLinks
                : knownLinks.stream()
                    .filter(link -> {
                        var pos = link.position();
                        return (dimension == null || pos.dimension() == dimension)
                            && (query.isEmpty() || (matchingRoles & (link.sender() ? SENDER : RECEIVER)) != 0
                                || matchesPosition(pos)
                                || link.controller() != null && matchesPosition(
                                    link.controller()
                                        .position()));
                    })
                    .toList();
            filteredCycle = Long.MIN_VALUE;
        }

        private void indexUsageTargets() {
            receivingControllers = new HashSet<>();
            ungroupedReceivers = new ArrayList<>();
            for (Link link : knownLinks) {
                if (link.sender()) continue;
                if (link.controller() == null) ungroupedReceivers.add(link);
                else receivingControllers.add(link.controller());
            }
            usageCycle = Long.MIN_VALUE;
        }

        private void refreshUsage(WirelessComputationNetwork network) {
            long cycle = network.completedCycle();
            if (usageCycle == cycle) return;
            usageCycle = cycle;
            usageByController.clear();
            usageRate = 0;
            usagePartial = false;
            // Sample only while the card is open, once per transfer round and once per receiving machine.
            for (Controller controller : receivingControllers) {
                long rate = WirelessComputationUsage.forController(controller);
                if (rate < 0) usagePartial = true;
                else {
                    usageByController.put(controller, rate);
                    usageRate = GTUtility.addSafe(usageRate, rate);
                }
            }
            if (!usagePartial) {
                for (Link link : ungroupedReceivers) {
                    if (network.rate(link) <= 0) continue;
                    usagePartial = true;
                    break;
                }
            }
        }

        private boolean matchesPosition(Position pos) {
            return ("d" + pos.dimension() + " " + pos.x() + " " + pos.y() + " " + pos.z()).contains(query);
        }

        private void refreshMatches(WirelessComputationNetwork network, Overview overview) {
            long cycle = network.completedCycle();
            if (filteredCycle == cycle) return;
            filteredCycle = cycle;
            if (state == EndpointState.ALL && role == EndpointRole.ALL && candidates == knownLinks) {
                setMatches(knownLinks);
                counts = new int[] { overview.total(), overview.active(), overview.loaded() - overview.active(),
                    overview.total() - overview.loaded() };
                roleCounts = new int[] { overview.total(), overview.senderCount(), overview.receiverCount() };
                return;
            }
            counts = new int[EndpointState.values().length];
            roleCounts = new int[EndpointRole.values().length];
            boolean selectAll = state == EndpointState.ALL && role == EndpointRole.ALL;
            List<Link> selected = selectAll ? candidates : new ArrayList<>();
            for (Link link : candidates) {
                EndpointState status = network.rate(link) > 0 ? EndpointState.ACTIVE
                    : network.wasLoaded(link) ? EndpointState.IDLE : EndpointState.OFFLINE;
                EndpointRole direction = link.sender() ? EndpointRole.SEND : EndpointRole.RECEIVE;
                boolean matchesState = state == EndpointState.ALL || state == status;
                if (matchesState) {
                    roleCounts[EndpointRole.ALL.ordinal()]++;
                    roleCounts[direction.ordinal()]++;
                }
                if (role == EndpointRole.ALL || role == direction) {
                    counts[EndpointState.ALL.ordinal()]++;
                    counts[status.ordinal()]++;
                    if (!selectAll && matchesState) selected.add(link);
                }
            }
            setMatches(selected);
        }

        private void setMatches(List<Link> selected) {
            if (!matches.equals(selected)) rowsDirty = true;
            matches = selected;
        }

        private void rebuildRows() {
            rowsDirty = false;
            var groups = new HashMap<Controller, ControllerGroup>();
            for (Link link : matches) {
                Controller controller = link.controller();
                if (controller != null) groups.computeIfAbsent(controller, ControllerGroup::new).members.add(link);
            }
            var rows = new ArrayList<ViewRow>();
            for (Link link : matches) {
                Controller controller = link.controller();
                if (controller == null) {
                    rows.add(new ViewRow(link, null, false));
                    continue;
                }
                ControllerGroup group = groups.remove(controller);
                if (group == null) continue;
                rows.add(new ViewRow(null, group, false));
                if (!expandedGroups.contains(group.id)) continue;
                for (int i = 0; i < group.members.size(); i++) {
                    rows.add(new ViewRow(group.members.get(i), group, i + 1 == group.members.size()));
                }
            }
            viewRows = rows;
        }

        @Override
        public void readOnServer(int action, PacketBuffer buffer) throws IOException {
            if (action < SCROLL || action > REVOKE_ACCESS) return;
            UUID id = action == CONFIGURE || action == DISCONNECT ? new UUID(buffer.readLong(), buffer.readLong())
                : null;
            int value = switch (action) {
                case SCROLL, RESIZE, CONFIGURE -> buffer.readInt();
                case STATE, ROLE -> buffer.readUnsignedByte();
                case SOURCES -> buffer.readBoolean() ? 1 : 0;
                default -> 0;
            };
            int limit = action == CONFIGURE ? buffer.readInt() : 0;
            String filter = action == FILTER ? buffer.readStringFromBuffer(FILTER_LENGTH) : "";
            int roles = action == FILTER ? buffer.readUnsignedByte() : 0;
            String target = action == TOGGLE_GROUP || action == HIGHLIGHT || action >= SELECT_SOURCE
                ? buffer.readStringFromBuffer(64)
                : "";
            Integer selectedDimension = action == DIMENSION && buffer.readBoolean() ? buffer.readInt() : null;
            ServerThreadUtil.addScheduledTask(() -> {
                if (!isValid() || !hasCard()) return;
                var network = WirelessComputationNetwork.get();
                if (network == null) return;
                UUID owner = data.getPlayer()
                    .getUniqueID();
                if (sourcePage && action > SCROLL && action < SOURCES && action != RESIZE && action != REFRESH) return;
                if (action == RESET_RECEIVERS && role != EndpointRole.RECEIVE) return;
                if (action == CONFIGURE || action == DISCONNECT
                    || action == RESET_RECEIVERS
                    || action >= SELECT_SOURCE) {
                    if (action >= SELECT_SOURCE && !sourcePage) return;
                    long now = data.getPlayer().worldObj.getTotalWorldTime();
                    if (lastMutation == now) return;
                    lastMutation = now;
                    if (action == RESET_RECEIVERS) {
                        int changed = network.resetReceivers(owner);
                        receiverReset++;
                        // #tr gtnr.computation.card.reset_result
                        // # Restored default receiver priorities and limits. Updated %s receivers.
                        // # zh_CN 已恢复接收端的默认优先级和上限，共更新 %s 个接收端。
                        data.getPlayer()
                            .addChatMessage(
                                new ChatComponentTranslation("gtnr.computation.card.reset_result", changed));
                    } else if (action == CONFIGURE) network.configure(owner, id, value, limit);
                    else if (action == DISCONNECT) network.remove(owner, id);
                    else handleSourceAction(network, owner, action, target);
                } else switch (action) {
                    case SCROLL -> {
                        if (sourcePage) sourceOffset = value;
                        else offset = value;
                    }
                    case FILTER -> {
                        query = normalize(filter);
                        matchingRoles = roles;
                        offset = 0;
                        candidatesDirty = true;
                    }
                    case DIMENSION -> {
                        dimension = selectedDimension;
                        offset = 0;
                        candidatesDirty = true;
                    }
                    case STATE -> {
                        if (value >= EndpointState.values().length) return;
                        state = EndpointState.values()[value];
                        offset = 0;
                        filteredCycle = Long.MIN_VALUE;
                    }
                    case ROLE -> {
                        if (value >= EndpointRole.values().length) return;
                        role = EndpointRole.values()[value];
                        offset = 0;
                        filteredCycle = Long.MIN_VALUE;
                    }
                    case TOGGLE_GROUP -> {
                        var row = findVisibleRow(target);
                        if (row == null || !row.getBoolean("group")) return;
                        if (!expandedGroups.remove(target)) expandedGroups.add(target);
                        rowsDirty = true;
                    }
                    case HIGHLIGHT -> {
                        highlightVisibleRow(target);
                        return;
                    }
                    case RESIZE -> visibleRows = Math.max(MIN_ROWS, Math.min(MAX_ROWS, value));
                    case SOURCES -> {
                        sourcePage = value != 0;
                        if (sourcePage) sourceOffset = 0;
                    }
                    default -> {}
                }
                // Coalesce scrollbar drags and search keystrokes into a single visible slice per server tick.
                dirty = true;
            });
        }

        private void handleSourceAction(WirelessComputationNetwork network, UUID owner, int action, String target) {
            String type = switch (action) {
                case SELECT_SOURCE -> "source";
                case APPROVE_REQUEST, DECLINE_REQUEST -> "request";
                case REVOKE_ACCESS -> "grant";
                default -> "";
            };
            var row = findVisibleRow(target, type);
            UUID id = WirelessPowerSavedData.uuid(row, "id");
            if (id == null) return;
            switch (action) {
                case SELECT_SOURCE -> {
                    SourceAccess access = network.sourceAccess(owner, id);
                    if (access == SourceAccess.AUTHORIZED) {
                        if (WirelessComputationCard.selectSource(data.getUsedItemStack(), data.getPlayer(), id))
                            sourcePage = false;
                    } else if (access == SourceAccess.AVAILABLE && network.requestAccess(owner, id)) {
                        // #tr gtnr.computation.card.source_request_received
                        // # %s requested your computation. Open the card to respond.
                        // # zh_CN %s 申请使用你的算力源。请打开无线算力卡处理。
                        notifyPlayer(id, "gtnr.computation.card.source_request_received", sourceName(owner, owner));
                    }
                }
                case APPROVE_REQUEST, DECLINE_REQUEST -> {
                    if (network.respondToRequest(owner, id, action == APPROVE_REQUEST) && action == APPROVE_REQUEST) {
                        // #tr gtnr.computation.card.source_request_approved
                        // # %s approved your request. Select their computation source on your card.
                        // # zh_CN %s 已同意你的申请，可在卡片里选择对方的算力源。
                        notifyPlayer(id, "gtnr.computation.card.source_request_approved", sourceName(owner, owner));
                    }
                }
                case REVOKE_ACCESS -> {
                    if (network.revokeAccess(owner, id)) {
                        // #tr gtnr.computation.card.source_access_revoked
                        // # %s revoked access to their computation source.
                        // # zh_CN %s 已撤销你对其算力源的使用授权。
                        notifyPlayer(id, "gtnr.computation.card.source_access_revoked", sourceName(owner, owner));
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
        public void readOnClient(int action, PacketBuffer buffer) throws IOException {
            if (action != SNAPSHOT && action != HIGHLIGHT_RESULT) return;
            var next = buffer.readNBTTagCompoundFromBuffer();
            var mc = Minecraft.getMinecraft();
            mc.func_152344_a(() -> {
                if (!isValid() || next == null) return;
                if (action == SNAPSHOT) display = next;
                else WirelessWorldHighlightRender.show(mc, next.getTagList("positions", 10), true);
            });
        }

        private NBTTagCompound findVisibleRow(String id) {
            return findVisibleRow(id, null);
        }

        private NBTTagCompound findVisibleRow(String id, String type) {
            var rows = display.getTagList("rows", 10);
            for (int i = 0; i < rows.tagCount(); i++) {
                var row = rows.getCompoundTagAt(i);
                if (id.equals(row.getString("id")) && (type == null || type.equals(row.getString("type")))) return row;
            }
            return null;
        }

        private void highlightVisibleRow(String id) {
            var row = findVisibleRow(id);
            if (row == null) return;
            var player = data.getPlayer();
            int dimension = row.getInteger("dimension");
            if (player.dimension != dimension) {
                player.addChatMessage(new ChatComponentTranslation("gtnr.wireless.gui.highlight_dimension", dimension));
                return;
            }
            int x = row.getInteger("x"), y = row.getInteger("y"), z = row.getInteger("z");
            var world = player.worldObj;
            if (!world.blockExists(x, y, z) || !(world.getTileEntity(x, y, z) instanceof BaseMetaTileEntity tile)
                || (row.getBoolean("group") ? tile.getMetaTileID() != row.getInteger("metaId")
                    : !WirelessComputationNetwork.isBound(tile))) {
                // #tr gtnr.computation.card.highlight_unavailable
                // # The target is no longer loaded or connected.
                // # zh_CN 目标未加载或连接已失效。
                player.addChatMessage(new ChatComponentTranslation("gtnr.computation.card.highlight_unavailable"));
                return;
            }
            var targets = new NBTTagList();
            targets.appendTag(row);
            var result = new NBTTagCompound();
            result.setTag("positions", targets);
            syncToClient(HIGHLIGHT_RESULT, buffer -> buffer.writeNBTTagCompoundToBuffer(result));
        }

        private boolean hasCard() {
            var card = data.getUsedItemStack();
            return card != null && card.stackSize == 1 && card.getItem() instanceof WirelessComputationCard;
        }

        private NBTTagCompound writeRow(WirelessComputationNetwork network, ViewRow entry) {
            Link link = entry.link();
            ControllerGroup group = entry.group();
            if (link == null) {
                group.update(network);
                var row = writePosition(group.controller.position());
                row.setString("id", group.id);
                row.setBoolean("group", true);
                row.setBoolean("expanded", expandedGroups.contains(group.id));
                row.setInteger("metaId", group.controller.metaId());
                row.setInteger("memberCount", group.members.size());
                row.setInteger("senderCount", group.senders);
                row.setInteger("receiverCount", group.members.size() - group.senders);
                row.setBoolean("online", group.online);
                row.setLong("senderRate", group.sent);
                row.setLong("receiverRate", group.received);
                row.setLong("rate", GTUtility.addSafe(group.sent, group.received));
                Long usage = usageByController.get(group.controller);
                if (usage != null && group.senders < group.members.size()) row.setLong("usageRate", usage);
                return row;
            }
            var row = writePosition(link.position());
            row.setString(
                "id",
                link.id()
                    .toString());
            row.setBoolean("indented", group != null);
            row.setBoolean("lastChild", entry.lastChild());
            row.setBoolean("sender", link.sender());
            UUID source = link.source() == null ? network.teamSource(
                data.getPlayer()
                    .getUniqueID())
                : link.source();
            row.setString(
                "sourceName",
                sourceName(
                    data.getPlayer()
                        .getUniqueID(),
                    source));
            row.setBoolean("online", network.wasLoaded(link));
            row.setInteger("priority", link.priority());
            row.setInteger("limit", link.limit());
            row.setLong("rate", network.rate(link));
            return row;
        }

        private static NBTTagCompound writePosition(Position pos) {
            var row = new NBTTagCompound();
            row.setInteger("dimension", pos.dimension());
            var world = DimensionManager.getWorld(pos.dimension());
            if (world != null)
                row.setString("dimensionName", Objects.toString(DimensionDef.getDimensionName(world), ""));
            row.setInteger("x", pos.x());
            row.setInteger("y", pos.y());
            row.setInteger("z", pos.z());
            return row;
        }

        private static void writeId(PacketBuffer buffer, UUID id) {
            buffer.writeLong(id.getMostSignificantBits());
            buffer.writeLong(id.getLeastSignificantBits());
        }

        private static String normalize(String text) {
            return text.toLowerCase(Locale.ROOT)
                .replace(',', ' ')
                .trim()
                .replaceAll("\\s+", " ");
        }

        @SideOnly(Side.CLIENT)
        private static boolean matchesName(String key, String query) {
            return normalize(StatCollector.translateToLocal(key)).contains(query);
        }

        @Desugar
        private record ViewRow(Link link, ControllerGroup group, boolean lastChild) {}

        private static final class ControllerGroup {

            private final Controller controller;
            private final String id;
            private final List<Link> members = new ArrayList<>();
            private long updatedCycle = Long.MIN_VALUE;
            private long sent, received;
            private int senders;
            private boolean online;

            private ControllerGroup(Controller controller) {
                this.controller = controller;
                Position pos = controller.position();
                id = "controller:" + pos
                    .dimension() + ":" + pos.x() + ":" + pos.y() + ":" + pos.z() + ":" + controller.metaId();
            }

            private void update(WirelessComputationNetwork network) {
                long cycle = network.completedCycle();
                if (updatedCycle == cycle) return;
                updatedCycle = cycle;
                sent = 0;
                received = 0;
                senders = 0;
                online = false;
                for (Link member : members) {
                    long rate = network.rate(member);
                    online |= network.wasLoaded(member);
                    if (member.sender()) {
                        senders++;
                        sent = GTUtility.addSafe(sent, rate);
                    } else received = GTUtility.addSafe(received, rate);
                }
            }
        }
    }
}
