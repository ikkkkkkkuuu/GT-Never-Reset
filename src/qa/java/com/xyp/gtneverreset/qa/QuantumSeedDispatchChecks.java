package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.Future;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.crafting.quantum.ae2.QuantumCraftingCpuCluster;
import com.xyp.gtneverreset.common.crafting.quantum.ae2.QuantumCraftingJob;
import com.xyp.gtneverreset.common.machine.multiblock.QuantumComputer;
import com.xyp.gtneverreset.common.me.DireCraftingPatternDetails;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.config.CraftingMode;
import appeng.api.definitions.ITileDefinition;
import appeng.api.networking.IGrid;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.crafting.ICraftingJob;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.api.networking.security.MachineSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import appeng.api.storage.data.IAEStack;
import appeng.api.util.WorldCoord;
import appeng.helpers.PatternHelper;
import appeng.me.cache.CraftingGridCache;
import appeng.me.cluster.implementations.CraftingCPUCluster;
import appeng.tile.misc.TileInterface;
import appeng.tile.storage.TileDrive;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.Materials;
import gregtech.api.items.MetaGeneratedTool;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.common.items.IDMetaTool01;
import gregtech.common.items.MetaGeneratedTool01;

/** A blocked grower must retain the only redstone even though the paper machine is ready to consume it. */
@Mod(
    modid = "gtnrseedqa",
    name = "Quantum seed dispatch checks",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class QuantumSeedDispatchChecks {

    private static final int ORDER = 8;
    private final StringBuilder report = new StringBuilder();
    private int tick, submitted, grown, consumed, idleTicks;
    private QuantumComputer computer;
    private QuantumCraftingCpuCluster cpu;
    private MachineSource source;
    private IGrid grid;
    private ICraftingGrid crafting;
    private IMEMonitor<IAEItemStack> storage;
    private TileEntityChest grower, consumer;
    private Future<ICraftingJob<IAEItemStack>> job;

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        var world = server.worldServerForDimension(0);
        try {
            require(++tick < 400, "timeout, grown=" + grown + " consumed=" + consumed);
            if (tick == 1) build(world);
            else if (job == null) request(world);
            else if (submitted == 0) submit();
            else if (runMachines()) {
                finish(server, "PASS");
            }
        } catch (Throwable failure) {
            report.append(failure);
            failure.printStackTrace();
            finish(server, "FAIL");
        }
    }

    private void build(World world) {
        int x = (world.getSpawnPoint().posX & ~15) + 7;
        int z = (world.getSpawnPoint().posZ & ~15) + 7;
        int y = 80;
        while (y < 220 && !world.isAirBlock(x, y, z)) y += 5;
        var defs = AEApi.instance()
            .definitions();
        place(
            world,
            x,
            y,
            z,
            defs.blocks()
                .energyCellCreative());
        place(
            world,
            x,
            y + 1,
            z,
            defs.blocks()
                .drive());
        ((TileDrive) world.getTileEntity(x, y + 1, z)).getInternalInventory()
            .setInventorySlotContents(
                0,
                defs.items()
                    .cell1k()
                    .maybeStack(1)
                    .get());
        for (int dir : new int[] { -1, 1 }) {
            place(
                world,
                x + dir,
                y,
                z,
                defs.blocks()
                    .iface());
            var provider = (TileInterface) world.getTileEntity(x + dir, y, z);
            provider.setSide(dir > 0 ? ForgeDirection.WEST : ForgeDirection.EAST);
            world.setBlock(x + 2 * dir, y, z, Blocks.chest);
            var chest = (TileEntityChest) world.getTileEntity(x + 2 * dir, y, z);
            if (dir < 0) {
                source = new MachineSource(provider);
                grower = chest;
                for (int i = 0; i < grower.getSizeInventory(); i++)
                    grower.setInventorySlotContents(i, new ItemStack(Items.brick, 64));
                provider.getPatterns()
                    .setInventorySlotContents(0, pattern(Items.redstone, 2, Items.redstone, Items.coal));
            } else {
                consumer = chest;
                provider.getPatterns()
                    .setInventorySlotContents(0, pattern(Items.paper, 1, Items.redstone));
            }
        }
        world.setBlock(x, y, z + 1, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, y, z + 1);
        tile.setInitialValuesAsNBT(null, (short) GTNRMachineID.QuantumComputer.id);
        tile.setFrontFacing(ForgeDirection.NORTH);
        computer = (QuantumComputer) tile.getMetaTileEntity();
        computer.construct(new ItemStack(Items.stick), false);
        require(computer.checkStructure(true, tile), "controller did not form");
    }

    private void request(World world) throws Exception {
        if (!computer.isActive()) return;
        grid = computer.getProxy()
            .getGrid();
        crafting = grid.getCache(ICraftingGrid.class);
        if (crafting.getCraftingFor(stack(Items.redstone, 1), null, 0, world)
            .isEmpty()
            || crafting.getCraftingFor(stack(Items.paper, 1), null, 0, world)
                .isEmpty())
            return;
        cpu = computer.virtualCPU;
        if (cpu == null || !crafting.getCpus()
            .contains(cpu)) return;
        checkLimits(world);
        checkToolLookup(world);
        storage = grid.<IStorageGrid>getCache(IStorageGrid.class)
            .getItemInventory();
        inject(Items.redstone, 1);
        inject(Items.coal, ORDER);
        job = new QuantumCraftingJob<>(world, grid, source, stack(Items.paper, ORDER), CraftingMode.STANDARD, null)
            .schedule();
    }

    private void checkLimits(World world) {
        var grow = crafting.getCraftingFor(stack(Items.redstone, 1), null, 0, world)
            .iterator()
            .next();
        var use = crafting.getCraftingFor(stack(Items.paper, 1), null, 0, world)
            .iterator()
            .next();
        var probe = new Probe(computer);
        probe.addCrafting(use, ORDER);
        probe.insert(1);
        probe.refresh(grid);
        require(probe.allowed(use, 1), "non-cyclic order was restricted");
        probe.addCrafting(grow, ORDER);
        probe.refresh(grid);
        require(!probe.allowed(use, 1) && probe.allowed(grow, 1), "single-craft seed guard");
        require(probe.getBudgetedAvailable(use, stack(Items.redstone, 1)) == 0, "batch used a reserved seed");
        probe.insert(4);
        require(probe.getBudgetedAvailable(use, stack(Items.redstone, 1)) == 4, "wrong batch allowance");
        require(probe.allowed(use, 4) && !probe.allowed(use, 5), "scaled extraction consumed a seed");
        probe.finishPattern(grow);
        require(probe.allowed(use, 5), "completed cycle held a stale reservation");
        report.append("single, bulk, merged and exhausted seed limits passed\n");
    }

    private void checkToolLookup(World world) {
        var wrench = MetaGeneratedTool01.INSTANCE
            .getToolWithStats(IDMetaTool01.WRENCH.ID, 1, Materials.TungstenSteel, Materials.Steel, null);
        var ingredient = AEItemStack.create(wrench);
        var encoded = pattern(Items.paper, 1);
        var inputs = new NBTTagList();
        inputs.appendTag(ingredient.toNBTGeneric());
        encoded.getTagCompound()
            .setTag("in", inputs);
        // Keep the fuzzy search, tool tags and inventory real. Count slot checks without registering a world recipe.
        var source = new PatternHelper(encoded, world) {

            int validations;

            @Override
            public boolean isCraftable() {
                return true;
            }

            @Override
            public boolean canSubstitute() {
                return true;
            }

            @Override
            public boolean isValidItemForSlot(int slot, ItemStack candidate, World context) {
                validations++;
                return slot == 0 && context == world
                    && wrench.isItemEqual(candidate)
                    && !candidate.getTagCompound()
                        .getBoolean("rejected");
            }
        };
        var details = new DireCraftingPatternDetails(source);
        require(details.canSubstitute(), "tool substitution disabled");
        var baseline = new CraftingCPUCluster(new WorldCoord(0, 0, 0), new WorldCoord(0, 0, 0)) {

            @Override
            protected World getWorld() {
                return world;
            }

            List<IAEStack<?>> select() {
                return getExtractItems(ingredient, details);
            }
        };
        var probe = new Probe(computer);
        var original = baseline.getInventory();
        var optimized = probe.getInventory();
        var requested = stack(Items.redstone, 0);
        requested.setCountRequestable(7);
        var craftable = stack(Items.coal, 0);
        craftable.setCraftable(true);
        for (var inventory : List.of(original, optimized)) {
            inventory.injectItems(requested, Actionable.MODULATE);
            inventory.injectItems(craftable, Actionable.MODULATE);
            inventory.injectItems(ingredient, Actionable.MODULATE);
        }
        for (int i = 0; i < 32; i++) {
            require(
                baseline.select()
                    .equals(probe.select(ingredient, details)),
                "initial wrench lookup");
        }
        original.extractItems(ingredient, Actionable.MODULATE);
        optimized.extractItems(ingredient, Actionable.MODULATE);
        int nativeChecks = 0, quantumChecks = 0;
        long nativeNs = 0, quantumNs = 0;
        for (int wear = 1; wear <= 256; wear++) {
            var damaged = wrench.copy();
            require(MetaGeneratedTool.setToolDamage(damaged, wear), "no tool stats");
            var current = AEItemStack.create(damaged);
            original.injectItems(current, Actionable.MODULATE);
            optimized.injectItems(current, Actionable.MODULATE);
            source.validations = 0;
            long start = System.nanoTime();
            var expected = baseline.select();
            nativeNs += System.nanoTime() - start;
            nativeChecks += source.validations;
            source.validations = 0;
            start = System.nanoTime();
            var actual = probe.select(ingredient, details);
            quantumNs += System.nanoTime() - start;
            quantumChecks += source.validations;
            require(
                expected.size() == 1 && expected.equals(actual)
                    && actual.get(0)
                        .equals(current)
                    && actual.get(0)
                        .getStackSize() == 1,
                "wrong wear choice " + wear);
            require(
                original.extractItems(current, Actionable.MODULATE) != null
                    && optimized.extractItems(current, Actionable.MODULATE) != null,
                "lookup debited a tool");
            if (wear % 8 == 0) {
                source.validations = 0;
                require(
                    baseline.select()
                        .isEmpty(),
                    "empty native lookup");
                nativeChecks += source.validations;
                source.validations = 0;
                require(
                    probe.select(ingredient, details)
                        .isEmpty(),
                    "exhausted variant returned");
                quantumChecks += source.validations;
            }
        }
        require(quantumChecks < nativeChecks, "spent variants were still validated");
        require(
            optimized.findPrecise(requested)
                .getCountRequestable() == 7 && optimized.findPrecise(craftable)
                    .isCraftable(),
            "request or craftable record lost");
        for (int wear : new int[] { 2, 10, 12 }) {
            var tool = wrench.copy();
            MetaGeneratedTool.setToolDamage(tool, wear);
            if (wear == 12) tool.getTagCompound()
                .setBoolean("rejected", true);
            original.injectItems(AEItemStack.create(tool), Actionable.MODULATE);
            optimized.injectItems(AEItemStack.create(tool), Actionable.MODULATE);
        }
        var selected = probe.select(ingredient, details);
        require(
            selected.size() == 1 && baseline.select()
                .equals(selected),
            "fuzzy order changed");
        var chosen = (IAEItemStack) selected.get(0);
        require(
            !chosen.getItemStack()
                .getTagCompound()
                .getBoolean("rejected"),
            "rejected tag selected");
        report.append("256 tool returns and 32 misses, native/quantum validations=")
            .append(nativeChecks)
            .append('/')
            .append(quantumChecks)
            .append(", 256 live lookups ns=")
            .append(nativeNs)
            .append('/')
            .append(quantumNs)
            .append('\n');
    }

    private void submit() throws Exception {
        if (!job.isDone()) return;
        var ready = job.get();
        var plan = ((QuantumCraftingJob<?>) ready).getPlan();
        if (plan != null) report.append(plan.patternTimes())
            .append(" missing keys=")
            .append(
                plan.missingItems()
                    .size())
            .append('\n');
        require(!ready.isSimulation(), "unstartable job " + ready.getErrorMessage());
        require(crafting.submitJob(ready, null, cpu, false, source) != null, "CPU refused the plan");
        submitted = tick;
    }

    private boolean runMachines() {
        int elapsed = tick - submitted;
        if (elapsed <= 12) {
            require(remove(consumer, Items.redstone) == 0, "consumer took the only seed while grower blocked");
            if (elapsed == 12) {
                for (int i = 0; i < grower.getSizeInventory(); i++) grower.setInventorySlotContents(i, null);
                report.append("blocked consumer kept seed for 12 ticks\n");
            }
            return false;
        }
        int a = remove(grower, Items.redstone);
        int b = remove(grower, Items.coal);
        require(a == b, "partial grower dispatch");
        int c = remove(consumer, Items.redstone);
        grown += a;
        consumed += c;
        if (a > 0) inject(Items.redstone, 2 * a);
        if (c > 0) inject(Items.paper, c);
        // The completed CPU flushes intermediate products on its following ticks.
        if (cpu.isBusy() || count(Items.paper) < ORDER || ++idleTicks < 10) return false;
        long remaining = count(Items.redstone);
        report.append("grown=")
            .append(grown)
            .append(" consumed=")
            .append(consumed)
            .append(" paper=")
            .append(count(Items.paper))
            .append(" seed=")
            .append(remaining)
            .append(" coal=")
            .append(count(Items.coal))
            .append(" cpuEmpty=")
            .append(
                cpu.getInventory()
                    .isEmpty())
            .append('\n');
        require(
            consumed == ORDER && count(Items.paper) == ORDER
                && remaining == 1 + grown - consumed
                && count(Items.coal) == ORDER - grown,
            "inventory conservation");
        return true;
    }

    private void inject(Item item, int amount) {
        require(
            storage.injectItems(stack(item, amount), Actionable.MODULATE, source) == null,
            "network rejected " + item);
    }

    private long count(Item item) {
        var found = storage.extractItems(stack(item, 1024), Actionable.SIMULATE, source);
        return found == null ? 0 : found.getStackSize();
    }

    private static int remove(TileEntityChest chest, Item type) {
        int count = 0;
        for (int i = 0; i < chest.getSizeInventory(); i++) {
            var stack = chest.getStackInSlot(i);
            if (stack == null || stack.getItem() != type) continue;
            count += stack.stackSize;
            chest.setInventorySlotContents(i, null);
        }
        return count;
    }

    private static IAEItemStack stack(Item item, int amount) {
        return AEItemStack.create(new ItemStack(item, amount));
    }

    private static ItemStack pattern(Item output, int amount, Item... items) {
        var encoded = AEApi.instance()
            .definitions()
            .items()
            .encodedPattern()
            .maybeStack(1)
            .get();
        var data = new NBTTagCompound();
        var inputs = new NBTTagList();
        var outputs = new NBTTagList();
        for (var item : items) inputs.appendTag(stack(item, 1).toNBTGeneric());
        outputs.appendTag(stack(output, amount).toNBTGeneric());
        data.setTag("in", inputs);
        data.setTag("out", outputs);
        data.setBoolean("crafting", false);
        encoded.setTagCompound(data);
        return encoded;
    }

    private static void place(World world, int x, int y, int z, ITileDefinition block) {
        var stack = block.maybeStack(1)
            .get();
        world.setBlock(x, y, z, Block.getBlockFromItem(stack.getItem()), stack.getItemDamage(), 3);
    }

    private void finish(MinecraftServer server, String status) throws Exception {
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        Files.writeString(Path.of(System.getProperty("gtnr.bench.output"), "result.txt"), status + "\n" + report);
        server.initiateShutdown();
    }

    private static void require(boolean success, String message) {
        if (!success) throw new AssertionError(message);
    }

    private static final class Probe extends QuantumCraftingCpuCluster {

        Probe(QuantumComputer owner) {
            super(new WorldCoord(0, 0, 0), new WorldCoord(0, 0, 0));
            setVirtualCPUOwner(owner);
            isComplete = false;
            setAccelerators(-1);
        }

        void refresh(IGrid grid) {
            updateCraftingLogic(grid, null, (CraftingGridCache) grid.<ICraftingGrid>getCache(ICraftingGrid.class));
        }

        void insert(int amount) {
            getInventory().injectItems(stack(Items.redstone, amount), Actionable.MODULATE);
        }

        boolean allowed(ICraftingPatternDetails details, int amount) {
            return !getExtractItems(stack(Items.redstone, amount), details).isEmpty();
        }

        List<IAEStack<?>> select(IAEItemStack input, ICraftingPatternDetails details) {
            return getExtractItems(input, details);
        }

        void finishPattern(ICraftingPatternDetails details) {
            tasks.remove(details);
        }
    }
}
