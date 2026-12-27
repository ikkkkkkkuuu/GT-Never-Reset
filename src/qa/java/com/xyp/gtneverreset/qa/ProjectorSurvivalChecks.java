package com.xyp.gtneverreset.qa;

import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.*;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.ChatComponentTranslation;
import net.minecraft.world.Teleporter;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.common.DimensionManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.FakePlayerFactory;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.event.world.BlockEvent;

import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.widget.WidgetTree;
import com.gtnewhorizon.gtnhlib.util.map.ItemStackMap;
import com.gtnewhorizon.structurelib.alignment.enumerable.ExtendedFacing;
import com.xyp.gtneverreset.client.projector.ProjectorClient;
import com.xyp.gtneverreset.client.projector.ProjectorDeploymentRenderer;
import com.xyp.gtneverreset.client.projector.ProjectorGui;
import com.xyp.gtneverreset.client.projector.ProjectorSurvey;
import com.xyp.gtneverreset.common.gui.WirelessTerminalGuiHandler;
import com.xyp.gtneverreset.common.packet.ProjectorBuildActionPacket.Action;
import com.xyp.gtneverreset.common.projector.*;
import com.xyp.gtneverreset.config.ProjectorConfig;
import com.xyp.gtneverreset.utils.enums.WirelessTerminalGuiType;
import com.xyp.gtnrlib.client.fx.world.FxStructureRemoval;
import com.xyp.gtnrlib.gui.widget.AE2Button;
import com.xyp.gtnrlib.gui.widget.IconRowList;
import com.xyp.gtnrlib.gui.widget.PageTabs;
import com.xyp.gtnrlib.gui.widget.ThemedButton;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.config.SecurityPermissions;
import appeng.api.definitions.ITileDefinition;
import appeng.api.features.INetworkEncodable;
import appeng.api.features.IWirelessTermHandler;
import appeng.api.implementations.items.IAEItemPowerStorage;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.api.networking.security.ISecurityGrid;
import appeng.api.networking.security.MachineSource;
import appeng.api.networking.security.PlayerSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.*;
import appeng.api.storage.data.IAEItemStack;
import appeng.container.implementations.ContainerSecurity;
import appeng.items.tools.powered.ToolWirelessTerminal;
import appeng.me.helpers.IGridProxyable;
import appeng.tile.misc.TileInterface;
import appeng.tile.misc.TileSecurity;
import appeng.tile.networking.TileWireless;
import appeng.tile.storage.TileDrive;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.*;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.enums.ItemList;
import gregtech.api.interfaces.tileentity.IGregTechTileEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;

@Mod(
    modid = "gtnrprojectorsurvivalqa",
    name = "Survival projector checks",
    version = "1",
    dependencies = "after:gtneverreset")
public class ProjectorSurvivalChecks {

    private static final int NETHER = -1;

    private enum Stage {
        SETUP,
        POWER,
        CROSS_DIMENSION,
        CROSS_PREVIEW,
        CROSS_BUILD,
        MATERIAL_CRAFTING,
        SURVEY,
        STOCK,
        STOCK_CHANGED,
        SHORT,
        RACE,
        POWER_SHORT,
        CHEST,
        SINGLE,
        PREBUILT,
        BATCH_SHORT,
        CANCEL,
        REFUND,
        DRIVE,
        BATCH,
        RETRY,
        LOOK,
        DISMANTLE,
        REMOVAL_EFFECT,
        PARTIAL
    }

    private volatile Stage stage = Stage.SETUP;
    private volatile String feedback = "";
    private volatile int built, shortCount, skippedForSupply, removalBreaks;
    private volatile boolean done;
    private boolean launched, waiting, selectedMaterials;
    private boolean removalPrecompiled, removalScreenshot;
    private int removalPieces, completedRemovalPieces;
    private MTEMultiBlockBase heldController;
    private volatile boolean stockChecked;
    private final boolean crossDimension = Boolean.getBoolean("gtnr.projector.crossDimensionQa");
    private final boolean crossDimensionBaseline = Boolean.getBoolean("gtnr.projector.crossDimensionBaseline");
    private final MaterialCraftingScenario materialCrafting = Boolean.getBoolean("gtnr.projector.materialCraftingQa")
        ? new MaterialCraftingScenario()
        : null;
    private double previewCharge;
    private int stableStockTicks, viewTicks;
    private int materialSamples;
    private ProjectorStructure originalPreview;
    private net.minecraft.tileentity.TileEntity obstruction;
    private int x, y, z, ticks, placedEvents;
    private ItemStack terminal, projector, casing;
    private double chargeBefore;
    private TileWireless access;
    private IMEMonitor<IAEItemStack> me;
    private ProjectorStructure shape;
    private final Map<ItemStack, Integer> need = new ItemStackMap<>(true);

    private long nextRequestTick;

    @Mod.EventHandler
    public void init(FMLInitializationEvent e) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getMinecraft();
        if (done) {
            mc.shutdown();
            return;
        }
        if (!launched && mc.currentScreen != null
            && (mc.currentScreen instanceof GuiMainMenu || mc.currentScreen.getClass()
                .getSimpleName()
                .equals("GSGuiMainMenu"))) {
            launched = true;
            mc.launchIntegratedServer(
                "survival-projector-" + System.currentTimeMillis(),
                "Survival projector QA",
                new WorldSettings(4L, WorldSettings.GameType.SURVIVAL, false, false, WorldType.FLAT).enableCommands());
        }
        if (stage == Stage.LOOK) {
            try {
                var plan = ProjectorClient.plan;
                if (plan == null || plan.state != ProjectorPlan.State.FOLLOW
                    || plan.batch.machines() != 4
                    || !plan.batchProjection) return;
                mc.thePlayer.rotationPitch = 45;
                mc.thePlayer.rotationYaw = ((viewTicks / 5) % 4) * 90;
                if (++viewTicks % 5 != 0) return;
                var field = ProjectorClient.class.getDeclaredField("projection");
                field.setAccessible(true);
                var preview = (ProjectorStructure) field.get(null);
                require(
                    ProjectorClient.visible && preview != null
                        && preview.size > 34
                        && ProjectorClient.facing == ExtendedFacing.of(ForgeDirection.NORTH),
                    "four furnaces changed facing with the camera");
                if (originalPreview == null) originalPreview = preview;
                require(originalPreview == preview, "four furnaces were rearranged when turning");
                if (viewTicks == 25) stage = Stage.DISMANTLE;
            } catch (Throwable failure) {
                finish(failure);
            }
            return;
        }
        if (stage == Stage.DISMANTLE || stage == Stage.REMOVAL_EFFECT) {
            try {
                checkRemovalEffect(mc);
            } catch (Throwable failure) {
                finish(failure);
            }
            return;
        }
        if ((stage == Stage.STOCK || stage == Stage.STOCK_CHANGED
            || stage == Stage.CROSS_PREVIEW
            || stage == Stage.MATERIAL_CRAFTING) && !stockChecked) {
            try {
                if (stage == Stage.CROSS_PREVIEW && (mc.thePlayer == null || mc.thePlayer.dimension != NETHER)) return;
                var screen = ModularScreen.getCurrent();
                if (screen == null || !(screen.getMainPanel() instanceof ProjectorGui gui) || gui.structure() == null)
                    return;
                if (!selectedMaterials) {
                    PageTabs tabs = (PageTabs) gui.getChildren()
                        .stream()
                        .filter(PageTabs.class::isInstance)
                        .findFirst()
                        .orElseThrow();
                    ((ThemedButton<?>) tabs.getChildren()
                        .get(ProjectorGui.MATERIALS)).onMousePressed(0);
                    selectedMaterials = true;
                    return;
                }
                var materialTabField = ProjectorGui.class.getDeclaredField("materialTab");
                materialTabField.setAccessible(true);
                var materialTab = materialTabField.get(gui);
                var method = materialTab.getClass()
                    .getDeclaredMethod("materialRows");
                method.setAccessible(true);
                @SuppressWarnings("unchecked")
                var rows = (List<IconRowList.Row>) method.invoke(materialTab);
                if (++materialSamples % 100 == 0) {
                    System.out.println(
                        "[projector-me-qa] " + stage
                            + " rows="
                            + rows.stream()
                                .filter(row -> !row.header())
                                .map(row -> row.icon() + " " + row.detail() + " " + row.key())
                                .toList());
                }
                if (rows.size() != 5) return;
                if (stage == Stage.MATERIAL_CRAFTING) {
                    materialCrafting.checkClient(gui, rows);
                    return;
                }
                for (var row : rows) {
                    if (row.header()) continue;
                    int needed = need.get(row.icon());
                    int available = stage == Stage.CROSS_PREVIEW && crossDimensionBaseline ? 0 : needed * 4;
                    if (stage == Stage.STOCK_CHANGED && casing.isItemEqual(row.icon())) available = 10;
                    if (!row.detail()
                        .equals(available + "/" + needed)
                        || row.detailColor() != (available >= needed ? IconRowList.GOOD : IconRowList.BAD)) return;
                }
                if (++stableStockTicks < 6) return;
                stableStockTicks = 0;
                net.minecraft.util.ScreenShotHelper.saveScreenshot(
                    new java.io.File("."),
                    stage == Stage.CROSS_PREVIEW
                        ? "projector-cross-dimension-preview-" + (crossDimensionBaseline ? "before" : "after") + ".png"
                        : "materials-" + stage + ".png",
                    mc.displayWidth,
                    mc.displayHeight,
                    mc.getFramebuffer());
                if (stage == Stage.STOCK_CHANGED || stage == Stage.CROSS_PREVIEW) screen.close();
                stockChecked = true;
            } catch (Throwable error) {
                finish(error);
            }
        }
    }

    @SubscribeEvent
    public void surveyFrame(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || done
            || stage != Stage.SURVEY
            || materialCrafting.surveyFailure != null) return;
        try {
            materialCrafting.verifySurvey(Minecraft.getMinecraft());
        } catch (Throwable error) {
            materialCrafting.surveyFailure = error;
        }
    }

    @SubscribeEvent
    public void chat(ClientChatReceivedEvent e) {
        if (!(e.message instanceof ChatComponentTranslation msg)) return;
        String key = msg.getKey();
        if (key.equals("gtneverreset.projector.build.missing_item") && stage != Stage.PARTIAL) {
            shortCount = Integer.parseInt(String.valueOf(msg.getFormatArgs()[1]));
            feedback = "missing";
        }
        if (key.equals("gtneverreset.projector.build.done")) {
            built = Integer.parseInt(String.valueOf(msg.getFormatArgs()[0]));
            skippedForSupply = Integer.parseInt(String.valueOf(msg.getFormatArgs()[8]));
            feedback = "done";
        }
        if (key.equals("gtneverreset.projector.removal.done")) {
            built = Integer.parseInt(String.valueOf(msg.getFormatArgs()[0]));
            feedback = "removed";
        }
        if (key.equals("gtneverreset.projector.build.stopped")) feedback = "stopped";
    }

    @SubscribeEvent
    public void place(BlockEvent.PlaceEvent e) {
        if (!(e.player instanceof EntityPlayerMP) || !(e.world instanceof net.minecraft.world.WorldServer) || !waiting)
            return;
        placedEvents++;
        if (stage == Stage.CANCEL) {
            var p = (EntityPlayerMP) e.player;
            for (int slot = 0; slot < p.inventory.mainInventory.length; slot++)
                if (p.inventory.getStackInSlot(slot) == null)
                    p.inventory.setInventorySlotContents(slot, new ItemStack(Blocks.dirt, 64));
            e.setCanceled(true);
        }
    }

    @SubscribeEvent
    public void breakBlock(BlockEvent.BreakEvent event) {
        if (stage == Stage.DISMANTLE && waiting && event.getPlayer() instanceof EntityPlayerMP) removalBreaks++;
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent e) {
        if (done || e.phase != TickEvent.Phase.END) return;
        var server = FMLCommonHandler.instance()
            .getMinecraftServerInstance();
        if (server == null || server.getConfigurationManager().playerEntityList.isEmpty()) return;
        EntityPlayerMP p = (EntityPlayerMP) server.getConfigurationManager().playerEntityList.get(0);
        try {
            require(++ticks < 2400, "timeout stage=" + stage + " feedback=" + feedback);
            if (stage == Stage.DISMANTLE && waiting
                && removalBreaks == 0
                && heldController == null
                && p.worldObj.getTileEntity(x, y, z) instanceof IGregTechTileEntity controller
                && controller.getMetaTileEntity() instanceof MTEMultiBlockBase machine
                && ProjectorBuildActions.isFormationHeld(machine)) {
                require(
                    !machine.mMachine && !machine.checkStructure(true, controller),
                    "animated removal did not suspend the controller before breaking");
                heldController = machine;
            }
            if (waiting && feedback.isEmpty()) return;
            if (waiting) {
                waiting = false;
                verify(p);
                if (done) return;
            }
            if (p.worldObj.getTotalWorldTime() < nextRequestTick) return;
            switch (stage) {
                case SETUP -> {
                    ProjectorConfig.partialBuild = false;
                    require(Loader.isModLoaded("structurecompat"), "StructureCompat missing");
                    p.worldObj.getGameRules()
                        .setOrCreateGameRule("doMobSpawning", "false");
                    x = (int) p.posX + 12;
                    y = 14;
                    z = (int) p.posZ + 7;
                    var defs = AEApi.instance()
                        .definitions();
                    int ax = (int) p.posX + 2, ay = (int) p.posY + 1, az = (int) p.posZ;
                    p.worldObj.setBlock(
                        ax,
                        ay,
                        az,
                        defs.blocks()
                            .energyCellCreative()
                            .maybeBlock()
                            .get());
                    p.worldObj.setBlock(
                        ax + 1,
                        ay,
                        az,
                        defs.blocks()
                            .drive()
                            .maybeBlock()
                            .get());
                    p.worldObj.setBlock(
                        ax - 1,
                        ay,
                        az,
                        defs.blocks()
                            .wireless()
                            .maybeBlock()
                            .get());
                    var drive = (TileDrive) p.worldObj.getTileEntity(ax + 1, ay, az);
                    drive.getInternalInventory()
                        .setInventorySlotContents(
                            0,
                            defs.items()
                                .cell4k()
                                .maybeStack(1)
                                .get());
                    access = (TileWireless) p.worldObj.getTileEntity(ax - 1, ay, az);
                    access.setOrientation(ForgeDirection.WEST, ForgeDirection.UP);
                    projector = new ItemStack(GameRegistry.findItem("gtneverreset", "multiblock_projector"));
                    Arrays.fill(p.inventory.mainInventory, null);
                    p.inventory.currentItem = 0;
                    p.inventory.setInventorySlotContents(0, projector);
                    makePlan(p, false);
                    if (materialCrafting != null) materialCrafting.setUp(p, ax, ay, az);
                    stage = Stage.POWER;
                }
                case POWER -> {
                    if (!access.isActive() || access.getLocatableSerial() == 0) return;
                    IStorageGrid storage = access.getGrid()
                        .getCache(IStorageGrid.class);
                    me = storage.getItemInventory();
                    if (materialCrafting != null && !materialCrafting.ready(p)) return;
                    terminal = new ItemStack(GameRegistry.findItem("gtneverreset", "wireless_dual_interface_terminal"));
                    ((IWirelessTermHandler) terminal.getItem())
                        .setEncryptionKey(terminal, String.valueOf(access.getLocatableSerial()), "Projector QA");
                    ((IAEItemPowerStorage) terminal.getItem()).injectAEPower(terminal, 100000);
                    p.inventory.setInventorySlotContents(1, terminal);
                    if (materialCrafting != null) {
                        if (materialCrafting.supply) {
                            p.inventory.setInventorySlotContents(1, null);
                            materialCrafting.bindSecurity(p);
                        }
                        materialCrafting.seed(p);
                        if (materialCrafting.supply) materialCrafting.checkPermissions(p);
                        for (var part : need.keySet()) {
                            int available = ProjectorBuildMaterials.available(p, projector, part, Integer.MAX_VALUE);
                            require(
                                available == total(p, part),
                                "material availability for " + part
                                    + " expected="
                                    + total(p, part)
                                    + " actual="
                                    + available);
                        }
                        p.inventoryContainer.detectAndSendChanges();
                        stage = Stage.MATERIAL_CRAFTING;
                        ProjectorServer.openGui(p, 0);
                        return;
                    }
                    for (var entry : need.entrySet()) {
                        var batch = AEItemStack.create(entry.getKey())
                            .setStackSize(entry.getValue() * 4L);
                        require(
                            me.injectItems(batch, Actionable.MODULATE, new PlayerSource(p, null)) == null,
                            "seed material page");
                    }
                    previewCharge = ((IAEItemPowerStorage) terminal.getItem()).getAECurrentPower(terminal);
                    p.inventoryContainer.detectAndSendChanges();
                    if (crossDimension) {
                        int stock = need.get(casing) * 4;
                        require(nativeWirelessInRange(p), "unboosted terminal can reach nearby overworld network");
                        require(
                            ProjectorBuildMaterials.available(p, casing, stock + 1) == stock,
                            "projector sees available items on the same dimension without upgrade");
                        reportCross("same dimension unupgraded: dimension=" + p.dimension + ", available=" + stock);
                        moveToNether(p);
                        stage = Stage.CROSS_DIMENSION;
                        return;
                    }
                    stage = Stage.STOCK;
                    ProjectorServer.openGui(p, 0);
                }
                case CROSS_DIMENSION -> {
                    if (p.dimension != NETHER || !access.isActive()) return;
                    prepareCrossPreview(p);
                }
                case CROSS_PREVIEW -> {
                    if (!stockChecked) return;
                    require(
                        ((IAEItemPowerStorage) terminal.getItem()).getAECurrentPower(terminal) == previewCharge,
                        "cross-dimension preview spends no wireless power");
                    for (var entry : need.entrySet()) {
                        require(gridCount(p, entry.getKey()) == entry.getValue() * 4, "preview consumes no ME items");
                    }
                    reportCross(
                        "client material preview synchronized; stored item counts and terminal charge unchanged");
                    stage = Stage.CROSS_BUILD;
                    request(p, false);
                }
                case MATERIAL_CRAFTING -> {
                    if (stockChecked) materialCrafting.checkServer(p);
                }
                case STOCK -> {
                    if (!stockChecked) return;
                    require(need.get(casing) == 16, "test casing count");
                    for (var entry : need.entrySet())
                        require(total(p, entry.getKey()) == entry.getValue() * 4, "material preview spent stock");
                    var decrement = me.extractItems(
                        AEItemStack.create(casing)
                            .setStackSize(57),
                        Actionable.MODULATE,
                        new PlayerSource(p, null));
                    require(decrement != null && decrement.getStackSize() == 57, "change material page stock");
                    give(p, casing, 3);
                    stage = Stage.STOCK_CHANGED;
                    stockChecked = false;
                }
                case STOCK_CHANGED -> {
                    if (!stockChecked) return;
                    require(total(p, casing) == 10, "material preview changed mixed stock");
                    require(
                        ((IAEItemPowerStorage) terminal.getItem()).getAECurrentPower(terminal) == previewCharge,
                        "material preview consumed wireless power");
                    for (var entry : need.entrySet()) me.extractItems(
                        AEItemStack.create(entry.getKey())
                            .setStackSize(entry.getValue() * 4L),
                        Actionable.MODULATE,
                        new PlayerSource(p, null));
                    for (int slot = 2; slot < p.inventory.mainInventory.length; slot++)
                        if (p.inventory.getStackInSlot(slot) != null
                            && casing.isItemEqual(p.inventory.getStackInSlot(slot)))
                            p.inventory.setInventorySlotContents(slot, null);
                    stage = Stage.SHORT;
                    seed(p, true);
                    request(p, false);
                }
                case RACE -> {
                    require(p.inventory.getStackInSlot(8) == null, "duplicate terminal slot is empty");
                    p.inventory.setInventorySlotContents(8, terminal.copy());
                    request(p, false);
                }
                case POWER_SHORT -> {
                    p.inventory.setInventorySlotContents(8, null);
                    moveRefundsToGrid(p);
                    give(p, casing, 1);
                    var battery = (IAEItemPowerStorage) terminal.getItem();
                    battery.extractAEPower(terminal, battery.getAECurrentPower(terminal));
                    request(p, false);
                }
                case CHEST -> {
                    ((IAEItemPowerStorage) terminal.getItem()).injectAEPower(terminal, 100000);
                    p.worldObj.setBlock(x, y, z, Blocks.chest);
                    var chest = (net.minecraft.tileentity.TileEntityChest) p.worldObj.getTileEntity(x, y, z);
                    chest.setInventorySlotContents(0, new ItemStack(net.minecraft.init.Items.diamond));
                    obstruction = chest;
                    request(p, false);
                }
                case SINGLE -> {
                    putHeat(p, x, y, z);
                    request(p, false);
                }
                case PREBUILT -> {
                    y += 12;
                    makePlan(p, true);
                    int cell = -1;
                    for (int i = 0; i < shape.size; i++) if (casing.isItemEqual(shape.items[i])) {
                        cell = i;
                        break;
                    }
                    require(cell >= 0, "casing cell");
                    int[] off = new int[3];
                    shape.canonical.getWorldOffset(new int[] { shape.a[cell], shape.b[cell], shape.c[cell] }, off);
                    p.worldObj.setBlock(x + off[0], y + off[1], z + off[2], shape.blocks[cell], shape.metas[cell], 3);
                    decrement(casing);
                    seed(p, true);
                    stage = Stage.BATCH_SHORT;
                }
                case BATCH_SHORT -> {
                    putHeat(p, x + 2, y, z);
                    request(p, true);
                }
                case CANCEL -> {
                    give(p, casing, 1);
                    request(p, true);
                }
                case REFUND -> {
                    if (hasRefund(p)) return;
                    balances(p, false, false);
                    moveRefundsToGrid(p);
                    stage = Stage.DRIVE;
                }
                case DRIVE -> {
                    p.worldObj.setBlock(
                        x + 2,
                        y,
                        z,
                        AEApi.instance()
                            .definitions()
                            .blocks()
                            .drive()
                            .maybeBlock()
                            .get());
                    obstruction = p.worldObj.getTileEntity(x + 2, y, z);
                    require(obstruction instanceof TileDrive, "batch obstacle is a real ME drive");
                    request(p, true);
                }
                case BATCH -> {
                    putHeat(p, x + 2, y, z);
                    request(p, true);
                }
                case RETRY -> {
                    var draft = checkedBatch(p);
                    require(
                        draft.state == ProjectorPlan.State.LOCKED && draft.batch.machines() == 2,
                        "the completed two-copy projection must stay locked for the retry");
                    request(p, true);
                }
                case LOOK, REMOVAL_EFFECT -> {}
                case PARTIAL -> {
                    ProjectorConfig.partialBuild = true;
                    int stored = gridCount(p, casing);
                    var removed = me.extractItems(
                        AEItemStack.create(casing)
                            .setStackSize(stored - 1),
                        Actionable.MODULATE,
                        new PlayerSource(p, null));
                    require(removed != null && removed.getStackSize() == stored - 1, "leave one casing");
                    makePlan(p, false);
                    request(p, false);
                }
                case SURVEY -> materialCrafting.updateSurveySite(p.worldObj);
                case DISMANTLE -> {
                    var draft = checkedBatch(p);
                    draft.batch.setAdditional(ForgeDirection.SOUTH, 0);
                    require(draft.batch.machines() == 2, "fixture lost the two-copy batch");
                    draft.state = ProjectorPlan.State.LOCKED;
                    draft.write(projector);
                    startRequest(p);
                    ProjectorBuildActions.request(p, 0, Action.DISMANTLE, true);
                }
                default -> throw new AssertionError(stage);
            }
        } catch (Throwable error) {
            finish(error);
        }
    }

    private void makePlan(EntityPlayerMP p, boolean batch) {
        var plan = new ProjectorPlan();
        plan.selectMachine(ProjectorMachines.idOf(ItemList.Machine_Multi_BlastFurnace.get(1)));
        plan.state = ProjectorPlan.State.LOCKED;
        plan.dimension = p.dimension;
        plan.x = x;
        plan.y = y;
        plan.z = z;
        plan.facing = ExtendedFacing.of(ForgeDirection.NORTH);
        if (batch) {
            plan.batch.setAdditional(ForgeDirection.EAST, 1);
            plan.batch.setGap(ForgeDirection.EAST, -1);
        }
        plan.write(projector);
        shape = ProjectorSimulation.run(plan.settings());
        require(shape.size == 34 && shape.failure.isEmpty(), "EBF simulation");
        casing = shape.materials.stream()
            .filter(
                m -> m.stack()
                    .getDisplayName()
                    .toLowerCase(Locale.ROOT)
                    .contains("casing"))
            .map(ProjectorStructure.Material::stack)
            .findFirst()
            .orElse(
                shape.materials.get(0)
                    .stack());
        if (batch) require(shape.canonical == plan.facing, "fixture facing");
        need.clear();
        var seen = new HashSet<Long>();
        for (int n = 0; n < (batch ? 2 : 1); n++) for (int i = 0; i < shape.size; i++) {
            int[] off = new int[3];
            plan.facing.getWorldOffset(new int[] { shape.a[i], shape.b[i], shape.c[i] }, off);
            if (seen.add(ProjectorPlan.pack(off[0] + n * 2, off[1], off[2])) && shape.items[i] != null)
                need.merge(shape.items[i], 1, Integer::sum);
        }
        require(
            need.values()
                .stream()
                .mapToInt(Integer::intValue)
                .sum() == (batch ? 56 : 34),
            "unique footprint");
        p.inventoryContainer.detectAndSendChanges();
    }

    private void moveToNether(EntityPlayerMP p) {
        if (DimensionManager.getWorld(NETHER) == null) DimensionManager.initDimension(NETHER);
        var nether = DimensionManager.getWorld(NETHER);
        require(nether != null, "Nether test dimension loaded");
        int standY = 110;
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
            nether.setBlock(dx, standY - 1, dz, Blocks.cobblestone);
            for (int dy = 0; dy < 4; dy++) nether.setBlockToAir(dx, standY + dy, dz);
        }
        MinecraftServer.getServer()
            .getConfigurationManager()
            .transferPlayerToDimension(p, NETHER, new Teleporter(nether) {

                @Override
                public void placeInPortal(Entity entity, double x, double y, double z, float yaw) {
                    entity.setLocationAndAngles(0.5, standY, 0.5, yaw, 0);
                }
            });
    }

    private void prepareCrossPreview(EntityPlayerMP p) throws Exception {
        require(access.getWorldObj().provider.dimensionId == 0, "ME network remains in overworld");
        require(p.worldObj.provider.dimensionId == NETHER, "player is actually in the Nether");
        int stock = need.get(casing) * 4;
        require(!nativeWirelessInRange(p), "unupgraded terminal has no range into remote dimension");
        require(
            ProjectorBuildMaterials.available(p, casing, stock + 1) == 0,
            "projector cannot see remote items without range upgrade");
        reportCross("cross-dimension unupgraded: player=-1, ME=0, native=false, available=0");
        terminal.getTagCompound()
            .setBoolean(ToolWirelessTerminal.infinityBoosterCard, true);
        require(nativeWirelessInRange(p), "native wireless host can reach remote ME after range upgrade");
        int seen = ProjectorBuildMaterials.available(p, casing, stock + 1);
        reportCross("cross-dimension upgraded: native=true, ME stock=" + stock + ", projector available=" + seen);
        require(seen == (crossDimensionBaseline ? 0 : stock), "projector remote availability differs from expectation");
        x = 8;
        y = 110;
        z = 7;
        makePlan(p, false);
        var plan = ProjectorPlan.read(projector);
        int[] off = new int[3];
        for (int i = 0; i < shape.size; i++) {
            plan.facing.getWorldOffset(new int[] { shape.a[i], shape.b[i], shape.c[i] }, off);
            p.worldObj.setBlockToAir(x + off[0], y + off[1], z + off[2]);
        }
        for (long cell : shape.emptyCells) {
            plan.facing.getWorldOffset(
                new int[] { ProjectorPlan.unpackA(cell), ProjectorPlan.unpackB(cell), ProjectorPlan.unpackC(cell) },
                off);
            p.worldObj.setBlockToAir(x + off[0], y + off[1], z + off[2]);
        }
        p.inventory.markDirty();
        p.inventoryContainer.detectAndSendChanges();
        stage = Stage.CROSS_PREVIEW;
        ProjectorServer.openGui(p, 0);
    }

    private static boolean nativeWirelessInRange(EntityPlayerMP p) {
        var host = WirelessTerminalGuiHandler
            .buildHost(p, p.worldObj, 1, WirelessTerminalGuiType.WirelessCraftingTerminal);
        return host != null && host.rangeCheck() && host.getItemInventory() != null;
    }

    private static void reportCross(String line) throws Exception {
        System.out.println("[projector-cross-dimension-qa] " + line);
        Files.writeString(
            Path.of("projector-cross-dimension-report.txt"),
            line + System.lineSeparator(),
            StandardOpenOption.CREATE,
            StandardOpenOption.APPEND);
    }

    private void decrement(ItemStack stack) {
        need.put(stack, need.get(stack) - 1);
    }

    private void seed(EntityPlayerMP p, boolean shortOne) {
        for (var entry : need.entrySet()) {
            ItemStack stack = entry.getKey();
            int count = entry.getValue() - (shortOne && casing.isItemEqual(stack) ? 1 : 0);
            if (stack.isItemEqual(ItemList.Machine_Multi_BlastFurnace.get(1))) give(p, stack, count);
            else {
                var ae = AEItemStack.create(stack)
                    .setStackSize(count);
                require(me.injectItems(ae, Actionable.MODULATE, new PlayerSource(p, null)) == null, "seed ME " + stack);
            }
        }
    }

    private void moveRefundsToGrid(EntityPlayerMP p) {
        for (int i = 0; i < p.inventory.mainInventory.length; i++) {
            var stack = p.inventory.mainInventory[i];
            if (stack == null || !need.containsKey(stack)
                || stack.isItemEqual(ItemList.Machine_Multi_BlastFurnace.get(1))) continue;
            require(
                me.injectItems(AEItemStack.create(stack), Actionable.MODULATE, new PlayerSource(p, null)) == null,
                "reseed network");
            p.inventory.setInventorySlotContents(i, null);
        }
    }

    private void give(EntityPlayerMP p, ItemStack stack, int count) {
        var copy = stack.copy();
        copy.stackSize = count;
        require(p.inventory.addItemStackToInventory(copy), "seed backpack");
    }

    private int total(EntityPlayerMP p, ItemStack stack) {
        int n = 0;
        for (var item : p.inventory.mainInventory)
            if (item != null && item.isItemEqual(stack) && ItemStack.areItemStackTagsEqual(item, stack))
                n += item.stackSize;
        return n + gridCount(p, stack);
    }

    private int gridCount(EntityPlayerMP p, ItemStack stack) {
        var have = me.extractItems(
            AEItemStack.create(stack)
                .setStackSize(100000),
            Actionable.SIMULATE,
            new PlayerSource(p, null));
        return have == null ? 0 : (int) have.getStackSize();
    }

    private void balances(EntityPlayerMP p, boolean shortOne, boolean empty) {
        for (var e : need.entrySet()) {
            int want = empty ? 0 : e.getValue() - (shortOne && casing.isItemEqual(e.getKey()) ? 1 : 0);
            require(
                total(p, e.getKey()) == want,
                "balance " + e.getKey() + " expected " + want + " got " + total(p, e.getKey()));
        }
    }

    private void balancesAfterSkippingController(EntityPlayerMP p) {
        var controller = ItemList.Machine_Multi_BlastFurnace.get(1);
        for (var stack : need.keySet()) {
            int expected = controller.isItemEqual(stack) ? 1 : 0;
            require(total(p, stack) == expected, "skipped controller balance " + stack + " expected " + expected);
        }
        require(
            ((IAEItemPowerStorage) terminal.getItem()).getAECurrentPower(terminal) < chargeBefore,
            "placing around an obstacle used wireless terminal power");
    }

    private void request(EntityPlayerMP p, boolean batch) {
        startRequest(p);
        ProjectorBuilder.request(p, 0, batch);
    }

    private ProjectorPlan checkedBatch(EntityPlayerMP player) {
        require(player.getCurrentEquippedItem() == projector, "fixture lost the selected projector");
        var draft = ProjectorPlan.read(projector);
        require(
            draft.machine == blastFurnaceId() && draft.dimension == player.dimension
                && draft.x == x
                && draft.y == y
                && draft.z == z,
            "fixture lost the saved batch site");
        return draft;
    }

    private void startRequest(EntityPlayerMP p) {
        nextRequestTick = p.worldObj.getTotalWorldTime() + 41;
        feedback = "";
        shortCount = -1;
        placedEvents = 0;
        waiting = true;
        chargeBefore = ((IAEItemPowerStorage) terminal.getItem()).getAECurrentPower(terminal);
    }

    private boolean hasRefund(EntityPlayerMP p) {
        return p.getEntityData()
            .getCompoundTag(net.minecraft.entity.player.EntityPlayer.PERSISTED_NBT_TAG)
            .hasKey("gtneverresetProjectorMaterials");
    }

    private void verify(EntityPlayerMP p) throws Exception {
        switch (stage) {
            case PARTIAL -> {
                require(
                    feedback.equals("done") && built == 35 - need.get(casing) && placedEvents == built,
                    "partial build placed " + built + " of 34");
                require(skippedForSupply == 34 - built, "missing materials counted as failed placements");
                require(total(p, casing) == 0 && !hasRefund(p), "partial placement conservation");
                System.out.println("[projector-partial-qa] placed " + built + " blocks with one remaining casing");
                finish(null);
            }
            case CROSS_BUILD -> {
                double charge = ((IAEItemPowerStorage) terminal.getItem()).getAECurrentPower(terminal);
                if (crossDimensionBaseline) {
                    require(
                        feedback.equals("missing") && placedEvents == 0 && p.worldObj.isAirBlock(x, y, z),
                        "baseline projector reports missing items and places nothing across dimensions");
                    require(charge == chargeBefore, "baseline consumes no terminal energy");
                } else {
                    require(
                        feedback.equals("done") && built == 34 && placedEvents == 34,
                        "cross-dimension generation places all 34 blocks");
                    require(
                        p.worldObj.getTileEntity(x, y, z) instanceof IGregTechTileEntity tile
                            && tile.getMetaTileID() == blastFurnaceId(),
                        "Nether furnace controller is really placed");
                    require(charge < chargeBefore, "cross-dimension extraction spends actual terminal energy");
                }
                for (var entry : need.entrySet()) {
                    require(
                        gridCount(p, entry.getKey()) == entry.getValue() * (crossDimensionBaseline ? 4 : 3),
                        "exact ME balance after cross-dimension build");
                }
                reportCross(
                    "generation feedback=" + feedback
                        + ", placed="
                        + placedEvents
                        + ", charge spent="
                        + (chargeBefore - charge)
                        + ", exact remote storage balance verified");
                finish(null);
            }
            case SHORT, RACE, BATCH_SHORT -> {
                require(
                    feedback.equals("missing") && shortCount == 1 && placedEvents == 0,
                    "shortage " + stage + " " + feedback + " " + shortCount + " placed " + placedEvents);
                require(p.worldObj.isAirBlock(x, y, z), "partial structure");
                balances(p, true, false);
                stage = stage == Stage.SHORT ? Stage.RACE : stage == Stage.RACE ? Stage.POWER_SHORT : Stage.CANCEL;
            }
            case POWER_SHORT -> {
                require(
                    feedback.equals("missing") && placedEvents == 0 && p.worldObj.isAirBlock(x, y, z),
                    "unpowered wireless terminal");
                balances(p, false, false);
                stage = Stage.CHEST;
            }
            case CHEST -> {
                require(
                    feedback.equals("done") && built == 33 && placedEvents == 33,
                    "occupied chest did not allow the surrounding 33 blocks to be placed");
                require(
                    p.worldObj.getTileEntity(x, y, z) == obstruction
                        && ((net.minecraft.tileentity.TileEntityChest) obstruction).getStackInSlot(0)
                            .getItem() == net.minecraft.init.Items.diamond,
                    "occupied chest was not preserved");
                balancesAfterSkippingController(p);
                p.worldObj.setBlockToAir(x, y, z);
                stage = Stage.SINGLE;
            }
            case DRIVE -> {
                require(
                    feedback.equals("done") && built == 54 && placedEvents == 54,
                    "occupied ME drive did not allow the other 54 missing batch blocks to be placed");
                require(p.worldObj.getTileEntity(x + 2, y, z) == obstruction, "batch did not preserve ME drive");
                balancesAfterSkippingController(p);
                p.worldObj.setBlockToAir(x + 2, y, z);
                stage = Stage.BATCH;
            }
            case CANCEL -> {
                require(
                    feedback.equals("done") && built == 0 && placedEvents == 55,
                    "protection should roll back each denied placement and continue to the next");
                require(p.worldObj.isAirBlock(x, y, z), "protection rollback left a controller in the world");
                require(hasRefund(p), "full inventory retains unused reserved items");
                for (int slot = 0; slot < p.inventory.mainInventory.length; slot++) {
                    ItemStack item = p.inventory.getStackInSlot(slot);
                    if (item != null && item.getItem() == net.minecraft.item.Item.getItemFromBlock(Blocks.dirt))
                        p.inventory.setInventorySlotContents(slot, null);
                }
                stage = Stage.REFUND;
            }
            case SINGLE, BATCH, RETRY -> {
                int expected = stage == Stage.RETRY ? 0 : 1;
                require(
                    feedback.equals("done") && built == expected && placedEvents == expected,
                    "built " + built + " events " + placedEvents + " expected " + expected);
                require(
                    p.worldObj.getTileEntity(x, y, z) instanceof IGregTechTileEntity tile
                        && tile.getMetaTileID() == blastFurnaceId(),
                    "controller missing");
                balances(p, false, true);
                if (stage == Stage.BATCH) require(
                    p.worldObj.getTileEntity(x + 2, y, z) instanceof IGregTechTileEntity second
                        && second.getMetaTileID() == blastFurnaceId(),
                    "second batch controller missing");

                if (stage == Stage.RETRY) {
                    var draft = ProjectorPlan.read(projector);
                    draft.batch.setAdditional(ForgeDirection.SOUTH, 1);
                    draft.batchProjection = true;
                    draft.state = ProjectorPlan.State.FOLLOW;
                    draft.write(projector);
                    p.inventory.markDirty();
                    p.inventoryContainer.detectAndSendChanges();
                    stage = Stage.LOOK;
                    return;
                }
                stage = stage == Stage.SINGLE ? Stage.PREBUILT : Stage.RETRY;
            }
            case DISMANTLE -> {
                require(
                    feedback.equals("removed") && built == 56 && removalBreaks == 56,
                    "dismantled " + built + " of 56 array blocks");
                require(
                    heldController != null && !ProjectorBuildActions.isFormationHeld(heldController),
                    "the dismantled controller did not release its formation hold");
                require(
                    p.worldObj.isAirBlock(x, y, z) && p.worldObj.isAirBlock(x + 2, y, z),
                    "dismantling left a controller in the world");
                int recoveredCasings = need.get(casing) + 1;
                require(
                    gridCount(p, casing) == recoveredCasings && total(p, casing) == recoveredCasings,
                    "recovered casings did not go straight to ME storage");
                require(
                    ((IAEItemPowerStorage) terminal.getItem()).getAECurrentPower(terminal) < chargeBefore,
                    "dismantling did not use the wireless terminal");
                stage = Stage.REMOVAL_EFFECT;
            }
            default -> throw new AssertionError(stage);
        }
    }

    private static int blastFurnaceId() {
        return ProjectorMachines.idOf(ItemList.Machine_Multi_BlastFurnace.get(1));
    }

    private void checkRemovalEffect(Minecraft minecraft) throws Exception {
        var activeField = ProjectorDeploymentRenderer.class.getDeclaredField("REMOVALS");
        activeField.setAccessible(true);
        var active = (Map<?, ?>) activeField.get(null);
        if (active.isEmpty()) {
            if (stage == Stage.REMOVAL_EFFECT) {
                require(removalPrecompiled, "removal mesh did not precompile before opening");
                require(
                    removalScreenshot && completedRemovalPieces == removalPieces,
                    "the staged effect did not show intermediate removal and finish every segment");
                stage = Stage.PARTIAL;
            }
            return;
        }
        var effect = (FxStructureRemoval) active.values()
            .iterator()
            .next();
        var preparedField = FxStructureRemoval.class.getDeclaredField("prepared");
        preparedField.setAccessible(true);
        if (!removalPrecompiled && preparedField.getBoolean(effect)) {
            var capturedField = FxStructureRemoval.class.getDeclaredField("captured");
            capturedField.setAccessible(true);
            require(capturedField.getInt(effect) == 56, "removal must capture the 56 actual world blocks");
            var piecesField = FxStructureRemoval.class.getDeclaredField("pieces");
            piecesField.setAccessible(true);
            removalPieces = java.lang.reflect.Array.getLength(piecesField.get(effect));
            require(removalPieces >= 3 && removalPieces <= 8, "height groups must contain 3 to 8 segments");
            require(
                removalBreaks == 0 && !minecraft.theWorld.isAirBlock(x, y, z),
                "the first segment started breaking before the client was ready");
            removalPrecompiled = true;
        }
        var completedField = FxStructureRemoval.class.getDeclaredField("completedGroups");
        completedField.setAccessible(true);
        completedRemovalPieces = Math.max(completedRemovalPieces, completedField.getInt(effect));

        var player = minecraft.thePlayer;
        double dx = x + 1.5 - player.posX, dz = z + 1.5 - player.posZ;
        double dy = y + 2.5 - player.posY - player.getEyeHeight();
        player.rotationYaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        player.rotationPitch = (float) -Math.toDegrees(Math.atan2(dy, Math.hypot(dx, dz)));
        if (!removalScreenshot && completedRemovalPieces > 0 && removalBreaks > 0 && removalBreaks < 56) {
            net.minecraft.util.ScreenShotHelper.saveScreenshot(
                new java.io.File("."),
                "projector-removal-effect.png",
                minecraft.displayWidth,
                minecraft.displayHeight,
                minecraft.getFramebuffer());
            removalScreenshot = true;
        }
    }

    private void putHeat(EntityPlayerMP player, int wx, int wy, int wz) {
        var heat = GameRegistry.findBlock("Railcraft", "residual.heat");
        require(
            heat != null && player.worldObj.setBlock(wx, wy, wz, heat)
                && player.worldObj.getTileEntity(wx, wy, wz) != null,
            "installed Railcraft heat");
    }

    private final class MaterialCraftingScenario {

        private static final int BACKPACK_CASINGS = 3;
        private static final int STORED_CASINGS = 4;
        private final boolean supply = Boolean.getBoolean("gtnr.projector.supplyQa");
        private boolean checkedLiveLink, checkedCollected;
        private TileSecurity security;
        private ItemStack unpatterned;
        private List<CraftOrder> orders;
        private final int[] processed = new int[3];
        private TileInterface provider;
        private TileEntityChest processingChest;
        private int completeTicks;
        private volatile SurveyStep surveyStep = SurveyStep.ENGINEERING;
        private volatile Throwable surveyFailure;
        private Coil originalCoil, secondCoil;
        private final Map<Long, Integer> expectedHatches = new HashMap<>();
        private int surveyTicks, lastSurveyFrame = -1;
        private Object engineering, blueprints;
        private NBTTagCompound draft;

        private void prepareSurvey(World world) {
            require(shape.countChannel("coil") == 16, "expected 16 coil cells in the blast furnace");
            for (int i = 0; i < shape.size; i++) {
                if (ProjectorMachines.isHatch(shape.machines[i])) {
                    expectedHatches.put(ProjectorPlan.pack(shape.a[i], shape.b[i], shape.c[i]), shape.machines[i]);
                }
                var choice = shape.choiceAt(i);
                if (originalCoil != null || choice == null || !"coil".equals(choice.channel())) continue;
                int[] offset = new int[3];
                shape.canonical.getWorldOffset(new int[] { shape.a[i], shape.b[i], shape.c[i] }, offset);
                int cx = x + offset[0], cy = y + offset[1], cz = z + offset[2];
                originalCoil = new Coil(cx, cy, cz, world.getBlock(cx, cy, cz), world.getBlockMetadata(cx, cy, cz));
                require(
                    originalCoil.block == shape.blocks[i] && choice.tierOf(shape.items[i]) == 1,
                    "expected a built tier 1 coil at " + originalCoil);
                ItemStack tierTwo = choice.blockOfTier(2);
                require(tierTwo != null && choice.tierOf(tierTwo) == 2, "no tier 2 coil in the simulated choices");
                Item item = tierTwo.getItem();
                secondCoil = new Coil(
                    cx,
                    cy,
                    cz,
                    Block.getBlockFromItem(item),
                    item.getMetadata(tierTwo.getItemDamage()));
                require(secondCoil.block != Blocks.air && !secondCoil.matches(world), "invalid alternate coil");
            }
            require(!expectedHatches.isEmpty(), "no expected exhaust hatch in the simulation");
            require(world.setBlockToAir(originalCoil.x, originalCoil.y, originalCoil.z), "remove one coil for survey");
        }

        private void updateSurveySite(World world) {
            if (surveyFailure != null) {
                if (!originalCoil.matches(world)) originalCoil.install(world);
                finish(surveyFailure);
                return;
            }
            switch (surveyStep) {
                case INSTALL_SECOND -> {
                    secondCoil.install(world);
                    surveyStep = SurveyStep.RESTART;
                }
                case RESTORE -> {
                    originalCoil.install(world);
                    surveyStep = SurveyStep.RESCAN;
                }
            }
        }

        private void verifySurvey(Minecraft mc) throws Exception {
            if (mc.thePlayer == null || lastSurveyFrame == mc.thePlayer.ticksExisted) return;
            lastSurveyFrame = mc.thePlayer.ticksExisted;
            require(++surveyTicks < 400, "survey timed out at " + surveyStep);
            var screen = ModularScreen.getCurrent();
            if (screen == null || !(screen.getMainPanel() instanceof ProjectorGui gui)) return;
            if (draft != null && surveyStep != SurveyStep.APPLIED) {
                require(draft.equals(gui.working.writeToNBT()), "survey changed the current draft at " + surveyStep);
            }
            switch (surveyStep) {
                case ENGINEERING -> {
                    PageTabs tabs = (PageTabs) gui.getChildren()
                        .stream()
                        .filter(PageTabs.class::isInstance)
                        .findFirst()
                        .orElseThrow();
                    ((ThemedButton<?>) tabs.getChildren()
                        .get(ProjectorGui.ENGINEERING)).onMousePressed(0);
                    surveyStep = SurveyStep.LIBRARY;
                }
                case LIBRARY -> {
                    AE2Button library = WidgetTree.findFirstWithName(gui, "engineering_library", AE2Button.class);
                    if (library == null || !library.areAncestorsEnabled()) return;
                    library.onMousePressed(0);
                    engineering = field(gui, "engineering");
                    blueprints = field(engineering, "blueprints");
                    draft = gui.working.writeToNBT();
                    surveyStep = SurveyStep.START;
                }
                case START, RESTART, RESCAN -> {
                    if (surveyStep == SurveyStep.START
                        && !mc.theWorld.isAirBlock(originalCoil.x, originalCoil.y, originalCoil.z)) return;
                    if (surveyStep == SurveyStep.RESTART && !secondCoil.matches(mc.theWorld)) return;
                    if (surveyStep == SurveyStep.RESCAN && !originalCoil.matches(mc.theWorld)) return;
                    var hit = ProjectorClient.trace(mc.theWorld, mc.thePlayer);
                    require(
                        hit != null && hit.blockX == x && hit.blockY == y && hit.blockZ == z,
                        "controller is not under the survey ray: " + hit);
                    click(surveyStep == SurveyStep.RESCAN ? "survey_rescan" : "survey_start");
                    surveyStep = switch (surveyStep) {
                        case START -> SurveyStep.MISSING;
                        case RESTART -> SurveyStep.MIXED;
                        default -> SurveyStep.INTACT;
                    };
                }
                case MISSING, MIXED, INTACT -> checkReport(mc, gui);
                case APPLIED -> {
                    require(
                        field(blueprints, "survey") == null && row("survey_start").available(),
                        "did not return to library");
                    require(gui.working.state == ProjectorPlan.State.IDLE, "scanned design is not portable");
                    require(gui.working.machine == blastFurnaceId(), "lost scanned machine");
                    require(gui.working.facing.getDirection() == ForgeDirection.NORTH, "lost scanned facing");
                    require(
                        gui.working.overrides.equals(expectedHatches),
                        "lost hatch overrides: " + gui.working.overrides);
                    require(gui.working.channels.getOrDefault("coil", 0) == 1, "lost scanned tier 1 coil");
                    screenshot(mc, "scanned-blueprint.png");
                    finish(null);
                }
            }
        }

        private void checkReport(Minecraft mc, ProjectorGui gui) throws Exception {
            var report = (ProjectorSurvey) field(blueprints, "survey");
            require(report != null, "survey ended before review at " + surveyStep);
            if (report.status() != ProjectorSurvey.Status.REVIEW) return;
            var coil = report.channels()
                .stream()
                .filter(
                    channel -> channel.key()
                        .equals("coil"))
                .findFirst()
                .orElseThrow();
            boolean intact = surveyStep == SurveyStep.INTACT;
            boolean mixed = surveyStep == SurveyStep.MIXED;
            int missing = surveyStep == SurveyStep.MISSING ? 1 : 0;
            require(report.hatches() == expectedHatches.size(), "wrong hatch count at " + surveyStep);
            require(
                coil.missing()
                    .count() == missing && report.unresolved() == missing,
                "wrong unknown count at " + surveyStep);
            var seen = coil.observed();
            require(
                seen.size() == (mixed ? 2 : 1) && seen.containsKey(1)
                    && seen.get(1)
                        .count() == (intact ? 16 : 15),
                "unexpected observed coil counts at " + surveyStep + ": " + seen);
            if (mixed) require(
                seen.containsKey(2) && seen.get(2)
                    .count() == 1,
                "missing the single tier 2 coil");
            if (!intact) {
                var sample = mixed ? seen.get(2) : coil.missing();
                require(
                    sample.x() == originalCoil.x && sample.y() == originalCoil.y && sample.z() == originalCoil.z,
                    "wrong changed coil coordinates at " + surveyStep);
            }
            System.out.println(
                "[projector-supply-qa] " + surveyStep
                    + " hatches="
                    + report.hatches()
                    + " tier1="
                    + seen.get(1)
                        .count()
                    + " tier2="
                    + (mixed ? seen.get(2)
                        .count() : 0)
                    + " unknown="
                    + report.unresolved()
                    + " selected="
                    + coil.selected());
            screenshot(
                mc,
                "survey-" + surveyStep.name()
                    .toLowerCase(Locale.ROOT) + ".png");
            if (intact) {
                require(coil.selected() == 1 && report.ready(), "complete scan did not infer tier 1");
                click("survey_apply");
                surveyStep = SurveyStep.APPLIED;
                return;
            }
            require(coil.selected() == 0 && !report.ready(), surveyStep + " tier should require confirmation");
            require(!row("survey_apply").available(), "apply enabled before explicit selection at " + surveyStep);
            int manual = mixed ? 2 : 1;
            click("survey_level_coil_" + manual);
            require(
                coil.selected() == manual && report.ready() && row("survey_apply").available(),
                "selection did not enable apply at " + surveyStep);
            require(draft.equals(gui.working.writeToNBT()), "tier selection edited the current draft at " + surveyStep);
            if (!mixed) click("survey_cancel");
            surveyStep = mixed ? SurveyStep.RESTORE : SurveyStep.INSTALL_SECOND;
        }

        private static Object field(Object target, String name) throws Exception {
            var field = target.getClass()
                .getDeclaredField(name);
            field.setAccessible(true);
            return field.get(target);
        }

        private IconRowList.Row row(String key) throws Exception {
            var method = engineering.getClass()
                .getDeclaredMethod("rows");
            method.setAccessible(true);
            @SuppressWarnings("unchecked")
            var controls = (List<IconRowList.Row>) method.invoke(engineering);
            return controls.stream()
                .filter(row -> key.equals(row.key()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("missing control " + key + " at " + surveyStep));
        }

        private void click(String key) throws Exception {
            var control = row(key);
            require(control.available() && control.click() != null, "unavailable control " + key + " at " + surveyStep);
            control.click()
                .run();
        }

        private static void screenshot(Minecraft mc, String name) {
            net.minecraft.util.ScreenShotHelper
                .saveScreenshot(new java.io.File("."), name, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            require(Files.isRegularFile(Path.of("screenshots", name)), "missing screenshot " + name);
        }

        private void setUp(EntityPlayerMP player, int x, int y, int z) {
            var defs = AEApi.instance()
                .definitions();
            place(
                player,
                x + 2,
                y,
                z,
                defs.blocks()
                    .craftingStorage1k());
            place(
                player,
                x + 3,
                y,
                z,
                defs.blocks()
                    .iface());
            provider = (TileInterface) player.worldObj.getTileEntity(x + 3, y, z);
            if (supply) {
                place(
                    player,
                    x,
                    y + 1,
                    z,
                    defs.blocks()
                        .security());
                security = (TileSecurity) player.worldObj.getTileEntity(x, y + 1, z);
                security.getProxy()
                    .setOwner(player);
                for (int i = -1; i <= 3; i++) {
                    if (player.worldObj.getTileEntity(x + i, y, z) instanceof IGridProxyable node) node.getProxy()
                        .setOwner(player);
                }
            }
            provider.setSide(ForgeDirection.WEST);
            player.worldObj.setBlock(x + 4, y, z, Blocks.chest);
            processingChest = (TileEntityChest) player.worldObj.getTileEntity(x + 4, y, z);
            var otherMaterials = shape.materials.stream()
                .map(ProjectorStructure.Material::stack)
                .filter(stack -> !casing.isItemEqual(stack))
                .toList();
            require(otherMaterials.size() == 3, "fixture has four different material rows");
            unpatterned = otherMaterials.get(2);
            orders = List.of(
                new CraftOrder(casing, Items.stick, BACKPACK_CASINGS + STORED_CASINGS),
                new CraftOrder(otherMaterials.get(0), Items.paper, 0),
                new CraftOrder(otherMaterials.get(1), Items.string, need.get(otherMaterials.get(1))));
            for (int i = 0; i < orders.size(); i++) {
                CraftOrder order = orders.get(i);
                ItemStack pattern = defs.items()
                    .encodedPattern()
                    .maybeStack(1)
                    .get();
                NBTTagCompound data = new NBTTagCompound();
                NBTTagList inputs = new NBTTagList();
                inputs.appendTag(
                    AEItemStack.create(new ItemStack(order.input()))
                        .toNBTGeneric());
                data.setTag("in", inputs);
                NBTTagList outputs = new NBTTagList();
                outputs.appendTag(
                    AEItemStack.create(order.output())
                        .setStackSize(1)
                        .toNBTGeneric());
                data.setTag("out", outputs);
                data.setBoolean("crafting", false);
                pattern.setTagCompound(data);
                provider.getPatterns()
                    .setInventorySlotContents(i, pattern);
            }
        }

        private void bindSecurity(EntityPlayerMP player) throws Exception {
            var draft = ProjectorPlan.read(projector)
                .writeToNBT();
            var container = new ContainerSecurity(player.inventory, security);
            var inField = ContainerSecurity.class.getDeclaredField("wirelessIn");
            var outField = ContainerSecurity.class.getDeclaredField("wirelessOut");
            inField.setAccessible(true);
            outField.setAccessible(true);
            var in = (net.minecraft.inventory.Slot) inField.get(container);
            var out = (net.minecraft.inventory.Slot) outField.get(container);
            require(in.isItemValid(projector), "security terminal refuses projector");
            player.inventory.setInventorySlotContents(0, null);
            in.putStack(projector);
            projector = out.getStack();
            require(projector != null && !in.getHasStack(), "security terminal failed to encode projector");
            out.putStack(null);
            container.onContainerClosed(player);
            player.inventory.setInventorySlotContents(0, projector);
            String key = ((INetworkEncodable) projector.getItem()).getEncryptionKey(projector);
            require(
                Long.toString(security.getSecurityKey())
                    .equals(key),
                "projector ME binding");
            require(
                ProjectorPlan.read(projector)
                    .writeToNBT()
                    .equals(draft),
                "binding changed the plan");
        }

        private void checkPermissions(EntityPlayerMP owner) {
            var stranger = FakePlayerFactory.getMinecraft((net.minecraft.world.WorldServer) owner.worldObj);
            var fakeLink = projector.copy();
            ((INetworkEncodable) fakeLink.getItem())
                .setEncryptionKey(fakeLink, Long.toString(access.getLocatableSerial()), "");
            require(
                ProjectorBuildMaterials.available(owner, fakeLink, casing, 4096) == BACKPACK_CASINGS,
                "wireless point must not act as direct security binding");
            require(
                ProjectorBuildMaterials.available(stranger, projector, casing, 4096) == 0,
                "a stranger could extract through the binding");
            require(
                !ProjectorMaterialCrafting.craftable(stranger, new ItemStack[] { casing }, new int[1], projector)[0],
                "a stranger could craft through the binding");
            System.out.println("[projector-me-qa] security terminal encoded projector, rejected WAP key and stranger");
        }

        private boolean ready(EntityPlayerMP player) throws Exception {
            if (supply) {
                ISecurityGrid permissions = access.getGrid()
                    .getCache(ISecurityGrid.class);
                if (permissions == null || !permissions.isAvailable() || !security.isSecurityEnabled()) return false;
                require(permissions.hasPermission(player, SecurityPermissions.CRAFT), "owner cannot craft");
            }
            ICraftingGrid crafting = access.getGrid()
                .getCache(ICraftingGrid.class);
            if (crafting.getCpus()
                .isEmpty()) return false;
            for (CraftOrder order : orders) {
                if (!crafting.getCraftingFor(AEItemStack.create(order.output()), null, 0, player.worldObj)
                    .isEmpty()) continue;
                provider.getInterfaceDuality()
                    .updateCraftingList();
                return false;
            }
            return true;
        }

        private void checkSiteOrders(EntityPlayerMP player) throws ReflectiveOperationException {
            var plan = ProjectorPlan.read(projector);
            plan.batchProjection = true;
            plan.batch.copyHatches = false;
            plan.batch.setAdditional(ForgeDirection.EAST, 1);
            var hatch = ItemList.Hatch_Energy_MV.get(1);
            int id = ProjectorMachines.idOf(hatch);
            for (int i = 0; i < shape.size; i++) {
                var slot = shape.slotAt(i);
                if (slot == null || !casing.isItemEqual(shape.items[i])
                    || Arrays.stream(slot.candidates())
                        .noneMatch(candidate -> candidate == id))
                    continue;
                plan.batchOverrides.put(ProjectorPlan.pack(shape.a[i], shape.b[i], shape.c[i]), id);
                break;
            }
            require(!plan.batchOverrides.isEmpty(), "no casing accepts the test energy hatch");
            var pair = siteDemand(player, plan);
            require(
                pair != null && pair.getOrDefault(hatch, 0) == 1
                    && pair.getOrDefault(casing, 0) == 2 * need.get(casing) - 1,
                "two machines should replace exactly one casing with the selected hatch");

            plan.batch.setAdditional(ForgeDirection.EAST, 0);
            var single = siteDemand(player, plan);
            require(
                single != null && single.size() == need.size()
                    && need.entrySet()
                        .stream()
                        .allMatch(
                            entry -> entry.getValue()
                                .equals(single.get(entry.getKey()))),
                "reducing the array to one machine retained an array hatch in the order");

            plan.batch.setAdditional(ForgeDirection.EAST, 1);
            plan.batchOverrides.put(ProjectorPlan.pack(0, 0, 0), id);
            require(siteDemand(player, plan) == null, "ordered fallback blocks for a hatch on the controller");
            System.out.println("[projector-supply-qa] single-machine demand restored and incompatible array rejected");
        }

        private Map<ItemStack, Integer> siteDemand(EntityPlayerMP player, ProjectorPlan plan)
            throws ReflectiveOperationException {
            var type = Class.forName("com.xyp.gtneverreset.common.projector.ProjectorMaterialPlan");
            var constructor = type.getDeclaredConstructor(ProjectorStructure.class, ProjectorPlan.class);
            var advance = type.getDeclaredMethod("advance", EntityPlayerMP.class, long.class);
            var outstanding = type.getDeclaredMethod("outstanding");
            constructor.setAccessible(true);
            advance.setAccessible(true);
            outstanding.setAccessible(true);
            var scan = constructor.newInstance(shape, plan);
            require((boolean) advance.invoke(scan, player, Long.MAX_VALUE), "site scan did not finish");
            @SuppressWarnings("unchecked")
            var materials = (List<ProjectorStructure.Material>) outstanding.invoke(scan);
            if (materials == null) return null;
            Map<ItemStack, Integer> counts = new ItemStackMap<>(true);
            for (var material : materials) counts.merge(material.stack(), material.count(), Integer::sum);
            return counts;
        }

        private void seed(EntityPlayerMP player) throws ReflectiveOperationException {
            if (supply) {
                checkSiteOrders(player);
                inject(unpatterned, need.get(unpatterned));
                for (int i = 0; i < shape.size; i++) {
                    if (!casing.isItemEqual(shape.items[i])) continue;
                    int[] offset = new int[3];
                    ProjectorPlan.read(projector).facing
                        .getWorldOffset(new int[] { shape.a[i], shape.b[i], shape.c[i] }, offset);
                    require(
                        player.worldObj
                            .setBlock(x + offset[0], y + offset[1], z + offset[2], shape.blocks[i], shape.metas[i], 3),
                        "preinstall casing");
                    decrement(casing);
                    break;
                }
            }
            give(player, casing, BACKPACK_CASINGS);
            for (CraftOrder order : orders) {
                inject(new ItemStack(order.input()), 32);
                int stored = order.initiallyAvailable() - (order.output()
                    .isItemEqual(casing) ? BACKPACK_CASINGS : 0);
                if (stored > 0) inject(order.output(), stored);
            }
        }

        private void checkClient(ProjectorGui gui, List<IconRowList.Row> rows) throws Exception {
            for (var row : rows) {
                if (row.header()) continue;
                var order = orders.stream()
                    .filter(
                        entry -> entry.output()
                            .isItemEqual(row.icon()))
                    .findFirst();
                int available = order.map(CraftOrder::initiallyAvailable)
                    .orElse(0);
                int required = need.get(row.icon());
                if (supply && unpatterned.isItemEqual(row.icon())) available = required;
                var badgeMethod = row.key()
                    .getClass()
                    .getDeclaredMethod("craftable");
                badgeMethod.setAccessible(true);
                boolean badged = (boolean) badgeMethod.invoke(row.key());
                if (!row.detail()
                    .equals(available + "/" + required)
                    || row.detailColor() != (available >= required ? IconRowList.GOOD : IconRowList.BAD)
                    || badged != order.isPresent()) {
                    if (materialSamples % 100 == 0) System.out.println(
                        "[projector-me-qa] expected=" + available
                            + "/"
                            + required
                            + " badge="
                            + order.isPresent()
                            + " got="
                            + row.detail()
                            + " badge="
                            + badged);
                    stableStockTicks = 0;
                    return;
                }
            }
            if (++stableStockTicks < 6) return;
            var mc = Minecraft.getMinecraft();
            String screenshot = "materials-crafting.png";
            net.minecraft.util.ScreenShotHelper.saveScreenshot(
                new java.io.File("."),
                screenshot,
                mc.displayWidth,
                mc.displayHeight,
                mc.getFramebuffer());
            require(Files.isRegularFile(Path.of("screenshots", screenshot)), "material crafting screenshot written");
            AE2Button craft = WidgetTree
                .findFirstWithName(gui, supply ? "supply_build" : "craft_missing_materials", AE2Button.class);
            require(craft != null && craft.areAncestorsEnabled(), "one-click crafting button on material page");
            craft.onMousePressed(0);
            if (!supply) craft.onMousePressed(0);
            stockChecked = true;
        }

        private boolean checkPersistence(EntityPlayerMP player) {
            if (checkedLiveLink && checkedCollected) return true;
            var ledger = (ProjectorMaterialCrafting.Orders) DimensionManager.getWorld(0).mapStorage
                .loadData(ProjectorMaterialCrafting.Orders.class, "GTNR_ProjectorMaterialOrders");
            if (ledger == null) return true;
            NBTTagCompound before = new NBTTagCompound();
            ledger.writeToNBT(before);
            var requests = before.getTagList("Requests", 10);
            if (requests.tagCount() == 0) return true;
            require(requests.tagCount() == 1, "two orders for a single player");
            var request = requests.getCompoundTagAt(0);
            var lines = request.getTagList("Lines", 10);
            boolean live = false, collected = false;
            for (int i = 0; i < lines.tagCount(); i++) {
                var line = lines.getCompoundTagAt(i);
                live |= line.hasKey("Job");
                if (line.getInteger("Collected") <= 0) continue;
                collected = true;
                ItemStack part = ItemStack.loadItemStackFromNBT(line);
                int initial = orders.stream()
                    .filter(
                        order -> order.output()
                            .isItemEqual(part))
                    .findFirst()
                    .orElseThrow()
                    .initiallyAvailable();
                require(total(player, part) == initial, "an order output leaked into shared ME storage");
            }
            if ((!live || checkedLiveLink) && (!collected || checkedCollected)) return true;
            var snapshot = new ProjectorMaterialCrafting.Orders("snapshot");
            snapshot.readFromNBT(before);
            var after = new NBTTagCompound();
            snapshot.writeToNBT(after);
            require(before.equals(after), "order persistence lost ME links or collected stock");
            boolean resume = live && !checkedLiveLink;
            checkedLiveLink |= live;
            checkedCollected |= collected;
            System.out.println("[projector-me-qa] save round trip link=" + live + " held=" + collected);
            if (resume) {
                // Hold the processor output until the saved requester has had a tick to reattach.
                ProjectorMaterialCrafting.INSTANCE.clear();
                ledger.readFromNBT(before);
                System.out.println("[projector-me-qa] reloaded the live order before returning CPU outputs");
                return false;
            }
            return true;
        }

        private void checkServer(EntityPlayerMP player) {
            if (!checkPersistence(player)) return;
            for (int slot = 0; slot < processingChest.getSizeInventory(); slot++) {
                ItemStack stack = processingChest.getStackInSlot(slot);
                if (stack == null) continue;
                boolean matched = false;
                for (int i = 0; i < orders.size(); i++) {
                    CraftOrder order = orders.get(i);
                    if (stack.getItem() != order.input()) continue;
                    processed[i] += stack.stackSize;
                    require(processed[i] <= missing(order), "duplicate or surplus order for " + order.output());
                    processingChest.setInventorySlotContents(slot, null);
                    inject(order.output(), stack.stackSize);
                    matched = true;
                    break;
                }
                require(matched, "unexpected processing input " + stack);
            }
            for (int i = 0; i < orders.size(); i++) if (processed[i] != missing(orders.get(i))) return;
            if (++completeTicks < 40) return;
            require(checkedLiveLink && checkedCollected, "did not observe a persistent job and private stock");
            if (supply) {
                if (!"done".equals(feedback)) return;
                require(built == 33, "expected 33 new blocks around one existing casing, got " + built);
                require(
                    player.worldObj.getTileEntity(x, y, z) instanceof IGregTechTileEntity controller
                        && controller.getMetaTileID() == blastFurnaceId(),
                    "automatic build did not place the controller");
                for (var item : need.keySet())
                    require(total(player, item) == 0, "excess material after automatic build " + item);
                System.out.println(
                    "[projector-supply-qa] real ME CPU delivered " + Arrays.toString(processed)
                        + " then placed "
                        + built
                        + " blocks");
                player.worldObj.setBlock(x, y - 2, z - 6, Blocks.stone);
                player.playerNetServerHandler.setPlayerLocation(x + 0.5, y - 1, z - 5.5, 0, 0);
                prepareSurvey(player.worldObj);
                stage = Stage.SURVEY;
                ProjectorServer.openGui(player, 0);
                return;
            }
            for (var entry : need.entrySet()) {
                boolean hasPattern = orders.stream()
                    .anyMatch(
                        order -> order.output()
                            .isItemEqual(entry.getKey()));
                require(
                    total(player, entry.getKey()) == (hasPattern ? entry.getValue() : 0),
                    "final material balance for " + entry.getKey());
            }
            System.out.println(
                "[projector-material-crafting-qa] synchronized craftable markers and verified "
                    + Arrays.toString(processed)
                    + " exact missing outputs via the real ME CPU");
            finish(null);
        }

        private int missing(CraftOrder order) {
            return need.get(order.output()) - order.initiallyAvailable();
        }

        private void inject(ItemStack stack, int count) {
            require(
                me.injectItems(
                    AEItemStack.create(stack)
                        .setStackSize(count),
                    Actionable.MODULATE,
                    new MachineSource(provider)) == null,
                "inject into crafting network: " + stack);
        }

        private static void place(EntityPlayerMP player, int x, int y, int z, ITileDefinition def) {
            ItemStack stack = def.maybeStack(1)
                .get();
            player.worldObj.setBlock(x, y, z, Block.getBlockFromItem(stack.getItem()), stack.getItemDamage(), 3);
        }

        private enum SurveyStep {
            ENGINEERING,
            LIBRARY,
            START,
            MISSING,
            INSTALL_SECOND,
            RESTART,
            MIXED,
            RESTORE,
            RESCAN,
            INTACT,
            APPLIED
        }

        private record Coil(int x, int y, int z, Block block, int meta) {

            boolean matches(World world) {
                return world.getBlock(x, y, z) == block && world.getBlockMetadata(x, y, z) == meta;
            }

            void install(World world) {
                require(world.setBlock(x, y, z, block, meta, 3) && matches(world), "could not install " + this);
            }
        }

        private record CraftOrder(ItemStack output, Item input, int initiallyAvailable) {}
    }

    private static void require(boolean ok, String why) {
        if (!ok) throw new AssertionError(why);
    }

    private void finish(Throwable t) {
        try {
            var sw = new StringWriter();
            if (t != null) t.printStackTrace(new PrintWriter(sw));
            Files.writeString(Path.of("result.txt"), t == null ? "PASS" : "FAIL " + stage + " " + sw);
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
        done = true;
    }
}
