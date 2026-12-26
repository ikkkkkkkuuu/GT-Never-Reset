package com.xyp.gtneverreset.common.projector;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.WeakHashMap;

import net.minecraft.block.Block;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;

import com.github.bsideup.jabel.Desugar;
import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;
import com.gtnewhorizon.structurelib.StructureEvent.StructureElementVisitedEvent;
import com.gtnewhorizon.structurelib.StructureLibAPI;
import com.gtnewhorizon.structurelib.structure.IStructureElement;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.packet.NetWorkHandler;
import com.xyp.gtneverreset.common.packet.ProjectorHiddenUpdatePacket;
import com.xyp.gtneverreset.common.wireless.WirelessControllerContext;
import com.xyp.gtneverreset.config.ToolsConfig;

import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import it.unimi.dsi.fastutil.longs.LongSets;

public final class ProjectorStructureCapture {

    private static final WeakHashMap<EntityPlayerMP, Integer> NEXT_QUERY = new WeakHashMap<>();
    private static final LinkedHashMap<EntityPlayerMP, Query> QUERIES = new LinkedHashMap<>();

    private final World world;
    private final MTEMultiBlockBase machine;
    private final List<Visit> visits = new ArrayList<>();
    private boolean overLimit;
    private boolean onlyInactive;

    private ProjectorStructureCapture(World world, MTEMultiBlockBase machine) {
        this.world = world;
        this.machine = machine;
    }

    public static void query(EntityPlayerMP player, int slot, int token, long origin) {
        if (!ToolsConfig.enableMultiblockProjector) return;
        synchronized (QUERIES) {
            if (QUERIES.size() < 64) QUERIES.putIfAbsent(player, new Query(slot, token, origin));
        }
    }

    static void poll() {
        EntityPlayerMP player;
        Query query;
        synchronized (QUERIES) {
            if (QUERIES.isEmpty()) return;
            var first = QUERIES.entrySet()
                .iterator()
                .next();
            player = first.getKey();
            query = QUERIES.remove(player);
        }
        if (player.playerNetServerHandler == null || !player.playerNetServerHandler.netManager.isChannelOpen()) return;
        try {
            answer(player, query.slot, query.token, query.origin);
        } catch (RuntimeException | LinkageError e) {
            GTNeverReset.LOG.warn("Could not read hidden projector cells", e);
        }
    }

    static void clear() {
        synchronized (QUERIES) {
            QUERIES.clear();
        }
        NEXT_QUERY.clear();
    }

    private static void answer(EntityPlayerMP player, int slot, int token, long origin) {
        if (!ToolsConfig.enableMultiblockProjector || player.isDead || !(player.worldObj instanceof WorldServer world))
            return;
        int tick = player.mcServer.getTickCounter();
        if (NEXT_QUERY.getOrDefault(player, tick) > tick) return;
        NEXT_QUERY.put(player, tick + 4);
        var tool = ProjectorServer.projectorAt(player, slot);
        if (tool == null) return;
        var plan = ProjectorPlan.read(tool);
        int x = CoordinatePacker.unpackX(origin), y = CoordinatePacker.unpackY(origin),
            z = CoordinatePacker.unpackZ(origin);
        if (!plan.isPlaced() || plan.dimension != player.dimension
            || !ProjectorMachines.isSupported(plan.machine)
            || Math.abs((long) plan.x - x) >= 1024
            || Math.abs((long) plan.z - z) >= 1024
            || !world.getPlayerManager()
                .isPlayerWatchingChunk(player, x >> 4, z >> 4))
            return;
        if (!plan.isBatch() && (x != plan.x || y != plan.y || z != plan.z)) return;
        LongSet cells = inactive(world, x, y, z, plan.machine);
        if (!cells.isEmpty()) cells.removeIf(
            (long position) -> !world.getPlayerManager()
                .isPlayerWatchingChunk(
                    player,
                    CoordinatePacker.unpackX(position) >> 4,
                    CoordinatePacker.unpackZ(position) >> 4));
        var iterator = cells.iterator();
        do {
            int size = Math.min(cells.size(), ProjectorHiddenUpdatePacket.PAGE_SIZE);
            long[] data = new long[size];
            int count = 0;
            while (iterator.hasNext() && count < data.length) data[count++] = iterator.nextLong();
            NetWorkHandler
                .sendTo(new ProjectorHiddenUpdatePacket(token, origin, data, count, !iterator.hasNext()), player);
        } while (iterator.hasNext());
    }

    static LongSet inactive(World world, int x, int y, int z, int machineId) {
        var empty = new LongOpenHashSet();
        return inspect(world, x, y, z, machineId, empty, true) == null ? LongSets.EMPTY_SET : empty;
    }

    // An empty result leaves an unreadable machine intact. Only an absent or unformed controller uses the blueprint.
    static LongSet formedBlocks(World world, int x, int y, int z, int machineId, LongOpenHashSet inactive) {
        return inspect(world, x, y, z, machineId, inactive, false);
    }

    private static LongSet inspect(World world, int x, int y, int z, int machineId, LongOpenHashSet inactive,
        boolean onlyInactive) {
        if (!ProjectorBuildSite.loaded(world, x, y, z)
            || !(world.getTileEntity(x, y, z) instanceof IGregTechTileEntity controller)
            || controller.getMetaTileID() != machineId
            || !(controller.getMetaTileEntity() instanceof MTEMultiBlockBase machine)) return null;
        if (onlyInactive && !machine.mMachine) return null;
        if (ProjectorBuildActions.isFormationHeld(machine) || StructureLibAPI.isInstrumentEnabled())
            return LongSets.EMPTY_SET;
        var capture = new ProjectorStructureCapture(world, machine);
        capture.onlyInactive = onlyInactive;
        try {
            StructureLibAPI.enableInstrument(capture);
            try {
                if (!machine.checkStructure(true, controller)) return null;
            } finally {
                StructureLibAPI.disableInstrument();
            }
            if (capture.overLimit || capture.visits.isEmpty()) return LongSets.EMPTY_SET;

            long origin = CoordinatePacker.pack(x, y, z);
            LongOpenHashSet blocks, alternate = new LongOpenHashSet();
            boolean restored;
            try {
                blocks = capture.acceptedBlocks(origin, alternate);
            } finally {
                // Element checks can mutate the machine's hatch lists or tier state.
                restored = machine.checkStructure(true, controller);
            }
            if (!restored || blocks == null || !onlyInactive && blocks.size() <= 1) return LongSets.EMPTY_SET;
            inactive.addAll(alternate);
            return blocks;
        } catch (RuntimeException | LinkageError error) {
            GTNeverReset.LOG.debug("could not capture formed projector structure at {}, {}, {}", x, y, z, error);
            return LongSets.EMPTY_SET;
        }
    }

    @SuppressWarnings("unchecked")
    void visit(StructureElementVisitedEvent event) {
        MTEMultiBlockBase checking = WirelessControllerContext.current();
        if (event.getWorld() != world || checking != null && checking != machine) return;
        if (onlyInactive && !potentiallyInactive(world, event.getX(), event.getY(), event.getZ())) return;
        if (visits.size() >= ProjectorBuildSite.MAX_CELLS) {
            overLimit = true;
            return;
        }
        long position = CoordinatePacker.pack(event.getX(), event.getY(), event.getZ());
        visits.add(new Visit(position, (IStructureElement<Object>) event.getElement()));
    }

    private static boolean potentiallyInactive(World world, int x, int y, int z) {
        if (!ProjectorBuildSite.loaded(world, x, y, z)) return false;
        Block block = world.getBlock(x, y, z);
        return block.isAir(world, x, y, z) || !ProjectorBlockRemoval.breakable(world, block, x, y, z);
    }

    private LongOpenHashSet acceptedBlocks(long origin, LongOpenHashSet alternate) {
        LongOpenHashSet blocks = new LongOpenHashSet();
        blocks.add(origin);
        for (Visit visit : visits) {
            long position = visit.position();
            if (blocks.contains(position)) continue;
            int x = CoordinatePacker.unpackX(position), y = CoordinatePacker.unpackY(position),
                z = CoordinatePacker.unpackZ(position);
            if (!ProjectorBuildSite.loaded(world, x, y, z)) return null;
            Block block = world.getBlock(x, y, z);
            boolean virtual = block.isAir(world, x, y, z) || !ProjectorBlockRemoval.breakable(world, block, x, y, z);
            if (!virtual
                && (onlyInactive || block.isReplaceable(world, x, y, z) && ProjectorFluids.fluidOf(block) == null))
                continue;
            // StructureLib announces the visit before it knows whether the element accepted the block.
            if (visit.element()
                .check(machine, world, x, y, z)) {
                if (virtual) alternate.add(position);
                else blocks.add(position);
            }
        }
        return blocks;
    }

    @Desugar
    private record Visit(long position, IStructureElement<Object> element) {}

    @Desugar
    private record Query(int slot, int token, long origin) {}
}
