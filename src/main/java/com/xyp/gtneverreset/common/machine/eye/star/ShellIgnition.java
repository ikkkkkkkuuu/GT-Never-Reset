package com.xyp.gtneverreset.common.machine.eye.star;

import static com.xyp.gtneverreset.common.machine.eye.field.StellarField.P;
import static com.xyp.gtneverreset.common.machine.eye.field.StellarField.TH;

import com.xyp.gtneverreset.common.gui.modularui.BTSText;
import com.xyp.gtneverreset.common.machine.eye.field.EventDef;
import com.xyp.gtneverreset.common.machine.eye.field.FieldState;
import com.xyp.gtneverreset.common.machine.eye.field.StepInputs;
import com.xyp.gtneverreset.common.machine.eye.field.StepResult;
import com.xyp.gtneverreset.common.machine.eye.field.TierParams;

/**
 * D-49 Shell Ignition, T2 → T3: Sirius A becomes Arcturus (d49-build-plan.md §7.3, plan reading R-4). 250,000 L of
 * Excited Stellar Plasma are taken when it begins. The core heat gauge Θ appears at 0 and ramps in over 600 s with
 * {@code s = t/600}: {@code d_Θ = 1.0·s}, {@code g_Θ = +0.01·s}, and P gains the coupling {@code 0.02·Θ·s}. P keeps
 * Sirius A's parameters; the T3 trim table applies from the start (Θ needs Super Coolant) and the ash is off. It
 * ends in one forced helium flash: the event channel warns at t = 585, Θ takes +30·q for t = 600..602, and the star is
 * Arcturus at t = 603 if it survived.
 */
public final class ShellIgnition extends EyeTransition {

    public static final int RAMP = 600;
    /** The forced flash hits at t = 600, 601, 602; success at t = 603 (the tick count reaches 604). */
    public static final int FLASH_AT = 600;
    public static final int END = 604;
    /** Excited Stellar Plasma taken at the start. */
    public static final long ESPM = 250_000L;
    private static final int[] GAUGES = { P, TH };

    ShellIgnition() {
        super(Type.SHELL_IGNITION);
    }

    private double ramp() {
        return Math.min(1.0, t / (double) RAMP);
    }

    @Override
    void onBegin(FieldState s) {
        s.x[TH] = 0;
        s.ev = new FieldState.EventState((double) s.t + FLASH_AT);
    }

    @Override
    public EventDef event(TierParams tier, FieldState s) {
        return TierParams.T3.event;
    }

    @Override
    public int[] gauges(TierParams tier) {
        return GAUGES;
    }

    @Override
    public double gain(TierParams tier, int k) {
        return k == TH ? 0.01 * ramp() : tier.gain(k);
    }

    @Override
    public double coupling(TierParams tier, double[] x, int k) {
        return k == P ? 0.02 * x[TH] * ramp() : 0;
    }

    @Override
    public double[] drift(TierParams tier, StepInputs in) {
        final double[] d = tier.drift(in.feed, in.r);
        d[TH] = 1.0 * ramp();
        return d;
    }

    @Override
    public boolean ash(TierParams tier) {
        return false;
    }

    @Override
    public TierParams trimTable(TierParams tier) {
        return TierParams.T3;
    }

    @Override
    public void tick(FieldState s, int zone, StepInputs in, StepResult out) {
        t++;
        if (t >= END) {
            becomeTier(s, TierParams.T3, in, out);
            out.transitionSuccess = true;
        }
    }

    @Override
    public String phaseLine() {
        // #tr gtneverreset.beyond_the_stars.eye.phase.shell_ignition
        // # Shell Ignition: %s / %s s, Θ ramp %s %%
        // # zh_CN 壳层点火：%s / %s s，Θ 升高进度 %s%%
        final String stage = BTSText
            .lang("gtneverreset.beyond_the_stars.eye.phase.shell_ignition", t, END - 1, Math.round(ramp() * 100));
        if (t < FLASH_AT - 15) {
            // #tr gtneverreset.beyond_the_stars.eye.phase.shell.warning
            // # (forced helium flash warned at 585 s, hits at 600-602 s)
            // # zh_CN （585 s 预警强制氦闪，600–602 s 发生）
            return BTSText.cat(stage, " ", BTSText.lang("gtneverreset.beyond_the_stars.eye.phase.shell.warning"));
        }
        if (t < FLASH_AT) {
            // #tr gtneverreset.beyond_the_stars.eye.phase.shell.countdown
            // # (FORCED HELIUM FLASH in %s s: pre-cool Θ)
            // # zh_CN （%s s 后发生强制氦闪，请提前降低 Θ）
            return BTSText
                .cat(stage, " ", BTSText.lang("gtneverreset.beyond_the_stars.eye.phase.shell.countdown", FLASH_AT - t));
        }
        // #tr gtneverreset.beyond_the_stars.eye.phase.shell.flash
        // # (forced helium flash)
        // # zh_CN （强制氦闪）
        return BTSText.cat(stage, " ", BTSText.lang("gtneverreset.beyond_the_stars.eye.phase.shell.flash"));
    }
}
