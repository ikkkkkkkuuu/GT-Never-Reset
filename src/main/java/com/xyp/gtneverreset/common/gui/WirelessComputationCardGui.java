package com.xyp.gtneverreset.common.gui;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.network.PacketBuffer;
import net.minecraft.util.StatCollector;
import net.minecraftforge.common.DimensionManager;

import com.cleanroommc.modularui.factory.PlayerInventoryGuiData;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.screen.UISettings;
import com.cleanroommc.modularui.value.sync.PanelSyncManager;
import com.cleanroommc.modularui.value.sync.SyncHandler;
import com.gtnewhorizon.gtnhlib.util.ServerThreadUtil;
import com.xyp.gtneverreset.client.wireless.WirelessComputationCardPanel;
import com.xyp.gtneverreset.common.item.items.WirelessComputationCard;
import com.xyp.gtneverreset.common.wireless.WirelessComputationNetwork;
import com.xyp.gtneverreset.common.wireless.WirelessComputationNetwork.Link;
import com.xyp.gtneverreset.common.wireless.WirelessComputationNetwork.Overview;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import galacticgreg.api.enums.DimensionDef;

public final class WirelessComputationCardGui {

    public static final int MIN_ROWS = 5, MAX_ROWS = 9;
    public static final int FILTER_LENGTH = 48;
    private static final int SNAPSHOT = 0, SCROLL = 1, CONFIGURE = 2, DISCONNECT = 3, FILTER = 4, DIMENSION = 5,
        STATE = 6, RESIZE = 7, REFRESH = 8;
    private static final int SENDER = 1, RECEIVER = 2;

    public enum EndpointState {
        ALL,
        ACTIVE,
        IDLE,
        OFFLINE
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
        private int offset, ticks, visibleRows = MIN_ROWS;
        private long lastMutation = Long.MIN_VALUE;
        private boolean dirty = true;
        private boolean candidatesDirty = true;
        private String query = "";
        private int matchingRoles;
        private Integer dimension;
        private EndpointState state = EndpointState.ALL;
        private List<Link> knownLinks = List.of();
        private List<Link> candidates = List.of();
        private List<Link> matches = List.of();
        private int[] dimensions = {};
        private int[] counts = new int[EndpointState.values().length];
        private long filteredCycle = Long.MIN_VALUE;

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
            List<Link> links = network.links(owner);
            if (links != knownLinks) {
                knownLinks = links;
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
            refreshMatches(network, overview);
            int maxScroll = Math.max(0, matches.size() - visibleRows);
            offset = Math.max(0, Math.min(offset, maxScroll));

            var next = new NBTTagCompound();
            next.setInteger("scroll", offset);
            next.setInteger("maxScroll", maxScroll);
            next.setInteger("visibleRows", visibleRows);
            next.setInteger("matched", matches.size());
            next.setInteger("total", overview.total());
            next.setInteger("loaded", overview.loaded());
            next.setInteger("senderCount", overview.senderCount());
            next.setInteger("receiverCount", overview.receiverCount());
            next.setLong("senderRate", overview.supplied());
            next.setLong("receiverRate", overview.delivered());
            next.setIntArray("dimensions", dimensions);
            if (dimension != null) next.setInteger("dimension", dimension);
            next.setInteger("state", state.ordinal());
            next.setIntArray("counts", counts);
            var rows = new NBTTagList();
            for (int i = offset; i < Math.min(matches.size(), offset + visibleRows); i++) {
                rows.appendTag(writeRow(network, matches.get(i)));
            }
            next.setTag("rows", rows);
            if (!display.equals(next)) {
                display = next;
                syncToClient(SNAPSHOT, buffer -> buffer.writeNBTTagCompoundToBuffer(next));
            }
        }

        private void rebuildCandidates() {
            candidatesDirty = false;
            candidates = dimension == null && query.isEmpty() ? knownLinks
                : knownLinks.stream()
                    .filter(link -> {
                        var pos = link.position();
                        return (dimension == null || pos.dimension() == dimension) && (query.isEmpty()
                            || (matchingRoles & (link.sender() ? SENDER : RECEIVER)) != 0
                            || ("d" + pos.dimension() + " " + pos.x() + " " + pos.y() + " " + pos.z()).contains(query));
                    })
                    .toList();
            filteredCycle = Long.MIN_VALUE;
        }

        private void refreshMatches(WirelessComputationNetwork network, Overview overview) {
            long cycle = network.completedCycle();
            if (filteredCycle == cycle) return;
            filteredCycle = cycle;
            if (state == EndpointState.ALL && candidates == knownLinks) {
                matches = knownLinks;
                counts = new int[] { overview.total(), overview.active(), overview.loaded() - overview.active(),
                    overview.total() - overview.loaded() };
                return;
            }
            counts = new int[EndpointState.values().length];
            counts[EndpointState.ALL.ordinal()] = candidates.size();
            List<Link> selected = state == EndpointState.ALL ? candidates : new ArrayList<>();
            for (Link link : candidates) {
                EndpointState status = network.rate(link) > 0 ? EndpointState.ACTIVE
                    : network.wasLoaded(link) ? EndpointState.IDLE : EndpointState.OFFLINE;
                counts[status.ordinal()]++;
                if (status == state) selected.add(link);
            }
            matches = selected;
        }

        @Override
        public void readOnServer(int action, PacketBuffer buffer) throws IOException {
            if (action < SCROLL || action > REFRESH) return;
            UUID id = action == CONFIGURE || action == DISCONNECT ? new UUID(buffer.readLong(), buffer.readLong())
                : null;
            int value = switch (action) {
                case SCROLL, RESIZE, CONFIGURE -> buffer.readInt();
                case STATE -> buffer.readUnsignedByte();
                default -> 0;
            };
            int limit = action == CONFIGURE ? buffer.readInt() : 0;
            String filter = action == FILTER ? buffer.readStringFromBuffer(FILTER_LENGTH) : "";
            int roles = action == FILTER ? buffer.readUnsignedByte() : 0;
            Integer selectedDimension = action == DIMENSION && buffer.readBoolean() ? buffer.readInt() : null;
            ServerThreadUtil.addScheduledTask(() -> {
                if (!isValid() || !hasCard()) return;
                var network = WirelessComputationNetwork.get();
                if (network == null) return;
                UUID owner = data.getPlayer()
                    .getUniqueID();
                if (action == CONFIGURE || action == DISCONNECT) {
                    long now = data.getPlayer().worldObj.getTotalWorldTime();
                    if (lastMutation == now) return;
                    lastMutation = now;
                    if (action == CONFIGURE) network.configure(owner, id, value, limit);
                    else network.remove(owner, id);
                } else switch (action) {
                    case SCROLL -> offset = value;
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
                    case RESIZE -> visibleRows = Math.max(MIN_ROWS, Math.min(MAX_ROWS, value));
                    default -> {}
                }
                // Coalesce scrollbar drags and search keystrokes into a single visible slice per server tick.
                dirty = true;
            });
        }

        @Override
        @SideOnly(Side.CLIENT)
        public void readOnClient(int action, PacketBuffer buffer) throws IOException {
            if (action != SNAPSHOT) return;
            var next = buffer.readNBTTagCompoundFromBuffer();
            Minecraft.getMinecraft()
                .func_152344_a(() -> { if (isValid() && next != null) display = next; });
        }

        private boolean hasCard() {
            var card = data.getUsedItemStack();
            return card != null && card.stackSize == 1 && card.getItem() instanceof WirelessComputationCard;
        }

        private static NBTTagCompound writeRow(WirelessComputationNetwork network, Link link) {
            var pos = link.position();
            var row = new NBTTagCompound();
            row.setString(
                "id",
                link.id()
                    .toString());
            row.setInteger("dimension", pos.dimension());
            var world = DimensionManager.getWorld(pos.dimension());
            if (world != null)
                row.setString("dimensionName", Objects.toString(DimensionDef.getDimensionName(world), ""));
            row.setInteger("x", pos.x());
            row.setInteger("y", pos.y());
            row.setInteger("z", pos.z());
            row.setBoolean("sender", link.sender());
            row.setBoolean("online", network.wasLoaded(link));
            row.setInteger("priority", link.priority());
            row.setInteger("limit", link.limit());
            row.setLong("rate", network.rate(link));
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
    }
}
