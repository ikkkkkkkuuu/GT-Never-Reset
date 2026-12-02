package com.xyp.gtneverreset.common.recipe.gtneverreset;

import static com.xyp.gtneverreset.common.gui.modularui.BTSText.translate;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLQuasarFluids;
import com.xyp.gtneverreset.common.fluid.beyondthestars.SLRealityFluids;
import com.xyp.gtneverreset.common.gui.modularui.BTSFormat;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLItems;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLP5Items;
import com.xyp.gtneverreset.common.item.items.beyondthestars.SLQuasarItems;
import com.xyp.gtneverreset.common.machine.eye.field.AttractorField;
import com.xyp.gtneverreset.common.machine.eye.field.CollapseOverlay;
import com.xyp.gtneverreset.common.machine.eye.field.GalacticMergerOverlay;
import com.xyp.gtneverreset.common.machine.eye.field.GalaxyField;
import com.xyp.gtneverreset.common.machine.eye.field.MagnetarCollapseOverlay;
import com.xyp.gtneverreset.common.machine.eye.field.StellarField;
import com.xyp.gtneverreset.common.machine.eye.field.TierParams;
import com.xyp.gtneverreset.common.machine.eye.field.TrimDef;
import com.xyp.gtneverreset.common.machine.eye.star.EyeMilestones;
import com.xyp.gtneverreset.common.machine.eye.star.EyeStarRuntime;
import com.xyp.gtneverreset.common.machine.eye.star.EyeTransition;
import com.xyp.gtneverreset.common.machine.eye.star.RawStarMatterYield;
import com.xyp.gtneverreset.common.machine.eye.star.StarDef;
import com.xyp.gtneverreset.common.recipe.EyeRecipe;
import com.xyp.gtneverreset.common.recipe.EyeRecipeMaps;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;
import tectech.TecTech;
import tectech.recipe.EyeOfHarmonyRecipe;
import tectech.recipe.EyeOfHarmonyRecipeStorage;
import tectech.util.FluidStackLong;
import tectech.util.ItemStackLong;

/** Eye processing recipes and display entries imported from TecTech after its planet data loads. */
public final class EyeRecipeRegistry {

    private EyeRecipeRegistry() {}

    private static final long MINUTE = 20L * 60L;
    private static final long BILLION = 1_000_000_000L;

    /** Trigger item → recipe. Every target (star chart, dimension display block) is its own Item. */
    private static final Map<Item, EyeRecipe> BY_TRIGGER = new IdentityHashMap<>();
    private static final Map<String, EyeRecipe> BY_KEY = new LinkedHashMap<>();
    private static final Set<Fluid> INPUT_FLUIDS = new HashSet<>();
    private static boolean loaded;
    private static int converted;

    /** The planet recipe the controller-slot item selects, or null (stars are {@link StarDef#byChart}). */
    public static EyeRecipe lookup(ItemStack target) {
        if (target == null || target.getItem() == null) return null;
        final EyeRecipe recipe = BY_TRIGGER.get(target.getItem());
        if (recipe == null) return null;
        return recipe.trigger.getItemDamage() == target.getItemDamage() ? recipe : null;
    }

    public static EyeRecipe byKey(String key) {
        return key == null ? null : BY_KEY.get(key);
    }

    public static Collection<EyeRecipe> all() {
        return Collections.unmodifiableCollection(BY_KEY.values());
    }

    /** Every fluid some recipe consumes: what the Eye's input sockets drain into its buffers. */
    public static boolean isInputFluid(Fluid fluid) {
        return fluid != null && INPUT_FLUIDS.contains(fluid);
    }

    public static Set<Fluid> inputFluids() {
        return Collections.unmodifiableSet(INPUT_FLUIDS);
    }

    /** Number of TecTech planet recipes converted at load-complete. */
    public static int convertedCount() {
        return converted;
    }

    public static void onLoadComplete() {
        if (loaded) return;
        registerStars();
        convertTecTech();
        registerDisplay();
        loaded = true;
        GTNeverReset.LOG.info(
            "registered {} Eye of Harmony stars and {} planet recipes",
            StarDef.all()
                .size(),
            converted);
    }

    /**
     * D-49 (d49-build-plan.md §6.1): the stars are live, per-cycle {@link StarDef}s, not batch runs. Upkeep and
     * product per 60 s cycle at p = 1 (× p × mean Y × r). T1-T3 keep today's per-minute balance (H/He split 1:1 at
     * the same total, D-49 "constant supply of helium and hydrogen"); T4 is the neutron star (SpaceTime containment
     * plus the HSM feed, 3.6864 L of WDM per L of HSM); T5 Sirius B cools WDM into BDM in batches; T6 the magnetar is
     * held by a constant Antipolarization Agent feed (my answer, B-37). The T5/T6 runtime is unit 5.
     */
    private static void registerStars() {
        // fluidOrNull, never fluidOf: a missing fluid costs only the stars that use it (starDef() skips them).
        final Fluid hydrogen = fluidOrNull(Materials.Hydrogen.getGas(1L));
        final Fluid helium = fluidOrNull(Materials.Helium.getGas(1L));
        final Fluid rspm = fluidOrNull(Materials.RawStarMatter.getFluid(1L));
        final Fluid wdm = fluidOrNull(Materials.WhiteDwarfMatter.getMolten(1L));
        final Fluid bdm = fluidOrNull(Materials.BlackDwarfMatter.getMolten(1L));
        final Fluid spaceTime = fluidOrNull(Materials.SpaceTime.getMolten(1L));
        final List<EyeRecipe.FluidAmount> none = Collections.emptyList();

        starDef(
            "star:sol",
            "Sol",
            TierParams.T1,
            SLItems.starChartSol,
            list(in(hydrogen, 50_000_000L), in(helium, 50_000_000L)),
            rspm,
            null,
            seed(hydrogen, helium, 1),
            none);
        starDef(
            "star:siriusa",
            "Sirius A",
            TierParams.T2,
            SLItems.starChartSiriusA,
            list(in(hydrogen, 12_500_000L), in(helium, 12_500_000L), in(rspm, 25_000L)),
            SLFluids.excitedStellarPlasma,
            null,
            seed(hydrogen, helium, 2),
            none);
        starDef(
            "star:arcturus",
            "Arcturus",
            TierParams.T3,
            SLItems.starChartArcturus,
            list(in(hydrogen, 12_500_000L), in(helium, 12_500_000L), in(SLFluids.excitedStellarPlasma, 1_250L)),
            SLFluids.rawHyperdensePlasma,
            null,
            seed(hydrogen, helium, 3),
            none);
        starDef(
            "star:neutronstar",
            "Neutron Star (Arcturus Remnant)",
            TierParams.T4,
            SLItems.starChartNeutronStar,
            list(in(spaceTime, 144L)),
            wdm,
            SLFluids.hyperdenseStellarMixture,
            none,
            none);
        starDef(
            "star:siriusb",
            "Sirius B",
            TierParams.T5,
            SLItems.starChartSiriusB,
            none,
            bdm,
            null,
            none,
            list(in(wdm, 18_432L)));
        starDef(
            "star:magnetar",
            "SGR 1806-20 (Magnetar)",
            TierParams.T6,
            SLItems.starChartMagnetar,
            list(in(SLFluids.antipolarizationAgent, MAGNETAR_AGENT_PER_CYCLE)),
            SLFluids.magnetarMatter,
            null,
            none,
            list(in(wdm, 18_432L), in(bdm, 4_608L), in(SLFluids.antipolarizationAgent, 100_000L)));
        registerGalaxies(wdm, bdm);
        registerAttractor();
    }

    /**
     * P4 (quasar-p4.md §4.6-§4.8): Eye T7 Triangulum (bursts only; product Ergomatter 600 L × Y × r × min(β̄, 1.5);
     * born by the Magnetar Collapse, whose charge is shown as its charge) and T8 Milky Way (bursts only; product
     * Superdense Ergomatter 300 L × Y × r; born by the Galactic Merger, which takes no fluid). D-55 (0.26.0): the
     * galaxy tiers run on GRB stability alone: Triangulum's Molten Magnetar Matter upkeep, the Milky Way's Ergomatter
     * feed and the Galactic Merger's Ergomatter charge are gone. Planets mode at T7 / T8 is a variant of each,
     * registered by key only: the galaxy's chart picks the tier, the Eye's mode the field.
     */
    private static void registerAttractor() {
        final Fluid darkMatter = SLRealityFluids.darkMatter;
        final Fluid superdense = SLQuasarFluids.superdenseErgomatter;
        if (darkMatter == null || superdense == null) {
            GTNeverReset.LOG.error("cannot register the Great Attractor without Dark Matter and Superdense Ergomatter");
            return;
        }
        galaxyDef(
            "star:attractor",
            "The Great Attractor",
            TierParams.T9,
            SLP5Items.starChartAttractor,
            Collections.emptyMap(),
            darkMatter,
            null,
            list(in(superdense, EyeStarRuntime.INFALL_SDE)),
            false);
        galaxyDef(
            "star:planets9",
            "Great Attractor: 9 planets",
            TierParams.PLANETS9,
            SLP5Items.starChartAttractor,
            Collections.emptyMap(),
            null,
            null,
            Collections.emptyList(),
            true);
    }

    private static void registerGalaxies(Fluid wdm, Fluid bdm) {
        final List<EyeRecipe.FluidAmount> none = Collections.emptyList();
        final Fluid ergo = SLQuasarFluids.ergomatter;
        final Fluid superdense = SLQuasarFluids.superdenseErgomatter;
        if (ergo == null || superdense == null || wdm == null || bdm == null) {
            GTNeverReset.LOG.error("[BTS] Eye T7/T8 skipped: Ergomatter or Superdense Ergomatter is not registered.");
            return;
        }
        galaxyDef(
            "star:triangulum",
            "Triangulum (M33)",
            TierParams.T7,
            SLQuasarItems.starChartTriangulum,
            Collections.emptyMap(),
            ergo,
            null,
            list(in(wdm, EyeStarRuntime.MC_WDM), in(bdm, EyeStarRuntime.MC_BDM)),
            false);
        galaxyDef(
            "star:milkyway",
            "Milky Way",
            TierParams.T8,
            SLQuasarItems.starChartMilkyWay,
            Collections.emptyMap(),
            superdense,
            null,
            none,
            false);
        galaxyDef(
            "star:planets7",
            "Triangulum: 3 planets",
            TierParams.PLANETS7,
            SLQuasarItems.starChartTriangulum,
            Collections.emptyMap(),
            null,
            null,
            none,
            true);
        galaxyDef(
            "star:planets8",
            "Milky Way: 6 planets",
            TierParams.PLANETS8,
            SLQuasarItems.starChartMilkyWay,
            Collections.emptyMap(),
            null,
            null,
            none,
            true);
    }

    private static void galaxyDef(String key, String name, TierParams tier, Item chart, Map<Fluid, Double> exact,
        Fluid product, Fluid feed, List<EyeRecipe.FluidAmount> charge, boolean variant) {
        if (chart == null) {
            GTNeverReset.LOG.error("[BTS] Eye star {} skipped: its star chart item is not registered.", key);
            return;
        }
        final StarDef def = new StarDef(
            key,
            name,
            tier,
            new ItemStack(chart, 1, 0),
            Collections.emptyList(),
            exact,
            product,
            feed,
            Collections.emptyList(),
            charge);
        if (variant) StarDef.registerVariant(def);
        else StarDef.register(def);
        INPUT_FLUIDS.addAll(def.bufferedFluids());
    }

    /**
     * T6 upkeep: Antipolarization Agent per 60 s cycle (50 L/s), the magnetar's CONSTANT feed (my answer to
     * plan §17 item 5). It also charges the flare shield (2·r A/s, my ruling 2026-10-13, B-60); the Agent trim in the
     * Field sockets comes on top. PROPOSED (B-37).
     */
    public static final long MAGNETAR_AGENT_PER_CYCLE = 3_000L;

    /** The T1-T3 ignition seed cloud: H and He, {@code 10^8 × 2^(N−1)} L each (plan §6.3). */
    private static List<EyeRecipe.FluidAmount> seed(Fluid hydrogen, Fluid helium, int tier) {
        final long amount = StarDef.IGNITION_SEED_BASE << (tier - 1);
        return list(in(hydrogen, amount), in(helium, amount));
    }

    private static void starDef(String key, String name, TierParams tier, Item chart,
        List<EyeRecipe.FluidAmount> upkeep, Fluid product, Fluid feed, List<EyeRecipe.FluidAmount> seed,
        List<EyeRecipe.FluidAmount> charge) {
        if (chart == null) {
            GTNeverReset.LOG.error("[BTS] Eye star {} skipped: its star chart item is not registered.", key);
            return;
        }
        final List<EyeRecipe.FluidAmount> all = new ArrayList<>(upkeep);
        all.addAll(seed);
        all.addAll(charge);
        for (EyeRecipe.FluidAmount fa : all) {
            if (fa.fluid == null) {
                GTNeverReset.LOG.error("[BTS] Eye star {} skipped: one of its fluids is not registered.", key);
                return;
            }
        }
        if (product == null || (tier.feed && feed == null)) {
            GTNeverReset.LOG.error("[BTS] Eye star {} skipped: its product or feed fluid is not registered.", key);
            return;
        }
        final StarDef def = new StarDef(
            key,
            name,
            tier,
            new ItemStack(chart, 1, 0),
            upkeep,
            product,
            feed,
            seed,
            charge);
        StarDef.register(def);
        INPUT_FLUIDS.addAll(def.bufferedFluids());
    }

    /** {@code RECIPE_UMV x 4^(tier-1) x base ticks} (Q-5). */
    public static long euPerRun(int tier, long ticks) {
        return TierEU.RECIPE_UMV * (1L << (2 * (tier - 1))) * ticks;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, EyeOfHarmonyRecipe> tecTechMap() {
        final EyeOfHarmonyRecipeStorage storage = TecTech.eyeOfHarmonyRecipeStorage;
        if (storage == null) throw new IllegalStateException("TecTech.eyeOfHarmonyRecipeStorage is null");
        try {
            final Field field = EyeOfHarmonyRecipeStorage.class.getDeclaredField("recipeHashMap");
            field.setAccessible(true);
            Map<String, EyeOfHarmonyRecipe> original = (Map<String, EyeOfHarmonyRecipe>) field.get(storage);
            return Collections.unmodifiableMap(new LinkedHashMap<>(original));
        } catch (ReflectiveOperationException moved) {
            throw new IllegalStateException("TecTech's EOH recipeHashMap moved: " + moved, moved);
        }
    }

    private static void convertTecTech() {
        final Fluid hydrogen = fluidOf(Materials.Hydrogen.getGas(1L), "hydrogen gas");
        final Fluid helium = fluidOf(Materials.Helium.getGas(1L), "helium gas");
        final Set<Fluid> stripped = strippedFluids();
        for (Map.Entry<String, EyeOfHarmonyRecipe> entry : tecTechMap().entrySet()) {
            final String dim = entry.getKey();
            final EyeOfHarmonyRecipe source = entry.getValue();
            if (source == null || source.getRecipeTriggerItem() == null
                || source.getRecipeTriggerItem()
                    .getItem() == null)
                continue;
            final long rocket = source.getRocketTier();
            final boolean deepDark = "DD".equals(dim) || rocket >= 9;
            final int tier = deepDark ? 4 : rocket <= 3 ? 1 : rocket <= 6 ? 2 : 3;
            final long ticks = deepDark ? 240 * MINUTE : Math.round(20 * MINUTE * Math.pow(1.25, rocket));

            final List<EyeRecipe.ItemAmount> items = new ArrayList<>();
            for (ItemStackLong out : source.getOutputItems()) {
                if (out == null || out.itemStack == null || out.stackSize <= 0) continue;
                final ItemStack one = out.itemStack.copy();
                one.stackSize = 1;
                items.add(new EyeRecipe.ItemAmount(one, out.stackSize));
            }
            final List<EyeRecipe.FluidAmount> fluids = new ArrayList<>();
            for (FluidStackLong out : source.getOutputFluids()) {
                if (out == null || out.fluidStack == null || out.amount <= 0) continue;
                final Fluid fluid = out.fluidStack.getFluid();
                if (fluid == null || stripped.contains(fluid)) continue;
                fluids.add(new EyeRecipe.FluidAmount(fluid, out.amount));
            }
            final ItemStack trigger = source.getRecipeTriggerItem()
                .copy();
            trigger.stackSize = 1;
            add(
                new EyeRecipe(
                    "planet:" + dim,
                    deepDark ? "The Deep Dark" : "Planet " + dim + " (R" + rocket + ")",
                    tier,
                    trigger,
                    list(in(hydrogen, source.getHydrogenRequirement()), in(helium, source.getHeliumRequirement())),
                    items,
                    fluids,
                    ticks,
                    euPerRun(tier, ticks),
                    source.getBaseRecipeSuccessChance(),
                    (int) Math.max(0, Math.min(8, source.getSpacetimeCasingTierRequired())),
                    deepDark ? 9 : (int) Math.max(0, Math.min(9, rocket))));
            converted++;
        }
    }

    /** Raw Star Matter and the three special matters: dropped from converted planets (Q-12). */
    private static Set<Fluid> strippedFluids() {
        final Set<Fluid> out = new HashSet<>();
        for (Materials m : new Materials[] { Materials.RawStarMatter, Materials.WhiteDwarfMatter,
            Materials.BlackDwarfMatter, Materials.Universium }) {
            for (FluidStack fs : new FluidStack[] { m.getFluid(1L), m.getMolten(1L), m.getGas(1L), m.getPlasma(1L) }) {
                if (fs != null && fs.getFluid() != null) out.add(fs.getFluid());
            }
        }
        return out;
    }

    private static void registerDisplay() {
        int failed = 0;
        for (StarDef def : StarDef.all()) {
            try {
                displayStar(def);
            } catch (RuntimeException broken) {
                failed++;
                GTNeverReset.LOG.warn("[BTS] Eye NEI page for {} skipped: {}", def.key, broken.toString());
            }
        }
        for (EyeRecipe recipe : BY_KEY.values()) {
            try {
                display(recipe);
            } catch (RuntimeException broken) {
                // One page, never the rest: the recipe itself still runs in the Eye.
                failed++;
                GTNeverReset.LOG.warn("[BTS] Eye NEI page for {} skipped: {}", recipe.key, broken.toString());
            }
        }
        // D-49 unit 5: the transition and stability-field pages
        for (int tier = 1; tier < EyeStarRuntime.MAX_UNLOCK; tier++) {
            final EyeTransition.Type type = EyeTransition.Type.leaving(tier);
            try {
                displayTransition(type);
            } catch (RuntimeException broken) {
                failed++;
                GTNeverReset.LOG.warn("[BTS] Eye transition page {} skipped: {}", type, broken.toString());
            }
        }
        for (StarDef def : StarDef.all()) {
            try {
                displayField(def);
            } catch (RuntimeException broken) {
                failed++;
                GTNeverReset.LOG.warn("[BTS] Eye field page for {} skipped: {}", def.key, broken.toString());
            }
        }
        if (failed > 0) GTNeverReset.LOG.warn("[BTS] {} Eye NEI pages skipped (see above).", failed);
    }

    /**
     * D-49 transition page (plan §12 NEI (b)): the chart that goes in the slot (not consumed) and the core in, the
     * event fluids in, the new star's product out; the milestones and the rules in the description.
     */
    private static void displayTransition(EyeTransition.Type type) {
        final StarDef from = StarDef.ofTier(type.from), to = StarDef.byKey(type.dest);
        final Item core = EyeStarRuntime.coreFor(type.from);
        if (to == null || core == null) return;
        final List<FluidStack> fluids = new ArrayList<>();
        final List<String> desc = new ArrayList<>();
        final String fromName = from == null ? "T" + type.from : clip(translate(from.localizationKey()), 14);
        // #tr gtneverreset.beyond_the_stars.nei.eye.transition.title
        // # T%s -> T%s: %s
        // # zh_CN T%s → T%s：%s
        desc.add(
            translate(
                "gtneverreset.beyond_the_stars.nei.eye.transition.title",
                type.from,
                type.from + 1,
                translate(type.localizationKey())));
        // #tr gtneverreset.beyond_the_stars.nei.eye.transition.chart_slot
        // # Chart in the slot, core in
        // # zh_CN 将星图放入控制器槽，
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.chart_slot"));
        // #tr gtneverreset.beyond_the_stars.nei.eye.transition.escrow
        // # {\\SPACE}escrow (consumed on
        // # zh_CN 暂存核心（首次成功后
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.escrow"));
        // #tr gtneverreset.beyond_the_stars.nei.eye.transition.success_consumes
        // # {\\SPACE}success, first time only)
        // # zh_CN 才会消耗）。
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.success_consumes"));
        // #tr gtneverreset.beyond_the_stars.nei.eye.transition.milestones
        // # Milestones on %s:
        // # zh_CN %s 的里程碑：
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.milestones", fromName));
        switch (type) {
            case MASS_INFUSION:
            case SHELL_IGNITION: {
                final boolean mi = type == EyeTransition.Type.MASS_INFUSION;
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.resonance
                // # {\\SPACE}%s L made, Resonant %s s
                // # zh_CN {\\SPACE}产出 %s L，谐振 %s s
                desc.add(
                    translate(
                        "gtneverreset.beyond_the_stars.nei.eye.transition.resonance",
                        compact((long) EyeMilestones.PROD_NEED[type.from]),
                        fmt(EyeMilestones.RES_NEED[type.from])));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.run_stable
                // # %s lit, Stable or better;
                // # zh_CN %s 须运行且至少处于稳定；
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.run_stable", fromName));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.fuel_at_start
                // # {\\SPACE}the fluid taken at start
                // # zh_CN {\\SPACE}启动时消耗对应流体
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.fuel_at_start"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.mass_timing
                // # 600 s live, P drift +4
                // # zh_CN 维持运行 600 s，P 漂移 +4
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.shell_timing
                // # 603 s: Θ ramps in, T3 trims
                // # zh_CN 603 s：Θ 逐步升高，可使用 T3 调节剂
                desc.add(
                    mi ? translate("gtneverreset.beyond_the_stars.nei.eye.transition.mass_timing")
                        : translate("gtneverreset.beyond_the_stars.nei.eye.transition.shell_timing"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.shell_helium_flash
                // # {\\SPACE}forced helium flash at 600 s
                // # zh_CN {\\SPACE}第 600 秒强制触发氦闪
                if (!mi) desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.shell_helium_flash"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.survival
                // # Survive: it becomes %s
                // # zh_CN 撑过事件后变为 %s
                desc.add(
                    translate(
                        "gtneverreset.beyond_the_stars.nei.eye.transition.survival",
                        clip(translate(to.localizationKey()), 9)));
                break;
            }
            case CORE_COLLAPSE:
                fluids.add(new FluidStack(EyeStarRuntime.timeFluid(), 94_000));
                // the bounce absorbs up to 90,000 L of SpaceTime on top of the neutron star's first cycle
                fluids.add(new FluidStack(EyeStarRuntime.spaceTimeFluid(), 90_000));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.collapse_milestone
                // # {\\SPACE}%s L, %s s, %s flashes
                // # zh_CN {\\SPACE}%s L，%s s，%s 次氦闪
                desc.add(
                    translate(
                        "gtneverreset.beyond_the_stars.nei.eye.transition.collapse_milestone",
                        compact((long) EyeMilestones.PROD_NEED[3]),
                        fmt(EyeMilestones.RES_NEED[3]),
                        EyeMilestones.FLASHES_NEED));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.collapse_time
                // # 1: Time <=100 L/s, 94,000 L
                // # zh_CN 1. 注入时间 ≤100 L/s，共 94,000 L
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.collapse_time"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.collapse_bounce
                // # 2: bounce +%s, -1 per
                // # zh_CN 2. 反弹 +%s，每
                desc.add(
                    translate(
                        "gtneverreset.beyond_the_stars.nei.eye.transition.collapse_bounce",
                        Math.round(CollapseOverlay.BOUNCE_SHOCK)));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.collapse_spacetime
                // # {\\SPACE}1,000 L SpaceTime (<=90k)
                // # zh_CN {\\SPACE}1,000 L 时空抵消 1 点（≤90,000 L）
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.collapse_spacetime"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.collapse_supernova
                // # {\\SPACE}P or Θ > +100: SUPERNOVA
                // # zh_CN {\\SPACE}P 或 Θ > +100 时发生超新星爆发
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.collapse_supernova"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.collapse_stable
                // # 3: Stable 60 s within 180 s
                // # zh_CN 3. 在 180 s 内保持稳定达 60 s
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.collapse_stable"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.replay_no_core
                // # Re-runs need no core
                // # zh_CN 再次运行无需核心
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.replay_no_core"));
                break;
            case FIRST_COOLING:
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.cooling_milestone
                // # {\\SPACE}%s L WDM (Stable), %s s
                // # zh_CN {\\SPACE}稳定时产出 %s L 白矮星物质，%s s
                desc.add(
                    translate(
                        "gtneverreset.beyond_the_stars.nei.eye.transition.cooling_milestone",
                        compact((long) EyeMilestones.PROD_NEED[4]),
                        fmt(EyeMilestones.RES_NEED[4])));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.cooling_resonant
                // # {\\SPACE}Resonant, 1 Deep Dark run
                // # zh_CN {\\SPACE}的谐振，并运行深暗之域 1 次
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.cooling_resonant"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.cooling_first_batch
                // # The first Sirius B batch:
                // # zh_CN 天狼星 B 的首批冷却：
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.cooling_first_batch"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.cooling_yield
                // # {\\SPACE}mean Y >= 0.9, no fracture
                // # zh_CN {\\SPACE}平均产率 Y ≥ 0.9，且无破裂
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.cooling_yield"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.cooling_fail
                // # Fail: BDM salvaged, the
                // # zh_CN 失败时仍可回收黑矮星物质，
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.cooling_fail"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.cooling_retry
                // # {\\SPACE}next charge tries again
                // # zh_CN {\\SPACE}下次投料可重试
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.cooling_retry"));
                break;
            case MAGNETAR_COLLAPSE:
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_link
                // # {\\SPACE}Stability Link 30 min (1.5
                // # zh_CN {\\SPACE}稳定链路持续 30 分钟（轨道接收 1.5
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_link"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_link_energy
                // # {\\SPACE}Bu/t = 1.5e13 EU/t on the rail,
                // # zh_CN {\\SPACE}Bu/t = 1.5e13 EU/t，
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_link_energy"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_link_bank
                // # {\\SPACE}high bank 25-75%%)
                // # zh_CN {\\SPACE}高侧占 25–75%%）
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_link_bank"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_milestone
                // # {\\SPACE}%s L Stable, %s s, %s flares
                // # zh_CN {\\SPACE}稳定时产出 %s L，谐振 %s s，%s 次耀斑
                desc.add(
                    translate(
                        "gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_milestone",
                        compact((long) EyeMilestones.PROD_NEED[6]),
                        fmt(EyeMilestones.RES_NEED[6]),
                        EyeMilestones.FLARES_NEED));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_ports
                // # Rail ports: 1+ high, 1+ low
                // # zh_CN 轨道接收仓：高侧和低侧至少各 1 个
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_ports"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.begin
                // # Begin: GUI or Begin hatch
                // # zh_CN 通过界面或启动仓开始
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.begin"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_overfeed
                // # 1: overfeed 300 s (charge)
                // # zh_CN 1. 过量供给 300 s（消耗启动材料）
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_overfeed"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_shock
                // # 2: shock P +%s, -10 per
                // # zh_CN 2. 冲击使 P +%s，
                desc.add(
                    translate(
                        "gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_shock",
                        Math.round(MagnetarCollapseOverlay.DEFAULT_SHOCK)));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_reduce
                // # {\\SPACE}Bu/t above 1.5 that second
                // # zh_CN {\\SPACE}当秒超过 1.5 Bu/t 的部分每 Bu/t 抵消 10 点
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_reduce"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_unit
                // # {\\SPACE}(1 Bu/t = 1e13 EU/t)
                // # zh_CN {\\SPACE}（1 Bu/t = 1e13 EU/t）
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_unit"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_purge
                // # {\\SPACE}(time a purge onto it)
                // # zh_CN {\\SPACE}（在该时点启动吹扫）
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_purge"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_capture
                // # 3: capture: Stable 60 s
                // # zh_CN 3. 俘获阶段保持稳定达 60 s，
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_capture"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_capture_time
                // # {\\SPACE}within 420-600 s
                // # zh_CN {\\SPACE}计时窗口为 420–600 s
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.magnetar_capture_time"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.replay_no_link
                // # Re-runs: no core, no link
                // # zh_CN 再次运行无需核心和链路
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.replay_no_link"));
                break;
            case GALACTIC_MERGER:
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_link
                // # {\\SPACE}Heavy Link 30 min (6 Bu/t
                // # zh_CN {\\SPACE}重型链路持续 30 分钟（6 Bu/t
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.merger_link"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_link_energy
                // # {\\SPACE}= 6.0e13 EU/t, >= 50%% on
                // # zh_CN {\\SPACE}= 6.0e13 EU/t，至少 50%%
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.merger_link_energy"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_link_halo
                // # {\\SPACE}the halo ports)
                // # zh_CN {\\SPACE}由晕区接收仓接收）
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.merger_link_halo"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_milestone
                // # {\\SPACE}%s L Stable, %s s, %s mergers
                // # zh_CN {\\SPACE}稳定时产出 %s L，谐振 %s s，%s 次并合
                desc.add(
                    translate(
                        "gtneverreset.beyond_the_stars.nei.eye.transition.merger_milestone",
                        compact((long) EyeMilestones.PROD_NEED[7]),
                        fmt(EyeMilestones.RES_NEED[7]),
                        EyeMilestones.MERGERS_NEED));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_ports
                // # All 8 halo ports; galaxy
                // # zh_CN 安装全部 8 个晕区接收仓；使用星系
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.merger_ports"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_mode
                // # {\\SPACE}mode, no companions
                // # zh_CN {\\SPACE}模式，移除伴星
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.merger_mode"));
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.begin"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_duration
                // # %s s: demand 1.5 -> 6 Bu/t
                // # zh_CN %s s：需求从 1.5 升至 6 Bu/t
                desc.add(
                    translate(
                        "gtneverreset.beyond_the_stars.nei.eye.transition.merger_duration",
                        GalacticMergerOverlay.DURATION));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_energy
                // # {\\SPACE}(1.5e13 -> 6.0e13 EU/t)
                // # zh_CN {\\SPACE}（1.5e13 → 6.0e13 EU/t）
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.merger_energy"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_passes
                // # 3 passes (600/1200/1800 s):
                // # zh_CN 3 次掠过（600/1,200/1,800 s）：
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.merger_passes"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_pass_effect
                // # {\\SPACE}W +-12, P +5 for 5 s
                // # zh_CN {\\SPACE}W ±12，P +5，持续 5 s
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.merger_pass_effect"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_settle
                // # Then Stable 120 s in 300 s
                // # zh_CN 随后在 300 s 内保持稳定达 120 s
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.merger_settle"));
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.replay_no_link"));
                break;
            case INFALL:
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.infall_deep_link
                // # {\\SPACE}Deep Link 30 min (24 Bu/t,
                // # zh_CN {\\SPACE}深空链路持续 30 分钟（24 Bu/t，
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.infall_deep_link"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.infall_collar_share
                // # {\\SPACE}half on the collars, beam
                // # zh_CN {\\SPACE}准直环接收一半，束流
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.infall_collar_share"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.infall_rho
                // # {\\SPACE}rho >= 1)
                // # zh_CN {\\SPACE}ρ ≥ 1）
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.infall_rho"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.infall_milestone
                // # {\\SPACE}%s L Stable, %s s, %s crossings
                // # zh_CN {\\SPACE}稳定时产出 %s L，谐振 %s s，%s 次穿越
                desc.add(
                    translate(
                        "gtneverreset.beyond_the_stars.nei.eye.transition.infall_milestone",
                        compact((long) EyeMilestones.PROD_NEED[8]),
                        fmt(EyeMilestones.RES_NEED[8]),
                        EyeMilestones.CROSSINGS_NEED));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.infall_injector
                // # Pellet Injector, hold >= 6;
                // # zh_CN 安装弹丸注入仓，束缚等级 ≥ 6；
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.infall_injector"));
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.merger_mode"));
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.begin"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.infall_demand
                // # 1,800 s: demand 6 -> 24 Bu/t
                // # zh_CN 1,800 s：需求从 6 升至 24 Bu/t
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.infall_demand"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.infall_ramp
                // # {\\SPACE}V ramps in over 600 s
                // # zh_CN {\\SPACE}V 在 600 s 内逐步升高
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.infall_ramp"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.infall_flow
                // # {\\SPACE}forced flow of 6 at 1,200 s
                // # zh_CN {\\SPACE}1,200 s 时强制出现规模为 6 的星系流
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.infall_flow"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.infall_settle
                // # Then Stable 120 s by 2,100 s
                // # zh_CN 随后在 2,100 s 前保持稳定达 120 s
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.infall_settle"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.infall_fail
                // # Fail: the Milky Way stays
                // # zh_CN 失败时银河系仍在
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.infall_fail"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.infall_keep_core
                // # {\\SPACE}lit at T8, core kept
                // # zh_CN {\\SPACE}T8 运行，核心保留
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.infall_keep_core"));
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.replay_no_link"));
                break;
            case MAGNETAR_MERGER:
            default:
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_batches
                // # {\\SPACE}%s batches, mean Y >= 0.9
                // # zh_CN {\\SPACE}完成 %s 个批次，平均产率 Y ≥ 0.9
                desc.add(
                    translate(
                        "gtneverreset.beyond_the_stars.nei.eye.transition.merger_batches",
                        EyeMilestones.GOOD_BATCHES_NEED));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_imprint
                // # No star lit. Imprint: hold
                // # zh_CN 须无恒星运行。刻印阶段将
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.merger_imprint"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_polarity
                // # {\\SPACE}Π in +60..+70 for 120 s
                // # zh_CN {\\SPACE}Π 维持在 +60 至 +70 达 120 s
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.merger_polarity"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_critical
                // # {\\SPACE}(above +70 is Critical)
                // # zh_CN {\\SPACE}（高于 +70 即为临界）
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.merger_critical"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_release
                // # {\\SPACE}(<=600 s); release: Π
                // # zh_CN {\\SPACE}（最多 600 s）；释放阶段须将 Π
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.merger_release"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_release_duration
                // # {\\SPACE}inside ±40 within 60 s
                // # zh_CN {\\SPACE}在 60 s 内调至 ±40 以内
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.merger_release_duration"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.transition.merger_reignite
                // # Every re-spawn: the charge
                // # zh_CN 每次重现均需消耗启动材料
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.merger_reignite"));
                break;
        }
        // #tr gtneverreset.beyond_the_stars.nei.eye.transition.fail
        // # Fail: star lost, core kept
        // # zh_CN 失败时失去恒星，核心保留
        if (type != EyeTransition.Type.INFALL)
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.fail"));
        // the event fluids plus the new star's first cycle (p = 1, default feed): the same amounts the controller
        // waits for before it begins (EyeStarRuntime.transitionNeeds)
        for (Map.Entry<Fluid, Long> need : EyeStarRuntime.transitionNeeds(type, 1, EyeStarRuntime.FEED_DEFAULT)
            .entrySet()) {
            if (need.getKey() == null) return;
            final FluidStack have = findFluid(fluids, need.getKey());
            final long litres = need.getValue() + (have == null ? 0 : have.amount);
            if (have != null) fluids.remove(have);
            fluids.add(new FluidStack(need.getKey(), (int) Math.min(Integer.MAX_VALUE, litres)));
        }
        // #tr gtneverreset.beyond_the_stars.nei.eye.transition.buffer
        // # Buffers also hold the new
        // # zh_CN 缓冲区还需为新恒星储存
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.buffer"));
        // #tr gtneverreset.beyond_the_stars.nei.eye.transition.first_cycle
        // # {\\SPACE}star's first cycle (x p)
        // # zh_CN {\\SPACE}首周期所需材料（× p）
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.transition.first_cycle"));
        for (FluidStack f : fluids) if (f.getFluid() == null) return;
        final double product = to.tier.feed ? StellarField.WDM_PER_HSM * 0.694 * StellarField.CYCLE_SECONDS
            : to.tier.shear ? GalaxyField.T8_SUPERDENSE : to.productBase();
        GTValues.RA.stdBuilder()
            .itemInputs(to.chart.copy(), new ItemStack(core, 1, 0))
            .fluidInputs(fluids.toArray(new FluidStack[0]))
            .fluidOutputs(new FluidStack(to.product, (int) Math.max(1, Math.round(product))))
            .duration(20)
            .eut(0)
            .fake()
            .ignoreCollision()
            .setNEIDesc(desc.toArray(new String[0]))
            .addTo(EyeRecipeMaps.TRANSITION);
    }

    private static FluidStack findFluid(List<FluidStack> list, Fluid fluid) {
        for (FluidStack f : list) if (f.getFluid() == fluid) return f;
        return null;
    }

    /**
     * D-49 stability-field page (plan §12 NEI (c)): the chart in, one unit of each trim fluid in, the effects per
     * unit and the caps (per second, x parallel) in the description.
     */
    private static void displayField(StarDef def) {
        final TierParams t = def.tier;
        final List<FluidStack> fluids = new ArrayList<>();
        final List<String> desc = new ArrayList<>();
        desc.add("T" + t.n + " " + clip(translate(def.localizationKey()), 25));
        // #tr gtneverreset.beyond_the_stars.nei.eye.field.gauges
        // # Gauges %s, 0 is the target
        // # zh_CN 仪表 %s，目标值为 0
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.field.gauges", gaugeList(t)));
        if (t.event != null) {
            // #tr gtneverreset.beyond_the_stars.nei.eye.field.periodic_event
            // # %s every %s-%s s
            // # zh_CN %s 每 %s–%s s 出现一次
            desc.add(
                translate(
                    "gtneverreset.beyond_the_stars.nei.eye.field.periodic_event",
                    clip(translate(t.event.localizationKey()), 12),
                    Math.round(t.event.everyMin),
                    Math.round(t.event.everyMax)));
        }
        // #tr gtneverreset.beyond_the_stars.nei.eye.field.temperature
        // # Θ follows +90 -> -90 / 7,200 s
        // # zh_CN Θ 在 7,200 s 内从 +90 降至 −90
        if (t.batch) desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.field.temperature"));
        // #tr gtneverreset.beyond_the_stars.nei.eye.field.shield
        // # Agent upkeep + trim charge A
        // # zh_CN 供给反极化剂和注入调节剂均为护盾 A 充能
        if (t.shield) desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.field.shield"));
        if (t.burstDriven()) {
            // P4: bursts drive the galaxy field (quasar-p4.md §4.2)
            // #tr gtneverreset.beyond_the_stars.nei.eye.field.pressure
            // # P: +%s x (β - 1), bursts heat
            // # zh_CN P：+%s ×（β − 1），伽马暴使场升温
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.field.pressure", t.planets() ? 1 : 3));
            if (t.galaxy) {
                // #tr gtneverreset.beyond_the_stars.nei.eye.field.precession
                // # W: 1.5 x s, +6 (γlo - γhi)
                // # zh_CN W：1.5 × s，+6（γlo − γhi）
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.field.precession"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.field.aim_banks
                // # {\\SPACE}aim the rail's two banks
                // # zh_CN {\\SPACE}调节轨道两侧的束流分配
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.field.aim_banks"));
            }
            // #tr gtneverreset.beyond_the_stars.nei.eye.field.shear
            // # Λ: drift 2.0, -10 γhalo
            // # zh_CN Λ：漂移 2.0，−10 γhalo
            if (t.shear) desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.field.shear"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.field.beta
            // # β = bursts / (D x m x p)
            // # zh_CN β = 伽马暴 /（D × m × p）
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.field.beta"));
        }
        // #tr gtneverreset.beyond_the_stars.nei.eye.field.trims
        // # Trims, Field sockets only:
        // # zh_CN 调节剂只能从力场接口注入：
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.field.trims"));
        for (TrimDef trim : t.trims()) {
            final Fluid fluid = EyeStarRuntime.trimFluid(trim.kind);
            if (fluid == null) continue;
            if (fluids.size() < 6) fluids.add(new FluidStack(fluid, trim.kind.unitLitres));
            // #tr gtneverreset.beyond_the_stars.nei.eye.field.trim.helium
            // # He
            // # zh_CN 氦气
            // #tr gtneverreset.beyond_the_stars.nei.eye.field.trim.hydrogen
            // # H
            // # zh_CN 氢气
            // #tr gtneverreset.beyond_the_stars.nei.eye.field.trim.super_coolant
            // # Cool
            // # zh_CN 超级冷却剂
            // #tr gtneverreset.beyond_the_stars.nei.eye.field.trim.space
            // # Space
            // # zh_CN 空间
            // #tr gtneverreset.beyond_the_stars.nei.eye.field.trim.spacetime
            // # ST
            // # zh_CN 时空
            // #tr gtneverreset.beyond_the_stars.nei.eye.field.trim.tengam
            // # Tg
            // # zh_CN 纯化腾艮
            // #tr gtneverreset.beyond_the_stars.nei.eye.field.trim.dssf
            // # DSSF
            // # zh_CN 维度转移超流体
            // #tr gtneverreset.beyond_the_stars.nei.eye.field.trim.raw_star_matter
            // # RSPM
            // # zh_CN 原始恒星物质
            // #tr gtneverreset.beyond_the_stars.nei.eye.field.trim.agent
            // # Agent
            // # zh_CN 反极化剂
            // #tr gtneverreset.beyond_the_stars.nei.eye.field.trim.dark_matter
            // # DM
            // # zh_CN 巨引源暗物质
            final StringBuilder fx = new StringBuilder(
                translate(
                    "gtneverreset.beyond_the_stars.nei.eye.field.trim." + trim.kind.name()
                        .toLowerCase(Locale.ROOT))).append(':');
            for (int k = 0; k < 4; k++) {
                final double v = trim.fx(k);
                if (v == 0) continue;
                fx.append(' ')
                    .append(StellarField.GAUGE_SYM[k])
                    .append(v > 0 ? "+" : "")
                    .append(v == Math.rint(v) ? String.valueOf((long) v) : String.valueOf(v));
            }
            if (trim.kind == TrimDef.Kind.AGENT) fx.append(" A+4");
            // #tr gtneverreset.beyond_the_stars.nei.eye.field.trim_cap
            // # {\\SPACE}cap %s
            // # zh_CN {\\SPACE}上限 %s
            fx.append(translate("gtneverreset.beyond_the_stars.nei.eye.field.trim_cap", Math.round(trim.cap)));
            desc.add(fx.toString());
        }
        // #tr gtneverreset.beyond_the_stars.nei.eye.field.cap_units
        // # Per unit shown; cap units/s
        // # zh_CN 上述效果按单位计，上限单位为每秒
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.field.cap_units"));
        // #tr gtneverreset.beyond_the_stars.nei.eye.field.cap_parallel
        // # {\\SPACE}x parallel; not buffered
        // # zh_CN 再乘并行数，调节剂不进入缓冲区
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.field.cap_parallel"));
        if (fluids.isEmpty()) return;
        GTValues.RA.stdBuilder()
            .itemInputs(def.chart.copy())
            .fluidInputs(fluids.toArray(new FluidStack[0]))
            .duration(20)
            .eut(0)
            .fake()
            .ignoreCollision()
            .setNEIDesc(desc.toArray(new String[0]))
            .addTo(EyeRecipeMaps.FIELD);
    }

    /**
     * D-49 star page, per 60 s cycle at p = 1 (plan §12 NEI (a)): the chart in, the upkeep fluids in (up to 4), the
     * product out; the description has the EU, the ignition and the field rules. T4's HSM is fed per second at the
     * setpoint, shown here at the default (0.694 L/s = 41.64 L per cycle); T5 is per batch.
     */
    private static void displayStar(StarDef def) {
        if (def.tier.attractor && !def.tier.planets()) {
            displayAttractor(def);
            return;
        }
        if (def.galaxyTier()) {
            displayGalaxy(def);
            return;
        }
        final TierParams t = def.tier;
        final List<FluidStack> fluidsIn = new ArrayList<>();
        for (EyeRecipe.FluidAmount up : def.upkeep) {
            fluidsIn.add(new FluidStack(up.fluid, (int) Math.min(Integer.MAX_VALUE, up.amount)));
        }
        for (EyeRecipe.FluidAmount ch : def.charge) {
            if (fluidsIn.size() < 4)
                fluidsIn.add(new FluidStack(ch.fluid, (int) Math.min(Integer.MAX_VALUE, ch.amount)));
        }
        final double hsmPerCycle = 0.694 * StellarField.CYCLE_SECONDS;
        if (def.feed != null && fluidsIn.size() < 4) {
            fluidsIn.add(new FluidStack(def.feed, (int) Math.round(hsmPerCycle)));
        }
        final double product = t.feed ? StellarField.WDM_PER_HSM * hsmPerCycle : def.productBase();
        // D-55: Raw Star Matter beside the product, every Eye-minute (T5's page is per batch: 120 of them)
        final List<FluidStack> fluidsOut = new ArrayList<>();
        fluidsOut.add(new FluidStack(def.product, (int) Math.max(1, Math.round(product))));
        addRawStarMatter(fluidsOut, t, 1);
        final List<String> desc = new ArrayList<>();
        desc.add("T" + t.n + " " + clip(translate(def.localizationKey()), 25));
        // #tr gtneverreset.beyond_the_stars.nei.eye.star.batch
        // # Per 7,200 s batch:
        // # zh_CN 每个 7,200 s 的批次：
        // #tr gtneverreset.beyond_the_stars.nei.eye.star.cycle
        // # Per 60 s cycle (live star):
        // # zh_CN 恒星运行时的每个 60 s 周期：
        desc.add(
            translate(
                t.batch ? "gtneverreset.beyond_the_stars.nei.eye.star.batch"
                    : "gtneverreset.beyond_the_stars.nei.eye.star.cycle"));
        for (EyeRecipe.FluidAmount up : def.upkeep) {
            // #tr gtneverreset.beyond_the_stars.nei.eye.star.upkeep
            // # Upkeep %s L %s
            // # zh_CN 维持消耗 %s L %s
            desc.add(
                translate(
                    "gtneverreset.beyond_the_stars.nei.eye.star.upkeep",
                    compact(up.amount),
                    clip(up.fluid.getLocalizedName(new FluidStack(up.fluid, 1)), 13)));
        }
        // #tr gtneverreset.beyond_the_stars.nei.eye.star.hsm_feed
        // # HSM feed 0-1.5 L/s (shown 0.694)
        // # zh_CN 超致密恒星混合物供料 0–1.5 L/s（图示 0.694）
        if (def.feed != null) desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.star.hsm_feed"));
        // #tr gtneverreset.beyond_the_stars.nei.eye.star.cooling_charge
        // # Charge per batch: WDM 18,432 L
        // # zh_CN 每批启动料：白矮星物质 18,432 L
        if (t.batch) desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.star.cooling_charge"));
        // #tr gtneverreset.beyond_the_stars.nei.eye.star.magnetar_merger
        // # Spawned by the Magnetar Merger
        // # zh_CN 通过磁星并合形成
        if (!def.charge.isEmpty() && !t.batch)
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.star.magnetar_merger"));
        if (t.shield) {
            // #tr gtneverreset.beyond_the_stars.nei.eye.star.dwarf_wdm_topup
            // # Dwarf top-up: WDM %s
            // # zh_CN 定期补充白矮星物质 %s L
            desc.add(
                translate(
                    "gtneverreset.beyond_the_stars.nei.eye.star.dwarf_wdm_topup",
                    compact(EyeStarRuntime.TOPUP_WDM)));
            // #tr gtneverreset.beyond_the_stars.nei.eye.star.dwarf_bdm_topup
            // # {\\SPACE}+ BDM %s L per %s cycles
            // # zh_CN 及黑矮星物质 %s L，每 %s 周期一次
            desc.add(
                translate(
                    "gtneverreset.beyond_the_stars.nei.eye.star.dwarf_bdm_topup",
                    EyeStarRuntime.TOPUP_BDM,
                    EyeStarRuntime.TOPUP_CYCLES));
        }
        // #tr gtneverreset.beyond_the_stars.nei.eye.cycle_energy
        // # %s EU/cycle, wireless
        // # zh_CN 每周期 %s EU，由无线电网供能
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.cycle_energy", sci(def.euPerCycle)));
        // #tr gtneverreset.beyond_the_stars.nei.eye.star.yield
        // # Out x mean Y x upkeep r
        // # zh_CN 产出 × 平均产率 Y × 维持比例 r
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.star.yield"));
        rawStarMatterLine(desc, t);
        if (t.ignite) {
            // #tr gtneverreset.beyond_the_stars.nei.eye.star.ignition
            // # Ignition: 1 Stellar Ignition
            // # zh_CN 点火：消耗 1 份
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.star.ignition"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.star.ignition_charge
            // # {\\SPACE}Charge + H/He %s L
            // # zh_CN 恒星点火剂和 %s L 氢气/氦气
            desc.add(
                translate(
                    "gtneverreset.beyond_the_stars.nei.eye.star.ignition_charge",
                    compact(StarDef.IGNITION_SEED_BASE << (t.n - 1))));
        } else if (t.n == 4) {
            // #tr gtneverreset.beyond_the_stars.nei.eye.star.core_collapse
            // # Born by the Core Collapse
            // # zh_CN 通过核心坍缩形成
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.star.core_collapse"));
        }
        // #tr gtneverreset.beyond_the_stars.nei.eye.field_only
        // # Field: %s
        // # zh_CN 力场：%s
        // #tr gtneverreset.beyond_the_stars.nei.eye.field_with_event
        // # Field: %s, %s
        // # zh_CN 力场：%s，%s
        desc.add(
            t.event == null ? translate("gtneverreset.beyond_the_stars.nei.eye.field_only", gaugeList(t))
                : translate(
                    "gtneverreset.beyond_the_stars.nei.eye.field_with_event",
                    gaugeList(t),
                    clip(translate(t.event.localizationKey()), 12)));
        // #tr gtneverreset.beyond_the_stars.nei.eye.tier_parallel
        // # x2 parallel per tier > T%s
        // # zh_CN 每超过 T%s 一阶，并行数翻倍
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.tier_parallel", t.n));
        GTValues.RA.stdBuilder()
            .itemInputs(def.chart.copy())
            .fluidInputs(fluidsIn.toArray(new FluidStack[0]))
            .fluidOutputs(fluidsOut.toArray(new FluidStack[0]))
            .duration((int) StarDef.CYCLE_TICKS)
            .eut(0)
            .fake()
            .ignoreCollision()
            .setNEIDesc(desc.toArray(new String[0]))
            .addTo(EyeRecipeMaps.EYE);
    }

    /**
     * P4 star page per 60 s cycle at p = 1 (quasar-p4.md §4.6-§4.8): T7 Triangulum (Ergomatter 600 L out before × Y ×
     * r × min(β̄, 1.5)), T8 Milky Way (Superdense Ergomatter 300 L out before × Y × r), and planets mode (the chart;
     * the slots' rules); D-55: no fluid in (bursts alone), Raw Star Matter out beside the product. Bursts are not an
     * item: the description gives the demand.
     */
    private static void displayGalaxy(StarDef def) {
        final TierParams t = def.tier;
        final List<String> desc = new ArrayList<>();
        final List<FluidStack> in = new ArrayList<>();
        final List<FluidStack> out = new ArrayList<>();
        desc.add("T" + t.n + " " + clip(translate(def.localizationKey()), 25));
        if (t.planets()) {
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_slots
            // # Planets mode: %s slots
            // # zh_CN 行星模式：%s 个槽位
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_slots", t.slots));
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_chart
            // # The galaxy's chart + mode
            // # zh_CN 使用星系星图并切换为
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_chart"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_mode
            // # {\\SPACE}planets (GUI, OC setMode)
            // # zh_CN {\\SPACE}行星模式（界面或 OC 的 setMode）
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_mode"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_slot_bus
            // # Slot bus: 1 planet item each
            // # zh_CN 每条槽位总线放入 1 个行星物品
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_slot_bus"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_parallel
            // # Each: parallel 2^(N-k),
            // # zh_CN 每个行星的并行数为 2^(N−k)，
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_parallel"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_charge
            // # {\\SPACE}its H/He and EU at start
            // # zh_CN {\\SPACE}启动时消耗氢气、氦气和 EU
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_charge"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_success
            // # Success/parallel: (1-0.05R)
            // # zh_CN 每个并行的成功率：（1−0.05R）
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_success"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_field_factor
            // # {\\SPACE}x field (Res/Stable 1,
            // # zh_CN {\\SPACE}× 力场倍率（谐振和稳定为 1，
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_field_factor"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_field_stressed
            // # {\\SPACE}Strained 0.5, Critical 0)
            // # zh_CN {\\SPACE}受压为 0.5，临界为 0）
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_field_stressed"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_field
            // # Field: P only, d = (β-1)
            // # zh_CN 仅有 P 仪表，漂移 d =（β−1）
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_field"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_bursts
            // # Bursts: D %s Bu/t x p
            // # zh_CN 伽马暴：D 为 %s Bu/t × p
            desc.add(
                translate(
                    "gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_bursts",
                    String.format(Locale.ROOT, "%.3f", GalaxyField.demand(t.n, true, 0))));
            desc.add(" (" + BTSFormat.euOfBu(GalaxyField.demand(t.n, true, 0)) + " x p)");
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_breach
            // # Breach: runs fail, field
            // # zh_CN 力场破裂会中断行星运行；
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_breach"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_reform
            // # {\\SPACE}re-forms (nothing else)
            // # zh_CN {\\SPACE}力场会自行重建。
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.planets_reform"));
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.cycle_energy", sci(def.euPerCycle)));
            addRawStarMatter(out, t, 1);
            rawStarMatterLine(desc, t);
        } else {
            final boolean t8 = t.shear;
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.cycle
            // # Per 60 s cycle (live galaxy):
            // # zh_CN 星系运行时的每个 60 s 周期：
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.cycle"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.upkeep
            // # Upkeep: none, bursts alone
            // # zh_CN 仅用伽马暴维持，无需其他物料
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.upkeep"));
            if (!t8) {
                out.add(new FluidStack(def.product, (int) Math.round(GalaxyField.T7_ERGOMATTER)));
                // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.t7_output
                // # Out 600 L x Y x r x min(β̄,1.5)
                // # zh_CN 产出 600 L × Y × r × min(β̄,1.5)
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.t7_output"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.t7_origin
                // # Born: the Magnetar Collapse
                // # zh_CN 通过磁星坍缩形成
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.t7_origin"));
            } else {
                out.add(new FluidStack(def.product, (int) Math.round(GalaxyField.T8_SUPERDENSE)));
                // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.t8_output
                // # Out 300 L x Y x r
                // # zh_CN 产出 300 L × Y × r
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.t8_output"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.satellite_capture
                // # Satellite crossing caught:
                // # zh_CN 成功捕获穿越的卫星星系时：
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.satellite_capture"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.satellite_reward
                // # {\\SPACE}+300 L x r (stay Stable)
                // # zh_CN {\\SPACE}+300 L × r（保持稳定）
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.satellite_reward"));
                // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.t8_origin
                // # Born: the Galactic Merger
                // # zh_CN 通过星系并合形成
                desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.t8_origin"));
            }
            addRawStarMatter(out, t, 1);
            rawStarMatterLine(desc, t);
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.burst_demand
            // # Bursts: D %s Bu/t x p (GRB ports)
            // # zh_CN 伽马暴需求 D：%s Bu/t × p（接收仓）
            desc.add(
                translate(
                    "gtneverreset.beyond_the_stars.nei.eye.galaxy.burst_demand",
                    String.format(Locale.ROOT, "%.1f", GalaxyField.demandT(t.n))));
            desc.add(" (" + BTSFormat.euOfBu(GalaxyField.demandT(t.n)) + " x p)");
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.burst_surplus
            // # Bring 1.5x D; surplus: crown
            // # zh_CN 供给 1.5 倍 D，余量送往热化冠
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.burst_surplus"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.field
            // # Field: %s, minor mergers
            // # zh_CN 力场：%s，存在小规模并合
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.field", gaugeList(t)));
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.space_trim
            // # Space trims P-; aim the rail
            // # zh_CN 空间调节剂降低 P；调节轨道束流分配
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.space_trim"));
            desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.cycle_energy", sci(def.euPerCycle)));
            // #tr gtneverreset.beyond_the_stars.nei.eye.galaxy.companions
            // # Companions: %s (slot bus)
            // # zh_CN 最多 %s 个伴星（槽位总线）
            desc.add(
                translate("gtneverreset.beyond_the_stars.nei.eye.galaxy.companions", GalaxyField.maxCompanions(t.n)));
        }
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.tier_parallel", t.n));
        GTValues.RA.stdBuilder()
            .itemInputs(def.chart.copy())
            .fluidInputs(in.toArray(new FluidStack[0]))
            .fluidOutputs(out.toArray(new FluidStack[0]))
            .duration((int) StarDef.CYCLE_TICKS)
            .eut(0)
            .fake()
            .ignoreCollision()
            .setNEIDesc(desc.toArray(new String[0]))
            .addTo(EyeRecipeMaps.EYE);
    }

    /** D-55: the cycle's Raw Star Matter at p = 1, Y 1, r 1 (× {@code cycles}), added to a page's outputs. */
    private static void displayAttractor(StarDef def) {
        final TierParams t = def.tier;
        final List<String> desc = new ArrayList<>();
        final List<FluidStack> out = new ArrayList<>();
        final List<ItemStack> items = new ArrayList<>();
        desc.add("T" + t.n + " " + clip(translate(def.localizationKey()), 25));
        final net.minecraft.item.Item sup = SLP5Items.gatedPelletSuperdense;
        if (sup != null) items.add(new ItemStack(sup, 30, 0)); // ~0.5 pellets/s steady
        out.add(new FluidStack(def.product, (int) Math.round(AttractorField.DM_CYCLE)));
        addRawStarMatter(out, t, 1);
        // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.cycle
        // # Per 60 s cycle:
        // # zh_CN 每个 60 s 周期：
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.cycle"));
        // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.output
        // # Out Dark Matter 144 L x Y x r
        // # zh_CN 巨引源暗物质产出 144 L × Y × r
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.output"));
        rawStarMatterLine(desc, t);
        // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.capture_bonus
        // # {\\SPACE}+144 L per galaxy captured
        // # zh_CN {\\SPACE}每捕获 1 个星系再产出 144 L
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.capture_bonus"));
        // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.burst_demand
        // # Bursts: D 24 Bu/t x p
        // # zh_CN 伽马暴需求 D：24 Bu/t × p
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.burst_demand"));
        desc.add(" (" + BTSFormat.euOfBu(24) + " x p)");
        // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.beam
        // # Pellet beam (V's control):
        // # zh_CN 弹丸束流（控制 V）：
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.beam"));
        desc.add(" n = cap x clamp(c + k(s/15-.5))");
        // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.rho
        // # {\\SPACE}rho = beam / 1e10 GeV/s
        // # zh_CN {\\SPACE}ρ = 束流 / 1e10 GeV/s
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.rho"));
        // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.drift
        // # {\\SPACE}dV = 2 phi - 2 rho
        // # zh_CN {\\SPACE}dV = 2φ − 2ρ
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.drift"));
        // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.barrel_rating
        // # Grade x barrel: rating
        // # zh_CN 弹丸等级与炮管决定束缚等级
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.barrel_rating"));
        // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.superdense_barrel
        // # {\\SPACE}Superdense Mk I: 12
        // # zh_CN {\\SPACE}超致密弹丸，Mk I：12
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.superdense_barrel"));
        // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.ergomatter_barrel
        // # {\\SPACE}Ergomatter Mk II: 8, Mk I: 0
        // # zh_CN {\\SPACE}能层物质弹丸，Mk II：8，Mk I：0
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.ergomatter_barrel"));
        // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.magnetar_barrel
        // # {\\SPACE}Magnetar: primer only
        // # zh_CN {\\SPACE}磁星弹丸仅用于起始注入
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.magnetar_barrel"));
        // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.field
        // # Field: %s, Galactic Flow
        // # zh_CN 力场：%s，存在星系流
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.field", gaugeList(t)));
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.cycle_energy", sci(def.euPerCycle)));
        // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.companions
        // # Companions: 3 (galaxies too)
        // # zh_CN 最多 3 个伴星（也可以是星系）
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.companions"));
        // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.origin
        // # Born: The Infall
        // # zh_CN 通过坠入跃迁形成
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.origin"));
        // the flow pages: a group of n, held in full
        for (int n = AttractorField.FLOW_MIN; n <= AttractorField.FLOW_MAX; n++) {
            final List<String> fd = new ArrayList<>();
            // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.flow_size
            // # Galactic Flow: %s galaxies
            // # zh_CN 星系流：包含 %s 个星系
            fd.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.flow_size", n));
            // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.flow_warning
            // # Warned 180 s (side, size)
            // # zh_CN 提前 180 s 预警（方向和规模）
            fd.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.flow_warning"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.flow_acceptance
            // # Accepted if n <= the limit
            // # zh_CN 规模 n 不超过上限时接纳星系流
            fd.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.flow_acceptance"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.flow_default_limit
            // # {\\SPACE}(default: the hold rating);
            // # zh_CN {\\SPACE}（默认上限为束缚等级）；
            fd.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.flow_default_limit"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.flow_pass
            // # {\\SPACE}else it streams past
            // # zh_CN {\\SPACE}超出上限则放行
            fd.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.flow_pass"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.flow_peak
            // # Surge 240 s: phi peaks %s
            // # zh_CN 涌流持续 240 s，φ 峰值为 %s
            fd.add(
                translate(
                    "gtneverreset.beyond_the_stars.nei.eye.attractor.flow_peak",
                    String.format(Locale.ROOT, "%.2f", 1 + 0.25 * n)));
            // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.flow_hold
            // # Held Stable all 240 s:
            // # zh_CN 整个 240 s 均维持稳定时：
            fd.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.flow_hold"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.flow_full_capture
            // # {\\SPACE}all %s captured
            // # zh_CN {\\SPACE}捕获全部 %s 个星系
            fd.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.flow_full_capture", n));
            // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.flow_partial_capture
            // # Partly: floor(n x fraction)
            // # zh_CN 部分捕获：向下取整（n × 比例）
            fd.add(translate("gtneverreset.beyond_the_stars.nei.eye.attractor.flow_partial_capture"));
            // #tr gtneverreset.beyond_the_stars.nei.eye.attractor.flow_min_rho
            // # Needs rho_max >= %s
            // # zh_CN 所需 ρ_max ≥ %s
            fd.add(
                translate(
                    "gtneverreset.beyond_the_stars.nei.eye.attractor.flow_min_rho",
                    String.format(Locale.ROOT, "%.2f", 2 + 0.25 * n)));
            GTValues.RA.stdBuilder()
                .itemInputs(def.chart.copy())
                .fluidOutputs(new FluidStack(def.product, (int) Math.round(AttractorField.DM_CYCLE * n)))
                .duration(AttractorField.FLOW_DUR * 20)
                .eut(0)
                .fake()
                .ignoreCollision()
                .setNEIDesc(fd.toArray(new String[0]))
                .addTo(EyeRecipeMaps.EYE);
        }

        final List<ItemStack> allItems = new ArrayList<>();
        allItems.add(def.chart.copy());
        allItems.addAll(items);
        GTValues.RA.stdBuilder()
            .itemInputs(allItems.toArray(new ItemStack[0]))
            .fluidOutputs(out.toArray(new FluidStack[0]))
            .duration((int) StarDef.CYCLE_TICKS)
            .eut(0)
            .fake()
            .ignoreCollision()
            .setNEIDesc(desc.toArray(new String[0]))
            .addTo(EyeRecipeMaps.EYE);
    }

    private static void addRawStarMatter(List<FluidStack> out, TierParams t, int cycles) {
        final Fluid rspm = EyeStarRuntime.rspmFluid();
        final double litres = RawStarMatterYield.perMinute(t) * cycles;
        if (rspm == null || litres <= 0) return;
        out.add(new FluidStack(rspm, (int) Math.min(Integer.MAX_VALUE, Math.round(litres))));
    }

    /** D-55: the Raw Star Matter line of a star page's description. */
    private static void rawStarMatterLine(List<String> desc, TierParams t) {
        final double l = RawStarMatterYield.perMinute(t);
        if (l <= 0) return;
        // #tr gtneverreset.beyond_the_stars.nei.eye.raw_star_matter
        // # +RSPM %s L/min x p x Y x r
        // # zh_CN +%s L/min 原始恒星物质 × p × Y × r
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.raw_star_matter", compact(Math.round(l))));
    }

    private static String gaugeList(TierParams t) {
        final StringBuilder sb = new StringBuilder();
        for (int k : t.gauges()) {
            if (sb.length() > 0) sb.append('+');
            sb.append(StellarField.GAUGE_SYM[k]);
        }
        return sb.toString();
    }

    private static void display(EyeRecipe recipe) {
        final List<ItemStack> items = new ArrayList<>();
        for (EyeRecipe.ItemAmount out : recipe.itemOutputs) {
            if (items.size() >= 81) break;
            final ItemStack shown = out.stack.copy();
            shown.stackSize = (int) Math.min(Integer.MAX_VALUE, out.amount);
            items.add(shown);
        }
        final List<FluidStack> fluidsIn = new ArrayList<>();
        for (EyeRecipe.FluidAmount in : recipe.inputs) {
            fluidsIn.add(new FluidStack(in.fluid, (int) Math.min(Integer.MAX_VALUE, in.amount)));
        }
        final List<FluidStack> fluidsOut = new ArrayList<>();
        for (EyeRecipe.FluidAmount out : recipe.fluidOutputs) {
            if (fluidsOut.size() >= 18) break;
            fluidsOut.add(new FluidStack(out.fluid, (int) Math.min(Integer.MAX_VALUE, out.amount)));
        }
        // NEI does not wrap the description column (~28 characters), so the lines stay short. The
        // fluid slots above show the inputs; amounts past 2^31 L are clamped there, so the true
        // amounts are repeated here.
        final List<String> desc = new ArrayList<>();
        desc.add("T" + recipe.tier + " " + clip(displayName(recipe), 25));
        for (EyeRecipe.FluidAmount in : recipe.inputs) {
            // #tr gtneverreset.beyond_the_stars.nei.eye.planet.input
            // # In %s L %s
            // # zh_CN 输入 %s L %s
            desc.add(
                translate(
                    "gtneverreset.beyond_the_stars.nei.eye.planet.input",
                    compact(in.amount),
                    clip(in.fluid.getLocalizedName(new FluidStack(in.fluid, 1)), 15)));
        }
        // #tr gtneverreset.beyond_the_stars.nei.eye.planet.duration
        // # %s min before fields
        // # zh_CN 未使用力场加速时 %s 分钟
        // #tr gtneverreset.beyond_the_stars.nei.eye.planet.duration_plain
        // # %s min
        // # zh_CN %s 分钟
        desc.add(
            translate(
                recipe.isPlanet() ? "gtneverreset.beyond_the_stars.nei.eye.planet.duration"
                    : "gtneverreset.beyond_the_stars.nei.eye.planet.duration_plain",
                fmt(recipe.baseTicks / MINUTE)));
        // #tr gtneverreset.beyond_the_stars.nei.eye.planet.energy
        // # %s EU/run, wireless
        // # zh_CN 每次运行 %s EU，由无线电网供能
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.planet.energy", sci(recipe.euPerRun)));
        // #tr gtneverreset.beyond_the_stars.nei.eye.planet.success
        // # Success %s%%; time -3 %%/field tier > T%s
        // # zh_CN 成功率 %s%%；力场每超过 T%s 一阶，耗时缩短 3%%
        // #tr gtneverreset.beyond_the_stars.nei.eye.planet.star_success
        // # Star: always succeeds
        // # zh_CN 恒星配方必定成功
        desc.add(
            recipe.isPlanet()
                ? translate(
                    "gtneverreset.beyond_the_stars.nei.eye.planet.success",
                    Math.round(recipe.baseSuccess * 100),
                    recipe.compressionRequired + 1)
                : translate("gtneverreset.beyond_the_stars.nei.eye.planet.star_success"));
        if (recipe.itemOutputs.size() > items.size()) {
            // #tr gtneverreset.beyond_the_stars.nei.eye.planet.omitted_outputs
            // # +%s items not shown
            // # zh_CN 另有 %s 种物品未显示
            desc.add(
                translate(
                    "gtneverreset.beyond_the_stars.nei.eye.planet.omitted_outputs",
                    recipe.itemOutputs.size() - items.size()));
        }
        desc.add(translate("gtneverreset.beyond_the_stars.nei.eye.tier_parallel", recipe.tier));
        GTValues.RA.stdBuilder()
            .itemInputs(recipe.trigger.copy())
            .itemOutputs(items.toArray(new ItemStack[0]))
            .fluidInputs(fluidsIn.toArray(new FluidStack[0]))
            .fluidOutputs(fluidsOut.toArray(new FluidStack[0]))
            .duration((int) Math.min(Integer.MAX_VALUE, recipe.baseTicks))
            .eut(0)
            .fake()
            .ignoreCollision()
            .setNEIDesc(desc.toArray(new String[0]))
            .addTo(EyeRecipeMaps.EYE);
    }

    private static String displayName(EyeRecipe recipe) {
        if (!recipe.isPlanet() || !recipe.key.startsWith("planet:")) return recipe.name;
        if (recipe.rocketTier == 9) {
            // #tr gtneverreset.beyond_the_stars.nei.eye.planet.deep_dark
            // # The Deep Dark
            // # zh_CN 深暗之域
            return translate("gtneverreset.beyond_the_stars.nei.eye.planet.deep_dark");
        }
        // #tr gtneverreset.beyond_the_stars.nei.eye.planet.name
        // # Planet %s (R%s)
        // # zh_CN 行星 %s（R%s）
        return translate(
            "gtneverreset.beyond_the_stars.nei.eye.planet.name",
            recipe.key.substring("planet:".length()),
            recipe.rocketTier);
    }

    private static void add(EyeRecipe recipe) {
        BY_KEY.put(recipe.key, recipe);
        BY_TRIGGER.put(recipe.trigger.getItem(), recipe);
        for (EyeRecipe.FluidAmount fa : recipe.inputs) {
            INPUT_FLUIDS.add(fa.fluid);
        }
    }

    private static EyeRecipe.FluidAmount in(Fluid fluid, long amount) {
        return new EyeRecipe.FluidAmount(fluid, amount);
    }

    @SafeVarargs
    private static <T> List<T> list(T... items) {
        final List<T> out = new ArrayList<>();
        Collections.addAll(out, items);
        return out;
    }

    private static Fluid fluidOrNull(FluidStack stack) {
        return stack == null ? null : stack.getFluid();
    }

    private static Fluid fluidOf(FluidStack stack, String what) {
        if (stack == null || stack.getFluid() == null) {
            throw new IllegalStateException("the pack has no " + what);
        }
        return stack.getFluid();
    }

    static String fmt(long v) {
        return String.format(Locale.ROOT, "%,d", v);
    }

    /** 1.0B / 2.5M / 18,432: short enough for the NEI column. */
    static String compact(long v) {
        if (v >= BILLION) return String.format(Locale.ROOT, "%.1fB", v / 1e9);
        if (v >= 1_000_000L) return String.format(Locale.ROOT, "%.1fM", v / 1e6);
        return fmt(v);
    }

    private static String clip(String s, int max) {
        return s == null ? "?" : s.length() <= max ? s : s.substring(0, max - 1) + ".";
    }

    static String sci(long v) {
        return v < 1_000_000L ? fmt(v) : String.format(Locale.ROOT, "%.2e", (double) v);
    }
}
