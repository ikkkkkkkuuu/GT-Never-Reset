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
        checkManualSoil(farm);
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
        fern.stackSize = 4;
        ItemStack iron = new ItemStack(Blocks.iron_block, 1);
        ItemStack moreIron = iron.copy();
        ItemStack invalid = new ItemStack(Blocks.dirt);
        boolean hadFertilizer = farm.hasFertilizer;
        require(!inventory.canInsert(farm, fern), "manual insertion bypassed subsoil");
        require(!inventory.canInsert(farm, unknown), "unanalyzed seed accepted");
        require(
            !inventory.insert(farm, List.of(fern, invalid))
                .wasSuccessful(),
            "missing subsoil accepted");
        require(fern.stackSize == 4 && invalid.stackSize == 1 && entries.isEmpty(), "unpaired input changed");
        require(
            inventory.insert(farm, List.of(iron, fern, wheat, otherStats, renamed, moreIron, unknown))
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
            fern.stackSize == 2 && iron.stackSize == 0
                && moreIron.stackSize == 0
                && entries.get(0)
                    .seed().stackSize == 2
                && entries.get(0)
                    .subSoil().stackSize == 2,
            "subsoil allocation was not one to one");
        require(inventory.extractManual(0, 1, false) == null, "manual extraction split a seed and its subsoil");
        require(
            !inventory.canInsert(farm, otherStats) && !inventory.canInsert(farm, renamed),
            "manual duplicate accepted");
        ItemStack topUp = entries.get(1)
            .seed()
            .copy();
        topUp.stackSize = farm.seedCapacity + 3;
        require(
            inventory.insertManual(farm, topUp, true).stackSize == 4 && entries.get(1)
                .seed().stackSize == 1,
            "manual simulation mutated inventory");
        require(
            inventory.insertManual(farm, topUp, false).stackSize == 4 && topUp.stackSize == farm.seedCapacity + 3,
            "manual insertion did not return the excess");
        NBTTagCompound tag = new NBTTagCompound();
        inventory.save(tag);
        inventory.load(tag);
        require(
            entries.size() == 2 && entries.get(1)
                .seed().stackSize == farm.seedCapacity
                && entries.get(0)
                    .subSoil().stackSize == 2,
            "real counts changed during NBT round trip");
        require(
            inventory.extractManual(1, 1, true).stackSize == 1 && entries.get(1)
                .seed().stackSize == farm.seedCapacity,
            "extraction simulation changed inventory");
        require(
            inventory.extractManual(1, 1, false).stackSize == 1 && !inventory.canInsert(farm, otherStats),
            "crop identity was lost on reload");
        ItemStack[] previous = farm.mOutputItems;
        try {
            require(
                inventory.eject(farm)
                    .wasSuccessful(),
                "pair ejection failed");
            require(
                entries.size() == 1 && farm.mOutputItems.length == 2
                    && farm.mOutputItems[0].stackSize == 2
                    && ItemStack.areItemStackTagsEqual(farm.mOutputItems[0], fern)
                    && farm.mOutputItems[1].stackSize == 2
                    && farm.mOutputItems[1].isItemEqual(iron),
                "ejection did not return the two real pairs");
        } finally {
            farm.mOutputItems = previous;
        }
        inventory.clear();
        require(
            inventory.insertManual(farm, otherStats, false) == null && entries.size() == 1,
            "clearing left a stale crop conflict");
    }

    private static void checkManualSoil(MTEIndustrialFarm farm) {
        MixedFarmInventory inventory = new MixedFarmInventory();
        ItemStack fern = CropsNHCrops.Ferrofern.getSeedItem(SeedStats.DEFAULT_ANALYZED);
        fern.stackSize = 5;
        ItemStack previous = bufferedSoil(farm);
        try {
            farm.setSubSoilStack(new ItemStack(Blocks.dirt));
            require(
                !inventory.canInsert(farm, fern) && inventory.insertManual(farm, fern, false) == fern
                    && bufferedSoil(farm).stackSize == 1
                    && inventory.entries()
                        .isEmpty(),
                "wrong manual subsoil consumed");
            farm.setSubSoilStack(new ItemStack(Blocks.iron_block, 3));
            require(
                inventory.canInsert(farm, fern) && inventory.insertManual(farm, fern, true).stackSize == 2
                    && bufferedSoil(farm).stackSize == 3
                    && inventory.entries()
                        .isEmpty(),
                "manual pairing simulation mutated inventory");
            ItemStack remaining = inventory.insertManual(farm, fern, false);
            require(
                remaining.stackSize == 2 && fern.stackSize == 5 && bufferedSoil(farm) == null,
                "manual insertion was not limited by available subsoil");
            var entry = inventory.entries()
                .get(0);
            require(entry.seed().stackSize == 3 && entry.subSoil().stackSize == 3, "incorrect manual pair count");
            farm.setSubSoilStack(new ItemStack(Blocks.iron_block, 4).setStackDisplayName("Different"));
            require(
                !inventory.canInsert(farm, remaining) && inventory.insertManual(farm, remaining, false) == remaining
                    && bufferedSoil(farm).stackSize == 4,
                "different subsoil tags merged");
            farm.setSubSoilStack(new ItemStack(Blocks.iron_block, 4));
            require(
                inventory.insertManual(farm, remaining, false) == null && bufferedSoil(farm).stackSize == 2
                    && entry.seed().stackSize == 5
                    && entry.subSoil().stackSize == 5,
                "subsoil excess not retained");
            ItemStack wheat = CropsNHCrops.Wheat.getSeedItem(SeedStats.DEFAULT_ANALYZED);
            require(
                inventory.insertManual(farm, wheat, false) == null && bufferedSoil(farm).stackSize == 2,
                "ordinary seeds consumed buffered subsoil");
        } finally {
            farm.setSubSoilStack(previous);
        }
    }

    private static ItemStack bufferedSoil(MTEIndustrialFarm farm) {
        return farm.ifStackHandler.getStackInSlot(MTEIndustrialFarm.SLOT_SUB_SOIL);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
