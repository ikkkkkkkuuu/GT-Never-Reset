package com.xyp.gtneverreset.client.projector;

import java.util.BitSet;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.EmptyChunk;

import com.gtnewhorizon.gtnhlib.util.CoordinatePacker;
import com.gtnewhorizon.gtnhlib.util.map.ItemStackMap;
import com.gtnewhorizon.structurelib.alignment.IAlignment;
import com.gtnewhorizon.structurelib.alignment.IAlignmentProvider;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.common.packet.NetWorkHandler;
import com.xyp.gtneverreset.common.packet.ProjectorHiddenQueryPacket;
import com.xyp.gtneverreset.common.projector.ProjectorBlockRemoval;
import com.xyp.gtneverreset.common.projector.ProjectorInfusion;
import com.xyp.gtneverreset.common.projector.ProjectorMachines;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorStructure;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.Choice;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.HatchSlot;
import com.xyp.gtneverreset.compat.forestry.AlvearyAdapter;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;

@SideOnly(Side.CLIENT)
public class ProjectorCheck {

    public static final byte UNKNOWN = 0, CORRECT = 1, MISSING = 2, WRONG = 3, UNLOADED = 4, KEPT = 5;
    private static final int SCAN_PER_TICK = 16384, RECHECK_TICKS = 20, FULL_SCAN_TICKS = 600;

    public ProjectorStructure structure;
    public ExtendedFacing facing;
    public int originX, originY, originZ;
    public byte[] status = new byte[0];
    public int[] worldX = new int[0], worldY = new int[0], worldZ = new int[0];
    public int correct, missing, wrong, unloaded, kept;
    public boolean scanned;
    public int revision;
    private final Map<ItemStack, Integer> needed = new ItemStackMap<>(true);
    private final BitSet chargeable = new BitSet();

    private final BitSet obstacles = new BitSet();
    private World world;
    private final Long2IntOpenHashMap byPosition = new Long2IntOpenHashMap();
    private final Long2ObjectOpenHashMap<IntArrayList> byChunk = new Long2ObjectOpenHashMap<>();
    private final LongOpenHashSet dirty = new LongOpenHashSet();
    private final IntArrayList machineCells = new IntArrayList();
    private final Long2ObjectOpenHashMap<ControllerScan> controllers = new Long2ObjectOpenHashMap<>();
    private final BitSet inactive = new BitSet();
    private int serial, frame, nextQuery;
    private int cursor, ticks;

    public ProjectorCheck() {
        byPosition.defaultReturnValue(-1);
    }

    int needed(ItemStack stack) {
        return needed.getOrDefault(stack, 0);
    }

    public boolean isActive() {
        return structure != null;
    }

    public void clear() {
        structure = null;
        world = null;
        status = new byte[0];
        byPosition.clear();
        byChunk.clear();
        dirty.clear();
        obstacles.clear();
        needed.clear();
        chargeable.clear();
        machineCells.clear();
        controllers.clear();
        inactive.clear();
        frame = nextQuery = 0;
        correct = missing = wrong = unloaded = kept = 0;
        scanned = false;
    }

    public void update(World current, ProjectorStructure target, ExtendedFacing targetFacing, int x, int y, int z) {
        if (target != structure || targetFacing != facing
            || current != world
            || x != originX
            || y != originY
            || z != originZ) rebuild(current, target, targetFacing, x, y, z);
        if (this == ProjectorClient.CHECK && ProjectorClient.plan != null && ProjectorClient.plan.isPlaced())
            pollControllers();
        if (!dirty.isEmpty()) {
            LongIterator iterator = dirty.iterator();
            while (iterator.hasNext()) {
                int cell = byPosition.get(iterator.nextLong());
                if (cell >= 0) evaluate(cell);
            }
            dirty.clear();
        }
        if (!scanned) {
            int end = Math.min(status.length, cursor + SCAN_PER_TICK);
            for (; cursor < end; cursor++) evaluate(cursor);
            if (cursor >= status.length) scanned = true;
        } else if (++ticks % FULL_SCAN_TICKS == 0) {
            cursor = 0;
            scanned = false;
        } else if (ticks % RECHECK_TICKS == 0) {
            // Tile data may arrive later than blocks and can change a controller's facing in place.
            for (int i = 0; i < machineCells.size(); i++) {
                int cell = machineCells.getInt(i);
                if (status[cell] != CORRECT || structure.machines[cell] == structure.settings.machine()) evaluate(cell);
            }
        }
    }

    public boolean isComplete() {
        return scanned && status.length > 0 && missing == 0 && wrong == 0 && unloaded == 0;
    }

    public boolean buildable() {
        return missing > 0 || wrong > kept;
    }

    public boolean hasOnlyKeptObstacles() {
        return scanned && unloaded == 0 && kept > 0 && !buildable();
    }

    public boolean isObstacle(int cell) {
        return status[cell] == WRONG || status[cell] == KEPT;
    }

    int nextObstacle(int fromCell) {
        return obstacles.nextSetBit(fromCell);
    }

    public int cellAt(int x, int y, int z) {
        int cell = byPosition.get(CoordinatePacker.pack(x, y, z));
        return structure != null && cell < structure.size ? cell : -1;
    }

    // The block the ray starts in is skipped, as the player may stand inside the projection.
    public int firstCellAlong(Vec3 start, Vec3 direction, double length) {
        if (structure == null) return -1;
        int x = MathHelper.floor_double(start.xCoord), y = MathHelper.floor_double(start.yCoord),
            z = MathHelper.floor_double(start.zCoord);
        int stepX = direction.xCoord > 0 ? 1 : -1, stepY = direction.yCoord > 0 ? 1 : -1,
            stepZ = direction.zCoord > 0 ? 1 : -1;
        double deltaX = Math.abs(1 / direction.xCoord), deltaY = Math.abs(1 / direction.yCoord),
            deltaZ = Math.abs(1 / direction.zCoord);
        double nextX = boundary(start.xCoord, x, direction.xCoord, deltaX),
            nextY = boundary(start.yCoord, y, direction.yCoord, deltaY),
            nextZ = boundary(start.zCoord, z, direction.zCoord, deltaZ);
        while (true) {
            double distance;
            if (nextX <= nextY && nextX <= nextZ) {
                distance = nextX;
                x += stepX;
                nextX += deltaX;
            } else if (nextY <= nextZ) {
                distance = nextY;
                y += stepY;
                nextY += deltaY;
            } else {
                distance = nextZ;
                z += stepZ;
                nextZ += deltaZ;
            }
            if (distance > length) return -1;
            int cell = cellAt(x, y, z);
            if (cell >= 0) return cell;
        }
    }

    private static double boundary(double start, int block, double direction, double delta) {
        if (direction == 0) return Double.POSITIVE_INFINITY;
        return (direction > 0 ? block + 1 - start : start - block) * delta;
    }

    public void blockChanged(World changed, int x, int y, int z) {
        if (changed != world || structure == null) return;
        long position = CoordinatePacker.pack(x, y, z);
        dirty.add(position);
        ControllerScan controller = controllers.get(position);
        if (controller != null) controller.next = frame;
        else if (byPosition.containsKey(position) && world.isAirBlock(x, y, z)) {
            for (var scan : controllers.values()) scan.next = Math.min(scan.next, frame + RECHECK_TICKS);
        }
    }

    public void chunkReceived(int chunkX, int chunkZ) {
        IntArrayList cells = byChunk.get(ChunkCoordIntPair.chunkXZ2Int(chunkX, chunkZ));
        if (cells == null) return;
        for (int i = 0; i < cells.size(); i++) {
            int cell = cells.getInt(i);
            dirty.add(CoordinatePacker.pack(worldX[cell], worldY[cell], worldZ[cell]));
        }
    }

    private void rebuild(World current, ProjectorStructure target, ExtendedFacing targetFacing, int x, int y, int z) {
        clear();
        world = current;
        structure = target;
        facing = targetFacing;
        originX = x;
        originY = y;
        originZ = z;
        int total = target.size + target.emptyCells.length;
        status = new byte[total];
        worldX = new int[total];
        worldY = new int[total];
        worldZ = new int[total];
        int[] offset = new int[3];
        for (int cell = 0; cell < total; cell++) {
            if (cell < target.size) {
                if (target.machines[cell] > 0) machineCells.add(cell);
                targetFacing.getWorldOffset(new int[] { target.a[cell], target.b[cell], target.c[cell] }, offset);
            } else {
                long packed = target.emptyCells[cell - target.size];
                targetFacing.getWorldOffset(
                    new int[] { ProjectorPlan.unpackA(packed), ProjectorPlan.unpackB(packed),
                        ProjectorPlan.unpackC(packed) },
                    offset);
            }
            worldX[cell] = x + offset[0];
            worldY[cell] = y + offset[1];
            worldZ[cell] = z + offset[2];
            byPosition.put(CoordinatePacker.pack(worldX[cell], worldY[cell], worldZ[cell]), cell);
            if (cell < target.size && target.machines[cell] == target.settings.machine() && target.machines[cell] > 0)
                controllers
                    .put(CoordinatePacker.pack(worldX[cell], worldY[cell], worldZ[cell]), new ControllerScan(cell));
            byChunk
                .computeIfAbsent(
                    ChunkCoordIntPair.chunkXZ2Int(worldX[cell] >> 4, worldZ[cell] >> 4),
                    k -> new IntArrayList())
                .add(cell);
        }
        cursor = 0;
        ticks = 0;
        revision++;
    }

    private void evaluate(int cell) {
        byte next = compute(cell);
        byte previous = status[cell];
        if (cell < structure.size && structure.items[cell] != null) {
            boolean requires = next == MISSING
                || next == WRONG && !controllerNeedsTurn(cell, worldX[cell], worldY[cell], worldZ[cell]);
            if (requires != chargeable.get(cell)) {
                needed.merge(structure.items[cell], requires ? 1 : -1, Integer::sum);
                chargeable.set(cell, requires);
            }
        }
        if (next == previous) return;
        count(previous, -1);
        count(next, 1);
        status[cell] = next;
        obstacles.set(cell, isObstacle(cell));
        revision++;
    }

    private void pollControllers() {
        if (++frame < nextQuery) return;
        for (var entry : controllers.long2ObjectEntrySet()) {
            var scan = entry.getValue();
            if (scan.next > frame) continue;
            scan.next = frame + RECHECK_TICKS;
            long origin = entry.getLongKey();
            int i = scan.cell;
            if (!(world.getTileEntity(worldX[i], worldY[i], worldZ[i]) instanceof IGregTechTileEntity tile)
                || tile.getMetaTileID() != structure.settings.machine()) {
                scan.token = ++serial;
                if (!scan.active.isEmpty()) {
                    scan.pending.clear();
                    applyInactive(scan);
                }
                continue;
            }
            scan.pending.clear();
            scan.token = ++serial;
            nextQuery = frame + 5;
            scan.next = frame + 100;
            NetWorkHandler.sendToServer(new ProjectorHiddenQueryPacket(ProjectorClient.location, scan.token, origin));
            return;
        }
    }

    public void receiveInactive(World current, int token, long origin, long[] cells, boolean last) {
        ControllerScan scan = controllers.get(origin);
        if (scan == null || scan.token != token || world != current) return;
        for (long position : cells) {
            int cell = byPosition.get(position);
            if (cell >= 0 && cell < structure.size
                && structure.machines[cell] == 0
                && structure.blocks[cell] != Blocks.air) scan.pending.set(cell);
        }
        if (last) {
            scan.next = frame + FULL_SCAN_TICKS;
            applyInactive(scan);
        }
    }

    private void applyInactive(ControllerScan scan) {
        scan.active = scan.pending;
        scan.pending = new BitSet();
        BitSet previous = (BitSet) inactive.clone();
        inactive.clear();
        for (ControllerScan other : controllers.values()) inactive.or(other.active);
        previous.xor(inactive);
        for (int i = previous.nextSetBit(0); i >= 0; i = previous.nextSetBit(i + 1)) evaluate(i);
    }

    private static final class ControllerScan {

        private final int cell;
        private BitSet active = new BitSet(), pending = new BitSet();
        private int token, next;

        private ControllerScan(int cell) {
            this.cell = cell;
        }
    }

    private void count(byte state, int delta) {
        switch (state) {
            case CORRECT -> correct += delta;
            case MISSING -> missing += delta;
            case WRONG -> wrong += delta;
            case KEPT -> {
                wrong += delta;
                kept += delta;
            }
            case UNLOADED -> unloaded += delta;
            default -> {}
        }
    }

    private byte compute(int cell) {
        int x = worldX[cell], y = worldY[cell], z = worldZ[cell];
        if (y < 0 || y > 255) return UNLOADED;
        Chunk chunk = world.getChunkFromChunkCoords(x >> 4, z >> 4);
        if (chunk instanceof EmptyChunk || !chunk.isChunkLoaded) return UNLOADED;
        Block block = chunk.getBlock(x & 15, y, z & 15);
        boolean air = block.isAir(world, x, y, z);
        if (cell >= structure.size) return air ? CORRECT : obstacle(x, y, z);
        if (inactive.get(cell) && (air || block.getBlockHardness(world, x, y, z) < 0)) return CORRECT;
        int meta = chunk.getBlockMetadata(x & 15, y, z & 15);
        boolean free = air || block.isReplaceable(world, x, y, z);
        if (structure.blocks[cell] == Blocks.air) {
            Choice choice = structure.choiceAt(cell);
            return choice == null || free || matches(cell, block, meta, x, y, z) ? CORRECT : obstacle(x, y, z);
        }
        if (matches(cell, block, meta, x, y, z)) return controllerNeedsTurn(cell, x, y, z) ? WRONG : CORRECT;
        if (block == Blocks.air) return MISSING;
        byte obstacle = obstacle(x, y, z);
        return free && obstacle == WRONG ? MISSING : obstacle;
    }

    private byte obstacle(int x, int y, int z) {
        return ProjectorBlockRemoval.canClear(world, x, y, z) ? WRONG : KEPT;
    }

    private boolean controllerNeedsTurn(int cell, int x, int y, int z) {
        int expected = structure.machines[cell];
        if (expected > 0 && expected != structure.settings.machine()) return false;
        ProjectorStructure template = structure;
        ExtendedFacing expectedFacing = facing;
        int original = cell;
        if (structure instanceof ProjectorBatchPreview array) {
            template = array.template;
            original = array.originals[cell];
            expectedFacing = array.copyPoses[cell];
        }
        if (template.a[original] != 0 || template.b[original] != 0 || template.c[original] != 0) return false;
        var controller = world.getTileEntity(x, y, z);
        if (controller instanceof IGregTechTileEntity tile && tile.getMetaTileID() == expected)
            return tile.getFrontFacing() != expectedFacing.getDirection()
                || tile.getMetaTileEntity() instanceof IAlignment alignment
                    && alignment.getExtendedFacing() != expectedFacing;
        return expected == 0 && (controller instanceof IAlignment || controller instanceof IAlignmentProvider)
            && ProjectorMachines.controllerAt(controller) == structure.settings.machine()
            && ProjectorMachines.directionOf(controller) != expectedFacing;
    }

    private boolean matches(int cell, Block block, int meta, int x, int y, int z) {
        int expected = structure.machines[cell];
        if (ProjectorMachines.isAlveary(structure.settings.machine()))
            return block == structure.blocks[cell] && meta == structure.metas[cell]
                || AlvearyAdapter.matches(block, meta, structure.blocks[cell], structure.metas[cell]);
        if (block != structure.blocks[cell] && ProjectorMachines.isInfusion(structure.settings.machine())) {
            if (structure instanceof ProjectorBatchPreview array) {
                if (ProjectorInfusion.converted(array.template, array.originals[cell], world, x, y, z)) return true;
            } else if (ProjectorInfusion.converted(structure, cell, world, x, y, z)) return true;
        }
        if (ProjectorBlockRemoval
            .converted(world, x, y, z, structure.settings.machine(), structure.blocks[cell], block, false)) return true;
        if (structure instanceof ProjectorBatchPreview array && array.editAt(cell) != null) {
            return block == structure.blocks[cell] && meta == structure.metas[cell]
                && (expected == 0 || world.getTileEntity(x, y, z) instanceof IGregTechTileEntity tile
                    && tile.getMetaTileID() == expected);
        }
        if (expected <= 0 && block == structure.blocks[cell]
            && (meta == structure.metas[cell] || structure.metas[cell] == ProjectorStructure.ANY_META)) return true;
        Choice choice = structure.choiceAt(cell);
        if (expected <= 0 && choice != null
            && choice.channel() == null
            && choice.accepts(Item.getItemFromBlock(block), ProjectorStructure.damageOf(world, block, meta, x, y, z)))
            return true;
        if (!(world.getTileEntity(x, y, z) instanceof IGregTechTileEntity tile)) return false;
        int actual = tile.getMetaTileID();
        if (actual == expected) return true;
        HatchSlot slot = structure.slotAt(cell);
        if (slot == null) return false;
        for (int candidate : slot.accepted()) {
            if (candidate == actual) return true;
        }
        return false;
    }
}
