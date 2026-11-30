package com.xyp.gtneverreset.common.wireless;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;

import com.github.bsideup.jabel.Desugar;

final class WirelessComputationAllocator {

    private static final Comparator<IndexedReceiver> RECEIVER_ORDER = Comparator.comparingInt(IndexedReceiver::priority)
        .reversed()
        .thenComparingInt(IndexedReceiver::limit);

    private WirelessComputationAllocator() {}

    static int[] allocate(long supply, List<Receiver> receivers, long cycle) {
        int[] allocations = new int[receivers.size()];
        if (supply <= 0 || allocations.length == 0) return allocations;

        Receiver first = receivers.get(0);
        if (hasUniformSettings(receivers, first)) {
            allocateUniform(supply, first.limit(), cycle, allocations);
            return allocations;
        }

        List<IndexedReceiver> ordered = new ArrayList<>(allocations.length);
        int index = 0;
        for (Receiver receiver : receivers) {
            if (receiver.limit() > 0) ordered.add(new IndexedReceiver(index, receiver.priority(), receiver.limit()));
            index++;
        }
        ordered.sort(RECEIVER_ORDER);

        int start = 0;
        while (supply > 0 && start < ordered.size()) {
            int priority = ordered.get(start)
                .priority();
            int end = start + 1;
            while (end < ordered.size() && ordered.get(end)
                .priority() == priority) end++;
            supply = allocatePriority(supply, ordered, start, end, cycle, allocations);
            start = end;
        }
        return allocations;
    }

    private static boolean hasUniformSettings(List<Receiver> receivers, Receiver first) {
        for (Receiver receiver : receivers) {
            if (receiver.priority() != first.priority() || receiver.limit() != first.limit()) return false;
        }
        return true;
    }

    private static void allocateUniform(long supply, int limit, long cycle, int[] allocations) {
        if (limit <= 0) return;
        int count = allocations.length;
        long allocated = Math.min(supply, (long) limit * count);
        Arrays.fill(allocations, (int) (allocated / count));
        int recipient = (int) Math.floorMod(cycle, (long) count);
        int remainder = (int) (allocated % count);
        for (int extra = 0; extra < remainder; extra++) {
            allocations[recipient]++;
            recipient++;
            if (recipient == count) recipient = 0;
        }
    }

    private static long allocatePriority(long supply, List<IndexedReceiver> ordered, int start, int end, long cycle,
        int[] allocations) {
        for (int current = start; current < end; current++) {
            IndexedReceiver receiver = ordered.get(current);
            int count = end - current;
            if ((long) receiver.limit() * count <= supply) {
                allocations[receiver.index()] = receiver.limit();
                supply -= receiver.limit();
                continue;
            }

            // All remaining receivers can take the equal share, including any integer remainder.
            int share = (int) (supply / count);
            int remainder = (int) (supply % count);
            for (int recipient = current; recipient < end; recipient++) {
                allocations[ordered.get(recipient)
                    .index()] = share;
            }
            int recipient = current + (int) Math.floorMod(cycle, (long) count);
            for (int extra = 0; extra < remainder; extra++) {
                allocations[ordered.get(recipient)
                    .index()]++;
                recipient++;
                if (recipient == end) recipient = current;
            }
            return 0;
        }
        return supply;
    }

    @Desugar
    record Receiver(int priority, int limit) {}

    @Desugar
    private record IndexedReceiver(int index, int priority, int limit) {}
}
