package com.xyp.gtneverreset.qa;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.entity.item.EntityItem;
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
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.ScreenShotHelper;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.cleanroommc.modularui.api.UpOrDown;
import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.screen.GuiContainerWrapper;
import com.cleanroommc.modularui.screen.ModularPanel;
import com.cleanroommc.modularui.screen.viewport.LocatedWidget;
import com.cleanroommc.modularui.value.sync.GenericListSyncHandler;
import com.cleanroommc.modularui.value.sync.IntSyncValue;
import com.cleanroommc.modularui.widgets.slot.ItemSlot;
import com.gtnewhorizon.cropsnh.api.CropsNHCrops;
import com.gtnewhorizon.cropsnh.api.CropsNHItemList;
import com.gtnewhorizon.cropsnh.api.CropsNHStructureChannels;
import com.gtnewhorizon.cropsnh.api.ICropCard;
import com.gtnewhorizon.cropsnh.farming.SeedStats;
import com.gtnewhorizon.cropsnh.farming.registries.CropRegistry;
import com.gtnewhorizon.cropsnh.init.CropsNHFluids;
import com.gtnewhorizon.cropsnh.reference.Names;
import com.gtnewhorizon.cropsnh.tileentity.multi.MTEIndustrialFarm;
import com.gtnewhorizon.cropsnh.utility.CropsNHUtils;
import com.gtnewhorizon.cropsnh.utility.IFDropTable;
import com.gtnewhorizon.structurelib.alignment.constructable.ChannelDataAccessor;
import com.xyp.gtneverreset.common.machine.multiblock.MixedIndustrialFarmController;
import com.xyp.gtneverreset.common.machine.multiblock.crop.MixedFarmInventory.Entry;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import bartworks.common.loaders.ItemRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Loader;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.enums.ItemList;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEHatchEnergy;
import gregtech.api.recipe.check.CheckRecipeResultRegistry;
import gregtech.api.util.GTUtility;
import gregtech.common.modularui2.widget.SlotLikeButtonWidget;

@Mod(
    modid = "gtnrmixedfarmqa",
    name = "Mixed Industrial Farm QA",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class MixedIndustrialFarmChecks {

    private static final int Y = 80;
    private static final int COLUMNS = 12;
    private static final int VISIBLE = 3 * COLUMNS;
    private static final int PLANTED = VISIBLE + 1;
    private final StringBuilder report = new StringBuilder();
    private volatile boolean ready, captured, done;
    private int serverTicks, clientTicks, frames, uiStep;
    private boolean launched;
    private Object cofhListener;
    private MixedIndustrialFarmController ev, mv;
    private BaseMetaTileEntity energy;
    private ItemStack[] seeds, expected;
    private List<ItemStack> initialSeeds;
    private boolean returning;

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
            if (++serverTicks > 1000) throw new AssertionError(
                "timeout at UI step " + uiStep + ", EV progress " + ev.mProgresstime + "/" + ev.mMaxProgresstime);
            if (serverTicks == 1) {
                player.capabilities.allowFlying = player.capabilities.isFlying = true;
                player.sendPlayerAbilities();
                player.playerNetServerHandler.setPlayerLocation(.5, Y, -3.5, 0, 0);
                checkCrafting(player.worldObj);
                ev = build(player, 8, 3);
                mv = build(player, 0, 1);
            }
            energy.setStoredEU(((MTEHatchEnergy) energy.getMetaTileEntity()).maxEUStore());
            if (serverTicks < 100) return;
            if (serverTicks == 100) {
                MixedFarmInventoryChecks.run(ev);
                require(true, "inventory and sub-soil checks");
                checkProduction();
                openFarm(player);
                return;
            }
            ItemStack[] bus = ev.mOutputBusses.get(0).mInventory;
            if (!returning && count(bus) > 0) {
                require(sameContents(expected, bus), "one EV harvest equals three full crops");
                Arrays.fill(bus, null);
                ev.setMachineMode(MTEIndustrialFarm.MODE_OUTPUT);
                ev.getBaseMetaTileEntity()
                    .enableWorking();
                returning = true;
            }
            if (returning && ev.getFarmInventory()
                .entries()
                .isEmpty() && count(bus) >= 31 && captured) {
                require(sameContents(seeds, bus), "returned exactly 1, 23 and 7 real seeds");
                var planted = mv.getFarmInventory()
                    .entries();
                var paired = planted.get(0);
                require(
                    paired.seed().stackSize == 13 && paired.subSoil().stackSize == 13 && mv.getSubSoilStack() == null,
                    "manual planting paired two more ferroferns and returned unused sub-soil");
                require(
                    planted.size() == PLANTED + 1 && ItemStack.areItemStacksEqual(
                        planted.get(PLANTED)
                            .seed(),
                        seed(CropsNHCrops.Pumpkin, 4)),
                    "server stored four extra pumpkin seeds as one new crop");
                for (int i = 1; i < PLANTED; i++) {
                    if (!ItemStack.areItemStacksEqual(
                        planted.get(i)
                            .seed(),
                        initialSeeds.get(i))) throw new AssertionError("server crop changed at " + i);
                }
                checkDrops(player.worldObj);
                finish(null);
            }
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private void checkDrops(World world) {
        var fern = seed(CropsNHCrops.Ferrofern, 66);
        var soil = new ItemStack(Blocks.iron_block, 66);
        var inventory = ev.getFarmInventory();
        require(
            inventory.insert(ev, List.of(fern.copy(), soil.copy(), seeds[0].copy()))
                .wasSuccessful(),
            "stored two crops before breaking");
        require(world.setBlockToAir(8, Y, 0), "removed EV controller");
        var drops = new ArrayList<ItemStack>();
        for (Object entity : world
            .getEntitiesWithinAABB(EntityItem.class, AxisAlignedBB.getBoundingBox(8, Y, 0, 9, Y + 1, 1))) {
            var stack = ((EntityItem) entity).getEntityItem();
            if (stack.stackSize > stack.getMaxStackSize()) throw new AssertionError("oversized drop");
            drops.add(stack);
        }
        require(
            inventory.entries()
                .isEmpty() && sameContents(new ItemStack[] { fern, soil, seeds[0] }, drops.toArray(new ItemStack[0])),
            "breaking returned exact seed and sub-soil quantities");
    }

    private void checkTooltip() {
        var mixed = GTNRItemList.MixedIndustrialFarm.get(1);
        var prototype = (MixedIndustrialFarmController) GregTechAPI.METATILEENTITIES[mixed.getItemDamage()];
        var tooltip = prototype.createTooltip();
        var info = String.join(" ", tooltip.getInformation());
        var structure = String.join(" ", tooltip.getStructureInformation());
        report.append(info)
            .append('\n')
            .append(structure)
            .append('\n');
        require(
            !info.isEmpty() && !info.contains("gtnr.") && tooltip.getStructureInformation().length > 2,
            "controller tooltip contains both operation and structure pages");
    }

    private void checkCrafting(World world) {
        var original = CropsNHItemList.IndustrialFarmController.get(1);
        var mixed = GTNRItemList.MixedIndustrialFarm.get(1);
        require(
            !original.isItemEqual(mixed) && !original.getDisplayName()
                .equals(mixed.getDisplayName()),
            "distinct controllers and names");
        require(
            GregTechAPI.METATILEENTITIES[original.getItemDamage()].getClass() == MTEIndustrialFarm.class,
            "CropsNH controller unmodified " + original.getDisplayName() + ", mixed " + mixed.getDisplayName());
        var grid = new InventoryCrafting(new Container() {

            @Override
            public boolean canInteractWith(EntityPlayer player) {
                return true;
            }
        }, 3, 3);
        grid.setInventorySlotContents(8, original);
        var recipes = CraftingManager.getInstance();
        require(ItemStack.areItemStacksEqual(recipes.findMatchingRecipe(grid, world), mixed), "original to mixed");
        grid.setInventorySlotContents(8, null);
        grid.setInventorySlotContents(3, mixed);
        require(ItemStack.areItemStacksEqual(recipes.findMatchingRecipe(grid, world), original), "mixed to original");
    }

    private MixedIndustrialFarmController build(EntityPlayerMP player, int x, int slices) {
        World world = player.worldObj;
        var tile = place(world, x, Y, GTNRItemList.MixedIndustrialFarm.get(1));
        tile.setOwnerName(player.getCommandSenderName());
        tile.setOwnerUuid(player.getUniqueID());
        tile.disableWorking();
        var machine = (MixedIndustrialFarmController) tile.getMetaTileEntity();
        machine.fixAllIssues();
        var trigger = new ItemStack(Items.stick, slices);
        ChannelDataAccessor.setChannelData(trigger, CropsNHStructureChannels.IFTier.get(), slices);
        machine.construct(trigger, false);
        for (int z = 1; z <= slices; z++) {
            for (int dir : new int[] { -1, 1 }) {
                world.setBlock(x + 2 * dir, Y + 1, z, ItemRegistry.bw_realglas, 1, 3);
                world.setBlock(x + dir, Y + 2, z, ItemRegistry.bw_realglas, 1, 3);
            }
        }
        var power = place(world, x, Y + 2, (slices == 1 ? ItemList.Hatch_Energy_MV : ItemList.Hatch_Energy_EV).get(1));
        if (slices == 3) energy = power;
        place(world, x - 1, Y + 1, ItemList.Hatch_Input_EV.get(1));
        place(world, x + 1, Y + 1, ItemList.Hatch_Input_EV.get(1));
        place(world, x, Y + 1, ItemList.Hatch_Maintenance.get(1));
        place(world, x - 1, Y, ItemList.Hatch_Input_Bus_EV.get(1));
        place(world, x + 1, Y, ItemList.Hatch_Output_Bus_UV.get(1));
        boolean formed = machine.checkStructure(true, tile);
        require(
            formed && machine.seedCapacity == (slices == 1 ? 225 : 529),
            "formed " + slices
                + " slices, glass "
                + machine.glassTier
                + ", bed "
                + machine.upgradeTier
                + ", capacity "
                + machine.seedCapacity);
        return machine;
    }

    private static BaseMetaTileEntity place(World world, int x, int y, ItemStack machine) {
        world.setBlock(x, y, 0, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, y, 0);
        tile.setInitialValuesAsNBT(null, (short) machine.getItemDamage());
        tile.setFrontFacing(ForgeDirection.NORTH);
        return tile;
    }

    private void checkProduction() {
        seeds = new ItemStack[] { seed(CropsNHCrops.SugarCane, 1), seed(CropsNHCrops.BonsaiSpruce, 23),
            seed(CropsNHCrops.OilBerry, 7) };
        var input = ev.mInputBusses.get(0).mInventory;
        for (int i = 0; i < seeds.length; i++) input[i] = seeds[i].copy();
        ev.setMachineMode(MTEIndustrialFarm.MODE_INPUT);
        require(
            ev.checkProcessing()
                .wasSuccessful()
                && ev.getFarmInventory()
                    .entries()
                    .size() == 3,
            "three crops in one input pass");
        var conflict = seeds[0].copy();
        conflict.getTagCompound()
            .setByte(Names.NBT.growth, (byte) 7);
        input[0] = conflict;
        require(
            !ev.checkProcessing()
                .wasSuccessful() && conflict.stackSize == 1,
            "same species with different growth left in bus");
        input[0] = null;
        var tag = new NBTTagCompound();
        ev.saveNBTData(tag);
        ev.getFarmInventory()
            .clear();
        ev.loadNBTData(tag);
        require(
            sameContents(
                seeds,
                ev.getFarmInventory()
                    .entries()
                    .stream()
                    .map(e -> e.seed())
                    .toArray(ItemStack[]::new)),
            "controller NBT restored real counts");
        ev.setMachineMode(MTEIndustrialFarm.MODE_FARM);
        var water = new FluidStack(FluidRegistry.WATER, 206);
        var fertilizer = new FluidStack(CropsNHFluids.fertilizer, 207);
        ev.mInputHatches.get(0).mFluid = water;
        ev.mInputHatches.get(1).mFluid = fertilizer;
        require(
            !ev.checkProcessing()
                .wasSuccessful() && water.amount == 206 && fertilizer.amount == 207,
            "insufficient water preserves all fluids");
        water.amount = 207;
        var bus = ev.mOutputBusses.get(0).mInventory;
        Arrays.setAll(bus, i -> new ItemStack(Items.diamond, 64));
        require(
            ev.checkProcessing() == CheckRecipeResultRegistry.ITEM_OUTPUT_FULL && water.amount == 207
                && fertilizer.amount == 207,
            "full output bus preserves water and fertilizer");
        Arrays.fill(bus, null);
        require(
            ev.checkProcessing()
                .wasSuccessful() && water.amount == 0
                && fertilizer.amount == 0
                && ev.lEUt == -1920
                && ev.mMaxProgresstime == 100,
            "one 100-tick cycle costs 1920 EU/t, 207 L water and 207 L fertilizer");
        var drops = new IFDropTable();
        for (var stack : seeds) ev.getDropsPerCycle(CropsNHUtils.getSeedData(stack, false, true))
            .addTo(drops, 529);
        expected = drops.getDrops(false);
        require(
            expected.length >= 3 && sameContents(expected, ev.mOutputItems),
            "confirmed actual full-load items for all three crops");
        ev.getBaseMetaTileEntity()
            .enableWorking();
    }

    private void openFarm(EntityPlayerMP player) {
        List<ICropCard> crops = List.of(
            CropsNHCrops.SugarCane,
            CropsNHCrops.BonsaiSpruce,
            CropsNHCrops.OilBerry,
            CropsNHCrops.BonsaiBirch,
            CropsNHCrops.BonsaiJungle,
            CropsNHCrops.Carrot,
            CropsNHCrops.BonsaiOak,
            CropsNHCrops.Potato,
            CropsNHCrops.Melon,
            CropsNHCrops.Wheat,
            CropsNHCrops.Ferrofern);
        var input = mv.mInputBusses.get(0).mInventory;
        for (int i = 0; i < crops.size(); i++) input[i] = seed(crops.get(i), i + 1);
        input[crops.size()] = new ItemStack(Blocks.iron_block, 11);
        mv.setMachineMode(MTEIndustrialFarm.MODE_INPUT);
        require(
            mv.checkProcessing()
                .wasSuccessful()
                && mv.getFarmInventory()
                    .entries()
                    .size() == crops.size(),
            "MV accepts 11 distinct species");
        // One crop beyond the viewport lets us check the scroll limit when that crop is removed.
        var farm = mv.getFarmInventory();
        for (var crop : CropRegistry.instance.getAllInRegistrationOrder()) {
            if (farm.entries()
                .size() == PLANTED) break;
            if (crop == CropsNHCrops.Pumpkin || crops.contains(crop)
                || crop.getDropTable()
                    .isEmpty())
                continue;
            var candidate = crop.getSeedItem(SeedStats.DEFAULT_ANALYZED);
            if (candidate != null && farm.canInsert(mv, candidate)) farm.insertManual(mv, candidate, false);
        }
        initialSeeds = farm.entries()
            .stream()
            .map(
                entry -> entry.seed()
                    .copy())
            .toList();
        require(initialSeeds.size() == PLANTED, "MV accepted 37 distinct crops including one beyond the viewport");
        player.inventory.mainInventory[9] = seed(CropsNHCrops.Pumpkin, 4);
        player.inventory.mainInventory[10] = new ItemStack(Blocks.iron_block, 3);
        player.inventory.mainInventory[11] = seed(CropsNHCrops.Ferrofern, 2);
        require(mv.onRightclick(mv.getBaseMetaTileEntity(), player), "opened live MV GUI");
        ready = true;
    }

    private static ItemStack seed(ICropCard crop, int count) {
        var stack = crop.getSeedItem(SeedStats.DEFAULT_ANALYZED);
        stack.stackSize = count;
        return stack;
    }

    private static int count(ItemStack[] stacks) {
        return Arrays.stream(stacks)
            .filter(s -> s != null)
            .mapToInt(s -> s.stackSize)
            .sum();
    }

    private static boolean sameContents(ItemStack[] reference, ItemStack[] actual) {
        if (actual == null || count(reference) != count(actual)) return false;
        for (var target : reference) {
            if (Arrays.stream(actual)
                .filter(s -> s != null && GTUtility.areStacksEqual(s, target, false))
                .mapToInt(s -> s.stackSize)
                .sum() != target.stackSize) return false;
        }
        return true;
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
            if (++clientTicks > 3000) throw new AssertionError("client timeout at UI step " + uiStep);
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
                    "mixed-farm-" + System.currentTimeMillis(),
                    "Mixed farm QA",
                    new WorldSettings(42, WorldSettings.GameType.CREATIVE, false, false, WorldType.FLAT));
            }
            if (ready && !captured) mc.ingameGUI.getChatGUI()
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
        if (done || !ready || captured || event.phase != TickEvent.Phase.END) return;
        var mc = Minecraft.getMinecraft();
        if (!(mc.currentScreen instanceof GuiContainerWrapper gui) || ++frames < 40) return;
        try {
            var screen = gui.getScreen();
            var panel = screen.getMainPanel();
            var sync = screen.getSyncManager()
                .getPanelSyncManager(panel.getName());
            int count = sync.findSyncHandler("farmCount", IntSyncValue.class)
                .getIntValue();
            var rows = sync.findSyncHandler("farmRows", GenericListSyncHandler.class)
                .getValue();
            int first = sync.findSyncHandler("farmFirstRow", IntSyncValue.class)
                .getIntValue();
            switch (uiStep) {
                case 0 -> {
                    require(
                        count == PLANTED && sync.findSyncHandler("farmCapacity", IntSyncValue.class)
                            .getIntValue() == 225,
                        "MV client received 37 species and 225 capacity");
                    visible(panel, "farm_subsoil");
                    capture(mc, "main");
                    clickSlot(mc, panel, 9, 0);
                    clickSlot(mc, panel, 8, 0);
                    press(panel, "farm_tab_1");
                }
                case 1 -> {
                    require(
                        ItemStack
                            .areItemStacksEqual(mc.thePlayer.inventory.mainInventory[8], seed(CropsNHCrops.Pumpkin, 4)),
                        "controller page moved seeds from inventory to hotbar");
                    clickSlot(mc, panel, 8, 0);
                    clickSlot(mc, panel, 9, 0);
                    checkSeedRows(panel, rows, 0);
                    capture(mc, "1");
                    wheel(panel, "farm_scroll", UpOrDown.UP);
                }
                case 2 -> {
                    require(
                        first == 0 && ItemStack
                            .areItemStacksEqual(mc.thePlayer.inventory.mainInventory[9], seed(CropsNHCrops.Pumpkin, 4)),
                        "top edge clamped and seed page moved seeds from hotbar to inventory");
                    wheel(panel, "farm_seed_0", UpOrDown.DOWN);
                }
                case 3 -> {
                    require(first == 1, "wheel over a seed advanced exactly one group");
                    checkSeedRows(panel, rows, COLUMNS);
                    capture(mc, "2");
                    wheel(panel, "farm_scroll", UpOrDown.DOWN);
                }
                case 4 -> {
                    require(first == 1, "bottom edge clamped");
                    wheel(panel, "farm_soil_0", UpOrDown.UP);
                }
                case 5 -> {
                    require(first == 0, "wheel over sub-soil returned to the first group");
                    wheel(panel, "farm_scroll", UpOrDown.DOWN);
                }
                case 6 -> {
                    require(first == 1, "scrolled to the final crop");
                    press(panel, "farm_seed_" + (PLANTED - COLUMNS - 1));
                }
                case 7 -> {
                    if (count != VISIBLE || sync.getCursorItem() == null) return;
                    require(
                        first == 0 && rows.size() == VISIBLE
                            && ItemStack.areItemStacksEqual(sync.getCursorItem(), initialSeeds.get(VISIBLE)),
                        "taking the last crop reset the viewport without selecting a different stack");
                    checkSeedRows(panel, rows, 0);
                    press(panel, "farm_seed_0");
                }
                case 8 -> {
                    if (count != PLANTED || sync.getCursorItem() != null) return;
                    wheel(panel, "farm_seed_0", UpOrDown.DOWN);
                }
                case 9 -> {
                    require(first == 1, "replanting restored the final scroll group");
                    clickSlot(mc, panel, 9, 1);
                }
                case 10 -> {
                    if (count != PLANTED + 1 || rows.size() != PLANTED + 1 - COLUMNS) return;
                    int last = rows.size() - 1;
                    require(
                        mc.thePlayer.inventory.mainInventory[9] == null && ItemStack
                            .areItemStacksEqual(((Entry) rows.get(last)).seed(), seed(CropsNHCrops.Pumpkin, 4)),
                        "seed page shift-click planted the extra pumpkin seeds");
                    press(panel, "farm_seed_" + last);
                }
                case 11 -> {
                    if (count != PLANTED || sync.getCursorItem() == null) return;
                    require(
                        ItemStack.areItemStacksEqual(sync.getCursorItem(), seed(CropsNHCrops.Pumpkin, 4)),
                        "took the planted seeds back");
                    press(panel, "farm_tab_0");
                }
                case 12 -> press(panel, "farm_insert");
                case 13 -> {
                    if (sync.getCursorItem() != null || count != PLANTED + 1) return;
                    require(true, "controller slot restored all 38 species");
                    clickSlot(mc, panel, 10, 0);
                    clickSoil(mc, panel);
                }
                case 14 -> {
                    if (sync.getCursorItem() != null || mc.thePlayer.inventory.mainInventory[10] != null) return;
                    var soil = ((ItemSlot) visible(panel, "farm_subsoil")).getSlot()
                        .getStack();
                    require(soil != null && soil.stackSize == 3, "manual sub-soil slot received three blocks");
                    clickSlot(mc, panel, 11, 1);
                }
                case 15 -> {
                    if (mc.thePlayer.inventory.mainInventory[11] != null) return;
                    var soil = ((ItemSlot) visible(panel, "farm_subsoil")).getSlot()
                        .getStack();
                    require(soil != null && soil.stackSize == 1, "two planted seeds used two blocks");
                    clickSoil(mc, panel);
                    clickSlot(mc, panel, 10, 0);
                }
                case 16 -> {
                    if (sync.getCursorItem() != null) return;
                    require(
                        ItemStack.areItemStacksEqual(
                            mc.thePlayer.inventory.mainInventory[10],
                            new ItemStack(Blocks.iron_block)),
                        "unused sub-soil returned to player inventory");
                    checkTooltip();
                    captured = true;
                }
            }
            uiStep++;
            frames = 0;
        } catch (Throwable failure) {
            finish(failure);
        }
    }

    private void capture(Minecraft mc, String view) {
        String file = "mixed-farm-" + view + ".png";
        ScreenShotHelper.saveScreenshot(new File("."), file, mc.displayWidth, mc.displayHeight, mc.getFramebuffer());
        require(Files.isRegularFile(Path.of("screenshots", file)), "captured " + file);
    }

    private static void wheel(ModularPanel panel, String target, UpOrDown direction) {
        var hovering = panel.getHovering();
        hovering.clear();
        hovering.add(LocatedWidget.of(visible(panel, target)));
        panel.onMouseScroll(direction, 1);
        hovering.clear();
    }

    private void checkSeedRows(IWidget panel, List<?> rows, int offset) {
        int expectedSize = Math.min(VISIBLE, PLANTED - offset);
        require(rows.size() == expectedSize, "synchronized " + expectedSize + " crops");
        for (int i = 0; i < VISIBLE; i++) {
            var entry = i < rows.size() ? (Entry) rows.get(i) : null;
            if (entry != null && !ItemStack.areItemStacksEqual(entry.seed(), initialSeeds.get(offset + i)))
                throw new AssertionError("wrong crop at scrolled slot " + i);
            var seed = (SlotLikeButtonWidget) visible(panel, "farm_seed_" + i);
            var soil = (SlotLikeButtonWidget) visible(panel, "farm_soil_" + i);
            if (seed.getArea().x != soil.getArea().x || seed.getArea().y >= soil.getArea().y)
                throw new AssertionError("sub-soil not below seed " + i);
            if (!ItemStack.areItemStacksEqual(seed.getStackForRecipeViewer(), entry == null ? null : entry.seed())
                || !ItemStack
                    .areItemStacksEqual(soil.getStackForRecipeViewer(), entry == null ? null : entry.subSoil()))
                throw new AssertionError("mismatched seed or sub-soil at row " + i);
        }
        require(true, "36 visible seed and sub-soil pairs, including empty slots");
    }

    private static void clickSoil(Minecraft mc, IWidget panel) {
        var slot = ((ItemSlot) visible(panel, "farm_subsoil")).getSlot();
        mc.playerController.windowClick(mc.thePlayer.openContainer.windowId, slot.slotNumber, 0, 0, mc.thePlayer);
    }

    private static void clickSlot(Minecraft mc, IWidget panel, int index, int mode) {
        var slot = ((ItemSlot) visible(panel, "slot_" + index)).getSlot();
        mc.playerController.windowClick(mc.thePlayer.openContainer.windowId, slot.slotNumber, 0, mode, mc.thePlayer);
    }

    private static void press(IWidget root, String name) {
        ((Interactable) visible(root, name)).onMousePressed(0);
    }

    private static IWidget visible(IWidget root, String name) {
        var widget = find(root, name);
        if (widget == null || !widget.areAncestorsEnabled()
            || widget.getArea()
                .isEmpty())
            throw new AssertionError("missing " + name);
        return widget;
    }

    private static IWidget find(IWidget root, String name) {
        if (root.isName(name)) return root;
        for (var child : root.getChildren()) {
            var found = find(child, name);
            if (found != null) return found;
        }
        return null;
    }

    private synchronized void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        report.append("PASS ")
            .append(message)
            .append('\n');
        System.out.println("[mixed-farm-qa] " + message);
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
