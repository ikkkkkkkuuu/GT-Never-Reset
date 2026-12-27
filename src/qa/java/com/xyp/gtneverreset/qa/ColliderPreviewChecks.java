package com.xyp.gtneverreset.qa;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;

import org.lwjgl.opengl.GL11;
import org.lwjgl.util.glu.GLU;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.cleanroommc.modularui.widgets.CycleButtonWidget;
import com.cleanroommc.modularui.widgets.ToggleButton;
import com.xyp.gtneverreset.common.machine.multiblock.ThreeRingCollider;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorSimulation;
import com.xyp.gtneverreset.common.projector.ProjectorStructure;
import com.xyp.gtneverreset.common.recipe.GTNRRecipeMaps;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtnrlib.client.fx.world.FxBlockMesh;

import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.Recipe.RecipeId;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.util.GTRecipeConstants;
import gregtech.nei.GTNEIDefaultHandler;
import gregtech.nei.GTNEIDefaultHandler.CachedDefaultRecipe;

@Mod(
    modid = "gtnrcolliderpreviewqa",
    name = "Three-ring collider projection checks",
    version = "1",
    dependencies = "after:gtneverreset")
public final class ColliderPreviewChecks {

    private static final int Y = 80;
    private boolean launched, done;
    private volatile boolean controllerRequested, controllerOpened;
    private volatile Throwable serverFailure;
    private ThreeRingCollider controller;
    private int ticks;
    private ProjectorSimulation simulation;
    private Preview preview;
    private RecipeMap<?>[] maps;
    private int mapIndex, recipeFrames;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean("gtnr.collider.preview.qa")) FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (done) {
            if (mc.theWorld != null) {
                mc.theWorld.sendQuittingDisconnectingPacket();
                mc.loadWorld(null);
                mc.displayGuiScreen(new GuiMainMenu());
            }
            mc.shutdown();
            return;
        }
        try {
            if (++ticks > 4200) throw new AssertionError("Timed out waiting for the collider preview");
            if (!launched && mc.currentScreen != null
                && (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen.getClass()
                    .getSimpleName()
                    .equals("GSGuiMainMenu"))) {
                launched = true;
                mc.launchIntegratedServer(
                    "collider-" + System.currentTimeMillis(),
                    "Collider QA",
                    new WorldSettings(894L, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
                return;
            }
            if (!launched || mc.thePlayer == null || mc.thePlayer.ticksExisted < 30) return;
            if (controllerRequested) {
                if (serverFailure != null) throw serverFailure;
                if (controllerOpened) checkController();
                return;
            }
            if (maps != null) {
                checkRecipePage(mc);
                return;
            }
            if (preview != null) {
                if (mc.currentScreen != preview) mc.displayGuiScreen(preview);
                return;
            }
            if (simulation == null) {
                ProjectorPlan plan = new ProjectorPlan();
                plan.selectMachine(GTNRMachineID.ThreeRingCollider.id);
                plan.master = 3;
                simulation = new ProjectorSimulation(plan.settings(), ProjectorSimulation.CLIENT_BUDGET);
            }
            if (!simulation.step(20_000_000L)) return;
            ProjectorStructure shape = simulation.result();
            String report = "Cells " + shape.size
                + "\nBounds "
                + Arrays.toString(shape.worldBounds(shape.canonical))
                + "\nFailure "
                + shape.failure
                + "\nLimit "
                + shape.limit
                + "\n";
            Files.writeString(Path.of("projection.txt"), report);
            if (!shape.failure.isEmpty() || !shape.limit.isEmpty()
                || shape.size != 108_619
                || shape.maxA - shape.minA + 1 != 255
                || shape.maxB - shape.minB + 1 != 11
                || shape.maxC - shape.minC + 1 != 255) throw new AssertionError(report);
            preview = new Preview(shape);
            mc.displayGuiScreen(preview);
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private void checkRecipePage(Minecraft mc) throws Exception {
        RecipeMap<?> map = maps[mapIndex];
        if (recipeFrames++ == 0) {
            if (!GuiCraftingRecipe.openRecipeGui(map.unlocalizedName)
                || !(mc.currentScreen instanceof GuiCraftingRecipe screen)
                || !(screen.getHandler() instanceof GTNEIDefaultHandler handler)
                || handler.numRecipes() < 1) throw new AssertionError("Missing NEI page for " + map.unlocalizedName);
            if (map == GTNRRecipeMaps.colliderCondensateRecipes) {
                int most = 0, index = -1;
                for (int i = 0; i < handler.arecipes.size(); i++) {
                    var cached = (CachedDefaultRecipe) handler.arecipes.get(i);
                    var tiers = cached.mRecipe.getMetadata(GTRecipeConstants.NANITE_TIERS);
                    int count = (int) Arrays.stream(tiers)
                        .distinct()
                        .count();
                    if (count > most) {
                        most = count;
                        index = i;
                    }
                }
                if (index < 0) throw new AssertionError("No BEC recipes with nanite tiers");
                screen.openTargetRecipe(RecipeId.of(handler, index));
            }
        }
        if (recipeFrames < 10) return;
        if (!(mc.currentScreen instanceof GuiCraftingRecipe)) throw new AssertionError("Recipe screen closed");
        preview.capture(map.unlocalizedName + ".png");
        recipeFrames = 0;
        if (++mapIndex == maps.length) {
            mc.thePlayer.closeScreen();
            controllerRequested = true;
        }
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !controllerRequested || controllerOpened || serverFailure != null)
            return;
        try {
            var players = MinecraftServer.getServer()
                .getConfigurationManager().playerEntityList;
            if (players.isEmpty()) return;
            var player = (EntityPlayerMP) players.get(0);
            if (controller == null) {
                player.capabilities.isFlying = true;
                player.sendPlayerAbilities();
                player.playerNetServerHandler.setPlayerLocation(.5, Y, -3.5, 0, 15);
                var tile = place(player, 0, GTNRMachineID.ThreeRingCollider.id);
                controller = (ThreeRingCollider) tile.getMetaTileEntity();
                if (!controller.isInputSeparationEnabled() || !controller.isBatchModeEnabled())
                    throw new AssertionError("A new collider must enable input separation and batch mode");
                // The remote edge of ring 1 is outside the client's four-chunk view distance.
                for (int cx = -5; cx <= 0; cx++) {
                    for (int cz = -1; cz <= 3; cz++) player.worldObj.getChunkFromChunkCoords(cx, cz);
                }
                controller.construct(new ItemStack(Items.stick), false);
                place(
                    player,
                    -1,
                    ItemList.Hatch_Input_Bus_IV.get(1)
                        .getItemDamage());
                place(
                    player,
                    1,
                    ItemList.Hatch_Output_Bus_IV.get(1)
                        .getItemDamage());
                place(
                    player,
                    2,
                    ItemList.Hatch_Energy_ZPM.get(1)
                        .getItemDamage());
                controller.fixAllIssues();
                controller.checkStructure(true, tile);
                return;
            }
            if (!controller.mMachine || controller.getRingCount() != 1
                || controller.getBaseMetaTileEntity()
                    .getTimer() < 30)
                return;
            if (!controller.onRightclick(controller.getBaseMetaTileEntity(), player))
                throw new AssertionError("Failed to open the collider controller");
            controllerOpened = true;
        } catch (Throwable error) {
            serverFailure = error;
        }
    }

    private static BaseMetaTileEntity place(EntityPlayerMP player, int x, int id) {
        var world = player.worldObj;
        world.setBlockToAir(x, Y, 0);
        world.setBlock(x, Y, 0, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, Y, 0);
        tile.setInitialValuesAsNBT(null, (short) id);
        tile.setOwnerName(player.getCommandSenderName());
        tile.setOwnerUuid(player.getUniqueID());
        tile.setFrontFacing(ForgeDirection.NORTH);
        tile.updateEntity();
        return tile;
    }

    private void checkController() throws Exception {
        var screen = ModularScreen.getCurrent();
        if (screen == null || ++recipeFrames < 15) return;
        var sync = screen.getSyncManager()
            .getMainPSM();
        var panel = screen.getMainPanel();
        preview.capture("collider-controller.png");
        for (String key : new String[] { "inputSeparation", "batchMode" }) {
            var value = sync.findSyncHandler(key, BooleanSyncValue.class);
            if (!value.getBoolValue() || !selected(panel, value))
                throw new AssertionError("Missing or disabled collider toggle " + key);
        }
        finish(null);
    }

    private static boolean selected(IWidget widget, BooleanSyncValue value) {
        if (widget instanceof CycleButtonWidget) throw new AssertionError("Unexpected Mode Switch");
        boolean selected = widget instanceof ToggleButton button && button.getValue() == value
            && button.isValueSelected();
        for (IWidget child : widget.getChildren()) selected |= selected(child, value);
        return selected;
    }

    private void finish(Throwable failure) {
        done = true;
        StringWriter result = new StringWriter();
        if (failure == null) result.write("PASS\n");
        else failure.printStackTrace(new PrintWriter(result));
        try {
            Files.writeString(Path.of("result.txt"), result.toString());
        } catch (Exception error) {
            throw new IllegalStateException(error);
        }
    }

    private final class Preview extends GuiScreen {

        private final FxBlockMesh mesh = new FxBlockMesh();
        private final float centerX, centerY, centerZ;
        private int frames;

        Preview(ProjectorStructure shape) {
            int[][] pos = shape.simulationPositions();
            mesh.prepare(shape, shape.world, pos[0], pos[1], pos[2]);
            int[] box = shape.worldBounds(shape.canonical);
            centerX = shape.originX + (box[0] + box[3] + 1) * .5f;
            centerY = shape.originY + (box[1] + box[4] + 1) * .5f;
            centerZ = shape.originZ + (box[2] + box[5] + 1) * .5f;
        }

        @Override
        public boolean doesGuiPauseGame() {
            return false;
        }

        @Override
        public void drawScreen(int mouseX, int mouseY, float partialTicks) {
            if (done || maps != null) return;
            try {
                drawGradientRect(0, 0, width, height, 0xFF192B3B, 0xFF08131E);
                if (!mesh.compile(15_000_000L)) return;
                drawModel(frames >= 5);
                if (++frames == 5) capture("collider-overview.png");
                if (frames == 10) {
                    capture("collider-top.png");
                    mesh.release();
                    maps = new RecipeMap<?>[] { GTNRRecipeMaps.colliderAccelerationRecipes,
                        GTNRRecipeMaps.colliderTargetRecipes, GTNRRecipeMaps.colliderBeamRecipes,
                        GTNRRecipeMaps.colliderCondensateRecipes };
                }
            } catch (Throwable failure) {
                finish(failure);
            }
        }

        private void capture(String name) throws Exception {
            ScreenShotHelper
                .saveScreenshot(new File("."), name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            if (Files.size(Path.of("screenshots", name)) < 32_768) throw new AssertionError("Incomplete image " + name);
        }

        private void drawModel(boolean overhead) {
            float aspect = mc.displayWidth / (float) mc.displayHeight;
            float extent = Math.max(141 / aspect, overhead ? 138 : 84);
            GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
            GL11.glMatrixMode(GL11.GL_PROJECTION);
            GL11.glPushMatrix();
            GL11.glLoadIdentity();
            GL11.glOrtho(-extent * aspect, extent * aspect, -extent, extent, .05, 1024);
            GL11.glMatrixMode(GL11.GL_MODELVIEW);
            GL11.glPushMatrix();
            GL11.glLoadIdentity();
            try {
                GL11.glViewport(0, 0, mc.displayWidth, mc.displayHeight);
                GL11.glDepthMask(true);
                GL11.glClear(GL11.GL_DEPTH_BUFFER_BIT);
                if (overhead) {
                    GLU.gluLookAt(centerX, centerY + 512, centerZ, centerX, centerY, centerZ, 0, 0, -1);
                } else {
                    GLU.gluLookAt(centerX - 362, centerY + 299, centerZ + 180, centerX, centerY, centerZ, 0, 1, 0);
                }
                mc.entityRenderer.disableLightmap(0);
                GL11.glDisable(GL11.GL_LIGHTING);
                GL11.glDisable(GL11.GL_FOG);
                GL11.glEnable(GL11.GL_CULL_FACE);
                GL11.glEnable(GL11.GL_DEPTH_TEST);
                GL11.glEnable(GL11.GL_TEXTURE_2D);
                GL11.glEnable(GL11.GL_ALPHA_TEST);
                GL11.glAlphaFunc(GL11.GL_GREATER, .1f);
                GL11.glEnable(GL11.GL_BLEND);
                GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
                GL11.glColor4f(1, 1, 1, 1);
                mc.getTextureManager()
                    .bindTexture(TextureMap.locationBlocksTexture);
                mesh.draw();
            } finally {
                GL11.glPopMatrix();
                GL11.glMatrixMode(GL11.GL_PROJECTION);
                GL11.glPopMatrix();
                GL11.glMatrixMode(GL11.GL_MODELVIEW);
                GL11.glPopAttrib();
            }
        }
    }
}
