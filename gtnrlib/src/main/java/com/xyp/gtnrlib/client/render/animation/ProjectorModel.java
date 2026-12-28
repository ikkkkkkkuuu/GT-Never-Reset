package com.xyp.gtnrlib.client.render.animation;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import javax.imageio.ImageIO;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.resources.IReloadableResourceManager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import com.xyp.gtnrlib.client.animation.HmiFirstPerson;
import com.xyp.gtnrlib.client.animation.ProjectorMotion;
import com.xyp.gtnrlib.client.render.animation.ProjectorGeometry.Part;
import com.xyp.gtnrlib.client.render.animation.ProjectorGeometry.Point;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class ProjectorModel {

    private static final float UNIT = 1f / 16, WRIST = 5.76f;
    private static final int ATTRIBUTES = GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT
        | GL11.GL_TEXTURE_BIT
        | GL11.GL_COLOR_BUFFER_BIT
        | GL11.GL_DEPTH_BUFFER_BIT;
    private static final Part[] PARTS = Part.values();
    private static final Map<ResourceLocation, Boolean> SLEEVES = new HashMap<>();
    private static int lists;
    private static ResourceLocation metal;

    private ProjectorModel() {}

    static boolean firstPerson(ItemStack rendered, float partial, float dip) {
        if (rendered != null && !ProjectorMotion.matches(rendered)) return false;
        var mc = Minecraft.getMinecraft();
        var player = mc.thePlayer;
        if (mc.gameSettings.thirdPersonView != 0 || !HmiFirstPerson.INSTANCE.enabled()) return false;
        var pose = ProjectorMotion.of(player);
        if (pose == null) return false;

        float lift = pose.lift(partial), read = pose.read(partial), twist = pose.inspection(partial);
        float step = player.limbSwing - player.limbSwingAmount * (1 - partial);
        float stride = player.prevLimbSwingAmount + (player.limbSwingAmount - player.prevLimbSwingAmount) * partial;
        float walk = Math.min(1, stride) * (1 - .9f * lift);
        float strideSway = walk * (float) Math.sin(step);
        float swing = (float) Math.sin(player.getSwingProgress(partial) * Math.PI);
        float aspect = Math.min(1, mc.displayWidth / (mc.displayHeight * 1.57f));
        float x = (.473f - .126f * lift - .13f * read) * aspect + .013f * strideSway;
        float y = -.437f + .103f * lift
            + .065f * read
            - dip * (.55f + .24f * dip)
            + .055f * swing
            + .014f * walk * (float) Math.cos(2 * step)
            + .003f * (1 - .75f * lift) * (float) Math.sin(2.2f * pose.time(partial));
        float z = -.837f - .112f * lift - .02f * read - .10f * swing;
        float yaw = 213 - 21 * lift + 44 * read + 3 * twist + 1.2f * strideSway;
        float pitch = -16 + 6 * lift - 15 * read - 18 * swing - 5 * dip;
        float roll = -20 + 11 * lift - 18 * read - 8 * twist + 1.5f * strideSway;
        GL11.glPushAttrib(ATTRIBUTES);
        try {
            GL11.glEnable(GL12.GL_RESCALE_NORMAL);
            GL11.glPushMatrix();
            try {
                // Roll at the wrist, then aim the arm. The downward pitch keeps the shoulder below the frame.
                GL11.glTranslatef(x, y, z);
                GL11.glRotatef(yaw, 0, 1, 0);
                GL11.glRotatef(pitch, 1, 0, 0);
                GL11.glRotatef(roll, 0, 0, 1);
                GL11.glRotatef(90, 1, 0, 0);
                GL11.glTranslatef(6 * UNIT, -(2 + WRIST) * UNIT, 0);
                FirstPersonArmRenderer.render(false, 0, pose, partial);
            } finally {
                GL11.glPopMatrix();
            }
            if (dip < .15f) FirstPersonArmRenderer.tapProjector(x, y, z, yaw, pitch, roll, pose.tap(partial), partial);
        } finally {
            GL11.glPopAttrib();
            RenderHelper.disableStandardItemLighting();
        }
        return true;
    }

    static void register() {
        ((IReloadableResourceManager) Minecraft.getMinecraft()
            .getResourceManager()).registerReloadListener(manager -> {
                SLEEVES.clear();
                ProjectorHologram.invalidate();
            });
    }

    static boolean coversWrist(EntityPlayer player, ItemStack chest) {
        if (chest == null || !(chest.getItem() instanceof ItemArmor)) return false;
        return SLEEVES.computeIfAbsent(RenderBiped.getArmorResource(player, chest, 1, null), ProjectorModel::hasSleeve);
    }

    private static boolean hasSleeve(ResourceLocation texture) {
        // The vanilla armor UV layout reserves rows 20..31 for the arm. Many plates only cover the shoulder.
        try (var input = Minecraft.getMinecraft()
            .getResourceManager()
            .getResource(texture)
            .getInputStream()) {
            var image = ImageIO.read(input);
            if (image == null) return true;
            for (int y = 26; y <= 29; y++) for (int x = 40; x < 56; x++) {
                if ((image.getRGB(x * image.getWidth() / 64, y * image.getHeight() / 32) >>> 24) > 25) return true;
            }
            return false;
        } catch (IOException ignored) {
            // Generated armor textures can exist only on the GPU.
            return true;
        }
    }

    static void renderOnArm(boolean armored, ProjectorMotion motion, float partial) {
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(-UNIT, WRIST * UNIT, 0);
            GL11.glRotatef(-90, 1, 0, 0);
            GL11.glScalef(UNIT, UNIT, UNIT);
            render(armored, motion, partial);
        } finally {
            GL11.glPopMatrix();
        }
    }

    static void render(boolean armored, ProjectorMotion motion, float partial) {
        float deploy = motion == null ? 0 : motion.deploy(partial);
        float lock = motion == null ? 0 : motion.lock(partial);
        GL11.glPushAttrib(ATTRIBUTES);
        GL11.glPushMatrix();
        try {
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            if (metal == null) metal = brushedSteel();
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(metal);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_ALPHA_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(true);
            if (lists == 0) compile();
            if (armored) {
                GL11.glPushMatrix();
                GL11.glScalef(1.5f, 1.5f, 1);
                draw(Part.CUFF);
                GL11.glPopMatrix();
                GL11.glTranslatef(0, 1.11f, 0);
            } else draw(Part.CUFF);
            draw(Part.CARRIER);

            float open = smooth(deploy * 1.55f);
            shutter(Part.LEFT, -1, open);
            shutter(Part.RIGHT, 1, open);
            GL11.glTranslated(0, .137 * smooth((deploy - .2f) * 1.65f), ProjectorGeometry.OPTIC);
            draw(Part.LENS);
            for (int i = 0; i < 4; i++) {
                float travel = smooth((deploy - (i % 2) * .09f) * 1.5f);
                GL11.glPushMatrix();
                GL11.glRotatef(i * 90, 0, 1, 0);
                GL11.glTranslatef(0, .067f * travel, .23f * travel);
                draw(Part.JAW);
                GL11.glPopMatrix();
            }
            if (deploy > .39f) draw(Part.LIGHTS);
            if (lock > .001f) {
                GL11.glPushMatrix();
                GL11.glRotatef((1 - lock) * 7, 0, 1, 0);
                GL11.glTranslatef(0, -.11f * (1 - lock), 0);
                draw(Part.LOCK);
                GL11.glPopMatrix();
            }
            float time = motion == null ? 0 : motion.time(partial);
            GL11.glPushMatrix();
            GL11.glRotatef(52 * deploy + (float) Math.sin(time * 2) * 9 * deploy, 0, 1, 0);
            draw(Part.ROTOR);
            GL11.glPopMatrix();

            float show = smooth((deploy - .47f) / .53f);
            if (motion != null && show > .001f) {
                GL11.glDisable(GL11.GL_TEXTURE_2D);
                OpenGlHelper.setActiveTexture(OpenGlHelper.lightmapTexUnit);
                GL11.glDisable(GL11.GL_TEXTURE_2D);
                OpenGlHelper.setActiveTexture(OpenGlHelper.defaultTexUnit);
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                GL11.glDepthMask(false);
                GL11.glTranslatef(0, 2.8f, 0);
                float size = (.65f - .12f * lock) * show;
                GL11.glScalef(size, size, size);
                var preview = motion.preview();
                if (preview != null && !preview.isEmpty()) {
                    draw(Part.BEAM);
                    GL11.glTranslated(0, 2.01 + .065 * Math.sin(3 * time) + preview.height() * .5, 0);
                    GL11.glRotatef(motion.previewYaw(partial), 0, 1, 0);
                    ProjectorHologram.draw(preview);
                    GL11.glTranslated(0, Math.sin(time * 4.1) * preview.height() * .5, 0);
                } else GL11.glTranslatef(0, .32f, 0);
                draw(Part.SCAN);
            }
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private static void shutter(Part part, int side, float open) {
        GL11.glPushMatrix();
        double x = side * ProjectorGeometry.HINGE;
        GL11.glTranslated(x + side * .145 * open, ProjectorGeometry.PIVOT + .083 * open, 0);
        GL11.glRotatef(32 * side * open, 0, 0, 1);
        GL11.glTranslated(-x, -ProjectorGeometry.PIVOT, 0);
        draw(part);
        GL11.glPopMatrix();
    }

    private static float smooth(float x) {
        float t = Math.max(0, Math.min(1, x));
        return t * t * (3 - 2 * t);
    }

    private static ResourceLocation brushedSteel() {
        var texture = new DynamicTexture(32, 32);
        int[] pixels = texture.getTextureData();
        for (int y = 0; y < 32; y++) for (int x = 0; x < 32; x++) {
            int row = (y * 17 ^ y * 71) & 15;
            int grain = (x * 41 + y * 83 ^ x * y * 29) & 31;
            int tone = Math.min(255, 202 + row + grain + (x % 8 == 0 ? 9 : 0));
            pixels[y * 32 + x] = 0xff000000 | tone * 0x010101;
        }
        pixels[0] = 0xffffffff;
        texture.updateDynamicTexture();
        return Minecraft.getMinecraft()
            .getTextureManager()
            .getDynamicTextureLocation("projector_steel", texture);
    }

    // Lists contain coordinates only. Keep a single list per moving part.
    private static void compile() {
        lists = GL11.glGenLists(PARTS.length);
        if (lists == 0) return;
        for (var part : PARTS) {
            GL11.glNewList(lists + part.ordinal(), GL11.GL_COMPILE);
            emit(part);
            GL11.glEndList();
        }
    }

    private static void draw(Part part) {
        if (lists == 0) emit(part);
        else GL11.glCallList(lists + part.ordinal());
    }

    private static void emit(Part part) {
        GL11.glBegin(GL11.GL_TRIANGLES);
        try {
            ProjectorGeometry.build(part, ProjectorModel::face);
        } finally {
            GL11.glEnd();
        }
    }

    private static void face(int color, Point a, Point b, Point c) {
        double ux = b.x() - a.x(), uy = b.y() - a.y(), uz = b.z() - a.z();
        double vx = c.x() - a.x(), vy = c.y() - a.y(), vz = c.z() - a.z();
        double x = uy * vz - uz * vy, y = uz * vx - ux * vz, z = ux * vy - uy * vx;
        double len = Math.sqrt(x * x + y * y + z * z);
        int alpha = color >>> 24;
        int r = color >> 16 & 255, g = color >> 8 & 255, blue = color & 255;
        boolean emissive = alpha != 0 || blue > 215 && g > 175 && r < 210;
        float light = emissive ? 1 : (float) (.86 + (.136 * x + .229 * y - .123 * z) / len);
        GL11.glColor4f(light * r / 255, light * g / 255, light * blue / 255, alpha == 0 ? 1 : alpha / 255f);
        int axis = emissive ? 0 : Math.abs(y) > .68 * len ? 1 : Math.abs(x) > .68 * len ? 2 : 3;
        vertex(a, axis);
        vertex(b, axis);
        vertex(c, axis);
    }

    private static void vertex(Point p, int axis) {
        if (axis == 0) GL11.glTexCoord2f(1f / 64, 1f / 64);
        else GL11.glTexCoord2d((axis == 2 ? p.z() : p.x()) * .5, (axis == 1 ? p.z() : p.y()) * .5);
        GL11.glVertex3d(p.x(), p.y(), p.z());
    }
}
