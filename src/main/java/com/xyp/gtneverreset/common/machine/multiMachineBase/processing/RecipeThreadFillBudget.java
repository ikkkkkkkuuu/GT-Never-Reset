package com.xyp.gtneverreset.common.machine.multiMachineBase.processing;

import java.util.LinkedHashSet;
import java.util.function.LongSupplier;

import com.xyp.gtneverreset.config.GregTechConfig;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Shares launch time across dimensions while keeping each GT input transaction on its controller's own tick. */
public final class RecipeThreadFillBudget {

    private static final int MAX_SHARES_PER_TURN = 4;
    public static final RecipeThreadFillBudget INSTANCE = new RecipeThreadFillBudget(System::nanoTime);

    private final LongSupplier nanoTime;
    private final LinkedHashSet<Ticket> waiting = new LinkedHashSet<>();
    private int tick;
    private int requestCount;
    private int spreadAcross;
    private int shortRequests;
    private int attempts;
    private long shortRequestTime;
    private long reclaimLimit;
    private long share;
    private long remaining;
    private long delivery;
    private long reserve;
    private long started;
    private long allowance;
    private boolean inUse;
    private Thread serverThread;

    RecipeThreadFillBudget(LongSupplier nanoTime) {
        this.nanoTime = nanoTime;
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.START) return;
        serverThread = Thread.currentThread();
        tick++;
        long unspent = remaining;
        long limit = GregTechConfig.recipeThreadFillBudgetMicros * 1000L;
        // Smooth delivery cost separately. Existing work must always settle, even when launch time is exhausted.
        reserve = Math.min(limit / 3, (3 * reserve + Math.min(delivery, limit)) / 4);
        delivery = 0;
        remaining = limit - reserve;
        int previousRequests = requestCount;
        requestCount = 0;
        // A controller that unloaded or stopped ticking cannot hold up the queue.
        if (!waiting.isEmpty()) {
            var iterator = waiting.iterator();
            while (iterator.hasNext()) {
                if (tick - iterator.next().lastRequest <= 1) break;
                iterator.remove();
            }
        }
        // Keep spreading the budget while less than one controller's share went unused.
        boolean tight = previousRequests > 1
            && (unspent <= 0 || spreadAcross > 0 && unspent < remaining / previousRequests);
        int pending = waiting.size();
        // A light controller that ticks last cannot hand its unused share back to a busy one that already ticked.
        // Estimate the light requests' cost for this tick only. Waiting controllers always take precedence.
        boolean reclaim = pending == 0 && shortRequests > 0 && shortRequests < previousRequests;
        reclaimLimit = reclaim ? Math.max(0, remaining - shortRequestTime) / (previousRequests - shortRequests) : 0;
        shortRequests = 0;
        shortRequestTime = 0;
        spreadAcross = pending <= previousRequests / 2 && (pending > 0 || tight || reclaim) ? previousRequests : 0;
        share = pending > 0 ? Math.max(1L, remaining / Math.max(1, previousRequests)) : remaining;
    }

    public void recordDelivery(long elapsed) {
        if (Thread.currentThread() == serverThread) delivery += elapsed;
    }

    public boolean acquire(Ticket ticket) {
        boolean firstRequest = ticket.lastRequest != tick;
        if (firstRequest) {
            ticket.lastRequest = tick;
            requestCount++;
        }
        if (inUse || remaining <= 0 || !hasTurn(ticket)) {
            if (waiting.add(ticket)) ticket.waitingSince = tick;
            return false;
        }
        // A missed turn permits a larger batch, always paid for from this tick's remaining time.
        int turns = waiting.remove(ticket) ? Math.min(MAX_SHARES_PER_TURN, 1 + (tick - ticket.waitingSince)) : 1;
        allowance = spreadAcross > 0 ? Math.max(1L, remaining / Math.max(1, spreadAcross - requestCount + 1))
            : Math.min(remaining, share * turns);
        attempts = spreadAcross > 0 && firstRequest ? 0 : -1;
        started = nanoTime.getAsLong();
        inUse = true;
        return true;
    }

    private boolean hasTurn(Ticket ticket) {
        if (waiting.isEmpty()) return true;
        // Controllers that arrived together may run in whichever order their worlds tick this time.
        Ticket first = waiting.iterator()
            .next();
        // At most one tick of bypass. A second miss restores strict precedence to the oldest group.
        if (spreadAcross > 0 && tick - first.waitingSince == 1) return true;
        return first == ticket || first.waitingSince == ticket.waitingSince && waiting.contains(ticket);
    }

    public boolean hasTimeLeft() {
        long elapsed = nanoTime.getAsLong() - started;
        if (attempts >= 0) attempts++;
        if (elapsed < allowance) return true;
        // Beyond the ordinary share, leave room for one more check at the observed average cost.
        return attempts > 0 && reclaimLimit > allowance
            && elapsed + elapsed / attempts < Math.min(remaining, reclaimLimit);
    }

    public void release() {
        long elapsed = nanoTime.getAsLong() - started;
        if (attempts >= 0 && elapsed < allowance) {
            shortRequests++;
            shortRequestTime += elapsed;
        }
        remaining -= elapsed;
        inUse = false;
    }

    public void cancel(Ticket ticket) {
        // GT also clears structures and reads NBT on the integrated client.
        if (Thread.currentThread() == serverThread) waiting.remove(ticket);
    }

    public void clear() {
        waiting.clear();
        spreadAcross = 0;
        requestCount = 0;
        shortRequests = 0;
        shortRequestTime = 0;
        reclaimLimit = 0;
        delivery = 0;
        reserve = 0;
        remaining = 0;
        inUse = false;
        serverThread = null;
    }

    /** Holds no world or tile reference, including while its controller is unloaded. */
    public static final class Ticket {

        private int lastRequest;
        private int waitingSince;
    }
}
