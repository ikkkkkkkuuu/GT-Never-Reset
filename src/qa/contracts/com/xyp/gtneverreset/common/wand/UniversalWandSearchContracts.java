package com.xyp.gtneverreset.common.wand;

import java.util.HashSet;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

public final class UniversalWandSearchContracts {

    public static void main(String[] args) {
        checkLine(2, 20, false, Set.of(3, 6, 10), Set.of(3, 6));
        checkLine(2, 20, true, Set.of(3, 6, 10), Set.of(3, 6));
        checkLine(128, 20, true, Set.of(129, 258, 388), Set.of(129, 258));
        checkLine(2, 1, true, Set.of(3, 6), Set.of(3));
        checkUnavailableMatch(false, 10);
        checkUnavailableMatch(true, 10);
        checkUnavailableMatch(false, 2);
        checkUnavailableMatch(true, 2);
        checkSlices(false);
        checkSlices(true);
        checkSparseRadius();
        Set<Integer> result = new HashSet<>();
        UniversalWandSearch blocked = new UniversalWandSearch(
            0,
            0,
            0,
            20,
            true,
            128,
            (x, y, z) -> x == 3,
            (x, y, z) -> y == 0 && z == 0 && x >= 0 && x != 2 && x < 10);
        while (!blocked.isFinished()) blocked.advance(1, (x, y, z) -> result.add(x));
        if (!result.isEmpty()) throw new AssertionError("Search crossed unavailable blocks");
        UniversalWandSearch normal = new UniversalWandSearch(
            0,
            0,
            0,
            20,
            false,
            128,
            (x, y, z) -> x == 1 && y == 1 && z == 1 || x == 3 && y == 1 && z == 1,
            (x, y, z) -> true);
        while (!normal.isFinished()) normal.advance(1, (x, y, z) -> result.add(x));
        if (!result.equals(Set.of(1))) throw new AssertionError("Normal diagonal connectivity changed");
        System.out.println("Universal wand search contracts passed");
    }

    private static void checkSlices(boolean enhanced) {
        int sx = -29_999_984, sz = 29_999_984;
        Set<Integer> hits = new HashSet<>();
        var search = new UniversalWandSearch(
            sx,
            0,
            sz,
            4000,
            enhanced,
            128,
            (x, y, z) -> true,
            (x, y, z) -> Math.abs(x - sx) <= 7 && Math.abs(y) <= 7 && Math.abs(z - sz) <= 7);
        UniversalWandSearch.Matcher harvest = (x, y, z) -> {
            int id = ((x - sx + 7) * 15 + y + 7) * 15 + z - sz + 7;
            if (!hits.add(id) || x == sx && y == 0 && z == sz) throw new AssertionError("Repeated " + id);
            return true;
        };
        if (search.harvest(0, 1, harvest) != 0 || search.harvest(1, 0, harvest) != 0 || !hits.isEmpty())
            throw new AssertionError("Zero budget advanced search");
        while (!search.isFinished()) {
            int before = hits.size();
            int scanned = search.harvest(41, 3, harvest);
            if (scanned > 41 || hits.size() - before > 3 || scanned == 0 && !search.isFinished())
                throw new AssertionError("Slice did not respect both limits");
        }
        if (hits.size() != 15 * 15 * 15 - 1 || search.getFound() != hits.size())
            throw new AssertionError("Missed targets across queue pages or section boundaries");

        var cancelled = new UniversalWandSearch(0, 0, 0, 10, enhanced, 1, (x, y, z) -> true, (x, y, z) -> true);
        cancelled.harvest(4096, 32, (x, y, z) -> false);
        if (!cancelled.isFinished() || cancelled.getFound() != 1 || cancelled.harvest(4096, 32, harvest) != 0)
            throw new AssertionError("Cancelled search resumed");
    }

    private static void checkSparseRadius() {
        AtomicInteger probes = new AtomicInteger();
        var search = new UniversalWandSearch(0, 128, 0, 1, true, 128, (x, y, z) -> {
            probes.incrementAndGet();
            return false;
        }, (x, y, z) -> y >= 0 && y < 256);
        int slices = 0;
        while (!search.isFinished()) {
            int visited = search
                .harvest(4096, 32, (x, y, z) -> { throw new AssertionError("Isolated origin acquired a target"); });
            if (visited > 4096 || ++slices > 708) throw new AssertionError("Probe budget or traversal changed");
        }
        // Manhattan ball through distance 129, minus the origin and the seven cells outside Y 0..255.
        if (probes.get() != 2_895_871 || slices != 708) throw new AssertionError("Sparse search coverage");
    }

    private static void checkUnavailableMatch(boolean enhanced, int limit) {
        Set<Integer> matches = Set.of(-2, -1, 1, 2);
        Set<Integer> harvested = new HashSet<>();
        UniversalWandSearch search = new UniversalWandSearch(
            0,
            0,
            0,
            limit,
            enhanced,
            4,
            (x, y, z) -> y == 0 && z == 0 && matches.contains(x),
            (x, y, z) -> y == 0 && z == 0 && x >= -2 && x <= 2 && x != -1);
        search.harvestAll((x, y, z) -> harvested.add(x));
        if (!harvested.equals(Set.of(1, 2)) || search.getFound() != harvested.size()) throw new AssertionError(
            "Unavailable match affected traversal or the mining limit (enhanced=" + enhanced
                + ", limit="
                + limit
                + "): "
                + harvested);
    }

    private static void checkLine(int gap, int limit, boolean harvest, Set<Integer> ores, Set<Integer> expected) {
        Set<Integer> remaining = new HashSet<>(ores);
        Set<Integer> result = new HashSet<>();
        UniversalWandSearch search = new UniversalWandSearch(
            0,
            0,
            0,
            limit,
            true,
            gap,
            (x, y, z) -> remaining.contains(x),
            (x, y, z) -> y == 0 && z == 0 && x >= 0 && x <= 600);
        while (!search.isFinished()) search.advance(1, (x, y, z) -> {
            if (!result.add(x)) throw new AssertionError("Duplicate harvest at " + x);
            if (harvest) remaining.remove(x);
        });
        if (!result.equals(expected) || search.getFound() != expected.size())
            throw new AssertionError("Gap " + gap + ": expected " + expected + ", got " + result);
    }
}
