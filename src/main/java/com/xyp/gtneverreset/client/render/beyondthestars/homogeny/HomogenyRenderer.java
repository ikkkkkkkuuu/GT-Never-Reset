package com.xyp.gtneverreset.client.render.beyondthestars.homogeny;

import java.util.Map;
import java.util.WeakHashMap;

import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.client.render.beyondthestars.BTSShaders;
import com.xyp.gtneverreset.client.render.beyondthestars.DeferredDraws;
import com.xyp.gtneverreset.client.render.beyondthestars.GlSave;
import com.xyp.gtneverreset.client.render.beyondthestars.GlowSprite;
import com.xyp.gtneverreset.client.render.beyondthestars.GpuTimer;
import com.xyp.gtneverreset.client.render.beyondthestars.Layers;
import com.xyp.gtneverreset.client.render.beyondthestars.Lod;
import com.xyp.gtneverreset.client.render.beyondthestars.MachineFx;
import com.xyp.gtneverreset.client.render.beyondthestars.NoiseTex;
import com.xyp.gtneverreset.client.render.beyondthestars.RenderClock;
import com.xyp.gtneverreset.client.render.beyondthestars.RenderQuality;
import com.xyp.gtneverreset.common.machine.multiblock.HomogenyController;
import com.xyp.gtneverreset.config.BeyondTheStarsClientConfig;
import com.xyp.gtneverreset.utils.structure.BTSShapes;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;

/** Renders the mixing vortex, feed streams, and top glow in the Homogeny's voxel coordinates. */
@SideOnly(Side.CLIENT)
public final class HomogenyRenderer {

    /** The column's air: radius and half-height in voxel blocks. */
    private static final float COL_R = 11.85f, COL_H = 26.45f;
    /** Feed vessels: distance from the axis; the T1 and T2 angles (degrees). */
    private static final double VESSEL_R = 38;
    private static final int[] VESSELS_T1 = { 30, 150, 270 }, VESSELS_T2 = { 90, 210, 330 };
    /** March steps and noise octaves per tier L0..L2. */
    private static final int[][] STEPS = { { 10, 2 }, { 8, 2 }, { 6, 1 } };

    private static final Map<HomogenyController, State> STATES = new WeakHashMap<>();
    private static final Matrix4f MODEL = new Matrix4f();
    private static final MachineFx.Volume VOL = new MachineFx.Volume();
    private static final MachineFx.Beam BEAM = new MachineFx.Beam();
    private static final double[] C = new double[3], CAM = new double[3], P0 = new double[3], P1 = new double[3],
        P2 = new double[3];

    private static final DeferredDraws.Draw<HomogenyController> DRAW = HomogenyRenderer::renderNow;
    private static final BTSShaders.Program[] PROGRAMS = { MachineFx.VOL_PROGRAM, MachineFx.BEAM_PROGRAM,
        GlowSprite.PROGRAM };
    private static final float[] PRODUCT = new float[3], FEED = new float[3];

    private HomogenyRenderer() {}

    /** Queues the effect for the render pass after translucent blocks. */
    public static void render(HomogenyController m, double x, double y, double z, float partialTicks) {
        if (BeyondTheStarsClientConfig.renderHomogeny && m.renderTier() > 0) {
            DeferredDraws.add(DRAW, PROGRAMS, m, x, y, z, partialTicks);
        }
    }

    private static void renderNow(HomogenyController m, double x, double y, double z, float partialTicks) {
        if (!BeyondTheStarsClientConfig.renderHomogeny || RenderQuality.hidden()) return;
        final IGregTechTileEntity base = m.getBaseMetaTileEntity();
        if (base == null || m.renderTier() <= 0) return;
        State s = STATES.get(m);
        if (s == null) STATES.put(m, s = new State());
        if (!s.frame.update(m.getExtendedFacing())) return;
        s.frame.at(x, y, z, 0, 0, 0, C);
        final double dist = Math.sqrt(C[0] * C[0] + C[1] * C[1] + C[2] * C[2]);
        final Lod.Tier tier = RenderQuality.tier(m, COL_H, dist, PROGRAMS);
        if (!tier.shaded()) return;
        // Ease into a running vortex over about a second and ease out over about two.
        final long now = System.nanoTime();
        final float dt = s.lastNanos == 0 ? 0f : Math.min(0.25f, (now - s.lastNanos) / 1e9f);
        s.lastNanos = now;
        final float target = base.isActive() ? 1f : 0f;
        if (s.activity < 0) s.activity = target;
        s.activity += (target - s.activity) * Math.min(1f, dt * (target > s.activity ? 1.2f : 0.6f));
        GpuTimer.begin("homogeny");
        final boolean glCheck = RenderQuality.glCheckBegin(m);
        try {
            draw(m, s, x, y, z, tier, RenderClock.seconds(base.getWorld(), partialTicks), s.activity);
        } finally {
            RenderQuality.glCheckEnd(m, glCheck, "the Homogeny");
            GpuTimer.end();
        }
    }

    private static void draw(HomogenyController m, State s, double x, double y, double z, Lod.Tier tier, float time,
        float act) {
        final int t = Math.max(1, Math.min(HomogenyController.MAX_TIER, m.renderTier()));
        final float[] product = rgb(m.renderColour(3), PRODUCT);
        final int[] noiseWas = NoiseTex.bind();
        GlSave save = Layers.emissive();
        try {
            if (tier == Lod.Tier.L3) {
                GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
                GlowSprite
                    .draw(C[0], C[1], C[2], 24, product[0], product[1], product[2], 0.25f + 0.5f * act, 0.18f, 0.45f);
                return;
            }
            // The vortex uses premultiplied alpha.
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
            s.frame.model(MODEL, C);
            s.frame.camLocal(C, CAM);
            final MachineFx.Volume v = VOL;
            v.mode = 0f;
            v.a = COL_R;
            v.b = COL_R;
            v.y0 = -COL_H;
            v.y1 = COL_H;
            v.time = time;
            v.steps = STEPS[tier.ordinal()][0];
            v.octaves = STEPS[tier.ordinal()][1];
            v.va[0] = t;
            v.va[1] = act;
            v.va[2] = 0.3f;
            v.va[3] = 1f;
            for (int i = 0; i < 3; i++) {
                rgb(m.renderColour(i), i == 0 ? v.vb : i == 1 ? v.vc : v.vd);
            }
            System.arraycopy(product, 0, v.ve, 0, 3);
            if (!MachineFx.drawVolume(MODEL, CAM, v)) return;

            // The feed streams and top glow blend additively.
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
            if (tier != Lod.Tier.L2) {
                for (int k = 0; k < (t >= 2 ? 6 : 3); k++) {
                    final int deg = k < 3 ? VESSELS_T1[k] : VESSELS_T2[k - 3];
                    final double a = Math.toRadians(deg), ca = Math.cos(a), sa = Math.sin(a);
                    s.frame.at(x, y, z, VESSEL_R * ca, 9.0, VESSEL_R * sa, P0);
                    s.frame.at(x, y, z, 25 * ca, 22.0, 25 * sa, P1);
                    s.frame.at(x, y, z, 12.4 * ca, 15.0, 12.4 * sa, P2);
                    final float[] c = rgb(m.renderColour(k % 3), FEED);
                    final MachineFx.Beam b = BEAM;
                    b.w0 = 0.45f;
                    b.w1 = 0.6f;
                    b.intensity = 0.1f + 0.85f * act;
                    b.speed = 3f + 6f * act;
                    b.time = time;
                    b.strand = 0.6f;
                    b.rate = 0.4f + 1.4f * act;
                    b.fadeIn = 1.2f;
                    b.fadeOut = 1.5f;
                    b.seed = k * 3.7f;
                    b.pitch = 4f;
                    b.core[0] = 0.55f + 0.45f * c[0];
                    b.core[1] = 0.55f + 0.45f * c[1];
                    b.core[2] = 0.55f + 0.45f * c[2];
                    b.sheath[0] = c[0];
                    b.sheath[1] = c[1];
                    b.sheath[2] = c[2];
                    MachineFx.drawBeam(P0, P1, P2, MachineFx.bezierLength(P0, P1, P2), b);
                }
            }
            s.frame.at(x, y, z, 0, 27.5, 0, P0);
            GlowSprite
                .draw(P0[0], P0[1], P0[2], 11, product[0], product[1], product[2], 0.12f + 0.3f * act, 0.25f, 0.5f);
        } finally {
            save.restore();
            NoiseTex.unbind(noiseWas);
        }
    }

    /** {@code c} (0xRRGGBB) as 0..1 floats into the first three entries of {@code out}; returns {@code out}. */
    private static float[] rgb(int c, float[] out) {
        out[0] = ((c >> 16) & 255) / 255f;
        out[1] = ((c >> 8) & 255) / 255f;
        out[2] = (c & 255) / 255f;
        return out;
    }

    private static final class State {

        final Frame frame = new Frame();
        float activity = -1;
        long lastNanos;
    }

    private static final class Frame {

        /** The voxel origin's block centre, as an offset from the controller block's minimum corner. */
        private final double[] origin = new double[3];
        /** World directions of the voxel +x, +y (up) and +z axes. */
        private final double[] ex = new double[3], ey = new double[3], ez = new double[3];

        private ExtendedFacing facing;
        private boolean valid;

        /** Recomputes the voxel axes and center when the controller changes facing. */
        boolean update(ExtendedFacing f) {
            if (f == null) return false;
            if (f == facing) return valid;
            facing = f;
            valid = false;
            try {
                final JsonObject m = BTSShapes.manifest()
                    .getAsJsonObject("machines")
                    .getAsJsonObject("homogeny");
                final int turns = m.has("turns") ? m.get("turns")
                    .getAsInt() : 0;
                final JsonArray rel = m.getAsJsonObject("centre")
                    .getAsJsonArray("rel");
                final int[] c = offset(
                    f,
                    new int[] { rel.get(0)
                        .getAsInt(),
                        rel.get(1)
                            .getAsInt(),
                        rel.get(2)
                            .getAsInt() });
                for (int i = 0; i < 3; i++) origin[i] = c[i] + 0.5;
                axis(f, turns, 1, 0, 0, ex);
                axis(f, turns, 0, 1, 0, ey);
                axis(f, turns, 0, 0, 1, ez);
                valid = true;
            } catch (RuntimeException missing) {
                valid = false;
            }
            return valid;
        }

        private static int[] offset(ExtendedFacing f, int[] abc) {
            final int[] xyz = new int[3];
            f.getWorldOffset(abc, xyz);
            return xyz;
        }

        /** The world direction of the voxel unit vector (x, y, z). */
        private static void axis(ExtendedFacing f, int turns, int x, int y, int z, double[] out) {
            int vx = x, vz = z;
            for (int i = 0; i < ((turns % 4) + 4) % 4; i++) {
                final int nx = -vz;
                vz = vx;
                vx = nx;
            }
            final int[] w = offset(f, new int[] { vx, -y, -vz });
            for (int i = 0; i < 3; i++) out[i] = w[i];
        }

        /**
         * {@code out} = the camera-relative world position of voxel point (vx, vy, vz), for a controller whose block
         * minimum corner is at camera-relative (x, y, z).
         */
        void at(double x, double y, double z, double vx, double vy, double vz, double[] out) {
            for (int i = 0; i < 3; i++) {
                final double base = i == 0 ? x : i == 1 ? y : z;
                out[i] = base + origin[i] + ex[i] * vx + ey[i] * vy + ez[i] * vz;
            }
        }

        /** Maps voxel coordinates into camera-relative coordinates. */
        void model(Matrix4f out, double[] c) {
            out.set(
                (float) ex[0],
                (float) ex[1],
                (float) ex[2],
                0f,
                (float) ey[0],
                (float) ey[1],
                (float) ey[2],
                0f,
                (float) ez[0],
                (float) ez[1],
                (float) ez[2],
                0f,
                (float) c[0],
                (float) c[1],
                (float) c[2],
                1f);
        }

        /** The camera (the origin of camera-relative space) in voxel coordinates, for a voxel origin at {@code c}. */
        void camLocal(double[] c, double[] out) {
            out[0] = -(c[0] * ex[0] + c[1] * ex[1] + c[2] * ex[2]);
            out[1] = -(c[0] * ey[0] + c[1] * ey[1] + c[2] * ey[2]);
            out[2] = -(c[0] * ez[0] + c[1] * ez[1] + c[2] * ez[2]);
        }
    }
}
