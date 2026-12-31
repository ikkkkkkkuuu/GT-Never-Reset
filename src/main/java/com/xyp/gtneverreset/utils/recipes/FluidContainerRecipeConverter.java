package com.xyp.gtneverreset.utils.recipes;

import static gregtech.api.util.GTRecipeConstants.SKIP_CELL_RECIPE_GENERATION;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.GTNeverReset;

import gregtech.api.enums.ItemList;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMetadataKey;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.GTRecipe_WithAlt;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;

public final class FluidContainerRecipeConverter {

    private static final int NO_CIRCUIT = -1;
    private static final int MULTIPLE_CIRCUITS = -2;

    private static final Comparator<StackKey> STACK_KEY_ORDER = Comparator
        .comparingInt((StackKey key) -> key.type instanceof Fluid ? 1 : 0)
        .thenComparingInt(key -> key.type instanceof Fluid fluid ? fluid.getID() : Item.getIdFromItem((Item) key.type))
        .thenComparingInt(StackKey::damage)
        .thenComparingInt(StackKey::amount)
        .thenComparing(key -> key.tag == null ? "" : key.tag.toString());

    private static final Comparator<InputKey> INPUT_KEY_ORDER = Comparator.comparing(InputKey::stack, STACK_KEY_ORDER)
        .thenComparingInt(InputKey::chance)
        .thenComparingInt(InputKey::oreDictId);

    private static final Comparator<OutputKey> OUTPUT_KEY_ORDER = Comparator
        .comparing(OutputKey::stack, STACK_KEY_ORDER)
        .thenComparingInt(OutputKey::chance);

    public static void convertRecipes(RecipeMap<?> source, RecipeMap<?> target, int itemInputs, int itemOutputs,
        int fluidInputs, int fluidOutputs) {
        convertRecipes(source, target, null, itemInputs, itemOutputs, fluidInputs, fluidOutputs);
    }

    public static void convertRecipes(RecipeMap<?> source, RecipeMap<?> target, RecipeMap<?> reference, int itemInputs,
        int itemOutputs, int fluidInputs, int fluidOutputs) {
        Map<ReferenceKey, Set<Integer>> referenceCircuits = indexReferenceCircuits(reference);
        Map<ReactionKey, Candidate> selected = new LinkedHashMap<>();
        int duplicates = 0;
        for (GTRecipe recipe : source.getAllRecipes()) {
            if (!recipe.mEnabled || recipe.mFakeRecipe
                || recipe.getMetadataOrDefault(SKIP_CELL_RECIPE_GENERATION, false)
                || !hasBalancedContainers(recipe)) continue;
            ConvertedSide inputs = convertSide(recipe, true);
            ConvertedSide outputs = convertSide(recipe, false);
            if (inputs == null || outputs == null
                || inputs.items.size() > itemInputs
                || outputs.items.size() > itemOutputs
                || inputs.fluids.size() > fluidInputs
                || outputs.fluids.size() > fluidOutputs) continue;
            GTRecipe_WithAlt adapted = buildConvertedRecipe(recipe, inputs, outputs);
            if (adapted == null) continue;
            boolean hadContainers = inputs.convertedContainers || outputs.convertedContainers;
            Candidate candidate = Candidate.of(adapted, hadContainers, referenceCircuits);
            Candidate existing = selected.get(candidate.reactionKey);
            if (existing == null) {
                selected.put(candidate.reactionKey, candidate);
            } else {
                duplicates++;
                if (isBetterCandidate(candidate, existing)) selected.put(candidate.reactionKey, candidate);
            }
        }
        Set<IOKey> circuitedIOs = new HashSet<>();
        for (Candidate candidate : selected.values()) {
            if (candidate.circuit >= 0 && (candidate.circuit < 10 || candidate.matchesReference)) {
                circuitedIOs.add(candidate.reactionKey.io);
            }
        }
        int converted = 0;
        for (Candidate candidate : selected.values()) {
            if (candidate.hadContainers && candidate.circuit == NO_CIRCUIT
                && circuitedIOs.contains(candidate.reactionKey.io)) {
                duplicates++;
                continue;
            }
            candidate.recipe.setRecipeCategory(target.getDefaultRecipeCategory());
            target.add(candidate.recipe);
            converted++;
        }
        GTNeverReset.LOG.info(
            "loaded {} direct-fluid recipes for {} (skipped {} duplicates)",
            converted,
            target.unlocalizedName,
            duplicates);
    }

    private static ConvertedSide convertSide(GTRecipe recipe, boolean input) {
        ConvertedSide side = new ConvertedSide();
        ItemStack[] items = input ? recipe.mInputs : recipe.mOutputs;
        GTRecipe_WithAlt alternatives = recipe instanceof GTRecipe_WithAlt alt ? alt : null;
        for (int index = 0; index < items.length; index++) {
            ItemStack item = items[index];
            if (item == null) {
                if (input && hasUnresolvedAlternative(alternatives, index)) return null;
                continue;
            }
            // A zero-sized stack is a catalyst, including a fluid container used as a catalyst.
            int chance = input ? recipe.getInputChance(index) : recipe.getOutputChance(index);
            FluidStack fluid = item.stackSize > 0 ? GTUtility.getFluidForFilledItem(item, true) : null;
            if (fluid != null) {
                long amount = (long) fluid.amount * item.stackSize;
                if (amount > Integer.MAX_VALUE) return null;
                fluid = fluid.copy();
                fluid.amount = (int) amount;
                FluidStack[] choices = null;
                if (input && alternatives != null
                    && alternatives.mOreDictAlt != null
                    && index < alternatives.mOreDictAlt.length
                    && alternatives.mOreDictAlt[index] != null) {
                    List<FluidStack> fluidChoices = new ArrayList<>();
                    for (ItemStack choice : alternatives.mOreDictAlt[index]) {
                        if (choice == null) continue;
                        FluidStack alternativeFluid = GTUtility.getFluidForFilledItem(choice, true);
                        if (alternativeFluid == null || choice.stackSize <= 0) return null;
                        long alternativeAmount = (long) alternativeFluid.amount * choice.stackSize;
                        if (alternativeAmount > Integer.MAX_VALUE) return null;
                        alternativeFluid = alternativeFluid.copy();
                        alternativeFluid.amount = (int) alternativeAmount;
                        fluidChoices.add(alternativeFluid);
                    }
                    if (fluidChoices.isEmpty()) return null;
                    if (fluidChoices.size() > 1 || !fluidChoices.get(0)
                        .isFluidEqual(fluid) || fluidChoices.get(0).amount != fluid.amount) {
                        choices = fluidChoices.toArray(new FluidStack[0]);
                    }
                }
                if (!side.addFluid(fluid, chance, choices)) return null;
                side.convertedContainers = true;
            } else if (item.stackSize <= 0 || !isEmptyContainer(item)) {
                side.items.add(item.copy());
                side.itemChances.add(chance);
                side.itemAlternatives.add(
                    input && alternatives != null
                        && alternatives.mOreDictAlt != null
                        && index < alternatives.mOreDictAlt.length ? copyItems(alternatives.mOreDictAlt[index]) : null);
                side.oreDictIds.add(
                    input && alternatives != null
                        && alternatives.mOreDictIds != null
                        && index < alternatives.mOreDictIds.length ? alternatives.mOreDictIds[index] : -1);
            } else {
                side.convertedContainers = true;
            }
        }
        FluidStack[] fluids = input ? recipe.mFluidInputs : recipe.mFluidOutputs;
        for (int index = 0; index < fluids.length; index++) {
            if (fluids[index] == null) continue;
            FluidStack[] choices = input && recipe.mAltFluidInputs != null && index < recipe.mAltFluidInputs.length
                ? copyFluids(recipe.mAltFluidInputs[index])
                : null;
            if (!side.addFluid(
                fluids[index].copy(),
                input ? recipe.getFluidInputChance(index) : recipe.getFluidOutputChance(index),
                choices)) return null;
        }
        return side;
    }

    private static boolean hasUnresolvedAlternative(GTRecipe_WithAlt alternatives, int index) {
        if (alternatives == null) return false;
        if (alternatives.mOreDictIds != null && index < alternatives.mOreDictIds.length
            && alternatives.mOreDictIds[index] >= 0) return true;
        return alternatives.mOreDictAlt != null && index < alternatives.mOreDictAlt.length
            && alternatives.mOreDictAlt[index] != null;
    }

    private static Map<ReferenceKey, Set<Integer>> indexReferenceCircuits(RecipeMap<?> reference) {
        if (reference == null) return Collections.emptyMap();
        Map<ReferenceKey, Set<Integer>> indexed = new HashMap<>();
        for (GTRecipe recipe : reference.getAllRecipes()) {
            if (recipe == null || !recipe.mEnabled || recipe.mFakeRecipe) continue;
            ExtractedInputs extracted = extractInputs(recipe, false);
            ReferenceKey key = new ReferenceKey(
                extracted.items,
                extracted.fluids,
                extractItemOutputs(recipe),
                extractFluidOutputs(recipe),
                recipe.mDuration,
                recipe.mEUt);
            indexed.computeIfAbsent(key, ignored -> new HashSet<>())
                .add(extracted.circuit);
        }
        return indexed;
    }

    private static boolean isBetterCandidate(Candidate candidate, Candidate current) {
        int tierDiff = Integer.compare(circuitTier(candidate.circuit), circuitTier(current.circuit));
        if (tierDiff != 0) return tierDiff < 0;
        if (candidate.matchesReference != current.matchesReference) return candidate.matchesReference;
        if (candidate.hadContainers != current.hadContainers) return !candidate.hadContainers;
        return candidate.circuit < current.circuit;
    }

    private static int circuitTier(int circuit) {
        if (circuit >= 0 && circuit < 10) return 0;
        if (circuit == NO_CIRCUIT) return 1;
        if (circuit >= 10) return 2;
        return 3;
    }

    private static GTRecipe_WithAlt buildConvertedRecipe(GTRecipe original, ConvertedSide inputs,
        ConvertedSide outputs) {
        GTRecipeBuilder builder = RecipeConversion.copyProperties(original)
            .itemInputsUnified(inputs.items.toArray(new ItemStack[0]))
            .forceOreDictInput()
            .inputChances(toIntArray(inputs.itemChances))
            .itemOutputs(outputs.items.toArray(new ItemStack[0]))
            .outputChances(toIntArray(outputs.itemChances))
            .fluidInputs(inputs.fluids.toArray(new FluidStack[0]))
            .fluidInputChances(toIntArray(inputs.fluidChances))
            .fluidOutputs(outputs.fluids.toArray(new FluidStack[0]))
            .fluidOutputChances(toIntArray(outputs.fluidChances));
        GTRecipe_WithAlt adapted = builder.buildWithAlt()
            .orElse(null);
        if (adapted == null) return null;
        adapted.mOreDictAlt = inputs.itemAlternatives.toArray(new ItemStack[0][]);
        adapted.mOreDictIds = toIntArray(inputs.oreDictIds);
        adapted.mAltFluidInputs = inputs.fluidAlternatives.toArray(new FluidStack[0][]);
        adapted.owners = original.owners == null ? null : new ArrayList<>(original.owners);
        return adapted;
    }

    private static boolean hasBalancedContainers(GTRecipe recipe) {
        long[] balance = new long[4];
        boolean[] hasFilledContainer = new boolean[4];
        ItemStack emptyCell = ItemList.Cell_Empty.get(1);
        for (int side = 0; side < 2; side++) {
            for (ItemStack item : side == 0 ? recipe.mInputs : recipe.mOutputs) {
                if (item == null || item.stackSize <= 0) continue;
                // IC2 registers this legacy cell without a fluid; preserve GT++'s exclusion.
                if (item.getItem() == emptyCell.getItem() && item.getItemDamage() == 8) return false;
                int index = emptyContainerIndex(item);
                if (index < 0 && GTUtility.getFluidForFilledItem(item, true) != null) {
                    ItemStack container = GTUtility.getContainerForFilledItem(item, true);
                    if (container == null || (index = emptyContainerIndex(container)) < 0) return false;
                    hasFilledContainer[index] = true;
                }
                if (index >= 0) balance[index] += side == 0 ? item.stackSize : -item.stackSize;
            }
        }
        for (int index = 0; index < balance.length; index++) {
            if (balance[index] != 0) return false;
        }
        // Empty containers with no filled counterpart are ingredients, not fluid packaging.
        for (ItemStack item : recipe.mInputs) {
            if (item == null || item.stackSize <= 0) continue;
            int index = emptyContainerIndex(item);
            if (index >= 0 && !hasFilledContainer[index]) return false;
        }
        return true;
    }

    private static boolean isEmptyContainer(ItemStack item) {
        return emptyContainerIndex(item) >= 0;
    }

    private static int emptyContainerIndex(ItemStack item) {
        if (GTUtility.areStacksEqual(item, ItemList.Cell_Empty.get(1), true)) return 0;
        if (item.getItemDamage() != 0) return -1;
        if (item.getItem() == Items.bucket) return 1;
        if (item.getItem() == Items.glass_bottle) return 2;
        if (item.getItem() == Items.bowl) return 3;
        return -1;
    }

    private static int[] toIntArray(List<Integer> values) {
        int[] result = new int[values.size()];
        for (int index = 0; index < result.length; index++) result[index] = values.get(index);
        return result;
    }

    private static ItemStack[] copyItems(ItemStack[] items) {
        if (items == null) return null;
        ItemStack[] copy = new ItemStack[items.length];
        for (int index = 0; index < items.length; index++) {
            if (items[index] != null) copy[index] = items[index].copy();
        }
        return copy;
    }

    private static FluidStack[] copyFluids(FluidStack[] fluids) {
        if (fluids == null) return null;
        FluidStack[] copy = new FluidStack[fluids.length];
        for (int index = 0; index < fluids.length; index++) {
            if (fluids[index] != null) copy[index] = fluids[index].copy();
        }
        return copy;
    }

    private static ExtractedInputs extractInputs(GTRecipe recipe, boolean includeAlternatives) {
        GTRecipe_WithAlt alternatives = recipe instanceof GTRecipe_WithAlt alt ? alt : null;
        int circuitSlot = -1;
        int circuit = NO_CIRCUIT;
        int circuitCount = 0;
        for (int i = 0; i < recipe.mInputs.length; i++) {
            ItemStack stack = recipe.mInputs[i];
            if (stack == null || !GTUtility.isAnyIntegratedCircuit(stack)) continue;
            if (recipe.getInputChance(i) != 10000) continue;
            if (alternatives != null && alternatives.mOreDictAlt != null
                && i < alternatives.mOreDictAlt.length
                && alternatives.mOreDictAlt[i] != null) continue;
            if (alternatives != null && alternatives.mOreDictIds != null
                && i < alternatives.mOreDictIds.length
                && alternatives.mOreDictIds[i] >= 0) continue;
            circuitCount++;
            circuitSlot = i;
            circuit = stack.getItemDamage();
        }
        if (circuitCount > 1) {
            circuitSlot = -1;
            circuit = MULTIPLE_CIRCUITS;
        }
        List<InputKey> items = new ArrayList<>();
        Set<ItemIdentity> itemIdentities = new HashSet<>();
        boolean independentItems = true;
        for (int i = 0; i < recipe.mInputs.length; i++) {
            if (i == circuitSlot) continue;
            ItemStack stack = recipe.mInputs[i];
            if (stack == null) continue;
            StackKey primary = StackKey.of(stack);
            List<StackKey> choices = null;
            int oreDictId = -1;
            if (includeAlternatives && alternatives != null) {
                if (alternatives.mOreDictAlt != null && i < alternatives.mOreDictAlt.length
                    && alternatives.mOreDictAlt[i] != null) {
                    choices = new ArrayList<>();
                    for (ItemStack alt : alternatives.mOreDictAlt[i]) {
                        if (alt != null) choices.add(StackKey.of(alt));
                    }
                }
                if (alternatives.mOreDictIds != null && i < alternatives.mOreDictIds.length) {
                    oreDictId = alternatives.mOreDictIds[i];
                }
            }
            int chance = recipe.getInputChance(i);
            items.add(new InputKey(primary, choices, chance, oreDictId));
            if (choices != null || oreDictId >= 0
                || chance != 10000
                || primary.amount <= 0
                || !itemIdentities
                    .add(new ItemIdentity(stack.getItem(), stack.getItemDamage(), stack.getTagCompound()))) {
                independentItems = false;
            }
        }
        if (independentItems) items.sort(INPUT_KEY_ORDER);

        List<InputKey> fluids = new ArrayList<>();
        Set<Integer> fluidIds = new HashSet<>();
        boolean independentFluids = true;
        for (int i = 0; i < recipe.mFluidInputs.length; i++) {
            FluidStack fluid = recipe.mFluidInputs[i];
            if (fluid == null) continue;
            StackKey primary = StackKey.of(fluid);
            List<StackKey> choices = null;
            if (includeAlternatives && recipe.mAltFluidInputs != null
                && i < recipe.mAltFluidInputs.length
                && recipe.mAltFluidInputs[i] != null) {
                choices = new ArrayList<>();
                for (FluidStack alt : recipe.mAltFluidInputs[i]) {
                    if (alt != null) choices.add(StackKey.of(alt));
                }
            }
            int chance = recipe.getFluidInputChance(i);
            fluids.add(new InputKey(primary, choices, chance, -1));
            if (choices != null || chance != 10000 || primary.amount <= 0 || !fluidIds.add(fluid.getFluidID()))
                independentFluids = false;
        }
        // Cells can change the order of direct inputs. Only distinct, unconditional fluids commute.
        if (independentFluids) fluids.sort(INPUT_KEY_ORDER);
        return new ExtractedInputs(circuit, items, fluids);
    }

    private static List<OutputKey> extractItemOutputs(GTRecipe recipe) {
        List<OutputKey> outputs = new ArrayList<>();
        for (int i = 0; i < recipe.mOutputs.length; i++) {
            if (recipe.mOutputs[i] == null) continue;
            outputs.add(new OutputKey(StackKey.of(recipe.mOutputs[i]), recipe.getOutputChance(i)));
        }
        outputs.sort(OUTPUT_KEY_ORDER);
        return outputs;
    }

    private static List<OutputKey> extractFluidOutputs(GTRecipe recipe) {
        List<OutputKey> outputs = new ArrayList<>();
        for (int i = 0; i < recipe.mFluidOutputs.length; i++) {
            if (recipe.mFluidOutputs[i] == null) continue;
            outputs.add(new OutputKey(StackKey.of(recipe.mFluidOutputs[i]), recipe.getFluidOutputChance(i)));
        }
        outputs.sort(OUTPUT_KEY_ORDER);
        return outputs;
    }

    private record Candidate(GTRecipe_WithAlt recipe, ReactionKey reactionKey, int circuit, boolean hadContainers,
        boolean matchesReference) {

        private static Candidate of(GTRecipe_WithAlt recipe, boolean hadContainers,
            Map<ReferenceKey, Set<Integer>> referenceCircuits) {
            ExtractedInputs extracted = extractInputs(recipe, true);
            List<OutputKey> itemOutputs = extractItemOutputs(recipe);
            List<OutputKey> fluidOutputs = extractFluidOutputs(recipe);
            IOKey io = new IOKey(
                extracted.items,
                extracted.fluids,
                itemOutputs,
                fluidOutputs,
                recipe.mSpecialValue,
                recipe.mSpecialItems,
                recipe.getMetadataStorage()
                    .getEntries(),
                recipe.isNBTSensitive,
                recipe.mHidden,
                recipe.mCanBeBuffered,
                recipe.mNeedsEmptyOutput,
                recipe.getNeiDesc() == null ? null : Arrays.asList(recipe.getNeiDesc()));
            ReactionKey reactionKey = new ReactionKey(io, recipe.mDuration, recipe.mEUt);
            boolean matchesReference = false;
            if (!referenceCircuits.isEmpty()) {
                ExtractedInputs refInputs = extractInputs(recipe, false);
                ReferenceKey refKey = new ReferenceKey(
                    refInputs.items,
                    refInputs.fluids,
                    itemOutputs,
                    fluidOutputs,
                    recipe.mDuration,
                    recipe.mEUt);
                matchesReference = referenceCircuits.getOrDefault(refKey, Collections.emptySet())
                    .contains(extracted.circuit);
            }
            return new Candidate(recipe, reactionKey, extracted.circuit, hadContainers, matchesReference);
        }
    }

    private record ExtractedInputs(int circuit, List<InputKey> items, List<InputKey> fluids) {}

    private record IOKey(List<InputKey> itemInputs, List<InputKey> fluidInputs, List<OutputKey> itemOutputs,
        List<OutputKey> fluidOutputs, int specialValue, Object specialItems,
        Set<Map.Entry<RecipeMetadataKey<?>, Object>> metadata, boolean nbtSensitive, boolean hidden,
        boolean canBeBuffered, boolean needsEmptyOutput, List<String> neiDesc) {}

    private record ReactionKey(IOKey io, int duration, int eut) {}

    private record ReferenceKey(List<InputKey> itemInputs, List<InputKey> fluidInputs, List<OutputKey> itemOutputs,
        List<OutputKey> fluidOutputs, int duration, int eut) {}

    private record ItemIdentity(Item item, int damage, NBTTagCompound tag) {}

    private record InputKey(StackKey stack, List<StackKey> alternatives, int chance, int oreDictId) {}

    private record OutputKey(StackKey stack, int chance) {}

    private record StackKey(Object type, int damage, int amount, NBTTagCompound tag) {

        private static StackKey of(ItemStack stack) {
            return new StackKey(stack.getItem(), stack.getItemDamage(), stack.stackSize, stack.getTagCompound());
        }

        private static StackKey of(FluidStack stack) {
            return new StackKey(stack.getFluid(), 0, stack.amount, stack.tag);
        }
    }

    private static final class ConvertedSide {

        private final List<ItemStack> items = new ArrayList<>();
        private final List<Integer> itemChances = new ArrayList<>();
        private final List<ItemStack[]> itemAlternatives = new ArrayList<>();
        private final List<Integer> oreDictIds = new ArrayList<>();
        private final List<FluidStack> fluids = new ArrayList<>();
        private final List<Integer> fluidChances = new ArrayList<>();
        private final List<FluidStack[]> fluidAlternatives = new ArrayList<>();
        private boolean convertedContainers;

        private boolean addFluid(FluidStack fluid, int chance, FluidStack[] alternatives) {
            if (alternatives != null && alternatives.length == 1
                && alternatives[0] != null
                && alternatives[0].isFluidEqual(fluid)
                && alternatives[0].amount == fluid.amount) alternatives = null;
            if (chance == 10000 && alternatives == null && fluid.amount > 0) {
                for (int index = 0; index < fluids.size(); index++) {
                    FluidStack existing = fluids.get(index);
                    if (fluidChances.get(index) == 10000 && fluidAlternatives.get(index) == null
                        && existing.amount > 0
                        && existing.isFluidEqual(fluid)) {
                        long amount = (long) existing.amount + fluid.amount;
                        if (amount > Integer.MAX_VALUE) return false;
                        existing.amount = (int) amount;
                        return true;
                    }
                }
            }
            fluids.add(fluid);
            fluidChances.add(chance);
            fluidAlternatives.add(alternatives);
            return true;
        }
    }
}
