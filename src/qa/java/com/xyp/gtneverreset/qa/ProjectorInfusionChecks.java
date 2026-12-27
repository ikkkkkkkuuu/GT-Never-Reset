package com.xyp.gtneverreset.qa;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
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
import com.xyp.gtneverreset.common.projector.ProjectorInfusion;
import com.xyp.gtneverreset.common.projector.ProjectorMachines;
import com.xyp.gtneverreset.common.projector.ProjectorPlan;
import com.xyp.gtneverreset.common.projector.ProjectorSimulation;
import com.xyp.gtneverreset.common.projector.ProjectorSimulationWorld;
import com.xyp.gtneverreset.common.projector.ProjectorSiteSurvey;
import com.xyp.gtneverreset.common.projector.ProjectorStructure;
import com.xyp.gtneverreset.compat.thaumcraft.InfusionAltarAdapter;
import com.xyp.gtneverreset.compat.thaumcraft.InfusionAltarSafety;
import com.xyp.gtneverreset.config.ProjectorConfig;
import com.xyp.gtnrlib.animation.StructureDeploymentStyle;
import com.xyp.gtnrlib.gui.widget.CycleDropdown;
import com.xyp.gtnrlib.gui.widget.PageTabs;
import com.xyp.gtnrlib.gui.widget.ThemedButton;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.enums.ItemList;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.common.config.ConfigBlocks;
import thaumcraft.common.config.ConfigItems;
import thaumcraft.common.items.wands.ItemWandCasting;
import thaumcraft.common.items.wands.WandManager;
import thaumcraft.common.lib.research.ResearchManager;
import thaumcraft.common.tiles.TileInfusionMatrix;
import thaumcraft.common.tiles.TileInfusionPillar;
import thaumcraft.common.tiles.TilePedestal;

@Mod(
    modid = "gtnrprojectorinfusionqa",
    name = "Infusion altar projector QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class ProjectorInfusionChecks {

    private static final ForgeDirection[] DIRECTIONS = { ForgeDirection.NORTH, ForgeDirection.EAST,
        ForgeDirection.SOUTH, ForgeDirection.WEST };
    private static final int[] CANDLES = { 0, 16, 32, 64 };
    private static final int LIVE_PEDESTALS = 14, LIVE_CANDLES = 32;
    private static final String BUILD = "gtneverreset.projector.build.";
    private final StringBuilder report = new StringBuilder();
    private final ProjectorPlan plan = new ProjectorPlan();
    private volatile Stage stage = Stage.SETUP;
    private volatile String feedback = "";
    private ProjectorStructure template;
    private ItemStack projector;
    private int layout, ticks, captureAt, placed;
    private long nextRequest;
    private int exitTicks;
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
        try {
            switch (stage) {
                case SETUP -> {
                    int id = ProjectorMachines.supportedIdOf(new ItemStack(ConfigBlocks.blockStoneDevice, 1, 2));
                    require(
                        id > 0 && ProjectorMachines.isInfusion(id)
                            && Arrays.stream(ProjectorMachines.supported())
                                .filter(ProjectorMachines::isInfusion)
                                .count() == 1,
                        "Missing or duplicated altar");
                    require(ProjectorMachines.supportedIdOf(ProjectorMachines.stackOf(id)) == id, "Altar icon");
                    for (var face : List.of(ForgeDirection.UP, ForgeDirection.DOWN)) require(
                        !ProjectorMachines.validFacings(id)
                            .test(ExtendedFacing.of(face)),
                        "Vertical altar");
                    verifyOriginal(ItemList.Machine_Multi_BlastFurnace.get(1), 1);
                    verifyOriginal(new ItemStack(WayofTime.alchemicalWizardry.ModBlocks.blockAltar), 2);
                    plan.selectMachine(id);
                    verifyParameters(plan, 12, 0);
                    stage = Stage.LAYOUTS;
                }
                case LAYOUTS -> {
                    verifyLayout((layout / CANDLES.length) * 2, CANDLES[layout % CANDLES.length]);
                    if (++layout == 17 * CANDLES.length) {
                        prepare(player);
                        stage = Stage.OPEN;
                    }
                }
                case REQUEST -> {
                    var updated = ProjectorPlan.read(player.getHeldItem());
                    if (ProjectorInfusion.candles(updated.settings()) != LIVE_CANDLES) return;
                    verifyParameters(updated, LIVE_PEDESTALS, LIVE_CANDLES);
                    require(updated.facing == plan.facing && updated.isPlaced(), "Controls lost locked placement");
                    projector = player.getHeldItem();
                    report.append("GUI changes 12/0 -> 14/32 synced to server\n");
                    request(player, Stage.BUILD);
                }
                case BUILD -> {
                    if (feedback.isEmpty()) return;
                    require(
                        feedback.equals("done") && placed == template.size,
                        "Initial build " + feedback + " " + placed);
                    verifyInventory(player, false);
                    verifyLive(player.worldObj, false);
                    hideTool(player);
                    stage = Stage.RAW_VIEW;
                }
                case ACTIVATE -> {
                    activate(player);
                    verifyLive(player.worldObj, true);
                    hideTool(player);
                    stage = Stage.ACTIVE_VIEW;
                }
                case REPEAT -> {
                    if (player.worldObj.getTotalWorldTime() < nextRequest) return;
                    stock(player);
                    request(player, Stage.RECHECK);
                }
                case RECHECK -> {
                    if (feedback.isEmpty()) return;
                    require(feedback.equals("done") && placed == 0, "Rebuild changed active altar " + feedback);
                    verifyInventory(player, true);
                    verifyLive(player.worldObj, true);
                    report.append("Repeat build preserved active altar and all materials\n");
                    checkBusy(player);
                    pedestal(player.worldObj).setInventorySlotContents(0, new ItemStack(Items.diamond));
                    remove(player, Action.DISMANTLE, Stage.DISMANTLE);
                }
                case DISMANTLE -> {
                    if (!feedback.equals("removed") || player.worldObj.getTotalWorldTime() < nextRequest) return;
                    require(placed > 0 && player.worldObj.isAirBlock(plan.x, plan.y, plan.z), "Dismantle did nothing");
                    require(
                        pedestal(player.worldObj).getStackInSlot(0)
                            .getItem() == Items.diamond,
                        "Offering lost");
                    for (int x : new int[] { -1, 1 }) for (int z : new int[] { -1, 1 }) require(
                        player.worldObj.getTileEntity(plan.x + x, plan.y - 2, plan.z + z) instanceof TileInfusionPillar
                            && player.worldObj.getBlockMetadata(plan.x + x, plan.y - 1, plan.z + z) == 4,
                        "Pillar damaged");
                    report.append("Dismantle preserved occupied pedestal and all pillars\n");
                    plan.x += 24;
                    plan.write(projector);
                    request(player, Stage.NEW_SITE);
                }
                case NEW_SITE -> {
                    if (feedback.isEmpty()) return;
                    require(feedback.equals("done") && placed == template.size, "Second build " + feedback);
                    verifyLive(player.worldObj, false);
                    remove(player, Action.UNDO, Stage.UNDO);
                }
                case UNDO -> {
                    if (!feedback.equals("removed")) return;
                    require(placed == template.size, "Partial undo " + placed);
                    int[] offset = new int[3];
                    for (int i = 0; i < template.size; i++) {
                        plan.facing.getWorldOffset(new int[] { template.a[i], template.b[i], template.c[i] }, offset);
                        require(
                            player.worldObj.isAirBlock(plan.x + offset[0], plan.y + offset[1], plan.z + offset[2]),
                            "Block left after undo " + i);
                    }
                    report.append("Empty altar undo recovered all ")
                        .append(placed)
                        .append(" cells\n");
                    finish(null);
                }
                default -> {}
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private static void verifyOriginal(ItemStack item, int tier) {
        int id = ProjectorMachines.supportedIdOf(item);
        require(
            id != 0 && !ProjectorMachines.isInfusion(id)
                && ProjectorMachines.supportedIdOf(ProjectorMachines.stackOf(id)) == id,
            "Controller changed " + item);
        var previous = new ProjectorPlan();
        previous.selectMachine(id);
        previous.master = tier;
        var shape = ProjectorSimulation.run(previous.settings());
        require(shape.failure.isEmpty() && shape.size > 1, "Original preview failed " + item);
    }

    private void verifyLayout(int pedestals, int candles) throws ReflectiveOperationException {
        ProjectorInfusion.configure(plan, pedestals, candles);
        verifyParameters(plan.copy(), pedestals, candles);
        var shape = ProjectorSimulation.run(plan.settings());
        String name = pedestals + " pedestals " + candles + " candles";
        require(shape.failure.isEmpty() && shape.limit.isEmpty(), name + " " + shape.failure + shape.limit);
        require(shape.checked && shape.formed, "Failed activation preflight " + name);
        require(shape.size == 10 + pedestals + 2 * candles, "Bad footprint " + name + " " + shape.size);
        require(shape.emptyCells.length == 17, "Core air " + name + " " + shape.emptyCells.length);
        require(
            cost(shape, ConfigBlocks.blockStoneDevice, 2) == 1
                && cost(shape, ConfigBlocks.blockStoneDevice, 1) == 1 + pedestals
                && cost(shape, ConfigBlocks.blockCosmeticSolid, 6) == 4
                && cost(shape, ConfigBlocks.blockCosmeticSolid, 7) == 4 + candles
                && cost(shape, ConfigBlocks.blockCandle, -1) == candles
                && shape.materials.stream()
                    .mapToInt(ProjectorStructure.Material::count)
                    .sum() == shape.size,
            "Wrong material demand " + name + " " + shape.materials);
        for (ForgeDirection direction : DIRECTIONS) {
            var facing = ExtendedFacing.of(direction);
            var world = new ProjectorSimulationWorld();
            int[] offset = new int[3];
            for (int i = 0; i < shape.size; i++) {
                facing.getWorldOffset(new int[] { shape.a[i], shape.b[i], shape.c[i] }, offset);
                world.setBlock(offset[0], 128 + offset[1], offset[2], shape.blocks[i], shape.metas[i], 2);
            }
            require(WandManager.fitInfusionAltar(world, -1, 126, -1), "Native fit " + name + " " + direction);
            var air = new HashSet<Long>();
            for (long cell : shape.emptyCells) {
                facing.getWorldOffset(
                    new int[] { ProjectorPlan.unpackA(cell), ProjectorPlan.unpackB(cell), ProjectorPlan.unpackC(cell) },
                    offset);
                require(
                    Math.abs(offset[0]) <= 1 && Math.abs(offset[2]) <= 1
                        && offset[1] >= -2
                        && offset[1] <= 0
                        && air.add(cell)
                        && world.isAirBlock(offset[0], 128 + offset[1], offset[2]),
                    "Misplaced core air");
            }
            var matrix = (TileInfusionMatrix) world.getTileEntity(0, 128, 0);
            verifyScan(matrix, pedestals, candles, false);
            verifySurroundings(matrix, pedestals, candles);
        }
        report.append(name)
            .append(" native symmetry=")
            .append(-candles / 10)
            .append(" directions=4\n");
    }

    private static int cost(ProjectorStructure shape, Block block, int meta) {
        return shape.materials.stream()
            .filter(
                m -> m.stack()
                    .getItem() == Item.getItemFromBlock(block)
                    && (meta < 0 || m.stack()
                        .getItemDamage() == meta))
            .mapToInt(ProjectorStructure.Material::count)
            .sum();
    }

    private static void verifyParameters(ProjectorPlan draft, int pedestals, int candles) {
        require(
            ProjectorInfusion.pedestals(draft.settings()) == pedestals
                && ProjectorInfusion.candles(draft.settings()) == candles,
            "Layout settings lost");
    }

    private void verifyScan(TileInfusionMatrix tile, int pedestals, int candles, boolean active) {
        var match = InfusionAltarAdapter.identify(tile);
        require(
            match != null && match.pedestals() == pedestals && match.candles() == candles && match.formed() == active,
            "Unrecognized altar " + pedestals + "/" + candles + " match=" + match);
        require(
            ProjectorMachines.controllerAt(tile) == plan.machine && ProjectorMachines.directionOf(tile)
                .getDirection() == DIRECTIONS[match.direction()],
            "Controller mismatch");
        var facing = ProjectorMachines.directionOf(tile);
        for (var cell : InfusionAltarAdapter.layout(pedestals, candles)) {
            if (Math.abs(cell.x()) < 2 && Math.abs(cell.z()) < 2) continue;
            int[] relative = new int[3], offset = new int[3];
            ExtendedFacing.of(ForgeDirection.NORTH)
                .getOffsetABC(new int[] { cell.x(), cell.y(), cell.z() }, relative);
            facing.getWorldOffset(relative, offset);
            require(
                tile.getWorldObj()
                    .getBlock(tile.xCoord + offset[0], tile.yCoord + offset[1], tile.zCoord + offset[2])
                    == cell.block(),
                "Scan reported inequivalent rotation " + facing);
        }
    }

    private static void verifySurroundings(TileInfusionMatrix tile, int pedestals, int candles)
        throws ReflectiveOperationException {
        tile.checkSurroundings = true;
        tile.updateEntity();
        var field = TileInfusionMatrix.class.getDeclaredField("pedestals");
        field.setAccessible(true);
        int found = ((List<?>) field.get(tile)).size();
        require(found == pedestals, "Native matrix found " + found + "/" + pedestals + " pedestals");
        require(tile.symmetry == -candles / 10, "Native symmetry " + tile.symmetry + " candles=" + candles);
    }

    private void prepare(EntityPlayerMP player) {
        require(!player.capabilities.isCreativeMode, "Expected survival");
        ProjectorConfig.partialBuild = false;
        player.worldObj.getGameRules()
            .setOrCreateGameRule("doMobSpawning", "false");
        player.worldObj.getGameRules()
            .setOrCreateGameRule("doDaylightCycle", "false");
        player.worldObj.setWorldTime(1500);
        ProjectorInfusion.configure(plan, LIVE_PEDESTALS, LIVE_CANDLES);
        plan.dimension = player.dimension;
        plan.state = ProjectorPlan.State.LOCKED;
        plan.facing = ExtendedFacing.of(ForgeDirection.EAST);
        plan.display = ProjectorPlan.Display.BLOCKS;
        plan.buildStyle = StructureDeploymentStyle.NONE;
        plan.x = (int) player.posX;
        plan.y = 16;
        plan.z = (int) player.posZ;
        player.worldObj.setBlock(plan.x + 9, plan.y + 9, plan.z - 14, Blocks.stone);
        camera(player);
        projector = new ItemStack(GameRegistry.findItem("gtneverreset", "multiblock_projector"));
        var initial = plan.copy();
        ProjectorInfusion.configure(initial, 12, 0);
        initial.write(projector);
        template = ProjectorSimulation.run(plan.settings());
        player.inventory.currentItem = 0;
        stock(player);
    }

    private void camera(EntityPlayerMP player) {
        player.rotationYaw = 33;
        player.rotationPitch = 38;
        player.setPositionAndUpdate(plan.x + 9.5, plan.y + 10, plan.z - 13.5);
    }

    private void stock(EntityPlayerMP player) {
        player.inventory.setInventorySlotContents(0, projector);
        int slot = 9;
        for (var material : template.materials) {
            ItemStack stack = material.stack()
                .copy();
            stack.stackSize = material.count();
            require(stack.stackSize <= stack.getMaxStackSize(), "Oversized QA stack " + stack);
            player.inventory.setInventorySlotContents(slot++, stack);
        }
        player.inventoryContainer.detectAndSendChanges();
    }

    private static void hideTool(EntityPlayerMP player) {
        player.inventory.setInventorySlotContents(0, null);
        player.inventoryContainer.detectAndSendChanges();
    }

    private void request(EntityPlayerMP player, Stage waiting) {
        feedback = "";
        placed = -1;
        stage = waiting;
        nextRequest = player.worldObj.getTotalWorldTime() + 45;
        ProjectorBuilder.request(player, 0, false);
    }

    private void verifyInventory(EntityPlayerMP player, boolean full) {
        for (var material : template.materials) {
            int count = 0;
            for (ItemStack stack : player.inventory.mainInventory) {
                if (stack != null && stack.isItemEqual(material.stack())) count += stack.stackSize;
            }
            require(count == (full ? material.count() : 0), "Wrong balance " + material.stack() + " " + count);
        }
    }

    private void verifyLive(World world, boolean active) throws ReflectiveOperationException {
        var matrix = (TileInfusionMatrix) world.getTileEntity(plan.x, plan.y, plan.z);
        require(matrix != null && matrix.active == active && !matrix.crafting, "Unexpected matrix state");
        if (active) {
            require(matrix.validLocation(), "Native matrix rejected activated pillars");
            for (int x : new int[] { -1, 1 }) for (int z : new int[] { -1, 1 }) {
                require(
                    world.getTileEntity(plan.x + x, plan.y - 2, plan.z + z) instanceof TileInfusionPillar,
                    "Missing activated pillar");
            }
        } else require(WandManager.fitInfusionAltar(world, plan.x - 1, plan.y - 2, plan.z - 1), "Invalid altar core");
        verifyScan(matrix, LIVE_PEDESTALS, LIVE_CANDLES, active);
        verifySurroundings(matrix, LIVE_PEDESTALS, LIVE_CANDLES);
        var survey = new ProjectorSiteSurvey(world, plan.x, plan.y, plan.z, null, ProjectorSimulation::run) {};
        for (int i = 0; i <= template.size && !survey.ready(); i++) survey.tick(world);
        var scanned = survey.finish();
        require(
            scanned != null && scanned.machine == plan.machine
                && scanned.facing == ProjectorMachines.directionOf(matrix)
                && survey.unresolved() == 0,
            "Live scan " + survey.status() + " unresolved=" + survey.unresolved());
        verifyParameters(scanned, LIVE_PEDESTALS, LIVE_CANDLES);
        report.append("Live active=")
            .append(active)
            .append(" size=")
            .append(template.size)
            .append(" symmetry=")
            .append(matrix.symmetry)
            .append(" scan=")
            .append(scanned.facing)
            .append('\n');
    }

    private TilePedestal pedestal(World world) {
        return (TilePedestal) world.getTileEntity(plan.x, plan.y - 2, plan.z);
    }

    private void checkBusy(EntityPlayerMP player) {
        var matrix = (TileInfusionMatrix) player.worldObj.getTileEntity(plan.x, plan.y, plan.z);
        var safety = new InfusionAltarSafety();
        safety.watch(plan.x, plan.y, plan.z);
        matrix.crafting = true;
        try {
            require(!safety.canWork(player), "Active infusion not protected");
        } finally {
            matrix.crafting = false;
        }
    }

    private void remove(EntityPlayerMP player, Action action, Stage next) {
        feedback = "";
        placed = -1;
        stage = next;
        nextRequest = player.worldObj.getTotalWorldTime() + 45;
        ProjectorBuildActions.request(player, 0, action, false);
    }

    private void activate(EntityPlayerMP player) {
        var stack = new ItemStack(ConfigItems.itemWandCasting);
        var wand = (ItemWandCasting) stack.getItem();
        wand.setCap(stack, ConfigItems.WAND_CAP_GOLD);
        wand.setRod(stack, ConfigItems.WAND_ROD_SILVERWOOD);
        int vis = wand.getMaxVis(stack);
        for (Aspect aspect : Aspect.getPrimalAspects()) wand.storeVis(stack, aspect, vis);
        player.inventory.setInventorySlotContents(0, stack);
        player.setPositionAndUpdate(plan.x + 0.5, plan.y + 1, plan.z + 0.5);
        if (!ResearchManager.isResearchComplete(player.getCommandSenderName(), "INFUSION")) {
            require(
                !wand.onItemUseFirst(stack, player, player.worldObj, plan.x, plan.y, plan.z, 1, 0.5F, 1F, 0.5F),
                "Activated without research");
            report.append("Wand refused without INFUSION\n");
        }
        ResearchManager.completeResearchUnsaved(player.getCommandSenderName(), "INFUSION");
        for (Aspect aspect : Aspect.getPrimalAspects()) wand.storeVis(stack, aspect, 0);
        require(
            !wand.onItemUseFirst(stack, player, player.worldObj, plan.x, plan.y, plan.z, 1, 0.5F, 1F, 0.5F),
            "Activated without Vis");
        report.append("Wand refused without Vis\n");
        for (Aspect aspect : Aspect.getPrimalAspects()) wand.storeVis(stack, aspect, vis);
        require(
            wand.onItemUseFirst(stack, player, player.worldObj, plan.x, plan.y, plan.z, 1, 0.5F, 1F, 0.5F),
            "Native wand use failed");
        for (Aspect aspect : Aspect.getPrimalAspects()) {
            int paid = vis - wand.getVis(stack, aspect);
            require(paid > 0, "No Vis charged for " + aspect.getTag());
            report.append(aspect.getTag())
                .append(" Vis x100=")
                .append(paid)
                .append('\n');
        }
        camera(player);
    }

    @SubscribeEvent
    public void chat(ClientChatReceivedEvent event) {
        if (!(event.message instanceof ChatComponentTranslation message)) return;
        String key = message.getKey();
        if (key.equals("gtneverreset.projector.removal.done")) {
            placed = Integer.parseInt(String.valueOf(message.getFormatArgs()[0]));
            feedback = "removed";
            return;
        }
        if (!key.startsWith(BUILD) || key.equals(BUILD + "started")) return;
        if (key.equals(BUILD + "done")) placed = Integer.parseInt(String.valueOf(message.getFormatArgs()[0]));
        feedback = key.substring(BUILD.length());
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
            if (++exitTicks >= 20) mc.shutdown();
            return;
        }
        try {
            require(++ticks < 2500, "Timeout " + stage + " feedback=" + feedback);
            if (!launched && mc.currentScreen != null
                && (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen.getClass()
                    .getSimpleName()
                    .equals("GSGuiMainMenu"))) {
                launched = true;
                mc.gameSettings.clouds = false;
                mc.launchIntegratedServer(
                    "projector-infusion-" + System.currentTimeMillis(),
                    "Infusion",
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
                require(gui.structure().size == 22 && gui.working.machine == plan.machine, "Wrong GUI preview");
                selectPage(gui, ProjectorGui.MACHINES);
                var field = WidgetTree.findFirstWithName(gui, "projector_machine_search", TextFieldWidget.class);
                field.setText("注魔祭坛");
                field.onRemoveFocus(
                    gui.getScreen()
                        .getContext());
                captureAt = ticks + 20;
                stage = Stage.PREVIEW;
            } else if ((stage == Stage.RAW_VIEW || stage == Stage.ACTIVE_VIEW) && mc.thePlayer.getHeldItem() == null) {
                mc.thePlayer.rotationYaw = 33;
                mc.thePlayer.rotationPitch = 38;
                mc.gameSettings.hideGUI = true;
                captureAt = ticks + 25;
                stage = stage == Stage.RAW_VIEW ? Stage.RAW : Stage.ACTIVE;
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
                screenshot(mc, "infusion-search.png");
                var gui = (ProjectorGui) ModularScreen.getCurrent()
                    .getMainPanel();
                selectPage(gui, ProjectorGui.PARAMETERS);
                captureAt = ticks + 4;
                stage = Stage.EDIT;
            } else if (stage == Stage.EDIT) {
                var gui = (ProjectorGui) ModularScreen.getCurrent()
                    .getMainPanel();
                verifyParameters(gui.working, 12, 0);
                selectCount(gui, "infusion_pedestals", LIVE_PEDESTALS);
                selectCount(gui, "infusion_candles", LIVE_CANDLES);
                verifyParameters(gui.working, LIVE_PEDESTALS, LIVE_CANDLES);
                captureAt = ticks + 15;
                stage = Stage.PARAMETERS;
            } else if (stage == Stage.PARAMETERS) {
                var gui = (ProjectorGui) ModularScreen.getCurrent()
                    .getMainPanel();
                if (gui.structure() == null || gui.structure().size != template.size) return;
                screenshot(mc, "infusion-parameters.png");
                mc.thePlayer.closeScreen();
                stage = Stage.REQUEST;
            } else if (stage == Stage.RAW) {
                screenshot(mc, "infusion-built.png");
                stage = Stage.ACTIVATE;
            } else if (stage == Stage.ACTIVE) {
                screenshot(mc, "infusion-activated.png");
                stage = Stage.REPEAT;
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    @SuppressWarnings("unchecked")
    private static void selectCount(ProjectorGui gui, String name, int value) {
        CycleDropdown<Integer> control = WidgetTree.findFirstWithName(gui, name, CycleDropdown.class);
        require(control.areAncestorsEnabled(), "Missing control " + name);
        control.getValue()
            .setValue(value);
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
            Files.writeString(Path.of("infusion.txt"), report);
            Files.writeString(Path.of("result.txt"), failure == null ? "PASS" : "FAIL " + trace);
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
        stage = Stage.DONE;
    }

    private enum Stage {
        SETUP,
        LAYOUTS,
        OPEN,
        SEARCH,
        PREVIEW,
        EDIT,
        PARAMETERS,
        REQUEST,
        BUILD,
        RAW_VIEW,
        RAW,
        ACTIVATE,
        ACTIVE_VIEW,
        ACTIVE,
        REPEAT,
        RECHECK,
        DISMANTLE,
        NEW_SITE,
        UNDO,
        DONE
    }
}
