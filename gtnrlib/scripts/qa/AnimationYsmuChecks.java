package com.xyp.gtnrlib.qa;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.ForgeHooksClient;

import com.xyp.gtnrlib.client.animation.FirstPersonItemActions;
import com.xyp.gtnrlib.client.animation.HmiFirstPerson;
import com.xyp.gtnrlib.client.input.KeyBindingLookup;
import com.xyp.gtnrlib.config.GTNRLibConfig;

import cpw.mods.fml.common.Loader;

final class AnimationYsmuChecks {

    private static final int DEFAULT_MODEL_TEXTURE_SIZE = 128;
    private final Method getModelInfo;
    private final Method getModelId;
    private final Method getTextureId;
    private final Map<?, ?> models;
    private final Field disableYsmuHands;
    private final Method renderHand;

    AnimationYsmuChecks(AnimationClientChecks qa) throws ReflectiveOperationException {
        qa.require(Loader.isModLoaded("ysmu"), "loaded the real YSMU mod");
        var modelInfo = Class.forName("com.fox.ysmu.eep.ExtendedModelInfo");
        getModelInfo = modelInfo.getMethod("get", EntityPlayer.class);
        getModelId = modelInfo.getMethod("getModelId");
        getTextureId = modelInfo.getMethod("getSelectTexture");
        models = (Map<?, ?>) Class.forName("com.fox.ysmu.client.ClientModelManager")
            .getField("MODELS")
            .get(null);
        disableYsmuHands = Class.forName("com.fox.ysmu.Config")
            .getField("DISABLE_SELF_HANDS");
        renderHand = EntityRenderer.class.getDeclaredMethod("renderHand", float.class, int.class);
        renderHand.setAccessible(true);
    }

    boolean verify(AnimationClientChecks qa, Minecraft mc) throws Exception {
        Object modelInfo = getModelInfo.invoke(null, mc.thePlayer);
        if (modelInfo == null || !models.containsKey(getModelId.invoke(modelInfo))) return false;
        var textureId = (ResourceLocation) getTextureId.invoke(modelInfo);
        if (mc.getTextureManager()
            .getTexture(textureId) == null) return false;

        var player = mc.thePlayer;
        var textureManager = mc.getTextureManager();
        var texture = textureManager.getTexture(textureId);
        var marker = new DynamicTexture(DEFAULT_MODEL_TEXTURE_SIZE, DEFAULT_MODEL_TEXTURE_SIZE);
        Arrays.fill(marker.getTextureData(), 0xffff00ff);
        // These UV rectangles belong to the upper arm and sleeve of YSMU's default left arm.
        paintLeftArm(marker, 48, 60, 65, 73);
        paintLeftArm(marker, 78, 52, 89, 60);
        marker.updateDynamicTexture();
        textureManager.loadTexture(textureId, marker);

        var hmi = HmiFirstPerson.INSTANCE;
        var held = player.getHeldItem();
        var mouseOver = mc.objectMouseOver;
        int tick = player.ticksExisted;
        boolean animations = GTNRLibConfig.enableFirstPersonAnimations;
        boolean ysmuHandsDisabled = disableYsmuHands.getBoolean(null);
        try {
            qa.require(
                animations && hmi.enabled()
                    && hmi.program()
                        .builtIn(),
                "built-in first-person animation is active");
            disableYsmuHands.setBoolean(null, false);
            GTNRLibConfig.enableFirstPersonAnimations = false;
            qa.equip(mc, null);
            int[] emptyAlone = draw(qa, mc, "ysmu-empty-alone");
            qa.require(armPixels(emptyAlone) > 100, "YSMU owns its empty hand on its own");

            GTNRLibConfig.enableFirstPersonAnimations = true;
            qa.tickPlayer();
            int[] emptyAnimated = draw(qa, mc, "ysmu-empty-animated");
            qa.require(
                armPixels(emptyAnimated) > 100 && movedArmPixels(emptyAlone, emptyAnimated) > 100,
                "GTNRLib changes the empty YSMU arm pose");

            qa.equip(mc, new ItemStack(Items.diamond_sword));
            qa.tickPlayer();
            qa.settleEquip(mc);
            int[] idle = draw(qa, mc, "ysmu-sword-idle");
            qa.require(
                armPixels(idle) > 100 && supportArmPixels(idle) == 0 && swordPixels(idle) > 50,
                "YSMU main arm and diamond sword both render");
            mc.objectMouseOver = null;
            hmi.swing();
            boolean moved = false;
            for (int elapsed : new int[] { 1, 2, 4, 5 }) {
                player.ticksExisted = tick + elapsed;
                int[] swing = draw(qa, mc, "ysmu-sword-swing-" + elapsed);
                if (armPixels(swing) > 100 && movedArmPixels(idle, swing) > 100) {
                    moved = true;
                    break;
                }
            }
            qa.require(moved, "GTNRLib swings the YSMU arm");

            var inspect = KeyBindingLookup.find("gtnrlib.key.inspect_block", null);
            qa.require(inspect != null, "loaded the GTNRLib inspection key binding");
            qa.equip(mc, new ItemStack(Blocks.log));
            qa.tickPlayer();
            AnimationBlockInspectChecks.press(inspect);
            qa.require(
                FirstPersonItemActions.INSTANCE.playing("gtnrlib:block_inspect"),
                "GTNRLib starts the block inspection");
            player.ticksExisted += 41;
            int[] catchFrame = draw(qa, mc, "ysmu-block-left-catch");
            long supportPixels = supportArmPixels(catchFrame);
            qa.require(supportPixels > 20, "YSMU support arm catches the log, marked pixels=" + supportPixels);

            Item mk3 = null;
            if (Loader.isModLoaded("matter-manipulator")) {
                mk3 = (Item) Item.itemRegistry.getObject("matter-manipulator:itemMatterManipulator3");
                qa.require(mk3 != null, "Matter Manipulator MK-III is registered");
                qa.equip(mc, new ItemStack(mk3));
                qa.tickPlayer();
                hmi.detach();
                qa.require(
                    armPixels(draw(qa, mc, "ysmu-matter-manipulator")) > 100,
                    "Matter Manipulator MK-III is held by the YSMU arm");
            }

            qa.equip(mc, new ItemStack(Items.diamond_sword));
            qa.tickPlayer();
            qa.settleEquip(mc);
            hmi.detach();
            disableYsmuHands.setBoolean(null, true);
            int[] fallback = draw(qa, mc, "ysmu-sword-vanilla-arm");
            qa.require(
                armPixels(fallback) == 0 && swordPixels(fallback) > 50,
                "disabling YSMU hands restores the ordinary arm");
            disableYsmuHands.setBoolean(null, false);
            textureManager.loadTexture(textureId, texture);
            draw(qa, mc, "ysmu-sword-model-texture");
            if (mk3 != null) {
                qa.equip(mc, new ItemStack(mk3));
                qa.tickPlayer();
                hmi.detach();
                draw(qa, mc, "ysmu-matter-manipulator-model-texture");
            }
            return true;
        } finally {
            textureManager.loadTexture(textureId, texture);
            marker.deleteGlTexture();
            GTNRLibConfig.enableFirstPersonAnimations = animations;
            disableYsmuHands.setBoolean(null, ysmuHandsDisabled);
            player.ticksExisted = tick;
            mc.objectMouseOver = mouseOver;
            qa.equip(mc, held);
            hmi.detach();
        }
    }

    private int[] draw(AnimationClientChecks qa, Minecraft mc, String name) throws Exception {
        return qa.draw(mc, name, .5f, () -> {
            try {
                if (!ForgeHooksClient.renderFirstPersonHand(mc.renderGlobal, .5f, 0)) {
                    renderHand.invoke(mc.entityRenderer, .5f, 0);
                }
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        });
    }

    private static long armPixels(int[] pixels) {
        return Arrays.stream(pixels)
            .filter(AnimationYsmuChecks::isArmPixel)
            .count();
    }

    private static int movedArmPixels(int[] before, int[] after) {
        int changed = 0;
        for (int i = 0; i < before.length; i++) {
            if (isArmPixel(before[i]) != isArmPixel(after[i])) changed++;
        }
        return changed;
    }

    private static boolean isArmPixel(int rgb) {
        return (rgb >> 16 & 255) > 50 && (rgb & 255) > 50 && (rgb >> 8 & 255) < 20;
    }

    private static void paintLeftArm(DynamicTexture marker, int minX, int minY, int maxX, int maxY) {
        for (int y = minY; y < maxY; y++) {
            int start = y * DEFAULT_MODEL_TEXTURE_SIZE;
            Arrays.fill(marker.getTextureData(), start + minX, start + maxX, 0xff00ff00);
        }
    }

    private static long supportArmPixels(int[] pixels) {
        return Arrays.stream(pixels)
            .filter(rgb -> (rgb >> 16 & 255) < 20 && (rgb >> 8 & 255) > 50 && (rgb & 255) < 20)
            .count();
    }

    private static long swordPixels(int[] pixels) {
        return Arrays.stream(pixels)
            .filter(rgb -> (rgb >> 16 & 255) < 90 && (rgb >> 8 & 255) > 120 && (rgb & 255) > 95)
            .count();
    }
}
