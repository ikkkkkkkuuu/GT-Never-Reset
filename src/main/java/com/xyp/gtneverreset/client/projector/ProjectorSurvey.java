package com.xyp.gtneverreset.client.projector;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkPosition;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.EmptyChunk;
import net.minecraftforge.common.util.ForgeDirection;

import com.github.bsideup.jabel.Desugar;
import com.gtnewhorizon.structurelib.alignment.IAlignment;
import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.machine.multiblock.PlatinumProcessingPlantController;
import com.xyp.gtneverreset.common.projector.ProjectorMachines;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorStructure;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.Choice;
import com.xyp.gtneverreset.common.projector.ProjectorStructure.HatchSlot;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import gregtech.api.GregTechAPI;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.common.misc.GTStructureChannels;

@SideOnly(Side.CLIENT)
public final class ProjectorSurvey {

    private static final int CELLS_PER_TICK = 2048;
    private static final long SCAN_NANOS = 2_000_000L;
    private static final Sample NONE = new Sample(0, 0, 0, 0);

    private final World source;
    private final int originX, originY, originZ;
    private final ProjectorPlan draft = new ProjectorPlan();
    private final int[] local = new int[3], offset = new int[3];
    private final Map<String, Channel> byKey = new TreeMap<>();
    private final BitSet probed = new BitSet();
    private ProjectorStructure structure;
    private Status status = Status.WAITING;
    private int cursor, unresolved;
    private Sample unknown = NONE;
    private List<Channel> report = Collections.emptyList();

    public ProjectorSurvey(World world, int x, int y, int z, ProjectorPlan previous) {
        source = world;
        originX = x;
        originY = y;
        originZ = z;
        try {
            if (source == null || !source.isRemote || !checkController()) {
                status = Status.INVALID_CONTROLLER;
                return;
            }
            // The trigger count can change the footprint. Never use the old material settings as observations.
            if (previous != null && previous.machine == draft.machine) {
                draft.master = Math.clamp(previous.master, 1, ProjectorPlan.MAX_MASTER);
                previous.channels.forEach(
                    (key, value) -> {
                        if (dimensionKey(key) && value > 0 && value <= ProjectorPlan.MAX_CHANNEL_VALUE)
                            draft.setChannel(key, value);
                    });
            }
        } catch (RuntimeException | LinkageError error) {
            fail(error);
        }
    }

    public void tick(World world) {
        if (status != Status.WAITING && status != Status.SCANNING) return;
        try {
            if (world != source || !checkController()) {
                status = Status.INVALID_CONTROLLER;
                return;
            }
            if (structure == null && !loadStructure()) return;
            int end = Math.min(cursor + CELLS_PER_TICK, structure.size);
            long start = System.nanoTime();
            do {
                inspect(cursor++);
                if (status != Status.SCANNING) return;
            } while (cursor < end && System.nanoTime() - start < SCAN_NANOS);
            if (cursor == structure.size) publish();
        } catch (RuntimeException | LinkageError error) {
            fail(error);
        }
    }

    public Status status() {
        return status;
    }

    public int machine() {
        return draft.machine;
    }

    public int scanned() {
        return cursor;
    }

    public int total() {
        return structure == null ? 0 : structure.size;
    }

    public int hatches() {
        return draft.overrides.size();
    }

    public int choices() {
        return draft.cellChoices.size();
    }

    public int unresolved() {
        return unresolved;
    }

    public Sample unknown() {
        return unknown;
    }

    public List<Channel> channels() {
        return report;
    }

    public boolean select(String key, int level) {
        if (status != Status.REVIEW || key == null) return false;
        Channel channel = byKey.get(key);
        if (channel == null || !channel.levels.contains(level)) return false;
        channel.selected = level;
        return true;
    }

    public boolean ready() {
        if (status != Status.REVIEW) return false;
        for (Channel channel : report) {
            if (channel.selected == 0) return false;
        }
        return true;
    }

    public ProjectorPlan finish() {
        if (!ready()) return null;
        ProjectorPlan result = draft.copy();
        for (Channel channel : report) result.setChannel(channel.key, channel.selected);
        return result;
    }

    private static boolean dimensionKey(String key) {
        return GTStructureChannels.STRUCTURE_LENGTH.get()
            .equals(key)
            || GTStructureChannels.STRUCTURE_HEIGHT.get()
                .equals(key)
            || PlatinumProcessingPlantController.RING_COUNT_CHANNEL.equals(key);
    }

    private boolean checkController() {
        Chunk chunk = loadedChunk(originX, originY, originZ);
        if (chunk == null || chunk.getBlock(originX & 15, originY, originZ & 15) != GregTechAPI.sBlockMachines)
            return false;
        IGregTechTileEntity tile = machineAt(chunk, originX, originY, originZ);
        if (tile == null || !(tile.getMetaTileEntity() instanceof ISurvivalConstructable controller)) return false;
        int id = tile.getMetaTileID();
        ForgeDirection front = tile.getFrontFacing();
        if (front == null || front == ForgeDirection.UNKNOWN || !ProjectorMachines.isSupported(id)) return false;
        ExtendedFacing facing = controller instanceof IAlignment alignment ? alignment.getExtendedFacing()
            : ExtendedFacing.of(front);
        if (facing == null || facing.getDirection() != front
            || !ProjectorMachines.validFacings(id)
                .test(facing))
            return false;
        if (draft.hasMachine()) return draft.machine == id && draft.facing == facing;
        draft.selectMachine(id);
        draft.facing = facing;
        return true;
    }

    private Chunk loadedChunk(int x, int y, int z) {
        if (y < 0 || y >= 256 || !source.blockExists(x, y, z)) return null;
        Chunk chunk = source.getChunkFromChunkCoords(x >> 4, z >> 4);
        return chunk == null || chunk instanceof EmptyChunk || !chunk.isChunkLoaded ? null : chunk;
    }

    private static IGregTechTileEntity machineAt(Chunk chunk, int x, int y, int z) {
        // The normal world lookup can create a missing tile while a chunk is still being received.
        Object found = chunk.chunkTileEntityMap.get(new ChunkPosition(x & 15, y, z & 15));
        return found instanceof TileEntity tile && !tile.isInvalid() && tile instanceof IGregTechTileEntity gt ? gt
            : null;
    }

    private boolean loadStructure() {
        structure = ProjectorStructures.get(draft.settings());
        if (structure == null) return false;
        int controller = structure.indexOf(0, 0, 0);
        if (!structure.failure.isEmpty() || structure.size <= 1
            || controller < 0
            || structure.machines[controller] != draft.machine) {
            status = Status.FAILED;
        } else if (!structure.limit.isEmpty()) {
            status = Status.TOO_LARGE;
        } else {
            draft.channels.keySet()
                .retainAll(structure.channels);
            status = Status.SCANNING;
        }
        return status == Status.SCANNING;
    }

    private void inspect(int cell) {
        local[0] = structure.a[cell];
        local[1] = structure.b[cell];
        local[2] = structure.c[cell];
        draft.facing.getWorldOffset(local, offset);
        int x = originX + offset[0], y = originY + offset[1], z = originZ + offset[2];
        Choice choice = structure.choiceAt(cell);
        Channel channel = null;
        if (choice != null && choice.channel() != null && !dimensionKey(choice.channel())) {
            channel = byKey.computeIfAbsent(choice.channel(), Channel::new);
            int group = structure.choiceOf[cell];
            if (!probed.get(group)) {
                channel.include(choice);
                probed.set(group);
            }
        }
        Chunk chunk = loadedChunk(x, y, z);
        if (chunk != null && readCell(chunk, cell, choice, channel, x, y, z)) return;
        unresolved++;
        if (channel == null) unknown = unknown.add(x, y, z);
        else channel.missing = channel.missing.add(x, y, z);
    }

    private boolean readCell(Chunk chunk, int cell, Choice choice, Channel channel, int x, int y, int z) {
        Block block = chunk.getBlock(x & 15, y, z & 15);
        if (block == GregTechAPI.sBlockMachines) {
            IGregTechTileEntity tile = machineAt(chunk, x, y, z);
            if (tile == null || tile.getMetaTileID() <= 0) return false;
            int id = tile.getMetaTileID();
            HatchSlot slot = structure.slotAt(cell);
            if (slot == null) return id == structure.machines[cell];
            // Only candidates can be reproduced by the plan applier. Accepted-only hatches are reported as unknown.
            for (int candidate : slot.candidates()) {
                if (id != candidate) continue;
                if (draft.overrides.size() >= ProjectorPlan.MAX_OVERRIDES) status = Status.TOO_LARGE;
                else draft.overrides.put(ProjectorPlan.pack(local[0], local[1], local[2]), id);
                return true;
            }
            return false;
        }
        int meta = chunk.getBlockMetadata(x & 15, y, z & 15);
        boolean matches = block == structure.blocks[cell]
            && (structure.metas[cell] == ProjectorStructure.ANY_META || meta == structure.metas[cell]);
        if (choice == null || choice.channel() != null && dimensionKey(choice.channel())) return matches;
        // A modded block's damage lookup can query or initialize its tile. Keep those variants unresolved.
        if (block.hasTileEntity(meta)) return channel == null && matches;
        if (matches && meta == structure.metas[cell])
            return channel == null || channel.record(choice, structure.items[cell], x, y, z);
        Item item = Item.getItemFromBlock(block);
        ItemStack actual = block == Blocks.air || item == null ? null
            : new ItemStack(item, 1, ProjectorStructure.damageOf(source, block, meta, x, y, z));
        if (channel != null) return channel.record(choice, actual, x, y, z);
        if (actual == null ? block != Blocks.air || !choice.air() : !choice.accepts(item, actual.getItemDamage()))
            return matches;
        if (ItemStack.areItemStacksEqual(actual, structure.items[cell])) return true;
        String key = ProjectorPlan.blockKey(actual);
        if (key.length() > ProjectorPlan.MAX_CHOICE_KEY || draft.cellChoices.size() >= ProjectorPlan.MAX_OVERRIDES)
            status = Status.TOO_LARGE;
        else draft.cellChoices.put(ProjectorPlan.pack(local[0], local[1], local[2]), key);
        return true;
    }

    private void publish() {
        // Some controllers query a tier without exposing any corresponding element in the captured shape.
        for (String key : structure.channels) {
            if (dimensionKey(key) || byKey.containsKey(key)) continue;
            Channel channel = new Channel(key);
            channel.include(null);
            if (!channel.levels.isEmpty()) byKey.put(key, channel);
        }
        if (byKey.size() + draft.channels.size() > ProjectorPlan.MAX_CHANNELS) {
            status = Status.TOO_LARGE;
            return;
        }
        for (Channel channel : byKey.values()) {
            if (channel.key.isEmpty() || channel.key.length() > ProjectorPlan.MAX_CHANNEL_NAME) {
                status = Status.TOO_LARGE;
                return;
            }
            if (channel.missing.count() == 0 && channel.observed.size() == 1) {
                int only = channel.observed.firstKey();
                if (channel.levels.contains(only)) channel.selected = only;
            }
        }
        report = Collections.unmodifiableList(new ArrayList<>(byKey.values()));
        status = Status.REVIEW;
    }

    private void fail(Throwable error) {
        status = Status.FAILED;
        GTNeverReset.LOG.warn("Projector survey failed for machine {}", draft.machine, error);
    }

    public enum Status {
        WAITING,
        SCANNING,
        REVIEW,
        INVALID_CONTROLLER,
        FAILED,
        TOO_LARGE
    }

    @Desugar
    public record Sample(int count, int x, int y, int z) {

        private Sample add(int nextX, int nextY, int nextZ) {
            return count == 0 ? new Sample(1, nextX, nextY, nextZ) : new Sample(count + 1, x, y, z);
        }
    }

    public static final class Channel {

        private final String key;
        private final TreeMap<Integer, Sample> observed = new TreeMap<>();
        private final Map<Integer, ItemStack> icons = new TreeMap<>();
        private List<Integer> levels;
        private Sample missing = NONE;
        private int selected;

        private Channel(String key) {
            this.key = key;
        }

        public String key() {
            return key;
        }

        public List<Integer> levels() {
            return levels;
        }

        public Map<Integer, Sample> observed() {
            return Collections.unmodifiableMap(observed);
        }

        public Sample missing() {
            return missing;
        }

        ItemStack icon(int level) {
            return icons.get(level);
        }

        public int selected() {
            return selected;
        }

        private void include(Choice choice) {
            var tiers = choice == null ? ProjectorChannels.tiers(key) : ProjectorChannels.tiers(choice);
            if (levels == null) icons.putAll(tiers);
            List<Integer> valid = new ArrayList<>();
            for (int level : tiers.keySet()) {
                if (level > 0 && level <= ProjectorPlan.MAX_CHANNEL_VALUE && (levels == null || levels.contains(level)))
                    valid.add(level);
            }
            levels = Collections.unmodifiableList(valid);
        }

        private boolean record(Choice choice, ItemStack actual, int x, int y, int z) {
            if (actual == null) return false;
            int level = choice.tierOf(actual);
            if (level == 0 && choice.tiers().length == 0) {
                Integer indicator = ProjectorChannels.tierOf(actual, key);
                if (indicator != null) level = indicator;
            }
            if (level <= 0 || level > ProjectorPlan.MAX_CHANNEL_VALUE) return false;
            observed.put(
                level,
                observed.getOrDefault(level, NONE)
                    .add(x, y, z));
            return true;
        }
    }
}
