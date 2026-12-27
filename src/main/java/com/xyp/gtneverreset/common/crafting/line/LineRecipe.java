package com.xyp.gtneverreset.common.crafting.line;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

import com.google.common.hash.Hasher;
import com.google.common.hash.Hashing;
import com.xyp.gtneverreset.api.mixinHelper.RecipeLookupVersion;
import com.xyp.gtneverreset.mixins.late.gregtech.RecipeMapLookupAccessor;

import goodgenerator.api.recipe.GoodGeneratorRecipeMaps;
import goodgenerator.items.GGMaterial;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeConstants;
import gtPlusPlus.xmod.gregtech.common.tileentities.machines.multi.production.chemplant.MTEChemicalPlant;

/** Only registered, executable recipes from explicitly supported maps can become steps. */
public record LineRecipe(String map, String id, int module, int moduleLevel, int minimumCore, GTRecipe source,
    GTRecipe registered, Object lookup, long revision) {

    public static final List<List<RecipeMap<?>>> GROUPS = LineMachines.GROUPS;
    private static final Map<String, Index> INDEX = new HashMap<>();

    public static synchronized void register(ItemStack controller, RecipeMap<?> map, int module, int level) {
        if (controller == null || controller.getItem() == null
            || map == null
            || map.unlocalizedName.length() > 160
            || map.unlocalizedName.matches(".*[;,@].*")
            || RecipeMap.ALL_RECIPE_MAPS.get(map.unlocalizedName) != map) {
            throw new IllegalArgumentException("Production lines require a registered controller and recipe map");
        }
        ItemStack sample = controller.copy();
        sample.stackSize = 1;
        LineMachines.add(module, level, sample::copy, map);
    }

    public static int group(String name) {
        if (name == null) return -1;
        if (LineWorkshop.crafting(name)) return 1;
        var rule = LineMachines.of(LineWorkshop.poolName(name));
        return rule == null ? -1 : rule.module;
    }

    public ItemStack machine() {
        if (LineWorkshop.crafting(map)) return LineWorkshop.table(map);
        var rule = LineMachines.of(LineWorkshop.poolName(map));
        ItemStack result = rule == null ? null : rule.machine.get();
        return result == null ? null : result.copy();
    }

    public String displayName() {
        return LineWorkshop.crafting(map) ? machine().getDisplayName()
            : StatCollector.translateToLocal(LineWorkshop.poolName(map));
    }

    public boolean generator() {
        return LineWorkshop.generator(map);
    }

    public Map<LineMaterial, Long> retained() {
        if (GoodGeneratorRecipeMaps.neutronActivatorRecipes.unlocalizedName.equals(map)) {
            var accelerator = new ItemStack(GregTechAPI.sBlockMachines, 1, MetaTileEntityIDs.NeutronAcceleratorIV.ID);
            return Map.of(LineMaterial.of(machine()), 1L, LineMaterial.of(accelerator), 1L);
        }
        return LinePurification.retained(this);
    }

    public static int moduleLevel(RecipeMap<?> pool) {
        var rule = pool == null ? null : LineMachines.of(pool.unlocalizedName);
        return rule == null ? 0 : rule.level;
    }

    public static int moduleLevel(GTRecipe recipe) {
        var category = recipe.getRecipeCategory();
        return category == null ? 1 : moduleLevel(category.recipeMap, recipe);
    }

    public static int moduleLevel(RecipeMap<?> pool, GTRecipe recipe) {
        if (pool == RecipeMaps.blastFurnaceRecipes && heat(recipe) > 5402) return 2;
        return moduleLevel(pool);
    }

    private static int heat(GTRecipe recipe) {
        return recipe.getMetadataOrDefault(GTRecipeConstants.COIL_HEAT, recipe.mSpecialValue);
    }

    public static boolean supported(GTRecipe recipe) {
        if (recipe == null) return false;
        var category = recipe.getRecipeCategory();
        return supported(category == null ? null : category.recipeMap, recipe);
    }

    public static boolean supported(RecipeMap<?> map, GTRecipe recipe) {
        // Visual assembly recipes are displays. Only the registered assembly line selected in LineWorkshop is
        // executable.
        if (map == RecipeMaps.assemblylineVisualRecipes) return false;
        if (recipe == null || recipe.mFakeRecipe
            || !recipe.mEnabled
            || recipe.mDuration < 0
            || recipe.mEUt < 0
            || recipe.mNeedsEmptyOutput
            || map != null && moduleLevel(map) == 0) return false;
        if (recipe.getMetadataOrDefault(GTRecipeConstants.EXPLODE, false)
            || recipe.getMetadataOrDefault(GTRecipeConstants.ON_FIRE, false)) return false;
        var unit = LinePurification.of(map);
        if (map == GoodGeneratorRecipeMaps.neutronActivatorRecipes) {
            // Only the naquadah solution stage has an equivalent accelerator setup in the matrix.
            return recipe.mFluidInputs.length == 1 && recipe.mInputs.length == 0
                && GGMaterial.naquadahAdamantiumSolution.getFluidOrGas(3000)
                    .isFluidStackIdentical(recipe.mFluidInputs[0])
                && recipe.mDuration > 0
                && recipe.mSpecialValue == 2_300_200;
        }
        if (unit != null && !unit.accepts(recipe)) return false;
        boolean consumes = false;
        for (ItemStack stack : recipe.mInputs) {
            if (stack == null) continue;
            if (stack.getItem() == null || stack.stackSize < 0 || stack.getItemDamage() == OreDictionary.WILDCARD_VALUE)
                return false;
            consumes |= stack.stackSize > 0;
        }
        for (FluidStack fluid : recipe.mFluidInputs) {
            if (fluid == null) continue;
            if (fluid.getFluid() == null || fluid.amount < 0) return false;
            consumes |= fluid.amount > 0;
        }
        for (ItemStack stack : recipe.mOutputs) if (stack != null && stack.getItem() == null) return false;
        for (FluidStack fluid : recipe.mFluidOutputs) if (fluid != null && fluid.getFluid() == null) return false;
        return consumes && (recipe.mOutputs.length > 0 || recipe.mFluidOutputs.length > 0);
    }

    public static synchronized LineRecipe resolve(String name, String id) {
        int module = group(name);
        if (module < 0 || id == null || id.length() != 64 || name.length() > 160) return null;
        if (LineWorkshop.handles(name)) return LineWorkshop.resolve(name, id);
        RecipeMap<?> pool = RecipeMap.ALL_RECIPE_MAPS.get(name);
        if (pool == null || pool == RecipeMaps.assemblylineVisualRecipes) return null;
        Index index = index(pool);
        GTRecipe recipe = index.recipes.get(id);
        if (!supported(pool, recipe) || !key(recipe).equals(id)) return null;
        return new LineRecipe(
            name,
            id,
            module,
            moduleLevel(pool, recipe),
            LineHardware.minimumCore(module),
            adjust(pool, recipe),
            recipe,
            index.lookup,
            index.revision);
    }

    private static Index index(RecipeMap<?> pool) {
        String name = pool.unlocalizedName;
        RecipeLookupVersion version = version(pool);
        Index index = INDEX.get(name);
        if (index == null || index.lookup != version.gtnr$getLookupIdentity()
            || index.revision != version.gtnr$getLookupRevision()) {
            Map<String, GTRecipe> result = new HashMap<>();
            for (GTRecipe candidate : pool.getAllRecipes()) {
                if (supported(pool, candidate)) result.putIfAbsent(key(candidate), candidate);
            }
            index = new Index(
                version.gtnr$getLookupIdentity(),
                version.gtnr$getLookupRevision(),
                result,
                new HashMap<>());
            INDEX.put(name, index);
        }
        return index;
    }

    static synchronized List<GTRecipe> producing(RecipeMap<?> pool, ItemStack[] items, FluidStack[] fluids) {
        Index index = index(pool);
        if (index.products.isEmpty()) {
            for (GTRecipe recipe : index.recipes.values()) {
                for (ItemStack item : recipe.mOutputs) if (item != null && item.getItem() != null) {
                    index.products.computeIfAbsent(
                        LineMaterial.of(item)
                            .inputKey(),
                        key -> new ArrayList<>())
                        .add(recipe);
                }
                for (FluidStack fluid : recipe.mFluidOutputs) if (fluid != null && fluid.getFluid() != null) {
                    index.products.computeIfAbsent(fluid.getFluid(), key -> new ArrayList<>())
                        .add(recipe);
                }
            }
        }
        for (ItemStack item : items) if (item != null && item.getItem() != null) return index.products.getOrDefault(
            LineMaterial.of(item)
                .inputKey(),
            List.of());
        for (FluidStack fluid : fluids) if (fluid != null && fluid.getFluid() != null)
            return index.products.getOrDefault(fluid.getFluid(), List.of());
        return List.of();
    }

    static GTRecipe adjust(RecipeMap<?> pool, GTRecipe recipe) {
        var unit = LinePurification.of(pool);
        if (unit != null) return unit.batch(recipe);
        if (pool == GoodGeneratorRecipeMaps.neutronActivatorRecipes) {
            GTRecipe activated = recipe.copy();
            // The native unit delegates power consumption to its accelerator (80% of rated voltage).
            activated.mEUt = Math.toIntExact(GTValues.V[VoltageIndex.IV] * 8 / 10);
            return activated;
        }
        boolean component = pool == GoodGeneratorRecipeMaps.componentAssemblyLineRecipes;
        if (!component && pool != RecipeMaps.plasmaForgeRecipes
            && pool != RecipeMaps.quantumForceTransformerRecipes
            && pool != RecipeMaps.chemicalPlantRecipes
            && recipe.mEUt > 0
            && recipe.mDuration > 0) return recipe;
        GTRecipe adjusted = recipe.copy();
        adjusted.mEUt = Math.max(1, recipe.mEUt);
        adjusted.mDuration = Math.max(1, recipe.mDuration);
        if (component) adjusted.mDuration = Math.max(1, recipe.mDuration / 16);
        if (pool == RecipeMaps.chemicalPlantRecipes) {
            for (ItemStack input : adjusted.mInputs) {
                if (input != null && MTEChemicalPlant.isCatalyst(input)) input.stackSize = 0;
            }
        }
        if (pool == RecipeMaps.plasmaForgeRecipes) {
            adjusted.mDuration = (int) Math.min(Integer.MAX_VALUE, 4L * adjusted.mDuration);
            adjusted.mOutputChances = new int[adjusted.mOutputs.length];
            Arrays.fill(adjusted.mOutputChances, 7500);
            for (FluidStack fluid : adjusted.mFluidOutputs)
                if (fluid != null) fluid.amount = (int) (fluid.amount * 3L / 4);
        } else if (pool == RecipeMaps.quantumForceTransformerRecipes) {
            int channels = adjusted.mFluidOutputs.length + adjusted.mOutputs.length;
            for (FluidStack fluid : adjusted.mFluidOutputs) if (fluid != null) fluid.amount /= channels;
        }
        return adjusted;
    }

    public static LineRecipe fromMachine(ItemStack machine, ItemStack[] items, FluidStack[] fluids, ItemStack[] outputs,
        FluidStack[] fluidOutputs) {
        return LineDetection.restore(machine, items, fluids, outputs, fluidOutputs);
    }

    public static LineRecipe detect(List<ItemStack> items, List<FluidStack> fluids, int core,
        List<MTEHatchInputBus> buses, World world) {
        return LineDetection.detect(items, fluids, core, buses, world);
    }

    public static LineRecipe craft(boolean extreme, ItemStack output, ItemStack[] ingredients) {
        return LineWorkshop.craft(extreme, output, ingredients);
    }

    public static LineRecipe smelt(ItemStack sample) {
        return LineWorkshop.smelt(sample);
    }

    public static LineRecipe assembly(GTRecipe display) {
        return display.mOutputs.length != 1 ? null
            : LineWorkshop.assemblyForOutput(display.mOutputs[0], display.mInputs, display);
    }

    public boolean current() {
        if (!registered.mEnabled) return false;
        if (LineWorkshop.handles(map)) return LineWorkshop.current(this);
        RecipeMap<?> pool = RecipeMap.ALL_RECIPE_MAPS.get(map);
        if (pool == null) return false;
        var version = version(pool);
        return lookup == version.gtnr$getLookupIdentity() && revision == version.gtnr$getLookupRevision();
    }

    private static RecipeLookupVersion version(RecipeMap<?> pool) {
        return (RecipeLookupVersion) (Object) ((RecipeMapLookupAccessor) pool.getBackend()).gtnr$getRecipeLookup();
    }

    public static String key(GTRecipe recipe) {
        Hasher hash = Hashing.sha256()
            .newHasher();
        hash.putInt(recipe.mEUt)
            .putInt(recipe.mDuration)
            .putBoolean(recipe.isNBTSensitive);
        // Preserve the original key of ordinary GTNR1 steps.
        if (recipe.mSpecialValue != 0 || heat(recipe) != 0) hash.putInt(recipe.mSpecialValue)
            .putInt(heat(recipe));
        hash.putInt(recipe.mInputs.length);
        for (int i = 0; i < recipe.mInputs.length; i++) item(hash, recipe.mInputs[i], recipe.getInputChance(i));
        hash.putInt(recipe.mOutputs.length);
        for (int i = 0; i < recipe.mOutputs.length; i++) item(hash, recipe.mOutputs[i], recipe.getOutputChance(i));
        hash.putInt(recipe.mFluidInputs.length);
        for (int i = 0; i < recipe.mFluidInputs.length; i++)
            fluid(hash, recipe.mFluidInputs[i], recipe.getFluidInputChance(i));
        hash.putInt(recipe.mFluidOutputs.length);
        for (int i = 0; i < recipe.mFluidOutputs.length; i++)
            fluid(hash, recipe.mFluidOutputs[i], recipe.getFluidOutputChance(i));
        return hash.hash()
            .toString();
    }

    private static void item(Hasher hash, ItemStack stack, int chance) {
        hash.putBoolean(stack != null);
        if (stack == null) return;
        part(
            hash,
            Item.itemRegistry.getNameForObject(stack.getItem()),
            stack.stackSize,
            chance,
            stack.getTagCompound());
        hash.putInt(stack.getItemDamage());
    }

    private static void fluid(Hasher hash, FluidStack stack, int chance) {
        hash.putBoolean(stack != null);
        if (stack != null) part(
            hash,
            stack.getFluid()
                .getName(),
            stack.amount,
            chance,
            stack.tag);
    }

    private static void part(Hasher hash, String name, int amount, int chance, NBTTagCompound tag) {
        hash.putInt(name.length())
            .putString(name, StandardCharsets.UTF_8)
            .putInt(amount)
            .putInt(chance);
        // NBT text omits byte array contents. Use the full binary tag for recipe identity.
        if (tag == null) {
            hash.putInt(0);
            return;
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (DataOutputStream output = new DataOutputStream(bytes)) {
            CompressedStreamTools.write(tag, output);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        hash.putInt(bytes.size())
            .putBytes(bytes.toByteArray());
    }

    private record Index(Object lookup, long revision, Map<String, GTRecipe> recipes,
        Map<Object, List<GTRecipe>> products) {}
}
