package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;

import org.jetbrains.annotations.NotNull;

import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.GuiDraw;
import com.cleanroommc.modularui.drawable.UITexture;
import com.cleanroommc.modularui.screen.viewport.ModularGuiContext;
import com.cleanroommc.modularui.theme.WidgetTheme;
import com.cleanroommc.modularui.theme.WidgetThemeEntry;
import com.cleanroommc.modularui.utils.GlStateManager;
import com.cleanroommc.modularui.utils.Platform;
import com.cleanroommc.modularui.widget.ParentWidget;
import com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorFrame;
import com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorLineage;
import com.xyp.gtneverreset.loader.BlockLoader;
import com.xyp.gtnrlib.gui.widget.BranchProgressWidget;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.modularui2.GTGuiTextures;

public final class LifeGeneratorLineageWidget extends ParentWidget<LifeGeneratorLineageWidget> implements Interactable {

    private static final int SIZE = LifeGeneratorFrame.SIZE;
    private static final int CENTER = SIZE / 2;
    private static final int[] PARENT_X = { -1, 0, 1, -1, 1, -1, 0, 1 };
    private static final int[] PARENT_Z = { -1, -1, -1, 0, 0, 1, 1, 1 };
    private static final int MAX_NODES_PER_LAYER = 5;
    private static final int MARGIN = 7;
    private static final int LABEL_WIDTH = 58;
    private static final int ROW_HEIGHT = 68;
    private static final int CARD_TOP = 6;
    private static final int CARD_HEIGHT = 42;
    private static final int SPRITE_SIZE = 16;
    private static final int FIRST_FOCUS_BUTTON_X = MARGIN + 6;
    private static final int SECOND_FOCUS_BUTTON_X = MARGIN + 36;
    private static final int FOCUS_BUTTON_Y = MARGIN + 29;
    private static final int FOCUS_BUTTON_SIZE = 12;
    private static final long LINK_ANIMATION_NANOS = 360_000_000L;

    public static final int CONTENT_HEIGHT = MARGIN * 2 + ROW_HEIGHT * LifeGeneratorLineage.MAX_FRAMES;

    private static final int TITLE = 0xFF202020;
    private static final int MUTED = 0xFF494949;
    private static final int INHERITED_AGE = 0xFF704300;
    private static final int COMPLETED_GREEN = 0xFF55DD55;
    private static final UITexture EMPTY_LINE = new BreedingRouteArrowTexture(false, 0, false);
    private static final UITexture FULL_LINE = new BreedingRouteArrowTexture(true, 0, false);
    private static final UITexture COMPLETED_LINE = new BreedingRouteArrowTexture(true, COMPLETED_GREEN, false);
    private static final UITexture EMPTY_ARROW = new BreedingRouteArrowTexture(false, 0);
    private static final UITexture FULL_ARROW = new BreedingRouteArrowTexture(true, 0);
    private static final UITexture COMPLETED_ARROW = new BreedingRouteArrowTexture(true, COMPLETED_GREEN);
    private static final int SLOT_SIZE = 18;

    private final Supplier<LifeGeneratorLineage> source;
    private LifeGeneratorLineage displayed;
    private List<LifeGeneratorFrame> frames = List.of();
    private List<Integer> focusChoices = List.of();
    private Graph graph = Graph.EMPTY;
    private Graph branchGraph;
    private int branchWidth;
    private int pinnedCell = -1;
    private int focusPosition;
    private int displayedCellSpriteCount;
    private long animationStart;

    public LifeGeneratorLineageWidget(Supplier<LifeGeneratorLineage> source) {
        this.source = source;
        size(278, CONTENT_HEIGHT);
        disableThemeBackground(true);
    }

    public int getDisplayedGeneration() {
        return frames.isEmpty() ? -1
            : frames.get(frames.size() - 1)
                .generation();
    }

    public int getDisplayedLayerCount() {
        return graph.layerCount;
    }

    public int getDisplayedLinkCount() {
        return graph.edges.size();
    }

    public int getDisplayedOldestLinkCount() {
        return graph.oldestLinks;
    }

    public int getDisplayedSurvivalLinkCount() {
        return graph.survivalLinks;
    }

    public int getDisplayedFocusAge() {
        int cell = getDisplayedFocusCell();
        return cell < 0 ? -1
            : frames.get(frames.size() - 1)
                .age(cell);
    }

    public int getDisplayedFocusCell() {
        return focusChoices.isEmpty() ? -1 : focusChoices.get(focusPosition);
    }

    public boolean isDisplayedFocusAgeCapped() {
        int cell = getDisplayedFocusCell();
        return cell >= 0 && frames.get(frames.size() - 1)
            .isAgeCapped(cell);
    }

    public int getDisplayedCellSpriteCount() {
        return displayedCellSpriteCount;
    }

    @Override
    public @NotNull Result onMousePressed(int mouseButton) {
        if (mouseButton != 0 || focusChoices.size() <= 1) return Result.IGNORE;
        int x = getContext().getMouseX();
        int y = getContext().getMouseY();
        if (y < FOCUS_BUTTON_Y || y >= FOCUS_BUTTON_Y + FOCUS_BUTTON_SIZE) return Result.IGNORE;
        int delta;
        if (x >= FIRST_FOCUS_BUTTON_X && x < FIRST_FOCUS_BUTTON_X + FOCUS_BUTTON_SIZE) delta = -1;
        else if (x >= SECOND_FOCUS_BUTTON_X && x < SECOND_FOCUS_BUTTON_X + FOCUS_BUTTON_SIZE) delta = 1;
        else return Result.IGNORE;
        focusPosition = Math.floorMod(focusPosition + delta, focusChoices.size());
        pinnedCell = focusChoices.get(focusPosition);
        graph = buildGraph(frames, pinnedCell);
        animationStart = System.nanoTime();
        rebuildBranches();
        return Result.SUCCESS;
    }

    @Override
    public void onUpdate() {
        super.onUpdate();
        update(source.get(), System.nanoTime());
        rebuildBranches();
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void draw(ModularGuiContext context, WidgetThemeEntry<?> theme) {
        int width = getArea().width;
        if (width <= LABEL_WIDTH + 2 * MARGIN + 4 * MAX_NODES_PER_LAYER || getArea().height < ROW_HEIGHT) return;
        Plot plot = new Plot(width, frames.size());
        IIcon icon = BlockLoader.lifeGeneratorCell == null ? null : BlockLoader.lifeGeneratorCell.getIcon(1, 0);
        displayedCellSpriteCount = 0;
        drawSlots(context, getActiveWidgetTheme(theme, false), plot);
        if (icon != null) drawCellSprites(plot, icon);
        drawLabels(plot);
    }

    private void update(LifeGeneratorLineage next, long now) {
        if (next == displayed) return;
        int previousGeneration = getDisplayedGeneration();
        int previousFocus = focusChoices.isEmpty() ? -1 : focusChoices.get(focusPosition);
        displayed = next;
        frames = next == null ? List.of() : next.frames();
        if (getDisplayedGeneration() < 0) {
            frames = List.of();
            focusChoices = List.of();
            graph = Graph.EMPTY;
            pinnedCell = -1;
            focusPosition = 0;
            return;
        }

        LifeGeneratorFrame latest = frames.get(frames.size() - 1);
        if (latest.generation() < previousGeneration) pinnedCell = -1;
        focusChoices = new ArrayList<>();
        for (int cell = 0; cell < latest.cells().length; cell++) {
            if (latest.age(cell) >= 0) focusChoices.add(cell);
        }
        focusChoices.sort(
            Comparator.comparing((Integer cell) -> latest.parents()[cell] == 0)
                .thenComparingInt(LifeGeneratorLineageWidget::distanceFromCenter)
                .thenComparingInt(Integer::intValue));
        focusPosition = focusChoices.indexOf(pinnedCell);
        if (focusPosition < 0) {
            pinnedCell = -1;
            focusPosition = 0;
        }
        int focus = focusChoices.isEmpty() ? -1 : focusChoices.get(focusPosition);
        graph = buildGraph(frames, focus);
        if (latest.generation() != previousGeneration || focus != previousFocus) animationStart = now;
    }

    private static Graph buildGraph(List<LifeGeneratorFrame> frames, int focus) {
        if (focus < 0) return Graph.EMPTY;
        int last = frames.size() - 1;
        List<List<Integer>> layers = new ArrayList<>(frames.size());
        for (int i = 0; i < frames.size(); i++) layers.add(List.of());
        layers.set(last, List.of(focus));
        List<Edge> edges = new ArrayList<>();
        int[] omitted = new int[frames.size()];
        int populated = 1;
        int oldestLinks = 0;
        int survivalLinks = 0;
        for (int layer = last - 1; layer >= 0; layer--) {
            Map<Integer, Ancestor> ancestors = new HashMap<>();
            LifeGeneratorFrame child = frames.get(layer + 1);
            LifeGeneratorFrame previous = frames.get(layer);
            List<Integer> targets = layers.get(layer + 1);
            for (int row = 0; row < targets.size(); row++) {
                int cell = targets.get(row);
                int parents = Byte.toUnsignedInt(child.parents()[cell]);
                if (parents == 0 && previous.age(cell) >= 0) {
                    ancestors.computeIfAbsent(cell, Ancestor::new)
                        .connect(row, LinkKind.SURVIVED);
                }
                int oldest = Byte.toUnsignedInt(child.oldest()[cell]);
                for (int direction = 0; direction < PARENT_X.length; direction++) {
                    int mask = 1 << direction;
                    if ((parents & mask) == 0) continue;
                    int x = cell % SIZE + PARENT_X[direction];
                    int z = cell / SIZE + PARENT_Z[direction];
                    if (x < 0 || z < 0 || x >= SIZE || z >= SIZE) continue;
                    int parent = z * SIZE + x;
                    if (previous.age(parent) < 0) continue;
                    LinkKind kind = (oldest & mask) == 0 ? LinkKind.PARENT : LinkKind.OLDEST;
                    ancestors.computeIfAbsent(parent, Ancestor::new)
                        .connect(row, kind);
                }
            }
            if (ancestors.isEmpty()) break;
            omitted[layer] = Math.max(0, ancestors.size() - MAX_NODES_PER_LAYER);
            List<Ancestor> selected = new ArrayList<>(ancestors.values());
            selected.sort(
                Comparator.comparingInt((Ancestor ancestor) -> ancestor.priority)
                    .reversed()
                    .thenComparing(
                        Comparator.comparingInt((Ancestor ancestor) -> ancestor.connections.size())
                            .reversed())
                    .thenComparingInt(ancestor -> ancestor.cell));
            selected = selected.subList(0, Math.min(selected.size(), MAX_NODES_PER_LAYER));
            selected.sort(
                Comparator.comparingDouble(Ancestor::preferredRow)
                    .thenComparingInt(ancestor -> ancestor.cell));
            List<Integer> cells = new ArrayList<>(selected.size());
            for (int row = 0; row < selected.size(); row++) {
                Ancestor ancestor = selected.get(row);
                cells.add(ancestor.cell);
                for (Connection connection : ancestor.connections) {
                    edges.add(new Edge(layer, row, connection.target, connection.kind));
                    if (connection.kind == LinkKind.OLDEST) oldestLinks++;
                    if (connection.kind == LinkKind.SURVIVED) survivalLinks++;
                }
            }
            layers.set(layer, cells);
            populated++;
        }
        return new Graph(layers, edges, omitted, populated, oldestLinks, survivalLinks);
    }

    private static int distanceFromCenter(int cell) {
        return Math.max(Math.abs(cell % SIZE - CENTER), Math.abs(cell / SIZE - CENTER));
    }

    private void rebuildBranches() {
        int width = getArea().width;
        if (width <= LABEL_WIDTH + 2 * MARGIN + 4 * MAX_NODES_PER_LAYER || graph == branchGraph && width == branchWidth)
            return;
        branchGraph = graph;
        branchWidth = width;
        removeAll();
        Plot plot = new Plot(width, frames.size());
        for (int layer = 0; layer < graph.layers.size() - 1; layer++) {
            int sourceLayer = layer;
            int targetRow = plot.layers - layer - 2;
            int sourceY = plot.rowTop(targetRow + 1) + CARD_TOP - 1;
            int targetY = plot.rowTop(targetRow) + CARD_TOP + CARD_HEIGHT + 1;
            int sources = graph.layers.get(layer)
                .size();
            int targets = graph.layers.get(layer + 1)
                .size();
            for (int target = 0; target < targets; target++) {
                int targetPosition = target;
                int[] sourceXs = graph.edges.stream()
                    .filter(edge -> edge.layer == sourceLayer && edge.target == targetPosition)
                    .mapToInt(edge -> Math.round(plot.cardCenterX(edge.source, sources)))
                    .toArray();
                if (sourceXs.length == 0) continue;
                int targetX = Math.round(plot.cardCenterX(target, targets));
                child(
                    new BranchProgressWidget().layout(targetX, targetY, (targetY + sourceY) / 2, sourceY, sourceXs)
                        .textures(EMPTY_LINE, FULL_LINE, EMPTY_ARROW, FULL_ARROW)
                        .completedTextures(COMPLETED_LINE, COMPLETED_ARROW)
                        .value(targetRow == 0 ? this::latestBranchProgress : () -> 1)
                        .completed(() -> targetRow != 0 || latestBranchProgress() >= 1)
                        .disableThemeBackground(true));
            }
        }
    }

    private double latestBranchProgress() {
        float remaining = 1f
            - Math.max(0f, Math.min(1f, (float) (System.nanoTime() - animationStart) / LINK_ANIMATION_NANOS));
        return 1f - remaining * remaining;
    }

    @SideOnly(Side.CLIENT)
    private void drawSlots(ModularGuiContext context, WidgetTheme theme, Plot plot) {
        for (int row = 0; row < graph.layers.size(); row++) {
            int layer = plot.layers - row - 1;
            int count = graph.layers.get(layer)
                .size();
            int y = plot.rowTop(row) + CARD_TOP + 2;
            for (int position = 0; position < count; position++) {
                int x = Math.round(plot.cardCenterX(position, count) - SLOT_SIZE / 2f);
                var slot = isInheritedSource(layer, position) ? GTGuiTextures.SLOT_ITEM_GOLD
                    : GTGuiTextures.SLOT_ITEM_STANDARD;
                slot.draw(context, x, y, SLOT_SIZE, SLOT_SIZE, theme);
                if (row == 0) GTGuiTextures.SLOT_OUTLINE_GREEN.draw(context, x, y, SLOT_SIZE, SLOT_SIZE, theme);
            }
        }
        if (focusChoices.size() > 1) {
            GTGuiTextures.BUTTON_STANDARD
                .draw(context, FIRST_FOCUS_BUTTON_X, FOCUS_BUTTON_Y, FOCUS_BUTTON_SIZE, FOCUS_BUTTON_SIZE, theme);
            GTGuiTextures.BUTTON_STANDARD
                .draw(context, SECOND_FOCUS_BUTTON_X, FOCUS_BUTTON_Y, FOCUS_BUTTON_SIZE, FOCUS_BUTTON_SIZE, theme);
        }
    }

    private boolean isInheritedSource(int layer, int position) {
        for (Edge edge : graph.edges) {
            if (edge.layer == layer && edge.source == position && edge.kind == LinkKind.OLDEST) return true;
        }
        return false;
    }

    @SideOnly(Side.CLIENT)
    private void drawCellSprites(Plot plot, IIcon icon) {
        if (graph.layers.isEmpty()) return;
        Platform.setupDrawTex(TextureMap.locationBlocksTexture);
        GlStateManager.color(1f, 1f, 1f, 1f);
        Platform.startDrawing(Platform.DrawMode.QUADS, Platform.VertexFormat.POS_TEX, buffer -> {
            for (int row = 0; row < graph.layers.size(); row++) {
                int count = graph.layers.get(plot.layers - row - 1)
                    .size();
                float y = plot.rowTop(row) + CARD_TOP + 3;
                for (int position = 0; position < count; position++) {
                    float x = Math.round(plot.cardCenterX(position, count) - SLOT_SIZE / 2f) + 1;
                    GuiDraw.drawTexture(
                        buffer,
                        x,
                        y,
                        x + SPRITE_SIZE,
                        y + SPRITE_SIZE,
                        icon.getMinU(),
                        icon.getMinV(),
                        icon.getMaxU(),
                        icon.getMaxV(),
                        0);
                    displayedCellSpriteCount++;
                }
            }
        });
    }

    @SideOnly(Side.CLIENT)
    private void drawLabels(Plot plot) {
        if (graph.layers.isEmpty()) {
            // #tr gtnr.gui.life_generator.lineage_no_living_cells
            // # No living cells in this generation
            // # zh_CN 这一代没有存活细胞
            String empty = StatCollector.translateToLocal("gtnr.gui.life_generator.lineage_no_living_cells");
            centeredText(empty, plot.width / 2f, 34, 1f, plot.width - 2 * MARGIN, MUTED);
            return;
        }
        float labelCenter = MARGIN + LABEL_WIDTH / 2f;
        for (int row = 0; row < frames.size(); row++) {
            int layer = plot.layers - row - 1;
            List<Integer> cells = graph.layers.get(layer);
            if (cells.isEmpty()) continue;
            LifeGeneratorFrame frame = frames.get(layer);
            float y = plot.rowTop(row);
            // #tr gtnr.gui.life_generator.lineage_generation
            // # Generation %s
            // # zh_CN 第 %s 代
            String generation = StatCollector
                .translateToLocalFormatted("gtnr.gui.life_generator.lineage_generation", frame.generation());
            centeredText(generation, labelCenter, y + 12, 1f, LABEL_WIDTH - 6, TITLE);
            int omitted = graph.omitted[layer];
            if (omitted > 0) centeredText("+" + omitted, labelCenter, y + 27, 0.84f, LABEL_WIDTH - 4, MUTED);
            for (int position = 0; position < cells.size(); position++) {
                int cell = cells.get(position);
                float x = plot.cardCenterX(position, cells.size());
                String value = frame.isAgeCapped(cell) ? "100+" : Integer.toString(frame.age(cell));
                String age = StatCollector.translateToLocalFormatted("gtnr.gui.life_generator.lineage_age", value);
                float width = plot.cardWidth() - 3;
                int ageColor = isInheritedSource(layer, position) ? INHERITED_AGE : TITLE;
                centeredText(age, x, y + CARD_TOP + 22, 1f, width, ageColor);
                String coordinate = "(" + (cell % SIZE - CENTER) + "," + (cell / SIZE - CENTER) + ")";
                centeredText(coordinate, x, y + CARD_TOP + 32, 0.75f, width, MUTED);
            }
        }
        if (focusChoices.size() > 1) {
            float y = FOCUS_BUTTON_Y + 2;
            centeredText("<", FIRST_FOCUS_BUTTON_X + FOCUS_BUTTON_SIZE / 2f, y, 0.9f, FOCUS_BUTTON_SIZE, TITLE);
            centeredText(">", SECOND_FOCUS_BUTTON_X + FOCUS_BUTTON_SIZE / 2f, y, 0.9f, FOCUS_BUTTON_SIZE, TITLE);
            centeredText(
                (focusPosition + 1) + "/" + focusChoices.size(),
                (FIRST_FOCUS_BUTTON_X + SECOND_FOCUS_BUTTON_X + FOCUS_BUTTON_SIZE) / 2f,
                y,
                0.75f,
                SECOND_FOCUS_BUTTON_X - FIRST_FOCUS_BUTTON_X - FOCUS_BUTTON_SIZE - 2,
                TITLE);
        }
    }

    @SideOnly(Side.CLIENT)
    private static void centeredText(String text, float x, float y, float scale, float maxWidth, int color) {
        int glyphWidth = Minecraft.getMinecraft().fontRenderer.getStringWidth(text);
        if (glyphWidth == 0 || maxWidth <= 0) return;
        float size = Math.min(scale, maxWidth / glyphWidth);
        GuiDraw.drawText(text, x - glyphWidth * size / 2f, y, size, color, false);
    }

    private static final class Ancestor {

        private final int cell;
        private final List<Connection> connections = new ArrayList<>();
        private int priority;
        private int rowTotal;

        private Ancestor(int cell) {
            this.cell = cell;
        }

        private void connect(int row, LinkKind kind) {
            connections.add(new Connection(row, kind));
            priority = Math.max(priority, kind.priority);
            rowTotal += row;
        }

        private double preferredRow() {
            return (double) rowTotal / connections.size();
        }
    }

    private enum LinkKind {

        SURVIVED(1),
        PARENT(0),
        OLDEST(2);

        private final int priority;

        LinkKind(int priority) {
            this.priority = priority;
        }
    }

    private record Connection(int target, LinkKind kind) {}

    private record Edge(int layer, int source, int target, LinkKind kind) {}

    private record Graph(List<List<Integer>> layers, List<Edge> edges, int[] omitted, int layerCount, int oldestLinks,
        int survivalLinks) {

        private static final Graph EMPTY = new Graph(List.of(), List.of(), new int[0], 0, 0, 0);
    }

    private record Plot(int width, int layers) {

        private int rowTop(int row) {
            return MARGIN + row * ROW_HEIGHT;
        }

        private float cardStride() {
            return Math.min(49f, (width - LABEL_WIDTH - 2 * MARGIN) / (float) MAX_NODES_PER_LAYER);
        }

        private float cardCenterX(int position, int total) {
            return (width + LABEL_WIDTH) / 2f + (position - (total - 1) / 2f) * cardStride();
        }

        private float cardWidth() {
            return cardStride() - 4;
        }
    }
}
