package com.xyp.gtneverreset.qa;

import java.io.File;
import java.math.BigInteger;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;

import com.cleanroommc.modularui.api.IPanelHandler;
import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.factory.GuiFactories;
import com.cleanroommc.modularui.screen.ModularScreen;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.gtnewhorizon.structurelib.alignment.constructable.IConstructable;
import com.xyp.gtneverreset.client.wireless.WirelessPowerCardPanel;
import com.xyp.gtneverreset.common.gui.WirelessPowerCardGui.PowerState;
import com.xyp.gtneverreset.common.gui.WirelessPowerCardGui.Session;
import com.xyp.gtneverreset.common.wireless.WirelessPowerRestart;
import com.xyp.gtneverreset.common.wireless.WirelessPowerSavedData;
import com.xyp.gtneverreset.common.wireless.WirelessPowerTransfer;
import com.xyp.gtneverreset.config.ScreenThemeConfig;
import com.xyp.gtneverreset.config.WirelessPowerCardConfig;
import com.xyp.gtneverreset.loader.ItemLoader;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;
import com.xyp.gtnrlib.gui.theme.ScreenTheme;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;
import gregtech.api.util.shutdown.ShutDownReasonRegistry;
import gregtech.common.misc.WirelessNetworkManager;

@Mod(
    modid = "gtnrwirelesspowercardqa",
    name = "Wireless Power Card QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class WirelessPowerCardChecks {

    private static final int Y = 80;
    private static final Path REPORT = Path.of("report.txt");
    private static final Path SETTINGS = Path.of("config", "GTNeverReset", "client.cfg");
    private final List<BaseMetaTileEntity> receivers = new ArrayList<>();
    private final StringBuilder report = new StringBuilder();
    private BaseMetaTileEntity loss, manual, blocked, inputBus, outputBus;
    private BigInteger initialBalance;
    private int firstProgress, recipeDuration;
    private volatile boolean advancing, crafted;
    private int ticks, menuTicks, delay, serial;
    private volatile int step;
    private volatile boolean retry, secondLoss, restored, paused, resumed;
    private volatile String secondId;
    private boolean launched, done;
    private volatile Throwable failure;
    private String diagnostic, located, originalHost, query;
    private volatile boolean scopeRequested, scopedLoss;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean("gtnr.wireless.power.card.qa")) FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || failure != null || !GregTechAPI.sFullLoadFinished) return;
        var server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager().playerEntityList.isEmpty()) return;
        var player = (EntityPlayerMP) server.getConfigurationManager().playerEntityList.get(0);
        try {
            if (++ticks > 2400) throw new AssertionError("Timeout at step " + step);
            if (ticks == 40) prepare(player);
            if (ticks == 90) open(player);
            if (ticks <= 90) return;
            var saved = WirelessPowerSavedData.get();
            if (secondId != null) {
                var selected = saved.connection(UUID.fromString(secondId));
                if (selected.paused()) {
                    paused = true;
                    for (var hatch : receivers.subList(0, 2)) {
                        var other = saved.connectionAt(hatch);
                        if (other != selected && other.paused()) throw new AssertionError("Paused the wrong input");
                    }
                } else if (paused) resumed = true;
            }
            if (manual.isAllowedToWork()) throw new AssertionError("Manually stopped furnace was restarted");
            if (blocked.isAllowedToWork()) throw new AssertionError("Furnace with paused input was restarted");
            if (retry && !secondLoss) {
                check(loss.isAllowedToWork() && !loss.wasShutdown(), "single restart enabled the furnace");
                stopForPowerLoss();
                secondLoss = true;
            }
            if (secondLoss && loss.isAllowedToWork() && !loss.wasShutdown()) restored = true;
            if (scopeRequested && !scopedLoss) {
                stopForPowerLoss();
                check(
                    ((MTEMultiBlockBase) loss.getMetaTileEntity()).mMaxProgresstime == 0,
                    "no interrupted recipe carried into the filtered restart");
                inputBus.setInventorySlotContents(0, Materials.Nickel.getDust(1));
                inputBus.setInventorySlotContents(1, Materials.Aluminium.getDust(3));
                initialBalance = WirelessNetworkManager.getUserEU(player.getUniqueID());
                scopedLoss = true;
            }
            if (scopedLoss && !crafted) verifyProduction(player);
        } catch (Throwable error) {
            failure = error;
        }
    }

    private void verifyProduction(EntityPlayerMP player) {
        var machine = (MTEMultiBlockBase) loss.getMetaTileEntity();
        if (machine.mMaxProgresstime > 0 && machine.mProgresstime > 0) {
            if (firstProgress == 0) {
                check(loss.isAllowedToWork() && !loss.wasShutdown(), "filtered start enabled normal processing");
                firstProgress = machine.mProgresstime;
                recipeDuration = machine.mMaxProgresstime;
            } else if (!advancing && machine.mProgresstime >= firstProgress + 10) {
                check(
                    machine.mMaxProgresstime == recipeDuration && inputBus.getStackInSlot(0) == null
                        && inputBus.getStackInSlot(1) == null,
                    "nickel and aluminium consumed; progress " + firstProgress
                        + " -> "
                        + machine.mProgresstime
                        + " of "
                        + recipeDuration
                        + " ticks");
                advancing = true;
            }
        }
        if (!advancing || machine.mMaxProgresstime > 0) return;
        ItemStack expected = Materials.NickelAluminide.getIngots(4);
        int count = 0;
        for (int slot = 0; slot < outputBus.getSizeInventory(); slot++) {
            ItemStack stack = outputBus.getStackInSlot(slot);
            if (stack != null && expected.isItemEqual(stack)) count += stack.stackSize;
        }
        check(
            count == 4 && loss.isAllowedToWork() && !loss.wasShutdown(),
            "existing 1688 K recipe completed with four nickel aluminide ingots");
        check(
            WirelessNetworkManager.getUserEU(player.getUniqueID())
                .compareTo(initialBalance) < 0,
            "wireless energy debited during production");
        crafted = true;
    }

    private void prepare(EntityPlayerMP player) {
        int x = (int) player.posX, z = (int) player.posZ + 2;
        var world = player.worldObj;
        world.setWorldTime(6000);
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -5; dz <= 5; dz++) world.setBlock(x + dx, Y - 1, z + dz, Blocks.stonebrick);
        }
        player.playerNetServerHandler.setPlayerLocation(x + 0.5, Y, z - 1.5, 0, 15);
        loss = furnace(player, x - 2, z);
        manual = furnace(player, x + 2, z);
        blocked = furnace(player, x + 2, z - 5);
        receivers.add(place(player, x - 1, Y, z - 1, GTNRMachineID.ModernChemicalReactorIV.id));
        receivers.add(place(player, x, Y, z - 1, GTNRMachineID.ModernMixerIV.id));
        receivers.add(place(player, x + 1, Y, z - 1, GTNRMachineID.DisassemblerHV.id));
        player.inventory.currentItem = 0;
        player.inventory.setInventorySlotContents(0, new ItemStack(ItemLoader.wirelessPowerCard));
        player.inventoryContainer.detectAndSendChanges();
    }

    private BaseMetaTileEntity furnace(EntityPlayerMP player, int x, int z) {
        var controller = place(player, x, Y, z, ItemList.Machine_Multi_BlastFurnace);
        ((IConstructable) controller.getMetaTileEntity()).construct(new ItemStack(Items.stick), false);
        receivers.add(place(player, x - 1, Y, z, ItemList.Hatch_Energy_HV));
        receivers.add(place(player, x + 1, Y, z, ItemList.Hatch_Energy_HV));
        place(player, x - 1, Y, z + 1, ItemList.Hatch_Maintenance);
        var input = place(player, x, Y, z + 1, ItemList.Hatch_Input_Bus_LV);
        var output = place(player, x, Y, z + 2, ItemList.Hatch_Output_Bus_LV);
        output.setFrontFacing(ForgeDirection.SOUTH);
        if (inputBus == null) {
            inputBus = input;
            outputBus = output;
        }
        place(player, x, Y + 3, z + 1, ItemList.Hatch_Muffler_LV).setFrontFacing(ForgeDirection.UP);
        return controller;
    }

    private BaseMetaTileEntity place(EntityPlayerMP player, int x, int y, int z, ItemList machine) {
        return place(
            player,
            x,
            y,
            z,
            machine.get(1)
                .getItemDamage());
    }

    private BaseMetaTileEntity place(EntityPlayerMP player, int x, int y, int z, int id) {
        var world = player.worldObj;
        world.setBlockToAir(x, y, z);
        world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        tile.setInitialValuesAsNBT(null, (short) id);
        tile.setOwnerUuid(player.getUniqueID());
        tile.setOwnerName(player.getCommandSenderName());
        tile.setFrontFacing(ForgeDirection.NORTH);
        return tile;
    }

    private void open(EntityPlayerMP player) {
        var owner = player.getUniqueID();
        WirelessNetworkManager.strongCheckOrAddUser(owner);
        WirelessNetworkManager.setUserEU(owner, new BigInteger("128450838860800"));
        var saved = WirelessPowerSavedData.get();
        var grid = WirelessPowerSavedData.teamSource(owner);
        for (var tile : List.of(loss, manual, blocked)) {
            var machine = (MTEMultiBlockBase) tile.getMetaTileEntity();
            machine.fixAllIssues();
            check(machine.checkStructure(true, tile), "formed EBF at " + tile.xCoord);
            tile.enableWorking();
        }
        for (var r : receivers) {
            check(WirelessPowerTransfer.connect(r, player, grid), "connected " + r.getMetaTileID() + " at " + r.xCoord);
        }
        var locked = saved.connectionAt(receivers.get(4));
        saved.toggle(locked.id, owner);
        ((MTEMultiBlockBase) blocked.getMetaTileEntity()).stopMachine(ShutDownReasonRegistry.POWER_LOSS);
        var single = saved.connectionAt(receivers.get(8));
        saved.toggle(single.id, owner);
        manual.disableWorking();
        stopForPowerLoss();
        verifyRestartGuards(player, saved);
        GuiFactories.playerInventory()
            .openFromMainHand(player);
    }

    private void verifyRestartGuards(EntityPlayerMP player, WirelessPowerSavedData saved) {
        UUID owner = player.getUniqueID();
        var snapshots = saved.connectionSnapshots(owner);
        var inputs = snapshots.stream()
            .filter(
                s -> receivers.subList(0, 2)
                    .contains(s.tile()))
            .toList();
        var other = snapshots.stream()
            .filter(
                s -> receivers.subList(2, 4)
                    .contains(s.tile()))
            .toList();
        check(
            "manual".equals(WirelessPowerRestart.start(player, saved, manual, other)) && !manual.isAllowedToWork(),
            "manual stop is protected");
        var machine = (MTEMultiBlockBase) loss.getMetaTileEntity();
        var energy = WirelessNetworkManager.getUserEU(owner);
        boolean formed = machine.mMachine;
        try {
            loss.setOwnerUuid(UUID.randomUUID());
            check(
                "denied".equals(WirelessPowerRestart.start(player, saved, loss, inputs)) && !loss.isAllowedToWork(),
                "changed owner blocks restart");
            loss.setOwnerUuid(owner);
            WirelessNetworkManager.setUserEU(owner, BigInteger.ZERO);
            check(
                "empty".equals(WirelessPowerRestart.start(player, saved, loss, inputs)) && !loss.isAllowedToWork(),
                "empty grid blocks restart");
            WirelessNetworkManager.setUserEU(owner, energy);
            machine.mMachine = false;
            check(
                "incomplete".equals(WirelessPowerRestart.start(player, saved, loss, inputs)) && !loss.isAllowedToWork(),
                "unformed machine blocks restart");
        } finally {
            machine.mMachine = formed;
            loss.setOwnerUuid(owner);
            WirelessNetworkManager.setUserEU(owner, energy);
        }
        check(
            WirelessPowerRestart.blocked(player, saved, loss, inputs)
                .isEmpty(),
            "guard fixture restored");
    }

    private void stopForPowerLoss() {
        ((MTEMultiBlockBase) loss.getMetaTileEntity()).stopMachine(ShutDownReasonRegistry.POWER_LOSS);
        check(loss.wasShutdown() && !loss.isAllowedToWork(), "EBF stopped with POWER_LOSS");
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END || done) return;
        var mc = Minecraft.getMinecraft();
        if (!launched && mc.theWorld == null && mc.currentScreen != null && ++menuTicks > 60) {
            launched = true;
            mc.launchIntegratedServer(
                "power-card-" + System.currentTimeMillis(),
                "Wireless Power Card QA",
                new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
        }
        if (failure == null) {
            if (delay > 0) delay--;
            return;
        }
        failure.printStackTrace();
        report.append("Step ")
            .append(step)
            .append(' ')
            .append(failure)
            .append('\n')
            .append(diagnostic)
            .append('\n');
        finish(mc, false);
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || done || failure != null) return;
        var screen = ModularScreen.getCurrent();
        if (screen == null || !(screen.getMainPanel() instanceof WirelessPowerCardPanel panel)) return;
        if (delay > 0 || panel.isOpening()) return;
        delay = 7;
        try {
            var data = ((Session) field(panel, "session")).display();
            diagnostic = data.toString();
            if (data.hasKey("rows") && drive(screen, panel, data)) {
                report.append("step ")
                    .append(step++)
                    .append('\n');
            }
        } catch (Throwable error) {
            failure = error;
        }
    }

    private boolean drive(ModularScreen screen, WirelessPowerCardPanel panel, NBTTagCompound data) throws Exception {
        var mc = Minecraft.getMinecraft();
        var controller = tag(panel, "controller");
        var target = tag(panel, "target");
        var log = data.getCompoundTag("restartLog");
        var settings = screen.getPanelManager()
            .getOpenPanel("wireless_power_settings");
        var reports = (IPanelHandler) field(panel, "reportPanel");
        switch (step) {
            case 0 -> {
                if (data.getInteger("deviceCount") != 6) return false;
                capture(mc, "overview");
                int row = lossRow(data);
                check(row >= 0, "two hatches grouped under the stopped furnace");
                press(((IWidget[]) field(panel, "deviceRows"))[row]);
            }
            case 1 -> {
                if (!"loss".equals(controller.getString("host")) || target.getString("id")
                    .isEmpty()) return false;
                check(
                    controller.getInteger("members") == 2 && data.getInteger("startable") == 1,
                    "only the power-loss controller is restartable");
                secondId = target.getString("id");
                press(((IWidget[]) field(panel, "hatchRows"))[1]);
            }
            case 2 -> {
                if (target.getString("id")
                    .equals(secondId)) return false;
                secondId = target.getString("id");
                originalHost = controller.getString("id");
                query = "D" + target.getInteger("dimension")
                    + "  "
                    + target.getInteger("x")
                    + ", "
                    + target.getInteger("y")
                    + ", "
                    + target.getInteger("z");
                checkSplit(panel, false);
                capture(mc, "selected-input");
                button(panel, "pause");
            }
            case 3 -> {
                if (!paused || !target.getBoolean("paused")) return false;
                check(
                    secondId.equals(target.getString("id")) && data.getInteger("startable") == 0,
                    "only the selected input paused; restart is blocked");
                capture(mc, "paused-input");
                button(panel, "pause");
            }
            case 4 -> {
                if (!resumed || target.getBoolean("paused") || data.getInteger("startable") != 1) return false;
                check(secondId.equals(target.getString("id")), "the selected input resumed");
                button(panel, "startOne");
            }
            case 5 -> {
                if (!completed(log) || log.getBoolean("batch")) return false;
                check(log.getInteger("idle") == 1, "single restart returned to idle without a recipe");
                serial = log.getInteger("serial");
                capture(mc, "single-restart");
                retry = true;
            }
            case 6 -> {
                if (!secondLoss || data.getInteger("startable") != 1) return false;
                button(panel, "startAll");
            }
            case 7 -> {
                if (!restored || !reports.isPanelOpen()
                    || !completed(log)
                    || !log.getBoolean("batch")
                    || serial == log.getInteger("serial")) return false;
                check(
                    log.getInteger("idle") == 1 && log.getInteger("skipped") == 1 && log.getInteger("total") == 2,
                    "batch restart skipped a paused input and preserved the manual stop");
                capture(mc, "batch-report");
                reports.closePanel();
            }
            case 8 -> {
                if (reports.isPanelOpen()) return false;
                serial = log.getInteger("serial");
                button(panel, "history");
            }
            case 9 -> {
                if (!reports.isPanelOpen()) return false;
                check(log.getInteger("serial") == serial && completed(log), "opening history did not restart again");
                var results = log.getTagList("rows", 10);
                int index = originalHost.equals(
                    results.getCompoundTagAt(0)
                        .getString("id")) ? 1 : 0;
                located = results.getCompoundTagAt(index)
                    .getString("id");
                check(!located.equals(originalHost), "locating another controller via history");
                var entries = screen.getPanelManager()
                    .getTopMostPanel()
                    .getChildren()
                    .get(0)
                    .getChildren()
                    .get(1)
                    .getChildren()
                    .get(0);
                press(
                    entries.getChildren()
                        .get(index));
            }
            case 10 -> {
                if (reports.isPanelOpen() || !located.equals(controller.getString("id"))) return false;
                check("paused".equals(controller.getString("block")), "history selected the blocked controller");
                capture(mc, "located");
                button(panel, "gear");
            }
            case 11 -> {
                if (settings == null) return false;
                capture(mc, "settings");
                press(find(settings, "side-1"));
            }
            case 12 -> press(find(settings, "settings-cancel"));
            case 13 -> {
                if (settings != null) return false;
                check(!WirelessPowerCardConfig.left, "cancel discarded the preview");
                button(panel, "gear");
            }
            case 14 -> {
                if (settings == null) return false;
                press(find(settings, "side-1"));
            }
            case 15 -> {
                check(
                    ((Interactable) find(settings, "ratio")).onMouseScroll(UpOrDown.UP, 1),
                    "width slider consumed a wheel step");
                press(find(settings, "density-0"));
            }
            case 16 -> press(find(settings, "pref-src"));
            case 17 -> press(find(settings, "settings-page-1"));
            case 18 -> press(find(settings, "skin-2"));
            case 19 -> press(find(settings, "hue-1-6"));
            case 20 -> {
                capture(mc, "colors");
                press(find(settings, "settings-save"));
            }
            case 21 -> {
                if (settings != null) return false;
                check(
                    WirelessPowerCardConfig.left && WirelessPowerCardConfig.ratio == 45
                        && WirelessPowerCardConfig.density == 0
                        && WirelessPowerCardConfig.source
                        && WirelessPowerCardConfig.hues[0] == 6
                        && ScreenThemeConfig.wirelessPowerCard == ScreenTheme.AE2_DARK_PURPLE,
                    "saved left layout at 45%, compact rows, source, theme and connected color");
                var config = Files.readString(SETTINGS);
                check(
                    config.contains("wireless_power_card") && config.contains("B:left=true")
                        && config.contains("I:density=0")
                        && config.contains("I:ratio=45")
                        && config.contains("AE2_DARK_PURPLE"),
                    "display settings written to the isolated client config");
                check(located.equals(controller.getString("id")), "settings retained located controller");
                checkSplit(panel, true);
                capture(mc, "compact-left");
                setScale(mc, 4);
            }
            case 22 -> {
                capture(mc, "small");
                button(panel, "gear");
            }
            case 23 -> {
                if (settings == null) return false;
                capture(mc, "small-settings");
                press(find(settings, "settings-cancel"));
            }
            case 24 -> {
                if (settings != null) return false;
                press(((IWidget[]) field(panel, "deviceRows"))[0]);
            }
            case 25 -> {
                capture(mc, "small-inputs");
                button(panel, "back");
            }
            case 26 -> setScale(mc, 1);
            case 27 -> {
                capture(mc, "wide");
                button(panel, "sourceLink");
            }
            case 28 -> {
                if (!data.getBoolean("sources")) return false;
                capture(mc, "sources");
                check(screen.onMousePressed(1), "right-click returns from power sources");
            }
            case 29 -> {
                if (data.getBoolean("sources")) return false;
                press(((IWidget[]) field(panel, "filters"))[PowerState.POWER_LOSS.ordinal()]);
            }
            case 30 -> {
                if (data.getInteger("state") != PowerState.POWER_LOSS.ordinal()) return false;
                check(
                    data.getInteger("matched") == 1 && data.getInteger("startable") == 0,
                    "outage filter shows only the blocked furnace after batch start");
                capture(mc, "remaining-loss");
                button(panel, "clear");
            }
            case 31 -> {
                if (data.getInteger("state") != 0) return false;
                scopeRequested = true;
                var search = (TextFieldWidget) field(panel, "search");
                search.setText(query);
                var changed = TextFieldWidget.class.getDeclaredMethod("onTextChanged");
                changed.setAccessible(true);
                changed.invoke(search);
            }
            case 32 -> {
                if (!scopedLoss || !query.equals(data.getString("filter")) || data.getInteger("startable") != 1)
                    return false;
                check(
                    data.getInteger("matched") == 1 && data.getInteger("stopped") == 1
                        && secondId.equals(data.getString("matchedInput"))
                        && secondId.equals(target.getString("id"))
                        && originalHost.equals(controller.getString("id")),
                    "spaced coordinates select exact hatch and narrow batch scope");
                capture(mc, "filtered-input");
                button(panel, "startAll");
            }
            case 33 -> {
                if (!reports.isPanelOpen() || !completed(log) || log.getInteger("serial") == serial) return false;
                check(
                    log.getBoolean("batch") && log.getInteger("total") == 1
                        && log.getInteger("running") == 1
                        && "restarted".equals(
                            log.getTagList("rows", 10)
                                .getCompoundTagAt(0)
                                .getString("code"))
                        && originalHost.equals(
                            log.getTagList("rows", 10)
                                .getCompoundTagAt(0)
                                .getString("id")),
                    "filtered batch started only the matched host");
                capture(mc, "filtered-report");
                reports.closePanel();
            }
            case 34 -> {
                if (reports.isPanelOpen() || !advancing) return false;
                capture(mc, "filtered-producing");
                button(panel, "clear");
            }
            case 35 -> {
                if (!data.getString("filter")
                    .isEmpty()) return false;
                setScale(mc, 4);
            }
            case 36 -> button(panel, "header");
            case 37 -> {
                if (data.getInteger("sort") != 1) return false;
                check(
                    located.equals(
                        data.getTagList("rows", 10)
                            .getCompoundTagAt(0)
                            .getString("id")),
                    "narrow sort moved remaining outage to first row");
                press(((IWidget[]) field(panel, "deviceRows"))[0]);
            }
            case 38 -> {
                if (!located.equals(controller.getString("id"))) return false;
                capture(mc, "small-sorted");
                check(screen.onMousePressed(1), "right-click closes narrow input details");
            }
            case 39 -> button(panel, "header");
            case 40 -> {
                if (data.getInteger("sort") != 0) return false;
                check(located.equals(controller.getString("id")), "sort retains the selected controller");
                press(((IWidget[]) field(panel, "deviceRows"))[0]);
            }
            case 41 -> {
                if (!originalHost.equals(controller.getString("id"))) return false;
                button(panel, "back");
            }
            case 42 -> {
                check(((IWidget) field(panel, "list")).isEnabled(), "reopened and closed narrow details");
            }
            case 43 -> {
                if (!crafted) return false;
                capture(mc, "finished-recipe");
                finish(mc, true);
            }
        }
        return true;
    }

    private void checkSplit(WirelessPowerCardPanel panel, boolean left) throws Exception {
        var devices = ((IWidget[]) field(panel, "deviceRows"))[0].getArea();
        var hatches = ((IWidget[]) field(panel, "hatchRows"))[0].getArea();
        check(
            devices.width > 0 && hatches.width > 0
                && (left ? hatches.x + hatches.width <= devices.x : devices.x + devices.width <= hatches.x),
            "device and input rows do not overlap; details on " + (left ? "left" : "right"));
    }

    private static boolean completed(NBTTagCompound log) {
        return log.hasKey("serial") && !log.getBoolean("pending") && log.getInteger("total") > 0;
    }

    private static int lossRow(NBTTagCompound data) {
        var rows = data.getTagList("rows", 10);
        for (int i = 0; i < rows.tagCount(); i++) {
            var row = rows.getCompoundTagAt(i);
            if (row.getBoolean("group") && "loss".equals(row.getString("host"))
                && row.getString("block")
                    .isEmpty())
                return i;
        }
        return -1;
    }

    private static void setScale(Minecraft mc, int scale) {
        mc.gameSettings.guiScale = scale;
        var size = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        if (size.getScaleFactor() != scale) throw new AssertionError("Expected GUI scale " + scale);
        mc.currentScreen.setWorldAndResolution(mc, size.getScaledWidth(), size.getScaledHeight());
    }

    private static NBTTagCompound tag(WirelessPowerCardPanel panel, String method) throws Exception {
        var getter = WirelessPowerCardPanel.class.getDeclaredMethod(method);
        getter.setAccessible(true);
        var tag = (NBTTagCompound) getter.invoke(panel);
        return tag == null ? new NBTTagCompound() : tag;
    }

    private static Object field(WirelessPowerCardPanel panel, String name) throws Exception {
        var f = WirelessPowerCardPanel.class.getDeclaredField(name);
        f.setAccessible(true);
        return f.get(panel);
    }

    private static void button(WirelessPowerCardPanel panel, String name) throws Exception {
        press((IWidget) field(panel, name));
    }

    private static IWidget find(IWidget parent, String name) {
        if (parent.isName(name)) return parent;
        for (var child : parent.getChildren()) {
            var result = find(child, name);
            if (result != null) return result;
        }
        return null;
    }

    private static void press(IWidget widget) {
        if (!(widget instanceof Interactable control) || !widget.isValid()
            || !widget.areAncestorsEnabled()
            || !widget.isEnabled()
            || widget.getArea()
                .isEmpty()) {
            throw new AssertionError("Inactive widget " + widget);
        }
        control.onMousePressed(0);
    }

    private void capture(Minecraft mc, String id) throws Exception {
        var area = ModularScreen.getCurrent()
            .getPanelManager()
            .getTopMostPanel()
            .getArea();
        var size = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        check(
            area.width > 0 && area.height > 0
                && area.x >= 0
                && area.y >= 0
                && area.x + area.width <= size.getScaledWidth()
                && area.y + area.height <= size.getScaledHeight(),
            id + " in bounds at " + size.getScaledWidth() + " x " + size.getScaledHeight());
        var file = Path.of("screenshots", id + ".png");
        Files.deleteIfExists(file);
        ScreenShotHelper
            .saveScreenshot(new File("."), id + ".png", mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        check(Files.isRegularFile(file) && Files.size(file) > 1024, "captured " + id);
    }

    private synchronized void check(boolean condition, String description) {
        if (!condition) throw new AssertionError(description);
        report.append("PASS ")
            .append(description)
            .append('\n');
    }

    private void finish(Minecraft mc, boolean success) throws Exception {
        done = true;
        Files.writeString(REPORT, report);
        Files.writeString(Path.of("result.txt"), success ? "PASS\n" : "FAIL\n");
        mc.shutdown();
    }
}
