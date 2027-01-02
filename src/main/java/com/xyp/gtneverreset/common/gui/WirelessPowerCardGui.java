package com.xyp.gtneverreset.common.gui;

import java.io.IOException;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.Comparator;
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
import com.xyp.gtneverreset.common.wireless.WirelessPowerRestart;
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

    public static final int MIN_ROWS = 3, MAX_ROWS = 14;
    public static final int SOURCES = 1, DEVICES = 2, PREVIOUS = 3, NEXT = 4, AUTO = 5, SELECT = 6, PAUSE = 7,
        REMOVE = 8, REFRESH = 9, RESIZE = 10, FILTER = 11, TELEPORT = 12, HIGHLIGHT = 13, OPEN = 14, CLOSE = 15,
        STATE = 16, DIMENSION = 17, MERGE_TYPES = 18, EXPAND_TYPE = 19, SCROLL_TO = 20, SCROLL_BY = 21,
        APPROVE_REQUEST = 22, DECLINE_REQUEST = 23, REVOKE_ACCESS = 24, SORT = 25, START_ONE = 26, START_ALL = 27,
        REPORT_SCROLL = 28, STEP = 29, LOCATE = 30, CLEAR_FILTER = 31, INPUT_PAGE = 32;
    private static final int INPUTS_PER_PAGE = 32;

    public enum PowerState {
        ALL,
        CONNECTED,
        OFFLINE,
        NO_POWER,
        PAUSED,
        UNAUTHORIZED,
        FAULTS,
        POWER_LOSS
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
        private int sort, overviewOffset, inputPage;
        private String inputController = "";
        private boolean selectFirst = true;
        private WeakReference<BaseMetaTileEntity> selectedController;
        private String step = "";
        private boolean locate;
        private String scope = "";
        private Map<String, Target> candidates = Map.of();
        private final Map<String, Attempt> attempts = new LinkedHashMap<>();
        private int serial, reportScroll, confirmTick, ack;
        private boolean batch, pending;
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
            if (init || ++ticks % 20 == 0 || scrollDirty || pending && ticks >= confirmTick) update(init);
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
            next.setInteger("ack", ack);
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
            List<DeviceRow> devices = sources && !pending ? List.of() : deviceRows(saved, owner);
            if (pending) confirm(saved, devices);
            if (!sources) devices = overview(devices, saved, next);
            if (!attempts.isEmpty()) next.setTag("restartLog", report());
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

            next.setInteger("sort", sort);
            int[] counts = new int[PowerState.values().length];
            int[] overall = new int[counts.length];
            List<DeviceRow> matches = new ArrayList<>();
            String query = DeviceRow.normalize(filter);
            Map<UUID, String> sourceNames = new HashMap<>();
            double transfer = 0;
            for (DeviceRow row : devices) {
                inspect(row, saved);
                count(overall, row);
                transfer += row.transfer;
                if (dimension != null && row.dimension() != dimension
                    || !query.isEmpty() && !row.matches(query, saved, sourceNames)) continue;
                count(counts, row);
                if (state == PowerState.ALL || state == row.status
                    || state == PowerState.FAULTS && row.fault()
                    || state == PowerState.POWER_LOSS && row.stopped()) matches.add(row);
            }
            switch (sort) {
                case 1 -> matches.sort(Comparator.comparing((DeviceRow row) -> !row.stopped() && !row.fault()));
                case 2 -> matches.sort(
                    Comparator.comparingDouble((DeviceRow row) -> row.transfer)
                        .reversed());
                case 3 -> matches.sort(Comparator.comparing(DeviceRow::name, String.CASE_INSENSITIVE_ORDER));
                default -> {}
            }
            next.setDouble("totalTransfer", transfer);
            next.setIntArray("overall", overall);
            next.setInteger("matched", matches.size());
            next.setInteger(
                "issues",
                (int) matches.stream()
                    .filter(DeviceRow::pendingIssue)
                    .count());
            next.setIntArray("stateCounts", counts);
            snapshot(matches, next);
            DeviceRow selected = select(matches);
            next.setBoolean("detail", selected != null);
            if (selected != null) {
                next.setTag("controller", selected.write(saved));
                next.setString("matchedInput", selected.matchedInput);
                if (selected.controller != null) {
                    int pages = (selected.members.size() + INPUTS_PER_PAGE - 1) / INPUTS_PER_PAGE;
                    if (!detail.equals(inputController)) {
                        inputController = detail;
                        inputPage = selected.matchPage;
                    }
                    inputPage = Math.max(0, Math.min(pages - 1, inputPage));
                    next.setInteger("inputPage", inputPage);
                    next.setInteger("inputPages", pages);
                    next.setInteger("firstInput", inputPage * INPUTS_PER_PAGE);
                    next.setTag("inputs", selected.inputs(saved, inputPage * INPUTS_PER_PAGE));
                }
                if (locate && mergeTypes) expandedTypes.add(selected.metaId());
            }
            List<DeviceRow> shown = mergeTypes ? grouped(matches) : matches;
            if (locate && selected != null) {
                int index = shown.indexOf(selected);
                if (index < offset || index >= offset + visibleRows) offset = index;
            }
            locate = false;
            return shown;
        }

        private static void count(int[] counts, DeviceRow row) {
            counts[PowerState.ALL.ordinal()]++;
            counts[row.status.ordinal()]++;
            if (row.fault()) counts[PowerState.FAULTS.ordinal()]++;
            if (row.stopped()) counts[PowerState.POWER_LOSS.ordinal()]++;
        }

        private DeviceRow select(List<DeviceRow> matches) {
            int index = -1;
            for (int i = 0; i < matches.size(); i++) {
                DeviceRow row = matches.get(i);
                if (detail.equals(row.key())) {
                    if (selectedController != null && selectedController.get() != row.controller) break;
                    index = i;
                    break;
                }
            }
            if (!step.isEmpty()) {
                int delta = step.startsWith("prev") ? -1 : 1;
                boolean issuesOnly = step.endsWith("Fault");
                int from = index < 0 && delta < 0 ? 0 : index;
                for (int i = 1; i <= matches.size(); i++) {
                    int candidate = Math.floorMod(from + delta * i, matches.size());
                    DeviceRow row = matches.get(candidate);
                    if (issuesOnly && !row.pendingIssue()) continue;
                    index = candidate;
                    locate = true;
                    break;
                }
                step = "";
            }
            if (index < 0 && selectFirst && !matches.isEmpty()) index = 0;
            selectFirst = false;
            DeviceRow selected = index < 0 ? null : matches.get(index);
            detail = selected == null ? "" : selected.key();
            selectedController = selected != null && selected.controller != null
                ? new WeakReference<>(selected.controller)
                : null;
            return selected;
        }

        private List<DeviceRow> grouped(List<DeviceRow> matches) {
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
            if (controller.getMetaTileEntity() != machine || controller.getWorld() != tile.getWorld()) return null;
            return controllers.computeIfAbsent(controller, WirelessPowerRestart::loaded) ? controller : null;
        }

        private void inspect(DeviceRow row, WirelessPowerSavedData saved) {
            row.status(saved);
            if (row.controller == null) {
                row.host = row.online == 0 ? "offline" : "single";
                row.block = row.host;
                return;
            }
            Attempt attempt = pending ? attempts.get(row.key()) : null;
            if (attempt != null && attempt.starting() && attempt.target.sameDevice(row)) {
                row.host = row.block = "starting";
                return;
            }
            row.host = WirelessPowerRestart.status(row.controller);
            row.block = row.stopped()
                ? WirelessPowerRestart.blocked(data.getPlayer(), saved, row.controller, row.members)
                : row.host;
        }

        // Only previously displayed, filtered controllers are eligible, including those on other pages or in folders.
        private void snapshot(List<DeviceRow> matches, NBTTagCompound next) {
            Map<String, Target> stopped = new LinkedHashMap<>();
            int startable = 0;
            for (DeviceRow row : matches) {
                if (!row.stopped()) continue;
                String id = row.key();
                Target previous = candidates.get(id);
                Target target = previous != null && previous.sameDevice(row) && previous.block.equals(row.block)
                    ? previous
                    : new Target(row);
                stopped.put(id, target);
                if (row.block.isEmpty()) startable++;
            }
            if (!stopped.equals(candidates)) scope = UUID.randomUUID()
                .toString();
            candidates = stopped;
            next.setString("scope", scope);
            next.setInteger("startable", startable);
            next.setInteger("stopped", stopped.size());
        }

        private void restart(WirelessPowerSavedData saved, boolean all, String target) {
            if (pending || sources || target.isEmpty() || candidates.isEmpty()) return;
            if (all ? !target.equals(scope) : !target.equals(detail) || !candidates.containsKey(target)) return;
            var player = data.getPlayer();
            var rows = deviceRows(saved, player.getUniqueID());
            Map<String, DeviceRow> live = new HashMap<>();
            for (DeviceRow row : rows) if (row.controller != null) live.put(row.key(), row);
            attempts.clear();
            reportScroll = 0;
            batch = all;
            serial++;
            for (Target candidate : all ? candidates.values() : List.of(candidates.get(target))) {
                DeviceRow row = live.get(candidate.id);
                String code = candidate.block;
                if (!candidate.sameDevice(row)) code = candidate.missing(saved);
                else if (code.isEmpty()) {
                    code = WirelessPowerRestart.start(player, saved, row.controller, row.members);
                }
                Attempt attempt = new Attempt(candidate, code);
                attempts.put(candidate.id, attempt);
                pending |= attempt.starting();
            }
            if (pending) {
                confirmTick = ticks + 20;
                if (!all && state == PowerState.POWER_LOSS) {
                    state = PowerState.ALL;
                    locate = true;
                }
            }
        }

        private void confirm(WirelessPowerSavedData saved, List<DeviceRow> devices) {
            if (ticks < confirmTick) return;
            Map<String, DeviceRow> live = new HashMap<>();
            for (DeviceRow row : devices) if (row.controller != null) live.put(row.key(), row);
            for (Attempt attempt : attempts.values()) {
                if (!attempt.starting()) continue;
                DeviceRow row = live.get(attempt.target.id);
                if (!attempt.target.sameDevice(row)) {
                    attempt.code = attempt.target.missing(saved);
                    continue;
                }
                String host = WirelessPowerRestart.status(row.controller);
                String problem = WirelessPowerRestart.blocked(data.getPlayer(), saved, row.controller, row.members);
                attempt.code = "loss".equals(host) ? "lost"
                    : !problem.isEmpty() ? problem : "run".equals(host) ? "restarted" : host;
            }
            pending = false;
        }

        private NBTTagCompound report() {
            var log = new NBTTagCompound();
            var rows = new NBTTagList();
            int maxScroll = Math.max(0, attempts.size() - visibleRows);
            reportScroll = Math.max(0, Math.min(maxScroll, reportScroll));
            int index = 0, running = 0, idle = 0, skipped = 0;
            for (Attempt attempt : attempts.values()) {
                switch (attempt.code) {
                    case "restarted" -> running++;
                    case "idle" -> idle++;
                    case "starting" -> {}
                    default -> skipped++;
                }
                if (index >= reportScroll && index < reportScroll + visibleRows) rows.appendTag(attempt.write());
                index++;
            }
            log.setInteger("serial", serial);
            log.setBoolean("batch", batch);
            log.setBoolean("pending", pending);
            log.setInteger("running", running);
            log.setInteger("idle", idle);
            log.setInteger("skipped", skipped);
            log.setInteger("total", attempts.size());
            log.setInteger("scroll", reportScroll);
            log.setInteger("maxScroll", maxScroll);
            log.setTag("rows", rows);
            return log;
        }

        private static final class Target {

            private final String id, name, block;
            private final int dimension, metaId, x, y, z;
            private final WeakReference<BaseMetaTileEntity> controller;
            private final List<UUID> inputs;

            private Target(DeviceRow row) {
                id = row.key();
                name = row.name();
                block = row.block;
                dimension = row.dimension();
                metaId = row.metaId();
                x = row.controller.xCoord;
                y = row.controller.yCoord;
                z = row.controller.zCoord;
                controller = new WeakReference<>(row.controller);
                inputs = row.members.stream()
                    .map(input -> input.connection().id)
                    .toList();
            }

            private boolean sameDevice(DeviceRow row) {
                if (row == null || row.controller == null
                    || controller.get() != row.controller
                    || row.members.size() != inputs.size()) return false;
                for (int i = 0; i < inputs.size(); i++) {
                    if (!inputs.get(i)
                        .equals(
                            row.members.get(i)
                                .connection().id))
                        return false;
                }
                return true;
            }

            private String missing(WirelessPowerSavedData saved) {
                for (UUID input : inputs) {
                    Connection connection = saved.connection(input);
                    if (connection == null) return "removed";
                    if (connection.loadedTile() == null) return "offline";
                }
                var world = DimensionManager.getWorld(dimension);
                return world == null || !world.getChunkProvider()
                    .chunkExists(x >> 4, z >> 4) ? "offline" : "removed";
            }
        }

        private static final class Attempt {

            private final Target target;
            private String code;

            private Attempt(Target target, String code) {
                this.target = target;
                this.code = code;
            }

            private boolean starting() {
                return "starting".equals(code);
            }

            private NBTTagCompound write() {
                var row = new NBTTagCompound();
                row.setString("id", target.id);
                row.setString("name", target.name);
                row.setInteger("metaId", target.metaId);
                row.setInteger("dimension", target.dimension);
                row.setString("dimensionName", dimensionName(target.dimension));
                row.setInteger("x", target.x);
                row.setInteger("y", target.y);
                row.setInteger("z", target.z);
                row.setString("code", code);
                return row;
            }
        }

        @SideOnly(Side.CLIENT)
        public void request(int action, String target) {
            if (!isValid()) return;
            syncToServer(action, buffer -> buffer.writeStringToBuffer(target));
        }

        @Override
        public void readOnServer(int action, PacketBuffer buffer) throws IOException {
            if (action < SOURCES || action > INPUT_PAGE) return;
            String target = buffer.readStringFromBuffer(64);
            ServerThreadUtil.addScheduledTask(() -> handleAction(action, target));
        }

        private void handleAction(int action, String target) {
            if (!isValid() || !hasCard() || data.getPlayer().openContainer != container) return;
            ItemStack card = container.card();
            boolean sourceAction = action == SELECT || action >= APPROVE_REQUEST && action <= REVOKE_ACCESS;
            boolean starting = action == START_ONE || action == START_ALL;
            if (starting) ack++;
            long now = data.getPlayer().worldObj.getTotalWorldTime();
            if (sourceAction || starting
                || action < STATE && action != RESIZE && action != FILTER && action != OPEN && action != CLOSE) {
                if (lastAction == now || starting && sources) {
                    if (starting) scrollDirty = true;
                    return;
                }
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
            if (sources && action >= STATE) return;
            UUID id = null;
            if (action == PAUSE || action == REMOVE || action == TELEPORT || action == HIGHLIGHT) {
                try {
                    id = UUID.fromString(target);
                } catch (IllegalArgumentException invalid) {
                    return;
                }
            }
            switch (action) {
                case SOURCES, DEVICES -> {
                    if (!sources) overviewOffset = offset;
                    sources = action == SOURCES;
                    offset = sources ? 0 : overviewOffset;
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
                    if (sources || target.isEmpty()) return;
                    var rows = display.getTagList("rows", 10);
                    for (int i = 0; i < rows.tagCount(); i++) {
                        var row = rows.getCompoundTagAt(i);
                        if (row.getInteger("typeCount") <= 1 && target.equals(row.getString("id"))) {
                            detail = target;
                            selectedController = null;
                            break;
                        }
                    }
                }
                case CLOSE -> detail = "";
                case SORT -> {
                    try {
                        int mode = Integer.parseInt(target);
                        if (mode < 0 || mode > 3) return;
                        sort = mode;
                        offset = 0;
                        locate = true;
                    } catch (NumberFormatException invalid) {
                        return;
                    }
                }
                case STEP -> {
                    if ("selected".equals(target)) {
                        locate = true;
                        break;
                    }
                    if (!Set.of("prev", "next", "prevFault", "nextFault")
                        .contains(target)) return;
                    step = target;
                }
                case CLEAR_FILTER -> clearFilter();
                case INPUT_PAGE -> {
                    if (detail.isEmpty() || !detail.equals(
                        display.getCompoundTag("controller")
                            .getString("id")))
                        return;
                    if (target.equals("next")) inputPage++;
                    else if (target.equals("prev")) inputPage--;
                    else return;
                }
                case LOCATE -> {
                    if (!attempts.containsKey(target)) return;
                    clearFilter();
                    selectFirst = false;
                    detail = target;
                    selectedController = attempts.get(target).target.controller;
                    locate = true;
                }
                case START_ONE, START_ALL -> restart(saved, action == START_ALL, target);
                case REPORT_SCROLL -> {
                    try {
                        reportScroll = Integer.parseInt(target);
                    } catch (NumberFormatException invalid) {
                        return;
                    }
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
                    resetSelection();
                }
                case DIMENSION -> {
                    try {
                        dimension = target.isEmpty() ? null : Integer.valueOf(target);
                    } catch (NumberFormatException invalid) {
                        return;
                    }
                    resetSelection();
                }
                case MERGE_TYPES -> {
                    WirelessPowerCard.toggleGrouping(card, data.getPlayer());
                    expandedTypes.clear();
                    offset = 0;
                    locate = true;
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
                        else if (display.getCompoundTag("controller")
                            .getInteger("metaId") == type) detail = "";
                        break;
                    }
                }
                case REFRESH -> {}
                case RESIZE -> {
                    try {
                        visibleRows = Math.max(MIN_ROWS, Math.min(MAX_ROWS, Integer.parseInt(target)));
                        locate = true;
                    } catch (NumberFormatException invalid) {
                        return;
                    }
                }
                case FILTER -> {
                    filter = target.trim();
                    inputController = "";
                    resetSelection();
                }
                default -> {}
            }
            update(false);
        }

        private void clearFilter() {
            filter = "";
            state = PowerState.ALL;
            dimension = null;
            resetSelection();
        }

        private void resetSelection() {
            locate = true;
            selectFirst = true;
            offset = 0;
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
                        offset = overviewOffset;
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
            private int online, connected;
            private boolean paused, ready;
            private double transfer;
            private int matchPage;
            private String host = "single", block = "single", matchedInput = "";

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

            private String name() {
                return controller == null ? members.get(0)
                    .connection().name
                    : controller.getMetaTileEntity()
                        .getLocalName();
            }

            private boolean stopped() {
                return "loss".equals(host);
            }

            private boolean fault() {
                return status == PowerState.OFFLINE || status == PowerState.NO_POWER
                    || status == PowerState.UNAUTHORIZED;
            }

            private boolean pendingIssue() {
                return stopped() || "service".equals(host) || connected != members.size();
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
                        boolean powered = allowed && WirelessPowerSavedData.balance(source)
                            .signum() > 0;
                        ready &= powered;
                        if (powered && !member.paused() && snapshot.tile() != null) connected++;
                        transfer += snapshot.averageTransfer();
                    }
                    status = paused ? PowerState.PAUSED
                        : !authorized ? PowerState.UNAUTHORIZED
                            : online == 0 ? PowerState.OFFLINE : !ready ? PowerState.NO_POWER : PowerState.CONNECTED;
                }
                return status;
            }

            private boolean matches(String query, WirelessPowerSavedData saved, Map<UUID, String> sourceNames) {
                if (controller != null && (normalize(name()).contains(query)
                    || searchPosition(dimension(), controller.xCoord, controller.yCoord, controller.zCoord)
                        .contains(query)))
                    return true;
                for (ConnectionSnapshot input : members) {
                    Connection connection = input.connection();
                    if (normalize(connection.name).contains(query)
                        || sourceNames.computeIfAbsent(connection.powerSource(), id -> normalize(saved.name(id)))
                            .contains(query)
                        || searchPosition(connection.dimension, connection.x, connection.y, connection.z)
                            .contains(query)) {
                        if (controller != null) {
                            matchedInput = connection.id.toString();
                            matchPage = members.indexOf(input) / INPUTS_PER_PAGE;
                        }
                        return true;
                    }
                }
                return false;
            }

            private static String normalize(String text) {
                return text.toLowerCase(Locale.ROOT)
                    .replace(" ", "")
                    .replace(",", "")
                    .replace("，", "");
            }

            private static String searchPosition(int dimension, int x, int y, int z) {
                return "d" + dimension + x + y + z;
            }

            private NBTTagList inputs(WirelessPowerSavedData saved, int first) {
                var inputs = new NBTTagList();
                int end = Math.min(members.size(), first + INPUTS_PER_PAGE);
                for (int i = first; i < end; i++) {
                    DeviceRow input = new DeviceRow(members.get(i));
                    inputs.appendTag(input.write(saved));
                }
                return inputs;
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
                row.setInteger("connected", connected);
                row.setString("host", host);
                row.setString("block", block);
                UUID source = first.powerSource();
                row.setString("source", source.toString());
                row.setString(
                    "balance",
                    saved.canUseSource(first.owner, source) ? WirelessPowerSavedData.balance(source)
                        .toString() : "");
                row.setBoolean("loaded", online > 0);
                row.setBoolean("paused", paused);
                row.setBoolean("ready", ready);
                row.setDouble("transfer", transfer);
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
