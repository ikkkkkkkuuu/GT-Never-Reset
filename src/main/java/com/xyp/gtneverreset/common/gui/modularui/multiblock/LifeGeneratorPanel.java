package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import java.awt.Rectangle;

import org.jetbrains.annotations.NotNull;

import com.cleanroommc.modularui.animation.Animator;
import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.drawable.IKey;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.network.NetworkUtils;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.utils.Interpolation;
import com.cleanroommc.modularui.widget.Widget;

public final class LifeGeneratorPanel extends Widget<LifeGeneratorPanel> implements Interactable {

    private static final float MIN_ZOOM = 0.65f;
    private static final float MAX_ZOOM = 1.50f;
    private static final float ZOOM_STEP = 1.15f;
    private static final int EDGE_MARGIN = 4;
    private static final int COVER_GUTTER = 20;
    private static final int MIN_TITLE_HEIGHT = 16;

    private final ModularPanel panel;
    private final IWidget title;
    private final int rightGutter;
    private final Rectangle recipeExclusion = new Rectangle();
    private final Animator zoomAnimation = new Animator().duration(160)
        .curve(Interpolation.QUAD_OUT)
        .onUpdate(this::applyZoom);

    private int screenWidth;
    private int screenHeight;
    private int windowWidth;
    private int windowHeight;
    private int titleHeight;
    private float zoom = 1;
    private float preferredZoom = 1;
    private float targetZoom = 1;
    private float maxZoom = MAX_ZOOM;
    private float x;
    private float y;
    private boolean moved;
    private boolean dragging;
    private int grabMouseX;
    private int grabMouseY;
    private float grabX;
    private float grabY;
    private int anchorX;
    private int anchorY;
    private float localAnchorX;
    private float localAnchorY;

    public static void attach(ModularPanel panel, int rightGutter) {
        if (!NetworkUtils.isClient() || panel.getChildren()
            .isEmpty()) return;
        var handle = new LifeGeneratorPanel(
            panel,
            panel.getChildren()
                .get(0),
            rightGutter);
        panel.child(handle);
        panel.transform((widget, stack) -> {
            handle.refreshLayout();
            stack.translate(handle.x - widget.getArea().rx, handle.y - widget.getArea().ry);
            stack.scale(handle.zoom, handle.zoom);
        });
    }

    private LifeGeneratorPanel(ModularPanel panel, IWidget title, int rightGutter) {
        this.panel = panel;
        this.title = title;
        this.rightGutter = rightGutter;
        name("lifeWindowHandle").relative(title)
            .full()
            .background(IDrawable.EMPTY)
            // #tr gtnr.gui.life_generator.move_window
            // # Drag the title to move the window
            // # zh_CN 拖动标题栏移动窗口
            // #tr gtnr.gui.life_generator.zoom_window
            // # Ctrl + wheel on the title resizes the window. Middle-click resets it.
            // # zh_CN 在标题栏按住 Ctrl 滚轮缩放窗口，中键复位。
            .tooltipBuilder(
                t -> t.addLine(IKey.lang("gtnr.gui.life_generator.move_window"))
                    .addLine(IKey.lang("gtnr.gui.life_generator.zoom_window")));
    }

    @Override
    public void onInit() {
        super.onInit();
        getContext().getRecipeViewerSettings()
            .removeExclusionArea(panel);
        getContext().getRecipeViewerSettings()
            .addExclusionArea(recipeExclusion);
    }

    @Override
    public void dispose() {
        zoomAnimation.stop(true);
        getContext().getRecipeViewerSettings()
            .removeExclusionArea(recipeExclusion);
        super.dispose();
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        refreshLayout();
    }

    @Override
    public @NotNull Result onMousePressed(int button) {
        refreshLayout();
        if (button == 2) {
            resetView();
            return Result.SUCCESS;
        }
        if (button != 0) return Result.IGNORE;
        zoomAnimation.stop(true);
        targetZoom = preferredZoom = zoom;
        dragging = true;
        grabMouseX = getContext().getAbsMouseX();
        grabMouseY = getContext().getAbsMouseY();
        grabX = x;
        grabY = y;
        return Result.SUCCESS;
    }

    @Override
    public void onMouseDrag(int button, long timeSinceClick) {
        if (button != 0 || !dragging) return;
        moved = true;
        x = grabX + getContext().getAbsMouseX() - grabMouseX;
        y = grabY + getContext().getAbsMouseY() - grabMouseY;
        clampPosition();
    }

    @Override
    public boolean onMouseRelease(int button) {
        if (button != 0 || !dragging) return false;
        dragging = false;
        return true;
    }

    @Override
    public boolean onMouseScroll(UpOrDown direction, int amount) {
        if (!Interactable.hasControlDown()) return false;
        zoomBy(
            direction.modifier > 0 ? ZOOM_STEP : 1 / ZOOM_STEP,
            getContext().getAbsMouseX(),
            getContext().getAbsMouseY());
        return true;
    }

    public boolean zoomBy(float multiplier, int mouseX, int mouseY) {
        if (multiplier <= 0 || !Float.isFinite(multiplier)) return false;
        refreshLayout();
        float next = clampZoom(targetZoom * multiplier);
        if (next == targetZoom) return false;
        zoomAnimation.stop(true);
        dragging = false;
        moved = true;
        anchorX = mouseX;
        anchorY = mouseY;
        localAnchorX = (mouseX - x) / zoom;
        localAnchorY = (mouseY - y) / zoom;
        targetZoom = preferredZoom = next;
        zoomAnimation.bounds(zoom, next)
            .animate();
        return true;
    }

    public float getZoom() {
        refreshLayout();
        return zoom;
    }

    public float getTargetZoom() {
        refreshLayout();
        return targetZoom;
    }

    public float getVisualX() {
        refreshLayout();
        return x;
    }

    public float getVisualY() {
        refreshLayout();
        return y;
    }

    public int getWindowWidth() {
        return panel.getArea().width + rightGutter;
    }

    public int getWindowHeight() {
        return panel.getArea().height;
    }

    private void applyZoom(double value) {
        zoom = (float) value;
        x = anchorX - localAnchorX * zoom;
        y = anchorY - localAnchorY * zoom;
        clampPosition();
    }

    private void resetView() {
        zoomAnimation.stop(true);
        moved = false;
        dragging = false;
        preferredZoom = 1;
        zoom = targetZoom = clampZoom(preferredZoom);
        centerWindow();
        clampPosition();
    }

    private void refreshLayout() {
        var screen = panel.getScreen()
            .getScreenArea();
        int width = getWindowWidth();
        int height = getWindowHeight();
        int titleDepth = Math.max(MIN_TITLE_HEIGHT, title.getArea().height);
        if (width <= rightGutter || height <= 0 || screen.width <= 0 || screen.height <= 0) return;
        if (width == windowWidth && height == windowHeight
            && titleDepth == titleHeight
            && screen.width == screenWidth
            && screen.height == screenHeight) return;
        zoomAnimation.stop(true);
        windowWidth = width;
        windowHeight = height;
        titleHeight = titleDepth;
        screenWidth = screen.width;
        screenHeight = screen.height;
        maxZoom = Math.min(
            MAX_ZOOM,
            Math.min(
                Math.max(1, screenWidth - EDGE_MARGIN * 2) / (float) (windowWidth + COVER_GUTTER),
                Math.max(1, screenHeight - EDGE_MARGIN * 2) / (float) (windowHeight + titleHeight)));
        targetZoom = zoom = clampZoom(preferredZoom);
        if (!moved) centerWindow();
        clampPosition();
    }

    private float clampZoom(float value) {
        return Math.clamp(value, Math.min(MIN_ZOOM, maxZoom), maxZoom);
    }

    private void centerWindow() {
        x = (screenWidth - (windowWidth - COVER_GUTTER) * zoom) / 2;
        y = (screenHeight - (windowHeight - titleHeight) * zoom) / 2;
    }

    private void clampPosition() {
        float left = EDGE_MARGIN + COVER_GUTTER * zoom;
        float top = EDGE_MARGIN + titleHeight * zoom;
        x = Math.max(left, Math.min(x, screenWidth - EDGE_MARGIN - windowWidth * zoom));
        y = Math.max(top, Math.min(y, screenHeight - EDGE_MARGIN - windowHeight * zoom));
        int boundX = (int) Math.floor(x - COVER_GUTTER * zoom);
        int boundY = (int) Math.floor(y - titleHeight * zoom);
        int boundRight = (int) Math.ceil(x + windowWidth * zoom);
        int boundBottom = (int) Math.ceil(y + windowHeight * zoom);
        recipeExclusion.setBounds(boundX, boundY, boundRight - boundX, boundBottom - boundY);
    }
}
