package com.xyp.gtneverreset.common.crafting.line;

import static gregtech.api.util.GTRecipeBuilder.INGOTS;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.Map;

import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;

import bartworks.system.material.WerkstoffLoader;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.metadata.PurificationPlantBaseChanceKey;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.common.tileentities.machines.multi.purification.MTEPurificationPlant;
import gregtech.common.tileentities.machines.multi.purification.MTEPurificationUnitBaryonicPerfection;
import gregtech.common.tileentities.machines.multi.purification.MTEPurificationUnitClarifier;
import gregtech.common.tileentities.machines.multi.purification.MTEPurificationUnitFlocculation;
import gregtech.common.tileentities.machines.multi.purification.MTEPurificationUnitPhAdjustment;
import gregtech.common.tileentities.machines.multi.purification.MTEPurificationUnitPlasmaHeater;
import gregtech.common.tileentities.machines.multi.purification.MTEPurificationUnitUVTreatment;
import gregtech.common.tileentities.machines.multi.purification.PurifiedWaterHelpers;

/** Fixed production batches for the eight GT water units. Scale only water and EU/t with a unit's parallel setting. */
public enum LinePurification {

    CLARIFIER(RecipeMaps.purificationClarifierRecipes, 10, 10),
    OZONE(RecipeMaps.purificationOzonationRecipes, 5, 12),
    FLOCCULATION(RecipeMaps.purificationFlocculationRecipes, 1, 43),
    PH(RecipeMaps.purificationPhAdjustmentRecipes, 2, 19),
    HEAT(RecipeMaps.purificationPlasmaHeatingRecipes, 1, 34),
    UV(RecipeMaps.purificationUVTreatmentRecipes, 10, 3),
    DEGASSER(RecipeMaps.purificationDegasifierRecipes, 10, 2),
    BARYON(RecipeMaps.purificationParticleExtractionRecipes, 15, 1);

    private static final Map<RecipeMap<?>, LinePurification> UNITS = new IdentityHashMap<>();
    private static final ItemList[] QUARKS = { ItemList.Quark_Creation_Catalyst_Up,
        ItemList.Quark_Creation_Catalyst_Down, ItemList.Quark_Creation_Catalyst_Bottom,
        ItemList.Quark_Creation_Catalyst_Top, ItemList.Quark_Creation_Catalyst_Strange,
        ItemList.Quark_Creation_Catalyst_Charm };

    static {
        for (var unit : values()) UNITS.put(unit.pool, unit);
    }

    private final RecipeMap<?> pool;
    private final int cycles;
    private final int parallel;

    LinePurification(RecipeMap<?> pool, int cycles, int parallel) {
        this.pool = pool;
        this.cycles = cycles;
        this.parallel = parallel;
    }

    static LinePurification of(RecipeMap<?> pool) {
        return UNITS.get(pool);
    }

    static LinePlan preset() {
        var steps = new ArrayList<LinePlan.Step>(8);
        for (var unit : values()) {
            // The real (often hidden) recipe supplies water, power and time. NEI examples are never executable.
            var candidate = unit.pool.getAllRecipes()
                .stream()
                .filter(recipe -> LineRecipe.supported(unit.pool, recipe))
                .max(Comparator.comparingDouble(LinePurification::baseChance))
                .orElse(null);
            if (candidate == null || unit == OZONE && baseChance(candidate) != 80) return null;
            var step = LineRecipe.resolve(unit.pool.unlocalizedName, LineRecipe.key(candidate));
            if (step == null) return null;
            steps.add(new LinePlan.Step(step, 1));
        }
        return LinePlan.compile(steps);
    }

    /** Reusable fixtures for one batch, in addition to net material consumption. */
    public static Map<LineMaterial, Long> retained(LineRecipe recipe) {
        long count;
        if (UV.pool.unlocalizedName.equals(recipe.map())) count = 1L;
        else if (BARYON.pool.unlocalizedName.equals(recipe.map())) count = 3L;
        else return Map.of();
        Map<LineMaterial, Long> result = new LinkedHashMap<>();
        for (var stack : recipe.source().mInputs) result.put(LineMaterial.of(stack), count);
        return result;
    }

    private static float baseChance(GTRecipe recipe) {
        return recipe.getMetadataOrDefault(PurificationPlantBaseChanceKey.INSTANCE, -1.0f);
    }

    boolean accepts(GTRecipe recipe) {
        if (recipe.mFluidInputs.length != (this == OZONE ? 2 : 1)
            || recipe.mFluidOutputs.length != (this == BARYON ? 2 : 1)
            || recipe.mInputs.length != (this == CLARIFIER ? 1 : 0)
            || recipe.mDuration != MTEPurificationPlant.CYCLE_TIME_TICKS
            || recipe.mEUt <= 0
            || recipe.mEUt > Integer.MAX_VALUE / parallel) return false;
        var water = this == CLARIFIER ? Materials.Water : PurifiedWaterHelpers.getPurifiedWaterTier(ordinal());
        var clean = PurifiedWaterHelpers.getPurifiedWaterTier(ordinal() + 1);
        if (!water.getFluid(1000)
            .isFluidStackIdentical(recipe.mFluidInputs[0])
            || !clean.getFluid(900)
                .isFluidStackIdentical(recipe.mFluidOutputs[0]))
            return false;
        float chance = baseChance(recipe);
        return switch (this) {
            case CLARIFIER -> chance == 70
                && ItemList.ActivatedCarbonFilterMesh.isStackEqual(recipe.mInputs[0], false, true);
            case OZONE -> chance >= 20 && chance <= 80
                && chance % 20 == 0
                && Materials.Ozone.getGas(128_000L << ((int) chance / 20 - 1))
                    .isFluidStackIdentical(recipe.mFluidInputs[1]);
            case FLOCCULATION -> chance == 10;
            case UV -> chance == 0 && MTEPurificationUnitUVTreatment.LENS_ITEMS.size() == 9
                && MTEPurificationUnitUVTreatment.LENS_ITEMS.stream()
                    .allMatch(stack -> stack != null && stack.getItem() != null);
            case BARYON -> chance == 0 && Materials.StableBaryonicMatter.getFluid(500)
                .isFluidStackIdentical(recipe.mFluidOutputs[1])
                && Arrays.stream(QUARKS)
                    .allMatch(ItemList::hasBeenSet);
            default -> chance == 0;
        };
    }

    GTRecipe batch(GTRecipe registered) {
        GTRecipe result = registered.copy();
        result.mDuration *= cycles;
        result.mEUt *= parallel;
        int successful = switch (this) {
            case CLARIFIER, OZONE -> Math.round(cycles * baseChance(registered) / 100);
            case UV -> Math.round(
                cycles * MTEPurificationUnitUVTreatment.LENS_ITEMS.size()
                    * MTEPurificationUnitUVTreatment.SUCCESS_PER_LENS
                    / 100);
            default -> cycles;
        };
        // A full cycle gives one roll per item, even for several simultaneous water loads.
        for (var item : result.mOutputs) if (item != null) item.stackSize *= successful;
        var water = result.mFluidInputs[0];
        water.amount *= cycles * parallel;
        for (var fluid : result.mFluidOutputs) fluid.amount *= successful * parallel;
        switch (this) {
            case CLARIFIER -> result.mInputs[0].stackSize = Math
                .round(cycles * MTEPurificationUnitClarifier.FILTER_DAMAGE_RATE / 100);
            case OZONE -> result.mFluidInputs[1].amount *= cycles;
            case FLOCCULATION -> {
                int levels = (int) Math
                    .ceil((100 - baseChance(registered)) / MTEPurificationUnitFlocculation.SUCCESS_PER_LEVEL);
                long chemical = levels * MTEPurificationUnitFlocculation.INPUT_CHEMICAL_PER_LEVEL;
                result.mFluidInputs = new FluidStack[] { water, Materials.PolyAluminiumChloride.getFluid(chemical) };
                result.mFluidOutputs = new FluidStack[] { result.mFluidOutputs[0],
                    Materials.FlocculationWasteLiquid.getFluid(chemical) };
            }
            case PH -> {
                // One acidic and one alkaline cycle, budgeting the full +/-2.50 pH starting deviation.
                int dust = Math.round(2.5f / MTEPurificationUnitPhAdjustment.PH_PER_ALKALINE_DUST);
                long acid = 10L * Math.round(-2.5f / MTEPurificationUnitPhAdjustment.PH_PER_10_ACID_LITER);
                result.mInputs = new ItemStack[] {
                    GTUtility.copyAmountUnsafe(dust, MTEPurificationUnitPhAdjustment.ALKALINE_MATERIAL.getDust(1)) };
                result.mFluidInputs = new FluidStack[] { water,
                    MTEPurificationUnitPhAdjustment.ACIDIC_MATERIAL.getFluid(acid) };
            }
            case HEAT -> {
                long passes = (long) Math.ceil(100D / MTEPurificationUnitPlasmaHeater.SUCCESS_PER_CYCLE);
                long heat = passes * MTEPurificationUnitPlasmaHeater.HEATING_POINT;
                result.mFluidInputs = new FluidStack[] { water,
                    Materials.Helium.getPlasma(heat / MTEPurificationUnitPlasmaHeater.PLASMA_TEMP_PER_LITER),
                    Materials.SuperCoolant.getFluid(heat / -MTEPurificationUnitPlasmaHeater.COOLANT_TEMP_PER_LITER) };
            }
            case UV -> result.mInputs = MTEPurificationUnitUVTreatment.LENS_ITEMS.stream()
                .map(lens -> GTUtility.copyAmountUnsafe(0, lens))
                .toArray(ItemStack[]::new);
            case DEGASSER -> {
                // Eight low-bit combinations once each and two bypass cycles. UV superconductor gives no yield bonus.
                result.mFluidInputs = new FluidStack[] { water, Materials.SuperCoolant.getFluid(10_000),
                    Materials.Helium.getGas(10_000), WerkstoffLoader.Neon.getFluidOrGas(7_500),
                    WerkstoffLoader.Krypton.getFluidOrGas(5_000), WerkstoffLoader.Xenon.getFluidOrGas(2_500),
                    Materials.SuperconductorUVBase.getMolten(4L * 10 * INGOTS),
                    Materials.Neutronium.getMolten(4L * 32 * INGOTS) };
            }
            case BARYON -> {
                // All 15 unordered pairs occur once. Testing a covering sequence takes three insertions per kind.
                // Only the matched pair is lost. The rest is reused and still has to be present at startup.
                result.mInputs = Arrays.stream(QUARKS)
                    .map(type -> type.get(5))
                    .toArray(ItemStack[]::new);
                long infinity = (1L + 2 + 4) * INGOTS * QUARKS.length * cycles;
                result.mFluidInputs = new FluidStack[] { water, Materials.Infinity.getMolten(infinity) };
                result.mFluidOutputs[1].amount += Math
                    .toIntExact(cycles * MTEPurificationUnitBaryonicPerfection.BARYONIC_MATTER_OUTPUT);
            }
        }
        return result;
    }
}
