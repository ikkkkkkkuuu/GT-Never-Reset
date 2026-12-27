package com.xyp.gtneverreset.common.projector;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.WorldSavedData;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.util.Constants;

import com.github.bsideup.jabel.Desugar;
import com.gtnewhorizon.gtnhlib.util.map.ItemStackMap;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.Material;
import com.xyp.gtneverreset.common.projector.ProjectorWirelessAccess.Link;
import com.xyp.gtneverreset.common.wireless.WirelessCardInventory;
import com.xyp.gtneverreset.config.ProjectorConfig;
import com.xyp.gtneverreset.config.ToolsConfig;

import appeng.api.AEApi;
import appeng.api.config.CraftingAllow;
import appeng.api.config.SecurityPermissions;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.storage.data.IAEItemStack;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

public final class ProjectorMaterialCrafting {

    public static final ProjectorMaterialCrafting INSTANCE = new ProjectorMaterialCrafting();
    private static final int SIMULATION_ROUND_CELLS = 256;
    private static final long SIMULATION_BUDGET_NANOS = 2_000_000L;
    private static final int MAX_WAIT_TICKS = 20 * 60 * 30;
    private static final int CPU_RETRY_TICKS = 10;
    private static final int MAX_SUBMISSION_ATTEMPTS = 2;
    private static final String RECEIPT = "ProjectorWorkOrder";
    private long tick;
    private Orders ledger;
    private boolean checkedStorage;

    private ProjectorMaterialCrafting() {}

    public static boolean[] craftable(EntityPlayerMP player, ItemStack[] items) {
        return craftable(player, items, new int[items.length]);
    }

    public static boolean[] craftable(EntityPlayerMP player, ItemStack[] items, int[] incoming) {
        return craftable(player, items, incoming, ProjectorServer.projectorAt(player, 0));
    }

    public static boolean[] craftable(EntityPlayerMP player, ItemStack[] items, int[] incoming, ItemStack projector) {
        var networks = connections(player, ProjectorWirelessAccess.binding(projector));
        boolean[] result = new boolean[items.length];
        if (networks.isEmpty()) return result;
        for (int i = 0; i < items.length; i++) {
            IAEItemStack item = AEItemStack.create(items[i]);
            if (item == null) continue;
            incoming[i] = incoming(item, networks, Integer.MAX_VALUE);
            for (Connection connection : networks.values()) {
                if (hasPattern(player, connection, item)) {
                    result[i] = true;
                    break;
                }
            }
        }
        return result;
    }

    public static void request(EntityPlayerMP player, ProjectorPlan plan) {
        request(player, plan, ProjectorServer.projectorAt(player, 0), false);
    }

    public static void request(EntityPlayerMP player, ProjectorPlan plan, ItemStack projector, boolean entire) {
        enqueue(player, plan, projector, entire, false, false, plan.isBatch(), null);
    }

    static void request(EntityPlayerMP player, ProjectorPlan plan, int location) {
        enqueue(player, plan, ProjectorServer.projectorAt(player, location), false, true, false, plan.isBatch(), null);
    }

    static boolean supply(EntityPlayerMP player, ProjectorPlan plan, ItemStack projector, boolean batch,
        List<Material> requirements) {
        return enqueue(player, plan, projector, false, true, true, batch, requirements);
    }

    private static boolean enqueue(EntityPlayerMP player, ProjectorPlan plan, ItemStack projector, boolean entire,
        boolean build, boolean automatic, boolean batch, List<Material> requirements) {
        if (!ToolsConfig.enableMultiblockProjector) return false;
        Orders orders = INSTANCE.orders(true);
        if (orders == null || projector == null
            || WirelessCardInventory.location(player, projector) == Integer.MIN_VALUE) return false;
        Batch existing = orders.batches.get(player.getUniqueID());
        if (existing != null) {
            if (build && existing.acceptBuild(player, projector, plan, automatic, batch)) return true;
            // #tr gtneverreset.projector.crafting.busy
            // # A projector order or refund is already being processed.
            // # zh_CN 已有投影仪订单或退料正在处理。
            player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.crafting.busy"));
            return true;
        }
        String binding = ProjectorWirelessAccess.binding(projector);
        var networks = connections(player, binding);
        if (networks.isEmpty()) {
            if (!automatic) reportNoNetwork(player);
            return false;
        }
        if (automatic && requirements.stream()
            .noneMatch(m -> {
                IAEItemStack item = AEItemStack.create(m.stack());
                return item != null && (incoming(item, networks, m.count()) > 0 || networks.values()
                    .stream()
                    .anyMatch(c -> hasPattern(player, c, item)));
            })) return false;
        Batch order = new Batch(orders, player, plan, projector, entire, build, automatic, batch);
        if (requirements != null) order.add(requirements);
        orders.batches.put(player.getUniqueID(), order);
        orders.markDirty();
        // #tr gtneverreset.projector.crafting.planning
        // # Checking the projection for materials to craft…
        // # zh_CN 正在检查投影方案中需要合成的材料……
        player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.crafting.planning"));
        return true;
    }

    static boolean awaitingBuild(EntityPlayerMP player) {
        Orders orders = INSTANCE.orders(false);
        Batch order = orders == null ? null : orders.batches.get(player.getUniqueID());
        return order != null && order.build && !order.refunding;
    }

    static boolean cancel(EntityPlayerMP player) {
        Orders orders = INSTANCE.orders(false);
        Batch order = orders == null ? null : orders.batches.get(player.getUniqueID());
        if (order == null || order.refunding) return false;
        order.close();
        // #tr gtneverreset.projector.crafting.stopped
        // # Order cancelled. Collected parts will be returned to ME or your inventory.
        // # zh_CN 已取消投影仪订单，已接收的材料将退至 ME 或背包。
        player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.crafting.stopped"));
        return true;
    }

    private Orders orders(boolean create) {
        if (ledger != null || checkedStorage && !create) return ledger;
        var world = DimensionManager.getWorld(0);
        if (world == null || world.mapStorage == null) return null;
        if (!checkedStorage) {
            ledger = (Orders) world.mapStorage.loadData(Orders.class, Orders.NAME);
            checkedStorage = true;
        }
        if (ledger == null && create) {
            ledger = new Orders(Orders.NAME);
            world.mapStorage.setData(Orders.NAME, ledger);
        }
        return ledger;
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        tick++;
        Orders orders = orders(false);
        if (orders == null || orders.batches.isEmpty()) return;
        Map<UUID, EntityPlayerMP> players = new LinkedHashMap<>();
        for (Object entry : MinecraftServer.getServer()
            .getConfigurationManager().playerEntityList)
            if (entry instanceof EntityPlayerMP player && !player.isDead
                && player.playerNetServerHandler != null
                && player.playerNetServerHandler.netManager.isChannelOpen()) players.put(player.getUniqueID(), player);
        long deadline = System.nanoTime() + SIMULATION_BUDGET_NANOS;
        int remaining = orders.batches.size();
        while (remaining-- > 0) {
            var iterator = orders.batches.entrySet()
                .iterator();
            var next = iterator.next();
            UUID owner = next.getKey();
            Batch order = next.getValue();
            EntityPlayerMP player = players.get(owner);
            boolean finished = false;
            try {
                finished = order.advance(player, tick, deadline);
            } catch (RuntimeException e) {
                GTNeverReset.LOG.error("could not process projector order for {}", owner, e);
                order.close();
                // #tr gtneverreset.projector.crafting.error
                // # The remaining projector crafting orders could not be processed.
                // # zh_CN 无法处理剩余的投影材料合成订单。
                if (player != null)
                    player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.crafting.error"));
            }
            orders.batches.remove(owner);
            if (finished) orders.markDirty();
            else orders.batches.put(owner, order);
            if (System.nanoTime() >= deadline) break;
        }
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (ledger == null) return;
        Batch batch = ledger.batches.get(event.player.getUniqueID());
        if (batch != null) {
            batch.online.clear();
            batch.cancelCalculation();
        }
    }

    public void clear() {
        if (ledger != null) {
            for (Batch batch : ledger.batches.values()) batch.cancelCalculation();
            ledger.markDirty();
        }
        ledger = null;
        checkedStorage = false;
        tick = 0;
    }

    private static Map<IGrid, Connection> connections(EntityPlayerMP player, String binding) {
        Map<IGrid, Connection> connections = new LinkedHashMap<>();
        ProjectorWirelessAccess.find(player, binding, SecurityPermissions.CRAFT)
            .forEach((grid, access) -> {
                ICraftingGrid crafting = grid.getCache(ICraftingGrid.class);
                if (crafting != null && access.key() != null
                    && ProjectorWirelessAccess.allowed(grid, player, SecurityPermissions.EXTRACT))
                    connections.put(grid, new Connection(crafting, access));
            });
        return connections;
    }

    private static boolean hasPattern(EntityPlayerMP player, Connection connection, IAEItemStack item) {
        return !connection.crafting.getCraftingFor(item, null, 0, player.worldObj)
            .isEmpty() || connection.crafting.canEmitFor(item);
    }

    private static int incoming(IAEItemStack item, Map<IGrid, Connection> connections, int limit) {
        int amount = limit;
        for (Connection connection : connections.values()) {
            for (var cpu : connection.crafting.getCpus()) {
                if (!cpu.isBusy() || !cpu.isCraftingLinkStandalone()) continue;
                var output = cpu.getFinalMultiOutput();
                if (item.equals(output)) {
                    amount -= (int) Math.max(0, Math.min(amount, output.getStackSize()));
                    if (amount == 0) return limit;
                }
            }
        }
        return limit - amount;
    }

    private static void reportNoNetwork(EntityPlayerMP player) {
        // #tr gtneverreset.projector.crafting.no_network
        // # No accessible ME network. Check the projector link, wireless terminal and permissions.
        // # zh_CN 无可用 ME 网络，请检查投影仪绑定、随身终端及网络权限。
        player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.crafting.no_network"));
    }

    @Desugar
    private record Connection(ICraftingGrid crafting, Link access) {}

    @Desugar
    private record Calculation(ProjectorDelivery order, IAEItemStack item, int amount, IGrid grid,
        Future<ICraftingJob> future) {}

    public static final class Orders extends WorldSavedData {

        private static final String NAME = "GTNR_ProjectorMaterialOrders";
        private final Map<UUID, Batch> batches = new LinkedHashMap<>();
        private NBTTagList unresolved = new NBTTagList();

        public Orders(String name) {
            super(name);
        }

        @Override
        public void readFromNBT(NBTTagCompound tag) {
            batches.clear();
            unresolved = (NBTTagList) tag.getTagList("Unresolved", Constants.NBT.TAG_COMPOUND)
                .copy();
            NBTTagList entries = tag.getTagList("Requests", Constants.NBT.TAG_COMPOUND);
            for (int i = 0; i < entries.tagCount(); i++) {
                NBTTagCompound entry = entries.getCompoundTagAt(i);
                UUID owner = new UUID(entry.getLong("OwnerMost"), entry.getLong("OwnerLeast"));
                try {
                    if (!entry.hasKey("OwnerMost", Constants.NBT.TAG_LONG)
                        || !entry.hasKey("OwnerLeast", Constants.NBT.TAG_LONG)
                        || batches.containsKey(owner))
                        throw new IllegalArgumentException("Missing or duplicate order owner");
                    batches.put(owner, new Batch(this, entry));
                } catch (RuntimeException invalid) {
                    unresolved.appendTag(entry.copy());
                    GTNeverReset.LOG.warn("Kept unreadable projector order {} for recovery", owner, invalid);
                }
            }
        }

        @Override
        public void writeToNBT(NBTTagCompound tag) {
            NBTTagList entries = new NBTTagList();
            batches.forEach((owner, batch) -> {
                NBTTagCompound entry = batch.write();
                entry.setLong("OwnerMost", owner.getMostSignificantBits());
                entry.setLong("OwnerLeast", owner.getLeastSignificantBits());
                entries.appendTag(entry);
            });
            tag.setTag("Requests", entries);
            if (unresolved.tagCount() > 0) tag.setTag("Unresolved", unresolved.copy());
        }
    }

    static final class Batch {

        private final Orders ledger;
        private final ProjectorPlan plan;
        private final int playerId;
        private final String receipt;
        final String binding;
        private WeakReference<EntityPlayerMP> online = new WeakReference<>(null);
        private final boolean entire, batch;
        private final NBTTagCompound snapshot;
        private boolean build, automatic;
        private final List<ProjectorDelivery> lines = new ArrayList<>();
        private final Map<ItemStack, ProjectorDelivery> byItem = new ItemStackMap<>(true);
        private int remaining = MAX_WAIT_TICKS;
        private long previousTick, retryAt, nextReconnect;
        private boolean refunding, queued, building, waiting, reportedWait, processing, cancelRestoredJobs;
        private int cursor, submitted;
        private ProjectorSimulation simulation;
        private ProjectorMaterialPlan site;
        private Calculation calculation;

        Batch(Orders ledger, EntityPlayerMP player, ProjectorPlan plan, ItemStack projector, boolean entire,
            boolean build, boolean automatic, boolean batch) {
            this.ledger = ledger;
            this.plan = plan.copy();
            snapshot = this.plan.writeToNBT();
            this.entire = entire;
            this.build = build;
            this.automatic = automatic;
            this.batch = batch;
            binding = ProjectorWirelessAccess.binding(projector);
            playerId = AEApi.instance()
                .registries()
                .players()
                .getID(player);
            online = new WeakReference<>(player);
            receipt = UUID.randomUUID()
                .toString();
            if (build) {
                projector.getTagCompound()
                    .setString(RECEIPT, receipt);
                WirelessCardInventory.sync(player, projector);
            }
        }

        Batch(Orders ledger, NBTTagCompound tag) {
            this.ledger = ledger;
            plan = new ProjectorPlan();
            plan.readFromNBT(tag.getCompoundTag(ProjectorPlan.TAG));
            snapshot = plan.writeToNBT();
            binding = tag.hasKey("Binding") ? tag.getString("Binding") : null;
            receipt = tag.getString(RECEIPT);
            playerId = tag.getInteger("PlayerId");
            entire = tag.getBoolean("Entire");
            build = tag.getBoolean("Build");
            automatic = tag.getBoolean("Automatic");
            batch = tag.getBoolean("Batch");
            queued = tag.getBoolean("Ready");
            refunding = tag.getBoolean("Refund");
            submitted = tag.getInteger("Sent");
            remaining = tag.getInteger("Remaining");
            NBTTagList saved = tag.getTagList("Lines", Constants.NBT.TAG_COMPOUND);
            NBTTagList unreadable = new NBTTagList();
            for (int i = 0; i < saved.tagCount(); i++) {
                NBTTagCompound raw = saved.getCompoundTagAt(i);
                ProjectorDelivery line = null;
                try {
                    line = ProjectorDelivery.load(ledger, this, raw);
                } catch (RuntimeException broken) {
                    GTNeverReset.LOG
                        .warn("Invalid projector delivery in order {}. Refunding known materials.", receipt, broken);
                    refunding = true;
                    if (raw.hasKey("Job")) {
                        NBTTagCompound inventory = (NBTTagCompound) raw.copy();
                        inventory.removeTag("Job");
                        try {
                            line = ProjectorDelivery.load(ledger, this, inventory);
                        } catch (RuntimeException unreadableItem) {
                            GTNeverReset.LOG
                                .warn("Cannot decode projector stock for order {}", receipt, unreadableItem);
                        }
                    }
                }
                if (line == null) {
                    unreadable.appendTag(raw.copy());
                    refunding = true;
                } else add(line);
            }
            if (unreadable.tagCount() > 0) {
                NBTTagCompound recovery = (NBTTagCompound) tag.copy();
                recovery.setTag("Lines", unreadable);
                ledger.unresolved.appendTag(recovery);
            }
            // Reconnect only on a server tick, after map storage has finished loading.
            cancelRestoredJobs = refunding;
        }

        NBTTagCompound write() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setTag(ProjectorPlan.TAG, plan.writeToNBT());
            if (binding != null) tag.setString("Binding", binding);
            tag.setString(RECEIPT, receipt);
            tag.setInteger("PlayerId", playerId);
            tag.setBoolean("Entire", entire);
            tag.setBoolean("Build", build);
            tag.setBoolean("Automatic", automatic);
            tag.setBoolean("Batch", batch);
            tag.setBoolean("Ready", queued);
            tag.setBoolean("Refund", refunding);
            tag.setInteger("Sent", submitted);
            tag.setInteger("Remaining", remaining);
            NBTTagList saved = new NBTTagList();
            for (ProjectorDelivery line : lines) saved.appendTag(line.save());
            tag.setTag("Lines", saved);
            return tag;
        }

        private void add(List<Material> required) {
            for (Material material : required) add(new ProjectorDelivery(ledger, this, material));
            queued = true;
            ledger.markDirty();
        }

        private void add(ProjectorDelivery line) {
            lines.add(line);
            byItem.put(line.material.stack(), line);
        }

        boolean authorized(ISecurityGrid security) {
            if (security == null || binding != null && !security.isAvailable()) return false;
            // AE's player overload also honors a currently active operator override.
            EntityPlayerMP player = online.get();
            if (player != null && !player.isDead
                && player.playerNetServerHandler != null
                && player.playerNetServerHandler.netManager.isChannelOpen())
                return security.hasPermission(player, SecurityPermissions.EXTRACT)
                    && security.hasPermission(player, SecurityPermissions.CRAFT);
            return playerId >= 0 && security.hasPermission(playerId, SecurityPermissions.EXTRACT)
                && security.hasPermission(playerId, SecurityPermissions.CRAFT);
        }

        int held(ItemStack item, int count, boolean take) {
            ProjectorDelivery line = byItem.get(item);
            if (line == null || !building) return 0;
            return take ? line.withdraw(count) : Math.min(count, line.stock());
        }

        boolean allowsPartial() {
            return automatic && ProjectorConfig.partialBuild;
        }

        private boolean acceptBuild(EntityPlayerMP player, ItemStack projector, ProjectorPlan request, boolean partial,
            boolean array) {
            if (build || refunding
                || entire
                || batch != array
                || !snapshot.equals(request.writeToNBT())
                || !Objects.equals(binding, ProjectorWirelessAccess.binding(projector))) return false;
            build = true;
            automatic = partial;
            projector.getTagCompound()
                .setString(RECEIPT, receipt);
            WirelessCardInventory.sync(player, projector);
            ledger.markDirty();
            // #tr gtneverreset.projector.crafting.continue_build
            // # The current order will start construction when its parts arrive.
            // # zh_CN 已关联进行中的订单，备料后自动施工。
            player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.crafting.continue_build"));
            return true;
        }

        void handedOver() {
            // The build's own persisted escrow is the only owner after reserve(), even across a save.
            refunding = true;
            ledger.markDirty();
        }

        boolean matches(ItemStack stack) {
            return stack != null && stack.hasTagCompound()
                && receipt.equals(
                    stack.getTagCompound()
                        .getString(RECEIPT))
                && Objects.equals(binding, ProjectorWirelessAccess.binding(stack))
                && (snapshot.equals(
                    stack.getTagCompound()
                        .getCompoundTag(ProjectorPlan.TAG))
                    || snapshot.equals(
                        ProjectorPlan.read(stack)
                            .writeToNBT()));
        }

        private ItemStack target(EntityPlayerMP player) {
            for (ItemStack stack : WirelessCardInventory.carried(player)) if (matches(stack)) return stack;
            return null;
        }

        boolean advance(EntityPlayerMP player, long now, long deadline) {
            if (online.get() != player) online = new WeakReference<>(player);
            if (cancelRestoredJobs) {
                close();
                cancelRestoredJobs = false;
            }
            if (!ToolsConfig.enableMultiblockProjector) {
                if (!refunding) close();
                return refund(player, now, deadline);
            }
            if (building) {
                if (player != null && ProjectorBuilder.isBuilding(player)) return false;
                close();
            }
            if (refunding) return refund(player, now, deadline);
            if (now >= nextReconnect) {
                processing = false;
                for (ProjectorDelivery line : lines) {
                    line.reconnect();
                    processing |= line.processing();
                }
                nextReconnect = now + 20;
                ledger.markDirty();
            }
            if (previousTick != 0 && !processing) remaining -= (int) (now - previousTick);
            previousTick = now;
            if (remaining <= 0) {
                // #tr gtneverreset.projector.crafting.expired
                // # Projector order timed out. Collected materials will be returned.
                // # zh_CN 投影仪订单等待超时，已接收的材料将退回。
                if (player != null)
                    player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.crafting.expired"));
                close();
                return false;
            }
            if (player == null || now < retryAt) return false;
            if (!entire && plan.isPlaced() && player.dimension != plan.dimension) return false;
            if (build && (!ProjectorConfig.buildEnabled || player.capabilities.isCreativeMode
                || !player.capabilities.allowEdit
                || target(player) == null)) {
                cancel(player);
                return false;
            }
            if (!queued) {
                prepare(player, deadline);
                return false;
            }
            if (calculation != null) {
                if (calculation.future.isDone()) finishCalculation(player, connections(player, binding));
                return false;
            }
            if (cursor >= lines.size()) {
                if (!waiting) {
                    ready(player);
                    return false;
                }
                cursor = 0;
                waiting = false;
                retryAt = now + CPU_RETRY_TICKS;
                return false;
            }
            ProjectorDelivery line = lines.get(cursor++);
            if (line.active(now)) {
                waiting = true;
                return false;
            }
            if (line.skipped) return false;
            int shortage = missing(player, line);
            if (shortage <= 0) return false;
            var networks = connections(player, binding);
            if (networks.isEmpty()) {
                waiting = true;
                retryAt = now + 40;
                return false;
            }
            IAEItemStack item = AEItemStack.create(line.material.stack());
            int amount = shortage - incoming(item, networks, shortage);
            if (amount > 0) startCalculation(player, networks, line, item, amount);
            else waiting = build || waiting;
            return false;
        }

        private int missing(EntityPlayerMP player, ProjectorDelivery line) {
            int remaining = Math.max(0, line.material.count() - line.stock());
            return remaining
                - ProjectorBuildMaterials.availableForOrder(player, binding, line.material.stack(), remaining);
        }

        private void prepare(EntityPlayerMP player, long deadline) {
            if (site == null) {
                if (simulation == null) simulation = new ProjectorSimulation(
                    plan.batchProjection ? plan.batchSettings() : plan.settings(),
                    SIMULATION_ROUND_CELLS);
                if (!simulation.step(Math.max(1, deadline - System.nanoTime()))) return;
                ProjectorStructure shape = simulation.result();
                simulation = null;
                if (shape == null || shape.isEmpty() || !shape.failure.isEmpty() || !shape.limit.isEmpty()) {
                    player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.build.incomplete"));
                    close();
                    return;
                }
                if (entire || !plan.isPlaced()) {
                    add(ProjectorMaterialPlan.materials(shape, plan));
                    return;
                }
                site = new ProjectorMaterialPlan(shape, plan);
            }
            if (!site.advance(player, deadline)) return;
            var required = site.outstanding();
            site = null;
            if (required == null) {
                // #tr gtneverreset.projector.crafting.unavailable
                // # Could not inspect the full site. Check range, array and loaded chunks.
                // # zh_CN 现场检查未完成，请检查距离、阵列和区块加载状态。
                player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.crafting.unavailable"));
                close();
            } else add(required);
        }

        private void ready(EntityPlayerMP player) {
            int failed = 0;
            for (ProjectorDelivery line : lines) if (line.skipped) failed++;
            if (submitted == 0 && failed == 0) {
                // #tr gtneverreset.projector.crafting.no_orders
                // # This projection needs no new ME crafting orders.
                // # zh_CN 当前投影方案没有需要新下单的材料。
                player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.crafting.no_orders"));
            } else {
                // #tr gtneverreset.projector.crafting.result
                // # Processed %s ME crafting jobs. %s materials could not be supplied.
                // # zh_CN 已处理 %s 项 ME 合成，%s 种材料无法备齐。
                player.addChatMessage(
                    new ChatComponentTranslation("gtneverreset.projector.crafting.result", submitted, failed));
            }
            if (!build || failed != 0 && !allowsPartial()) {
                close();
                return;
            }
            ItemStack projector = target(player);
            if (projector == null) {
                close();
                return;
            }
            int slot = WirelessCardInventory.location(player, projector);
            building = true;
            ProjectorBuilder.request(player, slot, batch, this);
            if (!ProjectorBuilder.isBuilding(player)) close();
        }

        private void startCalculation(EntityPlayerMP player, Map<IGrid, Connection> networks, ProjectorDelivery line,
            IAEItemStack item, int amount) {
            boolean busy = false;
            for (var entry : networks.entrySet()) {
                Connection connection = entry.getValue();
                if (!hasPattern(player, connection, item)) continue;
                String key = connection.access.key();
                if (line.attempts.getOrDefault(key, 0) >= MAX_SUBMISSION_ATTEMPTS) continue;
                var cpus = connection.crafting.getCpus();
                if (cpus.isEmpty()) busy = true;
                for (var cpu : cpus) {
                    if (cpu.getCraftingAllowMode() == CraftingAllow.ONLY_NONPLAYER) continue;
                    if (cpu.isBusy()) {
                        busy = true;
                        continue;
                    }
                    try {
                        Future<ICraftingJob> job = connection.crafting.beginCraftingJob(
                            player.worldObj,
                            entry.getKey(),
                            connection.access.source(),
                            item.copy()
                                .setStackSize(amount),
                            null);
                        calculation = new Calculation(line, item, amount, entry.getKey(), job);
                        waiting = true;
                        return;
                    } catch (RuntimeException e) {
                        GTNeverReset.LOG.error("could not calculate projector material {}", line.material.stack(), e);
                        line.attempts.put(key, MAX_SUBMISSION_ATTEMPTS);
                        break;
                    }
                }
            }
            if (busy || line.retrying() && line.attempts.isEmpty()) {
                waiting = true;
                if (!reportedWait) {
                    reportedWait = true;
                    // #tr gtneverreset.projector.crafting.waiting
                    // # Waiting for an available ME crafting CPU. The order will retry for up to 30 minutes.
                    // # zh_CN 正在等待空闲的 ME 合成 CPU，将自动重试，最长等待 30 分钟。
                    player.addChatMessage(new ChatComponentTranslation("gtneverreset.projector.crafting.waiting"));
                }
                return;
            }
            line.skipped = true;
            ledger.markDirty();
            // #tr gtneverreset.projector.crafting.skipped
            // # Cannot craft %s × %s. Check available patterns, ingredients and CPU capacity.
            // # zh_CN 无法合成 %s × %s，请检查样板、原料或 CPU 容量。
            player.addChatMessage(
                new ChatComponentTranslation(
                    "gtneverreset.projector.crafting.skipped",
                    line.material.stack()
                        .func_151000_E(),
                    amount));
        }

        private void finishCalculation(EntityPlayerMP player, Map<IGrid, Connection> connections) {
            Calculation finished = calculation;
            calculation = null;
            ProjectorDelivery line = finished.order;
            int shortage = missing(player, line);
            Connection connection = connections.get(finished.grid);
            if (connection == null || shortage <= 0
                || shortage - incoming(finished.item, connections, shortage) != finished.amount
                || !hasPattern(player, connection, finished.item)) return;
            String key = connection.access.key();
            try {
                ICraftingJob<?> job = finished.future.isCancelled() ? null : finished.future.get();
                if (job == null || job.isSimulation()) {
                    line.attempts.put(key, MAX_SUBMISSION_ATTEMPTS);
                    return;
                }
                var cpus = connection.crafting.getCpus();
                boolean busy = cpus.isEmpty();
                for (var cpu : cpus) {
                    if (cpu.getCraftingAllowMode() == CraftingAllow.ONLY_NONPLAYER
                        || cpu.getAvailableStorage() < job.getByteTotal()
                        || !job.supportsCPUCluster(cpu)) continue;
                    busy |= cpu.isBusy();
                    if (cpu.isBusy()) continue;
                    if (line.submit(connection.access, job, cpu)) {
                        submitted++;
                        processing = true;
                        remaining = MAX_WAIT_TICKS;
                    } else line.attempts.merge(key, 1, Integer::sum);
                    return;
                }
                if (!busy) line.attempts.put(key, MAX_SUBMISSION_ATTEMPTS);
            } catch (InterruptedException | ExecutionException | RuntimeException e) {
                GTNeverReset.LOG.error("could not submit projector material {}", line.material.stack(), e);
                line.attempts.put(key, MAX_SUBMISSION_ATTEMPTS);
            }
        }

        void cancelCalculation() {
            if (calculation != null) calculation.future.cancel(false);
            calculation = null;
            waiting = true;
            simulation = null;
            site = null;
        }

        private void close() {
            cancelCalculation();
            for (ProjectorDelivery line : lines) line.cancel();
            building = false;
            refunding = true;
            retryAt = 0;
            cursor = 0;
            ledger.markDirty();
        }

        private boolean refund(EntityPlayerMP player, long now, long deadline) {
            if (now < retryAt) return false;
            if (player == null) return lines.stream()
                .noneMatch(line -> line.stock() > 0);
            if (build) for (ItemStack tool : WirelessCardInventory.carried(player)) {
                if (tool.hasTagCompound() && receipt.equals(
                    tool.getTagCompound()
                        .getString(RECEIPT))) {
                    tool.getTagCompound()
                        .removeTag(RECEIPT);
                    WirelessCardInventory.sync(player, tool);
                }
            }
            var networks = ProjectorWirelessAccess.find(player, binding, SecurityPermissions.INJECT);
            while (cursor < lines.size()) {
                lines.get(cursor++)
                    .refund(player, networks);
                if (System.nanoTime() >= deadline) return false;
            }
            cursor = 0;
            retryAt = now + 20;
            return lines.stream()
                .noneMatch(line -> line.stock() > 0);
        }
    }
}
