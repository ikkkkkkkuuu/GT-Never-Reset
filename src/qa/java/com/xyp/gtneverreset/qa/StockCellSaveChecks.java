package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;

import com.xyp.gtneverreset.common.me.stockio.StockIOLogic;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.storage.IMEInventoryHandler;
import appeng.api.storage.StorageChannel;
import appeng.api.storage.data.IAEItemStack;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;

/** Compare AE's normal 64k cell with an identical cell written inside the stock IO recycling scope. */
@Mod(
    modid = "gtnrstockcellsaveqa",
    name = "Stock IO cell save checks",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class StockCellSaveChecks {

    private final ItemStack[] keys = { new ItemStack(Items.apple), new ItemStack(Items.dye, 1, 3),
        new ItemStack(Items.dye, 1, 11), tagged(1), tagged(2) };
    private final long[] amounts = new long[keys.length];
    private ThreadLocal<Boolean> recycling;
    private ItemStack reference, test;
    private IMEInventoryHandler<IAEItemStack> nativeCell, stockCell;
    private int steps;

    @Mod.EventHandler
    @SuppressWarnings("unchecked")
    public void start(FMLServerStartedEvent event) throws Exception {
        Path result = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            var field = StockIOLogic.class.getDeclaredField("recycling");
            field.setAccessible(true);
            recycling = (ThreadLocal<Boolean>) field.get(null);
            require(!Boolean.TRUE.equals(recycling.get()), "unexpected recycling scope");
            reference = AEApi.instance()
                .definitions()
                .items()
                .cell64k()
                .maybeStack(1)
                .get();
            test = reference.copy();
            nativeCell = open(reference);
            stockCell = open(test);
            transfer(0, 128);
            transfer(1, 256);
            transfer(2, 256);
            var unchanged = test.getTagCompound()
                .getCompoundTag("#0");
            if (unchanged.getShort("Damage") == 0) unchanged = test.getTagCompound()
                .getCompoundTag("#1");
            var originalCount = unchanged.getTag("Cnt");
            transfer(0, 1);
            require(originalCount != null && unchanged.getTag("Cnt") == originalCount, "unchanged entry rewritten");
            // Swap equal amounts with different metadata, regardless of the cell's internal slot order.
            for (ItemStack disk : new ItemStack[] { reference, test }) {
                var tag = disk.getTagCompound();
                String first = tag.getCompoundTag("#0")
                    .getShort("Damage") == 0 ? "#1" : "#0";
                String last = tag.getCompoundTag("#2")
                    .getShort("Damage") == 0 ? "#1" : "#2";
                var saved = tag.getCompoundTag(first);
                tag.setTag(first, tag.getCompoundTag(last));
                tag.setTag(last, saved);
            }
            transfer(0, 10);
            // Corrupt the numeric type without changing the value of an untouched entry.
            for (ItemStack disk : new ItemStack[] { reference, test }) {
                var tag = disk.getTagCompound();
                var dye = tag.getCompoundTag("#0");
                if (dye.getShort("Damage") == 0) dye = tag.getCompoundTag("#1");
                dye.setInteger("Cnt", (int) dye.getLong("Cnt"));
            }
            transfer(0, 1);
            transfer(3, 9);
            transfer(4, 9);
            transfer(1, -256);
            transfer(1, 65537);
            transfer(3, -9);
            transfer(4, -1);
            for (int i = 0; i < keys.length; i++) {
                if (amounts[i] > 0) transfer(i, -amounts[i]);
            }
            Files
                .writeString(result, "PASS\n64k cell NBT and reloaded inventory matched after " + steps + " changes\n");
        } catch (Throwable failure) {
            failure.printStackTrace();
            Files.writeString(result, "FAIL\nstep=" + steps + " " + failure);
        } finally {
            MinecraftServer.getServer()
                .initiateShutdown();
        }
    }

    private void transfer(int key, long delta) {
        steps++;
        apply(nativeCell, key, delta);
        recycling.set(true);
        try {
            apply(stockCell, key, delta);
        } finally {
            recycling.remove();
        }
        amounts[key] += delta;
        require(ItemStack.areItemStackTagsEqual(reference, test), "cell NBT mismatch at " + steps);
        var saved = (NBTTagCompound) test.writeToNBT(new NBTTagCompound())
            .copy();
        var reloaded = open(ItemStack.loadItemStackFromNBT(saved));
        var list = reloaded.getAvailableItems(
            AEApi.instance()
                .storage()
                .createItemList());
        int types = 0;
        for (int i = 0; i < keys.length; i++) {
            var item = list.findPrecise(AEItemStack.create(keys[i]));
            require((item == null ? 0 : item.getStackSize()) == amounts[i], "reloaded quantity at " + steps + "/" + i);
            if (amounts[i] > 0) types++;
        }
        require(list.size() == types, "unexpected types after reload");
    }

    private void apply(IMEInventoryHandler<IAEItemStack> cell, int key, long delta) {
        var stack = AEItemStack.create(keys[key])
            .setStackSize(Math.abs(delta));
        if (delta > 0) {
            require(cell.injectItems(stack, Actionable.MODULATE, null) == null, "incomplete insertion");
        } else {
            var extracted = cell.extractItems(stack, Actionable.MODULATE, null);
            require(extracted != null && extracted.getStackSize() == -delta, "incomplete extraction");
        }
    }

    @SuppressWarnings("unchecked")
    private static IMEInventoryHandler<IAEItemStack> open(ItemStack disk) {
        return AEApi.instance()
            .registries()
            .cell()
            .getCellInventory(disk, null, StorageChannel.ITEMS);
    }

    private static ItemStack tagged(int variant) {
        var item = new ItemStack(Items.dye, 1, 3);
        var tag = new NBTTagCompound();
        tag.setInteger("variant", variant);
        item.setTagCompound(tag);
        return item;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
