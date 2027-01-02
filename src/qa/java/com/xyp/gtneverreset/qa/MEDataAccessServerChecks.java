package com.xyp.gtneverreset.qa;

import java.lang.management.ManagementFactory;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntConsumer;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;

import com.google.common.collect.ImmutableList;
import com.sun.management.ThreadMXBean;
import com.xyp.gtneverreset.common.machine.hatch.MEDataAccessHatch;
import com.xyp.gtneverreset.common.machine.hatch.VaultPortHatch;
import com.xyp.gtneverreset.common.machine.multiblock.SingularityDataHub;

import appeng.api.AEApi;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.StorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IItemList;
import appeng.me.helpers.AENetworkProxy;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import gregtech.api.enums.ItemList;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;

/** Dedicated-server checks with a controlled ME monitor that can ignore or replay a change. */
@Mod(
    modid = "gtnrmenotificationqa",
    name = "ME notification checks",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class MEDataAccessServerChecks {

    private static final int WARMUP = 5;
    private static final int ROUNDS = 15;
    private static final int PAIRS = 4096;

    private final StringBuilder report = new StringBuilder();
    private IItemList<IAEItemStack> contents;
    private Iterable<?> notification;
    private int scans, broadcasts;
    private boolean powered = true;

    @Mod.EventHandler
    @SuppressWarnings("unchecked")
    public void start(FMLServerStartedEvent event) throws Exception {
        Path output = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            var loader = getClass().getClassLoader();
            var monitor = (IMEMonitor<IAEItemStack>) Proxy.newProxyInstance(
                loader,
                new Class<?>[] { IMEMonitor.class },
                (p, method, args) -> switch (method.getName()) {
                case "getStorageList" -> {
                scans++;
                yield contents;
                }
                case "addListener", "removeListener" -> null;
                default -> throw new AssertionError(method);
                });
            var grid = (IStorageGrid) Proxy.newProxyInstance(
                loader,
                new Class<?>[] { IStorageGrid.class },
                (p, method, args) -> switch (method.getName()) {
                case "getItemInventory" -> monitor;
                case "postAlterationOfStoredItems" -> {
                require(args[0] == StorageChannel.ITEMS && args[2] != null, "wrong channel or source");
                notification = (Iterable<?>) args[1];
                broadcasts++;
                yield null;
                }
                default -> throw new AssertionError(method);
                });
            var network = new AENetworkProxy(null, "notifications", null, false) {

                @Override
                public void onReady() {}

                @Override
                public boolean isActive() {
                    return true;
                }

                @Override
                public boolean isPowered() {
                    return powered;
                }

                @Override
                public IStorageGrid getStorage() {
                    return grid;
                }
            };
            checkResearch(network, monitor);
            checkPort(network);
            Files.writeString(output, "PASS\n" + report);
        } catch (Throwable failure) {
            failure.printStackTrace();
            Files.writeString(output, "FAIL\n" + report + failure);
        } finally {
            MinecraftServer.getServer()
                .initiateShutdown();
        }
    }

    private void checkResearch(AENetworkProxy network, IMEMonitor<IAEItemStack> monitor) throws Exception {
        var hatch = new MEDataAccessHatch("qa.access", new String[0], null);
        var tile = attach(hatch);
        var field = MEDataAccessHatch.class.getDeclaredField("proxy");
        field.setAccessible(true);
        field.set(hatch, network);
        var storage = AEApi.instance()
            .storage();
        contents = storage.createItemList();
        hatch.onFirstTick(tile);
        require(hatch.isValid(monitor) && hatch.getSizeInventory() == 0, "initial connection");
        var stick = ItemList.Tool_DataStick.get(1);
        var other = new ItemStack(stick.getItem(), 1, stick.getItemDamage() + 1);
        var apple = AEItemStack.create(new ItemStack(Items.apple));
        var changes = List
            .of(ImmutableList.<IAEItemStack>of(apple), ImmutableList.<IAEItemStack>of(AEItemStack.create(other)));
        int initial = scans;
        measure("unrelatedChanges", 32768, i -> hatch.postChange(monitor, changes.get(i & 1), null));
        require(hatch.getSizeInventory() == 0 && scans == initial, "unrelated change triggered a refresh");
        stick.setTagCompound(new NBTTagCompound());
        for (int version = 1; version <= 2; version++) {
            stick.getTagCompound()
                .setInteger("version", version);
            var research = AEItemStack.create(stick);
            contents = storage.createItemList();
            contents.addStorage(research);
            hatch.postChange(monitor, List.of(apple, research), null);
            require(
                hatch.getSizeInventory() == 1 && hatch.getStackInSlot(0)
                    .getTagCompound()
                    .getInteger("version") == version,
                "research NBT was not refreshed");
        }
        powered = false;
        require(hatch.getSizeInventory() == 0 && !hatch.isValid(monitor), "unpowered hatch retained research");
        powered = true;
        require(hatch.getSizeInventory() == 1 && hatch.isValid(monitor), "research missing after reconnect");
        contents = storage.createItemList();
        hatch.postChange(
            monitor,
            List.of(
                AEItemStack.create(stick)
                    .setStackSize(-1)),
            null);
        require(hatch.getSizeInventory() == 0, "last research removal was missed");
    }

    private void checkPort(AENetworkProxy network) throws Exception {
        var port = new VaultPortHatch("qa.port", 3, new String[0], null);
        attach(port);
        var field = VaultPortHatch.class.getDeclaredField("gridProxy");
        field.setAccessible(true);
        field.set(port, network);
        var vault = new SingularityDataHub("qa.vault");
        attach(vault);
        vault.locked = false;
        vault.portHatch = port;
        port.bind(vault);
        var item = new ItemStack(Items.diamond);
        item.setTagCompound(new NBTTagCompound());
        item.getTagCompound()
            .setInteger("variant", 42);
        long count = 3_000_000_000L;
        var request = AEItemStack.create(item)
            .setStackSize(count)
            .setCraftable(true)
            .setCountRequestable(99);
        require(vault.injectItems(request, false) == count && broadcasts == 0, "simulation posted a change");
        require(vault.injectItems(request, true) == count, "insert");
        var inserted = notification;
        request.setTagCompound(new NBTTagCompound());
        require(
            vault.extractItems(
                AEItemStack.create(item)
                    .setStackSize(count + 1),
                true) == count,
            "extract");
        checkChange(inserted, count);
        checkChange(notification, -count);

        // A foreign implementation may return a shared stack. Its conversion must stay eager.
        var foreign = (IAEItemStack) Proxy.newProxyInstance(
            getClass().getClassLoader(),
            new Class<?>[] { IAEItemStack.class },
            (p, method, args) -> switch (method.getName()) {
            case "getItemStack" -> item;
            case "getStackSize" -> 1L;
            default -> throw new AssertionError(method);
            });
        require(vault.injectItems(foreign, true) == 1, "foreign stack");
        var original = item.copy();
        item.setTagCompound(null);
        checkChange(notification, 1);
        require(vault.extractItems(AEItemStack.create(original), true) == 1, "foreign identity");

        var unit = AEItemStack.create(new ItemStack(Items.apple));
        require(vault.injectItems(unit, true) == 1, "seed");
        int initial = broadcasts;
        measure("ignoredInsertExtract", PAIRS, i -> {
            require(vault.injectItems(unit, true) == 1, "insert one");
            require(vault.extractItems(unit, true) == 1, "extract one");
        });
        require(broadcasts - initial == 2 * PAIRS * (WARMUP + ROUNDS), "incorrectly skipped a broadcast");
        require(
            vault.extractItems(
                unit.copy()
                    .setStackSize(2),
                true) == 1,
            "unbalanced transfers");
    }

    private static void checkChange(Iterable<?> changes, long expected) {
        var iterator = changes.iterator();
        var change = (IAEItemStack) iterator.next();
        require(
            !iterator.hasNext() && changes.iterator()
                .next() == change,
            "delta must be replayable");
        require(
            change.getStackSize() == expected && !change.isCraftable()
                && change.getCountRequestable() == 0
                && change.getItemStack()
                    .getTagCompound()
                    .getInteger("variant") == 42,
            "delta lost signed amount, flags or original tag");
    }

    private static BaseMetaTileEntity attach(MetaTileEntity machine) {
        var tile = new BaseMetaTileEntity();
        tile.setWorldObj(
            MinecraftServer.getServer()
                .worldServerForDimension(0));
        tile.setMetaTileEntity(machine);
        machine.setBaseMetaTileEntity(tile);
        return tile;
    }

    private void measure(String name, int iterations, IntConsumer action) {
        var bean = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
        long[] nanos = new long[ROUNDS], bytes = new long[ROUNDS];
        for (int round = -WARMUP; round < nanos.length; round++) {
            long before = bean.getCurrentThreadAllocatedBytes();
            long start = System.nanoTime();
            for (int i = 0; i < iterations; i++) action.accept(i);
            if (round >= 0) {
                nanos[round] = System.nanoTime() - start;
                bytes[round] = bean.getCurrentThreadAllocatedBytes() - before;
            }
        }
        Arrays.sort(nanos);
        Arrays.sort(bytes);
        report.append(name)
            .append(" iterations=")
            .append(iterations)
            .append(" p50Ns=")
            .append(nanos[ROUNDS / 2])
            .append(" p50Bytes=")
            .append(bytes[ROUNDS / 2])
            .append('\n');
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
