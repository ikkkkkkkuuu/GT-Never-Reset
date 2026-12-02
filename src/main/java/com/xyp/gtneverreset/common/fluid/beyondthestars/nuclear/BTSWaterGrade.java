package com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear;

import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.FluidStack;

import gregtech.api.enums.Materials;
import gregtech.api.util.GTModHandler;
import gregtech.common.tileentities.machines.multi.purification.PurifiedWaterHelpers;

/** Shared water grades for fuel reconversion and reactor feedwater. */
public final class BTSWaterGrade {

    /** The highest purified rung the Purification Plant produces. */
    public static final int MAX_GRADE = 8;

    /** Distilled water: the bottom rung of the fuel-line ladder, and the x0.5 yield penalty. */
    public static final int DISTILLED = 0;

    /** Not a water this ladder recognises (plain water, an unknown fluid, or nothing at all). */
    public static final int NOT_GRADED = -1;

    private BTSWaterGrade() {}

    public static int gradeOf(FluidStack fs) {
        if (fs == null || fs.getFluid() == null) return NOT_GRADED;
        // GregTech returns tier zero for both regular water and distilled water.
        final FluidStack distilled = GTModHandler.getDistilledWater(1L);
        if (distilled != null && fs.isFluidEqual(distilled)) return DISTILLED;
        final int tier = PurifiedWaterHelpers.getWaterTier(fs);
        return tier >= 1 && tier <= MAX_GRADE ? tier : NOT_GRADED;
    }

    public static int yieldMilli(int grade) {
        if (grade == DISTILLED) return 500;
        if (grade < 1 || grade > MAX_GRADE) return 0;
        return 1000 + (grade - 1) * 500;
    }

    public static int outputMilli(int grade) {
        if (grade < 1 || grade > MAX_GRADE) return 1000;
        return 1000 + grade * 50;
    }

    /** {@link #outputMilli} straight off a hatch's fluid, for callers holding a stack. */
    public static int outputMilliOf(FluidStack fs) {
        return outputMilli(gradeOf(fs));
    }

    public static int powderFor(int grade) {
        return 4 * yieldMilli(grade) / 1000;
    }

    public static FluidStack fluidFor(int grade, int litres) {
        if (grade == DISTILLED) return GTModHandler.getDistilledWater(litres);
        if (grade < 1 || grade > MAX_GRADE) return null;
        final Materials material = PurifiedWaterHelpers.getPurifiedWaterTier(grade);
        return material == null ? null : material.getFluid(litres);
    }

    /** Display name for a rung, for NEI descriptions and the plant's panels. */
    public static String label(int grade) {
        if (grade == DISTILLED) {
            // #tr gtneverreset.beyond_the_stars.water.distilled
            // # Distilled Water
            // # zh_CN 蒸馏水
            return StatCollector.translateToLocal("gtneverreset.beyond_the_stars.water.distilled");
        }
        if (grade < 1 || grade > MAX_GRADE) {
            // #tr gtneverreset.beyond_the_stars.water.plain
            // # Water
            // # zh_CN 水
            return StatCollector.translateToLocal("gtneverreset.beyond_the_stars.water.plain");
        }
        // #tr gtneverreset.beyond_the_stars.water.graded
        // # Grade %s Purified Water
        // # zh_CN %s 级纯净水
        return StatCollector.translateToLocalFormatted("gtneverreset.beyond_the_stars.water.graded", grade);
    }
}
