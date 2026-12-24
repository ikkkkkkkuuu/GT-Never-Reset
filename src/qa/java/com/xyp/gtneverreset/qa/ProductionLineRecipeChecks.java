package com.xyp.gtneverreset.qa;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;

import com.xyp.gtneverreset.common.crafting.line.LineHardware;
import com.xyp.gtneverreset.common.crafting.line.LineMaterial;
import com.xyp.gtneverreset.common.crafting.line.LinePlan;
import com.xyp.gtneverreset.common.crafting.line.LinePurification;
import com.xyp.gtneverreset.common.crafting.line.LineRecipe;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtnrlib.mod.ModList;

import bartworks.API.enums.CircuitImprint;
import bartworks.API.recipe.BartWorksRecipeMaps;
import bartworks.common.tileentities.multis.MTECircuitAssemblyLine;
import goodgenerator.api.recipe.GoodGeneratorRecipeMaps;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.metadata.PurificationPlantBaseChanceKey;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gregtech.api.util.GTUtility;

final class ProductionLineRecipeChecks {

    private ProductionLineRecipeChecks() {}

    static void run() {
        int accepted = 0;
        for (var modules : LineRecipe.GROUPS) for (var pool : modules) {
            var candidate = pool.getAllRecipes()
                .stream()
                .filter(r -> LineRecipe.supported(pool, r))
                .findFirst();
            if (candidate.isEmpty()) continue;
            var step = LineRecipe.resolve(pool.unlocalizedName, LineRecipe.key(candidate.get()));
            if (step == null || step.moduleLevel() < 1
                || !step.current()
                || step.source().mDuration <= 0
                || step.source().mEUt <= 0) throw new AssertionError("Cannot resolve " + pool.unlocalizedName);
            accepted++;
        }
        if (accepted < 42) throw new AssertionError("Only " + accepted + " populated recipe maps");
        if (LineRecipe.moduleLevel(RecipeMaps.molecularTransformerRecipes) != 2
            || LineRecipe.moduleLevel(RecipeMaps.fermentingRecipes) != 1
            || LineRecipe.moduleLevel(GoodGeneratorRecipeMaps.componentAssemblyLineRecipes) != 2)
            throw new AssertionError("special machine levels");

        var rock = detect(MetaTileEntityIDs.Controller_IndustrialRockBreaker, GTUtility.getIntegratedCircuit(3));
        check(rock, "rock breaker");
        check(
            LineRecipe.fromMachine(
                rock.machine(),
                new ItemStack[0],
                rock.source().mFluidInputs,
                rock.source().mOutputs,
                rock.source().mFluidOutputs),
            "rock breaker without a selector");
        if (rock.source().mOutputs[0].stackSize != 4096 || rock.minimumCore() != 3)
            throw new AssertionError("rock yield");
        var mass = detect(MetaTileEntityIDs.Industrial_MassFab);
        check(mass, "mass fabricator");
        if (mass.source().mFluidOutputs[0].amount != 1000 || !mass.generator()) throw new AssertionError("UU output");
        var furnace = net.minecraft.item.crafting.FurnaceRecipes.smelting()
            .getSmeltingList()
            .keySet()
            .stream()
            .map(LineRecipe::smelt)
            .filter(Objects::nonNull)
            .findFirst()
            .orElseThrow();
        check(furnace, "smelting");

        var assembly = RecipeAssemblyLine.sAssemblylineRecipes.stream()
            .filter(
                r -> r.mOutput != null && AssemblyLineUtils.findALRecipeByOutput(r.mOutput)
                    .size() == 1)
            .findFirst()
            .orElseThrow();
        var stick = ItemList.Tool_DataStick.get(1);
        if (!AssemblyLineUtils.setAssemblyLineRecipeOnDataStick(stick, assembly))
            throw new AssertionError("assembly stick");
        var fromStick = detect(MetaTileEntityIDs.ASSEMBLING_LINE_CONTROLLER, stick);
        check(fromStick, "assembly stick");
        if (LineRecipe.resolve(RecipeMaps.assemblylineVisualRecipes.unlocalizedName, fromStick.id()) != null
            || LineRecipe.resolve(fromStick.map() + ".99:0", fromStick.id()) != null)
            throw new AssertionError("invalid assembly selector");
        if (detect(MetaTileEntityIDs.ASSEMBLING_LINE_CONTROLLER) != null) throw new AssertionError("missing stick");
        verifyAssemblyOptions();
        verifyCraftingOptions();
        verifyMode(1, RecipeMaps.compressorRecipes);
        verifyMode(4, RecipeMaps.fermentingRecipes);
        verifyCircuitImprint();
        verifyWaterUnits();

        var standard = net.minecraft.item.crafting.CraftingManager.getInstance()
            .getRecipeList()
            .stream()
            .filter(recipe -> recipe instanceof net.minecraft.item.crafting.ShapedRecipes)
            .map(recipe -> LineRecipe.craft(false, recipe.getRecipeOutput(), null))
            .filter(Objects::nonNull)
            .findFirst()
            .orElseThrow();
        check(standard, "crafting table");
        if (ModList.Avaritia.isModLoaded()) {
            var extreme = fox.spiteful.avaritia.crafting.ExtremeCraftingManager.getInstance()
                .getRecipeList()
                .stream()
                .map(recipe -> LineRecipe.craft(true, recipe.getRecipeOutput(), null))
                .filter(Objects::nonNull)
                .findFirst()
                .orElseThrow();
            check(extreme, "extreme crafting table");
            verifyCodes(extreme, "extreme crafting");
            if (extreme.moduleLevel() != 2) throw new AssertionError("extreme crafting level");
        }
        var component = first(GoodGeneratorRecipeMaps.componentAssemblyLineRecipes);
        if (component != null && component.source().mDuration != Math.max(1, component.registered().mDuration / 16))
            throw new AssertionError("assembly time");
        var plasma = first(RecipeMaps.plasmaForgeRecipes);
        if (plasma != null && plasma.source().mFluidOutputs.length > 0
            && plasma.source().mFluidOutputs[0].amount != plasma.registered().mFluidOutputs[0].amount * 3L / 4)
            throw new AssertionError("plasma yield");
        if (LineRecipe.fromMachine(
            rock.machine(),
            rock.source().mInputs,
            rock.source().mFluidInputs,
            new ItemStack[] { new ItemStack(Items.diamond) },
            rock.source().mFluidOutputs) != null) throw new AssertionError("unregistered output");
        System.out.println("production line checked " + accepted + " nonempty GT maps plus workshop recipes");
    }

    private static void verifyWaterUnits() {
        var pools = List.of(
            RecipeMaps.purificationClarifierRecipes,
            RecipeMaps.purificationOzonationRecipes,
            RecipeMaps.purificationFlocculationRecipes,
            RecipeMaps.purificationPhAdjustmentRecipes,
            RecipeMaps.purificationPlasmaHeatingRecipes,
            RecipeMaps.purificationUVTreatmentRecipes,
            RecipeMaps.purificationDegasifierRecipes,
            RecipeMaps.purificationParticleExtractionRecipes);
        var plan = LinePlan.EMPTY;
        int[] cycles = { 10, 5, 1, 2, 1, 10, 10, 15 };
        int[] parallel = { 10, 12, 43, 19, 34, 3, 2, 1 };
        for (int i = 0; i < pools.size(); i++) {
            var pool = pools.get(i);
            var raw = pool.getAllRecipes()
                .stream()
                .filter(r -> !r.mFakeRecipe && r.mEnabled)
                .max(
                    Comparator
                        .comparingDouble(r -> r.getMetadataOrDefault(PurificationPlantBaseChanceKey.INSTANCE, 0F)))
                .orElseThrow();
            for (var recipe : pool.getAllRecipes()) if (recipe.mFakeRecipe && LineRecipe.supported(pool, recipe))
                throw new AssertionError("display-only water recipe");
            var step = LineRecipe.resolve(pool.unlocalizedName, LineRecipe.key(raw));
            check(step, "water unit " + (i + 1));
            if (step.moduleLevel() != 2 || step.module() != 5
                || step.source().mEUt != raw.mEUt * parallel[i]
                || step.source().mDuration != raw.mDuration * cycles[i]
                || raw.mFluidInputs[0].amount != 1000
                || raw.mFluidOutputs[0].amount != 900) throw new AssertionError("water unit scaling " + (i + 1));
            var tools = LinePurification.retained(step);
            if (tools.size() != (i == 5 ? 9 : i == 7 ? 6 : 0) || tools.values()
                .stream()
                .mapToLong(Long::longValue)
                .sum() != (i == 5 ? 9 : i == 7 ? 18 : 0))
                throw new AssertionError("water unit reusable supplies " + (i + 1));
            plan = plan.append(step);
        }
        if (plan == null || !plan.executable()
            || plan.peak != 38_277_120L
            || plan.inputs.getOrDefault(LineMaterial.of(Materials.Water.getFluid(1)), 0L) != 100_000L
            || plan.inputs.getOrDefault(LineMaterial.of(Materials.Ozone.getGas(1)), 0L) != 5_120_000L
            || plan.inputs.getOrDefault(LineMaterial.of(Materials.PolyAluminiumChloride.getFluid(1)), 0L) != 900_000L
            || plan.inputs.getOrDefault(LineMaterial.of(Materials.SodiumHydroxide.getDust(1)), 0L) != 250L
            || plan.inputs.getOrDefault(LineMaterial.of(Materials.HydrochloricAcid.getFluid(1)), 0L) != 2_500L
            || plan.inputs.getOrDefault(LineMaterial.of(Materials.Helium.getPlasma(1)), 0L) != 400L
            || plan.inputs.getOrDefault(LineMaterial.of(Materials.SuperCoolant.getFluid(1)), 0L) != 18_000L
            || plan.inputs.getOrDefault(LineMaterial.of(Materials.Infinity.getMolten(1)), 0L) != 90_720L
            || plan.outputs.getOrDefault(LineMaterial.of(Materials.Grade8PurifiedWater.getFluid(1)), 0L) != 13_500L
            || plan.outputs.getOrDefault(LineMaterial.of(Materials.FlocculationWasteLiquid.getFluid(1)), 0L) != 900_000L
            || plan.outputs.getOrDefault(LineMaterial.of(Materials.StableBaryonicMatter.getFluid(1)), 0L) != 37_500L
            || plan.outputs.getOrDefault(LineMaterial.of(ItemList.Quark_Creation_Catalyst_Unaligned.get(1)), 0L) != 30L)
            throw new AssertionError("water batch " + (plan == null ? "missing" : plan.inputs + " -> " + plan.outputs));
        for (String code : List.of(plan.exportCode(), plan.exportBoxCode())) {
            var restored = LinePlan.importCode(code, LineHardware.withCapacity(2));
            if (restored == null || !restored.inputs.equals(plan.inputs) || !restored.outputs.equals(plan.outputs))
                throw new AssertionError("water batch round trip " + (code.startsWith("GTNR1") ? "GTNR1" : "legacy"));
        }
    }

    private static void verifyCircuitImprint() {
        var pool = BartWorksRecipeMaps.circuitAssemblyLineRecipes;
        if (pool.getAllRecipes()
            .isEmpty()) return;
        for (var r : pool.getAllRecipes()) {
            if (!LineRecipe.supported(pool, r) || r.mOutputs.length != 1) continue;
            var imprint = CircuitImprint.IMPRINT_LOOKUPS_BY_UNLOCALISED_NAMES.get(r.mOutputs[0].getUnlocalizedName());
            if (imprint == null) continue;
            var machine = new ItemStack(GregTechAPI.sBlockMachines, 1, MetaTileEntityIDs.CircuitAssemblyLine.ID);
            var inputs = new ArrayList<ItemStack>();
            inputs.add(machine);
            for (ItemStack part : r.mInputs) if (part != null) inputs.add(part);
            var tag = new NBTTagCompound();
            tag.setInteger(MTECircuitAssemblyLine.IMPRINT_ID_KEY, imprint.id);
            machine.setTagCompound(tag);
            var fluids = Arrays.asList(r.mFluidInputs);
            var modern = LineRecipe.detect(inputs, fluids, 3, List.of(), null);
            if (modern == null || !modern.id()
                .equals(LineRecipe.key(r))) continue;
            tag.removeTag(MTECircuitAssemblyLine.IMPRINT_ID_KEY);
            tag.setTag("Type", r.mOutputs[0].writeToNBT(new NBTTagCompound()));
            var legacy = LineRecipe.detect(inputs, fluids, 3, List.of(), null);
            if (legacy == null || !modern.id()
                .equals(legacy.id())) throw new AssertionError("legacy imprint");
            machine.setTagCompound(null);
            if (LineRecipe.detect(inputs, fluids, 3, List.of(), null) != null)
                throw new AssertionError("missing imprint");
            return;
        }
        throw new AssertionError("no circuit imprint");
    }

    private static void verifyMode(int mode, RecipeMap<?> pool) {
        for (var recipe : pool.getAllRecipes()) {
            if (!LineRecipe.supported(pool, recipe)) continue;
            var inputs = new ArrayList<ItemStack>();
            inputs.add(GTNRItemList.UniversalJointFactory.get(1));
            inputs.add(GTUtility.getIntegratedCircuit(mode));
            for (var stack : recipe.mInputs) if (stack != null) inputs.add(stack);
            LineRecipe step = LineRecipe.detect(inputs, Arrays.asList(recipe.mFluidInputs), 3, List.of(), null);
            if (step == null) continue;
            if (!pool.unlocalizedName.equals(step.map()) || !LineRecipe.key(recipe)
                .equals(step.id())) continue;
            check(step, "industrial mode " + mode);
            return;
        }
        throw new AssertionError("industrial mode " + mode);
    }

    private static void verifyAssemblyOptions() {
        for (var line : RecipeAssemblyLine.sAssemblylineRecipes) {
            if (line.mOreDictAlt == null || line.mOutput == null
                || line.mInputs.length == 0
                || AssemblyLineUtils.findALRecipeByOutput(line.mOutput)
                    .size() != 1)
                continue;
            for (int lane = 0; lane < Math.min(line.mInputs.length, line.mOreDictAlt.length); lane++) {
                if (line.mOreDictAlt[lane] == null) continue;
                for (var alternate : line.mOreDictAlt[lane]) {
                    if (alternate == null || alternate.stackSize <= 0
                        || alternate.getItemDamage() == OreDictionary.WILDCARD_VALUE
                        || GTUtility.areStacksEqual(alternate, line.mInputs[lane], true)) continue;
                    var selected = line.mInputs.clone();
                    selected[lane] = alternate;
                    var step = LineRecipe.fromMachine(
                        ItemList.Machine_Multi_Assemblyline.get(1),
                        selected,
                        line.mFluidInputs,
                        new ItemStack[] { line.mOutput },
                        new FluidStack[0]);
                    if (step == null) continue;
                    if (!ItemStack.areItemStacksEqual(step.source().mInputs[lane], alternate))
                        throw new AssertionError("lost assembly alternative");
                    check(step, "assembly option");
                    verifyCodes(step, "assembly option");
                    return;
                }
            }
        }
        throw new AssertionError("no assembly alternative");
    }

    private static void verifyCraftingOptions() {
        var oak = new ItemStack(Blocks.planks);
        var spruce = new ItemStack(Blocks.planks, 1, 1);
        var output = new ItemStack(Items.name_tag, 2).setStackDisplayName("Production line QA");
        var recipe = new ShapedOreRecipe(
            output,
            "ABC",
            'A',
            oak,
            'B',
            oak,
            'C',
            new ItemStack(Blocks.log, 1, OreDictionary.WILDCARD_VALUE));
        recipe.getInput()[0] = new ArrayList<>(List.of(oak, spruce));
        var registry = CraftingManager.getInstance()
            .getRecipeList();
        registry.add(recipe);
        try {
            var step = LineRecipe
                .craft(false, output, new ItemStack[] { oak, spruce, new ItemStack(Blocks.log, 1, 2) });
            check(step, "mixed crafting alternatives");
            if (!step.source().mInputs[0].isItemEqual(spruce) || step.source().mInputs[2].getItemDamage() != 2)
                throw new AssertionError("lost crafting alternatives");
            verifyCodes(step, "mixed crafting alternatives");
            if (LineRecipe.craft(false, output, new ItemStack[] { spruce, spruce, new ItemStack(Blocks.log) }) != null
                || LineRecipe.resolve(step.map() + "x", step.id()) != null)
                throw new AssertionError("invalid crafting selector");
        } finally {
            registry.remove(recipe);
        }
    }

    private static void verifyCodes(LineRecipe recipe, String label) {
        var plan = LinePlan.EMPTY.append(recipe);
        for (String code : List.of(plan.exportCode(), plan.exportBoxCode())) {
            var restored = LinePlan.importCode(code, LineHardware.withCapacity(2));
            if (restored == null || !restored.steps.get(0)
                .recipe()
                .id()
                .equals(recipe.id()))
                throw new AssertionError("lost " + label + " in " + (code.startsWith("GTNR1") ? "GTNR1" : "legacy"));
        }
    }

    private static LineRecipe first(RecipeMap<?> pool) {
        return pool.getAllRecipes()
            .stream()
            .filter(recipe -> LineRecipe.supported(pool, recipe))
            .map(recipe -> LineRecipe.resolve(pool.unlocalizedName, LineRecipe.key(recipe)))
            .findFirst()
            .orElse(null);
    }

    private static LineRecipe detect(MetaTileEntityIDs machine, ItemStack... inputs) {
        var items = new java.util.ArrayList<>(List.of(inputs));
        items.add(new ItemStack(GregTechAPI.sBlockMachines, 1, machine.ID));
        return LineRecipe.detect(items, List.of(), 3, List.of(), null);
    }

    private static void check(LineRecipe step, String label) {
        if (step == null || !step.current()
            || step.machine() == null
            || LineRecipe.resolve(step.map(), step.id()) == null
            || LineRecipe.resolve(step.map(), "0".repeat(64)) != null) throw new AssertionError(label);
    }
}
