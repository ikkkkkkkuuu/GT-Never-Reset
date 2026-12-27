package com.xyp.gtnrlib.client.fx.world;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Supplier;

import net.minecraft.tileentity.TileEntity;

import org.lwjgl.opengl.GL11;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/** Two offset vertical strokes, with the top of each hydraulic ram fixed to the frame. */
@SideOnly(Side.CLIENT)
public final class FxPressStructure extends FxMovingStructure.Part {

    private static final int CYCLE_TICKS = 48;
    private final boolean secondary;
    private final int shaftHeight;

    private FxPressStructure(TileEntity owner, int anchorY, boolean secondary, int shaftHeight) {
        super(owner.xCoord, anchorY, owner.zCoord);
        this.secondary = secondary;
        this.shaftHeight = shaftHeight;
    }

    public static void update(TileEntity owner, Object orientation, boolean running,
        Supplier<List<FxPressStructure>> layout) {
        FxMovingStructure.update(owner, orientation, running, layout);
    }

    /** Inclusive bounds in the upright layout, with height measured from the bottom. */
    public record Region(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {}

    public static List<FxPressStructure> twinPress(TileEntity owner, String[][] layout, int controllerX,
        int controllerY, int controllerZ, BiConsumer<int[], int[]> transform, Region mainHead, Region mainShaft,
        Region sideHead, Region sideShaft) {
        int[] local = new int[3], offset = new int[3];
        Region[] regions = { mainHead, mainShaft, sideHead, sideShaft };
        FxPressStructure[] parts = new FxPressStructure[regions.length];
        for (int i = 0; i < regions.length; i++) {
            Region region = regions[i];
            int top = layout.length - 1 - region.maxY;
            int bottom = layout.length - 1 - region.minY;
            int shaftHeight = region == mainShaft || region == sideShaft ? bottom - top + 1 : 0;
            FxPressStructure part = new FxPressStructure(
                owner,
                owner.yCoord + controllerY - top + 1,
                i >= 2,
                shaftHeight);
            parts[i] = part;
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
        return List.of(parts);
    }

    @Override
    void transform(double elapsed, double settle) {
        double tick = elapsed % CYCLE_TICKS;
        double travel = (secondary ? sideStroke(tick) : mainStroke(tick)) * (1 - settle);
        if (shaftHeight == 0) {
            GL11.glTranslated(0, travel, 0);
        } else {
            GL11.glScaled(1, 1 - travel / shaftHeight, 1);
        }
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
}
