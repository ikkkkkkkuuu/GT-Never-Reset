package com.xyp.gtneverreset.common.me.stockio;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants.NBT;

public final class StockingSlotMigrationContracts {

    private static final int LEGACY_CAPACITY = 900;
    private static final int CAPACITY = 48;
    private static final String MARKS = "superStorageSlots";

    public static void main(String[] args) {
        checkRelocation("item", "itemRestockSettings", "index");
        checkRelocation("fluid", "fluidRequestTargets", "slot");
        checkOverflow();
        checkUnchangedValidInput();
        System.out.println("Stocking slot migration contracts passed");
    }

    private static void checkRelocation(String markKey, String restockTag, String restockIndex) {
        NBTTagCompound input = new NBTTagCompound();
        input.setString("machineSetting", "keep me");
        NBTTagList marks = new NBTTagList();
        marks.appendTag(mark(899, markKey));
        marks.appendTag(mark(47, markKey));
        marks.appendTag(mark(0, markKey));
        marks.appendTag(mark(48, markKey));
        marks.appendTag(mark(700, "invalidMark"));
        marks.appendTag(mark(900, markKey));
        NBTTagCompound missingIndex = mark(17, markKey);
        missingIndex.removeTag("index");
        marks.appendTag(missingIndex);
        input.setTag(MARKS, marks);

        NBTTagList settings = new NBTTagList();
        settings.appendTag(setting(899, restockIndex));
        settings.appendTag(setting(48, restockIndex));
        settings.appendTag(setting(47, restockIndex));
        settings.appendTag(setting(2, restockIndex));
        settings.appendTag(setting(700, restockIndex));
        NBTTagCompound invalidSetting = setting(0, restockIndex);
        invalidSetting.setString(restockIndex, "0");
        settings.appendTag(invalidSetting);
        input.setTag(restockTag, settings);

        NBTTagCompound before = (NBTTagCompound) input.copy();
        NBTTagCompound migrated = migrate(input, markKey, restockTag, restockIndex);
        require(migrated != input && input.equals(before), "migration changed a source configuration");
        require(migrated.getString("machineSetting").equals("keep me"), "unrelated settings were lost");

        Map<Integer, Long> quantities = readAmounts(migrated, MARKS, "index", "reserve");
        require(quantities.equals(Map.of(0, 10_000_000_000L, 1, 10_000_000_048L, 2, 10_000_000_899L,
            47, 10_000_000_047L)), "valid marks and their policies did not move to the expected slots");
        Map<Integer, Long> targets = readAmounts(migrated, restockTag, restockIndex, "target");
        require(targets.equals(Map.of(1, 20_000_000_048L, 2, 20_000_000_899L, 47, 20_000_000_047L)),
            "a restock entry lost its original mark or was assigned to a replacement mark");
        require(migrate(migrated, markKey, restockTag, restockIndex) == migrated, "migration was not idempotent");
    }

    private static void checkOverflow() {
        NBTTagCompound input = new NBTTagCompound();
        NBTTagList marks = new NBTTagList();
        marks.appendTag(mark(899, "item"));
        for (int i = 0; i < CAPACITY - 1; i++) marks.appendTag(mark(i, "item"));
        marks.appendTag(mark(48, "item"));
        input.setTag(MARKS, marks);
        NBTTagList restock = new NBTTagList();
        restock.appendTag(setting(48, "index"));
        restock.appendTag(setting(899, "index"));
        input.setTag("itemRestockSettings", restock);

        NBTTagCompound migrated = migrate(input, "item", "itemRestockSettings", "index");
        Map<Integer, Long> quantities = readAmounts(migrated, MARKS, "index", "reserve");
        require(quantities.size() == CAPACITY && quantities.get(47) == 10_000_000_048L,
            "overflow did not retain the earliest legacy mark");
        Map<Integer, Long> targets = readAmounts(migrated, "itemRestockSettings", "index", "target");
        require(targets.equals(Map.of(47, 20_000_000_048L)), "restock settings survived a discarded mark");
    }

    private static void checkUnchangedValidInput() {
        NBTTagCompound input = new NBTTagCompound();
        NBTTagList marks = new NBTTagList();
        marks.appendTag(mark(0, "item"));
        marks.appendTag(mark(50, "invalidMark"));
        marks.appendTag(mark(900, "item"));
        input.setTag(MARKS, marks);
        require(migrate(input, "item", "itemRestockSettings", "index") == input,
            "no valid legacy mark should leave original NBT untouched");
        require(migrate(null, "item", "itemRestockSettings", "index") == null, "null input was changed");
    }

    private static NBTTagCompound migrate(NBTTagCompound input, String markKey, String restockTag,
        String restockIndex) {
        return StockingSlotMigration.fit(
            input,
            LEGACY_CAPACITY,
            CAPACITY,
            restockTag,
            restockIndex,
            mark -> mark.hasKey(markKey, NBT.TAG_COMPOUND));
    }

    private static NBTTagCompound mark(int index, String markKey) {
        NBTTagCompound mark = new NBTTagCompound();
        mark.setInteger("index", index);
        NBTTagCompound item = new NBTTagCompound();
        item.setInteger("identity", index);
        mark.setTag(markKey, item);
        mark.setLong("reserve", 10_000_000_000L + index);
        return mark;
    }

    private static NBTTagCompound setting(int index, String key) {
        NBTTagCompound setting = new NBTTagCompound();
        setting.setInteger(key, index);
        setting.setLong("target", 20_000_000_000L + index);
        return setting;
    }

    private static Map<Integer, Long> readAmounts(NBTTagCompound data, String listKey, String indexKey,
        String amountKey) {
        Map<Integer, Long> amounts = new HashMap<>();
        NBTTagList entries = data.getTagList(listKey, NBT.TAG_COMPOUND);
        for (int i = 0; i < entries.tagCount(); i++) {
            NBTTagCompound entry = entries.getCompoundTagAt(i);
            Long previous = amounts.put(entry.getInteger(indexKey), entry.getLong(amountKey));
            require(previous == null, "duplicate slot after migration");
        }
        return amounts;
    }

    private static void require(boolean condition, String detail) {
        if (!condition) throw new AssertionError(detail);
    }
}
