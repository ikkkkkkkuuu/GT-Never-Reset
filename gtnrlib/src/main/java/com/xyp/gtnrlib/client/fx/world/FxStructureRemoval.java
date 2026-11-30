package com.xyp.gtnrlib.client.fx.world;

import java.nio.DoubleBuffer;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;
import com.xyp.gtnrlib.animation.StructureRemoval;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Reverses a structure reveal using geometry baked directly from the blocks in the world. */
@SideOnly(Side.CLIENT)
public final class FxStructureRemoval {

    private static final DoubleBuffer PLANE = BufferUtils.createDoubleBuffer(4);

    private final World world;
    private final StructureRemoval removal;
    private final FxBlockMesh mesh = new FxBlockMesh();
    private final int[] xs, ys, zs;
    private long[] positions;
    private int scanned, captured;
    private boolean prepared, unavailable;

    public FxStructureRemoval(World world, StructureRemoval removal, long[] positions) {
        this.world = world;
        this.removal = removal;
        unavailable = positions.length == 0 || positions.length > FxBlockMesh.MAX_BLOCKS;
        int count = unavailable ? 0 : positions.length;
        this.positions = positions;
        xs = new int[count];
        ys = new int[count];
        zs = new int[count];
        if (!unavailable)
            mesh.beginPreparation(this, world, xs, ys, zs, removal.minX(), removal.minY(), removal.minZ(), 3);
    }

    public boolean covers(int x, int y, int z) {
        return removal.contains(x, y, z);
    }

    public boolean expired(World current) {
        return current != world || unavailable
            || world.getTotalWorldTime() >= removal.removalTick() + StructureRemoval.EXTRACT_TICKS;
    }

    public void close() {
        mesh.release();
    }

    public void render(Minecraft minecraft, float partial, double cameraX, double cameraY, double cameraZ,
        long compileBudgetNanos) {
        if (expired(minecraft.theWorld)) return;
        long tick = world.getTotalWorldTime();
        if (!prepared && tick >= removal.startTick()) {
            // Never open a partial mesh or try to compile a display list after the server starts taking blocks out.
            unavailable = true;
            return;
        }
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT
                | GL11.GL_POLYGON_BIT
                | GL11.GL_LINE_BIT
                | GL11.GL_LIGHTING_BIT
                | GL11.GL_TRANSFORM_BIT
                | GL11.GL_TEXTURE_BIT);
        GL11.glPushMatrix();
        try {
            if (!prepared && compileBudgetNanos > 0) prepare(System.nanoTime() + compileBudgetNanos);
            double age = tick + partial - removal.startTick();
            if (age < 0 || !prepared) return;
            FxStructureDeployment.prepareStructureRendering(minecraft);
            FxStructureDeployment.useTextureTint();
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
            GL11.glPolygonOffset(-1, -1);

            double extraction = Math.max(0, (age - StructureRemoval.OPEN_TICKS) / StructureRemoval.EXTRACT_TICKS);
            GL11.glTranslated(
                removal.minX() - cameraX,
                removal.minY() - cameraY + 4 * extraction * extraction,
                removal.minZ() - cameraZ);
            if (age < StructureRemoval.OPEN_TICKS) {
                double opening = age / StructureRemoval.OPEN_TICKS;
                double cut = (removal.maxY() - removal.minY()) * (1 - opening);
                PLANE.clear();
                PLANE.put(0)
                    .put(1)
                    .put(0)
                    .put(-cut)
                    .flip();
                GL11.glClipPlane(GL11.GL_CLIP_PLANE0, PLANE);
                GL11.glEnable(GL11.GL_CLIP_PLANE0);
                FxStructureDeployment.textureTint(.65f, .87f, 1, (float) (.68 * opening));
                mesh.draw();
                return;
            }

            float solid = (float) Math.max(0, 1 - extraction * 2.5);
            if (solid > 0) {
                FxStructureDeployment.textureTint(.77f, .9f, 1, solid);
                mesh.draw();
            }
            GL11.glPolygonMode(GL11.GL_FRONT_AND_BACK, GL11.GL_LINE);
            GL11.glEnable(GL11.GL_POLYGON_OFFSET_LINE);
            GL11.glLineWidth(1.5f);
            float wire = (float) Math.min(extraction * 4, Math.max(0, 1 - extraction));
            FxStructureDeployment.textureTint(.45f, .8f, 1, wire);
            mesh.draw();
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private void prepare(long deadline) {
        if (positions != null) {
            while (scanned < positions.length && System.nanoTime() < deadline) {
                long position = positions[scanned++];
                int x = CoordinatePacker.unpackX(position), y = CoordinatePacker.unpackY(position);
                int z = CoordinatePacker.unpackZ(position);
                if (!world.blockExists(x, y, z) || world.isAirBlock(x, y, z)) continue;
                xs[captured] = x;
                ys[captured] = y;
                zs[captured] = z;
                mesh.addCell(captured++);
            }
            if (scanned < positions.length) return;
            positions = null;
            if (captured == 0) {
                unavailable = true;
                return;
            }
        }
        long remaining = deadline - System.nanoTime();
        if (remaining > 0) prepared = mesh.compile(remaining);
    }
}
