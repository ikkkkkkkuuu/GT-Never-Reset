package com.xyp.gtneverreset.common.machine.multiMachineBase.processing;

import java.util.LinkedHashSet;

import com.xyp.gtneverreset.config.GregTechConfig;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Shares launch time across dimensions while keeping each GT input transaction on its controller's own tick. */
public final class RecipeThreadFillBudget {

    public static final RecipeThreadFillBudget INSTANCE = new RecipeThreadFillBudget();

    private final LinkedHashSet<Ticket> waiting = new LinkedHashSet<>();
    private int tick;
    private long remaining;
    private long started;
    private long allowance;
    private boolean inUse;
    private Thread serverThread;

    private RecipeThreadFillBudget() {}

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        serverThread = Thread.currentThread();
        tick++;
        remaining = GregTechConfig.recipeThreadFillBudgetMicros * 1000L;
        if (waiting.isEmpty()) return;
        // A controller that unloaded or stopped ticking cannot hold up the queue.
        var iterator = waiting.iterator();
        while (iterator.hasNext()) {
            if (tick - iterator.next().lastRequest <= 1) break;
            iterator.remove();
        }
    }

    public boolean acquire(Ticket ticket) {
        ticket.lastRequest = tick;
        if (inUse || remaining <= 0
            || !waiting.isEmpty() && waiting.iterator()
                .next() != ticket) {
            waiting.add(ticket);
            return false;
        }
        waiting.remove(ticket);
        allowance = Math.max(1L, remaining / (1L + waiting.size()));
        started = System.nanoTime();
        inUse = true;
        return true;
    }

    public boolean hasTimeLeft() {
        return System.nanoTime() - started < allowance;
    }

    public void release() {
        remaining -= System.nanoTime() - started;
        inUse = false;
    }

    public void cancel(Ticket ticket) {
        // GT also clears structures and reads NBT on the integrated client.
        if (Thread.currentThread() == serverThread) waiting.remove(ticket);
    }

    public void clear() {
        waiting.clear();
        remaining = 0;
        inUse = false;
        serverThread = null;
    }

    /** Holds no world or tile reference, including while its controller is unloaded. */
    public static final class Ticket {

        private int lastRequest;
    }
}
