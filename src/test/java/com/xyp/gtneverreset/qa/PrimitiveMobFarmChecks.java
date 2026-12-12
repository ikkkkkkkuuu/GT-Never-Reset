package com.xyp.gtneverreset.qa;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.entity.EntityList;
import net.minecraft.entity.EnumCreatureType;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.item.crafting.IRecipe;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.BiomeGenBase.SpawnListEntry;
import net.minecraftforge.common.util.ForgeDirection;

import com.cleanroommc.modularui.screen.GuiContainerWrapper;
import com.cleanroommc.modularui.value.sync.BooleanSyncValue;
import com.kuba6000.mobsinfo.api.MobDrop;
import com.kuba6000.mobsinfo.api.MobRecipe;
import com.xyp.gtneverreset.common.machine.hatch.MobFarmOutputBus;
import com.xyp.gtneverreset.common.machine.multiblock.PrimitiveMobFarmController;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import cpw.mods.fml.common.registry.GameRegistry;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.enums.Materials;
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.enums.VoidingMode;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchOutput;
import gregtech.common.items.IDMetaTool01;
import gregtech.common.items.MetaGeneratedTool01;

@Mod(modid = "primitivemobfarmqa", name = "Primitive Mob Farm QA", version = "1", dependencies = "after:gtneverreset")
public final class PrimitiveMobFarmChecks {

    private final StringBuilder report = new StringBuilder();
    private volatile Throwable failure;
    private volatile boolean finished, synced, captured, busOpen, showStructure, structureCaptured;
    private boolean launched, opened, sent;
    private int ticks, frames, serverTicks, scaleStage;
    private BaseMetaTileEntity tile, busTile;
    private PrimitiveMobFarmController farm;
    private MTEHatchOutput hatch;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void server(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished || failure != null || !GregTechAPI.sFullLoadFinished) return;
        var players = MinecraftServer.getServer()
            .getConfigurationManager().playerEntityList;
        if (players.isEmpty()) return;
        try {
            EntityPlayerMP player = (EntityPlayerMP) players.get(0);
            if (farm == null) {
                setup(player);
                return;
            }
            if (!opened && ++serverTicks > 40 && hatch.getFluidAmount() >= 120) showStructure = true;
            if (!opened && structureCaptured) {
                require(hatch.getFluidAmount() % 120 == 0, "real cycles deliver 120 L each");
                require(farm.onRightclick(tile, player), "controller opens");
                opened = true;
            }
            if (opened && !synced && farm.discardsEquipment()) {
                require(true, "client filter toggle reaches server");
                synced = true;
            }
            if (captured && !busOpen) {
                player.closeScreen();
                require(
                    ((MobFarmOutputBus) busTile.getMetaTileEntity()).onRightclick(busTile, player),
                    "collector opens");
                busOpen = true;
            }
        } catch (Throwable error) {
            failure = error;
        }
    }

    private void setup(EntityPlayerMP player) {
        World world = player.worldObj;
        for (var id : List.of(GTNRMachineID.PrimitiveMobFarm, GTNRMachineID.MobFarmOutputBus)) {
            require(
                CraftingManager.getInstance()
                    .getRecipeList()
                    .stream()
                    .anyMatch(r -> {
                        ItemStack out = ((IRecipe) r).getRecipeOutput();
                        return out != null && out.isItemEqual(GregTechAPI.METATILEENTITIES[id.id].getStackForm(1));
                    }),
                "crafting recipe " + id);
        }
        player.capabilities.allowFlying = player.capabilities.isFlying = true;
        player.sendPlayerAbilities();
        player.playerNetServerHandler.setPlayerLocation(3.5, 85, -4.5, 25, 29);
        tile = place(world, 0, GTNRMachineID.PrimitiveMobFarm.id);
        tile.setOwnerUuid(player.getUniqueID());
        tile.setFrontFacing(ForgeDirection.NORTH);
        farm = (PrimitiveMobFarmController) tile.getMetaTileEntity();
        farm.construct(new ItemStack(Items.stick), false);
        require(!farm.checkStructure(true, tile), "requires an item output");
        require(world.getBlock(0, 80, 2) == Blocks.dirt, "dirt floor");
        int roofBlocks = 0;
        for (int x = -2; x <= 2; x++) {
            for (int z = 0; z < 5; z++) {
                if (world.getBlock(x, 84, z) == Blocks.cobblestone) roofBlocks++;
            }
        }
        require(roofBlocks == 25, "solid 5x5 cobblestone roof");
        for (int id : new int[] { MetaTileEntityIDs.Hatch_Output_Bus_Steam.ID, ItemList.Hatch_Output_Bus_ULV.get(1)
            .getItemDamage(), GTNRMachineID.MobFarmOutputBus.id }) {
            world.setBlockToAir(1, 80, 0);
            busTile = place(world, 1, id);
            require(farm.checkStructure(true, tile), "forms with bus " + id + " and no fluid hatch");
            farm.addItemOutputs(new ItemStack[] { new ItemStack(Items.bone, 2) });
            require(
                Arrays.stream(
                    busTile.getMetaTileEntity()
                        .getRealInventory())
                    .anyMatch(s -> s != null && s.stackSize == 2),
                "bus receives items " + id);
        }
        hatch = (MTEHatchOutput) place(
            world,
            -1,
            ItemList.Hatch_Output_LV.get(1)
                .getItemDamage()).getMetaTileEntity();
        require(farm.checkStructure(true, tile), "accepts output hatch");
        world.setBlockToAir(0, 84, 2);
        require(!farm.checkStructure(true, tile), "a hole in the roof prevents formation");
        world.setBlock(0, 84, 2, Blocks.cobblestone);
        require(farm.checkStructure(true, tile), "replacing the roof block restores formation");
        world.setBlock(0, 81, 2, Blocks.stone);
        require(!farm.checkStructure(true, tile), "blocked interior fails");
        world.setBlockToAir(0, 81, 2);
        require(farm.checkStructure(true, tile), "reforms after repair");
        farm.setVoidingMode(VoidingMode.VOID_NONE);
        require(farm.getVoidingMode() == VoidingMode.VOID_ALL && !farm.supportsVoidProtection(), "locked voiding");
        require(
            farm.checkProcessing()
                .wasSuccessful() && farm.mMaxProgresstime == 100
                && farm.mEUt == 0,
            "real biome table, 100 ticks, zero EU");
        require(
            farm.mOutputFluids[0].amount == 120 && farm.mOutputFluids[0].getFluid()
                .getName()
                .equals("xpjuice"),
            "120 L liquid XP");
        ItemStack earth = GameRegistry.findItemStack("ExtraUtilities", "cursedearthside", 1);
        ItemStack weapon = new ItemStack(Items.iron_sword, 1, 42);
        weapon.addEnchantment(Enchantment.looting, 2);
        require(
            farm.isItemValidForSlot(0, weapon) && farm.isItemValidForSlot(1, earth)
                && !farm.isItemValidForSlot(0, earth)
                && !farm.isItemValidForSlot(1, weapon),
            "weapon and earth slot rules");
        require(!farm.isItemValidForSlot(1, new ItemStack(earth.getItem(), 1, 1)), "rejects alternate earth metadata");
        ItemStack knife = MetaGeneratedTool01.INSTANCE
            .getToolWithStats(IDMetaTool01.BUTCHERYKNIFE.ID, 1, Materials.Flint, Materials.Wood, null);
        require(farm.isItemValidForSlot(0, knife), "GT flint butchery knife accepted");
        farm.setInventorySlotContents(0, weapon);
        farm.setInventorySlotContents(1, earth);
        checkDrops(world);
        require(weapon.getItemDamage() == 42 && earth.stackSize == 1, "no weapon damage or earth consumption");
        var collector = (MobFarmOutputBus) busTile.getMetaTileEntity();
        require(collector.getSizeInventory() == 16, "16 collector slots");
        for (int i = 0; i < 16; i++) collector.setInventorySlotContents(i, new ItemStack(Items.bone, 64));
        require(
            farm.checkProcessing()
                .wasSuccessful() && farm.mMaxProgresstime == 20,
            "20 ticks even when full");
        farm.addItemOutputs(new ItemStack[] { new ItemStack(Items.apple) });
        require(collector.getStackInSlot(0).stackSize == 64, "overflow discarded without replacing items");
        for (int i = 1; i < 16; i++) collector.setInventorySlotContents(i, null);
        farm.setDiscardEquipment(false);
        tile.enableWorking();
    }

    private void checkDrops(World world) {
        var original = new HashMap<String, MobRecipe>();
        ItemStack enchanted = new ItemStack(Items.stick);
        enchanted.addEnchantment(Enchantment.sharpness, 1);
        var spawns = world.getBiomeGenForCoords(0, 0)
            .getSpawnableList(EnumCreatureType.monster);
        SpawnListEntry duplicate = null;
        try {
            for (var entry : spawns) {
                String name = EntityList.classToStringMapping.get(entry.entityClass);
                MobRecipe recipe = MobRecipe.getRecipeByEntityName(name);
                if (recipe == null || original.containsKey(name)) continue;
                original.put(name, recipe);
                if (duplicate == null) duplicate = new SpawnListEntry(entry.entityClass, 10000, 4, 8);
                var testRecipe = recipe.copy();
                testRecipe.mOutputs.clear();
                testRecipe.mOutputs.addAll(
                    List.of(
                        MobDrop.create(new ItemStack(Items.bone).setStackDisplayName(name))
                            .withLooting(),
                        MobDrop.create(Items.iron_sword),
                        MobDrop.create(Items.leather_helmet),
                        MobDrop.create(Items.bow),
                        MobDrop.create(Items.iron_pickaxe),
                        MobDrop.create(new ItemStack(Items.iron_sword, 1, 15)),
                        MobDrop.create(Items.enchanted_book),
                        MobDrop.create(enchanted)));
                MobRecipe.MobNameToRecipeMap.put(name, testRecipe);
            }
            require(original.size() > 1, "multiple distinct monsters in the controller biome");
            spawns.add(duplicate);
            require(
                farm.checkProcessing()
                    .wasSuccessful() && farm.mOutputItems.length == 8 * original.size(),
                "filter off retains all drops without counting the duplicate spawn");
            require(
                farm.mOutputFluids.length == 1 && farm.mOutputFluids[0].amount == 120,
                "all monster types share a single 120 L XP payout");
            farm.setDiscardEquipment(true);
            require(
                farm.checkProcessing()
                    .wasSuccessful() && farm.mOutputItems.length == original.size(),
                "filter removes all gear, armor, enchanted books and enchanted sticks from every monster");
            var missing = new HashSet<>(original.keySet());
            for (ItemStack drop : farm.mOutputItems) {
                require(
                    drop.getItem() == Items.bone && drop.stackSize == 2 && missing.remove(drop.getDisplayName()),
                    "Looting II doubles the single roll for " + drop.getDisplayName());
            }
            require(missing.isEmpty(), "one roll per distinct monster regardless of weight or group size");
            NBTTagCompound tag = new NBTTagCompound();
            farm.saveNBTData(tag);
            farm.setDiscardEquipment(false);
            farm.loadNBTData(tag);
            require(farm.discardsEquipment(), "filter survives NBT round trip");
        } finally {
            if (duplicate != null) spawns.remove(duplicate);
            MobRecipe.MobNameToRecipeMap.putAll(original);
        }
    }

    private static BaseMetaTileEntity place(World world, int x, int id) {
        world.setBlock(x, 80, 0, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, 80, 0);
        tile.setInitialValuesAsNBT(null, (short) id);
        tile.setFrontFacing(ForgeDirection.NORTH);
        return tile;
    }

    @SubscribeEvent
    public void client(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        Minecraft mc = Minecraft.getMinecraft();
        try {
            if (failure != null) throw new AssertionError("Server checks", failure);
            mc.gameSettings.pauseOnLostFocus = false;
            if (!launched && mc.theWorld == null && mc.currentScreen != null && ++ticks >= 40) {
                launched = true;
                mc.launchIntegratedServer(
                    "mob-farm-" + System.currentTimeMillis(),
                    "Mob Farm QA",
                    new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            }
            if (launched && ++ticks > 1600) throw new AssertionError("QA timeout");
        } catch (Throwable error) {
            finish(error);
        }
    }

    @SubscribeEvent
    public void render(TickEvent.RenderTickEvent event) {
        if (event.phase != TickEvent.Phase.END || finished) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (showStructure && !structureCaptured && mc.theWorld != null && mc.currentScreen == null) {
            mc.gameSettings.hideGUI = true;
            if (++frames >= 50) {
                screenshot(mc, "structure.png");
                mc.ingameGUI.getChatGUI()
                    .clearChatMessages();
                mc.gameSettings.hideGUI = false;
                structureCaptured = true;
                frames = 0;
            }
            return;
        }
        if (!(mc.currentScreen instanceof GuiContainerWrapper gui) || ++frames < 20) return;
        try {
            var handler = gui.getScreen()
                .getSyncManager()
                .findSyncHandlerNullable("discardEquipment", 0);
            if (handler instanceof BooleanSyncValue value) {
                if (!sent) {
                    screenshot(mc, "controller-keep.png");
                    value.setBoolValue(true);
                    sent = true;
                    frames = 0;
                } else if (synced && !captured) {
                    frames = 0;
                    switch (scaleStage++) {
                        case 0 -> {
                            screenshot(mc, "controller.png");
                            resize(mc, gui, 1, "zh_CN");
                        }
                        case 1 -> {
                            screenshot(mc, "controller-small.png");
                            resize(mc, gui, 3, "en_US");
                        }
                        default -> {
                            var panel = gui.getScreen()
                                .getMainPanel();
                            require(
                                panel.getArea().y >= 34
                                    && panel.getArea().y + panel.getArea().height <= panel.getParentArea().height - 20,
                                "title and inventory clear NEI at scale 3");
                            screenshot(mc, "controller-large.png");
                            resize(mc, gui, 2, "zh_CN");
                            captured = true;
                        }
                    }
                }
            } else if (busOpen) {
                screenshot(mc, "collector.png");
                finish(null);
            }
        } catch (Throwable error) {
            finish(error);
        }
    }

    private void resize(Minecraft mc, GuiContainerWrapper gui, int scale, String language) {
        var manager = mc.getLanguageManager();
        if (!language.equals(mc.gameSettings.language)) {
            mc.gameSettings.language = language;
            manager.setCurrentLanguage(
                manager.getLanguages()
                    .stream()
                    .filter(l -> language.equals(l.getLanguageCode()))
                    .findFirst()
                    .orElseThrow());
            manager.onResourceManagerReload(mc.getResourceManager());
            mc.fontRenderer.setUnicodeFlag(mc.func_152349_b());
        }
        mc.gameSettings.guiScale = scale;
        var resolution = new ScaledResolution(mc, mc.displayWidth, mc.displayHeight);
        require(resolution.getScaleFactor() == scale, language + " GUI scale " + scale);
        gui.setWorldAndResolution(mc, resolution.getScaledWidth(), resolution.getScaledHeight());
    }

    private static void screenshot(Minecraft mc, String file) {
        ScreenShotHelper.saveScreenshot(new File("."), file, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
    }

    private void require(boolean value, String message) {
        if (!value) throw new AssertionError(message);
        report.append("PASS ")
            .append(message)
            .append('\n');
        System.out.println("[mob-farm-qa] PASS " + message);
    }

    private void finish(Throwable error) {
        finished = true;
        if (error != null) error.printStackTrace();
        try {
            Files.writeString(Path.of("report.txt"), report);
            Files.writeString(Path.of("result.txt"), error == null ? "PASS" : "FAIL " + error);
        } catch (Exception failure) {
            failure.printStackTrace();
        }
        Thread exit = new Thread(() -> {
            try {
                Thread.sleep(3000);
            } catch (InterruptedException ignored) {
                Thread.currentThread()
                    .interrupt();
            }
            FMLCommonHandler.instance()
                .exitJava(error == null ? 0 : 1, true);
        }, "mob-farm-qa-exit");
        exit.setDaemon(true);
        exit.start();
        Minecraft.getMinecraft()
            .shutdown();
    }
}
