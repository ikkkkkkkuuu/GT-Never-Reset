package com.xyp.gtneverreset.common.machine.multiblock;

import static com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorBoard.AREA;
import static com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorBoard.DEAD;
import static com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorBoard.RADIUS;
import static com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorBoard.SIZE;
import static com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorBoard.index;

import java.io.IOException;
import java.util.Arrays;

import net.minecraft.network.PacketBuffer;

import io.netty.buffer.Unpooled;

public final class LifeGeneratorBoardContracts {

    public static void main(String[] args) throws IOException {
        checkSimultaneousEvolution();
        checkObstaclesAndBoardEdges();
        checkSettlement();
        checkGlider();
        checkLineageHistory();
        checkExactDisplayAges();
        System.out.println("Dandelifeon Generator board contracts passed");
    }

    private static void checkSimultaneousEvolution() {
        int[] previous = emptyBoard();
        int[] next = new int[AREA];
        byte[] parents = new byte[AREA];
        byte[] oldest = new byte[AREA];
        previous[index(3, 4)] = 0;
        previous[index(4, 4)] = 10;
        previous[index(5, 4)] = 15;
        LifeGeneratorBoard.evolve(previous, new boolean[AREA], next, parents, oldest);

        requireEquals(0, previous[index(3, 4)], "Evolution must preserve the previous generation");
        requireEquals(DEAD, next[index(3, 4)], "An end of the blinker must die");
        requireEquals(DEAD, next[index(5, 4)], "The opposite end must die in the same generation");
        requireEquals(11, next[index(4, 4)], "The surviving cell must age by one");
        requireEquals(15, next[index(4, 3)], "Birth must inherit the oldest parent's previous age");
        requireEquals(15, next[index(4, 5)], "Both births must use the same generation snapshot");
        requireEquals(DEAD, next[index(0, 0)], "The destination board must be fully initialized");
        requireEquals(0b1110_0000, Byte.toUnsignedInt(parents[index(4, 3)]), "A newborn shows all three parents");
        requireEquals(0b1000_0000, Byte.toUnsignedInt(oldest[index(4, 3)]), "The oldest parent supplies the age");
        requireEquals(0, parents[index(4, 4)], "Surviving cells are not births");

        previous[index(4, 4)] = 15;
        LifeGeneratorBoard.evolve(previous, new boolean[AREA], next, parents, oldest);
        requireEquals(0b1100_0000, Byte.toUnsignedInt(oldest[index(4, 3)]), "Oldest ties preserve both sources");
    }

    private static void checkObstaclesAndBoardEdges() {
        int[] previous = emptyBoard();
        int[] next = new int[AREA];
        boolean[] blocked = new boolean[AREA];
        byte[] parents = new byte[AREA];
        byte[] oldest = new byte[AREA];
        previous[index(0, 0)] = 0;
        previous[index(1, 0)] = 0;
        previous[index(0, 1)] = 0;
        previous[index(0, SIZE - 1)] = 0;
        blocked[index(1, 1)] = true;
        previous[index(RADIUS - 1, RADIUS - 1)] = 5;
        previous[index(RADIUS, RADIUS - 1)] = 5;
        previous[index(RADIUS - 1, RADIUS)] = 5;
        LifeGeneratorBoard.evolve(previous, blocked, next, parents, oldest);

        requireEquals(1, next[index(0, 0)], "Age zero is a live cell and counts as a neighbor");
        requireEquals(DEAD, next[index(1, 1)], "An obstacle must prevent birth");
        requireEquals(0, parents[index(1, 1)], "Obstacles do not create lineage links");
        requireEquals(DEAD, next[index(RADIUS, RADIUS)], "The controller must prevent birth at the center");
        requireEquals(DEAD, next[index(SIZE - 1, 0)], "The board edge must not wrap");
        previous[index(1, 0)] = 50;
        blocked[index(1, 0)] = true;
        LifeGeneratorBoard.evolve(previous, blocked, next, parents, oldest);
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
        byte[] parents = new byte[AREA];
        byte[] oldest = new byte[AREA];
        previous[index(1, 0)] = 0;
        previous[index(2, 1)] = 0;
        previous[index(0, 2)] = 0;
        previous[index(1, 2)] = 0;
        previous[index(2, 2)] = 0;
        for (int generation = 1; generation <= 36; generation++) {
            LifeGeneratorBoard.evolve(previous, blocked, next, parents, oldest);
            int[] swap = previous;
            previous = next;
            next = swap;
            if (LifeGeneratorBoard.reachesCenter(previous) && generation != 36)
                throw new AssertionError("The glider hit too early on generation " + generation);
        }
        requireEquals(27, LifeGeneratorBoard.settlementAge(previous), "The glider must hit on generation 36");
        requireEquals(27, previous[index(11, 11)], "The glider must hit from the northwest");
    }

    private static void checkLineageHistory() {
        int child = index(4, 3);
        LifeGeneratorLineage history = LifeGeneratorLineage.EMPTY;
        for (int generation = 0; generation <= 9; generation++) {
            byte[] cells = new byte[AREA];
            byte[] parents = new byte[AREA];
            byte[] oldest = new byte[AREA];
            cells[child] = (byte) (generation + 1);
            parents[child] = 0b0111;
            oldest[child] = 0b0010;
            history = history.append(new LifeGeneratorFrame(generation, cells, parents, oldest));
        }
        requireEquals(LifeGeneratorLineage.MAX_FRAMES, history.frames().size(), "Only the recent frames are retained");
        requireEquals(4, history.frames().get(0).generation(), "Old generations are removed first");

        LifeGeneratorLineage restored = LifeGeneratorLineage.read(history.write());
        requireEquals(history.frames().size(), restored.frames().size(), "The same history window must reload");
        requireEquals(9, restored.lastFrame().generation(), "The latest stored generation is retained");
        requireEquals(10, restored.lastFrame().cells()[child], "Cell age survived serialization");
        requireEquals(0b0111, restored.lastFrame().parents()[child], "All birth links survived serialization");
        requireEquals(0b0010, restored.lastFrame().oldest()[child], "The age source survived serialization");

        var later = history.append(new LifeGeneratorFrame(15, new byte[AREA], new byte[AREA], new byte[AREA]));
        requireEquals(1, later.frames().size(), "A generation gap cannot create a bridge between unrelated frames");
    }

    private static void checkExactDisplayAges() throws IOException {
        int atCap = index(4, 3), aboveCap = index(5, 3), oldest = index(6, 3);
        int[] ages = emptyBoard();
        ages[atCap] = 100;
        ages[aboveCap] = 137;
        ages[oldest] = Integer.MAX_VALUE;
        LifeGeneratorFrame frame = LifeGeneratorFrame.live(3, ages);
        requireEquals(100, frame.age(atCap), "The age at the settlement cap remains exact");
        requireEquals(137, frame.age(aboveCap), "Display age must exceed the settlement cap");
        requireEquals(DEAD, frame.age(index(0, 0)), "Empty cells must not display an age");
        LifeGeneratorFrame legacy = new LifeGeneratorFrame(3, frame.cells(), frame.parents(), frame.oldest());
        if (!legacy.isAgeCapped(atCap) || frame.isAgeCapped(atCap))
            throw new AssertionError("Only snapshots missing true ages may display 100+");

        LifeGeneratorLineage history = LifeGeneratorLineage.EMPTY.append(frame);
        LifeGeneratorFrame saved = LifeGeneratorLineage.read(history.write()).lastFrame();
        requireEquals(137, saved.age(aboveCap), "Lineage NBT must retain the true age");

        PacketBuffer buffer = new PacketBuffer(Unpooled.buffer());
        try {
            frame.writeExtendedAges(buffer);
            LifeGeneratorFrame client = new LifeGeneratorFrame(
                frame.generation(), frame.cells(), frame.parents(), frame.oldest(),
                LifeGeneratorFrame.readExtendedAges(buffer, frame.cells()));
            requireEquals(100, client.age(atCap), "The client preserves the boundary without rounding");
            requireEquals(137, client.age(aboveCap), "The lineage payload sends the true age");
            requireEquals(Integer.MAX_VALUE, client.age(oldest), "Maximum age must survive transport");
            requireEquals(0, buffer.readableBytes(), "The lineage payload must read only its own bytes");
        } finally {
            buffer.release();
        }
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
