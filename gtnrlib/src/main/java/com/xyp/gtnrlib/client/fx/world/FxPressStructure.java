package com.xyp.gtnrlib.client.fx.world;

import java.util.ArrayList;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import net.minecraft.tileentity.TileEntity;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Two offset vertical strokes, with the top of each hydraulic ram fixed to the frame. */
@SideOnly(Side.CLIENT)
public final class FxPressStructure extends FxRotatingStructure {

    private static final int CYCLE_TICKS = 48;
    private static final int[] UP = { 0, 1, 0 };
    private final Press main, side;

    /** Inclusive bounds in the upright layout, with height measured from the bottom. */
    public record Region(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {}

    public static void updatePresses(TileEntity owner, Object orientation, boolean running,
        Supplier<FxPressStructure> layout) {
        track(owner, orientation, running, 1, layout);
    }

    public FxPressStructure(TileEntity owner, Object facing, BiConsumer<int[], int[]> transform, String[][] layout,
        int controllerX, int controllerY, int controllerZ, Region mainHead, Region mainShaft, Region sideHead,
        Region sideShaft) {
        super(facing, new ArrayList<>(4));
        int[] local = new int[3], offset = new int[3];
        for (Region region : new Region[] { mainHead, mainShaft, sideHead, sideShaft }) {
            int top = layout.length - 1 - region.maxY;
            int bottom = layout.length - 1 - region.minY;
            Rotor part = new Rotor(owner.xCoord, owner.yCoord + controllerY - top + 1, owner.zCoord, UP, 0);
            rotors.add(part);
            for (int row = top; row <= bottom; row++) {
                local[1] = row - controllerY;
                for (int z = region.minZ; z <= region.maxZ; z++) {
                    local[2] = z - controllerZ;
                    String line = layout[row][z];
                    for (int x = region.minX; x <= region.maxX; x++) {
                        char cell = line.charAt(x);
                        if (cell == ' ' || cell == '~') continue;
                        local[0] = x - controllerX;
                        transform.accept(local, offset);
                        part.add(owner.xCoord + offset[0], owner.yCoord + offset[1], owner.zCoord + offset[2]);
                    }
                }
            }
        }
        main = new Press(rotors.get(0), rotors.get(1), mainShaft.maxY - mainShaft.minY + 1);
        side = new Press(rotors.get(2), rotors.get(3), sideShaft.maxY - sideShaft.minY + 1);
    }

    @Override
    void draw(double x, double y, double z, double now) {
        double tick = Math.max(0, (stopping < 0 ? now : stopping) - start) % CYCLE_TICKS;
        double amplitude = stopping < 0 ? 1 : 1 - smooth(Math.min(1, (now - stopping) / stopTicks()));
        main.draw(x, y, z, mainStroke(tick) * amplitude);
        side.draw(x, y, z, sideStroke(tick) * amplitude);
    }

    private static double mainStroke(double tick) {
        if (tick < 15) return 5 * smooth(tick / 15);
        if (tick < 24) {
            double fall = (tick - 15) / 9;
            return 5 - 6 * fall * fall;
        }
        if (tick < 29) return -1;
        if (tick < 41) return -1 + smooth((tick - 29) / 12);
        return 0;
    }

    private static double sideStroke(double tick) {
        if (tick < 3) return 0;
        if (tick < 11) return -5 * smooth((tick - 3) / 8);
        if (tick < 14) return -5;
        if (tick < 27) return -5 * (1 - smooth((tick - 14) / 13));
        return 0;
    }

    private static double smooth(double t) {
        return t * t * (3 - 2 * t);
    }

    private record Press(Rotor head, Rotor shaft, int height) {

        void draw(double x, double y, double z, double travel) {
            head.drawVertical(x, y, z, travel, 1);
            shaft.drawVertical(x, y, z, 0, 1 - travel / height);
        }
    }
}
