package com.xyp.gtneverreset.common.wand;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

/** Resumable connected or gap-limited search. All world access belongs to the caller's tick. */
public final class UniversalWandSearch {

    @FunctionalInterface
    public interface Matcher {

        boolean matches(int x, int y, int z);
    }

    @FunctionalInterface
    public interface Result {

        void accept(int x, int y, int z);
    }

    private static final int[][] NEIGHBORS = { { 1, 0, 0 }, { -1, 0, 0 }, { 0, 1, 0 }, { 0, -1, 0 }, { 0, 0, 1 },
        { 0, 0, -1 } };
    private final int limit, maxGap;
    private final boolean enhanced;
    private final Matcher matcher;
    private final Matcher available;
    // Each touched section holds one bit per normal search position or one byte per enhanced search position.
    // Zero is unseen, 1..129 encode gaps 0..128.
    private final Long2ObjectOpenHashMap<byte[]> bestGap = new Long2ObjectOpenHashMap<>();
    private final Frontier frontier = new Frontier();
    private long current;
    private int neighbor = 27;
    private int found;
    private boolean finished;

    UniversalWandSearch(int sx, int sy, int sz, int limit, boolean enhanced, int maxGap, Matcher matcher,
        Matcher available) {
        this.limit = limit;
        this.enhanced = enhanced;
        this.maxGap = maxGap;
        this.available = available;
        this.matcher = matcher;
        finished = limit <= 0;
        if (finished) return;
        visit(sx, sy, sz, 0);
        if (enhanced) expand(sx, sy, sz, 0);
        else frontier.add(pack(sx, sy, sz), 0);
    }

    public int getFound() {
        return found;
    }

    public boolean isFinished() {
        return finished;
    }

    boolean matches(int x, int y, int z) {
        return matcher.matches(x, y, z);
    }

    void harvestAll(Matcher harvest) {
        while (!finished) harvest(Integer.MAX_VALUE, Integer.MAX_VALUE, harvest);
    }

    int harvest(int probes, int attempts, Matcher harvest) {
        return advance(probes, attempts, (x, y, z) -> { if (!harvest.matches(x, y, z)) finished = true; });
    }

    public int advance(int budget, Result result) {
        return advance(budget, Integer.MAX_VALUE, result);
    }

    private int advance(int probes, int attempts, Result result) {
        int scanned = 0;
        while (!finished && scanned < probes && attempts > 0) {
            if ((enhanced || neighbor == 27) && frontier.isEmpty()) {
                finished = true;
                break;
            }
            scanned++;
            int x, y, z, gap;
            if (enhanced) {
                gap = frontier.gap();
                long position = frontier.remove();
                x = x(position);
                y = y(position);
                z = z(position);
                if (gap + 1 != (section(x, y, z)[index(x, y, z)] & 255)) continue;
            } else {
                if (neighbor == 27) {
                    current = frontier.remove();
                    neighbor = 0;
                }
                int offset = neighbor++;
                x = x(current) + offset / 9 - 1;
                y = y(current) + offset / 3 % 3 - 1;
                z = z(current) + offset % 3 - 1;
                gap = 0;
                if (!visit(x, y, z, 0)) continue;
            }
            if (!available.matches(x, y, z)) continue;
            if (!matcher.matches(x, y, z)) {
                if (enhanced && gap < maxGap) expand(x, y, z, gap + 1);
                continue;
            }
            if (enhanced) {
                if (gap > 0) visit(x, y, z, 0);
                expand(x, y, z, 0);
            } else frontier.add(pack(x, y, z), 0);
            found++;
            attempts--;
            result.accept(x, y, z);
            if (found >= limit) finished = true;
        }
        return scanned;
    }

    private void expand(int x, int y, int z, int gap) {
        for (int[] offset : NEIGHBORS) {
            int nx = x + offset[0], ny = y + offset[1], nz = z + offset[2];
            if (visit(nx, ny, nz, gap)) frontier.add(pack(nx, ny, nz), gap);
        }
    }

    private boolean visit(int x, int y, int z, int gap) {
        byte[] section = section(x, y, z);
        int cell = index(x, y, z);
        if (!enhanced) {
            int mask = 1 << (cell & 7);
            if ((section[cell >> 3] & mask) != 0) return false;
            section[cell >> 3] |= (byte) mask;
            return true;
        }
        int previous = section[cell] & 255;
        if (previous != 0 && previous <= gap + 1) return false;
        section[cell] = (byte) (gap + 1);
        return true;
    }

    private byte[] section(int x, int y, int z) {
        long key = pack(x >> 4, y >> 4, z >> 4);
        byte[] section = bestGap.get(key);
        if (section == null) {
            section = new byte[enhanced ? 4096 : 512];
            bestGap.put(key, section);
        }
        return section;
    }

    private static int index(int x, int y, int z) {
        return (x & 15) << 8 | (z & 15) << 4 | (y & 15);
    }

    private static long pack(int x, int y, int z) {
        return ((long) (x & 0x3ffffff) << 38) | ((long) (z & 0x3ffffff) << 12) | (y & 0xfff);
    }

    private static int x(long position) {
        return (int) (position >> 38);
    }

    private static int y(long position) {
        return (int) (position << 52 >> 52);
    }

    private static int z(long position) {
        return (int) (position << 26 >> 38);
    }

    /** Fixed-size pages avoid copying a large frontier when the next shell grows. */
    private static final class Frontier {

        private Page head = new Page(64), tail = head, spare;
        private int read, write;

        boolean isEmpty() {
            return head == tail && read == write;
        }

        void add(long position, int gap) {
            if (write == tail.positions.length) {
                tail.next = spare == null ? new Page(512) : spare;
                spare = null;
                tail = tail.next;
                write = 0;
            }
            tail.positions[write] = position;
            tail.gaps[write++] = (byte) gap;
        }

        int gap() {
            return head.gaps[read] & 255;
        }

        long remove() {
            long position = head.positions[read++];
            if (isEmpty()) {
                read = write = 0;
            } else if (read == head.positions.length) {
                spare = head;
                head = head.next;
                spare.next = null;
                read = 0;
            }
            return position;
        }

        private static final class Page {

            final long[] positions;
            final byte[] gaps;
            Page next;

            Page(int size) {
                positions = new long[size];
                gaps = new byte[size];
            }
        }
    }
}
