package com.xyp.gtnrlib.client.fx.world;

import java.util.ArrayList;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import net.minecraft.tileentity.TileEntity;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtnrlib.utils.Vec3d;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/** Four sliding winding arms per level, rotating around a common vertical spindle. */
@SideOnly(Side.CLIENT)
public final class FxInductionStack extends FxRotatingStructure {

    private static final int[] UP = { 0, 1, 0 };
    private static final int RETRACT = 6, GRACE = 6, COAST = 64;
    private static final int INNER = 8;
    private final Winding[] windings;
    private final FxInductionField field;
    private final Vec3d boundsCenter;
    private final double boundsRadius;
    private double lastFrame = -1;
    private double power;
    private double charge;

    /** Height relative to the controller, arm reach, outer octagon dimensions and signed rotation rate. */
    public record Stage(int height, int reach, int radius, int halfEdge, double speed) {}

    public static void update(TileEntity tile, Object orientation, boolean active, float load,
        Supplier<FxInductionStack> factory) {
        track(tile, orientation, active, load, factory);
    }

    public FxInductionStack(TileEntity owner, Object facing, BiConsumer<int[], int[]> transform, String[][] layout,
        int controllerX, int controllerY, int controllerZ, int axisX, int axisZ, char coil, int bottom, int top,
        int electrodeHeight, Stage... stages) {
        super(facing, new ArrayList<>());
        int[] offset = new int[3];
        transform.accept(new int[] { axisX - controllerX, 0, axisZ - controllerZ }, offset);
        int x = owner.xCoord + offset[0], y = owner.yCoord, z = owner.zCoord + offset[2];
        boundsCenter = new Vec3d(x + .5, y + .5 + (bottom + electrodeHeight) * .5, z + .5);
        double radius = 0;
        for (var stage : stages) radius = Math.max(radius, Math.hypot(stage.radius, stage.halfEdge));
        boundsRadius = Math.hypot(radius, (electrodeHeight - bottom) * .5) + 7;
        transform.accept(new int[] { 1, 0, 0 }, offset);
        windings = new Winding[stages.length];
        for (int i = 0; i < stages.length; i++) {
            var winding = new Winding(stages[i], x, y + stages[i].height, z);
            winding.collect(layout, axisX, controllerY - stages[i].height, axisZ, coil, transform);
            windings[i] = winding;
        }
        field = new FxInductionField(
            new Vec3d(x + .5, y + .5, z + .5),
            new Vec3d(offset[0], 0, offset[2]),
            bottom,
            top,
            electrodeHeight,
            stages);
    }

    @Override
    int stopTicks() {
        return start < 0 ? GRACE : GRACE + COAST + RETRACT + 2;
    }

    @Override
    void draw(double x, double y, double z, double now) {
        double dt = Math.max(0, now - (lastFrame < 0 ? start : lastFrame));
        lastFrame = now;
        double idle = stopping < 0 ? 0 : Math.max(0, now - stopping - GRACE);
        double demand = idle == 0 ? .45 + .55 * Math.sqrt(load) : 0;
        power += (demand - power) * (1 - Math.exp(-dt / 9));
        charge += dt * (.46 + power * .85);
        for (int i = 0; i < windings.length; i++) {
            var winding = windings[i];
            winding.advance(dt, now - start - 3 * i, idle, power);
            field.angles[i] = Math.toRadians(winding.angle);
        }
        FxCamera.capture();
        if (!FxCamera.inView(boundsCenter, boundsRadius)) return;
        for (var winding : windings) winding.draw(x, y, z);
        if (power > .01) field.render(charge, now, power, idle);
    }

    private final class Winding {

        private final Stage stage;
        private final int cx, cy, cz;
        private final Rotor[] arms = new Rotor[4];
        private final Rotor supports;
        private double slide, angle, speed;
        private double brakeAngle, brakeSpeed, brakeDistance, brakeDuration;

        Winding(Stage stage, int x, int y, int z) {
            this.stage = stage;
            cx = x;
            cy = y;
            cz = z;
            supports = new Rotor(x, y, z, UP, 0);
            rotors.add(supports);
            for (int i = 0; i < arms.length; i++) {
                arms[i] = new Rotor(x, y, z, UP, 0);
                rotors.add(arms[i]);
            }
        }

        void collect(String[][] layout, int axisX, int row, int axisZ, char coil, BiConsumer<int[], int[]> transform) {
            var adjacent = new LongOpenHashSet();
            int[] local = new int[3], offset = new int[3];
            // Inspect only the paired windings at offsets 3 and 4, never the fixed octagonal rails.
            for (int dx = -stage.reach; dx <= stage.reach; dx++) {
                for (int dz = -stage.reach; dz <= stage.reach; dz++) {
                    int narrow = Math.min(Math.abs(dx), Math.abs(dz));
                    if ((narrow != 3 && narrow != 4) || Math.max(Math.abs(dx), Math.abs(dz)) < INNER) continue;
                    for (int dy = -2; dy <= 2; dy++) {
                        if (layout[row + dy][axisZ + dz].charAt(axisX + dx) != coil) continue;
                        local[0] = dx;
                        local[1] = dy;
                        local[2] = dz;
                        transform.accept(local, offset);
                        int arm = Math.abs(offset[0]) >= INNER ? (offset[0] > 0 ? 0 : 2) : (offset[2] > 0 ? 1 : 3);
                        arms[arm].add(cx + offset[0], cy + offset[1], cz + offset[2]);
                        // Re-bake the adjacent stationary blocks so faces formerly touching an arm become visible.
                        for (var side : ForgeDirection.VALID_DIRECTIONS) {
                            int u = dx + side.offsetX, v = dy + side.offsetY, w = dz + side.offsetZ;
                            char block = layout[row + v][axisZ + w].charAt(axisX + u);
                            if (block == ' ' || block == coil || !adjacent.add(FxVoxelOutline.pack(u, v, w))) continue;
                            local[0] = u;
                            local[1] = v;
                            local[2] = w;
                            transform.accept(local, offset);
                            supports.add(cx + offset[0], cy + offset[1], cz + offset[2]);
                        }
                    }
                }
            }
        }

        void advance(double dt, double age, double idle, double power) {
            if (idle == 0) {
                brakeDuration = 0;
                slide = Math.min(1, slide + Math.min(dt, Math.max(0, age)) / RETRACT);
                if (slide < 1) return;
                speed += (stage.speed * power - speed) * (1 - Math.exp(-dt / 13));
                angle = (angle + speed * dt) % 360;
                return;
            }
            if (brakeDuration == 0) {
                brakeAngle = angle;
                brakeSpeed = speed;
                brakeDistance = Math.rint((angle + 18 * speed) / 90) * 90 - angle;
                brakeDuration = Math.min(COAST, 12 + Math.abs(brakeDistance) * .75);
            }
            // Match the current velocity at release, then settle at a quarter turn with zero velocity.
            double t = Math.min(1, idle / brakeDuration);
            angle = brakeAngle + brakeDistance * t * t * (3 - 2 * t)
                + brakeSpeed * brakeDuration * t * (1 - t) * (1 - t);
            speed = (1 - t) * (6 * t * brakeDistance / brakeDuration + brakeSpeed * (1 - 3 * t));
            if (t >= 1) slide = Math.min(slide, Math.max(0, 1 - (idle - brakeDuration) / RETRACT));
        }

        void draw(double x, double y, double z) {
            supports.draw(x, y, z, 0);
            double pivot = (INNER + stage.reach) * .5;
            // Retract one block at both ends. The resulting swept volume clears both hub and rails.
            double extension = 1 - 2 * slide / (stage.reach - INNER + 1);
            for (int i = 0; i < arms.length; i++) {
                double shift = i < 2 ? pivot : -pivot;
                arms[i].draw(x, y, z, (float) angle, i % 2 == 0 ? shift : 0, i % 2 == 1 ? shift : 0, extension);
            }
        }
    }
}
