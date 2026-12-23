package com.xyp.gtneverreset.common.crafting.line;

import java.math.BigInteger;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Solve intermediate material conservation exactly. Ambiguous branches stay under manual control. */
final class LineBalancer {

    private LineBalancer() {}

    static int[] balance(List<LinePlan.Step> steps, int capacity) {
        int n = steps.size();
        Map<LineMaterial, long[]> flows = new LinkedHashMap<>();
        for (int i = 0; i < n; i++) {
            int column = i;
            steps.get(i)
                .visit(
                    (key, amount, chance) -> {
                        if (chance == 10000 && amount != 0)
                            flows.computeIfAbsent(key, k -> new long[n])[column] += amount;
                    });
        }
        BigInteger[][] pivots = new BigInteger[n][];
        for (long[] flow : flows.values()) {
            boolean input = false, output = false;
            for (long net : flow) {
                input |= net < 0;
                output |= net > 0;
            }
            if (!input || !output) continue;
            BigInteger[] row = Arrays.stream(flow)
                .mapToObj(BigInteger::valueOf)
                .toArray(BigInteger[]::new);
            for (int i = 0; i < n; i++) {
                if (row[i].signum() == 0) continue;
                if (pivots[i] == null) {
                    pivots[i] = row;
                    break;
                }
                BigInteger[] pivot = pivots[i];
                BigInteger scale = row[i], gcd = BigInteger.ZERO;
                for (int j = i + 1; j < n; j++) {
                    row[j] = row[j].multiply(pivot[i])
                        .subtract(pivot[j].multiply(scale));
                    gcd = gcd.gcd(row[j]);
                }
                if (gcd.signum() == 0) break;
                for (int j = i + 1; j < n; j++) {
                    row[j] = row[j].divide(gcd);
                    if (row[j].bitLength() > 256) return null;
                }
            }
        }
        // A pivot may only depend on one independent scale. Reduce each disconnected line separately.
        int[] group = new int[n];
        BigInteger[] values = new BigInteger[n];
        for (int i = n - 1; i >= 0; i--) {
            BigInteger[] row = pivots[i];
            if (row == null) {
                values[i] = BigInteger.ONE;
                group[i] = i;
                continue;
            }
            int owner = -1;
            BigInteger need = BigInteger.ZERO;
            for (int j = i + 1; j < n; j++) {
                if (row[j].signum() == 0) continue;
                if (owner != -1 && owner != group[j]) return null;
                owner = group[j];
                need = need.subtract(row[j].multiply(values[j]));
            }
            if (need.signum() != row[i].signum()) return null;
            BigInteger divisor = need.gcd(row[i]);
            BigInteger factor = row[i].abs()
                .divide(divisor);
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
