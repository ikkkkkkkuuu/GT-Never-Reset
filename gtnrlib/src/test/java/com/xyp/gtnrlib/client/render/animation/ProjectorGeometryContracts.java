package com.xyp.gtnrlib.client.render.animation;

import java.util.DoubleSummaryStatistics;

import com.xyp.gtnrlib.client.fx.world.FxVoxelOutline;
import com.xyp.gtnrlib.client.render.animation.ProjectorGeometry.Part;
import com.xyp.gtnrlib.client.render.animation.ProjectorGeometry.Point;

public final class ProjectorGeometryContracts {

    private static final double SLEEVE_HALF_WIDTH = 2.01;

    public static void verify() {
        for (Part part : Part.values()) {
            var mesh = new Mesh(part);
            ProjectorGeometry.build(part, mesh);
            mesh.verify();
        }
        checkOrientation(1);
        checkOrientation(-1);
        checkHollowStructure();
        checkSparseStructure();
    }

    private static void checkOrientation(int mirror) {
        // A quarter turn maps (a,b,c) to (c,b,-a), then optionally mirror the horizontal axis.
        int[] bounds = mirror > 0 ? new int[] { -8, 10, -6, -5, 11, -4 } : new int[] { 5, 10, -6, 8, 11, -4 };
        var model = new ProjectorMiniature(7, 2, bounds, new int[] { 3 * mirror, 2, -1 });
        model.put(7, 10, -8);
        check(model.isEmpty(), "out-of-bounds cell");
        model.put(6, 10, -8);
        model.put(4, 11, -5);
        check(
            near(model.width(), 2.4f) && near(model.height(), 1.2f) && near(model.depth(), 1.8f),
            "4 by 2 by 3 miniature aspect ratio");
        check(
            model.cells.contains(FxVoxelOutline.pack(mirror > 0 ? 0 : 3, 0, 0))
                && model.cells.contains(FxVoxelOutline.pack(mirror > 0 ? 3 : 0, 1, 2)),
            "rotated and mirrored corners");
    }

    private static void checkHollowStructure() {
        var model = new ProjectorMiniature(8, 8, new int[] { -1, 0, -1, 1, 0, 1 }, new int[] { 1, 2, 3 });
        for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) {
            if (x != 0 || z != 0) model.put(x, 0, z);
        }
        check(model.cells.size() == 8 && !model.cells.contains(FxVoxelOutline.pack(1, 0, 1)), "retain ring opening");
        int lines = FxVoxelOutline.mergedLines(model.cells).length / 6;
        check(lines == 40, "only the outer and inner rim edges remain");
    }

    private static void checkSparseStructure() {
        var model = new ProjectorMiniature(9, 4096, new int[] { -2048, 7, 0, 2047, 7, 0 }, new int[] { 1, 2, 3 });
        for (int i = -2048; i < 2048; i++) model.put(i, 7, 0);
        check(
            model.cells.size() == ProjectorMiniature.RESOLUTION && model.rows() == 1 && model.slices() == 1,
            "bounded grid");
        check(near(model.height(), 2.4f / 4096) && near(model.width(), 2.4f), "retain thin axes");
    }

    private static boolean near(float a, float b) {
        return Math.abs(a - b) < .00001f;
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    // Project the whole triangle onto the forearm cross section. Checking the corners alone misses bridging faces.
    private static boolean clearsSleeve(Point a, Point b, Point c) {
        return separated(a, b, c, 1, 0) || separated(a, b, c, 0, 1)
            || separated(a, b, c, a.y() - b.y(), b.x() - a.x())
            || separated(a, b, c, b.y() - c.y(), c.x() - b.x())
            || separated(a, b, c, c.y() - a.y(), a.x() - c.x());
    }

    private static boolean separated(Point a, Point b, Point c, double x, double y) {
        double radius = SLEEVE_HALF_WIDTH * (Math.abs(x) + Math.abs(y));
        double u = x * a.x() + y * a.y(), v = x * b.x() + y * b.y(), w = x * c.x() + y * c.y();
        return Math.min(u, Math.min(v, w)) > radius || Math.max(u, Math.max(v, w)) < -radius;
    }

    private static final class Mesh implements ProjectorGeometry.Surface {

        private final Part part;
        private final boolean housing;
        private final DoubleSummaryStatistics x = new DoubleSummaryStatistics();
        private final DoubleSummaryStatistics y = new DoubleSummaryStatistics();
        private final DoubleSummaryStatistics z = new DoubleSummaryStatistics();
        private final DoubleSummaryStatistics radius = new DoubleSummaryStatistics();
        private final int[] badge = new int[2];

        Mesh(Part part) {
            this.part = part;
            housing = part != Part.BEAM && part != Part.SCAN;
        }

        @Override
        public void triangle(int color, Point a, Point b, Point c) {
            double ux = b.x() - a.x(), uy = b.y() - a.y(), uz = b.z() - a.z();
            double vx = c.x() - a.x(), vy = c.y() - a.y(), vz = c.z() - a.z();
            double nx = uy * vz - uz * vy, ny = uz * vx - ux * vz, nz = ux * vy - uy * vx;
            double areaSquared = (nx * nx + ny * ny + nz * nz) / 4;
            check(Double.isFinite(areaSquared) && areaSquared > 0, "invalid triangle in " + part);
            if (housing) check(clearsSleeve(a, b, c), "insufficient 4x4 sleeve clearance in " + part);
            for (Point p : new Point[] { a, b, c }) {
                x.accept(p.x());
                y.accept(p.y());
                z.accept(p.z());
                radius.accept(Math.hypot(p.x(), p.z()));
            }
            // The raised G and T must face out and read left to right on both sides.
            if (part == Part.CUFF && Math.abs(a.x()) > 2.35 && nx * a.x() > 0 && a.y() > .8 && a.y() < 1.6) {
                int side = a.x() > 0 ? 1 : 0;
                double left = (a.z() + .473) * Math.signum(a.x());
                if (color == 0xf6fcff && left > 0) badge[side] |= 1;
                if (color == 0xa6acb0 && left < 0) badge[side] |= 2;
            }
        }

        void verify() {
            check(
                x.getMax() > x.getMin() && y.getMax() > y.getMin() && z.getMax() > z.getMin(),
                "flat or empty " + part);
            if (housing) {
                check(x.getMin() >= -2.5 && x.getMax() <= 2.5, "wide wrist housing in " + part);
                check(y.getMin() >= -2.5 && y.getMax() <= 3, "thick wrist housing in " + part);
                double offset = switch (part) {
                    case LENS, JAW, LIGHTS, ROTOR, LOCK -> ProjectorGeometry.OPTIC;
                    default -> 0;
                };
                check(z.getMin() + offset >= -2 && z.getMax() + offset <= 2, "long wrist housing in " + part);
            }
            switch (part) {
                case CUFF -> {
                    check(x.getMin() < -2 && x.getMax() > 2 && y.getMin() < -2 && y.getMax() > 2, "wrap both bands");
                    check(badge[0] == 3 && badge[1] == 3, "missing or reversed GT badge");
                }
                case LEFT, RIGHT -> {
                    double hinge = part == Part.LEFT ? -ProjectorGeometry.HINGE : ProjectorGeometry.HINGE;
                    check(x.getMin() < hinge && x.getMax() > hinge, "shutter misses hinge " + part);
                    check(y.getMin() >= ProjectorGeometry.PIVOT && z.getMax() - z.getMin() > 2, "shutter mounting");
                }
                case LENS -> check(radius.getMin() == 0 && radius.getMax() > 1, "solid optical lens");
                case JAW -> check(z.getMin() > .5 && z.getMax() + .23 < 1.4, "crystal clamp travel");
                case LIGHTS -> check(radius.getMax() < 1, "illuminated crystal");
                case ROTOR -> check(radius.getMin() > 1 && radius.getMax() < ProjectorGeometry.HINGE, "rotor bore");
                case LOCK -> check(radius.getMin() > .4 && radius.getMax() < 1, "lock leaves lens center open");
                case BEAM -> check(y.getMin() == 0 && y.getMax() > 1, "beam extends from the lens");
                case SCAN -> check(radius.getMin() > 1 && y.getMin() < 0 && y.getMax() > 0, "centered scan ring");
            }
        }
    }
}
