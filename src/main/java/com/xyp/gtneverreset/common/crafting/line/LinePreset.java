package com.xyp.gtneverreset.common.crafting.line;

import static gregtech.api.enums.OrePrefixes.dust;
import static gregtech.api.enums.OrePrefixes.ingotHot;
import static gregtech.api.recipe.RecipeMaps.autoclaveRecipes;
import static gregtech.api.recipe.RecipeMaps.blastFurnaceRecipes;
import static gregtech.api.recipe.RecipeMaps.centrifugeNonCellRecipes;
import static gregtech.api.recipe.RecipeMaps.electrolyzerNonCellRecipes;
import static gregtech.api.recipe.RecipeMaps.multiblockChemicalReactorRecipes;
import static gregtech.api.recipe.RecipeMaps.vacuumFreezerRecipes;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import net.minecraft.item.ItemStack;
import net.minecraft.util.StatCollector;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.GTNeverReset;
import com.xyp.gtneverreset.common.recipe.gtneverreset.PlatinumProcessingRecipes;

import goodgenerator.api.recipe.GoodGeneratorRecipeMaps;
import goodgenerator.items.GGMaterial;
import gregtech.api.enums.Materials;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gtnhlanth.common.register.BotWerkstoffMaterialPool;

/** A preset resolves to an ordinary editable line. Only the resolved steps are saved. */
public enum LinePreset {

    // #tr gtnr.line.preset.netherite
    // # Netherite
    // # zh_CN 下界合金线
    NETHERITE("gtnr.line.preset.netherite", PlatinumProcessingRecipes::netheritePlan),
    // #tr gtnr.line.preset.platinum
    // # Platinum group
    // # zh_CN 铂处理线
    PLATINUM("gtnr.line.preset.platinum", PlatinumProcessingRecipes::platinumPlan),
    // #tr gtnr.line.preset.water
    // # Water purification
    // # zh_CN 净化水线
    PURIFIED_WATER("gtnr.line.preset.water", LinePurification::preset),
    // #tr gtnr.line.preset.naquadah
    // # Naquadah
    // # zh_CN 硅岩线
    NAQUADAH("gtnr.line.preset.naquadah", LinePreset::naquadah),
    // #tr gtnr.line.preset.acid
    // # Prismatic acid
    // # zh_CN 海晶酸线
    PRISMATIC_ACID("gtnr.line.preset.acid", PlatinumProcessingRecipes::prismaticAcidPlan),
    // #tr gtnr.line.preset.titanium
    // # Titanium
    // # zh_CN 钛处理
    TITANIUM("gtnr.line.preset.titanium", LinePreset::titanium),
    // #tr gtnr.line.preset.tungsten
    // # Tungsten
    // # zh_CN 钨处理
    TUNGSTEN("gtnr.line.preset.tungsten", LinePreset::tungsten);

    private final String key;
    private final Supplier<LinePlan> factory;
    private LinePlan cached;

    LinePreset(String key, Supplier<LinePlan> factory) {
        this.key = key;
        this.factory = factory;
    }

    public String displayName() {
        return StatCollector.translateToLocal(key);
    }

    public LineMaterial product() {
        return switch (this) {
            case NETHERITE -> LineMaterial.of(Materials.Netherite.getIngots(1));
            case PLATINUM -> LineMaterial.of(Materials.Platinum.getDust(1));
            case PURIFIED_WATER -> LineMaterial.of(Materials.Grade8PurifiedWater.getFluid(1));
            case NAQUADAH -> LineMaterial.of(Materials.Naquadah.getIngots(1));
            case PRISMATIC_ACID -> LineMaterial.of(Materials.PrismaticAcid.getFluid(1));
            case TITANIUM -> LineMaterial.of(Materials.Titanium.getIngots(1));
            case TUNGSTEN -> LineMaterial.of(Materials.Tungsten.getIngots(1));
        };
    }

    public synchronized LinePlan plan() {
        if (cached != null && cached.steps.stream()
            .allMatch(
                step -> step.recipe()
                    .current()))
            return cached;
        try {
            cached = factory.get();
            if (cached != null && (!cached.executable() || !cached.outputs.containsKey(product())))
                throw new IllegalStateException("missing primary output");
        } catch (IllegalStateException | ArithmeticException invalid) {
            GTNeverReset.LOG.warn("cannot resolve line preset {}: {}", name(), invalid.getMessage());
            cached = null;
        }
        return cached;
    }

    private static LinePlan titanium() {
        var steps = new ArrayList<LinePlan.Step>();
        var hot = GTOreDictUnificator.get(ingotHot, Materials.Titanium, 1);
        var chloride = Materials.Titaniumtetrachloride.getFluid(1);
        add(steps, blastFurnaceRecipes, 1, Materials.Ilmenite.getDust(1), Materials.Rutile.getDust(1));
        add(steps, multiblockChemicalReactorRecipes, 1, Materials.Rutile.getDust(1), chloride);
        add(steps, blastFurnaceRecipes, 1, chloride, hot);
        add(steps, vacuumFreezerRecipes, 1, hot, Materials.Titanium.getIngots(1));
        add(
            steps,
            multiblockChemicalReactorRecipes,
            1,
            Materials.Magnesiumchloride.getDust(1),
            Materials.Magnesium.getDust(1));
        recoverSalt(steps);
        add(steps, electrolyzerNonCellRecipes, 3, Materials.CarbonMonoxide.getGas(1), Materials.Carbon.getDust(1));
        return LinePlan.of(steps);
    }

    private static LinePlan tungsten() {
        var steps = new ArrayList<LinePlan.Step>();
        var sodiumTungstate = BotWerkstoffMaterialPool.SodiumTungstate.getFluidOrGas(1);
        var acid = BotWerkstoffMaterialPool.TungsticAcid.get(dust);
        var oxide = BotWerkstoffMaterialPool.TungstenTrioxide.get(dust);
        var hot = GTOreDictUnificator.get(ingotHot, Materials.Tungsten, 1);
        add(steps, autoclaveRecipes, 2, Materials.Tungstate.getDust(1), sodiumTungstate);
        add(steps, multiblockChemicalReactorRecipes, 2, sodiumTungstate, Materials.Scheelite.getDust(1));
        add(steps, multiblockChemicalReactorRecipes, 2, Materials.Scheelite.getDust(1), acid);
        add(steps, blastFurnaceRecipes, 2, acid, oxide);
        add(steps, blastFurnaceRecipes, 1, oxide, hot);
        add(steps, vacuumFreezerRecipes, 2, hot, Materials.Tungsten.getIngots(1));
        recoverSalt(steps);
        add(steps, electrolyzerNonCellRecipes, 2, Materials.Water.getFluid(1), Materials.Hydrogen.getGas(1));
        add(
            steps,
            multiblockChemicalReactorRecipes,
            4,
            Materials.Hydrogen.getGas(1),
            Materials.HydrochloricAcid.getFluid(1),
            Materials.Chlorine.getGas(1),
            GTUtility.getIntegratedCircuit(1));
        add(steps, electrolyzerNonCellRecipes, 3, Materials.CarbonDioxide.getGas(1), Materials.Carbon.getDust(1));
        return LinePlan.of(steps);
    }

    private static void recoverSalt(List<LinePlan.Step> steps) {
        add(steps, electrolyzerNonCellRecipes, 4, Materials.Salt.getDust(1), Materials.Sodium.getDust(1));
    }

    private static LinePlan naquadah() {
        var steps = new ArrayList<LinePlan.Step>();
        var emulsion = GGMaterial.lowQualityNaquadahEmulsion.getFluidOrGas(1);
        var solution = GGMaterial.lowQualityNaquadahSolution.getFluidOrGas(1);
        var extract = GGMaterial.naquadahAdamantiumSolution.getFluidOrGas(1);
        var rich = GGMaterial.naquadahRichSolution.getFluidOrGas(1);
        var mineral = GGMaterial.naquadahine.get(dust);
        var hot = GTOreDictUnificator.get(ingotHot, Materials.Naquadah, 1);
        add(steps, blastFurnaceRecipes, 20, GGMaterial.naquadahEarth.get(dust), emulsion);
        add(steps, centrifugeNonCellRecipes, 4, emulsion, solution);
        add(steps, multiblockChemicalReactorRecipes, 1, solution, extract);
        add(steps, GoodGeneratorRecipeMaps.neutronActivatorRecipes, 10, extract, rich);
        add(steps, autoclaveRecipes, 4, rich, mineral);
        add(steps, blastFurnaceRecipes, 40, mineral, hot);
        add(steps, vacuumFreezerRecipes, 40, hot, Materials.Naquadah.getIngots(1));
        add(steps, electrolyzerNonCellRecipes, 40, Materials.CarbonDioxide.getGas(1), Materials.Carbon.getDust(1));
        return LinePlan.of(steps);
    }

    private static void add(List<LinePlan.Step> steps, RecipeMap<?> map, int runs, Object input, Object output,
        Object... additionalInputs) {
        LineRecipe selected = null;
        candidates: for (GTRecipe candidate : map.getAllRecipes()) {
            if (!contains(candidate.mInputs, candidate.mFluidInputs, input)
                || !contains(candidate.mOutputs, candidate.mFluidOutputs, output)
                || !LineRecipe.supported(map, candidate)) continue;
            for (Object part : additionalInputs)
                if (!contains(candidate.mInputs, candidate.mFluidInputs, part)) continue candidates;
            var found = LineRecipe.resolve(map.unlocalizedName, LineRecipe.key(candidate));
            if (found == null) continue;
            if (selected != null && !selected.id()
                .equals(found.id()))
                throw new IllegalStateException("ambiguous step " + (steps.size() + 1) + " in " + map.unlocalizedName);
            selected = found;
        }
        if (selected == null)
            throw new IllegalStateException("missing step " + (steps.size() + 1) + " in " + map.unlocalizedName);
        steps.add(new LinePlan.Step(selected, runs));
    }

    private static boolean contains(ItemStack[] items, FluidStack[] fluids, Object part) {
        if (part instanceof ItemStack wanted) {
            for (var item : items) if (item != null && GTUtility.areStacksEqual(item, wanted)) return true;
        } else if (part instanceof FluidStack wanted) {
            for (var fluid : fluids) if (fluid != null && wanted.isFluidEqual(fluid)) return true;
        }
        return false;
    }
}
