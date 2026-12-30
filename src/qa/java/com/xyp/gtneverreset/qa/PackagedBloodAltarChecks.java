package com.xyp.gtneverreset.qa;

import java.nio.file.Files;
import java.nio.file.Path;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.InventoryCrafting;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.World;
import net.minecraftforge.common.util.ForgeDirection;

import com.xyp.gtneverreset.api.packaged.PackagedTarget;
import com.xyp.gtneverreset.common.block.blocks.tile.TileEntityPackagedProvider;
import com.xyp.gtneverreset.utils.enums.GTNRItemList;

import WayofTime.alchemicalWizardry.ModBlocks;
import WayofTime.alchemicalWizardry.ModItems;
import WayofTime.alchemicalWizardry.common.tileEntity.TEAltar;
import appeng.api.AEApi;
import appeng.api.networking.crafting.ICraftingGrid;
import appeng.container.ContainerNull;
import appeng.util.item.AEItemStack;
import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

/** Run with run-machine-stress.init.gradle in a fresh server world. */
@Mod(
    modid = "gtnrpackagedaltarqa",
    name = "Packaged blood altar checks",
    version = "1",
    dependencies = "required-after:gtneverreset")
public final class PackagedBloodAltarChecks {

    private static final int Y = 200;
    private static final int FUNDED_BATCHES = 2;
    private TileEntityPackagedProvider provider;
    private TEAltar altar;
    private int ticks;
    private int batches;
    private int dispatched;
    private boolean done;

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        FMLCommonHandler.instance()
            .bus()
            .register(this);
    }

    @SubscribeEvent
    public void tick(TickEvent.ServerTickEvent event) throws Exception {
        if (done || event.phase != TickEvent.Phase.END) return;
        var server = MinecraftServer.getServer();
        var output = Path.of(System.getProperty("gtnr.bench.output"), "result.txt");
        try {
            require(++ticks < 650, "timeout after " + batches + " dispatches");
            if (!check(server.worldServerForDimension(0))) return;
            Files.writeString(
                output,
                "PASS\nTwo same-tick starts, native LP processing, single-step returns and empty altar protection.\n");
        } catch (Throwable failure) {
            Files.writeString(output, "FAIL\n" + failure);
            failure.printStackTrace();
        }
        done = true;
        server.initiateShutdown();
    }

    private boolean check(World world) throws Exception {
        if (provider == null) {
            install(world);
            return false;
        }
        if (batches > FUNDED_BATCHES) {
            require(
                !altar.isActive() && altar.getProgress() == 0
                    && provider.queuedJobs() == 1
                    && ItemStack.areItemStacksEqual(altar.getStackInSlot(0), new ItemStack(Blocks.stone)),
                "an unfunded job must retain its input and receipt");
            return true;
        }
        if (batches > 0 && ticks == dispatched + 1) require(altar.getProgress() > 0, "no LP consumed on first tick");
        if (provider.isBusy() || world.getTotalWorldTime() % TEAltar.BASE_RECIPE_DELAY == 0) return false;
        var slate = new ItemStack(ModItems.blankSlate);
        var grid = provider.getProxy()
            .getGrid()
            .<ICraftingGrid>getCache(ICraftingGrid.class);
        for (var pattern : grid.getCraftingFor(AEItemStack.create(slate), null, 0, world)) {
            if (batches > 0) {
                require(
                    ItemStack.areItemStacksEqual(
                        provider.getStackInSlot(TileEntityPackagedProvider.PATTERNS + batches - 1),
                        slate),
                    "the provider must recover exactly one blank slate");
            }
            if (batches == FUNDED_BATCHES) altar.getFluid().amount = 0;
            int blood = altar.getCurrentBlood();
            var table = new InventoryCrafting(new ContainerNull(), 1, 1);
            table.setInventorySlotContents(0, new ItemStack(Blocks.stone));
            require(provider.pushPattern(pattern, table), "dispatch failed: " + provider.getAltarStatus());
            require(altar.getTier() == 2, "expected a tier two altar without quickness runes");
            require(
                altar.isActive() == (batches < FUNDED_BATCHES),
                "wrong activation state on dispatch " + (batches + 1));
            require(
                altar.getProgress() == 0 && altar.getCurrentBlood() == blood,
                "dispatch must not advance the recipe");
            require(!provider.pushPattern(pattern, table) && provider.queuedJobs() == 1, "duplicate dispatch");
            dispatched = ticks;
            batches++;
            System.out.println(
                "[packaged-altar] dispatch " + batches
                    + " at world tick "
                    + world.getTotalWorldTime()
                    + ", LP="
                    + blood
                    + ", active="
                    + altar.isActive());
            break;
        }
        return false;
    }

    private void install(World world) {
        var spawn = world.getSpawnPoint();
        int x = (spawn.posX & ~15) + 40;
        int z = (spawn.posZ & ~15) + 8;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                world.getChunkFromBlockCoords(x + dx * 16, z + dz * 16);
                if (dx != 0 || dz != 0) world.setBlock(x + dx, Y - 1, z + dz, ModBlocks.bloodRune);
            }
        }
        world.setBlock(x, Y, z, ModBlocks.blockAltar);
        altar = (TEAltar) world.getTileEntity(x, Y, z);
        altar.fillMainTank(10000);
        var definitions = AEApi.instance()
            .definitions();
        world.setBlock(
            x + 3,
            Y,
            z,
            definitions.blocks()
                .energyCellCreative()
                .maybeBlock()
                .get());
        world.setBlock(x + 2, Y, z, Block.getBlockFromItem(GTNRItemList.WirelessPackagedPatternProvider.getItem()));
        provider = (TileEntityPackagedProvider) world.getTileEntity(x + 2, Y, z);
        provider.setOwnerName("AltarQA");
        provider.setInventorySlotContents(TileEntityPackagedProvider.CORE, GTNRItemList.BloodAltarCore.get(1));
        require(provider.bind(new PackagedTarget(0, x, Y, z, ForgeDirection.UP.ordinal())), "binding failed");
        var encoded = definitions.items()
            .encodedPattern()
            .maybeStack(1)
            .get();
        var tag = new NBTTagCompound();
        tag.setTag("in", stackList(new ItemStack(Blocks.stone)));
        tag.setTag("out", stackList(new ItemStack(ModItems.blankSlate)));
        tag.setBoolean("crafting", false);
        encoded.setTagCompound(tag);
        provider.setInventorySlotContents(0, encoded);
    }

    private static NBTTagList stackList(ItemStack stack) {
        var list = new NBTTagList();
        list.appendTag(
            AEItemStack.create(stack)
                .toNBTGeneric());
        return list;
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
