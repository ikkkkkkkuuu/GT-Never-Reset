package com.xyp.gtneverreset.qa;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.world.World;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputBus;
import com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadOutputs;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.multiblock.LargeOreProcessor;

import appeng.api.AEApi;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IItemList;
import appeng.me.helpers.AENetworkProxy;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;

/**
 * Called on a dedicated server after registry initialization. Only the ME transport and the power supply are fixtures.
 */
public final class MachinePerformanceChecks {

    private static final int PAIRS = 20;
    private static final int INTERVAL = 20;
    private static final int TYPES = 768;
    private static final int MATCHES = 64;
    private static final long FLUID_STOCK = 3_000_000_000L;

    public static String run(World world) throws Exception {
        return measureHatches(world) + "\n" + measureMachine(world);
    }

    private static String measureHatches(World world) {
        Stock stock = new Stock();
        stock.fill(0);
        var buses = new SuperAdvancedMEInputBus[PAIRS];
        var hatches = new SuperAdvancedMEInputHatch[PAIRS];
        for (int i = 0; i < PAIRS; i++) {
            var bus = new SuperAdvancedMEInputBus("qa.perf.item", 5, new String[0], null) {

                @Override
                public AENetworkProxy getProxy() {
                    return stock.proxy;
                }
            };
            var hatch = new SuperAdvancedMEInputHatch("qa.perf.fluid", 5, new String[0], null) {

                @Override
                public AENetworkProxy getProxy() {
                    return stock.proxy;
                }
            };
            bind(world, bus, i, 65);
            bind(world, hatch, i, 66);
            buses[i] = bus;
            hatches[i] = hatch;
            bus.setAutoPullRefreshTime(INTERVAL);
            hatch.setAutoPullRefreshTime(INTERVAL);
            bus.setMinAutoPullStackSize(2);
            hatch.setMinAutoPullAmount(2);
            bus.setAutoPullItemList(true);
            hatch.setAutoPullFluidList(true);
        }
        check(stock, buses, hatches, 0, false);
        for (var bus : buses) for (int j = 0; j < MATCHES; j++) bus.getPolicy(j).reserve = 3 + bus.getSlotConfig(j)
            .getTagCompound()
            .getInteger("id");
        for (var hatch : hatches) for (int j = 0; j < MATCHES; j++) hatch.getPolicy(j).reserve = 3 + stock.fluidIds.get(
            hatch.getSlotConfig(j)
                .getFluid());

        int warmup = 400;
        long[] samples = new long[1200];
        int scans = 0, peak = 0;
        for (int tick = 0; tick < warmup + samples.length; tick++) {
            int before = stock.scans;
            long start = System.nanoTime();
            for (int i = 0; i < PAIRS; i++) {
                buses[i].onPostTick(buses[i].getBaseMetaTileEntity(), tick);
                hatches[i].onPostTick(hatches[i].getBaseMetaTileEntity(), tick);
            }
            long elapsed = System.nanoTime() - start;
            if (tick >= warmup) {
                samples[tick - warmup] = elapsed;
                int count = stock.scans - before;
                scans += count;
                peak = Math.max(count, peak);
            }
        }
        require(scans == samples.length / INTERVAL * PAIRS * 2, "same refresh count");
        check(stock, buses, hatches, 0, true);
        stock.fill(1);
        for (int tick = 0; tick < INTERVAL; tick++) {
            for (int i = 0; i < PAIRS; i++) {
                buses[i].onPostTick(buses[i].getBaseMetaTileEntity(), tick);
                hatches[i].onPostTick(hatches[i].getBaseMetaTileEntity(), tick);
            }
        }
        check(stock, buses, hatches, 1, true);
        return "40 stocking hatches, 768 item NBT variants and 768 distinct fluids, 64 above threshold, scans=" + scans
            + " peakScansPerTick="
            + peak
            + " "
            + metrics(samples);
    }

    private static void check(Stock stock, SuperAdvancedMEInputBus[] buses, SuperAdvancedMEInputHatch[] hatches,
        int first, boolean checkPolicy) {
        for (int i = 0; i < PAIRS; i++) {
            boolean[] items = new boolean[MATCHES], fluids = new boolean[MATCHES];
            for (int j = 0; j < MATCHES; j++) {
                var item = buses[i].getSlotConfig(j);
                var fluid = hatches[i].getSlotConfig(j);
                int itemId = item.getTagCompound()
                    .getInteger("id"), fluidId = stock.fluidIds.get(fluid.getFluid());
                require(
                    item.stackSize == 1 && fluid.amount == 1
                        && itemId >= first
                        && itemId < first + MATCHES
                        && fluidId >= first
                        && fluidId < first + MATCHES,
                    "normalized marks and threshold");
                require(!items[itemId - first] && !fluids[fluidId - first], "unique tagged marks");
                items[itemId - first] = fluids[fluidId - first] = true;
                int itemReserve = checkPolicy && itemId < MATCHES ? 3 + itemId : 0;
                int fluidReserve = checkPolicy && fluidId < MATCHES ? 3 + fluidId : 0;
                require(
                    buses[i].getPolicy(j).reserve == itemReserve && hatches[i].getPolicy(j).reserve == fluidReserve,
                    "policy followed mark");
                require(
                    buses[i].getStorageSlots()[j].extractedAmount == 1000 - itemReserve
                        && hatches[i].getRecipeAvailableAmount(j) == FLUID_STOCK - fluidReserve,
                    "offered amounts");
            }
            require(
                buses[i].getSlotConfig(MATCHES) == null && hatches[i].getSlotConfig(MATCHES) == null,
                "tail cleared");
        }
    }

    private static final class Stock {

        private IItemList<IAEItemStack> items;
        private IItemList<IAEFluidStack> fluids;
        private final List<Fluid> types = new ArrayList<>(
            FluidRegistry.getRegisteredFluids()
                .values()
                .stream()
                .distinct()
                .sorted(Comparator.comparing(Fluid::getName))
                .limit(TYPES)
                .toList());
        private final Map<Fluid, Integer> fluidIds = new HashMap<>();
        private int scans;
        private final IMEMonitor<?> itemMonitor = (IMEMonitor<?>) Proxy
            .newProxyInstance(getClass().getClassLoader(), new Class<?>[] { IMEMonitor.class }, (p, m, a) -> {
                if (!m.getName()
                    .equals("getStorageList")) throw new AssertionError(m);
                scans++;
                return items;
            });
        private final IMEMonitor<?> fluidMonitor = (IMEMonitor<?>) Proxy
            .newProxyInstance(getClass().getClassLoader(), new Class<?>[] { IMEMonitor.class }, (p, m, a) -> {
                if (!m.getName()
                    .equals("getStorageList")) throw new AssertionError(m);
                scans++;
                return fluids;
            });
        private final IStorageGrid grid = (IStorageGrid) Proxy.newProxyInstance(
            getClass().getClassLoader(),
            new Class<?>[] { IStorageGrid.class },
            (p, m, a) -> switch (m.getName()) {
            case "getItemInventory" -> itemMonitor;
            case "getFluidInventory" -> fluidMonitor;
            default -> throw new AssertionError(m);
            });
        private final AENetworkProxy proxy = new AENetworkProxy(null, "perf", null, false) {

            @Override
            public boolean isActive() {
                return true;
            }

            @Override
            public boolean isReady() {
                return true;
            }

            @Override
            public IStorageGrid getStorage() {
                return grid;
            }
        };

        void fill(int first) {
            while (types.size() < TYPES) {
                var extra = new Fluid("gtnrperf.fluid." + types.size());
                require(FluidRegistry.registerFluid(extra), "register benchmark fluid");
                types.add(extra);
            }
            var storage = AEApi.instance()
                .storage();
            items = storage.createItemList();
            fluids = storage.createFluidList();
            for (int i = 0; i < TYPES; i++) {
                int id = first == 0 ? i : TYPES - 1 - i;
                boolean selected = id >= first && id < first + MATCHES;
                var item = new ItemStack(Items.iron_ingot);
                var tag = new NBTTagCompound();
                tag.setInteger("id", id);
                item.setTagCompound(tag);
                var fluid = new FluidStack(types.get(id), 1);
                fluidIds.put(fluid.getFluid(), id);
                items.addStorage(
                    AEItemStack.create(item)
                        .setStackSize(selected ? 1000 : 1));
                fluids.addStorage(
                    AEFluidStack.create(fluid)
                        .setStackSize(selected ? FLUID_STOCK : 1));
            }
        }
    }

    private static void bind(World world, MetaTileEntity machine, int x, int y) {
        var tile = new BaseMetaTileEntity();
        tile.setWorldObj(world);
        tile.xCoord = x;
        tile.yCoord = y;
        tile.zCoord = 0;
        tile.setMetaTileEntity(machine);
        machine.setBaseMetaTileEntity(tile);
        tile.enableWorking();
    }

    private static String measureMachine(World world) throws Exception {
        var machine = new BenchProcessor();
        bind(world, machine, 0, 100);
        var tag = new NBTTagCompound();
        var tasks = new NBTTagList();
        for (int i = 0; i < 64; i++) {
            tasks.appendTag(
                new RecipeThreadTask(i, 1, 500_000, 1, new RecipeThreadOutputs(new ItemStack[0], new FluidStack[0]))
                    .save());
        }
        tag.setTag("gtnrRecipeThreads", tasks);
        machine.loadNBTData(tag);
        machine.fixAllIssues();
        machine.mMachine = true;
        machine.getBaseMetaTileEntity()
            .enableWorking();
        long[] samples = new long[4096];
        int warmup = 2048, batch = 8;
        for (int group = 0; group < warmup + samples.length; group++) {
            long start = System.nanoTime();
            for (int j = 0; j < batch; j++) machine.step();
            if (group >= warmup) samples[group - warmup] = (System.nanoTime() - start) / batch;
        }
        int progress = (warmup + samples.length) * batch;
        require(
            machine.getRecipeThreadTasks()
                .size() == 64 && machine.lEUt == -64
                && machine.getRecipeThreadTasks()
                    .stream()
                    .allMatch(t -> t.getProgress() == progress),
            "64 occupied threads retained equal progress and exact power");
        var free = com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase.class
            .getDeclaredMethod("firstFreeThread");
        free.setAccessible(true);
        require((int) free.invoke(machine) == -1, "full slot table");
        tasks.removeTag(9);
        machine.loadNBTData(tag);
        require((int) free.invoke(machine) == 9, "first gap after NBT reload");
        return "64-slot runMachine, 8 ticks/sample, all slots progress=" + progress + " " + metrics(samples);
    }

    private static final class BenchProcessor extends LargeOreProcessor {

        private BenchProcessor() {
            super("qa.perf.ore");
        }

        @Override
        public int getMaxRecipeThreads() {
            return 64;
        }

        @Override
        public long getMaxInputEu() {
            return 8192;
        }

        @Override
        public boolean onRunningTick(ItemStack stack) {
            return true;
        }

        private void step() {
            runMachine(getBaseMetaTileEntity(), ++mTotalRunTime);
        }
    }

    private static String metrics(long[] samples) {
        long total = Arrays.stream(samples)
            .sum();
        Arrays.sort(samples);
        return "n=" + samples.length
            + " mean_ns="
            + total / samples.length
            + " p95_ns="
            + samples[(samples.length * 95 - 1) / 100]
            + " p99_ns="
            + samples[(samples.length * 99 - 1) / 100]
            + " max_ns="
            + samples[samples.length - 1];
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
