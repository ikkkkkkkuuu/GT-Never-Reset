package com.xyp.gtneverreset.common.crafting.line;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

import com.google.common.hash.Hasher;
import com.google.common.hash.Hashing;
import com.xyp.gtneverreset.api.mixinHelper.RecipeLookupVersion;
import com.xyp.gtneverreset.mixins.late.gregtech.RecipeMapLookupAccessor;

import gregtech.api.enums.GTValues;
import gregtech.api.enums.VoltageIndex;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipe;

/** Only registered, executable recipes from explicitly supported maps can become steps. */
public record LineRecipe(String map, String id, int module, GTRecipe source, Object lookup, long revision) {

    public static final List<List<RecipeMap<?>>> GROUPS = List.of(
        List.of(
            RecipeMaps.multiblockChemicalReactorRecipes,
            RecipeMaps.chemicalReactorRecipes,
            RecipeMaps.mixerRecipes,
            RecipeMaps.mixerNonCellRecipes),
        List.of(RecipeMaps.assemblerRecipes, RecipeMaps.packagerRecipes, RecipeMaps.unpackagerRecipes),
        List.of(RecipeMaps.crackingRecipes, RecipeMaps.distilleryRecipes, RecipeMaps.distillationTowerRecipes),
        List.of(RecipeMaps.alloySmelterRecipes, RecipeMaps.arcFurnaceRecipes, RecipeMaps.thermalCentrifugeRecipes),
        List.of(
            RecipeMaps.latheRecipes,
            RecipeMaps.laserEngraverRecipes,
            RecipeMaps.polarizerRecipes,
            RecipeMaps.compressorRecipes),
        List.of(
            RecipeMaps.fluidHeaterRecipes,
            RecipeMaps.fluidExtractionRecipes,
            RecipeMaps.fluidSolidifierRecipes,
            RecipeMaps.cannerRecipes),
        List.of(
            RecipeMaps.benderRecipes,
            RecipeMaps.hammerRecipes,
            RecipeMaps.wiremillRecipes,
            RecipeMaps.cutterRecipes,
            RecipeMaps.formingPressRecipes,
            RecipeMaps.extruderRecipes),
        List.of(
            RecipeMaps.centrifugeRecipes,
            RecipeMaps.centrifugeNonCellRecipes,
            RecipeMaps.electrolyzerRecipes,
            RecipeMaps.electrolyzerNonCellRecipes,
            RecipeMaps.electroMagneticSeparatorRecipes),
        List.of(
            RecipeMaps.vacuumFreezerRecipes,
            RecipeMaps.pyrolyseRecipes,
            RecipeMaps.autoclaveRecipes,
            RecipeMaps.chemicalDehydratorNonCellRecipes),
        List.of(RecipeMaps.circuitAssemblerRecipes),
        List.of(
            RecipeMaps.oreWasherRecipes,
            RecipeMaps.maceratorRecipes,
            RecipeMaps.sifterRecipes,
            RecipeMaps.chemicalBathRecipes,
            RecipeMaps.extractorRecipes));
    private static final Map<String, Index> INDEX = new HashMap<>();

    public static int group(String name) {
        for (int i = 0; i < GROUPS.size(); i++)
            for (RecipeMap<?> map : GROUPS.get(i)) if (map.unlocalizedName.equals(name)) return i;
        return -1;
    }

    /** Module I covers recipes up to IV; anything above needs module II. */
    public static int moduleLevel(GTRecipe recipe) {
        return recipe.mEUt > GTValues.V[VoltageIndex.IV] ? 2 : 1;
    }

    public static boolean supported(GTRecipe recipe) {
        if (recipe == null || recipe.mFakeRecipe
            || !recipe.mEnabled
            || recipe.mSpecialItems != null
            || recipe.mSpecialValue != 0
            || recipe.mEUt <= 0
            || recipe.mDuration <= 0
            || recipe.mNeedsEmptyOutput) return false;
        if (recipe.getMetadataStorage() != null && !recipe.getMetadataStorage()
            .getEntries()
            .isEmpty()) return false;
        boolean consumes = false;
        for (int i = 0; i < recipe.mInputs.length; i++) {
            ItemStack stack = recipe.mInputs[i];
            if (stack == null) continue;
            if (stack.stackSize < 0 || stack.getItemDamage() == OreDictionary.WILDCARD_VALUE
                || recipe.getInputChance(i) != 10000) return false;
            consumes |= stack.stackSize > 0;
        }
        for (int i = 0; i < recipe.mFluidInputs.length; i++) {
            FluidStack fluid = recipe.mFluidInputs[i];
            if (fluid == null) continue;
            if (fluid.amount <= 0 || recipe.getFluidInputChance(i) != 10000) return false;
            consumes = true;
        }
        return consumes;
    }

    public static synchronized LineRecipe resolve(String name, String id) {
        int module = group(name);
        if (module < 0 || id.length() != 64) return null;
        RecipeMap<?> pool = RecipeMap.ALL_RECIPE_MAPS.get(name);
        if (pool == null) return null;
        // The index is built after recipe registration and shared by all controllers.
        RecipeLookupVersion version = version(pool);
        Index index = INDEX.get(name);
        if (index == null || index.lookup != version.gtnr$getLookupIdentity()
            || index.revision != version.gtnr$getLookupRevision()) {
            Map<String, GTRecipe> result = new HashMap<>();
            for (GTRecipe candidate : pool.getAllRecipes()) {
                if (supported(candidate)) result.putIfAbsent(key(candidate), candidate);
            }
            index = new Index(version.gtnr$getLookupIdentity(), version.gtnr$getLookupRevision(), result);
            INDEX.put(name, index);
        }
        GTRecipe recipe = index.recipes.get(id);
        return supported(recipe) && key(recipe).equals(id)
            ? new LineRecipe(name, id, module, recipe, index.lookup, index.revision)
            : null;
    }

    public boolean current() {
        RecipeMap<?> pool = RecipeMap.ALL_RECIPE_MAPS.get(map);
        if (pool == null || !source.mEnabled) return false;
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

    private record Index(Object lookup, long revision, Map<String, GTRecipe> recipes) {}
}
