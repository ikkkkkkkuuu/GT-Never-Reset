package com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear;

import net.minecraftforge.fluids.Fluid;

import gregtech.api.enums.FluidState;

/** Fluids used to manufacture propellant and coolant. */
public final class BTSFluidsPropellant {

    public static Fluid oxidiserBlend;
    public static Fluid metalSlurryAluminium;
    public static Fluid metalSlurryAdamantium;
    public static Fluid metalSlurryInfinity;
    public static Fluid chemicalShim;

    private BTSFluidsPropellant() {}

    static void register() {
        // #tr fluid.btsoxidiserblend
        // # Oxidiser Blend
        // # zh_CN 氧化剂混合液
        oxidiserBlend = BTSFluids
            .registerFluid("btsoxidiserblend", "Oxidiser Blend", 235, 150, 60, 240, FluidState.LIQUID, 300);

        // #tr fluid.btsmetalslurryaluminium
        // # Metal Additive Slurry (Aluminium)
        // # zh_CN 金属添加剂浆液（铝）
        metalSlurryAluminium = BTSFluids.registerFluid(
            "btsmetalslurryaluminium",
            "Metal Additive Slurry (Aluminium)",
            190,
            195,
            205,
            240,
            FluidState.SLURRY,
            310);

        // #tr fluid.btsmetalslurryadamantium
        // # Metal Additive Slurry (Adamantium)
        // # zh_CN 金属添加剂浆液（精金）
        metalSlurryAdamantium = BTSFluids.registerFluid(
            "btsmetalslurryadamantium",
            "Metal Additive Slurry (Adamantium)",
            200,
            120,
            120,
            240,
            FluidState.SLURRY,
            330);

        // #tr fluid.btsmetalslurryinfinity
        // # Metal Additive Slurry (Infinity)
        // # zh_CN 金属添加剂浆液（无尽）
        metalSlurryInfinity = BTSFluids.registerFluid(
            "btsmetalslurryinfinity",
            "Metal Additive Slurry (Infinity)",
            245,
            240,
            220,
            240,
            FluidState.SLURRY,
            360);

        // #tr fluid.btschemicalshim
        // # Chemical Shim
        // # zh_CN 化学补偿液
        chemicalShim = BTSFluids
            .registerFluid("btschemicalshim", "Chemical Shim", 150, 200, 235, 240, FluidState.LIQUID, 300);
    }
}
