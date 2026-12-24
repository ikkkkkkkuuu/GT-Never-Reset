package com.xyp.gtneverreset.qa;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.screen.ModularContainer;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.xyp.gtneverreset.common.block.blocks.BlockLineModule;
import com.xyp.gtneverreset.common.crafting.line.LineHardware;
import com.xyp.gtneverreset.common.crafting.line.LinePlan;
import com.xyp.gtneverreset.common.crafting.line.LinePreset;
import com.xyp.gtneverreset.common.crafting.line.LineRecipe;
import com.xyp.gtneverreset.common.gui.modularui.multiblock.ProductionLineGui;
import com.xyp.gtneverreset.common.machine.multiblock.ProductionLineController;
import com.xyp.gtneverreset.common.me.ProductionLinePattern;
import com.xyp.gtneverreset.loader.BlockLoader;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import appeng.api.implementations.ICraftingPatternItem;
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
    private volatile boolean opened, placed, frontShot, sideView, worldShot, emptyCore, installedCore;
    private volatile Throwable failure;
    private int menu, ticks, frames, stage, age;
    private volatile boolean balanced, locked, imported;
    private volatile int plateStep = -1;
    private volatile String submittedCode;
    private volatile boolean received;
    private volatile boolean boxImported, patternStarted, patternDelivered;
    private volatile boolean loadedFour, allAdvancing;
    private volatile String presetCode;
    private volatile boolean presetCleared;
    private static final String[] SHOTS = { "operation", "steps", "summary", "modules", "details", "frame", "empty",
        "max-steps", "guide", "guide-rates", "guide-parts", "pattern", "four-lines", "frame-side", "preset-platinum",
        "preset-titanium", "preset-draft", "preset-water" };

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
                p.playerNetServerHandler.setPlayerLocation(-7.5, 96, -13, -19, 18);
                p.worldObj.setWorldTime(6000);
                machine = ProductionLineChecks.place(p.worldObj, 0, 90, 0);
                var tile = machine.getBaseMetaTileEntity();
                tile.setOwnerName(p.getCommandSenderName());
                tile.setOwnerUuid(p.getUniqueID());
                machine.sockets()
                    .setStackInSlot(
                        LineHardware.CAPACITY,
                        new ItemStack(BlockLoader.lineModule, 1, BlockLineModule.moduleMeta(LineHardware.CAPACITY, 2)));
                machine.sockets()
                    .setStackInSlot(
                        ProductionLineController.POWER,
                        new ItemStack(BlockLoader.lineModule, 1, BlockLineModule.moduleMeta(LineHardware.POWER, 2)));
                if (!machine.checkStructure(true, tile) || !machine.hardware()
                    .wireless()) throw new AssertionError("Power II");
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
                machine.mInputBusses.get(0).mInventory[0] = p.inventory.mainInventory[0].copy();
                tile.enableWorking();
                placed = true;
            } else if (frontShot && !sideView) {
                p.playerNetServerHandler.setPlayerLocation(-16, 97, -8, -47, 24);
                sideView = true;
            } else if (!opened && worldShot && ++age > 12) {
                p.playerNetServerHandler.setPlayerLocation(.5, 91, -3.5, 0, 10);
                if (!machine.mMachine) throw new AssertionError("Machine did not stay formed");
                opened = machine.onRightclick(machine.getBaseMetaTileEntity(), p);
            }
            if (patternDelivered) {
                if (!loadedFour) {
                    machine.sockets()
                        .setStackInSlot(ProductionLineController.POWER, null);
                    var tile = machine.getBaseMetaTileEntity();
                    if (!machine.checkStructure(true, tile)) throw new AssertionError("Wired recheck");
                    var pool = gregtech.api.recipe.RecipeMaps.benderRecipes;
                    var recipe = pool.getAllRecipes()
                        .stream()
                        .filter(
                            r -> java.util.Arrays.stream(r.mInputs)
                                .anyMatch(
                                    input -> input != null && input.getItem() == net.minecraft.init.Items.ender_pearl))
                        .findFirst()
                        .orElseThrow();
                    var step = LineRecipe.resolve(pool.unlocalizedName, LineRecipe.key(recipe));
                    LinePlan plan = LinePlan.EMPTY;
                    for (int slot = 0; slot < 4; slot++) {
                        plan = plan.append(step);
                        if (machine.locked(slot)) machine.toggleLock(slot);
                        if (!machine.replace(slot, plan) || !machine.toggleLock(slot))
                            throw new AssertionError("Four-line setup " + slot);
                    }
                    for (int i = 0; i < 10; i++) machine.mInputBusses.get(0).mInventory[i] = new ItemStack(
                        net.minecraft.init.Items.ender_pearl,
                        16);
                    tile.enableWorking();
                    loadedFour = true;
                }
                var energy = machine.mEnergyHatches.get(0);
                ((gregtech.api.metatileentity.BaseMetaTileEntity) energy.getBaseMetaTileEntity())
                    .setStoredEU(energy.maxEUStore());
                int[] running = new int[4];
                for (var task : machine.getRecipeThreadTasks()) {
                    if (task.getProgress() > 0 && !task.isFinished()) running[task.getStation()]++;
                }
                if (!allAdvancing && java.util.Arrays.equals(running, new int[] { 16, 16, 16, 16 })) {
                    System.out.println("Four lines running in-world " + java.util.Arrays.toString(running));
                    allAdvancing = true;
                }
                if (allAdvancing && machine.getRecipeThreadTasks()
                    .size() < 64 && machine.recipesDone < 2)
                    throw new AssertionError("Lost running threads before delivery");
                return;
            }
            emptyCore = machine.hardware()
                .core() == 0;
            installedCore = machine.hardware()
                .core() == 3;
            plateStep = machine.plan(0).steps.indexOf(plate);
            balanced = machine.plan(0).runs == 5;
            locked = machine.locked(0);
            imported = machine.plan(1) != null && machine.plan(1).steps.size() == 1;
            if (submittedCode == null && !presetCleared) {
                LinePlan draft = machine.plan(2);
                if (draft == null || machine.locked(2)) throw new AssertionError("Preset must be an editable draft");
                if (presetCode == null && !draft.steps.isEmpty()) {
                    LinePlan expected = LinePreset.TITANIUM.plan();
                    if (expected == null || !expected.exportCode()
                        .equals(draft.exportCode())) throw new AssertionError("Wrong preset on the server");
                    presetCode = draft.exportCode();
                } else if (presetCode != null && draft.steps.isEmpty()) {
                    presetCleared = true;
                } else if (presetCode != null && !presetCode.equals(draft.exportCode())) {
                    throw new AssertionError("Preset overwrote a nonempty draft");
                }
            }
            if (submittedCode != null && !received && !machine.plan(2).steps.isEmpty()) {
                LinePlan plan = machine.plan(2);
                if (plan.runs != 99_900_000 || !plan.exportCode()
                    .equals(submittedCode)) throw new AssertionError("Full plan changed in transit");
                received = true;
            }
            if (!boxImported && !machine.plan(3).steps.isEmpty()) {
                if (!machine.plan(3).outputs.equals(machine.plan(0).outputs) || machine.plan(3).runs != 5)
                    throw new AssertionError("Box code round trip");
                boxImported = true;
            }
            if (boxImported && !patternDelivered) {
                for (var task : machine.getRecipeThreadTasks()) {
                    if (task.getStation() < 0 && task.getDuration() == 100) patternStarted = true;
                }
                for (ItemStack stack : machine.mOutputBusses.get(0).mInventory) {
                    if (stack == null || !(stack.getItem() instanceof ICraftingPatternItem pattern)) continue;
                    var details = pattern.getPatternForItem(stack, p.worldObj);
                    if (!patternStarted || details == null
                        || details.getCondensedAEOutputs().length != 1
                        || !ProductionLinePattern.matches(details, machine.plan(0))
                        || !stack.getTagCompound()
                            .getString("author")
                            .equals(p.getDisplayName()))
                        throw new AssertionError("Filtered pattern did not round-trip");
                    patternDelivered = true;
                }
            }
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
            if (launched && ++ticks > 2300) throw new AssertionError("Timeout at stage " + stage);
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
            if (!frontShot && ++frames > 160) {
                capture(5);
                frontShot = true;
                frames = 0;
            } else if (sideView && ++frames > 65) {
                capture(13);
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
                    if (!imported) return;
                    press(panel, "line_tab_0");
                }
                case 18 -> press(panel, "line_select_2");
                case 19 -> {
                    if (editor().currentSlot() != 2) return;
                    press(panel, "line_tab_1");
                }
                case 20 -> press(panel, "line_open_presets");
                case 21 -> {
                    if (screen.getPanelManager()
                        .getOpenPanelCount() < 2) return;
                    var picker = screen.getPanelManager()
                        .getTopMostPanel();
                    for (LinePreset preset : LinePreset.values()) {
                        var draft = preset.plan();
                        if (find(picker, "line_preset_" + preset.name()) == null || draft == null
                            || !draft.outputs.containsKey(preset.product()))
                            throw new AssertionError("Missing preset " + preset);
                    }
                    press(picker, "line_preset_PURIFIED_WATER");
                }
                case 22 -> {
                    capture(17);
                    press(
                        screen.getPanelManager()
                            .getTopMostPanel(),
                        "line_preset_PLATINUM");
                }
                case 23 -> {
                    capture(14);
                    press(
                        screen.getPanelManager()
                            .getTopMostPanel(),
                        "line_preset_TITANIUM");
                }
                case 24 -> {
                    capture(15);
                    press(
                        screen.getPanelManager()
                            .getTopMostPanel(),
                        "line_preset_load");
                }
                case 25 -> {
                    if (presetCode == null || screen.getPanelManager()
                        .getOpenPanelCount() != 1) return;
                    LinePlan shown = (LinePlan) editorField("plan");
                    if (shown.steps.isEmpty()) return;
                    if (editor().currentSlot() != 2 || !editor().editing() || !presetCode.equals(shown.exportCode()))
                        throw new AssertionError("Preset did not return as the active draft");
                    capture(16);
                    press(panel, "line_open_presets");
                }
                case 26 -> {
                    if (screen.getPanelManager()
                        .getOpenPanelCount() < 2) return;
                    var picker = screen.getPanelManager()
                        .getTopMostPanel();
                    press(picker, "line_preset_PLATINUM");
                    press(picker, "line_preset_load");
                    press(picker, "line_presets_close");
                }
                case 27 -> {
                    if (screen.getPanelManager()
                        .getOpenPanelCount() != 1) return;
                    if (!presetCode.equals(((LinePlan) editorField("plan")).exportCode()))
                        throw new AssertionError("Preset changed an existing draft");
                    press(panel, "line_clear_current");
                }
                case 28 -> {
                    if (screen.getPanelManager()
                        .getOpenPanelCount() < 2) return;
                    press(
                        screen.getPanelManager()
                            .getTopMostPanel(),
                        "line_clear_confirm");
                }
                case 29 -> {
                    if (!presetCleared || !((LinePlan) editorField("plan")).steps.isEmpty()) return;
                    submittedCode = fullPlanCode();
                    paste(submittedCode);
                }
                case 30 -> {
                    if (!received || !editor().atStepLimit()) return;
                    capture(7);
                    press(panel, "line_tab_4");
                }
                case 31 -> {
                    capture(8);
                    press(panel, "line_chapter_3");
                }
                case 32 -> {
                    capture(9);
                    press(panel, "line_chapter_4");
                }
                case 33 -> press(panel, "line_guide_module_" + LineHardware.POWER);
                case 34 -> {
                    capture(10);
                    press(panel, "line_tab_0");
                }
                case 35 -> press(panel, "line_select_3");
                case 36 -> {
                    if (editor().currentSlot() != 3) return;
                    String boxCode = ProductionLineChecks.example()
                        .rescale(0, 160)
                        .exportBoxCode();
                    if (boxCode.isEmpty() || boxCode.startsWith("GTNR1;")) throw new AssertionError("Missing Box code");
                    paste(boxCode);
                }
                case 37 -> {
                    if (!boxImported) return;
                    press(panel, "line_select_0");
                }
                case 38 -> {
                    if (editor().currentSlot() != 0 || !editor().isLocked()) return;
                    press(panel, "line_tab_2");
                }
                case 39 -> press(panel, "line_encode_filters");
                case 40 -> {
                    if (screen.getPanelManager()
                        .getOpenPanelCount() < 2) return;
                    var dialog = screen.getPanelManager()
                        .getTopMostPanel();
                    ((TextFieldWidget) find(dialog, "line_item_filter")).getStringValue()
                        .setStringValue("0");
                    ((TextFieldWidget) find(dialog, "line_fluid_filter")).getStringValue()
                        .setStringValue("1");
                }
                case 41 -> {
                    capture(11);
                    press(
                        screen.getPanelManager()
                            .getTopMostPanel(),
                        "line_pattern_write");
                }
                case 42 -> {
                    if (!patternDelivered) return;
                    press(panel, "line_tab_0");
                }
                case 43 -> {
                    if (!allAdvancing) return;
                    if (!java.util.Arrays.equals((int[]) editorField("slotUsage"), new int[] { 16, 16, 16, 16 }))
                        return;
                    capture(12);
                    finish(null);
                }
            }
            stage++;
            frames = 0;
        } catch (Throwable error) {
            finish(error);
        }
    }

    private static Object editorField(String name) throws ReflectiveOperationException {
        var session = editor();
        var outer = session.getClass()
            .getDeclaredField("this$0");
        outer.setAccessible(true);
        var field = ProductionLineGui.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(outer.get(session));
    }

    private static void paste(String code) throws ReflectiveOperationException {
        // Exercise both import formats without replacing the user's clipboard.
        var method = ProductionLineGui.Session.class.getDeclaredMethod("paste", String.class);
        method.setAccessible(true);
        method.invoke(editor(), code);
    }

    private static ProductionLineGui.Session editor() {
        var container = (ModularContainer) Minecraft.getMinecraft().thePlayer.openContainer;
        return container.getSyncManager()
            .getMainPSM()
            .findSyncHandlerNullable("lineEditor", ProductionLineGui.Session.class);
    }

    private static String fullPlanCode() {
        StringBuilder code = new StringBuilder("GTNR1");
        var keys = new HashSet<String>();
        // Distinct recipes keep the compressed server reply above the vanilla packet limit as well.
        for (var group : LineRecipe.GROUPS) for (var pool : group) for (var recipe : pool.getAllRecipes()) {
            if (!LineRecipe.supported(pool, recipe) || LineRecipe.moduleLevel(pool, recipe) != 1) continue;
            String key = LineRecipe.key(recipe);
            if (!keys.add(key)) continue;
            code.append(';')
                .append(pool.unlocalizedName)
                .append(',')
                .append(key)
                .append(",100000");
            if (keys.size() == 999) return code.toString();
        }
        throw new AssertionError("Not enough recipes to fill a line");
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
