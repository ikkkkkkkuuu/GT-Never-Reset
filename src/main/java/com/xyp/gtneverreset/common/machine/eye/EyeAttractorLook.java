package com.xyp.gtneverreset.common.machine.eye;

import net.minecraft.nbt.NBTTagCompound;

import com.xyp.gtneverreset.common.machine.eye.field.AttractorField;
import com.xyp.gtneverreset.common.machine.eye.field.FieldState;
import com.xyp.gtneverreset.common.machine.eye.field.StellarField;
import com.xyp.gtneverreset.common.machine.eye.star.EyeStarRuntime;
import com.xyp.gtneverreset.common.machine.eye.star.Infall;

/** Render state of a Great Attractor, with event times in world ticks. */
public record EyeAttractorLook(byte beamGrade, float beamRho, float beamRhoMax, float phi, byte flowState,
    byte flowSide, byte flowSize, long flowAt, long captureAt, byte captureCount, int galaxies, float ramp,
    float voidPressure) {

    public static final byte FLOW_NONE = 0;
    public static final byte FLOW_WARN_ACCEPT = 1;
    public static final byte FLOW_WARN_DECLINE = 2;
    public static final byte FLOW_SURGE = 3;
    public static final byte FLOW_PASSING = 4;

    static EyeAttractorLook of(EyeStarRuntime runtime, long now) {
        FieldState field = runtime.fieldState();
        if (field == null) return null;
        var attractor = runtime.attractor();
        FieldState.Flow flow = field.flow;
        byte state = FLOW_NONE;
        int side = 0;
        int size = 0;
        long arrival = 0;
        if (flow != null && field.tier.attractor) {
            if (flow.left > 0) {
                state = FLOW_SURGE;
                arrival = now - 20L * flow.tau;
            } else if (flow.warned) {
                state = flow.accepted ? FLOW_WARN_ACCEPT : FLOW_WARN_DECLINE;
                arrival = now + Math.round((flow.next - field.t) * 20);
            }
            if (state != FLOW_NONE) {
                side = flow.sign;
                size = flow.size;
            } else if (attractor.passT() >= 0 && field.t - attractor.passT() < AttractorField.FLOW_DUR) {
                state = FLOW_PASSING;
                arrival = now - 20L * (field.t - attractor.passT());
                side = attractor.passSign();
                size = attractor.passSize();
            }
        }
        long capture = attractor.captureT() < 0 ? 0 : now - 20L * (field.t - attractor.captureT());
        return new EyeAttractorLook(
            (byte) (attractor.firing() ? attractor.grade() : 0),
            field.beam == null ? 0f : (float) field.beam.rho,
            (float) attractor.rhoMax(),
            (float) (1 + field.flowA),
            state,
            (byte) side,
            (byte) size,
            arrival,
            capture,
            (byte) Math.min(127, attractor.captureN()),
            (int) Math.min(Integer.MAX_VALUE, runtime.milestones().galaxies),
            runtime.transition() instanceof Infall infall ? (float) infall.vRamp() : 1f,
            (float) field.x[StellarField.V]);
    }

    public boolean differs(EyeAttractorLook previous) {
        return previous == null || beamGrade != previous.beamGrade
            || Math.abs(beamRho - previous.beamRho) > 0.05f * Math.max(1f, beamRho)
            || beamRhoMax != previous.beamRhoMax
            || Math.abs(phi - previous.phi) > 0.05f
            || flowState != previous.flowState
            || flowSide != previous.flowSide
            || flowSize != previous.flowSize
            || Math.abs(flowAt - previous.flowAt) > 40
            || Math.abs(captureAt - previous.captureAt) > 40
            || captureCount != previous.captureCount
            || galaxies != previous.galaxies
            || Math.abs(ramp - previous.ramp) > 0.02f
            || Math.abs(voidPressure - previous.voidPressure) > 2f;
    }

    public NBTTagCompound write() {
        var tag = new NBTTagCompound();
        tag.setByte("g", beamGrade);
        tag.setFloat("rho", beamRho);
        tag.setFloat("rhoMax", beamRhoMax);
        tag.setFloat("phi", phi);
        tag.setByte("fs", flowState);
        tag.setByte("fside", flowSide);
        tag.setByte("fsize", flowSize);
        tag.setLong("fAt", flowAt);
        tag.setLong("capAt", captureAt);
        tag.setByte("capN", captureCount);
        tag.setInteger("gal", galaxies);
        tag.setFloat("vRamp", ramp);
        tag.setFloat("V", voidPressure);
        return tag;
    }

    public static EyeAttractorLook read(NBTTagCompound tag) {
        if (!tag.hasKey("g")) return null;
        return new EyeAttractorLook(
            tag.getByte("g"),
            tag.getFloat("rho"),
            tag.getFloat("rhoMax"),
            tag.getFloat("phi"),
            tag.getByte("fs"),
            tag.getByte("fside"),
            tag.getByte("fsize"),
            tag.getLong("fAt"),
            tag.getLong("capAt"),
            tag.getByte("capN"),
            tag.getInteger("gal"),
            tag.getFloat("vRamp"),
            tag.getFloat("V"));
    }
}
