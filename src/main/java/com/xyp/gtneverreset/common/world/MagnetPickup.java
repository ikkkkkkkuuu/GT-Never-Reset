package com.xyp.gtneverreset.common.world;

import java.lang.ref.WeakReference;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;
import it.unimi.dsi.fastutil.ints.Int2ObjectLinkedOpenHashMap;

/** Server-thread pickup budgets. No inventory, world or drop is retained across ticks. */
public final class MagnetPickup {

    public static final MagnetPickup INSTANCE = new MagnetPickup();
    private static final int MAX_VISITS = 256;
    private static final int MAX_ATTEMPTS = 24;
    private static final int INVENTORY_RETRY = 40;
    private static final int NETWORK_RETRY = 10;
    // EntityItem.getEntityItem() substitutes a stone stack if its watched item was removed.
    private static final int WATCHED_ITEM = 10;
    private final Map<EntityPlayer, State> players = new WeakHashMap<>();

    private MagnetPickup() {}

    public void clear() {
        players.clear();
    }

    public Scan begin(EntityPlayer player, Source source) {
        if (player.worldObj.isRemote || player.isDead || player.isSneaking()) return null;
        long now = player.worldObj.getTotalWorldTime();
        State state = players.get(player);
        if (state == null || state.world.get() != player.worldObj || now < state.tick) {
            state = new State(player.worldObj);
            players.put(player, state);
        }
        Scan scan = source == Source.TERMINAL ? state.terminal : state.ring;
        if (scan.lastTick == now || scan.remaining == 0 && player.ticksExisted % source.interval != 0) return null;
        if (state.tick != now) {
            state.tick = now;
            state.inventory.expire(now);
            state.network.expire(now);
            state.inventoryVersion = inventoryVersion(player);
        }
        scan.lastTick = now;
        scan.attempts = 0;
        scan.visits = 0;
        return scan;
    }

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        players.remove(event.player);
    }

    @SubscribeEvent
    public void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        players.remove(event.player);
    }

    // A hint for early retries only. Even unchanged stacks must periodically reach Forge pickup handlers.
    private static int inventoryVersion(EntityPlayer player) {
        int version = 1;
        for (ItemStack stack : player.inventory.mainInventory) {
            version = 31 * version + (stack == null ? 0 : stackVersion(stack));
        }
        return version;
    }

    private static int stackVersion(ItemStack stack) {
        return 31 * System.identityHashCode(stack) + stack.stackSize;
    }

    public enum Source {

        TERMINAL(5),
        RING(10);

        private final int interval;

        Source(int interval) {
            this.interval = interval;
        }
    }

    public static final class Scan {

        private final State state;
        private long lastTick = Long.MIN_VALUE;
        private int cursor;
        private int remaining;
        private int attempts;
        private int visits;

        private Scan(State state) {
            this.state = state;
        }

        /** Each slice uses a fresh world query. A rotating offset prevents an unpickable prefix starving the rest. */
        public EntityItem next(List<EntityItem> items) {
            if (visits == 0) remaining = remaining == 0 ? items.size() : Math.min(remaining, items.size());
            if (remaining == 0 || visits == MAX_VISITS || attempts == MAX_ATTEMPTS) return null;
            if (cursor >= items.size()) cursor = 0;
            visits++;
            remaining--;
            return items.get(cursor++);
        }

        public void collect(EntityPlayer player, EntityItem entity) {
            if (state.inventory.reserve(player, entity, lastTick, state.inventoryVersion)) {
                attempts++;
                entity.onCollideWithPlayer(player);
            }
        }

        /** Network insertion has its own cooldown and must only see the remainder left by pickup handlers. */
        public boolean tryNetwork(EntityPlayer player, EntityItem entity) {
            if (!state.network.reserve(player, entity, lastTick, 0)) return false;
            attempts++;
            if (MinecraftForge.EVENT_BUS.post(new EntityItemPickupEvent(player, entity)) || entity.isDead) return false;
            var remaining = entity.getDataWatcher()
                .getWatchableObjectItemStack(WATCHED_ITEM);
            if (remaining == null || remaining.stackSize <= 0) {
                entity.setDead();
                return false;
            }
            return Attempts.canClaim(player, entity);
        }
    }

    private static final class State {

        private final WeakReference<World> world;
        private final Scan terminal = new Scan(this);
        private final Scan ring = new Scan(this);
        private final Attempts inventory = new Attempts(INVENTORY_RETRY);
        private final Attempts network = new Attempts(NETWORK_RETRY);
        private long tick = Long.MIN_VALUE;
        private int inventoryVersion;

        private State(World world) {
            this.world = new WeakReference<>(world);
        }
    }

    private static final class Attempts {

        private final int delay;
        private final Int2ObjectLinkedOpenHashMap<Attempt> recent = new Int2ObjectLinkedOpenHashMap<>();

        private Attempts(int delay) {
            this.delay = delay;
        }

        private void expire(long now) {
            while (!recent.isEmpty() && now - recent.get(recent.firstIntKey()).tick >= delay) recent.removeFirst();
        }

        private static boolean canClaim(EntityPlayer player, EntityItem entity) {
            // Forge posts EntityItemPickupEvent before vanilla checks ownership. An event listener can
            // already move the stack, so enforce the same owner and expiry rule before either callback.
            String owner = entity.func_145798_i();
            return entity.worldObj == player.worldObj && !player.isDead
                && !player.isSneaking()
                && (owner == null || entity.lifespan - entity.age <= 200
                    || owner.equals(player.getCommandSenderName()));
        }

        private boolean reserve(EntityPlayer player, EntityItem entity, long tick, int inventoryVersion) {
            if (!canClaim(player, entity)) return false;
            int id = entity.getEntityId();
            ItemStack stack = entity.getDataWatcher()
                .getWatchableObjectItemStack(WATCHED_ITEM);
            if (stack == null || stack.stackSize <= 0) return false;
            int version = stackVersion(stack);
            Attempt previous = recent.get(id);
            if (previous != null && (previous.tick == tick
                || previous.stackVersion == version && previous.inventoryVersion == inventoryVersion)) return false;
            recent.putAndMoveToLast(id, new Attempt(tick, version, inventoryVersion));
            return true;
        }
    }

    private record Attempt(long tick, int stackVersion, int inventoryVersion) {}
}
