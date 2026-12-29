package com.xyp.gtneverreset.common.me.vault;

import java.math.BigInteger;

/**
 * Tracks the shared item/fluid byte cost without walking the vault on each AE simulation.
 * Keeps the unclamped total so extracting from an over-capacity legacy save cannot create false free space.
 */
public final class VaultStorageUsage {

    private final long capacity;
    private final int bytesPerType;
    private long usedBytes;
    private BigInteger overflowTotal;

    public VaultStorageUsage(long capacity, int bytesPerType) {
        this.capacity = capacity;
        this.bytesPerType = bytesPerType;
    }

    public long usedBytes() {
        return Math.min(usedBytes, capacity);
    }

    public void clear() {
        usedBytes = 0;
        overflowTotal = null;
    }

    /** Returns the accepted quantity without changing the ledger, including space in a partially used byte. */
    public long insertableAmount(long currentAmount, long requestedAmount, int amountPerByte) {
        if (requestedAmount <= 0 || currentAmount < 0) return 0;
        long limit = Math.min(requestedAmount, Long.MAX_VALUE - currentAmount);
        long freeBytes = capacity - usedBytes();
        if (currentAmount <= 0) freeBytes -= bytesPerType;
        if (freeBytes < 0) return 0;
        long unusedAmount = currentAmount <= 0 ? 0 : (amountPerByte - currentAmount % amountPerByte) % amountPerByte;
        if (limit <= unusedAmount) return limit;
        long bytesNeeded = 1 + (limit - unusedAmount - 1) / amountPerByte;
        if (bytesNeeded <= freeBytes) return limit;
        // Here the available quantity is strictly below limit, so both operations fit in a long.
        return freeBytes * amountPerByte + unusedAmount;
    }

    /**
     * Records one committed quantity change; zero quantity releases the type overhead as well.
     * Simulation must not call this method. Loading uses a transition from zero for each merged stored type.
     *
     * @param before        previous stored quantity
     * @param after         new stored quantity
     * @param amountPerByte units fitting in one byte, for the relevant storage channel
     */
    public void update(long before, long after, int amountPerByte) {
        if (before == after) return;
        long previous = before <= 0 ? 0 : 1 + (before - 1) / amountPerByte;
        long next = after <= 0 ? 0 : 1 + (after - 1) / amountPerByte;
        adjust(next - previous);
        // Keep overhead separate so even a single type costing Long.MAX_VALUE + overhead is exact.
        if (before <= 0 && after > 0) adjust(bytesPerType);
        else if (before > 0 && after <= 0) adjust(-bytesPerType);
    }

    private void adjust(long delta) {
        if (delta == 0) return;
        if (overflowTotal == null && (delta < 0 || usedBytes <= Long.MAX_VALUE - delta)) {
            usedBytes += delta;
            return;
        }
        BigInteger total = (overflowTotal == null ? BigInteger.valueOf(usedBytes) : overflowTotal)
            .add(BigInteger.valueOf(delta));
        if (total.bitLength() > 63) {
            overflowTotal = total;
            usedBytes = Long.MAX_VALUE;
        } else {
            overflowTotal = null;
            usedBytes = total.longValue();
        }
    }
}
