package com.xyp.gtnrlib.client.fx.world;

import net.minecraft.client.Minecraft;
import net.minecraft.world.World;

import org.lwjgl.opengl.GL11;

import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;
import com.xyp.gtnrlib.animation.StructureRemoval;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Covers each piece with white before it is removed and leaves its wire outline behind. */
@SideOnly(Side.CLIENT)
public final class FxStructureRemoval {

    private static final int UPDATE_GRACE_TICKS = 2;
    private static final int SHELL_FADE_TICKS = 6;
    private static final int OUTLINE_FADE_TICKS = 20;
    private static final int IDLE_TICKS = 400;

    private final World world;
    private final StructureRemoval removal;
    private final FxBlockMesh[] pieces;
    private final int[] groupEnds;
    private final long[] completedAt;
    private final int[] xs, ys, zs;
    private long[] positions;
    private int scanned, captured, captureGroup, compileGroup, completedGroups;
    private long whiteStarted = -1, finishedAt = -1, lastEvent;
    private boolean prepared, unavailable, firstWhite, cancelled;

    public FxStructureRemoval(World world, StructureRemoval removal, long[] positions, int[] groupEnds) {
        this.world = world;
        this.removal = removal;
        this.positions = positions;
        this.groupEnds = groupEnds;
        lastEvent = world.getTotalWorldTime();
        int count = positions.length;
        xs = new int[count];
        ys = new int[count];
        zs = new int[count];
        completedAt = new long[groupEnds.length];
        pieces = new FxBlockMesh[groupEnds.length];
        for (int group = 0; group < pieces.length; group++) {
            FxBlockMesh mesh = new FxBlockMesh();
            pieces[group] = mesh;
            mesh.beginPreparation(mesh, world, xs, ys, zs, removal.minX(), removal.minY(), removal.minZ(), 3);
        }
    }

    public boolean covers(int x, int y, int z) {
        return removal.contains(x, y, z);
    }

    public boolean canAcknowledge() {
        return firstWhite;
    }

    public void progress(int completed) {
        long now = world.getTotalWorldTime();
        lastEvent = now;
        int count = Math.min(completed, pieces.length);
        if (count <= completedGroups) return;
        if (!prepared) {
            unavailable = true;
            return;
        }
        while (completedGroups < count) completedAt[completedGroups++] = now;
        whiteStarted = now;
    }

    public void finish(boolean cancelled) {
        if (!prepared) {
            unavailable = true;
            return;
        }
        this.cancelled = cancelled;
        if (!cancelled) progress(pieces.length);
        finishedAt = world.getTotalWorldTime();
    }

    public boolean expired(World current) {
        if (current != world || unavailable) return true;
        long now = world.getTotalWorldTime();
        if (finishedAt < 0) return now - lastEvent >= IDLE_TICKS;
        int fade = cancelled ? SHELL_FADE_TICKS : UPDATE_GRACE_TICKS + SHELL_FADE_TICKS + OUTLINE_FADE_TICKS;
        return now - finishedAt >= fade;
    }

    public void close() {
        for (FxBlockMesh piece : pieces) piece.release();
    }

    public void render(Minecraft minecraft, float partial, double cameraX, double cameraY, double cameraZ,
        long compileBudgetNanos) {
        if (expired(minecraft.theWorld)) return;
        long tick = world.getTotalWorldTime();
        if (!prepared && tick - removal.startTick() >= StructureRemoval.READY_TIMEOUT_TICKS) {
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
                | GL11.GL_TEXTURE_BIT);
        GL11.glPushMatrix();
        try {
            if (!prepared && compileBudgetNanos > 0) prepare(System.nanoTime() + compileBudgetNanos);
            if (!prepared) return;
            if (whiteStarted < 0) whiteStarted = tick;
            double now = tick + partial;
            FxStructureDeployment.prepareStructureRendering(minecraft);
            FxStructureDeployment.useTextureTint();
            GL11.glDepthMask(false);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glAlphaFunc(GL11.GL_GREATER, .01f);
            GL11.glEnable(GL11.GL_POLYGON_OFFSET_FILL);
            GL11.glPolygonOffset(-1, -1);
            GL11.glTranslated(removal.minX() - cameraX, removal.minY() - cameraY, removal.minZ() - cameraZ);

            for (int group = 0; group < pieces.length && group <= completedGroups; group++) {
                float cover = cover(group, now);
                if (cover <= 0) continue;
                FxStructureDeployment.textureTint(1, 1, 1, cover);
                pieces[group].draw();
            }
            if (completedGroups == 0 && !cancelled && now - whiteStarted >= StructureRemoval.WHITE_TICKS)
                firstWhite = true;
            drawOutlines(now);
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private void drawOutlines(double now) {
        if (completedGroups == 0) return;
        float finishFade = finishedAt < 0 ? 1
            : cancelled ? fadeAfter(now, finishedAt, SHELL_FADE_TICKS)
                : fadeAfter(now, finishedAt + UPDATE_GRACE_TICKS + SHELL_FADE_TICKS, OUTLINE_FADE_TICKS);
        GL11.glPolygonMode(GL11.GL_FRONT_AND_BACK, GL11.GL_LINE);
        GL11.glEnable(GL11.GL_POLYGON_OFFSET_LINE);
        GL11.glLineWidth(1.5f);
        for (int group = 0; group < completedGroups; group++) {
            float outline = finishFade * (1 - cover(group, now));
            if (outline <= 0) continue;
            FxStructureDeployment.textureTint(.8f, .94f, 1, outline);
            pieces[group].draw();
        }
    }

    private float cover(int group, double now) {
        float alpha = group < completedGroups
            ? fadeAfter(now, completedAt[group] + UPDATE_GRACE_TICKS, SHELL_FADE_TICKS)
            : (float) Math.min(1, (now - whiteStarted) / StructureRemoval.WHITE_TICKS);
        return cancelled ? Math.min(alpha, fadeAfter(now, finishedAt, SHELL_FADE_TICKS)) : alpha;
    }

    private static float fadeAfter(double now, long start, int ticks) {
        return (float) Math.max(0, 1 - Math.max(0, now - start) / ticks);
    }

    private void prepare(long deadline) {
        if (positions != null) {
            while (scanned < positions.length && System.nanoTime() < deadline) {
                while (scanned >= groupEnds[captureGroup]) captureGroup++;
                long position = positions[scanned++];
                int x = CoordinatePacker.unpackX(position), y = CoordinatePacker.unpackY(position);
                int z = CoordinatePacker.unpackZ(position);
                if (!world.blockExists(x, y, z) || world.isAirBlock(x, y, z)) continue;
                xs[captured] = x;
                ys[captured] = y;
                zs[captured] = z;
                pieces[captureGroup].addCell(captured++);
            }
            if (scanned < positions.length) return;
            positions = null;
            if (captured == 0) {
                unavailable = true;
                return;
            }
        }
        while (compileGroup < pieces.length) {
            long remaining = deadline - System.nanoTime();
            if (remaining <= 0 || !pieces[compileGroup].compile(remaining)) return;
            compileGroup++;
        }
        prepared = true;
    }
}
