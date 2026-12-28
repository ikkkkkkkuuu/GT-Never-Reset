package com.xyp.gtneverreset.client.projector;

import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.Arrays;
import java.util.BitSet;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.item.ItemStack;
import net.minecraftforge.common.util.ForgeDirection;

import org.jetbrains.annotations.NotNull;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.GLU;

import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.widget.Widget;
import com.github.bsideup.jabel.Desugar;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.common.projector.ProjectorMachines;
import com.xyp.gtneverreset.common.projector.ProjectorOrientation;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorSimulation;
import com.xyp.gtneverreset.common.projector.ProjectorStructure;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.Choice;
import com.xyp.gtneverreset.config.ClientConfig;
import com.xyp.gtnrlib.client.fx.world.FxVoxelOutline;
import com.xyp.gtnrlib.gui.theme.AE2Theme;
import com.xyp.gtnrlib.gui.theme.AE2Theme.Variant;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

@SideOnly(Side.CLIENT)
public class ProjectorPreviewWidget extends Widget<ProjectorPreviewWidget> implements Interactable {

    public static final int ALL_LAYERS = Integer.MIN_VALUE;
    private static final float ISOMETRIC_PITCH = 30f, MIN_ZOOM = 1f, MAX_ZOOM = 2000f, ZOOM_STEP = 1.12f,
        FRAME_MARGIN = 1.12f, EYE_MARGIN = 16f;
    private static final long COMPILE_NANOS = 6_000_000L;
    private static final int BACKGROUND = 0xFF101016, DRAG_THRESHOLD = 3, MAX_MARKED = 4096, PLAIN_TEXT = 0xFFFFFFFF;
    private static final int DIMENSION_ALPHA = 200, X_COLOR = 0xE86464, Y_COLOR = 0x64C864, Z_COLOR = 0xE8C850;
    private static final double DIMENSION_GAP = 6, DIMENSION_OVERSHOOT = 3, DIMENSION_LABEL_GAP = 12;
    private static final int SELECTED = 0xFFD040, HOVERED = 0xFFFFFF, MARKED = 0x4080FF, OVERRIDDEN = 0x40E060;
    private static final int INPUT = 0x39E4DC, OUTPUT = 0xF39D45, POWER = 0xD294FF, SERVICE = 0xEC739B;

    private final Supplier<ProjectorStructure> source;
    private final ProjectorModelMesh mesh = ProjectorModelMesh.forPreview();
    private final FloatBuffer modelview = BufferUtils.createFloatBuffer(16),
        projection = BufferUtils.createFloatBuffer(16), point = BufferUtils.createFloatBuffer(3),
        labelView = BufferUtils.createFloatBuffer(16), labelLens = BufferUtils.createFloatBuffer(16);
    private final IntBuffer viewport = BufferUtils.createIntBuffer(16);
    private ProjectorStructure structure;
    private ProjectorStructure previousPreview;
    private boolean preparing;
    private Supplier<int[]> selection = () -> it.unimi.dsi.fastutil.ints.IntArrays.EMPTY_ARRAY;
    private IntConsumer onSelect = cell -> {};
    private BooleanSupplier showOutlines = () -> false;
    private ProjectorPlan plan = new ProjectorPlan();
    private MarkerInputs markerInputs;
    private final Map<Integer, float[]> slotLines = new HashMap<>();
    private int[] slotColors;
    private float[] changedLines = new float[0];
    private int axis = 1, layer = ALL_LAYERS, anchor = ALL_LAYERS, restoredLayer = ALL_LAYERS;
    private int[] worldBounds, canonicalBounds, sliceBounds, layerCoordinates;
    private int layerSign;
    private ProjectorEngineeringTab engineering;
    private final BitSet highlighted = new BitSet();
    private ItemStack focusedMaterial;
    private int dragAxis = -1, dragOrigin;
    private static final int HANDLE = 46, HANDLE_HEIGHT = 15;
    private Supplier<ExtendedFacing> facingSource = () -> null;
    private final FloatBuffer orientation = BufferUtils.createFloatBuffer(16);
    private ExtendedFacing facing;
    private int[] rotation = { 1, 0, 0, 0, 1, 0, 0, 0, 1 };
    private Supplier<String> hoverText = () -> "";
    private float yaw = 45f, homeYaw = 45f, pitch = ISOMETRIC_PITCH, zoom = 10f, centerX, centerY, centerZ;
    private int hovered = -1, lastX, lastY, travel, edge;
    private final float[] dimensionX = new float[3], dimensionY = new float[3];
    private final String[] dimensionText = new String[3];
    private final int[] dimensionColors = new int[3];
    private int dimensions;

    public ProjectorPreviewWidget(Supplier<ProjectorStructure> source) {
        this.source = source;
    }

    public ProjectorPreviewWidget hoverText(Supplier<String> hoverText) {
        this.hoverText = hoverText;
        return this;
    }

    public ProjectorPreviewWidget selection(Supplier<int[]> selection, IntConsumer onSelect) {
        this.selection = selection;
        this.onSelect = onSelect;
        return this;
    }

    public ProjectorPreviewWidget markers(BooleanSupplier showOutlines, ProjectorPlan plan) {
        this.showOutlines = showOutlines;
        this.plan = plan;
        return this;
    }

    public ProjectorPreviewWidget facing(Supplier<ExtendedFacing> facingSource) {
        this.facingSource = facingSource;
        return this;
    }

    public int hovered() {
        return hovered;
    }

    public int layer() {
        return layer;
    }

    public ProjectorPreviewWidget restoreLayer(int wanted) {
        restoredLayer = wanted;
        return this;
    }

    public void release() {
        mesh.release();
        highlighted.clear();
        focusedMaterial = null;
        structure = previousPreview = null;
        preparing = false;
        layerCoordinates = null;
        slotColors = null;
        markerInputs = null;
        slotLines.clear();
        changedLines = new float[0];
        hovered = -1;
        layer = anchor = ALL_LAYERS;
    }

    void engineering(ProjectorEngineeringTab tab, int initialAxis) {
        engineering = tab;
        axis = initialAxis;
    }

    int axis() {
        return axis;
    }

    void cycleAxis() {
        if (!GuiScreen.isShiftKeyDown()) {
            axis = (axis + 1) % 3;
            if (structure != null) indexLayers();
        }
        layer = anchor = ALL_LAYERS;
        if (structure != null) applyLayer();
    }

    String sliceLabel() {
        String prefix = "XYZ".charAt(axis) + " ";
        // #tr gtneverreset.projector.gui.all_layers
        // # All layers
        // # zh_CN 全部层
        if (layer == ALL_LAYERS || structure == null) return prefix + ProjectorEngineeringTab.tr("all_layers");
        int start = worldBounds[axis] - 1;
        if (anchor != layer) return prefix + (sliceBounds[axis] - start) + "–" + (sliceBounds[axis + 3] - start);
        // #tr gtneverreset.projector.gui.layer
        // # Layer %s
        // # zh_CN 第 %s 层
        return prefix + ProjectorEngineeringTab.tr("layer", layer - start);
    }

    void focus(int[] point) {
        if (structure == null) return;
        layer = anchor = ALL_LAYERS;
        applyLayer();
        centerX = point[0] + 0.5f;
        centerY = point[1] + 0.5f;
        centerZ = point[2] + 0.5f;
        zoom = Math.min(fittedZoom(), 8f);
    }

    public void stepLayer(int step) {
        if (structure == null || structure.isEmpty() || step == 0) return;
        if (layer == ALL_LAYERS) {
            layer = anchor = worldBounds[step > 0 ? axis : axis + 3];
        } else {
            layer += step;
            if (!GuiScreen.isCtrlKeyDown()) anchor = layer;
        }
        applyLayer();
    }

    public void resetCamera() {
        if (structure == null) return;
        recenter();
        yaw = homeYaw = frontYaw();
        pitch = ISOMETRIC_PITCH;
        zoom = fittedZoom();
    }

    private float frontYaw() {
        ForgeDirection front = facing.getDirection();
        return front.offsetY != 0 ? 45f
            : (float) Math.toDegrees(Math.atan2(front.offsetZ - front.offsetX, front.offsetX + front.offsetZ));
    }

    private int viewportHeight() {
        int reserved = engineering != null && engineering.siteActive() ? HANDLE_HEIGHT + 6 : 0;
        return Math.max(1, getArea().height - 2 * edge - reserved);
    }

    private float fittedZoom() {
        int[] bounds = worldBounds;
        double yawRadians = Math.toRadians(yaw), pitchRadians = Math.toRadians(pitch);
        double sinYaw = Math.sin(yawRadians), cosYaw = Math.cos(yawRadians), sinPitch = Math.sin(pitchRadians),
            cosPitch = Math.cos(pitchRadians);
        double across = 0, up = 0;
        for (int corner = 0; corner < 8; corner++) {
            double x = ((corner & 1) == 0 ? bounds[0] : bounds[3] + 1) - centerX;
            double y = ((corner & 2) == 0 ? bounds[1] : bounds[4] + 1) - centerY;
            double z = ((corner & 4) == 0 ? bounds[2] : bounds[5] + 1) - centerZ;
            across = Math.max(across, Math.abs(x * sinYaw - z * cosYaw));
            up = Math.max(up, Math.abs(-x * sinPitch * cosYaw + y * cosPitch - z * sinPitch * sinYaw));
        }
        float aspect = Math.max(1, getArea().width - 2 * edge) / (float) viewportHeight();
        return Math.max(MIN_ZOOM, (float) Math.max(up, across / aspect) * FRAME_MARGIN);
    }

    private float eyeDistance() {
        int[] bounds = worldBounds;
        return bounds[3] - bounds[0] + bounds[4] - bounds[1] + bounds[5] - bounds[2] + EYE_MARGIN;
    }

    private void recenter() {
        int[] bounds = worldBounds;
        centerX = (bounds[0] + bounds[3] + 1) / 2f;
        centerY = (bounds[1] + bounds[4] + 1) / 2f;
        centerZ = (bounds[2] + bounds[5] + 1) / 2f;
    }

    private int relativeX(int cell) {
        return mesh.x(cell) - structure.originX;
    }

    private int relativeY(int cell) {
        return mesh.y(cell) - structure.originY;
    }

    private int relativeZ(int cell) {
        return mesh.z(cell) - structure.originZ;
    }

    private boolean inSlice(int coordinate) {
        return layer == ALL_LAYERS || coordinate >= sliceBounds[axis] && coordinate <= sliceBounds[axis + 3];
    }

    private void orient(ExtendedFacing next) {
        facing = next;
        worldBounds = structure.worldBounds(next);
        canonicalBounds = next == structure.canonical ? worldBounds : structure.worldBounds(structure.canonical);
        indexLayers();
        rotation = ProjectorOrientation.matrix(structure.canonical, next);
        ProjectorRenderer.fillMatrix(orientation, rotation);
    }

    private void indexLayers() {
        // Turns and mirrors map a world axis to one signed local axis. Reuse that column of the structure.
        int[] unit = new int[3], local = new int[3];
        unit[axis] = 1;
        facing.getOffsetABC(unit, local);
        layerCoordinates = local[0] != 0 ? structure.a : local[1] != 0 ? structure.b : structure.c;
        layerSign = local[0] + local[1] + local[2];
    }

    boolean highlights(ItemStack stack) {
        return focusedMaterial != null && stack != null
            && focusedMaterial.isItemEqual(stack)
            && ItemStack.areItemStackTagsEqual(focusedMaterial, stack);
    }

    void focusMaterial(ItemStack stack) {
        focusedMaterial = highlights(stack) ? null : stack;
        highlighted.clear();
        if (structure == null) return;
        if (focusedMaterial != null) {
            for (int cell = 0; cell < structure.size; cell++) {
                if (highlights(structure.items[cell])) highlighted.set(cell);
            }
            layer = anchor = ALL_LAYERS;
        }
        applyLayer();
    }

    private void applyLayer() {
        hovered = -1;
        markerInputs = null;
        if (layer == ALL_LAYERS || Math.min(anchor, layer) < worldBounds[axis]
            || Math.max(anchor, layer) > worldBounds[axis + 3]) {
            layer = anchor = ALL_LAYERS;
            sliceBounds = worldBounds;
            if (focusedMaterial == null) {
                mesh.show(null);
                return;
            }
        } else {
            sliceBounds = worldBounds.clone();
            sliceBounds[axis] = Math.min(anchor, layer);
            sliceBounds[axis + 3] = Math.max(anchor, layer);
        }
        if (structure.size > ProjectorSimulation.MAX_BLOCKS) return;
        int first = layerSign > 0 ? sliceBounds[axis] : -sliceBounds[axis + 3];
        int last = layerSign > 0 ? sliceBounds[axis + 3] : -sliceBounds[axis];
        boolean[] shown = new boolean[structure.size];
        for (int cell = 0; cell < shown.length; cell++) {
            int coordinate = layerCoordinates[cell];
            shown[cell] = first <= coordinate && coordinate <= last
                && (focusedMaterial == null || highlighted.get(cell));
        }
        mesh.show(shown);
    }

    private boolean visible(int cell) {
        return mesh.view.shown == null || mesh.view.shown[cell];
    }

    @Override
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> widgetTheme) {
        Variant variant = AE2Theme.active(context);
        edge = variant == null ? 0 : AE2Theme.INSET_EDGE;
        dimensions = 0;
        if (variant == null) GuiDraw.drawRect(0, 0, getArea().width, getArea().height, BACKGROUND);
        else variant.inset.draw(0, 0, getArea().width, getArea().height);
        drawStructure(context);
        FontRenderer font = Minecraft.getMinecraft().fontRenderer;
        for (int i = 0; i < dimensions; i++) {
            int textWidth = font.getStringWidth(dimensionText[i]);
            int x = Math.round(dimensionX[i]) - textWidth / 2, y = Math.round(dimensionY[i]) - 4;
            boolean inside = x >= edge && y >= edge
                && x + textWidth <= getArea().width - edge
                && y + font.FONT_HEIGHT <= viewportHeight() + edge;
            if (inside) AE2Theme.text(dimensionText[i], x, y, 0xFF000000 | dimensionColors[i], variant == null);
        }
        if (engineering != null && engineering.siteActive()) {
            int left = (getArea().width - HANDLE * 3) / 2;
            for (int i = 0; i < 3; i++) {
                int x = left + i * HANDLE, y = getArea().height - HANDLE_HEIGHT - 5;
                int color = i == 0 ? X_COLOR : i == 1 ? Y_COLOR : Z_COLOR;
                GuiDraw.drawRect(x + 1, y, HANDLE - 2, HANDLE_HEIGHT, 0xEC1A202B);
                GuiDraw.drawRect(x + 1, y, HANDLE - 2, 2, 0xFF000000 | color);
                AE2Theme.text(
                    "<  " + "XYZ".charAt(i) + "  >",
                    x + 6,
                    y + 4,
                    i == dragAxis || i == handleAtCursor() ? 0xFFFFFFFF : 0xFF000000 | color,
                    false);
            }
        }
        String text = hoverText.get();
        if (!text.isEmpty()) AE2Theme.text(
            Minecraft.getMinecraft().fontRenderer.trimStringToWidth(text, getArea().width - 8),
            4,
            AE2Theme.INSET_TOP + 2,
            variant == null ? PLAIN_TEXT : variant.colors.text(),
            variant == null);
    }

    private void drawStructure(ModularGuiContext context) {
        long deadline = System.nanoTime() + COMPILE_NANOS;
        ProjectorStructure next = source.get();
        if (next != structure || preparing) {
            if (next == null) {
                release();
                return;
            }
            if (!preparing) {
                previousPreview = structure;
                structure = null;
                hovered = -1;
                preparing = true;
            }
            if (!mesh.preparePreview(next, deadline)) return;
            boolean sameMachine = previousPreview != null
                && previousPreview.settings.machine() == next.settings.machine();
            boolean changedArray = previousPreview instanceof ProjectorBatchPreview
                || next instanceof ProjectorBatchPreview;
            int[] previousBounds = worldBounds;
            previousPreview = null;
            preparing = false;
            structure = next;
            focusedMaterial = null;
            highlighted.clear();
            slotColors = new int[next.hatchSlots.size()];
            orient(wantedFacing());
            if (!sameMachine) {
                resetCamera();
                layer = anchor = restoredLayer;
                restoredLayer = ALL_LAYERS;
            } else if (changedArray || !Arrays.equals(previousBounds, worldBounds)) {
                recenter();
                zoom = fittedZoom();
            }
            applyLayer();
        }
        if (structure == null || structure.isEmpty() || structure.size > ProjectorSimulation.MAX_BLOCKS) return;
        ExtendedFacing wanted = wantedFacing();
        if (wanted != facing) {
            orient(wanted);
            recenter();
            applyLayer();
        }
        mesh.compile(Math.max(0L, deadline - System.nanoTime()));
        render(context);
    }

    private void render(ModularGuiContext context) {
        Minecraft mc = Minecraft.getMinecraft();
        ScaledResolution resolution = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        int scale = resolution.getScaleFactor();
        int width = getArea().width - 2 * edge, height = viewportHeight();
        int windowX = context.transformX(edge, edge) * scale;
        int windowTop = context.transformY(edge, edge) * scale;
        int windowWidth = Math.max(1, context.transformX(width + edge, edge) * scale - windowX);
        int windowY = mc.displayHeight - context.transformY(edge, height + edge) * scale;
        int windowHeight = Math.max(1, mc.displayHeight - windowY - windowTop);
        float aspect = width / (float) Math.max(1, height), depth = eyeDistance();
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glMatrixMode(GL11.GL_PROJECTION);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        GL11.glOrtho(-zoom * aspect, zoom * aspect, -zoom, zoom, 0.05, depth * 2);
        GL11.glMatrixMode(GL11.GL_MODELVIEW);
        GL11.glPushMatrix();
        GL11.glLoadIdentity();
        try {
            GL11.glViewport(windowX, windowY, windowWidth, windowHeight);
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(windowX, windowY, windowWidth, windowHeight);
            GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
            double yawRadians = Math.toRadians(yaw), pitchRadians = Math.toRadians(pitch);
            float eyeX = centerX + (float) (depth * Math.cos(pitchRadians) * Math.cos(yawRadians));
            float eyeY = centerY + (float) (depth * Math.sin(pitchRadians));
            float eyeZ = centerZ + (float) (depth * Math.cos(pitchRadians) * Math.sin(yawRadians));
            GLU.gluLookAt(eyeX, eyeY, eyeZ, centerX, centerY, centerZ, 0f, 1f, 0f);
            GL11.glPushMatrix();
            GL11.glTranslatef(0.5f, 0.5f, 0.5f);
            GL11.glMultMatrix(orientation);
            GL11.glTranslatef(-0.5f, -0.5f, -0.5f);
            captureMatrices(windowX, windowY, windowWidth, windowHeight);
            mc.entityRenderer.disableLightmap(0);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glEnable(GL11.GL_CULL_FACE);
            // A mirrored orientation reverses the winding of every face.
            GL11.glFrontFace(ProjectorOrientation.mirrors(rotation) ? GL11.GL_CW : GL11.GL_CCW);
            GL11.glEnable(GL11.GL_DEPTH_TEST);
            GL11.glDepthMask(true);
            GL11.glEnable(GL11.GL_TEXTURE_2D);
            GL11.glEnable(GL11.GL_ALPHA_TEST);
            GL11.glAlphaFunc(GL11.GL_GREATER, 0.1f);
            GL11.glEnable(GL11.GL_BLEND);
            GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
            GL11.glColor4f(1f, 1f, 1f, 1f);
            mc.getTextureManager()
                .bindTexture(TextureMap.locationBlocksTexture);
            GL11.glPushMatrix();
            GL11.glTranslatef(-structure.originX, -structure.originY, -structure.originZ);
            mesh.draw();
            GL11.glPopMatrix();
            boolean handle = engineering != null && engineering.siteActive() && handleAtCursor() >= 0;
            hovered = isHovering() && !handle && structure.size > 0 ? pick(context, scale) : -1;
            drawMarkers();
            GL11.glPopMatrix();
            if (structure instanceof ProjectorBatchPreview array && array.outlineOnly) {
                int[] bounds = sliceBounds;
                GL11.glDisable(GL11.GL_TEXTURE_2D);
                GL11.glDisable(GL11.GL_DEPTH_TEST);
                ProjectorRenderer
                    .drawBox(bounds[0], bounds[1], bounds[2], bounds[3] + 1, bounds[4] + 1, bounds[5] + 1, MARKED, 220);
            }
            if (engineering != null && engineering.active()) {
                GL11.glDisable(GL11.GL_TEXTURE_2D);
                GL11.glDisable(GL11.GL_DEPTH_TEST);
                engineering.draw(structure, axis, this::inSlice);
            }
            ProjectorRenderer.markProblems(structure, facing, axis, this::inSlice);
            drawDimensions(context, scale);
            GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
        } finally {
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPopMatrix();
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPopAttrib();
        }
    }

    private void captureMatrices(int x, int y, int width, int height) {
        modelview.clear();
        projection.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, modelview);
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, projection);
        viewport.clear();
        viewport.put(x)
            .put(y)
            .put(width)
            .put(height);
        viewport.flip();
    }

    private void drawDimensions(ModularGuiContext context, int scale) {
        int[] bounds = worldBounds;
        double minX = bounds[0], minY = bounds[1], minZ = bounds[2], maxX = bounds[3] + 1, maxY = bounds[4] + 1,
            maxZ = bounds[5] + 1;
        double homeRadians = Math.toRadians(homeYaw);
        int towardX = Math.cos(homeRadians) >= 0 ? 1 : -1, towardZ = Math.sin(homeRadians) >= 0 ? 1 : -1;
        double nearX = towardX > 0 ? maxX : minX, nearZ = towardZ > 0 ? maxZ : minZ, farZ = towardZ > 0 ? minZ : maxZ,
            floor = minY;
        double perPixel = 2 * zoom / viewportHeight();
        double gap = DIMENSION_GAP * perPixel, overshoot = DIMENSION_OVERSHOOT * perPixel,
            labelGap = DIMENSION_LABEL_GAP * perPixel;
        double lineX = nearX + towardX * gap, lineZ = nearZ + towardZ * gap;
        Tessellator tessellator = Tessellator.instance;
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        GL11.glEnable(GL11.GL_BLEND);
        GL11.glLineWidth(1.5f);
        tessellator.startDrawing(GL11.GL_LINES);
        tessellator.setColorRGBA_I(X_COLOR, DIMENSION_ALPHA);
        line(tessellator, minX, floor, lineZ, maxX, floor, lineZ);
        for (double x : new double[] { minX, maxX })
            line(tessellator, x, floor, nearZ, x, floor, lineZ + towardZ * overshoot);
        tessellator.setColorRGBA_I(Z_COLOR, DIMENSION_ALPHA);
        line(tessellator, lineX, floor, minZ, lineX, floor, maxZ);
        for (double z : new double[] { minZ, maxZ })
            line(tessellator, nearX, floor, z, lineX + towardX * overshoot, floor, z);
        tessellator.setColorRGBA_I(Y_COLOR, DIMENSION_ALPHA);
        line(tessellator, lineX, minY, farZ, lineX, maxY, farZ);
        for (double y : new double[] { minY, maxY })
            line(tessellator, nearX, y, farZ, lineX + towardX * overshoot, y, farZ);
        tessellator.draw();
        dimensions = 0;
        label(context, scale, (minX + maxX) / 2, floor, lineZ + towardZ * labelGap, maxX - minX, X_COLOR);
        label(context, scale, lineX + towardX * labelGap, floor, (minZ + maxZ) / 2, maxZ - minZ, Z_COLOR);
        label(context, scale, lineX + towardX * labelGap, (minY + maxY) / 2, farZ, maxY - minY, Y_COLOR);
    }

    private static void line(Tessellator tessellator, double x1, double y1, double z1, double x2, double y2,
        double z2) {
        tessellator.addVertex(x1, y1, z1);
        tessellator.addVertex(x2, y2, z2);
    }

    private void label(ModularGuiContext context, int scale, double x, double y, double z, double length, int color) {
        labelView.clear();
        labelLens.clear();
        GL11.glGetFloat(GL11.GL_MODELVIEW_MATRIX, labelView);
        GL11.glGetFloat(GL11.GL_PROJECTION_MATRIX, labelLens);
        point.clear();
        if (!GLU.gluProject((float) x, (float) y, (float) z, labelView, labelLens, viewport, point)) return;
        Minecraft mc = Minecraft.getMinecraft();
        float panelScale = Math.max(0.01F, getPanel().getScale());
        dimensionX[dimensions] = (point.get(0) / scale - context.transformX(0, 0)) / panelScale;
        dimensionY[dimensions] = ((mc.displayHeight - point.get(1)) / scale - context.transformY(0, 0)) / panelScale;
        dimensionColors[dimensions] = color;
        dimensionText[dimensions++] = Integer.toString((int) Math.round(length));
    }

    private void drawMarkers() {
        GL11.glDisable(GL11.GL_TEXTURE_2D);
        GL11.glDisable(GL11.GL_BLEND);
        GL11.glDepthMask(false);
        if (ClientConfig.projectorOutlinesThroughBlocks) GL11.glDisable(GL11.GL_DEPTH_TEST);
        else GL11.glEnable(GL11.GL_DEPTH_TEST);
        Tessellator tessellator = Tessellator.instance;
        GL11.glLineWidth(2f);
        if (showOutlines.getAsBoolean()) {
            updateMarkers();
            // The wider edit outline stays visible on both sides of the hatch's role color.
            if (changedLines.length > 0) {
                GL11.glLineWidth(4f);
                FxVoxelOutline.draw(tessellator, changedLines, OVERRIDDEN, 255);
                GL11.glLineWidth(2f);
            }
            slotLines.forEach((color, lines) -> FxVoxelOutline.draw(tessellator, lines, color, 255));
        }
        GL11.glDepthMask(true);
        GL11.glDisable(GL11.GL_DEPTH_TEST);
        tessellator.startDrawing(GL11.GL_LINES);
        for (int cell : selection.get()) {
            if (cell >= 0 && cell < structure.size && visible(cell)) box(tessellator, cell, SELECTED, 0.02);
        }
        if (ClientConfig.projectorShowController) {
            int controller = structure.indexOf(0, 0, 0);
            if (controller >= 0 && visible(controller)) box(tessellator, controller, 0x46EFF5, -0.015);
        }
        int budget = MAX_MARKED;
        for (int i = highlighted.nextSetBit(0); i >= 0 && budget-- > 0; i = highlighted.nextSetBit(i + 1)) {
            if (visible(i)) box(tessellator, i, SELECTED, -0.012);
        }
        if (hovered >= 0) box(tessellator, hovered, HOVERED, 0.0);
        tessellator.draw();
    }

    @Desugar
    private record MarkerInputs(boolean merge, int overrides, int cellChoices, int choices) {}

    private void updateMarkers() {
        boolean merge = ClientConfig.projectorMergeOutlines;
        MarkerInputs inputs = new MarkerInputs(
            merge,
            plan.overrides.hashCode(),
            plan.cellChoices.hashCode(),
            plan.choices.hashCode());
        if (inputs.equals(markerInputs)) return;
        markerInputs = inputs;
        ProjectorBatchPreview array = structure instanceof ProjectorBatchPreview batch ? batch : null;
        BitSet edited = editedCells(array == null ? structure : array.template);
        Map<Integer, LongOpenHashSet> groups = new HashMap<>();
        LongOpenHashSet changedCells = new LongOpenHashSet();
        int marked = 0;
        for (int cell = 0; cell < structure.size; cell++) {
            if (!visible(cell)) continue;
            boolean changed = edited.get(array == null ? cell : array.originals[cell])
                || array != null && structure.slots[cell] >= 0 && array.editAt(cell) != null;
            if (changed && changedCells.size() < MAX_MARKED) changedCells.add(outlineKey(cell));
            if (marked >= MAX_MARKED) {
                if (changedCells.size() >= MAX_MARKED || array == null && edited.isEmpty()) break;
                continue;
            }
            int color = markerColor(cell);
            if (color == 0 || changed && color == MARKED) continue;
            groups.computeIfAbsent(color, unused -> new LongOpenHashSet())
                .add(outlineKey(cell));
            marked++;
        }
        slotLines.clear();
        groups.forEach(
            (color, cells) -> slotLines
                .put(color, merge ? FxVoxelOutline.mergedLines(cells) : FxVoxelOutline.boxLines(cells)));
        changedLines = merge ? FxVoxelOutline.mergedLines(changedCells) : FxVoxelOutline.boxLines(changedCells);
    }

    private BitSet editedCells(ProjectorStructure template) {
        BitSet edited = new BitSet();
        // Only the template's overrides repeat. A copy can also have its own edit at a shared position.
        var overrides = template == structure ? plan.overrides : template.settings.overrides();
        markPositions(template, overrides.keySet(), edited);
        markPositions(template, plan.cellChoices.keySet(), edited);
        if (plan.choices.isEmpty()) return edited;
        for (int cell = 0; cell < template.size; cell++) {
            Choice choice = template.choiceAt(cell);
            if (choice != null && choice.channel() == null && plan.choices.containsKey(choice.key())) edited.set(cell);
        }
        return edited;
    }

    private static void markPositions(ProjectorStructure template, Iterable<Long> keys, BitSet edited) {
        for (long key : keys) {
            int cell = template
                .indexOf(ProjectorPlan.unpackA(key), ProjectorPlan.unpackB(key), ProjectorPlan.unpackC(key));
            if (cell >= 0) edited.set(cell);
        }
    }

    private long outlineKey(int cell) {
        return FxVoxelOutline.pack(relativeX(cell), relativeY(cell), relativeZ(cell));
    }

    private int markerColor(int cell) {
        int machine = structure.machines[cell], slot = structure.slots[cell];
        if (machine > 0 && ProjectorMachines.isHatch(machine)) {
            int color = hatchColor(machine);
            if (color != MARKED || slot < 0) return color;
        }
        if (slot < 0) return 0;
        if (slotColors[slot] == 0) slotColors[slot] = slotColor(slot);
        return slotColors[slot];
    }

    private int slotColor(int slot) {
        int color = 0;
        for (int id : structure.hatchSlots.get(slot)
            .candidates()) {
            int next = hatchColor(id);
            if (color != 0 && color != next) return MARKED;
            color = next;
        }
        return color == 0 ? MARKED : color;
    }

    private static int hatchColor(int id) {
        var kind = ProjectorMachines.kindOf(id);
        if (kind == null) return MARKED;
        return switch (kind) {
            case InputHatch, InputBus, SolidifierHatch, CryotheumHatch, PyrotheumHatch -> INPUT;
            case OutputHatch, OutputBus -> OUTPUT;
            case Energy, ExoticEnergy, Dynamo, LaserSource -> POWER;
            case Maintenance, Muffler -> SERVICE;
            default -> MARKED;
        };
    }

    private ExtendedFacing wantedFacing() {
        ExtendedFacing wanted = facingSource.get();
        return wanted == null ? structure.canonical : wanted;
    }

    private void box(Tessellator tessellator, int cell, int color, double inset) {
        tessellator.setColorRGBA_I(color, 255);
        double minX = relativeX(cell) + inset, minY = relativeY(cell) + inset, minZ = relativeZ(cell) + inset;
        FxVoxelOutline
            .box(tessellator, minX, minY, minZ, minX + 1 - 2 * inset, minY + 1 - 2 * inset, minZ + 1 - 2 * inset);
    }

    private int pick(ModularGuiContext context, int scale) {
        Minecraft mc = Minecraft.getMinecraft();
        float mouseX = context.getAbsMouseX() * scale, mouseY = mc.displayHeight - context.getAbsMouseY() * scale;
        float[] near = unproject(mouseX, mouseY, 0f), far = unproject(mouseX, mouseY, 1f);
        if (near == null || far == null) return -1;
        double dx = far[0] - near[0], dy = far[1] - near[1], dz = far[2] - near[2];
        double[] range = clip(near, dx, dy, dz, canonicalBounds);
        if (range == null) return -1;
        return march(near, dx, dy, dz, range[0], range[1]);
    }

    private float[] unproject(float x, float y, float depth) {
        point.clear();
        if (!GLU.gluUnProject(x, y, depth, modelview, projection, viewport, point)) return null;
        return new float[] { point.get(0), point.get(1), point.get(2) };
    }

    private static double[] clip(float[] origin, double dx, double dy, double dz, int[] bounds) {
        double enter = 0, exit = 1;
        double[] direction = { dx, dy, dz };
        for (int axis = 0; axis < 3; axis++) {
            double low = bounds[axis], high = bounds[axis + 3] + 1;
            if (Math.abs(direction[axis]) < 1e-9) {
                if (origin[axis] < low || origin[axis] > high) return null;
                continue;
            }
            double first = (low - origin[axis]) / direction[axis], second = (high - origin[axis]) / direction[axis];
            enter = Math.max(enter, Math.min(first, second));
            exit = Math.min(exit, Math.max(first, second));
        }
        return enter <= exit ? new double[] { enter, exit } : null;
    }

    private int march(float[] origin, double dx, double dy, double dz, double enter, double exit) {
        double startX = origin[0] + dx * (enter + 1e-6), startY = origin[1] + dy * (enter + 1e-6),
            startZ = origin[2] + dz * (enter + 1e-6);
        int x = (int) Math.floor(startX), y = (int) Math.floor(startY), z = (int) Math.floor(startZ);
        int stepX = dx > 0 ? 1 : -1, stepY = dy > 0 ? 1 : -1, stepZ = dz > 0 ? 1 : -1;
        double deltaX = dx == 0 ? Double.MAX_VALUE : Math.abs(1 / dx),
            deltaY = dy == 0 ? Double.MAX_VALUE : Math.abs(1 / dy),
            deltaZ = dz == 0 ? Double.MAX_VALUE : Math.abs(1 / dz);
        double maxX = dx == 0 ? Double.MAX_VALUE : ((dx > 0 ? x + 1 - startX : startX - x) * deltaX) + enter,
            maxY = dy == 0 ? Double.MAX_VALUE : ((dy > 0 ? y + 1 - startY : startY - y) * deltaY) + enter,
            maxZ = dz == 0 ? Double.MAX_VALUE : ((dz > 0 ? z + 1 - startZ : startZ - z) * deltaZ) + enter;
        while (true) {
            int cell = mesh.cellAt(x + structure.originX, y + structure.originY, z + structure.originZ);
            if (cell >= 0) return cell;
            if (maxX < maxY && maxX < maxZ) {
                if (maxX > exit) return -1;
                x += stepX;
                maxX += deltaX;
            } else if (maxY < maxZ) {
                if (maxY > exit) return -1;
                y += stepY;
                maxY += deltaY;
            } else {
                if (maxZ > exit) return -1;
                z += stepZ;
                maxZ += deltaZ;
            }
        }
    }

    private int handleAtCursor() {
        int localX = getContext().getMouseX() - (getArea().width - HANDLE * 3) / 2;
        int bottom = getArea().height - 5 - getContext().getMouseY();
        return bottom > 0 && bottom <= HANDLE_HEIGHT && localX >= 0 && localX < HANDLE * 3 ? localX / HANDLE : -1;
    }

    @Override
    public @NotNull Result onMousePressed(int mouseButton) {
        dragAxis = mouseButton == 0 && engineering != null && engineering.siteActive() ? handleAtCursor() : -1;
        if (dragAxis >= 0) {
            dragOrigin = engineering.position(dragAxis);
            ProjectorClient.HISTORY.dragging(true);
        }
        lastX = getContext().getAbsMouseX();
        lastY = getContext().getAbsMouseY();
        travel = 0;
        return Result.SUCCESS;
    }

    @Override
    public void onMouseDrag(int mouseButton, long timeSinceClick) {
        int mouseX = getContext().getAbsMouseX(), mouseY = getContext().getAbsMouseY();
        int dx = mouseX - lastX, dy = mouseY - lastY;
        if (dragAxis >= 0) {
            int delta = Math.round(dx / Math.max(1f, 4f * getPanel().getScale()));
            engineering.move(dragAxis, dragOrigin + delta);
            return;
        }
        travel += Math.abs(dx) + Math.abs(dy);
        if (mouseButton == 0) {
            yaw = (yaw + dx + 360f) % 360f;
            pitch = Math.max(-89f, Math.min(89f, pitch + dy));
        } else if (mouseButton == 1 || mouseButton == 2) {
            float step = 2 * zoom / viewportHeight();
            double yawRadians = Math.toRadians(yaw), pitchRadians = Math.toRadians(pitch);
            double sinYaw = Math.sin(yawRadians), cosYaw = Math.cos(yawRadians), sinPitch = Math.sin(pitchRadians);
            centerX += (float) ((-sinYaw * dx - sinPitch * cosYaw * dy) * step);
            centerY += (float) (Math.cos(pitchRadians) * dy * step);
            centerZ += (float) ((cosYaw * dx - sinPitch * sinYaw * dy) * step);
        }
        lastX = mouseX;
        lastY = mouseY;
    }

    @Override
    public boolean onMouseRelease(int mouseButton) {
        if (dragAxis >= 0) {
            dragAxis = -1;
            ProjectorClient.HISTORY.dragging(false);
            return true;
        }
        if (mouseButton == 0 && travel < DRAG_THRESHOLD && hovered >= 0) onSelect.accept(hovered());
        return true;
    }

    @Override
    public boolean onMouseScroll(UpOrDown scrollDirection, int amount) {
        zoom = Math
            .max(MIN_ZOOM, Math.min(MAX_ZOOM, scrollDirection.modifier > 0 ? zoom / ZOOM_STEP : zoom * ZOOM_STEP));
        return true;
    }
}
