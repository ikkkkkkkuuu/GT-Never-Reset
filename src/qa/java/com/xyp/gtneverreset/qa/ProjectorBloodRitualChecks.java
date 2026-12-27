package com.xyp.gtneverreset.qa;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Set;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;

import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.widget.WidgetTree;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.client.projector.ProjectorClient;
import com.xyp.gtneverreset.client.projector.ProjectorGui;
import com.xyp.gtneverreset.common.projector.ProjectorBuilder;
import com.xyp.gtneverreset.common.projector.ProjectorMachines;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorSimulation;
import com.xyp.gtneverreset.common.projector.ProjectorSimulationWorld;
import com.xyp.gtneverreset.common.projector.ProjectorSiteSurvey;
import com.xyp.gtneverreset.common.projector.ProjectorStructure;
import com.xyp.gtneverreset.config.ProjectorConfig;
import com.xyp.gtnrlib.animation.StructureDeploymentStyle;
import com.xyp.gtnrlib.gui.widget.PageTabs;
import com.xyp.gtnrlib.gui.widget.ThemedButton;

import WayofTime.alchemicalWizardry.ModBlocks;
import WayofTime.alchemicalWizardry.ModItems;
import WayofTime.alchemicalWizardry.api.event.ItemDrainNetworkEvent;
import WayofTime.alchemicalWizardry.api.items.interfaces.IBindable;
import WayofTime.alchemicalWizardry.api.rituals.RitualComponent;
import WayofTime.alchemicalWizardry.api.rituals.Rituals;
import WayofTime.alchemicalWizardry.api.soulNetwork.SoulNetworkHandler;
import WayofTime.alchemicalWizardry.common.tileEntity.TEMasterStone;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;

@Mod(
    modid = "gtnrprojectorbloodritualqa",
    name = "Blood Magic ritual projector QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class ProjectorBloodRitualChecks {

    private static final ForgeDirection[] DIRECTIONS = { ForgeDirection.NORTH, ForgeDirection.EAST,
        ForgeDirection.SOUTH, ForgeDirection.WEST };
    private static final String BUILD = "gtneverreset.projector.build.";
    private final StringBuilder report = new StringBuilder();
    private final ProjectorPlan plan = new ProjectorPlan();
    private volatile Stage stage = Stage.SETUP;
    private volatile String feedback = "";
    private String owner, key;
    private int stones, ticks, captureAt;
    private long nextRequest;
    private boolean launched, testedOverlap;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || stage == Stage.DONE) return;
        var server = FMLCommonHandler.instance()
            .getMinecraftServerInstance();
        if (server == null || server.getConfigurationManager().playerEntityList.isEmpty()) return;
        var player = (EntityPlayerMP) server.getConfigurationManager().playerEntityList.get(0);
        try {
            if (stage == Stage.SETUP) {
                verifyCatalog();
                prepare(player);
                stage = Stage.OPEN;
                return;
            }
            if (player.worldObj.getTotalWorldTime() < nextRequest) return;
            switch (stage) {
                case REQUEST -> request(player, Stage.NO_TOOL);
                case NO_TOOL -> {
                    if (feedback.isEmpty()) return;
                    assertRefused(player, "ritual_diviner", stones * 100);
                    equip(player, 0);
                    request(player, Stage.LOW_TIER);
                }
                case LOW_TIER -> {
                    if (feedback.isEmpty()) return;
                    assertRefused(player, "ritual_diviner", stones * 100);
                    equip(player, 2);
                    SoulNetworkHandler.setCurrentEssence(owner, stones * 100 - 1);
                    request(player, Stage.LOW_LP);
                }
                case LOW_LP -> {
                    if (feedback.isEmpty()) return;
                    assertRefused(player, "ritual_lp", stones * 100 - 1);
                    SoulNetworkHandler.setCurrentEssence(owner, stones * 100);
                    request(player, Stage.DENIED);
                }
                case DENIED -> {
                    if (feedback.isEmpty()) return;
                    assertRefused(player, "ritual_denied", stones * 100);
                    var existing = Rituals.getRitualList(key)
                        .get(0);
                    player.worldObj.setBlock(
                        plan.x + existing.x(2),
                        plan.y + existing.y(),
                        plan.z + existing.z(2),
                        ModBlocks.ritualStone,
                        existing.stoneType(),
                        3);
                    for (int i = 0; i < player.inventory.mainInventory.length; i++) {
                        ItemStack stack = player.inventory.mainInventory[i];
                        if (stack != null && stack.isItemEqual(new ItemStack(ModBlocks.ritualStone))) {
                            player.inventory.decrStackSize(i, 1);
                            break;
                        }
                    }
                    SoulNetworkHandler.setCurrentEssence(owner, (stones - 1) * 100);
                    request(player, Stage.BUILD);
                }
                case BUILD -> {
                    if (feedback.isEmpty()) return;
                    verifyBuilt(player);
                    player.inventory.setInventorySlotContents(0, null);
                    player.inventoryContainer.detectAndSendChanges();
                    stage = Stage.VIEW;
                }
                default -> {}
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private void verifyCatalog() {
        Set<String> registered = new HashSet<>(Rituals.keyList);
        Set<String> seen = new HashSet<>();
        int score = -1;
        for (int id : ProjectorMachines.supported()) {
            String ritual = ProjectorMachines.ritualKey(id);
            if (ritual == null) continue;
            require(seen.add(ritual) && registered.remove(ritual), "Unexpected or duplicated ritual " + ritual);
            require(ProjectorMachines.ritualId(ritual) == id, "Key did not round-trip " + ritual);
            require(ProjectorMachines.supportedIdOf(ProjectorMachines.stackOf(id)) == id, "Bad icon " + ritual);
            plan.selectMachine(id);
            require(plan.copy().machine == id, "Plan lost " + ritual);
            var shape = ProjectorSimulation.run(plan.settings());
            var components = Rituals.getRitualList(ritual);
            require(shape.failure.isEmpty() && shape.limit.isEmpty(), ritual + ": " + shape.failure + shape.limit);
            require(shape.checked && shape.formed, "Unformed ritual preview " + ritual);
            require(shape.size == components.size() + 1, "Wrong size " + ritual + " " + shape.size);
            require(shape.materials.size() == 2, "Wrong number of material types " + ritual);
            for (var material : shape.materials) {
                var stack = material.stack();
                require(!stack.hasTagCompound() && stack.getItemDamage() == 0, "Synthetic item leaked " + ritual);
                if (stack.isItemEqual(new ItemStack(ModBlocks.blockMasterStone))) {
                    require(material.count() == 1, "Wrong master stone count " + ritual);
                } else {
                    require(
                        stack.isItemEqual(new ItemStack(ModBlocks.ritualStone))
                            && material.count() == components.size(),
                        "Bad ritual stone cost " + ritual);
                }
            }
            for (int i = 0; i < DIRECTIONS.length; i++) verifyDirection(shape, ritual, i + 1);
            report.append(ritual)
                .append(" stones=")
                .append(components.size())
                .append(" directions=4\n");
            if (components.size() > 64 || components.stream()
                .noneMatch(c -> c.stoneType() >= RitualComponent.DUSK)) continue;
            int candidate = (int) components.stream()
                .map(RitualComponent::stoneType)
                .distinct()
                .count();
            if (components.stream()
                .anyMatch(c -> !components.contains(new RitualComponent(c.x(2), c.y(), c.z(2), c.stoneType()))))
                candidate += 10;
            if (candidate > score) {
                score = candidate;
                key = ritual;
                stones = components.size();
            }
        }
        require(registered.isEmpty(), "Missing rituals " + registered);
        require(testedOverlap, "No compatible rituals for overlap check");
        require(key != null, "No suitable survival fixture");
        report.append("Verified ")
            .append(seen.size())
            .append(" rituals. Test build ")
            .append(key)
            .append('\n');
    }

    private void verifyDirection(ProjectorStructure shape, String ritual, int direction) {
        var facing = ExtendedFacing.of(DIRECTIONS[direction - 1]);
        var world = new ProjectorSimulationWorld();
        int[] offset = new int[3];
        for (int i = 0; i < shape.size; i++) {
            facing.getWorldOffset(new int[] { shape.a[i], shape.b[i], shape.c[i] }, offset);
            world.setBlock(offset[0], 128 + offset[1], offset[2], shape.blocks[i], shape.metas[i], 2);
        }
        require(world.getTileEntity(0, 128, 0) instanceof TEMasterStone, "Missing master " + ritual);
        require(
            Rituals.checkDirectionOfRitualValid(world, 0, 128, 0, ritual, direction),
            "Blood Magic rejected " + ritual + " direction=" + direction);
        var master = world.getTileEntity(0, 128, 0);
        int found = Rituals.getDirectionOfRitual(world, 0, 128, 0, ritual);
        require(ProjectorMachines.controllerAt(master) == shape.settings.machine(), "Scan failed " + ritual);
        require(
            ProjectorMachines.directionOf(master)
                .getDirection() == DIRECTIONS[found - 1],
            "Wrong facing " + ritual);
        if (!testedOverlap) {
            for (String other : Rituals.keyList) {
                if (other.equals(ritual)) continue;
                var additions = Rituals.getRitualList(other);
                if (additions.stream()
                    .anyMatch(
                        c -> !world.isAirBlock(c.x(), 128 + c.y(), c.z())
                            && world.getBlockMetadata(c.x(), 128 + c.y(), c.z()) != c.stoneType()))
                    continue;
                for (var c : additions) {
                    world.setBlock(c.x(), 128 + c.y(), c.z(), ModBlocks.ritualStone, c.stoneType(), 2);
                }
                require(
                    Rituals.checkRitualIsValid(world, 0, 128, 0, ritual)
                        && Rituals.checkRitualIsValid(world, 0, 128, 0, other),
                    "Invalid overlap fixture");
                require(ProjectorMachines.controllerAt(master) == 0, "Accepted ambiguous ritual scan");
                report.append("Rejected overlap ")
                    .append(ritual)
                    .append(" + ")
                    .append(other)
                    .append('\n');
                testedOverlap = true;
                break;
            }
        }
    }

    private void prepare(EntityPlayerMP player) {
        require(!player.capabilities.isCreativeMode, "Expected survival");
        ProjectorConfig.partialBuild = false;
        player.worldObj.getGameRules()
            .setOrCreateGameRule("doMobSpawning", "false");
        player.worldObj.getGameRules()
            .setOrCreateGameRule("doDaylightCycle", "false");
        player.worldObj.setWorldTime(2000);
        owner = SoulNetworkHandler.getUsername(player);
        SoulNetworkHandler.setCurrentEssence(owner, stones * 100);
        plan.selectMachine(ProjectorMachines.ritualId(key));
        plan.dimension = player.dimension;
        plan.state = ProjectorPlan.State.LOCKED;
        plan.facing = ExtendedFacing.of(ForgeDirection.EAST);
        plan.display = ProjectorPlan.Display.BLOCKS;
        plan.buildStyle = StructureDeploymentStyle.NONE;
        plan.x = (int) player.posX;
        plan.y = 16;
        plan.z = (int) player.posZ;
        player.worldObj.setBlock(plan.x + 8, plan.y + 7, plan.z - 12, Blocks.stone);
        player.rotationYaw = 34;
        player.rotationPitch = 33;
        player.setPositionAndUpdate(plan.x + 8.5, plan.y + 8, plan.z - 11.5);
        var item = new ItemStack(GameRegistry.findItem("gtneverreset", "multiblock_projector"));
        plan.write(item);
        player.inventory.currentItem = 0;
        player.inventory.setInventorySlotContents(0, item);
        player.inventory.setInventorySlotContents(9, new ItemStack(ModBlocks.blockMasterStone));
        player.inventory.setInventorySlotContents(10, new ItemStack(ModBlocks.ritualStone, stones));
        player.inventoryContainer.detectAndSendChanges();
    }

    private void equip(EntityPlayerMP player, int level) {
        ItemStack tool = new ItemStack(ModItems.itemRitualDiviner, 1, level);
        IBindable.setItemOwner(tool, owner);
        player.inventory.setInventorySlotContents(11, tool);
    }

    private void request(EntityPlayerMP player, Stage waiting) {
        feedback = "";
        stage = waiting;
        nextRequest = player.worldObj.getTotalWorldTime() + 45;
        ProjectorBuilder.request(player, 0, false);
    }

    private void assertRefused(EntityPlayerMP player, String reason, int lp) {
        require(feedback.equals(reason), "Unexpected refusal " + stage + " " + feedback);
        require(player.worldObj.isAirBlock(plan.x, plan.y, plan.z), "Master placed before refusal");
        for (var c : Rituals.getRitualList(key)) {
            require(
                player.worldObj.isAirBlock(plan.x + c.x(2), plan.y + c.y(), plan.z + c.z(2)),
                "Ritual stone not rolled back on " + stage);
        }
        require(SoulNetworkHandler.getCurrentEssence(owner) == lp, "LP lost on " + stage);
        verifyInventory(player, 1, stones);
        report.append(stage)
            .append(" refused without spending LP or materials\n");
    }

    private static void verifyInventory(EntityPlayerMP player, int masters, int stones) {
        for (ItemStack stack : player.inventory.mainInventory) {
            if (stack == null) continue;
            if (stack.isItemEqual(new ItemStack(ModBlocks.blockMasterStone))) masters -= stack.stackSize;
            if (stack.isItemEqual(new ItemStack(ModBlocks.ritualStone))) stones -= stack.stackSize;
        }
        require(masters == 0 && stones == 0, "Inventory mismatch " + masters + " " + stones);
    }

    private void verifyBuilt(EntityPlayerMP player) {
        require(feedback.equals("done"), "Build refused " + feedback);
        var world = player.worldObj;
        require(
            world.getTileEntity(plan.x, plan.y, plan.z) instanceof TEMasterStone master && !master.isRunning,
            "Missing master or unexpected activation");
        require(
            Rituals.checkDirectionOfRitualValid(world, plan.x, plan.y, plan.z, key, 2),
            "Blood Magic rejected actual east-facing build");
        require(key.equals(Rituals.checkValidRitual(world, plan.x, plan.y, plan.z)), "Wrong ritual after placement");
        require(
            ProjectorMachines.controllerAt(world.getTileEntity(plan.x, plan.y, plan.z)) == plan.machine,
            "Projector did not recognize build");
        var survey = new ProjectorSiteSurvey(world, plan.x, plan.y, plan.z, null, ProjectorSimulation::run) {};
        for (int i = 0; i <= stones && !survey.ready(); i++) survey.tick(world);
        var scanned = survey.finish();
        int direction = Rituals.getDirectionOfRitual(world, plan.x, plan.y, plan.z, key);
        require(
            scanned != null && scanned.machine == plan.machine
                && scanned.facing.getDirection() == DIRECTIONS[direction - 1]
                && survey.unresolved() == 0,
            "Live controller survey failed " + survey.status());
        verifyInventory(player, 0, 0);
        require(SoulNetworkHandler.getCurrentEssence(owner) == 0, "Wrong LP charged");
        require(
            player.inventory.getStackInSlot(11)
                .isItemEqual(new ItemStack(ModItems.itemRitualDiviner, 1, 2)),
            "Diviner consumed");
        report.append("Survival verified cost=")
            .append((stones - 1) * 100)
            .append(" LP, 1 master, ")
            .append(stones - 1)
            .append(" blank stones, one prebuilt, diviner retained\n");
    }

    @SubscribeEvent
    public void denyFirstPayment(ItemDrainNetworkEvent event) {
        if (stage == Stage.DENIED && event.itemStack != null && event.itemStack.getItem() == ModItems.itemRitualDiviner)
            event.setCanceled(true);
    }

    @SubscribeEvent
    public void chat(ClientChatReceivedEvent event) {
        if (feedback.isEmpty() && event.message instanceof ChatComponentTranslation message
            && message.getKey()
                .startsWith(BUILD)
            && !message.getKey()
                .equals(BUILD + "started"))
            feedback = message.getKey()
                .substring(BUILD.length());
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (stage == Stage.DONE) {
            if (mc.theWorld != null) {
                mc.theWorld.sendQuittingDisconnectingPacket();
                mc.loadWorld(null);
                mc.displayGuiScreen(new GuiMainMenu());
            }
            mc.shutdown();
            return;
        }
        try {
            require(++ticks < 2000, "Timeout " + stage + " feedback=" + feedback);
            if (!launched && mc.currentScreen != null
                && (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen.getClass()
                    .getSimpleName()
                    .equals("GSGuiMainMenu"))) {
                launched = true;
                mc.gameSettings.clouds = false;
                mc.launchIntegratedServer(
                    "projector-blood-" + System.currentTimeMillis(),
                    "Rituals",
                    new WorldSettings(4L, WorldSettings.GameType.SURVIVAL, false, false, WorldType.FLAT)
                        .enableCommands());
            }
            if (stage == Stage.OPEN && ProjectorClient.plan != null && ProjectorClient.plan.machine == plan.machine) {
                ProjectorClient.open(0);
                stage = Stage.SEARCH;
            } else if (stage == Stage.SEARCH) {
                var screen = ModularScreen.getCurrent();
                if (screen == null || !(screen.getMainPanel() instanceof ProjectorGui gui) || gui.structure() == null)
                    return;
                require(gui.structure().size == stones + 1 && gui.working.machine == plan.machine, "Wrong GUI preview");
                selectPage(gui, ProjectorGui.MACHINES);
                var field = WidgetTree.findFirstWithName(gui, "projector_machine_search", TextFieldWidget.class);
                field.setText("血魔法");
                field.onRemoveFocus(
                    gui.getScreen()
                        .getContext());
                captureAt = ticks + 20;
                stage = Stage.PREVIEW;
            } else if (stage == Stage.VIEW && mc.thePlayer.getHeldItem() == null) {
                mc.thePlayer.rotationYaw = 34;
                mc.thePlayer.rotationPitch = 33;
                mc.gameSettings.hideGUI = true;
                captureAt = ticks + 20;
                stage = Stage.BUILT;
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    @SubscribeEvent
    public void capture(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ticks < captureAt) return;
        var mc = Minecraft.getMinecraft();
        try {
            if (stage == Stage.PREVIEW) {
                screenshot(mc, "ritual-preview.png");
                var gui = (ProjectorGui) ModularScreen.getCurrent()
                    .getMainPanel();
                selectPage(gui, ProjectorGui.PARAMETERS);
                captureAt = ticks + 15;
                stage = Stage.PARAMETERS;
            } else if (stage == Stage.PARAMETERS) {
                screenshot(mc, "ritual-parameters.png");
                mc.thePlayer.closeScreen();
                stage = Stage.REQUEST;
            } else if (stage == Stage.BUILT) {
                screenshot(mc, "ritual-built.png");
                finish(null);
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private static void selectPage(ProjectorGui gui, int page) {
        var tabs = (PageTabs) gui.getChildren()
            .stream()
            .filter(PageTabs.class::isInstance)
            .findFirst()
            .orElseThrow();
        ((ThemedButton<?>) tabs.getChildren()
            .get(page)).onMousePressed(0);
    }

    private static void screenshot(Minecraft mc, String name) {
        ScreenShotHelper.saveScreenshot(new File("."), name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        require(Files.isRegularFile(Path.of("screenshots", name)), "Missing screenshot " + name);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private synchronized void finish(Throwable failure) {
        if (stage == Stage.DONE) return;
        try {
            var trace = new StringWriter();
            if (failure != null) failure.printStackTrace(new PrintWriter(trace));
            Files.writeString(Path.of("rituals.txt"), report);
            Files.writeString(Path.of("result.txt"), failure == null ? "PASS" : "FAIL " + trace);
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
        stage = Stage.DONE;
    }

    private enum Stage {
        SETUP,
        OPEN,
        SEARCH,
        PREVIEW,
        PARAMETERS,
        REQUEST,
        NO_TOOL,
        LOW_TIER,
        LOW_LP,
        DENIED,
        BUILD,
        VIEW,
        BUILT,
        DONE
    }
}
