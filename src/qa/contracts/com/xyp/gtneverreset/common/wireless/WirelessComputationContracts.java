package com.xyp.gtneverreset.common.wireless;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import com.xyp.gtneverreset.common.wireless.WirelessComputationAllocator.Receiver;

public final class WirelessComputationContracts {

    private static final int STRESS_RECEIVERS = 4000;

    public static void main(String[] args) {
        List<Receiver> elevatorNetwork = Arrays.asList(
            new Receiver(0, Integer.MAX_VALUE),
            new Receiver(1, 7000),
            new Receiver(1, 7000),
            new Receiver(1, 6000));
        check(22000, elevatorNetwork, 0, 2000, 7000, 7000, 6000);
        check(19000, elevatorNetwork, 0, 0, 6500, 6500, 6000);
        check(15000, elevatorNetwork, 0, 0, 5000, 5000, 5000);
        check(0, elevatorNetwork, 0, 0, 0, 0, 0);

        List<Receiver> wideNetwork = Arrays.asList(
            new Receiver(Integer.MIN_VALUE, Integer.MAX_VALUE),
            new Receiver(Integer.MAX_VALUE, Integer.MAX_VALUE),
            new Receiver(Integer.MAX_VALUE, Integer.MAX_VALUE),
            new Receiver(Integer.MAX_VALUE, 0));
        check(2L * Integer.MAX_VALUE + 1, wideNetwork, 0, 1, Integer.MAX_VALUE, Integer.MAX_VALUE, 0);
        check(
            Long.MAX_VALUE,
            wideNetwork,
            1,
            Integer.MAX_VALUE,
            Integer.MAX_VALUE,
            Integer.MAX_VALUE,
            0);
        check(Long.MAX_VALUE, Arrays.asList(), 0);

        List<Receiver> roundingNetwork = Arrays.asList(
            new Receiver(0, 1),
            new Receiver(0, 3),
            new Receiver(0, 4),
            new Receiver(0, 5),
            new Receiver(0, 0));
        check(6, roundingNetwork, 0, 1, 2, 2, 1, 0);
        check(6, roundingNetwork, 1, 1, 1, 2, 2, 0);
        check(6, roundingNetwork, 2, 1, 2, 1, 2, 0);
        check(6, roundingNetwork, -1, 1, 2, 1, 2, 0);

        checkDefaultReceiversAtScale();
        checkMixedReceiversAtScale();
        System.out.println("Wireless computation contracts passed");
    }

    private static void checkDefaultReceiversAtScale() {
        List<Receiver> receivers = Collections.nCopies(STRESS_RECEIVERS, new Receiver(0, Integer.MAX_VALUE));
        int[] expected = new int[STRESS_RECEIVERS];
        Arrays.fill(expected, 250);
        expected[0]++;
        expected[1]++;
        expected[STRESS_RECEIVERS - 1]++;
        check(1_000_003, receivers, STRESS_RECEIVERS - 1, expected);
    }

    private static void checkMixedReceiversAtScale() {
        List<Receiver> receivers = new ArrayList<>(STRESS_RECEIVERS);
        int[] limitedSupply = new int[STRESS_RECEIVERS];
        int[] fullPrioritySupply = new int[STRESS_RECEIVERS];
        for (int group = 0; group < STRESS_RECEIVERS / 4; group++) {
            receivers.add(new Receiver(2, 25));
            receivers.add(new Receiver(2, 3000));
            receivers.add(new Receiver(1, 100));
            receivers.add(new Receiver(-1, Integer.MAX_VALUE));
            int index = group * 4;
            limitedSupply[index] = 25;
            limitedSupply[index + 1] = group < 333 ? 1976 : 1975;
            fullPrioritySupply[index] = 25;
            fullPrioritySupply[index + 1] = 3000;
            fullPrioritySupply[index + 2] = 100;
            fullPrioritySupply[index + 3] = group < 123 ? 76 : 75;
        }
        check(2_000_333, receivers, 0, limitedSupply);
        check(3_200_123, receivers, 0, fullPrioritySupply);
    }

    private static void check(long supply, List<Receiver> receivers, long cycle, int... expected) {
        int[] actual = WirelessComputationAllocator.allocate(supply, receivers, cycle);
        if (!Arrays.equals(expected, actual)) {
            throw new AssertionError(
                "Supply " + supply + ", cycle " + cycle + ": expected " + Arrays.toString(expected) + ", got "
                    + Arrays.toString(actual));
        }
    }
}
