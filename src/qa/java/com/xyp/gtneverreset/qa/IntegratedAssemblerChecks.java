package com.xyp.gtneverreset.qa;

import static gregtech.api.util.GTRecipeConstants.CLEANROOM;
import static gregtech.api.util.GTRecipeConstants.LOW_GRAVITY;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;

import com.gtnewhorizon.structurelib.alignment.constructable.ChannelDataAccessor;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME;
import com.xyp.gtneverreset.common.machine.hatch.SuperMTEHatchCraftingInputME.PatternSlot;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadProcessingLogic;
import com.xyp.gtneverreset.common.machine.multiblock.IntegratedAssembler;
import com.xyp.gtneverreset.common.me.PatternRecipeMap;
import com.xyp.gtneverreset.common.me.routing.machine.AssemblyLineData;
import com.xyp.gtneverreset.common.me.routing.machine.MachineLimits;
import com.xyp.gtneverreset.config.GregTechConfig;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import appeng.api.AEApi;
import appeng.api.storage.data.IAEStack;
import appeng.container.ContainerNull;
import appeng.tile.networking.TileCreativeEnergyCell;
import appeng.util.inv.MEInventoryCrafting;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLServerStartedEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import goodgenerator.api.recipe.GoodGeneratorRecipeMaps;
import goodgenerator.loader.Loaders;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.TierEU;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchDataAccess;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.metatileentity.implementations.MTEHatchOutputBus;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.check.SimpleCheckRecipeResult;
import gregtech.api.structure.error.StructureError;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.FakeCleanroom;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTRecipe.RecipeAssemblyLine;
import gregtech.api.util.GTUtility;
import gregtech.common.misc.GTStructureChannels;

// Run via run-machine-stress.init.gradle with
// -PbenchFixture=src/qa/java/com/xyp/gtneverreset/qa/IntegratedAssemblerChecks.java
@Mod(
    modid = "integratedassemblerqa",
    name = "Integrated Assembler QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class IntegratedAssemblerChecks {

    private static final int WIDTH = 165, HEIGHT = 48, DEPTH = 49;
    private static final int HORIZONTAL = 82, VERTICAL = 23;
    private static final int Y = 128;
    private int originX;
    private int nextChunkX;
    private final List<int[]> ports = new ArrayList<>();
    private final List<int[]> precisionUnits = new ArrayList<>();
    private BaseMetaTileEntity controller;
    private BaseMetaTileEntity power;
    private IntegratedAssembler machine;
    private SuperMTEHatchCraftingInputME patternHatch;
    private SuperMTEHatchCraftingInputME crossHatch;
    private MTEHatchDataAccess dataHatch;
    private MTEHatchOutputBus output;
    private RecipeAssemblyLine recipe;
    private ItemStack[] items;
    private Method checkRecipe;
    private int ticks;

    @Mod.EventHandler
    public void start(FMLServerStartedEvent event) throws Exception {
        checkRecipe = MTEMultiBlockBase.class.getDeclaredMethod("checkRecipe");
        checkRecipe.setAccessible(true);
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        var world = server.worldServerForDimension(0);
        var result = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            if (controller == null) {
                if (recipe == null) {
                    selectRecipe();
                    // Leave earlier runs intact when the isolated test world is reused.
                    while (!world.isAirBlock(originX, Y, 0)) originX += WIDTH + 32;
                    nextChunkX = ((originX - HORIZONTAL) >> 4) - 1;
                }
                // Populate one column per tick with a one-chunk border before placing any blocks.
                if (nextChunkX <= ((originX + WIDTH - HORIZONTAL - 1) >> 4) + 1) {
                    for (int z = -1; z <= ((DEPTH - 1) >> 4) + 1; z++) world.getChunkFromChunkCoords(nextChunkX, z);
                    nextChunkX++;
                    return;
                }
                construct(world);
                return;
            }
            if ((!patternHatch.isActive() || !crossHatch.isActive()) && ++ticks < 200) return;
            require(patternHatch.isActive() && crossHatch.isActive(), "ME grid did not become active");
            controller.enableWorking();
            verifyPattern();
            verifyPrecisionTiers(world);
            var preciseOutput = verifyBusses(world);
            verifyCrossPattern();
            var circuit = verifyAssemblerMode(2, RecipeMaps.circuitAssemblerRecipes);
            var assembled = verifyAssemblerMode(3, RecipeMaps.assemblerRecipes);
            var cleanroom = verifyCircuitCleanroom();
            verifyParallelLimit();
            Files.writeString(
                result,
                "PASS\n165 x 48 x 49 workshop, both 168-block rings required and repairable\n" + recipe.mOutput
                    + " via ME pattern and split buses, alternatives, research and delivery\n"
                    + preciseOutput
                    + " via precision mode on a concurrent thread without a data stick\n"
                    + circuit
                    + " via circuit assembler mode and tagged delivery in assembly line mode\n"
                    + assembled
                    + " via assembler mode and tagged delivery in assembly line mode\n"
                    + cleanroom
                    + " rejected without a required cleanroom, then delivered from the unchanged tagged pattern with the exemption\n"
                    + "Twelve matching precision units, tiers 0-4, mixed tier rejection and tagged downgrade passed\n"
                    + "Tagged cross-recipe delivery, shared alternatives, fluid NBT and 4096 parallels with exact consumption passed\n");
        } catch (Throwable failure) {
            Files.writeString(result, "FAIL " + failure + "\n");
            failure.printStackTrace();
        }
        FMLCommonHandler.instance()
            .bus()
            .unregister(this);
        server.initiateShutdown();
    }

    private void selectRecipe() {
        for (var line : RecipeAssemblyLine.sAssemblylineRecipes) {
            if (line.mOutput == null || line.mOreDictAlt == null
                || line.mEUt <= 0
                || line.mEUt > 524288
                || line.mFluidInputs == null
                || line.mFluidInputs.length < 2
                || Arrays.stream(line.mFluidInputs)
                    .anyMatch(f -> f == null || f.amount < 2)
                || AssemblyLineUtils.findALRecipeByOutput(line.mOutput)
                    .size() != 1)
                continue;
            for (int i = 0; i < Math.min(line.mInputs.length, line.mOreDictAlt.length); i++) {
                if (line.mOreDictAlt[i] == null) continue;
                for (var alt : line.mOreDictAlt[i]) {
                    if (alt == null || GTUtility.areStacksEqual(alt, line.mInputs[i], true)) continue;
                    var selected = line.mInputs.clone();
                    selected[i] = alt;
                    if (Arrays.stream(selected)
                        .anyMatch(
                            s -> s == null || s.stackSize <= 0
                                || s.stackSize > 64
                                || s.getItemDamage() == OreDictionary.WILDCARD_VALUE)
                        || Arrays.stream(selected)
                            .noneMatch(s -> s.stackSize > 1))
                        continue;
                    recipe = line;
                    items = selected;
                    return;
                }
            }
        }
        throw new AssertionError("no registered assembly line with alternate inputs and multiple fluids");
    }

    private void construct(World world) throws Exception {
        var shape = MultiblockStructureLoader.load("integrated_assembler");
        require(
            shape.length == HEIGHT && shape[0].length == DEPTH
                && shape[0][0].length() == WIDTH
                && shape[VERTICAL][0].charAt(HORIZONTAL) == '~',
            "structure size and origin");
        controller = place(world, new int[] { originX, Y, 0 }, GTNRItemList.IntegratedAssembler.get(1));
        controller.disableWorking();
        controller.updateEntity();
        machine = (IntegratedAssembler) controller.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        int[][] ringSamples = new int[2][];
        int[] ringCounts = new int[2];
        int occupied = 0, controllers = 0;
        for (int row = 0; row < shape.length; row++) {
            for (int z = 0; z < shape[row].length; z++) for (int x = 0; x < shape[row][z].length(); x++) {
                char part = shape[row][z].charAt(x);
                if (part == ' ') continue;
                occupied++;
                if (part == '~') controllers++;
                if (part != 'c' && part != 'B' && !(z == 0 && part == 'A')) continue;
                int[] pos = new int[3];
                machine.getExtendedFacing()
                    .getWorldOffset(new int[] { x - HORIZONTAL, row - VERTICAL, z }, pos);
                pos[0] += originX;
                pos[1] += Y;
                if (part == 'B') {
                    require(Math.abs(x - HORIZONTAL) == 50, "ring outside its rotation plane");
                    int side = x < HORIZONTAL ? 0 : 1;
                    if (ringCounts[side]++ == 0) ringSamples[side] = pos;
                } else(part == 'c' ? precisionUnits : ports).add(pos);
            }
        }
        require(controllers == 1 && occupied == 29_045, "controller and occupied block count " + occupied);
        require(ports.size() == 20, "expected twenty front ports");
        require(ringCounts[0] == 168 && ringCounts[1] == 168, "unexpected ring counts " + Arrays.toString(ringCounts));
        require(precisionUnits.size() == 12, "expected twelve precision units");
        verifyUnits(world, 0);
        for (var pos : precisionUnits) world.setBlockToAir(pos[0], pos[1], pos[2]);
        var trigger = new ItemStack(Items.stick);
        ChannelDataAccessor.setChannelData(trigger, GTStructureChannels.PRASS_UNIT_CASING.get(), 5);
        machine.construct(trigger, false);
        verifyUnits(world, 4);
        for (var pos : precisionUnits) world.setBlock(pos[0], pos[1], pos[2], Loaders.impreciseUnitCasing, 0, 3);
        power = place(world, ports.get(0), ItemList.Hatch_Energy_UHV.get(1));
        output = (MTEHatchOutputBus) place(world, ports.get(1), ItemList.Hatch_Output_Bus_HV.get(1))
            .getMetaTileEntity();
        place(world, ports.get(2), ItemList.Hatch_Maintenance.get(1));
        dataHatch = (MTEHatchDataAccess) place(world, ports.get(3), ItemList.Hatch_DataAccess_EV.get(1))
            .getMetaTileEntity();
        var input = place(world, ports.get(4), GTNRItemList.SuperMTEHatchCraftingInputME.get(1));
        input.enableWorking();
        input.updateEntity();
        patternHatch = (SuperMTEHatchCraftingInputME) input.getMetaTileEntity();
        form();
        require(machine.getPrecisionTier() == 0, "default structure must be tier zero");
        require(
            machine.getTotalRecipeThreads() == 32 && machine.getMaxParallelRecipes() == 4096
                && machine.getSpeedMultiplier() == 0.6
                && machine.getEUtMultiplier() == 0.5,
            "default machine parameters");
        require(machine.getMachineMode() == 0 && !machine.isInputSeparationEnabled(), "default mode and pooled buses");
        require(machine.mDualInputHatches.contains(patternHatch), "pattern hatch alone must provide input");
        for (var sample : ringSamples) verifyRing(world, sample);
        var cross = place(world, ports.get(15), GTNRItemList.CrossRecipeMEPatternBuffer.get(1));
        cross.enableWorking();
        cross.updateEntity();
        crossHatch = (SuperMTEHatchCraftingInputME) cross.getMetaTileEntity();
        form();
        var cell = new TileCreativeEnergyCell();
        cell.setWorldObj(world);
        cell.xCoord = originX;
        cell.yCoord = Y;
        cell.zCoord = -2;
        cell.getProxy()
            .onReady();
        patternHatch.getProxy()
            .onReady();
        AEApi.instance()
            .createGridConnection(
                cell.getProxy()
                    .getNode(),
                patternHatch.getProxy()
                    .getNode());
        crossHatch.getProxy()
            .onReady();
        AEApi.instance()
            .createGridConnection(
                cell.getProxy()
                    .getNode(),
                crossHatch.getProxy()
                    .getNode());
    }

    private static BaseMetaTileEntity place(World world, int[] pos, ItemStack stack) {
        world.setBlock(pos[0], pos[1], pos[2], GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(pos[0], pos[1], pos[2]);
        tile.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        tile.setFrontFacing(ForgeDirection.NORTH);
        return tile;
    }

    private void form() {
        if (!machine.checkStructure(true, controller)) {
            var errors = new ArrayList<StructureError>();
            machine.clearHatches();
            machine.checkMachine(controller, null, errors);
            throw new AssertionError(
                "formation " + errors.stream()
                    .map(StructureError::getDisplayString)
                    .toList());
        }
        machine.fixAllIssues();
        machine.setBatchMode(false);
        machine.mStartUpCheck = -1;
        machine.mUpdate = 1000;
    }

    private void verifyRing(World world, int[] pos) {
        int x = pos[0], y = pos[1], z = pos[2];
        var block = world.getBlock(x, y, z);
        int meta = world.getBlockMetadata(x, y, z);
        require(world.setBlockToAir(x, y, z), "ring block missing at " + Arrays.toString(pos));
        require(!machine.checkStructure(true, controller), "incomplete ring formed at " + Arrays.toString(pos));
        require(world.setBlock(x, y, z, block, meta, 3), "unable to restore ring " + Arrays.toString(pos));
        form();
    }

    private void verifyUnits(World world, int tier) {
        for (var pos : precisionUnits) {
            require(
                world.getBlock(pos[0], pos[1], pos[2])
                    == (tier == 0 ? Loaders.impreciseUnitCasing : Loaders.preciseUnitCasing)
                    && world.getBlockMetadata(pos[0], pos[1], pos[2]) == Math.max(0, tier - 1),
                "wrong precision unit for tier " + tier + " at " + Arrays.toString(pos));
        }
    }

    private void installUnits(World world, int tier) {
        for (var pos : precisionUnits) world.setBlock(pos[0], pos[1], pos[2], Loaders.preciseUnitCasing, tier - 1, 3);
        verifyUnits(world, tier);
        form();
        require(machine.getPrecisionTier() == tier, "expected precision tier " + tier);
    }

    private void verifyPrecisionTiers(World world) throws Exception {
        var mixed = precisionUnits.get(0);
        world.setBlock(mixed[0], mixed[1], mixed[2], Loaders.preciseUnitCasing, 0, 3);
        require(!machine.checkStructure(true, controller), "mixed imprecise and precise units formed");
        installUnits(world, 1);
        world.setBlock(mixed[0], mixed[1], mixed[2], Loaders.preciseUnitCasing, 1, 3);
        require(!machine.checkStructure(true, controller), "mixed precision unit metadata formed");
        installUnits(world, 2);
        machine.setMachineMode(1);
        var precise = precisionRecipe(3);
        var ingredients = recipeIngredients(precise);
        var product = precise.mOutputs[0];
        var slot = installPattern(patternHatch, ingredients, product, null);
        push(slot, ingredients);
        rejectPattern(slot, "tier two consumed a tier three recipe");
        installUnits(world, 3);
        startLine();
        finish(1, 2);
        require(slot.isEmpty() && delivered(product) == product.stackSize, "precision upgrade did not resume");

        machine.setMachineMode(0);
        installUnits(world, 2);
        slot = installPattern(
            crossHatch,
            ingredients,
            product,
            GoodGeneratorRecipeMaps.preciseAssemblerRecipes.unlocalizedName);
        push(slot, ingredients);
        var preciseMap = GoodGeneratorRecipeMaps.preciseAssemblerRecipes;
        require(
            MachineLimits.whyNot(List.of(machine), preciseMap, precise) != null,
            "terminal ignored precision downgrade");
        rejectPattern(slot, "tagged precision pattern bypassed downgrade in assembly mode");
        installUnits(world, 4);
        require(
            MachineLimits.whyNot(List.of(machine), preciseMap, precise) == null,
            "terminal ignored precision upgrade");
        startLine();
        finish(1, 2);
        require(
            slot.isEmpty() && delivered(product) == 2L * product.stackSize && machine.getMachineMode() == 0,
            "tagged precision pattern did not resume in assembly mode");
    }

    private List<IAEStack<?>> lineIngredients() {
        var ingredients = new ArrayList<IAEStack<?>>();
        for (int i = recipe.mFluidInputs.length - 1; i >= 0; i--)
            ingredients.add(AEFluidStack.create(recipe.mFluidInputs[i]));
        for (int i = items.length - 1; i >= 0; i--) ingredients.add(AEItemStack.create(items[i]));
        return ingredients;
    }

    private void verifyPattern() throws Exception {
        var ingredients = lineIngredients();
        var slot = installPattern(patternHatch, ingredients, recipe.mOutput, null);
        push(slot, ingredients);
        rejectPattern(slot, "missing research");
        var controllerRecipe = AssemblyLineUtils.findALRecipeByOutput(GTNRItemList.IntegratedAssembler.get(1))
            .stream()
            .filter(
                r -> r.mOutput.stackSize == 1 && r.mEUt == TierEU.RECIPE_UHV
                    && r.mDuration == 800
                    && r.mInputs.length == 15
                    && Arrays.stream(r.mInputs)
                        .allMatch(i -> i != null && i.stackSize > 0)
                    && r.mFluidInputs.length == 4
                    && Arrays.stream(r.mFluidInputs)
                        .allMatch(f -> f != null && f.amount > 0))
            .findFirst()
            .orElseThrow(() -> new AssertionError("missing UHV controller recipe"));
        machine.setInventorySlotContents(machine.getControllerSlotIndex(), stick(controllerRecipe));
        rejectPattern(slot, "unrelated research");
        machine.setInventorySlotContents(machine.getControllerSlotIndex(), null);
        dataHatch.setInventorySlotContents(0, stick(recipe));
        int alternate = 0;
        while (GTUtility.areStacksEqual(recipe.mInputs[alternate], items[alternate], true)) alternate++;
        int manual = patternHatch.getManualSlotStart();
        ItemStack spare = recipe.mInputs[alternate].copy();
        patternHatch.setInventorySlotContents(manual, spare.copy());
        startLine();
        finish(1, 1);
        require(
            ItemStack.areItemStacksEqual(spare, patternHatch.getStackInSlot(manual)),
            "shared alternative consumed before delivered item");
        patternHatch.setInventorySlotContents(manual, null);
        require(slot.isEmpty() && dataHatch.getStackInSlot(0) != null, "data hatch authorization and exact ME debit");
        dataHatch.setInventorySlotContents(0, null);
        push(slot, ingredients);
        rejectPattern(slot, "removed data hatch research on cached pattern");
        machine.setInventorySlotContents(machine.getControllerSlotIndex(), stick(recipe));
        startLine();
        finish(1, 2);
        require(slot.isEmpty() && machine.getControllerSlot() != null, "controller authorization and exact ME debit");
        machine.setInventorySlotContents(machine.getControllerSlotIndex(), null);
    }

    private PatternSlot<?> installPattern(SuperMTEHatchCraftingInputME hatch, List<IAEStack<?>> ingredients,
        ItemStack product, String map) {
        var pattern = AEApi.instance()
            .definitions()
            .items()
            .encodedUltimatePattern()
            .maybeStack(1)
            .get();
        var tag = new NBTTagCompound();
        var in = new NBTTagList();
        var out = new NBTTagList();
        ingredients.forEach(input -> in.appendTag(input.toNBTGeneric()));
        out.appendTag(
            AEItemStack.create(product)
                .toNBTGeneric());
        tag.setTag("in", in);
        tag.setTag("out", out);
        pattern.setTagCompound(tag);
        PatternRecipeMap.write(pattern, map);
        hatch.onPatternChange(0, pattern);
        return hatch.inventories()
            .next();
    }

    private void push(PatternSlot<?> slot, List<IAEStack<?>> ingredients) {
        var table = new MEInventoryCrafting(new ContainerNull(), ingredients.size(), 1);
        for (int i = 0; i < ingredients.size(); i++) table.setInventorySlotContents(
            i,
            ingredients.get(i)
                .copy());
        var hatch = slot instanceof com.xyp.gtneverreset.api.me.RecipeMapPatternInventory ? crossHatch : patternHatch;
        require(hatch.pushPattern(slot.getPatternDetails(), table), "ME rejected pattern");
    }

    private void rejectPattern(PatternSlot<?> slot, String reason) throws Exception {
        var original = slot.writeToNBT(new NBTTagCompound());
        require(
            !(boolean) checkRecipe.invoke(machine) && machine.getRecipeThreadTasks()
                .isEmpty() && original.equals(slot.writeToNBT(new NBTTagCompound())),
            reason);
    }

    private static ItemStack stick(RecipeAssemblyLine line) {
        var stick = ItemList.Tool_DataStick.get(1);
        require(AssemblyLineUtils.setAssemblyLineRecipeOnDataStick(stick, line), "encoding research");
        return stick;
    }

    private ItemStack verifyBusses(World world) throws Exception {
        var bus = (MTEHatchInputBus) place(world, ports.get(5), ItemList.Hatch_Input_Bus_UV.get(1)).getMetaTileEntity();
        var extra = (MTEHatchInputBus) place(world, ports.get(6), ItemList.Hatch_Input_Bus_UV.get(1))
            .getMetaTileEntity();
        for (int i = 0; i <= recipe.mFluidInputs.length; i++)
            place(world, ports.get(i + 7), ItemList.Hatch_Input_UV.get(1));
        form();
        for (var item : items) require(
            bus.allowPutStack(bus.getBaseMetaTileEntity(), 0, ForgeDirection.NORTH, item),
            "bus filter " + item);
        ItemStack lastItem = null;
        for (int i = 0; i < items.length; i++) {
            var item = items[items.length - i - 1].copy();
            if (lastItem == null && item.stackSize > 1) lastItem = item.splitStack(1);
            bus.setInventorySlotContents(i, item);
        }
        for (int i = 0; i < recipe.mFluidInputs.length; i++) {
            MTEHatchInput hatch = machine.mInputHatches.get(i);
            var fluid = recipe.mFluidInputs[recipe.mFluidInputs.length - i - 1].copy();
            require(hatch.isFluidInputAllowed(fluid), "input filter " + fluid);
            hatch.mFluid = fluid;
        }
        machine.setInventorySlotContents(machine.getControllerSlotIndex(), stick(recipe));
        require(!(boolean) checkRecipe.invoke(machine), "started one item short");
        extra.setInventorySlotContents(0, lastItem);
        var split = machine.mInputHatches.get(recipe.mFluidInputs.length - 1).mFluid;
        split.amount--;
        require(!(boolean) checkRecipe.invoke(machine), "started one mB short");
        var remainder = split.copy();
        remainder.amount = 1;
        machine.mInputHatches.get(recipe.mFluidInputs.length).mFluid = remainder;
        machine.setInventorySlotContents(machine.getControllerSlotIndex(), null);
        require(!(boolean) checkRecipe.invoke(machine), "cached recipe survived controller stick removal");
        machine.setInventorySlotContents(machine.getControllerSlotIndex(), stick(recipe));
        startLine();
        require(
            Arrays.stream(bus.mInventory)
                .allMatch(s -> s == null || s.stackSize == 0) && extra.getStackInSlot(0) == null
                && machine.mInputHatches.stream()
                    .allMatch(h -> h.getFluidAmount() == 0),
            "split inputs not fully consumed");
        machine.setInventorySlotContents(machine.getControllerSlotIndex(), null);
        var preciseOutput = startPrecision();
        finish(2, 3);
        require(delivered(preciseOutput) == preciseOutput.stackSize, "precise assembler output");
        return preciseOutput;
    }

    private void startLine() throws Exception {
        power.setStoredEU(100_000_000);
        require(
            (boolean) checkRecipe.invoke(machine),
            "recipe start failed for " + recipe.mOutput
                + " with "
                + machine.getCheckRecipeResult()
                    .getDisplayString());
    }

    private ItemStack startPrecision() throws Exception {
        machine.setMachineMode(1);
        var map = GoodGeneratorRecipeMaps.preciseAssemblerRecipes;
        require(
            machine.getRecipeMap() == map && machine.getControllerSlot() == null
                && dataHatch.getAssemblyLineRecipes()
                    .isEmpty(),
            "precision mode without research");
        var precise = precisionRecipe(1);
        var ingredients = recipeIngredients(precise);
        var slot = installPattern(patternHatch, ingredients, precise.mOutputs[0], null);
        push(slot, ingredients);
        require(
            (boolean) checkRecipe.invoke(machine) && slot.isEmpty(),
            "precision recipe " + precise.mOutputs[0]
                + " failed with "
                + machine.getCheckRecipeResult()
                    .getDisplayString());
        return precise.mOutputs[0];
    }

    private GTRecipe precisionRecipe(int tier) {
        return assemblyRecipe(GoodGeneratorRecipeMaps.preciseAssemblerRecipes, tier);
    }

    private GTRecipe assemblyRecipe(RecipeMap<?> map, int tier) {
        return assemblyRecipe(map, r -> r.mSpecialValue == tier && !r.getMetadataOrDefault(CLEANROOM, false));
    }

    private GTRecipe assemblyRecipe(RecipeMap<?> map, Predicate<GTRecipe> requirements) {
        return map.getAllRecipes()
            .stream()
            .filter(requirements)
            .filter(
                r -> r.mEnabled && !r.mFakeRecipe
                    && r.mSpecialItems == null
                    && !r.getMetadataOrDefault(LOW_GRAVITY, false)
                    && r.mEUt > 0
                    && r.mEUt <= 524288
                    && r.mOutputs.length == 1
                    && r.getOutputChance(0) == 10000
                    && !r.mOutputs[0].isItemEqual(recipe.mOutput)
                    && (r.mFluidOutputs == null || r.mFluidOutputs.length == 0)
                    && r.mFluidInputs.length > 0
                    && Arrays.stream(r.mFluidInputs)
                        .allMatch(f -> f != null && f.amount > 0)
                    && r.mInputs.length > 0
                    && Arrays.stream(r.mInputs)
                        .allMatch(
                            i -> i != null && i.stackSize > 0 && i.getItemDamage() != OreDictionary.WILDCARD_VALUE))
            .findFirst()
            .orElseThrow(() -> new AssertionError("no matching recipe for " + map.unlocalizedName));
    }

    private static List<IAEStack<?>> recipeIngredients(GTRecipe source) {
        var ingredients = new ArrayList<IAEStack<?>>();
        for (var item : source.mInputs) ingredients.add(AEItemStack.create(item));
        for (var fluid : source.mFluidInputs) ingredients.add(AEFluidStack.create(fluid));
        return ingredients;
    }

    private void verifyCrossPattern() throws Exception {
        var ingredients = lineIngredients();
        var slot = installPattern(
            crossHatch,
            ingredients,
            recipe.mOutput,
            RecipeMaps.assemblylineVisualRecipes.unlocalizedName);
        push(slot, ingredients);
        rejectPattern(slot, "tagged assembly without research in precision mode");
        require(
            Boolean.FALSE.equals(AssemblyLineData.researched(List.of(machine), recipe.mOutput)),
            "terminal reports missing research");
        dataHatch.setInventorySlotContents(0, stick(recipe));
        require(
            Boolean.TRUE.equals(AssemblyLineData.researched(List.of(machine), recipe.mOutput)),
            "terminal detects added research");
        startLine();
        require(
            slot.isEmpty() && machine.getRecipeMap() == GoodGeneratorRecipeMaps.preciseAssemblerRecipes,
            "cross-recipe input left residue or switched controller mode");
        finish(1, 4);
        dataHatch.setInventorySlotContents(0, null);
    }

    private ItemStack verifyAssemblerMode(int mode, RecipeMap<?> map) throws Exception {
        require(
            machine.getControllerSlot() == null && dataHatch.getAssemblyLineRecipes()
                .isEmpty(),
            "assembler checks must run without research");
        var source = assemblyRecipe(map, 0);
        var product = source.mOutputs[0];
        var ingredients = recipeIngredients(source);
        for (boolean tagged : new boolean[] { false, true }) {
            machine.setMachineMode(tagged ? 0 : mode);
            var selected = tagged ? RecipeMaps.assemblylineVisualRecipes : map;
            require(machine.getRecipeMap() == selected, "unexpected controller mode for " + map.unlocalizedName);
            long before = delivered(product);
            var slot = installPattern(
                tagged ? crossHatch : patternHatch,
                ingredients,
                product,
                tagged ? map.unlocalizedName : null);
            push(slot, ingredients);
            power.setStoredEU(100_000_000);
            require(
                (boolean) checkRecipe.invoke(machine) && slot.isEmpty(),
                "failed " + map.unlocalizedName
                    + " tagged="
                    + tagged
                    + " for "
                    + product
                    + " with "
                    + machine.getCheckRecipeResult()
                        .getDisplayString());
            require(machine.getRecipeMap() == selected, "delivery changed the controller mode");
            finish(1, 4);
            require(delivered(product) == before + product.stackSize, "wrong output from " + map.unlocalizedName);
        }
        return product;
    }

    private ItemStack verifyCircuitCleanroom() throws Exception {
        var map = RecipeMaps.circuitAssemblerRecipes;
        var source = assemblyRecipe(
            map,
            r -> r.mSpecialValue == -200 || (r.mSpecialValue == 0 && r.getMetadataOrDefault(CLEANROOM, false)));
        var product = source.mOutputs[0];
        long before = delivered(product);
        var ingredients = recipeIngredients(source);
        machine.setMachineMode(0);
        var slot = installPattern(crossHatch, ingredients, product, map.unlocalizedName);
        push(slot, ingredients);
        boolean required = GregTechConfig.requireCleanroom;
        boolean bypass = FakeCleanroom.CLEANROOM_BYPASS;
        try {
            GregTechConfig.requireCleanroom = true;
            FakeCleanroom.CLEANROOM_BYPASS = false;
            require(
                SimpleCheckRecipeResult.ofFailure("cleanroom")
                    .equals(machine.checkAssemblyRequirements(map, source)),
                "missing cleanroom did not block " + product);
            require(MachineLimits.whyNot(List.of(machine), map, source) != null, "terminal ignored missing cleanroom");
            power.setStoredEU(100_000_000);
            rejectPattern(slot, "circuit assembler consumed inputs without a required cleanroom");
            require(delivered(product) == before, "unexpected circuit output without cleanroom");

            GregTechConfig.requireCleanroom = false;
            require(
                MachineLimits.whyNot(List.of(machine), map, source) == null,
                "terminal ignored cleanroom exemption");
            startLine();
            finish(1, 4);
            require(
                slot.isEmpty() && delivered(product) == before + product.stackSize,
                "exempt circuit recipe failed to consume the original delivery");
            return product;
        } finally {
            GregTechConfig.requireCleanroom = required;
            FakeCleanroom.CLEANROOM_BYPASS = bypass;
        }
    }

    private void verifyParallelLimit() throws Exception {
        machine.setMachineMode(0);
        machine.setInventorySlotContents(machine.getControllerSlotIndex(), stick(recipe));
        var factory = IntegratedAssembler.class.getDeclaredMethod("createRecipeThreadProcessingLogic");
        factory.setAccessible(true);
        var logic = (RecipeThreadProcessingLogic) factory.invoke(machine);
        int parallels = machine.getTrueParallel();
        ItemStack[] solids = Arrays.stream(items)
            .map(item -> {
                var stack = item.copy();
                stack.stackSize *= parallels;
                return stack;
            })
            .toArray(ItemStack[]::new);
        FluidStack[] liquids = Arrays.stream(recipe.mFluidInputs)
            .map(fluid -> {
                var stack = fluid.copy();
                stack.amount = Math.multiplyExact(stack.amount, parallels);
                return stack;
            })
            .toArray(FluidStack[]::new);
        logic.setMachine(machine)
            .setRecipeMapSupplier(machine::getRecipeMap)
            .setAvailableVoltage(recipe.mEUt)
            .setAvailableAmperage(parallels)
            .setAmperageOC(false)
            .setEuModifier(machine.getEUtMultiplier())
            .setSpeedBonus(1D / machine.getSpeedMultiplier())
            .setMaxParallel(parallels)
            .setInputItems(solids)
            .setInputFluids(liquids);
        long powerBudget = (long) recipe.mEUt * parallels;
        var mixed = Arrays.copyOf(liquids, liquids.length + 1);
        mixed[0] = liquids[0].copy();
        mixed[0].amount = 1;
        var tagged = liquids[0].copy();
        tagged.tag = new NBTTagCompound();
        tagged.tag.setBoolean("other", true);
        mixed[liquids.length] = tagged;
        logic.setInputFluids(mixed);
        logic.prepareRecipe(powerBudget);
        require(
            !logic.process()
                .wasSuccessful(),
            "fluid with different NBT counted toward demand");
        logic.finishRecipe();
        logic.setInputFluids(liquids);
        logic.prepareRecipe(powerBudget);
        var result = logic.process();
        require(
            result.wasSuccessful() && logic.getCurrentParallels() == 4096,
            "parallel limit: " + result.getDisplayString() + " x" + logic.getCurrentParallels());
        require(
            logic.getDuration() == (int) (recipe.mDuration * (1D / 0.6))
                && logic.getCalculatedEut() == (long) recipe.mEUt * parallels / 2,
            "base duration and power");
        require(
            Arrays.stream(logic.getOutputItems())
                .mapToLong(s -> s.stackSize)
                .sum() == (long) recipe.mOutput.stackSize * parallels,
            "parallel output count");
        require(
            logic.commitInputs() && Arrays.stream(solids)
                .allMatch(s -> s.stackSize == 0)
                && Arrays.stream(liquids)
                    .allMatch(f -> f.amount == 0),
            "parallel consumption");
    }

    private void finish(int threads, int completed) {
        require(
            machine.getRecipeThreadTasks()
                .size() == threads,
            "expected " + threads + " concurrent threads");
        controller.updateEntity();
        for (int i = 0; i < threads; i++) machine.advanceRecipeThreads(Integer.MAX_VALUE, controller::updateEntity);
        long delivered = delivered(recipe.mOutput);
        require(
            machine.getRecipeThreadTasks()
                .isEmpty() && delivered == completed * recipe.mOutput.stackSize,
            "delivery " + completed + " gave " + delivered + " items");
    }

    private long delivered(ItemStack expected) {
        return Arrays.stream(output.mInventory)
            .filter(item -> GTUtility.areStacksEqual(expected, item))
            .mapToInt(item -> item.stackSize)
            .sum() + buffered(patternHatch, expected)
            + buffered(crossHatch, expected);
    }

    private long buffered(SuperMTEHatchCraftingInputME hatch, ItemStack expected) {
        long delivered = 0;
        // GT may choose the pattern hatch's built-in output. This isolated ME grid has no storage cells.
        var tag = new NBTTagCompound();
        hatch.getMEOutput()
            .save(tag);
        var cache = tag.getTagList("patternMEItemOutput", 10);
        for (int i = 0; i < cache.tagCount(); i++) {
            var entry = cache.getCompoundTagAt(i);
            var item = GTUtility.loadItem(entry.getCompoundTag("stack"));
            if (GTUtility.areStacksEqual(expected, item)) delivered += entry.getLong("amount");
        }
        return delivered;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
