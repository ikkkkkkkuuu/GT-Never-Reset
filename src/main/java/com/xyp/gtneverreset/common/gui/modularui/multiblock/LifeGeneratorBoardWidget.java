package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import java.util.function.Supplier;

import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.IIcon;

import com.cleanroommc.modularui.drawable.BufferBuilder;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.GlStateManager;
import com.cleanroommc.modularui.utils.Platform;
import com.cleanroommc.modularui.widget.Widget;
import com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorFrame;
import com.xyp.gtneverreset.compat.botania.LifeGeneratorFlowers;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public final class LifeGeneratorBoardWidget extends Widget<LifeGeneratorBoardWidget> {

    private static final int SIZE = LifeGeneratorFrame.SIZE;
    private static final int CENTER = SIZE / 2;
    private static final int INSET = 4;

    private static final int SETTLEMENT = 0x32AC741D;
    private static final int GRID_SHADOW = 0x60353A4C;
    private static final int GRID_LIGHT = 0x50FFFFFF;
    private static final int MAJOR_GRID_SHADOW = 0x80434A5F;
    private static final int OBSTACLE = 0xFF576070;
    private static final int OBSTACLE_MARK = 0xFFCBD2E0;
    private static final int CONTROLLER = 0xFF8E5A20;

    private final Supplier<LifeGeneratorFrame> frame;
    private int displayedGeneration = -1;
    private int displayedCellCount;

    public LifeGeneratorBoardWidget(Supplier<LifeGeneratorFrame> frame) {
        this.frame = frame;
        disableThemeBackground(true);
    }

    public int getDisplayedGeneration() {
        return displayedGeneration;
    }

    public int getDisplayedCellCount() {
        return displayedCellCount;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> theme) {
        int extent = Math.min(getArea().width, getArea().height) - 2 * INSET;
        if (extent <= 0) return;
        float left = (getArea().width - extent) / 2f;
        float top = (getArea().height - extent) / 2f;
        float step = (float) extent / SIZE;
        LifeGeneratorFrame current = frame.get();
        displayedGeneration = current.generation();
        displayedCellCount = 0;
        IIcon cellIcon = LifeGeneratorFlowers.cellIcon();
        byte[] cells = current.cells();

        Platform.setupDrawColor();
        try {
            Platform.startDrawing(Platform.DrawMode.QUADS, Platform.VertexFormat.POS_COLOR, buffer -> {
                drawGrid(buffer, left, top, extent, step);
                drawCells(buffer, left, top, step, cells, cellIcon == null);
            });
        } finally {
            Platform.endDrawColor();
        }
        if (cellIcon != null) drawCellSprites(left, top, step, cells, cellIcon);
    }

    @SideOnly(Side.CLIENT)
    private static void drawGrid(BufferBuilder buffer, float left, float top, int extent, float step) {
        float ring = (CENTER - 1) * step;
        rect(buffer, left + ring, top + ring, step * 3, step * 3, SETTLEMENT);
        for (int i = 0; i <= SIZE; i++) {
            float offset = i * step;
            boolean major = i % 5 == 0;
            float thickness = major ? 0.42f : 0.32f;
            int shadow = major ? MAJOR_GRID_SHADOW : GRID_SHADOW;
            rect(buffer, left + offset - thickness, top, thickness, extent, shadow);
            rect(buffer, left, top + offset - thickness, extent, thickness, shadow);
            rect(buffer, left + offset, top, thickness, extent, GRID_LIGHT);
            rect(buffer, left, top + offset, extent, thickness, GRID_LIGHT);
        }
    }

    @SideOnly(Side.CLIENT)
    private static void drawCells(BufferBuilder buffer, float left, float top, float step, byte[] cells,
        boolean fallback) {
        for (int cell = 0; cell < cells.length; cell++) {
            int x = cell % SIZE;
            int z = cell / SIZE;
            if ((x == CENTER && z == CENTER) || cells[cell] == 0) continue;
            float centerX = left + (x + 0.5f) * step;
            float centerZ = top + (z + 0.5f) * step;
            float dot = step * 0.64f;
            if (cells[cell] < 0) {
                square(buffer, centerX, centerZ, dot, OBSTACLE);
                rect(buffer, centerX - dot * 0.35f, centerZ - 0.2f, dot * 0.7f, 0.4f, OBSTACLE_MARK);
            } else if (fallback) {
                int age = cells[cell] - 1;
                int lightness = age / 2;
                int color = 0xFF43B89F + (lightness << 16) + (lightness << 8) + age / 3;
                square(buffer, centerX, centerZ, dot, color);
            }
        }
        float markX = left + (CENTER + 0.14f) * step;
        float markZ = top + (CENTER + 0.14f) * step;
        float size = step * 0.72f;
        float border = step * 0.16f;
        rect(buffer, markX, markZ, size, border, CONTROLLER);
        rect(buffer, markX, markZ + size - border, size, border, CONTROLLER);
        rect(buffer, markX, markZ + border, border, size - 2 * border, CONTROLLER);
        rect(buffer, markX + size - border, markZ + border, border, size - 2 * border, CONTROLLER);
    }

    @SideOnly(Side.CLIENT)
    private void drawCellSprites(float left, float top, float step, byte[] cells, IIcon icon) {
        if (displayedGeneration < 0) return;
        Platform.setupDrawTex(TextureMap.locationBlocksTexture);
        GlStateManager.color(1f, 1f, 1f, 1f);
        float spriteSize = step * 0.93f;
        float inset = (step - spriteSize) * 0.5f;
        float minU = icon.getMinU();
        float minV = icon.getMinV();
        float maxU = icon.getMaxU();
        float maxV = icon.getMaxV();
        Platform.startDrawing(Platform.DrawMode.QUADS, Platform.VertexFormat.POS_TEX, buffer -> {
            for (int cell = 0; cell < cells.length; cell++) {
                if (cells[cell] <= 0) continue;
                float x = left + cell % SIZE * step + inset;
                float y = top + cell / SIZE * step + inset;
                GuiDraw.drawTexture(buffer, x, y, x + spriteSize, y + spriteSize, minU, minV, maxU, maxV, 0);
                displayedCellCount++;
            }
        });
    }

    @SideOnly(Side.CLIENT)
    private static void square(BufferBuilder buffer, float centerX, float centerY, float size, int color) {
        rect(buffer, centerX - size * 0.5f, centerY - size * 0.5f, size, size, color);
    }

    @SideOnly(Side.CLIENT)
    private static void rect(BufferBuilder buffer, float x, float y, float width, float height, int color) {
        GuiDraw.drawRectRaw(buffer, x, y, x + width, y + height, color);
    }
}
