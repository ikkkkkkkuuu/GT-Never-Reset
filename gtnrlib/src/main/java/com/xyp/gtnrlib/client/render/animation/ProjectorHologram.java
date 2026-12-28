package com.xyp.gtnrlib.client.render.animation;

import java.util.Arrays;

import net.minecraft.client.renderer.Tessellator;

import org.lwjgl.opengl.GL11;

import com.xyp.gtnrlib.client.fx.world.FxVoxelOutline;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
final class ProjectorHologram {

    private static final int[][] FACES = { { 0, 1, 5, 4 }, { 6, 7, 3, 2 }, { 1, 0, 2, 3 }, { 4, 5, 7, 6 },
        { 0, 4, 6, 2 }, { 5, 1, 3, 7 } };
    private static final int[] COLORS = { 0x097bd9, 0x65faff, 0x14c9ff, 0x14c9ff, 0x188aff, 0x188aff };
    private static final ProjectorMiniature[] CACHED = new ProjectorMiniature[4];
    private static int lists, next;

    private ProjectorHologram() {}

    static void invalidate() {
        Arrays.fill(CACHED, null);
    }

    static void draw(ProjectorMiniature model) {
        GL11.glPushMatrix();
        GL11.glPushAttrib(GL11.GL_LINE_BIT);
        try {
            GL11.glTranslatef(-model.width() * .5f, -model.height() * .5f, -model.depth() * .5f);
            GL11.glScalef(
                model.width() / model.columns(),
                model.height() / model.rows(),
                model.depth() / model.slices());
            GL11.glLineWidth(1.5f);
            if (lists == 0) lists = GL11.glGenLists(CACHED.length);
            if (lists == 0) {
                emit(model);
                return;
            }
            for (int i = 0; i < CACHED.length; i++) if (CACHED[i] == model) {
                GL11.glCallList(lists + i);
                return;
            }
            int slot = next;
            next = (next + 1) % CACHED.length;
            CACHED[slot] = null;
            GL11.glNewList(lists + slot, GL11.GL_COMPILE);
            try {
                emit(model);
            } finally {
                GL11.glEndList();
            }
            CACHED[slot] = model;
            GL11.glCallList(lists + slot);
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    private static void emit(ProjectorMiniature model) {
        var t = Tessellator.instance;
        t.startDrawingQuads();
        try {
            var cells = model.cells.iterator();
            while (cells.hasNext()) {
                long cell = cells.nextLong();
                int x = FxVoxelOutline.unpackX(cell), y = FxVoxelOutline.unpackY(cell),
                    z = FxVoxelOutline.unpackZ(cell);
                for (int side = 0; side < 6; side++) {
                    int step = (side & 1) == 0 ? -1 : 1;
                    long neighbor = FxVoxelOutline
                        .pack(x + (side >= 4 ? step : 0), y + (side < 2 ? step : 0), z + (side / 2 == 1 ? step : 0));
                    if (model.cells.contains(neighbor)) continue;
                    t.setColorRGBA_I(COLORS[side], side == 1 ? 117 : 78);
                    for (int corner : FACES[side])
                        t.addVertex(x + (corner & 1), y + (corner >> 1 & 1), z + (corner >> 2 & 1));
                }
            }
        } finally {
            t.draw();
        }
        FxVoxelOutline.merged(t, model.cells, 0x98fbff, 230);
    }
}
