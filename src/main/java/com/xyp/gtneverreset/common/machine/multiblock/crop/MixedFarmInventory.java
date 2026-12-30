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
import com.gtnewhorizon.cropsnh.reference.Names;
import com.gtnewhorizon.cropsnh.tileentity.multi.MTEIndustrialFarm;
import com.gtnewhorizon.cropsnh.utility.CropsNHUtils;

import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.api.util.ItemEjectionHelper;

public final class MixedFarmInventory {

    private static final String INVENTORY_TAG = "mixedFarmCrops";
    private final List<ItemStack> crops = new ArrayList<>();
    private final List<ItemStack> view = Collections.unmodifiableList(crops);
    private final Map<String, ItemStack> byCrop = new HashMap<>();

    public List<ItemStack> entries() {
        return view;
    }

    public CheckRecipeResult insert(MTEIndustrialFarm farm, List<ItemStack> inputs) {
        CheckRecipeResult result = CheckRecipeResultRegistry.NO_RECIPE;
        // Like the original farm, allow planting crops that will only grow once fertilized.
        boolean previous = farm.hasFertilizer;
        farm.hasFertilizer = true;
        try {
            for (ItemStack stack : inputs) {
                CheckRecipeResult next = checkSeed(farm, stack);
                if (next.wasSuccessful()) {
                    stack.stackSize -= store(farm, stack, false);
                    result = next;
                } else if (result == CheckRecipeResultRegistry.NO_RECIPE) {
                    result = next;
                }
            }
        } finally {
            farm.hasFertilizer = previous;
        }
        return result;
    }

    public boolean canInsert(MTEIndustrialFarm farm, ItemStack stack) {
        return checkSeed(farm, stack).wasSuccessful();
    }

    public ItemStack insertManual(MTEIndustrialFarm farm, ItemStack stack, boolean simulate) {
        if (!canInsert(farm, stack)) return stack;
        int amount = store(farm, stack, simulate);
        return amount == stack.stackSize ? null : CropsNHUtils.copyStackWithSize(stack, stack.stackSize - amount);
    }

    private CheckRecipeResult checkSeed(MTEIndustrialFarm farm, ItemStack stack) {
        ISeedData data = CropsNHUtils.getSeedData(stack, false, true);
        if (data == null) return CheckRecipeResultRegistry.NO_RECIPE;
        ItemStack existing = byCrop.get(cropId(stack));
        if (existing != null && !matches(existing, stack)) {
            // #tr GT5U.gui.text.recipe_result.gtnr_mixed_farm_conflict
            // # This crop is already planted with different seed data
            // # zh_CN 农场内已有同种作物，种子数据不一致
            return SimpleCheckRecipeResult.ofFailure("gtnr_mixed_farm_conflict");
        }
        if (remaining(farm, existing) <= 0) return MTEIndustrialFarm.CHECK_RECIPE_RESULT_SEEDS_FULL;
        if (data.getCrop()
            .getMinSeedBedTier() > farm.upgradeTier) return MTEIndustrialFarm.CHECK_RECIPE_RESULT_SEED_BED_TIER_TOO_LOW;
        if (farm.getGrowthSpeedUnscaled(data) <= 0) return MTEIndustrialFarm.CHECK_RECIPE_RESULT_CANNOT_GROW;
        return CheckRecipeResultRegistry.SUCCESSFUL;
    }

    private static int remaining(MTEIndustrialFarm farm, ItemStack existing) {
        return farm.seedCapacity - (existing == null ? 0 : existing.stackSize);
    }

    private static boolean matches(ItemStack stored, ItemStack candidate) {
        return stored.isItemEqual(candidate) && ItemStack.areItemStackTagsEqual(stored, candidate);
    }

    private int store(MTEIndustrialFarm farm, ItemStack seed, boolean simulate) {
        ItemStack existing = byCrop.get(cropId(seed));
        int amount = Math.min(seed.stackSize, remaining(farm, existing));
        if (!simulate) {
            if (existing == null) add(CropsNHUtils.copyStackWithSize(seed, amount));
            else existing.stackSize += amount;
        }
        return amount;
    }

    private void add(ItemStack entry) {
        String id = cropId(entry);
        if (!id.isEmpty() && byCrop.putIfAbsent(id, entry) == null) crops.add(entry);
    }

    private static String cropId(ItemStack stack) {
        return stack.hasTagCompound() ? stack.getTagCompound()
            .getString(Names.NBT.crop) : "";
    }

    public ItemStack extractManual(int index, int amount, boolean simulate) {
        if (index < 0 || index >= crops.size() || amount <= 0) return null;
        ItemStack entry = crops.get(index);
        int count = Math.min(amount, Math.min(entry.stackSize, entry.getMaxStackSize()));
        ItemStack extracted = CropsNHUtils.copyStackWithSize(entry, count);
        if (!simulate) remove(index, count);
        return extracted;
    }

    public CheckRecipeResult eject(MTEIndustrialFarm farm) {
        if (crops.isEmpty()) return CheckRecipeResultRegistry.NO_RECIPE;
        var busses = farm.getOutputBusses();
        for (int i = 0; i < crops.size(); i++) {
            ItemStack entry = crops.get(i);
            ItemStack seed = CropsNHUtils.copyStackWithSize(entry, 1);
            int amount = new ItemEjectionHelper(busses, true).ejectItems(List.of(seed), entry.stackSize);
            if (amount <= 0) continue;
            seed.stackSize = amount;
            farm.mOutputItems = new ItemStack[] { seed };
            remove(i, amount);
            return CheckRecipeResultRegistry.SUCCESSFUL;
        }
        return CheckRecipeResultRegistry.ITEM_OUTPUT_FULL;
    }

    private void remove(int index, int amount) {
        ItemStack entry = crops.get(index);
        entry.stackSize -= amount;
        if (entry.stackSize == 0) {
            crops.remove(index);
            byCrop.remove(cropId(entry));
        }
    }

    public void save(NBTTagCompound nbt) {
        NBTTagList list = new NBTTagList();
        for (ItemStack entry : crops) {
            NBTTagCompound tag = entry.writeToNBT(new NBTTagCompound());
            tag.setInteger("Count", entry.stackSize);
            list.appendTag(tag);
        }
        nbt.setTag(INVENTORY_TAG, list);
    }

    public void load(NBTTagCompound nbt) {
        clear();
        NBTTagList list = nbt.getTagList(INVENTORY_TAG, 10);
        for (int i = 0; i < list.tagCount(); i++) {
            NBTTagCompound tag = list.getCompoundTagAt(i);
            int count = tag.getInteger("Count");
            ItemStack seed = ItemStack.loadItemStackFromNBT(tag);
            if (seed == null || count <= 0) continue;
            seed.stackSize = count;
            add(seed);
        }
    }

    public void clear() {
        crops.clear();
        byCrop.clear();
    }

}
