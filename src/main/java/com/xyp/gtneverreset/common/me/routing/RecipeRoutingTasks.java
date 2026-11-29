package com.xyp.gtneverreset.common.me.routing;

import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentText;

import com.xyp.gtneverreset.GTNeverReset;

import appeng.api.networking.IGrid;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

public final class RecipeRoutingTasks {

    public static final RecipeRoutingTasks INSTANCE = new RecipeRoutingTasks();
    private static final long TICK_BUDGET_NS = 25_000_000L;
    private static final int WARMUP_LOOKUPS = 3;
    private final Map<UUID, Runnable> pending = new LinkedHashMap<>();
    private final Map<UUID, Replay> replays = new HashMap<>();
    private final Map<UUID, Benchmark> benchmarks = new LinkedHashMap<>();

    private RecipeRoutingTasks() {}

    public static void submit(EntityPlayerMP player, Runnable lookup) {
        INSTANCE.pending.put(player.getUniqueID(), lookup);
    }

    public static void record(EntityPlayerMP player, IGrid grid, ItemStack pattern, String localizedCategory) {
        INSTANCE.replays
            .put(player.getUniqueID(), new Replay(new WeakReference<>(grid), pattern.copy(), localizedCategory));
    }

    public static boolean benchmark(EntityPlayerMP player, int count) {
        Replay replay = INSTANCE.replays.get(player.getUniqueID());
        if (replay == null || replay.grid()
            .get() == null) return false;
        INSTANCE.benchmarks.put(player.getUniqueID(), new Benchmark(player, replay, count));
        return true;
    }

    public static void clear() {
        INSTANCE.pending.clear();
        INSTANCE.replays.clear();
        INSTANCE.benchmarks.clear();
    }

    @SubscribeEvent
    public void playerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        UUID player = event.player.getUniqueID();
        pending.remove(player);
        replays.remove(player);
        benchmarks.remove(player);
    }

    @SubscribeEvent
    public void serverTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        long deadline = System.nanoTime() + TICK_BUDGET_NS;
        while (!pending.isEmpty() && System.nanoTime() < deadline) {
            var iterator = pending.values()
                .iterator();
            Runnable lookup = iterator.next();
            iterator.remove();
            try {
                lookup.run();
            } catch (RuntimeException | LinkageError error) {
                GTNeverReset.LOG.warn("pattern routing lookup failed", error);
            }
        }
        var iterator = benchmarks.values()
            .iterator();
        while (iterator.hasNext() && System.nanoTime() < deadline) {
            if (iterator.next()
                .tick()) iterator.remove();
        }
    }

    private record Replay(WeakReference<IGrid> grid, ItemStack pattern, String localizedCategory) {}

    private static final class Benchmark {

        private final EntityPlayerMP player;
        private final Replay replay;
        private final long[] samples;
        private int index = -WARMUP_LOOKUPS;
        private int providers;

        private Benchmark(EntityPlayerMP player, Replay replay, int count) {
            this.player = player;
            this.replay = replay;
            samples = new long[count];
        }

        private boolean tick() {
            IGrid grid = replay.grid()
                .get();
            if (grid == null) return true;
            long start = System.nanoTime();
            try {
                providers = RecipeRoutingSearch.find(player, grid, replay.pattern(), replay.localizedCategory())
                    .providers();
            } catch (RuntimeException | LinkageError error) {
                GTNeverReset.LOG.warn("pattern routing benchmark failed", error);
                return true;
            }
            if (index >= 0) samples[index] = System.nanoTime() - start;
            if (++index < samples.length) return false;
            double first = samples[0] / 1e6;
            double mean = Arrays.stream(samples)
                .average()
                .orElse(0) / 1e6;
            Arrays.sort(samples);
            player.addChatMessage(
                new ChatComponentText(
                    String.format(
                        Locale.ROOT,
                        "%d providers, %d runs | first %.2f ms | min %.2f | median %.2f | p95 %.2f | max %.2f | mean %.2f",
                        providers,
                        samples.length,
                        first,
                        samples[0] / 1e6,
                        samples[samples.length / 2] / 1e6,
                        samples[(int) Math.ceil(samples.length * 0.95) - 1] / 1e6,
                        samples[samples.length - 1] / 1e6,
                        mean)));
            return true;
        }
    }
}
