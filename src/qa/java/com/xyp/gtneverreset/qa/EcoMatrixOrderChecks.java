package com.xyp.gtneverreset.qa;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.concurrent.Future;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.machine.multiblock.AssemblerMatrix;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.definitions.ITileDefinition;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.CraftingItemList;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingLink;
import appeng.api.networking.security.MachineSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import appeng.container.ContainerNull;
import appeng.tile.storage.TileDrive;
import appeng.util.item.AEItemStack;
import cn.dancingsnow.neoecoae.blocks.entity.computation.ECOComputationDriveBlockEntity;
import cn.dancingsnow.neoecoae.blocks.entity.computation.ECOComputationSystemBlockEntity;
import cn.dancingsnow.neoecoae.platform.ae2.crafting.nativecpu.NativeECOCpu;
import cn.dancingsnow.neoecoae.platform.structurelib.NEStructureLib;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.GregTechAPI;
import gregtech.api.metatileentity.BaseMetaTileEntity;

@Mod(
    modid = "gtnrecomatrixorderqa",
    name = "Neo ECO matrix order checks",
    version = "1",
    dependencies = "required-after:gtneverreset;required-after:neoecoae;after:sciencenotleisure")
public final class EcoMatrixOrderChecks {

    private static final int COPIES = 64;
    private final StringBuilder report = new StringBuilder();
    private final boolean fast = Boolean.parseBoolean(System.getProperty("matrix.qa.fast", "true"));
    private ECOComputationSystemBlockEntity host;
    private AssemblerMatrix matrix;
    private IGrid grid;
    private ICraftingGrid crafting;
    private MachineSource source;
    private IMEMonitor<IAEItemStack> storage;
    private NativeECOCpu cpu;
    private Future<ICraftingJob> plan;
    private ICraftingLink link;
    private ItemStack material, product;
    private int ticks, submitted, stable;
    private long expected, peakWaiting, peakBatch;

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        try {
            World world = MinecraftServer.getServer()
                .worldServerForDimension(0);
            require(++ticks < 660, "order timeout");
            if (ticks == 1) build(world);
            else if (plan == null) prepare(world);
            else if (link == null) submit();
            else observe();
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private void build(World world) {
        log("GTNL=" + Loader.isModLoaded("sciencenotleisure") + " fast=" + fast);
        require(
            Loader.isModLoaded("sciencenotleisure") == Boolean.getBoolean("matrix.qa.gtnl"),
            "unexpected GTNL installation");
        int x = (world.getSpawnPoint().posX & ~15) + 6;
        int z = (world.getSpawnPoint().posZ & ~15) + 6;
        int y = 100;
        while (!world.isAirBlock(x, y, z) && y < 230) y += 5;
        require(y < 230, "no test space");
        world.setBlock(x, y, z, GameRegistry.findBlock("neoecoae", "computation_system_l4"), 0, 3);
        host = (ECOComputationSystemBlockEntity) world.getTileEntity(x, y, z);
        host.setFastPlannerEnabled(fast);
        host.setSmartDoublingEnabled(true);
        require(NEStructureLib.creativeBuild(host, 1), "ECO controller cannot build");
        for (int dy : new int[] { -1, 1 }) {
            var drive = (ECOComputationDriveBlockEntity) world.getTileEntity(x - 2, y + dy, z);
            drive.setCellStack(new ItemStack(GameRegistry.findItem("neoecoae", "eco_computation_cell_l4")));
            require(drive.getCellStack() != null, "ECO cell was not installed");
        }
        require(
            world.getBlock(x + 1, y, z + 1) == GameRegistry.findBlock("neoecoae", "computation_interface"),
            "missing ECO grid port");
        var defs = AEApi.instance()
            .definitions();
        place(
            world,
            x + 2,
            y,
            z + 1,
            defs.blocks()
                .energyCellCreative());
        place(
            world,
            x + 3,
            y,
            z + 1,
            defs.blocks()
                .drive());
        ((TileDrive) world.getTileEntity(x + 3, y, z + 1)).getInternalInventory()
            .setInventorySlotContents(
                0,
                defs.items()
                    .cell1k()
                    .maybeStack(1)
                    .get());
        world.setBlock(x + 3, y, z + 2, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x + 3, y, z + 2);
        tile.setInitialValuesAsNBT(null, (short) GTNRMachineID.AssemblerMatrix.id);
        tile.setFrontFacing(ForgeDirection.NORTH);
        matrix = (AssemblerMatrix) tile.getMetaTileEntity();
        matrix.construct(new ItemStack(Items.stick), false);
        matrix.setMachineMode(AssemblerMatrix.MODE_OPERATING);
        tile.enableWorking();
        matrix.getPatterns()
            .setInventorySlotContents(0, pattern(world));
        matrix.rebuildPatterns();
        require(matrix.checkStructure(true, tile), "GTNR assembler matrix not formed");
        source = new MachineSource(matrix);
        log(
            "station=" + x
                + ","
                + y
                + ","
                + z
                + " recipe="
                + material
                + " -> "
                + product
                + " crafts="
                + COPIES
                + " expected="
                + expected);
    }

    private ItemStack pattern(World world) {
        var table = new InventoryCrafting(new ContainerNull(), 3, 3);
        for (var ingredient : new ItemStack[] { new ItemStack(Blocks.log), new ItemStack(Items.reeds),
            new ItemStack(Items.bone), new ItemStack(Blocks.diamond_block), new ItemStack(Blocks.red_flower) }) {
            table.setInventorySlotContents(0, ingredient.copy());
            var result = CraftingManager.getInstance()
                .findMatchingRecipe(table, world);
            if (result == null || result.stackSize < 1 || result.getItem() == ingredient.getItem()) continue;
            material = ingredient;
            product = result.copy();
            break;
        }
        require(product != null, "no suitable 1-input crafting recipe");
        expected = (long) product.stackSize * COPIES;
        var encoded = AEApi.instance()
            .definitions()
            .items()
            .encodedPattern()
            .maybeStack(1)
            .get();
        var data = new NBTTagCompound();
        var inputs = new NBTTagList();
        var outputs = new NBTTagList();
        inputs.appendTag(
            AEItemStack.create(material)
                .toNBTGeneric());
        for (int i = 1; i < 9; i++) inputs.appendTag(new NBTTagCompound());
        outputs.appendTag(
            AEItemStack.create(product)
                .toNBTGeneric());
        data.setTag("in", inputs);
        data.setTag("out", outputs);
        data.setBoolean("crafting", true);
        encoded.setTagCompound(data);
        return encoded;
    }

    private void prepare(World world) throws Exception {
        var cluster = host.getCluster();
        if (ticks % 40 == 0) {
            log(
                "matrix formed=" + matrix.mMachine
                    + " active="
                    + matrix.isActive()
                    + " busy="
                    + matrix.isBusy()
                    + " ECO cluster="
                    + (cluster != null)
                    + " online="
                    + (cluster != null && cluster.isActive())
                    + " CPUs="
                    + (crafting == null ? "-"
                        : crafting.getCpus()
                            .size()));
        }
        if (cluster == null || !cluster.isActive() || matrix.isBusy()) return;
        grid = matrix.getProxy()
            .getGrid();
        crafting = grid.getCache(ICraftingGrid.class);
        if (ticks % 20 == 0) {
            log(
                "sameGrid=" + (cluster.getNode()
                    .getGrid() == grid)
                    + " available="
                    + cluster.getAvailableStorage()
                    + " placeholder="
                    + cluster.shouldPublishPlaceholder());
            grid.postEvent(
                new appeng.api.networking.events.MENetworkCraftingCpuChange(
                    matrix.getProxy()
                        .getNode()));
        }
        cpu = crafting.getCpus()
            .stream()
            .filter(NativeECOCpu.class::isInstance)
            .map(NativeECOCpu.class::cast)
            .filter(c -> c.isActive() && !c.isBusy() && c.getAvailableStorage() > 0)
            .findFirst()
            .orElse(null);
        if (cpu == null || crafting.getCraftingFor(AEItemStack.create(product), null, 0, world)
            .isEmpty()) return;
        storage = grid.<IStorageGrid>getCache(IStorageGrid.class)
            .getItemInventory();
        require(count(material) == 0 && count(product) == 0, "test storage not empty");
        var input = AEItemStack.create(material);
        input.setStackSize(COPIES);
        require(storage.injectItems(input, Actionable.MODULATE, source) == null, "failed to seed materials");
        require(count(material) == COPIES, "wrong initial stock");
        var output = AEItemStack.create(product);
        output.setStackSize(expected);
        log(
            "ME inputs=" + count(material)
                + " output="
                + count(product)
                + " cpu="
                + cpu.getClass()
                    .getName()
                + " bytes="
                + cpu.getAvailableStorage()
                + " fast="
                + host.isFastPlannerEnabled());
        plan = crafting.beginCraftingJob(world, grid, source, output, null);
    }

    private void submit() throws Exception {
        if (!plan.isDone()) return;
        ICraftingJob job = plan.get();
        log(
            "job=" + job.getClass()
                .getName() + " simulation=" + job.isSimulation() + " bytes=" + job.getByteTotal());
        require(!job.isSimulation(), "simulation only");
        link = crafting.submitJob(job, null, cpu, false, source);
        require(link != null, "ECO rejected the job");
        var actual = cpu.runtime()
            .submittedCpu();
        require(actual instanceof NativeECOCpu, "no ECO worker allocated");
        cpu = (NativeECOCpu) actual;
        submitted = ticks;
        log(
            "submitted " + link.getCraftingID()
                + " worker="
                + cpu.getClass()
                    .getName());
    }

    private void observe() throws Exception {
        long input = count(material);
        long output = count(product);
        long waiting = cpu.getStackAmount(AEItemStack.create(product), CraftingItemList.ACTIVE);
        long pending = cpu.getStackAmount(AEItemStack.create(product), CraftingItemList.PENDING);
        long stock = cpu.getStackAmount(AEItemStack.create(material), CraftingItemList.STORAGE);
        peakWaiting = Math.max(peakWaiting, waiting);
        peakBatch = Math.max(peakBatch, matrix.usedParallel);
        if (ticks - submitted <= 12 || (ticks - submitted) % 40 == 0 || stable == 5) {
            log(
                "ME inputs=" + input
                    + " outputs="
                    + output
                    + " cpu inputs="
                    + stock
                    + " waiting="
                    + waiting
                    + " pending="
                    + pending
                    + " busy="
                    + cpu.isBusy()
                    + " matrix produced="
                    + matrix.recipesDone
                    + " batch="
                    + matrix.usedParallel);
        }
        require(!link.isCanceled(), "ECO canceled the order");
        require(output <= expected && matrix.recipesDone <= expected, "matrix duplicated products");
        if (ticks - submitted > 200) throw new AssertionError(
            "order incomplete, expected=" + expected
                + " stored="
                + output
                + " waiting="
                + waiting
                + " matrix produced="
                + matrix.recipesDone);
        if (input == 0 && stock == 0
            && output == expected
            && waiting == 0
            && pending == 0
            && !cpu.isBusy()
            && matrix.recipesDone == expected) {
            if (++stable >= 6) {
                log(
                    "consumed=" + COPIES
                        + " produced="
                        + output
                        + " peakWaiting="
                        + peakWaiting
                        + " peakBatch="
                        + peakBatch
                        + " finalWaiting="
                        + waiting);
                require(peakWaiting > product.stackSize || peakBatch > product.stackSize, "no batch observed");
                finish(null);
            }
        } else stable = 0;
    }

    private long count(ItemStack stack) {
        var request = AEItemStack.create(stack);
        request.setStackSize(4096);
        var result = storage.extractItems(request, Actionable.SIMULATE, source);
        return result == null ? 0 : result.getStackSize();
    }

    private static void place(World world, int x, int y, int z, ITileDefinition definition) {
        ItemStack stack = definition.maybeStack(1)
            .get();
        world.setBlock(x, y, z, Block.getBlockFromItem(stack.getItem()), stack.getItemDamage(), 3);
    }

    private void log(String message) {
        String line = "[EcoMatrixOrder " + ticks + "] " + message;
        report.append(line)
            .append('\n');
        System.out.println(line);
    }

    private void finish(Throwable failure) throws Exception {
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        if (failure != null) {
            var trace = new StringWriter();
            failure.printStackTrace(new PrintWriter(trace));
            log(trace.toString());
        }
        Files.writeString(
            Path.of(System.getProperty("gtnr.bench.output"), "result.txt"),
            (failure == null ? "PASS\n" : "FAIL\n") + report);
        MinecraftServer.getServer()
            .initiateShutdown();
    }

    private static void require(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }
}
