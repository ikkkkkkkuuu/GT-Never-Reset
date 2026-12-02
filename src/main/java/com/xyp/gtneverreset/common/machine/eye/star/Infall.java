package com.xyp.gtneverreset.common.machine.eye.star;

import java.util.Locale;

import net.minecraft.nbt.NBTTagCompound;

import com.xyp.gtneverreset.common.gui.modularui.BTSFormat;
import com.xyp.gtneverreset.common.gui.modularui.BTSText;
import com.xyp.gtneverreset.common.machine.eye.field.AttractorField;
import com.xyp.gtneverreset.common.machine.eye.field.FieldState;
import com.xyp.gtneverreset.common.machine.eye.field.InfallOverlay;
import com.xyp.gtneverreset.common.machine.eye.field.StepInputs;
import com.xyp.gtneverreset.common.machine.eye.field.StepResult;
import com.xyp.gtneverreset.common.machine.eye.field.TierParams;

/**
 * P5 The Infall, T8 → T9 (p5-t9-t10.md §2.8). The field part is {@link InfallOverlay} (the prototype's
 * {@code beginInfall} and its 'in' rules, bit for bit); this class carries it through the runtime and NBT. 1,800 s: the
 * object becomes the Great Attractor at once (T9 field rules), V ramps in over 600 s, the demand ramps 6 → 24 Bu/t,
 * the charge drains Superdense Ergomatter 10 L/s (× p), a forced Galactic Flow of 6 arrives at 1,200 s; then Stable for
 * 120 s in a row (from 1,500 s, after the flow) lights the Attractor, unlocks T9 and consumes the Attractor Seed Core.
 * A failure is soft (Q-P5-5): the Milky Way is thrown back out still lit at T8, Integrity 50; the charge is spent and
 * the core stays in escrow.
 */
public final class Infall extends EyeTransition {

    InfallOverlay in;

    Infall() {
        super(Type.INFALL);
    }

    public InfallOverlay overlay() {
        return in;
    }

    @Override
    void onBegin(FieldState s) {
        in = InfallOverlay.begin(s);
    }

    @Override
    public double[] drift(TierParams t, FieldState s, StepInputs i, StepResult out) {
        return in == null ? super.drift(t, s, i, out) : in.drift(t, s, i, out);
    }

    @Override
    public void onFlowEnded() {
        if (in != null) in.onFlowEnded();
    }

    @Override
    public void onFail(FieldState s, StepInputs i, StepResult out) {
        if (in != null) in.onFail(s, i, out);
    }

    @Override
    public void tick(FieldState s, int zone, StepInputs i, StepResult out) {
        t++;
        if (in != null) in.tick(s, zone, i, out);
    }

    /** The burst demand now, Bu/t (6 → 24 over 1,800 s; also β's normaliser). */
    public double demand() {
        return in == null ? InfallOverlay.DEMAND_FROM : in.demand();
    }

    /** V's ramp-in, 0..1 over the first 600 s (the render's vRamp). */
    public double vRamp() {
        return in == null ? 0 : in.vRamp();
    }

    public double progress() {
        return in == null ? 0 : Math.min(1, in.st / (double) InfallOverlay.DEADLINE);
    }

    @Override
    public int phase() {
        return in == null ? 1 : in.phase();
    }

    @Override
    public int phases() {
        return 3;
    }

    @Override
    public String phaseLine() {
        // #tr gtneverreset.beyond_the_stars.eye.phase.infall.start
        // # The Infall, starting
        // # zh_CN 坠入跃迁，正在启动
        if (in == null) return BTSText.lang("gtneverreset.beyond_the_stars.eye.phase.infall.start");
        if (in.phase() < 3) {
            final int toFlow = AttractorField.FORCED_AT - in.st;
            // @formatter:off
            // #tr gtneverreset.beyond_the_stars.eye.phase.infall.demand
            // # The Infall, %s / %s s: demand %s (6 -> 24 Bu/t), V ramp %s %%, Superdense Ergomatter 10 L/s x p;
            // # zh_CN 坠入跃迁，%s / %s s：需求 %s（6 → 24 Bu/t），V 升高进度 %s%%，消耗超致密能层物质 10 L/s × p；
            // @formatter:on
            final String stage = BTSText.lang(
                "gtneverreset.beyond_the_stars.eye.phase.infall.demand",
                in.st,
                InfallOverlay.DURATION,
                BTSFormat.buEuShort(in.demand()),
                String.format(Locale.ROOT, "%.0f", 100 * in.vRamp()));
            if (toFlow > 0) {
                // #tr gtneverreset.beyond_the_stars.eye.phase.infall.flow_arrival
                // # the forced flow of 6 arrives in %s s
                // # zh_CN %s s 后强制出现规模为 6 的星系流
                return BTSText.cat(
                    stage,
                    " ",
                    BTSText.lang("gtneverreset.beyond_the_stars.eye.phase.infall.flow_arrival", toFlow));
            }
            // #tr gtneverreset.beyond_the_stars.eye.phase.infall.flow_hold
            // # the forced flow is in the core (hold it)
            // # zh_CN 强制星系流已进入核心，请维持束缚
            return BTSText.cat(stage, " ", BTSText.lang("gtneverreset.beyond_the_stars.eye.phase.infall.flow_hold"));
        }
        // #tr gtneverreset.beyond_the_stars.eye.phase.infall.settle
        // # The Infall, settle: Stable streak %s / %s s, deadline %s s (now %s s)
        // # zh_CN 坠入跃迁，稳定阶段：连续稳定 %s / %s s，时限 %s s（当前 %s s）
        return BTSText.lang(
            "gtneverreset.beyond_the_stars.eye.phase.infall.settle",
            in.streak,
            InfallOverlay.SETTLE_STREAK,
            InfallOverlay.DEADLINE,
            in.st);
    }

    @Override
    void writeExtra(NBTTagCompound nbt) {
        if (in == null) return;
        nbt.setInteger("st", in.st);
        nbt.setInteger("streak", in.streak);
        nbt.setBoolean("flowDone", in.flowDone);
        nbt.setBoolean("begun", true);
    }

    @Override
    void readExtra(NBTTagCompound nbt) {
        if (!nbt.getBoolean("begun")) return;
        in = InfallOverlay.restore(nbt.getInteger("st"), nbt.getInteger("streak"), nbt.getBoolean("flowDone"));
    }
}
