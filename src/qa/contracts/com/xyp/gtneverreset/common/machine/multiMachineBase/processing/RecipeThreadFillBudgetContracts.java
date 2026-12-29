package com.xyp.gtneverreset.common.machine.multiMachineBase.processing;

import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadFillBudget.Ticket;
import com.xyp.gtneverreset.config.GregTechConfig;

import cpw.mods.fml.common.gameevent.TickEvent;

/** Exercises the real queue with a deterministic clock. Each unit of work is one indivisible GT input transaction. */
public final class RecipeThreadFillBudgetContracts {

    private long now;
    private final RecipeThreadFillBudget budget = new RecipeThreadFillBudget(() -> now);

    public static void main(String[] args) {
        require(GregTechConfig.recipeThreadFillBudgetMicros == 1_000, "default budget must remain one millisecond");
        new RecipeThreadFillBudgetContracts().checkDeliveryReserve();
        new RecipeThreadFillBudgetContracts().checkWaitingTurns();
        new RecipeThreadFillBudgetContracts().checkCancellation();
        new RecipeThreadFillBudgetContracts().checkRepeatedRequests();
        new RecipeThreadFillBudgetContracts().checkDistribution();
        System.out.println("Recipe thread launch budget contracts passed");
    }

    private void checkDeliveryReserve() {
        var ticket = new Ticket();
        beginTick();
        require(fill(ticket, 100, 10) == 10, "uncontended machine lost launch time");
        require(!budget.acquire(ticket), "spent the same tick twice");
        budget.recordDelivery(800_000L);
        beginTick();
        require(fill(ticket, 100, 10) == 8, "reserve did not follow recent output cost");
        for (int i = 0; i < 10; i++) {
            budget.recordDelivery(5_000_000L);
            beginTick();
            require(fill(ticket, 100, 10) == 7, "delivery suppressed more than one third of starts");
        }
        budget.clear();
        require(!budget.acquire(ticket), "server shutdown retained a budget");
        beginTick();
        require(fill(ticket, 100, 10) == 10, "previous world retained delivery history");
    }

    private void checkWaitingTurns() {
        var first = new Ticket();
        var second = new Ticket();
        var third = new Ticket();
        beginTick();
        require(budget.acquire(first), "first request denied");
        require(!budget.acquire(second), "nested launch admitted");
        now += 1_200_000L;
        budget.release();
        require(!budget.acquire(third), "launch admitted after a transaction overran the budget");
        beginTick();
        require(fill(third, 100, 1) == 1, "same-age tickets depend on dimension order");
        require(fill(second, 100, 1) == 1, "another same-age ticket was lost");
        require(fill(first, 1_100, 1) == 1 && !budget.acquire(second), "failed to retain a late request");
        beginTick();
        require(fill(first, 1_100, 1) == 1 && !budget.acquire(second), "missed turn did not carry over");
        beginTick();
        require(!budget.acquire(first), "an older request was bypassed twice");
        require(fill(second, 100, 1) == 1, "oldest request was not admitted");
    }

    private void checkCancellation() {
        var active = new Ticket();
        var unloaded = new Ticket();
        var stopped = new Ticket();
        beginTick();
        require(fill(active, 1_500, 1) == 1, "first atomic launch was split");
        require(!budget.acquire(unloaded) && !budget.acquire(stopped), "expected two waiting controllers");
        budget.cancel(stopped);
        beginTick();
        beginTick();
        require(fill(active, 100, 10) == 10, "stopped or unloaded controllers held the queue");
    }

    private void checkRepeatedRequests() {
        var accelerated = new Ticket();
        var ordinary = new Ticket();
        beginTick();
        for (int i = 0; i < 10; i++) {
            require(fill(accelerated, 10, 1) == 1, "uncontended follow-up launch was denied");
        }
        require(fill(ordinary, 10, 100) == 90, "a repeated launch escaped the shared limit");
        budget.onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.END));
        require(!budget.acquire(accelerated), "end of tick granted a second budget");
        beginTick();
        require(fill(ordinary, 10, 100) == 50, "repeated requests counted as separate controllers");
        require(fill(accelerated, 10, 100) == 50, "returning controller lost its share");
    }

    private void checkDistribution() {
        var heavy = new Ticket();
        var other = new Ticket();
        int a = 0, b = 0;
        for (int tick = 0; tick < 100; tick++) {
            beginTick();
            a += fill(heavy, 30, 32);
            b += fill(other, 30, 32);
        }
        require(Math.abs(a - b) <= 32, "fixed order monopolized the launch time");
        int busy = 0, light = 0;
        for (int tick = 0; tick < 100; tick++) {
            beginTick();
            busy += fill(heavy, 10, 100);
            light += fill(other, 10, 1);
        }
        require(
            busy >= 9_000 && light >= 98,
            "unused time was stranded or a small order was starved: " + busy + "/" + light);

        // When demand rises, the estimate from the previous tick must stop favoring the earlier controller.
        a = b = 0;
        for (int tick = 0; tick < 100; tick++) {
            beginTick();
            a += fill(heavy, 10, 100);
            b += fill(other, 10, 100);
        }
        require(a + b == 10_000 && Math.abs(a - b) <= 100, "load change did not restore equal turns");
    }

    private void beginTick() {
        budget.onServerTick(new TickEvent.ServerTickEvent(TickEvent.Phase.START));
    }

    private int fill(Ticket ticket, int micros, int limit) {
        if (!budget.acquire(ticket)) return 0;
        int jobs = 0;
        do {
            now += 1_000L * micros;
            jobs++;
        } while (jobs < limit && budget.hasTimeLeft());
        budget.release();
        return jobs;
    }

    private static void require(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }
}
