package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import com.glodblock.github.loader.ItemAndBlockHolder;
import com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputBus;
import com.xyp.gtneverreset.common.machine.hatch.SuperAdvancedMEInputHatch;
import com.xyp.gtneverreset.common.machine.multiMachineBase.processing.RecipeThreadInputPreflight;
import com.xyp.gtneverreset.common.me.MERecipeFluidStack;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.definitions.ITileDefinition;
import appeng.api.networking.IGridNode;
import appeng.api.networking.energy.IEnergyGrid;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.networking.storage.IStorageGrid;
import appeng.api.storage.IMEMonitor;
import appeng.api.storage.data.IAEStack;
import appeng.me.GridAccessException;
import appeng.me.helpers.AENetworkProxy;
import appeng.tile.networking.TileCreativeEnergyCell;
import appeng.tile.storage.TileDrive;
import appeng.util.item.AEFluidStack;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;
import gregtech.api.GregTechAPI;
import gregtech.api.metatileentity.BaseMetaTileEntity;
import gregtech.api.metatileentity.MetaTileEntity;
import gregtech.api.metatileentity.implementations.MTEMultiBlockBase;

/** Live ME offers and transactions against a finite cell in an isolated dedicated server. */
@Mod(
    modid = "gtnrstockingbusofferqa",
    name = "Stocking bus offer checks",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class StockingBusOfferChecks {

    private SuperAdvancedMEInputBus bus;
    private TileDrive drive;
    private TileCreativeEnergyCell energy;
    private MTEMultiBlockBase controller;
    private int ticks;
    private boolean finished;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (finished || event.phase != TickEvent.Phase.END || ++ticks < 30) return;
        var server = MinecraftServer.getServer();
        var world = server.worldServerForDimension(0);
        Path output = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            if (bus == null) {
                install(world);
                return;
            }
            if (ticks > 250) throw new AssertionError("stocking bus did not join the powered drive");
            var energyNode = energy.getProxy()
                .getNode();
            var busNode = bus.getProxy()
                .getNode();
            var driveNode = drive.getProxy()
                .getNode();
            if (energyNode == null || busNode == null || driveNode == null) return;
            join(busNode, energyNode);
            join(driveNode, energyNode);
            if (!drive.getProxy()
                .isActive() || !bus.isAllowedToWork()) return;
            verifyItemOffers();
            verifyDisconnectedSettlement(world);
            Files.writeString(
                output,
                "PASS\nlive ME offers, reserve/batch, current marks, combined stock, offline settlement and long fluid debits\n");
        } catch (Throwable failure) {
            Files.writeString(output, "FAIL\n" + failure);
            failure.printStackTrace();
        }
        finished = true;
        server.initiateShutdown();
    }

    private void install(World world) {
        var spawn = world.getSpawnPoint();
        int x = (spawn.posX & ~15) + 3, z = (spawn.posZ & ~15) + 3, y = 215;
        world.getChunkFromBlockCoords(x, z);
        while (y < 250 && !(world.isAirBlock(x, y, z) && world.isAirBlock(x + 1, y, z)
            && world.isAirBlock(x + 2, y, z)
            && world.isAirBlock(x + 4, y, z))) y++;
        require(y < 250, "no clear test location in the spawn chunk");
        var definitions = AEApi.instance()
            .definitions();
        var machineTile = placeMachine(world, x, y, z, GTNRMachineID.SuperAdvancedMEInputBus.id);
        machineTile.setFrontFacing(ForgeDirection.EAST);
        machineTile.enableWorking();
        bus = (SuperAdvancedMEInputBus) machineTile.getMetaTileEntity();
        placeAE(
            world,
            x + 1,
            y,
            z,
            definitions.blocks()
                .energyCellCreative());
        energy = (TileCreativeEnergyCell) world.getTileEntity(x + 1, y, z);
        placeAE(
            world,
            x + 2,
            y,
            z,
            definitions.blocks()
                .drive());
        drive = (TileDrive) world.getTileEntity(x + 2, y, z);
        drive.setInventorySlotContents(
            0,
            definitions.items()
                .cell64k()
                .maybeStack(1)
                .get());
        drive.setInventorySlotContents(1, new ItemStack(ItemAndBlockHolder.SINGULARITY_CELL));
        controller = (MTEMultiBlockBase) placeMachine(world, x + 4, y, z, GTNRMachineID.UniversalJointFactory.id)
            .getMetaTileEntity();
    }

    private static BaseMetaTileEntity placeMachine(World world, int x, int y, int z, int id) {
        require(world.setBlock(x, y, z, GregTechAPI.sBlockMachines, 0, 3), "failed placing GT equipment");
        var tile = (BaseMetaTileEntity) world.getTileEntity(x, y, z);
        tile.setInitialValuesAsNBT(null, (short) id);
        return tile;
    }

    private static void placeAE(World world, int x, int y, int z, ITileDefinition definition) {
        var stack = definition.maybeStack(1)
            .get();
        require(
            world.setBlock(x, y, z, Block.getBlockFromItem(stack.getItem()), stack.getItemDamage(), 3),
            "failed placing AE equipment");
    }

    private static void join(IGridNode node, IGridNode anchor) throws Exception {
        if (node.getGrid() != anchor.getGrid()) AEApi.instance()
            .createGridConnection(node, anchor);
    }

    private void verifyItemOffers() throws Exception {
        var storage = bus.getProxy()
            .getStorage()
            .getItemInventory();
        var source = new BaseActionSource();
        ItemStack a = new ItemStack(Items.paper);
        a.setTagCompound(new NBTTagCompound());
        a.getTagCompound()
            .setString("gtnrStockOffer", "a");
        ItemStack b = a.copy();
        b.getTagCompound()
            .setString("gtnrStockOffer", "b");
        require(
            storage.injectItems(
                AEItemStack.create(a)
                    .setStackSize(20),
                Actionable.MODULATE,
                source) == null
                && storage.injectItems(
                    AEItemStack.create(b)
                        .setStackSize(4),
                    Actionable.MODULATE,
                    source) == null,
            "tagged item stocks");
        require(bus.setSlotConfigAndUpdate(17, a) && bus.setSlotConfigAndUpdate(18, b), "separate NBT marks");
        bus.setItemReserve(17, 7);
        bus.setItemBatch(17, 8);
        bus.startRecipeProcessing();
        var first = bus.getStackInSlot(17);
        var untouched = bus.getStackInSlot(18);
        require(
            first.stackSize == 8 && ItemStack.areItemStackTagsEqual(first, a)
                && untouched.stackSize == 4
                && ItemStack.areItemStackTagsEqual(untouched, b),
            "live batch and tagged offers");
        first.stackSize = 0;
        require(
            bus.endRecipeProcessing(controller)
                .wasSuccessful(),
            "exact item settlement");
        bus.startRecipeProcessing();
        require(
            bus.getStackInSlot(17) == null && bus.getStackInSlot(18) != untouched,
            "reserve and fixed batch exclude the depleted mark and each transaction has its own stacks");
        require(
            bus.endRecipeProcessing(controller)
                .wasSuccessful(),
            "empty settlement");
        require(
            storage.injectItems(
                AEItemStack.create(a)
                    .setStackSize(3),
                Actionable.MODULATE,
                source) == null,
            "external restock");
        var drained = storage.extractItems(
            AEItemStack.create(b)
                .setStackSize(3),
            Actionable.MODULATE,
            source);
        require(drained != null && drained.getStackSize() == 3, "external withdrawal");
        bus.startRecipeProcessing();
        require(
            bus.getStackInSlot(17).stackSize == 8 && bus.getStackInSlot(18).stackSize == 1,
            "fresh quotes pick up both changes without a watcher tick");
        bus.getStackInSlot(17).stackSize -= 2;
        drained = storage.extractItems(
            AEItemStack.create(a)
                .setStackSize(1),
            Actionable.MODULATE,
            source);
        require(
            drained != null && drained.getStackSize() == 1,
            "competing consumer reduced stock during the transaction");
        require(
            !bus.endRecipeProcessing(controller)
                .wasSuccessful(),
            "settlement rechecks reserve and batch");
        require(
            storage.extractItems(
                AEItemStack.create(a)
                    .setStackSize(Long.MAX_VALUE),
                Actionable.SIMULATE,
                source)
                .getStackSize() == 14,
            "failed settlement left the remaining tagged stock intact");

        verifyCombinedOffers(a, b, source);
        bus.getStorageSlots()[18].config.getTagCompound()
            .setString("gtnrStockOffer", "a");
        bus.startRecipeProcessing();
        ItemStack changed = bus.getStackInSlot(18);
        require(
            changed != null && changed.stackSize == 14 && ItemStack.areItemStackTagsEqual(changed, a),
            "exposed mark changed identity in place");
        changed.stackSize--;
        require(
            bus.endRecipeProcessing(controller)
                .wasSuccessful(),
            "settle against the changed mark");
        require(
            storage.extractItems(
                AEItemStack.create(a)
                    .setStackSize(Long.MAX_VALUE),
                Actionable.SIMULATE,
                source)
                .getStackSize() == 13
                && storage.extractItems(
                    AEItemStack.create(b)
                        .setStackSize(Long.MAX_VALUE),
                    Actionable.SIMULATE,
                    source)
                    .getStackSize() == 1,
            "settlement debited the current mark only");
    }

    private void verifyDisconnectedSettlement(World world) throws Exception {
        var connection = new AENetworkProxy(null, "qa.offline", null, false) {

            boolean offline;
            int attempts;

            AENetworkProxy current() {
                if (!offline) return bus.getProxy();
                attempts++;
                return this;
            }

            @Override
            public IStorageGrid getStorage() throws GridAccessException {
                throw new GridAccessException();
            }
        };
        var items = new SuperAdvancedMEInputBus("qa.items", 5, new String[0], null) {

            @Override
            public AENetworkProxy getProxy() {
                return connection.current();
            }
        };
        var fluids = new SuperAdvancedMEInputHatch("qa.fluids", 5, new String[0], null) {

            @Override
            public AENetworkProxy getProxy() {
                return connection.current();
            }
        };
        for (MetaTileEntity machine : new MetaTileEntity[] { items, fluids }) {
            var tile = new BaseMetaTileEntity();
            tile.setWorldObj(world);
            tile.setMetaTileEntity(machine);
            machine.setBaseMetaTileEntity(tile);
            tile.enableWorking();
        }
        var source = new BaseActionSource();
        var iron = new ItemStack(Items.iron_ingot);
        var water = new FluidStack(FluidRegistry.WATER, 1);
        var grid = bus.getProxy()
            .getStorage();
        var storage = grid.getFluidInventory();
        var request = AEFluidStack.create(water)
            .setStackSize(5_000_000_000L);
        require(
            grid.getItemInventory()
                .injectItems(AEItemStack.create(iron), Actionable.MODULATE, source) == null,
            "item stock");
        require(storage.injectItems(request.copy(), Actionable.MODULATE, source) == null, "fluid stock");
        int itemSlot = items.getStorageSlotCount() - 1;
        int fluidSlot = fluids.getStorageSlotCount() - 1;
        items.setSlotConfig(itemSlot, iron);
        fluids.setSlotConfig(fluidSlot, water);
        fluids.getPolicy(fluidSlot).reserve = 1_000_000_000L;
        var tile = controller.getBaseMetaTileEntity();
        tile.enableWorking();
        items.startRecipeProcessing();
        fluids.startRecipeProcessing();
        require(
            items.getStackInSlot(itemSlot).stackSize == 1
                && fluids.getRecipeAvailableAmount(fluidSlot) == 4_000_000_000L,
            "stock available to both inputs");
        connection.offline = true;
        boolean itemIdle = items.endRecipeProcessing(controller)
            .wasSuccessful();
        boolean fluidIdle = fluids.endRecipeProcessing(controller)
            .wasSuccessful();
        require(
            itemIdle && fluidIdle && tile.isAllowedToWork() && connection.attempts == 0,
            "unused inputs must not contact ME or stop the machine, item=" + itemIdle
                + ", fluid="
                + fluidIdle
                + ", attempts="
                + connection.attempts);

        connection.offline = false;
        items.startRecipeProcessing();
        fluids.startRecipeProcessing();
        items.getStackInSlot(itemSlot).stackSize--;
        MERecipeFluidStack.setAmount(fluids.getStoredFluids()[0], 3_000_000_000L);
        connection.offline = true;
        require(
            !items.endRecipeProcessing(controller)
                .wasSuccessful() && !tile.isAllowedToWork(),
            "missing item grid must stop a consuming recipe");
        tile.enableWorking();
        require(
            !fluids.endRecipeProcessing(controller)
                .wasSuccessful() && !tile.isAllowedToWork(),
            "missing fluid grid must stop a recipe even when the int display did not change");
        tile.enableWorking();
        require(
            items.endRecipeProcessing(controller)
                .wasSuccessful()
                && fluids.endRecipeProcessing(controller)
                    .wasSuccessful()
                && tile.isAllowedToWork(),
            "failed transactions were closed");

        connection.offline = false;
        fluids.startRecipeProcessing();
        var input = fluids.getStoredFluids()[0];
        require(MERecipeFluidStack.getAmount(input) == 4_000_000_000L, "reconnected with fresh stock");
        MERecipeFluidStack.setAmount(input, 1_000_000_000L);
        require(
            fluids.endRecipeProcessing(controller)
                .wasSuccessful()
                && storage.extractItems(request, Actionable.SIMULATE, source)
                    .getStackSize() == 2_000_000_000L,
            "exact long fluid debit after reconnection");
    }

    private void verifyCombinedOffers(ItemStack a, ItemStack b, BaseActionSource source) throws Exception {
        var inventory = bus.getProxy()
            .getStorage()
            .getItemInventory();
        var energy = bus.getProxy()
            .getEnergy();
        var requests = Class.forName(RecipeThreadInputPreflight.class.getName() + "$Requests");
        var constructor = requests.getDeclaredConstructor();
        var add = requests.getDeclaredMethod(
            "add",
            IMEMonitor.class,
            IEnergyGrid.class,
            IAEStack.class,
            BaseActionSource.class,
            Map.class,
            boolean.class);
        var available = requests.getDeclaredMethod("available");
        constructor.setAccessible(true);
        add.setAccessible(true);
        available.setAccessible(true);
        Object group = constructor.newInstance();
        Map<IEnergyGrid, Long> energyByGrid = new IdentityHashMap<>();
        var alternateSource = new BaseActionSource();
        require(
            ((gregtech.api.recipe.check.CheckRecipeResult) add.invoke(
                group,
                inventory,
                energy,
                AEItemStack.create(a)
                    .setStackSize(8),
                source,
                energyByGrid,
                false)).wasSuccessful(),
            "first request is individually extractable");
        require(
            ((gregtech.api.recipe.check.CheckRecipeResult) add.invoke(
                group,
                inventory,
                energy,
                AEItemStack.create(b)
                    .setStackSize(1),
                source,
                energyByGrid,
                false)).wasSuccessful(),
            "different tagged key stays independent");
        require((Boolean) available.invoke(group), "stock covers first key and separate additional key");
        require(
            ((gregtech.api.recipe.check.CheckRecipeResult) add.invoke(
                group,
                inventory,
                energy,
                AEItemStack.create(a)
                    .setStackSize(7),
                alternateSource,
                energyByGrid,
                false)).wasSuccessful(),
            "another source can individually quote the first key");
        require(!(Boolean) available.invoke(group), "individually valid requests exceed shared stock after summation");
        require(energyByGrid.get(energy) == 16L, "AE energy was tracked for all three requests");
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
