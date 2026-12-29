package com.xyp.gtnrlib.client.render.animation;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBook;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.IIcon;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;

import org.lwjgl.opengl.GL11;

import com.xyp.gtnrlib.client.animation.FirstPersonItemActions;
import com.xyp.gtnrlib.client.animation.HmiFirstPerson;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Temporary models for the built-in main-hand arrivals. The caller has already applied the item pose. */
@SideOnly(Side.CLIENT)
final class EquipItemModels {

    private static final ResourceLocation BOOK_TEXTURE = new ResourceLocation(
        "textures/entity/enchanting_table_book.png");
    private static final ModelBook BOOK = new ModelBook();
    private static final float BOOK_UNIT = .048f;
    private static final double CATCH = .4;

    private EquipItemModels() {}

    static boolean draw(ItemStack stack, float partial) {
        var item = stack.getItem();
        var actions = FirstPersonItemActions.INSTANCE;
        if (item == Items.potionitem) {
            double seconds = actions.equipTime("gtnrlib:potion_equip", partial);
            if (seconds < 0 || seconds >= .83) return false;
            var liquid = item.getIcon(stack, 0);
            if (liquid == null) return false;
            potion(stack, liquid, seconds);
            return true;
        }
        if (item != Items.book && item != Items.enchanted_book
            && item != Items.writable_book
            && item != Items.written_book) return false;
        double seconds = actions.equipTime("gtnrlib:book_equip", partial);
        if (seconds < 0 || seconds >= 1.12) return false;
        book(stack, seconds);
        return true;
    }

    private static void book(ItemStack stack, double seconds) {
        float open = ease(seconds, .19, .4) * (1 - ease(seconds, .86, 1.04));
        float blend = ease(seconds, 1.04, 1.12);
        BOOK.setRotationAngles(0, 0, 0, open, 0, 0, null);
        float halfAngle = BOOK.pagesRight.rotateAngleY;
        // The closed page blocks otherwise share the spine's plane at X = 0.
        float inset = .12f * (1 - open);
        BOOK.pagesRight.rotationPointX += inset;
        BOOK.pagesLeft.rotationPointX += inset;
        BOOK.flippingPageRight.rotationPointX += inset;
        if (blend > 0) GL11.glPushAttrib(GL11.GL_DEPTH_BUFFER_BIT);
        GL11.glPushMatrix();
        try {
            // Keep the back cover seated on the palm. Only the front cover swings about the spine.
            GL11.glTranslatef(-.15f, .175f, .04f);
            GL11.glRotatef(-15 - (float) Math.toDegrees(halfAngle), 0, 1, 0);
            GL11.glRotatef(180, 1, 0, 0);
            Minecraft.getMinecraft()
                .getTextureManager()
                .bindTexture(BOOK_TEXTURE);
            if (blend > 0) {
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                GL11.glDepthMask(false);
            }
            int leather = stack.getItem() == Items.enchanted_book ? 0xba82ff
                : stack.getItem() == Items.written_book ? 0xd2b399
                    : stack.getItem() == Items.writable_book ? 0xffd895 : 0xecbb8c;
            color(leather, 1 - blend);
            BOOK.bookSpine.render(BOOK_UNIT);
            BOOK.coverRight.render(BOOK_UNIT);
            // Only the outside of the closed book participates in the fade to the inventory sprite.
            if (blend == 0) {
                BOOK.coverLeft.render(BOOK_UNIT);
                color(0xfff4de, 1);
                BOOK.pagesRight.render(BOOK_UNIT);
                BOOK.pagesLeft.render(BOOK_UNIT);
                // Turn three leaves in succession, lifting the next one before the previous one lands.
                for (int i = 0; i < 3; i++) {
                    double start = .335 + .15 * i;
                    float phase = ease(seconds, start, start + .22);
                    if (phase == 0 || phase == 1) continue;
                    BOOK.flippingPageRight.rotateAngleY = halfAngle * (2 * phase - 1);
                    BOOK.flippingPageRight.render(BOOK_UNIT);
                }
            }
        } finally {
            GL11.glPopMatrix();
            if (blend > 0) GL11.glPopAttrib();
        }
        if (blend > 0) {
            spriteMount();
            drawPass(stack, 0, blend);
        }
    }

    private static void potion(ItemStack stack, IIcon liquid, double seconds) {
        spriteMount();
        int tint = stack.getItem()
            .getColorFromItemStack(stack, 0);
        var pose = HmiFirstPerson.INSTANCE.item;
        double time = Math.max(0, seconds - CATCH);
        // Project gravity into the bottle plane. The impact adds a damped oscillation to the free surface.
        double angle = Math.atan2(pose.m01(), pose.m11()) + .71 * Math.sin(34 * time) * Math.exp(-4.5 * time);
        double nx = Math.sin(angle), ny = Math.cos(angle);
        double level = 1.35 + 3.6 * ease(seconds, .67, .83);
        Minecraft.getMinecraft()
            .getTextureManager()
            .bindTexture(TextureMap.locationItemsTexture);
        GL11.glPushAttrib(GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
        try {
            GL11.glDisable(GL11.GL_CULL_FACE);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glDepthFunc(GL11.GL_LEQUAL);
            // These clipped fans share a plane. Only the opaque liquid writes depth, behind the bottle highlights.
            GL11.glDepthMask(false);
            color(0xb6dcff, .24f);
            liquidLayer(liquid, nx, ny, 24);
            color(tint | 0x787878, 1);
            liquidLayer(liquid, nx, ny, level + .35);
            GL11.glDepthMask(true);
            color(tint, 1);
            liquidLayer(liquid, nx, ny, level);
        } finally {
            GL11.glPopAttrib();
        }
        // The original second pass supplies the bottle highlights, cork and splash/drinkable silhouette.
        drawPass(stack, 1, 1);
    }

    private static void spriteMount() {
        GL11.glTranslatef(0, 3f / 16, 1f / 16);
        GL11.glScalef(.55f, .55f, .55f);
    }

    private static void drawPass(ItemStack stack, int pass, float alpha) {
        var mc = Minecraft.getMinecraft();
        GL11.glRotatef(180, 0, 1, 0);
        GL11.glTranslated(-.5, -.5, .03125);
        HmiPoseRenderer.undoForgeItemMount();
        color(
            stack.getItem()
                .getColorFromItemStack(stack, pass),
            alpha);
        mc.entityRenderer.itemRenderer.renderItem(mc.thePlayer, stack, pass, ItemRenderType.EQUIPPED_FIRST_PERSON);
    }

    // Clip the actual tinted overlay in its 16-pixel UV space. Its alpha mask keeps the surface inside the glass.
    private static void liquidLayer(IIcon icon, double nx, double ny, double level) {
        double x = 0, y = 0;
        double previous = -8.5 * nx + 11 * ny - level;
        GL11.glBegin(GL11.GL_TRIANGLE_FAN);
        GL11.glNormal3f(0, 0, 1);
        for (int corner = 0; corner < 4; corner++) {
            double u = corner == 1 || corner == 2 ? 16 : 0;
            double v = corner < 2 ? 16 : 0;
            double distance = (u - 8.5) * nx + (11 - v) * ny - level;
            if ((previous < 0) != (distance < 0)) {
                double t = previous / (previous - distance);
                vertex(icon, x + (u - x) * t, y + (v - y) * t);
            }
            if (distance < 0) vertex(icon, u, v);
            x = u;
            y = v;
            previous = distance;
        }
        GL11.glEnd();
    }

    private static void vertex(IIcon icon, double u, double v) {
        GL11.glTexCoord2f(icon.getInterpolatedU(u), icon.getInterpolatedV(v));
        GL11.glVertex3d(u / 16 - .5, .5 - v / 16, .025);
    }

    private static void color(int rgb, float alpha) {
        GL11.glColor4f((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, alpha);
    }

    private static float ease(double seconds, double start, double end) {
        double t = Math.max(0, Math.min(1, (seconds - start) / (end - start)));
        return (float) (t * t * (3 - 2 * t));
    }
}
