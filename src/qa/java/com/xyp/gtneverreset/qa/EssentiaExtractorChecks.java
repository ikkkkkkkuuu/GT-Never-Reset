package com.xyp.gtneverreset.qa;

import static thaumicenergistics.common.storage.AEEssentiaStackType.ESSENTIA_STACK_TYPE;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

import net.minecraft.block.Block;
import net.minecraft.init.Items;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.CraftingManager;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.common.machine.basicMachine.EssentiaExtractor;
import com.xyp.gtneverreset.utils.enums.GTNRMachineID;

import appeng.api.AEApi;
import appeng.api.config.Actionable;
import appeng.api.definitions.ITileDefinition;
import appeng.api.networking.security.BaseActionSource;
import appeng.api.storage.IMEMonitor;
import appeng.container.ContainerNull;
import appeng.tile.storage.TileDrive;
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
import gregtech.api.util.GTOreDictUnificator;
import thaumcraft.api.aspects.Aspect;
import thaumcraft.api.aspects.AspectList;
import thaumcraft.common.config.ConfigBlocks;
import thaumcraft.common.lib.crafting.ThaumcraftCraftingManager;
import thaumicenergistics.api.ThEApi;
import thaumicenergistics.common.storage.AEEssentiaStack;

/** Run with run-machine-stress.init.gradle and the pack's Thaumic Energistics dev jar as benchEcoJar. */
@Mod(
    modid = "gtnressentiaextractorqa",
    name = "ME essentia extractor checks",
    version = "1",
    dependencies = "required-after:gtneverreset;required-after:thaumicenergistics")
public final class EssentiaExtractorChecks {

    private static final int Y = 200;
    private static final int DURATION = 100;
    private static final int EU_PER_TICK = 480;
    private final BaseActionSource source = new BaseActionSource();
    private BaseMetaTileEntity tile;
    private EssentiaExtractor machine;
    private TileDrive drive;
    private AspectList expected;
    private Stage stage = Stage.INSTALL;
    private int elapsed;
    private int x;
    private int z;
    private int completed;
    private long filler;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (event.phase != TickEvent.Phase.END || stage == Stage.DONE) return;
        var server = MinecraftServer.getServer();
        var output = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            require(++elapsed < 300, "timeout in " + stage);
            check(server.worldServerForDimension(0));
            if (stage != Stage.DONE) return;
            Files.writeString(
                output,
                "PASS\nCrafting, automatic ME connection, offline and full cell, three coal at 100 ticks and 48000 EU each, "
                    + "disconnect, NBT reload, partial delivery and recovery of "
                    + expected.visSize() * completed
                    + " essentia.\n");
        } catch (Throwable failure) {
            Files.writeString(output, "FAIL\n" + stage + " after " + elapsed + " ticks: " + failure);
            failure.printStackTrace();
            stage = Stage.DONE;
        }
        server.initiateShutdown();
    }

    private void check(World world) throws Exception {
        switch (stage) {
            case INSTALL -> {
                if (elapsed < 30) return;
                var spawn = world.getSpawnPoint();
                x = (spawn.posX & ~15) + 3;
                z = (spawn.posZ & ~15) + 3;
                world.getChunkFromBlockCoords(x, z);
                placeMachine(world, null);
                checkCrafting(world);
                require(machine.maxEUInput() == 512 && machine.mOutputItems.length == 0, "HV with no output slots");
                var coal = new ItemStack(Items.coal);
                expected = ThaumcraftCraftingManager.getBonusTags(coal, ThaumcraftCraftingManager.getObjectTags(coal));
                require(expected.size() > 1, "coal must provide multiple aspects");
                tile.setInventorySlotContents(machine.getInputSlot(), coal);
                next(Stage.OFFLINE);
            }
            case OFFLINE -> {
                requireIdle();
                if (elapsed < 60) return;
                require(
                    !machine.getProxy()
                        .isActive(),
                    "disconnected test machine is online");
                var blocks = AEApi.instance()
                    .definitions()
                    .blocks();
                placeAE(world, x + 2, blocks.drive());
                drive = (TileDrive) world.getTileEntity(x + 2, Y, z);
                placeAE(world, x + 1, blocks.energyCellCreative());
                next(Stage.CONNECTING);
            }
            case CONNECTING -> {
                requireIdle();
                if (!online()) return;
                drive.setInventorySlotContents(
                    0,
                    ThEApi.instance()
                        .items().EssentiaCell_1k.getStack());
                var left = storage().injectItems(new AEEssentiaStack(Aspect.AIR, 100_000), Actionable.MODULATE, source);
                require(left != null && left.getStackSize() < 100_000, "failed to saturate the 1k cell");
                tile.markInventoryBeenModified();
                next(Stage.FULL);
            }
            case FULL -> {
                requireIdle();
                if (elapsed < 60) return;
                require(online(), "drive offline in full cell test");
                var removed = storage()
                    .extractItems(new AEEssentiaStack(Aspect.AIR, 100_000), Actionable.MODULATE, source);
                require(removed != null && removed.getStackSize() > 0, "failed to drain full cell");
                next(Stage.STARTING);
            }
            case STARTING -> {
                require(tile.getStoredEU() == tile.getEUCapacity(), "idle energy drain");
                if (machine.mMaxProgresstime == 0) return;
                require(machine.mMaxProgresstime == DURATION && machine.mEUt == EU_PER_TICK, "wrong recipe parameters");
                require(tile.getStackInSlot(machine.getInputSlot()) == null, "input not consumed");
                next(Stage.RUNNING);
            }
            case RUNNING -> {
                require(tile.getEUCapacity() - tile.getStoredEU() == EU_PER_TICK, "wrong EU drain at tick " + elapsed);
                tile.setStoredEU(tile.getEUCapacity());
                if (elapsed < DURATION) {
                    require(machine.mProgresstime == elapsed, "wrong progress at tick " + elapsed);
                    if (completed == 0) checkStored(0);
                    if (completed == 1 && elapsed == 50) {
                        checkStored(1);
                        require(world.setBlockToAir(x + 1, Y, z), "could not disconnect the ME grid");
                    }
                    if (completed == 2 && elapsed == DURATION - 1) {
                        // Leave space for exactly one unit after the machine's successful preflight.
                        var first = expected.getAspects()[0];
                        var excess = storage()
                            .injectItems(new AEEssentiaStack(first, 100_000), Actionable.MODULATE, source);
                        filler = 100_000 - excess.getStackSize() - 1;
                        require(filler > 0, "could not fill cell before completion");
                        storage().extractItems(new AEEssentiaStack(first, 1), Actionable.MODULATE, source);
                    }
                    return;
                }
                require(machine.mMaxProgresstime == 0, "process did not finish on tick 100");
                if (++completed == 1) {
                    checkStored(1);
                    tile.setInventorySlotContents(machine.getInputSlot(), new ItemStack(Items.coal));
                    next(Stage.STARTING);
                } else if (completed == 2) {
                    require(
                        !machine.getProxy()
                            .isActive(),
                        "grid remained powered after disconnect");
                    var saved = new NBTTagCompound();
                    tile.writeToNBT(saved);
                    require(world.setBlockToAir(x, Y, z), "failed to remove old machine");
                    placeMachine(world, saved);
                    placeAE(
                        world,
                        x + 1,
                        AEApi.instance()
                            .definitions()
                            .blocks()
                            .energyCellCreative());
                    next(Stage.RECOVERING);
                } else {
                    require(machine.isStorageBlocked(), "partial delivery must keep a remainder");
                    var first = expected.getAspects()[0];
                    var stored = storage()
                        .extractItems(new AEEssentiaStack(first, 100_000), Actionable.SIMULATE, source);
                    require(stored.getStackSize() == filler + 2L * expected.getAmount(first) + 1, "partial delivery");
                    storage().extractItems(new AEEssentiaStack(first, filler), Actionable.MODULATE, source);
                    next(Stage.RECOVERING);
                }
            }
            case RECOVERING -> {
                if (!online() || elapsed < 80) return;
                checkStored(completed);
                require(tile.getStoredEU() == tile.getEUCapacity(), "recovery charged energy twice");
                if (completed == 2) {
                    tile.setInventorySlotContents(machine.getInputSlot(), new ItemStack(Items.coal));
                    next(Stage.STARTING);
                } else next(Stage.DONE);
            }
            case DONE -> {}
        }
    }

    private void checkCrafting(World world) {
        var grid = new InventoryCrafting(new ContainerNull(), 3, 3);
        var pump = ItemList.Electric_Pump_HV.get(1);
        var bus = ThEApi.instance()
            .parts().Essentia_ImportBus.getStack();
        var circuit = ItemList.Circuit_Integrated_Advanced.get(1);
        var wire = GTOreDictUnificator.get(OrePrefixes.cableGt01, Materials.Gold, 1L);
        ItemStack[] inputs = { pump, bus, pump.copy(), circuit, ItemList.Hull_HV.get(1), circuit.copy(), wire,
            new ItemStack(ConfigBlocks.blockStoneDevice), wire.copy() };
        for (int i = 0; i < inputs.length; i++) grid.setInventorySlotContents(i, inputs[i]);
        var output = CraftingManager.getInstance()
            .findMatchingRecipe(grid, world);
        require(
            output != null && output.stackSize == 1 && output.isItemEqual(machine.getStackForm(1)),
            "crafting recipe");
    }

    private void placeMachine(World world, NBTTagCompound saved) {
        require(world.setBlock(x, Y, z, GregTechAPI.sBlockMachines, 0, 3), "failed to place extractor");
        tile = (BaseMetaTileEntity) world.getTileEntity(x, Y, z);
        if (saved == null) {
            tile.setInitialValuesAsNBT(null, (short) GTNRMachineID.MEEssentiaExtractorHV.id);
            tile.setOwnerName("ExtractorQA");
            tile.setOwnerUuid(UUID.randomUUID());
            tile.setFrontFacing(ForgeDirection.NORTH);
        } else tile.readFromNBT(saved);
        machine = (EssentiaExtractor) tile.getMetaTileEntity();
        tile.setStoredEU(tile.getEUCapacity());
        tile.enableWorking();
    }

    private void placeAE(World world, int atX, ITileDefinition definition) {
        var stack = definition.maybeStack(1)
            .get();
        require(
            world.setBlock(atX, Y, z, Block.getBlockFromItem(stack.getItem()), stack.getItemDamage(), 3),
            "failed to place AE equipment");
    }

    private boolean online() throws Exception {
        var extractorProxy = machine.getProxy();
        var driveProxy = drive.getProxy();
        return extractorProxy.isActive() && driveProxy.isActive() && extractorProxy.getGrid() == driveProxy.getGrid();
    }

    private void requireIdle() {
        var input = tile.getStackInSlot(machine.getInputSlot());
        require(input != null && input.stackSize == 1 && input.getItem() == Items.coal, "lost input while blocked");
        require(machine.mMaxProgresstime == 0 && tile.getStoredEU() == tile.getEUCapacity(), "worked while blocked");
    }

    @SuppressWarnings("unchecked")
    private IMEMonitor<AEEssentiaStack> storage() throws Exception {
        return (IMEMonitor<AEEssentiaStack>) drive.getProxy()
            .getStorage()
            .getMEMonitor(ESSENTIA_STACK_TYPE);
    }

    private void checkStored(int count) throws Exception {
        var stored = storage().getAvailableItems(ESSENTIA_STACK_TYPE.createList());
        require(stored.size() == (count == 0 ? 0 : expected.size()), "unexpected number of stored aspect types");
        for (var aspect : expected.getAspects()) {
            var stack = stored.findPrecise(new AEEssentiaStack(aspect));
            long amount = stack == null ? 0 : stack.getStackSize();
            require(
                amount == (long) expected.getAmount(aspect) * count,
                "wrong " + aspect.getTag() + " count: " + amount);
        }
    }

    private void next(Stage stage) {
        this.stage = stage;
        elapsed = 0;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private enum Stage {
        INSTALL,
        OFFLINE,
        CONNECTING,
        FULL,
        STARTING,
        RUNNING,
        RECOVERING,
        DONE
    }
}
