package com.xyp.gtneverreset.qa;

import java.lang.reflect.Proxy;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;

import com.xyp.gtneverreset.api.mixinHelper.LargeInventoryCrafting;
import com.xyp.gtneverreset.common.machine.multiblock.AssemblerMatrix;
import com.xyp.gtneverreset.common.me.DireCraftingPatternDetails;

import appeng.api.config.Actionable;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import appeng.me.helpers.AENetworkProxy;
import appeng.util.inv.MEInventoryCrafting;
import cn.dancingsnow.neoecoae.platform.ae2.crafting.ECONativeBatchDispatch;
import cn.dancingsnow.neoecoae.platform.ae2.crafting.NativePatternDetails;
import cn.dancingsnow.neoecoae.platform.ae2.key.AEItemKey;
import cn.dancingsnow.neoecoae.platform.ae2.key.KeyCounter;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import gregtech.api.metatileentity.BaseMetaTileEntity;

@Mod(
    modid = "gtnrmatrixdispatchqa",
    name = "Neo ECO matrix dispatch checks",
    version = "1",
    dependencies = "required-after:gtneverreset;required-after:neoecoae;after:sciencenotleisure")
public final class MatrixDispatchChecks {

    private final StringBuilder report = new StringBuilder();
    private long supplied, multiplier, paper, buckets;

    @Mod.EventHandler
    public void ready(FMLServerStartedEvent event) throws Exception {
        var output = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            report.append("GTNL=")
                .append(Loader.isModLoaded("sciencenotleisure"))
                .append('\n');
            if (Loader.isModLoaded("sciencenotleisure") != Boolean.getBoolean("matrix.qa.gtnl"))
                throw new AssertionError("unexpected GTNL installation");
            verify(1);
            verify(64);
            Files.writeString(output, "PASS\n" + report);
        } catch (Throwable failure) {
            Files.writeString(output, "FAIL\n" + report + failure);
            failure.printStackTrace();
        } finally {
            MinecraftServer.getServer()
                .initiateShutdown();
        }
    }

    private void verify(long copies) {
        supplied = multiplier = paper = buckets = 0;
        var matrix = controller();
        var input = new ItemStack(Items.water_bucket);
        var pattern = new ItemStack(Items.paper);
        var tag = new NBTTagCompound();
        var slots = new NBTTagList();
        slots.appendTag(input.writeToNBT(new NBTTagCompound()));
        tag.setTag("in", slots);
        tag.setTag("out", new ItemStack(Items.paper).writeToNBT(new NBTTagCompound()));
        pattern.setTagCompound(tag);
        var published = NativePatternDetails.capture(
            new DireCraftingPatternDetails(pattern),
            matrix.getBaseMetaTileEntity()
                .getWorld(),
            List.of());
        var ingredients = new KeyCounter();
        ingredients.add(AEItemKey.of(input), copies);
        var visit = ECONativeBatchDispatch.dispatch(matrix, published, new KeyCounter[] { ingredients }, copies);
        report.append("copies=")
            .append(copies)
            .append(" visit=")
            .append(visit)
            .append(" input=")
            .append(supplied)
            .append(" cleared=")
            .append(ingredients.isEmpty())
            .append(" GTNR multiplier=")
            .append(multiplier);
        if (visit != ECONativeBatchDispatch.Visit.FULL || !ingredients.isEmpty() || supplied != copies)
            throw new AssertionError("ECO did not transfer the requested batch");
        if (!matrix.checkProcessing()
            .wasSuccessful()) throw new AssertionError("matrix failed to start");
        matrix.outputAfterRecipe();
        report.append(" produced=")
            .append(paper)
            .append(" returned=")
            .append(buckets)
            .append('\n');
        if (paper != copies || buckets != copies)
            throw new AssertionError("matrix output or container return mismatch");
    }

    private AssemblerMatrix controller() {
        var loader = getClass().getClassLoader();
        var monitor = Proxy.newProxyInstance(loader, new Class<?>[] { IMEMonitor.class }, (proxy, method, args) -> {
            if (!method.getName()
                .equals("injectItems") || args[1] != Actionable.MODULATE) throw new AssertionError(method);
            var stack = (IAEItemStack) args[0];
            long accepted = stack.getStackSize();
            if (stack.getItem() == Items.paper) paper += accepted;
            else if (stack.getItem() == Items.bucket) buckets += accepted;
            else throw new AssertionError(stack);
            return null;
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
                return true;
            }

            @Override
            public IStorageGrid getStorage() {
                return storage;
            }
        };
        var matrix = new AssemblerMatrix("qa.matrix") {

            @Override
            public boolean pushPattern(ICraftingPatternDetails details, InventoryCrafting table) {
                supplied = ((MEInventoryCrafting) table).getAEStackInSlot(0)
                    .getStackSize();
                multiplier = ((LargeInventoryCrafting) table).gtnr$getAssemblerSize();
                return super.pushPattern(details, table);
            }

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
}
