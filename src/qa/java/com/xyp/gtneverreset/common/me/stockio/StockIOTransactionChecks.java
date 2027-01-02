package com.xyp.gtneverreset.common.me.stockio;

import java.lang.management.ManagementFactory;
import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.sun.management.ThreadMXBean;
import com.xyp.gtneverreset.common.machine.hatch.MaxCapacityMEOutputFilters;

import appeng.api.config.Actionable;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.me.GridAccessException;
import appeng.me.helpers.AENetworkProxy;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.interfaces.ITexture;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachineWithRecipe;
import gregtech.api.metatileentity.implementations.MTEBasicMachineWithRecipe.SpecialEffects;
import gregtech.api.recipe.RecipeMaps;

// Run with run-machine-stress.init.gradle and
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/common/me/stockio/StockIOTransactionChecks.java
@Mod(
    modid = "stockiotransactionqa",
    name = "Stock IO transaction QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class StockIOTransactionChecks {

    private static final int LAST = StockIOLogic.SLOT_COUNT - 1;

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        checkSlots();
        checkRollback();
        checkOutputs();
        checkFilters();
        Files.writeString(
            Path.of(System.getProperty("gtnr.bench.output"), "result.txt"),
            "PASS\nSparse inputs, fuel, reentrancy, rollback, escrow reload, disconnection, sided recycling and output filters\n"
                + compareTransactions());
        MinecraftServer.getServer()
            .initiateShutdown();
    }

    private static StockIOLogic configured(Grid network) {
        StockIOLogic logic = new StockIOLogic(network.host());
        logic.setItemFilter(LAST, new ItemStack(Items.iron_ingot));
        logic.setFluidFilter(LAST, new FluidStack(FluidRegistry.WATER, 1000));
        logic.setItemFilter(3, new ItemStack(Items.stick));
        logic.setLimitedMode(true);
        logic.setFixedMode(true);
        logic.getPolicy(false, 3).batch = 5;
        logic.getPolicy(false, LAST).batch = 10;
        logic.getPolicy(false, LAST).reserve = 54;
        logic.getPolicy(true, LAST).batch = 500;
        logic.getPolicy(true, LAST).reserve = 4000;
        return logic;
    }

    private static void checkSlots() {
        Grid network = new Grid();
        StockIOLogic logic = configured(network);
        StockIOSnapshot supplied = logic.startMachineRecipe();
        var emptyLocal = new StockIORecipeBridge.LocalInputs(supplied);
        var emptySlots = new ItemStack[4];
        var items = emptyLocal.items(emptySlots);
        var fluids = emptyLocal.fluids(new FluidStack[2]);
        require(
            items.length == 6 && items[4] == supplied.items[0] && items[5] == supplied.items[1],
            "empty physical item slot offsets");
        require(fluids.length == 3 && fluids[2] == supplied.fluids[1], "empty physical tank offsets");
        items[0] = new ItemStack(Items.redstone);
        require(emptyLocal.valid() && emptySlots[0] == null, "virtual inputs escaped into physical slots");
        emptyLocal.commit();
        logic.abortRecipe(supplied);
        StockIOSnapshot full = logic.startRecipe();
        require(
            full.items.length == 900 && full.items[3].stackSize == 5
                && full.items[LAST].stackSize == 10
                && full.fluids[LAST].amount == 500,
            "public slots");
        logic.cancelRecipe(full);
        StockIOSnapshot first = logic.startMachineRecipe();
        require(first.items.length == 2 && first.slot(0) == 3 && first.slot(1) == LAST, "sparse slot order");
        require(
            first.items[0].getItem() == Items.stick && first.items[1].getItem() == Items.iron_ingot
                && first.fluids[0] == null
                && first.fluids[1].amount == 500,
            "overlapping marks");
        first.items[1].stackSize--;
        network.iron--;
        require(!logic.endRecipe(first) && network.iron == 63, "reserve changed before commit");
        network.iron++;
        logic.itemFilters[3] = null;
        StockIOSnapshot single = logic.startMachineRecipe();
        require(single.items.length == 1 && single.slot(0) == LAST && first.slot(0) == 3, "stale slot map");
        single.items[0].stackSize -= 2;
        single.fluids[0].amount -= 100;
        require(logic.endRecipe(single) && network.iron == 62 && network.water == 7900, "mixed transaction");
        require(network.energy < 1000 && !logic.endRecipe(single), "unpowered or repeated commit");
        logic.setItemFilter(52, new ItemStack(Items.stick));
        StockIOSnapshot edited = logic.startMachineRecipe();
        require(
            edited.items.length == 2 && edited.slot(0) == 52 && edited.items[1] == null,
            "updated slots or fixed amount");
        logic.abortRecipe(edited);
        StockIOSnapshot fuel = logic.startFuelRecipe(true, LAST);
        require(
            fuel.items.length == 1 && fuel.items[0] == null && fuel.fluids[0].amount == 500,
            "selected fluid included unrelated marks");
        fuel.fluids[0].amount -= 125;
        require(!logic.endRecipe(fuel, () -> false) && network.water == 7900, "failed fuel effect lost fluid");
        logic.setFixedMode(false);
        StockIOSnapshot solid = logic.startFuelRecipe(false, LAST);
        require(solid.items[0].stackSize == 8 && solid.fluids[0] == null, "item fuel reserve");
        solid.items[0].stackSize--;
        require(logic.endRecipe(solid, () -> {
            require(!logic.endRecipe(solid), "nested commit");
            return true;
        }) && network.iron == 61, "solid fuel debit");
    }

    private static void checkRollback() {
        Grid network = new Grid();
        StockIOLogic logic = configured(network);
        StockIOSnapshot attempt = logic.startMachineRecipe();
        attempt.items[1].stackSize -= 2;
        attempt.fluids[1].amount -= 100;
        network.shortFluid = true;
        network.rejectReturns = true;
        require(!logic.endRecipe(attempt) && network.iron == 62 && network.water == 7901, "partial extraction");
        require(logic.hasPending() && logic.startMachineRecipe() == null, "rollback did not block new recipes");
        StockIOLogic restored = reload(logic, network);
        require(restored.hasPending() && restored.startMachineRecipe() == null, "lost escrow on reload");
        double energy = network.energy;
        network.rejectReturns = false;
        restored.tick();
        require(
            !restored.hasPending() && network.iron == 64 && network.water == 8000 && network.energy == energy,
            "rollback did not return exact resources");
        StockIOSnapshot next = restored.startMachineRecipe();
        require(
            next.items.length == 2 && next.items[1].stackSize == 10 && next.fluids[1].amount == 500,
            "marks or policies lost on reload");
        restored.cancelRecipe(next);
    }

    private static StockIOLogic reload(StockIOLogic logic, Grid network) {
        NBTTagCompound tag = new NBTTagCompound();
        logic.writeContents(tag);
        StockIOLogic restored = new StockIOLogic(network.host());
        restored.readContents(tag);
        return restored;
    }

    private static void checkOutputs() {
        Grid network = new Grid();
        network.energy = 3;
        StockIOLogic logic = new StockIOLogic(network.host());
        var machine = new MTEBasicMachineWithRecipe(
            "qa.stock",
            1,
            new String[0],
            RecipeMaps.assemblerRecipes,
            1,
            4,
            false,
            false,
            0,
            1,
            new ITexture[0][][],
            null,
            SpecialEffects.NONE);
        var tile = new OutputTile(machine.getOutputSlot());
        for (int i = 0; i < machine.mOutputItems.length; i++)
            machine.mOutputItems[i] = new ItemStack(Items.iron_ingot, 5);
        logic.acceptMachineOutputs(machine, tile);
        require(
            machine.mOutputItems[0] == null && machine.mOutputItems[1] != null
                && machine.mOutputItems[2] != null
                && machine.mOutputItems[3] == null,
            "sided output authorization");
        require(tile.queries == 1 && tile.checks == 4, "slot list recomputed or per-item checks bypassed");
        require(network.energy == 0 && network.iron == 67 && logic.hasPending(), "partial powered insertion");
        StockIOLogic restored = reload(logic, network);
        network.energy = 7;
        restored.tick();
        require(network.iron == 74 && network.energy == 0 && !restored.hasPending(), "replayed product amount");

        network.energy = 10;
        network.dirty = 0;
        machine.mOutputItems[0] = new ItemStack(Items.iron_ingot, 3);
        restored.acceptMachineOutputs(machine, tile);
        require(!StockIOLogic.isRecyclingMachineOutputs(), "recycling scope leaked after insertion");
        require(
            network.iron == 77 && network.energy == 7 && !restored.hasPending() && network.dirty == 1,
            "successful output transfer did not notify once");

        network.rejectReturns = true;
        network.dirty = 0;
        machine.mOutputItems[0] = new ItemStack(Items.iron_ingot, 4);
        restored.acceptMachineOutputs(machine, tile);
        require(
            network.iron == 77 && network.energy == 7 && restored.hasPending() && network.dirty == 1,
            "rejected batch lost its dirty flag or consumed power");
        network.rejectReturns = false;
        StockIOLogic retry = reload(restored, network);
        retry.tick();
        require(network.iron == 81 && network.energy == 3 && !retry.hasPending(), "rejected batch after reload");

        network.disconnected = true;
        network.dirty = 0;
        machine.mOutputItems[0] = new ItemStack(Items.iron_ingot, 2);
        retry.acceptMachineOutputs(machine, tile);
        require(!StockIOLogic.isRecyclingMachineOutputs(), "recycling scope leaked on disconnect");
        require(network.dirty == 1 && retry.hasPending() && network.energy == 3, "lost disconnected output");
        network.disconnected = false;
        StockIOLogic online = reload(retry, network);
        online.tick();
        require(network.iron == 83 && network.energy == 1 && !online.hasPending(), "reconnection replay");
    }

    private static void checkFilters() {
        int[] changes = { 0 };
        var filters = new MaxCapacityMEOutputFilters(() -> changes[0]++);
        ItemStack iron = new ItemStack(Items.iron_ingot);
        FluidStack water = new FluidStack(FluidRegistry.WATER, 1000);
        int last = MaxCapacityMEOutputFilters.SLOT_COUNT - 1;
        filters.setItem(0, new ItemStack(Items.stick));
        filters.setItem(last, iron);
        filters.setFluid(last, water);
        filters.setItem(0, null);
        NBTTagCompound saved = new NBTTagCompound();
        filters.save(saved);
        filters.setItem(last, null);
        filters.setFluid(last, null);
        require(!filters.hasItems() && !filters.hasFluids(), "last sample cleared");
        filters.load(saved);
        require(filters.accepts(iron) && !filters.accepts(new ItemStack(Items.stick)), "item filter reload");
        require(
            filters.accepts(water) && !filters.accepts(new FluidStack(FluidRegistry.LAVA, 1)),
            "fluid filter reload");
        filters.load(new NBTTagCompound());
        require(!filters.hasItems() && !filters.hasFluids() && changes[0] == 6, "empty load or spurious callback");
    }

    private static String compareTransactions() {
        ThreadMXBean bean = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
        final int batch = 1200;
        final int rounds = 7;
        long[][] nanos = new long[2][rounds];
        long[][] bytes = new long[2][rounds];
        double expectedEnergy = -1;
        for (int round = -5; round < rounds; round++) {
            for (int order = 0; order < 2; order++) {
                int mode = (round + order) & 1;
                var grid = new Grid();
                grid.iron += 2L * batch;
                grid.water += 100L * batch;
                grid.energy = 1024.0 * batch;
                var logic = configured(grid);
                ItemStack[] localItems = { new ItemStack(Items.redstone, 3) };
                FluidStack[] localFluids = { new FluidStack(FluidRegistry.LAVA, 1000) };
                long allocated = bean.getCurrentThreadAllocatedBytes();
                long start = System.nanoTime();
                for (int i = 0; i < batch; i++) {
                    var snapshot = mode == 0 ? logic.startRecipe() : logic.startMachineRecipe();
                    var inputs = new StockIORecipeBridge.LocalInputs(snapshot);
                    var items = inputs.items(localItems);
                    var fluids = inputs.fluids(localFluids);
                    require(
                        items[2].getItem() == Items.iron_ingot && fluids[1].getFluid() == FluidRegistry.WATER,
                        "network inputs moved ahead of local inputs");
                    items[0].stackSize--;
                    items[2].stackSize -= 2;
                    fluids[0].amount -= 125;
                    fluids[1].amount -= 100;
                    require(inputs.valid() && logic.endRecipe(snapshot), "stress commit failed");
                    inputs.commit();
                    require(localItems[0].stackSize == 2 && localFluids[0].amount == 875, "local consumption");
                    localItems[0].stackSize = 3;
                    localFluids[0].amount = 1000;
                }
                if (round >= 0) {
                    nanos[mode][round] = (System.nanoTime() - start) / batch;
                    bytes[mode][round] = (bean.getCurrentThreadAllocatedBytes() - allocated) / batch;
                }
                if (expectedEnergy < 0) expectedEnergy = grid.energy;
                require(
                    grid.iron == 64 && grid.water == 8000 && grid.energy == expectedEnergy && !logic.hasPending(),
                    "different ME balances");
                require(grid.simulations == 5 * batch && grid.extractions == 2 * batch, "missing live ME recheck");
            }
        }
        for (long[] samples : nanos) Arrays.sort(samples);
        for (long[] samples : bytes) Arrays.sort(samples);
        int median = rounds / 2;
        require(bytes[1][median] < bytes[0][median], "compact transactions did not reduce allocations");
        return "Alternating full and compact snapshots, " + rounds
            + " x "
            + batch
            + " after 5 warmups, matching item/fluid/energy balances, 5 simulations and 2 extractions per recipe\n"
            + "full median ns/op="
            + nanos[0][median]
            + " B/op="
            + bytes[0][median]
            + "\n"
            + "compact median ns/op="
            + nanos[1][median]
            + " B/op="
            + bytes[1][median]
            + "\n";
    }

    private static void require(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }

    private static final class OutputTile extends BaseMetaTileEntity {

        private final int first;
        private int queries;
        private int checks;

        OutputTile(int first) {
            this.first = first;
        }

        @Override
        public int[] getAccessibleSlotsFromSide(int side) {
            require(side == ForgeDirection.SOUTH.ordinal(), "wrong machine side");
            queries++;
            return new int[] { first, first + 1, first + 3 };
        }

        @Override
        public boolean canExtractItem(int index, ItemStack stack, int side) {
            checks++;
            return index != first + 1;
        }
    }

    private static <T> T proxy(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, handler));
    }

    /** Real AE stacks and powered transfers, with a monitor that can reject the second half of a transaction. */
    private static final class Grid extends AENetworkProxy {

        private long iron = 64;
        private long water = 8000;
        private double energy = 1000;
        private int simulations;
        private int extractions;
        private int dirty;
        private boolean shortFluid;
        private boolean rejectReturns;
        private boolean disconnected;
        private final BaseActionSource source = new BaseActionSource();
        private final IMEMonitor<?> monitor = proxy(IMEMonitor.class, (self, method, args) -> {
            IAEStack<?> stack = (IAEStack<?>) args[0];
            require(args[2] == source, "action source changed");
            boolean fluid = stack.isFluid();
            boolean stick = stack instanceof IAEItemStack item && item.getItemStack()
                .getItem() == Items.stick;
            if (method.getName()
                .equals("extractItems")) {
                long amount = Math.min(stack.getStackSize(), fluid ? water : stick ? 32 : iron);
                if (args[1] == Actionable.MODULATE) {
                    extractions++;
                    require(!stick, "unused mark consumed");
                    if (fluid && shortFluid && amount > 0) amount--;
                    if (fluid) water -= amount;
                    else iron -= amount;
                } else simulations++;
                return amount == 0 ? null
                    : stack.copy()
                        .setStackSize(amount);
            }
            if (method.getName()
                .equals("injectItems")) {
                if (rejectReturns) return stack;
                if (args[1] == Actionable.MODULATE) {
                    if (fluid) water += stack.getStackSize();
                    else iron += stack.getStackSize();
                }
                return null;
            }
            throw new AssertionError(method);
        });
        private final IStorageGrid storage = proxy(
            IStorageGrid.class,
            (self, method, args) -> switch (method.getName()) {
            case "getItemInventory", "getFluidInventory" -> monitor;
            default -> throw new AssertionError(method);
            });
        private final IEnergyGrid power = proxy(IEnergyGrid.class, (self, method, args) -> {
            if (!method.getName()
                .equals("extractAEPower")) throw new AssertionError(method);
            double amount = Math.min(energy, (double) args[0]);
            if (args[1] == Actionable.MODULATE) energy -= amount;
            return amount;
        });

        Grid() {
            super(null, "stockio-test", null, false);
        }

        @Override
        public boolean isActive() {
            return true;
        }

        @Override
        public IStorageGrid getStorage() throws GridAccessException {
            if (disconnected) throw new GridAccessException();
            return storage;
        }

        @Override
        public IEnergyGrid getEnergy() {
            return power;
        }

        StockIOLogic.Host host() {
            return proxy(StockIOLogic.Host.class, (self, method, args) -> switch (method.getName()) {
                case "getProxy" -> this;
                case "getTimer" -> 1L;
                case "getActionSource" -> source;
                case "getTargetSide" -> ForgeDirection.NORTH;
                case "isServerSide" -> true;
                case "markDirty" -> {
                    dirty++;
                    yield null;
                }
                case "getTarget", "setTargetSide" -> null;
                default -> throw new AssertionError(method);
            });
        }
    }
}
