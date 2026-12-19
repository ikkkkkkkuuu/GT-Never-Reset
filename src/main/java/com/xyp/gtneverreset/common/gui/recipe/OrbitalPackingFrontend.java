package com.xyp.gtneverreset.common.gui.recipe;

import java.awt.Point;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.drawable.GuiDraw;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.modularui2.GTGuiTextures;
import gregtech.api.recipe.RecipeMap;

@SideOnly(Side.CLIENT)
public final class OrbitalPackingFrontend {

    public static final int WIDTH = 166, MIN_HEIGHT = 162;
    public static final int MODULE_X = 12, MACHINE_X = 57, RESULT_X = 137, SLOT_Y = 23;
    public static final int STRUCTURE_Y = 53, COUNT_Y = 70;
    private static final int TRACK_LEFT = 66, TRACK_RIGHT = 151;
    private static final int COLUMNS = 3, BILL_TOP = 102;
    private static final int INK = 0xff23242b, NOTE = 0xff39445a;

    private OrbitalPackingFrontend() {}

    public static int materialX(int index) {
        return 8 + index % COLUMNS * 51;
    }

    public static int materialY(int index) {
        return BILL_TOP + index / COLUMNS * 20;
    }

    public static int height(int types) {
        return MIN_HEIGHT + Math.max(0, types - 1) / COLUMNS * 20;
    }

    public static int sliderAt(Point mouse) {
        if (mouse.x < TRACK_LEFT - 5 || mouse.x > TRACK_RIGHT + 5) return -1;
        for (int y : new int[] { STRUCTURE_Y, COUNT_Y }) if (mouse.y >= y && mouse.y < y + 14) return y;
        return -1;
    }

    public static int sliderValue(int x, int limit) {
        int position = Math.max(TRACK_LEFT, Math.min(x, TRACK_RIGHT)) - TRACK_LEFT;
        return 1 + Math.round((limit - 1) * position / (float) (TRACK_RIGHT - TRACK_LEFT));
    }

    public static String mapName(RecipeMap<?> map) {
        return StatCollector.translateToLocal(map.getDefaultRecipeCategory().unlocalizedName);
    }

    public static void draw(ItemStack machine, int setting, int settingLimit, int countLimit, List<String> amounts,
        long blocks, List<RecipeMap<?>> maps, boolean unload, boolean saved, int firstMap) {
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glColor4f(1, 1, 1, 1);
        int types = amounts.size();
        int h = height(types);
        GTGuiTextures.BACKGROUND_STANDARD.draw(0, 0, WIDTH, h);
        GTGuiTextures.BACKGROUND_TERMINAL.draw(4, 4, 158, 15);
        text(machine.getDisplayName(), 8, 8, 150, 0xffa7f3ff);
        GTGuiTextures.SLOT_ITEM_PURPLE.draw(MODULE_X - 1, SLOT_Y - 1, 18, 18);
        GTGuiTextures.SLOT_ITEM_STANDARD.draw(MACHINE_X - 1, SLOT_Y - 1, 18, 18);
        GTGuiTextures.SLOT_ITEM_GREEN.draw(RESULT_X - 1, SLOT_Y - 1, 18, 18);
        text(unload ? "→" : "+", 36, 27, 16, INK);
        text(unload ? "+" : "→", 113, 27, 16, INK);
        // #tr gtnr.nei.orbital.pack
        // # Pack
        // # zh_CN 封装
        // #tr gtnr.nei.orbital.unpack
        // # Unpack
        // # zh_CN 拆封
        text(tr(unload ? "gtnr.nei.orbital.unpack" : "gtnr.nei.orbital.pack"), 79, 27, 33, INK);
        // #tr gtnr.nei.orbital.setting
        // # Tier
        // # zh_CN 结构档位
        slider(STRUCTURE_Y, tr("gtnr.nei.orbital.setting"), setting, settingLimit);
        // #tr gtnr.nei.orbital.count
        // # Machines
        // # zh_CN 主机台数
        slider(COUNT_Y, tr("gtnr.nei.orbital.count"), machine.stackSize, countLimit);
        // #tr gtnr.nei.orbital.blocks
        // # Blocks (%s total)
        // # zh_CN 结构材料（共 %s 个）
        // #tr gtnr.nei.orbital.refund
        // # Returned (%s total)
        // # zh_CN 返还材料（共 %s 个）
        text(
            tr(unload ? "gtnr.nei.orbital.refund" : "gtnr.nei.orbital.blocks", String.format("%,d", blocks)),
            10,
            89,
            146,
            INK);
        for (int i = 0; i < types; i++) {
            GTGuiTextures.SLOT_ITEM_STANDARD.draw(materialX(i) - 1, materialY(i) - 1, 18, 18);
            String amount = amounts.get(i);
            int width = Minecraft.getMinecraft().fontRenderer.getStringWidth(amount);
            GuiDraw.drawText(
                amount,
                materialX(i) + 19,
                materialY(i) + 5,
                Math.min(.9f, 31f / Math.max(1, width)),
                INK,
                false);
            GL11.glColor4f(1, 1, 1, 1);
        }
        if (types == 0) {
            // #tr gtnr.nei.orbital.none
            // # No structure blocks needed
            // # zh_CN 无需额外结构材料
            text(tr("gtnr.nei.orbital.none"), 11, BILL_TOP + 4, 145, NOTE);
        }
        GTGuiTextures.BACKGROUND_TERMINAL.draw(6, h - 38, 154, 16);
        // #tr gtnr.nei.orbital.missing
        // # No available recipe maps
        // # zh_CN 当前无可用配方池
        String pool = maps.isEmpty() ? tr("gtnr.nei.orbital.missing") : mapName(maps.get(firstMap));
        if (maps.size() > 1) pool = "[" + (firstMap + 1) + "/" + maps.size() + "] " + pool;
        text(pool, 10, h - 34, 146, 0xfff7d080);
        // #tr gtnr.nei.orbital.cell
        // # Use material slots and/or one regular ME item cell
        // # zh_CN 可用材料槽，或搭配一张常规 ME 存储元件
        // #tr gtnr.nei.orbital.saved
        // # Shown from this module's saved bill
        // # zh_CN 按该模组封装时的实际清单显示
        // #tr gtnr.nei.orbital.return
        // # Clear material slots first; add a free ME cell if needed
        // # zh_CN 须先清空材料槽；材料过多时放入 ME 存储元件
        text(
            tr(unload ? "gtnr.nei.orbital.return" : saved ? "gtnr.nei.orbital.saved" : "gtnr.nei.orbital.cell"),
            8,
            h - 16,
            150,
            NOTE);
        GL11.glColor4f(1, 1, 1, 1);
    }

    private static void slider(int y, String name, int value, int limit) {
        text(name + " " + value, 9, y + 3, 51, INK);
        if (limit > 1) {
            GTGuiTextures.BACKGROUND_TERMINAL.draw(TRACK_LEFT - 5, y + 4, TRACK_RIGHT - TRACK_LEFT + 10, 6);
            int center = TRACK_LEFT + (value - 1) * (TRACK_RIGHT - TRACK_LEFT) / (limit - 1);
            Gui.drawRect(TRACK_LEFT - 2, y + 6, center, y + 8, 0xff5cdad5);
            GL11.glColor4f(1, 1, 1, 1);
            GTGuiTextures.BUTTON_STANDARD.draw(center - 5, y, 10, 14);
        } else {
            // #tr gtnr.nei.orbital.fixed
            // # Fixed
            // # zh_CN 不可调整
            text(tr("gtnr.nei.orbital.fixed"), TRACK_LEFT, y + 3, 75, NOTE);
        }
    }

    private static void text(String line, int x, int y, int width, int color) {
        var font = Minecraft.getMinecraft().fontRenderer;
        float scale = Math.max(.75f, Math.min(1f, width / (float) Math.max(1, font.getStringWidth(line))));
        if (font.getStringWidth(line) * scale > width)
            line = font.trimStringToWidth(line, (int) (width / scale) - font.getStringWidth("…")) + "…";
        GuiDraw.drawText(line, x, y, scale, color, false);
        GL11.glColor4f(1, 1, 1, 1);
    }

    private static String tr(String key, Object... args) {
        return StatCollector.translateToLocalFormatted(key, args);
    }
}
