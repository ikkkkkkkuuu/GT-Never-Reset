package com.xyp.gtnrlib.client.render.animation;

/** One unit is a skin pixel. The origin sits on the forearm axis, with +Z pointing towards the hand. */
final class ProjectorGeometry {

    static final double HINGE = 1.45, PIVOT = 2.37, OPTIC = .18;
    private static final int RUBBER = 0x0c1015, CARBON = 0x21262c, GUNMETAL = 0x3e4147, EDGE = 0x676a73;
    private static final int STEEL = 0xa6acb0, CERAMIC = 0xe2e7ec, WHITE = 0xf6fcff, BRASS = 0xffb542;
    private static final int COPPER = 0xbd8459, AMBER = 0xff8e2b, GLASS = 0x102038, TEAL = 0x4687a2;
    private static final int ICE = 0xcbffff, LIGHT = 0x81e3ff, CYAN = 0x4fb9ed;
    private final Surface surface;

    private ProjectorGeometry(Surface surface) {
        this.surface = surface;
    }

    static void build(Part part, Surface surface) {
        var mesh = new ProjectorGeometry(surface);
        switch (part) {
            case CUFF -> mesh.cuff();
            case CARRIER -> mesh.carrier();
            case LEFT -> mesh.shutter(-1);
            case RIGHT -> mesh.shutter(1);
            case LENS -> mesh.lens();
            case JAW -> mesh.jaw();
            case LIGHTS -> mesh.light();
            case ROTOR -> mesh.rotor();
            case LOCK -> mesh.lock();
            case BEAM -> mesh.beam();
            case HOLOGRAM -> mesh.hologram();
            case SCAN -> mesh.scan();
        }
    }

    private void cuff() {
        for (int s : new int[] { -1, 1 }) {
            double z = 1.29 * s;
            strap(2.05, 2.145, z, .76, RUBBER);
            strap(2.14, 2.18, z, .62, GUNMETAL);
            strap(2.18, 2.205, z, .46, CARBON);
            strap(2.18, 2.205, z + .251 * s, .044, EDGE);
            strap(2.205, 2.219, z - .14 * s, .031, STEEL);
            for (int i = -3; i <= 3; i++) {
                for (int face : new int[] { -1, 1 }) {
                    double y = -.75 + .364 * i;
                    box(2.207 * face, y, z, .069, .302, .481, i % 2 == 0 ? GUNMETAL : CARBON);
                    box(2.248 * face, y + .113, z, .018, .046, .425, EDGE);
                    box(2.251 * face, y - .038, z + .054 * s, .022, .099, .225, RUBBER);
                }
            }
            plate(0, -2.213, z, 1.66, .132, .792, .115, .035, RUBBER);
            plate(0, -2.295, z, 1.391, .061, .556, .084, .02, EDGE);
            plate(0, -2.343, z, .875, .052, .41, .062, .014, CARBON);
            for (int i = -2; i <= 2; i++) box(i * .14, -2.387, z, .076, .037, .194, i == 0 ? CYAN : STEEL);
            side(s);
        }
    }

    private void carrier() {
        plate(0, 2.145, 0, 3.91, .18, 3.8, .412, .039, RUBBER);
        plate(0, 2.256, 0, 3.866, .087, 3.756, .444, .022, EDGE);
        plate(0, 2.314, 0, 3.8, .101, 3.682, .449, .024, CARBON);
        plate(0, 2.383, OPTIC, 2.78, .079, 2.86, .485, .022, GUNMETAL);
        plate(0, 2.426, OPTIC, 2.713, .052, 2.764, .51, .016, RUBBER);
        // Recessed power rails in the exposed corners of the die-cast carrier.
        for (int s : new int[] { -1, 1 }) {
            for (int end : new int[] { -1, 1 }) {
                for (int j = 0; j < 3; j++) {
                    double x = s * (.88 + .127 * j), z = OPTIC + end * (1.171 - .129 * j);
                    plate(x, 2.451, z, .177, .062, .178, .041, .012, EDGE);
                    box(x, 2.492, z, .089, .031, .083, COPPER);
                }
                screw(s * 1.225, 2.377, end * 1.361 + .054);
            }
            for (int j = 0; j < 4; j++) {
                double x = s * (.635 + j * .126);
                box(x, 2.398, 1.562, .077, .082, .288, RUBBER);
                box(x, 2.442, 1.632, .072, .031, .113, STEEL);
            }
        }
        plate(0, 2.404, 1.659, .968, .115, .199, .046, .017, CARBON);
        box(0, 2.473, 1.654, .697, .037, .085, TEAL);
        box(0, 2.496, 1.654, .416, .026, .048, LIGHT);
        console();
    }

    private void console() {
        plate(0, 2.39, -1.521, 2.831, .107, .458, .09, .026, GUNMETAL);
        plate(-.071, 2.456, -1.521, 2.458, .081, .379, .075, .021, RUBBER);
        plate(-.315, 2.496, -1.523, 1.683, .036, .271, .04, .01, GLASS);
        // A miniature segmented sweep display and insulated mode selector.
        for (int i = 0; i < 19; i++) {
            double bar = switch (i) {
                case 2, 6, 8, 14 -> .118;
                case 4, 7, 13 -> .192;
                default -> .047;
            };
            box(-1.049 + i * .082, 2.522, -1.522, .048, .018, bar, i == 7 || i == 13 ? ICE : CYAN);
        }
        for (int j = 0; j < 3; j++) box(.696 + j * .159, 2.498, -1.521, .076, .049, .151, j == 0 ? BRASS : EDGE);
        plate(1.299, 2.459, -1.545, .41, .126, .338, .081, .022, EDGE);
        plate(1.299, 2.531, -1.545, .329, .052, .222, .033, .014, CARBON);
        box(1.299, 2.563, -1.545, .192, .031, .066, BRASS);
    }

    private void side(int s) {
        for (int end : new int[] { -1, 1 }) {
            double z = end * 1.285;
            box(s * 2.162, 1.807, z, .166, .854, .678, CARBON);
            plate(s * 1.963, 2.209, z, .621, .23, .734, .134, .046, EDGE);
            plate(s * 2.036, 2.319, z, .434, .116, .536, .113, .029, STEEL);
            box(s * 2.262, 1.855, z, .077, .619, .53, GUNMETAL);
            box(s * 2.307, 1.921, z, .051, .397, .366, RUBBER);
            box(s * 2.342, 1.917, z, .031, .248, .247, STEEL);
            box(s * 2.366, 1.918, z, .026, .061, .149, RUBBER);
            for (int i = 0; i < 3; i++) box(2.07 * s, 2.384, z + (i - 1) * .112, .212, .028, .057, CARBON);
        }

        box(s * 2.108, 1.214, 0, .115, 1.39, 2.526, CARBON);
        box(s * 2.165, 1.278, -.053, .101, 1.046, 2.012, RUBBER);
        // Lateral regulator with exposed laminations, small maker's mark and an insulated return line.
        box(s * 2.227, 1.143, .559, .088, .949, .81, GUNMETAL);
        for (int i = 0; i < 6; i++) {
            double y = .809 + i * .136;
            box(s * 2.292, y, .571, .082, .079, .723, CARBON);
            box(s * 2.342, y + .034, .571, .026, .025, .674, STEEL);
        }
        box(2.246 * s, 1.301, -.473, .148, .735, 1.093, EDGE);
        box(2.326 * s, 1.301, -.473, .045, .602, .995, CARBON);
        String[] glyph = { "1110111", "1000010", "1010010", "1010010", "1110010" };
        for (int y = 0; y < glyph.length; y++) for (int x = 0; x < glyph[y].length(); x++) if (glyph[y].charAt(x)
            == '1')
            box(2.354 * s, 1.294 + .087 * (2 - y), -.473 + s * .098 * (3 - x), .024, .086, .097, x < 3 ? WHITE : STEEL);
        for (int i = 0; i < 3; i++) {
            box(2.253 * s, .815, -.892 + i * .168, .051, .119, .096, i == 2 ? TEAL : LIGHT);
        }
        box(2.234 * s, .812, -.174, .043, .08, .348, GUNMETAL);
        for (int i = 0; i < 2; i++) {
            double y = 1.78 + i * .157;
            box(2.204 * s, y, 0, .122, .125, 1.874, RUBBER);
            box(2.264 * s, y + .007, 0, .041, .073, 1.853, i == 0 ? TEAL : EDGE);
            for (int j = -1; j <= 1; j++) box(2.249 * s, y, j * .837, .135, .143, .136, STEEL);
        }
        for (int i = 0; i < 8; i++) {
            double z = .812 - i * .227;
            plate(s * 2.009, 2.205, z, .312, .191, .158, .039, .028, CARBON);
            box(s * 2.022, 2.306, z, .224, .052, .064, i % 3 == 0 ? STEEL : EDGE);
        }
    }

    private void shutter(int s) {
        double x = s * 1.69;
        plate(x, 2.438, .122, .531, .133, 2.559, .142, .027, RUBBER);
        plate(x, 2.526, .129, .483, .092, 2.478, .147, .019, GUNMETAL);
        plate(x, 2.582, .125, .37, .064, 2.298, .12, .018, CARBON);
        // Slotted silver beam guide. The slots expose a blue fibre inside the dark channel.
        box(x, 2.627, .233, .139, .047, 1.516, GLASS);
        box(x, 2.654, .262, .061, .022, 1.299, TEAL);
        for (int i = 0; i < 6; i++) {
            double z = .904 - i * .225;
            box(x + .144 * s, 2.638, z, .081, .104, .171, i % 3 == 0 ? STEEL : EDGE);
            box(x - .144 * s, 2.631, z, .088, .069, .184, CERAMIC);
            box(x, 2.673, z, .084, .027, .088, i < 3 ? ICE : CYAN);
        }
        for (int j = 0; j < 3; j++) box(x, 2.621, -.511 - j * .091, .211, .043, .042, j == 0 ? BRASS : STEEL);
        screw(x, 2.615, 1.146);
        screw(x, 2.615, -.878);
    }

    private void screw(double x, double y, double z) {
        plate(x, y + .007, z, .211, .033, .211, .056, 0, RUBBER);
        plate(x, y + .031, z, .152, .028, .152, .039, 0, STEEL);
        box(x, y + .049, z, .098, .014, .036, CARBON);
    }

    private void lens() {
        disc(1.038, 2.436, .209, RUBBER);
        disc(.983, 2.542, .045, EDGE);
        disc(.877, 2.569, .035, CARBON);
        disc(.794, 2.589, .032, GLASS);
        // A square-cut optical crystal seated between four independent ceramic jaws.
        facet(
            .514,
            .314,
            2.593,
            2.718,
            new int[] { 0x548daf, 0xe0fcff, 0x8dc5de, 0x43769e, 0x6aa7c5, 0xd3faff, 0x93d7e6, 0x5483ae });
        plate(0, 2.723, 0, .454, .018, .454, .078, .006, 0xb5dbef);
        plate(0, 2.737, 0, .259, .019, .259, .041, .006, ICE);
        for (int k = 0; k < 4; k++) {
            arc(.551, .796, 2.607, .066, 90 * k + 34, 22, 2, STEEL);
            arc(.589, .718, 2.651, .031, 90 * k + 38, 14, 1, TEAL);
        }
    }

    private void facet(double outer, double inner, double bottom, double top, int[] colors) {
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * (i - .5) / 4, b = a + Math.PI / 4;
            quad(
                colors[i],
                polar(outer, bottom, a),
                polar(outer, bottom, b),
                polar(inner, top, b),
                polar(inner, top, a));
            surface.triangle(0xa1cee1, new Point(0, top, 0), polar(inner, top, a), polar(inner, top, b));
        }
    }

    private void jaw() {
        // Local +Z faces out from the crystal. A tungsten fork runs under the white cover.
        plate(0, 2.65, .797, .546, .081, .584, .096, .014, RUBBER);
        plate(0, 2.708, .827, .474, .061, .473, .09, .017, STEEL);
        plate(0, 2.741, .759, .351, .071, .393, .052, .015, CERAMIC);
        box(0, 2.781, .818, .114, .031, .211, EDGE);
        box(0, 2.801, .819, .057, .018, .119, WHITE);
        for (int s : new int[] { -1, 1 }) {
            box(s * .192, 2.701, .612, .068, .115, .141, WHITE);
            box(s * .223, 2.68, .899, .061, .065, .106, CARBON);
        }
    }

    private void rotor() {
        // Insulated interrupted commutator with pairs of pale index ticks.
        ring(1.056, 1.304, 2.478, .112, RUBBER);
        for (int i = 0; i < 8; i++) {
            int a = i * 45;
            arc(1.089, 1.287, 2.551, .055, a + 2, 41, 3, i % 2 == 0 ? GUNMETAL : EDGE);
            arc(1.122, 1.256, 2.583, .05, a + 5, 35, 3, CARBON);
            for (int j = 0; j < 4; j++)
                arc(1.16, 1.237, 2.619, .031, a + 8 + 8 * j, 4.9, 1, j == 0 ? STEEL : i % 2 == 0 ? TEAL : COPPER);
        }
    }

    private void light() {
        facet(.483, .282, 2.646, 2.766, new int[] { 0x63d8ff, ICE, LIGHT, 0x5dd1ff, CYAN, ICE, LIGHT, 0x3aa8f8 });
        plate(0, 2.773, 0, .35, .022, .35, .06, .008, 0xf5ffff);
        for (int i = 0; i < 4; i++) {
            arc(.554, .677, 2.68, .052, i * 90 + 34, 22, 2, LIGHT);
            arc(.828, .871, 2.66, .046, i * 90 + 25, 40, 3, CYAN);
        }
    }

    private void lock() {
        for (int i = 0; i < 4; i++) {
            arc(.622, .916, 2.718, .064, i * 90 + 36, 18, 2, AMBER);
            arc(.646, .817, 2.757, .026, i * 90 + 41, 8, 1, BRASS);
        }
    }

    private void beam() {
        for (int i = 0; i < 8; i++) {
            double a = i * Math.PI / 4, b = (i + 1) * Math.PI / 4;
            quad(0x1936eeff, polar(.24, 0, a), polar(.24, 0, b), polar(1.22, 1.54, b), polar(1.22, 1.54, a));
            if (i % 2 == 1) quad(
                0xa94defff,
                polar(.22, 0, a),
                polar(.22, 0, a + .089),
                polar(1.22, 1.54, a + .031),
                polar(1.22, 1.54, a));
        }
        ring(.516, .542, .58, .03, LIGHT);
        ring(.932, .972, 1.24, .038, CYAN);
    }

    private void hologram() {
        // Floating multiblock schematic with a hollow coil stack, separate hatches and a scanning plane.
        for (int i = 0; i < 4; i++) {
            arc(1.409, 1.46, -1.16, .038, 90 * i + 6, 78, 6, LIGHT);
            arc(1.38, 1.562, -1.16, .042, 90 * i - 2, 4, 1, ICE);
        }
        for (int s : new int[] { -1, 1 }) {
            for (int j : new int[] { -1, 1 }) {
                box(.83 * s, 0, .83 * j, .066, 1.542, .066, 0xb772efff);
                for (int k : new int[] { -1, 1 }) {
                    box(.785 * s, .905 * k, .785 * j, .323, .303, .323, 0x825fdaff);
                    box(.792 * s, 1.061 * k, .791 * j, .339, .035, .338, ICE);
                    box(.924 * s, .93 * k, .592 * j, .043, .277, .386, LIGHT);
                    box(.598 * s, .93 * k, .924 * j, .386, .277, .043, LIGHT);
                }
            }
            box(0, .857 * s, 0, 1.672, .263, 1.672, 0x30008de5);
            for (int i = 0; i < 4; i++) {
                double a = Math.PI * i / 2;
                arc(.669, .808, .848 * s, .263, 90 * i - 19, 38, 2, 0x951fc2e7);
                box(.86 * Math.cos(a), .918 * s, .86 * Math.sin(a), .147, .164, .147, LIGHT);
            }
        }
        box(0, 0, 0, .342, .568, .342, ICE);
        for (int i = -2; i <= 2; i++) {
            ring(.466, .754, .252 * i, .099, 0x6754cdff);
            ring(.712, .759, .252 * i + .072, .04, 0xc154eaff);
        }
    }

    private void scan() {
        for (int i = 0; i < 4; i++) {
            arc(1.366, 1.416, 0, .033, i * 90 + 16, 58, 5, ICE);
            arc(1.401, 1.513, 0, .031, i * 90 + 41, 8, 1, LIGHT);
        }
    }

    private void strap(double inner, double outer, double z, double width, int color) {
        // The short diagonal clears the corners of a 4 x 4 sleeve. No caps run through the wearer's arm.
        var a = corners(inner, inner, inner - 2);
        var b = corners(outer, outer, outer - 2);
        var front = loop(a, z + width / 2);
        var back = loop(a, z - width / 2);
        var rim = loop(b, z + width / 2);
        var tail = loop(b, z - width / 2);
        bridge(tail, rim, color);
        bridge(front, back, RUBBER);
        bridge(rim, front, color);
        bridge(back, tail, color);
    }

    private static Point[] loop(double[][] outline, double z) {
        Point[] result = new Point[outline.length];
        for (int i = 0; i < result.length; i++) result[i] = new Point(outline[i][0], outline[i][1], z);
        return result;
    }

    private static double[][] corners(double w, double d, double cut) {
        return new double[][] { { -w + cut, -d }, { w - cut, -d }, { w, -d + cut }, { w, d - cut }, { w - cut, d },
            { -w + cut, d }, { -w, d - cut }, { -w, -d + cut } };
    }

    private void plate(double x, double y, double z, double width, double height, double depth, double cut,
        double bevel, int color) {
        double top = y + height / 2;
        var base = outline(x, y - height / 2, z, width, depth, cut);
        var rim = outline(x, top - bevel, z, width, depth, cut);
        bridge(base, rim, color);
        if (bevel > 0) {
            var face = outline(x, top, z, width - 2 * bevel, depth - 2 * bevel, cut * .81);
            bridge(rim, face, color);
            rim = face;
        }
        for (int i = 1; i < rim.length - 1; i++) {
            surface.triangle(color, rim[0], rim[i], rim[i + 1]);
            surface.triangle(color, base[0], base[i + 1], base[i]);
        }
    }

    private static Point[] outline(double x, double y, double z, double width, double depth, double cut) {
        double[][] points = corners(width / 2, depth / 2, cut);
        var result = new Point[points.length];
        for (int i = 0; i < points.length; i++) result[i] = new Point(x + points[i][0], y, z - points[i][1]);
        return result;
    }

    private void box(double x, double y, double z, double width, double height, double depth, int color) {
        double w = width / 2, h = height / 2, d = depth / 2;
        var low = new Point[] { new Point(x - w, y - h, z + d), new Point(x + w, y - h, z + d),
            new Point(x + w, y - h, z - d), new Point(x - w, y - h, z - d) };
        var high = new Point[] { new Point(x - w, y + h, z + d), new Point(x + w, y + h, z + d),
            new Point(x + w, y + h, z - d), new Point(x - w, y + h, z - d) };
        bridge(low, high, color);
        quad(color, high[0], high[1], high[2], high[3]);
        quad(color, low[0], low[3], low[2], low[1]);
    }

    private void bridge(Point[] start, Point[] end, int color) {
        for (int i = 0; i < start.length; i++) {
            int j = (i + 1) % start.length;
            quad(color, start[i], start[j], end[j], end[i]);
        }
    }

    private void disc(double radius, double y, double h, int color) {
        arc(0, radius, y, h, 0, 360, 16, color);
    }

    private void ring(double inner, double outer, double y, double h, int color) {
        arc(inner, outer, y, h, 0, 360, 24, color);
    }

    private void arc(double inner, double outer, double y, double h, double start, double span, int count, int color) {
        double top = y + h / 2, bottom = y - h / 2;
        for (int i = 0; i < count; i++) {
            double a = Math.toRadians(start + span * i / count), b = Math.toRadians(start + span * (i + 1) / count);
            var u = polar(inner, top, a);
            var v = polar(inner, top, b);
            var r = polar(outer, top, a);
            var s = polar(outer, top, b);
            var l = polar(inner, bottom, a);
            var m = polar(inner, bottom, b);
            var p = polar(outer, bottom, a);
            var q = polar(outer, bottom, b);
            quad(color, p, q, s, r);
            surface.triangle(color, u, r, s);
            surface.triangle(color, l, q, p);
            if (inner > 0) {
                surface.triangle(color, u, s, v);
                surface.triangle(color, l, m, q);
                quad(color, m, l, u, v);
            }
            if (span < 360 && i == 0) quad(color, l, p, r, u);
            if (span < 360 && i == count - 1) quad(color, q, m, v, s);
        }
    }

    private static Point polar(double radius, double y, double a) {
        return new Point(Math.sin(a) * radius, y, Math.cos(a) * radius);
    }

    private void quad(int color, Point a, Point b, Point c, Point d) {
        surface.triangle(color, a, b, c);
        surface.triangle(color, a, c, d);
    }

    enum Part {
        CUFF,
        CARRIER,
        LEFT,
        RIGHT,
        LENS,
        JAW,
        LIGHTS,
        ROTOR,
        LOCK,
        BEAM,
        HOLOGRAM,
        SCAN
    }

    record Point(double x, double y, double z) {}

    interface Surface {

        void triangle(int color, Point a, Point b, Point c);
    }
}
