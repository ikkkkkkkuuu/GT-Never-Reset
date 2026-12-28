package com.xyp.gtnrlib.qa;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.SoundCategory;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.settings.KeyBinding;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.IItemRenderer.ItemRenderType;
import net.minecraftforge.client.MinecraftForgeClient;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;

import com.cleanroommc.modularui.screen.ModularScreen;
import com.gtnewhorizon.gtnhlib.compat.BaublesCompat;
import com.xyp.gtneverreset.client.projector.ProjectorClient;
import com.xyp.gtneverreset.client.projector.ProjectorGui;
import com.xyp.gtneverreset.client.projector.ProjectorStructures;
import com.xyp.gtneverreset.common.item.items.MultiblockProjector;
import com.xyp.gtneverreset.common.projector.ProjectorMachines;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorServer;
import com.xyp.gtneverreset.common.projector.ProjectorStructure;
import com.xyp.gtnrlib.client.animation.ProjectorMotion;
import com.xyp.gtnrlib.client.input.KeyBindingLookup;
import com.xyp.gtnrlib.config.GTNRLibConfig;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.InputEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.enums.ItemList;
import gregtech.common.misc.GTStructureChannels;

@Mod(
    modid = "projectoropenqa",
    name = "Projector Wrist Animation QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class AnimationProjectorChecks {

    // The old gesture waited eight client ticks before sending the open request.
    private static final int MAX_OPEN_TICKS = 7;
    private static final int SETTLE_TICKS = 16;
    private static final int LINE_LENGTH = 12;
    private final File output = new File(System.getProperty("gtnrlib.projector.open.qa.output", "."));
    private final AtomicReference<Consumer<EntityPlayerMP>> serverTask = new AtomicReference<>();
    private volatile Throwable failure;
    private Stage stage = Stage.GIVE_ITEM;
    private Sample sample = Sample.EMPTY;
    private int furnace, assemblyLine;
    private ProjectorPlan.Settings expected;
    private boolean launched, finished, capturedLift, capturedTap;
    private int ticks, entered, wornSlot, hotbar, exitTicks;
    private float normalFov;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (!Boolean.getBoolean("gtnrlib.projector.open.qa")) return;
        FMLCommonHandler.instance().bus().register(this);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getMinecraft();
        if (finished) {
            if (mc.theWorld != null) {
                mc.theWorld.sendQuittingDisconnectingPacket();
                mc.loadWorld(null);
                mc.displayGuiScreen(new GuiMainMenu());
            }
            if (++exitTicks >= 40) mc.shutdown();
            return;
        }
        try {
            require(++ticks < 2200, "Timeout at " + stage);
            if (failure != null) throw new AssertionError("Server setup failed", failure);
            if (!launched && mc.currentScreen != null
                && (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen.getClass()
                    .getSimpleName()
                    .equals("GSGuiMainMenu"))) {
                launched = true;
                mc.gameSettings.setSoundLevel(SoundCategory.MASTER, 0);
                mc.launchIntegratedServer(
                    "projector-open-" + System.currentTimeMillis(),
                    "Projector Wrist Animation QA",
                    new WorldSettings(4, WorldSettings.GameType.SURVIVAL, false, false, WorldType.FLAT));
            }
            var player = mc.thePlayer;
            if (player == null || player.ticksExisted < 25) return;
            switch (stage) {
                case GIVE_ITEM -> {
                    GTNRLibConfig.enableFirstPersonAnimations = true;
                    mc.gameSettings.thirdPersonView = 0;
                    normalFov = mc.gameSettings.fovSetting;
                    hotbar = player.inventory.currentItem;
                    furnace = ProjectorMachines.idOf(ItemList.Machine_Multi_BlastFurnace.get(1));
                    assemblyLine = ProjectorMachines.idOf(ItemList.Machine_Multi_Assemblyline.get(1));
                    require(furnace > 0 && assemblyLine > 0 && furnace != assemblyLine, "Projector QA controllers");
                    expected = new ProjectorPlan().settings();
                    player.rotationPitch = player.prevRotationPitch = 0;
                    player.rotationYaw = player.prevRotationYaw = 0;
                    serverTask.set(AnimationProjectorChecks::giveProjector);
                    enter(Stage.WAIT_HELD);
                }
                case WAIT_HELD -> {
                    if (isProjector(player.getHeldItem()) && mc.currentScreen == null
                        && expected.equals(ProjectorPlan.read(player.getHeldItem()).settings())) enter(Stage.HELD);
                }
                case WAIT_GUI -> checkGui();
                case WAIT_WORN -> {
                    if (player.getHeldItem() != null || mc.currentScreen != null) return;
                    IInventory baubles = BaublesCompat.getBaubles(player);
                    if (baubles == null) return;
                    for (int slot = 0; slot < baubles.getSizeInventory(); slot++) {
                        if (!isProjector(baubles.getStackInSlot(slot))) continue;
                        wornSlot = -slot - 1;
                        enter(Stage.WORN);
                        return;
                    }
                }
                default -> {}
            }
        } catch (Throwable error) {
            finish(error);
        }
    }

    // The real GUI stays open, but its panel has not yet covered the world and the player's arms.
    @SubscribeEvent
    public void beforeGui(GuiScreenEvent.DrawScreenEvent.Pre event) {
        if (finished || (stage != Stage.LIFT && stage != Stage.DRAFT && stage != Stage.RESTORE_DRAFT)
            || !ModularScreen.isActive("gtneverreset", "multiblock_projector")) return;
        var mc = Minecraft.getMinecraft();
        try {
            var motion = ProjectorMotion.of(mc.thePlayer);
            if (stage == Stage.DRAFT || stage == Stage.RESTORE_DRAFT) {
                int id = stage == Stage.DRAFT ? assemblyLine : furnace;
                require(ticks - entered < 120, "Wrist did not follow the open GUI draft " + id);
                if (motion == null || motion.previewMachine() != id || motion.previewBlocks() == 0) return;
                require(ProjectorPlan.read(mc.thePlayer.getHeldItem()).machine == furnace,
                    "Changing the draft must not overwrite the held projector before closing");
                var gui = (ProjectorGui) ModularScreen.getCurrent().getMainPanel();
                var shape = gui.structure();
                require(shape != null && shape.settings.machine() == id && shape.size == motion.previewBlocks(),
                    "Wrist matches the unsaved GUI preview");
                if (stage == Stage.DRAFT) {
                    capture(mc, "projector-draft-assembly-line");
                    gui.selectMachine(furnace);
                    enter(Stage.RESTORE_DRAFT);
                } else enter(Stage.CAPTURE_GUI);
                return;
            }
            String prefix = wornSlot < 0 ? "projector-worn" : "projector-held";
            if (!capturedLift && ticks - entered >= 3) {
                capture(mc, prefix + "-lifting");
                capturedLift = true;
            }
            if (ticks - entered < SETTLE_TICKS) return;
            require(motion != null && motion.lift(1) > .8f && motion.deploy(1) > .8f, "Raised and deployed " + prefix);
            require(motion.previewMachine() == furnace && motion.previewBlocks() > 0, "Furnace preview on " + prefix);
            capture(mc, prefix + "-raised");
            if (wornSlot < 0) enter(Stage.CAPTURE_GUI);
            else {
                ((ProjectorGui) ModularScreen.getCurrent().getMainPanel()).selectMachine(assemblyLine);
                enter(Stage.DRAFT);
            }
        } catch (Throwable error) {
            finish(error);
        }
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        if (finished || event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getMinecraft();
        var player = mc.thePlayer;
        if (player == null) return;
        try {
            int elapsed = ticks - entered;
            if (stage == Stage.INSPECT && sample == Sample.FURNACE && !capturedTap && elapsed >= 10) {
                capture(mc, "projector-tap");
                capturedTap = true;
            }
            if (elapsed < SETTLE_TICKS && stage != Stage.CAPTURE_GUI && stage != Stage.LOWER) return;
            ItemStack held = player.getHeldItem();
            var motion = ProjectorMotion.of(player);
            switch (stage) {
                case HELD -> {
                    require(
                        "gtneverreset:multiblock_projector".equals(held.getIconIndex().getIconName()),
                        "Projector uses its original item sprite");
                    require(MinecraftForgeClient.getItemRenderer(held, ItemRenderType.INVENTORY) == null,
                        "Inventory keeps the flat sprite");
                    require(motion != null && motion.deploy(1) < .1f, "Idle wrist is folded");
                    if (sample == Sample.FURNACE) capture(mc, "projector-held");
                    require(MinecraftForgeClient.getItemRenderer(held, ItemRenderType.ENTITY) != null,
                        "Dropped projector has a 3D renderer");
                    var inspect = KeyBindingLookup.find("gtnrlib.key.inspect_block", null);
                    require(inspect != null, "Inspect binding registered");
                    KeyBinding.onTick(inspect.getKeyCode());
                    FMLCommonHandler.instance().bus().post(new InputEvent.KeyInputEvent());
                    enter(Stage.INSPECT);
                }
                case INSPECT -> {
                    if (elapsed < 20) return;
                    require(motion != null && motion.lift(1) > .8f && mc.currentScreen == null, "Inspect raised wrist");
                    require(motion.deploy(1) > .8f, "Inspect deployed " + sample);
                    require(expected.equals(ProjectorPlan.read(held).settings()), "Synchronized held plan " + sample);
                    if (expected.machine() == 0) {
                        require(motion.previewMachine() == 0 && motion.previewBlocks() == 0, "Cleared preview " + sample);
                    } else {
                        if (motion.previewMachine() == 0 && elapsed < 31) return;
                        checkPreview(motion);
                    }
                    capture(mc, sample.screenshot);
                    enter(Stage.END_INSPECT);
                }
                case END_INSPECT -> {
                    if (motion == null || motion.lift(1) > .05f || motion.deploy(1) > .05f) return;
                    if (sample != Sample.RESTORED) {
                        nextSample();
                        return;
                    }
                    enter(Stage.WAIT_GUI);
                    held.getItem().onItemRightClick(held, mc.theWorld, player);
                }
                case CAPTURE_GUI -> {
                    capture(mc, wornSlot < 0 ? "projector-worn-gui" : "projector-held-gui");
                    player.closeScreen();
                    enter(Stage.LOWER);
                }
                case LOWER -> {
                    if (elapsed < 3 || mc.currentScreen != null) return;
                    capture(mc, wornSlot < 0 ? "projector-worn-lowering" : "projector-held-lowering");
                    enter(Stage.RETRACTED);
                }
                case RETRACTED -> {
                    require(motion != null && motion.lift(1) < .1f && motion.deploy(1) < .1f, "Retracted after close");
                    if (wornSlot < 0) {
                        capture(mc, "projector-worn-retracted");
                        player.inventory.currentItem = otherSlot(hotbar);
                        enter(Stage.WORN_TOOL);
                        return;
                    }
                    capture(mc, "projector-held-retracted");
                    player.rotationPitch = player.prevRotationPitch = 12;
                    var plan = ProjectorPlan.read(held);
                    plan.state = ProjectorPlan.State.FOLLOW;
                    ProjectorClient.send(0, plan);
                    enter(Stage.FOLLOW);
                }
                case FOLLOW -> {
                    if (ProjectorClient.structure == null || !ProjectorClient.visible) return;
                    require(ProjectorPlan.read(held).state == ProjectorPlan.State.FOLLOW, "Following crosshair");
                    require(motion != null && motion.deploy(1) > .8f && motion.lock(1) < .1f, "Tracking wrist");
                    checkPreview(motion);
                    capture(mc, "projector-follow");
                    ProjectorClient.lockKey(false);
                    enter(Stage.LOCKED);
                }
                case LOCKED -> {
                    require(ProjectorPlan.read(held).state == ProjectorPlan.State.LOCKED, "Locked plan");
                    require(motion != null && motion.lock(1) > .8f, "Locked wrist");
                    checkPreview(motion);
                    capture(mc, "projector-locked");
                    player.rotationPitch = player.prevRotationPitch = 0;
                    frontView(mc, true);
                    enter(Stage.FRONT);
                }
                case FRONT -> {
                    capture(mc, "projector-locked-front");
                    frontView(mc, false);
                    player.inventory.currentItem = otherSlot(hotbar);
                    enter(Stage.SWITCHED);
                }
                case SWITCHED -> {
                    require(held != null && held.getItem() == Items.apple && motion == null, "Released wrist on switch");
                    capture(mc, "projector-switched");
                    player.inventory.currentItem = hotbar;
                    GTNRLibConfig.enableFirstPersonAnimations = false;
                    enter(Stage.DISABLED);
                }
                case DISABLED -> {
                    require(isProjector(held) && motion == null, "Animation opt-out releases the wrist");
                    require(MinecraftForgeClient.getItemRenderer(held, ItemRenderType.ENTITY) == null,
                        "Animation opt-out releases dropped items");
                    capture(mc, "projector-disabled");
                    GTNRLibConfig.enableFirstPersonAnimations = true;
                    serverTask.set(AnimationProjectorChecks::wearProjector);
                    enter(Stage.WAIT_WORN);
                }
                case WORN -> {
                    require(held == null && motion != null && motion.deploy(1) < .1f, "Worn with empty hand");
                    capture(mc, "projector-worn");
                    frontView(mc, true);
                    enter(Stage.WORN_FRONT);
                }
                case WORN_FRONT -> {
                    capture(mc, "projector-worn-front");
                    frontView(mc, false);
                    enter(Stage.WAIT_GUI);
                    ProjectorClient.open(wornSlot);
                }
                case WORN_TOOL -> {
                    require(held != null && held.getItem() == Items.apple && motion != null, "Worn with another item");
                    capture(mc, "projector-worn-tool");
                    player.inventory.currentItem = hotbar;
                    serverTask.set(p -> p.setCurrentItemOrArmor(3, new ItemStack(Items.iron_chestplate)));
                    enter(Stage.ARMORED);
                }
                case ARMORED -> {
                    if (player.getCurrentArmor(2) == null) return;
                    capture(mc, "projector-armored");
                    require(ProjectorMotion.inspect(), "Inspect while wearing the terminal");
                    enter(Stage.ARMORED_INSPECT);
                }
                case ARMORED_INSPECT -> {
                    if (elapsed < 20) return;
                    require(motion != null && motion.deploy(1) > .8f, "Deployed armored projector");
                    checkPreview(motion);
                    capture(mc, "projector-armored-inspect");
                    finish(null);
                }
                default -> {}
            }
        } catch (Throwable error) {
            finish(error);
        }
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var work = serverTask.getAndSet(null);
        if (work == null) return;
        try {
            var players = FMLCommonHandler.instance().getMinecraftServerInstance()
                .getConfigurationManager().playerEntityList;
            work.accept((EntityPlayerMP) players.get(0));
        } catch (Throwable error) {
            failure = error;
        }
    }

    private void enter(Stage next) {
        stage = next;
        entered = ticks;
    }

    private void frontView(Minecraft mc, boolean front) {
        mc.gameSettings.thirdPersonView = front ? 2 : 0;
        mc.gameSettings.fovSetting = front ? 30 : normalFov;
    }

    private void checkGui() {
        int elapsed = ticks - entered;
        String description = wornSlot < 0 ? "Worn projector" : "Held projector";
        require(elapsed <= MAX_OPEN_TICKS, description + " GUI did not open within " + MAX_OPEN_TICKS + " ticks");
        if (ModularScreen.isActive("gtneverreset", "multiblock_projector")) {
            System.out.println("[projector-open-qa] " + description + " GUI opened in " + elapsed + " client ticks");
            capturedLift = false;
            enter(Stage.LIFT);
        }
    }

    private static int otherSlot(int current) {
        return (current + 1) % 9;
    }

    private void nextSample() {
        sample = Sample.values()[sample.ordinal() + 1];
        var plan = new ProjectorPlan();
        if (sample == Sample.ASSEMBLY) {
            plan.selectMachine(assemblyLine);
            plan.setChannel(GTStructureChannels.STRUCTURE_LENGTH.get(), LINE_LENGTH);
        } else if (sample != Sample.CLEARED) plan.selectMachine(furnace);
        expected = plan.settings();
        // Only the server changes the stack. Wait for the real slot update before triggering inspection.
        serverTask.set(player -> ProjectorServer.applyPlan(player, 0, plan.writeToNBT()));
        enter(Stage.WAIT_HELD);
    }

    private void checkPreview(ProjectorMotion motion) throws IOException {
        require(motion.previewMachine() == expected.machine() && motion.previewBlocks() > 0,
            "Expected machine " + expected.machine() + " on wrist, found " + motion.previewMachine());
        // Read the simulation only after the wrist is ready so this check cannot warm its cache.
        var shape = ProjectorStructures.get(expected);
        require(shape != null && shape.settings.equals(expected) && shape.size == motion.previewBlocks(),
            "Wrist block count differs from the selected structure " + sample);
        if (sample == Sample.ASSEMBLY)
            require(shape.maxA - shape.minA + 1 == LINE_LENGTH, "Assembly line length channel");
        if (stage == Stage.INSPECT && (sample == Sample.FURNACE || sample == Sample.ASSEMBLY)) {
            exportExample(shape, ProjectorPlan.read(Minecraft.getMinecraft().thePlayer.getHeldItem()));
        }
        System.out.println("[projector-open-qa] " + stage + " " + sample + " machine=" + motion.previewMachine()
            + " blocks=" + motion.previewBlocks());
    }

    // Compact occupied-cell examples for the offline viewer. Do not export player, world or inventory data.
    private void exportExample(ProjectorStructure shape, ProjectorPlan plan) throws IOException {
        int[] box = shape.worldBounds(plan.facing);
        int width = box[3] - box[0] + 1, height = box[4] - box[1] + 1, depth = box[5] - box[2] + 1;
        char[] cells = new char[width * height * depth];
        Arrays.fill(cells, '.');
        int[] point = new int[3];
        for (int i = 0; i < shape.size; i++) {
            Block block = shape.blocks[i];
            if (block == null || block == Blocks.air) continue;
            plan.facing.getWorldOffset(new int[] { shape.a[i], shape.b[i], shape.c[i] }, point);
            int index = point[0] - box[0] + width * (point[2] - box[2] + depth * (point[1] - box[1]));
            cells[index] = '#';
        }
        var result = "[" + width + "," + height + "," + depth + ",\"" + new String(cells) + "\"]";
        Files.writeString(new File(output, sample.name() + ".json").toPath(), result);
    }

    private static void giveProjector(EntityPlayerMP player) {
        var stack = new ItemStack(GameRegistry.findItem("gtneverreset", "multiblock_projector"));
        new ProjectorPlan().write(stack);
        player.inventory.setInventorySlotContents(player.inventory.currentItem, stack);
        player.inventory.setInventorySlotContents(otherSlot(player.inventory.currentItem), new ItemStack(Items.apple));
        player.inventoryContainer.detectAndSendChanges();
    }

    private static void wearProjector(EntityPlayerMP player) {
        ItemStack held = player.getHeldItem();
        require(isProjector(held), "Server still has the held projector");
        var plan = ProjectorPlan.read(held);
        require(plan.state == ProjectorPlan.State.LOCKED, "Server received the lock");
        plan.state = ProjectorPlan.State.IDLE;
        plan.write(held);
        IInventory baubles = BaublesCompat.getBaubles(player);
        require(baubles != null, "Baubles inventory available");
        for (int slot = 0; slot < baubles.getSizeInventory(); slot++) {
            if (baubles.getStackInSlot(slot) != null || !baubles.isItemValidForSlot(slot, held)) continue;
            baubles.setInventorySlotContents(slot, held);
            baubles.markDirty();
            player.inventory.setInventorySlotContents(player.inventory.currentItem, null);
            player.inventoryContainer.detectAndSendChanges();
            return;
        }
        throw new AssertionError("No available bauble slot for the projector");
    }

    private static boolean isProjector(ItemStack stack) {
        return stack != null && stack.getItem() instanceof MultiblockProjector;
    }

    private void capture(Minecraft mc, String name) throws IOException {
        var image = new File(output, "screenshots/" + name + ".png");
        Files.deleteIfExists(image.toPath());
        ScreenShotHelper.saveScreenshot(output, name + ".png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        require(image.length() > 0, "Screenshot written: " + name);
    }

    private void finish(Throwable error) {
        if (error != null) error.printStackTrace();
        try {
            Files.writeString(new File(output, "result.txt").toPath(), error == null ? "PASS\n" : "FAIL " + error + "\n");
        } catch (IOException writeError) {
            throw new IllegalStateException(writeError);
        } finally {
            finished = true;
        }
    }

    private static void require(boolean valid, String message) {
        if (!valid) throw new AssertionError(message);
    }

    private enum Sample {
        EMPTY("projector-inspect-empty"),
        FURNACE("projector-inspect"),
        ASSEMBLY("projector-inspect-assembly-line"),
        CLEARED("projector-inspect-cleared"),
        RESTORED("projector-inspect-restored");

        private final String screenshot;

        Sample(String screenshot) {
            this.screenshot = screenshot;
        }
    }

    private enum Stage {
        GIVE_ITEM,
        WAIT_HELD,
        HELD,
        INSPECT,
        END_INSPECT,
        WAIT_GUI,
        LIFT,
        DRAFT,
        RESTORE_DRAFT,
        CAPTURE_GUI,
        LOWER,
        RETRACTED,
        FOLLOW,
        LOCKED,
        FRONT,
        SWITCHED,
        DISABLED,
        WAIT_WORN,
        WORN,
        WORN_FRONT,
        WORN_TOOL,
        ARMORED,
        ARMORED_INSPECT
    }
}
