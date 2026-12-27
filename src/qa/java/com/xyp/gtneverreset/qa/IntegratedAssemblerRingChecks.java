package com.xyp.gtneverreset.qa;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;

import javax.imageio.ImageIO;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.machine.multiblock.IntegratedAssembler;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;
import com.xyp.gtneverreset.utils.structure.MultiblockStructureLoader;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.metatileentity.BaseMetaTileEntity;

/** Real chunks and controller, with the synchronized client active flag driven independently of recipe duration. */
@Mod(
    modid = "integratedassemblerringqa",
    name = "Integrated Assembler Rings QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class IntegratedAssemblerRingChecks {

    private static final int Y = 112;
    private static final Camera[] VIEWS = { new Camera("overview", 0, 29, -84, 0, 0, 51),
        new Camera("left", 83, 21, -29, 41, -1, 49), new Camera("right", -83, 21, -29, -41, -1, 49),
        new Camera("panorama", 60, 62, -107, 10, -2, 35) };
    private static final String[] PHASES = { "idle", "running-a", "running-b", "stopped" };
    private static final int[] SETTLE_TICKS = { 60, 60, 22, 60 };
    private static final Path REPORT = Path.of("report.txt");

    private final List<int[]> cells = new ArrayList<>();
    private volatile Throwable failure;
    private volatile boolean finished;
    private volatile int requestedView, installedView = -1;
    private int x, z, serverTicks;
    private int ticks, phase, elapsed;
    private boolean launched, loaded;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean("gtnr.assembler.rings.qa")) FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished || failure != null || !GregTechAPI.sFullLoadFinished) return;
        var server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager().playerEntityList.isEmpty()) return;
        var player = (EntityPlayerMP) server.getConfigurationManager().playerEntityList.get(0);
        World world = player.worldObj;
        try {
            if (serverTicks++ == 0) {
                world.getGameRules()
                    .setOrCreateGameRule("doDaylightCycle", "false");
                world.getGameRules()
                    .setOrCreateGameRule("doMobSpawning", "false");
                world.setWorldTime(6000);
                world.getWorldInfo()
                    .setRaining(false);
                world.getWorldInfo()
                    .setThundering(false);
                x = world.getSpawnPoint().posX;
                z = world.getSpawnPoint().posZ;
                teleport(player, VIEWS[0]);
            }
            if (serverTicks <= 14) {
                int cx = (x >> 4) + serverTicks - 8;
                for (int cz = (z >> 4) - 1; cz <= ((z + 48) >> 4) + 1; cz++) world.getChunkFromChunkCoords(cx, cz);
                return;
            }
            if (serverTicks == 15) construct(player);
            int view = requestedView;
            if (view < VIEWS.length && installedView != view) {
                teleport(player, VIEWS[view]);
                installedView = view;
            }
        } catch (Throwable error) {
            failure = error;
        }
    }

    private void construct(EntityPlayerMP player) throws Exception {
        World world = player.worldObj;
        var tile = place(world, x, Y, z, GTNRItemList.IntegratedAssembler.get(1));
        tile.disableWorking();
        tile.updateEntity();
        var machine = (IntegratedAssembler) tile.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        String[][] shape = MultiblockStructureLoader.load("integrated_assembler");
        List<int[]> ports = new ArrayList<>();
        for (int row = 0; row < shape.length; row++) {
            for (int depth = 0; depth < shape[row].length; depth++) {
                String line = shape[row][depth];
                for (int col = 0; col < line.length(); col++) {
                    char part = line.charAt(col);
                    if (part == ' ') continue;
                    int[] pos = new int[3];
                    machine.getExtendedFacing()
                        .getWorldOffset(new int[] { col - 82, row - 23, depth }, pos);
                    pos[0] += x;
                    pos[1] += Y;
                    pos[2] += z;
                    cells.add(pos);
                    if (depth == 0 && part == 'A') ports.add(pos);
                }
            }
        }
        require(cells.size() == 29_045 && ports.size() == 20, "Unexpected structure");
        ItemStack[] parts = { ItemList.Hatch_Energy_UHV.get(1), ItemList.Hatch_Output_Bus_HV.get(1),
            ItemList.Hatch_Maintenance.get(1), ItemList.Hatch_Input_Bus_UV.get(1), ItemList.Hatch_Input_UV.get(1) };
        for (int i = 0; i < parts.length; i++) {
            int[] p = ports.get(i);
            place(world, p[0], p[1], p[2], parts[i]);
        }
        machine.fixAllIssues();
        require(machine.checkStructure(true, tile), "Unformed integrated assembler");
        report("Formed " + cells.size() + " blocks, controller at " + x + ", " + Y + ", " + z);
    }

    private static BaseMetaTileEntity place(World world, int x, int y, int z, ItemStack item) {
        world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        tile.setInitialValuesAsNBT(null, (short) item.getItemDamage());
        tile.setFrontFacing(ForgeDirection.NORTH);
        return tile;
    }

    private void teleport(EntityPlayerMP player, Camera camera) {
        player.capabilities.allowFlying = true;
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.playerNetServerHandler.setPlayerLocation(
            x + .5 + camera.x,
            Y + .5 + camera.y - 1.62,
            z + .5 + camera.z,
            camera.yaw(),
            camera.pitch());
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        var mc = Minecraft.getMinecraft();
        if (finished) {
            if (event.phase != TickEvent.Phase.END) return;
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
            if (event.phase == TickEvent.Phase.END && ++ticks > 3900)
                throw new AssertionError("Timeout waiting for view " + requestedView + " phase " + phase);
            if (!launched && ticks >= 120
                && event.phase == TickEvent.Phase.END
                && mc.currentScreen != null
                && (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen.getClass()
                    .getSimpleName()
                    .equals("GSGuiMainMenu"))) {
                launched = true;
                mc.launchIntegratedServer(
                    "assembler-rings-" + System.currentTimeMillis(),
                    "Assembler Rings QA",
                    new WorldSettings(894L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
                return;
            }
            if (installedView != requestedView || requestedView >= VIEWS.length
                || mc.theWorld == null
                || mc.thePlayer == null) return;
            if (!(mc.theWorld.getTileEntity(x, Y, z) instanceof BaseMetaTileEntity tile)
                || !(tile.getMetaTileEntity() instanceof IntegratedAssembler)) return;
            if (!loaded) {
                if (ticks % 10 != 0) return;
                int missing = 0;
                for (int[] p : cells) if (mc.theWorld.isAirBlock(p[0], p[1], p[2])) missing++;
                if (missing != 0) {
                    if (ticks % 100 == 0) report("Waiting on " + missing + " structure blocks");
                    return;
                }
                loaded = true;
                report("All blocks synchronized");
            }
            if (mc.currentScreen != null) mc.displayGuiScreen(null);
            Camera view = VIEWS[requestedView];
            if (mc.thePlayer.getDistanceSq(x + .5 + view.x, Y + .5 + view.y, z + .5 + view.z) > 4) return;
            look(mc, view);
            boolean active = phase == 1 || phase == 2;
            if (tile.isActive() != active) tile.setActive(active);
            if (event.phase == TickEvent.Phase.END) elapsed++;
        } catch (Throwable error) {
            finish(error);
        }
    }

    private void look(Minecraft mc, Camera view) {
        mc.gameSettings.hideGUI = true;
        // Keep status-effect particles in front of the camera out of the motion comparison.
        mc.gameSettings.particleSetting = 2;
        mc.effectRenderer.clearEffects(mc.theWorld);
        mc.gameSettings.clouds = false;
        mc.gameSettings.viewBobbing = false;
        mc.gameSettings.thirdPersonView = 0;
        mc.gameSettings.fovSetting = view.fov / 1.10f;
        var player = mc.thePlayer;
        player.capabilities.isFlying = true;
        player.setPositionAndRotation(x + .5 + view.x, Y + .5 + view.y, z + .5 + view.z, view.yaw(), view.pitch());
        player.prevPosX = player.lastTickPosX = player.posX;
        player.prevPosY = player.lastTickPosY = player.posY;
        player.prevPosZ = player.lastTickPosZ = player.posZ;
        player.prevRotationYaw = player.rotationYawHead = player.prevRotationYawHead = view.yaw();
        player.prevRotationPitch = view.pitch();
    }

    @SubscribeEvent
    public void capture(TickEvent.RenderTickEvent event) {
        if (finished || event.phase != TickEvent.Phase.END
            || requestedView != installedView
            || requestedView >= VIEWS.length
            || elapsed < SETTLE_TICKS[phase]) return;
        var mc = Minecraft.getMinecraft();
        if (mc.currentScreen != null || mc.theWorld == null || mc.thePlayer == null) return;
        try {
            Camera camera = VIEWS[requestedView];
            String filename = camera.name + "-" + PHASES[phase] + ".png";
            Path file = Path.of("screenshots", filename);
            Files.deleteIfExists(file);
            ScreenShotHelper
                .saveScreenshot(new File("."), filename, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            require(Files.size(file) > 32_768, "Incomplete screenshot " + filename);
            report("Captured " + filename + " at tick " + ticks);
            elapsed = 0;
            if (++phase == PHASES.length) {
                phase = 0;
                if (++requestedView == VIEWS.length) {
                    for (Camera view : VIEWS) compare(view.name);
                    finish(null);
                }
            }
        } catch (Throwable error) {
            finish(error);
        }
    }

    private static void compare(String name) throws Exception {
        BufferedImage idle = image(name, "idle");
        BufferedImage first = image(name, "running-a");
        BufferedImage second = image(name, "running-b");
        BufferedImage stopped = image(name, "stopped");
        int moving = 0, residual = 0;
        for (int y = 0; y < idle.getHeight(); y += 2) {
            for (int x = idle.getWidth() / 8; x < idle.getWidth() * 7 / 8; x += 2) {
                if (different(first.getRGB(x, y), second.getRGB(x, y))) moving++;
                if (different(idle.getRGB(x, y), stopped.getRGB(x, y))) residual++;
            }
        }
        report(name + " changed samples during rotation=" + moving + ", after stop=" + residual);
        require(moving > 500 && moving > residual, "No distinct motion or no return to rest in " + name);
    }

    private static BufferedImage image(String name, String phase) throws Exception {
        return ImageIO.read(
            Path.of("screenshots", name + "-" + phase + ".png")
                .toFile());
    }

    private static boolean different(int a, int b) {
        return Math.abs((a & 255) - (b & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255))
            + Math.abs((a >> 16 & 255) - (b >> 16 & 255)) > 90;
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

    private record Camera(String name, int x, int y, int z, int targetX, int targetY, int fov) {

        float yaw() {
            return (float) Math.toDegrees(Math.atan2(x - targetX, 24 - z));
        }

        float pitch() {
            return (float) Math.toDegrees(Math.atan2(y - targetY, Math.hypot(x - targetX, 24 - z)));
        }
    }
}
