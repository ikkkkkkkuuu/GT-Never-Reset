package com.xyp.gtnrlib.compat.ysmu;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Optional;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.ResourceLocation;

import org.lwjgl.opengl.GL11;

import com.xyp.gtnrlib.GTNRLib;
import com.xyp.gtnrlib.client.animation.FirstPersonAnimations;
import com.xyp.gtnrlib.client.render.animation.HmiPoseRenderer;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class YsmuArmRenderer {

    private static final int ARM_ATTRIBUTES = GL11.GL_CURRENT_BIT | GL11.GL_TEXTURE_BIT
        | GL11.GL_ENABLE_BIT
        | GL11.GL_COLOR_BUFFER_BIT;
    private static final float DISTANCE_BETWEEN_ARM_ORIGINS = 1;
    private static Bindings bindings = Bindings.find();
    private static boolean requestingContext;

    public static boolean ownsEmptyHand(Minecraft mc, ItemRenderer renderer) {
        return bindings != null && mc != null
            && mc.entityRenderer != null
            && renderer == mc.entityRenderer.itemRenderer
            && renderer instanceof FirstPersonAnimations.EquippedStack equipped
            && equipped.gtnrlib$equippedStack() == null
            && (FirstPersonAnimations.INSTANCE.applies(null) || HmiPoseRenderer.usesEmptyHand());
    }

    public static boolean requestingContext() {
        return requestingContext;
    }

    public static boolean render(EntityPlayer player, boolean left, float shoulderX, float shoulderY) {
        var api = bindings;
        if (api == null || requestingContext) return false;
        var mc = Minecraft.getMinecraft();
        try {
            Object context;
            requestingContext = true;
            try {
                context = api.context.invoke(null, mc, player, mc.entityRenderer.itemRenderer);
            } finally {
                requestingContext = false;
            }
            if (context == null) return false;
            Object model = api.model.get(context);
            String name = left ? "LeftArm" : "RightArm";
            Optional<?> topLevel = (Optional<?>) api.topLevelBone.invoke(model, name);
            Object bone = topLevel.isPresent() ? topLevel.get()
                : ((Optional<?>) api.bone.invoke(model, name)).orElse(null);
            if (bone == null) return false;
            Object customPlayer = api.player.get(context);
            var texture = (ResourceLocation) api.texture.invoke(customPlayer);
            if (texture == null) return false;

            GL11.glPushMatrix();
            GL11.glPushAttrib(ARM_ATTRIBUTES);
            try {
                mc.getTextureManager()
                    .bindTexture(texture);
                GL11.glEnable(GL11.GL_BLEND);
                OpenGlHelper.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
                GL11.glDisable(GL11.GL_CULL_FACE);
                GL11.glColor4f(1, 1, 1, 1);
                // YSMU's alignment starts at the biped model origin and centers the arm on the right side.
                GL11.glTranslatef((left ? DISTANCE_BETWEEN_ARM_ORIGINS : 0) - shoulderX, -shoulderY, 0);
                api.align.invoke(null, bone);
                api.draw.invoke(null, api.renderer.get(context), bone, customPlayer);
                return true;
            } finally {
                GL11.glPopAttrib();
                GL11.glPopMatrix();
            }
        } catch (ReflectiveOperationException | LinkageError ex) {
            bindings = null;
            GTNRLib.LOG.warn("could not render first-person YSMU arms", ex);
            return false;
        }
    }

    private YsmuArmRenderer() {}

    private record Bindings(Method context, Field renderer, Field model, Field player, Method topLevelBone, Method bone,
        Method texture, Method align, Method draw) {

        private static Bindings find() {
            // The renderer is shipped by YSMU. Link the optional bridge once so unsupported versions can fall back.
            try {
                var hand = Class.forName("com.fox.ysmu.client.renderer.FirstPersonHandRenderer");
                var boneClass = Class.forName("software.bernie.geckolib3.geo.render.built.GeoBone");
                var context = method(
                    hand,
                    "getCustomHandRenderContext",
                    Minecraft.class,
                    EntityPlayer.class,
                    ItemRenderer.class);
                var contextClass = context.getReturnType();
                var renderer = field(contextClass, "renderer");
                var model = field(contextClass, "geoModel");
                var player = field(contextClass, "customPlayer");
                return new Bindings(
                    context,
                    renderer,
                    model,
                    player,
                    model.getType()
                        .getMethod("getTopLevelBone", String.class),
                    model.getType()
                        .getMethod("getBone", String.class),
                    player.getType()
                        .getMethod("getTexture"),
                    method(hand, "alignGeckoArmToVanillaBipedArm", boneClass),
                    method(hand, "renderRightArmBone", renderer.getType(), boneClass, player.getType()));
            } catch (ReflectiveOperationException | LinkageError ex) {
                GTNRLib.LOG.debug("YSMU does not expose the first-person arm renderer used by GTNRLib", ex);
                return null;
            }
        }

        private static Method method(Class<?> owner, String name, Class<?>... params) throws NoSuchMethodException {
            var method = owner.getDeclaredMethod(name, params);
            method.setAccessible(true);
            return method;
        }

        private static Field field(Class<?> owner, String name) throws NoSuchFieldException {
            var field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        }
    }
}
