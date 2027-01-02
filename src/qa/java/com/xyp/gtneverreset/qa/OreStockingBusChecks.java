package com.xyp.gtneverreset.qa;

import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import net.minecraft.block.Block;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

import com.xyp.gtneverreset.common.machine.hatch.MaxCapacityMEOutputBus;
import com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputBus;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.multiblock.LargeOreProcessor;
import com.xyp.gtneverreset.common.machine.multiblock.OreRecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.definitions.ITileDefinition;
import appeng.api.networking.security.BaseActionSource;
import appeng.tile.networking.TileCreativeEnergyCell;
import appeng.tile.storage.TileDrive;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.EventPriority;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.VoidingMode;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.CommonBaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchEnergyDebug;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipeBuilder;
import gregtech.api.util.GTUtility;

@Mod(
    modid = "gtnrorestockingbench",
    name = "Ore processor stocking bus checks",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class OreStockingBusChecks {

    private static final int KINDS = 32, MIXED_ITEMS_PER_KIND = 2048, SINGLE_ITEMS = 1 << 20;
    private static final int WAIT_TICKS = 1800;
    private final Path output = Path.of(System.getProperty("gtnr.bench.output"));
    private final boolean fairness = Boolean.getBoolean("gtnr.bench.oreFairness");
    private final int warmupRounds = Integer.getInteger("gtnr.bench.oreWarmups", 1);
    private final int measuredRounds = Integer.getInteger("gtnr.bench.oreRounds", fairness ? 1 : 2);
    private final ThreadMXBean cpuClock = ManagementFactory.getThreadMXBean();
    private Field profilerIndex;
    private ForgeChunkManager.Ticket ticket;
    private final List<Rig> rigs = new ArrayList<>();
    private final StringBuilder reports = new StringBuilder();
    private final StringBuilder trace = new StringBuilder(
        "trial,tick,live,starts,newParallels,usedEUt,spareEUt,storedEU,totalThreadSlots,remainingTypes,remainingStock,recipesDone,outputItems,serverTickNs,serverThreadCpuNs,controllerTileNs,inputBusTileNs\n");
    private int ticks, scenario, budgetMicros, peakCombinedStarts;
    private long tickStart, tickCpuStart;
    private boolean finished, running;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) throws ReflectiveOperationException {
        require(warmupRounds >= 1 && measuredRounds >= 1, "missing warmup or measurement rounds");
        // GT measures each original tile's updateEntityProfiled call. Its ring exposes the samples, but not the head.
        profilerIndex = CommonBaseMetaTileEntity.class.getDeclaredField("mTimeStatisticsIndex");
        profilerIndex.setAccessible(true);
        require(cpuClock.isCurrentThreadCpuTimeSupported(), "JVM does not expose the server thread CPU clock");
        if (!cpuClock.isThreadCpuTimeEnabled()) cpuClock.setThreadCpuTimeEnabled(true);
        ForgeChunkManager.setForcedChunkLoadingCallback(this, (tickets, world) -> {});
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void begin(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.START) {
            tickStart = System.nanoTime();
            tickCpuStart = cpuClock.getCurrentThreadCpuTime();
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (finished || event.phase != TickEvent.Phase.END || ++ticks < 40) return;
        long serverTickNs = System.nanoTime() - tickStart;
        long serverCpuNs = cpuClock.getCurrentThreadCpuTime() - tickCpuStart;
        var server = MinecraftServer.getServer();
        try {
            if (rigs.isEmpty()) {
                budgetMicros = readBudgetMicros();
                reports.append("fillBudgetMicros=")
                    .append(budgetMicros == 0 ? "legacy" : budgetMicros)
                    .append('\n');
                var world = server.worldServerForDimension(0);
                ticket = ForgeChunkManager.requestTicket(this, world, ForgeChunkManager.Type.NORMAL);
                require(ticket != null, "no forced-chunk ticket for unoccupied dedicated-server fixture");
                List<Ore> ores = registeredOres();
                for (int i = 0; i < (fairness ? 2 : 1); i++) rigs.add(new Rig(world, i, ores));
                return;
            }
            for (var rig : rigs) if (!rig.link()) return;
            if (scenario == 2 * (warmupRounds + measuredRounds)) {
                if (!rigs.get(0)
                    .checkPassthrough()) return;
                reports.append(checkOreClassification());
                finish(server, "PASS\n" + reports);
                return;
            }
            if (rigs.get(0).trial == null) {
                boolean mixed = scenario % 2 == 0;
                int roundIndex = scenario / 2;
                String round = roundIndex < warmupRounds ? "warmup" + (roundIndex + 1)
                    : "measure" + (roundIndex - warmupRounds + 1);
                for (var rig : rigs) {
                    String label = (fairness ? "rig" + (rig.index + 1) + "-" : "") + round
                        + (mixed ? "-mixed" : "-single");
                    rig.trial = rig.new Trial(mixed ? rig.ores : List.of(rig.ores.get(0)), label);
                }
                peakCombinedStarts = 0;
                return;
            }
            if (!running) {
                for (var rig : rigs) if (!rig.trial.marksReady()) return;
                for (var rig : rigs) {
                    rig.trial.lastTileTick = rig.controller.getTimer();
                    rig.controller.enableWorking();
                }
                running = true;
                return;
            }
            int combinedStarts = 0;
            boolean allDone = true;
            for (var rig : rigs) {
                var trial = rig.trial;
                if (trial.done) continue;
                trial.done = trial.sample(serverTickNs, serverCpuNs);
                combinedStarts += trial.lastStarts;
                allDone &= trial.done;
            }
            peakCombinedStarts = Math.max(peakCombinedStarts, combinedStarts);
            if (budgetMicros == 1) require(
                combinedStarts <= 1,
                "shared 1us budget admitted " + combinedStarts + " across " + rigs.size() + " rigs");
            if (!allDone) return;
            if (fairness) {
                var first = rigs.get(0).trial;
                var second = rigs.get(1).trial;
                reports.append("combinedPeakStarts=")
                    .append(peakCombinedStarts)
                    .append(" firstStartTicks=")
                    .append(first.firstStart)
                    .append(',')
                    .append(second.firstStart)
                    .append('\n');
                if (first.selected.size() == 1 || budgetMicros == 1) {
                    require(
                        first.firstStart > 0 && second.firstStart > 0
                            && first.firstStart < second.completedAt
                            && second.firstStart < first.completedAt,
                        "one rig completed its workload before the competing rig could start");
                }
            }
            for (var rig : rigs) {
                reports.append(rig.trial.summary())
                    .append('\n');
                rig.controller.disableWorking();
                rig.trial = null;
            }
            running = false;
            scenario++;
        } catch (Throwable failure) {
            failure.printStackTrace();
            finish(server, "FAIL\n" + reports + failure);
        }
    }

    private static String checkOreClassification() throws Exception {
        java.lang.reflect.Method fillPass;
        try {
            fillPass = OreRecipeThreadProcessingLogic.class.getDeclaredMethod("setRecipeFillPassActive", boolean.class);
        } catch (NoSuchMethodException legacy) {
            return "";
        }
        var logic = new OreRecipeThreadProcessingLogic();
        var map = GTNRRecipeMaps.ORE_PROCESSING_RECIPES;
        logic.setRecipeMap(map);
        var cache = OreRecipeThreadProcessingLogic.class.getDeclaredField("processableOres");
        cache.setAccessible(true);
        var overflow = OreRecipeThreadProcessingLogic.class.getDeclaredField("passOverflow");
        overflow.setAccessible(true);
        ItemStack tagged = new ItemStack(Items.paper, 2, 4);
        tagged.setTagCompound(new NBTTagCompound());
        tagged.getTagCompound()
            .setString("gtnrOreClassification", "A");
        ItemStack otherTag = tagged.copy();
        otherTag.getTagCompound()
            .setString("gtnrOreClassification", "B");
        ItemStack otherDamage = tagged.copy();
        otherDamage.setItemDamage(7);
        fillPass.invoke(logic, true);
        GTRecipe registered = null;
        GTRecipe added = null;
        var variantRecipes = new ArrayList<GTRecipe>();
        try {
            checkClassification(logic, tagged.copy(), false);
            registered = GTRecipeBuilder.builder()
                .itemInputs(tagged.copy())
                .itemOutputs(new ItemStack(Items.stick))
                .nbtSensitive()
                .eut(8)
                .duration(20)
                .addTo(map)
                .iterator()
                .next();
            ItemStack large = tagged.copy();
            large.stackSize = 1_000_000;
            checkClassification(logic, large, true);
            var known = (Map<?, ?>) cache.get(logic);
            require(
                known.size() == 1 && overflow.get(logic) == null,
                "small ore selection must use only the hot cache");
            Object witness = known.values()
                .iterator()
                .next();
            fillPass.invoke(logic, false);
            fillPass.invoke(logic, true);
            checkClassification(logic, tagged.copy(), true);
            require(
                cache.get(logic) == known && known.values()
                    .iterator()
                    .next() == witness,
                "stable recipe witness was replaced across fill slices");
            large.getTagCompound()
                .setString("gtnrOreClassification", "B");
            checkClassification(logic, large, false);
            checkClassification(logic, otherDamage, false);
            checkClassification(logic, otherTag, false);
            ItemStack single = tagged.copy();
            single.stackSize = 1;
            checkClassification(logic, single, true);
            require(known.size() == 1, "quantity changed the key or the stored NBT was mutable");
            registered.mEnabled = false;
            checkClassification(logic, tagged.copy(), false);
            registered.mEnabled = true;
            checkClassification(logic, tagged.copy(), true);
            registered.mFakeRecipe = true;
            checkClassification(logic, tagged.copy(), false);
            registered.mFakeRecipe = false;
            checkClassification(logic, tagged.copy(), true);
            var originalFluids = registered.mFluidInputs;
            registered.mFluidInputs = new FluidStack[] { new FluidStack(FluidRegistry.WATER, 1) };
            checkClassification(logic, tagged.copy(), false);
            registered.mFluidInputs = originalFluids;
            checkClassification(logic, tagged.copy(), true);
            var originalKey = GTUtility.ItemId.create(tagged);
            require(known.containsKey(originalKey), "enabled recipe did not repopulate its witness");
            // A new recipe is added to the existing trie rather than replacing it.
            added = GTRecipeBuilder.builder()
                .itemInputs(otherDamage.copy())
                .itemOutputs(new ItemStack(Items.stick))
                .eut(8)
                .duration(20)
                .addTo(map)
                .iterator()
                .next();
            checkClassification(logic, otherDamage.copy(), true);
            require(!known.containsKey(originalKey), "adding a recipe did not invalidate the old witness");
            ItemStack[] variants = new ItemStack[140];
            for (int variant = 0; variant < variants.length; variant++) {
                variants[variant] = tagged.copy();
                variants[variant].getTagCompound()
                    .setInteger("gtnrQaVariant", variant);
                var recipe = registered.copy();
                recipe.mInputs = new ItemStack[] { variants[variant].copy() };
                map.getBackend()
                    .compileRecipe(recipe);
                variantRecipes.add(recipe);
            }
            checkClassification(logic, tagged.copy(), true);
            for (int variant = 0; variant < variants.length; variant++) {
                checkClassification(logic, variants[variant].copy(), true);
                if (variant == 126) require(overflow.get(logic) == null, "128 entries allocated an overflow table");
                if (variant == 127) require(overflow.get(logic) != null, "129th entry lost its first-pass witness");
            }
            var spilled = (Map<?, ?>) overflow.get(logic);
            var firstKey = GTUtility.ItemId.create(variants[0]);
            Object firstWitness = spilled.get(firstKey);
            require(
                known.size() == 128 && spilled.size() == 13 && firstWitness != null,
                "distinct NBT keys were lost at the hot cache limit");
            for (ItemStack variant : variants) checkClassification(logic, variant.copy(), true);
            require(
                spilled.get(firstKey) == firstWitness && spilled.size() == 13,
                "second scan replaced an evicted witness within the same slice");
            fillPass.invoke(logic, false);
            require(overflow.get(logic) == null && known.size() == 128, "yield retained the overflow table");
            fillPass.invoke(logic, true);
            map.getBackend()
                .removeRecipe(registered);
            registered = null;
            checkClassification(logic, tagged.copy(), false);
            require(known.isEmpty(), "removed recipe survived rebuilding the ore recipe index");
            require(
                cache.get(new OreRecipeThreadProcessingLogic()) == null,
                "classification leaked to another machine");
        } finally {
            if (!variantRecipes.isEmpty()) map.getBackend()
                .removeRecipes(variantRecipes);
            if (added != null) map.getBackend()
                .removeRecipe(added);
            if (registered != null) map.getBackend()
                .removeRecipe(registered);
            fillPass.invoke(logic, false);
        }
        return "ore classification PASS across slices, quantity, metadata, NBT, circuit, passthrough and recipe changes\n";
    }

    private static void checkClassification(OreRecipeThreadProcessingLogic logic, ItemStack input,
        boolean processable) {
        ItemStack unhandled = new ItemStack(Items.written_book, 37);
        ItemStack circuit = GTUtility.getIntegratedCircuit(4);
        circuit.stackSize = 1;
        ItemStack expected = input.copy();
        logic.setInputItems(input, circuit, unhandled);
        require(
            logic.process()
                .wasSuccessful(),
            "passthrough did not produce a task");
        ItemStack[] returned = logic.getOutputItems();
        require(
            returned.length == (processable ? 1 : 2) && unhandled.stackSize == 0 && circuit.stackSize == 1,
            "incorrect passthrough batch or consumed circuit");
        require(input.stackSize == (processable ? expected.stackSize : 0), "incorrect ore classification");
        if (!processable) require(ItemStack.areItemStacksEqual(expected, returned[0]), "changed returned stack");
        require(
            returned[returned.length - 1].getItem() == Items.written_book
                && returned[returned.length - 1].stackSize == 37,
            "lost passthrough items");
    }

    private static int readBudgetMicros() throws ReflectiveOperationException {
        String override = System.getProperty("gtnr.bench.threadBudgetMicros");
        int expected = override == null ? 1000 : Integer.parseInt(override);
        try {
            int actual = Class.forName("com.xyp.gtneverreset.config.GregTechConfig")
                .getField("recipeThreadFillBudgetMicros")
                .getInt(null);
            require(actual == expected, "loaded fill budget (microseconds) " + actual + ", expected " + expected);
            return actual;
        } catch (NoSuchFieldException legacy) {
            if (override != null) throw legacy;
            return 0;
        }
    }

    private void finish(MinecraftServer server, String result) throws Exception {
        try {
            Files.writeString(output.resolve("ore-stock-ticks.csv"), trace);
            Files.writeString(output.resolve("result.txt"), result);
        } finally {
            if (ticket != null) ForgeChunkManager.releaseTicket(ticket);
            finished = true;
            server.initiateShutdown();
        }
    }

    private static List<Ore> registeredOres() {
        Map<String, Ore> byMaterial = new TreeMap<>();
        for (GTRecipe recipe : GTNRRecipeMaps.ORE_PROCESSING_RECIPES.getAllRecipes()) {
            if (recipe.mInputs.length != 1 || recipe.mInputs[0] == null
                || recipe.mOutputs.length == 0
                || recipe.mFluidOutputs.length != 0) continue;
            ItemStack stack = recipe.mInputs[0];
            if (stack.stackSize < 1 || stack.stackSize > MIXED_ITEMS_PER_KIND
                || stack.getItemDamage() == OreDictionary.WILDCARD_VALUE) continue;
            for (int id : OreDictionary.getOreIDs(stack)) {
                String name = OreDictionary.getOreName(id);
                if (!name.startsWith("ore") || Materials.get(name.substring(3)) == Materials._NULL) continue;
                Ore prior = byMaterial.get(name);
                if (prior == null || key(stack).compareTo(key(prior.input)) < 0)
                    byMaterial.put(name, new Ore(name, stack.copy()));
            }
        }
        var result = new ArrayList<Ore>();
        var keys = new HashSet<String>();
        for (Ore ore : byMaterial.values()) {
            if (keys.add(key(ore.input))) result.add(ore);
            if (result.size() == KINDS) break;
        }
        require(result.size() == KINDS, "only " + result.size() + " distinct processable ore materials");
        return result;
    }

    private static String key(ItemStack stack) {
        return Item.itemRegistry.getNameForObject(stack.getItem()) + ":"
            + stack.getItemDamage()
            + ":"
            + stack.getTagCompound();
    }

    private final class Rig {

        private final BaseActionSource source = new BaseActionSource();
        private final int index;
        private final List<Ore> ores;
        private final BaseMetaTileEntity controller;
        private final LargeOreProcessor machine;
        private final SuperAdvancedMEInputBus input;
        private final MaxCapacityMEOutputBus products;
        private final MTEHatchEnergyDebug power;
        private final TileCreativeEnergyCell aePower;
        private final Ore unhandled = new Ore("unhandled", new ItemStack(Items.paper, 37));
        private boolean linked;
        private Trial trial;
        private int passthroughTicks;
        private long completedBeforeToggle;

        Rig(World world, int index, List<Ore> ores) {
            this.index = index;
            this.ores = ores;
            var spawn = world.getSpawnPoint();
            int x = spawn.posX + 5 + index * 8, y = 190, z = spawn.posZ + 4;
            // With no players and no tickets WorldServer skips all tile ticks after 1,200 ticks.
            for (int cx = (x - 2) >> 4; cx <= (x + 2) >> 4; cx++) {
                for (int cz = (z - 2) >> 4; cz <= z >> 4; cz++)
                    ForgeChunkManager.forceChunk(ticket, new ChunkCoordIntPair(cx, cz));
            }
            // A retried QA run may reuse this isolated save. Use a fresh elevation and leave earlier trials intact.
            while (y < 244 && !world.isAirBlock(x, y, z)) y += 6;
            require(world.isAirBlock(x, y, z), "no free fixture elevation");
            controller = place(world, x, y, z, GTNRMachineID.LargeOreProcessor.id);
            controller.disableWorking();
            machine = (LargeOreProcessor) controller.getMetaTileEntity();
            machine.fixAllIssues();
            machine.construct(new ItemStack(Items.stick), false);
            List<int[]> ports = new ArrayList<>();
            for (int dy = -3; dy <= 3; dy++) for (int dx = -2; dx <= 2; dx++) {
                if (world.getBlock(x + dx, y + dy, z) == GregTechAPI.sBlockCasings2)
                    ports.add(new int[] { x + dx, y + dy });
            }
            require(ports.size() == 8, "expected eight physical casing positions, found " + ports.size());
            var b = ports.get(0);
            var o = ports.get(7);
            var e = ports.get(3);
            input = (SuperAdvancedMEInputBus) place(world, b[0], b[1], z, GTNRMachineID.SuperAdvancedMEInputBus.id)
                .getMetaTileEntity();
            products = (MaxCapacityMEOutputBus) place(world, o[0], o[1], z, GTNRMachineID.MaxCapacityMEOutputBus.id)
                .getMetaTileEntity();
            power = (MTEHatchEnergyDebug) place(
                world,
                e[0],
                e[1],
                z,
                ItemList.DebugEnergyHatch.get(1)
                    .getItemDamage()).getMetaTileEntity();
            // Mirror the native debug hatch defaults explicitly, even on a newly initialized tile with empty NBT.
            power.setVoltageTier(15);
            power.setAmperage(2);
            power.setRefillInterval(600);
            machine.setVoidingMode(VoidingMode.VOID_NONE);
            machine.setBatchMode(false);
            machine.setInputSeparation(false);
            require(machine.checkStructure(true, controller), "three-hatch ore processor did not form");
            require(
                machine.mInputBusses.contains(input) && machine.mOutputBusses.contains(products)
                    && machine.mEnergyHatches.contains(power),
                "physical ports not registered");
            var defs = AEApi.instance()
                .definitions();
            placeAE(
                world,
                b[0],
                b[1],
                z - 1,
                defs.blocks()
                    .drive());
            var drive = (TileDrive) world.getTileEntity(b[0], b[1], z - 1);
            for (int i = 0; i < 10; i++) drive.setInventorySlotContents(
                i,
                defs.items()
                    .cell64k()
                    .maybeStack(1)
                    .get());
            placeAE(
                world,
                b[0],
                b[1],
                z - 2,
                defs.blocks()
                    .energyCellCreative());
            aePower = (TileCreativeEnergyCell) world.getTileEntity(b[0], b[1], z - 2);
            input.getBaseMetaTileEntity()
                .enableWorking();
            controller.startTimeStatistics();
            ((CommonBaseMetaTileEntity) input.getBaseMetaTileEntity()).startTimeStatistics();
            reports.append("DEBUG tier=")
                .append(power.getVoltageTier())
                .append(" configuredAmps=")
                .append(power.getAmperage())
                .append(" ratedEU/t=")
                .append(machine.getMaxInputEu())
                .append(" inputV=")
                .append(machine.getMaxInputVoltage())
                .append(" threadSlots=")
                .append(machine.getTotalRecipeThreads())
                .append(" parallelLimit=")
                .append(machine.getMaxParallelRecipes())
                .append(" busSlots=")
                .append(input.getStorageSlotCount())
                .append(" outputCapacity=")
                .append(
                    products.getProvider()
                        .getCacheCapacity())
                .append('\n');
        }

        boolean link() throws Exception {
            if (linked) return true;
            require(ticks <= 240, "AE bus did not join the powered storage grid");
            if (input.getProxy()
                .getNode() == null
                || aePower.getProxy()
                    .getNode() == null)
                return false;
            if (input.getProxy()
                .getNode()
                .getGrid()
                != aePower.getProxy()
                    .getNode()
                    .getGrid())
                AEApi.instance()
                    .createGridConnection(
                        input.getProxy()
                            .getNode(),
                        aePower.getProxy()
                            .getNode());
            linked = input.getProxy()
                .isActive();
            return linked;
        }

        private void checkPassthroughSave() {
            var tag = new NBTTagCompound();
            machine.saveNBTData(tag);
            var tile = new BaseMetaTileEntity();
            tile.setWorldObj(controller.getWorld());
            tile.setInitialValuesAsNBT(null, (short) GTNRMachineID.LargeOreProcessor.id);
            var restored = (LargeOreProcessor) tile.getMetaTileEntity();
            restored.loadNBTData(tag);
            require(!restored.isPassthroughEnabled(), "disabled passthrough did not survive reload");
            tag.removeTag("orePassthrough");
            restored.loadNBTData(tag);
            require(restored.isPassthroughEnabled(), "legacy ore processor did not default to passthrough");
            require(!machine.isPassthroughEnabled(), "passthrough leaked between controllers");
        }

        // Run after the timed trials so the extra ME stock never affects their throughput measurements.
        private boolean checkPassthrough() throws Exception {
            require(++passthroughTicks < WAIT_TICKS, "passthrough toggle stalled");
            if (passthroughTicks == 1) {
                require(machine.isPassthroughEnabled(), "new ore processor should forward by default");
                machine.setPassthroughEnabled(false);
                checkPassthroughSave();
                completedBeforeToggle = machine.recipesDone;
                input.setAutoPullItemList(false);
                var inventory = input.getProxy()
                    .getStorage()
                    .getItemInventory();
                for (var item : List.of(ores.get(0), unhandled, ores.get(1))) {
                    require(
                        inventory.injectItems(AEItemStack.create(item.input), Actionable.MODULATE, source) == null,
                        "ME cells rejected " + item.name);
                }
                input.setAutoPullItemList(true);
                require(offers().size() == 3, "missing mixed ME inputs");
                controller.enableWorking();
                return false;
            }
            long forwarded = actualOutput().getOrDefault(key(unhandled.input), 0L);
            if (!machine.isPassthroughEnabled()) {
                require(
                    stock(unhandled) == unhandled.input.stackSize && forwarded == 0,
                    "extracted unhandled ME items");
                if (stock(ores.get(0)) != 0 || stock(ores.get(1)) != 0
                    || !machine.getRecipeThreadTasks()
                        .isEmpty())
                    return false;
                require(machine.recipesDone == completedBeforeToggle + 2, "unexpected task while passthrough was off");
                machine.setPassthroughEnabled(true);
                return false;
            }
            if (forwarded == 0) return false;
            require(
                stock(unhandled) == 0 && forwarded == unhandled.input.stackSize
                    && machine.recipesDone == completedBeforeToggle + 3,
                "passthrough did not resume exactly once");
            reports.append(
                "passthrough PASS: legacy and saved settings, two ores processed, 37 paper retained then forwarded\n");
            return true;
        }

        private final class Trial {

            final List<Ore> selected;
            final String name;
            final long[] previous;
            final long atStart = machine.recipesDone;
            final Set<RecipeThreadTask> seen = java.util.Collections.newSetFromMap(new IdentityHashMap<>());
            final Map<String, Long> expectedOffers = new HashMap<>();
            final Map<String, Long> expectedOutput = new HashMap<>();
            final Map<String, Long> originalOutput = actualOutput();
            long initialStock, expectedCrafts, startedParallels, peakUse;
            boolean done;
            int lastStarts;
            long lastTileTick, activeCpuNs, enabledControllerNs;
            final List<Long> workTicks = new ArrayList<>();
            final List<Long> controllerTicks = new ArrayList<>();
            final List<Long> busTicks = new ArrayList<>();
            int readyWait, age, firstStart = -1, drainedAt = -1, completedAt = -1, peakLive, peakStarts,
                largestParallel;
            final int slots = machine.getTotalRecipeThreads();

            Trial(List<Ore> selected, String name) throws Exception {
                this.selected = selected;
                this.name = name;
                previous = new long[selected.size()];
                input.setAutoPullItemList(false);
                machine.fixAllIssues();
                var inventory = input.getProxy()
                    .getStorage()
                    .getItemInventory();
                require(!input.isAutoPullItemList(), "did not leave automatic mode before stocking grid");
                for (int i = 0; i < input.getStorageSlotCount(); i++)
                    require(input.getSlotConfig(i) == null, "previous marks survived");
                input.setMinAutoPullStackSize(1);
                for (int i = 0; i < selected.size(); i++) {
                    Ore ore = selected.get(i);
                    int dose = selected.size() == 1 ? SINGLE_ITEMS : MIXED_ITEMS_PER_KIND;
                    long batches = Math.max(1, dose / ore.input.stackSize);
                    long amount = batches * ore.input.stackSize;
                    require(stock(ore) == 0, "unexpected initial stock " + ore.name);
                    require(
                        inventory.injectItems(
                            AEItemStack.create(ore.input)
                                .setStackSize(amount),
                            Actionable.MODULATE,
                            source) == null,
                        "ME cells rejected " + ore.name);
                    require(stock(ore) == amount, "ME did not store " + amount + " of " + ore.name);
                    initialStock += amount;
                    expectedCrafts += batches;
                    previous[i] = amount;
                    reports.append(name)
                        .append(' ')
                        .append(ore.name)
                        .append(" id=")
                        .append(key(ore.input))
                        .append(" quantity=")
                        .append(amount)
                        .append(" perRecipe=")
                        .append(ore.input.stackSize)
                        .append('\n');
                }
                input.setAutoPullItemList(true);
                require(input.isAutoPullItemList(), "did not enter automatic mode");
                for (int i = 0; i < selected.size(); i++) expectedOffers.put(key(selected.get(i).input), previous[i]);
            }

            boolean marksReady() {
                var quoted = offers();
                if (!quoted.equals(expectedOffers)) {
                    require(
                        ++readyWait <= 2 * input.getAutoPullRefreshTime() + 20,
                        "automatic marks/offers do not match ME stock: " + quoted + " vs " + expectedOffers);
                    return false;
                }
                require(
                    machine.getRecipeThreadTasks()
                        .isEmpty() && slots > 8,
                    "insufficient slots or pending tasks");
                return true;
            }

            boolean sample(long serverTickNs, long serverCpuNs) throws Exception {
                age++;
                long tileTick = controller.getTimer();
                require(
                    tileTick == lastTileTick + 1,
                    name + " controller stopped ticking at " + lastTileTick + " (now " + tileTick + ")");
                lastTileTick = tileTick;
                long controllerNs = lastTickNs(controller);
                long busNs = lastTickNs((CommonBaseMetaTileEntity) input.getBaseMetaTileEntity());
                int starts = 0, live = 0, newParallel = 0, types = 0;
                long used = 0, remaining = 0, chargedRuns = 0;
                for (RecipeThreadTask task : machine.getRecipeThreadTasks()) {
                    require(task.getThread() >= 0 && task.getThread() < slots, "task outside available slots");
                    if (!task.isFinished()) {
                        live++;
                        used = Math.addExact(used, task.getEUt());
                    }
                    if (!seen.add(task)) continue;
                    starts++;
                    largestParallel = Math.max(largestParallel, task.getParallels());
                    newParallel = Math.addExact(newParallel, task.getParallels());
                    var itemTags = task.getOutputs()
                        .save()
                        .getTagList("items", 10);
                    require(itemTags.tagCount() > 0, "ore task has no item products");
                    for (int p = 0; p < itemTags.tagCount(); p++) {
                        var tag = itemTags.getCompoundTagAt(p);
                        String id = key(GTUtility.loadItem(tag, "stack"));
                        require(
                            selected.stream()
                                .noneMatch(ore -> id.equals(key(ore.input))),
                            "ore passed through unprocessed: " + id);
                        expectedOutput.merge(id, Long.parseLong(tag.getString("amount")), Math::addExact);
                    }
                }
                for (int i = 0; i < selected.size(); i++) {
                    long now = stock(selected.get(i));
                    long debit = previous[i] - now;
                    int per = selected.get(i).input.stackSize;
                    require(debit >= 0 && debit % per == 0, "non-recipe debit for " + selected.get(i).name);
                    chargedRuns += debit / per;
                    previous[i] = now;
                    remaining += now;
                    if (now > 0) types++;
                }
                lastStarts = starts;
                if (starts > 0 && firstStart < 0) firstStart = age;
                if (completedAt < 0) enabledControllerNs += controllerNs;
                if (firstStart > 0 && completedAt < 0) {
                    activeCpuNs += serverCpuNs;
                    workTicks.add(serverTickNs);
                    controllerTicks.add(controllerNs);
                    busTicks.add(busNs);
                }
                peakUse = Math.max(peakUse, used);
                peakLive = Math.max(peakLive, live);
                if (budgetMicros == 1) require(starts <= 1, name + ": " + starts + " admissions under a 1us budget");
                peakStarts = Math.max(peakStarts, starts);
                startedParallels += newParallel;
                long spare = machine.getMaxInputEu() - used;
                long stored = power.getBaseMetaTileEntity()
                    .getStoredEU();
                trace.append(name)
                    .append(',')
                    .append(age)
                    .append(',')
                    .append(live)
                    .append(',')
                    .append(starts)
                    .append(',')
                    .append(newParallel)
                    .append(',')
                    .append(used)
                    .append(',')
                    .append(spare)
                    .append(',')
                    .append(stored)
                    .append(',')
                    .append(slots)
                    .append(',')
                    .append(types)
                    .append(',')
                    .append(remaining)
                    .append(',')
                    .append(machine.recipesDone - atStart)
                    .append(',')
                    .append(
                        products.getProvider()
                            .getCachedAmount())
                    .append(',')
                    .append(serverTickNs)
                    .append(',')
                    .append(serverCpuNs)
                    .append(',')
                    .append(controllerNs)
                    .append(',')
                    .append(busNs)
                    .append('\n');
                require(
                    newParallel == chargedRuns,
                    "started parallels=" + newParallel + " but charged recipes=" + chargedRuns);
                require(
                    spare >= 0 && stored > 0 && machine.getTotalRecipeThreads() == slots && machine.mMachine,
                    "power, structure or total-slot invariant failed");
                require(
                    age < WAIT_TICKS,
                    name + " stalled with "
                        + remaining
                        + " stock, reason="
                        + machine.getCheckRecipeResult()
                            .getID()
                        + ", completeTick="
                        + completedAt
                        + ", autoMarks="
                        + offers());
                if (remaining == 0 && drainedAt < 0) drainedAt = age;
                if (remaining > 0 || !machine.getRecipeThreadTasks()
                    .isEmpty()) return false;
                if (completedAt < 0) completedAt = age;
                if (!offers().isEmpty()) return false; // Normal periodic refresh removes depleted automatic marks.
                require(
                    startedParallels == expectedCrafts && machine.recipesDone - atStart == expectedCrafts,
                    "incomplete crafts");
                Map<String, Long> actual = actualOutput();
                originalOutput.forEach((id, n) -> actual.merge(id, -n, Long::sum));
                actual.values()
                    .removeIf(n -> n == 0L);
                require(
                    !expectedOutput.isEmpty() && expectedOutput.equals(actual),
                    "output amount/type mismatch: " + expectedOutput + " vs " + actual);
                return true;
            }

            String summary() {
                long activeControllerNs = controllerTicks.stream()
                    .mapToLong(Long::longValue)
                    .sum();
                return name + " controllerMsPer1000Items="
                    + activeControllerNs / (1000.0 * initialStock)
                    + " enabledThroughCompleteControllerTotalMs="
                    + enabledControllerNs / 1e6
                    + " workTicks="
                    + workTicks.size()
                    + " activeServerThreadCpuTotalMs="
                    + activeCpuNs / 1e6
                    + metrics("serverWorkTick", workTicks)
                    + metrics("controllerTile", controllerTicks)
                    + metrics("inputBusTile", busTicks)
                    + " oreTypes="
                    + selected.size()
                    + " stock="
                    + initialStock
                    + " tasksStarted="
                    + seen.size()
                    + " parallelsCompleted="
                    + startedParallels
                    + " maxTaskParallel="
                    + largestParallel
                    + " peakTasks="
                    + peakLive
                    + " peakStartsPerTick="
                    + peakStarts
                    + " firstStartTick="
                    + firstStart
                    + " drainedTick="
                    + drainedAt
                    + " completeTick="
                    + completedAt
                    + " activeDrainTicks="
                    + (drainedAt - firstStart + 1)
                    + " activeCompleteTicks="
                    + (completedAt - firstStart + 1)
                    + " autoClearTick="
                    + age
                    + " totalSlots="
                    + slots
                    + " peakEU/t="
                    + peakUse
                    + " outputItems="
                    + expectedOutput.values()
                        .stream()
                        .mapToLong(Long::longValue)
                        .sum();
            }
        }

        private Map<String, Long> offers() {
            Map<String, Long> amounts = new HashMap<>();
            for (var slot : input.getStorageSlots()) {
                if (slot != null) require(
                    amounts.put(key(slot.config), (long) slot.extractedAmount) == null,
                    "duplicate automatic mark");
            }
            return amounts;
        }

        private Map<String, Long> actualOutput() {
            var result = new HashMap<String, Long>();
            for (var stack : products.getProvider()
                .getCacheList()) result.merge(key(stack.getItemStack()), stack.getStackSize(), Long::sum);
            return result;
        }

        private long stock(Ore ore) throws Exception {
            var request = AEItemStack.create(ore.input)
                .setStackSize(Long.MAX_VALUE);
            var found = input.getProxy()
                .getStorage()
                .getItemInventory()
                .extractItems(request, Actionable.SIMULATE, source);
            return found == null ? 0 : found.getStackSize();
        }

    }

    private long lastTickNs(CommonBaseMetaTileEntity tile) throws IllegalAccessException {
        return Integer.toUnsignedLong(tile.getTimeStatistics()[profilerIndex.getInt(tile)]);
    }

    private static String metrics(String prefix, List<Long> samples) {
        samples.sort(Long::compareTo);
        long total = samples.stream()
            .mapToLong(Long::longValue)
            .sum();
        return " " + prefix
            + "TotalMs="
            + total / 1e6
            + " "
            + prefix
            + "P95Ms="
            + samples.get((int) Math.ceil(samples.size() * .95) - 1) / 1e6
            + " "
            + prefix
            + "P99Ms="
            + samples.get((int) Math.ceil(samples.size() * .99) - 1) / 1e6
            + " "
            + prefix
            + "MaxMs="
            + samples.get(samples.size() - 1) / 1e6;
    }

    private static BaseMetaTileEntity place(World world, int x, int y, int z, int id) {
        require(world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3), "failed to place GT machine " + id);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        tile.setInitialValuesAsNBT(null, (short) id);
        tile.setFrontFacing(ForgeDirection.NORTH);
        return tile;
    }

    private static void placeAE(World world, int x, int y, int z, ITileDefinition definition) {
        ItemStack stack = definition.maybeStack(1)
            .get();
        require(
            world.setBlock(x, y, z, Block.getBlockFromItem(stack.getItem()), stack.getItemDamage(), 3),
            "failed to place AE block");
    }

    private record Ore(String name, ItemStack input) {}

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
