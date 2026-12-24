package com.xyp.gtneverreset.common.packet;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;

import com.xyp.gtneverreset.client.gui.crafting.CraftingMonitorTooltip;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.BatchLimit;
import com.xyp.gtneverreset.common.crafting.batch.CraftingBatchPlanner.LimitingFactor;
import com.xyp.gtneverreset.common.me.CraftingDispatchDiagnostics.Reason;
import com.xyp.gtnrlib.network.ClientboundPacket;

import cpw.mods.fml.common.network.ByteBufUtils;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import io.netty.buffer.ByteBuf;

public final class CraftingMonitorSnapshotPacket extends ClientboundPacket {

    public static final int MAX_ROWS = 8;

    private static final int MAX_AMOUNT_BYTES = 64;
    private static final Reason[] DISPATCH_REASONS = Reason.values();
    private static final LimitingFactor[] BATCH_FACTORS = LimitingFactor.values();

    private int windowId;
    private int requestId;
    private List<Machine> machines;
    private Result result;
    private Position position;
    private StatusDetails details;

    public CraftingMonitorSnapshotPacket() {}

    public CraftingMonitorSnapshotPacket(int windowId, int requestId, List<Machine> machines, Result result,
        Position position) {
        this(windowId, requestId, machines, result, position, null);
    }

    public CraftingMonitorSnapshotPacket(int windowId, int requestId, List<Machine> machines, StatusDetails details) {
        this(windowId, requestId, machines, Result.STATUS, null, details);
    }

    private CraftingMonitorSnapshotPacket(int windowId, int requestId, List<Machine> machines, Result result,
        Position position, StatusDetails details) {
        this.windowId = windowId;
        this.requestId = requestId;
        this.machines = List.copyOf(machines);
        this.result = result;
        this.position = position;
        this.details = details;
    }

    public int windowId() {
        return windowId;
    }

    public int requestId() {
        return requestId;
    }

    public List<Machine> machines() {
        return machines;
    }

    public Result result() {
        return result;
    }

    public Position position() {
        return position;
    }

    public StatusDetails details() {
        return details;
    }

    @Override
    protected void write(ByteBuf buffer) {
        buffer.writeInt(windowId);
        buffer.writeInt(requestId);
        buffer.writeByte(result.ordinal());
        writePosition(buffer, position);
        buffer.writeByte(machines.size());
        for (Machine machine : machines) {
            ByteBufUtils.writeUTF8String(buffer, machine.name());
            writePosition(buffer, machine.machine());
            writePosition(buffer, machine.provider());
            buffer.writeInt(machine.progress());
            buffer.writeInt(machine.duration());
            buffer.writeLong(machine.parallel());
            ByteBufUtils.writeUTF8String(buffer, machine.shutdown());
            buffer.writeBoolean(machine.active());
            buffer.writeBoolean(machine.canOpenMachine());
            buffer.writeBoolean(machine.canOpenProvider());
        }
        if (details != null) {
            buffer.writeByte(details.jobPercent());
            buffer.writeByte(
                details.dispatchReason() == null ? 0
                    : details.dispatchReason()
                        .ordinal() + 1);
            for (Machine machine : machines) {
                MachineDetails machineDetails = machine.details();
                writeAmount(buffer, machineDetails.cycleOutput());
                writeAmount(buffer, machineDetails.outputPerParallel());
                buffer.writeLong(machineDetails.cycleParallel());
                buffer.writeInt(machineDetails.activeThreads());
                buffer.writeBoolean(machineDetails.workDisabled());
                buffer.writeBoolean(machineDetails.waitingForOutput());
                buffer.writeBoolean(machineDetails.hatchControllerUnavailable());
            }
            BatchLimit batch = details.batchLimit();
            if (batch != null) {
                buffer.writeByte(
                    batch.factor()
                        .ordinal());
                buffer.writeLong(batch.crafts());
                buffer.writeLong(batch.requested());
            }
        }
    }

    @Override
    protected void read(ByteBuf buffer) {
        windowId = buffer.readInt();
        requestId = buffer.readInt();
        int resultId = buffer.readUnsignedByte();
        if (resultId >= Result.VALUES.length) throw new IllegalArgumentException("Invalid crafting monitor result");
        result = Result.VALUES[resultId];
        position = readPosition(buffer);
        int count = buffer.readUnsignedByte();
        if (count > MAX_ROWS) throw new IllegalArgumentException("Too many crafting monitor rows");
        List<Machine> rows = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            rows.add(
                new Machine(
                    ByteBufUtils.readUTF8String(buffer),
                    readPosition(buffer),
                    readPosition(buffer),
                    buffer.readInt(),
                    buffer.readInt(),
                    buffer.readLong(),
                    ByteBufUtils.readUTF8String(buffer),
                    buffer.readBoolean(),
                    buffer.readBoolean(),
                    buffer.readBoolean()));
        }
        details = null;
        if (result == Result.STATUS && buffer.isReadable()) {
            int jobPercent = buffer.readByte();
            int reasonId = buffer.readUnsignedByte();
            if (jobPercent < -1 || jobPercent > 100 || reasonId > DISPATCH_REASONS.length)
                throw new IllegalArgumentException("Invalid crafting monitor details");
            for (int i = 0; i < count; i++) {
                BigInteger cycleOutput = readAmount(buffer);
                BigInteger outputPerParallel = readAmount(buffer);
                long cycleParallel = buffer.readLong();
                int activeThreads = buffer.readInt();
                if (cycleParallel < 0 || activeThreads < 0)
                    throw new IllegalArgumentException("Invalid crafting monitor machine details");
                rows.set(
                    i,
                    rows.get(i)
                        .withDetails(
                            new MachineDetails(
                                cycleOutput,
                                outputPerParallel,
                                cycleParallel,
                                activeThreads,
                                buffer.readBoolean(),
                                buffer.readBoolean(),
                                buffer.readBoolean())));
            }
            BatchLimit batch = null;
            if (buffer.isReadable()) {
                int factor = buffer.readUnsignedByte();
                if (factor >= BATCH_FACTORS.length || buffer.readableBytes() != 2 * Long.BYTES)
                    throw new IllegalArgumentException("Invalid crafting monitor batch");
                batch = new BatchLimit(buffer.readLong(), buffer.readLong(), BATCH_FACTORS[factor]);
            }
            details = new StatusDetails(jobPercent, reasonId == 0 ? null : DISPATCH_REASONS[reasonId - 1], batch);
        }
        machines = List.copyOf(rows);
        if (buffer.isReadable()) throw new IllegalArgumentException("Trailing crafting monitor data");
    }

    private static void writeAmount(ByteBuf buffer, BigInteger amount) {
        if (amount.signum() <= 0 || amount.bitLength() >= MAX_AMOUNT_BYTES * Byte.SIZE) {
            buffer.writeByte(0);
            return;
        }
        byte[] bytes = amount.toByteArray();
        buffer.writeByte(bytes.length);
        buffer.writeBytes(bytes);
    }

    private static BigInteger readAmount(ByteBuf buffer) {
        int length = buffer.readUnsignedByte();
        if (length == 0) return BigInteger.ZERO;
        if (length > MAX_AMOUNT_BYTES || length > buffer.readableBytes())
            throw new IllegalArgumentException("Invalid crafting monitor output amount");
        byte[] bytes = new byte[length];
        buffer.readBytes(bytes);
        BigInteger amount = new BigInteger(bytes);
        if (amount.signum() <= 0) throw new IllegalArgumentException("Invalid crafting monitor output amount");
        return amount;
    }

    private static void writePosition(ByteBuf buffer, Position position) {
        buffer.writeBoolean(position != null);
        if (position == null) return;
        buffer.writeInt(position.dimension());
        buffer.writeInt(position.x());
        buffer.writeInt(position.y());
        buffer.writeInt(position.z());
    }

    private static Position readPosition(ByteBuf buffer) {
        return buffer.readBoolean()
            ? new Position(buffer.readInt(), buffer.readInt(), buffer.readInt(), buffer.readInt())
            : null;
    }

    @Override
    @SideOnly(Side.CLIENT)
    public void handleClient(Minecraft minecraft) {
        CraftingMonitorTooltip.accept(this);
    }

    public enum Result {

        STATUS,
        LOCATED,
        DENIED,
        OPENED;

        private static final Result[] VALUES = values();
    }

    public record StatusDetails(int jobPercent, Reason dispatchReason, BatchLimit batchLimit) {

        public StatusDetails(int jobPercent, Reason dispatchReason) {
            this(jobPercent, dispatchReason, null);
        }
    }

    public record Machine(String name, Position machine, Position provider, int progress, int duration, long parallel,
        String shutdown, boolean active, boolean canOpenMachine, boolean canOpenProvider, MachineDetails details) {

        public Machine(String name, Position machine, Position provider, int progress, int duration, long parallel,
            String shutdown, boolean active, boolean canOpenMachine, boolean canOpenProvider) {
            this(
                name,
                machine,
                provider,
                progress,
                duration,
                parallel,
                shutdown,
                active,
                canOpenMachine,
                canOpenProvider,
                MachineDetails.EMPTY);
        }

        private Machine withDetails(MachineDetails details) {
            return new Machine(
                name,
                machine,
                provider,
                progress,
                duration,
                parallel,
                shutdown,
                active,
                canOpenMachine,
                canOpenProvider,
                details);
        }
    }

    public record MachineDetails(BigInteger cycleOutput, BigInteger outputPerParallel, long cycleParallel,
        int activeThreads, boolean workDisabled, boolean waitingForOutput, boolean hatchControllerUnavailable) {

        private static final MachineDetails EMPTY = new MachineDetails(
            BigInteger.ZERO,
            BigInteger.ZERO,
            0,
            0,
            false,
            false,
            false);
    }

    public record Position(int dimension, int x, int y, int z) {}
}
