package com.xyp.gtnrlib.client.fx.world;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;

import org.lwjgl.opengl.GL11;

import com.xyp.gtnrlib.utils.Vec3d;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/** Rigid block groups with individual pivots. The world and its collision data are never modified. */
@SideOnly(Side.CLIENT)
public final class FxOrbitalStructure {

    private static final int REBUILD_TICKS = 12;
    private static final int SPIN_UP_TICKS = 30;

    private final World world;
    private final int x, y, z;
    private final Vec3d center;
    private double radius, trailRadius;
    private final List<Part> parts = new ArrayList<>();
    private final List<Trail> trails = new ArrayList<>();
    private final LongOpenHashSet chunks = new LongOpenHashSet();
    private long startTick = -1;
    private long nextChunkCheck;
    private boolean loaded;

    public FxOrbitalStructure(World world, int x, int y, int z) {
        this.world = world;
        this.x = x;
        this.y = y;
        this.z = z;
        center = new Vec3d(x + .5, y + .5, z + .5);
    }

    /** Positions and rotation axis are in world space. A negative period reverses rotation. */
    public void addPart(int[] xs, int[] ys, int[] zs, double[] axis, int periodTicks) {
        addPart(xs, ys, zs, axis, periodTicks, 0, 0, 0);
    }

    /** The pivot offset is measured from the structure's center in world axes. */
    public void addPart(int[] xs, int[] ys, int[] zs, double[] axis, int periodTicks, int offsetX, int offsetY,
        int offsetZ) {
        if (xs.length != ys.length || xs.length != zs.length
            || xs.length > FxBlockMesh.MAX_BLOCKS
            || periodTicks == 0
            || axis.length != 3) throw new IllegalArgumentException("Invalid rotating block group");
        FxBlockMesh mesh = new FxBlockMesh();
        mesh.beginPreparation(this, world, xs, ys, zs, x + offsetX, y + offsetY, z + offsetZ, 4);
        for (int i = 0; i < xs.length; i++) {
            chunks.add(ChunkCoordIntPair.chunkXZ2Int(xs[i] >> 4, zs[i] >> 4));
            mesh.addCell(i);
        }
        Vec3d pivot = center.add(offsetX, offsetY, offsetZ);
        double reach = FxCamera.rotationRadius(x + offsetX, y + offsetY, z + offsetZ, xs, ys, zs);
        radius = Math.max(radius, Math.sqrt(center.distanceToSqr(pivot)) + reach);
        parts.add(new Part(mesh, xs, ys, zs, axis, periodTicks, offsetX, offsetY, offsetZ, pivot, reach));
    }

    /** Adds a light trace just beyond a rotor's edge. The path is computed once in pivot space. */
    public void addTrail(double[] axis, double radius, int periodTicks, double phase, int rgb) {
        Vec3d normal = new Vec3d(axis[0], axis[1], axis[2]).normalize();
        Vec3d right = Vec3d.rightOf(normal)
            .scale(radius);
        Vec3d up = normal.cross(right);
        List<Vec3d> path = new ArrayList<>();
        for (int i = 0; i <= Trail.SEGMENTS; i++) {
            double angle = phase - Math.copySign(Math.PI * .82 * (1 - i / (double) Trail.SEGMENTS), periodTicks);
            path.add(
                right.scale(Math.cos(angle))
                    .add(up.scale(Math.sin(angle))));
        }
        trails.add(new Trail(path, normal, periodTicks, FxArcRenderer.colored(rgb, 4.5)));
        trailRadius = Math.max(trailRadius, Math.abs(radius) + 6);
    }

    public boolean isVisible() {
        return startTick >= 0;
    }

    public void render(Minecraft minecraft, double cameraX, double cameraY, double cameraZ, float partial,
        long budget) {
        long tick = world.getTotalWorldTime();
        if (tick >= nextChunkCheck) {
            nextChunkCheck = tick + 10;
            loaded = hasTerrain();
        }
        if (!loaded) {
            if (isVisible()) showTerrain();
            return;
        }
        // Compiling, switching terrain masks and advancing the clock must not depend on the viewing direction.
        FxCamera.capture();
        boolean inView = FxCamera.inView(center, Math.max(radius, trailRadius));
        if (!inView && isVisible()) return;
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        try {
            if (!isVisible()) {
                long deadline = System.nanoTime() + budget;
                for (Part part : parts) {
                    if (!part.mesh.compile(deadline - System.nanoTime())) return;
                }
                // The real blocks remain visible during compilation. Give the terrain renderer time to switch.
                for (Part part : parts) FxBlockMask.show(part, world, part.xs, part.ys, part.zs);
                startTick = tick;
            }
            if (!inView) return;
            FxStructureDeployment.prepareStructureRendering(minecraft);
            double age = Math.max(0, tick - startTick + partial - REBUILD_TICKS);
            double travel = age < SPIN_UP_TICKS ? age * age / (2 * SPIN_UP_TICKS) : age - SPIN_UP_TICKS / 2.0;
            GL11.glPushMatrix();
            try {
                GL11.glTranslated(x + .5 - cameraX, y + .5 - cameraY, z + .5 - cameraZ);
                for (Part part : parts) {
                    if (!FxCamera.inView(part.pivot, part.radius)) continue;
                    GL11.glPushMatrix();
                    try {
                        GL11.glTranslated(part.offsetX, part.offsetY, part.offsetZ);
                        GL11.glRotated(
                            360 * (travel % part.period) / part.period,
                            part.axis[0],
                            part.axis[1],
                            part.axis[2]);
                        GL11.glTranslated(-.5, -.5, -.5);
                        part.mesh.draw();
                    } finally {
                        GL11.glPopMatrix();
                    }
                }
                float intensity = (float) Math.min(1, age / SPIN_UP_TICKS);
                if (!trails.isEmpty() && FxCamera.inView(center, trailRadius))
                    for (Trail trail : trails) trail.draw(travel, intensity);
            } finally {
                GL11.glPopMatrix();
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    // The 1.7 client chunk provider reports chunkExists even for its empty placeholder.
    private boolean hasTerrain() {
        var iterator = chunks.iterator();
        while (iterator.hasNext()) {
            long chunk = iterator.nextLong();
            if (world.getChunkFromChunkCoords((int) chunk, (int) (chunk >> 32))
                .isEmpty()) return false;
        }
        return true;
    }

    private void showTerrain() {
        for (Part part : parts) FxBlockMask.remove(part);
        startTick = -1;
    }

    /** Called on the render thread on stop, world unload or texture reload. */
    public void release() {
        showTerrain();
        for (Part part : parts) part.mesh.release();
        parts.clear();
        chunks.clear();
        trails.clear();
        radius = trailRadius = 0;
    }

    private record Part(FxBlockMesh mesh, int[] xs, int[] ys, int[] zs, double[] axis, int period, int offsetX,
        int offsetY, int offsetZ, Vec3d pivot, double radius) {}

    private record Trail(List<Vec3d> points, Vec3d normal, int period, FxArcRenderer.Style style) {

        private static final int SEGMENTS = 48;

        private void draw(double travel, float intensity) {
            GL11.glPushMatrix();
            try {
                GL11.glRotated(360 * (travel % period) / period, normal.x(), normal.y(), normal.z());
                FxRenderHelper.renderLocal(
                    () -> FxArcRenderer.drawPath(points, style, i -> intensity * i * i / (SEGMENTS * SEGMENTS)));
                FxRenderHelper.renderLocalGlow(FxRenderHelper.Sprite.RADIAL, () -> {
                    Vec3d head = points.get(SEGMENTS);
                    var color = style.glow();
                    Tessellator.instance.setColorRGBA_F(color.red(), color.green(), color.blue(), .85F * intensity);
                    FxRenderHelper.localGlow(head, 2.7);
                    Tessellator.instance.setColorRGBA_F(1, 1, 1, intensity);
                    FxRenderHelper.localGlow(head, .82);
                });
            } finally {
                GL11.glPopMatrix();
            }
        }
    }
}
