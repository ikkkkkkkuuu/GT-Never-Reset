package com.xyp.gtnrlib.animation;

import com.github.bsideup.jabel.Desugar;
import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;

@Desugar
public record StructureRemoval(long startTick, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {

    public static final int MAX_CAPTURE_BLOCKS = 250_000;
    public static final int MAX_GROUPS = 8;
    public static final int READY_TIMEOUT_TICKS = 200;
    public static final int WHITE_TICKS = 5;
    public static final int GROUP_GAP_TICKS = 8;

    public static StructureRemoval at(long startTick, long[] positions) {
        if (positions.length == 0) throw new IllegalArgumentException("A removal needs at least one block");
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
        for (long position : positions) {
            int x = CoordinatePacker.unpackX(position), y = CoordinatePacker.unpackY(position);
            int z = CoordinatePacker.unpackZ(position);
            minX = Math.min(minX, x);
            minY = Math.min(minY, y);
            minZ = Math.min(minZ, z);
            maxX = Math.max(maxX, x + 1);
            maxY = Math.max(maxY, y + 1);
            maxZ = Math.max(maxZ, z + 1);
        }
        return new StructureRemoval(startTick, minX, minY, minZ, maxX, maxY, maxZ);
    }

    /** Splits the server's order into contiguous pieces, preferring boundaries between heights. */
    public int[] groupEnds(long[] positions) {
        int count = positions.length;
        int groups = Math.min(count, Math.max(3, Math.min(MAX_GROUPS, (maxY - minY + 3) / 4)));
        int[] ends = new int[groups];
        int search = Math.max(1, count / (2 * groups));
        int previous = 0;
        for (int group = 0; group < groups - 1; group++) {
            int first = previous + 1, last = count - (groups - group - 1);
            int ideal = Math.max(first, Math.min(last, count * (group + 1) / groups));
            int end = ideal;
            for (int delta = 0; delta < search; delta++) {
                int lower = ideal - delta, upper = ideal + delta;
                if (lower >= first && changesHeight(positions, lower)) {
                    end = lower;
                    break;
                }
                if (upper <= last && changesHeight(positions, upper)) {
                    end = upper;
                    break;
                }
            }
            ends[group] = end;
            previous = end;
        }
        ends[groups - 1] = count;
        return ends;
    }

    private static boolean changesHeight(long[] positions, int index) {
        return CoordinatePacker.unpackY(positions[index - 1]) != CoordinatePacker.unpackY(positions[index]);
    }

    public boolean contains(int x, int y, int z) {
        return x >= minX && x < maxX && y >= minY && y < maxY && z >= minZ && z < maxZ;
    }

    public double distanceSq(double x, double y, double z) {
        double dx = Math.max(0, Math.max(minX - x, x - maxX));
        double dy = Math.max(0, Math.max(minY - y, y - maxY));
        double dz = Math.max(0, Math.max(minZ - z, z - maxZ));
        return dx * dx + dy * dy + dz * dz;
    }
}
