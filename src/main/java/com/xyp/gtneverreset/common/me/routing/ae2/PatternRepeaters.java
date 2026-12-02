package com.xyp.gtneverreset.common.me.routing.ae2;

import java.util.ArrayList;
import java.util.List;

import appeng.api.networking.IGrid;
import appeng.api.networking.IGridNode;
import appeng.parts.misc.PartPatternRepeater;

/** Finds the grids whose patterns are available to the terminal through active AE2 pattern repeaters. */
final class PatternRepeaters {

    private static final int MAX_GRIDS = 32;

    private PatternRepeaters() {}

    static List<IGrid> reachable(IGrid main) {
        List<IGrid> grids = new ArrayList<>();
        grids.add(main);
        for (int i = 0; i < grids.size() && grids.size() < MAX_GRIDS; i++) {
            for (IGridNode node : grids.get(i)
                .getMachines(PartPatternRepeater.class)) {
                if (!node.isActive() || !(node.getMachine() instanceof PartPatternRepeater repeater)
                    || !repeater.isProvider()) continue;
                PartPatternRepeater pair = repeater.getPair();
                if (pair == null || pair.isProvider()) continue;
                IGridNode pairedNode = pair.getGridNode();
                if (pairedNode == null || !pairedNode.isActive()) continue;
                IGrid pairedGrid = pairedNode.getGrid();
                if (pairedGrid != null && !GridAccess.containsSame(grids, pairedGrid)) grids.add(pairedGrid);
                if (grids.size() == MAX_GRIDS) break;
            }
        }
        return grids;
    }
}
