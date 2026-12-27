package com.xyp.gtneverreset.common.projector;

import java.util.HashMap;
import java.util.Map;

import com.github.bsideup.jabel.Desugar;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.gtnewhorizon.structurelib.structure.IStructureWalker;

/**
 * Tracks unfinished pieces in one disposable simulation. The original StructureLib walker still decides
 * whether to place each block and when to yield. A completed piece is never reused for another design.
 */
public final class ProjectorTraversal {

    private final ProjectorSimulation simulation;
    private final Map<Piece, Cursor> paused = new HashMap<>();
    private boolean resumed;

    ProjectorTraversal(ProjectorSimulation simulation) {
        this.simulation = simulation;
    }

    void beginRound() {
        resumed = false;
    }

    boolean needsVerification() {
        if (!resumed) return false;
        paused.clear();
        return true;
    }

    public <T> boolean continuePiece(IStructureElement<T>[] steps, ExtendedFacing facing, int x, int y, int z, int left,
        int above, int depth, IStructureWalker<T> walker) {
        var key = new Piece(steps, facing, ProjectorPlan.pack(x, y, z), ProjectorPlan.pack(left, above, depth));
        Cursor progress = paused.remove(key);
        if (progress == null) progress = new Cursor(left, above, depth);
        else resumed = true;
        int[] point = new int[3];
        var scene = simulation.world;
        while (progress.index < steps.length) {
            var current = steps[progress.index];
            if (current.isNavigating()) {
                progress.skip(current);
            } else {
                facing.getWorldOffset(progress.cursor, point);
                int px = x + point[0], py = y + point[1], pz = z + point[2];
                if (!scene.blockExists(px, py, pz)) {
                    // Include the far end of a tall piece so the retry can pick its origin in one pass.
                    if (!walker.blockNotLoaded(
                        current,
                        scene,
                        px,
                        py,
                        pz,
                        progress.cursor[0],
                        progress.cursor[1],
                        progress.cursor[2])) {
                        progress.measure(steps, facing, y, scene, point);
                        return false;
                    }
                } else {
                    long address = ProjectorPlan.pack(px, py, pz);
                    @SuppressWarnings("unchecked")
                    IStructureElement<Object> element = (IStructureElement<Object>) current;
                    simulation.elements.put(address, element);
                    if (simulation.elements.size() > ProjectorSimulation.MAX_BLOCKS) {
                        scene.hitCapacity = true;
                        return false;
                    }
                    if (!walker.visit(
                        current,
                        scene,
                        px,
                        py,
                        pz,
                        progress.cursor[0],
                        progress.cursor[1],
                        progress.cursor[2])) {
                        // Revisit the boundary itself, since stopping need not mean it was placed.
                        if (progress.index > 0) paused.put(key, progress);
                        return false;
                    }
                }
                progress.cursor[0]++;
            }
            progress.index++;
        }
        return true;
    }

    @Desugar
    private record Piece(Object definition, ExtendedFacing pose, long position, long offset) {}

    private static final class Cursor {

        private final int[] origin;
        private final int[] cursor;
        private int index;

        private Cursor(int left, int above, int depth) {
            origin = new int[] { -left, -above, -depth };
            cursor = origin.clone();
        }

        private void skip(IStructureElement<?> step) {
            if (step.resetA()) cursor[0] = origin[0];
            if (step.resetB()) cursor[1] = origin[1];
            if (step.resetC()) cursor[2] = origin[2];
            cursor[0] += step.getStepA();
            cursor[1] += step.getStepB();
            cursor[2] += step.getStepC();
        }

        private void measure(IStructureElement<?>[] steps, ExtendedFacing facing, int y, ProjectorSimulationWorld scene,
            int[] point) {
            for (int i = index; i < steps.length; i++) {
                if (steps[i].isNavigating()) skip(steps[i]);
                else {
                    facing.getWorldOffset(cursor, point);
                    scene.lowest = Math.min(scene.lowest, y + point[1]);
                    scene.highest = Math.max(scene.highest, y + point[1]);
                    cursor[0]++;
                }
            }
        }
    }
}
