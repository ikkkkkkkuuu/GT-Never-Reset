package com.xyp.gtneverreset.common.gui.modularui.multiblock;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.PacketBuffer;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.cleanroommc.modularui.api.IPacketWriter;
import com.cleanroommc.modularui.value.sync.DynamicSyncHandler;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;

import gregtech.api.metatileentity.implementations.gui.ItemDisplayKey;
import gregtech.api.util.GTUtility.FluidId;
import gregtech.api.util.GTUtility.ItemId;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufOutputStream;
import io.netty.buffer.Unpooled;

/** Supplies the original GT recipe display with merged output data, without a client-to-server stack echo. */
public final class RecipeThreadOutputSync extends DynamicSyncHandler {

    private static final int PACKET_LIMIT = 24 * 1024;
    private static final int ICON_LIMIT = 4096;
    private static final int AMOUNT_LIMIT = Short.MAX_VALUE;
    private final GTNRMultiBlockBase<?> machine;
    private List<RecipeThreadTask> previous = List.of();
    private int[] revisions = new int[0], durations = new int[0];
    private int lastStep;
    private int lastLimit;
    private byte[] lastSent;
    private ByteArrayOutputStream incoming;
    private List<Row> current = List.of();
    // The keys are the very instances passed to GT's row factories. Stripped icons may look identical.
    private final Map<ItemDisplayKey, Long> items = new IdentityHashMap<>();
    private final Map<FluidStack, Long> fluids = new IdentityHashMap<>();
    private final Map<Object, IntSyncValue> times = new IdentityHashMap<>();

    RecipeThreadOutputSync(GTNRMultiBlockBase<?> machine) {
        this.machine = machine;
    }

    @Override
    public void notifyUpdate(IPacketWriter ignored) {
        // GT's two int-stack buffers are empty on a threaded controller. Only the server ledger drives updates.
    }

    @Override
    public void detectAndSendChanges(boolean init) {
        var tasks = machine.getRecipeThreadTasks();
        int step = machine.lastRecipeProgressPerTick();
        int limit = machine.getTotalRecipeThreads();
        if (!init && step == lastStep && limit == lastLimit && unchanged(tasks)) return;
        lastLimit = limit;
        lastStep = step;
        previous = tasks;
        if (revisions.length != tasks.size()) {
            revisions = new int[tasks.size()];
            durations = new int[tasks.size()];
        }
        for (int i = 0; i < tasks.size(); i++) {
            var task = tasks.get(i);
            revisions[i] = task.getOutputs()
                .deliveryRevision();
            durations[i] = duration(task);
        }
        byte[] bytes = encode(tasks, step, limit);
        if (!init && Arrays.equals(bytes, lastSent)) return;
        lastSent = bytes;
        for (int offset = 0; offset < bytes.length; offset += PACKET_LIMIT) {
            int start = offset;
            int count = Math.min(PACKET_LIMIT, bytes.length - start);
            syncToClient(start + count == bytes.length ? 0 : 1, buffer -> buffer.writeBytes(bytes, start, count));
        }
    }

    private static int duration(RecipeThreadTask task) {
        return task.canRun(Integer.MAX_VALUE) ? task.durationAtCurrentRate() : 0;
    }

    private boolean unchanged(List<RecipeThreadTask> tasks) {
        // The controller replaces the immutable list whenever slot membership or order changes.
        // Rates and partial deliveries can still change on the existing task objects.
        if (previous != tasks) return false;
        for (int i = 0; i < tasks.size(); i++) {
            var task = tasks.get(i);
            if (revisions[i] != task.getOutputs()
                .deliveryRevision() || durations[i] != duration(task)) return false;
        }
        return true;
    }

    @Override
    public void readOnServer(int id, PacketBuffer buffer) {}

    @Override
    public void readOnClient(int id, PacketBuffer buffer) throws IOException {
        int size = buffer.readableBytes();
        if ((id != 0 && id != 1) || size <= 0 || size > PACKET_LIMIT) throw new IOException("invalid output fragment");
        if (incoming == null) incoming = new ByteArrayOutputStream(size);
        buffer.readBytes(incoming, size);
        if (id != 0) return;
        current = decode(incoming.toByteArray());
        incoming = null;
        items.clear();
        fluids.clear();
        times.clear();
        for (Row row : current) {
            long amount = row.amount.min(BigInteger.valueOf(Long.MAX_VALUE))
                .longValue();
            var clock = new OutputTime(row);
            if (row.item != null) {
                var key = new ItemDisplayKey(row.item.getItem(), row.item.getItemDamage(), row.item.getTagCompound());
                items.put(key, amount);
                times.put(key, clock);
            } else {
                fluids.put(row.fluid, amount);
                times.put(row.fluid, clock);
            }
        }
        // Both ordinary stack counts are zero. The mixin supplies the pre-merged entries at the native
        // aggregation boundary. All layout, sorting, scrolling and tooltip construction stay in GregTech.
        PacketBuffer empty = new PacketBuffer(Unpooled.buffer(8));
        try {
            empty.writeLong(0);
            super.readOnClient(0, empty);
        } finally {
            empty.release();
        }
    }

    public Set<Map.Entry<ItemDisplayKey, Long>> items() {
        return items.entrySet();
    }

    public Set<Map.Entry<FluidStack, Long>> fluids() {
        return fluids.entrySet();
    }

    public IntSyncValue clock(Object key) {
        return times.get(key);
    }

    static byte[] encode(List<RecipeThreadTask> tasks, int progressPerTick, int threadLimit) {
        Map<ItemId, Total> items = new LinkedHashMap<>();
        Map<FluidId, Total> fluids = new LinkedHashMap<>();
        for (var task : tasks) {
            int ticks = task.getThread() < threadLimit ? duration(task) : 0;
            double factor = ticks > 0 ? 20D * progressPerTick / ticks : 0;
            task.getOutputs()
                .visitOutputs(
                    (key, amount) -> items.computeIfAbsent(key, k -> new Total())
                        .add(amount, factor),
                    (key, amount) -> fluids.computeIfAbsent(key, k -> new Total())
                        .add(amount, factor));
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream out = new DataOutputStream(bytes)) {
            out.writeInt(Math.addExact(items.size(), fluids.size()));
            for (var entry : items.entrySet()) {
                ItemId key = entry.getKey();
                out.writeBoolean(false);
                out.writeInt(Item.getIdFromItem(key.item()));
                out.writeInt(key.metaData());
                writeEntry(
                    out,
                    key.nbt(),
                    key.item()
                        .getShareTag()
                        || key.item()
                            .isDamageable(),
                    entry.getValue());
            }
            for (var entry : fluids.entrySet()) {
                FluidStack stack = entry.getKey()
                    .getFluidStack(1);
                out.writeBoolean(true);
                out.writeInt(stack.getFluidID());
                writeEntry(out, stack.tag, true, entry.getValue());
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return bytes.toByteArray();
    }

    private static void writeEntry(DataOutputStream out, NBTTagCompound tag, boolean share, Total total)
        throws IOException {
        if (tag == null) out.writeShort(0);
        else if (!share) out.writeShort(-1);
        else {
            // Bound the uncompressed icon itself, including highly compressible tags.
            ByteBuf icon = Unpooled.buffer(128, ICON_LIMIT);
            try {
                CompressedStreamTools.write(tag, new ByteBufOutputStream(icon));
                out.writeShort(icon.readableBytes());
                icon.readBytes(out, icon.readableBytes());
            } catch (IOException | IndexOutOfBoundsException tooLarge) {
                out.writeShort(-1);
            } finally {
                icon.release();
            }
        }
        out.writeDouble(total.rate);
        byte[] quantity = total.amount.toByteArray();
        if (quantity.length > AMOUNT_LIMIT) throw new IOException("invalid output amount");
        out.writeShort(quantity.length);
        out.write(quantity);
    }

    static List<Row> decode(byte[] bytes) throws IOException {
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
            int count = in.readInt();
            if (count < 0 || count > in.available() / 18) throw new IOException("invalid output count");
            List<Row> rows = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                boolean fluid = in.readBoolean();
                int id = in.readInt();
                int meta = fluid ? 0 : in.readInt();
                int length = in.readShort();
                if (length < -1 || length > ICON_LIMIT) throw new IOException("invalid output icon");
                NBTTagCompound tag = null;
                if (length > 0) {
                    byte[] icon = new byte[length];
                    in.readFully(icon);
                    tag = CompressedStreamTools.read(new DataInputStream(new ByteArrayInputStream(icon)));
                }
                double rate = in.readDouble();
                int size = in.readShort();
                if (size < 1 || size > AMOUNT_LIMIT) throw new IOException("invalid output number");
                byte[] number = new byte[size];
                in.readFully(number);
                BigInteger amount = new BigInteger(number);
                if (amount.signum() <= 0) throw new IOException("non-positive output");
                if (fluid) {
                    Fluid type = FluidRegistry.getFluid(id);
                    if (type != null) rows.add(new Row(null, new FluidStack(type, 1, tag), amount, rate, length < 0));
                } else {
                    Item type = Item.getItemById(id);
                    if (type == null) continue;
                    ItemStack stack = new ItemStack(type, 1, meta);
                    stack.setTagCompound(tag);
                    rows.add(new Row(stack, null, amount, rate, length < 0));
                }
            }
            return List.copyOf(rows);
        }
    }

    private static final class Total {

        private BigInteger amount = BigInteger.ZERO;
        private double rate;

        private void add(BigInteger value, double factor) {
            amount = amount.add(value);
            if (factor > 0) rate += value.doubleValue() * factor;
        }
    }

    private record Row(ItemStack item, FluidStack fluid, BigInteger amount, double rate, boolean stripped) {}

    /** Give GT's original rate formatter the equivalent cycle time of this output, rather than thread zero's. */
    private static final class OutputTime extends IntSyncValue {

        private final Row row;

        private OutputTime(Row row) {
            super(
                () -> row.rate <= 0 ? 0
                    : (int) Math
                        .max(1, Math.min(Integer.MAX_VALUE, Math.round(row.amount.doubleValue() * 20D / row.rate))));
            this.row = row;
        }
    }

    public static String rateText(String original, IntSyncValue time) {
        if (!(time instanceof OutputTime clock)) return original;
        // GT divides by maxProgressTime. A paused or output-blocked task has no production rate.
        if (clock.row.rate == 0) return "";
        if (clock.row.amount.bitLength() <= 63 && clock.row.rate <= Long.MAX_VALUE) return original;
        // A native long would show a saturated amount and rate in this case.
        if (!Double.isFinite(clock.row.rate)) return "";
        return " (" + new BigDecimal(clock.row.rate, new java.math.MathContext(4)).toEngineeringString() + "/s)";
    }

    public static String amountText(String original, IntSyncValue time) {
        if (!(time instanceof OutputTime clock) || clock.row.amount.bitLength() <= 63) return original;
        return new BigDecimal(clock.row.amount).round(new java.math.MathContext(4))
            .toEngineeringString();
    }
}
