package com.xyp.gtneverreset.common.machine.multiblock;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;

import com.xyp.gtneverreset.api.mixinHelper.RecipeLookupVersion;
import com.xyp.gtneverreset.common.machine.hatch.CircuitMEPatternBuffer.CircuitSlot;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.OreProcessingRecipes;
import com.xyp.gtneverreset.mixins.late.gregtech.RecipeMapLookupAccessor;

import gregtech.api.enums.GTValues;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SingleRecipeCheck;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.api.util.GTUtility.ItemId;
import gregtech.api.util.ParallelHelper;
import gregtech.common.tileentities.machines.IDualInputInventoryWithPattern;

public final class OreRecipeThreadProcessingLogic extends RecipeThreadProcessingLogic {

    private static final int MAX_CACHED_ORES = 128;
    private boolean sawCandidate;
    private boolean filling;
    private Map<ItemId, WeakReference<GTRecipe>> processableOres;
    private Map<ItemId, WeakReference<GTRecipe>> passOverflow;
    private Object lookupIdentity;
    private long lookupRevision;
    private final ItemStack[] preferredOreInput = new ItemStack[1];
    private int nextOreInput;
    private int selectedOreInput = -1;
    private CircuitSlot pendingDelivery;

    @Override
    public void setRecipeFillPassActive(boolean active) {
        filling = active;
        passOverflow = null;
    }

    @Override
    public void prepareRecipe(long power) {
        super.prepareRecipe(power);
        sawCandidate = false;
        pendingDelivery = null;
    }

    @Override
    public boolean tryCachePossibleRecipesFromPattern(IDualInputInventoryWithPattern inventory) {
        pendingDelivery = null;
        if (!super.tryCachePossibleRecipesFromPattern(inventory)) return false;
        if (inventory instanceof CircuitSlot slot) pendingDelivery = slot;
        return true;
    }

    @Override
    public OreRecipeThreadProcessingLogic setInputItems(ItemStack... items) {
        // Shared filters must never be processed or forwarded as part of a pattern delivery.
        var delivery = pendingDelivery;
        pendingDelivery = null;
        super.setInputItems(delivery == null ? items : delivery.deliveredItems());
        return this;
    }

    @Override
    public boolean shouldRetryWithMorePower(CheckRecipeResult result) {
        // Ore lookup and passthrough classification are independent of power. A larger share can only help after
        // a candidate reached validation. Preserve non-lookup failures from the controller and its hatches.
        return sawCandidate || result != CheckRecipeResultRegistry.NO_RECIPE;
    }

    @Override
    @Nonnull
    protected CheckRecipeResult validateRecipe(@Nonnull GTRecipe recipe) {
        sawCandidate = true;
        return super.validateRecipe(recipe);
    }

    @Override
    @Nonnull
    protected ParallelHelper createParallelHelper(@Nonnull GTRecipe recipe) {
        ParallelHelper helper = super.createParallelHelper(recipe);
        if (!(machine instanceof LargeOreProcessor)) return helper;
        ItemStack controllerSlot = ((LargeOreProcessor) machine).getControllerSlot();
        if (controllerSlot == null || controllerSlot.getItem() != Items.ender_pearl) return helper;

        GTRecipe filtered = OreProcessingRecipes.withoutHostRock(recipe);
        if (filtered == recipe) return helper;
        if (isRecipeLocked && recipeLockableMachine != null && recipeLockableMachine.getSingleRecipeCheck() == null) {
            RecipeMap<?> map = recipeLockableMachine.getRecipeMap();
            if (map != null) {
                // Save the registered recipe when the lock is first acquired. The pearl only changes its outputs.
                helper.setRecipeLocked(null, false)
                    .setInputConsumer((ignored, runs, fluids, items) -> {
                        if (runs <= 0) return;
                        if (recipeLockableMachine.getSingleRecipeCheck() == null) {
                            SingleRecipeCheck.Builder lock = SingleRecipeCheck.builder(map)
                                .setBefore(items, fluids);
                            recipe.consumeInput(1, fluids, items);
                            recipeLockableMachine.setSingleRecipeCheck(
                                lock.setAfter(items, fluids)
                                    .setRecipe(recipe)
                                    .build());
                            runs--;
                        }
                        recipe.consumeInput(runs, fluids, items);
                    });
            }
        }
        return helper.setRecipe(filtered);
    }

    @Override
    @Nonnull
    protected CheckRecipeResult processRecipe() {
        RecipeMap<?> map = getCurrentRecipeMap();
        if (map != GTNRRecipeMaps.ORE_PROCESSING_RECIPES || inputItems == null) return super.processRecipe();
        boolean passthrough = !(machine instanceof LargeOreProcessor processor) || processor.isPassthroughEnabled();
        boolean rotate = filling && inputItems.length > 1 && !isRecipeLocked && activeDualInv == null;
        if (!passthrough && !rotate) return super.processRecipe();
        if (filling) {
            var version = (RecipeLookupVersion) (Object) ((RecipeMapLookupAccessor) map.getBackend())
                .gtnr$getRecipeLookup();
            Object identity = version.gtnr$getLookupIdentity();
            long revision = version.gtnr$getLookupRevision();
            if (processableOres == null) processableOres = new LinkedHashMap<>(32, 0.75f, true);
            else if (lookupIdentity != identity || lookupRevision != revision) {
                processableOres.clear();
                passOverflow = null;
            }
            lookupIdentity = identity;
            lookupRevision = revision;
        }
        List<ItemStack> outputs = null;
        int start = rotate ? nextOreInput % inputItems.length : 0;
        int preferred = -1;
        int usableOres = 0;
        for (int i = 0; i < inputItems.length; i++) {
            ItemStack input = inputItems[i];
            if (!isOreCandidate(input)) continue;
            if (isProcessableOre(map, input)) {
                usableOres++;
                // Keep the first ore as a wraparound choice until we reach the rotation cursor.
                if (preferred < 0 || preferred < start && i >= start) preferred = i;
                if (!passthrough && usableOres >= 2 && preferred >= start) break;
                continue;
            }
            if (!passthrough) continue;
            if (outputs == null) outputs = new ArrayList<>();
            outputs.add(input.copy());
            input.stackSize = 0;
        }
        if (outputs == null) {
            if (!rotate || usableOres < 2) return super.processRecipe();
            selectedOreInput = preferred;
            try {
                CheckRecipeResult result = super.processRecipe();
                if (result.wasSuccessful()) nextOreInput = selectedOreInput + 1;
                return result;
            } finally {
                selectedOreInput = -1;
            }
        }
        // Use the existing input transaction and persistent output ledger for the entire batch.
        outputItems = outputs.toArray(new ItemStack[0]);
        outputFluids = null;
        calculatedEut = 0;
        duration = 1;
        calculatedParallels = 1;
        return CheckRecipeResultRegistry.SUCCESSFUL;
    }

    @Override
    @Nonnull
    protected Stream<GTRecipe> findRecipeMatches(@Nullable RecipeMap<?> map) {
        if (selectedOreInput < 0 || map == null) return super.findRecipeMatches(map);
        // GT calculates and debits the recipe against the full inputs. Scan those inputs if the preference fails.
        return Stream.concat(
            findPreferredRecipes(map, inputItems[selectedOreInput]),
            Stream.of(map)
                .flatMap(super::findRecipeMatches));
    }

    private Stream<GTRecipe> findPreferredRecipes(RecipeMap<?> map, ItemStack ore) {
        if (recipeCaching) {
            var reference = cachedOre(ItemId.createNoCopy(ore));
            var recipe = reference == null ? null : reference.get();
            if (recipe != null && recipe.mEnabled
                && !recipe.mFakeRecipe
                && recipe.mCanBeBuffered
                && recipe.mSpecialItems == null
                && recipe.mFluidInputs.length == 0) {
                preferredOreInput[0] = ore;
                try {
                    // Classification ignored quantities. Recheck the actual offer before reusing that recipe.
                    if (recipe.isRecipeInputEqual(false, false, GTValues.emptyFluidStackArray, preferredOreInput))
                        return Stream.of(recipe);
                } finally {
                    preferredOreInput[0] = null;
                }
            }
        }
        return map.findRecipeQuery()
            .caching(recipeCaching)
            .items(ore)
            .fluids(inputFluids)
            .specialSlot(specialSlotItem)
            .findAll();
    }

    private WeakReference<GTRecipe> cachedOre(ItemId key) {
        var reference = processableOres.get(key);
        return reference == null && passOverflow != null ? passOverflow.get(key) : reference;
    }

    private static boolean isOreCandidate(ItemStack input) {
        return input != null && input.stackSize > 0 && !GTUtility.isAnyIntegratedCircuit(input);
    }

    private boolean isProcessableOre(RecipeMap<?> map, ItemStack input) {
        ItemId key = null;
        if (filling) {
            key = ItemId.createNoCopy(input);
            var reference = cachedOre(key);
            if (reference != null) {
                GTRecipe known = reference.get();
                // The ore map has one required item and no special slot. Reuse the native input check,
                // including the unification requested below, as a recipe may be edited in place.
                if (known != null && known.mEnabled
                    && !known.mFakeRecipe
                    && known.isRecipeInputEqual(
                        false,
                        true,
                        GTValues.emptyFluidStackArray,
                        GTOreDictUnificator.getStackArray(true, input)))
                    return true;
                processableOres.remove(key);
                if (passOverflow != null) passOverflow.remove(key);
            }
        }
        // Ignore quantities only for passthrough classification. GT validates and consumes the actual recipe.
        GTRecipe found = map.findRecipeQuery()
            .items(input)
            .notUnificated(true)
            .dontCheckStackSizes(true)
            .find();
        // Cache only positive matches so a new or newly enabled recipe is visible in the same pass.
        // Addons can override the input predicate; only the ordinary GT recipe has a stable match here.
        if (key != null && found != null && found.getClass() == GTRecipe.class) {
            if (processableOres.size() >= MAX_CACHED_ORES) {
                var oldest = processableOres.entrySet()
                    .iterator();
                var former = oldest.next();
                if (passOverflow == null) passOverflow = new HashMap<>();
                passOverflow.put(former.getKey(), former.getValue());
                oldest.remove();
            }
            processableOres.put(input.hasTagCompound() ? ItemId.create(input) : key, new WeakReference<>(found));
        }
        return found != null;
    }
}
