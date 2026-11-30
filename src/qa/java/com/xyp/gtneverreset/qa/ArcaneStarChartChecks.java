package com.xyp.gtneverreset.qa;

import java.io.File;
import java.lang.reflect.Field;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.glodblock.github.loader.ItemAndBlockHolder;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartController;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEFluidStack;
import appeng.tile.networking.TileEnergyCell;
import appeng.tile.storage.TileDrive;
import appeng.util.item.AEFluidStack;
import codechicken.nei.recipe.RecipeCatalysts;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.casing.Casings;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.TierEU;
import gregtech.api.enums.VoidingMode;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchInput;
import gregtech.api.metatileentity.implementations.MTEHatchOutput;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTUtility;
import gregtech.common.misc.WirelessNetworkManager;
import gregtech.common.misc.spaceprojects.SpaceProjectManager;
import gregtech.common.tileentities.machines.MTEHatchInputME;
import tectech.TecTech;
import tectech.recipe.EyeOfHarmonyRecipe;
import tectech.recipe.TecTechRecipeMaps;

@Mod(modid = "arcanestarchartqa", name = "Arcane Star Chart QA", version = "1", dependencies = "after:gtneverreset")
public final class ArcaneStarChartChecks {

    private static final int X = 0, Y = 95, Z = 0;
    private static final int CENTER_Z = Z + 16;
    private static final int PARALLELS = 1024, THREADS = 8;
    private static final String HYDROGEN = "arcaneHydrogen", HELIUM = "arcaneHelium", TASKS = "gtnrRecipeThreads";
    private static final String ACTIVE_SCREENSHOT = "arcane-star-chart-active.png";
    private static final String INACTIVE_SCREENSHOT = "arcane-star-chart-inactive.png";

    private final StringBuilder report = new StringBuilder();
    private final UUID owner = UUID.randomUUID();
    private final BaseActionSource meAction = new BaseActionSource();
    private ArcaneStarChartController chart;
    private BaseMetaTileEntity chartTile, itemInput, itemOutput;
    private MTEHatchInput hydrogenInput, heliumInput;
    private MTEHatchInputME meInput;
    private IMEMonitor<IAEFluidStack> meFuel;
    private TileEnergyCell mePower;
    private MTEHatchOutput fluidOutput;
    private ItemStack selector, alternateSelector;
    private EyeOfHarmonyRecipe recipe, alternateRecipe;
    private BigInteger expectedBalance;
    private double aePowerBeforeLaunch;
    private int ticks, stage, completionStart, menuTicks, renderFrames, waitingForRenderFrames;
    private byte expectedStarTier;
    private Field clientStarTier, clientStarRenderer;
    private boolean launched, finished;
    private volatile boolean screenshotReady;
    private volatile boolean activeScreenshotReady, activeScreenshotCaptured;
    private volatile Throwable failure;
    private volatile Object cofhLoginListener;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean("gtnr.arcane.star.chart.qa")) FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || failure != null || screenshotReady || !GregTechAPI.sFullLoadFinished)
            return;
        var players = MinecraftServer.getServer()
            .getConfigurationManager().playerEntityList;
        if (players.isEmpty()) return;
        var player = (EntityPlayerMP) players.get(0);
        try {
            if (chart == null) {
                prepare(player);
                return;
            }
            ticks++;
            switch (stage) {
                case 0 -> {
                    if (ticks >= 80) {
                        verifyFuelGate();
                        prepareMeInput(player.worldObj);
                        stage = 1;
                    }
                }
                case 1 -> {
                    if (meInput.isActive()) startFromMe();
                }
                case 2 -> {
                    if (!chart.getRecipeThreadTasks()
                        .isEmpty()) verifyThreadBatch();
                }
                case 3 -> {
                    if (activeScreenshotCaptured) finishRunningBatch();
                }
                case 4 -> {
                    if (chart.getRecipeThreadTasks()
                        .isEmpty()) {
                        require(chart.recipesDone == (long) THREADS * PARALLELS, "All 8192 parallels reach completion");
                        require(
                            WirelessNetworkManager.getUserEU(owner)
                                .equals(BigInteger.ONE),
                            "Completing all threads and ejecting their outputs never returns EU");
                        require(
                            itemOutput.getStackInSlot(0) != null && fluidOutput.getFluid() != null,
                            "Both item and fluid products reach physical output hatches");
                        require(chart.getUpdateData() == 0, "The server clears the star tier after the last thread");
                        require(centerIsAir(player.worldObj), "The structure center remains untouched after stopping");
                        screenshotReady = true;
                    }
                }
                default -> throw new AssertionError(stage);
            }
            if (stage == 4) {
                if (ticks - completionStart > 400) {
                    throw new AssertionError("Timed out ejecting outputs. " + completionState());
                }
            } else if (ticks > 300) throw new AssertionError("Timed out in verification stage " + stage);
        } catch (Throwable error) {
            failure = error;
        }
    }

    private void prepare(EntityPlayerMP player) {
        if (cofhLoginListener != null) FMLCommonHandler.instance()
            .bus()
            .register(cofhLoginListener);
        World world = player.worldObj;
        var shape = MultiblockStructureLoader.load("arcanic_astrograph");
        int[] anchor = null;
        List<int[]> hatchPositions = new ArrayList<>();
        for (int y = 0; y < shape.length; y++) {
            for (int z = 0; z < shape[y].length; z++) {
                String row = shape[y][z];
                for (int x = 0; x < row.length(); x++) {
                    switch (row.charAt(x)) {
                        case '~' -> anchor = new int[] { x, y, z };
                        case 'B' -> hatchPositions.add(new int[] { x, y, z });
                        default -> {}
                    }
                }
            }
        }
        require(
            shape.length == 33 && shape[0].length == 33
                && shape[0][0].length() == 33
                && anchor != null
                && anchor[0] == 16
                && anchor[1] == 16
                && anchor[2] == 0
                && hatchPositions.size() == 36,
            "The GTL pattern preserves its 33-block cube, anchor and 36 hatch positions");
        int[] offset = anchor;
        hatchPositions.sort(
            Comparator.comparingInt(
                pos -> Math.abs(pos[0] - offset[0]) + Math.abs(pos[1] - offset[1]) + Math.abs(pos[2] - offset[2])));
        int radiusX = (shape[0][0].length() + 15) / 16;
        int radiusZ = (shape[0].length + 15) / 16;
        for (int chunkX = -radiusX; chunkX <= radiusX; chunkX++) {
            for (int chunkZ = -radiusZ; chunkZ <= radiusZ; chunkZ++) world.getChunkFromChunkCoords(chunkX, chunkZ);
        }
        player.capabilities.allowFlying = true;
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.playerNetServerHandler.setPlayerLocation(X + 25.5, Y + 13, Z - 20.5, 34, 18);
        world.setWorldTime(6_000);

        chartTile = place(world, new int[] { X, Y, Z }, GTNRItemList.ArcaneStarChart.get(1));
        chartTile.setOwnerName(player.getCommandSenderName());
        chartTile.setOwnerUuid(owner);
        chartTile.disableWorking();
        chart = (ArcaneStarChartController) chartTile.getMetaTileEntity();
        chart.construct(new ItemStack(Items.stick), false);
        chart.fixAllIssues();
        require(centerIsAir(world), "The constructed structure has an empty center");

        hydrogenInput = (MTEHatchInput) place(
            world,
            hatchPosition(hatchPositions.get(0), offset),
            ItemList.Hatch_Input_UEV.get(1)).getMetaTileEntity();
        heliumInput = (MTEHatchInput) place(
            world,
            hatchPosition(hatchPositions.get(1), offset),
            ItemList.Hatch_Input_UEV.get(1)).getMetaTileEntity();
        fluidOutput = (MTEHatchOutput) place(
            world,
            hatchPosition(hatchPositions.get(2), offset),
            ItemList.Hatch_Output_UEV.get(1)).getMetaTileEntity();
        itemOutput = place(world, hatchPosition(hatchPositions.get(3), offset), ItemList.Hatch_Output_Bus_UV.get(1));
        itemInput = place(world, hatchPosition(hatchPositions.get(4), offset), ItemList.Hatch_Input_Bus_UV.get(1));
    }

    private void verifyFuelGate() {
        require(
            chart.checkStructure(true, chartTile),
            "The imported GTL multiblock forms in-world with its input and output hatches");
        require(
            chart.getTotalRecipeThreads() == THREADS && chart.getMaxParallelRecipes() == PARALLELS,
            "The formed controller has eight built-in threads and 1024 parallels per thread");
        var eyeMap = TecTechRecipeMaps.eyeOfHarmonyRecipes;
        require(
            AssemblyLineUtils.findALRecipeByOutput(GTNRItemList.ArcaneStarChart.get(1))
                .stream()
                .anyMatch(assembly -> assembly.mEUt == TierEU.RECIPE_UEV),
            "The controller has a registered UEV assembly-line recipe");
        require(
            chart.getRecipeMap() == eyeMap && chart.getAvailableRecipeMaps()
                .size() == 1,
            "The chart exposes the original Eye of Harmony recipe map");
        var entry = eyeMap.getAllRecipes()
            .stream()
            .filter(candidate -> candidate.mSpecialItems instanceof EyeOfHarmonyRecipe)
            .min(Comparator.comparingInt(candidate -> candidate.mDuration))
            .orElseThrow();
        selector = GTUtility.copyAmount(1, entry.mInputs[0]);
        recipe = TecTech.eyeOfHarmonyRecipeStorage.recipeLookUp(selector);
        require(recipe == entry.mSpecialItems, "Runtime and NEI select the same original Eye recipe");
        var alternateEntry = eyeMap.getAllRecipes()
            .stream()
            .filter(
                candidate -> candidate.mSpecialItems instanceof EyeOfHarmonyRecipe
                    && candidate.mDuration > entry.mDuration)
            .min(Comparator.comparingInt(candidate -> candidate.mDuration))
            .orElseThrow();
        alternateSelector = GTUtility.copyAmount(1, alternateEntry.mInputs[0]);
        alternateRecipe = TecTech.eyeOfHarmonyRecipeStorage.recipeLookUp(alternateSelector);
        require(
            alternateRecipe == alternateEntry.mSpecialItems,
            "The second dimension selects a distinct original Eye recipe");

        SpaceProjectManager.checkOrCreateTeam(owner);
        var baseline = snapshot();
        var unitCost = startupCost(recipe, 1);
        setBalance(startupCost(recipe, 2));
        setFuelReserves(recipe.getHydrogenRequirement() - 127, recipe.getHeliumRequirement() - 191);
        hydrogenInput.setFillableStack(Materials.Hydrogen.getGas(500));
        heliumInput.setFillableStack(Materials.Helium.getGas(500));
        chartTile.setInventorySlotContents(chart.getControllerSlotIndex(), new ItemStack(Items.stick));
        require(
            !chart.checkProcessing()
                .wasSuccessful(),
            "An invalid selector cannot start a recipe");
        require(
            tankAmount(hydrogenInput) == 500 && tankAmount(heliumInput) == 500
                && WirelessNetworkManager.getUserEU(owner)
                    .equals(startupCost(recipe, 2)),
            "An invalid selector withdraws neither gas nor EU");

        chartTile.setInventorySlotContents(chart.getControllerSlotIndex(), selector.copy());
        setFuelReserves(recipe.getHydrogenRequirement() - 127, 0);
        heliumInput.setFillableStack(null);
        require(
            !chart.checkProcessing()
                .wasSuccessful(),
            "Hydrogen alone cannot start a recipe");
        require(
            tankAmount(hydrogenInput) == 500 && snapshot().getLong(HYDROGEN) == recipe.getHydrogenRequirement() - 127
                && WirelessNetworkManager.getUserEU(owner)
                    .equals(startupCost(recipe, 2)),
            "A missing gas leaves the other gas and account untouched");

        setFuelReserves(recipe.getHydrogenRequirement() - 127, recipe.getHeliumRequirement() - 191);
        heliumInput.setFillableStack(Materials.Helium.getGas(500));
        setBalance(BigInteger.ZERO);
        require(
            !chart.checkProcessing()
                .wasSuccessful(),
            "A recipe without startup EU cannot start");
        require(
            tankAmount(hydrogenInput) == 500 && tankAmount(heliumInput) == 500
                && snapshot().getLong(HYDROGEN) == recipe.getHydrogenRequirement() - 127
                && snapshot().getLong(HELIUM) == recipe.getHeliumRequirement() - 191,
            "An unfunded thread leaves both gases exactly where they were");
        require(
            chart.getRecipeThreadTasks()
                .isEmpty(),
            "Blocked launches record no tasks");

        setBalance(startupCost(recipe, 5));
        setFuelReserves(recipe.getHydrogenRequirement() * 3 - 127, recipe.getHeliumRequirement() * 3 - 191);
        require(
            chart.checkProcessing()
                .wasSuccessful()
                && chart.getRecipeThreadTasks()
                    .get(0)
                    .getParallels() == 3,
            "Fuel for three parallels launches three even when startup EU can fund five");
        require(
            tankAmount(hydrogenInput) == 373 && tankAmount(heliumInput) == 309
                && snapshot().getLong(HYDROGEN) == 0
                && snapshot().getLong(HELIUM) == 0
                && WirelessNetworkManager.getUserEU(owner)
                    .equals(startupCost(recipe, 2)),
            "A fuel-limited thread withdraws only the exact shortage and pays for three parallels");

        chart.loadNBTData(baseline);
        setBalance(unitCost);
        setFuelReserves(recipe.getHydrogenRequirement() * 3, recipe.getHeliumRequirement() * 3);
        require(
            chart.checkProcessing()
                .wasSuccessful()
                && chart.getRecipeThreadTasks()
                    .get(0)
                    .getParallels() == 1,
            "Startup EU availability limits this thread to one parallel");
        require(
            tankAmount(hydrogenInput) == 373 && tankAmount(heliumInput) == 309
                && snapshot().getLong(HYDROGEN) == recipe.getHydrogenRequirement() * 2
                && snapshot().getLong(HELIUM) == recipe.getHeliumRequirement() * 2
                && WirelessNetworkManager.getUserEU(owner)
                    .signum() == 0,
            "A power-limited thread consumes its own startup quantity and leaves excess gas in place");

        verifyPerfectOverclock(baseline);
        chart.loadNBTData(baseline);
        itemInput.setInventorySlotContents(0, alternateSelector.copy());
    }

    private void verifyPerfectOverclock(NBTTagCompound baseline) {
        chart.loadNBTData(baseline);
        var circuit = GTUtility.copyAmount(1, GTUtility.getIntegratedCircuit(2));
        itemInput.setInventorySlotContents(0, circuit.copy());
        long hydrogen = recipe.getHydrogenRequirement() - 127;
        long helium = recipe.getHeliumRequirement() - 191;
        setFuelReserves(hydrogen, helium);
        hydrogenInput.setFillableStack(Materials.Hydrogen.getGas(500));
        heliumInput.setFillableStack(Materials.Helium.getGas(500));

        var doubleOverclockCost = startupCost(recipe, 1).multiply(BigInteger.valueOf(16));
        var nearlyFunded = doubleOverclockCost.subtract(BigInteger.ONE);
        setBalance(nearlyFunded);
        require(
            !chart.checkProcessing()
                .wasSuccessful() && chart.getRecipeThreadTasks()
                    .isEmpty()
                && tankAmount(hydrogenInput) == 500
                && tankAmount(heliumInput) == 500
                && snapshot().getLong(HYDROGEN) == hydrogen
                && snapshot().getLong(HELIUM) == helium
                && WirelessNetworkManager.getUserEU(owner)
                    .equals(nearlyFunded),
            "One EU below circuit 2's startup cost leaves both gases and the balance untouched");

        setBalance(doubleOverclockCost.add(BigInteger.ONE));
        require(
            chart.checkProcessing()
                .wasSuccessful(),
            "A funded circuit 2 starts a recipe");
        var task = chart.getRecipeThreadTasks()
            .get(0);
        require(
            task.getParallels() == 1 && task.getEUt() == 0
                && task.getDuration() == Math.max(1, recipe.getRecipeTimeInTicks() / 16)
                && WirelessNetworkManager.getUserEU(owner)
                    .equals(BigInteger.ONE),
            "Circuit 2 divides duration by 16 and charges exactly 16 times the original startup EU");
        require(
            GTUtility.areStacksEqual(itemInput.getStackInSlot(0), circuit) && tankAmount(hydrogenInput) == 373
                && tankAmount(heliumInput) == 309
                && snapshot().getLong(HYDROGEN) == 0
                && snapshot().getLong(HELIUM) == 0,
            "Perfect overclock preserves the circuit and uses the original per-recipe gas amounts");
        verifyOutputs(task, recipe);

        chart.loadNBTData(baseline);
        var maxCircuit = GTUtility.copyAmount(1, GTUtility.getIntegratedCircuit(24));
        itemInput.setInventorySlotContents(0, maxCircuit.copy());
        setFuelReserves(recipe.getHydrogenRequirement(), recipe.getHeliumRequirement());
        var maxCost = startupCost(recipe, 1).shiftLeft(48);
        require(maxCost.compareTo(BigInteger.valueOf(Long.MAX_VALUE)) > 0, "Maximum startup cost exceeds a long");
        setBalance(maxCost.add(BigInteger.ONE));
        require(
            chart.checkProcessing()
                .wasSuccessful(),
            "A funded circuit 24 starts a recipe");
        require(
            chart.getRecipeThreadTasks()
                .get(0)
                .getDuration() == 1 && WirelessNetworkManager.getUserEU(owner)
                    .equals(BigInteger.ONE)
                && GTUtility.areStacksEqual(itemInput.getStackInSlot(0), maxCircuit),
            "Circuit 24 bottoms out at one tick and debits the full arbitrary-precision startup cost");
    }

    private void prepareMeInput(World world) throws Exception {
        var hydrogenTile = hydrogenInput.getBaseMetaTileEntity();
        var heliumTile = heliumInput.getBaseMetaTileEntity();
        int[] position = { hydrogenTile.getXCoord(), hydrogenTile.getYCoord(), hydrogenTile.getZCoord() };
        var casing = Casings.HighPowerCasing;
        world.setBlock(
            heliumTile.getXCoord(),
            heliumTile.getYCoord(),
            heliumTile.getZCoord(),
            casing.getBlock(),
            casing.getBlockMeta(),
            3);
        meInput = (MTEHatchInputME) place(world, position, ItemList.Hatch_Input_ME.get(1)).getMetaTileEntity();

        mePower = new TileEnergyCell();
        mePower.setWorldObj(world);
        mePower.xCoord = X + 40;
        var drive = new TileDrive();
        drive.setWorldObj(world);
        drive.xCoord = X + 41;
        drive.setInventorySlotContents(0, new ItemStack(ItemAndBlockHolder.SINGULARITY_CELL));
        drive.setInventorySlotContents(1, new ItemStack(ItemAndBlockHolder.SINGULARITY_CELL));
        var powerProxy = mePower.getProxy();
        var driveProxy = drive.getProxy();
        var hatchProxy = meInput.getProxy();
        powerProxy.onReady();
        driveProxy.onReady();
        hatchProxy.onReady();
        AEApi.instance()
            .createGridConnection(hatchProxy.getNode(), powerProxy.getNode());
        AEApi.instance()
            .createGridConnection(driveProxy.getNode(), powerProxy.getNode());
        require(mePower.injectAEPower(16_000, Actionable.MODULATE) == 0, "A normal ME energy cell supplies idle power");
        meInput.getBaseMetaTileEntity()
            .enableWorking();
        meInput.setSlotConfig(0, Materials.Hydrogen.getGas(1));
        meInput.setSlotConfig(1, Materials.Helium.getGas(1));
        require(chart.checkStructure(true, chartTile), "The chart forms with one ordinary ME fluid input hatch");
    }

    private void startFromMe() throws Exception {
        meFuel = meInput.getProxy()
            .getStorage()
            .getFluidInventory();
        long hydrogen = (recipe.getHydrogenRequirement() + alternateRecipe.getHydrogenRequirement()) * PARALLELS
            * (THREADS / 2);
        long helium = (recipe.getHeliumRequirement() + alternateRecipe.getHeliumRequirement()) * PARALLELS
            * (THREADS / 2);
        injectFuel(Materials.Hydrogen.getGas(1), hydrogen + 127);
        injectFuel(Materials.Helium.getGas(1), helium + 191);
        expectedBalance = startupCost(recipe, PARALLELS).add(startupCost(alternateRecipe, PARALLELS))
            .multiply(BigInteger.valueOf(THREADS / 2))
            .add(BigInteger.ONE);
        setBalance(expectedBalance);
        aePowerBeforeLaunch = mePower.getAECurrentPower();
        stage = 2;
        chartTile.enableWorking();
    }

    private void verifyThreadBatch() {
        List<RecipeThreadTask> tasks = chart.getRecipeThreadTasks();
        require(tasks.size() == THREADS, "One ME hatch starts all eight threads in the same scheduling pass");
        require(
            aePowerBeforeLaunch - mePower.getAECurrentPower() < 1_000,
            "Ordinary ME power stays within idle usage for trillion-liter gas transfers");
        for (int slot = 0; slot < THREADS; slot++) {
            var selected = slot % 2 == 0 ? recipe : alternateRecipe;
            var task = tasks.get(slot);
            require(
                task.getThread() == slot && task.getParallels() == PARALLELS
                    && task.getDuration() == selected.getRecipeTimeInTicks()
                    && task.getEUt() == 0,
                "Thread " + (slot + 1) + " launches 1024 parallels of its selected Eye recipe without running EU");
            expectedBalance = expectedBalance.subtract(startupCost(selected, PARALLELS));
            if (slot < 2) verifyOutputs(task, selected);
        }
        require(
            WirelessNetworkManager.getUserEU(owner)
                .equals(expectedBalance) && storedFuel(Materials.Hydrogen.getGas(1)) == 127
                && storedFuel(Materials.Helium.getGas(1)) == 191
                && snapshot().getLong(HYDROGEN) == 0
                && snapshot().getLong(HELIUM) == 0,
            "Eight independently scheduled threads withdraw only their exact total ME fuel and startup EU");
        require(
            GTUtility.areStacksEqual(chartTile.getStackInSlot(chart.getControllerSlotIndex()), selector)
                && GTUtility.areStacksEqual(itemInput.getStackInSlot(0), alternateSelector),
            "Launching preserves both dimension selectors");

        require(chart.getRunningRecipeThreads() == THREADS, "All eight native threads run concurrently");
        expectedStarTier = chart.getUpdateData();
        require(expectedStarTier > 0, "The server publishes a star tier during active processing");
        long hydrogen = recipe.getHydrogenRequirement() * PARALLELS;
        long helium = recipe.getHeliumRequirement() * PARALLELS;
        injectFuel(Materials.Hydrogen.getGas(1), hydrogen);
        injectFuel(Materials.Helium.getGas(1), helium);
        setBalance(startupCost(recipe, PARALLELS).add(BigInteger.ONE));
        var state = snapshot();
        require(
            !chart.checkProcessing()
                .wasSuccessful() && snapshot().equals(state)
                && storedFuel(Materials.Hydrogen.getGas(1)) == hydrogen + 127
                && storedFuel(Materials.Helium.getGas(1)) == helium + 191
                && WirelessNetworkManager.getUserEU(owner)
                    .equals(startupCost(recipe, PARALLELS).add(BigInteger.ONE)),
            "Fully occupied threads leave newly supplied fuel and EU untouched");
        setBalance(BigInteger.ONE);
        chart.loadNBTData(state);
        require(
            snapshot().getTag(TASKS)
                .equals(state.getTag(TASKS)),
            "Eight full threads preserve progress and exact outputs through NBT");
        require(centerIsAir(chartTile.getWorld()), "The active server leaves the center block and tile untouched");
        activeScreenshotReady = true;
        stage = 3;
    }

    private void finishRunningBatch() {
        var state = snapshot();
        NBTTagList savedTasks = state.getTagList(TASKS, 10);
        for (int i = 0; i < savedTasks.tagCount(); i++) {
            var saved = savedTasks.getCompoundTagAt(i);
            saved.setInteger("progress", saved.getInteger("duration") - 1);
        }
        // Skip the recipe's elapsed ticks while exercising the ordinary final tick and ejection path.
        chart.loadNBTData(state);
        chart.setVoidingMode(VoidingMode.VOID_ALL);
        completionStart = ticks;
        stage = 4;
    }

    private static boolean centerIsAir(World world) {
        return world.getBlock(X, Y, CENTER_Z) == Blocks.air && world.getTileEntity(X, Y, CENTER_Z) == null;
    }

    private String completionState() {
        var status = new StringBuilder(
            "Formed " + chart.mMachine
                + ", allowed "
                + chartTile.isAllowedToWork()
                + ", voiding "
                + chart.getVoidingMode()
                + ", completed parallels "
                + chart.recipesDone);
        for (var task : chart.getRecipeThreadTasks()) {
            var ledger = task.getOutputs()
                .save();
            var items = ledger.getTagList("items", 10);
            var fluids = ledger.getTagList("fluids", 10);
            String itemAmount = items.tagCount() == 0 ? "0"
                : items.getCompoundTagAt(0)
                    .getString("amount");
            String fluidAmount = fluids.tagCount() == 0 ? "0"
                : fluids.getCompoundTagAt(0)
                    .getString("bigAmount");
            status.append(" | thread ")
                .append(task.getThread())
                .append(" progress ")
                .append(task.getProgress())
                .append('/')
                .append(task.getDuration())
                .append(", first item ")
                .append(itemAmount)
                .append(", first fluid ")
                .append(fluidAmount);
        }
        return status.toString();
    }

    private void injectFuel(FluidStack fuel, long amount) {
        require(
            meFuel.injectItems(
                AEFluidStack.create(fuel)
                    .setStackSize(amount),
                Actionable.MODULATE,
                meAction) == null,
            "The real ME fluid drive accepts " + amount + " L of " + fuel.getLocalizedName());
    }

    private long storedFuel(FluidStack fuel) {
        var stored = meFuel.extractItems(
            AEFluidStack.create(fuel)
                .setStackSize(Long.MAX_VALUE),
            Actionable.SIMULATE,
            meAction);
        return stored == null ? 0 : stored.getStackSize();
    }

    private void setFuelReserves(long hydrogen, long helium) {
        var state = snapshot();
        state.setLong(HYDROGEN, hydrogen);
        state.setLong(HELIUM, helium);
        chart.loadNBTData(state);
    }

    private void setBalance(BigInteger balance) {
        require(
            WirelessNetworkManager
                .addEUToGlobalEnergyMap(owner, balance.subtract(WirelessNetworkManager.getUserEU(owner))),
            "The test account accepts the specified balance");
    }

    private static BigInteger startupCost(EyeOfHarmonyRecipe selected, int parallels) {
        return BigInteger.valueOf(selected.getEUStartCost())
            .multiply(BigInteger.valueOf(parallels));
    }

    private void verifyOutputs(RecipeThreadTask task, EyeOfHarmonyRecipe selected) {
        var parallels = BigInteger.valueOf(task.getParallels());
        var outputTag = task.getOutputs()
            .save();
        var items = outputTag.getTagList("items", 10);
        var expectedItems = selected.getOutputItems()
            .stream()
            .filter(item -> item.getStackSize() > 0)
            .toList();
        require(items.tagCount() == expectedItems.size(), "Successful output includes every original item line");
        for (int i = 0; i < items.tagCount(); i++) {
            var actual = items.getCompoundTagAt(i);
            var expected = expectedItems.get(i);
            if (!(GTUtility.areStacksEqual(GTUtility.loadItem(actual, "stack"), expected.itemStack)
                && BigInteger.valueOf(expected.getStackSize())
                    .multiply(parallels)
                    .equals(new BigInteger(actual.getString("amount")))))
                throw new AssertionError("Wrong item yield");
        }
        var fluids = outputTag.getTagList("fluids", 10);
        var expectedFluids = selected.getOutputFluids()
            .stream()
            .filter(fluid -> fluid.amount > 0)
            .toList();
        require(fluids.tagCount() == expectedFluids.size(), "Successful output includes every original fluid line");
        for (int i = 0; i < fluids.tagCount(); i++) {
            var actual = fluids.getCompoundTagAt(i);
            var expected = expectedFluids.get(i);
            if (!(expected.fluidStack.isFluidEqual(FluidStack.loadFluidStackFromNBT(actual))
                && BigInteger.valueOf(expected.amount)
                    .multiply(parallels)
                    .equals(new BigInteger(actual.getString("bigAmount")))))
                throw new AssertionError("Wrong fluid yield");
        }
        report.append("All Eye item and fluid amounts are preserved at parallel count ")
            .append(parallels)
            .append('\n');
    }

    private NBTTagCompound snapshot() {
        var state = new NBTTagCompound();
        chart.saveNBTData(state);
        return state;
    }

    private int[] hatchPosition(int[] position, int[] anchor) {
        int[] world = new int[3];
        chart.getExtendedFacing()
            .getWorldOffset(
                new int[] { position[0] - anchor[0], position[1] - anchor[1], position[2] - anchor[2] },
                world);
        world[0] += X;
        world[1] += Y;
        world[2] += Z;
        return world;
    }

    private static BaseMetaTileEntity place(World world, int[] pos, ItemStack stack) {
        world.setBlockToAir(pos[0], pos[1], pos[2]);
        world.setBlock(pos[0], pos[1], pos[2], GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(pos[0], pos[1], pos[2]);
        tile.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        tile.setFrontFacing(ForgeDirection.NORTH);
        return tile;
    }

    private static int tankAmount(MTEHatchInput hatch) {
        var fluid = hatch.getFluid();
        return fluid == null ? 0 : fluid.amount;
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        var mc = Minecraft.getMinecraft();
        if (mc.theWorld != null) mc.gameSettings.hideGUI = true;
        if (failure != null) {
            finish(failure);
        } else if (!launched && mc.theWorld == null && mc.currentScreen != null && ++menuTicks > 60) {
            launched = true;
            try {
                if (Loader.isModLoaded("CoFHCore")) {
                    // CoFH rebuilds its shared ore dictionary during login while the integrated client is reading it.
                    cofhLoginListener = Class.forName("cofh.core.util.FMLEventHandler")
                        .getField("instance")
                        .get(null);
                    FMLCommonHandler.instance()
                        .bus()
                        .unregister(cofhLoginListener);
                }
                mc.launchIntegratedServer(
                    "arcane-star-chart-" + System.currentTimeMillis(),
                    "Arcane Star Chart QA",
                    new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            } catch (ReflectiveOperationException error) {
                finish(error);
            }
        }
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        boolean captureActive = activeScreenshotReady && !activeScreenshotCaptured;
        if (!captureActive && !screenshotReady) return;
        try {
            if (++waitingForRenderFrames > 360) {
                throw new AssertionError(
                    "The chart's " + (captureActive ? "active" : "inactive") + " render state did not synchronize");
            }
            var mc = Minecraft.getMinecraft();
            if (mc.theWorld == null || mc.currentScreen != null) return;
            if (!(mc.theWorld.getTileEntity(X, Y, Z) instanceof BaseMetaTileEntity tile)
                || !(tile.getMetaTileEntity() instanceof ArcaneStarChartController controller)) return;
            if (clientStarTier == null) {
                clientStarTier = ArcaneStarChartController.class.getDeclaredField("clientStarTier");
                clientStarRenderer = ArcaneStarChartController.class.getDeclaredField("starRenderer");
                clientStarTier.setAccessible(true);
                clientStarRenderer.setAccessible(true);
            }
            byte tier = clientStarTier.getByte(controller);
            boolean rendererCreated = clientStarRenderer.get(controller) != null;
            if (tier != (captureActive ? expectedStarTier : 0) || rendererCreated != captureActive) {
                renderFrames = 0;
                return;
            }
            if (++renderFrames < 30) return;
            require(centerIsAir(mc.theWorld), "The client render leaves the center block and tile untouched");
            String screenshot = captureActive ? ACTIVE_SCREENSHOT : INACTIVE_SCREENSHOT;
            ScreenShotHelper
                .saveScreenshot(new File("."), screenshot, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            require(
                Files.isRegularFile(Path.of("screenshots", screenshot)),
                "Captured the structure with confirmed " + (captureActive ? "active" : "inactive")
                    + " client renderer state");
            if (captureActive) {
                renderFrames = 0;
                waitingForRenderFrames = 0;
                activeScreenshotCaptured = true;
                return;
            }
            require(
                RecipeCatalysts.containsCatalyst(
                    TecTechRecipeMaps.eyeOfHarmonyRecipes.unlocalizedName,
                    GTNRItemList.ArcaneStarChart.get(1)),
                "NEI lists the chart on the original Eye of Harmony page");
            finish(null);
        } catch (Throwable error) {
            finish(error);
        }
    }

    private void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        report.append(message)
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
