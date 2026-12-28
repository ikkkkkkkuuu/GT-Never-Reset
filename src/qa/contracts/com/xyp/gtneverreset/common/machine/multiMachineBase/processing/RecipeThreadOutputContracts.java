package com.xyp.gtneverreset.common.machine.multiMachineBase.processing;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

public final class RecipeThreadOutputContracts {

    public static void main(String[] args) {
        checkEmptyChannelCompatibility();
        int[] attempts = new int[8];
        for (int thread = 0; thread < 64; thread++) {
            var outputs = new RecipeThreadOutputs(null, null);
            require(outputs.isDeliveryDue(0, thread), "first delivery delayed");
            outputs.recordDeliveryAttempt(false);
            require(outputs.isDeliveryDue(1, thread), "one failure delayed the next tick");
            outputs.recordDeliveryAttempt(false);
            int retries = 0;
            for (int tick = 2; tick < 10; tick++) {
                if (!outputs.isDeliveryDue(tick, thread)) continue;
                attempts[tick - 2]++;
                retries++;
                outputs.recordDeliveryAttempt(false);
            }
            require(retries == 2, "a blocked thread was starved or retried too frequently");
            var restored = RecipeThreadOutputs.load(outputs.save());
            require(restored.isDeliveryDue(10, thread), "reload retained transient backoff");
            outputs.recordDeliveryAttempt(true);
            require(outputs.isDeliveryDue(10, thread), "partial delivery did not resume normal polling");
            outputs.recordDeliveryAttempt(false);
            require(outputs.isDeliveryDue(11, thread), "partial delivery did not reset the failure count");
        }
        for (int count : attempts) require(count == 16, "blocked output retries were not staggered");
        System.out.println("Recipe thread output contracts passed");
    }

    private static void checkEmptyChannelCompatibility() {
        var legacy = new NBTTagCompound();
        legacy.setTag("items", new NBTTagList());
        legacy.setTag("fluids", new NBTTagList());
        var task = new RecipeThreadTask(9, 512, 100, 3, RecipeThreadOutputs.load(legacy), 7);
        var saved = task.save();
        require(saved.hasKey("outputs", 10), "missing empty output compound");
        var outputs = saved.getCompoundTag("outputs");
        require(!outputs.hasKey("items") && !outputs.hasKey("fluids"), "serialized empty channel lists");
        require(
            outputs.getTagList("items", 10)
                .tagCount() == 0
                && outputs.getTagList("fluids", 10)
                    .tagCount() == 0,
            "old reader did not observe empty channels");
        var second = task.save();
        outputs.setTag("items", new NBTTagList());
        require(
            !second.getCompoundTag("outputs")
                .hasKey("items"),
            "saves share a mutable output tag");
        var restored = RecipeThreadTask.load(second);
        require(
            restored.getThread() == 9 && restored.getEUt() == 512
                && restored.getDuration() == 100
                && restored.getParallels() == 3
                && restored.getProgress() == 7,
            "empty output task changed on reload");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
