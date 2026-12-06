package com.xyp.gtneverreset.qa;

import java.io.File;
import java.lang.reflect.Field;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidStack;

import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.widget.ScrollWidget;
import com.cleanroommc.modularui.widget.WidgetTree;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.glodblock.github.loader.ItemAndBlockHolder;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadTask;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartController;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartMilestones;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartMilestones.Ability;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartMilestones.Milestone;
import com.xyp.gtneverreset.common.machine.multiblock.ArcaneStarChartMilestones.Upgrade;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.enums.ModsItemlist;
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
import gregtech.api.metatileentity.implementations.MTEHatchInputDebug;
import gregtech.api.metatileentity.implementations.MTEHatchOutput;
import gregtech.api.util.AssemblyLineUtils;
import gregtech.api.util.GTUtility;
import gregtech.api.util.shutdown.ShutDownReasonRegistry;
import gregtech.common.misc.WirelessNetworkManager;
import gregtech.common.misc.spaceprojects.SpaceProjectManager;
import gregtech.common.tileentities.machines.MTEHatchInputME;
import gtneioreplugin.plugin.block.BlockDimensionDisplay;
import tectech.TecTech;
import tectech.recipe.EyeOfHarmonyRecipe;
import tectech.recipe.TecTechRecipeMaps;
import tectech.thing.CustomItemList;
import tectech.thing.casing.TTCasingsContainer;

@Mod(modid = "arcanestarchartqa", name = "Arcane Star Chart QA", version = "1", dependencies = "after:gtneverreset")
public final class ArcaneStarChartChecks {

    private static final int X = 0, Y = 95, Z = 0;
    private static final int CENTER_Z = Z + 16;
    private static final int PARALLELS = 1024, THREADS = 8;
    private static final int EXTENDED_PARALLELS = 16_384;
    private static final String HYDROGEN = "arcaneHydrogen", HELIUM = "arcaneHelium", TASKS = "gtnrRecipeThreads";
    private static final String MILESTONES = "arcaneMilestones";
    private static final String TREE_ACTIVATED = "treeActivated";
    private static final String ACTIVE_SCREENSHOT = "arcane-star-chart-active.png";
    private static final String INACTIVE_SCREENSHOT = "arcane-star-chart-inactive.png";
    private static final String MILESTONE_SCREENSHOT = "arcane-star-chart-milestones.png";
    private static final String MILESTONE_DETAIL_SCREENSHOT = "arcane-star-chart-milestone-detail.png";
    private static final String UPGRADES_SCREENSHOT = "arcane-star-chart-upgrades.png";
    private static final String LOWER_UPGRADES_SCREENSHOT = "arcane-star-chart-upgrades-lower.png";
    private static final String UPGRADE_START_SCREENSHOT = "arcane-star-chart-upgrade-start.png";
    private static final String UPGRADE_DETAIL_SCREENSHOT = "arcane-star-chart-upgrade-detail.png";
    private static final String ABILITY_DETAIL_SCREENSHOT = "arcane-star-chart-ability-detail.png";
    private static final String ENRICHMENT_DETAIL_SCREENSHOT = "arcane-star-chart-enrichment-detail.png";
    private static final String DIMENSION_TREE_SCREENSHOT = "arcane-star-chart-recipe-dimensions.png";
    private static final String DIMENSION_BOTTOM_SCREENSHOT = "arcane-star-chart-recipe-dimensions-lower.png";

    private final StringBuilder report = new StringBuilder();
    private final UUID owner = UUID.randomUUID();
    private final BaseActionSource meAction = new BaseActionSource();
    private final Map<Character, List<int[]>> fieldPositions = new HashMap<>();
    private ArcaneStarChartController chart;
    private BaseMetaTileEntity chartTile, itemInput, itemOutput;
    private MTEHatchInput hydrogenInput, heliumInput;
    private MTEHatchInputME meInput;
    private IMEMonitor<IAEFluidStack> meFuel;
    private TileEnergyCell mePower;
    private MTEHatchOutput fluidOutput;
    private ItemStack selector, alternateSelector;
    private EyeOfHarmonyRecipe recipe, alternateRecipe;
    private BigInteger expectedBalance, batchStartupCost;
    private double aePowerBeforeLaunch;
    private int ticks, stage, completionStart, menuTicks, renderFrames, waitingForRenderFrames;
    private byte expectedStarTier;
    private Field clientStarTier, clientStarRenderer;
    private boolean launched, finished;
    private boolean milestoneGuiOpened;
    private NBTTagCompound freshMilestoneState, matureMilestoneState;
    private MilestoneGuiStage milestoneGuiStage = MilestoneGuiStage.OPEN_OVERVIEW;
    private volatile MilestoneRootScenario milestoneRootScenario = MilestoneRootScenario.IDLE;
    private int milestoneFrames, milestonePanelFrames, pointsBeforeGuiPurchase, pointsBeforeAbilityPurchase;
    private volatile boolean milestoneGuiRequested, milestonePurchaseConfirmed, abilityPurchaseConfirmed;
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
        if (event.phase != TickEvent.Phase.END || failure != null || !GregTechAPI.sFullLoadFinished) return;
        var players = MinecraftServer.getServer()
            .getConfigurationManager().playerEntityList;
        if (players.isEmpty()) return;
        var player = (EntityPlayerMP) players.get(0);
        try {
            if (chart == null) {
                prepare(player);
                return;
            }
            if (screenshotReady) {
                if (milestoneGuiRequested) verifyMilestoneGuiOnServer(player);
                return;
            }
            ticks++;
            switch (stage) {
                case 0 -> {
                    if (ticks == 80) {
                        verifyNativeFields();
                        require(
                            chart.checkStructure(true, chartTile),
                            "The imported GTL multiblock forms in-world with its input and output hatches");
                    } else if (ticks == 82) {
                        verifyStarterMilestones(player);
                    } else if (ticks == 84) {
                        require(
                            chart.hasMilestoneFormationReward() && chart.getMilestonePoints() == 0,
                            "After reload another formed tick does not grant the spent formation points again");
                        verifyFuelGate(player);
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
                    var tasks = chart.getRecipeThreadTasks();
                    if (tasks.stream()
                        .allMatch(RecipeThreadTask::isFinished)) {
                        require(
                            tasks.size() == THREADS && chart.recipesDone == 0
                                && chart.getMilestoneProgress(Milestone.DIMENSIONS)
                                    .signum() == 0,
                            "Finished threads with blocked outputs do not award dimension or parallel progress");
                        chart.loadNBTData(snapshot());
                        require(
                            chart.getMilestoneProgress(Milestone.DIMENSIONS)
                                .signum() == 0 && chart.getMilestoneProgress(Milestone.ENERGY)
                                    .equals(batchStartupCost),
                            "Reloading blocked output preserves paid EU without surveying undelivered dimensions");
                        chart.setVoidingMode(VoidingMode.VOID_ALL);
                        stage = 5;
                    }
                }
                case 5 -> {
                    if (chart.getRecipeThreadTasks()
                        .isEmpty()) {
                        require(chart.recipesDone == (long) THREADS * PARALLELS, "All 8192 parallels reach completion");
                        require(
                            chart.getMilestoneProgress(Milestone.PARALLELS)
                                .equals(BigInteger.valueOf((long) THREADS * PARALLELS))
                                && chart.getMilestoneProgress(Milestone.DIMENSIONS)
                                    .equals(BigInteger.TWO)
                                && chart.getMilestoneProgress(Milestone.ENERGY)
                                    .equals(batchStartupCost),
                            "Eight completed threads award 8192 parallels and exactly two distinct delivered dimensions");
                        chart.loadNBTData(snapshot());
                        require(
                            chart.getMilestoneProgress(Milestone.DIMENSIONS)
                                .equals(BigInteger.TWO),
                            "Delivered dimensions persist without duplication when the completed controller reloads");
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
            if (stage == 4 || stage == 5) {
                if (ticks - completionStart > 400) {
                    throw new AssertionError("Timed out ejecting outputs. " + completionState());
                }
            } else if (ticks > 300) throw new AssertionError("Timed out in verification stage " + stage);
        } catch (Throwable error) {
            failure = error;
        }
    }

    private void verifyMilestoneGuiOnServer(EntityPlayerMP player) {
        if (!milestoneGuiOpened) {
            player.playerNetServerHandler.setPlayerLocation(X + 0.5, Y + 0.5, Z - 2.5, 0, 0);
            chartTile.setOwnerUuid(player.getUniqueID());
            pointsBeforeGuiPurchase = chart.getMilestonePoints();
            require(chart.onRightclick(chartTile, player), "The real Arcane Star Chart GUI opens");
            milestoneGuiOpened = true;
        } else if (milestoneRootScenario == MilestoneRootScenario.REQUESTED) {
            matureMilestoneState = snapshot();
            chart.loadNBTData(freshMilestoneState);
            require(
                chart.canActivateMilestoneTree() && !chart.isMilestoneTreeActivated()
                    && chart.getMilestonePoints() == 2,
                "The GUI opens the initial node with a formed controller and no purchased ranks");
            milestoneRootScenario = MilestoneRootScenario.AVAILABLE;
        } else if (milestoneRootScenario == MilestoneRootScenario.AVAILABLE && chart.isMilestoneTreeActivated()) {
            require(
                !chart.canActivateMilestoneTree() && chart.getMilestonePoints() == 2,
                "The GUI activates the initial node on the server without spending points");
            chart.loadNBTData(matureMilestoneState);
            require(
                chart.canPurchaseMilestoneUpgrade(Upgrade.SPEED, 1)
                    && !chart.canPurchaseMilestoneUpgrade(Upgrade.SPEED, 2)
                    && !chart.purchaseMilestoneUpgrade(player, Upgrade.SPEED, 2)
                    && chart.getMilestonePoints() == pointsBeforeGuiPurchase,
                "Even with enough points and completed prerequisites, a future rank cannot be purchased out of order");
            milestoneRootScenario = MilestoneRootScenario.ACTIVATED;
        } else if (!milestonePurchaseConfirmed && chart.getMilestoneUpgradeRank(Upgrade.SPEED) == 1) {
            require(
                chart.getMilestonePoints() == pointsBeforeGuiPurchase - Upgrade.SPEED.cost(0),
                "Milestone UI purchase spends the correct points on the server");
            require(
                chart.canPurchaseMilestoneUpgrade(Upgrade.SPEED, 2)
                    && !chart.canPurchaseMilestoneUpgrade(Upgrade.SPEED, 1)
                    && !chart.purchaseMilestoneUpgrade(player, Upgrade.SPEED, 1)
                    && chart.getMilestoneUpgradeRank(Upgrade.SPEED) == 1
                    && chart.getMilestonePoints() == pointsBeforeGuiPurchase - Upgrade.SPEED.cost(0),
                "A repeated click on a purchased rank cannot spend extra points or buy the next rank");
            verifyPerformanceUpgrades(player);
            pointsBeforeAbilityPurchase = chart.getMilestonePoints();
            require(
                !chart.canPurchaseMilestoneAbility(Ability.SURVEY_DISTRIBUTION)
                    && !chart.purchaseMilestoneAbility(player, Ability.SURVEY_DISTRIBUTION),
                "The second survey node rejects skipping its predecessor");
            milestonePurchaseConfirmed = true;
        } else if (milestonePurchaseConfirmed && !abilityPurchaseConfirmed
            && chart.hasMilestoneAbility(Ability.SURVEY_PRIORITY)) {
                require(
                    chart.getMilestonePoints() == pointsBeforeAbilityPurchase - Ability.SURVEY_PRIORITY.cost()
                        && !chart.purchaseMilestoneAbility(player, Ability.SURVEY_PRIORITY),
                    "The GUI buys the first survey node once for its displayed point cost");
                verifyAbilityBranches(player);
                abilityPurchaseConfirmed = true;
            }
    }

    private void verifyPerformanceUpgrades(EntityPlayerMP player) {
        require(chart.purchaseMilestoneUpgrade(player, Upgrade.EFFICIENCY), "The owner buys startup EU efficiency");
        var before = snapshot();
        var upgraded = (NBTTagCompound) before.copy();
        upgraded.setLong(HYDROGEN, recipe.getHydrogenRequirement());
        upgraded.setLong(HELIUM, recipe.getHeliumRequirement());
        upgraded.setInteger("arcaneRecipeCursor", 0);
        chart.loadNBTData(upgraded);
        chartTile.disableWorking();
        chartTile.setInventorySlotContents(chart.getControllerSlotIndex(), selector.copy());
        for (int slot = 0; slot < itemInput.getSizeInventory(); slot++) {
            itemInput.setInventorySlotContents(slot, null);
        }
        itemInput.setInventorySlotContents(0, GTUtility.getIntegratedCircuit(1));
        BigInteger cost = startupCost(recipe, 1).shiftLeft(2)
            .multiply(BigInteger.valueOf(95))
            .add(BigInteger.valueOf(99))
            .divide(BigInteger.valueOf(100));
        long duration = Math.max(1, (recipe.getRecipeTimeInTicks() >> 2) * 100 / 110);
        UUID account = player.getUniqueID();
        SpaceProjectManager.checkOrCreateTeam(account);
        BigInteger originalBalance = WirelessNetworkManager.getUserEU(account);
        require(
            WirelessNetworkManager.addEUToGlobalEnergyMap(
                account,
                cost.add(BigInteger.ONE)
                    .subtract(originalBalance)),
            "The upgrade validation account accepts the discounted startup budget");
        BigInteger previousSpent = chart.getMilestoneProgress(Milestone.ENERGY);
        require(
            chart.checkProcessing()
                .wasSuccessful(),
            "An unlocked overclock starts with the discounted budget");
        var task = chart.getRecipeThreadTasks()
            .get(0);
        require(
            task.getParallels() == 1 && task.getDuration() == duration
                && WirelessNetworkManager.getUserEU(account)
                    .equals(BigInteger.ONE)
                && chart.getMilestoneProgress(Milestone.ENERGY)
                    .equals(previousSpent.add(cost)),
            "Speed and efficiency apply to actual recipe duration and paid EU after overclocking");
        chart.loadNBTData(before);
    }

    private void verifyAbilityBranches(EntityPlayerMP player) {
        UUID account = player.getUniqueID();
        var initialState = snapshot();
        var knownPrimary = (NBTTagCompound) initialState.copy();
        var surveyed = new NBTTagList();
        surveyed.appendTag(new NBTTagString(Item.itemRegistry.getNameForObject(selector.getItem())));
        knownPrimary.getCompoundTag(MILESTONES)
            .setTag("dimensions", surveyed);
        knownPrimary.setInteger("arcaneRecipeCursor", 0);
        long hydrogen = (recipe.getHydrogenRequirement() + alternateRecipe.getHydrogenRequirement()) * PARALLELS;
        long helium = (recipe.getHeliumRequirement() + alternateRecipe.getHeliumRequirement()) * PARALLELS;
        knownPrimary.setLong(HYDROGEN, hydrogen);
        knownPrimary.setLong(HELIUM, helium);
        chart.loadNBTData(knownPrimary);
        chartTile.setInventorySlotContents(chart.getControllerSlotIndex(), selector.copy());
        itemInput.setInventorySlotContents(0, alternateSelector.copy());
        setBalance(account, startupCost(recipe, PARALLELS).add(startupCost(alternateRecipe, PARALLELS)));

        require(
            chart.checkProcessing()
                .wasSuccessful(),
            "Priority scheduling launches an eligible dimension");
        require(
            startedDimension(0).equals(Item.itemRegistry.getNameForObject(alternateSelector.getItem())),
            "Survey priority selects an unsurveyed dimension ahead of the current cursor");

        require(
            chart.purchaseMilestoneAbility(player, Ability.SURVEY_DISTRIBUTION),
            "The second survey node unlocks after survey priority");
        var pendingAlternate = snapshot();
        pendingAlternate.setInteger("arcaneRecipeCursor", 1);
        chart.loadNBTData(pendingAlternate);
        require(
            chart.checkProcessing()
                .wasSuccessful(),
            "Distribution scheduling starts a second eligible dimension");
        require(
            startedDimension(1).equals(Item.itemRegistry.getNameForObject(selector.getItem())),
            "Distribution favors a different dimension over an already-running unsurveyed dimension");

        initialState.getCompoundTag(MILESTONES)
            .setTag(
                "abilities",
                snapshot().getCompoundTag(MILESTONES)
                    .getCompoundTag("abilities")
                    .copy());
        chart.loadNBTData(initialState);
        require(
            chart.hasMilestoneAbility(Ability.SURVEY_PRIORITY)
                && chart.hasMilestoneAbility(Ability.SURVEY_DISTRIBUTION),
            "Both survey nodes persist without changing the completed counts or retaining temporary recipe tasks");

        require(
            !chart.canPurchaseMilestoneAbility(Ability.HYDROGEN_RECOVERY),
            "Hydrogen recovery is locked before the required efficiency rank");
        require(
            chart.purchaseMilestoneUpgrade(player, Upgrade.EFFICIENCY, 2)
                && chart.purchaseMilestoneUpgrade(player, Upgrade.EFFICIENCY, 3),
            "Efficiency rank three opens the fuel branch");
        require(
            !chart.canPurchaseMilestoneAbility(Ability.HELIUM_RECOVERY),
            "Helium recovery cannot skip hydrogen recovery");
        chartTile.setOwnerUuid(owner);
        try {
            require(
                !chart.purchaseMilestoneAbility(player, Ability.HYDROGEN_RECOVERY),
                "A non-owner cannot purchase an eligible ability");
        } finally {
            chartTile.setOwnerUuid(account);
        }
        require(
            chart.purchaseMilestoneAbility(player, Ability.HYDROGEN_RECOVERY),
            "The owner unlocks hydrogen recovery");
        verifyFuelRecovery(account, false);
        require(
            chart.purchaseMilestoneAbility(player, Ability.HELIUM_RECOVERY),
            "The owner unlocks helium recovery after hydrogen recovery");
        verifyFuelRecovery(account, true);

        require(
            !chart.canPurchaseMilestoneAbility(Ability.FLUID_ENRICHMENT),
            "Fluid enrichment cannot skip item enrichment");
        require(
            chart.purchaseMilestoneAbility(player, Ability.ITEM_ENRICHMENT)
                && chart.purchaseMilestoneAbility(player, Ability.FLUID_ENRICHMENT),
            "The owner unlocks both output nodes from the parallel branch");
        verifyEnrichment(account);
        var purchased = snapshot();
        chart.loadNBTData(purchased);
        require(
            Arrays.stream(Ability.values())
                .allMatch(chart::hasMilestoneAbility),
            "All six purchased branch nodes survive an NBT round trip");
    }

    private String startedDimension(int thread) {
        return snapshot().getCompoundTag(MILESTONES)
            .getTagList("pending", 8)
            .getStringTagAt(thread);
    }

    private void verifyFuelRecovery(UUID account, boolean recoverHelium) {
        var baseline = snapshot();
        long baseHydrogen = recipe.getHydrogenRequirement() * 4;
        long baseHelium = recipe.getHeliumRequirement() * 4;
        long paidHydrogen = baseHydrogen - baseHydrogen / 5;
        long paidHelium = recoverHelium ? baseHelium - baseHelium / 5 : baseHelium;
        setFuelReserves(paidHydrogen + 17, paidHelium + 19);
        itemInput.setInventorySlotContents(0, null);
        setBalance(account, efficientStartupCost(recipe, 4));
        long meHydrogen = storedFuel(Materials.Hydrogen.getGas(1));
        long meHelium = storedFuel(Materials.Helium.getGas(1));
        require(
            chart.checkProcessing()
                .wasSuccessful()
                && chart.getRecipeThreadTasks()
                    .get(0)
                    .getParallels() == 4,
            "Fuel planning accepts exactly four parallels with the reduced gas requirement");
        var consumed = snapshot();
        require(
            consumed.getLong(HYDROGEN) == 17 && consumed.getLong(HELIUM) == 19
                && storedFuel(Materials.Hydrogen.getGas(1)) == meHydrogen
                && storedFuel(Materials.Helium.getGas(1)) == meHelium,
            recoverHelium ? "Both recovery nodes deduct exactly 80% of each gas"
                : "Hydrogen recovery reduces hydrogen charges without reducing helium charges");
        chart.loadNBTData(baseline);
    }

    private void verifyEnrichment(UUID account) {
        var baseline = snapshot();
        require(chart.checkStructure(true, chartTile), "The enrichment fixture uses its fixed tier-one structure");
        setFuelReserves(recipe.getHydrogenRequirement() * 4, recipe.getHeliumRequirement() * 4);
        setBalance(account, efficientStartupCost(recipe, 4));
        require(
            chart.checkProcessing()
                .wasSuccessful(),
            "The enrichment fixture starts processing at T0");
        var task = chart.getRecipeThreadTasks()
            .get(0);
        require(task.getParallels() == 4, "Enrichment is measured after scaling four parallels");
        verifyOutputs(task, recipe, true);
        chart.loadNBTData(baseline);
    }

    private static BigInteger efficientStartupCost(EyeOfHarmonyRecipe selected, int parallels) {
        return startupCost(selected, 1).multiply(BigInteger.valueOf(85))
            .add(BigInteger.valueOf(99))
            .divide(BigInteger.valueOf(100))
            .multiply(BigInteger.valueOf(parallels));
    }

    private void prepare(EntityPlayerMP player) {
        if (cofhLoginListener != null) FMLCommonHandler.instance()
            .bus()
            .register(cofhLoginListener);
        World world = player.worldObj;
        var shape = MultiblockStructureLoader.load("arcanic_astrograph");
        int[] anchor = null;
        for (int y = 0; y < shape.length; y++) {
            for (int z = 0; z < shape[y].length; z++) {
                String row = shape[y][z];
                for (int x = 0; x < row.length(); x++) {
                    switch (row.charAt(x)) {
                        case '~' -> anchor = new int[] { x, y, z };
                        case 'A', 'B', 'D', 'E', 'F', 'G' -> fieldPositions
                            .computeIfAbsent(row.charAt(x), symbol -> new ArrayList<>())
                            .add(new int[] { x, y, z });
                        default -> {}
                    }
                }
            }
        }
        var hatchPositions = fieldPositions.get('B');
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
        require(
            !chart.hasMilestoneFormationReward() && chart.getMilestonePoints() == 0
                && !chart.isMilestoneTreeActivated()
                && !chart.canActivateMilestoneTree()
                && chart.getTotalRecipeThreads() == 0
                && chart.getMaxParallelRecipes() == 0,
            "A new controller starts without milestone points, threads, or parallel capacity and cannot activate before formation");
        chart.construct(new ItemStack(Items.stick), false);
        chart.fixAllIssues();
        require(centerIsAir(world), "The constructed structure has an empty center");

        fieldPositions.replaceAll(
            (symbol, positions) -> positions.stream()
                .map(pos -> worldPosition(pos, offset))
                .toList());
        hatchPositions = fieldPositions.get('B');
        hydrogenInput = (MTEHatchInput) place(world, hatchPositions.get(0), ItemList.Hatch_Input_UEV.get(1))
            .getMetaTileEntity();
        heliumInput = (MTEHatchInput) place(world, hatchPositions.get(1), ItemList.Hatch_Input_UEV.get(1))
            .getMetaTileEntity();
        fluidOutput = (MTEHatchOutput) place(world, hatchPositions.get(2), ItemList.Hatch_Output_UEV.get(1))
            .getMetaTileEntity();
        itemOutput = place(world, hatchPositions.get(3), ItemList.Hatch_Output_Bus_UV.get(1));
        itemInput = place(world, hatchPositions.get(4), ItemList.Hatch_Input_Bus_UV.get(1));
    }

    private void verifyStarterMilestones(EntityPlayerMP player) {
        require(
            chart.hasMilestoneFormationReward() && chart.getMilestonePoints() == 2
                && chart.canActivateMilestoneTree()
                && !chart.isMilestoneTreeActivated()
                && !chart.canPurchaseMilestoneUpgrade(Upgrade.THREADS, 1)
                && !chart.canPurchaseMilestoneUpgrade(Upgrade.PARALLEL, 1),
            "First formation grants exactly two points and enables the free initial node");
        require(
            !chart.activateMilestoneTree(player) && chart.getMilestonePoints() == 2
                && !chart.isMilestoneTreeActivated(),
            "A player who does not own the controller cannot activate the initial node");

        freshMilestoneState = snapshot();
        chartTile.setOwnerUuid(player.getUniqueID());
        try {
            require(
                !chart.purchaseMilestoneUpgrade(player, Upgrade.THREADS, 1) && chart.getMilestonePoints() == 2,
                "The owner cannot spend points before activating the initial node");
            require(
                chart.activateMilestoneTree(player) && chart.isMilestoneTreeActivated()
                    && !chart.activateMilestoneTree(player)
                    && chart.getMilestonePoints() == 2
                    && chart.canPurchaseMilestoneUpgrade(Upgrade.THREADS, 1)
                    && chart.canPurchaseMilestoneUpgrade(Upgrade.PARALLEL, 1)
                    && !chart.canPurchaseMilestoneUpgrade(Upgrade.SPEED)
                    && !chart.canPurchaseMilestoneUpgrade(Upgrade.EFFICIENCY)
                    && !chart.canPurchaseMilestoneUpgrade(Upgrade.OVERCLOCK),
                "The free initial node activates only once and opens both startup upgrades");
            require(
                chart.purchaseMilestoneUpgrade(player, Upgrade.THREADS, 1) && chart.getMilestonePoints() == 1
                    && chart.getMilestoneUpgradeRank(Upgrade.THREADS) == 1
                    && chart.getMaxParallelRecipes() == 0
                    && !chart.canPurchaseMilestoneUpgrade(Upgrade.SPEED),
                "The owner can buy one thread, but recipes still need the first parallel upgrade");
            require(
                chart.purchaseMilestoneUpgrade(player, Upgrade.PARALLEL, 1) && chart.getMilestonePoints() == 0
                    && chart.getMilestoneUpgradeRank(Upgrade.PARALLEL) == 1
                    && chart.getTotalRecipeThreads() == 1
                    && chart.getMaxParallelRecipes() == 1,
                "Buying the first parallel unlocks one thread with one parallel");
        } finally {
            chartTile.setOwnerUuid(owner);
        }

        var upgradedState = snapshot();
        chart.loadNBTData(upgradedState);
        require(
            chart.isMilestoneTreeActivated() && chart.hasMilestoneFormationReward()
                && chart.getMilestonePoints() == 0
                && chart.getMilestoneUpgradeRank(Upgrade.THREADS) == 1
                && chart.getMilestoneUpgradeRank(Upgrade.PARALLEL) == 1,
            "The initial node, formation reward, and both purchased ranks persist through NBT");
        upgradedState.getCompoundTag(MILESTONES)
            .removeTag(TREE_ACTIVATED);
        chart.loadNBTData(upgradedState);
        require(
            chart.isMilestoneTreeActivated() && chart.getMilestonePoints() == 0
                && chart.getMilestoneUpgradeRank(Upgrade.THREADS) == 1
                && chart.getMilestoneUpgradeRank(Upgrade.PARALLEL) == 1,
            "A pre-tree milestone save retains purchased ranks and migrates with the initial node active");
    }

    private void loadLegacyMilestones(EntityPlayerMP player) {
        var oldState = snapshot();
        require(oldState.hasKey(HYDROGEN), "The fixture has a pre-milestone controller state to migrate");
        oldState.removeTag(MILESTONES);
        chart.loadNBTData(oldState);
        require(
            chart.isMilestoneTreeActivated() && chart.getTotalRecipeThreads() == THREADS
                && chart.getMaxParallelRecipes() == PARALLELS,
            "A legacy controller retains eight threads and 1024 parallels per thread with the initial node active");

        var legacyState = snapshot();
        var fundedState = (NBTTagCompound) legacyState.copy();
        fundedState.setLong("recipesDone", 4_194_304L);
        chartTile.setOwnerUuid(player.getUniqueID());
        try {
            chart.loadNBTData(fundedState);
            int availablePoints = chart.getMilestonePoints();
            require(
                chart.purchaseMilestoneUpgrade(player, Upgrade.PARALLEL, 7)
                    && chart.purchaseMilestoneUpgrade(player, Upgrade.PARALLEL, 8),
                "A migrated controller can purchase both new parallel ranks");
            chart.loadNBTData(snapshot());
            require(
                chart.getMaxParallelRecipes() == EXTENDED_PARALLELS
                    && chart.getMilestoneUpgradeRank(Upgrade.PARALLEL) == 8
                    && chart.getMilestonePoints() == availablePoints - 11,
                "Reloading preserves both purchased ranks and their cost after legacy migration");
        } finally {
            chart.loadNBTData(legacyState);
            chartTile.setOwnerUuid(owner);
        }
    }

    private void verifyFuelGate(EntityPlayerMP player) {
        var eyeMap = TecTechRecipeMaps.eyeOfHarmonyRecipes;
        ItemStack eye = CustomItemList.Machine_Multi_EyeOfHarmony.get(1);
        require(
            AssemblyLineUtils.findALRecipeByOutput(GTNRItemList.ArcaneStarChart.get(1))
                .stream()
                .anyMatch(
                    assembly -> assembly.mEUt == TierEU.RECIPE_UEV && ItemList.Field_Generator_UHV.get(1)
                        .isItemEqual(assembly.mResearchItem)
                        && Arrays.stream(assembly.mInputs)
                            .noneMatch(stack -> stack != null && eye.isItemEqual(stack))),
            "The controller assembles at UEV after UHV field generator research without an Eye controller");
        require(
            chart.getRecipeMap() == eyeMap && chart.getAvailableRecipeMaps()
                .size() == 1,
            "The chart exposes the original Eye of Harmony recipe map");
        var entry = eyeMap.getAllRecipes()
            .stream()
            .filter(
                candidate -> candidate.mSpecialItems instanceof EyeOfHarmonyRecipe eyeRecipe
                    && nativeDimensionTier(eyeRecipe) == 0)
            .min(Comparator.comparingInt(candidate -> candidate.mDuration))
            .orElseThrow();
        selector = GTUtility.copyAmount(1, entry.mInputs[0]);
        recipe = TecTech.eyeOfHarmonyRecipeStorage.recipeLookUp(selector);
        require(recipe == entry.mSpecialItems, "Runtime and NEI select the same original Eye recipe");
        var alternateEntry = eyeMap.getAllRecipes()
            .stream()
            .filter(
                candidate -> candidate.mSpecialItems instanceof EyeOfHarmonyRecipe eyeRecipe
                    && nativeDimensionTier(eyeRecipe) > 0
                    && candidate.mDuration > entry.mDuration)
            .min(Comparator.comparingInt(candidate -> candidate.mDuration))
            .orElseThrow();
        alternateSelector = GTUtility.copyAmount(1, alternateEntry.mInputs[0]);
        alternateRecipe = TecTech.eyeOfHarmonyRecipeStorage.recipeLookUp(alternateSelector);
        require(
            alternateRecipe == alternateEntry.mSpecialItems,
            "The second dimension selects a distinct original Eye recipe");

        SpaceProjectManager.checkOrCreateTeam(owner);
        verifyStarterCapacity();
        verifyDebugParallelUpgrade(player);
        loadLegacyMilestones(player);
        var baseline = verifyDimensionGate(player, snapshot());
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
        require(
            chart.getMilestoneProgress(Milestone.ENERGY)
                .signum() == 0
                && chart.getMilestoneProgress(Milestone.DIMENSIONS)
                    .signum() == 0,
            "Rejected launches do not record energy or dimensions in milestones");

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
        require(
            chart.getMilestoneProgress(Milestone.ENERGY)
                .equals(startupCost(recipe, 3))
                && chart.getMilestoneProgress(Milestone.DIMENSIONS)
                    .signum() == 0,
            "Successful launch credits exactly the EU debit while its dimension remains undelivered");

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

    private void verifyStarterCapacity() {
        var starterState = snapshot();
        BigInteger funded = startupCost(recipe, 5);
        setBalance(funded);
        setFuelReserves(recipe.getHydrogenRequirement() * 5, recipe.getHeliumRequirement() * 5);
        chartTile.setInventorySlotContents(chart.getControllerSlotIndex(), selector.copy());
        itemInput.setInventorySlotContents(0, GTUtility.copyAmount(1, GTUtility.getIntegratedCircuit(1)));
        require(
            !chart.checkProcessing()
                .wasSuccessful() && chart.getRecipeThreadTasks()
                    .isEmpty()
                && chart.getMilestoneProgress(Milestone.ENERGY)
                    .signum() == 0
                && WirelessNetworkManager.getUserEU(owner)
                    .equals(funded),
            "A locked programmed overclock cannot consume the starter controller's wireless EU");
        itemInput.setInventorySlotContents(0, null);
        require(
            chart.checkProcessing()
                .wasSuccessful()
                && chart.getRecipeThreadTasks()
                    .get(0)
                    .getParallels() == 1
                && chart.getMilestoneProgress(Milestone.ENERGY)
                    .equals(startupCost(recipe, 1)),
            "The starter upgrades enable a live batch and limit its launch to one parallel");
        chart.loadNBTData(starterState);
    }

    private void verifyDebugParallelUpgrade(EntityPlayerMP player) {
        World world = chartTile.getWorld();
        int[] debugPosition = fieldPositions.get('B')
            .get(5);
        var casing = Casings.InfiniteSpacetimeEnergyBoundaryCasing;
        require(
            blockMatches(world, debugPosition, casing.getBlock(), casing.getBlockMeta()),
            "The debug input temporarily replaces an unused boundary casing");

        ItemStack overworldSelector = ModsItemlist.DimensionOverworld.get(1);
        EyeOfHarmonyRecipe overworld = TecTech.eyeOfHarmonyRecipeStorage.recipeLookUp(overworldSelector);
        require(
            nativeDimensionTier(overworld) == 0 && overworld.getHydrogenRequirement() * 4 > Integer.MAX_VALUE
                && overworld.getHeliumRequirement() * 4 > Integer.MAX_VALUE,
            "Overworld T0 needs more than one int-sized H/He draw per four-parallel thread");

        var originalState = snapshot();
        var upgradeState = (NBTTagCompound) originalState.copy();
        upgradeState.setLong("recipesDone", 4_194_304L);
        var originalSelector = chartTile.getStackInSlot(chart.getControllerSlotIndex());
        UUID account = player.getUniqueID();
        SpaceProjectManager.checkOrCreateTeam(account);
        BigInteger originalBalance = WirelessNetworkManager.getUserEU(account);

        try {
            chart.loadNBTData(upgradeState);
            chartTile.setOwnerUuid(account);
            chartTile.setInventorySlotContents(chart.getControllerSlotIndex(), overworldSelector);
            var debug = (MTEHatchInputDebug) place(world, debugPosition, ItemList.Hatch_Input_Debug.get(1))
                .getMetaTileEntity();
            var configuration = new NBTTagCompound();
            debug.saveNBTData(configuration);
            configuration.setTag(
                "debugFluid0",
                Materials.Hydrogen.getGas(1)
                    .writeToNBT(new NBTTagCompound()));
            configuration.setTag(
                "debugFluid1",
                Materials.Helium.getGas(1)
                    .writeToNBT(new NBTTagCompound()));
            debug.loadNBTData(configuration);
            require(chart.checkStructure(true, chartTile), "The real creative fluid input forms in the T0 structure");

            for (int rank = 2; rank <= 4; rank++) {
                require(
                    chart.purchaseMilestoneUpgrade(player, Upgrade.THREADS, rank),
                    "The fixture unlocks thread rank " + rank);
            }
            require(
                chart.purchaseMilestoneUpgrade(player, Upgrade.PARALLEL, 2),
                "The fixture unlocks four parallels per thread");
            int rankSevenParallels = 4_096;
            BigInteger startingBalance = startupCost(overworld, 4 * (4 + rankSevenParallels + EXTENDED_PARALLELS))
                .add(BigInteger.ONE);
            setBalance(account, startingBalance);
            var initialTasks = launchFourDebugThreads(overworld, 4);
            BigInteger afterFirstBatch = startingBalance.subtract(startupCost(overworld, 16));
            require(
                WirelessNetworkManager.getUserEU(account)
                    .equals(afterFirstBatch),
                "The four initial batches are charged for 16 Overworld runs");
            var initialOutputs = snapshot().getTagList(TASKS, 10);

            for (int rank = 3; rank <= 7; rank++) {
                require(
                    chart.purchaseMilestoneUpgrade(player, Upgrade.PARALLEL, rank),
                    "The fixture upgrades parallel rank " + rank + " while four threads are occupied");
            }
            require(
                chart.getTotalRecipeThreads() == 4 && chart.getMaxParallelRecipes() == rankSevenParallels
                    && chart.getRecipeThreadTasks()
                        .equals(initialTasks)
                    && snapshot().getTagList(TASKS, 10)
                        .equals(initialOutputs)
                    && WirelessNetworkManager.getUserEU(account)
                        .equals(afterFirstBatch),
                "Raising the parallel cap preserves the existing paid work and output ledgers without new charges");

            chart.stopMachine(ShutDownReasonRegistry.NONE);
            var rankSevenTasks = launchFourDebugThreads(overworld, rankSevenParallels);
            BigInteger afterRankSeven = afterFirstBatch.subtract(startupCost(overworld, 4 * rankSevenParallels));
            require(
                WirelessNetworkManager.getUserEU(account)
                    .equals(afterRankSeven),
                "Four rank-seven threads pay for and plan 16384 Overworld runs");

            require(
                chart.purchaseMilestoneUpgrade(player, Upgrade.PARALLEL, 8) && chart.getTotalRecipeThreads() == 4
                    && chart.getMaxParallelRecipes() == EXTENDED_PARALLELS
                    && chart.getRecipeThreadTasks()
                        .equals(rankSevenTasks)
                    && WirelessNetworkManager.getUserEU(account)
                        .equals(afterRankSeven),
                "Buying rank eight raises the cap while the four rank-seven tasks remain in flight");
            chart.stopMachine(ShutDownReasonRegistry.NONE);
            launchFourDebugThreads(overworld, EXTENDED_PARALLELS);
            require(
                WirelessNetworkManager.getUserEU(account)
                    .equals(BigInteger.ONE),
                "Four rank-eight threads pay for and plan 65536 Overworld runs");
            require(
                snapshot().getLong(HYDROGEN) == 0 && snapshot().getLong(HELIUM) == 0,
                "The creative input supplies matching long fuel totals without retaining excess H/He");
        } finally {
            chart.stopMachine(ShutDownReasonRegistry.NONE);
            setBlock(world, debugPosition, casing.getBlock(), casing.getBlockMeta());
            chart.loadNBTData(originalState);
            chartTile.setOwnerUuid(owner);
            chartTile.setInventorySlotContents(chart.getControllerSlotIndex(), originalSelector);
            setBalance(account, originalBalance);
            require(
                chart.checkStructure(true, chartTile),
                "The original hatch layout forms after the debug regression");
        }
    }

    private List<RecipeThreadTask> launchFourDebugThreads(EyeOfHarmonyRecipe overworld, int parallels) {
        for (int thread = 0; thread < 4; thread++) {
            require(
                chart.checkProcessing()
                    .wasSuccessful(),
                "The T0 debug input starts thread " + thread);
        }
        var tasks = chart.getRecipeThreadTasks();
        require(
            tasks.size() == 4 && tasks.stream()
                .allMatch(task -> task.getParallels() == parallels)
                && !chart.checkProcessing()
                    .wasSuccessful(),
            "Exactly four T0 threads start at " + parallels + " parallels each");
        for (var task : tasks) verifyOutputs(task, overworld);
        return tasks;
    }

    private void verifyNativeFields() {
        World world = chartTile.getWorld();
        var boundary = Casings.InfiniteSpacetimeEnergyBoundaryCasing;
        require(
            blockMatches(
                world,
                fieldPositions.get('A')
                    .get(0),
                TTCasingsContainer.sBlockCasingsBA0,
                11)
                && blockMatches(
                    world,
                    fieldPositions.get('B')
                        .get(5),
                    boundary.getBlock(),
                    boundary.getBlockMeta())
                && blockMatches(
                    world,
                    fieldPositions.get('D')
                        .get(0),
                    TTCasingsContainer.sBlockCasingsBA0,
                    10),
            "Construction uses native reinforced spatial, boundary and reinforced temporal casings");

        require(chart.checkStructure(true, chartTile), "The structure forms with all three field families at tier one");
        verifyFixedField(world, 'E', Casings.CrudeTimeDilationFieldGenerator);
        verifyFixedField(world, 'F', Casings.CrudeSpacetimeCompressionFieldGenerator);
        verifyFixedField(world, 'G', Casings.CrudeStabilisationFieldGenerator);
    }

    private void verifyFixedField(World world, char symbol, Casings casing) {
        var positions = fieldPositions.get(symbol);
        var block = casing.getBlock();
        require(
            casing.getBlockMeta() == 0 && positions.stream()
                .allMatch(position -> blockMatches(world, position, block, 0)),
            "Construction uses the first native tier at every " + symbol + " field position");

        var position = positions.get(0);
        setBlock(world, position, block, 1);
        try {
            require(!chart.checkStructure(true, chartTile), "Tier two is rejected at " + symbol + " field positions");
        } finally {
            setBlock(world, position, block, 0);
        }
        require(chart.checkStructure(true, chartTile), "Restoring the first tier repairs the " + symbol + " field");
    }

    private NBTTagCompound verifyDimensionGate(EntityPlayerMP player, NBTTagCompound baseline) {
        require(
            chart.getRecipeDimensionTier() == 0 && !chart.canUnlockRecipeDimensionTier(1),
            "An activated chart starts at T0 and must complete a simulation before unlocking T1");
        verifyLockedDimension(alternateRecipe, alternateSelector);

        var fundedState = (NBTTagCompound) baseline.copy();
        fundedState.setLong("recipesDone", ArcaneStarChartMilestones.minimumSimulationsForDimensionTier(10));
        chart.loadNBTData(fundedState);
        require(
            chart.canUnlockRecipeDimensionTier(1) && !chart.unlockRecipeDimensionTier(player, 1),
            "An eligible first dimension tier remains locked for a non-owner");

        unlockDimensionThrough(player, 9);
        var deepDarkSelector = ModsItemlist.DimensionDeepDark.get(1);
        var deepDark = TecTech.eyeOfHarmonyRecipeStorage.recipeLookUp(deepDarkSelector);
        require(
            deepDark != null && nativeDimensionTier(deepDark) == 10,
            "The native Deep Dark display block requires T10 even if its recipe reports a lower rocket tier");
        verifyLockedDimension(deepDark, deepDarkSelector);
        unlockDimensionThrough(player, 10);

        var unlockedBaseline = (NBTTagCompound) baseline.copy();
        unlockedBaseline.setTag(
            MILESTONES,
            snapshot().getCompoundTag(MILESTONES)
                .copy());
        require(chart.checkStructure(true, chartTile), "The fixed tier-one structure still forms at T10 progression");
        require(
            chart.checkProcessing()
                .wasSuccessful(),
            "The previously blocked Deep Dark recipe starts at T10");
        var task = chart.getRecipeThreadTasks()
            .get(0);
        require(
            task.getParallels() == 1 && tankAmount(hydrogenInput) == 373
                && tankAmount(heliumInput) == 309
                && WirelessNetworkManager.getUserEU(owner)
                    .equals(BigInteger.ONE),
            "The dimension unlock leaves the Deep Dark's gas use and startup EU unchanged");
        verifyOutputs(task, deepDark);

        chart.loadNBTData(unlockedBaseline);
        require(
            chart.getRecipeDimensionTier() == 10 && chart.recipesDone == baseline.getLong("recipesDone")
                && chart.getRecipeThreadTasks()
                    .isEmpty()
                && chart.checkStructure(true, chartTile),
            "Dimension progression persists across reload alongside the fixed structure, without the scratch tasks");
        return unlockedBaseline;
    }

    private void verifyLockedDimension(EyeOfHarmonyRecipe selected, ItemStack display) {
        long hydrogen = selected.getHydrogenRequirement() - 127;
        long helium = selected.getHeliumRequirement() - 191;
        var funded = startupCost(selected, 1).add(BigInteger.ONE);
        setBalance(funded);
        chartTile.setInventorySlotContents(chart.getControllerSlotIndex(), display.copy());
        setFuelReserves(hydrogen, helium);
        hydrogenInput.setFillableStack(Materials.Hydrogen.getGas(500));
        heliumInput.setFillableStack(Materials.Helium.getGas(500));
        require(
            !chart.checkProcessing()
                .wasSuccessful() && chart.getRecipeThreadTasks()
                    .isEmpty()
                && tankAmount(hydrogenInput) == 500
                && tankAmount(heliumInput) == 500
                && snapshot().getLong(HYDROGEN) == hydrogen
                && snapshot().getLong(HELIUM) == helium
                && WirelessNetworkManager.getUserEU(owner)
                    .equals(funded),
            "Locked T" + nativeDimensionTier(selected) + " leaves fuel, wireless EU and the thread queue untouched");
    }

    private void unlockDimensionThrough(EntityPlayerMP player, int target) {
        int points = chart.getMilestonePoints();
        chartTile.setOwnerUuid(player.getUniqueID());
        try {
            for (int tier = chart.getRecipeDimensionTier() + 1; tier <= target; tier++) {
                require(
                    !chart.canUnlockRecipeDimensionTier(tier + 1) && !chart.unlockRecipeDimensionTier(player, tier + 1)
                        && chart.canUnlockRecipeDimensionTier(tier)
                        && chart.unlockRecipeDimensionTier(player, tier)
                        && chart.getRecipeDimensionTier() == tier
                        && !chart.unlockRecipeDimensionTier(player, tier),
                    "The owner unlocks T" + tier + " once, in order");
            }
            require(chart.getMilestonePoints() == points, "Dimension upgrades consume no milestone points");
        } finally {
            chartTile.setOwnerUuid(owner);
        }
    }

    private static int nativeDimensionTier(EyeOfHarmonyRecipe selected) {
        var display = (BlockDimensionDisplay) Block.getBlockFromItem(
            selected.getRecipeTriggerItem()
                .getItem());
        return Math.toIntExact(display.getDimensionRocketTier());
    }

    private static boolean blockMatches(World world, int[] position, Block block, int meta) {
        return world.getBlock(position[0], position[1], position[2]) == block
            && world.getBlockMetadata(position[0], position[1], position[2]) == meta;
    }

    private static void setBlock(World world, int[] position, Block block, int meta) {
        world.setBlock(position[0], position[1], position[2], block, meta, 3);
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
        require(
            chart.getMilestoneProgress(Milestone.ENERGY)
                .equals(maxCost),
            "The milestone records a successful startup debit beyond the long range without truncation");
    }

    private void prepareMeInput(World world) throws Exception {
        var hydrogenTile = hydrogenInput.getBaseMetaTileEntity();
        var heliumTile = heliumInput.getBaseMetaTileEntity();
        int[] position = { hydrogenTile.getXCoord(), hydrogenTile.getYCoord(), hydrogenTile.getZCoord() };
        var casing = Casings.InfiniteSpacetimeEnergyBoundaryCasing;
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
        batchStartupCost = startupCost(recipe, PARALLELS).add(startupCost(alternateRecipe, PARALLELS))
            .multiply(BigInteger.valueOf(THREADS / 2));
        expectedBalance = batchStartupCost.add(BigInteger.ONE);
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
        require(
            chart.getMilestoneProgress(Milestone.ENERGY)
                .equals(batchStartupCost)
                && chart.getMilestoneProgress(Milestone.DIMENSIONS)
                    .signum() == 0,
            "Reloading all eight running threads retains exact paid energy and zero delivered dimensions");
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
        chart.setVoidingMode(VoidingMode.VOID_NONE);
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
        setBalance(owner, balance);
    }

    private void setBalance(UUID account, BigInteger balance) {
        require(
            WirelessNetworkManager
                .addEUToGlobalEnergyMap(account, balance.subtract(WirelessNetworkManager.getUserEU(account))),
            "The test account accepts the specified balance");
    }

    private static BigInteger startupCost(EyeOfHarmonyRecipe selected, int parallels) {
        return BigInteger.valueOf(selected.getEUStartCost())
            .multiply(BigInteger.valueOf(parallels));
    }

    private void verifyOutputs(RecipeThreadTask task, EyeOfHarmonyRecipe selected) {
        verifyOutputs(task, selected, false);
    }

    private void verifyOutputs(RecipeThreadTask task, EyeOfHarmonyRecipe selected, boolean enriched) {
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
                && expectedYield(expected.getStackSize(), parallels, enriched)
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
                && expectedYield(expected.amount, parallels, enriched)
                    .equals(new BigInteger(actual.getString("bigAmount")))))
                throw new AssertionError("Wrong fluid yield");
        }
        report
            .append(
                enriched ? "Unlocked enrichment adds a rounded-down 10% bonus at parallel count "
                    : "All Eye item and fluid amounts are preserved at parallel count ")
            .append(parallels)
            .append('\n');
    }

    private static BigInteger expectedYield(long base, BigInteger parallels, boolean enriched) {
        BigInteger scaled = BigInteger.valueOf(base)
            .multiply(parallels);
        return enriched ? scaled.add(scaled.divide(BigInteger.TEN)) : scaled;
    }

    private NBTTagCompound snapshot() {
        var state = new NBTTagCompound();
        chart.saveNBTData(state);
        return state;
    }

    private int[] worldPosition(int[] position, int[] anchor) {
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
        if (milestoneGuiRequested) {
            try {
                verifyMilestoneGuiOnClient();
            } catch (Throwable error) {
                finish(error);
            }
            return;
        }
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
            milestoneGuiRequested = true;
        } catch (Throwable error) {
            finish(error);
        }
    }

    private void verifyMilestoneGuiOnClient() {
        if (++milestoneFrames > 600) {
            throw new AssertionError("Milestone panel did not synchronize at " + milestoneGuiStage);
        }
        var screen = ModularScreen.getCurrent();
        if (screen == null) return;

        switch (milestoneGuiStage) {
            case OPEN_OVERVIEW -> {
                var opener = WidgetTree
                    .findFirstWithName(screen.getMainPanel(), "arcaneMilestonesButton", ButtonWidget.class);
                if (opener == null) return;
                opener.onMousePressed(0);
                advanceMilestoneGui(MilestoneGuiStage.MILESTONE_CARD);
            }
            case MILESTONE_CARD -> {
                var panel = waitForMilestonePanel(screen, "arcaneMilestones");
                if (panel == null) return;
                captureMilestonePanel(MILESTONE_SCREENSHOT, "Captured the milestone overview");
                pressMilestoneButton(panel, "arcaneMilestoneCard_energy");
                advanceMilestoneGui(MilestoneGuiStage.MILESTONE_DETAIL);
            }
            case MILESTONE_DETAIL -> {
                var panel = waitForMilestonePanel(screen, "arcaneMilestoneDetail_energy");
                if (panel == null) return;
                captureMilestonePanel(
                    MILESTONE_DETAIL_SCREENSHOT,
                    "Captured the wireless EU milestone detail with large-number progress");
                pressMilestoneButton(panel, "arcaneMilestoneDetailClose");
                advanceMilestoneGui(MilestoneGuiStage.CLOSE_OVERVIEW);
            }
            case CLOSE_OVERVIEW -> {
                if (findMilestonePanel(screen, "arcaneMilestoneDetail_energy") != null) return;
                var panel = waitForMilestonePanel(screen, "arcaneMilestones");
                if (panel == null) return;
                pressMilestoneButton(panel, "arcaneMilestoneOverviewClose");
                milestoneRootScenario = MilestoneRootScenario.REQUESTED;
                advanceMilestoneGui(MilestoneGuiStage.OPEN_UPGRADES);
            }
            case OPEN_UPGRADES -> {
                if (milestoneRootScenario != MilestoneRootScenario.AVAILABLE
                    || findMilestonePanel(screen, "arcaneMilestones") != null) return;
                pressMilestoneButton(screen.getMainPanel(), "arcaneUpgradesButton");
                advanceMilestoneGui(MilestoneGuiStage.START_NODE);
            }
            case START_NODE -> {
                var panel = waitForMilestonePanel(screen, "arcaneUpgrades");
                if (panel == null) return;
                pressMilestoneButton(panel, "arcaneUpgradeStart");
                advanceMilestoneGui(MilestoneGuiStage.START_DETAIL);
            }
            case START_DETAIL -> {
                var panel = waitForMilestonePanel(screen, "arcaneUpgradeStartDetail");
                if (panel == null) return;
                captureMilestonePanel(UPGRADE_START_SCREENSHOT, "Captured the free initial node before activation");
                pressMilestoneButton(panel, "arcaneUpgradeActivate");
                advanceMilestoneGui(MilestoneGuiStage.CONFIRM_ACTIVATION);
            }
            case CONFIRM_ACTIVATION -> {
                if (milestoneRootScenario != MilestoneRootScenario.ACTIVATED) return;
                var panel = waitForMilestonePanel(screen, "arcaneUpgradeStartDetail");
                if (panel == null) return;
                pressMilestoneButton(panel, "arcaneUpgradeStartClose");
                advanceMilestoneGui(MilestoneGuiStage.UPGRADE_NODE);
            }
            case UPGRADE_NODE -> {
                if (findMilestonePanel(screen, "arcaneUpgradeStartDetail") != null) return;
                var panel = waitForMilestonePanel(screen, "arcaneUpgrades");
                if (panel == null) return;
                captureMilestonePanel(UPGRADES_SCREENSHOT, "Captured the expanded tree with individual rank nodes");
                scrollUpgradeTreeToLowerNodes(panel);
                advanceMilestoneGui(MilestoneGuiStage.LOWER_UPGRADE_NODES);
            }
            case LOWER_UPGRADE_NODES -> {
                var panel = waitForMilestonePanel(screen, "arcaneUpgrades");
                if (panel == null) return;
                captureMilestonePanel(LOWER_UPGRADES_SCREENSHOT, "Captured the fuel recovery branch after scrolling");
                var tree = WidgetTree.findFirstWithName(panel, "arcaneUpgradeScroll", ScrollWidget.class);
                var viewport = tree.getScrollArea();
                viewport.getScrollY()
                    .scrollTo(viewport, 0);
                pressMilestoneButton(panel, "arcaneMilestoneUpgrade_speed_1");
                advanceMilestoneGui(MilestoneGuiStage.UPGRADE_DETAIL);
            }
            case UPGRADE_DETAIL -> {
                var panel = waitForMilestonePanel(screen, "arcaneUpgradeDetail_speed_1");
                if (panel == null) return;
                pressMilestoneButton(panel, "arcaneMilestonePurchase_speed_1");
                advanceMilestoneGui(MilestoneGuiStage.CONFIRM_PURCHASE);
            }
            case CONFIRM_PURCHASE -> {
                var panel = waitForMilestonePanel(screen, "arcaneUpgradeDetail_speed_1");
                if (!milestonePurchaseConfirmed || panel == null) return;
                captureMilestonePanel(UPGRADE_DETAIL_SCREENSHOT, "Captured the synced upgrade detail after purchase");
                pressMilestoneButton(panel, "arcaneUpgradeDetailClose");
                advanceMilestoneGui(MilestoneGuiStage.ABILITY_NODE);
            }
            case ABILITY_NODE -> {
                if (findMilestonePanel(screen, "arcaneUpgradeDetail_speed_1") != null) return;
                var panel = waitForMilestonePanel(screen, "arcaneUpgrades");
                if (panel == null) return;
                pressMilestoneButton(panel, "arcaneAbilityNode_survey_priority");
                advanceMilestoneGui(MilestoneGuiStage.ABILITY_DETAIL);
            }
            case ABILITY_DETAIL -> {
                var panel = waitForMilestonePanel(screen, "arcaneAbilityDetail_survey_priority");
                if (panel == null) return;
                pressMilestoneButton(panel, "arcaneAbilityPurchase_survey_priority");
                advanceMilestoneGui(MilestoneGuiStage.CONFIRM_ABILITY);
            }
            case CONFIRM_ABILITY -> {
                var panel = waitForMilestonePanel(screen, "arcaneAbilityDetail_survey_priority");
                if (!abilityPurchaseConfirmed || panel == null) return;
                captureMilestonePanel(ABILITY_DETAIL_SCREENSHOT, "Captured the purchased survey ability detail");
                pressMilestoneButton(panel, "arcaneAbilityDetailClose");
                advanceMilestoneGui(MilestoneGuiStage.ENRICHMENT_NODE);
            }
            case ENRICHMENT_NODE -> {
                if (findMilestonePanel(screen, "arcaneAbilityDetail_survey_priority") != null) return;
                var panel = waitForMilestonePanel(screen, "arcaneUpgrades");
                if (panel == null) return;
                pressMilestoneButton(panel, "arcaneAbilityNode_item_enrichment");
                advanceMilestoneGui(MilestoneGuiStage.ENRICHMENT_DETAIL);
            }
            case ENRICHMENT_DETAIL -> {
                var panel = waitForMilestonePanel(screen, "arcaneAbilityDetail_item_enrichment");
                if (panel == null) return;
                captureMilestonePanel(ENRICHMENT_DETAIL_SCREENSHOT, "Captured the updated item enrichment detail");
                pressMilestoneButton(panel, "arcaneAbilityDetailClose");
                advanceMilestoneGui(MilestoneGuiStage.DIMENSION_BRANCH);
            }
            case DIMENSION_BRANCH -> {
                if (findMilestonePanel(screen, "arcaneAbilityDetail_item_enrichment") != null) return;
                var panel = waitForMilestonePanel(screen, "arcaneUpgrades");
                if (panel == null) return;
                pressMilestoneButton(panel, "arcaneDimensionBranchButton");
                advanceMilestoneGui(MilestoneGuiStage.DIMENSION_TREE);
            }
            case DIMENSION_TREE -> {
                var panel = waitForMilestonePanel(screen, "arcaneRecipeDimensions");
                if (panel == null) return;
                captureMilestonePanel(DIMENSION_TREE_SCREENSHOT, "Captured the dimension branch starting at T0");
                var tree = WidgetTree.findFirstWithName(panel, "arcaneRecipeDimensionsScroll", ScrollWidget.class);
                require(tree != null, "The dimension branch can scroll");
                var viewport = tree.getScrollArea();
                var scroll = viewport.getScrollY();
                scroll.scrollTo(viewport, scroll.getScrollSize());
                advanceMilestoneGui(MilestoneGuiStage.DIMENSION_TREE_BOTTOM);
            }
            case DIMENSION_TREE_BOTTOM -> {
                var panel = waitForMilestonePanel(screen, "arcaneRecipeDimensions");
                if (panel == null) return;
                captureMilestonePanel(DIMENSION_BOTTOM_SCREENSHOT, "Captured the dimension branch ending at T10");
                pressMilestoneButton(panel, "arcaneRecipeDimension_10");
                advanceMilestoneGui(MilestoneGuiStage.DIMENSION_DETAIL);
            }
            case DIMENSION_DETAIL -> {
                var panel = waitForMilestonePanel(screen, "arcaneRecipeDimensionDetail_10");
                if (panel == null) return;
                require(
                    WidgetTree.findFirstWithName(panel, "arcaneRecipeDimensionUnlock_10", ButtonWidget.class) != null,
                    "The dimension branch opens the T10 node's detail and unlock control");
                finish(null);
            }
        }
    }

    private void advanceMilestoneGui(MilestoneGuiStage nextStage) {
        milestoneGuiStage = nextStage;
        milestonePanelFrames = 0;
    }

    private ModularPanel waitForMilestonePanel(ModularScreen screen, String name) {
        var panel = findMilestonePanel(screen, name);
        return panel != null && ++milestonePanelFrames >= 20 ? panel : null;
    }

    private static ModularPanel findMilestonePanel(ModularScreen screen, String name) {
        return screen.getPanelManager()
            .getOpenPanels()
            .stream()
            .filter(candidate -> name.equals(candidate.getName()))
            .findFirst()
            .orElse(null);
    }

    private void scrollUpgradeTreeToLowerNodes(ModularPanel panel) {
        var tree = WidgetTree.findFirstWithName(panel, "arcaneUpgradeScroll", ScrollWidget.class);
        var lastThreadRank = WidgetTree
            .findFirstWithName(panel, "arcaneMilestoneUpgrade_threads_8", ButtonWidget.class);
        var lastParallelRank = WidgetTree
            .findFirstWithName(panel, "arcaneMilestoneUpgrade_parallel_8", ButtonWidget.class);
        require(
            tree != null && lastThreadRank != null
                && lastParallelRank != null
                && lastThreadRank.getArea().y == lastParallelRank.getArea().y,
            "The thread and parallel branches end at rank eight on the same row");
        var lastSpeedRank = WidgetTree.findFirstWithName(panel, "arcaneMilestoneUpgrade_speed_4", ButtonWidget.class);
        var lastOverclockRank = WidgetTree
            .findFirstWithName(panel, "arcaneMilestoneUpgrade_overclock_4", ButtonWidget.class);
        require(
            lastSpeedRank != null && lastOverclockRank != null
                && lastSpeedRank.getArea().y == lastOverclockRank.getArea().y,
            "The speed and overclock branches end at rank four on the same row");
        var efficiencyLabel = WidgetTree.findFirstWithName(panel, "arcaneUpgradeBranch_efficiency", TextWidget.class);
        var firstEfficiencyRank = WidgetTree
            .findFirstWithName(panel, "arcaneMilestoneUpgrade_efficiency_1", ButtonWidget.class);
        require(
            efficiencyLabel != null && firstEfficiencyRank != null
                && efficiencyLabel.getArea().x * 2 + efficiencyLabel.getArea().width
                    == firstEfficiencyRank.getArea().x * 2 + firstEfficiencyRank.getArea().width,
            "The efficiency label is centered on its upgrade column");
        var viewport = tree.getScrollArea();
        var scroll = viewport.getScrollY();
        require(
            scroll != null && lastThreadRank.getArea().y >= viewport.y + viewport.height,
            "The final rank extends below the top viewport");
        scroll.scrollTo(viewport, scroll.getScrollSize());
        int lastRankY = lastThreadRank.getArea().y - scroll.getScroll();
        require(
            scroll.getScroll() > 0 && lastRankY >= viewport.y
                && lastRankY + Math.max(lastThreadRank.getArea().height, lastParallelRank.getArea().height)
                    <= viewport.y + viewport.height,
            "Scrolling down brings both rank-eight nodes fully into view");
        for (String id : List.of(
            "arcaneMilestoneUpgrade_speed_4",
            "arcaneMilestoneUpgrade_overclock_4",
            "arcaneAbilityNode_hydrogen_recovery",
            "arcaneAbilityNode_helium_recovery")) {
            var node = WidgetTree.findFirstWithName(panel, id, ButtonWidget.class);
            require(
                node != null && node.getArea().y - scroll.getScroll() >= viewport.y
                    && node.getArea().y - scroll.getScroll() + node.getArea().height <= viewport.y + viewport.height,
                "Scrolling reveals " + id);
        }
    }

    private void pressMilestoneButton(ModularPanel panel, String id) {
        var button = WidgetTree.findFirstWithName(panel, id, ButtonWidget.class);
        require(button != null, "Found " + id + " in " + panel.getName());
        button.onMousePressed(0);
    }

    private void captureMilestonePanel(String screenshot, String message) {
        var mc = Minecraft.getMinecraft();
        ScreenShotHelper
            .saveScreenshot(new File("."), screenshot, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        require(Files.isRegularFile(Path.of("screenshots", screenshot)), message);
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

    private enum MilestoneGuiStage {
        OPEN_OVERVIEW,
        MILESTONE_CARD,
        MILESTONE_DETAIL,
        CLOSE_OVERVIEW,
        OPEN_UPGRADES,
        START_NODE,
        START_DETAIL,
        CONFIRM_ACTIVATION,
        UPGRADE_NODE,
        LOWER_UPGRADE_NODES,
        UPGRADE_DETAIL,
        CONFIRM_PURCHASE,
        ABILITY_NODE,
        ABILITY_DETAIL,
        CONFIRM_ABILITY,
        ENRICHMENT_NODE,
        ENRICHMENT_DETAIL,
        DIMENSION_BRANCH,
        DIMENSION_TREE,
        DIMENSION_TREE_BOTTOM,
        DIMENSION_DETAIL
    }

    private enum MilestoneRootScenario {
        IDLE,
        REQUESTED,
        AVAILABLE,
        ACTIVATED
    }
}
