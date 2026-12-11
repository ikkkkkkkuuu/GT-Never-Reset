package com.xyp.gtneverreset.client.render;

import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartController;
import com.xyp.gtnrlib.client.shader.ShaderEffect;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class ArcaneStarChartRenderer {

    private static final float MIN_STAR_RADIUS = 9;
    private static final float MAX_STAR_RADIUS = 13;
    private static final float MIN_CORONA_RADIUS = 15.48f;
    private static final float MAX_CORONA_RADIUS = 17.802f;
    private static final int SPHERE_SLICES = 48;
    private static final int SPHERE_STACKS = 24;
    private static final float[][] SPHERE = createSphere();
    private static final ShaderEffect STAR = new ShaderEffect(
        new ResourceLocation(GTNeverReset.MODID, "shaders/arcane_star_chart/star.vert.glsl"),
        new ResourceLocation(GTNeverReset.MODID, "shaders/arcane_star_chart/star.frag.glsl"));

    private long startTick = Long.MIN_VALUE;

    public void render(World world, double x, double y, double z, float partialTicks, int rocketTier) {
        float tierFraction = (float) rocketTier / ArcaneStarChartController.MAX_STAR_ROCKET_TIER;
        float radius = MIN_STAR_RADIUS + (MAX_STAR_RADIUS - MIN_STAR_RADIUS) * tierFraction;
        float coronaRadius = MIN_CORONA_RADIUS + (MAX_CORONA_RADIUS - MIN_CORONA_RADIUS) * tierFraction;
        long tick = world.getTotalWorldTime();
        if (startTick == Long.MIN_VALUE || tick < startTick) startTick = tick;
        float seconds = (float) ((tick - startTick + (double) partialTicks) / 20.0);
        int textureUnit = GL11.glGetInteger(GL13.GL_ACTIVE_TEXTURE);

        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(x + 0.5, y + 0.5, z + 0.5);
            OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            GL11.glDepthMask(true);
            GL11.glEnable(GL11.GL_CULL_FACE);
            GL11.glCullFace(GL11.GL_BACK);

            Tessellator mesh = Tessellator.instance;
            if (!STAR.begin()) {
                GL11.glScaled(radius, radius, radius);
                GL11.glShadeModel(GL11.GL_SMOOTH);
                drawSphere(mesh, true);
                return;
            }

            try {
                STAR.uniform1f("radius", radius);
                STAR.uniform1f("coronaRadiusRatio", coronaRadius / radius);
                STAR.uniform1f("seconds", seconds);
                STAR.uniform1i("halo", 0);
                drawSphere(mesh, false);

                GL11.glDepthMask(false);
                GL11.glDisable(GL11.GL_CULL_FACE);
                GL11.glEnable(GL11.GL_BLEND);
                OpenGlHelper.glBlendFunc(GL11.GL_ONE, GL11.GL_ONE, GL11.GL_ZERO, GL11.GL_ONE);
                STAR.uniform1i("halo", 1);
                drawHalo(mesh);
            } finally {
                STAR.end();
            }
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
            OpenGlHelper.setActiveTexture(textureUnit);
        }
    }

    private static void drawSphere(Tessellator mesh, boolean flatColor) {
        mesh.startDrawing(GL11.GL_TRIANGLE_STRIP);
        for (int stack = 0; stack < SPHERE.length; stack++) {
            float[] strip = SPHERE[stack];
            if (stack > 0) {
                // Join adjacent strips with degenerate triangles to draw the sphere in one call.
                float[] previous = SPHERE[stack - 1];
                addSphereVertex(mesh, previous, previous.length - 3, flatColor);
                addSphereVertex(mesh, strip, 0, flatColor);
            }
            for (int i = 0; i < strip.length; i += 3) {
                addSphereVertex(mesh, strip, i, flatColor);
            }
        }
        mesh.draw();
    }

    private static void addSphereVertex(Tessellator mesh, float[] strip, int index, boolean flatColor) {
        float x = strip[index];
        float y = strip[index + 1];
        float z = strip[index + 2];
        if (flatColor) {
            float shade = 0.82f + 0.13f * y - 0.05f * x;
            mesh.setColorOpaque_F(shade, 0.72f * shade, 0.32f * shade);
        }
        mesh.addVertex(x, y, z);
    }

    private static void drawHalo(Tessellator mesh) {
        mesh.startDrawingQuads();
        mesh.addVertex(-1, -1, 0);
        mesh.addVertex(1, -1, 0);
        mesh.addVertex(1, 1, 0);
        mesh.addVertex(-1, 1, 0);
        mesh.draw();
    }

    private static float[][] createSphere() {
        float[][] strips = new float[SPHERE_STACKS][(SPHERE_SLICES + 1) * 6];
        for (int stack = 0; stack < SPHERE_STACKS; stack++) {
            float[] strip = strips[stack];
            double bottom = Math.PI * (stack / (double) SPHERE_STACKS - 0.5);
            double top = bottom + Math.PI / SPHERE_STACKS;
            for (int slice = 0; slice <= SPHERE_SLICES; slice++) {
                double longitude = 2 * Math.PI * slice / SPHERE_SLICES;
                double x = Math.cos(longitude);
                double z = Math.sin(longitude);
                int index = slice * 6;
                strip[index] = (float) (x * Math.cos(bottom));
                strip[index + 1] = (float) Math.sin(bottom);
                strip[index + 2] = (float) (z * Math.cos(bottom));
                strip[index + 3] = (float) (x * Math.cos(top));
                strip[index + 4] = (float) Math.sin(top);
                strip[index + 5] = (float) (z * Math.cos(top));
            }
        }
        return strips;
    }
}
