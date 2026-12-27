package com.xyp.gtnrlib.client.fx.world;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.client.renderer.Tessellator;

import org.lwjgl.opengl.GL11;

import com.xyp.gtnrlib.client.fx.world.FxInductionStack.Stage;
import com.xyp.gtnrlib.client.fx.world.FxRenderHelper.Sprite;
import com.xyp.gtnrlib.utils.Vec3d;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Current along fixed octagonal rails, two travelling field lines and a discharge across the pole gap. */
@SideOnly(Side.CLIENT)
final class FxInductionField {

    private static final double TAU = Math.PI * 2;
    private static final int SEGMENTS = 128, SAMPLES = 256;
    private static final Vec3d UP = new Vec3d(0, 1, 0);
    private static final FxArcRenderer.Style MAIN = FxArcRenderer.colored(0x1046FF, 2.65);
    private static final FxArcRenderer.Style BRANCH = FxArcRenderer.colored(0x224BFF, 1.18);
    private final Vec3d center, axis, normal, core, terminal;
    private final Vec3d[][] rails;
    private final Vec3d[][] lines = new Vec3d[2][SAMPLES + 1];
    private final double[] heights = new double[SAMPLES + 1], radii = new double[SAMPLES + 1];
    private final Stage[] stages;
    final double[] angles;
    private final int bottom, top;
    private float intensity, flash;
    private double phase, pulse;

    FxInductionField(Vec3d center, Vec3d axis, int bottom, int top, int electrodeHeight, Stage[] stages) {
        this.center = center;
        this.axis = axis;
        normal = axis.cross(UP);
        this.stages = stages;
        this.bottom = bottom;
        this.top = top;
        core = center.add(0, electrodeHeight, 0);
        terminal = center.add(0, top + .5, 0);
        angles = new double[stages.length];
        rails = new Vec3d[stages.length][SEGMENTS + 1];
        for (int i = 0; i < stages.length; i++) {
            Stage stage = stages[i];
            double radius = stage.radius() + .75;
            double diagonal = radius + stage.halfEdge() + .45;
            for (int j = 0; j <= SEGMENTS; j++) {
                double a = j * TAU / SEGMENTS;
                double x = Math.cos(a), z = -Math.sin(a);
                double distance = Math
                    .min(radius / Math.max(Math.abs(x), Math.abs(z)), diagonal / (Math.abs(x) + Math.abs(z)));
                rails[i][j] = center.add(x * distance, stage.height(), z * distance);
            }
        }
        int band = 0;
        for (int i = 0; i <= SAMPLES; i++) {
            double y = bottom + (top - bottom) * (double) i / SAMPLES;
            while (band < stages.length && y > stages[band].height()) band++;
            double low = band == 0 ? bottom : stages[band - 1].height();
            double high = band == stages.length ? top : stages[band].height();
            heights[i] = y;
            double wave = Math.sin(Math.PI * (y - low) / (high - low));
            radii[i] = 1.75 + 10 * wave * wave;
        }
    }

    void render(double charge, double now, double power, double idle) {
        intensity = (float) (Math.sqrt(power) * Math.max(0, 1 - idle / 30));
        if (intensity < .01F) return;
        phase = charge;
        // A discharge launches a pulse down the shaft. The return time leaves a short quiet interval.
        double cycle = charge % 86;
        pulse = top - cycle * (top - bottom) / 68;
        flash = (float) Math.max(0, 1 - cycle / 7);
        for (int i = 0; i <= SAMPLES; i++) {
            double a = heights[i] * .30 + phase * .089;
            double r = radii[i] * (.76 + .24 * intensity);
            lines[0][i] = center.add(r * Math.cos(a), heights[i], r * Math.sin(a));
            lines[1][i] = center.add(-r * Math.cos(a), heights[i], r * Math.sin(a));
        }
        FxRenderHelper.renderGlow(Sprite.STREAK, () -> {
            for (int i = 0; i < stages.length; i++) drawRail(i);
            for (int side = 0; side < lines.length; side++) drawHelix(side);
        });
        // A blue underlayer keeps the arc and plasma readable against a bright daytime sky.
        FxRenderHelper.render(() -> {
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            discharge(now);
            FxRenderHelper.sphere(core, coreRadius(), 28, 16, .04F, .31F, .96F, intensity, .38);
        });
        FxRenderHelper.renderGlow(Sprite.RADIAL, this::corona);
    }

    private double pulseAt(double y) {
        double d = (y - pulse) / 5;
        return 1 / (1 + d * d);
    }

    private void drawRail(int level) {
        var rail = rails[level];
        double surge = pulseAt(stages[level].height());
        for (int i = 0; i < SEGMENTS; i++) {
            double a = i * TAU / SEGMENTS - angles[level];
            double peak = .5 + .5 * Math.cos(a * 4);
            peak *= peak;
            peak *= peak;
            float alpha = (float) ((.19 + .58 * peak + .52 * surge) * intensity);
            beam(rail[i], rail[i + 1], .20 + .12 * peak, alpha);
        }
    }

    private void drawHelix(int side) {
        var line = Arrays.asList(lines[side]);
        FxRenderHelper.path(line, i -> 1.45, i -> color(.03F, side == 1 ? .24F : .55F, 1, helixAlpha(i) * .46F));
        FxRenderHelper
            .path(line, i -> .32, i -> color(side == 1 ? .40F : .22F, side == 1 ? .60F : 1F, 1, helixAlpha(i)));
    }

    private float helixAlpha(int index) {
        return (float) ((.64 + pulseAt(heights[index]) * .35) * intensity);
    }

    private static void beam(Vec3d from, Vec3d to, double width, float alpha) {
        color(.03F, .55F, 1, alpha * .52F);
        FxRenderHelper.glowRibbon(from, to, width * 4.5, width * 4.5);
        color(.22F, 1, 1, Math.min(1, alpha));
        FxRenderHelper.glowRibbon(from, to, width, width);
    }

    private void discharge(double now) {
        for (int side = -1; side <= 1; side += 2) {
            Vec3d tip = core.add(axis.scale(side * 5.5));
            var bolt = arc(tip, core, now + 13 * side, 12, .85);
            FxArcRenderer.drawPath(bolt, MAIN, intensity);
            for (int fork = 0; fork < 2; fork++) {
                Vec3d root = bolt.get(3 + 4 * fork);
                double t = now * .28 + side * 3 + fork * 4;
                var end = root.add(axis.scale(-side * 1.8))
                    .add(normal.scale(1.1 * Math.cos(t)))
                    .add(0, (fork == 0 ? 1 : -1) * (1.6 + .55 * Math.sin(t)), 0);
                FxArcRenderer.drawPath(arc(root, end, now + fork, 6, .38), BRANCH, intensity * .85F);
            }
        }
        if (flash > 0) FxArcRenderer.drawPath(arc(core, terminal, now, 14, 1.3), MAIN, flash * intensity);
    }

    private List<Vec3d> arc(Vec3d from, Vec3d to, double time, int segments, double spread) {
        List<Vec3d> points = new ArrayList<>(segments + 1);
        Vec3d delta = to.subtract(from);
        Vec3d cross = Math.abs(delta.y()) > 4 ? axis : UP;
        for (int i = 0; i <= segments; i++) {
            double t = i / (double) segments;
            double amplitude = spread * Math.sin(Math.PI * t);
            double offset = Math.sin(time * .43 + i * 2.14) + .4 * Math.sin(time * .89 - i * 4.68);
            points.add(
                from.add(delta.scale(t))
                    .add(cross.scale(amplitude * offset))
                    .add(normal.scale(amplitude * Math.cos(time * .51 + i * 3.72))));
        }
        return points;
    }

    private double coreRadius() {
        return 1.28 + .10 * Math.sin(phase * .23) + .32 * flash;
    }

    private void corona() {
        double radius = coreRadius();
        glow(core, radius * 3.4, .005F, .16F, 1, .53F);
        glow(core, radius * 1.75, .08F, .59F, 1, .86F);
        glow(core, radius, .96F, 1, 1, 1);
        for (int side = -1; side <= 1; side += 2) {
            glow(core.add(axis.scale(5.35 * side)), 2.6, .22F, .6F, 1, .82F);
        }
        for (int i = 0; i < stages.length; i++) {
            var stage = stages[i];
            float surge = (float) pulseAt(stage.height());
            for (int j = 0; j < 4; j++) {
                double angle = angles[i] + j * Math.PI / 2;
                double turn = angle / TAU;
                glow(sample(rails[i], turn - Math.floor(turn)), 2.4 + 2.2 * surge, .17F, .76F, 1, .93F);
                double r = stage.reach() - 1;
                glow(
                    center.add(r * Math.cos(angle), stage.height(), -r * Math.sin(angle)),
                    3 + 3 * surge,
                    .10F,
                    .58F,
                    1,
                    .85F);
            }
        }
        for (int i = 0; i < 48; i++) {
            int side = i % 2;
            double t = (phase * .011 + i * .618034) % 1;
            if (side == 1) t = 1 - t;
            glow(sample(lines[side], t), .55 + .75 * pulseAt(bottom + (top - bottom) * t), .53F, .94F, 1, .96F);
        }
    }

    private static Vec3d sample(Vec3d[] path, double t) {
        double position = t * (path.length - 1);
        int start = Math.min(path.length - 2, (int) position);
        return path[start].add(
            path[start + 1].subtract(path[start])
                .scale(position - start));
    }

    private void glow(Vec3d pos, double size, float r, float g, float b, float alpha) {
        color(r, g, b, alpha * intensity);
        FxRenderHelper.glow(pos, size, 0);
    }

    private static void color(float r, float g, float b, float alpha) {
        Tessellator.instance.setColorRGBA_F(r, g, b, alpha);
    }
}
