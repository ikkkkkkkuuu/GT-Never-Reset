package com.xyp.gtnrlib.client.fx.world;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkCache;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.client.event.RenderWorldLastEvent;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

/** Moving parts baked from actual world blocks. Collision, inventories and structure checks stay in the world. */
@SideOnly(Side.CLIENT)
public final class FxMovingStructure {

    private static final long COMPILE_BUDGET_NS = 4_000_000L;
    private static final int STOP_TICKS = 16;
    private static final Map<TileEntity, FxMovingStructure> ACTIVE = new IdentityHashMap<>();
    // Chunk workers only read completed, immutable masks. They never touch a world or an OpenGL list here.
    private static volatile Part[] visible = new Part[0];

    private final Object orientation;
    private final List<? extends Part> parts;
    private long start = -1, stopping = -1;
    private long retryAfter;

    private FxMovingStructure(Object orientation, List<? extends Part> parts) {
        this.orientation = orientation;
        this.parts = parts;
    }

    /** Call from the owner's client tick. Layout and meshes are built only when the owner starts or turns. */
    static void update(TileEntity owner, Object orientation, boolean running,
        Supplier<? extends List<? extends Part>> layout) {
        FxMovingStructure effect = ACTIVE.get(owner);
        if (effect != null && effect.orientation != orientation) {
            remove(owner);
            effect = null;
        }
        if (effect == null) {
            if (running) ACTIVE.put(owner, new FxMovingStructure(orientation, layout.get()));
            return;
        }
        if (running) {
            if (effect.stopping >= 0 && effect.start >= 0) {
                effect.start += owner.getWorldObj()
                    .getTotalWorldTime() - effect.stopping;
            }
            effect.stopping = -1;
        } else if (effect.stopping < 0) {
            effect.stopping = owner.getWorldObj()
                .getTotalWorldTime();
        }
    }

    private static void remove(TileEntity owner) {
        FxMovingStructure effect = ACTIVE.remove(owner);
        if (effect != null) effect.release(owner.getWorldObj());
    }

    public static boolean hidden(IBlockAccess view, Block block, int x, int y, int z) {
        for (Part part : visible) {
            if (!part.contains(x, y, z) || part.mask.get(pack(x, y, z)) != block) continue;
            // Keep independent block views (previews and the moving mesh itself) intact.
            return view instanceof ChunkCache || view == part.mesh.view.source
                || view != null && view.getClass()
                    .getName()
                    .endsWith(".WorldSlice");
        }
        return false;
    }

    private static long pack(int x, int y, int z) {
        return ((long) x & 0x3ffffffL) << 38 | ((long) z & 0x3ffffffL) << 12 | (y & 0xfff);
    }

    private static void publish() {
        List<Part> masks = new ArrayList<>();
        for (FxMovingStructure effect : ACTIVE.values()) {
            if (effect.start >= 0) masks.addAll(effect.parts);
        }
        visible = masks.toArray(new Part[0]);
    }

    static void clear() {
        var effects = new IdentityHashMap<>(ACTIVE);
        ACTIVE.clear();
        visible = new Part[0];
        effects.forEach((owner, effect) -> effect.release(owner.getWorldObj()));
    }

    private void release(World world) {
        if (start >= 0) publish();
        for (Part part : parts) {
            if (start >= 0 && world != null) part.refresh(world);
            part.mesh.release();
        }
    }

    static void render(RenderWorldLastEvent event) {
        if (ACTIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        Entity camera = mc.renderViewEntity;
        World world = mc.theWorld;
        if (world == null || camera == null) return;
        long tick = world.getTotalWorldTime();
        double now = tick + (double) event.partialTicks;
        double x = camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * event.partialTicks;
        double y = camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * event.partialTicks;
        double z = camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * event.partialTicks;
        long deadline = System.nanoTime() + COMPILE_BUDGET_NS;
        GL11.glPushAttrib(
            GL11.GL_ENABLE_BIT | GL11.GL_DEPTH_BUFFER_BIT
                | GL11.GL_COLOR_BUFFER_BIT
                | GL11.GL_CURRENT_BIT
                | GL11.GL_TEXTURE_BIT
                | GL11.GL_POLYGON_BIT
                | GL11.GL_LIGHTING_BIT);
        try {
            for (var it = ACTIVE.entrySet()
                .iterator(); it.hasNext();) {
                var entry = it.next();
                TileEntity owner = entry.getKey();
                FxMovingStructure effect = entry.getValue();
                if (owner.isInvalid() || owner.getWorldObj() != world
                    || world.getTileEntity(owner.xCoord, owner.yCoord, owner.zCoord) != owner
                    || effect.stopping >= 0 && (effect.start < 0 || tick - effect.stopping >= STOP_TICKS)) {
                    it.remove();
                    effect.release(owner.getWorldObj());
                    continue;
                }
                if (effect.start < 0 && !effect.prepare(world, tick, deadline)) continue;
                FxStructureDeployment.prepareStructureRendering(mc);
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                double elapsed = Math.max(0, (effect.stopping < 0 ? now : effect.stopping) - effect.start);
                double fade = effect.stopping < 0 ? 0 : Math.min(1, (now - effect.stopping) / STOP_TICKS);
                double settle = fade * fade * (3 - 2 * fade);
                for (var part : effect.parts) part.draw(x, y, z, elapsed, settle);
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    private boolean prepare(World world, long tick, long deadline) {
        if (tick < retryAfter) return false;
        for (var part : parts) {
            if (System.nanoTime() > deadline) return false;
            if (!part.prepare(world)) {
                retryAfter = tick + 10;
                return false;
            }
            if (!part.mesh.compile(deadline - System.nanoTime())) return false;
        }
        // Only hide static geometry once every replacement is ready to be drawn.
        start = tick;
        publish();
        for (var part : parts) part.refresh(world);
        return true;
    }

    /** Mesh coordinates are local to the block corner at the supplied origin. */
    @SideOnly(Side.CLIENT)
    abstract static class Part {

        private final int cx, cy, cz;
        private final FxBlockMesh mesh = new FxBlockMesh();
        private final Long2ObjectOpenHashMap<Block> mask = new Long2ObjectOpenHashMap<>();
        private IntArrayList xs = new IntArrayList(), ys = new IntArrayList(), zs = new IntArrayList();
        private int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        private int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        Part(int x, int y, int z) {
            cx = x;
            cy = y;
            cz = z;
        }

        final void add(int x, int y, int z) {
            xs.add(x);
            ys.add(y);
            zs.add(z);
            minX = Math.min(x, minX);
            minY = Math.min(y, minY);
            minZ = Math.min(z, minZ);
            maxX = Math.max(x, maxX);
            maxY = Math.max(y, maxY);
            maxZ = Math.max(z, maxZ);
        }

        private boolean contains(int x, int y, int z) {
            return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
        }

        private boolean prepare(World world) {
            if (xs == null) return true;
            for (int i = 0; i < xs.size(); i++) {
                int x = xs.getInt(i), y = ys.getInt(i), z = zs.getInt(i);
                if (!world.blockExists(x, y, z)) return false;
                Block block = world.getBlock(x, y, z);
                if (block == Blocks.air) return false;
                mask.put(pack(x, y, z), block);
            }
            mesh.beginPreparation(this, world, xs.toIntArray(), ys.toIntArray(), zs.toIntArray(), cx, cy, cz, 4);
            for (int i = 0; i < xs.size(); i++) mesh.addCell(i);
            xs = ys = zs = null;
            return true;
        }

        private void refresh(World world) {
            world.markBlockRangeForRenderUpdate(minX, minY, minZ, maxX, maxY, maxZ);
        }

        private void draw(double x, double y, double z, double elapsed, double settle) {
            GL11.glPushMatrix();
            try {
                GL11.glTranslated(cx - x, cy - y, cz - z);
                transform(elapsed, settle);
                mesh.draw();
            } finally {
                GL11.glPopMatrix();
            }
        }

        abstract void transform(double elapsed, double settle);
    }
}
