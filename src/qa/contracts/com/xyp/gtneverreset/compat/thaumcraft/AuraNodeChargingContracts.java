package com.xyp.gtneverreset.compat.thaumcraft;

import java.util.Random;

import gregtech.api.enums.VoltageIndex;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;

public final class AuraNodeChargingContracts {

    private static final int LIMIT = 2_147_483_000;

    public static void main(String[] args) {
        checkChance();
        checkPoolsAndGain();
        checkLimits();
    }

    private static void checkChance() {
        AspectList current = new AspectList().add(Aspect.AIR, 70).add(Aspect.FIRE, 650);
        AspectList base = new AspectList().add(Aspect.AIR, 100).add(Aspect.FIRE, 900);
        require(AuraNodeCharging.tryCharge(current, base, VoltageIndex.HV, new Rolls(0.5, 0, 0)) == null, "HV at 50%");
        var charge = AuraNodeCharging.tryCharge(current, base, VoltageIndex.EV, new Rolls(0.5, 0, 0));
        require(
            new AuraNodeCharging.Charge(Aspect.AIR.getTag(), Aspect.AIR.getName(), 550).equals(charge),
            "report the EV charge");
        require(current.getAmount(Aspect.AIR) == 620 && base.getAmount(Aspect.AIR) == 650, "preserve deficit");

        current = new AspectList().add(Aspect.AIR, LIMIT).add(Aspect.EARTH, LIMIT);
        Rolls large = new Rolls(0.1, 0, 0, 2);
        require(AuraNodeCharging.tryCharge(current, current.copy(), VoltageIndex.UXV, large) == null && large.attempts == 0,
            "calculate chance using the full 64-bit total");
    }

    private static void checkPoolsAndGain() {
        AspectList current = new AspectList();
        AspectList base = new AspectList();
        Rolls primal = new Rolls(0.99, 0.68499, 550, 5);
        require(AuraNodeCharging.tryCharge(current, base, VoltageIndex.HV, primal) != null, "empty node");
        require(primal.poolSize == 6 && current.getAmount(Aspect.ENTROPY) == 1100, "six primals and maximum gain");
        Rolls all = new Rolls(0, 0.685, 0, 6);
        require(AuraNodeCharging.tryCharge(current, base, VoltageIndex.HV, all) != null, "compound charge");
        require(all.poolSize == Aspect.aspects.size() && base.getAmount(Aspect.VOID) == 550, "full registry");
        require(AuraNodeCharging.tryCharge(current, base, VoltageIndex.HV, new Rolls(0, 0.9, 0, 0)) != null,
            "primal from full registry");
        require(base.getAmount(Aspect.AIR) == 550, "full registry includes primals");
    }

    private static void checkLimits() {
        AspectList current = new AspectList().add(Aspect.AIR, 70);
        AspectList base = new AspectList().add(Aspect.AIR, LIMIT - 549).add(Aspect.EARTH, LIMIT - 550);
        Rolls capped = new Rolls(0, 0, 0);
        require(AuraNodeCharging.tryCharge(current, base, VoltageIndex.HV, capped) == null, "overflow rejected");
        require(capped.attempts == 20 && current.getAmount(Aspect.AIR) == 70 && base.getAmount(Aspect.AIR) == LIMIT - 549,
            "stop after 20 attempts without partial writes");
        int[] picks = new int[20];
        picks[19] = 1;
        var charge = AuraNodeCharging.tryCharge(current, base, VoltageIndex.HV, new Rolls(0, 0, 0, picks));
        require(
            new AuraNodeCharging.Charge(Aspect.EARTH.getTag(), Aspect.EARTH.getName(), 550).equals(charge),
            "report only the last retry");
        require(base.getAmount(Aspect.EARTH) == LIMIT && current.getAmount(Aspect.EARTH) == 550, "exact limit");
        current = new AspectList().add(Aspect.AIR, LIMIT - 1);
        base = new AspectList().add(Aspect.AIR, 1);
        require(AuraNodeCharging.tryCharge(current, base, VoltageIndex.HV, new Rolls(0, 0, 550)) == null,
            "guard against overflow even when current vis exceeds capacity");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static final class Rolls extends Random {

        private final double chance;
        private final double pool;
        private final int bonus;
        private final int[] picks;
        private boolean first = true;
        private int poolSize;
        private int attempts;

        private Rolls(double chance, double pool, int bonus, int... picks) {
            this.chance = chance;
            this.pool = pool;
            this.bonus = bonus;
            this.picks = picks;
        }

        @Override
        public double nextDouble() {
            if (!first) return pool;
            first = false;
            return chance;
        }

        @Override
        public int nextInt(int bound) {
            if (bound == 551) return bonus;
            poolSize = bound;
            int pick = attempts < picks.length ? picks[attempts] : 0;
            attempts++;
            require(pick < bound, "unexpected aspect pool");
            return pick;
        }
    }
}
