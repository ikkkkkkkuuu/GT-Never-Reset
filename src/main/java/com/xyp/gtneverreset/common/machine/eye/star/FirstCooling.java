package com.xyp.gtneverreset.common.machine.eye.star;

import java.util.Locale;

import com.xyp.gtneverreset.common.gui.modularui.BTSText;
import com.xyp.gtneverreset.common.machine.eye.field.FieldState;
import com.xyp.gtneverreset.common.machine.eye.field.StepInputs;
import com.xyp.gtneverreset.common.machine.eye.field.StepResult;

/**
 * D-49 First Cooling, T4 → T5 (d49-build-plan.md §7.5): the first Sirius B batch, under plain T5 rules (the white
 * dwarf assembled at Θ +90, the cooling setpoint ramping to −90 over 7,200 Eye-seconds). It runs at parallel 1 before
 * T5 is unlocked. The runtime decides it at the batch's end: mean Y ≥ 0.9 and no fracture unlocks T5 and consumes the
 * Subspace Cooling Core; a fracture, or a mean Y below 0.9, keeps the core and the next charge is another attempt.
 * The batch's Black Dwarf Matter is emitted either way (salvage or full).
 */
public final class FirstCooling extends EyeTransition {

    /** The batch mean Y the First Cooling needs (and the T5 → T6 milestone's "good batch"). */
    public static final double MEAN_Y = 0.9;

    FirstCooling() {
        super(Type.FIRST_COOLING);
    }

    @Override
    public void tick(FieldState s, int zone, StepInputs in, StepResult out) {
        t++;
    }

    /** The phase line, with the batch's progress and its mean Y so far. */
    String line(FieldState s) {
        if (s == null || s.batch == null) return phaseLine();
        // @formatter:off
        // #tr gtneverreset.beyond_the_stars.eye.phase.first_cooling.batch
        // # First Cooling: the first batch %s / 7,200 Eye-s, mean Y so far %s (needs %s and no fracture)
        // # zh_CN 首次冷却：首批已进行 %s / 7,200 和谐之眼秒，当前平均产率 Y 为 %s（须达到 %s 且无破裂）
        // @formatter:on
        return BTSText.lang(
            "gtneverreset.beyond_the_stars.eye.phase.first_cooling.batch",
            String.format(Locale.ROOT, "%.0f", s.batch.eyeT),
            String.format(Locale.ROOT, "%.3f", s.batch.n > 0 ? s.batch.ySum / s.batch.n : 0),
            String.format(Locale.ROOT, "%.1f", MEAN_Y));
    }

    @Override
    public String phaseLine() {
        // #tr gtneverreset.beyond_the_stars.eye.phase.first_cooling.start
        // # First Cooling: the first batch (mean Y %s and no fracture unlocks T5)
        // # zh_CN 首次冷却：首批平均产率 Y 达到 %s 且无破裂即可解锁 T5
        return BTSText.lang("gtneverreset.beyond_the_stars.eye.phase.first_cooling.start", MEAN_Y);
    }
}
