package com.xyp.gtneverreset.qa;

import java.lang.management.ManagementFactory;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import net.minecraft.block.Block;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.sun.management.ThreadMXBean;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityStockIOInterface;
import com.xyp.gtneverreset.common.wand.UniversalWandAccelerationHandler;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.networking.security.MachineSource;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import appeng.tile.storage.TileDrive;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.recipe.RecipeMaps;

// Run with run-machine-stress.init.gradle and
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/StockWandJointChecks.java
@Mod(
    modid = "stockwandjointqa",
    name = "GT Stock Wand Integration Check",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class StockWandJointChecks {

    private static final int WARMUP = 5;
    private static final int ROUNDS = 11;
    private static final int RATE = 1024;
    private static final long RESERVE = 123;
    private static final int COUNT = (WARMUP + ROUNDS) * RATE;
    private static final int Y = 102;
    private static final int Z = 6;

    private final StringBuilder report = new StringBuilder();
    private final Item[] products = { Items.apple, Items.book, Items.feather, Items.ender_eye };
    private BaseMetaTileEntity tile;
    private TileEntityStockIOInterface stock;
    private MTEBasicMachine machine;
    private IMEMonitor<IAEItemStack> monitor;
    private MachineSource source;
    private int started;
    private boolean done;

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent event) throws Exception {
        if (done || event.phase != TickEvent.Phase.END) return;
        MinecraftServer server = MinecraftServer.getServer();
        if (server.getTickCounter() < 20) return;
        Path result = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            if (stock == null) {
                setup(server.worldServerForDimension(0));
                started = server.getTickCounter();
                return;
            }
            if (server.getTickCounter() - started < 30 || !stock.getLogic()
                .isOnline()) {
                require(server.getTickCounter() - started < 350, "stock ME did not boot");
                return;
            }
            monitor = stock.getProxy()
                .getStorage()
                .getItemInventory();
            source = new MachineSource(stock);
            if (monitor.injectItems(AEItemStack.create(new ItemStack(Items.name_tag)), Actionable.SIMULATE, source)
                != null) {
                require(server.getTickCounter() - started < 350, "storage cell did not activate");
                return;
            }
            runTest();
            Files.writeString(result, "PASS\n" + report);
        } catch (Throwable failure) {
            failure.printStackTrace();
            Files.writeString(result, "FAIL\n" + report + failure);
        }
        done = true;
        server.initiateShutdown();
    }

    private void setup(World world) {
        for (int x = 4; x <= 7; x++) world.setBlockToAir(x, Y, Z);
        var defs = AEApi.instance()
            .definitions();
        place(
            world,
            7,
            defs.blocks()
                .energyCellCreative()
                .maybeStack(1)
                .get());
        place(
            world,
            6,
            defs.blocks()
                .drive()
                .maybeStack(1)
                .get());
        TileDrive drive = (TileDrive) world.getTileEntity(6, Y, Z);
        drive.getInternalInventory()
            .setInventorySlotContents(
                0,
                defs.items()
                    .cell64k()
                    .maybeStack(1)
                    .get());
        place(world, 5, GTNRItemList.StockIOInterface.get(1));
        stock = (TileEntityStockIOInterface) world.getTileEntity(5, Y, Z);
        stock.setTargetSide(ForgeDirection.WEST);
        world.setBlock(4, Y, Z, GregTechAPI.sBlockMachines, 0, 3);
        tile = (BaseMetaTileEntity) world.getTileEntity(4, Y, Z);
        tile.setInitialValuesAsNBT(
            null,
            (short) ItemList.Machine_LV_Centrifuge.get(1)
                .getItemDamage());
        tile.setFrontFacing(ForgeDirection.NORTH);
        tile.enableWorking();
        machine = (MTEBasicMachine) tile.getMetaTileEntity();
        require(machine.mOutputItems.length >= products.length, "need four centrifuge outputs");
        ItemStack[] outputs = new ItemStack[products.length];
        for (int i = 0; i < products.length; i++) outputs[i] = new ItemStack(products[i]);
        require(
            !GTValues.RA.stdBuilder()
                .itemInputs(new ItemStack(Items.name_tag))
                .itemOutputs(outputs)
                .duration(1)
                .eut(8)
                .addTo(RecipeMaps.centrifugeRecipes)
                .isEmpty(),
            "test recipe rejected");
        report.append("StockIO full block plus LV centrifuge and powered AE drive 64k registered\n");
    }

    private static void place(World world, int x, ItemStack stack) {
        require(
            world.setBlock(x, Y, Z, Block.getBlockFromItem(stack.getItem()), stack.getItemDamage(), 3),
            "place x=" + x);
    }

    private void runTest() throws Exception {
        var logic = stock.getLogic();
        require(
            stock.getTarget() == tile && logic.isOnline() && logic.isEnabled() && logic.isRecycle(),
            "stock target");
        require(machine.getRecipeMap() == RecipeMaps.centrifugeRecipes, "incorrect native recipe map");
        require(
            tile.canExtractItem(machine.getOutputSlot(), new ItemStack(products[0]), ForgeDirection.EAST.ordinal()),
            "output side");
        logic.setItemFilter(899, new ItemStack(Items.name_tag));
        logic.getPolicy(false, 899).reserve = RESERVE;
        logic.getPolicy(false, 899).batch = 1;
        logic.setFixedMode(true);
        logic.setLimitedMode(true);
        IAEItemStack input = AEItemStack.create(new ItemStack(Items.name_tag))
            .setStackSize(COUNT + RESERVE);
        require(monitor.injectItems(input, Actionable.MODULATE, source) == null, "seed inputs");
        require(amount(Items.name_tag) == COUNT + RESERVE, "wrong initial balance");
        tile.enableWorking();
        tile.setStoredEU(machine.maxEUStore());
        long originalEU = tile.getStoredEU();
        int outcome = machine.checkRecipe();
        report.append("native=")
            .append(
                machine.getClass()
                    .getName())
            .append(" outputs=")
            .append(machine.mOutputItems.length)
            .append(" result=")
            .append(outcome)
            .append(" duration=")
            .append(machine.mMaxProgresstime)
            .append(" EUt=")
            .append(machine.mEUt)
            .append(" EU=")
            .append(originalEU)
            .append("\n");
        require(outcome == 2 && machine.mMaxProgresstime == 1 && machine.mProgresstime == 0, "initial native lookup");
        require(amount(Items.name_tag) == COUNT + RESERVE - 1, "initial recipe not debited from ME");
        tile.setActive(true);

        Method boost = UniversalWandAccelerationHandler.class
            .getDeclaredMethod("accelerateGt", IGregTechTileEntity.class, TileEntity.class, int.class);
        boost.setAccessible(true);
        ThreadMXBean bean = ManagementFactory.getPlatformMXBean(ThreadMXBean.class);
        long[] timings = new long[ROUNDS];
        long[] bytes = new long[ROUNDS];
        for (int round = -WARMUP; round < ROUNDS; round++) {
            long before = bean.getCurrentThreadAllocatedBytes();
            long start = System.nanoTime();
            Object success = boost.invoke(null, tile, tile, RATE);
            long elapsed = System.nanoTime() - start;
            long allocated = bean.getCurrentThreadAllocatedBytes() - before;
            if (round >= 0) {
                timings[round] = elapsed;
                bytes[round] = allocated;
            }

            int doneCount = (round + WARMUP + 1) * RATE;
            // The next recipe is already paid for unless only the protected reserve remains.
            long expectedInput = RESERVE + Math.max(0, COUNT - doneCount - 1);
            report.append("round=")
                .append(round)
                .append(" input=")
                .append(amount(Items.name_tag))
                .append(" outputs=");
            for (Item item : products) report.append(amount(item))
                .append(' ');
            report.append(" pending=")
                .append(logic.hasPending())
                .append(" next=")
                .append(machine.mMaxProgresstime)
                .append(" EU=")
                .append(tile.getStoredEU())
                .append(" ns=")
                .append(elapsed)
                .append(" bytes=")
                .append(allocated)
                .append("\n");
            require(Boolean.TRUE.equals(success), "boost rejected");
            require(
                !UniversalWandAccelerationHandler.isCompletingRecipe(tile)
                    && !UniversalWandAccelerationHandler.isUpdating(tile),
                "scope leak");
            require(!logic.hasPending(), "pending output");
            require(amount(Items.name_tag) == expectedInput, "input discrepancy");
            for (Item item : products) require(amount(item) == doneCount, "output discrepancy");
            for (int i = 0; i < machine.mOutputItems.length; i++) {
                require(tile.getStackInSlot(machine.getOutputSlot() + i) == null, "uncollected product");
            }
            require(tile.getStoredEU() == originalEU, "completion consumed GT energy");
        }
        require(machine.mMaxProgresstime == 0 && amount(Items.name_tag) == RESERVE, "reserve violated");
        require(machine.checkRecipe() != 2, "restarted against reserved input");
        Arrays.sort(bytes);
        Arrays.sort(timings);
        report.append("PASS completions=")
            .append(COUNT)
            .append(" reserved=")
            .append(RESERVE)
            .append(" products=")
            .append(products.length * COUNT)
            .append(" n=")
            .append(ROUNDS)
            .append(" median_ns_per_1024=")
            .append(timings[ROUNDS / 2])
            .append(" median_bytes_per_1024=")
            .append(bytes[ROUNDS / 2])
            .append("\n");
        System.out.println("[stock-wand] " + report);
    }

    private long amount(Item item) {
        IAEItemStack stack = monitor.extractItems(
            AEItemStack.create(new ItemStack(item))
                .setStackSize(Long.MAX_VALUE),
            Actionable.SIMULATE,
            source);
        return stack == null ? 0 : stack.getStackSize();
    }

    private static void require(boolean ok, String reason) {
        if (!ok) throw new AssertionError(reason);
    }
}
