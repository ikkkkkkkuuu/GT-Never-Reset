package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import com.cleanroommc.modularui.drawable.ColorType;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.theme.WidgetTheme;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.modularui2.GTGuiTextures;

final class BreedingRouteArrowTexture extends UITexture {

    private final boolean arrowHead;

    BreedingRouteArrowTexture(boolean full, int color) {
        this(full, color, true);
    }

    BreedingRouteArrowTexture(boolean full, int color, boolean arrowHead) {
        super(
            GTGuiTextures.PROGRESSBAR_ARROW_STANDARD.getLocation(),
            0,
            full ? 0.5F : 0,
            1,
            full ? 1 : 0.5F,
            ColorType.DEFAULT,
            false,
            color);
        this.arrowHead = arrowHead;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void draw(float x, float y, float width, float height) {
        drawArrow(x, y, width, height, 0, width, 0, 1);
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void drawSubArea(float x, float y, float width, float height, float uStart, float vStart, float uEnd,
        float vEnd, WidgetTheme theme) {
        if (uEnd <= uStart) return;
        applyColor(ColorType.DEFAULT.getColor(theme));
        float fullWidth = width / (uEnd - uStart);
        drawArrow(x, y, fullWidth, height, uStart * fullWidth, uEnd * fullWidth, vStart, vEnd);
    }

    @SideOnly(Side.CLIENT)
    private void drawArrow(float x, float y, float width, float height, float from, float to, float vStart,
        float vEnd) {
        if (!arrowHead) {
            drawSlice(x, y, height, from, to, 0, width, 0.05F, 0.5F, vStart, vEnd);
            return;
        }
        // Preserve the cap and arrowhead; only the straight shaft grows with the connection.
        drawSlice(x, y, height, from, to, 0, 1, 0, 0.05F, vStart, vEnd);
        drawSlice(x, y, height, from, to, 1, width - 10, 0.05F, 0.5F, vStart, vEnd);
        drawSlice(x, y, height, from, to, width - 10, width, 0.5F, 1, vStart, vEnd);
    }

    @SideOnly(Side.CLIENT)
    private void drawSlice(float x, float y, float height, float from, float to, float start, float end,
        float sourceStart, float sourceEnd, float vStart, float vEnd) {
        float left = Math.max(from, start), right = Math.min(to, end);
        if (right <= left || end <= start) return;
        float first = sourceStart + (sourceEnd - sourceStart) * (left - start) / (end - start);
        float last = sourceStart + (sourceEnd - sourceStart) * (right - start) / (end - start);
        GuiDraw.drawTexture(
            location,
            x + left - from,
            y,
            x + right - from,
            y + height,
            lerpU(first),
            lerpV(vStart),
            lerpU(last),
            lerpV(vEnd),
            nonOpaque);
    }
}
