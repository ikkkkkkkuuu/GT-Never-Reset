package com.xyp.gtneverreset.common.quasar.conduit;

import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.common.quasar.QuasarGeometry;
import com.xyp.gtneverreset.utils.structure.BTSShapes;

/** Openings for burst transmission in each conduit piece's StructureLib coordinate frame. */
public final class ConduitThroats {

    private static final Map<String, Throat[]> THROATS = new ConcurrentHashMap<>();

    private ConduitThroats() {}

    public static Throat[] of(String piece) {
        return THROATS.computeIfAbsent(piece, ConduitThroats::read);
    }

    public static WorldThroat world(Throat throat, ExtendedFacing facing, int x, int y, int z) {
        return new WorldThroat(
            throat.index,
            QuasarGeometry.world(facing, x, y, z, throat.centreRel),
            worldDir(facing, throat.normalAbc),
            throat.radius);
    }

    /** Transforms a local direction into a world-space unit vector. */
    public static double[] worldDir(ExtendedFacing facing, double[] abc) {
        double[] direction = new double[3];
        facing.getWorldOffset(abc, direction);
        double length = Math
            .sqrt(direction[0] * direction[0] + direction[1] * direction[1] + direction[2] * direction[2]);
        if (length > 0) {
            for (int axis = 0; axis < 3; axis++) {
                direction[axis] /= length;
            }
        }
        return direction;
    }

    public static String dirName(double[] direction) {
        String[] axes = { "x", "y", "z" };
        for (int axis = 0; axis < axes.length; axis++) {
            if (Math.abs(Math.abs(direction[axis]) - 1) < 1e-6) {
                return (direction[axis] > 0 ? "+" : "-") + axes[axis];
            }
        }
        return String.format(Locale.ROOT, "(%.2f, %.2f, %.2f)", direction[0], direction[1], direction[2]);
    }

    private static Throat[] read(String piece) {
        JsonObject machine = BTSShapes.manifest()
            .getAsJsonObject("machines")
            .getAsJsonObject(piece);
        if (machine == null || !machine.has("throats")) {
            throw new IllegalArgumentException("Unknown conduit piece " + piece);
        }

        JsonArray entries = machine.getAsJsonArray("throats");
        Throat[] throats = new Throat[entries.size()];
        for (int index = 0; index < throats.length; index++) {
            JsonObject entry = entries.get(index)
                .getAsJsonObject();
            JsonArray centre = entry.getAsJsonArray("centreRel");
            JsonArray normal = entry.getAsJsonArray("normalAbc");
            throats[index] = new Throat(
                index,
                entry.get("role")
                    .getAsString(),
                entry.get("radius")
                    .getAsDouble(),
                new int[] { centre.get(0)
                    .getAsInt(),
                    centre.get(1)
                        .getAsInt(),
                    centre.get(2)
                        .getAsInt() },
                new double[] { normal.get(0)
                    .getAsDouble(),
                    normal.get(1)
                        .getAsDouble(),
                    normal.get(2)
                        .getAsDouble() });
        }
        return throats;
    }

    public static final class Throat {

        public final int index;
        public final String role;
        public final double radius;
        public final int[] centreRel;
        public final double[] normalAbc;

        Throat(int index, String role, double radius, int[] centreRel, double[] normalAbc) {
            this.index = index;
            this.role = role;
            this.radius = radius;
            this.centreRel = centreRel;
            this.normalAbc = normalAbc;
        }
    }

    public static final class WorldThroat {

        public final int index;
        public final double[] centre;
        public final double[] normal;
        public final double radius;
        public final int[] cell;

        public WorldThroat(int index, int[] cell, double[] normal, double radius) {
            this.index = index;
            this.cell = cell;
            this.centre = new double[] { cell[0] + 0.5, cell[1] + 0.5, cell[2] + 0.5 };
            this.normal = normal;
            this.radius = radius;
        }

        public WorldThroat reversed() {
            return new WorldThroat(index, cell, new double[] { -normal[0], -normal[1], -normal[2] }, radius);
        }
    }
}
