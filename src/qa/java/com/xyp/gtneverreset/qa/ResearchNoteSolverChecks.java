package com.xyp.gtneverreset.qa;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import appeng.container.ContainerNull;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.OrePrefixes;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEBasicMachine;
import gregtech.api.util.GTOreDictUnificator;
import thaumcraft.api.research.ResearchCategories;
import thaumcraft.api.research.ResearchItem;
import thaumcraft.common.config.ConfigBlocks;
import thaumcraft.common.config.ConfigItems;
import thaumcraft.common.lib.research.ResearchManager;

@Mod(
    modid = "gtnrresearchnotesolverqa",
    name = "Research Note Solver QA",
    version = "1",
    dependencies = "required-after:gtneverreset;required-after:Thaumcraft")
public final class ResearchNoteSolverChecks {

    private static final String[] RUNNING = { "solver-running-1.png", "solver-running.png", "solver-running-3.png" };

    private final StringBuilder report = new StringBuilder();
    private BaseMetaTileEntity tile;
    private MTEBasicMachine machine;
    private ItemStack easy, hard;
    private int stage, ticks, menuTicks, frames, startTick;
    private boolean launched;
    private int view;
    private volatile int requestedScale, preparedScale;
    private volatile String capture;
    private volatile Throwable failure;
    private volatile boolean done;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (Boolean.getBoolean("gtnr.research.note.solver.qa")) FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || done || failure != null || !GregTechAPI.sFullLoadFinished) return;
        var server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager().playerEntityList.isEmpty()) return;
        var player = (EntityPlayerMP) server.getConfigurationManager().playerEntityList.get(0);
        try {
            if (++ticks > 3000) throw new AssertionError("Timeout at stage " + stage + ", capture " + capture);
            if (ticks < 30) return;
            if (tile != null) tile.setStoredEU(machine.maxEUStore());
            switch (stage) {
                case 0 -> {
                    prepare(player);
                    stage++;
                }
                case 1 -> {
                    if (machine.mMaxProgresstime == 0) return;
                    verifyStart(easy);
                    startTick = ticks;
                    tile.setInventorySlotContents(machine.getInputSlot(), hard.copy());
                    stage++;
                }
                case 2 -> {
                    if (machine.mProgresstime == 220) capture = "solver-block.png";
                    if (machine.mProgresstime < 270 || capture != null || requestedScale != 0) return;
                    if (view == RUNNING.length) {
                        stage++;
                        return;
                    }
                    if (preparedScale != view + 1) {
                        if (view > 0) player.closeScreen();
                        requestedScale = view + 1;
                        return;
                    }
                    require(machine.onRightclick(tile, player), "GT machine GUI opened at scale " + preparedScale);
                    capture = RUNNING[view++];
                }
                case 3 -> {
                    if (tile.getStackInSlot(machine.getOutputSlot()) == null) return;
                    require(
                        ticks - startTick == duration(easy),
                        "first job finished in " + (ticks - startTick) + " ticks");
                    verifyOutput(easy);
                    player.closeScreen();
                    requestedScale = 2;
                    stage++;
                }
                case 4 -> {
                    if (requestedScale != 0) return;
                    require(machine.onRightclick(tile, player), "completed GUI reopened");
                    capture = "solver-complete.png";
                    stage++;
                }
                case 5 -> {
                    if (capture != null) return;
                    require(
                        machine.mMaxProgresstime == 0
                            && ItemStack.areItemStacksEqual(hard, tile.getStackInSlot(machine.getInputSlot())),
                        "occupied output leaves next note unconsumed");
                    player.closeScreen();
                    var solved = tile.decrStackSize(machine.getOutputSlot(), 1);
                    String key = ResearchManager.getData(solved).key;
                    String name = player.getCommandSenderName();
                    require(!ResearchManager.isResearchComplete(name, key), "machine did not unlock player research");
                    solved.getItem()
                        .onItemRightClick(solved, player.worldObj, player);
                    require(
                        solved.stackSize == 0 && ResearchManager.isResearchComplete(name, key),
                        "right-click learned " + key);
                    stage++;
                }
                case 6 -> {
                    if (machine.mProgresstime < 10) return;
                    verifyStart(hard);
                    int progress = machine.mProgresstime;
                    var saved = new NBTTagCompound();
                    tile.writeToNBT(saved);
                    tile.readFromNBT(saved);
                    machine = (MTEBasicMachine) tile.getMetaTileEntity();
                    require(
                        machine.mProgresstime == progress && machine.mMaxProgresstime == duration(hard)
                            && machine.mEUt == 120,
                        "running job restored from NBT");
                    // The first job runs in real time. Skip only the middle of the longer job.
                    machine.mProgresstime = machine.mMaxProgresstime - 5;
                    stage++;
                }
                case 7 -> {
                    if (tile.getStackInSlot(machine.getOutputSlot()) == null) return;
                    verifyOutput(hard);
                    var solved = tile.decrStackSize(machine.getOutputSlot(), 1);
                    reject(solved);
                    done = true;
                }
            }
        } catch (Throwable error) {
            failure = error;
        }
    }

    private void prepare(EntityPlayerMP player) {
        var world = player.worldObj;
        var grid = new InventoryCrafting(new ContainerNull(), 3, 3);
        var table = new ItemStack(ConfigBlocks.blockTable);
        var circuit = ItemList.Circuit_Integrated_Good.get(1);
        var cable = GTOreDictUnificator.get(OrePrefixes.cableGt01, Materials.Copper, 1L);
        ItemStack[] inputs = { table, new ItemStack(ConfigItems.itemThaumometer), table.copy(), circuit,
            ItemList.Hull_MV.get(1), circuit.copy(), cable, ItemList.Robot_Arm_MV.get(1), cable.copy() };
        for (int i = 0; i < inputs.length; i++) grid.setInventorySlotContents(i, inputs[i]);
        var solver = CraftingManager.getInstance()
            .findMatchingRecipe(grid, world);
        require(
            solver != null && solver.stackSize == 1 && solver.isItemEqual(GTNRItemList.ResearchNoteSolverMV.get(1)),
            "3 x 3 workbench crafts one MV solver");
        int x = (int) player.posX, y = 80, z = (int) player.posZ;
        world.setWorldTime(6000);
        for (int i = -3; i <= 3; i++) {
            for (int j = -3; j <= 3; j++) world.setBlock(x + i, y - 1, z + j, Blocks.stonebrick);
        }
        player.playerNetServerHandler.setPlayerLocation(x + 0.5, y, z - 1.5, 0, 25);
        world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3);
        tile = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        tile.setInitialValuesAsNBT(null, (short) solver.getItemDamage());
        tile.setOwnerUuid(player.getUniqueID());
        tile.setOwnerName(player.getCommandSenderName());
        tile.setFrontFacing(ForgeDirection.NORTH);
        machine = (MTEBasicMachine) tile.getMetaTileEntity();
        machine.setMainFacing(ForgeDirection.NORTH);
        require(
            machine.mInputSlotCount == 1 && machine.mOutputItems.length == 1 && machine.maxEUInput() == 128,
            "MV single input and output");
        var research = ResearchCategories.researchCategories.values()
            .stream()
            .flatMap(
                category -> category.research.values()
                    .stream())
            .filter(
                item -> !item.isSecondary() && !item.isVirtual()
                    && !item.isAutoUnlock()
                    && item.tags != null
                    && item.tags.size() >= 2
                    && item.getResearchPrimaryTag() != null
                    && !ResearchManager.isResearchComplete(player.getCommandSenderName(), item.key))
            .sorted(Comparator.comparingInt(ResearchItem::getComplexity))
            .toList();
        var first = research.stream()
            .filter(item -> ResearchManager.doesPlayerHaveRequisites(player.getCommandSenderName(), item.key))
            .findFirst()
            .orElseThrow();
        easy = createNote(player, first);
        hard = createNote(player, research.get(research.size() - 1));
        require(duration(easy) < duration(hard), "two distinct research difficulties");
        tile.setStoredEU(machine.maxEUStore());
        require(
            machine.allowPutStack(tile, machine.getInputSlot(), ForgeDirection.UP, easy)
                && !machine.allowPutStack(tile, machine.getInputSlot(), ForgeDirection.UP, new ItemStack(Items.paper)),
            "default automation accepts research notes and rejects paper");
        machine.mDisableFilter = false;
        require(
            machine.allowPutStack(tile, machine.getInputSlot(), ForgeDirection.UP, easy)
                && !machine.allowPutStack(tile, machine.getInputSlot(), ForgeDirection.UP, new ItemStack(Items.paper)),
            "GT input filter accepts research notes and rejects paper");
        reject(new ItemStack(Items.paper));
        reject(new ItemStack(ConfigItems.itemResearchNotes));
        var emptyGrid = easy.copy();
        emptyGrid.getTagCompound()
            .removeTag("hexgrid");
        reject(emptyGrid);
        var unknown = easy.copy();
        unknown.getTagCompound()
            .setString("key", "GTNR_INVALID_RESEARCH_KEY");
        reject(unknown);
        tile.setInventorySlotContents(machine.getInputSlot(), easy.copy());
        tile.enableWorking();
    }

    private static ItemStack createNote(EntityPlayerMP player, ResearchItem research) {
        var note = ResearchManager
            .createNote(new ItemStack(ConfigItems.itemResearchNotes), research.key, player.worldObj);
        note.getTagCompound()
            .setString("qaMarker", "retain-me");
        return note;
    }

    private void reject(ItemStack invalid) {
        int input = machine.getInputSlot();
        require(
            !machine.allowPutStack(tile, input, ForgeDirection.UP, invalid),
            "automation rejects invalid or finished input");
        tile.setInventorySlotContents(input, invalid.copy());
        machine.checkRecipe();
        require(
            machine.mMaxProgresstime == 0 && machine.mOutputItems[0] == null
                && ItemStack.areItemStacksEqual(invalid, tile.getStackInSlot(input)),
            "invalid or finished input left untouched");
        tile.setInventorySlotContents(input, null);
    }

    private static int duration(ItemStack note) {
        var research = ResearchCategories.getResearch(ResearchManager.getData(note).key);
        return 600 * Math.max(1, research.getComplexity());
    }

    private void verifyStart(ItemStack note) {
        require(
            machine.mMaxProgresstime == duration(note) && machine.mEUt == 120
                && tile.getStackInSlot(machine.getInputSlot()) == null,
            ResearchManager.getData(note).key + " started at "
                + machine.mEUt
                + " EU/t for "
                + machine.mMaxProgresstime
                + " ticks");
    }

    private void verifyOutput(ItemStack original) {
        var expected = original.copy();
        expected.setItemDamage(64);
        expected.getTagCompound()
            .setBoolean("complete", true);
        var output = tile.getStackInSlot(machine.getOutputSlot());
        require(
            ItemStack.areItemStacksEqual(expected, output) && ResearchManager.getData(output)
                .isComplete(),
            "complete meta 64 note preserves original NBT for " + ResearchManager.getData(original).key);
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getMinecraft();
        if (!launched && mc.theWorld == null && mc.currentScreen != null && ++menuTicks > 60) {
            launched = true;
            mc.launchIntegratedServer(
                "solver-" + System.currentTimeMillis(),
                "Research Note Solver QA",
                new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
        }
        if (requestedScale > 0 && mc.currentScreen == null && failure == null) {
            try {
                prepareScale(mc, requestedScale);
                requestedScale = 0;
            } catch (Throwable error) {
                failure = error;
            }
        }
        if (!done && failure == null) return;
        if (failure != null) {
            failure.printStackTrace();
            report.append(failure)
                .append('\n');
        }
        Files.writeString(Path.of("report.txt"), report);
        Files.writeString(Path.of("result.txt"), failure == null ? "PASS\n" : "FAIL\n");
        mc.shutdown();
    }

    private void prepareScale(Minecraft mc, int scale) {
        mc.gameSettings.guiScale = scale;
        var languages = mc.getLanguageManager();
        // Unicode locales may round scale 3 down to 2. Verify the true third scale in English in that case.
        String code = "zh_CN";
        if (scale == 3 && new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor() != scale) {
            report.append("Chinese scale 3 rounded down. Testing English at full scale 3.\n");
            code = "en_US";
        }
        if (!languages.getCurrentLanguage()
            .getLanguageCode()
            .equals(code)) {
            String target = code;
            var locale = languages.getLanguages()
                .stream()
                .filter(
                    language -> language.getLanguageCode()
                        .equals(target))
                .findFirst()
                .orElseThrow();
            languages.setCurrentLanguage(locale);
            mc.gameSettings.language = code;
            mc.gameSettings.forceUnicodeFont = false;
            mc.refreshResources();
            mc.fontRenderer.setUnicodeFlag(languages.isCurrentLocaleUnicode());
            mc.fontRenderer.setBidiFlag(languages.isCurrentLanguageBidirectional());
        }
        preparedScale = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight).getScaleFactor();
        require(preparedScale == scale, code + " scale " + preparedScale + " of " + scale);
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        var mc = Minecraft.getMinecraft();
        if (event.phase != TickEvent.Phase.END || capture == null) return;
        if (capture.equals("solver-block.png") ? mc.currentScreen != null : !(mc.currentScreen instanceof GuiContainer))
            return;
        if (++frames < 20) return;
        try {
            ScreenShotHelper
                .saveScreenshot(new File("."), capture, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
            if (!Files.isRegularFile(Path.of("screenshots", capture))) throw new AssertionError("Missing " + capture);
            frames = 0;
            capture = null;
        } catch (Throwable error) {
            failure = error;
        }
    }

    private void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        report.append(message)
            .append('\n');
    }
}
