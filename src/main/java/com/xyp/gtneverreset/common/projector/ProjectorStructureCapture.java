package com.xyp.gtneverreset.common.projector;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.world.World;

import com.github.bsideup.jabel.Desugar;
import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;
import com.gtnewhorizon.structurelib.StructureEvent.StructureElementVisitedEvent;
import com.gtnewhorizon.structurelib.StructureLibAPI;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.wireless.WirelessControllerContext;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;

final class ProjectorStructureCapture {

    private final World world;
    private final MTEMultiBlockBase machine;
    private final List<Visit> visits = new ArrayList<>();
    private boolean overLimit;

    private ProjectorStructureCapture(World world, MTEMultiBlockBase machine) {
        this.world = world;
        this.machine = machine;
    }

    // An empty result leaves an unreadable machine intact. Only an absent or unformed controller uses the blueprint.
    static LongSet formedBlocks(World world, int x, int y, int z, int machineId) {
        if (!ProjectorBuildSite.loaded(world, x, y, z)
            || !(world.getTileEntity(x, y, z) instanceof IGregTechTileEntity controller)
            || controller.getMetaTileID() != machineId
            || !(controller.getMetaTileEntity() instanceof MTEMultiBlockBase machine)) return null;
        if (ProjectorBuildActions.isFormationHeld(machine) || StructureLibAPI.isInstrumentEnabled())
            return LongSets.EMPTY_SET;
        var capture = new ProjectorStructureCapture(world, machine);
        try {
            StructureLibAPI.enableInstrument(capture);
            try {
                if (!machine.checkStructure(true, controller)) return null;
            } finally {
                StructureLibAPI.disableInstrument();
            }
            if (capture.overLimit || capture.visits.isEmpty()) return LongSets.EMPTY_SET;

            long origin = CoordinatePacker.pack(x, y, z);
            LongOpenHashSet blocks;
            boolean restored;
            try {
                blocks = capture.acceptedBlocks(origin);
            } finally {
                // Element checks can mutate the machine's hatch lists or tier state.
                restored = machine.checkStructure(true, controller);
            }
            return restored && blocks != null && blocks.size() > 1 ? blocks : LongSets.EMPTY_SET;
        } catch (RuntimeException | LinkageError error) {
            GTNeverReset.LOG.debug("could not capture formed projector structure at {}, {}, {}", x, y, z, error);
            return LongSets.EMPTY_SET;
        }
    }

    @SuppressWarnings("unchecked")
    void visit(StructureElementVisitedEvent event) {
        MTEMultiBlockBase checking = WirelessControllerContext.current();
        if (event.getWorld() != world || checking != null && checking != machine) return;
        if (visits.size() >= ProjectorBuildSite.MAX_CELLS) {
            overLimit = true;
            return;
        }
        long position = CoordinatePacker.pack(event.getX(), event.getY(), event.getZ());
        visits.add(new Visit(position, (IStructureElement<Object>) event.getElement()));
    }

    private LongOpenHashSet acceptedBlocks(long origin) {
        LongOpenHashSet blocks = new LongOpenHashSet();
        blocks.add(origin);
        for (Visit visit : visits) {
            long position = visit.position();
            if (blocks.contains(position)) continue;
            int x = CoordinatePacker.unpackX(position), y = CoordinatePacker.unpackY(position),
                z = CoordinatePacker.unpackZ(position);
            if (!ProjectorBuildSite.loaded(world, x, y, z)) return null;
            Block block = world.getBlock(x, y, z);
            if (block.isAir(world, x, y, z)
                || block.isReplaceable(world, x, y, z) && ProjectorFluids.fluidOf(block) == null) continue;
            // StructureLib announces the visit before it knows whether the element accepted the block.
            if (visit.element()
                .check(machine, world, x, y, z)) blocks.add(position);
        }
        return blocks;
    }

    @Desugar
    private record Visit(long position, IStructureElement<Object> element) {}
}
