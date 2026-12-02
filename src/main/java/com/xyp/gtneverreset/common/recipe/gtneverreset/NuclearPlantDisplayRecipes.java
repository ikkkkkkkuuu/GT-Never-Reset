package com.xyp.gtneverreset.common.recipe.gtneverreset;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.nuclear.BTSWaterGrade;
import com.xyp.gtneverreset.common.item.items.beyondthestars.nuclear.BTSItemsFuel;
import com.xyp.gtneverreset.common.machine.multiblock.NuclearPlantController;
import com.xyp.gtneverreset.utils.recipes.BTSRecipeGuard;

import gregtech.api.enums.GTValues;
import gregtech.api.recipe.BasicUIPropertiesBuilder;
import gregtech.api.recipe.NEIRecipePropertiesBuilder;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBackend;
import gregtech.api.recipe.RecipeMapBuilder;
import gregtech.api.recipe.RecipeMapFrontend;
import gregtech.nei.RecipeDisplayInfo;
import gtPlusPlus.core.fluids.GTPPFluids;
import gtPlusPlus.xmod.thermalfoundation.fluid.TFFluids;

/**
 * B1 - the Nuclear Plant Foundation's NEI pages: three DISPLAY-ONLY recipe maps that show the
 * plant's fuel, propellant and coolant math the way the Large Boiler shows its fuels.
 * <p>
 * <b>Why this is display-only, precisely.</b> A GT machine only ever consumes recipes from the
 * map {@code getRecipeMap()} returns, and the Nuclear Plant's {@code getRecipeMap()} stays
 * {@code null} - it runs a hand-written {@code checkProcessing()} that burns rod segments on a
 * decay cycle and never calls {@code findRecipe} at all. What the controller overrides is
 * {@link gregtech.api.interfaces.tileentity.RecipeMapWorkable#getAvailableRecipeMaps()}, which
 * NEI alone reads (NEIGTConfig#generateRecipeCatalystIndex) to decide which tabs a machine is
 * the catalyst for. On top of that every entry here is built with {@code .fake()}, the flag GT
 * documents as "findRecipe won't find fake Recipes". Three independent reasons, then, why
 * nothing on these pages can ever be crafted, consumed or unlocked:
 * <ol>
 * <li>the controller has no recipe map to process,</li>
 * <li>these maps are never handed to the hatches ({@code mRecipeMap} would filter them), and</li>
 * <li>the recipes are fake.</li>
 * </ol>
 * Every number printed here is pulled out of {@link NuclearPlantController}'s own runtime tables
 * through its public accessors, so retuning a fuel multiplier, a propellant P or a coolant Q
 * moves the page with the plant - the page cannot drift into a lie.
 */
public final class NuclearPlantDisplayRecipes {

    private NuclearPlantDisplayRecipes() {}

    /** A page whose energy/duration lines are suppressed - it has no recipe to overclock. */
    public static final class DisplayFrontend extends RecipeMapFrontend {

        public DisplayFrontend(BasicUIPropertiesBuilder uiPropertiesBuilder,
            NEIRecipePropertiesBuilder neiPropertiesBuilder) {
            super(uiPropertiesBuilder, neiPropertiesBuilder);
        }

        /** No EU is spent: the plant GENERATES. (Same trick as LargeBoilerFuelFrontend.) */
        @Override
        protected void drawEnergyInfo(RecipeDisplayInfo recipeInfo) {}

        /** The real "duration" is a decay cycle, which the description states in minutes. */
        @Override
        protected void drawDurationInfo(RecipeDisplayInfo recipeInfo) {}
    }

    /** Rod grade -> steam per pillar, cycle length, depleted output. */
    // #tr beyondthestars.recipe.plantfuel
    // # Nuclear Plant: Fuel Rods
    // # zh_CN 核电站：燃料棒
    public static final RecipeMap<RecipeMapBackend> plantFuelRods = RecipeMapBuilder
        .of("beyondthestars.recipe.plantfuel")
        .maxIO(1, 1, 0, 0)
        .minInputs(1, 0)
        .frontend(DisplayFrontend::new)
        .neiHandlerInfo(builder -> builder.setHeight(220))
        .build();

    /**
     * Propellant ladder -> stage factor P, RPM gain per cycle, held RPM. 220 px, matching
     * the fuel-rod page: both carry 13 description lines.
     */
    // #tr beyondthestars.recipe.plantpropellant
    // # Nuclear Plant: Propellant
    // # zh_CN 核电站：推进剂
    public static final RecipeMap<RecipeMapBackend> plantPropellant = RecipeMapBuilder
        .of("beyondthestars.recipe.plantpropellant")
        .maxIO(0, 0, 1, 0)
        .minInputs(0, 1)
        .frontend(DisplayFrontend::new)
        .neiHandlerInfo(builder -> builder.setHeight(220))
        .build();

    /** Coolant ladder -> quality Q and the litres/tick the chamber drinks at speed. */
    // #tr beyondthestars.recipe.plantcoolant
    // # Nuclear Plant: Coolant
    // # zh_CN 核电站：冷却液
    public static final RecipeMap<RecipeMapBackend> plantCoolant = RecipeMapBuilder
        .of("beyondthestars.recipe.plantcoolant")
        .maxIO(0, 0, 1, 0)
        .minInputs(0, 1)
        .frontend(DisplayFrontend::new)
        .neiHandlerInfo(builder -> builder.setHeight(210))
        .build();

    /**
     * D-26: the nine rungs of the purified-water ladder, each with BOTH of its effects on one
     * page - the fuel-line YIELD term and the reactor OUTPUT term.
     * <p>
     * The whole ruling lives on this page, which is why it is worth a fourth tab. Every number on
     * it is read out of {@link BTSWaterGrade}, the same class the F-12 recipes and the reactor's
     * own euDemandOf() call read, so the page cannot tell a player one thing while the plant does
     * another.
     */
    // #tr beyondthestars.recipe.plantwater
    // # Nuclear Plant: Water Grades
    // # zh_CN 核电站：净化水等级
    public static final RecipeMap<RecipeMapBackend> plantWater = RecipeMapBuilder.of("beyondthestars.recipe.plantwater")
        .maxIO(0, 1, 1, 0)
        .minInputs(0, 1)
        .frontend(DisplayFrontend::new)
        .neiHandlerInfo(builder -> builder.setHeight(220))
        .build();

    private static boolean loaded;

    /**
     * Fills the four pages. Called by the plant content loader during postInit, which is
     * (a) inside our own mod container, so the categories are attributed to this mod, and
     * (b) before NEI builds its handler list at load-complete.
     */
    public static void register() {
        if (loaded) return;
        loaded = true;
        addFuelRodPages();
        addPropellantPages();
        addCoolantPages();
        addWaterPages();
    }

    // --------------------------------------------------------------- missing-dependency guards
    // A page that cannot be built must SKIP, never throw: register() runs in postInit, so one
    // escaping exception takes the whole mod down instead of costing the player one NEI tab.
    //
    // The trap this closes: a `stack == null` test after the fact cannot catch a bad fluid,
    // because Forge 1.7.10's FluidStack(Fluid,int) never RETURNS a broken stack - it throws
    // IllegalArgumentException("Cannot create a fluidstack from a null fluid") and
    // ("...from an unregistered fluid") from the constructor itself. So every rung of the ladders
    // that is hand-built with `new FluidStack(fluid, litres)` has to be vetted BEFORE the ladder
    // is asked for it. Rungs that come out of GT's own Materials table are different: those
    // accessors return null instead of throwing, so for them the caller's null test is the guard.

    /** A Fluid may be wrapped in a FluidStack only if it exists AND the registry knows it. */
    private static boolean usable(Fluid fluid) {
        return fluid != null && FluidRegistry.isFluidRegistered(fluid);
    }

    /**
     * Whether rung {@code rung} of the propellant ladder can be turned into a FluidStack at all.
     * <p>
     * This switch MIRRORS {@link NuclearPlantController#propellantOfRung(int, int)} case for case,
     * {@code default:} included, so a rung appended to the ladder lands on the same branch in
     * both. Rungs 0-1 are {@code Materials} lookups and need no pre-check; rungs 2-8 are GT++'s
     * rocket fuel and our own six Naquadah Propellants, all of which are hand-wrapped and
     * therefore fatal if absent.
     */
    private static boolean propellantRungAvailable(int rung) {
        switch (rung) {
            case 0: // Materials.Benzene.getFluid - returns null, never throws
            case 1: // Materials.GasolinePremium.getFluid - returns null, never throws
                return true;
            case 2:
                return usable(GTPPFluids.H8N4C2O4RocketFuel);
            case 3:
                return usable(BTSFluids.naqPropellantT1);
            case 4:
                return usable(BTSFluids.naqPropellantT2);
            case 5:
                return usable(BTSFluids.naqPropellantT3);
            case 6:
                return usable(BTSFluids.naqPropellantT4);
            case 7:
                return usable(BTSFluids.naqPropellantT5);
            default:
                return usable(BTSFluids.naqPropellantT6);
        }
    }

    /**
     * Whether rung {@code rung} of the coolant ladder can be turned into a FluidStack at all.
     * <p>
     * Mirrors {@link NuclearPlantController#coolantOfRung(int, int)} case for case. Only rung 1
     * (Thermal Foundation's Cryotheum, reached through GT++'s bridge class) is hand-wrapped; the
     * other rungs come from {@code Materials} or {@code GTModHandler}, which hand back null when
     * the fluid is absent - IC2 Coolant on rung 3 being the live example.
     */
    private static boolean coolantRungAvailable(int rung) {
        switch (rung) {
            case 0: // Materials.Time.getMolten - returns null, never throws
                return true;
            case 1:
                return usable(TFFluids.fluidCryotheum);
            case 2: // Materials.SuperCoolant.getFluid
            case 3: // GTModHandler.getIC2Coolant - null when IC2 is not installed
            case 4: // GTModHandler.getDistilledWater
            default: // Materials.Water.getFluid
                return true;
        }
    }

    /** One page failed to register: say so loudly, then carry on with the rest. */
    private static void pageFailed(String page, int index, Throwable cause) {
        GTNeverReset.LOG
            .error("NEI: could not register the " + page + " page for entry " + index + "; skipping it.", cause);
    }

    /** One page was deliberately left out because its fluid/item is not in this pack. */
    private static void pageSkipped(String page, int index) {
        GTNeverReset.LOG
            .info("NEI: " + page + " entry " + index + " has no registered fluid in this pack - page skipped.");
    }

    // ------------------------------------------------------------------------ fuel rods

    private static void addFuelRodPages() {
        final int cycleTicks = NuclearPlantController.decayCycleTicks();
        final int cycleMinutes = Math.max(1, cycleTicks / (20 * 60));
        final int segments = NuclearPlantController.segmentsPerPillar();
        final long basis = NuclearPlantController.steamPerPillar();
        for (int grade = 1; grade <= NuclearPlantController.ROD_GRADES; grade++) {
            // Same "vet it before you wrap it" rule as the fluid ladders. `new ItemStack(null, 1)`
            // does not throw in 1.7.10 - it builds a stack whose getItem() is null, which then NPEs
            // inside the recipe builder's unification pass. Check the Item, not the ItemStack.
            final Item fresh = NuclearPlantController.fuelRodItem(grade);
            final Item depleted = NuclearPlantController.depletedRodItem(grade);
            if (fresh == null || depleted == null) {
                pageSkipped("fuel rod", grade);
                continue;
            }
            final int mult = NuclearPlantController.rodMultiplier(grade);
            final long perPillar = basis * mult;
            final long tier1 = perPillar * NuclearPlantController.columnCapOf(1);
            final long tier5 = perPillar * NuclearPlantController.columnCapOf(5);
            try {
                BTSRecipeGuard.recipe(
                    "depleted",
                    () -> GTValues.RA.stdBuilder()
                        .itemInputs(new ItemStack(fresh, 1))
                        .itemOutputs(new ItemStack(depleted, 1))
                        .duration(cycleTicks)
                        .eut(0)
                        .fake()
                        .ignoreCollision()
                        // Lines are kept to ~28 characters: the NEI description column is 170px wide
                        // and drawText does NOT wrap (GT hard-wraps its own lines for the same reason).
                        .setNEIDesc(
                            // #tr gtneverreset.nuclear.nei.fuel.multiplier
                            // # Fuel multiplier: x%s
                            // # zh_CN 燃料倍率 ×%s
                            text("gtneverreset.nuclear.nei.fuel.multiplier", mult),
                            // #tr gtneverreset.nuclear.nei.fuel.per_pillar
                            // # Steam/pillar %s x%s =
                            // # zh_CN 单柱蒸汽 %s ×%s =
                            text("gtneverreset.nuclear.nei.fuel.per_pillar", fmt(basis), mult),
                            // #tr gtneverreset.nuclear.nei.fuel.per_tick
                            // # %s L/t at 24/24 rods
                            // # zh_CN 24/24 控制棒时 %s L/t
                            text("gtneverreset.nuclear.nei.fuel.per_tick", fmt(perPillar)),
                            // #tr gtneverreset.nuclear.nei.fuel.segments
                            // # 1 rod = 1 of %s segments
                            // # zh_CN 一根燃料棒占 %s 层中的一层
                            text("gtneverreset.nuclear.nei.fuel.segments", segments),
                            // #tr gtneverreset.nuclear.nei.fuel.burn_time
                            // # Bottom-up burn: %s min/rod
                            // # zh_CN 从下往上燃烧，每根 %s 分钟
                            text("gtneverreset.nuclear.nei.fuel.burn_time", cycleMinutes),
                            // #tr gtneverreset.nuclear.nei.fuel.pillar_time
                            // # Full pillar: %s h
                            // # zh_CN 满柱燃烧时间 %s 小时
                            text("gtneverreset.nuclear.nei.fuel.pillar_time", cycleMinutes * segments / 60),
                            // #tr gtneverreset.nuclear.nei.fuel.tier1
                            // # T1 (%s): %s L/t
                            // # zh_CN T1（%s 柱）：%s L/t
                            text(
                                "gtneverreset.nuclear.nei.fuel.tier1",
                                NuclearPlantController.columnCapOf(1),
                                fmt(tier1)),
                            // #tr gtneverreset.nuclear.nei.fuel.tier5
                            // # T5 (%s): %s L/t
                            // # zh_CN T5（%s 柱）：%s L/t
                            text(
                                "gtneverreset.nuclear.nei.fuel.tier5",
                                NuclearPlantController.columnCapOf(5),
                                fmt(tier5)),
                            // #tr gtneverreset.nuclear.nei.fuel.formula
                            // # EU/t = L/t x spd x eff
                            // # zh_CN EU/t = L/t × 速度 × 效率
                            text("gtneverreset.nuclear.nei.fuel.formula"),
                            // #tr gtneverreset.nuclear.nei.fuel.formula_rpm
                            // # x RPM/500 x avg rotor
                            // # zh_CN × RPM/500 × 平均转子系数
                            text("gtneverreset.nuclear.nei.fuel.formula_rpm"),
                            // #tr gtneverreset.nuclear.nei.fuel.input
                            // # In: front, rod course
                            // # zh_CN 输入：反应堆正面燃料棒层
                            text("gtneverreset.nuclear.nei.fuel.input"),
                            // #tr gtneverreset.nuclear.nei.fuel.output
                            // # Out: Depleted Output Bus
                            // # zh_CN 输出：乏燃料输出总线
                            text("gtneverreset.nuclear.nei.fuel.output"),
                            displayOnly())
                        .addTo(plantFuelRods));
            } catch (RuntimeException broken) {
                // Backstop only - the guards above are the mechanism. This exists because the
                // ladders/tables live in NuclearPlantController and can gain entries; a new entry must
                // cost its own page, never the mod's ability to load.
                pageFailed("fuel rod", grade, broken);
            }
        }
    }

    // ----------------------------------------------------------------------- propellant

    private static void addPropellantPages() {
        final int injectors = 8;
        for (int rung = 0; rung < NuclearPlantController.PROPELLANT_RUNGS; rung++) {
            // BEFORE the ladder is asked for the rung: a null or unregistered Fluid on rungs 2-8
            // would make `new FluidStack(fluid, litres)` THROW inside propellantOfRung, so the
            // `shot == null` test below could never run for them.
            if (!propellantRungAvailable(rung)) {
                pageSkipped("propellant", rung);
                continue;
            }
            final FluidStack shot = NuclearPlantController.propellantOfRung(rung, injectors);
            // Still needed, and now genuinely reachable: rungs 0-1 are Materials lookups, which
            // return null rather than throwing when the material carries no fluid.
            if (shot == null || shot.getFluid() == null) {
                pageSkipped("propellant", rung);
                continue;
            }
            final int pMilli = NuclearPlantController.propellantMilli(shot);
            // gain(milli) = RPM_GAIN x P x timed/8, exactly as evaluateCycle computes it.
            final long gain = (long) NuclearPlantController.rpmGain() * pMilli / 1000L;
            // Q4: "Naquadah Propellant Lv 1-6" (ours, rungs 3-8) and GoodGenerator's
            // "Naquadah Fuel" / "Naquadah Based Fuel Mk I-VI" are DIFFERENT fluids, and the
            // fuel is precisely what BTSRecipes' Mixer recipes consume to make the
            // propellant. A player who pipes the fuel to an injector gets the P x1.00 floor
            // and no error, so the page names each rung's provenance out loud.
            final int propellantRung = rung;
            // #tr gtneverreset.nuclear.nei.propellant.naquadah
            // # Mixed from Naquadah Fuel
            // # zh_CN 使用硅岩燃料混合
            // #tr gtneverreset.nuclear.nei.propellant.rocket
            // # GT++ rocket fuel
            // # zh_CN GT++ 火箭燃料
            // #tr gtneverreset.nuclear.nei.propellant.distillation
            // # GT distillation line
            // # zh_CN GT 蒸馏产物
            final String source = rung >= 3 ? text("gtneverreset.nuclear.nei.propellant.naquadah")
                : rung == 2 ? text("gtneverreset.nuclear.nei.propellant.rocket")
                    : text("gtneverreset.nuclear.nei.propellant.distillation");
            try {
                BTSRecipeGuard.recipe(
                    "propellant page rung " + propellantRung,
                    () -> GTValues.RA.stdBuilder()
                        .fluidInputs(shot)
                        .duration(NuclearPlantController.cycleSlugTicks())
                        .eut(0)
                        .fake()
                        .ignoreCollision()
                        .setNEIDesc(
                            // #tr gtneverreset.nuclear.nei.propellant.factor
                            // # Stage factor P: x%s
                            // # zh_CN 推进倍率 P ×%s
                            text("gtneverreset.nuclear.nei.propellant.factor", String.format("%.2f", pMilli / 1000.0)),
                            // #tr gtneverreset.nuclear.nei.propellant.injection
                            // # 1 L in each of %s injectors
                            // # zh_CN 每个喷注器 1 L，共 %s 个
                            text("gtneverreset.nuclear.nei.propellant.injection", injectors),
                            // #tr gtneverreset.nuclear.nei.propellant.cycle
                            // # Per cycle (shown: %s L)
                            // # zh_CN 每次循环（图示为 %s L）
                            text("gtneverreset.nuclear.nei.propellant.cycle", injectors),
                            // #tr gtneverreset.nuclear.nei.propellant.gain_formula
                            // # Gain = %s x P x timed/8
                            // # zh_CN 增速 = %s × P × 准时数/8
                            text("gtneverreset.nuclear.nei.propellant.gain_formula", NuclearPlantController.rpmGain()),
                            // #tr gtneverreset.nuclear.nei.propellant.gain
                            // # All 8 on time: %s RPM
                            // # zh_CN 8 个准时喷注：%s RPM
                            text("gtneverreset.nuclear.nei.propellant.gain", fmt(gain)),
                            // #tr gtneverreset.nuclear.nei.propellant.steady
                            // # Held at 1 cycle/s: %s
                            // # zh_CN 每秒一轮时稳定于 %s RPM
                            text("gtneverreset.nuclear.nei.propellant.steady", fmt(heldRpm(gain))),
                            // #tr gtneverreset.nuclear.nei.propellant.redline
                            // # Redline %s (max %s)
                            // # zh_CN 默认上限 %s（最高 %s）
                            text(
                                "gtneverreset.nuclear.nei.propellant.redline",
                                fmt(NuclearPlantController.RPM_REDLINE),
                                fmt(NuclearPlantController.RPM_LIMIT_MAX)),
                            // #tr gtneverreset.nuclear.nei.propellant.partial
                            // # 5 of 8 stocked = 5/8 gain
                            // # zh_CN 5 个有料则增速为 5/8
                            text("gtneverreset.nuclear.nei.propellant.partial"),
                            // #tr gtneverreset.nuclear.nei.propellant.miss
                            // # A missed cycle burns %s L
                            // # zh_CN 错过一次循环消耗 %s L
                            text("gtneverreset.nuclear.nei.propellant.miss", injectors),
                            source,
                            spiralChamberInput(),
                            // #tr gtneverreset.nuclear.nei.propellant.auto
                            // # Plant times the shot
                            // # zh_CN 电站自动安排喷注时间
                            text("gtneverreset.nuclear.nei.propellant.auto"),
                            displayOnly())
                        .addTo(plantPropellant));
            } catch (RuntimeException broken) {
                pageFailed("propellant", rung, broken);
            }
        }
    }

    /**
     * The RPM a ladder rung settles at when a cycle lands every {@link NuclearPlantController#cycleSlugTicks()}
     * ticks and the fan decays 0.5% per tick: {@code gain / (1 - 0.995^20)}, capped at the redline.
     */
    private static long heldRpm(long gain) {
        final double perTick = NuclearPlantController.rpmDecayPermille() / 1000.0;
        final double retained = Math.pow(perTick, NuclearPlantController.cycleSlugTicks());
        final long held = (long) (gain / (1.0 - retained));
        return Math.min(held, NuclearPlantController.RPM_REDLINE);
    }

    // -------------------------------------------------------------------------- coolant

    private static void addCoolantPages() {
        final int redlineLoad = NuclearPlantController.chamberLoadFor(NuclearPlantController.RPM_REDLINE * 1000, 0);
        final int halfLoad = NuclearPlantController.chamberLoadFor(NuclearPlantController.RPM_REDLINE * 1000 / 2, 0);
        for (int rung = 0; rung < NuclearPlantController.coolantRungs(); rung++) {
            // BEFORE the ladder is asked for the rung: rung 1 is Cryotheum, hand-wrapped in a
            // FluidStack, so without Thermal Foundation coolantOfRung THROWS instead of returning
            // null and the `draw == null` test below never gets a chance to skip it.
            if (!coolantRungAvailable(rung)) {
                pageSkipped("coolant", rung);
                continue;
            }
            final int atRedline = NuclearPlantController.coolantDrainFor(redlineLoad, rung);
            final FluidStack draw = NuclearPlantController.coolantOfRung(rung, atRedline);
            // Still needed, and reachable: Materials/GTModHandler rungs return null when absent
            // (IC2 Coolant on rung 3 is the live example).
            if (draw == null || draw.getFluid() == null) {
                pageSkipped("coolant", rung);
                continue;
            }
            final int atHalf = NuclearPlantController.coolantDrainFor(halfLoad, rung);
            final int coolantRung = rung;
            try {
                BTSRecipeGuard.recipe(
                    "coolant page rung " + coolantRung,
                    () -> GTValues.RA.stdBuilder()
                        .fluidInputs(draw)
                        .duration(1)
                        .eut(0)
                        .fake()
                        .ignoreCollision()
                        .setNEIDesc(
                            // #tr gtneverreset.nuclear.nei.coolant.quality
                            // # Coolant quality Q: %s
                            // # zh_CN 冷却品质 Q：%s
                            text(
                                "gtneverreset.nuclear.nei.coolant.quality",
                                String.format("%.1f", NuclearPlantController.coolantQMilli(coolantRung) / 1000.0)),
                            // #tr gtneverreset.nuclear.nei.coolant.usage
                            // # Drain = ceil(load / Q) L/t
                            // # zh_CN 消耗 = 向上取整（负荷 / Q）L/t
                            text("gtneverreset.nuclear.nei.coolant.usage"),
                            // #tr gtneverreset.nuclear.nei.coolant.load
                            // # Load = 200 x (RPM/1000)^2
                            // # zh_CN 负荷 = 200 × (RPM/1000)^2
                            text("gtneverreset.nuclear.nei.coolant.load"),
                            // #tr gtneverreset.nuclear.nei.coolant.swirl
                            // # + swirl^2 x 5/20
                            // # zh_CN + 涡流^2 × 5/20
                            text("gtneverreset.nuclear.nei.coolant.swirl"),
                            // #tr gtneverreset.nuclear.nei.coolant.load_at_redline
                            // # %s RPM: load %s
                            // # zh_CN %s RPM：负荷 %s
                            text(
                                "gtneverreset.nuclear.nei.coolant.load_at_redline",
                                fmt(NuclearPlantController.RPM_REDLINE),
                                fmt(redlineLoad)),
                            // #tr gtneverreset.nuclear.nei.coolant.redline_usage
                            // # → %s L/t (shown)
                            // # zh_CN → %s L/t（图示）
                            text("gtneverreset.nuclear.nei.coolant.redline_usage", fmt(atRedline)),
                            // #tr gtneverreset.nuclear.nei.coolant.half_usage
                            // # %s RPM: %s L/t
                            // # zh_CN %s RPM：%s L/t
                            text(
                                "gtneverreset.nuclear.nei.coolant.half_usage",
                                fmt(NuclearPlantController.RPM_REDLINE / 2),
                                fmt(atHalf)),
                            // #tr gtneverreset.nuclear.nei.coolant.half_cost
                            // # Half RPM, a quarter cost
                            // # zh_CN 转速减半，消耗降至四分之一
                            text("gtneverreset.nuclear.nei.coolant.half_cost"),
                            // #tr gtneverreset.nuclear.nei.coolant.refused
                            // # Low coolant stops cycles
                            // # zh_CN 冷却液不足时拒绝循环
                            text("gtneverreset.nuclear.nei.coolant.refused"),
                            spiralChamberInput(),
                            displayOnly())
                        .addTo(plantCoolant));
            } catch (RuntimeException broken) {
                pageFailed("coolant", rung, broken);
            }
        }
    }

    // ------------------------------------------------------------------- D-26 the water ladder

    /**
     * One page per rung, distilled through Grade 8. Both of the ruling's terms are printed side
     * by side, because the single most important thing a player can learn about this mechanic is
     * the RATIO between them: the water grade moves fuel YIELD by x9.00 and reactor OUTPUT by
     * x1.40, so a Purification Plant buys cheaper fuel and never raw power.
     * <p>
     * The "Uraninite per rod" figure is the balance argument made concrete - 16.0 at Grade 1,
     * where one Extraction Derrick exactly feeds a fully-built tier-5 plant, down to 3.6 at
     * Grade 8. It is derived from the same yield term rather than tabulated, so it moves with the
     * ladder if the ladder is ever retuned.
     */
    private static void addWaterPages() {
        final Item powder = BTSItemsFuel.ceramicUO2Powder;
        if (powder == null) {
            pageSkipped("water grade", 0);
            return;
        }
        for (int grade = BTSWaterGrade.DISTILLED; grade <= BTSWaterGrade.MAX_GRADE; grade++) {
            // Same "vet it before you wrap it" rule the three ladders above use. Every rung here
            // comes out of Materials/GTModHandler, which hand back null rather than throwing - so
            // one null test is the whole guard, and a pack without the Purification Plant's
            // materials loses tabs instead of the mod.
            final FluidStack water = BTSWaterGrade.fluidFor(grade, 2_000);
            if (water == null || !usable(water.getFluid())) {
                pageSkipped("water grade", grade);
                continue;
            }
            final int yieldMilli = BTSWaterGrade.yieldMilli(grade);
            final int count = BTSWaterGrade.powderFor(grade);
            final double orePerRod = yieldMilli <= 0 ? 0 : 16.0 * 1000.0 / yieldMilli;
            final int waterGrade = grade;
            try {
                BTSRecipeGuard.recipe(
                    "water page grade " + waterGrade,
                    () -> GTValues.RA.stdBuilder()
                        .fluidInputs(water)
                        .itemOutputs(new ItemStack(powder, count))
                        // duration 1, not 0, to match the coolant page: GT's builder treats a
                        // non-positive duration as a malformed recipe and the DisplayFrontend
                        // suppresses the number anyway, so 1 costs nothing and 0 risks the tab.
                        .duration(1)
                        .eut(0)
                        .fake()
                        .ignoreCollision()
                        .setNEIDesc(
                            BTSWaterGrade.label(waterGrade),
                            // #tr gtneverreset.nuclear.nei.water.fuel
                            // # Fuel: UF6 reconversion
                            // # zh_CN 燃料：六氟化铀再转化
                            text("gtneverreset.nuclear.nei.water.fuel"),
                            // #tr gtneverreset.nuclear.nei.water.yield
                            // # Yield x%s → %s UO2 powder
                            // # zh_CN 产量 ×%s → %s 二氧化铀粉
                            text(
                                "gtneverreset.nuclear.nei.water.yield",
                                String.format("%.1f", yieldMilli / 1000.0),
                                count),
                            // #tr gtneverreset.nuclear.nei.water.feedstock
                            // # Per 1,000 L enriched UF6
                            // # zh_CN 每 1,000 L 浓缩六氟化铀
                            text("gtneverreset.nuclear.nei.water.feedstock"),
                            // #tr gtneverreset.nuclear.nei.water.ore
                            // # %s Uraninite per fuel rod
                            // # zh_CN 每根燃料棒需 %s 沥青铀矿
                            text("gtneverreset.nuclear.nei.water.ore", String.format("%.1f", orePerRod)),
                            // #tr gtneverreset.nuclear.nei.water.reactor
                            // # Reactor: feedwater
                            // # zh_CN 反应堆：供水
                            text("gtneverreset.nuclear.nei.water.reactor"),
                            // #tr gtneverreset.nuclear.nei.water.output
                            // # EU/t output x%s
                            // # zh_CN EU/t 输出 ×%s
                            text(
                                "gtneverreset.nuclear.nei.water.output",
                                String.format("%.2f", BTSWaterGrade.outputMilli(waterGrade) / 1000.0)),
                            // #tr gtneverreset.nuclear.nei.water.ungraded
                            // # Water and distilled water
                            // # zh_CN 普通水和蒸馏水
                            text("gtneverreset.nuclear.nei.water.ungraded"),
                            // #tr gtneverreset.nuclear.nei.water.ungraded_effect
                            // # Run the reactor at x1.00.
                            // # zh_CN 使反应堆以 ×1.00 运转。
                            text("gtneverreset.nuclear.nei.water.ungraded_effect"),
                            // #tr gtneverreset.nuclear.nei.water.no_need
                            // # Purification is optional.
                            // # zh_CN 净化水为可选。
                            text("gtneverreset.nuclear.nei.water.no_need"),
                            // #tr gtneverreset.nuclear.nei.water.max_yield
                            // # Fuel yield ranges to x9.00,
                            // # zh_CN 燃料产量最高 ×9.00，
                            text("gtneverreset.nuclear.nei.water.max_yield"),
                            // #tr gtneverreset.nuclear.nei.water.max_output
                            // # while output reaches x1.40.
                            // # zh_CN 输出最高 ×1.40。
                            text("gtneverreset.nuclear.nei.water.max_output"),
                            // #tr gtneverreset.nuclear.nei.water.summary
                            // # Graded water mainly saves fuel.
                            // # zh_CN 净化水主要用于节省燃料。
                            text("gtneverreset.nuclear.nei.water.summary"),
                            displayOnly())
                        .addTo(plantWater));
            } catch (RuntimeException broken) {
                pageFailed("water grade", grade, broken);
            }
        }
    }

    private static String fmt(long value) {
        return String.format("%,d", value);
    }

    private static String spiralChamberInput() {
        // #tr gtneverreset.nuclear.nei.spiral_input
        // # In: Spiral chamber, front wall
        // # zh_CN 输入：螺旋室前壁
        return text("gtneverreset.nuclear.nei.spiral_input");
    }

    private static String displayOnly() {
        // #tr gtneverreset.nuclear.nei.display_only
        // # Display only
        // # zh_CN 仅作资料展示
        return text("gtneverreset.nuclear.nei.display_only");
    }

    private static String text(String key, Object... values) {
        return values.length == 0 ? StatCollector.translateToLocal(key)
            : StatCollector.translateToLocalFormatted(key, values);
    }
}
