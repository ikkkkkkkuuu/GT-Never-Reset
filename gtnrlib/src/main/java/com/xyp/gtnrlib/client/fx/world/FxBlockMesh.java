package com.xyp.gtnrlib.client.fx.world;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.BitSet;
import java.util.List;
import java.util.function.IntPredicate;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderBlocks;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;
import net.minecraft.world.World;
import net.minecraftforge.client.ForgeHooksClient;

import org.lwjgl.opengl.GL11;

import com.xyp.gtnrlib.GTNRLib;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

/**
 * Chosen blocks of a source world, drawn at their own positions from display lists. The blocks are split into
 * 16-block sections, with large sections split into smaller display lists. Each list is compiled once and again
 * only when the blocks it shows change, and compiling is spread over frames by a time budget.
 * Call {@link #release()} when done, display lists are not freed otherwise.
 */
@SideOnly(Side.CLIENT)
public class FxBlockMesh {

    public static final int MAX_BLOCKS = 400_000;
    private static final int BLOCKS_PER_LIST = 1024;
    private static final int[] EMPTY = new int[0];

    public static class Section {

        /** Lowest corner in source-world coordinates. Standard sections span 16 blocks on each axis. */
        public final int x, y, z;
        public final IntArrayList cells = new IntArrayList();
        public int list = -1;
        public boolean dirty = true;

        public Section(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    public final FxBlockView view = new FxBlockView();
    private final Long2ObjectOpenHashMap<Section> openSections = new Long2ObjectOpenHashMap<>();
    private final List<Section> sections = new ArrayList<>();
    private Object key;
    private int[] xs = EMPTY, ys = EMPTY, zs = EMPTY;
    private int originX, originY, originZ, sectionShift;
    private int preparedCells;

    public int x(int cell) {
        return xs[cell];
    }

    public int y(int cell) {
        return ys[cell];
    }

    public int z(int cell) {
        return zs[cell];
    }

    public int cellAt(int x, int y, int z) {
        return view.cellAt(x, y, z);
    }

    public void release() {
        for (Section section : sections) {
            if (section.list >= 0) GL11.glDeleteLists(section.list, 1);
        }
        sections.clear();
        openSections.clear();
        key = null;
        view.source = null;
        view.shown = null;
        view.cells.clear();
        if (xs.length > 65_536) {
            view.cells.trim();
            openSections.trim();
        }
        xs = ys = zs = EMPTY;
        preparedCells = 0;
    }

    /**
     * Uses the blocks at the given positions of the source world. Nothing is rebuilt while the key stays the same;
     * more than {@link #blockLimit()} blocks leave the mesh empty.
     *
     * @return true when the mesh was rebuilt, so per-block filters must be applied again
     */
    public boolean prepare(Object key, World source, int[] xs, int[] ys, int[] zs) {
        boolean changed = beginPreparation(key, source, xs, ys, zs, 0, 0, 0, 4);
        if (!changed && preparedCells == this.xs.length) return false;
        finishPreparation(Long.MAX_VALUE);
        return true;
    }

    /** Continues indexing the same mesh until the absolute deadline. Only a complete mesh may be compiled. */
    protected final boolean prepareUntil(Object key, World source, int[] xs, int[] ys, int[] zs, long deadline) {
        beginPreparation(key, source, xs, ys, zs, 0, 0, 0, 4);
        return finishPreparation(deadline);
    }

    private boolean finishPreparation(long deadline) {
        // Removal groups share the full coordinate arrays but index only their own subset via addCell.
        if (preparedCells == 0 && xs.length > 0) view.cells.ensureCapacity(xs.length);
        while (preparedCells < xs.length) {
            int end = Math.min(xs.length, preparedCells + 1024);
            for (; preparedCells < end; preparedCells++) addCell(preparedCells);
            if (deadline != Long.MAX_VALUE && System.nanoTime() >= deadline) break;
        }
        return preparedCells == xs.length;
    }

    protected int blockLimit() {
        return MAX_BLOCKS;
    }

    // Keeps the block renderers in world coordinates while baking precise vertices around a local origin.
    boolean beginPreparation(Object key, World source, int[] xs, int[] ys, int[] zs, int originX, int originY,
        int originZ, int sectionShift) {
        if (key == this.key) return false;
        release();
        this.key = key;
        if (xs.length > blockLimit()) return true;
        this.xs = xs;
        this.ys = ys;
        this.zs = zs;
        this.originX = originX;
        this.originY = originY;
        this.originZ = originZ;
        this.sectionShift = sectionShift;
        view.source = source;
        return true;
    }

    void addCell(int cell) {
        view.cells.put(FxVoxelOutline.pack(xs[cell], ys[cell], zs[cell]), cell);
        int sectionX = xs[cell] >> sectionShift, sectionY = ys[cell] >> sectionShift;
        int sectionZ = zs[cell] >> sectionShift;
        long packed = FxVoxelOutline.pack(sectionX, sectionY, sectionZ);
        Section section = openSections.get(packed);
        if (section == null || section.cells.size() == BLOCKS_PER_LIST) {
            section = new Section(sectionX << sectionShift, sectionY << sectionShift, sectionZ << sectionShift);
            openSections.put(packed, section);
            sections.add(section);
        }
        section.cells.add(cell);
        section.dirty = true;
    }

    /** Shows selected blocks and rebuilds lists whose cells or neighbors changed visibility. */
    public void show(boolean[] shown) {
        boolean[] previous = view.shown;
        if (shown == null && previous == null) return;
        LongOpenHashSet changed = new LongOpenHashSet();
        for (Section section : sections) {
            for (int i = 0; i < section.cells.size(); i++) {
                int cell = section.cells.getInt(i);
                if ((previous == null || previous[cell]) != (shown == null || shown[cell])) {
                    markAffectedSections(changed, xs[cell], ys[cell], zs[cell]);
                }
            }
        }
        if (shown == null) view.shown = null;
        else if (!changed.isEmpty()) view.shown = shown.clone();
        invalidateSections(changed);
    }

    /** Switches a complete preview mask without walking all the section neighborhoods for a dense change. */
    public void replaceHidden(BitSet hidden) {
        if (xs.length == 0 || hidden.isEmpty() && view.shown == null) return;
        if (hidden.isEmpty()) view.shown = null;
        else {
            if (view.shown == null) view.shown = new boolean[xs.length];
            Arrays.fill(view.shown, true);
            for (int first = hidden.nextSetBit(0); first >= 0 && first < xs.length;) {
                int end = Math.min(xs.length, hidden.nextClearBit(first));
                Arrays.fill(view.shown, first, end, false);
                first = hidden.nextSetBit(end);
            }
        }
        for (Section section : sections) section.dirty = true;
    }

    /** Applies only the caller's changed cell indices, retaining the mesh's own visibility snapshot. */
    public void updateVisibility(BitSet changes, IntPredicate visible) {
        if (changes.isEmpty() || xs.length == 0) return;
        LongOpenHashSet changed = new LongOpenHashSet();
        for (int cell = changes.nextSetBit(0); cell >= 0 && cell < xs.length; cell = changes.nextSetBit(cell + 1)) {
            boolean next = visible.test(cell);
            if (next == (view.shown == null || view.shown[cell])) continue;
            if (view.shown == null) {
                view.shown = new boolean[xs.length];
                Arrays.fill(view.shown, true);
            }
            view.shown[cell] = next;
            markAffectedSections(changed, xs[cell], ys[cell], zs[cell]);
        }
        invalidateSections(changed);
    }

    private void invalidateSections(LongOpenHashSet changed) {
        if (changed.isEmpty()) return;
        for (Section section : sections) {
            long packed = FxVoxelOutline
                .pack(section.x >> sectionShift, section.y >> sectionShift, section.z >> sectionShift);
            if (changed.contains(packed)) section.dirty = true;
        }
    }

    private void markAffectedSections(LongOpenHashSet changed, int x, int y, int z) {
        // Block renderers can read neighboring cells, including across a section boundary.
        int maxX = (x + 1) >> sectionShift, maxY = (y + 1) >> sectionShift, maxZ = (z + 1) >> sectionShift;
        for (int sectionX = (x - 1) >> sectionShift; sectionX <= maxX; sectionX++) {
            for (int sectionY = (y - 1) >> sectionShift; sectionY <= maxY; sectionY++) {
                for (int sectionZ = (z - 1) >> sectionShift; sectionZ <= maxZ; sectionZ++) {
                    changed.add(FxVoxelOutline.pack(sectionX, sectionY, sectionZ));
                }
            }
        }
    }

    /**
     * Compiles changed sections until the budget runs out.
     *
     * @return true when every section is compiled
     */
    public boolean compile(long budgetNanos) {
        long deadline = System.nanoTime() + budgetNanos;
        boolean complete = true;
        for (Section section : sections) {
            if (!section.dirty) continue;
            if (System.nanoTime() > deadline) return false;
            if (!compile(section)) complete = false;
        }
        return complete;
    }

    /**
     * Draws the compiled sections. The caller binds the block texture and sets the GL state.
     */
    public void draw() {
        for (Section section : sections) {
            if (section.list >= 0) GL11.glCallList(section.list);
        }
    }

    /**
     * Draws the compiled sections that pass the test, such as a view-frustum check of each section's box.
     */
    public void draw(Predicate<Section> visible) {
        for (Section section : sections) {
            if (section.list >= 0 && visible.test(section)) GL11.glCallList(section.list);
        }
    }

    private boolean compile(Section section) {
        if (section.list < 0) {
            int list = GL11.glGenLists(1);
            if (list == 0) return false;
            section.list = list;
        }
        Minecraft mc = Minecraft.getMinecraft();
        int ambientOcclusion = mc.gameSettings.ambientOcclusion;
        EntityPlayer player = mc.thePlayer;
        World playerWorld = player == null ? null : player.worldObj;
        boolean compiled = false;
        GL11.glNewList(section.list, GL11.GL_COMPILE);
        try {
            mc.gameSettings.ambientOcclusion = 0;
            // Some renderers (GT multiblock fronts) look tile entities up in the player's world at the drawn position.
            if (player != null) player.worldObj = view.source;
            // Angelica installs its display-list tessellator when the list is opened.
            Tessellator tessellator = Tessellator.instance;
            tessellator.setTranslation(-originX, -originY, -originZ);
            try {
                tessellator.startDrawingQuads();
                try {
                    compileCells(section);
                } finally {
                    ForgeHooksClient.setRenderPass(-1);
                    tessellator.draw();
                }
            } finally {
                tessellator.setTranslation(0, 0, 0);
            }
            compiled = true;
        } catch (RuntimeException e) {
            GTNRLib.LOG.debug("Could not finish a block mesh section", e);
        } finally {
            try {
                GL11.glEndList();
            } finally {
                mc.gameSettings.ambientOcclusion = ambientOcclusion;
                if (player != null) player.worldObj = playerWorld;
            }
        }
        if (compiled) {
            section.dirty = false;
        } else {
            GL11.glDeleteLists(section.list, 1);
            section.list = -1;
        }
        return compiled;
    }

    private void compileCells(Section section) {
        RenderBlocks renderer = new RenderBlocks(view);
        BitSet drawn = new BitSet(section.cells.size());
        for (int pass = 0; pass < 2; pass++) {
            ForgeHooksClient.setRenderPass(pass);
            for (int i = 0; i < section.cells.size(); i++) {
                int cell = section.cells.getInt(i);
                if (view.shown != null && !view.shown[cell]) continue;
                Block block = view.getBlock(xs[cell], ys[cell], zs[cell]);
                try {
                    if (!block.canRenderInPass(pass)) continue;
                    renderCell(renderer, block, cell);
                    if (pass == 0) drawn.set(i);
                } catch (RuntimeException e) {
                    GTNRLib.LOG.debug("Could not draw {} in a block mesh", block, e);
                    if (!drawn.get(i)) {
                        drawFallback(block, cell);
                        drawn.set(i);
                    }
                    renderer = new RenderBlocks(view);
                }
            }
        }
    }

    private void drawFallback(Block block, int cell) {
        int x = xs[cell], y = ys[cell], z = zs[cell];
        IIcon icon = null;
        try {
            icon = block.getIcon(2, view.getBlockMetadata(x, y, z));
        } catch (RuntimeException e) {
            GTNRLib.LOG.debug("Could not get the block mesh fallback texture for {}", block, e);
        }
        try {
            RenderBlocks fallback = new RenderBlocks(view);
            if (icon != null) fallback.setOverrideBlockTexture(icon);
            fallback.setRenderBounds(0, 0, 0, 1, 1, 1);
            fallback.renderStandardBlock(Blocks.stone, x, y, z);
        } catch (RuntimeException e) {
            GTNRLib.LOG.debug("Could not draw a block mesh fallback for {}", block, e);
        }
    }

    /** Draws a visible cell while its section display list is being compiled. */
    protected void renderCell(RenderBlocks renderer, Block block, int cell) {
        renderer.renderBlockByRenderType(block, xs[cell], ys[cell], zs[cell]);
    }
}
