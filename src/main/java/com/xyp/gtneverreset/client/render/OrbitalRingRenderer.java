package com.xyp.gtneverreset.client.render;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraftforge.client.event.RenderWorldLastEvent;
import net.minecraftforge.client.event.TextureStitchEvent;
import net.minecraftforge.event.world.WorldEvent;

import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.common.machine.multiblock.OrbitalRingController;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;
import com.xyp.gtnrlib.client.fx.world.FxOrbitalStructure;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import it.unimi.dsi.fastutil.ints.IntArrayList;

@SideOnly(Side.CLIENT)
public final class OrbitalRingRenderer {

    public static final OrbitalRingRenderer INSTANCE = new OrbitalRingRenderer();
    private static final long COMPILE_BUDGET_NS = 2_000_000L;
    private static final int PIVOT_COLUMN = 76, PIVOT_ROW = 44, PIVOT_DEPTH = 46;
    private static final int PLANET_RADIUS_SQUARED = 103;
    private static final int CYLINDER_TOP_ROW = 65, CYLINDER_INNER_EDGE = 40;
    private static final int CYLINDER_AXIS_X = 52, CYLINDER_AXIS_ROW = 78;
    private static final int ARMOR_PERIOD = 60 * 20;
    private static final int PLANET_PERIOD = 20 * 20;
    private static final int DISK_PERIOD = -12 * 20;
    private static final int CYLINDER_PERIOD = 16 * 20;
    private final Map<OrbitalRingController, RingAnimation> animations = new IdentityHashMap<>();
    private int nextCompile;

    private OrbitalRingRenderer() {}

    public void track(OrbitalRingController controller) {
        animations.putIfAbsent(controller, null);
    }

    @SubscribeEvent
    public void onRender(RenderWorldLastEvent event) {
        if (animations.isEmpty()) return;
        Minecraft minecraft = Minecraft.getMinecraft();
        Entity camera = minecraft.renderViewEntity;
        if (camera == null || minecraft.theWorld == null) return;
        float partial = event.partialTicks;
        double cx = camera.lastTickPosX + (camera.posX - camera.lastTickPosX) * partial;
        double cy = camera.lastTickPosY + (camera.posY - camera.lastTickPosY) * partial;
        double cz = camera.lastTickPosZ + (camera.posZ - camera.lastTickPosZ) * partial;
        List<OrbitalRingController> pending = null;
        var iterator = animations.entrySet()
            .iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            OrbitalRingController controller = entry.getKey();
            IGregTechTileEntity tile = controller.getBaseMetaTileEntity();
            RingAnimation animation = entry.getValue();
            if (!controller.isRotating() || tile == null
                || tile.isDead()
                || tile.getWorld() != minecraft.theWorld
                || tile.getMetaTileEntity() != controller
                || minecraft.theWorld.getTileEntity(tile.getXCoord(), tile.getYCoord(), tile.getZCoord()) != tile) {
                if (animation != null) animation.mesh.release();
                iterator.remove();
                continue;
            }
            if (animation != null && animation.facing != controller.getExtendedFacing()) {
                animation.mesh.release();
                entry.setValue(null);
                animation = null;
            }
            if (animation == null || !animation.mesh.isVisible()) {
                if (pending == null) pending = new ArrayList<>();
                pending.add(controller);
            } else animation.mesh.render(minecraft, cx, cy, cz, partial, 0);
        }
        if (pending == null) return;
        // One frame budget for all rings. Rotate the first candidate so a large or unloaded ring cannot starve peers.
        long deadline = System.nanoTime() + COMPILE_BUDGET_NS;
        int size = pending.size();
        nextCompile %= size;
        for (int i = 0; i < size && System.nanoTime() < deadline; i++) {
            var controller = pending.get((i + nextCompile) % size);
            var animation = animations.get(controller);
            if (animation == null) {
                ExtendedFacing facing = controller.getExtendedFacing();
                animation = new RingAnimation(facing, Layout.create(controller.getBaseMetaTileEntity(), facing));
                animations.put(controller, animation);
            }
            long remaining = deadline - System.nanoTime();
            if (remaining > 0) animation.mesh.render(minecraft, cx, cy, cz, partial, remaining);
        }
        nextCompile++;
    }

    @SubscribeEvent
    public void onTextureReload(TextureStitchEvent.Pre event) {
        animations.replaceAll((controller, animation) -> {
            if (animation != null) animation.mesh.release();
            return null;
        });
    }

    @SubscribeEvent
    public void onUnload(WorldEvent.Unload event) {
        if (!event.world.isRemote) return;
        animations.entrySet()
            .removeIf(entry -> {
                IGregTechTileEntity tile = entry.getKey()
                    .getBaseMetaTileEntity();
                if (tile != null && tile.getWorld() != event.world) return false;
                if (entry.getValue() != null) entry.getValue().mesh.release();
                return true;
            });
    }

    private record RingAnimation(ExtendedFacing facing, FxOrbitalStructure mesh) {}

    private static final class Layout {

        private static final IntArrayList ARMOR = new IntArrayList();
        private static final IntArrayList PLANET = new IntArrayList();
        private static final IntArrayList DISK = new IntArrayList();
        private static final IntArrayList LEFT_CYLINDER = new IntArrayList();
        private static final IntArrayList RIGHT_CYLINDER = new IntArrayList();
        private static final int[] PIVOT = new int[3];

        static {
            String[][] shape = MultiblockStructureLoader.load("orbital_ring");
            for (int y = 0; y < shape.length; y++) {
                for (int z = 0; z < shape[y].length; z++) {
                    String row = shape[y][z];
                    for (int x = 0; x < row.length(); x++) {
                        char symbol = row.charAt(x);
                        if (symbol == '~') {
                            PIVOT[0] = PIVOT_COLUMN - x;
                            PIVOT[1] = PIVOT_ROW - y;
                            PIVOT[2] = PIVOT_DEPTH - z;
                        }
                        if (!Character.isLowerCase(symbol) && !Character.isDigit(symbol)) continue;
                        int dx = x - PIVOT_COLUMN, dy = y - PIVOT_ROW, dz = z - PIVOT_DEPTH;
                        IntArrayList part;
                        if (Character.isLowerCase(symbol)) {
                            part = dx * dx + dy * dy + dz * dz <= PLANET_RADIUS_SQUARED ? PLANET : DISK;
                        } else if (y >= CYLINDER_TOP_ROW && Math.abs(dx) >= CYLINDER_INNER_EDGE) {
                            part = dx < 0 ? LEFT_CYLINDER : RIGHT_CYLINDER;
                        } else {
                            part = ARMOR;
                        }
                        part.add(dx);
                        part.add(dy);
                        part.add(dz);
                    }
                }
            }
        }

        private static FxOrbitalStructure create(IGregTechTileEntity tile, ExtendedFacing facing) {
            int[] pivot = new int[3];
            facing.getWorldOffset(PIVOT, pivot);
            pivot[0] += tile.getXCoord();
            pivot[1] += tile.getYCoord();
            pivot[2] += tile.getZCoord();
            FxOrbitalStructure structure = new FxOrbitalStructure(tile.getWorld(), pivot[0], pivot[1], pivot[2]);
            // StructureLib's local Y axis points down. The disk normal follows the tilt of the built ring.
            double[] forward = { 0, 0, 1 };
            add(structure, facing, pivot, ARMOR, forward, ARMOR_PERIOD);
            int dy = CYLINDER_AXIS_ROW - PIVOT_ROW;
            add(structure, facing, pivot, LEFT_CYLINDER, forward, CYLINDER_PERIOD, -CYLINDER_AXIS_X, dy);
            add(structure, facing, pivot, RIGHT_CYLINDER, forward, -CYLINDER_PERIOD, CYLINDER_AXIS_X, dy);
            add(structure, facing, pivot, PLANET, new double[] { 0, -1, 0 }, PLANET_PERIOD);
            double[] diskAxis = add(structure, facing, pivot, DISK, new double[] { -.43, -1, -.20 }, DISK_PERIOD);
            structure.addTrail(diskAxis, 16, DISK_PERIOD / 2, 0, 0xff690e);
            structure.addTrail(diskAxis, 16, DISK_PERIOD / 2, Math.PI, 0x13bfff);
            return structure;
        }

        private static double[] add(FxOrbitalStructure structure, ExtendedFacing facing, int[] pivot, IntArrayList part,
            double[] localAxis, int periodTicks) {
            return add(structure, facing, pivot, part, localAxis, periodTicks, 0, 0);
        }

        private static double[] add(FxOrbitalStructure structure, ExtendedFacing facing, int[] pivot, IntArrayList part,
            double[] localAxis, int periodTicks, int dx, int dy) {
            int count = part.size() / 3;
            int[] xs = new int[count], ys = new int[count], zs = new int[count];
            int[] local = new int[3], offset = new int[3];
            for (int i = 0; i < count; i++) {
                for (int axis = 0; axis < 3; axis++) local[axis] = part.getInt(3 * i + axis);
                facing.getWorldOffset(local, offset);
                xs[i] = pivot[0] + offset[0];
                ys[i] = pivot[1] + offset[1];
                zs[i] = pivot[2] + offset[2];
            }
            double[] axis = new double[3];
            facing.getWorldOffset(localAxis, axis);
            facing.getWorldOffset(new int[] { dx, dy, 0 }, offset);
            structure.addPart(xs, ys, zs, axis, periodTicks, offset[0], offset[1], offset[2]);
            return axis;
        }
    }
}
