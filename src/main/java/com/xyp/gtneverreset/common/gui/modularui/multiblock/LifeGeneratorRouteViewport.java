package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import org.jetbrains.annotations.NotNull;

import com.cleanroommc.modularui.animation.Animator;
import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.drawable.IDrawable;
import com.cleanroommc.modularui.api.layout.IViewport;
import com.cleanroommc.modularui.api.layout.IViewportStack;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.Stencil;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.utils.Interpolation;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.cleanroommc.modularui.widget.ScrollWidget;
import com.cleanroommc.modularui.widget.scroll.HorizontalScrollData;
import com.cleanroommc.modularui.widget.scroll.VerticalScrollData;
import com.cleanroommc.modularui.widget.sizer.Area;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public final class LifeGeneratorRouteViewport extends ScrollWidget<LifeGeneratorRouteViewport> {

    private static final int GUTTER = 6;
    private static final float MIN_ZOOM = 0.65f;
    private static final float MAX_ZOOM = 2f;
    private static final double WHEEL_ZOOM = 1.2;

    private final int contentWidth;
    private final int width;
    private final int height;
    private final HorizontalScrollData horizontal = new HorizontalScrollData(false, GUTTER);
    private final VerticalScrollData vertical;
    private final Area contentClip = new Area();
    private final Canvas canvas;
    private final Animator zoomAnimation = new Animator().duration(160)
        .curve(Interpolation.QUAD_OUT)
        .onUpdate(this::applyZoom);
    private float zoom = 1f;
    private float targetZoom = 1f;
    private float anchorX;
    private float anchorY;
    private float anchorContentX;
    private float anchorContentY;
    private int dragX;
    private int dragY;
    private int startScrollX;
    private int startScrollY;
    private boolean panning;

    public LifeGeneratorRouteViewport(LifeGeneratorLineageWidget route, int contentWidth, int width, int height) {
        this(route, contentWidth, width, height, new VerticalScrollData(false, GUTTER));
    }

    private LifeGeneratorRouteViewport(LifeGeneratorLineageWidget route, int contentWidth, int width, int height,
        VerticalScrollData vertical) {
        super(vertical);
        this.contentWidth = contentWidth;
        this.width = width;
        this.height = height;
        this.vertical = vertical;
        getScrollArea().setScrollDataX(horizontal);
        size(width, height).showScrollShadows(false)
            .background(IDrawable.EMPTY);
        route.pos(0, 0)
            .size(contentWidth, LifeGeneratorLineageWidget.CONTENT_HEIGHT);
        canvas = new Canvas();
        canvas.pos(0, 0)
            .size(contentWidth, LifeGeneratorLineageWidget.CONTENT_HEIGHT)
            .background(IDrawable.EMPTY)
            .child(route);
        child(canvas);
        updateCanvasBounds();
    }

    public float getZoom() {
        return zoom;
    }

    public float getTargetZoom() {
        return targetZoom;
    }

    public void zoomBy(float factor, float mouseX, float mouseY) {
        if (!Float.isFinite(factor) || factor <= 0) return;
        float nextZoom = Math.max(MIN_ZOOM, Math.min(MAX_ZOOM, targetZoom * factor));
        if (nextZoom == targetZoom) return;
        stopZoom();
        anchorX = mouseX;
        anchorY = mouseY;
        anchorContentX = (horizontal.getScroll() + anchorX - contentOffsetX()) / zoom;
        anchorContentY = (vertical.getScroll() + anchorY) / zoom;
        targetZoom = nextZoom;
        zoomAnimation.bounds(zoom, targetZoom)
            .animate();
    }

    public void resetView() {
        stopZoom();
        zoom = targetZoom = 1f;
        panning = false;
        updateCanvasBounds();
        horizontal.scrollTo(getScrollArea(), 0);
        vertical.scrollTo(getScrollArea(), 0);
    }

    @Override
    public @NotNull Result onMousePressed(int button) {
        if (button == 2) {
            resetView();
            return Result.SUCCESS;
        }
        if (button != 0) return Result.IGNORE;
        stopZoom();
        panning = false;
        Result result = super.onMousePressed(button);
        var area = getScrollArea();
        if (result != Result.IGNORE || !area.isScrollBarXActive() && !area.isScrollBarYActive()) return result;
        dragX = getContext().getMouseX();
        dragY = getContext().getMouseY();
        startScrollX = horizontal.getScroll();
        startScrollY = vertical.getScroll();
        panning = true;
        return Result.SUCCESS;
    }

    @Override
    public void onMouseDrag(int button, long timeSinceClick) {
        if (button != 0 || !panning) {
            super.onMouseDrag(button, timeSinceClick);
            return;
        }
        var area = getScrollArea();
        horizontal.scrollTo(area, startScrollX + dragX - getContext().getMouseX());
        vertical.scrollTo(area, startScrollY + dragY - getContext().getMouseY());
    }

    @Override
    public boolean onMouseRelease(int button) {
        if (button == 0) panning = false;
        return super.onMouseRelease(button);
    }

    @Override
    public boolean onMouseScroll(UpOrDown direction, int amount) {
        if (Interactable.hasControlDown()) {
            zoomBy(
                (float) Math.pow(WHEEL_ZOOM, direction.modifier),
                getContext().getMouseX(),
                getContext().getMouseY());
            return true;
        }
        stopZoom();
        var area = getScrollArea();
        var scroll = area.isScrollBarXActive() && (Interactable.hasShiftDown() || !area.isScrollBarYActive())
            ? horizontal
            : vertical;
        if (!scroll.isScrollBarActive(area)) return false;
        int previous = scroll.getScroll();
        scroll.scrollBy(area, -direction.modifier * scroll.getScrollSpeed());
        return scroll.getScroll() != previous || scroll.isCancelScrollEdge();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void preDraw(ModularGuiContext context, boolean transformed) {
        if (!transformed) {
            var area = getScrollArea();
            contentClip.setSize(horizontal.getFullVisibleSize(area), vertical.getFullVisibleSize(area));
            Stencil.applyAtZero(contentClip, context);
        }
    }

    @Override
    public void dispose() {
        stopZoom();
        super.dispose();
    }

    private void stopZoom() {
        zoomAnimation.stop(true);
        targetZoom = zoom;
    }

    private void applyZoom(double value) {
        zoom = (float) value;
        updateCanvasBounds();
        var area = getScrollArea();
        horizontal.scrollTo(area, Math.round(contentOffsetX() + anchorContentX * zoom - anchorX));
        vertical.scrollTo(area, Math.round(anchorContentY * zoom - anchorY));
    }

    private void updateCanvasBounds() {
        int canvasWidth = Math.max(width - GUTTER, (int) Math.ceil(contentWidth * zoom));
        int canvasHeight = Math.max(height, (int) Math.ceil(LifeGeneratorLineageWidget.CONTENT_HEIGHT * zoom));
        canvas.size(canvasWidth, canvasHeight);
        canvas.getArea()
            .setSize(canvasWidth, canvasHeight);
        horizontal.setScrollSize(canvasWidth);
        vertical.setScrollSize(canvasHeight);
        scheduleResize();
        canvas.scheduleResize();
    }

    private float contentOffsetX() {
        float visible = horizontal.getFullVisibleSize(getScrollArea());
        return Math.max(0f, visible - contentWidth * zoom) / 2f;
    }

    private final class Canvas extends ParentWidget<Canvas> implements IViewport {

        @Override
        public void transformChildren(IViewportStack stack) {
            stack.translate(contentOffsetX(), 0);
            stack.scale(zoom, zoom);
        }
    }
}
