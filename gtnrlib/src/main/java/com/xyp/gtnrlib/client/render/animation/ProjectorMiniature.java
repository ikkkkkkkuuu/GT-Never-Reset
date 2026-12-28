package com.xyp.gtnrlib.client.render.animation;

import com.xyp.gtnrlib.client.fx.world.FxVoxelOutline;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;

/** Only the silhouette survives sampling. Never retain the simulation world or its block data. */
public final class ProjectorMiniature {

    static final int RESOLUTION = 12;
    private final int machine, blocks;
    private final Axis x, y, z;
    final LongSet cells = new LongOpenHashSet();

    public ProjectorMiniature(int machine, int blocks, int[] bounds, int[] axes) {
        this.machine = machine;
        this.blocks = blocks;
        x = new Axis(bounds[0], bounds[3], axes[0]);
        y = new Axis(bounds[1], bounds[4], axes[1]);
        z = new Axis(bounds[2], bounds[5], axes[2]);
    }

    public int machine() {
        return machine;
    }

    public int blocks() {
        return blocks;
    }

    public boolean isEmpty() {
        return cells.isEmpty();
    }

    public void put(int a, int b, int c) {
        int i = x.map(a, b, c), j = y.map(a, b, c), k = z.map(a, b, c);
        if (i >= 0 && j >= 0 && k >= 0) cells.add(FxVoxelOutline.pack(i, j, k));
    }

    float width() {
        return x.span * scale();
    }

    float height() {
        return y.span * scale();
    }

    float depth() {
        return z.span * scale();
    }

    private float scale() {
        return 2.4f / Math.max(x.span, Math.max(y.span, z.span));
    }

    int columns() {
        return x.count;
    }

    int rows() {
        return y.count;
    }

    int slices() {
        return z.count;
    }

    private static final class Axis {

        final int min, span, count, direction;

        Axis(int min, int max, int direction) {
            if (min > max || direction == 0 || Math.abs(direction) > 3)
                throw new IllegalArgumentException("Invalid projector axis");
            this.min = min;
            this.direction = direction;
            span = max - min + 1;
            count = Math.min(RESOLUTION, span);
        }

        int map(int a, int b, int c) {
            int value = switch (Math.abs(direction)) {
                case 1 -> a;
                case 2 -> b;
                default -> c;
            };
            int relative = (direction > 0 ? value : -value) - min;
            if (relative < 0 || relative >= span) return -1;
            return span == count ? relative : (int) (((long) relative * 2 + 1) * count / (2L * span));
        }
    }
}
