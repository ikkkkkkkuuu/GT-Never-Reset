package com.xyp.gtnrlib.client.render.animation;

import static com.xyp.gtnrlib.client.render.animation.HmiPoseRenderer.BOW;
import static com.xyp.gtnrlib.client.render.animation.HmiPoseRenderer.HAND;
import static com.xyp.gtnrlib.client.render.animation.HmiPoseRenderer.HANDHELD;
import static com.xyp.gtnrlib.client.render.animation.HmiPoseRenderer.SHOULDER;
import static com.xyp.gtnrlib.client.render.animation.HmiPoseRenderer.TARGET;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;

import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

import com.xyp.gtnrlib.api.animation.AnimationClip.Vec;
import com.xyp.gtnrlib.client.animation.FirstPersonItemActions;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** The two palms can meet different points of a tool, or let it move independently during flight. */
@SideOnly(Side.CLIENT)
public final class TwoHandedEquip {

    private static final String BOW_EQUIP = "gtnrlib:bow_equip";
    private static final String HAMMER_EQUIP = "gtnrlib:hammer_equip";
    private static final float DRAW = 2.2f;
    private static final Vector3f GRIP = new Vector3f(), POINT = new Vector3f();
    private static final int[][] FACES = { { 0, 0, 1, 4, 6, 7, 5 }, { 0, 0, -1, 0, 1, 3, 2 }, { 1, 0, 0, 1, 5, 7, 3 },
        { -1, 0, 0, 0, 2, 6, 4 }, { 0, 1, 0, 0, 4, 5, 1 }, { 0, -1, 0, 2, 3, 7, 6 } };
    private static float pull;

    private TwoHandedEquip() {}

    public static boolean supports(String clipId) {
        return BOW_EQUIP.equals(clipId) || HAMMER_EQUIP.equals(clipId);
    }

    public static void pose(String clipId, Matrix4f main, Matrix4f support, Matrix4f item, Matrix4f motion,
        Vec transfer, Vec carry) {
        boolean bow = BOW_EQUIP.equals(clipId);
        float hold = unit(transfer.x());
        float left = unit(transfer.z());
        float phase = (float) transfer.y();
        pull = bow ? unit(phase) : 0;
        if (hold == 0) return;
        if (left > 0) support.set(main)
            .scaleLocal(-1, 1, 1)
            .scale(-1, 1, 1);

        // The carry keys locate the handle in view space. Fade back to the current moving grip at the end.
        if (bow) BOW.transformPosition(-.125f, .125f, 0, GRIP);
        else HANDHELD.transformPosition(-.345f, -.345f, 0, GRIP);
        item.transformPosition(GRIP);
        POINT.set((float) carry.x(), (float) carry.y(), (float) carry.z())
            .sub(GRIP)
            .mul(hold);
        item.translateLocal(POINT);
        GRIP.add(POINT);
        HmiPoseRenderer.inspectionArmEndpoints(main, false);
        if (bow) {
            // Negative phase follows the throw. Lead the falling handle up and in, then give way on contact.
            float ready = unit((1 + phase) / .75f);
            float catchWeight = unit(1 + 4 * phase);
            TARGET.set(.41f - .11f * ready, -.39f + .215f * ready + .55f * Math.min(0, 1 + phase), -.73f - .14f * ready)
                .lerp(GRIP, catchWeight);
        } else TARGET.set(GRIP)
            .add(.025f, -.014f - Math.max(0, phase), .014f);
        reach(main, motion, hold);
        if (left <= 0) return;

        HmiPoseRenderer.inspectionArmEndpoints(support, true);
        if (bow) {
            float string = (1 + DRAW * pull) / 16;
            BOW.transformPosition(string, -string, 0, POINT);
            // Let the inner edge of the left fist catch the string, leaving the bow grip clear.
            item.transformPosition(POINT)
                .add(-.077f, -.048f, .015f);
            TARGET.set(GRIP)
                .lerp(POINT, unit(2 * (1 + phase)));
        } else {
            // Support the upper handle from below, keeping the head visible beyond the left knuckles.
            HANDHELD.transformPosition(.01f, .01f, 0, POINT);
            item.transformPosition(POINT, TARGET)
                .add(-.014f, -.095f - Math.max(0, phase), -.012f);
        }
        TARGET.lerp(POINT.set(-.58f, -.88f, -.7f), 1 - left);
        reach(support, motion, 1);
    }

    private static void reach(Matrix4f arm, Matrix4f motion, float weight) {
        // The solver aims the distal face. The palm center is ten pixels from the shoulder along a 12-pixel arm.
        TARGET.sub(SHOULDER)
            .mul(12f / 10)
            .add(SHOULDER)
            .lerp(HAND, 1 - weight);
        HmiPoseRenderer.reachFromShoulder(arm, motion, true);
    }

    private static float unit(double value) {
        return (float) Math.max(0, Math.min(1, value));
    }

    static boolean draw(ItemStack stack, float partial) {
        if (stack.getItem() != Items.bow || pull <= 0
            || FirstPersonItemActions.INSTANCE.equipTime(BOW_EQUIP, partial) < 0) return false;
        var icon = Items.bow.getIconFromDamage(stack.getItemDamage());
        if (icon == null) return false;
        HmiPoseRenderer.apply(BOW);
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(TextureMap.locationItemsTexture);
        GL11.glColor4f(1, 1, 1, 1);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        GL11.glAlphaFunc(GL11.GL_GREATER, .1f);
        var mesh = Tessellator.instance;
        mesh.startDrawingQuads();
        for (int v = 0; v < 16; v++) {
            for (int u = 0; u < 16; u++) {
                for (int[] face : FACES) {
                    mesh.setNormal(face[0], face[1], face[2]);
                    for (int i = 3; i < 7; i++) vertex(mesh, icon, face[i], face[0], face[1], u, v);
                }
            }
        }
        mesh.draw();
        return true;
    }

    private static void vertex(Tessellator mesh, IIcon icon, int corner, int nx, int ny, int u, int v) {
        // Flex the extruded standby icon. The two string segments share a moving nock and stay pinned at the tips.
        int x = u + (corner & 1), y = v + (corner >> 1 & 1);
        float span = unit(Math.abs(x - y) / 11f);
        float string = unit((x + y - 13) / 4f);
        float bend = pull * (DRAW * (1 - span) * string + .26f * span * span);
        mesh.addVertexWithUV(
            (x - 8 + bend) / 16,
            (8 - y - bend) / 16,
            (corner & 4) == 0 ? -.03125 : .03125,
            icon.getInterpolatedU(nx == 0 ? x : u + .5),
            icon.getInterpolatedV(ny == 0 ? y : v + .5));
    }
}
