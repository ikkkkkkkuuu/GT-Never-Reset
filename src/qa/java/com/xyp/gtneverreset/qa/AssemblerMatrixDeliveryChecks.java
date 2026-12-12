package com.xyp.gtneverreset.qa;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;

import com.xyp.gtneverreset.api.mixinHelper.LargeInventoryCrafting;
import com.xyp.gtneverreset.common.machine.multiblock.AssemblerMatrix;
import com.xyp.gtneverreset.common.me.DireCraftingPatternDetails;

import appeng.api.config.Actionable;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import appeng.me.helpers.AENetworkProxy;
import appeng.util.inv.MEInventoryCrafting;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.util.shutdown.ShutDownReasonRegistry;

/** Exercise the controller with a fixed ME intake limit and a controllable disconnect. */
@Mod(
    modid = "gtnrmatrixdeliveryqa",
    name = "Assembler Matrix delivery checks",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class AssemblerMatrixDeliveryChecks {

    private long space = 60;
    private long paper, books;
    private boolean online = true;

    @Mod.EventHandler
    public void ready(FMLServerStartedEvent event) throws Exception {
        var server = MinecraftServer.getServer();
        Path output = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            verifyDelivery();
            Files.writeString(output, "PASS\nDelivered " + paper + " paper and " + books + " books exactly once.\n");
        } catch (Throwable failure) {
            Files.writeString(output, "FAIL\n" + failure);
            failure.printStackTrace();
        } finally {
            server.initiateShutdown();
        }
    }

    private void verifyDelivery() {
        var matrix = controller();
        dispatch(matrix, Items.paper, 100);
        require(
            matrix.checkProcessing()
                .wasSuccessful() && matrix.mMaxProgresstime == 1,
            "first batch");
        dispatch(matrix, Items.book, 7);
        matrix.outputAfterRecipe();
        require(paper == 60 && books == 0, "first delivery: paper=" + paper + ", books=" + books);

        matrix.mMaxProgresstime = 0;
        matrix = reload(matrix);
        require(
            matrix.checkProcessing()
                .wasSuccessful() && matrix.usedParallel == 7,
            "only second order can start");
        matrix = reload(matrix);
        require(matrix.mMaxProgresstime == 1 && matrix.usedParallel == 7, "active batch lost on reload");
        online = false;
        matrix.outputAfterRecipe();
        matrix.mMaxProgresstime = 0;
        require(
            !matrix.checkProcessing()
                .wasSuccessful(),
            "offline machine must wait");
        online = true;
        for (int i = 0; i < 3; i++) {
            require(
                !matrix.checkProcessing()
                    .wasSuccessful(),
                "full ME retried production");
        }
        space = 100;
        require(
            !matrix.checkProcessing()
                .wasSuccessful(),
            "retry started another batch");
        require(paper == 100 && books == 7 && matrix.recipesDone == 107, "partial delivery and reconnection");

        dispatch(matrix, Items.book, 3);
        require(
            matrix.checkProcessing()
                .wasSuccessful(),
            "interrupted order");
        matrix.stopMachine(ShutDownReasonRegistry.CRITICAL_NONE);
        matrix.getBaseMetaTileEntity()
            .enableWorking();
        require(
            matrix.checkProcessing()
                .wasSuccessful(),
            "restart interrupted order");
        matrix.outputAfterRecipe();
        require(paper == 100 && books == 10 && matrix.recipesDone == 110, "interruption must not inflate totals");
    }

    private AssemblerMatrix reload(AssemblerMatrix original) {
        var saved = new NBTTagCompound();
        original.saveNBTData(saved);
        var restored = controller();
        restored.loadNBTData(saved);
        restored.mMachine = true;
        restored.machineMode = AssemblerMatrix.MODE_OPERATING;
        return restored;
    }

    private static void dispatch(AssemblerMatrix matrix, Item item, long amount) {
        ItemStack pattern = new ItemStack(Items.paper);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setTag("out", new ItemStack(item).writeToNBT(new NBTTagCompound()));
        pattern.setTagCompound(tag);
        var inventory = new MEInventoryCrafting(null, 3, 3);
        ((LargeInventoryCrafting) inventory).gtnr$setAssemblerSize(amount);
        require(matrix.pushPattern(new DireCraftingPatternDetails(pattern), inventory), "accept order");
    }

    private AssemblerMatrix controller() {
        var loader = getClass().getClassLoader();
        var monitor = Proxy.newProxyInstance(loader, new Class<?>[] { IMEMonitor.class }, (proxy, method, args) -> {
            if (!method.getName()
                .equals("injectItems") || args[1] != Actionable.MODULATE) throw new AssertionError(method);
            require(online, "insertion while offline");
            var stack = (IAEItemStack) args[0];
            long accepted = Math.min(space, stack.getStackSize());
            space -= accepted;
            if (stack.getItem() == Items.paper) paper += accepted;
            else if (stack.getItem() == Items.book) books += accepted;
            else throw new AssertionError(stack);
            return accepted == stack.getStackSize() ? null
                : stack.copy()
                    .setStackSize(stack.getStackSize() - accepted);
        });
        var storage = (IStorageGrid) Proxy
            .newProxyInstance(loader, new Class<?>[] { IStorageGrid.class }, (proxy, method, args) -> {
                if (!method.getName()
                    .equals("getItemInventory")) throw new AssertionError(method);
                return monitor;
            });
        var network = new AENetworkProxy(null, "matrix", null, false) {

            @Override
            public boolean isActive() {
                return online;
            }

            @Override
            public IStorageGrid getStorage() {
                return storage;
            }
        };
        var matrix = new AssemblerMatrix("qa.matrix") {

            @Override
            public AENetworkProxy getProxy() {
                return network;
            }
        };
        var tile = new BaseMetaTileEntity();
        tile.setWorldObj(
            MinecraftServer.getServer()
                .worldServerForDimension(0));
        tile.setMetaTileEntity(matrix);
        matrix.setBaseMetaTileEntity(tile);
        tile.enableWorking();
        matrix.mMachine = true;
        matrix.machineMode = AssemblerMatrix.MODE_OPERATING;
        return matrix;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
