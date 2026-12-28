package com.xyp.gtneverreset.common.me.stockio;

/** Shared periodic scan schedule for stocking buses and hatches. */
public final class StockingRefresh {

    private StockingRefresh() {}

    public static boolean isDue(long timer, int interval, int x, int y, int z) {
        if (interval == 1) return true;
        // Keep neighboring ports staggered. Also shift each interval-wide group so a row spaced
        // exactly one refresh period apart does not scan the entire network on the same tick.
        long phase = 73L * x + 151L * z + 199L * y;
        phase += (long) Math.floorDiv(x, interval) + Math.floorDiv(y, interval) + Math.floorDiv(z, interval);
        return Math.floorMod(timer + phase, interval) == 0;
    }
}
