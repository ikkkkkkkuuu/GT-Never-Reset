package com.xyp.gtnrlib.client.fx.world;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import net.minecraft.block.Block;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.IBlockAccess;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** A pair of rotating shells about the local width axis. */
@SideOnly(Side.CLIENT)
public final class FxRotatingStructure {

    private FxRotatingStructure() {}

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

    public static void update(TileEntity owner, Object orientation, boolean running, Supplier<List<Rotor>> layout) {
        FxMovingStructure.update(owner, orientation, running, layout);
    }

    public static boolean hidden(IBlockAccess view, Block block, int x, int y, int z) {
        return FxMovingStructure.hidden(view, block, x, y, z);
    }

    /** Inclusive axial distances and the minimum radius of the shell, in blocks. */
    public record Band(int first, int last, int innerRadius, float degreesPerTick) {}

    @SideOnly(Side.CLIENT)
    public static final class Rotor extends FxMovingStructure.Part {

        private final int ax, ay, az;
        private final float degreesPerTick;

        private Rotor(int x, int y, int z, int[] axis, float degreesPerTick) {
            super(x, y, z);
            ax = axis[0];
            ay = axis[1];
            az = axis[2];
            this.degreesPerTick = degreesPerTick;
        }

        @Override
        void transform(double elapsed, double settle) {
            double angle = elapsed * degreesPerTick % 360;
            double target = Math.rint(angle / 90.0) * 90.0;
            GL11.glTranslated(.5, .5, .5);
            GL11.glRotatef((float) (angle + (target - angle) * settle), ax, ay, az);
            GL11.glTranslated(-.5, -.5, -.5);
        }
    }
}
