package com.xyp.gtneverreset.common.crafting.quantum.ae2;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Future;

import net.minecraft.entity.player.EntityPlayerMP;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.crafting.quantum.api.crafting.IPatternDetails;
import com.xyp.gtneverreset.common.crafting.quantum.api.stacks.AEKey;
import com.xyp.gtneverreset.common.crafting.quantum.crafting.graph.CraftingGraph;
import com.xyp.gtneverreset.common.crafting.quantum.crafting.graph.GraphBuilder;

import appeng.api.networking.crafting.ICraftingGrid;
import appeng.container.implementations.ContainerCraftAmount;
import appeng.me.cache.CraftingGridCache;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Only the server tick reads live pattern data. Background work never reserves stock or schedules a craft. */
public final class QuantumCraftingWarmup {

    public static final QuantumCraftingWarmup INSTANCE = new QuantumCraftingWarmup();
    private static final int MAX_PREVIEWS = 16;
    private static final int MAX_KEYS = 16384;
    private static final long TICK_BUDGET_NS = 750_000;
    private final ArrayDeque<Preview> pending = new ArrayDeque<>();

    private QuantumCraftingWarmup() {}

    public void select(EntityPlayerMP player, ContainerCraftAmount menu, ICraftingGrid grid) {
        if (!(grid instanceof CraftingGridCache cache)) return;
        var stack = menu.getItemToCraft();
        if (stack == null || !cache.getCraftingMultiPatterns()
            .containsKey(stack)) return;
        var revision = QuantumCraftingCache.revisionOf(cache);
        var key = revision.getKeys()
            .of(stack);
        if (key == null || revision.peekGraph(key) != null) return;
        for (var preview : pending) {
            if (preview.revision == revision && preview.output.equals(key)) return;
        }
        if (pending.size() < MAX_PREVIEWS) pending.add(new Preview(player, menu, cache, revision, key));
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || pending.isEmpty()) return;
        long deadline = System.nanoTime() + TICK_BUDGET_NS;
        for (int left = pending.size(); left > 0 && System.nanoTime() < deadline; left--) {
            Preview preview = pending.removeFirst();
            try {
                if (preview.advance(deadline)) {
                    pending.addLast(preview);
                    continue;
                }
            } catch (RuntimeException | ExecutionException unavailable) {
                GTNeverReset.LOG.debug("Skipping quantum crafting preview", unavailable);
            } catch (InterruptedException interrupted) {
                Thread.currentThread()
                    .interrupt();
            }
            preview.cancel();
        }
    }

    public void clear() {
        pending.forEach(Preview::cancel);
        pending.clear();
    }

    private static final class Preview {

        private final EntityPlayerMP player;
        private final ContainerCraftAmount menu;
        private final CraftingGridCache cache;
        private final QuantumCraftingCache.Revision revision;
        private final StackKey output;
        private final long expires = System.nanoTime() + 5_000_000_000L;
        private final ArrayDeque<StackKey> queue = new ArrayDeque<>();
        private final Set<AEKey> visited = new HashSet<>();
        private final Set<AEKey> emitters = new HashSet<>();
        private final Map<AEKey, List<IPatternDetails>> catalog = new HashMap<>();
        private Future<CraftingGraph> compilation;
        private boolean dynamic;

        Preview(EntityPlayerMP player, ContainerCraftAmount menu, CraftingGridCache cache,
            QuantumCraftingCache.Revision revision, StackKey output) {
            this.player = player;
            this.menu = menu;
            this.cache = cache;
            this.revision = revision;
            this.output = output;
            visited.add(output);
            queue.add(output);
        }

        boolean advance(long deadline) throws ExecutionException, InterruptedException {
            if (player.isDead || player.openContainer != menu
                || !QuantumCraftingMode.isEnabled(menu.getActionSrc())
                || !output.getStack()
                    .equals(menu.getItemToCraft())
                || System.nanoTime() >= expires
                || menu.getGrid() == null
                || menu.getGrid()
                    .getCache(ICraftingGrid.class) != cache
                || QuantumCraftingCache.revisionOf(cache) != revision
                || revision.peekGraph(output) != null) return false;
            if (compilation != null) {
                if (!compilation.isDone()) return true;
                var graph = compilation.get();
                graph.setCacheRevision(revision.getId());
                revision.putGraph(output, graph);
                return false;
            }
            while (!queue.isEmpty()) {
                StackKey key = queue.removeFirst();
                if (revision.canEmit(key)) emitters.add(key);
                else {
                    var patterns = revision.getPatterns()
                        .get(key.getStack());
                    if (patterns != null) {
                        var adapted = new ArrayList<IPatternDetails>();
                        for (var details : patterns) {
                            var shape = revision.shapeOf(details, cache, player.worldObj);
                            if (!shape.isUsable()) continue;
                            // Warm their shapes, but never run crafting callbacks or freeze fuzzy choices in a preview.
                            dynamic |= details.isCraftable() || details.canSubstitute();
                            if (!dynamic) adapted.add(shape.instanceFor(null));
                            for (var input : shape.getEncodedInputs()) if (visited.add(input)) queue.addLast(input);
                        }
                        if (!dynamic) catalog.put(key, adapted);
                    }
                }
                if (visited.size() > MAX_KEYS) return false;
                if (System.nanoTime() >= deadline) return true;
            }
            if (dynamic) return false;
            compilation = compile(output, catalog, emitters);
            return true;
        }

        private static Future<CraftingGraph> compile(StackKey output, Map<AEKey, List<IPatternDetails>> catalog,
            Set<AEKey> emitters) {
            return CraftingGridCache.getCraftingPool()
                .submit(() -> GraphBuilder.prebuild(output, catalog, emitters));
        }

        void cancel() {
            if (compilation != null) compilation.cancel(true);
        }
    }
}
