package com.xyp.gtneverreset.common.machine.multiblock;

import static com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorBoard.AREA;
import static com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorBoard.DEAD;
import static com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorBoard.RADIUS;
import static com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorBoard.SIZE;
import static com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorBoard.index;

import java.util.Arrays;

public final class LifeGeneratorBoardContracts {

    public static void main(String[] args) {
        checkSimultaneousEvolution();
        checkObstaclesAndBoardEdges();
        checkSettlement();
        checkGlider();
        System.out.println("Dandelifeon Generator board contracts passed");
    }

    private static void checkSimultaneousEvolution() {
        int[] previous = emptyBoard();
        int[] next = new int[AREA];
        previous[index(3, 4)] = 0;
        previous[index(4, 4)] = 10;
        previous[index(5, 4)] = 15;
        LifeGeneratorBoard.evolve(previous, new boolean[AREA], next);

        requireEquals(0, previous[index(3, 4)], "Evolution must preserve the previous generation");
        requireEquals(DEAD, next[index(3, 4)], "An end of the blinker must die");
        requireEquals(DEAD, next[index(5, 4)], "The opposite end must die in the same generation");
        requireEquals(11, next[index(4, 4)], "The surviving cell must age by one");
        requireEquals(15, next[index(4, 3)], "Birth must inherit the oldest parent's previous age");
        requireEquals(15, next[index(4, 5)], "Both births must use the same generation snapshot");
        requireEquals(DEAD, next[index(0, 0)], "The destination board must be fully initialized");
    }

    private static void checkObstaclesAndBoardEdges() {
        int[] previous = emptyBoard();
        int[] next = new int[AREA];
        boolean[] blocked = new boolean[AREA];
        previous[index(0, 0)] = 0;
        previous[index(1, 0)] = 0;
        previous[index(0, 1)] = 0;
        previous[index(0, SIZE - 1)] = 0;
        blocked[index(1, 1)] = true;
        previous[index(RADIUS - 1, RADIUS - 1)] = 5;
        previous[index(RADIUS, RADIUS - 1)] = 5;
        previous[index(RADIUS - 1, RADIUS)] = 5;
        LifeGeneratorBoard.evolve(previous, blocked, next);

        requireEquals(1, next[index(0, 0)], "Age zero is a live cell and counts as a neighbor");
        requireEquals(DEAD, next[index(1, 1)], "An obstacle must prevent birth");
        requireEquals(DEAD, next[index(RADIUS, RADIUS)], "The controller must prevent birth at the center");
        requireEquals(DEAD, next[index(SIZE - 1, 0)], "The board edge must not wrap");
        previous[index(1, 0)] = 50;
        blocked[index(1, 0)] = true;
        LifeGeneratorBoard.evolve(previous, blocked, next);
        requireEquals(DEAD, next[index(1, 0)], "An occupied obstacle must suppress a stale cell");
        requireEquals(DEAD, next[index(0, 0)], "A stale cell on an obstacle must not count as a neighbor");
    }

    private static void checkSettlement() {
        int[] board = emptyBoard();
        int settlementCells = 0;
        for (int cell = 0; cell < AREA; cell++) {
            if (LifeGeneratorBoard.isSettlementCell(cell)) settlementCells++;
        }
        requireEquals(8, settlementCells, "The settlement ring must have eight cells");
        if (LifeGeneratorBoard.isSettlementCell(index(RADIUS, RADIUS)))
            throw new AssertionError("The controller must be excluded from the settlement ring");
        board[index(RADIUS, RADIUS)] = 100;
        board[index(RADIUS, RADIUS + 2)] = 100;
        if (LifeGeneratorBoard.reachesCenter(board)) throw new AssertionError("Only the eight neighboring cells hit");
        board[index(RADIUS - 1, RADIUS - 1)] = 0;
        if (!LifeGeneratorBoard.reachesCenter(board)) throw new AssertionError("Age zero still ends the round");
        requireEquals(0, LifeGeneratorBoard.settlementAge(board), "Newborn, controller and distant ages score zero");
        board[index(RADIUS - 1, RADIUS)] = 100;
        board[index(RADIUS + 1, RADIUS + 1)] = 110;
        board[index(RADIUS + 1, RADIUS)] = 25;
        requireEquals(225, LifeGeneratorBoard.settlementAge(board), "Settlement caps each cell's age separately");
        requireEquals(0, LifeGeneratorBoard.energy(0, 32), "An age-zero settlement must produce no EU");
        requireEquals(62_208_000, LifeGeneratorBoard.energy(36, 40), "EU must square the sum before multiplying");
        requireEquals(
            1_649_267_435_520_000_000L,
            LifeGeneratorBoard.energy(800, Integer.MAX_VALUE - 7L),
            "A maximum-tier settlement must retain its full width");
    }

    private static void checkGlider() {
        int[] previous = emptyBoard();
        int[] next = new int[AREA];
        boolean[] blocked = new boolean[AREA];
        previous[index(1, 0)] = 0;
        previous[index(2, 1)] = 0;
        previous[index(0, 2)] = 0;
        previous[index(1, 2)] = 0;
        previous[index(2, 2)] = 0;
        for (int generation = 1; generation <= 36; generation++) {
            LifeGeneratorBoard.evolve(previous, blocked, next);
            int[] swap = previous;
            previous = next;
            next = swap;
            if (LifeGeneratorBoard.reachesCenter(previous) && generation != 36)
                throw new AssertionError("The glider hit too early on generation " + generation);
        }
        requireEquals(27, LifeGeneratorBoard.settlementAge(previous), "The glider must hit on generation 36");
        requireEquals(27, previous[index(11, 11)], "The glider must hit from the northwest");
    }

    private static int[] emptyBoard() {
        int[] board = new int[AREA];
        Arrays.fill(board, DEAD);
        return board;
    }

    private static void requireEquals(long expected, long actual, String message) {
        if (expected != actual) throw new AssertionError(message + ": expected " + expected + ", got " + actual);
    }
}
