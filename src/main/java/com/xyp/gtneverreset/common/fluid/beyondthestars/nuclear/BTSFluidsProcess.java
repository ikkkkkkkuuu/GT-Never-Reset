package com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear;

import net.minecraftforge.fluids.Fluid;

import gregtech.api.enums.FluidState;

/** Fluids for fuel fabrication and spent fuel processing. */
public final class BTSFluidsProcess {

    public static Fluid uraniniteFlotationFroth;
    public static Fluid pregnantLeachSolution;
    public static Fluid clarifiedUranylLiquor;
    public static Fluid raffinate;
    public static Fluid tbpSolvent;
    public static Fluid loadedOrganic;
    public static Fluid uranylStripLiquor;
    public static Fluid ammoniumSulfateLiquor;
    public static Fluid enrichedUF6;
    public static Fluid depletedUF6;
    public static Fluid highlyEnrichedUF6;
    public static Fluid dissolverLiquor;

    private BTSFluidsProcess() {}

    static void register() {
        // #tr fluid.btsuraniniteflotationfroth
        // # Uraninite Flotation Froth
        // # zh_CN 晶质铀矿浮选泡沫
        uraniniteFlotationFroth = BTSFluids.registerFluid(
            "btsuraniniteflotationfroth",
            "Uraninite Flotation Froth",
            150,
            145,
            110,
            240,
            FluidState.LIQUID,
            300);

        // #tr fluid.btspregnantleachsolution
        // # Pregnant Leach Solution
        // # zh_CN 含铀浸出液
        pregnantLeachSolution = BTSFluids.registerFluid(
            "btspregnantleachsolution",
            "Pregnant Leach Solution",
            210,
            190,
            70,
            240,
            FluidState.LIQUID,
            320);

        // #tr fluid.btsclarifieduranylliquor
        // # Clarified Uranyl Liquor
        // # zh_CN 澄清铀酰液
        clarifiedUranylLiquor = BTSFluids.registerFluid(
            "btsclarifieduranylliquor",
            "Clarified Uranyl Liquor",
            230,
            215,
            110,
            240,
            FluidState.LIQUID,
            320);

        // #tr fluid.btsraffinate
        // # Uranium Raffinate
        // # zh_CN 铀萃余液
        raffinate = BTSFluids
            .registerFluid("btsraffinate", "Uranium Raffinate", 130, 120, 95, 240, FluidState.LIQUID, 320);

        // #tr fluid.btstbpsolvent
        // # TBP/Kerosene Solvent
        // # zh_CN 磷酸三丁酯／煤油溶剂
        tbpSolvent = BTSFluids
            .registerFluid("btstbpsolvent", "TBP/Kerosene Solvent", 190, 175, 130, 240, FluidState.LIQUID, 300);

        // #tr fluid.btsloadedorganic
        // # Loaded Organic
        // # zh_CN 负载有机相
        loadedOrganic = BTSFluids
            .registerFluid("btsloadedorganic", "Loaded Organic", 210, 165, 60, 240, FluidState.LIQUID, 300);

        // #tr fluid.btsuranylstripliquor
        // # Uranyl Strip Liquor
        // # zh_CN 铀酰反萃液
        uranylStripLiquor = BTSFluids
            .registerFluid("btsuranylstripliquor", "Uranyl Strip Liquor", 245, 225, 95, 240, FluidState.LIQUID, 320);

        // #tr fluid.btsammoniumsulfateliquor
        // # Ammonium Sulfate Liquor
        // # zh_CN 硫酸铵溶液
        ammoniumSulfateLiquor = BTSFluids.registerFluid(
            "btsammoniumsulfateliquor",
            "Ammonium Sulfate Liquor",
            200,
            210,
            200,
            240,
            FluidState.LIQUID,
            320);

        // #tr fluid.btsenricheduf6
        // # Enriched Uranium Hexafluoride
        // # zh_CN 浓缩六氟化铀
        enrichedUF6 = BTSFluids
            .registerFluid("btsenricheduf6", "Enriched Uranium Hexafluoride", 150, 230, 130, 240, FluidState.GAS, 350);

        // #tr fluid.btsdepleteduf6
        // # Depleted Uranium Hexafluoride
        // # zh_CN 贫化六氟化铀
        depletedUF6 = BTSFluids
            .registerFluid("btsdepleteduf6", "Depleted Uranium Hexafluoride", 150, 160, 150, 240, FluidState.GAS, 350);

        // #tr fluid.btshighlyenricheduf6
        // # Highly Enriched Uranium Hexafluoride
        // # zh_CN 高浓缩六氟化铀
        highlyEnrichedUF6 = BTSFluids.registerFluid(
            "btshighlyenricheduf6",
            "Highly Enriched Uranium Hexafluoride",
            120,
            255,
            160,
            240,
            FluidState.GAS,
            350);

        // #tr fluid.btsdissolverliquor
        // # Dissolver Liquor
        // # zh_CN 乏燃料溶解液
        dissolverLiquor = BTSFluids
            .registerFluid("btsdissolverliquor", "Dissolver Liquor", 120, 165, 110, 240, FluidState.LIQUID, 360);
    }
}
