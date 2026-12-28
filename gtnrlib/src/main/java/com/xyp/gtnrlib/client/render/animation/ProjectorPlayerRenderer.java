package com.xyp.gtnrlib.client.render.animation;

import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.IItemRenderer;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.world.WorldEvent;

import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import com.xyp.gtnrlib.client.animation.ProjectorMotion;
import com.xyp.gtnrlib.config.GTNRLibConfig;

import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class ProjectorPlayerRenderer implements IItemRenderer {

    private static final float MODEL_UNIT = 1f / 16;
    private static final Quaternionf ARM_ROTATION = new Quaternionf();
    private static final Vector3f ARM_ANGLES = new Vector3f();
    private static Item projector;

    private ProjectorPlayerRenderer() {}

    public static void register(Item item) {
        projector = item;
        ProjectorModel.register();
        var renderer = new ProjectorPlayerRenderer();
        MinecraftForge.EVENT_BUS.register(renderer);
        MinecraftForgeClient.registerItemRenderer(item, renderer);
    }

    /** Apply the same shoulder pose to the skin and each armor pass. A worn terminal yields to a held tool. */
    public static void pose(EntityPlayer player, ModelRenderer arm, float partial, float headYaw, float headPitch) {
        if (projector == null || player.isInvisible() || player.isPlayerSleeping()) return;
        var held = player.getHeldItem();
        if (held != null && held.getItem() != projector) return;
        if (player.isUsingItem()) return;
        var motion = ProjectorMotion.of(player);
        if (motion == null) return;
        float lift = motion.lift(partial);
        if (lift <= 0) return;

        float read = motion.read(partial);
        float swing = (float) Math.sin(player.getSwingProgress(partial) * Math.PI);
        float reach = Math.min(1, lift / ProjectorMotion.FOLLOW_LIFT) * (.85f + .15f * read) * (1 - swing);
        float tracking = (1 - read) * (1 - motion.lock(partial));
        float pitch = (float) Math.toRadians(Math.max(-25, Math.min(25, headPitch))) * tracking;
        float yaw = (float) Math.toRadians(Math.max(-12, Math.min(12, headYaw))) * tracking;
        arm.rotateAngleX += (-1.39f - .08f * read + pitch - arm.rotateAngleX) * reach;
        arm.rotateAngleY += (-.12f - .26f * read + yaw - arm.rotateAngleY) * reach;
        arm.rotateAngleZ += (.12f + .17f * read - arm.rotateAngleZ) * reach;
        if (read > 0) {
            // ModelRenderer consumes ZYX Euler angles. Roll the already posed arm about its own +Y.
            ARM_ROTATION.rotationZYX(arm.rotateAngleZ, arm.rotateAngleY, arm.rotateAngleX)
                .rotateY(-.22f * read * reach)
                .getEulerAnglesZYX(ARM_ANGLES);
            arm.rotateAngleX = ARM_ANGLES.x;
            arm.rotateAngleY = ARM_ANGLES.y;
            arm.rotateAngleZ = ARM_ANGLES.z;
        }
    }

    @SubscribeEvent
    public void unload(WorldEvent.Unload event) {
        if (event.world.isRemote && event.world == net.minecraft.client.Minecraft.getMinecraft().theWorld)
            ProjectorMotion.clear();
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void renderWrist(RenderPlayerEvent.Specials.Pre event) {
        var player = event.entityPlayer;
        var arm = event.renderer.modelBipedMain.bipedRightArm;
        if (player.isInvisible() || !arm.showModel || arm.isHidden) return;
        var motion = ProjectorMotion.of(player);
        if (motion == null) return;
        var held = player.getHeldItem();
        if (held != null && held.getItem() == projector) event.renderItem = false;
        float partial = event.partialRenderTick;
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(arm.offsetX, arm.offsetY, arm.offsetZ);
            arm.postRender(MODEL_UNIT);
            ProjectorModel.renderOnArm(
                ProjectorModel.coversWrist(player, FirstPersonArmRenderer.visibleChestplate(player)),
                motion,
                partial);
        } finally {
            GL11.glPopMatrix();
        }
    }

    @Override
    public boolean handleRenderType(ItemStack stack, ItemRenderType type) {
        return type == ItemRenderType.ENTITY && GTNRLibConfig.enableFirstPersonAnimations;
    }

    @Override
    public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack stack, ItemRendererHelper helper) {
        return helper == ItemRendererHelper.ENTITY_ROTATION || helper == ItemRendererHelper.ENTITY_BOBBING;
    }

    @Override
    public void renderItem(ItemRenderType type, ItemStack stack, Object... data) {
        // Forge scales dropped items by half before calling the renderer.
        float scale = 2 * MODEL_UNIT;
        GL11.glPushMatrix();
        try {
            GL11.glTranslatef(0, .36f, 0);
            GL11.glScalef(scale, scale, scale);
            GL11.glRotatef(15, 1, 0, 0);
            ProjectorModel.render(false, null, 0);
        } finally {
            GL11.glPopMatrix();
        }
    }
}
