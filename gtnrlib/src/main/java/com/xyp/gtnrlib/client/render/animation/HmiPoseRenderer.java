package com.xyp.gtnrlib.client.render.animation;

import java.io.IOException;
import java.nio.FloatBuffer;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemCloth;
import net.minecraft.item.ItemMap;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import net.minecraftforge.client.IItemRenderer.ItemRendererHelper;

import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;

import com.xyp.gtnrlib.api.animation.AnimationClip.Vec;
import com.xyp.gtnrlib.client.animation.FirstPersonAnimations;
import com.xyp.gtnrlib.client.animation.FirstPersonItemActions;
import com.xyp.gtnrlib.client.animation.HmiFirstPerson;
import com.xyp.gtnrlib.client.animation.HmiItemBindings;
import com.xyp.gtnrlib.client.animation.ToolGrip;
import com.xyp.gtnrlib.compat.hmi.HmiPoseProgram;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
public final class HmiPoseRenderer {

    private static final FloatBuffer BUFFER = BufferUtils.createFloatBuffer(16);
    private static final HmiPoseRenderer MAIN = new HmiPoseRenderer(false);
    private static final HmiPoseRenderer OFFHAND = new HmiPoseRenderer(true);
    private static final ResourceLocation MAP = new ResourceLocation("textures/map/map_background.png");
    // The 5.1.1 hand pass submits held items with THIRD_PERSON_RIGHT_HAND.
    static final Matrix4fc HANDHELD = display(0, 4, .5f, 0, -90, 55, .85f);
    private static final Matrix4fc ROD = display(0, 4, 2.5f, 0, 90, 55, .85f);
    static final Matrix4fc BOW = display(-1, -2, 2.5f, -80, 260, -40, .9f);
    private static final Matrix4fc GENERATED = display(0, 3, 1, 0, 0, 0, .55f);
    private static final float SHOULDER_ROLL = .1f;
    private static final Matrix4fc RIGHT_HELD_ARM = armMount(1, true);
    private static final Matrix4fc RIGHT_EMPTY_ARM = armMount(1, false);
    private static final Matrix4fc LEFT_HELD_ARM = armMount(-1, true);
    private static final Matrix4fc LEFT_EMPTY_ARM = armMount(-1, false);
    private static final float LEFT_CATCH_INSET = .11f;
    private static final float LEFT_ARM_REST_DROP = .65f;
    private static final float BLOCK_GRIP_SPAN = .22f;
    private static final float HANDOFF_REACH = .33f;
    private static final float GRIPPED_ARM_X = 6f / 16;
    private static final float GRIPPED_ARM_Y = -10f / 16;
    private static final float INSPECTION_ARM_AIM_DISTANCE = .12f;
    private static final Matrix4f ARM_MOUNT = new Matrix4f();
    static final Vector3f SHOULDER = new Vector3f(), HAND = new Vector3f(), TARGET = new Vector3f();
    private static final Vector3f RIGHT_PALM = new Vector3f(), BLOCK_OFFSET = new Vector3f();
    private static final Quaternionf REACH_ROTATION = new Quaternionf(), FOREARM_AXIS = new Quaternionf();
    private static final Quaternionf NO_REACH_ROTATION = new Quaternionf();
    private static final Matrix4f RIG_VIEW = new Matrix4f(), GRIP_VIEW = new Matrix4f();
    private static final Vector3f LEFT_RIG_SHOULDER = new Vector3f(), RIGHT_RIG_SHOULDER = new Vector3f();
    private static HmiItemModels models;
    private static IIcon bowIcon;
    private static ItemStack mountedStack;

    private final boolean offhand;
    private final HmiFirstPerson pose;

    private HmiPoseRenderer(boolean offhand) {
        this.offhand = offhand;
        pose = offhand ? HmiFirstPerson.OFFHAND : HmiFirstPerson.INSTANCE;
    }

    /** True only inside Forge's first-person draw with the adapter's native model mount active. */
    public static boolean renderingMountedStack(ItemStack stack) {
        return stack != null && mountedStack == stack;
    }

    public static IIcon bowIcon(IIcon original) {
        return bowIcon == null ? original : bowIcon;
    }

    public static void install(HmiPoseProgram.Scripts scripts) throws IOException {
        var next = scripts == null || scripts == HmiPoseProgram.Scripts.BUILT_IN ? null
            : new HmiItemModels(scripts.assets());
        MAIN.pose.install(scripts);
        if (Loader.isModLoaded("backhand")) OFFHAND.pose.install(scripts);
        if (models != null) models.close();
        models = next;
    }

    public static boolean render(ItemRenderer renderer, ItemStack stack, float partial, float dip) {
        if (ProjectorModel.firstPerson(stack, partial, dip)) return true;
        return (FirstPersonItemActions.INSTANCE.customInspection(stack, partial)
            || !FirstPersonAnimations.INSTANCE.applies(stack)) && MAIN.renderHand(renderer, stack, partial, dip);
    }

    public static boolean renderOffhand(ItemRenderer renderer, ItemStack stack, float partial, float dip) {
        return OFFHAND.renderHand(renderer, stack, partial, dip);
    }

    public static boolean usesEmptyHand() {
        return MAIN.pose.enabled();
    }

    private boolean renderHand(ItemRenderer renderer, ItemStack stack, float partial, float dip) {
        if (!pose.enabled() || !pose.sample(stack, partial, dip)) return false;
        var actions = FirstPersonItemActions.INSTANCE;
        boolean customInspection = !offhand && actions.customInspection(stack, partial);
        var scene = customInspection ? actions.scene(stack, partial) : null;
        var effect = scene == null ? null : FirstPersonActionEffects.get(scene.effect());
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT
                | GL11.GL_TEXTURE_BIT
                | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glEnable(GL12.GL_RESCALE_NORMAL);
            var mc = Minecraft.getMinecraft();
            GL11.glPushMatrix();
            try {
                // Preserve the reference's wide-screen grip framing on narrower legacy windows.
                float aspect = (float) mc.displayWidth / mc.displayHeight;
                GL11.glTranslated(-.40 * Math.max(0, 16f / 9 - aspect), 0, -.10);
                if (effect != null) FirstPersonActionEffects.beforeHands(effect, scene, stack, pose.item);
                if (!customInspection && pose.handheldTool() instanceof HmiItemBindings.TwoHandedModel rig) {
                    var inspection = actions.sampleRigInspection(stack, partial);
                    float aim = inspection == null ? 0
                        : Math.max(
                            0,
                            Math.min(
                                1,
                                (float) Math.max(
                                    inspection.position()
                                        .y(),
                                    inspection.position()
                                        .z())
                                    / INSPECTION_ARM_AIM_DISTANCE));
                    if (aim > 0) aimRigArmsAtShoulders();
                    apply(pose.item);
                    try {
                        rig.renderGripped(stack, pose.forgeRenderer(), partial, left -> {
                            if (aim > 0) gripInspectionHand(left, aim, partial);
                            else if (!left || !FirstPersonAnimations.offhandOwnsLeftArm(partial))
                                gripHand(left, null, partial);
                        });
                    } catch (RuntimeException ex) {
                        pose.disableTool(stack, ex);
                        return false;
                    }
                } else {
                    arm(false, stack != null, partial);
                    if (!offhand && !FirstPersonAnimations.offhandOwnsLeftArm(partial))
                        arm(true, actions.inspectionUsesLeftArm(), partial);
                    if (stack != null) {
                        apply(pose.item);
                        boolean rendered = effect != null && FirstPersonActionEffects
                            .renderItem(effect, scene, renderer, stack, pose.forgeRenderer());
                        if (stack.getItem() instanceof ItemMap map) {
                            if (!rendered) map(mc, stack, map);
                        } else {
                            if (!rendered) {
                                GL11.glPushMatrix();
                                try {
                                    draw(renderer, mc, stack, partial);
                                } finally {
                                    GL11.glPopMatrix();
                                }
                            }
                            glow(stack);
                        }
                    }
                }
            } finally {
                GL11.glPopMatrix();
            }
            drawScreenParticles();
            if (effect != null) FirstPersonActionEffects.overlay(effect, scene, mc.displayWidth, mc.displayHeight);
        } finally {
            GL11.glPopAttrib();
            if (stack != null && stack.getItem() instanceof ItemCloth) GL11.glDisable(GL11.GL_BLEND);
            GL11.glDisable(GL12.GL_RESCALE_NORMAL);
            RenderHelper.disableStandardItemLighting();
        }
        return true;
    }

    private void arm(boolean left, boolean holding, float partial) {
        int side = left ? -1 : 1;
        GL11.glPushMatrix();
        try {
            apply(left ? pose.left : pose.right);
            apply(holding ? left ? LEFT_HELD_ARM : RIGHT_HELD_ARM : left ? LEFT_EMPTY_ARM : RIGHT_EMPTY_ARM);
            if (offhand) {
                // Backhand already mirrors the scene. Unmirror the mesh to draw the actual left sleeve and armor.
                GL11.glPushAttrib(GL11.GL_POLYGON_BIT);
                try {
                    GL11.glScalef(-1, 1, 1);
                    GL11.glCullFace(GL11.GL_BACK);
                    FirstPersonArmRenderer.render(true, -SHOULDER_ROLL, partial);
                } finally {
                    GL11.glPopAttrib();
                }
            } else FirstPersonArmRenderer.render(left, side * SHOULDER_ROLL, partial);
        } finally {
            GL11.glPopMatrix();
        }
    }

    private static Matrix4fc armMount(int side, boolean holding) {
        var mount = new Matrix4f();
        if (holding) {
            mount.translate(1.5f * side, -.3f, -.6f)
                .translate(.5f * side, .5f, .5f)
                .rotateX((float) Math.toRadians(15))
                .rotateY((float) Math.toRadians(35 * side))
                .rotateZ((float) Math.toRadians(-65 * side))
                .translate(-.5f * side, -.5f, -.5f)
                .scale(.9f);
        }
        return mount.translate(.64f * side, -.6f, -.72f)
            .rotateY((float) Math.toRadians(45 * side))
            .translate(-side, 3.6f, 3.5f)
            .rotateZ((float) Math.toRadians(120 * side))
            .rotateX((float) Math.toRadians(200))
            .rotateY((float) Math.toRadians(-135 * side))
            .translate(5.6f * side, 0, 0);
    }

    /** Hold the shoulders in place and move the rendered item between the reachable palms. */
    public static void poseInspection(Matrix4f main, Matrix4f support, Matrix4f item, Matrix4f wristMotion,
        Vec transfer, boolean block) {
        boolean reaching = transfer.z() > 0;
        float fraction = reaching ? (float) Math.max(0, Math.min(1, transfer.x())) : 0;
        boolean handoff = !block && fraction > 0 && fraction < 1 && transfer.y() == 0;
        float convergence = handoff ? 4 * fraction * (1 - fraction) : 0;
        if (reaching) {
            // The relaxed left arm is already lowered off screen. Start the reach from the mirrored right shoulder.
            support.set(main)
                .scaleLocal(-1, 1, 1)
                .scale(-1, 1, 1);
        }
        inspectionArmEndpoints(main, false);
        wristMotion.transformPosition(HAND, TARGET);
        TARGET.x -= HANDOFF_REACH * convergence;
        reachFromShoulder(main, wristMotion);
        item.translateLocal(HAND.x - TARGET.x - HANDOFF_REACH * convergence, HAND.y - TARGET.y, HAND.z - TARGET.z);
        if (!reaching) return;

        RIGHT_PALM.set(HAND);
        inspectionArmEndpoints(support, true);
        float reach = (float) Math.min(1.2, transfer.z());
        TARGET.set(
            -RIGHT_PALM.x + LEFT_CATCH_INSET * reach + .12f * convergence,
            RIGHT_PALM.y - LEFT_ARM_REST_DROP * (1 - reach),
            RIGHT_PALM.z);
        reachFromShoulder(support, wristMotion);

        // A cube uses opposite edges; a wrench goes from one palm to the other by the same handle.
        if (handoff) {
            float grasp = Math.max(0, Math.min(1, (fraction - .35f) / .30f));
            fraction = grasp * grasp * (3 - 2 * grasp);
        }
        item.transformDirection(block ? BLOCK_GRIP_SPAN : 0, 0, 0, BLOCK_OFFSET)
            .add(HAND)
            .sub(RIGHT_PALM)
            .mul(fraction)
            .add(0, (float) transfer.y(), 0);
        item.translateLocal(BLOCK_OFFSET);
    }

    /** Shift the item in view space and support it from both sides. */
    public static void poseHeldInspection(Matrix4f main, Matrix4f support, Matrix4f item, Matrix4f wristMotion,
        Vec transfer, Vec carry) {
        poseInspection(main, support, item, wristMotion, transfer, true);
        item.translateLocal((float) carry.x(), (float) carry.y(), (float) carry.z());
        float hold = (float) Math.max(0, Math.min(1, transfer.z()));
        if (hold == 0) return;
        supportHeldItem(main, item, wristMotion, false, hold);
        supportHeldItem(support, item, wristMotion, true, hold);
    }

    private static void supportHeldItem(Matrix4f arm, Matrix4f item, Matrix4f motion, boolean left, float hold) {
        inspectionArmEndpoints(arm, left);
        item.transformPosition(left ? -.18f : .18f, -.16f, .07f, TARGET)
            .lerp(HAND, 1 - hold);
        reachFromShoulder(arm, motion, true);
    }

    static void inspectionArmEndpoints(Matrix4f arm, boolean left) {
        FirstPersonArmRenderer.armEndpoints(
            ARM_MOUNT.set(arm)
                .mul(left ? LEFT_HELD_ARM : RIGHT_HELD_ARM),
            left,
            left ? -SHOULDER_ROLL : SHOULDER_ROLL,
            SHOULDER,
            HAND);
    }

    static void reachFromShoulder(Matrix4f arm, Matrix4f motion) {
        reachFromShoulder(arm, motion, false);
    }

    static void reachFromShoulder(Matrix4f arm, Matrix4f motion, boolean matchDistance) {
        TARGET.sub(SHOULDER);
        HAND.sub(SHOULDER);
        boolean hasDirection = HAND.lengthSquared() > 1e-8f && TARGET.lengthSquared() > 1e-8f;
        if (hasDirection) REACH_ROTATION.rotationTo(HAND, TARGET);
        else REACH_ROTATION.identity();
        motion.translation(SHOULDER)
            .rotate(REACH_ROTATION);
        if (matchDistance && hasDirection) {
            float stretch = Math.max(.72f, Math.min(1.48f, TARGET.length() / HAND.length()));
            FOREARM_AXIS.rotationTo(0, 1, 0, HAND.x, HAND.y, HAND.z);
            motion.rotate(FOREARM_AXIS)
                .scale(1, stretch, 1)
                .rotate(FOREARM_AXIS.conjugate());
            HAND.mul(stretch);
        }
        motion.translate(-SHOULDER.x, -SHOULDER.y, -SHOULDER.z);
        arm.mulLocal(motion);
        HAND.rotate(REACH_ROTATION)
            .add(SHOULDER);
        TARGET.add(SHOULDER);
    }

    private void aimRigArmsAtShoulders() {
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, BUFFER);
        RIG_VIEW.set(BUFFER);
        FirstPersonArmRenderer.armEndpoints(
            ARM_MOUNT.set(RIG_VIEW)
                .mul(pose.right)
                .mul(RIGHT_HELD_ARM),
            false,
            SHOULDER_ROLL,
            RIGHT_RIG_SHOULDER,
            HAND);
        FirstPersonArmRenderer.armEndpoints(
            ARM_MOUNT.set(pose.right)
                .scaleLocal(-1, 1, 1)
                .scale(-1, 1, 1)
                .mul(LEFT_HELD_ARM)
                .mulLocal(RIG_VIEW),
            true,
            -SHOULDER_ROLL,
            LEFT_RIG_SHOULDER,
            HAND);
    }

    private static void gripInspectionHand(boolean left, float aim, float partial) {
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, BUFFER);
        GRIP_VIEW.set(BUFFER);
        FirstPersonArmRenderer.armEndpoints(
            ARM_MOUNT.set(GRIP_VIEW)
                .mul(FirstPersonItemActions.INSTANCE.grip(left))
                .translate(left ? -GRIPPED_ARM_X : GRIPPED_ARM_X, GRIPPED_ARM_Y, 0),
            left,
            0,
            SHOULDER,
            HAND);

        TARGET.set(left ? LEFT_RIG_SHOULDER : RIGHT_RIG_SHOULDER)
            .sub(HAND);
        SHOULDER.sub(HAND);
        if (SHOULDER.lengthSquared() > 1e-8f && TARGET.lengthSquared() > 1e-8f) {
            // Blend from the resting grip while keeping the animated palm on the handle.
            REACH_ROTATION.rotationTo(SHOULDER, TARGET)
                .slerp(NO_REACH_ROTATION, 1 - aim * aim * (3 - 2 * aim));
            GRIP_VIEW.mulLocal(
                ARM_MOUNT.translation(HAND)
                    .rotate(REACH_ROTATION)
                    .translate(-HAND.x, -HAND.y, -HAND.z));
            gripHand(left, GRIP_VIEW, partial);
        } else gripHand(left, null, partial);
    }

    private static void gripHand(boolean left, Matrix4fc view, float partial) {
        GL11.glPushMatrix();
        try {
            if (view != null) GL11.glLoadMatrix(view.get(BUFFER));
            apply(FirstPersonItemActions.INSTANCE.grip(left));
            GL11.glTranslatef(left ? -GRIPPED_ARM_X : GRIPPED_ARM_X, GRIPPED_ARM_Y, 0);
            FirstPersonArmRenderer.render(left, 0, partial);
        } finally {
            GL11.glPopMatrix();
        }
    }

    private static Matrix4fc display(float x, float y, float z, float pitch, float yaw, float roll, float scale) {
        return new Matrix4f().translation(x / 16, y / 16, z / 16)
            .rotateXYZ((float) Math.toRadians(pitch), (float) Math.toRadians(yaw), (float) Math.toRadians(roll))
            .scale(scale);
    }

    static void apply(Matrix4fc matrix) {
        GL11.glMultMatrix(matrix.get(BUFFER));
    }

    private void draw(ItemRenderer renderer, Minecraft mc, ItemStack stack, float partial) {
        if (!offhand && FirstPersonItemActions.INSTANCE.playing("equip")
            && (EquipItemModels.draw(stack, partial) || TwoHandedEquip.draw(stack, partial))) return;
        int used = mc.thePlayer.isUsingItem() && offhand == FirstPersonAnimations.usingOffhandItem()
            ? mc.thePlayer.getItemInUseDuration()
            : -1;
        var tool = pose.handheldTool();
        var custom = pose.forgeRenderer();
        if (models == null
            ? DefaultItemModels
                .draw(pose.itemId(), pose.modelVariant(), used, mc.thePlayer.ticksExisted, pose.program())
            : models.draw(pose.itemId(), pose.modelVariant(), used, mc.thePlayer.ticksExisted, pose.program())) return;
        var mount = tool == null ? null : tool.equippedMount(stack);
        if (mount != null) {
            apply(mount);
            var previous = mountedStack;
            mountedStack = stack;
            try {
                renderer.renderItem(mc.thePlayer, stack, 0, ItemRenderType.EQUIPPED_FIRST_PERSON);
            } finally {
                mountedStack = previous;
            }
            return;
        }
        Item held = stack.getItem();
        boolean cube = held instanceof ItemBlock && RenderBlocks.renderItemIn3d(
            Block.getBlockFromItem(held)
                .getRenderType());
        if (pose.blockPose()) blockMount(held);
        else apply(switch (pose.itemId()) {
            case "minecraft:bow" -> BOW;
            case "minecraft:fishing_rod", "minecraft:carrot_on_a_stick" -> ROD;
            default -> pose.displayGrip() != null || tool != null ? HANDHELD : GENERATED;
        });
        // Forge already centers models that request its equipped-block helper.
        boolean blockHelper = custom != null && tool == null
            && custom
                .shouldUseRenderHelper(ItemRenderType.EQUIPPED_FIRST_PERSON, stack, ItemRendererHelper.EQUIPPED_BLOCK);
        if (!cube && !blockHelper) {
            // Center the legacy reversed-U extruded card in model space and undo renderItem's fixed sprite mount.
            GL11.glRotatef(180, 0, 1, 0);
            GL11.glTranslated(-.5, -.5, .03125);
            if (tool != null && tool.spriteMount() != null) apply(tool.spriteMount());
            else if (!pose.blockPose()) centerHandle(pose.displayGrip());
            undoForgeItemMount();
        }
        if (custom != null) {
            // Forge invokes the owner's renderer once; it draws all material layers itself.
            renderer.renderItem(mc.thePlayer, stack, 0, ItemRenderType.EQUIPPED_FIRST_PERSON);
            return;
        }
        int passes = held.requiresMultipleRenderPasses() ? held.getRenderPasses(stack.getItemDamage()) : 1;
        for (int pass = 0; pass < passes; pass++) {
            int rgb = held.getColorFromItemStack(stack, pass);
            GL11.glColor4f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1);
            if (held == Items.bow) {
                int stage = pose.program()
                    .bowStage();
                bowIcon = stage < 0 ? held.getIconFromDamage(stack.getItemDamage())
                    : Items.bow.getItemIconForUseDuration(stage);
            }
            try {
                renderer.renderItem(mc.thePlayer, stack, pass, ItemRenderType.EQUIPPED_FIRST_PERSON);
            } finally {
                bowIcon = null;
            }
        }
    }

    static void undoForgeItemMount() {
        GL11.glTranslated(.9375, .0625, 0);
        GL11.glRotatef(25, 0, 0, 1);
        GL11.glRotatef(-50, 0, 1, 0);
        GL11.glScalef(2f / 3, 2f / 3, 2f / 3);
        GL11.glTranslated(0, .3, 0);
    }

    private static void centerHandle(ToolGrip grip) {
        if (grip == null || grip == ToolGrip.HANDHELD) return;
        // Distances in the legacy 16px sprite. Offset perpendicular to its diagonal and in depth, so the handle
        // crosses the distal 4x4x4 skin cube without changing the reference shaft angle or sliding along the grip.
        float across = switch (grip) {
            case SWORD -> -.13f;
            case SHOVEL -> -.15f;
            default -> .38f;
        };
        float depth = grip == ToolGrip.SHOVEL ? -1.55f : .74f;
        GL11.glTranslatef(across / 16, across / 16, depth / 16);
    }

    private void blockMount(Item held) {
        GL11.glTranslated(.22, .25, .2);
        if (Block.getBlockFromItem(held) instanceof net.minecraft.block.BlockTorch || pose.isLantern()) {
            GL11.glTranslated(-.05, 0, 0);
            GL11.glScalef(1.75f, 1.75f, 1.75f);
        } else GL11.glTranslated(-.25, -.05, 0);
        GL11.glScalef(.3f, .3f, .3f);
        GL11.glTranslated(-.4, .05, -.2);
    }

    private void glow(ItemStack stack) {
        var glow = pose.program()
            .glow();
        if (glow == null) return;
        if (pose.blockPose()) {
            blockMount(stack.getItem());
            GL11.glTranslated(-.5, -.5, -.5);
        }
        GL11.glTranslated(glow.x(), glow.y(), glow.z());
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, BUFFER);
        float radius = .25f * glow.size()
            * (float) Math
                .sqrt(BUFFER.get(0) * BUFFER.get(0) + BUFFER.get(1) * BUFFER.get(1) + BUFFER.get(2) * BUFFER.get(2));
        float x = BUFFER.get(12), y = BUFFER.get(13), z = BUFFER.get(14);
        GL11.glLoadIdentity();
        particleBlend(GL11.GL_ONE);
        GL11.glColor4f(1, 1, 1, glow.alpha());
        if (bindParticle(glow.texture())) quad(x, y, z, radius);
    }

    private void drawScreenParticles() {
        int count = pose.program()
            .screenParticleCount();
        if (count == 0) return;
        particleBlend(GL11.GL_ONE_MINUS_SRC_ALPHA);
        for (int i = 0; i < count; i++) {
            var p = pose.program()
                .screenParticle(i);
            if (!bindParticle(p.texture())) continue;
            GL11.glColor4f(1, 1, 1, p.alpha());
            quad(p.x(), p.y(), p.z(), p.size() * .25f);
        }
    }

    private static boolean bindParticle(String texture) {
        if (models != null) return models.bindParticle(texture);
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(new ResourceLocation(texture));
        return true;
    }

    private static void particleBlend(int destination) {
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glDisable(GL11.GL_CULL_FACE);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, destination);
        GL11.glDepthMask(false);
    }

    private static void quad(float x, float y, float z, float radius) {
        var mesh = Tessellator.instance;
        mesh.startDrawingQuads();
        mesh.addVertexWithUV(x - radius, y - radius, z, 0, 1);
        mesh.addVertexWithUV(x + radius, y - radius, z, 1, 1);
        mesh.addVertexWithUV(x + radius, y + radius, z, 1, 0);
        mesh.addVertexWithUV(x - radius, y + radius, z, 0, 0);
        mesh.draw();
    }

    private static void map(Minecraft mc, ItemStack stack, ItemMap map) {
        GL11.glTranslated(-.05, .2, .1);
        GL11.glRotatef(-12, 0, 1, 0);
        GL11.glRotatef(180, 0, 1, 0);
        GL11.glRotatef(180, 0, 0, 1);
        GL11.glScalef(.38f, .38f, .38f);
        GL11.glTranslated(-.5, -.5, 0);
        GL11.glScalef(1f / 128, 1f / 128, 1f / 128);
        mc.getTextureManager()
            .bindTexture(MAP);
        var mesh = Tessellator.instance;
        mesh.startDrawingQuads();
        mesh.addVertexWithUV(-7, 135, 0, 0, 1);
        mesh.addVertexWithUV(135, 135, 0, 1, 1);
        mesh.addVertexWithUV(135, -7, 0, 1, 0);
        mesh.addVertexWithUV(-7, -7, 0, 0, 0);
        mesh.draw();
        var data = map.getMapData(stack, mc.theWorld);
        if (data != null) mc.entityRenderer.getMapItemRenderer()
            .func_148250_a(data, false);
    }

}
