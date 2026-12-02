package com.xyp.gtneverreset.qa;

import static com.gtnewhorizon.gtnhlib.util.numberformatting.NumberFormatUtil.formatNumber;

import java.io.File;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.function.Predicate;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.screen.viewport.LocatedWidget;
import com.cleanroommc.modularui.widgets.CycleButtonWidget;
import com.cleanroommc.modularui.widgets.ItemDisplayWidget;
import com.cleanroommc.modularui.widgets.PageButton;
import com.cleanroommc.modularui.widgets.PagedWidget;
import com.cleanroommc.modularui.widgets.TextWidget;
import com.cleanroommc.modularui.widgets.ToggleButton;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.xyp.gtneverreset.common.block.blocks.BlockLifeGeneratorCell;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.LifeGeneratorBoardWidget;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.LifeGeneratorLineageWidget;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.LifeGeneratorPanel;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.LifeGeneratorRouteViewport;
import com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorController;
import com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorFrame;
import com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorLineage;
import com.xyp.gtneverreset.compat.botania.LifeGeneratorFlowers;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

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
import gregtech.api.enums.Textures;
import gregtech.api.enums.TierEU;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTUtility;
import gregtech.common.misc.WirelessNetworkManager;
import vazkii.botania.common.block.tile.TileSpecialFlower;
import vazkii.botania.common.item.block.ItemBlockSpecialFlower;
import vazkii.botania.common.lib.LibBlockNames;

@Mod(modid = "lifegeneratorqa", name = "Life Generator QA", version = "1", dependencies = "after:gtneverreset")
public final class LifeGeneratorChecks {

    private static final int Y = 65;
    private static final int OTHER_FLOWER_X = 6, OTHER_FLOWER_Z = 6;
    private static final int MIXED_SHELL_X = 13, MIXED_SHELL_Z = -4;
    private static final int BACK_CASING_X = -4, BACK_CASING_Z = 13;
    private static final int INPUT = 0, RUN = 1, OUTPUT = 2;
    private static final String POWER_BUTTON = "lifeRun";
    private static final String MODE_BUTTON = "lifeMode";
    private static final String STRUCTURE_BUTTON = "lifeStructureCheck";
    private static final String OPERATION_TAB = "lifeOperationTab";
    private static final String BOARD_TAB = "lifeBoardTab";
    private static final String LINEAGE_TAB = "lifeLineageTab";
    private static final String SETTLEMENT_TAB = "lifeSettlementTab";
    private static final int[][] GLIDER = { { -9, -10 }, { -8, -9 }, { -10, -8 }, { -9, -8 }, { -8, -8 } };
    private static final int GENERATIONS = 28;
    private static final int GENERATION_TICKS = 10;
    private static final long TOTAL_EU = 21L * 21 * 1200 * 32;
    private static final String LV_WORLD_SCREENSHOT = "life-generator-lv-world.png";
    private static final String MV_WORLD_SCREENSHOT = "life-generator-mv-world.png";
    private static final String OPERATION_SCREENSHOT = "life-generator-operation.png";
    private static final String ACTIVE_SCREENSHOT = "life-generator-active.png";
    private static final String BOARD_SMALL_SCREENSHOT = "life-generator-board-small.png";
    private static final String LINEAGE_SCREENSHOT = "life-generator-lineage.png";
    private static final long LINEAGE_VISIBILITY_NANOS = 300_000_000L;
    private static final String WINDOW_HANDLE = "lifeWindowHandle";
    private static final String ROUTE_VIEWPORT = "lifeLineageViewport";
    private static final float TRANSFORM_TOLERANCE = 0.01f;
    private static final String SETTLED_SCREENSHOT = "life-generator-settled.png";
    private static final String SETTLED_SCALE_3_SCREENSHOT = "life-generator-settled-scale-3.png";

    private final StringBuilder report = new StringBuilder();
    private LifeGeneratorController generator;
    private BaseMetaTileEntity controller;
    private BaseMetaTileEntity input;
    private BaseMetaTileEntity output;
    private BigInteger initialBalance;
    private Object cofhLoginListener;
    private Stage stage = Stage.REJECT_SOLID_STEEL_PERIMETER;
    private int stageTicks;
    private long seededAt = -1;
    private long uninterruptedSeededAt = -1;
    private int observedLvGeneration;
    private int lvTransitions;
    private int pausedGeneration = -1;
    private int menuTicks;
    private int screenshotFrames;
    private int liveLineageTransitions;
    private int latestLineageGeneration = -1;
    private long latestLineageAt;
    private boolean windowInputRequested;
    private float testedWindowZoom;
    private boolean boardWindowReset;
    private float smallerBoardZoom;
    private boolean routeZoomRequested;
    private boolean routeNavigationVerified;
    private float routeWindowZoom;
    private float routeWindowX;
    private float routeWindowY;
    private volatile LifeGeneratorLineage serverLineage = LifeGeneratorLineage.EMPTY;
    private boolean launched;
    private volatile boolean finished;
    private volatile String queuedButton;
    private volatile Throwable failure;
    private volatile String screenshot;
    private volatile boolean captured;
    private volatile boolean reopenAtScaleThree;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean("gtnr.life.generator.qa")) FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || failure != null || finished || !GregTechAPI.sFullLoadFinished) return;
        var players = MinecraftServer.getServer()
            .getConfigurationManager().playerEntityList;
        if (players.isEmpty()) return;
        var player = (EntityPlayerMP) players.get(0);
        try {
            if (generator == null) {
                prepare(player);
                return;
            }
            if (++stageTicks > 480)
                throw new AssertionError("Timed out during stage " + stage + ": " + generator.getStatusKey());
            switch (stage) {
                case REJECT_SOLID_STEEL_PERIMETER -> {
                    if (controller.getTimer() <= 20) return;
                    require(
                        !generator.checkStructure(true, controller) && generator.getPerimeterTier() == -1,
                        "An otherwise native LV perimeter rejects a single Solid Steel block");
                    placeBlock(player.worldObj, MIXED_SHELL_X, Y, MIXED_SHELL_Z, ItemList.Casing_MV.get(1));
                    advance(Stage.REJECT_MIXED_PERIMETER);
                }
                case REJECT_MIXED_PERIMETER -> {
                    require(
                        !generator.checkStructure(true, controller) && generator.getPerimeterTier() == -1,
                        "An otherwise valid perimeter rejects a single mismatched casing tier");
                    placeBlock(player.worldObj, MIXED_SHELL_X, Y, MIXED_SHELL_Z, ItemList.Casing_LV.get(1));
                    generator.setStructureUpdateTime(1);
                    advance(Stage.OPEN);
                }
                case OPEN -> {
                    if (!generator.mMachine || generator.getStructureUpdateTime() >= -24) return;
                    require(generator.getPerimeterTier() == 1, "The uniform LV perimeter supplies the LV multiplier");
                    require(
                        generator.getPerimeterTextureId() == Casings.LVMachineCasing.getTextureId(),
                        "The uniform LV perimeter selects its native LV appearance");
                    require(generator.getMachineMode() == INPUT, "A new generator starts in Input mode");
                    require(generator.onRightclick(controller, player), "Formed multiblock opened its native GUI");
                    click(STRUCTURE_BUTTON, Stage.RECHECK_STRUCTURE);
                }
                case RECHECK_STRUCTURE -> {
                    // The native button sets the update countdown to one, so the next tile tick checks at zero.
                    if (queuedButton != null || generator.getStructureUpdateTime() < -3) return;
                    require(
                        generator.mMachine,
                        "The native structure button triggered a fresh check of the formed machine");
                    click(POWER_BUTTON, Stage.CAPTURE);
                }
                case CAPTURE -> {
                    if (!clicked() || outputFlowers() == 0) return;
                    require(
                        generator.getSeedCount() == GLIDER.length && generator.getPerimeterTier() == 1,
                        "Input recorded only the five planted Dandelifeons under an LV shell");
                    require(
                        outputFlowers() == GLIDER.length && outputCellBlocks() == 0,
                        "Capture returned each original Dandelifeon, without issuing Cellular Blocks");
                    for (int[] pos : GLIDER) {
                        if (LifeGeneratorFlowers.isPlanted(player.worldObj, pos[0], Y, pos[1]))
                            throw new AssertionError("A captured flower was left in the world");
                    }
                    require(otherFlowerPresent(player.worldObj), "Input left the other Botania flower in the arena");
                    moveReturnsToInput(LifeGeneratorFlowers::matches);
                    click(MODE_BUTTON, Stage.SELECT_RUN);
                }
                case SELECT_RUN -> {
                    if (generator.getMachineMode() != RUN) return;
                    ItemStack stack = input.getStackInSlot(0);
                    require(
                        !generator.isRunningEnabled() && stack != null && stack.stackSize == GLIDER.length,
                        "Selecting Run by itself leaves the input items untouched");
                    click(POWER_BUTTON, Stage.REJECT_CAPTURED_FLOWER);
                }
                case REJECT_CAPTURED_FLOWER -> {
                    if (!clicked() || !generator.getStatusKey()
                        .endsWith(".input")) return;
                    checkRejectedInput(
                        LifeGeneratorFlowers::matches,
                        "Running leaves the captured Dandelifeons untouched");
                    input.setInventorySlotContents(0, otherFlower(GLIDER.length));
                    advance(Stage.REJECT_WRONG_FLOWER);
                }
                case REJECT_WRONG_FLOWER -> {
                    if (!clicked() || !generator.getStatusKey()
                        .endsWith(".input")) return;
                    checkRejectedInput(
                        stack -> LibBlockNames.SUBTILE_ENDOFLAME.equals(ItemBlockSpecialFlower.getType(stack)),
                        "Running rejects another Botania species without consuming it");
                    screenshot = OPERATION_SCREENSHOT;
                    advance(Stage.OPERATION_SCREENSHOT);
                }
                case OPERATION_SCREENSHOT -> {
                    if (!captured) return;
                    report.append(
                        "The enlarged native window moved by its title and zoomed while preserving visible controls\n");
                    captured = false;
                    fillCellInput();
                    advance(Stage.START);
                }
                case START -> {
                    World world = player.worldObj;
                    long tick = world.getTotalWorldTime();
                    if (seededAt < 0
                        && world.getBlock(GLIDER[0][0], Y, GLIDER[0][1]) instanceof BlockLifeGeneratorCell cell) {
                        seededAt = tick;
                        var bounds = cell.getCollisionBoundingBoxFromPool(world, GLIDER[0][0], Y, GLIDER[0][1]);
                        require(
                            cell.renderAsNormalBlock() && cell.getRenderType() == 0
                                && bounds != null
                                && bounds.maxX - bounds.minX == 1
                                && bounds.maxY - bounds.minY == 1
                                && bounds.maxZ - bounds.minZ == 1,
                            "The running cell is a native full-size rendered block");
                    }
                    if (generator.getGeneration() < 1) return;
                    require(
                        seededAt >= 0 && tick - seededAt == 10,
                        "The first generation advances after exactly ten ticks");
                    require(
                        generator.isRunningEnabled() && input.getStackInSlot(0) == null,
                        "Power in Run mode started a round and consumed one Cellular Block per recorded position");
                    int size = LifeGeneratorFrame.SIZE;
                    int otherFlowerIndex = (OTHER_FLOWER_Z + size / 2) * size + OTHER_FLOWER_X + size / 2;
                    require(
                        generator.getBoardFrame()
                            .cells()[otherFlowerIndex] < 0,
                        "The other Botania species appears on the live board as an obstacle");
                    screenshot = ACTIVE_SCREENSHOT;
                    click(BOARD_TAB, Stage.ACTIVE_SCREENSHOT);
                }
                case ACTIVE_SCREENSHOT -> {
                    if (!captured) return;
                    captured = false;
                    screenshot = BOARD_SMALL_SCREENSHOT;
                    advance(Stage.BOARD_SMALL_SCREENSHOT);
                }
                case BOARD_SMALL_SCREENSHOT -> {
                    if (!captured) return;
                    report.append(
                        "The 184×184 board remains centered in the full native panel at default and smaller window scales\n");
                    captured = false;
                    screenshot = LINEAGE_SCREENSHOT;
                    click(LINEAGE_TAB, Stage.LINEAGE_SCREENSHOT);
                }
                case LINEAGE_SCREENSHOT -> {
                    serverLineage = generator.getLineageHistory();
                    if (!captured) return;
                    report.append(
                        "The scrollable lineage route rendered actual ages, generations, cell sprites and ancestry edges\n");
                    report.append(
                        "The lineage followed at least two real server generations with no top browsing controls\n");
                    report.append(
                        "The route zooms at its pointer, pans and resets without moving or zooming the window\n");
                    report
                        .append("The lineage screenshot captures the route genuinely zoomed below its default scale\n");
                    click(OPERATION_TAB, Stage.OPERATION_AFTER_LINEAGE);
                }
                case OPERATION_AFTER_LINEAGE -> {
                    if (queuedButton != null) return;
                    click(POWER_BUTTON, Stage.PAUSE);
                }
                case PAUSE -> {
                    if (queuedButton != null || generator.isRunningEnabled()) return;
                    if (pausedGeneration < 0) {
                        pausedGeneration = generator.getGeneration();
                        stageTicks = 0;
                        verifyNbtRoundtrip(player.worldObj, RUN);
                        return;
                    }
                    if (stageTicks < 12) return;
                    require(
                        generator.getGeneration() == pausedGeneration,
                        "Power in Run mode paused the board without advancing it");
                    checkNativeProgress(player, 0, 0);
                    report.append("Native machine progress and active state clear on pause\n");
                    click(POWER_BUTTON, Stage.RESUME);
                }
                case RESUME -> {
                    if (!generator.isRunningEnabled() || generator.getGeneration() <= pausedGeneration) return;
                    require(
                        input.getStackInSlot(0) == null && outputReturnsEmpty(),
                        "Power in Run mode resumed the original round without an additional seed charge");
                    click(MODE_BUTTON, Stage.SELECT_OUTPUT);
                }
                case SELECT_OUTPUT -> {
                    if (generator.getMachineMode() != OUTPUT) return;
                    pausedGeneration = generator.getGeneration();
                    requirePausedStake("Selecting Output paused the live round and did not refund it");
                    verifyNbtRoundtrip(player.worldObj, OUTPUT);
                    click(MODE_BUTTON, Stage.CYCLE_INPUT);
                }
                case CYCLE_INPUT -> {
                    if (generator.getMachineMode() != INPUT) return;
                    requirePausedStake("Cycling from Output to Input left the paused round untouched");
                    click(MODE_BUTTON, Stage.CYCLE_RUN);
                }
                case CYCLE_RUN -> {
                    if (generator.getMachineMode() != RUN) return;
                    requirePausedStake("Cycling back to Run left power off and preserved the round");
                    click(MODE_BUTTON, Stage.ARM_OUTPUT);
                }
                case ARM_OUTPUT -> {
                    if (generator.getMachineMode() != OUTPUT) return;
                    requirePausedStake("Selecting Output again did not trigger an item return");
                    click(POWER_BUTTON, Stage.REFUND);
                }
                case REFUND -> {
                    if (!clicked() || outputCellBlocks() == 0) return;
                    require(
                        !generator.isRunningEnabled() && outputCellBlocks() == GLIDER.length
                            && outputFlowers() == 0
                            && generator.getPendingEnergy() == 0,
                        "Power in Output mode refunded exactly the current round's five Cellular Blocks");
                    click(POWER_BUTTON, Stage.REPEAT_REFUND);
                }
                case REPEAT_REFUND -> {
                    if (!clicked()) return;
                    require(
                        outputCellBlocks() == GLIDER.length && outputFlowers() == 0,
                        "A repeated Output action issued no additional Cellular Blocks");
                    moveReturnsToInput(LifeGeneratorFlowers::matchesCell);
                    click(MODE_BUTTON, Stage.NEXT_INPUT);
                }
                case NEXT_INPUT -> {
                    if (generator.getMachineMode() != INPUT) return;
                    click(MODE_BUTTON, Stage.NEXT_RUN);
                }
                case NEXT_RUN -> {
                    if (generator.getMachineMode() != RUN) return;
                    click(POWER_BUTTON, Stage.SETTLE);
                }
                case SETTLE -> {
                    if (!verifyUninterruptedCadence(player)) return;
                    var balance = WirelessNetworkManager.getUserEU(player.getUniqueID());
                    require(
                        lvTransitions == GENERATIONS,
                        "All 28 uninterrupted LV transitions occurred at ten-tick boundaries through settlement");
                    report.append("Native Waila progress matched each generation interval and cleared at settlement\n");
                    if (balance.equals(initialBalance))
                        throw new AssertionError("The LV settlement did not credit energy");
                    require(
                        balance.subtract(initialBalance)
                            .equals(BigInteger.valueOf(TOTAL_EU))
                            && generator.getLastRatedPower() == TOTAL_EU / (GENERATIONS * 10L),
                        "The glider credited the owner's wireless network and rated throughput exactly");
                    require(
                        outputReturnsEmpty() && input.getStackInSlot(0) == null,
                        "Successful settlement consumed the five Cellular Blocks without an item return");
                    captured = false;
                    screenshot = SETTLED_SCREENSHOT;
                    click(SETTLEMENT_TAB, Stage.SETTLED_SCREENSHOT);
                }
                case SETTLED_SCREENSHOT -> {
                    if (!captured) return;
                    // Wait for the complete first round before a world screenshot so the initial chunk meshes exist.
                    captured = false;
                    screenshot = LV_WORLD_SCREENSHOT;
                    advance(Stage.LV_TEXTURE_SCREENSHOT);
                }
                case LV_TEXTURE_SCREENSHOT -> {
                    if (!captured) return;
                    report.append(
                        "The client renders native LV on the controller and input bus against the physical LV border\n");
                    reopenAtScaleThree = true;
                    advance(Stage.REOPEN_SCALE_THREE);
                }
                case REOPEN_SCALE_THREE -> {
                    if (reopenAtScaleThree) return;
                    require(
                        generator.onRightclick(controller, player),
                        "The settled native GUI reopened after changing language and scale");
                    captured = false;
                    screenshot = SETTLED_SCALE_3_SCREENSHOT;
                    click(SETTLEMENT_TAB, Stage.SCALE_THREE_SCREENSHOT);
                }
                case SCALE_THREE_SCREENSHOT -> {
                    if (!captured) return;
                    report.append("The full-size Settlement page opened and fit at effective GUI scales 2 and 3\n");
                    click(OPERATION_TAB, Stage.OPERATION_AFTER_SETTLEMENT);
                }
                case OPERATION_AFTER_SETTLEMENT -> {
                    if (queuedButton != null) return;
                    click(MODE_BUTTON, Stage.SELECT_OUTPUT_AFTER_SETTLEMENT);
                }
                case SELECT_OUTPUT_AFTER_SETTLEMENT -> {
                    if (generator.getMachineMode() != OUTPUT) return;
                    click(POWER_BUTTON, Stage.REFUND_AFTER_SETTLEMENT);
                }
                case REFUND_AFTER_SETTLEMENT -> {
                    if (!clicked()) return;
                    require(
                        generator.getPendingEnergy() == 0 && WirelessNetworkManager.getUserEU(player.getUniqueID())
                            .subtract(initialBalance)
                            .equals(BigInteger.valueOf(TOTAL_EU)),
                        "Settled wireless energy was credited exactly once");
                    require(
                        outputReturnsEmpty(),
                        "Power in Output mode after settlement cannot refund committed cells");
                    require(
                        player.worldObj.getBlock(7, Y, -7) == Blocks.obsidian && otherFlowerPresent(player.worldObj),
                        "Capture, runtime updates and cleanup preserve unrelated blocks and Botania flowers");
                    replacePerimeter(player.worldObj, ItemList.Casing_MV.get(1));
                    generator.setStructureUpdateTime(1);
                    fillCellInput();
                    click(MODE_BUTTON, Stage.MV_SELECT_INPUT);
                }
                case MV_SELECT_INPUT -> {
                    if (!generator.mMachine || generator.getPerimeterTier() != 2 || generator.getMachineMode() != INPUT)
                        return;
                    require(
                        generator.getSeedCount() == GLIDER.length,
                        "Reforming with MV preserves the recorded pattern");
                    click(MODE_BUTTON, Stage.MV_SELECT_RUN);
                }
                case MV_SELECT_RUN -> {
                    if (generator.getMachineMode() != RUN) return;
                    click(POWER_BUTTON, Stage.MV_SETTLE);
                }
                case MV_SETTLE -> {
                    BigInteger afterLv = initialBalance.add(BigInteger.valueOf(TOTAL_EU));
                    BigInteger balance = WirelessNetworkManager.getUserEU(player.getUniqueID());
                    if (balance.equals(afterLv)) return;
                    require(
                        balance.subtract(afterLv)
                            .equals(BigInteger.valueOf(TOTAL_EU * 4))
                            && generator.getLastSettledEnergy() == TOTAL_EU * 4
                            && generator.getLastRatedPower() == TOTAL_EU * 4 / (GENERATIONS * 10L)
                            && generator.getLastSettledGeneration() == GENERATIONS,
                        "The same five Cellular Blocks under MV settled on the same generation for exactly four times LV energy");
                    require(
                        outputReturnsEmpty() && input.getStackInSlot(0) == null && otherFlowerPresent(player.worldObj),
                        "The MV round consumed the same five Cellular Blocks and preserved the foreign flower");
                    require(
                        generator.getPerimeterTextureId() == Casings.MVMachineCasing.getTextureId(),
                        "The re-formed MV perimeter selects the actual MV appearance");
                    captured = false;
                    screenshot = MV_WORLD_SCREENSHOT;
                    advance(Stage.MV_TEXTURE_SCREENSHOT);
                }
                case MV_TEXTURE_SCREENSHOT -> {
                    if (!captured) return;
                    report.append("The same client controller and input bus switch to the native MV border texture\n");
                    generator.setMachineMode(INPUT);
                    placeFlower(player, GLIDER[0][0], GLIDER[0][1], LifeGeneratorFlowers.seed());
                    generator.activateMode(player, true);
                    require(
                        generator.getSeedCount() == 1 && outputFlowers() == 1 && outputCellBlocks() == 0,
                        "Capturing again after a Cellular Block round returns the newly planted Dandelifeon");
                    finish(null);
                }
            }
        } catch (Throwable error) {
            failure = error;
        }
    }

    private boolean verifyUninterruptedCadence(EntityPlayerMP player) {
        World world = player.worldObj;
        long tick = world.getTotalWorldTime();
        int generation = generator.getGeneration();
        if (uninterruptedSeededAt < 0) {
            if (generation != 0 || !(world.getBlock(GLIDER[0][0], Y, GLIDER[0][1]) instanceof BlockLifeGeneratorCell))
                return false;
            uninterruptedSeededAt = tick;
        }
        long elapsed = tick - uninterruptedSeededAt;
        if (generation != elapsed / GENERATION_TICKS || generation > GENERATIONS)
            throw new AssertionError("LV cadence at tick " + elapsed + " showed generation " + generation);
        if (generation != observedLvGeneration) {
            observedLvGeneration = generation;
            lvTransitions++;
        }
        boolean settled = generation == GENERATIONS;
        checkNativeProgress(player, settled ? 0 : (int) (elapsed % GENERATION_TICKS), settled ? 0 : GENERATION_TICKS);
        return settled;
    }

    private void checkNativeProgress(EntityPlayerMP player, int progress, int duration) {
        NBTTagCompound preview = new NBTTagCompound();
        controller.getWailaNBTData(
            player,
            controller,
            preview,
            player.worldObj,
            controller.getXCoord(),
            controller.getYCoord(),
            controller.getZCoord());
        int displayedProgress = preview.getInteger("progress");
        int displayedDuration = preview.getInteger("maxProgress");
        if (displayedProgress != progress || displayedDuration != duration || controller.isActive() != (duration > 0))
            throw new AssertionError(
                "Expected native progress " + progress
                    + "/"
                    + duration
                    + ", saw "
                    + displayedProgress
                    + "/"
                    + displayedDuration
                    + " (active: "
                    + controller.isActive()
                    + ")");
    }

    private void prepare(EntityPlayerMP player) {
        if (cofhLoginListener != null) FMLCommonHandler.instance()
            .bus()
            .register(cofhLoginListener);
        initialBalance = WirelessNetworkManager.getUserEU(player.getUniqueID());
        var controllerStack = GTNRItemList.LifeGenerator.get(1);
        verifyControllerRecipe(controllerStack);
        World world = player.worldObj;
        for (int chunkX = -1; chunkX <= 0; chunkX++) {
            for (int chunkZ = -1; chunkZ <= 0; chunkZ++) world.getChunkFromChunkCoords(chunkX, chunkZ);
        }
        player.capabilities.allowFlying = true;
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.playerNetServerHandler.setPlayerLocation(0.5, Y + 2, -4.5, 0, 24);
        world.setWorldTime(6000);

        ItemList[] hatches = { ItemList.Hatch_Input_Bus_LV, ItemList.Hatch_Output_Bus_LV, ItemList.Hatch_Maintenance };
        BaseMetaTileEntity[] tiles = new BaseMetaTileEntity[hatches.length];
        String[][] shape = MultiblockStructureLoader.load("life_generator");
        int hatch = 0;
        for (int layer = 0; layer < shape.length; layer++) {
            for (int row = 0; row < shape[layer].length; row++) {
                for (int col = 0; col < shape[layer][row].length(); col++) {
                    int x = col - 13;
                    int y = Y + 1 - layer;
                    int z = row - 13;
                    switch (shape[layer][row].charAt(col)) {
                        case 'A' -> placeBlock(world, x, y, z, ItemList.Casing_LV.get(1));
                        case 'S' -> world.setBlock(x, y, z, Blocks.dirt, 0, 3);
                        case 'B' -> {
                            if (hatch < hatches.length) {
                                tiles[hatch] = placeMachine(world, x, y, z, hatches[hatch].get(1));
                                hatch++;
                            } else placeBlock(world, x, y, z, ItemList.Casing_LV.get(1));
                        }
                        case '~' -> controller = placeMachine(world, x, y, z, controllerStack);
                        default -> {}
                    }
                }
            }
        }
        input = tiles[0];
        output = tiles[1];
        controller.setOwnerName(player.getCommandSenderName());
        controller.setOwnerUuid(player.getUniqueID());
        generator = (LifeGeneratorController) controller.getMetaTileEntity();
        generator.fixAllIssues();
        placeBlock(world, MIXED_SHELL_X, Y, MIXED_SHELL_Z, ItemList.Casing_SolidSteel.get(1));
        for (int[] pos : GLIDER) placeFlower(player, pos[0], pos[1], LifeGeneratorFlowers.seed());
        placeFlower(player, OTHER_FLOWER_X, OTHER_FLOWER_Z, otherFlower(1));
        world.setBlock(7, Y, -7, Blocks.obsidian, 0, 3);
    }

    private static void replacePerimeter(World world, ItemStack casing) {
        String[][] shape = MultiblockStructureLoader.load("life_generator");
        for (int layer = 0; layer < shape.length; layer++) {
            for (int row = 0; row < shape[layer].length; row++) {
                String line = shape[layer][row];
                for (int col = 0; col < line.length(); col++) {
                    char symbol = line.charAt(col);
                    if (symbol != 'A' && symbol != 'B') continue;
                    int x = col - 13;
                    int y = Y + 1 - layer;
                    int z = row - 13;
                    if (symbol == 'B' && world.getTileEntity(x, y, z) instanceof BaseMetaTileEntity) continue;
                    placeBlock(world, x, y, z, casing);
                }
            }
        }
    }

    private void verifyControllerRecipe(ItemStack controllerStack) {
        var assembler = RecipeMaps.assemblerRecipes;
        var recipe = assembler.getAllRecipes()
            .stream()
            .filter(
                candidate -> Arrays.stream(candidate.mOutputs)
                    .anyMatch(stack -> GTUtility.areStacksEqual(stack, controllerStack)))
            .findFirst()
            .orElseThrow(() -> new AssertionError("Missing Life Generator assembler recipe"));
        var solder = Materials.SolderingAlloy.getMolten(576);
        require(
            recipe.mEUt == TierEU.RECIPE_HV && recipe.mInputs.length == 9
                && recipe.mFluidInputs.length == 1
                && recipe.mFluidInputs[0].isFluidStackIdentical(solder),
            "The controller recipe runs at HV with nine item inputs and 576 mB of soldering alloy");

        var inputs = Arrays.stream(recipe.mInputs)
            .map(ItemStack::copy)
            .toArray(ItemStack[]::new);
        int flowerSlot = 0;
        while (flowerSlot < inputs.length && !LifeGeneratorFlowers.matches(inputs[flowerSlot])) flowerSlot++;
        require(
            flowerSlot < inputs.length && inputs[flowerSlot].stackSize == 8,
            "The assembly recipe consumes eight Dandelifeons");
        require(
            assembler.findRecipeQuery()
                .items(inputs)
                .fluids(solder)
                .find() == recipe,
            "The native assembler lookup accepts the complete HV recipe");
        inputs[flowerSlot].stackSize = 7;
        require(
            assembler.findRecipeQuery()
                .items(inputs)
                .fluids(solder)
                .find() != recipe,
            "Seven Dandelifeons cannot assemble the controller");
        inputs[flowerSlot] = GTUtility.copyAmount(8, ItemBlockSpecialFlower.ofType(LibBlockNames.SUBTILE_ENDOFLAME));
        require(
            assembler.findRecipeQuery()
                .items(inputs)
                .fluids(solder)
                .find() != recipe,
            "Another Botania flower cannot substitute for Dandelifeon");
    }

    private void verifyNbtRoundtrip(World world, int expectedMode) {
        NBTTagCompound tileTag = new NBTTagCompound();
        controller.writeToNBT(tileTag);
        var restoredTile = new BaseMetaTileEntity();
        restoredTile.setWorldObj(world);
        restoredTile.readFromNBT(tileTag);
        require(
            restoredTile.getMetaTileEntity() instanceof LifeGeneratorController,
            "The saved tile restores the registered generator controller");
        var restored = (LifeGeneratorController) restoredTile.getMetaTileEntity();
        NBTTagCompound live = new NBTTagCompound();
        NBTTagCompound copy = new NBTTagCompound();
        generator.saveNBTData(live);
        restored.saveNBTData(copy);
        require(
            live.getCompoundTag("lifeGenerator")
                .equals(copy.getCompoundTag("lifeGenerator")) && !restored.isRunningEnabled()
                && restored.getGeneration() == pausedGeneration
                && restored.getMachineMode() == expectedMode,
            "A paused round reloads with the same mode, board, stake and progress");
        var originalHistory = generator.getLineageHistory()
            .frames()
            .stream()
            .map(frame -> frame.generation())
            .toList();
        var restoredHistory = restored.getLineageHistory()
            .frames()
            .stream()
            .map(frame -> frame.generation())
            .toList();
        require(
            originalHistory.size() == 6 && originalHistory.get(0) == pausedGeneration - 5
                && originalHistory.get(5) == pausedGeneration
                && restoredHistory.equals(originalHistory),
            "The six consecutive rendered generations survive a paused round reload");
        if (expectedMode == RUN) verifyLegacyFuelMigration(restored, live);
    }

    private void verifyLegacyFuelMigration(LifeGeneratorController detached, NBTTagCompound current) {
        var legacy = (NBTTagCompound) current.copy();
        var oldState = legacy.getCompoundTag("lifeGenerator");
        require(
            oldState.hasKey("returnsFlowers") && !oldState.getBoolean("returnsFlowers"),
            "Native Cellular Block stakes save an explicit non-flower refund type");
        oldState.removeTag("returnsFlowers");
        detached.loadNBTData(legacy);
        var migratedFlowers = new NBTTagCompound();
        detached.saveNBTData(migratedFlowers);
        var flowerState = migratedFlowers.getCompoundTag("lifeGenerator");
        require(
            flowerState.getBoolean("returnsFlowers") && flowerState.getInteger("invested") == GLIDER.length
                && flowerState.getLong("round") == oldState.getLong("round")
                && !flowerState.getBoolean("cancel"),
            "A pre-Cellular-Block round retains its original Dandelifeon stake on load");

        oldState.removeTag("roundTier");
        oldState.setInteger("tier", 1);
        detached.loadNBTData(legacy);
        var migrated = new NBTTagCompound();
        detached.saveNBTData(migrated);
        var newState = migrated.getCompoundTag("lifeGenerator");
        require(
            newState.getInteger("legacyReturnTier") == 1 && newState.getBoolean("cancel")
                && newState.getInteger("invested") == GLIDER.length
                && !detached.isRunningEnabled(),
            "An older active round migrates to cancellation with its original LV casing stake");
    }

    private static void placeFlower(EntityPlayerMP player, int x, int z, ItemStack stack) {
        if (stack == null || !(stack.getItem() instanceof ItemBlockSpecialFlower flower)
            || !flower.placeBlockAt(
                stack,
                player,
                player.worldObj,
                x,
                Y,
                z,
                ForgeDirection.UP.ordinal(),
                0.5f,
                0.5f,
                0.5f,
                stack.getItemDamage()))
            throw new AssertionError("Cannot plant Botania flower at " + x + ", " + z);
    }

    private static ItemStack otherFlower(int count) {
        ItemStack stack = ItemBlockSpecialFlower.ofType(LibBlockNames.SUBTILE_ENDOFLAME);
        stack.stackSize = count;
        return stack;
    }

    private static void placeBlock(World world, int x, int y, int z, ItemStack stack) {
        world.setBlock(x, y, z, Block.getBlockFromItem(stack.getItem()), stack.getItemDamage(), 3);
    }

    private static boolean otherFlowerPresent(World world) {
        return world.getTileEntity(OTHER_FLOWER_X, Y, OTHER_FLOWER_Z) instanceof TileSpecialFlower flower
            && LibBlockNames.SUBTILE_ENDOFLAME.equals(flower.subTileName);
    }

    private static BaseMetaTileEntity placeMachine(World world, int x, int y, int z, ItemStack stack) {
        world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        tile.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        tile.setFrontFacing(ForgeDirection.NORTH);
        return tile;
    }

    private int outputFlowers() {
        return countOutput(LifeGeneratorFlowers::matches);
    }

    private int outputCellBlocks() {
        return countOutput(LifeGeneratorFlowers::matchesCell);
    }

    private boolean outputReturnsEmpty() {
        return outputFlowers() == 0 && outputCellBlocks() == 0;
    }

    private int countOutput(Predicate<ItemStack> matches) {
        int count = 0;
        for (int slot = 0; slot < output.getSizeInventory(); slot++) {
            ItemStack stack = output.getStackInSlot(slot);
            if (stack != null && matches.test(stack)) count += stack.stackSize;
        }
        return count;
    }

    private void moveReturnsToInput(Predicate<ItemStack> matches) {
        ItemStack transferred = null;
        for (int slot = 0; slot < output.getSizeInventory(); slot++) {
            ItemStack stack = output.getStackInSlot(slot);
            if (stack == null || !matches.test(stack)) continue;
            if (transferred == null) transferred = stack.copy();
            else transferred.stackSize += stack.stackSize;
            output.setInventorySlotContents(slot, null);
        }
        if (transferred == null) throw new AssertionError("No returned items to move into the test input slot");
        input.setInventorySlotContents(0, transferred);
    }

    private void checkRejectedInput(Predicate<ItemStack> matches, String message) {
        ItemStack supplied = input.getStackInSlot(0);
        require(
            supplied != null && supplied.stackSize == GLIDER.length
                && matches.test(supplied)
                && generator.getGeneration() == 0
                && generator.getPendingReturn() == 0
                && outputReturnsEmpty(),
            message);
    }

    private void fillCellInput() {
        ItemStack cells = LifeGeneratorFlowers.cell();
        if (!LifeGeneratorFlowers.matchesCell(cells)) throw new AssertionError("Missing Botania Cellular Block");
        cells.stackSize = GLIDER.length;
        input.setInventorySlotContents(0, cells);
    }

    private boolean clicked() {
        return queuedButton == null && stageTicks >= 20;
    }

    private void requirePausedStake(String message) {
        require(
            !generator.isRunningEnabled() && generator.getGeneration() == pausedGeneration
                && input.getStackInSlot(0) == null
                && outputReturnsEmpty()
                && generator.getPendingReturn() == 0,
            message);
    }

    private void click(String button, Stage next) {
        queuedButton = button;
        advance(next);
    }

    private void advance(Stage next) {
        stage = next;
        stageTicks = 0;
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        var mc = Minecraft.getMinecraft();
        try {
            if (failure != null) {
                finish(failure);
            } else if (!launched && mc.theWorld == null && mc.currentScreen != null && ++menuTicks > 60) {
                launched = true;
                mc.gameSettings.pauseOnLostFocus = false;
                mc.gameSettings.setSoundLevel(SoundCategory.MASTER, 0);
                if (Loader.isModLoaded("CoFHCore")) {
                    // Avoid CoFH's shared ore dictionary rebuild racing the integrated client at login.
                    cofhLoginListener = Class.forName("cofh.core.util.FMLEventHandler")
                        .getField("instance")
                        .get(null);
                    FMLCommonHandler.instance()
                        .bus()
                        .unregister(cofhLoginListener);
                }
                mc.launchIntegratedServer(
                    "life-generator-" + System.currentTimeMillis(),
                    "Life Generator QA",
                    new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            }
            if (isWorldScreenshot(screenshot)) {
                if (mc.thePlayer != null && mc.currentScreen != null) mc.thePlayer.closeScreen();
                mc.gameSettings.hideGUI = true;
            } else {
                mc.gameSettings.hideGUI = false;
            }
            if (reopenAtScaleThree) {
                setScaleThree(mc);
                reopenAtScaleThree = false;
            }
            String action = queuedButton;
            var screen = ModularScreen.getCurrent();
            if (action == null || screen == null) return;
            var widget = findWidget(screen.getMainPanel(), action);
            if (widget == null || !widget.areAncestorsEnabled()) return;
            if (POWER_BUTTON.equals(action) || STRUCTURE_BUTTON.equals(action) || MODE_BUTTON.equals(action)) {
                var resolution = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
                checkLayout(screen, resolution, mc.gameSettings.guiScale);
            }
            if (!(widget instanceof PageButton tab && tab.isActive())) {
                if (!(widget instanceof Interactable control)
                    || control.onMousePressed(0) != Interactable.Result.SUCCESS)
                    throw new AssertionError("Could not click " + action);
            }
            queuedButton = null;
        } catch (Throwable error) {
            finish(error);
        }
    }

    private static IWidget findWidget(IWidget root, String name) {
        if (root.isName(name)) return root;
        for (IWidget child : root.getChildren()) {
            var widget = findWidget(child, name);
            if (widget != null) return widget;
        }
        return null;
    }

    private static void setScaleThree(Minecraft mc) {
        mc.thePlayer.closeScreen();
        // Minecraft rounds odd GUI scales down when the Unicode font is active.
        var languages = mc.getLanguageManager();
        var english = languages.getLanguages()
            .stream()
            .filter(
                language -> language.getLanguageCode()
                    .equals("en_US"))
            .findFirst()
            .orElseThrow();
        languages.setCurrentLanguage(english);
        mc.gameSettings.language = english.getLanguageCode();
        mc.gameSettings.forceUnicodeFont = false;
        mc.refreshResources();
        mc.fontRenderer.setUnicodeFlag(languages.isCurrentLocaleUnicode());
        mc.fontRenderer.setBidiFlag(languages.isCurrentLanguageBidirectional());
        mc.gameSettings.guiScale = 3;
    }

    private static void checkLayout(ModularScreen screen, ScaledResolution resolution, int expectedScale) {
        if (resolution.getScaleFactor() != expectedScale)
            throw new AssertionError("Expected GUI scale " + expectedScale + ", got " + resolution.getScaleFactor());
        var panel = screen.getMainPanel();
        var bounds = panel.getArea();
        if (bounds.width < 328 || bounds.height < 216)
            throw new AssertionError("The machine panel lost its enlarged native geometry");
        LifeGeneratorPanel window = windowHandle(panel);
        checkScreenBounds(
            window.getVisualX(),
            window.getVisualY(),
            window.getWindowWidth() * window.getZoom(),
            window.getWindowHeight() * window.getZoom(),
            resolution,
            "The transformed machine window");
        if (findWidget(panel, "lifeCapture") != null || findWidget(panel, "lifeAbort") != null)
            throw new AssertionError("The GUI still has separate Capture or Abort controls");
        for (String name : new String[] { OPERATION_TAB, BOARD_TAB, LINEAGE_TAB, SETTLEMENT_TAB }) {
            var tab = findWidget(panel, name);
            if (!(tab instanceof PageButton) || !tab.areAncestorsEnabled())
                throw new AssertionError("Missing visible tab " + name + " at GUI scale " + expectedScale);
            var area = tab.getArea();
            if (area.width <= 0 || area.height <= 0) throw new AssertionError("Tab has no size: " + name);
            checkScreenBounds(
                screenX(window, panel, area.x),
                screenY(window, panel, area.y),
                area.width * window.getZoom(),
                area.height * window.getZoom(),
                resolution,
                "Tab " + name);
        }
        var activePage = currentPage(panel);
        var area = activePage.getArea();
        if (!activePage.areAncestorsEnabled() || area.width < bounds.width - 8 || area.height < bounds.height - 8)
            throw new AssertionError("The selected tab does not use the full machine panel");
        if (((PageButton) findWidget(panel, OPERATION_TAB)).isActive()) {
            if (!activePage.isName("lifeOperation") || !hasVisibleSlots(activePage))
                throw new AssertionError("Operation must show the native inventory");
            if (!(findWidget(activePage, "lifeSeedIcon") instanceof ItemDisplayWidget icon)
                || !icon.areAncestorsEnabled()
                || !LifeGeneratorFlowers.matchesCell(icon.getStackForRecipeViewer()))
                throw new AssertionError("Operation must show a read-only Botania Cellular Block item display");
            checkControl(panel, POWER_BUTTON, ToggleButton.class, expectedScale);
            checkControl(panel, STRUCTURE_BUTTON, ToggleButton.class, expectedScale);
            var selector = checkControl(panel, MODE_BUTTON, CycleButtonWidget.class, expectedScale);
            if (countModeSelectors(activePage) != 1 || selector.getArea().x != bounds.x + 8
                || selector.getArea().width != 18
                || selector.getArea().height != 18)
                throw new AssertionError("Expected one standard mode selector in the left GT controls");
        } else if (hasVisibleSlots(panel) || visible(panel, POWER_BUTTON)
            || visible(panel, STRUCTURE_BUTTON)
            || visible(panel, MODE_BUTTON)) {
                throw new AssertionError("Detail panels must hide the native inventory and operation controls");
            }
    }

    private static LifeGeneratorPanel windowHandle(IWidget panel) {
        if (!(findWidget(panel, WINDOW_HANDLE) instanceof LifeGeneratorPanel window))
            throw new AssertionError("Missing machine window controls");
        return window;
    }

    private static float screenX(LifeGeneratorPanel window, IWidget panel, float nativeX) {
        return window.getVisualX() + (nativeX - panel.getArea().x) * window.getZoom();
    }

    private static float screenY(LifeGeneratorPanel window, IWidget panel, float nativeY) {
        return window.getVisualY() + (nativeY - panel.getArea().y) * window.getZoom();
    }

    private static void checkScreenBounds(float x, float y, float width, float height, ScaledResolution resolution,
        String name) {
        if (!Float.isFinite(x) || !Float.isFinite(y)
            || !(width > 0)
            || !(height > 0)
            || x < -1
            || y < -1
            || x + width > resolution.getScaledWidth() + 1
            || y + height > resolution.getScaledHeight() + 1)
            throw new AssertionError(name + " does not fit in the transformed GUI viewport");
    }

    private boolean verifyWindowInput(IWidget panel) {
        var window = windowHandle(panel);
        if (windowInputRequested) return Math.abs(window.getZoom() - testedWindowZoom) <= TRANSFORM_TOLERANCE;
        float initialZoom = window.getZoom();
        float initialX = window.getVisualX();
        float initialY = window.getVisualY();
        var grip = window.getArea();
        int x = Math.round(screenX(window, panel, grip.x + grip.width / 2f));
        int y = Math.round(screenY(window, panel, grip.y + grip.height / 2f));
        dragInFixture(window, window, x, y, 18, 12);
        if (Math.abs(window.getVisualX() - initialX - 18) > 2 || Math.abs(window.getVisualY() - initialY - 12) > 2)
            throw new AssertionError("Dragging the title did not move the native window with the pointer");
        if (!window.zoomBy(1.15f, x + 18, y + 12) || window.getTargetZoom() <= initialZoom)
            throw new AssertionError("The title's zoom operation did not enlarge the window");
        testedWindowZoom = window.getTargetZoom();
        windowInputRequested = true;
        return false;
    }

    private boolean verifyRouteInput(IWidget panel, LifeGeneratorRouteViewport viewport) {
        if (routeNavigationVerified) return viewport.getTargetZoom() < 1f
            && Math.abs(viewport.getZoom() - viewport.getTargetZoom()) <= TRANSFORM_TOLERANCE;
        var window = windowHandle(panel);
        final int anchorX = 120, anchorY = 60;
        if (!routeZoomRequested) {
            if (Math.abs(viewport.getZoom() - 1f) > TRANSFORM_TOLERANCE || viewport.getScrollX() != 0
                || viewport.getScrollY() != 0)
                throw new AssertionError("The lineage viewport did not start at its natural view");
            routeWindowZoom = window.getZoom();
            routeWindowX = window.getVisualX();
            routeWindowY = window.getVisualY();
            viewport.zoomBy(1.2f, anchorX, anchorY);
            if (viewport.getTargetZoom() <= 1f)
                throw new AssertionError("The route zoom operation did not enlarge the canvas");
            routeZoomRequested = true;
            return false;
        }
        if (Math.abs(viewport.getZoom() - viewport.getTargetZoom()) > TRANSFORM_TOLERANCE) return false;
        float routeZoom = viewport.getZoom();
        int beforeX = viewport.getScrollX();
        int beforeY = viewport.getScrollY();
        if (Math.abs((beforeX + anchorX) / routeZoom - anchorX) > 2
            || Math.abs((beforeY + anchorY) / routeZoom - anchorY) > 2)
            throw new AssertionError("Lineage zoom did not retain the point under the pointer");
        var area = viewport.getArea();
        int x = Math.round(screenX(window, panel, area.x + anchorX));
        int y = Math.round(screenY(window, panel, area.y + anchorY));
        dragInFixture(viewport, viewport, x, y, -Math.round(20 * routeWindowZoom), -Math.round(32 * routeWindowZoom));
        if (Math.abs(viewport.getScrollX() - beforeX - 20) > 2 || Math.abs(viewport.getScrollY() - beforeY - 32) > 2)
            throw new AssertionError("Dragging the zoomed lineage did not pan its canvas in both directions");
        if (viewport.onMousePressed(2) != Interactable.Result.SUCCESS || viewport.getZoom() != 1f
            || viewport.getTargetZoom() != 1f
            || viewport.getScrollX() != 0
            || viewport.getScrollY() != 0)
            throw new AssertionError("Middle click did not restore the native route view");
        if (Math.abs(window.getZoom() - routeWindowZoom) > TRANSFORM_TOLERANCE
            || Math.abs(window.getVisualX() - routeWindowX) > TRANSFORM_TOLERANCE
            || Math.abs(window.getVisualY() - routeWindowY) > TRANSFORM_TOLERANCE)
            throw new AssertionError("Lineage interactions changed the machine window");
        viewport.zoomBy(1f / 1.2f, anchorX, anchorY);
        if (viewport.getTargetZoom() >= 1f - TRANSFORM_TOLERANCE)
            throw new AssertionError("The lineage route did not zoom out below its default");
        routeNavigationVerified = true;
        return false;
    }

    private static void dragInFixture(IWidget widget, Interactable action, int x, int y, int dx, int dy) {
        var context = widget.getContext();
        int previousX = context.getAbsMouseX(), previousY = context.getAbsMouseY();
        float partialTicks = context.getPartialTicks();
        var located = LocatedWidget.of(widget);
        located.applyMatrix(context);
        try {
            context.updateState(x, y, partialTicks);
            if (action.onMousePressed(0) != Interactable.Result.SUCCESS)
                throw new AssertionError("The drag affordance rejected a press on " + widget.getName());
            context.updateState(x + dx, y + dy, partialTicks);
            action.onMouseDrag(0, 100);
            action.onMouseRelease(0);
        } finally {
            located.unapplyMatrix(context);
            context.updateState(previousX, previousY, partialTicks);
        }
    }

    private static IWidget currentPage(IWidget panel) {
        if (!(findWidget(panel, "lifeDetailPages") instanceof PagedWidget<?>pages) || pages.getCurrentPage() == null)
            throw new AssertionError("Missing machine pages");
        return pages.getCurrentPage();
    }

    private static boolean visible(IWidget panel, String name) {
        var widget = findWidget(panel, name);
        return widget != null && widget.areAncestorsEnabled();
    }

    private static boolean hasVisibleSlots(IWidget widget) {
        if (!widget.isEnabled()) return false;
        if (widget instanceof ItemSlot) return true;
        for (IWidget child : widget.getChildren()) if (hasVisibleSlots(child)) return true;
        return false;
    }

    private static int countModeSelectors(IWidget widget) {
        int count = widget instanceof CycleButtonWidget ? 1 : 0;
        for (IWidget child : widget.getChildren()) count += countModeSelectors(child);
        return count;
    }

    private static IWidget checkControl(IWidget panel, String name, Class<?> type, int scale) {
        var button = findWidget(panel, name);
        if (!type.isInstance(button) || !button.areAncestorsEnabled())
            throw new AssertionError("Missing visible " + type.getSimpleName() + " " + name + " at GUI scale " + scale);
        var bounds = panel.getArea();
        var area = button.getArea();
        if (area.width <= 0 || area.height <= 0
            || area.x < bounds.x
            || area.y < bounds.y
            || area.x + area.width > bounds.x + bounds.width
            || area.y + area.height > bounds.y + bounds.height)
            throw new AssertionError("Action " + name + " extends outside the panel at GUI scale " + scale);
        return button;
    }

    private boolean screenshotPageReady(ModularScreen screen, String name) {
        var panel = screen.getMainPanel();
        String tabName = switch (name) {
            case OPERATION_SCREENSHOT -> OPERATION_TAB;
            case ACTIVE_SCREENSHOT, BOARD_SMALL_SCREENSHOT -> BOARD_TAB;
            case LINEAGE_SCREENSHOT -> LINEAGE_TAB;
            default -> SETTLEMENT_TAB;
        };
        if (!(findWidget(panel, tabName) instanceof PageButton tab) || !tab.isActive()) return false;
        IWidget page = currentPage(panel);
        if (OPERATION_TAB.equals(tabName)) return page.isName("lifeOperation") && verifyWindowInput(panel);
        if (SETTLEMENT_TAB.equals(tabName)) {
            var settlement = findWidget(page, "lifeSettlement");
            if (settlement == null || !settlement.areAncestorsEnabled())
                throw new AssertionError("Settlement page did not open");
            return findWidget(settlement, "lifeSettledTotal") instanceof TextWidget<?>total
                && total.areAncestorsEnabled()
                && total.getKey()
                    .get()
                    .equals(formatNumber(TOTAL_EU) + " EU");
        }
        if (BOARD_TAB.equals(tabName)) {
            if (!(findWidget(page, "lifeBoard") instanceof LifeGeneratorBoardWidget board)
                || !board.areAncestorsEnabled()) throw new AssertionError("The board page did not open");
            return board.getDisplayedGeneration() >= 1 && board.getDisplayedCellCount() == GLIDER.length
                && verifyBoardScale(panel, board, BOARD_SMALL_SCREENSHOT.equals(name));
        }
        if (!page.isName("lifeLineagePage")
            || !(findWidget(page, "lifeLineage") instanceof LifeGeneratorLineageWidget lineage)
            || !lineage.areAncestorsEnabled()) throw new AssertionError("The lineage page did not open");
        if (!(findWidget(page, ROUTE_VIEWPORT) instanceof LifeGeneratorRouteViewport viewport)
            || !viewport.areAncestorsEnabled()
            || lineage.getArea().height <= viewport.getArea().height)
            throw new AssertionError("The tall lineage route does not use a native scrolling viewport");
        for (String removed : new String[] { "lifeLineagePrevious", "lifeLineageNext", "lifeLineageFollow" }) {
            if (findWidget(panel, removed) != null)
                throw new AssertionError("Obsolete lineage header control is still present: " + removed);
        }
        return restoreWindowForLineage(panel) && verifyLiveLineage(page, lineage) && verifyRouteInput(panel, viewport);
    }

    private boolean verifyBoardScale(IWidget panel, LifeGeneratorBoardWidget board, boolean smaller) {
        var body = panel.getArea();
        var grid = board.getArea();
        if (grid.width != 184 || grid.height != 184
            || Math.abs(2 * (grid.x - body.x) + grid.width - body.width) > 1
            || Math.abs(2 * (grid.y - body.y) + grid.height - body.height) > 1)
            throw new AssertionError("The board is not exactly sized and centered within the native machine panel");
        var window = windowHandle(panel);
        if (!smaller) {
            if (!boardWindowReset) {
                if (window.onMousePressed(2) != Interactable.Result.SUCCESS)
                    throw new AssertionError("The default window could not be restored for the board");
                boardWindowReset = true;
                return false;
            }
            return Math.abs(window.getZoom() - 1f) <= TRANSFORM_TOLERANCE;
        }
        if (smallerBoardZoom == 0f) {
            resizeWindowAtCenter(window, 1f / 1.15f);
            smallerBoardZoom = window.getTargetZoom();
            if (smallerBoardZoom >= 1f - TRANSFORM_TOLERANCE)
                throw new AssertionError("The board window did not zoom out");
            return false;
        }
        return Math.abs(window.getZoom() - smallerBoardZoom) <= TRANSFORM_TOLERANCE;
    }

    private boolean restoreWindowForLineage(IWidget panel) {
        var window = windowHandle(panel);
        if (Math.abs(window.getTargetZoom() - testedWindowZoom) > TRANSFORM_TOLERANCE) {
            resizeWindowAtCenter(window, testedWindowZoom / window.getTargetZoom());
            return false;
        }
        return Math.abs(window.getZoom() - testedWindowZoom) <= TRANSFORM_TOLERANCE;
    }

    private static void resizeWindowAtCenter(LifeGeneratorPanel window, float multiplier) {
        int x = Math.round(window.getVisualX() + window.getWindowWidth() * window.getZoom() / 2);
        int y = Math.round(window.getVisualY() + window.getWindowHeight() * window.getZoom() / 2);
        if (!window.zoomBy(multiplier, x, y)) throw new AssertionError("Window zoom refused the requested step");
    }

    private boolean verifyLiveLineage(IWidget page, LifeGeneratorLineageWidget lineage) {
        int generation = lineage.getDisplayedGeneration();
        if (generation < 5 || lineage.getDisplayedLayerCount() < 3
            || lineage.getDisplayedLinkCount() == 0
            || lineage.getDisplayedOldestLinkCount() == 0
            || lineage.getDisplayedSurvivalLinkCount() == 0
            || lineage.getDisplayedCellSpriteCount() == 0
            || queuedButton != null) return false;
        var live = serverLineage;
        if (live.lastFrame()
            .generation() < generation) return false;
        if (generation < latestLineageGeneration)
            throw new AssertionError("The live lineage reverted to an older generation");
        checkLineageLabels(page, lineage, live);
        if (generation > latestLineageGeneration) {
            if (latestLineageGeneration >= 0) liveLineageTransitions++;
            latestLineageGeneration = generation;
            latestLineageAt = System.nanoTime();
        }
        return liveLineageTransitions >= 2 && System.nanoTime() - latestLineageAt >= LINEAGE_VISIBILITY_NANOS;
    }

    private static void checkLineageLabels(IWidget page, LifeGeneratorLineageWidget lineage,
        LifeGeneratorLineage source) {
        int generation = lineage.getDisplayedGeneration();
        int cell = lineage.getDisplayedFocusCell();
        int age = lineage.getDisplayedFocusAge();
        var frame = source.frames()
            .stream()
            .filter(candidate -> candidate.generation() == generation)
            .findFirst()
            .orElseThrow(() -> new AssertionError("No server lineage snapshot for generation " + generation));
        if (cell < 0 || age < 0 || frame.age(cell) != age)
            throw new AssertionError("Displayed cell age differs from the recorded generation snapshot");
        checkLineageText(page, "lifeLineageGeneration", "gtnr.gui.life_generator.generation", generation);
        checkLineageText(page, "lifeLineageAge", "gtnr.gui.life_generator.lineage_age", age);
    }

    private static void checkLineageText(IWidget page, String name, String key, int value) {
        String expected = StatCollector.translateToLocalFormatted(key, formatNumber(value));
        if (!(findWidget(page, name) instanceof TextWidget<?>label) || !label.areAncestorsEnabled()
            || !expected.equals(
                label.getKey()
                    .get()))
            throw new AssertionError("Lineage label " + name + " does not show " + expected);
    }

    private static boolean isWorldScreenshot(String name) {
        return LV_WORLD_SCREENSHOT.equals(name) || MV_WORLD_SCREENSHOT.equals(name);
    }

    private boolean worldTextureReady(Minecraft mc, String name) {
        if (mc.theWorld == null || mc.currentScreen != null || !mc.gameSettings.hideGUI) return false;
        World world = mc.theWorld;
        boolean lv = LV_WORLD_SCREENSHOT.equals(name);
        Casings material = lv ? Casings.LVMachineCasing : Casings.MVMachineCasing;
        int tier = lv ? 1 : 2;
        if (!(world.getTileEntity(0, Y, 0) instanceof BaseMetaTileEntity clientTile)
            || !(clientTile.getMetaTileEntity() instanceof LifeGeneratorController clientGenerator)
            || clientGenerator.getPerimeterTier() != tier
            || clientGenerator.getPerimeterTextureId() != material.getTextureId()) return false;
        if (world.getBlock(BACK_CASING_X, Y, BACK_CASING_Z) != material.getBlock()
            || world.getBlockMetadata(BACK_CASING_X, Y, BACK_CASING_Z) != material.getBlockMeta()) return false;

        var expected = Textures.BlockIcons.getCasingTextureForId(material.getTextureId());
        Block block = world.getBlock(0, Y, 0);
        var front = clientTile.getTexture(block, ForgeDirection.NORTH);
        var top = clientTile.getTexture(block, ForgeDirection.UP);
        if (clientTile.getFrontFacing() != ForgeDirection.NORTH || front.length < 2
            || front[0] != expected
            || top.length == 0
            || top[0] != expected) return false;

        int x = input.getXCoord(), y = input.getYCoord(), z = input.getZCoord();
        if (!(world.getTileEntity(x, y, z) instanceof BaseMetaTileEntity clientInput)) return false;
        var hatch = clientInput.getTexture(world.getBlock(x, y, z), ForgeDirection.UP);
        return hatch.length > 0 && hatch[0] == expected;
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished || screenshot == null) return;
        var mc = Minecraft.getMinecraft();
        try {
            String name = screenshot;
            if (isWorldScreenshot(name)) {
                if (!worldTextureReady(mc, name)) {
                    screenshotFrames = 0;
                    return;
                }
                if (++screenshotFrames < 30) return;
            } else {
                var screen = ModularScreen.getCurrent();
                int expectedScale = SETTLED_SCALE_3_SCREENSHOT.equals(name) ? 3 : 2;
                if (screen == null || mc.gameSettings.guiScale != expectedScale || ++screenshotFrames < 24) return;
                var resolution = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
                checkLayout(screen, resolution, expectedScale);
                if (!screenshotPageReady(screen, name)) return;
            }
            ScreenShotHelper
                .saveScreenshot(new File("."), name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            if (!Files.isRegularFile(Path.of("screenshots", name)))
                throw new AssertionError("Missing screenshot " + name);
            screenshotFrames = 0;
            screenshot = null;
            captured = true;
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
        FMLCommonHandler.instance()
            .exitJava(error == null ? 0 : 1, false);
    }

    private enum Stage {
        REJECT_SOLID_STEEL_PERIMETER,
        REJECT_MIXED_PERIMETER,
        OPEN,
        RECHECK_STRUCTURE,
        CAPTURE,
        SELECT_RUN,
        REJECT_CAPTURED_FLOWER,
        REJECT_WRONG_FLOWER,
        OPERATION_SCREENSHOT,
        START,
        ACTIVE_SCREENSHOT,
        BOARD_SMALL_SCREENSHOT,
        LINEAGE_SCREENSHOT,
        OPERATION_AFTER_LINEAGE,
        PAUSE,
        RESUME,
        SELECT_OUTPUT,
        CYCLE_INPUT,
        CYCLE_RUN,
        ARM_OUTPUT,
        REFUND,
        REPEAT_REFUND,
        NEXT_INPUT,
        NEXT_RUN,
        SETTLE,
        SETTLED_SCREENSHOT,
        LV_TEXTURE_SCREENSHOT,
        REOPEN_SCALE_THREE,
        SCALE_THREE_SCREENSHOT,
        OPERATION_AFTER_SETTLEMENT,
        SELECT_OUTPUT_AFTER_SETTLEMENT,
        REFUND_AFTER_SETTLEMENT,
        MV_SELECT_INPUT,
        MV_SELECT_RUN,
        MV_SETTLE,
        MV_TEXTURE_SCREENSHOT
    }

}
