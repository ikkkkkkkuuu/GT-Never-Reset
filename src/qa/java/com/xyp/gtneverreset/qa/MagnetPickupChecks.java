package com.xyp.gtneverreset.qa;

import java.lang.management.ManagementFactory;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;

import com.glodblock.github.inventory.item.WirelessMagnetCardFilterInventory;
import com.mojang.authlib.GameProfile;
import com.sun.management.ThreadMXBean;
import com.xyp.gtneverreset.common.terminal.WirelessTerminalMagnet;
import com.xyp.gtneverreset.common.world.MagnetPickup;
import com.xyp.gtneverreset.loader.ItemLoader;

import appeng.util.Platform;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import it.unimi.dsi.fastutil.ints.Int2IntOpenHashMap;

/**
 * Isolated runServer25 fixture. Stationary drops live only in the chunk index so drift and merging cannot hide misses.
 */
@Mod(modid = "gtnrmagnetqa", name = "Magnet pickup checks", version = "1", dependencies = "required-after:gtneverreset")
public final class MagnetPickupChecks {

    private record Case(int drops, boolean terminal, boolean ring, int ticks) {}

    private static final Case[] CASES = { new Case(128, true, true, 90), new Case(4096, true, false, 200),
        new Case(4096, false, true, 200), new Case(4096, true, true, 128), new Case(0, true, true, 30) };
    private final ThreadMXBean bean = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
    private final StringBuilder report = new StringBuilder();
    private final StringBuilder trace = new StringBuilder("case,tick,worldTime,ns,allocated,attempts,distinct\n");
    private final List<EntityItem> drops = new ArrayList<>();
    private final Int2IntOpenHashMap last = new Int2IntOpenHashMap();
    private int index, step, events, total, maxEvents, firstPass;
    private long lastWorldTime = Long.MIN_VALUE;
    private long[] timings;
    private long allocation;
    private boolean done;
    private WorldServer world;
    private Chunk chunk;
    private FakePlayer player;
    private ItemStack terminal, ring;
    private EntityItem canceled;
    private EntityItem consumedByHandler, reassignedByHandler;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void pickup(EntityItemPickupEvent event) {
        if (event.entityPlayer != player) return;
        events++;
        int previous = last.put(event.item.getEntityId(), step);
        if (index < CASES.length) require(previous < 0 || step - previous >= 40, "early repeat on unchanged item");
        if (event.item == canceled) event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void recordPickup(EntityItemPickupEvent event) {
        if (event.entityPlayer != player || index < CASES.length) return;
        if (event.item == consumedByHandler) event.item.getEntityItem().stackSize = 0;
        if (event.item == reassignedByHandler) event.item.func_145797_a("AnotherOwner");
        report.append("pickup tick=")
            .append(step)
            .append(" drop=")
            .append(drops.indexOf(event.item))
            .append(" canceled=")
            .append(event.isCanceled())
            .append(" result=")
            .append(event.getResult())
            .append(" cooldown=")
            .append(event.item.delayBeforeCanPickup)
            .append(" item=")
            .append(
                event.item.getEntityItem()
                    .writeToNBT(new net.minecraft.nbt.NBTTagCompound()))
            .append('\n');
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (done || event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        if (server.getTickCounter() < 40) return;
        Path folder = Path.of(System.getProperty("gtnr.bench.output"));
        try {
            if (world == null) {
                world = server.worldServerForDimension(0);
                var spawn = world.getSpawnPoint();
                chunk = world.theChunkProviderServer.loadChunk(spawn.posX >> 4, spawn.posZ >> 4);
                last.defaultReturnValue(-1);
                if (!bean.isThreadAllocatedMemoryEnabled()) bean.setThreadAllocatedMemoryEnabled(true);
            }
            long time = world.getTotalWorldTime();
            require(time > lastWorldTime, "did not advance the server clock");
            lastWorldTime = time;
            if (step == 0) setup();
            player.ticksExisted = 20 + step;
            world.playerEntities.add(player);
            try {
                if (index < CASES.length) benchmark(CASES[index], time);
                else recovery();
            } finally {
                world.playerEntities.remove(player);
            }
            if (!done) return;
            Files.writeString(folder.resolve("magnet-ticks.csv"), trace);
            Files.writeString(folder.resolve("result.txt"), "PASS\n" + report);
        } catch (Throwable failure) {
            done = true;
            failure.printStackTrace();
            Files.writeString(folder.resolve("result.txt"), "FAIL\n" + report + failure);
        } finally {
            if (done) {
                cleanup();
                server.initiateShutdown();
            }
        }
    }

    private void setup() {
        player = new FakePlayer(world, new GameProfile(new UUID(43, index + 1), "MagnetQA" + index));
        player.setPosition(chunk.xPosition * 16 + 5, 160, chunk.zPosition * 16 + 5);
        terminal = new ItemStack(ItemLoader.wirelessDualInterfaceTerminal);
        ring = new ItemStack(ItemLoader.permanentMagnetRing);
        for (int i = 1; i < player.inventory.mainInventory.length; i++)
            player.inventory.setInventorySlotContents(i, new ItemStack(Items.coal, 64));
        player.inventory.setInventorySlotContents(0, terminal);
        require(WirelessTerminalMagnet.getMode(terminal) == 1, "wrong default mode");
        int n = index == CASES.length ? 6 : CASES[index].drops;
        for (int i = 0; i < n; i++) {
            var entity = new EntityItem(world, player.posX + 4, player.posY, player.posZ, new ItemStack(Items.apple));
            entity.delayBeforeCanPickup = 0;
            chunk.addEntity(entity);
            drops.add(entity);
        }
        if (index < CASES.length) timings = new long[CASES[index].ticks];
        last.clear();
        total = maxEvents = firstPass = 0;
        allocation = 0;
    }

    private void benchmark(Case test, long time) {
        events = 0;
        long before = bean.getCurrentThreadAllocatedBytes();
        long start = System.nanoTime();
        boolean ringFirst = test.ring && test.drops == 128;
        if (ringFirst) ItemLoader.permanentMagnetRing.onWornTick(ring, player);
        if (test.terminal) WirelessTerminalMagnet.tick(terminal, player);
        if (test.ring && !ringFirst) ItemLoader.permanentMagnetRing.onWornTick(ring, player);
        timings[step] = System.nanoTime() - start;
        long bytes = bean.getCurrentThreadAllocatedBytes() - before;
        allocation += bytes;
        total += events;
        maxEvents = Math.max(maxEvents, events);
        require(events <= (test.terminal && test.ring ? 48 : 24), "pickup budget overrun");
        if (last.size() == test.drops && firstPass == 0) firstPass = step + 1;
        trace.append(index)
            .append(',')
            .append(step)
            .append(',')
            .append(time)
            .append(',')
            .append(timings[step])
            .append(',')
            .append(bytes)
            .append(',')
            .append(events)
            .append(',')
            .append(last.size())
            .append('\n');
        if (++step < test.ticks) return;
        require(firstPass > 0, "tail starvation: seen " + last.size() + " of " + test.drops);
        require(test.drops == 0 ? total == 0 : total > test.drops, "wrong retry count");
        for (var drop : drops)
            require(!drop.isDead && drop.getEntityItem().stackSize == 1, "lost drop on full inventory");
        Arrays.sort(timings);
        report.append(
            String.format(
                Locale.ROOT,
                "%s allTicks=%d firstPassTicks=%d attempts=%d maxPerTick=%d p50Ms=%.4f p95Ms=%.4f maxMs=%.4f meanB=%.0f%n",
                test,
                step,
                firstPass,
                total,
                maxEvents,
                timings[(step - 1) / 2] / 1e6,
                timings[(step * 95 - 1) / 100] / 1e6,
                timings[step - 1] / 1e6,
                (double) allocation / step));
        cleanup();
        step = 0;
        index++;
    }

    private void recovery() {
        EntityItem free = drops.get(0), blocked = drops.get(1), delayed = drops.get(2), owned = drops.get(3),
            filtered = drops.get(4);
        canceled = drops.get(5);
        if (step == 0) {
            blocked.getEntityData()
                .setBoolean("PreventRemoteMovement", true);
            delayed.delayBeforeCanPickup = 5;
            owned.func_145797_a("AnotherOwner");
            owned.lifespan = 9000;
            owned.age = owned.lifespan - 201;
            filtered.setEntityItemStack(new ItemStack(Items.carrot));
            Platform.openNbtData(terminal);
            var filter = new WirelessMagnetCardFilterInventory(terminal, 0, null, player);
            filter.getInventoryByName("config")
                .setInventorySlotContents(0, new ItemStack(Items.apple));
            filter.setListMode(true);
            filter.writeToNBT();
        }
        if (step == 5) player.inventory.setInventorySlotContents(1, null);
        if (step == 10) {
            delayed.delayBeforeCanPickup = 0;
            player.setSneaking(true);
        }
        if (step == 15) {
            player.setSneaking(false);
            Platform.openNbtData(terminal)
                .setInteger(WirelessTerminalMagnet.MODE_KEY, 0);
        }
        if (step == 20) Platform.openNbtData(terminal)
            .setInteger(WirelessTerminalMagnet.MODE_KEY, 1);
        if (step == 30) owned.age = owned.lifespan - 200;
        FakePlayer closer = null;
        if (step == 20) {
            closer = new FakePlayer(world, new GameProfile(new UUID(43, 501), "MagnetNear"));
            closer.setPosition(delayed.posX, delayed.posY, delayed.posZ);
            world.playerEntities.add(closer);
        }
        try {
            if (step % 5 == 0) {
                var filter = new WirelessMagnetCardFilterInventory(terminal, 0, null, player);
                ItemStack first = player.inventory.getStackInSlot(1);
                report.append("before tick=")
                    .append(step)
                    .append(" playerTicks=")
                    .append(player.ticksExisted)
                    .append(" worldTick=")
                    .append(world.getTotalWorldTime())
                    .append(" fakeManual=true")
                    .append(" filter=")
                    .append(filter.isPassFilter(delayed.getEntityItem()))
                    .append(" inRange=")
                    .append(
                        world.getEntitiesWithinAABB(EntityItem.class, player.boundingBox.expand(64, 64, 64))
                            .contains(delayed))
                    .append(" closest=")
                    .append(world.getClosestPlayerToEntity(delayed, 64) == player)
                    .append(" cooldown=")
                    .append(delayed.delayBeforeCanPickup)
                    .append(" owner=")
                    .append(delayed.func_145798_i())
                    .append(" players=")
                    .append(world.playerEntities.size())
                    .append(" firstStackable=")
                    .append(first != null && first.isStackable())
                    .append(" sameTags=")
                    .append(ItemStack.areItemStackTagsEqual(first, delayed.getEntityItem()))
                    .append(" firstNbt=")
                    .append(first == null ? null : first.writeToNBT(new net.minecraft.nbt.NBTTagCompound()))
                    .append(" present=")
                    .append(player.inventory.getStackInSlot(0) == terminal)
                    .append('\n');
            }
            WirelessTerminalMagnet.tick(terminal, player);
            if (step == 0) {
                require(!last.containsKey(filtered.getEntityId()), "terminal whitelist bypass");
                ItemLoader.permanentMagnetRing.onWornTick(ring, player);
                require(last.containsKey(filtered.getEntityId()), "ring should retain its independent filters");
            }
            if (step == 15) {
                var scan = MagnetPickup.INSTANCE.begin(player, MagnetPickup.Source.TERMINAL);
                require(scan != null && !scan.tryNetwork(player, owned), "ME owner protection bypass");
                require(
                    !scan.tryNetwork(player, canceled) && canceled.getEntityItem().stackSize == 1,
                    "ME event cancellation bypass");
                consumedByHandler = new EntityItem(
                    world,
                    player.posX,
                    player.posY,
                    player.posZ,
                    new ItemStack(Items.carrot));
                reassignedByHandler = new EntityItem(
                    world,
                    player.posX,
                    player.posY,
                    player.posZ,
                    new ItemStack(Items.carrot));
                require(
                    !scan.tryNetwork(player, consumedByHandler) && consumedByHandler.isDead,
                    "consumed item offered to ME a second time");
                require(
                    !scan.tryNetwork(player, reassignedByHandler) && !reassignedByHandler.isDead
                        && reassignedByHandler.getEntityItem().stackSize == 1
                        && "AnotherOwner".equals(reassignedByHandler.func_145798_i()),
                    "post-event owner bypass");
            }
        } finally {
            if (closer != null) world.playerEntities.remove(closer);
        }
        if (step == 0) {
            require(!free.isDead && last.containsKey(free.getEntityId()), "no initial attempt");
            require(
                !last.containsKey(blocked.getEntityId()) && !last.containsKey(delayed.getEntityId()),
                "movement or pickup cooldown bypass");
        }
        if (step >= 5) require(
            free.isDead && player.inventory.getStackInSlot(1)
                .getItem() == Items.apple,
            "no retry after space opened");
        if (step % 5 == 0) {
            report.append("recovery tick=")
                .append(step)
                .append(" delayedAttempt=")
                .append(last.get(delayed.getEntityId()))
                .append(" dead=")
                .append(delayed.isDead)
                .append(" apples=")
                .append(apples())
                .append(" first=")
                .append(player.inventory.getStackInSlot(1))
                .append(" second=")
                .append(player.inventory.getStackInSlot(2))
                .append(" sneaking=")
                .append(player.isSneaking())
                .append(" mode=")
                .append(WirelessTerminalMagnet.getMode(terminal))
                .append('\n');
        }
        if (step < 30) require(
            !owned.isDead && owned.getEntityItem().stackSize == 1 && !last.containsKey(owned.getEntityId()),
            "owner-protected stack reached pickup handlers");
        require(!canceled.isDead && !blocked.isDead && !filtered.isDead, "protected drop lost");
        if (step >= 5 && step < 25) require(apples() == 1, "unexpected extra apple before recovery");
        if (step < 25) require(!delayed.isDead, "sneaking, disabled magnet or closest player bypass");
        if (step == 25) {
            require(delayed.isDead && apples() == 2, "pickup did not recover");
            require(
                player.inventory.getStackInSlot(1).stackSize == 2 && player.inventory.getFirstEmptyStack() < 0,
                "failed to stack into the original single free slot");
            require(last.containsKey(canceled.getEntityId()), "cancellation handler was never reached");
            require(last.get(filtered.getEntityId()) == 0, "whitelist bypassed after ring-only pickup attempt");
        }
        if (step == 30) {
            require(
                owned.isDead && apples() == 3 && last.get(owned.getEntityId()) == 30,
                "last 200 lifespan ticks should allow owner-protected drop pickup");
            report.append("Recovered after inventory space opened; checked cancellation, owner, movement lock, ")
                .append("delay, closest player, pause, off mode, whitelist, ME pre-insertion hooks and counts.\n");
            done = true;
        }
        step++;
    }

    private int apples() {
        int count = 0;
        for (var stack : player.inventory.mainInventory) {
            if (stack != null && stack.getItem() == Items.apple) count += stack.stackSize;
        }
        return count;
    }

    private void cleanup() {
        if (player != null) MagnetPickup.INSTANCE.onLogout(new PlayerEvent.PlayerLoggedOutEvent(player));
        for (EntityItem item : drops) chunk.removeEntity(item);
        drops.clear();
    }

    private static void require(boolean condition, String reason) {
        if (!condition) throw new AssertionError(reason);
    }
}
