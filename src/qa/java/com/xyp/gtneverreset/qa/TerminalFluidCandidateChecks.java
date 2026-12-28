package com.xyp.gtneverreset.qa;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.terminal.TerminalFluidTransactions;

import appeng.api.config.Actionable;
import appeng.api.networking.energy.IEnergySource;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEFluidStack;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IItemList;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Dedicated server, actual AE stacks and Forge containers. Both storage handlers reject extraction. */
@Mod(
    modid = "gtnrfluidcandidates",
    name = "Terminal fluid candidates",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class TerminalFluidCandidateChecks {

    private final List<IAEItemStack> inventory = new ArrayList<>();
    private final BaseActionSource source = new BaseActionSource();
    private int scans, lookups, checks;
    private boolean available, done;
    private IAEItemStack requested;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (done || event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        if (server.getTickCounter() < 40) return;
        done = true;
        Path result = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            Files.writeString(result, "PASS\n" + run(server));
        } catch (Throwable failure) {
            failure.printStackTrace();
            Files.writeString(result, "FAIL\n" + failure);
        } finally {
            server.initiateShutdown();
        }
    }

    @SuppressWarnings("unchecked")
    private String run(MinecraftServer server) {
        var player = FakePlayerFactory.getMinecraft(server.worldServerForDimension(0));
        var water = AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 1000));
        for (int i = 0; i < 4096; i++) inventory.add(tagged(new ItemStack(Items.coal), i));
        IItemList<IAEItemStack> list = mock(IItemList.class, (self, method, args) -> switch (method.getName()) {
            case "size" -> inventory.size();
            case "iterator" -> {
                scans++;
                yield inventory.iterator();
            }
            case "findPrecise" -> {
                lookups++;
                int index = inventory.indexOf(args[0]);
                yield index < 0 ? null : inventory.get(index);
            }
            default -> throw new AssertionError(method.getName());
        });
        IMEMonitor<IAEItemStack> items = mock(IMEMonitor.class, (self, method, args) -> {
            if (method.getName()
                .equals("getStorageList")) return list;
            verifySimulation(method.getName(), args);
            requested = (IAEItemStack) args[0];
            return null;
        });
        IMEMonitor<IAEFluidStack> fluids = mock(IMEMonitor.class, (self, method, args) -> {
            verifySimulation(method.getName(), args);
            checks++;
            return available ? ((IAEFluidStack) args[0]).copy() : null;
        });
        IEnergySource power = mock(
            IEnergySource.class,
            (self, method, args) -> { throw new AssertionError("energy spent before extraction was permitted"); });
        var transaction = new TerminalFluidTransactions(player.inventory, items, fluids, power, source);
        var cache = new TerminalFluidTransactions.EmptyContainerCache();
        for (int i = 0; i < 3; i++) require(!transaction.fill(water, false), "unexpected container");
        long start = System.nanoTime();
        for (int i = 0; i < 32; i++) require(!transaction.fill(water, false), "uncached miss");
        long full = System.nanoTime() - start;
        start = System.nanoTime();
        for (int i = 0; i < 32; i++) require(!transaction.fill(water, false, cache), "cached miss");
        long cached = System.nanoTime() - start;
        require(scans == 36 && checks == 0, "empty inventory should be scanned once per cache, scans=" + scans);

        var first = tagged(new ItemStack(Items.bucket), 1);
        var second = tagged(new ItemStack(Items.bucket), 2);
        inventory.add(first);
        require(!transaction.fill(water, false, cache) && scans == 37 && checks == 1, "size change ignored");
        available = true;
        transaction.fill(water, false, cache);
        require(lookups == 1 && first.equals(requested), "single candidate did not recheck stock and access");
        available = false;
        inventory.add(second);
        require(!transaction.fill(water, false, cache), "multiple candidates with unavailable fluid");
        Collections.swap(inventory, inventory.size() - 1, inventory.size() - 2);
        available = true;
        transaction.fill(water, true, cache);
        require(second.equals(requested), "cache overrode live AE selection order");
        requested = null;
        Collections.swap(inventory, inventory.size() - 1, inventory.size() - 2);
        transaction.fill(water, false, new TerminalFluidTransactions.EmptyContainerCache());
        require(first.equals(requested), "new window inherited selection");
        require(first.getStackSize() == 1 && second.getStackSize() == 1, "denied extraction changed stored amounts");
        return String.format(
            Locale.ROOT,
            "4096 stacks, 32 misses, uncached=%.3f ms (32 scans) cached=%.3f ms (1 scan), order, stock and access verified%n",
            full / 1e6,
            cached / 1e6);
    }

    private void verifySimulation(String name, Object[] args) {
        require(
            name.equals("extractItems") && args[1] == Actionable.SIMULATE && args[2] == source,
            "unexpected mutation or action source: " + name);
    }

    private static IAEItemStack tagged(ItemStack item, int id) {
        var tag = new NBTTagCompound();
        tag.setInteger("fixture", id);
        item.setTagCompound(tag);
        return AEItemStack.create(item);
    }

    private static <T> T mock(Class<T> type, InvocationHandler handler) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[] { type }, handler));
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
