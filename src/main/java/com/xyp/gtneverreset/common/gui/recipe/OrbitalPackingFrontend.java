package com.xyp.gtneverreset.common.gui.recipe;

import java.awt.Point;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;

import org.lwjgl.opengl.GL11;

import com.cleanroommc.modularui.drawable.GuiDraw;
import com.xyp.gtneverreset.client.projector.ProjectorChannels;
import com.xyp.gtneverreset.common.machine.orbital.MachinePackage;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import goodgenerator.blocks.tileEntity.MTEComponentAssemblyLine;
import gregtech.api.GregTechAPI;
import gregtech.api.modularui2.GTGuiTextures;
import gregtech.api.recipe.RecipeMap;

@SideOnly(Side.CLIENT)
public final class OrbitalPackingFrontend {

    public static final int WIDTH = 166, MIN_HEIGHT = 162;
    public static final int MODULE_X = 12, MACHINE_X = 57, RESULT_X = 137, SLOT_Y = 23;
    private static final int STEP = 17, TRACK_LEFT = 12, TRACK_RIGHT = WIDTH - TRACK_LEFT;
    public static final int STRUCTURE_Y = 53, COUNT_Y = STRUCTURE_Y + STEP, CHANNEL_Y = COUNT_Y + STEP;
    private static final int COLUMNS = 3, BILL_TOP = 102;
    private static final int INK = 0xff23242b, NOTE = 0xff39445a;

    private OrbitalPackingFrontend() {}

    public static int materialX(int index) {
        return 8 + index % COLUMNS * 51;
    }

    public static int materialY(int index, int channels) {
        return BILL_TOP + channels * STEP + index / COLUMNS * 20;
    }

    public static int height(int types, int channels) {
        return MIN_HEIGHT + channels * STEP + Math.max(0, types - 1) / COLUMNS * 20;
    }

    public static int sliderAt(Point mouse, int rows) {
        if (mouse.x < TRACK_LEFT - 5 || mouse.x >= TRACK_RIGHT + 5 || mouse.y < STRUCTURE_Y) return -1;
        int dy = mouse.y - STRUCTURE_Y;
        return dy / STEP < rows && dy % STEP < 14 ? dy / STEP : -1;
    }

    public static List<Slider> sliders(MachinePackage design, ItemStack machine, int setting, boolean locked) {
        List<Slider> rows = new ArrayList<>();
        // #tr gtnr.nei.orbital.setting
        // # Structure tier
        // # zh_CN 结构档位
        int tiers = design == null ? 1 : design.settingLimit();
        rows.add(new Slider(tr("gtnr.nei.orbital.setting"), null, setting, 1, tiers, locked || tiers <= 1));
        // #tr gtnr.nei.orbital.count
        // # Machines
        // # zh_CN 主机台数
        int maxCount = Math.min(64, machine.getMaxStackSize());
        rows.add(
            new Slider(
                tr("gtnr.nei.orbital.count"),
                null,
                machine.stackSize,
                1,
                maxCount,
                locked || design == null || maxCount <= 1));
        if (design != null) for (String key : design.channelNames()) {
            rows.add(
                new Slider(
                    channelLabel(key, design.machineId(), design.channelRating(key)),
                    key,
                    design.channelValues()
                        .getOrDefault(key, 0),
                    design.channelMinimum(key),
                    design.channelLimit(key),
                    locked));
        }
        return rows;
    }

    public static String channelLabel(String key) {
        return switch (key) {
            // #tr gtnr.orbital.parameter.sawblade
            // # Sawblade
            // # zh_CN 切割锯片
            case "sawblade" -> StatCollector.translateToLocal("gtnr.orbital.parameter.sawblade");
            // #tr gtnr.orbital.parameter.electromagnet
            // # Electromagnet
            // # zh_CN 电磁铁
            case "electromagnet" -> StatCollector.translateToLocal("gtnr.orbital.parameter.electromagnet");
            // #tr gtnr.orbital.parameter.laser_source
            // # Laser voltage
            // # zh_CN 激光源电压
            case "laser_source" -> StatCollector.translateToLocal("gtnr.orbital.parameter.laser_source");
            // #tr gtnr.orbital.parameter.laser_power
            // # Laser amperage
            // # zh_CN 激光源电流
            case "laser_power" -> StatCollector.translateToLocal("gtnr.orbital.parameter.laser_power");
            // #tr gtnr.orbital.parameter.unit_casing
            // # Precision casing
            // # zh_CN 精密单元机壳
            case "unit_casing" -> StatCollector.translateToLocal("gtnr.orbital.parameter.unit_casing");
            // #tr gtnr.orbital.parameter.glass
            // # Glass
            // # zh_CN 玻璃
            case "glass" -> StatCollector.translateToLocal("gtnr.orbital.parameter.glass");
            // #tr gtnr.orbital.parameter.component_casing
            // # Component casing
            // # zh_CN 部件机壳
            case "component_casing" -> StatCollector.translateToLocal("gtnr.orbital.parameter.component_casing");
            // #tr gtnr.orbital.parameter.coil
            // # Heating coil
            // # zh_CN 加热线圈
            case "coil" -> StatCollector.translateToLocal("gtnr.orbital.parameter.coil");
            // #tr gtnr.orbital.parameter.casing
            // # Outer casing
            // # zh_CN 外层机壳
            case "casing" -> StatCollector.translateToLocal("gtnr.orbital.parameter.casing");
            // #tr gtnr.orbital.parameter.machine_casing
            // # Machine casing
            // # zh_CN 机械方块
            case "machine_casing" -> StatCollector.translateToLocal("gtnr.orbital.parameter.machine_casing");
            // #tr gtnr.orbital.parameter.pipe
            // # Pipe casing
            // # zh_CN 管道方块
            case "pipe" -> StatCollector.translateToLocal("gtnr.orbital.parameter.pipe");
            // #tr gtnr.orbital.parameter.height
            // # Height
            // # zh_CN 结构高度
            case "height" -> StatCollector.translateToLocal("gtnr.orbital.parameter.height");
            // #tr gtnr.orbital.parameter.length
            // # Length
            // # zh_CN 结构长度
            case "length" -> StatCollector.translateToLocal("gtnr.orbital.parameter.length");
            // #tr gtnr.orbital.parameter.gtnr.rings
            // # Rings
            // # zh_CN 环数
            case "gtnr.rings" -> StatCollector.translateToLocal("gtnr.orbital.parameter.gtnr.rings");
            // #tr gtnr.orbital.parameter.manipulator
            // # Manipulator
            // # zh_CN 操纵器
            case "manipulator" -> StatCollector.translateToLocal("gtnr.orbital.parameter.manipulator");
            // #tr gtnr.orbital.parameter.shielding
            // # Shielding
            // # zh_CN 屏蔽层
            case "shielding" -> StatCollector.translateToLocal("gtnr.orbital.parameter.shielding");
            // #tr gtnr.orbital.parameter.field_restriction_coil
            // # Field restriction coil
            // # zh_CN 力场约束线圈
            case "field_restriction_coil" -> StatCollector
                .translateToLocal("gtnr.orbital.parameter.field_restriction_coil");
            default -> ProjectorChannels.title(key);
        };
    }

    public static String channelLabel(String key, int machineId, String rating) {
        String title = channelLabel(key, machineId);
        return rating.isEmpty() ? title : title + " · " + rating;
    }

    private static String channelLabel(String key, int machineId) {
        if ("glass".equals(key) && GregTechAPI.METATILEENTITIES[machineId] instanceof MTEComponentAssemblyLine) {
            // #tr gtnr.orbital.parameter.component_glass
            // # Glass (UV or higher)
            // # zh_CN 玻璃（至少 UV）
            return StatCollector.translateToLocal("gtnr.orbital.parameter.component_glass");
        }
        return channelLabel(key);
    }

    public static String mapName(RecipeMap<?> map) {
        return StatCollector.translateToLocal(map.getDefaultRecipeCategory().unlocalizedName);
    }

    public static void draw(ItemStack machine, List<Slider> sliders, List<String> amounts, long blocks,
        List<RecipeMap<?>> maps, boolean unload, boolean saved, int firstMap) {
        GL11.glDisable(GL11.GL_LIGHTING);
        GL11.glColor4f(1, 1, 1, 1);
        int types = amounts.size();
        int channels = sliders.size() - 2;
        int h = height(types, channels);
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
        for (int i = 0; i < sliders.size(); i++) sliders.get(i)
            .draw(STRUCTURE_Y + i * STEP);
        // #tr gtnr.nei.orbital.blocks
        // # Blocks (%s total)
        // # zh_CN 结构材料（共 %s 个）
        // #tr gtnr.nei.orbital.refund
        // # Returned (%s total)
        // # zh_CN 返还材料（共 %s 个）
        text(
            tr(unload ? "gtnr.nei.orbital.refund" : "gtnr.nei.orbital.blocks", String.format("%,d", blocks)),
            10,
            BILL_TOP + channels * STEP - 13,
            146,
            INK);
        for (int i = 0; i < types; i++) {
            int y = materialY(i, channels);
            GTGuiTextures.SLOT_ITEM_STANDARD.draw(materialX(i) - 1, y - 1, 18, 18);
            String amount = amounts.get(i);
            int width = Minecraft.getMinecraft().fontRenderer.getStringWidth(amount);
            GuiDraw.drawText(amount, materialX(i) + 19, y + 5, Math.min(.9f, 31f / Math.max(1, width)), INK, false);
            GL11.glColor4f(1, 1, 1, 1);
        }
        if (types == 0) {
            // #tr gtnr.nei.orbital.none
            // # No structure blocks needed
            // # zh_CN 无需额外结构材料
            text(tr("gtnr.nei.orbital.none"), 11, materialY(0, channels) + 4, 145, NOTE);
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

    public record Slider(String name, String channel, int value, int min, int max, boolean locked) {

        // The stop immediately before a channel's first valid tier means "follow the projector".
        private int first() {
            return channel == null ? min : min - 1;
        }

        private int at(int stop) {
            return stop < min ? 0 : Math.min(stop, max);
        }

        public int drag(int x) {
            double fraction = (Math.max(TRACK_LEFT, Math.min(x, TRACK_RIGHT)) - TRACK_LEFT)
                / (double) (TRACK_RIGHT - TRACK_LEFT);
            return at(first() + (int) Math.round((max - first()) * fraction));
        }

        public int scroll(int direction) {
            int stop = Math.max(first(), value);
            if (direction > 0) return stop >= max ? value : at(stop + 1);
            return stop <= first() ? value : at(stop - 1);
        }

        public String caption() {
            // #tr gtnr.nei.orbital.unset
            // # Unset
            // # zh_CN 未设置
            String shown = value == 0 ? tr("gtnr.nei.orbital.unset") : Integer.toString(value);
            return name + "  " + (value > 0 && max > 1 && !locked ? shown + " / " + max : shown);
        }

        private void draw(int y) {
            GTGuiTextures.BACKGROUND_TERMINAL.draw(TRACK_LEFT - 5, y, TRACK_RIGHT - TRACK_LEFT + 10, 14);
            if (!locked) {
                double progress = (Math.max(first(), value) - first()) / (double) (max - first());
                int x = TRACK_LEFT + (int) Math.round(progress * (TRACK_RIGHT - TRACK_LEFT));
                Gui.drawRect(TRACK_LEFT - 3, y + 2, x, y + 12, 0xff195c65);
                GL11.glColor4f(1, 1, 1, 1);
                GTGuiTextures.BUTTON_STANDARD.draw(x - 4, y + 1, 8, 12);
            }
            var font = Minecraft.getMinecraft().fontRenderer;
            String title = caption();
            float scale = Math.min(1f, 131f / Math.max(1, font.getStringWidth(title)));
            int left = Math.round((WIDTH - font.getStringWidth(title) * scale) / 2f);
            GuiDraw.drawText(title, left, y + 3, scale, locked ? 0xffa5b5be : 0xfff0f6ff, true);
            GL11.glColor4f(1, 1, 1, 1);
        }
    }
}
