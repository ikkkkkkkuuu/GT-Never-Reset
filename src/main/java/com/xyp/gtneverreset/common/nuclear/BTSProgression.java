package com.xyp.gtneverreset.common.nuclear;

import net.minecraft.nbt.NBTTagCompound;

/** The per-controller nuclear campaign record, persisted with the machine and its dropped item. */
public final class BTSProgression {

    public static final int SCHEMA = 1;
    private static final String KEY_VERSION = "btsProgVersion";
    public static final String KEY_NODES = "btsProgNodes";

    private final long[] counters = new long[BTSMilestone.values().length];
    private long nodes;

    public long get(BTSMilestone line) {
        return counters[line.ordinal()];
    }

    public void set(BTSMilestone line, long value) {
        counters[line.ordinal()] = Math.max(0L, value);
    }

    /** Saturates at {@link Long#MAX_VALUE}. */
    public void add(BTSMilestone line, long delta) {
        if (delta <= 0) return;
        final long now = counters[line.ordinal()];
        counters[line.ordinal()] = now > Long.MAX_VALUE - delta ? Long.MAX_VALUE : now + delta;
    }

    /** Returns a defensive copy in {@link BTSMilestone} order. */
    public long[] snapshot() {
        return counters.clone();
    }

    public boolean isEmpty() {
        if (nodes != 0L) return false;
        for (final long counter : counters) {
            if (counter > 0L) return false;
        }
        return true;
    }

    public static long counterOf(long[] snapshot, BTSMilestone line) {
        if (snapshot == null || line.ordinal() >= snapshot.length) return 0L;
        return Math.max(0L, snapshot[line.ordinal()]);
    }

    public int tier(BTSMilestone line) {
        return line.tierOf(get(line));
    }

    public static int tier(long[] snapshot, BTSMilestone line) {
        return line.tierOf(counterOf(snapshot, line));
    }

    /** Multiplies the four milestone factors in order, rounding at each step. */
    public static int outputMilli(long[] snapshot) {
        long milli = 1000L;
        for (final BTSMilestone line : BTSMilestone.values()) {
            milli = milli * line.multiplierMilli(tier(snapshot, line)) / 1000L;
        }
        return (int) Math.max(1000L, Math.min(Integer.MAX_VALUE, milli));
    }

    public int outputMilli() {
        return outputMilli(counters);
    }

    public static int pointsEarned(long[] snapshot) {
        int points = 0;
        for (final BTSMilestone line : BTSMilestone.values()) {
            points += BTSMilestone.points(tier(snapshot, line));
        }
        return points;
    }

    public int pointsEarned() {
        return pointsEarned(counters);
    }

    public long nodes() {
        return nodes;
    }

    public boolean owns(BTSUpgrade node) {
        return BTSUpgrade.owns(nodes, node);
    }

    public int pointsSpent() {
        return BTSUpgrade.pointsSpent(nodes);
    }

    /** Saved purchases remain valid if earned points later fall below the amount spent. */
    public int pointsAvailable() {
        return pointsEarned() - pointsSpent();
    }

    public boolean canBuy(BTSUpgrade node) {
        if (node == null || owns(node)) return false;
        if (!BTSUpgrade.prerequisitesMet(nodes, node)) return false;
        if (!BTSUpgrade.gateMet(counters, node)) return false;
        return pointsAvailable() >= node.cost();
    }

    public boolean buy(BTSUpgrade node) {
        if (!canBuy(node)) return false;
        nodes |= node.bit();
        return true;
    }

    /** Rejects a refund if a purchased upgrade still depends on this node. */
    public boolean canRefund(BTSUpgrade node) {
        if (node == null || !owns(node)) return false;
        final long without = nodes & ~node.bit();
        for (final BTSUpgrade dependent : node.dependents()) {
            if (!BTSUpgrade.owns(without, dependent)) continue;
            if (!BTSUpgrade.prerequisitesMet(without, dependent)) return false;
        }
        return true;
    }

    public boolean refund(BTSUpgrade node) {
        if (!canRefund(node)) return false;
        nodes &= ~node.bit();
        return true;
    }

    public static int upgradeMilli(long nodeMask) {
        return Math.max(1000, BTSUpgrade.channel(nodeMask, BTSChannel.OUTPUT));
    }

    public int upgradeMilli() {
        return upgradeMilli(nodes);
    }

    public static int maxThrottle(long[] snapshot, long nodeMask, int base) {
        final int t = tier(snapshot, BTSMilestone.BURNUP);
        final int milestone = base + (t >= 7 ? 6 : t >= 6 ? 4 : t >= 5 ? 2 : 0);
        return milestone + BTSUpgrade.channel(nodeMask, BTSChannel.THROTTLE);
    }

    public int maxThrottle(int base) {
        return maxThrottle(counters, nodes, base);
    }

    public static int condensateStages(long[] snapshot, long nodeMask) {
        final int t = tier(snapshot, BTSMilestone.UPTIME);
        return (t >= 7 ? 2 : t >= 5 ? 1 : 0) + BTSUpgrade.channel(nodeMask, BTSChannel.CONDENSATE);
    }

    public int condensateStages() {
        return condensateStages(counters, nodes);
    }

    public static int steamBufferSlugs(long[] snapshot, long nodeMask, int base) {
        final int milestone = tier(snapshot, BTSMilestone.UPTIME) >= 6 ? base * 8 / 5 : base;
        return Math.max(base, milestone * BTSUpgrade.channel(nodeMask, BTSChannel.BUFFER) / 1000);
    }

    public int steamBufferSlugs(int base) {
        return steamBufferSlugs(counters, nodes, base);
    }

    public static int redlineRpm(long[] snapshot, long nodeMask, int base) {
        final int t = tier(snapshot, BTSMilestone.TURBINE);
        final int milestone = t >= 6 ? base * 5 / 4 : t >= 5 ? base * 9 / 8 : base;
        return Math.max(base, milestone * BTSUpgrade.channel(nodeMask, BTSChannel.REDLINE) / 1000);
    }

    public int redlineRpm(int base) {
        return redlineRpm(counters, nodes, base);
    }

    public static int rpmGainMilli(long[] snapshot, long nodeMask) {
        final int t = tier(snapshot, BTSMilestone.TURBINE);
        final int milestone = t >= 6 ? 1250 : t >= 5 ? 1125 : 1000;
        return Math.max(1000, milestone * BTSUpgrade.channel(nodeMask, BTSChannel.RPM_GAIN) / 1000);
    }

    public int rpmGainMilli() {
        return rpmGainMilli(counters, nodes);
    }

    public static int rotorWearDivisor(long[] snapshot, long nodeMask, int base) {
        final int milestone = tier(snapshot, BTSMilestone.TURBINE) >= 7 ? base * 2 : base;
        return Math.max(base, milestone * BTSUpgrade.channel(nodeMask, BTSChannel.ROTOR_WEAR) / 1000);
    }

    public int rotorWearDivisor(int base) {
        return rotorWearDivisor(counters, nodes, base);
    }

    public static int derrickTantalumEvery(long[] snapshot, long nodeMask, int base) {
        final int milestone = tier(snapshot, BTSMilestone.REPROCESSING) >= 5 ? base - 1 : base;
        return Math.max(1, milestone - BTSUpgrade.channel(nodeMask, BTSChannel.TANTALUM));
    }

    public int derrickTantalumEvery(int base) {
        return derrickTantalumEvery(counters, nodes, base);
    }

    public static int moduleCycleTicks(long[] snapshot, long nodeMask, int base) {
        final int milestone = tier(snapshot, BTSMilestone.REPROCESSING) >= 6 ? base * 4 / 5 : base;
        return Math.max(1, milestone * 1000 / Math.max(1000, BTSUpgrade.channel(nodeMask, BTSChannel.MODULE_SPEED)));
    }

    public int moduleCycleTicks(int base) {
        return moduleCycleTicks(counters, nodes, base);
    }

    public static int annexPellets(long[] snapshot, long nodeMask, int base) {
        final int milestone = tier(snapshot, BTSMilestone.REPROCESSING) >= 7 ? base * 6 / 5 : base;
        return Math.max(base, milestone * BTSUpgrade.channel(nodeMask, BTSChannel.ANNEX_BATCH) / 1000);
    }

    public int annexPellets(int base) {
        return annexPellets(counters, nodes, base);
    }

    /** Use {@code force = false} for an optional item tag so unused controllers still stack. */
    public void writeTo(NBTTagCompound nbt, boolean force) {
        if (!force && isEmpty()) return;
        nbt.setInteger(KEY_VERSION, SCHEMA);
        for (final BTSMilestone line : BTSMilestone.values()) {
            nbt.setLong(line.nbtKey(), get(line));
        }
        if (nodes != 0L) {
            final NBTTagCompound nodeTag = new NBTTagCompound();
            for (final BTSUpgrade node : BTSUpgrade.VALUES) {
                if (owns(node)) nodeTag.setBoolean(node.name(), true);
            }
            nbt.setTag(KEY_NODES, nodeTag);
        }
    }

    /** Restores purchased nodes by their stable enum names and prunes orphaned nodes. */
    public void readFrom(NBTTagCompound nbt) {
        for (final BTSMilestone line : BTSMilestone.values()) {
            set(line, nbt.getLong(line.nbtKey()));
        }
        long mask = 0L;
        final NBTTagCompound nodeTag = nbt.getCompoundTag(KEY_NODES);
        for (final BTSUpgrade node : BTSUpgrade.VALUES) {
            if (nodeTag.getBoolean(node.name())) mask |= node.bit();
        }
        nodes = BTSUpgrade.prune(mask);
    }

    public static int schemaOf(NBTTagCompound nbt) {
        return nbt.getInteger(KEY_VERSION);
    }
}
