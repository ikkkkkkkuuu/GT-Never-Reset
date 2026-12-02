package com.xyp.gtneverreset.common.machine.multiblock;

import java.util.Arrays;

final class LifeGeneratorBoard {

    static final int SIZE = 25;
    static final int RADIUS = SIZE / 2;
    static final int AREA = SIZE * SIZE;
    static final int DEAD = -1;
    static final int CENTER = index(RADIUS, RADIUS);
    static final int MAX_SETTLEMENT_AGE = 100;
    static final int ENERGY_FACTOR = 1_200;

    private LifeGeneratorBoard() {}

    static int index(int x, int z) {
        return z * SIZE + x;
    }

    static boolean isSettlementCell(int cell) {
        return cell >= 0 && cell < AREA
            && cell != CENTER
            && Math.abs(cell % SIZE - RADIUS) <= 1
            && Math.abs(cell / SIZE - RADIUS) <= 1;
    }

    static void evolve(int[] previous, boolean[] blocked, int[] next, byte[] parents, byte[] oldestParents) {
        Arrays.fill(next, DEAD);
        Arrays.fill(parents, (byte) 0);
        Arrays.fill(oldestParents, (byte) 0);
        for (int z = 0; z < SIZE; z++) {
            for (int x = 0; x < SIZE; x++) {
                int cell = index(x, z);
                if (blocked[cell] || cell == CENTER) continue;
                int neighbors = 0;
                int oldest = 0;
                int parentMask = 0;
                int oldestMask = 0;
                for (int nz = Math.max(0, z - 1); nz <= Math.min(SIZE - 1, z + 1); nz++) {
                    for (int nx = Math.max(0, x - 1); nx <= Math.min(SIZE - 1, x + 1); nx++) {
                        int neighbor = index(nx, nz);
                        if (neighbor == cell || neighbor == CENTER || blocked[neighbor] || previous[neighbor] == DEAD)
                            continue;
                        neighbors++;
                        int neighborAge = previous[neighbor];
                        int offset = (nz - z + 1) * 3 + nx - x + 1;
                        int bit = 1 << (offset < 4 ? offset : offset - 1);
                        parentMask |= bit;
                        if (neighborAge > oldest) oldestMask = 0;
                        if (neighborAge >= oldest) oldestMask |= bit;
                        oldest = Math.max(oldest, neighborAge);
                    }
                }
                int age = previous[cell];
                if (age == DEAD && neighbors == 3) {
                    next[cell] = oldest;
                    parents[cell] = (byte) parentMask;
                    oldestParents[cell] = (byte) oldestMask;
                }
                if (age != DEAD && (neighbors == 2 || neighbors == 3))
                    next[cell] = age == Integer.MAX_VALUE ? age : age + 1;
            }
        }
    }

    static boolean reachesCenter(int[] cells) {
        for (int z = RADIUS - 1; z <= RADIUS + 1; z++) {
            for (int x = RADIUS - 1; x <= RADIUS + 1; x++) {
                int cell = index(x, z);
                if (cell != CENTER && cells[cell] != DEAD) return true;
            }
        }
        return false;
    }

    static int settlementAge(int[] cells) {
        int sum = 0;
        for (int z = RADIUS - 1; z <= RADIUS + 1; z++) {
            for (int x = RADIUS - 1; x <= RADIUS + 1; x++) {
                int cell = index(x, z);
                if (cell != CENTER && cells[cell] != DEAD) sum += Math.min(MAX_SETTLEMENT_AGE, cells[cell]);
            }
        }
        return sum;
    }

    static long energy(int ageSum, long voltage) {
        return (long) ageSum * ageSum * ENERGY_FACTOR * voltage;
    }
}
