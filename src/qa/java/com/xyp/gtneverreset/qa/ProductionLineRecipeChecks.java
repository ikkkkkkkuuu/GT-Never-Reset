package com.xyp.gtneverreset.qa;

import java.util.ArrayList;
import java.util.Arrays;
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
import com.xyp.gtneverreset.common.crafting.line.LinePlan;
import com.xyp.gtneverreset.common.crafting.line.LineRecipe;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtnrlib.mod.ModList;

import bartworks.API.enums.CircuitImprint;
import bartworks.API.recipe.BartWorksRecipeMaps;
import bartworks.common.tileentities.multis.MTECircuitAssemblyLine;
import goodgenerator.api.recipe.GoodGeneratorRecipeMaps;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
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
