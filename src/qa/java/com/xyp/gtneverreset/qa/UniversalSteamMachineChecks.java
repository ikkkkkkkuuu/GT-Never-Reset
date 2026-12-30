package com.xyp.gtneverreset.qa;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;

import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.drawable.DrawableStack;
import com.cleanroommc.modularui.drawable.DynamicDrawable;
import com.cleanroommc.modularui.drawable.GuiTextures;
import com.cleanroommc.modularui.screen.GuiContainerWrapper;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.value.sync.LongSyncValue;
import com.cleanroommc.modularui.widget.ScrollWidget;
import com.cleanroommc.modularui.widget.WidgetTree;
import com.cleanroommc.modularui.widgets.ButtonWidget;
import com.cleanroommc.modularui.widgets.ItemDisplayWidget;
import com.cleanroommc.modularui.widgets.textfield.TextFieldWidget;
import com.xyp.gtneverreset.common.machine.multiblock.UniversalSteamMachineController;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.enums.TieredVariant;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.modularui2.GTGuiThemes;
import gregtech.api.recipe.RecipeMap;
import gregtech.api.recipe.RecipeMaps;
import gregtech.api.util.GTOreDictUnificator;
import gregtech.common.gui.modularui.widget.SteamGaugeWidget;
import gtPlusPlus.xmod.gregtech.api.enums.GregtechItemList;
import gtPlusPlus.xmod.gregtech.api.metatileentity.implementations.base.MTEHatchCustomFluidBase;

@Mod(
    modid = "gtnruniversalsteamqa",
    name = "Universal Steam Machine QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class UniversalSteamMachineChecks {

    private static final int Y = 80;
    private static final int MODES = 13, WASHER = 9, FURNACE = 10;
    private static final int CAPACITY = 64_000;
    private final StringBuilder report = new StringBuilder();
    private volatile boolean ready, edited, accepted, captured, stalled, shortageCaptured, done;
    private volatile int confirmedMode = -1;
    private int clientTicks, serverTicks, frames, furnaceStart, resumed;
    private int selected, wheelStep;
    private boolean opening, scrolledPopup;
    private boolean launched;
    private Object cofhListener;
    private BaseMetaTileEntity controller;
    private UniversalSteamMachineController machine;
    private MTEHatchCustomFluidBase steam;
    private List<RecipeMap<?>> maps;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (done || event.phase != TickEvent.Phase.END || !GregTechAPI.sFullLoadFinished) return;
        var server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager().playerEntityList.isEmpty()) return;
        var player = (EntityPlayerMP) server.getConfigurationManager().playerEntityList.get(0);
        try {
            if (++serverTicks > 1600) throw new AssertionError(
                "timeout, mode " + machine.getMachineMode()
                    + ", limit "
                    + machine.getParallelLimit()
                    + ", steam "
                    + steam.getFluidAmount()
                    + ", edited "
                    + edited
                    + ", captured "
                    + captured
                    + ", confirmed "
                    + confirmedMode
                    + ", selected "
                    + selected
                    + ", wheel "
                    + wheelStep);
            if (serverTicks == 1) {
                player.capabilities.allowFlying = player.capabilities.isFlying = true;
                player.sendPlayerAbilities();
                player.playerNetServerHandler.setPlayerLocation(.5, Y, -3.5, 0, 0);
                checkCrafting(player.worldObj);
                construct(player);
                checkSteamBuses(player.worldObj);
            }
            // GT delays processing until startup and the first structure refresh have completed.
            if (serverTicks == 120) startWasher();
            if (serverTicks == 130) {
                var washed = GTOreDictUnificator.get(OrePrefixes.crushedPurified, Materials.Iron, 1L);
                require(
                    countOutput(washed) == 1 && steam.getFluidAmount() == CAPACITY - 300,
                    "washed one crushed iron in 10 ticks at 30 L/t, stored " + steam
                        .getFluidAmount() + ", output " + countOutput(washed) + ", progress " + machine.mProgresstime);
                Arrays.fill(machine.mOutputBusses.get(0).mInventory, null);
                require(machine.onRightclick(controller, player), "opened the formed machine's GUI");
                ready = true;
            }
            if (ready && !captured && confirmedMode != machine.getMachineMode()) checkMode();
            if (edited && !accepted && machine.getMachineMode() == FURNACE && machine.getParallelLimit() == 2) {
                require(
                    machine.getRecipeMap() == RecipeMaps.furnaceRecipes,
                    "server received furnace mode and limit 2");
                accepted = true;
            }
            if (!captured) return;
            if (furnaceStart == 0) {
                startFurnace();
                furnaceStart = serverTicks;
            } else {
                verifyFurnace(serverTicks - furnaceStart);
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private void checkCrafting(World world) {
        var grid = new InventoryCrafting(new Container() {

            @Override
            public boolean canInteractWith(EntityPlayer player) {
                return true;
            }
        }, 3, 3);
        var recipes = CraftingManager.getInstance();
        for (int slot = 0; slot < 9; slot++) {
            grid.setInventorySlotContents(
                slot,
                slot == 4 ? new ItemStack(Items.ender_pearl) : new ItemStack(Blocks.obsidian));
        }
        var core = recipes.findMatchingRecipe(grid, world);
        require(ItemStack.areItemStacksEqual(core, GTNRItemList.WorldCore.get(1)), "world core crafting");
        for (int slot = 0; slot < 9; slot++) {
            grid.setInventorySlotContents(
                slot,
                slot == 4 ? ItemList.Machine_HP_Hammer.get(1)
                    : slot % 2 == 0 ? ItemList.Casing_BronzePlatedBricks.get(1) : core.copy());
        }
        var crafted = recipes.findMatchingRecipe(grid, world);
        require(
            ItemStack.areItemStacksEqual(crafted, GTNRItemList.UniversalSteamMachine.get(1)),
            "steam controller crafting");
    }

    private void construct(EntityPlayerMP player) {
        var world = player.worldObj;
        controller = place(world, 0, GTNRItemList.UniversalSteamMachine.get(1));
        controller.setOwnerName(player.getCommandSenderName());
        controller.setOwnerUuid(player.getUniqueID());
        controller.disableWorking();
        machine = (UniversalSteamMachineController) controller.getMetaTileEntity();
        machine.construct(new ItemStack(Items.stick), false);
        place(world, -1, ItemList.Hatch_Input_Bus_LV.get(1));
        place(world, 1, ItemList.Hatch_Output_Bus_LV.get(1));
        place(world, 2, ItemList.Hatch_Input_LV.get(1));
        require(!machine.checkStructure(true, controller), "missing steam hatch rejected");
        steam = (MTEHatchCustomFluidBase) place(world, -2, GregtechItemList.Hatch_Input_Steam.get(1))
            .getMetaTileEntity();
        require(
            machine.checkStructure(true, controller) && steam.getCapacity() == CAPACITY
                && machine.mInputHatches.size() == 1
                && machine.mDualInputHatches.isEmpty(),
            "formed with one dedicated steam hatch, ordinary LV buses, a water hatch and no maintenance");
        var core = world.getBlock(0, Y + 2, 2);
        require(world.setBlockToAir(0, Y + 2, 2) && !machine.checkStructure(true, controller), "missing core rejected");
        world.setBlock(0, Y + 2, 2, core);
        require(machine.checkStructure(true, controller), "restored core and reformed");
    }

    private static BaseMetaTileEntity place(World world, int x, ItemStack stack) {
        world.setBlock(x, Y, 0, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, Y, 0);
        tile.setInitialValuesAsNBT(null, (short) stack.getItemDamage());
        tile.setFrontFacing(ForgeDirection.NORTH);
        return tile;
    }

    private void checkSteamBuses(World world) {
        var tile = place(world, 8, GTNRItemList.UniversalSteamMachine.get(1));
        tile.disableWorking();
        var other = (UniversalSteamMachineController) tile.getMetaTileEntity();
        other.construct(new ItemStack(Items.stick), false);
        place(world, 6, GregtechItemList.Hatch_Input_Steam.get(1));
        place(world, 7, GregtechItemList.Hatch_Input_Bus_Steam.get(1));
        place(world, 9, GregtechItemList.Hatch_Output_Bus_Steam.get(1));
        require(other.checkStructure(true, tile), "formed with just steam buses and one steam hatch");
        place(world, 10, GregtechItemList.Hatch_Input_Steam.get(1));
        require(!other.checkStructure(true, tile), "rejected two steam hatches");
    }

    private void startWasher() {
        require(machine.getmStartUpCheck() < 0, "finished controller startup");
        require(
            machine.mMachine && machine.getParallelLimit() == 0 && machine.getMaxParallelRecipes() == 16_384,
            "default automatic parallelism with a 16,384 ceiling");
        maps = List.of(
            RecipeMaps.hammerRecipes,
            RecipeMaps.compressorRecipes,
            RecipeMaps.alloySmelterRecipes,
            RecipeMaps.maceratorRecipes,
            RecipeMaps.circuitAssemblerRecipes,
            RecipeMaps.mixerNonCellRecipes,
            RecipeMaps.centrifugeNonCellRecipes,
            RecipeMaps.thermalCentrifugeRecipes,
            RecipeMaps.chemicalBathRecipes,
            RecipeMaps.oreWasherRecipes,
            RecipeMaps.furnaceRecipes,
            RecipeMaps.extractorRecipes,
            RecipeMaps.fluidExtractionRecipes);
        require(
            machine.getAvailableRecipeMaps()
                .equals(maps),
            "13 recipe maps in GUI order");
        machine.mInputBusses.get(0).disableFilter = false;
        machine.mInputHatches.get(0).disableFilter = false;
        machine.setMachineMode(WASHER);
        var input = machine.mInputBusses.get(0).mInventory;
        var water = machine.mInputHatches.get(0);
        input[0] = GTOreDictUnificator.get(OrePrefixes.crushed, Materials.Iron, 1L);
        water.setFillableStack(Materials.Water.getFluid(1000));
        controller.enableWorking();
        require(
            !machine.checkProcessing()
                .wasSuccessful() && input[0].stackSize == 1 && water.getFluidAmount() == 1000,
            "no steam preserves both recipe inputs");
        steam.setFillableStack(Materials.Steam.getGas(CAPACITY));
        water.setFillableStack(Materials.Water.getFluid(999));
        require(
            !machine.checkProcessing()
                .wasSuccessful() && input[0].stackSize == 1
                && water.getFluidAmount() == 999
                && steam.getFluidAmount() == CAPACITY,
            "one litre short preserves ore, water and steam");
        water.setFillableStack(Materials.Water.getFluid(1000));
        var result = machine.checkProcessing();
        require(
            result.wasSuccessful() && water.getFluidAmount() == 0 && (input[0] == null || input[0].stackSize == 0),
            "consumed ore and 1,000 L water, result " + result.getDisplayString());
    }

    private void checkMode() {
        int mode = machine.getMachineMode();
        var map = maps.get(mode);
        var bus = machine.mInputBusses.get(0);
        var hatch = machine.mInputHatches.get(0);
        var cobble = new ItemStack(Blocks.cobblestone);
        var water = Materials.Water.getFluid(1000);
        boolean canInsert = bus.allowPutStack(bus.getBaseMetaTileEntity(), 0, ForgeDirection.NORTH, cobble);
        require(
            machine.getRecipeMap() == map && bus.mRecipeMap == map
                && hatch.mRecipeMap == map
                && canInsert == map.containsInput(cobble)
                && hatch.isFluidInputAllowed(water) == map.containsInput(water),
            "mode " + mode + " and both LV filters use " + map.unlocalizedName);
        confirmedMode = mode;
    }

    private void startFurnace() {
        var saved = new NBTTagCompound();
        machine.saveNBTData(saved);
        machine.setMachineMode(0);
        machine.setParallelLimit(0);
        machine.loadNBTData(saved);
        require(
            machine.checkStructure(true, controller) && machine.getMachineMode() == FURNACE
                && machine.getParallelLimit() == 2,
            "mode and limit survived NBT and reformation");
        checkMode();
        var input = machine.mInputBusses.get(0).mInventory;
        input[0] = new ItemStack(Blocks.cobblestone, 3);
        steam.setFillableStack(Materials.Steam.getGas(CAPACITY));
        var output = machine.mOutputBusses.get(0).mInventory;
        Arrays.setAll(output, i -> new ItemStack(Items.diamond, 64));
        require(
            !machine.checkProcessing()
                .wasSuccessful() && input[0].stackSize == 3 && steam.getFluidAmount() == CAPACITY,
            "full output bus preserves cobblestone and steam");
        Arrays.fill(output, null);
        // The bus is scanned in reverse slot order. An unsmeltable stack must not mask the cobblestone.
        input[1] = new ItemStack(Blocks.bedrock);
        var result = machine.checkProcessing();
        require(
            result.wasSuccessful() && input[0] != null && input[0].stackSize == 1 && input[1].stackSize == 1,
            "two parallel smelts, result " + result.getDisplayString());
        var task = machine.getRecipeThreadTasks()
            .get(0);
        require(
            task.getParallels() == 2 && task.getDuration() == 10 && task.getEUt() == 8,
            "one 10-tick job with two parallel 4 EU/t recipes");
        input[0] = null;
    }

    private void verifyFurnace(int elapsed) {
        var stone = new ItemStack(Blocks.stone);
        if (resumed != 0) {
            switch (serverTicks - resumed) {
                case 6 -> require(countOutput(stone) == 0 && steam.getFluidAmount() == 16, "no output before tick ten");
                case 7 -> require(
                    countOutput(stone) == 2 && steam.getFluidAmount() == 0,
                    "resumed for exactly seven ticks and delivered two stone");
                case 17 -> {
                    require(countOutput(stone) == 2, "no duplicate output after completion");
                    finish(null);
                }
            }
            return;
        }
        switch (elapsed) {
            case 3 -> {
                require(
                    steam.getFluidAmount() == CAPACITY - 48 && countOutput(stone) == 0,
                    "two 4 EU/t smelts consumed 16 L/t for three ticks");
                steam.setFillableStack(Materials.Steam.getGas(15));
            }
            case 8 -> {
                require(
                    steam.getFluidAmount() == 15 && countOutput(stone) == 0
                        && machine.getRecipeThreadTasks()
                            .get(0)
                            .getProgress() == 3,
                    "five stalled ticks preserved progress and the partial steam charge");
                stalled = true;
            }
        }
        if (shortageCaptured) {
            steam.setFillableStack(Materials.Steam.getGas(7 * 16));
            resumed = serverTicks;
        }
    }

    private int countOutput(ItemStack expected) {
        return Arrays.stream(machine.mOutputBusses.get(0).mInventory)
            .filter(item -> item != null && expected.isItemEqual(item))
            .mapToInt(item -> item.stackSize)
            .sum();
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getMinecraft();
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
            if (++clientTicks > 3000) throw new AssertionError("client timeout");
            if (!launched && mc.theWorld == null && mc.currentScreen != null && clientTicks > 60) {
                launched = true;
                mc.gameSettings.pauseOnLostFocus = false;
                if (Loader.isModLoaded("CoFHCore")) {
                    // Avoid concurrent ore dictionary rebuilds during integrated server login.
                    cofhListener = Class.forName("cofh.core.util.FMLEventHandler")
                        .getField("instance")
                        .get(null);
                    FMLCommonHandler.instance()
                        .bus()
                        .unregister(cofhListener);
                }
                mc.launchIntegratedServer(
                    "steam-" + System.currentTimeMillis(),
                    "Universal Steam Machine QA",
                    new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            }
            if (ready && !shortageCaptured) mc.ingameGUI.getChatGUI()
                .clearChatMessages();
            if (ready && cofhListener != null) {
                FMLCommonHandler.instance()
                    .bus()
                    .register(cofhListener);
                cofhListener = null;
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        if (done || !ready || shortageCaptured || event.phase != TickEvent.Phase.END) return;
        if (captured && !stalled) return;
        var mc = Minecraft.getMinecraft();
        if (!(mc.currentScreen instanceof GuiContainerWrapper gui) || ++frames < (selected == 0 || edited ? 30 : 10))
            return;
        try {
            var screen = gui.getScreen();
            var panel = screen.getMainPanel();
            var sync = screen.getSyncManager()
                .getPanelSyncManager(panel.getName());
            int stored = sync.findSyncHandler("steamStored", IntSyncValue.class)
                .getIntValue();
            if (!edited) {
                int mode = sync.findSyncHandler("machineMode", IntSyncValue.class)
                    .getIntValue();
                if (!selectModes(mc, panel, mode)) return;
                var limit = WidgetTree.findFirstWithName(panel, "steamParallelLimit", TextFieldWidget.class);
                require(
                    limit.areAncestorsEnabled() && stored == CAPACITY - 300
                        && sync.findSyncHandler("steamParallelLimit", IntSyncValue.class)
                            .getIntValue() == 0,
                    "steam gauge and automatic parallel limit synchronized");
                require(
                    WidgetTree.findFirstWithNameNullable(panel, "steamStatus") == null
                        && WidgetTree.findFirstWithNameNullable(panel, "steamParallels") == null,
                    "no extra steam or parallel rows on the controller screen");
                limit.getContext()
                    .focus(limit);
                limit.setText("2");
                limit.getContext()
                    .removeFocus();
                edited = true;
                frames = 0;
            } else if (accepted && !captured) {
                require(
                    sync.findSyncHandler("machineMode", IntSyncValue.class)
                        .getIntValue() == FURNACE
                        && sync.findSyncHandler("steamParallelLimit", IntSyncValue.class)
                            .getIntValue() == 2,
                    "furnace and parallel limit round trip");
                capture(mc, "furnace");
                captured = true;
                frames = 0;
            } else if (stalled && stored == 15) {
                require(
                    sync.findSyncHandler("steamRequired", LongSyncValue.class)
                        .getLongValue() == 16 && WidgetTree.findFirstWithName(panel, "steamShortage")
                            .areAncestorsEnabled(),
                    "GUI reports 16 L/t required with 15 L available while stalled");
                capture(mc, "shortage");
                shortageCaptured = true;
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private boolean selectModes(Minecraft mc, ModularPanel panel, int mode) {
        var popup = panel.getScreen()
            .getPanelManager()
            .getOpenPanels()
            .stream()
            .filter(
                child -> child.getName()
                    .equals("steamModes"))
            .findFirst()
            .orElse(null);
        if (opening) {
            if (popup == null || popup.isOpening()) return false;
            var grid = WidgetTree.findFirstWithName(popup, "steamModeGrid", ScrollWidget.class);
            int firstRow = grid.getScrollY() / 24;
            if (selected == 0 && !scrolledPopup) {
                var bronze = GTGuiThemes.TIERED_VARIANTS.get(TieredVariant.BRONZE)
                    .getId();
                require(
                    bronze.equals(
                        panel.getTheme()
                            .getId())
                        && GTGuiThemes.STANDARD.getId()
                            .equals(
                                popup.getTheme()
                                    .getId()),
                    "bronze GT steam controller and standard GT selector");
                var gauge = WidgetTree.findFirstWithName(panel, "steamGauge", SteamGaugeWidget.class);
                var sync = panel.getScreen()
                    .getSyncManager()
                    .getPanelSyncManager(panel.getName());
                require(
                    gauge.areAncestorsEnabled() && !gauge.getArea()
                        .isEmpty()
                        && sync.findSyncHandler("maxSteam", IntSyncValue.class)
                            .getIntValue() == CAPACITY,
                    "native steam gauge connected to the 64,000 L hatch");
                require(
                    grid.getArea()
                        .h() == 94 && grid.getScrollY() % 24 == 0
                        && grid.getScrollArea()
                            .getScrollY()
                            .isScrollBarActive(grid.getScrollArea()),
                    "four rows and a scrollbar");
                require(firstRow <= mode / 2 && firstRow + 4 > mode / 2, "current mode in view on open");
                for (int i = 0; i < MODES; i++) checkIcon(popup, "steamIcon_" + i, i);
                require(
                    popup.onMouseScroll(UpOrDown.UP, 1) && grid.getScrollY() == 24 * (firstRow - 1),
                    "scroll up one row in the open selector");
                scrolledPopup = true;
                frames = 0;
                return false;
            }
            require(
                mode == (selected == 0 ? WASHER : selected - 1) && mode == confirmedMode,
                "browsing keeps the active mode " + mode);
            var active = WidgetTree.findFirstWithName(popup, "steamMode_" + mode, ButtonWidget.class);
            var normal = WidgetTree.findFirstWithName(popup, "steamMode_" + selected, ButtonWidget.class);
            require(
                ((DynamicDrawable) active.getBackground()).getSupplier()
                    .get() instanceof DrawableStack pressed
                    && pressed.getDrawables()[0] == GuiTextures.MC_BUTTON_PRESSED
                    && ((DynamicDrawable) active.getHoverBackground()).getSupplier()
                        .get() instanceof DrawableStack hover
                    && hover.getDrawables()[0] == GuiTextures.MC_BUTTON_HOVERED_PRESSED
                    && ((DynamicDrawable) normal.getBackground()).getSupplier()
                        .get() == GuiTextures.MC_BUTTON
                    && ((DynamicDrawable) normal.getHoverBackground()).getSupplier()
                        .get() == GuiTextures.MC_BUTTON_HOVERED,
                "only active mode " + mode + " stays pressed including on hover");
            if (selected / 2 < firstRow || selected / 2 >= firstRow + 4) {
                var direction = selected / 2 < firstRow ? UpOrDown.UP : UpOrDown.DOWN;
                require(
                    popup.onMouseScroll(direction, 1) && grid.getScrollY() == 24 * (firstRow - direction.modifier),
                    "scroll " + direction + " to see choice " + selected);
                frames = 0;
                return false;
            }
            if (selected == 1) capture(mc, "modes");
            if (selected == MODES - 1) capture(mc, "modes-bottom");
            var entry = WidgetTree.findFirstWithName(popup, "steamMode_" + selected, ButtonWidget.class);
            require(
                entry.areAncestorsEnabled() && !entry.getArea()
                    .isEmpty(),
                "visible choice " + selected);
            entry.onMousePressed(0);
            selected++;
            opening = false;
            frames = 0;
            return false;
        }
        // Wait for the popup to close and the server to confirm the selected map and both input filters.
        int expected = switch (wheelStep) {
            case 0 -> selected == 0 ? WASHER : selected - 1;
            case 1 -> 0;
            case 2 -> MODES - 1;
            case 3 -> MODES - 2;
            default -> FURNACE;
        };
        if (popup != null || mode != expected || confirmedMode != expected) return false;
        checkIcon(panel, "steamModeIcon", mode);
        var button = WidgetTree.findFirstWithName(panel, "steamMode", ButtonWidget.class);
        if (selected < MODES) {
            if (selected == 0) capture(mc, "washer");
            button.onMousePressed(0);
            opening = true;
        } else if (wheelStep < 4) {
            var direction = wheelStep == 0 ? UpOrDown.DOWN : UpOrDown.UP;
            require(button.onMouseScroll(direction, 1), "scroll " + direction + " from mode " + mode);
            wheelStep++;
        } else {
            return true;
        }
        frames = 0;
        return false;
    }

    private void checkIcon(ModularPanel panel, String name, int mode) {
        var expected = switch (mode) {
            case 0 -> MetaTileEntityIDs.IndustrialForgeHammer;
            case 1 -> MetaTileEntityIDs.INDUSTRIAL_COMPRESSOR_CONTROLLER;
            case 2 -> MetaTileEntityIDs.Industrial_AlloySmelter;
            case 3 -> MetaTileEntityIDs.MacerationStack;
            case 4 -> MetaTileEntityIDs.CircuitAssemblyLine;
            case 5 -> MetaTileEntityIDs.IndustrialMixer;
            case 6 -> MetaTileEntityIDs.IndustrialCentrifuge;
            case 7 -> MetaTileEntityIDs.LargeThermalRefinery;
            case 8 -> MetaTileEntityIDs.IndustrialChemicalBath;
            case 9 -> MetaTileEntityIDs.OreWashingPlant;
            case 10 -> MetaTileEntityIDs.MULTI_SMELTER_CONTROLLER;
            case 11 -> MetaTileEntityIDs.INDUSTRIAL_EXTRACTOR_CONTROLLER;
            case 12 -> MetaTileEntityIDs.LARGE_FLUID_EXTRACTOR;
            default -> throw new AssertionError("Unexpected mode " + mode);
        };
        var icon = WidgetTree.findFirstWithName(panel, name, ItemDisplayWidget.class);
        var stack = icon.getStackForRecipeViewer();
        require(
            icon.areAncestorsEnabled() && !icon.getArea()
                .isEmpty()
                && stack != null
                && stack.isItemEqual(new ItemStack(GregTechAPI.sBlockMachines, 1, expected.ID))
                && GregTechAPI.METATILEENTITIES[expected.ID] != null,
            name + " shows " + expected);
    }

    private void capture(Minecraft mc, String view) {
        String file = "steam-" + view + ".png";
        ScreenShotHelper.saveScreenshot(new File("."), file, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        require(Files.isRegularFile(Path.of("screenshots", file)), "captured " + file);
    }

    private synchronized void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        report.append("PASS ")
            .append(message)
            .append('\n');
        System.out.println("[steam-qa] " + message);
    }

    private synchronized void finish(Throwable failure) {
        if (done) return;
        try {
            var trace = new StringWriter();
            if (failure != null) failure.printStackTrace(new PrintWriter(trace));
            Files.writeString(Path.of("report.txt"), report + trace.toString());
            Files.writeString(Path.of("result.txt"), failure == null ? "PASS" : trace.toString());
            if (failure != null) failure.printStackTrace();
        } catch (Exception io) {
            throw new RuntimeException(io);
        }
        done = true;
    }
}
