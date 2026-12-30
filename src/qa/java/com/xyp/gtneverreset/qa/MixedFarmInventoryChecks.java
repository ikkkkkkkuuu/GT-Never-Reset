package com.xyp.gtneverreset.qa;

import java.util.List;

import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;

import com.gtnewhorizon.cropsnh.api.CropsNHCrops;
import com.gtnewhorizon.cropsnh.farming.SeedStats;
import com.gtnewhorizon.cropsnh.reference.Names;
import com.gtnewhorizon.cropsnh.tileentity.multi.MTEIndustrialFarm;
import com.xyp.gtneverreset.common.machine.multiblock.crop.MixedFarmInventory;

public final class MixedFarmInventoryChecks {

    private MixedFarmInventoryChecks() {}

    public static void run(MTEIndustrialFarm farm) {
        MixedFarmInventory inventory = new MixedFarmInventory();
        var entries = inventory.entries();
        ItemStack wheat = CropsNHCrops.Wheat.getSeedItem(SeedStats.DEFAULT_ANALYZED);
        ItemStack otherStats = wheat.copy();
        otherStats.getTagCompound()
            .setByte(Names.NBT.gain, (byte) 12);
        ItemStack renamed = wheat.copy()
            .setStackDisplayName("Wheat");
        ItemStack unknown = wheat.copy();
        unknown.getTagCompound()
            .setBoolean(Names.NBT.analyzed, false);
        ItemStack fern = CropsNHCrops.Ferrofern.getSeedItem(SeedStats.DEFAULT_ANALYZED);
        ItemStack iron = new ItemStack(Blocks.iron_block, 3);
        boolean hadFertilizer = farm.hasFertilizer;
        require(!inventory.canInsert(farm, unknown), "unanalyzed seed accepted");
        require(
            inventory.canInsert(farm, fern) && inventory.insertManual(farm, fern, true) == null && entries.isEmpty(),
            "manual ferrofern simulation failed");
        require(
            inventory.insertManual(farm, fern, false) == null && entries.size() == 1,
            "manual ferrofern insertion required iron");
        require(
            ItemStack.areItemStacksEqual(fern, inventory.extractManual(0, 1, false)) && entries.isEmpty(),
            "manual ferrofern extraction failed");
        ItemStack firstBatch = fern.copy();
        firstBatch.stackSize = 4;
        require(
            inventory.insert(farm, List.of(firstBatch))
                .wasSuccessful() && firstBatch.stackSize == 0,
            "bus insertion required iron");
        require(
            inventory.insert(farm, List.of(iron, fern, wheat, otherStats, renamed, unknown))
                .wasSuccessful(),
            "mixed insertion failed");
        require(farm.hasFertilizer == hadFertilizer, "insertion changed actual fertilizer state");
        require(
            entries.size() == 2 && wheat.stackSize == 0
                && otherStats.stackSize == 1
                && renamed.stackSize == 1
                && unknown.stackSize == 1,
            "same-crop NBT conflict or unanalyzed seed consumed");
        require(
            fern.stackSize == 0 && iron.stackSize == 3 && entries.get(0).stackSize == 5,
            "bus insertion consumed iron or lost ferrofern seeds");
        require(
            !inventory.canInsert(farm, otherStats) && !inventory.canInsert(farm, renamed),
            "manual duplicate accepted");
        ItemStack topUp = entries.get(1)
            .copy();
        topUp.stackSize = farm.seedCapacity + 3;
        require(
            inventory.insertManual(farm, topUp, true).stackSize == 4 && entries.get(1).stackSize == 1,
            "manual simulation mutated inventory");
        require(
            inventory.insertManual(farm, topUp, false).stackSize == 4 && topUp.stackSize == farm.seedCapacity + 3,
            "manual insertion did not return the excess");
        NBTTagCompound tag = new NBTTagCompound();
        inventory.save(tag);
        inventory.load(tag);
        require(
            entries.size() == 2 && entries.get(1).stackSize == farm.seedCapacity && entries.get(0).stackSize == 5,
            "real counts changed during NBT round trip");
        require(
            inventory.extractManual(1, 1, true).stackSize == 1 && entries.get(1).stackSize == farm.seedCapacity,
            "extraction simulation changed inventory");
        require(
            inventory.extractManual(1, 1, false).stackSize == 1 && !inventory.canInsert(farm, otherStats),
            "crop identity was lost on reload");
        ItemStack[] previous = farm.mOutputItems;
        try {
            require(
                inventory.eject(farm)
                    .wasSuccessful(),
                "seed ejection failed");
            require(
                entries.size() == 1 && farm.mOutputItems.length == 1
                    && farm.mOutputItems[0].stackSize == 5
                    && farm.mOutputItems[0].isItemEqual(fern)
                    && ItemStack.areItemStackTagsEqual(farm.mOutputItems[0], fern),
                "ejection did not return exactly the five real seeds");
        } finally {
            farm.mOutputItems = previous;
        }
        inventory.clear();
        require(
            inventory.insertManual(farm, otherStats, false) == null && entries.size() == 1,
            "clearing left a stale crop conflict");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
