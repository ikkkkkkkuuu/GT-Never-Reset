package com.xyp.gtneverreset.common.recipe.gtneverreset;

import static com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps.ORE_PROCESSING_RECIPES;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

import com.xyp.gtneverreset.GTNeverReset;

import bartworks.system.material.BWMetaGeneratedOres;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.StoneType;
import gregtech.api.interfaces.IOreMaterial;
import gregtech.api.interfaces.IStoneType;
import gregtech.api.objects.ItemData;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.RecipeMetadataKey;
import gregtech.api.recipe.metadata.SimpleRecipeMetadataKey;
import gregtech.api.util.GTModHandler;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;
import gregtech.api.util.GTUtility.ItemId;
import gregtech.common.ores.OreInfo;
import gregtech.common.ores.OreManager;

public final class OreProcessingRecipes {

    private static final int EUT = 10;
    private static final int DURATION_TICKS = 20;
    private static final int GUARANTEED = 10_000;
    private static final int MAX_INDEPENDENT_OUTPUTS = 18;
    private static final int OILSANDS_DUST_PER_INPUT = 8;
    private static final RecipeMetadataKey<Outputs> OUTPUTS_WITHOUT_HOST_ROCK = SimpleRecipeMetadataKey
        .create(Outputs.class, "gtneverreset.ore_processing.without_host_rock");

    private final Map<ItemId, Optional<Batch>> batches = new HashMap<>();
    private final FluidStack distilledWater = GTModHandler.getDistilledWater(Integer.MAX_VALUE);
    private final FluidStack water = Materials.Water.getFluid(Integer.MAX_VALUE);

    public static void register() {
        Map<ItemId, ItemStack> inputs = new LinkedHashMap<>();
        for (String oreName : OreDictionary.getOreNames()) {
            if (getStage(oreName) == null) continue;
            for (ItemStack stack : OreDictionary.getOres(oreName)) {
                if (stack == null || stack.getItem() == null) continue;
                inputs.putIfAbsent(ItemId.create(stack), stack);
            }
        }
        ItemStack vanillaIron = new ItemStack(Blocks.iron_ore);
        inputs.putIfAbsent(ItemId.create(vanillaIron), vanillaIron);

        OreProcessingRecipes compiler = new OreProcessingRecipes();
        int registered = 0;
        for (ItemStack input : inputs.values()) {
            if (Block.getBlockFromItem(input.getItem()) instanceof BWMetaGeneratedOres ore && ore.isSmall) continue;
            Stage stage = getStage(input);
            if (stage == null) continue;
            Batch batch = compiler.findBatch(input, stage);
            if (batch == null && stage == Stage.ORE) {
                batch = compiler.findHostBatch(input);
            }
            if (batch == null && (stage == Stage.ORE || stage == Stage.RAW)) {
                batch = findOilsandsBatch(input);
            }
            if (batch != null && registerBatch(input, batch)) registered++;
        }
        GTNeverReset.LOG.info("Registered {} integrated ore processing recipes", registered);
    }

    public static GTRecipe withoutHostRock(GTRecipe recipe) {
        Outputs outputs = recipe.getMetadata(OUTPUTS_WITHOUT_HOST_ROCK);
        if (outputs == null) return recipe;

        GTRecipe filtered = recipe.copyShallow();
        filtered.mOutputs = outputs.items;
        filtered.mOutputChances = outputs.chances;
        return filtered;
    }

    private Batch findBatch(ItemStack input, Stage stage) {
        ItemId id = ItemId.create(input);
        Optional<Batch> cached = batches.get(id);
        if (cached != null) return cached.orElse(null);

        Batch batch;
        switch (stage) {
            case POOR_ORE:
                batch = firstAvailable(
                    input,
                    stage,
                    RecipeMaps.maceratorRecipes,
                    RecipeMaps.hammerRecipes,
                    RecipeMaps.furnaceRecipes);
                break;
            case ORE:
            case RAW:
                batch = from(RecipeMaps.maceratorRecipes, input, stage, null);
                break;
            case CRUSHED:
                batch = findWasherBatch(input);
                if (batch == null) {
                    batch = firstAvailable(
                        input,
                        stage,
                        RecipeMaps.thermalCentrifugeRecipes,
                        RecipeMaps.maceratorRecipes);
                }
                break;
            case PURIFIED:
                // Sifting salt yields crystals but skips the borax from centrifuging and grinding.
                ItemData association = GTOreDictUnificator.getAssociation(input);
                Materials material = association == null ? null : association.mMaterial.mMaterial;
                boolean preferThermal = material == Materials.Salt || material == Materials.RockSalt;
                batch = firstAvailable(
                    input,
                    stage,
                    preferThermal ? RecipeMaps.thermalCentrifugeRecipes : RecipeMaps.sifterRecipes,
                    preferThermal ? RecipeMaps.sifterRecipes : RecipeMaps.thermalCentrifugeRecipes,
                    RecipeMaps.maceratorRecipes);
                break;
            case CENTRIFUGED:
                batch = firstAvailable(input, stage, RecipeMaps.maceratorRecipes, RecipeMaps.hammerRecipes);
                break;
            case DUST:
                batch = from(RecipeMaps.centrifugeRecipes, input, stage, null);
                break;
            default:
                throw new AssertionError(stage);
        }
        if (batch == null) {
            ItemStack unified = GTOreDictUnificator.get(input);
            if (unified != null && !id.matches(unified) && (stage != Stage.POOR_ORE || getStage(unified) == stage)) {
                // Prefer the native recipe for the actual ore. Unification is a fallback for aliases only.
                batches.put(id, Optional.empty());
                batch = findBatch(unified, stage);
            }
        }
        batches.put(id, Optional.ofNullable(batch));
        return batch;
    }

    private Batch findWasherBatch(ItemStack input) {
        Batch batch = distilledWater == null ? null
            : from(RecipeMaps.oreWasherRecipes, input, Stage.CRUSHED, distilledWater);
        return batch == null && water != null ? from(RecipeMaps.oreWasherRecipes, input, Stage.CRUSHED, water) : batch;
    }

    private Batch firstAvailable(ItemStack input, Stage stage, RecipeMap<?>... maps) {
        for (RecipeMap<?> map : maps) {
            Batch batch = from(map, input, stage, null);
            if (batch != null) return batch;
        }
        return null;
    }

    private Batch from(RecipeMap<?> map, ItemStack input, Stage stage, FluidStack fluid) {
        ItemStack singleInput = GTUtility.copyAmountUnsafe(1, input);
        return map.findRecipeQuery()
            .items(singleInput)
            .fluids(fluid == null ? new FluidStack[0] : new FluidStack[] { fluid })
            .dontCheckStackSizes(true)
            .filter(recipe -> canIntegrate(recipe, fluid))
            .findAll()
            .map(recipe -> combine(recipe, stage, findHostRockOutput(map, recipe, stage)))
            .filter(batch -> batch != null)
            .findFirst()
            .orElse(null);
    }

    private static boolean canIntegrate(GTRecipe recipe, FluidStack fluid) {
        return recipe.mEnabled && !recipe.mFakeRecipe
            && recipe.mSpecialItems == null
            && recipe.mInputs.length == 1
            && recipe.mInputs[0] != null
            && recipe.mInputs[0].stackSize > 0
            && recipe.getInputChance(0) == GUARANTEED
            && recipe.mFluidOutputs.length == 0
            && (fluid == null ? recipe.mFluidInputs.length == 0
                : recipe.mFluidInputs.length == 1 && fluid.isFluidEqual(recipe.mFluidInputs[0]));
    }

    private static int findHostRockOutput(RecipeMap<?> map, GTRecipe recipe, Stage stage) {
        if (stage == Stage.POOR_ORE && map == RecipeMaps.maceratorRecipes) {
            return lastByproductMatching(recipe, GTOreDictUnificator.getDust(OrePrefixes.orePoor.mSecondaryMaterial));
        }
        if ((stage == Stage.CRUSHED && map == RecipeMaps.oreWasherRecipes)
            || (map == RecipeMaps.thermalCentrifugeRecipes && (stage == Stage.CRUSHED || stage == Stage.PURIFIED))) {
            int slot = lastByproductMatching(
                recipe,
                StoneType.Stone.getDust(true, 1),
                StoneType.Stone.getDust(false, 1));
            // GT++ purified thermal recipes put guaranteed rock waste after the material byproduct.
            if (stage == Stage.PURIFIED
                && (recipe.mOutputs.length != 3 || slot != 2 || recipe.getOutputChance(slot) != GUARANTEED)) return -1;
            return slot;
        }
        if (stage == Stage.RAW) {
            return lastByproductMatching(
                recipe,
                GTOreDictUnificator.getDust(OrePrefixes.rawOre.mSecondaryMaterial),
                StoneType.Stone.getDust(false, 1));
        }
        if (stage != Stage.ORE) return -1;

        ItemStack input = recipe.mInputs[0];
        try (OreInfo<?> info = OreManager.getOreInfo(input)) {
            if (info != null && info.stoneType != null) {
                IStoneType host = info.stoneType;
                int slot = lastByproductMatching(recipe, host.getDust(true, 1), host.getDust(false, 1));
                if (slot >= 0) return slot;
            }
        }
        ItemData association = GTOreDictUnificator.getAssociation(input);
        OrePrefixes prefix = association == null ? OrePrefixes.ore : association.mPrefix;
        return lastByproductMatching(recipe, GTOreDictUnificator.getDust(prefix.mSecondaryMaterial));
    }

    private static int lastByproductMatching(GTRecipe recipe, ItemStack... hostDusts) {
        // GT puts host waste after the main output and the material's own byproducts.
        for (int slot = recipe.mOutputs.length - 1; slot > 0; slot--) {
            ItemStack output = recipe.mOutputs[slot];
            if (output == null) continue;
            for (ItemStack dust : hostDusts) {
                if (dust != null && GTUtility.areStacksEqual(dust, output)) return slot;
            }
        }
        return -1;
    }

    private Batch combine(GTRecipe recipe, Stage stage, int hostRockOutput) {
        int runs = 1;
        List<Roll> outputs = new ArrayList<>();
        List<Continuation> continuations = new ArrayList<>();
        for (int slot = 0; slot < recipe.mOutputs.length; slot++) {
            ItemStack output = recipe.mOutputs[slot];
            int chance = recipe.getOutputChance(slot);
            if (output == null || output.stackSize <= 0 || chance <= 0) continue;
            if (slot == hostRockOutput) {
                outputs.add(new Roll(ItemId.create(output), output.stackSize, chance, 1, true));
                continue;
            }
            Stage next = getStage(output);
            if (next != null && stage.ordinal() < next.ordinal()) {
                if (chance != GUARANTEED) return null;
                Batch downstream = findBatch(output, next);
                if (downstream == null) return null;
                continuations.add(new Continuation(output.stackSize, downstream));
                int runsForOutput = downstream.inputAmount / gcd(downstream.inputAmount, output.stackSize);
                runs = leastCommonMultiple(runs, runsForOutput);
            } else {
                if (next != null) return null;
                outputs.add(new Roll(ItemId.create(output), output.stackSize, chance, 1, false));
            }
        }
        if (outputs.isEmpty() && continuations.isEmpty()) return null;

        List<Roll> combined = new ArrayList<>();
        for (Continuation continuation : continuations) {
            int count = Math.multiplyExact(runs, continuation.amount) / continuation.batch.inputAmount;
            for (Roll roll : continuation.batch.outputs) combined.add(roll.repeat(count));
        }
        for (Roll roll : outputs) combined.add(roll.repeat(runs));
        return new Batch(Math.multiplyExact(recipe.mInputs[0].stackSize, runs), combined);
    }

    private Batch findHostBatch(ItemStack input) {
        try (OreInfo<?> info = OreManager.getOreInfo(input)) {
            if (info == null || info.material == null || info.isSmall || info.stoneType == StoneType.Stone) return null;
            try (OreInfo<IOreMaterial> stone = OreInfo.getNewInfo()) {
                stone.material = info.material;
                stone.stoneType = StoneType.Stone;
                stone.isSmall = false;
                stone.isNatural = false;
                ItemStack normalized = OreManager.getStack(stone, 1);
                return normalized == null ? null : findBatch(normalized, Stage.ORE);
            }
        }
    }

    private static Batch findOilsandsBatch(ItemStack input) {
        ItemData association = GTOreDictUnificator.getAssociation(input);
        if (association == null || association.mMaterial == null
            || association.mMaterial.mMaterial != Materials.Oilsands) return null;

        // Oilsands normally centrifuges into heavy oil. Keep this machine's direct dust recipe.
        OrePrefixes prefix = association.mPrefix;
        int amount = prefix == OrePrefixes.oreNetherrack || prefix == OrePrefixes.oreEndstone
            ? OILSANDS_DUST_PER_INPUT * 2
            : OILSANDS_DUST_PER_INPUT;
        ItemStack dust = GTOreDictUnificator.get(OrePrefixes.dust, Materials.Oilsands, amount);
        return dust == null ? null : new Batch(1, List.of(new Roll(ItemId.create(dust), amount, GUARANTEED, 1, false)));
    }

    private static boolean registerBatch(ItemStack input, Batch batch) {
        Outputs outputs = compileOutputs(batch.outputs);
        GTRecipeBuilder builder = GTRecipeBuilder.builder()
            .itemInputs(GTUtility.copyAmountUnsafe(batch.inputAmount, input))
            .itemOutputs(outputs.items)
            .outputChances(outputs.chances)
            .eut(EUT)
            .duration(DURATION_TICKS);
        if (input.hasTagCompound()) builder.nbtSensitive();

        List<Roll> kept = new ArrayList<>();
        for (Roll roll : batch.outputs) {
            if (!roll.hostRock) kept.add(roll);
        }
        if (kept.size() < batch.outputs.size()) builder.metadata(OUTPUTS_WITHOUT_HOST_ROCK, compileOutputs(kept));
        return !builder.addTo(ORE_PROCESSING_RECIPES)
            .isEmpty();
    }

    private static Outputs compileOutputs(List<Roll> rolls) {
        List<ItemStack> items = new ArrayList<>();
        List<Integer> chances = new ArrayList<>();
        Map<ItemId, Long> guaranteed = new LinkedHashMap<>();
        long randomSlots = 0;
        for (Roll roll : rolls) {
            if (roll.chance == GUARANTEED) guaranteed.merge(roll.item, (long) roll.amount * roll.count, Long::sum);
            else randomSlots += roll.count;
        }
        // Keep each independent roll where it fits. Large native batches may need a smaller representation.
        if (guaranteed.size() + randomSlots <= MAX_INDEPENDENT_OUTPUTS) {
            guaranteed.forEach((item, amount) -> append(items, chances, item, Math.toIntExact(amount), GUARANTEED));
            for (Roll roll : rolls) {
                if (roll.chance == GUARANTEED) continue;
                for (int i = 0; i < roll.count; i++) append(items, chances, roll.item, roll.amount, roll.chance);
            }
        } else {
            Map<ItemId, Long> weighted = new LinkedHashMap<>();
            for (Roll roll : rolls) {
                weighted.merge(roll.item, (long) roll.amount * roll.count * roll.chance, Long::sum);
            }
            weighted.forEach((item, amount) -> {
                append(items, chances, item, Math.toIntExact(amount / GUARANTEED), GUARANTEED);
                append(items, chances, item, 1, (int) (amount % GUARANTEED));
            });
        }
        return new Outputs(
            items.toArray(new ItemStack[0]),
            chances.stream()
                .mapToInt(Integer::intValue)
                .toArray());
    }

    private static void append(List<ItemStack> items, List<Integer> chances, ItemId item, int amount, int chance) {
        if (amount <= 0 || chance <= 0) return;
        items.add(item.getItemStack(amount));
        chances.add(chance);
    }

    private static Stage getStage(ItemStack input) {
        ItemData association = GTOreDictUnificator.getAssociation(input);
        if (association != null && association.mPrefix != null) {
            Stage stage = getStage(association.mPrefix.name());
            if (stage != null) return stage;
        }
        for (int id : OreDictionary.getOreIDs(input)) {
            Stage stage = getStage(OreDictionary.getOreName(id));
            if (stage != null) return stage;
        }
        return null;
    }

    private static Stage getStage(String name) {
        if (name.startsWith(OrePrefixes.crushedCentrifuged.name())) return Stage.CENTRIFUGED;
        if (name.startsWith(OrePrefixes.crushedPurified.name())) return Stage.PURIFIED;
        if (name.startsWith(OrePrefixes.crushed.name())) return Stage.CRUSHED;
        if (name.startsWith(OrePrefixes.dustImpure.name()) || name.startsWith(OrePrefixes.dustPure.name())
            || name.startsWith(OrePrefixes.dustRefined.name())) return Stage.DUST;
        if (name.startsWith(OrePrefixes.rawOre.name())) return Stage.RAW;
        if (name.startsWith(OrePrefixes.orePoor.name())) return Stage.POOR_ORE;
        if (name.startsWith(OrePrefixes.ore.name())) return Stage.ORE;
        return null;
    }

    private static int leastCommonMultiple(int left, int right) {
        return Math.multiplyExact(left / gcd(left, right), right);
    }

    private static int gcd(int left, int right) {
        while (right != 0) {
            int remainder = left % right;
            left = right;
            right = remainder;
        }
        return left;
    }

    private enum Stage {
        POOR_ORE,
        ORE,
        RAW,
        CRUSHED,
        PURIFIED,
        CENTRIFUGED,
        DUST
    }

    private static final class Batch {

        private final int inputAmount;
        private final List<Roll> outputs;

        private Batch(int inputAmount, List<Roll> outputs) {
            this.inputAmount = inputAmount;
            this.outputs = outputs;
        }
    }

    private static final class Continuation {

        private final int amount;
        private final Batch batch;

        private Continuation(int amount, Batch batch) {
            this.amount = amount;
            this.batch = batch;
        }
    }

    private static final class Outputs {

        private final ItemStack[] items;
        private final int[] chances;

        private Outputs(ItemStack[] items, int[] chances) {
            this.items = items;
            this.chances = chances;
        }
    }

    private static final class Roll {

        private final ItemId item;
        private final int amount;
        private final int chance;
        private final int count;
        private final boolean hostRock;

        private Roll(ItemId item, int amount, int chance, int count, boolean hostRock) {
            this.item = item;
            this.amount = amount;
            this.chance = chance;
            this.count = count;
            this.hostRock = hostRock;
        }

        private Roll repeat(int times) {
            return new Roll(item, amount, chance, Math.multiplyExact(count, times), hostRock);
        }
    }
}
