package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.block.Block;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;

import com.xyp.gtneverreset.common.crafting.quantum.ae2.QuantumCraftingJob;
import com.xyp.gtneverreset.common.crafting.quantum.ae2.QuantumCraftingMode;
import com.xyp.gtneverreset.common.crafting.quantum.ae2.QuantumCraftingWarmup;
import com.xyp.gtneverreset.common.crafting.quantum.ae2.QuantumNetworkSnapshot;
import com.xyp.gtneverreset.common.crafting.quantum.crafting.graph.CraftingGraph;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.config.CraftingMode;
import appeng.api.definitions.ITileDefinition;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.security.IActionHost;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.ITerminalHost;
import appeng.api.storage.data.IAEItemStack;
import appeng.container.implementations.ContainerCraftAmount;
import appeng.me.cache.CraftingGridCache;
import appeng.tile.misc.TileInterface;
import appeng.tile.storage.TileDrive;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

@Mod(
    modid = "gtnrquantumplanningqa",
    name = "Quantum planning checks",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class QuantumPlanningChecks {

    private static final int REQUEST = 8;
    private static final int REMOVED = 3;
    private final StringBuilder report = new StringBuilder();
    private final AtomicInteger callbacks = new AtomicInteger();
    private Phase phase = Phase.BUILD;
    private int ticks;
    private FakePlayer player;
    private ITerminalHost terminal;
    private TileInterface primary;
    private TileInterface alternative;
    private BaseActionSource source;
    private IGrid grid;
    private CraftingGridCache crafting;
    private IMEMonitor<IAEItemStack> storage;
    private QuantumNetworkSnapshot snapshot;
    private CraftingGraph preview;
    private QuantumCraftingJob<IAEItemStack> job;

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        var world = server.worldServerForDimension(0);
        try {
            require(++ticks < 400, "timeout during " + phase);
            switch (phase) {
                case BUILD -> build(world);
                case SELECT -> select(world);
                case PREVIEW -> awaitPreview();
                case NORMAL -> normal();
                case SHORTAGE -> shortage();
                case REVISED -> changedPatterns(world);
                case ALTERNATIVE -> alternative();
                case COMPLETE -> {
                    require(callbacks.get() == 3, "a callback was repeated");
                    finish(null);
                }
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private void build(WorldServer world) {
        int x = (world.getSpawnPoint().posX & ~15) + 5;
        int z = (world.getSpawnPoint().posZ & ~15) + 5;
        int y = 90;
        while (y < 230 && !world.isAirBlock(x, y, z)) y += 3;
        require(y < 230, "no space for a fresh network");
        var defs = AEApi.instance()
            .definitions();
        place(
            world,
            x,
            y,
            z,
            defs.blocks()
                .energyCellCreative());
        place(
            world,
            x + 1,
            y,
            z,
            defs.blocks()
                .drive());
        ((TileDrive) world.getTileEntity(x + 1, y, z)).getInternalInventory()
            .setInventorySlotContents(
                0,
                defs.items()
                    .cell1k()
                    .maybeStack(1)
                    .get());
        place(
            world,
            x + 2,
            y,
            z,
            defs.blocks()
                .iface());
        place(
            world,
            x + 3,
            y,
            z,
            defs.blocks()
                .iface());
        place(
            world,
            x + 4,
            y,
            z,
            defs.blocks()
                .chest());
        primary = (TileInterface) world.getTileEntity(x + 2, y, z);
        alternative = (TileInterface) world.getTileEntity(x + 3, y, z);
        terminal = (ITerminalHost) world.getTileEntity(x + 4, y, z);
        primary.setPriority(100);
        primary.getPatterns()
            .setInventorySlotContents(0, pattern(Items.stick));
        player = FakePlayerFactory.getMinecraft(world);
        phase = Phase.SELECT;
    }

    private void select(WorldServer world) {
        var node = ((IActionHost) terminal).getActionableNode();
        if (node == null || !node.isActive()) return;
        grid = node.getGrid();
        crafting = (CraftingGridCache) grid.<ICraftingGrid>getCache(ICraftingGrid.class);
        if (!hasRoutes(1)) return;
        storage = grid.<IStorageGrid>getCache(IStorageGrid.class)
            .getItemInventory();
        // The real setter also sends a virtual slot packet. A dedicated-server fake player has no connection.
        var menu = new ContainerCraftAmount(player.inventory, terminal) {

            @Override
            public IAEItemStack getItemToCraft() {
                return stack(Items.book, 1);
            }
        };
        player.openContainer = menu;
        QuantumCraftingMode.setEnabled(player, true);
        source = menu.getActionSrc();
        insert(Items.stick, REQUEST);
        snapshot = new QuantumNetworkSnapshot(grid.getCache(IStorageGrid.class), crafting, world);
        require(cached() == null, "unexpected graph before target selection");
        QuantumCraftingWarmup.INSTANCE.select(player, menu, crafting);
        phase = Phase.PREVIEW;
    }

    private void awaitPreview() {
        preview = cached();
        if (preview == null) return;
        require(
            preview.getRootNode()
                .getDemandAmount() == 1,
            "preview must not commit the order quantity");
        require(count(Items.stick) == REQUEST && count(Items.book) == 0, "preview changed inventory");
        log("selected book, background graph ready at revision " + snapshot.getGraphCacheRevision());
        startPlan();
        phase = Phase.NORMAL;
    }

    private void normal() throws Exception {
        if (!complete(1)) return;
        require(!job.isSimulation() && used(Items.stick) == REQUEST, "ordinary request did not use sticks");
        require(count(Items.stick) == REQUEST, "ordinary planning consumed ingredients");
        require(
            cached() == preview && preview.getRootNode()
                .getDemandAmount() == REQUEST,
            "calculation did not reuse the warmed graph with the requested amount");
        log("warmed graph reused for 8 crafts, stock unchanged");
        startPlan();
        remove(Items.stick, REMOVED);
        phase = Phase.SHORTAGE;
    }

    private void shortage() throws Exception {
        if (!complete(2)) return;
        var missing = job.getPlan()
            .missingItems();
        long missingSticks = missing.get(
            snapshot.getKeyFactory()
                .of(stack(Items.stick, 1)));
        log("after removing 3 sticks, used=" + used(Items.stick) + ", missing=" + missingSticks);
        require(job.isSimulation() && missingSticks == REMOVED && missing.size() == 1, "wrong material shortfall");
        require(
            used(Items.stick) == REQUEST - REMOVED && count(Items.stick) == REQUEST - REMOVED,
            "shortage planning changed inventory or reported incorrect available stock");
        insert(Items.stick, REMOVED);
        alternative.getPatterns()
            .setInventorySlotContents(0, pattern(Items.paper));
        alternative.getInterfaceDuality()
            .updateCraftingList();
        phase = Phase.REVISED;
    }

    private void changedPatterns(WorldServer world) {
        if (!hasRoutes(2)) return;
        long oldRevision = snapshot.getGraphCacheRevision();
        snapshot = new QuantumNetworkSnapshot(grid.getCache(IStorageGrid.class), crafting, world);
        require(
            oldRevision != snapshot.getGraphCacheRevision() && cached() == null,
            "pattern changes did not invalidate the cached graph");
        log("alternative added, cache invalidated at revision " + snapshot.getGraphCacheRevision());
        require(count(Items.paper) == 0 && count(Items.stick) == REQUEST, "wrong initial route inventory");
        startPlan();
        // Only a new inventory snapshot can see this second route's ingredients.
        remove(Items.stick, REQUEST);
        insert(Items.paper, REQUEST);
        phase = Phase.ALTERNATIVE;
    }

    private void alternative() throws Exception {
        if (!complete(3)) return;
        log("rerouted order used sticks=" + used(Items.stick) + ", paper=" + used(Items.paper));
        require(
            !job.isSimulation() && used(Items.stick) == 0 && used(Items.paper) == REQUEST,
            "could not recover using the newly supplied alternative");
        require(
            count(Items.paper) == REQUEST && count(Items.stick) == 0 && count(Items.book) == 0,
            "automatic replanning consumed ingredients or performed crafting");
        phase = Phase.COMPLETE;
    }

    private void startPlan() {
        job = new QuantumCraftingJob<>(
            player.worldObj,
            grid,
            source,
            stack(Items.book, REQUEST),
            CraftingMode.STANDARD,
            done -> callbacks.incrementAndGet());
        job.schedule();
        require(!job.isDone(), "result published before the stock change");
    }

    private boolean complete(int expectedCallbacks) throws Exception {
        if (!job.isDone()) return false;
        require(job.get() == job && job.getPlan() != null, "planning failed " + job.getErrorMessage());
        require(!job.simulateFor(1) && callbacks.get() == expectedCallbacks, "wrong callback count " + callbacks.get());
        return true;
    }

    private boolean hasRoutes(int count) {
        var routes = crafting.getCraftingMultiPatterns()
            .get(stack(Items.book, 1));
        return routes != null && routes.size() == count;
    }

    private CraftingGraph cached() {
        return snapshot.peekCachedGraph(
            snapshot.getKeyFactory()
                .of(stack(Items.book, 1)));
    }

    private long used(Item item) {
        return job.getPlan()
            .usedItems()
            .get(
                snapshot.getKeyFactory()
                    .of(stack(item, 1)));
    }

    private void insert(Item item, int amount) {
        require(storage.injectItems(stack(item, amount), Actionable.MODULATE, source) == null, "injection failed");
    }

    private void remove(Item item, int amount) {
        var removed = storage.extractItems(stack(item, amount), Actionable.MODULATE, source);
        require(removed != null && removed.getStackSize() == amount, "stock change failed");
    }

    private long count(Item item) {
        var available = storage.extractItems(stack(item, 64), Actionable.SIMULATE, source);
        return available == null ? 0 : available.getStackSize();
    }

    private static IAEItemStack stack(Item item, int count) {
        return AEItemStack.create(new ItemStack(item, count));
    }

    private static ItemStack pattern(Item input) {
        ItemStack pattern = AEApi.instance()
            .definitions()
            .items()
            .encodedPattern()
            .maybeStack(1)
            .get();
        var data = new NBTTagCompound();
        var inputs = new NBTTagList();
        var outputs = new NBTTagList();
        inputs.appendTag(stack(input, 1).toNBTGeneric());
        outputs.appendTag(stack(Items.book, 1).toNBTGeneric());
        data.setTag("in", inputs);
        data.setTag("out", outputs);
        data.setBoolean("crafting", false);
        pattern.setTagCompound(data);
        return pattern;
    }

    private static void place(WorldServer world, int x, int y, int z, ITileDefinition definition) {
        ItemStack stack = definition.maybeStack(1)
            .get();
        world.setBlock(x, y, z, Block.getBlockFromItem(stack.getItem()), stack.getItemDamage(), 3);
    }

    private void log(String message) {
        report.append(message)
            .append('\n');
        System.out.println("[quantum-planning-qa] " + message);
    }

    private void finish(Throwable failure) throws Exception {
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        if (player != null) {
            player.openContainer = player.inventoryContainer;
            QuantumCraftingMode.setEnabled(player, false);
        }
        if (failure != null) {
            failure.printStackTrace();
            log(phase + " " + failure);
        }
        Files.writeString(
            Path.of(System.getProperty("gtnr.bench.output"), "result.txt"),
            (failure == null ? "PASS\n" : "FAIL\n") + report + "callbacks=" + callbacks.get() + "\n");
        MinecraftServer.getServer()
            .initiateShutdown();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private enum Phase {
        BUILD,
        SELECT,
        PREVIEW,
        NORMAL,
        SHORTAGE,
        REVISED,
        ALTERNATIVE,
        COMPLETE
    }
}
