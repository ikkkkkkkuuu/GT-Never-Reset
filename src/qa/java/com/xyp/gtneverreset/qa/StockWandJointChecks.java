package com.xyp.gtneverreset.qa;

import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import net.minecraft.block.Block;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.sun.management.ThreadMXBean;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityStockIOInterface;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectorRecipes.OreWeights;
import com.xyp.gtneverreset.common.wand.UniversalWandAccelerationHandler;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.networking.security.MachineSource;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import appeng.tile.storage.TileDrive;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;

// Run with run-machine-stress.init.gradle and
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/StockWandJointChecks.java
// Set GTNR_STOCK_WAND_TICKS=true to run the real server tick loop with a permanent acceleration target.
// Set GTNR_STOCK_WAND_MODERN=true to run either test on a Modern LV centrifuge.
// Set GTNR_STOCK_WAND_COLLECTOR=true for a registered ore recipe with its dimension marker supplied by ME.
@Mod(
    modid = "stockwandjointqa",
    name = "GT Stock Wand Integration Check",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class StockWandJointChecks {

    private static final int WARMUP = 5;
    private static final int ROUNDS = 11;
    private static final int RATE = 1024;
    private static final long RESERVE = 123;
    private static final int COUNT = (WARMUP + ROUNDS) * RATE;
    private static final int Y = 102;
    private static final int Z = 6;
    private static final boolean TICK_TEST = Boolean.parseBoolean(System.getenv("GTNR_STOCK_WAND_TICKS"));
    private static final boolean MODERN = Boolean.parseBoolean(System.getenv("GTNR_STOCK_WAND_MODERN"));
    private static final boolean COLLECTOR = Boolean.parseBoolean(System.getenv("GTNR_STOCK_WAND_COLLECTOR"));
    private static final int WARMUP_TICKS = 40;
    private static final int SAMPLE_TICKS = 200;
    private static final int PER_TICK = RATE + 1;
    private static final int TICK_INPUTS = (WARMUP_TICKS + SAMPLE_TICKS) * PER_TICK;

    private final StringBuilder report = new StringBuilder();
    private final Item[] products = { Items.apple, Items.book, Items.feather, Items.ender_eye };
    private BaseMetaTileEntity tile;
    private TileEntityStockIOInterface stock;
    private MTEBasicMachine machine;
    private IMEMonitor<IAEItemStack> monitor;
    private MachineSource source;
    private int started;
    private boolean done;
    private final long[] tickNanos = new long[SAMPLE_TICKS];
    private final long[] tickBytes = new long[SAMPLE_TICKS];
    private ThreadMXBean allocations;
    private long tickStart, bytesStart, wallStart;
    private int completedTicks;

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    // Forge writes tickTimeArray before END, so that timer excludes the wand's completion work.
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void beginTick(TickEvent.ServerTickEvent event) {
        if (allocations == null || done || event.phase != TickEvent.Phase.START) return;
        tile.setStoredEU(machine.maxEUStore());
        bytesStart = allocations.getCurrentThreadAllocatedBytes();
        tickStart = System.nanoTime();
        if (completedTicks == WARMUP_TICKS) wallStart = tickStart;
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onTick(TickEvent.ServerTickEvent event) throws Exception {
        if (done || event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = MinecraftServer.getServer();
        if (server.getTickCounter() < 20) return;
        Path result = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            if (stock == null) {
                setup(server.worldServerForDimension(0));
                started = server.getTickCounter();
                return;
            }
            if (allocations == null) {
                if (server.getTickCounter() - started < 30 || !stock.getLogic()
                    .isOnline()) {
                    require(server.getTickCounter() - started < 350, "stock ME did not boot");
                    return;
                }
                monitor = stock.getProxy()
                    .getStorage()
                    .getItemInventory();
                source = new MachineSource(stock);
                if (monitor.injectItems(AEItemStack.create(new ItemStack(Items.name_tag)), Actionable.SIMULATE, source)
                    != null) {
                    require(server.getTickCounter() - started < 350, "storage cell did not activate");
                    return;
                }
                if (COLLECTOR) {
                    runCollector();
                } else {
                    prime(TICK_TEST ? TICK_INPUTS : COUNT);
                    if (TICK_TEST) {
                        startTickTest(server.worldServerForDimension(0));
                        return;
                    }
                    runTest();
                }
            } else if (!recordTick()) {
                return;
            }
            Files.writeString(result, "PASS\n" + report);
        } catch (Throwable failure) {
            failure.printStackTrace();
            Files.writeString(result, "FAIL\n" + report + failure);
        }
        done = true;
        server.initiateShutdown();
    }

    private void setup(World world) {
        for (int x = 4; x <= 7; x++) world.setBlockToAir(x, Y, Z);
        var defs = AEApi.instance()
            .definitions();
        place(
            world,
            7,
            defs.blocks()
                .energyCellCreative()
                .maybeStack(1)
                .get());
        place(
            world,
            6,
            defs.blocks()
                .drive()
                .maybeStack(1)
                .get());
        TileDrive drive = (TileDrive) world.getTileEntity(6, Y, Z);
        for (int slot = 0; slot < (TICK_TEST ? 3 : 1); slot++) {
            drive.getInternalInventory()
                .setInventorySlotContents(
                    slot,
                    defs.items()
                        .cell64k()
                        .maybeStack(1)
                        .get());
        }
        place(world, 5, GTNRItemList.StockIOInterface.get(1));
        stock = (TileEntityStockIOInterface) world.getTileEntity(5, Y, Z);
        stock.setTargetSide(ForgeDirection.WEST);
        world.setBlock(4, Y, Z, GregTechAPI.sBlockMachines, 0, 3);
        tile = (BaseMetaTileEntity) world.getTileEntity(4, Y, Z);
        ItemStack target = COLLECTOR ? GTNRItemList.FragmentWorldCollector.get(1)
            : MODERN ? GTNRItemList.ModernCentrifugeLV.get(1) : ItemList.Machine_LV_Centrifuge.get(1);
        tile.setInitialValuesAsNBT(null, (short) target.getItemDamage());
        tile.setFrontFacing(ForgeDirection.NORTH);
        tile.enableWorking();
        machine = (MTEBasicMachine) tile.getMetaTileEntity();
        if (COLLECTOR) return;
        require(
            machine.getRecipeMap()
                == (MODERN ? GTNRRecipeMaps.MODERN_CENTRIFUGE_RECIPES : RecipeMaps.centrifugeRecipes),
            "incorrect centrifuge recipe map");
        require(machine.mOutputItems.length >= products.length, "need four centrifuge outputs");
        ItemStack[] outputs = new ItemStack[products.length];
        for (int i = 0; i < products.length; i++) outputs[i] = new ItemStack(products[i]);
        require(
            !GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(Items.name_tag))
                .itemOutputs(outputs)
                .duration(1)
                .eut(8)
                .addTo(machine.getRecipeMap())
                .isEmpty(),
            "test recipe rejected");
        report.append("StockIO full block plus LV centrifuge and powered AE drive 64k registered\n");
    }

    private static void place(World world, int x, ItemStack stack) {
        require(
            world.setBlock(x, Y, Z, Block.getBlockFromItem(stack.getItem()), stack.getItemDamage(), 3),
            "place x=" + x);
    }

    private void prime(int count) throws Exception {
        var logic = stock.getLogic();
        require(
            stock.getTarget() == tile && logic.isOnline() && logic.isEnabled() && logic.isRecycle(),
            "stock target");
        require(
            tile.canExtractItem(machine.getOutputSlot(), new ItemStack(products[0]), ForgeDirection.EAST.ordinal()),
            "output side");
        logic.setItemFilter(899, new ItemStack(Items.name_tag));
        logic.getPolicy(false, 899).reserve = RESERVE;
        logic.getPolicy(false, 899).batch = 1;
        logic.setFixedMode(true);
        logic.setLimitedMode(true);
        IAEItemStack input = AEItemStack.create(new ItemStack(Items.name_tag))
            .setStackSize(count + RESERVE);
        require(monitor.injectItems(input, Actionable.MODULATE, source) == null, "seed inputs");
        require(amount(Items.name_tag) == count + RESERVE, "wrong initial balance");
        tile.enableWorking();
        tile.setStoredEU(machine.maxEUStore());
        long originalEU = tile.getStoredEU();
        int outcome = machine.checkRecipe();
        report.append("native=")
            .append(
                machine.getClass()
                    .getName())
            .append(" outputs=")
            .append(machine.mOutputItems.length)
            .append(" result=")
            .append(outcome)
            .append(" duration=")
            .append(machine.mMaxProgresstime)
            .append(" EUt=")
            .append(machine.mEUt)
            .append(" EU=")
            .append(originalEU)
            .append("\n");
        require(outcome == 2 && machine.mMaxProgresstime == 1 && machine.mProgresstime == 0, "initial native lookup");
        require(amount(Items.name_tag) == count + RESERVE - 1, "initial recipe not debited from ME");
        tile.setActive(true);
    }

    private void runTest() throws Exception {
        var logic = stock.getLogic();
        long originalEU = tile.getStoredEU();
        Method boost = UniversalWandAccelerationHandler.class
            .getDeclaredMethod("accelerateGt", IGregTechTileEntity.class, TileEntity.class, int.class);
        boost.setAccessible(true);
        ThreadMXBean bean = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
        long[] timings = new long[ROUNDS];
        long[] bytes = new long[ROUNDS];
        for (int round = -WARMUP; round < ROUNDS; round++) {
            long before = bean.getCurrentThreadAllocatedBytes();
            long start = System.nanoTime();
            Object success = boost.invoke(null, tile, tile, RATE);
            long elapsed = System.nanoTime() - start;
            long allocated = bean.getCurrentThreadAllocatedBytes() - before;
            if (round >= 0) {
                timings[round] = elapsed;
                bytes[round] = allocated;
            }

            int doneCount = (round + WARMUP + 1) * RATE;
            // The next recipe is already paid for unless only the protected reserve remains.
            long expectedInput = RESERVE + Math.max(0, COUNT - doneCount - 1);
            report.append("round=")
                .append(round)
                .append(" input=")
                .append(amount(Items.name_tag))
                .append(" outputs=");
            for (Item item : products) report.append(amount(item))
                .append(' ');
            report.append(" pending=")
                .append(logic.hasPending())
                .append(" next=")
                .append(machine.mMaxProgresstime)
                .append(" EU=")
                .append(tile.getStoredEU())
                .append(" ns=")
                .append(elapsed)
                .append(" bytes=")
                .append(allocated)
                .append("\n");
            require(Boolean.TRUE.equals(success), "boost rejected");
            require(
                !UniversalWandAccelerationHandler.isCompletingRecipe(tile)
                    && !UniversalWandAccelerationHandler.isUpdating(tile),
                "scope leak");
            require(!logic.hasPending(), "pending output");
            require(amount(Items.name_tag) == expectedInput, "input discrepancy");
            for (Item item : products) require(amount(item) == doneCount, "output discrepancy");
            for (int i = 0; i < machine.mOutputItems.length; i++) {
                require(tile.getStackInSlot(machine.getOutputSlot() + i) == null, "uncollected product");
            }
            require(tile.getStoredEU() == originalEU, "completion consumed GT energy");
        }
        require(machine.mMaxProgresstime == 0 && amount(Items.name_tag) == RESERVE, "reserve violated");
        require(machine.checkRecipe() != 2, "restarted against reserved input");
        Arrays.sort(bytes);
        Arrays.sort(timings);
        report.append("PASS completions=")
            .append(COUNT)
            .append(" reserved=")
            .append(RESERVE)
            .append(" products=")
            .append(products.length * COUNT)
            .append(" n=")
            .append(ROUNDS)
            .append(" median_ns_per_1024=")
            .append(timings[ROUNDS / 2])
            .append(" median_bytes_per_1024=")
            .append(bytes[ROUNDS / 2])
            .append("\n");
        System.out.println("[stock-wand] " + report);
    }

    private void runCollector() throws Exception {
        var map = GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES;
        var logic = stock.getLogic();
        require(machine.getRecipeMap() == map && stock.getTarget() == tile && logic.isRecycle(), "collector setup");
        GTRecipe ore = map.getAllRecipes()
            .stream()
            .filter(recipe -> recipe.mSpecialItems instanceof OreWeights && recipe.mOutputs.length == 25)
            .filter(
                recipe -> Arrays.stream(recipe.mOutputs)
                    .mapToInt(stack -> stack.stackSize)
                    .sum() < 300)
            .findFirst()
            .orElseThrow();
        require(ore.mCanBeBuffered && ore.getClass() == GTRecipe.class, "ore recipe cannot be buffered");
        for (int i = 0; i < ore.mOutputs.length; i++) require(ore.getOutputChance(i) == 10000, "random ore output");
        ItemStack marker = GTUtility.copyAmount(1, ore.mInputs[0]);
        ItemStack circuit = GTUtility.copyAmount(1, ore.mInputs[1]);
        require(GTUtility.isAnyIntegratedCircuit(circuit), "expected marker and circuit");
        tile.setInventorySlotContents(machine.getCircuitSlot(), circuit);
        logic.setItemFilter(899, marker);
        tile.setStoredEU(machine.maxEUStore());
        require(machine.checkRecipe() != 2, "started without dimension marker");
        require(monitor.injectItems(AEItemStack.create(marker), Actionable.MODULATE, source) == null, "seed marker");
        require(machine.checkRecipe() == 2 && machine.mMaxProgresstime > 0, "collector lookup");
        tile.setActive(true);
        int duration = machine.mMaxProgresstime;
        var last = MTEBasicMachine.class.getDeclaredField("mLastRecipe");
        last.setAccessible(true);
        require(last.get(machine) == ore, "incorrect buffered ore recipe");
        Method boost = UniversalWandAccelerationHandler.class
            .getDeclaredMethod("accelerateGt", IGregTechTileEntity.class, TileEntity.class, int.class);
        boost.setAccessible(true);
        long start = System.nanoTime();
        boost.invoke(null, tile, tile, RATE);
        long elapsed = System.nanoTime() - start;
        require(
            last.get(machine) == ore && machine.mMaxProgresstime == duration
                && machine.mProgresstime == RATE % duration,
            "collector did not restart");
        if (duration == 1) measureCollector(boost, ore);
        require(amount(marker) == 1, "non-consumable marker debited");
        require(monitor.extractItems(AEItemStack.create(marker), Actionable.MODULATE, source) != null, "remove marker");
        boost.invoke(null, tile, tile, duration - machine.mProgresstime);
        require(machine.mMaxProgresstime == 0 && amount(marker) == 0, "stale cached recipe after removing marker");
        int completed = RATE / duration + 1;
        for (ItemStack product : ore.mOutputs) {
            require(amount(product) == (long) completed * product.stackSize, "incorrect ME ore amount " + product);
        }
        require(!logic.hasPending() && tile.getStoredEU() == machine.maxEUStore(), "pending output or extra EU");
        report.append("collector marker=")
            .append(marker)
            .append(" circuit=")
            .append(circuit.getItemDamage())
            .append(" duration=")
            .append(duration)
            .append(" completed=")
            .append(completed + (duration == 1 ? (WARMUP_TICKS + SAMPLE_TICKS) * RATE : 0))
            .append(" outputs=")
            .append(ore.mOutputs.length)
            .append(" cold_boost_ns=")
            .append(elapsed)
            .append(" missing_marker_stopped=true\n");
    }

    private void measureCollector(Method boost, GTRecipe ore) throws Exception {
        ThreadMXBean bean = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
        require(bean.getCurrentThreadAllocatedBytes() >= 0, "thread allocation measurement unavailable");
        for (int round = -WARMUP_TICKS; round < SAMPLE_TICKS; round++) {
            // Empty the previous batch outside the measurement so a full drive never throttles production.
            for (ItemStack product : ore.mOutputs) {
                long expected = (long) RATE * product.stackSize;
                IAEItemStack removed = monitor.extractItems(
                    AEItemStack.create(product)
                        .setStackSize(Long.MAX_VALUE),
                    Actionable.MODULATE,
                    source);
                require(removed != null && removed.getStackSize() == expected, "unbalanced ore batch " + product);
            }
            long bytes = bean.getCurrentThreadAllocatedBytes();
            long start = System.nanoTime();
            boost.invoke(null, tile, tile, RATE);
            long elapsed = System.nanoTime() - start;
            long allocated = bean.getCurrentThreadAllocatedBytes() - bytes;
            require(
                machine.mMaxProgresstime == 1 && !stock.getLogic()
                    .hasPending(),
                "blocked collector");
            if (round >= 0) {
                tickNanos[round] = elapsed;
                tickBytes[round] = allocated;
            }
            report.append("batch=")
                .append(round)
                .append(" ns=")
                .append(elapsed)
                .append(" bytes=")
                .append(allocated)
                .append('\n');
        }
        Arrays.sort(tickNanos);
        Arrays.sort(tickBytes);
        report.append("collector_per_1024 n=")
            .append(SAMPLE_TICKS)
            .append(" p50_ns=")
            .append(tickNanos[SAMPLE_TICKS / 2 - 1])
            .append(" p95_ns=")
            .append(tickNanos[SAMPLE_TICKS * 95 / 100 - 1])
            .append(" p99_ns=")
            .append(tickNanos[SAMPLE_TICKS * 99 / 100 - 1])
            .append(" max_ns=")
            .append(tickNanos[SAMPLE_TICKS - 1])
            .append(" mean_bytes=")
            .append(
                Arrays.stream(tickBytes)
                    .sum() / SAMPLE_TICKS)
            .append('\n');
    }

    private void startTickTest(World world) {
        NBTTagCompound target = new NBTTagCompound();
        target.setLong("ownerMost", 0L);
        target.setLong("ownerLeast", 1L);
        target.setInteger("dimension", world.provider.dimensionId);
        target.setInteger("x", tile.xCoord);
        target.setInteger("y", tile.yCoord);
        target.setInteger("z", tile.zCoord);
        target.setInteger("mode", 1);
        target.setBoolean("gtMode", true);
        target.setInteger("rate", RATE);
        NBTTagList tasks = new NBTTagList();
        tasks.appendTag(target);
        NBTTagCompound data = new NBTTagCompound();
        data.setInteger("schema", 1);
        data.setTag("tasks", tasks);
        var saved = new UniversalWandAccelerationHandler.SavedTasks();
        saved.readFromNBT(data);
        UniversalWandAccelerationHandler.clearAll();
        world.mapStorage.setData(saved.mapName, saved);
        allocations = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
        require(allocations.getCurrentThreadAllocatedBytes() >= 0, "thread allocation measurement unavailable");
    }

    private boolean recordTick() {
        long end = System.nanoTime();
        long allocated = allocations.getCurrentThreadAllocatedBytes() - bytesStart;
        int index = completedTicks++ - WARMUP_TICKS;
        if (index >= 0) {
            tickNanos[index] = end - tickStart;
            tickBytes[index] = allocated;
        }
        int finished = completedTicks * PER_TICK;
        long input = amount(Items.name_tag);
        report.append("tick=")
            .append(completedTicks)
            .append(" ns=")
            .append(end - tickStart)
            .append(" bytes=")
            .append(allocated)
            .append(" input=")
            .append(input)
            .append(" EU=")
            .append(tile.getStoredEU())
            .append('\n');
        require(input == RESERVE + Math.max(0, TICK_INPUTS - finished - 1), "input discrepancy");
        for (Item item : products) require(amount(item) == finished, "output discrepancy");
        require(
            !stock.getLogic()
                .hasPending(),
            "pending output");
        require(tile.getStoredEU() == machine.maxEUStore() - 8, "expected exactly one native EU debit");
        if (index != SAMPLE_TICKS - 1) return false;

        require(machine.mMaxProgresstime == 0 && machine.checkRecipe() != 2, "reserve violated");
        Arrays.sort(tickNanos);
        Arrays.sort(tickBytes);
        // The first and last START timestamps span exactly SAMPLE_TICKS - 1 production intervals.
        report.append("PASS measured_ticks=")
            .append(SAMPLE_TICKS)
            .append(" measured_completions=")
            .append(PER_TICK * SAMPLE_TICKS)
            .append(" total_products=")
            .append(finished * products.length)
            .append(" reserved=")
            .append(input)
            .append(" completions_per_second=")
            .append((SAMPLE_TICKS - 1) * PER_TICK * 1e9 / (tickStart - wallStart))
            .append(" p50_ns=")
            .append(tickNanos[SAMPLE_TICKS / 2 - 1])
            .append(" p95_ns=")
            .append(tickNanos[SAMPLE_TICKS * 95 / 100 - 1])
            .append(" p99_ns=")
            .append(tickNanos[SAMPLE_TICKS * 99 / 100 - 1])
            .append(" max_ns=")
            .append(tickNanos[SAMPLE_TICKS - 1])
            .append(" p50_bytes=")
            .append(tickBytes[SAMPLE_TICKS / 2 - 1])
            .append(" mean_bytes=")
            .append(
                Arrays.stream(tickBytes)
                    .sum() / SAMPLE_TICKS)
            .append('\n');
        return true;
    }

    private long amount(Item item) {
        return amount(new ItemStack(item));
    }

    private long amount(ItemStack item) {
        IAEItemStack stack = monitor.extractItems(
            AEItemStack.create(item)
                .setStackSize(Long.MAX_VALUE),
            Actionable.SIMULATE,
            source);
        return stack == null ? 0 : stack.getStackSize();
    }

    private static void require(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }
}
