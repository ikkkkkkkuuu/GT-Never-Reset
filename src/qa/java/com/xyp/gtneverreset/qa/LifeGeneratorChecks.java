package com.xyp.gtneverreset.qa;

import java.io.File;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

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
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.ToggleButton;
import com.xyp.gtneverreset.common.block.blocks.BlockLifeGeneratorCell;
import com.xyp.gtneverreset.common.machine.multiblock.LifeGeneratorController;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.TierEU;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTUtility;
import gregtech.common.misc.WirelessNetworkManager;

@Mod(modid = "lifegeneratorqa", name = "Life Generator QA", version = "1", dependencies = "after:gtneverreset")
public final class LifeGeneratorChecks {

    private static final int Y = 65;
    private static final int[][] GLIDER = { { -9, -10 }, { -8, -9 }, { -10, -8 }, { -9, -8 }, { -8, -8 } };
    private static final int GENERATIONS = 28;
    private static final long TOTAL_EU = 21L * 21 * 1200 * 32;
    private static final String ACTIVE_SCREENSHOT = "life-generator-active.png";
    private static final String SETTLED_SCREENSHOT = "life-generator-settled.png";
    private static final String SETTLED_SCALE_3_SCREENSHOT = "life-generator-settled-scale-3.png";

    private final StringBuilder report = new StringBuilder();
    private LifeGeneratorController generator;
    private BaseMetaTileEntity controller;
    private BaseMetaTileEntity input;
    private BaseMetaTileEntity output;
    private BigInteger initialBalance;
    private Object cofhLoginListener;
    private int stage;
    private int stageTicks;
    private long seededAt = -1;
    private int pausedGeneration = -1;
    private int menuTicks;
    private int screenshotFrames;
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
                case 0 -> {
                    if (!generator.mMachine || generator.getStructureUpdateTime() >= -24) return;
                    require(generator.onRightclick(controller, player), "Formed multiblock opened its native GUI");
                    queuedButton = "lifeStructureCheck";
                    advance();
                }
                case 1 -> {
                    // The native button sets the update countdown to one, so the next tile tick checks at zero.
                    if (queuedButton != null || generator.getStructureUpdateTime() < -3) return;
                    require(
                        generator.mMachine,
                        "The native structure button triggered a fresh check of the formed machine");
                    queuedButton = "lifeCapture";
                    advance();
                }
                case 2 -> {
                    if (!clicked()) return;
                    require(
                        generator.getSeedCount() == 0 && outputCasings() == 0,
                        "Mixed tiers leave the pattern and output unchanged");
                    require(
                        matchesCasing(player.worldObj, GLIDER[0], ItemList.Casing_MV),
                        "Rejected capture leaves the world untouched");
                    placeCasing(player.worldObj, GLIDER[0], ItemList.Casing_LV);
                    queuedButton = "lifeCapture";
                    advance();
                }
                case 3 -> {
                    if (!clicked() || outputCasings() == 0) return;
                    require(
                        generator.getSeedCount() == GLIDER.length && generator.getSeedTier() == 1,
                        "Capture remembered all five LV seed positions");
                    require(outputCasings() == GLIDER.length, "Capture returned each original casing once");
                    moveCasingsToInput();
                    queuedButton = "lifeRun";
                    advance();
                }
                case 4 -> {
                    World world = player.worldObj;
                    long tick = world.getTotalWorldTime();
                    if (seededAt < 0 && world.getBlock(GLIDER[0][0], Y, GLIDER[0][1]) instanceof BlockLifeGeneratorCell)
                        seededAt = tick;
                    if (generator.getGeneration() < 1) return;
                    require(
                        seededAt >= 0 && tick - seededAt == 10,
                        "The first generation advances after exactly ten ticks");
                    require(
                        generator.isRunningEnabled() && input.getStackInSlot(0) == null,
                        "The native power switch started a round and consumed five seeded casings");
                    screenshot = ACTIVE_SCREENSHOT;
                    advance();
                }
                case 5 -> {
                    if (!captured) return;
                    queuedButton = "lifeRun";
                    advance();
                }
                case 6 -> {
                    if (queuedButton != null || generator.isRunningEnabled()) return;
                    if (pausedGeneration < 0) {
                        pausedGeneration = generator.getGeneration();
                        stageTicks = 0;
                        verifyNbtRoundtrip(player.worldObj);
                        return;
                    }
                    if (stageTicks < 12) return;
                    require(
                        generator.getGeneration() == pausedGeneration,
                        "Switching native power off paused the board without advancing it");
                    queuedButton = "lifeRun";
                    advance();
                }
                case 7 -> {
                    if (!generator.isRunningEnabled() || generator.getGeneration() <= pausedGeneration) return;
                    require(
                        input.getStackInSlot(0) == null && outputCasings() == 0,
                        "Switching native power on resumed the original round without an additional seed charge");
                    queuedButton = "lifeAbort";
                    advance();
                }
                case 8 -> {
                    if (!clicked() || outputCasings() == 0) return;
                    require(
                        !generator.isRunningEnabled() && outputCasings() == GLIDER.length
                            && generator.getPendingEnergy() == 0,
                        "Manual abort stopped repeat and refunded the unfinished round once");
                    queuedButton = "lifeAbort";
                    advance();
                }
                case 9 -> {
                    if (!clicked()) return;
                    require(outputCasings() == GLIDER.length, "A repeated abort issued no additional casings");
                    moveCasingsToInput();
                    queuedButton = "lifeRun";
                    advance();
                }
                case 10 -> {
                    var balance = WirelessNetworkManager.getUserEU(player.getUniqueID());
                    if (balance.equals(initialBalance)) return;
                    require(
                        balance.subtract(initialBalance)
                            .equals(BigInteger.valueOf(TOTAL_EU))
                            && generator.getLastRatedPower() == TOTAL_EU / (GENERATIONS * 10L),
                        "The glider credited the owner's wireless network and rated throughput exactly");
                    require(
                        outputCasings() == 0 && input.getStackInSlot(0) == null,
                        "Successful settlement consumed the seed without an item return");
                    captured = false;
                    screenshot = SETTLED_SCREENSHOT;
                    advance();
                }
                case 11 -> {
                    if (!captured) return;
                    reopenAtScaleThree = true;
                    advance();
                }
                case 12 -> {
                    if (reopenAtScaleThree) return;
                    require(
                        generator.onRightclick(controller, player),
                        "The settled native GUI reopened after changing language and scale");
                    captured = false;
                    screenshot = SETTLED_SCALE_3_SCREENSHOT;
                    advance();
                }
                case 13 -> {
                    if (!captured) return;
                    queuedButton = "lifeAbort";
                    advance();
                }
                case 14 -> {
                    if (!clicked()) return;
                    require(
                        generator.getPendingEnergy() == 0 && WirelessNetworkManager.getUserEU(player.getUniqueID())
                            .subtract(initialBalance)
                            .equals(BigInteger.valueOf(TOTAL_EU)),
                        "Settled wireless energy was credited exactly once");
                    require(outputCasings() == 0, "Abort after settlement cannot refund committed seed");
                    require(
                        player.worldObj.getBlock(7, Y, -7) == Blocks.obsidian,
                        "Capture, runtime updates and cleanup preserve unrelated obstacles");
                    finish(null);
                }
                default -> throw new AssertionError(stage);
            }
        } catch (Throwable error) {
            failure = error;
        }
    }

    private void prepare(EntityPlayerMP player) {
        if (cofhLoginListener != null) FMLCommonHandler.instance()
            .bus()
            .register(cofhLoginListener);
        initialBalance = WirelessNetworkManager.getUserEU(player.getUniqueID());
        var controllerStack = GTNRItemList.LifeGenerator.get(1);
        require(
            RecipeMaps.assemblerRecipes.getAllRecipes()
                .stream()
                .anyMatch(
                    recipe -> recipe.mEUt == TierEU.RECIPE_UV && Arrays.stream(recipe.mOutputs)
                        .anyMatch(stack -> GTUtility.areStacksEqual(stack, controllerStack))),
            "UV assembler recipe is registered");
        World world = player.worldObj;
        for (int chunkX = -1; chunkX <= 0; chunkX++) {
            for (int chunkZ = -1; chunkZ <= 0; chunkZ++) world.getChunkFromChunkCoords(chunkX, chunkZ);
        }
        player.playerNetServerHandler.setPlayerLocation(0.5, Y + 2, -3.5, 0, 26);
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
                        case 'A' -> placeBlock(world, x, y, z, ItemList.Casing_SolidSteel.get(1));
                        case 'B' -> {
                            if (hatch < hatches.length) {
                                tiles[hatch] = placeMachine(world, x, y, z, hatches[hatch].get(1));
                                hatch++;
                            } else placeBlock(world, x, y, z, ItemList.Casing_SolidSteel.get(1));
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
        for (int[] pos : GLIDER) placeCasing(world, pos, ItemList.Casing_LV);
        placeCasing(world, GLIDER[0], ItemList.Casing_MV);
        world.setBlock(7, Y, -7, Blocks.obsidian, 0, 3);
    }

    private void verifyNbtRoundtrip(World world) {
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
                && restored.getGeneration() == pausedGeneration,
            "A paused round reloads with the same board, stake and progress");
    }

    private static void placeCasing(World world, int[] pos, ItemList casing) {
        placeBlock(world, pos[0], Y, pos[1], casing.get(1));
    }

    private static void placeBlock(World world, int x, int y, int z, ItemStack stack) {
        world.setBlock(x, y, z, Block.getBlockFromItem(stack.getItem()), stack.getItemDamage(), 3);
    }

    private static boolean matchesCasing(World world, int[] pos, ItemList casing) {
        ItemStack stack = casing.get(1);
        return world.getBlock(pos[0], Y, pos[1]) == Block.getBlockFromItem(stack.getItem())
            && world.getBlockMetadata(pos[0], Y, pos[1]) == stack.getItemDamage();
    }

    private static BaseMetaTileEntity placeMachine(World world, int x, int y, int z, ItemStack stack) {
        world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        tile.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        tile.setFrontFacing(ForgeDirection.NORTH);
        return tile;
    }

    private int outputCasings() {
        int count = 0;
        for (int slot = 0; slot < output.getSizeInventory(); slot++) {
            ItemStack stack = output.getStackInSlot(slot);
            if (GTUtility.areStacksEqual(stack, ItemList.Casing_LV.get(1))) count += stack.stackSize;
        }
        return count;
    }

    private void moveCasingsToInput() {
        input.setInventorySlotContents(0, ItemList.Casing_LV.get(outputCasings()));
        for (int slot = 0; slot < output.getSizeInventory(); slot++) {
            if (GTUtility.areStacksEqual(output.getStackInSlot(slot), ItemList.Casing_LV.get(1))) {
                output.setInventorySlotContents(slot, null);
            }
        }
    }

    private boolean clicked() {
        return queuedButton == null && stageTicks >= 20;
    }

    private void advance() {
        stage++;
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
            if (reopenAtScaleThree) {
                setScaleThree(mc);
                reopenAtScaleThree = false;
            }
            String action = queuedButton;
            var screen = ModularScreen.getCurrent();
            if (action == null || screen == null) return;
            var widget = findWidget(screen.getMainPanel(), action);
            if (widget == null || !widget.areAncestorsEnabled()) return;
            if (!(widget instanceof Interactable control) || control.onMousePressed(0) != Interactable.Result.SUCCESS)
                throw new AssertionError("Could not click " + action);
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
        if (bounds.x < 0 || bounds.y < 0
            || bounds.x + bounds.width > resolution.getScaledWidth()
            || bounds.y + bounds.height > resolution.getScaledHeight())
            throw new AssertionError("The panel extends outside the screen at GUI scale " + expectedScale);
        checkControl(panel, "lifeRun", ToggleButton.class, expectedScale);
        checkControl(panel, "lifeStructureCheck", ToggleButton.class, expectedScale);
        checkControl(panel, "lifeCapture", ButtonWidget.class, expectedScale);
        checkControl(panel, "lifeAbort", ButtonWidget.class, expectedScale);
    }

    private static void checkControl(IWidget panel, String name, Class<?> type, int scale) {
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
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished || screenshot == null || ModularScreen.getCurrent() == null)
            return;
        var mc = Minecraft.getMinecraft();
        try {
            String name = screenshot;
            int expectedScale = SETTLED_SCALE_3_SCREENSHOT.equals(name) ? 3 : 2;
            if (mc.gameSettings.guiScale != expectedScale || ++screenshotFrames < 24) return;
            var resolution = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
            checkLayout(ModularScreen.getCurrent(), resolution, expectedScale);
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
}
