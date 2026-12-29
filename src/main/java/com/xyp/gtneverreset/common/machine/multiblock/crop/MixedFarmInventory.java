package com.xyp.gtneverreset.common.machine.multiblock.crop;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;

import com.gtnewhorizon.cropsnh.api.ISeedData;
import com.gtnewhorizon.cropsnh.farming.requirements.SubSoilRequirement;
import com.gtnewhorizon.cropsnh.reference.Names;
import com.gtnewhorizon.cropsnh.tileentity.multi.MTEIndustrialFarm;
import com.gtnewhorizon.cropsnh.utility.CropsNHUtils;

import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.api.util.ItemEjectionHelper;

public final class MixedFarmInventory {

    private static final String INVENTORY_TAG = "mixedFarmCrops";
    private final List<Entry> crops = new ArrayList<>();
    private final List<Entry> view = Collections.unmodifiableList(crops);
    private final Map<String, Entry> byCrop = new HashMap<>();

    public List<Entry> entries() {
        return view;
    }

    public CheckRecipeResult insert(MTEIndustrialFarm farm, List<ItemStack> inputs) {
        CheckRecipeResult result = CheckRecipeResultRegistry.NO_RECIPE;
        // Like the original farm, allow planting crops that will only grow once fertilized.
        boolean previous = farm.hasFertilizer;
        farm.hasFertilizer = true;
        try {
            for (ItemStack stack : inputs) {
                ISeedData data = CropsNHUtils.getSeedData(stack, false, true);
                if (data == null) continue;
                CheckRecipeResult next = insertSeed(farm, inputs, data);
                if (next.wasSuccessful() || result == CheckRecipeResultRegistry.NO_RECIPE) result = next;
            }
        } finally {
            farm.hasFertilizer = previous;
        }
        return result;
    }

    private CheckRecipeResult insertSeed(MTEIndustrialFarm farm, List<ItemStack> inputs, ISeedData data) {
        Entry existing = byCrop.get(
            data.getCrop()
                .getId());
        SubSoilRequirement requirement = subSoil(data);
        CheckRecipeResult check = checkSeed(farm, data, existing, requirement);
        if (!check.wasSuccessful()) return check;

        ItemStack seed = data.getStack();
        int limit = Math.min(seed.stackSize, remaining(farm, existing));
        if (requirement == null) {
            store(existing, seed, null, limit);
            seed.stackSize -= limit;
            return CheckRecipeResultRegistry.SUCCESSFUL;
        }
        int inserted = 0;
        for (ItemStack soil : inputs) {
            if (soil == seed || !acceptsSoil(existing, requirement, soil)) continue;
            int amount = Math.min(limit - inserted, soil.stackSize);
            existing = store(existing, seed, soil, amount);
            soil.stackSize -= amount;
            seed.stackSize -= amount;
            inserted += amount;
            if (inserted == limit) break;
        }
        return inserted == 0 ? MTEIndustrialFarm.CHECK_RECIPE_RESULT_SUB_SOIL_NOT_FOUND
            : CheckRecipeResultRegistry.SUCCESSFUL;
    }

    public boolean canInsert(MTEIndustrialFarm farm, ItemStack stack) {
        return insertManualCount(farm, stack, true) > 0;
    }

    public ItemStack insertManual(MTEIndustrialFarm farm, ItemStack stack, boolean simulate) {
        int amount = insertManualCount(farm, stack, simulate);
        return amount == 0 ? stack : remainder(stack, amount);
    }

    private int insertManualCount(MTEIndustrialFarm farm, ItemStack stack, boolean simulate) {
        ISeedData data = CropsNHUtils.getSeedData(stack, false, true);
        if (data == null) return 0;
        Entry existing = byCrop.get(
            data.getCrop()
                .getId());
        SubSoilRequirement requirement = subSoil(data);
        if (!checkSeed(farm, data, existing, requirement).wasSuccessful()) return 0;
        int amount = Math.min(stack.stackSize, remaining(farm, existing));
        ItemStack soil = null;
        if (requirement != null) {
            soil = farm.ifStackHandler.getStackInSlot(MTEIndustrialFarm.SLOT_SUB_SOIL);
            if (soil == stack || !acceptsSoil(existing, requirement, soil)) return 0;
            amount = Math.min(amount, soil.stackSize);
        }
        if (!simulate) {
            store(existing, stack, soil, amount);
            if (soil != null) farm.setSubSoilStack(remainder(soil, amount));
        }
        return amount;
    }

    private static ItemStack remainder(ItemStack stack, int amount) {
        return amount == stack.stackSize ? null : CropsNHUtils.copyStackWithSize(stack, stack.stackSize - amount);
    }

    private static boolean acceptsSoil(Entry existing, SubSoilRequirement requirement, ItemStack soil) {
        return CropsNHUtils.isStackValid(soil) && (existing == null || matches(existing.subSoil(), soil))
            && requirement.isValidSubSoil(soil);
    }

    private static CheckRecipeResult checkSeed(MTEIndustrialFarm farm, ISeedData data, Entry existing,
        SubSoilRequirement requirement) {
        if (existing != null && !matches(existing.seed(), data.getStack())) {
            // #tr GT5U.gui.text.recipe_result.gtnr_mixed_farm_conflict
            // # This crop is already planted with different seed data
            // # zh_CN 农场内已有同种作物，种子数据不一致
            return SimpleCheckRecipeResult.ofFailure("gtnr_mixed_farm_conflict");
        }
        if (existing != null && (existing.subSoil() == null) != (requirement == null))
            return MTEIndustrialFarm.CHECK_RECIPE_RESULT_SUB_SOIL_MISMATCH_INPUT;
        if (remaining(farm, existing) <= 0) return MTEIndustrialFarm.CHECK_RECIPE_RESULT_SEEDS_FULL;
        if (data.getCrop()
            .getMinSeedBedTier() > farm.upgradeTier) return MTEIndustrialFarm.CHECK_RECIPE_RESULT_SEED_BED_TIER_TOO_LOW;
        if (farm.getGrowthSpeedUnscaled(data) <= 0) return MTEIndustrialFarm.CHECK_RECIPE_RESULT_CANNOT_GROW;
        return CheckRecipeResultRegistry.SUCCESSFUL;
    }

    private static int remaining(MTEIndustrialFarm farm, Entry existing) {
        return farm.seedCapacity - (existing == null ? 0 : existing.seed().stackSize);
    }

    private static SubSoilRequirement subSoil(ISeedData data) {
        for (var requirement : data.getCrop()
            .getGrowthRequirements()) {
            if (requirement instanceof SubSoilRequirement soil) return soil;
        }
        return null;
    }

    private static boolean matches(ItemStack stored, ItemStack candidate) {
        return stored != null && stored.isItemEqual(candidate) && ItemStack.areItemStackTagsEqual(stored, candidate);
    }

    private Entry store(Entry existing, ItemStack seed, ItemStack soil, int amount) {
        if (existing == null) {
            Entry entry = new Entry(
                CropsNHUtils.copyStackWithSize(seed, amount),
                CropsNHUtils.copyStackWithSize(soil, amount));
            add(entry);
            return entry;
        }
        existing.seed().stackSize += amount;
        if (soil != null) existing.subSoil().stackSize += amount;
        return existing;
    }

    private void add(Entry entry) {
        String id = cropId(entry.seed());
        if (!id.isEmpty() && byCrop.putIfAbsent(id, entry) == null) crops.add(entry);
    }

    private static String cropId(ItemStack stack) {
        return stack.hasTagCompound() ? stack.getTagCompound()
            .getString(Names.NBT.crop) : "";
    }

    public ItemStack extractManual(int index, int amount, boolean simulate) {
        if (index < 0 || index >= crops.size() || amount <= 0) return null;
        Entry entry = crops.get(index);
        if (entry.subSoil() != null) return null;
        int count = Math.min(
            amount,
            Math.min(
                entry.seed().stackSize,
                entry.seed()
                    .getMaxStackSize()));
        ItemStack extracted = CropsNHUtils.copyStackWithSize(entry.seed(), count);
        if (!simulate) remove(index, count);
        return extracted;
    }

    public CheckRecipeResult eject(MTEIndustrialFarm farm) {
        if (crops.isEmpty()) return CheckRecipeResultRegistry.NO_RECIPE;
        var busses = farm.getOutputBusses();
        for (int i = 0; i < crops.size(); i++) {
            Entry entry = crops.get(i);
            ItemStack seed = CropsNHUtils.copyStackWithSize(entry.seed(), 1);
            ItemStack soil = CropsNHUtils.copyStackWithSize(entry.subSoil(), 1);
            List<ItemStack> outputs = soil == null ? List.of(seed) : List.of(seed, soil);
            int amount = new ItemEjectionHelper(busses, true).ejectItems(outputs, entry.seed().stackSize);
            if (amount <= 0) continue;
            for (ItemStack stack : outputs) stack.stackSize = amount;
            farm.mOutputItems = outputs.toArray(new ItemStack[0]);
            remove(i, amount);
            return CheckRecipeResultRegistry.SUCCESSFUL;
        }
        return CheckRecipeResultRegistry.ITEM_OUTPUT_FULL;
    }

    private void remove(int index, int amount) {
        Entry entry = crops.get(index);
        entry.seed().stackSize -= amount;
        if (entry.subSoil() != null) entry.subSoil().stackSize -= amount;
        if (entry.seed().stackSize == 0) {
            crops.remove(index);
            byCrop.remove(cropId(entry.seed()));
        }
    }

    public void save(NBTTagCompound nbt) {
        NBTTagList list = new NBTTagList();
        for (Entry entry : crops) {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setInteger("count", entry.seed().stackSize);
            tag.setTag(
                "seed",
                entry.seed()
                    .writeToNBT(new NBTTagCompound()));
            if (entry.subSoil() != null) tag.setTag(
                "subSoil",
                entry.subSoil()
                    .writeToNBT(new NBTTagCompound()));
            list.appendTag(tag);
        }
        nbt.setTag(INVENTORY_TAG, list);
    }

    public void load(NBTTagCompound nbt) {
        clear();
        NBTTagList list = nbt.getTagList(INVENTORY_TAG, 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            int count = tag.getInteger("count");
            ItemStack seed = ItemStack.loadItemStackFromNBT(tag.getCompoundTag("seed"));
            if (seed == null || count <= 0) continue;
            ItemStack soil = tag.hasKey("subSoil") ? ItemStack.loadItemStackFromNBT(tag.getCompoundTag("subSoil"))
                : null;
            seed.stackSize = count;
            if (soil != null) soil.stackSize = count;
            add(new Entry(seed, soil));
        }
    }

    public void clear() {
        crops.clear();
        byCrop.clear();
    }

    public record Entry(ItemStack seed, ItemStack subSoil) {}
}
