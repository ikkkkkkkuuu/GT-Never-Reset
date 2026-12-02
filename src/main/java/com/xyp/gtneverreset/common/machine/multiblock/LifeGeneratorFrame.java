package com.xyp.gtneverreset.common.machine.multiblock;

import java.io.IOException;
import java.util.BitSet;

import net.minecraft.network.PacketBuffer;

import it.unimi.dsi.fastutil.ints.IntArrayList;

/**
 * One read-only display snapshot of the arena. Each array is indexed in row-major order.
 * Cells use zero for empty, -1 for obstacles, and age plus one for live cells, capped for rendering.
 * Exact ages at and above the cap are stored as sorted cell-index and age pairs.
 * Birth links use bits in NW, N, NE, W, E, SW, S, SE order. All oldest parents are included in a tie.
 */
public record LifeGeneratorFrame(int generation, byte[] cells, byte[] parents, byte[] oldest, int[] extendedAges) {

    public static final int SIZE = LifeGeneratorBoard.SIZE;
    public static final int AREA = LifeGeneratorBoard.AREA;
    private static final int AGE_CAP = LifeGeneratorBoard.MAX_SETTLEMENT_AGE;
    private static final byte[] NO_LINKS = new byte[AREA];
    private static final int[] NO_EXTENDED_AGES = new int[0];
    public static final LifeGeneratorFrame EMPTY = new LifeGeneratorFrame(-1, new byte[AREA], NO_LINKS, NO_LINKS);

    public LifeGeneratorFrame(int generation, byte[] cells, byte[] parents, byte[] oldest) {
        this(generation, cells, parents, oldest, NO_EXTENDED_AGES);
    }

    public int age(int cell) {
        if (cells[cell] <= 0) return -1;
        if (cells[cell] <= AGE_CAP) return cells[cell] - 1;
        int exact = extendedAge(cell);
        return exact < 0 ? AGE_CAP : exact;
    }

    public boolean isAgeCapped(int cell) {
        return cells[cell] > AGE_CAP && extendedAge(cell) < 0;
    }

    public void writeExtendedAges(PacketBuffer buffer) {
        for (int cell = 0; cell < AREA; cell++) {
            if (cells[cell] <= AGE_CAP) continue;
            int exact = extendedAge(cell);
            buffer.writeVarIntToBuffer(exact < 0 ? 0 : exact - AGE_CAP + 1);
        }
    }

    public static int[] readExtendedAges(PacketBuffer buffer, byte[] cells) throws IOException {
        IntArrayList ages = new IntArrayList();
        for (int cell = 0; cell < AREA; cell++) {
            if (cells[cell] <= AGE_CAP) continue;
            int encoded = buffer.readVarIntFromBuffer();
            if (encoded < 0 || encoded > Integer.MAX_VALUE - (AGE_CAP - 1))
                throw new IOException("Invalid Life Generator cell age");
            if (encoded == 0) continue;
            ages.add(cell);
            ages.add(encoded + (AGE_CAP - 1));
        }
        return ages.isEmpty() ? NO_EXTENDED_AGES : ages.toIntArray();
    }

    static LifeGeneratorFrame seed(BitSet pattern) {
        if (pattern.isEmpty()) return EMPTY;
        byte[] cells = new byte[AREA];
        for (int cell = pattern.nextSetBit(0); cell >= 0; cell = pattern.nextSetBit(cell + 1)) cells[cell] = 1;
        return new LifeGeneratorFrame(0, cells, NO_LINKS, NO_LINKS);
    }

    static LifeGeneratorFrame live(int generation, int[] ages) {
        return live(generation, ages, new boolean[AREA], NO_LINKS, NO_LINKS);
    }

    static LifeGeneratorFrame live(int generation, int[] ages, boolean[] blocked, byte[] parents, byte[] oldest) {
        byte[] cells = new byte[AREA];
        IntArrayList extended = new IntArrayList();
        for (int cell = 0; cell < AREA; cell++) {
            if (blocked[cell]) cells[cell] = -1;
            else if (ages[cell] >= 0) {
                cells[cell] = (byte) (Math.min(ages[cell], AGE_CAP) + 1);
                if (ages[cell] >= AGE_CAP) {
                    extended.add(cell);
                    extended.add(ages[cell]);
                }
            }
        }
        return new LifeGeneratorFrame(
            generation,
            cells,
            parents,
            oldest,
            extended.isEmpty() ? NO_EXTENDED_AGES : extended.toIntArray());
    }

    private int extendedAge(int cell) {
        int low = 0;
        int high = extendedAges.length / 2 - 1;
        while (low <= high) {
            int middle = (low + high) >>> 1;
            int index = extendedAges[middle * 2];
            if (index == cell) return Math.max(AGE_CAP, extendedAges[middle * 2 + 1]);
            if (index < cell) low = middle + 1;
            else high = middle - 1;
        }
        return -1;
    }
}
