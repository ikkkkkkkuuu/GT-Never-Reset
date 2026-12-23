package com.xyp.gtneverreset.qa;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.xyp.gtneverreset.common.crafting.line.LinePlan;
import com.xyp.gtneverreset.common.machine.multiblock.ProductionLineController;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.GuiOverlayButton;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.RecipePageManager;
import codechicken.nei.recipe.widget.RecipeWidget;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;

@Mod(modid = "lineclientchecks", name = "Production Line Client QA", version = "1", dependencies = "after:gtneverreset")
public final class ProductionLineClientChecks {

    private ProductionLineController machine;
    private LinePlan.Step plate;
    private Object listener;
    private boolean launched, done;
    private volatile boolean opened, placed, worldShot, emptyCore, installedCore;
    private volatile Throwable failure;
    private int menu, ticks, frames, stage, age;
    private volatile boolean balanced, locked, imported;
    private volatile int plateStep = -1;
    private static final String[] SHOTS = { "operation", "steps", "summary", "modules", "details", "frame", "empty" };

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        if (Boolean.getBoolean("gtnr.production.line.qa")) FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || failure != null || !GregTechAPI.sFullLoadFinished) return;
        var players = MinecraftServer.getServer()
            .getConfigurationManager().playerEntityList;
        if (players.isEmpty()) return;
        EntityPlayerMP p = (EntityPlayerMP) players.get(0);
        try {
            if (machine == null) {
                if (listener != null) FMLCommonHandler.instance()
                    .bus()
                    .register(listener);
                p.capabilities.allowFlying = true;
                p.capabilities.isFlying = true;
                p.sendPlayerAbilities();
                p.playerNetServerHandler.setPlayerLocation(-8.8, 99.5, -7.8, -34, 27);
                p.worldObj.setWorldTime(6000);
                machine = ProductionLineChecks.place(p.worldObj, 0, 90, 0);
                var tile = machine.getBaseMetaTileEntity();
                tile.setOwnerName(p.getCommandSenderName());
                tile.setOwnerUuid(p.getUniqueID());
                var example = ProductionLineChecks.example()
                    .edit(2, 2);
                plate = example.steps.get(1);
                machine.replace(0, example);
                p.inventory.mainInventory[0] = appeng.api.AEApi.instance()
                    .definitions()
                    .materials()
                    .blankPattern()
                    .maybeStack(1)
                    .get();
                placed = true;
            } else if (!opened && worldShot && ++age > 12) {
                p.playerNetServerHandler.setPlayerLocation(.5, 91, -3.5, 0, 10);
                if (!machine.mMachine) throw new AssertionError("Machine did not stay formed");
                opened = machine.onRightclick(machine.getBaseMetaTileEntity(), p);
            }
            emptyCore = machine.hardware()
                .core() == 0;
            installedCore = machine.hardware()
                .core() == 3;
            plateStep = machine.plan(0).steps.indexOf(plate);
            balanced = machine.plan(0).runs == 5;
            locked = machine.locked(0);
            imported = machine.plan(1) != null && machine.plan(1).steps.size() == 1;
        } catch (Throwable err) {
            failure = err;
        }
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END || done) return;
        Minecraft mc = Minecraft.getMinecraft();
        try {
            if (failure != null) throw failure;
            if (!launched && mc.currentScreen != null && mc.theWorld == null && ++menu > 60) {
                launched = true;
                mc.gameSettings.pauseOnLostFocus = false;
                mc.gameSettings.setSoundLevel(SoundCategory.MASTER, 0);
                if (Loader.isModLoaded("CoFHCore")) {
                    listener = Class.forName("cofh.core.util.FMLEventHandler")
                        .getField("instance")
                        .get(null);
                    FMLCommonHandler.instance()
                        .bus()
                        .unregister(listener);
                }
                mc.launchIntegratedServer(
                    "line-" + System.currentTimeMillis(),
                    "Line QA",
                    new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            }
            if (launched && ++ticks > 1700) throw new AssertionError("Timeout at stage " + stage);
        } catch (Throwable error) {
            finish(error);
        }
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.END || done) return;
        if (placed && !worldShot) {
            var mc = Minecraft.getMinecraft();
            if (mc.thePlayer == null || mc.currentScreen != null) return;
            mc.gameSettings.hideGUI = true;
            if (++frames > 160) {
                capture(5);
                mc.gameSettings.hideGUI = false;
                worldShot = true;
                frames = 0;
            }
            return;
        }
        if (!opened) return;
        var screen = ModularScreen.getCurrent();
        if (++frames < 35) return;
        try {
            if (stage == 16) {
                if (!(Minecraft.getMinecraft().currentScreen instanceof GuiCraftingRecipe recipe)) return;
                var field = GuiRecipe.class.getDeclaredField("handlerPages");
                field.setAccessible(true);
                var manager = (RecipePageManager) field.get(recipe);
                for (var widget : manager.getCurrentPageWidgets())
                    if (widget instanceof RecipeWidget part) for (var button : part.getRecipeButtons())
                        if (button instanceof GuiOverlayButton overlay && overlay.enabled
                            && overlay.getClass()
                                .getName()
                                .contains("ProductionLineImport")) {
                                    overlay.mouseReleased(overlay.xPosition + 1, overlay.yPosition + 1);
                                    stage++;
                                    frames = 0;
                                    return;
                                }
                throw new AssertionError("NEI + did not target the open line editor");
            }
            if (screen == null) return;
            var panel = screen.getMainPanel();
            switch (stage) {
                case 0 -> {
                    capture(0);
                    press(panel, "line_tab_1");
                }
                case 1 -> press(panel, "line_up_1");
                case 2 -> {
                    if (plateStep != 0) return;
                    press(panel, "line_down_0");
                }
                case 3 -> {
                    if (plateStep != 1) return;
                    press(panel, "line_view_2");
                }
                case 4 -> {
                    if (screen.getPanelManager()
                        .getOpenPanelCount() < 2) return;
                    capture(4);
                    press(
                        screen.getPanelManager()
                            .getTopMostPanel(),
                        "line_close_details");
                }
                case 5 -> press(panel, "line_balance");
                case 6 -> {
                    if (!balanced) return;
                    capture(1);
                    press(panel, "line_tab_2");
                }
                case 7 -> {
                    capture(2);
                    press(panel, "line_lock");
                }
                case 8 -> {
                    if (!locked) return;
                    press(panel, "line_encode");
                }
                case 9 -> {
                    if (!(Minecraft.getMinecraft().thePlayer.inventory.mainInventory[0]
                        .getItem() instanceof appeng.api.implementations.ICraftingPatternItem)) return;
                    press(panel, "line_tab_3");
                }
                case 10 -> {
                    capture(3);
                    clickCore(panel);
                }
                case 11 -> {
                    if (!emptyCore) return;
                    capture(6);
                    clickCore(panel);
                }
                case 12 -> {
                    if (!installedCore) return;
                    press(panel, "line_tab_0");
                }
                case 13 -> press(panel, "line_select_1");
                case 14 -> press(panel, "line_tab_1");
                case 15 -> {
                    if (!GuiCraftingRecipe.openRecipeGui("item", GTNRItemList.Zsm5Plate.get(1)))
                        throw new AssertionError("NEI");
                }
                case 17 -> {
                    if (imported) finish(null);
                    else return;
                }
            }
            stage++;
            frames = 0;
        } catch (Throwable error) {
            finish(error);
        }
    }

    private static void clickCore(IWidget panel) {
        var slot = (com.cleanroommc.modularui.widgets.slot.ItemSlot) find(panel, "line_socket_13");
        Minecraft mc = Minecraft.getMinecraft();
        mc.playerController
            .windowClick(mc.thePlayer.openContainer.windowId, slot.getSlot().slotNumber, 0, 0, mc.thePlayer);
    }

    private static void press(IWidget panel, String name) {
        IWidget widget = find(panel, name);
        if (!(widget instanceof Interactable button) || !widget.areAncestorsEnabled())
            throw new AssertionError("Missing " + name);
        button.onMousePressed(0);
    }

    private static IWidget find(IWidget widget, String name) {
        if (widget.isName(name)) return widget;
        for (IWidget child : widget.getChildren()) {
            IWidget found = find(child, name);
            if (found != null) return found;
        }
        return null;
    }

    private static void capture(int page) {
        Minecraft mc = Minecraft.getMinecraft();
        String file = SHOTS[page] + ".png";
        ScreenShotHelper.saveScreenshot(new File("."), file, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        if (!Files.isRegularFile(Path.of("screenshots", file))) throw new AssertionError(file);
    }

    private void finish(Throwable error) {
        done = true;
        try {
            java.io.StringWriter trace = new java.io.StringWriter();
            if (error != null) error.printStackTrace(new java.io.PrintWriter(trace));
            Files.writeString(Path.of("result.txt"), error == null ? "PASS\n" : trace.toString());
        } catch (Exception ex) {
            ex.printStackTrace();
        }
        FMLCommonHandler.instance()
            .exitJava(error == null ? 0 : 1, false);
    }
}
