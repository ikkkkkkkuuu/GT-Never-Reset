package com.xyp.gtneverreset.common.terminal;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import appeng.container.sync.StreamCodec;
import appeng.container.sync.StreamCodecs;
import io.netty.buffer.ByteBuf;

public record RecipePoolMatches(String poolId, List<Machine> machines, List<Conflict> conflicts, boolean truncated,
    Status status) {

    public static final int MAX_MACHINES = 4096;
    public static final int MAX_CONFLICTS = 24;
    private static final int MAX_SETUP = 8;

    public RecipePoolMatches(String poolId, List<Machine> machines, boolean truncated, Status status) {
        this(poolId, machines, List.of(), truncated, status);
    }

    public enum Status {

        READY,
        NO_PATTERN,
        NO_POOL,
        UNFORMED,
        UPLOADED,
        TARGET_UNAVAILABLE,
        EXTRACT_FAILED,
        UPLOADED_WITH_EXTRACTION_FAILURE,
        REPLACED,
        UNDONE;

        public boolean isUploaded() {
            return this == UPLOADED || this == UPLOADED_WITH_EXTRACTION_FAILURE || this == REPLACED;
        }
    }

    /** The machine and provider names can be localization keys or names supplied by the player. */
    public record Machine(String name, String providerName, ItemStack icon, long voltage, int dimension, int x, int y,
        int z, boolean available, boolean full, int freeSlots, int flags, String reason, List<ItemStack> setup) {}

    public record Conflict(String name, ItemStack icon, boolean samePattern, boolean replaceable, int slot) {}

    public record Query(int requestId, String poolId, String localizedCategory) {

        public static final StreamCodec<Query> CODEC = StreamCodecs
            .of("com.xyp.gtneverreset.terminal.RecipePoolQuery", (buffer, query) -> {
                buffer.writeInt(query.requestId());
                StreamCodecs.string()
                    .write(buffer, query.poolId());
                StreamCodecs.string()
                    .write(buffer, query.localizedCategory());
            },
                buffer -> new Query(
                    buffer.readInt(),
                    StreamCodecs.string()
                        .read(buffer),
                    StreamCodecs.string()
                        .read(buffer)));
    }

    /** Split large networks across independently bounded AE2 container actions. */
    public record Batch(int requestId, int snapshotId, RecipePoolMatches result, boolean last) {

        public static final int SIZE = 32;
        public static final StreamCodec<Batch> CODEC = StreamCodecs
            .of("com.xyp.gtneverreset.terminal.RecipePoolMatches", Batch::write, Batch::read);
        private static final StreamCodec<Status> STATUS_CODEC = StreamCodecs.enumValue(Status.class);

        private static void write(ByteBuf buffer, Batch batch) throws IOException {
            var result = batch.result();
            buffer.writeInt(batch.requestId());
            buffer.writeInt(batch.snapshotId());
            buffer.writeBoolean(batch.last());
            StreamCodecs.string()
                .write(buffer, result.poolId());
            STATUS_CODEC.write(buffer, result.status());
            buffer.writeBoolean(result.truncated());
            buffer.writeByte(
                result.machines()
                    .size());
            for (Machine machine : result.machines()) {
                StreamCodecs.string()
                    .write(buffer, machine.name());
                StreamCodecs.string()
                    .write(buffer, machine.providerName());
                writeIcon(buffer, machine.icon());
                buffer.writeLong(machine.voltage());
                buffer.writeInt(machine.dimension());
                buffer.writeInt(machine.x());
                buffer.writeInt(machine.y());
                buffer.writeInt(machine.z());
                buffer.writeBoolean(machine.available());
                buffer.writeBoolean(machine.full());
                buffer.writeShort(Math.min(65_535, machine.freeSlots()));
                buffer.writeByte(machine.flags());
                StreamCodecs.string()
                    .write(buffer, machine.reason());
                int tools = Math.min(
                    MAX_SETUP,
                    machine.setup()
                        .size());
                buffer.writeByte(tools);
                for (int index = 0; index < tools; index++) writeIcon(
                    buffer,
                    machine.setup()
                        .get(index));
            }
            buffer.writeByte(
                result.conflicts()
                    .size());
            for (Conflict conflict : result.conflicts()) {
                StreamCodecs.string()
                    .write(buffer, conflict.name());
                writeIcon(buffer, conflict.icon());
                buffer.writeBoolean(conflict.samePattern());
                buffer.writeBoolean(conflict.replaceable());
                buffer.writeInt(conflict.slot());
            }
        }

        private static Batch read(ByteBuf buffer) throws IOException {
            int requestId = buffer.readInt();
            int snapshotId = buffer.readInt();
            boolean last = buffer.readBoolean();
            String poolId = StreamCodecs.string()
                .read(buffer);
            Status status = STATUS_CODEC.read(buffer);
            boolean truncated = buffer.readBoolean();
            int count = buffer.readUnsignedByte();
            if (count > SIZE) throw new IOException("Too many recipe pool matches in a batch");
            List<Machine> machines = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                String name = StreamCodecs.string()
                    .read(buffer);
                String providerName = StreamCodecs.string()
                    .read(buffer);
                ItemStack icon = readIcon(buffer);
                long voltage = buffer.readLong();
                int dim = buffer.readInt(), x = buffer.readInt(), y = buffer.readInt(), z = buffer.readInt();
                boolean available = buffer.readBoolean();
                boolean full = buffer.readBoolean();
                int freeSlots = buffer.readUnsignedShort();
                int flags = buffer.readUnsignedByte();
                String reason = StreamCodecs.string()
                    .read(buffer);
                int tools = buffer.readUnsignedByte();
                if (tools > MAX_SETUP) throw new IOException("Too many pattern setup items");
                List<ItemStack> setup = new ArrayList<>(tools);
                for (int k = 0; k < tools; k++) {
                    ItemStack tool = readIcon(buffer);
                    if (tool != null) setup.add(tool);
                }
                machines.add(
                    new Machine(
                        name,
                        providerName,
                        icon,
                        voltage,
                        dim,
                        x,
                        y,
                        z,
                        available,
                        full,
                        freeSlots,
                        flags,
                        reason,
                        setup));
            }
            int conflictCount = buffer.readUnsignedByte();
            if (conflictCount > MAX_CONFLICTS) throw new IOException("Too many pattern conflicts");
            List<Conflict> conflicts = new ArrayList<>(conflictCount);
            for (int i = 0; i < conflictCount; i++) conflicts.add(
                new Conflict(
                    StreamCodecs.string()
                        .read(buffer),
                    readIcon(buffer),
                    buffer.readBoolean(),
                    buffer.readBoolean(),
                    buffer.readInt()));
            return new Batch(
                requestId,
                snapshotId,
                new RecipePoolMatches(poolId, machines, conflicts, truncated, status),
                last);
        }

        private static void writeIcon(ByteBuf buffer, ItemStack icon) {
            int itemId = icon == null || icon.getItem() == null ? -1 : Item.getIdFromItem(icon.getItem());
            buffer.writeInt(itemId);
            if (itemId >= 0) buffer.writeInt(icon.getItemDamage());
        }

        private static ItemStack readIcon(ByteBuf buffer) {
            int itemId = buffer.readInt();
            if (itemId < 0) return null;
            int metadata = buffer.readInt();
            Item item = Item.getItemById(itemId);
            return item == null ? null : new ItemStack(item, 1, metadata);
        }

    }
}
