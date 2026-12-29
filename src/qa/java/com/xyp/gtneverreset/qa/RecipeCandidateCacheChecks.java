package com.xyp.gtneverreset.qa;

import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Iterator;
import java.util.List;
import java.util.concurrent.TimeUnit;

import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME.PatternSlot;
import com.xyp.gtneverreset.common.machine.multiMachineBase.CrossRecipeProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeCandidateCache;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadInputPreflight;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadOutputs;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.multiblock.LargeOreProcessor;
import com.xyp.gtneverreset.common.machine.multiblock.OreRecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiblock.UniversalJointFactory;
import com.xyp.gtneverreset.common.me.LongCircuitBuffer;
import com.xyp.gtneverreset.common.me.PatternInputScheduler;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.PatternRecipeRouting;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.mixins.late.gregtech.RecipeMapLookupAccessor;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import appeng.api.AEApi;
import appeng.api.implementations.ICraftingPatternItem;
import appeng.api.networking.crafting.ICraftingPatternDetails;
import appeng.container.ContainerNull;
import appeng.me.helpers.AENetworkProxy;
import appeng.util.inv.MEInventoryCrafting;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.GTValues;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.VoidingMode;
import gregtech.api.logic.ProcessingLogic;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchEnergy;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.metatileentity.implementations.MTEHatchOutput;
import gregtech.api.metatileentity.implementations.MTEHatchOutputBus;
import gregtech.api.metatileentity.implementations.MTEHatchOutputBusCompressed;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMapBackend;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.recipe.lookup.GTItemStackLookupIngredient;
import gregtech.api.recipe.lookup.GTOreDictLookupIngredient;
import gregtech.api.recipe.lookup.GTRecipeLookup;
import gregtech.api.recipe.lookup.GTRecipeLookupIngredient;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.common.tileentities.machines.MTEHatchInputBusME;

@Mod(
    modid = "recipecacheqa",
    name = "Recipe candidate cache QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class RecipeCandidateCacheChecks {

    private final Item materialItem = new Item().setHasSubtypes(true);
    private final Item productItem = new Item().setHasSubtypes(true);

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        GameRegistry.registerItem(materialItem, "candidate_bucket_material");
        GameRegistry.registerItem(productItem, "candidate_bucket_product");
    }

    @Mod.EventHandler
    public void ready(FMLServerStartedEvent event) throws Exception {
        Path result = Path.of(System.getProperty("gtnr.recipe.cache.result"));
        try {
            checkLookup();
            checkLiveInputs();
            checkOreProcessingRoutes();
            checkOrePowerRetry();
            checkFillPowerAccounting();
            checkPowerSetup();
            checkForeignStockingBusPreflight();
            checkThreadOutputs();
            checkSingleDeliveries();
            checkAssemblies();
            ActivePatternSlotChecks.verify(
                MinecraftServer.getServer()
                    .worldServerForDimension(0));
            benchmark(result.resolveSibling("trie-timing.txt"));
            checkOutputBuckets(result.resolveSibling("product-bucket-timing.csv"));
            Files.writeString(result, "PASS\n");
        } catch (Throwable error) {
            Files.writeString(result, "FAIL " + error + "\n");
            throw new AssertionError(error);
        } finally {
            MinecraftServer.getServer()
                .initiateShutdown();
        }
    }

    private static void checkLookup() throws InterruptedException {
        Iterator<GTRecipe> samples = RecipeMaps.assemblerRecipes.getAllRecipes()
            .iterator();
        GTRecipe first = samples.next(), second = samples.next();
        List<GTRecipeLookupIngredient> a = List.of(new GTOreDictLookupIngredient(1));
        List<GTRecipeLookupIngredient> b = List.of(new GTOreDictLookupIngredient(2));
        GTRecipeLookup lookup = new GTRecipeLookup();
        lookup.add(first, List.of(a));
        lookup.add(second, List.of(b));
        Class<?> nativeIterator = lookup.iterator(a)
            .getClass();
        try (var scope = RecipeCandidateCache.enter()) {
            checkWarm(lookup, List.of(a.get(0), b.get(0)), List.of(first, second), nativeIterator);
            checkWarm(lookup, List.of(b.get(0), a.get(0)), List.of(second, first), nativeIterator);
            List<GTRecipeLookupIngredient> empty = List.of(new GTOreDictLookupIngredient(3));
            checkWarm(lookup, empty, List.of(), nativeIterator);
            lookup.add(second, List.of(empty));
            checkWarm(lookup, empty, List.of(second), nativeIterator);
            GTRecipeLookup replacement = new GTRecipeLookup();
            replacement.add(first, List.of(empty));
            checkWarm(replacement, empty, List.of(first), nativeIterator);
        }
        if (lookup.iterator(a)
            .getClass() != nativeIterator) throw new AssertionError("scope leaked");
    }

    private static void checkLiveInputs() {
        ItemStack input = new ItemStack(Items.firework_charge, 4);
        input.setTagCompound(new NBTTagCompound());
        input.getTagCompound()
            .setString("fixture", "recipe-cache");
        GTRecipe recipe = GTValues.RA.stdBuilder()
            .itemInputs(input.copy())
            .itemOutputs(new ItemStack(Items.emerald))
            .nbtSensitive()
            .duration(20)
            .eut(8)
            .addTo(RecipeMaps.compressorRecipes)
            .iterator()
            .next();
        try (var scope = RecipeCandidateCache.enter()) {
            for (int i = 0; i < 20; i++) {
                ItemStack probe = input.copy();
                if (i % 3 == 1) probe.stackSize = 3;
                if (i % 3 == 2) probe.getTagCompound()
                    .setString("fixture", "other");
                boolean matched = RecipeMaps.compressorRecipes.findRecipeQuery()
                    .items(probe)
                    .findAll()
                    .anyMatch(candidate -> candidate == recipe);
                if (matched != (i % 3 == 0)) throw new AssertionError("live quantity/NBT validation");
            }
        }
    }

    private static void checkOreProcessingRoutes() {
        ItemStack borax = Materials.Borax.getDust(1);
        for (Materials salt : List.of(Materials.Salt, Materials.RockSalt)) {
            checkOreOutput(OrePrefixes.crushedPurified, salt, borax, 1000, 1111);
            checkOreOutput(OrePrefixes.ore, salt, borax, 1000, 1000, 1000, 1000, 1111, 1111, 1111, 1111);
        }
        checkOreOutput(OrePrefixes.crushedPurified, Materials.Diamond, Materials.Diamond.getGems(1), 4500);
        checkOreOutput(OrePrefixes.crushedPurified, Materials.Spodumene, Materials.Spodumene.getGems(1), 2500);
    }

    private static void checkOreOutput(OrePrefixes prefix, Materials material, ItemStack output, Integer... chances) {
        ItemStack input = GTOreDictUnificator.get(prefix, material, 1);
        GTRecipe recipe = GTNRRecipeMaps.ORE_PROCESSING_RECIPES.findRecipeQuery()
            .items(input)
            .find();
        if (recipe == null) throw new AssertionError("missing ore processing recipe for " + prefix + material.mName);
        List<Integer> actual = new ArrayList<>();
        for (int i = 0; i < recipe.mOutputs.length; i++) {
            ItemStack stack = recipe.mOutputs[i];
            if (GTUtility.areStacksEqual(stack, output) && stack.stackSize == output.stackSize)
                actual.add(recipe.getOutputChance(i));
        }
        actual.sort(Integer::compareTo);
        if (!actual.equals(Arrays.asList(chances)))
            throw new AssertionError(prefix + material.mName + " produced " + output + " with chances " + actual);
    }

    private static void checkOrePowerRetry() {
        ItemStack input = new ItemStack(Items.record_wait, 4);
        GTValues.RA.stdBuilder()
            .itemInputs(input.copy())
            .itemOutputs(new ItemStack(Items.quartz))
            .duration(40)
            .eut(32)
            .addTo(GTNRRecipeMaps.ORE_PROCESSING_RECIPES);
        var logic = new OreRecipeThreadProcessingLogic();
        var machine = (LargeOreProcessor) place(
            MinecraftServer.getServer()
                .worldServerForDimension(0),
            7,
            GTNRMachineID.LargeOreProcessor).getMetaTileEntity();
        logic.setMachine(machine)
            .setRecipeMapSupplier(() -> GTNRRecipeMaps.ORE_PROCESSING_RECIPES)
            .setAvailableVoltage(32)
            .setAvailableAmperage(1)
            .setMaxParallel(1)
            .setVoidProtection(false, false);
        logic.setInputItems(input)
            .setInputFluids();
        logic.prepareRecipe(8);
        var result = logic.process();
        if (result.wasSuccessful() || !logic.shouldRetryWithMorePower(result) || input.stackSize != 4)
            throw new AssertionError("ore recipe must retry a power-limited candidate");
        ItemStack shortSlot = input.copy();
        shortSlot.stackSize--;
        logic.setInputItems(shortSlot);
        result = logic.process();
        if (result.wasSuccessful() || !logic.shouldRetryWithMorePower(result))
            throw new AssertionError("a later incomplete slot must not hide the earlier power-limited candidate");
        logic.setInputItems(input);
        logic.prepareRecipe(32);
        if (!logic.process()
            .wasSuccessful() || !logic.commitInputs() || input.stackSize != 0)
            throw new AssertionError("ore retry must start and debit exactly once");
        input.stackSize = 3;
        logic.prepareRecipe(32);
        result = logic.process();
        if (result.wasSuccessful() || logic.shouldRetryWithMorePower(result) || input.stackSize != 3)
            throw new AssertionError("insufficient ore input cannot benefit from more power");
        logic.finishRecipe();
    }

    private static void checkPowerSetup() throws Exception {
        var world = MinecraftServer.getServer()
            .worldServerForDimension(0);
        var create = GTNRMultiBlockBase.class.getDeclaredMethod("createProcessingLogic");
        var setup = GTNRMultiBlockBase.class.getDeclaredMethod("setupProcessingLogic", ProcessingLogic.class);
        var voltage = ProcessingLogic.class.getDeclaredField("availableVoltage");
        var amps = ProcessingLogic.class.getDeclaredField("availableAmperage");
        var amperageOC = ProcessingLogic.class.getDeclaredField("amperageOC");
        for (var member : List.of(create, setup, voltage, amps, amperageOC)) member.setAccessible(true);
        for (var id : List.of(
            GTNRMachineID.UniversalJointFactory,
            GTNRMachineID.PetrochemicalPlant,
            GTNRMachineID.PlatinumProcessingPlant)) {
            var tile = new BaseMetaTileEntity();
            tile.setWorldObj(world);
            tile.setInitialValuesAsNBT(null, (short) id.id);
            var machine = (GTNRMultiBlockBase<?>) tile.getMetaTileEntity();
            var energy = new BaseMetaTileEntity();
            energy.setWorldObj(world);
            energy.setInitialValuesAsNBT(
                null,
                (short) ItemList.Hatch_Energy_MV.get(1)
                    .getItemDamage());
            machine.mEnergyHatches.add((MTEHatchEnergy) energy.getMetaTileEntity());
            var logic = create.invoke(machine);
            setup.invoke(machine, logic);
            boolean nativePower = id != GTNRMachineID.UniversalJointFactory;
            if (voltage.getLong(logic) != 128 || amps.getLong(logic) != (nativePower ? 1 : 2)
                || amperageOC.getBoolean(logic) != nativePower)
                throw new AssertionError("power setup changed for " + id);
        }
    }

    private static void checkFillPowerAccounting() throws Exception {
        World world = MinecraftServer.getServer()
            .worldServerForDimension(0);
        var machine = new FillPowerProbe();
        var controller = new BaseMetaTileEntity();
        controller.setWorldObj(world);
        controller.setMetaTileEntity(machine);
        machine.setBaseMetaTileEntity(controller);
        var outputs = new RecipeThreadOutputs(null, new FluidStack[] { new FluidStack(FluidRegistry.WATER, 1) });
        var tasks = new NBTTagList();
        tasks.appendTag(new RecipeThreadTask(0, 13, 20, 1, outputs).save());
        tasks.appendTag(new RecipeThreadTask(1, 47, 1, 1, outputs, 1).save());
        tasks.appendTag(new RecipeThreadTask(4, 61, 20, 1, outputs).save());
        var tag = new NBTTagCompound();
        tag.setTag("gtnrRecipeThreads", tasks);
        machine.loadNBTData(tag);
        var original = machine.getRecipeThreadTasks();
        if (original != machine.getRecipeThreadTasks()) throw new AssertionError("unchanged task order was recopied");
        machine.loadNBTData(tag);
        if (original.size() != 3 || original.get(0) == machine.getRecipeThreadTasks()
            .get(0)) throw new AssertionError("reload retained task references");
        machine.mMachine = true;
        machine.fixAllIssues();
        controller.enableWorking();
        // No fluid output hatch: the finished water ledger still occupies its thread.
        machine.setVoidingMode(VoidingMode.VOID_ITEM);
        var tile = new BaseMetaTileEntity();
        tile.setWorldObj(world);
        tile.setInitialValuesAsNBT(
            null,
            (short) ItemList.Hatch_Input_Bus_HV.get(1)
                .getItemDamage());
        var bus = (MTEHatchInputBus) tile.getMetaTileEntity();
        machine.mInputBusses.add(bus);
        var field = GTNRMultiBlockBase.class.getDeclaredField("patternScheduler");
        field.setAccessible(true);
        var scheduler = (PatternInputScheduler) field.get(machine);
        scheduler.beginPass(List.of(), false);
        try {
            machine.attempt(bus, true, true);
            machine.attempt(bus, true, false);
            if (machine.getRecipeThreadTasks()
                .size() != 4) throw new AssertionError("failed start was retained");
            machine.attempt(bus, false, false);
            machine.capacity = 6;
            machine.attempt(bus, false, false);
            machine.capacity = 4;
            machine.attempt(bus, false, false);
        } finally {
            scheduler.endPass();
        }
        var reused = new NBTTagCompound();
        machine.saveNBTData(reused);
        var oldJobs = reused.getTagList("gtnrRecipeThreads", 10);
        if (oldJobs.getCompoundTagAt(0)
            .getCompoundTag("outputs")
            .getTagList("fluids", 10)
            .tagCount() != 1) throw new AssertionError("missing saved water");
        var replacement = new NBTTagList();
        replacement.appendTag(new RecipeThreadTask(0, 1, 2, 3, new RecipeThreadOutputs(null, null)).save());
        var empty = new NBTTagCompound();
        empty.setTag("gtnrRecipeThreads", replacement);
        machine.loadNBTData(empty);
        machine.saveNBTData(reused);
        var newJobs = reused.getTagList("gtnrRecipeThreads", 10);
        if (newJobs.tagCount() != 1 || newJobs == oldJobs
            || !newJobs.getCompoundTagAt(0)
                .hasKey("outputs", 10)
            || newJobs.getCompoundTagAt(0)
                .getCompoundTag("outputs")
                .getTagList("fluids", 10)
                .tagCount() != 0)
            throw new AssertionError("reusing the save tag retained stale outputs");
    }

    private static final class FillPowerProbe extends LargeOreProcessor {

        private int capacity = 4;
        private boolean checkShare;

        private FillPowerProbe() {
            super("qa.fill.power");
        }

        @Override
        public int getMaxRecipeThreads() {
            return capacity;
        }

        @Override
        public long getMaxInputVoltage() {
            return 128;
        }

        @Override
        public long getMaxInputEu() {
            return 2048;
        }

        private void attempt(MTEHatchInputBus bus, boolean supply, boolean accept) {
            bus.setInventorySlotContents(0, supply ? new ItemStack(Items.record_wait, 4) : null);
            checkShare = true;
            var before = getRecipeThreadTasks();
            startRecipeProcessing();
            var result = checkProcessing();
            if (checkShare || result.wasSuccessful() != supply) throw new AssertionError("fill probe recipe " + result);
            var pending = getRecipeThreadTasks();
            if (supply && before.size() + 1 != pending.size()) throw new AssertionError("stale tentative job list");
            setCheckRecipeResult(accept ? result : CheckRecipeResultRegistry.NO_RECIPE);
            endRecipeProcessing();
            if (!getRecipeThreadTasks().equals(accept ? pending : before))
                throw new AssertionError("task order after commit or rollback");
        }

        @Override
        protected void setupProcessingLogic(ProcessingLogic logic) {
            if (checkShare) {
                checkShare = false;
                long used = 0;
                int occupied = 0;
                for (var task : getRecipeThreadTasks()) {
                    if (task.getThread() >= capacity) continue;
                    occupied++;
                    if (!task.isFinished()) used += task.getEUt();
                }
                long share = (getMaxInputEu() - used) / Math.max(1, capacity - occupied);
                if (usedThreadPower() != used || availableThreadPower() != share) throw new AssertionError(
                    "fill power mismatch: capacity=" + capacity
                        + ", occupied="
                        + occupied
                        + ", expected EU/t="
                        + used
                        + ", expected share="
                        + share);
            }
            super.setupProcessingLogic(logic);
        }
    }

    private static void checkForeignStockingBusPreflight() {
        World world = MinecraftServer.getServer()
            .worldServerForDimension(0);
        var machine = (LargeOreProcessor) place(world, 9, GTNRMachineID.LargeOreProcessor).getMetaTileEntity();
        var tile = new BaseMetaTileEntity();
        tile.setWorldObj(world);
        var bus = new MTEHatchInputBusME("qa.foreign.stocking.bus", true, 8, new String[0], null) {

            @Override
            public AENetworkProxy getProxy() {
                throw new AssertionError("preflight accessed a foreign ME stocking bus");
            }
        };
        bus.setBaseMetaTileEntity(tile);
        machine.mInputBusses.add(bus);
        if (!bus.isValid() || !RecipeThreadInputPreflight.check(machine, new OreRecipeThreadProcessingLogic())
            .wasSuccessful())
            throw new AssertionError("foreign ME stocking bus must retain its own recipe transaction");
    }

    private static void checkSingleDeliveries() {
        var pattern = new ItemStack(Items.paper);
        if (PatternRecipeMap.name(pattern) != null) throw new AssertionError("unmarked pattern acquired a map");
        PatternRecipeMap.write(pattern, "test-map");
        if (!"test-map".equals(PatternRecipeMap.name(pattern))) throw new AssertionError("explicit map was lost");
        pattern.getTagCompound()
            .setInteger(PatternRecipeMap.KEY, 1);
        if (!"".equals(PatternRecipeMap.name(pattern))) throw new AssertionError("malformed map became unmarked");

        var buffer = new LongCircuitBuffer(null, () -> {}, new ArrayList<>(), new ArrayList<>());
        var molds = new ItemStack[0];
        var table = new MEInventoryCrafting(new ContainerNull(), 2, 1);
        var iron = AEItemStack.create(new ItemStack(Items.iron_ingot));
        table.setInventorySlotContents(1, iron.setStackSize(Long.MAX_VALUE));
        if (!buffer.insert(table, molds)) throw new AssertionError("initial long item delivery");
        table.setInventorySlotContents(1, iron.setStackSize(1));
        if (buffer.insert(table, molds) || buffer.storedItems()
            .get(0)
            .getStackSize() != Long.MAX_VALUE) throw new AssertionError("overflow changed buffered item total");
        buffer.itemViews()
            .get(0).stackSize--;
        if (!buffer.insert(table, molds) || buffer.storedItems()
            .get(0)
            .getStackSize() != Long.MAX_VALUE) throw new AssertionError("partial debit was not settled before refill");
        table.setInventorySlotContents(0, AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 144)));
        if (buffer.insert(table, molds) || !buffer.storedFluids()
            .isEmpty()) throw new AssertionError("failed batch retained its first ingredient");
        table = new MEInventoryCrafting(new ContainerNull(), 1, 1);
        table.setInventorySlotContents(0, AEFluidStack.create(new FluidStack(FluidRegistry.WATER, 144)));
        if (!buffer.insert(table, molds)) throw new AssertionError("single fluid delivery");
        buffer.fluidViews()
            .get(0).amount -= 44;
        if (!buffer.insert(table, molds) || buffer.storedFluids()
            .get(0)
            .getStackSize() != 244) throw new AssertionError("partial fluid debit lost across refill");
    }

    private static void checkThreadOutputs() {
        World world = MinecraftServer.getServer()
            .worldServerForDimension(0);
        var controller = (UniversalJointFactory) place(world, 8, GTNRMachineID.UniversalJointFactory)
            .getMetaTileEntity();
        var tile = new BaseMetaTileEntity();
        tile.setWorldObj(world);
        tile.setInitialValuesAsNBT(
            null,
            (short) ItemList.Hatch_Output_Bus_HV.get(1)
                .getItemDamage());
        var bus = (MTEHatchOutputBus) tile.getMetaTileEntity();
        controller.mOutputBusses.add(bus);
        controller.setVoidingMode(VoidingMode.VOID_NONE);
        var mixed = new RecipeThreadOutputs(
            new ItemStack[] { new ItemStack(Items.diamond) },
            new FluidStack[] { new FluidStack(FluidRegistry.WATER, 1000) });
        if (mixed.flush(controller) || bus.getStackInSlot(0) != null
            || !BigInteger.ONE.equals(mixed.getItemAmount(new ItemStack(Items.diamond)))
            || !BigInteger.valueOf(1000)
                .equals(mixed.getFluidAmount(new FluidStack(FluidRegistry.WATER, 1))))
            throw new AssertionError("blocked fluid must not commit either channel or reduce the pending amounts");
        controller.setVoidingMode(VoidingMode.VOID_FLUID);
        if (!mixed.flush(controller) || bus.getStackInSlot(0).stackSize != 1)
            throw new AssertionError("unblocked mixed output must commit once");
        controller.setVoidingMode(VoidingMode.VOID_NONE);
        for (int i = 0; i < bus.getSizeInventory(); i++)
            bus.setInventorySlotContents(i, new ItemStack(Items.diamond, i == 0 ? 63 : 64));
        var partial = new RecipeThreadOutputs(new ItemStack[] { new ItemStack(Items.diamond, 2) }, null);
        if (partial.flush(controller) || bus.getStackInSlot(0).stackSize != 64)
            throw new AssertionError("partial output must fill exactly one available space");
        bus.setInventorySlotContents(0, null);
        if (!partial.flush(controller) || bus.getStackInSlot(0).stackSize != 1)
            throw new AssertionError("partial retry must commit only the remaining item");
        if (!partial.flush(controller) || bus.getStackInSlot(0).stackSize != 1)
            throw new AssertionError("empty ledger duplicated the last item");

        var hatchTile = new BaseMetaTileEntity();
        hatchTile.setWorldObj(world);
        hatchTile.setInitialValuesAsNBT(
            null,
            (short) ItemList.Hatch_Output_HV.get(1)
                .getItemDamage());
        var hatch = (MTEHatchOutput) hatchTile.getMetaTileEntity();
        controller.mOutputHatches.add(hatch);
        var fluidOnly = new RecipeThreadOutputs(null, new FluidStack[] { new FluidStack(FluidRegistry.WATER, 731) });
        if (!fluidOnly.flush(controller) || !fluidOnly.flush(controller)
            || hatch.getFluid() == null
            || !hatch.getFluid()
                .isFluidEqual(new FluidStack(FluidRegistry.WATER, 1))
            || hatch.getFluid().amount != 731)
            throw new AssertionError("fluid-only output was lost or committed twice");
        checkPartialDeliveries(controller, bus, hatch);
        checkLargeThreadOutput(controller);
        checkSingleItemRouting(world, controller, bus);
    }

    private static void checkSingleItemRouting(World world, UniversalJointFactory controller, MTEHatchOutputBus bus) {
        var tile = new BaseMetaTileEntity();
        tile.setWorldObj(world);
        tile.setInitialValuesAsNBT(
            null,
            (short) ItemList.CompressedOutputBusLuV.get(1)
                .getItemDamage());
        var compressed = (MTEHatchOutputBusCompressed) tile.getMetaTileEntity();
        compressed.setStackLimitOverride(1);
        var inventory = compressed.getAEInventory();
        var product = new ItemStack(Items.diamond, 4);
        product.setTagCompound(new NBTTagCompound());
        product.getTagCompound()
            .setString("order", "tagged");
        var id = GTUtility.ItemId.create(product);
        ItemStack[] batch = { product };
        bus.setInventorySlotContents(0, null);
        controller.mOutputBusses.add(compressed);

        // The compressed bus was added last. A matching locked bus takes precedence over it.
        if (!new RecipeThreadOutputs(batch, null).flush(controller) || bus.getStackInSlot(0) != null
            || !ItemStack.areItemStacksEqual(
                product,
                inventory.getAEStackInSlot(0)
                    .getItemStack()))
            throw new AssertionError("unordered buses ignored GT output priority");
        bus.setLockedItem(product);
        if (!new RecipeThreadOutputs(batch, null).flush(controller)
            || !ItemStack.areItemStacksEqual(product, bus.getStackInSlot(0))
            || inventory.getAEStackInSlot(0)
                .getStackSize() != 4)
            throw new AssertionError("matching locked bus lost priority");
        bus.setInventorySlotContents(0, null);
        bus.setLockedItem(new ItemStack(Items.diamond));
        if (!new RecipeThreadOutputs(batch, null).flush(controller) || bus.getStackInSlot(0) != null
            || inventory.getAEStackInSlot(0)
                .getStackSize() != 8)
            throw new AssertionError("locked bus accepted a different tag");
        bus.clearLock();

        // GT's compressed transaction can consume part of a stack even when storePartial returns false.
        controller.mOutputBusses.remove(bus);
        controller.mOutputBusses.add(bus);
        for (int i = 0; i < inventory.getSlots(); i++)
            inventory.setStackInSlot(i, AEItemStack.create(id.getItemStack(i == 0 ? 63 : 64)));
        var split = new RecipeThreadOutputs(batch, null);
        if (!split.flush(controller) || !split.flush(controller)
            || inventory.getAEStackInSlot(0)
                .getStackSize() != 64
            || !ItemStack.areItemStacksEqual(id.getItemStack(3), bus.getStackInSlot(0)))
            throw new AssertionError("ordered buses lost or duplicated the split stack");

        controller.mOutputBusses.remove(bus);
        inventory.setStackInSlot(0, AEItemStack.create(id.getItemStack(62)));
        var partial = new RecipeThreadOutputs(batch, null);
        if (partial.flush(controller) || inventory.getAEStackInSlot(0)
            .getStackSize() != 64
            || partial.getItemAmount(product)
                .intValueExact() != 2)
            throw new AssertionError("compressed fallback committed a failed probe");
        var restored = RecipeThreadOutputs.load(partial.save());
        if (restored.flush(controller) || restored.getItemAmount(product)
            .intValueExact() != 2) throw new AssertionError("blocked retry lost the tagged remainder");
        inventory.setStackInSlot(0, AEItemStack.create(id.getItemStack(60)));
        if (!restored.flush(controller) || !restored.flush(controller)
            || !ItemStack.areItemStacksEqual(
                id.getItemStack(62),
                inventory.getAEStackInSlot(0)
                    .getItemStack()))
            throw new AssertionError("compressed remainder did not commit exactly once");
    }

    private static void checkPartialDeliveries(UniversalJointFactory controller, MTEHatchOutputBus bus,
        MTEHatchOutput hatch) {
        var diamond = new ItemStack(Items.diamond);
        var water = new FluidStack(FluidRegistry.WATER, 1);
        int capacity = hatch.getCapacity();
        for (int i = 0; i < bus.getSizeInventory(); i++)
            bus.setInventorySlotContents(i, new ItemStack(Items.diamond, i == 0 ? 61 : 64));
        var items = RecipeThreadOutputs
            .scaled(new ItemStack[] { diamond }, new long[] { Long.MAX_VALUE }, new FluidStack[0], new long[0], 3);
        BigInteger left = BigInteger.valueOf(Long.MAX_VALUE)
            .multiply(BigInteger.valueOf(3))
            .subtract(BigInteger.valueOf(3));
        if (items.flush(controller) || bus.getStackInSlot(0).stackSize != 64
            || !items.getItemAmount(diamond)
                .equals(left))
            throw new AssertionError("partial delivery above Long.MAX_VALUE");
        items = RecipeThreadOutputs.load(items.save());
        if (items.flush(controller) || items.deliveryRevision() != 0
            || !items.getItemAmount(diamond)
                .equals(left))
            throw new AssertionError("full bus should retain exact amounts after reload");
        controller.setVoidingMode(VoidingMode.VOID_ITEM);
        if (items.flush(controller) || items.deliveryRevision() != 1
            || !items.getItemAmount(diamond)
                .equals(left.subtract(BigInteger.valueOf(Integer.MAX_VALUE))))
            throw new AssertionError("item void should consume exactly one int-sized slice");
        controller.setVoidingMode(VoidingMode.VOID_NONE);
        hatch.setFillableStack(new FluidStack(FluidRegistry.WATER, capacity - 3));
        var fluids = new RecipeThreadOutputs(
            null,
            new FluidStack[] { new FluidStack(FluidRegistry.WATER, 1 << 30) },
            2,
            null);
        if (fluids.flush(controller) || hatch.getFluid().amount != capacity
            || fluids.getFluidAmount(water)
                .longValueExact() != 2147483645L)
            throw new AssertionError("partial delivery above Integer.MAX_VALUE");
        controller.setVoidingMode(VoidingMode.VOID_FLUID);
        if (!fluids.flush(controller) || hatch.getFluid().amount != capacity
            || fluids.getFluidAmount(water)
                .signum() != 0)
            throw new AssertionError("fluid void must account for the remainder");
        controller.setVoidingMode(VoidingMode.VOID_NONE);
        var mixed = new RecipeThreadOutputs(
            new ItemStack[] { new ItemStack(Items.diamond, 32) },
            new FluidStack[] { new FluidStack(FluidRegistry.WATER, 1000) });
        hatch.setFillableStack(new FluidStack(FluidRegistry.WATER, capacity - 125));
        if (mixed.flush(controller) || mixed.deliveryRevision() != 0 || hatch.getFluid().amount != capacity - 125)
            throw new AssertionError("blocked items allowed a fluid commit");
        bus.setInventorySlotContents(0, null);
        if (mixed.flush(controller) || mixed.flush(controller)
            || mixed.deliveryRevision() != 1
            || bus.getStackInSlot(0).stackSize != 4
            || hatch.getFluid().amount != capacity
            || mixed.getItemAmount(diamond)
                .intValueExact() != 28
            || mixed.getFluidAmount(water)
                .intValueExact() != 875)
            throw new AssertionError("mixed output should commit only the slice accepted by both channels");
        mixed = RecipeThreadOutputs.load(mixed.save());
        hatch.setFillableStack(null);
        if (!mixed.flush(controller) || !mixed.flush(controller)
            || mixed.deliveryRevision() != 1
            || bus.getStackInSlot(0).stackSize != 32
            || hatch.getFluid().amount != 875)
            throw new AssertionError("mixed remainder lost or duplicated after reload");
    }

    private static void checkLargeThreadOutput(UniversalJointFactory controller) {
        var water = new FluidStack(FluidRegistry.WATER, 1);
        var receipts = new ArrayList<Integer>();
        var router = new RecipeThreadOutputs.FluidOutputRouter() {

            public boolean routes(FluidStack stack) {
                return stack.isFluidEqual(water);
            }

            public boolean canStore(List<FluidStack> stacks) {
                return true;
            }

            public void store(List<FluidStack> stacks) {
                for (FluidStack fluid : stacks) receipts.add(fluid.amount);
            }
        };
        var exact = new RecipeThreadOutputs(
            null,
            new FluidStack[] { new FluidStack(FluidRegistry.WATER, Integer.MAX_VALUE) });
        if (!exact.flush(controller, router) || exact.getFluidAmount(water)
            .signum() != 0) throw new AssertionError("INT_MAX did not complete in one output transaction");
        var over = new RecipeThreadOutputs(
            null,
            new FluidStack[] { new FluidStack(FluidRegistry.WATER, 1 << 30) },
            2,
            null);
        if (over.flush(controller, router) || !BigInteger.ONE.equals(over.getFluidAmount(water)))
            throw new AssertionError("INT_MAX + 1 did not leave exactly one unit");
        var restored = RecipeThreadOutputs.load(over.save());
        if (!restored.flush(controller, router) || restored.getFluidAmount(water)
            .signum() != 0
            || !restored.flush(controller, router)
            || !receipts.equals(List.of(Integer.MAX_VALUE, Integer.MAX_VALUE, 1)))
            throw new AssertionError("large output was duplicated or lost across retry and reload: " + receipts);
    }

    private static void checkAssemblies() throws Exception {
        World world = MinecraftServer.getServer()
            .worldServerForDimension(0);
        UniversalJointFactory factory = (UniversalJointFactory) place(world, 0, GTNRMachineID.UniversalJointFactory)
            .getMetaTileEntity();
        factory.setMachineMode(
            factory.getAvailableRecipeMaps()
                .indexOf(RecipeMaps.compressorRecipes));
        ItemStack input = new ItemStack(Items.record_13, 2), output = new ItemStack(Items.gold_nugget);
        GTValues.RA.stdBuilder()
            .itemInputs(input.copy())
            .itemOutputs(output.copy())
            .duration(20)
            .eut(8)
            .addTo(RecipeMaps.compressorRecipes);
        GTNRMachineID[] assemblies = { GTNRMachineID.SuperCraftingInputME, GTNRMachineID.CircuitMEPatternBuffer,
            GTNRMachineID.CrossRecipeMEPatternBuffer };
        CrossRecipeProcessingLogic logic = new CrossRecipeProcessingLogic(factory);
        logic.setMachine(factory)
            .setRecipeMapSupplier(factory::getRecipeMap)
            .setAvailableVoltage(32)
            .setAvailableAmperage(1)
            .setMaxParallel(1)
            .setVoidProtection(false, false);
        for (int i = 0; i < assemblies.length; i++) {
            SuperMTEHatchCraftingInputME hatch = (SuperMTEHatchCraftingInputME) place(world, i + 1, assemblies[i])
                .getMetaTileEntity();
            ItemStack encoded = AEApi.instance()
                .definitions()
                .items()
                .encodedUltimatePattern()
                .maybeStack(1)
                .get();
            NBTTagCompound tag = new NBTTagCompound();
            NBTTagList in = new NBTTagList(), out = new NBTTagList();
            in.appendTag(
                AEItemStack.create(input)
                    .toNBTGeneric());
            out.appendTag(
                AEItemStack.create(output)
                    .toNBTGeneric());
            tag.setTag("in", in);
            tag.setTag("out", out);
            encoded.setTagCompound(tag);
            if (assemblies[i] == GTNRMachineID.CrossRecipeMEPatternBuffer)
                PatternRecipeMap.write(encoded, RecipeMaps.compressorRecipes.unlocalizedName);
            var create = hatch.getClass()
                .getDeclaredMethod("createPatternSlot", ItemStack.class, NBTTagCompound.class);
            create.setAccessible(true);
            var slot = (SuperMTEHatchCraftingInputME.PatternSlot<?>) create.invoke(hatch, encoded, null);
            if (slot.getPatternDetails() == null) throw new AssertionError("failed to decode " + assemblies[i]);
            checkPatternFallback(hatch, encoded, input);
            factory.mDualInputHatches.add(hatch);
            for (int attempt = 0; attempt < 24; attempt++) {
                ItemStack material = input.copy();
                boolean sufficient = attempt % 2 == 0;
                if (!sufficient) material.stackSize--;
                int before = material.stackSize;
                logic.prepareRecipe(32);
                if (!PatternRecipeRouting.cachePattern(logic, slot))
                    throw new AssertionError("rejected " + assemblies[i]);
                logic.setInputItems(material)
                    .setInputFluids();
                boolean matched = PatternRecipeRouting.processPattern(logic)
                    .wasSuccessful();
                if (matched != sufficient || material.stackSize != before)
                    throw new AssertionError("input transaction " + assemblies[i]);
                if (matched && (!logic.getOutputItems()[0].isItemEqual(output) || !logic.commitInputs()
                    || material.stackSize != 0)) throw new AssertionError("output or debit " + assemblies[i]);
                logic.finishRecipe();
            }
            if (assemblies[i] == GTNRMachineID.CrossRecipeMEPatternBuffer) {
                factory.setMachineMode(
                    factory.getAvailableRecipeMaps()
                        .indexOf(RecipeMaps.extractorRecipes));
                logic.prepareRecipe(32);
                if (!logic.tryCachePossibleRecipesFromPattern(slot)) throw new AssertionError("cross-map routing");
                logic.setInputItems(input.copy())
                    .setInputFluids();
                if (!logic.process()
                    .wasSuccessful() || !logic.getOutputItems()[0].isItemEqual(output))
                    throw new AssertionError("explicit map in another controller mode");
                logic.finishRecipe();
                checkOrderedCoolant(hatch, logic);
            }
        }
        checkOrdinaryBusFallback(world, factory, input);
    }

    private static void checkOrderedCoolant(SuperMTEHatchCraftingInputME hatch, CrossRecipeProcessingLogic logic) {
        var material = new ItemStack(Items.record_mellohi);
        var output = new ItemStack(Items.record_wait);
        var water = new FluidStack(FluidRegistry.WATER, 1000);
        var lava = new FluidStack(FluidRegistry.LAVA, 1000);
        var recipe = GTValues.RA.stdBuilder()
            .itemInputs(material.copy())
            .fluidInputs(water.copy())
            .itemOutputs(output.copy())
            .duration(20)
            .eut(8)
            .addTo(RecipeMaps.mixerNonCellRecipes)
            .iterator()
            .next();
        recipe.mAltFluidInputs = new FluidStack[][] { { water.copy(), lava } };
        var encoded = encodedPattern(output, material);
        encoded.getTagCompound()
            .getTagList("in", 10)
            .appendTag(
                AEFluidStack.create(water)
                    .toNBTGeneric());
        PatternRecipeMap.write(encoded, RecipeMaps.mixerNonCellRecipes.unlocalizedName);
        hatch.onPatternChange(1, encoded);
        var slots = hatch.inventories();
        slots.next();
        var slot = slots.next();
        var shared = new FluidStack(FluidRegistry.LAVA, 64_000);
        logic.prepareRecipe(32);
        if (!logic.tryCachePossibleRecipesFromPattern(slot)) throw new AssertionError("coolant pattern rejected");
        logic.setInputItems(material)
            .setInputFluids(water, shared);
        if (!logic.process()
            .wasSuccessful() || !logic.commitInputs() || water.amount != 0 || shared.amount != 64_000)
            throw new AssertionError("shared alternative displaced the delivered coolant");
        hatch.onPatternChange(1, null);
    }

    private static BaseMetaTileEntity place(World world, int x, GTNRMachineID machine) {
        world.setBlock(x, 80, 0, GregTechAPI.sBlockMachines, 0, 3);
        BaseMetaTileEntity tile = (BaseMetaTileEntity) world.getTileEntity(x, 80, 0);
        tile.setInitialValuesAsNBT(null, (short) machine.id);
        return tile;
    }

    private static void checkPatternFallback(SuperMTEHatchCraftingInputME hatch, ItemStack encoded, ItemStack input) {
        hatch.onPatternChange(0, encoded);
        var slot = hatch.inventories()
            .next();
        var delivery = new MEInventoryCrafting(new ContainerNull(), 1, 1);
        ItemStack one = input.copy();
        one.stackSize = 1;
        delivery.setInventorySlotContents(0, AEItemStack.create(one));
        if (!slot.insertItemsAndFluids(delivery)) throw new AssertionError("initial delivery");
        var scheduler = new PatternInputScheduler();
        scheduler.beginPass(List.of(hatch), true);
        if (!scheduler.selectNext()) throw new AssertionError("missing nonempty slot");
        scheduler.finishSelection(false, CheckRecipeResultRegistry.NO_RECIPE);
        if (scheduler.selectNext() || !scheduler.alreadyChecked(hatch)) throw new AssertionError("repeated shortage");
        if (!slot.insertItemsAndFluids(delivery) || scheduler.alreadyChecked(hatch))
            throw new AssertionError("delivery within pass must invalidate the miss");
        scheduler.endPass();
        scheduler.beginPass(List.of(hatch), true);
        if (!scheduler.selectNext()) throw new AssertionError("missing restocked slot");
        var powerFailure = CheckRecipeResultRegistry.insufficientPower(32);
        scheduler.finishSelection(false, powerFailure);
        for (var result : List.of(
            CheckRecipeResultRegistry.NO_RECIPE,
            CheckRecipeResultRegistry.SUCCESSFUL,
            CheckRecipeResultRegistry.ITEM_OUTPUT_FULL)) {
            var expected = result == CheckRecipeResultRegistry.NO_RECIPE ? powerFailure : result;
            if (!scheduler.alreadyChecked(hatch) || scheduler.nativeInputResult(result) != expected
                || scheduler.nativeInputResult(CheckRecipeResultRegistry.NO_RECIPE)
                    != CheckRecipeResultRegistry.NO_RECIPE)
                throw new AssertionError("preserve a skipped power failure for only the current native attempt");
        }
        scheduler.endPass();
        slot.getItemInputs()[0].stackSize--;
        if (slot.getItemInputs()[0].stackSize != 1) throw new AssertionError("reset shortage");
    }

    private static void checkOrdinaryBusFallback(World world, UniversalJointFactory factory, ItemStack input) {
        factory.setMachineMode(
            factory.getAvailableRecipeMaps()
                .indexOf(RecipeMaps.compressorRecipes));
        factory.fixAllIssues();
        factory.mMachine = true;
        factory.setVoidingMode(VoidingMode.VOID_ALL);
        var energy = new BaseMetaTileEntity();
        energy.setWorldObj(world);
        energy.setInitialValuesAsNBT(
            null,
            (short) ItemList.Hatch_Energy_MV.get(1)
                .getItemDamage());
        factory.mEnergyHatches.add((MTEHatchEnergy) energy.getMetaTileEntity());
        var tile = new BaseMetaTileEntity();
        tile.setWorldObj(world);
        tile.setInitialValuesAsNBT(
            null,
            (short) ItemList.Hatch_Input_Bus_HV.get(1)
                .getItemDamage());
        var bus = (MTEHatchInputBus) tile.getMetaTileEntity();
        factory.mInputBusses.add(bus);
        bus.setInventorySlotContents(0, input.copy());
        if (!factory.checkProcessing()
            .wasSuccessful() || (bus.getStackInSlot(0) != null && bus.getStackInSlot(0).stackSize > 0))
            throw new AssertionError("ordinary input bus must start after pattern misses");
        for (var hatch : factory.mDualInputHatches) {
            var slot = hatch.inventories()
                .next();
            if (slot.getItemInputs()[0].stackSize != 1)
                throw new AssertionError("separate short slots must not be debited");
        }
    }

    private void checkOutputBuckets(Path output) throws Exception {
        var map = RecipeMaps.compressorRecipes;
        if (map.getBackend()
            .getClass() != RecipeMapBackend.class) throw new AssertionError("static recipe backend");
        var world = MinecraftServer.getServer()
            .worldServerForDimension(0);
        ItemStack material = new ItemStack(materialItem, 2);
        List<ProductProbe> probes = new ArrayList<>();
        for (int meta = 0; meta < 32; meta++) {
            for (int version = 0; version < 2; version++) {
                ItemStack product = bucketProduct(meta, version);
                GTRecipe recipe = registerCandidate(map, material, product);
                probes.add(new ProductProbe(bucketPattern(world, material, product), product, recipe));
            }
        }

        GTRecipeLookup lookup = ((RecipeMapLookupAccessor) map.getBackend()).gtnr$getRecipeLookup();
        List<GTRecipeLookupIngredient> ingredients = new ArrayList<>();
        GTItemStackLookupIngredient.fromRuntime(ingredients::add, material);
        List<GTRecipe> raw = recipeCandidates(lookup, ingredients);
        if (raw.size() != probes.size()) throw new AssertionError("expected 64 identical-input candidates");
        Class<?> nativeIterator = lookup.iterator(ingredients)
            .getClass();
        var target = probes.getLast();
        List<GTRecipe> expected = raw.stream()
            .filter(recipe -> recipe.mOutputs[0].isItemEqual(target.product()))
            .toList();
        if (expected.size() != 2) throw new AssertionError("both NBT variants should share one product bucket");

        try (var scope = RecipeCandidateCache.enter()) {
            checkWarm(lookup, ingredients, raw, nativeIterator);
            checkProductBucket(map, lookup, ingredients, target, expected);
        }
        benchmarkProductQueries(output, map, material, probes);
        checkWarmProductProcessing(
            world,
            material,
            probes.getFirst()
                .product(),
            target.product());

        var added = registerCandidate(
            map,
            material,
            bucketProduct(
                target.product()
                    .getItemDamage(),
                2));
        try (var scope = RecipeCandidateCache.enter()) {
            var refreshed = recipeCandidates(lookup, ingredients);
            if (!refreshed.contains(added)) throw new AssertionError("add kept a stale product bucket");
            checkWarm(lookup, ingredients, refreshed, nativeIterator);
            checkProductBucket(
                map,
                lookup,
                ingredients,
                target,
                refreshed.stream()
                    .filter(recipe -> recipe.mOutputs[0].isItemEqual(target.product()))
                    .toList());
        }

        map.getBackend()
            .removeRecipe(added);
        GTRecipeLookup rebuilt = ((RecipeMapLookupAccessor) map.getBackend()).gtnr$getRecipeLookup();
        try (var scope = RecipeCandidateCache.enter()) {
            var rebuiltCandidates = recipeCandidates(rebuilt, ingredients);
            if (rebuiltCandidates.size() != raw.size() || rebuiltCandidates.contains(added)) {
                throw new AssertionError("remove kept a stale product bucket");
            }
            checkWarm(rebuilt, ingredients, rebuiltCandidates, nativeIterator);
            checkProductBucket(
                map,
                rebuilt,
                ingredients,
                target,
                rebuiltCandidates.stream()
                    .filter(recipe -> recipe.mOutputs[0].isItemEqual(target.product()))
                    .toList());
        }

        var dynamic = RecipeMaps.assemblerRecipes;
        RecipeMapBackend dynamicBackend = dynamic.getBackend();
        if (dynamicBackend.getClass() == RecipeMapBackend.class) throw new AssertionError("dynamic recipe backend");
        registerCandidate(
            dynamic,
            material,
            probes.getFirst()
                .product());
        registerCandidate(dynamic, material, target.product());
        GTRecipeLookup dynamicLookup = ((RecipeMapLookupAccessor) dynamicBackend).gtnr$getRecipeLookup();
        List<GTRecipe> dynamicCandidates = recipeCandidates(dynamicLookup, ingredients);
        if (dynamicCandidates.size() != 2) throw new AssertionError("dynamic recipe candidates");
        try (var scope = RecipeCandidateCache.enter()) {
            checkWarm(dynamicLookup, ingredients, dynamicCandidates, nativeIterator);
            try (var product = RecipeCandidateCache.matchPatternOutput(dynamic, target.pattern())) {
                for (int attempt = 0; attempt < 32; attempt++) {
                    if (!recipeCandidates(dynamicLookup, ingredients).equals(dynamicCandidates)) {
                        throw new AssertionError("dynamic backend candidates changed");
                    }
                    Thread.sleep(1);
                }
            }
        }
    }

    private static void checkWarmProductProcessing(World world, ItemStack material, ItemStack firstProduct,
        ItemStack targetProduct) {
        var factory = (UniversalJointFactory) place(world, 24, GTNRMachineID.UniversalJointFactory).getMetaTileEntity();
        factory.setMachineMode(
            factory.getAvailableRecipeMaps()
                .indexOf(RecipeMaps.extractorRecipes));
        var hatch = (SuperMTEHatchCraftingInputME) place(world, 25, GTNRMachineID.CrossRecipeMEPatternBuffer)
            .getMetaTileEntity();
        var logic = new CrossRecipeProcessingLogic(factory);
        logic.setMachine(factory)
            .setRecipeMapSupplier(factory::getRecipeMap)
            .setAvailableVoltage(32)
            .setAvailableAmperage(1)
            .setMaxParallel(1)
            .setVoidProtection(false, false);

        ItemStack unrelated = new ItemStack(Items.paper);
        ItemStack missingProduct = targetProduct.copy();
        missingProduct.getTagCompound()
            .setInteger("version", 99);
        ItemStack[] patterns = { encodedPattern(firstProduct, material), encodedPattern(targetProduct, material),
            encodedPattern(targetProduct, material, unrelated), encodedPattern(missingProduct, material) };
        for (int i = 0; i < patterns.length; i++) {
            PatternRecipeMap.write(patterns[i], RecipeMaps.compressorRecipes.unlocalizedName);
            hatch.onPatternChange(i, patterns[i]);
        }
        var inventories = hatch.inventories();
        var first = inventories.next();
        var target = inventories.next();
        var extra = inventories.next();
        var wrong = inventories.next();

        ItemStack half = material.copy();
        half.stackSize = 1;
        deliver(first, half);
        deliver(target, half);
        logic.prepareRecipe(32);
        try (var cache = RecipeCandidateCache.enter()) {
            var scheduler = new PatternInputScheduler();
            if (scheduler.checkNext(List.of(hatch), logic, true)
                .wasSuccessful() || first.getItemInputs()[0].stackSize != 1
                || target.getItemInputs()[0].stackSize != 1) {
                throw new AssertionError("short samples must not borrow or consume another slot's materials");
            }
        } finally {
            logic.finishRecipe();
        }

        deliver(target, half);
        processProductSlot(logic, target, targetProduct);
        if (first.getItemInputs()[0].stackSize != 1) throw new AssertionError("target debited another sample");
        deliver(first, half);
        processProductSlot(logic, first, firstProduct);

        deliver(extra, material, unrelated);
        processProductSlot(logic, extra, null);
        deliver(wrong, material);
        processProductSlot(logic, wrong, null);
    }

    private static void deliver(PatternSlot<?> slot, ItemStack... materials) {
        var delivery = new MEInventoryCrafting(new ContainerNull(), materials.length, 1);
        for (int i = 0; i < materials.length; i++) {
            delivery.setInventorySlotContents(i, AEItemStack.create(materials[i].copy()));
        }
        if (!slot.insertItemsAndFluids(delivery)) throw new AssertionError("sample delivery refused");
    }

    private static void processProductSlot(CrossRecipeProcessingLogic logic, PatternSlot<?> slot, ItemStack product) {
        ItemStack[] stored = slot.getItemInputs();
        int[] amounts = Arrays.stream(stored)
            .mapToInt(input -> input.stackSize)
            .toArray();
        logic.prepareRecipe(32);
        try (var cache = RecipeCandidateCache.enter()) {
            if (!logic.tryCachePossibleRecipesFromPattern(slot)) throw new AssertionError("pattern cache refused slot");
            boolean success = logic.setInputItems(stored)
                .setInputFluids(slot.getFluidInputs())
                .process()
                .wasSuccessful();
            if (success != (product != null) || !Arrays.equals(
                amounts,
                Arrays.stream(stored)
                    .mapToInt(input -> input.stackSize)
                    .toArray())) {
                throw new AssertionError("pattern matched incorrectly or changed live input before commit");
            }
            if (success) {
                ItemStack[] outputs = logic.getOutputItems();
                if (outputs.length != 1 || !ItemStack.areItemStacksEqual(outputs[0], product)
                    || !logic.commitInputs()
                    || !slot.isEmpty()) throw new AssertionError("wrong product or sample debit");
            }
        } finally {
            logic.finishRecipe();
        }
    }

    private static void checkProductBucket(RecipeMap<?> map, GTRecipeLookup lookup,
        List<GTRecipeLookupIngredient> ingredients, ProductProbe target, List<GTRecipe> expected)
        throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        try (var scope = RecipeCandidateCache.matchPatternOutput(map, target.pattern())) {
            do {
                List<GTRecipe> found = recipeCandidates(lookup, ingredients);
                if (found.equals(expected)) return;
                Thread.sleep(1);
            } while (System.nanoTime() < deadline);
        }
        throw new AssertionError("product bucket was absent or changed candidate order");
    }

    private static List<GTRecipe> recipeCandidates(GTRecipeLookup lookup, List<GTRecipeLookupIngredient> ingredients) {
        List<GTRecipe> candidates = new ArrayList<>();
        lookup.iterator(ingredients)
            .forEachRemaining(candidates::add);
        return candidates;
    }

    private static void benchmarkProductQueries(Path output, RecipeMap<?> map, ItemStack material,
        List<ProductProbe> probes) throws Exception {
        ItemStack shortMaterial = material.copy();
        shortMaterial.stackSize--;
        StringBuilder csv = new StringBuilder("round,queries,raw_cached_ns,product_cached_ns\n");
        for (int round = -12; round < 31; round++) {
            long rawNanos;
            long productNanos;
            if ((round & 1) == 0) {
                rawNanos = benchmarkProductBatch(map, material, shortMaterial, probes, false);
                productNanos = benchmarkProductBatch(map, material, shortMaterial, probes, true);
            } else {
                productNanos = benchmarkProductBatch(map, material, shortMaterial, probes, true);
                rawNanos = benchmarkProductBatch(map, material, shortMaterial, probes, false);
            }
            if (round >= 0) {
                csv.append(round + 1)
                    .append(",3200,")
                    .append(rawNanos)
                    .append(',')
                    .append(productNanos)
                    .append('\n');
            }
        }
        Files.writeString(output, csv);
    }

    private static long benchmarkProductBatch(RecipeMap<?> map, ItemStack material, ItemStack shortMaterial,
        List<ProductProbe> probes, boolean matchOutput) {
        try (var cache = RecipeCandidateCache.enter()) {
            long start = System.nanoTime();
            for (int i = 0; i < 3200; i++) {
                ProductProbe probe = probes.get(i % probes.size());
                boolean missing = i % 8 == 0;
                try (var scope = matchOutput ? RecipeCandidateCache.matchPatternOutput(map, probe.pattern()) : null) {
                    GTRecipe selected = map.findRecipeQuery()
                        .items(missing ? shortMaterial : material)
                        .filter(probe::matchesOutput)
                        .find();
                    if (selected != (missing ? null : probe.recipe())) {
                        throw new AssertionError("GT query selected the wrong recipe at query " + i);
                    }
                }
            }
            return System.nanoTime() - start;
        }
    }

    private static GTRecipe registerCandidate(RecipeMap<?> map, ItemStack material, ItemStack product) {
        var added = GTValues.RA.stdBuilder()
            .itemInputs(material.copy())
            .itemOutputs(product.copy())
            .duration(20)
            .eut(8)
            .ignoreCollision()
            .addTo(map);
        if (added.size() != 1) throw new AssertionError("failed to register product bucket fixture recipe");
        return added.iterator()
            .next();
    }

    private ItemStack bucketProduct(int meta, int version) {
        ItemStack product = new ItemStack(productItem, 1, meta);
        product.setTagCompound(new NBTTagCompound());
        product.getTagCompound()
            .setInteger("version", version);
        return product;
    }

    private static ICraftingPatternDetails bucketPattern(World world, ItemStack material, ItemStack product) {
        ItemStack encoded = encodedPattern(product, material);
        var details = ((ICraftingPatternItem) encoded.getItem()).getPatternForItem(encoded, world);
        if (details == null) throw new AssertionError("product bucket fixture pattern did not decode");
        return details;
    }

    private static ItemStack encodedPattern(ItemStack product, ItemStack... materials) {
        ItemStack encoded = AEApi.instance()
            .definitions()
            .items()
            .encodedUltimatePattern()
            .maybeStack(1)
            .get();
        NBTTagCompound tag = new NBTTagCompound();
        NBTTagList in = new NBTTagList(), out = new NBTTagList();
        for (ItemStack material : materials) {
            in.appendTag(
                AEItemStack.create(material)
                    .toNBTGeneric());
        }
        out.appendTag(
            AEItemStack.create(product)
                .toNBTGeneric());
        tag.setTag("in", in);
        tag.setTag("out", out);
        encoded.setTagCompound(tag);
        return encoded;
    }

    private record ProductProbe(ICraftingPatternDetails pattern, ItemStack product, GTRecipe recipe) {

        private boolean matchesOutput(GTRecipe candidate) {
            ItemStack output = candidate.mOutputs[0];
            return output.isItemEqual(product) && ItemStack.areItemStackTagsEqual(output, product);
        }
    }

    private static void benchmark(Path output) throws Exception {
        GTRecipeLookup lookup = new GTRecipeLookup();
        List<GTRecipeLookupIngredient> inputs = new ArrayList<>();
        List<GTRecipe> expected = new ArrayList<>();
        Iterator<GTRecipe> samples = RecipeMaps.assemblerRecipes.getAllRecipes()
            .iterator();
        for (int i = 0; i < 24; i++) inputs.add(new GTOreDictLookupIngredient(i));
        for (int i = 0; i < 16; i++) {
            GTRecipe recipe = samples.next();
            lookup.add(recipe, List.of(List.of(inputs.get(i)), List.of(inputs.get(i + 1))));
            expected.add(recipe);
        }
        Class<?> nativeIterator = lookup.iterator(inputs)
            .getClass();
        try (var scope = RecipeCandidateCache.enter()) {
            checkWarm(lookup, inputs, expected, nativeIterator);
        }
        long[] nativeTimes = new long[7], cachedTimes = new long[7];
        for (int i = -1; i < nativeTimes.length; i++) {
            long nativeTime = measure(lookup, inputs, expected.size());
            long cachedTime;
            try (var scope = RecipeCandidateCache.enter()) {
                cachedTime = measure(lookup, inputs, expected.size());
            }
            if (i >= 0) {
                nativeTimes[i] = nativeTime;
                cachedTimes[i] = cachedTime;
            }
        }
        Arrays.sort(nativeTimes);
        Arrays.sort(cachedTimes);
        Files.writeString(
            output,
            "Median ns per complete candidate traversal, 24 input keys / 16 recipes: native=" + nativeTimes[3]
                + " cached="
                + cachedTimes[3]
                + "\n");
    }

    private static long measure(GTRecipeLookup lookup, List<GTRecipeLookupIngredient> inputs, int expected) {
        int count = 0;
        long start = System.nanoTime();
        for (int i = 0; i < 2000; i++) {
            Iterator<GTRecipe> iterator = lookup.iterator(inputs);
            while (iterator.hasNext()) {
                iterator.next();
                count++;
            }
        }
        long nanos = System.nanoTime() - start;
        if (count != 2000 * expected) throw new AssertionError("benchmark candidate count");
        return nanos / 2000;
    }

    private static void checkWarm(GTRecipeLookup lookup, List<GTRecipeLookupIngredient> inputs, List<GTRecipe> expected,
        Class<?> nativeIterator) throws InterruptedException {
        long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        boolean cold = true;
        do {
            Iterator<GTRecipe> iterator = lookup.iterator(inputs);
            boolean cached = iterator.getClass() != nativeIterator;
            if (cold && cached) throw new AssertionError("stale candidate list");
            List<GTRecipe> actual = new ArrayList<>();
            iterator.forEachRemaining(actual::add);
            if (!actual.equals(expected)) throw new AssertionError("candidate order/content");
            if (cached) return;
            cold = false;
            Thread.sleep(1);
        } while (System.nanoTime() < deadline);
        throw new AssertionError("no asynchronous cache hit");
    }
}
