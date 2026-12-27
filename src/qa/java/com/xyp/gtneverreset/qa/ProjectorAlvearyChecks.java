package com.xyp.gtneverreset.qa;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.IInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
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
import com.xyp.gtneverreset.common.packet.ProjectorBuildActionPacket.Action;
import com.xyp.gtneverreset.common.projector.ProjectorBuildActions;
import com.xyp.gtneverreset.common.projector.ProjectorBuilder;
import com.xyp.gtneverreset.common.projector.ProjectorControllerSurvey;
import com.xyp.gtneverreset.common.projector.ProjectorMachines;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorSimulation;
import com.xyp.gtneverreset.common.projector.ProjectorSiteSurvey;
import com.xyp.gtneverreset.common.projector.ProjectorStructure;
import com.xyp.gtneverreset.config.ProjectorConfig;
import com.xyp.gtnrlib.animation.StructureDeploymentStyle;
import com.xyp.gtnrlib.gui.widget.CycleDropdown;
import com.xyp.gtnrlib.gui.widget.PageTabs;
import com.xyp.gtnrlib.gui.widget.ThemedButton;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.features.IWirelessTermHandler;
import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.api.networking.security.PlayerSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEItemStack;
import appeng.tile.networking.TileWireless;
import appeng.tile.storage.TileDrive;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import forestry.api.multiblock.IAlvearyComponent;
import forestry.api.multiblock.IAlvearyController;
import forestry.core.multiblock.MultiblockRegistry;

@Mod(
    modid = "gtnrprojectoralvearyqa",
    name = "Forestry alveary projector QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class ProjectorAlvearyChecks {

    private static final String BUILD = "gtneverreset.projector.build.";
    private final ProjectorPlan plan = new ProjectorPlan();
    private final StringBuilder report = new StringBuilder();
    private volatile Stage stage = Stage.SETUP;
    private volatile String feedback = "";
    private volatile boolean busy;
    private ProjectorStructure shape;
    private Block hive;
    private ItemStack projector;
    private TileWireless access;
    private IMEMonitor<IAEItemStack> me;
    private IInventory inventory;
    private int ticks, captureAt, exitTicks, changed;
    private long nextRequest;
    private boolean launched;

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
        var world = player.worldObj;
        try {
            if (world.getTotalWorldTime() < nextRequest) return;
            switch (stage) {
                case SETUP -> {
                    setup(player);
                    stage = Stage.POWER;
                }
                case POWER -> {
                    if (!access.isActive() || access.getLocatableSerial() == 0) return;
                    seed(player);
                    stage = Stage.OPEN;
                }
                case REQUEST -> {
                    var draft = ProjectorPlan.read(player.getHeldItem());
                    if (!draft.choices.equals(plan.choices)) return;
                    require(draft.cellChoices.equals(plan.cellChoices), "Roof menu changed individual overrides");
                    world.setBlock(plan.x - 2, plan.y + 1, plan.z, Blocks.stone);
                    request(player, Stage.BLOCKED);
                }
                case BLOCKED -> {
                    require("alveary_obstructed".equals(feedback), "Blocked roof " + feedback);
                    verifyBalances(player, 2);
                    require(world.isAirBlock(plan.x, plan.y, plan.z), "Partial build while blocked");
                    world.setBlock(plan.x - 2, plan.y + 1, plan.z, Blocks.glass);
                    world.setBlock(plan.x + 1, plan.y + 2, plan.z, hive);
                    request(player, Stage.ABOVE);
                }
                case ABOVE, BELOW -> {
                    int y = plan.y + (stage == Stage.ABOVE ? 2 : -2);
                    require("alveary_obstructed".equals(feedback), "Neighbor check failed " + stage + " " + feedback);
                    verifyBalances(player, 2);
                    require(
                        world.isAirBlock(plan.x, plan.y, plan.z) && world.getBlock(plan.x + 1, y, plan.z) == hive,
                        "Changed site next to another alveary");
                    world.setBlockToAir(plan.x + 1, y, plan.z);
                    if (stage == Stage.ABOVE) {
                        world.setBlock(plan.x + 1, plan.y - 2, plan.z, hive);
                        request(player, Stage.BELOW);
                        return;
                    }
                    report.append("Adjacent parts above and below blocked construction before ME extraction.\n");
                    request(player, Stage.ASSEMBLED);
                }
                case ASSEMBLED -> {
                    require("done".equals(feedback) && changed == 36, "Build " + feedback + " count=" + changed);
                    verifyBalances(player, 1);
                    verifyAssembly(world);
                    scan(player);
                    stage = Stage.SCANNING;
                }
                case SCANNING -> {
                    var scanned = ProjectorPlan.read(player.getHeldItem());
                    if (!scanned.isPlaced()) return;
                    player.setSneaking(false);
                    require(scanned.x == plan.x && scanned.y == plan.y && scanned.z == plan.z, "Wrong anchor");
                    compare(scanned);
                    request(player, Stage.RECHECK);
                }
                case RECHECK -> {
                    require("done".equals(feedback) && changed == 0, "Rebuild changed " + changed + " cells");
                    verifyBalances(player, 1);
                    inventory = (IInventory) verifyAssembly(world).getBeeInventory();
                    report.append(
                        "Stone blocked, glass allowed. ME charged 36 once. Noncentral scan preserved all cells.\n");
                    projector = player.getHeldItem();
                    player.inventory.setInventorySlotContents(0, null);
                    player.inventoryContainer.detectAndSendChanges();
                    player.setPositionAndUpdate(plan.x + 3.5, plan.y + 2, plan.z - 4.5);
                    stage = Stage.VIEW;
                }
                case PROTECT -> {
                    player.inventory.setInventorySlotContents(0, projector);
                    inventory.setInventorySlotContents(inventory.getSizeInventory() - 1, new ItemStack(Items.diamond));
                    request(player, Stage.BUSY);
                }
                case BUSY -> {
                    require(
                        busy && inventory.getStackInSlot(inventory.getSizeInventory() - 1)
                            .getItem() == Items.diamond,
                        "Occupied hive not protected");
                    verifyAssembly(world);
                    inventory.setInventorySlotContents(inventory.getSizeInventory() - 1, null);
                    request(player, Stage.EMPTY);
                }
                case EMPTY -> {
                    require("removed".equals(feedback) && changed == 36, "Removal " + feedback + " count=" + changed);
                    require(world.getBlock(plan.x - 2, plan.y + 1, plan.z) == Blocks.glass, "Air ring destroyed");
                    report.append("Occupied hive preserved. Empty hive dismantled 36 blocks.\n");
                    finish(null);
                }
                default -> {}
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private void setup(EntityPlayerMP player) {
        require(!player.capabilities.isCreativeMode, "Expected survival");
        ProjectorConfig.partialBuild = false;
        hive = GameRegistry.findBlock("Forestry", "alveary");
        plan.selectMachine(ProjectorMachines.supportedIdOf(new ItemStack(hive)));
        require(ProjectorMachines.isAlveary(plan.machine), "Missing alveary");
        plan.state = ProjectorPlan.State.LOCKED;
        plan.dimension = player.dimension;
        plan.x = (int) player.posX;
        plan.y = 14;
        plan.z = (int) player.posZ;
        plan.facing = ExtendedFacing.of(ForgeDirection.EAST);
        plan.buildStyle = StructureDeploymentStyle.NONE;
        plan.display = ProjectorPlan.Display.BLOCKS;
        prepareChoices();
        var world = player.worldObj;
        world.getGameRules()
            .setOrCreateGameRule("doMobSpawning", "false");
        world.getGameRules()
            .setOrCreateGameRule("doDaylightCycle", "false");
        world.setWorldTime(2000);
        int x = plan.x + 3, y = plan.y - 4, z = plan.z - 5;
        world.setBlock(x, plan.y + 1, z, Blocks.stone);
        player.setPositionAndUpdate(x + .5, plan.y + 2, z + .5);
        var defs = AEApi.instance()
            .definitions();
        world.setBlock(
            x,
            y,
            z,
            defs.blocks()
                .energyCellCreative()
                .maybeBlock()
                .get());
        world.setBlock(
            x + 1,
            y,
            z,
            defs.blocks()
                .drive()
                .maybeBlock()
                .get());
        world.setBlock(
            x - 1,
            y,
            z,
            defs.blocks()
                .wireless()
                .maybeBlock()
                .get());
        ((TileDrive) world.getTileEntity(x + 1, y, z)).getInternalInventory()
            .setInventorySlotContents(
                0,
                defs.items()
                    .cell4k()
                    .maybeStack(1)
                    .get());
        access = (TileWireless) world.getTileEntity(x - 1, y, z);
        access.setOrientation(ForgeDirection.WEST, ForgeDirection.UP);
    }

    private void prepareChoices() {
        var base = ProjectorSimulation.run(plan.settings());
        require(
            base.size == 36 && base.materials.size() == 2 && base.checked && base.formed && base.failure.isEmpty(),
            "Default layout " + base.failure);
        var expected = new HashMap<Long, String>();
        int modules = 0, roofs = 0;
        for (int i = 0; i < base.size; i++) {
            var choice = base.choiceAt(i);
            long key = ProjectorPlan.pack(base.a[i], base.b[i], base.c[i]);
            int[] p = offset(base, i, plan.facing);
            if (p[1] == 2) {
                for (int meta = 0; meta < 6; meta++) require(choice.find(slab(meta)) != null, "Missing roof " + meta);
                plan.chooseBlock(choice, slab(1));
                if (roofs < 5) plan.cellChoices.put(key, slab(roofs == 0 ? 0 : roofs + 1));
                roofs++;
            } else if (p[1] < 0 || p[1] == 0 && (p[0] != 0 || p[2] != 0)) {
                modules++;
                for (int meta = 0; meta <= 7; meta++)
                    require((choice.find(module(meta)) != null) == (meta != 1), "Bad module list " + meta);
                if (p[0] == 1 && p[1] == 0 && p[2] == 0) plan.cellChoices.put(key, module(6));
                if (p[1] == -1 && p[0] == 0 && p[2] == 0) plan.cellChoices.put(key, module(2));
                if (p[1] == -1 && p[2] == -1) plan.cellChoices.put(key, module(4 + p[0]));
                if (p[1] == 0 && p[0] == 0 && p[2] == -1) plan.cellChoices.put(key, module(7));
            } else require(choice == null, "Editable center or entrance");
            expected.put(
                ProjectorPlan.pack(p[0], p[1], p[2]),
                plan.cellChoices.getOrDefault(key, p[1] == 2 ? slab(1) : module(0)));
        }
        require(modules == 17 && roofs == 9, "Invalid choice counts");
        shape = ProjectorSimulation.run(
            plan.copy()
                .settings());
        require(
            MultiblockRegistry.getControllersFromWorld(base.world) == null
                && MultiblockRegistry.getControllersFromWorld(shape.world) == null,
            "Forestry retained the projector preview world");
        var need = new HashMap<String, Integer>();
        need.put(module(0), 21);
        for (int meta = 2; meta <= 7; meta++) need.put(module(meta), 1);
        for (int meta = 0; meta < 6; meta++) need.put(slab(meta), meta == 1 ? 4 : 1);
        for (var m : shape.materials) require(
            Integer.valueOf(m.count())
                .equals(need.remove(ProjectorPlan.blockKey(m.stack()))),
            "Wrong cost " + m);
        require(need.isEmpty(), "Missing materials " + need);
        for (var side : List.of(ForgeDirection.EAST, ForgeDirection.SOUTH, ForgeDirection.WEST, ForgeDirection.NORTH)) {
            var facing = ExtendedFacing.of(side);
            require(
                ProjectorMachines.validFacings(plan.machine)
                    .test(facing),
                "Invalid facing " + side);
            require(expected.size() == 36 && expected.equals(layout(shape, facing)), "Bad rotation " + side);
            var rotated = new HashMap<Long, String>();
            expected.forEach(
                (key, block) -> rotated.put(
                    ProjectorPlan
                        .pack(-ProjectorPlan.unpackC(key), ProjectorPlan.unpackB(key), ProjectorPlan.unpackA(key)),
                    block));
            expected = rotated;
        }
        report.append("Four orientations, 17 module slots, six module variants and six slab types\n");
    }

    private String module(int meta) {
        return ProjectorPlan.blockKey(new ItemStack(hive, 1, meta));
    }

    private static String slab(int meta) {
        return ProjectorPlan.blockKey(new ItemStack(Blocks.wooden_slab, 1, meta));
    }

    private static int[] offset(ProjectorStructure s, int i, ExtendedFacing facing) {
        int[] p = new int[3];
        facing.getWorldOffset(new int[] { s.a[i], s.b[i], s.c[i] }, p);
        return p;
    }

    private static Map<Long, String> layout(ProjectorStructure s, ExtendedFacing facing) {
        var cells = new HashMap<Long, String>();
        for (int i = 0; i < s.size; i++) {
            int[] p = offset(s, i, facing);
            cells.put(ProjectorPlan.pack(p[0], p[1], p[2]), ProjectorPlan.blockKey(s.items[i]));
        }
        return cells;
    }

    private void seed(EntityPlayerMP player) {
        IStorageGrid storage = access.getGrid()
            .getCache(IStorageGrid.class);
        me = storage.getItemInventory();
        for (var material : shape.materials) {
            var stack = AEItemStack.create(material.stack())
                .setStackSize(material.count() * 2L);
            require(
                me.injectItems(stack, Actionable.MODULATE, new PlayerSource(player, null)) == null,
                "ME seed failed");
        }
        var terminal = new ItemStack(GameRegistry.findItem("gtneverreset", "wireless_dual_interface_terminal"));
        ((IWirelessTermHandler) terminal.getItem())
            .setEncryptionKey(terminal, String.valueOf(access.getLocatableSerial()), "Alveary QA");
        ((IAEItemPowerStorage) terminal.getItem()).injectAEPower(terminal, 100000);
        projector = new ItemStack(GameRegistry.findItem("gtneverreset", "multiblock_projector"));
        var initial = plan.copy();
        initial.choices.clear();
        initial.write(projector);
        player.inventory.currentItem = 0;
        player.inventory.setInventorySlotContents(0, projector);
        player.inventory.setInventorySlotContents(1, terminal);
        player.inventoryContainer.detectAndSendChanges();
        verifyBalances(player, 2);
    }

    private void verifyBalances(EntityPlayerMP player, int sets) {
        for (var material : shape.materials) {
            var stack = material.stack();
            for (var held : player.inventory.mainInventory)
                require(held == null || !stack.isItemEqual(held), "Unexpected material in backpack " + stack);
            var actual = me.extractItems(
                AEItemStack.create(stack)
                    .setStackSize(1000),
                Actionable.SIMULATE,
                new PlayerSource(player, null));
            require(actual != null && actual.getStackSize() == sets * material.count(), "Wrong ME balance " + stack);
        }
    }

    private void request(EntityPlayerMP player, Stage waiting) {
        stage = waiting;
        feedback = "";
        changed = -1;
        nextRequest = player.worldObj.getTotalWorldTime() + 45;
        if (waiting == Stage.BUSY || waiting == Stage.EMPTY)
            ProjectorBuildActions.request(player, 0, Action.DISMANTLE, false);
        else ProjectorBuilder.request(player, 0, false);
    }

    private IAlvearyController verifyAssembly(World world) {
        var controller = ((IAlvearyComponent<?>) world.getTileEntity(plan.x, plan.y, plan.z)).getMultiblockLogic()
            .getController();
        require(
            controller.isAssembled() && controller.getComponents()
                .size() == 27,
            "Forestry assembly " + controller.getLastValidationError());
        int entrances = 0;
        for (int i = 0; i < shape.size; i++) {
            var p = offset(shape, i, plan.facing);
            int x = plan.x + p[0], y = plan.y + p[1], z = plan.z + p[2];
            int meta = world.getBlockMetadata(x, y, z);
            if (p[1] != 2) {
                require(
                    ((IAlvearyComponent<?>) world.getTileEntity(x, y, z)).getMultiblockLogic()
                        .getController() == controller,
                    "Component on different controller");
                if (meta == 1) {
                    require(p[1] == 1 && (p[0] == 0 || p[2] == 0), "Misplaced entrance");
                    entrances++;
                    meta = 0;
                }
            }
            require(
                world.getBlock(x, y, z) == shape.blocks[i] && meta == shape.items[i].getItemDamage(),
                "Cell mismatch " + x + " " + y + " " + z);
        }
        require(entrances == 5, "Entrance count " + entrances);
        return controller;
    }

    private void scan(EntityPlayerMP player) {
        int x = plan.x + 1;
        var world = player.worldObj;
        require(
            ProjectorMachines.controllerAt(world.getTileEntity(x, plan.y, plan.z)) == plan.machine,
            "Module lookup");
        var survey = new ProjectorSiteSurvey(world, x, plan.y, plan.z, null, ProjectorSimulation::run) {};
        for (int i = 0; i < 40 && !survey.ready(); i++) survey.tick(world);
        require(
            survey.ready() && survey.unresolved() == 0,
            "Manual scan " + survey.status() + "/" + survey.unresolved());
        compare(survey.finish());
        var blank = new ProjectorPlan();
        blank.buildStyle = StructureDeploymentStyle.NONE;
        blank.write(player.getHeldItem());
        player.setSneaking(true);
        ProjectorControllerSurvey.INSTANCE.start(player, x, plan.y, plan.z);
    }

    private void compare(ProjectorPlan scanned) {
        require(
            scanned.machine == plan.machine && layout(ProjectorSimulation.run(scanned.settings()), scanned.facing)
                .equals(layout(shape, plan.facing)),
            "Scan changed modules or roof");
    }

    @SubscribeEvent
    public void chat(ClientChatReceivedEvent event) {
        if (!(event.message instanceof ChatComponentTranslation message)) return;
        var key = message.getKey();
        if (key.equals(BUILD + "alveary_busy")) busy = true;
        if (key.equals(BUILD + "done") || key.equals("gtneverreset.projector.removal.done")) {
            changed = Integer.parseInt(String.valueOf(message.getFormatArgs()[0]));
            feedback = key.startsWith(BUILD) ? "done" : "removed";
        } else if (key.startsWith(BUILD)) feedback = key.substring(BUILD.length());
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getMinecraft();
        if (stage == Stage.DONE) {
            if (mc.theWorld != null) {
                mc.theWorld.sendQuittingDisconnectingPacket();
                mc.loadWorld(null);
                mc.displayGuiScreen(new GuiMainMenu());
            }
            if (++exitTicks >= 40) mc.shutdown();
            return;
        }
        try {
            require(++ticks < 1800, "Timeout " + stage + " " + feedback);
            if (!launched && mc.currentScreen != null
                && (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen.getClass()
                    .getSimpleName()
                    .equals("GSGuiMainMenu"))) {
                launched = true;
                mc.gameSettings.clouds = false;
                mc.launchIntegratedServer(
                    "projector-alveary-" + System.currentTimeMillis(),
                    "Alveary",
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
                page(gui, ProjectorGui.MACHINES);
                var search = WidgetTree.findFirstWithName(gui, "projector_machine_search", TextFieldWidget.class);
                search.setText("蜂箱组");
                search.onRemoveFocus(
                    gui.getScreen()
                        .getContext());
                captureAt = ticks + 16;
                stage = Stage.RESULTS;
            } else if (stage == Stage.VIEW && mc.thePlayer.getHeldItem() == null) {
                mc.thePlayer.rotationYaw = 31;
                mc.thePlayer.rotationPitch = 28;
                mc.gameSettings.hideGUI = true;
                captureAt = ticks + 20;
                stage = Stage.BUILT;
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public void capture(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || ticks < captureAt) return;
        try {
            if (stage == Stage.BUILT) {
                capture("built");
                stage = Stage.PROTECT;
                return;
            }
            var screen = ModularScreen.getCurrent();
            if (screen == null || !(screen.getMainPanel() instanceof ProjectorGui gui)) return;
            switch (stage) {
                case RESULTS -> {
                    capture("search");
                    page(gui, ProjectorGui.PARAMETERS);
                    stage = Stage.EDIT;
                }
                case EDIT -> {
                    CycleDropdown<String> menu = WidgetTree.findFirstWithName(gui, "alveary_roof", CycleDropdown.class);
                    menu.getValue()
                        .setValue(slab(1));
                    require(
                        gui.working.choices.equals(plan.choices) && gui.working.cellChoices.size() == 6
                            && plan.cellChoices.entrySet()
                                .containsAll(gui.working.cellChoices.entrySet()),
                        "Roof selection should replace all nine slabs and preserve six modules");
                    gui.working.cellChoices.putAll(plan.cellChoices);
                    stage = Stage.PARAMETERS;
                }
                case PARAMETERS -> {
                    if (gui.structure() == null || !gui.structure().settings.equals(plan.settings())) return;
                    capture("parameters");
                    page(gui, ProjectorGui.HATCHES);
                    changeModule(gui);
                    stage = Stage.CHANGE;
                }
                case CHANGE -> {
                    if (gui.structure() == null || !gui.structure().settings.equals(gui.working.settings())) return;
                    require(module(3).equals(gui.hatches.blockKey()), "Component picker lost its selection");
                    gui.hatches.chooseBlock(module(6));
                    require(
                        gui.working.settings()
                            .equals(plan.settings()),
                        "Could not restore stabilizer");
                    stage = Stage.MODULES;
                }
                case MODULES -> {
                    if (gui.structure() == null || !gui.structure().settings.equals(plan.settings())) return;
                    capture("modules");
                    Minecraft.getMinecraft().thePlayer.closeScreen();
                    stage = Stage.REQUEST;
                }
                default -> {
                    return;
                }
            }
            captureAt = ticks + 15;
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private void changeModule(ProjectorGui gui) throws ReflectiveOperationException {
        var current = gui.structure();
        int cell = -1;
        for (int i = 0; i < current.size; i++) {
            if (module(6).equals(ProjectorPlan.blockKey(current.items[i]))) cell = i;
        }
        require(cell >= 0, "Missing stabilizer");
        var select = ProjectorGui.class.getDeclaredMethod("select", int.class, boolean.class);
        select.setAccessible(true);
        select.invoke(gui, cell, false);
        require(
            gui.hatches.blockKeys()
                .size() == 7 && module(6).equals(gui.hatches.blockKey()),
            "Wrong component picker");
        var expected = plan.copy();
        expected.cellChoices.put(ProjectorPlan.pack(current.a[cell], current.b[cell], current.c[cell]), module(3));
        gui.hatches.chooseBlock(module(3));
        require(
            gui.working.settings()
                .equals(expected.settings()),
            "Component edit affected other cells");
    }

    private static void page(ProjectorGui gui, int page) {
        var tabs = (PageTabs) gui.getChildren()
            .stream()
            .filter(PageTabs.class::isInstance)
            .findFirst()
            .orElseThrow();
        ((ThemedButton<?>) tabs.getChildren()
            .get(page)).onMousePressed(0);
    }

    private static void capture(String label) {
        var mc = Minecraft.getMinecraft();
        String name = "alveary-" + label + ".png";
        ScreenShotHelper.saveScreenshot(new File("."), name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        require(Files.isRegularFile(Path.of("screenshots", name)), "Missing " + name);
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private synchronized void finish(Throwable failure) {
        if (stage == Stage.DONE) return;
        try {
            var trace = new StringWriter();
            if (failure != null) failure.printStackTrace(new PrintWriter(trace));
            Files.writeString(Path.of("alveary.txt"), report);
            Files.writeString(Path.of("result.txt"), failure == null ? "PASS" : "FAIL " + trace);
        } catch (Exception error) {
            throw new RuntimeException(error);
        }
        stage = Stage.DONE;
    }

    private enum Stage {
        SETUP,
        POWER,
        OPEN,
        SEARCH,
        RESULTS,
        EDIT,
        PARAMETERS,
        CHANGE,
        MODULES,
        REQUEST,
        BLOCKED,
        ABOVE,
        BELOW,
        ASSEMBLED,
        SCANNING,
        RECHECK,
        VIEW,
        BUILT,
        PROTECT,
        BUSY,
        EMPTY,
        DONE
    }
}
