package com.xyp.gtneverreset.qa;

import static com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectorRecipes.DRILL_CONSUMPTION_CHANCE;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectorRecipes.DRILL_CONSUMPTION_SCALE;
import static com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectorRecipes.DRILL_INPUT_INDEX;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.cleanroommc.modularui.screen.ModularScreen;
import com.xyp.gtneverreset.common.machine.basicMachine.FragmentWorldCollector;
import com.xyp.gtneverreset.common.machine.hatch.FragmentDimensionHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.multiblock.LargeFragmentWorldCollector;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.common.recipe.gtneverreset.FragmentWorldCollectorRecipes.OreWeights;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtneverreset.utils.enums.ModsItemlist;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import appeng.container.ContainerNull;
import bwcrossmod.galacticgreg.VoidMinerRecipes;
import bwcrossmod.galacticgreg.VoidMinerUtility;
import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.Recipe.RecipeId;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.StoneType;
import gregtech.api.enums.SubTag;
import gregtech.api.enums.VoidingMode;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchEnergy;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.metatileentity.implementations.MTEHatchInputBus;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.recipe.check.CheckRecipeResult;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.api.util.GTRecipe;
import gregtech.api.util.GTUtility;
import gregtech.common.ores.OreManager;
import gregtech.nei.GTNEIDefaultHandler;
import gregtech.nei.GTNEIDefaultHandler.CachedDefaultRecipe;

@Mod(
    modid = "fragmentdimensionhatchqa",
    name = "Fragment Dimension Hatch QA",
    version = "1",
    dependencies = "after:gtneverreset")
public final class FragmentDimensionHatchChecks {

    private static final int Y = 82;
    private static final int STARTUP_TICKS = 140;
    private static final int TRIAL_TICKS = 30;
    private static final int ORE_RECIPE_TICKS = 200;
    private static final int GAS_SUPPLY = 16_000;
    private static final int[] GAS_MULTIPLIERS = { 4, 8, 16, 64 };
    private static final int OUTPUT_COLUMNS = 5;
    private static final int MAX_OUTPUTS = OUTPUT_COLUMNS * OUTPUT_COLUMNS;
    private static final int ORE_OUTPUT_SCALE = 256;
    private static final int MAX_ORE_STACK_SIZE = 64;
    private static final int FULL_CHANCE = 10_000;
    private static final String SCREENSHOT = "fragment-dimension-hatch.png";
    private static final String NEI_SCREENSHOT = "fragment-deep-dark-nei.png";
    private static final String GROUPED_NEI_SCREENSHOT = "fragment-overworld-group-nei.png";
    private static final String METEORIC_IRON_SCREENSHOT = "fragment-moon-meteoric-iron-nei.png";
    private static final String ICE_SCREENSHOT = "fragment-asteroid-ice-nei.png";
    private static final String MACHINE_SCREENSHOT = "fragment-singleblock.png";

    private final StringBuilder report = new StringBuilder();
    private BaseMetaTileEntity controller;
    private BaseMetaTileEntity energy;
    private BaseMetaTileEntity input;
    private BaseMetaTileEntity output;
    private MTEHatchInput gasInput;
    private MTEHatchInput alternateGasInput;
    private FragmentDimensionHatch hatch;
    private FragmentDimensionHatch secondHatch;
    private List<RecipeThreadTask> tasksBeforeClear;
    private int[] dedicatedInputPosition;
    private int[] optionalPortPosition;
    private LargeFragmentWorldCollector collector;
    private FragmentWorldCollector smallCollector;
    private ModularScreen smallScreen;
    private NBTTagCompound idleCollector;
    private ItemStack overworld;
    private ItemStack moon;
    private ItemStack moonMeteoricIron;
    private ItemStack asteroidHydrogen;
    private ItemStack drill;
    private List<GTRecipe> steelFluidRecipes;
    private int normalWearChance;
    private int stage;
    private int trialTime;
    private int ticksAfterRemovingMarker;
    private int menuTicks;
    private int frames;
    private boolean launched;
    private boolean openedNei;
    private boolean capturedDeepDark;
    private boolean capturedOverworld;
    private boolean capturedMoon;
    private volatile boolean smallCaptured;
    private volatile boolean ready;
    private volatile boolean finished;
    private volatile Throwable failure;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean("gtnr.fragment.dimension.hatch.qa")) {
            FMLCommonHandler.instance()
                .bus()
                .register(this);
        }
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ready && !(stage == 12 && smallCaptured)
            || finished
            || failure != null
            || !GregTechAPI.sFullLoadFinished) return;
        var players = MinecraftServer.getServer()
            .getConfigurationManager().playerEntityList;
        if (players.isEmpty()) return;
        var player = (EntityPlayerMP) players.get(0);
        try {
            if (collector == null) {
                prepare(player);
                return;
            }
            energy.setStoredEU(((MTEHatchEnergy) energy.getMetaTileEntity()).maxEUStore());
            int observationTicks = switch (stage) {
                case 0 -> STARTUP_TICKS;
                case 8 -> ticksAfterRemovingMarker;
                case 11 -> ORE_RECIPE_TICKS + TRIAL_TICKS;
                default -> TRIAL_TICKS;
            };
            if (++trialTime < observationTicks) return;

            var tasks = collector.getRecipeThreadTasks();
            report.append("Trial ")
                .append(stage)
                .append(": ")
                .append(tasks.size())
                .append(" tasks, result ")
                .append(
                    collector.getCheckRecipeResult()
                        .getID())
                .append(", ")
                .append(
                    collector.getCheckRecipeResult()
                        .getDisplayString())
                .append(", input EU/t ")
                .append(collector.getMaxInputEu())
                .append('\n');
            for (var task : tasks.stream()
                .limit(2)
                .toList()) {
                var items = new ArrayList<ItemStack>();
                var fluids = new ArrayList<FluidStack>();
                task.getOutputs()
                    .appendDisplayItems(items);
                task.getOutputs()
                    .appendDisplayFluids(fluids);
                report.append("  outputs ")
                    .append(items)
                    .append(", ")
                    .append(fluids)
                    .append('\n');
            }
            switch (stage) {
                case 0 -> {
                    require(tasks.isEmpty(), "an empty dimension hatch started no recipes");
                    setTrial(overworld, null);
                }
                case 1 -> {
                    var circuits = matchingCircuits(tasks, normalRecipes(overworld));
                    require(circuits.size() >= 2, "Overworld marker alone starts different ore circuits: " + circuits);
                    require(
                        hatch.getDimensionMarker()
                            .isItemEqual(overworld),
                        "the Overworld marker remains installed");
                    setTrial(moon, null);
                }
                case 2 -> {
                    var circuits = matchingCircuits(tasks, normalRecipes(moon));
                    require(
                        circuits.size() >= Math.min(2, normalRecipes(moon).size()),
                        "changing to Moon starts its ore circuits: " + circuits);
                    setTrial(overworld, drill);
                }
                case 3 -> {
                    var fluids = new ArrayList<FluidStack>();
                    List<FluidStack> expected = steelFluidRecipes.stream()
                        .flatMap(recipe -> Arrays.stream(recipe.mFluidOutputs))
                        .toList();
                    require(!tasks.isEmpty(), "a drill supplied through the regular input starts fluid recipes");
                    for (var task : tasks) {
                        var outputs = new ArrayList<FluidStack>();
                        task.getOutputs()
                            .appendDisplayFluids(outputs);
                        require(!outputs.isEmpty(), "drill mode starts only fluid recipes", false);
                        fluids.addAll(outputs);
                    }
                    require(
                        fluids.stream()
                            .allMatch(
                                fluid -> expected.stream()
                                    .anyMatch(fluid::isFluidEqual)),
                        "all fluid outputs belong to the installed dimension and drill");
                    require(
                        fluids.stream()
                            .map(FluidStack::getFluidID)
                            .distinct()
                            .count() >= 2,
                        "drill mode starts several Overworld fluid circuits without supplying a circuit");
                    normalWearChance = steelFluidRecipes.get(0)
                        .getMetadataOrDefault(DRILL_CONSUMPTION_CHANCE, 0);
                    setWearChance(DRILL_CONSUMPTION_SCALE);
                    setTrial(overworld, GTUtility.copyAmount(1, drill));
                }
                case 4 -> {
                    var remaining = input.getStackInSlot(0);
                    require(
                        remaining == null || remaining.stackSize == 0,
                        "the live collector consumes the last physical drill head when wear is guaranteed");
                    setWearChance(normalWearChance);
                    setTrial(overworld, null);
                }
                case 5 -> {
                    var circuits = matchingCircuits(tasks, normalRecipes(overworld));
                    require(!circuits.isEmpty(), "ore collection resumes with an empty drill supply: " + circuits);
                    setTrial(null, null);
                }
                case 6 -> {
                    require(tasks.isEmpty(), "emptying both dimension hatches stops new recipes");
                    setTrial(overworld, moon, null);
                }
                case 7 -> {
                    var overworldRecipes = normalRecipes(overworld);
                    var moonRecipes = normalRecipes(moon);
                    var overworldCircuits = matchingCircuits(tasks, overworldRecipes, moonRecipes);
                    var moonCircuits = matchingCircuits(tasks, moonRecipes, overworldRecipes);
                    require(
                        overworldCircuits.size() >= 2 && moonCircuits.size() >= Math.min(2, moonRecipes.size()),
                        "concurrent ore tasks use distinct circuits for both dimensions: Overworld " + overworldCircuits
                            + ", Moon "
                            + moonCircuits);
                    tasksBeforeClear = tasks;
                    setMarker(secondHatch, null);
                    require(
                        collector.getRecipeThreadTasks()
                            .containsAll(tasksBeforeClear),
                        "clearing one live hatch leaves its running tasks in progress");
                    ticksAfterRemovingMarker = TRIAL_TICKS + tasks.stream()
                        .mapToInt(task -> task.getDuration() - task.getProgress())
                        .min()
                        .orElseThrow();
                    stage++;
                    trialTime = 0;
                }
                case 8 -> {
                    var startedAfterClear = tasks.stream()
                        .filter(task -> !tasksBeforeClear.contains(task))
                        .toList();
                    var overworldRecipes = normalRecipes(overworld);
                    var moonRecipes = normalRecipes(moon);
                    require(
                        !matchingCircuits(startedAfterClear, overworldRecipes, moonRecipes).isEmpty(),
                        "the occupied Overworld hatch starts new tasks after the Moon hatch is cleared");
                    require(
                        matchingCircuits(startedAfterClear, moonRecipes, overworldRecipes).isEmpty(),
                        "the cleared Moon hatch starts no new tasks");
                    setTrial(overworld, moon, drill);
                }
                case 9 -> {
                    verifyBothFluidDimensions(tasks);
                    verifyAutomaticGasTrial();
                    prepareManualTrial(player.worldObj);
                }
                case 10 -> {
                    require(
                        !tasks.isEmpty(),
                        "a collector without dimension hatches still runs an ordinary bus recipe");
                    prepareHatchAtCasing(player);
                }
                case 11 -> {
                    verifySmallCollectorOutput();
                    require(
                        smallCollector.onRightclick(smallCollector.getBaseMetaTileEntity(), player),
                        "the native singleblock collector opens its GUI");
                    stage++;
                    trialTime = 0;
                    ready = true;
                }
                case 12 -> {
                    var hatchTile = hatch.getBaseMetaTileEntity();
                    require(hatch.onRightclick(hatchTile, player), "the real dimension hatch opens its GUI");
                    stage++;
                }
                default -> throw new AssertionError("Unexpected trial " + stage);
            }
        } catch (Throwable error) {
            failure = error;
        }
    }

    private void prepareHatchAtCasing(EntityPlayerMP player) {
        controller.disableWorking();
        var hatchTile = place(player.worldObj, optionalPortPosition, GTNRMachineID.FragmentDimensionHatch.id);
        hatch = (FragmentDimensionHatch) hatchTile.getMetaTileEntity();
        require(collector.checkStructure(true, controller), "a dimension hatch also forms at a casing port");
        require(
            hatch.inventoryHandler.insertItem(0, overworld.copy(), false) == null,
            "the GUI inventory accepts a marker");
        var world = player.worldObj;
        int x = hatchTile.getXCoord() + 3;
        int y = hatchTile.getYCoord();
        int z = hatchTile.getZCoord();
        world.setBlock(x, y - 1, z, Blocks.stone, 0, 3);
        world.markBlockForUpdate(hatchTile.getXCoord(), y, z);
        player.playerNetServerHandler.setPlayerLocation(x + 0.5, y, z + 0.5, 90, 0);
        prepareSmallCollector(world, x - 1, y, z);
        // Give the client the block type update before opening this tile's GUI.
        stage++;
        trialTime = 0;
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        var mc = Minecraft.getMinecraft();
        try {
            if (!launched && mc.theWorld == null && mc.currentScreen != null && ++menuTicks > 60) {
                launched = true;
                mc.launchIntegratedServer(
                    "fragment-dimension-qa-" + System.currentTimeMillis(),
                    "Fragment Dimension Hatch QA",
                    new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            }
            if (failure != null) throw failure;
            if (ready && ++frames > 240) throw new AssertionError("The dimension hatch GUI did not open");
        } catch (Throwable error) {
            finish(error);
        }
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        var mc = Minecraft.getMinecraft();
        if (event.phase != TickEvent.Phase.END || !ready || finished || frames < 15) return;
        try {
            if (!smallCaptured) {
                smallScreen = ModularScreen.getCurrent();
                if (smallScreen == null) return;
                screenshot(mc, MACHINE_SCREENSHOT);
                smallCaptured = true;
                frames = 0;
                return;
            }
            if (!openedNei) {
                if (ModularScreen.getCurrent() == null || ModularScreen.getCurrent() == smallScreen) return;
                screenshot(mc, SCREENSHOT);
                require(
                    GuiCraftingRecipe.openRecipeGui(GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES.unlocalizedName),
                    "the fragment collector NEI page opens from the dimension hatch");
                selectLargestOreRecipe(
                    (GuiCraftingRecipe) mc.currentScreen,
                    ModsItemlist.DimensionDeepDark.get(1),
                    "Deep Dark",
                    null);
                openedNei = true;
                frames = 0;
                return;
            }
            require(mc.currentScreen instanceof GuiCraftingRecipe, "NEI remains open on the collection recipes");
            if (!capturedDeepDark) {
                screenshot(mc, NEI_SCREENSHOT);
                selectLargestOreRecipe((GuiCraftingRecipe) mc.currentScreen, overworld, "Overworld", null);
                capturedDeepDark = true;
                frames = 0;
                return;
            }
            if (!capturedOverworld) {
                screenshot(mc, GROUPED_NEI_SCREENSHOT);
                selectLargestOreRecipe(
                    (GuiCraftingRecipe) mc.currentScreen,
                    moon,
                    "Moon meteoric iron",
                    moonMeteoricIron);
                capturedOverworld = true;
                frames = 0;
                return;
            }
            if (!capturedMoon) {
                screenshot(mc, METEORIC_IRON_SCREENSHOT);
                selectLargestOreRecipe(
                    (GuiCraftingRecipe) mc.currentScreen,
                    ModsItemlist.DimensionAsteroids.get(1),
                    "Asteroids hydrogen ice",
                    asteroidHydrogen);
                capturedMoon = true;
                frames = 0;
                return;
            }
            screenshot(mc, ICE_SCREENSHOT);
            finish(null);
        } catch (Throwable error) {
            finish(error);
        }
    }

    private void selectLargestOreRecipe(GuiCraftingRecipe screen, ItemStack marker, String name, ItemStack output) {
        var handler = (GTNEIDefaultHandler) screen.getHandler();
        int count = oreRecipes(marker).stream()
            .filter(recipe -> output == null || contains(recipe.mOutputs, output))
            .mapToInt(recipe -> recipe.mOutputs.length)
            .max()
            .orElseThrow();
        int index = IntStream.range(0, handler.arecipes.size())
            .filter(i -> {
                var recipe = (CachedDefaultRecipe) handler.arecipes.get(i);
                return recipe.mOutputs.size() == count && recipe.mRecipe.mFluidOutputs.length == 0
                    && contains(recipe.mRecipe.mInputs, marker)
                    && (output == null || contains(recipe.mRecipe.mOutputs, output));
            })
            .findFirst()
            .orElseThrow(() -> new AssertionError("NEI has no " + name + " page with " + count + " outputs"));
        screen.openTargetRecipe(RecipeId.of(handler, index));
        require(
            screen.getRecipeIndices()
                .contains(index),
            "NEI selected a " + count + "-output " + name + " recipe");
        var cachedRecipe = (CachedDefaultRecipe) handler.arecipes.get(index);
        if (output != null) {
            var tooltip = GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES.getFrontend()
                .handleNEIItemTooltip(output, new ArrayList<>(), cachedRecipe);
            String key = "gtnr.nei.fragment_world_collection.ore_weight";
            require(StatCollector.canTranslate(key), "the ore weight tooltip is localized");
            require(
                StatCollector.canTranslate("gtnr.nei.fragment_world_collection.page_base_output"),
                "the page's base output total is localized");
            int baseOutput = Arrays.stream(cachedRecipe.mRecipe.mOutputs)
                .mapToInt(stack -> stack.stackSize)
                .sum();
            report.append(name)
                .append(" NEI page base output: ")
                .append(baseOutput)
                .append('\n');
            String weight = output == moonMeteoricIron ? "8" : "150";
            String expected = StatCollector.translateToLocalFormatted(key, weight);
            require(
                tooltip.stream()
                    .anyMatch(line -> line.endsWith(expected)),
                "NEI shows " + name + " weight " + weight);
        }
        var outputs = cachedRecipe.mOutputs;
        require(
            outputs.stream()
                .mapToInt(stack -> stack.relx)
                .distinct()
                .count() == Math.min(count, OUTPUT_COLUMNS)
                && outputs.stream()
                    .mapToInt(stack -> stack.rely)
                    .distinct()
                    .count() == (count + OUTPUT_COLUMNS - 1) / OUTPUT_COLUMNS
                && outputs.stream()
                    .map(stack -> List.of(stack.relx, stack.rely))
                    .distinct()
                    .count() == count,
            "NEI positions all " + count + " " + name + " outputs in distinct cells of a 5 by 5 grid");
    }

    private void screenshot(Minecraft mc, String name) {
        ScreenShotHelper.saveScreenshot(new File("."), name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        require(Files.isRegularFile(Path.of("screenshots", name)), "captured " + name);
    }

    private void prepare(EntityPlayerMP player) {
        var world = player.worldObj;
        player.playerNetServerHandler.setPlayerLocation(0.5, Y + 2, -5.5, 0, 0);
        controller = place(world, new int[] { 0, 0, 0 }, GTNRMachineID.LargeFragmentWorldCollector.id);
        controller.disableWorking();
        collector = (LargeFragmentWorldCollector) controller.getMetaTileEntity();
        require(collector.isBatchModeEnabled(), "a freshly placed collector has batch mode enabled");
        collector.fixAllIssues();
        collector.construct(new ItemStack(Items.stick), false);
        var casings = ports('X');
        dedicatedInputPosition = ports('I').get(0);
        optionalPortPosition = casings.get(2);
        var dimensionTile = place(world, dedicatedInputPosition, GTNRMachineID.FragmentDimensionHatch.id);
        hatch = (FragmentDimensionHatch) dimensionTile.getMetaTileEntity();
        energy = place(
            world,
            casings.get(0),
            ItemList.Hatch_Energy_LuV.get(1)
                .getItemDamage());
        place(
            world,
            casings.get(1),
            ItemList.Hatch_Output_LV.get(1)
                .getItemDamage());
        output = place(
            world,
            ports('O').get(0),
            ItemList.Hatch_Output_Bus_LuV.get(1)
                .getItemDamage());
        var secondDimensionTile = place(world, optionalPortPosition, GTNRMachineID.FragmentDimensionHatch.id);
        secondHatch = (FragmentDimensionHatch) secondDimensionTile.getMetaTileEntity();
        input = place(
            world,
            casings.get(3),
            ItemList.Hatch_Input_Bus_LV.get(1)
                .getItemDamage());
        gasInput = (MTEHatchInput) place(
            world,
            casings.get(4),
            ItemList.Hatch_Input_HV.get(1)
                .getItemDamage()).getMetaTileEntity();
        alternateGasInput = (MTEHatchInput) place(
            world,
            casings.get(5),
            ItemList.Hatch_Input_HV.get(1)
                .getItemDamage()).getMetaTileEntity();
        require(
            collector.checkStructure(true, controller),
            "dimension hatches at both the dedicated input and casing ports form together");
        verifyHatchCrafting(world);
        require(
            dimensionTile.getSizeInventory() == 1 && hatch.getDimensionMarker() == null
                && secondDimensionTile.getSizeInventory() == 1
                && secondHatch.getDimensionMarker() == null,
            "each dimension hatch has one empty slot");
        require(
            dimensionTile.getInventoryStackLimit() == 1 && !hatch.isItemValidForSlot(0, new ItemStack(Items.apple)),
            "the dimension slot holds one marker and rejects unrelated items");
        overworld = ModsItemlist.DimensionOverworld.get(1);
        moon = ModsItemlist.DimensionMoon.get(1);
        drill = GTOreDictUnificator.get(OrePrefixes.toolHeadDrill, Materials.Steel, 64);
        require(overworld != null && moon != null && drill != null, "fixture inputs are registered");
        require(
            hatch.isItemValidForSlot(0, overworld) && hatch.isItemValidForSlot(0, moon),
            "the hatch accepts both registered dimension marker types");
        require(
            hatch.inventoryHandler.isItemValid(0, overworld)
                && !hatch.inventoryHandler.isItemValid(0, new ItemStack(Items.apple)),
            "the GUI inventory accepts dimension markers and filters other items");
        steelFluidRecipes = recipes(overworld).stream()
            .filter(recipe -> recipe.getMetadataOrDefault(DRILL_CONSUMPTION_CHANCE, 0) > 0)
            .filter(recipe -> recipe.mInputs[DRILL_INPUT_INDEX].isItemEqual(drill))
            .toList();
        require(!steelFluidRecipes.isEmpty(), "the Overworld has steel drill recipes");
        verifyRegisteredRecipes();
        var backend = GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES.getBackend();
        report.append("Indexed recipes: Overworld ")
            .append(
                backend.getDimensionRecipes(overworld)
                    .size())
            .append(", Moon ")
            .append(
                backend.getDimensionRecipes(moon)
                    .size())
            .append('\n');
        idleCollector = new NBTTagCompound();
        collector.saveNBTData(idleCollector);
        controller.enableWorking();
    }

    private void verifyHatchCrafting(World world) {
        var grid = new InventoryCrafting(new ContainerNull(), 3, 3);
        var crafting = CraftingManager.getInstance();
        var expected = hatch.getStackForm(1);
        grid.setInventorySlotContents(3, ItemList.Sensor_LV.get(1));
        grid.setInventorySlotContents(4, ItemList.Hatch_Input_Bus_LV.get(1));
        grid.setInventorySlotContents(5, ItemList.Emitter_LV.get(1));
        for (var circuit : List.of(ItemList.Circuit_BasicElectronic, ItemList.Circuit_Microprocessor)) {
            grid.setInventorySlotContents(1, circuit.get(1));
            var result = crafting.findMatchingRecipe(grid, world);
            require(
                result != null && result.stackSize == 1 && result.isItemEqual(expected),
                "an LV input bus with " + circuit.name() + " and LV sensor/emitter crafts one dimension hatch");
        }
        grid.setInventorySlotContents(1, ItemList.Circuit_Quantumcomputer.get(1));
        grid.setInventorySlotContents(4, ItemList.Hull_EV.get(1));
        grid.setInventorySlotContents(7, ItemList.Casing_Gearbox_TungstenSteel.get(1));
        var oldResult = crafting.findMatchingRecipe(grid, world);
        require(
            oldResult == null || !oldResult.isItemEqual(expected),
            "the old IV circuit, EV hull and tungstensteel gearbox recipe no longer crafts a dimension hatch");
    }

    private void prepareManualTrial(World world) {
        controller.disableWorking();
        collector.loadNBTData((NBTTagCompound) idleCollector.copy());
        input.setInventorySlotContents(0, null);
        for (int slot = 0; slot < output.getSizeInventory(); slot++) output.setInventorySlotContents(slot, null);
        var ordinaryInput = place(
            world,
            dedicatedInputPosition,
            ItemList.Hatch_Input_Bus_LV.get(1)
                .getItemDamage());
        place(
            world,
            optionalPortPosition,
            ItemList.Hatch_Input_Bus_LV.get(1)
                .getItemDamage());
        require(collector.checkStructure(true, controller), "the original input bus layout still forms");
        GTRecipe recipe = oreRecipes(overworld).stream()
            .findFirst()
            .orElseThrow();
        verifyNobleGasBoosts(ordinaryInput, recipe);
        var iceRecipe = oreRecipes(ModsItemlist.DimensionAsteroids.get(1)).stream()
            .filter(candidate -> contains(candidate.mOutputs, asteroidHydrogen))
            .findFirst()
            .orElseThrow();
        var iceTask = verifyGasTrial(ordinaryInput, iceRecipe, null, null, null, 1);
        var iceOutputs = new ArrayList<ItemStack>();
        iceTask.getOutputs()
            .appendDisplayItems(iceOutputs);
        require(contains(iceOutputs, asteroidHydrogen), "the large collector produces extractable hydrogen ice");
        clearGasTrial();
        setManualInputs(ordinaryInput, recipe, null);
        controller.enableWorking();
        stage++;
        trialTime = 0;
    }

    private void setManualInputs(BaseMetaTileEntity ordinaryInput, GTRecipe recipe, ItemStack tool) {
        var inputBus = (MTEHatchInputBus) ordinaryInput.getMetaTileEntity();
        ordinaryInput.setInventorySlotContents(0, GTUtility.copyAmount(1, recipe.mInputs[0]));
        ordinaryInput.setInventorySlotContents(1, tool == null ? null : tool.copy());
        ordinaryInput
            .setInventorySlotContents(inputBus.getCircuitSlot(), GTUtility.copyAmount(1, recipeCircuit(recipe)));
    }

    private void verifyNobleGasBoosts(BaseMetaTileEntity inputBus, GTRecipe oreRecipe) {
        var gasTypes = VoidMinerUtility.NOBLE_GASSES;
        var fluidRecipe = steelFluidRecipes.get(0);
        verifyGasTrial(inputBus, oreRecipe, null, null, null, 1);
        int fluidCost = requiredGas(verifyGasTrial(inputBus, fluidRecipe, drill, null, null, 1));
        for (int i = 0; i < GAS_MULTIPLIERS.length; i++) {
            var supply = new FluidStack(gasTypes[i].getFluid(), GAS_SUPPLY);
            verifyGasTrial(inputBus, oreRecipe, null, supply, null, GAS_MULTIPLIERS[i]);
            verifyGasTrial(inputBus, fluidRecipe, drill, supply, null, GAS_MULTIPLIERS[i]);
        }
        var insufficientSupply = new FluidStack(gasTypes[3].getFluid(), 1);
        var lowerGrade = new FluidStack(gasTypes[0].getFluid(), GAS_SUPPLY);
        var higherGrade = new FluidStack(gasTypes[3].getFluid(), GAS_SUPPLY);
        verifyGasTrial(inputBus, fluidRecipe, drill, insufficientSupply, null, 1);
        verifyGasTrial(inputBus, fluidRecipe, drill, insufficientSupply, lowerGrade, 4);
        verifyGasTrial(inputBus, fluidRecipe, drill, lowerGrade, higherGrade, 64);
        require(
            gasInput.getFluidAmount() == lowerGrade.amount,
            "the highest available gas leaves lower-grade gas intact");
        var half = new FluidStack(gasTypes[3].getFluid(), fluidCost / 2);
        var rest = new FluidStack(gasTypes[3].getFluid(), fluidCost - half.amount);
        verifyGasTrial(inputBus, fluidRecipe, drill, half, rest, 64);
        require(
            gasInput.getFluidAmount() == 0 && alternateGasInput.getFluidAmount() == 0,
            "the same gas is combined across two hatches to meet the exact debit");
    }

    private RecipeThreadTask verifyGasTrial(BaseMetaTileEntity inputBus, GTRecipe recipe, ItemStack tool,
        FluidStack supply, FluidStack otherSupply, int multiplier) {
        clearGasTrial();
        collector.setVoidingMode(VoidingMode.VOID_ALL);
        setManualInputs(inputBus, recipe, tool);
        fillGasInput(gasInput, supply);
        fillGasInput(alternateGasInput, otherSupply);
        String trial = (recipe.mFluidOutputs.length == 0 ? "ore" : "fluid") + " ×"
            + multiplier
            + (supply == null ? " without gas"
                : " with " + supply.getFluid()
                    .getName() + " " + supply.amount + " L")
            + (otherSupply == null ? ""
                : " and " + otherSupply.getFluid()
                    .getName() + " " + otherSupply.amount + " L");
        var task = startGasTrial(trial);
        verifyGasTrialOutput(recipe, task, trial, multiplier);
        int debit = multiplier == 1 ? 0 : requiredGas(task);
        int supplied = (supply == null ? 0 : supply.amount) + (otherSupply == null ? 0 : otherSupply.amount);
        int consumed = supplied - gasInput.getFluidAmount() - alternateGasInput.getFluidAmount();
        require(consumed == debit, trial + " consumes " + consumed + " L of gas, expected " + debit + " L");
        return task;
    }

    private void verifyAutomaticGasTrial() {
        controller.disableWorking();
        clearGasTrial();
        collector.setVoidingMode(VoidingMode.VOID_ALL);
        setMarker(hatch, overworld);
        setMarker(secondHatch, null);
        var fluidRecipe = steelFluidRecipes.get(0);
        var bus = (MTEHatchInputBus) input.getMetaTileEntity();
        var circuit = GTUtility.getIntegratedCircuit(recipeCircuit(fluidRecipe).getItemDamage());
        input.setInventorySlotContents(bus.getCircuitSlot(), circuit);
        require(
            input.getStackInSlot(bus.getCircuitSlot()).stackSize == 0,
            "the program is a native zero-size ghost circuit");
        input.setInventorySlotContents(0, drill.copy());
        fillGasInput(gasInput, new FluidStack(VoidMinerUtility.NOBLE_GASSES[2].getFluid(), GAS_SUPPLY));
        var task = startGasTrial("dimension hatch gas trial");
        var fluid = fluidRecipe.mFluidOutputs[0];
        var outputs = new ArrayList<FluidStack>();
        task.getOutputs()
            .appendDisplayFluids(outputs);
        report.append("Programmed circuit ")
            .append(input.getStackInSlot(bus.getCircuitSlot()))
            .append(", live stored inputs ")
            .append(collector.getStoredInputs())
            .append(", parallels ")
            .append(task.getParallels())
            .append(", task duration ")
            .append(task.getDuration())
            .append(", gas remaining ")
            .append(gasInput.getFluidAmount())
            .append(", output ")
            .append(
                outputs.stream()
                    .map(
                        output -> output.getFluid()
                            .getName() + " "
                            + output.amount)
                    .toList())
            .append(", recipe output ")
            .append(
                fluid.getFluid()
                    .getName())
            .append(" ")
            .append(fluid.amount)
            .append('\n');
        require(
            task.getOutputs()
                .getFluidAmount(fluid)
                .longValueExact() == (long) fluid.amount * task.getParallels() * 16,
            "dimension hatch starts the programmed drilling recipe with 16× fluid yield");
        require(GAS_SUPPLY - gasInput.getFluidAmount() == requiredGas(task), "dimension hatch recipe debits xenon");
        clearGasTrial();
        input.setInventorySlotContents(0, null);
        require(
            !checkLargeRecipe().wasSuccessful() && collector.getRecipeThreadTasks()
                .isEmpty(),
            "a programmed drilling circuit stops when the drill is absent");
        input.setInventorySlotContents(bus.getCircuitSlot(), null);
    }

    private void fillGasInput(MTEHatchInput hatch, FluidStack supply) {
        if (supply != null) require(
            hatch.fill(supply.copy(), true) == supply.amount,
            "the fluid input hatch accepts " + supply.getFluid()
                .getName(),
            false);
    }

    private RecipeThreadTask startGasTrial(String trial) {
        var result = checkLargeRecipe();
        require(result.wasSuccessful(), "started " + trial + ": " + result.getID());
        var tasks = collector.getRecipeThreadTasks();
        require(tasks.size() == 1, "one processing check starts one thread", false);
        return tasks.get(0);
    }

    private CheckRecipeResult checkLargeRecipe() {
        collector.startRecipeProcessing();
        try {
            collector.setCheckRecipeResult(collector.checkProcessing());
        } finally {
            collector.endRecipeProcessing();
        }
        return collector.getCheckRecipeResult();
    }

    private void clearGasTrial() {
        collector.loadNBTData((NBTTagCompound) idleCollector.copy());
        gasInput.setFillableStack(null);
        alternateGasInput.setFillableStack(null);
    }

    private static int requiredGas(RecipeThreadTask task) {
        return (int) ((task.getDuration() + 9L) / 10);
    }

    private void verifyGasTrialOutput(GTRecipe recipe, RecipeThreadTask task, String trial, int multiplier) {
        long scale = (long) multiplier * task.getParallels();
        if (recipe.mFluidOutputs.length != 0) {
            var fluid = recipe.mFluidOutputs[0];
            long amount = task.getOutputs()
                .getFluidAmount(fluid)
                .longValueExact();
            require(amount == scale * fluid.amount, trial + " produces " + amount + " L");
            return;
        }
        int guaranteedSlot = IntStream.range(0, recipe.mOutputs.length)
            .filter(slot -> recipe.getOutputChance(slot) == FULL_CHANCE)
            .findFirst()
            .orElseThrow();
        var ore = recipe.mOutputs[guaranteedSlot];
        long baseAmount = Arrays.stream(recipe.mOutputs)
            .filter(ore::isItemEqual)
            .mapToLong(stack -> stack.stackSize)
            .sum();
        var outputs = new ArrayList<ItemStack>();
        task.getOutputs()
            .appendDisplayItems(outputs);
        long amount = outputs.stream()
            .filter(ore::isItemEqual)
            .mapToLong(stack -> stack.stackSize)
            .sum();
        require(amount == scale * baseAmount, trial + " produces " + amount + " ore items");
    }

    private void prepareSmallCollector(World world, int x, int y, int z) {
        var tile = place(world, new int[] { x, y - Y, z }, GTNRMachineID.FragmentWorldCollector.id);
        tile.disableWorking();
        smallCollector = (FragmentWorldCollector) tile.getMetaTileEntity();
        require(
            smallCollector.mInputSlotCount == 3 && smallCollector.mOutputItems.length == MAX_OUTPUTS,
            "the singleblock collector exposes three input and " + MAX_OUTPUTS + " output slots");

        var firstOutput = new ItemStack(Blocks.stone, 7);
        var lastOutput = new ItemStack(Blocks.gravel, 18);
        var pendingOutput = new ItemStack(Blocks.sand, 12);
        tile.setInventorySlotContents(7, firstOutput);
        tile.setInventorySlotContents(18, lastOutput);
        smallCollector.mOutputItems[11] = pendingOutput;
        var legacy = new NBTTagCompound();
        tile.writeToNBT(legacy);
        legacy.removeTag("FragmentCollectorExpandedSlots");
        tile.readFromNBT(legacy);
        smallCollector = (FragmentWorldCollector) tile.getMetaTileEntity();
        require(
            tile.getStackInSlot(7) == null && ItemStack.areItemStacksEqual(tile.getStackInSlot(8), firstOutput)
                && ItemStack.areItemStacksEqual(tile.getStackInSlot(19), lastOutput)
                && ItemStack.areItemStacksEqual(smallCollector.mOutputItems[11], pendingOutput),
            "the legacy output inventory shifts once and preserves pending outputs");
        var migrated = new NBTTagCompound();
        tile.writeToNBT(migrated);
        tile.readFromNBT(migrated);
        smallCollector = (FragmentWorldCollector) tile.getMetaTileEntity();
        require(
            ItemStack.areItemStacksEqual(tile.getStackInSlot(8), firstOutput)
                && ItemStack.areItemStacksEqual(tile.getStackInSlot(19), lastOutput),
            "saving and reloading the migrated output inventory keeps its slots");
        tile.setInventorySlotContents(8, null);
        tile.setInventorySlotContents(19, null);
        smallCollector.mOutputItems[11] = null;

        var recipe = oreRecipes(moon).stream()
            .filter(candidate -> contains(candidate.mOutputs, moonMeteoricIron))
            .findFirst()
            .orElseThrow();
        int firstInput = smallCollector.getInputSlot();
        tile.setInventorySlotContents(firstInput, moon.copy());
        tile.setInventorySlotContents(smallCollector.getCircuitSlot(), GTUtility.copyAmount(1, recipeCircuit(recipe)));
        require(
            smallCollector.fill(new FluidStack(VoidMinerUtility.NOBLE_GASSES[0].getFluid(), GAS_SUPPLY), true) == 0,
            "the singleblock collector rejects noble gas");
        require(smallCollector.maxEUInput() == 8 && tile.getStoredEU() == 0, "the ULV collector starts empty");
        require(
            smallCollector.inventoryHandler
                .insertItem(smallCollector.rechargerSlotStartIndex(), new ItemStack(Items.redstone, 2), false) == null,
            "the battery slot accepts two redstone dust");
        tile.enableWorking();
    }

    private void verifySmallCollectorOutput() {
        var tile = smallCollector.getBaseMetaTileEntity();
        require(
            tile.getStackInSlot(smallCollector.rechargerSlotStartIndex()) == null,
            "both redstone dust are consumed");
        require(tile.getStoredEU() == 0, "the collector spends all 1600 EU on one ore recipe");
        int meteoricIronAmount = IntStream.range(0, MAX_OUTPUTS)
            .mapToObj(i -> tile.getStackInSlot(smallCollector.getOutputSlot() + i))
            .filter(stack -> stack != null && moonMeteoricIron.isItemEqual(stack))
            .mapToInt(stack -> stack.stackSize)
            .sum();
        require(
            meteoricIronAmount == 3,
            "redstone alone powers the collector to output all 3 Moon meteoric iron items");
    }

    private void setTrial(ItemStack marker, ItemStack tool) {
        setTrial(marker, null, tool);
    }

    private void setTrial(ItemStack marker, ItemStack secondMarker, ItemStack tool) {
        controller.disableWorking();
        // Discard jobs from the previous trial so only new recipe starts are observed.
        collector.loadNBTData((NBTTagCompound) idleCollector.copy());
        setMarker(hatch, marker);
        setMarker(secondHatch, secondMarker);
        if (secondMarker != null) collector.setVoidingMode(VoidingMode.VOID_ALL);
        input.setInventorySlotContents(0, tool == null ? null : tool.copy());
        controller.enableWorking();
        stage++;
        trialTime = 0;
    }

    private void setMarker(FragmentDimensionHatch target, ItemStack marker) {
        target.inventoryHandler.extractItem(0, 1, false);
        if (marker != null) require(
            target.inventoryHandler.insertItem(0, marker.copy(), false) == null,
            "the GUI inventory accepted the new marker",
            false);
        var actual = target.getDimensionMarker();
        require(
            marker == null ? actual == null : actual != null && actual.isItemEqual(marker),
            "the dimension slot change is reflected on the server",
            false);
    }

    private void verifyBothFluidDimensions(List<RecipeThreadTask> tasks) {
        var overworldFluids = fluidOutputs(overworld);
        var moonFluids = fluidOutputs(moon);
        boolean sawOverworld = false;
        boolean sawMoon = false;
        for (var task : tasks) {
            var outputs = new ArrayList<FluidStack>();
            task.getOutputs()
                .appendDisplayFluids(outputs);
            require(!outputs.isEmpty(), "the shared steel drill keeps both dimensions in fluid mode", false);
            for (var fluid : outputs) {
                boolean matchesOverworld = overworldFluids.stream()
                    .anyMatch(fluid::isFluidEqual);
                boolean matchesMoon = moonFluids.stream()
                    .anyMatch(fluid::isFluidEqual);
                require(matchesOverworld || matchesMoon, "the fluid output belongs to an active dimension", false);
                sawOverworld |= matchesOverworld && !matchesMoon;
                sawMoon |= matchesMoon && !matchesOverworld;
            }
        }
        require(sawOverworld && sawMoon, "one steel drill supply starts concurrent Overworld and Moon fluid recipes");
    }

    private List<FluidStack> fluidOutputs(ItemStack marker) {
        return recipes(marker).stream()
            .filter(recipe -> recipe.getMetadataOrDefault(DRILL_CONSUMPTION_CHANCE, 0) > 0)
            .filter(recipe -> recipe.mInputs[DRILL_INPUT_INDEX].isItemEqual(drill))
            .flatMap(recipe -> Arrays.stream(recipe.mFluidOutputs))
            .toList();
    }

    private void setWearChance(int chance) {
        // Change the isolated game recipes only so the physical debit can be asserted without a random failure.
        for (var recipe : steelFluidRecipes) recipe.getMetadataStorage()
            .store(DRILL_CONSUMPTION_CHANCE, chance);
    }

    private List<int[]> ports(char symbol) {
        String[][] shape = MultiblockStructureLoader.load("large_fragment_world_collector");
        var ports = new ArrayList<int[]>();
        for (int row = 0; row < shape.length; row++) {
            for (int depth = 0; depth < shape[row].length; depth++) {
                String line = shape[row][depth];
                for (int col = 0; col < line.length(); col++) {
                    if (line.charAt(col) != symbol) continue;
                    var pos = new int[3];
                    collector.getExtendedFacing()
                        .getWorldOffset(new int[] { col - 1, row - 3, depth }, pos);
                    ports.add(pos);
                }
            }
        }
        return ports;
    }

    private static BaseMetaTileEntity place(World world, int[] position, int id) {
        int x = position[0], y = Y + position[1], z = position[2];
        world.setBlockToAir(x, y, z);
        world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        tile.setInitialValuesAsNBT(null, (short) id);
        tile.setFrontFacing(ForgeDirection.NORTH);
        return tile;
    }

    private static List<GTRecipe> recipes(ItemStack marker) {
        return GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES.getAllRecipes()
            .stream()
            .filter(
                recipe -> Arrays.stream(recipe.mInputs)
                    .anyMatch(ingredient -> ingredient != null && marker.isItemEqual(ingredient)))
            .toList();
    }

    private void verifyRegisteredRecipes() {
        var barnardDirt = ModsItemlist.BarnardaCDirt.get(1);
        require(barnardDirt != null, "Barnard C dirt is available in the test instance");
        require(recipes(barnardDirt).isEmpty(), "no collector recipe takes Barnard C dirt");
        require(
            !recipes(ModsItemlist.DimensionBarnardC.get(1)).isEmpty(),
            "the Barnard C marker still selects recipes");

        var nativeTables = RecipeMaps.voidMinerRecipes.getAllRecipes();
        require(!nativeTables.isEmpty(), "the test instance has native Void Miner ore tables");
        for (var table : nativeTables) verifyVoidMinerTable(table);
        report.append("Verified guaranteed ore amounts against ")
            .append(nativeTables.size())
            .append(" native Void Miner ore tables\n");

        var moonTable = nativeTables.stream()
            .filter(table -> contains(table.mInputs, moon))
            .findFirst()
            .orElseThrow();
        moonMeteoricIron = Arrays.stream(moonTable.mOutputs)
            .filter(FragmentDimensionHatchChecks::isNormalMeteoricIron)
            .findFirst()
            .orElseThrow();
        var moonWeights = (VoidMinerRecipes.Weights) moonTable.mSpecialItems;
        require(
            moonWeights.getWeight(moonMeteoricIron) == 8,
            "Moon meteoric iron carries weight 8 from small ore generation");
        require(
            oreRecipes(overworld).stream()
                .flatMap(recipe -> Arrays.stream(recipe.mOutputs))
                .noneMatch(FragmentDimensionHatchChecks::isNormalMeteoricIron),
            "the Moon's meteoric iron is not collected from the Overworld");
        verifyIceOres(ModsItemlist.DimensionAsteroids, 1);
        verifyIceOres(ModsItemlist.DimensionKuiperBelt, 2);

        require(
            GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES.getAllRecipes()
                .stream()
                .flatMap(recipe -> Arrays.stream(recipe.mFluidInputs))
                .noneMatch(
                    input -> input != null && Arrays.stream(VoidMinerUtility.NOBLE_GASSES)
                        .anyMatch(input::isFluidEqual)),
            "noble gas remains optional for every registered recipe");
        verifyCircuitRanges();
    }

    private void verifyIceOres(ModsItemlist dimension, int variants) {
        Map<Materials, Set<GTUtility.ItemId>> variantsByMaterial = new HashMap<>();
        for (var recipe : oreRecipes(dimension.get(1))) {
            var weights = (OreWeights) recipe.mSpecialItems;
            for (var output : recipe.mOutputs) {
                try (var info = OreManager.getOreInfo(output)) {
                    if (info == null || !(info.material instanceof Materials material)) continue;
                    require(material.isValidForStone(info.stoneType), dimension + " invalid host for " + output, false);
                    var weight = weights.weights()
                        .get(GTUtility.ItemId.createNoCopy(output));
                    require(weight != null && weight > 0, dimension + " missing weight for " + output, false);
                    if (!material.contains(SubTag.ICE_ORE)) continue;
                    variantsByMaterial.computeIfAbsent(material, ignored -> new HashSet<>())
                        .add(GTUtility.ItemId.createNoCopy(output));
                    var raw = material.getPart(OrePrefixes.rawOre, 1);
                    require(contains(OreManager.getPotentialDrops(info), raw), output + " drops " + raw, false);
                    verifyExtraction(output, raw);
                    if (dimension == ModsItemlist.DimensionAsteroids) {
                        if (material == Materials.Hydrogen) {
                            asteroidHydrogen = output;
                            require(
                                weight == 150 && output.stackSize == 25 && recipeCircuit(recipe).getItemDamage() == 1,
                                "Asteroids circuit 1 retains 25 hydrogen ice at weight 150");
                        }
                        info.stoneType = StoneType.Asteroid;
                        verifyExtraction(OreManager.getStack(info, 1), raw);
                    }
                }
            }
        }
        require(
            variantsByMaterial.size() == 7 && variantsByMaterial.values()
                .stream()
                .allMatch(items -> items.size() == variants),
            dimension + " has " + variants + " extractable variants for each of the seven ice ores");
    }

    private void verifyExtraction(ItemStack block, ItemStack raw) {
        var expected = RecipeMaps.fluidExtractionRecipes.findRecipeQuery()
            .items(raw)
            .find();
        var actual = RecipeMaps.fluidExtractionRecipes.findRecipeQuery()
            .items(GTUtility.copyAmount(1, block))
            .find();
        require(
            expected != null && actual != null
                && actual.mDuration == expected.mDuration
                && actual.mEUt == expected.mEUt
                && actual.getFluidOutput(0)
                    .isFluidStackIdentical(expected.getFluidOutput(0)),
            block + " extracts like " + raw);
    }

    private void verifyVoidMinerTable(GTRecipe table) {
        var marker = table.mInputs[0];
        var weights = (VoidMinerRecipes.Weights) table.mSpecialItems;
        var recipes = oreRecipes(marker);
        require(
            recipes.size() == (table.mOutputs.length + MAX_OUTPUTS - 1) / MAX_OUTPUTS,
            marker + " splits weighted ores into full groups of up to " + MAX_OUTPUTS,
            false);
        Set<GTUtility.ItemId> seen = new HashSet<>();
        for (var recipe : recipes) {
            var collectorWeights = (OreWeights) recipe.mSpecialItems;
            require(
                collectorWeights.totalWeight() == weights.getTotalWeight(),
                marker + " uses the dimension's total weight",
                false);
            require(
                recipe.mInputs.length == 2 && recipe.mInputs[0].stackSize == 0
                    && recipe.mEUt == 8
                    && recipe.mDuration == ORE_RECIPE_TICKS,
                marker + " ore group uses a reusable marker and circuit at 8 EU/t for 200 ticks",
                false);
            for (int slot = 0; slot < recipe.mOutputs.length; slot++) {
                var ore = recipe.mOutputs[slot];
                float weight = weights.getWeight(ore);
                require(weight > 0, marker + " includes unexpected ore " + ore, false);
                var id = GTUtility.ItemId.createNoCopy(ore);
                require(seen.add(id), marker + " repeats ore " + ore, false);
                require(
                    collectorWeights.weights()
                        .getOrDefault(id, 0f) == weight,
                    marker + " retains weight for " + ore,
                    false);
                int stackLimit = Math.min(MAX_ORE_STACK_SIZE, ore.getMaxStackSize());
                int weightedAmount = Math.round(ORE_OUTPUT_SCALE * weight / weights.getTotalWeight());
                int expectedAmount = Math.max(1, Math.min(stackLimit, weightedAmount));
                require(
                    ore.stackSize == expectedAmount && recipe.getOutputChance(slot) == FULL_CHANCE,
                    marker + " always gives " + expectedAmount + " of " + ore + " according to the dimension's weight",
                    false);
            }
        }
        require(seen.size() == table.mOutputs.length, marker + " retains every native weighted ore output", false);
    }

    private static boolean isNormalMeteoricIron(ItemStack stack) {
        try (var ore = OreManager.getOreInfo(stack)) {
            return ore != null && ore.material == Materials.MeteoricIron && !ore.isSmall;
        }
    }

    private void verifyCircuitRanges() {
        var pool = GTNRRecipeMaps.FRAGMENT_WORLD_COLLECTION_RECIPES.getAllRecipes();
        Map<GTUtility.ItemId, Set<Integer>> oreCircuits = new HashMap<>();
        Item glass = Item.getItemFromBlock(Blocks.stained_glass);
        for (var recipe : pool) {
            boolean drilling = recipe.getMetadataOrDefault(DRILL_CONSUMPTION_CHANCE, 0) > 0;
            require(recipe.mOutputs.length <= MAX_OUTPUTS, "every recipe fits the native output slots", false);
            for (var stack : recipe.mInputs) {
                if (stack == null) continue;
                require(stack.getItem() != glass, "no collection recipe uses colored glass", false);
                if (!GTUtility.isAnyIntegratedCircuit(stack)) continue;
                int mode = stack.getItemDamage();
                require(
                    drilling ? mode >= 15 && mode <= 24 : mode >= 0 && mode <= 14,
                    "circuit " + mode + (drilling ? " is assigned to drilling" : " is assigned to collection"),
                    false);
                if (!drilling) {
                    var marker = GTUtility.ItemId.createNoCopy(recipe.mInputs[0]);
                    require(
                        oreCircuits.computeIfAbsent(marker, ignored -> new HashSet<>())
                            .add(mode),
                        "the dimension marker and circuit " + mode + " select a unique collection recipe",
                        false);
                }
            }
        }
        report.append("Collection uses circuits 0–14 across ")
            .append(oreCircuits.size())
            .append(" dimensions without colored glass; drilling uses circuits 15–24\n");
        require(
            oreRecipes(overworld).stream()
                .anyMatch(recipe -> recipe.mOutputs.length == MAX_OUTPUTS),
            "the Overworld fills the recipe output grid with weighted ores");
    }

    private static ItemStack recipeCircuit(GTRecipe recipe) {
        return Arrays.stream(recipe.mInputs)
            .filter(stack -> stack != null && GTUtility.isAnyIntegratedCircuit(stack))
            .findFirst()
            .orElseThrow();
    }

    private static List<GTRecipe> normalRecipes(ItemStack marker) {
        return recipes(marker).stream()
            .filter(recipe -> recipe.mFluidOutputs.length == 0)
            .toList();
    }

    private static List<GTRecipe> oreRecipes(ItemStack marker) {
        return normalRecipes(marker).stream()
            .filter(recipe -> recipe.mSpecialItems instanceof OreWeights)
            .toList();
    }

    private static List<Integer> matchingCircuits(List<RecipeThreadTask> tasks, List<GTRecipe> candidates) {
        return matchingCircuits(tasks, candidates, List.of());
    }

    private static List<Integer> matchingCircuits(List<RecipeThreadTask> tasks, List<GTRecipe> candidates,
        List<GTRecipe> otherDimension) {
        var circuits = new ArrayList<Integer>();
        for (var task : tasks) {
            var outputs = new ArrayList<ItemStack>();
            task.getOutputs()
                .appendDisplayItems(outputs);
            if (outputs.isEmpty() || otherDimension.stream()
                .anyMatch(recipe -> matchesOutputs(recipe, outputs))) continue;
            var matching = candidates.stream()
                .filter(recipe -> matchesOutputs(recipe, outputs))
                .flatMap(recipe -> Arrays.stream(recipe.mInputs))
                .filter(stack -> stack != null && GTUtility.isAnyIntegratedCircuit(stack))
                .map(ItemStack::getItemDamage)
                .distinct()
                .toList();
            if (matching.size() == 1 && !circuits.contains(matching.get(0))) circuits.add(matching.get(0));
        }
        return circuits;
    }

    private static boolean matchesOutputs(GTRecipe recipe, List<ItemStack> outputs) {
        if (!outputs.stream()
            .allMatch(output -> contains(recipe.mOutputs, output))) return false;
        for (int index = 0; index < recipe.mOutputs.length; index++) {
            ItemStack item = recipe.mOutputs[index];
            if (item != null && recipe.getOutputChance(index) >= FULL_CHANCE && !contains(outputs, item)) return false;
        }
        return true;
    }

    private static boolean contains(ItemStack[] stacks, ItemStack wanted) {
        return Arrays.stream(stacks)
            .anyMatch(stack -> stack != null && wanted.isItemEqual(stack));
    }

    private static boolean contains(List<ItemStack> stacks, ItemStack wanted) {
        return stacks.stream()
            .anyMatch(stack -> stack != null && wanted.isItemEqual(stack));
    }

    private void require(boolean condition, String message) {
        require(condition, message, true);
    }

    private void require(boolean condition, String message, boolean log) {
        if (!condition) throw new AssertionError(message);
        if (log) report.append(message)
            .append('\n');
    }

    private void finish(Throwable error) {
        finished = true;
        try {
            if (error != null) {
                error.printStackTrace();
                report.append(error)
                    .append('\n');
            }
            Files.writeString(Path.of("report.txt"), report);
            Files.writeString(Path.of("result.txt"), error == null ? "PASS\n" : "FAIL\n");
        } catch (Exception writeFailure) {
            writeFailure.printStackTrace();
        }
        Minecraft.getMinecraft()
            .shutdown();
    }
}
