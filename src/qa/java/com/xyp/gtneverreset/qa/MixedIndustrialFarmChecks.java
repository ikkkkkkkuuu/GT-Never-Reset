package com.xyp.gtneverreset.qa;

import java.io.File;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import net.minecraft.block.Block;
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
import net.minecraft.util.StatCollector;
import net.minecraft.world.World;
import net.minecraft.world.WorldSettings;
import net.minecraft.world.WorldType;
import net.minecraftforge.client.event.GuiScreenEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.cleanroommc.modularui.api.widget.IWidget;
import com.cleanroommc.modularui.api.widget.Interactable;
import com.cleanroommc.modularui.drawable.text.RichText;
import com.cleanroommc.modularui.screen.ClientScreenHandler;
import com.cleanroommc.modularui.screen.GuiContainerWrapper;
import com.cleanroommc.modularui.screen.RichTooltipEvent;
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
import com.xyp.gtneverreset.common.machine.multiblock.crop.MixedFarmInventory;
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
import gregtech.api.enums.MetaTileEntityIDs;
import gregtech.api.enums.VoltageIndex;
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
    private static final int COLUMNS = 9;
    private static final int VISIBLE = 4 * COLUMNS;
    private static final int PLANTED = VISIBLE + 1;
    private static final int SINGLE_PAGE_COUNT = 15;
    private final StringBuilder report = new StringBuilder();
    private volatile boolean ready, captured, done, singlePageChecked;
    private boolean expanded;
    private int serverTicks, clientTicks, frames, uiStep;
    private boolean launched;
    private Object cofhListener;
    private MixedIndustrialFarmController ev, mv;
    private MTEIndustrialFarm original;
    private BaseMetaTileEntity energy;
    private ItemStack[] seeds, expected;
    private List<ItemStack> initialSeeds;
    private boolean returning;
    private String drawnTooltip;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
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
                original = build(player, -8, 3, CropsNHItemList.IndustrialFarmController.get(1));
                ev = (MixedIndustrialFarmController) build(player, 8, 3, GTNRItemList.MixedIndustrialFarm.get(1));
                mv = (MixedIndustrialFarmController) build(player, 0, 1, GTNRItemList.MixedIndustrialFarm.get(1));
            }
            energy.setStoredEU(((MTEHatchEnergy) energy.getMetaTileEntity()).maxEUStore());
            if (serverTicks < 100) return;
            if (serverTicks == 100) {
                checkEnergyHatches(player);
                MixedFarmInventoryChecks.run(ev);
                require(true, "inventory checks");
                checkFerrofern();
                checkProduction();
                openFarm(player);
                return;
            }
            if (singlePageChecked && !expanded) {
                var farm = mv.getFarmInventory();
                farm.clear();
                for (var stack : initialSeeds) requireInserted(farm, stack);
                expanded = true;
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
                require(
                    ItemStack.areItemStacksEqual(planted.get(0), seed(CropsNHCrops.Ferrofern, 13)),
                    "shift-click added two more ferroferns with no iron blocks");
                require(
                    planted.size() == PLANTED + 1
                        && ItemStack.areItemStacksEqual(planted.get(PLANTED), seed(CropsNHCrops.Pumpkin, 4)),
                    "server stored four extra pumpkin seeds as one new crop");
                for (int i = 1; i < PLANTED; i++) {
                    if (!ItemStack.areItemStacksEqual(planted.get(i), initialSeeds.get(i)))
                        throw new AssertionError("server crop changed at " + i);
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
        var inventory = ev.getFarmInventory();
        require(
            inventory.insert(ev, List.of(fern.copy(), seeds[0].copy()))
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
                .isEmpty() && sameContents(new ItemStack[] { fern, seeds[0] }, drops.toArray(new ItemStack[0])),
            "breaking returned real seeds only, split into legal stacks");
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
        String limit = StatCollector.translateToLocalFormatted(
            "gtnr.machine.mixed_industrial_farm.structure.power",
            MTEIndustrialFarm.MAX_MULTIAMP_EHATCH_AMOUNT);
        require(
            !limit.contains("gtnr.") && structure.contains(limit),
            "structure tooltip shows the combined special hatch limit");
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

    private MTEIndustrialFarm build(EntityPlayerMP player, int x, int slices, ItemStack controller) {
        World world = player.worldObj;
        var tile = place(world, x, Y, controller);
        tile.setOwnerName(player.getCommandSenderName());
        tile.setOwnerUuid(player.getUniqueID());
        tile.disableWorking();
        var machine = (MTEIndustrialFarm) tile.getMetaTileEntity();
        machine.fixAllIssues();
        var trigger = new ItemStack(Items.stick, slices);
        ChannelDataAccessor.setChannelData(trigger, CropsNHStructureChannels.IFTier.get(), slices);
        machine.construct(trigger, false);
        int tier = VoltageIndex.MV + slices - 1;
        setGlass(world, x, slices, Math.max(tier, VoltageIndex.EV));
        var power = place(world, x, Y + 2, ItemList.HATCHES_ENERGY[tier].get(1));
        if (slices == 3 && machine instanceof MixedIndustrialFarmController) energy = power;
        place(world, x - 1, Y + 1, ItemList.Hatch_Input_EV.get(1));
        place(world, x + 1, Y + 1, ItemList.Hatch_Input_EV.get(1));
        place(world, x, Y + 1, ItemList.Hatch_Maintenance.get(1));
        place(world, x - 1, Y, ItemList.Hatch_Input_Bus_EV.get(1));
        place(world, x + 1, Y, ItemList.Hatch_Output_Bus_UV.get(1));
        boolean formed = machine.checkStructure(true, tile);
        require(
            formed && machine.upgradeTier == tier
                && machine.seedCapacity == (slices == 1 ? 225 : slices == 3 ? 529 : 1225),
            "formed " + slices
                + " slices, glass "
                + machine.glassTier
                + ", bed "
                + machine.upgradeTier
                + ", capacity "
                + machine.seedCapacity);
        return machine;
    }

    private static void setGlass(World world, int x, int slices, int tier) {
        int meta = tier - VoltageIndex.HV;
        for (int z = 1; z <= slices; z++) {
            for (int dir : new int[] { -1, 1 }) {
                world.setBlock(x + 2 * dir, Y + 1, z, ItemRegistry.bw_realglas, meta, 3);
                world.setBlock(x + dir, Y + 2, z, ItemRegistry.bw_realglas, meta, 3);
            }
        }
    }

    private static BaseMetaTileEntity place(World world, int x, int y, ItemStack machine) {
        return place(world, x, y, 0, machine);
    }

    private static BaseMetaTileEntity place(World world, int x, int y, int z, ItemStack machine) {
        world.setBlockToAir(x, y, z);
        world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3);
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        tile.setInitialValuesAsNBT(null, (short) machine.getItemDamage());
        tile.setFrontFacing(z == 0 ? ForgeDirection.NORTH : ForgeDirection.SOUTH);
        return tile;
    }

    private void checkEnergyHatches(EntityPlayerMP player) {
        World world = player.worldObj;
        int x = 16;
        int slices = VoltageIndex.ZPM - VoltageIndex.MV + 1;
        var farm = build(player, x, slices, GTNRItemList.MixedIndustrialFarm.get(1));
        var controller = farm.getBaseMetaTileEntity();
        var multi = new ItemStack(GregTechAPI.sBlockMachines, 1, MetaTileEntityIDs.UV4AEnergyHatch.ID);
        var laser = new ItemStack(GregTechAPI.sBlockMachines, 1, MetaTileEntityIDs.UV256AtLaserTargetHatch.ID);
        long baseEUt = farm.expectedEUt;
        require(baseEUt > 0 && farm.expectedOCs == 0, "standard ZPM power baseline");
        setGlass(world, -8, 3, VoltageIndex.UV);
        for (ItemStack hatch : List.of(multi, laser)) {
            place(world, -8, Y + 2, hatch);
            require(
                !original.checkStructure(true, original.getBaseMetaTileEntity()),
                "original farm still rejects " + hatch.getDisplayName() + " without overclock upgrade");
            place(world, x, Y + 2, hatch);
            require(!farm.checkStructure(true, controller), "ZPM glass rejects " + hatch.getDisplayName());
        }
        place(world, -8, Y + 2, ItemList.Hatch_Energy_EV.get(1));
        setGlass(world, -8, 3, VoltageIndex.EV);
        require(original.checkStructure(true, original.getBaseMetaTileEntity()), "restored original EV farm");

        setGlass(world, x, slices, VoltageIndex.UV);
        int rear = slices + 1;
        var casing = world.getBlock(x, Y + 2, rear);
        int meta = world.getBlockMetadata(x, Y + 2, rear);
        checkPoweredFarm(farm, place(world, x, Y + 2, laser), baseEUt, "front UV 256A laser");
        var front = place(world, x, Y + 2, multi);
        checkPoweredFarm(farm, front, baseEUt, "front UV 4A");
        place(world, x, Y + 2, rear, ItemList.Hatch_Energy_ZPM.get(1));
        require(!farm.checkStructure(true, controller), "normal and multi-amp hatches cannot mix");
        place(world, x, Y + 2, rear, multi);
        require(!farm.checkStructure(true, controller), "second multi-amp hatch rejected");
        var target = place(world, x, Y + 2, rear, laser);
        require(!farm.checkStructure(true, controller), "multi-amp and laser share one hatch limit");
        place(world, x, Y + 2, ItemList.Hatch_Energy_ZPM.get(1));
        require(!farm.checkStructure(true, controller), "normal and laser hatches cannot mix");
        world.setBlock(x, Y + 2, 0, casing, meta, 3);
        checkPoweredFarm(farm, target, baseEUt, "rear UV 256A laser");
        world.setBlock(x, Y + 2, rear, casing, meta, 3);
        require(!farm.checkStructure(true, controller), "missing energy input rejected");

        var upgrade = CropsNHItemList.OverclockedGrowthAccelerationUnit_ZPM.get(1);
        world.setBlock(x, Y + 2, 1, Block.getBlockFromItem(upgrade.getItem()), upgrade.getItemDamage(), 3);
        place(world, x, Y + 2, multi);
        require(
            farm.checkStructure(true, controller) && farm.overclockedGrowthAccelerationUnitCount == 1
                && farm.expectedOCs > 0
                && farm.expectedEUt > baseEUt,
            "overclock upgrade still overclocks with multi-amp input");
        place(world, x, Y + 2, laser);
        require(!farm.checkStructure(true, controller), "overclock upgrade still rejects laser input");
    }

    private void checkPoweredFarm(MTEIndustrialFarm farm, BaseMetaTileEntity input, long baseEUt, String label) {
        require(
            farm.checkStructure(true, farm.getBaseMetaTileEntity()) && farm.glassTier == VoltageIndex.UV
                && farm.overclockedGrowthAccelerationUnitCount == 0
                && farm.expectedOCs == 0
                && farm.expectedEUt == baseEUt,
            label + " forms without overclocking at " + baseEUt + " EU/t");
        input.setStoredEU(baseEUt * 2);
        require(
            farm.drainEnergyInput(baseEUt) && input.getStoredEU() == baseEUt,
            label + " supplies one tick of power");
        input.setStoredEU(0);
    }

    private void checkFerrofern() {
        var fern = seed(CropsNHCrops.Ferrofern, 1);
        var cane = seed(CropsNHCrops.SugarCane, 1);
        var input = original.mInputBusses.get(0).mInventory;
        original.setMachineMode(MTEIndustrialFarm.MODE_INPUT);
        input[0] = fern.copy();
        require(
            original.checkProcessing() == MTEIndustrialFarm.CHECK_RECIPE_RESULT_SUB_SOIL_NOT_FOUND
                && ItemStack.areItemStacksEqual(input[0], fern),
            "original farm still rejects bare ferrofern");
        input[1] = new ItemStack(Blocks.iron_block);
        require(
            original.checkProcessing()
                .wasSuccessful() && original.getSubSoilStack() != null,
            "original farm accepts ferrofern with iron");
        original.setMachineMode(MTEIndustrialFarm.MODE_FARM);
        ItemStack iron = original.getSubSoilStack();
        original.setSubSoilStack(null);
        require(
            original.checkProcessing() == MTEIndustrialFarm.CHECK_RECIPE_RESULT_SUB_SOIL_MISMATCH_FARM,
            "original farm still enforces the iron growth requirement");
        original.setSubSoilStack(iron);
        original.mInputHatches.get(0).mFluid = new FluidStack(FluidRegistry.WATER, 207);
        original.mInputHatches.get(1).mFluid = new FluidStack(CropsNHFluids.fertilizer, 207);
        require(
            original.checkProcessing()
                .wasSuccessful(),
            "original farm grows ferrofern with iron");
        checkBareHarvest(fern);
        checkBareHarvest(fern, cane);
        checkBareHarvest(cane, fern);
    }

    private void checkBareHarvest(ItemStack... crops) {
        ev.setMachineMode(MTEIndustrialFarm.MODE_INPUT);
        var input = ev.mInputBusses.get(0).mInventory;
        for (var crop : crops) {
            input[0] = crop.copy();
            require(
                ev.checkProcessing()
                    .wasSuccessful() && count(input) == 0,
                "loaded bare " + crop.getDisplayName());
        }
        var tag = new NBTTagCompound();
        ev.saveNBTData(tag);
        ev.getFarmInventory()
            .clear();
        ev.loadNBTData(tag);
        var stored = ev.getFarmInventory()
            .entries();
        require(
            stored.size() == crops.length && ItemStack.areItemStacksEqual(stored.get(0), crops[0]),
            "restored bare crops in insertion order");
        ev.setMachineMode(MTEIndustrialFarm.MODE_FARM);
        ev.mInputHatches.get(0).mFluid = new FluidStack(FluidRegistry.WATER, 207);
        ev.mInputHatches.get(1).mFluid = new FluidStack(CropsNHFluids.fertilizer, 207);
        require(
            ev.checkProcessing()
                .wasSuccessful() && sameContents(fullHarvest(crops), ev.mOutputItems),
            "full harvest without iron for " + crops.length + " crops, first " + crops[0].getDisplayName());
        // These probes check the scheduled stacks. The next scenario runs an entire cycle through a real output bus.
        ev.getFarmInventory()
            .clear();
        ev.mOutputItems = null;
        ev.mMaxProgresstime = 0;
    }

    private ItemStack[] fullHarvest(ItemStack[] crops) {
        var drops = new IFDropTable();
        for (var stack : crops) ev.getDropsPerCycle(CropsNHUtils.getSeedData(stack, false, true))
            .addTo(drops, 529);
        return drops.getDrops(false);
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
        expected = fullHarvest(seeds);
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
        mv.setMachineMode(MTEIndustrialFarm.MODE_INPUT);
        require(
            mv.checkProcessing()
                .wasSuccessful()
                && mv.getFarmInventory()
                    .entries()
                    .size() == crops.size(),
            "MV accepts 11 distinct species");
        // Removing the only crop on the second page must return the user to the first.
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
            .map(ItemStack::copy)
            .toList();
        require(
            initialSeeds.size() == PLANTED
                && ItemStack.areItemStacksEqual(initialSeeds.get(0), seed(CropsNHCrops.Ferrofern, 11)),
            "MV accepted 37 distinct crops with bare ferrofern first");
        farm.clear();
        for (int i = 0; i < SINGLE_PAGE_COUNT; i++) {
            var stack = initialSeeds.get(i)
                .copy();
            stack.stackSize = switch (i) {
                case 2 -> 12;
                case 5 -> 48;
                case 9 -> 3;
                default -> 1;
            };
            requireInserted(farm, stack);
        }
        player.inventory.mainInventory[9] = seed(CropsNHCrops.Pumpkin, 4);
        player.inventory.mainInventory[11] = seed(CropsNHCrops.Ferrofern, 2);
        require(mv.onRightclick(mv.getBaseMetaTileEntity(), player), "opened live MV GUI");
        ready = true;
    }

    private void requireInserted(MixedFarmInventory farm, ItemStack seed) {
        if (farm.insertManual(mv, seed, false) != null) throw new AssertionError("failed to populate seed inventory");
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
    public void hover(GuiScreenEvent.DrawScreenEvent.Pre event) {
        if (done || !ready || !(event.gui instanceof GuiContainerWrapper gui)) return;
        var screen = gui.getScreen();
        var area = screen.getMainPanel()
            .getArea();
        int x = area.x - 2;
        int y = area.y - 2;
        if (uiStep == 2) {
            var slot = visible(screen.getMainPanel(), "farm_seed_0").getArea();
            x = slot.x + slot.width / 2;
            y = slot.y + slot.height / 2;
        }
        drawnTooltip = null;
        event.setCanceled(true);
        screen.getContext()
            .updateState(x, y, event.renderPartialTicks);
        ClientScreenHandler.drawScreen(screen, gui, x, y, event.renderPartialTicks);
    }

    @SubscribeEvent
    public void tooltip(RichTooltipEvent.PostText event) {
        if (uiStep == 2 && event.getTooltip() instanceof RichText text) {
            drawnTooltip = String.join("\n", text.getAsStrings());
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
            int page = sync.findSyncHandler("farmPage", IntSyncValue.class)
                .getIntValue();
            var inventory = mc.thePlayer.inventory;
            switch (uiStep) {
                case 0 -> {
                    require(
                        count == SINGLE_PAGE_COUNT && sync.findSyncHandler("farmCapacity", IntSyncValue.class)
                            .getIntValue() == 225,
                        "MV client received 15 crops and 225 per crop");
                    require(
                        !shown(panel, "farm_seed_0") && find(panel, "farm_subsoil") == null,
                        "stopped farm opens on its controller without a sub-soil slot");
                    capture(mc, "main");
                    clickSlot(mc, panel, 9, 0);
                    clickSlot(mc, panel, 8, 0);
                    press(panel, "farm_toggle");
                }
                case 1 -> {
                    if (!singlePageChecked) {
                        require(
                            rows.size() == SINGLE_PAGE_COUNT && shown(panel, "farm_seed_15")
                                && !shown(panel, "farm_seed_16")
                                && !shown(panel, "farm_next")
                                && !shown(panel, "farm_prev"),
                            "15 crops use two compact rows with one insert slot and no page controls");
                        capture(mc, "single");
                        singlePageChecked = true;
                        frames = 0;
                        return;
                    }
                    if (count != PLANTED || rows.size() != VISIBLE) return;
                    require(
                        ItemStack.areItemStacksEqual(inventory.mainInventory[8], seed(CropsNHCrops.Pumpkin, 4)),
                        "controller view moved seeds to the hotbar");
                    clickSlot(mc, panel, 8, 0);
                    clickSlot(mc, panel, 9, 0);
                    checkSeedRows(panel, rows, 0);
                    capture(mc, "1");
                }
                case 2 -> {
                    var first = initialSeeds.get(0);
                    require(
                        drawnTooltip != null && drawnTooltip.contains(first.getDisplayName())
                            && drawnTooltip.contains(Integer.toString(first.stackSize)),
                        "hovered crop shows its name and real seed count");
                    capture(mc, "amount");
                    press(panel, "farm_next");
                }
                case 3 -> {
                    if (page != 1) return;
                    checkSeedRows(panel, rows, VISIBLE);
                    capture(mc, "2");
                    press(panel, "farm_prev");
                }
                case 4 -> {
                    if (page != 0) return;
                    checkSeedRows(panel, rows, 0);
                    clickSlot(mc, panel, 9, 1);
                }
                case 5 -> {
                    if (count != PLANTED + 1) return;
                    require(inventory.mainInventory[9] == null, "shift-click planted four pumpkin seeds");
                    if (page == 0) press(panel, "farm_next");
                }
                case 6 -> {
                    if (page != 1 || rows.size() != 2) return;
                    require(
                        ItemStack.areItemStacksEqual((ItemStack) rows.get(1), seed(CropsNHCrops.Pumpkin, 4)),
                        "new crop appeared on the last page");
                    press(panel, "farm_seed_1");
                }
                case 7 -> {
                    if (count != PLANTED || sync.getCursorItem() == null) return;
                    require(
                        ItemStack.areItemStacksEqual(sync.getCursorItem(), seed(CropsNHCrops.Pumpkin, 4)),
                        "clicked crop moved four real seeds to the cursor");
                    press(panel, "farm_seed_1");
                }
                case 8 -> {
                    if (count != PLANTED + 1 || sync.getCursorItem() != null || rows.size() != 2) return;
                    require(
                        ItemStack.areItemStacksEqual((ItemStack) rows.get(1), seed(CropsNHCrops.Pumpkin, 4)),
                        "trailing insertion slot replanted the cursor stack");
                    int revision = sync.findSyncHandler("farmRevision", IntSyncValue.class)
                        .getIntValue();
                    // Send the same in-game gesture as a Shift+left click, without using physical keyboard input.
                    sync.callSyncedAction(
                        "farmSeedClick",
                        buffer -> buffer.writeInt(revision)
                            .writeInt(page)
                            .writeInt(1)
                            .writeByte(0)
                            .writeBoolean(true));
                }
                case 9 -> {
                    if (count != PLANTED) return;
                    require(
                        sync.getCursorItem() == null && pumpkinSlot(mc) >= 0,
                        "shift-click returned exactly one pumpkin stack directly to the player");
                    press(panel, "farm_seed_0");
                }
                case 10 -> {
                    if (count != VISIBLE || page != 0 || sync.getCursorItem() == null) return;
                    require(
                        ItemStack.areItemStacksEqual(sync.getCursorItem(), initialSeeds.get(VISIBLE)),
                        "removing the last crop restored the first page and selected the correct seed");
                    checkSeedRows(panel, rows, 0);
                    int empty = inventory.getFirstEmptyStack();
                    clickSlot(mc, panel, empty, 0);
                    clickSlot(mc, panel, empty, 1);
                }
                case 11 -> {
                    if (count != PLANTED) return;
                    clickSlot(mc, panel, pumpkinSlot(mc), 1);
                }
                case 12 -> {
                    if (count != PLANTED + 1) return;
                    clickSlot(mc, panel, 11, 1);
                }
                case 13 -> {
                    if (inventory.mainInventory[11] != null) return;
                    require(
                        count == PLANTED + 1 && pumpkinSlot(mc) < 0,
                        "inventory actions preserved distinct crop count");
                    press(panel, "farm_toggle");
                }
                case 14 -> {
                    require(!shown(panel, "farm_seed_0"), "toggle returned to controller view");
                    press(panel, "farm_config");
                }
                case 15, 16, 17, 18, 19 -> {
                    var config = screen.getPanelManager()
                        .getOpenPanels()
                        .stream()
                        .filter(p -> "farmConfigPanel".equals(p.getName()))
                        .findFirst()
                        .orElse(null);
                    if (config == null) return;
                    int mode = sync.findSyncHandler("machineMode", IntSyncValue.class)
                        .getIntValue();
                    int expectedMode = switch (uiStep) {
                        case 16, 18 -> MTEIndustrialFarm.MODE_OUTPUT;
                        case 17 -> MTEIndustrialFarm.MODE_FARM;
                        default -> MTEIndustrialFarm.MODE_INPUT;
                    };
                    require(mode == expectedMode, "configuration mode " + mode + " at step " + uiStep);
                    if (uiStep == 15) capture(mc, "config");
                    if (uiStep == 19) {
                        config.closeIfOpen();
                        checkTooltip();
                        captured = true;
                    } else {
                        ((Interactable) visible(config, "farm_mode")).onMousePressed(uiStep < 17 ? 0 : 1);
                    }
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

    private static int pumpkinSlot(Minecraft mc) {
        var inventory = mc.thePlayer.inventory.mainInventory;
        var pumpkin = seed(CropsNHCrops.Pumpkin, 4);
        for (int i = 0; i < inventory.length; i++) {
            if (ItemStack.areItemStacksEqual(inventory[i], pumpkin)) return i;
        }
        return -1;
    }

    private static boolean shown(IWidget panel, String name) {
        var widget = find(panel, name);
        return widget != null && widget.areAncestorsEnabled();
    }

    private void checkSeedRows(IWidget panel, List<?> rows, int offset) {
        int expectedSize = Math.min(VISIBLE, PLANTED - offset);
        require(rows.size() == expectedSize, "synchronized " + expectedSize + " crops");
        var first = visible(panel, "farm_seed_0").getArea();
        for (int i = 0; i < VISIBLE; i++) {
            if (find(panel, "farm_soil_" + i) != null) throw new AssertionError("obsolete sub-soil slot " + i);
            var slot = (SlotLikeButtonWidget) find(panel, "farm_seed_" + i);
            if (i > expectedSize) {
                if (slot != null && slot.areAncestorsEnabled()) throw new AssertionError("extra insertion slot " + i);
                continue;
            }
            if (slot == null || !slot.areAncestorsEnabled()
                || slot.getArea().x != first.x + i % COLUMNS * first.width
                || slot.getArea().y != first.y + i / COLUMNS * first.height)
                throw new AssertionError("missing or misplaced slot " + i);
            var expected = i < expectedSize ? initialSeeds.get(offset + i) : null;
            if (!ItemStack.areItemStacksEqual(slot.getStackForRecipeViewer(), expected)
                || i < expectedSize && !ItemStack.areItemStacksEqual((ItemStack) rows.get(i), expected))
                throw new AssertionError("wrong displayed crop at slot " + i);
        }
        require(true, "nine-column seed grid has no sub-soil slots and at most one trailing insertion slot");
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
