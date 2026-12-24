package com.xyp.gtneverreset.common.crafting.line;

import java.math.BigInteger;

import gregtech.api.util.OverclockCalculator;

/** Physical sockets have two bits each. A zero core denotes an incomplete frame. */
public record LineHardware(int core, int modules) {

    public static final int EFFICIENCY = 11, CAPACITY = 12, POWER = 13;
    public static final LineHardware OFFLINE = new LineHardware(0, 0);

    public static int minimumCore(int index) {
        return index < 4 ? 1 : index < 8 ? 2 : 3;
    }

    public static LineHardware withCapacity(int level) {
        return new LineHardware(3, level << (2 * CAPACITY));
    }

    public int level(int index) {
        return minimumCore(index) > core ? 0 : modules >>> (2 * index) & 3;
    }

    public int stepLimit() {
        return switch (core) {
            case 1 -> 16;
            case 2 -> 64;
            case 3 -> level(CAPACITY) == 2 ? LinePlan.MAX_STEPS : 128;
            default -> 0;
        };
    }

    public int runLimit() {
        return switch (core) {
            case 1 -> 160;
            case 2 -> 6400;
            case 3 -> switch (level(CAPACITY)) {
                    case 1 -> 1_280_000;
                    case 2 -> LinePlan.MAX_RUNS;
                    default -> 128_000;
                };
            default -> 0;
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
        return core > 0 ? Long.MAX_VALUE : 0;
    }

    public int missing(LinePlan plan) {
        for (int i = 0; i < LineRecipe.GROUPS.size(); i++) if (level(i) < plan.required(i)) return i;
        return -1;
    }

    public boolean accepts(LinePlan plan) {
        return plan != null && plan.executable()
            && plan.steps.size() <= stepLimit()
            && plan.runs <= runLimit()
            && core >= plan.minimumCore
            && missing(plan) < 0;
    }

    public boolean wireless() {
        return level(POWER) == 2;
    }

    /** Round only once per batch, including batches larger than a long EU value. */
    public BigInteger wirelessCost(LinePlan plan) {
        int efficiency = level(EFFICIENCY);
        return efficiency == 0 ? plan.energy
            : plan.energy.multiply(BigInteger.valueOf(10 - efficiency))
                .add(BigInteger.valueOf(9))
                .divide(BigInteger.TEN);
    }

    public Rate rate(LinePlan plan, long supply) {
        if (!accepts(plan) || !wireless() && supply < plan.peak) return null;
        if (wireless()) return new Rate(0, wirelessTicks(plan.workTicks));
        if (plan.workTicks >= Integer.MAX_VALUE - 1) return null;
        long eut = plan.peak;
        int ticks = (int) plan.workTicks;
        if (core >= 2) {
            var calculator = new OverclockCalculator().setRecipeEUt(eut)
                .setDuration(ticks)
                .setEUt(supply);
            if (core == 3) calculator.enablePerfectOC();
            calculator.calculate();
            eut = calculator.getConsumption();
            ticks = calculator.getDuration();
        }
        if (eut < 1 || ticks < 1 || eut > supply) return null;
        // Round the savings down so that a one-EU recipe always costs at least one EU.
        int discount = level(EFFICIENCY);
        long savings = (eut / 10) * discount + (eut % 10) * discount / 10;
        return new Rate(eut - savings, ticks);
    }

    private static int wirelessTicks(long ticks) {
        // Even MAX_STEPS * 5000 * Integer.MAX_VALUE ticks fits below 4096^5. Avoid rounding at exact fifth powers.
        int low = 10, high = 4096;
        while (low + 1 < high) {
            long mid = (low + high) / 2;
            if (mid * mid * mid * mid * mid <= ticks) low = (int) mid;
            else high = (int) mid;
        }
        return low;
    }

    public record Rate(long eut, int ticks) {}
}
