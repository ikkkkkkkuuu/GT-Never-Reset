package com.xyp.gtneverreset.common.recipe;

import static com.xyp.gtneverreset.common.gui.modularui.BTSText.translate;
import static net.minecraft.util.StatCollector.translateToLocal;
import static net.minecraft.util.StatCollector.translateToLocalFormatted;

import java.util.Locale;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.gui.modularui.BTSFormat;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLQuasarItems;
import com.xyp.gtneverreset.common.quasar.engine.BurstRouting;
import com.xyp.gtneverreset.common.quasar.engine.QuasarGas;
import com.xyp.gtneverreset.common.quasar.engine.QuasarParams;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;
import com.xyp.gtneverreset.utils.structure.BTSShapes;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.recipe.BasicUIPropertiesBuilder;
import gregtech.api.recipe.NEIRecipePropertiesBuilder;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBackend;
import gregtech.api.recipe.RecipeMapBuilder;
import gregtech.api.recipe.RecipeMapFrontend;
import gregtech.nei.RecipeDisplayInfo;

/** NEI pages for accretion and wireless conversion, which run from their machines' simulation. */
public final class QuasarRecipeMaps {

    // #tr gtneverreset.recipe.quasar
    // # Quasar Engine (accretion disc)
    // # zh_CN 类星体发动机（吸积盘）
    public static final RecipeMap<RecipeMapBackend> QUASAR = RecipeMapBuilder.of("gtneverreset.recipe.quasar")
        .maxIO(0, 1, 1, 0)
        .minInputs(0, 1)
        .frontend(DisplayFrontend::new)
        .neiHandlerInfo(builder -> builder.setHeight(200))
        .build();

    // #tr gtneverreset.recipe.thermaliser
    // # Burst Thermaliser Crown
    // # zh_CN 伽马暴热化冠
    public static final RecipeMap<RecipeMapBackend> THERMALISER = RecipeMapBuilder.of("gtneverreset.recipe.thermaliser")
        .maxIO(1, 0, 0, 0)
        .minInputs(1, 0)
        .frontend(DisplayFrontend::new)
        .neiHandlerInfo(builder -> builder.setHeight(180))
        .build();

    private static final String[] MARKS = { "", "I", "II", "III", "IV" };

    private QuasarRecipeMaps() {}

    public static void register() {
        for (QuasarGas gas : QuasarGas.values()) {
            BTSRecipeGuard.recipe(
                "SL-Q27 " + gas.key,
                () -> GTValues.RA.stdBuilder()
                    .fluidInputs(BTSRecipeGuard.nn(gasFluid(gas), gas.displayName + " fluid"))
                    .itemOutputs(grb())
                    .duration(20)
                    .eut(0)
                    .fake()
                    .ignoreCollision()
                    .setNEIDesc(accretionDescription(gas))
                    .addTo(QUASAR));
        }
        for (int mk = 1; mk < MARKS.length; mk++) {
            int tier = mk;
            BTSRecipeGuard.recipe(
                "SL-Q28 Mk " + MARKS[tier],
                () -> GTValues.RA.stdBuilder()
                    .itemInputs(grb())
                    .duration(20)
                    .eut(0)
                    .fake()
                    .ignoreCollision()
                    .setNEIDesc(crownDescription(tier))
                    .addTo(THERMALISER));
        }
    }

    private static String[] accretionDescription(QuasarGas gas) {
        return new String[] {
            // #tr gtneverreset.recipe.quasar.feed
            // # Feed gas: %s
            // # zh_CN 进气：%s
            translateToLocalFormatted("gtneverreset.recipe.quasar.feed", gasName(gas)),
            // #tr gtneverreset.recipe.quasar.opacity
            // # Opacity k %s
            // # zh_CN 不透明度 k %s
            translateToLocalFormatted("gtneverreset.recipe.quasar.opacity", gas.kappa),
            // #tr gtneverreset.recipe.quasar.eddington
            // # Eddington feed 40 M/k L/s:
            // # zh_CN 爱丁顿进气量 40 M/k L/s：
            translateToLocal("gtneverreset.recipe.quasar.eddington"),
            "  64 SM: " + fmt(QuasarParams.eddingtonFeed(64, gas)) + " L/s",
            "  1,024 SM: " + fmt(QuasarParams.eddingtonFeed(1_024, gas)) + " L/s",
            // #tr gtneverreset.recipe.quasar.setpoint
            // # Fed at f x that (default %s)
            // # zh_CN 实际进气乘以 f（默认 %s）
            translateToLocalFormatted("gtneverreset.recipe.quasar.setpoint", QuasarParams.F_DEFAULT),
            // #tr gtneverreset.recipe.quasar.power
            // # Coils: 2 A UXV x b squared
            // # zh_CN 线圈：2 A UXV × b²
            translateToLocal("gtneverreset.recipe.quasar.power"),
            // #tr gtneverreset.recipe.quasar.split
            // # Two jets, half the stream each
            // # zh_CN 两道喷流，各占一半
            translateToLocal("gtneverreset.recipe.quasar.split"),
            // #tr gtneverreset.recipe.quasar.conversion
            // # Crown: 1 Bu/t = 10^13 EU/t
            // # zh_CN 热化冠：1 Bu/t = 10^13 EU/t
            translateToLocal("gtneverreset.recipe.quasar.conversion"),
            // #tr gtneverreset.recipe.quasar.reference.1
            // # At 4,096 SM: about 9,796
            // # zh_CN 4,096 SM 时约 9,796
            translateToLocal("gtneverreset.recipe.quasar.reference.1"),
            // #tr gtneverreset.recipe.quasar.reference.2
            // # {\\SPACE}{\\SPACE}Bu/t = 9.8e16 EU/t (98
            // # zh_CN {\\SPACE}{\\SPACE}Bu/t = 9.8e16 EU/t
            translateToLocal("gtneverreset.recipe.quasar.reference.2"),
            // #tr gtneverreset.recipe.quasar.reference.3
            // # {\\SPACE}{\\SPACE}quadrillion; a lattice: up to x100)
            // # zh_CN {\\SPACE}{\\SPACE}（晶格最多可放大 100 倍）
            translateToLocal("gtneverreset.recipe.quasar.reference.3"), displayOnly() };
    }

    private static String gasName(QuasarGas gas) {
        return switch (gas) {
            // #tr gtneverreset.recipe.quasar.gas.hydrogen
            // # Hydrogen
            // # zh_CN 氢气
            case H -> translateToLocal("gtneverreset.recipe.quasar.gas.hydrogen");
            // #tr gtneverreset.recipe.quasar.gas.helium
            // # Helium
            // # zh_CN 氦气
            case HE -> translateToLocal("gtneverreset.recipe.quasar.gas.helium");
            // #tr gtneverreset.recipe.quasar.gas.raw_star_matter
            // # Raw Star Matter
            // # zh_CN 原始恒星物质
            case RSM -> translateToLocal("gtneverreset.recipe.quasar.gas.raw_star_matter");
        };
    }

    private static String[] crownDescription(int mk) {
        double power = BurstRouting.crownEUt(BurstRouting.crownCap(mk));
        int petals = BTSShapes.count("crown_mk" + mk, 'R');
        return new String[] {
            // #tr gtneverreset.recipe.thermaliser.capacity
            // # Crown Mk %s: %s Bu/t cap
            // # zh_CN Mk %s 热化冠上限：%s Bu/t
            translateToLocalFormatted(
                "gtneverreset.recipe.thermaliser.capacity",
                MARKS[mk],
                fmt(BurstRouting.crownCap(mk))),
            // #tr gtneverreset.recipe.thermaliser.conversion
            // # 1 Bu/t = 10^13 EU/t (1 %%)
            // # zh_CN 1 Bu/t = 10^13 EU/t（效率 1%%）
            translate("gtneverreset.recipe.thermaliser.conversion"),
            // #tr gtneverreset.recipe.thermaliser.power
            // # At cap: %s EU/t
            // # zh_CN 满载功率：%s EU/t
            translateToLocalFormatted("gtneverreset.recipe.thermaliser.power", BTSFormat.euSci(power)),
            "  (" + BTSFormat.euWords(power) + ")",
            // #tr gtneverreset.recipe.thermaliser.wireless.1
            // # EU goes to your wireless
            // # zh_CN EU 存入你的无线电网
            translateToLocal("gtneverreset.recipe.thermaliser.wireless.1"),
            // #tr gtneverreset.recipe.thermaliser.wireless.2
            // # {\\SPACE}{\\SPACE}network: no dynamo hatch
            // # zh_CN {\\SPACE}{\\SPACE}无需动力仓
            translateToLocal("gtneverreset.recipe.thermaliser.wireless.2"),
            // #tr gtneverreset.recipe.thermaliser.petals.event
            // # %s Radiator Petals, Event
            // # zh_CN %s 个散热瓣
            // #tr gtneverreset.recipe.thermaliser.petals
            // # %s Radiator Petals
            // # zh_CN %s 个散热瓣
            translateToLocalFormatted(
                mk == 4 ? "gtneverreset.recipe.thermaliser.petals.event" : "gtneverreset.recipe.thermaliser.petals",
                petals),
            // #tr gtneverreset.recipe.thermaliser.core.event
            // # {\\SPACE}{\\SPACE}Horizon Thermaliser core
            // # zh_CN {\\SPACE}{\\SPACE}事件视界热化核心
            // #tr gtneverreset.recipe.thermaliser.core
            // # {\\SPACE}{\\SPACE}(Burst Thermaliser Casing core)
            // # zh_CN {\\SPACE}{\\SPACE}（伽马暴热化机壳核心）
            translateToLocal(
                mk == 4 ? "gtneverreset.recipe.thermaliser.core.event" : "gtneverreset.recipe.thermaliser.core"),
            // #tr gtneverreset.recipe.thermaliser.overflow.1
            // # A second crown stacked on
            // # zh_CN 上方可叠放第二台热化冠
            translateToLocal("gtneverreset.recipe.thermaliser.overflow.1"),
            // #tr gtneverreset.recipe.thermaliser.overflow.2
            // # {\\SPACE}{\\SPACE}top takes the overflow
            // # zh_CN {\\SPACE}{\\SPACE}处理溢出的喷流
            translateToLocal("gtneverreset.recipe.thermaliser.overflow.2"), displayOnly() };
    }

    private static String displayOnly() {
        // #tr gtneverreset.recipe.quasar.display_only
        // # Display only - not a recipe
        // # zh_CN 此条目仅用于展示
        return translateToLocal("gtneverreset.recipe.quasar.display_only");
    }

    private static ItemStack grb() {
        return BTSRecipeGuard.stack(SLQuasarItems.gammaRayBurst, 1);
    }

    private static FluidStack gasFluid(QuasarGas gas) {
        return switch (gas) {
            case H -> Materials.Hydrogen.getGas(1_000L);
            case HE -> Materials.Helium.getGas(1_000L);
            case RSM -> Materials.RawStarMatter.getFluid(1_000L);
        };
    }

    private static String fmt(double value) {
        return String.format(Locale.ROOT, "%,.0f", value);
    }

    private static final class DisplayFrontend extends RecipeMapFrontend {

        private DisplayFrontend(BasicUIPropertiesBuilder uiPropertiesBuilder,
            NEIRecipePropertiesBuilder neiPropertiesBuilder) {
            super(uiPropertiesBuilder, neiPropertiesBuilder);
        }

        @Override
        protected void drawEnergyInfo(RecipeDisplayInfo recipeInfo) {}

        @Override
        protected void drawDurationInfo(RecipeDisplayInfo recipeInfo) {}
    }
}
