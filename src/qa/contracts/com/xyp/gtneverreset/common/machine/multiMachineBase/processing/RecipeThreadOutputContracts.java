package com.xyp.gtneverreset.common.machine.multiMachineBase.processing;

public final class RecipeThreadOutputContracts {

    public static void main(String[] args) {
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

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
