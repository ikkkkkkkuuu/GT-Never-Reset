package com.xyp.gtneverreset.common.crafting.line;

import java.math.BigInteger;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.FurnaceRecipes;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.oredict.ShapelessOreRecipe;

import com.xyp.gtnrlib.mod.ModList;

import gregtech.api.GregTechAPI;
import gregtech.api.enums.Materials;
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.enums.TierEU;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gregtech.api.util.GTUtility;

/** Recipes whose authoritative source is not a normal GT recipe map. */
final class LineWorkshop {

    static final String CRAFT = "gtneverreset.crafting";
    static final String EXTREME = "gtneverreset.extreme";
    private static final String FURNACE = RecipeMaps.furnaceRecipes.unlocalizedName;
    private static final String ASSEMBLY = RecipeMaps.assemblylineVisualRecipes.unlocalizedName;
    private static final String ROCK = RecipeMaps.multiblockRockBreakerRecipes.unlocalizedName;
    private static final String MASS = RecipeMaps.multiblockMassFabricatorRecipes.unlocalizedName;
    private static final Map<String, Catalog> CATALOGS = new HashMap<>();
    private static final Map<String, List<RecipeAssemblyLine>> ASSEMBLY_BY_OUTPUT = new HashMap<>();
    private static int assemblySize = -1;

    private LineWorkshop() {}

    static String poolName(String name) {
        int separator = name.indexOf('@');
        return separator < 0 ? name : name.substring(0, separator);
    }

    static boolean crafting(String name) {
        return name.startsWith(CRAFT + "@") || name.startsWith(EXTREME + "@");
    }

    static boolean handles(String name) {
        return name.indexOf('@') >= 0;
    }

    static boolean generator(String name) {
        return name.startsWith(ROCK + "@") || name.startsWith(MASS + "@");
    }

    static ItemStack table(String name) {
        return name.startsWith(EXTREME + "@") ? Extreme.table()
            : new ItemStack(GregTechAPI.sBlockMachines, 1, MetaTileEntityIDs.LargeMolecularAssembler.ID);
    }

    static boolean extremeTable(ItemStack stack) {
        return ModList.Avaritia.isModLoaded() && Extreme.table()
            .isItemEqual(stack);
    }

    private static String selector(String pool, ItemStack result) {
        return pool + "@" + Item.itemRegistry.getNameForObject(result.getItem()) + "@" + result.getItemDamage();
    }

    private static GTRecipe recipe(ItemStack[] inputs, FluidStack[] fluids, ItemStack output, int ticks, long eut) {
        // The ordinary GT constructor unifies stacks in place. Preserve exact crafting and assembly ingredients.
        GTRecipe result = new GTRecipe(
            false,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            null,
            Math.max(1, ticks),
            Math.max(1, Math.toIntExact(eut)),
            0);
        result.mInputs = inputs;
        result.mFluidInputs = fluids;
        result.mOutputs = output == null ? new ItemStack[0] : new ItemStack[] { output.copy() };
        return result;
    }

    private static LineRecipe step(String name, GTRecipe recipe, int level, int core, Object registry, int size) {
        int module = LineRecipe.group(name);
        if (module < 0 || name.length() > 160) return null;
        return new LineRecipe(
            name,
            LineRecipe.key(recipe),
            module,
            level,
            Math.max(core, LineHardware.minimumCore(module)),
            recipe,
            recipe,
            registry,
            size);
    }

    static LineRecipe rock(int circuit, int core) {
        if (circuit < 1 || circuit > 3 || core < 1 || core > 3) return null;
        var block = switch (circuit) {
            case 1 -> Blocks.cobblestone;
            case 2 -> Blocks.stone;
            default -> Blocks.obsidian;
        };
        var recipe = recipe(
            new ItemStack[] { GTUtility.getIntegratedCircuit(circuit) },
            new FluidStack[0],
            new ItemStack(block, 1 << (4 * core)),
            20,
            30);
        recipe.mInputs[0].stackSize = 0;
        return step(ROCK + "@" + core + circuit, recipe, 1, core, null, 0);
    }

    static LineRecipe mass() {
        var uu = Materials.UUMatter.getFluid(1000);
        if (uu == null) return null;
        var recipe = recipe(new ItemStack[0], new FluidStack[0], null, 20, TierEU.RECIPE_UEV);
        recipe.mFluidOutputs = new FluidStack[] { uu };
        return step(MASS + "@uu", recipe, 2, 3, null, 0);
    }

    static LineRecipe smelt(ItemStack sample) {
        if (sample == null || sample.getItem() == null
            || sample.getItemDamage() < 0
            || sample.getItemDamage() >= OreDictionary.WILDCARD_VALUE) return null;
        ItemStack input = new ItemStack(sample.getItem(), 1, sample.getItemDamage());
        var furnace = FurnaceRecipes.smelting();
        ItemStack output = furnace.getSmeltingResult(input);
        if (output == null || output.stackSize <= 0) return null;
        return step(
            selector(FURNACE, input),
            recipe(new ItemStack[] { input }, new FluidStack[0], output, 100, 30),
            1,
            1,
            furnace.getSmeltingList(),
            furnace.getSmeltingList()
                .size());
    }

    static LineRecipe assembly(RecipeAssemblyLine origin, ItemStack[] samples) {
        if (origin == null || origin.mOutput == null
            || origin.mOutput.getItem() == null
            || origin.mInputs == null
            || origin.mEUt < 0
            || origin.mDuration < 0) return null;
        ItemStack[] selected = new ItemStack[origin.mInputs.length];
        StringBuilder choices = new StringBuilder();
        for (int lane = 0; lane < selected.length; lane++) {
            ItemStack[] alternatives = origin.mOreDictAlt == null || lane >= origin.mOreDictAlt.length ? null
                : origin.mOreDictAlt[lane];
            int pick = -1;
            if (alternatives != null && alternatives.length > 0) {
                // Box exports keep lane order. An input bus may instead contain a stick and only a few samples.
                if (samples.length == selected.length) pick = findAlternative(alternatives, samples[lane]);
                for (ItemStack sample : samples) {
                    if (pick >= 0) break;
                    pick = findAlternative(alternatives, sample);
                }
            }
            var value = pick < 0 ? origin.mInputs[lane] : alternatives[pick];
            if (value == null || value.getItem() == null || value.stackSize < 0) return null;
            selected[lane] = value.copy();
            if (pick >= 0 && !ItemStack.areItemStacksEqual(value, origin.mInputs[lane])) choices.append('.')
                .append(lane)
                .append(':')
                .append(pick);
        }
        return assemblyStep(selector(ASSEMBLY, origin.mOutput) + choices, origin, selected);
    }

    private static int findAlternative(ItemStack[] variants, ItemStack sample) {
        if (sample == null || sample.getItem() == null) return -1;
        for (int i = 0; i < variants.length; i++) {
            if (variants[i] != null && GTUtility.areStacksEqual(sample, variants[i], true)) return i;
        }
        return -1;
    }

    private static LineRecipe assemblyStep(String name, RecipeAssemblyLine origin, ItemStack[] selected) {
        var fluids = origin.mFluidInputs == null ? new FluidStack[0] : origin.mFluidInputs;
        var source = recipe(selected, fluids, origin.mOutput, origin.mDuration, origin.mEUt);
        if (!LineRecipe.supported(null, source)) return null;
        return step(
            name,
            source,
            1,
            3,
            RecipeAssemblyLine.sAssemblylineRecipes,
            RecipeAssemblyLine.sAssemblylineRecipes.size());
    }

    static LineRecipe assemblyForOutput(ItemStack target, ItemStack[] samples, GTRecipe display) {
        LineRecipe found = null;
        for (var source : AssemblyLineUtils.findALRecipeByOutput(target)) {
            if (display != null && (display.mEUt != source.mEUt || display.mDuration != source.mDuration)) continue;
            LineRecipe step = assembly(source, samples);
            if (step == null || display == null && !LineDetection.sameItems(step.source().mInputs, samples)) continue;
            if (found != null && !found.id()
                .equals(step.id())) return null;
            found = step;
        }
        return found;
    }

    private static List<IRecipe> recipes(String pool) {
        if (CRAFT.equals(pool)) return CraftingManager.getInstance()
            .getRecipeList();
        if (EXTREME.equals(pool) && ModList.Avaritia.isModLoaded()) return Extreme.recipes();
        return List.of();
    }

    private static synchronized List<IRecipe> candidates(String pool, String selector) {
        List<IRecipe> list = recipes(pool);
        Catalog catalog = CATALOGS.get(pool);
        if (catalog == null || catalog.recipes != list || catalog.size != list.size()) {
            Map<String, List<IRecipe>> byOutput = new HashMap<>();
            for (IRecipe entry : list) {
                if (entry == null) continue;
                ItemStack output = entry.getRecipeOutput();
                if (output == null || output.getItem() == null || output.stackSize <= 0) continue;
                byOutput.computeIfAbsent(selector(pool, output), key -> new ArrayList<>())
                    .add(entry);
            }
            catalog = new Catalog(list, list.size(), byOutput);
            CATALOGS.put(pool, catalog);
        }
        return catalog.byOutput.getOrDefault(selector, List.of());
    }

    static LineRecipe craft(boolean extreme, ItemStack target, ItemStack[] ingredients) {
        if (target == null || target.getItem() == null) return null;
        return craft(selector(extreme ? EXTREME : CRAFT, target), null, target, ingredients);
    }

    private static LineRecipe craft(String name, String id, ItemStack target, ItemStack[] ingredients) {
        String pool = poolName(name);
        boolean extreme = EXTREME.equals(pool);
        int suffix = name.lastIndexOf('@');
        boolean withSelection = suffix > name.indexOf('@', pool.length() + 1);
        String base = withSelection ? name.substring(0, suffix) : name;
        BigInteger choices = BigInteger.ZERO;
        if (withSelection) {
            try {
                choices = new BigInteger(name.substring(suffix + 1), 36);
            } catch (NumberFormatException invalid) {
                return null;
            }
            if (choices.signum() <= 0) return null;
        }
        LineRecipe found = null;
        for (IRecipe entry : candidates(pool, base)) {
            ItemStack product = entry.getRecipeOutput();
            if (product == null || product.getItem() == null
                || !base.equals(selector(pool, product))
                || target != null && !GTUtility.areStacksEqual(target, product)) continue;
            Object[] slots = ingredients(entry, extreme);
            if (slots == null || slots.length > (extreme ? 81 : 9)) continue;
            var chosen = LineCraftingIngredients.select(slots, ingredients, choices);
            if (chosen == null) continue;
            var source = recipe(
                chosen.items(),
                new FluidStack[0],
                product,
                extreme ? 1200 : 100,
                extreme ? TierEU.RECIPE_UV : 120);
            var list = recipes(pool);
            var step = step(base + chosen.selection(), source, extreme ? 2 : 1, 1, list, list.size());
            if (step == null) continue;
            if (id != null) {
                if (id.equals(step.id()) && name.equals(step.map())) return step;
                continue;
            }
            if (found != null && !found.id()
                .equals(step.id())) return null;
            found = step;
        }
        return found;
    }

    private static Object[] ingredients(IRecipe recipe, boolean extreme) {
        if (recipe instanceof ShapedRecipes shaped) return shaped.recipeItems;
        if (recipe instanceof ShapelessRecipes shapeless) return shapeless.recipeItems.toArray();
        if (recipe instanceof ShapedOreRecipe ore) return ore.getInput();
        if (recipe instanceof ShapelessOreRecipe ore) return ore.getInput()
            .toArray();
        return extreme ? Extreme.inputs(recipe) : null;
    }

    static LineRecipe resolve(String name, String id) {
        String pool = poolName(name);
        if (crafting(name)) return craft(name, id, null, null);
        String[] parts = name.split("@", -1);
        LineRecipe step;
        if (parts.length == 2 && MASS.equals(pool) && "uu".equals(parts[1])) {
            step = mass();
        } else if (parts.length == 2 && ROCK.equals(pool) && parts[1].length() == 2) {
            step = rock(parts[1].charAt(1) - '0', parts[1].charAt(0) - '0');
        } else if (parts.length == 3 && (FURNACE.equals(pool) || ASSEMBLY.equals(pool))) {
            if (!Item.itemRegistry.containsKey(parts[1])) return null;
            Item item = (Item) Item.itemRegistry.getObject(parts[1]);
            if (item == null) return null;
            try {
                String[] options = parts[2].split("\\.", -1);
                int damage = Integer.parseInt(options[0]);
                if (damage < 0 || damage >= OreDictionary.WILDCARD_VALUE) return null;
                ItemStack sample = new ItemStack(item, 1, damage);
                if (FURNACE.equals(pool)) {
                    step = smelt(sample);
                } else {
                    return resolveAssembly(name, id, sample, options);
                }
            } catch (NumberFormatException ignored) {
                return null;
            }
        } else return null;
        return step != null && id.equals(step.id()) && name.equals(step.map()) ? step : null;
    }

    private static LineRecipe resolveAssembly(String name, String id, ItemStack output, String[] choices) {
        if (assemblySize != RecipeAssemblyLine.sAssemblylineRecipes.size()) {
            ASSEMBLY_BY_OUTPUT.clear();
            for (var line : RecipeAssemblyLine.sAssemblylineRecipes) {
                if (line == null || line.mOutput == null || line.mOutput.getItem() == null) continue;
                ASSEMBLY_BY_OUTPUT.computeIfAbsent(selector(ASSEMBLY, line.mOutput), key -> new ArrayList<>())
                    .add(line);
            }
            assemblySize = RecipeAssemblyLine.sAssemblylineRecipes.size();
        }
        String key = selector(ASSEMBLY, output);
        for (var line : ASSEMBLY_BY_OUTPUT.getOrDefault(key, List.of())) {
            if (line.mInputs == null || line.mEUt < 0 || line.mDuration < 0 || !line.mOutput.isItemEqual(output))
                continue;
            ItemStack[] selected = Arrays.copyOf(line.mInputs, line.mInputs.length);
            boolean valid = true;
            int previous = -1;
            StringBuilder canonical = new StringBuilder(key);
            for (int i = 1; i < choices.length; i++) {
                String[] pair = choices[i].split(":", -1);
                if (pair.length != 2) return null;
                int lane = Integer.parseInt(pair[0]), index = Integer.parseInt(pair[1]);
                if (lane <= previous || lane >= selected.length
                    || line.mOreDictAlt == null
                    || lane >= line.mOreDictAlt.length
                    || line.mOreDictAlt[lane] == null
                    || index < 0
                    || index >= line.mOreDictAlt[lane].length
                    || line.mOreDictAlt[lane][index] == null) {
                    valid = false;
                    break;
                }
                selected[lane] = line.mOreDictAlt[lane][index].copy();
                canonical.append('.')
                    .append(lane)
                    .append(':')
                    .append(index);
                previous = lane;
            }
            if (!valid || !name.contentEquals(canonical)
                || Arrays.stream(selected)
                    .anyMatch(Objects::isNull))
                continue;
            var step = assemblyStep(name, line, selected);
            if (step != null && id.equals(step.id())) return step;
        }
        return null;
    }

    static boolean current(LineRecipe step) {
        if (generator(step.map())) return true;
        String pool = poolName(step.map());
        if (ASSEMBLY.equals(pool)) return step.lookup() == RecipeAssemblyLine.sAssemblylineRecipes
            && step.revision() == RecipeAssemblyLine.sAssemblylineRecipes.size();
        if (FURNACE.equals(pool)) {
            var smelting = FurnaceRecipes.smelting()
                .getSmeltingList();
            return step.lookup() == smelting && step.revision() == smelting.size();
        }
        var registry = recipes(pool);
        return step.lookup() == registry && step.revision() == registry.size();
    }

    private record Catalog(List<IRecipe> recipes, int size, Map<String, List<IRecipe>> byOutput) {}

    private static final class Extreme {

        private static ItemStack table() {
            return new ItemStack(fox.spiteful.avaritia.blocks.LudicrousBlocks.dire_crafting);
        }

        private static List<IRecipe> recipes() {
            return fox.spiteful.avaritia.crafting.ExtremeCraftingManager.getInstance()
                .getRecipeList();
        }

        private static Object[] inputs(IRecipe recipe) {
            if (recipe instanceof fox.spiteful.avaritia.crafting.ExtremeShapedRecipe shaped) return shaped.recipeItems;
            if (recipe instanceof fox.spiteful.avaritia.crafting.ExtremeShapedOreRecipe shaped)
                return shaped.getInput();
            if (recipe instanceof fox.spiteful.avaritia.crafting.ExtremeShapelessRecipe shapeless)
                return shapeless.recipeItems.toArray();
            return null;
        }
    }
}
