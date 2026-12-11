package com.xyp.gtneverreset.qa;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;

import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.client.projector.ProjectorCheck;
import com.xyp.gtneverreset.client.projector.ProjectorClient;
import com.xyp.gtneverreset.common.projector.ProjectorMachines;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.enums.ItemList;

@Mod(
    modid = "gtnrprojectorobstacleqa",
    name = "Projector obstacle checks",
    version = "1",
    dependencies = "after:gtneverreset")
public class ProjectorObstacleChecks {

    private volatile int stage;
    private int x, y, z, frames, ticks;
    private boolean launched;
    private volatile boolean done;
    private Method nextObstacle;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) throws ReflectiveOperationException {
        nextObstacle = ProjectorCheck.class.getDeclaredMethod("nextObstacle", int.class);
        nextObstacle.setAccessible(true);
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (done || event.phase != TickEvent.Phase.END) return;
        var server = FMLCommonHandler.instance()
            .getMinecraftServerInstance();
        if (server == null || server.getConfigurationManager().playerEntityList.isEmpty()) return;
        EntityPlayerMP player = (EntityPlayerMP) server.getConfigurationManager().playerEntityList.get(0);
        try {
            switch (stage) {
                case 0 -> {
                    x = (int) player.posX;
                    y = 12;
                    z = (int) player.posZ + 9;
                    player.setGameType(WorldSettings.GameType.CREATIVE);
                    player.capabilities.isFlying = true;
                    player.sendPlayerAbilities();
                    player.playerNetServerHandler.setPlayerLocation(x + 0.5, y + 1, z - 10.5, 0, 7);
                    player.worldObj.setWorldTime(6000);
                    var item = new ItemStack(GameRegistry.findItem("gtneverreset", "multiblock_projector"));
                    var plan = new ProjectorPlan();
                    plan.selectMachine(ProjectorMachines.idOf(ItemList.Machine_Multi_BlastFurnace.get(1)));
                    plan.state = ProjectorPlan.State.LOCKED;
                    plan.dimension = player.dimension;
                    plan.x = x;
                    plan.y = y;
                    plan.z = z;
                    plan.facing = ExtendedFacing.of(ForgeDirection.NORTH);
                    plan.write(item);
                    player.inventory.setInventorySlotContents(player.inventory.currentItem, item);
                    player.inventoryContainer.detectAndSendChanges();
                    stage = 1;
                }
                case 2 -> {
                    player.worldObj.setBlock(x, y, z, Blocks.stone);
                    stage = 3;
                }
                case 4 -> {
                    player.worldObj.setBlock(x, y, z, Blocks.bedrock);
                    stage = 5;
                }
                case 6 -> {
                    player.worldObj.setBlockToAir(x, y, z);
                    stage = 7;
                }
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getMinecraft();
        if (done) {
            mc.shutdown();
            return;
        }
        try {
            if (++ticks > 3600) throw new AssertionError("Timed out at stage " + stage);
            if (!launched && mc.currentScreen != null
                && (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen.getClass()
                    .getSimpleName()
                    .equals("GSGuiMainMenu"))) {
                launched = true;
                mc.launchIntegratedServer(
                    "obstacle-" + System.currentTimeMillis(),
                    "Obstacle QA",
                    new WorldSettings(894L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT)
                        .enableCommands());
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || done) return;
        int step = stage;
        if ((step & 1) == 0) return;
        var mc = Minecraft.getMinecraft();
        var check = ProjectorClient.CHECK;
        if (!ProjectorClient.visible || !ProjectorClient.placed
            || !check.isActive()
            || !check.scanned
            || mc.currentScreen != null) return;
        int cell = check.cellAt(x, y, z);
        byte expected = step == 3 ? ProjectorCheck.WRONG : step == 5 ? ProjectorCheck.KEPT : ProjectorCheck.MISSING;
        if (cell < 0 || check.status[cell] != expected) return;
        try {
            int next = (int) nextObstacle.invoke(check, 0);
            for (int i = 0; i < check.status.length; i++) {
                if (check.isObstacle(i) != (i == next)) throw new AssertionError("Obstacle index differs at " + i);
                if (next == i) next = (int) nextObstacle.invoke(check, i + 1);
            }
            if (next != -1) throw new AssertionError("Index survived outside structure");
            boolean obstacle = step == 3 || step == 5;
            if (check.wrong != (obstacle ? 1 : 0) || check.kept != (step == 5 ? 1 : 0))
                throw new AssertionError("Incorrect counters");
            if (++frames < 12) return;
            frames = 0;
            String name = switch (step) {
                case 1 -> "missing";
                case 3 -> "wrong";
                case 5 -> "kept";
                default -> "cleared";
            };
            String file = "projector-obstacle-" + name + ".png";
            ScreenShotHelper
                .saveScreenshot(new File("."), file, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            if (!Files.isRegularFile(Path.of("screenshots", file))) throw new AssertionError("Missing capture " + file);
            Files.writeString(
                Path.of("obstacle-report.txt"),
                name + ": cell=" + cell + " wrong=" + check.wrong + " kept=" + check.kept + "\n",
                java.nio.file.StandardOpenOption.CREATE,
                java.nio.file.StandardOpenOption.APPEND);
            if (step == 7) finish(null);
            else stage = step + 1;
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private void finish(Throwable failure) {
        try {
            var message = new StringWriter();
            if (failure != null) failure.printStackTrace(new PrintWriter(message));
            Files.writeString(Path.of("result.txt"), failure == null ? "PASS" : message.toString());
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
        done = true;
    }
}
