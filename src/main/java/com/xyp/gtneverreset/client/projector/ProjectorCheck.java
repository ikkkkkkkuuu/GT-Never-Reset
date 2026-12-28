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
import com.xyp.gtnrlib.client.fx.world.FxBlockMesh;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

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
    private BitSet chargeable = new BitSet();

    private BitSet obstacles = new BitSet();
    private BitSet hidden = new BitSet();
    private BitSet visibilityChanges = new BitSet();
    private boolean resetVisibility;
    private World world;
    private final Long2IntOpenHashMap emptyByPosition = new Long2IntOpenHashMap();
    private final Long2ObjectOpenHashMap<IntArrayList> byChunk = new Long2ObjectOpenHashMap<>();
    private BitSet dirty = new BitSet();
    private int dirtyCursor;
    private final IntArrayList machineCells = new IntArrayList();
    private final Long2ObjectOpenHashMap<ControllerScan> controllers = new Long2ObjectOpenHashMap<>();
    private BitSet inactive = new BitSet();
    private int serial, frame, nextQuery;
    private int cursor, ticks, indexed;
    private final int[] worldOffset = new int[3];
    private final int[] structureOffset = new int[3];

    public ProjectorCheck() {
        emptyByPosition.defaultReturnValue(-1);
    }

    int needed(ItemStack stack) {
        return needed.getOrDefault(stack, 0);
    }

    public boolean isActive() {
        return structure != null;
    }

    public void clear() {
        if (structure == null) return;
        structure = null;
        world = null;
        worldX = worldY = worldZ = new int[0];
        emptyByPosition.clear();
        byChunk.clear();
        needed.clear();
        machineCells.clear();
        controllers.clear();
        if (status.length > 65_536) {
            emptyByPosition.trim();
            byChunk.trim();
            machineCells.trim();
            controllers.trim();
            obstacles = new BitSet();
            dirty = new BitSet();
            hidden = new BitSet();
            visibilityChanges = new BitSet();
            chargeable = new BitSet();
            inactive = new BitSet();
        } else {
            obstacles.clear();
            dirty.clear();
            hidden.clear();
            visibilityChanges.clear();
            chargeable.clear();
            inactive.clear();
        }
        status = new byte[0];
        dirtyCursor = indexed = 0;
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
        if (indexed < status.length) indexNext();
        if (indexed == status.length && this == ProjectorClient.CHECK
            && ProjectorClient.plan != null
            && ProjectorClient.plan.isPlaced()) pollControllers();
        int budget = SCAN_PER_TICK;
        int reserved = cursor < status.length ? SCAN_PER_TICK / 2 : 0;
        while (budget > reserved && !dirty.isEmpty()) {
            int cell = dirty.nextSetBit(dirtyCursor);
            if (cell < 0) cell = dirty.nextSetBit(0);
            dirty.clear(cell);
            dirtyCursor = cell + 1;
            evaluate(cell);
            budget--;
        }
        if (!dirty.isEmpty()) scanned = false;
        if (!scanned) {
            int end = Math.min(indexed, cursor + budget);
            for (; cursor < end; cursor++) evaluate(cursor);
            scanned = cursor >= status.length && dirty.isEmpty();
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
        if (structure == null) return -1;
        // The immutable shape already indexes non-empty cells. It is usable even during the first scan.
        worldOffset[0] = x - originX;
        worldOffset[1] = y - originY;
        worldOffset[2] = z - originZ;
        facing.getOffsetABC(worldOffset, structureOffset);
        int a = structureOffset[0], b = structureOffset[1], c = structureOffset[2];
        if (a < structure.minA || a > structure.maxA
            || b < structure.minB
            || b > structure.maxB
            || c < structure.minC
            || c > structure.maxC) return -1;
        return structure.indexOf(a, b, c);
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
        int cell = cellAt(x, y, z);
        if (cell < 0) cell = emptyByPosition.get(position);
        // A later first scan observes the current block directly, including changes before indexing.
        if (cell < 0 || cell >= indexed) return;
        dirty.set(cell);
        ControllerScan controller = controllers.get(position);
        if (controller != null) controller.next = frame;
        else if (world.isAirBlock(x, y, z)) {
            for (var scan : controllers.values()) scan.next = Math.min(scan.next, frame + RECHECK_TICKS);
        }
    }

    public void chunkReceived(int chunkX, int chunkZ) {
        IntArrayList cells = byChunk.get(ChunkCoordIntPair.chunkXZ2Int(chunkX, chunkZ));
        if (cells == null) return;
        for (int i = 0; i < cells.size(); i++) {
            dirty.set(cells.getInt(i));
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
        resetVisibility = true;
        emptyByPosition.ensureCapacity(target.emptyCells.length);
        status = new byte[total];
        worldX = new int[total];
        worldY = new int[total];
        worldZ = new int[total];
        cursor = 0;
        ticks = 0;
        revision++;
    }

    // Index a bounded prefix ahead of the scan; no world lookup or controller query sees an uninitialized cell.
    void indexNext() {
        ProjectorStructure target = structure;
        int end = Math.min(status.length, indexed + SCAN_PER_TICK);
        int[] local = structureOffset, offset = worldOffset;
        for (int cell = indexed; cell < end; cell++) {
            if (cell < target.size) {
                if (target.machines[cell] > 0) machineCells.add(cell);
                local[0] = target.a[cell];
                local[1] = target.b[cell];
                local[2] = target.c[cell];
            } else {
                long packed = target.emptyCells[cell - target.size];
                local[0] = ProjectorPlan.unpackA(packed);
                local[1] = ProjectorPlan.unpackB(packed);
                local[2] = ProjectorPlan.unpackC(packed);
            }
            facing.getWorldOffset(local, offset);
            worldX[cell] = originX + offset[0];
            worldY[cell] = originY + offset[1];
            worldZ[cell] = originZ + offset[2];
            if (cell >= target.size)
                emptyByPosition.put(CoordinatePacker.pack(worldX[cell], worldY[cell], worldZ[cell]), cell);
            if (cell < target.size && target.machines[cell] == target.settings.machine() && target.machines[cell] > 0)
                controllers
                    .put(CoordinatePacker.pack(worldX[cell], worldY[cell], worldZ[cell]), new ControllerScan(cell));
            byChunk
                .computeIfAbsent(
                    ChunkCoordIntPair.chunkXZ2Int(worldX[cell] >> 4, worldZ[cell] >> 4),
                    k -> new IntArrayList())
                .add(cell);
        }
        indexed = end;
    }

    void focusPosition(int cell, int[] out) {
        if (cell < indexed) {
            out[0] = worldX[cell];
            out[1] = worldY[cell];
            out[2] = worldZ[cell];
            return;
        }
        structureOffset[0] = structure.a[cell];
        structureOffset[1] = structure.b[cell];
        structureOffset[2] = structure.c[cell];
        facing.getWorldOffset(structureOffset, out);
        out[0] += originX;
        out[1] += originY;
        out[2] += originZ;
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
        if (cell < structure.size) {
            boolean hide = next != MISSING && next != UNKNOWN;
            if (hidden.get(cell) != hide) {
                hidden.set(cell, hide);
                visibilityChanges.set(cell);
            }
        }
        obstacles.set(cell, isObstacle(cell));
        revision++;
    }

    void applyVisibility(FxBlockMesh mesh, boolean newPreview) {
        if (newPreview || resetVisibility || visibilityChanges.cardinality() > SCAN_PER_TICK * 4) {
            mesh.replaceHidden(hidden);
            resetVisibility = false;
        } else {
            mesh.updateVisibility(visibilityChanges, cell -> !hidden.get(cell));
        }
        visibilityChanges.clear();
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
            int cell = cellAt(
                CoordinatePacker.unpackX(position),
                CoordinatePacker.unpackY(position),
                CoordinatePacker.unpackZ(position));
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
        if (previous.cardinality() > SCAN_PER_TICK) {
            dirty.or(previous);
            scanned = false;
        } else {
            for (int i = previous.nextSetBit(0); i >= 0; i = previous.nextSetBit(i + 1)) evaluate(i);
        }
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
