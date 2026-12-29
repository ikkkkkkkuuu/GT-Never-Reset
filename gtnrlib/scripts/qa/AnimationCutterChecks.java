package com.xyp.gtnrlib.qa;

import java.nio.DoubleBuffer;
import java.nio.FloatBuffer;
import java.util.Arrays;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.RenderPlayer;
import net.minecraft.item.ItemStack;
import net.minecraftforge.client.IItemRenderer;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;

import com.xyp.gtnrlib.client.animation.FirstPersonItemActions;
import com.xyp.gtnrlib.client.animation.HmiFirstPerson;
import com.xyp.gtnrlib.client.animation.HmiItemBindings;
import com.xyp.gtnrlib.client.input.KeyBindingLookup;

import gregtech.api.enums.Materials;
import gregtech.common.items.IDMetaTool01;
import gregtech.common.items.MetaGeneratedTool01;

/** Checks the visible blade edges and source texture ownership independently of hand separation. */
final class AnimationCutterChecks implements IItemRenderer {

    private static final int GRID = 32;
    private static final String INSPECT = "gtnrlib:wire_cutter_inspect";
    private final int[] coverage = new int[GRID * GRID];
    private final FloatBuffer buffer = BufferUtils.createFloatBuffer(16);
    private final DoubleBuffer equation = BufferUtils.createDoubleBuffer(4);
    private final Matrix4f mount = new Matrix4f();
    private final Minecraft mc = Minecraft.getMinecraft();
    private final int zoom = mc.displayHeight / 24;
    private final int x0 = (mc.displayWidth - 16 * zoom) / 2, y0 = (mc.displayHeight - 16 * zoom) / 2;
    private final HmiItemBindings.TwoHandedTool rig;
    private final IItemRenderer gt;

    private AnimationCutterChecks(HmiItemBindings.TwoHandedTool rig, IItemRenderer gt) {
        this.rig = rig;
        this.gt = gt;
    }

    static void check(AnimationClientChecks qa, ItemStack steel, HmiItemBindings.TwoHandedTool rig, IItemRenderer gt)
        throws Exception {
        var probe = new AnimationCutterChecks(rig, gt);
        var reference = probe.view(qa, "stock", steel, .125, true, false);
        int[] gaps = new int[6];
        double[] times = { 0, .10, .125, .15, .21, .30 };
        for (int i = 0; i < times.length; i++) {
            var pixels = probe.view(qa, "steel-" + i, steel, times[i], false, false);
            gaps[i] = probe.gap(pixels);
            if (i == 2 || i == 3) qa.require(
                Arrays.equals(reference, pixels),
                "closed steel cutter matches the single GT sprite pixel-for-pixel at " + times[i]);
            for (int x = 6; x < 10; x++) {
                int center = probe.index(x * probe.zoom + probe.zoom / 2, 9 * probe.zoom + probe.zoom / 2);
                if (pixels[center] == pixels[0] || pixels[center] != reference[center])
                    throw new AssertionError("pin changed at source column " + x + ", t=" + times[i]);
            }
        }
        qa.require(
            gaps[0] > gaps[1] && gaps[1] > 0
                && gaps[2] == 0
                && gaps[3] == 0
                && gaps[4] > 0
                && gaps[4] < gaps[5]
                && gaps[5] == gaps[0],
            "actual cutting-edge gap in pixels: " + Arrays.toString(gaps));
        var gold = MetaGeneratedTool01.INSTANCE
            .getToolWithStats(IDMetaTool01.WIRECUTTER.ID, 1, Materials.Gold, Materials.Wood, null);
        var goldStock = probe.view(qa, "gold-stock", gold, .125, true, false);
        qa.require(
            !Arrays.equals(goldStock, reference)
                && Arrays.equals(goldStock, probe.view(qa, "gold-closed", gold, .125, false, false)),
            "closed gold cutter retains its own GT material and overlay");
        var tiltedStock = probe.view(qa, "angled-stock", steel, .125, true, true);
        var tiltedClosed = probe.view(qa, "angled-closed", steel, .125, false, true);
        qa.require(Arrays.equals(tiltedStock, tiltedClosed), "closed steel cutter matches GT from an oblique view");
        for (double t : new double[] { .1249, .1501 }) {
            var adjacent = probe.view(qa, "angled-" + t, steel, t, false, true);
            int changed = 0, visible = 0;
            for (int i = 0; i < adjacent.length; i++) {
                if (tiltedStock[i] != tiltedStock[0]) visible++;
                if (adjacent[i] != tiltedStock[i]) changed++;
            }
            qa.require(
                changed * 100 < visible,
                "next to blade contact at " + t
                    + " seconds, changed pixels / visible tool: "
                    + changed
                    + "/"
                    + visible);
        }
    }

    static void checkEquip(AnimationClientChecks qa, ItemStack tool) throws Exception {
        var mc = Minecraft.getMinecraft();
        var player = mc.thePlayer;
        var hmi = HmiFirstPerson.INSTANCE;
        var actions = FirstPersonItemActions.INSTANCE;
        var saved = tool.copy();
        qa.tickPlayer();
        qa.require(actions.equipTime("gtnrlib:wire_cutter_equip", 0) == 0, "manual cutter starts its own draw");
        AnimationEquipChecks.record(qa, mc, "wire_cutter", 60);
        qa.require(!actions.playing("equip") && actions.trigger("equip"), "cutter arrival plays once");
        var probe = new AnimationCutterChecks((HmiItemBindings.TwoHandedTool) hmi.handheldTool(), hmi.forgeRenderer());
        var model = ((RenderPlayer) RenderManager.instance.getEntityRenderObject(player)).modelBipedMain;
        int start = player.ticksExisted;
        try (var right = new AnimationBlockInspectChecks.ArmProbe(model, false);
            var left = new AnimationBlockInspectChecks.ArmProbe(model, true)) {
            var gaps = new int[6];
            var spans = new float[6];
            int[] ticks = { 1, 5, 10, 12, 14, 16 };
            double launch = 0;
            for (int i = 0; i < ticks.length; i++) {
                player.ticksExisted = start + ticks[i];
                qa.draw(mc, "cutter-arrival-" + i, .5f);
                var pose = actions.sampleRigInspection(tool, .5f);
                if (i == 0) launch = pose.position()
                    .y();
                if (i == 1) qa.require(
                    pose.position()
                        .y() > launch + .8,
                    "cutter rises before the catch");
                spans[i] = right.palm()
                    .distance(left.palm());
                gaps[i] = probe.gap(probe.view(qa, "arrival-" + i, tool, 0, false, false, true));
            }
            qa.require(
                gaps[1] > gaps[0] && gaps[2] == 0 && gaps[3] > 0 && gaps[4] == 0 && gaps[5] > 0,
                "visible jaws open in flight and close twice: " + Arrays.toString(gaps));
            qa.require(spans[2] < spans[3] - .05f && spans[4] < spans[3] - .05f, "both grips squeeze with the blades");
        }
        player.ticksExisted = start + 19;
        qa.tickPlayer();
        qa.require(
            !actions.playing("equip") && hmi.strokeSeconds() == 0
                && !player.isSwingInProgress
                && !player.isUsingItem()
                && ItemStack.areItemStacksEqual(tool, saved),
            "two presentation snips leave the cutter and gameplay swing untouched");
    }

    static void checkInspection(AnimationClientChecks qa, ItemStack tool) throws Exception {
        var mc = Minecraft.getMinecraft();
        var player = mc.thePlayer;
        var hmi = HmiFirstPerson.INSTANCE;
        var actions = FirstPersonItemActions.INSTANCE;
        var key = KeyBindingLookup.find("gtnrlib.key.inspect_block", null);
        qa.require(key != null, "inspection key available for the manual GT wire cutter");
        int previousTick = player.ticksExisted;
        var powered = player.getHeldItem();
        var model = ((RenderPlayer) RenderManager.instance.getEntityRenderObject(player)).modelBipedMain;
        try (var rightArm = new AnimationBlockInspectChecks.ArmProbe(model, false);
            var leftArm = new AnimationBlockInspectChecks.ArmProbe(model, true)) {
            player.isSwingInProgress = false;
            AnimationBlockInspectChecks.press(key);
            qa.require(!actions.playing(INSPECT), "powered GT cutter ignores manual inspection");
            qa.equip(mc, tool);
            hmi.detach();
            for (int warmup = 0; warmup < 30; warmup++) {
                player.ticksExisted++;
                hmi.sample(tool, 0, 0);
            }
            int start = player.ticksExisted;
            qa.draw(mc, "cutter-inspect-idle");
            var saved = tool.copy();
            var restSpan = rightArm.palm()
                .distance(leftArm.palm());
            var probe = new AnimationCutterChecks(
                (HmiItemBindings.TwoHandedTool) hmi.handheldTool(),
                hmi.forgeRenderer());
            var restGap = probe.gap(probe.view(qa, "inspect-reference-open", tool, 0, false, false));

            AnimationBlockInspectChecks.press(key);
            qa.require(
                actions.playing(INSPECT) && hmi.strokeSeconds() == 0,
                "manual cutter inspection is separate from the snip");
            player.ticksExisted = start + 15;
            qa.draw(mc, "cutter-inspect-wide");
            float wideSpan = rightArm.palm()
                .distance(leftArm.palm());
            int wideGap = probe.gap(probe.view(qa, "inspect-wide", tool, 0, false, false, true));
            var firstView = probe.mount.transformDirection(new Vector3f(0, 0, 1));
            qa.require(wideGap > restGap, "the visible blade gap grows from " + restGap + " to " + wideGap);
            qa.require(wideSpan > restSpan + .03f, "both palms widen from " + restSpan + " to " + wideSpan);

            player.ticksExisted = start + 23;
            qa.draw(mc, "cutter-inspect-other-side");
            probe.view(qa, "inspect-other-side", tool, 0, false, false, true);
            qa.require(
                probe.mount.transformDirection(new Vector3f(0, 0, 1))
                    .distance(firstView) > .10f,
                "both hands tilt the opened blades to examine the other side");
            AnimationBlockInspectChecks.press(key);

            player.ticksExisted = start + 35;
            qa.draw(mc, "cutter-inspect-closed");
            float closedSpan = rightArm.palm()
                .distance(leftArm.palm());
            int[] closed = probe.view(qa, "inspect-closed", tool, 0, false, false, true);
            int[] stock = probe.view(qa, "inspect-reference-stock", tool, 0, true, false, true);
            qa.require(
                closedSpan < wideSpan - .03f && Arrays.equals(closed, stock),
                "both hands close the cutter, matching the stock GT sprite at contact");

            player.ticksExisted = start + 62;
            qa.draw(mc, "cutter-inspect-recovered");
            qa.require(
                !actions.playing(INSPECT) && Math.abs(
                    rightArm.palm()
                        .distance(leftArm.palm()) - restSpan)
                    < .05f,
                "both grips return to rest on schedule after a repeated inspection key");
            qa.require(
                player.getHeldItem() == tool && ItemStack.areItemStacksEqual(tool, saved)
                    && !player.isSwingInProgress
                    && !player.isUsingItem()
                    && hmi.strokeSeconds() == 0,
                "cutter inspection preserves the tool and its gameplay state");
        } finally {
            player.ticksExisted = previousTick;
            qa.equip(mc, powered);
            qa.tickPlayer();
            hmi.detach();
        }
    }

    private int[] view(AnimationClientChecks qa, String name, ItemStack stack, double time, boolean stock,
        boolean angled) throws Exception {
        return view(qa, name, stack, time, stock, angled, false);
    }

    private int[] view(AnimationClientChecks qa, String name, ItemStack stack, double time, boolean stock,
        boolean angled, boolean inspecting) throws Exception {
        return qa.draw(mc, "cutter-face-" + name, .5f, () -> {
            GL11.glDisable(GL11.GL_LIGHTING);
            // Read the clip equations actually installed for every GT draw and the stationary pin's model matrix.
            Arrays.fill(coverage, 0);
            GL11.glPushMatrix();
            try {
                renderPose(stack, this, time, inspecting);
            } finally {
                GL11.glPopMatrix();
            }
            if (!stock) qa.require(
                Arrays.stream(coverage)
                    .allMatch(n -> n == 1),
                "each of 1024 source samples belongs to exactly one cutter part at " + time);
            // The native and animated sprite must go through the same projection and model matrix rounding.
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glLoadIdentity();
            GL11.glOrtho(0, mc.displayWidth, 0, mc.displayHeight, -4, 4);
            GL11.glTranslatef(x0, y0, 0);
            GL11.glScalef(16 * zoom, 16 * zoom, 1);
            if (angled) {
                GL11.glTranslatef(.5f, .5f, 0);
                GL11.glRotatef(-38, 1, 0, 0);
                GL11.glRotatef(12, 0, 1, 0);
                GL11.glTranslatef(-.5f, -.5f, 0);
            }
            GL11.glMultMatrix(
                new Matrix4f(mount).invert()
                    .get(buffer));
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            if (stock) {
                GL11.glLoadMatrix(mount.get(buffer));
                gt.renderItem(ItemRenderType.EQUIPPED_FIRST_PERSON, stack);
            } else renderPose(stack, gt, time, inspecting);
        });
    }

    private void renderPose(ItemStack stack, IItemRenderer renderer, double time, boolean inspecting) {
        if (inspecting) rig.renderGripped(stack, renderer, .5f, left -> {});
        else rig.render(stack, renderer, time, left -> {});
    }

    private int gap(int[] pixels) {
        int center = 8 * zoom, y = 12 * zoom + zoom / 2;
        int l = center - 1, r = center;
        while (l >= 0 && pixels[index(l, y)] == pixels[0]) l--;
        while (r < 16 * zoom && pixels[index(r, y)] == pixels[0]) r++;
        if (l < 0 || r == 16 * zoom) throw new AssertionError("missing jaw on the scan line");
        return r - l - 1;
    }

    private int index(int x, int y) {
        return (mc.displayHeight - 1 - y0 - y) * mc.displayWidth + x0 + x;
    }

    @Override
    public void renderItem(ItemRenderType type, ItemStack stack, Object... data) {
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, buffer);
        mount.set(buffer);
        var planes = new double[2][4];
        for (int i = 0; i < planes.length; i++) {
            int plane = GL11.GL_CLIP_PLANE0 + i;
            if (!GL11.glIsEnabled(plane)) continue;
            GL11.glGetClipPlane(plane, equation);
            for (int j = 0; j < 4; j++) planes[i][j] = equation.get(j);
        }
        var eye = new Vector3f();
        for (int y = 0; y < GRID; y++) for (int x = 0; x < GRID; x++) {
            mount.transformPosition(eye.set((x + .5f) / GRID, (y + .5f) / GRID, 0));
            boolean inside = true;
            for (var p : planes) if (p[0] * eye.x + p[1] * eye.y + p[2] * eye.z + p[3] < 0) inside = false;
            if (inside) coverage[y * GRID + x]++;
        }
    }

    @Override
    public boolean handleRenderType(ItemStack stack, ItemRenderType type) {
        return type == ItemRenderType.EQUIPPED_FIRST_PERSON;
    }

    @Override
    public boolean shouldUseRenderHelper(ItemRenderType type, ItemStack stack, ItemRendererHelper helper) {
        return false;
    }
}
