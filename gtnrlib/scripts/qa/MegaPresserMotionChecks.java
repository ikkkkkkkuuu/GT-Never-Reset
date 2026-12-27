package com.xyp.gtneverreset.qa;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Locale;
import java.util.Map;

import javax.imageio.ImageIO;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.alignment.constructable.ISurvivalConstructable;
import com.xyp.gtneverreset.common.machine.multiMachineBase.GTNRMultiBlockBase;
import com.xyp.gtneverreset.common.machine.multiblock.MegaPresser;
import com.xyp.gtneverreset.common.machine.multiblock.MegaWiremill;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;
import com.xyp.gtnrlib.client.fx.world.FxRotatingStructure;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.TierEU;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTRecipeBuilder;

/** Host-only fixture. The real server recipe drives the client without forcing activity or animation time. */
@Mod(modid = "megapressermotionqa", name = "Mega Presser Motion QA", version = "1", dependencies = "required-after:gtneverreset")
public final class MegaPresserMotionChecks {

    private static final boolean WIREMILL = Boolean.getBoolean("gtnr.motion.wiremill");
    private static final String STRUCTURE = WIREMILL ? "mega_wiremill" : "mega_presser";
    private static final int BLOCKS = WIREMILL ? 46_100 : 52_232;
    private static final int Y = 80, PERIOD = WIREMILL ? 160 : 48;
    private static final int FRAME_INTERVAL = WIREMILL ? 2 : 1;
    private static final int FRAME_COUNT = PERIOD / FRAME_INTERVAL;
    private static final Path REPORT = Path.of("report.txt");
    private static final Camera CAMERA = Camera.configured();
    private static final Field ACTIVE = field("ACTIVE"), START = field("start");

    private volatile boolean formed, startRequested, completed, finished;
    private volatile Throwable failure;
    private BaseMetaTileEntity controller, power, input;
    private GTNRMultiBlockBase<?> machine;
    private int serverTicks;
    private boolean fed, worked;
    private long consumed;
    private final BitSet frames = new BitSet(FRAME_COUNT);
    private boolean launched, loaded, ready;
    private int ticks, stableTicks, stoppedTicks;
    private long firstStart = -1;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean("gtnr.presser.motion.qa")) FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished || completed || failure != null || !GregTechAPI.sFullLoadFinished)
            return;
        var server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager().playerEntityList.isEmpty()) return;
        var player = (EntityPlayerMP) server.getConfigurationManager().playerEntityList.get(0);
        World world = player.worldObj;
        try {
            if (++serverTicks == 1) {
                world.getGameRules().setOrCreateGameRule("doDaylightCycle", "false");
                world.getGameRules().setOrCreateGameRule("doMobSpawning", "false");
                world.setWorldTime(6000);
                world.getWorldInfo().setRaining(false);
                world.getWorldInfo().setThundering(false);
                player.capabilities.allowFlying = true;
                player.capabilities.isFlying = true;
                player.sendPlayerAbilities();
                player.playerNetServerHandler.setPlayerLocation(
                    CAMERA.x, CAMERA.y - 1.62, CAMERA.z, CAMERA.yaw(), CAMERA.pitch());
            }
            if (serverTicks <= 5) {
                if (WIREMILL) {
                    for (int cx = -5; cx <= 2; cx++) world.getChunkFromChunkCoords(cx, serverTicks - 1);
                } else {
                    for (int cx = -1; cx <= 4; cx++) world.getChunkFromChunkCoords(cx, serverTicks - 3);
                }
                return;
            }
            if (!formed) {
                construct(player);
                formed = true;
            }
            if (fed) consumed += Math.max(0, power.getEUCapacity() - power.getStoredEU());
            power.setStoredEU(power.getEUCapacity());
            if (!startRequested || controller.getTimer() < 140) return;
            require(machine.mMachine, "Lost structure before or during processing");
            if (!fed) {
                input.setInventorySlotContents(0, new ItemStack(Blocks.command_block));
                controller.enableWorking();
                fed = true;
                return;
            }
            var jobs = machine.getRecipeThreadTasks();
            if (!jobs.isEmpty()) {
                var job = jobs.get(0);
                require(jobs.size() == 1 && job.getEUt() > 0 && input.getStackInSlot(0) == null, "Unexpected recipe");
                if (controller.isActive() && job.getProgress() > 0) worked = true;
            } else if (worked && !controller.isActive()) {
                int outputs = Arrays.stream(machine.mOutputBusses.get(0).mInventory)
                    .filter(stack -> stack != null && stack.getItem() == Items.emerald)
                    .mapToInt(stack -> stack.stackSize)
                    .sum();
                require(consumed > 0 && outputs == 1, "Invalid output or power " + outputs + " / " + consumed);
                completed = true;
            }
        } catch (Throwable error) {
            failure = error;
        }
    }

    private void construct(EntityPlayerMP player) {
        controller = place(player, 0, (WIREMILL ? GTNRItemList.MegaWiremill : GTNRItemList.MegaPresser).get(1));
        controller.disableWorking();
        machine = (GTNRMultiBlockBase<?>) controller.getMetaTileEntity();
        ((ISurvivalConstructable) machine).construct(new ItemStack(Items.stick), false);
        input = place(player, -1, ItemList.Hatch_Input_Bus_IV.get(1));
        place(player, 1, ItemList.Hatch_Output_Bus_IV.get(1));
        power = place(player, 2, ItemList.Hatch_Energy_UHV.get(1));
        place(player, -2, ItemList.Hatch_Maintenance.get(1));
        machine.fixAllIssues();
        require(machine.checkStructure(true, controller), "Unformed " + STRUCTURE);
        // The high voltage prevents a one-tick overclock. This recipe exists only in this isolated JVM.
        GTRecipeBuilder.builder()
            .itemInputs(new ItemStack(Blocks.command_block))
            .itemOutputs(new ItemStack(Items.emerald))
            .duration(WIREMILL ? 9_600 : 3_600)
            .eut((int) TierEU.RECIPE_UHV)
            .addTo(WIREMILL ? RecipeMaps.wiremillRecipes : RecipeMaps.hammerRecipes);
    }

    private static BaseMetaTileEntity place(EntityPlayerMP player, int x, ItemStack item) {
        World world = player.worldObj;
        world.setBlockToAir(x, Y, 0);
        world.setBlock(x, Y, 0, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, Y, 0);
        tile.setInitialValuesAsNBT(null, (short) item.getItemDamage());
        tile.setOwnerName(player.getCommandSenderName());
        tile.setOwnerUuid(player.getUniqueID());
        tile.setFrontFacing(ForgeDirection.NORTH);
        tile.updateEntity();
        return tile;
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (finished) {
            if (mc.theWorld != null) {
                mc.theWorld.sendQuittingDisconnectingPacket();
                mc.loadWorld(null);
                mc.displayGuiScreen(new GuiMainMenu());
            }
            mc.shutdown();
            return;
        }
        try {
            if (failure != null) throw failure;
            require(++ticks <= 3900, "Timeout. Formed " + formed + ", started " + startRequested + ", frames " + frames);
            if (!launched && ticks >= 120 && mc.currentScreen != null
                && (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen.getClass().getSimpleName().equals("GSGuiMainMenu"))) {
                launched = true;
                mc.launchIntegratedServer(
                    (WIREMILL ? "mega-wiremill-motion-" : "mega-presser-motion-") + System.currentTimeMillis(),
                    WIREMILL ? "Mega Wiremill Motion QA" : "Mega Presser Motion QA",
                    new WorldSettings(894L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
                return;
            }
            if (!formed || mc.thePlayer == null || mc.theWorld == null) return;
            if (!(mc.theWorld.getTileEntity(0, Y, 0) instanceof BaseMetaTileEntity tile)
                || !(WIREMILL ? tile.getMetaTileEntity() instanceof MegaWiremill
                    : tile.getMetaTileEntity() instanceof MegaPresser)) return;
            if (!loaded) {
                if (ticks % 10 != 0 || mc.thePlayer.getDistanceSq(CAMERA.x, CAMERA.y, CAMERA.z) > 9) return;
                if (!allBlocksPresent(mc.theWorld, false)) return;
                loaded = true;
                report("All " + BLOCKS + " blocks synchronized. " + CAMERA);
            }
            if (mc.currentScreen != null) mc.displayGuiScreen(null);
            CAMERA.look(mc);
            stableTicks++;
            if (completed && !tile.isActive() && effect(tile) == null) stoppedTicks++;
            else stoppedTicks = 0;
        } catch (Throwable error) {
            finish(error);
        }
    }

    private static boolean allBlocksPresent(World world, boolean moving) {
        String[][] shape = MultiblockStructureLoader.load(STRUCTURE);
        int count = 0, masked = 0;
        for (int row = 0; row < shape.length; row++) {
            for (int z = 0; z < shape[row].length; z++) {
                String line = shape[row][z];
                for (int x = 0; x < line.length(); x++) {
                    if (line.charAt(x) == ' ') continue;
                    if (WIREMILL) {
                        int wx = 35 - x, wy = Y + 49 - row;
                        if (world.isAirBlock(wx, wy, z)) return false;
                        boolean expected = moving && rotating(x, shape.length - 1 - row, z);
                        if (hidden(world, wx, wy, z) != expected)
                            throw new AssertionError("Unexpected wiremill mask at " + wx + ", " + wy + ", " + z);
                        if (expected) masked++;
                    } else if (world.isAirBlock(64 - x, Y + 68 - row, z - 17)) return false;
                    count++;
                }
            }
        }
        require(count == BLOCKS, "Unexpected block count " + count);
        if (WIREMILL && moving) require(masked == 8_426, "Unexpected moving block count " + masked);
        return true;
    }

    private static boolean rotating(int x, int y, int z) {
        // Layout coordinates start at the bottom. Include the drum shells and both work rolls, not their supports.
        if (((z >= 20 && z <= 35) || (z >= 53 && z <= 68))
            && (x - 87) * (x - 87) + (y - 18) * (y - 18) <= 109) return true;
        if (z < 30 || z > 58) return false;
        int dy = Math.min(Math.abs(y - 19), Math.abs(y - 27));
        return (x - 37) * (x - 37) + dy * dy <= 11;
    }

    @SubscribeEvent
    public void capture(TickEvent.RenderTickEvent event) {
        if (finished || event.phase != TickEvent.Phase.END || stableTicks < 140) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.currentScreen != null || mc.theWorld == null || mc.thePlayer == null) return;
        try {
            World world = mc.theWorld;
            var tile = (BaseMetaTileEntity) world.getTileEntity(0, Y, 0);
            var effect = effect(tile);
            if (!startRequested) {
                require(!tile.isActive() && effect == null, "Unexpected motion before input");
                checkMasks(world, false);
                capture(mc, "idle.png");
                report("Idle state. Requesting one powered " + (WIREMILL ? "wiremill" : "hammer") + " recipe");
                startRequested = true;
            } else if (completed) {
                require(frames.cardinality() == FRAME_COUNT, "Recipe ended before complete capture " + frames);
                if (stoppedTicks < 80) return;
                checkMasks(world, false);
                if (!WIREMILL) require(allBlocksPresent(world, false), "Structure damaged after stop");
                capture(mc, "stopped.png");
                report("One emerald delivered, " + consumed + " EU consumed, no remaining effect or masks");
                compare();
                finish(null);
            } else if (tile.isActive() && effect != null && frames.cardinality() < FRAME_COUNT) {
                long start = START.getLong(effect);
                if (start < 0) return;
                long age = world.getTotalWorldTime() - start;
                // Wait for the static chunk meshes to rebuild after the replacement meshes are published.
                if (age < 96) return;
                if (!WIREMILL || !ready) checkMasks(world, true);
                if (!ready) {
                    firstStart = start;
                    ready = true;
                    report("Active " + STRUCTURE + ", moving blocks masked and supports visible. Motion start " + start);
                }
                require(start == firstStart, "Client animation restarted during the recipe");
                // PNG encoding can skip render ticks. Fill gaps at the same phase of subsequent cycles.
                if (age % FRAME_INTERVAL != 0) return;
                int phase = Math.floorMod(age, PERIOD) / FRAME_INTERVAL;
                if (frames.get(phase)) return;
                capture(mc, filename(phase));
                frames.set(phase);
                report("Frame " + phase + " at age " + age + " + " + event.renderTickTime);
            }
        } catch (Throwable error) {
            finish(error);
        }
    }

    private static Field field(String name) {
        try {
            Field field = FxRotatingStructure.class.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException error) {
            throw new ExceptionInInitializerError(error);
        }
    }

    private static Object effect(BaseMetaTileEntity tile) throws IllegalAccessException {
        return ((Map<?, ?>) ACTIVE.get(null)).get(tile);
    }

    private static void checkMasks(World world, boolean moving) {
        if (WIREMILL) {
            require(allBlocksPresent(world, moving), "Incomplete wiremill geometry");
            return;
        }
        require(hidden(world, 24, 103, 14) == moving, "Main head mask");
        require(hidden(world, 54, 98, -3) == moving, "Side head mask");
        require(hidden(world, 24, 112, 23) == moving, "Main shaft mask");
        require(hidden(world, 54, 102, -1) == moving, "Side shaft mask");
        require(!hidden(world, -1, Y, 0) && !hidden(world, 1, Y, 0), "Input or output bus was masked");
        require(!hidden(world, 54, 98, 6), "Fixed support at MBS z=23 was masked");
        require(!hidden(world, 0, Y, 0), "Controller was masked");
    }

    private static boolean hidden(World world, int x, int y, int z) {
        require(!world.isAirBlock(x, y, z), "Missing test block at " + x + ", " + y + ", " + z);
        return FxRotatingStructure.hidden(world, world.getBlock(x, y, z), x, y, z);
    }

    private static String filename(int phase) {
        return String.format(Locale.ROOT, WIREMILL ? "wiremill-%02d.png" : "press-%02d.png", phase);
    }

    private static void capture(Minecraft mc, String name) throws Exception {
        Path file = Path.of("screenshots", name);
        Files.deleteIfExists(file);
        ScreenShotHelper.saveScreenshot(new File("."), name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        require(Files.size(file) > 32_768, "Incomplete image " + name);
    }

    private static void compare() throws Exception {
        BufferedImage idle = image("idle.png");
        BufferedImage stopped = image("stopped.png");
        int residual = changes(idle, stopped);
        int stroke = changes(image(filename(14)), image(filename(25)));
        require(stroke > 500, "Active geometry did not move between frames");
        int peak = 0;
        for (int phase = 0; phase < FRAME_COUNT; phase += 4) {
            BufferedImage frame = image(filename(phase));
            peak = Math.max(peak, changes(idle, frame));
            frame.flush();
        }
        report("Changed central samples. Peak " + peak + ", stroke " + stroke + ", after stop " + residual);
        require(peak > 500 && residual < peak / 4, "No visible motion or incomplete reset");
    }

    private static BufferedImage image(String name) throws Exception {
        return ImageIO.read(Path.of("screenshots", name).toFile());
    }

    private static int changes(BufferedImage idle, BufferedImage frame) {
        int different = 0;
        for (int y = idle.getHeight() / 4; y < idle.getHeight() * 4 / 5; y += 2) {
            for (int x = idle.getWidth() / 10; x < idle.getWidth() * 9 / 10; x += 2) {
                int a = idle.getRGB(x, y), b = frame.getRGB(x, y);
                if (Math.abs((a & 255) - (b & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255))
                    + Math.abs((a >> 16 & 255) - (b >> 16 & 255)) > 90) different++;
            }
        }
        return different;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private static void report(String line) throws Exception {
        Files.writeString(REPORT, line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    }

    private void finish(Throwable error) {
        finished = true;
        var result = new StringWriter();
        if (error == null) result.write("PASS\n");
        else error.printStackTrace(new PrintWriter(result));
        try {
            Files.writeString(Path.of("result.txt"), result.toString());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private record Camera(double x, double y, double z, double targetX, double targetY, double targetZ, double fov) {

        static Camera configured() {
            String view = WIREMILL ? "-121,138,-39,-24,91,44,38" : "30,109,-49,34,99,16,37";
            double[] v = Arrays.stream(System.getProperty("gtnr.presser.view", view).split(","))
                .mapToDouble(Double::parseDouble)
                .toArray();
            require(v.length == 7, "Expected eye XYZ, target XYZ and vertical FOV");
            return new Camera(v[0], v[1], v[2], v[3], v[4], v[5], v[6]);
        }

        float yaw() {
            return (float) Math.toDegrees(Math.atan2(x - targetX, targetZ - z));
        }

        float pitch() {
            return (float) Math.toDegrees(Math.atan2(y - targetY, Math.hypot(x - targetX, targetZ - z)));
        }

        void look(Minecraft mc) {
            mc.gameSettings.hideGUI = true;
            mc.gameSettings.particleSetting = 2;
            mc.effectRenderer.clearEffects(mc.theWorld);
            mc.gameSettings.clouds = false;
            mc.gameSettings.viewBobbing = false;
            mc.gameSettings.thirdPersonView = 0;
            mc.gameSettings.fovSetting = (float) fov / 1.10f;
            var player = mc.thePlayer;
            player.capabilities.isFlying = true;
            player.setPositionAndRotation(x, y, z, yaw(), pitch());
            player.prevPosX = player.lastTickPosX = player.posX;
            player.prevPosY = player.lastTickPosY = player.posY;
            player.prevPosZ = player.lastTickPosZ = player.posZ;
            player.prevRotationYaw = player.rotationYawHead = player.prevRotationYawHead = yaw();
            player.prevRotationPitch = pitch();
        }
    }
}
