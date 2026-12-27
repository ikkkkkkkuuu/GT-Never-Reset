package com.xyp.gtneverreset.common.projector;

import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.gtnewhorizon.structurelib.structure.StructureUtility;
import com.xyp.gtneverreset.compat.thaumcraft.InfusionAltarAdapter;
import com.xyp.gtneverreset.compat.thaumcraft.InfusionAltarAdapter.Match;

public final class ProjectorInfusion {

    private static final String PAIRS = "infusion_pairs", CANDLES = "infusion_candles";
    private static final int DEFAULT_PEDESTALS = 12;

    private ProjectorInfusion() {}

    public static void configure(ProjectorPlan plan, int pedestals, int candles) {
        if (!ProjectorMachines.isInfusion(plan.machine)) return;
        if (pedestals < 0 || pedestals > InfusionAltarAdapter.MAX_PEDESTALS
            || pedestals % 2 != 0
            || !InfusionAltarAdapter.CANDLE_COUNTS.contains(candles))
            throw new IllegalArgumentException("Invalid altar layout");
        // A zero channel is omitted. Store pairs plus one so a bare core survives a blueprint round trip.
        plan.setChannel(PAIRS, pedestals == DEFAULT_PEDESTALS ? 0 : pedestals / 2 + 1);
        plan.setChannel(CANDLES, candles);
    }

    public static int pedestals(ProjectorPlan.Settings settings) {
        int encoded = settings.channels()
            .getOrDefault(PAIRS, 0);
        if (encoded < 1 || encoded > 1 + InfusionAltarAdapter.MAX_PEDESTALS / 2) return DEFAULT_PEDESTALS;
        return (encoded - 1) * 2;
    }

    public static int candles(ProjectorPlan.Settings settings) {
        int count = settings.channels()
            .getOrDefault(CANDLES, 0);
        return InfusionAltarAdapter.CANDLE_COUNTS.contains(count) ? count : 0;
    }

    static void prepare(ProjectorSimulation simulation) {
        ProjectorSimulationWorld world = simulation.world;
        int x = ProjectorSimulation.CONTROLLER_X, y = world.controllerHeight, z = ProjectorSimulation.CONTROLLER_Z;
        var layout = InfusionAltarAdapter.layout(pedestals(simulation.settings), candles(simulation.settings));
        for (var cell : layout) {
            if (cell.x() == 0 && cell.y() == 0 && cell.z() == 0) continue;
            world.setBlock(x + cell.x(), y + cell.y(), z + cell.z(), cell.block(), cell.meta(), 2);
        }
        // The wand checks the entire 3x3x3 core, including the gaps between the four columns.
        for (int dx = -1; dx <= 1; dx++) {
            for (int dy = -2; dy <= 0; dy++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (world.isAirBlock(x + dx, y + dy, z + dz)) {
                        long key = ProjectorPlan.pack(x + dx, y + dy, z + dz);
                        simulation.elements.put(key, StructureUtility.isAir());
                    }
                }
            }
        }
        simulation.checked = true;
        simulation.formed = InfusionAltarAdapter.preActivation(world, x, y, z);
        if (!simulation.formed || world.positions.size() != layout.size())
            throw new IllegalStateException("Incomplete infusion altar layout");
    }

    public static boolean converted(ProjectorStructure template, int index, World world, int x, int y, int z) {
        // Candle bases also use arcane bricks. Only the four corners of this copy transform into pillars.
        return ProjectorMachines.isInfusion(template.settings.machine()) && index >= 0
            && index < template.size
            && Math.abs(template.a[index]) == 1
            && Math.abs(template.c[index]) == 1
            && InfusionAltarAdapter.converted(world, x, y, z, template.blocks[index], template.metas[index]);
    }

    static ExtendedFacing directionOf(TileEntity matrix) {
        Match match = InfusionAltarAdapter.identify(matrix);
        return match == null ? null : direction(match);
    }

    static boolean read(ProjectorPlan draft, int id, TileEntity matrix) {
        Match match = InfusionAltarAdapter.identify(matrix);
        if (match == null) return false;
        if (draft.hasMachine()) {
            return draft.machine == id && draft.facing == direction(match)
                && pedestals(draft.settings()) == match.pedestals()
                && candles(draft.settings()) == match.candles();
        }
        draft.selectMachine(id);
        draft.facing = direction(match);
        configure(draft, match.pedestals(), match.candles());
        return true;
    }

    private static ExtendedFacing direction(Match match) {
        return ExtendedFacing.of(ProjectorOrientation.PREFERRED_FRONTS[match.direction()]);
    }
}
