package com.xyp.gtneverreset.common.crafting.batch;

import java.lang.reflect.Proxy;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import appeng.api.storage.data.IAEItemStack;

public final class AssemblerMatrixTaskContracts {

    public static void main(String[] args) {
        checkNoPrematureDelivery();
        checkPartialDelivery();
        checkFailureRetry();
        checkLegacySave();
        System.out
            .println("Matrix batch conservation, partial delivery, retry and legacy NBT writing contracts passed");
    }

    private static void checkNoPrematureDelivery() {
        AssemblerMatrixTasks tasks = queued(100);
        require(tasks.takeBatch(64) == 64, "only the first 64 products are processing");
        tasks.sendReturns(
            value -> {
                throw new AssertionError(
                    "ME received " + value.getStackSize() + " products before their batch finished");
            });
        require(tasks.takeBatch(Long.MAX_VALUE) == 0, "a second check cannot restart an active batch");
        tasks.requeueBatch();
        tasks.requeueBatch();
        require(tasks.takeBatch(Long.MAX_VALUE) == 100, "an interrupted batch returns to the queue once");
    }

    private static void checkPartialDelivery() {
        AssemblerMatrixTasks tasks = queued(100);
        tasks.queueReturn(stack(11));
        require(deliverAll(tasks) == 11, "container returns remain independent of output batches");
        require(tasks.takeBatch(64) == 64, "parallel limit splits a queued stack");
        require(
            tasks.batchView()
                .stream()
                .mapToLong(IAEItemStack::getStackSize)
                .sum() == 64,
            "active batch quantity");
        tasks.completeBatch();
        tasks.completeBatch();
        tasks.sendReturns(value -> {
            require(value.getStackSize() == 64, "only the completed batch is offered to storage");
            return stack(44);
        });
        require(tasks.takeBatch(Long.MAX_VALUE) == 36, "the rejected 44 must not consume another recipe");
        require(deliverAll(tasks) == 44, "retry delivers exactly the outstanding quantity");
        tasks.completeBatch();
        require(deliverAll(tasks) == 36, "the next batch waits for its own completion");
        require(!tasks.hasQueuedWork() && !tasks.hasBatch(), "both batches are fully accounted for");
    }

    private static void checkFailureRetry() {
        AssemblerMatrixTasks tasks = queued(19);
        require(tasks.takeBatch(Long.MAX_VALUE) == 19, "the batch starts once");
        tasks.completeBatch();
        tasks.sendReturns(value -> value);
        require(tasks.hasQueuedWork(), "full storage keeps the idle matrix scheduled");
        require(tasks.takeBatch(Long.MAX_VALUE) == 0, "a blocked delivery cannot start another recipe");
        try {
            tasks.sendReturns(value -> { throw new IllegalStateException("network detached"); });
            throw new AssertionError("insertion failure must propagate");
        } catch (IllegalStateException expected) {
            require("network detached".equals(expected.getMessage()), "expected insertion failure");
        }
        NBTTagCompound saved = new NBTTagCompound();
        tasks.writeToNBT(saved);
        require(
            saved.getTagList("INPUT_ITEMS", 10)
                .getCompoundTagAt(0)
                .getLong("Cnt") == 19,
            "failed insertion remains available for saving");
        require(deliverAll(tasks) == 19, "failed insertion is recoverable on retry");
        tasks.queueReturn(stack(3));
        tasks.sendReturns(value -> value);
        require(tasks.hasQueuedWork(), "undelivered containers keep the idle matrix scheduled");
        require(deliverAll(tasks) == 3, "a full network retains container returns");
        require(!tasks.hasQueuedWork(), "the idle matrix stops retrying after delivery");
    }

    private static void checkLegacySave() {
        long amount = 1L << 40;
        NBTTagCompound legacy = fixture(amount, 17, 5);
        AssemblerMatrixTasks tasks = queued(amount);
        tasks.mirrorBatch(List.of(stack(17)));
        tasks.queueReturn(stack(5));
        NBTTagCompound written = new NBTTagCompound();
        tasks.writeToNBT(written);
        require(legacy.equals(written), "old tag names and long amounts are preserved");
        tasks.completeBatch();
        require(deliverAll(tasks) == 22, "the saved active batch finishes without delivering newer orders");
        require(tasks.takeBatch(Long.MAX_VALUE) == amount, "long quantities survive a later batch");
        tasks.readFromNBT(new NBTTagCompound());
        require(!tasks.hasQueuedWork() && !tasks.hasBatch(), "missing legacy tags load as empty queues");
    }

    private static AssemblerMatrixTasks queued(long amount) {
        AssemblerMatrixTasks tasks = new AssemblerMatrixTasks();
        tasks.mirrorBatch(List.of(stack(amount)));
        tasks.requeueBatch();
        return tasks;
    }

    private static long deliverAll(AssemblerMatrixTasks tasks) {
        AtomicLong delivered = new AtomicLong();
        tasks.sendReturns(value -> {
            delivered.addAndGet(value.getStackSize());
            return null;
        });
        return delivered.get();
    }

    private static IAEItemStack stack(long amount) {
        long[] size = { amount };
        return (IAEItemStack) Proxy.newProxyInstance(
            AssemblerMatrixTaskContracts.class.getClassLoader(),
            new Class<?>[] { IAEItemStack.class },
            (proxy, method, arguments) -> {
                switch (method.getName()) {
                    case "getStackSize":
                        return size[0];
                    case "setStackSize":
                        size[0] = (long) arguments[0];
                        return proxy;
                    case "copy":
                        return stack(size[0]);
                    case "writeToNBT":
                        ((NBTTagCompound) arguments[0]).setLong("Cnt", size[0]);
                        return null;
                    default:
                        throw new UnsupportedOperationException(method.getName());
                }
            });
    }

    private static NBTTagCompound fixture(long pending, long batch, long returns) {
        NBTTagCompound root = new NBTTagCompound();
        root.setTag("OUTPUT_ITEMS", stacks(pending));
        root.setTag("CACHED_OUTPUT_ITEMS", stacks(batch));
        root.setTag("INPUT_ITEMS", stacks(returns));
        return root;
    }

    private static NBTTagList stacks(long amount) {
        NBTTagList list = new NBTTagList();
        if (amount > 0) {
            NBTTagCompound tag = new NBTTagCompound();
            stack(amount).writeToNBT(tag);
            list.appendTag(tag);
        }
        return list;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
