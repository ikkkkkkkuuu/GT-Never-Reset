package com.xyp.gtneverreset.common.me.stockio;

import java.util.Arrays;
import java.util.function.Predicate;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.common.util.Constants.NBT;

public final class StockingSlotMigration {

    private static final String SLOT_MARKS = "superStorageSlots";
    private static final String SLOT_INDEX = "index";

    private StockingSlotMigration() {}

    /**
     * Retains the marks already within capacity, then moves legacy marks into the remaining slots in ascending order.
     * The original NBT is reused when it has no valid high mark.
     */
    public static NBTTagCompound fit(NBTTagCompound configuration, int previousSlotCount, int slotCount,
        String restockSettingsTag, String restockIndexKey, Predicate<NBTTagCompound> isValidMark) {
        if (configuration == null || slotCount >= previousSlotCount) return configuration;
        NBTTagList marks = configuration.getTagList(SLOT_MARKS, NBT.TAG_COMPOUND);
        if (!hasLegacyMarks(marks, previousSlotCount, slotCount, isValidMark)) return configuration;

        NBTTagCompound migrated = (NBTTagCompound) configuration.copy();
        NBTTagCompound[] marksByIndex = indexMarks(
            migrated.getTagList(SLOT_MARKS, NBT.TAG_COMPOUND),
            previousSlotCount,
            isValidMark);
        int[] destinations = new int[previousSlotCount];
        Arrays.fill(destinations, -1);
        NBTTagList retained = new NBTTagList();
        for (int index = 0; index < slotCount; index++) {
            if (marksByIndex[index] != null) {
                retained.appendTag(marksByIndex[index]);
                destinations[index] = index;
            }
        }

        int nextFree = 0;
        for (int index = slotCount; index < previousSlotCount; index++) {
            NBTTagCompound mark = marksByIndex[index];
            if (mark == null) continue;
            while (nextFree < slotCount && marksByIndex[nextFree] != null) nextFree++;
            if (nextFree == slotCount) break;
            mark.setInteger(SLOT_INDEX, nextFree);
            retained.appendTag(mark);
            destinations[index] = nextFree++;
        }
        migrated.setTag(SLOT_MARKS, retained);
        if (migrated.hasKey(restockSettingsTag, NBT.TAG_LIST)) {
            NBTTagList restock = migrated.getTagList(restockSettingsTag, NBT.TAG_COMPOUND);
            migrated.setTag(restockSettingsTag, relocateRestock(restock, restockIndexKey, destinations));
        }
        return migrated;
    }

    private static boolean hasLegacyMarks(NBTTagList marks, int previousSlotCount, int slotCount,
        Predicate<NBTTagCompound> isValidMark) {
        for (int i = 0; i < marks.tagCount(); i++) {
            NBTTagCompound entry = marks.getCompoundTagAt(i);
            if (readIndex(entry, SLOT_INDEX, previousSlotCount) >= slotCount && isValidMark.test(entry)) return true;
        }
        return false;
    }

    private static NBTTagCompound[] indexMarks(NBTTagList marks, int previousSlotCount,
        Predicate<NBTTagCompound> isValidMark) {
        NBTTagCompound[] indexed = new NBTTagCompound[previousSlotCount];
        for (int i = 0; i < marks.tagCount(); i++) {
            NBTTagCompound entry = marks.getCompoundTagAt(i);
            int index = readIndex(entry, SLOT_INDEX, previousSlotCount);
            if (index >= 0 && isValidMark.test(entry)) indexed[index] = entry;
        }
        return indexed;
    }

    private static NBTTagList relocateRestock(NBTTagList restock, String indexKey, int[] destinations) {
        NBTTagList retained = new NBTTagList();
        for (int i = 0; i < restock.tagCount(); i++) {
            NBTTagCompound entry = restock.getCompoundTagAt(i);
            int index = readIndex(entry, indexKey, destinations.length);
            if (index < 0 || destinations[index] < 0) continue;
            entry.setInteger(indexKey, destinations[index]);
            retained.appendTag(entry);
        }
        return retained;
    }

    private static int readIndex(NBTTagCompound entry, String key, int limit) {
        if (!entry.hasKey(key, NBT.TAG_INT)) return -1;
        int index = entry.getInteger(key);
        return index >= 0 && index < limit ? index : -1;
    }
}
