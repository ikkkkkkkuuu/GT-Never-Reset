package com.xyp.gtneverreset.client.render.beyondthestars.eye;

import static com.gtnewhorizon.gtnhlib.bytebuf.MemoryUtilities.memAlloc;
import static com.gtnewhorizon.gtnhlib.bytebuf.MemoryUtilities.memFree;

import java.nio.ByteBuffer;
import java.util.Random;

import net.minecraft.client.renderer.Tessellator;
import net.minecraftforge.common.util.ForgeDirection;

import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.gtnewhorizon.gtnhlib.client.renderer.shader.ShaderProgram;
import com.gtnewhorizon.gtnhlib.client.renderer.vao.IVertexArrayObject;
import com.gtnewhorizon.gtnhlib.client.renderer.vao.VertexBufferType;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.client.render.beyondthestars.BTSShaders;
import com.xyp.gtneverreset.client.render.beyondthestars.Billboard;
import com.xyp.gtneverreset.client.render.beyondthestars.FixedShapes;
import com.xyp.gtneverreset.client.render.beyondthestars.GlowSprite;
import com.xyp.gtneverreset.client.render.beyondthestars.Lod;
import com.xyp.gtneverreset.client.render.beyondthestars.MachineFx;
import com.xyp.gtneverreset.client.render.beyondthestars.Meshes;
import com.xyp.gtneverreset.client.render.beyondthestars.NoiseTex;
import com.xyp.gtneverreset.client.render.beyondthestars.RenderQuality;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityBeyondEyeStar;
import com.xyp.gtneverreset.common.machine.eye.EyeAttractorLook;
import com.xyp.gtneverreset.common.machine.eye.field.AttractorField;
import com.xyp.gtneverreset.common.machine.eye.star.EyeTransition;
import com.xyp.gtneverreset.config.BeyondTheStarsClientConfig;
import com.xyp.gtneverreset.utils.structure.BTSShapes;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.common.render.shader.MeshBuilder;
import gregtech.common.render.shader.ShaderHandle;
import gregtech.common.render.shader.ShaderProfile;
import gregtech.common.render.shader.ShaderRecipe;
import gregtech.common.render.shader.Uniform;
import gregtech.common.render.shader.VertexAttribute;

/** Client-side layered rendering for the Great Attractor. */
@SideOnly(Side.CLIENT)
final class EyeAttractorFx {

    /** The dark core's radius and the Einstein radius (2.4 x), blocks. */
    static final float CORE = 8.5f, EINSTEIN = CORE * 2.4f;
    /** The lensed backdrop's radius, blocks. */
    static final float SKY_RADIUS = 46f;
    static final float BOUND = 60f;
    private static final Collimators COLLIMATORS = Collimators.load();

    private record Collimators(float height, float spacing, float radius, float taper, float beamTop) {

        static Collimators load() {
            JsonObject jet = BTSShapes.manifest()
                .getAsJsonObject("machines")
                .getAsJsonObject("eye")
                .getAsJsonObject("jet9");
            JsonArray collars = jet.getAsJsonArray("collars");
            JsonObject first = collars.get(0)
                .getAsJsonObject();
            JsonObject second = collars.get(1)
                .getAsJsonObject();
            float height = first.get("yVoxel")
                .getAsFloat();
            float radius = first.get("radius")
                .getAsFloat();
            return new Collimators(
                height,
                second.get("yVoxel")
                    .getAsFloat() - height,
                radius,
                second.get("radius")
                    .getAsFloat() - radius,
                jet.getAsJsonArray("beamVoxelY")
                    .get(1)
                    .getAsFloat());
        }
    }

    private static final ShaderRecipe SKY = BTSShaders.recipe("bts_cosky")
        .required("u_Centre", "u_Eye", "u_Sky", "u_Lens")
        .sampler("u_Noise", NoiseTex.NOISE_UNIT)
        .modelUniform("u_ModelMatrix")
        .attribute("a_Position", VertexAttribute.POSITION)
        .attribute("a_UV", VertexAttribute.UV);
    private static final Uniform S_CENTRE = SKY.uniform("u_Centre");
    private static final Uniform S_EYE = SKY.uniform("u_Eye");
    private static final Uniform S_SKY = SKY.uniform("u_Sky");
    private static final Uniform S_LENS = SKY.uniform("u_Lens");
    static final BTSShaders.Program SKY_PROGRAM = BTSShaders.program("bts_cosky", SKY);
    private static final BTSShaders.Mesh SKY_SPHERE = SKY_PROGRAM.mesh(h -> Meshes.sphere(h, 48, 24));

    private static final ShaderRecipe PTS = BTSShaders.recipe("bts_copts")
        .required("u_Points", "u_CoTime", "u_CoFlow", "u_CoFlow2", "u_CoHalo", "u_CoWeb", "u_CoFate")
        .modelUniform("u_ModelMatrix")
        .attribute("a_Position", VertexAttribute.POSITION)
        .attribute("a_UV", VertexAttribute.UV);
    private static final Uniform P_POINTS = PTS.uniform("u_Points");
    private static final Uniform P_TIME = PTS.uniform("u_CoTime");
    private static final Uniform P_FLOW = PTS.uniform("u_CoFlow");
    private static final Uniform P_FLOW2 = PTS.uniform("u_CoFlow2");
    private static final Uniform P_HALO = PTS.uniform("u_CoHalo");
    private static final Uniform P_WEB = PTS.uniform("u_CoWeb");
    private static final Uniform P_FATE = PTS.uniform("u_CoFate");
    static final BTSShaders.Program POINTS_PROGRAM = BTSShaders.program("bts_copts", PTS);
    private static final BTSShaders.Mesh ATTRACTOR_POINTS = POINTS_PROGRAM.mesh(h -> build(h, attractorPoints()));

    private static final ShaderRecipe FX = BTSShaders.recipe("bts_cofx")
        .required("u_FxMode", "u_FxA", "u_FxB", "u_FxC", "u_FxD", "u_Cam")
        .sampler("u_Noise", NoiseTex.NOISE_UNIT)
        .modelUniform("u_ModelMatrix")
        .attribute("a_Position", VertexAttribute.POSITION)
        .attribute("a_UV", VertexAttribute.UV);
    private static final Uniform F_MODE = FX.uniform("u_FxMode");
    private static final Uniform F_A = FX.uniform("u_FxA");
    private static final Uniform F_B = FX.uniform("u_FxB");
    private static final Uniform F_C = FX.uniform("u_FxC");
    private static final Uniform F_D = FX.uniform("u_FxD");
    private static final Uniform F_CAM = FX.uniform("u_Cam");
    static final BTSShaders.Program FX_PROGRAM = BTSShaders.program("bts_cofx", FX);
    private static final BTSShaders.Mesh CORE_SPHERE = FX_PROGRAM.mesh(h -> Meshes.sphere(h, 40, 20));
    private static final int RING_SEGMENTS = 128;
    private static final int COLLAR_COUNT = 5;
    private static final BTSShaders.Mesh RINGS = FX_PROGRAM.mesh(h -> ribbons(h, COLLAR_COUNT, RING_SEGMENTS));

    /** The programs each object draws with (one array each: a frame allocates nothing). */
    static final BTSShaders.Program[] PROGRAMS = { SKY_PROGRAM, POINTS_PROGRAM, FX_PROGRAM, MachineFx.BEAM_PROGRAM,
        GlowSprite.PROGRAM };

    /** GL_VERTEX_PROGRAM_POINT_SIZE (= GL_PROGRAM_POINT_SIZE) and GL_POINT_SPRITE (legacy only). */
    private static final int PROGRAM_POINT_SIZE = 0x8642, POINT_SPRITE = 0x8861;
    /** The flow's group comes first in the Attractor's buffer (never thinned by LOD). */
    private static final int FLOW_MEMBERS = 12;
    /**
     * Where the flow's group sits on its filament (0 the core, 1 the far end, 200 blocks) when its 180 s warning
     * starts, and how far it creeps in by the surge: 0.90 to 0.80 (180 to 160 blocks out), well clear of the stack
     * and on the filament's visible dust (which fades out beyond 0.86).
     */
    static final double FLOW_FAR_U = 0.90, FLOW_CREEP_U = 0.10;

    private EyeAttractorFx() {}

    /** Every uniform and placement of one object this frame (one instance per renderer). */
    static final class Look {

        /** The voxel axes in the world (y is always up) and the centre, camera-relative. */
        final double[] ex = new double[3], ey = new double[3], ez = new double[3];
        double cx, cy, cz;
        /** The eye relative to the render origin. */
        final float[] eye = new float[3];
        final Matrix4f voxel = new Matrix4f();
        final float[] camV = new float[3];
        final float[] time = new float[4], flow = new float[4], flow2 = new float[4], halo = new float[4],
            web = new float[4], fate = new float[4], sky = new float[4], lens = new float[4];
        final float[] coreA = new float[4], coreB = new float[4], ringA = new float[4], ringB = new float[4],
            ringC = new float[4];
        final MachineFx.Beam beam = new MachineFx.Beam();
        final double[] beamTop = new double[3], beamBottom = new double[3];
        boolean beamOn, ringsOn;
        /** The share of each point buffer drawn (LOD). */
        float density;
        /** The L3 sprite's colour. */
        final float[] glow = new float[3];
    }

    private static void set(float[] a, double x, double y, double z, double w) {
        a[0] = (float) x;
        a[1] = (float) y;
        a[2] = (float) z;
        a[3] = (float) w;
    }

    private static float clamp01(double x) {
        return (float) Math.max(0, Math.min(1, x));
    }

    private static float smooth(double a, double b, double x) {
        final float t = clamp01((x - a) / (b - a));
        return t * t * (3 - 2 * t);
    }

    /**
     * The voxel frame of each horizontal facing (ForgeDirection 2..5): the world directions of voxel +x and +z. The
     * Eye's voxel offset (x, y, z) is (a, b, c) = (x, -y, -z) (EyeCentreRender.centreRel), so +x is a and +z is -c.
     */
    private static final double[][] FRAMES = new double[6][];

    private static double[] frameOf(int facing) {
        final int d = facing >= 2 && facing <= 5 ? facing : 2;
        double[] f = FRAMES[d];
        if (f == null) {
            final ExtendedFacing ef = ExtendedFacing.of(ForgeDirection.getOrientation(d));
            final int[] x = new int[3], z = new int[3];
            ef.getWorldOffset(new int[] { 1, 0, 0 }, x);
            ef.getWorldOffset(new int[] { 0, 0, -1 }, z);
            f = new double[] { x[0], x[1], x[2], z[0], z[1], z[2] };
            FRAMES[d] = f;
        }
        return f;
    }

    /** The voxel frame from the controller's facing, the centre camera-relative and the eye. */
    private static void frame(Look L, Input in, double cx, double cy, double cz) {
        final double[] f = frameOf(in.facing);
        L.ex[0] = f[0];
        L.ex[1] = f[1];
        L.ex[2] = f[2];
        L.ez[0] = f[3];
        L.ez[1] = f[4];
        L.ez[2] = f[5];
        L.ey[0] = 0;
        L.ey[1] = 1;
        L.ey[2] = 0;
        L.cx = cx;
        L.cy = cy;
        L.cz = cz;
        L.voxel.set(
            (float) L.ex[0],
            (float) L.ex[1],
            (float) L.ex[2],
            0f,
            0f,
            1f,
            0f,
            0f,
            (float) L.ez[0],
            (float) L.ez[1],
            (float) L.ez[2],
            0f,
            (float) cx,
            (float) cy,
            (float) cz,
            1f);
        final double rx = L.eye[0] - cx, ry = L.eye[1] - cy, rz = L.eye[2] - cz;
        final double vx = rx * L.ex[0] + ry * L.ex[1] + rz * L.ex[2];
        final double vy = rx * L.ey[0] + ry * L.ey[1] + rz * L.ey[2];
        final double vz = rx * L.ez[0] + ry * L.ez[1] + rz * L.ez[2];
        L.camV[0] = (float) vx;
        L.camV[1] = (float) vy;
        L.camV[2] = (float) vz;
    }

    /** {@code out} = the camera-relative world point of voxel (x, y, z). */
    private static void world(Look L, double x, double y, double z, double[] out) {
        out[0] = L.cx + L.ex[0] * x + L.ey[0] * y + L.ez[0] * z;
        out[1] = L.cy + L.ex[1] * x + L.ey[1] * y + L.ez[1] * z;
        out[2] = L.cz + L.ex[2] * x + L.ey[2] * y + L.ez[2] * z;
    }

    /** The beam's colours per grade: core, sheath (Magnetar violet, Ergomatter cyan, Superdense white). */
    private static final float[][] GRADE_CORE = { { 0.9f, 0.9f, 1f }, { 0.86f, 0.76f, 1f }, { 0.80f, 0.97f, 1f },
        { 1f, 1f, 1f } },
        GRADE_SHEATH = { { 0.6f, 0.6f, 0.8f }, { 0.66f, 0.51f, 1f }, { 0.33f, 0.83f, 0.94f }, { 0.82f, 0.86f, 1f } };

    /** The filament a flow comes down: one of its side's three, picked by the flow's arrival tick. */
    static int flowFilament(Input in) {
        final long h = in.flowSeed * 0x9E3779B97F4A7C15L;
        return (in.flowSide < 0 ? 3 : 0) + (int) Math.floorMod(h >>> 33, 3L);
    }

    /**
     * The Great Attractor this frame: {@code time} the shader clock, {@code detail} 3..1 (L0..L2), {@code day} 0..1,
     * {@code (cx, cy, cz)} the camera-relative centre.
     */
    static void computeAttractor(Look L, Input in, float time, int detail, float day, double cx, double cy, double cz) {
        frame(L, in, cx, cy, cz);
        final boolean lensing = BeyondTheStarsClientConfig.renderBackgroundLensing;
        // The Infall: out of the Zone of Avoidance, the filaments and the lens come up with V's ramp (600 s)
        final float emerge = in.infall ? Math.max(0.05f, clamp01(in.vRamp)) : 1f;
        // the streaming galaxies follow phi; renderParticles off leaves them out (the flow's group stays)
        final double streaming = RenderQuality.particles() ? Math.max(0.25, Math.min(1, in.phi / 4.0)) : 0;
        set(L.time, time, streaming, emerge, 1);
        // the halo: as many dots as the galaxies held, on a log scale (Laniakea's 100,000 fill it)
        final int held = Math.max(0, in.galaxies);
        final double v = Float.isNaN(in.v) ? 0 : in.v;
        set(L.halo, clamp01(Math.log10(1 + held) / 5.0), Math.max(-1, Math.min(1, v / 40.0)), 1, CORE);
        set(L.web, 0, 0, 0, 1);
        set(L.fate, 0, 0, 0, 0);
        flow(L, in, detail);
        set(L.sky, SKY_RADIUS, 0.5 + 0.32 * day, 1, time);
        final double stars = detail >= 3 ? 1 : detail == 2 ? 0.8 : 0.6;
        set(L.lens, EINSTEIN * emerge, (lensing ? 1 : 0.6) * emerge, lensing ? stars : -stars, detail >= 2 ? 2 : 1);
        // the dark core's faint rim, a little brighter with the galaxies held
        set(L.coreA, CORE, 0.8 + 0.05 * Math.log10(1 + held), 0, 0);
        set(L.coreB, 0.55, 0.62, 1, 0);
        // the beam: down the collimator stack, its colour the grade, its brightness and width rho
        final int grade = Math.max(0, Math.min(3, in.grade));
        final double rho = Math.max(0, Math.min(3, in.rho));
        L.beamOn = grade > 0 && rho > 0.01;
        final MachineFx.Beam b = L.beam;
        b.w0 = b.w1 = (float) (0.45 + 0.35 * rho);
        b.intensity = (float) Math.max(0.2, Math.min(1.1, 0.35 + 0.5 * rho));
        b.speed = 26f;
        b.rate = (float) (1 + 1.5 * rho);
        b.strand = 0.4f;
        b.pitch = 9f;
        b.fadeIn = 3f;
        b.fadeOut = 2f;
        b.seed = 9.1f;
        b.time = time;
        System.arraycopy(GRADE_CORE[grade], 0, b.core, 0, 3);
        System.arraycopy(GRADE_SHEATH[grade], 0, b.sheath, 0, 3);
        world(L, 0, COLLIMATORS.beamTop, 0, L.beamTop);
        world(L, 0, CORE * 1.02, 0, L.beamBottom);
        // the collars' glass channels pulse down the stack, as bright as the beam is against its barrel's best
        final float spool = L.beamOn ? clamp01(0.25 + 0.75 * rho / Math.max(1, Math.min(3, in.rhoMax))) : 0f;
        L.ringsOn = spool > 0.01f;
        set(L.ringA, 0.45, 1, time, spool);
        set(L.ringB, b.sheath[0], b.sheath[1], b.sheath[2], 0);
        // on top of each collar's glass channel (the collar's third layer), where the blocks do not hide it
        set(L.ringC, COLLIMATORS.height + 3, COLLIMATORS.spacing, COLLIMATORS.radius, COLLIMATORS.taper);
        L.density = detail >= 3 ? 1f : detail == 2 ? 0.5f : 0.15f;
        L.glow[0] = 0.55f;
        L.glow[1] = 0.65f;
        L.glow[2] = 1f;
    }

    /**
     * The Galactic Flow's group on its filament and the filament's highlight: seen far out through the 180 s warning,
     * falling in through the 240 s surge (an accepted group) or swinging past the core and out (a declined one), then
     * the captured galaxies spiralling into the halo for 25 s after the capture.
     */
    private static void flow(Look L, Input in, int detail) {
        set(L.flow, -1, 1, 0, 0);
        set(L.flow2, 0, 0, 0, 0);
        final boolean flowing = in.flowState != EyeAttractorLook.FLOW_NONE && !Double.isNaN(in.flowIn);
        if (!flowing) {
            // after the surge: the captured galaxies spiral into the halo and fade
            if (!Double.isNaN(in.captureAge) && in.captureAge >= 0 && in.captureAge < 25 && in.captureN > 0) {
                final int fil = flowFilament(in);
                final double q = in.captureAge / 25.0;
                set(L.flow, fil, 0.07 - 0.05 * q, 0, Math.min(12, in.captureN));
                set(L.flow2, 0, Math.min(12, in.captureN), 0, 1);
                L.fate[2] = 0;
            }
            return;
        }
        final double t = in.flowIn;
        final int fil = flowFilament(in);
        final boolean declined = in.flowState == EyeAttractorLook.FLOW_WARN_DECLINE
            || in.flowState == EyeAttractorLook.FLOW_PASSING;
        final double uc;
        float light = 1f, highlight;
        if (t >= 0) {
            // the warning: the group holds far out on its filament (160-180 blocks), creeping in, so the whole 180 s
            // it reads as coming, not as already at the stack. It used to fall to 0.45 (90 blocks) by the surge,
            // which put it beside the stack's top for most of the warning.
            uc = FLOW_FAR_U - FLOW_CREEP_U * (1 - Math.min(1, t / AttractorField.FLOW_WARN));
            light = smooth(0, 8, AttractorField.FLOW_WARN - t);
            highlight = smooth(0, 10, AttractorField.FLOW_WARN - t);
        } else {
            // the surge: from where the warning left it down to the capture (accepted), or past the core and out
            // (declined)
            final double tau = -t, from = FLOW_FAR_U - FLOW_CREEP_U;
            uc = declined ? from - (from + 0.5) * Math.min(1, tau / AttractorField.FLOW_DUR)
                : from - (from - 0.075) * smooth(0, AttractorField.FLOW_DUR, tau);
            highlight = 1 - smooth(220, 240, tau);
        }
        if (declined) highlight *= 0.5f;
        if (detail <= 1) highlight = 0;
        // during the surge the group stays on the filament; the capture (captureAt) takes it into the halo
        set(L.flow, fil, uc, declined ? 1 : 0, in.flowSize);
        set(L.flow2, highlight, declined ? 0 : in.flowSize, 0, light);
        L.fate[2] = declined ? 1 : 0;
    }

    /** Pass 0: the dark core, opaque and writing depth; the caller saved the state. */
    static boolean drawCore(Look L) {
        final ShaderHandle h = FX_PROGRAM.get();
        final IVertexArrayObject mesh = CORE_SPHERE.get();
        if (h == null || mesh == null) return false;
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        GL11.glDepthMask(true);
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glFrontFace(GL11.GL_CCW);
        GL11.glCullFace(GL11.GL_BACK);
        h.use();
        h.uploadModel(L.voxel);
        fx(h, 0, L.coreA, L.coreB, L.coreB, L.camV);
        mesh.bind();
        mesh.draw();
        mesh.unbind();
        ShaderProgram.clear();
        return true;
    }

    /** Pass 1, the Attractor: the lensed backdrop, the points, the collar rings, the beam (emissive state set). */
    static void drawAttractor(Look L) {
        drawSky(L);
        drawPoints(L);
        if (L.ringsOn) drawRings(L);
        if (L.beamOn) {
            GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
            MachineFx.drawBeam(L.beamTop, L.beamBottom, L.beam);
        }
    }

    private static void drawSky(Look L) {
        final ShaderHandle h = SKY_PROGRAM.get();
        final IVertexArrayObject mesh = SKY_SPHERE.get();
        if (h == null || mesh == null) return;
        GL11.glEnable(GL11.GL_CULL_FACE);
        GL11.glCullFace(GL11.GL_FRONT);
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE_MINUS_SRC_ALPHA);
        h.use();
        h.uploadModel(MODEL.translation((float) L.cx, (float) L.cy, (float) L.cz));
        GL20.glUniform3f(h.loc(S_CENTRE), (float) L.cx, (float) L.cy, (float) L.cz);
        GL20.glUniform3f(h.loc(S_EYE), L.eye[0], L.eye[1], L.eye[2]);
        u4(h, S_SKY, L.sky);
        u4(h, S_LENS, L.lens);
        mesh.bind();
        mesh.draw();
        mesh.unbind();
        ShaderProgram.clear();
        GL11.glCullFace(GL11.GL_BACK);
        GL11.glDisable(GL11.GL_CULL_FACE);
    }

    private static final Matrix4f MODEL = new Matrix4f();

    private static void drawPoints(Look L) {
        final ShaderHandle h = POINTS_PROGRAM.get();
        final IVertexArrayObject vao = ATTRACTOR_POINTS.get();
        if (h == null || vao == null) return;
        final boolean legacy = h.profile() == ShaderProfile.LEGACY;
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
        GL11.glEnable(PROGRAM_POINT_SIZE);
        if (legacy) GL11.glEnable(POINT_SPRITE);
        h.use();
        h.uploadModel(L.voxel);
        GL20.glUniform3f(h.loc(P_POINTS), (float) Lod.pixelsPerBlockAtUnit(), 1.0f, 28f);
        u4(h, P_TIME, L.time);
        u4(h, P_FLOW, L.flow);
        u4(h, P_FLOW2, L.flow2);
        u4(h, P_HALO, L.halo);
        u4(h, P_WEB, L.web);
        u4(h, P_FATE, L.fate);
        final int count = vao.getVBO()
            .getVertexCount();
        final int keep = FLOW_MEMBERS;
        final int n = Math.max(1, Math.min(count, keep + Math.round((count - keep) * L.density)));
        vao.bind();
        vao.draw(0, n);
        vao.unbind();
        ShaderProgram.clear();
        if (legacy) GL11.glDisable(POINT_SPRITE);
        GL11.glDisable(PROGRAM_POINT_SIZE);
    }

    private static void drawRings(Look L) {
        final ShaderHandle h = FX_PROGRAM.get();
        final IVertexArrayObject mesh = RINGS.get();
        if (h == null || mesh == null) return;
        GL11.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE);
        h.use();
        h.uploadModel(L.voxel);
        fx(h, 3, L.ringA, L.ringB, L.ringC, L.camV);
        mesh.bind();
        mesh.draw();
        mesh.unbind();
        ShaderProgram.clear();
    }

    private static void fx(ShaderHandle h, int mode, float[] a, float[] b, float[] c, float[] cam) {
        GL20.glUniform1f(h.loc(F_MODE), mode);
        u4(h, F_A, a);
        u4(h, F_B, b);
        u4(h, F_C, c);
        GL20.glUniform4f(h.loc(F_D), (float) (1.0 / Math.max(1e-3, Lod.pixelsPerBlockAtUnit())), 0f, 0f, 0f);
        GL20.glUniform3f(h.loc(F_CAM), cam[0], cam[1], cam[2]);
    }

    private static void u4(ShaderHandle h, Uniform u, float[] v) {
        GL20.glUniform4f(h.loc(u), v[0], v[1], v[2], v[3]);
    }

    /** The reduced-distance glow. The dark core is drawn separately. */
    static void drawSprite(Look L) {
        GlowSprite.draw(L.cx, L.cy, L.cz, EINSTEIN * 2.2, L.glow[0], L.glow[1], L.glow[2], 0.6f, 0.1f, 0.5f);
    }

    private static final double[] RA = new double[3], RB = new double[3];
    private static final double[] P = new double[3], Q = new double[3];

    /** The core, filaments and beam when the custom shaders are unavailable. */
    static void drawFixed(Look L, int pass) {
        final Tessellator t = Tessellator.instance;
        if (pass != 1) {
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glDepthMask(true);
            GL11.glEnable(GL11.GL_CULL_FACE);
            GL11.glFrontFace(GL11.GL_CCW);
            GL11.glCullFace(GL11.GL_BACK);
            FixedShapes.sphere(t, L.cx, L.cy, L.cz, FixedShapes.outside(CORE), 0f, 0f, 0f, 1f, 0f, false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glDepthMask(false);
            GL11.glDisable(GL11.GL_CULL_FACE);
        }
        if (pass == 0) return;
        // two-sided and no alpha cut-off for the flat layers (the caller's GlSave restores both)
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glDisable(GL11.GL_ALPHA_TEST);
        GL11.glDepthMask(false);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        final Billboard bb = Billboard.at(L.cx, L.cy, L.cz);
        if (bb == null) return;
        final double[] u = bb.u, v = bb.v;
        FixedShapes.ring(t, L.cx, L.cy, L.cz, u, v, CORE * 1.05, EINSTEIN * 1.4, 0.5f, 0.6f, 1f, 0.22f);
        t.startDrawingQuads();
        for (int f = 0; f < 6; f++) {
            for (int i = 0; i < 40; i++) {
                final double s = (i + 0.5) / 40;
                filament(f, s, P);
                world(L, P[0], P[1], P[2], Q);
                FixedShapes.billboardQuad(t, Q[0], Q[1], Q[2], u, v, 0.5 + 1.6 * s, 0.47f, 0.59f, 0.9f, 0.28f);
            }
        }
        t.draw();
        if (L.beamOn) {
            final float[] col = L.beam.sheath;
            fixedBeam(t, L, CORE, COLLIMATORS.beamTop, 0.6, col[0], col[1], col[2], 0.25f + 0.3f * L.beam.intensity);
        }
    }

    /** The fixed beam up the axis from voxel y {@code y0} to {@code y1}. */
    private static void fixedBeam(Tessellator t, Look L, double y0, double y1, double hw, float r, float g, float b,
        float alpha) {
        world(L, 0, y0, 0, RA);
        world(L, 0, y1, 0, RB);
        t.startDrawingQuads();
        lineQuad(t, RA, RB, hw, r, g, b, alpha, alpha * 0.6f);
        t.draw();
    }

    /** A camera-facing quad from a to b (camera-relative), half-width hw, alphas at each end (quads mode is on). */
    private static void lineQuad(Tessellator t, double[] a, double[] b, double hw, float r, float g, float bl,
        float alphaA, float alphaB) {
        final double dx = b[0] - a[0], dy = b[1] - a[1], dz = b[2] - a[2];
        // across: the segment's direction x the view direction to its start
        double wx = dy * a[2] - dz * a[1], wy = dz * a[0] - dx * a[2], wz = dx * a[1] - dy * a[0];
        final double wl = Math.sqrt(wx * wx + wy * wy + wz * wz);
        if (wl < 1e-6) return;
        wx *= hw / wl;
        wy *= hw / wl;
        wz *= hw / wl;
        t.setColorRGBA_F(r, g, bl, alphaA);
        t.addVertex(a[0] - wx, a[1] - wy, a[2] - wz);
        t.addVertex(a[0] + wx, a[1] + wy, a[2] + wz);
        t.setColorRGBA_F(r, g, bl, alphaB);
        t.addVertex(b[0] + wx, b[1] + wy, b[2] + wz);
        t.addVertex(b[0] - wx, b[1] - wy, b[2] - wz);
    }

    /** The filament's centre line (cosmos/lib.glsl coFilPoint), voxel coordinates. */
    static void filament(int f, double u, double[] out) {
        final double side = f < 3 ? 1 : -1;
        final double j = f < 3 ? f : f - 3;
        final double az = Math.toRadians(side > 0 ? 35 + 55 * j : 215 + 55 * j);
        final double el = Math.toRadians(side * (20 + 6 * j));
        final double dx = Math.cos(el) * Math.cos(az), dy = Math.sin(el), dz = Math.cos(el) * Math.sin(az);
        // e1 = normalize(dir x up) = normalize(-dz, 0, dx); e2 = e1 x dir
        final double l = Math.sqrt(dz * dz + dx * dx);
        final double e1x = -dz / l, e1y = 0, e1z = dx / l;
        final double e2x = e1y * dz - e1z * dy, e2y = e1z * dx - e1x * dz, e2z = e1x * dy - e1y * dx;
        final double ph = 1.7 * f;
        final double ax = Math.cos(ph) * e1x + Math.sin(ph) * e2x, ay = Math.cos(ph) * e1y + Math.sin(ph) * e2y,
            az2 = Math.cos(ph) * e1z + Math.sin(ph) * e2z;
        final double bx = -Math.sin(ph) * e1x + Math.cos(ph) * e2x, by = -Math.sin(ph) * e1y + Math.cos(ph) * e2y,
            bz = -Math.sin(ph) * e1z + Math.cos(ph) * e2z;
        final double bend = Math.sin(Math.PI * u) * (14 + 6 * j), wig = Math.sin(2 * Math.PI * u) * 6;
        out[0] = u * 200 * dx + bend * ax + wig * bx;
        out[1] = u * 200 * dy + bend * ay + wig * by;
        out[2] = u * 200 * dz + bend * az2 + wig * bz;
    }

    /** {@code n} ribbons of {@code segs} quads: position (across -1..1, along 0..1, ribbon id), UV (across, along). */
    private static IVertexArrayObject ribbons(ShaderHandle h, int n, int segs) {
        try (MeshBuilder m = MeshBuilder.of(h, n * segs * 6)) {
            for (int i = 0; i < n; i++) {
                for (int k = 0; k < segs; k++) {
                    final double s0 = (double) k / segs, s1 = (double) (k + 1) / segs;
                    m.vertex(-1, s0, i, 0, s0);
                    m.vertex(1, s0, i, 1, s0);
                    m.vertex(1, s1, i, 1, s1);
                    m.vertex(-1, s1, i, 0, s1);
                }
            }
            return m.build();
        }
    }

    /** A point list: position, group x 64 + filament x 8 + size, seed; shuffled after a fixed head. */
    static final class Pts {

        final float[] xyz, code, seed;
        int n;

        Pts(int capacity) {
            xyz = new float[capacity * 3];
            code = new float[capacity];
            seed = new float[capacity];
        }

        void add(double x, double y, double z, int group, int fil, double size, float s) {
            if (n == code.length) return;
            xyz[n * 3] = (float) x;
            xyz[n * 3 + 1] = (float) y;
            xyz[n * 3 + 2] = (float) z;
            code[n] = group * 64 + fil * 8 + (float) Math.max(0.05, Math.min(7.9, size));
            seed[n] = s;
            n++;
        }

        /** Shuffles every point from {@code from} on, so any prefix is a fair sample (LOD draws a prefix). */
        Pts shuffled(long seedValue, int from) {
            final Random r = new Random(seedValue);
            for (int i = n - 1; i > from; i--) {
                final int j = from + r.nextInt(i - from + 1);
                for (int k = 0; k < 3; k++) {
                    final float t = xyz[i * 3 + k];
                    xyz[i * 3 + k] = xyz[j * 3 + k];
                    xyz[j * 3 + k] = t;
                }
                final float c = code[i];
                code[i] = code[j];
                code[j] = c;
                final float s = seed[i];
                seed[i] = seed[j];
                seed[j] = s;
            }
            return this;
        }
    }

    private static IVertexArrayObject build(ShaderHandle h, Pts p) {
        final int stride = h.vertexFormat()
            .getVertexSize();
        if (stride != 20)
            throw new IllegalStateException("bts_copts: expected position + UV (20 bytes), got " + stride);
        final ByteBuffer buf = memAlloc(p.n * stride);
        try {
            for (int i = 0; i < p.n; i++) {
                final int base = i * stride;
                buf.putFloat(base, p.xyz[i * 3]);
                buf.putFloat(base + 4, p.xyz[i * 3 + 1]);
                buf.putFloat(base + 8, p.xyz[i * 3 + 2]);
                buf.putFloat(base + 12, p.code[i]);
                buf.putFloat(base + 16, p.seed[i]);
            }
            buf.position(0)
                .limit(p.n * stride);
            return VertexBufferType.IMMUTABLE.allocate(h.vertexFormat(), GL11.GL_POINTS, buf, p.n);
        } finally {
            memFree(buf);
        }
    }

    private static double gauss(Random r, double sigma, double cap) {
        return Math.max(-cap, Math.min(cap, r.nextGaussian() * sigma));
    }

    /**
     * The Great Attractor's points (13,212): the flow's group of 12 first, then (shuffled) 6 x 2,000 filament dust
     * points (45 % in three twisted strands, the rest a Gaussian haze round the braid), 600 streaming galaxies (100
     * per filament) and 600 halo dots.
     */
    static Pts attractorPoints() {
        final Random r = new Random(0x5EED_00A9L);
        final Pts p = new Pts(FLOW_MEMBERS + 6 * 2000 + 600 + 600);
        for (int i = 0; i < FLOW_MEMBERS; i++) {
            p.add(i, gauss(r, 0.6, 1.4), gauss(r, 0.6, 1.4), 3, 0, 2.2 + 0.8 * r.nextDouble(), r.nextFloat());
        }
        for (int f = 0; f < 6; f++) {
            for (int i = 0; i < 2000; i++) {
                final double u0 = r.nextDouble();
                double a, b;
                if (r.nextDouble() < 0.45) {
                    final double ang = r.nextInt(3) * 2.0944 + u0 * 14 + f;
                    final double rr = 0.55 + gauss(r, 0.12, 0.4);
                    a = rr * Math.cos(ang);
                    b = rr * Math.sin(ang);
                } else {
                    a = gauss(r, 0.45, 1.3);
                    b = gauss(r, 0.45, 1.3);
                }
                p.add(u0, a, b, 0, f, 0.45 + 0.35 * r.nextDouble(), r.nextFloat());
            }
        }
        for (int i = 0; i < 600; i++) {
            final double s = r.nextDouble();
            p.add(
                r.nextDouble(),
                gauss(r, 0.6, 1.4),
                0.35 + 0.55 * r.nextDouble(),
                1,
                i % 6,
                1.3 + 1.6 * s * s,
                r.nextFloat());
        }
        for (int i = 0; i < 600; i++) {
            p.add(
                10.5 + 12 * r.nextDouble(),
                gauss(r, 0.5, 1.4),
                r.nextDouble() * 2 * Math.PI,
                2,
                0,
                0.42,
                r.nextFloat());
        }
        return p.shuffled(0xA9L, FLOW_MEMBERS);
    }

    /** Reused client input for one frame of the synchronized state. */
    static final class Input {

        int facing;
        boolean infall;
        byte grade, flowState, flowSide, flowSize;
        float rho, rhoMax, phi, vRamp, v;
        long flowSeed;
        int captureN, galaxies;
        double flowIn, captureAge;

        Input fill(TileEntityBeyondEyeStar tile, double now) {
            facing = tile.getFacing();
            infall = tile.getTransition() == EyeTransition.Type.INFALL.from;
            EyeAttractorLook snapshot = tile.getAttractor();
            if (snapshot == null) {
                grade = 0;
                flowState = EyeAttractorLook.FLOW_NONE;
                flowSide = 1;
                flowSize = 0;
                rho = 0;
                rhoMax = 8;
                phi = 1;
                vRamp = 1;
                v = 0;
                flowSeed = 0;
                flowIn = Double.NaN;
                captureAge = Double.NaN;
                captureN = 0;
                galaxies = 0;
                return this;
            }
            grade = snapshot.beamGrade();
            flowState = snapshot.flowState();
            flowSide = snapshot.flowSide();
            flowSize = snapshot.flowSize();
            rho = snapshot.beamRho();
            rhoMax = snapshot.beamRhoMax();
            phi = snapshot.phi();
            vRamp = snapshot.ramp();
            v = snapshot.voidPressure();
            flowSeed = snapshot.flowAt();
            flowIn = flowSeed == 0 ? Double.NaN : (flowSeed - now) / 20.0;
            captureAge = snapshot.captureAt() == 0 ? Double.NaN : (now - snapshot.captureAt()) / 20.0;
            captureN = snapshot.captureCount();
            galaxies = snapshot.galaxies();
            return this;
        }
    }
}
