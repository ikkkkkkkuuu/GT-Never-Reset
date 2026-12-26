package com.xyp.gtneverreset.client.projector;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraftforge.common.util.ForgeDirection;

import org.lwjgl.input.Keyboard;

import com.github.bsideup.jabel.Desugar;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorPlan.Grid;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

@SideOnly(Side.CLIENT)
final class ProjectorPlacementHistory {

    private static final int CAPACITY = 101;
    private final List<Placement> steps = new ArrayList<>();
    private int cursor, inventorySlot, machine, dimension;
    private boolean dragging;

    void reset() {
        steps.clear();
        cursor = -1;
        dragging = false;
    }

    void observe(int slot, ProjectorPlan plan) {
        var player = Minecraft.getMinecraft().thePlayer;
        if (player == null || !plan.hasMachine() || plan.state == ProjectorPlan.State.ANCHORED) {
            reset();
            return;
        }
        int index = slot == 0 ? player.inventory.currentItem + 1 : slot;
        if (index != inventorySlot || machine != plan.machine || dimension != player.dimension) reset();
        inventorySlot = index;
        dimension = player.dimension;
        machine = plan.machine;
        if (dragging) return;
        Placement next = Placement.read(plan);
        if (!steps.isEmpty() && next.equals(steps.get(cursor))) return;
        if (cursor + 1 < steps.size()) steps.subList(cursor + 1, steps.size())
            .clear();
        if (steps.size() == CAPACITY) steps.remove(0);
        steps.add(next);
        cursor = steps.size() - 1;
    }

    void dragging(boolean active) {
        dragging = active;
    }

    static boolean shortcut(int key) {
        return GuiScreen.isCtrlKeyDown() && (key == Keyboard.KEY_Z || key == Keyboard.KEY_Y);
    }

    boolean move(int slot, ProjectorPlan draft, boolean forward) {
        observe(slot, draft);
        int target = cursor + (forward ? 1 : -1);
        if (dragging || target < 0 || target >= steps.size()) return false;
        steps.get(target)
            .restore(draft);
        cursor = target;
        return true;
    }

    @Desugar
    private record Placement(ProjectorPlan.State state, int dimension, ExtendedFacing facing, boolean ground,
        boolean centered, boolean array, boolean mapHatches, Axis east, Axis up, Axis south) {

        static Placement read(ProjectorPlan plan) {
            return new Placement(
                plan.state,
                plan.dimension,
                plan.facing,
                plan.groundSnap,
                plan.centerPivot,
                plan.batchProjection,
                plan.batch.copyHatches,
                Axis.read(plan, ForgeDirection.EAST, plan.x, plan.eastOffset, 0),
                Axis.read(plan, ForgeDirection.UP, plan.y, plan.verticalOffset, 1),
                Axis.read(plan, ForgeDirection.SOUTH, plan.z, plan.southOffset, 2));
        }

        void restore(ProjectorPlan plan) {
            plan.state = state;
            plan.dimension = dimension;
            plan.facing = facing;
            plan.groundSnap = ground;
            plan.centerPivot = centered;
            plan.batchProjection = array;
            plan.batch.copyHatches = mapHatches;
            plan.x = east.coordinate;
            plan.eastOffset = east.offset;
            plan.y = up.coordinate;
            plan.verticalOffset = up.offset;
            plan.z = south.coordinate;
            plan.southOffset = south.offset;
            east.restore(plan, ForgeDirection.EAST, 0);
            up.restore(plan, ForgeDirection.UP, 1);
            south.restore(plan, ForgeDirection.SOUTH, 2);
        }
    }

    @Desugar
    private record Axis(int coordinate, int offset, Grid mode, int lower, int upper, int gap) {

        static Axis read(ProjectorPlan plan, ForgeDirection direction, int position, int offset, int axis) {
            return new Axis(
                position,
                offset,
                plan.grid[axis],
                plan.batch.additional(direction.getOpposite()),
                plan.batch.additional(direction),
                plan.batch.gap(direction));
        }

        void restore(ProjectorPlan plan, ForgeDirection direction, int index) {
            plan.grid[index] = mode;
            plan.batch.setAdditional(direction, upper);
            plan.batch.setAdditional(direction.getOpposite(), lower);
            plan.batch.setGap(direction, gap);
        }
    }
}
