package com.xyp.gtneverreset.common.crafting.line;

import java.math.BigInteger;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.VoltageIndex;

/** Physical sockets have two bits each. A zero core denotes an incomplete frame. */
public record LineHardware(int core, int modules) {

    public static final int EFFICIENCY = 11, CAPACITY = 12;
    public static final LineHardware OFFLINE = new LineHardware(0, 0);

    public static int minimumCore(int index) {
        return index < 4 ? 1 : index < 8 ? 2 : 3;
    }

    public int level(int index) {
        return minimumCore(index) > core ? 0 : modules >>> (2 * index) & 3;
    }

    public int stepLimit() {
        return switch (core) {
            case 1 -> 16;
            case 2 -> 64;
            case 3 -> LinePlan.MAX_STEPS;
            default -> 0;
        };
    }

    public int runLimit() {
        int base = switch (core) {
            case 1 -> 160;
            case 2 -> 6400;
            case 3 -> 128000;
            default -> 0;
        };
        return base * switch (level(CAPACITY)) {
            case 1 -> 4;
            case 2 -> 10;
            default -> 1;
        };
    }

    public int threads() {
        return switch (core) {
            case 1 -> 1;
            case 2 -> 4;
            case 3 -> 16;
            default -> 0;
        };
    }

    public long voltage() {
        return switch (core) {
            case 1 -> GTValues.V[VoltageIndex.IV];
            case 2 -> GTValues.V[VoltageIndex.ZPM];
            case 3 -> GTValues.V[VoltageIndex.MAX];
            default -> 0;
        };
    }

    public int missing(LinePlan plan) {
        for (int i = 0; i < LineRecipe.GROUPS.size(); i++) if (level(i) < plan.required(i)) return i;
        return -1;
    }

    public boolean accepts(LinePlan plan) {
        return plan != null && plan.executable()
            && plan.steps.size() <= stepLimit()
            && plan.runs <= runLimit()
            && plan.peak <= voltage()
            && missing(plan) < 0;
    }

    public Rate rate(LinePlan plan, long supply) {
        if (!accepts(plan) || supply < plan.peak) return null;
        long eut = plan.peak;
        BigInteger divisor = BigInteger.valueOf(eut * 10);
        BigInteger ticks = plan.energy.multiply(BigInteger.valueOf(10 - level(EFFICIENCY)))
            .add(divisor)
            .subtract(BigInteger.ONE)
            .divide(divisor);
        int reduction = core == 3 ? 4 : 2;
        while (core >= 2 && eut <= Math.min(supply, voltage()) / 4 && ticks.compareTo(BigInteger.ONE) > 0) {
            eut *= 4;
            ticks = ticks.add(BigInteger.valueOf(reduction - 1))
                .divide(BigInteger.valueOf(reduction));
        }
        if (ticks.bitLength() > 31) return null;
        return new Rate(eut, ticks.intValueExact());
    }

    public record Rate(long eut, int ticks) {}
}
