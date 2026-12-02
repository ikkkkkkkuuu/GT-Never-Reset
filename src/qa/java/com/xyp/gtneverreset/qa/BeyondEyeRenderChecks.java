package com.xyp.gtneverreset.qa;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;

import com.xyp.gtneverreset.client.render.beyondthestars.BTSShaders;
import com.xyp.gtneverreset.client.render.beyondthestars.RenderQuality;
import com.xyp.gtneverreset.common.block.blocks.BlockBeyondEyeStar;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityBeyondEyeStar;
import com.xyp.gtneverreset.common.machine.eye.EyeAttractorLook;
import com.xyp.gtneverreset.common.machine.eye.EyeStarLook;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;

@Mod(
    modid = "beyondeyerenderqa",
    name = "Beyond the Stars Eye Render QA",
    version = "1",
    dependencies = "after:gtneverreset")
public final class BeyondEyeRenderChecks {

    private static final int X = 8;
    private static final int Y = 90;
    private static final int Z = 8;
    private static final int WARMUP_FRAMES = 24;
    private static final int FRAME_TIMEOUT = 3600;
    private static final List<Shot> SHOTS = List.of(
        new Shot(1, "eye-sol.png", 30, 3, 25),
        new Shot(6, "eye-magnetar.png", 17, 2, 60),
        new Shot(8, "eye-milky-way.png", 12, 13, 240),
        new Shot(9, "eye-attractor.png", 58, 26, 45),
        new Shot(1, "eye-sol-fallback.png", 30, 3, 60));

    private static final int FALLBACK_STAGE = SHOTS.size() - 1;

    private final StringBuilder report = new StringBuilder();
    private volatile Throwable failure;
    private volatile int preparedStage = -1;
    private volatile long preparedTick;
    private volatile EyeAttractorLook sentAttractor;
    private volatile int stage;
    private int menuTicks;
    private int renderFrames;
    private int watchedFrames;
    private boolean launched;
    private boolean finished;
    private Object cofhLoginListener;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean("gtnr.beyond.eye.render.qa")) FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || failure != null || !GregTechAPI.sFullLoadFinished) return;
        int current = stage;
        if (current >= SHOTS.size()) return;
        var players = MinecraftServer.getServer()
            .getConfigurationManager().playerEntityList;
        if (players.isEmpty()) return;
        var player = (EntityPlayerMP) players.get(0);
        World world = player.worldObj;
        try {
            if (current != preparedStage) {
                if (preparedStage < 0) prepareScene(world, player);
                Shot shot = SHOTS.get(current);
                float pitch = (float) Math.toDegrees(Math.atan2(shot.height + 1.62, shot.distance));
                player.playerNetServerHandler
                    .setPlayerLocation(X + 0.5, Y + 0.5 + shot.height, Z + 0.5 + shot.distance, 180, pitch);
                world.setWorldTime(shot.tier >= 8 ? 17_000 : 5_000);
                placeStar(world, shot);
                preparedTick = world.getTotalWorldTime();
                preparedStage = current;
            } else if (world.getBlock(X, Y, Z) != BlockBeyondEyeStar.INSTANCE) {
                // A fixture render tile has no controller. Let it clean itself up normally and re-place it if needed.
                placeStar(world, SHOTS.get(current));
            }
        } catch (Throwable error) {
            failure = error;
        }
    }

    private void prepareScene(World world, EntityPlayerMP player) {
        if (cofhLoginListener != null) FMLCommonHandler.instance()
            .bus()
            .register(cofhLoginListener);
        require(BlockBeyondEyeStar.INSTANCE != null, "The render block is registered");
        for (int i = -31; i <= 31; i++) {
            world.setBlock(X + i, Y - 12, Z - 24, Blocks.stonebrick, 0, 3);
            if (i % 8 == 0) {
                for (int offset = -11; offset <= 9; offset++) {
                    world.setBlock(X + i, Y + offset, Z - 24, Blocks.stonebrick, 0, 3);
                }
            }
        }
        player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
    }

    private void placeStar(World world, Shot shot) {
        // Set the appearance on the server, so the render check follows the production tile sync and TESR.
        if (world.getBlock(X, Y, Z) != BlockBeyondEyeStar.INSTANCE)
            world.setBlock(X, Y, Z, BlockBeyondEyeStar.INSTANCE);
        if (!(world.getTileEntity(X, Y, Z) instanceof TileEntityBeyondEyeStar tile)) {
            throw new AssertionError("The Eye render block did not create its tile");
        }
        EyeStarLook look = EyeStarLook.lit(shot.tier, 0, 0);
        if (shot.tier == 9) {
            if (sentAttractor == null) {
                sentAttractor = new EyeAttractorLook(
                    (byte) 2,
                    2.3f,
                    3.6f,
                    2.5f,
                    EyeAttractorLook.FLOW_SURGE,
                    (byte) 1,
                    (byte) 9,
                    world.getTotalWorldTime() - 3_500,
                    0L,
                    (byte) 0,
                    12_345,
                    1f,
                    3f);
            }
            look = look.withAttractor(sentAttractor);
        }
        tile.setLook(look, 3);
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
                    // Avoid the ore dictionary rebuild racing the integrated client's login.
                    cofhLoginListener = Class.forName("cofh.core.util.FMLEventHandler")
                        .getField("instance")
                        .get(null);
                    FMLCommonHandler.instance()
                        .bus()
                        .unregister(cofhLoginListener);
                }
                mc.launchIntegratedServer(
                    "beyond-eye-render-" + System.currentTimeMillis(),
                    "Beyond the Stars Eye Render QA",
                    new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            } catch (ReflectiveOperationException error) {
                finish(error);
            }
        }
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished || stage != preparedStage) return;
        try {
            Shot shot = SHOTS.get(stage);
            if (++watchedFrames > FRAME_TIMEOUT) {
                throw new AssertionError(
                    shot.filename + " did not settle into the expected render: " + RenderQuality.describe());
            }
            var mc = Minecraft.getMinecraft();
            if (mc.theWorld == null || mc.currentScreen != null || mc.thePlayer == null) return;
            if (!(mc.theWorld.getTileEntity(X, Y, Z) instanceof TileEntityBeyondEyeStar tile)
                || tile.getTierN() != shot.tier
                || Math.abs(mc.thePlayer.posZ - (Z + 0.5 + shot.distance)) > 1) {
                renderFrames = 0;
                return;
            }
            String status = RenderQuality.describe();
            if (!status.contains("TileEntityBeyondEyeStar")) return;
            // The client eases its radius across tiers. After a magnetar, the galaxy also settles for 200 ticks.
            if (mc.theWorld.getTotalWorldTime() - preparedTick < shot.settleTicks) return;
            if (++renderFrames < WARMUP_FRAMES) return;
            boolean fallback = stage == FALLBACK_STAGE;
            require(
                status.contains("draws FIXED") == fallback && !status.contains("(GL failed)"),
                shot.filename + " uses the expected render path, " + status);
            if (shot.tier == 9) {
                require(
                    sentAttractor.equals(tile.getAttractor()),
                    "T9 beam, pressure and flow use the synchronized server snapshot");
            }
            if (!fallback) verifyShaders(shot);
            ScreenShotHelper
                .saveScreenshot(new File("."), shot.filename, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            require(Files.size(Path.of("screenshots", shot.filename)) > 10_000, "Captured " + shot.filename);
            renderFrames = 0;
            watchedFrames = 0;
            if (stage + 1 == FALLBACK_STAGE) BTSShaders.debugFailAll(true);
            if (++stage == SHOTS.size()) {
                BTSShaders.debugFailAll(false);
                finish(null);
            }
        } catch (Throwable error) {
            finish(error);
        }
    }

    private void verifyShaders(Shot shot) {
        List<String> required = switch (shot.tier) {
            case 8 -> List.of("bts_galsky", "bts_galdisc", "bts_galpts");
            case 9 -> List.of("bts_cosky", "bts_copts", "bts_cofx", "bts_beam");
            default -> List.of("bts_star", "bts_starhalo", "bts_starlines");
        };
        List<BTSShaders.Program> registered = BTSShaders.all();
        String expectedProfile = System.getProperty("gtnr.beyond.eye.render.profile");
        for (String label : required) {
            var program = registered.stream()
                .filter(
                    p -> p.label()
                        .equals(label))
                .findFirst()
                .orElseThrow(() -> new AssertionError("No registered program for " + label));
            var shader = program.get();
            require(shader != null && shader.isValid(), "Compiled and linked " + label);
            if (expectedProfile != null) {
                require(
                    shader.profile()
                        .name()
                        .equals(expectedProfile),
                    "Using " + expectedProfile + " for " + label);
            }
            report.append("Shader profile ")
                .append(shader.profile())
                .append('\n');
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

    private record Shot(int tier, String filename, int distance, int height, int settleTicks) {}
}
