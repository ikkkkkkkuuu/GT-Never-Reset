package com.xyp.gtneverreset.common.crafting.line;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Solve intermediate material conservation exactly. Ambiguous branches stay under manual control. */
final class LineBalancer {

    private LineBalancer() {}

    static int[] balance(List<LinePlan.Step> steps, int capacity) {
        int n = steps.size();
        // A material usually occurs in only two steps, even on a 999-step line.
        Map<Object, TreeMap<Integer, BigInteger>> flows = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            int column = i;
            steps.get(i)
                .visit((key, amount, chance) -> {
                    if (chance > 0 && amount != 0) flows.computeIfAbsent(key.inputKey(), k -> new TreeMap<>())
                        .merge(column, BigInteger.valueOf(amount * chance), BigInteger::add);
                });
        }
        List<TreeMap<Integer, BigInteger>> pivots = new ArrayList<>(Collections.nCopies(n, null));
        for (var row : flows.values()) {
            row.values()
                .removeIf(value -> value.signum() == 0);
            boolean input = false, output = false;
            for (BigInteger net : row.values()) {
                input |= net.signum() < 0;
                output |= net.signum() > 0;
            }
            if (!input || !output) continue;
            while (!row.isEmpty()) {
                int i = row.firstKey();
                var pivot = pivots.get(i);
                if (pivot == null) {
                    pivots.set(i, row);
                    break;
                }
                BigInteger scale = row.get(i)
                    .negate();
                BigInteger leading = pivot.get(i);
                row.replaceAll((column, value) -> value.multiply(leading));
                pivot.forEach((column, value) -> row.merge(column, value.multiply(scale), BigInteger::add));
                row.values()
                    .removeIf(value -> value.signum() == 0);
                if (row.isEmpty()) break;
                BigInteger gcd = BigInteger.ZERO;
                for (BigInteger value : row.values()) gcd = gcd.gcd(value);
                for (var entry : row.entrySet()) {
                    BigInteger value = entry.getValue()
                        .divide(gcd);
                    if (value.bitLength() > 256) return null;
                    entry.setValue(value);
                }
            }
        }
        // A pivot may only depend on one independent scale. Reduce each disconnected line separately.
        int[] group = new int[n];
        BigInteger[] values = new BigInteger[n];
        for (int i = n - 1; i >= 0; i--) {
            var row = pivots.get(i);
            if (row == null) {
                values[i] = BigInteger.ONE;
                group[i] = i;
                continue;
            }
            int owner = -1;
            BigInteger need = BigInteger.ZERO;
            for (var entry : row.tailMap(i, false)
                .entrySet()) {
                int j = entry.getKey();
                if (owner != -1 && owner != group[j]) return null;
                owner = group[j];
                need = need.subtract(
                    entry.getValue()
                        .multiply(values[j]));
            }
            BigInteger leading = row.get(i);
            if (need.signum() != leading.signum()) return null;
            BigInteger divisor = need.gcd(leading);
            BigInteger factor = leading.abs()
                .divide(divisor);
            if (!BigInteger.ONE.equals(factor))
                for (int j = i + 1; j < n; j++) if (group[j] == owner) values[j] = values[j].multiply(factor);
            group[i] = owner;
            values[i] = need.abs()
                .divide(divisor);
            if (values[i].bitLength() > 31 || factor.bitLength() > 31) return null;
        }
        int[] result = new int[n];
        for (int i = 0; i < n; i++) {
            if (values[i].compareTo(BigInteger.valueOf(capacity)) > 0) return null;
            capacity -= result[i] = values[i].intValueExact();
        }
        return result;
    }
}
