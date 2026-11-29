package com.xyp.gtneverreset.common.machine.multiblock;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;

import gregtech.api.enums.HeatingCoilLevel;

record QuantumResearchOperatingPoint(int cwPerTick, BigInteger energyPerTick) {

    static final int MAX_TEMPERATURE = (int) HeatingCoilLevel.MAX.getHeat();
    static final int MIN_CIRCUIT = 1;
    static final int MAX_CIRCUIT = 8;
    static final int COMPUTATION_PER_CW = 16;
    static final int CW_PER_LITER = 1_000_000;
    static final int MIN_CW = 1_024;
    static final int MAX_CW = Integer.MAX_VALUE;
    static final BigInteger MIN_ENERGY = BigInteger.valueOf(122_880);
    static final BigInteger MAX_ENERGY = BigInteger.valueOf(8_246_337_208_320L);

    private static final double MIN_LOG_ENERGY = StrictMath.log10(MIN_ENERGY.doubleValue());
    private static final double MAX_LOG_ENERGY = StrictMath.log10(MAX_ENERGY.doubleValue());
    // Fit log10(E) = A * CW + B to the two energy endpoints.
    static final double ENERGY_COEFFICIENT = (MAX_LOG_ENERGY - MIN_LOG_ENERGY) / (MAX_CW - MIN_CW);
    static final double ENERGY_INTERCEPT = MIN_LOG_ENERGY - ENERGY_COEFFICIENT * MIN_CW;

    static QuantumResearchOperatingPoint fromSettings(int temperatureKelvin, int circuit) {
        int temperature = Math.max(1, Math.min(MAX_TEMPERATURE, temperatureKelvin));
        int configuration = Math.max(MIN_CIRCUIT, Math.min(MAX_CIRCUIT, circuit));
        // Both inputs contribute half the range. Use a common denominator to avoid rounding twice.
        int weightedSettings = temperature * MAX_CIRCUIT + MAX_TEMPERATURE * configuration;
        int cw = MIN_CW + (int) ((long) (MAX_CW - MIN_CW) * weightedSettings / (2 * MAX_TEMPERATURE * MAX_CIRCUIT));
        return fromComputation(cw);
    }

    static QuantumResearchOperatingPoint fromComputation(int cwPerTick) {
        if (cwPerTick <= MIN_CW) return new QuantumResearchOperatingPoint(MIN_CW, MIN_ENERGY);
        if (cwPerTick >= MAX_CW) return new QuantumResearchOperatingPoint(MAX_CW, MAX_ENERGY);

        double logEnergy = ENERGY_COEFFICIENT * cwPerTick + ENERGY_INTERCEPT;
        BigInteger energy = BigDecimal.valueOf(StrictMath.pow(10, logEnergy))
            .setScale(0, RoundingMode.CEILING)
            .toBigIntegerExact();
        return new QuantumResearchOperatingPoint(cwPerTick, energy);
    }

    long computationPerTick() {
        return (long) cwPerTick * COMPUTATION_PER_CW;
    }

    int coolantToDrain(int credit) {
        return (int) ((cwPerTick - (long) credit + CW_PER_LITER - 1) / CW_PER_LITER);
    }

    int coolantCreditAfter(int credit, int drained) {
        return (int) (credit + (long) drained * CW_PER_LITER - cwPerTick);
    }
}
