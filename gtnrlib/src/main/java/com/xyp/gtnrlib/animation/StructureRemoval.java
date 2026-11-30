package com.xyp.gtnrlib.animation;

import com.github.bsideup.jabel.Desugar;
import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;

@Desugar
public record StructureRemoval(long startTick, int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {

    public static final int MAX_CAPTURE_BLOCKS = 250_000;
    public static final int PREPARE_TICKS = 20;
    public static final int OPEN_TICKS = 8;
    public static final int EXTRACT_TICKS = 28;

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

    public long removalTick() {
        return startTick + OPEN_TICKS;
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
