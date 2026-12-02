package com.xyp.gtneverreset.common.quasar;

import java.util.EnumMap;
import java.util.Map;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.common.quasar.burst.JetPort;
import com.xyp.gtneverreset.utils.structure.BTSShapes;

/** Dock and render coordinates relative to the controller in StructureLib's coordinate frame. */
public final class QuasarGeometry {

    private static final int CROWN_TIERS = 4;

    private QuasarGeometry() {}

    public static int[] centreRel() {
        return Docks.CENTRE.clone();
    }

    public static int[] portRel(JetPort port) {
        return Docks.JETS.get(port)
            .position()
            .clone();
    }

    public static int[] axisAbc(JetPort port) {
        return Docks.JETS.get(port)
            .axis()
            .clone();
    }

    public static int[] crownControllerRel(JetPort port) {
        return Docks.JETS.get(port)
            .crownController()
            .clone();
    }

    public static int[] crownFacingAbc(JetPort port) {
        return Docks.JETS.get(port)
            .crownFacing()
            .clone();
    }

    public static int[] crownIntakeRel(int mk) {
        return crown(mk).intake()
            .clone();
    }

    public static int[] crownIntakeAxis(int mk) {
        return crown(mk).intakeAxis()
            .clone();
    }

    public static int[] crownStackRel(int mk) {
        return crown(mk).stack()
            .clone();
    }

    public static int[] world(ExtendedFacing facing, int x, int y, int z, int[] relative) {
        int[] position = new int[3];
        facing.getWorldOffset(relative, position);
        position[0] += x;
        position[1] += y;
        position[2] += z;
        return position;
    }

    /** Returns the world-space minima followed by the maxima for all supplied pieces. */
    public static int[] bounds(ExtendedFacing facing, int x, int y, int z, String... pieces) {
        int[] bounds = { Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MIN_VALUE,
            Integer.MIN_VALUE };
        int[] origin = { x, y, z };
        int[] corner = new int[3];
        int[] position = new int[3];
        for (String piece : pieces) {
            int[] offset = BTSShapes.offset(piece);
            int[] size = BTSShapes.size(piece);
            for (int mask = 0; mask < 8; mask++) {
                for (int axis = 0; axis < 3; axis++) {
                    corner[axis] = ((mask & (1 << axis)) == 0 ? 0 : size[axis] - 1) - offset[axis];
                }
                facing.getWorldOffset(corner, position);
                for (int axis = 0; axis < 3; axis++) {
                    int coordinate = origin[axis] + position[axis];
                    bounds[axis] = Math.min(bounds[axis], coordinate);
                    bounds[axis + 3] = Math.max(bounds[axis + 3], coordinate);
                }
            }
        }
        return bounds;
    }

    private static CrownGeometry crown(int mk) {
        return Docks.CROWNS[Math.max(1, Math.min(CROWN_TIERS, mk)) - 1];
    }

    private static Map<JetPort, JetGeometry> readJets(JsonObject slots) {
        Map<JetPort, JetGeometry> jets = new EnumMap<>(JetPort.class);
        for (JetPort port : JetPort.VALUES) {
            JsonObject slot = slots.getAsJsonObject(port.key);
            jets.put(
                port,
                new JetGeometry(
                    coordinates(slot, "portRel"),
                    coordinates(slot, "axisAbc"),
                    coordinates(slot, "crownControllerRel"),
                    coordinates(slot, "crownFacingAbc")));
        }
        return Map.copyOf(jets);
    }

    private static CrownGeometry[] readCrowns(JsonObject crown) {
        CrownGeometry[] crowns = new CrownGeometry[CROWN_TIERS];
        for (int index = 0; index < CROWN_TIERS; index++) {
            String piece = "crown_mk" + (index + 1);
            JsonObject intake = crown.getAsJsonObject("intake")
                .getAsJsonObject(piece);
            JsonObject stack = crown.getAsJsonObject("stack")
                .getAsJsonObject(piece);
            crowns[index] = new CrownGeometry(
                coordinates(intake, "rel"),
                coordinates(intake, "axisAbc"),
                coordinates(stack, "rel"));
        }
        return crowns;
    }

    private static int[] coordinates(JsonObject object, String key) {
        JsonArray values = object.getAsJsonArray(key);
        if (values == null || values.size() != 3) {
            throw new IllegalStateException("Expected three structure coordinates in " + key);
        }
        return new int[] { values.get(0)
            .getAsInt(),
            values.get(1)
                .getAsInt(),
            values.get(2)
                .getAsInt() };
    }

    private record JetGeometry(int[] position, int[] axis, int[] crownController, int[] crownFacing) {}

    private record CrownGeometry(int[] intake, int[] intakeAxis, int[] stack) {}

    private static final class Docks {

        private static final JsonObject MACHINES = BTSShapes.manifest()
            .getAsJsonObject("machines");
        private static final JsonObject QUASAR = MACHINES.getAsJsonObject("quasar");
        private static final int[] CENTRE = coordinates(QUASAR.getAsJsonObject("centre"), "rel");
        private static final Map<JetPort, JetGeometry> JETS = readJets(QUASAR.getAsJsonObject("slots"));
        private static final CrownGeometry[] CROWNS = readCrowns(MACHINES.getAsJsonObject("crown"));
    }
}
