package com.xyp.gtnrlib.client.render.animation;

import java.nio.FloatBuffer;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderBiped;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.ForgeHooksClient;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import com.xyp.gtnrlib.client.animation.FirstPersonAnimations;
import com.xyp.gtnrlib.client.animation.ProjectorMotion;
import com.xyp.gtnrlib.compat.cosmeticarmorreworked.CosmeticArmorCompat;
import com.xyp.gtnrlib.compat.draconicevolution.DraconicArmorArms;
import com.xyp.gtnrlib.compat.ysmu.YsmuArmRenderer;
import com.xyp.gtnrlib.mod.ModList;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class FirstPersonArmRenderer {

    private static final int CHEST_SLOT = 2;
    private static final int CHEST_PASS = 1;
    private static final float MODEL_UNIT = 1f / 16;
    private static final int ARM_ATTRIBUTES = GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT
        | GL11.GL_ENABLE_BIT
        | GL11.GL_COLOR_BUFFER_BIT
        | GL11.GL_DEPTH_BUFFER_BIT;
    private static final FloatBuffer TAP_BUFFER = BufferUtils.createFloatBuffer(16);
    private static final Matrix4f TAP_MOUNT = new Matrix4f();
    private static final Quaternionf TAP_ROTATION = new Quaternionf();
    private static final Vector3f TAP_TARGET = new Vector3f();
    private static ModelBiped fallbackSkin;
    private static ModelBiped defaultChestplate;

    static void render(boolean left, float shoulderRoll) {
        render(left, shoulderRoll, 1);
    }

    static void render(boolean left, float shoulderRoll, float partial) {
        var projector = left ? null : ProjectorMotion.wornFirstPerson(Minecraft.getMinecraft().thePlayer);
        render(left, shoulderRoll, projector, partial);
    }

    static void render(boolean left, float shoulderRoll, ProjectorMotion projector, float partial) {
        var mc = Minecraft.getMinecraft();
        var player = mc.thePlayer;
        var arm = skinArm(player, left);
        GL11.glPushMatrix();
        GL11.glPushAttrib(ARM_ATTRIBUTES);
        try {
            float shoulderX = (left ? 5 : -5) * MODEL_UNIT;
            float shoulderY = arm.rotationPointY * MODEL_UNIT;
            GL11.glTranslatef(shoulderX, shoulderY, 0);
            GL11.glRotatef((float) Math.toDegrees(shoulderRoll), 0, 0, 1);
            var chest = visibleChestplate(player);
            if (!renderCustomArm(player, left, shoulderX, shoulderY)) {
                mc.getTextureManager()
                    .bindTexture(player.getLocationSkin());
                GL11.glColor4f(1, 1, 1, 1);
                GL11.glEnable(GL11.GL_ALPHA_TEST);
                GL11.glAlphaFunc(GL11.GL_GREATER, .1f);
                drawAtShoulder(arm, MODEL_UNIT);
                renderChestplate(player, chest, left);
            }
            if (projector != null) {
                GL11.glTranslatef(arm.offsetX, arm.offsetY, arm.offsetZ);
                ProjectorModel.renderOnArm(
                    ProjectorModel.coversWrist(player, chest),
                    projector.deploy(partial),
                    projector.lock(partial),
                    projector.time(partial));
            }
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    static void tapProjector(float x, float y, float z, float yaw, float pitch, float roll, float tap, float partial) {
        if (tap <= 0 || FirstPersonAnimations.offhandOwnsLeftArm(partial)) return;
        float retreat = 1 - tap;
        // Keep the palm beside the brass control, with the shoulder below the left edge of the image.
        TAP_MOUNT.translation(x, y, z)
            .rotateY((float) Math.toRadians(yaw))
            .rotateX((float) Math.toRadians(pitch))
            .rotateZ((float) Math.toRadians(roll))
            .transformPosition(3.45f * MODEL_UNIT, 2.85f * MODEL_UNIT, -1.1f * MODEL_UNIT, TAP_TARGET);
        TAP_TARGET.add(-.58f * retreat, -.48f * retreat, .12f * retreat);
        TAP_ROTATION.rotationTo(0, 1, 0, TAP_TARGET.x + .72f, TAP_TARGET.y + .82f, TAP_TARGET.z + .60f);
        var arm = skinArm(Minecraft.getMinecraft().thePlayer, true);
        TAP_MOUNT.translation(TAP_TARGET)
            .rotate(TAP_ROTATION)
            .translate(
                -6 * MODEL_UNIT - arm.offsetX,
                -(arm.rotationPointY + 10) * MODEL_UNIT - arm.offsetY,
                -arm.offsetZ);
        GL11.glPushMatrix();
        try {
            GL11.glMultMatrix(TAP_MOUNT.get(TAP_BUFFER));
            render(true, 0, null, partial);
        } finally {
            GL11.glPopMatrix();
        }
    }

    public static boolean renderCustomArm(EntityPlayer player, boolean left, float shoulderX, float shoulderY) {
        return ModList.YesSteveModelUnofficial.isModLoaded()
            && YsmuArmRenderer.render(player, left, shoulderX, shoulderY);
    }

    static void armEndpoints(Matrix4f mount, boolean left, float shoulderRoll, Vector3f shoulder, Vector3f hand) {
        var arm = skinArm(Minecraft.getMinecraft().thePlayer, left);
        float handX = left ? MODEL_UNIT : -MODEL_UNIT;
        mount.translate(5 * handX, arm.rotationPointY * MODEL_UNIT, 0)
            .rotateZ(shoulderRoll)
            .translate(arm.offsetX, arm.offsetY, arm.offsetZ);
        // The vanilla arm is 4 x 12 x 4, with its proximal face at Y=-2 and its palm end at Y=10.
        mount.transformPosition(handX, -2 * MODEL_UNIT, 0, shoulder);
        mount.transformPosition(handX, 10 * MODEL_UNIT, 0, hand);
    }

    private static ModelRenderer skinArm(EntityPlayer player, boolean left) {
        var renderer = RenderManager.instance.getEntityRenderObject(player);
        ModelBiped model;
        if (renderer instanceof RenderPlayer playerRenderer) {
            model = playerRenderer.modelBipedMain;
        } else {
            if (fallbackSkin == null) fallbackSkin = new ModelBiped(0);
            model = fallbackSkin;
        }
        return left ? model.bipedLeftArm : model.bipedRightArm;
    }

    public static void renderOverVanillaArm(EntityPlayer player, RenderPlayer renderer, boolean renderArmor) {
        if (!renderArmor) return;
        var arm = renderer.modelBipedMain.bipedRightArm;
        if (!arm.showModel || arm.isHidden) return;
        ItemStack chest = visibleChestplate(player);
        if (chest == null) return;
        GL11.glPushMatrix();
        GL11.glPushAttrib(ARM_ATTRIBUTES);
        try {
            GL11.glTranslatef(arm.offsetX, arm.offsetY, arm.offsetZ);
            arm.postRender(MODEL_UNIT);
            renderChestplate(player, chest, false);
        } finally {
            GL11.glPopAttrib();
            GL11.glPopMatrix();
        }
    }

    static ItemStack visibleChestplate(EntityPlayer player) {
        ItemStack equipped = player.getCurrentArmor(CHEST_SLOT);
        return ModList.CosmeticArmorReworked.isModLoaded()
            ? CosmeticArmorCompat.visibleArmor(player, CHEST_SLOT, equipped)
            : equipped;
    }

    private static void renderChestplate(EntityPlayer player, ItemStack chest, boolean left) {
        if (chest == null || !(chest.getItem() instanceof ItemArmor armor)) return;
        if (defaultChestplate == null) defaultChestplate = new ModelBiped(1);
        var model = ForgeHooksClient.getArmorModel(player, chest, CHEST_PASS, defaultChestplate);
        var arm = left ? model.bipedLeftArm : model.bipedRightArm;
        float scale = ModList.DraconicEvolution.isModLoaded() ? DraconicArmorArms.scale(model, MODEL_UNIT) : MODEL_UNIT;
        var textures = Minecraft.getMinecraft()
            .getTextureManager();
        textures.bindTexture(RenderBiped.getArmorResource(player, chest, CHEST_PASS, null));
        int color = armor.getColor(chest);
        GL11.glColor4f((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f, (color & 255) / 255f, 1);
        drawAtShoulder(arm, scale);
        if (color != -1) {
            textures.bindTexture(RenderBiped.getArmorResource(player, chest, CHEST_PASS, "overlay"));
            GL11.glColor4f(1, 1, 1, 1);
            drawAtShoulder(arm, scale);
        }
    }

    // The animation already positioned the shoulder. Keep the live mesh, sleeve children and skin UVs.
    private static void drawAtShoulder(ModelRenderer part, float scale) {
        float x = part.rotationPointX, y = part.rotationPointY, z = part.rotationPointZ;
        float pitch = part.rotateAngleX, yaw = part.rotateAngleY, roll = part.rotateAngleZ;
        try {
            part.setRotationPoint(0, 0, 0);
            part.rotateAngleX = part.rotateAngleY = part.rotateAngleZ = 0;
            part.render(scale);
        } finally {
            part.setRotationPoint(x, y, z);
            part.rotateAngleX = pitch;
            part.rotateAngleY = yaw;
            part.rotateAngleZ = roll;
        }
    }

    private FirstPersonArmRenderer() {}
}
