package com.xyp.gtnrlib.client.fx.world;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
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

import com.xyp.gtnrlib.utils.Vec3d;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

/** Rigid rotors baked from actual world blocks. Collision, inventories and structure checks stay in the world. */
@SideOnly(Side.CLIENT)
public class FxRotatingStructure {

    private static final long COMPILE_BUDGET_NS = 4_000_000L;
    private static final int STOP_TICKS = 16;
    private static final Map<TileEntity, FxRotatingStructure> ACTIVE = new IdentityHashMap<>();
    // Chunk workers only read completed, immutable masks. They never touch a world or an OpenGL list here.
    private static volatile Long2ObjectOpenHashMap<Rotor> visible = new Long2ObjectOpenHashMap<>();

    private final Object orientation;
    final List<Rotor> rotors;
    long start = -1, stopping = -1;
    float load;
    private long retryAfter;

    FxRotatingStructure(Object orientation, List<Rotor> rotors) {
        this.orientation = orientation;
        this.rotors = rotors;
    }

    /**
     * Pairs left and right rotors about the width axis of a [height][depth][width] layout. The hub is
     * directly behind the controller. Transform local block offsets using the same alignment as construction.
     */
    public static List<Rotor> mirroredRotors(TileEntity owner, String[][] layout, int controllerX, int controllerY,
        int hubDepth, BiConsumer<int[], int[]> transform, Band... bands) {
        int[] offset = new int[3], axis = new int[3], local = new int[3];
        transform.accept(new int[] { 1, 0, 0 }, axis);
        transform.accept(new int[] { 0, 0, hubDepth }, offset);
        int cx = owner.xCoord + offset[0], cy = owner.yCoord + offset[1], cz = owner.zCoord + offset[2];
        List<Rotor> rotors = new ArrayList<>(2 * bands.length);
        for (Band band : bands) {
            for (int side : new int[] { -1, 1 }) {
                Rotor rotor = new Rotor(cx, cy, cz, axis, -side * band.degreesPerTick);
                rotors.add(rotor);
                for (int y = 0; y < layout.length; y++) {
                    local[1] = y - controllerY;
                    for (int z = 0; z < layout[y].length; z++) {
                        local[2] = z;
                        int radiusSquared = local[1] * local[1] + (z - hubDepth) * (z - hubDepth);
                        if (radiusSquared < band.innerRadius * band.innerRadius) continue;
                        String row = layout[y][z];
                        for (int d = band.first; d <= band.last; d++) {
                            local[0] = d * side;
                            if (row.charAt(controllerX + local[0]) == ' ') continue;
                            transform.accept(local, offset);
                            rotor.add(owner.xCoord + offset[0], owner.yCoord + offset[1], owner.zCoord + offset[2]);
                        }
                    }
                }
            }
        }
        return rotors;
    }

    /** Cylinders parallel to the depth axis. The same facing transform positions both the hubs and their shells. */
    public static List<Rotor> depthRollers(TileEntity owner, String[][] layout, int controllerX, int controllerY,
        int controllerZ, BiConsumer<int[], int[]> transform, Roller... rollers) {
        int[] offset = new int[3], axis = new int[3], local = new int[3];
        transform.accept(new int[] { 0, 0, 1 }, axis);
        List<Rotor> rotors = new ArrayList<>(rollers.length);
        for (Roller roller : rollers) {
            int row = layout.length - 1 - roller.centerY;
            local[0] = roller.centerX - controllerX;
            local[1] = row - controllerY;
            local[2] = roller.firstZ - controllerZ;
            transform.accept(local, offset);
            Rotor rotor = new Rotor(
                owner.xCoord + offset[0],
                owner.yCoord + offset[1],
                owner.zCoord + offset[2],
                axis,
                roller.degreesPerTick);
            rotors.add(rotor);
            int radius = (int) Math.sqrt(roller.radiusSquared);
            for (int dy = -radius; dy <= radius; dy++) {
                local[1] = row + dy - controllerY;
                for (int z = roller.firstZ; z <= roller.lastZ; z++) {
                    local[2] = z - controllerZ;
                    String line = layout[row + dy][z];
                    for (int dx = -radius; dx <= radius; dx++) {
                        if (dx * dx + dy * dy > roller.radiusSquared) continue;
                        char cell = line.charAt(roller.centerX + dx);
                        if (cell == ' ' || cell == '~') continue;
                        local[0] = roller.centerX + dx - controllerX;
                        transform.accept(local, offset);
                        rotor.add(owner.xCoord + offset[0], owner.yCoord + offset[1], owner.zCoord + offset[2]);
                    }
                }
            }
        }
        return rotors;
    }

    /** Call from the owner's client tick. Layout and meshes are built only when the owner starts or turns. */
    public static void update(TileEntity owner, Object orientation, boolean running, Supplier<List<Rotor>> layout) {
        track(owner, orientation, running, 1, () -> new FxRotatingStructure(orientation, layout.get()));
    }

    static void track(TileEntity owner, Object orientation, boolean running, float load,
        Supplier<? extends FxRotatingStructure> layout) {
        FxRotatingStructure effect = ACTIVE.get(owner);
        if (effect != null && effect.orientation != orientation) {
            remove(owner);
            effect = null;
        }
        if (effect == null) {
            if (!running) return;
            effect = layout.get();
            ACTIVE.put(owner, effect);
        }
        if (running) {
            effect.load = load;
            effect.stopping = -1;
        } else if (effect.stopping < 0) {
            effect.stopping = owner.getWorldObj()
                .getTotalWorldTime();
        }
    }

    private static void remove(TileEntity owner) {
        FxRotatingStructure effect = ACTIVE.remove(owner);
        if (effect != null) effect.release(owner.getWorldObj());
    }

    public static boolean hidden(IBlockAccess view, Block block, int x, int y, int z) {
        var masks = visible;
        if (masks.isEmpty()) return false;
        long key = pack(x, y, z);
        Rotor rotor = masks.get(key);
        if (rotor == null || rotor.mask.get(key) != block) return false;
        // Keep independent block views (previews and the rotating mesh itself) intact.
        return view instanceof ChunkCache || view == rotor.mesh.view.source
            || view != null && view.getClass()
                .getName()
                .endsWith(".WorldSlice");
    }

    private static long pack(int x, int y, int z) {
        return ((long) x & 0x3ffffffL) << 38 | ((long) z & 0x3ffffffL) << 12 | (y & 0xfff);
    }

    private static void publish() {
        var masks = new Long2ObjectOpenHashMap<Rotor>();
        for (FxRotatingStructure effect : ACTIVE.values()) {
            if (effect.start < 0) continue;
            for (Rotor rotor : effect.rotors) {
                for (var it = rotor.mask.keySet()
                    .iterator(); it.hasNext();) masks.put(it.nextLong(), rotor);
            }
        }
        visible = masks;
    }

    static void clear() {
        var effects = new IdentityHashMap<>(ACTIVE);
        ACTIVE.clear();
        visible = new Long2ObjectOpenHashMap<>();
        effects.forEach((owner, effect) -> effect.release(owner.getWorldObj()));
    }

    private void release(World world) {
        if (start >= 0) publish();
        for (Rotor rotor : rotors) {
            if (start >= 0 && world != null) rotor.refresh(world);
            rotor.mesh.release();
        }
    }

    static void render(RenderWorldLastEvent event) {
        if (ACTIVE.isEmpty()) return;
        Minecraft mc = Minecraft.getMinecraft();
        Entity camera = mc.renderViewEntity;
        World world = mc.theWorld;
        if (world == null || camera == null) return;
        FxCamera.capture();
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
                FxRotatingStructure effect = entry.getValue();
                if (owner.isInvalid() || owner.getWorldObj() != world
                    || world.getTileEntity(owner.xCoord, owner.yCoord, owner.zCoord) != owner
                    || effect.stopping >= 0 && tick - effect.stopping >= effect.stopTicks()) {
                    it.remove();
                    effect.release(owner.getWorldObj());
                    continue;
                }
                if (effect.start < 0 && !effect.prepare(world, tick, deadline)) continue;
                FxStructureDeployment.prepareStructureRendering(mc);
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                effect.draw(x, y, z, now);
            }
        } finally {
            GL11.glPopAttrib();
        }
    }

    private boolean prepare(World world, long tick, long deadline) {
        if (tick < retryAfter) return false;
        for (var rotor : rotors) {
            if (System.nanoTime() > deadline) return false;
            if (!rotor.prepare(world)) {
                retryAfter = tick + 10;
                return false;
            }
            if (!rotor.mesh.compile(deadline - System.nanoTime())) return false;
        }
        // Only hide static geometry once every replacement is ready to be drawn.
        start = tick;
        publish();
        for (var rotor : rotors) rotor.refresh(world);
        return true;
    }

    int stopTicks() {
        return start < 0 ? 0 : STOP_TICKS;
    }

    void draw(double x, double y, double z, double now) {
        for (var rotor : rotors) rotor.draw(x, y, z, angle(now, rotor.degreesPerTick));
    }

    private float angle(double now, float speed) {
        double elapsed = Math.max(0, (stopping < 0 ? now : stopping) - start);
        double angle = elapsed * speed % 360;
        if (stopping < 0) return (float) angle;
        double fraction = Math.min(1, (now - stopping) / STOP_TICKS);
        // Align with the nearest symmetric quarter turn as the rotor slows down.
        double target = Math.rint(angle / 90.0) * 90.0;
        return (float) (angle + (target - angle) * fraction * fraction * (3 - 2 * fraction));
    }

    /** Inclusive axial distances and the minimum radius of the shell, in blocks. */
    public record Band(int first, int last, int innerRadius, float degreesPerTick) {}

    /** Zero-based layout coordinates with Y measured from the bottom. Both depth limits are inclusive. */
    public record Roller(int centerX, int centerY, int firstZ, int lastZ, int radiusSquared, float degreesPerTick) {}

    /** World-space block coordinates. The pivot passes through the center of the supplied hub block. */
    @SideOnly(Side.CLIENT)
    public static final class Rotor {

        private final int cx, cy, cz, ax, ay, az;
        private final Vec3d pivot;
        private double radius;
        private final float degreesPerTick;
        private final FxBlockMesh mesh = new FxBlockMesh();
        private final Long2ObjectOpenHashMap<Block> mask = new Long2ObjectOpenHashMap<>();
        private IntArrayList xs = new IntArrayList(), ys = new IntArrayList(), zs = new IntArrayList();
        private int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        private int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        Rotor(int x, int y, int z, int[] axis, float degreesPerTick) {
            cx = x;
            cy = y;
            cz = z;
            pivot = new Vec3d(x + .5, y + .5, z + .5);
            ax = axis[0];
            ay = axis[1];
            az = axis[2];
            this.degreesPerTick = degreesPerTick;
        }

        void add(int x, int y, int z) {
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

        private boolean prepare(World world) {
            if (xs == null) return true;
            for (int i = 0; i < xs.size(); i++) {
                int x = xs.getInt(i), y = ys.getInt(i), z = zs.getInt(i);
                if (!world.blockExists(x, y, z)) return false;
                Block block = world.getBlock(x, y, z);
                if (block == Blocks.air) return false;
                mask.put(pack(x, y, z), block);
            }
            int[] xx = xs.toIntArray(), yy = ys.toIntArray(), zz = zs.toIntArray();
            radius = FxCamera.rotationRadius(cx, cy, cz, xx, yy, zz);
            mesh.beginPreparation(this, world, xx, yy, zz, cx, cy, cz, 4);
            for (int i = 0; i < xs.size(); i++) mesh.addCell(i);
            xs = ys = zs = null;
            return true;
        }

        private void refresh(World world) {
            world.markBlockRangeForRenderUpdate(minX, minY, minZ, maxX, maxY, maxZ);
        }

        /** Vertical travel about the mesh origin, so a cylinder can extend from a fixed upper end. */
        void drawVertical(double x, double y, double z, double travel, double scale) {
            GL11.glPushMatrix();
            try {
                GL11.glTranslated(cx - x, cy - y + travel, cz - z);
                if (scale != 1) GL11.glScaled(1, scale, 1);
                mesh.draw();
            } finally {
                GL11.glPopMatrix();
            }
        }

        void draw(double x, double y, double z, float angle) {
            if (!FxCamera.inView(pivot, radius)) return;
            draw(x, y, z, angle, 0, 0, 1);
        }

        void draw(double x, double y, double z, float angle, double armX, double armZ, double extension) {
            GL11.glPushMatrix();
            try {
                GL11.glTranslated(cx + .5 - x, cy + .5 - y, cz + .5 - z);
                GL11.glRotatef(angle, ax, ay, az);
                if (extension != 1) {
                    GL11.glTranslated(armX * (1 - extension), 0, armZ * (1 - extension));
                    GL11.glScaled(armX == 0 ? 1 : extension, 1, armZ == 0 ? 1 : extension);
                }
                GL11.glTranslated(-.5, -.5, -.5);
                mesh.draw();
            } finally {
                GL11.glPopMatrix();
            }
        }
    }
}
